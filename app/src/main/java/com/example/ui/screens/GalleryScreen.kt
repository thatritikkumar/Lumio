package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.WidgetCategory
import com.example.model.WidgetSize
import com.example.model.WidgetSurfaceTheme
import com.example.model.WidgetType
import com.example.ui.components.LumioLogoMark
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.widgets.LumioWidgetCard
import com.example.viewmodel.LumioUiState

@Composable
fun GalleryScreen(
    uiState: LumioUiState,
    onToggleAppTheme: () -> Unit,
    onSelectPreset: (WidgetSurfaceTheme) -> Unit,
    onSelectCategory: (WidgetCategory) -> Unit,
    onToggleMusicPlay: () -> Unit,
    onToggleMusicFavorite: () -> Unit,
    onToggleChecklistItem: (Int) -> Unit,
    onToggleHabitDay: (Int) -> Unit,
    onOpenWidgetInStudio: (WidgetType, WidgetSize) -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val isGlassPreset = uiState.galleryPreset == WidgetSurfaceTheme.GLASS

    val visibleWidgets = remember(uiState.selectedCategory) {
        if (uiState.selectedCategory == WidgetCategory.ALL) {
            WidgetType.entries
        } else {
            WidgetType.entries.filter { it.category == uiState.selectedCategory }
        }
    }

    val backgroundModifier = if (isGlassPreset) {
        if (isDark) {
            Modifier.background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF062C22).copy(alpha = 0.72f),
                        MaterialTheme.colorScheme.surface,
                        Color(0xFF082E2D).copy(alpha = 0.72f),
                    )
                )
            )
        } else {
            Modifier.background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFD1FAE5).copy(alpha = 0.72f),
                        MaterialTheme.colorScheme.surface,
                        Color(0xFFCCFBF1).copy(alpha = 0.65f),
                    )
                )
            )
        }
    } else {
        Modifier.background(MaterialTheme.colorScheme.surface)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(backgroundModifier),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // Minimal Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LumioLogoMark(modifier = Modifier.size(36.dp))
                    Text(
                        text = "Lumio",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable(onClick = onToggleAppTheme)
                        .testTag("gallery_theme_toggle")
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Toggle Light or Dark theme",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (isDark) "Light" else "Dark",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            // 4-Theme Preset Strip + Category Chips
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 4-Theme Preset Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    WidgetSurfaceTheme.entries.forEach { preset ->
                        val selected = uiState.galleryPreset == preset
                        val label = if (preset == WidgetSurfaceTheme.TONAL) "Tonal" else preset.displayName
                        val pillBg by animateColorAsState(
                            targetValue = if (selected) {
                                if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh
                                else MaterialTheme.colorScheme.surfaceContainerLowest
                            } else {
                                Color.Transparent
                            },
                            label = "presetBg",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(CircleShape)
                                .background(pillBg)
                                .clickable { onSelectPreset(preset) }
                                .testTag("preset_${preset.name.lowercase()}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Category Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 8.dp),
                ) {
                    items(WidgetCategory.entries) { category ->
                        val selected = uiState.selectedCategory == category
                        val chipBg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainer,
                            label = "catBg",
                        )
                        val chipFg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface,
                            label = "catFg",
                        )
                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(CircleShape)
                                .background(chipBg)
                                .clickable { onSelectCategory(category) }
                                .testTag("category_${category.name.lowercase()}")
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = chipFg,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

            // Scrollable 14 Widget Groups (42 total widget previews)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    start = 24.dp,
                    end = 24.dp,
                    top = 18.dp,
                    bottom = 112.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                items(visibleWidgets, key = { it.name }) { widgetType ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = widgetType.numberCode,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = widgetType.fullName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = "2×2 · 4×2 · 4×4",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        // 2x2 Variant
                        LumioWidgetCard(
                            widgetType = widgetType,
                            size = WidgetSize.SIZE_2X2,
                            surfaceTheme = uiState.galleryPreset,
                            accent = widgetType.defaultAccent,
                            telemetry = uiState.telemetry,
                            musicState = uiState.musicState,
                            checklistItems = uiState.checklistItems,
                            habitDays = uiState.habitDaysCompleted,
                            onToggleMusicPlay = onToggleMusicPlay,
                            onToggleMusicFavorite = onToggleMusicFavorite,
                            onToggleChecklistItem = onToggleChecklistItem,
                            onToggleHabitDay = onToggleHabitDay,
                            onCardClick = { onOpenWidgetInStudio(widgetType, WidgetSize.SIZE_2X2) },
                        )

                        // 4x2 Variant
                        LumioWidgetCard(
                            widgetType = widgetType,
                            size = WidgetSize.SIZE_4X2,
                            surfaceTheme = uiState.galleryPreset,
                            accent = widgetType.defaultAccent,
                            telemetry = uiState.telemetry,
                            musicState = uiState.musicState,
                            checklistItems = uiState.checklistItems,
                            habitDays = uiState.habitDaysCompleted,
                            onToggleMusicPlay = onToggleMusicPlay,
                            onToggleMusicFavorite = onToggleMusicFavorite,
                            onToggleChecklistItem = onToggleChecklistItem,
                            onToggleHabitDay = onToggleHabitDay,
                            onCardClick = { onOpenWidgetInStudio(widgetType, WidgetSize.SIZE_4X2) },
                        )

                        // 4x4 Variant
                        LumioWidgetCard(
                            widgetType = widgetType,
                            size = WidgetSize.SIZE_4X4,
                            surfaceTheme = uiState.galleryPreset,
                            accent = widgetType.defaultAccent,
                            telemetry = uiState.telemetry,
                            musicState = uiState.musicState,
                            checklistItems = uiState.checklistItems,
                            habitDays = uiState.habitDaysCompleted,
                            onToggleMusicPlay = onToggleMusicPlay,
                            onToggleMusicFavorite = onToggleMusicFavorite,
                            onToggleChecklistItem = onToggleChecklistItem,
                            onToggleHabitDay = onToggleHabitDay,
                            onCardClick = { onOpenWidgetInStudio(widgetType, WidgetSize.SIZE_4X4) },
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    }
                }
            }
        }
    }
}
