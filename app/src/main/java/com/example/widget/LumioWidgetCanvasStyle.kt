package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.WidgetAccent
import com.example.model.WidgetSurfaceTheme
import com.example.ui.components.resolveReferenceFallbackDrawable
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

internal data class CanvasWidgetPalette(
    val bgColor: Int,
    val bgGlassTop: Int,
    val innerSurface: Int,
    val borderColor: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val textSubtle: Int,
    val trackBg: Int,
    val pillBg: Int,
    val isDark: Boolean,
    val isGlass: Boolean,
    val accentPrimary: Int,
    val accentText: Int,
    val accentPillBg: Int,
)

internal data class CanvasTypefaces(
    val display: Typeface,
    val body: Typeface,
    val mono: Typeface,
)

internal object LumioWidgetCanvasStyle {

    private var cachedFonts: CanvasTypefaces? = null
    private val photoCache = ConcurrentHashMap<String, Bitmap>()

    fun fonts(context: Context): CanvasTypefaces {
        cachedFonts?.let { return it }
        val display = runCatching { ResourcesCompat.getFont(context, R.font.wix_madefor_display) }.getOrNull()
            ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        val body = runCatching { ResourcesCompat.getFont(context, R.font.instrument_sans) }.getOrNull()
            ?: Typeface.SANS_SERIF
        val mono = runCatching { ResourcesCompat.getFont(context, R.font.red_hat_mono) }.getOrNull()
            ?: Typeface.MONOSPACE
        return CanvasTypefaces(display, body, mono).also { cachedFonts = it }
    }

    fun resolvePalette(theme: WidgetSurfaceTheme, accent: WidgetAccent): CanvasWidgetPalette {
        val isDark = theme == WidgetSurfaceTheme.DARK
        val isGlass = theme == WidgetSurfaceTheme.GLASS
        val accentPrimary = when (accent) {
            WidgetAccent.EMERALD -> if (isDark) Color.parseColor("#34D399") else Color.parseColor("#059669")
            WidgetAccent.INDIGO -> if (isDark) Color.parseColor("#818CF8") else Color.parseColor("#4F46E5")
            WidgetAccent.AMBER -> if (isDark) Color.parseColor("#FBBF24") else Color.parseColor("#D97706")
            WidgetAccent.ROSE -> if (isDark) Color.parseColor("#FB7185") else Color.parseColor("#E11D48")
        }
        val accentText = when (accent) {
            WidgetAccent.EMERALD -> if (isDark) Color.parseColor("#6EE7B7") else Color.parseColor("#065F46")
            WidgetAccent.INDIGO -> if (isDark) Color.parseColor("#A5B4FC") else Color.parseColor("#3730A3")
            WidgetAccent.AMBER -> if (isDark) Color.parseColor("#FCD34D") else Color.parseColor("#92400E")
            WidgetAccent.ROSE -> if (isDark) Color.parseColor("#FDA4AF") else Color.parseColor("#9F1239")
        }
        val accentPillBg = when (accent) {
            WidgetAccent.EMERALD -> Color.argb(42, 16, 185, 129)
            WidgetAccent.INDIGO -> Color.argb(42, 79, 70, 229)
            WidgetAccent.AMBER -> Color.argb(42, 245, 158, 11)
            WidgetAccent.ROSE -> Color.argb(42, 225, 29, 72)
        }

        return when (theme) {
            WidgetSurfaceTheme.LIGHT -> CanvasWidgetPalette(
                bgColor = Color.parseColor("#FFFFFF"),
                bgGlassTop = Color.parseColor("#FFFFFF"),
                innerSurface = Color.parseColor("#F4F7F5"),
                borderColor = Color.parseColor("#DDE6E1"),
                textPrimary = Color.parseColor("#11211A"),
                textSecondary = Color.parseColor("#475E53"),
                textSubtle = Color.parseColor("#6B7F75"),
                trackBg = Color.parseColor("#E2EAE5"),
                pillBg = Color.parseColor("#EBF2EE"),
                isDark = false,
                isGlass = false,
                accentPrimary = accentPrimary,
                accentText = accentText,
                accentPillBg = accentPillBg,
            )

            WidgetSurfaceTheme.DARK -> CanvasWidgetPalette(
                bgColor = Color.parseColor("#141917"),
                bgGlassTop = Color.parseColor("#1C2420"),
                innerSurface = Color.parseColor("#1E2622"),
                borderColor = Color.argb(38, 255, 255, 255),
                textPrimary = Color.parseColor("#F2F5F3"),
                textSecondary = Color.parseColor("#A6B2AB"),
                textSubtle = Color.parseColor("#7D8C84"),
                trackBg = Color.argb(38, 255, 255, 255),
                pillBg = Color.argb(26, 255, 255, 255),
                isDark = true,
                isGlass = false,
                accentPrimary = accentPrimary,
                accentText = accentText,
                accentPillBg = accentPillBg,
            )

            WidgetSurfaceTheme.GLASS -> CanvasWidgetPalette(
                bgColor = Color.argb(218, 242, 252, 247),
                bgGlassTop = Color.argb(242, 255, 255, 255),
                innerSurface = Color.argb(148, 255, 255, 255),
                borderColor = Color.argb(180, 255, 255, 255),
                textPrimary = Color.parseColor("#0D261C"),
                textSecondary = Color.parseColor("#2E5244"),
                textSubtle = Color.parseColor("#4B7262"),
                trackBg = Color.argb(42, 13, 90, 65),
                pillBg = Color.argb(128, 255, 255, 255),
                isDark = false,
                isGlass = true,
                accentPrimary = accentPrimary,
                accentText = accentText,
                accentPillBg = accentPillBg,
            )

            WidgetSurfaceTheme.TONAL -> CanvasWidgetPalette(
                bgColor = Color.parseColor("#DCECE2"),
                bgGlassTop = Color.parseColor("#E6F3EB"),
                innerSurface = Color.parseColor("#CFE3D7"),
                borderColor = Color.argb(56, 13, 90, 65),
                textPrimary = Color.parseColor("#0D261C"),
                textSecondary = Color.parseColor("#2D4F40"),
                textSubtle = Color.parseColor("#476A5A"),
                trackBg = Color.argb(46, 13, 90, 65),
                pillBg = Color.argb(38, 13, 90, 65),
                isDark = false,
                isGlass = false,
                accentPrimary = accentPrimary,
                accentText = accentText,
                accentPillBg = accentPillBg,
            )
        }
    }

    fun loadReferenceBitmap(
        context: Context,
        url: String,
        allowNetwork: Boolean,
        reqSize: Int = 360,
    ): Bitmap? {
        val cacheKey = "${url}_$reqSize"
        photoCache[cacheKey]?.let { if (!it.isRecycled) return it }

        var bmp: Bitmap? = null
        if (allowNetwork && url.startsWith("http")) {
            bmp = runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 3000
                    readTimeout = 3000
                }
                try {
                    if (conn.responseCode in 200..299) {
                        val bytes = conn.inputStream.use { it.readBytes() }
                        decodeSampledBytes(bytes, reqSize)
                    } else null
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }

        if (bmp == null) {
            val resId = resolveReferenceFallbackDrawable(url)
            bmp = decodeSampledResource(context, resId, reqSize)
        }

        if (bmp != null) {
            photoCache[cacheKey] = bmp
        }
        return bmp
    }

    private fun decodeSampledResource(context: Context, resId: Int, reqSize: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, resId, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calcSampleSize(bounds.outWidth, bounds.outHeight, reqSize)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return runCatching { BitmapFactory.decodeResource(context.resources, resId, opts) }.getOrNull()
    }

    private fun decodeSampledBytes(bytes: ByteArray, reqSize: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calcSampleSize(bounds.outWidth, bounds.outHeight, reqSize)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) }.getOrNull()
    }

    private fun calcSampleSize(w: Int, h: Int, req: Int): Int {
        var sample = 1
        if (w > req || h > req) {
            val halfW = w / 2
            val halfH = h / 2
            while (halfW / sample >= req && halfH / sample >= req) {
                sample *= 2
            }
        }
        return sample.coerceAtLeast(1)
    }

    fun drawCardSurface(
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        palette: CanvasWidgetPalette,
    ) {
        val r = 24f * dp
        val rect = RectF(dp * 0.5f, dp * 0.5f, w - dp * 0.5f, h - dp * 0.5f)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (palette.isGlass) {
            fillPaint.shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(palette.bgGlassTop, palette.bgColor),
                null,
                Shader.TileMode.CLAMP,
            )
        } else {
            fillPaint.color = palette.bgColor
        }
        canvas.drawRoundRect(rect, r, r, fillPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f * dp
            color = palette.borderColor
        }
        canvas.drawRoundRect(rect, r, r, borderPaint)
    }

    fun drawPhotoCardBackground(
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        photo: Bitmap?,
        scrimTop: Int,
        scrimMid: Int,
        scrimBottom: Int,
        fallbackColor: Int,
    ) {
        val r = 24f * dp
        val rect = RectF(0f, 0f, w, h)
        val clipPath = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
        val save = canvas.save()
        canvas.clipPath(clipPath)

        if (photo != null && !photo.isRecycled) {
            drawCenterCroppedBitmap(canvas, photo, rect, trimFraction = 0f)
        } else {
            canvas.drawColor(fallbackColor)
        }

        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(scrimTop, scrimMid, scrimBottom),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(rect, scrimPaint)
        canvas.restoreToCount(save)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f * dp
            color = Color.argb(46, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(dp * 0.5f, dp * 0.5f, w - dp * 0.5f, h - dp * 0.5f), r, r, borderPaint)
    }

    fun drawCenterCroppedBitmap(
        canvas: Canvas,
        src: Bitmap,
        dst: RectF,
        trimFraction: Float = 0f,
    ) {
        val trimX = (src.width * trimFraction).toInt()
        val trimY = (src.height * trimFraction).toInt()
        val effW = (src.width - trimX * 2).coerceAtLeast(1)
        val effH = (src.height - trimY * 2).coerceAtLeast(1)
        val dstAspect = dst.width() / dst.height().coerceAtLeast(1f)
        val srcAspect = effW.toFloat() / effH.toFloat()

        val srcRect = if (srcAspect > dstAspect) {
            val cropW = (effH * dstAspect).toInt().coerceAtLeast(1)
            val left = trimX + (effW - cropW) / 2
            Rect(left, trimY, left + cropW, trimY + effH)
        } else {
            val cropH = (effW / dstAspect).toInt().coerceAtLeast(1)
            val top = trimY + (effH - cropH) / 2
            Rect(trimX, top, trimX + effW, top + cropH)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(src, srcRect, dst, paint)
    }

    fun drawRoundedArtwork(
        canvas: Canvas,
        bitmap: Bitmap?,
        dst: RectF,
        radius: Float,
        trimVelvetBorder: Boolean,
    ) {
        val save = canvas.save()
        val path = Path().apply { addRoundRect(dst, radius, radius, Path.Direction.CW) }
        canvas.clipPath(path)
        if (bitmap != null && !bitmap.isRecycled) {
            drawCenterCroppedBitmap(canvas, bitmap, dst, trimFraction = if (trimVelvetBorder) 0.06f else 0f)
        } else {
            canvas.drawColor(Color.parseColor("#0D5A41"))
        }
        canvas.restoreToCount(save)
    }

    fun drawInnerBox(
        canvas: Canvas,
        rect: RectF,
        radius: Float,
        palette: CanvasWidgetPalette,
        dp: Float,
        overrideFill: Int? = null,
        overrideBorder: Int? = null,
    ) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = overrideFill ?: palette.innerSurface
        }
        canvas.drawRoundRect(rect, radius, radius, fill)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f * dp
            color = overrideBorder ?: palette.borderColor
        }
        canvas.drawRoundRect(rect, radius, radius, stroke)
    }

    fun drawPillBadge(
        canvas: Canvas,
        text: String,
        rightX: Float,
        centerY: Float,
        bgColor: Int,
        textColor: Int,
        dp: Float,
        typeface: Typeface,
        alignRight: Boolean = true,
        borderColor: Int? = null,
    ): Float {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 10f * dp
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
        }
        val tw = tp.measureText(text)
        val padH = 8.5f * dp
        val pillH = 20f * dp
        val pillW = tw + padH * 2f
        val left = if (alignRight) rightX - pillW else rightX
        val rect = RectF(left, centerY - pillH / 2f, left + pillW, centerY + pillH / 2f)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, bgPaint)
        if (borderColor != null) {
            val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f * dp
                color = borderColor
            }
            canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, bp)
        }
        val baseline = centerY - (tp.descent() + tp.ascent()) / 2f
        canvas.drawText(text, left + padH, baseline, tp)
        return pillW
    }

    fun drawProgressBar(
        canvas: Canvas,
        rect: RectF,
        progress: Float,
        trackColor: Int,
        fillColor: Int,
    ) {
        val r = rect.height() / 2f
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackColor }
        canvas.drawRoundRect(rect, r, r, trackPaint)
        val fillW = (rect.width() * progress.coerceIn(0.03f, 1f)).coerceAtLeast(rect.height())
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
        canvas.drawRoundRect(RectF(rect.left, rect.top, rect.left + fillW, rect.bottom), r, r, fillPaint)
    }

    fun drawCircularRing(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        diameter: Float,
        strokeWidth: Float,
        progress: Float,
        trackColor: Int,
        accentColor: Int,
        centerLabel: String?,
        centerTextColor: Int,
        monoFont: Typeface,
        dp: Float,
    ) {
        val radius = (diameter - strokeWidth) / 2f
        val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = trackColor
            strokeCap = Paint.Cap.ROUND
        }
        val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = accentColor
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawArc(oval, 0f, 360f, false, trackPaint)
        canvas.drawArc(oval, -90f, 360f * progress.coerceIn(0f, 1f), false, sweepPaint)

        if (centerLabel != null) {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = centerTextColor
                textSize = 11f * dp
                typeface = Typeface.create(monoFont, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val baseline = cy - (tp.descent() + tp.ascent()) / 2f
            canvas.drawText(centerLabel, cx, baseline, tp)
        }
    }

    fun drawEllipsizedText(
        canvas: Canvas,
        text: String,
        x: Float,
        baselineY: Float,
        maxWidth: Float,
        paint: TextPaint,
    ) {
        val ellipsized = TextUtils.ellipsize(text, paint, maxWidth.coerceAtLeast(10f), TextUtils.TruncateAt.END)
        canvas.drawText(ellipsized, 0, ellipsized.length, x, baselineY, paint)
    }

    fun makeTextPaint(
        color: Int,
        sizePx: Float,
        typeface: Typeface,
        bold: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT,
    ): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        this.textSize = sizePx
        this.typeface = if (bold) Typeface.create(typeface, Typeface.BOLD) else typeface
        this.textAlign = align
    }

    fun drawPlayPauseCircle(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        bgColor: Int,
        isPlaying: Boolean,
    ) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        canvas.drawCircle(cx, cy, radius, bg)
        val fg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        if (isPlaying) {
            val barW = radius * 0.24f
            val barH = radius * 0.72f
            val gap = radius * 0.16f
            canvas.drawRoundRect(
                RectF(cx - gap - barW, cy - barH / 2f, cx - gap, cy + barH / 2f),
                barW / 2f, barW / 2f, fg,
            )
            canvas.drawRoundRect(
                RectF(cx + gap, cy - barH / 2f, cx + gap + barW, cy + barH / 2f),
                barW / 2f, barW / 2f, fg,
            )
        } else {
            val path = Path().apply {
                moveTo(cx - radius * 0.24f, cy - radius * 0.38f)
                lineTo(cx + radius * 0.42f, cy)
                lineTo(cx - radius * 0.24f, cy + radius * 0.38f)
                close()
            }
            canvas.drawPath(path, fg)
        }
    }

    fun drawSkipIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int, isNext: Boolean) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val dir = if (isNext) 1f else -1f
        val path = Path().apply {
            moveTo(cx - dir * size * 0.42f, cy - size * 0.36f)
            lineTo(cx + dir * size * 0.18f, cy)
            lineTo(cx - dir * size * 0.42f, cy + size * 0.36f)
            close()
        }
        canvas.drawPath(path, p)
        val barL = if (isNext) cx + size * 0.22f else cx - size * 0.38f
        canvas.drawRoundRect(
            RectF(barL, cy - size * 0.36f, barL + size * 0.16f, cy + size * 0.36f),
            size * 0.06f, size * 0.06f, p,
        )
    }

    fun drawHeartIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int, filled: Boolean) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = if (filled) Paint.Style.FILL else Paint.Style.STROKE
            strokeWidth = size * 0.12f
        }
        val path = Path().apply {
            moveTo(cx, cy + size * 0.38f)
            cubicTo(cx - size * 0.55f, cy + size * 0.02f, cx - size * 0.52f, cy - size * 0.45f, cx, cy - size * 0.16f)
            cubicTo(cx + size * 0.52f, cy - size * 0.45f, cx + size * 0.55f, cy + size * 0.02f, cx, cy + size * 0.38f)
            close()
        }
        canvas.drawPath(path, p)
    }

    fun drawBoltIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val path = Path().apply {
            moveTo(cx + size * 0.08f, cy - size * 0.46f)
            lineTo(cx - size * 0.32f, cy + size * 0.06f)
            lineTo(cx - size * 0.02f, cy + size * 0.06f)
            lineTo(cx - size * 0.10f, cy + size * 0.46f)
            lineTo(cx + size * 0.32f, cy - size * 0.06f)
            lineTo(cx + size * 0.02f, cy - size * 0.06f)
            close()
        }
        canvas.drawPath(path, p)
    }
}
