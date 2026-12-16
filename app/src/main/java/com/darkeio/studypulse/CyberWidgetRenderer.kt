package com.darkeio.studypulse

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * CyberWidgetRenderer v2.1 (Phase 2 Upgraded)
 * - 100% CLEAN Default Look: Zero forced default snow on any old widget!
 * - Universal Colour & Gradient Studio Support: Automatically applies user's Normal/Gradient colour,
 *   Glass Opacity, and Neon Glow settings from NovaWidgetEffectsEngine.
 * - Universal Real Particle Effects Plug-In: Applies Snowfall, Heavy Snow, White Frost,
 *   Sakura Petals, Mystic Fireflies, Galaxy Cosmos, or Magical Glow cleanly when equipped!
 */
object CyberWidgetRenderer {

    private data class ThemePalette(
        val primary: Int,
        val mid: Int,
        val accent: Int,
        val flareGold: Int,
        val glassStart: Int,
        val glassMid: Int,
        val glassEnd: Int,
        val glowScale: Float = 1f,
        val isWhiteFrost: Boolean = false
    )

    private fun basePalette(themeStyle: String): ThemePalette = when (themeStyle) {
        PrefsManager.THEME_EMERALD_CYAN -> ThemePalette(
            primary = Color.parseColor("#10B981"),
            mid = Color.parseColor("#22D3EE"),
            accent = Color.parseColor("#6EE7B7"),
            flareGold = Color.parseColor("#A7F3D0"),
            glassStart = Color.parseColor("#DB041B18"),
            glassMid = Color.parseColor("#D606131E"),
            glassEnd = Color.parseColor("#DB051A26")
        )
        PrefsManager.THEME_ROSE_VIOLET -> ThemePalette(
            primary = Color.parseColor("#EC4899"),
            mid = Color.parseColor("#C084FC"),
            accent = Color.parseColor("#FDE047"),
            flareGold = Color.parseColor("#FBCFE8"),
            glassStart = Color.parseColor("#DB1D0618"),
            glassMid = Color.parseColor("#D6110A1E"),
            glassEnd = Color.parseColor("#DB191024")
        )
        else -> ThemePalette(
            primary = Color.parseColor("#0EA5E9"),
            mid = Color.parseColor("#38BDF8"),
            accent = Color.parseColor("#FBBF24"),
            flareGold = Color.parseColor("#FEF08A"),
            glassStart = Color.parseColor("#DD041124"),
            glassMid = Color.parseColor("#D6061120"),
            glassEnd = Color.parseColor("#DD16110D")
        )
    }

    private fun activeEffectId(context: Context?): String {
        if (context == null) return "none"
        return try {
            NovaSystemEngine.getActiveWidgetEffectId(context)
        } catch (_: Throwable) {
            "none"
        }
    }

    private fun palette(themeStyle: String, context: Context? = null): ThemePalette {
        val base = basePalette(themeStyle)
        if (context == null) return base
        val effId = activeEffectId(context)
        val whiteFrost = effId == "snow_white_frost"
        val cfg = try {
            NovaWidgetEffectsEngine.getWidgetColorConfig(context)
        } catch (_: Throwable) {
            return base.copy(isWhiteFrost = whiteFrost)
        }

        val gStart = if (whiteFrost) {
            NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#F2F9FF"), cfg.glassOpacityPct)
        } else if (cfg.useCustom) {
            NovaWidgetEffectsEngine.applyGlassAlpha(base.glassStart, cfg.glassOpacityPct)
        } else base.glassStart

        val gMid = if (whiteFrost) {
            NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#E3F2FE"), cfg.glassOpacityPct)
        } else if (cfg.useCustom) {
            NovaWidgetEffectsEngine.applyGlassAlpha(base.glassMid, cfg.glassOpacityPct)
        } else base.glassMid

        val gEnd = if (whiteFrost) {
            NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#D6EBFE"), cfg.glassOpacityPct)
        } else if (cfg.useCustom) {
            NovaWidgetEffectsEngine.applyGlassAlpha(base.glassEnd, cfg.glassOpacityPct)
        } else base.glassEnd

        val glowF = (cfg.glowPct / 75f).coerceIn(0f, 1.35f)
        if (!cfg.useCustom) {
            return base.copy(
                glassStart = gStart,
                glassMid = gMid,
                glassEnd = gEnd,
                glowScale = glowF,
                isWhiteFrost = whiteFrost
            )
        }

        val c1 = NovaWidgetEffectsEngine.parseColorSafe(cfg.primaryHex, base.mid)
        val c2 = if (cfg.isGradient) NovaWidgetEffectsEngine.parseColorSafe(cfg.secondaryHex, base.accent) else c1
        return ThemePalette(
            primary = c1,
            mid = c1,
            accent = c2,
            flareGold = c2,
            glassStart = gStart,
            glassMid = gMid,
            glassEnd = gEnd,
            glowScale = glowF,
            isWhiteFrost = whiteFrost
        )
    }

    private fun drawActiveEffectInBounds(
        canvas: Canvas,
        l: Float,
        t: Float,
        r: Float,
        b: Float,
        context: Context?,
        isWhiteBg: Boolean
    ) {
        val effId = activeEffectId(context)
        if (effId == "none" || effId.isBlank()) return
        val w = (r - l).coerceAtLeast(1f)
        val h = (b - t).coerceAtLeast(1f)
        canvas.save()
        canvas.translate(l, t)
        NovaWidgetEffectsEngine.drawWidgetEffectOverlay(
            c = canvas,
            w = w,
            h = h,
            effectId = effId,
            isWhiteBg = isWhiteBg,
            animPhase = 0f
        )
        canvas.restore()
    }

    fun loadSafeFont(context: Context, fontResName: String, fallback: Typeface): Typeface {
        return try {
            val id = context.resources.getIdentifier(fontResName, "font", context.packageName)
            if (id != 0) ResourcesCompat.getFont(context, id) ?: fallback else fallback
        } catch (_: Exception) {
            fallback
        }
    }

    private fun loadTextureSampled(context: Context?, resName: String, reqW: Int, reqH: Int): Bitmap? {
        if (context == null) return null
        return try {
            val resId = context.resources.getIdentifier(resName, "drawable", context.packageName)
            if (resId == 0) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            while (bounds.outWidth / sample > reqW * 2 || bounds.outHeight / sample > reqH * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeResource(context.resources, resId, opts)
        } catch (_: Exception) {
            null
        }
    }

    private fun drawTextureCenterCrop(canvas: Canvas, tex: Bitmap, dst: RectF, alpha: Int) {
        val dstRatio = dst.width() / dst.height().coerceAtLeast(1f)
        val srcRatio = tex.width.toFloat() / tex.height.coerceAtLeast(1)
        val srcRect = if (srcRatio > dstRatio) {
            val cropW = (tex.height * dstRatio).toInt().coerceAtMost(tex.width)
            val left = (tex.width - cropW) / 2
            Rect(left, 0, left + cropW, tex.height)
        } else {
            val cropH = (tex.width / dstRatio).toInt().coerceAtMost(tex.height)
            val top = (tex.height - cropH) / 2
            Rect(0, top, tex.width, top + cropH)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.alpha = alpha
        }
        canvas.drawBitmap(tex, srcRect, dst, paint)
    }

    /**
     * 3D Luxury Smartwatch HUD Clock Ring (Clean Default + User Colour/Gradient + Universal Effects)
     */
    fun renderClockRingOnly(themeStyle: String, context: Context? = null): Bitmap {
        val size = 480
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle, context)
        val cx = size / 2f
        val cy = size / 2f
        val outerHudR = 198f
        val mainR = 166f

        // 1. Deep 3D Floating Drop Shadow
        val dropShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#B8000000")
            maskFilter = BlurMaskFilter(22f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawCircle(cx, cy + 12f, mainR + 4f, dropShadow)

        // 2. Outer Broken Tech-HUD Orbital Arcs
        val hudArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.6f
            strokeCap = Paint.Cap.ROUND
            shader = SweepGradient(
                cx, cy,
                intArrayOf(pal.mid, pal.flareGold, pal.primary, pal.accent, pal.mid),
                floatArrayOf(0f, 0.25f, 0.52f, 0.78f, 1f)
            )
        }
        val hudOval = RectF(cx - outerHudR, cy - outerHudR, cx + outerHudR, cy + outerHudR)
        canvas.drawArc(hudOval, -68f, 52f, false, hudArcPaint)
        canvas.drawArc(hudOval, 22f, 52f, false, hudArcPaint)
        canvas.drawArc(hudOval, 112f, 52f, false, hudArcPaint)
        canvas.drawArc(hudOval, 202f, 52f, false, hudArcPaint)

        // 3. Clipped 3D Watch Dial Interior
        val dialPath = Path().apply { addCircle(cx, cy, mainR, Path.Direction.CW) }
        val baseFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                cx, cy - 34f, mainR * 1.15f,
                intArrayOf(pal.glassStart, pal.glassMid, pal.glassEnd),
                floatArrayOf(0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(dialPath, baseFill)

        canvas.save()
        canvas.clipPath(dialPath)

        val tex = if (!pal.isWhiteFrost) loadTextureSampled(context, "bg_app_cosmic", 320, 320) else null
        if (tex != null) {
            drawTextureCenterCrop(
                canvas,
                tex,
                RectF(cx - mainR, cy - mainR, cx + mainR, cy + mainR),
                alpha = 95
            )
        }

        if (!pal.isWhiteFrost) {
            val vignette = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                shader = RadialGradient(
                    cx, cy, mainR,
                    intArrayOf(Color.parseColor("#58040C1C"), Color.parseColor("#AD020612")),
                    floatArrayOf(0.35f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, mainR, vignette)
        }

        // 60 Precision Watch Tick Marks inside the dial rim
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        for (i in 0 until 60) {
            val angleRad = (i * 6.0 - 90.0) * PI / 180.0
            val isMajor = i % 5 == 0
            val rOuter = mainR - 11f
            val rInner = if (isMajor) mainR - 25f else mainR - 18f
            tickPaint.strokeWidth = if (isMajor) 3.2f else 1.5f
            tickPaint.color = when {
                i % 15 == 0 -> pal.flareGold
                isMajor -> pal.mid
                pal.isWhiteFrost -> Color.parseColor("#55334155")
                else -> Color.parseColor("#66CBD5E1")
            }
            val x1 = cx + (cos(angleRad) * rInner).toFloat()
            val y1 = cy + (sin(angleRad) * rInner).toFloat()
            val x2 = cx + (cos(angleRad) * rOuter).toFloat()
            val y2 = cy + (sin(angleRad) * rOuter).toFloat()
            canvas.drawLine(x1, y1, x2, y2, tickPaint)
        }

        // 3D Curved Sapphire Glass Dome Reflection on Upper Half
        val domeRect = RectF(cx - mainR * 0.88f, cy - mainR * 0.96f, cx + mainR * 0.88f, cy + mainR * 0.14f)
        val domeSheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                cx, domeRect.top, cx, domeRect.bottom,
                intArrayOf(Color.parseColor("#38FFFFFF"), Color.parseColor("#0CFFFFFF"), Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawOval(domeRect, domeSheen)

        // Plug-in Real Particle Effects ONLY if selected by user (none = 100% clean!)
        drawActiveEffectInBounds(
            canvas = canvas,
            l = cx - mainR,
            t = cy - mainR,
            r = cx + mainR,
            b = cy + mainR,
            context = context,
            isWhiteBg = pal.isWhiteFrost
        )

        val innerShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10f
            color = Color.parseColor("#99000000")
            maskFilter = BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawCircle(cx, cy, mainR - 2f, innerShadow)

        canvas.restore()

        // 4. Dual-Tone Glowing Metallic Outer Bezel
        val bezelShader = SweepGradient(
            cx, cy,
            intArrayOf(pal.accent, pal.primary, pal.mid, Color.WHITE, pal.flareGold, pal.accent),
            floatArrayOf(0f, 0.25f, 0.52f, 0.68f, 0.84f, 1f)
        )
        if (pal.glowScale > 0.08f) {
            val bezelGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 14f * pal.glowScale.coerceIn(0.4f, 1.25f)
                shader = bezelShader
                maskFilter = BlurMaskFilter(14f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawCircle(cx, cy, mainR, bezelGlow)
        }

        val bezelSolid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7f
            shader = bezelShader
        }
        canvas.drawCircle(cx, cy, mainR, bezelSolid)

        val bezelSpecular = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
            color = Color.parseColor("#CCFFFFFF")
        }
        canvas.drawCircle(cx, cy, mainR + 1.5f, bezelSpecular)

        // Crisp 4-point star at upper dial rim (no forced snowflakes!)
        drawFourPointStar(canvas, cx, cy - 102f, 18f, 4.6f, pal.mid)

        return bmp
    }

    /**
     * 3D Weather Glass Panel with Clean Base + User Colour/Gradient + Universal Effects
     */
    fun renderWeatherPanelOnly(themeStyle: String, context: Context? = null): Bitmap {
        val w = 660
        val h = 360
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle, context)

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

        draw3DTexturedGlassPath(
            canvas = canvas,
            path = path,
            l = l, t = t, r = r, b = b,
            cut = cut,
            pal = pal,
            context = context,
            textureResName = "img_weather_card_bg",
            drawLeftCorners = false
        )
        return bmp
    }

    /**
     * Far-Right 3D Frosted Star Pill (Clean Default + User Colour/Gradient + Universal Effects)
     */
    fun renderStarPillOnly(themeStyle: String, context: Context? = null): Bitmap {
        val w = 166
        val h = 380
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle, context)

        val rect = RectF(34f, 34f, w - 34f, h - 34f)
        val radius = rect.width() / 2f

        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#A8000000")
            maskFilter = BlurMaskFilter(14f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRoundRect(RectF(rect.left, rect.top + 8f, rect.right, rect.bottom + 8f), radius, radius, shadow)

        val pillPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, pal.glassStart, pal.glassEnd, Shader.TileMode.CLAMP)
        }
        canvas.drawPath(pillPath, fill)

        canvas.save()
        canvas.clipPath(pillPath)
        val tex = if (!pal.isWhiteFrost) loadTextureSampled(context, "bg_app_cosmic", 140, 300) else null
        if (tex != null) drawTextureCenterCrop(canvas, tex, rect, alpha = 80)
        val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(rect.left, rect.top, rect.right, rect.top + 120f, Color.argb(56, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + 120f, sheen)
        drawActiveEffectInBounds(canvas, rect.left, rect.top, rect.right, rect.bottom, context, pal.isWhiteFrost)
        canvas.restore()

        val borderShader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, pal.mid, pal.accent, Shader.TileMode.CLAMP)
        if (pal.glowScale > 0.08f) {
            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 9f * pal.glowScale.coerceIn(0.4f, 1.25f)
                shader = borderShader
                maskFilter = BlurMaskFilter(10f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawRoundRect(rect, radius, radius, glow)
        }

        val crisp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.8f
            shader = borderShader
        }
        canvas.drawRoundRect(rect, radius, radius, crisp)

        drawFourPointStar(canvas, rect.centerX(), rect.top + 60f, 25f, 6.2f, pal.mid)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val dotYs = floatArrayOf(188f, 222f, 256f, 292f)
        dotYs.forEachIndexed { idx, y ->
            if (idx == 3) {
                val activeGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = pal.mid
                    maskFilter = BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL)
                }
                canvas.drawCircle(rect.centerX(), y, 10f, activeGlow)
                dotPaint.color = Color.WHITE
                canvas.drawCircle(rect.centerX(), y, 7.5f, dotPaint)
            } else {
                dotPaint.color = Color.parseColor("#8894A3B8")
                canvas.drawCircle(rect.centerX(), y, 4.8f, dotPaint)
            }
        }
        return bmp
    }

    /**
     * 3D Textured Frosted Cyber-HUD Glass Card (Clean Default + User Colour/Gradient + Universal Effects)
     */
    fun renderChamferedGlassBg(
        widthPx: Int,
        heightPx: Int,
        themeStyle: String,
        cutSize: Float = 36f,
        context: Context? = null
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle, context)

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

        draw3DTexturedGlassPath(
            canvas = canvas,
            path = path,
            l = l, t = t, r = r, b = b,
            cut = c,
            pal = pal,
            context = context,
            textureResName = "bg_app_cosmic",
            drawLeftCorners = true
        )
        return bmp
    }

    /**
     * Premium Photo-Backed Luxury Countdown Card Background (Clean Default + User Colour/Gradient + Universal Effects)
     */
    fun renderCountdownWidgetBg(
        widthPx: Int,
        heightPx: Int,
        themeStyle: String,
        context: Context? = null
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle, context)

        val pad = minOf(26f, minOf(widthPx, heightPx) * 0.11f)
        val rect = RectF(pad, pad, widthPx - pad, heightPx - pad)
        val radius = 38f
        val cardPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }

        canvas.save()
        canvas.translate(0f, 9f)
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#C2000000")
            maskFilter = BlurMaskFilter(15f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(cardPath, shadow)
        canvas.restore()

        val baseFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(pal.glassStart, pal.glassMid, pal.glassEnd),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(cardPath, baseFill)

        canvas.save()
        canvas.clipPath(cardPath)

        val tex = if (!pal.isWhiteFrost) {
            loadTextureSampled(context, "img_countdown_card_bg", widthPx / 2, heightPx / 2)
                ?: loadTextureSampled(context, "bg_app_cosmic", widthPx / 2, heightPx / 2)
        } else null
        if (tex != null) {
            drawTextureCenterCrop(canvas, tex, rect, alpha = 115)
        }

        if (!pal.isWhiteFrost) {
            val scrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(Color.parseColor("#AE030917"), Color.parseColor("#7D040D1E"), Color.parseColor("#9C080D1A")),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, scrim)
        }

        val leftAlpha = (68 * pal.glowScale).toInt().coerceIn(0, 95)
        if (leftAlpha > 4) {
            val leftAura = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    rect.left + rect.height() * 0.52f, rect.centerY(), rect.height() * 0.85f,
                    intArrayOf(Color.argb(leftAlpha, Color.red(pal.mid), Color.green(pal.mid), Color.blue(pal.mid)), Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, leftAura)

            val rightAura = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    rect.right - 60f, rect.top + 30f, rect.height() * 0.95f,
                    intArrayOf(Color.argb((leftAlpha * 0.85f).toInt(), Color.red(pal.accent), Color.green(pal.accent), Color.blue(pal.accent)), Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, rightAura)
        }

        val orbitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(38, Color.red(pal.mid), Color.green(pal.mid), Color.blue(pal.mid))
        }
        canvas.drawCircle(rect.right - 30f, rect.top + 10f, rect.height() * 0.65f, orbitPaint)
        orbitPaint.color = Color.argb(34, Color.red(pal.accent), Color.green(pal.accent), Color.blue(pal.accent))
        canvas.drawCircle(rect.right - 30f, rect.top + 10f, rect.height() * 0.92f, orbitPaint)

        val topSheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.left + 20f, rect.top + rect.height() * 0.45f,
                intArrayOf(Color.parseColor("#2EFFFFFF"), Color.parseColor("#0AFFFFFF"), Color.TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.45f, topSheen)

        // Universal Real Particle Effect Layer (Clean by default when "none"!)
        drawActiveEffectInBounds(canvas, rect.left, rect.top, rect.right, rect.bottom, context, pal.isWhiteFrost)
        drawFourPointStar(canvas, rect.right - 46f, rect.top + 38f, 14f, 3.6f, pal.flareGold)

        canvas.restore()

        val borderShader = LinearGradient(
            rect.left, rect.top, rect.right, rect.bottom,
            intArrayOf(pal.mid, Color.parseColor("#BAE6FD"), pal.accent, pal.flareGold),
            floatArrayOf(0f, 0.35f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        if (pal.glowScale > 0.08f) {
            val outerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 10f * pal.glowScale.coerceIn(0.4f, 1.25f)
                shader = borderShader
                maskFilter = BlurMaskFilter(11f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawPath(cardPath, outerGlow)
        }

        val crispBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.2f
            shader = borderShader
        }
        canvas.drawPath(cardPath, crispBorder)

        val innerHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
            color = Color.parseColor("#AAFFFFFF")
        }
        canvas.drawRoundRect(
            RectF(rect.left + 2f, rect.top + 2f, rect.right - 2f, rect.bottom - 2f),
            radius - 2f, radius - 2f, innerHighlight
        )

        return bmp
    }

    /**
     * Flagship 3D Metallic Luxury Countdown Dial (Clean Default + User Colour/Gradient)
     */
    fun renderCountdownRingBadge(
        context: Context,
        daysLeft: Int,
        progressPct: Int,
        themeStyle: String
    ): Bitmap {
        val size = 280
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle, context)
        val cx = size / 2f
        val cy = size / 2f
        val outerOrbR = 114f
        val r = 96f

        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C8000000")
            maskFilter = BlurMaskFilter(14f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawCircle(cx, cy + 6f, r + 5f, shadow)

        val hudArc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            strokeCap = Paint.Cap.ROUND
            shader = SweepGradient(
                cx, cy,
                intArrayOf(pal.mid, pal.flareGold, pal.primary, pal.accent, pal.mid),
                floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f)
            )
        }
        val hudOval = RectF(cx - outerOrbR, cy - outerOrbR, cx + outerOrbR, cy + outerOrbR)
        canvas.drawArc(hudOval, -55f, 42f, false, hudArc)
        canvas.drawArc(hudOval, 35f, 42f, false, hudArc)
        canvas.drawArc(hudOval, 125f, 42f, false, hudArc)
        canvas.drawArc(hudOval, 215f, 42f, false, hudArc)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                cx, cy - 26f, r * 1.15f,
                intArrayOf(Color.parseColor("#F20F284D"), Color.parseColor("#F5050E20"), Color.parseColor("#FA030712")),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, r, bg)

        val tickP = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        for (i in 0 until 36) {
            val a = (i * 10.0 - 90.0) * PI / 180.0
            val isCardinal = i % 9 == 0
            val isMajor = i % 3 == 0
            tickP.strokeWidth = when {
                isCardinal -> 3.0f
                isMajor -> 2.1f
                else -> 1.3f
            }
            tickP.color = when {
                isCardinal -> pal.flareGold
                isMajor -> pal.mid
                else -> Color.parseColor("#5094A3B8")
            }
            val innerLen = if (isCardinal) r - 21f else if (isMajor) r - 17f else r - 14f
            canvas.drawLine(
                cx + (cos(a) * innerLen).toFloat(),
                cy + (sin(a) * innerLen).toFloat(),
                cx + (cos(a) * (r - 9f)).toFloat(),
                cy + (sin(a) * (r - 9f)).toFloat(),
                tickP
            )
        }

        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 11.5f
            color = Color.parseColor("#3564748B")
        }
        canvas.drawCircle(cx, cy, r, track)

        val sweepAngle = ((progressPct.coerceIn(10, 100) / 100f) * 360f)
        val oval = RectF(cx - r, cy - r, cx + r, cy + r)
        val arcShader = LinearGradient(cx - r, cy - r, cx + r, cy + r, pal.mid, pal.flareGold, Shader.TileMode.CLAMP)

        if (pal.glowScale > 0.08f) {
            val arcGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 20f * pal.glowScale.coerceIn(0.4f, 1.25f)
                strokeCap = Paint.Cap.ROUND
                shader = arcShader
                maskFilter = BlurMaskFilter(13f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawArc(oval, -90f, sweepAngle, false, arcGlow)
        }

        val arcCrisp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10.5f
            strokeCap = Paint.Cap.ROUND
            shader = arcShader
        }
        canvas.drawArc(oval, -90f, sweepAngle, false, arcCrisp)

        val arcHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            strokeCap = Paint.Cap.ROUND
            color = Color.parseColor("#DDFFFFFF")
        }
        canvas.drawArc(oval, -90f, sweepAngle, false, arcHighlight)

        val tipRad = ((-90.0 + sweepAngle.toDouble()) * PI) / 180.0
        val tipX = cx + (cos(tipRad) * r).toFloat()
        val tipY = cy + (sin(tipRad) * r).toFloat()
        val tipHalo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.flareGold
            maskFilter = BlurMaskFilter(9f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawCircle(tipX, tipY, 8.5f, tipHalo)
        val tipCore = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawCircle(tipX, tipY, 5.2f, tipCore)

        // Clean Sapphire Glass Dome Reflection (ZERO forced snowflakes!)
        canvas.save()
        canvas.clipPath(Path().apply { addCircle(cx, cy, r - 6f, Path.Direction.CW) })
        val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx, cy - r, cx, cy + 4f, Color.argb(66, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        canvas.drawOval(RectF(cx - r * 0.84f, cy - r * 0.94f, cx + r * 0.84f, cy + 8f), sheen)
        canvas.restore()

        val displayTf = loadSafeFont(context, "font_display", Typeface.create("sans-serif-condensed", Typeface.BOLD))
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = displayTf
            textSize = if (daysLeft >= 100) 60f else 72f
            textAlign = Paint.Align.CENTER
            shader = LinearGradient(cx, cy - 38f, cx, cy + 20f, Color.WHITE, pal.flareGold, Shader.TileMode.CLAMP)
            setShadowLayer(10f, 0f, 4f, Color.parseColor("#CC000000"))
        }
        canvas.drawText(daysLeft.toString(), cx, cy + 16f, numPaint)

        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 18.5f
            letterSpacing = 0.16f
            textAlign = Paint.Align.CENTER
            color = pal.mid
        }
        canvas.drawText(if (daysLeft == 1) "DAY LEFT" else "DAYS LEFT", cx, cy + 44f, unitPaint)

        return bmp
    }

    /**
     * Royal Crown + 3D Metallic Cursive Signature Name Banner (Supports Custom Colour + Universal Effects)
     */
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
        val pal = palette(themeStyle, context)
        val cx = w / 2f

        val bannerRect = RectF(24f, 46f, w - 24f, h - 18f)
        val mistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f, 0f, w.toFloat(), 0f,
                intArrayOf(
                    Color.TRANSPARENT,
                    pal.glassStart,
                    pal.glassMid,
                    pal.glassEnd,
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.16f, 0.5f, 0.84f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(bannerRect, 46f, 46f, mistPaint)

        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(bannerRect, 46f, 46f, Path.Direction.CW) })
        drawActiveEffectInBounds(canvas, bannerRect.left, bannerRect.top, bannerRect.right, bannerRect.bottom, context, pal.isWhiteFrost)
        canvas.restore()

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
                intArrayOf(
                    if (pal.isWhiteFrost) Color.parseColor("#0B1E3D") else Color.WHITE,
                    pal.flareGold,
                    pal.mid,
                    if (pal.isWhiteFrost) Color.parseColor("#0B1E3D") else Color.WHITE
                ),
                floatArrayOf(0f, 0.35f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            setShadowLayer(12f, 0f, 4f, Color.parseColor("#CC000000"))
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
                color = if (pal.isWhiteFrost) Color.parseColor("#1E293B") else Color.parseColor("#E2E8F0")
            }
            canvas.drawText(tagline.uppercase(), cx, 214f, tagPaint)
        }

        return bmp
    }

    /**
     * 3D Cyber Music Bar with Artwork Texture, Glowing Vinyl Disc Ring & Equalizer Bars
     */
    fun renderMusicBarBg(themeStyle: String, context: Context? = null): Bitmap {
        val w = 920
        val h = 280
        val bmp = renderChamferedGlassBg(w, h, themeStyle, cutSize = 40f, context = context)
        val canvas = Canvas(bmp)
        val pal = palette(themeStyle, context)

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(400f, h - 98f, w - 54f, h - 42f, pal.mid, pal.flareGold, Shader.TileMode.CLAMP)
        }
        val heights = intArrayOf(
            14, 22, 16, 30, 18, 36, 24, 18, 30, 42,
            26, 20, 32, 46, 34, 22, 38, 50, 40, 30,
            44, 48, 36, 30, 42, 34, 26, 20, 26, 16
        )
        val startX = 435f
        val baseY = h - 42f
        heights.forEachIndexed { idx, bh ->
            val x = startX + idx * 14f
            barPaint.alpha = (145 + idx * 4).coerceAtMost(245)
            canvas.drawRoundRect(RectF(x, baseY - bh, x + 7.5f, baseY), 3.5f, 3.5f, barPaint)
        }

        val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
            color = Color.parseColor("#55CBD5E1")
        }
        canvas.drawCircle(138f, h / 2f, 82f, groovePaint)

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            shader = LinearGradient(54f, 54f, 210f, 210f, pal.mid, pal.flareGold, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(138f, h / 2f, 74f, ringPaint)

        return bmp
    }

    /**
     * 3D Radial-Shaded Sun/Moon & Volumetric Layered Cloud Weather Icon
     */
    fun renderWeatherBitmap(code: Int, isDay: Boolean): Bitmap {
        val size = 120
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val u = size / 100f

        val isClear = code == 0
        val isRain = code in 51..99

        if (isDay) {
            val sx = if (isClear) 50f * u else 60f * u
            val sy = if (isClear) 50f * u else 33f * u
            val sr = if (isClear) 27f * u else 21f * u

            val sunGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    sx, sy, sr * 1.65f,
                    intArrayOf(Color.parseColor("#AAFB923C"), Color.parseColor("#55FACC15"), Color.TRANSPARENT),
                    floatArrayOf(0.25f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(sx, sy, sr * 1.65f, sunGlow)

            val sun3D = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    sx - sr * 0.3f, sy - sr * 0.3f, sr * 1.3f,
                    intArrayOf(Color.parseColor("#FFFBEB"), Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"), Color.parseColor("#EA580C")),
                    floatArrayOf(0f, 0.38f, 0.78f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(sx, sy, sr, sun3D)
        } else {
            val mx = if (isClear) 50f * u else 60f * u
            val my = if (isClear) 50f * u else 33f * u
            val mr = if (isClear) 25f * u else 20f * u

            val moonGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    mx, my, mr * 1.55f,
                    intArrayOf(Color.parseColor("#8838BDF8"), Color.TRANSPARENT),
                    floatArrayOf(0.3f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(mx, my, mr * 1.55f, moonGlow)

            val moon3D = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(mx - mr, my - mr, mx + mr, my + mr, Color.WHITE, Color.parseColor("#BAE6FD"), Shader.TileMode.CLAMP)
            }
            canvas.drawCircle(mx, my, mr, moon3D)
            val moonCut = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0A1628") }
            canvas.drawCircle(mx + mr * 0.42f, my - mr * 0.28f, mr * 0.78f, moonCut)
        }

        if (!isClear) {
            val cy = if (isRain) 56f * u else 65f * u
            val cloud3D = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, cy - 30f * u, 0f, cy + 20f * u,
                    intArrayOf(Color.WHITE, Color.parseColor("#E2E8F0"), Color.parseColor("#94A3B8")),
                    floatArrayOf(0f, 0.62f, 1f),
                    Shader.TileMode.CLAMP
                )
                setShadowLayer(6f * u, 0f, 4f * u, Color.parseColor("#88000000"))
            }
            val cloudPath = Path().apply {
                addCircle(35f * u, cy - 8f * u, 17f * u, Path.Direction.CW)
                addCircle(54f * u, cy - 14f * u, 21f * u, Path.Direction.CW)
                addCircle(70f * u, cy - 4f * u, 14f * u, Path.Direction.CW)
                addRoundRect(RectF(19f * u, cy - 4f * u, 83f * u, cy + 16f * u), 12f * u, 12f * u, Path.Direction.CW)
            }
            canvas.drawPath(cloudPath, cloud3D)
        }

        if (isRain) {
            val rainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 74f * u, 0f, 94f * u, Color.parseColor("#7DD3FC"), Color.parseColor("#0EA5E9"), Shader.TileMode.CLAMP)
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeWidth = 5.2f * u
            }
            canvas.drawLine(34f * u, 76f * u, 29f * u, 92f * u, rainPaint)
            canvas.drawLine(50f * u, 76f * u, 45f * u, 92f * u, rainPaint)
            canvas.drawLine(66f * u, 76f * u, 61f * u, 92f * u, rainPaint)
        }
        return bmp
    }

    /**
     * Core 3D Textured Frosted Glass (100% CLEAN default — ZERO forced snow — supports Custom Colour + Real Particle Effects!)
     */
    private fun draw3DTexturedGlassPath(
        canvas: Canvas,
        path: Path,
        l: Float,
        t: Float,
        r: Float,
        b: Float,
        cut: Float,
        pal: ThemePalette,
        context: Context?,
        textureResName: String,
        drawLeftCorners: Boolean
    ) {
        // 1. 3D Floating Drop Shadow underneath
        canvas.save()
        canvas.translate(0f, 9f)
        val dropShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#B0000000")
            maskFilter = BlurMaskFilter(15f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(path, dropShadow)
        canvas.restore()

        // 2. Frosted Midnight Glass (or White Frost Glass when selected)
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

        // 3. Clipped Interior Textures + Custom Glow + Universal Real Particle Effect Layer
        canvas.save()
        canvas.clipPath(path)

        val tex = if (!pal.isWhiteFrost) {
            loadTextureSampled(context, textureResName, (r - l).toInt().coerceAtLeast(240), (b - t).toInt().coerceAtLeast(160))
        } else null
        if (tex != null) {
            drawTextureCenterCrop(canvas, tex, RectF(l, t, r, b), alpha = 95)
        }

        // Subtle Cyber Tech Micro-Grid Texture
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(18, Color.red(pal.mid), Color.green(pal.mid), Color.blue(pal.mid))
            strokeWidth = 1.2f
        }
        val step = 34f
        var gx = l
        while (gx < r) {
            canvas.drawLine(gx, t, gx, b, gridPaint)
            gx += step
        }
        var gy = t
        while (gy < b) {
            canvas.drawLine(l, gy, r, gy, gridPaint)
            gy += step
        }

        // Ambient Top-Left & Bottom-Right Internal Glow matching user's Colour/Gradient choice
        val glowAlpha1 = (56 * pal.glowScale).toInt().coerceIn(0, 86)
        if (glowAlpha1 > 4) {
            val cyanGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    l + (r - l) * 0.18f, t, (r - l) * 0.55f,
                    intArrayOf(Color.argb(glowAlpha1, Color.red(pal.mid), Color.green(pal.mid), Color.blue(pal.mid)), Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(l, t, r, b, cyanGlow)

            val goldGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    r - (r - l) * 0.14f, b, (r - l) * 0.45f,
                    intArrayOf(Color.argb((glowAlpha1 * 0.88f).toInt(), Color.red(pal.accent), Color.green(pal.accent), Color.blue(pal.accent)), Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(l, t, r, b, goldGlow)
        }

        // Clean Glass Specular Reflection Band on Upper 42%
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                l, t, l + 40f, t + (b - t) * 0.44f,
                intArrayOf(Color.parseColor("#2EFFFFFF"), Color.parseColor("#0AFFFFFF"), Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(l, t, r, t + (b - t) * 0.44f, sheenPaint)

        if (!pal.isWhiteFrost) {
            val bottomShade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, b - 24f, 0f, b, Color.TRANSPARENT, Color.parseColor("#78000000"), Shader.TileMode.CLAMP)
            }
            canvas.drawRect(l, b - 24f, r, b, bottomShade)
        }

        // Plug-in Real Particle Effects (none = 100% clean, Snowfall, Sakura, Fireflies, Galaxy, Magical Glow!)
        drawActiveEffectInBounds(canvas, l, t, r, b, context, pal.isWhiteFrost)

        canvas.restore()

        // 4. Outer Neon Bloom
        val borderShader = LinearGradient(
            l, t, r, b,
            intArrayOf(pal.primary, pal.mid, Color.WHITE, pal.accent, pal.flareGold),
            floatArrayOf(0f, 0.32f, 0.52f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        if (pal.glowScale > 0.08f) {
            val outerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 9.5f * pal.glowScale.coerceIn(0.4f, 1.25f)
                shader = borderShader
                maskFilter = BlurMaskFilter(10f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawPath(path, outerGlow)
        }

        // 5. Crisp 3D Metallic Rim Stroke + Specular Highlight
        val crispBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.2f
            shader = borderShader
        }
        canvas.drawPath(path, crispBorder)

        val innerShine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
            color = Color.parseColor("#99FFFFFF")
        }
        canvas.drawPath(path, innerShine)

        // 6. Sharp 3D HUD Corner Tech Brackets on Chamfers
        val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5.5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        bracketPaint.color = pal.mid
        val trPath = Path().apply {
            moveTo(r - cut - 26f, t)
            lineTo(r - cut, t)
            lineTo(r, t + cut)
            lineTo(r, t + cut + 18f)
        }
        canvas.drawPath(trPath, bracketPaint)

        bracketPaint.color = pal.flareGold
        val brPath = Path().apply {
            moveTo(r, b - cut - 18f)
            lineTo(r, b - cut)
            lineTo(r - cut, b)
            lineTo(r - cut - 26f, b)
        }
        canvas.drawPath(brPath, bracketPaint)

        if (drawLeftCorners) {
            bracketPaint.color = pal.mid
            val tlPath = Path().apply {
                moveTo(l, t + cut + 18f)
                lineTo(l, t + cut)
                lineTo(l + cut, t)
                lineTo(l + cut + 26f, t)
            }
            canvas.drawPath(tlPath, bracketPaint)
        }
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
