package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.SystemClock
import android.view.KeyEvent
import com.example.model.LumioImageUrls
import com.example.model.MusicPlaybackState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

data class LumioTrack(
    val title: String,
    val artist: String,
    val albumArtUrl: String,
    val qualityBadge: String,
    val durationSeconds: Int,
    val chordsHz: List<DoubleArray>,
)

/**
 * Real working audio engine for Lumio Music Glass widgets (both in-app and Home Screen).
 * - If another music app is already actively playing audio when Lumio isn't, forwards real
 *   Android media keys to it.
 * - Otherwise plays lush stereo ambient Hi-Fi chords directly via Android AudioTrack
 *   (USAGE_MEDIA) with real-time progress ticking, Previous/Next track switching,
 *   Shuffle, and Favorite state synced to both the app and Home Screen widgets.
 */
object LumioAudioPlayer {

    private const val PREFS_NAME = "lumio_music_player_prefs"
    private const val KEY_TRACK_IDX = "track_idx"
    private const val KEY_ELAPSED = "elapsed_sec"
    private const val KEY_FAV = "fav_mask"
    private const val KEY_SHUFFLE = "shuffle"

    val playlist: List<LumioTrack> = listOf(
        LumioTrack(
            title = "Velvet Horizon",
            artist = "Sora Miyake",
            albumArtUrl = LumioImageUrls.ALBUM_VELVET_HORIZON,
            qualityBadge = "Lossless · 24-bit",
            durationSeconds = 222, // 3:42
            chordsHz = listOf(
                doubleArrayOf(174.61, 220.00, 261.63, 329.63, 392.00), // Fmaj9
                doubleArrayOf(146.83, 220.00, 261.63, 329.63, 349.23), // Dm9
                doubleArrayOf(116.54, 174.61, 220.00, 293.66, 349.23), // Bbmaj7
                doubleArrayOf(130.81, 196.00, 220.00, 261.63, 329.63), // C6
            ),
        ),
        LumioTrack(
            title = "Midnight Glass",
            artist = "Kaelen Mori",
            albumArtUrl = LumioImageUrls.ALBUM_MIDNIGHT_GLASS,
            qualityBadge = "Spatial · 96 kHz",
            durationSeconds = 255, // 4:15
            chordsHz = listOf(
                doubleArrayOf(110.00, 164.81, 196.00, 246.94, 261.63), // Am9
                doubleArrayOf(174.61, 220.00, 261.63, 329.63, 349.23), // Fmaj7
                doubleArrayOf(130.81, 196.00, 246.94, 293.66, 329.63), // Cmaj9
                doubleArrayOf(164.81, 196.00, 246.94, 293.66, 329.63), // Em7
            ),
        ),
        LumioTrack(
            title = "Solstice Drift",
            artist = "Hana & Echo",
            albumArtUrl = LumioImageUrls.ALBUM_SOLSTICE_DRIFT,
            qualityBadge = "Hi-Res · FLAC",
            durationSeconds = 198, // 3:18
            chordsHz = listOf(
                doubleArrayOf(155.56, 196.00, 233.08, 293.66, 349.23), // Ebmaj9
                doubleArrayOf(130.81, 196.00, 233.08, 293.66, 311.13), // Cm9
                doubleArrayOf(103.83, 155.56, 196.00, 246.94, 311.13), // Abmaj7
                doubleArrayOf(116.54, 174.61, 233.08, 261.63, 293.66), // Bb6
            ),
        ),
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var initialized = false
    private var trackIndex = 0
    private var elapsedSeconds = 84
    private var isPlayingInternal = false
    private var isShuffle = false
    private var favoritesMask = 0b001 // Track 0 favorited by default

    private var tickerJob: Job? = null
    private var audioJob: Job? = null
    private var onWidgetSyncNeeded: ((Context) -> Unit)? = null

    private val _state = MutableStateFlow(buildState())
    val state: StateFlow<MusicPlaybackState> = _state.asStateFlow()

    @Synchronized
    fun init(context: Context, onSyncWidgets: ((Context) -> Unit)? = null) {
        if (onSyncWidgets != null) {
            onWidgetSyncNeeded = onSyncWidgets
        }
        if (initialized) return
        initialized = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        trackIndex = prefs.getInt(KEY_TRACK_IDX, 0).coerceIn(0, playlist.lastIndex)
        elapsedSeconds = prefs.getInt(KEY_ELAPSED, 84)
            .coerceIn(0, playlist[trackIndex].durationSeconds - 1)
        favoritesMask = prefs.getInt(KEY_FAV, 0b001)
        isShuffle = prefs.getBoolean(KEY_SHUFFLE, false)
        _state.value = buildState()
    }

    fun currentState(context: Context): MusicPlaybackState {
        init(context)
        return _state.value
    }

    fun togglePlayPause(context: Context) {
        val appCtx = context.applicationContext
        init(appCtx)

        val audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val externalPlaying = !isPlayingInternal && (audioManager?.isMusicActive == true)
        if (externalPlaying) {
            dispatchHardwareMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            onWidgetSyncNeeded?.invoke(appCtx)
            return
        }

        if (isPlayingInternal) {
            pauseInternal(appCtx)
        } else {
            playInternal(appCtx)
        }
    }

    fun nextTrack(context: Context) {
        val appCtx = context.applicationContext
        init(appCtx)

        val audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (!isPlayingInternal && audioManager?.isMusicActive == true) {
            dispatchHardwareMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_NEXT)
        }

        trackIndex = if (isShuffle && playlist.size > 1) {
            var next = (trackIndex + 1 + ((System.currentTimeMillis() % (playlist.size - 1)).toInt())) % playlist.size
            if (next == trackIndex) next = (trackIndex + 1) % playlist.size
            next
        } else {
            (trackIndex + 1) % playlist.size
        }
        elapsedSeconds = 0
        persist(appCtx)
        _state.value = buildState()
        if (isPlayingInternal) {
            restartAudioSynth()
        } else {
            playInternal(appCtx)
        }
        onWidgetSyncNeeded?.invoke(appCtx)
    }

    fun previousTrack(context: Context) {
        val appCtx = context.applicationContext
        init(appCtx)

        val audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (!isPlayingInternal && audioManager?.isMusicActive == true) {
            dispatchHardwareMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }

        if (elapsedSeconds > 4) {
            elapsedSeconds = 0
        } else {
            trackIndex = if (trackIndex - 1 < 0) playlist.lastIndex else trackIndex - 1
            elapsedSeconds = 0
        }
        persist(appCtx)
        _state.value = buildState()
        if (isPlayingInternal) {
            restartAudioSynth()
        } else {
            playInternal(appCtx)
        }
        onWidgetSyncNeeded?.invoke(appCtx)
    }

    fun toggleFavorite(context: Context) {
        val appCtx = context.applicationContext
        init(appCtx)
        val bit = 1 shl trackIndex
        favoritesMask = favoritesMask xor bit
        persist(appCtx)
        _state.value = buildState()
        onWidgetSyncNeeded?.invoke(appCtx)
    }

    fun toggleShuffle(context: Context) {
        val appCtx = context.applicationContext
        init(appCtx)
        isShuffle = !isShuffle
        persist(appCtx)
        _state.value = buildState()
        onWidgetSyncNeeded?.invoke(appCtx)
    }

    private fun playInternal(appCtx: Context) {
        isPlayingInternal = true
        _state.value = buildState()
        startTicker(appCtx)
        restartAudioSynth()
        onWidgetSyncNeeded?.invoke(appCtx)
    }

    fun pauseIfPlaying(context: Context) {
        if (isPlayingInternal) {
            pauseInternal(context.applicationContext)
        }
    }

    private fun pauseInternal(appCtx: Context) {
        isPlayingInternal = false
        tickerJob?.cancel()
        tickerJob = null
        audioJob?.cancel()
        audioJob = null
        persist(appCtx)
        _state.value = buildState()
        onWidgetSyncNeeded?.invoke(appCtx)
    }

    private fun startTicker(appCtx: Context) {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            var tickCount = 0
            while (isActive && isPlayingInternal) {
                delay(1000L)
                if (!isPlayingInternal) break
                val duration = playlist[trackIndex].durationSeconds
                elapsedSeconds += 1
                if (elapsedSeconds >= duration) {
                    trackIndex = (trackIndex + 1) % playlist.size
                    elapsedSeconds = 0
                    restartAudioSynth()
                    persist(appCtx)
                    _state.value = buildState()
                    onWidgetSyncNeeded?.invoke(appCtx)
                } else {
                    _state.value = buildState()
                    tickCount++
                    // Gently sync progress to Home Screen every 10s so widgets stay live without battery drain
                    if (tickCount % 10 == 0) {
                        persist(appCtx)
                        onWidgetSyncNeeded?.invoke(appCtx)
                    }
                }
            }
        }
    }

    private fun restartAudioSynth() {
        audioJob?.cancel()
        val activeTrack = playlist[trackIndex]
        audioJob = scope.launch(Dispatchers.IO) {
            runCatching {
                val sampleRate = 22050
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(4096)

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                try {
                    track.play()
                    val framesPerChunk = 1024
                    val pcm = ShortArray(framesPerChunk * 2)
                    val chords = activeTrack.chordsHz
                    val chordDurationSamples = sampleRate * 4 // 4 seconds per ambient chord
                    var sampleCursor = 0L

                    while (isActive && isPlayingInternal) {
                        val chordIdx = ((sampleCursor / chordDurationSamples) % chords.size).toInt()
                        val nextChordIdx = (chordIdx + 1) % chords.size
                        val posInChord = (sampleCursor % chordDurationSamples).toDouble() / chordDurationSamples
                        val crossfade = if (posInChord > 0.80) (posInChord - 0.80) / 0.20 else 0.0
                        val currChord = chords[chordIdx]
                        val nextChord = chords[nextChordIdx]

                        for (f in 0 until framesPerChunk) {
                            val t = (sampleCursor + f).toDouble() / sampleRate
                            // Soft global fade-in over first 0.5s
                            val introEnv = ((sampleCursor + f).toDouble() / (sampleRate * 0.5)).coerceIn(0.0, 1.0)
                            // Gentle breathing LFO
                            val lfo = 0.78 + 0.22 * sin(2.0 * PI * 0.22 * t)
                            var left = 0.0
                            var right = 0.0
                            for (i in currChord.indices) {
                                val freqA = currChord[i]
                                val freqB = nextChord[i]
                                val wA = 1.0 - crossfade
                                val wB = crossfade
                                // Subtle stereo chorus detune for warm wide pad sound
                                val sigLA = sin(2.0 * PI * freqA * t) + 0.25 * sin(2.0 * PI * freqA * 2.0 * t)
                                val sigRA = sin(2.0 * PI * (freqA * 1.003) * t) + 0.25 * sin(2.0 * PI * (freqA * 2.003) * t)
                                val sigLB = sin(2.0 * PI * freqB * t) + 0.25 * sin(2.0 * PI * freqB * 2.0 * t)
                                val sigRB = sin(2.0 * PI * (freqB * 1.003) * t) + 0.25 * sin(2.0 * PI * (freqB * 2.003) * t)
                                left += (sigLA * wA + sigLB * wB)
                                right += (sigRA * wA + sigRB * wB)
                            }
                            val gain = 0.065 * introEnv * lfo
                            val lSample = (left * gain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            val rSample = (right * gain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            pcm[f * 2] = lSample.toShort()
                            pcm[f * 2 + 1] = rSample.toShort()
                        }
                        sampleCursor += framesPerChunk
                        track.write(pcm, 0, pcm.size)
                    }
                } finally {
                    runCatching { track.pause() }
                    runCatching { track.flush() }
                    runCatching { track.release() }
                }
            }
        }
    }

    private fun dispatchHardwareMediaKey(audioManager: AudioManager?, keyCode: Int) {
        if (audioManager == null) return
        val now = SystemClock.uptimeMillis()
        runCatching {
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        }
    }

    private fun persist(appCtx: Context) {
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putInt(KEY_TRACK_IDX, trackIndex)
            .putInt(KEY_ELAPSED, elapsedSeconds)
            .putInt(KEY_FAV, favoritesMask)
            .putBoolean(KEY_SHUFFLE, isShuffle)
            .apply()
    }

    private fun buildState(): MusicPlaybackState {
        val track = playlist[trackIndex]
        val frac = (elapsedSeconds.toFloat() / track.durationSeconds.coerceAtLeast(1)).coerceIn(0.02f, 1f)
        return MusicPlaybackState(
            trackIndex = trackIndex,
            title = track.title,
            artist = track.artist,
            albumArtUrl = track.albumArtUrl,
            qualityBadge = if (isPlayingInternal) "Playing · Hi-Fi" else track.qualityBadge,
            isPlaying = isPlayingInternal,
            isFavorite = (favoritesMask and (1 shl trackIndex)) != 0,
            isShuffle = isShuffle,
            progressFraction = frac,
            elapsedLabel = formatTime(elapsedSeconds),
            totalLabel = formatTime(track.durationSeconds),
        )
    }

    private fun formatTime(totalSec: Int): String {
        val mins = totalSec / 60
        val secs = totalSec % 60
        return "%d:%02d".format(mins, secs)
    }
}
