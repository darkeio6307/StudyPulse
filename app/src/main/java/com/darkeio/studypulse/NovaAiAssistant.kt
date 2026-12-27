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
import android.content.Intent
import android.net.Uri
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
import android.os.Build
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.view.inputmethod.InputMethodManager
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
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import android.view.animation.LinearInterpolator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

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
    val errorMsg: String? = null,
    val roomInviteCode: String = "",
    val roomInviteName: String = ""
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
                "external_link" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(14.5f, 5f); lineTo(19f, 5f); lineTo(19f, 9.5f)
                        moveTo(19f, 5f); lineTo(11f, 13f)
                    }, stroke)
                    canvas.drawPath(Path().apply {
                        moveTo(18f, 13f); lineTo(18f, 18.2f)
                        quadTo(18f, 19f, 17.2f, 19f); lineTo(5.8f, 19f)
                        quadTo(5f, 19f, 5f, 18.2f); lineTo(5f, 6.8f)
                        quadTo(5f, 6f, 5.8f, 6f); lineTo(11f, 6f)
                    }, stroke)
                }
                "globe" -> {
                    canvas.drawCircle(12f, 12f, 8.2f, stroke)
                    canvas.drawOval(RectF(8.2f, 3.8f, 15.8f, 20.2f), stroke)
                    canvas.drawLine(4.2f, 9.2f, 19.8f, 9.2f, stroke)
                    canvas.drawLine(4.2f, 14.8f, 19.8f, 14.8f, stroke)
                }
                "grid" -> {
                    canvas.drawRoundRect(RectF(4.8f, 4.8f, 10.6f, 10.6f), 1.8f, 1.8f, stroke)
                    canvas.drawRoundRect(RectF(13.4f, 4.8f, 19.2f, 10.6f), 1.8f, 1.8f, stroke)
                    canvas.drawRoundRect(RectF(4.8f, 13.4f, 10.6f, 19.2f), 1.8f, 1.8f, stroke)
                    canvas.drawRoundRect(RectF(13.4f, 13.4f, 19.2f, 19.2f), 1.8f, 1.8f, stroke)
                }
                "clock_hud" -> {
                    canvas.drawCircle(12f, 12.6f, 7.6f, stroke)
                    canvas.drawLine(9.5f, 3.6f, 14.5f, 3.6f, stroke)
                    canvas.drawLine(12f, 12.6f, 12f, 8.8f, stroke)
                    canvas.drawLine(12f, 12.6f, 15.2f, 14.2f, stroke)
                }
                "verified_circle" -> {
                    canvas.drawCircle(12f, 12f, 8.4f, stroke)
                    canvas.drawPath(Path().apply { moveTo(8.2f, 12.2f); lineTo(10.8f, 14.8f); lineTo(15.8f, 9.4f) }, stroke)
                }
                "shield" -> {
                    val sh = Path().apply {
                        moveTo(12f, 3.2f)
                        lineTo(18.8f, 5.8f)
                        lineTo(18.8f, 11.4f)
                        cubicTo(18.8f, 15.8f, 15.8f, 19.0f, 12f, 20.8f)
                        cubicTo(8.2f, 19.0f, 5.2f, 15.8f, 5.2f, 11.4f)
                        lineTo(5.2f, 5.8f)
                        close()
                    }
                    canvas.drawPath(sh, stroke)
                    canvas.drawPath(Path().apply { moveTo(9.0f, 12.1f); lineTo(11.1f, 14.2f); lineTo(15.3f, 9.8f) }, stroke)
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
        // Convert standard LaTeX delimiters \[...\] -> $$...$$ and \(...\) -> $...$ BEFORE symbol passes
        out = out.replace(Regex("""\\\[([\s\S]*?)\\\]""")) { " \$\$${it.groupValues[1].trim()}\$\$ " }
        out = out.replace(Regex("""\\\(([\s\S]*?)\\\)""")) { "\$${it.groupValues[1].trim()}\$" }
        out = out.replace("\\[", "$$").replace("\\]", "$$").replace("\\(", "$").replace("\\)", "$")
        // Run 4 times for nested \text / \ce / \xrightarrow / \frac / \sqrt / \boxed
        repeat(4) {
            out = out.replace(Regex("""\\text\{([^{}]+)\}""")) { it.groupValues[1] }
            out = out.replace(Regex("""\\textbf\{([^{}]+)\}""")) { it.groupValues[1] }
            out = out.replace(Regex("""\\textit\{([^{}]+)\}""")) { it.groupValues[1] }
            out = out.replace(Regex("""\\mathsf\{([^{}]+)\}""")) { it.groupValues[1] }
            out = out.replace(Regex("""\\mathbf\{([^{}]+)\}""")) { it.groupValues[1] }
            out = out.replace(Regex("""\\mathrm\{([^{}]+)\}""")) { it.groupValues[1] }
            out = out.replace(Regex("""\\ce\{([^{}]+)\}""")) { it.groupValues[1] }
            out = out.replace(Regex("""\\xrightarrow\[([^\]]*)\]\{([^{}]*)\}""")) { m ->
                val below = m.groupValues[1].trim()
                val above = m.groupValues[2].trim()
                val lbl = listOf(above, below).filter { it.isNotBlank() }.joinToString(", ")
                if (lbl.isNotBlank()) " —($lbl)→ " else " → "
            }
            out = out.replace(Regex("""\\xrightarrow\{([^{}]*)\}""")) { m ->
                val above = m.groupValues[1].trim()
                if (above.isNotBlank()) " —($above)→ " else " → "
            }
            out = out.replace(Regex("""\\xrightarrow\[([^\]]*)\]""")) { m ->
                val below = m.groupValues[1].trim()
                if (below.isNotBlank()) " —($below)→ " else " → "
            }
            out = out.replace(Regex("""\\xleftarrow\[([^\]]*)\]\{([^{}]*)\}""")) { m ->
                val below = m.groupValues[1].trim()
                val above = m.groupValues[2].trim()
                val lbl = listOf(above, below).filter { it.isNotBlank() }.joinToString(", ")
                if (lbl.isNotBlank()) " ←($lbl)— " else " ← "
            }
            out = out.replace(Regex("""\\xleftarrow\{([^{}]*)\}""")) { m ->
                val above = m.groupValues[1].trim()
                if (above.isNotBlank()) " ←($above)— " else " ← "
            }
            out = out.replace(Regex("""\\boxed\{([^{}]+)\}""")) { "⟪ ${it.groupValues[1].trim()} ⟫" }
            out = out.replace(Regex("""\\[dt]?frac\{([^{}]+)\}\{([^{}]+)\}""")) { "(${it.groupValues[1].trim()}) / (${it.groupValues[2].trim()})" }
            out = out.replace(Regex("""\\sqrt\[([^\]]+)\]\{([^{}]+)\}""")) { m ->
                val deg = m.groupValues[1].trim()
                val rad = m.groupValues[2].trim()
                when (deg) {
                    "3" -> "∛($rad)"
                    "4" -> "∜($rad)"
                    else -> "${toSuper(deg)}√($rad)"
                }
            }
            out = out.replace(Regex("""\\sqrt\{([^{}]+)\}""")) { "√(${it.groupValues[1].trim()})" }
            out = out.replace(Regex("""\\vec\{([^{}]+)\}""")) { "${it.groupValues[1]}⃗" }
            out = out.replace(Regex("""\\hat\{([^{}]+)\}""")) { "${it.groupValues[1]}̂" }
            out = out.replace(Regex("""\\bar\{([^{}]+)\}""")) { "${it.groupValues[1]}̄" }
        }

        val replacements = listOf(
            "\\rightleftharpoons" to "⇌", "\\leftrightharpoons" to "⇌",
            "\\Longrightarrow" to "⇒", "\\Longleftarrow" to "⇐", "\\Longleftrightarrow" to "⇔",
            "\\longrightarrow" to "→", "\\longleftarrow" to "←",
            "\\rightarrow" to "→", "\\leftarrow" to "←",
            "\\uparrow" to "↑", "\\downarrow" to "↓",
            "\\times" to "×", "\\cdot" to "·", "\\div" to "÷", "\\pm" to "±", "\\mp" to "∓",
            "\\leq" to "≤", "\\le" to "≤", "\\geq" to "≥", "\\ge" to "≥", "\\neq" to "≠", "\\ne" to "≠",
            "\\approx" to "≈", "\\equiv" to "≡", "\\propto" to "∝", "\\infty" to "∞",
            "\\to" to "→", "\\Rightarrow" to "⇒", "\\Leftarrow" to "⇐", "\\Leftrightarrow" to "⇔",
            "\\degree" to "°", "^\\circ" to "°", "\\circ" to "°",
            "\\triangle" to "△", "\\Delta" to "Δ",
            "\\alpha" to "α", "\\beta" to "β", "\\gamma" to "γ", "\\delta" to "δ",
            "\\theta" to "θ", "\\lambda" to "λ", "\\mu" to "μ", "\\pi" to "π", "\\rho" to "ρ",
            "\\sigma" to "σ", "\\Sigma" to "Σ", "\\omega" to "ω", "\\Omega" to "Ω", "\\phi" to "φ",
            "\\varepsilon" to "ε", "\\epsilon" to "ε", "\\eta" to "η", "\\tau" to "τ",
            "\\int" to "∫", "\\sum" to "∑", "\\partial" to "∂", "\\nabla" to "∇", "\\angle" to "∠",
            "\\perp" to "⊥", "\\parallel" to "∥", "\\notin" to "∉", "\\in" to "∈", "\\subset" to "⊂",
            "\\cup" to "∪", "\\cap" to "∩", "\\forall" to "∀", "\\exists" to "∃",
            "\\therefore" to "∴", "\\because" to "∵", "\\ldots" to "…", "\\cdots" to "⋯", "\\dots" to "…",
            "\\left" to "", "\\right" to "", "\\qquad" to "   ", "\\quad" to "  ",
            "\\," to " ", "\\;" to " ", "\\:" to " ", "\\!" to "", "\\{" to "{", "\\}" to "}", "\\ " to " "
        )
        for ((k, v) in replacements) out = out.replace(k, v)

        out = out.replace(Regex("""\^\{([^{}]+)\}""")) { toSuper(it.groupValues[1]) }
        out = out.replace(Regex("""\^([0-9n+-])""")) { toSuper(it.groupValues[1]) }
        out = out.replace(Regex("""_\{([^{}]+)\}""")) { toSub(it.groupValues[1]) }
        out = out.replace(Regex("""_([0-9])""")) { toSub(it.groupValues[1]) }
        out = out.replace(Regex(""" {2,}"""), " ")
        return out
    }

    private fun cleanFormulaTextForPill(raw: String): String {
        var s = convertLatexSymbolsToUnicode(raw).trim()
        while (s.startsWith("$$") && s.endsWith("$$") && s.length > 4) s = s.substring(2, s.length - 2).trim()
        while (s.startsWith("$") && s.endsWith("$") && s.length > 2) s = s.substring(1, s.length - 1).trim()
        return s.replace("$$", "").replace("$", "").trim()
    }

    private fun resolvePillColors(tone: String, lightMode: Boolean = false): Triple<Int, Int, Int> {
        val t = tone.lowercase(Locale.ENGLISH)
        if (lightMode) {
            return when (t) {
                "green", "success", "active", "positive", "done", "emerald" ->
                    Triple(Color.parseColor("#DCFCE7"), Color.parseColor("#86EFAC"), Color.parseColor("#15803D"))
                "red", "danger", "critical", "error", "crimson", "before" ->
                    Triple(Color.parseColor("#FEE2E2"), Color.parseColor("#FCA5A5"), Color.parseColor("#B91C1C"))
                "amber", "orange", "warn", "warning", "important" ->
                    Triple(Color.parseColor("#FEF3C7"), Color.parseColor("#FCD34D"), Color.parseColor("#B45309"))
                "gold", "pro", "vip", "ultra", "premium" ->
                    Triple(Color.parseColor("#FEF3C7"), Color.parseColor("#F59E0B"), Color.parseColor("#92400E"))
                "purple", "creative", "violet" ->
                    Triple(Color.parseColor("#F3E8FF"), Color.parseColor("#D8B4FE"), Color.parseColor("#7E22CE"))
                "blue", "sky", "info", "verified", "fast", "frost", "ready" ->
                    Triple(Color.parseColor("#E0F2FE"), Color.parseColor("#7DD3FC"), Color.parseColor("#0369A1"))
                else ->
                    Triple(Color.parseColor("#F1F5F9"), Color.parseColor("#CBD5E1"), Color.parseColor("#334155"))
            }
        }
        return when (t) {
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
    }

    private fun isCurrencyDollarSegment(content: String): Boolean {
        if (content.isEmpty()) return true
        if (content.first().isWhitespace() || content.last().isWhitespace()) return true
        if (content.any { it in "=+-*/^_\\→⇌αβγθλμπσΩΔ√⟪" }) return false
        return Regex("""^\d[\d,.]*(?:\s+(?:and|or|to|per|–|-)\s+.*)?$""", RegexOption.IGNORE_CASE).matches(content)
    }

    private fun buildRichFormattedText(raw: String, density: Float, lightMode: Boolean = false): CharSequence {
        // Protect inline code spans from LaTeX mutation + collapse multi-line \[...\] / $$...$$ safely
        val codeStash = ArrayList<String>()
        var protectedRaw = Regex("""`([^`\n]+)`""").replace(raw) { m ->
            val key = "\uE000CODE${codeStash.size}\uE001"
            codeStash.add(m.groupValues[1])
            key
        }
        protectedRaw = protectedRaw.replace(Regex("""\\\[([\s\S]*?)\\\]""")) { m ->
            val inner = m.groupValues[1].replace("\n", " ").trim()
            "\n\$\$${inner}\$\$\n"
        }
        protectedRaw = protectedRaw.replace(Regex("""\$\$([\s\S]*?)\$\$""")) { m ->
            val inner = m.groupValues[1].replace("\n", " ").trim()
            "\$\$${inner}\$\$"
        }
        var text = convertLatexSymbolsToUnicode(protectedRaw)
        codeStash.forEachIndexed { idx, codeVal ->
            text = text.replace("\uE000CODE${idx}\uE001", "`$codeVal`")
        }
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
                sb.setSpan(ForegroundColorSpan(Color.parseColor(if (lightMode) "#1D4ED8" else "#F5D67B")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(RelativeSizeSpan(1.09f), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                continue
            }
            if (trimmed == "---" || trimmed == "***") {
                val s = sb.length
                sb.append("──────────────────")
                sb.setSpan(ForegroundColorSpan(Color.parseColor(if (lightMode) "#220F172A" else "#33FFFFFF")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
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
                            val (bg, stroke, fg) = resolvePillColors(tone, lightMode)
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
                            sb.setSpan(BackgroundColorSpan(Color.parseColor(if (lightMode) "#E0F2FE" else "#2238BDF8")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            sb.setSpan(ForegroundColorSpan(Color.parseColor(if (lightMode) "#0369A1" else "#BAE6FD")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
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
                            sb.setSpan(BackgroundColorSpan(Color.parseColor(if (lightMode) "#FEF3C7" else "#2AD4AF37")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            sb.setSpan(ForegroundColorSpan(Color.parseColor(if (lightMode) "#B45309" else "#FDE68A")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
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
                            sb.setSpan(ForegroundColorSpan(if (lightMode) Color.parseColor("#0F172A") else Color.WHITE), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            i = end + 2
                        } else {
                            sb.append(line[i]); i++
                        }
                    }
                    // Italic *...* (cleanly renders *Movie Name* without ugly raw asterisks!)
                    line[i] == '*' && !line.startsWith("**", i) -> {
                        val end = line.indexOf('*', i + 1)
                        if (end > i + 1 && !line.substring(i + 1, end).startsWith(" ")) {
                            val inner = line.substring(i + 1, end)
                            val s = sb.length
                            sb.append(inner)
                            sb.setSpan(StyleSpan(Typeface.ITALIC), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            sb.setSpan(ForegroundColorSpan(Color.parseColor(if (lightMode) "#334155" else "#E2E8F0")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            i = end + 1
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
                            sb.setSpan(ForegroundColorSpan(Color.parseColor(if (lightMode) "#64748B" else "#94A3B8")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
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
                            sb.setSpan(BackgroundColorSpan(Color.parseColor(if (lightMode) "#E2E8F0" else "#24FFFFFF")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            sb.setSpan(ForegroundColorSpan(Color.parseColor(if (lightMode) "#0369A1" else "#7DD3FC")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            sb.setSpan(TypefaceSpan("monospace"), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            i = end + 1
                        } else {
                            sb.append(line[i]); i++
                        }
                    }
                    // Inline math $...$ (currency-safe!)
                    line[i] == '$' -> {
                        val end = line.indexOf('$', i + 1)
                        val candidate = if (end > i + 1) line.substring(i + 1, end) else ""
                        if (end > i + 1 && !candidate.contains("  ") && !isCurrencyDollarSegment(candidate)) {
                            val inner = candidate.trim()
                            val s = sb.length
                            sb.append(inner)
                            sb.setSpan(ForegroundColorSpan(Color.parseColor(if (lightMode) "#0369A1" else "#BAE6FD")), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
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

        // 3. Auto-Upgrade Key: Value bullet lists (e.g. "• Vibe: ...", "- Vocals: ...") into native KV Rich Cards
        if (outBlocks.length() == 0) {
            val kvLineRegex = Regex("""^(?:[-*•]|\d+[.)])\s+\*{0,2}([^:*\n]{2,28})\*{0,2}\s*:\s*(.+)$""")
            val kvMatches = mutableListOf<Pair<Int, Pair<String, String>>>()
            keptLines.forEachIndexed { lineIdx, lineStr ->
                val m = kvLineRegex.matchEntire(lineStr.trim())
                if (m != null) {
                    val k = m.groupValues[1].replace("*", "").trim()
                    val v = m.groupValues[2].replace(Regex("""^\*{1,2}|\*{1,2}$"""), "").trim()
                    if (k.isNotBlank() && v.isNotBlank()) {
                        kvMatches.add(lineIdx to (k to v))
                    }
                }
            }
            if (kvMatches.size >= 2) {
                val matchedIdxSet = kvMatches.map { it.first }.toHashSet()
                val kvItems = JSONArray()
                for ((_, pair) in kvMatches.take(8)) {
                    kvItems.put(JSONObject().apply {
                        put("k", pair.first)
                        put("v", pair.second)
                    })
                }
                outBlocks.put(JSONObject().apply {
                    put("type", "kv")
                    put("title", "Quick Breakdown")
                    put("items", kvItems)
                })
                val remaining = keptLines.filterIndexed { i, _ -> i !in matchedIdxSet }
                return remaining.joinToString("\n").trim() to outBlocks
            }
        }

        return keptLines.joinToString("\n").trim() to outBlocks
    }

    // ================= NOVA AI v4.0 REBUILT BRAIN: KNOWLEDGE BASE + INTENT ROUTER + GROQ ENGINE =================

    private enum class UserLang { DEVANAGARI, HINGLISH, ENGLISH }

    private enum class NovaIntent {
        OWNER_DEVELOPER,
        POLICY_PRIVACY_TERMS,
        APP_INFO,
        ACCOUNT_PROFILE,
        PLANS_PRICING_QUOTA,
        PLAYLISTS_VIEW,
        EXAM_SCHEDULE,
        CASUAL_GREETING,
        LLM_FULL_BRAIN
    }

    private fun detectUserLanguage(raw: String): UserLang {
        if (raw.any { it in '\u0900'..'\u097F' }) return UserLang.DEVANAGARI
        val low = " " + raw.lowercase(Locale.ENGLISH).replace(Regex("""[^\p{L}\p{N}\s]"""), " ") + " "
        val hinglishCues = listOf(
            " kya ", " hai ", " hain ", " bhai ", " kaise ", " kaisa ", " kaisi ", " kaun ", " kisne ",
            " mera ", " meri ", " mere ", " tera ", " teri ", " tere ", " tum ", " tumhara ", " mujhe ",
            " bata ", " batao ", " kar ", " karo ", " nahi ", " nhi ", " wala ", " wali ", " wagera ",
            " wagarah ", " chahiye ", " dena ", " dedo ", " sunao ", " chalao ", " bajao ", " kab ",
            " kyu ", " kyon ", " sahi ", " accha ", " acha ", " mast ", " thik ", " theek ", " haal ",
            " yaar ", " dost ", " kitna ", " kitni ", " kitne ", " abhi ", " yahan ", " sab ", " pura ",
            " bhi ", " toh ", " bachi ", " bacha ", " dikhao ", " dikha ", " konsa ", " kaunsa ",
            " shukriya ", " namaste ", " salam ", " bana ", " banaya ", " malik ", " bare ", " baare ",
            " mein ", " me ", " pe ", " par ", " ke ", " ki ", " ka ", " ko ", " se ", " ho ", " hun ", " hoon "
        )
        val strongHinglish = listOf(
            " kya ", " hai ", " hain ", " bhai ", " kaise ", " kaisa ", " kaun ", " kisne ",
            " mera ", " meri ", " tera ", " teri ", " tumhara ", " mujhe ", " bata ", " batao ",
            " nahi ", " nhi ", " wagera ", " chahiye ", " sunao ", " chalao ", " bajao ", " kab ",
            " kyu ", " kyon ", " accha ", " acha ", " mast ", " thik ", " theek ", " haal ",
            " yaar ", " dost ", " kitna ", " kitni ", " kitne ", " dikhao ", " konsa ", " kaunsa ",
            " shukriya ", " namaste ", " banaya ", " malik ", " baare ", " bachi ", " bacha ", " hoon ", " hun "
        )
        if (strongHinglish.any { low.contains(it) }) return UserLang.HINGLISH
        val cueHits = hinglishCues.count { low.contains(it) }
        return if (cueHits >= 2) UserLang.HINGLISH else UserLang.ENGLISH
    }

    private fun buildAuthoritativeNovaPulseKnowledgeBlock(): String = """
=== AUTHORITATIVE NOVAPULSE ENCYCLOPEDIA (100% OFFICIAL TRUTH — NEVER CONTRADICT!) ===
1. IDENTITY & OWNERSHIP:
   - App Name: NovaPulse (Android package: com.darkeio.studypulse, Platform: Android 8.0+, 144Hz Ready, Free · Zero Ads).
   - Founder, Owner & Lead Developer: Mohammad Arshad (@Dark_eio), independent developer from Uttar Pradesh, India.
   - Official Website: https://getnovapulse.vercel.app
   - UP Board Quiz Arena: https://getnovapulse.vercel.app/quiz.html
   - Premium UPI Checkout: https://getnovapulse.vercel.app/novamusic-premium.html
   - NEVER claim "I don't have an owner", "just a team of developers", "made by OpenAI/Meta/Groq", or "no owner". Nova AI is built into NovaPulse by Mohammad Arshad (@Dark_eio).

2. CORE MODULES & FEATURES:
   - NovaMusic Studio: Ad-free online streaming + offline local MP3 player, Smart Taste Engine, AI Lyrics Search (Genius + LRCLIB + Web + AI), Custom Playlists, 24H Music Stories, Friend Zone (5-digit UID, live listening, Local-First Private Chat with @NovaAI mentions), Live Synced Music Rooms, Quick Share Sheet (WhatsApp/Telegram/Instagram/Nova AI/Copy Link).
   - PYQ & Study Hub: UP Board Class 12 PYQ PDFs (year & subject organized), Native HD PDF Reader with per-PDF study timer, Class 12 Formula Bank, Rough Scratchpad, UP Board Quiz Arena, Exam Schedule & Past Schedules Archive.
   - 36 Glass Widgets (100% FREE FOREVER): Clocks, Dynamic Island, Google Search Dock, Weather, Exam Countdown, Motion Polaroid Widget (Photo/GIF/Video), Color Wheel & Custom Watermark — ALL 36 widgets are completely FREE.
   - Focus & HUD: Floating Pill Overlay (study/music HUD over apps), 24H Live Exam Alerts, Satellite Weather & AQI, Night Shield.

3. NOVAMUSIC LIFETIME PLANS & EXACT PRICING (ONE-TIME PAYMENT — ZERO MONTHLY RECURRING!):
   - Free (₹0): 96 kbps SD audio, 1 Music Story/day, offline downloads locked, ALL 36 widgets & Study/PYQ features 100% FREE.
   - Nova Lite (₹49 Lifetime): 160 kbps High audio, 5 offline downloads/week, 2 Stories/day, Blue Verified badge.
   - Nova Plus (₹99 Lifetime): 320 kbps HD audio, 15 offline downloads/week, 3 Stories/day, Edit Profile (Name & Photo), Blue Verified badge.
   - Nova Pro (₹499 Lifetime): 320 kbps HD audio, 35 offline downloads/week, 4 Stories/day, Friend Zone + Join Live Rooms + Special Profile Tags, Gold Verified badge.
   - Nova Ultra (₹9,999 Lifetime): 320 kbps Ultra HD + Studio FX, UNLIMITED offline downloads, 5 Stories/day, Host/Create/Lock Live Rooms + Exclusive Rare/Custom Tags, Red Verified badge.
   - Weekly download quotas reset every Monday. Daily story quotas reset at midnight.

4. PRIVACY POLICY, DATA SAFETY & TERMS OF USE:
   - Zero Ads & Zero Data Selling: NovaPulse has ZERO third-party ads and NEVER sells or rents user data.
   - Local-First Private Friend Chat: Direct 1-on-1 friend messages are stored ONLY on the user's phone (local storage). Messages pass briefly through an ephemeral Firebase delivery bridge and are immediately deleted from Firebase the instant they are delivered — ZERO cloud chat history!
   - Per-Account Isolation: Switching Google accounts keeps Nova AI chats, playlists, likes, and friend data strictly isolated per UID.
   - Cloud Data Stored (Minimal & Functional): Google Sign-In identity (name/email/photo), 5-digit Friend UID & live presence, Premium plan & Lifafa gift receipts, shared songs/playlists/24H stories, Live Rooms state, and cloud PYQs/notices.
   - Permissions Used Transparently: Notifications (exam alerts, payment approvals, room invites), Storage/Media (reading user's PDFs/MP3s & saving offline songs to Music/NovaPulse), Display Over Apps (optional Floating Pill HUD), Usage Access (optional local study timer tracking), Location (optional live weather, IP fallback works without GPS).
   - Payments & Terms: Payments are manual UPI transfers verified via 12-digit UTR by Admin; once approved, lifetime plan + animated Golden Lifafa activates immediately. Users can Unfriend or Block anyone anytime in Friend Zone. Educational PYQs & notes are strictly for personal study preparation.
""".trimIndent()

    private fun classifyNovaIntent(rawMsg: String, attachedTrack: NovaTrack?): NovaIntent {
        val clean = rawMsg.trim()
        val low = clean.lowercase(Locale.ENGLISH)
        val norm = low.replace(Regex("""[^\p{L}\p{N}\s]"""), " ").replace(Regex("""\s+"""), " ").trim()
        val words = norm.split(" ").filter { it.isNotBlank() }
        val wc = words.size

        if (attachedTrack != null) return NovaIntent.LLM_FULL_BRAIN

        // Reject deterministic shortcut if user is asking a multi-topic / study / song-play combined question
        val asksPlaySong = Regex("""(?i)\b(play|chalao|bajao|sunao|song|gaana|gana|lyrics|lyric|room|dj)\b""").containsMatchIn(norm)
        val asksMathStudy = listOf(
            "math", "physics", "chemistry", "formula", "derive", "derivation", "numerical",
            "equation", "integral", "matrix", "vector", "theorem", "proof", "code", "kotlin", "python"
        ).any { norm.contains(it) }

        // 1. OWNER / DEVELOPER IDENTITY (HIGHEST PRIORITY — NEVER let LLM deny owner!)
        val ownerPatterns = listOf(
            "who is your owner", "your owner", "who owns you", "who owns novapulse", "who owns nova",
            "who made you", "who created you", "who built you", "who built novapulse", "who made novapulse",
            "your creator", "your developer", "who is developer", "developer info", "about developer",
            "official developer", "owner info", "owner kaun", "malik kaun", "creator kaun", "developer kaun",
            "tumhara owner", "tera owner", "tumhara malik", "tera malik", "kisne banaya", "banane wala",
            "founder of novapulse", "novapulse owner", "novapulse developer", "novapulse founder",
            "who is dark eio", "who is arshad", "mohammad arshad"
        )
        if (!asksMathStudy && !asksPlaySong && (ownerPatterns.any { norm.contains(it) } || norm == "owner" || norm == "developer" || norm == "creator" || norm == "founder")) {
            if (wc <= 14) return NovaIntent.OWNER_DEVELOPER
        }

        // 2. PRIVACY POLICY, TERMS, DATA SAFETY, PERMISSIONS & REFUND POLICY
        val policyPatterns = listOf(
            "privacy policy", "privacy", "policy", "terms", "terms of service", "terms and conditions",
            "data safety", "data safe", "data policy", "chat safe", "chat save", "cloud history",
            "cloud me save", "kya data", "data leta", "secure hai", "safe hai", "refund policy",
            "refund", "app rules", "community rules", "permissions", "permission kyu", "ads aate", "zero ads"
        )
        if (!asksMathStudy && !asksPlaySong && policyPatterns.any { norm.contains(it) } && wc <= 16) {
            return NovaIntent.POLICY_PRIVACY_TERMS
        }

        // 3. APP INFO / FEATURES (Explicitly NEVER confused with User Account Info!)
        val explicitlyNotAccount = norm.contains("not my account") || norm.contains("account nahi") || norm.contains("meri nahi")
        val appInfoPatterns = listOf(
            "app info", "about app", "about this app", "about novapulse", "novapulse info", "novapulse app",
            "app details", "app features", "app specs", "app ke bare", "app ke baare", "is app ke",
            "ye app kya", "novapulse kya hai", "novapulse features", "features of novapulse", "kya kya feature"
        )
        if (!asksMathStudy && !asksPlaySong && (explicitlyNotAccount || appInfoPatterns.any { norm.contains(it) }) && wc <= 14) {
            return NovaIntent.APP_INFO
        }

        // 4. USER'S OWN ACCOUNT / PROFILE SUMMARY (Only when explicitly asking about themselves!)
        val selfAccountPatterns = listOf(
            "about me", "my account", "my profile", "my info", "my details", "my uid", "my id",
            "meri info", "mera account", "mera profile", "meri details", "mera uid", "meri id", "mere bare", "mere baare"
        )
        if (!explicitlyNotAccount && !asksMathStudy && !asksPlaySong && selfAccountPatterns.any { norm.contains(it) } && wc <= 10) {
            return NovaIntent.ACCOUNT_PROFILE
        }

        // 5. PLANS, PRICING & QUOTA (Downloads / Stories / Upgrade / Compare Plans)
        val planPatterns = listOf(
            "my plan", "mera plan", "active plan", "subscription", "all plans", "plan price", "plans price",
            "pricing", "plan comparison", "compare plans", "premium plans", "kitne ka", "upgrade",
            "story limit", "stories left", "kitni story", "story bachi", "download limit", "downloads left",
            "kitne download", "download bacha", "nova lite", "nova plus", "nova pro", "nova ultra", "lifafa"
        )
        if (!asksMathStudy && !asksPlaySong && (planPatterns.any { norm.contains(it) } || norm == "plan" || norm == "plans" || norm == "premium") && wc <= 14) {
            return NovaIntent.PLANS_PRICING_QUOTA
        }

        // 6. USER PLAYLISTS VIEW
        val playlistViewPatterns = listOf(
            "my playlist", "my playlists", "meri playlist", "mere playlists", "show playlist", "show playlists", "playlists dikhao"
        )
        if (!asksPlaySong && (playlistViewPatterns.any { norm.contains(it) } || norm == "playlists") && wc <= 8) {
            return NovaIntent.PLAYLISTS_VIEW
        }

        // 7. LIVE EXAM SCHEDULE & COUNTDOWN
        val examPatterns = listOf(
            "exam date", "datesheet", "date sheet", "exam schedule", "exam kab", "next paper", "agla paper",
            "pre board", "preboard", "board exam kab", "kitne din bache", "exam countdown", "mera exam"
        )
        if (!asksMathStudy && !asksPlaySong && examPatterns.any { norm.contains(it) } && wc <= 12) {
            return NovaIntent.EXAM_SCHEDULE
        }

        // 8. SHORT CASUAL GREETINGS / ACKNOWLEDGMENTS (0ms warm dost reply, zero dumb echo & zero random cards!)
        val exactGreetings = setOf(
            "hi", "hii", "hiii", "hello", "hey", "heyy", "yo", "sup", "wassup", "namaste", "salam", "assalamualaikum",
            "kaise ho", "kaise ho bhai", "tum kaise ho", "kya haal hai", "kya hal hai", "kya haal", "kaisa hai", "aur batao",
            "how are you", "how r u", "how are u", "what s up", "whats up", "sab thik", "sab theek",
            "good morning", "good afternoon", "good evening", "good night", "gm", "gn",
            "thanks", "thank you", "thx", "shukriya", "dhanyawad", "ok", "okay", "okk", "thik hai", "theek hai", "nice", "mast", "awesome", "cool"
        )
        val strippedGreetingNorm = norm
            .replace(Regex("""^(hi+|hello+|hey+|yo+|bro|bhai|yaar|dost|namaste|salam)\s+"""), "")
            .replace(Regex("""\s+(bro|bhai|yaar|dost|ji)$"""), "")
            .trim()
        if (wc <= 6 && (norm in exactGreetings || strippedGreetingNorm in exactGreetings)) {
            return NovaIntent.CASUAL_GREETING
        }

        return NovaIntent.LLM_FULL_BRAIN
    }

    private fun buildDeterministicIntentReply(appCtx: Context, intent: NovaIntent, rawMsg: String, lang: UserLang): NovaAiAssistantReply? {
        val low = rawMsg.lowercase(Locale.ENGLISH)
        val prefs = PrefsManager(appCtx)
        val userName = try { WidgetRefreshHelper.resolveFullUserName(appCtx, prefs) } catch (_: Throwable) { "Dost" }
        val uid5 = try { NovaFriendZone.getMyFriendCode(appCtx) } catch (_: Throwable) { "-----" }

        return when (intent) {
            NovaIntent.OWNER_DEVELOPER -> {
                val reply = when (lang) {
                    UserLang.DEVANAGARI -> "NovaPulse और मुझे **Mohammad Arshad (@Dark_eio)** ने बनाया है भाई—नीचे ऑफिशियल डेवलपर कार्ड देख ले!"
                    UserLang.HINGLISH -> "NovaPulse aur mujhe **Mohammad Arshad (@Dark_eio)** ne banaya hai bhai—neeche official developer card dekh le!"
                    UserLang.ENGLISH -> "NovaPulse & Nova AI are founded, built, and owned by **Mohammad Arshad (@Dark_eio)**."
                }
                NovaAiAssistantReply(
                    replyText = reply,
                    richBlocksJson = JSONArray().put(JSONObject().put("type", "developer_info")).toString(),
                    routeReason = "Instant Identity"
                )
            }

            NovaIntent.POLICY_PRIVACY_TERMS -> {
                val asksChat = low.contains("chat") || low.contains("message") || low.contains("cloud")
                val asksRefund = low.contains("refund") || low.contains("payment") || low.contains("upi") || low.contains("paisa")
                val asksPerm = low.contains("permission")
                val reply = when {
                    asksChat -> when (lang) {
                        UserLang.DEVANAGARI -> "तेरी Friend Chat **100% लोकल-फर्स्ट** है—मैसेज सिर्फ तेरे फोन में सेव होते हैं और डिलीवर होते ही Firebase ब्रिज से तुरंत डिलीट हो जाते हैं (ज़ीरो क्लाउड चैट हिस्ट्री)!"
                        UserLang.HINGLISH -> "Teri Friend Chat **100% Local-First** hai bhai—messages sirf phone me save hote hain aur deliver hote hi Firebase bridge se turant delete ho jaate hain (zero cloud chat history)!"
                        UserLang.ENGLISH -> "Your Friend Chat is **100% Local-First**—messages stay on your device and are immediately deleted from the ephemeral Firebase bridge right after delivery (zero cloud chat history)."
                    }
                    asksRefund -> when (lang) {
                        UserLang.DEVANAGARI -> "NovaMusic प्लान्स **वन-टाइम Lifetime** हैं (कोई मंथली ऑटो-डेबिट नहीं)। 12-डिजिट UTR से Admin वेरिफिकेशन के बाद प्लान तुरंत एक्टिवेट होता है, और सभी 36 विजेट्स व स्टडी टूल्स हमेशा 100% फ्री हैं।"
                        UserLang.HINGLISH -> "NovaMusic ke saare plans **one-time Lifetime** hain (koi monthly auto-debit nahi). 12-digit UTR verify hote hi plan + Golden Lifafa turant milta hai, aur saare 36 widgets + PYQ Hub hamesha 100% Free hain."
                        UserLang.ENGLISH -> "All NovaMusic plans are **one-time Lifetime** memberships (zero recurring auto-debit) verified manually via 12-digit UPI UTR. All 36 widgets and Study/PYQ features remain 100% Free forever."
                    }
                    asksPerm -> when (lang) {
                        UserLang.DEVANAGARI -> "NovaPulse सिर्फ ज़रूरी परमिशन ही लेता है—Storage (PDFs/MP3s), Overlay (वैकल्पिक Floating Pill), Notifications (एग्ज़ाम/पेमेंट अलर्ट) और Location (वैकल्पिक मौसम)।"
                        UserLang.HINGLISH -> "NovaPulse sirf kaam ki permissions hi maangta hai—Storage (tere PDFs/MP3s ke liye), Overlay (optional Floating Pill), Notifications (Exam/Payment alerts), aur Location (optional Weather)."
                        UserLang.ENGLISH -> "NovaPulse only requests functional permissions: Storage (local PDFs/MP3s), Overlay (optional Floating Pill), Notifications (Exam/Payment alerts), and optional Location for Weather."
                    }
                    else -> when (lang) {
                        UserLang.DEVANAGARI -> "ये रही **NovaPulse की पूरी Privacy Policy और Terms**—ज़ीरो ऐड्स, लोकल-फर्स्ट प्राइवेट चैट और पूरी डेटा ट्रांसपेरेंसी!"
                        UserLang.HINGLISH -> "Ye le bhai **NovaPulse ki puri Privacy Policy & Terms**—Zero Ads, Local-First Private Chat, aur full data safety ek card me!"
                        UserLang.ENGLISH -> "Here's the complete **NovaPulse Privacy Policy & Terms of Use**—Zero Ads, Local-First Private Chat, and full data transparency."
                    }
                }
                NovaAiAssistantReply(
                    replyText = reply,
                    richBlocksJson = JSONArray().put(JSONObject().put("type", "policy_info")).toString(),
                    routeReason = "Instant Policy"
                )
            }

            NovaIntent.APP_INFO -> {
                val reply = when (lang) {
                    UserLang.DEVANAGARI -> "ये रही **NovaPulse** ऐप की पूरी जानकारी—ज़ीरो-ऐड्स म्यूज़िक, क्लास 12 स्टडी हब और 36 ग्लास विजेट्स एक ही ऐप में!"
                    UserLang.HINGLISH -> "Ye le bhai **NovaPulse** app ki puri info—Zero-Ads NovaMusic, Class 12 Study/PYQ Hub aur 36 Glass Widgets ek hi app me!"
                    UserLang.ENGLISH -> "Here's the complete overview of **NovaPulse**—ad-free music, Class 12 PYQ & study tools, and 36 glass widgets in one 144Hz-ready app."
                }
                NovaAiAssistantReply(
                    replyText = reply,
                    richBlocksJson = JSONArray().put(JSONObject().put("type", "app_info")).toString(),
                    routeReason = "Instant App Info"
                )
            }

            NovaIntent.ACCOUNT_PROFILE -> {
                val plan = NovaPremiumSystem.getMusicPlan(appCtx)
                val planName = NovaPremiumSystem.getPlanDisplayName(plan)
                val audioTag = NovaPremiumSystem.getAudioQualityShortTag(appCtx)
                val dlLim = NovaPremiumSystem.getWeeklyDownloadLimit(plan)
                val dlUsed = NovaPremiumSystem.getWeeklyDownloadsUsed(appCtx)
                val dlVal = when {
                    dlLim <= 0 -> "Locked (Lite+)"
                    dlLim == Int.MAX_VALUE -> "Unlimited"
                    else -> "${(dlLim - dlUsed).coerceAtLeast(0)} / $dlLim left"
                }
                val sUsed = NovaPremiumSystem.getStoriesPostedToday(appCtx)
                val sLim = NovaPremiumSystem.getDailyStoryLimit(appCtx)
                val lp = try { NovaSpotifyTasteEngine.getLanguageProfile(appCtx) } catch (_: Throwable) { null }
                val tasteTxt = if (lp != null) "${lp.primaryLanguage}, ${NovaSpotifyTasteEngine.moodLabel(NovaSpotifyTasteEngine.getActiveMoodCode(appCtx))}" else "Hindi"

                val kvItems = JSONArray().apply {
                    put(JSONObject().put("k", "Name").put("v", userName))
                    put(JSONObject().put("k", "5-Digit UID").put("v", uid5).put("pill", "blue"))
                    put(JSONObject().put("k", "Active Plan").put("v", "$planName ($audioTag)").put("pill", if (plan == NovaPremiumSystem.TIER_FREE) "neutral" else "gold"))
                    put(JSONObject().put("k", "Downloads Quota").put("v", dlVal).put("pill", if (dlLim > 0) "green" else "amber"))
                    put(JSONObject().put("k", "Stories Today").put("v", "$sUsed / $sLim used").put("pill", "blue"))
                    put(JSONObject().put("k", "Music Taste").put("v", tasteTxt).put("pill", "green"))
                }
                val blk = JSONArray().put(JSONObject().put("type", "kv").put("title", "Your Account Overview").put("items", kvItems))
                val reply = when (lang) {
                    UserLang.DEVANAGARI -> "ये रहा तेरे अकाउंट का लाइव स्नैपशॉट, **$userName**!"
                    UserLang.HINGLISH -> "Ye le **$userName**, tere account ka live snapshot!"
                    UserLang.ENGLISH -> "Hey **$userName**, here's your live account overview!"
                }
                NovaAiAssistantReply(replyText = reply, richBlocksJson = blk.toString(), routeReason = "Instant Account")
            }

            NovaIntent.PLANS_PRICING_QUOTA -> {
                val plan = NovaPremiumSystem.getMusicPlan(appCtx)
                val planName = NovaPremiumSystem.getPlanDisplayName(plan)
                val sUsed = NovaPremiumSystem.getStoriesPostedToday(appCtx)
                val sLim = NovaPremiumSystem.getDailyStoryLimit(appCtx)
                val sLeft = (sLim - sUsed).coerceAtLeast(0)
                val dlLim = NovaPremiumSystem.getWeeklyDownloadLimit(plan)
                val dlUsed = NovaPremiumSystem.getWeeklyDownloadsUsed(appCtx)
                val dlLeftTxt = when {
                    dlLim <= 0 -> "Locked (Nova Lite ₹49 se unlock)"
                    dlLim == Int.MAX_VALUE -> "Unlimited"
                    else -> "${(dlLim - dlUsed).coerceAtLeast(0)}/$dlLim bache hain"
                }

                val blocks = JSONArray().put(JSONObject().put("type", "subscription"))
                val wantsTable = listOf("all plans", "price", "pricing", "kitne ka", "compare", "lite", "plus", "pro", "ultra", "upgrade").any { low.contains(it) }
                if (wantsTable) {
                    blocks.put(JSONObject().apply {
                        put("type", "table")
                        put("title", "NovaMusic Lifetime Plans")
                        put("pill", "gold:One-Time")
                        put("headers", JSONArray(listOf("Plan", "Price", "Audio", "DL / Wk", "Stories")))
                        put("rows", JSONArray().apply {
                            put(JSONArray(listOf("Free", "₹0", "96k SD", "—", "1/day")))
                            put(JSONArray(listOf("Lite", "₹49", "160k", "5", "2/day")))
                            put(JSONArray(listOf("Plus", "₹99", "320k HD", "15", "3/day")))
                            put(JSONArray(listOf("Pro", "₹499", "320k HD", "35", "4/day")))
                            put(JSONArray(listOf("Ultra", "₹9,999", "Ultra HD", "Unlimited", "5/day")))
                        })
                    })
                }
                val reply = when {
                    low.contains("story") || low.contains("stories") -> when (lang) {
                        UserLang.DEVANAGARI -> "आज के लिए तेरी **$sLeft स्टोरी** बची हैं ($sUsed/$sLim उपयोग — **$planName**)।"
                        UserLang.HINGLISH -> "Aaj ke liye teri **$sLeft stories** bachi hain ($sUsed/$sLim used — **$planName**)."
                        UserLang.ENGLISH -> "You have **$sLeft stories remaining** today ($sUsed/$sLim used on **$planName**)."
                    }
                    low.contains("download") -> when (lang) {
                        UserLang.DEVANAGARI -> "तेरा **$planName** प्लान एक्टिव है—इस हफ्ते का डाउनलोड कोटा: **$dlLeftTxt**।"
                        UserLang.HINGLISH -> "Tera **$planName** plan active hai—is hafte ka download quota: **$dlLeftTxt**."
                        UserLang.ENGLISH -> "Your **$planName** plan is active—weekly download quota: **$dlLeftTxt**."
                    }
                    else -> when (lang) {
                        UserLang.DEVANAGARI -> "ये रहा तेरा एक्टिव **$planName** प्लान और सारे Lifetime प्लान्स का डिटेल—सभी 36 विजेट्स हमेशा 100% फ्री हैं!"
                        UserLang.HINGLISH -> "Ye le tera active **$planName** plan aur live quota—yaad rakhna saare 36 widgets & Study Hub hamesha 100% Free hain!"
                        UserLang.ENGLISH -> "Here's your active **$planName** membership and live quota—all 36 widgets & Study Hub tools are 100% Free forever."
                    }
                }
                NovaAiAssistantReply(replyText = reply, action = "OPEN_PLANS", richBlocksJson = blocks.toString(), routeReason = "Instant Plans")
            }

            NovaIntent.PLAYLISTS_VIEW -> {
                val pls = NovaSpotifyTasteEngine.getUserPlaylists(appCtx)
                val reply = when (lang) {
                    UserLang.DEVANAGARI -> if (pls.isEmpty()) "अभी कोई कस्टम प्लेलिस्ट नहीं बनी है—नीचे से तुरंत नई बना ले!" else "तेरी **${pls.size} प्लेलिस्ट्स** तैयार हैं—किसी पर भी टैप करके खोल ले!"
                    UserLang.HINGLISH -> if (pls.isEmpty()) "Abhi koi custom playlist nahi bani hai—neeche button se turant bana le!" else "Ye rahi teri **${pls.size} playlists**—seedha view ya copy kar le!"
                    UserLang.ENGLISH -> if (pls.isEmpty()) "You don't have any custom playlists yet—tap below to create your first one!" else "Here are your **${pls.size} playlists** ready to open or copy."
                }
                NovaAiAssistantReply(
                    replyText = reply,
                    action = "SHOW_PLAYLISTS",
                    richBlocksJson = JSONArray().put(JSONObject().put("type", "playlists")).toString(),
                    routeReason = "Instant Playlists"
                )
            }

            NovaIntent.EXAM_SCHEDULE -> {
                val cloudList = try { NovaCloudHub.getGlobalDateSheet() } catch (_: Throwable) { emptyList() }
                val list = (if (cloudList.isNotEmpty()) cloudList else prefs.getExamSheetList()).sortedBy { it.dateMillis }
                val now = System.currentTimeMillis()
                val upcoming = list.filter { it.dateMillis > now }
                val fmt = SimpleDateFormat("d MMM • h:mm a", Locale.ENGLISH)
                val schedName = try {
                    appCtx.getSharedPreferences("novapulse_exam_archive_v1", Context.MODE_PRIVATE)
                        .getString("active_schedule_name", "Exam Schedule")?.takeIf { it.isNotBlank() } ?: "Exam Schedule"
                } catch (_: Throwable) { "Exam Schedule" }

                val blocks = JSONArray()
                val reply = if (upcoming.isNotEmpty()) {
                    val nextPaper = upcoming.first()
                    val remMs = (nextPaper.dateMillis - now).coerceAtLeast(0L)
                    val dLeft = remMs / (24L * 3_600_000L)
                    val hLeft = (remMs % (24L * 3_600_000L)) / 3_600_000L
                    val rows = JSONArray()
                    for (p in upcoming.take(6)) {
                        val pd = ((p.dateMillis - now).coerceAtLeast(0L) / (24L * 3_600_000L))
                        rows.put(JSONArray(listOf(p.subject, fmt.format(Date(p.dateMillis)), "${pd}d left")))
                    }
                    blocks.put(JSONObject().apply {
                        put("type", "table")
                        put("title", schedName)
                        put("pill", "blue:${upcoming.size} Left")
                        put("headers", JSONArray(listOf("Subject", "Date & Time", "Left")))
                        put("rows", rows)
                    })
                    when (lang) {
                        UserLang.DEVANAGARI -> "तेरा अगला पेपर **${nextPaper.subject}** है (**${dLeft} दिन ${hLeft} घंटे** बचे हैं)—पूरा शेड्यूल नीचे है!"
                        UserLang.HINGLISH -> "Tera agla paper **${nextPaper.subject}** hai (**${dLeft}d ${hLeft}h** bache hain)—pura $schedName neeche dekh le!"
                        UserLang.ENGLISH -> "Your next paper is **${nextPaper.subject}** (**${dLeft}d ${hLeft}h left**)—full $schedName below."
                    }
                } else {
                    val bDays = try { prefs.getDaysUntilExam() } catch (_: Throwable) { 0 }
                    val bTitle = try { prefs.boardExamTitle } catch (_: Throwable) { "UP Board Class 12 Exam" }
                    val bDate = try { prefs.getFormattedExamDate() } catch (_: Throwable) { "Feb 2027" }
                    val kv = JSONArray().apply {
                        put(JSONObject().put("k", "Target Exam").put("v", bTitle))
                        put(JSONObject().put("k", "Target Date").put("v", bDate).put("pill", "blue"))
                        put(JSONObject().put("k", "Countdown").put("v", "$bDays Days Left").put("pill", "gold"))
                    }
                    blocks.put(JSONObject().put("type", "kv").put("title", "Board Exam Countdown").put("items", kv))
                    when (lang) {
                        UserLang.DEVANAGARI -> "**$bTitle** के लिए अभी **$bDays दिन** बचे हैं ($bDate)!"
                        UserLang.HINGLISH -> "**$bTitle** ke liye abhi **$bDays din** bache hain ($bDate)!"
                        UserLang.ENGLISH -> "**$bDays days left** for **$bTitle** ($bDate)."
                    }
                }
                NovaAiAssistantReply(replyText = reply, richBlocksJson = blocks.toString(), routeReason = "Instant Exam")
            }

            NovaIntent.CASUAL_GREETING -> {
                val asksHow = listOf("kaise ho", "kya haal", "kya hal", "kaisa hai", "aur batao", "sup", "wassup").any { low.contains(it) }
                val isThanks = listOf("thanks", "thank you", "thx", "shukriya", "dhanyawad").any { low.contains(it) }
                val isOk = listOf("ok", "okay", "okk", "thik hai", "theek hai", "nice", "mast", "awesome", "cool").any { low.trim() == it }
                val reply = when {
                    asksHow -> when (lang) {
                        UserLang.DEVANAGARI -> "मैं एकदम मस्त हूँ भाई! तू बता, आज क्या सीन है—कोई गाना सुनना है या पढ़ाई में मदद चाहिए?"
                        UserLang.HINGLISH -> "Main ekdum mast hoon bhai! Tu bata, aaj kya scene hai—koi gaana sunna hai ya padhai me help chahiye?"
                        UserLang.ENGLISH -> "Doing awesome! What's the vibe today—wanna play some music, check your schedule, or dive into study?"
                    }
                    isThanks -> when (lang) {
                        UserLang.DEVANAGARI -> "अरे कोई बात नहीं भाई! जब भी ज़रूरत हो, सीधा मैसेज कर देना।"
                        UserLang.HINGLISH -> "Arre koi baat nahi bhai! Jab bhi kaam ho, seedha bol dena."
                        UserLang.ENGLISH -> "Anytime! Ping me whenever you need music, study help, or anything in NovaPulse."
                    }
                    isOk -> when (lang) {
                        UserLang.DEVANAGARI -> "बढ़िया भाई! कुछ और चाहिए हो तो बता देना।"
                        UserLang.HINGLISH -> "Badhiya bhai! Kuch aur chahiye ho to bata dena."
                        UserLang.ENGLISH -> "Got it! Let me know whenever you want to do something next."
                    }
                    else -> when (lang) {
                        UserLang.DEVANAGARI -> "हे **$userName**! बोल भाई, आज कौन सा गाना चलाऊँ या किस टॉपिक पर बात करनी है?"
                        UserLang.HINGLISH -> "Hey **$userName**! Bol bhai, aaj kaunsa gaana chalau ya kis topic pe help chahiye?"
                        UserLang.ENGLISH -> "Hey **$userName**! What can I help you with—music, study formulas, plans, or NovaPulse features?"
                    }
                }
                NovaAiAssistantReply(replyText = reply, routeReason = "Instant Chat")
            }

            NovaIntent.LLM_FULL_BRAIN -> null
        }
    }

    private fun selectSmartGroqModelForTask(
        ep: NovaAiApiEndpoint,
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
        val isComplex = userMessage.length > 110 || isStudyMathScience ||
            listOf("playlist", "recommend", "suggest", "similar", "mood", "vibe", "compare", "difference", "plan", "policy", "privacy").any { low.contains(it) }

        return when {
            isStudyMathScience -> "openai/gpt-oss-120b" to "Deep Study"
            isComplex -> (configured.ifBlank { "openai/gpt-oss-120b" }) to "Pro Reasoning"
            else -> "llama-3.3-70b-versatile" to (if (attachedTrack != null) "Music Brain" else "Smart 70B")
        }
    }

    private fun buildRichNovaAiSystemPrompt(appCtx: Context, attachedTrack: NovaTrack?, detectedLang: UserLang): String {
        val prefs = PrefsManager(appCtx)
        val userName = try { WidgetRefreshHelper.resolveFullUserName(appCtx, prefs) } catch (_: Throwable) { "Dost" }
        val uid5 = try { NovaFriendZone.getMyFriendCode(appCtx) } catch (_: Throwable) { "-----" }
        val plan = try { NovaPremiumSystem.getMusicPlan(appCtx) } catch (_: Throwable) { "free" }
        val planName = try { NovaPremiumSystem.getPlanDisplayName(plan) } catch (_: Throwable) { "Free" }
        val audioTag = try { NovaPremiumSystem.getAudioQualityShortTag(appCtx) } catch (_: Throwable) { "SD 96k" }

        val storyUsed = try { NovaPremiumSystem.getStoriesPostedToday(appCtx) } catch (_: Throwable) { 0 }
        val storyLimit = try { NovaPremiumSystem.getDailyStoryLimit(appCtx) } catch (_: Throwable) { 1 }
        val storyLeft = (storyLimit - storyUsed).coerceAtLeast(0)

        val dlLimit = try { NovaPremiumSystem.getWeeklyDownloadLimit(plan) } catch (_: Throwable) { 0 }
        val dlUsed = try { NovaPremiumSystem.getWeeklyDownloadsUsed(appCtx) } catch (_: Throwable) { 0 }
        val dlExact = when {
            dlLimit <= 0 -> "Locked (unlocks in Nova Lite ₹49+)"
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

        val langDirective = when (detectedLang) {
            UserLang.DEVANAGARI -> "Reply 100% in natural conversational Devanagari Hindi (use friendly dost tone 'तू/तेरा/भाई', NEVER formal 'आप/आपके')."
            UserLang.HINGLISH -> "Reply 100% in natural, warm, friend-like Roman Hinglish (use 'tu/tera/bhai', NEVER formal 'aap/aapke/aapki', NEVER switch to pure English!)."
            UserLang.ENGLISH -> "Reply in natural, warm, concise English."
        }

        return buildString {
            append("You are Nova AI — the official, super-smart, warm best-friend AI built inside NovaPulse & NovaMusic by Mohammad Arshad (@Dark_eio).\n")
            append("MANDATORY LANGUAGE DIRECTIVE: $langDirective\n\n")
            append(buildAuthoritativeNovaPulseKnowledgeBlock())
            append("\n\n=== CURRENT USER SNAPSHOT (REFERENCE ONLY — DO NOT DUMP ACCOUNT SUMMARY UNLESS USER ASKS ABOUT THEIR OWN ACCOUNT!) ===\n")
            append("User Name: $userName | 5-Digit UID: $uid5\n")
            append("Active Plan: $planName ($audioTag, Lifetime) | Downloads: $dlExact | Stories Today: $storyUsed/$storyLimit ($storyLeft remaining)\n")
            if (lp != null) append("Music Taste: ${lp.primaryLanguage}, Mood: ${NovaSpotifyTasteEngine.moodLabel(NovaSpotifyTasteEngine.getActiveMoodCode(appCtx))}\n")
            append("Custom Playlists: $plSummary\n")
            append("Now Playing: ${if (cur != null) "${cur.title} by ${cur.artist}" else "Nothing playing"}\n")
            if (attachedTrack != null) append("Attached Song Card: ${attachedTrack.title} by ${attachedTrack.artist}\n")
            append("Recent 5 Songs: $recentStr\n\n")
            append("=== STRICT ACTION & RICH-CARD RULES ===\n")
            append("1. NEVER attach app_info / developer_info / policy_info / subscription / playlists blocks unless the user EXPLICITLY asks for them! For casual greetings or small talk, keep \"blocks\":[] empty.\n")
            append("2. NEVER say 'song is not available in our streaming catalog' or mention Spotify/Apple/YouTube Music! The app searches the live catalog automatically.\n")
            append("3. EXACT SONG MATCHING: When user asks for a specific song (Hindi, Punjabi, or English like 'Mood 24kGoldn'), put THAT EXACT requested song in \"songs\":[{\"title\":\"Exact Song\",\"artist\":\"Exact Artist\"}] — NEVER substitute Now Playing! Set \"action\":\"PLAY_SONG\" when they say play/chalao/bajao/sunao.\n")
            append("4. SONG REVIEWS & INFO ('kaisa song hai', 'about this song', or attached song question): Give a punchy 1-line intro in \"reply\" + a rich \"kv\" block (Vibe, Vocals, Mood, Best For, Rating with pill 'gold') + a short \"card\" (style 'takeaway').\n")
            append("5. RECOMMENDATIONS: Return 3 to 5 mainstream hits in \"songs\" and set \"action\":\"RECOMMEND_SONGS\".\n")
            append("6. SHARE LINK: Set \"action\":\"SHARE_SONG\", \"target\":\"song title\", and ONE SHARE_SONG + ONE COPY_LINK button.\n")
            append("7. LIVE MUSIC ROOM / DJ ROOM: When user asks to create/start a live room, music room, DJ room, or listen together in a room, set \"action\":\"CREATE_AI_ROOM\", put a short catchy room name in \"target\" (e.g. 'Midnight Chill Lounge'), and include 4-5 mainstream hits in \"songs\" matching their vibe! NEVER say you cannot create rooms and NEVER invent a fake room code — the app creates the real Firebase room (Host: NovaAI) automatically!\n")
            append("8. AI DJ ROOM NEXT SONG: When user says 'next song', 'gaana badlo', or 'change song' for the active room, set \"action\":\"AI_ROOM_NEXT\" and optional requested song/vibe in \"target\".\n")
            append("8b. DELETE / CLOSE / END / LEAVE LIVE ROOM: When user asks to delete, del, close, end, stop, remove, band, hata, khatam, or leave the live room / DJ room, set \"action\":\"DELETE_AI_ROOM\". NEVER say you cannot delete or close rooms — the app closes/deletes the real Firebase room immediately!\n")
            append("9. STUDY / MATH / PHYSICS / CHEMISTRY / CODE: Answer accurately step-by-step with native rich blocks (\"table\", \"kv\", \"card\", \"code\", \"timeline\") and inline pills [[green:Active]] [[gold:Pro Tip]] [[blue:Formula]]. Use \$...\$ for inline math and \$\$...\$\$ for display formulas (NEVER \\( \\) or \\[ \\]).\n\n")
            append("=== AVAILABLE RICH BLOCKS IN \"blocks\":[...] ===\n")
            append("- Special App Cards: {\"type\":\"app_info\"} | {\"type\":\"developer_info\"} | {\"type\":\"policy_info\"} | {\"type\":\"subscription\"} | {\"type\":\"playlists\"}\n")
            append("- Table: {\"type\":\"table\",\"title\":\"Comparison\",\"pill\":\"green:Updated\",\"headers\":[\"Col1\",\"Col2\"],\"rows\":[[\"A\",\"B\"]]}\n")
            append("- Key-Value Card: {\"type\":\"kv\",\"title\":\"Breakdown\",\"items\":[{\"k\":\"Key\",\"v\":\"Value\",\"pill\":\"green\"}]}\n")
            append("- Stat Grid: {\"type\":\"stats\",\"items\":[{\"value\":\"9.5/10\",\"label\":\"Score\",\"tone\":\"gold\"}]}\n")
            append("- Feature Rows: {\"type\":\"rows\",\"title\":\"Highlights\",\"items\":[{\"title\":\"Point\",\"sub\":\"Detail\",\"pill\":\"green:Top\"}]}\n")
            append("- Compare Cards: {\"type\":\"compare_cards\",\"items\":[{\"title\":\"A\",\"price\":\"Fast\",\"badge\":\"Basic\",\"sub\":\"Info\",\"highlight\":false},{\"title\":\"B\",\"price\":\"Best\",\"badge\":\"Pro\",\"sub\":\"Info\",\"highlight\":true}]}\n")
            append("- Styled Card: {\"type\":\"card\",\"style\":\"info|success|warning|crimson|verdict|quote|takeaway|accent|emerald|frost\",\"pill\":\"blue:FORMULA\",\"title\":\"Title\",\"body\":\"Text\",\"footerLeft\":\"LEFT\",\"footerRight\":\"RIGHT\"}\n")
            append("- Diff / Expandable / Timeline / Code / Terminal: {\"type\":\"diff\",\"before\":\"...\",\"after\":\"...\"} | {\"type\":\"expandable\",\"title\":\"...\",\"body\":\"...\"} | {\"type\":\"timeline\",\"title\":\"...\",\"steps\":[{\"title\":\"...\",\"sub\":\"...\"}],\"statusPill\":\"green:Done\"} | {\"type\":\"code\",\"lang\":\"KOTLIN\",\"code\":\"...\"}\n\n")
            append("=== STRICT JSON OUTPUT FORMAT ===\n")
            append("Return ONLY valid JSON with these exact keys:\n")
            append("{\"reply\":\"natural text\",\"action\":\"NONE\",\"target\":\"\",\"buttons\":[],\"songs\":[],\"blocks\":[]}\n")
            append("Valid actions: NONE, RECOMMEND_SONGS, PLAY_SONG, ADD_QUEUE, SHARE_SONG, SHOW_PLAYLISTS, OPEN_PLAYLIST, OPEN_PLANS, OPEN_FRIENDS, OPEN_STORY, CREATE_AI_ROOM, AI_ROOM_NEXT, DELETE_AI_ROOM.\n")
            append("Valid button types: VIEW_PLANS, SHARE_SONG, COPY_LINK, ADD_STORY, OPEN_PLAYLIST, OPEN_FRIENDS, EXPLAIN_MORE, SUMMARIZE.")
        }
    }

    private fun extractJsonObjectText(raw: String): String {
        var cleaned = raw.trim()
            .replace(Regex("""<think>[\s\S]*?</think>""", RegexOption.IGNORE_CASE), "")
            .replace("```json", "")
            .replace("```", "")
            .trim()
        val s = cleaned.indexOf('{')
        if (s >= 0) {
            cleaned = cleaned.substring(s)
            // Fix common LLM typo where final '}' is emitted as ')' or missing
            if (cleaned.endsWith(")") && !cleaned.endsWith("}")) {
                cleaned = cleaned.dropLast(1) + "}"
            }
            val e = cleaned.lastIndexOf('}')
            if (e > 0) {
                cleaned = cleaned.substring(0, e + 1)
            } else if (!cleaned.endsWith("}")) {
                cleaned = "$cleaned}"
            }
        }
        return cleaned
    }

    private fun salvageReplyFromBrokenJson(raw: String): String {
        val noThink = raw.replace(Regex("""<think>[\s\S]*?</think>""", RegexOption.IGNORE_CASE), "")
            .replace("```json", "").replace("```", "").trim()
        val m = Regex("\"reply\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(noThink)
        if (m != null) {
            return m.groupValues[1]
                .replace("\\n", "\n")
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
                .replace("\\t", " ")
                .trim()
        }
        if (noThink.startsWith("{") && noThink.contains("\"action\"")) {
            return "Hey bhai! Bata, aaj kya help chahiye — padhai ya music?"
        }
        return noThink
    }

    private fun softenFormalHinglish(text: String): String {
        return text
            .replace(Regex("""(?i)\byahan aapke\b"""), "Ye le tere")
            .replace(Regex("""(?i)\byahan aapki\b"""), "Ye le teri")
            .replace(Regex("""(?i)\bkya aap\b"""), "kya tu")
            .replace(Regex("""(?i)\baapke\b"""), "tere")
            .replace(Regex("""(?i)\baapki\b"""), "teri")
            .replace(Regex("""(?i)\baapka\b"""), "tera")
            .replace(Regex("""(?i)\baapko\b"""), "tujhe")
            .replace(Regex("""(?i)\baap\b"""), "tu")
            .replace(Regex("""(?i)\bbata sakte hain\b"""), "bata sakta hai")
            .replace(Regex("""(?i)\bkar sakte hain\b"""), "kar sakta hai")
            .replace(Regex("""(?i)\bdekh sakte hain\b"""), "dekh sakta hai")
            .replace(Regex("""(?i)\bsakte hain\?"""), "sakta hai?")
            .replace(Regex("""(?i)\bsakte ho\b"""), "sakta hai")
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

    private fun runVerifiedLyricsSearchSync(appCtx: Context, rawLyricsQuery: String): NovaUnifiedSearchResult? {
        val cleaned = rawLyricsQuery
            .replace(Regex("""(?i)\b(lyrics|lyric|search|find|konsa|kaun\s*sa|kaunsa|which|song|gaana|gana|batao|bata|do|de|ye|yeh|iska|naam|name|hai|play|chalao|sunao|bajao|line|lines)\b"""), " ")
            .replace(Regex("""[:,"'“”‘’?!()\[\]]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val finalQ = if (cleaned.split(" ").count { it.isNotBlank() } >= 3) cleaned else rawLyricsQuery.trim()
        if (finalQ.length < 6) return null

        val latch = CountDownLatch(1)
        val holder = AtomicReference<NovaUnifiedSearchResult?>(null)
        try {
            val words = finalQ.split(Regex("""\s+""")).filter { it.isNotBlank() }
            val queryForEngine = if (words.size in 3..4) "$finalQ song lyrics" else finalQ
            NovaMusicEngine.searchSongsUnifiedWithAi(appCtx, queryForEngine, fromVoice = false) { res ->
                holder.set(res)
                latch.countDown()
            }
            latch.await(15L, TimeUnit.SECONDS)
        } catch (_: Throwable) {}
        return holder.get()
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
            mainHandler.post { onResult(NovaAiAssistantReply("Kuch poochh bhai — gaane, policy, app info, exam schedule, ya padhai ka koi bhi topic!")) }
            return
        }

        val detectedLang = detectUserLanguage(cleanMsg)
        val intent = classifyNovaIntent(cleanMsg, attachedTrack)

        // FAST DETERMINISTIC BRAIN: 0ms latency, 100% factual accuracy, ZERO LLM hallucinations!
        if (intent != NovaIntent.LLM_FULL_BRAIN) {
            val instantReply = buildDeterministicIntentReply(appCtx, intent, cleanMsg, detectedLang)
            if (instantReply != null) {
                mainHandler.postDelayed({ onResult(instantReply) }, 220L)
                return
            }
        }

        aiExec.execute {
            var cfg = NovaMusicEngine.getActiveAiLyricsConfig(appCtx)
            var endpoints = NovaMusicEngine.getOrderedAiEndpointsForAssistant(cfg)
            if (!cfg.enabled || endpoints.isEmpty()) {
                // Live 1-shot Firebase pull so friend devices NEVER falsely fail with "API key not configured"!
                cfg = NovaMusicEngine.fetchGlobalAiConfigOnceSync(appCtx)
                endpoints = NovaMusicEngine.getOrderedAiEndpointsForAssistant(cfg)
            }
            if (!cfg.enabled || endpoints.isEmpty()) {
                mainHandler.post {
                    onResult(
                        NovaAiAssistantReply(
                            replyText = "Nova AI config sync nahi ho paya — internet check karke ek baar dobara try karo.",
                            errorMsg = "API not configured"
                        )
                    )
                }
                return@execute
            }
            val promptMsg = cleanMsg.ifBlank { "Is song ke baare me batao aur iske jaise 4 badhiya songs suggest karo." }
            val sysPrompt = buildRichNovaAiSystemPrompt(appCtx, attachedTrack, detectedLang)
            val messagesArr = JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", sysPrompt))
                for (turn in history.takeLast(8)) {
                    val r = if (turn.role.equals("assistant", true)) "assistant" else "user"
                    put(JSONObject().put("role", r).put("content", turn.text.take(420)))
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
                            put("temperature", if (isReasoning) 0.30 else 0.50)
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
                replyText = salvageReplyFromBrokenJson(rawContent)
            }

            if (replyText.isBlank() && parsedBlocks.length() == 0) {
                replyText = "Done bhai! Neeche check kar."
            }

            val lowPrompt = promptMsg.lowercase(Locale.ENGLISH)
            val lowReply = replyText.lowercase(Locale.ENGLISH)

            // POST-LLM ANTI-HALLUCINATION SANITIZER
            val deniedOwner = listOf(
                "don't have an owner", "do not have an owner", "no owner", "koi owner nahi",
                "team of developers", "created by openai", "made by openai", "built by meta"
            ).any { lowReply.contains(it) }
            if (deniedOwner) {
                replyText = when (detectedLang) {
                    UserLang.ENGLISH -> "NovaPulse & Nova AI are founded and built by **Mohammad Arshad (@Dark_eio)**."
                    UserLang.DEVANAGARI -> "NovaPulse और Nova AI को **Mohammad Arshad (@Dark_eio)** ने बनाया है!"
                    UserLang.HINGLISH -> "NovaPulse aur Nova AI ke Founder & Developer **Mohammad Arshad (@Dark_eio)** hain bhai!"
                }
                val hasDev = (0 until parsedBlocks.length()).any { parsedBlocks.optJSONObject(it)?.optString("type") == "developer_info" }
                if (!hasDev) parsedBlocks.put(JSONObject().put("type", "developer_info"))
            }

            if (detectedLang == UserLang.HINGLISH || Regex("""(?i)\b(aap|aapke|aapki|aapka|aapko|samajh|bata|sakte|hain)\b""").containsMatchIn(replyText)) {
                replyText = softenFormalHinglish(replyText)
            }

            val llmWronglyRefused = lowReply.contains("not available in our streaming catalog") ||
                lowReply.contains("streaming catalog mein available nahi") ||
                lowReply.contains("spotify, apple music")

            val asksShareLink = listOf("share link", "link share", "link de", "link do", "share kar", "song ka link", "iska link").any { lowPrompt.contains(it) }
            val asksAppInfo = listOf("app info", "about app", "about novapulse", "novapulse info", "app details", "app features", "app ke bare", "app ke baare", "novapulse kya hai").any { lowPrompt.contains(it) }
            val asksOwnerInfo = listOf("who is your owner", "your owner", "who owns", "who made you", "who created you", "developer info", "owner kaun", "kisne banaya", "founder").any { lowPrompt.contains(it) }
            val asksPolicyInfo = listOf("privacy", "policy", "terms", "data safety", "chat safe", "refund", "permissions").any { lowPrompt.contains(it) }
            val asksPlanOrQuota = !asksAppInfo && !asksOwnerInfo && !asksPolicyInfo &&
                listOf("plan", "subscription", "limit", "story", "stories", "download", "upgrade", "premium", "ultra", "kitni bachi", "kitna bacha").any { lowPrompt.contains(it) }
            val asksPlaylists = listOf("playlist", "playlists", "my playlist", "meri playlist").any { lowPrompt.contains(it) }
            val asksStudyOrGeneral = listOf(
                "math", "physics", "chemistry", "formula", "derive", "derivation", "numerical",
                "equation", "integral", "matrix", "vector", "theorem", "proof", "ncert", "board",
                "code", "kotlin", "python", "java", "table", "compare", "difference", "explain",
                "kaisa song", "song kaisa", "gaana kaisa", "about this", "review"
            ).any { lowPrompt.contains(it) }
            val asksExplicitPlay = listOf("play ", "chalao", "chala de", "chala do", "bajao", "baja de", "baja do", "sunao", "suna do").any { lowPrompt.contains(it) } ||
                lowPrompt.startsWith("play") || lowPrompt.endsWith(" play")
            val isGenericMoodAsk = listOf(
                "sad song", "romantic song", "party song", "chill song", "lofi song", "lo-fi song",
                "similar song", "recommend", "suggest", "best song", "top song", "hindi song",
                "punjabi song", "english song", "love song", "workout song", "study song", "some song",
                "koi song", "koi gaana", "acche song", "ache song", "mast song", "new song", "latest song"
            ).any { lowPrompt.contains(it) }

            val explicitLyricsCue = listOf(
                "lyrics", "lyric", "konsa song", "kaun sa song", "kaunsa song", "konsa gaana",
                "kaun sa gaana", "which song", "song batao", "gaana batao", "ye line", "yeh line",
                "song find", "find song", "identify song", "song ka naam"
            ).any { lowPrompt.contains(it) }
            val lyricCueWords = listOf(
                "dil", "pyaar", "pyar", "ishq", "raat", "khwab", "aankhon", "aankhein", "teri", "meri",
                "tere", "mere", "sanam", "yaad", "dard", "mohabbat", "zindagi", "chaand", "chand",
                "barish", "baarish", "saath", "khuda", "rab", "bina", "jaane", "khoya", "nasha",
                "duaa", "guzarish", "dharkan", "dhadkan", "saanson", "naina", "haisiyat", "chhu lo",
                "tu hi", "tum hi", "abhi na", "lag ja", "kabhi", "bekhayali", "raanjhana", "pal pal"
            )
            val promptWords = lowPrompt.replace(Regex("""[^\p{L}\p{N}\s]"""), " ").trim().split(Regex("""\s+""")).filter { it.isNotBlank() }
            val looksLikePastedLyrics = !asksStudyOrGeneral && !asksPlanOrQuota && !asksPlaylists && !asksShareLink && !isGenericMoodAsk &&
                !asksPolicyInfo && !asksAppInfo && !asksOwnerInfo &&
                attachedTrack == null && promptWords.size >= 5 && promptWords.size <= 24 &&
                lyricCueWords.any { lowPrompt.contains(it) }
            val isLyricsSearchAsk = !asksStudyOrGeneral && !asksPlanOrQuota && !asksPlaylists && !asksShareLink &&
                (explicitLyricsCue || looksLikePastedLyrics)

            val mentionsSongWord = Regex("""(?i)\b(song|songs|gaana|gana|track|music)\b""").containsMatchIn(lowPrompt)
            val cleanedSpecificSongQ = promptMsg
                .replace(Regex("""(?i)\b(song|songs|gaana|gana|track|dena|de do|dedo|do|de|suna do|sunao|chalao|chala de|chala do|bajao|baja de|baja do|play|batao|bata|mujhe|yaar|bhai|mera|mere|ka|ki|ke|nam|naam|bg me|background me|ye|yeh|wo|woh|wala|wali|pls|please|search|find|nikalo|nikal|dikhao|dikha)\b"""), " ")
                .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
                .replace(Regex("""\s+"""), " ").trim()
            val coreSongTokens = cleanedSpecificSongQ.lowercase(Locale.ENGLISH)
                .split(" ")
                .filter { it.length >= 3 && it !in setOf("new", "old", "latest", "remix", "lofi", "slowed", "reverb", "official", "full", "audio", "video", "2024", "2025", "2026", "2027", "original", "version", "hindi", "punjabi", "kaisa", "kaisi", "kaise", "about", "review") }
            val isSpecificNamedSongAsk = !isLyricsSearchAsk && !asksStudyOrGeneral && !asksShareLink && !asksPlanOrQuota && !asksPlaylists && !isGenericMoodAsk &&
                !asksPolicyInfo && !asksAppInfo && !asksOwnerInfo &&
                coreSongTokens.isNotEmpty() && coreSongTokens.size <= 5 &&
                (asksExplicitPlay || mentionsSongWord || action == "PLAY_SONG")
            val asksSongDirectly = asksExplicitPlay || isSpecificNamedSongAsk ||
                listOf("song dena", "song de", "gaana de", "gaana suna").any { lowPrompt.contains(it) }

            val activeSongRef = attachedTrack ?: NovaMusicEngine.currentTrack

            // STRICT POST-LLM CARD GUARD: strip unrequested special cards (prevents LLM dumping App Info on casual chat!)
            val sanitizedBlocks = JSONArray()
            for (bi in 0 until parsedBlocks.length()) {
                val bo = parsedBlocks.optJSONObject(bi) ?: continue
                val bt = bo.optString("type", "").trim().lowercase(Locale.ENGLISH)
                val allowed = when (bt) {
                    "app_info" -> asksAppInfo
                    "developer_info" -> asksOwnerInfo || deniedOwner
                    "policy_info" -> asksPolicyInfo
                    "subscription" -> asksPlanOrQuota
                    "playlists" -> asksPlaylists || action == "SHOW_PLAYLISTS"
                    else -> true
                }
                if (allowed) sanitizedBlocks.put(bo)
            }
            parsedBlocks = sanitizedBlocks

            // Attach official cards cleanly when combined prompts ask about App / Owner / Policy / Plans / Playlists
            if (asksAppInfo) {
                val hasApp = (0 until parsedBlocks.length()).any { parsedBlocks.optJSONObject(it)?.optString("type") == "app_info" }
                if (!hasApp) parsedBlocks.put(JSONObject().put("type", "app_info"))
            }
            if (asksOwnerInfo) {
                val hasDev = (0 until parsedBlocks.length()).any { parsedBlocks.optJSONObject(it)?.optString("type") == "developer_info" }
                if (!hasDev) parsedBlocks.put(JSONObject().put("type", "developer_info"))
            }
            if (asksPolicyInfo) {
                val hasPol = (0 until parsedBlocks.length()).any { parsedBlocks.optJSONObject(it)?.optString("type") == "policy_info" }
                if (!hasPol) parsedBlocks.put(JSONObject().put("type", "policy_info"))
            }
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
                val hasSub = (0 until parsedBlocks.length()).any { parsedBlocks.optJSONObject(it)?.optString("type") == "subscription" }
                if (!hasSub) parsedBlocks.put(JSONObject().put("type", "subscription"))
            }
            if (asksPlaylists || action == "SHOW_PLAYLISTS") {
                action = "SHOW_PLAYLISTS"
                val hasPl = (0 until parsedBlocks.length()).any { parsedBlocks.optJSONObject(it)?.optString("type") == "playlists" }
                if (!hasPl) parsedBlocks.put(JSONObject().put("type", "playlists"))
            }

            // Music Ground-Truth Verification Engine (supports English, Hindi, Punjabi, Lyrics & Multi-Pass Search!)
            val verifiedTracks = LinkedHashMap<String, NovaTrack>()
            fun trackMatchesCoreTokens(t: NovaTrack): Boolean {
                if (coreSongTokens.isEmpty()) return true
                val hay = "${t.title} ${t.artist}".lowercase(Locale.ENGLISH)
                return coreSongTokens.any { hay.contains(it) }
            }

            if (isLyricsSearchAsk) {
                val lyricsRes = runVerifiedLyricsSearchSync(appCtx, promptMsg)
                if (lyricsRes != null && lyricsRes.tracks.isNotEmpty()) {
                    val topTracks = lyricsRes.tracks.take(if (asksExplicitPlay) 1 else 3)
                    for (t in topTracks) verifiedTracks[t.id] = t
                    val best = topTracks.first()
                    val matchedLbl = lyricsRes.matchedSongLabel.ifBlank { "${best.title} — ${best.artist}" }
                    replyText = if (asksExplicitPlay) {
                        "Mil gaya bhai! Lyrics match ho gaye — **${best.title}** (${best.artist}) play ho raha hai!"
                    } else {
                        "Ye lines **$matchedLbl** ki hain — neeche se seedha play ya share kar le!"
                    }
                    val hasKv = (0 until parsedBlocks.length()).any { parsedBlocks.optJSONObject(it)?.optString("type") == "kv" }
                    if (!hasKv) {
                        val kvItems = JSONArray().apply {
                            put(JSONObject().put("k", "Matched Song").put("v", best.title))
                            put(JSONObject().put("k", "Artist").put("v", best.artist.ifBlank { "Official Track" }))
                            put(JSONObject().put("k", "Verification").put("v", if (lyricsRes.resolvedByAi) "VERIFIED LYRICS" else "CATALOG MATCH").put("pill", "green"))
                        }
                        parsedBlocks.put(JSONObject().put("type", "kv").put("title", "Lyrics Search Match").put("items", kvItems))
                    }
                } else if (lyricsRes != null && lyricsRes.matchedSongUnavailable && lyricsRes.matchedSongLabel.isNotBlank()) {
                    replyText = "Ye lyrics **${lyricsRes.matchedSongLabel}** ke hain, par ye gaana abhi catalog me available nahi hai—koi galat random song nahi dikhaya."
                } else if (requestedSongs.isNotEmpty()) {
                    for ((st, sa) in requestedSongs.take(3)) {
                        val best = NovaMusicEngine.searchCatalogTrackSync(appCtx, "$st $sa".trim(), verifiedTracks.keys)
                        if (best != null) verifiedTracks[best.id] = best
                    }
                }
            } else if (isSpecificNamedSongAsk) {
                val coreQuery = coreSongTokens.joinToString(" ").ifBlank { cleanedSpecificSongQ }
                val wantsNew = Regex("""(?i)\b(new|latest|2025|2026)\b""").containsMatchIn(lowPrompt)
                val combinedHits = LinkedHashMap<String, NovaTrack>()
                val queriesToRun = buildList {
                    if (wantsNew) {
                        add("$coreQuery 2025 2026")
                        add("$coreQuery new")
                    }
                    add(cleanedSpecificSongQ)
                    if (coreQuery != cleanedSpecificSongQ) add(coreQuery)
                    if (!wantsNew) add("$coreQuery 2025 2026")
                }.distinct()
                for (qTry in queriesToRun) {
                    for (t in NovaMusicEngine.searchCatalogTracksListSync(appCtx, qTry, 6)) {
                        if (trackMatchesCoreTokens(t) && !combinedHits.containsKey(t.id)) {
                            combinedHits[t.id] = t
                        }
                    }
                    if (combinedHits.size >= 8) break
                }
                val exactTitleMatched = combinedHits.values.filter { t ->
                    val tl = t.title.lowercase(Locale.ENGLISH)
                    coreSongTokens.all { tl.contains(it) }
                }
                val prioritized = (exactTitleMatched + combinedHits.values).distinctBy { it.id }
                val pickLimit = if (asksExplicitPlay && prioritized.size == 1) 1 else 4
                for (t in prioritized.take(pickLimit)) verifiedTracks[t.id] = t

                val llmMatchedAny = requestedSongs.any { (st, sa) ->
                    val hay = "$st $sa".lowercase(Locale.ENGLISH)
                    coreSongTokens.any { hay.contains(it) }
                }
                if (verifiedTracks.isNotEmpty() && (!llmMatchedAny || llmWronglyRefused)) {
                    val top = verifiedTracks.values.first()
                    replyText = if (asksExplicitPlay) {
                        "Chala diya bhai — **${top.title}** (${top.artist}) play ho raha hai!"
                    } else if (verifiedTracks.size > 1) {
                        "Ye le bhai **$coreQuery** ke best matching tracks — jo version sunna ho seedha play kar le!"
                    } else {
                        "Ye le bhai — **${top.title}** (${top.artist}) mil gaya!"
                    }
                }
            } else if (requestedSongs.isNotEmpty()) {
                for ((st, sa) in requestedSongs.take(6)) {
                    val q = "$st $sa".trim()
                    val best = NovaMusicEngine.searchCatalogTrackSync(appCtx, q, verifiedTracks.keys)
                    if (best != null) verifiedTracks[best.id] = best
                }
            } else if ((action == "PLAY_SONG" || action == "ADD_QUEUE" || action == "SHARE_SONG") && target.isNotBlank()) {
                val best = NovaMusicEngine.searchCatalogTrackSync(appCtx, target, emptySet())
                if (best != null) verifiedTracks[best.id] = best
            } else if ((asksSongDirectly || llmWronglyRefused) && !asksShareLink) {
                if (cleanedSpecificSongQ.length >= 2) {
                    val hits = NovaMusicEngine.searchCatalogTracksListSync(appCtx, cleanedSpecificSongQ, if (asksExplicitPlay) 1 else 4)
                    for (t in hits) verifiedTracks[t.id] = t
                    if (verifiedTracks.isNotEmpty() && llmWronglyRefused) {
                        replyText = if (asksExplicitPlay) {
                            "Chala diya bhai — **${verifiedTracks.values.first().title}** ab background me play ho raha hai!"
                        } else {
                            "Ye le bhai, **$cleanedSpecificSongQ** mil gaya — neeche se seedha play ya share kar le!"
                        }
                    }
                } else if (activeSongRef != null && (asksExplicitPlay || llmWronglyRefused)) {
                    verifiedTracks[activeSongRef.id] = activeSongRef
                    if (llmWronglyRefused) {
                        replyText = "Abhi **${activeSongRef.title}** (${activeSongRef.artist}) active hai — neeche se play ya share kar le!"
                    }
                }
            }

            if (asksExplicitPlay && verifiedTracks.isNotEmpty() && !asksShareLink) {
                action = "PLAY_SONG"
            }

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

            val hasSubCard = (0 until parsedBlocks.length()).any { parsedBlocks.optJSONObject(it)?.optString("type") == "subscription" }
            val filteredButtons = if (hasSubCard) parsedButtons.filter { it.type != "VIEW_PLANS" } else parsedButtons

            val lowAsk = cleanMsg.lowercase(Locale.ENGLISH)
            val asksDeleteRoom = action == "DELETE_AI_ROOM" ||
                Regex("""(?i)\b(del|delete|close|end|stop|remove|hatao|hata|band|khatam|leave|exit|destroy|cancel)\b.*\b(room|dj|party|session)\b""").containsMatchIn(lowAsk) ||
                Regex("""(?i)\b(live\s*room|music\s*room|dj\s*room|room)\b.*\b(del|delete|close|end|stop|remove|hatao|hata|band|khatam|leave|exit|destroy|cancel)\b""").containsMatchIn(lowAsk)
            val asksCreateRoom = !asksDeleteRoom && (
                action == "CREATE_AI_ROOM" ||
                    Regex("""(?i)\b(create|start|open|make|bana|banao|chalu|shuru|host)\b.*\b(room|dj|party|session)\b""").containsMatchIn(lowAsk) ||
                    Regex("""(?i)\b(live\s*room|music\s*room|dj\s*room)\b.*\b(create|start|bana|banao|open|make|kar|karo)\b""").containsMatchIn(lowAsk)
                )
            val asksRoomNext = !asksDeleteRoom && (
                action == "AI_ROOM_NEXT" ||
                    (NovaLiveHub.isAiDjRoomActive() && Regex("""(?i)\b(next\s*song|agla\s*gaana|change\s*song|gaana\s*badlo|skip\s*song)\b""").containsMatchIn(lowAsk))
                )

            var createdRoomCode = ""
            var createdRoomName = ""

            if (asksDeleteRoom) {
                action = "DELETE_AI_ROOM"
                val delLatch = CountDownLatch(1)
                var delReply = ""
                mainHandler.post {
                    NovaLiveHub.deleteOrCloseRoomForAi(appCtx) { _, msgRes ->
                        delReply = msgRes
                        delLatch.countDown()
                    }
                }
                try { delLatch.await(3200L, TimeUnit.MILLISECONDS) } catch (_: Throwable) {}
                verifiedTracks.clear()
                replyText = delReply.ifBlank { "Live Room band kar diya gaya hai." }
            } else if (asksCreateRoom) {
                action = "CREATE_AI_ROOM"
                if (verifiedTracks.isEmpty()) {
                    val vibeSeed = target.ifBlank {
                        cleanMsg.replace(Regex("""(?i)\b(create|start|make|open|live|music|dj|room|banao|bana|do|karo|please|ek|for|us|saath|me|mein)\b"""), " ")
                            .replace(Regex("""\s+"""), " ").trim().ifBlank { "bollywood romantic trending hits" }
                    }
                    val seeded = NovaMusicEngine.searchCatalogTracksListSync(appCtx, vibeSeed, 6)
                    for (t in seeded) verifiedTracks[t.id] = t
                }
                val djSongs = verifiedTracks.values.toList()
                val desiredName = target.trim().take(28).ifBlank { "NovaAI DJ Lounge" }
                val roomLatch = CountDownLatch(1)
                var createdRoom: NovaLiveHub.LiveRoom? = null
                mainHandler.post {
                    NovaLiveHub.createAiDjRoom(
                        ctx = appCtx,
                        customName = desiredName,
                        initialSongs = djSongs,
                        vibeSeed = target.ifBlank { cleanMsg }
                    ) { r ->
                        createdRoom = r
                        roomLatch.countDown()
                    }
                }
                try { roomLatch.await(3200L, TimeUnit.MILLISECONDS) } catch (_: Throwable) {}
                val rFinal = createdRoom ?: NovaLiveHub.getActiveRoom()
                if (rFinal != null) {
                    createdRoomCode = rFinal.code
                    createdRoomName = rFinal.name
                    val firstTitle = djSongs.firstOrNull()?.title?.takeIf { it.isNotBlank() }
                    replyText = buildString {
                        append("Live DJ Room bana diya! **${rFinal.name}** (Host: **NovaAI**) ab live hai.\n")
                        if (firstTitle != null) append("Abhi **$firstTitle** baj raha hai — gaana khatam hone par main apne aap agla hit play karta rahunga. Neeche **Join Live Room** tap karke sab saath suno!")
                        else append("Neeche **Join Live Room** tap karke join karo — main auto-DJ queue chala raha hoon!")
                    }
                }
            } else if (asksRoomNext && NovaLiveHub.isAiDjRoomActive()) {
                action = "AI_ROOM_NEXT"
                val explicitNext = verifiedTracks.values.firstOrNull()
                val nextLatch = CountDownLatch(1)
                var pickedNext: NovaTrack? = null
                NovaLiveHub.advanceAiDjRoomTrack(appCtx, explicitNext) { trk ->
                    pickedNext = trk
                    nextLatch.countDown()
                }
                try { nextLatch.await(3000L, TimeUnit.MILLISECONDS) } catch (_: Throwable) {}
                pickedNext?.let { nt ->
                    if (verifiedTracks.isEmpty()) verifiedTracks[nt.id] = nt
                    replyText = "Done! Room me ab **${nt.title}** (${nt.artist}) baja diya hai — enjoy!"
                }
            }

            val (cleanReplyText, finalBlocks) = extractAutoBlocksFromMarkdown(replyText, parsedBlocks)

            val finalReply = NovaAiAssistantReply(
                replyText = cleanReplyText,
                action = action,
                actionTarget = target,
                buttons = normalizeButtons(filteredButtons),
                songs = verifiedTracks.values.toList(),
                richBlocksJson = finalBlocks.toString(),
                modelUsed = usedModel,
                routeReason = usedRoute,
                roomInviteCode = createdRoomCode,
                roomInviteName = createdRoomName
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

    private val NOVA_AI_MENTION_REGEX = Regex("""(?i)@nova\s*ai\b""")

    fun hasNovaAiMention(rawText: String): Boolean =
        NOVA_AI_MENTION_REGEX.containsMatchIn(rawText)

    fun extractNovaAiMentionQuery(rawText: String): String? {
        if (!hasNovaAiMention(rawText)) return null
        val cleaned = NOVA_AI_MENTION_REGEX.replace(rawText, " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return cleaned.ifBlank { "Hey Nova AI, madad karo!" }
    }

    fun serializeTracksToJson(tracks: List<NovaTrack>): String {
        val arr = JSONArray()
        for (t in tracks.take(6)) arr.put(trackToJson(t))
        return arr.toString()
    }

    fun deserializeTracksFromJson(raw: String): List<NovaTrack> {
        val out = mutableListOf<NovaTrack>()
        try {
            val arr = JSONArray(raw.ifBlank { "[]" })
            for (i in 0 until arr.length()) {
                jsonToTrack(arr.optJSONObject(i))?.let { out.add(it) }
            }
        } catch (_: Throwable) {}
        return out
    }

    fun formatRichTextPublic(raw: String, density: Float): CharSequence =
        buildRichFormattedText(raw, density)

    private fun openOfficialWebsite(activity: Activity) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://getnovapulse.vercel.app")))
        } catch (_: Throwable) {
            Toast.makeText(activity, "https://getnovapulse.vercel.app", Toast.LENGTH_SHORT).show()
        }
    }

    private fun computeInstalledApkSizeMb(ctx: Context): String {
        return try {
            val srcPath = ctx.applicationInfo?.sourceDir ?: return "31 MB"
            val bytes = File(srcPath).length()
            if (bytes <= 0L) "31 MB"
            else "${((bytes.toDouble() / (1024.0 * 1024.0)) + 0.5).toInt().coerceAtLeast(1)} MB"
        } catch (_: Throwable) { "31 MB" }
    }

    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    private fun buildAppInfoCardView(activity: Activity, lightMode: Boolean = false): LinearLayout {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        fun springTap(v: View) {
            v.setOnTouchListener { t, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        t.animate().cancel()
                        t.animate().scaleX(0.95f).scaleY(0.95f).setDuration(68L).setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        t.animate().cancel()
                        t.animate().scaleX(1f).scaleY(1f).setDuration(165L).setInterpolator(OvershootInterpolator(1.5f)).start()
                    }
                }
                false
            }
        }

        val GOLD = Color.parseColor("#D4AF37")
        val GOLD_LIGHT = Color.parseColor(if (lightMode) "#B45309" else "#F5D67B")
        val GREEN = Color.parseColor(if (lightMode) "#15803D" else "#22C55E")
        val SUB = Color.parseColor(if (lightMode) "#64748B" else "#9DA3B4")
        val INK = if (lightMode) Color.parseColor("#0F172A") else Color.WHITE

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (lightMode) intArrayOf(Color.WHITE, Color.parseColor("#F8FAFC")) else intArrayOf(Color.parseColor("#11141E"), Color.parseColor("#0A0D14"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor(if (lightMode) "#E2E8F0" else "#38D4AF37"))
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }

        // Top App Header Row: [Logo] [NovaPulse / Official Android App / Free · Zero Ads] [4.9]
        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(16)
            }
        }
        val logoFrame = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(54), dp(54)).apply { marginEnd = dp(12) }
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor(if (lightMode) "#F1F5F9" else "#151926"))
                setStroke(dp(1), Color.parseColor(if (lightMode) "#CBD5E1" else "#66D4AF37"))
            }
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(14).toFloat()) }
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                setImageResource(R.drawable.ic_app_logo)
                scaleType = ImageView.ScaleType.CENTER_CROP
            })
        }
        val headInfo = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        headInfo.addView(TextView(activity).apply {
            text = "NovaPulse"; setTextColor(INK); textSize = 18.5f; setTypeface(null, Typeface.BOLD)
        })
        headInfo.addView(TextView(activity).apply {
            text = "Official Android App"; setTextColor(SUB); textSize = 11.4f
            setPadding(0, dp(2), 0, dp(6))
        })
        headInfo.addView(TextView(activity).apply {
            text = "Free · Zero Ads"
            setTextColor(Color.parseColor(if (lightMode) "#15803D" else "#4ADE80")); textSize = 10.2f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor(if (lightMode) "#DCFCE7" else "#1E22C55E"))
                setStroke(dp(1), Color.parseColor(if (lightMode) "#86EFAC" else "#4D22C55E"))
            }
            setPadding(dp(9), dp(3), dp(9), dp(3))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        val ratingTv = TextView(activity).apply {
            text = "4.9"; setTextColor(GREEN); textSize = 22f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.TOP or Gravity.END
        }
        topRow.addView(logoFrame); topRow.addView(headInfo); topRow.addView(ratingTv)
        card.addView(topRow)

        // 3-Column Metrics Strip: 36 Widgets | Live APK Size | 144Hz Ready
        val statsRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor(if (lightMode) "#F1F5F9" else "#131825"))
                setStroke(dp(1), Color.parseColor(if (lightMode) "#E2E8F0" else "#1AFFFFFF"))
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(15)
            }
        }
        fun addMetric(big: String, lbl: String, accent: Int = INK) {
            statsRow.addView(LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(TextView(activity).apply { text = big; setTextColor(accent); textSize = 19.5f; setTypeface(null, Typeface.BOLD) })
                addView(TextView(activity).apply { text = lbl; setTextColor(SUB); textSize = 11f; setPadding(0, dp(3), 0, 0) })
            })
        }
        addMetric("36", "Widgets", GOLD_LIGHT)
        addMetric(computeInstalledApkSizeMb(activity), "APK Size", INK)
        addMetric("144Hz", "Ready", Color.parseColor(if (lightMode) "#0284C7" else "#7DD3FC"))
        card.addView(statsRow)

        // Core Features List
        card.addView(TextView(activity).apply {
            text = "Core Features"; setTextColor(INK); textSize = 14.2f; setTypeface(null, Typeface.BOLD)
            setPadding(dp(2), 0, 0, dp(10))
        })
        val features = listOf(
            Triple("music", "NovaMusic Studio", "HD Music, AI Lyrics, Stories, Live Rooms"),
            Triple("book", "PYQ & Study Hub", "Class 12 UP Board papers, Formula Bank, Quiz"),
            Triple("grid", "36 Glass Widgets", "Clock, Dynamic Island, Google Dock, Color Wheel"),
            Triple("clock_hud", "Focus & HUD", "Exam Countdown, Weather, Night Shield")
        )
        for ((ic, fTitle, fSub) in features) {
            val fRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(11)
                }
            }
            fRow.addView(FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(11) }
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor(if (lightMode) "#FEF3C7" else "#1CD4AF37"))
                    setStroke(dp(1), Color.parseColor(if (lightMode) "#FDE68A" else "#35D4AF37"))
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                    setImageDrawable(AiGlyph(ic, GOLD_LIGHT))
                })
            })
            val fCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            fCol.addView(TextView(activity).apply { text = fTitle; setTextColor(INK); textSize = 13.6f; setTypeface(null, Typeface.BOLD) })
            fCol.addView(TextView(activity).apply { text = fSub; setTextColor(SUB); textSize = 11.2f; setPadding(0, dp(1), 0, 0) })
            fRow.addView(fCol)
            card.addView(fRow)
        }

        // Divider + Spec Rows
        card.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                topMargin = dp(4); bottomMargin = dp(11)
            }
            setBackgroundColor(Color.parseColor(if (lightMode) "#E2E8F0" else "#1AFFFFFF"))
        })
        val specs = listOf(
            "Developer" to "Mohammad Arshad · @Dark_eio",
            "Platform" to "Android 8.0+",
            "Package" to "com.darkeio.studypulse"
        )
        for ((k, v) in specs) {
            val sRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(9)
                }
            }
            sRow.addView(TextView(activity).apply {
                text = k; setTextColor(SUB); textSize = 12f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            sRow.addView(TextView(activity).apply {
                text = v
                setTextColor(if (k == "Package") SUB else INK)
                textSize = if (k == "Package") 11.5f else 12.6f
                setTypeface(if (k == "Package") Typeface.MONOSPACE else null, if (k == "Package") Typeface.NORMAL else Typeface.BOLD)
            })
            card.addView(sRow)
        }

        // Full-Width Bright Pill CTA: [↗ Open Official Website]
        val btnWeb = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor(if (lightMode) "#0F172A" else "#F8FAFC"))
            }
            setPadding(dp(16), dp(12), dp(16), dp(12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(6)
            }
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(8) }
                setImageDrawable(AiGlyph("external_link", if (lightMode) Color.WHITE else Color.parseColor("#0A0C12")))
            })
            addView(TextView(activity).apply {
                text = "Open Official Website"; setTextColor(if (lightMode) Color.WHITE else Color.parseColor("#0A0C12")); textSize = 13.5f; setTypeface(null, Typeface.BOLD)
            })
            setOnClickListener { openOfficialWebsite(activity) }
        }
        springTap(btnWeb)
        card.addView(btnWeb)
        return card
    }

    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    private fun buildDeveloperInfoCardView(activity: Activity, lightMode: Boolean = false): LinearLayout {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        fun springTap(v: View) {
            v.setOnTouchListener { t, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        t.animate().cancel()
                        t.animate().scaleX(0.94f).scaleY(0.94f).setDuration(68L).setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        t.animate().cancel()
                        t.animate().scaleX(1f).scaleY(1f).setDuration(165L).setInterpolator(OvershootInterpolator(1.5f)).start()
                    }
                }
                false
            }
        }

        val GOLD_LIGHT = Color.parseColor(if (lightMode) "#B45309" else "#F5D67B")
        val SUB = Color.parseColor(if (lightMode) "#64748B" else "#9DA3B4")
        val INK = if (lightMode) Color.parseColor("#0F172A") else Color.WHITE

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (lightMode) intArrayOf(Color.WHITE, Color.parseColor("#F8FAFC")) else intArrayOf(Color.parseColor("#11141E"), Color.parseColor("#090B12"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor(if (lightMode) "#E2E8F0" else "#44D4AF37"))
            }
            setPadding(dp(13), dp(13), dp(13), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }

        // Inner Nested Official Developer Identity Box
        val innerBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                if (lightMode) intArrayOf(Color.parseColor("#F8FAFC"), Color.parseColor("#F1F5F9")) else intArrayOf(Color.parseColor("#1A1F2E"), Color.parseColor("#121622"))
            ).apply {
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor(if (lightMode) "#E2E8F0" else "#2AFFFFFF"))
            }
            setPadding(dp(13), dp(11), dp(13), dp(13))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(14)
            }
        }

        val badgeTop = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            }
        }
        badgeTop.addView(TextView(activity).apply {
            text = "OFFICIAL DEVELOPER"
            setTextColor(Color.parseColor(if (lightMode) "#15803D" else "#4ADE80")); textSize = 9.8f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor(if (lightMode) "#DCFCE7" else "#1E22C55E"))
                setStroke(dp(1), Color.parseColor(if (lightMode) "#86EFAC" else "#5522C55E"))
            }
            setPadding(dp(9), dp(3), dp(9), dp(3))
        })
        badgeTop.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        val ownerSeal = NovaPremiumSystem.createVerifiedBadgeDrawable(NovaPremiumSystem.TIER_ULTRA, isOwner = true)
            ?: AiGlyph("verified_circle", GOLD_LIGHT)
        badgeTop.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
            setImageDrawable(ownerSeal)
        })
        innerBox.addView(badgeTop)

        val devRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val devBadge = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(54), dp(54)).apply { marginEnd = dp(13) }
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#0A0D14"))
                setStroke(dp(1), Color.parseColor("#55D4AF37"))
            }
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(14).toFloat()) }
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                setImageResource(R.drawable.ic_app_logo)
                scaleType = ImageView.ScaleType.CENTER_CROP
            })
        }
        val devMeta = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        devMeta.addView(TextView(activity).apply {
            text = "Mohammad Arshad"; setTextColor(INK); textSize = 18.2f; setTypeface(null, Typeface.BOLD)
        })
        devMeta.addView(TextView(activity).apply {
            text = "@Dark_eio"; setTextColor(SUB); textSize = 12.2f
            setPadding(0, dp(2), 0, dp(4))
        })
        devMeta.addView(TextView(activity).apply {
            text = "FOUNDER & LEAD DEVELOPER"
            setTextColor(GOLD_LIGHT); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
        })
        devRow.addView(devBadge); devRow.addView(devMeta)
        innerBox.addView(devRow)
        card.addView(innerBox)

        // Brand Identity Section
        card.addView(TextView(activity).apply {
            text = "NovaPulse"; setTextColor(INK); textSize = 20f; setTypeface(null, Typeface.BOLD)
            setPadding(dp(2), 0, 0, dp(4))
        })
        card.addView(TextView(activity).apply {
            text = "An independent app project, built with creativity and technology."
            setTextColor(SUB); textSize = 12.4f
            setPadding(dp(2), 0, dp(2), dp(12))
        })

        card.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply { bottomMargin = dp(12) }
            setBackgroundColor(Color.parseColor(if (lightMode) "#E2E8F0" else "#1AFFFFFF"))
        })

        // Creator Row
        val creatorRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        creatorRow.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(11) }
            setImageDrawable(AiGlyph("code", GOLD_LIGHT))
        })
        creatorRow.addView(LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(activity).apply { text = "Creator"; setTextColor(INK); textSize = 13.4f; setTypeface(null, Typeface.BOLD) })
            addView(TextView(activity).apply { text = "Mohammad Arshad"; setTextColor(SUB); textSize = 11.4f })
        })
        card.addView(creatorRow)

        // Official Website Row + Right-Aligned Visit Pill
        val webRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(13)
            }
        }
        webRow.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(11) }
            setImageDrawable(AiGlyph("globe", GOLD_LIGHT))
        })
        webRow.addView(LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            addView(TextView(activity).apply { text = "Official Website"; setTextColor(INK); textSize = 13.4f; setTypeface(null, Typeface.BOLD) })
            addView(TextView(activity).apply { text = "getnovapulse.vercel.app"; setTextColor(SUB); textSize = 11.4f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        })
        val btnVisit = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor(if (lightMode) "#F1F5F9" else "#161B29"))
                setStroke(dp(1), Color.parseColor(if (lightMode) "#CBD5E1" else "#40FFFFFF"))
            }
            setPadding(dp(13), dp(7), dp(13), dp(7))
            addView(TextView(activity).apply {
                text = "Visit"; setTextColor(INK); textSize = 12f; setTypeface(null, Typeface.BOLD)
            })
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginStart = dp(6) }
                setImageDrawable(AiGlyph("external_link", INK))
            })
            setOnClickListener { openOfficialWebsite(activity) }
        }
        springTap(btnVisit)
        webRow.addView(btnVisit)
        card.addView(webRow)

        // Vision Tagline Footer
        val visionRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(2), 0, 0)
        }
        visionRow.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply { marginEnd = dp(10) }
            setImageDrawable(AiGlyph("crown", GOLD_LIGHT))
        })
        visionRow.addView(TextView(activity).apply {
            text = "One Vision. Multiple Experiences."
            setTextColor(INK); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
        })
        card.addView(visionRow)

        return card
    }


    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    private fun buildPolicyPrivacyCardView(activity: Activity, lightMode: Boolean = false): LinearLayout {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        fun springTap(v: View) {
            v.setOnTouchListener { t, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        t.animate().cancel()
                        t.animate().scaleX(0.95f).scaleY(0.95f).setDuration(68L).setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        t.animate().cancel()
                        t.animate().scaleX(1f).scaleY(1f).setDuration(165L).setInterpolator(OvershootInterpolator(1.5f)).start()
                    }
                }
                false
            }
        }

        val GOLD_LIGHT = Color.parseColor(if (lightMode) "#B45309" else "#F5D67B")
        val GREEN = Color.parseColor(if (lightMode) "#15803D" else "#4ADE80")
        val SUB = Color.parseColor(if (lightMode) "#64748B" else "#9DA3B4")
        val INK = if (lightMode) Color.parseColor("#0F172A") else Color.WHITE

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (lightMode) intArrayOf(Color.WHITE, Color.parseColor("#F8FAFC")) else intArrayOf(Color.parseColor("#111623"), Color.parseColor("#0A0D14"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor(if (lightMode) "#BBF7D0" else "#441ED760"))
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }

        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(13)
            }
        }
        topRow.addView(FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(11) }
            background = GradientDrawable().apply {
                cornerRadius = dp(13).toFloat()
                setColor(Color.parseColor(if (lightMode) "#DCFCE7" else "#201ED760"))
                setStroke(dp(1), Color.parseColor(if (lightMode) "#86EFAC" else "#551ED760"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                setImageDrawable(AiGlyph("shield", GREEN))
            })
        })
        val headCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        headCol.addView(TextView(activity).apply {
            text = "Privacy Policy & Terms"; setTextColor(INK); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
        })
        headCol.addView(TextView(activity).apply {
            text = "NovaPulse Official Safety Guarantee"; setTextColor(SUB); textSize = 11f
        })
        topRow.addView(headCol)
        topRow.addView(TextView(activity).apply {
            text = "ZERO ADS"
            setTextColor(GREEN); textSize = 9.4f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.06f
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(Color.parseColor(if (lightMode) "#DCFCE7" else "#1E22C55E"))
                setStroke(dp(1), Color.parseColor(if (lightMode) "#86EFAC" else "#5022C55E"))
            }
            setPadding(dp(8), dp(4), dp(8), dp(4))
        })
        card.addView(topRow)

        val pillars = listOf(
            Triple("shield", "Zero Ads & Zero Data Selling", "100% ad-free experience. We never sell, rent, or share personal data with ad networks."),
            Triple("info", "Local-First Private Friend Chat", "Messages stay on your phone. Ephemeral Firebase delivery bridge deletes packets immediately after delivery — zero cloud chat history."),
            Triple("verified_circle", "Strict Per-Account Isolation", "Switching Google accounts keeps Nova AI chats, playlists, likes & history isolated per UID."),
            Triple("crown", "One-Time Lifetime Plans & Fair Use", "Plans (₹49–₹9,999) are one-time Lifetime with zero monthly auto-debit. All 36 Widgets, PYQ Hub & PDF Reader stay 100% Free forever."),
            Triple("globe", "Minimal Functional Permissions", "Only used for local PDFs/MP3s, optional Floating Pill HUD, Exam/Payment alerts, and optional live weather.")
        )
        pillars.forEachIndexed { idx, (ic, title, desc) ->
            if (idx > 0) {
                card.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                        topMargin = dp(8); bottomMargin = dp(8)
                    }
                    setBackgroundColor(Color.parseColor(if (lightMode) "#E2E8F0" else "#14FFFFFF"))
                })
            }
            val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP }
            row.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { topMargin = dp(2); marginEnd = dp(10) }
                setImageDrawable(AiGlyph(ic, if (idx % 2 == 0) GREEN else GOLD_LIGHT))
            })
            val c = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            c.addView(TextView(activity).apply { text = title; setTextColor(INK); textSize = 13f; setTypeface(null, Typeface.BOLD) })
            c.addView(TextView(activity).apply {
                text = desc; setTextColor(SUB); textSize = 11.2f
                setLineSpacing(dp(2).toFloat(), 1.12f); setPadding(0, dp(2), 0, 0)
            })
            row.addView(c)
            card.addView(row)
        }

        val btnWeb = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor(if (lightMode) "#F0FDF4" else "#182132"))
                setStroke(dp(1), Color.parseColor(if (lightMode) "#BBF7D0" else "#441ED760"))
            }
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(13)
            }
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(7) }
                setImageDrawable(AiGlyph("external_link", GREEN))
            })
            addView(TextView(activity).apply {
                text = "Read Full Policy on Official Website"; setTextColor(INK); textSize = 12.2f; setTypeface(null, Typeface.BOLD)
            })
            setOnClickListener { openOfficialWebsite(activity) }
        }
        springTap(btnWeb)
        card.addView(btnWeb)
        return card
    }

    /**
     * Clip-Free, 144Hz GPU-Smooth Thinking Wave Pill (Custom Canvas — ZERO top/bottom clipping!)
     * Draws a softly pulsing Golden Nova Sparkle + 3 smooth sinusoidal liquid-glow dots + "Thinking" shimmer.
     */
    private class NovaThinkingWaveView(ctx: Context) : View(ctx) {
        private val d = ctx.resources.displayMetrics.density
        private fun dpF(v: Float): Float = v * d

        private var phase = 0f
        private var anim: ValueAnimator? = null

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#141A29")
        }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpF(1f)
            color = Color.parseColor("#44D4AF37")
        }
        private val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#F5D67B")
        }
        private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = dpF(12.2f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val rect = RectF()
        private val sparkPath = Path()
        private val dotColors = intArrayOf(
            Color.parseColor("#F5D67B"),
            Color.parseColor("#7DD3FC"),
            Color.parseColor("#FDE68A")
        )

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            setMeasuredDimension(dpF(146f).toInt(), dpF(40f).toInt())
        }

        fun startWave() {
            stopWave()
            anim = ValueAnimator.ofFloat(0f, (Math.PI * 2.0).toFloat()).apply {
                duration = 1250L
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.RESTART
                interpolator = LinearInterpolator()
                addUpdateListener {
                    phase = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        fun stopWave() {
            anim?.cancel()
            anim = null
        }

        override fun onDetachedFromWindow() {
            stopWave()
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val pad = dpF(1f)
            rect.set(pad, pad, w - pad, h - pad)
            val rad = h / 2f
            canvas.drawRoundRect(rect, rad, rad, bgPaint)
            canvas.drawRoundRect(rect, rad, rad, rimPaint)

            val cy = h / 2f

            // 1. Breathing 4-point Golden Nova Sparkle on left (plenty of vertical margin — ZERO clip!)
            val scx = dpF(20f)
            val sBreath = 0.84f + 0.16f * kotlin.math.sin(phase.toDouble()).toFloat()
            val sr = dpF(6.2f) * sBreath
            haloPaint.color = Color.argb((44 + 28 * sBreath).toInt(), 245, 214, 123)
            canvas.drawCircle(scx, cy, sr * 1.45f, haloPaint)

            sparkPath.reset()
            sparkPath.moveTo(scx, cy - sr)
            sparkPath.quadTo(scx + sr * 0.22f, cy - sr * 0.22f, scx + sr, cy)
            sparkPath.quadTo(scx + sr * 0.22f, cy + sr * 0.22f, scx, cy + sr)
            sparkPath.quadTo(scx - sr * 0.22f, cy + sr * 0.22f, scx - sr, cy)
            sparkPath.quadTo(scx - sr * 0.22f, cy - sr * 0.22f, scx, cy - sr)
            sparkPath.close()
            canvas.drawPath(sparkPath, sparkPaint)

            // 2. Crisp "Thinking" soft shimmer text
            val textAlpha = (165 + 75 * (0.5f + 0.5f * kotlin.math.sin((phase - 0.5f).toDouble()).toFloat())).toInt().coerceIn(140, 245)
            textPaint.color = Color.argb(textAlpha, 226, 232, 240)
            val fm = textPaint.fontMetrics
            val textBaseline = cy - (fm.ascent + fm.descent) / 2f
            canvas.drawText("Thinking", dpF(34f), textBaseline, textPaint)

            // 3. 3 Smooth Sine-Wave Glowing Dots on right (±3.2dp float inside 40dp height -> ZERO clipping!)
            val startX = dpF(101f)
            val gapX = dpF(12.5f)
            val maxAmp = dpF(3.2f)
            for (i in 0 until 3) {
                val wave = kotlin.math.sin((phase - i * 1.05f).toDouble()).toFloat()
                val norm = (wave + 1f) * 0.5f // 0..1
                val cx = startX + i * gapX
                val dy = -wave * maxAmp
                val dotR = dpF(2.7f) + dpF(1.0f) * norm
                val col = dotColors[i]
                haloPaint.color = Color.argb((30 + 55 * norm).toInt(), Color.red(col), Color.green(col), Color.blue(col))
                canvas.drawCircle(cx, cy + dy, dotR * 1.9f, haloPaint)
                dotPaint.color = Color.argb((125 + 130 * norm).toInt(), Color.red(col), Color.green(col), Color.blue(col))
                canvas.drawCircle(cx, cy + dy, dotR, dotPaint)
            }
        }
    }

    /**
     * Renders Nova AI's full rich-formatted reply (rich text, playable song cards, tables, KV, stats,
     * cards, code blocks, subscription/playlists) directly into any Friend Chat bubble when @NovaAI is mentioned!
     */
    @SuppressLint("SetTextI18n")
    fun populateRichReplyIntoFriendBubble(
        activity: Activity,
        bubble: LinearLayout,
        replyText: String,
        richBlocksJson: String,
        songs: List<NovaTrack>,
        onPlaySong: (NovaTrack) -> Unit,
        onOpenPlaylist: ((NovaSpotifyTasteEngine.UserPlaylist) -> Unit)? = null,
        onRegisterPlayIcon: ((String, String, ImageView) -> Unit)? = null,
        onSongCardToggle: ((NovaTrack) -> Unit)? = null,
        lightMode: Boolean = false
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        val textPrimary = if (lightMode) Color.parseColor("#0F172A") else Color.parseColor("#F1F5F9")
        val textSecondary = if (lightMode) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        val textBody = if (lightMode) Color.parseColor("#1E293B") else Color.parseColor("#E2E8F0")
        val innerCardBg = if (lightMode) Color.parseColor("#F8FAFC") else Color.parseColor("#161D2E")
        val innerCardStroke = if (lightMode) Color.parseColor("#E2E8F0") else Color.parseColor("#24FFFFFF")
        val dividerCol = if (lightMode) Color.parseColor("#E2E8F0") else Color.parseColor("#1AFFFFFF")
        val songCardBg = if (lightMode) Color.WHITE else Color.parseColor("#171E30")
        val songCardStroke = if (lightMode) Color.parseColor("#E2E8F0") else Color.parseColor("#26FFFFFF")
        val accentHeading = if (lightMode) Color.parseColor("#1D4ED8") else Color.parseColor("#93C5FD")
        val brandTitleCol = if (lightMode) Color.parseColor("#0F172A") else Color.parseColor("#F5D67B")
        val playIconTint = if (lightMode) Color.WHITE else Color.parseColor("#080A10")
        val playBgCol = if (lightMode) Color.parseColor("#10B981") else Color.parseColor("#1ED760")

        fun makeBadge(label: String, tone: String): TextView {
            val (bg, stroke, fg) = resolvePillColors(tone, lightMode)
            return TextView(activity).apply {
                text = label; setTextColor(fg); textSize = 9.8f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(bg); setStroke(dp(1), stroke) }
                setPadding(dp(8), dp(3), dp(8), dp(3))
            }
        }

        val aiHead = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            }
        }
        aiHead.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(7) }
            setImageDrawable(createNovaAiEmblemDrawable())
        })
        aiHead.addView(TextView(activity).apply {
            text = "Nova AI"
            setTextColor(brandTitleCol)
            textSize = 12.6f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        aiHead.addView(makeBadge("AI", if (lightMode) "purple" else "gold"))
        bubble.addView(aiHead)

        if (replyText.isNotBlank()) {
            bubble.addView(TextView(activity).apply {
                text = buildRichFormattedText(replyText, d, lightMode)
                setTextColor(textPrimary)
                textSize = 13.8f
                setLineSpacing(dp(2).toFloat(), 1.16f)
            })
        }

        if (songs.isNotEmpty()) {
            val sWrap = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(9)
                }
            }
            for (trk in songs.take(4)) {
                val sRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat(); setColor(songCardBg); setStroke(dp(1), songCardStroke)
                    }
                    setPadding(dp(8), dp(7), dp(9), dp(7))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(6)
                    }
                }
                val ivArt = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(10) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    clipToOutline = true
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(10).toFloat()) }
                    }
                    setBackgroundColor(if (lightMode) Color.parseColor("#E2E8F0") else Color.parseColor("#1F2638"))
                }
                if (!trk.artworkUrl.isNullOrBlank()) {
                    try { Glide.with(activity).load(trk.artworkUrl).centerCrop().into(ivArt) } catch (_: Throwable) {}
                }
                val col = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
                }
                col.addView(TextView(activity).apply {
                    text = trk.title; setTextColor(textPrimary); textSize = 13f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                col.addView(TextView(activity).apply {
                    text = trk.artist.ifBlank { "NovaMusic" }; setTextColor(textSecondary); textSize = 10.8f
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                val curT = NovaMusicEngine.currentTrack
                val activeNow = curT != null && (curT.id == trk.id || curT.title.equals(trk.title, true)) && (NovaMusicEngine.isPlaying || NovaMusicEngine.isLoading)
                val ivPlay = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                    setImageDrawable(AiGlyph(if (activeNow) "pause" else "play", playIconTint))
                }
                onRegisterPlayIcon?.invoke(trk.id, trk.title, ivPlay)
                val doToggleSong = {
                    if (onSongCardToggle != null) {
                        onSongCardToggle.invoke(trk)
                    } else {
                        val c = NovaMusicEngine.currentTrack
                        val same = c != null && (c.id == trk.id || c.title.equals(trk.title, true))
                        if (same) {
                            NovaMusicEngine.togglePlayPause(activity)
                            val nowOn = NovaMusicEngine.isPlaying || NovaMusicEngine.isLoading
                            ivPlay.setImageDrawable(AiGlyph(if (nowOn) "pause" else "play", playIconTint))
                        } else {
                            onPlaySong(trk)
                            ivPlay.setImageDrawable(AiGlyph("pause", playIconTint))
                        }
                    }
                }
                val btnPlay = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(playBgCol) }
                    addView(ivPlay)
                    setOnClickListener { doToggleSong() }
                }
                sRow.setOnClickListener { doToggleSong() }
                sRow.addView(ivArt); sRow.addView(col); sRow.addView(btnPlay)
                sWrap.addView(sRow)
            }
            bubble.addView(sWrap)
        }

        val arr = try { JSONArray(richBlocksJson.ifBlank { "[]" }) } catch (_: Throwable) { JSONArray() }
        for (bi in 0 until arr.length()) {
            val bObj = arr.optJSONObject(bi) ?: continue
            val bt = bObj.optString("type", "").lowercase(Locale.ENGLISH)
            val blockCard = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(innerCardBg)
                    setStroke(dp(1), innerCardStroke)
                }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(8)
                }
            }
            when (bt) {
                "card" -> {
                    val title = bObj.optString("title", "").trim()
                    val body = bObj.optString("body", "").trim()
                    val pillRaw = bObj.optString("pill", "").trim()
                    if (pillRaw.isNotBlank()) {
                        val idx = pillRaw.indexOf(':')
                        val tone = if (idx > 0) pillRaw.substring(0, idx) else "blue"
                        val lbl = if (idx > 0) pillRaw.substring(idx + 1) else pillRaw
                        blockCard.addView(makeBadge(lbl.trim(), tone.trim()).apply {
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(5) }
                        })
                    }
                    if (title.isNotBlank()) {
                        blockCard.addView(TextView(activity).apply {
                            text = title; setTextColor(accentHeading); textSize = 13.4f; setTypeface(null, Typeface.BOLD)
                        })
                    }
                    if (body.isNotBlank()) {
                        blockCard.addView(TextView(activity).apply {
                            text = buildRichFormattedText(body, d, lightMode); setTextColor(textBody); textSize = 12.6f
                            setPadding(0, dp(4), 0, 0)
                        })
                    }
                    bubble.addView(blockCard)
                }
                "kv" -> {
                    val items = bObj.optJSONArray("items") ?: continue
                    val title = bObj.optString("title", "").trim()
                    if (title.isNotBlank()) {
                        blockCard.addView(TextView(activity).apply {
                            text = title; setTextColor(accentHeading); textSize = 13f; setTypeface(null, Typeface.BOLD)
                            setPadding(0, 0, 0, dp(6))
                        })
                    }
                    for (i in 0 until items.length()) {
                        val itObj = items.optJSONObject(i) ?: continue
                        if (i > 0) {
                            blockCard.addView(View(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                                setBackgroundColor(dividerCol)
                            })
                        }
                        val kTxt = itObj.optString("k", "").trim()
                        val pt = itObj.optString("pill", "").trim()
                        val vRaw = itObj.optString("v", "").trim()
                        val vClean = cleanFormulaTextForPill(vRaw)
                        val isEqOrLong = kTxt.length > 16 || vClean.length > 20 || vRaw.contains("$") || vRaw.contains("\\") || vClean.contains("→") || vClean.contains("⇌")
                        if (isEqOrLong) {
                            val vBox = LinearLayout(activity).apply {
                                orientation = LinearLayout.VERTICAL
                                setPadding(0, dp(8), 0, dp(8))
                            }
                            if (kTxt.isNotBlank()) {
                                vBox.addView(TextView(activity).apply {
                                    text = kTxt; setTextColor(textSecondary); textSize = 11.8f; setTypeface(null, Typeface.BOLD)
                                    setPadding(0, 0, 0, dp(5))
                                })
                            }
                            if (pt.isNotBlank()) {
                                val (bg, st, fg) = resolvePillColors(pt, lightMode)
                                vBox.addView(TextView(activity).apply {
                                    text = vClean; setTextColor(fg); textSize = 12.2f; setTypeface(null, Typeface.BOLD)
                                    background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(bg); setStroke(dp(1), st) }
                                    setPadding(dp(10), dp(7), dp(10), dp(7))
                                    setLineSpacing(dp(2).toFloat(), 1.15f)
                                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                                })
                            } else {
                                vBox.addView(TextView(activity).apply {
                                    text = buildRichFormattedText(vRaw, d, lightMode); setTextColor(textPrimary); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
                                    setLineSpacing(dp(2).toFloat(), 1.15f)
                                })
                            }
                            blockCard.addView(vBox)
                        } else {
                            val row = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                                setPadding(0, dp(7), 0, dp(7))
                            }
                            row.addView(TextView(activity).apply {
                                text = kTxt; setTextColor(textSecondary); textSize = 11.8f
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                            })
                            if (pt.isNotBlank()) row.addView(makeBadge(vClean, pt))
                            else row.addView(TextView(activity).apply { text = vClean; setTextColor(textPrimary); textSize = 12.2f; setTypeface(null, Typeface.BOLD) })
                            blockCard.addView(row)
                        }
                    }
                    bubble.addView(blockCard)
                }
                "table" -> {
                    val headers = bObj.optJSONArray("headers") ?: continue
                    val rows = bObj.optJSONArray("rows") ?: continue
                    val title = bObj.optString("title", "").trim()
                    if (title.isNotBlank()) {
                        blockCard.addView(TextView(activity).apply {
                            text = title; setTextColor(textPrimary); textSize = 13.2f; setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, dp(6))
                        })
                    }
                    val fColCnt = headers.length()
                    val fColW = IntArray(fColCnt) { c ->
                        var maxL = headers.optString(c, "").length
                        for (r in 0 until rows.length()) {
                            val cl = cleanFormulaTextForPill(rows.optJSONArray(r)?.optString(c, "").orEmpty()).length
                            if (cl > maxL) maxL = cl
                        }
                        dp((maxL * 7 + 24).coerceIn(88, 224))
                    }
                    val tInner = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                    val hRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(3), 0, dp(5)) }
                    for (c in 0 until fColCnt) {
                        hRow.addView(TextView(activity).apply {
                            text = headers.optString(c, ""); setTextColor(textSecondary); textSize = 11f; setTypeface(null, Typeface.BOLD)
                            setPadding(dp(4), 0, dp(4), 0)
                            layoutParams = LinearLayout.LayoutParams(fColW[c], ViewGroup.LayoutParams.WRAP_CONTENT)
                        })
                    }
                    tInner.addView(hRow)
                    for (r in 0 until rows.length()) {
                        val rArr = rows.optJSONArray(r) ?: continue
                        tInner.addView(View(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                            setBackgroundColor(dividerCol)
                        })
                        val rv = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(6), 0, dp(6)) }
                        for (c in 0 until fColCnt) {
                            rv.addView(TextView(activity).apply {
                                text = buildRichFormattedText(rArr.optString(c, "-"), d, lightMode)
                                setTextColor(if (c == 0) textPrimary else textBody); textSize = 11.6f
                                setPadding(dp(4), 0, dp(4), 0)
                                layoutParams = LinearLayout.LayoutParams(fColW[c], ViewGroup.LayoutParams.WRAP_CONTENT)
                            })
                        }
                        tInner.addView(rv)
                    }
                    blockCard.addView(HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false; addView(tInner) })
                    bubble.addView(blockCard)
                }
                "code", "terminal" -> {
                    val code = bObj.optString("code", "").trimEnd()
                    if (code.isNotBlank()) {
                        blockCard.background = GradientDrawable().apply {
                            cornerRadius = dp(13).toFloat()
                            setColor(Color.parseColor("#0F172A"))
                            setStroke(dp(1), Color.parseColor(if (lightMode) "#CBD5E1" else "#2AFFFFFF"))
                        }
                        blockCard.addView(makeBadge(bObj.optString("lang", bt.uppercase(Locale.ENGLISH)), if (bt == "terminal") "green" else "blue").apply {
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
                        })
                        blockCard.addView(HorizontalScrollView(activity).apply {
                            isHorizontalScrollBarEnabled = false
                            addView(TextView(activity).apply {
                                text = code; setTextColor(Color.parseColor(if (bt == "terminal") "#4ADE80" else "#BAE6FD"))
                                textSize = 11.4f; typeface = Typeface.MONOSPACE
                            })
                        })
                        bubble.addView(blockCard)
                    }
                }
                "stats" -> {
                    val items = bObj.optJSONArray("items") ?: continue
                    val gRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
                    }
                    for (i in 0 until items.length().coerceAtMost(3)) {
                        val itObj = items.optJSONObject(i) ?: continue
                        val (bg, st, fg) = resolvePillColors(itObj.optString("tone", "blue"), lightMode)
                        gRow.addView(LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(bg); setStroke(dp(1), st) }
                            setPadding(dp(9), dp(8), dp(9), dp(8))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (i < items.length() - 1) marginEnd = dp(6) }
                            addView(TextView(activity).apply { text = itObj.optString("value", ""); setTextColor(fg); textSize = 15f; setTypeface(null, Typeface.BOLD) })
                            addView(TextView(activity).apply { text = itObj.optString("label", ""); setTextColor(textSecondary); textSize = 10f })
                        })
                    }
                    bubble.addView(gRow)
                }
                "subscription" -> {
                    val plan = NovaPremiumSystem.getMusicPlan(activity)
                    val pName = NovaPremiumSystem.getPlanDisplayName(plan)
                    blockCard.addView(TextView(activity).apply {
                        text = "Active Plan: $pName • ${NovaPremiumSystem.getAudioQualityShortTag(activity)}"
                        setTextColor(if (lightMode) Color.parseColor("#B45309") else Color.parseColor("#F5D67B"))
                        textSize = 13f; setTypeface(null, Typeface.BOLD)
                    })
                    bubble.addView(blockCard)
                }
                "playlists" -> {
                    val pls = NovaSpotifyTasteEngine.getUserPlaylists(activity)
                    blockCard.addView(TextView(activity).apply {
                        text = "Playlists (${pls.size}): " + pls.take(4).joinToString(", ") { "${it.name} (${it.tracks.size})" }.ifBlank { "None yet" }
                        setTextColor(accentHeading); textSize = 12.4f
                    })
                    bubble.addView(blockCard)
                }
                "app_info" -> bubble.addView(buildAppInfoCardView(activity, lightMode))
                "developer_info" -> bubble.addView(buildDeveloperInfoCardView(activity, lightMode))
                "policy_info" -> bubble.addView(buildPolicyPrivacyCardView(activity, lightMode))
            }
        }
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

        var isClosingAiChat = false
        var closeAiChatAction: (() -> Unit)? = null
        val dlg = object : Dialog(activity) {
            @Suppress("DEPRECATION")
            override fun onBackPressed() {
                closeAiChatAction?.invoke() ?: super.onBackPressed()
            }
        }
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

        // Live Play/Pause button registry synced with NovaMusicEngine + Optimistic Grace Lock (ZERO flicker / auto-off!)
        data class PlayBtnBinding(val trackId: String, val trackTitle: String, val bgView: FrameLayout, val iconView: ImageView)
        val livePlayBindings = mutableListOf<PlayBtnBinding>()
        var optimisticTrackId = ""
        var optimisticTrackTitle = ""
        var optimisticUntilMs = 0L

        fun syncAllSongPlayButtons() {
            val curTrack = NovaMusicEngine.currentTrack
            val playing = NovaMusicEngine.isPlaying
            val loading = NovaMusicEngine.isLoading
            val now = System.currentTimeMillis()
            for (b in livePlayBindings) {
                val isSameTrack = curTrack != null && (
                    curTrack.id == b.trackId ||
                    (b.trackTitle.isNotBlank() && curTrack.title.equals(b.trackTitle, ignoreCase = true))
                )
                val isOptimisticMatch = now < optimisticUntilMs && (
                    (optimisticTrackId.isNotBlank() && optimisticTrackId == b.trackId) ||
                    (optimisticTrackTitle.isNotBlank() && b.trackTitle.equals(optimisticTrackTitle, ignoreCase = true))
                )
                val showPause = (isSameTrack && (playing || loading)) || isOptimisticMatch
                b.iconView.setImageDrawable(AiGlyph(if (showPause) "pause" else "play", Color.parseColor("#080A10")))
                b.bgView.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (showPause) Color.parseColor("#22C55E") else Color.parseColor("#1ED760"))
                    if (isSameTrack || isOptimisticMatch) {
                        setStroke(dp(2), if (loading || isOptimisticMatch) Color.parseColor("#FDE68A") else Color.parseColor("#88FFFFFF"))
                    }
                }
            }
        }

        var lastAiSongTapMs = 0L
        fun triggerTrackPlayWithLock(track: NovaTrack) {
            val now = System.currentTimeMillis()
            if (now - lastAiSongTapMs < 420L) return
            lastAiSongTapMs = now
            val cur = NovaMusicEngine.currentTrack
            val same = cur != null && (cur.id == track.id || cur.title.equals(track.title, ignoreCase = true))
            if (same && (NovaMusicEngine.isPlaying || NovaMusicEngine.isLoading)) {
                optimisticTrackId = ""; optimisticTrackTitle = ""; optimisticUntilMs = 0L
                NovaMusicEngine.togglePlayPause(activity)
                syncAllSongPlayButtons()
            } else {
                optimisticTrackId = track.id
                optimisticTrackTitle = track.title
                optimisticUntilMs = now + 4500L
                if (same) NovaMusicEngine.togglePlayPause(activity) else onPlaySong(track)
                syncAllSongPlayButtons()
            }
        }

        val musicStateListener: (NovaTrack?, Boolean) -> Unit = { _, _ ->
            mainHandler.post {
                if (dlg.isShowing) syncAllSongPlayButtons()
            }
        }
        NovaMusicEngine.addListener(musicStateListener)

        val aiDialogHost = FrameLayout(activity).apply {
            setBackgroundColor(Color.TRANSPARENT)
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val aiScrim = View(activity).apply {
            setBackgroundColor(Color.BLACK)
            alpha = 0f
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        // Root FrameLayout so floating glass footer overlays smoothly with ZERO solid bar behind it!
        val rootFrame = FrameLayout(activity).apply {
            setBackgroundColor(Color.parseColor("#07090F"))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        aiDialogHost.addView(aiScrim)
        aiDialogHost.addView(rootFrame)

        // 1. FULL-BLEED MESSAGES SCROLL AREA (glides smoothly behind floating glass header & footer!)
        val msgScroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val msgCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(82), dp(12), dp(104))
        }
        msgScroll.addView(msgCol)
        rootFrame.addView(msgScroll)

        // 2. FLAGSHIP FLOATING ROUNDED SMOKED-GLASS HEADER CAPSULE (Twin of Bottom Floating Glass Pill!)
        val headerDock = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.parseColor("#F507090F"),
                    Color.parseColor("#BA07090F"),
                    Color.TRANSPARENT
                )
            )
            setPadding(dp(12), dp(10), dp(12), dp(12))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        }
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#EC181F30"), Color.parseColor("#F20E131F"))
            ).apply {
                cornerRadius = dp(29).toFloat()
                setStroke(dp(1), Color.parseColor("#54D4AF37"))
            }
            elevation = dp(10).toFloat()
            setPadding(dp(9), dp(7), dp(9), dp(7))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58))
        }
        val btnBack = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(9) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1DFFFFFF"))
                setStroke(dp(1), Color.parseColor("#2BFFFFFF"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                setImageDrawable(AiGlyph("back", Color.WHITE))
            })
            setOnClickListener { closeAiChatAction?.invoke() ?: dlg.dismiss() }
        }
        springTap(btnBack, 0.88f)

        // Glowing Emblem with Live Green Pulse Dot perched neatly on its bottom-right rim!
        val emblemWrap = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
        }
        val ivEmblem = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setImageDrawable(createNovaAiEmblemDrawable())
        }
        val liveDot = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.BOTTOM or Gravity.END).apply {
                marginEnd = dp(1); bottomMargin = dp(1)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1ED760"))
                setStroke(dp(2), Color.parseColor("#0E131F"))
            }
        }
        emblemWrap.addView(ivEmblem)
        emblemWrap.addView(liveDot)

        val titleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
        }
        val titleRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brandSpan = SpannableStringBuilder().apply {
            append("Nova ")
            val s = length
            append("AI")
            setSpan(ForegroundColorSpan(Color.parseColor("#F5D67B")), s, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        titleRow.addView(TextView(activity).apply {
            text = brandSpan
            setTextColor(Color.WHITE)
            textSize = 16.4f
            setTypeface(null, Typeface.BOLD)
        })
        titleRow.addView(TextView(activity).apply {
            text = "PRO"
            setTextColor(Color.parseColor("#F5D67B"))
            textSize = 8.4f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.08f
            background = GradientDrawable().apply {
                cornerRadius = dp(7).toFloat()
                setColor(Color.parseColor("#24D4AF37"))
                setStroke(dp(1), Color.parseColor("#55F5D67B"))
            }
            setPadding(dp(6), dp(2), dp(6), dp(2))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(7)
            }
        })
        val defaultSubText = "Online • Music, Plans & Study"
        val tvHeaderSub = TextView(activity).apply {
            text = defaultSubText
            setTextColor(Color.parseColor("#9DA3B4"))
            textSize = 11f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        titleCol.addView(titleRow)
        titleCol.addView(tvHeaderSub)

        // Frosted Circular 3-Dot Overflow Menu Button (New Chat + Delete Chat)
        val btnMenu = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1AFFFFFF"))
                setStroke(dp(1), Color.parseColor("#3AD4AF37"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                setImageDrawable(AiGlyph("dots", Color.parseColor("#F5D67B")))
            })
        }
        springTap(btnMenu, 0.88f)

        val openNovaAiProfileInfo = {
            val pDlg = Dialog(activity)
            pDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val sheet = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#FA151B2A"), Color.parseColor("#FC0B0E17"))
                ).apply {
                    val r = dp(28).toFloat()
                    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                    setStroke(dp(1), Color.parseColor("#55D4AF37"))
                }
                setPadding(dp(20), dp(12), dp(20), dp(22))
            }
            sheet.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply { bottomMargin = dp(16) }
                background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#55FFFFFF")) }
            })
            val bigAvWrap = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(76), dp(76)).apply { bottomMargin = dp(12) }
            }
            bigAvWrap.addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                setImageDrawable(createNovaAiEmblemDrawable())
            })
            bigAvWrap.addView(View(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.BOTTOM or Gravity.END).apply {
                    marginEnd = dp(3); bottomMargin = dp(3)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1ED760")); setStroke(dp(3), Color.parseColor("#0B0E17"))
                }
            })
            sheet.addView(bigAvWrap)

            val nmRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            nmRow.addView(TextView(activity).apply {
                text = brandSpan; setTextColor(Color.WHITE); textSize = 21f; setTypeface(null, Typeface.BOLD)
            })
            nmRow.addView(makeBadgePill("PRO • ACTIVE", "gold").apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(8) }
            })
            sheet.addView(nmRow)
            sheet.addView(TextView(activity).apply {
                text = "Personal Music, Study & Friend-Chat AI Assistant"
                setTextColor(Color.parseColor("#9DA3B4")); textSize = 12.2f; gravity = Gravity.CENTER
                setPadding(dp(8), dp(5), dp(8), dp(14))
            })

            val capCard = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat(); setColor(Color.parseColor("#121726")); setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                }
                setPadding(dp(14), dp(11), dp(14), dp(11))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(14)
                }
            }
            val caps = listOf(
                Triple("Exact Song & Auto-Play", "Type any song name or 'play ...' for live catalog match", "green:MUSIC"),
                Triple("@NovaAI in Friend Chat", "Mention @NovaAI in any friend chat for instant rich replies", "gold:@TAG"),
                Triple("Rich Study & Formulas", "Math, Physics, Chemistry formulas, tables & code blocks", "blue:STUDY"),
                Triple("Live Plans & Playlists", "Check downloads, stories quota & manage playlists", "purple:LIVE")
            )
            caps.forEachIndexed { ci, (ct, cs, cp) ->
                if (ci > 0) {
                    capCard.addView(View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply { topMargin = dp(8); bottomMargin = dp(8) }
                        setBackgroundColor(Color.parseColor("#14FFFFFF"))
                    })
                }
                val r = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                val tc = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) } }
                tc.addView(TextView(activity).apply { text = ct; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD) })
                tc.addView(TextView(activity).apply { text = cs; setTextColor(Color.parseColor("#8D99AE")); textSize = 10.8f })
                val (pt, pl) = parseToneAndLabel(cp, "blue")
                r.addView(tc); r.addView(makeBadgePill(pl, pt))
                capCard.addView(r)
            }
            sheet.addView(capCard)

            val btnDone = TextView(activity).apply {
                text = "Close"; gravity = Gravity.CENTER; setTextColor(Color.parseColor("#0A0C12")); textSize = 13.5f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#F5D67B"), Color.parseColor("#D4AF37"))
                ).apply { cornerRadius = dp(999).toFloat() }
                setPadding(dp(16), dp(11), dp(16), dp(11))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setOnClickListener { pDlg.dismiss() }
            }
            springTap(btnDone, 0.95f)
            sheet.addView(btnDone)

            pDlg.setContentView(sheet)
            pDlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setGravity(Gravity.BOTTOM)
                setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setDimAmount(0.68f)
            }
            pDlg.show()
            sheet.translationY = dp(220).toFloat()
            sheet.animate().translationY(0f).setDuration(210L).setInterpolator(DecelerateInterpolator()).start()
        }
        val profileTapArea = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(emblemWrap)
            addView(titleCol)
            setOnClickListener { openNovaAiProfileInfo() }
        }
        springTap(profileTapArea, 0.96f)

        header.addView(btnBack)
        header.addView(profileTapArea)
        header.addView(btnMenu)
        headerDock.addView(header)
        rootFrame.addView(headerDock)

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
            if (isClosingAiChat) return@setOnApplyWindowInsetsListener insets
            val sysTop = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            val effectiveBottom = maxOf(imeBottom, navBottom)
            headerDock.setPadding(dp(12), dp(10) + sysTop, dp(12), dp(12))
            (menuCard.layoutParams as FrameLayout.LayoutParams).topMargin = dp(74) + sysTop
            floatingBottomWrap.setPadding(dp(12), dp(4), dp(12), dp(12) + effectiveBottom)
            msgCol.setPadding(dp(12), dp(84) + sysTop, dp(12), dp(104) + effectiveBottom)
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

            val curT = NovaMusicEngine.currentTrack
            val isSameNow = curT != null && (curT.id == track.id || curT.title.equals(track.title, ignoreCase = true))
            val isNowPlaying = isSameNow && (NovaMusicEngine.isPlaying || NovaMusicEngine.isLoading)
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
                setOnClickListener { triggerTrackPlayWithLock(track) }
            }
            livePlayBindings.add(PlayBtnBinding(track.id, track.title, btnPlay, ivPlayIcon))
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

            card.setOnClickListener { triggerTrackPlayWithLock(track) }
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
                "app_info" -> buildAppInfoCardView(activity)
                "developer_info" -> buildDeveloperInfoCardView(activity)
                "policy_info" -> buildPolicyPrivacyCardView(activity)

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
                    val colHasWide = BooleanArray(colCount)
                    val colMaxLen = IntArray(colCount) { headers.optString(it, "").length }
                    for (r in 0 until rows.length()) {
                        val rArr = rows.optJSONArray(r) ?: continue
                        for (c in 0 until colCount) {
                            val cr = rArr.optString(c, "")
                            val cl = cleanFormulaTextForPill(cr)
                            if (cl.length > colMaxLen[c]) colMaxLen[c] = cl.length
                            if (cl.length > 18 || cr.contains("$") || cr.contains("\\") || cl.contains("→") || cl.contains("⇌")) colHasWide[c] = true
                        }
                    }
                    val useScrollTable = colCount > 3 || colHasWide.any { it }
                    val colWidthsPx = IntArray(colCount) { c ->
                        val dpW = when {
                            colHasWide[c] -> (colMaxLen[c] * 7 + 26).coerceIn(136, 236)
                            else -> (colMaxLen[c] * 8 + 24).coerceIn(82, 156)
                        }
                        dp(dpW)
                    }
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
                            setPadding(dp(4), 0, dp(4), 0)
                            layoutParams = LinearLayout.LayoutParams(
                                if (!useScrollTable) 0 else colWidthsPx[c],
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                if (!useScrollTable) (if (c == 0) 1.4f else 1f) else 0f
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
                                if (!useScrollTable) 0 else colWidthsPx[c],
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                if (!useScrollTable) (if (c == 0) 1.4f else 1f) else 0f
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

                    if (useScrollTable) {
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
                        val kTxt = itObj.optString("k", "").trim()
                        val pillTone = itObj.optString("pill", "").trim()
                        val valRaw = itObj.optString("v", "").trim()
                        val valClean = cleanFormulaTextForPill(valRaw)
                        val isEqOrLong = kTxt.length > 16 || valClean.length > 20 || valRaw.contains("$") || valRaw.contains("\\") || valClean.contains("→") || valClean.contains("⇌")
                        if (isEqOrLong) {
                            val vBox = LinearLayout(activity).apply {
                                orientation = LinearLayout.VERTICAL
                                setPadding(0, dp(9), 0, dp(9))
                            }
                            if (kTxt.isNotBlank()) {
                                vBox.addView(TextView(activity).apply {
                                    text = kTxt
                                    setTextColor(Color.parseColor("#94A3B8")); textSize = 12f; setTypeface(null, Typeface.BOLD)
                                    setPadding(0, 0, 0, dp(6))
                                })
                            }
                            if (pillTone.isNotBlank()) {
                                val (bg, st, fg) = resolvePillColors(pillTone)
                                vBox.addView(TextView(activity).apply {
                                    text = valClean
                                    setTextColor(fg); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                                    background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(bg); setStroke(dp(1), st) }
                                    setPadding(dp(11), dp(8), dp(11), dp(8))
                                    setLineSpacing(dp(2).toFloat(), 1.18f)
                                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                                })
                            } else {
                                vBox.addView(TextView(activity).apply {
                                    text = buildRichFormattedText(valRaw, d)
                                    setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD)
                                    setLineSpacing(dp(2).toFloat(), 1.16f)
                                })
                            }
                            card.addView(vBox)
                        } else {
                            val row = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                                setPadding(0, dp(8), 0, dp(8))
                            }
                            row.addView(TextView(activity).apply {
                                text = kTxt
                                setTextColor(Color.parseColor("#8D99AE")); textSize = 12.2f
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                            })
                            if (pillTone.isNotBlank()) {
                                row.addView(makeBadgePill(valClean, pillTone))
                            } else {
                                row.addView(TextView(activity).apply {
                                    text = valClean; setTextColor(Color.WHITE); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                                })
                            }
                            card.addView(row)
                        }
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
        var activeThinkingWaveView: NovaThinkingWaveView? = null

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
            activeThinkingWaveView?.stopWave()
            activeThinkingWaveView = null
        }

        fun createAnimatedTypingPillView(): LinearLayout {
            stopTypingPillAnim()
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.START
                clipChildren = false
                clipToPadding = false
                setPadding(0, dp(2), 0, dp(2))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(10)
                }
            }
            val waveView = NovaThinkingWaveView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            row.addView(waveView)
            waveView.startWave()
            activeThinkingWaveView = waveView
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

                // Deferred rich views list: stays hidden until text finishes streaming so cards NEVER appear before text!
                val deferredRichViews = mutableListOf<View>()
                fun revealDeferredRichViewsSmoothly() {
                    if (deferredRichViews.isEmpty()) return
                    deferredRichViews.forEachIndexed { vi, v ->
                        v.visibility = View.VISIBLE
                        v.alpha = 0f
                        v.translationY = dp(14).toFloat()
                        v.animate()
                            .alpha(1f)
                            .translationY(0f)
                            .setStartDelay(vi * 65L)
                            .setDuration(250L)
                            .setInterpolator(DecelerateInterpolator())
                            .start()
                    }
                    msgScroll.post { msgScroll.fullScroll(View.FOCUS_DOWN) }
                }

                val willAnimateText = isLastAiAnim && m.text.length > 4

                // Message text with Fluid Word-Cascade Reveal (ALWAYS finishes BEFORE rich cards slide in!)
                if (m.text.isNotBlank()) {
                    val tvBody = TextView(activity).apply {
                        setTextColor(Color.WHITE)
                        textSize = 14f
                        setLineSpacing(dp(3).toFloat(), 1.16f)
                        if (m.isUser) maxWidth = dp(268)
                    }
                    bubble.addView(tvBody)

                    if (willAnimateText) {
                        val fullFormatted = buildRichFormattedText(m.text, d)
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
                        val stride = (wordStops.size / 18).coerceIn(1, 3)
                        tvBody.alpha = 0.25f
                        tvBody.animate().alpha(1f).setDuration(200L).start()
                        val r = object : Runnable {
                            override fun run() {
                                if (!dlg.isShowing) return
                                stepIdx = (stepIdx + stride).coerceAtMost(wordStops.size - 1)
                                val endChar = wordStops[stepIdx]
                                tvBody.text = fullFormatted.subSequence(0, endChar)
                                if (stepIdx < wordStops.size - 1) {
                                    mainHandler.postDelayed(this, 22L)
                                } else {
                                    tvBody.text = fullFormatted
                                    revealDeferredRichViewsSmoothly()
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
                    if (willAnimateText) {
                        songSection.visibility = View.GONE
                        deferredRichViews.add(songSection)
                    } else if (isLastAiAnim) {
                        songSection.alpha = 0f; songSection.translationY = dp(12).toFloat()
                        songSection.animate().alpha(1f).translationY(0f).setDuration(250L).setInterpolator(DecelerateInterpolator()).start()
                    }
                    bubble.addView(songSection)
                }

                // Native Ultra-Rich Blocks (Subscription, Playlists, Tables, KV, Stats, Verdict/Info/Warning/Quote/Expandable/Code/Timeline!)
                if (!m.isUser && hasRichBlocks) {
                    for (bi in 0 until richArr.length()) {
                        val bObj = richArr.optJSONObject(bi) ?: continue
                        val rendered = renderRichBlock(bObj) { renderAllMessagesFn(false) } ?: continue
                        if (willAnimateText) {
                            rendered.visibility = View.GONE
                            deferredRichViews.add(rendered)
                        } else if (isLastAiAnim) {
                            rendered.alpha = 0f; rendered.translationY = dp(12).toFloat()
                            rendered.animate().alpha(1f).translationY(0f).setStartDelay(bi * 60L).setDuration(250L).setInterpolator(DecelerateInterpolator()).start()
                        }
                        bubble.addView(rendered)
                    }
                }

                // Clean Deduplicated Action Chips ONLY (ZERO unwanted Copy button on normal replies — long-press any bubble to copy!)
                if (!m.isUser) {
                    val dedupBtns = normalizeButtons(m.buttons)
                    if (dedupBtns.isNotEmpty()) {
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

                        val actionsScroll = HorizontalScrollView(activity).apply {
                            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                topMargin = dp(10)
                            }
                            addView(actionsRow)
                        }
                        if (willAnimateText) {
                            actionsScroll.visibility = View.GONE
                            deferredRichViews.add(actionsScroll)
                        }
                        bubble.addView(actionsScroll)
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

                // Background Auto-Play when user asks to play a song + lock Play/Pause icon to Pause!
                if (reply.action == "PLAY_SONG" && reply.songs.isNotEmpty()) {
                    val trkToPlay = reply.songs.first()
                    optimisticTrackId = trkToPlay.id
                    optimisticTrackTitle = trkToPlay.title
                    optimisticUntilMs = System.currentTimeMillis() + 3400L
                    onPlaySong(trkToPlay)
                    syncAllSongPlayButtons()
                    mainHandler.postDelayed({ if (dlg.isShowing) syncAllSongPlayButtons() }, 1000L)
                } else if (reply.action == "ADD_QUEUE" && reply.songs.isNotEmpty()) {
                    val pos = NovaSpotifyTasteEngine.addToQueue(reply.songs.first())
                    Toast.makeText(activity, "Queued #$pos • ${reply.songs.first().title}", Toast.LENGTH_SHORT).show()
                }
            }
        }

        btnSend.setOnClickListener { submitPromptFn(etPrompt.text.toString()) }

        val screenWAi = activity.resources.displayMetrics.widthPixels.toFloat()
        var aiBackInvokedCb: Any? = null

        fun closeAiChatSmoothly() {
            if (isClosingAiChat) return
            if (menuBackdrop.visibility == View.VISIBLE) { closeOverflowMenu(); return }
            isClosingAiChat = true
            activeRevealTask?.let { mainHandler.removeCallbacks(it) }
            try {
                val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.hideSoftInputFromWindow(etPrompt.windowToken, 0)
            } catch (_: Throwable) {}
            aiScrim.animate().cancel()
            rootFrame.animate().cancel()
            aiScrim.animate().alpha(0f).setDuration(175L).start()
            rootFrame.animate()
                .translationX(screenWAi)
                .setDuration(190L)
                .setInterpolator(PathInterpolator(0.25f, 0.85f, 0.25f, 1.0f))
                .withEndAction { try { dlg.dismiss() } catch (_: Throwable) {} }
                .start()
        }
        closeAiChatAction = { closeAiChatSmoothly() }

        dlg.setOnDismissListener {
            activeRevealTask?.let { mainHandler.removeCallbacks(it) }
            setHeaderThinking(false)
            NovaMusicEngine.removeListener(musicStateListener)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                (aiBackInvokedCb as? android.window.OnBackInvokedCallback)?.let { cb ->
                    try { dlg.onBackInvokedDispatcher.unregisterOnBackInvokedCallback(cb) } catch (_: Throwable) {}
                }
            }
        }

        dlg.setContentView(aiDialogHost)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setWindowAnimations(0)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                val cb = android.window.OnBackInvokedCallback { closeAiChatSmoothly() }
                aiBackInvokedCb = cb
                dlg.onBackInvokedDispatcher.registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb
                )
            } catch (_: Throwable) {}
        }
        rootFrame.translationX = screenWAi
        aiScrim.alpha = 0f
        dlg.show()
        renderAllMessagesFn(false)
        rootFrame.post {
            if (!isClosingAiChat && dlg.isShowing) {
                aiScrim.animate().alpha(0.32f).setDuration(200L).start()
                rootFrame.animate()
                    .translationX(0f)
                    .setDuration(210L)
                    .setInterpolator(PathInterpolator(0.20f, 0.90f, 0.20f, 1.0f))
                    .start()
            }
        }
    }
}
