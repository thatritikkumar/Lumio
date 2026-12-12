package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.audio.LumioMediaCoordinator
import com.example.data.delivery.LumioDeliveryCoordinator
import com.example.data.local.SavedWidgetEntity
import com.example.data.notes.LumioNotesCoordinator
import com.example.data.preferences.LumioWidgetStateStore
import com.example.data.telemetry.DeviceTelemetryProvider
import com.example.model.DeviceTelemetryState
import com.example.model.WidgetAccent
import com.example.model.WidgetSize
import com.example.model.WidgetSurfaceTheme
import com.example.model.WidgetType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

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

open class LumioAppWidgetProvider(
    private val defaultProviderSize: WidgetSize,
) : AppWidgetProvider() {

    constructor() : this(WidgetSize.SIZE_4X2)

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        LumioWidgetSyncJobService.scheduleAll(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        if (!hasPinnedWidgets(context)) {
            LumioWidgetSyncJobService.cancelAll(context)
        }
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
        ensureMediaCoordinatorInitialized(context)

        // 1. IMMEDIATELY render synchronously with live local device telemetry & active media session
        val localTelemetry = runCatching { DeviceTelemetryProvider(context).readSnapshot() }
            .getOrDefault(DeviceTelemetryState())
        for (appWidgetId in appWidgetIds) {
            val config = readOrBindConfig(context, appWidgetId, defaultProviderSize)
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val effectiveSize = resolveEffectiveSize(options, config.size)
            val fastViews = buildRemoteViews(
                context = context,
                appWidgetId = appWidgetId,
                config = config.copy(size = effectiveSize),
                telemetry = localTelemetry,
                options = options,
                loadNetworkThumb = false,
                forPreview = false,
            )
            runCatching { appWidgetManager.updateAppWidget(appWidgetId, fastViews) }
        }

        // 2. Silently refresh live network weather & remote reference photos in background
        val pendingResult = goAsync()
        providerScope.launch {
            try {
                val telemetry = runCatching {
                    DeviceTelemetryProvider(context).syncLiveWeather(force = false)
                }.getOrDefault(localTelemetry)
                for (appWidgetId in appWidgetIds) {
                    val config = readOrBindConfig(context, appWidgetId, defaultProviderSize)
                    val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
                    val effectiveSize = resolveEffectiveSize(options, config.size)
                    val views = buildRemoteViews(
                        context = context,
                        appWidgetId = appWidgetId,
                        config = config.copy(size = effectiveSize),
                        telemetry = telemetry,
                        options = options,
                        loadNetworkThumb = true,
                        forPreview = false,
                    )
                    runCatching { appWidgetManager.updateAppWidget(appWidgetId, views) }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        ensureMediaCoordinatorInitialized(context)
        val existing = readOrBindConfig(context, appWidgetId, defaultProviderSize)
        val effectiveSize = resolveEffectiveSize(newOptions, existing.size)
        val updatedConfig = existing.copy(size = effectiveSize)
        saveConfigForId(context, appWidgetId, updatedConfig)

        val telemetry = runCatching { DeviceTelemetryProvider(context).readSnapshot() }
            .getOrDefault(DeviceTelemetryState())
        val views = buildRemoteViews(
            context = context,
            appWidgetId = appWidgetId,
            config = updatedConfig,
            telemetry = telemetry,
            options = newOptions,
            loadNetworkThumb = false,
            forPreview = false,
        )
        runCatching { appWidgetManager.updateAppWidget(appWidgetId, views) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        when (action) {
            ACTION_PIN_SUCCESS -> {
                ensureMediaCoordinatorInitialized(context)
                val appWidgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID,
                )
                val config = extractConfigFromIntent(intent)
                    ?: readLatestDefaultConfig(context, defaultProviderSize)
                val manager = AppWidgetManager.getInstance(context)
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    saveConfigForId(context, appWidgetId, config, synchronous = true)
                    val localTelemetry = runCatching { DeviceTelemetryProvider(context).readSnapshot() }
                        .getOrDefault(DeviceTelemetryState())
                    val options = manager.getAppWidgetOptions(appWidgetId)
                    val effectiveSize = resolveEffectiveSize(options, config.size)
                    val views = buildRemoteViews(
                        context = context,
                        appWidgetId = appWidgetId,
                        config = config.copy(size = effectiveSize),
                        telemetry = localTelemetry,
                        options = options,
                        loadNetworkThumb = false,
                        forPreview = false,
                    )
                    runCatching { manager.updateAppWidget(appWidgetId, views) }
                }
                LumioWidgetSyncJobService.scheduleAll(context)
                triggerAsyncSync(context, fetchWeather = true)
            }

            ACTION_WIDGET_MEDIA_TOGGLE -> {
                ensureMediaCoordinatorInitialized(context)
                LumioMediaCoordinator.togglePlayPause(context)
                triggerAsyncSync(context, fetchWeather = false)
            }

            ACTION_WIDGET_MEDIA_PREV -> {
                ensureMediaCoordinatorInitialized(context)
                LumioMediaCoordinator.previousTrack(context)
                triggerAsyncSync(context, fetchWeather = false)
            }

            ACTION_WIDGET_MEDIA_NEXT -> {
                ensureMediaCoordinatorInitialized(context)
                LumioMediaCoordinator.nextTrack(context)
                triggerAsyncSync(context, fetchWeather = false)
            }

            ACTION_WIDGET_MEDIA_FAV -> {
                ensureMediaCoordinatorInitialized(context)
                LumioMediaCoordinator.toggleFavorite(context)
                triggerAsyncSync(context, fetchWeather = false)
            }

            ACTION_WIDGET_MEDIA_SHUFFLE -> {
                ensureMediaCoordinatorInitialized(context)
                LumioMediaCoordinator.toggleShuffle(context)
                triggerAsyncSync(context, fetchWeather = false)
            }

            ACTION_WIDGET_HABIT_TOGGLE -> {
                LumioWidgetStateStore.toggleTodayHabit(context)
                context.sendBroadcast(Intent(ACTION_SHARED_STATE_CHANGED).setPackage(context.packageName))
                triggerAsyncSync(context, fetchWeather = false)
            }

            ACTION_WIDGET_CHECKLIST_NEXT -> {
                ensureMediaCoordinatorInitialized(context)
                LumioNotesCoordinator.toggleItemAtVisibleIndex(context, LumioNotesCoordinator.SLOT_NEXT_OPEN_2X2)
                context.sendBroadcast(Intent(ACTION_SHARED_STATE_CHANGED).setPackage(context.packageName))
                triggerAsyncSync(context, fetchWeather = false)
            }

            ACTION_WIDGET_NOTES_TOGGLE_4X2 -> {
                ensureMediaCoordinatorInitialized(context)
                LumioNotesCoordinator.toggleItemAtVisibleIndex(context, LumioNotesCoordinator.SLOT_FEATURED_4X2)
                context.sendBroadcast(Intent(ACTION_SHARED_STATE_CHANGED).setPackage(context.packageName))
                triggerAsyncSync(context, fetchWeather = false)
            }

            ACTION_WIDGET_NOTES_TOGGLE_0 -> {
                ensureMediaCoordinatorInitialized(context)
                LumioNotesCoordinator.toggleItemAtVisibleIndex(context, 0)
                context.sendBroadcast(Intent(ACTION_SHARED_STATE_CHANGED).setPackage(context.packageName))
                triggerAsyncSync(context, fetchWeather = false)
            }

            ACTION_WIDGET_NOTES_TOGGLE_1 -> {
                ensureMediaCoordinatorInitialized(context)
                LumioNotesCoordinator.toggleItemAtVisibleIndex(context, 1)
                context.sendBroadcast(Intent(ACTION_SHARED_STATE_CHANGED).setPackage(context.packageName))
                triggerAsyncSync(context, fetchWeather = false)
            }

            ACTION_WIDGET_NOTES_TOGGLE_2 -> {
                ensureMediaCoordinatorInitialized(context)
                LumioNotesCoordinator.toggleItemAtVisibleIndex(context, 2)
                context.sendBroadcast(Intent(ACTION_SHARED_STATE_CHANGED).setPackage(context.packageName))
                triggerAsyncSync(context, fetchWeather = false)
            }

            ACTION_WIDGET_NOTES_TOGGLE_3 -> {
                ensureMediaCoordinatorInitialized(context)
                LumioNotesCoordinator.toggleItemAtVisibleIndex(context, 3)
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
        const val ACTION_WIDGET_MEDIA_PREV = "com.example.lumio.ACTION_WIDGET_MEDIA_PREV"
        const val ACTION_WIDGET_MEDIA_NEXT = "com.example.lumio.ACTION_WIDGET_MEDIA_NEXT"
        const val ACTION_WIDGET_MEDIA_FAV = "com.example.lumio.ACTION_WIDGET_MEDIA_FAV"
        const val ACTION_WIDGET_MEDIA_SHUFFLE = "com.example.lumio.ACTION_WIDGET_MEDIA_SHUFFLE"
        const val ACTION_WIDGET_HABIT_TOGGLE = "com.example.lumio.ACTION_WIDGET_HABIT_TOGGLE"
        const val ACTION_WIDGET_CHECKLIST_NEXT = "com.example.lumio.ACTION_WIDGET_CHECKLIST_NEXT"
        const val ACTION_WIDGET_NOTES_TOGGLE_4X2 = "com.example.lumio.ACTION_WIDGET_NOTES_TOGGLE_4X2"
        const val ACTION_WIDGET_NOTES_TOGGLE_0 = "com.example.lumio.ACTION_WIDGET_NOTES_TOGGLE_0"
        const val ACTION_WIDGET_NOTES_TOGGLE_1 = "com.example.lumio.ACTION_WIDGET_NOTES_TOGGLE_1"
        const val ACTION_WIDGET_NOTES_TOGGLE_2 = "com.example.lumio.ACTION_WIDGET_NOTES_TOGGLE_2"
        const val ACTION_WIDGET_NOTES_TOGGLE_3 = "com.example.lumio.ACTION_WIDGET_NOTES_TOGGLE_3"
        const val ACTION_SHARED_STATE_CHANGED = "com.example.lumio.ACTION_SHARED_STATE_CHANGED"

        private const val EXTRA_TITLE = "extra_lumio_title"
        private const val EXTRA_TYPE = "extra_lumio_type"
        private const val EXTRA_SIZE = "extra_lumio_size"
        private const val EXTRA_THEME = "extra_lumio_theme"
        private const val EXTRA_ACCENT = "extra_lumio_accent"
        private const val EXTRA_THUMB = "extra_lumio_thumb"

        private val providerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private fun ensureMediaCoordinatorInitialized(context: Context) {
            LumioMediaCoordinator.init(context.applicationContext) { ctx ->
                syncAllWidgetsAsync(ctx, fetchWeather = false)
            }
            LumioDeliveryCoordinator.init(context.applicationContext) { ctx ->
                syncAllWidgetsAsync(ctx, fetchWeather = false)
            }
            LumioNotesCoordinator.init(context.applicationContext) {
                syncAllWidgetsAsync(context.applicationContext, fetchWeather = false)
            }
        }

        private fun allProviderEntries(): List<Pair<Class<out LumioAppWidgetProvider>, WidgetSize>> = listOf(
            LumioSmallAppWidgetProvider::class.java to WidgetSize.SIZE_2X2,
            LumioAppWidgetProvider::class.java to WidgetSize.SIZE_4X2,
            LumioLargeAppWidgetProvider::class.java to WidgetSize.SIZE_4X4,
        )

        private fun providerClassForSize(size: WidgetSize): Class<out LumioAppWidgetProvider> = when (size) {
            WidgetSize.SIZE_2X2 -> LumioSmallAppWidgetProvider::class.java
            WidgetSize.SIZE_4X2 -> LumioAppWidgetProvider::class.java
            WidgetSize.SIZE_4X4 -> LumioLargeAppWidgetProvider::class.java
        }

        private fun keyFor(id: Int, suffix: String): String = "widget_${id}_$suffix"

        internal fun resolveEffectiveSize(options: Bundle?, fallback: WidgetSize): WidgetSize {
            if (options == null) return fallback
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            if (minWidth <= 0 || minHeight <= 0) return fallback
            return when {
                minWidth < 225 -> WidgetSize.SIZE_2X2
                minHeight >= 230 -> WidgetSize.SIZE_4X4
                else -> WidgetSize.SIZE_4X2
            }
        }

        fun saveDefaultConfig(context: Context, entity: SavedWidgetEntity) {
            val config = entity.toBoundConfig()
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString("${DEFAULT_PREFIX}_$SUFFIX_TITLE", config.title)
                .putString("${DEFAULT_PREFIX}_$SUFFIX_TYPE", config.type.name)
                .putString("${DEFAULT_PREFIX}_$SUFFIX_SIZE", config.size.name)
                .putString("${DEFAULT_PREFIX}_$SUFFIX_THEME", config.surfaceTheme.name)
                .putString("${DEFAULT_PREFIX}_$SUFFIX_ACCENT", config.accent.name)
                .putString("${DEFAULT_PREFIX}_$SUFFIX_THUMB", config.thumbnailUrl)
                .commit()
        }

        private fun saveConfigForId(
            context: Context,
            appWidgetId: Int,
            config: BoundWidgetConfig,
            synchronous: Boolean = false,
        ) {
            val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(keyFor(appWidgetId, SUFFIX_TITLE), config.title)
                .putString(keyFor(appWidgetId, SUFFIX_TYPE), config.type.name)
                .putString(keyFor(appWidgetId, SUFFIX_SIZE), config.size.name)
                .putString(keyFor(appWidgetId, SUFFIX_THEME), config.surfaceTheme.name)
                .putString(keyFor(appWidgetId, SUFFIX_ACCENT), config.accent.name)
                .putString(keyFor(appWidgetId, SUFFIX_THUMB), config.thumbnailUrl)
            if (synchronous) editor.commit() else editor.apply()
        }

        private fun readLatestDefaultConfig(
            context: Context,
            fallbackSize: WidgetSize = WidgetSize.SIZE_4X2,
        ): BoundWidgetConfig {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val type = runCatching {
                WidgetType.valueOf(prefs.getString("${DEFAULT_PREFIX}_$SUFFIX_TYPE", WidgetType.MUSIC_GLASS.name)!!)
            }.getOrDefault(WidgetType.MUSIC_GLASS)
            val size = runCatching {
                WidgetSize.valueOf(prefs.getString("${DEFAULT_PREFIX}_$SUFFIX_SIZE", fallbackSize.name)!!)
            }.getOrDefault(fallbackSize)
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

        private fun readOrBindConfig(
            context: Context,
            appWidgetId: Int,
            fallbackSize: WidgetSize = WidgetSize.SIZE_4X2,
        ): BoundWidgetConfig {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val storedType = prefs.getString(keyFor(appWidgetId, SUFFIX_TYPE), null)
            if (storedType == null) {
                val fallback = readLatestDefaultConfig(context, fallbackSize).copy(size = fallbackSize)
                saveConfigForId(context, appWidgetId, fallback, synchronous = true)
                return fallback
            }
            val type = runCatching { WidgetType.valueOf(storedType) }.getOrDefault(WidgetType.MUSIC_GLASS)
            val size = runCatching {
                WidgetSize.valueOf(prefs.getString(keyFor(appWidgetId, SUFFIX_SIZE), fallbackSize.name)!!)
            }.getOrDefault(fallbackSize)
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
            ensureMediaCoordinatorInitialized(context)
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
            val targetProviderClass = providerClassForSize(config.size)
            val provider = ComponentName(context, targetProviderClass)
            val telemetry = runCatching { DeviceTelemetryProvider(context).readSnapshot() }
                .getOrDefault(DeviceTelemetryState())

            val previewViews = buildRemoteViews(
                context = context,
                appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID,
                config = config,
                telemetry = telemetry,
                options = null,
                loadNetworkThumb = false,
                forPreview = true,
            )
            val extras = Bundle().apply {
                putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, previewViews)
            }

            val callbackIntent = Intent(context, targetProviderClass).apply {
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
            val allBoundIds = allProviderEntries().flatMap { (clazz, defaultSize) ->
                val ids = manager.getAppWidgetIds(ComponentName(context, clazz))
                ids.map { id -> id to defaultSize }
            }
            if (allBoundIds.isEmpty()) return

            val provider = DeviceTelemetryProvider(context)
            val telemetry = runCatching {
                if (fetchWeather) provider.syncLiveWeather(force = false) else provider.readSnapshot()
            }.getOrDefault(DeviceTelemetryState())

            for ((id, defaultSize) in allBoundIds) {
                val config = readOrBindConfig(context, id, defaultSize)
                val options = manager.getAppWidgetOptions(id)
                val effectiveSize = resolveEffectiveSize(options, config.size)
                val views = buildRemoteViews(
                    context = context,
                    appWidgetId = id,
                    config = config.copy(size = effectiveSize),
                    telemetry = telemetry,
                    options = options,
                    loadNetworkThumb = true,
                    forPreview = false,
                )
                runCatching { manager.updateAppWidget(id, views) }
            }
        }

        fun hasPinnedWidgets(context: Context): Boolean {
            val manager = AppWidgetManager.getInstance(context)
            return allProviderEntries().any { (clazz, _) ->
                manager.getAppWidgetIds(ComponentName(context, clazz)).isNotEmpty()
            }
        }

        private fun SavedWidgetEntity.toBoundConfig(): BoundWidgetConfig = BoundWidgetConfig(
            title = customTitle,
            type = resolvedType(),
            size = resolvedSize(),
            surfaceTheme = resolvedSurfaceTheme(),
            accent = resolvedAccent(),
            thumbnailUrl = thumbnailUrl.ifBlank { resolvedType().thumbnailUrl },
        )

        private fun buildActionPendingIntent(
            context: Context,
            appWidgetId: Int,
            actionName: String,
        ): PendingIntent {
            val intent = Intent(context, LumioAppWidgetProvider::class.java).apply {
                action = actionName
            }
            return PendingIntent.getBroadcast(
                context,
                (appWidgetId * 31 + actionName.hashCode()) and 0x7FFFFFFF,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun accentCircleDrawable(accent: WidgetAccent): Int = when (accent) {
            WidgetAccent.EMERALD -> R.drawable.bg_lumio_media_circle_emerald
            WidgetAccent.INDIGO -> R.drawable.bg_lumio_media_circle_indigo
            WidgetAccent.AMBER -> R.drawable.bg_lumio_media_circle_amber
            WidgetAccent.ROSE -> R.drawable.bg_lumio_media_circle_rose
        }

        private fun buildRemoteViews(
            context: Context,
            appWidgetId: Int,
            config: BoundWidgetConfig,
            telemetry: DeviceTelemetryState,
            options: Bundle?,
            loadNetworkThumb: Boolean,
            forPreview: Boolean,
        ): RemoteViews {
            val layoutRes = when (config.size) {
                WidgetSize.SIZE_2X2 -> R.layout.lumio_home_widget_small
                WidgetSize.SIZE_4X2 -> R.layout.lumio_home_widget
                WidgetSize.SIZE_4X4 -> R.layout.lumio_home_widget_large
            }

            val musicState = LumioMediaCoordinator.currentState(context)
            val deliveryState = LumioDeliveryCoordinator.currentState(context)
            val notesState = LumioNotesCoordinator.currentState(context)
            val checklist = notesState.items
            val habitDays = LumioWidgetStateStore.readHabitDays(context)
            val cellWidthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
            val cellHeightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
            val palette = LumioWidgetCanvasStyle.resolvePalette(config.surfaceTheme, config.accent)

            val renderedBitmap = LumioWidgetCanvasRenderer.render(
                context = context,
                config = config,
                telemetry = telemetry,
                musicState = musicState,
                checklist = checklist,
                habitDays = habitDays,
                deliveryState = deliveryState,
                notesState = notesState,
                allowNetworkPhoto = loadNetworkThumb && !forPreview,
                forPreview = forPreview,
                cellWidthDp = cellWidthDp,
                cellHeightDp = cellHeightDp,
            )

            return RemoteViews(context.packageName, layoutRes).apply {
                setImageViewBitmap(R.id.lumio_widget_canvas, renderedBitmap)

                if (!forPreview) {
                    // Attach app-launch click ONLY to the background Canvas ImageView (never the root FrameLayout)
                    // so interactive child ImageButtons always receive taps directly across all Android launchers.
                    val isDeliveryWidget = config.type == WidgetType.TRACK_HUB || config.type == WidgetType.DELIVERY
                    val isNotesWidget = config.type == WidgetType.NOTES
                    val launchIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        if (isDeliveryWidget) {
                            putExtra(MainActivity.EXTRA_OPEN_DELIVERY_MANAGER, true)
                        }
                        if (isNotesWidget) {
                            putExtra(MainActivity.EXTRA_OPEN_NOTES_MANAGER, true)
                        }
                    }
                    val launchReqSalt = when {
                        isDeliveryWidget -> 7
                        isNotesWidget -> 11
                        else -> 1
                    }
                    val launchPendingIntent = PendingIntent.getActivity(
                        context,
                        (appWidgetId.coerceAtLeast(0) * 13 + launchReqSalt) and 0x7FFFFFFF,
                        launchIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    setOnClickPendingIntent(R.id.lumio_widget_canvas, launchPendingIntent)

                    val playIcon = if (musicState.isPlaying) {
                        R.drawable.ic_lumio_media_pause
                    } else {
                        R.drawable.ic_lumio_media_play
                    }
                    val playBg = accentCircleDrawable(config.accent)
                    val syncAudioPi = PendingIntent.getActivity(
                        context,
                        (appWidgetId * 37 + 901) and 0x7FFFFFFF,
                        LumioMediaCoordinator.openNotificationAccessSettingsIntent(),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )

                    when (config.size) {
                        WidgetSize.SIZE_2X2 -> {
                            when (config.type) {
                                WidgetType.MUSIC_GLASS -> {
                                    setViewVisibility(R.id.lumio_btn_play, View.VISIBLE)
                                    setViewVisibility(R.id.lumio_hotspot_bottom, View.GONE)
                                    setInt(R.id.lumio_btn_play, "setBackgroundResource", playBg)
                                    setImageViewResource(R.id.lumio_btn_play, playIcon)
                                    setOnClickPendingIntent(
                                        R.id.lumio_btn_play,
                                        buildActionPendingIntent(context, appWidgetId, ACTION_WIDGET_MEDIA_TOGGLE),
                                    )
                                }

                                WidgetType.HABIT -> {
                                    setViewVisibility(R.id.lumio_btn_play, View.GONE)
                                    setViewVisibility(R.id.lumio_hotspot_bottom, View.VISIBLE)
                                    setOnClickPendingIntent(
                                        R.id.lumio_hotspot_bottom,
                                        buildActionPendingIntent(context, appWidgetId, ACTION_WIDGET_HABIT_TOGGLE),
                                    )
                                }

                                WidgetType.NOTES -> {
                                    setViewVisibility(R.id.lumio_btn_play, View.GONE)
                                    if (notesState.items.isNotEmpty()) {
                                        setViewVisibility(R.id.lumio_hotspot_bottom, View.VISIBLE)
                                        setOnClickPendingIntent(
                                            R.id.lumio_hotspot_bottom,
                                            buildActionPendingIntent(context, appWidgetId, ACTION_WIDGET_CHECKLIST_NEXT),
                                        )
                                    } else {
                                        setViewVisibility(R.id.lumio_hotspot_bottom, View.GONE)
                                    }
                                }

                                else -> {
                                    setViewVisibility(R.id.lumio_btn_play, View.GONE)
                                    setViewVisibility(R.id.lumio_hotspot_bottom, View.GONE)
                                }
                            }
                        }

                        WidgetSize.SIZE_4X2 -> {
                            when (config.type) {
                                WidgetType.MUSIC_GLASS -> {
                                    setViewVisibility(R.id.lumio_music_controls_4x2, View.VISIBLE)
                                    setViewVisibility(R.id.lumio_hotspot_bottom, View.GONE)
                                    setInt(R.id.lumio_btn_play, "setBackgroundResource", playBg)
                                    setImageViewResource(R.id.lumio_btn_play, playIcon)
                                    setInt(R.id.lumio_btn_prev, "setColorFilter", palette.textPrimary)
                                    setInt(R.id.lumio_btn_next, "setColorFilter", palette.textPrimary)
                                    setOnClickPendingIntent(
                                        R.id.lumio_btn_prev,
                                        buildActionPendingIntent(context, appWidgetId, ACTION_WIDGET_MEDIA_PREV),
                                    )
                                    setOnClickPendingIntent(
                                        R.id.lumio_btn_play,
                                        buildActionPendingIntent(context, appWidgetId, ACTION_WIDGET_MEDIA_TOGGLE),
                                    )
                                    setOnClickPendingIntent(
                                        R.id.lumio_btn_next,
                                        buildActionPendingIntent(context, appWidgetId, ACTION_WIDGET_MEDIA_NEXT),
                                    )

                                    if (!musicState.mediaSyncPermissionGranted) {
                                        setViewVisibility(R.id.lumio_btn_sync_audio, View.VISIBLE)
                                        setTextViewText(R.id.lumio_btn_sync_audio, context.getString(R.string.widget_action_sync_audio))
                                        setTextColor(R.id.lumio_btn_sync_audio, palette.accentText)
                                        setOnClickPendingIntent(R.id.lumio_btn_sync_audio, syncAudioPi)
                                    } else {
                                        setViewVisibility(R.id.lumio_btn_sync_audio, View.GONE)
                                    }
                                }

                                WidgetType.TRACK_HUB, WidgetType.DELIVERY -> {
                                    setViewVisibility(R.id.lumio_music_controls_4x2, View.GONE)
                                    setViewVisibility(R.id.lumio_hotspot_bottom, View.GONE)
                                    if (!deliveryState.notificationAccessGranted) {
                                        setViewVisibility(R.id.lumio_btn_sync_audio, View.VISIBLE)
                                        setTextViewText(R.id.lumio_btn_sync_audio, context.getString(R.string.widget_action_sync_apps))
                                        setTextColor(R.id.lumio_btn_sync_audio, palette.accentText)
                                        setOnClickPendingIntent(R.id.lumio_btn_sync_audio, syncAudioPi)
                                    } else {
                                        setViewVisibility(R.id.lumio_btn_sync_audio, View.GONE)
                                    }
                                }

                                WidgetType.HABIT -> {
                                    setViewVisibility(R.id.lumio_music_controls_4x2, View.GONE)
                                    setViewVisibility(R.id.lumio_btn_sync_audio, View.GONE)
                                    setViewVisibility(R.id.lumio_hotspot_bottom, View.VISIBLE)
                                    setOnClickPendingIntent(
                                        R.id.lumio_hotspot_bottom,
                                        buildActionPendingIntent(context, appWidgetId, ACTION_WIDGET_HABIT_TOGGLE),
                                    )
                                }

                                WidgetType.NOTES -> {
                                    setViewVisibility(R.id.lumio_music_controls_4x2, View.GONE)
                                    val notesSyncActive = notesState.notificationAccessGranted || notesState.hasLinkedFile
                                    if (!notesSyncActive) {
                                        setViewVisibility(R.id.lumio_btn_sync_audio, View.VISIBLE)
                                        setTextViewText(R.id.lumio_btn_sync_audio, context.getString(R.string.widget_action_sync_notes))
                                        setTextColor(R.id.lumio_btn_sync_audio, palette.accentText)
                                        setOnClickPendingIntent(R.id.lumio_btn_sync_audio, syncAudioPi)
                                    } else {
                                        setViewVisibility(R.id.lumio_btn_sync_audio, View.GONE)
                                    }
                                    if (notesState.items.isNotEmpty()) {
                                        setViewVisibility(R.id.lumio_hotspot_bottom, View.VISIBLE)
                                        setOnClickPendingIntent(
                                            R.id.lumio_hotspot_bottom,
                                            buildActionPendingIntent(context, appWidgetId, ACTION_WIDGET_NOTES_TOGGLE_4X2),
                                        )
                                    } else {
                                        setViewVisibility(R.id.lumio_hotspot_bottom, View.GONE)
                                    }
                                }

                                else -> {
                                    setViewVisibility(R.id.lumio_music_controls_4x2, View.GONE)
                                    setViewVisibility(R.id.lumio_btn_sync_audio, View.GONE)
                                    setViewVisibility(R.id.lumio_hotspot_bottom, View.GONE)
                                }
                            }
                        }

                        WidgetSize.SIZE_4X4 -> {
                            when (config.type) {
                                WidgetType.MUSIC_GLASS -> {
                                    setViewVisibility(R.id.lumio_music_controls_bar, View.VISIBLE)
                                    setViewVisibility(R.id.lumio_notes_rows_4x4, View.GONE)
                                    setViewVisibility(R.id.lumio_hotspot_bottom, View.GONE)
                                    setInt(R.id.lumio_btn_play, "setBackgroundResource", playBg)
                                    setImageViewResource(R.id.lumio_btn_play, playIcon)
                                    setInt(R.id.lumio_btn_prev, "setColorFilter", palette.textPrimary)
                                    setInt(R.id.lumio_btn_next, "setColorFilter", palette.textPrimary)
                                    setInt(
                                        R.id.lumio_btn_shuffle,
                                        "setColorFilter",
                                        if (musicState.isShuffle) palette.accentPrimary else palette.textSecondary,
                                    )
                                    setImageViewResource(
                                        R.id.lumio_btn_fav,
                                        if (musicState.isFavorite) R.drawable.ic_lumio_media_heart_filled
                                        else R.drawable.ic_lumio_media_heart_outline,
                                    )
                                    setInt(R.id.lumio_btn_fav, "setColorFilter", palette.accentPrimary)

                                    setOnClickPendingIntent(
                                        R.id.lumio_btn_shuffle,
                                        buildActionPendingIntent(context, appWidgetId, ACTION_WIDGET_MEDIA_SHUFFLE),
                                    )
                                    setOnClickPendingIntent(
                                        R.id.lumio_btn_prev,
                                        buildActionPendingIntent(context, appWidgetId, ACTION_WIDGET_MEDIA_PREV),
                                    )
                                    setOnClickPendingIntent(
                                        R.id.lumio_btn_play,
                                        buildActionPendingIntent(context, appWidgetId, ACTION_WIDGET_MEDIA_TOGGLE),
                                    )
                                    setOnClickPendingIntent(
                                        R.id.lumio_btn_next,
                                        buildActionPendingIntent(context, appWidgetId, ACTION_WIDGET_MEDIA_NEXT),
                                    )
                                    setOnClickPendingIntent(
                                        R.id.lumio_btn_fav,
                                        buildActionPendingIntent(context, appWidgetId, ACTION_WIDGET_MEDIA_FAV),
                                    )

                                    if (!musicState.mediaSyncPermissionGranted) {
                                        setViewVisibility(R.id.lumio_btn_sync_audio, View.VISIBLE)
                                        setTextViewText(R.id.lumio_btn_sync_audio, context.getString(R.string.widget_action_sync_audio))
                                        setTextColor(R.id.lumio_btn_sync_audio, palette.accentText)
                                        setOnClickPendingIntent(R.id.lumio_btn_sync_audio, syncAudioPi)
                                    } else {
                                        setViewVisibility(R.id.lumio_btn_sync_audio, View.GONE)
                                    }
                                }

                                WidgetType.TRACK_HUB, WidgetType.DELIVERY -> {
                                    setViewVisibility(R.id.lumio_music_controls_bar, View.GONE)
                                    setViewVisibility(R.id.lumio_notes_rows_4x4, View.GONE)
                                    setViewVisibility(R.id.lumio_hotspot_bottom, View.GONE)
                                    if (!deliveryState.notificationAccessGranted) {
                                        setViewVisibility(R.id.lumio_btn_sync_audio, View.VISIBLE)
                                        setTextViewText(R.id.lumio_btn_sync_audio, context.getString(R.string.widget_action_sync_apps))
                                        setTextColor(R.id.lumio_btn_sync_audio, palette.accentText)
                                        setOnClickPendingIntent(R.id.lumio_btn_sync_audio, syncAudioPi)
                                    } else {
                                        setViewVisibility(R.id.lumio_btn_sync_audio, View.GONE)
                                    }
                                }

                                WidgetType.HABIT -> {
                                    setViewVisibility(R.id.lumio_music_controls_bar, View.GONE)
                                    setViewVisibility(R.id.lumio_notes_rows_4x4, View.GONE)
                                    setViewVisibility(R.id.lumio_btn_sync_audio, View.GONE)
                                    setViewVisibility(R.id.lumio_hotspot_bottom, View.VISIBLE)
                                    setOnClickPendingIntent(
                                        R.id.lumio_hotspot_bottom,
                                        buildActionPendingIntent(context, appWidgetId, ACTION_WIDGET_HABIT_TOGGLE),
                                    )
                                }

                                WidgetType.NOTES -> {
                                    setViewVisibility(R.id.lumio_music_controls_bar, View.GONE)
                                    setViewVisibility(R.id.lumio_hotspot_bottom, View.GONE)
                                    val notesSyncActive = notesState.notificationAccessGranted || notesState.hasLinkedFile
                                    if (!notesSyncActive) {
                                        setViewVisibility(R.id.lumio_btn_sync_audio, View.VISIBLE)
                                        setTextViewText(R.id.lumio_btn_sync_audio, context.getString(R.string.widget_action_sync_notes))
                                        setTextColor(R.id.lumio_btn_sync_audio, palette.accentText)
                                        setOnClickPendingIntent(R.id.lumio_btn_sync_audio, syncAudioPi)
                                    } else {
                                        setViewVisibility(R.id.lumio_btn_sync_audio, View.GONE)
                                    }

                                    val rowIds = listOf(
                                        R.id.lumio_notes_row_0 to ACTION_WIDGET_NOTES_TOGGLE_0,
                                        R.id.lumio_notes_row_1 to ACTION_WIDGET_NOTES_TOGGLE_1,
                                        R.id.lumio_notes_row_2 to ACTION_WIDGET_NOTES_TOGGLE_2,
                                        R.id.lumio_notes_row_3 to ACTION_WIDGET_NOTES_TOGGLE_3,
                                    )
                                    if (notesState.items.isNotEmpty()) {
                                        setViewVisibility(R.id.lumio_notes_rows_4x4, View.VISIBLE)
                                        val visibleCount = notesState.items.size.coerceAtMost(4)
                                        rowIds.forEachIndexed { idx, (viewId, actionName) ->
                                            if (idx < visibleCount) {
                                                setViewVisibility(viewId, View.VISIBLE)
                                                setOnClickPendingIntent(
                                                    viewId,
                                                    buildActionPendingIntent(context, appWidgetId, actionName),
                                                )
                                            } else {
                                                setViewVisibility(viewId, View.GONE)
                                            }
                                        }
                                    } else {
                                        setViewVisibility(R.id.lumio_notes_rows_4x4, View.GONE)
                                        rowIds.forEach { (viewId, _) ->
                                            setViewVisibility(viewId, View.GONE)
                                        }
                                    }
                                }

                                else -> {
                                    setViewVisibility(R.id.lumio_music_controls_bar, View.GONE)
                                    setViewVisibility(R.id.lumio_notes_rows_4x4, View.GONE)
                                    setViewVisibility(R.id.lumio_btn_sync_audio, View.GONE)
                                    setViewVisibility(R.id.lumio_hotspot_bottom, View.GONE)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
