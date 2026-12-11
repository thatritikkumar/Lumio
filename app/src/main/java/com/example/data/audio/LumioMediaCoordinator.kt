package com.example.data.audio

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.app.NotificationManagerCompat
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

/**
 * Unified Media Coordinator for Lumio (both in-app UI and Home Screen widgets):
 * 1. Observes real active Android MediaSessions via MediaSessionManager when Notification Access
 *    is granted, exposing live song title, artist, source app, album art, and playback progress,
 *    and sending direct MediaController.TransportControls commands (Play/Pause/Prev/Next).
 * 2. Automatically pauses Lumio's built-in ambient synth whenever an external app starts playing.
 * 3. Seamlessly falls back to LumioAudioPlayer when no external media session is active.
 */
object LumioMediaCoordinator {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var appContext: Context? = null
    private var onWidgetSyncNeeded: ((Context) -> Unit)? = null
    private var sessionsListenerRegistered = false
    private var internalCollectorStarted = false

    private var activeController: MediaController? = null
    private var externalSnapshot: ExternalSessionSnapshot? = null
    private var externalFavoriteKeys = mutableSetOf<String>()
    private var externalShuffle = false
    private var externalTickerJob: Job? = null

    private val _state = MutableStateFlow(MusicPlaybackState())
    val state: StateFlow<MusicPlaybackState> = _state.asStateFlow()

    private data class ExternalSessionSnapshot(
        val packageName: String,
        val sourceAppLabel: String,
        val title: String,
        val artist: String,
        val albumArt: Bitmap?,
        val isPlaying: Boolean,
        val durationMs: Long,
        val basePositionMs: Long,
        val lastPositionUpdateRealtimeMs: Long,
        val playbackSpeed: Float,
    )

    private val sessionsChangedListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        val ctx = appContext ?: return@OnActiveSessionsChangedListener
        rebindController(ctx, controllers.orEmpty(), notifyWidgets = true)
    }

    private val activeControllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            val ctx = appContext ?: return
            val ctrl = activeController ?: return
            refreshFromController(ctx, ctrl, notifyWidgets = true)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            val ctx = appContext ?: return
            val ctrl = activeController ?: return
            refreshFromController(ctx, ctrl, notifyWidgets = true)
        }

        override fun onSessionDestroyed() {
            val ctx = appContext ?: return
            detachActiveController()
            externalSnapshot = null
            rebindSessionsNow(ctx, notifyWidgets = true)
        }
    }

    fun isNotificationAccessGranted(context: Context): Boolean {
        return runCatching {
            NotificationManagerCompat.getEnabledListenerPackages(context.applicationContext)
                .contains(context.packageName)
        }.getOrDefault(false)
    }

    fun openNotificationAccessSettingsIntent(): Intent {
        return Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
    }

    @Synchronized
    fun init(context: Context, onSyncWidgets: ((Context) -> Unit)? = null) {
        val ctx = context.applicationContext
        appContext = ctx
        if (onSyncWidgets != null) {
            onWidgetSyncNeeded = onSyncWidgets
        }
        LumioAudioPlayer.init(ctx) { syncCtx ->
            if (externalSnapshot == null) {
                emitCombinedState(syncCtx, notifyWidgets = true)
            }
        }
        if (!internalCollectorStarted) {
            internalCollectorStarted = true
            scope.launch {
                LumioAudioPlayer.state.collect {
                    val c = appContext ?: return@collect
                    if (externalSnapshot == null || LumioAudioPlayer.currentState(c).isPlaying) {
                        emitCombinedState(c, notifyWidgets = false)
                    }
                }
            }
        }
        refreshExternalSessions(ctx, notifyWidgets = false)
    }

    fun onNotificationListenerStateChanged(context: Context, connected: Boolean) {
        val ctx = context.applicationContext
        init(ctx)
        if (!connected) {
            detachActiveController()
            externalSnapshot = null
            sessionsListenerRegistered = false
            emitCombinedState(ctx, notifyWidgets = true)
        } else {
            refreshExternalSessions(ctx, notifyWidgets = true)
        }
    }

    fun refreshExternalSessions(context: Context, notifyWidgets: Boolean = true) {
        val ctx = context.applicationContext
        appContext = ctx
        if (!isNotificationAccessGranted(ctx)) {
            detachActiveController()
            externalSnapshot = null
            sessionsListenerRegistered = false
            emitCombinedState(ctx, notifyWidgets = notifyWidgets)
            return
        }
        rebindSessionsNow(ctx, notifyWidgets = notifyWidgets)
    }

    fun currentState(context: Context): MusicPlaybackState {
        val ctx = context.applicationContext
        init(ctx)
        refreshExternalSessions(ctx, notifyWidgets = false)
        return _state.value
    }

    fun togglePlayPause(context: Context) {
        val ctx = context.applicationContext
        init(ctx)
        refreshExternalSessions(ctx, notifyWidgets = false)

        val ctrl = activeController
        val ext = externalSnapshot
        if (ctrl != null && ext != null) {
            val isBuiltInPlaying = LumioAudioPlayer.currentState(ctx).isPlaying
            if (isBuiltInPlaying) {
                LumioAudioPlayer.pauseIfPlaying(ctx)
            }
            val nowPlaying = ctrl.playbackState?.isActivelyPlaying() == true
            runCatching {
                if (nowPlaying) {
                    ctrl.transportControls.pause()
                } else {
                    ctrl.transportControls.play()
                }
            }
            // Optimistically update immediately so widget flips Play/Pause without waiting
            externalSnapshot = ext.copy(
                isPlaying = !nowPlaying,
                basePositionMs = computeCurrentPositionMs(ext),
                lastPositionUpdateRealtimeMs = SystemClock.elapsedRealtime(),
            )
            emitCombinedState(ctx, notifyWidgets = true)
            schedulePostCommandRefresh(ctx)
            return
        }

        // If Notification Access isn't enabled yet but another music app is actively playing,
        // forward a hardware media key so the user can pause it immediately.
        val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val builtInPlaying = LumioAudioPlayer.currentState(ctx).isPlaying
        if (!builtInPlaying && !isNotificationAccessGranted(ctx) && audioManager?.isMusicActive == true) {
            dispatchHardwareMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            emitCombinedState(ctx, notifyWidgets = true)
            return
        }

        // Fallback: built-in ambient Hi-Fi player
        LumioAudioPlayer.togglePlayPause(ctx)
        emitCombinedState(ctx, notifyWidgets = true)
    }

    fun nextTrack(context: Context) {
        val ctx = context.applicationContext
        init(ctx)
        refreshExternalSessions(ctx, notifyWidgets = false)

        val ctrl = activeController
        if (ctrl != null && externalSnapshot != null) {
            LumioAudioPlayer.pauseIfPlaying(ctx)
            runCatching { ctrl.transportControls.skipToNext() }
            schedulePostCommandRefresh(ctx)
            return
        }

        val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val builtInPlaying = LumioAudioPlayer.currentState(ctx).isPlaying
        if (!builtInPlaying && !isNotificationAccessGranted(ctx) && audioManager?.isMusicActive == true) {
            dispatchHardwareMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_NEXT)
            return
        }

        LumioAudioPlayer.nextTrack(ctx)
        emitCombinedState(ctx, notifyWidgets = true)
    }

    fun previousTrack(context: Context) {
        val ctx = context.applicationContext
        init(ctx)
        refreshExternalSessions(ctx, notifyWidgets = false)

        val ctrl = activeController
        if (ctrl != null && externalSnapshot != null) {
            LumioAudioPlayer.pauseIfPlaying(ctx)
            runCatching { ctrl.transportControls.skipToPrevious() }
            schedulePostCommandRefresh(ctx)
            return
        }

        val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val builtInPlaying = LumioAudioPlayer.currentState(ctx).isPlaying
        if (!builtInPlaying && !isNotificationAccessGranted(ctx) && audioManager?.isMusicActive == true) {
            dispatchHardwareMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            return
        }

        LumioAudioPlayer.previousTrack(ctx)
        emitCombinedState(ctx, notifyWidgets = true)
    }

    fun toggleFavorite(context: Context) {
        val ctx = context.applicationContext
        init(ctx)
        val ext = externalSnapshot
        if (activeController != null && ext != null) {
            val key = "${ext.packageName}:${ext.title}"
            if (!externalFavoriteKeys.add(key)) {
                externalFavoriteKeys.remove(key)
            }
            emitCombinedState(ctx, notifyWidgets = true)
        } else {
            LumioAudioPlayer.toggleFavorite(ctx)
            emitCombinedState(ctx, notifyWidgets = true)
        }
    }

    fun toggleShuffle(context: Context) {
        val ctx = context.applicationContext
        init(ctx)
        if (activeController != null && externalSnapshot != null) {
            externalShuffle = !externalShuffle
            emitCombinedState(ctx, notifyWidgets = true)
        } else {
            LumioAudioPlayer.toggleShuffle(ctx)
            emitCombinedState(ctx, notifyWidgets = true)
        }
    }

    private fun rebindSessionsNow(ctx: Context, notifyWidgets: Boolean) {
        val msm = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        val listenerComponent = ComponentName(ctx, LumioMediaNotificationService::class.java)
        runCatching {
            if (!sessionsListenerRegistered) {
                msm.addOnActiveSessionsChangedListener(sessionsChangedListener, listenerComponent, mainHandler)
                sessionsListenerRegistered = true
            }
            val controllers = msm.getActiveSessions(listenerComponent)
            rebindController(ctx, controllers, notifyWidgets)
        }.onFailure {
            sessionsListenerRegistered = false
            detachActiveController()
            externalSnapshot = null
            emitCombinedState(ctx, notifyWidgets = notifyWidgets)
        }
    }

    private fun rebindController(
        ctx: Context,
        controllers: List<MediaController>,
        notifyWidgets: Boolean,
    ) {
        val candidates = controllers.filter { it.packageName != ctx.packageName }
        val chosen = candidates.firstOrNull { it.playbackState?.isActivelyPlaying() == true }
            ?: candidates.firstOrNull { controller ->
                val meta = controller.metadata
                !meta?.extractTitle().isNullOrBlank()
            }

        if (chosen == null) {
            detachActiveController()
            externalSnapshot = null
            stopExternalTicker()
            emitCombinedState(ctx, notifyWidgets = notifyWidgets)
            return
        }

        if (activeController?.sessionToken != chosen.sessionToken) {
            detachActiveController()
            activeController = chosen
            runCatching { chosen.registerCallback(activeControllerCallback, mainHandler) }
        }
        refreshFromController(ctx, chosen, notifyWidgets)
    }

    private fun detachActiveController() {
        activeController?.let { ctrl ->
            runCatching { ctrl.unregisterCallback(activeControllerCallback) }
        }
        activeController = null
    }

    private fun refreshFromController(
        ctx: Context,
        controller: MediaController,
        notifyWidgets: Boolean,
    ) {
        val meta = controller.metadata
        val pb = controller.playbackState
        val title = meta?.extractTitle().orEmpty()
        val isPlaying = pb?.isActivelyPlaying() == true

        if (title.isBlank() && !isPlaying) {
            externalSnapshot = null
            stopExternalTicker()
            emitCombinedState(ctx, notifyWidgets = notifyWidgets)
            return
        }

        // If external media starts playing, immediately yield Lumio's built-in synth
        if (isPlaying) {
            LumioAudioPlayer.pauseIfPlaying(ctx)
        }

        val appLabel = resolveAppLabel(ctx, controller.packageName)
        val artist = meta?.extractArtist().orEmpty().ifBlank { appLabel }
        val rawArt = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val scaledArt = rawArt?.let { scaleSquareBitmap(it, 200) }
        val durationMs = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
        val basePosMs = (pb?.position ?: 0L).coerceAtLeast(0L)
        val lastUpdateMs = pb?.lastPositionUpdateTime?.takeIf { it > 0L } ?: SystemClock.elapsedRealtime()
        val speed = pb?.playbackSpeed?.takeIf { it > 0f } ?: 1f

        externalSnapshot = ExternalSessionSnapshot(
            packageName = controller.packageName,
            sourceAppLabel = appLabel,
            title = title.ifBlank { "Now Playing" },
            artist = artist,
            albumArt = scaledArt,
            isPlaying = isPlaying,
            durationMs = durationMs,
            basePositionMs = basePosMs,
            lastPositionUpdateRealtimeMs = lastUpdateMs,
            playbackSpeed = speed,
        )

        if (isPlaying) {
            startExternalTicker(ctx)
        } else {
            stopExternalTicker()
        }
        emitCombinedState(ctx, notifyWidgets = notifyWidgets)
    }

    private fun startExternalTicker(ctx: Context) {
        if (externalTickerJob?.isActive == true) return
        externalTickerJob = scope.launch {
            var tickCount = 0
            while (isActive && externalSnapshot?.isPlaying == true) {
                delay(1000L)
                val snap = externalSnapshot ?: break
                if (!snap.isPlaying) break
                tickCount++
                val shouldPushWidget = tickCount % 8 == 0
                emitCombinedState(ctx, notifyWidgets = shouldPushWidget)
            }
        }
    }

    private fun stopExternalTicker() {
        externalTickerJob?.cancel()
        externalTickerJob = null
    }

    private fun schedulePostCommandRefresh(ctx: Context) {
        scope.launch {
            delay(350L)
            refreshExternalSessions(ctx, notifyWidgets = true)
            delay(600L)
            refreshExternalSessions(ctx, notifyWidgets = true)
        }
    }

    private fun emitCombinedState(ctx: Context, notifyWidgets: Boolean) {
        val granted = isNotificationAccessGranted(ctx)
        val ext = externalSnapshot
        val builtIn = LumioAudioPlayer.currentState(ctx)

        val nextState = if (ext != null && !builtIn.isPlaying) {
            val posMs = computeCurrentPositionMs(ext)
            val durationMs = ext.durationMs
            val frac = if (durationMs > 0L) {
                (posMs.toFloat() / durationMs.toFloat()).coerceIn(0.03f, 1f)
            } else if (ext.isPlaying) 0.5f else 0.15f
            val favKey = "${ext.packageName}:${ext.title}"
            MusicPlaybackState(
                trackIndex = -1,
                title = ext.title,
                artist = ext.artist,
                albumArtUrl = builtIn.albumArtUrl,
                albumArtBitmap = ext.albumArt,
                qualityBadge = if (ext.isPlaying) "${ext.sourceAppLabel} · Live" else ext.sourceAppLabel,
                sourceAppLabel = ext.sourceAppLabel,
                isExternalSession = true,
                mediaSyncPermissionGranted = granted,
                isPlaying = ext.isPlaying,
                isFavorite = externalFavoriteKeys.contains(favKey),
                isShuffle = externalShuffle,
                progressFraction = frac,
                elapsedLabel = formatMillis(posMs),
                totalLabel = if (durationMs > 0L) formatMillis(durationMs) else "LIVE",
            )
        } else {
            builtIn.copy(
                albumArtBitmap = null,
                sourceAppLabel = "Lumio Hi-Fi",
                isExternalSession = false,
                mediaSyncPermissionGranted = granted,
            )
        }

        _state.value = nextState
        if (notifyWidgets) {
            onWidgetSyncNeeded?.invoke(ctx)
        }
    }

    private fun computeCurrentPositionMs(ext: ExternalSessionSnapshot): Long {
        if (!ext.isPlaying) return ext.basePositionMs.coerceAtLeast(0L)
        val delta = (SystemClock.elapsedRealtime() - ext.lastPositionUpdateRealtimeMs).coerceAtLeast(0L)
        val est = ext.basePositionMs + (delta * ext.playbackSpeed).toLong()
        return if (ext.durationMs > 0L) est.coerceIn(0L, ext.durationMs) else est.coerceAtLeast(0L)
    }

    private fun PlaybackState.isActivelyPlaying(): Boolean {
        return state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
    }

    private fun MediaMetadata.extractTitle(): String? {
        return getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
            ?: getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)?.takeIf { it.isNotBlank() }
    }

    private fun MediaMetadata.extractArtist(): String? {
        return getString(MediaMetadata.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }
            ?: getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?.takeIf { it.isNotBlank() }
            ?: getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)?.takeIf { it.isNotBlank() }
    }

    private fun resolveAppLabel(context: Context, packageName: String): String {
        return runCatching {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString().take(16)
        }.getOrDefault("Media")
    }

    private fun scaleSquareBitmap(src: Bitmap, maxDim: Int): Bitmap {
        if (src.width <= maxDim && src.height <= maxDim) return src
        val ratio = minOf(maxDim.toFloat() / src.width, maxDim.toFloat() / src.height)
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return runCatching { Bitmap.createScaledBitmap(src, w, h, true) }.getOrDefault(src)
    }

    private fun dispatchHardwareMediaKey(audioManager: AudioManager?, keyCode: Int) {
        if (audioManager == null) return
        val now = SystemClock.uptimeMillis()
        runCatching {
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        }
    }

    private fun formatMillis(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L).toInt()
        val mins = totalSec / 60
        val secs = totalSec % 60
        return "%d:%02d".format(mins, secs)
    }
}
