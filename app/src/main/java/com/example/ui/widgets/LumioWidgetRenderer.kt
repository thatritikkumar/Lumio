package com.example.ui.widgets

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.ChecklistItemState
import com.example.model.DeliverySyncState
import com.example.model.DeviceTelemetryState
import com.example.model.MusicPlaybackState
import com.example.model.NotesSyncState
import com.example.model.WidgetAccent
import com.example.model.WidgetSize
import com.example.model.WidgetSurfaceTheme
import com.example.model.WidgetType
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.resolveWidgetSurfacePalette

@Composable
fun LumioWidgetCard(
    widgetType: WidgetType,
    size: WidgetSize,
    surfaceTheme: WidgetSurfaceTheme,
    accent: WidgetAccent,
    telemetry: DeviceTelemetryState,
    musicState: MusicPlaybackState,
    checklistItems: List<ChecklistItemState>,
    habitDays: List<Boolean>,
    deliveryState: DeliverySyncState = DeliverySyncState(),
    notesState: NotesSyncState = NotesSyncState(items = checklistItems),
    cornerRadius: Dp = 24.dp,
    opacityFraction: Float = 1f,
    customTitle: String? = null,
    onToggleMusicPlay: () -> Unit = {},
    onToggleMusicFavorite: () -> Unit = {},
    onMusicPrevious: () -> Unit = {},
    onMusicNext: () -> Unit = {},
    onToggleMusicShuffle: () -> Unit = {},
    onToggleChecklistItem: (Int) -> Unit = {},
    onToggleHabitDay: (Int) -> Unit = {},
    onOpenNotificationAccess: () -> Unit = {},
    onManageDeliveries: () -> Unit = {},
    onManageNotes: () -> Unit = {},
    onCardClick: (() -> Unit)? = null,
) {
    val appDark = LocalIsDarkTheme.current
    val palette = resolveWidgetSurfacePalette(
        surfaceTheme = surfaceTheme,
        appDarkTheme = appDark,
        opacityFraction = opacityFraction,
    )
    val isGlass = surfaceTheme == WidgetSurfaceTheme.GLASS

    when (widgetType) {
        WidgetType.MUSIC_GLASS -> MusicGlassWidget(
            size = size,
            palette = palette,
            accent = accent,
            isGlass = isGlass,
            cornerRadius = cornerRadius,
            musicState = musicState,
            customTitle = customTitle,
            onTogglePlay = onToggleMusicPlay,
            onToggleFavorite = onToggleMusicFavorite,
            onPrevious = onMusicPrevious,
            onNext = onMusicNext,
            onToggleShuffle = onToggleMusicShuffle,
            onCardClick = onCardClick,
        )

        WidgetType.TRACK_HUB -> TrackHubWidget(
            size = size,
            palette = palette,
            accent = accent,
            isGlass = isGlass,
            cornerRadius = cornerRadius,
            deliveryState = deliveryState,
            onOpenNotificationAccess = onOpenNotificationAccess,
            onManageDeliveries = onManageDeliveries,
            onCardClick = onCardClick,
        )

        WidgetType.DELIVERY -> DeliveryWidget(
            size = size,
            palette = palette,
            accent = accent,
            isGlass = isGlass,
            cornerRadius = cornerRadius,
            deliveryState = deliveryState,
            onOpenNotificationAccess = onOpenNotificationAccess,
            onManageDeliveries = onManageDeliveries,
            onCardClick = onCardClick,
        )

        WidgetType.HABIT -> HabitWidget(
            size = size,
            palette = palette,
            accent = accent,
            isGlass = isGlass,
            cornerRadius = cornerRadius,
            habitDays = habitDays,
            onToggleDay = onToggleHabitDay,
            onCardClick = onCardClick,
        )

        WidgetType.AGENDA -> AgendaWidget(
            size = size,
            palette = palette,
            isGlass = isGlass,
            cornerRadius = cornerRadius,
            telemetry = telemetry,
            onCardClick = onCardClick,
        )

        WidgetType.CALENDAR -> CalendarWidget(
            size = size,
            palette = palette,
            isGlass = isGlass,
            cornerRadius = cornerRadius,
            telemetry = telemetry,
            onCardClick = onCardClick,
        )

        WidgetType.DAY_PLANNER -> DayPlannerWidget(
            size = size,
            palette = palette,
            isGlass = isGlass,
            cornerRadius = cornerRadius,
            telemetry = telemetry,
            onCardClick = onCardClick,
        )

        WidgetType.WEATHER_PREMIUM -> WeatherPremiumWidget(
            size = size,
            cornerRadius = cornerRadius,
            telemetry = telemetry,
            onCardClick = onCardClick,
        )

        WidgetType.FORECAST -> ForecastWidget(
            size = size,
            palette = palette,
            isGlass = isGlass,
            cornerRadius = cornerRadius,
            telemetry = telemetry,
            onCardClick = onCardClick,
        )

        WidgetType.BATTERY -> BatteryWidget(
            size = size,
            palette = palette,
            accent = accent,
            isGlass = isGlass,
            cornerRadius = cornerRadius,
            telemetry = telemetry,
            onCardClick = onCardClick,
        )

        WidgetType.STORAGE -> StorageWidget(
            size = size,
            palette = palette,
            accent = accent,
            isGlass = isGlass,
            cornerRadius = cornerRadius,
            telemetry = telemetry,
            onCardClick = onCardClick,
        )

        WidgetType.NOTES -> NotesWidget(
            size = size,
            palette = palette,
            isGlass = isGlass,
            cornerRadius = cornerRadius,
            notesState = notesState,
            onToggleItem = onToggleChecklistItem,
            onOpenNotificationAccess = onOpenNotificationAccess,
            onManageNotes = onManageNotes,
            onCardClick = onCardClick,
        )

        WidgetType.COUNTDOWN -> CountdownWidget(
            size = size,
            cornerRadius = cornerRadius,
            telemetry = telemetry,
            onCardClick = onCardClick,
        )

        WidgetType.WORLD_CLOCK -> WorldClockWidget(
            size = size,
            palette = palette,
            isGlass = isGlass,
            cornerRadius = cornerRadius,
            telemetry = telemetry,
            onCardClick = onCardClick,
        )
    }
}
