package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.LumioDatabase
import com.example.data.local.SavedWidgetEntity
import com.example.data.preferences.LumioPreferences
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
    val checklistItems: List<ChecklistItemState> = defaultChecklist(),
    val habitDaysCompleted: List<Boolean> = listOf(true, true, true, true, true, true, false),
)

private fun defaultChecklist(): List<ChecklistItemState> = listOf(
    ChecklistItemState(1, "Export 2×2 icons", true),
    ChecklistItemState(2, "Check contrast", true),
    ChecklistItemState(3, "Matcha & oat milk", false),
    ChecklistItemState(4, "Send spec to Dev", false),
)

class LumioViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: WidgetRepository = run {
        val db = LumioDatabase.getInstance(application)
        val prefs = LumioPreferences(application)
        val telemetry = DeviceTelemetryProvider(application)
        WidgetRepository(db.widgetDao(), prefs, telemetry)
    }

    private val _selectedCategory = MutableStateFlow(WidgetCategory.ALL)
    private val _telemetry = MutableStateFlow(repository.readTelemetry())
    private val _studioDraft = MutableStateFlow(StudioDraftState())
    private val _musicState = MutableStateFlow(MusicPlaybackState())
    private val _checklist = MutableStateFlow(defaultChecklist())
    private val _habitDays = MutableStateFlow(listOf(true, true, true, true, true, true, false))

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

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
        viewModelScope.launch {
            while (true) {
                _telemetry.value = repository.readTelemetry()
                delay(15_000L)
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = _musicState.value
                if (current.isPlaying) {
                    val totalSeconds = 258 // 4:18
                    val nextFraction = (current.progressFraction + (1f / totalSeconds)).let {
                        if (it >= 1f) 0f else it
                    }
                    val elapsedSec = (nextFraction * totalSeconds).toInt()
                    val min = elapsedSec / 60
                    val sec = elapsedSec % 60
                    _musicState.value = current.copy(
                        progressFraction = nextFraction,
                        elapsedLabel = "$min:${sec.toString().padStart(2, '0')}",
                    )
                }
            }
        }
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

    fun updateStudioWidgetType(type: WidgetType) {
        _studioDraft.update {
            it.copy(
                widgetType = type,
                accent = type.defaultAccent,
                customTitle = if (it.editingSavedId == null) type.shortName else it.customTitle,
                isPinnedSuccess = false,
            )
        }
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

    fun updateStudioCornerRadius(radiusDp: Int) {
        _studioDraft.update { it.copy(cornerRadiusDp = radiusDp.coerceIn(12, 32), isPinnedSuccess = false) }
    }

    fun updateStudioOpacity(opacityPercent: Int) {
        _studioDraft.update { it.copy(surfaceOpacityPercent = opacityPercent.coerceIn(50, 100), isPinnedSuccess = false) }
    }

    fun updateStudioCustomTitle(title: String) {
        _studioDraft.update { it.copy(customTitle = title, isPinnedSuccess = false) }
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
            _snackbarMessage.value = if (draft.editingSavedId != null) {
                "Updated \"$cleanTitle\" in My Widgets"
            } else {
                "Saved \"$cleanTitle\" to My Widgets"
            }
            onSaved(persisted)
        }
    }

    fun deleteSavedWidget(entity: SavedWidgetEntity) {
        viewModelScope.launch {
            repository.deleteWidget(entity.id)
            _snackbarMessage.value = "Removed \"${entity.customTitle}\""
        }
    }

    fun restoreWidget(entity: SavedWidgetEntity) {
        viewModelScope.launch {
            repository.saveWidget(entity.copy(id = 0, updatedAt = System.currentTimeMillis()))
        }
    }

    fun toggleMusicPlay() {
        _musicState.update { it.copy(isPlaying = !it.isPlaying) }
    }

    fun toggleMusicFavorite() {
        _musicState.update { it.copy(isFavorite = !it.isFavorite) }
    }

    fun toggleChecklistItem(itemId: Int) {
        _checklist.update { list ->
            list.map { if (it.id == itemId) it.copy(isDone = !it.isDone) else it }
        }
    }

    fun toggleHabitDay(index: Int) {
        _habitDays.update { days ->
            days.mapIndexed { i, v -> if (i == index) !v else v }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun notifyMessage(message: String) {
        _snackbarMessage.value = message
    }
}
