package com.darkeio.studypulse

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
    val type: String, // VIEW_PLANS, SHARE_SONG, COPY_LINK, ADD_STORY, OPEN_PLAYLIST, OPEN_FRIENDS
    val label: String,
    val target: String = ""
)

data class NovaAiAssistantReply(
    val replyText: String,
    val action: String = "NONE",
    val actionTarget: String = "",
    val buttons: List<NovaAiActionChip> = emptyList(),
    val songs: List<NovaTrack> = emptyList(),
    val modelUsed: String = "",
    val routeReason: String = "",
    val errorMsg: String? = null
)

/**
 * NovaAiAssistant v2.0 — Dedicated Modular Nova AI Engine & WhatsApp-Style Chat Studio
 * - Dedicated standalone file (zero bloat in NovaLiveHub / NovaMusicEngine!)
 * - Full-screen IME-aware WhatsApp-style keyboard lift (typing bar always stays cleanly above keyboard!)
 * - Header live status ("Nova AI is thinking...") — zero giant per-message Nova AI headers!
 * - Full Song Card Preview + Full Song Card + User Text sent together
 * - Exact live Story Quota & Plan Limits (zero hallucinated counts!)
 * - Rich LaTeX & Markdown Formatting Renderer (fractions, roots, powers, Greek symbols, \boxed{} cards, bold, code)
 * - Smart Interactive Action Buttons ([View Plans], [Share Song], [Copy Link], [Add Story], [Open Playlist], [Copy])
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
        val action: String = "NONE",
        val actionTarget: String = ""
    )

    // ================= CUSTOM VECTOR EMBLEM & STYLISH ARROW ICONS =================

    fun createNovaAiEmblemDrawable(): Drawable = NovaAiEmblemDrawable()

    private class NovaAiEmblemDrawable : Drawable() {
        private val bgFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val rimStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4AF37"); style = Paint.Style.STROKE
        }
        private val orbitStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#88BAE6FD"); style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
        }
        private val starFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5D67B"); style = Paint.Style.FILL
        }
        private val nodeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#BAE6FD"); style = Paint.Style.FILL
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val s = minOf(b.width(), b.height()).toFloat()
            val cx = b.exactCenterX()
            val cy = b.exactCenterY()
            val r = s * 0.46f

            bgFill.shader = LinearGradient(
                cx - r, cy - r, cx + r, cy + r,
                Color.parseColor("#1B1F2E"), Color.parseColor("#0B0D14"),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, r, bgFill)

            rimStroke.strokeWidth = (s * 0.042f).coerceAtLeast(1.6f)
            canvas.drawCircle(cx, cy, r - rimStroke.strokeWidth * 0.5f, rimStroke)

            orbitStroke.strokeWidth = (s * 0.032f).coerceAtLeast(1.2f)
            canvas.save()
            canvas.rotate(-28f, cx, cy)
            val oval = RectF(cx - r * 0.72f, cy - r * 0.34f, cx + r * 0.72f, cy + r * 0.34f)
            canvas.drawArc(oval, -24f, 230f, false, orbitStroke)
            canvas.drawCircle(cx + r * 0.62f, cy - r * 0.16f, s * 0.045f, nodeFill)
            canvas.restore()

            val starR = r * 0.52f
            val innerR = starR * 0.28f
            val starPath = Path().apply {
                moveTo(cx, cy - starR)
                lineTo(cx + innerR, cy - innerR)
                lineTo(cx + starR, cy)
                lineTo(cx + innerR, cy + innerR)
                lineTo(cx, cy + starR)
                lineTo(cx - innerR, cy + innerR)
                lineTo(cx - starR, cy)
                lineTo(cx - innerR, cy - innerR)
                close()
            }
            canvas.drawPath(starPath, starFill)
            canvas.drawCircle(cx - r * 0.44f, cy - r * 0.38f, s * 0.036f, starFill)
        }

        override fun setAlpha(a: Int) { bgFill.alpha = a; rimStroke.alpha = a; starFill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { starFill.colorFilter = cf; rimStroke.colorFilter = cf }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private class AiGlyph(private val kind: String, tint: Int) : Drawable() {
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint; style = Paint.Style.STROKE; strokeWidth = 2.0f
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tint; style = Paint.Style.FILL }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val s = minOf(b.width(), b.height()).toFloat()
            canvas.save()
            canvas.translate(b.left + (b.width() - s) / 2f, b.top + (b.height() - s) / 2f)
            canvas.scale(s / 24f, s / 24f)
            when (kind) {
                "back" -> {
                    canvas.drawLine(18.5f, 12f, 6.2f, 12f, stroke)
                    canvas.drawPath(Path().apply { moveTo(11.4f, 6.8f); lineTo(6.0f, 12f); lineTo(11.4f, 17.2f) }, stroke)
                }
                "close" -> {
                    canvas.drawLine(6.5f, 6.5f, 17.5f, 17.5f, stroke)
                    canvas.drawLine(17.5f, 6.5f, 6.5f, 17.5f, stroke)
                }
                "trash" -> {
                    canvas.drawLine(5.4f, 6.8f, 18.6f, 6.8f, stroke)
                    canvas.drawLine(9.5f, 4.2f, 14.5f, 4.2f, stroke)
                    canvas.drawRoundRect(RectF(7.0f, 6.8f, 17.0f, 19.6f), 1.8f, 1.8f, stroke)
                }
                "send" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(4.0f, 12f); lineTo(20.2f, 4.6f); lineTo(16.2f, 19.4f); lineTo(11.4f, 14.0f); close()
                    }, fill)
                }
                "play" -> {
                    canvas.drawPath(Path().apply { moveTo(8f, 5.5f); lineTo(19f, 12f); lineTo(8f, 18.5f); close() }, fill)
                }
                "share_arrow" -> {
                    // Stylish curved forward share arrow (Instagram / modern media style!)
                    val p = Path().apply {
                        moveTo(14.0f, 5.2f)
                        lineTo(20.5f, 11.2f)
                        lineTo(14.0f, 17.2f)
                        lineTo(14.0f, 13.5f)
                        cubicTo(9.2f, 13.5f, 6.2f, 15.2f, 4.2f, 19.0f)
                        cubicTo(4.6f, 13.4f, 7.6f, 9.0f, 14.0f, 8.8f)
                        close()
                    }
                    canvas.drawPath(p, fill)
                }
                "copy" -> {
                    canvas.drawRoundRect(RectF(8.6f, 8.6f, 19.2f, 19.2f), 2.0f, 2.0f, stroke)
                    canvas.drawPath(Path().apply {
                        moveTo(15.2f, 8.2f); lineTo(15.2f, 5.5f); lineTo(5.5f, 5.5f); lineTo(5.5f, 15.2f); lineTo(8.2f, 15.2f)
                    }, stroke)
                }
                "crown" -> {
                    val p = Path().apply {
                        moveTo(4.5f, 17.5f); lineTo(3.5f, 8.2f); lineTo(8.5f, 12.0f)
                        lineTo(12f, 6.2f); lineTo(15.5f, 12.0f); lineTo(20.5f, 8.2f)
                        lineTo(19.5f, 17.5f); close()
                    }
                    canvas.drawPath(p, stroke)
                }
                "link" -> {
                    canvas.drawRoundRect(RectF(4f, 9f, 13f, 15f), 3f, 3f, stroke)
                    canvas.drawRoundRect(RectF(11f, 9f, 20f, 15f), 3f, 3f, stroke)
                }
                "story_plus" -> {
                    canvas.drawCircle(12f, 12f, 8.4f, stroke)
                    canvas.drawLine(12f, 8.2f, 12f, 15.8f, stroke)
                    canvas.drawLine(8.2f, 12f, 15.8f, 12f, stroke)
                }
                "headphones" -> {
                    canvas.drawArc(RectF(4.5f, 5f, 19.5f, 20f), 180f, 180f, false, stroke)
                    canvas.drawRoundRect(RectF(4f, 12.5f, 7.8f, 19f), 1.8f, 1.8f, fill)
                    canvas.drawRoundRect(RectF(16.2f, 12.5f, 20f, 19f), 1.8f, 1.8f, fill)
                }
            }
            canvas.restore()
        }

        override fun setAlpha(a: Int) { stroke.alpha = a; fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { stroke.colorFilter = cf; fill.colorFilter = cf }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    // ================= LATEX + MARKDOWN RICH FORMATTER =================

    private val SUPERSCRIPTS = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
        '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '+' to '⁺', '-' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾',
        'n' to 'ⁿ', 'i' to 'ⁱ', 'x' to 'ˣ'
    )
    private val SUBSCRIPTS = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
        '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
        '+' to '₊', '-' to '₋', '=' to '₌', '(' to '₍', ')' to '₎',
        'a' to 'ₐ', 'e' to 'ₑ', 'i' to 'ᵢ', 'n' to 'ₙ', 'o' to 'ₒ', 'r' to 'ᵣ', 'x' to 'ₓ'
    )

    private fun toSuper(s: String): String = s.map { SUPERSCRIPTS[it] ?: it }.joinToString("")
    private fun toSub(s: String): String = s.map { SUBSCRIPTS[it] ?: it }.joinToString("")

    fun convertLatexSymbolsToUnicode(raw: String): String {
        var t = raw
        // \boxed{...} -> keep marker so rich renderer highlights it cleanly
        t = t.replace(Regex("""\\boxed\{([^{}]+)\}""")) { "⟪${it.groupValues[1].trim()}⟫" }
        t = t.replace(Regex("""\\text\{([^{}]+)\}""")) { it.groupValues[1] }
        t = t.replace(Regex("""\\mathrm\{([^{}]+)\}""")) { it.groupValues[1] }
        t = t.replace(Regex("""\\mathbf\{([^{}]+)\}""")) { it.groupValues[1] }
        t = t.replace(Regex("""\\frac\{([^{}]+)\}\{([^{}]+)\}""")) { "(${it.groupValues[1]}) / (${it.groupValues[2]})" }
        t = t.replace(Regex("""\\sqrt\{([^{}]+)\}""")) { "√(${it.groupValues[1]})" }
        t = t.replace(Regex("""\\vec\{([^{}]+)\}""")) { "${it.groupValues[1]}⃗" }

        val replacements = listOf(
            "\\Rightarrow" to "⇒", "\\rightarrow" to "→", "\\to" to "→", "\\leftrightarrow" to "↔",
            "\\leq" to "≤", "\\le" to "≤", "\\geq" to "≥", "\\ge" to "≥", "\\neq" to "≠", "\\ne" to "≠",
            "\\approx" to "≈", "\\equiv" to "≡", "\\propto" to "∝",
            "\\pm" to "±", "\\mp" to "∓", "\\times" to "×", "\\cdot" to "·", "\\div" to "÷",
            "\\infty" to "∞", "\\partial" to "∂", "\\nabla" to "∇",
            "\\int" to "∫", "\\sum" to "∑", "\\prod" to "∏",
            "\\alpha" to "α", "\\beta" to "β", "\\gamma" to "γ", "\\delta" to "δ", "\\Delta" to "Δ",
            "\\epsilon" to "ε", "\\varepsilon" to "ε", "\\theta" to "θ", "\\Theta" to "Θ",
            "\\lambda" to "λ", "\\mu" to "μ", "\\nu" to "ν", "\\pi" to "π", "\\Pi" to "Π",
            "\\rho" to "ρ", "\\sigma" to "σ", "\\Sigma" to "Σ", "\\tau" to "τ", "\\phi" to "φ",
            "\\Phi" to "Φ", "\\psi" to "ψ", "\\omega" to "ω", "\\Omega" to "Ω",
            "\\degree" to "°", "\\circ" to "°", "\\sin" to "sin", "\\cos" to "cos", "\\tan" to "tan",
            "\\log" to "log", "\\ln" to "ln", "\\lim" to "lim",
            "\\left" to "", "\\right" to "", "\\," to " ", "\\;" to " ", "\\quad" to "  "
        )
        for ((k, v) in replacements) {
            if (t.contains(k)) t = t.replace(k, v)
        }
        // Superscripts & subscripts: x^{2n} or x^2, v_{0} or v_1
        t = t.replace(Regex("""\^\{([^{}]+)\}""")) { toSuper(it.groupValues[1]) }
        t = t.replace(Regex("""\^([0-9a-zA-Z+\-])""")) { toSuper(it.groupValues[1]) }
        t = t.replace(Regex("""_\{([^{}]+)\}""")) { toSub(it.groupValues[1]) }
        t = t.replace(Regex("""_([0-9a-zA-Z])""")) { toSub(it.groupValues[1]) }
        return t
    }

    private fun buildRichFormattedText(raw: String): CharSequence {
        val sb = SpannableStringBuilder()
        val lines = raw.replace("\r\n", "\n").split("\n")
        for ((lineIdx, origLine) in lines.withIndex()) {
            if (lineIdx > 0) sb.append("\n")
            var line = origLine
            val isHeading = line.trimStart().startsWith("### ") || line.trimStart().startsWith("## ")
            if (isHeading) {
                line = line.trimStart().removePrefix("### ").removePrefix("## ").trim()
            } else if (line.trimStart().startsWith("- ") || line.trimStart().startsWith("* ")) {
                line = "• " + line.trimStart().drop(2)
            }

            // Handle block math $$...$$ or \[...\] cleanly
            val trimmed = line.trim()
            val isBlockMath = (trimmed.startsWith("$$") && trimmed.endsWith("$$") && trimmed.length > 4) ||
                (trimmed.startsWith("\\[") && trimmed.endsWith("\\]") && trimmed.length > 4)
            if (isBlockMath) {
                val inner = trimmed.removePrefix("$$").removeSuffix("$$").removePrefix("\\[").removeSuffix("\\]").trim()
                val pretty = "  " + convertLatexSymbolsToUnicode(inner).replace("⟪", "").replace("⟫", "") + "  "
                val st = sb.length
                sb.append(pretty)
                val en = sb.length
                sb.setSpan(ForegroundColorSpan(Color.parseColor("#F5D67B")), st, en, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(BackgroundColorSpan(Color.parseColor("#24D4AF37")), st, en, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(TypefaceSpan("monospace"), st, en, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(StyleSpan(Typeface.BOLD), st, en, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                continue
            }

            // Convert inline $...$ LaTeX segments first
            val lineStart = sb.length
            var processed = line.replace(Regex("""\$\$([^$]+)\$\$""")) { "⟪" + convertLatexSymbolsToUnicode(it.groupValues[1].trim()) + "⟫" }
            processed = processed.replace(Regex("""\$([^$\n]+)\$""")) { "⟪" + convertLatexSymbolsToUnicode(it.groupValues[1].trim()) + "⟫" }
            if (processed.contains("\\")) {
                processed = convertLatexSymbolsToUnicode(processed)
            }

            // Parse inline **bold**, `code`, and ⟪formula⟫
            val tokenRegex = Regex("""(\*\*[^*]+\*\*|`[^`]+`|⟪[^⟪⟫]+⟫)""")
            var cursor = 0
            for (m in tokenRegex.findAll(processed)) {
                if (m.range.first > cursor) {
                    sb.append(processed.substring(cursor, m.range.first))
                }
                val tok = m.value
                val st = sb.length
                when {
                    tok.startsWith("**") && tok.endsWith("**") -> {
                        sb.append(tok.substring(2, tok.length - 2))
                        sb.setSpan(StyleSpan(Typeface.BOLD), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        sb.setSpan(ForegroundColorSpan(Color.WHITE), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    tok.startsWith("`") && tok.endsWith("`") -> {
                        sb.append(" ${tok.substring(1, tok.length - 1)} ")
                        sb.setSpan(TypefaceSpan("monospace"), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        sb.setSpan(ForegroundColorSpan(Color.parseColor("#BAE6FD")), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        sb.setSpan(BackgroundColorSpan(Color.parseColor("#242B3E")), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    tok.startsWith("⟪") && tok.endsWith("⟫") -> {
                        val inner = tok.substring(1, tok.length - 1).replace("⟪", "").replace("⟫", "")
                        sb.append(" $inner ")
                        sb.setSpan(TypefaceSpan("monospace"), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        sb.setSpan(StyleSpan(Typeface.BOLD), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        sb.setSpan(ForegroundColorSpan(Color.parseColor("#FDE68A")), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        sb.setSpan(BackgroundColorSpan(Color.parseColor("#26D4AF37")), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    else -> sb.append(tok)
                }
                cursor = m.range.last + 1
            }
            if (cursor < processed.length) {
                sb.append(processed.substring(cursor))
            }

            if (isHeading && sb.length > lineStart) {
                sb.setSpan(StyleSpan(Typeface.BOLD), lineStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(RelativeSizeSpan(1.08f), lineStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(ForegroundColorSpan(Color.parseColor("#F5D67B")), lineStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        return sb
    }

    // ================= SMART MULTI-MODEL ROUTER & LARGE ACTION SYSTEM =================

    private fun selectSmartGroqModelForTask(
        ep: NovaAiApiEndpoint,
        userMessage: String,
        attachedTrack: NovaTrack?
    ): Pair<String, String> {
        val configured = ep.model.trim().ifBlank { "openai/gpt-oss-120b" }
        val isGroq = ep.baseUrl.contains("groq.com", ignoreCase = true)
        if (!isGroq) return configured to "Configured"

        val low = userMessage.lowercase(Locale.ENGLISH).trim()
        val words = low.split(Regex("\\s+")).filter { it.isNotBlank() }

        val needsDeepThinking = attachedTrack != null || listOf(
            "suggest", "recommend", "similar", "jaise", "songs", "vibe", "mood", "playlist",
            "explain", "meaning", "lyrics", "derivation", "formula", "solve", "physics", "math", "chem", "proof", "code"
        ).any { low.contains(it) }

        val isQuickChat = !needsDeepThinking && words.size <= 5
        return when {
            needsDeepThinking -> configured to "Pro Brain"
            isQuickChat -> "llama-3.1-8b-instant" to "Fast"
            else -> "openai/gpt-oss-20b" to "Smart"
        }
    }

    private fun buildRichNovaAiSystemPrompt(appCtx: Context, attachedTrack: NovaTrack?): String {
        val prefs = PrefsManager(appCtx)
        val userName = try { WidgetRefreshHelper.resolveFullUserName(appCtx, prefs) } catch (_: Throwable) { "Dost" }
        val plan = try { NovaPremiumSystem.getMusicPlan(appCtx) } catch (_: Throwable) { "free" }
        val planName = try { NovaPremiumSystem.getPlanDisplayName(plan) } catch (_: Throwable) { "Free" }
        val audioTag = try { NovaPremiumSystem.getAudioQualityShortTag(appCtx) } catch (_: Throwable) { "SD 96k" }

        // EXACT verified numbers (ZERO hallucination!)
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
            append("Reply naturally in the user's language (Romanized Hinglish, Hindi, or English). Be direct, witty, helpful, and NEVER robotic or preachy.\n\n")
            append("=== LIVE USER CONTEXT (EXACT FACTS — NEVER CONTRADICT OR GUESS!) ===\n")
            append("User Name: $userName\n")
            append("Active Plan: $planName ($audioTag, Lifetime)\n")
            append("Downloads Quota: $dlExact\n")
            append("Stories Quota TODAY (EXACT): Used=$storyUsed, DailyLimit=$storyLimit, RemainingLeft=$storyLeft (Say EXACTLY '$storyLeft story/stories bachi hain' out of $storyLimit!)\n")
            if (lp != null) append("Music Taste: Primary=${lp.primaryLanguage}, Mood=${NovaSpotifyTasteEngine.moodLabel(NovaSpotifyTasteEngine.getActiveMoodCode(appCtx))}\n")
            append("User Custom Playlists: $plSummary\n")
            append("Currently Playing Song: ${if (cur != null) "${cur.title} by ${cur.artist}" else "Nothing playing right now"}\n")
            if (attachedTrack != null) append("Attached Song In Chat: ${attachedTrack.title} by ${attachedTrack.artist}\n")
            append("Recent 5 Songs: $recentStr\n\n")
            append("=== CRITICAL RULES ===\n")
            append("1. NEVER say 'song is not available in our streaming catalog' or tell the user to go to Spotify/Apple/YouTube Music! You do NOT check the catalog yourself — the NovaMusic app searches the live catalog automatically when you put songs in \"songs\" or use action PLAY_SONG / SHARE_SONG!\n")
            append("2. When user asks for a song (e.g. 'guzarish song dena', 'kesariya play karo'), ALWAYS include that song in \"songs\":[{\"title\":\"Exact Song Name\",\"artist\":\"Singer\"}] and set \"action\":\"RECOMMEND_SONGS\" (or \"PLAY_SONG\" if they explicitly say play/chalao).\n")
            append("3. When user asks for a share link / share card of their current, attached, or named song, set \"action\":\"SHARE_SONG\", \"target\":\"exact song title\" (or empty to use attached/current song), and include interactive buttons [{\"type\":\"SHARE_SONG\",\"label\":\"Share Song\"},{\"type\":\"COPY_LINK\",\"label\":\"Copy Link\"}].\n")
            append("4. When user asks about plans, limits, upgrade, downloads, or stories remaining, report the EXACT numbers above and include button {\"type\":\"VIEW_PLANS\",\"label\":\"View Plans\"}.\n")
            append("5. For study/math/physics/chemistry questions, use clean Markdown (**bold**, bullet points) and LaTeX (e.g. \$E = mc^2\$, \\boxed{F = ma}, \\frac{a}{b}).\n\n")
            append("=== STRICT JSON OUTPUT FORMAT ===\n")
            append("Return ONLY valid JSON with these exact keys:\n")
            append("{\"reply\":\"your natural helpful reply\",\"action\":\"NONE\",\"target\":\"\",\"buttons\":[],\"songs\":[]}\n")
            append("Valid actions: NONE, RECOMMEND_SONGS, PLAY_SONG, ADD_QUEUE, SHARE_SONG, SHOW_PLAYLISTS, OPEN_PLAYLIST, OPEN_PLANS, OPEN_FRIENDS, OPEN_STORY.\n")
            append("Valid button types in \"buttons\": VIEW_PLANS, SHARE_SONG, COPY_LINK, ADD_STORY, OPEN_PLAYLIST, OPEN_FRIENDS.\n")
            append("Each song in \"songs\": {\"title\":\"Exact Song Title\",\"artist\":\"Primary Singer\"} (1 to 6 songs).")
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

    private fun normalizeButtons(rawButtons: List<NovaAiActionChip>): List<NovaAiActionChip> {
        val seen = LinkedHashSet<String>()
        val out = mutableListOf<NovaAiActionChip>()
        for (b in rawButtons) {
            val k = "${b.type}|${b.target.lowercase(Locale.ENGLISH)}"
            if (seen.add(k)) out.add(b)
        }
        return out.take(4)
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
            mainHandler.post { onResult(NovaAiAssistantReply("Kuch poochho bhai — gaane, share link, plan, ya padhai ke baare me kuch bhi!")) }
            return
        }

        val cfg = NovaMusicEngine.getActiveAiLyricsConfig(appCtx)
        val endpoints = NovaMusicEngine.getOrderedAiEndpointsForAssistant(cfg)
        if (!cfg.enabled || endpoints.isEmpty()) {
            mainHandler.post {
                onResult(
                    NovaAiAssistantReply(
                        replyText = "Nova AI abhi configured nahi hai. Admin panel me API key save kar do.",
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
            var lastErr = "Nova AI abhi busy hai, ek second baad phir try karo."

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
                            if (isReasoning) put("max_completion_tokens", 1200) else put("max_tokens", 1000)
                            if (lowM.contains("gpt-oss")) put("reasoning_effort", "low")
                            put("messages", messagesArr)
                        }
                        val endpointUrl = ep.baseUrl.trimEnd('/') + "/chat/completions"
                        conn = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = 9000
                            readTimeout = 20000
                            doOutput = true
                            setRequestProperty("Authorization", "Bearer ${ep.apiKey}")
                            setRequestProperty("Content-Type", "application/json")
                            setRequestProperty("Accept", "application/json")
                            setRequestProperty("User-Agent", "NovaPulse/15.0")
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
            } catch (_: Throwable) {
                replyText = rawContent
                    .replace(Regex("""<think>[\s\S]*?</think>""", RegexOption.IGNORE_CASE), "")
                    .trim()
            }

            if (replyText.isBlank()) replyText = "Done bhai! Neeche check kar."

            val lowPrompt = promptMsg.lowercase(Locale.ENGLISH)
            val lowReply = replyText.lowercase(Locale.ENGLISH)

            // Guard against accidental LLM "not available in catalog" hallucination!
            val llmWronglyRefused = lowReply.contains("not available in our streaming catalog") ||
                lowReply.contains("streaming catalog mein available nahi") ||
                lowReply.contains("spotify, apple music")

            // Smart Intent Post-Processing so actions & buttons ALWAYS work reliably!
            val asksShareLink = listOf("share link", "link share", "link de", "link do", "share kar", "song ka link", "iska link").any { lowPrompt.contains(it) }
            val asksPlanOrQuota = listOf("plan", "limit", "story", "stories", "download", "upgrade", "premium", "ultra", "pro", "kitni bachi", "kitna bacha").any { lowPrompt.contains(it) }
            val asksSongDirectly = listOf("song dena", "song de", "gaana de", "gaana suna", "play ", "chalao", "suna do").any { lowPrompt.contains(it) }

            val activeSongRef = attachedTrack ?: NovaMusicEngine.currentTrack

            // 1. Exact Quota Correction Guard (never let LLM output contradictory story counts!)
            if (lowPrompt.contains("story") || lowPrompt.contains("stories") || lowPrompt.contains("limit") || lowPrompt.contains("plan")) {
                val sUsed = NovaPremiumSystem.getStoriesPostedToday(appCtx)
                val sLim = NovaPremiumSystem.getDailyStoryLimit(appCtx)
                val sLeft = (sLim - sUsed).coerceAtLeast(0)
                if (lowPrompt.contains("story") || lowPrompt.contains("stories")) {
                    // Check if LLM contradicted exact remaining count
                    val wrongCount = !replyText.contains("$sLeft") || (replyText.contains("$sLim/$sLim") && sLeft > 0)
                    if (wrongCount) {
                        val word = if (sLeft == 1) "story bachi hai" else "stories bachi hain"
                        replyText = "Aaj ke liye teri **$sLeft $word** ($sUsed/$sLim used — **${NovaPremiumSystem.getPlanDisplayName(NovaPremiumSystem.getMusicPlan(appCtx))}**)."
                    }
                }
                if (asksPlanOrQuota) {
                    parsedButtons.add(NovaAiActionChip("VIEW_PLANS", "View Plans"))
                }
            }

            // 2. Verify & fetch real playable songs from live JioSaavn catalog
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
                // Extract clean song name from user's prompt & search catalog live!
                val cleanedSongQ = promptMsg
                    .replace(Regex("""(?i)\b(song|gaana|gana|dena|de do|dedo|suna do|sunao|chalao|play|batao|bata|mujhe|yaar|mera|mere|ka|ki|ke|nam|naam)\b"""), " ")
                    .replace(Regex("""\s+"""), " ").trim()
                if (cleanedSongQ.length >= 2) {
                    val hits = NovaMusicEngine.searchCatalogTracksListSync(appCtx, cleanedSongQ, 4)
                    for (t in hits) verifiedTracks[t.id] = t
                    if (verifiedTracks.isNotEmpty() && llmWronglyRefused) {
                        replyText = "Ye le bhai, **$cleanedSongQ** mil gaya — neeche se seedha play ya share kar le!"
                    }
                } else if (activeSongRef != null && llmWronglyRefused) {
                    verifiedTracks[activeSongRef.id] = activeSongRef
                    replyText = "Abhi **${activeSongRef.title}** (${activeSongRef.artist}) active hai — neeche se play ya share kar le!"
                }
            }

            // 3. Share Song / Share Link Smart Buttons
            if (asksShareLink || action == "SHARE_SONG") {
                val shareTargetTrack = verifiedTracks.values.firstOrNull() ?: activeSongRef
                if (shareTargetTrack != null) {
                    if (verifiedTracks.isEmpty()) verifiedTracks[shareTargetTrack.id] = shareTargetTrack
                    if (llmWronglyRefused) {
                        replyText = "Ye le **${shareTargetTrack.title}** ka share option — neeche **Share** ya **Copy Link** daba de!"
                    }
                    parsedButtons.add(0, NovaAiActionChip("SHARE_SONG", "Share", shareTargetTrack.title))
                    parsedButtons.add(1, NovaAiActionChip("COPY_LINK", "Copy Link", shareTargetTrack.title))
                } else if (llmWronglyRefused) {
                    replyText = "Abhi koi song play ya attach nahi hai bhai — jis song ka link chahiye uska naam likh de, turant bana dunga!"
                }
            }

            if (action == "OPEN_PLANS") parsedButtons.add(NovaAiActionChip("VIEW_PLANS", "View Plans"))
            if (action == "OPEN_FRIENDS") parsedButtons.add(NovaAiActionChip("OPEN_FRIENDS", "Open Friend Zone"))
            if (action == "OPEN_STORY") parsedButtons.add(NovaAiActionChip("ADD_STORY", "Add Story", target))
            if (action == "OPEN_PLAYLIST" && target.isNotBlank()) {
                parsedButtons.add(NovaAiActionChip("OPEN_PLAYLIST", "Open $target", target))
            }

            val finalReply = NovaAiAssistantReply(
                replyText = replyText,
                action = action,
                actionTarget = target,
                buttons = normalizeButtons(parsedButtons),
                songs = verifiedTracks.values.toList(),
                modelUsed = usedModel,
                routeReason = usedRoute
            )
            mainHandler.post { onResult(finalReply) }
        }
    }

    // ================= LOCAL PERSISTENCE (WITH ATTACHED SONG CARD + SMART BUTTONS) =================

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
            val raw = ctx.applicationContext.getSharedPreferences(NOVA_AI_CHAT_PREFS, Context.MODE_PRIVATE)
                .getString("msgs_json", "[]") ?: "[]"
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
                        buttons = btns,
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
        aiExec.execute {
            try {
                val arr = JSONArray()
                for (m in trimmed) {
                    val sArr = JSONArray()
                    for (t in m.songs.take(6)) sArr.put(trackToJson(t))
                    val bArr = JSONArray()
                    for (b in m.buttons.take(4)) {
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
                        put("action", m.action)
                        put("actionTarget", m.actionTarget)
                    })
                }
                app.getSharedPreferences(NOVA_AI_CHAT_PREFS, Context.MODE_PRIVATE)
                    .edit().putString("msgs_json", arr.toString()).apply()
            } catch (_: Throwable) {}
        }
    }

    // ================= WHATSAPP-STYLE FULL-SCREEN KEYBOARD-AWARE NOVA AI CHAT UI =================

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

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        var attachedSong: NovaTrack? = initialTrack
        val messages = loadChatHistory(activity)
        if (messages.isEmpty()) {
            messages.add(
                NovaAiUiMessage(
                    isUser = false,
                    text = "Hey! Main **Nova AI** hoon. Mujhse songs, share links, playlists, apna plan, ya padhai ke formulas/doubts kuch bhi poochh le."
                )
            )
        }

        // Full-Screen WhatsApp-Style Root Container (IME-aware so keyboard NEVER hides typing bar!)
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#080A10"))
            fitsSystemWindows = true
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        // 1. CLEAN PRO HEADER: [ <- ] [ Nova AI Emblem ] [ Nova AI / Live "Nova AI is thinking..." ] [ Clear ] [ Close ]
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#11141D"))
                setStroke(dp(1), Color.parseColor("#24D4AF37"))
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        val btnBack = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(9) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1AFFFFFF")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                setImageDrawable(AiGlyph("back", Color.WHITE))
            })
            setOnClickListener { dlg.dismiss() }
        }
        springTap(btnBack, 0.88f)

        val ivEmb = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
            setImageDrawable(createNovaAiEmblemDrawable())
        }
        val headCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        headCol.addView(TextView(activity).apply {
            text = "Nova AI"
            setTextColor(Color.WHITE); textSize = 17f; setTypeface(null, Typeface.BOLD)
        })
        val defaultSubText = "Online • Songs, Links, Plans & Study"
        val tvHeaderSub = TextView(activity).apply {
            text = defaultSubText
            setTextColor(Color.parseColor("#9DA3B4"))
            textSize = 11.2f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        headCol.addView(tvHeaderSub)

        val btnClear = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1AFFFFFF")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                setImageDrawable(AiGlyph("trash", Color.parseColor("#FCA5A5")))
            })
        }
        springTap(btnClear, 0.88f)
        header.addView(btnBack); header.addView(ivEmb); header.addView(headCol); header.addView(btnClear)
        root.addView(header)

        // 2. MESSAGES SCROLL AREA (Always resizes smoothly above keyboard like WhatsApp!)
        val msgScroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val msgCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(14))
        }
        msgScroll.addView(msgCol)
        root.addView(msgScroll)

        // Auto-scroll chat to bottom whenever keyboard opens / height shrinks!
        msgScroll.addOnLayoutChangeListener { _, _, _, _, bottom, _, _, _, oldBottom ->
            if (bottom < oldBottom) {
                msgScroll.post { msgScroll.fullScroll(View.FOCUS_DOWN) }
            }
        }

        // 3. RICH ATTACHED SONG CARD PREVIEW ABOVE INPUT (Replaces ugly tiny text strip!)
        val attachCardHost = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#0D1018"))
            setPadding(dp(12), dp(8), dp(12), dp(4))
        }
        root.addView(attachCardHost)

        // 4. WHATSAPP-STYLE COMPOSER DOCK (Zero suggestion pills!)
        val inputDock = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#11141D"))
                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            setPadding(dp(12), dp(9), dp(10), dp(11))
        }
        val etPrompt = EditText(activity).apply {
            hint = if (attachedSong != null) "Write a message about ${attachedSong!!.title}..." else "Message Nova AI..."
            setHintTextColor(Color.parseColor("#7D8597"))
            setTextColor(Color.WHITE); textSize = 14.2f; maxLines = 4
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(Color.parseColor("#191D2A"))
                setStroke(dp(1), Color.parseColor("#2EFFFFFF"))
            }
            setPadding(dp(15), dp(10), dp(15), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val btnSend = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#D4AF37")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                setImageDrawable(AiGlyph("send", Color.parseColor("#0B0C10")))
            })
        }
        springTap(btnSend, 0.88f)
        inputDock.addView(etPrompt); inputDock.addView(btnSend)
        root.addView(inputDock)

        // Ensure Android 11-15 edge-to-edge IME insets push composer cleanly above keyboard!
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(0, sys.top, 0, maxOf(ime.bottom, sys.bottom))
            if (ime.bottom > 0) {
                msgScroll.post { msgScroll.fullScroll(View.FOCUS_DOWN) }
            }
            WindowInsetsCompat.CONSUMED
        }

        // Reusable clean Song Card builder (used for preview, user bubble, and AI recommendations!)
        fun buildCompactSongCard(
            t: NovaTrack,
            showShareArrow: Boolean = true,
            onRemovePreview: (() -> Unit)? = null
        ): LinearLayout {
            val sCard = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#161A26"))
                    setStroke(dp(1), Color.parseColor("#44D4AF37"))
                }
                setPadding(dp(8), dp(7), dp(8), dp(7))
                if (onRemovePreview == null) {
                    setOnClickListener {
                        Toast.makeText(activity, "Playing ${t.title}...", Toast.LENGTH_SHORT).show()
                        onPlaySong(t)
                    }
                }
            }
            val ivArt = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(10) }
                scaleType = ImageView.ScaleType.CENTER_CROP
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(9).toFloat()) }
                }
                clipToOutline = true
            }
            if (!t.artworkUrl.isNullOrBlank()) {
                Glide.with(activity).load(t.artworkUrl).override(96, 96).centerCrop().into(ivArt)
            } else {
                ivArt.setBackgroundColor(Color.parseColor("#23283A"))
                ivArt.setImageDrawable(AiGlyph("headphones", Color.parseColor("#D4AF37")))
            }
            val scCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
            }
            scCol.addView(TextView(activity).apply {
                text = t.title; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            scCol.addView(TextView(activity).apply {
                text = t.artist.ifBlank { "NovaMusic" }; setTextColor(Color.parseColor("#9DA3B4")); textSize = 10.8f
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            sCard.addView(ivArt); sCard.addView(scCol)

            if (onRemovePreview != null) {
                val btnRm = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22FFFFFF")) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(12), dp(12), Gravity.CENTER)
                        setImageDrawable(AiGlyph("close", Color.WHITE))
                    })
                    setOnClickListener { onRemovePreview() }
                }
                sCard.addView(btnRm)
            } else {
                val bPlay = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { if (showShareArrow) marginEnd = dp(6) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1ED760")) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER)
                        setImageDrawable(AiGlyph("play", Color.BLACK))
                    })
                    setOnClickListener { onPlaySong(t) }
                }
                sCard.addView(bPlay)
                if (showShareArrow) {
                    val bShare = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22FFFFFF")) }
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                            setImageDrawable(AiGlyph("share_arrow", Color.parseColor("#F5D67B")))
                        })
                        setOnClickListener {
                            NovaLiveHub.openQuickSongShareSheet(activity, t, onPlaySong, onOpenPlaylist)
                        }
                    }
                    sCard.addView(bShare)
                }
            }
            return sCard
        }

        fun refreshAttachedPreview() {
            attachCardHost.removeAllViews()
            val curAtt = attachedSong
            if (curAtt == null) {
                attachCardHost.visibility = View.GONE
                etPrompt.hint = "Message Nova AI..."
                return
            }
            attachCardHost.visibility = View.VISIBLE
            etPrompt.hint = "Add a message or tap Send..."
            val preview = buildCompactSongCard(curAtt, showShareArrow = false) {
                attachedSong = null
                refreshAttachedPreview()
            }
            attachCardHost.addView(preview)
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

        fun handleActionChipClick(msg: NovaAiUiMessage, chip: NovaAiActionChip) {
            when (chip.type) {
                "VIEW_PLANS" -> {
                    NovaPremiumSystem.openPremiumPlansDialog(activity)
                }
                "SHARE_SONG" -> {
                    val trk = resolveTrackForChip(msg, chip.target)
                    if (trk != null) {
                        NovaLiveHub.openQuickSongShareSheet(activity, trk, onPlaySong, onOpenPlaylist)
                    } else {
                        Toast.makeText(activity, "Play or attach a song first!", Toast.LENGTH_SHORT).show()
                    }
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
                    } else {
                        Toast.makeText(activity, "No song found to copy link!", Toast.LENGTH_SHORT).show()
                    }
                }
                "ADD_STORY" -> {
                    val trk = resolveTrackForChip(msg, chip.target)
                    if (trk != null) {
                        NovaLiveHub.openSongShareAndStoryStudio(activity, trk, initialMode = "STORY")
                    } else {
                        Toast.makeText(activity, "Play a song first to add Story!", Toast.LENGTH_SHORT).show()
                    }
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
                        dlg.dismiss()
                        onOpenPlaylist(pl)
                    } else {
                        Toast.makeText(activity, "Open Your Library -> My Playlists!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        // Animated Header "Nova AI is thinking..." ticker
        var isThinking = false
        var thinkingTick = 0
        val thinkingAnim = object : Runnable {
            override fun run() {
                if (!dlg.isShowing || !isThinking) return
                val dots = when (thinkingTick++ % 4) { 0 -> ""; 1 -> "."; 2 -> ".."; else -> "..." }
                tvHeaderSub.text = "Nova AI is thinking$dots"
                tvHeaderSub.setTextColor(Color.parseColor("#F5D67B"))
                mainHandler.postDelayed(this, 340L)
            }
        }
        fun setHeaderThinking(active: Boolean) {
            isThinking = active
            mainHandler.removeCallbacks(thinkingAnim)
            if (active) {
                thinkingTick = 0
                mainHandler.post(thinkingAnim)
            } else {
                tvHeaderSub.text = defaultSubText
                tvHeaderSub.setTextColor(Color.parseColor("#9DA3B4"))
            }
        }

        var activeTypewriterTask: Runnable? = null

        fun renderAllMessages(animateLastAi: Boolean = false) {
            if (!dlg.isShowing || activity.isFinishing || activity.isDestroyed) return
            activeTypewriterTask?.let { mainHandler.removeCallbacks(it) }
            msgCol.removeAllViews()

            messages.forEachIndexed { idx, m ->
                val wrap = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = if (m.isUser) Gravity.END else Gravity.START
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(10)
                    }
                }

                val bubble = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(18).toFloat()
                        setColor(if (m.isUser) Color.parseColor("#1D2538") else Color.parseColor("#121622"))
                        setStroke(dp(1), if (m.isUser) Color.parseColor("#447DD3FC") else Color.parseColor("#2AFFFFFF"))
                    }
                    setPadding(dp(13), dp(10), dp(13), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        if (!m.isUser && (m.songs.isNotEmpty() || m.buttons.isNotEmpty())) LinearLayout.LayoutParams.MATCH_PARENT else ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }

                // User's shared full Song Card right inside their bubble!
                if (m.isUser && m.attachedSong != null) {
                    val uSongCard = buildCompactSongCard(m.attachedSong, showShareArrow = false).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(246), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            if (m.text.isNotBlank()) bottomMargin = dp(8)
                        }
                    }
                    bubble.addView(uSongCard)
                }

                // Clean message text (ZERO noisy "NOVA AI • Smart Action" header!)
                if (m.text.isNotBlank()) {
                    val tvBody = TextView(activity).apply {
                        setTextColor(Color.WHITE)
                        textSize = 14f
                        setLineSpacing(dp(3).toFloat(), 1.14f)
                        if (m.isUser) maxWidth = dp(264)
                    }
                    bubble.addView(tvBody)

                    val isLastAi = animateLastAi && !m.isUser && idx == messages.lastIndex
                    if (isLastAi && m.text.length > 6) {
                        val fullFormatted = buildRichFormattedText(m.text)
                        var pos = 0
                        val total = fullFormatted.length
                        val step = (total / 26).coerceIn(2, 10)
                        val r = object : Runnable {
                            override fun run() {
                                if (!dlg.isShowing) return
                                pos = (pos + step).coerceAtMost(total)
                                tvBody.text = fullFormatted.subSequence(0, pos)
                                if (pos < total) {
                                    mainHandler.postDelayed(this, 18L)
                                } else {
                                    msgScroll.post { msgScroll.fullScroll(View.FOCUS_DOWN) }
                                }
                            }
                        }
                        activeTypewriterTask = r
                        mainHandler.post(r)
                    } else {
                        tvBody.text = if (m.isUser) m.text else buildRichFormattedText(m.text)
                    }
                }

                // Playable Song Cards inside AI Reply
                if (!m.isUser && m.songs.isNotEmpty()) {
                    val songsBox = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            topMargin = dp(10)
                        }
                    }
                    for (t in m.songs) {
                        val sc = buildCompactSongCard(t, showShareArrow = true).apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                bottomMargin = dp(7)
                            }
                        }
                        songsBox.addView(sc)
                    }
                    bubble.addView(songsBox)
                }

                // User's Custom Playlists inline if action == SHOW_PLAYLISTS
                if (!m.isUser && m.action == "SHOW_PLAYLISTS") {
                    val pls = NovaSpotifyTasteEngine.getUserPlaylists(activity)
                    if (pls.isNotEmpty()) {
                        val plBox = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
                        }
                        for (pl in pls.take(6)) {
                            plBox.addView(TextView(activity).apply {
                                text = "${pl.name}  •  ${pl.tracks.size} songs"
                                setTextColor(Color.parseColor("#BAE6FD")); textSize = 12.2f; setTypeface(null, Typeface.BOLD)
                                background = GradientDrawable().apply {
                                    cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#1838BDF8")); setStroke(dp(1), Color.parseColor("#4438BDF8"))
                                }
                                setPadding(dp(12), dp(8), dp(12), dp(8))
                                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
                                setOnClickListener {
                                    if (onOpenPlaylist != null) { dlg.dismiss(); onOpenPlaylist(pl) }
                                }
                            })
                        }
                        bubble.addView(plBox)
                    }
                }

                // Smart Interactive Action Buttons + Clean Copy Text Button on every AI bubble!
                if (!m.isUser) {
                    val actionsRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }

                    for (chip in m.buttons) {
                        val (iconKind, tintCol, bgCol) = when (chip.type) {
                            "VIEW_PLANS" -> Triple("crown", Color.parseColor("#0B0C10"), Color.parseColor("#FACC15"))
                            "SHARE_SONG" -> Triple("share_arrow", Color.parseColor("#0B0C10"), Color.parseColor("#D4AF37"))
                            "COPY_LINK" -> Triple("link", Color.WHITE, Color.parseColor("#1F2638"))
                            "ADD_STORY" -> Triple("story_plus", Color.parseColor("#F5D67B"), Color.parseColor("#1F2638"))
                            else -> Triple("share_arrow", Color.WHITE, Color.parseColor("#1F2638"))
                        }
                        val pill = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                            background = GradientDrawable().apply {
                                cornerRadius = dp(14).toFloat()
                                setColor(bgCol)
                                if (bgCol == Color.parseColor("#1F2638")) setStroke(dp(1), Color.parseColor("#44D4AF37"))
                            }
                            setPadding(dp(11), dp(6), dp(12), dp(6))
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

                    // Always include crisp Copy Text button on AI messages
                    if (m.text.isNotBlank()) {
                        val copyBtn = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                            background = GradientDrawable().apply {
                                cornerRadius = dp(14).toFloat()
                                setColor(Color.parseColor("#16FFFFFF"))
                                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                            }
                            setPadding(dp(10), dp(6), dp(10), dp(6))
                            setOnClickListener {
                                val cleanCopy = convertLatexSymbolsToUnicode(m.text)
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
                            text = "Copy"; setTextColor(Color.parseColor("#CBD5E1")); textSize = 11f; setTypeface(null, Typeface.BOLD)
                        })
                        springTap(copyBtn, 0.90f)
                        actionsRow.addView(copyBtn)
                    }

                    bubble.addView(HorizontalScrollView(activity).apply {
                        isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            topMargin = dp(9)
                        }
                        addView(actionsRow)
                    })
                }

                wrap.addView(bubble)
                msgCol.addView(wrap)
            }
            msgScroll.post { msgScroll.fullScroll(View.FOCUS_DOWN) }
        }

        fun submitPrompt(rawPrompt: String) {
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
            renderAllMessages(false)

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
                        action = reply.action,
                        actionTarget = reply.actionTarget
                    )
                )
                saveChatHistory(activity, messages)
                renderAllMessages(animateLastAi = true)

                if (reply.action == "PLAY_SONG" && reply.songs.isNotEmpty()) {
                    onPlaySong(reply.songs.first())
                } else if (reply.action == "ADD_QUEUE" && reply.songs.isNotEmpty()) {
                    val pos = NovaSpotifyTasteEngine.addToQueue(reply.songs.first())
                    Toast.makeText(activity, "Queued #$pos • ${reply.songs.first().title}", Toast.LENGTH_SHORT).show()
                }
            }
        }

        btnSend.setOnClickListener { submitPrompt(etPrompt.text.toString()) }
        btnClear.setOnClickListener {
            messages.clear()
            messages.add(NovaAiUiMessage(isUser = false, text = "Chat fresh kar diya! Ab bolo kya chahiye?"))
            saveChatHistory(activity, messages)
            renderAllMessages(false)
        }

        dlg.setOnDismissListener {
            activeTypewriterTask?.let { mainHandler.removeCallbacks(it) }
            setHeaderThinking(false)
        }

        renderAllMessages(false)
        dlg.setContentView(root)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.parseColor("#080A10")))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
        }
        dlg.show()
    }
}
