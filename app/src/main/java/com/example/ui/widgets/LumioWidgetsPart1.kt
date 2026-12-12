package com.example.ui.widgets

import android.graphics.Bitmap
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DeliveryStage
import com.example.model.DeliverySyncState
import com.example.model.DeviceTelemetryState
import com.example.model.LumioImageUrls
import com.example.model.MusicPlaybackState
import com.example.model.TrackedDelivery
import com.example.model.WidgetAccent
import com.example.model.WidgetSize
import com.example.ui.components.LumioNetworkImage
import com.example.ui.components.LumioWidgetCardContainer
import com.example.ui.theme.AccentAmberDarkText
import com.example.ui.theme.AccentAmberLight
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.AccentVioletLight
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WidgetSurfacePalette
import com.example.ui.theme.resolvePillBg
import com.example.ui.theme.resolvePrimaryColor
import com.example.ui.theme.resolveTextColor

@Composable
internal fun WidgetBadgePill(
    text: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
internal fun WidgetInnerBox(
    palette: WidgetSurfacePalette,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(palette.innerSurface)
            .border(1.dp, palette.border, RoundedCornerShape(cornerRadius)),
    ) {
        content()
    }
}

@Composable
internal fun CircularProgressRing(
    progress: Float,
    accentColor: Color,
    trackColor: Color,
    size: Dp,
    strokeWidth: Dp = 4.dp,
    centerContent: @Composable () -> Unit,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "ringProgress",
    )
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = accentColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round),
            )
        }
        centerContent()
    }
}

@Composable
private fun MusicArtworkBox(
    albumArtBitmap: Bitmap?,
    artUrl: String,
    contentDescription: String,
    size: Dp,
    cornerRadius: Dp,
) {
    val shape = RoundedCornerShape(cornerRadius)
    if (albumArtBitmap != null && !albumArtBitmap.isRecycled) {
        val imageBitmap = remember(albumArtBitmap) { albumArtBitmap.asImageBitmap() }
        Image(
            bitmap = imageBitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(shape),
        )
    } else {
        LumioNetworkImage(
            url = artUrl,
            contentDescription = contentDescription,
            modifier = Modifier.size(size),
            shape = shape,
        )
    }
}

// 01. Lumio Music Glass
@Composable
fun MusicGlassWidget(
    size: WidgetSize,
    palette: WidgetSurfacePalette,
    accent: WidgetAccent,
    isGlass: Boolean,
    cornerRadius: Dp,
    musicState: MusicPlaybackState,
    customTitle: String?,
    onTogglePlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    onToggleShuffle: () -> Unit = {},
    onCardClick: (() -> Unit)?,
) {
    val accentPrimary = when (accent) {
        WidgetAccent.EMERALD -> Color(0xFF059669)
        WidgetAccent.INDIGO -> Color(0xFF4F46E5)
        WidgetAccent.AMBER -> Color(0xFFF59E0B)
        WidgetAccent.ROSE -> Color(0xFFE11D48)
    }
    val accentText = accent.resolveTextColor(palette.isDarkSurface)
    val accentPillBg = accent.resolvePillBg()
    val displayTitle = customTitle?.takeIf { it.isNotBlank() && it != "Music Glass" } ?: musicState.title
    val artUrl = musicState.albumArtUrl.ifBlank { LumioImageUrls.ALBUM_VELVET_HORIZON }
    val animatedProgress by animateFloatAsState(
        targetValue = musicState.progressFraction.coerceIn(0.04f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "musicProgress",
    )

    when (size) {
        WidgetSize.SIZE_2X2 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier.size(168.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MusicArtworkBox(
                            albumArtBitmap = musicState.albumArtBitmap,
                            artUrl = artUrl,
                            contentDescription = displayTitle,
                            size = 44.dp,
                            cornerRadius = 12.dp,
                        )
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(accentPrimary)
                                .clickable { onTogglePlay() }
                                .testTag("music_play_2x2"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (musicState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (musicState.isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Column {
                        WidgetBadgePill(
                            text = if (musicState.isExternalSession) musicState.sourceAppLabel else musicState.qualityBadge,
                            bgColor = accentPillBg,
                            textColor = accentText,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = musicState.artist,
                            fontSize = 11.sp,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(palette.trackBackground),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(accentPrimary),
                        )
                    }
                }
            }
        }

        WidgetSize.SIZE_4X2 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (musicState.isExternalSession) "NOW PLAYING · 4×2" else "GLASS AUDIO · 4×2",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.5.sp,
                            color = palette.textSubtle,
                        )
                        WidgetBadgePill(
                            text = if (musicState.isExternalSession) {
                                musicState.sourceAppLabel
                            } else if (musicState.isPlaying) {
                                "Playing"
                            } else {
                                "Spatial Hi-Fi"
                            },
                            bgColor = palette.pillBackground,
                            textColor = palette.textSecondary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MusicArtworkBox(
                            albumArtBitmap = musicState.albumArtBitmap,
                            artUrl = artUrl,
                            contentDescription = displayTitle,
                            size = 52.dp,
                            cornerRadius = 16.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (musicState.isExternalSession) {
                                    musicState.artist
                                } else {
                                    "${musicState.artist} · ${musicState.qualityBadge}"
                                },
                                fontSize = 12.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onPrevious)
                                    .testTag("music_prev_4x2"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(accentPrimary)
                                    .clickable { onTogglePlay() }
                                    .testTag("music_play_4x2"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (musicState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (musicState.isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onNext)
                                    .testTag("music_next_4x2"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Next",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = musicState.elapsedLabel,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.5.sp,
                            color = palette.textSubtle,
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(palette.trackBackground),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedProgress)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(accentPrimary),
                            )
                        }
                        Text(
                            text = musicState.totalLabel,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.5.sp,
                            color = palette.textSubtle,
                        )
                    }
                }
            }
        }

        WidgetSize.SIZE_4X4 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 264.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 264.dp)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (musicState.isExternalSession) "NOW PLAYING · 4×4" else "GLASS AUDIO · 4×4",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.5.sp,
                            color = palette.textSubtle,
                        )
                        WidgetBadgePill(
                            text = if (musicState.isExternalSession) {
                                musicState.sourceAppLabel
                            } else if (musicState.isPlaying) {
                                "Playing Live"
                            } else {
                                "Spatial Hi-Fi"
                            },
                            bgColor = palette.pillBackground,
                            textColor = palette.textSecondary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        MusicArtworkBox(
                            albumArtBitmap = musicState.albumArtBitmap,
                            artUrl = artUrl,
                            contentDescription = displayTitle,
                            size = 80.dp,
                            cornerRadius = 18.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            WidgetBadgePill(
                                text = musicState.qualityBadge,
                                bgColor = accentPillBg,
                                textColor = accentText,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (musicState.isExternalSession) {
                                    musicState.artist
                                } else {
                                    "${musicState.artist} · 96 kHz"
                                },
                                fontSize = 12.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(palette.trackBackground),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedProgress)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(accentPrimary),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(musicState.elapsedLabel, fontFamily = MonoFontFamily, fontSize = 11.sp, color = palette.textSubtle)
                            Text(musicState.totalLabel, fontFamily = MonoFontFamily, fontSize = 11.sp, color = palette.textSubtle)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (musicState.isShuffle) accentPillBg else Color.Transparent)
                                .clickable { onToggleShuffle() }
                                .testTag("music_shuffle_4x4"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (musicState.isShuffle) accentPrimary else palette.textSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onPrevious)
                                .testTag("music_prev_4x4"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = palette.textPrimary, modifier = Modifier.size(24.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(accentPrimary)
                                .clickable { onTogglePlay() }
                                .testTag("music_play_4x4"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (musicState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (musicState.isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onNext)
                                .testTag("music_next_4x4"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = palette.textPrimary, modifier = Modifier.size(24.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { onToggleFavorite() }
                                .testTag("music_fav_4x4"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (musicState.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = accentPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

// 02. Lumio Track Hub
@Composable
fun TrackHubWidget(
    size: WidgetSize,
    palette: WidgetSurfacePalette,
    accent: WidgetAccent,
    isGlass: Boolean,
    cornerRadius: Dp,
    deliveryState: DeliverySyncState = DeliverySyncState(),
    onOpenNotificationAccess: () -> Unit = {},
    onManageDeliveries: () -> Unit = {},
    onCardClick: (() -> Unit)?,
) {
    val accentText = accent.resolveTextColor(palette.isDarkSurface)
    val accentPillBg = accent.resolvePillBg()
    val blueText = if (palette.isDarkSurface) Color(0xFF93C5FD) else Color(0xFF1E40AF)
    val blueBg = AccentBlue.copy(alpha = 0.16f)
    val amberText = if (palette.isDarkSurface) AccentAmberLight else AccentAmberDarkText
    val amberBg = Color(0xFFF59E0B).copy(alpha = 0.16f)

    fun badgeColorsFor(stage: DeliveryStage): Pair<Color, Color> = when (stage) {
        DeliveryStage.OUT_FOR_DELIVERY -> accentPillBg to accentText
        DeliveryStage.IN_TRANSIT, DeliveryStage.SHIPPED -> blueBg to blueText
        DeliveryStage.ORDERED -> amberBg to amberText
        DeliveryStage.DELIVERED -> Color.Transparent to palette.textSecondary
    }

    val deliveries = deliveryState.deliveries
    val activeCount = deliveryState.activeCount
    val totalCount = deliveryState.totalCount
    val topOrder = deliveryState.primaryDelivery
    val syncGranted = deliveryState.notificationAccessGranted

    when (size) {
        WidgetSize.SIZE_2X2 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier.size(168.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("TRACK HUB", fontFamily = MonoFontFamily, fontSize = 10.sp, color = palette.textSubtle)
                        WidgetBadgePill(
                            text = if (totalCount > 0) "$activeCount" else if (syncGranted) "Live" else "Off",
                            bgColor = accentPillBg,
                            textColor = accentText,
                        )
                    }
                    if (topOrder == null) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "No Parcels",
                                fontFamily = DisplayFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                            )
                            Text(
                                text = if (syncGranted) "Listening for apps" else "Connect or add",
                                fontSize = 11.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        WidgetBadgePill(
                            text = if (syncGranted) "+ Add Order" else "Connect Apps",
                            bgColor = accentPillBg,
                            textColor = accentText,
                            modifier = Modifier
                                .clickable {
                                    if (syncGranted) onManageDeliveries() else onOpenNotificationAccess()
                                }
                                .testTag("track_hub_empty_cta_2x2"),
                        )
                    } else {
                        Column {
                            Text(
                                text = topOrder.carrierOrApp,
                                fontFamily = DisplayFontFamily,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            WidgetInnerBox(palette = palette, cornerRadius = 12.dp, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = topOrder.stage.shortLabel.uppercase(),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeColorsFor(topOrder.stage).second,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = topOrder.itemTitle,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        Text(
                            text = "$activeCount Active · $totalCount Total",
                            fontSize = 10.5.sp,
                            color = palette.textSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        WidgetSize.SIZE_4X2 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (totalCount > 0) "TRACK HUB · $totalCount ORDERS" else "TRACK HUB · LIVE SYNC",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.5.sp,
                            color = palette.textSubtle,
                        )
                        WidgetBadgePill(
                            text = when {
                                totalCount > 0 -> "$activeCount Active"
                                syncGranted -> "Listening"
                                else -> "Sync Apps"
                            },
                            bgColor = accentPillBg,
                            textColor = accentText,
                            modifier = if (!syncGranted) {
                                Modifier
                                    .clickable { onOpenNotificationAccess() }
                                    .testTag("track_hub_sync_pill_4x2")
                            } else {
                                Modifier
                            },
                        )
                    }
                    if (deliveries.isEmpty()) {
                        WidgetInnerBox(palette = palette, cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "No active deliveries yet",
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp),
                                        color = palette.textPrimary,
                                    )
                                    Text(
                                        text = if (syncGranted) {
                                            "Auto-syncing shopping, courier & food apps"
                                        } else {
                                            "Connect Notification Access or add manually"
                                        },
                                        fontSize = 11.sp,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (!syncGranted) {
                                        WidgetBadgePill(
                                            text = "Connect",
                                            bgColor = accentPillBg,
                                            textColor = accentText,
                                            modifier = Modifier
                                                .clickable { onOpenNotificationAccess() }
                                                .testTag("track_hub_connect_4x2"),
                                        )
                                    }
                                    WidgetBadgePill(
                                        text = "+ Add",
                                        bgColor = palette.pillBackground,
                                        textColor = palette.textPrimary,
                                        modifier = Modifier
                                            .clickable { onManageDeliveries() }
                                            .testTag("track_hub_add_4x2"),
                                    )
                                }
                            }
                        }
                    } else {
                        deliveries.take(2).forEach { order ->
                            val (bg, fg) = badgeColorsFor(order.stage)
                            ShipmentRow(
                                palette = palette,
                                title = order.itemTitle,
                                subtitle = "${order.carrierOrApp} · ${order.etaLabel}",
                                status = order.stage.displayLabel,
                                badgeBg = bg,
                                badgeText = fg,
                            )
                        }
                    }
                }
            }
        }

        WidgetSize.SIZE_4X4 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 264.dp),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = if (totalCount > 0) "TRACK HUB · $totalCount ORDERS" else "TRACK HUB · ALL APPS",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.5.sp,
                                color = palette.textSubtle,
                            )
                            Text(
                                text = "Active Shipments",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary,
                            )
                        }
                        WidgetBadgePill(
                            text = when {
                                totalCount > 0 -> "$activeCount Active"
                                syncGranted -> "Auto-Sync On"
                                else -> "Sync Apps"
                            },
                            bgColor = accentPillBg,
                            textColor = accentText,
                            modifier = if (!syncGranted) {
                                Modifier
                                    .clickable { onOpenNotificationAccess() }
                                    .testTag("track_hub_sync_pill_4x4")
                            } else {
                                Modifier
                            },
                        )
                    }
                    if (deliveries.isEmpty()) {
                        WidgetInnerBox(palette = palette, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 22.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "No deliveries detected yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                )
                                Text(
                                    text = if (syncGranted) {
                                        "Orders from Amazon, Flipkart, FedEx, DHL, Swiggy, Uber Eats & any other app will appear here automatically."
                                    } else {
                                        "Enable Notification Access to track deliveries from any shopping, courier, or food app — or add one manually."
                                    },
                                    fontSize = 12.sp,
                                    color = palette.textSecondary,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!syncGranted) {
                                        WidgetBadgePill(
                                            text = "Connect Apps",
                                            bgColor = accentPillBg,
                                            textColor = accentText,
                                            modifier = Modifier
                                                .clickable { onOpenNotificationAccess() }
                                                .testTag("track_hub_connect_4x4"),
                                        )
                                    }
                                    WidgetBadgePill(
                                        text = "+ Add Delivery",
                                        bgColor = palette.pillBackground,
                                        textColor = palette.textPrimary,
                                        modifier = Modifier
                                            .clickable { onManageDeliveries() }
                                            .testTag("track_hub_add_4x4"),
                                    )
                                }
                            }
                        }
                    } else {
                        deliveries.take(4).forEach { order ->
                            val (bg, fg) = badgeColorsFor(order.stage)
                            ShipmentRow(
                                palette = palette,
                                title = order.itemTitle,
                                subtitle = "${order.carrierOrApp} · ${order.etaLabel}",
                                status = if (order.stage == DeliveryStage.DELIVERED) "✓ Delivered" else order.stage.displayLabel,
                                badgeBg = bg,
                                badgeText = fg,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShipmentRow(
    palette: WidgetSurfacePalette,
    title: String,
    subtitle: String?,
    status: String,
    badgeBg: Color,
    badgeText: Color,
) {
    WidgetInnerBox(palette = palette, cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (subtitle == null) 8.dp else 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp), color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    Text(subtitle, fontSize = 11.5.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (badgeBg == Color.Transparent) {
                Text(status, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = badgeText)
            } else {
                WidgetBadgePill(status, badgeBg, badgeText)
            }
        }
    }
}

// 03. Lumio Delivery
@Composable
fun DeliveryWidget(
    size: WidgetSize,
    palette: WidgetSurfacePalette,
    accent: WidgetAccent,
    isGlass: Boolean,
    cornerRadius: Dp,
    deliveryState: DeliverySyncState = DeliverySyncState(),
    onOpenNotificationAccess: () -> Unit = {},
    onManageDeliveries: () -> Unit = {},
    onCardClick: (() -> Unit)?,
) {
    val accentPrimary = accent.resolvePrimaryColor(palette.isDarkSurface)
    val accentText = accent.resolveTextColor(palette.isDarkSurface)
    val accentPillBg = accent.resolvePillBg()

    val primary: TrackedDelivery? = deliveryState.primaryDelivery
    val syncGranted = deliveryState.notificationAccessGranted
    val progressFrac = ((primary?.progressPercent ?: 0) / 100f).coerceIn(0f, 1f)
    val pctLabel = "${primary?.progressPercent ?: 0}%"
    val stepIdx = primary?.stage?.stepIndex ?: -1

    @Composable
    fun StepperRow() {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = "${if (stepIdx >= 0) "●" else "○"} Ordered",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (stepIdx >= 0) accentText else palette.textSubtle,
            )
            Text(
                text = "${if (stepIdx >= 1) "●" else "○"} Shipped",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (stepIdx >= 1) accentText else palette.textSubtle,
            )
            Text(
                text = "${if (stepIdx >= 2) "●" else "○"} Out",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (stepIdx >= 2) accentText else palette.textSubtle,
            )
            Text(
                text = "${if (stepIdx >= 3) "●" else "○"} Delivered",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (stepIdx >= 3) accentText else palette.textSubtle,
            )
        }
    }

    when (size) {
        WidgetSize.SIZE_2X2 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier.size(168.dp),
            ) {
                Column(modifier = Modifier.fillMaxHeight().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = (primary?.carrierOrApp ?: "DELIVERY").uppercase().take(10),
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            color = palette.textSubtle,
                            maxLines = 1,
                        )
                        WidgetBadgePill(
                            text = if (primary != null) pctLabel else if (syncGranted) "Live" else "Sync",
                            bgColor = accentPillBg,
                            textColor = accentText,
                        )
                    }
                    if (primary == null) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Ready", fontFamily = DisplayFontFamily, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = accentText)
                            Text("No active order", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary, maxLines = 1)
                            Text(
                                text = if (syncGranted) "Listening to apps" else "Tap to connect",
                                fontSize = 10.5.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                            )
                        }
                        WidgetBadgePill(
                            text = if (syncGranted) "+ Add Order" else "Connect Apps",
                            bgColor = accentPillBg,
                            textColor = accentText,
                            modifier = Modifier
                                .clickable { if (syncGranted) onManageDeliveries() else onOpenNotificationAccess() }
                                .testTag("delivery_empty_cta_2x2"),
                        )
                    } else {
                        Column {
                            Text(
                                text = primary.etaLabel,
                                fontFamily = DisplayFontFamily,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = primary.itemTitle,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = primary.statusDetail.ifBlank { primary.stage.displayLabel },
                                fontSize = 10.5.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(palette.trackBackground)) {
                            Box(modifier = Modifier.fillMaxWidth(progressFrac.coerceAtLeast(0.06f)).fillMaxHeight().clip(CircleShape).background(accentPrimary))
                        }
                    }
                }
            }
        }

        WidgetSize.SIZE_4X2 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (primary != null) "${primary.carrierOrApp.uppercase()} · 4×2" else "DELIVERY · LIVE SYNC",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.5.sp,
                            color = palette.textSubtle,
                            maxLines = 1,
                        )
                        WidgetBadgePill(
                            text = when {
                                primary != null -> primary.stage.displayLabel
                                syncGranted -> "Listening"
                                else -> "Sync Apps"
                            },
                            bgColor = accentPillBg,
                            textColor = accentText,
                            modifier = if (primary == null && !syncGranted) {
                                Modifier
                                    .clickable { onOpenNotificationAccess() }
                                    .testTag("delivery_sync_pill_4x2")
                            } else {
                                Modifier
                            },
                        )
                    }
                    if (primary == null) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("No Active Delivery", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Text(
                                    text = if (syncGranted) {
                                        "Auto-tracks orders from shopping, courier & food apps"
                                    } else {
                                        "Allow Notification Access or add an order manually"
                                    },
                                    fontSize = 11.5.sp,
                                    color = palette.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            CircularProgressRing(progress = 0f, accentColor = accentPrimary, trackColor = palette.trackBackground, size = 48.dp) {
                                Text("0%", fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.textSubtle)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!syncGranted) {
                                WidgetBadgePill(
                                    text = "Connect Apps",
                                    bgColor = accentPillBg,
                                    textColor = accentText,
                                    modifier = Modifier
                                        .clickable { onOpenNotificationAccess() }
                                        .testTag("delivery_connect_4x2"),
                                )
                            }
                            WidgetBadgePill(
                                text = "+ Add Order",
                                bgColor = palette.pillBackground,
                                textColor = palette.textPrimary,
                                modifier = Modifier
                                    .clickable { onManageDeliveries() }
                                    .testTag("delivery_add_4x2"),
                            )
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = primary.etaLabel,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = primary.itemTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            CircularProgressRing(progress = progressFrac, accentColor = accentPrimary, trackColor = palette.trackBackground, size = 48.dp) {
                                Text(pctLabel, fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            }
                        }
                        StepperRow()
                    }
                }
            }
        }

        WidgetSize.SIZE_4X4 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 264.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 264.dp)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (primary != null) "${primary.carrierOrApp.uppercase()} · 4×4" else "DELIVERY · ALL APPS",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.5.sp,
                            color = palette.textSubtle,
                        )
                        WidgetBadgePill(
                            text = when {
                                primary != null -> primary.stage.displayLabel
                                syncGranted -> "Auto-Sync On"
                                else -> "Sync Apps"
                            },
                            bgColor = accentPillBg,
                            textColor = accentText,
                            modifier = if (primary == null && !syncGranted) {
                                Modifier
                                    .clickable { onOpenNotificationAccess() }
                                    .testTag("delivery_sync_pill_4x4")
                            } else {
                                Modifier
                            },
                        )
                    }
                    if (primary == null) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Ready to Track", fontFamily = DisplayFontFamily, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = accentText)
                                Text("No Active Delivery", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Text(
                                    text = if (syncGranted) {
                                        "Waiting for order notifications from your apps"
                                    } else {
                                        "Connect Notification Access to sync deliveries from any app"
                                    },
                                    fontSize = 12.sp,
                                    color = palette.textSecondary,
                                )
                            }
                            CircularProgressRing(progress = 0f, accentColor = accentPrimary, trackColor = palette.trackBackground, size = 58.dp, strokeWidth = 5.dp) {
                                Text("0%", fontFamily = MonoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textSubtle)
                            }
                        }
                        StepperRow()
                        WidgetInnerBox(palette = palette, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (!syncGranted) {
                                    WidgetBadgePill(
                                        text = "Connect Apps",
                                        bgColor = accentPillBg,
                                        textColor = accentText,
                                        modifier = Modifier
                                            .clickable { onOpenNotificationAccess() }
                                            .testTag("delivery_connect_4x4"),
                                    )
                                }
                                WidgetBadgePill(
                                    text = "+ Add Delivery",
                                    bgColor = palette.pillBackground,
                                    textColor = palette.textPrimary,
                                    modifier = Modifier
                                        .clickable { onManageDeliveries() }
                                        .testTag("delivery_add_4x4"),
                                )
                            }
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = primary.etaLabel,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = primary.itemTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = primary.statusDetail.ifBlank { primary.stage.displayLabel } +
                                        if (primary.trackingCode.isNotBlank()) " · #${primary.trackingCode}" else "",
                                    fontSize = 12.sp,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            CircularProgressRing(progress = progressFrac, accentColor = accentPrimary, trackColor = palette.trackBackground, size = 60.dp, strokeWidth = 5.dp) {
                                Text(pctLabel, fontFamily = MonoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(palette.trackBackground)) {
                                Box(modifier = Modifier.fillMaxWidth(progressFrac.coerceAtLeast(0.06f)).fillMaxHeight().clip(CircleShape).background(accentPrimary))
                            }
                            StepperRow()
                        }
                        WidgetInnerBox(palette = palette, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val recent = primary.events.takeLast(2).ifEmpty {
                                    listOf(com.example.model.DeliveryTimelineEvent(primary.stage.displayLabel, "Live"))
                                }
                                recent.forEachIndexed { idx, ev ->
                                    val isLatest = idx == recent.lastIndex
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(
                                            text = ev.label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isLatest) accentText else palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        )
                                        Text(
                                            text = ev.timeLabel,
                                            fontFamily = MonoFontFamily,
                                            fontSize = 11.sp,
                                            color = palette.textSubtle,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// 04. Lumio Habit
@Composable
fun HabitWidget(
    size: WidgetSize,
    palette: WidgetSurfacePalette,
    accent: WidgetAccent,
    isGlass: Boolean,
    cornerRadius: Dp,
    habitDays: List<Boolean>,
    onToggleDay: (Int) -> Unit,
    onCardClick: (() -> Unit)?,
) {
    val accentPrimary = accent.resolvePrimaryColor(palette.isDarkSurface)
    val accentText = accent.resolveTextColor(palette.isDarkSurface)
    val accentPillBg = accent.resolvePillBg()
    val completedCount = habitDays.count { it }
    val percent = (completedCount * 100) / habitDays.size.coerceAtLeast(1)
    val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")

    when (size) {
        WidgetSize.SIZE_2X2 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier.size(168.dp),
            ) {
                Column(modifier = Modifier.fillMaxHeight().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("HABIT", fontFamily = MonoFontFamily, fontSize = 10.sp, color = palette.textSubtle)
                        WidgetBadgePill("12d", accentPillBg, accentText)
                    }
                    Column {
                        Text("$percent%", fontFamily = DisplayFontFamily, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = accentText)
                        Text("Deep Focus", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        Text("$completedCount / 7 days", fontSize = 10.5.sp, color = palette.textSecondary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        habitDays.forEachIndexed { idx, done ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(if (done) accentPrimary else palette.trackBackground)
                                    .clickable { onToggleDay(idx) },
                            )
                        }
                    }
                }
            }
        }

        WidgetSize.SIZE_4X2 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("DAILY HABIT · 4×2", fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = palette.textSubtle)
                        WidgetBadgePill("12d Streak", accentPillBg, accentText)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Deep Focus & Hydration", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text("$completedCount / 7 days completed this week", fontSize = 12.sp, color = palette.textSecondary)
                        }
                        Text("$percent%", fontFamily = DisplayFontFamily, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = accentText)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        habitDays.forEachIndexed { idx, done ->
                            Column(
                                modifier = Modifier.weight(1f).clickable { onToggleDay(idx) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(if (done) accentPrimary else palette.trackBackground),
                                )
                                Text(dayLetters[idx], fontSize = 10.sp, color = palette.textSubtle)
                            }
                        }
                    }
                }
            }
        }

        WidgetSize.SIZE_4X4 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 276.dp),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("HABIT TRACKER · 4×4", fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = palette.textSubtle)
                            Text("Weekly Consistency", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        }
                        WidgetBadgePill("${completedCount + 6}d Streak", accentPillBg, accentText)
                    }
                    WidgetInnerBox(palette = palette, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("$percent%", fontFamily = DisplayFontFamily, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = accentText)
                                    Text("${12 + completedCount} of 21 goals hit this week", fontSize = 12.sp, color = palette.textSecondary)
                                }
                                Icon(Icons.Rounded.Verified, contentDescription = "Verified streak", tint = accentPrimary, modifier = Modifier.size(26.dp))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                habitDays.forEachIndexed { idx, done ->
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onToggleDay(idx) }
                                            .padding(vertical = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(CircleShape)
                                                .background(if (done) accentPrimary else palette.trackBackground),
                                        )
                                        Text(dayLetters[idx], fontSize = 10.sp, color = palette.textSubtle)
                                    }
                                }
                            }
                        }
                    }
                    HabitLine(palette, "Deep Work (90m)", "$completedCount / 7", accentText)
                    HabitLine(palette, "Hydration (2.5L)", "7 / 7", if (palette.isDarkSurface) Color(0xFF93C5FD) else AccentBlue)
                    HabitLine(palette, "Evening Walk", "5 / 7", if (palette.isDarkSurface) AccentAmberLight else AccentAmberDarkText)
                }
            }
        }
    }
}

@Composable
private fun HabitLine(palette: WidgetSurfacePalette, name: String, value: String, valueColor: Color) {
    WidgetInnerBox(palette = palette, cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            Text(value, fontFamily = MonoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = valueColor)
        }
    }
}

// 05. Lumio Agenda (Bound to real CalendarContract device events)
@Composable
fun AgendaWidget(
    size: WidgetSize,
    palette: WidgetSurfacePalette,
    isGlass: Boolean,
    cornerRadius: Dp,
    telemetry: DeviceTelemetryState,
    onCardClick: (() -> Unit)?,
) {
    val amberText = if (palette.isDarkSurface) AccentAmberLight else AccentAmberDarkText
    val amberBg = Color(0xFFF59E0B).copy(alpha = 0.16f)
    val violetText = if (palette.isDarkSurface) AccentVioletLight else AccentViolet
    val emeraldText = if (palette.isDarkSurface) Color(0xFF34D399) else Color(0xFF065F46)

    val events = telemetry.upcomingEvents
    val first = events.getOrNull(0)
    val second = events.getOrNull(1)
    val third = events.getOrNull(2)
    val emptyHeadline = if (telemetry.calendarPermissionGranted) "All Clear Today" else "Connect Calendar"
    val emptySub = if (telemetry.calendarPermissionGranted) "No upcoming events" else "Allow Calendar access"

    when (size) {
        WidgetSize.SIZE_2X2 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier.size(168.dp),
            ) {
                Column(modifier = Modifier.fillMaxHeight().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("AGENDA", fontFamily = MonoFontFamily, fontSize = 10.sp, color = palette.textSubtle)
                        WidgetBadgePill(
                            text = when {
                                first?.isNow == true -> "Now"
                                first != null -> first.startTimeLabel
                                telemetry.calendarPermissionGranted -> "Clear"
                                else -> "Sync"
                            },
                            bgColor = amberBg,
                            textColor = amberText,
                        )
                    }
                    Column {
                        Text(
                            text = first?.startTimeLabel ?: telemetry.currentDayOfWeekShort,
                            fontFamily = MonoFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = amberText,
                        )
                        Text(
                            text = first?.title ?: emptyHeadline,
                            fontFamily = DisplayFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = second?.let { "Next: ${it.startTimeLabel} ${it.title}" } ?: emptySub,
                        fontSize = 10.5.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        WidgetSize.SIZE_4X2 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("AGENDA · 4×2", fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = palette.textSubtle)
                        WidgetBadgePill(telemetry.currentDateLabel, palette.pillBackground, palette.textSecondary)
                    }
                    if (first != null) {
                        AgendaRow(
                            palette = palette,
                            time = first.startTimeLabel,
                            timeColor = amberText,
                            title = first.title,
                            trailing = if (first.isNow) "Now" else first.durationLabel,
                            trailingBg = if (first.isNow) amberBg else Color.Transparent,
                            trailingColor = if (first.isNow) amberText else palette.textSubtle,
                        )
                    } else {
                        AgendaRow(palette, telemetry.currentDayOfWeekShort, amberText, emptyHeadline, "Live", amberBg, amberText)
                    }
                    if (second != null) {
                        AgendaRow(palette, second.startTimeLabel, violetText, second.title, second.durationLabel, Color.Transparent, palette.textSubtle)
                    } else {
                        AgendaRow(palette, "—", violetText, emptySub, "7d", Color.Transparent, palette.textSubtle)
                    }
                }
            }
        }

        WidgetSize.SIZE_4X4 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 264.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 264.dp)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("AGENDA · 4×4 · LIVE", fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = palette.textSubtle)
                            Text("Upcoming Events", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        }
                        WidgetBadgePill(telemetry.currentDateLabel, palette.pillBackground, palette.textSecondary)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        if (events.isEmpty()) {
                            AgendaRow(palette, telemetry.currentDayOfWeekShort, amberText, emptyHeadline, "Auto", amberBg, amberText)
                            AgendaRow(palette, "—", violetText, emptySub, "Live", Color.Transparent, palette.textSubtle)
                            AgendaRow(palette, "7d", emeraldText, "Auto-syncs when events are added", "Ready", Color.Transparent, palette.textSubtle)
                        } else {
                            first?.let {
                                AgendaRow(
                                    palette, it.startTimeLabel, amberText, it.title,
                                    if (it.isNow) "Now" else it.durationLabel,
                                    if (it.isNow) amberBg else Color.Transparent,
                                    if (it.isNow) amberText else palette.textSubtle,
                                )
                            }
                            if (second != null) {
                                AgendaRow(palette, second.startTimeLabel, violetText, second.title, second.durationLabel, Color.Transparent, palette.textSubtle)
                            } else {
                                AgendaRow(palette, "—", violetText, "Open afternoon", "Free", Color.Transparent, palette.textSubtle)
                            }
                            if (third != null) {
                                AgendaRow(palette, third.startTimeLabel, emeraldText, third.title, third.durationLabel, Color.Transparent, palette.textSubtle)
                            } else {
                                AgendaRow(palette, "7d", emeraldText, "${events.size} scheduled · Auto-synced", "Live", Color.Transparent, palette.textSubtle)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgendaRow(
    palette: WidgetSurfacePalette,
    time: String,
    timeColor: Color,
    title: String,
    trailing: String,
    trailingBg: Color,
    trailingColor: Color,
) {
    WidgetInnerBox(palette = palette, cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(time, fontFamily = MonoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = timeColor)
                Text(title, fontFamily = DisplayFontFamily, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (trailingBg == Color.Transparent) {
                Text(trailing, fontFamily = MonoFontFamily, fontSize = 11.sp, color = trailingColor)
            } else {
                WidgetBadgePill(trailing, trailingBg, trailingColor)
            }
        }
    }
}

// 06. Lumio Calendar (Bound to real Calendar & CalendarContract events)
@Composable
fun CalendarWidget(
    size: WidgetSize,
    palette: WidgetSurfacePalette,
    isGlass: Boolean,
    cornerRadius: Dp,
    telemetry: DeviceTelemetryState,
    onCardClick: (() -> Unit)?,
) {
    val violetText = if (palette.isDarkSurface) AccentVioletLight else AccentViolet
    val violetBg = AccentViolet.copy(alpha = 0.16f)
    val dayStr = telemetry.currentDayOfMonth.toString()
    val first = telemetry.upcomingEvents.getOrNull(0)
    val second = telemetry.upcomingEvents.getOrNull(1)
    val emptyTitle = if (telemetry.calendarPermissionGranted) "No events today" else "Connect Calendar"
    val emptyMeta = if (telemetry.calendarPermissionGranted) "Auto-synced" else "Allow access"

    when (size) {
        WidgetSize.SIZE_2X2 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier.size(168.dp),
            ) {
                Column(modifier = Modifier.fillMaxHeight().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(telemetry.currentMonthShort, fontFamily = MonoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = violetText)
                        Text(telemetry.currentDayOfWeekShort, fontFamily = MonoFontFamily, fontSize = 10.sp, color = palette.textSubtle)
                    }
                    Text(dayStr, fontFamily = DisplayFontFamily, fontSize = 44.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                    WidgetInnerBox(palette = palette, cornerRadius = 12.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = first?.title ?: emptyTitle,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = first?.let {
                                    if (it.location.isNotBlank()) "${it.startTimeLabel} · ${it.location}" else "${it.startTimeLabel} · ${it.durationLabel}"
                                } ?: emptyMeta,
                                fontSize = 9.5.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        WidgetSize.SIZE_4X2 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("${telemetry.currentMonthShort.take(3)} · ${telemetry.currentDayOfWeekShort}", fontFamily = MonoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = violetText)
                        Text(dayStr, fontFamily = DisplayFontFamily, fontSize = 38.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CalendarMiniRow(palette, first?.title ?: emptyTitle, first?.startTimeLabel ?: "Live")
                        CalendarMiniRow(palette, second?.title ?: emptyMeta, second?.startTimeLabel ?: "—")
                    }
                }
            }
        }

        WidgetSize.SIZE_4X4 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("CALENDAR · 4×4", fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = palette.textSubtle)
                            Text(telemetry.currentMonthHeader, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        }
                        WidgetBadgePill("Today · $dayStr", violetBg, violetText)
                    }
                    val headers = listOf("S", "M", "T", "W", "T", "F", "S")
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        headers.forEach { Text(it, fontFamily = MonoFontFamily, fontSize = 11.sp, color = palette.textSubtle) }
                    }
                    telemetry.calendarWeekRows.forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
                            row.forEach { cell ->
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(if (cell.isToday) AccentViolet else Color.Transparent),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = cell.dayNumber,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = if (cell.isToday || cell.hasEvent) FontWeight.Bold else FontWeight.Medium,
                                        color = when {
                                            cell.isToday -> Color.White
                                            !cell.isCurrentMonth -> palette.textSubtle
                                            cell.hasEvent -> violetText
                                            else -> palette.textPrimary
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WidgetInnerBox(palette = palette, cornerRadius = 14.dp, modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = first?.startTimeLabel?.uppercase() ?: "TODAY",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = violetText,
                                )
                                Text(
                                    text = first?.title ?: emptyTitle,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        WidgetInnerBox(palette = palette, cornerRadius = 14.dp, modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = second?.startTimeLabel?.uppercase() ?: "NEXT",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (palette.isDarkSurface) AccentAmberLight else AccentAmberDarkText,
                                )
                                Text(
                                    text = second?.title ?: emptyMeta,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarMiniRow(palette: WidgetSurfacePalette, title: String, time: String) {
    WidgetInnerBox(palette = palette, cornerRadius = 12.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(time, fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = palette.textSubtle)
        }
    }
}

// 07. Lumio Day Planner (Bound to real CalendarContract blocks)
@Composable
fun DayPlannerWidget(
    size: WidgetSize,
    palette: WidgetSurfacePalette,
    isGlass: Boolean,
    cornerRadius: Dp,
    telemetry: DeviceTelemetryState,
    onCardClick: (() -> Unit)?,
) {
    val amberText = if (palette.isDarkSurface) AccentAmberLight else AccentAmberDarkText
    val amberBg = Color(0xFFF59E0B).copy(alpha = 0.16f)
    val violetText = if (palette.isDarkSurface) AccentVioletLight else AccentViolet
    val emeraldText = if (palette.isDarkSurface) Color(0xFF34D399) else Color(0xFF065F46)
    val blueText = if (palette.isDarkSurface) Color(0xFF93C5FD) else AccentBlue

    val events = telemetry.upcomingEvents
    val blockCount = events.size
    val first = events.getOrNull(0)
    val emptyTitle = if (telemetry.calendarPermissionGranted) "Open Schedule" else "Connect Calendar"
    val emptySummary = if (telemetry.calendarPermissionGranted) "0 blocks upcoming" else "Allow Calendar access"

    when (size) {
        WidgetSize.SIZE_2X2 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier.size(168.dp),
            ) {
                Column(modifier = Modifier.fillMaxHeight().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("PLANNER", fontFamily = MonoFontFamily, fontSize = 10.sp, color = palette.textSubtle)
                        WidgetBadgePill("$blockCount", amberBg, amberText)
                    }
                    Column {
                        Text("Today's Blocks", fontFamily = DisplayFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        WidgetInnerBox(palette = palette, cornerRadius = 12.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    text = first?.let { "${it.startTimeLabel}${if (it.isNow) " · NOW" else ""}" } ?: telemetry.currentDayOfWeekShort,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = amberText,
                                )
                                Text(
                                    text = first?.title ?: emptyTitle,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Text(
                        text = if (blockCount > 0) "$blockCount Blocks · Live" else emptySummary,
                        fontSize = 10.5.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        WidgetSize.SIZE_4X2 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("DAY PLANNER · 4×2", fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = palette.textSubtle)
                        WidgetBadgePill("$blockCount Blocks", amberBg, amberText)
                    }
                    if (first != null) {
                        AgendaRow(
                            palette, first.startTimeLabel, amberText, first.title,
                            if (first.isNow) "Now" else first.durationLabel,
                            if (first.isNow) amberBg else Color.Transparent,
                            if (first.isNow) amberText else palette.textSubtle,
                        )
                        events.getOrNull(1)?.let { second ->
                            PlannerDotRow(palette, second.startTimeLabel, violetText, second.title, null, AccentViolet)
                        } ?: PlannerDotRow(palette, "—", violetText, "Clear after this block", null, Color(0xFF10B981))
                    } else {
                        AgendaRow(palette, telemetry.currentDayOfWeekShort, amberText, emptyTitle, "Live", amberBg, amberText)
                        PlannerDotRow(palette, "—", violetText, emptySummary, null, AccentViolet)
                    }
                }
            }
        }

        WidgetSize.SIZE_4X4 -> {
            LumioWidgetCardContainer(
                palette = palette,
                cornerRadius = cornerRadius,
                isGlass = isGlass,
                onClick = onCardClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 268.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 268.dp)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("DAY PLANNER · 4×4 · ${telemetry.currentDateLabel.uppercase()}", fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = palette.textSubtle)
                            Text("Today's Blocks", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        }
                        WidgetBadgePill("$blockCount Blocks", amberBg, amberText)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        if (events.isEmpty()) {
                            AgendaRow(palette, telemetry.currentDayOfWeekShort, amberText, emptyTitle, "Auto", amberBg, amberText)
                            PlannerDotRow(palette, "—", violetText, emptySummary, "Device Calendar auto-sync", AccentViolet)
                            PlannerDotRow(palette, "7d", emeraldText, "Next 7 days monitored live", "Zero refresh needed", Color(0xFF10B981))
                        } else {
                            val colors = listOf(violetText to AccentViolet, emeraldText to Color(0xFF10B981), blueText to AccentBlue)
                            first?.let {
                                AgendaRow(
                                    palette, it.startTimeLabel, amberText, it.title,
                                    if (it.isNow) "Now" else it.durationLabel,
                                    if (it.isNow) amberBg else Color.Transparent,
                                    if (it.isNow) amberText else palette.textSubtle,
                                )
                            }
                            val tailEvents = events.drop(1).take(3)
                            if (tailEvents.isEmpty()) {
                                PlannerDotRow(palette, "—", violetText, "Clear after this block", "Open focus time", AccentViolet)
                                PlannerDotRow(palette, "Live", emeraldText, "Calendar auto-sync active", telemetry.currentMonthHeader, Color(0xFF10B981))
                            } else {
                                tailEvents.forEachIndexed { idx, ev ->
                                    val (tColor, dColor) = colors[idx % colors.size]
                                    val sub = buildString {
                                        if (ev.location.isNotBlank()) append("${ev.location} · ")
                                        append(ev.durationLabel)
                                    }
                                    PlannerDotRow(palette, ev.startTimeLabel, tColor, ev.title, sub, dColor)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlannerDotRow(
    palette: WidgetSurfacePalette,
    time: String,
    timeColor: Color,
    title: String,
    sub: String?,
    dotColor: Color,
) {
    WidgetInnerBox(palette = palette, cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(time, fontFamily = MonoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = timeColor)
                Column {
                    Text(title, fontFamily = DisplayFontFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (sub != null) {
                        Text(sub, fontSize = 11.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
        }
    }
}
