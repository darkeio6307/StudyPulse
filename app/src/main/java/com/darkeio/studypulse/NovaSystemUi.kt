package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * NovaSystemUi v1.0 — Solo Leveling Hologram Interface + Floating [NOTIFICATION] Overlay Card
 * - Dedicated System Tab with 4 sub-tabs: [STATUS], [QUESTS], [LIMITS], [SHOP]
 * - Authentic double-border neon hologram frames with corner tech-brackets & Winter Frost sheen
 * - Floating Solo Leveling [NOTIFICATION] Overlay Card (in-app + over other apps)
 * - Zero workout clutter — 100% Class 12 Board Ascension focused!
 */
object NovaSystemUi {

    private val mainHandler = Handler(Looper.getMainLooper())

    // ================= SOLO LEVELING HOLOGRAM DRAWABLES =================

    private class HologramBoxDrawable(
        private val accentColor: Int,
        private val secondaryColor: Int,
        private val bgTop: Int,
        private val bgBot: Int,
        private val cornerPx: Float,
        private val density: Float,
        private val frostSheen: Boolean = true
    ) : Drawable() {

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * density
        }
        private val innerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.9f * density
            color = Color.argb(72, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        }
        private val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.4f * density
            strokeCap = Paint.Cap.ROUND
            color = Color.parseColor("#E0F2FE")
        }
        private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val outerRect = RectF()
        private val innerRect = RectF()
        private var lastW = -1
        private var lastH = -1

        override fun onBoundsChange(bounds: Rect) {
            super.onBoundsChange(bounds)
            val w = bounds.width()
            val h = bounds.height()
            if (w <= 0 || h <= 0) return
            if (w != lastW || h != lastH) {
                lastW = w
                lastH = h
                val pad = 1.5f * density
                outerRect.set(bounds.left + pad, bounds.top + pad, bounds.right - pad, bounds.bottom - pad)
                val inPad = 5.5f * density
                innerRect.set(bounds.left + inPad, bounds.top + inPad, bounds.right - inPad, bounds.bottom - inPad)
                bgPaint.shader = LinearGradient(
                    outerRect.left, outerRect.top, outerRect.right, outerRect.bottom,
                    bgTop, bgBot, Shader.TileMode.CLAMP
                )
                borderPaint.shader = LinearGradient(
                    outerRect.left, outerRect.top, outerRect.right, outerRect.bottom,
                    accentColor, secondaryColor, Shader.TileMode.CLAMP
                )
                sheenPaint.shader = LinearGradient(
                    0f, outerRect.top, 0f, outerRect.top + 28f * density,
                    Color.argb(38, 224, 242, 254), Color.TRANSPARENT, Shader.TileMode.CLAMP
                )
            }
        }

        override fun draw(canvas: Canvas) {
            if (lastW <= 0 || lastH <= 0) {
                onBoundsChange(bounds)
                if (lastW <= 0 || lastH <= 0) return
            }
            val clipPath = Path().apply { addRoundRect(outerRect, cornerPx, cornerPx, Path.Direction.CW) }
            canvas.drawPath(clipPath, bgPaint)

            if (frostSheen) {
                canvas.save()
                canvas.clipPath(clipPath)
                canvas.drawRect(outerRect.left, outerRect.top, outerRect.right, outerRect.top + 28f * density, sheenPaint)
                canvas.restore()
            }

            canvas.drawRoundRect(outerRect, cornerPx, cornerPx, borderPaint)
            canvas.drawRoundRect(innerRect, (cornerPx - 4f * density).coerceAtLeast(4f), (cornerPx - 4f * density).coerceAtLeast(4f), innerBorderPaint)

            // 4 crisp corner tech-brackets
            val bLen = 12f * density
            val inset = 6.5f * density
            val l = bounds.left + inset
            val t = bounds.top + inset
            val r = bounds.right - inset
            val b = bounds.bottom - inset
            canvas.drawLine(l, t + bLen, l, t, bracketPaint); canvas.drawLine(l, t, l + bLen, t, bracketPaint)
            canvas.drawLine(r - bLen, t, r, t, bracketPaint); canvas.drawLine(r, t, r, t + bLen, bracketPaint)
            canvas.drawLine(l, b - bLen, l, b, bracketPaint); canvas.drawLine(l, b, l + bLen, b, bracketPaint)
            canvas.drawLine(r - bLen, b, r, b, bracketPaint); canvas.drawLine(r, b, r, b - bLen, bracketPaint)
        }

        override fun setAlpha(alpha: Int) {
            bgPaint.alpha = alpha
            borderPaint.alpha = alpha
        }

        override fun setColorFilter(cf: ColorFilter?) {
            bgPaint.colorFilter = cf
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private class RankHexDrawable(
        private val rankCode: String,
        private val accentColor: Int,
        private val density: Float
    ) : Drawable() {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(52, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f * density
            color = accentColor
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val cx = b.exactCenterX()
            val cy = b.exactCenterY()
            val rad = minOf(b.width(), b.height()) * 0.45f
            val hex = Path()
            for (i in 0..5) {
                val ang = (PI / 3.0) * i - (PI / 2.0)
                val px = cx + (rad * cos(ang)).toFloat()
                val py = cy + (rad * sin(ang)).toFloat()
                if (i == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
            }
            hex.close()
            canvas.drawPath(hex, fillPaint)
            canvas.drawPath(hex, strokePaint)

            textPaint.textSize = rad * 1.05f
            canvas.drawText(rankCode, cx, cy + rad * 0.25f, textPaint)
            subPaint.textSize = rad * 0.28f
            canvas.drawText("RANK", cx, cy + rad * 0.65f, subPaint)
        }

        override fun setAlpha(alpha: Int) {
            fillPaint.alpha = alpha; strokePaint.alpha = alpha; textPaint.alpha = alpha
        }

        override fun setColorFilter(cf: ColorFilter?) {
            strokePaint.colorFilter = cf
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    // ================= FLOATING SOLO LEVELING [NOTIFICATION] OVERLAY CARD =================

    fun showFloatingSystemAlert(
        context: Context,
        title: String,
        message: String,
        isWarning: Boolean = false,
        autoDismissMs: Long = 4600L
    ) {
        val appCtx = context.applicationContext
        NovaSystemEngine.playSystemSound(
            appCtx,
            if (isWarning) NovaSystemEngine.SoundKind.WARNING else NovaSystemEngine.SoundKind.NOTIFY
        )
        mainHandler.post {
            val d = appCtx.resources.displayMetrics.density
            fun dp(v: Int): Int = (v * d).toInt()

            val snap = NovaSystemEngine.getSnapshot(appCtx)
            val accent = Color.parseColor(if (isWarning) "#EF4444" else snap.equippedSkin.primaryHex)
            val sec = Color.parseColor(if (isWarning) "#FB7185" else snap.equippedSkin.secondaryHex)
            val bgTop = Color.parseColor(if (isWarning) "#F22A0812" else "#F2081B38")
            val bgBot = Color.parseColor(if (isWarning) "#F5100308" else "#F5030A18")

            val card = LinearLayout(appCtx).apply {
                orientation = LinearLayout.VERTICAL
                background = HologramBoxDrawable(accent, sec, bgTop, bgBot, dp(18).toFloat(), d, frostSheen = true)
                setPadding(dp(20), dp(16), dp(20), dp(16))
                elevation = dp(14).toFloat()
            }

            val topRow = LinearLayout(appCtx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            topRow.addView(TextView(appCtx).apply {
                text = if (isWarning) "[ ! WARNING ]" else "[ NOTIFICATION ]"
                setTextColor(accent)
                textSize = 11.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                letterSpacing = 0.14f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            val tvCloseHint = TextView(appCtx).apply {
                text = "TAP TO CLOSE"
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 9f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            topRow.addView(tvCloseHint)
            card.addView(topRow)

            card.addView(View(appCtx).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                    topMargin = dp(8); bottomMargin = dp(8)
                }
                setBackgroundColor(Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent)))
            })

            card.addView(TextView(appCtx).apply {
                text = title
                setTextColor(Color.WHITE)
                textSize = 15.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            card.addView(TextView(appCtx).apply {
                text = message
                setTextColor(Color.parseColor("#E2E8F0"))
                textSize = 12.5f
                setLineSpacing(dp(2).toFloat(), 1.12f)
                setPadding(0, dp(5), 0, 0)
            })

            // Path A: True Floating Hologram Window over ANY app when Overlay permission is granted!
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Settings.canDrawOverlays(appCtx)) {
                try {
                    val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                    val lp = WindowManager.LayoutParams(
                        (appCtx.resources.displayMetrics.widthPixels - dp(28)).coerceAtLeast(dp(260)),
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT
                    ).apply {
                        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                        y = dp(56)
                    }
                    var removed = false
                    val removeSafely = {
                        if (!removed) {
                            removed = true
                            try { wm.removeView(card) } catch (_: Throwable) {}
                        }
                    }
                    card.setOnClickListener { removeSafely() }
                    card.alpha = 0f
                    card.scaleX = 0.90f
                    card.scaleY = 0.90f
                    wm.addView(card, lp)
                    card.animate()
                        .alpha(1f).scaleX(1f).scaleY(1f)
                        .setDuration(220L)
                        .setInterpolator(OvershootInterpolator(1.6f))
                        .start()
                    mainHandler.postDelayed({
                        if (!removed) {
                            card.animate().alpha(0f).translationY(-dp(18).toFloat()).setDuration(180L)
                                .withEndAction { removeSafely() }.start()
                        }
                    }, autoDismissMs)
                    return@post
                } catch (_: Throwable) {
                }
            }

            // Path B: In-app Hologram Dialog fallback if Overlay permission is OFF
            if (context is Activity && !context.isFinishing && !context.isDestroyed) {
                try {
                    val dlg = AlertDialog.Builder(context).setView(card).create()
                    card.setOnClickListener { dlg.dismiss() }
                    dlg.window?.apply {
                        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                        setDimAmount(0.45f)
                    }
                    dlg.show()
                    mainHandler.postDelayed({
                        try { if (dlg.isShowing) dlg.dismiss() } catch (_: Throwable) {}
                    }, autoDismissMs)
                } catch (_: Throwable) {
                    Toast.makeText(appCtx, "$title — $message", Toast.LENGTH_LONG).show()
                }
            } else {
                Toast.makeText(appCtx, "$title — $message", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ================= FULL DEDICATED SOLO LEVELING SYSTEM TAB =================

    @SuppressLint("ClickableViewAccessibility")
    fun buildSystemTab(
        activity: Activity,
        onPinSystemWidget: () -> Unit,
        onOpenUsageSettings: () -> Unit
    ): Triple<ScrollView, () -> Unit, (Int) -> Unit> {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        fun applySpring(target: View) {
            target.setOnTouchListener { v, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        v.animate().scaleX(0.96f).scaleY(0.96f).alpha(0.90f).setDuration(75L).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(145L)
                            .setInterpolator(OvershootInterpolator(1.8f)).start()
                    }
                }
                false
            }
        }

        val scroll = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            isSmoothScrollingEnabled = true
            overScrollMode = View.OVER_SCROLL_NEVER
            visibility = View.GONE
        }

        val inner = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(14), dp(10), dp(14), dp(96))
        }

        var activeSubTab = 0 // 0=STATUS, 1=QUESTS, 2=LIMITS, 3=SHOP
        var liveDungeonClockTv: TextView? = null
        var liveDungeonTicker: Runnable? = null

        // --- TOP SYSTEM CONTROL BAR ---
        val topControlRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        val tvSysTag = TextView(activity).apply {
            text = "[ SYSTEM v1.0 ]"
            setTextColor(Color.parseColor("#00E5FF"))
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.10f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnHolidayToggle = TextView(activity).apply {
            text = "SCHOOL 4H"
            textSize = 10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(9), dp(5), dp(9), dp(5))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
        }
        val btnSoundToggle = TextView(activity).apply {
            text = "SFX: ON"
            textSize = 10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(9), dp(5), dp(9), dp(5))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
        }
        val btnReport = TextView(activity).apply {
            text = "REPORT"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#28FBBF24"))
                setStroke(dp(1), Color.parseColor("#88FBBF24"))
            }
            setPadding(dp(9), dp(5), dp(9), dp(5))
        }
        applySpring(btnHolidayToggle)
        applySpring(btnSoundToggle)
        applySpring(btnReport)
        topControlRow.addView(tvSysTag)
        topControlRow.addView(btnHolidayToggle)
        topControlRow.addView(btnSoundToggle)
        topControlRow.addView(btnReport)
        inner.addView(topControlRow)

        // --- 4 SOLO LEVELING SUB-TABS ---
        val subTabRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#CC061328"))
                setStroke(dp(1), Color.parseColor("#5500E5FF"))
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        val subTabNames = listOf("STATUS", "QUESTS", "LIMITS", "SHOP")
        val subTabBtns = mutableListOf<TextView>()

        val bodyContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        lateinit var renderSystemUi: () -> Unit

        fun styleSubTabs(accentColor: Int) {
            subTabBtns.forEachIndexed { idx, tv ->
                val sel = idx == activeSubTab
                tv.setTextColor(if (sel) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
                tv.background = if (sel) {
                    GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(accentColor)
                    }
                } else null
            }
        }

        subTabNames.forEachIndexed { idx, lbl ->
            val tv = TextView(activity).apply {
                text = lbl
                textSize = 11f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(9), dp(6), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    if (activeSubTab != idx) {
                        activeSubTab = idx
                        NovaSystemEngine.playSystemSound(activity, NovaSystemEngine.SoundKind.NOTIFY)
                        renderSystemUi()
                    }
                }
            }
            subTabBtns.add(tv)
            subTabRow.addView(tv)
        }
        inner.addView(subTabRow)
        inner.addView(bodyContainer)
        scroll.addView(inner)

        // --- HELPER: PROGRESS BAR & DIALOGS ---
        fun makeHoloProgressBar(pct: Int, fillStart: Int, fillEnd: Int): FrameLayout {
            val track = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(8)).apply {
                    topMargin = dp(6)
                }
                background = GradientDrawable().apply {
                    cornerRadius = dp(6).toFloat()
                    setColor(Color.parseColor("#3894A3B8"))
                }
            }
            val bar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = pct.coerceIn(0, 100)
                progressTintList = ColorStateList.valueOf(fillStart)
                progressBackgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            track.addView(bar)
            return track
        }

        fun makeHoloActionBtn(label: String, c1: String, c2: String, txtColor: Int = Color.WHITE, onClick: () -> Unit): TextView {
            val tv = TextView(activity).apply {
                text = label
                setTextColor(txtColor)
                textSize = 12f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                gravity = Gravity.CENTER
                background = RippleDrawable(
                    ColorStateList.valueOf(Color.parseColor("#55FFFFFF")),
                    GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor(c1), Color.parseColor(c2))
                    ).apply {
                        cornerRadius = dp(14).toFloat()
                        setStroke(dp(1), Color.parseColor("#99E0F2FE"))
                    },
                    null
                )
                setPadding(dp(12), dp(11), dp(12), dp(11))
                setOnClickListener { onClick() }
            }
            applySpring(tv)
            return tv
        }

        fun showWakeUpChallengeDialog() {
            val (q1Text, q1Ans, q1Hint) = NovaSystemEngine.generateWakeChallenge()
            val box = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(16), dp(20), dp(8))
            }
            box.addView(TextView(activity).apply {
                text = "Solve to verify you are awake ($q1Hint):"
                setTextColor(Color.parseColor("#0F172A"))
                textSize = 13f
            })
            box.addView(TextView(activity).apply {
                text = q1Text
                textSize = 20f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                setPadding(0, dp(10), 0, dp(10))
            })
            val etAns = EditText(activity).apply {
                hint = "Enter answer"
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
            }
            box.addView(etAns)

            AlertDialog.Builder(activity)
                .setTitle("[ WAKE-UP VERIFICATION ]")
                .setView(box)
                .setPositiveButton("Verify & Claim") { _, _ ->
                    val entered = etAns.text.toString().trim().toIntOrNull()
                    if (entered == q1Ans) {
                        val (ok, msg) = NovaSystemEngine.completeWakeUpCheckIn(activity)
                        showFloatingSystemAlert(activity, if (ok) "QUEST CLEARED" else "SYSTEM INFO", msg, isWarning = !ok)
                        renderSystemUi()
                    } else {
                        NovaSystemEngine.playSystemSound(activity, NovaSystemEngine.SoundKind.WARNING)
                        Toast.makeText(activity, "Wrong answer! Wake up & try again.", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        fun showClaimOfflineStudyDialog(remainingQuotaMin: Int) {
            if (remainingQuotaMin <= 0) {
                Toast.makeText(activity, "Weekly 30% Offline Quota exhausted! Resets Monday (or use Shop Boost).", Toast.LENGTH_LONG).show()
                return
            }
            val box = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(14), dp(20), dp(8))
            }
            box.addView(TextView(activity).apply {
                text = "Remaining Weekly 30% Offline Quota: ${NovaSystemEngine.formatMinShort(remainingQuotaMin)}"
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
                setPadding(0, 0, 0, dp(10))
            })
            val etMins = EditText(activity).apply {
                hint = "Minutes studied without phone (e.g. 45)"
                inputType = InputType.TYPE_CLASS_NUMBER
                setText("45")
            }
            val etTopic = EditText(activity).apply {
                hint = "Topic studied (required, e.g. Physics Ray Optics)"
                setSingleLine(false)
                minLines = 2
            }
            box.addView(etMins)
            box.addView(etTopic)

            AlertDialog.Builder(activity)
                .setTitle("[ LOG OFFLINE STUDY ]")
                .setView(box)
                .setPositiveButton("Log Study") { _, _ ->
                    val m = etMins.text.toString().trim().toIntOrNull() ?: 0
                    val topic = etTopic.text.toString().trim()
                    val (ok, msg) = NovaSystemEngine.claimOfflineStudyMinutes(activity, m, topic)
                    if (ok) {
                        showFloatingSystemAlert(activity, "OFFLINE STUDY LOGGED", msg, isWarning = false)
                    } else {
                        Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                    }
                    renderSystemUi()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        fun showBossRaidDialog() {
            val etMission = EditText(activity).apply {
                hint = "e.g. Solved Full 3-Hour UP Board Maths PYQ Paper"
                setText("Solved 1 Full 3-Hour Board PYQ Paper")
            }
            val box = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(14), dp(20), dp(8))
                addView(TextView(activity).apply {
                    text = "Confirm ONLY after completing a full 3h PYQ paper or full chapter revision (Max 1 Boss Raid/week -> +40 XP & +10 Coins)."
                    textSize = 12.5f
                    setPadding(0, 0, 0, dp(10))
                })
                addView(etMission)
            }
            AlertDialog.Builder(activity)
                .setTitle("[ WEEKLY BOSS RAID ]")
                .setView(box)
                .setPositiveButton("Conquer Boss") { _, _ ->
                    val (ok, msg) = NovaSystemEngine.completeWeeklyBossRaid(activity, etMission.text.toString())
                    if (ok) {
                        showFloatingSystemAlert(activity, "BOSS RAID CONQUERED!", msg, isWarning = false)
                    } else {
                        Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                    }
                    renderSystemUi()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        fun showIgnoredGamesPickerDialog() {
            if (!NovaSystemEngine.canEditIgnoredGamesNow(activity)) {
                showFloatingSystemAlert(
                    activity,
                    "ANTI-CHEAT LOCK",
                    "Ignored Games list can only be modified on Mondays (or within first 24h of setup).",
                    isWarning = true
                )
                return
            }
            val games = NovaSystemEngine.getInstalledGamesList(activity)
            if (games.isEmpty()) {
                Toast.makeText(activity, "No installed games detected on device.", Toast.LENGTH_SHORT).show()
                return
            }
            val currentIgnored = NovaSystemEngine.getIgnoredGamePackages(activity).toMutableSet()
            val labels = games.map { it.second }.toTypedArray()
            val checked = BooleanArray(games.size) { idx -> currentIgnored.contains(games[idx].first) }

            AlertDialog.Builder(activity)
                .setTitle("Ignore Games (Exclude Brother's Games)")
                .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                    val pkg = games[which].first
                    if (isChecked) currentIgnored.add(pkg) else currentIgnored.remove(pkg)
                }
                .setPositiveButton("Save Ignored List") { _, _ ->
                    val (_, msg) = NovaSystemEngine.saveIgnoredGamePackages(activity, currentIgnored)
                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                    NovaSystemEngine.syncRealTimeMetrics(activity)
                    renderSystemUi()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        fun showSundayBossReportDialog() {
            val rep = NovaSystemEngine.getWeeklyReport(activity)
            val snap = NovaSystemEngine.getSnapshot(activity)
            val studyPct = ((rep.totalStudyMin * 100) / rep.targetStudyMin.coerceAtLeast(1)).coerceIn(0, 100)
            val summary = buildString {
                append("WEEK: ").append(rep.weekKey).append("\n\n")
                append("• Study Done: ").append(NovaSystemEngine.formatMinShort(rep.totalStudyMin))
                    .append(" / ").append(NovaSystemEngine.formatMinShort(rep.targetStudyMin))
                    .append(" (").append(studyPct).append("%)\n")
                append("• Offline Quota Used: ").append(NovaSystemEngine.formatMinShort(rep.offlineUsedMin))
                    .append(" / ").append(NovaSystemEngine.formatMinShort(rep.offlineQuotaMin)).append("\n")
                append("• Weekly Games: ").append(NovaSystemEngine.formatMinShort(rep.gameUsedMin))
                    .append(" / ").append(rep.gameLimitMin / 60).append("h\n")
                append("• Weekly XP Earned: ").append(rep.weeklyXp).append(" / 780 XP cap\n")
                append("• Clean Week Bonus: ").append(if (rep.cleanWeekEligible) "ELIGIBLE (+40 XP, +10 Coins)" else "NOT ELIGIBLE").append("\n\n")
                append("BOARD PROJECTION (").append(snap.daysToBoard).append("d left):\n")
                append("Projected Rank by 5 Feb: ").append(rep.projectedRankByBoard)
            }
            showFloatingSystemAlert(activity, "SUNDAY BOSS REPORT", summary, isWarning = false, autoDismissMs = 8000L)
        }

        // Wire top bar toggles
        btnHolidayToggle.setOnClickListener {
            val (_, msg) = NovaSystemEngine.toggleTodayHoliday(activity)
            Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
            renderSystemUi()
        }
        btnSoundToggle.setOnClickListener {
            val on = NovaSystemEngine.toggleSoundEnabled(activity)
            Toast.makeText(activity, if (on) "System SFX Enabled" else "System SFX Muted", Toast.LENGTH_SHORT).show()
            renderSystemUi()
        }
        btnReport.setOnClickListener { showSundayBossReportDialog() }

        // --- LIVE 1-SECOND DUNGEON CLOCK TICKER ---
        fun stopDungeonTicker() {
            liveDungeonTicker?.let { mainHandler.removeCallbacks(it) }
            liveDungeonTicker = null
        }

        fun ensureDungeonTickerRunning() {
            stopDungeonTicker()
            val run = object : Runnable {
                override fun run() {
                    if (activity.isFinishing || activity.isDestroyed || scroll.visibility != View.VISIBLE) return
                    val dState = NovaSystemEngine.getDungeonState(activity)
                    if (!dState.active) return
                    val totalSec = dState.elapsedMs / 1000L
                    val hh = totalSec / 3600L
                    val mm = (totalSec % 3600L) / 60L
                    val ss = totalSec % 60L
                    liveDungeonClockTv?.text = String.format(Locale.ENGLISH, "%02d:%02d:%02d", hh, mm, ss)

                    // Check 40m awake watchdog every tick
                    val alertMsg = NovaSystemEngine.tickDungeonWatchdog(activity)
                    if (alertMsg != null) {
                        showFloatingSystemAlert(
                            activity,
                            if (alertMsg.contains("FAILED")) "DUNGEON FAILED" else "DUNGEON CHECK",
                            alertMsg,
                            isWarning = alertMsg.contains("FAILED")
                        )
                        renderSystemUi()
                        return
                    }
                    mainHandler.postDelayed(this, 1000L)
                }
            }
            liveDungeonTicker = run
            mainHandler.postDelayed(run, 1000L)
        }

        // --- MAIN RENDER FUNCTION ---
        renderSystemUi = {
            stopDungeonTicker()
            liveDungeonClockTv = null
            val snap = NovaSystemEngine.getSnapshot(activity)
            val accentHex = if (snap.penaltyActive) "#EF4444" else snap.equippedSkin.primaryHex
            val secHex = if (snap.penaltyActive) "#FB7185" else snap.equippedSkin.secondaryHex
            val bgTopHex = if (snap.penaltyActive) "#EE240812" else "#EE${snap.equippedSkin.bgTopHex.removePrefix("#")}"
            val bgBotHex = if (snap.penaltyActive) "#F20E0308" else "#F2${snap.equippedSkin.bgBotHex.removePrefix("#")}"

            val accent = Color.parseColor(accentHex)
            val sec = Color.parseColor(secHex)
            val bgTop = Color.parseColor(bgTopHex)
            val bgBot = Color.parseColor(bgBotHex)

            fun holoBg(cornerDp: Int = 18): Drawable =
                HologramBoxDrawable(accent, sec, bgTop, bgBot, dp(cornerDp).toFloat(), d, frostSheen = true)

            tvSysTag.setTextColor(accent)
            tvSysTag.text = if (snap.penaltyActive) "[ ! PENALTY MODE ]" else "[ THE SYSTEM • ${snap.daysToBoard}D ]"

            btnHolidayToggle.text = if (snap.isHolidayToday) (if (snap.isSundayAuto) "SUN 6H" else "HOLIDAY 6H") else "SCHOOL 4H"
            btnHolidayToggle.setTextColor(Color.parseColor(if (snap.isHolidayToday) "#FDE047" else "#7DD3FC"))
            btnHolidayToggle.background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor(if (snap.isHolidayToday) "#2AFBBF24" else "#2438BDF8"))
                setStroke(dp(1), Color.parseColor(if (snap.isHolidayToday) "#88FBBF24" else "#6638BDF8"))
            }

            btnSoundToggle.text = if (snap.soundEnabled) "SFX: ON" else "SFX: OFF"
            btnSoundToggle.setTextColor(Color.parseColor(if (snap.soundEnabled) "#34D399" else "#94A3B8"))
            btnSoundToggle.background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor(if (snap.soundEnabled) "#2410B981" else "#2264748B"))
                setStroke(dp(1), Color.parseColor(if (snap.soundEnabled) "#6634D399" else "#4494A3B8"))
            }

            styleSubTabs(accent)
            bodyContainer.removeAllViews()

            // Penalty Banner (Visible on all sub-tabs if active!)
            if (snap.penaltyActive) {
                val penCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = HologramBoxDrawable(
                        Color.parseColor("#EF4444"),
                        Color.parseColor("#FB7185"),
                        Color.parseColor("#EE360914"),
                        Color.parseColor("#F514040A"),
                        dp(16).toFloat(),
                        d,
                        frostSheen = false
                    )
                    setPadding(dp(16), dp(14), dp(16), dp(14))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(12) }
                }
                penCard.addView(TextView(activity).apply {
                    text = "[ ! PENALTY ZONE ACTIVE ]"
                    setTextColor(Color.parseColor("#FCA5A5"))
                    textSize = 13f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                })
                penCard.addView(TextView(activity).apply {
                    text = "Yesterday's study goal was missed. Complete ${snap.penaltyRemainingMin} min of study (or use Mercy Scroll in Shop) to unlock XP gain again."
                    setTextColor(Color.parseColor("#FECACA"))
                    textSize = 11.5f
                    setPadding(0, dp(4), 0, 0)
                })
                bodyContainer.addView(penCard)
            }

            when (activeSubTab) {
                // ==================== SUB-TAB 0: [STATUS] ====================
                0 -> {
                    // 1. Hologram Player Hero Card
                    val heroCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = holoBg(22)
                        setPadding(dp(18), dp(16), dp(18), dp(16))
                    }

                    val heroTop = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    val hexView = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(74), dp(74)).apply { marginEnd = dp(14) }
                        setImageDrawable(RankHexDrawable(snap.rank.code, accent, d))
                    }
                    val heroCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    heroCol.addView(TextView(activity).apply {
                        text = "[ PLAYER STATUS ]"
                        setTextColor(accent)
                        textSize = 10f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        letterSpacing = 0.14f
                    })
                    heroCol.addView(TextView(activity).apply {
                        text = snap.playerName
                        setTextColor(Color.WHITE)
                        textSize = 19f
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    heroCol.addView(TextView(activity).apply {
                        text = "${snap.rank.label}  •  ${snap.equippedTitle}"
                        setTextColor(Color.parseColor("#FDE047"))
                        textSize = 12f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        setPadding(0, dp(2), 0, 0)
                    })
                    heroTop.addView(hexView)
                    heroTop.addView(heroCol)
                    heroCard.addView(heroTop)

                    // XP Bar + Weekly Cap
                    val xpSpan = (snap.rank.nextXp - snap.rank.minXp).coerceAtLeast(1)
                    val xpPct = (((snap.totalXp - snap.rank.minXp) * 100) / xpSpan).coerceIn(0, 100)
                    heroCard.addView(TextView(activity).apply {
                        text = "TOTAL XP: ${snap.totalXp} / ${snap.rank.nextXp}  (Week Cap: ${snap.weeklyXpEarned}/780)"
                        setTextColor(Color.parseColor("#CBD5E1"))
                        textSize = 10.5f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        setPadding(0, dp(12), 0, 0)
                    })
                    heroCard.addView(makeHoloProgressBar(xpPct, accent, Color.parseColor("#FDE047")))

                    // Coins + Streak + Shields Strip
                    val pillRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(14) }
                    }
                    fun makeMiniStatBox(lbl: String, valStr: String, colHex: String): LinearLayout {
                        return LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER
                            background = GradientDrawable().apply {
                                cornerRadius = dp(12).toFloat()
                                setColor(Color.parseColor("#99040C1C"))
                                setStroke(dp(1), Color.parseColor("#4438BDF8"))
                            }
                            setPadding(dp(6), dp(8), dp(6), dp(8))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            addView(TextView(activity).apply {
                                text = valStr
                                setTextColor(Color.parseColor(colHex))
                                textSize = 14.5f
                                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                            })
                            addView(TextView(activity).apply {
                                text = lbl
                                setTextColor(Color.parseColor("#94A3B8"))
                                textSize = 9.5f
                                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                            })
                        }
                    }
                    val pCoins = makeMiniStatBox("COINS", "${snap.coins}", "#FDE047").apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
                    }
                    val pStreak = makeMiniStatBox("STREAK", "${snap.streakDays}d", "#34D399").apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
                    }
                    val pShield = makeMiniStatBox("SHIELDS", "${snap.streakShields}/1", "#7DD3FC")
                    pillRow.addView(pCoins)
                    pillRow.addView(pStreak)
                    pillRow.addView(pShield)
                    heroCard.addView(pillRow)
                    bodyContainer.addView(heroCard)

                    // 2. 4 Pure Study Attributes Grid (INT, FOC, DIS, CON — NO WORKOUT!)
                    val statsCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = holoBg(18)
                        setPadding(dp(16), dp(14), dp(16), dp(14))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(12) }
                    }
                    statsCard.addView(TextView(activity).apply {
                        text = "[ ATTRIBUTES — STUDY & DISCIPLINE ]"
                        setTextColor(accent)
                        textSize = 10.5f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        letterSpacing = 0.10f
                        setPadding(0, 0, 0, dp(10))
                    })
                    val attrRow1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                    val attrRow2 = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(8) }
                    }
                    fun makeAttrBox(code: String, desc: String, v: Int, cHex: String): LinearLayout {
                        return LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = GradientDrawable().apply {
                                cornerRadius = dp(12).toFloat()
                                setColor(Color.parseColor("#99040C1C"))
                                setStroke(dp(1), Color.parseColor("#4438BDF8"))
                            }
                            setPadding(dp(11), dp(10), dp(11), dp(10))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            val cCol = LinearLayout(activity).apply {
                                orientation = LinearLayout.VERTICAL
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            }
                            cCol.addView(TextView(activity).apply {
                                text = code
                                setTextColor(Color.parseColor(cHex))
                                textSize = 13f
                                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                            })
                            cCol.addView(TextView(activity).apply {
                                text = desc
                                setTextColor(Color.parseColor("#94A3B8"))
                                textSize = 9.5f
                            })
                            addView(cCol)
                            addView(TextView(activity).apply {
                                text = "$v"
                                setTextColor(Color.WHITE)
                                textSize = 19f
                                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                            })
                        }
                    }
                    attrRow1.addView(makeAttrBox("INT", "Study & PYQs", snap.statInt, "#38BDF8").apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
                    })
                    attrRow1.addView(makeAttrBox("FOC", "Dungeon Focus", snap.statFoc, "#C084FC"))
                    attrRow2.addView(makeAttrBox("DIS", "Wake & Limits", snap.statDis, "#FDE047").apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
                    })
                    attrRow2.addView(makeAttrBox("CON", "Daily Streak", snap.statCon, "#34D399"))
                    statsCard.addView(attrRow1)
                    statsCard.addView(attrRow2)
                    bodyContainer.addView(statsCard)

                    // 3. Today's Board Study Summary Card
                    val todayCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = holoBg(18)
                        setPadding(dp(16), dp(14), dp(16), dp(14))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(12) }
                    }
                    val studyPct = ((snap.todayTotalStudyMin * 100) / snap.todayTargetStudyMin.coerceAtLeast(1)).coerceIn(0, 100)
                    todayCard.addView(TextView(activity).apply {
                        text = "[ TODAY'S STUDY PROGRESS — $studyPct% ]"
                        setTextColor(accent)
                        textSize = 10.5f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    todayCard.addView(TextView(activity).apply {
                        text = "${NovaSystemEngine.formatMinShort(snap.todayTotalStudyMin)} / ${NovaSystemEngine.formatMinShort(snap.todayTargetStudyMin)}"
                        setTextColor(Color.WHITE)
                        textSize = 20f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        setPadding(0, dp(4), 0, dp(2))
                    })
                    todayCard.addView(TextView(activity).apply {
                        text = "Pass: ${snap.todayPassPctReq}% (${NovaSystemEngine.formatMinShort(snap.todayPassStudyMin)})  •  100% Bonus: +${if (snap.isHolidayToday) 10 else 5} Coins"
                        setTextColor(Color.parseColor("#CBD5E1"))
                        textSize = 11f
                    })
                    todayCard.addView(makeHoloProgressBar(studyPct, Color.parseColor("#38BDF8"), Color.parseColor("#34D399")))
                    todayCard.addView(TextView(activity).apply {
                        text = "Apps/PDF: ${NovaSystemEngine.formatMinShort(snap.todayAppStudyMin)}  •  Dungeon: ${NovaSystemEngine.formatMinShort(snap.todayDungeonMin)}  •  Offline: ${NovaSystemEngine.formatMinShort(snap.todayOfflineMin)}"
                        setTextColor(Color.parseColor("#94A3B8"))
                        textSize = 10.5f
                        setPadding(0, dp(8), 0, 0)
                    })
                    bodyContainer.addView(todayCard)

                    // 4. Widget Pin + Floating Hologram Preview Row
                    val quickRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(12) }
                    }
                    quickRow.addView(makeHoloActionBtn("PIN 4x2 WIDGET", "#0284C7", "#1D4ED8") {
                        onPinSystemWidget()
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                    })
                    quickRow.addView(makeHoloActionBtn("TEST OVERLAY", "#0F294A", "#08172E", accent) {
                        showFloatingSystemAlert(
                            activity,
                            "PLAYER AWAKENED (${snap.rank.label})",
                            "Study ${NovaSystemEngine.formatMinShort(snap.todayTargetStudyMin)} today to claim 100% bonus Coins. Stay locked in!",
                            isWarning = false
                        )
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    bodyContainer.addView(quickRow)
                }

                // ==================== SUB-TAB 1: [QUESTS & DUNGEON] ====================
                1 -> {
                    // 1. WAKE-UP QUEST CARD (4:00 AM Early Bird Window!)
                    val wakeCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = holoBg(18)
                        setPadding(dp(16), dp(14), dp(16), dp(14))
                    }
                    wakeCard.addView(TextView(activity).apply {
                        text = "[ WAKE-UP QUEST • TARGET ${snap.wakeTargetLabel} ]"
                        setTextColor(accent)
                        textSize = 10.5f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    wakeCard.addView(TextView(activity).apply {
                        text = if (snap.wakeDoneToday) {
                            "CLEARED! Today's morning alarm cancelled & Discipline awarded."
                        } else {
                            "Early Bird opens at 4:00 AM. Check in before ${snap.wakeTargetLabel} for +15 XP (+5 Early Bird bonus!)."
                        }
                        setTextColor(Color.parseColor(if (snap.wakeDoneToday) "#34D399" else "#E2E8F0"))
                        textSize = 12f
                        setPadding(0, dp(6), 0, dp(10))
                    })
                    if (!snap.wakeDoneToday) {
                        wakeCard.addView(makeHoloActionBtn("I'M AWAKE — VERIFY NOW", "#38BDF8", "#0284C7") {
                            showWakeUpChallengeDialog()
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        })
                    }
                    bodyContainer.addView(wakeCard)

                    // 2. ENTER STUDY DUNGEON CARD (5 XP/hour, MAX 15 XP/day anti-cheat + Parent Pause + 40m Awake Check!)
                    val dun = snap.dungeon
                    val dunCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = holoBg(20)
                        setPadding(dp(16), dp(16), dp(16), dp(16))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(12) }
                    }
                    dunCard.addView(TextView(activity).apply {
                        text = if (dun.active) "[ STUDY DUNGEON — ACTIVE ]" else "[ ENTER STUDY DUNGEON ]"
                        setTextColor(if (dun.active) Color.parseColor("#34D399") else accent)
                        textSize = 11f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        letterSpacing = 0.08f
                    })
                    dunCard.addView(TextView(activity).apply {
                        text = "Anti-Cheat Rate: 5 XP/hour (Max 15 XP/day • Earned today: ${dun.dungeonXpToday}/15 XP)"
                        setTextColor(Color.parseColor("#FDE047"))
                        textSize = 11f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        setPadding(0, dp(4), 0, dp(6))
                    })

                    if (!dun.active) {
                        dunCard.addView(TextView(activity).apply {
                            text = "Lock your phone & study with books. Safe apps (Calls, WhatsApp, Camera, UPI) & Parent Pause freeze the timer safely. 40m Awake Check pauses automatically during Parent Pause."
                            setTextColor(Color.parseColor("#CBD5E1"))
                            textSize = 11.8f
                            setPadding(0, 0, 0, dp(12))
                        })
                        dunCard.addView(makeHoloActionBtn("ENTER DUNGEON", "#00E5FF", "#2563EB", Color.parseColor("#030917")) {
                            val (ok, msg) = NovaSystemEngine.startDungeon(activity)
                            if (ok) showFloatingSystemAlert(activity, "DUNGEON GATE OPENED", msg, isWarning = false)
                            renderSystemUi()
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        })
                    } else {
                        val totalSec = dun.elapsedMs / 1000L
                        val clockTv = TextView(activity).apply {
                            text = String.format(Locale.ENGLISH, "%02d:%02d:%02d", totalSec / 3600L, (totalSec % 3600L) / 60L, totalSec % 60L)
                            setTextColor(if (dun.paused) Color.parseColor("#FDE047") else Color.WHITE)
                            textSize = 34f
                            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                            gravity = Gravity.CENTER
                            setPadding(0, dp(6), 0, dp(4))
                        }
                        liveDungeonClockTv = clockTv
                        dunCard.addView(clockTv)

                        dunCard.addView(TextView(activity).apply {
                            text = if (dun.paused) "PAUSED (${dun.pauseReason.ifBlank { "Parent Pause" }}) • Awake Check Frozen"
                            else "RUNNING • Lock phone & focus! (Opening games/IG fails Dungeon)"
                            setTextColor(Color.parseColor(if (dun.paused) "#FDE047" else "#34D399"))
                            textSize = 11f
                            gravity = Gravity.CENTER
                            setPadding(0, 0, 0, dp(12))
                        })

                        if (dun.awakeCheckPending) {
                            dunCard.addView(makeHoloActionBtn("CONFIRM I AM AWAKE!", "#FDE047", "#F59E0B", Color.parseColor("#030917")) {
                                val (_, msg) = NovaSystemEngine.confirmDungeonAwakeCheck(activity)
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                renderSystemUi()
                            }.apply {
                                layoutParams = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT
                                ).apply { bottomMargin = dp(8) }
                            })
                        }

                        val dBtnRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                        val pauseOrResumeBtn = if (dun.paused) {
                            makeHoloActionBtn("RESUME", "#34D399", "#059669", Color.parseColor("#030917")) {
                                val (_, msg) = NovaSystemEngine.resumeDungeon(activity)
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                renderSystemUi()
                            }
                        } else {
                            makeHoloActionBtn("PARENT PAUSE", "#3B2809", "#241806", Color.parseColor("#FDE047")) {
                                val (_, msg) = NovaSystemEngine.pauseDungeon(activity, "Parent Pause")
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                renderSystemUi()
                            }
                        }
                        dBtnRow.addView(pauseOrResumeBtn.apply {
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                        })
                        dBtnRow.addView(makeHoloActionBtn("EXIT & CLAIM", "#38BDF8", "#0284C7") {
                            val (ok, msg) = NovaSystemEngine.finishDungeon(activity)
                            showFloatingSystemAlert(activity, if (ok) "DUNGEON CLEARED" else "DUNGEON ENDED", msg, isWarning = !ok)
                            renderSystemUi()
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        dunCard.addView(dBtnRow)
                        ensureDungeonTickerRunning()
                    }
                    bodyContainer.addView(dunCard)

                    // 3. 30% WEEKLY OFFLINE STUDY QUOTA CARD
                    val offCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = holoBg(18)
                        setPadding(dp(16), dp(14), dp(16), dp(14))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(12) }
                    }
                    val remOff = (snap.weeklyOfflineQuotaMin - snap.weeklyOfflineUsedMin).coerceAtLeast(0)
                    val offPct = ((snap.weeklyOfflineUsedMin * 100) / snap.weeklyOfflineQuotaMin.coerceAtLeast(1)).coerceIn(0, 100)
                    offCard.addView(TextView(activity).apply {
                        text = "[ WEEKLY 30% OFFLINE QUOTA ]"
                        setTextColor(accent)
                        textSize = 10.5f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    offCard.addView(TextView(activity).apply {
                        text = "Used: ${NovaSystemEngine.formatMinShort(snap.weeklyOfflineUsedMin)} / ${NovaSystemEngine.formatMinShort(snap.weeklyOfflineQuotaMin)}  (Left: ${NovaSystemEngine.formatMinShort(remOff)})"
                        setTextColor(Color.WHITE)
                        textSize = 13f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        setPadding(0, dp(4), 0, 0)
                    })
                    offCard.addView(makeHoloProgressBar(offPct, Color.parseColor("#A78BFA"), Color.parseColor("#38BDF8")))
                    offCard.addView(makeHoloActionBtn(
                        if (remOff > 0) "+ LOG BOOK / OFFLINE STUDY" else "QUOTA LOCKED UNTIL MONDAY",
                        if (remOff > 0) "#1D4ED8" else "#1E293B",
                        if (remOff > 0) "#4F46E5" else "#0F172A"
                    ) {
                        showClaimOfflineStudyDialog(remOff)
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(10) }
                    })

                    val recentLogs = NovaSystemEngine.getOfflineLogs(activity).take(3)
                    if (recentLogs.isNotEmpty()) {
                        val fmt = SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH)
                        for (log in recentLogs) {
                            offCard.addView(TextView(activity).apply {
                                text = "• ${log.minutes}m — ${log.topic} (${fmt.format(Date(log.timestampMs))})"
                                setTextColor(Color.parseColor("#94A3B8"))
                                textSize = 10.5f
                                setPadding(dp(2), dp(6), dp(2), 0)
                            })
                        }
                    }
                    bodyContainer.addView(offCard)

                    // 4. WEEKLY BOSS RAID CARD
                    val bossCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = holoBg(18)
                        setPadding(dp(16), dp(14), dp(16), dp(14))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(12) }
                    }
                    bossCard.addView(TextView(activity).apply {
                        text = "[ WEEKLY BOSS RAID • +40 XP & +10 COINS ]"
                        setTextColor(Color.parseColor("#FDE047"))
                        textSize = 10.5f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    bossCard.addView(TextView(activity).apply {
                        text = if (snap.bossRaidDoneThisWeek) {
                            "CONQUERED THIS WEEK! Next Boss Raid unlocks Monday."
                        } else {
                            "Solve 1 full 3-hour UP Board PYQ paper or finish a major chapter revision in one sprint."
                        }
                        setTextColor(Color.parseColor(if (snap.bossRaidDoneThisWeek) "#34D399" else "#CBD5E1"))
                        textSize = 12f
                        setPadding(0, dp(5), 0, dp(10))
                    })
                    if (!snap.bossRaidDoneThisWeek) {
                        bossCard.addView(makeHoloActionBtn("CLAIM WEEKLY BOSS RAID", "#F59E0B", "#D97706", Color.parseColor("#030917")) {
                            showBossRaidDialog()
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        })
                    }
                    bodyContainer.addView(bossCard)
                }

                // ==================== SUB-TAB 2: [LIMITS — SOCIAL & GAMES] ====================
                2 -> {
                    if (!UsageTrackerManager.hasUsageAccessPermission(activity)) {
                        val warnCard = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            background = holoBg(16)
                            setPadding(dp(15), dp(14), dp(15), dp(14))
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { bottomMargin = dp(12) }
                        }
                        warnCard.addView(TextView(activity).apply {
                            text = "ENABLE USAGE ACCESS FOR REAL-TIME TRACKING"
                            setTextColor(Color.parseColor("#FDE047"))
                            textSize = 11.5f
                            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        })
                        warnCard.addView(TextView(activity).apply {
                            text = "Grant Usage Access once so the System auto-tracks BGMI (weekly 9h) & Instagram/Snapchat (daily limit)."
                            setTextColor(Color.parseColor("#CBD5E1"))
                            textSize = 11.5f
                            setPadding(0, dp(4), 0, dp(10))
                        })
                        warnCard.addView(makeHoloActionBtn("OPEN USAGE ACCESS", "#FDE047", "#F59E0B", Color.parseColor("#030917")) {
                            onOpenUsageSettings()
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        })
                        bodyContainer.addView(warnCard)
                    }

                    // 1. DAILY SOCIAL MEDIA SHIELD (School 1.5h / Holiday 3h + 10-20% Bonus!)
                    val socCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = holoBg(18)
                        setPadding(dp(16), dp(14), dp(16), dp(14))
                    }
                    val socPct = ((snap.todaySocialMin * 100) / snap.todaySocialLimitMin.coerceAtLeast(1)).coerceIn(0, 150)
                    val socStatus = when {
                        snap.todaySocialMin > snap.todaySocialLimitMin -> "OVER LIMIT (-10 XP / 15m)"
                        socPct <= 10 -> "MONK MODE (<=10%): +10 XP + 2 COINS"
                        socPct <= 20 -> "ELITE CONTROL (<=20%): +5 XP"
                        else -> "WITHIN LIMIT (+15 XP BASE)"
                    }
                    val socCol = when {
                        snap.todaySocialMin > snap.todaySocialLimitMin -> "#EF4444"
                        socPct <= 10 -> "#FDE047"
                        socPct <= 20 -> "#34D399"
                        else -> "#38BDF8"
                    }
                    socCard.addView(TextView(activity).apply {
                        text = "[ DAILY SOCIAL SHIELD — IG, SNAPCHAT, FB, X ]"
                        setTextColor(accent)
                        textSize = 10.5f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    socCard.addView(TextView(activity).apply {
                        text = "${NovaSystemEngine.formatMinShort(snap.todaySocialMin)} / ${NovaSystemEngine.formatMinShort(snap.todaySocialLimitMin)}  (YouTube & WhatsApp Excluded)"
                        setTextColor(Color.WHITE)
                        textSize = 14.5f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        setPadding(0, dp(5), 0, dp(2))
                    })
                    socCard.addView(TextView(activity).apply {
                        text = socStatus
                        setTextColor(Color.parseColor(socCol))
                        textSize = 11f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    socCard.addView(makeHoloProgressBar(socPct.coerceAtMost(100), Color.parseColor(socCol), accent))

                    val socApps = NovaSystemEngine.queryTodaySocialBreakdown(activity)
                    if (socApps.isEmpty()) {
                        socCard.addView(TextView(activity).apply {
                            text = "• 0m used today — Monk Mode bonus active!"
                            setTextColor(Color.parseColor("#34D399"))
                            textSize = 11f
                            setPadding(0, dp(8), 0, 0)
                        })
                    } else {
                        for (a in socApps.take(5)) {
                            socCard.addView(TextView(activity).apply {
                                text = "• ${a.label}: ${NovaSystemEngine.formatMinShort(a.minutes)}"
                                setTextColor(Color.parseColor("#CBD5E1"))
                                textSize = 11.5f
                                setPadding(0, dp(5), 0, 0)
                            })
                        }
                    }
                    bodyContainer.addView(socCard)

                    // 2. WEEKLY 9H GAMES TANK (All games default; Ignored Games Monday-locked for shared phones!)
                    val gameCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = holoBg(18)
                        setPadding(dp(16), dp(14), dp(16), dp(14))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(12) }
                    }
                    val gamePct = ((snap.weeklyGameMin * 100) / snap.weeklyGameLimitMin.coerceAtLeast(1)).coerceIn(0, 150)
                    val gameLeft = (snap.weeklyGameLimitMin - snap.weeklyGameMin).coerceAtLeast(0)
                    val gameCol = when {
                        snap.weeklyGameMin > snap.weeklyGameLimitMin -> "#EF4444"
                        gameLeft <= 120 -> "#FDE047"
                        else -> "#34D399"
                    }
                    gameCard.addView(TextView(activity).apply {
                        text = "[ WEEKLY GAMES TANK — ${snap.weeklyGameLimitMin / 60}H LIMIT ]"
                        setTextColor(accent)
                        textSize = 10.5f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    gameCard.addView(TextView(activity).apply {
                        text = "${NovaSystemEngine.formatMinShort(snap.weeklyGameMin)} / ${NovaSystemEngine.formatMinShort(snap.weeklyGameLimitMin)}  (Left: ${NovaSystemEngine.formatMinShort(gameLeft)})"
                        setTextColor(Color.WHITE)
                        textSize = 14.5f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        setPadding(0, dp(5), 0, dp(2))
                    })
                    gameCard.addView(TextView(activity).apply {
                        text = if (snap.weeklyGameMin > snap.weeklyGameLimitMin) {
                            "LIMIT BREACHED! -20 XP per extra 15 min (or buy +1h Game Pass in Shop)"
                        } else if (gameLeft <= 120) {
                            "CAUTION: Less than 2 hours remaining for this week!"
                        } else {
                            "Under control • Stay within ${snap.weeklyGameLimitMin / 60}h for Sunday +40 XP & +10 Coins"
                        }
                        setTextColor(Color.parseColor(gameCol))
                        textSize = 11f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    gameCard.addView(makeHoloProgressBar(gamePct.coerceAtMost(100), Color.parseColor(gameCol), Color.parseColor("#38BDF8")))

                    val gameApps = NovaSystemEngine.queryWeeklyGameBreakdown(activity)
                    if (gameApps.isEmpty()) {
                        gameCard.addView(TextView(activity).apply {
                            text = "• 0m tracked gaming this week."
                            setTextColor(Color.parseColor("#94A3B8"))
                            textSize = 11f
                            setPadding(0, dp(8), 0, 0)
                        })
                    } else {
                        for (g in gameApps.take(6)) {
                            gameCard.addView(TextView(activity).apply {
                                text = "• ${g.label}: ${NovaSystemEngine.formatMinShort(g.minutes)}"
                                setTextColor(Color.parseColor("#CBD5E1"))
                                textSize = 11.5f
                                setPadding(0, dp(5), 0, 0)
                            })
                        }
                    }

                    val lockLabel = if (snap.canEditIgnoredGamesNow) {
                        "IGNORED GAMES (${snap.ignoredGamesCount}) — EDITABLE NOW"
                    } else {
                        "IGNORED GAMES (${snap.ignoredGamesCount}) — LOCKED UNTIL MONDAY"
                    }
                    gameCard.addView(makeHoloActionBtn(lockLabel, "#0D2442", "#07152B", Color.parseColor("#7DD3FC")) {
                        showIgnoredGamesPickerDialog()
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(12) }
                    })
                    gameCard.addView(TextView(activity).apply {
                        text = "Default tracks all installed games. Use Ignored Games on shared phones to exclude Free Fire / brother's games (only editable on Mondays)."
                        setTextColor(Color.parseColor("#64748B"))
                        textSize = 10f
                        setPadding(dp(2), dp(6), dp(2), 0)
                    })
                    bodyContainer.addView(gameCard)
                }

                // ==================== SUB-TAB 3: [SYSTEM SHOP] ====================
                3 -> {
                    val vaultCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = holoBg(18)
                        setPadding(dp(16), dp(14), dp(16), dp(14))
                    }
                    val vaultRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    val vCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    vCol.addView(TextView(activity).apply {
                        text = "[ SYSTEM COIN VAULT ]"
                        setTextColor(accent)
                        textSize = 10.5f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    vCol.addView(TextView(activity).apply {
                        text = "${snap.coins} COINS"
                        setTextColor(Color.parseColor("#FDE047"))
                        textSize = 23f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    vaultRow.addView(vCol)
                    vaultRow.addView(makeHoloActionBtn("DEFAULT BLUE", "#0E2A47", "#07152B", Color.parseColor("#7DD3FC")) {
                        NovaSystemEngine.resetToDefaultSkin(activity)
                        renderSystemUi()
                    })
                    vaultCard.addView(vaultRow)
                    vaultCard.addView(TextView(activity).apply {
                        text = "Strict Earning: +5 (School 100%) • +10 (Holiday 100%) • +2 (Monk Social <=10%) • +10 (Weekly Boss) • +10 (Clean Week)"
                        setTextColor(Color.parseColor("#94A3B8"))
                        textSize = 10f
                        setPadding(0, dp(6), 0, 0)
                    })
                    bodyContainer.addView(vaultCard)

                    val owned = NovaSystemEngine.getOwnedItems(activity)
                    for (item in NovaSystemEngine.SHOP_ITEMS) {
                        val isOwned = item.isCosmetic && owned.contains(item.id)
                        val isEquipped = (item.tag == "SKIN" && snap.equippedSkin.id == item.id) ||
                            (item.tag == "TITLE" && snap.equippedTitle == "Board Monarch")

                        val row = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = holoBg(16)
                            setPadding(dp(14), dp(12), dp(12), dp(12))
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { topMargin = dp(9) }
                        }
                        val col = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(10) }
                        }
                        col.addView(TextView(activity).apply {
                            text = "[${item.tag}] ${item.name}"
                            setTextColor(Color.WHITE)
                            textSize = 13f
                            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        })
                        col.addView(TextView(activity).apply {
                            text = item.desc
                            setTextColor(Color.parseColor("#94A3B8"))
                            textSize = 10.5f
                            setPadding(0, dp(3), 0, 0)
                        })

                        val btnText = when {
                            isEquipped -> "ACTIVE"
                            isOwned -> "EQUIP"
                            else -> "${item.cost} C"
                        }
                        val btnBuy = makeHoloActionBtn(
                            btnText,
                            if (isEquipped) "#143B2E" else if (isOwned) "#0284C7" else "#F59E0B",
                            if (isEquipped) "#0F2E24" else if (isOwned) "#2563EB" else "#D97706",
                            if (isEquipped) Color.parseColor("#4ADE80") else if (isOwned) Color.WHITE else Color.parseColor("#030917")
                        ) {
                            if (isEquipped) return@makeHoloActionBtn
                            val (ok, msg) = NovaSystemEngine.buyOrEquipShopItem(activity, item.id)
                            if (ok) {
                                showFloatingSystemAlert(activity, "SYSTEM SHOP", msg, isWarning = false)
                            } else {
                                Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                            }
                            renderSystemUi()
                        }
                        row.addView(col)
                        row.addView(btnBuy)
                        bodyContainer.addView(row)
                    }
                }
            }
        }

        val selectSubTab: (Int) -> Unit = { idx ->
            activeSubTab = idx.coerceIn(0, 3)
            renderSystemUi()
        }

        NovaSystemEngine.setOnStateChangedListener {
            if (!activity.isFinishing && !activity.isDestroyed && scroll.visibility == View.VISIBLE) {
                renderSystemUi()
            }
        }

        renderSystemUi()
        return Triple(scroll, renderSystemUi, selectSubTab)
    }
}
