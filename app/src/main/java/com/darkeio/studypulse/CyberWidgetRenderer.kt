package com.darkeio.studypulse

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat

object CyberWidgetRenderer {

    private data class ThemePalette(
        val primary: Int,
        val mid: Int,
        val accent: Int,
        val flareGold: Int,
        val glassStart: Int,
        val glassMid: Int,
        val glassEnd: Int
    )

    private fun palette(themeStyle: String): ThemePalette = when (themeStyle) {
        PrefsManager.THEME_EMERALD_CYAN -> ThemePalette(
            primary = Color.parseColor("#10B981"),
            mid = Color.parseColor("#22D3EE"),
            accent = Color.parseColor("#6EE7B7"),
            flareGold = Color.parseColor("#A7F3D0"),
            glassStart = Color.parseColor("#D8051F1B"),
            glassMid = Color.parseColor("#D2071521"),
            glassEnd = Color.parseColor("#D8061C29")
        )
        PrefsManager.THEME_ROSE_VIOLET -> ThemePalette(
            primary = Color.parseColor("#EC4899"),
            mid = Color.parseColor("#C084FC"),
            accent = Color.parseColor("#FDE047"),
            flareGold = Color.parseColor("#FBCFE8"),
            glassStart = Color.parseColor("#D821081B"),
            glassMid = Color.parseColor("#D2120B21"),
            glassEnd = Color.parseColor("#D81C1226")
        )
        else -> ThemePalette(
            primary = Color.parseColor("#0EA5E9"),
            mid = Color.parseColor("#38BDF8"),
            accent = Color.parseColor("#FBBF24"),
            flareGold = Color.parseColor("#FEF08A"),
            glassStart = Color.parseColor("#D905142B"),
            glassMid = Color.parseColor("#D4081424"),
            glassEnd = Color.parseColor("#D91B150E")
        )
    }

    fun loadSafeFont(context: Context, fontResName: String, fallback: Typeface): Typeface {
        return try {
            val id = context.resources.getIdentifier(fontResName, "font", context.packageName)
            if (id != 0) ResourcesCompat.getFont(context, id) ?: fallback else fallback
        } catch (_: Exception) {
            fallback
        }
    }

    /**
     * Exact 1:1 Round Cyber Clock Ring with generous safe margin (zero clipped edges)
     */
    fun renderClockRingOnly(themeStyle: String): Bitmap {
        val size = 460
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle)
        val cx = size / 2f
        val cy = size / 2f
        val outerR = 192f
        val mainR = 162f

        val outerOrbit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            shader = SweepGradient(
                cx, cy,
                intArrayOf(pal.mid, pal.flareGold, Color.TRANSPARENT, pal.primary, pal.mid),
                floatArrayOf(0f, 0.24f, 0.52f, 0.78f, 1f)
            )
        }
        canvas.drawCircle(cx, cy, outerR, outerOrbit)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                cx, cy - 28f, mainR * 1.15f,
                intArrayOf(Color.parseColor("#DF0B2142"), Color.parseColor("#E6050E1E"), Color.parseColor("#E2141214")),
                floatArrayOf(0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, mainR, fillPaint)

        canvas.save()
        val clipCircle = Path().apply { addCircle(cx, cy, mainR - 3f, Path.Direction.CW) }
        canvas.clipPath(clipCircle)
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                cx, cy - mainR, cx, cy,
                Color.parseColor("#32FFFFFF"),
                Color.parseColor("#00FFFFFF"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(cx - mainR, cy - mainR, cx + mainR, cy, sheenPaint)
        canvas.restore()

        val ringShader = SweepGradient(
            cx, cy,
            intArrayOf(pal.accent, pal.primary, pal.mid, pal.flareGold, pal.accent),
            floatArrayOf(0f, 0.28f, 0.55f, 0.84f, 1f)
        )
        val bloomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 16f
            shader = ringShader
            maskFilter = BlurMaskFilter(16f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawCircle(cx, cy, mainR, bloomPaint)

        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6.5f
            shader = ringShader
        }
        canvas.drawCircle(cx, cy, mainR, rimPaint)

        val coreHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#AAFFFFFF")
        }
        canvas.drawCircle(cx, cy, mainR, coreHighlight)

        // Subtle rim sparkle strictly within safe canvas bounds
        drawSubtleSparkle(canvas, cx + mainR * 0.72f, cy - mainR * 0.68f, 20f, pal.flareGold)
        drawFourPointStar(canvas, cx, cy - 104f, 22f, 5.2f, pal.mid)

        return bmp
    }

    /**
     * Right-Side Chamfered Weather Panel with 36px safe glow margin (zero rectangular cutout!)
     */
    fun renderWeatherPanelOnly(themeStyle: String): Bitmap {
        val w = 660
        val h = 360
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle)

        val pad = 36f
        val l = 12f
        val t = pad
        val r = w - pad
        val b = h - pad
        val cut = 50f

        val path = Path().apply {
            moveTo(l, t)
            lineTo(r - cut, t)
            lineTo(r, t + cut)
            lineTo(r, b - cut)
            lineTo(r - cut, b)
            lineTo(l, b)
            close()
        }

        drawGlowingGlassPath(canvas, path, l, t, r, b, pal)
        drawSubtleSparkle(canvas, r - cut - 18f, t, 20f, pal.mid)
        drawSubtleSparkle(canvas, r - cut - 18f, b, 20f, pal.flareGold)
        return bmp
    }

    /**
     * Far-Right Slim Glowing Star Pill with generous safe padding (zero clipped blur!)
     */
    fun renderStarPillOnly(themeStyle: String): Bitmap {
        val w = 166
        val h = 380
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle)

        val rect = RectF(34f, 34f, w - 34f, h - 34f)
        val radius = rect.width() / 2f

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                pal.glassStart, pal.glassEnd, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, fill)

        val borderShader = LinearGradient(
            rect.left, rect.top, rect.right, rect.bottom,
            pal.mid, pal.accent, Shader.TileMode.CLAMP
        )
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 9f
            shader = borderShader
            maskFilter = BlurMaskFilter(11f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRoundRect(rect, radius, radius, glow)

        val crisp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            shader = borderShader
        }
        canvas.drawRoundRect(rect, radius, radius, crisp)

        drawFourPointStar(canvas, rect.centerX(), rect.top + 60f, 26f, 6.5f, pal.mid)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val dotYs = floatArrayOf(188f, 222f, 256f, 292f)
        dotYs.forEachIndexed { idx, y ->
            dotPaint.color = if (idx == 3) Color.WHITE else Color.parseColor("#8894A3B8")
            canvas.drawCircle(rect.centerX(), y, if (idx == 3) 7.5f else 5f, dotPaint)
        }
        return bmp
    }

    /**
     * Deep Frosted Sharp-Cut Chamfered Neon Glass Card with 34px safe margin (100% seamless edges)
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

        val pad = minOf(32f, minOf(widthPx, heightPx) * 0.14f)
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

        drawGlowingGlassPath(canvas, path, l, t, r, b, pal)
        // Tight specular corner glint strictly inside safe margin (never hits bitmap edges)
        drawSubtleSparkle(canvas, l + c + 16f, t, pad * 0.6f, pal.mid)
        drawSubtleSparkle(canvas, r - c - 16f, b, pad * 0.6f, pal.flareGold)

        return bmp
    }

    fun renderCountdownRingBadge(
        context: Context,
        daysLeft: Int,
        progressPct: Int,
        themeStyle: String
    ): Bitmap {
        val size = 240
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle)
        val cx = size / 2f
        val cy = size / 2f
        val r = 84f

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#E6061122")
        }
        canvas.drawCircle(cx, cy, r, bg)

        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 12f
            color = Color.parseColor("#3364748B")
        }
        canvas.drawCircle(cx, cy, r, track)

        val sweepAngle = ((progressPct.coerceIn(8, 100) / 100f) * 360f)
        val oval = RectF(cx - r, cy - r, cx + r, cy + r)
        val arcShader = LinearGradient(cx - r, cy - r, cx + r, cy + r, pal.mid, pal.flareGold, Shader.TileMode.CLAMP)

        val arcGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 18f
            strokeCap = Paint.Cap.ROUND
            shader = arcShader
            maskFilter = BlurMaskFilter(12f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawArc(oval, -90f, sweepAngle, false, arcGlow)

        val arcCrisp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10.5f
            strokeCap = Paint.Cap.ROUND
            shader = arcShader
        }
        canvas.drawArc(oval, -90f, sweepAngle, false, arcCrisp)

        val displayTf = loadSafeFont(context, "font_display", Typeface.create("sans-serif-condensed", Typeface.BOLD))
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = displayTf
            textSize = if (daysLeft >= 100) 52f else 62f
            textAlign = Paint.Align.CENTER
            shader = LinearGradient(cx, cy - 34f, cx, cy + 16f, Color.WHITE, pal.flareGold, Shader.TileMode.CLAMP)
        }
        canvas.drawText(daysLeft.toString(), cx, cy + 12f, numPaint)

        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 20f
            letterSpacing = 0.14f
            textAlign = Paint.Align.CENTER
            color = pal.mid
        }
        canvas.drawText(if (daysLeft == 1) "DAY" else "DAYS", cx, cy + 40f, unitPaint)

        return bmp
    }

    fun renderSignatureBannerFull(
        context: Context,
        name: String,
        tagline: String,
        themeStyle: String
    ): Bitmap {
        val w = 920
        val h = 260
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle)
        val cx = w / 2f

        val mistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f, 0f, w.toFloat(), 0f,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.parseColor("#B8061124"),
                    Color.parseColor("#C8081428"),
                    Color.parseColor("#B8061124"),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.16f, 0.5f, 0.84f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(24f, 46f, w - 24f, h - 18f), 46f, 46f, mistPaint)

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            shader = LinearGradient(
                60f, 0f, w - 60f, 0f,
                intArrayOf(Color.TRANSPARENT, pal.mid, pal.flareGold, pal.mid, Color.TRANSPARENT),
                floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawLine(70f, 54f, cx - 64f, 54f, linePaint)
        canvas.drawLine(cx + 64f, 54f, w - 70f, 54f, linePaint)
        canvas.drawLine(140f, h - 22f, w - 140f, h - 22f, linePaint)

        val crownPath = Path().apply {
            moveTo(cx - 38f, 64f)
            lineTo(cx - 46f, 24f)
            lineTo(cx - 20f, 44f)
            lineTo(cx, 12f)
            lineTo(cx + 20f, 44f)
            lineTo(cx + 46f, 24f)
            lineTo(cx + 38f, 64f)
            close()
        }
        val crownGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#BBFBBF24")
            maskFilter = BlurMaskFilter(14f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(crownPath, crownGlow)

        val crownFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(cx, 10f, cx, 66f, Color.parseColor("#FEF9C3"), Color.parseColor("#D97706"), Shader.TileMode.CLAMP)
        }
        canvas.drawPath(crownPath, crownFill)

        val sigTf = loadSafeFont(context, "font_signature", Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC))
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = sigTf
            textAlign = Paint.Align.CENTER
            textSize = if (name.length > 18) 64f else 82f
            shader = LinearGradient(
                cx - 240f, 100f, cx + 240f, 175f,
                intArrayOf(Color.WHITE, pal.flareGold, Color.parseColor("#F59E0B"), Color.WHITE),
                floatArrayOf(0f, 0.35f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            setShadowLayer(12f, 0f, 3f, Color.parseColor("#AA000000"))
        }
        val nameY = if (tagline.isBlank()) 176f else 160f
        canvas.drawText(name, cx, nameY, namePaint)

        if (tagline.isNotBlank()) {
            val tagTf = loadSafeFont(context, "font_display", Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD))
            val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = tagTf
                textAlign = Paint.Align.CENTER
                textSize = 25f
                letterSpacing = 0.22f
                color = Color.parseColor("#E2E8F0")
            }
            canvas.drawText(tagline.uppercase(), cx, 214f, tagPaint)
        }

        return bmp
    }

    fun renderMusicBarBg(themeStyle: String): Bitmap {
        val w = 920
        val h = 280
        val bmp = renderChamferedGlassBg(w, h, themeStyle, cutSize = 40f)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle)

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(400f, h - 96f, w - 54f, h - 42f, pal.mid, pal.flareGold, Shader.TileMode.CLAMP)
        }
        val heights = intArrayOf(
            12, 20, 14, 28, 16, 34, 22, 16, 28, 40,
            24, 18, 30, 44, 32, 20, 36, 48, 38, 28,
            42, 46, 34, 28, 40, 32, 24, 18, 24, 14
        )
        val startX = 435f
        val baseY = h - 42f
        heights.forEachIndexed { idx, bh ->
            val x = startX + idx * 14f
            barPaint.alpha = (135 + idx * 4).coerceAtMost(240)
            canvas.drawRoundRect(RectF(x, baseY - bh, x + 7.5f, baseY), 3.5f, 3.5f, barPaint)
        }

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5.5f
            shader = LinearGradient(54f, 54f, 210f, 210f, pal.mid, pal.flareGold, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(138f, h / 2f, 76f, ringPaint)

        return bmp
    }

    fun renderWeatherBitmap(code: Int, isDay: Boolean): Bitmap {
        val size = 108
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val u = size / 100f

        val sunGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#88FACC15")
            style = Paint.Style.FILL
            maskFilter = BlurMaskFilter(9f, BlurMaskFilter.Blur.NORMAL)
        }
        val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FDE047")
            style = Paint.Style.FILL
        }
        val moonCutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0A1628")
            style = Paint.Style.FILL
        }
        val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFFFF")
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
            val sr = if (isClear) 26f * u else 20f * u
            canvas.drawCircle(sx, sy, sr + 4f * u, sunGlow)
            canvas.drawCircle(sx, sy, sr, sunPaint)
        } else {
            val mx = if (isClear) 50f * u else 60f * u
            val my = if (isClear) 50f * u else 34f * u
            val mr = if (isClear) 25f * u else 20f * u
            canvas.drawCircle(mx, my, mr + 3f * u, sunGlow)
            canvas.drawCircle(mx, my, mr, sunPaint)
            canvas.drawCircle(mx + mr * 0.42f, my - mr * 0.28f, mr * 0.78f, moonCutPaint)
        }

        if (!isClear) {
            val cy = if (isRain) 56f * u else 64f * u
            canvas.drawCircle(36f * u, cy - 8f * u, 18f * u, cloudShadow)
            canvas.drawCircle(54f * u, cy - 13f * u, 21f * u, cloudPaint)
            canvas.drawCircle(36f * u, cy - 10f * u, 17f * u, cloudPaint)
            canvas.drawCircle(68f * u, cy - 4f * u, 14f * u, cloudPaint)
            canvas.drawRoundRect(RectF(20f * u, cy - 4f * u, 80f * u, cy + 16f * u), 12f * u, 12f * u, cloudPaint)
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

    private fun drawGlowingGlassPath(
        canvas: Canvas,
        path: Path,
        l: Float,
        t: Float,
        r: Float,
        b: Float,
        pal: ThemePalette
    ) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                l, t, r, b,
                intArrayOf(pal.glassStart, pal.glassMid, pal.glassEnd),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(path, fillPaint)

        canvas.save()
        canvas.clipPath(path)
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f, t, 0f, t + (b - t) * 0.45f,
                Color.parseColor("#2EFFFFFF"),
                Color.parseColor("#00FFFFFF"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(l, t, r, t + (b - t) * 0.45f, sheenPaint)
        canvas.restore()

        val borderShader = LinearGradient(
            l, t, r, b,
            intArrayOf(pal.primary, pal.mid, pal.accent, pal.flareGold),
            floatArrayOf(0f, 0.42f, 0.80f, 1f),
            Shader.TileMode.CLAMP
        )

        // Smooth glow that fades fully within the 32-36px padding (zero edge clipping!)
        val outerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10f
            shader = borderShader
            maskFilter = BlurMaskFilter(11f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(path, outerGlow)

        val crispBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            shader = borderShader
        }
        canvas.drawPath(path, crispBorder)

        val innerShine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.3f
            color = Color.parseColor("#88FFFFFF")
        }
        canvas.drawPath(path, innerShine)
    }

    private fun drawSubtleSparkle(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int) {
        val flarePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(Color.parseColor("#CCFFFFFF"), color, Color.TRANSPARENT),
                floatArrayOf(0f, 0.35f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, radius, flarePaint)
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
