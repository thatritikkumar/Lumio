package com.example.viewmodel

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.LumioDatabase
import com.example.data.local.SavedWidgetEntity
import com.example.data.preferences.LumioPreferences
import com.example.data.preferences.LumioWidgetStateStore
import com.example.data.repository.WidgetRepository
import com.example.data.telemetry.DeviceTelemetryProvider
import com.example.model.ChecklistItemState
import com.example.model.DeviceTelemetryState
import com.example.model.MusicPlaybackState
import com.example.model.SyncMode
import com.example.model.WidgetAccent
import com.example.model.WidgetCategory
import com.example.model.WidgetSize
import com.example.model.WidgetSurfaceTheme
import com.example.model.WidgetType
import com.example.widget.LumioAppWidgetProvider
import com.example.widget.LumioWidgetSyncJobService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LumioTab {
    GALLERY,
    STUDIO,
    SAVED,
}

data class StudioDraftState(
    val editingSavedId: Int? = null,
    val widgetType: WidgetType = WidgetType.MUSIC_GLASS,
    val widgetSize: WidgetSize = WidgetSize.SIZE_4X2,
    val surfaceTheme: WidgetSurfaceTheme = WidgetSurfaceTheme.LIGHT,
    val accent: WidgetAccent = WidgetAccent.EMERALD,
    val cornerRadiusDp: Int = 24,
    val surfaceOpacityPercent: Int = 85,
    val customTitle: String = WidgetType.MUSIC_GLASS.shortName,
    val isPinnedSuccess: Boolean = false,
)

data class LumioUiState(
    val isReady: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val appDarkThemeOverride: Boolean? = null,
    val galleryPreset: WidgetSurfaceTheme = WidgetSurfaceTheme.DARK,
    val selectedCategory: WidgetCategory = WidgetCategory.ALL,
    val syncMode: SyncMode = SyncMode.SYSTEM,
    val savedWidgets: List<SavedWidgetEntity> = emptyList(),
    val telemetry: DeviceTelemetryState = DeviceTelemetryState(),
    val studioDraft: StudioDraftState = StudioDraftState(),
    val musicState: MusicPlaybackState = MusicPlaybackState(),
    val checklistItems: List<ChecklistItemState> = emptyList(),
    val habitDaysCompleted: List<Boolean> = listOf(true, true, true, true, true, true, false),
)

class LumioViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext

    private val repository: WidgetRepository = run {
        val db = LumioDatabase.getInstance(application)
        val prefs = LumioPreferences(application)
        val telemetry = DeviceTelemetryProvider(application)
        WidgetRepository(db.widgetDao(), prefs, telemetry)
    }

    private val _selectedCategory = MutableStateFlow(WidgetCategory.ALL)
    private val _telemetry = MutableStateFlow(repository.readTelemetry())
    private val _studioDraft = MutableStateFlow(StudioDraftState())
    private val _musicState = MutableStateFlow(buildMusicStateFromTelemetry(_telemetry.value, favorite = true))
    private val _checklist = MutableStateFlow(LumioWidgetStateStore.readChecklist(appContext))
    private val _habitDays = MutableStateFlow(LumioWidgetStateStore.readHabitDays(appContext))

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var calendarObserverRegistered = false
    private var lastSyncedBatteryPct = -1
    private var lastSyncedCharging: Boolean? = null

    private val systemSyncReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action == LumioAppWidgetProvider.ACTION_SHARED_STATE_CHANGED) {
                _checklist.value = LumioWidgetStateStore.readChecklist(appContext)
                _habitDays.value = LumioWidgetStateStore.readHabitDays(appContext)
                return
            }
            val pushToHome = when (action) {
                Intent.ACTION_POWER_CONNECTED,
                Intent.ACTION_POWER_DISCONNECTED,
                Intent.ACTION_TIME_TICK,
                Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_DATE_CHANGED,
                AudioManager.ACTION_AUDIO_BECOMING_NOISY,
                "android.media.VOLUME_CHANGED_ACTION",
                -> true

                Intent.ACTION_BATTERY_CHANGED -> {
                    val snapshot = repository.readTelemetry()
                    val changed = snapshot.batteryPercent != lastSyncedBatteryPct ||
                        snapshot.isCharging != lastSyncedCharging
                    lastSyncedBatteryPct = snapshot.batteryPercent
                    lastSyncedCharging = snapshot.isCharging
                    changed
                }

                else -> false
            }
            refreshDeviceTelemetry(
                fetchWeather = action == Intent.ACTION_TIMEZONE_CHANGED,
                pushToHomeWidgets = pushToHome,
            )
        }
    }

    private val calendarContentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            super.onChange(selfChange)
            refreshDeviceTelemetry(fetchWeather = false, pushToHomeWidgets = true)
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            super.onAvailable(network)
            refreshDeviceTelemetry(fetchWeather = true, pushToHomeWidgets = true)
        }
    }

    val uiState: StateFlow<LumioUiState> = combine(
        repository.onboardingCompleted,
        repository.appDarkTheme,
        repository.galleryPreset,
        repository.syncMode,
        repository.savedWidgets,
    ) { onboarding, darkOverride, preset, syncMode, saved ->
        LumioUiState(
            isReady = true,
            onboardingCompleted = onboarding,
            appDarkThemeOverride = darkOverride,
            galleryPreset = preset,
            syncMode = syncMode,
            savedWidgets = saved,
        )
    }.combine(_selectedCategory) { base, cat ->
        base.copy(selectedCategory = cat)
    }.combine(_telemetry) { base, tel ->
        base.copy(telemetry = tel)
    }.combine(_studioDraft) { base, draft ->
        base.copy(studioDraft = draft)
    }.combine(_musicState) { base, music ->
        base.copy(musicState = music)
    }.combine(_checklist) { base, list ->
        base.copy(checklistItems = list)
    }.combine(_habitDays) { base, days ->
        base.copy(habitDaysCompleted = days)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LumioUiState(),
    )

    init {
        registerReactiveAutoSync()
        LumioWidgetSyncJobService.scheduleAll(appContext)
        refreshDeviceTelemetry(fetchWeather = true, pushToHomeWidgets = true)

        // Lightweight periodic auto-sync for storage/RAM/audio while app is open
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                refreshDeviceTelemetry(fetchWeather = false, pushToHomeWidgets = false)
            }
        }
        // Periodic live weather auto-sync while app is open
        viewModelScope.launch {
            while (true) {
                delay(15 * 60 * 1000L)
                refreshDeviceTelemetry(fetchWeather = true, pushToHomeWidgets = true)
            }
        }
    }

    private fun registerReactiveAutoSync() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction(LumioAppWidgetProvider.ACTION_SHARED_STATE_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                systemSyncReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        registerCalendarObserverIfPermitted()
        runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            cm?.registerDefaultNetworkCallback(networkCallback)
        }
    }

    private fun registerCalendarObserverIfPermitted() {
        if (calendarObserverRegistered || !repository.hasCalendarPermission()) return
        runCatching {
            appContext.contentResolver.registerContentObserver(
                CalendarContract.Events.CONTENT_URI,
                true,
                calendarContentObserver,
            )
            calendarObserverRegistered = true
        }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { appContext.unregisterReceiver(systemSyncReceiver) }
        if (calendarObserverRegistered) {
            runCatching { appContext.contentResolver.unregisterContentObserver(calendarContentObserver) }
            calendarObserverRegistered = false
        }
        runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            cm?.unregisterNetworkCallback(networkCallback)
        }
    }

    fun onAppResumed() {
        registerCalendarObserverIfPermitted()
        _checklist.value = LumioWidgetStateStore.readChecklist(appContext)
        _habitDays.value = LumioWidgetStateStore.readHabitDays(appContext)
        refreshDeviceTelemetry(fetchWeather = false, pushToHomeWidgets = true)
    }

    fun onPermissionsUpdated() {
        registerCalendarObserverIfPermitted()
        LumioWidgetSyncJobService.scheduleAll(appContext)
        refreshDeviceTelemetry(fetchWeather = true, pushToHomeWidgets = true)
    }

    fun refreshDeviceTelemetry(fetchWeather: Boolean = false, pushToHomeWidgets: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = if (fetchWeather) {
                repository.syncLiveWeather(force = false)
            } else {
                repository.readTelemetry()
            }
            _telemetry.value = snapshot
            _musicState.update { current ->
                buildMusicStateFromTelemetry(snapshot, favorite = current.isFavorite)
            }
            if (pushToHomeWidgets) {
                LumioAppWidgetProvider.syncAllWidgetsSuspend(appContext, fetchWeather = false)
            }
        }
    }

    private fun buildMusicStateFromTelemetry(
        telemetry: DeviceTelemetryState,
        favorite: Boolean,
    ): MusicPlaybackState {
        return MusicPlaybackState(
            title = if (telemetry.isDeviceMusicActive) "Playing Audio" else "Velvet Horizon",
            artist = "${telemetry.activeAudioOutputLabel} · Vol ${telemetry.mediaVolumePercent}%",
            qualityBadge = if (telemetry.isDeviceMusicActive) "Playing" else telemetry.activeAudioOutputLabel,
            isPlaying = telemetry.isDeviceMusicActive,
            isFavorite = favorite,
            progressFraction = (telemetry.mediaVolumePercent / 100f).coerceIn(0.05f, 1f),
            elapsedLabel = if (telemetry.isDeviceMusicActive) "LIVE" else "READY",
            totalLabel = "${telemetry.mediaVolumePercent}%",
        )
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            repository.setOnboardingCompleted(true)
        }
    }

    fun toggleAppDarkTheme(currentlyDark: Boolean) {
        viewModelScope.launch {
            val nextDark = !currentlyDark
            repository.setAppDarkTheme(nextDark)
            repository.setGalleryPreset(if (nextDark) WidgetSurfaceTheme.DARK else WidgetSurfaceTheme.LIGHT)
        }
    }

    fun selectGalleryPreset(preset: WidgetSurfaceTheme) {
        viewModelScope.launch {
            repository.setGalleryPreset(preset)
        }
    }

    fun selectCategory(category: WidgetCategory) {
        _selectedCategory.value = category
    }

    fun selectSyncMode(mode: SyncMode) {
        viewModelScope.launch {
            repository.setSyncMode(mode)
            LumioAppWidgetProvider.syncAllWidgetsAsync(appContext, fetchWeather = false)
        }
    }

    fun openWidgetInStudio(
        widgetType: WidgetType,
        size: WidgetSize = WidgetSize.SIZE_4X2,
        surfaceTheme: WidgetSurfaceTheme? = null,
    ) {
        val targetSurface = surfaceTheme ?: uiState.value.galleryPreset
        _studioDraft.value = StudioDraftState(
            editingSavedId = null,
            widgetType = widgetType,
            widgetSize = size,
            surfaceTheme = targetSurface,
            accent = widgetType.defaultAccent,
            cornerRadiusDp = 24,
            surfaceOpacityPercent = if (targetSurface == WidgetSurfaceTheme.GLASS) 85 else 100,
            customTitle = widgetType.shortName,
            isPinnedSuccess = false,
        )
    }

    fun openSavedWidgetInStudio(entity: SavedWidgetEntity) {
        _studioDraft.value = StudioDraftState(
            editingSavedId = entity.id,
            widgetType = entity.resolvedType(),
            widgetSize = entity.resolvedSize(),
            surfaceTheme = entity.resolvedSurfaceTheme(),
            accent = entity.resolvedAccent(),
            cornerRadiusDp = entity.cornerRadiusDp,
            surfaceOpacityPercent = entity.surfaceOpacityPercent,
            customTitle = entity.customTitle,
            isPinnedSuccess = false,
        )
    }

    fun updateStudioSize(size: WidgetSize) {
        _studioDraft.update { it.copy(widgetSize = size, isPinnedSuccess = false) }
    }

    fun updateStudioSurface(surface: WidgetSurfaceTheme) {
        _studioDraft.update {
            it.copy(
                surfaceTheme = surface,
                surfaceOpacityPercent = if (surface == WidgetSurfaceTheme.GLASS) 85 else 100,
                isPinnedSuccess = false,
            )
        }
    }

    fun updateStudioAccent(accent: WidgetAccent) {
        _studioDraft.update { it.copy(accent = accent, isPinnedSuccess = false) }
    }

    fun saveCurrentStudioWidget(onSaved: (SavedWidgetEntity) -> Unit = {}) {
        viewModelScope.launch {
            val draft = _studioDraft.value
            val cleanTitle = draft.customTitle.trim().ifEmpty { draft.widgetType.shortName }
            val entity = SavedWidgetEntity(
                id = draft.editingSavedId ?: 0,
                customTitle = cleanTitle,
                widgetType = draft.widgetType.name,
                widgetSize = draft.widgetSize.name,
                surfaceTheme = draft.surfaceTheme.name,
                accentColor = draft.accent.name,
                cornerRadiusDp = draft.cornerRadiusDp,
                surfaceOpacityPercent = draft.surfaceOpacityPercent,
                thumbnailUrl = draft.widgetType.thumbnailUrl,
                updatedAt = System.currentTimeMillis(),
            )
            val savedId = if (draft.editingSavedId != null) {
                repository.updateWidget(entity)
                draft.editingSavedId
            } else {
                repository.saveWidget(entity).toInt()
            }
            val persisted = entity.copy(id = savedId)
            _studioDraft.update { it.copy(editingSavedId = savedId, isPinnedSuccess = true) }
            onSaved(persisted)
        }
    }

    fun saveQuickPinWidget(
        widgetType: WidgetType,
        size: WidgetSize = WidgetSize.SIZE_4X2,
        surfaceTheme: WidgetSurfaceTheme = uiState.value.galleryPreset,
        onSaved: (SavedWidgetEntity) -> Unit,
    ) {
        viewModelScope.launch {
            val entity = SavedWidgetEntity(
                id = 0,
                customTitle = widgetType.shortName,
                widgetType = widgetType.name,
                widgetSize = size.name,
                surfaceTheme = surfaceTheme.name,
                accentColor = widgetType.defaultAccent.name,
                cornerRadiusDp = 24,
                surfaceOpacityPercent = if (surfaceTheme == WidgetSurfaceTheme.GLASS) 85 else 100,
                thumbnailUrl = widgetType.thumbnailUrl,
                updatedAt = System.currentTimeMillis(),
            )
            val savedId = repository.saveWidget(entity).toInt()
            onSaved(entity.copy(id = savedId))
        }
    }

    fun deleteSavedWidget(entity: SavedWidgetEntity) {
        viewModelScope.launch {
            repository.deleteWidget(entity.id)
            _snackbarMessage.value = "Removed \"${entity.customTitle}\""
        }
    }

    fun toggleMusicPlay() {
        repository.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        _musicState.update { it.copy(isPlaying = !it.isPlaying) }
        viewModelScope.launch {
            delay(350L)
            refreshDeviceTelemetry(fetchWeather = false, pushToHomeWidgets = true)
        }
    }

    fun toggleMusicFavorite() {
        _musicState.update { it.copy(isFavorite = !it.isFavorite) }
    }

    fun toggleChecklistItem(itemId: Int) {
        val updated = LumioWidgetStateStore.toggleChecklistItem(appContext, itemId)
        _checklist.value = updated
        LumioAppWidgetProvider.syncAllWidgetsAsync(appContext, fetchWeather = false)
    }

    fun toggleHabitDay(index: Int) {
        val updated = LumioWidgetStateStore.toggleHabitDay(appContext, index)
        _habitDays.value = updated
        LumioAppWidgetProvider.syncAllWidgetsAsync(appContext, fetchWeather = false)
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun notifyMessage(message: String) {
        _snackbarMessage.value = message
    }
}
