package com.darkeio.studypulse

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.ReplacementSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

data class NovaAiChatTurn(
    val role: String,
    val text: String
)

data class NovaAiActionChip(
    val type: String, // VIEW_PLANS, SHARE_SONG, COPY_LINK, ADD_STORY, OPEN_PLAYLIST, OPEN_FRIENDS, EXPLAIN_MORE, SUMMARIZE
    val label: String,
    val target: String = ""
)

data class NovaAiAssistantReply(
    val replyText: String,
    val action: String = "NONE",
    val actionTarget: String = "",
    val buttons: List<NovaAiActionChip> = emptyList(),
    val songs: List<NovaTrack> = emptyList(),
    val richBlocksJson: String = "[]",
    val modelUsed: String = "",
    val routeReason: String = "",
    val errorMsg: String? = null
)

/**
 * NovaAiAssistant v3.0 — Ultra-Rich ChatGPT-Grade Formatting & Floating Glass Chat Studio
 * - Strict Per-ID chat cache isolation (msgs_json_<uidKey>) + instant load on dialog open (zero blank screen bug!)
 * - Floating translucent rounded glass footer (zero solid bottom wall) + modern glowing Send icon
 * - Clean header with 3-dot (⋮) overflow menu (New Chat + Delete Chat)
 * - Animated bottom 3-dot Typing Pill (• • •) + smooth fluid reveal & staggered card spring animations
 * - Live synced Play/Pause icons on all song cards + instant background playback on "play <song>"
 * - Dedicated Rich Cards: Recommended Songs (+ Copy All Songs), Your Subscription (+ live quota), Your Playlists (+ Create Playlist)
 * - ChatGPT-Level Native Blocks: Data/Comparison Tables, Key-Value Rows, 2/3-Col Stat Grids, Horizontal Rows,
 *   Side-by-Side Comparison Cards, Verdict/Info/Success/Warning/Quote/Takeaway/Accent Cards, Before/After Diff,
 *   Expandable Sections, Timelines, Code & Terminal Blocks, and Inline Colored Pills!
 * - Zero duplicate buttons + zero unnecessary Copy buttons on casual messages (long-press any reply to copy!)
 */
object NovaAiAssistant {

    private const val NOVA_AI_CHAT_PREFS = "novapulse_nova_ai_chat_v2"
    private val mainHandler = Handler(Looper.getMainLooper())
    private val aiExec = Executors.newSingleThreadExecutor()

    private data class NovaAiUiMessage(
        val isUser: Boolean,
        val text: String,
        val attachedSong: NovaTrack? = null,
        val songs: List<NovaTrack> = emptyList(),
        val buttons: List<NovaAiActionChip> = emptyList(),
        val richBlocksJson: String = "[]",
        val action: String = "NONE",
        val actionTarget: String = ""
    )

    private fun resolveActiveAccountKey(ctx: Context): String {
        val u = try { NovaCloudHub.getCurrentUser() } catch (_: Throwable) { null }
        val raw = u?.uid?.trim()?.ifBlank { u.email?.trim().orEmpty() }
            ?: try {
                ctx.applicationContext.getSharedPreferences("novapulse_account_guard_v1", Context.MODE_PRIVATE)
                    .getString("last_active_account_key", "").orEmpty()
            } catch (_: Throwable) { "" }
        val clean = raw.lowercase(Locale.ENGLISH).replace(Regex("[^a-z0-9]"), "_")
        return clean.ifBlank { "guest" }
    }

    private fun chatStorageKeyForActiveAccount(ctx: Context): String =
        "msgs_json_${resolveActiveAccountKey(ctx)}"

    fun resetForAccountSwitch(ctx: Context) {
        // Per-ID keys stay isolated by account UID; no cross-account leakage ever occurs.
        try {
            val sp = ctx.applicationContext.getSharedPreferences(NOVA_AI_CHAT_PREFS, Context.MODE_PRIVATE)
            if (sp.contains("msgs_json")) {
                sp.edit().remove("msgs_json").apply()
            }
        } catch (_: Throwable) {}
    }

    // ================= CUSTOM VECTOR EMBLEM & CRISP GLYPHS =================

    fun createNovaAiEmblemDrawable(): Drawable = NovaAiEmblemDrawable()

    private class NovaAiEmblemDrawable : Drawable() {
        private val bgFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val rimStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4AF37"); style = Paint.Style.STROKE
        }
        private val orbitStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#667DD3FC"); style = Paint.Style.STROKE
        }
        private val starFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5D67B"); style = Paint.Style.FILL
        }
        private val dotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7DD3FC"); style = Paint.Style.FILL
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            val w = b.width().toFloat().coerceAtLeast(1f)
            val h = b.height().toFloat().coerceAtLeast(1f)
            val cx = b.left + w / 2f
            val cy = b.top + h / 2f
            val r = minOf(w, h) * 0.48f

            bgFill.shader = LinearGradient(
                b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(),
                Color.parseColor("#181D2B"), Color.parseColor("#0A0D16"), Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, r, bgFill)

            rimStroke.strokeWidth = (r * 0.11f).coerceAtLeast(1.5f)
            canvas.drawCircle(cx, cy, r * 0.94f, rimStroke)

            orbitStroke.strokeWidth = (r * 0.08f).coerceAtLeast(1.2f)
            canvas.save()
            canvas.rotate(-26f, cx, cy)
            canvas.drawOval(RectF(cx - r * 0.72f, cy - r * 0.34f, cx + r * 0.72f, cy + r * 0.34f), orbitStroke)
            canvas.restore()

            val sr = r * 0.44f
            val star = Path().apply {
                moveTo(cx, cy - sr)
                quadTo(cx + sr * 0.16f, cy - sr * 0.16f, cx + sr, cy)
                quadTo(cx + sr * 0.16f, cy + sr * 0.16f, cx, cy + sr)
                quadTo(cx - sr * 0.16f, cy + sr * 0.16f, cx - sr, cy)
                quadTo(cx - sr * 0.16f, cy - sr * 0.16f, cx, cy - sr)
                close()
            }
            canvas.drawPath(star, starFill)
            canvas.drawCircle(cx + r * 0.42f, cy - r * 0.36f, r * 0.11f, dotFill)
        }

        override fun setAlpha(a: Int) {
            bgFill.alpha = a; rimStroke.alpha = a; orbitStroke.alpha = a; starFill.alpha = a; dotFill.alpha = a
        }

        override fun setColorFilter(cf: ColorFilter?) {
            bgFill.colorFilter = cf; rimStroke.colorFilter = cf; orbitStroke.colorFilter = cf
            starFill.colorFilter = cf; dotFill.colorFilter = cf
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private class AiGlyph(private val kind: String, tint: Int) : Drawable() {
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint; style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint; style = Paint.Style.FILL
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            val s = minOf(b.width(), b.height()).toFloat().coerceAtLeast(1f)
            val ox = b.left + (b.width() - s) / 2f
            val oy = b.top + (b.height() - s) / 2f
            canvas.save()
            canvas.translate(ox, oy)
            canvas.scale(s / 24f, s / 24f)
            stroke.strokeWidth = 2.0f

            when (kind) {
                "back" -> {
                    canvas.drawPath(Path().apply { moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f) }, stroke)
                }
                "close" -> {
                    canvas.drawLine(6.5f, 6.5f, 17.5f, 17.5f, stroke)
                    canvas.drawLine(17.5f, 6.5f, 6.5f, 17.5f, stroke)
                }
                "dots" -> {
                    canvas.drawCircle(12f, 5.5f, 1.85f, fill)
                    canvas.drawCircle(12f, 12f, 1.85f, fill)
                    canvas.drawCircle(12f, 18.5f, 1.85f, fill)
                }
                "plus" -> {
                    canvas.drawLine(12f, 5f, 12f, 19f, stroke)
                    canvas.drawLine(5f, 12f, 19f, 12f, stroke)
                }
                "trash" -> {
                    canvas.drawLine(5.5f, 7f, 18.5f, 7f, stroke)
                    canvas.drawLine(9.5f, 4.5f, 14.5f, 4.5f, stroke)
                    canvas.drawRoundRect(RectF(7f, 7f, 17f, 19.5f), 2f, 2f, stroke)
                    canvas.drawLine(10.2f, 10.5f, 10.2f, 16.5f, stroke)
                    canvas.drawLine(13.8f, 10.5f, 13.8f, 16.5f, stroke)
                }
                "send_modern" -> {
                    // Sleek upward-right paper plane / rocket arrow
                    val p = Path().apply {
                        moveTo(4.2f, 11.4f)
                        lineTo(19.6f, 4.6f)
                        lineTo(13.4f, 19.8f)
                        lineTo(10.6f, 13.6f)
                        close()
                    }
                    canvas.drawPath(p, fill)
                }
                "play" -> {
                    val p = Path().apply { moveTo(7.8f, 5.2f); lineTo(19.2f, 12f); lineTo(7.8f, 18.8f); close() }
                    canvas.drawPath(p, fill)
                }
                "pause" -> {
                    canvas.drawRoundRect(RectF(6.8f, 5.2f, 10.5f, 18.8f), 1.4f, 1.4f, fill)
                    canvas.drawRoundRect(RectF(13.5f, 5.2f, 17.2f, 18.8f), 1.4f, 1.4f, fill)
                }
                "share_arrow" -> {
                    val p = Path().apply {
                        moveTo(14.0f, 4.8f); lineTo(20.6f, 10.6f); lineTo(14.0f, 16.4f)
                        lineTo(14.0f, 12.9f)
                        cubicTo(9.2f, 12.9f, 5.9f, 14.8f, 3.8f, 18.8f)
                        cubicTo(4.4f, 12.2f, 8.2f, 8.3f, 14.0f, 8.3f)
                        close()
                    }
                    canvas.drawPath(p, fill)
                }
                "copy" -> {
                    canvas.drawRoundRect(RectF(8.5f, 8.5f, 19.2f, 19.2f), 2.5f, 2.5f, stroke)
                    canvas.drawPath(Path().apply {
                        moveTo(15.5f, 8.5f); lineTo(15.5f, 6.2f)
                        quadTo(15.5f, 4.8f, 14.1f, 4.8f); lineTo(6.2f, 4.8f)
                        quadTo(4.8f, 4.8f, 4.8f, 6.2f); lineTo(4.8f, 14.1f)
                        quadTo(4.8f, 15.5f, 6.2f, 15.5f); lineTo(8.5f, 15.5f)
                    }, stroke)
                }
                "link" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(10f, 14f); lineTo(14f, 10f)
                        moveTo(8.5f, 10.5f); lineTo(6.5f, 12.5f)
                        cubicTo(4.6f, 14.4f, 4.6f, 17.5f, 6.5f, 19.4f)
                        cubicTo(8.4f, 21.3f, 11.5f, 21.3f, 13.4f, 19.4f); lineTo(15.2f, 17.6f)
                        moveTo(15.5f, 13.5f); lineTo(17.5f, 11.5f)
                        cubicTo(19.4f, 9.6f, 19.4f, 6.5f, 17.5f, 4.6f)
                        cubicTo(15.6f, 2.7f, 12.5f, 2.7f, 10.6f, 4.6f); lineTo(8.8f, 6.4f)
                    }, stroke)
                }
                "crown" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(3.8f, 17.5f); lineTo(5.6f, 8.0f); lineTo(9.8f, 12.0f)
                        lineTo(12f, 6.2f); lineTo(14.2f, 12.0f); lineTo(18.4f, 8.0f)
                        lineTo(20.2f, 17.5f); close()
                    }, stroke)
                }
                "story_plus" -> {
                    canvas.drawCircle(12f, 12f, 8.4f, stroke)
                    canvas.drawLine(12f, 8.4f, 12f, 15.6f, stroke)
                    canvas.drawLine(8.4f, 12f, 15.6f, 12f, stroke)
                }
                "music" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(10f, 17.2f); lineTo(10f, 6.8f); lineTo(18.5f, 5.2f); lineTo(18.5f, 15.4f)
                    }, stroke)
                    canvas.drawCircle(7.8f, 17.5f, 2.4f, stroke)
                    canvas.drawCircle(16.3f, 15.7f, 2.4f, stroke)
                }
                "playlist" -> {
                    canvas.drawLine(4.5f, 7f, 15.5f, 7f, stroke)
                    canvas.drawLine(4.5f, 12f, 15.5f, 12f, stroke)
                    canvas.drawLine(4.5f, 17f, 11.5f, 17f, stroke)
                    canvas.drawLine(16.5f, 15.5f, 16.5f, 19.5f, stroke)
                    canvas.drawLine(14.5f, 17.5f, 18.5f, 17.5f, stroke)
                }
                "download" -> {
                    canvas.drawLine(12f, 4.5f, 12f, 14.8f, stroke)
                    canvas.drawPath(Path().apply { moveTo(8f, 11.2f); lineTo(12f, 15.4f); lineTo(16f, 11.2f) }, stroke)
                    canvas.drawPath(Path().apply { moveTo(5f, 17.2f); lineTo(5f, 19.2f); lineTo(19f, 19.2f); lineTo(19f, 17.2f) }, stroke)
                }
                "book" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(4.5f, 6.5f); quadTo(8.5f, 5.2f, 12f, 7.4f)
                        quadTo(15.5f, 5.2f, 19.5f, 6.5f); lineTo(19.5f, 18.2f)
                        quadTo(15.5f, 16.8f, 12f, 18.8f); quadTo(8.5f, 16.8f, 4.5f, 18.2f); close()
                        moveTo(12f, 7.4f); lineTo(12f, 18.8f)
                    }, stroke)
                }
                "chevron_down" -> {
                    canvas.drawPath(Path().apply { moveTo(6.5f, 9.5f); lineTo(12f, 15f); lineTo(17.5f, 9.5f) }, stroke)
                }
                "chevron_up" -> {
                    canvas.drawPath(Path().apply { moveTo(6.5f, 14.5f); lineTo(12f, 9f); lineTo(17.5f, 14.5f) }, stroke)
                }
                "check" -> {
                    canvas.drawPath(Path().apply { moveTo(5.5f, 12.5f); lineTo(10f, 17f); lineTo(18.5f, 7.5f) }, stroke)
                }
                "info" -> {
                    canvas.drawCircle(12f, 12f, 8.6f, stroke)
                    canvas.drawCircle(12f, 8.4f, 1.1f, fill)
                    canvas.drawLine(12f, 11.4f, 12f, 16.2f, stroke)
                }
                "warn" -> {
                    canvas.drawPath(Path().apply { moveTo(12f, 4.2f); lineTo(20.2f, 18.8f); lineTo(3.8f, 18.8f); close() }, stroke)
                    canvas.drawLine(12f, 9.5f, 12f, 13.8f, stroke)
                    canvas.drawCircle(12f, 16.2f, 1.05f, fill)
                }
                "code" -> {
                    canvas.drawPath(Path().apply { moveTo(8.5f, 7.5f); lineTo(4f, 12f); lineTo(8.5f, 16.5f) }, stroke)
                    canvas.drawPath(Path().apply { moveTo(15.5f, 7.5f); lineTo(20f, 12f); lineTo(15.5f, 16.5f) }, stroke)
                    canvas.drawLine(13.2f, 6.2f, 10.8f, 17.8f, stroke)
                }
                "sparkle" -> {
                    val p = Path().apply {
                        moveTo(12f, 3.5f); quadTo(13.2f, 10.8f, 20.5f, 12f)
                        quadTo(13.2f, 13.2f, 12f, 20.5f); quadTo(10.8f, 13.2f, 3.5f, 12f)
                        quadTo(10.8f, 10.8f, 12f, 3.5f); close()
                    }
                    canvas.drawPath(p, fill)
                }
                "explain" -> {
                    canvas.drawCircle(12f, 12f, 7.8f, stroke)
                    canvas.drawPath(Path().apply { moveTo(12f, 8f); lineTo(12f, 12.2f); lineTo(15f, 14f) }, stroke)
                }
                "summarize" -> {
                    canvas.drawLine(5f, 7.5f, 19f, 7.5f, stroke)
                    canvas.drawLine(5f, 12f, 15.5f, 12f, stroke)
                    canvas.drawLine(5f, 16.5f, 12f, 16.5f, stroke)
                }
            }
            canvas.restore()
        }

        override fun setAlpha(a: Int) { stroke.alpha = a; fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { stroke.colorFilter = cf; fill.colorFilter = cf }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    // ================= INLINE ROUNDED PILL SPAN (GREEN / RED / GOLD / BLUE / PURPLE) =================

    private class InlinePillSpan(
        private val bgColor: Int,
        private val borderColor: Int,
        private val textColor: Int,
        private val density: Float
    ) : ReplacementSpan() {
        private val padH = 7f * density
        private val padV = 1.5f * density
        private val radius = 7f * density
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f * density
            color = borderColor
        }
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = bgColor
        }

        override fun getSize(
            paint: Paint,
            text: CharSequence,
            start: Int,
            end: Int,
            fm: Paint.FontMetricsInt?
        ): Int {
            val prevSize = paint.textSize
            val prevBold = paint.isFakeBoldText
            paint.textSize = prevSize * 0.86f
            paint.isFakeBoldText = true
            val w = paint.measureText(text, start, end) + padH * 2f + 4f * density
            paint.textSize = prevSize
            paint.isFakeBoldText = prevBold
            return w.toInt()
        }

        override fun draw(
            canvas: Canvas,
            text: CharSequence,
            start: Int,
            end: Int,
            x: Float,
            top: Int,
            y: Int,
            bottom: Int,
            paint: Paint
        ) {
            val prevColor = paint.color
            val prevSize = paint.textSize
            val prevBold = paint.isFakeBoldText

            paint.textSize = prevSize * 0.86f
            paint.isFakeBoldText = true
            val textW = paint.measureText(text, start, end)
            val fm = paint.fontMetrics
            val boxTop = y + fm.ascent - padV
            val boxBottom = y + fm.descent + padV
            val rect = RectF(x + 2f * density, boxTop, x + 2f * density + textW + padH * 2f, boxBottom)
            canvas.drawRoundRect(rect, radius, radius, bgPaint)
            canvas.drawRoundRect(rect, radius, radius, strokePaint)

            paint.color = textColor
            canvas.drawText(text, start, end, rect.left + padH, y.toFloat() - 0.5f * density, paint)

            paint.color = prevColor
            paint.textSize = prevSize
            paint.isFakeBoldText = prevBold
        }
    }

    // ================= RICH LATEX + MARKDOWN + INLINE PILLS RENDERER =================

    private val SUPERSCRIPTS = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
        '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '+' to '⁺', '-' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾', 'n' to 'ⁿ', 'i' to 'ⁱ'
    )
    private val SUBSCRIPTS = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
        '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
        '+' to '₊', '-' to '₋', '=' to '₌', '(' to '₍', ')' to '₎'
    )

    private fun toSuper(s: String): String = s.map { SUPERSCRIPTS[it] ?: it }.joinToString("")
    private fun toSub(s: String): String = s.map { SUBSCRIPTS[it] ?: it }.joinToString("")

    fun convertLatexSymbolsToUnicode(raw: String): String {
        var out = raw
        out = out.replace(Regex("""\\boxed\{([^{}]+)\}""")) { "⟪ ${it.groupValues[1].trim()} ⟫" }
        out = out.replace(Regex("""\\frac\{([^{}]+)\}\{([^{}]+)\}""")) { "(${it.groupValues[1].trim()}) / (${it.groupValues[2].trim()})" }
        out = out.replace(Regex("""\\sqrt\{([^{}]+)\}""")) { "√(${it.groupValues[1].trim()})" }
        out = out.replace(Regex("""\\text\{([^{}]+)\}""")) { it.groupValues[1] }
        out = out.replace(Regex("""\\mathrm\{([^{}]+)\}""")) { it.groupValues[1] }
        out = out.replace(Regex("""\\vec\{([^{}]+)\}""")) { "${it.groupValues[1]}⃗" }

        val replacements = listOf(
            "\\times" to "×", "\\cdot" to "·", "\\div" to "÷", "\\pm" to "±", "\\mp" to "∓",
            "\\leq" to "≤", "\\le" to "≤", "\\geq" to "≥", "\\ge" to "≥", "\\neq" to "≠",
            "\\approx" to "≈", "\\propto" to "∝", "\\infty" to "∞", "\\rightarrow" to "→",
            "\\to" to "→", "\\Rightarrow" to "⇒", "\\Leftarrow" to "⇐", "\\Leftrightarrow" to "⇔",
            "\\degree" to "°", "^\\circ" to "°", "\\circ" to "°",
            "\\alpha" to "α", "\\beta" to "β", "\\gamma" to "γ", "\\delta" to "δ", "\\Delta" to "Δ",
            "\\theta" to "θ", "\\lambda" to "λ", "\\mu" to "μ", "\\pi" to "π", "\\rho" to "ρ",
            "\\sigma" to "σ", "\\Sigma" to "Σ", "\\omega" to "ω", "\\Omega" to "Ω", "\\phi" to "φ",
            "\\varepsilon" to "ε", "\\epsilon" to "ε", "\\eta" to "η", "\\tau" to "τ",
            "\\int" to "∫", "\\sum" to "∑", "\\partial" to "∂", "\\nabla" to "∇", "\\angle" to "∠",
            "\\left" to "", "\\right" to "", "\\quad" to "  ", "\\," to " "
        )
        for ((k, v) in replacements) out = out.replace(k, v)

        out = out.replace(Regex("""\^\{([^{}]+)\}""")) { toSuper(it.groupValues[1]) }
        out = out.replace(Regex("""\^([0-9n+-])""")) { toSuper(it.groupValues[1]) }
        out = out.replace(Regex("""_\{([^{}]+)\}""")) { toSub(it.groupValues[1]) }
        out = out.replace(Regex("""_([0-9])""")) { toSub(it.groupValues[1]) }
        return out
    }

    private fun resolvePillColors(tone: String): Triple<Int, Int, Int> = when (tone.lowercase(Locale.ENGLISH)) {
        "green", "success", "active", "positive", "done", "emerald" ->
            Triple(Color.parseColor("#221ED760"), Color.parseColor("#551ED760"), Color.parseColor("#4ADE80"))
        "red", "danger", "critical", "error", "crimson", "before" ->
            Triple(Color.parseColor("#26EF4444"), Color.parseColor("#55F87171"), Color.parseColor("#FCA5A5"))
        "amber", "orange", "warn", "warning", "important" ->
            Triple(Color.parseColor("#28F59E0B"), Color.parseColor("#55FBBF24"), Color.parseColor("#FBBF24"))
        "gold", "pro", "vip", "ultra", "premium" ->
            Triple(Color.parseColor("#28D4AF37"), Color.parseColor("#66F5D67B"), Color.parseColor("#F5D67B"))
        "purple", "creative", "violet" ->
            Triple(Color.parseColor("#28A855F7"), Color.parseColor("#55C084FC"), Color.parseColor("#D8B4FE"))
        "blue", "sky", "info", "verified", "fast", "frost", "ready" ->
            Triple(Color.parseColor("#2638BDF8"), Color.parseColor("#557DD3FC"), Color.parseColor("#7DD3FC"))
        else ->
            Triple(Color.parseColor("#22FFFFFF"), Color.parseColor("#38FFFFFF"), Color.parseColor("#E2E8F0"))
    }

    private fun buildRichFormattedText(raw: String, density: Float): CharSequence {
        val text = convertLatexSymbolsToUnicode(raw)
        val sb = SpannableStringBuilder()
        val lines = text.split("\n")

        for ((li, lineRaw) in lines.withIndex()) {
            if (li > 0) sb.append("\n")
            val trimmed = lineRaw.trim()
            if (trimmed.startsWith("### ") || trimmed.startsWith("## ") || trimmed.startsWith("# ")) {
                val hText = trimmed.replaceFirst(Regex("""^#{1,3}\s+"""), "")
                val s = sb.length
                sb.append(hText)
                sb.setSpan(StyleSpan(Typeface.BOLD), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(ForegroundColorSpan(Color.parseColor("#F5D67B")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(RelativeSizeSpan(1.09f), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                continue
            }
            if (trimmed == "---" || trimmed == "***") {
                val s = sb.length
                sb.append("──────────────────")
                sb.setSpan(ForegroundColorSpan(Color.parseColor("#33FFFFFF")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                continue
            }

            val line = when {
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> "  •  " + trimmed.substring(2)
                else -> lineRaw
            }

            var i = 0
            while (i < line.length) {
                when {
                    // Inline colored pill: [[green:Active]] or [[red:Important Point]]
                    line.startsWith("[[", i) -> {
                        val end = line.indexOf("]]", i + 2)
                        if (end > i + 2) {
                            val inside = line.substring(i + 2, end)
                            val colon = inside.indexOf(':')
                            val tone = if (colon > 0) inside.substring(0, colon).trim() else "blue"
                            val label = if (colon > 0) inside.substring(colon + 1).trim() else inside.trim()
                            val (bg, stroke, fg) = resolvePillColors(tone)
                            val s = sb.length
                            sb.append(label)
                            sb.setSpan(InlinePillSpan(bg, stroke, fg, density), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            i = end + 2
                        } else {
                            sb.append(line[i]); i++
                        }
                    }
                    // Block math $$...$$
                    line.startsWith("$$", i) -> {
                        val end = line.indexOf("$$", i + 2)
                        if (end > i + 2) {
                            val math = line.substring(i + 2, end).trim()
                            val s = sb.length
                            sb.append("  $math  ")
                            sb.setSpan(BackgroundColorSpan(Color.parseColor("#2238BDF8")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            sb.setSpan(ForegroundColorSpan(Color.parseColor("#BAE6FD")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            sb.setSpan(StyleSpan(Typeface.BOLD), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            sb.setSpan(TypefaceSpan("monospace"), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            i = end + 2
                        } else {
                            sb.append(line[i]); i++
                        }
                    }
                    // Boxed formula ⟪ ... ⟫
                    line.startsWith("⟪", i) -> {
                        val end = line.indexOf("⟫", i + 1)
                        if (end > i + 1) {
                            val inner = line.substring(i + 1, end).trim()
                            val s = sb.length
                            sb.append("  $inner  ")
                            sb.setSpan(BackgroundColorSpan(Color.parseColor("#2AD4AF37")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            sb.setSpan(ForegroundColorSpan(Color.parseColor("#FDE68A")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            sb.setSpan(StyleSpan(Typeface.BOLD), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            i = end + 1
                        } else {
                            sb.append(line[i]); i++
                        }
                    }
                    // Bold **...**
                    line.startsWith("**", i) -> {
                        val end = line.indexOf("**", i + 2)
                        if (end > i + 2) {
                            val inner = line.substring(i + 2, end)
                            val s = sb.length
                            sb.append(inner)
                            sb.setSpan(StyleSpan(Typeface.BOLD), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            sb.setSpan(ForegroundColorSpan(Color.WHITE), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            i = end + 2
                        } else {
                            sb.append(line[i]); i++
                        }
                    }
                    // Strikethrough ~~...~~
                    line.startsWith("~~", i) -> {
                        val end = line.indexOf("~~", i + 2)
                        if (end > i + 2) {
                            val inner = line.substring(i + 2, end)
                            val s = sb.length
                            sb.append(inner)
                            sb.setSpan(StrikethroughSpan(), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            sb.setSpan(ForegroundColorSpan(Color.parseColor("#94A3B8")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            i = end + 2
                        } else {
                            sb.append(line[i]); i++
                        }
                    }
                    // Inline code `...`
                    line[i] == '`' -> {
                        val end = line.indexOf('`', i + 1)
                        if (end > i + 1) {
                            val inner = line.substring(i + 1, end)
                            val s = sb.length
                            sb.append(" $inner ")
                            sb.setSpan(BackgroundColorSpan(Color.parseColor("#24FFFFFF")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            sb.setSpan(ForegroundColorSpan(Color.parseColor("#7DD3FC")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            sb.setSpan(TypefaceSpan("monospace"), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            i = end + 1
                        } else {
                            sb.append(line[i]); i++
                        }
                    }
                    // Inline math $...$
                    line[i] == '$' -> {
                        val end = line.indexOf('$', i + 1)
                        if (end > i + 1 && !line.substring(i + 1, end).contains("  ")) {
                            val inner = line.substring(i + 1, end).trim()
                            val s = sb.length
                            sb.append(inner)
                            sb.setSpan(ForegroundColorSpan(Color.parseColor("#BAE6FD")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            sb.setSpan(StyleSpan(Typeface.BOLD), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            i = end + 1
                        } else {
                            sb.append(line[i]); i++
                        }
                    }
                    else -> {
                        sb.append(line[i]); i++
                    }
                }
            }
        }
        return sb
    }

    /**
     * Auto-extracts Markdown Pipe Tables and Fenced Code Blocks from plain reply text
     * so even if the LLM puts tables or code directly in "reply", they render as native rich cards!
     */
    private fun extractAutoBlocksFromMarkdown(rawText: String, existingBlocks: JSONArray): Pair<String, JSONArray> {
        val outBlocks = JSONArray()
        for (i in 0 until existingBlocks.length()) {
            existingBlocks.optJSONObject(i)?.let { outBlocks.put(it) }
        }
        val lines = rawText.split("\n")
        val keptLines = mutableListOf<String>()
        var idx = 0
        while (idx < lines.size) {
            val l = lines[idx]
            val trimmed = l.trim()
            // 1. Fenced code block ```lang ... ```
            if (trimmed.startsWith("```")) {
                val lang = trimmed.removePrefix("```").trim().ifBlank { "CODE" }.uppercase(Locale.ENGLISH)
                val codeLines = mutableListOf<String>()
                idx++
                while (idx < lines.size && !lines[idx].trim().startsWith("```")) {
                    codeLines.add(lines[idx])
                    idx++
                }
                if (idx < lines.size) idx++ // skip closing ```
                val codeBody = codeLines.joinToString("\n").trimEnd()
                if (codeBody.isNotBlank()) {
                    outBlocks.put(JSONObject().apply {
                        put("type", "code")
                        put("lang", lang)
                        put("code", codeBody)
                    })
                }
                continue
            }
            // 2. Markdown pipe table
            if (trimmed.startsWith("|") && trimmed.endsWith("|") && idx + 1 < lines.size) {
                val nextT = lines[idx + 1].trim()
                if (nextT.startsWith("|") && nextT.contains("---")) {
                    val headers = trimmed.trim('|').split("|").map { it.trim() }
                    val rowsArr = JSONArray()
                    idx += 2
                    while (idx < lines.size) {
                        val rt = lines[idx].trim()
                        if (!rt.startsWith("|") || !rt.endsWith("|")) break
                        val cells = rt.trim('|').split("|").map { it.trim() }
                        val rowJson = JSONArray()
                        for (c in cells) rowJson.put(c)
                        rowsArr.put(rowJson)
                        idx++
                    }
                    if (headers.isNotEmpty() && rowsArr.length() > 0) {
                        val hJson = JSONArray()
                        for (h in headers) hJson.put(h)
                        outBlocks.put(JSONObject().apply {
                            put("type", "table")
                            put("title", "")
                            put("headers", hJson)
                            put("rows", rowsArr)
                        })
                    }
                    continue
                }
            }
            keptLines.add(l)
            idx++
        }
        return keptLines.joinToString("\n").trim() to outBlocks
    }

    // ================= MULTI-MODEL GROQ ROUTER & SYSTEM PROMPT =================

    private fun selectSmartGroqModelForTask(
        ep: NovaMusicEngine.AiEndpointConfig,
        userMessage: String,
        attachedTrack: NovaTrack?
    ): Pair<String, String> {
        val base = ep.baseUrl.lowercase(Locale.ENGLISH)
        val configured = ep.model.trim()
        if (!base.contains("groq.com")) {
            return (configured.ifBlank { "openai/gpt-oss-120b" }) to "Custom"
        }
        val low = userMessage.lowercase(Locale.ENGLISH)
        val isStudyMathScience = listOf(
            "math", "physics", "chemistry", "formula", "derive", "derivation", "numerical",
            "equation", "integral", "differentiation", "matrix", "vector", "theorem", "proof",
            "up board", "class 12", "ncert", "solve", "explain", "reaction", "mechanism", "table", "compare"
        ).any { low.contains(it) }
        val isComplex = userMessage.length > 120 || isStudyMathScience ||
            listOf("playlist", "recommend", "suggest", "similar", "mood", "vibe", "compare", "difference", "plan").any { low.contains(it) }

        return when {
            isStudyMathScience -> "openai/gpt-oss-120b" to "Deep Study"
            isComplex -> (configured.ifBlank { "openai/gpt-oss-120b" }) to "Pro Reasoning"
            attachedTrack != null -> "llama-3.3-70b-versatile" to "Music Brain"
            else -> "llama-3.1-8b-instant" to "Fast Instant"
        }
    }

    private fun buildRichNovaAiSystemPrompt(appCtx: Context, attachedTrack: NovaTrack?): String {
        val prefs = PrefsManager(appCtx)
        val userName = try { WidgetRefreshHelper.resolveFullUserName(appCtx, prefs) } catch (_: Throwable) { "Dost" }
        val plan = try { NovaPremiumSystem.getMusicPlan(appCtx) } catch (_: Throwable) { "free" }
        val planName = try { NovaPremiumSystem.getPlanDisplayName(plan) } catch (_: Throwable) { "Free" }
        val audioTag = try { NovaPremiumSystem.getAudioQualityShortTag(appCtx) } catch (_: Throwable) { "SD 96k" }

        val storyUsed = try { NovaPremiumSystem.getStoriesPostedToday(appCtx) } catch (_: Throwable) { 0 }
        val storyLimit = try { NovaPremiumSystem.getDailyStoryLimit(appCtx) } catch (_: Throwable) { 1 }
        val storyLeft = (storyLimit - storyUsed).coerceAtLeast(0)

        val dlLimit = try { NovaPremiumSystem.getWeeklyDownloadLimit(plan) } catch (_: Throwable) { 0 }
        val dlUsed = try { NovaPremiumSystem.getWeeklyDownloadsUsed(appCtx) } catch (_: Throwable) { 0 }
        val dlExact = when {
            dlLimit <= 0 -> "Locked (unlocks in Nova Lite+)"
            dlLimit == Int.MAX_VALUE -> "Unlimited (0 cap)"
            else -> "${(dlLimit - dlUsed).coerceAtLeast(0)} left this week ($dlUsed/$dlLimit used)"
        }

        val lp = try { NovaSpotifyTasteEngine.getLanguageProfile(appCtx) } catch (_: Throwable) { null }
        val playlists = try { NovaSpotifyTasteEngine.getUserPlaylists(appCtx) } catch (_: Throwable) { emptyList() }
        val plSummary = if (playlists.isEmpty()) "None yet" else playlists.take(8).joinToString(", ") { "${it.name} (${it.tracks.size} songs)" }
        val cur = NovaMusicEngine.currentTrack
        val recentStr = try {
            prefs.getRecentTracks().take(5).joinToString(" | ") { "${it.title} - ${it.artist}" }.ifBlank { "None" }
        } catch (_: Throwable) { "None" }

        return buildString {
            append("You are Nova AI — a smart, warm, friend-like AI assistant inside NovaPulse & NovaMusic.\n")
            append("Reply naturally in the user's language (Devanagari Hindi if asked in Hindi/Devanagari, Hinglish, or English). Be direct, witty, helpful, and NEVER robotic.\n\n")
            append("=== LIVE USER CONTEXT (EXACT FACTS — NEVER CONTRADICT OR GUESS!) ===\n")
            append("User Name: $userName\n")
            append("Active Plan: $planName ($audioTag, Lifetime)\n")
            append("Downloads Quota: $dlExact\n")
            append("Stories Quota TODAY (EXACT): Used=$storyUsed, DailyLimit=$storyLimit, RemainingLeft=$storyLeft\n")
            if (lp != null) append("Music Taste: Primary=${lp.primaryLanguage}, Mood=${NovaSpotifyTasteEngine.moodLabel(NovaSpotifyTasteEngine.getActiveMoodCode(appCtx))}\n")
            append("User Custom Playlists: $plSummary\n")
            append("Currently Playing Song: ${if (cur != null) "${cur.title} by ${cur.artist}" else "Nothing playing right now"}\n")
            if (attachedTrack != null) append("Attached Song In Chat: ${attachedTrack.title} by ${attachedTrack.artist}\n")
            append("Recent 5 Songs: $recentStr\n\n")
            append("=== CRITICAL RULES ===\n")
            append("1. NEVER say 'song is not available in our streaming catalog' or refer to Spotify/Apple/YouTube Music! The app searches the live catalog automatically whenever you put songs in \"songs\" or use PLAY_SONG / SHARE_SONG.\n")
            append("2. When user asks to PLAY a song (e.g. 'play kesariya', 'raat bhar chalao', 'tu hi yaar mera sunao'), put that song in \"songs\":[{\"title\":\"Exact Song\",\"artist\":\"Singer\"}] and set \"action\":\"PLAY_SONG\". The app plays it automatically in the background!\n")
            append("3. When user asks for song recommendations, return 3 to 5 mainstream hits in \"songs\" and set \"action\":\"RECOMMEND_SONGS\".\n")
            append("4. When user asks for share link/card, set \"action\":\"SHARE_SONG\", \"target\":\"song title\", and put ONE SHARE_SONG and ONE COPY_LINK button (never duplicates).\n")
            append("5. When user asks about plan/subscription/downloads/stories remaining, set \"action\":\"OPEN_PLANS\" and report exact numbers (the app auto-renders the rich Subscription Card!).\n")
            append("6. When user asks about their playlists, set \"action\":\"SHOW_PLAYLISTS\" (the app auto-renders the rich Playlists Card!).\n")
            append("7. ULTRA-RICH FORMATTING: For casual 1-line greetings ('hi', 'kaise ho'), keep reply short and clean with empty \"blocks\":[]. For explanations, comparisons, study notes, schedules, code, specs, tips, or structured answers, ALWAYS use rich native \"blocks\" + inline pills [[green:Active]] [[red:Important]] [[gold:Pro Tip]] [[blue:Verified]]!\n\n")
            append("=== AVAILABLE RICH BLOCKS IN \"blocks\":[...] ===\n")
            append("- Table: {\"type\":\"table\",\"title\":\"Plan Comparison\",\"pill\":\"green:Updated\",\"headers\":[\"Feature\",\"Basic\",\"Pro\"],\"rows\":[[\"AI Chat\",\"✓\",\"✓\"],[\"HD Audio\",\"-\",\"✓\"]]}\n")
            append("- Key-Value Specs: {\"type\":\"kv\",\"title\":\"Mission Control\",\"items\":[{\"k\":\"Status\",\"v\":\"ACTIVE\",\"pill\":\"green\"},{\"k\":\"Uptime\",\"v\":\"99.9%\"}]}\n")
            append("- Stat Grid (2-3 cols): {\"type\":\"stats\",\"items\":[{\"value\":\"98%\",\"label\":\"Accuracy\",\"tone\":\"blue\"},{\"value\":\"1.2s\",\"label\":\"Speed\",\"tone\":\"green\"}]}\n")
            append("- Feature Rows: {\"type\":\"rows\",\"title\":\"Modules\",\"items\":[{\"title\":\"Nova Music\",\"sub\":\"Streaming engine\",\"pill\":\"green:Active\"}]}\n")
            append("- Compare Cards: {\"type\":\"compare_cards\",\"items\":[{\"title\":\"FREE\",\"price\":\"₹0\",\"badge\":\"Basic\",\"sub\":\"Standard features\",\"highlight\":false},{\"title\":\"PRO\",\"price\":\"₹199\",\"badge\":\"Premium\",\"sub\":\"Advanced features\",\"highlight\":true}]}\n")
            append("- Styled Card: {\"type\":\"card\",\"style\":\"info|success|warning|crimson|verdict|quote|takeaway|accent|emerald|frost\",\"pill\":\"green:FINAL VERDICT\",\"title\":\"RECOMMENDED\",\"body\":\"Clear insight text\",\"footerLeft\":\"CONFIDENCE\",\"footerRight\":\"HIGH\"}\n")
            append("- Diff Card: {\"type\":\"diff\",\"before\":\"Old slow approach\",\"after\":\"Fast smooth solution\"}\n")
            append("- Expandable Section: {\"type\":\"expandable\",\"title\":\"Advanced Details\",\"body\":\"Extra technical notes...\"}\n")
            append("- Timeline: {\"type\":\"timeline\",\"title\":\"Steps\",\"steps\":[{\"title\":\"Step 1\",\"sub\":\"Detail\"}],\"statusPill\":\"green:Completed\"}\n")
            append("- Code / Terminal: {\"type\":\"code\",\"lang\":\"KOTLIN\",\"code\":\"val x = 10\"} or {\"type\":\"terminal\",\"code\":\"> Build succeeded\"}\n\n")
            append("=== STRICT JSON OUTPUT FORMAT ===\n")
            append("Return ONLY valid JSON with these exact keys:\n")
            append("{\"reply\":\"natural text with optional **bold**, LaTeX, or [[green:pills]]\",\"action\":\"NONE\",\"target\":\"\",\"buttons\":[],\"songs\":[],\"blocks\":[]}\n")
            append("Valid actions: NONE, RECOMMEND_SONGS, PLAY_SONG, ADD_QUEUE, SHARE_SONG, SHOW_PLAYLISTS, OPEN_PLAYLIST, OPEN_PLANS, OPEN_FRIENDS, OPEN_STORY.\n")
            append("Valid button types: VIEW_PLANS, SHARE_SONG, COPY_LINK, ADD_STORY, OPEN_PLAYLIST, OPEN_FRIENDS, EXPLAIN_MORE, SUMMARIZE.")
        }
    }

    private fun extractJsonObjectText(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("""<think>[\s\S]*?</think>""", RegexOption.IGNORE_CASE), "")
            .replace("```json", "")
            .replace("```", "")
            .trim()
        val s = cleaned.indexOf('{')
        val e = cleaned.lastIndexOf('}')
        return if (s >= 0 && e > s) cleaned.substring(s, e + 1) else cleaned
    }

    /**
     * Strict button deduplication by TYPE so [Share] + [Share Song] or [Copy Link] + [Copy Link] NEVER double up!
     */
    private fun normalizeButtons(rawButtons: List<NovaAiActionChip>): List<NovaAiActionChip> {
        val byType = LinkedHashMap<String, NovaAiActionChip>()
        for (b in rawButtons) {
            val typeKey = b.type.trim().uppercase(Locale.ENGLISH)
            if (typeKey.isBlank()) continue
            val existing = byType[typeKey]
            if (existing == null || (existing.target.isBlank() && b.target.isNotBlank())) {
                byType[typeKey] = b.copy(type = typeKey)
            }
        }
        return byType.values.take(4)
    }

    fun askAssistant(
        context: Context,
        userMessage: String,
        history: List<NovaAiChatTurn>,
        attachedTrack: NovaTrack? = null,
        onResult: (NovaAiAssistantReply) -> Unit
    ) {
        val appCtx = context.applicationContext
        val cleanMsg = userMessage.trim()
        if (cleanMsg.isBlank() && attachedTrack == null) {
            mainHandler.post { onResult(NovaAiAssistantReply("Kuch poochh bhai — gaane, share link, plan, ya padhai ka koi bhi topic!")) }
            return
        }

        val cfg = NovaMusicEngine.getActiveAiLyricsConfig(appCtx)
        val endpoints = NovaMusicEngine.getOrderedAiEndpointsForAssistant(cfg)
        if (!cfg.enabled || endpoints.isEmpty()) {
            mainHandler.post {
                onResult(
                    NovaAiAssistantReply(
                        replyText = "Nova AI abhi configured nahi hai. Admin panel me API key save kar de.",
                        errorMsg = "API not configured"
                    )
                )
            }
            return
        }

        aiExec.execute {
            val promptMsg = cleanMsg.ifBlank { "Is song ke baare me batao aur iske jaise 4 badhiya songs suggest karo." }
            val sysPrompt = buildRichNovaAiSystemPrompt(appCtx, attachedTrack)
            val messagesArr = JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", sysPrompt))
                for (turn in history.takeLast(10)) {
                    val r = if (turn.role.equals("assistant", true)) "assistant" else "user"
                    put(JSONObject().put("role", r).put("content", turn.text.take(460)))
                }
                val finalUserPrompt = if (attachedTrack != null) {
                    "[User Shared Song Card: \"${attachedTrack.title}\" by ${attachedTrack.artist}]\n$promptMsg"
                } else promptMsg
                put(JSONObject().put("role", "user").put("content", finalUserPrompt))
            }

            var rawContent: String? = null
            var usedModel = ""
            var usedRoute = ""
            var lastErr = "Nova AI abhi busy hai, ek second baad phir try kar."

            outer@ for (ep in endpoints) {
                val (routedModel, routeTag) = selectSmartGroqModelForTask(ep, promptMsg, attachedTrack)
                val modelsToTry = linkedSetOf(routedModel, ep.model.ifBlank { "openai/gpt-oss-120b" })
                for (m in modelsToTry) {
                    var conn: HttpURLConnection? = null
                    try {
                        val lowM = m.lowercase(Locale.ENGLISH)
                        val isReasoning = lowM.contains("gpt-oss") || lowM.contains("qwen3") || lowM.contains("deepseek")
                        val payload = JSONObject().apply {
                            put("model", m)
                            put("temperature", 0.4)
                            if (isReasoning) put("max_completion_tokens", 1600) else put("max_tokens", 1350)
                            if (lowM.contains("gpt-oss")) put("reasoning_effort", "low")
                            put("messages", messagesArr)
                        }
                        val endpointUrl = ep.baseUrl.trimEnd('/') + "/chat/completions"
                        conn = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = 9000
                            readTimeout = 22000
                            doOutput = true
                            setRequestProperty("Authorization", "Bearer ${ep.apiKey}")
                            setRequestProperty("Content-Type", "application/json")
                            setRequestProperty("Accept", "application/json")
                            setRequestProperty("User-Agent", "NovaPulse/16.0")
                        }
                        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
                        val code = conn.responseCode
                        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                        val body = if (stream != null) BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() } else ""

                        if (code in 200..299 && body.isNotBlank()) {
                            val msgObj = JSONObject(body).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                            val content = msgObj?.optString("content", "")?.trim().orEmpty()
                            if (content.isNotBlank()) {
                                rawContent = content
                                usedModel = m
                                usedRoute = routeTag
                                NovaMusicEngine.recordAssistantEndpointSuccess(appCtx, ep)
                                break@outer
                            }
                        } else if (code == 429 || code == 401 || code == 403 || code >= 500) {
                            NovaMusicEngine.recordAssistantEndpointFailure(appCtx, ep, code)
                            lastErr = if (code == 429) "Rate limit hit — switching backup key..." else "HTTP $code"
                            if (code == 401 || code == 403) break
                        }
                    } catch (t: Throwable) {
                        lastErr = t.message ?: "Network error"
                    } finally {
                        try { conn?.disconnect() } catch (_: Throwable) {}
                    }
                }
            }

            if (rawContent.isNullOrBlank()) {
                mainHandler.post { onResult(NovaAiAssistantReply(lastErr, errorMsg = lastErr)) }
                return@execute
            }

            var replyText = ""
            var action = "NONE"
            var target = ""
            val requestedSongs = mutableListOf<Pair<String, String>>()
            val parsedButtons = mutableListOf<NovaAiActionChip>()
            var parsedBlocks = JSONArray()

            try {
                val obj = JSONObject(extractJsonObjectText(rawContent))
                replyText = obj.optString("reply", "").trim()
                action = obj.optString("action", "NONE").trim().uppercase(Locale.ENGLISH)
                target = obj.optString("target", "").trim()
                val sArr = obj.optJSONArray("songs")
                if (sArr != null) {
                    for (i in 0 until sArr.length()) {
                        val so = sArr.optJSONObject(i) ?: continue
                        val st = so.optString("title", "").trim()
                        val sa = so.optString("artist", "").trim()
                        if (st.isNotBlank()) requestedSongs.add(st to sa)
                    }
                }
                val bArr = obj.optJSONArray("buttons")
                if (bArr != null) {
                    for (i in 0 until bArr.length()) {
                        val bo = bArr.optJSONObject(i) ?: continue
                        val bt = bo.optString("type", "").trim().uppercase(Locale.ENGLISH)
                        val bl = bo.optString("label", "").trim()
                        val btg = bo.optString("target", "").trim()
                        if (bt.isNotBlank() && bl.isNotBlank()) {
                            parsedButtons.add(NovaAiActionChip(bt, bl, btg))
                        }
                    }
                }
                val blkArr = obj.optJSONArray("blocks")
                if (blkArr != null) parsedBlocks = blkArr
            } catch (_: Throwable) {
                replyText = rawContent
                    .replace(Regex("""<think>[\s\S]*?</think>""", RegexOption.IGNORE_CASE), "")
                    .trim()
            }

            if (replyText.isBlank() && parsedBlocks.length() == 0) {
                replyText = "Done bhai! Neeche check kar."
            }

            val lowPrompt = promptMsg.lowercase(Locale.ENGLISH)
            val lowReply = replyText.lowercase(Locale.ENGLISH)

            val llmWronglyRefused = lowReply.contains("not available in our streaming catalog") ||
                lowReply.contains("streaming catalog mein available nahi") ||
                lowReply.contains("spotify, apple music")

            val asksShareLink = listOf("share link", "link share", "link de", "link do", "share kar", "song ka link", "iska link").any { lowPrompt.contains(it) }
            val asksPlanOrQuota = listOf("plan", "subscription", "limit", "story", "stories", "download", "upgrade", "premium", "ultra", "kitni bachi", "kitna bacha").any { lowPrompt.contains(it) }
            val asksPlaylists = listOf("playlist", "playlists", "my playlist", "meri playlist").any { lowPrompt.contains(it) }
            val asksExplicitPlay = listOf("play ", "chalao", "chala de", "chala do", "bajao", "baja de", "baja do", "sunao", "suna do").any { lowPrompt.contains(it) } ||
                lowPrompt.startsWith("play") || lowPrompt.endsWith(" play")
            val asksSongDirectly = asksExplicitPlay || listOf("song dena", "song de", "gaana de", "gaana suna").any { lowPrompt.contains(it) }

            val activeSongRef = attachedTrack ?: NovaMusicEngine.currentTrack

            // 1. Exact Quota Correction Guard + Auto Rich Subscription Card
            if (asksPlanOrQuota) {
                val sUsed = NovaPremiumSystem.getStoriesPostedToday(appCtx)
                val sLim = NovaPremiumSystem.getDailyStoryLimit(appCtx)
                val sLeft = (sLim - sUsed).coerceAtLeast(0)
                if (lowPrompt.contains("story") || lowPrompt.contains("stories")) {
                    val wrongCount = !replyText.contains("$sLeft") || (replyText.contains("$sLim/$sLim") && sLeft > 0)
                    if (wrongCount) {
                        val word = if (sLeft == 1) "story bachi hai" else "stories bachi hain"
                        replyText = "Aaj ke liye teri **$sLeft $word** ($sUsed/$sLim used — **${NovaPremiumSystem.getPlanDisplayName(NovaPremiumSystem.getMusicPlan(appCtx))}**)."
                    }
                }
                var hasSubBlock = false
                for (i in 0 until parsedBlocks.length()) {
                    if (parsedBlocks.optJSONObject(i)?.optString("type") == "subscription") hasSubBlock = true
                }
                if (!hasSubBlock) {
                    parsedBlocks.put(JSONObject().put("type", "subscription"))
                }
            }

            // 2. Auto Rich Playlists Card when asking about playlists
            if (asksPlaylists || action == "SHOW_PLAYLISTS") {
                action = "SHOW_PLAYLISTS"
                var hasPlBlock = false
                for (i in 0 until parsedBlocks.length()) {
                    if (parsedBlocks.optJSONObject(i)?.optString("type") == "playlists") hasPlBlock = true
                }
                if (!hasPlBlock) {
                    parsedBlocks.put(JSONObject().put("type", "playlists"))
                }
            }

            // 3. Verify & fetch real playable songs from live JioSaavn catalog
            val verifiedTracks = LinkedHashMap<String, NovaTrack>()
            if (requestedSongs.isNotEmpty()) {
                for ((st, sa) in requestedSongs.take(6)) {
                    val q = "$st $sa".trim()
                    val best = NovaMusicEngine.searchCatalogTrackSync(appCtx, q, verifiedTracks.keys)
                    if (best != null) verifiedTracks[best.id] = best
                }
            } else if ((action == "PLAY_SONG" || action == "ADD_QUEUE" || action == "SHARE_SONG") && target.isNotBlank()) {
                val best = NovaMusicEngine.searchCatalogTrackSync(appCtx, target, emptySet())
                if (best != null) verifiedTracks[best.id] = best
            } else if ((asksSongDirectly || llmWronglyRefused) && !asksShareLink) {
                val cleanedSongQ = promptMsg
                    .replace(Regex("""(?i)\b(song|gaana|gana|dena|de do|dedo|suna do|sunao|chalao|chala de|chala do|bajao|baja de|baja do|play|batao|bata|mujhe|yaar|bhai|mera|mere|ka|ki|ke|nam|naam|bg me|background me|ye|yeh)\b"""), " ")
                    .replace(Regex("""\s+"""), " ").trim()
                if (cleanedSongQ.length >= 2) {
                    val hits = NovaMusicEngine.searchCatalogTracksListSync(appCtx, cleanedSongQ, if (asksExplicitPlay) 1 else 4)
                    for (t in hits) verifiedTracks[t.id] = t
                    if (verifiedTracks.isNotEmpty() && llmWronglyRefused) {
                        replyText = if (asksExplicitPlay) {
                            "Chala diya bhai — **${verifiedTracks.values.first().title}** ab background me play ho raha hai!"
                        } else {
                            "Ye le bhai, **$cleanedSongQ** mil gaya — neeche se seedha play ya share kar le!"
                        }
                    }
                } else if (activeSongRef != null && (asksExplicitPlay || llmWronglyRefused)) {
                    verifiedTracks[activeSongRef.id] = activeSongRef
                    if (llmWronglyRefused) {
                        replyText = "Abhi **${activeSongRef.title}** (${activeSongRef.artist}) active hai — neeche se play ya share kar le!"
                    }
                }
            }

            // Force PLAY_SONG action if user explicitly asked to play a song and we found one!
            if (asksExplicitPlay && verifiedTracks.isNotEmpty() && !asksShareLink) {
                action = "PLAY_SONG"
            }

            // 4. Share Song / Share Link Smart Buttons (single deduplicated pair!)
            if (asksShareLink || action == "SHARE_SONG") {
                val shareTargetTrack = verifiedTracks.values.firstOrNull() ?: activeSongRef
                if (shareTargetTrack != null) {
                    if (verifiedTracks.isEmpty()) verifiedTracks[shareTargetTrack.id] = shareTargetTrack
                    if (llmWronglyRefused) {
                        replyText = "Ye le **${shareTargetTrack.title}** ka share option — neeche **Share** ya **Copy Link** daba de!"
                    }
                    parsedButtons.add(0, NovaAiActionChip("SHARE_SONG", "Share Song", shareTargetTrack.title))
                    parsedButtons.add(1, NovaAiActionChip("COPY_LINK", "Copy Link", shareTargetTrack.title))
                } else if (llmWronglyRefused) {
                    replyText = "Abhi koi song play ya attach nahi hai bhai — jis song ka link chahiye uska naam likh de, turant bana dunga!"
                }
            }

            if (action == "OPEN_FRIENDS") parsedButtons.add(NovaAiActionChip("OPEN_FRIENDS", "Open Friend Zone"))
            if (action == "OPEN_STORY") parsedButtons.add(NovaAiActionChip("ADD_STORY", "Add Story", target))
            if (action == "OPEN_PLAYLIST" && target.isNotBlank()) {
                parsedButtons.add(NovaAiActionChip("OPEN_PLAYLIST", "Open $target", target))
            }

            // If Subscription card is shown, remove redundant VIEW_PLANS chip outside the card
            val hasSubCard = (0 until parsedBlocks.length()).any { parsedBlocks.optJSONObject(it)?.optString("type") == "subscription" }
            val filteredButtons = if (hasSubCard) parsedButtons.filter { it.type != "VIEW_PLANS" } else parsedButtons

            // Auto-extract markdown tables / fenced code blocks from replyText
            val (cleanReplyText, finalBlocks) = extractAutoBlocksFromMarkdown(replyText, parsedBlocks)

            val finalReply = NovaAiAssistantReply(
                replyText = cleanReplyText,
                action = action,
                actionTarget = target,
                buttons = normalizeButtons(filteredButtons),
                songs = verifiedTracks.values.toList(),
                richBlocksJson = finalBlocks.toString(),
                modelUsed = usedModel,
                routeReason = usedRoute
            )
            mainHandler.post { onResult(finalReply) }
        }
    }

    // ================= STRICT PER-ID LOCAL PERSISTENCE =================

    private fun trackToJson(t: NovaTrack): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("title", t.title)
        put("artist", t.artist)
        put("streamUrl", t.streamUrl)
        put("artworkUrl", t.artworkUrl ?: "")
    }

    private fun jsonToTrack(o: JSONObject?): NovaTrack? {
        if (o == null) return null
        val sid = o.optString("id", "").trim()
        val title = o.optString("title", "").trim()
        if (sid.isBlank() || title.isBlank()) return null
        return NovaTrack(
            id = sid,
            title = title,
            artist = o.optString("artist", ""),
            streamUrl = o.optString("streamUrl", ""),
            artworkUrl = o.optString("artworkUrl", "").takeIf { it.isNotBlank() },
            isLocal = false
        )
    }

    private fun loadChatHistory(ctx: Context): MutableList<NovaAiUiMessage> {
        val out = mutableListOf<NovaAiUiMessage>()
        try {
            val sp = ctx.applicationContext.getSharedPreferences(NOVA_AI_CHAT_PREFS, Context.MODE_PRIVATE)
            val key = chatStorageKeyForActiveAccount(ctx)
            val raw = sp.getString(key, "[]") ?: "[]"
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val songs = mutableListOf<NovaTrack>()
                val sArr = o.optJSONArray("songs")
                if (sArr != null) {
                    for (j in 0 until sArr.length()) {
                        jsonToTrack(sArr.optJSONObject(j))?.let { songs.add(it) }
                    }
                }
                val btns = mutableListOf<NovaAiActionChip>()
                val bArr = o.optJSONArray("buttons")
                if (bArr != null) {
                    for (j in 0 until bArr.length()) {
                        val bo = bArr.optJSONObject(j) ?: continue
                        val bt = bo.optString("type", "")
                        val bl = bo.optString("label", "")
                        if (bt.isNotBlank() && bl.isNotBlank()) {
                            btns.add(NovaAiActionChip(bt, bl, bo.optString("target", "")))
                        }
                    }
                }
                out.add(
                    NovaAiUiMessage(
                        isUser = o.optBoolean("isUser", false),
                        text = o.optString("text", ""),
                        attachedSong = jsonToTrack(o.optJSONObject("attachedSong")),
                        songs = songs,
                        buttons = normalizeButtons(btns),
                        richBlocksJson = o.optString("richBlocksJson", "[]"),
                        action = o.optString("action", "NONE"),
                        actionTarget = o.optString("actionTarget", "")
                    )
                )
            }
        } catch (_: Throwable) {}
        return out
    }

    private fun saveChatHistory(ctx: Context, list: List<NovaAiUiMessage>) {
        val trimmed = list.takeLast(36)
        val app = ctx.applicationContext
        val key = chatStorageKeyForActiveAccount(app)
        aiExec.execute {
            try {
                val arr = JSONArray()
                for (m in trimmed) {
                    val sArr = JSONArray()
                    for (t in m.songs.take(6)) sArr.put(trackToJson(t))
                    val bArr = JSONArray()
                    for (b in normalizeButtons(m.buttons)) {
                        bArr.put(JSONObject().apply {
                            put("type", b.type); put("label", b.label); put("target", b.target)
                        })
                    }
                    arr.put(JSONObject().apply {
                        put("isUser", m.isUser)
                        put("text", m.text)
                        if (m.attachedSong != null) put("attachedSong", trackToJson(m.attachedSong))
                        put("songs", sArr)
                        put("buttons", bArr)
                        put("richBlocksJson", m.richBlocksJson)
                        put("action", m.action)
                        put("actionTarget", m.actionTarget)
                    })
                }
                app.getSharedPreferences(NOVA_AI_CHAT_PREFS, Context.MODE_PRIVATE)
                    .edit().putString(key, arr.toString()).apply()
            } catch (_: Throwable) {}
        }
    }

    // ================= FLOATING GLASS FULL-SCREEN NOVA AI CHAT STUDIO =================

    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    fun openNovaAiChatSheet(
        activity: Activity,
        initialTrack: NovaTrack? = null,
        onPlaySong: (NovaTrack) -> Unit = { NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, it) },
        onOpenPlaylist: ((NovaSpotifyTasteEngine.UserPlaylist) -> Unit)? = null
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        fun springTap(v: View, down: Float = 0.92f) {
            v.setOnTouchListener { t, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        t.animate().cancel()
                        t.animate().scaleX(down).scaleY(down).setDuration(68L).setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        t.animate().cancel()
                        t.animate().scaleX(1f).scaleY(1f).setDuration(165L).setInterpolator(OvershootInterpolator(1.6f)).start()
                    }
                }
                false
            }
        }

        fun makeBadgePill(label: String, tone: String): TextView {
            val (bg, stroke, fg) = resolvePillColors(tone)
            return TextView(activity).apply {
                text = label
                setTextColor(fg)
                textSize = 10.2f
                setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(bg)
                    setStroke(dp(1), stroke)
                }
                setPadding(dp(9), dp(3), dp(9), dp(3))
            }
        }

        fun parseToneAndLabel(raw: String, fallbackTone: String = "green"): Pair<String, String> {
            val idx = raw.indexOf(':')
            return if (idx > 0) raw.substring(0, idx).trim() to raw.substring(idx + 1).trim()
            else fallbackTone to raw.trim()
        }

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        var attachedSong: NovaTrack? = initialTrack
        val messages = loadChatHistory(activity)
        if (messages.isEmpty()) {
            messages.add(
                NovaAiUiMessage(
                    isUser = false,
                    text = "Hey! Main **Nova AI** hoon. Mujhse songs play karwa, share links mangwa, apna plan/playlists dekh, ya padhai ke formulas & comparisons poochh le."
                )
            )
        }

        // Live Play/Pause button registry synced with NovaMusicEngine!
        data class PlayBtnBinding(val trackId: String, val bgView: FrameLayout, val iconView: ImageView)
        val livePlayBindings = mutableListOf<PlayBtnBinding>()

        fun syncAllSongPlayButtons() {
            val curId = NovaMusicEngine.currentTrack?.id
            val playing = NovaMusicEngine.isPlaying
            for (b in livePlayBindings) {
                val isActivePlaying = (curId != null && curId == b.trackId && playing)
                val isActivePaused = (curId != null && curId == b.trackId && !playing)
                b.iconView.setImageDrawable(AiGlyph(if (isActivePlaying) "pause" else "play", Color.parseColor("#080A10")))
                b.bgView.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (isActivePlaying) Color.parseColor("#22C55E") else Color.parseColor("#1ED760"))
                    if (isActivePlaying || isActivePaused) {
                        setStroke(dp(2), Color.parseColor("#88FFFFFF"))
                    }
                }
            }
        }

        val musicStateListener: (NovaTrack?, Boolean) -> Unit = { _, _ ->
            mainHandler.post {
                if (dlg.isShowing) syncAllSongPlayButtons()
            }
        }
        NovaMusicEngine.addListener(musicStateListener)

        // Root FrameLayout so floating glass footer overlays smoothly with ZERO solid bar behind it!
        val rootFrame = FrameLayout(activity).apply {
            setBackgroundColor(Color.parseColor("#07090F"))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        val mainCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }

        // 1. SLEEK GLASS HEADER with Back + Emblem + Title/Status + 3-Dot Overflow Menu (⋮)
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#F0101420"), Color.parseColor("#D80B0E17"))
            ).apply {
                setStroke(dp(1), Color.parseColor("#22FFFFFF"))
            }
            setPadding(dp(12), dp(11), dp(12), dp(11))
        }
        val btnBack = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#18FFFFFF"))
                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                setImageDrawable(AiGlyph("back", Color.WHITE))
            })
            setOnClickListener { dlg.dismiss() }
        }
        springTap(btnBack, 0.88f)

        val ivEmblem = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
            setImageDrawable(createNovaAiEmblemDrawable())
        }
        val titleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(TextView(activity).apply {
            text = "Nova AI"
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
        })
        titleRow.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginStart = dp(7) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1ED760"))
            }
        })
        val defaultSubText = "Online • Songs, Plans & Rich Study"
        val tvHeaderSub = TextView(activity).apply {
            text = defaultSubText
            setTextColor(Color.parseColor("#9DA3B4"))
            textSize = 11.2f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        titleCol.addView(titleRow)
        titleCol.addView(tvHeaderSub)

        // 3-Dot Overflow Menu Button (replaces standalone Delete button -> holds New Chat + Delete Chat!)
        val btnMenu = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#16FFFFFF"))
                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                setImageDrawable(AiGlyph("dots", Color.WHITE))
            })
        }
        springTap(btnMenu, 0.88f)

        header.addView(btnBack)
        header.addView(ivEmblem)
        header.addView(titleCol)
        header.addView(btnMenu)
        mainCol.addView(header)

        // 2. MESSAGES SCROLL AREA (extra bottom padding so messages float cleanly above glass pill composer)
        val msgScroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val msgCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(104))
        }
        msgScroll.addView(msgCol)
        mainCol.addView(msgScroll)
        rootFrame.addView(mainCol)

        // 3. FLOATING ROUNDED GLASS FOOTER (NO solid wall behind it — pure translucent glass pill!)
        val floatingBottomWrap = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(dp(12), dp(4), dp(12), dp(12))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        }

        val attachedPreviewHost = FrameLayout(activity).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            }
        }
        floatingBottomWrap.addView(attachedPreviewHost)

        // Pure Rounded Glass Pill Composer
        val composerPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#E0151B2A"), Color.parseColor("#D60E121E"))
            ).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), Color.parseColor("#3AD4AF37"))
            }
            elevation = dp(10).toFloat()
            setPadding(dp(16), dp(6), dp(6), dp(6))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        val etPrompt = EditText(activity).apply {
            hint = "Message Nova AI..."
            setHintTextColor(Color.parseColor("#8892A8"))
            setTextColor(Color.WHITE)
            textSize = 14.5f
            maxLines = 4
            background = null
            setPadding(dp(2), dp(9), dp(8), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        // Upgraded Modern Glowing Golden Send Button
        val btnSend = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FDE68A"), Color.parseColor("#D4AF37"))
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(1), Color.parseColor("#66FFFFFF"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER).apply {
                    marginStart = dp(1)
                    bottomMargin = dp(1)
                }
                setImageDrawable(AiGlyph("send_modern", Color.parseColor("#0A0C12")))
            })
        }
        springTap(btnSend, 0.86f)

        composerPill.addView(etPrompt)
        composerPill.addView(btnSend)
        floatingBottomWrap.addView(composerPill)
        rootFrame.addView(floatingBottomWrap)

        // Floating 3-Dot Overflow Menu Card (anchored top-right inside rootFrame)
        val menuBackdrop = FrameLayout(activity).apply {
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#55000000"))
            isClickable = true
            isFocusable = true
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val menuCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#F4131826"))
                setStroke(dp(1), Color.parseColor("#38D4AF37"))
            }
            elevation = dp(12).toFloat()
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = FrameLayout.LayoutParams(dp(188), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
                topMargin = dp(58)
                marginEnd = dp(12)
            }
        }
        menuBackdrop.addView(menuCard)
        rootFrame.addView(menuBackdrop)

        fun closeOverflowMenu() {
            menuBackdrop.animate().cancel()
            menuBackdrop.visibility = View.GONE
            menuBackdrop.isClickable = false
            menuBackdrop.isFocusable = false
        }

        // IME Insets: lifts floating glass composer cleanly above keyboard!
        ViewCompat.setOnApplyWindowInsetsListener(rootFrame) { _, insets ->
            val sysTop = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            val effectiveBottom = maxOf(imeBottom, navBottom)
            header.setPadding(dp(12), dp(10) + sysTop, dp(12), dp(10))
            (menuCard.layoutParams as FrameLayout.LayoutParams).topMargin = dp(56) + sysTop
            floatingBottomWrap.setPadding(dp(12), dp(4), dp(12), dp(12) + effectiveBottom)
            msgCol.setPadding(dp(12), dp(12), dp(12), dp(104) + effectiveBottom)
            if (imeBottom > 0) {
                msgScroll.post { msgScroll.fullScroll(View.FOCUS_DOWN) }
            }
            insets
        }

        // ================= SONG CARDS (SINGLE + RECOMMENDED MULTI-SONG CARD) =================

        fun buildSongRowCard(
            track: NovaTrack,
            indexNum: Int? = null,
            showShareArrow: Boolean = true,
            darkElevated: Boolean = true
        ): LinearLayout {
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(15).toFloat()
                    setColor(if (darkElevated) Color.parseColor("#161B29") else Color.parseColor("#111521"))
                    setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                }
                setPadding(dp(9), dp(8), dp(9), dp(8))
            }

            if (indexNum != null && track.artworkUrl.isNullOrBlank()) {
                card.addView(TextView(activity).apply {
                    text = "$indexNum"
                    setTextColor(Color.parseColor("#F5D67B"))
                    textSize = 13f
                    setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(Color.parseColor("#22D4AF37"))
                        setStroke(dp(1), Color.parseColor("#44D4AF37"))
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
                })
            } else {
                val artWrap = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(10) }
                }
                val ivArt = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    clipToOutline = true
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, dp(10).toFloat())
                        }
                    }
                    setBackgroundColor(Color.parseColor("#1F2638"))
                }
                if (!track.artworkUrl.isNullOrBlank()) {
                    try { Glide.with(activity).load(track.artworkUrl).centerCrop().into(ivArt) } catch (_: Throwable) {}
                }
                artWrap.addView(ivArt)
                if (indexNum != null) {
                    artWrap.addView(TextView(activity).apply {
                        text = "$indexNum"
                        setTextColor(Color.parseColor("#F5D67B"))
                        textSize = 9.2f
                        setTypeface(null, Typeface.BOLD)
                        gravity = Gravity.CENTER
                        background = GradientDrawable().apply {
                            cornerRadius = dp(6).toFloat()
                            setColor(Color.parseColor("#CC0A0D14"))
                        }
                        setPadding(dp(4), dp(1), dp(4), dp(1))
                        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                            topMargin = dp(2); marginStart = dp(2)
                        }
                    })
                }
                card.addView(artWrap)
            }

            val info = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }
            info.addView(TextView(activity).apply {
                text = track.title
                setTextColor(Color.WHITE)
                textSize = 13.5f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            info.addView(TextView(activity).apply {
                text = track.artist.ifBlank { "NovaMusic" }
                setTextColor(Color.parseColor("#9DA3B4"))
                textSize = 11.2f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            card.addView(info)

            val isNowPlaying = (NovaMusicEngine.currentTrack?.id == track.id && NovaMusicEngine.isPlaying)
            val ivPlayIcon = ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                setImageDrawable(AiGlyph(if (isNowPlaying) "pause" else "play", Color.parseColor("#080A10")))
            }
            val btnPlay = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                    if (showShareArrow) marginEnd = dp(6)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#1ED760"))
                    if (isNowPlaying) setStroke(dp(2), Color.parseColor("#88FFFFFF"))
                }
                addView(ivPlayIcon)
                setOnClickListener {
                    if (NovaMusicEngine.currentTrack?.id == track.id) {
                        NovaMusicEngine.togglePlayPause(activity)
                    } else {
                        onPlaySong(track)
                        // Instant optimistic visual feedback -> flips to Pause right away!
                        ivPlayIcon.setImageDrawable(AiGlyph("pause", Color.parseColor("#080A10")))
                    }
                }
            }
            livePlayBindings.add(PlayBtnBinding(track.id, btnPlay, ivPlayIcon))
            springTap(btnPlay, 0.88f)
            card.addView(btnPlay)

            if (showShareArrow) {
                val btnShare = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#242A3A"))
                        setStroke(dp(1), Color.parseColor("#38D4AF37"))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                        setImageDrawable(AiGlyph("share_arrow", Color.parseColor("#F5D67B")))
                    })
                    setOnClickListener {
                        NovaLiveHub.openQuickSongShareSheet(activity, track, onPlaySong, onOpenPlaylist)
                    }
                }
                springTap(btnShare, 0.88f)
                card.addView(btnShare)
            }

            card.setOnClickListener {
                if (NovaMusicEngine.currentTrack?.id == track.id) {
                    NovaMusicEngine.togglePlayPause(activity)
                } else {
                    onPlaySong(track)
                    ivPlayIcon.setImageDrawable(AiGlyph("pause", Color.parseColor("#080A10")))
                }
            }
            return card
        }

        fun buildRecommendedSongsCard(songs: List<NovaTrack>): LinearLayout {
            val outer = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(Color.parseColor("#0D111C"))
                    setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                }
                setPadding(dp(12), dp(12), dp(12), dp(12))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(10)
                }
            }
            val head = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(10)
                }
            }
            head.addView(TextView(activity).apply {
                text = "Recommended Songs"
                setTextColor(Color.WHITE)
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            head.addView(makeBadgePill("${songs.size} Tracks", "green"))
            outer.addView(head)

            songs.forEachIndexed { idx, t ->
                val row = buildSongRowCard(t, indexNum = idx + 1, showShareArrow = true, darkElevated = true).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(7)
                    }
                }
                outer.addView(row)
            }

            // Single full-width premium outline Copy All Songs button
            val copyAllBtn = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(13).toFloat()
                    setColor(Color.parseColor("#182032"))
                    setStroke(dp(1), Color.parseColor("#32FFFFFF"))
                }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(3)
                }
                addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(7) }
                    setImageDrawable(AiGlyph("copy", Color.parseColor("#E2E8F0")))
                })
                addView(TextView(activity).apply {
                    text = "Copy All Songs"
                    setTextColor(Color.parseColor("#F1F5F9"))
                    textSize = 12.2f
                    setTypeface(null, Typeface.BOLD)
                })
                setOnClickListener {
                    val txt = songs.mapIndexed { i, tr -> "${i + 1}. ${tr.title} — ${tr.artist}" }.joinToString("\n")
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("NovaMusic Songs", txt))
                    Toast.makeText(activity, "Copied ${songs.size} songs!", Toast.LENGTH_SHORT).show()
                }
            }
            springTap(copyAllBtn, 0.95f)
            outer.addView(copyAllBtn)
            return outer
        }

        // ================= DEDICATED SUBSCRIPTION & PLAYLIST CARDS =================

        fun buildSubscriptionCard(): LinearLayout {
            val plan = NovaPremiumSystem.getMusicPlan(activity)
            val planName = NovaPremiumSystem.getPlanDisplayName(plan).uppercase(Locale.ENGLISH)
            val audioTag = NovaPremiumSystem.getAudioQualityShortTag(activity).uppercase(Locale.ENGLISH)
            val planAccent = NovaPremiumSystem.getPlanAccentColor(plan)

            val dlLimit = NovaPremiumSystem.getWeeklyDownloadLimit(plan)
            val dlUsed = NovaPremiumSystem.getWeeklyDownloadsUsed(activity)
            val dlMain = when {
                dlLimit <= 0 -> "Locked"
                dlLimit == Int.MAX_VALUE -> "Unlimited"
                else -> "${(dlLimit - dlUsed).coerceAtLeast(0)} / $dlLimit"
            }
            val dlSub = when {
                dlLimit <= 0 -> "Upgrade to unlock"
                dlLimit == Int.MAX_VALUE -> "No download cap"
                else -> "Weekly remaining"
            }

            val sUsed = NovaPremiumSystem.getStoriesPostedToday(activity)
            val sLim = NovaPremiumSystem.getDailyStoryLimit(activity)
            val sLeft = (sLim - sUsed).coerceAtLeast(0)

            val outer = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(Color.parseColor("#0D111C"))
                    setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                }
                setPadding(dp(13), dp(13), dp(13), dp(13))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(10)
                }
            }
            val head = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(10)
                }
            }
            head.addView(TextView(activity).apply {
                text = "Your Subscription"
                setTextColor(Color.WHITE); textSize = 14.5f; setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            head.addView(makeBadgePill("Active", "green"))
            outer.addView(head)

            // Highlighted Inner Plan Hero Box
            val planHero = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#182034"), Color.parseColor("#121725"))
                ).apply {
                    cornerRadius = dp(15).toFloat()
                    setStroke(dp(1), Color.parseColor("#38D4AF37"))
                }
                setPadding(dp(14), dp(13), dp(14), dp(13))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(10)
                }
            }
            val planLeft = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            planLeft.addView(TextView(activity).apply {
                text = "CURRENT PLAN"
                setTextColor(Color.parseColor("#8D99AE")); textSize = 9.6f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
            })
            planLeft.addView(TextView(activity).apply {
                text = planName
                setTextColor(if (plan == NovaPremiumSystem.TIER_FREE) Color.WHITE else planAccent)
                textSize = 19f; setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(3), 0, dp(2))
            })
            planLeft.addView(TextView(activity).apply {
                text = if (plan == NovaPremiumSystem.TIER_FREE) "Standard Free Tier" else "Lifetime Membership"
                setTextColor(Color.parseColor("#9DA3B4")); textSize = 11.5f
                setPadding(0, 0, 0, dp(7))
            })
            planLeft.addView(makeBadgePill(audioTag, "green").apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            planHero.addView(planLeft)
            planHero.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginStart = dp(10) }
                setImageDrawable(AiGlyph("crown", Color.parseColor("#F5D67B")))
            })
            outer.addView(planHero)

            // 2-Column Mini Quota Cards
            fun makeQuotaCard(icon: String, title: String, value: String, sub: String): LinearLayout {
                return LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(Color.parseColor("#131826"))
                        setStroke(dp(1), Color.parseColor("#20FFFFFF"))
                    }
                    setPadding(dp(12), dp(11), dp(12), dp(11))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { bottomMargin = dp(6) }
                        setImageDrawable(AiGlyph(icon, Color.parseColor("#F5D67B")))
                    })
                    addView(TextView(activity).apply {
                        text = title; setTextColor(Color.parseColor("#9DA3B4")); textSize = 11.2f
                    })
                    addView(TextView(activity).apply {
                        text = value; setTextColor(Color.WHITE); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
                        setPadding(0, dp(3), 0, dp(2))
                    })
                    addView(TextView(activity).apply {
                        text = sub; setTextColor(Color.parseColor("#7E879A")); textSize = 10.2f
                    })
                }
            }
            val quotaRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(11)
                }
            }
            quotaRow.addView(makeQuotaCard("download", "Downloads", dlMain, dlSub).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
            })
            quotaRow.addView(makeQuotaCard("book", "Stories Today", "$sUsed / $sLim", "$sLeft remaining"))
            outer.addView(quotaRow)

            // Bottom 2 Equal Action Buttons: [View Plans] | [Copy Details]
            val btnRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val btnPlans = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#F59E0B"), Color.parseColor("#D97706"))
                ).apply { cornerRadius = dp(18).toFloat() }
                setPadding(dp(10), dp(10), dp(10), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(6) }
                    setImageDrawable(AiGlyph("crown", Color.WHITE))
                })
                addView(TextView(activity).apply {
                    text = "View Plans"; setTextColor(Color.WHITE); textSize = 12.2f; setTypeface(null, Typeface.BOLD)
                })
                setOnClickListener { NovaPremiumSystem.openPremiumPlansDialog(activity) }
            }
            val btnCopyDet = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(Color.parseColor("#161C2B"))
                    setStroke(dp(1), Color.parseColor("#32FFFFFF"))
                }
                setPadding(dp(10), dp(10), dp(10), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginEnd = dp(6) }
                    setImageDrawable(AiGlyph("copy", Color.parseColor("#E2E8F0")))
                })
                addView(TextView(activity).apply {
                    text = "Copy Details"; setTextColor(Color.parseColor("#E2E8F0")); textSize = 12.2f; setTypeface(null, Typeface.BOLD)
                })
                setOnClickListener {
                    val summary = "Plan: $planName ($audioTag)\nDownloads: $dlMain ($dlSub)\nStories Today: $sUsed/$sLim ($sLeft remaining)"
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("NovaPulse Plan", summary))
                    Toast.makeText(activity, "Plan details copied!", Toast.LENGTH_SHORT).show()
                }
            }
            springTap(btnPlans, 0.94f)
            springTap(btnCopyDet, 0.94f)
            btnRow.addView(btnPlans)
            btnRow.addView(btnCopyDet)
            outer.addView(btnRow)
            return outer
        }

        fun openQuickCreatePlaylistDialog(onCreated: () -> Unit) {
            val cDlg = Dialog(activity)
            cDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val box = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(20).toFloat()
                    setColor(Color.parseColor("#121622"))
                    setStroke(dp(1), Color.parseColor("#44D4AF37"))
                }
                setPadding(dp(18), dp(18), dp(18), dp(16))
            }
            box.addView(TextView(activity).apply {
                text = "Create New Playlist"
                setTextColor(Color.WHITE); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
            })
            val etName = EditText(activity).apply {
                hint = "Playlist name (e.g. Late Night Vibes)"
                setHintTextColor(Color.parseColor("#7D869B"))
                setTextColor(Color.WHITE); textSize = 14f
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#1A2030"))
                    setStroke(dp(1), Color.parseColor("#2EFFFFFF"))
                }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(12); bottomMargin = dp(14)
                }
            }
            box.addView(etName)
            val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            val bCancel = TextView(activity).apply {
                text = "Cancel"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#1EFFFFFF"))
                }
                setPadding(0, dp(10), 0, dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                setOnClickListener { cDlg.dismiss() }
            }
            val bCreate = TextView(activity).apply {
                text = "Create"; gravity = Gravity.CENTER; setTextColor(Color.parseColor("#080A10")); textSize = 13f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#F5D67B"))
                }
                setPadding(0, dp(10), 0, dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    val nm = etName.text.toString().trim()
                    if (nm.isBlank()) {
                        Toast.makeText(activity, "Playlist name likh bhai!", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    NovaSpotifyTasteEngine.createUserPlaylist(activity, nm)
                    Toast.makeText(activity, "Created \"$nm\"!", Toast.LENGTH_SHORT).show()
                    cDlg.dismiss()
                    onCreated()
                }
            }
            row.addView(bCancel); row.addView(bCreate)
            box.addView(row)
            cDlg.setContentView(box)
            cDlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setLayout((activity.resources.displayMetrics.widthPixels * 0.88f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            cDlg.show()
        }

        fun buildPlaylistsCard(onRefreshNeeded: () -> Unit): LinearLayout {
            val pls = NovaSpotifyTasteEngine.getUserPlaylists(activity)
            val outer = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(Color.parseColor("#0D111C"))
                    setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                }
                setPadding(dp(13), dp(13), dp(13), dp(13))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(10)
                }
            }
            val head = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(10)
                }
            }
            head.addView(TextView(activity).apply {
                text = "Your Playlists"
                setTextColor(Color.WHITE); textSize = 14.5f; setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            head.addView(makeBadgePill("${pls.size} Total", "blue"))
            outer.addView(head)

            if (pls.isEmpty()) {
                outer.addView(TextView(activity).apply {
                    text = "Abhi koi custom playlist nahi bani hai — neeche se turant bana le!"
                    setTextColor(Color.parseColor("#9DA3B4")); textSize = 12.2f
                    setPadding(dp(4), dp(4), dp(4), dp(10))
                })
            } else {
                for (pl in pls.take(6)) {
                    val pCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(15).toFloat()
                            setColor(Color.parseColor("#141928"))
                            setStroke(dp(1), Color.parseColor("#22FFFFFF"))
                        }
                        setPadding(dp(12), dp(12), dp(12), dp(12))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = dp(9)
                        }
                    }
                    val topRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    }
                    topRow.addView(FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(10) }
                        background = GradientDrawable().apply {
                            cornerRadius = dp(11).toFloat(); setColor(Color.parseColor("#2238BDF8"))
                        }
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                            setImageDrawable(AiGlyph("music", Color.parseColor("#BAE6FD")))
                        })
                    })
                    val mid = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                    }
                    mid.addView(TextView(activity).apply {
                        text = pl.name; setTextColor(Color.WHITE); textSize = 14.2f; setTypeface(null, Typeface.BOLD)
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    })
                    mid.addView(TextView(activity).apply {
                        text = "Personal Playlist"; setTextColor(Color.parseColor("#8D99AE")); textSize = 11f
                    })
                    topRow.addView(mid)
                    topRow.addView(makeBadgePill("${pl.tracks.size} Songs", "blue"))
                    pCard.addView(topRow)

                    pCard.addView(View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                            topMargin = dp(10); bottomMargin = dp(8)
                        }
                        setBackgroundColor(Color.parseColor("#18FFFFFF"))
                    })

                    val meta = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = dp(10)
                        }
                    }
                    meta.addView(TextView(activity).apply {
                        text = "Playlist Collection"; setTextColor(Color.parseColor("#7E879A")); textSize = 10.8f
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    meta.addView(TextView(activity).apply {
                        text = if (pl.tracks.isEmpty()) "Empty playlist" else "Ready to play"
                        setTextColor(Color.parseColor("#7DD3FC")); textSize = 10.8f; setTypeface(null, Typeface.BOLD)
                    })
                    pCard.addView(meta)

                    val bRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                    val bView = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                        background = GradientDrawable(
                            GradientDrawable.Orientation.LEFT_RIGHT,
                            intArrayOf(Color.parseColor("#F59E0B"), Color.parseColor("#D97706"))
                        ).apply { cornerRadius = dp(16).toFloat() }
                        setPadding(dp(10), dp(9), dp(10), dp(9))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                        addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(6) }
                            setImageDrawable(AiGlyph("playlist", Color.WHITE))
                        })
                        addView(TextView(activity).apply {
                            text = "View Playlist"; setTextColor(Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD)
                        })
                        setOnClickListener {
                            if (onOpenPlaylist != null) { dlg.dismiss(); onOpenPlaylist(pl) }
                            else Toast.makeText(activity, "Open Library -> ${pl.name}", Toast.LENGTH_SHORT).show()
                        }
                    }
                    val bCopy = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                        background = GradientDrawable().apply {
                            cornerRadius = dp(16).toFloat()
                            setColor(Color.parseColor("#1B2133"))
                            setStroke(dp(1), Color.parseColor("#2EFFFFFF"))
                        }
                        setPadding(dp(10), dp(9), dp(10), dp(9))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginEnd = dp(6) }
                            setImageDrawable(AiGlyph("copy", Color.parseColor("#E2E8F0")))
                        })
                        addView(TextView(activity).apply {
                            text = "Copy"; setTextColor(Color.parseColor("#E2E8F0")); textSize = 12f; setTypeface(null, Typeface.BOLD)
                        })
                        setOnClickListener {
                            val tList = if (pl.tracks.isEmpty()) "${pl.name} (0 songs)"
                            else "${pl.name}:\n" + pl.tracks.mapIndexed { i, tr -> "${i + 1}. ${tr.title} — ${tr.artist}" }.joinToString("\n")
                            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("NovaMusic Playlist", tList))
                            Toast.makeText(activity, "Copied ${pl.name}!", Toast.LENGTH_SHORT).show()
                        }
                    }
                    springTap(bView, 0.94f); springTap(bCopy, 0.94f)
                    bRow.addView(bView); bRow.addView(bCopy)
                    pCard.addView(bRow)
                    outer.addView(pCard)
                }
            }

            // Golden Create Playlist button at bottom (always handy when viewing playlists!)
            val btnCreatePl = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#F5D67B"), Color.parseColor("#D4AF37"))
                ).apply { cornerRadius = dp(15).toFloat() }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(2)
                }
                addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(6) }
                    setImageDrawable(AiGlyph("plus", Color.parseColor("#080A10")))
                })
                addView(TextView(activity).apply {
                    text = "Create Playlist"; setTextColor(Color.parseColor("#080A10")); textSize = 12.4f; setTypeface(null, Typeface.BOLD)
                })
                setOnClickListener { openQuickCreatePlaylistDialog(onRefreshNeeded) }
            }
            springTap(btnCreatePl, 0.95f)
            outer.addView(btnCreatePl)
            return outer
        }

        // ================= ULTRA-RICH NATIVE CHATGPT-GRADE BLOCK RENDERER =================

        fun renderRichBlock(block: JSONObject, onRefreshNeeded: () -> Unit): View? {
            val type = block.optString("type", "").trim().lowercase(Locale.ENGLISH)
            return when (type) {
                "subscription" -> buildSubscriptionCard()
                "playlists" -> buildPlaylistsCard(onRefreshNeeded)

                "table" -> {
                    val headers = block.optJSONArray("headers") ?: return null
                    val rows = block.optJSONArray("rows") ?: return null
                    if (headers.length() == 0) return null
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(16).toFloat()
                            setColor(Color.parseColor("#0C101A"))
                            setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                        }
                        setPadding(dp(12), dp(11), dp(12), dp(11))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            topMargin = dp(9)
                        }
                    }
                    val title = block.optString("title", "").trim()
                    val pillRaw = block.optString("pill", "").trim()
                    if (title.isNotBlank() || pillRaw.isNotBlank()) {
                        val hr = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                bottomMargin = dp(9)
                            }
                        }
                        hr.addView(TextView(activity).apply {
                            text = title; setTextColor(Color.WHITE); textSize = 13.8f; setTypeface(null, Typeface.BOLD)
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        if (pillRaw.isNotBlank()) {
                            val (t, l) = parseToneAndLabel(pillRaw, "green")
                            hr.addView(makeBadgePill(l, t))
                        }
                        card.addView(hr)
                    }

                    val colCount = headers.length()
                    val tableInner = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

                    // Header row
                    val hRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(2), dp(4), dp(2), dp(7))
                    }
                    for (c in 0 until colCount) {
                        val hTxt = headers.optString(c, "")
                        hRow.addView(TextView(activity).apply {
                            text = hTxt
                            setTextColor(Color.parseColor("#94A3B8"))
                            textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                            gravity = if (c == 0) Gravity.START else Gravity.CENTER
                            layoutParams = LinearLayout.LayoutParams(
                                if (colCount <= 3) 0 else dp(96),
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                if (colCount <= 3) (if (c == 0) 1.4f else 1f) else 0f
                            )
                        })
                    }
                    tableInner.addView(hRow)

                    val pillAutoTokens = setOf("A+", "A", "B+", "B", "ACTIVE", "READY", "HIGH", "PASS", "ONLINE", "YES", "DONE")
                    val warnTokens = setOf("LOW", "WARN", "WARNING", "CRITICAL", "FAIL", "NO", "OFFLINE")

                    for (r in 0 until rows.length()) {
                        val rowArr = rows.optJSONArray(r) ?: continue
                        tableInner.addView(View(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                            setBackgroundColor(Color.parseColor("#16FFFFFF"))
                        })
                        val rView = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                            setPadding(dp(2), dp(8), dp(2), dp(8))
                        }
                        for (c in 0 until colCount) {
                            val cellRaw = rowArr.optString(c, "-").trim()
                            val cellUp = cellRaw.uppercase(Locale.ENGLISH)
                            val lpCell = LinearLayout.LayoutParams(
                                if (colCount <= 3) 0 else dp(96),
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                if (colCount <= 3) (if (c == 0) 1.4f else 1f) else 0f
                            )
                            val cellBox = FrameLayout(activity).apply { layoutParams = lpCell }
                            val childView: View = when {
                                cellRaw == "✓" || cellUp == "CHECK" -> TextView(activity).apply {
                                    text = "✓"; setTextColor(Color.parseColor("#4ADE80")); textSize = 14f; setTypeface(null, Typeface.BOLD)
                                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, if (c == 0) Gravity.START else Gravity.CENTER)
                                }
                                cellRaw == "-" || cellRaw == "—" -> TextView(activity).apply {
                                    text = "—"; setTextColor(Color.parseColor("#64748B")); textSize = 13f
                                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, if (c == 0) Gravity.START else Gravity.CENTER)
                                }
                                c > 0 && cellUp in pillAutoTokens -> makeBadgePill(cellRaw, "green").apply {
                                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
                                }
                                c > 0 && cellUp in warnTokens -> makeBadgePill(cellRaw, "red").apply {
                                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
                                }
                                else -> TextView(activity).apply {
                                    text = buildRichFormattedText(cellRaw, d)
                                    setTextColor(if (c == 0) Color.WHITE else Color.parseColor("#CBD5E1"))
                                    textSize = 12.2f
                                    if (c == 0) setTypeface(null, Typeface.BOLD)
                                    gravity = if (c == 0) Gravity.START else Gravity.CENTER
                                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                                }
                            }
                            cellBox.addView(childView)
                            rView.addView(cellBox)
                        }
                        tableInner.addView(rView)
                    }

                    if (colCount > 3) {
                        card.addView(HorizontalScrollView(activity).apply {
                            isHorizontalScrollBarEnabled = false
                            addView(tableInner)
                        })
                    } else {
                        card.addView(tableInner)
                    }
                    card
                }

                "kv" -> {
                    val items = block.optJSONArray("items") ?: return null
                    if (items.length() == 0) return null
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(16).toFloat()
                            setColor(Color.parseColor("#0D121D"))
                            setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                        }
                        setPadding(dp(13), dp(12), dp(13), dp(12))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            topMargin = dp(9)
                        }
                    }
                    val title = block.optString("title", "").trim()
                    if (title.isNotBlank()) {
                        card.addView(TextView(activity).apply {
                            text = title; setTextColor(Color.parseColor("#7DD3FC")); textSize = 14f; setTypeface(null, Typeface.BOLD)
                            setPadding(0, 0, 0, dp(8))
                        })
                    }
                    for (i in 0 until items.length()) {
                        val itObj = items.optJSONObject(i) ?: continue
                        if (i > 0) {
                            card.addView(View(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                                setBackgroundColor(Color.parseColor("#14FFFFFF"))
                            })
                        }
                        val row = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                            setPadding(0, dp(8), 0, dp(8))
                        }
                        row.addView(TextView(activity).apply {
                            text = itObj.optString("k", "")
                            setTextColor(Color.parseColor("#8D99AE")); textSize = 12.2f
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        val pillTone = itObj.optString("pill", "").trim()
                        val valTxt = itObj.optString("v", "")
                        if (pillTone.isNotBlank()) {
                            row.addView(makeBadgePill(valTxt, pillTone))
                        } else {
                            row.addView(TextView(activity).apply {
                                text = valTxt; setTextColor(Color.WHITE); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                            })
                        }
                        card.addView(row)
                    }
                    card
                }

                "stats" -> {
                    val items = block.optJSONArray("items") ?: return null
                    if (items.length() == 0) return null
                    val grid = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            topMargin = dp(9)
                        }
                    }
                    val count = items.length().coerceAtMost(3)
                    for (i in 0 until count) {
                        val itObj = items.optJSONObject(i) ?: continue
                        val tone = itObj.optString("tone", if (i == 0) "blue" else if (i == 1) "green" else "gold")
                        val (bg, stroke, fg) = resolvePillColors(tone)
                        val statCard = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            background = GradientDrawable().apply {
                                cornerRadius = dp(15).toFloat()
                                setColor(Color.argb(38, Color.red(fg), Color.green(fg), Color.blue(fg)))
                                setStroke(dp(1), stroke)
                            }
                            setPadding(dp(11), dp(11), dp(11), dp(11))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                                if (i < count - 1) marginEnd = dp(7)
                            }
                            addView(TextView(activity).apply {
                                text = itObj.optString("value", "")
                                setTextColor(fg); textSize = if (count == 2) 19f else 16f; setTypeface(null, Typeface.BOLD)
                                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                            })
                            addView(TextView(activity).apply {
                                text = itObj.optString("label", "")
                                setTextColor(Color.parseColor("#CBD5E1")); textSize = 10.8f
                                setPadding(0, dp(3), 0, 0)
                                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                            })
                        }
                        grid.addView(statCard)
                    }
                    grid
                }

                "rows" -> {
                    val items = block.optJSONArray("items") ?: return null
                    if (items.length() == 0) return null
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(16).toFloat()
                            setColor(Color.parseColor("#0D121D"))
                            setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                        }
                        setPadding(dp(12), dp(11), dp(12), dp(11))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            topMargin = dp(9)
                        }
                    }
                    val title = block.optString("title", "").trim()
                    if (title.isNotBlank()) {
                        card.addView(TextView(activity).apply {
                            text = title; setTextColor(Color.WHITE); textSize = 13.8f; setTypeface(null, Typeface.BOLD)
                            setPadding(0, 0, 0, dp(8))
                        })
                    }
                    for (i in 0 until items.length()) {
                        val itObj = items.optJSONObject(i) ?: continue
                        if (i > 0) {
                            card.addView(View(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                                setBackgroundColor(Color.parseColor("#16FFFFFF"))
                            })
                        }
                        val row = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                            setPadding(0, dp(8), 0, dp(8))
                        }
                        row.addView(FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) }
                            background = GradientDrawable().apply {
                                cornerRadius = dp(10).toFloat()
                                setColor(Color.parseColor(if (i % 2 == 0) "#2438BDF8" else "#24A855F7"))
                            }
                            addView(ImageView(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                                setImageDrawable(AiGlyph(if (i % 2 == 0) "sparkle" else "code", Color.WHITE))
                            })
                        })
                        val mid = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                        }
                        mid.addView(TextView(activity).apply {
                            text = itObj.optString("title", ""); setTextColor(Color.WHITE); textSize = 13.2f; setTypeface(null, Typeface.BOLD)
                        })
                        val sub = itObj.optString("sub", "").trim()
                        if (sub.isNotBlank()) {
                            mid.addView(TextView(activity).apply {
                                text = sub; setTextColor(Color.parseColor("#8D99AE")); textSize = 11f
                            })
                        }
                        row.addView(mid)
                        val pRaw = itObj.optString("pill", "").trim()
                        if (pRaw.isNotBlank()) {
                            val (t, l) = parseToneAndLabel(pRaw, "green")
                            row.addView(makeBadgePill(l, t))
                        }
                        card.addView(row)
                    }
                    card
                }

                "compare_cards" -> {
                    val items = block.optJSONArray("items") ?: return null
                    if (items.length() == 0) return null
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            topMargin = dp(9)
                        }
                    }
                    val count = items.length().coerceAtMost(2)
                    for (i in 0 until count) {
                        val itObj = items.optJSONObject(i) ?: continue
                        val hl = itObj.optBoolean("highlight", i == 1)
                        val cBox = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            background = GradientDrawable().apply {
                                cornerRadius = dp(16).toFloat()
                                setColor(if (hl) Color.parseColor("#181611") else Color.parseColor("#0D111C"))
                                setStroke(dp(1), if (hl) Color.parseColor("#77F5D67B") else Color.parseColor("#24FFFFFF"))
                            }
                            setPadding(dp(12), dp(12), dp(12), dp(12))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                                if (i == 0 && count > 1) marginEnd = dp(8)
                            }
                        }
                        cBox.addView(TextView(activity).apply {
                            text = itObj.optString("title", "")
                            setTextColor(Color.WHITE); textSize = 12.2f; setTypeface(null, Typeface.BOLD)
                        })
                        cBox.addView(TextView(activity).apply {
                            text = itObj.optString("price", "")
                            setTextColor(if (hl) Color.parseColor("#F5D67B") else Color.WHITE)
                            textSize = 20f; setTypeface(null, Typeface.BOLD)
                            setPadding(0, dp(4), 0, dp(6))
                        })
                        val badge = itObj.optString("badge", "").trim()
                        if (badge.isNotBlank()) {
                            cBox.addView(makeBadgePill(badge, if (hl) "amber" else "neutral").apply {
                                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                    bottomMargin = dp(7)
                                }
                            })
                        }
                        cBox.addView(TextView(activity).apply {
                            text = itObj.optString("sub", "")
                            setTextColor(Color.parseColor("#9DA3B4")); textSize = 11.2f
                        })
                        row.addView(cBox)
                    }
                    row
                }

                "card" -> {
                    val style = block.optString("style", "info").lowercase(Locale.ENGLISH)
                    val (bgCol, strokeCol, titleCol) = when (style) {
                        "success", "verdict", "emerald" -> Triple(Color.parseColor("#10241A"), Color.parseColor("#441ED760"), Color.parseColor("#4ADE80"))
                        "warning", "amber" -> Triple(Color.parseColor("#241B0E"), Color.parseColor("#44F59E0B"), Color.parseColor("#FBBF24"))
                        "crimson", "danger", "error" -> Triple(Color.parseColor("#261116"), Color.parseColor("#44EF4444"), Color.parseColor("#FCA5A5"))
                        "takeaway", "frost" -> Triple(Color.parseColor("#111D2D"), Color.parseColor("#4438BDF8"), Color.parseColor("#7DD3FC"))
                        "quote" -> Triple(Color.parseColor("#181A22"), Color.parseColor("#2EFFFFFF"), Color.parseColor("#E2E8F0"))
                        "accent" -> Triple(Color.parseColor("#0E1320"), Color.parseColor("#3838BDF8"), Color.WHITE)
                        else -> Triple(Color.parseColor("#111624"), Color.parseColor("#28FFFFFF"), Color.parseColor("#BAE6FD"))
                    }
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(16).toFloat()
                            setColor(bgCol)
                            setStroke(dp(1), strokeCol)
                        }
                        setPadding(dp(13), dp(12), dp(13), dp(12))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            topMargin = dp(9)
                        }
                    }
                    val pillRaw = block.optString("pill", "").trim()
                    if (pillRaw.isNotBlank()) {
                        val defaultTone = when (style) {
                            "success", "verdict", "emerald" -> "green"
                            "warning" -> "amber"
                            "crimson", "danger" -> "red"
                            else -> "blue"
                        }
                        val (t, l) = parseToneAndLabel(pillRaw, defaultTone)
                        card.addView(makeBadgePill(l, t).apply {
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                bottomMargin = dp(7)
                            }
                        })
                    }
                    val title = block.optString("title", "").trim()
                    if (title.isNotBlank()) {
                        card.addView(TextView(activity).apply {
                            text = title; setTextColor(titleCol); textSize = 15f; setTypeface(null, Typeface.BOLD)
                            setPadding(0, 0, 0, dp(4))
                        })
                    }
                    val body = block.optString("body", "").trim()
                    if (body.isNotBlank()) {
                        card.addView(TextView(activity).apply {
                            text = buildRichFormattedText(body, d)
                            setTextColor(Color.parseColor("#E2E8F0")); textSize = 13f
                            setLineSpacing(dp(2).toFloat(), 1.15f)
                        })
                    }
                    val fLeft = block.optString("footerLeft", "").trim()
                    val fRight = block.optString("footerRight", "").trim()
                    if (fLeft.isNotBlank() || fRight.isNotBlank()) {
                        card.addView(View(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                                topMargin = dp(10); bottomMargin = dp(8)
                            }
                            setBackgroundColor(Color.parseColor("#1DFFFFFF"))
                        })
                        val fRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                        fRow.addView(TextView(activity).apply {
                            text = fLeft; setTextColor(Color.parseColor("#94A3B8")); textSize = 10.6f; setTypeface(null, Typeface.BOLD)
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        fRow.addView(TextView(activity).apply {
                            text = fRight; setTextColor(Color.WHITE); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                        })
                        card.addView(fRow)
                    }
                    card
                }

                "diff" -> {
                    val beforeTxt = block.optString("before", "").trim()
                    val afterTxt = block.optString("after", "").trim()
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(16).toFloat()
                            setColor(Color.parseColor("#0D111C"))
                            setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                        }
                        setPadding(dp(13), dp(12), dp(13), dp(12))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            topMargin = dp(9)
                        }
                    }
                    if (beforeTxt.isNotBlank()) {
                        card.addView(makeBadgePill("BEFORE", "red").apply {
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(5) }
                        })
                        card.addView(TextView(activity).apply {
                            text = buildRichFormattedText("~~$beforeTxt~~", d)
                            setTextColor(Color.parseColor("#94A3B8")); textSize = 12.6f
                        })
                        card.addView(View(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                                topMargin = dp(9); bottomMargin = dp(9)
                            }
                            setBackgroundColor(Color.parseColor("#18FFFFFF"))
                        })
                    }
                    if (afterTxt.isNotBlank()) {
                        card.addView(makeBadgePill("AFTER", "green").apply {
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(5) }
                        })
                        card.addView(TextView(activity).apply {
                            text = buildRichFormattedText(afterTxt, d)
                            setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD)
                        })
                    }
                    card
                }

                "expandable" -> {
                    val title = block.optString("title", "More Details")
                    val body = block.optString("body", "")
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(15).toFloat()
                            setColor(Color.parseColor("#0D121D"))
                            setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                        }
                        setPadding(dp(13), dp(11), dp(13), dp(11))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            topMargin = dp(9)
                        }
                    }
                    var expanded = false
                    val ivChev = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(16), dp(16))
                        setImageDrawable(AiGlyph("chevron_down", Color.parseColor("#CBD5E1")))
                    }
                    val tvBody = TextView(activity).apply {
                        text = buildRichFormattedText(body, d)
                        setTextColor(Color.parseColor("#CBD5E1")); textSize = 12.6f
                        setLineSpacing(dp(2).toFloat(), 1.15f)
                        setPadding(0, dp(9), 0, 0)
                        visibility = View.GONE
                    }
                    val head = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        addView(TextView(activity).apply {
                            text = title; setTextColor(Color.WHITE); textSize = 13.5f; setTypeface(null, Typeface.BOLD)
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        addView(ivChev)
                        setOnClickListener {
                            expanded = !expanded
                            tvBody.visibility = if (expanded) View.VISIBLE else View.GONE
                            ivChev.setImageDrawable(AiGlyph(if (expanded) "chevron_up" else "chevron_down", Color.parseColor("#CBD5E1")))
                        }
                    }
                    card.addView(head)
                    card.addView(tvBody)
                    card
                }

                "timeline" -> {
                    val steps = block.optJSONArray("steps") ?: return null
                    if (steps.length() == 0) return null
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(16).toFloat()
                            setColor(Color.parseColor("#0D111C"))
                            setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                        }
                        setPadding(dp(13), dp(12), dp(13), dp(12))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            topMargin = dp(9)
                        }
                    }
                    val title = block.optString("title", "").trim()
                    if (title.isNotBlank()) {
                        card.addView(TextView(activity).apply {
                            text = title; setTextColor(Color.WHITE); textSize = 13.8f; setTypeface(null, Typeface.BOLD)
                            setPadding(0, 0, 0, dp(8))
                        })
                    }
                    for (i in 0 until steps.length()) {
                        val st = steps.optJSONObject(i) ?: continue
                        val row = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                bottomMargin = if (i < steps.length() - 1) dp(8) else 0
                            }
                        }
                        val rail = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(dp(24), ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(10) }
                        }
                        rail.addView(TextView(activity).apply {
                            text = "${i + 1}"; setTextColor(Color.parseColor("#F5D67B")); textSize = 11.2f; setTypeface(null, Typeface.BOLD)
                            gravity = Gravity.CENTER
                            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22D4AF37")) }
                            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
                        })
                        if (i < steps.length() - 1) {
                            rail.addView(View(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(1), dp(20)).apply { topMargin = dp(3) }
                                setBackgroundColor(Color.parseColor("#33FFFFFF"))
                            })
                        }
                        val txtCol = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        }
                        txtCol.addView(TextView(activity).apply {
                            text = st.optString("title", ""); setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD)
                        })
                        val sub = st.optString("sub", "").trim()
                        if (sub.isNotBlank()) {
                            txtCol.addView(TextView(activity).apply {
                                text = sub; setTextColor(Color.parseColor("#9DA3B4")); textSize = 11.4f
                            })
                        }
                        row.addView(rail); row.addView(txtCol)
                        card.addView(row)
                    }
                    val sPill = block.optString("statusPill", "").trim()
                    if (sPill.isNotBlank()) {
                        val (t, l) = parseToneAndLabel(sPill, "green")
                        card.addView(makeBadgePill(l, t).apply {
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                topMargin = dp(9); marginStart = dp(34)
                            }
                        })
                    }
                    card
                }

                "code", "terminal" -> {
                    val isTerm = (type == "terminal")
                    val lang = block.optString("lang", if (isTerm) "TERMINAL" else "CODE").uppercase(Locale.ENGLISH)
                    val code = block.optString("code", "").trimEnd()
                    if (code.isBlank()) return null
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(15).toFloat()
                            setColor(Color.parseColor(if (isTerm) "#090D12" else "#0D1322"))
                            setStroke(dp(1), Color.parseColor(if (isTerm) "#301ED760" else "#3038BDF8"))
                        }
                        setPadding(dp(11), dp(10), dp(11), dp(11))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            topMargin = dp(9)
                        }
                    }
                    val head = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = dp(8)
                        }
                    }
                    head.addView(makeBadgePill(lang, if (isTerm) "green" else "blue"))
                    head.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                    val cBtn = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
                        background = GradientDrawable().apply {
                            cornerRadius = dp(8).toFloat(); setColor(Color.parseColor("#18FFFFFF"))
                        }
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER)
                            setImageDrawable(AiGlyph("copy", Color.parseColor("#E2E8F0")))
                        })
                        setOnClickListener {
                            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Nova AI Code", code))
                            Toast.makeText(activity, "Code copied!", Toast.LENGTH_SHORT).show()
                        }
                    }
                    springTap(cBtn, 0.88f)
                    head.addView(cBtn)
                    card.addView(head)

                    val innerCode = TextView(activity).apply {
                        text = code
                        setTextColor(Color.parseColor(if (isTerm) "#4ADE80" else "#BAE6FD"))
                        textSize = 11.8f
                        typeface = Typeface.MONOSPACE
                        setBackgroundColor(Color.parseColor("#0A0D16"))
                        setPadding(dp(10), dp(9), dp(10), dp(9))
                    }
                    card.addView(HorizontalScrollView(activity).apply {
                        isHorizontalScrollBarEnabled = false
                        addView(innerCode)
                    })
                    card
                }
                else -> null
            }
        }

        // ================= ATTACHED SONG PREVIEW ABOVE FLOATING GLASS PILL =================

        fun refreshAttachedPreview() {
            attachedPreviewHost.removeAllViews()
            val cur = attachedSong
            if (cur == null) {
                attachedPreviewHost.visibility = View.GONE
                return
            }
            attachedPreviewHost.visibility = View.VISIBLE
            val cardWrap = FrameLayout(activity)
            cardWrap.addView(buildSongRowCard(cur, indexNum = null, showShareArrow = false, darkElevated = true))
            val btnRemove = FrameLayout(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.TOP or Gravity.END).apply {
                    topMargin = dp(4); marginEnd = dp(4)
                }
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#DD1E2433")) }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER)
                    setImageDrawable(AiGlyph("close", Color.WHITE))
                })
                setOnClickListener { attachedSong = null; refreshAttachedPreview() }
            }
            cardWrap.addView(btnRemove)
            attachedPreviewHost.addView(cardWrap)
        }
        refreshAttachedPreview()

        fun resolveTrackForChip(msg: NovaAiUiMessage, chipTarget: String): NovaTrack? {
            if (msg.songs.isNotEmpty()) {
                if (chipTarget.isNotBlank()) {
                    msg.songs.firstOrNull { it.title.contains(chipTarget, true) }?.let { return it }
                }
                return msg.songs.first()
            }
            return attachedSong ?: NovaMusicEngine.currentTrack
        }

        // ================= TYPING INDICATOR PILL (• • •) & FLUID REVEAL =================

        var isThinking = false
        var thinkingTick = 0
        var typingPillAnimSet: AnimatorSet? = null

        val thinkingAnim = object : Runnable {
            override fun run() {
                if (!dlg.isShowing || !isThinking) return
                val dots = when (thinkingTick++ % 4) { 0 -> ""; 1 -> "."; 2 -> ".."; else -> "..." }
                tvHeaderSub.text = "Nova AI is thinking$dots"
                tvHeaderSub.setTextColor(Color.parseColor("#F5D67B"))
                mainHandler.postDelayed(this, 340L)
            }
        }

        fun stopTypingPillAnim() {
            typingPillAnimSet?.cancel()
            typingPillAnimSet = null
        }

        fun createAnimatedTypingPillView(): LinearLayout {
            stopTypingPillAnim()
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.START
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(10)
                }
            }
            val pill = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(20).toFloat()
                    setColor(Color.parseColor("#141927"))
                    setStroke(dp(1), Color.parseColor("#36D4AF37"))
                }
                setPadding(dp(14), dp(10), dp(14), dp(10))
            }
            val dotViews = List(3) { i ->
                View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply {
                        if (i < 2) marginEnd = dp(6)
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (i == 1) Color.parseColor("#7DD3FC") else Color.parseColor("#F5D67B"))
                    }
                }
            }
            dotViews.forEach { pill.addView(it) }
            row.addView(pill)

            val anims = mutableListOf<Animator>()
            dotViews.forEachIndexed { i, dv ->
                val delay = i * 140L
                val ty = ObjectAnimator.ofFloat(dv, "translationY", 0f, -dp(5).toFloat(), 0f).apply {
                    duration = 620L; startDelay = delay
                    repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.RESTART
                    interpolator = DecelerateInterpolator()
                }
                val al = ObjectAnimator.ofFloat(dv, "alpha", 0.35f, 1f, 0.35f).apply {
                    duration = 620L; startDelay = delay
                    repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.RESTART
                }
                anims.add(ty); anims.add(al)
            }
            typingPillAnimSet = AnimatorSet().apply {
                playTogether(anims)
                start()
            }
            return row
        }

        fun setHeaderThinking(active: Boolean) {
            isThinking = active
            mainHandler.removeCallbacks(thinkingAnim)
            if (active) {
                thinkingTick = 0
                mainHandler.post(thinkingAnim)
            } else {
                stopTypingPillAnim()
                tvHeaderSub.text = defaultSubText
                tvHeaderSub.setTextColor(Color.parseColor("#9DA3B4"))
            }
        }

        var activeRevealTask: Runnable? = null
        lateinit var submitPromptFn: (String) -> Unit
        lateinit var renderAllMessagesFn: (Boolean) -> Unit

        fun handleActionChipClick(msg: NovaAiUiMessage, chip: NovaAiActionChip) {
            when (chip.type) {
                "VIEW_PLANS" -> NovaPremiumSystem.openPremiumPlansDialog(activity)
                "SHARE_SONG" -> {
                    val trk = resolveTrackForChip(msg, chip.target)
                    if (trk != null) NovaLiveHub.openQuickSongShareSheet(activity, trk, onPlaySong, onOpenPlaylist)
                    else Toast.makeText(activity, "Play or attach a song first!", Toast.LENGTH_SHORT).show()
                }
                "COPY_LINK" -> {
                    val trk = resolveTrackForChip(msg, chip.target)
                    if (trk != null) {
                        Toast.makeText(activity, "Generating share link...", Toast.LENGTH_SHORT).show()
                        NovaLiveHub.publishSharedSongToCloud(activity, trk, NovaLiveHub.resolveUserNamePublic(activity)) { _, _, shortUrl ->
                            val formatted = NovaLiveHub.formatSongShareText(trk, shortUrl)
                            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("NovaMusic Share", formatted))
                            Toast.makeText(activity, "Copied share text & link!", Toast.LENGTH_SHORT).show()
                        }
                    } else Toast.makeText(activity, "No song found to copy link!", Toast.LENGTH_SHORT).show()
                }
                "ADD_STORY" -> {
                    val trk = resolveTrackForChip(msg, chip.target)
                    if (trk != null) NovaLiveHub.openSongShareAndStoryStudio(activity, trk, initialMode = "STORY")
                    else Toast.makeText(activity, "Play a song first to add Story!", Toast.LENGTH_SHORT).show()
                }
                "OPEN_FRIENDS" -> {
                    dlg.dismiss()
                    Toast.makeText(activity, "Open Friend Zone from NovaMusic top bar!", Toast.LENGTH_SHORT).show()
                }
                "OPEN_PLAYLIST" -> {
                    val pls = NovaSpotifyTasteEngine.getUserPlaylists(activity)
                    val pl = pls.firstOrNull { it.name.equals(chip.target, true) }
                        ?: pls.firstOrNull { it.name.contains(chip.target, true) }
                        ?: pls.firstOrNull()
                    if (pl != null && onOpenPlaylist != null) {
                        dlg.dismiss(); onOpenPlaylist(pl)
                    } else Toast.makeText(activity, "Open Your Library -> My Playlists!", Toast.LENGTH_SHORT).show()
                }
                "EXPLAIN_MORE" -> submitPromptFn("Isko thoda aur detail aur example ke saath samjha de")
                "SUMMARIZE" -> submitPromptFn("Isko 3 crisp bullet points me summarize kar de")
            }
        }

        renderAllMessagesFn = fun(animateLastAi: Boolean) {
            if (activity.isFinishing || activity.isDestroyed) return
            activeRevealTask?.let { mainHandler.removeCallbacks(it) }
            stopTypingPillAnim()
            livePlayBindings.clear()
            msgCol.removeAllViews()

            messages.forEachIndexed { idx, m ->
                val isLastAiAnim = animateLastAi && !m.isUser && idx == messages.lastIndex
                val richArr = try { JSONArray(m.richBlocksJson.ifBlank { "[]" }) } catch (_: Throwable) { JSONArray() }
                val hasRichBlocks = richArr.length() > 0

                val wrap = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = if (m.isUser) Gravity.END else Gravity.START
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(10)
                    }
                }

                val isFullWidthAi = !m.isUser && (m.songs.isNotEmpty() || hasRichBlocks || m.buttons.isNotEmpty() || m.text.length > 90)
                val bubble = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(20).toFloat()
                        setColor(if (m.isUser) Color.parseColor("#1C253A") else Color.parseColor("#111522"))
                        setStroke(dp(1), if (m.isUser) Color.parseColor("#447DD3FC") else Color.parseColor("#24FFFFFF"))
                    }
                    setPadding(dp(13), dp(11), dp(13), dp(11))
                    layoutParams = LinearLayout.LayoutParams(
                        if (isFullWidthAi) LinearLayout.LayoutParams.MATCH_PARENT else ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }

                // Long-press any AI message to copy cleanly (so short replies never need an ugly Copy button!)
                if (!m.isUser && m.text.isNotBlank()) {
                    bubble.setOnLongClickListener {
                        val cleanCopy = convertLatexSymbolsToUnicode(m.text)
                            .replace(Regex("""\[\[[a-zA-Z]+:([^\]]+)\]\]"""), "$1")
                            .replace("**", "").replace("$$", "").replace("$", "")
                            .replace("⟪", "").replace("⟫", "")
                        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Nova AI Reply", cleanCopy))
                        Toast.makeText(activity, "Copied reply!", Toast.LENGTH_SHORT).show()
                        true
                    }
                }

                // User's shared full Song Card inside their bubble
                if (m.isUser && m.attachedSong != null) {
                    val uSongCard = buildSongRowCard(m.attachedSong, indexNum = null, showShareArrow = false, darkElevated = false).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(250), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            if (m.text.isNotBlank()) bottomMargin = dp(8)
                        }
                    }
                    bubble.addView(uSongCard)
                }

                // Message text with Fluid Word-Cascade + Fade-Slide Reveal Animation!
                if (m.text.isNotBlank()) {
                    val tvBody = TextView(activity).apply {
                        setTextColor(Color.WHITE)
                        textSize = 14f
                        setLineSpacing(dp(3).toFloat(), 1.16f)
                        if (m.isUser) maxWidth = dp(268)
                    }
                    bubble.addView(tvBody)

                    if (isLastAiAnim && m.text.length > 4) {
                        val fullFormatted = buildRichFormattedText(m.text, d)
                        // Word boundary indices for silky smooth ChatGPT-style word-burst flow!
                        val wordStops = mutableListOf<Int>()
                        var wi = 0
                        while (wi < fullFormatted.length) {
                            if (fullFormatted[wi].isWhitespace()) {
                                wordStops.add(wi + 1)
                            }
                            wi++
                        }
                        if (wordStops.isEmpty() || wordStops.last() != fullFormatted.length) {
                            wordStops.add(fullFormatted.length)
                        }
                        var stepIdx = 0
                        val stride = (wordStops.size / 22).coerceIn(1, 3)
                        tvBody.alpha = 0.25f
                        tvBody.animate().alpha(1f).setDuration(220L).start()
                        val r = object : Runnable {
                            override fun run() {
                                if (!dlg.isShowing) return
                                stepIdx = (stepIdx + stride).coerceAtMost(wordStops.size - 1)
                                val endChar = wordStops[stepIdx]
                                tvBody.text = fullFormatted.subSequence(0, endChar)
                                if (stepIdx < wordStops.size - 1) {
                                    mainHandler.postDelayed(this, 26L)
                                } else {
                                    tvBody.text = fullFormatted
                                    msgScroll.post { msgScroll.fullScroll(View.FOCUS_DOWN) }
                                }
                            }
                        }
                        activeRevealTask = r
                        mainHandler.post(r)
                    } else {
                        tvBody.text = if (m.isUser) m.text else buildRichFormattedText(m.text, d)
                    }
                }

                // Dedicated Song Card(s): >=2 renders full Recommended Songs card (+ Copy All Songs); 1 renders sleek single card!
                if (!m.isUser && m.songs.isNotEmpty()) {
                    val songSection: View = if (m.songs.size >= 2) {
                        buildRecommendedSongsCard(m.songs)
                    } else {
                        buildSongRowCard(m.songs.first(), indexNum = null, showShareArrow = true, darkElevated = true).apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                topMargin = dp(10)
                            }
                        }
                    }
                    if (isLastAiAnim) {
                        songSection.alpha = 0f
                        songSection.translationY = dp(12).toFloat()
                        songSection.animate().alpha(1f).translationY(0f).setStartDelay(90L).setDuration(260L).setInterpolator(DecelerateInterpolator()).start()
                    }
                    bubble.addView(songSection)
                }

                // Native Ultra-Rich Blocks (Subscription, Playlists, Tables, KV, Stats, Verdict/Info/Warning/Quote/Expandable/Code/Timeline!)
                var blockHasOwnCopy = m.songs.size >= 2
                if (!m.isUser && hasRichBlocks) {
                    for (bi in 0 until richArr.length()) {
                        val bObj = richArr.optJSONObject(bi) ?: continue
                        val bt = bObj.optString("type", "").lowercase(Locale.ENGLISH)
                        if (bt == "subscription" || bt == "playlists" || bt == "code" || bt == "terminal") {
                            blockHasOwnCopy = true
                        }
                        val rendered = renderRichBlock(bObj) { renderAllMessagesFn(false) } ?: continue
                        if (isLastAiAnim) {
                            rendered.alpha = 0f
                            rendered.translationY = dp(12).toFloat()
                            rendered.animate().alpha(1f).translationY(0f)
                                .setStartDelay(110L + bi * 55L).setDuration(260L)
                                .setInterpolator(DecelerateInterpolator()).start()
                        }
                        bubble.addView(rendered)
                    }
                }

                // Smart Deduplicated Action Chips — ZERO unnecessary Copy buttons on casual/short replies!
                if (!m.isUser) {
                    val dedupBtns = normalizeButtons(m.buttons)
                    val shouldShowCopyBtn = !blockHasOwnCopy && (
                        m.text.length >= 130 ||
                        m.text.contains("$$") ||
                        m.text.contains("\\boxed") ||
                        m.text.contains("\n•") ||
                        m.text.contains("\n- ")
                    )
                    if (dedupBtns.isNotEmpty() || shouldShowCopyBtn) {
                        val actionsRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                        }
                        for (chip in dedupBtns) {
                            val (iconKind, tintCol, bgCol) = when (chip.type) {
                                "VIEW_PLANS" -> Triple("crown", Color.parseColor("#0B0C10"), Color.parseColor("#FACC15"))
                                "SHARE_SONG" -> Triple("share_arrow", Color.parseColor("#0B0C10"), Color.parseColor("#D4AF37"))
                                "COPY_LINK" -> Triple("link", Color.WHITE, Color.parseColor("#1F2638"))
                                "ADD_STORY" -> Triple("story_plus", Color.parseColor("#F5D67B"), Color.parseColor("#1F2638"))
                                "EXPLAIN_MORE" -> Triple("explain", Color.WHITE, Color.parseColor("#1F2638"))
                                "SUMMARIZE" -> Triple("summarize", Color.WHITE, Color.parseColor("#1F2638"))
                                else -> Triple("share_arrow", Color.WHITE, Color.parseColor("#1F2638"))
                            }
                            val pill = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                                background = GradientDrawable().apply {
                                    cornerRadius = dp(16).toFloat()
                                    setColor(bgCol)
                                    if (bgCol == Color.parseColor("#1F2638")) setStroke(dp(1), Color.parseColor("#44D4AF37"))
                                }
                                setPadding(dp(12), dp(7), dp(13), dp(7))
                                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(7) }
                                setOnClickListener { handleActionChipClick(m, chip) }
                            }
                            pill.addView(ImageView(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginEnd = dp(5) }
                                setImageDrawable(AiGlyph(iconKind, tintCol))
                            })
                            pill.addView(TextView(activity).apply {
                                text = chip.label; setTextColor(tintCol); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                            })
                            springTap(pill, 0.90f)
                            actionsRow.addView(pill)
                        }

                        if (shouldShowCopyBtn) {
                            val copyBtn = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                                background = GradientDrawable().apply {
                                    cornerRadius = dp(16).toFloat()
                                    setColor(Color.parseColor("#16FFFFFF"))
                                    setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                                }
                                setPadding(dp(11), dp(7), dp(11), dp(7))
                                setOnClickListener {
                                    val cleanCopy = convertLatexSymbolsToUnicode(m.text)
                                        .replace(Regex("""\[\[[a-zA-Z]+:([^\]]+)\]\]"""), "$1")
                                        .replace("**", "").replace("$$", "").replace("$", "")
                                        .replace("⟪", "").replace("⟫", "")
                                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Nova AI Reply", cleanCopy))
                                    Toast.makeText(activity, "Copied!", Toast.LENGTH_SHORT).show()
                                }
                            }
                            copyBtn.addView(ImageView(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginEnd = dp(5) }
                                setImageDrawable(AiGlyph("copy", Color.parseColor("#CBD5E1")))
                            })
                            copyBtn.addView(TextView(activity).apply {
                                text = "Copy"; setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.2f; setTypeface(null, Typeface.BOLD)
                            })
                            springTap(copyBtn, 0.90f)
                            actionsRow.addView(copyBtn)
                        }

                        bubble.addView(HorizontalScrollView(activity).apply {
                            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                topMargin = dp(10)
                            }
                            addView(actionsRow)
                        })
                    }
                }

                if (isLastAiAnim) {
                    bubble.alpha = 0f
                    bubble.translationY = dp(10).toFloat()
                    bubble.animate().alpha(1f).translationY(0f).setDuration(240L).setInterpolator(DecelerateInterpolator()).start()
                }

                wrap.addView(bubble)
                msgCol.addView(wrap)
            }

            // Bottom Animated 3-Dot Typing Pill (• • •) while Nova AI is thinking!
            if (isThinking) {
                msgCol.addView(createAnimatedTypingPillView())
            }

            syncAllSongPlayButtons()
            msgScroll.post { msgScroll.fullScroll(View.FOCUS_DOWN) }
        }

        // Populate 3-Dot Overflow Menu Options (New Chat + Delete Chat)
        fun addMenuItem(iconKind: String, title: String, tint: Int, onClick: () -> Unit) {
            val item = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.TRANSPARENT) }
                setPadding(dp(12), dp(11), dp(12), dp(11))
                setOnClickListener { closeOverflowMenu(); onClick() }
            }
            item.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(10) }
                setImageDrawable(AiGlyph(iconKind, tint))
            })
            item.addView(TextView(activity).apply {
                text = title; setTextColor(tint); textSize = 13.5f; setTypeface(null, Typeface.BOLD)
            })
            springTap(item, 0.94f)
            menuCard.addView(item)
        }

        addMenuItem("plus", "New Chat", Color.WHITE) {
            messages.clear()
            messages.add(NovaAiUiMessage(isUser = false, text = "Nayi chat ready hai bhai! Ab bolo kya karna hai?"))
            saveChatHistory(activity, messages)
            renderAllMessagesFn(true)
        }
        menuCard.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                marginStart = dp(10); marginEnd = dp(10)
            }
            setBackgroundColor(Color.parseColor("#18FFFFFF"))
        })
        addMenuItem("trash", "Delete Chat", Color.parseColor("#FCA5A5")) {
            messages.clear()
            messages.add(NovaAiUiMessage(isUser = false, text = "Purani chat delete kar di! Fresh shuru karo."))
            saveChatHistory(activity, messages)
            renderAllMessagesFn(false)
            Toast.makeText(activity, "Chat deleted for this account", Toast.LENGTH_SHORT).show()
        }

        menuBackdrop.setOnClickListener { closeOverflowMenu() }
        btnMenu.setOnClickListener {
            if (menuBackdrop.visibility == View.VISIBLE) {
                closeOverflowMenu()
            } else {
                menuBackdrop.visibility = View.VISIBLE
                menuBackdrop.isClickable = true
                menuBackdrop.isFocusable = true
                menuCard.alpha = 0f
                menuCard.scaleX = 0.92f; menuCard.scaleY = 0.92f
                menuCard.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160L).setInterpolator(DecelerateInterpolator()).start()
            }
        }

        submitPromptFn = fun(rawPrompt: String) {
            val txt = rawPrompt.trim()
            val songNow = attachedSong
            if ((txt.isEmpty() && songNow == null) || isThinking) return

            etPrompt.setText("")
            attachedSong = null
            refreshAttachedPreview()

            val hist = messages.takeLast(10).map {
                val baseTxt = if (it.attachedSong != null) "[Song: ${it.attachedSong.title} - ${it.attachedSong.artist}] ${it.text}" else it.text
                NovaAiChatTurn(if (it.isUser) "user" else "assistant", baseTxt)
            }
            messages.add(NovaAiUiMessage(isUser = true, text = txt, attachedSong = songNow))
            saveChatHistory(activity, messages)
            setHeaderThinking(true)
            renderAllMessagesFn(false)

            askAssistant(
                context = activity,
                userMessage = txt,
                history = hist,
                attachedTrack = songNow
            ) { reply ->
                setHeaderThinking(false)
                messages.add(
                    NovaAiUiMessage(
                        isUser = false,
                        text = reply.replyText,
                        songs = reply.songs,
                        buttons = reply.buttons,
                        richBlocksJson = reply.richBlocksJson,
                        action = reply.action,
                        actionTarget = reply.actionTarget
                    )
                )
                saveChatHistory(activity, messages)
                renderAllMessagesFn(true)

                // Background Auto-Play when user asks to play a song!
                if (reply.action == "PLAY_SONG" && reply.songs.isNotEmpty()) {
                    onPlaySong(reply.songs.first())
                } else if (reply.action == "ADD_QUEUE" && reply.songs.isNotEmpty()) {
                    val pos = NovaSpotifyTasteEngine.addToQueue(reply.songs.first())
                    Toast.makeText(activity, "Queued #$pos • ${reply.songs.first().title}", Toast.LENGTH_SHORT).show()
                }
            }
        }

        btnSend.setOnClickListener { submitPromptFn(etPrompt.text.toString()) }

        dlg.setOnDismissListener {
            activeRevealTask?.let { mainHandler.removeCallbacks(it) }
            setHeaderThinking(false)
            NovaMusicEngine.removeListener(musicStateListener)
        }

        dlg.setContentView(rootFrame)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.parseColor("#07090F")))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
        }
        dlg.show()
        // Render AFTER dlg.show() so chat history ALWAYS loads immediately on open!
        renderAllMessagesFn(false)
    }
}
