package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.SyncMode
import com.example.model.WidgetSurfaceTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lumioDataStore: DataStore<Preferences> by preferencesDataStore(name = "lumio_prefs")

class LumioPreferences(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val APP_DARK_THEME = booleanPreferencesKey("app_dark_theme")
        val HAS_CUSTOM_THEME_CHOICE = booleanPreferencesKey("has_custom_theme_choice")
        val GALLERY_PRESET = stringPreferencesKey("gallery_preset")
        val SYNC_MODE = stringPreferencesKey("sync_mode")
    }

    val onboardingCompleted: Flow<Boolean> = context.lumioDataStore.data.map { prefs ->
        prefs[Keys.ONBOARDING_COMPLETED] ?: false
    }

    val appDarkTheme: Flow<Boolean?> = context.lumioDataStore.data.map { prefs ->
        if (prefs[Keys.HAS_CUSTOM_THEME_CHOICE] == true) {
            prefs[Keys.APP_DARK_THEME] ?: false
        } else {
            null
        }
    }

    val galleryPreset: Flow<WidgetSurfaceTheme> = context.lumioDataStore.data.map { prefs ->
        val raw = prefs[Keys.GALLERY_PRESET] ?: WidgetSurfaceTheme.DARK.name
        runCatching { WidgetSurfaceTheme.valueOf(raw) }.getOrDefault(WidgetSurfaceTheme.DARK)
    }

    val syncMode: Flow<SyncMode> = context.lumioDataStore.data.map { prefs ->
        val raw = prefs[Keys.SYNC_MODE] ?: SyncMode.SYSTEM.name
        runCatching { SyncMode.valueOf(raw) }.getOrDefault(SyncMode.SYSTEM)
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.lumioDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setAppDarkTheme(dark: Boolean) {
        context.lumioDataStore.edit { prefs ->
            prefs[Keys.HAS_CUSTOM_THEME_CHOICE] = true
            prefs[Keys.APP_DARK_THEME] = dark
        }
    }

    suspend fun setGalleryPreset(preset: WidgetSurfaceTheme) {
        context.lumioDataStore.edit { prefs ->
            prefs[Keys.GALLERY_PRESET] = preset.name
        }
    }

    suspend fun setSyncMode(mode: SyncMode) {
        context.lumioDataStore.edit { prefs ->
            prefs[Keys.SYNC_MODE] = mode.name
            when (mode) {
                SyncMode.SYSTEM -> prefs[Keys.HAS_CUSTOM_THEME_CHOICE] = false
                SyncMode.LIGHT -> {
                    prefs[Keys.HAS_CUSTOM_THEME_CHOICE] = true
                    prefs[Keys.APP_DARK_THEME] = false
                }
                SyncMode.DARK -> {
                    prefs[Keys.HAS_CUSTOM_THEME_CHOICE] = true
                    prefs[Keys.APP_DARK_THEME] = true
                }
            }
        }
    }
}
