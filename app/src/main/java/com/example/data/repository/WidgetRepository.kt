package com.example.data.repository

import com.example.data.local.SavedWidgetEntity
import com.example.data.local.WidgetDao
import com.example.data.preferences.LumioPreferences
import com.example.data.telemetry.DeviceTelemetryProvider
import com.example.model.DeviceTelemetryState
import com.example.model.SyncMode
import com.example.model.WidgetSurfaceTheme
import kotlinx.coroutines.flow.Flow

class WidgetRepository(
    private val widgetDao: WidgetDao,
    private val preferences: LumioPreferences,
    private val telemetryProvider: DeviceTelemetryProvider,
) {
    val savedWidgets: Flow<List<SavedWidgetEntity>> = widgetDao.observeSavedWidgets()
    val onboardingCompleted: Flow<Boolean> = preferences.onboardingCompleted
    val appDarkTheme: Flow<Boolean?> = preferences.appDarkTheme
    val galleryPreset: Flow<WidgetSurfaceTheme> = preferences.galleryPreset
    val syncMode: Flow<SyncMode> = preferences.syncMode

    suspend fun getSavedWidget(id: Int): SavedWidgetEntity? = widgetDao.getById(id)

    suspend fun saveWidget(widget: SavedWidgetEntity): Long = widgetDao.insert(widget)

    suspend fun updateWidget(widget: SavedWidgetEntity) = widgetDao.update(widget)

    suspend fun deleteWidget(id: Int) = widgetDao.deleteById(id)

    suspend fun setOnboardingCompleted(completed: Boolean) =
        preferences.setOnboardingCompleted(completed)

    suspend fun setAppDarkTheme(dark: Boolean) =
        preferences.setAppDarkTheme(dark)

    suspend fun setGalleryPreset(preset: WidgetSurfaceTheme) =
        preferences.setGalleryPreset(preset)

    suspend fun setSyncMode(mode: SyncMode) =
        preferences.setSyncMode(mode)

    fun readTelemetry(): DeviceTelemetryState = telemetryProvider.readSnapshot()

    suspend fun syncLiveWeather(force: Boolean = false): DeviceTelemetryState =
        telemetryProvider.syncLiveWeather(force)

    fun dispatchMediaKey(keyCode: Int) = telemetryProvider.dispatchMediaKey(keyCode)

    fun hasCalendarPermission(): Boolean = telemetryProvider.hasCalendarPermission()

    fun hasLocationPermission(): Boolean = telemetryProvider.hasLocationPermission()
}
