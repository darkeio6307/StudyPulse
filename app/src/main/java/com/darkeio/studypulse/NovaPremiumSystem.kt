package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.view.Window
import android.view.WindowManager
import android.animation.ValueAnimator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

/**
 * NovaPremiumSystem v3.0 — Song-Only Lifetime Membership Engine (0% Lag)
 * - ALL Home Screen Widgets & Widget Customization are 100% FREE & UNLOCKED!
 * - 4 Lifetime Music Plans: Nova Lite | Nova Plus | Nova Pro | Nova Ultra
 * - Real Audio Bitrate Tiers (SD 96k -> High 160k -> HD 320k -> Ultra HD 320k Master)
 * - Weekly Auto-Resetting Offline MP3 Download Quotas (Lite: 5/wk, Plus: 15/wk, Pro: 35/wk, Ultra: Unlimited)
 * - Feature Gates: Profile Edit (Plus+), Friend Zone & Join Live Rooms (Pro+), Host Live Rooms & Exclusive Tags (Ultra)
 * - Live Admin "Give Premium" Manager (Select User [Name + 5-digit UID] -> Pick Plan -> Instant Cloud Sync)
 */
object NovaPremiumSystem {

    private const val PREFS_NAME = "novapulse_music_premium_v3"

    // New Song-Only Lifetime Plan Tiers
    const val TIER_FREE = "free"
    const val TIER_LITE = "lite"
    const val TIER_PLUS = "plus"
    const val TIER_PRO = "pro"
    const val TIER_ULTRA = "ultra"

    // Legacy aliases retained so existing callers compile cleanly
    const val TIER_BASIC = TIER_LITE
    const val TIER_PRO_MONTHLY = TIER_PRO

    // Luxury Brushed-Gold Palette Constants (retained for 100% Free VIP Gold widget finish!)
    val GOLD_BRIGHT: Int = Color.parseColor("#FEF08A")
    val GOLD_MID: Int = Color.parseColor("#EAB308")
    val GOLD_DEEP: Int = Color.parseColor("#854D0E")
    val GOLD_LIGHT: Int = Color.parseColor("#FDE68A")
    val GOLD_ACCENT_SOFT: Int = Color.parseColor("#FACC15")

    val PRO_SPECIAL_TAGS = listOf(
        "PRO LISTENER",
        "AUDIOPHILE",
        "VIBE MASTER",
        "NIGHT OWL",
        "BEAT SEEKER"
    )

    val ULTRA_EXCLUSIVE_TAGS = listOf(
        "ULTRA LEGEND",
        "SONIC ROYALTY",
        "FOUNDER CIRCLE",
        "STUDIO VIP",
        "IMMORTAL PULSE"
    )

    data class MusicPlanSpec(
        val id: String,
        val name: String,
        val badgeText: String,
        val tagline: String,
        val accentHex: String,
        val bgStartHex: String,
        val bgEndHex: String,
        val audioLabel: String,
        val bitrateKbps: Int,
        val weeklyDownloads: Int, // Int.MAX_VALUE = Unlimited
        val features: List<String>
    )

    data class AdminUserItem(
        val uid: String,
        val friendCode: String,
        val name: String,
        val currentPlan: String,
        val specialTag: String
    )

    val ALL_MUSIC_PLANS = listOf(
        MusicPlanSpec(
            id = TIER_LITE,
            name = "Nova Lite",
            badgeText = "NOVA LITE",
            tagline = "Take your favourite songs offline with crisp High Audio.",
            accentHex = "#38BDF8",
            bgStartHex = "#1E293B",
            bgEndHex = "#0F172A",
            audioLabel = "High Audio (160 kbps)",
            bitrateKbps = 160,
            weeklyDownloads = 5,
            features = listOf(
                "High Audio streaming (160 kbps — clearer than SD)",
                "Save up to 5 songs to device every week (weekly reset)",
                "Clean NOVA LITE badge inside your User ID & profile",
                "Lifetime validity — granted once, stays forever"
            )
        ),
        MusicPlanSpec(
            id = TIER_PLUS,
            name = "Nova Plus",
            badgeText = "NOVA PLUS",
            tagline = "Crystal-clear HD sound with full profile customization.",
            accentHex = "#A78BFA",
            bgStartHex = "#241B3A",
            bgEndHex = "#110F1D",
            audioLabel = "HD Audio (320 kbps)",
            bitrateKbps = 320,
            weeklyDownloads = 15,
            features = listOf(
                "Studio HD Audio streaming (320 kbps)",
                "Save up to 15 songs to device every week (weekly reset)",
                "Edit Profile unlocked (change Display Name & Photo)",
                "NOVA PLUS badge visible inside your User ID & profile",
                "Lifetime validity — granted once, stays forever"
            )
        ),
        MusicPlanSpec(
            id = TIER_PRO,
            name = "Nova Pro",
            badgeText = "NOVA PRO",
            tagline = "Connect with friends, join Live Rooms & flex Special Tags.",
            accentHex = "#1ED760",
            bgStartHex = "#112D1E",
            bgEndHex = "#0B1612",
            audioLabel = "HD Audio (320 kbps)",
            bitrateKbps = 320,
            weeklyDownloads = 35,
            features = listOf(
                "Studio HD Audio streaming (320 kbps)",
                "Save up to 35 songs to device every week (weekly reset)",
                "Edit Profile unlocked (Name, Photo & Special Tag)",
                "Friend Zone unlocked (add by 5-digit ID & live listening)",
                "Live Music Rooms unlocked (join & listen in real-time sync)",
                "Special Profile Tags + NOVA PRO badge on your ID"
            )
        ),
        MusicPlanSpec(
            id = TIER_ULTRA,
            name = "Nova Ultra",
            badgeText = "NOVA ULTRA",
            tagline = "Zero limits — Unlimited downloads, Room Hosting & rare tags.",
            accentHex = "#FACC15",
            bgStartHex = "#2E2209",
            bgEndHex = "#141008",
            audioLabel = "Ultra HD Master (320 kbps)",
            bitrateKbps = 320,
            weeklyDownloads = Int.MAX_VALUE,
            features = listOf(
                "Ultra HD Master Audio (320 kbps + Full Studio FX)",
                "UNLIMITED offline song downloads (zero weekly cap)",
                "Full Live Rooms Host Power (Create, Rename, Lock & Invite)",
                "Friend Zone unlocked with glowing Ultra profile ring",
                "Exclusive Rare Tags + Custom Tag + NOVA ULTRA badge",
                "Lifetime validity — ultimate NovaMusic experience"
            )
        )
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExec = Executors.newSingleThreadExecutor()

    @Volatile private var cachedPlanTier: String = TIER_FREE
    @Volatile private var cachedSpecialTag: String = ""
    @Volatile private var cachedMaxBitrateKbps: Int = 96
    @Volatile private var cloudListenerAttached = false
    private val planChangeListeners = LinkedHashSet<() -> Unit>()

    private fun sp(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun addPlanListener(listener: () -> Unit) {
        planChangeListeners.add(listener)
    }

    fun removePlanListener(listener: () -> Unit) {
        planChangeListeners.remove(listener)
    }

    private fun notifyPlanChanged() {
        mainHandler.post {
            for (l in planChangeListeners.toList()) {
                try { l.invoke() } catch (_: Throwable) {}
            }
        }
    }

    fun isAdminUser(): Boolean = try {
        NovaCloudHub.isCurrentUserAdmin()
    } catch (_: Throwable) {
        false
    }

    fun getAdminPreviewOverride(ctx: Context): String = "real"

    private fun hydrateLocalIfNeeded(ctx: Context) {
        val saved = normalizeTier(sp(ctx).getString("music_plan_tier", TIER_FREE))
        val tag = sp(ctx).getString("music_special_tag", "") ?: ""
        cachedPlanTier = if (isAdminUser() && saved == TIER_FREE) TIER_ULTRA else saved
        cachedSpecialTag = tag
        cachedMaxBitrateKbps = bitrateForTier(getMusicPlan(ctx))
    }

    fun normalizeTier(raw: String?): String = when (raw?.trim()?.lowercase(Locale.ENGLISH)) {
        TIER_LITE, "go", "basic" -> TIER_LITE
        TIER_PLUS -> TIER_PLUS
        TIER_PRO, "pro_monthly", "pro_yearly" -> TIER_PRO
        TIER_ULTRA, "advance", "advanced", "lifetime", "max" -> TIER_ULTRA
        else -> TIER_FREE
    }

    fun tierRank(tier: String): Int = when (normalizeTier(tier)) {
        TIER_LITE -> 1
        TIER_PLUS -> 2
        TIER_PRO -> 3
        TIER_ULTRA -> 4
        else -> 0
    }

    fun getMusicPlan(ctx: Context): String {
        val saved = normalizeTier(sp(ctx).getString("music_plan_tier", TIER_FREE))
        val eff = if (isAdminUser() && saved == TIER_FREE) TIER_ULTRA else saved
        cachedPlanTier = eff
        cachedMaxBitrateKbps = bitrateForTier(eff)
        return eff
    }

    fun getEffectiveTier(ctx: Context): String = getMusicPlan(ctx)

    fun isLifetimeVip(ctx: Context): Boolean = getMusicPlan(ctx) == TIER_ULTRA

    fun getPlanDisplayName(tier: String): String = when (normalizeTier(tier)) {
        TIER_LITE -> "Nova Lite"
        TIER_PLUS -> "Nova Plus"
        TIER_PRO -> "Nova Pro"
        TIER_ULTRA -> "Nova Ultra"
        else -> "Free"
    }

    fun getPlanBadgeText(tier: String): String = when (normalizeTier(tier)) {
        TIER_LITE -> "NOVA LITE"
        TIER_PLUS -> "NOVA PLUS"
        TIER_PRO -> "NOVA PRO"
        TIER_ULTRA -> "NOVA ULTRA"
        else -> "FREE"
    }

    fun getPlanAccentColor(tier: String): Int = when (normalizeTier(tier)) {
        TIER_LITE -> Color.parseColor("#38BDF8")
        TIER_PLUS -> Color.parseColor("#A78BFA")
        TIER_PRO -> Color.parseColor("#1ED760")
        TIER_ULTRA -> Color.parseColor("#FACC15")
        else -> Color.parseColor("#94A3B8")
    }

    /**
     * Verified Badge Color by Premium Tier:
     * - Nova Lite / Nova Plus -> Blue Verified (#1D9BF0)
     * - Nova Pro              -> Golden Verified (#F59E0B)
     * - Nova Ultra / Owner    -> Red Verified (#FF2E4C)
     * - Free                  -> null (unverified)
     */
    fun getVerifiedBadgeKind(tier: String, isOwner: Boolean = false): String? {
        if (isOwner) return "red"
        return when (normalizeTier(tier)) {
            TIER_ULTRA -> "red"
            TIER_PRO -> "gold"
            TIER_PLUS, TIER_LITE -> "blue"
            else -> null
        }
    }

    fun getVerifiedBadgeColor(tier: String, isOwner: Boolean = false): Int? = when (getVerifiedBadgeKind(tier, isOwner)) {
        "red" -> Color.parseColor("#FF2E4C")
        "gold" -> Color.parseColor("#F59E0B")
        "blue" -> Color.parseColor("#1D9BF0")
        else -> null
    }

    fun createVerifiedBadgeDrawable(tier: String, isOwner: Boolean = false): Drawable? {
        val kind = getVerifiedBadgeKind(tier, isOwner) ?: return null
        return VerifiedSealDrawable(kind)
    }

    private class VerifiedSealDrawable(private val kind: String) : Drawable() {
        private val sealPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.45f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = Color.WHITE
        }
        private var lastSize = -1f

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val s = minOf(b.width(), b.height()).toFloat()
            if (s != lastSize) {
                lastSize = s
                val (cTop, cBot, rimCol) = when (kind) {
                    "red" -> Triple(Color.parseColor("#FF4B64"), Color.parseColor("#D90429"), Color.parseColor("#55FFFFFF"))
                    "gold" -> Triple(Color.parseColor("#FDE047"), Color.parseColor("#D97706"), Color.parseColor("#66FFFFFF"))
                    else -> Triple(Color.parseColor("#38BDF8"), Color.parseColor("#1D4ED8"), Color.parseColor("#55FFFFFF"))
                }
                sealPaint.shader = LinearGradient(2f, 2f, 22f, 22f, cTop, cBot, Shader.TileMode.CLAMP)
                rimPaint.color = rimCol
            }
            canvas.save()
            canvas.translate(b.left + (b.width() - s) / 2f, b.top + (b.height() - s) / 2f)
            canvas.scale(s / 24f, s / 24f)

            // Seamless 8-lobe scalloped verified seal
            for (k in 0 until 8) {
                val rad = Math.toRadians(k * 45.0)
                val lx = (12.0 + 6.35 * kotlin.math.cos(rad)).toFloat()
                val ly = (12.0 + 6.35 * kotlin.math.sin(rad)).toFloat()
                canvas.drawCircle(lx, ly, 4.05f, sealPaint)
            }
            canvas.drawCircle(12f, 12f, 7.9f, sealPaint)
            canvas.drawCircle(12f, 12f, 7.6f, rimPaint)

            // Crisp centered verified tick
            val tick = Path().apply {
                moveTo(7.7f, 12.2f)
                lineTo(10.7f, 15.2f)
                lineTo(16.6f, 9.1f)
            }
            canvas.drawPath(tick, checkPaint)
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {
            sealPaint.alpha = alpha
            rimPaint.alpha = alpha
            checkPaint.alpha = alpha
        }

        override fun setColorFilter(cf: ColorFilter?) {
            sealPaint.colorFilter = cf
            checkPaint.colorFilter = cf
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    fun getTierDisplayLabel(ctx: Context): String = getPlanDisplayName(getMusicPlan(ctx))

    // ================= REAL AUDIO QUALITY TIERS =================

    fun bitrateForTier(tier: String): Int = when (normalizeTier(tier)) {
        TIER_LITE -> 160
        TIER_PLUS, TIER_PRO, TIER_ULTRA -> 320
        else -> 96
    }

    fun getCachedMaxBitrateKbps(): Int = cachedMaxBitrateKbps

    fun getAudioQualityLabel(ctx: Context): String = when (getMusicPlan(ctx)) {
        TIER_LITE -> "High Audio • 160 kbps"
        TIER_PLUS -> "HD Audio • 320 kbps"
        TIER_PRO -> "HD Audio • 320 kbps"
        TIER_ULTRA -> "Ultra HD • 320 kbps"
        else -> "SD Audio • 96 kbps"
    }

    fun getAudioQualityShortTag(ctx: Context): String = when (getMusicPlan(ctx)) {
        TIER_LITE -> "HIGH 160k"
        TIER_PLUS -> "HD 320k"
        TIER_PRO -> "HD 320k"
        TIER_ULTRA -> "ULTRA HD"
        else -> "SD 96k"
    }

    // ================= WEEKLY DOWNLOAD QUOTA (LIFETIME PLAN, WEEKLY RESET) =================

    fun getWeeklyDownloadLimit(tier: String): Int = when (normalizeTier(tier)) {
        TIER_LITE -> 5
        TIER_PLUS -> 15
        TIER_PRO -> 35
        TIER_ULTRA -> Int.MAX_VALUE
        else -> 0
    }

    private fun currentIsoWeekKey(): String {
        val cal = Calendar.getInstance()
        cal.firstDayOfWeek = Calendar.MONDAY
        return "${cal.get(Calendar.YEAR)}_W${cal.get(Calendar.WEEK_OF_YEAR)}"
    }

    fun getWeeklyDownloadsUsed(ctx: Context): Int {
        val p = sp(ctx)
        val wk = currentIsoWeekKey()
        val savedWk = p.getString("dl_week_key", "")
        if (savedWk != wk) {
            p.edit().putString("dl_week_key", wk).putInt("dl_week_count", 0).apply()
            return 0
        }
        return p.getInt("dl_week_count", 0).coerceAtLeast(0)
    }

    fun recordSongDownload(ctx: Context) {
        val p = sp(ctx)
        val wk = currentIsoWeekKey()
        val cur = getWeeklyDownloadsUsed(ctx)
        p.edit().putString("dl_week_key", wk).putInt("dl_week_count", cur + 1).apply()
        notifyPlanChanged()
    }

    fun canDownloadMusic(ctx: Context): Boolean {
        val plan = getMusicPlan(ctx)
        val lim = getWeeklyDownloadLimit(plan)
        if (lim <= 0) return false
        if (lim == Int.MAX_VALUE) return true
        return getWeeklyDownloadsUsed(ctx) < lim
    }

    fun canDownloadSongNow(ctx: Context): Pair<Boolean, String> {
        val plan = getMusicPlan(ctx)
        val lim = getWeeklyDownloadLimit(plan)
        if (lim <= 0) {
            return false to "Offline MP3 downloads unlock with Nova Lite (5/week), Nova Plus (15/week), Nova Pro (35/week), or Nova Ultra (Unlimited)."
        }
        if (lim == Int.MAX_VALUE) {
            return true to "Unlimited"
        }
        val used = getWeeklyDownloadsUsed(ctx)
        val left = (lim - used).coerceAtLeast(0)
        return if (left > 0) {
            true to "${left - 1} of $lim downloads left this week"
        } else {
            false to "Weekly download limit reached ($used/$lim used on ${getPlanDisplayName(plan)}). Resets next Monday or upgrade for more!"
        }
    }

    fun getWeeklyDownloadStatusText(ctx: Context): String {
        val plan = getMusicPlan(ctx)
        val lim = getWeeklyDownloadLimit(plan)
        return when {
            lim <= 0 -> "Downloads: Locked (Nova Lite+)"
            lim == Int.MAX_VALUE -> "Downloads: Unlimited"
            else -> {
                val left = (lim - getWeeklyDownloadsUsed(ctx)).coerceAtLeast(0)
                "Downloads: $left / $lim left this week"
            }
        }
    }

    // ================= FEATURE GATES (MUSIC & SOCIAL ONLY) =================

    fun canEditProfile(ctx: Context): Boolean = tierRank(getMusicPlan(ctx)) >= tierRank(TIER_PLUS)
    fun canUseFriendZone(ctx: Context): Boolean = tierRank(getMusicPlan(ctx)) >= tierRank(TIER_PRO)
    fun canJoinLiveRooms(ctx: Context): Boolean = tierRank(getMusicPlan(ctx)) >= tierRank(TIER_PRO)
    fun canHostLiveRooms(ctx: Context): Boolean = tierRank(getMusicPlan(ctx)) >= tierRank(TIER_ULTRA)
    fun canUseSpecialTags(ctx: Context): Boolean = tierRank(getMusicPlan(ctx)) >= tierRank(TIER_PRO)
    fun canUseUltraTags(ctx: Context): Boolean = tierRank(getMusicPlan(ctx)) >= tierRank(TIER_ULTRA)

    // ================= SPECIAL PROFILE TAGS (PRO & ULTRA) =================

    fun getUserSpecialTag(ctx: Context): String {
        val plan = getMusicPlan(ctx)
        if (!canUseSpecialTags(ctx)) return ""
        val saved = sp(ctx).getString("music_special_tag", "")?.trim().orEmpty()
        if (saved.isNotBlank()) return saved
        return if (plan == TIER_ULTRA) ULTRA_EXCLUSIVE_TAGS.first() else PRO_SPECIAL_TAGS.first()
    }

    fun setUserSpecialTag(ctx: Context, tag: String) {
        val clean = tag.trim().uppercase(Locale.ENGLISH).take(22)
        cachedSpecialTag = clean
        sp(ctx).edit().putString("music_special_tag", clean).apply()
        NovaFriendZone.schedulePresencePush()
        notifyPlanChanged()
    }

    fun getAvailableTagsForUser(ctx: Context): List<String> {
        val plan = getMusicPlan(ctx)
        return when (plan) {
            TIER_ULTRA -> ULTRA_EXCLUSIVE_TAGS + PRO_SPECIAL_TAGS
            TIER_PRO -> PRO_SPECIAL_TAGS
            else -> emptyList()
        }
    }

    // ================= 100% UNLOCKED WIDGETS COMPATIBILITY LAYER =================

    fun canUseWidget(ctx: Context, widgetIdKey: String): Boolean = true
    fun canCustomizeWidgets(ctx: Context): Boolean = true
    fun hasBasicAccess(ctx: Context): Boolean = true
    fun hasProAccess(ctx: Context): Boolean = true
    fun getMaxHomeWidgets(ctx: Context): Int = 999
    fun countActiveNovaWidgets(ctx: Context, force: Boolean = false): Int = 0
    fun invalidateWidgetCountCache() {}

    fun isProGoldEditionEnabled(ctx: Context): Boolean =
        sp(ctx).getBoolean("widget_pro_gold_enabled", false)

    fun setProGoldEditionEnabled(ctx: Context, enabled: Boolean) {
        sp(ctx).edit().putBoolean("widget_pro_gold_enabled", enabled).apply()
    }

    fun isProGoldActive(ctx: Context): Boolean = isProGoldEditionEnabled(ctx)

    fun resolveWatermarkText(ctx: Context): String {
        val p = sp(ctx)
        if (p.getBoolean("widget_wm_hidden", false)) return ""
        return p.getString("widget_wm_custom", "NOVAPULSE")?.trim() ?: "NOVAPULSE"
    }

    fun showWatermarkEditorDialog(activity: Activity, onDone: () -> Unit) {
        val p = sp(activity)
        val et = EditText(activity).apply {
            hint = "Leave empty to hide watermark"
            setText(resolveWatermarkText(activity))
            setSingleLine(true)
        }
        val wrap = LinearLayout(activity).apply {
            val pad = (20 * activity.resources.displayMetrics.density).toInt()
            setPadding(pad, pad / 2, pad, 0)
            addView(et)
        }
        AlertDialog.Builder(activity)
            .setTitle("Widget Watermark & Brand")
            .setMessage("All widget customization is 100% free! Enter custom brand text or leave blank to hide.")
            .setView(wrap)
            .setPositiveButton("Save") { _, _ ->
                val v = et.text.toString().trim().take(20)
                p.edit()
                    .putBoolean("widget_wm_hidden", v.isEmpty())
                    .putString("widget_wm_custom", v)
                    .apply()
                onDone()
                Toast.makeText(activity, if (v.isEmpty()) "Watermark hidden" else "Watermark set to $v", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Reset") { _, _ ->
                p.edit().putBoolean("widget_wm_hidden", false).putString("widget_wm_custom", "NOVAPULSE").apply()
                onDone()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    fun drawWidgetWatermark(
        ctx: Context,
        canvas: Canvas,
        rect: RectF,
        isLightCard: Boolean = false,
        alignCenterBottom: Boolean = true
    ) {
        val txt = resolveWatermarkText(ctx)
        if (txt.isBlank()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isLightCard) Color.argb(120, 20, 24, 34) else Color.argb(125, 226, 232, 240)
            textSize = (minOf(rect.width(), rect.height()) * 0.042f).coerceIn(13f, 22f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.16f
            textAlign = if (alignCenterBottom) Paint.Align.CENTER else Paint.Align.RIGHT
        }
        val x = if (alignCenterBottom) rect.centerX() else rect.right - 26f
        val y = rect.bottom - 14f
        canvas.drawText(txt, x, y, paint)
    }

    fun drawProGoldInnerFinish(
        canvas: Canvas,
        rect: RectF,
        radius: Float,
        customClipPath: Path? = null,
        hasWatermark: Boolean = false
    ) {
        canvas.save()
        val clip = customClipPath ?: Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.clipPath(clip)
        val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(
                    Color.argb(42, 254, 240, 138),
                    Color.argb(16, 234, 179, 8),
                    Color.argb(34, 133, 77, 14)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, sheen)
        canvas.restore()
    }

    fun drawProGoldOuterRim(
        canvas: Canvas,
        rect: RectF,
        radius: Float,
        strokeW: Float,
        customClipPath: Path? = null
    ) {
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeW.coerceAtLeast(2f)
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(GOLD_BRIGHT, GOLD_MID, GOLD_DEEP, GOLD_LIGHT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        if (customClipPath != null) {
            canvas.drawPath(customClipPath, rim)
        } else {
            canvas.drawRoundRect(rect, radius, radius, rim)
        }
    }

    // ================= REAL-TIME FIREBASE CLOUD SYNC =================

    private fun getPremiumRootRef(): Any? {
        return try {
            val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
            db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_music_premium_v2")
        } catch (_: Throwable) {
            null
        }
    }

    private fun child(parent: Any?, key: String): Any? {
        return try {
            parent?.javaClass?.getMethod("child", String::class.java)?.invoke(parent, key)
        } catch (_: Throwable) {
            null
        }
    }

    private fun setVal(ref: Any?, value: Any?) {
        try {
            ref?.javaClass?.getMethod("setValue", Any::class.java)?.invoke(ref, value)
        } catch (_: Throwable) {}
    }

    private fun liveListen(ref: Any?, onSnap: (Any?) -> Unit) {
        if (ref == null) return
        try {
            val cls = Class.forName("com.google.firebase.database.ValueEventListener")
            val proxy = Proxy.newProxyInstance(cls.classLoader, arrayOf(cls), InvocationHandler { _, m, args ->
                if (m.name == "onDataChange" && args != null && args.isNotEmpty()) {
                    try { onSnap(args[0]) } catch (_: Throwable) {}
                }
                null
            })
            ref.javaClass.getMethod("addValueEventListener", cls).invoke(ref, proxy)
        } catch (_: Throwable) {}
    }

    private fun singleListen(ref: Any?, onSnap: (Any?) -> Unit) {
        if (ref == null) return
        try {
            val cls = Class.forName("com.google.firebase.database.ValueEventListener")
            val proxy = Proxy.newProxyInstance(cls.classLoader, arrayOf(cls), InvocationHandler { _, m, args ->
                if (m.name == "onDataChange" && args != null && args.isNotEmpty()) {
                    try { onSnap(args[0]) } catch (_: Throwable) {}
                }
                null
            })
            ref.javaClass.getMethod("addListenerForSingleValueEvent", cls).invoke(ref, proxy)
        } catch (_: Throwable) {}
    }

    private fun snapValue(snap: Any?): Any? {
        return try { snap?.javaClass?.getMethod("getValue")?.invoke(snap) } catch (_: Throwable) { null }
    }

    private fun snapChildren(snap: Any?): Iterable<*>? {
        return try { snap?.javaClass?.getMethod("getChildren")?.invoke(snap) as? Iterable<*> } catch (_: Throwable) { null }
    }

    private fun snapKey(snap: Any?): String {
        return try { snap?.javaClass?.getMethod("getKey")?.invoke(snap)?.toString().orEmpty() } catch (_: Throwable) { "" }
    }

    @Volatile private var giftCardCurrentlyShowing = false

    private fun applySyncedPlanFromMap(ctx: Context, map: Map<*, *>?, onUpdated: (() -> Unit)? = null) {
        val safeMap = map ?: return
        val rawTier = safeMap["plan"]?.toString() ?: safeMap["tier"]?.toString()
        if (rawTier.isNullOrBlank()) return
        val newTier = normalizeTier(rawTier)
        val newTag = safeMap["specialTag"]?.toString()?.trim().orEmpty()
        val giftId = (safeMap["giftId"] as? Number)?.toLong()
            ?: (safeMap["grantedAt"] as? Number)?.toLong()
            ?: 0L
        val giftNote = safeMap["giftNote"]?.toString()?.trim().orEmpty()
        val giftFrom = safeMap["giftFrom"]?.toString()?.trim().orEmpty()
        val prevTier = sp(ctx).getString("music_plan_tier", TIER_FREE) ?: TIER_FREE
        val prevBitrate = bitrateForTier(prevTier)

        val prefsObj = sp(ctx)
        val ed = prefsObj.edit().putString("music_plan_tier", newTier)
        if (newTag.isNotBlank()) ed.putString("music_special_tag", newTag)
        val lastSeenGiftId = prefsObj.getLong("seen_gift_id", 0L)
        if (newTier != TIER_FREE && giftId > 0L && giftId > lastSeenGiftId) {
            ed.putLong("pending_gift_id", giftId)
            ed.putString("pending_gift_tier", newTier)
            ed.putString("pending_gift_note", giftNote)
            ed.putString("pending_gift_from", giftFrom.ifBlank { "Mohammad Arshad" })
            ed.putString("pending_gift_tag", newTag)
        }
        ed.apply()

        cachedPlanTier = if (isAdminUser() && newTier == TIER_FREE) TIER_ULTRA else newTier
        cachedMaxBitrateKbps = bitrateForTier(cachedPlanTier)
        if (newTag.isNotBlank()) cachedSpecialTag = newTag

        if (cachedMaxBitrateKbps != prevBitrate) {
            try { NovaMusicEngine.clearSearchCacheForQualityChange() } catch (_: Throwable) {}
        }
        NovaFriendZone.schedulePresencePush()
        notifyPlanChanged()
        if (onUpdated != null) mainHandler.post { onUpdated() }
    }

    fun checkAndShowPendingGiftCard(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed || giftCardCurrentlyShowing) return
        val p = sp(activity)
        val pendingId = p.getLong("pending_gift_id", 0L)
        val seenId = p.getLong("seen_gift_id", 0L)
        if (pendingId <= 0L || pendingId <= seenId) return
        val tier = normalizeTier(p.getString("pending_gift_tier", getMusicPlan(activity)))
        if (tier == TIER_FREE) {
            p.edit().putLong("seen_gift_id", pendingId).apply()
            return
        }
        val note = p.getString("pending_gift_note", "")?.trim().orEmpty()
        val from = p.getString("pending_gift_from", "Mohammad Arshad")?.trim().orEmpty().ifBlank { "Mohammad Arshad" }
        val tag = p.getString("pending_gift_tag", "")?.trim().orEmpty()
        p.edit().putLong("seen_gift_id", pendingId).remove("pending_gift_id").apply()
        mainHandler.postDelayed({
            if (!activity.isFinishing && !activity.isDestroyed) {
                showPremiumGiftGreetingCard(
                    activity = activity,
                    planTier = tier,
                    personalNote = note,
                    fromName = from,
                    specialTag = tag
                )
            }
        }, 380L)
    }

    @SuppressLint("SetTextI18n")
    fun showPremiumGiftGreetingCard(
        activity: Activity,
        planTier: String,
        personalNote: String,
        fromName: String = "Mohammad Arshad",
        specialTag: String = ""
    ) {
        if (activity.isFinishing || activity.isDestroyed) return
        val tier = normalizeTier(planTier).let { if (it == TIER_FREE) TIER_PRO else it }
        val accent = getPlanAccentColor(tier)
        val verifiedCol = getVerifiedBadgeColor(tier, isOwner = false) ?: accent
        val verifiedIcon = createVerifiedBadgeDrawable(tier, isOwner = false)
        val planSpec = ALL_MUSIC_PLANS.firstOrNull { it.id == tier } ?: ALL_MUSIC_PLANS.last()
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        giftCardCurrentlyShowing = true
        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dlg.setOnDismissListener { giftCardCurrentlyShowing = false }

        val root = FrameLayout(activity).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#CC05070C"))
            setPadding(dp(20), dp(24), dp(20), dp(24))
        }

        // Animated Floating Sparkle & Confetti Canvas Behind the Gift Card!
        val particleCanvas = GiftSparkleCanvasView(activity, accent, verifiedCol).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        root.addView(particleCanvas)

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.parseColor(planSpec.bgStartHex),
                    Color.parseColor("#131620"),
                    Color.parseColor(planSpec.bgEndHex)
                )
            ).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(dp(2), accent)
            }
            elevation = dp(18).toFloat()
            setPadding(dp(22), dp(24), dp(22), dp(22))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }

        // Top Special Gift Ribbon Pill
        val ribbon = TextView(activity).apply {
            text = "SPECIAL PREMIUM GIFT"
            setTextColor(Color.parseColor("#0B0C10"))
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.16f
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(accent, verifiedCol)
            ).apply { cornerRadius = dp(14).toFloat() }
            setPadding(dp(14), dp(5), dp(14), dp(5))
        }
        card.addView(ribbon)

        // Glowing Center Verified Seal Crest
        val sealRing = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(82), dp(82)).apply {
                topMargin = dp(18)
                bottomMargin = dp(14)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(38, Color.red(verifiedCol), Color.green(verifiedCol), Color.blue(verifiedCol)))
                setStroke(dp(2), verifiedCol)
            }
            if (verifiedIcon != null) {
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER)
                    setImageDrawable(verifiedIcon)
                })
            }
        }
        card.addView(sealRing)

        // Congrats Headline + Plan Name
        card.addView(TextView(activity).apply {
            text = "You've Been Gifted"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 13f
            gravity = Gravity.CENTER
        })
        card.addView(TextView(activity).apply {
            text = "${planSpec.name} • Lifetime"
            setTextColor(Color.WHITE)
            textSize = 24f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(3), 0, dp(2))
        })
        if (specialTag.isNotBlank()) {
            card.addView(TextView(activity).apply {
                text = specialTag
                setTextColor(accent)
                textSize = 10.5f
                setTypeface(null, Typeface.BOLD)
                letterSpacing = 0.10f
                background = GradientDrawable().apply {
                    cornerRadius = dp(9).toFloat()
                    setColor(Color.argb(30, Color.red(accent), Color.green(accent), Color.blue(accent)))
                    setStroke(dp(1), Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent)))
                }
                setPadding(dp(10), dp(4), dp(10), dp(4))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(6)
                }
            })
        }

        // Frosted Glass Personal Note Quote Box
        val noteText = personalNote.ifBlank {
            "Welcome to ${planSpec.name}! Enjoy crystal-clear audio, exclusive perks, and your new Verified Badge — gifted with love."
        }
        val noteBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#880B0E16"))
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(16)
                bottomMargin = dp(14)
            }
        }
        noteBox.addView(TextView(activity).apply {
            text = "PERSONAL NOTE"
            setTextColor(accent)
            textSize = 9.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.14f
        })
        noteBox.addView(TextView(activity).apply {
            text = "\u201C$noteText\u201D"
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 14f
            setTypeface(null, Typeface.ITALIC)
            setLineSpacing(dp(3).toFloat(), 1.15f)
            setPadding(0, dp(7), 0, dp(8))
        })
        noteBox.addView(TextView(activity).apply {
            text = "— $fromName"
            setTextColor(Color.parseColor("#9DA3B4"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(noteBox)

        // Unlocked Perks Mini Strip
        val perksRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(18)
            }
        }
        val dlChip = if (planSpec.weeklyDownloads == Int.MAX_VALUE) "Unlimited DL" else "${planSpec.weeklyDownloads} DL / wk"
        for ((idx, chipTxt) in listOf(planSpec.audioLabel.substringBefore(" ("), dlChip, "Verified Badge").withIndex()) {
            perksRow.addView(TextView(activity).apply {
                text = chipTxt
                setTextColor(Color.WHITE)
                textSize = 10.2f
                setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor("#1DFFFFFF"))
                    setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                }
                setPadding(dp(9), dp(5), dp(9), dp(5))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    if (idx < 2) marginEnd = dp(6)
                }
            })
        }
        card.addView(perksRow)

        // Glowing Claim Button
        val btnClaim = TextView(activity).apply {
            text = "Claim & Enjoy"
            setTextColor(Color.parseColor("#0B0C10"))
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(accent, Color.WHITE)
            ).apply { cornerRadius = dp(18).toFloat() }
            setPadding(dp(16), dp(13), dp(16), dp(13))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setOnClickListener {
                card.animate().scaleX(0.88f).scaleY(0.88f).alpha(0f).setDuration(180L).withEndAction {
                    dlg.dismiss()
                }.start()
            }
        }
        card.addView(btnClaim)
        root.addView(card)

        dlg.setContentView(root)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            setDimAmount(0.55f)
        }
        dlg.show()

        // Cinematic Card Spring Entrance + Badge Pop!
        card.scaleX = 0.72f
        card.scaleY = 0.72f
        card.alpha = 0f
        card.translationY = dp(64).toFloat()
        card.animate()
            .scaleX(1f).scaleY(1f).alpha(1f).translationY(0f)
            .setDuration(420L)
            .setInterpolator(OvershootInterpolator(1.25f))
            .start()

        sealRing.scaleX = 0.3f
        sealRing.scaleY = 0.3f
        sealRing.rotation = -32f
        sealRing.animate()
            .scaleX(1f).scaleY(1f).rotation(0f)
            .setStartDelay(170L)
            .setDuration(460L)
            .setInterpolator(OvershootInterpolator(1.8f))
            .start()
    }

    private class GiftSparkleCanvasView(
        ctx: Context,
        private val c1: Int,
        private val c2: Int
    ) : View(ctx) {
        private data class Spark(val xFrac: Float, val yStart: Float, val speed: Float, val radius: Float, val col: Int, val phase: Float)
        private val sparks = ArrayList<Spark>(36)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private var t = 0f
        private var anim: ValueAnimator? = null

        init {
            val palette = intArrayOf(c1, c2, Color.WHITE, Color.parseColor("#38BDF8"), Color.parseColor("#FDE047"))
            val rnd = java.util.Random(42L)
            for (i in 0 until 36) {
                sparks.add(
                    Spark(
                        xFrac = rnd.nextFloat(),
                        yStart = rnd.nextFloat(),
                        speed = 0.16f + rnd.nextFloat() * 0.34f,
                        radius = 3.2f + rnd.nextFloat() * 5.2f,
                        col = palette[i % palette.size],
                        phase = rnd.nextFloat() * 6.28f
                    )
                )
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            anim?.cancel()
            anim = ValueAnimator.ofFloat(0f, 100f).apply {
                duration = 90_000L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener {
                    t = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        override fun onDetachedFromWindow() {
            anim?.cancel()
            anim = null
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            for (sp in sparks) {
                val yNorm = (sp.yStart + t * sp.speed) % 1.15f - 0.08f
                val drift = kotlin.math.sin((t * 4.5f + sp.phase).toDouble()).toFloat() * 26f
                val px = sp.xFrac * w + drift
                val py = yNorm * h
                val twinkle = 0.42f + 0.58f * kotlin.math.abs(kotlin.math.sin((t * 6.0f + sp.phase).toDouble()).toFloat())
                paint.color = Color.argb((twinkle * 210).toInt().coerceIn(30, 225), Color.red(sp.col), Color.green(sp.col), Color.blue(sp.col))
                canvas.drawCircle(px, py, sp.radius * (0.75f + 0.35f * twinkle), paint)
            }
        }
    }

    fun syncFromCloud(ctx: Context, onUpdated: (() -> Unit)? = null) {
        val app = ctx.applicationContext
        hydrateLocalIfNeeded(app)
        ioExec.execute {
            val root = getPremiumRootRef() ?: run {
                if (onUpdated != null) mainHandler.post { onUpdated() }
                return@execute
            }
            val uid = NovaFriendZone.resolveMyUid(app)
            val code = NovaFriendZone.getMyFriendCode(app)

            if (!cloudListenerAttached) {
                cloudListenerAttached = true
                liveListen(child(child(root, "by_uid"), uid)) { snap ->
                    val map = snapValue(snap) as? Map<*, *>
                    if (map != null) applySyncedPlanFromMap(app, map, onUpdated)
                }
                liveListen(child(child(root, "by_code"), code)) { snap ->
                    val map = snapValue(snap) as? Map<*, *>
                    if (map != null) applySyncedPlanFromMap(app, map, onUpdated)
                }
            } else {
                singleListen(child(child(root, "by_uid"), uid)) { snap ->
                    val map = snapValue(snap) as? Map<*, *>
                    if (map != null) applySyncedPlanFromMap(app, map, onUpdated)
                    else if (onUpdated != null) mainHandler.post { onUpdated() }
                }
            }
        }
    }

    // ================= ADMIN: GRANT LIFETIME PLAN TO ANY USER (NAME + 5-DIGIT UID) =================

    fun adminGrantPlanToUser(
        ctx: Context,
        targetUid: String,
        targetCode: String,
        targetName: String,
        planTier: String,
        customSpecialTag: String = "",
        giftNote: String = "",
        onDone: (Boolean, String) -> Unit
    ) {
        if (!isAdminUser()) {
            onDone(false, "Admin permission required")
            return
        }
        val cleanTier = normalizeTier(planTier)
        val cleanCode = targetCode.filter { it.isDigit() }
        val cleanTag = customSpecialTag.trim().uppercase(Locale.ENGLISH).take(22)

        ioExec.execute {
            try {
                val root = getPremiumRootRef()
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val friendsRoot = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_friends_v1")

                fun writeGrant(resolvedUid: String, resolvedCode: String) {
                    val nowTs = System.currentTimeMillis()
                    val senderName = try {
                        WidgetRefreshHelper.resolveFullUserName(ctx, PrefsManager(ctx)).takeIf { it.isNotBlank() }
                    } catch (_: Throwable) { null } ?: "Mohammad Arshad"
                    val payload = HashMap<String, Any>().apply {
                        put("plan", cleanTier)
                        put("tier", cleanTier)
                        put("uid", resolvedUid)
                        put("friendCode", resolvedCode)
                        put("name", targetName.ifBlank { "Listener #$resolvedCode" })
                        put("specialTag", cleanTag)
                        put("giftNote", giftNote.trim().take(240))
                        put("giftId", nowTs)
                        put("giftFrom", senderName)
                        put("lifetime", true)
                        put("grantedAt", nowTs)
                        put("grantedBy", NovaCloudHub.getCurrentUser()?.email ?: "admin")
                    }
                    if (resolvedUid.isNotBlank()) {
                        setVal(child(child(root, "by_uid"), resolvedUid), payload)
                        val profRef = child(child(child(friendsRoot, "users"), resolvedUid), "profile")
                        setVal(child(profRef, "planTier"), cleanTier)
                        if (cleanTag.isNotBlank()) setVal(child(profRef, "specialTag"), cleanTag)
                    }
                    if (resolvedCode.length == 5) {
                        setVal(child(child(root, "by_code"), resolvedCode), payload)
                    }
                    // If Admin granted to self, update local immediately too!
                    val myUid = NovaFriendZone.resolveMyUid(ctx)
                    val myCode = NovaFriendZone.getMyFriendCode(ctx)
                    if (resolvedUid == myUid || (resolvedCode.isNotBlank() && resolvedCode == myCode)) {
                        applySyncedPlanFromMap(ctx, payload)
                    }
                    val planLbl = getPlanDisplayName(cleanTier)
                    val dispTarget = if (targetName.isNotBlank()) "$targetName (UID: $resolvedCode)" else "UID: $resolvedCode"
                    mainHandler.post {
                        onDone(true, "Granted $planLbl (Lifetime) to $dispTarget!")
                    }
                }

                if (targetUid.isNotBlank()) {
                    writeGrant(targetUid, cleanCode)
                } else if (cleanCode.length == 5) {
                    // Resolve UID from 5-digit code first!
                    singleListen(child(child(friendsRoot, "codes"), cleanCode)) { snap ->
                        val resolvedUid = snapValue(snap)?.toString().orEmpty()
                        writeGrant(resolvedUid, cleanCode)
                    }
                } else {
                    mainHandler.post { onDone(false, "Select a user or enter a valid 5-digit User ID") }
                }
            } catch (t: Throwable) {
                mainHandler.post { onDone(false, "Failed to update plan: ${t.message}") }
            }
        }
    }

    fun fetchAllUsersForAdmin(onResult: (List<AdminUserItem>) -> Unit) {
        ioExec.execute {
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val friendsRoot = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_friends_v1")
                singleListen(child(friendsRoot, "users")) { snap ->
                    val list = mutableListOf<AdminUserItem>()
                    snapChildren(snap)?.forEach { userNode ->
                        val uid = snapKey(userNode)
                        val uMap = snapValue(userNode) as? Map<*, *> ?: return@forEach
                        val pMap = uMap["profile"] as? Map<*, *> ?: return@forEach
                        val code = pMap["friendCode"]?.toString().orEmpty()
                        val name = pMap["name"]?.toString()?.takeIf { it.isNotBlank() } ?: "Listener"
                        val tier = normalizeTier(pMap["planTier"]?.toString())
                        val tag = pMap["specialTag"]?.toString().orEmpty()
                        if (uid.isNotBlank()) {
                            list.add(AdminUserItem(uid, code, name, tier, tag))
                        }
                    }
                    val sorted = list.sortedWith(
                        compareByDescending<AdminUserItem> { tierRank(it.currentPlan) }
                            .thenBy { it.name.lowercase(Locale.ENGLISH) }
                    )
                    mainHandler.post { onResult(sorted) }
                }
            } catch (_: Throwable) {
                mainHandler.post { onResult(emptyList()) }
            }
        }
    }

    // ================= CLEAN ENGLISH UPGRADE PROMPT DIALOG =================

    fun showUpgradePromptDialog(
        activity: Activity,
        featureTitle: String,
        reason: String,
        recommendedTier: String = TIER_LITE,
        onViewPlans: () -> Unit
    ) {
        val recName = getPlanDisplayName(recommendedTier)
        AlertDialog.Builder(activity)
            .setTitle("$featureTitle  •  $recName")
            .setMessage(reason)
            .setPositiveButton("View Plans") { _, _ -> onViewPlans() }
            .setNegativeButton("Not Now", null)
            .show()
    }

    // ================= FLAGSHIP BOTTOM-SLIDING SMOKED-GLASS PREMIUM SHEET =================

    @SuppressLint("SetTextI18n")
    fun openPremiumPlansDialog(
        activity: Activity,
        onOpenAdminGrant: (() -> Unit)? = null,
        onUpdated: () -> Unit = {}
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        val curPlan = getMusicPlan(activity)
        val curAccent = getPlanAccentColor(curPlan)
        val myCode = NovaFriendZone.getMyFriendCode(activity)

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val sheetHeight = (activity.resources.displayMetrics.heightPixels * 0.87f).toInt()
        val sheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FA141822"), Color.parseColor("#FC0B0D13"))
            ).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#38FFFFFF"))
            }
            setPadding(dp(16), dp(10), dp(16), dp(16))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sheetHeight)
        }

        // Top Drag Handle Pill
        sheet.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(12)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(2).toFloat()
                setColor(Color.parseColor("#55FFFFFF"))
            }
        })

        // Clean Header Row (Title + Close Circle Button)
        val topBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        val titleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(activity).apply {
            text = "NovaMusic Plans"
            setTextColor(Color.WHITE); textSize = 20.5f; setTypeface(null, Typeface.BOLD)
        })
        titleCol.addView(TextView(activity).apply {
            text = "Lifetime Music & Social Tiers  •  All Widgets 100% Free"
            setTextColor(Color.parseColor("#9DA3B4")); textSize = 11f
        })
        val btnClose = TextView(activity).apply {
            text = "✕"
            setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#22FFFFFF"))
                setStroke(dp(1), Color.parseColor("#33FFFFFF"))
            }
            setOnClickListener { dlg.dismiss() }
        }
        topBar.addView(titleCol)
        topBar.addView(btnClose)
        sheet.addView(topBar)

        val scroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(10))
        }

        // 1. Active Membership Glass Hero Card
        val hero = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.argb(56, Color.red(curAccent), Color.green(curAccent), Color.blue(curAccent)),
                    Color.parseColor("#161923")
                )
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.argb(135, Color.red(curAccent), Color.green(curAccent), Color.blue(curAccent)))
            }
            setPadding(dp(15), dp(14), dp(15), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(14)
            }
        }
        val hRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val hLeft = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        hLeft.addView(TextView(activity).apply {
            text = "YOUR ACTIVE MEMBERSHIP"
            setTextColor(Color.parseColor("#9DA3B4")); textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.14f
        })
        hLeft.addView(TextView(activity).apply {
            text = getPlanDisplayName(curPlan) + if (curPlan != TIER_FREE) " • Lifetime" else ""
            setTextColor(Color.WHITE); textSize = 18.5f; setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(3), 0, 0)
        })
        hRow.addView(hLeft)
        hRow.addView(TextView(activity).apply {
            text = getPlanBadgeText(curPlan)
            setTextColor(Color.parseColor("#0B0C10")); textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.06f
            background = GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(curAccent) }
            setPadding(dp(9), dp(4), dp(9), dp(4))
        })
        hero.addView(hRow)

        // 2-Box Live Stats Row (Audio Quality + Weekly Quota)
        val statRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(11)
            }
        }
        fun makeHeroStat(lbl: String, valTxt: String, accent: Int): LinearLayout {
            return LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(13).toFloat()
                    setColor(Color.parseColor("#880B0D13"))
                    setStroke(dp(1), Color.parseColor("#1FFFFFFF"))
                }
                setPadding(dp(11), dp(8), dp(11), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(TextView(activity).apply {
                    text = lbl; setTextColor(Color.parseColor("#9DA3B4")); textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
                })
                addView(TextView(activity).apply {
                    text = valTxt; setTextColor(accent); textSize = 12f; setTypeface(null, Typeface.BOLD)
                    setPadding(0, dp(2), 0, 0); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
            }
        }
        val stAudio = makeHeroStat("AUDIO STREAM", getAudioQualityShortTag(activity), Color.WHITE).apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
        }
        val dlShort = getWeeklyDownloadStatusText(activity).removePrefix("Downloads: ")
        val stDl = makeHeroStat("OFFLINE QUOTA", dlShort, curAccent)
        statRow.addView(stAudio); statRow.addView(stDl)
        hero.addView(statRow)

        val metaFooter = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }
        metaFooter.addView(TextView(activity).apply {
            val tagTxt = if (canUseSpecialTags(activity)) "  •  Tag: ${getUserSpecialTag(activity)}" else ""
            text = "UID: $myCode$tagTxt"
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 11f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        if (canUseSpecialTags(activity)) {
            metaFooter.addView(TextView(activity).apply {
                text = "Change Tag"
                setTextColor(Color.WHITE); textSize = 10.5f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(11).toFloat()
                    setColor(Color.parseColor("#26FFFFFF"))
                    setStroke(dp(1), Color.parseColor("#38FFFFFF"))
                }
                setPadding(dp(10), dp(5), dp(10), dp(5))
                setOnClickListener {
                    openSpecialTagPickerDialog(activity) {
                        onUpdated()
                        dlg.dismiss()
                    }
                }
            })
        }
        hero.addView(metaFooter)
        body.addView(hero)

        // 2. Interactive Plan Switcher Tabs (Lite | Plus | Pro | Ultra)
        body.addView(TextView(activity).apply {
            text = "EXPLORE LIFETIME PLANS"
            setTextColor(Color.parseColor("#9DA3B4")); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.14f
            setPadding(dp(2), 0, 0, dp(8))
        })

        var focusedPlanId = if (curPlan != TIER_FREE) curPlan else TIER_PRO
        val tabsRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(15).toFloat()
                setColor(Color.parseColor("#161923"))
                setStroke(dp(1), Color.parseColor("#1FFFFFFF"))
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        val tabViews = LinkedHashMap<String, TextView>()
        val showcaseHost = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(14)
            }
        }

        fun renderFocusedPlanCard() {
            val plan = ALL_MUSIC_PLANS.firstOrNull { it.id == focusedPlanId } ?: ALL_MUSIC_PLANS.first()
            val accent = Color.parseColor(plan.accentHex)
            val isCurrent = curPlan == plan.id

            for ((pid, tv) in tabViews) {
                val sel = pid == focusedPlanId
                val pAcc = getPlanAccentColor(pid)
                tv.setTextColor(if (sel) Color.parseColor("#0B0C10") else Color.parseColor("#CBD5E1"))
                tv.background = if (sel) GradientDrawable().apply {
                    cornerRadius = dp(11).toFloat()
                    setColor(pAcc)
                } else null
            }

            showcaseHost.removeAllViews()
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor(plan.bgStartHex), Color.parseColor(plan.bgEndHex))
                ).apply {
                    cornerRadius = dp(20).toFloat()
                    setStroke(dp(if (isCurrent) 2 else 1), if (isCurrent) accent else Color.argb(115, Color.red(accent), Color.green(accent), Color.blue(accent)))
                }
                setPadding(dp(16), dp(15), dp(16), dp(15))
            }

            val cTop = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            cTop.addView(TextView(activity).apply {
                text = plan.name
                setTextColor(Color.WHITE); textSize = 19.5f; setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            cTop.addView(TextView(activity).apply {
                text = if (isCurrent) "ACTIVE PLAN" else "LIFETIME"
                setTextColor(Color.parseColor("#0B0C10")); textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
                background = GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(accent) }
                setPadding(dp(9), dp(4), dp(9), dp(4))
            })
            card.addView(cTop)

            card.addView(TextView(activity).apply {
                text = plan.tagline
                setTextColor(Color.parseColor("#CBD5E1")); textSize = 12f
                setPadding(0, dp(4), 0, dp(12))
            })

            // Dual Highlight Spec Tiles
            val sGrid = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(12)
                }
            }
            val dlLabel = if (plan.weeklyDownloads == Int.MAX_VALUE) "Unlimited" else "${plan.weeklyDownloads} / Week"
            val t1 = makeHeroStat("AUDIO QUALITY", plan.audioLabel, accent).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
            }
            val t2 = makeHeroStat("DEVICE DOWNLOADS", dlLabel, Color.WHITE)
            sGrid.addView(t1); sGrid.addView(t2)
            card.addView(sGrid)

            for (feat in plan.features) {
                val fRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP
                    setPadding(0, dp(3), 0, dp(3))
                }
                fRow.addView(TextView(activity).apply {
                    text = "✓"
                    setTextColor(accent); textSize = 12f; setTypeface(null, Typeface.BOLD)
                    setPadding(0, 0, dp(8), 0)
                })
                fRow.addView(TextView(activity).apply {
                    text = feat
                    setTextColor(Color.parseColor("#F1F5F9")); textSize = 12.2f
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                card.addView(fRow)
            }
            showcaseHost.addView(card)
        }

        for (plan in ALL_MUSIC_PLANS) {
            val shortLbl = plan.name.removePrefix("Nova ")
            val tab = TextView(activity).apply {
                text = shortLbl; textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(6), dp(9), dp(6), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    focusedPlanId = plan.id
                    renderFocusedPlanCard()
                }
            }
            tabViews[plan.id] = tab
            tabsRow.addView(tab)
        }
        body.addView(tabsRow)
        body.addView(showcaseHost)
        renderFocusedPlanCard()

        // 3. Compact 4-Plan Comparison Matrix (1-Glance Clarity!)
        body.addView(TextView(activity).apply {
            text = "QUICK COMPARISON"
            setTextColor(Color.parseColor("#9DA3B4")); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.14f
            setPadding(dp(2), 0, 0, dp(8))
        })

        val cmpCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#151822"))
                setStroke(dp(1), Color.parseColor("#1EFFFFFF"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        fun addCmpRow(c1: String, c2: String, c3: String, c4: String, isHeader: Boolean = false, accentCol: Int = Color.WHITE) {
            val r = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, dp(6))
            }
            fun cell(txt: String, w: Float, col: Int, bold: Boolean) = TextView(activity).apply {
                text = txt; setTextColor(col); textSize = if (isHeader) 9.8f else 11f
                setTypeface(null, if (bold) Typeface.BOLD else Typeface.NORMAL)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            }
            r.addView(cell(c1, 1.0f, if (isHeader) Color.parseColor("#9DA3B4") else accentCol, true))
            r.addView(cell(c2, 0.9f, if (isHeader) Color.parseColor("#9DA3B4") else Color.WHITE, isHeader))
            r.addView(cell(c3, 0.95f, if (isHeader) Color.parseColor("#9DA3B4") else Color.parseColor("#E2E8F0"), isHeader))
            r.addView(cell(c4, 1.35f, if (isHeader) Color.parseColor("#9DA3B4") else Color.parseColor("#CBD5E1"), isHeader))
            cmpCard.addView(r)
            if (!isHeader) {
                cmpCard.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                    setBackgroundColor(Color.parseColor("#12FFFFFF"))
                })
            }
        }
        addCmpRow("PLAN", "AUDIO", "DOWNLOAD", "UNLOCKS", isHeader = true)
        addCmpRow("Lite", "160k High", "5 / week", "Badge + Offline", false, getPlanAccentColor(TIER_LITE))
        addCmpRow("Plus", "320k HD", "15 / week", "+ Edit Profile", false, getPlanAccentColor(TIER_PLUS))
        addCmpRow("Pro", "320k HD", "35 / week", "+ Friends, Rooms, Tags", false, getPlanAccentColor(TIER_PRO))
        addCmpRow("Ultra", "Ultra HD", "Unlimited", "+ Host Rooms, Rare Tags", false, getPlanAccentColor(TIER_ULTRA))
        body.addView(cmpCard)

        body.addView(TextView(activity).apply {
            text = "Lifetime plans are granted by Admin via your 5-digit UID ($myCode). Weekly download counts reset automatically every Monday."
            setTextColor(Color.parseColor("#8A91A3")); textSize = 10.5f; gravity = Gravity.CENTER
            setPadding(dp(4), dp(12), dp(4), dp(4))
        })

        scroll.addView(body)
        sheet.addView(scroll)

        // Bottom Dock inside Sheet (Admin Give Premium CTA — zero ugly AlertDialog gray strip!)
        if (isAdminUser() && onOpenAdminGrant != null) {
            val btnAdmin = TextView(activity).apply {
                text = "Give Premium (Admin Panel)"
                setTextColor(Color.parseColor("#0B0C10")); textSize = 13.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#1ED760"), Color.parseColor("#FACC15"))
                ).apply { cornerRadius = dp(16).toFloat() }
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(10)
                }
                setOnClickListener {
                    dlg.dismiss()
                    onOpenAdminGrant()
                }
            }
            sheet.addView(btnAdmin)
        }

        dlg.setContentView(sheet)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, sheetHeight)
            setDimAmount(0.68f)
        }
        dlg.show()

        // Smooth bottom slide-up entrance animation
        sheet.translationY = dp(260).toFloat()
        sheet.alpha = 0f
        sheet.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(230L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    fun openSpecialTagPickerDialog(activity: Activity, onDone: () -> Unit = {}) {
        if (!canUseSpecialTags(activity)) {
            showUpgradePromptDialog(
                activity = activity,
                featureTitle = "Special Profile Tags",
                reason = "Special Tags unlock with Nova Pro, and Exclusive Rare + Custom Tags unlock with Nova Ultra!",
                recommendedTier = TIER_PRO
            ) { openPremiumPlansDialog(activity = activity, onUpdated = onDone) }
            return
        }
        val tags = getAvailableTagsForUser(activity).toMutableList()
        if (canUseUltraTags(activity)) tags.add("+ Custom Tag (Ultra Exclusive)")
        val cur = getUserSpecialTag(activity)
        val checked = tags.indexOfFirst { it.equals(cur, true) }.coerceAtLeast(0)

        AlertDialog.Builder(activity)
            .setTitle("Choose Your Special Tag")
            .setSingleChoiceItems(tags.toTypedArray(), checked) { dlg, which ->
                val picked = tags[which]
                dlg.dismiss()
                if (picked.startsWith("+ Custom Tag")) {
                    val et = EditText(activity).apply {
                        hint = "e.g. DARK LEGEND"
                        setText(cur)
                        setSingleLine(true)
                    }
                    AlertDialog.Builder(activity)
                        .setTitle("Set Custom Ultra Tag")
                        .setView(et)
                        .setPositiveButton("Save") { _, _ ->
                            val v = et.text.toString().trim()
                            if (v.isNotBlank()) {
                                setUserSpecialTag(activity, v)
                                Toast.makeText(activity, "Special Tag set to ${v.uppercase(Locale.ENGLISH)}", Toast.LENGTH_SHORT).show()
                                onDone()
                            }
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                } else {
                    setUserSpecialTag(activity, picked)
                    Toast.makeText(activity, "Special Tag set to $picked", Toast.LENGTH_SHORT).show()
                    onDone()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ================= ADMIN "GIVE PREMIUM" OVERLAY [ Plan + User (Name + 5-Digit UID) ] =================

    @SuppressLint("SetTextI18n")
    fun buildAdminPremiumManagerOverlay(
        activity: Activity,
        rootFrame: FrameLayout,
        insertBefore: View,
        makeBackBtn: (() -> Unit) -> View,
        onPremiumChanged: () -> Unit,
        onClose: () -> Unit
    ): Pair<FrameLayout, () -> Unit> {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        val SOLID_BG = Color.parseColor("#0B0C10")
        val SOLID_CARD = Color.parseColor("#15171E")
        val SOLID_CARD_2 = Color.parseColor("#1F2330")
        val GREEN = Color.parseColor("#1ED760")
        val SUB = Color.parseColor("#9DA3B4")

        val overlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(SOLID_BG)
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setPadding(dp(16), dp(36), dp(16), dp(18))
        }

        // Header
        val head = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(makeBackBtn { onClose() })
        val hTxt = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) }
        }
        hTxt.addView(TextView(activity).apply {
            text = "Give Premium"
            setTextColor(Color.WHITE); textSize = 20f; setTypeface(null, Typeface.BOLD)
        })
        hTxt.addView(TextView(activity).apply {
            text = "Grant Lifetime NovaMusic Plans by User (Name + UID)"
            setTextColor(SUB); textSize = 11.2f
        })
        head.addView(hTxt)
        col.addView(head)

        var selectedPlan = TIER_PRO
        var selectedUser: AdminUserItem? = null
        var allUsersCache: List<AdminUserItem> = emptyList()

        // Step 1: Plan Selector Pills
        col.addView(TextView(activity).apply {
            text = "1. SELECT LIFETIME PLAN"
            setTextColor(SUB); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
            setPadding(dp(2), dp(16), 0, dp(8))
        })

        val planPillsRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val planDefs = listOf(
            TIER_FREE to "Free",
            TIER_LITE to "Lite",
            TIER_PLUS to "Plus",
            TIER_PRO to "Pro",
            TIER_ULTRA to "Ultra"
        )
        val planBtnMap = LinkedHashMap<String, TextView>()
        fun stylePlanButtons() {
            for ((tierKey, tv) in planBtnMap) {
                val sel = selectedPlan == tierKey
                val accent = getPlanAccentColor(tierKey)
                tv.setTextColor(if (sel) Color.parseColor("#0B0C10") else Color.WHITE)
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(if (sel) accent else SOLID_CARD_2)
                    if (!sel) setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                }
            }
        }
        for ((tierKey, lbl) in planDefs) {
            val tv = TextView(activity).apply {
                text = lbl; textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(6), dp(10), dp(6), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5) }
                setOnClickListener {
                    selectedPlan = tierKey
                    stylePlanButtons()
                }
            }
            planBtnMap[tierKey] = tv
            planPillsRow.addView(tv)
        }
        stylePlanButtons()
        col.addView(planPillsRow)

        // Optional Special Tag Input (for Pro & Ultra)
        val etCustomTag = EditText(activity).apply {
            hint = "Optional Special Tag (e.g. FOUNDER CIRCLE)"
            setHintTextColor(Color.parseColor("#6D7485"))
            setTextColor(Color.WHITE); textSize = 13f; setSingleLine(true)
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat(); setColor(SOLID_CARD); setStroke(dp(1), Color.parseColor("#26FFFFFF"))
            }
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }
        col.addView(etCustomTag)

        // Personal Greeting Card Note Input (shows on recipient's animated Gift Card!)
        val etGiftNote = EditText(activity).apply {
            hint = "Personal Gift Card Note (shown with animation on their phone)"
            setHintTextColor(Color.parseColor("#6D7485"))
            setTextColor(Color.WHITE); textSize = 12.8f; maxLines = 3
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat(); setColor(SOLID_CARD); setStroke(dp(1), Color.parseColor("#3538BDF8"))
            }
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
        }
        col.addView(etGiftNote)

        // Step 2: Select User (Name + 5-Digit UID)
        col.addView(TextView(activity).apply {
            text = "2. SELECT USER (NAME + 5-DIGIT UID)"
            setTextColor(SUB); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
            setPadding(dp(2), dp(16), 0, dp(8))
        })

        val tvSelectedUserBanner = TextView(activity).apply {
            text = "No user selected yet — pick from list or type 5-digit UID below"
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 12f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat(); setColor(SOLID_CARD); setStroke(dp(1), Color.parseColor("#381ED760"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            }
        }
        col.addView(tvSelectedUserBanner)

        val etSearchUser = EditText(activity).apply {
            hint = "Search by Name or enter 5-digit UID..."
            setHintTextColor(Color.parseColor("#6D7485"))
            setTextColor(Color.WHITE); textSize = 13.5f; setSingleLine(true)
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat(); setColor(SOLID_CARD_2); setStroke(dp(1), Color.parseColor("#30FFFFFF"))
            }
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            }
        }
        col.addView(etSearchUser)

        // Action CTA Row: [Give Premium (Lifetime)]  [Preview Card]
        val ctaRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        val btnGrant = TextView(activity).apply {
            text = "Give Premium + Send Card"
            setTextColor(Color.parseColor("#0B0C10")); textSize = 13.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#FACC15"))
            ).apply { cornerRadius = dp(16).toFloat() }
            setPadding(dp(12), dp(13), dp(12), dp(13))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f).apply { marginEnd = dp(8) }
        }
        val btnPreviewCard = TextView(activity).apply {
            text = "Preview Card"
            setTextColor(Color.WHITE); textSize = 12.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat(); setColor(SOLID_CARD_2); setStroke(dp(1), Color.parseColor("#3838BDF8"))
            }
            setPadding(dp(10), dp(13), dp(10), dp(13))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f)
            setOnClickListener {
                showPremiumGiftGreetingCard(
                    activity = activity,
                    planTier = selectedPlan,
                    personalNote = etGiftNote.text.toString(),
                    fromName = try { WidgetRefreshHelper.resolveFullUserName(activity, PrefsManager(activity)) } catch (_: Throwable) { "Mohammad Arshad" },
                    specialTag = etCustomTag.text.toString().trim().uppercase(Locale.ENGLISH)
                )
            }
        }
        ctaRow.addView(btnGrant)
        ctaRow.addView(btnPreviewCard)
        col.addView(ctaRow)

        // Scrollable Users Directory List (Name + UID + Current Plan Badge)
        val scroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val usersCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(usersCol)
        col.addView(scroll)

        fun renderUserDirectory() {
            usersCol.removeAllViews()
            val q = etSearchUser.text.toString().trim().lowercase(Locale.ENGLISH)
            val filtered = allUsersCache.filter { u ->
                q.isEmpty() || u.name.lowercase(Locale.ENGLISH).contains(q) || u.friendCode.contains(q)
            }
            if (filtered.isEmpty()) {
                usersCol.addView(TextView(activity).apply {
                    text = if (q.length == 5 && q.all { it.isDigit() }) {
                        "Tap 'Give Premium' above to grant directly to UID: $q"
                    } else {
                        "No matching users found yet."
                    }
                    setTextColor(SUB); textSize = 12f; setPadding(dp(4), dp(10), dp(4), dp(10))
                })
                return
            }
            for (u in filtered) {
                val isSel = selectedUser?.uid == u.uid
                val planCol = getPlanAccentColor(u.currentPlan)
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(if (isSel) Color.parseColor("#241ED760") else SOLID_CARD)
                        setStroke(dp(1), if (isSel) GREEN else Color.parseColor("#18FFFFFF"))
                    }
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(7)
                    }
                    setOnClickListener {
                        selectedUser = u
                        tvSelectedUserBanner.text = "Selected: ${u.name}  •  UID: ${u.friendCode.ifBlank { "-----" }}"
                        tvSelectedUserBanner.setTextColor(GREEN)
                        renderUserDirectory()
                    }
                }
                val tCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                tCol.addView(TextView(activity).apply {
                    text = u.name; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                tCol.addView(TextView(activity).apply {
                    text = "UID: ${u.friendCode.ifBlank { "-----" }}" + if (u.specialTag.isNotBlank()) "  •  ${u.specialTag}" else ""
                    setTextColor(SUB); textSize = 11.2f; setTypeface(Typeface.MONOSPACE, Typeface.NORMAL)
                })
                val badge = TextView(activity).apply {
                    text = getPlanBadgeText(u.currentPlan)
                    setTextColor(Color.parseColor("#0B0C10")); textSize = 9.5f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(planCol) }
                    setPadding(dp(8), dp(4), dp(8), dp(4))
                }
                row.addView(tCol); row.addView(badge)
                usersCol.addView(row)
            }
        }

        fun reloadUsers() {
            usersCol.removeAllViews()
            usersCol.addView(TextView(activity).apply {
                text = "Loading users (Name + UID)..."; setTextColor(SUB); textSize = 12f; setPadding(dp(4), dp(10), dp(4), dp(10))
            })
            fetchAllUsersForAdmin { list ->
                allUsersCache = list
                renderUserDirectory()
            }
        }

        btnGrant.setOnClickListener {
            val typed = etSearchUser.text.toString().trim()
            val typedDigits = typed.filter { it.isDigit() }
            val u = selectedUser
            val targetUid = u?.uid ?: ""
            val targetCode = u?.friendCode?.takeIf { it.length == 5 } ?: if (typedDigits.length == 5) typedDigits else ""
            val targetName = u?.name ?: ""
            if (targetUid.isBlank() && targetCode.length != 5) {
                Toast.makeText(activity, "Select a user from the list or type a 5-digit UID", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            adminGrantPlanToUser(
                ctx = activity,
                targetUid = targetUid,
                targetCode = targetCode,
                targetName = targetName,
                planTier = selectedPlan,
                customSpecialTag = etCustomTag.text.toString(),
                giftNote = etGiftNote.text.toString()
            ) { ok, msg ->
                Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                if (ok) {
                    onPremiumChanged()
                    reloadUsers()
                }
            }
        }

        etSearchUser.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) { renderUserDirectory() }
            override fun afterTextChanged(s: Editable?) {}
        })

        overlay.addView(col)
        val idx = rootFrame.indexOfChild(insertBefore).coerceAtLeast(0)
        rootFrame.addView(overlay, idx)
        return overlay to { reloadUsers() }
    }
}
