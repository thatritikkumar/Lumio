package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.SavedWidgetEntity
import com.example.data.telemetry.DeviceTelemetryProvider
import com.example.model.WidgetSurfaceTheme
import com.example.model.WidgetType

class LumioAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        private const val PREFS_NAME = "lumio_home_widget_prefs"
        private const val KEY_TITLE = "widget_title"
        private const val KEY_TYPE = "widget_type"
        private const val KEY_SIZE = "widget_size"
        private const val KEY_THEME = "widget_theme"

        fun saveActiveWidgetSnapshot(context: Context, entity: SavedWidgetEntity) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY_TITLE, entity.customTitle)
                .putString(KEY_TYPE, entity.widgetType)
                .putString(KEY_SIZE, entity.resolvedSize().displayLabel)
                .putString(KEY_THEME, entity.surfaceTheme)
                .apply()

            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, LumioAppWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            for (id in ids) {
                updateAppWidget(context, manager, id)
            }
        }

        fun requestPinToHomeScreen(context: Context, entity: SavedWidgetEntity): Boolean {
            saveActiveWidgetSnapshot(context, entity)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            val provider = ComponentName(context, LumioAppWidgetProvider::class.java)
            return manager.requestPinAppWidget(provider, null, null)
        }

        internal fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val title = prefs.getString(KEY_TITLE, "Music Glass") ?: "Music Glass"
            val typeName = prefs.getString(KEY_TYPE, WidgetType.MUSIC_GLASS.name) ?: WidgetType.MUSIC_GLASS.name
            val sizeLabel = prefs.getString(KEY_SIZE, "4×2") ?: "4×2"
            val themeName = prefs.getString(KEY_THEME, WidgetSurfaceTheme.DARK.name) ?: WidgetSurfaceTheme.DARK.name

            val widgetType = runCatching { WidgetType.valueOf(typeName) }.getOrDefault(WidgetType.MUSIC_GLASS)
            val surfaceTheme = runCatching { WidgetSurfaceTheme.valueOf(themeName) }.getOrDefault(WidgetSurfaceTheme.DARK)
            val telemetry = DeviceTelemetryProvider(context).readSnapshot()

            val subtitle = when (widgetType) {
                WidgetType.BATTERY -> "${telemetry.batteryPercent}% · ${telemetry.batteryStatusLabel}"
                WidgetType.STORAGE -> "${telemetry.storageUsedPercent}% used · ${telemetry.storageFreeGb} GB Free"
                WidgetType.WORLD_CLOCK -> {
                    val seoul = telemetry.worldClocks.firstOrNull()
                    if (seoul != null) "${seoul.name} ${seoul.time} · ${telemetry.currentDateLabel}"
                    else widgetType.defaultSummary
                }
                WidgetType.CALENDAR, WidgetType.AGENDA, WidgetType.DAY_PLANNER ->
                    "${telemetry.currentDateLabel} · ${widgetType.defaultSummary}"
                else -> widgetType.defaultSummary
            }

            val bgRes = when (surfaceTheme) {
                WidgetSurfaceTheme.LIGHT -> R.drawable.bg_lumio_widget_light
                WidgetSurfaceTheme.DARK -> R.drawable.bg_lumio_widget_dark
                WidgetSurfaceTheme.GLASS -> R.drawable.bg_lumio_widget_glass
                WidgetSurfaceTheme.TONAL -> R.drawable.bg_lumio_widget_tonal
            }

            val isDark = surfaceTheme == WidgetSurfaceTheme.DARK
            val titleColor = if (isDark) Color.parseColor("#F2F5F3") else Color.parseColor("#11211A")
            val subColor = if (isDark) Color.parseColor("#A6B2AB") else Color.parseColor("#334C41")
            val badgeColor = if (isDark) Color.parseColor("#8FD5B4") else Color.parseColor("#0D5A41")

            val launchIntent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val views = RemoteViews(context.packageName, R.layout.lumio_home_widget).apply {
                setInt(R.id.lumio_widget_root, "setBackgroundResource", bgRes)
                setTextViewText(R.id.lumio_widget_kicker, "LUMIO · $sizeLabel")
                setTextViewText(R.id.lumio_widget_badge, surfaceTheme.displayName)
                setTextViewText(R.id.lumio_widget_title, title)
                setTextViewText(R.id.lumio_widget_subtitle, subtitle)
                setTextColor(R.id.lumio_widget_kicker, subColor)
                setTextColor(R.id.lumio_widget_badge, badgeColor)
                setTextColor(R.id.lumio_widget_title, titleColor)
                setTextColor(R.id.lumio_widget_subtitle, subColor)
                setOnClickPendingIntent(R.id.lumio_widget_root, pendingIntent)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
