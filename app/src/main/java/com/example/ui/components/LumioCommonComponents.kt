package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.WidgetSurfacePalette
import com.example.viewmodel.LumioTab

@Composable
fun LumioLogoMark(
    modifier: Modifier = Modifier.size(36.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val corner = w * 0.23f

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF2E7358), Color(0xFF0D5A41)),
                start = Offset(w * 0.12f, h * 0.06f),
                end = Offset(w * 0.88f, h * 0.94f),
            ),
            cornerRadius = CornerRadius(corner, corner),
        )

        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
            ),
            cornerRadius = CornerRadius(corner, corner),
        )

        val tileSize = w * 0.225f
        val tileCorner = w * 0.06f
        val leftX = w * 0.25f
        val rightX = w * 0.525f
        val topY = h * 0.25f
        val bottomY = h * 0.525f
        val mint = Color(0xFFAFF5D3)

        // Top-left rounded square
        drawRoundRect(
            color = mint,
            topLeft = Offset(leftX, topY),
            size = Size(tileSize, tileSize),
            cornerRadius = CornerRadius(tileCorner, tileCorner),
        )
        // Top-right circle
        drawCircle(
            color = Color.White.copy(alpha = 0.96f),
            radius = tileSize / 2f,
            center = Offset(rightX + tileSize / 2f, topY + tileSize / 2f),
        )
        // Bottom-left muted square
        drawRoundRect(
            color = mint.copy(alpha = 0.72f),
            topLeft = Offset(leftX, bottomY),
            size = Size(tileSize, tileSize),
            cornerRadius = CornerRadius(tileCorner, tileCorner),
        )
        // Bottom-right rounded square
        drawRoundRect(
            color = mint,
            topLeft = Offset(rightX, bottomY),
            size = Size(tileSize, tileSize),
            cornerRadius = CornerRadius(tileCorner, tileCorner),
        )
    }
}

@androidx.annotation.DrawableRes
fun resolveReferenceFallbackDrawable(url: String): Int = when (url) {
    com.example.model.LumioImageUrls.WEATHER_SEOUL_SKY,
    com.example.model.LumioImageUrls.PHOTO_JEJU_COAST,
    -> com.example.R.drawable.img_weather_seoul_1797015225622

    com.example.model.LumioImageUrls.TRAVEL_KYOTO_AUTUMN ->
        com.example.R.drawable.img_kyoto_autumn_1797015228044

    com.example.model.LumioImageUrls.DEVICE_BUDS_STUDIO ->
        com.example.R.drawable.img_buds_studio_1797015226698

    else -> com.example.R.drawable.img_album_velvet_1797015226594
}

@Composable
fun LumioNetworkImage(
    url: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
) {
    val context = LocalContext.current
    val fallbackRes = remember(url) { resolveReferenceFallbackDrawable(url) }
    val needsFallbackEdgeCrop = fallbackRes == com.example.R.drawable.img_album_velvet_1797015226594
    var loadedRemote by remember(url) { mutableStateOf(false) }

    val request = remember(context, url) {
        ImageRequest.Builder(context)
            .data(url)
            .crossfade(180)
            .build()
    }
    val fallbackPainter = painterResource(id = fallbackRes)

    Box(
        modifier = modifier.clip(shape),
    ) {
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            placeholder = fallbackPainter,
            error = fallbackPainter,
            fallback = fallbackPainter,
            contentScale = ContentScale.Crop,
            onSuccess = { loadedRemote = true },
            onError = { loadedRemote = false },
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (needsFallbackEdgeCrop && !loadedRemote) {
                        Modifier.graphicsLayer(scaleX = 1.12f, scaleY = 1.12f)
                    } else {
                        Modifier
                    }
                ),
        )
    }
}

@Composable
fun LumioWidgetCardContainer(
    palette: WidgetSurfacePalette,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    isGlass: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val colorSpec = remember { spring<Color>(stiffness = Spring.StiffnessMediumLow) }
    val bgColor by animateColorAsState(targetValue = palette.background, animationSpec = colorSpec, label = "widgetBg")
    val borderColor by animateColorAsState(targetValue = palette.border, animationSpec = colorSpec, label = "widgetBorder")

    val glassBrush = remember(isGlass, bgColor) {
        if (isGlass) {
            Brush.verticalGradient(
                colors = listOf(
                    bgColor.copy(alpha = (bgColor.alpha + 0.14f).coerceAtMost(0.95f)),
                    bgColor,
                )
            )
        } else {
            null
        }
    }

    val baseModifier = modifier
        .shadow(
            elevation = if (palette.isDarkSurface) 10.dp else 6.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = if (palette.isDarkSurface) 0.45f else 0.10f),
            spotColor = Color.Black.copy(alpha = if (palette.isDarkSurface) 0.45f else 0.10f),
        )
        .clip(shape)
        .then(
            if (glassBrush != null) {
                Modifier.background(brush = glassBrush)
            } else {
                Modifier.background(bgColor)
            }
        )
        .border(width = 1.dp, color = borderColor, shape = shape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)

    Column(
        modifier = baseModifier,
        content = content,
    )
}

@Composable
fun LumioFloatingDock(
    currentTab: LumioTab,
    onSelectTab: (LumioTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDarkTheme.current
    val dockBg = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.94f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .shadow(
                    elevation = 16.dp,
                    shape = CircleShape,
                    ambientColor = if (isDark) Color.Black else Color(0xFF0D5A41).copy(alpha = 0.18f),
                    spotColor = if (isDark) Color.Black else Color(0xFF0D5A41).copy(alpha = 0.22f),
                ),
            shape = CircleShape,
            color = dockBg,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DockItem(
                    label = "Gallery",
                    selected = currentTab == LumioTab.GALLERY,
                    selectedIcon = Icons.Rounded.GridView,
                    unselectedIcon = Icons.Outlined.GridView,
                    testTag = "nav_tab_gallery",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectTab(LumioTab.GALLERY) },
                )
                DockItem(
                    label = "Studio",
                    selected = currentTab == LumioTab.STUDIO,
                    selectedIcon = Icons.Rounded.Palette,
                    unselectedIcon = Icons.Outlined.Palette,
                    testTag = "nav_tab_studio",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectTab(LumioTab.STUDIO) },
                )
                DockItem(
                    label = "Saved",
                    selected = currentTab == LumioTab.SAVED,
                    selectedIcon = Icons.Rounded.AddToHomeScreen,
                    unselectedIcon = Icons.Outlined.AddToHomeScreen,
                    testTag = "nav_tab_saved",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectTab(LumioTab.SAVED) },
                )
            }
        }
    }
}

@Composable
private fun DockItem(
    label: String,
    selected: Boolean,
    selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    unselectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "dockBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "dockContent",
    )

    Row(
        modifier = modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(19.dp),
        )
        Spacer(modifier = Modifier.size(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
