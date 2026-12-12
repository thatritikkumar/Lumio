package com.example.ui.widgets

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.FilterDrama
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ChecklistItemState
import com.example.model.DeviceTelemetryState
import com.example.model.LumioImageUrls
import com.example.model.WidgetAccent
import com.example.model.WidgetSize
import com.example.model.WorldClockCity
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

// 08. Lumio Weather Premium (Live Open-Meteo weather + atmospheric photo card)
@Composable
fun WeatherPremiumWidget(
    size: WidgetSize,
    cornerRadius: Dp,
    telemetry: DeviceTelemetryState,
    onCardClick: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val heightModifier = when (size) {
        WidgetSize.SIZE_2X2 -> Modifier.size(168.dp)
        WidgetSize.SIZE_4X2 -> Modifier.fillMaxWidth().height(156.dp)
        WidgetSize.SIZE_4X4 -> Modifier.fillMaxWidth().height(268.dp)
    }

    val city = telemetry.weatherCity
    val temp = "${telemetry.weatherTempC}°"
    val cond = telemetry.weatherCondition
    val hiLo = "H:${telemetry.weatherHighC}° · L:${telemetry.weatherLowC}°"
    val uvLabel = when {
        telemetry.weatherUvIndex <= 2 -> "UV ${telemetry.weatherUvIndex} Low"
        telemetry.weatherUvIndex <= 5 -> "UV ${telemetry.weatherUvIndex} Mod"
        else -> "UV ${telemetry.weatherUvIndex} High"
    }
    val days = telemetry.dailyForecast

    Box(
        modifier = heightModifier
            .shadow(8.dp, shape)
            .clip(shape)
            .then(if (onCardClick != null) Modifier.clickable(onClick = onCardClick) else Modifier),
    ) {
        LumioNetworkImage(
            url = LumioImageUrls.WEATHER_SEOUL_SKY,
            contentDescription = "$city atmospheric sky",
            modifier = Modifier.fillMaxSize(),
            shape = shape,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF020617).copy(alpha = 0.35f),
                            Color(0xFF020617).copy(alpha = 0.62f),
                            Color(0xFF020617).copy(alpha = 0.94f),
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(if (size == WidgetSize.SIZE_4X4) 18.dp else 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                GlassOverlayPill(if (size == WidgetSize.SIZE_4X2) "$city · 4×2" else city)
                GlassOverlayPill(if (size == WidgetSize.SIZE_2X2) "UV ${telemetry.weatherUvIndex}" else uvLabel)
            }

            when (size) {
                WidgetSize.SIZE_2X2 -> {
                    Column {
                        Text(temp, fontFamily = DisplayFontFamily, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(cond, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(hiLo, fontSize = 10.sp, color = Color.White.copy(alpha = 0.88f))
                    }
                }

                WidgetSize.SIZE_4X2 -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(temp, fontFamily = DisplayFontFamily, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("$cond · $hiLo", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (days.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF020617).copy(alpha = 0.55f))
                                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                days.take(3).forEach { day ->
                                    MiniDayCol(day.dayLabel, "${day.highC}°")
                                }
                            }
                        }
                    }
                }

                WidgetSize.SIZE_4X4 -> {
                    val displayDays = days.ifEmpty {
                        listOf(
                            com.example.model.DailyWeatherPoint("Today", telemetry.weatherHighC, telemetry.weatherLowC, telemetry.weatherCode),
                            com.example.model.DailyWeatherPoint("+1d", telemetry.weatherHighC + 1, telemetry.weatherLowC, telemetry.weatherCode),
                            com.example.model.DailyWeatherPoint("+2d", telemetry.weatherHighC, telemetry.weatherLowC - 1, telemetry.weatherCode),
                            com.example.model.DailyWeatherPoint("+3d", telemetry.weatherHighC + 2, telemetry.weatherLowC, telemetry.weatherCode),
                            com.example.model.DailyWeatherPoint("+4d", telemetry.weatherHighC + 1, telemetry.weatherLowC - 1, telemetry.weatherCode),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                            Column {
                                Text(temp, fontFamily = DisplayFontFamily, fontSize = 42.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Text(cond, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(hiLo, fontSize = 12.sp, color = Color.White)
                                Text("Feels ${telemetry.weatherFeelsLikeC}° · ${telemetry.weatherHumidityPct}% RH", fontSize = 12.sp, color = Color.White.copy(alpha = 0.88f))
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF020617).copy(alpha = 0.55f))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            displayDays.take(5).forEachIndexed { idx, day ->
                                ForecastDayCol(day.dayLabel, "${day.highC}°", "${day.lowC}°", highlighted = idx == 0, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassOverlayPill(text: String) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color(0xFF020617).copy(alpha = 0.48f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(text, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

@Composable
private fun MiniDayCol(day: String, temp: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(day, fontSize = 10.sp, color = Color.White.copy(alpha = 0.78f))
        Text(temp, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

@Composable
private fun ForecastDayCol(day: String, high: String, low: String, highlighted: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (highlighted) Color.White.copy(alpha = 0.12f) else Color.Transparent)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(day, fontSize = 10.sp, color = Color.White.copy(alpha = 0.78f))
        Text(high, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text(low, fontSize = 10.sp, color = Color.White.copy(alpha = 0.72f))
    }
}

// 09. Lumio Forecast (Live Open-Meteo hourly forecast)
@Composable
fun ForecastWidget(
    size: WidgetSize,
    palette: WidgetSurfacePalette,
    isGlass: Boolean,
    cornerRadius: Dp,
    telemetry: DeviceTelemetryState,
    onCardClick: (() -> Unit)?,
) {
    val blueText = if (palette.isDarkSurface) Color(0xFF93C5FD) else Color(0xFF1E40AF)
    val blueBg = AccentBlue.copy(alpha = 0.16f)
    val sunColor = if (palette.isDarkSurface) AccentAmberLight else Color(0xFFD97706)
    val cloudBlue = if (palette.isDarkSurface) Color(0xFF60A5FA) else Color(0xFF2563EB)

    val cityUpper = telemetry.weatherCity.uppercase()
    val hourly = telemetry.hourlyForecast
    val h0 = hourly.getOrNull(0)
    val h1 = hourly.getOrNull(1)

    fun weatherIconForCode(code: Int): Pair<androidx.compose.ui.graphics.vector.ImageVector, Color> = when {
        code == 0 || code == 1 -> Icons.Rounded.WbSunny to sunColor
        code == 2 -> Icons.Rounded.FilterDrama to cloudBlue
        else -> Icons.Rounded.Cloud to palette.textSubtle
    }

    when (size) {
        WidgetSize.SIZE_2X2 -> {
            LumioWidgetCardContainer(palette = palette, cornerRadius = cornerRadius, isGlass = isGlass, onClick = onCardClick, modifier = Modifier.size(168.dp)) {
                Column(modifier = Modifier.fillMaxHeight().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(cityUpper.take(6), fontFamily = MonoFontFamily, fontSize = 10.sp, color = palette.textSubtle, maxLines = 1)
                        WidgetBadgePill("${telemetry.weatherTempC}°", blueBg, blueText)
                    }
                    Text("Hourly", fontFamily = DisplayFontFamily, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WidgetInnerBox(palette = palette, cornerRadius = 12.dp, modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(h0?.timeLabel ?: "Now", fontSize = 9.5.sp, color = palette.textSecondary)
                                Text("${h0?.tempC ?: telemetry.weatherTempC}°", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            }
                        }
                        WidgetInnerBox(palette = palette, cornerRadius = 12.dp, modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(h1?.timeLabel ?: "+1h", fontSize = 9.5.sp, color = palette.textSecondary)
                                Text("${h1?.tempC ?: telemetry.weatherHighC}°", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            }
                        }
                    }
                }
            }
        }

        WidgetSize.SIZE_4X2 -> {
            LumioWidgetCardContainer(palette = palette, cornerRadius = cornerRadius, isGlass = isGlass, onClick = onCardClick, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("$cityUpper · 4×2", fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = palette.textSubtle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        WidgetBadgePill("${telemetry.weatherTempC}° Now", blueBg, blueText)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val tiles = hourly.take(4)
                        if (tiles.isNotEmpty()) {
                            tiles.forEach { pt ->
                                val (icon, tint) = weatherIconForCode(pt.weatherCode)
                                HourlyTile(palette, pt.timeLabel, icon, tint, "${pt.tempC}°", Modifier.weight(1f))
                            }
                        } else {
                            HourlyTile(palette, "Now", Icons.Rounded.FilterDrama, cloudBlue, "${telemetry.weatherTempC}°", Modifier.weight(1f))
                            HourlyTile(palette, "High", Icons.Rounded.WbSunny, sunColor, "${telemetry.weatherHighC}°", Modifier.weight(1f))
                            HourlyTile(palette, "Low", Icons.Rounded.Cloud, palette.textSubtle, "${telemetry.weatherLowC}°", Modifier.weight(1f))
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 264.dp)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("$cityUpper · 4×4", fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = palette.textSubtle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Hourly Forecast", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        }
                        WidgetBadgePill("${telemetry.weatherTempC}° Now", blueBg, blueText)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val (icon0, tint0) = weatherIconForCode(h0?.weatherCode ?: telemetry.weatherCode)
                        val (icon1, tint1) = weatherIconForCode(h1?.weatherCode ?: telemetry.weatherCode)
                        WidgetInnerBox(palette = palette, cornerRadius = 16.dp, modifier = Modifier.weight(1f)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text((h0?.timeLabel ?: "NOW").uppercase(), fontSize = 10.sp, color = palette.textSecondary)
                                    Text("${h0?.tempC ?: telemetry.weatherTempC}°", fontFamily = DisplayFontFamily, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                    Text(h0?.condition ?: telemetry.weatherCondition, fontSize = 11.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(icon0, contentDescription = null, tint = tint0, modifier = Modifier.size(24.dp))
                            }
                        }
                        WidgetInnerBox(palette = palette, cornerRadius = 16.dp, modifier = Modifier.weight(1f)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text((h1?.timeLabel ?: "+1H").uppercase(), fontSize = 10.sp, color = palette.textSecondary)
                                    Text("${h1?.tempC ?: telemetry.weatherHighC}°", fontFamily = DisplayFontFamily, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                    Text(h1?.condition ?: telemetry.weatherCondition, fontSize = 11.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(icon1, contentDescription = null, tint = tint1, modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                    val tail = hourly.drop(2).take(4).ifEmpty {
                        listOf(
                            com.example.model.HourlyWeatherPoint("+2h", telemetry.weatherHighC, telemetry.weatherCode, telemetry.weatherCondition),
                            com.example.model.HourlyWeatherPoint("+3h", telemetry.weatherTempC, telemetry.weatherCode, telemetry.weatherCondition),
                            com.example.model.HourlyWeatherPoint("+4h", telemetry.weatherLowC + 1, telemetry.weatherCode, telemetry.weatherCondition),
                            com.example.model.HourlyWeatherPoint("+5h", telemetry.weatherLowC, telemetry.weatherCode, telemetry.weatherCondition),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        tail.forEach { pt ->
                            WidgetInnerBox(palette = palette, cornerRadius = 14.dp, modifier = Modifier.weight(1f)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(pt.timeLabel, fontSize = 10.sp, color = palette.textSecondary)
                                    Text("${pt.tempC}°", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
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
private fun HourlyTile(
    palette: WidgetSurfacePalette,
    time: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    temp: String,
    modifier: Modifier = Modifier,
) {
    WidgetInnerBox(palette = palette, cornerRadius = 14.dp, modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(time, fontSize = 10.sp, color = palette.textSecondary)
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Text(temp, fontFamily = DisplayFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
        }
    }
}

// 10. Lumio Battery (Uses real Android BatteryManager telemetry)
@Composable
fun BatteryWidget(
    size: WidgetSize,
    palette: WidgetSurfacePalette,
    accent: WidgetAccent,
    isGlass: Boolean,
    cornerRadius: Dp,
    telemetry: DeviceTelemetryState,
    onCardClick: (() -> Unit)?,
) {
    val accentPrimary = accent.resolvePrimaryColor(palette.isDarkSurface)
    val accentText = accent.resolveTextColor(palette.isDarkSurface)
    val accentPillBg = accent.resolvePillBg()
    val pct = telemetry.batteryPercent
    val progress = pct / 100f

    when (size) {
        WidgetSize.SIZE_2X2 -> {
            LumioWidgetCardContainer(palette = palette, cornerRadius = cornerRadius, isGlass = isGlass, onClick = onCardClick, modifier = Modifier.size(168.dp)) {
                Column(modifier = Modifier.fillMaxHeight().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("BATTERY", fontFamily = MonoFontFamily, fontSize = 10.sp, color = palette.textSubtle)
                        Icon(Icons.Rounded.Bolt, contentDescription = "Charging", tint = accentPrimary, modifier = Modifier.size(16.dp))
                    }
                    Column {
                        Text("$pct%", fontFamily = DisplayFontFamily, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        Text(telemetry.batteryStatusLabel.substringBefore(" ·"), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = accentText)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(palette.trackBackground)) {
                        Box(modifier = Modifier.fillMaxWidth(progress).fillMaxHeight().clip(CircleShape).background(accentPrimary))
                    }
                }
            }
        }

        WidgetSize.SIZE_4X2 -> {
            LumioWidgetCardContainer(palette = palette, cornerRadius = cornerRadius, isGlass = isGlass, onClick = onCardClick, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        CircularProgressRing(progress = progress, accentColor = accentPrimary, trackColor = palette.trackBackground, size = 48.dp) {
                            Icon(Icons.Rounded.Bolt, contentDescription = "Power", tint = accentPrimary, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text("$pct%", fontFamily = DisplayFontFamily, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            Text(telemetry.batteryStatusLabel, fontSize = 11.5.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DevicePillTile(palette, "Temp", "${"%.0f".format(telemetry.batteryTempC)}°C")
                        DevicePillTile(palette, "Audio", "${telemetry.mediaVolumePercent}%")
                    }
                }
            }
        }

        WidgetSize.SIZE_4X4 -> {
            val animatedBattery by animateFloatAsState(
                targetValue = progress.coerceIn(0.02f, 1f),
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "batteryBar",
            )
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
                        Text("POWER · DEVICE · 4×4", fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = palette.textSubtle)
                        WidgetBadgePill(
                            text = when {
                                telemetry.isCharging -> "${telemetry.chargeSource} Charging"
                                telemetry.isPowerSaveMode -> "Power Saver"
                                else -> "On Battery"
                            },
                            bgColor = accentPillBg,
                            textColor = accentText,
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("$pct%", fontFamily = DisplayFontFamily, fontSize = 38.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            Text(telemetry.batteryStatusLabel, fontSize = 12.sp, color = palette.textSecondary)
                        }
                        CircularProgressRing(progress = progress, accentColor = accentPrimary, trackColor = palette.trackBackground, size = 58.dp, strokeWidth = 5.dp) {
                            Icon(Icons.Rounded.Bolt, contentDescription = "Power", tint = accentPrimary, modifier = Modifier.size(24.dp))
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(palette.trackBackground)) {
                        Box(modifier = Modifier.fillMaxWidth(animatedBattery).fillMaxHeight().clip(CircleShape).background(accentPrimary))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DeviceStatTile(palette, "Source", telemetry.chargeSource, Modifier.weight(1f))
                        DeviceStatTile(palette, "Temp", "${"%.1f".format(telemetry.batteryTempC)}°C", Modifier.weight(1f))
                        DeviceStatTile(palette, "Audio", "${telemetry.mediaVolumePercent}%", Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun DevicePillTile(palette: WidgetSurfacePalette, name: String, value: String) {
    WidgetInnerBox(palette = palette, cornerRadius = 12.dp) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(name, fontSize = 9.5.sp, color = palette.textSecondary)
            Text(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
        }
    }
}

@Composable
private fun DeviceStatTile(palette: WidgetSurfacePalette, name: String, value: String, modifier: Modifier = Modifier) {
    WidgetInnerBox(palette = palette, cornerRadius = 14.dp, modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(name, fontSize = 10.5.sp, color = palette.textSecondary)
            Text(value, fontFamily = DisplayFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
        }
    }
}

// 11. Lumio Storage (Uses real Android StatFs telemetry)
@Composable
fun StorageWidget(
    size: WidgetSize,
    palette: WidgetSurfacePalette,
    accent: WidgetAccent,
    isGlass: Boolean,
    cornerRadius: Dp,
    telemetry: DeviceTelemetryState,
    onCardClick: (() -> Unit)?,
) {
    val accentText = accent.resolveTextColor(palette.isDarkSurface)
    val accentPillBg = accent.resolvePillBg()
    val freePct = (100 - telemetry.storageUsedPercent).coerceIn(1, 99)

    when (size) {
        WidgetSize.SIZE_2X2 -> {
            LumioWidgetCardContainer(palette = palette, cornerRadius = cornerRadius, isGlass = isGlass, onClick = onCardClick, modifier = Modifier.size(168.dp)) {
                Column(modifier = Modifier.fillMaxHeight().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("STORAGE", fontFamily = MonoFontFamily, fontSize = 10.sp, color = palette.textSubtle)
                        WidgetBadgePill("${telemetry.storageFreeGb} GB", accentPillBg, accentText)
                    }
                    Column {
                        Text("${telemetry.storageUsedPercent}%", fontFamily = DisplayFontFamily, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        Text("${telemetry.storageUsedGb} / ${telemetry.storageTotalGb} GB", fontSize = 11.sp, color = palette.textSecondary)
                    }
                    StorageSegmentedBar(palette, usedPercent = telemetry.storageUsedPercent, height = 8.dp)
                }
            }
        }

        WidgetSize.SIZE_4X2 -> {
            LumioWidgetCardContainer(palette = palette, cornerRadius = cornerRadius, isGlass = isGlass, onClick = onCardClick, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("STORAGE · 4×2", fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = palette.textSubtle)
                        WidgetBadgePill("${telemetry.storageFreeGb} GB Free", accentPillBg, accentText)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${telemetry.storageUsedPercent}%", fontFamily = DisplayFontFamily, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            Text("${telemetry.storageUsedGb} / ${telemetry.storageTotalGb} GB", fontSize = 12.sp, color = palette.textSecondary)
                        }
                        Text("$freePct% Free", fontFamily = MonoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = accentText)
                    }
                    StorageSegmentedBar(palette, usedPercent = telemetry.storageUsedPercent, height = 8.dp)
                }
            }
        }

        WidgetSize.SIZE_4X4 -> {
            val ramFrac = (telemetry.ramUsedPercent / 100f).coerceIn(0.05f, 1f)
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
                        Text("STORAGE & RAM · 4×4", fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = palette.textSubtle)
                        WidgetBadgePill("${telemetry.storageFreeGb} GB Free", accentPillBg, accentText)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        Column {
                            Text("${telemetry.storageUsedPercent}%", fontFamily = DisplayFontFamily, fontSize = 36.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            Text("${telemetry.storageUsedGb} / ${telemetry.storageTotalGb} GB · ${telemetry.storageFreeGb} GB available", fontSize = 12.sp, color = palette.textSecondary)
                        }
                        Text("$freePct% Free", fontFamily = MonoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = accentText)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StorageSegmentedBar(palette, usedPercent = telemetry.storageUsedPercent, height = 10.dp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Memory (RAM)", fontSize = 11.sp, color = palette.textSecondary)
                            Text("${"%.1f".format(telemetry.ramUsedGb)} / ${"%.1f".format(telemetry.ramTotalGb)} GB (${telemetry.ramUsedPercent}%)", fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = palette.textSubtle)
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(palette.trackBackground)) {
                            Box(modifier = Modifier.fillMaxWidth(ramFrac).fillMaxHeight().clip(CircleShape).background(Color(0xFFF59E0B)))
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StorageBreakdownTile(palette, AccentViolet, "Used", "${telemetry.storageUsedGb} GB", Modifier.weight(1f))
                        StorageBreakdownTile(palette, AccentBlue, "Free", "${telemetry.storageFreeGb} GB", Modifier.weight(1f))
                        StorageBreakdownTile(palette, Color(0xFFF59E0B), "RAM", "${telemetry.ramUsedPercent}%", Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageSegmentedBar(palette: WidgetSurfacePalette, usedPercent: Int, height: Dp) {
    val usedFrac = (usedPercent / 100f).coerceIn(0.06f, 0.96f)
    val freeFrac = (1f - usedFrac).coerceAtLeast(0.04f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(palette.trackBackground),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(modifier = Modifier.weight(usedFrac * 0.65f).fillMaxHeight().background(AccentViolet))
        Box(modifier = Modifier.weight(usedFrac * 0.35f).fillMaxHeight().background(AccentBlue))
        Spacer(modifier = Modifier.weight(freeFrac))
    }
}

@Composable
private fun StorageBreakdownTile(palette: WidgetSurfacePalette, dotColor: Color, label: String, value: String, modifier: Modifier = Modifier) {
    WidgetInnerBox(palette = palette, cornerRadius = 14.dp, modifier = modifier) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                Text(label, fontSize = 10.5.sp, color = palette.textSecondary)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, fontFamily = DisplayFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
        }
    }
}

// 12. Lumio Notes
@Composable
fun NotesWidget(
    size: WidgetSize,
    palette: WidgetSurfacePalette,
    isGlass: Boolean,
    cornerRadius: Dp,
    notesState: com.example.model.NotesSyncState,
    onToggleItem: (Int) -> Unit,
    onOpenNotificationAccess: () -> Unit = {},
    onManageNotes: () -> Unit = {},
    onCardClick: (() -> Unit)?,
) {
    val amberText = if (palette.isDarkSurface) AccentAmberLight else AccentAmberDarkText
    val amberBg = Color(0xFFF59E0B).copy(alpha = 0.16f)
    val amberBar = Color(0xFFF59E0B)
    val items = notesState.items
    val doneCount = notesState.doneCount
    val totalCount = notesState.totalCount
    val pct = if (totalCount > 0) (doneCount * 100) / totalCount else 0
    val title = notesState.listTitle.ifBlank { "My Checklist" }
    val syncActive = notesState.notificationAccessGranted || notesState.hasLinkedFile
    val subtitle = when {
        notesState.listSubtitle.isNotBlank() -> notesState.listSubtitle
        notesState.hasLinkedFile -> "Synced · ${notesState.linkedFileName}"
        notesState.notificationAccessGranted -> "Auto-syncing Notes & Tasks"
        else -> "Connect Notes or add tasks"
    }

    when (size) {
        WidgetSize.SIZE_2X2 -> {
            LumioWidgetCardContainer(palette = palette, cornerRadius = cornerRadius, isGlass = isGlass, onClick = onCardClick, modifier = Modifier.size(168.dp)) {
                Column(modifier = Modifier.fillMaxHeight().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("NOTES", fontFamily = MonoFontFamily, fontSize = 10.sp, color = palette.textSubtle)
                        WidgetBadgePill(
                            text = if (totalCount > 0) "$doneCount/$totalCount" else if (syncActive) "Sync" else "Off",
                            bgColor = amberBg,
                            textColor = amberText,
                        )
                    }
                    if (items.isEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("No Tasks", fontFamily = DisplayFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            Text(
                                text = if (syncActive) "Share or add tasks" else "Sync Notes apps",
                                fontSize = 10.5.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(amberBg)
                                .clickable(onClick = if (syncActive) onManageNotes else onOpenNotificationAccess)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = if (syncActive) "+ Add Task" else "Connect",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = amberText,
                            )
                        }
                    } else {
                        Column {
                            Text(title, fontFamily = DisplayFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(palette.trackBackground)) {
                                Box(modifier = Modifier.fillMaxWidth(notesState.progressFraction).fillMaxHeight().clip(CircleShape).background(amberBar))
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            items.take(2).forEach { item ->
                                Text(
                                    text = "${if (item.isDone) "✓" else "○"} ${item.text}",
                                    fontSize = 10.5.sp,
                                    fontWeight = if (item.isDone) FontWeight.Normal else FontWeight.Medium,
                                    color = if (item.isDone) palette.textSubtle else palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { onToggleItem(item.id) },
                                )
                            }
                        }
                    }
                }
            }
        }

        WidgetSize.SIZE_4X2 -> {
            LumioWidgetCardContainer(palette = palette, cornerRadius = cornerRadius, isGlass = isGlass, onClick = onCardClick, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (totalCount > 0) "NOTES · $doneCount/$totalCount DONE" else "NOTES · LIVE SYNC",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.5.sp,
                            color = palette.textSubtle,
                        )
                        if (!syncActive) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(amberBg)
                                    .clickable(onClick = onOpenNotificationAccess)
                                    .padding(horizontal = 9.dp, vertical = 3.dp),
                            ) {
                                Text("Sync Notes", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = amberText)
                            }
                        } else {
                            WidgetBadgePill(if (totalCount > 0) "$pct%" else "Synced", amberBg, amberText)
                        }
                    }
                    if (items.isEmpty()) {
                        WidgetInnerBox(palette = palette, cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text("No tasks yet", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                    Text(
                                        text = if (syncActive) "Add tasks or Share from your Notes app" else "Connect Notes apps or add a task",
                                        fontSize = 11.sp,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(amberBg)
                                        .clickable(onClick = onManageNotes)
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Text("+ Add", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = amberText)
                                }
                            }
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                            Text("$pct%", fontFamily = MonoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = amberText)
                        }
                        val featured = items.firstOrNull { !it.isDone } ?: items.first()
                        ChecklistTileRow(palette, featured, amberBar, amberText) { onToggleItem(featured.id) }
                    }
                }
            }
        }

        WidgetSize.SIZE_4X4 -> {
            LumioWidgetCardContainer(palette = palette, cornerRadius = cornerRadius, isGlass = isGlass, onClick = onCardClick, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (totalCount > 0) "NOTES · $doneCount/$totalCount DONE" else "NOTES · LIVE SYNC",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.5.sp,
                            color = palette.textSubtle,
                        )
                        if (!syncActive) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(amberBg)
                                    .clickable(onClick = onOpenNotificationAccess)
                                    .padding(horizontal = 9.dp, vertical = 3.dp),
                            ) {
                                Text("Sync Notes", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = amberText)
                            }
                        } else {
                            WidgetBadgePill(if (totalCount > 0) "$doneCount / $totalCount Done" else "Synced", amberBg, amberText)
                        }
                    }
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(title, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                            Text("$pct%", fontFamily = MonoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = amberText)
                        }
                        Text(subtitle, fontSize = 12.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(palette.trackBackground)) {
                            Box(modifier = Modifier.fillMaxWidth(notesState.progressFraction).fillMaxHeight().clip(CircleShape).background(amberBar))
                        }
                    }
                    if (items.isEmpty()) {
                        WidgetInnerBox(palette = palette, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("No tasks synced yet", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                Text(
                                    text = "Connect Notes notifications, link a .md/.txt file, or use Share → Lumio from Google Keep, Samsung Notes, or any Notes app.",
                                    fontSize = 11.5.sp,
                                    color = palette.textSecondary,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!notesState.notificationAccessGranted) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(amberBg)
                                                .clickable(onClick = onOpenNotificationAccess)
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Text("Connect Notes", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = amberText)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(palette.trackBackground)
                                            .clickable(onClick = onManageNotes)
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Text("+ Add / Link File", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                    }
                                }
                            }
                        }
                    } else {
                        items.take(4).forEach { item ->
                            ChecklistTileRow(palette, item, amberBar, amberText) { onToggleItem(item.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChecklistTileRow(
    palette: WidgetSurfacePalette,
    item: ChecklistItemState,
    amberBar: Color,
    amberText: Color,
    onClick: () -> Unit,
) {
    WidgetInnerBox(
        palette = palette,
        cornerRadius = 14.dp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (item.isDone) Icons.Rounded.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (item.isDone) "Completed" else "Open",
                    tint = if (item.isDone) amberBar else palette.textSubtle,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = item.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (item.isDone) palette.textSubtle else palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = if (item.isDone) "Done" else "Open",
                fontSize = 10.5.sp,
                fontWeight = if (item.isDone) FontWeight.Normal else FontWeight.SemiBold,
                color = if (item.isDone) palette.textSubtle else amberText,
            )
        }
    }
}

// 13. Lumio Countdown (Photo-backed card synced with next Calendar event if available)
@Composable
fun CountdownWidget(
    size: WidgetSize,
    cornerRadius: Dp,
    telemetry: DeviceTelemetryState,
    onCardClick: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val heightModifier = when (size) {
        WidgetSize.SIZE_2X2 -> Modifier.size(168.dp)
        WidgetSize.SIZE_4X2 -> Modifier.fillMaxWidth().height(150.dp)
        WidgetSize.SIZE_4X4 -> Modifier.fillMaxWidth().height(250.dp)
    }
    val nextEvent = telemetry.upcomingEvents.firstOrNull()
    val daysCount = if (nextEvent != null) {
        ((nextEvent.startMillis - System.currentTimeMillis()) / (1000L * 60 * 60 * 24)).toInt().coerceAtLeast(0)
    } else {
        24
    }
    val eventTitle = nextEvent?.title ?: "Kyoto Autumn Trip"
    val eventMeta = nextEvent?.let { "${it.startTimeLabel} · ${it.durationLabel}" } ?: "Dec 29, 2026"

    Box(
        modifier = heightModifier
            .shadow(8.dp, shape)
            .clip(shape)
            .then(if (onCardClick != null) Modifier.clickable(onClick = onCardClick) else Modifier),
    ) {
        LumioNetworkImage(
            url = LumioImageUrls.TRAVEL_KYOTO_AUTUMN,
            contentDescription = "Kyoto autumn",
            modifier = Modifier.fillMaxSize(),
            shape = shape,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0C0A09).copy(alpha = 0.35f),
                            Color(0xFF0C0A09).copy(alpha = 0.50f),
                            Color(0xFF0C0A09).copy(alpha = 0.92f),
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(if (size == WidgetSize.SIZE_4X4) 18.dp else 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                GlassOverlayPill(
                    when (size) {
                        WidgetSize.SIZE_2X2 -> "Kyoto"
                        WidgetSize.SIZE_4X2 -> "Countdown · 4×2"
                        WidgetSize.SIZE_4X4 -> "Countdown · 4×4"
                    }
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFFF59E0B).copy(alpha = 0.25f))
                        .border(1.dp, Color(0xFFFCD34D).copy(alpha = 0.35f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text("KE723", fontFamily = MonoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFFDE68A))
                }
            }

            val daysText = buildAnnotatedString {
                withStyle(SpanStyle(fontFamily = DisplayFontFamily, fontSize = if (size == WidgetSize.SIZE_4X4) 38.sp else 30.sp, fontWeight = FontWeight.Bold, color = Color.White)) {
                    append(daysCount.toString())
                }
                withStyle(SpanStyle(fontFamily = DisplayFontFamily, fontSize = if (size == WidgetSize.SIZE_4X4) 20.sp else 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFCD34D))) {
                    append("d")
                }
            }

            when (size) {
                WidgetSize.SIZE_2X2 -> {
                    Column {
                        Text(daysText)
                        Text(eventTitle, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(eventMeta, fontSize = 10.sp, color = Color.White.copy(alpha = 0.80f))
                    }
                }

                WidgetSize.SIZE_4X2 -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(daysText)
                            Text("$eventTitle · $eventMeta", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        CircularProgressRing(progress = 0.76f, accentColor = Color(0xFFFBBF24), trackColor = Color.White.copy(alpha = 0.22f), size = 44.dp) {
                            Text("76%", fontFamily = MonoFontFamily, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }

                WidgetSize.SIZE_4X4 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(daysText)
                                Text(eventTitle, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(eventMeta, fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f))
                            }
                            CircularProgressRing(progress = 0.76f, accentColor = Color(0xFFFBBF24), trackColor = Color.White.copy(alpha = 0.22f), size = 48.dp) {
                                Text("76%", fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF0C0A09).copy(alpha = 0.58f))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (nextEvent != null) "Starts" else "Departure", fontSize = 10.sp, color = Color.White.copy(alpha = 0.75f))
                                Text(nextEvent?.startTimeLabel ?: "Dec 29", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (nextEvent != null) "Duration" else "Return", fontSize = 10.sp, color = Color.White.copy(alpha = 0.75f))
                                Text(nextEvent?.durationLabel ?: "Jan 4", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (nextEvent != null) "Place" else "Hotel", fontSize = 10.sp, color = Color.White.copy(alpha = 0.75f))
                                Text(
                                    nextEvent?.location?.ifBlank { "Calendar" } ?: "Ace Kyoto",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFFDE68A),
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

// 14. Lumio World Clock (Live TimeZone data)
@Composable
fun WorldClockWidget(
    size: WidgetSize,
    palette: WidgetSurfacePalette,
    isGlass: Boolean,
    cornerRadius: Dp,
    telemetry: DeviceTelemetryState,
    onCardClick: (() -> Unit)?,
) {
    val violetText = if (palette.isDarkSurface) AccentVioletLight else AccentViolet
    val violetBg = AccentViolet.copy(alpha = 0.16f)
    val cities = telemetry.worldClocks.ifEmpty {
        listOf(
            WorldClockCity("SEOUL", "Seoul", "22:09", "+9h", "Tonight", true),
            WorldClockCity("LONDON", "London", "13:09", "GMT", "Afternoon", false),
            WorldClockCity("NYC", "New York", "08:09", "-5h", "Morning", false),
            WorldClockCity("TOKYO", "Tokyo", "22:09", "+9h", "Tonight", true),
        )
    }

    when (size) {
        WidgetSize.SIZE_2X2 -> {
            LumioWidgetCardContainer(palette = palette, cornerRadius = cornerRadius, isGlass = isGlass, onClick = onCardClick, modifier = Modifier.size(168.dp)) {
                Column(modifier = Modifier.fillMaxHeight().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("CLOCK", fontFamily = MonoFontFamily, fontSize = 10.sp, color = palette.textSubtle)
                        WidgetBadgePill("4", violetBg, violetText)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF1E1B4B), Color(0xFF312E81))))
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(cities[0].code, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC7D2FE))
                            Text(cities[0].offsetLabel, fontSize = 9.sp, color = Color(0xFFA5B4FC))
                        }
                        Text(cities[0].time, fontFamily = DisplayFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    WidgetInnerBox(palette = palette, cornerRadius = 12.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(cities[1].code, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                Text(cities[1].offsetLabel, fontSize = 9.sp, color = palette.textSecondary)
                            }
                            Text(cities[1].time, fontFamily = DisplayFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        }
                    }
                }
            }
        }

        WidgetSize.SIZE_4X2 -> {
            LumioWidgetCardContainer(palette = palette, cornerRadius = cornerRadius, isGlass = isGlass, onClick = onCardClick, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("WORLD CLOCK · 4×2", fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = palette.textSubtle)
                        WidgetBadgePill("4 Cities", violetBg, violetText)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        cities.forEachIndexed { idx, city ->
                            if (idx == 0 || idx == 3) {
                                val grad = if (idx == 0) listOf(Color(0xFF1E1B4B), Color(0xFF312E81)) else listOf(Color(0xFF1E293B), Color(0xFF0F172A))
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Brush.linearGradient(grad))
                                        .padding(8.dp),
                                ) {
                                    Text(city.code, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC7D2FE))
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(city.time, fontFamily = DisplayFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    Text(city.offsetLabel, fontSize = 9.sp, color = Color(0xFFA5B4FC))
                                }
                            } else {
                                WidgetInnerBox(palette = palette, cornerRadius = 14.dp, modifier = Modifier.weight(1f)) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            city.code,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (idx == 1) (if (palette.isDarkSurface) AccentAmberLight else AccentAmberDarkText) else (if (palette.isDarkSurface) Color(0xFF93C5FD) else AccentBlue),
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(city.time, fontFamily = DisplayFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                        Text(city.offsetLabel, fontSize = 9.sp, color = palette.textSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        WidgetSize.SIZE_4X4 -> {
            LumioWidgetCardContainer(palette = palette, cornerRadius = cornerRadius, isGlass = isGlass, onClick = onCardClick, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("WORLD CLOCK · 4×4", fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = palette.textSubtle)
                        WidgetBadgePill("4 Cities", violetBg, violetText)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Global Time", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                            Text("Day & night across zones", fontSize = 12.sp, color = palette.textSecondary)
                        }
                        Text(telemetry.currentDateLabel.substringAfter(", "), fontFamily = MonoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = violetText)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NightClockTile(cities[0], listOf(Color(0xFF1E1B4B), Color(0xFF312E81)), Modifier.weight(1f))
                        DayClockTile(palette, cities[1], if (palette.isDarkSurface) AccentAmberLight else AccentAmberDarkText, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DayClockTile(palette, cities[2], if (palette.isDarkSurface) Color(0xFF93C5FD) else AccentBlue, Modifier.weight(1f))
                        NightClockTile(cities[3], listOf(Color(0xFF1E293B), Color(0xFF0F172A)), Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun NightClockTile(city: WorldClockCity, gradient: List<Color>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(gradient))
            .padding(12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(city.name.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC7D2FE))
            Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = Color(0xFFC7D2FE), modifier = Modifier.size(13.dp))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(city.time, fontFamily = DisplayFontFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text("${city.offsetLabel} · ${city.periodLabel}", fontSize = 10.5.sp, color = Color(0xFFC7D2FE))
    }
}

@Composable
private fun DayClockTile(palette: WidgetSurfacePalette, city: WorldClockCity, accentColor: Color, modifier: Modifier = Modifier) {
    WidgetInnerBox(palette = palette, cornerRadius = 16.dp, modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(city.name.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = accentColor)
                Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = accentColor, modifier = Modifier.size(13.dp))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(city.time, fontFamily = DisplayFontFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
            Text("${city.offsetLabel} · ${city.periodLabel}", fontSize = 10.5.sp, color = palette.textSecondary)
        }
    }
}
