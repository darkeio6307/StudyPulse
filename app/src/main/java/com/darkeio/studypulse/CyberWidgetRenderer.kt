package com.darkeio.studypulse

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import kotlin.math.cos
import kotlin.math.sin

object CyberWidgetRenderer {

    private data class ThemePalette(
        val primary: Int,
        val mid: Int,
        val accent: Int,
        val glassStart: Int,
        val glassEnd: Int
    )

    private fun palette(themeStyle: String): ThemePalette = when (themeStyle) {
        PrefsManager.THEME_EMERALD_CYAN -> ThemePalette(
            primary = Color.parseColor("#10B981"),
            mid = Color.parseColor("#22D3EE"),
            accent = Color.parseColor("#A7F3D0"),
            glassStart = Color.parseColor("#8A062620"),
            glassEnd = Color.parseColor("#8A071E2E")
        )
        PrefsManager.THEME_ROSE_VIOLET -> ThemePalette(
            primary = Color.parseColor("#F472B6"),
            mid = Color.parseColor("#C084FC"),
            accent = Color.parseColor("#FDE68A"),
            glassStart = Color.parseColor("#8A260A1E"),
            glassEnd = Color.parseColor("#8A1A0E2E")
        )
        else -> ThemePalette(
            primary = Color.parseColor("#0EA5E9"),
            mid = Color.parseColor("#38BDF8"),
            accent = Color.parseColor("#FBBF24"),
            glassStart = Color.parseColor("#8A071B36"),
            glassEnd = Color.parseColor("#8A201810")
        )
    }

    /**
     * Exact mockup-style Cyber Ring Clock + Chamfered Cut-Corner Weather + Vertical Star Pill
     */
    fun renderCyberClockWeatherBg(themeStyle: String): Bitmap {
        val w = 900
        val h = 390
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle)

        // 1. Center-Right Sharp-Cut Chamfered Weather Panel
        val cardLeft = 265f
        val cardTop = 58f
        val cardRight = 748f
        val cardBottom = 332f
        val cut = 52f

        val cardPath = Path().apply {
            moveTo(cardLeft, cardTop)
            lineTo(cardRight - cut, cardTop)
            lineTo(cardRight, cardTop + cut)
            lineTo(cardRight, cardBottom - cut)
            lineTo(cardRight - cut, cardBottom)
            lineTo(cardLeft, cardBottom)
            close()
        }

        val glassFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                cardLeft, cardTop, cardRight, cardBottom,
                intArrayOf(pal.glassStart, Color.parseColor("#7D081426"), pal.glassEnd),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(cardPath, glassFill)

        // Top glossy reflection inside chamfered card
        canvas.save()
        canvas.clipPath(cardPath)
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f, cardTop, 0f, cardTop + 125f,
                Color.parseColor("#34FFFFFF"),
                Color.parseColor("#00FFFFFF"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(cardLeft, cardTop, cardRight, cardTop + 125f, sheenPaint)
        canvas.restore()

        val cardShader = LinearGradient(
            cardLeft, cardTop, cardRight, cardBottom,
            intArrayOf(pal.primary, pal.mid, pal.accent, Color.parseColor("#FDE047")),
            floatArrayOf(0f, 0.42f, 0.82f, 1f),
            Shader.TileMode.CLAMP
        )
        val cardGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10f
            shader = cardShader
            maskFilter = BlurMaskFilter(12f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(cardPath, cardGlow)

        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.2f
            shader = cardShader
        }
        canvas.drawPath(cardPath, cardStroke)

        // 2. Left Cyber Glowing Concentric Ring
        val cx = 195f
        val cy = h / 2f
        val outerR = 166f
        val mainR = 140f

        // Outer soft thin orbit ring
        val outerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            shader = SweepGradient(
                cx, cy,
                intArrayOf(pal.mid, pal.accent, Color.TRANSPARENT, pal.primary, pal.mid),
                floatArrayOf(0f, 0.25f, 0.5f, 0.78f, 1f)
            )
        }
        canvas.drawCircle(cx, cy, outerR, outerRingPaint)

        // Dark frosted circle center
        val circleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                cx - mainR, cy - mainR, cx + mainR, cy + mainR,
                Color.parseColor("#CC051327"),
                Color.parseColor("#C20C1420"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, mainR, circleFill)

        // Main dual-tone glowing ring
        val ringShader = SweepGradient(
            cx, cy,
            intArrayOf(pal.accent, pal.primary, pal.mid, Color.parseColor("#FDE047"), pal.accent),
            floatArrayOf(0f, 0.28f, 0.56f, 0.84f, 1f)
        )
        val ringGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 14f
            shader = ringShader
            maskFilter = BlurMaskFilter(15f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawCircle(cx, cy, mainR, ringGlow)

        val ringCrisp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6.5f
            shader = ringShader
        }
        canvas.drawCircle(cx, cy, mainR, ringCrisp)

        // Small glowing 4-point star inside top of clock ring
        drawFourPointStar(canvas, cx, cy - 88f, 20f, 5f, pal.mid)

        // 3. Far-Right Vertical Star + Dots Pill
        val pillRect = RectF(786f, 58f, 882f, 332f)
        val pillR = 48f
        val pillFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#9406152B")
        }
        canvas.drawRoundRect(pillRect, pillR, pillR, pillFill)

        val pillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            shader = LinearGradient(
                pillRect.left, pillRect.top, pillRect.right, pillRect.bottom,
                pal.mid, pal.accent, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(pillRect, pillR, pillR, pillBorder)

        // Glowing top star in vertical pill
        drawFourPointStar(canvas, pillRect.centerX(), pillRect.top + 56f, 30f, 8f, pal.mid)

        // 4 subtle status dots
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val dotYs = floatArrayOf(172f, 206f, 240f, 276f)
        dotYs.forEachIndexed { idx, y ->
            dotPaint.color = if (idx == 3) Color.WHITE else Color.parseColor("#7594A3B8")
            canvas.drawCircle(pillRect.centerX(), y, if (idx == 3) 8f else 5.5f, dotPaint)
        }

        return bmp
    }

    /**
     * Reusable Sharp-Cut 45° Chamfered Frosted Glass Card for 4x1, 4x2, and 2x2 Widgets
     */
    fun renderChamferedGlassBg(
        widthPx: Int,
        heightPx: Int,
        themeStyle: String,
        cutSize: Float = 36f
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle)

        val pad = 12f
        val l = pad
        val t = pad
        val r = widthPx - pad
        val b = heightPx - pad
        val c = cutSize.coerceAtMost(minOf(r - l, b - t) * 0.28f)

        val path = Path().apply {
            moveTo(l + c, t)
            lineTo(r - c, t)
            lineTo(r, t + c)
            lineTo(r, b - c)
            lineTo(r - c, b)
            lineTo(l + c, b)
            lineTo(l, b - c)
            lineTo(l, t + c)
            close()
        }

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                l, t, r, b,
                intArrayOf(pal.glassStart, Color.parseColor("#80081426"), pal.glassEnd),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(path, fillPaint)

        // Top glass reflection
        canvas.save()
        canvas.clipPath(path)
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f, t, 0f, t + (b - t) * 0.48f,
                Color.parseColor("#30FFFFFF"),
                Color.parseColor("#00FFFFFF"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(l, t, r, t + (b - t) * 0.48f, sheenPaint)
        canvas.restore()

        val borderShader = LinearGradient(
            l, t, r, b,
            intArrayOf(pal.primary, pal.mid, pal.accent, Color.parseColor("#FDE047")),
            floatArrayOf(0f, 0.45f, 0.85f, 1f),
            Shader.TileMode.CLAMP
        )

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 9f
            shader = borderShader
            maskFilter = BlurMaskFilter(10f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(path, glowPaint)

        val crispPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.8f
            shader = borderShader
        }
        canvas.drawPath(path, crispPaint)

        return bmp
    }

    /**
     * Royal Crown + Glowing Accent Lines for the Editable Signature Name Widget
     */
    fun renderSignatureBannerBg(themeStyle: String): Bitmap {
        val w = 860
        val h = 230
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle)
        val cx = w / 2f

        // Subtle dark translucent glow behind name so it's readable on bright wallpapers
        val mistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f, 0f, w.toFloat(), 0f,
                intArrayOf(Color.TRANSPARENT, Color.parseColor("#66051122"), Color.parseColor("#66051122"), Color.TRANSPARENT),
                floatArrayOf(0f, 0.18f, 0.82f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(20f, 44f, w - 20f, h - 18f), 40f, 40f, mistPaint)

        // Sleek tapered top horizontal lines flanking the crown
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            shader = LinearGradient(
                60f, 0f, w - 60f, 0f,
                intArrayOf(Color.TRANSPARENT, pal.mid, pal.accent, pal.mid, Color.TRANSPARENT),
                floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawLine(70f, 52f, cx - 56f, 52f, linePaint)
        canvas.drawLine(cx + 56f, 52f, w - 70f, 52f, linePaint)
        canvas.drawLine(140f, h - 22f, w - 140f, h - 22f, linePaint)

        // Golden Crown at Top Center
        val crownPath = Path().apply {
            moveTo(cx - 34f, 62f)
            lineTo(cx - 42f, 24f)
            lineTo(cx - 18f, 42f)
            lineTo(cx, 12f)
            lineTo(cx + 18f, 42f)
            lineTo(cx + 42f, 24f)
            lineTo(cx + 34f, 62f)
            close()
        }
        val crownGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#99FBBF24")
            maskFilter = BlurMaskFilter(12f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(crownPath, crownGlow)

        val crownFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                cx, 10f, cx, 64f,
                Color.parseColor("#FEF08A"),
                Color.parseColor("#D97706"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(crownPath, crownFill)

        return bmp
    }

    /**
     * Cyber Glass Music Player Bar with Static Neon-Blue Waveform (Zero Lag)
     */
    fun renderMusicBarBg(themeStyle: String): Bitmap {
        val w = 900
        val h = 260
        val bmp = renderChamferedGlassBg(w, h, themeStyle, cutSize = 42f)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle)

        // Static stylized audio equalizer waveform along bottom-right
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                380f, h - 76f, w - 40f, h - 24f,
                pal.mid, pal.accent, Shader.TileMode.CLAMP
            )
        }
        val heights = intArrayOf(
            10, 18, 12, 24, 15, 30, 20, 14, 26, 36,
            22, 16, 28, 42, 30, 18, 34, 48, 38, 26,
            44, 52, 36, 28, 42, 32, 22, 16, 24, 14
        )
        val startX = 430f
        val baseY = h - 24f
        val step = 14f
        heights.forEachIndexed { idx, bh ->
            val x = startX + idx * step
            barPaint.alpha = (110 + idx * 4).coerceAtMost(220)
            canvas.drawRoundRect(RectF(x, baseY - bh, x + 7f, baseY), 3f, 3f, barPaint)
        }

        // Left glowing circular album ring accent
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            shader = LinearGradient(40f, 40f, 210f, 210f, pal.mid, pal.accent, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(126f, h / 2f, 84f, ringPaint)

        return bmp
    }

    /**
     * Sharp Glowing Dial for the 2x2 Analog Neon Watch Widget
     */
    fun renderAnalogClockDial(themeStyle: String): Bitmap {
        val size = 420
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle)
        val cx = size / 2f
        val cy = size / 2f
        val r = 178f

        // Dark glass watch face
        val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                cx - r, cy - r, cx + r, cy + r,
                Color.parseColor("#D406142A"),
                Color.parseColor("#CC141114"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, r, facePaint)

        val ringShader = SweepGradient(
            cx, cy,
            intArrayOf(pal.primary, pal.mid, pal.accent, Color.parseColor("#FDE047"), pal.primary),
            null
        )
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 14f
            shader = ringShader
            maskFilter = BlurMaskFilter(14f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawCircle(cx, cy, r, glow)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            shader = ringShader
        }
        canvas.drawCircle(cx, cy, r, border)

        // 12 crisp hour markers
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 12) {
            val rad = Math.toRadians((i * 30 - 90).toDouble())
            val major = i % 3 == 0
            tickPaint.color = if (major) pal.accent else Color.parseColor("#94A3B8")
            tickPaint.strokeWidth = if (major) 6f else 3.2f
            val inner = if (major) r * 0.72f else r * 0.80f
            val outer = r * 0.89f
            canvas.drawLine(
                cx + cos(rad).toFloat() * inner,
                cy + sin(rad).toFloat() * inner,
                cx + cos(rad).toFloat() * outer,
                cy + sin(rad).toFloat() * outer,
                tickPaint
            )
        }

        drawFourPointStar(canvas, cx, cy - r * 0.45f, 16f, 4f, pal.mid)
        return bmp
    }

    /**
     * Crisp Layered Weather Icon (Sun/Moon + Cloud + Rain)
     */
    fun renderWeatherBitmap(code: Int, isDay: Boolean): Bitmap {
        val size = 108
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val u = size / 100f

        val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FACC15")
            style = Paint.Style.FILL
        }
        val moonCutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0A1628")
            style = Paint.Style.FILL
        }
        val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
            style = Paint.Style.FILL
        }
        val cloudShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.FILL
        }
        val rainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#38BDF8")
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 5f * u
        }

        val isClear = code == 0
        val isRain = code in 51..99

        if (isDay) {
            val sx = if (isClear) 50f * u else 60f * u
            val sy = if (isClear) 50f * u else 34f * u
            val sr = if (isClear) 28f * u else 20f * u
            canvas.drawCircle(sx, sy, sr, sunPaint)
        } else {
            val mx = if (isClear) 50f * u else 60f * u
            val my = if (isClear) 50f * u else 34f * u
            val mr = if (isClear) 26f * u else 20f * u
            canvas.drawCircle(mx, my, mr, sunPaint)
            canvas.drawCircle(mx + mr * 0.42f, my - mr * 0.28f, mr * 0.78f, moonCutPaint)
        }

        if (!isClear) {
            val cy = if (isRain) 56f * u else 64f * u
            canvas.drawCircle(36f * u, cy - 8f * u, 18f * u, cloudShadow)
            canvas.drawCircle(54f * u, cy - 13f * u, 21f * u, cloudPaint)
            canvas.drawCircle(36f * u, cy - 10f * u, 17f * u, cloudPaint)
            canvas.drawCircle(68f * u, cy - 4f * u, 14f * u, cloudPaint)
            val base = RectF(20f * u, cy - 4f * u, 80f * u, cy + 16f * u)
            canvas.drawRoundRect(base, 12f * u, 12f * u, cloudPaint)
        }

        if (isRain) {
            val topY = 76f * u
            val botY = 92f * u
            canvas.drawLine(34f * u, topY, 29f * u, botY, rainPaint)
            canvas.drawLine(50f * u, topY, 45f * u, botY, rainPaint)
            canvas.drawLine(66f * u, topY, 61f * u, botY, rainPaint)
        }

        return bmp
    }

    private fun drawFourPointStar(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        outerR: Float,
        innerR: Float,
        color: Int
    ) {
        val starPath = Path().apply {
            moveTo(cx, cy - outerR)
            lineTo(cx + innerR, cy - innerR)
            lineTo(cx + outerR, cy)
            lineTo(cx + innerR, cy + innerR)
            lineTo(cx, cy + outerR)
            lineTo(cx - innerR, cy + innerR)
            lineTo(cx - outerR, cy)
            lineTo(cx - innerR, cy - innerR)
            close()
        }
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
            maskFilter = BlurMaskFilter(10f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(starPath, glow)

        val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = Color.WHITE
        }
        canvas.drawPath(starPath, core)
    }
}
