package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FilterDrama
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.WidgetAccent
import com.example.model.WidgetSize
import com.example.model.WidgetSurfaceTheme
import com.example.model.WidgetType
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentRose
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.widgets.LumioWidgetCard
import com.example.viewmodel.LumioUiState

@Composable
fun StudioScreen(
    uiState: LumioUiState,
    onBackToGallery: () -> Unit,
    onToggleAppTheme: () -> Unit,
    onSelectSize: (WidgetSize) -> Unit,
    onSelectSurface: (WidgetSurfaceTheme) -> Unit,
    onSelectAccent: (WidgetAccent) -> Unit,
    onToggleMusicPlay: () -> Unit,
    onToggleMusicFavorite: () -> Unit,
    onMusicPrevious: () -> Unit = {},
    onMusicNext: () -> Unit = {},
    onToggleMusicShuffle: () -> Unit = {},
    onToggleChecklistItem: (Int) -> Unit,
    onToggleHabitDay: (Int) -> Unit,
    onOpenNotificationAccess: () -> Unit = {},
    onManageDeliveries: () -> Unit = {},
    onManageNotes: () -> Unit = {},
    onPinToHome: () -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val draft = uiState.studioDraft

    val headerButtonBg = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }

    val stageGradient = if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF10B981).copy(alpha = 0.10f),
                MaterialTheme.colorScheme.surfaceContainer,
                Color(0xFF134E4A).copy(alpha = 0.22f),
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF10B981).copy(alpha = 0.10f),
                MaterialTheme.colorScheme.surfaceContainerLow,
                Color(0xFF14B8A6).copy(alpha = 0.10f),
            )
        )
    }

    val stageBadgeBg = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // Minimal Editorial Header (matches Lumio___Widget_Studio.html)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .shadow(2.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.08f))
                        .clip(CircleShape)
                        .background(headerButtonBg)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), CircleShape)
                        .clickable(onClick = onBackToGallery)
                        .testTag("studio_back_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Gallery",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Widget Studio",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "LIVE CUSTOMIZER",
                        fontFamily = MonoFontFamily,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.8.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .shadow(2.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.08f))
                        .clip(CircleShape)
                        .background(headerButtonBg)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), CircleShape)
                        .clickable(onClick = onToggleAppTheme)
                        .testTag("studio_theme_toggle"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Toggle app theme",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

            // Main Studio Controls (exact section order & proportions as reference HTML)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 18.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // Centered Widget Heading Pill
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        modifier = Modifier
                            .shadow(2.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.06f))
                            .clip(CircleShape)
                            .background(headerButtonBg)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), CircleShape)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = draft.widgetType.headingIcon(),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = draft.widgetType.shortName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                // Atmospheric Preview Stage with 16dp Dot Grid (minHeight = 268.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 268.dp)
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            )
                        )
                        .clip(RoundedCornerShape(24.dp))
                        .background(stageGradient)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(24.dp)),
                ) {
                    val dotColor = if (isDark) {
                        Color(0xFFAFF5D3).copy(alpha = 0.12f)
                    } else {
                        Color(0xFF0D5A41).copy(alpha = 0.14f)
                    }
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val step = 16.dp.toPx()
                        var x = step / 2f
                        while (x < size.width) {
                            var y = step / 2f
                            while (y < size.height) {
                                drawCircle(
                                    color = dotColor,
                                    radius = 1.dp.toPx(),
                                    center = Offset(x, y),
                                )
                                y += step
                            }
                            x += step
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 268.dp)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Top spec & Live badges
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(stageBadgeBg)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = "${draft.widgetSize.displayLabel} · ${draft.surfaceTheme.displayName}",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(stageBadgeBg)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF10B981)),
                                )
                                Text(
                                    text = "Live",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.5.sp,
                                    color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF065F46),
                                )
                            }
                        }

                        // Centered Live Preview Widget with smooth size transitions
                        AnimatedContent(
                            targetState = draft.widgetSize,
                            transitionSpec = {
                                (fadeIn(tween(180)) + scaleIn(
                                    initialScale = 0.96f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                )) togetherWith (fadeOut(tween(110)) + scaleOut(
                                    targetScale = 0.96f,
                                    animationSpec = tween(110),
                                ))
                            },
                            contentAlignment = Alignment.Center,
                            label = "studioWidgetSizeTransition",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 4.dp),
                        ) { targetSize ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                LumioWidgetCard(
                                    widgetType = draft.widgetType,
                                    size = targetSize,
                                    surfaceTheme = draft.surfaceTheme,
                                    accent = draft.accent,
                                    telemetry = uiState.telemetry,
                                    musicState = uiState.musicState,
                                    checklistItems = uiState.checklistItems,
                                    habitDays = uiState.habitDaysCompleted,
                                    deliveryState = uiState.deliveryState,
                                    notesState = uiState.notesState,
                                    cornerRadius = 24.dp,
                                    opacityFraction = 1f,
                                    customTitle = draft.customTitle,
                                    onToggleMusicPlay = onToggleMusicPlay,
                                    onToggleMusicFavorite = onToggleMusicFavorite,
                                    onMusicPrevious = onMusicPrevious,
                                    onMusicNext = onMusicNext,
                                    onToggleMusicShuffle = onToggleMusicShuffle,
                                    onToggleChecklistItem = onToggleChecklistItem,
                                    onToggleHabitDay = onToggleHabitDay,
                                    onOpenNotificationAccess = onOpenNotificationAccess,
                                    onManageDeliveries = onManageDeliveries,
                                    onManageNotes = onManageNotes,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(1.dp))
                    }
                }

                // Grid Ratio Segmented Control ("Widget Size" + "358 × 168 px")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "WIDGET SIZE",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.8.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = draft.widgetSize.dimensionsLabel,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        WidgetSize.entries.forEach { sz ->
                            val selected = draft.widgetSize == sz
                            val pillBg by animateColorAsState(
                                targetValue = if (selected) {
                                    if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh
                                    else MaterialTheme.colorScheme.surfaceContainerLowest
                                } else {
                                    Color.Transparent
                                },
                                label = "sizeBg",
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .then(
                                        if (selected) Modifier.shadow(1.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.08f))
                                        else Modifier
                                    )
                                    .clip(CircleShape)
                                    .background(pillBg)
                                    .clickable { onSelectSize(sz) }
                                    .testTag("studio_size_${sz.name.lowercase()}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = sz.displayLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Surface Theme Swatches ("Surface Material")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "SURFACE MATERIAL",
                        fontFamily = MonoFontFamily,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.8.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SurfaceMaterialTile(
                            theme = WidgetSurfaceTheme.LIGHT,
                            selected = draft.surfaceTheme == WidgetSurfaceTheme.LIGHT,
                            isDark = isDark,
                            swatchBrush = Brush.linearGradient(listOf(Color.White, Color.White)),
                            swatchBorder = Color(0xFFE2E8F0),
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectSurface(WidgetSurfaceTheme.LIGHT) },
                        )
                        SurfaceMaterialTile(
                            theme = WidgetSurfaceTheme.DARK,
                            selected = draft.surfaceTheme == WidgetSurfaceTheme.DARK,
                            isDark = isDark,
                            swatchBrush = Brush.linearGradient(listOf(Color(0xFF0B0F0D), Color(0xFF0B0F0D))),
                            swatchBorder = Color.White.copy(alpha = 0.20f),
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectSurface(WidgetSurfaceTheme.DARK) },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SurfaceMaterialTile(
                            theme = WidgetSurfaceTheme.GLASS,
                            selected = draft.surfaceTheme == WidgetSurfaceTheme.GLASS,
                            isDark = isDark,
                            swatchBrush = Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.92f), Color(0xFFA7F3D0).copy(alpha = 0.72f))
                            ),
                            swatchBorder = Color(0xFF34D399).copy(alpha = 0.40f),
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectSurface(WidgetSurfaceTheme.GLASS) },
                        )
                        SurfaceMaterialTile(
                            theme = WidgetSurfaceTheme.TONAL,
                            selected = draft.surfaceTheme == WidgetSurfaceTheme.TONAL,
                            isDark = isDark,
                            swatchBrush = Brush.linearGradient(listOf(Color(0xFFCAE6D6), Color(0xFFCAE6D6))),
                            swatchBorder = Color(0xFF047857).copy(alpha = 0.20f),
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectSurface(WidgetSurfaceTheme.TONAL) },
                        )
                    }
                }

                // Accent Color Row + Primary Action ("Add to Home")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AccentDot(
                            color = AccentEmerald,
                            selected = draft.accent == WidgetAccent.EMERALD,
                            ringGapColor = MaterialTheme.colorScheme.surface,
                            testTag = "accent_emerald",
                            onClick = { onSelectAccent(WidgetAccent.EMERALD) },
                        )
                        AccentDot(
                            color = AccentIndigo,
                            selected = draft.accent == WidgetAccent.INDIGO,
                            ringGapColor = MaterialTheme.colorScheme.surface,
                            testTag = "accent_indigo",
                            onClick = { onSelectAccent(WidgetAccent.INDIGO) },
                        )
                        AccentDot(
                            color = AccentAmber,
                            selected = draft.accent == WidgetAccent.AMBER,
                            ringGapColor = MaterialTheme.colorScheme.surface,
                            testTag = "accent_amber",
                            onClick = { onSelectAccent(WidgetAccent.AMBER) },
                        )
                        AccentDot(
                            color = AccentRose,
                            selected = draft.accent == WidgetAccent.ROSE,
                            ringGapColor = MaterialTheme.colorScheme.surface,
                            testTag = "accent_rose",
                            onClick = { onSelectAccent(WidgetAccent.ROSE) },
                        )
                    }

                    Button(
                        onClick = onPinToHome,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("studio_pin_button"),
                    ) {
                        Icon(
                            imageVector = if (draft.isPinnedSuccess) Icons.Rounded.Check else Icons.Rounded.AddToHomeScreen,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (draft.isPinnedSuccess) "Added to Home" else "Add to Home",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private fun WidgetType.headingIcon(): ImageVector = when (this) {
    WidgetType.MUSIC_GLASS -> Icons.Rounded.MusicNote
    WidgetType.TRACK_HUB, WidgetType.DELIVERY -> Icons.Rounded.LocalShipping
    WidgetType.HABIT -> Icons.Rounded.Verified
    WidgetType.AGENDA, WidgetType.CALENDAR, WidgetType.DAY_PLANNER -> Icons.Rounded.CalendarMonth
    WidgetType.WEATHER_PREMIUM, WidgetType.FORECAST -> Icons.Rounded.FilterDrama
    WidgetType.BATTERY -> Icons.Rounded.Bolt
    WidgetType.STORAGE -> Icons.Rounded.Storage
    WidgetType.NOTES -> Icons.Rounded.EditNote
    WidgetType.COUNTDOWN -> Icons.Rounded.FlightTakeoff
    WidgetType.WORLD_CLOCK -> Icons.Rounded.Schedule
}

@Composable
private fun SurfaceMaterialTile(
    theme: WidgetSurfaceTheme,
    selected: Boolean,
    isDark: Boolean,
    swatchBrush: Brush,
    swatchBorder: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val cardBg = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }

    Row(
        modifier = modifier
            .then(
                if (selected) Modifier.shadow(2.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = 0.08f))
                else Modifier
            )
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .testTag("studio_surface_${theme.name.lowercase()}")
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(swatchBrush)
                    .border(1.dp, swatchBorder, CircleShape),
            )
            Column {
                Text(
                    text = theme.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = theme.subtitle,
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = if (selected) "Selected" else null,
            tint = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun AccentDot(
    color: Color,
    selected: Boolean,
    ringGapColor: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .border(2.dp, color, CircleShape)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(ringGapColor)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
