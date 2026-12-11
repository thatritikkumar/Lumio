package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.SavedWidgetEntity
import com.example.data.preferences.LumioWidgetStateStore
import com.example.data.telemetry.DeviceTelemetryProvider
import com.example.model.DeviceTelemetryState
import com.example.model.WidgetAccent
import com.example.model.WidgetSize
import com.example.model.WidgetSurfaceTheme
import com.example.model.WidgetType
import com.example.ui.components.resolveReferenceFallbackDrawable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

sealed interface PinWidgetResult {
    data object PromptOpened : PinWidgetResult
    data object UnsupportedLauncher : PinWidgetResult
}

data class BoundWidgetConfig(
    val title: String,
    val type: WidgetType,
    val size: WidgetSize,
    val surfaceTheme: WidgetSurfaceTheme,
    val accent: WidgetAccent,
    val thumbnailUrl: String,
)

class LumioAppWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        LumioWidgetSyncJobService.scheduleAll(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        LumioWidgetSyncJobService.cancelAll(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        for (id in appWidgetIds) {
            editor.remove(keyFor(id, SUFFIX_TITLE))
            editor.remove(keyFor(id, SUFFIX_TYPE))
            editor.remove(keyFor(id, SUFFIX_SIZE))
            editor.remove(keyFor(id, SUFFIX_THEME))
            editor.remove(keyFor(id, SUFFIX_ACCENT))
            editor.remove(keyFor(id, SUFFIX_THUMB))
        }
        editor.apply()
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        LumioWidgetSyncJobService.scheduleAll(context)
        val pendingResult = goAsync()
        providerScope.launch {
            try {
                val provider = DeviceTelemetryProvider(context)
                val telemetry = provider.syncLiveWeather(force = false)
                for (appWidgetId in appWidgetIds) {
                    val config = readOrBindConfig(context, appWidgetId)
                    val views = buildRemoteViews(context, appWidgetId, config, telemetry, loadNetworkThumb = true)
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        when (action) {
            ACTION_PIN_SUCCESS -> {
                val appWidgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID,
                )
                val config = extractConfigFromIntent(intent) ?: readLatestDefaultConfig(context)
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    saveConfigForId(context, appWidgetId, config)
                }
                LumioWidgetSyncJobService.scheduleAll(context)
                val pending = goAsync()
                providerScope.launch {
                    try {
                        syncAllWidgetsSuspend(context, fetchWeather = true)
                    } finally {
                        pending.finish()
                    }
                }
            }

            ACTION_WIDGET_MEDIA_TOGGLE -> {
                DeviceTelemetryProvider(context).dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                triggerAsyncSync(context, fetchWeather = false)
            }

            ACTION_WIDGET_HABIT_TOGGLE -> {
                LumioWidgetStateStore.toggleTodayHabit(context)
                context.sendBroadcast(Intent(ACTION_SHARED_STATE_CHANGED).setPackage(context.packageName))
                triggerAsyncSync(context, fetchWeather = false)
            }

            ACTION_WIDGET_CHECKLIST_NEXT -> {
                LumioWidgetStateStore.toggleNextOpenChecklistItem(context)
                context.sendBroadcast(Intent(ACTION_SHARED_STATE_CHANGED).setPackage(context.packageName))
                triggerAsyncSync(context, fetchWeather = false)
            }

            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_POWER_DISCONNECTED,
            Intent.ACTION_BATTERY_LOW,
            Intent.ACTION_BATTERY_OKAY,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                LumioWidgetSyncJobService.scheduleAll(context)
                triggerAsyncSync(
                    context,
                    fetchWeather = action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_TIMEZONE_CHANGED,
                )
            }
        }
    }

    private fun triggerAsyncSync(context: Context, fetchWeather: Boolean) {
        val pending = goAsync()
        providerScope.launch {
            try {
                syncAllWidgetsSuspend(context, fetchWeather = fetchWeather)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "lumio_home_widget_prefs"
        private const val SUFFIX_TITLE = "title"
        private const val SUFFIX_TYPE = "type"
        private const val SUFFIX_SIZE = "size"
        private const val SUFFIX_THEME = "theme"
        private const val SUFFIX_ACCENT = "accent"
        private const val SUFFIX_THUMB = "thumb"

        private const val DEFAULT_PREFIX = "default"

        const val ACTION_PIN_SUCCESS = "com.example.lumio.ACTION_PIN_SUCCESS"
        const val ACTION_WIDGET_MEDIA_TOGGLE = "com.example.lumio.ACTION_WIDGET_MEDIA_TOGGLE"
        const val ACTION_WIDGET_HABIT_TOGGLE = "com.example.lumio.ACTION_WIDGET_HABIT_TOGGLE"
        const val ACTION_WIDGET_CHECKLIST_NEXT = "com.example.lumio.ACTION_WIDGET_CHECKLIST_NEXT"
        const val ACTION_SHARED_STATE_CHANGED = "com.example.lumio.ACTION_SHARED_STATE_CHANGED"

        private const val EXTRA_TITLE = "extra_lumio_title"
        private const val EXTRA_TYPE = "extra_lumio_type"
        private const val EXTRA_SIZE = "extra_lumio_size"
        private const val EXTRA_THEME = "extra_lumio_theme"
        private const val EXTRA_ACCENT = "extra_lumio_accent"
        private const val EXTRA_THUMB = "extra_lumio_thumb"

        private val providerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val roundedThumbCache = ConcurrentHashMap<String, Bitmap>()

        private fun keyFor(id: Int, suffix: String): String = "widget_${id}_$suffix"

        fun saveDefaultConfig(context: Context, entity: SavedWidgetEntity) {
            val config = entity.toBoundConfig()
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString("${DEFAULT_PREFIX}_$SUFFIX_TITLE", config.title)
                .putString("${DEFAULT_PREFIX}_$SUFFIX_TYPE", config.type.name)
                .putString("${DEFAULT_PREFIX}_$SUFFIX_SIZE", config.size.name)
                .putString("${DEFAULT_PREFIX}_$SUFFIX_THEME", config.surfaceTheme.name)
                .putString("${DEFAULT_PREFIX}_$SUFFIX_ACCENT", config.accent.name)
                .putString("${DEFAULT_PREFIX}_$SUFFIX_THUMB", config.thumbnailUrl)
                .apply()
        }

        private fun saveConfigForId(context: Context, appWidgetId: Int, config: BoundWidgetConfig) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(keyFor(appWidgetId, SUFFIX_TITLE), config.title)
                .putString(keyFor(appWidgetId, SUFFIX_TYPE), config.type.name)
                .putString(keyFor(appWidgetId, SUFFIX_SIZE), config.size.name)
                .putString(keyFor(appWidgetId, SUFFIX_THEME), config.surfaceTheme.name)
                .putString(keyFor(appWidgetId, SUFFIX_ACCENT), config.accent.name)
                .putString(keyFor(appWidgetId, SUFFIX_THUMB), config.thumbnailUrl)
                .apply()
        }

        private fun readLatestDefaultConfig(context: Context): BoundWidgetConfig {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val type = runCatching {
                WidgetType.valueOf(prefs.getString("${DEFAULT_PREFIX}_$SUFFIX_TYPE", WidgetType.MUSIC_GLASS.name)!!)
            }.getOrDefault(WidgetType.MUSIC_GLASS)
            val size = runCatching {
                WidgetSize.valueOf(prefs.getString("${DEFAULT_PREFIX}_$SUFFIX_SIZE", WidgetSize.SIZE_4X2.name)!!)
            }.getOrDefault(WidgetSize.SIZE_4X2)
            val theme = runCatching {
                WidgetSurfaceTheme.valueOf(prefs.getString("${DEFAULT_PREFIX}_$SUFFIX_THEME", WidgetSurfaceTheme.DARK.name)!!)
            }.getOrDefault(WidgetSurfaceTheme.DARK)
            val accent = runCatching {
                WidgetAccent.valueOf(prefs.getString("${DEFAULT_PREFIX}_$SUFFIX_ACCENT", type.defaultAccent.name)!!)
            }.getOrDefault(type.defaultAccent)
            val title = prefs.getString("${DEFAULT_PREFIX}_$SUFFIX_TITLE", type.shortName) ?: type.shortName
            val thumb = prefs.getString("${DEFAULT_PREFIX}_$SUFFIX_THUMB", type.thumbnailUrl) ?: type.thumbnailUrl
            return BoundWidgetConfig(title, type, size, theme, accent, thumb)
        }

        private fun readOrBindConfig(context: Context, appWidgetId: Int): BoundWidgetConfig {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val storedType = prefs.getString(keyFor(appWidgetId, SUFFIX_TYPE), null)
            if (storedType == null) {
                val fallback = readLatestDefaultConfig(context)
                saveConfigForId(context, appWidgetId, fallback)
                return fallback
            }
            val type = runCatching { WidgetType.valueOf(storedType) }.getOrDefault(WidgetType.MUSIC_GLASS)
            val size = runCatching {
                WidgetSize.valueOf(prefs.getString(keyFor(appWidgetId, SUFFIX_SIZE), WidgetSize.SIZE_4X2.name)!!)
            }.getOrDefault(WidgetSize.SIZE_4X2)
            val theme = runCatching {
                WidgetSurfaceTheme.valueOf(prefs.getString(keyFor(appWidgetId, SUFFIX_THEME), WidgetSurfaceTheme.DARK.name)!!)
            }.getOrDefault(WidgetSurfaceTheme.DARK)
            val accent = runCatching {
                WidgetAccent.valueOf(prefs.getString(keyFor(appWidgetId, SUFFIX_ACCENT), type.defaultAccent.name)!!)
            }.getOrDefault(type.defaultAccent)
            val title = prefs.getString(keyFor(appWidgetId, SUFFIX_TITLE), type.shortName) ?: type.shortName
            val thumb = prefs.getString(keyFor(appWidgetId, SUFFIX_THUMB), type.thumbnailUrl) ?: type.thumbnailUrl
            return BoundWidgetConfig(title, type, size, theme, accent, thumb)
        }

        private fun extractConfigFromIntent(intent: Intent): BoundWidgetConfig? {
            val typeStr = intent.getStringExtra(EXTRA_TYPE) ?: return null
            val type = runCatching { WidgetType.valueOf(typeStr) }.getOrDefault(WidgetType.MUSIC_GLASS)
            val size = runCatching {
                WidgetSize.valueOf(intent.getStringExtra(EXTRA_SIZE) ?: WidgetSize.SIZE_4X2.name)
            }.getOrDefault(WidgetSize.SIZE_4X2)
            val theme = runCatching {
                WidgetSurfaceTheme.valueOf(intent.getStringExtra(EXTRA_THEME) ?: WidgetSurfaceTheme.DARK.name)
            }.getOrDefault(WidgetSurfaceTheme.DARK)
            val accent = runCatching {
                WidgetAccent.valueOf(intent.getStringExtra(EXTRA_ACCENT) ?: type.defaultAccent.name)
            }.getOrDefault(type.defaultAccent)
            val title = intent.getStringExtra(EXTRA_TITLE) ?: type.shortName
            val thumb = intent.getStringExtra(EXTRA_THUMB) ?: type.thumbnailUrl
            return BoundWidgetConfig(title, type, size, theme, accent, thumb)
        }

        fun requestPinToHomeScreen(context: Context, entity: SavedWidgetEntity): PinWidgetResult {
            saveDefaultConfig(context, entity)
            LumioWidgetSyncJobService.scheduleAll(context)
            syncAllWidgetsAsync(context, fetchWeather = false)

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                return PinWidgetResult.UnsupportedLauncher
            }
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) {
                return PinWidgetResult.UnsupportedLauncher
            }

            val config = entity.toBoundConfig()
            val provider = ComponentName(context, LumioAppWidgetProvider::class.java)
            val telemetry = DeviceTelemetryProvider(context).readSnapshot()
            val previewViews = buildRemoteViews(
                context = context,
                appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID,
                config = config,
                telemetry = telemetry,
                loadNetworkThumb = false,
            )
            val extras = Bundle().apply {
                putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, previewViews)
            }

            val callbackIntent = Intent(context, LumioAppWidgetProvider::class.java).apply {
                action = ACTION_PIN_SUCCESS
                putExtra(EXTRA_TITLE, config.title)
                putExtra(EXTRA_TYPE, config.type.name)
                putExtra(EXTRA_SIZE, config.size.name)
                putExtra(EXTRA_THEME, config.surfaceTheme.name)
                putExtra(EXTRA_ACCENT, config.accent.name)
                putExtra(EXTRA_THUMB, config.thumbnailUrl)
            }
            val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_MUTABLE
            } else {
                0
            }
            val successCallback = PendingIntent.getBroadcast(
                context,
                (System.currentTimeMillis() and 0x7FFFFFFF).toInt(),
                callbackIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag,
            )

            val opened = runCatching {
                manager.requestPinAppWidget(provider, extras, successCallback)
            }.getOrDefault(false)

            return if (opened) PinWidgetResult.PromptOpened else PinWidgetResult.UnsupportedLauncher
        }

        fun syncAllWidgetsAsync(context: Context, fetchWeather: Boolean = false) {
            val appCtx = context.applicationContext
            providerScope.launch {
                syncAllWidgetsSuspend(appCtx, fetchWeather = fetchWeather)
            }
        }

        suspend fun syncAllWidgetsSuspend(context: Context, fetchWeather: Boolean) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, LumioAppWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            val provider = DeviceTelemetryProvider(context)
            val telemetry = if (fetchWeather) {
                provider.syncLiveWeather(force = false)
            } else {
                provider.readSnapshot()
            }
            for (id in ids) {
                val config = readOrBindConfig(context, id)
                val views = buildRemoteViews(context, id, config, telemetry, loadNetworkThumb = true)
                manager.updateAppWidget(id, views)
            }
        }

        fun hasPinnedWidgets(context: Context): Boolean {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, LumioAppWidgetProvider::class.java)
            return manager.getAppWidgetIds(component).isNotEmpty()
        }

        private fun SavedWidgetEntity.toBoundConfig(): BoundWidgetConfig = BoundWidgetConfig(
            title = customTitle,
            type = resolvedType(),
            size = resolvedSize(),
            surfaceTheme = resolvedSurfaceTheme(),
            accent = resolvedAccent(),
            thumbnailUrl = thumbnailUrl.ifBlank { resolvedType().thumbnailUrl },
        )

        private data class RenderedWidgetContent(
            val kicker: String,
            val badge: String,
            val title: String,
            val subtitle: String,
            val metaLeft: String,
            val metaRight: String,
            val progressPercent: Int?,
            val showTextClock: Boolean = false,
            val actionLabel: String? = null,
            val actionIntentName: String? = null,
        )

        private fun buildRemoteViews(
            context: Context,
            appWidgetId: Int,
            config: BoundWidgetConfig,
            telemetry: DeviceTelemetryState,
            loadNetworkThumb: Boolean,
        ): RemoteViews {
            val content = resolveWidgetContent(context, config, telemetry)

            val bgRes = when (config.surfaceTheme) {
                WidgetSurfaceTheme.LIGHT -> R.drawable.bg_lumio_widget_light
                WidgetSurfaceTheme.DARK -> R.drawable.bg_lumio_widget_dark
                WidgetSurfaceTheme.GLASS -> R.drawable.bg_lumio_widget_glass
                WidgetSurfaceTheme.TONAL -> R.drawable.bg_lumio_widget_tonal
            }

            val isDark = config.surfaceTheme == WidgetSurfaceTheme.DARK
            val titleColor = if (isDark) Color.parseColor("#F2F5F3") else Color.parseColor("#11211A")
            val subColor = if (isDark) Color.parseColor("#A6B2AB") else Color.parseColor("#334C41")
            val accentColor = when (config.accent) {
                WidgetAccent.EMERALD -> if (isDark) Color.parseColor("#6EE7B7") else Color.parseColor("#0D5A41")
                WidgetAccent.INDIGO -> if (isDark) Color.parseColor("#A5B4FC") else Color.parseColor("#4338CA")
                WidgetAccent.AMBER -> if (isDark) Color.parseColor("#FCD34D") else Color.parseColor("#B45309")
                WidgetAccent.ROSE -> if (isDark) Color.parseColor("#FDA4AF") else Color.parseColor("#BE123C")
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val launchPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId.coerceAtLeast(0),
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val thumbBitmap = loadRoundedThumbnailBitmap(context, config.thumbnailUrl, loadNetworkThumb)

            return RemoteViews(context.packageName, R.layout.lumio_home_widget).apply {
                setInt(R.id.lumio_widget_root, "setBackgroundResource", bgRes)

                setTextViewText(R.id.lumio_widget_kicker, content.kicker)
                setTextViewText(R.id.lumio_widget_badge, content.badge)
                setTextViewText(R.id.lumio_widget_title, content.title)
                setTextViewText(R.id.lumio_widget_subtitle, content.subtitle)
                setTextViewText(R.id.lumio_widget_meta_left, content.metaLeft)
                setTextViewText(R.id.lumio_widget_meta_right, content.metaRight)

                setTextColor(R.id.lumio_widget_kicker, subColor)
                setTextColor(R.id.lumio_widget_badge, accentColor)
                setTextColor(R.id.lumio_widget_title, titleColor)
                setTextColor(R.id.lumio_widget_clock, titleColor)
                setTextColor(R.id.lumio_widget_subtitle, subColor)
                setTextColor(R.id.lumio_widget_meta_left, subColor)
                setTextColor(R.id.lumio_widget_meta_right, accentColor)

                if (thumbBitmap != null) {
                    setImageViewBitmap(R.id.lumio_widget_thumb, thumbBitmap)
                } else {
                    setImageViewResource(R.id.lumio_widget_thumb, resolveReferenceFallbackDrawable(config.thumbnailUrl))
                }

                if (content.showTextClock) {
                    setViewVisibility(R.id.lumio_widget_clock, View.VISIBLE)
                    setViewVisibility(R.id.lumio_widget_title, View.GONE)
                } else {
                    setViewVisibility(R.id.lumio_widget_clock, View.GONE)
                    setViewVisibility(R.id.lumio_widget_title, View.VISIBLE)
                }

                if (content.progressPercent != null) {
                    setViewVisibility(R.id.lumio_widget_progress, View.VISIBLE)
                    setProgressBar(R.id.lumio_widget_progress, 100, content.progressPercent.coerceIn(0, 100), false)
                } else {
                    setViewVisibility(R.id.lumio_widget_progress, View.GONE)
                }

                if (content.actionLabel != null && content.actionIntentName != null) {
                    setViewVisibility(R.id.lumio_widget_action_btn, View.VISIBLE)
                    setTextViewText(R.id.lumio_widget_action_btn, content.actionLabel)
                    setTextColor(R.id.lumio_widget_action_btn, accentColor)
                    val actionIntent = Intent(context, LumioAppWidgetProvider::class.java).apply {
                        action = content.actionIntentName
                    }
                    val actionPi = PendingIntent.getBroadcast(
                        context,
                        (appWidgetId * 31 + content.actionIntentName.hashCode()) and 0x7FFFFFFF,
                        actionIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    setOnClickPendingIntent(R.id.lumio_widget_action_btn, actionPi)
                } else {
                    setViewVisibility(R.id.lumio_widget_action_btn, View.GONE)
                }

                setOnClickPendingIntent(R.id.lumio_widget_root, launchPendingIntent)
            }
        }

        private fun resolveWidgetContent(
            context: Context,
            config: BoundWidgetConfig,
            telemetry: DeviceTelemetryState,
        ): RenderedWidgetContent {
            val sizeTag = config.size.displayLabel
            return when (config.type) {
                WidgetType.BATTERY -> RenderedWidgetContent(
                    kicker = "POWER · $sizeTag",
                    badge = if (telemetry.isCharging) telemetry.chargeSource.uppercase() else if (telemetry.isPowerSaveMode) "SAVER" else "LIVE",
                    title = "${telemetry.batteryPercent}% ${if (telemetry.isCharging) "Charging" else "Battery"}",
                    subtitle = telemetry.batteryStatusLabel,
                    metaLeft = "Audio: ${telemetry.activeAudioOutputLabel}",
                    metaRight = "${"%.1f".format(telemetry.batteryTempC)}°C",
                    progressPercent = telemetry.batteryPercent,
                )

                WidgetType.STORAGE -> RenderedWidgetContent(
                    kicker = "STORAGE · $sizeTag",
                    badge = "${telemetry.storageFreeGb} GB Free",
                    title = "${telemetry.storageUsedPercent}% Used (${telemetry.storageUsedGb}/${telemetry.storageTotalGb} GB)",
                    subtitle = "RAM ${"%.1f".format(telemetry.ramUsedGb)} / ${"%.1f".format(telemetry.ramTotalGb)} GB (${telemetry.ramUsedPercent}%)",
                    metaLeft = "${telemetry.storageFreeGb} GB available",
                    metaRight = telemetry.lastSyncedLabel,
                    progressPercent = telemetry.storageUsedPercent,
                )

                WidgetType.WORLD_CLOCK -> {
                    val others = telemetry.worldClocks.drop(1).take(2).joinToString(" · ") { "${it.name} ${it.time}" }
                    val localCity = telemetry.worldClocks.firstOrNull()
                    RenderedWidgetContent(
                        kicker = "WORLD CLOCK · ${localCity?.name?.uppercase() ?: "LOCAL"}",
                        badge = localCity?.offsetLabel ?: "LIVE",
                        title = telemetry.localTimeFormatted,
                        subtitle = others.ifEmpty { telemetry.currentDateLabel },
                        metaLeft = telemetry.currentDateLabel,
                        metaRight = localCity?.periodLabel ?: "Live",
                        progressPercent = null,
                        showTextClock = true,
                    )
                }

                WidgetType.WEATHER_PREMIUM -> {
                    val forecastStrip = telemetry.dailyForecast.take(3).joinToString("  ") { "${it.dayLabel} ${it.highC}°" }
                    RenderedWidgetContent(
                        kicker = "WEATHER · ${telemetry.weatherCity.uppercase()}",
                        badge = "UV ${telemetry.weatherUvIndex}",
                        title = "${telemetry.weatherTempC}° ${telemetry.weatherCondition}",
                        subtitle = "H:${telemetry.weatherHighC}° · L:${telemetry.weatherLowC}° · Feels ${telemetry.weatherFeelsLikeC}°",
                        metaLeft = forecastStrip.ifEmpty { "${telemetry.weatherHumidityPct}% humidity" },
                        metaRight = "${telemetry.weatherHumidityPct}% RH",
                        progressPercent = null,
                    )
                }

                WidgetType.FORECAST -> {
                    val hourlyStrip = telemetry.hourlyForecast.take(4).joinToString(" · ") { "${it.timeLabel} ${it.tempC}°" }
                    RenderedWidgetContent(
                        kicker = "FORECAST · ${telemetry.weatherCity.uppercase()}",
                        badge = "${telemetry.weatherTempC}° Now",
                        title = "${telemetry.weatherCity} · ${telemetry.weatherCondition}",
                        subtitle = hourlyStrip.ifEmpty { "H:${telemetry.weatherHighC}° · L:${telemetry.weatherLowC}°" },
                        metaLeft = "Feels ${telemetry.weatherFeelsLikeC}° · UV ${telemetry.weatherUvIndex}",
                        metaRight = telemetry.lastSyncedLabel,
                        progressPercent = null,
                    )
                }

                WidgetType.CALENDAR, WidgetType.AGENDA, WidgetType.DAY_PLANNER -> {
                    val next = telemetry.upcomingEvents.firstOrNull()
                    val second = telemetry.upcomingEvents.getOrNull(1)
                    when {
                        !telemetry.calendarPermissionGranted -> RenderedWidgetContent(
                            kicker = "${config.type.shortName.uppercase()} · $sizeTag",
                            badge = telemetry.currentDateLabel,
                            title = "Connect Device Calendar",
                            subtitle = "Tap to allow Calendar access for live events",
                            metaLeft = telemetry.currentMonthHeader,
                            metaRight = "Permission",
                            progressPercent = null,
                        )

                        next == null -> RenderedWidgetContent(
                            kicker = "${config.type.shortName.uppercase()} · $sizeTag",
                            badge = telemetry.currentDateLabel,
                            title = "All Clear Today",
                            subtitle = "No upcoming events in the next 7 days",
                            metaLeft = telemetry.currentMonthHeader,
                            metaRight = telemetry.lastSyncedLabel,
                            progressPercent = null,
                        )

                        else -> RenderedWidgetContent(
                            kicker = "${config.type.shortName.uppercase()} · ${telemetry.currentDateLabel.uppercase()}",
                            badge = if (next.isNow) "NOW" else next.startTimeLabel,
                            title = next.title,
                            subtitle = buildString {
                                append("${next.startTimeLabel} · ${next.durationLabel}")
                                if (next.location.isNotBlank()) append(" · ${next.location}")
                            },
                            metaLeft = if (second != null) "Next: ${second.startTimeLabel} ${second.title}" else "${telemetry.upcomingEvents.size} upcoming",
                            metaRight = "${telemetry.upcomingEvents.size} Events",
                            progressPercent = null,
                        )
                    }
                }

                WidgetType.MUSIC_GLASS -> RenderedWidgetContent(
                    kicker = "AUDIO · ${telemetry.activeAudioOutputLabel.uppercase()}",
                    badge = if (telemetry.isDeviceMusicActive) "PLAYING" else "READY",
                    title = if (telemetry.isDeviceMusicActive) "Playing on ${telemetry.activeAudioOutputLabel}" else config.title,
                    subtitle = "Media Volume ${telemetry.mediaVolumePercent}% · Tap ▶/❚❚ to control",
                    metaLeft = "Output: ${telemetry.activeAudioOutputLabel}",
                    metaRight = "Vol ${telemetry.mediaVolumePercent}%",
                    progressPercent = telemetry.mediaVolumePercent,
                    actionLabel = if (telemetry.isDeviceMusicActive) "❚❚" else "▶",
                    actionIntentName = ACTION_WIDGET_MEDIA_TOGGLE,
                )

                WidgetType.HABIT -> {
                    val days = LumioWidgetStateStore.readHabitDays(context)
                    val done = days.count { it }
                    val pct = (done * 100) / days.size.coerceAtLeast(1)
                    val streak = LumioWidgetStateStore.readHabitStreak(context)
                    RenderedWidgetContent(
                        kicker = "DAILY HABIT · $sizeTag",
                        badge = "${streak}d Streak",
                        title = "Deep Focus · $pct%",
                        subtitle = "$done / 7 days completed this week",
                        metaLeft = "Auto-synced with Lumio",
                        metaRight = "$done/7",
                        progressPercent = pct,
                        actionLabel = "Log",
                        actionIntentName = ACTION_WIDGET_HABIT_TOGGLE,
                    )
                }

                WidgetType.NOTES -> {
                    val items = LumioWidgetStateStore.readChecklist(context)
                    val done = items.count { it.isDone }
                    val total = items.size.coerceAtLeast(1)
                    val pct = (done * 100) / total
                    val nextOpen = items.firstOrNull { !it.isDone }
                    RenderedWidgetContent(
                        kicker = "NOTES · $sizeTag",
                        badge = "$done/$total Done",
                        title = config.title,
                        subtitle = nextOpen?.let { "Next: ${it.text}" } ?: "All tasks completed ✓",
                        metaLeft = "Synced checklist",
                        metaRight = "$pct%",
                        progressPercent = pct,
                        actionLabel = "✓",
                        actionIntentName = ACTION_WIDGET_CHECKLIST_NEXT,
                    )
                }

                WidgetType.COUNTDOWN -> {
                    val nextCal = telemetry.upcomingEvents.firstOrNull()
                    if (nextCal != null) {
                        val daysAway = ((nextCal.startMillis - System.currentTimeMillis()) / (1000L * 60 * 60 * 24))
                            .toInt()
                            .coerceAtLeast(0)
                        RenderedWidgetContent(
                            kicker = "COUNTDOWN · $sizeTag",
                            badge = if (daysAway == 0) "TODAY" else "${daysAway}d LEFT",
                            title = nextCal.title,
                            subtitle = "${nextCal.startTimeLabel} · ${nextCal.durationLabel}",
                            metaLeft = telemetry.currentDateLabel,
                            metaRight = "Calendar",
                            progressPercent = null,
                        )
                    } else {
                        RenderedWidgetContent(
                            kicker = "COUNTDOWN · $sizeTag",
                            badge = "LIVE",
                            title = config.title,
                            subtitle = "${telemetry.currentDateLabel} · ${config.type.defaultSummary}",
                            metaLeft = telemetry.currentMonthHeader,
                            metaRight = telemetry.lastSyncedLabel,
                            progressPercent = 76,
                        )
                    }
                }

                WidgetType.TRACK_HUB, WidgetType.DELIVERY -> RenderedWidgetContent(
                    kicker = "${config.type.shortName.uppercase()} · $sizeTag",
                    badge = telemetry.currentDateLabel,
                    title = config.title,
                    subtitle = config.type.defaultSummary,
                    metaLeft = "Auto-synced",
                    metaRight = telemetry.lastSyncedLabel,
                    progressPercent = 75,
                )
            }
        }

        private fun loadRoundedThumbnailBitmap(
            context: Context,
            url: String,
            allowNetwork: Boolean,
        ): Bitmap? {
            roundedThumbCache[url]?.let { if (!it.isRecycled) return it }

            var rawBitmap: Bitmap? = null
            if (allowNetwork && url.startsWith("http")) {
                rawBitmap = runCatching {
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 4000
                        readTimeout = 4000
                    }
                    try {
                        if (conn.responseCode in 200..299) {
                            conn.inputStream.use { BitmapFactory.decodeStream(it) }
                        } else {
                            null
                        }
                    } finally {
                        conn.disconnect()
                    }
                }.getOrNull()
            }

            val isVelvetFallback = rawBitmap == null &&
                resolveReferenceFallbackDrawable(url) == R.drawable.img_album_velvet_1797015226594

            if (rawBitmap == null) {
                val resId = resolveReferenceFallbackDrawable(url)
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                rawBitmap = BitmapFactory.decodeResource(context.resources, resId, opts)
            }

            val source = rawBitmap ?: return null
            val rounded = createRoundedSquareBitmap(
                source = source,
                targetSizePx = 156,
                cornerRadiusPx = 36f,
                trimBorderFraction = if (isVelvetFallback) 0.06f else 0f,
            )
            if (rounded != source) {
                source.recycle()
            }
            roundedThumbCache[url] = rounded
            return rounded
        }

        private fun createRoundedSquareBitmap(
            source: Bitmap,
            targetSizePx: Int,
            cornerRadiusPx: Float,
            trimBorderFraction: Float,
        ): Bitmap {
            val out = Bitmap.createBitmap(targetSizePx, targetSizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val dstRect = RectF(0f, 0f, targetSizePx.toFloat(), targetSizePx.toFloat())
            canvas.drawRoundRect(dstRect, cornerRadiusPx, cornerRadiusPx, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)

            val minDim = minOf(source.width, source.height)
            val inset = (minDim * trimBorderFraction).toInt()
            val cropSide = (minDim - inset * 2).coerceAtLeast(1)
            val left = (source.width - cropSide) / 2
            val top = (source.height - cropSide) / 2
            val srcRect = Rect(left, top, left + cropSide, top + cropSide)

            canvas.drawBitmap(source, srcRect, Rect(0, 0, targetSizePx, targetSizePx), paint)
            return out
        }
    }
}
