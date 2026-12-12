package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import com.example.R
import com.example.model.ChecklistItemState
import com.example.model.DailyWeatherPoint
import com.example.model.DeliveryStage
import com.example.model.DeliverySyncState
import com.example.model.DeliveryTimelineEvent
import com.example.model.DeviceTelemetryState
import com.example.model.HourlyWeatherPoint
import com.example.model.LumioImageUrls
import com.example.model.MusicPlaybackState
import com.example.model.NotesSyncState
import com.example.model.WidgetSize
import com.example.model.WidgetType
import com.example.model.WorldClockCity
import com.example.ui.components.resolveReferenceFallbackDrawable

/**
 * Pixel-faithful Canvas renderer that draws every Lumio widget onto a crisp bitmap
 * matching the exact in-app Compose UI across all 14 widget types, 3 sizes (2x2, 4x2, 4x4),
 * 4 surface themes (Light, Dark, Glass, Sage Tonal), and 4 accent colors.
 */
internal object LumioWidgetCanvasRenderer {

    private val AMBER = Color.parseColor("#F59E0B")
    private val AMBER_DARK_TEXT = Color.parseColor("#92400E")
    private val AMBER_LIGHT_TEXT = Color.parseColor("#FCD34D")
    private val VIOLET = Color.parseColor("#7C3AED")
    private val VIOLET_LIGHT = Color.parseColor("#A78BFA")
    private val BLUE = Color.parseColor("#2563EB")
    private val BLUE_LIGHT = Color.parseColor("#93C5FD")
    private val EMERALD = Color.parseColor("#10B981")

    fun render(
        context: Context,
        config: BoundWidgetConfig,
        telemetry: DeviceTelemetryState,
        musicState: MusicPlaybackState,
        checklist: List<ChecklistItemState>,
        habitDays: List<Boolean>,
        deliveryState: DeliverySyncState = DeliverySyncState(),
        notesState: NotesSyncState = NotesSyncState(items = checklist),
        allowNetworkPhoto: Boolean,
        forPreview: Boolean,
        cellWidthDp: Int = 0,
        cellHeightDp: Int = 0,
    ): Bitmap {
        // Carefully bounded pixel dimensions keep every bitmap safely under Android's 1MB Binder limit
        // while matching the actual Home Screen cell aspect ratio so circles and corners stay crisp.
        val (wPx, hPx, virtualW, virtualH) = when (config.size) {
            WidgetSize.SIZE_2X2 -> {
                val baseW = if (forPreview) 260 else 320
                val aspect = if (!forPreview && cellWidthDp > 0 && cellHeightDp > 0) {
                    (cellWidthDp.toFloat() / cellHeightDp.toFloat()).coerceIn(0.80f, 1.25f)
                } else 1f
                val targetH = (baseW / aspect).toInt().coerceIn(240, 380)
                Quad(baseW, targetH, 168f, 168f)
            }

            WidgetSize.SIZE_4X2 -> {
                val baseW = if (forPreview) 420 else 520
                val aspect = if (!forPreview && cellWidthDp > 0 && cellHeightDp > 0) {
                    (cellWidthDp.toFloat() / cellHeightDp.toFloat()).coerceIn(1.65f, 2.55f)
                } else (358f / 168f)
                val targetH = (baseW / aspect).toInt().coerceIn(190, 290)
                Quad(baseW, targetH, 358f, 168f)
            }

            WidgetSize.SIZE_4X4 -> {
                val baseW = if (forPreview) 320 else 400
                val aspect = if (!forPreview && cellWidthDp > 0 && cellHeightDp > 0) {
                    (cellWidthDp.toFloat() / cellHeightDp.toFloat()).coerceIn(0.82f, 1.20f)
                } else 1f
                val targetH = (baseW / aspect).toInt().coerceIn(300, 440)
                Quad(baseW, targetH, 358f, 358f)
            }
        }

        val bitmap = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = wPx.toFloat()
        val h = hPx.toFloat()
        val dp = minOf(w / virtualW, h / virtualH)
        val palette = LumioWidgetCanvasStyle.resolvePalette(config.surfaceTheme, config.accent)
        val fonts = LumioWidgetCanvasStyle.fonts(context)

        when (config.type) {
            WidgetType.MUSIC_GLASS -> drawMusicGlass(
                context = context,
                canvas = canvas,
                w = w,
                h = h,
                dp = dp,
                config = config,
                p = palette,
                f = fonts,
                music = musicState,
                allowNetwork = allowNetworkPhoto,
                drawInteractiveButtons = forPreview,
            )
            WidgetType.WEATHER_PREMIUM -> drawWeatherPremium(context, canvas, w, h, dp, config.size, fonts, telemetry, allowNetworkPhoto)
            WidgetType.COUNTDOWN -> drawCountdown(context, canvas, w, h, dp, config.size, fonts, telemetry, allowNetworkPhoto)
            WidgetType.BATTERY -> drawBattery(canvas, w, h, dp, config.size, palette, fonts, telemetry)
            WidgetType.STORAGE -> drawStorage(canvas, w, h, dp, config.size, palette, fonts, telemetry)
            WidgetType.WORLD_CLOCK -> drawWorldClock(canvas, w, h, dp, config.size, palette, fonts, telemetry)
            WidgetType.CALENDAR -> drawCalendar(canvas, w, h, dp, config.size, palette, fonts, telemetry)
            WidgetType.AGENDA -> drawAgenda(canvas, w, h, dp, config.size, palette, fonts, telemetry)
            WidgetType.DAY_PLANNER -> drawDayPlanner(canvas, w, h, dp, config.size, palette, fonts, telemetry)
            WidgetType.FORECAST -> drawForecast(canvas, w, h, dp, config.size, palette, fonts, telemetry)
            WidgetType.HABIT -> drawHabit(canvas, w, h, dp, config.size, palette, fonts, habitDays)
            WidgetType.NOTES -> drawNotes(canvas, w, h, dp, config.size, palette, fonts, notesState, forPreview)
            WidgetType.TRACK_HUB -> drawTrackHub(canvas, w, h, dp, config.size, palette, fonts, deliveryState, forPreview)
            WidgetType.DELIVERY -> drawDelivery(canvas, w, h, dp, config.size, palette, fonts, deliveryState, forPreview)
        }
        return bitmap
    }

    // 01. Music Glass
    private fun drawMusicGlass(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        config: BoundWidgetConfig,
        p: CanvasWidgetPalette,
        f: CanvasTypefaces,
        music: MusicPlaybackState,
        allowNetwork: Boolean,
        drawInteractiveButtons: Boolean,
    ) {
        LumioWidgetCanvasStyle.drawCardSurface(canvas, w, h, dp, p)
        val externalArt = music.albumArtBitmap?.takeIf { !it.isRecycled }
        val artUrl = music.albumArtUrl.ifBlank { LumioImageUrls.ALBUM_VELVET_HORIZON }
        val artBmp = externalArt ?: LumioWidgetCanvasStyle.loadReferenceBitmap(context, artUrl, allowNetwork, reqSize = 200)
        val trimVelvet = externalArt == null && resolveReferenceFallbackDrawable(artUrl) == R.drawable.img_album_velvet_1797015226594
        val title = music.title
        val showNativeSyncPill = !drawInteractiveButtons && !music.mediaSyncPermissionGranted

        when (config.size) {
            WidgetSize.SIZE_2X2 -> {
                val pad = 14f * dp
                LumioWidgetCanvasStyle.drawRoundedArtwork(canvas, artBmp, RectF(pad, pad, pad + 44f * dp, pad + 44f * dp), 12f * dp, trimVelvet)
                if (drawInteractiveButtons) {
                    LumioWidgetCanvasStyle.drawPlayPauseCircle(canvas, w - pad - 17f * dp, pad + 22f * dp, 17f * dp, p.accentPrimary, music.isPlaying)
                }
                val badgeLabel = if (music.isExternalSession) music.sourceAppLabel.take(12) else music.qualityBadge.take(12)
                LumioWidgetCanvasStyle.drawPillBadge(canvas, badgeLabel, pad, pad + 64f * dp, p.accentPillBg, p.accentText, dp, f.body, alignRight = false)
                val titlePaint = LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 13.5f * dp, f.display, bold = true)
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, title, pad, pad + 92f * dp, w - pad * 2, titlePaint)
                val subPaint = LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 11f * dp, f.body)
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, music.artist, pad, pad + 108f * dp, w - pad * 2, subPaint)
                LumioWidgetCanvasStyle.drawProgressBar(canvas, RectF(pad, h - pad - 5f * dp, w - pad, h - pad), music.progressFraction, p.trackBg, p.accentPrimary)
            }

            WidgetSize.SIZE_4X2 -> {
                val pad = 16f * dp
                val kickerText = if (music.isExternalSession) "NOW PLAYING · 4×2" else "GLASS AUDIO · 4×2"
                val kickerPaint = LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono)
                canvas.drawText(kickerText, pad, pad + 12f * dp, kickerPaint)
                if (!showNativeSyncPill) {
                    val headerPill = when {
                        music.isExternalSession -> music.sourceAppLabel
                        music.isPlaying -> "Playing"
                        else -> "Spatial Hi-Fi"
                    }
                    LumioWidgetCanvasStyle.drawPillBadge(canvas, headerPill, w - pad, pad + 9f * dp, p.pillBg, p.textSecondary, dp, f.body)
                }

                val rowTop = pad + 30f * dp
                LumioWidgetCanvasStyle.drawRoundedArtwork(canvas, artBmp, RectF(pad, rowTop, pad + 52f * dp, rowTop + 52f * dp), 16f * dp, trimVelvet)
                val textLeft = pad + 64f * dp
                // Reserve space on the right for Prev + Play/Pause + Next transport cluster
                val textMaxW = (w - textLeft - pad - 118f * dp).coerceAtLeast(60f * dp)
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, title, textLeft, rowTop + 22f * dp, textMaxW, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 15.5f * dp, f.display, bold = true))
                val subtitle = if (music.isExternalSession) music.artist else "${music.artist} · ${music.qualityBadge}"
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, subtitle, textLeft, rowTop + 40f * dp, textMaxW, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 12f * dp, f.body))

                if (drawInteractiveButtons) {
                    val cy = rowTop + 26f * dp
                    val playCx = w - pad - 50f * dp
                    LumioWidgetCanvasStyle.drawSkipIcon(canvas, playCx - 34f * dp, cy, 18f * dp, p.textPrimary, isNext = false)
                    LumioWidgetCanvasStyle.drawPlayPauseCircle(canvas, playCx, cy, 19f * dp, p.accentPrimary, music.isPlaying)
                    LumioWidgetCanvasStyle.drawSkipIcon(canvas, playCx + 34f * dp, cy, 18f * dp, p.textPrimary, isNext = true)
                }

                val barY = h - pad - 8f * dp
                val timePaint = LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono)
                canvas.drawText(music.elapsedLabel, pad, barY + 4f * dp, timePaint)
                val rightTimePaint = LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono, align = Paint.Align.RIGHT)
                canvas.drawText(music.totalLabel, w - pad, barY + 4f * dp, rightTimePaint)
                LumioWidgetCanvasStyle.drawProgressBar(canvas, RectF(pad + 38f * dp, barY - 3f * dp, w - pad - 38f * dp, barY + 3f * dp), music.progressFraction, p.trackBg, p.accentPrimary)
            }

            WidgetSize.SIZE_4X4 -> {
                val pad = 18f * dp
                val kickerText = if (music.isExternalSession) "NOW PLAYING · 4×4" else "GLASS AUDIO · 4×4"
                canvas.drawText(kickerText, pad, pad + 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono))
                if (!showNativeSyncPill) {
                    val headerPill = when {
                        music.isExternalSession -> music.sourceAppLabel
                        music.isPlaying -> "Playing Live"
                        else -> "Spatial Hi-Fi"
                    }
                    LumioWidgetCanvasStyle.drawPillBadge(canvas, headerPill, w - pad, pad + 10f * dp, p.pillBg, p.textSecondary, dp, f.body)
                }

                val heroTop = pad + 38f * dp
                LumioWidgetCanvasStyle.drawRoundedArtwork(canvas, artBmp, RectF(pad, heroTop, pad + 88f * dp, heroTop + 88f * dp), 18f * dp, trimVelvet)
                val textLeft = pad + 104f * dp
                val maxW = w - textLeft - pad
                LumioWidgetCanvasStyle.drawPillBadge(canvas, music.qualityBadge.take(18), textLeft, heroTop + 14f * dp, p.accentPillBg, p.accentText, dp, f.body, alignRight = false)
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, title, textLeft, heroTop + 48f * dp, maxW, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 21f * dp, f.display, bold = true))
                val artistLine = if (music.isExternalSession) music.artist else "${music.artist} · 96 kHz"
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, artistLine, textLeft, heroTop + 69f * dp, maxW, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 12.5f * dp, f.body))

                val barTop = h * 0.56f
                LumioWidgetCanvasStyle.drawProgressBar(canvas, RectF(pad, barTop, w - pad, barTop + 7f * dp), music.progressFraction, p.trackBg, p.accentPrimary)
                canvas.drawText(music.elapsedLabel, pad, barTop + 24f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 11f * dp, f.mono))
                canvas.drawText(music.totalLabel, w - pad, barTop + 24f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 11f * dp, f.mono, align = Paint.Align.RIGHT))

                if (drawInteractiveButtons) {
                    val ctrlY = h - pad - 30f * dp
                    val step = (w - pad * 2) / 5f
                    val c0 = pad + step * 0.5f
                    val c1 = pad + step * 1.5f
                    val c2 = pad + step * 2.5f
                    val c3 = pad + step * 3.5f
                    val c4 = pad + step * 4.5f
                    val shufPaint = LumioWidgetCanvasStyle.makeTextPaint(if (music.isShuffle) p.accentPrimary else p.textSecondary, 13f * dp, f.mono, bold = true, align = Paint.Align.CENTER)
                    canvas.drawText("⇄", c0, ctrlY + 5f * dp, shufPaint)
                    LumioWidgetCanvasStyle.drawSkipIcon(canvas, c1, ctrlY, 22f * dp, p.textPrimary, isNext = false)
                    LumioWidgetCanvasStyle.drawPlayPauseCircle(canvas, c2, ctrlY, 26f * dp, p.accentPrimary, music.isPlaying)
                    LumioWidgetCanvasStyle.drawSkipIcon(canvas, c3, ctrlY, 22f * dp, p.textPrimary, isNext = true)
                    LumioWidgetCanvasStyle.drawHeartIcon(canvas, c4, ctrlY, 22f * dp, p.accentPrimary, filled = music.isFavorite)
                }
            }
        }
    }

    // 08. Weather Premium (Full-bleed atmospheric sky photo card)
    private fun drawWeatherPremium(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        size: WidgetSize,
        f: CanvasTypefaces,
        t: DeviceTelemetryState,
        allowNetwork: Boolean,
    ) {
        val photo = LumioWidgetCanvasStyle.loadReferenceBitmap(context, LumioImageUrls.WEATHER_SEOUL_SKY, allowNetwork, reqSize = 420)
        LumioWidgetCanvasStyle.drawPhotoCardBackground(
            canvas, w, h, dp, photo,
            scrimTop = Color.argb(90, 2, 6, 23),
            scrimMid = Color.argb(158, 2, 6, 23),
            scrimBottom = Color.argb(238, 2, 6, 23),
            fallbackColor = Color.parseColor("#0F172A"),
        )
        val pad = if (size == WidgetSize.SIZE_4X4) 18f * dp else 14f * dp
        val glassPill = Color.argb(132, 2, 6, 23)
        val glassBorder = Color.argb(56, 255, 255, 255)
        val uvText = if (size == WidgetSize.SIZE_2X2) "UV ${t.weatherUvIndex}" else "UV ${t.weatherUvIndex} ${if (t.weatherUvIndex <= 2) "Low" else if (t.weatherUvIndex <= 5) "Mod" else "High"}"
        val cityPill = when (size) {
            WidgetSize.SIZE_2X2 -> t.weatherCity.take(9)
            WidgetSize.SIZE_4X2 -> "${t.weatherCity} · 4×2"
            WidgetSize.SIZE_4X4 -> t.weatherCity
        }
        LumioWidgetCanvasStyle.drawPillBadge(canvas, cityPill, pad, pad + 10f * dp, glassPill, Color.WHITE, dp, f.body, alignRight = false, borderColor = glassBorder)
        LumioWidgetCanvasStyle.drawPillBadge(canvas, uvText, w - pad, pad + 10f * dp, glassPill, Color.WHITE, dp, f.body, alignRight = true, borderColor = glassBorder)

        val hiLo = "H:${t.weatherHighC}° · L:${t.weatherLowC}°"
        val days = t.dailyForecast.ifEmpty {
            listOf(
                DailyWeatherPoint("Today", t.weatherHighC, t.weatherLowC, t.weatherCode),
                DailyWeatherPoint("+1d", t.weatherHighC + 1, t.weatherLowC, t.weatherCode),
                DailyWeatherPoint("+2d", t.weatherHighC, t.weatherLowC - 1, t.weatherCode),
                DailyWeatherPoint("+3d", t.weatherHighC + 2, t.weatherLowC, t.weatherCode),
                DailyWeatherPoint("+4d", t.weatherHighC + 1, t.weatherLowC - 1, t.weatherCode),
            )
        }

        when (size) {
            WidgetSize.SIZE_2X2 -> {
                canvas.drawText("${t.weatherTempC}°", pad, h - pad - 30f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.WHITE, 32f * dp, f.display, bold = true))
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, t.weatherCondition, pad, h - pad - 14f * dp, w - pad * 2, LumioWidgetCanvasStyle.makeTextPaint(Color.WHITE, 12f * dp, f.body, bold = true))
                canvas.drawText(hiLo, pad, h - pad, LumioWidgetCanvasStyle.makeTextPaint(Color.argb(225, 255, 255, 255), 10.5f * dp, f.body))
            }

            WidgetSize.SIZE_4X2 -> {
                canvas.drawText("${t.weatherTempC}°", pad, h - pad - 20f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.WHITE, 34f * dp, f.display, bold = true))
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, "${t.weatherCondition} · $hiLo", pad, h - pad - 2f * dp, w * 0.52f, LumioWidgetCanvasStyle.makeTextPaint(Color.WHITE, 12f * dp, f.body, bold = true))

                val stripRect = RectF(w - pad - 134f * dp, h - pad - 44f * dp, w - pad, h - pad)
                val boxBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(145, 2, 6, 23) }
                val boxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = dp; color = glassBorder }
                canvas.drawRoundRect(stripRect, 14f * dp, 14f * dp, boxBg)
                canvas.drawRoundRect(stripRect, 14f * dp, 14f * dp, boxBorder)
                val colW = stripRect.width() / 3f
                days.take(3).forEachIndexed { idx, d ->
                    val cx = stripRect.left + colW * (idx + 0.5f)
                    canvas.drawText(d.dayLabel.take(3), cx, stripRect.top + 16f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.argb(200, 255, 255, 255), 10f * dp, f.body, align = Paint.Align.CENTER))
                    canvas.drawText("${d.highC}°", cx, stripRect.top + 33f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.WHITE, 12f * dp, f.display, bold = true, align = Paint.Align.CENTER))
                }
            }

            WidgetSize.SIZE_4X4 -> {
                val midY = h - pad - 96f * dp
                canvas.drawText("${t.weatherTempC}°", pad, midY, LumioWidgetCanvasStyle.makeTextPaint(Color.WHITE, 46f * dp, f.display, bold = true))
                canvas.drawText(t.weatherCondition, pad, midY + 20f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.WHITE, 15f * dp, f.display, bold = true))
                canvas.drawText(hiLo, w - pad, midY - 4f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.WHITE, 12.5f * dp, f.body, align = Paint.Align.RIGHT))
                canvas.drawText("Feels ${t.weatherFeelsLikeC}° · ${t.weatherHumidityPct}% RH", w - pad, midY + 14f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.argb(225, 255, 255, 255), 11.5f * dp, f.body, align = Paint.Align.RIGHT))

                val stripRect = RectF(pad, h - pad - 62f * dp, w - pad, h - pad)
                canvas.drawRoundRect(stripRect, 16f * dp, 16f * dp, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(145, 2, 6, 23) })
                canvas.drawRoundRect(stripRect, 16f * dp, 16f * dp, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = dp; color = glassBorder })
                val colW = stripRect.width() / 5f
                days.take(5).forEachIndexed { idx, d ->
                    val cx = stripRect.left + colW * (idx + 0.5f)
                    if (idx == 0) {
                        val hl = RectF(stripRect.left + 4f * dp, stripRect.top + 5f * dp, stripRect.left + colW - 2f * dp, stripRect.bottom - 5f * dp)
                        canvas.drawRoundRect(hl, 11f * dp, 11f * dp, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(34, 255, 255, 255) })
                    }
                    canvas.drawText(d.dayLabel.take(3), cx, stripRect.top + 18f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.argb(200, 255, 255, 255), 10f * dp, f.body, align = Paint.Align.CENTER))
                    canvas.drawText("${d.highC}°", cx, stripRect.top + 36f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.WHITE, 12.5f * dp, f.display, bold = true, align = Paint.Align.CENTER))
                    canvas.drawText("${d.lowC}°", cx, stripRect.top + 52f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.argb(185, 255, 255, 255), 10f * dp, f.body, align = Paint.Align.CENTER))
                }
            }
        }
    }

    // 13. Countdown (Full-bleed Kyoto autumn photo card)
    private fun drawCountdown(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        size: WidgetSize,
        f: CanvasTypefaces,
        t: DeviceTelemetryState,
        allowNetwork: Boolean,
    ) {
        val photo = LumioWidgetCanvasStyle.loadReferenceBitmap(context, LumioImageUrls.TRAVEL_KYOTO_AUTUMN, allowNetwork, reqSize = 420)
        LumioWidgetCanvasStyle.drawPhotoCardBackground(
            canvas, w, h, dp, photo,
            scrimTop = Color.argb(88, 12, 10, 9),
            scrimMid = Color.argb(132, 12, 10, 9),
            scrimBottom = Color.argb(235, 12, 10, 9),
            fallbackColor = Color.parseColor("#1C1917"),
        )
        val pad = if (size == WidgetSize.SIZE_4X4) 18f * dp else 14f * dp
        val nextEv = t.upcomingEvents.firstOrNull()
        val daysCount = if (nextEv != null) {
            ((nextEv.startMillis - System.currentTimeMillis()) / (1000L * 60 * 60 * 24)).toInt().coerceAtLeast(0)
        } else 24
        val title = nextEv?.title ?: "Kyoto Autumn Trip"
        val meta = nextEv?.let { "${it.startTimeLabel} · ${it.durationLabel}" } ?: "Dec 29, 2026"

        val label = when (size) {
            WidgetSize.SIZE_2X2 -> "Kyoto"
            WidgetSize.SIZE_4X2 -> "Countdown · 4×2"
            WidgetSize.SIZE_4X4 -> "Countdown · 4×4"
        }
        LumioWidgetCanvasStyle.drawPillBadge(canvas, label, pad, pad + 10f * dp, Color.argb(130, 12, 10, 9), Color.WHITE, dp, f.body, alignRight = false, borderColor = Color.argb(56, 255, 255, 255))
        LumioWidgetCanvasStyle.drawPillBadge(canvas, "KE723", w - pad, pad + 10f * dp, Color.argb(72, 245, 158, 11), Color.parseColor("#FDE68A"), dp, f.mono, alignRight = true, borderColor = Color.argb(95, 252, 211, 77))

        val daySize = if (size == WidgetSize.SIZE_4X4) 40f * dp else 32f * dp
        val dayPaint = LumioWidgetCanvasStyle.makeTextPaint(Color.WHITE, daySize, f.display, bold = true)
        val suffixPaint = LumioWidgetCanvasStyle.makeTextPaint(Color.parseColor("#FCD34D"), daySize * 0.55f, f.display, bold = true)
        val numStr = daysCount.toString()

        when (size) {
            WidgetSize.SIZE_2X2 -> {
                val baseY = h - pad - 30f * dp
                canvas.drawText(numStr, pad, baseY, dayPaint)
                canvas.drawText("d", pad + dayPaint.measureText(numStr) + 2f * dp, baseY, suffixPaint)
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, title, pad, h - pad - 13f * dp, w - pad * 2, LumioWidgetCanvasStyle.makeTextPaint(Color.WHITE, 12f * dp, f.body, bold = true))
                canvas.drawText(meta, pad, h - pad, LumioWidgetCanvasStyle.makeTextPaint(Color.argb(205, 255, 255, 255), 10f * dp, f.body))
            }

            WidgetSize.SIZE_4X2 -> {
                val baseY = h - pad - 20f * dp
                canvas.drawText(numStr, pad, baseY, dayPaint)
                canvas.drawText("d", pad + dayPaint.measureText(numStr) + 2f * dp, baseY, suffixPaint)
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, "$title · $meta", pad, h - pad - 2f * dp, w - pad * 2 - 58f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.WHITE, 12f * dp, f.body, bold = true))
                LumioWidgetCanvasStyle.drawCircularRing(canvas, w - pad - 24f * dp, h - pad - 24f * dp, 44f * dp, 4f * dp, 0.76f, Color.argb(60, 255, 255, 255), Color.parseColor("#FBBF24"), "76%", Color.WHITE, f.mono, dp)
            }

            WidgetSize.SIZE_4X4 -> {
                val baseY = h - pad - 108f * dp
                canvas.drawText(numStr, pad, baseY, dayPaint)
                canvas.drawText("d", pad + dayPaint.measureText(numStr) + 2f * dp, baseY, suffixPaint)
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, title, pad, baseY + 20f * dp, w - pad * 2 - 64f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.WHITE, 16f * dp, f.display, bold = true))
                canvas.drawText(meta, pad, baseY + 37f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.argb(215, 255, 255, 255), 12f * dp, f.body))
                LumioWidgetCanvasStyle.drawCircularRing(canvas, w - pad - 26f * dp, baseY + 8f * dp, 50f * dp, 4.5f * dp, 0.76f, Color.argb(60, 255, 255, 255), Color.parseColor("#FBBF24"), "76%", Color.WHITE, f.mono, dp)

                val strip = RectF(pad, h - pad - 54f * dp, w - pad, h - pad)
                canvas.drawRoundRect(strip, 14f * dp, 14f * dp, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(150, 12, 10, 9) })
                canvas.drawRoundRect(strip, 14f * dp, 14f * dp, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = dp; color = Color.argb(46, 255, 255, 255) })
                val cols = listOf(
                    (if (nextEv != null) "Starts" else "Departure") to (nextEv?.startTimeLabel ?: "Dec 29"),
                    (if (nextEv != null) "Duration" else "Return") to (nextEv?.durationLabel ?: "Jan 4"),
                    (if (nextEv != null) "Place" else "Hotel") to (nextEv?.location?.ifBlank { "Calendar" } ?: "Ace Kyoto"),
                )
                val colW = (strip.width() - 20f * dp) / 3f
                cols.forEachIndexed { idx, (k, v) ->
                    val lx = strip.left + 10f * dp + colW * idx
                    canvas.drawText(k, lx, strip.top + 19f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.argb(190, 255, 255, 255), 10f * dp, f.body))
                    LumioWidgetCanvasStyle.drawEllipsizedText(canvas, v, lx, strip.top + 38f * dp, colW - 6f * dp, LumioWidgetCanvasStyle.makeTextPaint(if (idx == 2) Color.parseColor("#FDE68A") else Color.WHITE, 12f * dp, f.body, bold = true))
                }
            }
        }
    }

    // 10. Battery
    private fun drawBattery(canvas: Canvas, w: Float, h: Float, dp: Float, size: WidgetSize, p: CanvasWidgetPalette, f: CanvasTypefaces, t: DeviceTelemetryState) {
        LumioWidgetCanvasStyle.drawCardSurface(canvas, w, h, dp, p)
        val pct = t.batteryPercent
        val frac = pct / 100f
        when (size) {
            WidgetSize.SIZE_2X2 -> {
                val pad = 14f * dp
                canvas.drawText("BATTERY", pad, pad + 11f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10f * dp, f.mono))
                LumioWidgetCanvasStyle.drawBoltIcon(canvas, w - pad - 8f * dp, pad + 8f * dp, 16f * dp, p.accentPrimary)
                canvas.drawText("$pct%", pad, h * 0.57f, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 32f * dp, f.display, bold = true))
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, t.batteryStatusLabel.substringBefore(" ·"), pad, h * 0.57f + 18f * dp, w - pad * 2, LumioWidgetCanvasStyle.makeTextPaint(p.accentText, 11.5f * dp, f.body, bold = true))
                LumioWidgetCanvasStyle.drawProgressBar(canvas, RectF(pad, h - pad - 7f * dp, w - pad, h - pad), frac, p.trackBg, p.accentPrimary)
            }

            WidgetSize.SIZE_4X2 -> {
                val pad = 16f * dp
                val cy = h / 2f
                LumioWidgetCanvasStyle.drawCircularRing(canvas, pad + 26f * dp, cy, 52f * dp, 4.5f * dp, frac, p.trackBg, p.accentPrimary, null, p.textPrimary, f.mono, dp)
                LumioWidgetCanvasStyle.drawBoltIcon(canvas, pad + 26f * dp, cy, 20f * dp, p.accentPrimary)
                val tx = pad + 64f * dp
                canvas.drawText("$pct%", tx, cy + 2f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 26f * dp, f.display, bold = true))
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, t.batteryStatusLabel, tx, cy + 20f * dp, w * 0.36f, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 11.5f * dp, f.body))

                drawSmallStatTile(canvas, RectF(w - pad - 122f * dp, cy - 22f * dp, w - pad - 65f * dp, cy + 22f * dp), "Temp", "${"%.0f".format(t.batteryTempC)}°C", p, f, dp)
                drawSmallStatTile(canvas, RectF(w - pad - 57f * dp, cy - 22f * dp, w - pad, cy + 22f * dp), "Audio", "${t.mediaVolumePercent}%", p, f, dp)
            }

            WidgetSize.SIZE_4X4 -> {
                val pad = 18f * dp
                canvas.drawText("POWER · DEVICE · 4×4", pad, pad + 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono))
                val badge = when {
                    t.isCharging -> "${t.chargeSource} Charging"
                    t.isPowerSaveMode -> "Power Saver"
                    else -> "On Battery"
                }
                LumioWidgetCanvasStyle.drawPillBadge(canvas, badge, w - pad, pad + 10f * dp, p.accentPillBg, p.accentText, dp, f.body)

                val heroY = h * 0.36f
                canvas.drawText("$pct%", pad, heroY, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 44f * dp, f.display, bold = true))
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, t.batteryStatusLabel, pad, heroY + 22f * dp, w * 0.65f, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 12.5f * dp, f.body))
                LumioWidgetCanvasStyle.drawCircularRing(canvas, w - pad - 32f * dp, heroY - 6f * dp, 64f * dp, 5.5f * dp, frac, p.trackBg, p.accentPrimary, null, p.textPrimary, f.mono, dp)
                LumioWidgetCanvasStyle.drawBoltIcon(canvas, w - pad - 32f * dp, heroY - 6f * dp, 24f * dp, p.accentPrimary)

                val barY = h * 0.56f
                LumioWidgetCanvasStyle.drawProgressBar(canvas, RectF(pad, barY, w - pad, barY + 9f * dp), frac, p.trackBg, p.accentPrimary)

                val tileTop = h - pad - 64f * dp
                val tileW = (w - pad * 2 - 16f * dp) / 3f
                drawSmallStatTile(canvas, RectF(pad, tileTop, pad + tileW, h - pad), "Source", t.chargeSource, p, f, dp)
                drawSmallStatTile(canvas, RectF(pad + tileW + 8f * dp, tileTop, pad + tileW * 2 + 8f * dp, h - pad), "Temp", "${"%.1f".format(t.batteryTempC)}°C", p, f, dp)
                drawSmallStatTile(canvas, RectF(pad + tileW * 2 + 16f * dp, tileTop, w - pad, h - pad), "Audio", "${t.mediaVolumePercent}%", p, f, dp)
            }
        }
    }

    // 11. Storage
    private fun drawStorage(canvas: Canvas, w: Float, h: Float, dp: Float, size: WidgetSize, p: CanvasWidgetPalette, f: CanvasTypefaces, t: DeviceTelemetryState) {
        LumioWidgetCanvasStyle.drawCardSurface(canvas, w, h, dp, p)
        val freePct = (100 - t.storageUsedPercent).coerceIn(1, 99)
        when (size) {
            WidgetSize.SIZE_2X2 -> {
                val pad = 14f * dp
                canvas.drawText("STORAGE", pad, pad + 11f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10f * dp, f.mono))
                LumioWidgetCanvasStyle.drawPillBadge(canvas, "${t.storageFreeGb} GB", w - pad, pad + 9f * dp, p.accentPillBg, p.accentText, dp, f.body)
                canvas.drawText("${t.storageUsedPercent}%", pad, h * 0.58f, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 32f * dp, f.display, bold = true))
                canvas.drawText("${t.storageUsedGb} / ${t.storageTotalGb} GB", pad, h * 0.58f + 18f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 11f * dp, f.body))
                drawSegmentedStorageBar(canvas, RectF(pad, h - pad - 8f * dp, w - pad, h - pad), t.storageUsedPercent, p.trackBg, dp)
            }

            WidgetSize.SIZE_4X2 -> {
                val pad = 16f * dp
                canvas.drawText("STORAGE · 4×2", pad, pad + 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono))
                LumioWidgetCanvasStyle.drawPillBadge(canvas, "${t.storageFreeGb} GB Free", w - pad, pad + 10f * dp, p.accentPillBg, p.accentText, dp, f.body)
                val midY = h * 0.60f
                val pctPaint = LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 28f * dp, f.display, bold = true)
                val pctStr = "${t.storageUsedPercent}%"
                canvas.drawText(pctStr, pad, midY, pctPaint)
                canvas.drawText("${t.storageUsedGb} / ${t.storageTotalGb} GB", pad + pctPaint.measureText(pctStr) + 10f * dp, midY - 2f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 12.5f * dp, f.body))
                canvas.drawText("$freePct% Free", w - pad, midY - 2f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.accentText, 12.5f * dp, f.mono, bold = true, align = Paint.Align.RIGHT))
                drawSegmentedStorageBar(canvas, RectF(pad, h - pad - 10f * dp, w - pad, h - pad), t.storageUsedPercent, p.trackBg, dp)
            }

            WidgetSize.SIZE_4X4 -> {
                val pad = 18f * dp
                canvas.drawText("STORAGE & RAM · 4×4", pad, pad + 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono))
                LumioWidgetCanvasStyle.drawPillBadge(canvas, "${t.storageFreeGb} GB Free", w - pad, pad + 10f * dp, p.accentPillBg, p.accentText, dp, f.body)

                val heroY = h * 0.31f
                canvas.drawText("${t.storageUsedPercent}%", pad, heroY, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 40f * dp, f.display, bold = true))
                canvas.drawText("${t.storageUsedGb} / ${t.storageTotalGb} GB · ${t.storageFreeGb} GB available", pad, heroY + 20f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 12f * dp, f.body))
                canvas.drawText("$freePct% Free", w - pad, heroY - 2f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.accentText, 12.5f * dp, f.mono, bold = true, align = Paint.Align.RIGHT))

                drawSegmentedStorageBar(canvas, RectF(pad, h * 0.45f, w - pad, h * 0.45f + 10f * dp), t.storageUsedPercent, p.trackBg, dp)

                canvas.drawText("Memory (RAM)", pad, h * 0.58f, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 11.5f * dp, f.body))
                canvas.drawText("${"%.1f".format(t.ramUsedGb)} / ${"%.1f".format(t.ramTotalGb)} GB (${t.ramUsedPercent}%)", w - pad, h * 0.58f, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono, align = Paint.Align.RIGHT))
                LumioWidgetCanvasStyle.drawProgressBar(canvas, RectF(pad, h * 0.61f, w - pad, h * 0.61f + 7f * dp), t.ramUsedPercent / 100f, p.trackBg, AMBER)

                val tileTop = h - pad - 64f * dp
                val tileW = (w - pad * 2 - 16f * dp) / 3f
                drawDotBreakdownTile(canvas, RectF(pad, tileTop, pad + tileW, h - pad), VIOLET, "Used", "${t.storageUsedGb} GB", p, f, dp)
                drawDotBreakdownTile(canvas, RectF(pad + tileW + 8f * dp, tileTop, pad + tileW * 2 + 8f * dp, h - pad), BLUE, "Free", "${t.storageFreeGb} GB", p, f, dp)
                drawDotBreakdownTile(canvas, RectF(pad + tileW * 2 + 16f * dp, tileTop, w - pad, h - pad), AMBER, "RAM", "${t.ramUsedPercent}%", p, f, dp)
            }
        }
    }

    // 14. World Clock
    private fun drawWorldClock(canvas: Canvas, w: Float, h: Float, dp: Float, size: WidgetSize, p: CanvasWidgetPalette, f: CanvasTypefaces, t: DeviceTelemetryState) {
        LumioWidgetCanvasStyle.drawCardSurface(canvas, w, h, dp, p)
        val violetText = if (p.isDark) VIOLET_LIGHT else VIOLET
        val violetBg = Color.argb(42, 124, 58, 237)
        val cities = t.worldClocks.ifEmpty {
            listOf(
                WorldClockCity("SEOUL", "Seoul", t.localTimeFormatted, "+9h", "Tonight", true),
                WorldClockCity("LONDON", "London", "13:09", "GMT", "Afternoon", false),
                WorldClockCity("NYC", "New York", "08:09", "-5h", "Morning", false),
                WorldClockCity("TOKYO", "Tokyo", "22:09", "+9h", "Tonight", true),
            )
        }
        when (size) {
            WidgetSize.SIZE_2X2 -> {
                val pad = 14f * dp
                canvas.drawText("CLOCK", pad, pad + 11f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10f * dp, f.mono))
                LumioWidgetCanvasStyle.drawPillBadge(canvas, "4", w - pad, pad + 9f * dp, violetBg, violetText, dp, f.body)
                val r1 = RectF(pad, pad + 32f * dp, w - pad, pad + 78f * dp)
                drawNightClockRect(canvas, r1, cities[0], Color.parseColor("#1E1B4B"), Color.parseColor("#312E81"), f, dp, compact = true)
                val r2 = RectF(pad, h - pad - 46f * dp, w - pad, h - pad)
                val c1 = cities.getOrElse(1) { cities[0] }
                LumioWidgetCanvasStyle.drawInnerBox(canvas, r2, 12f * dp, p, dp)
                canvas.drawText(c1.code.take(5), r2.left + 8f * dp, r2.top + 19f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 9.5f * dp, f.body, bold = true))
                canvas.drawText(c1.offsetLabel, r2.left + 8f * dp, r2.top + 33f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 9f * dp, f.body))
                canvas.drawText(c1.time, r2.right - 8f * dp, r2.centerY() + 6f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 16f * dp, f.display, bold = true, align = Paint.Align.RIGHT))
            }

            WidgetSize.SIZE_4X2 -> {
                val pad = 16f * dp
                canvas.drawText("WORLD CLOCK · 4×2", pad, pad + 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono))
                LumioWidgetCanvasStyle.drawPillBadge(canvas, "4 Cities", w - pad, pad + 10f * dp, violetBg, violetText, dp, f.body)
                val top = pad + 30f * dp
                val tileW = (w - pad * 2 - 18f * dp) / 4f
                cities.take(4).forEachIndexed { idx, c ->
                    val rect = RectF(pad + idx * (tileW + 6f * dp), top, pad + idx * (tileW + 6f * dp) + tileW, h - pad)
                    if (idx == 0 || idx == 3) {
                        val cStart = if (idx == 0) Color.parseColor("#1E1B4B") else Color.parseColor("#1E293B")
                        val cEnd = if (idx == 0) Color.parseColor("#312E81") else Color.parseColor("#0F172A")
                        val grad = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, cStart, cEnd, Shader.TileMode.CLAMP) }
                        canvas.drawRoundRect(rect, 14f * dp, 14f * dp, grad)
                        canvas.drawText(c.code.take(5), rect.left + 8f * dp, rect.top + 18f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.parseColor("#C7D2FE"), 9f * dp, f.body, bold = true))
                        canvas.drawText(c.time, rect.left + 8f * dp, rect.top + 44f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.WHITE, 16f * dp, f.display, bold = true))
                        canvas.drawText(c.offsetLabel, rect.left + 8f * dp, rect.bottom - 10f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.parseColor("#A5B4FC"), 9.5f * dp, f.body))
                    } else {
                        LumioWidgetCanvasStyle.drawInnerBox(canvas, rect, 14f * dp, p, dp)
                        val labelCol = if (idx == 1) (if (p.isDark) AMBER_LIGHT_TEXT else AMBER_DARK_TEXT) else (if (p.isDark) BLUE_LIGHT else BLUE)
                        canvas.drawText(c.code.take(5), rect.left + 8f * dp, rect.top + 18f * dp, LumioWidgetCanvasStyle.makeTextPaint(labelCol, 9f * dp, f.body, bold = true))
                        canvas.drawText(c.time, rect.left + 8f * dp, rect.top + 44f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 16f * dp, f.display, bold = true))
                        canvas.drawText(c.offsetLabel, rect.left + 8f * dp, rect.bottom - 10f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 9.5f * dp, f.body))
                    }
                }
            }

            WidgetSize.SIZE_4X4 -> {
                val pad = 18f * dp
                canvas.drawText("WORLD CLOCK · 4×4", pad, pad + 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono))
                LumioWidgetCanvasStyle.drawPillBadge(canvas, "4 Cities", w - pad, pad + 10f * dp, violetBg, violetText, dp, f.body)
                canvas.drawText("Global Time", pad, pad + 42f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 21f * dp, f.display, bold = true))
                canvas.drawText("Day & night across zones", pad, pad + 59f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 12f * dp, f.body))
                canvas.drawText(t.currentDateLabel.substringAfter(", "), w - pad, pad + 44f * dp, LumioWidgetCanvasStyle.makeTextPaint(violetText, 12f * dp, f.mono, bold = true, align = Paint.Align.RIGHT))

                val gridTop = pad + 78f * dp
                val gap = 10f * dp
                val colW = (w - pad * 2 - gap) / 2f
                val rowH = (h - pad - gridTop - gap) / 2f
                val c0 = cities.getOrElse(0) { cities[0] }
                val c1 = cities.getOrElse(1) { cities[0] }
                val c2 = cities.getOrElse(2) { cities[0] }
                val c3 = cities.getOrElse(3) { cities[0] }

                drawNightClockRect(canvas, RectF(pad, gridTop, pad + colW, gridTop + rowH), c0, Color.parseColor("#1E1B4B"), Color.parseColor("#312E81"), f, dp, compact = false)
                drawDayClockRect(canvas, RectF(pad + colW + gap, gridTop, w - pad, gridTop + rowH), c1, if (p.isDark) AMBER_LIGHT_TEXT else AMBER_DARK_TEXT, p, f, dp)
                drawDayClockRect(canvas, RectF(pad, gridTop + rowH + gap, pad + colW, h - pad), c2, if (p.isDark) BLUE_LIGHT else BLUE, p, f, dp)
                drawNightClockRect(canvas, RectF(pad + colW + gap, gridTop + rowH + gap, w - pad, h - pad), c3, Color.parseColor("#1E293B"), Color.parseColor("#0F172A"), f, dp, compact = false)
            }
        }
    }

    // 06. Calendar
    private fun drawCalendar(canvas: Canvas, w: Float, h: Float, dp: Float, size: WidgetSize, p: CanvasWidgetPalette, f: CanvasTypefaces, t: DeviceTelemetryState) {
        LumioWidgetCanvasStyle.drawCardSurface(canvas, w, h, dp, p)
        val violetText = if (p.isDark) VIOLET_LIGHT else VIOLET
        val violetBg = Color.argb(42, 124, 58, 237)
        val first = t.upcomingEvents.getOrNull(0)
        val second = t.upcomingEvents.getOrNull(1)
        val emptyTitle = if (t.calendarPermissionGranted) "No events today" else "Connect Calendar"
        val emptyMeta = if (t.calendarPermissionGranted) "Auto-synced" else "Allow access"

        when (size) {
            WidgetSize.SIZE_2X2 -> {
                val pad = 14f * dp
                canvas.drawText(t.currentMonthShort, pad, pad + 11f * dp, LumioWidgetCanvasStyle.makeTextPaint(violetText, 10f * dp, f.mono, bold = true))
                canvas.drawText(t.currentDayOfWeekShort, w - pad, pad + 11f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10f * dp, f.mono, align = Paint.Align.RIGHT))
                canvas.drawText(t.currentDayOfMonth.toString(), pad, h * 0.56f, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 46f * dp, f.display, bold = true))
                val box = RectF(pad, h - pad - 42f * dp, w - pad, h - pad)
                LumioWidgetCanvasStyle.drawInnerBox(canvas, box, 12f * dp, p, dp)
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, first?.title ?: emptyTitle, box.left + 9f * dp, box.top + 17f * dp, box.width() - 18f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 11f * dp, f.body, bold = true))
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, first?.let { "${it.startTimeLabel} · ${it.durationLabel}" } ?: emptyMeta, box.left + 9f * dp, box.top + 32f * dp, box.width() - 18f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 9.5f * dp, f.body))
            }

            WidgetSize.SIZE_4X2 -> {
                val pad = 16f * dp
                canvas.drawText("${t.currentMonthShort.take(3)} · ${t.currentDayOfWeekShort}", pad, pad + 32f * dp, LumioWidgetCanvasStyle.makeTextPaint(violetText, 10.5f * dp, f.mono, bold = true))
                canvas.drawText(t.currentDayOfMonth.toString(), pad, pad + 84f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 44f * dp, f.display, bold = true))

                val rx = pad + 88f * dp
                drawEventRowBox(canvas, RectF(rx, pad + 18f * dp, w - pad, pad + 62f * dp), first?.title ?: emptyTitle, first?.startTimeLabel ?: "Live", p, f, dp, violetText)
                drawEventRowBox(canvas, RectF(rx, pad + 72f * dp, w - pad, pad + 116f * dp), second?.title ?: emptyMeta, second?.startTimeLabel ?: "Auto", p, f, dp, p.textSubtle)
            }

            WidgetSize.SIZE_4X4 -> {
                val pad = 18f * dp
                canvas.drawText("CALENDAR · 4×4", pad, pad + 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono))
                canvas.drawText(t.currentMonthHeader, pad, pad + 34f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 20f * dp, f.display, bold = true))
                LumioWidgetCanvasStyle.drawPillBadge(canvas, "Today · ${t.currentDayOfMonth}", w - pad, pad + 18f * dp, violetBg, violetText, dp, f.body)

                val headers = listOf("S", "M", "T", "W", "T", "F", "S")
                val colW = (w - pad * 2) / 7f
                val hdrY = pad + 58f * dp
                headers.forEachIndexed { i, ch ->
                    canvas.drawText(ch, pad + colW * (i + 0.5f), hdrY, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 11f * dp, f.mono, align = Paint.Align.CENTER))
                }
                val rows = t.calendarWeekRows.take(5)
                val gridStartY = hdrY + 14f * dp
                val rowH = 32f * dp
                rows.forEachIndexed { rIdx, week ->
                    val cy = gridStartY + rIdx * rowH + rowH / 2f
                    week.forEachIndexed { cIdx, cell ->
                        val cx = pad + colW * (cIdx + 0.5f)
                        if (cell.isToday) {
                            canvas.drawCircle(cx, cy, 13f * dp, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = VIOLET })
                        }
                        val col = when {
                            cell.isToday -> Color.WHITE
                            !cell.isCurrentMonth -> p.textSubtle
                            cell.hasEvent -> violetText
                            else -> p.textPrimary
                        }
                        val tp = LumioWidgetCanvasStyle.makeTextPaint(col, 11.5f * dp, f.mono, bold = cell.isToday || cell.hasEvent, align = Paint.Align.CENTER)
                        canvas.drawText(cell.dayNumber, cx, cy - (tp.descent() + tp.ascent()) / 2f, tp)
                    }
                }

                val bTop = h - pad - 54f * dp
                val bw = (w - pad * 2 - 8f * dp) / 2f
                drawMiniEventBox(canvas, RectF(pad, bTop, pad + bw, h - pad), first?.startTimeLabel?.uppercase() ?: "TODAY", first?.title ?: emptyTitle, violetText, p, f, dp)
                drawMiniEventBox(canvas, RectF(pad + bw + 8f * dp, bTop, w - pad, h - pad), second?.startTimeLabel?.uppercase() ?: "NEXT", second?.title ?: emptyMeta, if (p.isDark) AMBER_LIGHT_TEXT else AMBER_DARK_TEXT, p, f, dp)
            }
        }
    }

    // 05. Agenda & 07. Day Planner
    private fun drawAgenda(canvas: Canvas, w: Float, h: Float, dp: Float, size: WidgetSize, p: CanvasWidgetPalette, f: CanvasTypefaces, t: DeviceTelemetryState) {
        drawScheduleWidget(canvas, w, h, dp, size, p, f, t, kicker = "AGENDA", bigTitle = "Upcoming Events")
    }

    private fun drawDayPlanner(canvas: Canvas, w: Float, h: Float, dp: Float, size: WidgetSize, p: CanvasWidgetPalette, f: CanvasTypefaces, t: DeviceTelemetryState) {
        drawScheduleWidget(canvas, w, h, dp, size, p, f, t, kicker = "DAY PLANNER", bigTitle = "Today's Blocks")
    }

    private fun drawScheduleWidget(canvas: Canvas, w: Float, h: Float, dp: Float, size: WidgetSize, p: CanvasWidgetPalette, f: CanvasTypefaces, t: DeviceTelemetryState, kicker: String, bigTitle: String) {
        LumioWidgetCanvasStyle.drawCardSurface(canvas, w, h, dp, p)
        val amberText = if (p.isDark) AMBER_LIGHT_TEXT else AMBER_DARK_TEXT
        val amberBg = Color.argb(42, 245, 158, 11)
        val violetText = if (p.isDark) VIOLET_LIGHT else VIOLET
        val emeraldText = if (p.isDark) Color.parseColor("#34D399") else Color.parseColor("#065F46")
        val events = t.upcomingEvents
        val first = events.getOrNull(0)
        val second = events.getOrNull(1)
        val third = events.getOrNull(2)
        val emptyTitle = if (t.calendarPermissionGranted) "All Clear Today" else "Connect Calendar"
        val emptySub = if (t.calendarPermissionGranted) "No upcoming events" else "Allow Calendar access"

        when (size) {
            WidgetSize.SIZE_2X2 -> {
                val pad = 14f * dp
                canvas.drawText(kicker.take(7), pad, pad + 11f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10f * dp, f.mono))
                LumioWidgetCanvasStyle.drawPillBadge(canvas, first?.startTimeLabel ?: "${events.size}", w - pad, pad + 9f * dp, amberBg, amberText, dp, f.body)
                canvas.drawText(first?.startTimeLabel ?: t.currentDayOfWeekShort, pad, h * 0.48f, LumioWidgetCanvasStyle.makeTextPaint(amberText, 12f * dp, f.mono, bold = true))
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, first?.title ?: emptyTitle, pad, h * 0.62f, w - pad * 2, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 14f * dp, f.display, bold = true))
                LumioWidgetCanvasStyle.drawEllipsizedText(canvas, second?.let { "Next: ${it.startTimeLabel} ${it.title}" } ?: emptySub, pad, h - pad, w - pad * 2, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 10.5f * dp, f.body))
            }

            WidgetSize.SIZE_4X2 -> {
                val pad = 16f * dp
                canvas.drawText("$kicker · 4×2", pad, pad + 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono))
                LumioWidgetCanvasStyle.drawPillBadge(canvas, t.currentDateLabel, w - pad, pad + 10f * dp, p.pillBg, p.textSecondary, dp, f.body)
                drawEventRowBox(canvas, RectF(pad, pad + 32f * dp, w - pad, pad + 78f * dp), "${first?.startTimeLabel ?: t.currentDayOfWeekShort}  ${first?.title ?: emptyTitle}", first?.durationLabel ?: "Live", p, f, dp, amberText)
                drawEventRowBox(canvas, RectF(pad, h - pad - 46f * dp, w - pad, h - pad), "${second?.startTimeLabel ?: "—"}  ${second?.title ?: emptySub}", second?.durationLabel ?: "Auto", p, f, dp, violetText)
            }

            WidgetSize.SIZE_4X4 -> {
                val pad = 18f * dp
                canvas.drawText("$kicker · 4×4 · LIVE", pad, pad + 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono))
                canvas.drawText(bigTitle, pad, pad + 36f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 21f * dp, f.display, bold = true))
                LumioWidgetCanvasStyle.drawPillBadge(canvas, t.currentDateLabel, w - pad, pad + 18f * dp, amberBg, amberText, dp, f.body)

                val items = listOf(
                    Triple(first?.startTimeLabel ?: t.currentDayOfWeekShort, first?.title ?: emptyTitle, (first?.durationLabel ?: "Auto") to amberText),
                    Triple(second?.startTimeLabel ?: "—", second?.title ?: emptySub, (second?.durationLabel ?: "Live") to violetText),
                    Triple(third?.startTimeLabel ?: "7d", third?.title ?: "Calendar auto-sync active", (third?.durationLabel ?: "Ready") to emeraldText),
                )
                val startY = pad + 64f * dp
                val rowH = (h - pad - startY - 20f * dp) / 3f
                items.forEachIndexed { idx, (time, title, pair) ->
                    val top = startY + idx * (rowH + 10f * dp)
                    drawEventRowBox(canvas, RectF(pad, top, w - pad, top + rowH), "$time   $title", pair.first, p, f, dp, pair.second)
                }
            }
        }
    }

    // 09. Forecast
    private fun drawForecast(canvas: Canvas, w: Float, h: Float, dp: Float, size: WidgetSize, p: CanvasWidgetPalette, f: CanvasTypefaces, t: DeviceTelemetryState) {
        LumioWidgetCanvasStyle.drawCardSurface(canvas, w, h, dp, p)
        val blueText = if (p.isDark) BLUE_LIGHT else BLUE
        val blueBg = Color.argb(42, 37, 99, 235)
        val hourly = t.hourlyForecast.ifEmpty {
            listOf(
                HourlyWeatherPoint("Now", t.weatherTempC, t.weatherCode, t.weatherCondition),
                HourlyWeatherPoint("+1h", t.weatherHighC, t.weatherCode, t.weatherCondition),
                HourlyWeatherPoint("+2h", t.weatherHighC - 1, t.weatherCode, t.weatherCondition),
                HourlyWeatherPoint("+3h", t.weatherTempC, t.weatherCode, t.weatherCondition),
                HourlyWeatherPoint("+4h", t.weatherLowC + 1, t.weatherCode, t.weatherCondition),
                HourlyWeatherPoint("+5h", t.weatherLowC, t.weatherCode, t.weatherCondition),
            )
        }
        when (size) {
            WidgetSize.SIZE_2X2 -> {
                val pad = 14f * dp
                canvas.drawText(t.weatherCity.uppercase().take(6), pad, pad + 11f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10f * dp, f.mono))
                LumioWidgetCanvasStyle.drawPillBadge(canvas, "${t.weatherTempC}°", w - pad, pad + 9f * dp, blueBg, blueText, dp, f.body)
                canvas.drawText("Hourly", pad, h * 0.48f, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 14f * dp, f.display, bold = true))
                val bw = (w - pad * 2 - 6f * dp) / 2f
                drawSmallStatTile(canvas, RectF(pad, h - pad - 54f * dp, pad + bw, h - pad), hourly[0].timeLabel, "${hourly[0].tempC}°", p, f, dp)
                drawSmallStatTile(canvas, RectF(pad + bw + 6f * dp, h - pad - 54f * dp, w - pad, h - pad), hourly.getOrElse(1) { hourly[0] }.timeLabel, "${hourly.getOrElse(1) { hourly[0] }.tempC}°", p, f, dp)
            }

            WidgetSize.SIZE_4X2 -> {
                val pad = 16f * dp
                canvas.drawText("${t.weatherCity.uppercase()} · 4×2", pad, pad + 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono))
                LumioWidgetCanvasStyle.drawPillBadge(canvas, "${t.weatherTempC}° Now", w - pad, pad + 10f * dp, blueBg, blueText, dp, f.body)
                val tw = (w - pad * 2 - 24f * dp) / 4f
                hourly.take(4).forEachIndexed { idx, pt ->
                    val rect = RectF(pad + idx * (tw + 8f * dp), pad + 34f * dp, pad + idx * (tw + 8f * dp) + tw, h - pad)
                    drawSmallStatTile(canvas, rect, pt.timeLabel, "${pt.tempC}°", p, f, dp)
                }
            }

            WidgetSize.SIZE_4X4 -> {
                val pad = 18f * dp
                canvas.drawText("${t.weatherCity.uppercase()} · 4×4", pad, pad + 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono))
                canvas.drawText("Hourly Forecast", pad, pad + 36f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 21f * dp, f.display, bold = true))
                LumioWidgetCanvasStyle.drawPillBadge(canvas, "${t.weatherTempC}° Now", w - pad, pad + 18f * dp, blueBg, blueText, dp, f.body)

                val bigTop = pad + 62f * dp
                val bigH = 92f * dp
                val bw = (w - pad * 2 - 10f * dp) / 2f
                listOf(hourly[0], hourly.getOrElse(1) { hourly[0] }).forEachIndexed { idx, pt ->
                    val r = RectF(pad + idx * (bw + 10f * dp), bigTop, pad + idx * (bw + 10f * dp) + bw, bigTop + bigH)
                    LumioWidgetCanvasStyle.drawInnerBox(canvas, r, 16f * dp, p, dp)
                    canvas.drawText(pt.timeLabel.uppercase(), r.left + 12f * dp, r.top + 22f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 10.5f * dp, f.mono))
                    canvas.drawText("${pt.tempC}°", r.left + 12f * dp, r.top + 54f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 28f * dp, f.display, bold = true))
                    LumioWidgetCanvasStyle.drawEllipsizedText(canvas, pt.condition, r.left + 12f * dp, r.bottom - 12f * dp, r.width() - 24f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 11.5f * dp, f.body))
                }

                val tail = hourly.drop(2).take(4)
                val smallTop = h - pad - 74f * dp
                val sw = (w - pad * 2 - 24f * dp) / 4f
                tail.forEachIndexed { idx, pt ->
                    val r = RectF(pad + idx * (sw + 8f * dp), smallTop, pad + idx * (sw + 8f * dp) + sw, h - pad)
                    drawSmallStatTile(canvas, r, pt.timeLabel, "${pt.tempC}°", p, f, dp)
                }
            }
        }
    }

    // 04. Habit
    private fun drawHabit(canvas: Canvas, w: Float, h: Float, dp: Float, size: WidgetSize, p: CanvasWidgetPalette, f: CanvasTypefaces, habitDays: List<Boolean>) {
        LumioWidgetCanvasStyle.drawCardSurface(canvas, w, h, dp, p)
        val days = if (habitDays.size == 7) habitDays else listOf(true, true, true, true, true, true, false)
        val done = days.count { it }
        val pct = (done * 100) / 7
        val letters = listOf("M", "T", "W", "T", "F", "S", "S")

        when (size) {
            WidgetSize.SIZE_2X2 -> {
                val pad = 14f * dp
                canvas.drawText("HABIT", pad, pad + 11f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10f * dp, f.mono))
                LumioWidgetCanvasStyle.drawPillBadge(canvas, "${done + 6}d", w - pad, pad + 9f * dp, p.accentPillBg, p.accentText, dp, f.body)
                canvas.drawText("$pct%", pad, h * 0.50f, LumioWidgetCanvasStyle.makeTextPaint(p.accentText, 28f * dp, f.display, bold = true))
                canvas.drawText("Deep Focus", pad, h * 0.50f + 17f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 13f * dp, f.body, bold = true))
                canvas.drawText("$done / 7 days", pad, h * 0.50f + 32f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 10.5f * dp, f.body))
                drawHabitBars(canvas, RectF(pad, h - pad - 10f * dp, w - pad, h - pad), days, null, p, f, dp)
            }

            WidgetSize.SIZE_4X2 -> {
                val pad = 16f * dp
                canvas.drawText("DAILY HABIT · 4×2", pad, pad + 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono))
                LumioWidgetCanvasStyle.drawPillBadge(canvas, "${done + 6}d Streak", w - pad, pad + 10f * dp, p.accentPillBg, p.accentText, dp, f.body)
                canvas.drawText("Deep Focus & Hydration", pad, pad + 48f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 16f * dp, f.display, bold = true))
                canvas.drawText("$done / 7 days completed this week", pad, pad + 66f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 12f * dp, f.body))
                canvas.drawText("$pct%", w - pad, pad + 56f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.accentText, 26f * dp, f.display, bold = true, align = Paint.Align.RIGHT))
                drawHabitBars(canvas, RectF(pad, h - pad - 24f * dp, w - pad, h - pad - 14f * dp), days, letters, p, f, dp)
            }

            WidgetSize.SIZE_4X4 -> {
                val pad = 18f * dp
                canvas.drawText("HABIT TRACKER · 4×4", pad, pad + 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono))
                canvas.drawText("Weekly Consistency", pad, pad + 36f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 21f * dp, f.display, bold = true))
                LumioWidgetCanvasStyle.drawPillBadge(canvas, "${done + 6}d Streak", w - pad, pad + 18f * dp, p.accentPillBg, p.accentText, dp, f.body)

                val summaryBox = RectF(pad, pad + 52f * dp, w - pad, pad + 148f * dp)
                LumioWidgetCanvasStyle.drawInnerBox(canvas, summaryBox, 16f * dp, p, dp)
                canvas.drawText("$pct%", summaryBox.left + 14f * dp, summaryBox.top + 36f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.accentText, 30f * dp, f.display, bold = true))
                canvas.drawText("${12 + done} of 21 goals hit this week", summaryBox.left + 14f * dp, summaryBox.top + 54f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 12f * dp, f.body))
                drawHabitBars(canvas, RectF(summaryBox.left + 14f * dp, summaryBox.bottom - 24f * dp, summaryBox.right - 14f * dp, summaryBox.bottom - 15f * dp), days, letters, p, f, dp)

                val rows = listOf(
                    Triple("Deep Work (90m)", "$done / 7", p.accentText),
                    Triple("Hydration (2.5L)", "7 / 7", if (p.isDark) BLUE_LIGHT else BLUE),
                    Triple("Evening Walk", "5 / 7", if (p.isDark) AMBER_LIGHT_TEXT else AMBER_DARK_TEXT),
                )
                val rowStart = summaryBox.bottom + 12f * dp
                val rowH = (h - pad - rowStart - 16f * dp) / 3f
                rows.forEachIndexed { idx, (name, value, col) ->
                    val top = rowStart + idx * (rowH + 8f * dp)
                    drawEventRowBox(canvas, RectF(pad, top, w - pad, top + rowH), name, value, p, f, dp, col)
                }
            }
        }
    }

    // 12. Notes
    private fun drawNotes(
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        size: WidgetSize,
        p: CanvasWidgetPalette,
        f: CanvasTypefaces,
        notesState: NotesSyncState,
        forPreview: Boolean,
    ) {
        LumioWidgetCanvasStyle.drawCardSurface(canvas, w, h, dp, p)
        val amberText = if (p.isDark) AMBER_LIGHT_TEXT else AMBER_DARK_TEXT
        val amberBg = Color.argb(42, 245, 158, 11)
        val items = notesState.items
        val done = notesState.doneCount
        val total = notesState.totalCount
        val pct = if (total > 0) (done * 100) / total else 0
        val title = notesState.listTitle.ifBlank { "My Checklist" }
        val syncActive = notesState.notificationAccessGranted || notesState.hasLinkedFile
        val showNativeSyncPill = !forPreview && !syncActive && size != WidgetSize.SIZE_2X2
        val subtitle = when {
            notesState.listSubtitle.isNotBlank() -> notesState.listSubtitle
            notesState.hasLinkedFile -> "Synced · ${notesState.linkedFileName}"
            notesState.notificationAccessGranted -> "Auto-syncing Notes & Tasks"
            else -> "Tap to edit or connect Notes"
        }

        when (size) {
            WidgetSize.SIZE_2X2 -> {
                val pad = 14f * dp
                canvas.drawText("NOTES", pad, pad + 11f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10f * dp, f.mono))
                val pillText = if (total > 0) "$done/$total" else if (syncActive) "Sync" else "Off"
                LumioWidgetCanvasStyle.drawPillBadge(canvas, pillText, w - pad, pad + 9f * dp, amberBg, amberText, dp, f.body)
                if (items.isEmpty()) {
                    canvas.drawText("No Tasks", pad, h * 0.48f, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 15f * dp, f.display, bold = true))
                    LumioWidgetCanvasStyle.drawEllipsizedText(
                        canvas,
                        if (syncActive) "Share or add tasks" else "Tap to connect",
                        pad,
                        h * 0.48f + 18f * dp,
                        w - pad * 2,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 11f * dp, f.body),
                    )
                    LumioWidgetCanvasStyle.drawPillBadge(
                        canvas,
                        if (syncActive) "+ Add Task" else "Connect",
                        pad,
                        h - pad - 8f * dp,
                        amberBg,
                        amberText,
                        dp,
                        f.body,
                        alignRight = false,
                    )
                } else {
                    LumioWidgetCanvasStyle.drawEllipsizedText(
                        canvas,
                        title,
                        pad,
                        h * 0.43f,
                        w - pad * 2,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 13.5f * dp, f.display, bold = true),
                    )
                    LumioWidgetCanvasStyle.drawProgressBar(
                        canvas,
                        RectF(pad, h * 0.50f, w - pad, h * 0.50f + 6f * dp),
                        notesState.progressFraction,
                        p.trackBg,
                        AMBER,
                    )
                    items.take(2).forEachIndexed { idx, item ->
                        val y = h - pad - (1 - idx) * 16f * dp
                        LumioWidgetCanvasStyle.drawEllipsizedText(
                            canvas,
                            "${if (item.isDone) "✓" else "○"} ${item.text}",
                            pad,
                            y,
                            w - pad * 2,
                            LumioWidgetCanvasStyle.makeTextPaint(if (item.isDone) p.textSubtle else p.textPrimary, 10.5f * dp, f.body),
                        )
                    }
                }
            }

            WidgetSize.SIZE_4X2 -> {
                val pad = 16f * dp
                canvas.drawText(
                    if (total > 0) "NOTES · $done/$total DONE" else "NOTES · LIVE SYNC",
                    pad,
                    pad + 12f * dp,
                    LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono),
                )
                if (!showNativeSyncPill) {
                    LumioWidgetCanvasStyle.drawPillBadge(
                        canvas,
                        if (total > 0) "$pct%" else if (syncActive) "Synced" else "Sync Notes",
                        w - pad,
                        pad + 10f * dp,
                        amberBg,
                        amberText,
                        dp,
                        f.body,
                    )
                }
                if (items.isEmpty()) {
                    val emptyBox = RectF(pad, pad + 34f * dp, w - pad, h - pad)
                    LumioWidgetCanvasStyle.drawInnerBox(canvas, emptyBox, 14f * dp, p, dp)
                    canvas.drawText(
                        "No tasks yet",
                        emptyBox.left + 14f * dp,
                        emptyBox.centerY() - 4f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 13.5f * dp, f.display, bold = true),
                    )
                    LumioWidgetCanvasStyle.drawEllipsizedText(
                        canvas,
                        if (syncActive) "Tap to add tasks or Share from your Notes app"
                        else "Tap Sync Notes above or tap card to add & connect",
                        emptyBox.left + 14f * dp,
                        emptyBox.centerY() + 15f * dp,
                        emptyBox.width() - 28f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 11f * dp, f.body),
                    )
                } else {
                    LumioWidgetCanvasStyle.drawEllipsizedText(
                        canvas,
                        title,
                        pad,
                        pad + 48f * dp,
                        w - pad * 2 - 48f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 16f * dp, f.display, bold = true),
                    )
                    canvas.drawText("$pct%", w - pad, pad + 48f * dp, LumioWidgetCanvasStyle.makeTextPaint(amberText, 13f * dp, f.mono, bold = true, align = Paint.Align.RIGHT))
                    val featured = items.firstOrNull { !it.isDone } ?: items.first()
                    drawEventRowBox(
                        canvas,
                        RectF(pad, h - pad - 44f * dp, w - pad, h - pad),
                        "${if (featured.isDone) "✓" else "○"}  ${featured.text}",
                        if (featured.isDone) "Done" else "Tap ✓",
                        p,
                        f,
                        dp,
                        if (featured.isDone) p.textSubtle else amberText,
                    )
                }
            }

            WidgetSize.SIZE_4X4 -> {
                val pad = 18f * dp
                canvas.drawText(
                    if (total > 0) "NOTES · $done/$total DONE" else "NOTES · LIVE SYNC",
                    pad,
                    pad + 12f * dp,
                    LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono),
                )
                if (!showNativeSyncPill) {
                    LumioWidgetCanvasStyle.drawPillBadge(
                        canvas,
                        if (total > 0) "$done / $total Done" else if (syncActive) "Synced" else "Sync Notes",
                        w - pad,
                        pad + 10f * dp,
                        amberBg,
                        amberText,
                        dp,
                        f.body,
                    )
                }
                LumioWidgetCanvasStyle.drawEllipsizedText(
                    canvas,
                    title,
                    pad,
                    pad + 42f * dp,
                    w - pad * 2 - 52f * dp,
                    LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 21f * dp, f.display, bold = true),
                )
                canvas.drawText("$pct%", w - pad, pad + 42f * dp, LumioWidgetCanvasStyle.makeTextPaint(amberText, 14f * dp, f.mono, bold = true, align = Paint.Align.RIGHT))
                LumioWidgetCanvasStyle.drawEllipsizedText(
                    canvas,
                    subtitle,
                    pad,
                    pad + 59f * dp,
                    w - pad * 2,
                    LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 12f * dp, f.body),
                )
                LumioWidgetCanvasStyle.drawProgressBar(
                    canvas,
                    RectF(pad, pad + 72f * dp, w - pad, pad + 79f * dp),
                    notesState.progressFraction,
                    p.trackBg,
                    AMBER,
                )

                val rowStart = pad + 94f * dp
                if (items.isEmpty()) {
                    val emptyBox = RectF(pad, rowStart, w - pad, h - pad)
                    LumioWidgetCanvasStyle.drawInnerBox(canvas, emptyBox, 16f * dp, p, dp)
                    canvas.drawText(
                        "No tasks synced yet",
                        emptyBox.left + 16f * dp,
                        emptyBox.centerY() - 16f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 16f * dp, f.display, bold = true),
                    )
                    LumioWidgetCanvasStyle.drawEllipsizedText(
                        canvas,
                        "Connect Notes notifications, link a .md/.txt file,",
                        emptyBox.left + 16f * dp,
                        emptyBox.centerY() + 6f * dp,
                        emptyBox.width() - 32f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 11.5f * dp, f.body),
                    )
                    LumioWidgetCanvasStyle.drawEllipsizedText(
                        canvas,
                        "or Share a checklist to Lumio from any Notes app.",
                        emptyBox.left + 16f * dp,
                        emptyBox.centerY() + 23f * dp,
                        emptyBox.width() - 32f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 11.5f * dp, f.body),
                    )
                    LumioWidgetCanvasStyle.drawPillBadge(
                        canvas,
                        "+ Add or Connect",
                        emptyBox.left + 16f * dp,
                        emptyBox.bottom - 24f * dp,
                        amberBg,
                        amberText,
                        dp,
                        f.body,
                        alignRight = false,
                    )
                } else {
                    val shown = items.take(4)
                    val gap = 8f * dp
                    val totalGaps = (shown.size - 1).coerceAtLeast(0) * gap
                    val rowH = ((h - pad - rowStart - totalGaps) / shown.size.coerceAtLeast(1)).coerceAtMost(56f * dp)
                    shown.forEachIndexed { idx, item ->
                        val top = rowStart + idx * (rowH + gap)
                        drawEventRowBox(
                            canvas,
                            RectF(pad, top, w - pad, top + rowH),
                            "${if (item.isDone) "✓" else "○"}  ${item.text}",
                            if (item.isDone) "Done" else "Open",
                            p,
                            f,
                            dp,
                            if (item.isDone) p.textSubtle else amberText,
                        )
                    }
                }
            }
        }
    }

    // 02. Track Hub
    private fun drawTrackHub(
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        size: WidgetSize,
        p: CanvasWidgetPalette,
        f: CanvasTypefaces,
        deliveryState: DeliverySyncState,
        forPreview: Boolean,
    ) {
        LumioWidgetCanvasStyle.drawCardSurface(canvas, w, h, dp, p)
        val blueText = if (p.isDark) BLUE_LIGHT else BLUE
        val amberText = if (p.isDark) AMBER_LIGHT_TEXT else AMBER_DARK_TEXT
        val deliveries = deliveryState.deliveries
        val activeCount = deliveryState.activeCount
        val totalCount = deliveryState.totalCount
        val topOrder = deliveryState.primaryDelivery
        val syncGranted = deliveryState.notificationAccessGranted
        val showNativeSyncPill = !forPreview && !syncGranted && size != WidgetSize.SIZE_2X2

        fun stageColor(stage: DeliveryStage): Int = when (stage) {
            DeliveryStage.OUT_FOR_DELIVERY -> p.accentText
            DeliveryStage.IN_TRANSIT, DeliveryStage.SHIPPED -> blueText
            DeliveryStage.ORDERED -> amberText
            DeliveryStage.DELIVERED -> p.textSecondary
        }

        when (size) {
            WidgetSize.SIZE_2X2 -> {
                val pad = 14f * dp
                canvas.drawText("TRACK HUB", pad, pad + 11f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10f * dp, f.mono))
                val pillText = if (totalCount > 0) "$activeCount" else if (syncGranted) "Live" else "Off"
                LumioWidgetCanvasStyle.drawPillBadge(canvas, pillText, w - pad, pad + 9f * dp, p.accentPillBg, p.accentText, dp, f.body)
                if (topOrder == null) {
                    canvas.drawText("No Parcels", pad, h * 0.48f, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 15f * dp, f.display, bold = true))
                    LumioWidgetCanvasStyle.drawEllipsizedText(
                        canvas,
                        if (syncGranted) "Listening for apps" else "Tap to connect apps",
                        pad,
                        h * 0.48f + 18f * dp,
                        w - pad * 2,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 11f * dp, f.body),
                    )
                    LumioWidgetCanvasStyle.drawPillBadge(
                        canvas,
                        if (syncGranted) "+ Add Order" else "Connect Apps",
                        pad,
                        h - pad - 8f * dp,
                        p.accentPillBg,
                        p.accentText,
                        dp,
                        f.body,
                        alignRight = false,
                    )
                } else {
                    LumioWidgetCanvasStyle.drawEllipsizedText(
                        canvas,
                        topOrder.carrierOrApp,
                        pad,
                        h * 0.41f,
                        w - pad * 2,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 13.5f * dp, f.display, bold = true),
                    )
                    val box = RectF(pad, h * 0.47f, w - pad, h - pad - 24f * dp)
                    LumioWidgetCanvasStyle.drawInnerBox(canvas, box, 12f * dp, p, dp)
                    canvas.drawText(
                        topOrder.stage.shortLabel.uppercase(),
                        box.left + 8f * dp,
                        box.top + 16f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(stageColor(topOrder.stage), 9.5f * dp, f.body, bold = true),
                    )
                    LumioWidgetCanvasStyle.drawEllipsizedText(
                        canvas,
                        topOrder.itemTitle,
                        box.left + 8f * dp,
                        box.top + 33f * dp,
                        box.width() - 16f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 11.5f * dp, f.body, bold = true),
                    )
                    canvas.drawText("$activeCount Active · $totalCount Total", pad, h - pad, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 10.5f * dp, f.body))
                }
            }

            WidgetSize.SIZE_4X2 -> {
                val pad = 16f * dp
                canvas.drawText(
                    if (totalCount > 0) "TRACK HUB · $totalCount ORDERS" else "TRACK HUB · LIVE SYNC",
                    pad,
                    pad + 12f * dp,
                    LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono),
                )
                if (!showNativeSyncPill) {
                    LumioWidgetCanvasStyle.drawPillBadge(
                        canvas,
                        if (totalCount > 0) "$activeCount Active" else if (syncGranted) "Listening" else "Sync Apps",
                        w - pad,
                        pad + 10f * dp,
                        p.accentPillBg,
                        p.accentText,
                        dp,
                        f.body,
                    )
                }
                if (deliveries.isEmpty()) {
                    val emptyBox = RectF(pad, pad + 34f * dp, w - pad, h - pad)
                    LumioWidgetCanvasStyle.drawInnerBox(canvas, emptyBox, 14f * dp, p, dp)
                    canvas.drawText(
                        "No active deliveries yet",
                        emptyBox.left + 14f * dp,
                        emptyBox.centerY() - 4f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 13.5f * dp, f.display, bold = true),
                    )
                    LumioWidgetCanvasStyle.drawEllipsizedText(
                        canvas,
                        if (syncGranted) "Auto-syncing shopping, courier & food apps · Tap to add"
                        else "Tap Sync Apps above or tap card to add a delivery",
                        emptyBox.left + 14f * dp,
                        emptyBox.centerY() + 15f * dp,
                        emptyBox.width() - 28f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 11f * dp, f.body),
                    )
                } else {
                    val first = deliveries[0]
                    drawEventRowBox(
                        canvas,
                        RectF(pad, pad + 32f * dp, w - pad, pad + 78f * dp),
                        first.itemTitle,
                        first.stage.displayLabel,
                        p,
                        f,
                        dp,
                        stageColor(first.stage),
                    )
                    val second = deliveries.getOrNull(1)
                    if (second != null) {
                        drawEventRowBox(
                            canvas,
                            RectF(pad, h - pad - 46f * dp, w - pad, h - pad),
                            second.itemTitle,
                            second.stage.displayLabel,
                            p,
                            f,
                            dp,
                            stageColor(second.stage),
                        )
                    } else {
                        drawEventRowBox(
                            canvas,
                            RectF(pad, h - pad - 46f * dp, w - pad, h - pad),
                            "${first.carrierOrApp} · ${first.etaLabel}",
                            "${first.progressPercent}%",
                            p,
                            f,
                            dp,
                            p.textSecondary,
                        )
                    }
                }
            }

            WidgetSize.SIZE_4X4 -> {
                val pad = 18f * dp
                canvas.drawText(
                    if (totalCount > 0) "TRACK HUB · $totalCount ORDERS" else "TRACK HUB · ALL APPS",
                    pad,
                    pad + 12f * dp,
                    LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono),
                )
                canvas.drawText("Active Shipments", pad, pad + 36f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 21f * dp, f.display, bold = true))
                if (!showNativeSyncPill) {
                    LumioWidgetCanvasStyle.drawPillBadge(
                        canvas,
                        if (totalCount > 0) "$activeCount Active" else if (syncGranted) "Auto-Sync On" else "Sync Apps",
                        w - pad,
                        pad + 18f * dp,
                        p.accentPillBg,
                        p.accentText,
                        dp,
                        f.body,
                    )
                }
                if (deliveries.isEmpty()) {
                    val box = RectF(pad, pad + 62f * dp, w - pad, h - pad)
                    LumioWidgetCanvasStyle.drawInnerBox(canvas, box, 16f * dp, p, dp)
                    canvas.drawText(
                        "No deliveries detected yet",
                        box.left + 16f * dp,
                        box.top + 38f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 16f * dp, f.display, bold = true),
                    )
                    LumioWidgetCanvasStyle.drawEllipsizedText(
                        canvas,
                        if (syncGranted) "Listening for Amazon, FedEx, DHL, Swiggy, Uber Eats & more"
                        else "Tap Sync Apps to track deliveries from any installed app",
                        box.left + 16f * dp,
                        box.top + 62f * dp,
                        box.width() - 32f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 12f * dp, f.body),
                    )
                    LumioWidgetCanvasStyle.drawEllipsizedText(
                        canvas,
                        "Or tap this widget anytime to add & manage deliveries",
                        box.left + 16f * dp,
                        box.top + 82f * dp,
                        box.width() - 32f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 11.5f * dp, f.body),
                    )
                    LumioWidgetCanvasStyle.drawPillBadge(
                        canvas,
                        "+ Add Delivery",
                        box.left + 16f * dp,
                        box.bottom - 24f * dp,
                        p.accentPillBg,
                        p.accentText,
                        dp,
                        f.body,
                        alignRight = false,
                    )
                } else {
                    val shown = deliveries.take(4)
                    val startY = pad + 56f * dp
                    val rowH = ((h - pad - startY - 24f * dp) / 4f).coerceAtLeast(42f * dp)
                    shown.forEachIndexed { idx, order ->
                        val top = startY + idx * (rowH + 8f * dp)
                        val label = if (order.stage == DeliveryStage.DELIVERED) "✓ Delivered" else order.stage.shortLabel
                        drawEventRowBox(
                            canvas,
                            RectF(pad, top, w - pad, top + rowH),
                            "${order.itemTitle} · ${order.carrierOrApp}",
                            label,
                            p,
                            f,
                            dp,
                            stageColor(order.stage),
                        )
                    }
                }
            }
        }
    }

    // 03. Delivery
    private fun drawDelivery(
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        size: WidgetSize,
        p: CanvasWidgetPalette,
        f: CanvasTypefaces,
        deliveryState: DeliverySyncState,
        forPreview: Boolean,
    ) {
        LumioWidgetCanvasStyle.drawCardSurface(canvas, w, h, dp, p)
        val primary = deliveryState.primaryDelivery
        val syncGranted = deliveryState.notificationAccessGranted
        val showNativeSyncPill = !forPreview && !syncGranted && size != WidgetSize.SIZE_2X2
        val progressFrac = ((primary?.progressPercent ?: 0) / 100f).coerceIn(0f, 1f)
        val pctLabel = "${primary?.progressPercent ?: 0}%"
        val stepIdx = primary?.stage?.stepIndex ?: -1

        fun buildStepperText(wide: Boolean): String {
            val gap = if (wide) "       " else "    "
            val s0 = if (stepIdx >= 0) "●" else "○"
            val s1 = if (stepIdx >= 1) "●" else "○"
            val s2 = if (stepIdx >= 2) "●" else "○"
            val s3 = if (stepIdx >= 3) "●" else "○"
            return "$s0 Ordered$gap$s1 Shipped$gap$s2 Out$gap$s3 Delivered"
        }

        when (size) {
            WidgetSize.SIZE_2X2 -> {
                val pad = 14f * dp
                val header = (primary?.carrierOrApp ?: "DELIVERY").uppercase().take(10)
                canvas.drawText(header, pad, pad + 11f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10f * dp, f.mono))
                val badge = if (primary != null) pctLabel else if (syncGranted) "Live" else "Sync"
                LumioWidgetCanvasStyle.drawPillBadge(canvas, badge, w - pad, pad + 9f * dp, p.accentPillBg, p.accentText, dp, f.body)
                if (primary == null) {
                    canvas.drawText("Ready", pad, h * 0.48f, LumioWidgetCanvasStyle.makeTextPaint(p.accentText, 22f * dp, f.display, bold = true))
                    canvas.drawText("No active order", pad, h * 0.48f + 18f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 12f * dp, f.body, bold = true))
                    canvas.drawText(
                        if (syncGranted) "Tap to add order" else "Tap to connect",
                        pad,
                        h * 0.48f + 33f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 10.5f * dp, f.body),
                    )
                    LumioWidgetCanvasStyle.drawProgressBar(canvas, RectF(pad, h - pad - 6f * dp, w - pad, h - pad), 0f, p.trackBg, p.accentPrimary)
                } else {
                    LumioWidgetCanvasStyle.drawEllipsizedText(canvas, primary.etaLabel, pad, h * 0.50f, w - pad * 2, LumioWidgetCanvasStyle.makeTextPaint(p.accentText, 24f * dp, f.display, bold = true))
                    LumioWidgetCanvasStyle.drawEllipsizedText(canvas, primary.itemTitle, pad, h * 0.50f + 18f * dp, w - pad * 2, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 12.5f * dp, f.body, bold = true))
                    LumioWidgetCanvasStyle.drawEllipsizedText(canvas, primary.statusDetail.ifBlank { primary.stage.displayLabel }, pad, h * 0.50f + 33f * dp, w - pad * 2, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 10.5f * dp, f.body))
                    LumioWidgetCanvasStyle.drawProgressBar(canvas, RectF(pad, h - pad - 6f * dp, w - pad, h - pad), progressFrac.coerceAtLeast(0.06f), p.trackBg, p.accentPrimary)
                }
            }

            WidgetSize.SIZE_4X2 -> {
                val pad = 16f * dp
                val header = if (primary != null) "${primary.carrierOrApp.uppercase()} · 4×2" else "DELIVERY · LIVE SYNC"
                canvas.drawText(header, pad, pad + 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono))
                if (!showNativeSyncPill) {
                    val pill = when {
                        primary != null -> primary.stage.displayLabel
                        syncGranted -> "Listening"
                        else -> "Sync Apps"
                    }
                    LumioWidgetCanvasStyle.drawPillBadge(canvas, pill, w - pad, pad + 10f * dp, p.accentPillBg, p.accentText, dp, f.body)
                }
                if (primary == null) {
                    canvas.drawText("No Active Delivery", pad, h * 0.53f, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 17f * dp, f.display, bold = true))
                    LumioWidgetCanvasStyle.drawEllipsizedText(
                        canvas,
                        if (syncGranted) "Listening for shopping, courier & food notifications"
                        else "Tap Sync Apps or tap card to add a delivery",
                        pad,
                        h * 0.53f + 19f * dp,
                        w - pad * 2 - 64f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 11.5f * dp, f.body),
                    )
                    LumioWidgetCanvasStyle.drawCircularRing(canvas, w - pad - 25f * dp, h * 0.56f, 48f * dp, 4.5f * dp, 0f, p.trackBg, p.accentPrimary, "0%", p.textSubtle, f.mono, dp)
                    canvas.drawText(buildStepperText(wide = false), pad, h - pad, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10f * dp, f.body, bold = true))
                } else {
                    LumioWidgetCanvasStyle.drawEllipsizedText(canvas, primary.etaLabel, pad, h * 0.56f, w - pad * 2 - 64f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.accentText, 25f * dp, f.display, bold = true))
                    LumioWidgetCanvasStyle.drawEllipsizedText(canvas, primary.itemTitle, pad, h * 0.56f + 19f * dp, w - pad * 2 - 64f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 14f * dp, f.display, bold = true))
                    LumioWidgetCanvasStyle.drawCircularRing(canvas, w - pad - 25f * dp, h * 0.55f, 48f * dp, 4.5f * dp, progressFrac, p.trackBg, p.accentPrimary, pctLabel, p.textPrimary, f.mono, dp)
                    canvas.drawText(buildStepperText(wide = false), pad, h - pad, LumioWidgetCanvasStyle.makeTextPaint(p.accentText, 10f * dp, f.body, bold = true))
                }
            }

            WidgetSize.SIZE_4X4 -> {
                val pad = 18f * dp
                val header = if (primary != null) "${primary.carrierOrApp.uppercase()} · 4×4" else "DELIVERY · ALL APPS"
                canvas.drawText(header, pad, pad + 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.mono))
                if (!showNativeSyncPill) {
                    val pill = when {
                        primary != null -> primary.stage.displayLabel
                        syncGranted -> "Auto-Sync On"
                        else -> "Sync Apps"
                    }
                    LumioWidgetCanvasStyle.drawPillBadge(canvas, pill, w - pad, pad + 10f * dp, p.accentPillBg, p.accentText, dp, f.body)
                }
                if (primary == null) {
                    canvas.drawText("Ready to Track", pad, h * 0.28f, LumioWidgetCanvasStyle.makeTextPaint(p.accentText, 26f * dp, f.display, bold = true))
                    canvas.drawText("No Active Delivery", pad, h * 0.28f + 22f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 16f * dp, f.display, bold = true))
                    LumioWidgetCanvasStyle.drawEllipsizedText(
                        canvas,
                        if (syncGranted) "Auto-tracks all delivery apps" else "Connect apps or add manually",
                        pad,
                        h * 0.28f + 40f * dp,
                        w - pad * 2 - 74f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 12f * dp, f.body),
                    )
                    LumioWidgetCanvasStyle.drawCircularRing(canvas, w - pad - 32f * dp, h * 0.30f, 60f * dp, 5f * dp, 0f, p.trackBg, p.accentPrimary, "0%", p.textSubtle, f.mono, dp)
                    LumioWidgetCanvasStyle.drawProgressBar(canvas, RectF(pad, h * 0.52f, w - pad, h * 0.52f + 7f * dp), 0f, p.trackBg, p.accentPrimary)
                    canvas.drawText(buildStepperText(wide = true), pad, h * 0.52f + 24f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 10.5f * dp, f.body, bold = true))
                    val hubBox = RectF(pad, h - pad - 82f * dp, w - pad, h - pad)
                    LumioWidgetCanvasStyle.drawInnerBox(canvas, hubBox, 16f * dp, p, dp)
                    canvas.drawText("Tap to open Delivery Manager", hubBox.left + 14f * dp, hubBox.top + 32f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 12.5f * dp, f.body, bold = true))
                    canvas.drawText(
                        if (syncGranted) "Auto-sync listening to all apps" else "Enable Sync Apps above to auto-track",
                        hubBox.left + 14f * dp,
                        hubBox.bottom - 18f * dp,
                        LumioWidgetCanvasStyle.makeTextPaint(p.accentText, 11.5f * dp, f.body, bold = true),
                    )
                } else {
                    LumioWidgetCanvasStyle.drawEllipsizedText(canvas, primary.etaLabel, pad, h * 0.30f, w - pad * 2 - 76f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.accentText, 32f * dp, f.display, bold = true))
                    LumioWidgetCanvasStyle.drawEllipsizedText(canvas, primary.itemTitle, pad, h * 0.30f + 22f * dp, w - pad * 2 - 76f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 17f * dp, f.display, bold = true))
                    val detailLine = primary.statusDetail.ifBlank { primary.stage.displayLabel } +
                        if (primary.trackingCode.isNotBlank()) " · #${primary.trackingCode}" else ""
                    LumioWidgetCanvasStyle.drawEllipsizedText(canvas, detailLine, pad, h * 0.30f + 40f * dp, w - pad * 2 - 76f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 12f * dp, f.body))
                    LumioWidgetCanvasStyle.drawCircularRing(canvas, w - pad - 32f * dp, h * 0.31f, 62f * dp, 5f * dp, progressFrac, p.trackBg, p.accentPrimary, pctLabel, p.textPrimary, f.mono, dp)

                    LumioWidgetCanvasStyle.drawProgressBar(canvas, RectF(pad, h * 0.52f, w - pad, h * 0.52f + 7f * dp), progressFrac.coerceAtLeast(0.06f), p.trackBg, p.accentPrimary)
                    canvas.drawText(buildStepperText(wide = true), pad, h * 0.52f + 24f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.accentText, 10.5f * dp, f.body, bold = true))

                    val hubBox = RectF(pad, h - pad - 82f * dp, w - pad, h - pad)
                    LumioWidgetCanvasStyle.drawInnerBox(canvas, hubBox, 16f * dp, p, dp)
                    val recent = primary.events.takeLast(2).ifEmpty {
                        listOf(DeliveryTimelineEvent(primary.stage.displayLabel, "Live"))
                    }
                    if (recent.size == 1) {
                        LumioWidgetCanvasStyle.drawEllipsizedText(canvas, recent[0].label, hubBox.left + 14f * dp, hubBox.centerY() + 4f * dp, hubBox.width() - 80f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.accentText, 12.5f * dp, f.body, bold = true))
                        canvas.drawText(recent[0].timeLabel, hubBox.right - 14f * dp, hubBox.centerY() + 4f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 11.5f * dp, f.mono, align = Paint.Align.RIGHT))
                    } else {
                        LumioWidgetCanvasStyle.drawEllipsizedText(canvas, recent[0].label, hubBox.left + 14f * dp, hubBox.top + 29f * dp, hubBox.width() - 80f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 12.5f * dp, f.body, bold = true))
                        canvas.drawText(recent[0].timeLabel, hubBox.right - 14f * dp, hubBox.top + 29f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 11.5f * dp, f.mono, align = Paint.Align.RIGHT))
                        LumioWidgetCanvasStyle.drawEllipsizedText(canvas, recent[1].label, hubBox.left + 14f * dp, hubBox.bottom - 18f * dp, hubBox.width() - 80f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.accentText, 12.5f * dp, f.body, bold = true))
                        canvas.drawText(recent[1].timeLabel, hubBox.right - 14f * dp, hubBox.bottom - 18f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 11.5f * dp, f.mono, align = Paint.Align.RIGHT))
                    }
                }
            }
        }
    }

    // Shared small helpers
    private fun drawSmallStatTile(canvas: Canvas, rect: RectF, label: String, value: String, p: CanvasWidgetPalette, f: CanvasTypefaces, dp: Float) {
        LumioWidgetCanvasStyle.drawInnerBox(canvas, rect, 13f * dp, p, dp)
        canvas.drawText(label, rect.centerX(), rect.top + rect.height() * 0.40f, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 10f * dp, f.body, align = Paint.Align.CENTER))
        canvas.drawText(value, rect.centerX(), rect.top + rect.height() * 0.76f, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 13.5f * dp, f.display, bold = true, align = Paint.Align.CENTER))
    }

    private fun drawDotBreakdownTile(canvas: Canvas, rect: RectF, dotColor: Int, label: String, value: String, p: CanvasWidgetPalette, f: CanvasTypefaces, dp: Float) {
        LumioWidgetCanvasStyle.drawInnerBox(canvas, rect, 14f * dp, p, dp)
        canvas.drawCircle(rect.left + 14f * dp, rect.top + 20f * dp, 4f * dp, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor })
        canvas.drawText(label, rect.left + 23f * dp, rect.top + 24f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 10.5f * dp, f.body))
        canvas.drawText(value, rect.left + 10f * dp, rect.bottom - 13f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 14.5f * dp, f.display, bold = true))
    }

    private fun drawSegmentedStorageBar(canvas: Canvas, rect: RectF, usedPercent: Int, trackBg: Int, dp: Float) {
        val r = rect.height() / 2f
        canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackBg })
        val frac = (usedPercent / 100f).coerceIn(0.08f, 0.94f)
        val seg1W = rect.width() * frac * 0.65f
        val seg2W = rect.width() * frac * 0.35f
        canvas.drawRoundRect(RectF(rect.left, rect.top, rect.left + seg1W, rect.bottom), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = VIOLET })
        canvas.drawRoundRect(RectF(rect.left + seg1W + 2f * dp, rect.top, rect.left + seg1W + seg2W, rect.bottom), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BLUE })
    }

    private fun drawNightClockRect(canvas: Canvas, rect: RectF, city: WorldClockCity, cStart: Int, cEnd: Int, f: CanvasTypefaces, dp: Float, compact: Boolean) {
        val grad = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, cStart, cEnd, Shader.TileMode.CLAMP) }
        canvas.drawRoundRect(rect, if (compact) 12f * dp else 16f * dp, if (compact) 12f * dp else 16f * dp, grad)
        if (compact) {
            canvas.drawText(city.code, rect.left + 8f * dp, rect.top + 19f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.parseColor("#C7D2FE"), 9.5f * dp, f.body, bold = true))
            canvas.drawText(city.offsetLabel, rect.left + 8f * dp, rect.top + 33f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.parseColor("#A5B4FC"), 9f * dp, f.body))
            canvas.drawText(city.time, rect.right - 8f * dp, rect.centerY() + 6f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.WHITE, 16f * dp, f.display, bold = true, align = Paint.Align.RIGHT))
        } else {
            canvas.drawText(city.name.uppercase(), rect.left + 12f * dp, rect.top + 22f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.parseColor("#C7D2FE"), 10f * dp, f.body, bold = true))
            canvas.drawText(city.time, rect.left + 12f * dp, rect.top + 54f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.WHITE, 23f * dp, f.display, bold = true))
            canvas.drawText("${city.offsetLabel} · ${city.periodLabel}", rect.left + 12f * dp, rect.bottom - 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(Color.parseColor("#C7D2FE"), 10.5f * dp, f.body))
        }
    }

    private fun drawDayClockRect(canvas: Canvas, rect: RectF, city: WorldClockCity, accentColor: Int, p: CanvasWidgetPalette, f: CanvasTypefaces, dp: Float) {
        LumioWidgetCanvasStyle.drawInnerBox(canvas, rect, 16f * dp, p, dp)
        canvas.drawText(city.name.uppercase(), rect.left + 12f * dp, rect.top + 22f * dp, LumioWidgetCanvasStyle.makeTextPaint(accentColor, 10f * dp, f.body, bold = true))
        canvas.drawText(city.time, rect.left + 12f * dp, rect.top + 54f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 23f * dp, f.display, bold = true))
        canvas.drawText("${city.offsetLabel} · ${city.periodLabel}", rect.left + 12f * dp, rect.bottom - 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSecondary, 10.5f * dp, f.body))
    }

    private fun drawEventRowBox(canvas: Canvas, rect: RectF, leftText: String, rightText: String, p: CanvasWidgetPalette, f: CanvasTypefaces, dp: Float, rightColor: Int) {
        LumioWidgetCanvasStyle.drawInnerBox(canvas, rect, 13f * dp, p, dp)
        val rightPaint = LumioWidgetCanvasStyle.makeTextPaint(rightColor, 11f * dp, f.mono, bold = true, align = Paint.Align.RIGHT)
        val rw = rightPaint.measureText(rightText)
        val cy = rect.centerY()
        val leftPaint = LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 12.5f * dp, f.body, bold = true)
        LumioWidgetCanvasStyle.drawEllipsizedText(canvas, leftText, rect.left + 11f * dp, cy - (leftPaint.descent() + leftPaint.ascent()) / 2f, rect.width() - rw - 28f * dp, leftPaint)
        canvas.drawText(rightText, rect.right - 11f * dp, cy - (rightPaint.descent() + rightPaint.ascent()) / 2f, rightPaint)
    }

    private fun drawMiniEventBox(canvas: Canvas, rect: RectF, kicker: String, title: String, kickerCol: Int, p: CanvasWidgetPalette, f: CanvasTypefaces, dp: Float) {
        LumioWidgetCanvasStyle.drawInnerBox(canvas, rect, 13f * dp, p, dp)
        canvas.drawText(kicker, rect.left + 10f * dp, rect.top + 19f * dp, LumioWidgetCanvasStyle.makeTextPaint(kickerCol, 10f * dp, f.mono, bold = true))
        LumioWidgetCanvasStyle.drawEllipsizedText(canvas, title, rect.left + 10f * dp, rect.bottom - 13f * dp, rect.width() - 20f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textPrimary, 12f * dp, f.body, bold = true))
    }

    private fun drawHabitBars(canvas: Canvas, rect: RectF, days: List<Boolean>, letters: List<String>?, p: CanvasWidgetPalette, f: CanvasTypefaces, dp: Float) {
        val gap = 5f * dp
        val barW = (rect.width() - gap * 6f) / 7f
        val r = rect.height() / 2f
        days.forEachIndexed { idx, done ->
            val left = rect.left + idx * (barW + gap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (done) p.accentPrimary else p.trackBg }
            canvas.drawRoundRect(RectF(left, rect.top, left + barW, rect.bottom), r, r, paint)
            if (letters != null) {
                canvas.drawText(letters[idx], left + barW / 2f, rect.bottom + 12f * dp, LumioWidgetCanvasStyle.makeTextPaint(p.textSubtle, 9.5f * dp, f.body, align = Paint.Align.CENTER))
            }
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
