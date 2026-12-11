package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.model.WidgetAccent
import com.example.model.WidgetSurfaceTheme

@Immutable
data class WidgetSurfacePalette(
    val background: Color,
    val innerSurface: Color,
    val innerSurfaceElevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textSubtle: Color,
    val pillBackground: Color,
    val trackBackground: Color,
    val isDarkSurface: Boolean,
)

fun resolveWidgetSurfacePalette(
    surfaceTheme: WidgetSurfaceTheme,
    appDarkTheme: Boolean,
    opacityFraction: Float = 1f,
): WidgetSurfacePalette {
    val clampedOpacity = opacityFraction.coerceIn(0.45f, 1f)
    return when (surfaceTheme) {
        WidgetSurfaceTheme.LIGHT -> WidgetSurfacePalette(
            background = Color(0xFFFFFFFF).copy(alpha = clampedOpacity),
            innerSurface = Color(0xFFF4F5F7),
            innerSurfaceElevated = Color(0xFFECEEF2),
            border = Color(0xFF14141C).copy(alpha = 0.08f),
            textPrimary = Color(0xFF141418),
            textSecondary = Color(0xFF5D5D68),
            textSubtle = Color(0xFF646470),
            pillBackground = Color(0xFF14141C).copy(alpha = 0.06f),
            trackBackground = Color(0xFF14141C).copy(alpha = 0.08f),
            isDarkSurface = false,
        )

        WidgetSurfaceTheme.DARK -> WidgetSurfacePalette(
            background = Color(0xFF171A18).copy(alpha = clampedOpacity),
            innerSurface = Color(0xFF202421),
            innerSurfaceElevated = Color(0xFF282D29),
            border = Color(0xFFFFFFFF).copy(alpha = 0.10f),
            textPrimary = Color(0xFFF2F5F3),
            textSecondary = Color(0xFFA6B2AB),
            textSubtle = Color(0xFF94A39B),
            pillBackground = Color(0xFFFFFFFF).copy(alpha = 0.08f),
            trackBackground = Color(0xFFFFFFFF).copy(alpha = 0.12f),
            isDarkSurface = true,
        )

        WidgetSurfaceTheme.GLASS -> if (appDarkTheme) {
            WidgetSurfacePalette(
                background = Color(0xFF1A241F).copy(alpha = (0.64f * clampedOpacity).coerceIn(0.35f, 0.92f)),
                innerSurface = Color(0xFFFFFFFF).copy(alpha = 0.08f),
                innerSurfaceElevated = Color(0xFFFFFFFF).copy(alpha = 0.13f),
                border = Color(0xFFAFF5D3).copy(alpha = 0.24f),
                textPrimary = Color(0xFFEAF4EE),
                textSecondary = Color(0xFFB8CEC2),
                textSubtle = Color(0xFF87A797),
                pillBackground = Color(0xFF8FD5B4).copy(alpha = 0.15f),
                trackBackground = Color(0xFFFFFFFF).copy(alpha = 0.14f),
                isDarkSurface = true,
            )
        } else {
            WidgetSurfacePalette(
                background = Color(0xFFFFFFFF).copy(alpha = (0.58f * clampedOpacity).coerceIn(0.35f, 0.92f)),
                innerSurface = Color(0xFFFFFFFF).copy(alpha = 0.50f),
                innerSurfaceElevated = Color(0xFFFFFFFF).copy(alpha = 0.68f),
                border = Color(0xFFFFFFFF).copy(alpha = 0.86f),
                textPrimary = Color(0xFF11211A),
                textSecondary = Color(0xFF334C41),
                textSubtle = Color(0xFF577165),
                pillBackground = Color(0xFF0D5A41).copy(alpha = 0.10f),
                trackBackground = Color(0xFF0D5A41).copy(alpha = 0.14f),
                isDarkSurface = false,
            )
        }

        WidgetSurfaceTheme.TONAL -> WidgetSurfacePalette(
            background = Color(0xFFCAE6D6).copy(alpha = clampedOpacity),
            innerSurface = Color(0xFFE8F5ED).copy(alpha = 0.74f),
            innerSurfaceElevated = Color(0xFFE8F5ED).copy(alpha = 0.90f),
            border = Color(0xFF0D5A41).copy(alpha = 0.13f),
            textPrimary = Color(0xFF0E241B),
            textSecondary = Color(0xFF244738),
            textSubtle = Color(0xFF3E6654),
            pillBackground = Color(0xFF0D5A41).copy(alpha = 0.12f),
            trackBackground = Color(0xFF0D5A41).copy(alpha = 0.16f),
            isDarkSurface = false,
        )
    }
}

fun WidgetAccent.resolvePrimaryColor(isDarkSurface: Boolean): Color {
    return when (this) {
        WidgetAccent.EMERALD -> if (isDarkSurface) AccentEmeraldLight else AccentEmerald
        WidgetAccent.INDIGO -> if (isDarkSurface) AccentIndigoLight else AccentIndigo
        WidgetAccent.AMBER -> if (isDarkSurface) AccentAmberLight else AccentAmber
        WidgetAccent.ROSE -> if (isDarkSurface) AccentRoseLight else AccentRose
    }
}

fun WidgetAccent.resolveTextColor(isDarkSurface: Boolean): Color {
    return when (this) {
        WidgetAccent.EMERALD -> if (isDarkSurface) AccentEmeraldLight else Color(0xFF065F46)
        WidgetAccent.INDIGO -> if (isDarkSurface) AccentIndigoLight else Color(0xFF3730A3)
        WidgetAccent.AMBER -> if (isDarkSurface) AccentAmberLight else AccentAmberDarkText
        WidgetAccent.ROSE -> if (isDarkSurface) AccentRoseLight else Color(0xFF9F1239)
    }
}

fun WidgetAccent.resolvePillBg(): Color {
    return when (this) {
        WidgetAccent.EMERALD -> Color(0xFF10B981).copy(alpha = 0.16f)
        WidgetAccent.INDIGO -> Color(0xFF6366F1).copy(alpha = 0.16f)
        WidgetAccent.AMBER -> Color(0xFFF59E0B).copy(alpha = 0.16f)
        WidgetAccent.ROSE -> Color(0xFFF43F5E).copy(alpha = 0.16f)
    }
}
