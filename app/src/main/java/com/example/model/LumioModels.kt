package com.example.model

object LumioImageUrls {
    const val ALBUM_VELVET_HORIZON =
        "https://lh3.googleusercontent.com/aida/ALJJyrCx2d8Ge59AYe1M6MfXNPK4KYYmsdUqTcFXuPF-oPr0u5Pjl3AdH47G7jwuCc-UXEb6Ji9rlrbA3jZt5jg6f-VzgFG8yaFfsuE5vh_6df1ZvHXoIIl2gXs2y0JpSqVjhEtGEIVWKu4Kxnc6AW0gHTPgA2tfqsCRso6BNWukXgHkIiQM0v54houfEdAG42h770hSVVrCHSlNX90pMFW4oeVr1Sd2PP9V2aH_yGH6kpGX1ePKf_Ioz8TCf8mSLaRo"
    const val ALBUM_MIDNIGHT_GLASS =
        "https://lh3.googleusercontent.com/aida/ALJJyrBr753FHhroCExu2Dw3Xgf3mpjQAEbcoUXkWMzmmpVC3RWlobyGKt7URmN14OLL_N9_WQHa-MEY4ksdIHqWHH9EF2H6GG6hmJVuveeADshICxVwrIoKsQqVFufCzS7uVVFKE-_b-I4mDn_k34YCKJ2wnb8IZsKJT3uPplrH8Ts3_-SnBIFNRAFgdNxPJwGJ5AzIOC3yugzIEJ3N1QEJUxvJQzhOSAvbLO-jISk9mIu5-T3f8Ki0kQHvpgeSPkQ7IA"
    const val ALBUM_SOLSTICE_DRIFT =
        "https://lh3.googleusercontent.com/aida/ALJJyrBiTLUEeQXpE63eE3hZzhKt3oG8m3JBvHukx3oX6v32Y1fzgYh24_5WKoCq48r5hGse9DtAm8Q_uDqq5CygLbrtlVeQb5qjfSSvpgIvsMwAYiewYs1IwPjkxPOSOR55bcyKOco2eZffIsYNshkxzjPMLooflimRhEQy4VKdqlr5ZIuCkm2EltxVUhlzJuyxnLUUFWCOO6U4vqpuUQ32DsUu8V3XSHrv6j3OWoiSP1kt-E-EnlVBaO1Ph1tyzlTf"
    const val WEATHER_SEOUL_SKY =
        "https://lh3.googleusercontent.com/aida/ALJJyrBC6Aab-C0vGt3lvekzE9_6a7MTDqzsyikQR5x3lrztuaDF7AFR7jPAH6M4wjzd3MZGIdCRkZg9SkFYV2--roeGWzAf6SRmdISPPHESSlu5PXNN2PkewG-752lzv9lbeCJq8OiVdzPRymkORmfNk2AS0UfV-GwAbbn0jN3BFVZsGtpd8Wm17EWE0zhFaIBKegXFLgdPm234A6ycVTQGQHjGErAJjIqoVSsaVQvIM_NHbUl2BNSAPwF2E-f2"
    const val TRAVEL_KYOTO_AUTUMN =
        "https://lh3.googleusercontent.com/aida/ALJJyrAjGUOoW54EvEbqoLwAml2k3e5NEpKyZyN5WWdh9E8OU2n6Jj7QAXhWG8erRWTKiYq9EVFb2uBfrGdYotNJrbl57a0VDo6q6ELz0h-cVruFsEdDk72SDoHRTqxQkUeGxsnuIpw3VZ7LWO8BmqLMUXD9JzKdwsCFDc7VpdkYh9IlY3137KiIxsMc8Yt9u_Hq1z3PjyXbtV8TQ2IBtvx2ZN0uGfNeOhnBPBO7GwN1GP-X7ClxTyU_BMxWLPXtEvXW"
    const val DEVICE_BUDS_STUDIO =
        "https://lh3.googleusercontent.com/aida/ALJJyrA131NXiRarPQYzURg-W6T-T-uq49VfHvCZBb9HOrq1UNJQ0330EFDquGaKYN_w99M-67FcrAhnJ2UPYI2EhFZNjtO-32-RwlezzuY4xOX3U9_sxcNbOFFY85nP_X81rmmVdB044VLItjUyhmnDt5Do3d8E55wLsRygPW6TqbKEl4s1sik69sncjqHYbH-_Nk5D5cKjKmz7VJ484hCB-n4AUFjZlyQX0NPkPNPJZkLJnvjf0GZ34exjlNFFCy8"
    const val PHOTO_JEJU_COAST =
        "https://lh3.googleusercontent.com/aida/ALJJyrCTJD70GLdKW2--3BYCsQS3df9NAv-W_AR91nHzDW5_GwKOaulMXvgLnTb6ADQchOhSoCEn6L0NytuVb1y-mkyhuCmvT3HofkD8fCz_QelWqEns67zaHHM_bBVAn-ufKqkr-IwnL7FLEO8Y1G-d_8uy1gCXh6XLDZ9RGkt_HLYKX13PkWyGqZ5YdCvb7wa730wXwbfXWwH1NCeBJUbO3x2ppnkQMWfjjDsdaL08-sUaIJ8APf6OxKR9n8I"
}

enum class WidgetCategory(val label: String) {
    ALL("All (42)"),
    MUSIC("Music"),
    TRACKING("Tracking"),
    CALENDAR("Calendar"),
    WEATHER("Weather"),
    SYSTEM("System"),
    PRODUCTIVITY("Productivity"),
}

enum class WidgetSize(val displayLabel: String, val dimensionsLabel: String) {
    SIZE_2X2("2×2", "168 × 168 px"),
    SIZE_4X2("4×2", "358 × 168 px"),
    SIZE_4X4("4×4", "358 × 358 px"),
}

enum class WidgetSurfaceTheme(val displayName: String, val subtitle: String) {
    LIGHT("Light", "Crisp White"),
    DARK("Dark", "Obsidian"),
    GLASS("Glass", "Frosted Blur"),
    TONAL("Sage Tonal", "Mineral Tint"),
}

enum class WidgetAccent(val label: String) {
    EMERALD("Emerald"),
    INDIGO("Indigo"),
    AMBER("Amber"),
    ROSE("Rose"),
}

enum class SyncMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class WidgetType(
    val numberCode: String,
    val fullName: String,
    val shortName: String,
    val category: WidgetCategory,
    val defaultAccent: WidgetAccent,
    val thumbnailUrl: String,
    val defaultSummary: String,
) {
    MUSIC_GLASS(
        numberCode = "01",
        fullName = "Lumio Music Glass",
        shortName = "Music Glass",
        category = WidgetCategory.MUSIC,
        defaultAccent = WidgetAccent.EMERALD,
        thumbnailUrl = LumioImageUrls.ALBUM_VELVET_HORIZON,
        defaultSummary = "Device Audio · Live Controls",
    ),
    TRACK_HUB(
        numberCode = "02",
        fullName = "Lumio Track Hub",
        shortName = "Track Hub",
        category = WidgetCategory.TRACKING,
        defaultAccent = WidgetAccent.EMERALD,
        thumbnailUrl = LumioImageUrls.DEVICE_BUDS_STUDIO,
        defaultSummary = "Live Parcel & Order Sync",
    ),
    DELIVERY(
        numberCode = "03",
        fullName = "Lumio Delivery",
        shortName = "Delivery",
        category = WidgetCategory.TRACKING,
        defaultAccent = WidgetAccent.EMERALD,
        thumbnailUrl = LumioImageUrls.DEVICE_BUDS_STUDIO,
        defaultSummary = "Live Delivery Spotlight",
    ),
    HABIT(
        numberCode = "04",
        fullName = "Lumio Habit",
        shortName = "Habit",
        category = WidgetCategory.CALENDAR,
        defaultAccent = WidgetAccent.EMERALD,
        thumbnailUrl = LumioImageUrls.PHOTO_JEJU_COAST,
        defaultSummary = "Deep Focus · Weekly Goal",
    ),
    AGENDA(
        numberCode = "05",
        fullName = "Lumio Agenda",
        shortName = "Agenda",
        category = WidgetCategory.CALENDAR,
        defaultAccent = WidgetAccent.AMBER,
        thumbnailUrl = LumioImageUrls.TRAVEL_KYOTO_AUTUMN,
        defaultSummary = "Upcoming Device Calendar",
    ),
    CALENDAR(
        numberCode = "06",
        fullName = "Lumio Calendar",
        shortName = "Calendar",
        category = WidgetCategory.CALENDAR,
        defaultAccent = WidgetAccent.INDIGO,
        thumbnailUrl = LumioImageUrls.ALBUM_SOLSTICE_DRIFT,
        defaultSummary = "Live Date & Events",
    ),
    DAY_PLANNER(
        numberCode = "07",
        fullName = "Lumio Day Planner",
        shortName = "Day Planner",
        category = WidgetCategory.CALENDAR,
        defaultAccent = WidgetAccent.AMBER,
        thumbnailUrl = LumioImageUrls.ALBUM_VELVET_HORIZON,
        defaultSummary = "Today's Calendar Blocks",
    ),
    WEATHER_PREMIUM(
        numberCode = "08",
        fullName = "Lumio Weather Premium",
        shortName = "Weather Premium",
        category = WidgetCategory.WEATHER,
        defaultAccent = WidgetAccent.EMERALD,
        thumbnailUrl = LumioImageUrls.WEATHER_SEOUL_SKY,
        defaultSummary = "Live Local Weather",
    ),
    FORECAST(
        numberCode = "09",
        fullName = "Lumio Forecast",
        shortName = "Forecast",
        category = WidgetCategory.WEATHER,
        defaultAccent = WidgetAccent.INDIGO,
        thumbnailUrl = LumioImageUrls.WEATHER_SEOUL_SKY,
        defaultSummary = "Live Hourly Forecast",
    ),
    BATTERY(
        numberCode = "10",
        fullName = "Lumio Battery",
        shortName = "Battery",
        category = WidgetCategory.SYSTEM,
        defaultAccent = WidgetAccent.EMERALD,
        thumbnailUrl = LumioImageUrls.DEVICE_BUDS_STUDIO,
        defaultSummary = "Live Battery & Power",
    ),
    STORAGE(
        numberCode = "11",
        fullName = "Lumio Storage",
        shortName = "Storage",
        category = WidgetCategory.SYSTEM,
        defaultAccent = WidgetAccent.INDIGO,
        thumbnailUrl = LumioImageUrls.ALBUM_MIDNIGHT_GLASS,
        defaultSummary = "Live Internal Storage & RAM",
    ),
    NOTES(
        numberCode = "12",
        fullName = "Lumio Notes",
        shortName = "Notes",
        category = WidgetCategory.PRODUCTIVITY,
        defaultAccent = WidgetAccent.AMBER,
        thumbnailUrl = LumioImageUrls.ALBUM_SOLSTICE_DRIFT,
        defaultSummary = "Synced Quick Checklist",
    ),
    COUNTDOWN(
        numberCode = "13",
        fullName = "Lumio Countdown",
        shortName = "Countdown",
        category = WidgetCategory.PRODUCTIVITY,
        defaultAccent = WidgetAccent.AMBER,
        thumbnailUrl = LumioImageUrls.TRAVEL_KYOTO_AUTUMN,
        defaultSummary = "Next Milestone Countdown",
    ),
    WORLD_CLOCK(
        numberCode = "14",
        fullName = "Lumio World Clock",
        shortName = "World Clock",
        category = WidgetCategory.PRODUCTIVITY,
        defaultAccent = WidgetAccent.INDIGO,
        thumbnailUrl = LumioImageUrls.WEATHER_SEOUL_SKY,
        defaultSummary = "Live Global Time Zones",
    ),
}

data class WorldClockCity(
    val code: String,
    val name: String,
    val time: String,
    val offsetLabel: String,
    val periodLabel: String,
    val isNight: Boolean,
    val timeZoneId: String = "UTC",
)

data class DeviceCalendarEvent(
    val title: String,
    val startTimeLabel: String,
    val durationLabel: String,
    val location: String,
    val isNow: Boolean,
    val dayOfMonth: Int,
    val startMillis: Long,
)

data class HourlyWeatherPoint(
    val timeLabel: String,
    val tempC: Int,
    val weatherCode: Int,
    val condition: String,
)

data class DailyWeatherPoint(
    val dayLabel: String,
    val highC: Int,
    val lowC: Int,
    val weatherCode: Int,
)

data class DeviceTelemetryState(
    // Battery & Power (Real BatteryManager + PowerManager)
    val batteryPercent: Int = 88,
    val isCharging: Boolean = false,
    val chargeSource: String = "Battery",
    val batteryTempC: Float = 29.0f,
    val isPowerSaveMode: Boolean = false,
    val batteryStatusLabel: String = "Reading battery...",

    // Storage & RAM (Real StatFs + ActivityManager)
    val storageTotalGb: Int = 64,
    val storageUsedGb: Int = 32,
    val storageFreeGb: Int = 32,
    val storageUsedPercent: Int = 50,
    val ramTotalGb: Float = 8.0f,
    val ramUsedGb: Float = 4.0f,
    val ramFreeGb: Float = 4.0f,
    val ramUsedPercent: Int = 50,

    // Audio / Media (Real AudioManager)
    val isDeviceMusicActive: Boolean = false,
    val mediaVolumePercent: Int = 60,
    val activeAudioOutputLabel: String = "Speaker",

    // Live Date & Calendar (Real Calendar + CalendarContract)
    val currentDateLabel: String = "",
    val currentMonthHeader: String = "",
    val currentMonthShort: String = "",
    val currentDayOfWeekShort: String = "",
    val currentDayOfMonth: Int = 1,
    val calendarWeekRows: List<List<CalendarGridDay>> = emptyList(),
    val calendarPermissionGranted: Boolean = false,
    val upcomingEvents: List<DeviceCalendarEvent> = emptyList(),

    // Live Weather (Real LocationManager + Open-Meteo API)
    val locationPermissionGranted: Boolean = false,
    val weatherLoaded: Boolean = false,
    val weatherCity: String = "Local",
    val weatherTempC: Int = 20,
    val weatherCondition: String = "Syncing...",
    val weatherCode: Int = 1,
    val weatherHighC: Int = 23,
    val weatherLowC: Int = 15,
    val weatherFeelsLikeC: Int = 20,
    val weatherHumidityPct: Int = 50,
    val weatherUvIndex: Int = 2,
    val hourlyForecast: List<HourlyWeatherPoint> = emptyList(),
    val dailyForecast: List<DailyWeatherPoint> = emptyList(),

    // Live World Clocks (Real TimeZone)
    val localTimeFormatted: String = "12:00",
    val localTimeZoneId: String = "UTC",
    val worldClocks: List<WorldClockCity> = emptyList(),

    // Last Sync Info
    val lastSyncedLabel: String = "Auto-synced",
)

data class CalendarGridDay(
    val dayNumber: String,
    val isCurrentMonth: Boolean,
    val isToday: Boolean,
    val hasEvent: Boolean,
)

data class ChecklistItemState(
    val id: Int,
    val text: String,
    val isDone: Boolean,
    val sourceLabel: String = "Manual",
    val isAutoSynced: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

data class NotesSyncState(
    val listTitle: String = "My Checklist",
    val listSubtitle: String = "",
    val items: List<ChecklistItemState> = emptyList(),
    val linkedFileUri: String = "",
    val linkedFileName: String = "",
    val notificationAccessGranted: Boolean = false,
    val lastSyncedLabel: String = "",
) {
    val doneCount: Int
        get() = items.count { it.isDone }

    val totalCount: Int
        get() = items.size

    val progressFraction: Float
        get() = if (items.isEmpty()) 0f else doneCount.toFloat() / items.size.toFloat()

    val hasLinkedFile: Boolean
        get() = linkedFileUri.isNotBlank()
}

data class MusicPlaybackState(
    val trackIndex: Int = 0,
    val title: String = "Velvet Horizon",
    val artist: String = "Sora Miyake",
    val albumArtUrl: String = LumioImageUrls.ALBUM_VELVET_HORIZON,
    val albumArtBitmap: android.graphics.Bitmap? = null,
    val qualityBadge: String = "Lossless · 24-bit",
    val sourceAppLabel: String = "Lumio Hi-Fi",
    val isExternalSession: Boolean = false,
    val mediaSyncPermissionGranted: Boolean = false,
    val isPlaying: Boolean = false,
    val isFavorite: Boolean = true,
    val isShuffle: Boolean = false,
    val progressFraction: Float = 0.38f,
    val elapsedLabel: String = "1:24",
    val totalLabel: String = "3:42",
)

enum class DeliveryStage(
    val displayLabel: String,
    val shortLabel: String,
    val defaultProgress: Int,
    val stepIndex: Int,
    val urgencyRank: Int,
) {
    ORDERED("Ordered", "Ordered", 20, 0, 3),
    SHIPPED("Shipped", "Shipped", 45, 1, 2),
    IN_TRANSIT("In transit", "In transit", 68, 1, 1),
    OUT_FOR_DELIVERY("Out for delivery", "Out today", 85, 2, 0),
    DELIVERED("Delivered", "✓ Delivered", 100, 3, 4);

    fun nextStage(): DeliveryStage = when (this) {
        ORDERED -> SHIPPED
        SHIPPED -> IN_TRANSIT
        IN_TRANSIT -> OUT_FOR_DELIVERY
        OUT_FOR_DELIVERY -> DELIVERED
        DELIVERED -> DELIVERED
    }
}

data class DeliveryTimelineEvent(
    val label: String,
    val timeLabel: String,
)

data class TrackedDelivery(
    val id: String,
    val itemTitle: String,
    val carrierOrApp: String,
    val sourcePackage: String = "",
    val stage: DeliveryStage = DeliveryStage.ORDERED,
    val progressPercent: Int = stage.defaultProgress,
    val etaLabel: String = "Today",
    val statusDetail: String = "",
    val trackingCode: String = "",
    val isAutoDetected: Boolean = false,
    val isPinned: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val events: List<DeliveryTimelineEvent> = emptyList(),
)

data class DeliverySyncState(
    val deliveries: List<TrackedDelivery> = emptyList(),
    val notificationAccessGranted: Boolean = false,
) {
    val activeCount: Int
        get() = deliveries.count { it.stage != DeliveryStage.DELIVERED }

    val totalCount: Int
        get() = deliveries.size

    val primaryDelivery: TrackedDelivery?
        get() = deliveries.firstOrNull { it.isPinned }
            ?: deliveries.firstOrNull { it.stage != DeliveryStage.DELIVERED }
            ?: deliveries.firstOrNull()
}

