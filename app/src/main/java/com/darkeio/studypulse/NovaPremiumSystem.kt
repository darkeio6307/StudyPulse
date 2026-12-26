package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.net.URLEncoder
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import android.graphics.drawable.ColorDrawable
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowManager
import android.animation.ValueAnimator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.RadialGradient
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
import java.lang.ref.WeakReference
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * NovaPremiumSystem v3.7 — Zero-Lag Song-Only Lifetime Engine + Luxury 3D Lifafa Gift Card & Live Claim Receipts
 * - ZERO idle animators (0% background GPU/CPU load on 60Hz–144Hz displays!)
 * - Luxury Matte-Obsidian & Foil Envelope with seamless non-overlapping flap/pocket geometry
 * - Single-shot 750ms celebration burst on open (auto-stops immediately!)
 * - Strictly 1-Time Lifafa Delivery per Gift ID (synchronized local + cloud receipt dedup)
 * - Smart Cloud Sync: only notifies UI / refreshes widgets when plan or tag ACTUALLY changes!
 */
object NovaPremiumSystem {

    private const val PREFS_NAME = "novapulse_music_premium_v3"

    const val TIER_FREE = "free"
    const val TIER_LITE = "lite"
    const val TIER_PLUS = "plus"
    const val TIER_PRO = "pro"
    const val TIER_ULTRA = "ultra"

    const val TIER_BASIC = TIER_LITE
    const val TIER_PRO_MONTHLY = TIER_PRO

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
        val weeklyDownloads: Int,
        val features: List<String>
    )

    data class AdminUserItem(
        val uid: String,
        val friendCode: String,
        val name: String,
        val currentPlan: String,
        val specialTag: String,
        val giftId: Long = 0L,
        val giftOpenedId: Long = 0L,
        val giftClaimedId: Long = 0L,
        val giftClaimedAt: Long = 0L,
        val giftStatus: String = ""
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
                "Up to 2 Custom Music Stories / day (24H) + IG/WA QR Share",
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
                "Up to 3 Custom Music Stories / day (24H) + Custom Fonts",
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
                "Up to 4 Custom Music Stories / day (24H) + Story Studio",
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
                "Max 5 Custom Music Stories / day (24H) + All Studio Themes",
                "Exclusive Rare Tags + Custom Tag + NOVA ULTRA badge",
                "Lifetime validity — ultimate NovaMusic experience"
            )
        )
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExec = Executors.newSingleThreadExecutor()
    private val giftSyncLock = Any()

    @Volatile private var cachedPlanTier: String = TIER_FREE
    @Volatile private var cachedSpecialTag: String = ""
    @Volatile private var cachedMaxBitrateKbps: Int = 96

    @Volatile private var attachedUid: String = ""
    @Volatile private var attachedCode: String = ""
    @Volatile private var adminReceiptListenerAttached: Boolean = false
    @Volatile private var adminReceiptsInitialLoaded: Boolean = false
    private val knownOpenedReceiptIds = ConcurrentHashMap.newKeySet<Long>()
    private val knownClaimedReceiptIds = ConcurrentHashMap.newKeySet<Long>()
    private val inMemoryShownGiftIds = ConcurrentHashMap.newKeySet<Long>()
    private val sentOpenedReceiptIds = ConcurrentHashMap.newKeySet<Long>()
    private val sentClaimedReceiptIds = ConcurrentHashMap.newKeySet<Long>()
    private var adminReceiptRefreshCallback: (() -> Unit)? = null

    private var activeActivityRef: WeakReference<Activity>? = null
    private val planChangeListeners = LinkedHashSet<() -> Unit>()

    @Volatile private var giftCardCurrentlyShowing = false
    @Volatile private var currentlyShowingGiftId: Long = -1L

    fun bindActiveActivity(activity: Activity) {
        activeActivityRef = WeakReference(activity)
    }

    fun unbindActiveActivity(activity: Activity) {
        if (activeActivityRef?.get() === activity) activeActivityRef = null
    }

    private fun sp(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Persistent cross-account ledger (NEVER cleared on account switch -> zero repeat Payment Approved / Lifafa alerts!)
    private fun notifLedgerSp(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("novapulse_notif_ledger_persist_v1", Context.MODE_PRIVATE)

    private fun hasGiftBeenShownLocally(ctx: Context, giftId: Long): Boolean {
        if (giftId <= 0L) return true
        if (inMemoryShownGiftIds.contains(giftId)) return true
        val p = sp(ctx)
        val openedSet = p.getStringSet("opened_gift_ids_v2", null)
        if (openedSet?.contains(giftId.toString()) == true) return true
        if (p.getLong("opened_gift_max_id_v2", 0L) >= giftId) return true
        val ledgerOpened = notifLedgerSp(ctx).getStringSet("opened_gift_ids_persist_v1", null)
        if (ledgerOpened?.contains(giftId.toString()) == true) return true
        return false
    }

    private fun recordGiftShownLocally(ctx: Context, giftId: Long) {
        if (giftId <= 0L) return
        inMemoryShownGiftIds.add(giftId)
        val p = sp(ctx)
        val prevSet = p.getStringSet("opened_gift_ids_v2", null)?.toMutableSet() ?: HashSet()
        prevSet.add(giftId.toString())
        val trimmed = if (prevSet.size > 40) {
            prevSet.mapNotNull { it.toLongOrNull() }.sortedDescending().take(40).map { it.toString() }.toSet()
        } else prevSet
        val prevMax = p.getLong("opened_gift_max_id_v2", 0L)
        p.edit()
            .putLong("opened_gift_max_id_v2", maxOf(prevMax, giftId))
            .putLong("seen_gift_id", maxOf(prevMax, giftId))
            .putStringSet("opened_gift_ids_v2", trimmed)
            .remove("pending_gift_id")
            .commit()

        val ledger = notifLedgerSp(ctx)
        val lSet = ledger.getStringSet("opened_gift_ids_persist_v1", null)?.toMutableSet() ?: HashSet()
        lSet.add(giftId.toString())
        val lTrim = if (lSet.size > 80) {
            lSet.mapNotNull { it.toLongOrNull() }.sortedDescending().take(80).map { it.toString() }.toSet()
        } else lSet
        ledger.edit().putStringSet("opened_gift_ids_persist_v1", lTrim).commit()
    }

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

    fun tierRank(tier: String?): Int = when (normalizeTier(tier)) {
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

    fun getPlanDisplayName(tier: String?): String = when (normalizeTier(tier)) {
        TIER_LITE -> "Nova Lite"
        TIER_PLUS -> "Nova Plus"
        TIER_PRO -> "Nova Pro"
        TIER_ULTRA -> "Nova Ultra"
        else -> "Free"
    }

    fun getPlanBadgeText(tier: String?): String = when (normalizeTier(tier)) {
        TIER_LITE -> "NOVA LITE"
        TIER_PLUS -> "NOVA PLUS"
        TIER_PRO -> "NOVA PRO"
        TIER_ULTRA -> "NOVA ULTRA"
        else -> "FREE"
    }

    fun getPlanAccentColor(tier: String?): Int = when (normalizeTier(tier)) {
        TIER_LITE -> Color.parseColor("#38BDF8")
        TIER_PLUS -> Color.parseColor("#A78BFA")
        TIER_PRO -> Color.parseColor("#1ED760")
        TIER_ULTRA -> Color.parseColor("#FACC15")
        else -> Color.parseColor("#94A3B8")
    }

    fun getVerifiedBadgeKind(tier: String?, isOwner: Boolean = false): String? {
        if (isOwner) return "red"
        return when (normalizeTier(tier)) {
            TIER_ULTRA -> "red"
            TIER_PRO -> "gold"
            TIER_PLUS, TIER_LITE -> "blue"
            else -> null
        }
    }

    fun getVerifiedBadgeColor(tier: String?, isOwner: Boolean = false): Int? = when (getVerifiedBadgeKind(tier, isOwner)) {
        "red" -> Color.parseColor("#FF2E4C")
        "gold" -> Color.parseColor("#F59E0B")
        "blue" -> Color.parseColor("#1D9BF0")
        else -> null
    }

    fun createVerifiedBadgeDrawable(tier: String?, isOwner: Boolean = false): Drawable? {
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
            for (k in 0 until 8) {
                val rad = Math.toRadians(k * 45.0)
                val lx = (12.0 + 6.35 * kotlin.math.cos(rad)).toFloat()
                val ly = (12.0 + 6.35 * kotlin.math.sin(rad)).toFloat()
                canvas.drawCircle(lx, ly, 4.05f, sealPaint)
            }
            canvas.drawCircle(12f, 12f, 7.9f, sealPaint)
            canvas.drawCircle(12f, 12f, 7.6f, rimPaint)
            val tick = Path().apply {
                moveTo(7.7f, 12.2f); lineTo(10.7f, 15.2f); lineTo(16.6f, 9.1f)
            }
            canvas.drawPath(tick, checkPaint)
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) { sealPaint.alpha = alpha; rimPaint.alpha = alpha; checkPaint.alpha = alpha }
        override fun setColorFilter(cf: ColorFilter?) { sealPaint.colorFilter = cf; checkPaint.colorFilter = cf }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    fun getTierDisplayLabel(ctx: Context): String = getPlanDisplayName(getMusicPlan(ctx))

    fun bitrateForTier(tier: String?): Int = when (normalizeTier(tier)) {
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

    fun getWeeklyDownloadLimit(tier: String?): Int = when (normalizeTier(tier)) {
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
        if (lim == Int.MAX_VALUE) return true to "Unlimited"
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

    fun canEditProfile(ctx: Context): Boolean = tierRank(getMusicPlan(ctx)) >= tierRank(TIER_PLUS)
    fun canUseFriendZone(ctx: Context): Boolean = tierRank(getMusicPlan(ctx)) >= tierRank(TIER_PRO)
    fun canJoinLiveRooms(ctx: Context): Boolean = tierRank(getMusicPlan(ctx)) >= tierRank(TIER_PRO)
    fun canHostLiveRooms(ctx: Context): Boolean = tierRank(getMusicPlan(ctx)) >= tierRank(TIER_ULTRA)
    fun canUseSpecialTags(ctx: Context): Boolean = tierRank(getMusicPlan(ctx)) >= tierRank(TIER_PRO)
    fun canUseUltraTags(ctx: Context): Boolean = tierRank(getMusicPlan(ctx)) >= tierRank(TIER_ULTRA)

    // ================= PLAN-BASED DAILY MUSIC STORY LIMITS (MAX 5 / DAY) =================

    fun getDailyStoryLimit(tier: String?): Int = when (normalizeTier(tier)) {
        TIER_LITE -> 2
        TIER_PLUS -> 3
        TIER_PRO -> 4
        TIER_ULTRA -> 5
        else -> 1
    }

    fun getDailyStoryLimit(ctx: Context): Int = getDailyStoryLimit(getMusicPlan(ctx)).coerceIn(1, 5)

    private fun currentDayKey(): String {
        val cal = Calendar.getInstance()
        return "${cal.get(Calendar.YEAR)}_${cal.get(Calendar.DAY_OF_YEAR)}"
    }

    fun getStoriesPostedToday(ctx: Context): Int {
        val p = sp(ctx)
        val today = currentDayKey()
        if (p.getString("story_day_key", "") != today) {
            p.edit().putString("story_day_key", today).putInt("story_day_count", 0).apply()
            return 0
        }
        return p.getInt("story_day_count", 0).coerceAtLeast(0)
    }

    fun canPostStoryToday(ctx: Context): Pair<Boolean, String> {
        val plan = getMusicPlan(ctx)
        val lim = getDailyStoryLimit(plan)
        val used = getStoriesPostedToday(ctx)
        val left = (lim - used).coerceAtLeast(0)
        return if (left > 0) {
            true to "${left - 1} of $lim stories left today"
        } else {
            val nextHint = when (plan) {
                TIER_FREE -> "Upgrade to Nova Lite (2/day), Plus (3/day), Pro (4/day) or Ultra (5/day)!"
                TIER_LITE -> "Upgrade to Nova Plus (3/day), Pro (4/day) or Ultra (5/day)!"
                TIER_PLUS -> "Upgrade to Nova Pro (4/day) or Ultra (5/day)!"
                TIER_PRO -> "Upgrade to Nova Ultra for Max 5 stories/day!"
                else -> "Daily max limit (5/5) reached — resets tomorrow at midnight!"
            }
            false to "Daily story limit reached ($used/$lim on ${getPlanDisplayName(plan)}). $nextHint"
        }
    }

    fun recordStoryPosted(ctx: Context) {
        val p = sp(ctx)
        val today = currentDayKey()
        val cur = getStoriesPostedToday(ctx)
        p.edit().putString("story_day_key", today).putInt("story_day_count", cur + 1).apply()
        notifyPlanChanged()
    }

    fun getStoryQuotaLabel(ctx: Context): String {
        val lim = getDailyStoryLimit(ctx)
        val used = getStoriesPostedToday(ctx)
        val left = (lim - used).coerceAtLeast(0)
        return "$left/$lim stories left today"
    }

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
        return when (getMusicPlan(ctx)) {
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
                p.edit().putBoolean("widget_wm_hidden", v.isEmpty()).putString("widget_wm_custom", v).apply()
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

    fun drawWidgetWatermark(ctx: Context, canvas: Canvas, rect: RectF, isLightCard: Boolean = false, alignCenterBottom: Boolean = true) {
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
        canvas.drawText(txt, x, rect.bottom - 14f, paint)
    }

    fun drawProGoldInnerFinish(canvas: Canvas, rect: RectF, radius: Float, customClipPath: Path? = null, hasWatermark: Boolean = false) {
        canvas.save()
        val clip = customClipPath ?: Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.clipPath(clip)
        val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(Color.argb(42, 254, 240, 138), Color.argb(16, 234, 179, 8), Color.argb(34, 133, 77, 14)),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, sheen)
        canvas.restore()
    }

    fun drawProGoldOuterRim(canvas: Canvas, rect: RectF, radius: Float, strokeW: Float, customClipPath: Path? = null) {
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeW.coerceAtLeast(2f)
            shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, intArrayOf(GOLD_BRIGHT, GOLD_MID, GOLD_DEEP, GOLD_LIGHT), null, Shader.TileMode.CLAMP)
        }
        if (customClipPath != null) canvas.drawPath(customClipPath, rim) else canvas.drawRoundRect(rect, radius, radius, rim)
    }

    // ================= FIREBASE RTDB HELPERS =================

    private fun getPremiumRootRef(): Any? = try {
        val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
        db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_music_premium_v2")
    } catch (_: Throwable) { null }

    private fun child(parent: Any?, key: String): Any? = try {
        parent?.javaClass?.getMethod("child", String::class.java)?.invoke(parent, key)
    } catch (_: Throwable) { null }

    private fun setVal(ref: Any?, value: Any?) {
        try { ref?.javaClass?.getMethod("setValue", Any::class.java)?.invoke(ref, value) } catch (_: Throwable) {}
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

    private fun singleListen(ref: Any?, onError: (() -> Unit)? = null, onSnap: (Any?) -> Unit) {
        if (ref == null) { onError?.invoke(); return }
        try {
            val cls = Class.forName("com.google.firebase.database.ValueEventListener")
            val proxy = Proxy.newProxyInstance(cls.classLoader, arrayOf(cls), InvocationHandler { _, m, args ->
                when (m.name) {
                    "onDataChange" -> if (args != null && args.isNotEmpty()) {
                        try { onSnap(args[0]) } catch (_: Throwable) { onError?.invoke() }
                    }
                    "onCancelled" -> { try { onError?.invoke() } catch (_: Throwable) {} }
                }
                null
            })
            ref.javaClass.getMethod("addListenerForSingleValueEvent", cls).invoke(ref, proxy)
        } catch (_: Throwable) { onError?.invoke() }
    }

    private fun snapValue(snap: Any?): Any? = try { snap?.javaClass?.getMethod("getValue")?.invoke(snap) } catch (_: Throwable) { null }
    private fun snapChildren(snap: Any?): Iterable<*>? = try { snap?.javaClass?.getMethod("getChildren")?.invoke(snap) as? Iterable<*> } catch (_: Throwable) { null }
    private fun snapKey(snap: Any?): String = try { snap?.javaClass?.getMethod("getKey")?.invoke(snap)?.toString().orEmpty() } catch (_: Throwable) { "" }

    // ================= PURE GPU SCALE SPRING (ZERO .alpha() FBO LAG!) =================

    @SuppressLint("ClickableViewAccessibility")
    private fun applySpring(v: View, scaleDown: Float = 0.93f) {
        v.setOnTouchListener { target, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    target.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    target.animate().cancel()
                    target.animate().scaleX(scaleDown).scaleY(scaleDown).setDuration(68L).setInterpolator(DecelerateInterpolator()).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    target.animate().cancel()
                    target.animate().scaleX(1f).scaleY(1f).setDuration(180L).setInterpolator(OvershootInterpolator(1.75f)).start()
                }
            }
            false
        }
    }

    // ================= STRICT 1-TIME GIFT SYNC (ZERO REDUNDANT UI REBUILDS!) =================

    private fun applySyncedPlanFromMap(ctx: Context, map: Map<*, *>?, onUpdated: (() -> Unit)? = null) {
        val safeMap = map ?: return
        val rawTier = safeMap["plan"]?.toString() ?: safeMap["tier"]?.toString()
        if (rawTier.isNullOrBlank()) return
        val newTier = normalizeTier(rawTier)
        val newTag = safeMap["specialTag"]?.toString()?.trim().orEmpty()
        val giftId = (safeMap["giftId"] as? Number)?.toLong()
            ?: (safeMap["grantedAt"] as? Number)?.toLong()
            ?: 0L
        val remoteOpenedId = (safeMap["giftOpenedId"] as? Number)?.toLong() ?: 0L
        val remoteClaimedId = (safeMap["giftClaimedId"] as? Number)?.toLong() ?: 0L
        val remoteStatus = safeMap["giftStatus"]?.toString()?.lowercase(Locale.ENGLISH).orEmpty()
        val giftNote = safeMap["giftNote"]?.toString()?.trim().orEmpty()
        val giftFrom = safeMap["giftFrom"]?.toString()?.trim().orEmpty()

        var shouldPopLifafa = false
        var planOrTagChanged = false
        var bitrateChanged = false

        synchronized(giftSyncLock) {
            val prefsObj = sp(ctx)
            val prevTier = prefsObj.getString("music_plan_tier", TIER_FREE) ?: TIER_FREE
            val prevTag = prefsObj.getString("music_special_tag", "") ?: ""
            val prevBitrate = bitrateForTier(prevTier)

            planOrTagChanged = (newTier != prevTier) || (newTag.isNotBlank() && newTag != prevTag)

            val alreadyHandledOnCloud = (remoteClaimedId >= giftId && giftId > 0L) ||
                (remoteOpenedId >= giftId && giftId > 0L) ||
                remoteStatus == "claimed" || remoteStatus == "opened"

            if (alreadyHandledOnCloud && giftId > 0L) {
                recordGiftShownLocally(ctx, giftId)
            }

            val alreadyShownLocal = hasGiftBeenShownLocally(ctx, giftId)
            val hasNewGift = newTier != TIER_FREE && giftId > 0L && !alreadyHandledOnCloud && !alreadyShownLocal

            if (planOrTagChanged || hasNewGift) {
                val ed = prefsObj.edit()
                if (newTier != prevTier) ed.putString("music_plan_tier", newTier)
                if (newTag.isNotBlank() && newTag != prevTag) ed.putString("music_special_tag", newTag)
                if (hasNewGift) {
                    ed.putLong("pending_gift_id", giftId)
                    ed.putString("pending_gift_tier", newTier)
                    ed.putString("pending_gift_note", giftNote)
                    ed.putString("pending_gift_from", giftFrom.ifBlank { "Mohammad Arshad" })
                    ed.putString("pending_gift_tag", newTag)
                    shouldPopLifafa = true
                }
                ed.commit()
            }

            cachedPlanTier = if (isAdminUser() && newTier == TIER_FREE) TIER_ULTRA else newTier
            cachedMaxBitrateKbps = bitrateForTier(cachedPlanTier)
            if (newTag.isNotBlank()) cachedSpecialTag = newTag
            bitrateChanged = (cachedMaxBitrateKbps != prevBitrate)
        }

        if (bitrateChanged) {
            try { NovaMusicEngine.clearSearchCacheForQualityChange() } catch (_: Throwable) {}
        }
        // Only trigger presence push, UI refresh & widget eviction when plan or tag ACTUALLY changed! (0% lag!)
        if (planOrTagChanged) {
            NovaFriendZone.schedulePresencePush()
            notifyPlanChanged()
            if (onUpdated != null) mainHandler.post { onUpdated() }
        }

        if (shouldPopLifafa) {
            mainHandler.post {
                val act = activeActivityRef?.get()
                if (act != null && !act.isFinishing && !act.isDestroyed) {
                    checkAndShowPendingGiftCard(act)
                }
            }
        }
    }

    private fun markGiftOpenedOnCloud(ctx: Context, giftId: Long, planTier: String) {
        val app = ctx.applicationContext
        // Mark locally IMMEDIATELY on actual Lifafa open -> NEVER appears again on future launches!
        recordGiftShownLocally(app, giftId)
        if (giftId <= 0L) return
        if (!sentOpenedReceiptIds.add(giftId)) return
        ioExec.execute {
            try {
                val root = FirebaseDatabase.getInstance().getReference("novapulse_music_premium_v2")
                val uid = NovaFriendZone.resolveMyUid(app)
                val code = NovaFriendZone.getMyFriendCode(app)
                val name = try { WidgetRefreshHelper.resolveFullUserName(app, PrefsManager(app)) } catch (_: Throwable) { "Listener" }
                val now = System.currentTimeMillis()
                val upd = mapOf<String, Any>(
                    "giftOpenedId" to giftId,
                    "giftOpenedAt" to now,
                    "giftStatus" to "opened"
                )
                if (uid.isNotBlank()) root.child("by_uid").child(uid).updateChildren(upd)
                if (code.length == 5) root.child("by_code").child(code).updateChildren(upd)
                root.child("gift_receipts").child(giftId.toString()).updateChildren(
                    mapOf<String, Any>(
                        "giftId" to giftId,
                        "uid" to uid,
                        "friendCode" to code,
                        "recipientName" to name,
                        "plan" to normalizeTier(planTier),
                        "status" to "opened",
                        "openedAt" to now
                    )
                )
            } catch (_: Throwable) {}
        }
    }

    private fun markGiftClaimedOnCloud(ctx: Context, giftId: Long, planTier: String) {
        val app = ctx.applicationContext
        recordGiftShownLocally(app, giftId)
        if (giftId <= 0L) return
        if (!sentClaimedReceiptIds.add(giftId)) return
        sentOpenedReceiptIds.add(giftId)

        ioExec.execute {
            try {
                val root = FirebaseDatabase.getInstance().getReference("novapulse_music_premium_v2")
                val uid = NovaFriendZone.resolveMyUid(app)
                val code = NovaFriendZone.getMyFriendCode(app)
                val name = try { WidgetRefreshHelper.resolveFullUserName(app, PrefsManager(app)) } catch (_: Throwable) { "Listener" }
                val now = System.currentTimeMillis()
                val upd = mapOf<String, Any>(
                    "giftOpenedId" to giftId,
                    "giftClaimedId" to giftId,
                    "giftClaimedAt" to now,
                    "giftStatus" to "claimed"
                )
                if (uid.isNotBlank()) root.child("by_uid").child(uid).updateChildren(upd)
                if (code.length == 5) root.child("by_code").child(code).updateChildren(upd)
                root.child("gift_receipts").child(giftId.toString()).setValue(
                    hashMapOf<String, Any>(
                        "giftId" to giftId,
                        "uid" to uid,
                        "friendCode" to code,
                        "recipientName" to name,
                        "plan" to normalizeTier(planTier),
                        "status" to "claimed",
                        "claimedAt" to now
                    )
                )
            } catch (_: Throwable) {}
        }
    }

    fun checkAndShowPendingGiftCard(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed) return
        activeActivityRef = WeakReference(activity)

        val pendingId: Long
        val tier: String
        val note: String
        val from: String
        val tag: String

        synchronized(giftSyncLock) {
            if (giftCardCurrentlyShowing) return
            val p = sp(activity)
            pendingId = p.getLong("pending_gift_id", 0L)
            if (pendingId <= 0L || hasGiftBeenShownLocally(activity, pendingId)) {
                if (pendingId > 0L) p.edit().remove("pending_gift_id").apply()
                return
            }
            tier = normalizeTier(p.getString("pending_gift_tier", getMusicPlan(activity)))
            if (tier == TIER_FREE) {
                recordGiftShownLocally(activity, pendingId)
                return
            }
            note = p.getString("pending_gift_note", "")?.trim().orEmpty()
            from = p.getString("pending_gift_from", "Mohammad Arshad")?.trim().orEmpty().ifBlank { "Mohammad Arshad" }
            tag = p.getString("pending_gift_tag", "")?.trim().orEmpty()

            // Do NOT mark opened yet! Keep pending_gift_id alive until user ACTUALLY taps the Wax Seal to open!
            giftCardCurrentlyShowing = true
            currentlyShowingGiftId = pendingId
        }

        mainHandler.post {
            if (activity.isFinishing || activity.isDestroyed) {
                giftCardCurrentlyShowing = false
                currentlyShowingGiftId = -1L
                return@post
            }
            showPremiumGiftGreetingCard(
                activity = activity,
                planTier = tier,
                personalNote = note,
                fromName = from,
                specialTag = tag,
                giftId = pendingId,
                isPreview = false
            )
        }
    }

    // ================= LUXURY 3D LIFAFA (ZERO-LAG, SEAMLESS GEOMETRY, FOIL FINISH) =================

    private data class EnvelopeTheme(
        val foilLight: Int,
        val foilMid: Int,
        val bodyTop: Int,
        val bodyBot: Int,
        val flapTop: Int,
        val flapBot: Int,
        val pocketLeft: Int,
        val pocketRight: Int,
        val pocketFrontTop: Int,
        val pocketFrontBot: Int,
        val liningTop: Int,
        val liningBot: Int
    )

    private fun resolveEnvelopeTheme(tier: String): EnvelopeTheme = when (normalizeTier(tier)) {
        TIER_ULTRA -> EnvelopeTheme(
            foilLight = Color.parseColor("#FEF08A"),
            foilMid = Color.parseColor("#EAB308"),
            bodyTop = Color.parseColor("#211A10"),
            bodyBot = Color.parseColor("#110D08"),
            flapTop = Color.parseColor("#271F13"),
            flapBot = Color.parseColor("#1A140C"),
            pocketLeft = Color.parseColor("#19140E"),
            pocketRight = Color.parseColor("#14100B"),
            pocketFrontTop = Color.parseColor("#221B11"),
            pocketFrontBot = Color.parseColor("#15110B"),
            liningTop = Color.parseColor("#332714"),
            liningBot = Color.parseColor("#19130A")
        )
        TIER_PRO -> EnvelopeTheme(
            foilLight = Color.parseColor("#A7F3D0"),
            foilMid = Color.parseColor("#10B981"),
            bodyTop = Color.parseColor("#121D19"),
            bodyBot = Color.parseColor("#0A100E"),
            flapTop = Color.parseColor("#172620"),
            flapBot = Color.parseColor("#101A16"),
            pocketLeft = Color.parseColor("#111B17"),
            pocketRight = Color.parseColor("#0D1512"),
            pocketFrontTop = Color.parseColor("#15221D"),
            pocketFrontBot = Color.parseColor("#0E1713"),
            liningTop = Color.parseColor("#1E332A"),
            liningBot = Color.parseColor("#0E1914")
        )
        TIER_PLUS -> EnvelopeTheme(
            foilLight = Color.parseColor("#DDD6FE"),
            foilMid = Color.parseColor("#8B5CF6"),
            bodyTop = Color.parseColor("#1A1626"),
            bodyBot = Color.parseColor("#0E0C15"),
            flapTop = Color.parseColor("#211C30"),
            flapBot = Color.parseColor("#151220"),
            pocketLeft = Color.parseColor("#161322"),
            pocketRight = Color.parseColor("#110F1B"),
            pocketFrontTop = Color.parseColor("#1C182A"),
            pocketFrontBot = Color.parseColor("#13101D"),
            liningTop = Color.parseColor("#2B2340"),
            liningBot = Color.parseColor("#141021")
        )
        else -> EnvelopeTheme(
            foilLight = Color.parseColor("#BAE6FD"),
            foilMid = Color.parseColor("#38BDF8"),
            bodyTop = Color.parseColor("#131B26"),
            bodyBot = Color.parseColor("#0A0F16"),
            flapTop = Color.parseColor("#192332"),
            flapBot = Color.parseColor("#111822"),
            pocketLeft = Color.parseColor("#121A24"),
            pocketRight = Color.parseColor("#0E141C"),
            pocketFrontTop = Color.parseColor("#17202D"),
            pocketFrontBot = Color.parseColor("#101620"),
            liningTop = Color.parseColor("#203044"),
            liningBot = Color.parseColor("#101824")
        )
    }

    @SuppressLint("SetTextI18n")
    fun showPremiumGiftGreetingCard(
        activity: Activity,
        planTier: String,
        personalNote: String,
        fromName: String = "Mohammad Arshad",
        specialTag: String = "",
        giftId: Long = 0L,
        isPreview: Boolean = false
    ) {
        if (activity.isFinishing || activity.isDestroyed) {
            giftCardCurrentlyShowing = false
            currentlyShowingGiftId = -1L
            return
        }
        val tier = normalizeTier(planTier).let { if (it == TIER_FREE) TIER_PRO else it }
        val accent = getPlanAccentColor(tier)
        val envTheme = resolveEnvelopeTheme(tier)
        val verifiedCol = getVerifiedBadgeColor(tier, isOwner = false) ?: accent
        val verifiedIcon = createVerifiedBadgeDrawable(tier, isOwner = false)
        val planSpec = ALL_MUSIC_PLANS.firstOrNull { it.id == tier } ?: ALL_MUSIC_PLANS.last()
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val screenW = activity.resources.displayMetrics.widthPixels
        val screenH = activity.resources.displayMetrics.heightPixels

        giftCardCurrentlyShowing = true
        if (giftId > 0L) currentlyShowingGiftId = giftId

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dlg.setCanceledOnTouchOutside(false)
        dlg.setOnDismissListener {
            giftCardCurrentlyShowing = false
            currentlyShowingGiftId = -1L
        }

        val root = FrameLayout(activity).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            clipChildren = false
            clipToPadding = false
        }

        // Layer A: Static Single-Draw Velvet Spotlight Backdrop (0% idle CPU/GPU cost, hides noisy underlying screen!)
        val spotlightBg = LuxurySpotlightBackdropView(activity, envTheme.foilMid, envTheme.foilLight).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        root.addView(spotlightBg)

        // Layer B: One-Shot 750ms Celebration Burst View (idle until opened, stops completely after 750ms!)
        val burstView = OneShotCelebrationBurstView(activity, envTheme.foilLight, accent, verifiedCol).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            visibility = View.GONE
        }
        root.addView(burstView)

        // Top-right crisp close button
        val btnClose = TextView(activity).apply {
            text = "✕"
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 13.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#24FFFFFF"))
                setStroke(dp(1), Color.parseColor("#33FFFFFF"))
            }
            layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.TOP or Gravity.END).apply {
                topMargin = dp(40); marginEnd = dp(18)
            }
            setOnClickListener { dlg.dismiss() }
        }
        applySpring(btnClose, 0.88f)
        root.addView(btnClose)

        // Centered Stage for Envelope + Emerging Card
        val stage = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            clipChildren = false
            clipToPadding = false
        }
        root.addView(stage)

        val envW = minOf(screenW - dp(40), dp(320))
        val envH = (envW * 0.65f).toInt()
        val envCornerPx = dp(20).toFloat()
        val envOutline = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, envCornerPx)
            }
        }

        // Top Header above closed envelope (fades cleanly once opened!)
        val closedTopHeader = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply {
                bottomMargin = (envH / 2) + dp(54)
            }
        }
        closedTopHeader.addView(TextView(activity).apply {
            text = "A SPECIAL GIFT ARRIVED"
            setTextColor(envTheme.foilLight)
            textSize = 10.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.22f; gravity = Gravity.CENTER
        })
        closedTopHeader.addView(TextView(activity).apply {
            text = planSpec.name
            setTextColor(Color.WHITE)
            textSize = 23f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(0, dp(3), 0, 0)
        })

        val envGroup = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(envW, envH, Gravity.CENTER)
            clipChildren = false
            clipToPadding = false
        }

        // Layer 0: Envelope Back Interior (hardware rounded outline — zero clipPath!)
        val envBack = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(envW, envH)
            elevation = dp(1).toFloat()
            outlineProvider = envOutline
            clipToOutline = true
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(envTheme.bodyTop, envTheme.bodyBot)
            ).apply {
                cornerRadius = envCornerPx
                setStroke(dp(1), Color.argb(95, Color.red(envTheme.foilLight), Color.green(envTheme.foilLight), Color.blue(envTheme.foilLight)))
            }
        }
        envGroup.addView(envBack)

        // Tucked Card Edge hidden neatly inside lower pocket (never pokes behind closed V-flap!)
        val peekCardSlip = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(envW - dp(44), (envH * 0.46f).toInt(), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                bottomMargin = dp(10)
            }
            elevation = dp(3).toFloat()
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(envTheme.bodyTop, envTheme.bodyBot)
            ).apply {
                cornerRadius = dp(12).toFloat()
            }
        }
        envGroup.addView(peekCardSlip)

        // Layer 1: Front Pocket (hardware rounded outline, seamless trapezoidal fold BELOW seal!)
        val envFrontPocket = LuxuryEnvelopePocketView(
            ctx = activity,
            theme = envTheme,
            fromLabel = "FROM ${fromName.uppercase(Locale.ENGLISH).take(24)}",
            cornerPx = envCornerPx
        ).apply {
            layoutParams = FrameLayout.LayoutParams(envW, envH)
            outlineProvider = envOutline
            clipToOutline = true
            elevation = dp(8).toFloat()
        }
        envGroup.addView(envFrontPocket)

        // Layer 2: Seamless Rounded-V Top Flap with Soft Cast Shadow + Exact Corner Match!
        val envTopFlap = LuxuryEnvelopeFlapView(
            ctx = activity,
            theme = envTheme,
            cornerPx = envCornerPx
        ).apply {
            layoutParams = FrameLayout.LayoutParams(envW, envH)
            pivotX = envW / 2f
            pivotY = 0f
            cameraDistance = 12000f * d
            elevation = dp(11).toFloat()
        }
        envGroup.addView(envTopFlap)

        // Layer 3: Royal Embossed Metallic Wax Seal with Sculpted Crown + Sparkle Crest!
        val sealOuter = dp(68)
        val waxSeal = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(sealOuter, sealOuter, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = (envH * 0.545f).toInt() - sealOuter / 2
            }
            elevation = dp(13).toFloat()
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                setImageDrawable(LuxuryWaxCrestDrawable(envTheme.foilLight, envTheme.foilMid, envTheme.bodyBot))
            })
        }
        envGroup.addView(waxSeal)

        // Minimal Frosted Prompt Pill below Envelope
        val tvTapHint = TextView(activity).apply {
            text = "Tap seal to open"
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 12.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.05f; gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#1CFFFFFF"))
                setStroke(dp(1), Color.argb(80, Color.red(envTheme.foilLight), Color.green(envTheme.foilLight), Color.blue(envTheme.foilLight)))
            }
            setPadding(dp(20), dp(9), dp(20), dp(9))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply {
                topMargin = (envH / 2) + dp(46)
            }
        }

        // ---- LUXURY EMERGING GIFT CARD (glides smoothly UP above open Lifafa!) ----
        val cardW = minOf(screenW - dp(36), dp(330))
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(envTheme.bodyTop, Color.parseColor("#12151F"), envTheme.bodyBot)
            ).apply {
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), Color.argb(145, Color.red(envTheme.foilLight), Color.green(envTheme.foilLight), Color.blue(envTheme.foilLight)))
            }
            elevation = dp(5).toFloat()
            visibility = View.INVISIBLE
            setPadding(dp(20), dp(18), dp(20), dp(18))
            layoutParams = FrameLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        }

        // Subtle metallic accent bar at top of card
        card.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(3)).apply { bottomMargin = dp(12) }
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(envTheme.foilMid, envTheme.foilLight, envTheme.foilMid)
            ).apply { cornerRadius = dp(2).toFloat() }
        })

        // Verified Crest Halo
        val sealRing = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(68), dp(68)).apply { bottomMargin = dp(10) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(32, Color.red(verifiedCol), Color.green(verifiedCol), Color.blue(verifiedCol)))
                setStroke(dp(1), Color.argb(145, Color.red(verifiedCol), Color.green(verifiedCol), Color.blue(verifiedCol)))
            }
            if (verifiedIcon != null) {
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER)
                    setImageDrawable(verifiedIcon)
                })
            }
        }
        card.addView(sealRing)

        card.addView(TextView(activity).apply {
            text = "SPECIAL PREMIUM GIFT"
            setTextColor(envTheme.foilLight); textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.18f; gravity = Gravity.CENTER
        })
        card.addView(TextView(activity).apply {
            text = "${planSpec.name} • Lifetime"
            setTextColor(Color.WHITE); textSize = 22.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(0, dp(3), 0, dp(2))
        })
        if (specialTag.isNotBlank()) {
            card.addView(TextView(activity).apply {
                text = specialTag
                setTextColor(envTheme.foilLight); textSize = 9.8f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
                background = GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(Color.argb(26, Color.red(envTheme.foilLight), Color.green(envTheme.foilLight), Color.blue(envTheme.foilLight)))
                    setStroke(dp(1), Color.argb(75, Color.red(envTheme.foilLight), Color.green(envTheme.foilLight), Color.blue(envTheme.foilLight)))
                }
                setPadding(dp(9), dp(3), dp(9), dp(3))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) }
            })
        }

        // Personal Note Frosted Card
        val noteText = personalNote.ifBlank {
            "Welcome to ${planSpec.name}! Enjoy crystal-clear audio, exclusive perks, and your Verified Badge — gifted with love."
        }
        val noteBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#8C090C14"))
                setStroke(dp(1), Color.parseColor("#20FFFFFF"))
            }
            setPadding(dp(15), dp(12), dp(15), dp(12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(14); bottomMargin = dp(12)
            }
        }
        noteBox.addView(TextView(activity).apply {
            text = "PERSONAL NOTE"
            setTextColor(envTheme.foilLight); textSize = 9f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.14f
        })
        noteBox.addView(TextView(activity).apply {
            text = "\u201C$noteText\u201D"
            setTextColor(Color.parseColor("#F1F5F9")); textSize = 13.4f; setTypeface(null, Typeface.ITALIC)
            setLineSpacing(dp(3).toFloat(), 1.15f)
            setPadding(0, dp(6), 0, dp(7))
        })
        noteBox.addView(TextView(activity).apply {
            text = "— $fromName"
            setTextColor(Color.parseColor("#9DA3B4")); textSize = 11f; setTypeface(null, Typeface.BOLD); gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(noteBox)

        // Compact 3-Perk Strip
        val perksRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(15) }
        }
        val dlChip = if (planSpec.weeklyDownloads == Int.MAX_VALUE) "Unlimited DL" else "${planSpec.weeklyDownloads} DL / wk"
        for ((idx, chipTxt) in listOf(planSpec.audioLabel.substringBefore(" ("), dlChip, "Verified").withIndex()) {
            perksRow.addView(TextView(activity).apply {
                text = chipTxt
                setTextColor(Color.parseColor("#E2E8F0")); textSize = 10f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(9).toFloat()
                    setColor(Color.parseColor("#18FFFFFF"))
                    setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                }
                setPadding(dp(9), dp(5), dp(9), dp(5))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    if (idx < 2) marginEnd = dp(6)
                }
            })
        }
        card.addView(perksRow)

        val btnClaim = TextView(activity).apply {
            text = if (isPreview) "Close Preview" else "Claim & Enjoy"
            setTextColor(Color.parseColor("#0B0C10")); textSize = 14f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(envTheme.foilLight, Color.WHITE)
            ).apply { cornerRadius = dp(16).toFloat() }
            setPadding(dp(16), dp(13), dp(16), dp(13))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                if (!isPreview && giftId > 0L) {
                    markGiftClaimedOnCloud(activity, giftId, tier)
                    Toast.makeText(activity, "Gift claimed! Enjoy ${planSpec.name}", Toast.LENGTH_SHORT).show()
                }
                card.animate().scaleX(0.92f).scaleY(0.92f).translationY(-dp(24).toFloat()).setDuration(175L).withEndAction {
                    dlg.dismiss()
                }.start()
                envGroup.animate().translationY(dp(240).toFloat()).scaleX(0.84f).scaleY(0.84f).setDuration(175L).start()
            }
        }
        applySpring(btnClaim, 0.94f)
        card.addView(btnClaim)

        stage.addView(closedTopHeader)
        stage.addView(envGroup)
        stage.addView(card)
        stage.addView(tvTapHint)

        // ---- SILKY 0-LAG OPENING CHOREOGRAPHY ----
        var hasOpened = false
        val openLifafaAction = {
            if (!hasOpened) {
                hasOpened = true
                waxSeal.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                closedTopHeader.animate().translationY(-dp(18).toFloat()).alpha(0f).setDuration(180L).withEndAction {
                    closedTopHeader.visibility = View.GONE
                }.start()
                tvTapHint.animate().scaleX(0.85f).scaleY(0.85f).alpha(0f).setDuration(140L).withEndAction {
                    tvTapHint.visibility = View.GONE
                }.start()

                if (!isPreview && giftId > 0L) {
                    markGiftOpenedOnCloud(activity, giftId, tier)
                }

                // 1. Pop seal cleanly
                waxSeal.animate().scaleX(1.22f).scaleY(1.22f).setDuration(105L).withEndAction {
                    waxSeal.animate().scaleX(0f).scaleY(0f).setDuration(110L).withEndAction {
                        waxSeal.visibility = View.GONE
                    }.start()
                }.start()

                // 2. Smooth 3D Top Flap Open -> drops behind card at -90°
                var swappedLining = false
                ValueAnimator.ofFloat(0f, -178f).apply {
                    duration = 420L
                    interpolator = DecelerateInterpolator()
                    addUpdateListener { anim ->
                        val deg = anim.animatedValue as Float
                        envTopFlap.rotationX = deg
                        if (!swappedLining && deg <= -90f) {
                            swappedLining = true
                            envTopFlap.setOpenedLining(true)
                            envTopFlap.elevation = dp(1).toFloat()
                        }
                    }
                    start()
                }

                // 3. Card slides UP cleanly out of the open Lifafa while Lifafa settles gracefully behind it!
                val envDropY = (screenH * 0.255f).coerceIn(dp(150).toFloat(), dp(220).toFloat())
                val cardFinalY = -(screenH * 0.042f).coerceIn(dp(16).toFloat(), dp(40).toFloat())

                mainHandler.postDelayed({
                    if (activity.isFinishing || activity.isDestroyed) return@postDelayed
                    peekCardSlip.visibility = View.GONE
                    card.scaleX = 0.58f
                    card.scaleY = 0.50f
                    card.translationY = dp(12).toFloat()
                    card.elevation = dp(5).toFloat()
                    card.visibility = View.VISIBLE

                    // Fire 1-shot 750ms sparkle burst!
                    burstView.visibility = View.VISIBLE
                    burstView.playOnce()

                    envGroup.animate()
                        .translationY(envDropY)
                        .scaleX(0.88f)
                        .scaleY(0.88f)
                        .setDuration(520L)
                        .setInterpolator(DecelerateInterpolator())
                        .start()

                    card.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .translationY(cardFinalY)
                        .setDuration(540L)
                        .setInterpolator(OvershootInterpolator(1.08f))
                        .start()

                    mainHandler.postDelayed({
                        card.elevation = dp(16).toFloat()
                        sealRing.scaleX = 0.55f
                        sealRing.scaleY = 0.55f
                        sealRing.animate()
                            .scaleX(1f).scaleY(1f)
                            .setDuration(360L)
                            .setInterpolator(OvershootInterpolator(1.6f))
                            .start()
                    }, 290L)
                }, 200L)
            }
        }

        waxSeal.setOnClickListener { openLifafaAction() }
        envGroup.setOnClickListener { openLifafaAction() }
        tvTapHint.setOnClickListener { openLifafaAction() }

        dlg.setContentView(root)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            setDimAmount(0.45f)
        }
        dlg.show()

        // Single crisp entrance pop (ZERO infinite idle animators!)
        envGroup.scaleX = 0.78f
        envGroup.scaleY = 0.78f
        envGroup.translationY = dp(64).toFloat()
        envGroup.animate()
            .scaleX(1f).scaleY(1f).translationY(0f)
            .setDuration(340L)
            .setInterpolator(OvershootInterpolator(1.16f))
            .start()
    }


    /**
     * Royal Sculpted Metallic Wax Seal Crest — Concentric foil medallion + precision Royal Crown + 4-point Sparkle!
     */
    private class LuxuryWaxCrestDrawable(
        private val foilLight: Int,
        private val foilMid: Int,
        private val deepInk: Int
    ) : Drawable() {
        private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#66000000")
        }
        private val outerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val innerWellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.85f
            color = Color.argb(175, Color.red(foilLight), Color.green(foilLight), Color.blue(foilLight))
        }
        private val crownPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val gemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
        private val crownPath = Path()
        private val starPath = Path()
        private var lastSize = -1f

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val s = minOf(b.width(), b.height()).toFloat()
            if (s != lastSize) {
                lastSize = s
                outerRingPaint.shader = LinearGradient(
                    2f, 2f, 22f, 22f,
                    intArrayOf(foilLight, foilMid, Color.argb(255, Color.red(foilMid) / 2, Color.green(foilMid) / 2, Color.blue(foilMid) / 2)),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                innerWellPaint.shader = RadialGradient(
                    10.2f, 9.4f, 11f,
                    intArrayOf(Color.parseColor("#262D3E"), deepInk),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                crownPaint.shader = LinearGradient(
                    6f, 7f, 18f, 18f,
                    intArrayOf(Color.WHITE, foilLight, foilMid),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }

            canvas.save()
            canvas.translate(b.left + (b.width() - s) / 2f, b.top + (b.height() - s) / 2f)
            canvas.scale(s / 24f, s / 24f)

            canvas.drawCircle(12f, 12.8f, 10.6f, shadowPaint)
            canvas.drawCircle(12f, 12f, 10.5f, outerRingPaint)
            canvas.drawCircle(12f, 12f, 9.1f, innerWellPaint)
            canvas.drawCircle(12f, 12f, 8.25f, strokePaint)

            crownPath.reset()
            crownPath.moveTo(6.8f, 15.6f)
            crownPath.lineTo(6.1f, 9.6f)
            crownPath.lineTo(9.3f, 12.1f)
            crownPath.lineTo(12.0f, 7.6f)
            crownPath.lineTo(14.7f, 12.1f)
            crownPath.lineTo(17.9f, 9.6f)
            crownPath.lineTo(17.2f, 15.6f)
            crownPath.close()
            canvas.drawPath(crownPath, crownPaint)

            canvas.drawRoundRect(RectF(7.0f, 16.4f, 17.0f, 17.6f), 0.6f, 0.6f, crownPaint)

            canvas.drawCircle(12.0f, 6.8f, 0.72f, gemPaint)
            canvas.drawCircle(6.0f, 9.0f, 0.58f, gemPaint)
            canvas.drawCircle(18.0f, 9.0f, 0.58f, gemPaint)

            starPath.reset()
            starPath.moveTo(12.0f, 11.4f)
            starPath.lineTo(12.55f, 13.0f)
            starPath.lineTo(14.0f, 13.5f)
            starPath.lineTo(12.55f, 14.0f)
            starPath.lineTo(12.0f, 15.1f)
            starPath.lineTo(11.45f, 14.0f)
            starPath.lineTo(10.0f, 13.5f)
            starPath.lineTo(11.45f, 13.0f)
            starPath.close()
            canvas.drawPath(starPath, gemPaint)

            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {
            outerRingPaint.alpha = alpha; innerWellPaint.alpha = alpha; crownPaint.alpha = alpha; strokePaint.alpha = alpha
        }
        override fun setColorFilter(cf: ColorFilter?) {
            outerRingPaint.colorFilter = cf; crownPaint.colorFilter = cf
        }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /**
     * Static Single-Draw Velvet Spotlight Backdrop — draws ONCE, 0% per-frame CPU/GPU cost!
     */
    private class LuxurySpotlightBackdropView(
        ctx: Context,
        private val accentMid: Int,
        private val accentLight: Int
    ) : View(ctx) {
        private val bgPaint = Paint().apply { color = Color.parseColor("#F306080E") }
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private var lastW = 0
        private var lastH = 0

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            canvas.drawRect(0f, 0f, w, h, bgPaint)
            if (width != lastW || height != lastH) {
                lastW = width; lastH = height
                glowPaint.shader = RadialGradient(
                    w / 2f, h * 0.46f, maxOf(w, h) * 0.52f,
                    intArrayOf(
                        Color.argb(62, Color.red(accentMid), Color.green(accentMid), Color.blue(accentMid)),
                        Color.argb(18, Color.red(accentLight), Color.green(accentLight), Color.blue(accentLight)),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w, h, glowPaint)

            // 8 subtle static ambient bokeh stars (drawn once, zero animation lag!)
            val pts = arrayOf(
                floatArrayOf(0.14f, 0.22f, 3.6f, 90f),
                floatArrayOf(0.84f, 0.19f, 4.4f, 110f),
                floatArrayOf(0.22f, 0.78f, 3.8f, 80f),
                floatArrayOf(0.82f, 0.74f, 4.2f, 95f),
                floatArrayOf(0.10f, 0.50f, 2.8f, 70f),
                floatArrayOf(0.90f, 0.46f, 3.0f, 75f),
                floatArrayOf(0.32f, 0.15f, 2.6f, 65f),
                floatArrayOf(0.70f, 0.85f, 3.2f, 70f)
            )
            for (pt in pts) {
                dotPaint.color = Color.argb(pt[3].toInt(), Color.red(accentLight), Color.green(accentLight), Color.blue(accentLight))
                canvas.drawCircle(pt[0] * w, pt[1] * h, pt[2], dotPaint)
            }
        }
    }

    /**
     * One-Shot 750ms Celebration Burst — plays ONCE when envelope opens, then stops & hides completely!
     */
    private class OneShotCelebrationBurstView(
        ctx: Context,
        private val c1: Int,
        private val c2: Int,
        private val c3: Int
    ) : View(ctx) {
        private data class Particle(val angle: Double, val dist: Float, val size: Float, val col: Int)
        private val particles = ArrayList<Particle>(22)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private var progress = 0f
        private var anim: ValueAnimator? = null

        init {
            val cols = intArrayOf(c1, c2, c3, Color.WHITE)
            val rnd = java.util.Random(77L)
            for (i in 0 until 22) {
                val deg = -165.0 + (i * (150.0 / 21.0)) + (rnd.nextDouble() * 10.0 - 5.0)
                particles.add(
                    Particle(
                        angle = Math.toRadians(deg),
                        dist = 0.24f + rnd.nextFloat() * 0.24f,
                        size = 4.5f + rnd.nextFloat() * 5.0f,
                        col = cols[i % cols.size]
                    )
                )
            }
        }

        fun playOnce() {
            anim?.cancel()
            progress = 0f
            anim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 760L
                interpolator = DecelerateInterpolator(1.6f)
                addUpdateListener {
                    progress = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        override fun onDetachedFromWindow() {
            anim?.cancel(); anim = null; super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            if (progress <= 0f || progress >= 1f) return
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val cx = w / 2f
            val cy = h * 0.48f
            val maxR = minOf(w, h)
            val alphaFrac = (1f - progress).coerceIn(0f, 1f)
            for (p in particles) {
                val r = p.dist * maxR * progress
                val px = cx + (kotlin.math.cos(p.angle) * r).toFloat()
                val py = cy + (kotlin.math.sin(p.angle) * r).toFloat() + (progress * progress * 65f)
                paint.color = Color.argb((alphaFrac * 225).toInt(), Color.red(p.col), Color.green(p.col), Color.blue(p.col))
                canvas.drawCircle(px, py, p.size * (0.55f + 0.45f * alphaFrac), paint)
            }
        }
    }

    /**
     * Seamless Luxury Top Flap — exact corner alignment + smooth quadratic rounded V-tip + soft drop shadow!
     */
    private class LuxuryEnvelopeFlapView(
        ctx: Context,
        private val theme: EnvelopeTheme,
        private val cornerPx: Float
    ) : View(ctx) {
        private var opened = false
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10f
            color = Color.parseColor("#55000000")
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val flapPath = Path()
        private val rimPath = Path()
        private var lastW = 0
        private var lastH = 0

        fun setOpenedLining(isOpen: Boolean) {
            opened = isOpen
            lastW = 0 // rebuild shader for lining
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val tipY = h * 0.55f
            val rTip = w * 0.085f

            if (width != lastW || height != lastH) {
                lastW = width; lastH = height
                flapPath.reset()
                flapPath.moveTo(0f, cornerPx)
                flapPath.quadTo(0f, 0f, cornerPx, 0f)
                flapPath.lineTo(w - cornerPx, 0f)
                flapPath.quadTo(w, 0f, w, cornerPx)
                flapPath.lineTo(w, cornerPx * 0.55f)
                flapPath.lineTo(w / 2f + rTip, tipY - rTip * 0.58f)
                flapPath.quadTo(w / 2f, tipY + rTip * 0.16f, w / 2f - rTip, tipY - rTip * 0.58f)
                flapPath.lineTo(0f, cornerPx * 0.55f)
                flapPath.close()

                rimPath.reset()
                rimPath.moveTo(1.5f, cornerPx * 0.55f)
                rimPath.lineTo(w / 2f - rTip, tipY - rTip * 0.58f)
                rimPath.quadTo(w / 2f, tipY + rTip * 0.16f, w / 2f + rTip, tipY - rTip * 0.58f)
                rimPath.lineTo(w - 1.5f, cornerPx * 0.55f)

                if (opened) {
                    fillPaint.shader = LinearGradient(0f, 0f, 0f, tipY, theme.liningTop, theme.liningBot, Shader.TileMode.CLAMP)
                    rimPaint.color = Color.argb(90, Color.red(theme.foilLight), Color.green(theme.foilLight), Color.blue(theme.foilLight))
                } else {
                    fillPaint.shader = LinearGradient(0f, 0f, w * 0.3f, tipY, theme.flapTop, theme.flapBot, Shader.TileMode.CLAMP)
                    rimPaint.color = Color.argb(140, Color.red(theme.foilLight), Color.green(theme.foilLight), Color.blue(theme.foilLight))
                }
            }

            if (!opened) {
                canvas.save()
                canvas.translate(0f, 5f)
                canvas.drawPath(rimPath, shadowPaint)
                canvas.restore()
            }
            canvas.drawPath(flapPath, fillPaint)
            canvas.drawPath(rimPath, rimPaint)
        }
    }

    /**
     * Seamless Luxury Envelope Front Pocket — Smooth trapezoidal lower fold BELOW the seal (ZERO crossing lines!)
     */
    private class LuxuryEnvelopePocketView(
        ctx: Context,
        private val theme: EnvelopeTheme,
        private val fromLabel: String,
        private val cornerPx: Float
    ) : View(ctx) {
        private val sidePaintL = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = theme.pocketLeft }
        private val sidePaintR = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = theme.pocketRight }
        private val bottomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val creasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            color = Color.argb(48, Color.red(theme.foilLight), Color.green(theme.foilLight), Color.blue(theme.foilLight))
        }
        private val outerRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.4f
            color = Color.argb(115, Color.red(theme.foilLight), Color.green(theme.foilLight), Color.blue(theme.foilLight))
        }
        private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(195, Color.red(theme.foilLight), Color.green(theme.foilLight), Color.blue(theme.foilLight))
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.16f
        }
        private val pathL = Path()
        private val pathR = Path()
        private val pathB = Path()
        private val rimRect = RectF()
        private var lastW = 0
        private var lastH = 0

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            if (width != lastW || height != lastH) {
                lastW = width; lastH = height
                // Side folds meet neatly behind the lower fold
                pathL.reset()
                pathL.moveTo(0f, 0f)
                pathL.lineTo(w * 0.44f, h * 0.62f)
                pathL.lineTo(0f, h)
                pathL.close()

                pathR.reset()
                pathR.moveTo(w, 0f)
                pathR.lineTo(w * 0.56f, h * 0.62f)
                pathR.lineTo(w, h)
                pathR.close()

                // Luxury curved trapezoidal bottom fold (crest at 0.62h -> NEVER collides with top flap!)
                pathB.reset()
                pathB.moveTo(0f, h)
                pathB.lineTo(w * 0.36f, h * 0.62f)
                pathB.quadTo(w * 0.50f, h * 0.59f, w * 0.64f, h * 0.62f)
                pathB.lineTo(w, h)
                pathB.close()

                bottomPaint.shader = LinearGradient(0f, h * 0.59f, 0f, h, theme.pocketFrontTop, theme.pocketFrontBot, Shader.TileMode.CLAMP)
                rimRect.set(1.2f, 1.2f, w - 1.2f, h - 1.2f)
                labelPaint.textSize = (w * 0.030f).coerceIn(18f, 26f)
            }

            canvas.drawPath(pathL, sidePaintL)
            canvas.drawPath(pathR, sidePaintR)
            canvas.drawPath(pathB, bottomPaint)
            canvas.drawPath(pathB, creasePaint)
            canvas.drawText(fromLabel, w / 2f, h - (h * 0.115f), labelPaint)
            canvas.drawRoundRect(rimRect, cornerPx, cornerPx, outerRimPaint)
        }
    }

    // ================= LIVE FIREBASE SYNC (ZERO REDUNDANT WORK!) =================

    fun startAdminReceiptWatcher(ctx: Context) {
        if (!isAdminUser() || adminReceiptListenerAttached) return
        val root = getPremiumRootRef() ?: return
        adminReceiptListenerAttached = true
        val app = ctx.applicationContext
        liveListen(child(root, "gift_receipts")) { snap ->
            val firstBatch = !adminReceiptsInitialLoaded
            adminReceiptsInitialLoaded = true
            var newAlertMsg: String? = null
            snapChildren(snap)?.forEach { ch ->
                val map = snapValue(ch) as? Map<*, *> ?: return@forEach
                val gId = (map["giftId"] as? Number)?.toLong() ?: snapKey(ch).toLongOrNull() ?: return@forEach
                val status = map["status"]?.toString()?.lowercase(Locale.ENGLISH).orEmpty()
                val recName = map["recipientName"]?.toString()?.takeIf { it.isNotBlank() } ?: "User"
                val recCode = map["friendCode"]?.toString().orEmpty()
                val planName = getPlanDisplayName(map["plan"]?.toString().orEmpty())
                if (status == "claimed") {
                    if (knownClaimedReceiptIds.add(gId) && !firstBatch) {
                        newAlertMsg = "$recName ($recCode) ne $planName gift dekh kar CLAIM kar liya!"
                    }
                    knownOpenedReceiptIds.add(gId)
                } else if (status == "opened") {
                    if (knownOpenedReceiptIds.add(gId) && !firstBatch) {
                        newAlertMsg = "$recName ($recCode) ne apna $planName lifafa khol liya!"
                    }
                }
            }
            mainHandler.post {
                adminReceiptRefreshCallback?.invoke()
                if (!newAlertMsg.isNullOrBlank()) {
                    val act = activeActivityRef?.get() ?: app
                    Toast.makeText(act, newAlertMsg, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun syncFromCloud(ctx: Context, onUpdated: (() -> Unit)? = null) {
        val app = ctx.applicationContext
        hydrateLocalIfNeeded(app)

        val uidNow = NovaFriendZone.resolveMyUid(app)
        val codeNow = NovaFriendZone.getMyFriendCode(app)

        // Fast path when listeners are already attached: immediately surface any unopened Lifafa + light sync!
        if (uidNow == attachedUid && (codeNow.length != 5 || codeNow == attachedCode)) {
            val act = activeActivityRef?.get()
            if (act != null && !act.isFinishing && !act.isDestroyed && sp(app).getLong("pending_gift_id", 0L) > 0L) {
                checkAndShowPendingGiftCard(act)
            }
            try {
                val root = FirebaseDatabase.getInstance().getReference("novapulse_music_premium_v2")
                if (codeNow.length == 5) {
                    root.child("by_code").child(codeNow).get().addOnSuccessListener { snap ->
                        val m = snap.value as? Map<*, *>
                        if (m != null) applySyncedPlanFromMap(app, m, onUpdated)
                    }
                }
                if (uidNow.isNotBlank()) {
                    root.child("by_uid").child(uidNow).get().addOnSuccessListener { snap ->
                        val m = snap.value as? Map<*, *>
                        if (m != null) applySyncedPlanFromMap(app, m, onUpdated)
                    }
                }
            } catch (_: Throwable) {}
            return
        }

        ioExec.execute {
            val root = getPremiumRootRef() ?: return@execute
            if (uidNow != attachedUid) {
                attachedUid = uidNow
                liveListen(child(child(root, "by_uid"), uidNow)) { snap ->
                    val map = snapValue(snap) as? Map<*, *>
                    if (map != null) {
                        applySyncedPlanFromMap(app, map, onUpdated)
                    } else if (!isAdminUser()) {
                        val curLocal = normalizeTier(sp(app).getString("music_plan_tier", TIER_FREE))
                        if (curLocal == TIER_FREE && cachedPlanTier != TIER_FREE) {
                            cachedPlanTier = TIER_FREE
                            cachedMaxBitrateKbps = bitrateForTier(TIER_FREE)
                            notifyPlanChanged()
                        }
                    }
                }
            }
            if (codeNow.length == 5 && codeNow != attachedCode) {
                attachedCode = codeNow
                liveListen(child(child(root, "by_code"), codeNow)) { snap ->
                    val map = snapValue(snap) as? Map<*, *>
                    if (map != null) applySyncedPlanFromMap(app, map, onUpdated)
                }
            }
        }
    }

    fun resetForAccountSwitch(ctx: Context) {
        val app = ctx.applicationContext
        try { sp(app).edit().clear().commit() } catch (_: Throwable) {}
        val baseTier = if (isAdminUser()) TIER_ULTRA else TIER_FREE
        cachedPlanTier = baseTier
        cachedSpecialTag = ""
        cachedMaxBitrateKbps = bitrateForTier(baseTier)
        attachedUid = ""
        attachedCode = ""
        adminReceiptListenerAttached = false
        adminPaymentWatcherAttached = false
        userPaymentWatcherUid = ""
        inMemoryShownGiftIds.clear()
        sentOpenedReceiptIds.clear()
        sentClaimedReceiptIds.clear()
        primaryPayMap.clear()
        legacyPayMap.clear()
        cachedPaymentRequests.clear()
        notifyPlanChanged()
    }

    // ================= WEB CHECKOUT AUTO-UID + FIREBASE PAYMENT APPROVALS ENGINE =================

    private const val CHANNEL_ADMIN_PAY = "novapulse_admin_payments_v2"
    private const val CHANNEL_USER_PAY = "novapulse_user_payments_v2"
    private const val DEFAULT_CHECKOUT_URL = "https://getnovapulse.vercel.app/novamusic-premium.html"

    data class PaymentRequestItem(
        val reqId: String,
        val uid: String,
        val friendCode: String,
        val name: String,
        val email: String,
        val plan: String,
        val amount: Int,
        val utr: String,
        val upiUsed: String,
        val status: String,
        val declineReason: String,
        val createdAt: Long,
        val resolvedAt: Long,
        val dbKey: String = "",
        val userNotified: Boolean = false
    )

    @Volatile private var cachedCheckoutUrl: String = DEFAULT_CHECKOUT_URL
    @Volatile private var adminPaymentWatcherAttached: Boolean = false
    @Volatile private var userPaymentWatcherUid: String = ""
    private val primaryPayMap = ConcurrentHashMap<String, PaymentRequestItem>()
    private val legacyPayMap = ConcurrentHashMap<String, PaymentRequestItem>()
    private val cachedPaymentRequests = CopyOnWriteArrayList<PaymentRequestItem>()
    private val paymentRequestListeners = CopyOnWriteArrayList<() -> Unit>()
    private val newAdminPaymentAlertListeners = CopyOnWriteArrayList<(PaymentRequestItem) -> Unit>()

    fun addPaymentRequestsListener(listener: () -> Unit) {
        if (!paymentRequestListeners.contains(listener)) paymentRequestListeners.add(listener)
    }

    fun removePaymentRequestsListener(listener: () -> Unit) {
        paymentRequestListeners.remove(listener)
    }

    fun addNewAdminPaymentAlertListener(listener: (PaymentRequestItem) -> Unit) {
        if (!newAdminPaymentAlertListeners.contains(listener)) newAdminPaymentAlertListeners.add(listener)
    }

    fun removeNewAdminPaymentAlertListener(listener: (PaymentRequestItem) -> Unit) {
        newAdminPaymentAlertListeners.remove(listener)
    }

    private fun notifyPaymentRequestsChanged() {
        mainHandler.post {
            for (l in paymentRequestListeners) {
                try { l.invoke() } catch (_: Throwable) {}
            }
        }
    }

    private fun notifyNewAdminPaymentAlert(req: PaymentRequestItem) {
        mainHandler.post {
            for (l in newAdminPaymentAlertListeners) {
                try { l.invoke(req) } catch (_: Throwable) {}
            }
        }
    }

    private fun rebuildMergedPaymentCache(app: Context, isAdminMode: Boolean) {
        val merged = LinkedHashMap<String, PaymentRequestItem>()
        for ((k, v) in legacyPayMap) merged[k] = v
        for ((k, v) in primaryPayMap) merged[k] = v // Primary takes precedence over legacy!
        val allSorted = merged.values.sortedByDescending { it.createdAt }

        val ledger = notifLedgerSp(app)
        if (isAdminMode) {
            cachedPaymentRequests.clear()
            cachedPaymentRequests.addAll(allSorted)
            notifyPaymentRequestsChanged()

            val seenSet = (ledger.getStringSet("admin_seen_pay_reqs", emptySet()) ?: emptySet()).toMutableSet()
            val legacySeen = sp(app).getStringSet("admin_seen_pay_reqs", null)
            var changed = false
            if (!legacySeen.isNullOrEmpty() && seenSet.addAll(legacySeen)) changed = true
            for (req in allSorted) {
                if (req.status == "pending" && seenSet.add(req.reqId)) {
                    changed = true
                    postAdminPaymentNotif(app, req)
                    notifyNewAdminPaymentAlert(req)
                }
            }
            if (changed) {
                val trimmedSeen = seenSet.toList().takeLast(120).toSet()
                ledger.edit().putStringSet("admin_seen_pay_reqs", trimmedSeen).commit()
            }
        } else {
            val myUid = NovaFriendZone.resolveMyUid(app)
            val myCode = NovaFriendZone.getMyFriendCode(app)
            val myReqs = allSorted.filter { it.uid == myUid || (myCode.length == 5 && it.friendCode == myCode) }
            cachedPaymentRequests.clear()
            cachedPaymentRequests.addAll(myReqs)
            notifyPaymentRequestsChanged()

            val notified = (ledger.getStringSet("user_notified_pay_states", emptySet()) ?: emptySet()).toMutableSet()
            val legacyNotified = sp(app).getStringSet("user_notified_pay_states", null)
            var changed = false
            if (!legacyNotified.isNullOrEmpty() && notified.addAll(legacyNotified)) changed = true
            for (r in myReqs) {
                if (r.status == "approved" || r.status == "declined") {
                    val k = "${r.reqId}:${r.status}"
                    if (r.userNotified) {
                        if (notified.add(k)) changed = true
                        continue
                    }
                    if (notified.add(k)) {
                        changed = true
                        postUserPaymentStatusNotif(app, r)
                        val keyToMark = r.dbKey.trim().ifBlank { r.reqId }
                        try { primaryPayRef().child(keyToMark).child("userNotified").setValue(true) } catch (_: Throwable) {}
                        try { legacyPayRef().child(keyToMark).child("userNotified").setValue(true) } catch (_: Throwable) {}
                        if (r.reqId.isNotBlank() && r.reqId != keyToMark) {
                            try { primaryPayRef().child(r.reqId).child("userNotified").setValue(true) } catch (_: Throwable) {}
                        }
                        if (r.status == "approved") syncFromCloud(app)
                    }
                }
            }
            if (changed) {
                val trimmedNotif = notified.toList().takeLast(120).toSet()
                ledger.edit().putStringSet("user_notified_pay_states", trimmedNotif).commit()
            }
        }
    }

    fun getCachedPaymentRequests(): List<PaymentRequestItem> =
        cachedPaymentRequests.sortedByDescending { it.createdAt }

    fun getPendingPaymentCountForAdmin(): Int =
        if (isAdminUser()) cachedPaymentRequests.count { it.status == "pending" } else 0

    fun planPriceInr(tier: String?): Int = when (normalizeTier(tier)) {
        TIER_LITE -> 49
        TIER_PLUS -> 99
        TIER_PRO -> 499
        TIER_ULTRA -> 9999
        else -> 0
    }

    fun planPriceLabel(tier: String?): String = when (normalizeTier(tier)) {
        TIER_LITE -> "₹49"
        TIER_PLUS -> "₹99"
        TIER_PRO -> "₹499"
        TIER_ULTRA -> "₹9,999"
        else -> "Free"
    }

    fun getCheckoutBaseUrl(ctx: Context): String {
        val saved = sp(ctx).getString("checkout_base_url", "")?.trim().orEmpty()
        return saved.ifBlank { cachedCheckoutUrl.ifBlank { DEFAULT_CHECKOUT_URL } }
    }

    fun setCheckoutBaseUrl(ctx: Context, url: String) {
        val clean = url.trim().ifBlank { DEFAULT_CHECKOUT_URL }
        cachedCheckoutUrl = clean
        sp(ctx).edit().putString("checkout_base_url", clean).apply()
        try {
            FirebaseDatabase.getInstance()
                .getReference("novapulse_music_premium_v2")
                .child("checkout_url")
                .setValue(clean)
        } catch (_: Throwable) {}
    }

    fun syncCheckoutUrlFromCloud(ctx: Context) {
        val app = ctx.applicationContext
        try {
            FirebaseDatabase.getInstance()
                .getReference("novapulse_music_premium_v2")
                .child("checkout_url")
                .get()
                .addOnSuccessListener { snap ->
                    val u = snap.getValue(String::class.java)?.trim().orEmpty()
                    if (u.startsWith("http")) {
                        cachedCheckoutUrl = u
                        sp(app).edit().putString("checkout_base_url", u).apply()
                    }
                }
        } catch (_: Throwable) {}
    }

    fun buildAutoFilledCheckoutUrl(ctx: Context, planTier: String): String {
        val base = getCheckoutBaseUrl(ctx)
        val cleanTier = normalizeTier(planTier).let { if (it == TIER_FREE) TIER_PRO else it }
        val uid5 = NovaFriendZone.getMyFriendCode(ctx)
        val appUid = NovaFriendZone.resolveMyUid(ctx)
        val user = NovaCloudHub.getCurrentUser()
        val name = try {
            WidgetRefreshHelper.resolveFullUserName(ctx, PrefsManager(ctx)).ifBlank { user?.displayName ?: "Student" }
        } catch (_: Throwable) {
            user?.displayName ?: "Student"
        }
        val email = user?.email.orEmpty()
        val sep = if (base.contains("?")) "&" else "?"
        fun enc(v: String): String = try { URLEncoder.encode(v, "UTF-8") } catch (_: Throwable) { v }
        return "${base}${sep}plan=${enc(cleanTier)}&uid=${enc(uid5)}&name=${enc(name)}&email=${enc(email)}&app_uid=${enc(appUid)}"
    }

    fun launchWebCheckout(activity: Activity, planTier: String) {
        val url = buildAutoFilledCheckoutUrl(activity, planTier)
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Throwable) {
            Toast.makeText(activity, "Could not open browser for checkout", Toast.LENGTH_LONG).show()
        }
    }

    // Proven Firebase RTDB path (under novapulse_music_premium_v2/payment_requests — ZERO permission issues!)
    private fun primaryPayRef() =
        FirebaseDatabase.getInstance().getReference("novapulse_music_premium_v2").child("payment_requests")

    private fun legacyPayRef() =
        FirebaseDatabase.getInstance().getReference("novapulse_payment_requests")

    private fun parsePayReqSnap(ch: DataSnapshot): PaymentRequestItem? {
        val snapKeyStr = ch.key.orEmpty().trim()
        val reqId = ch.child("reqId").getValue(String::class.java)?.trim().orEmpty().ifBlank { snapKeyStr }
        if (reqId.isBlank() && snapKeyStr.isBlank()) return null
        val planNorm = normalizeTier(ch.child("plan").getValue(String::class.java))
        val amt = (ch.child("amount").value as? Number)?.toInt() ?: planPriceInr(planNorm)
        val uidStr = ch.child("uid").getValue(String::class.java)?.trim().orEmpty()
        val codeStr = (ch.child("friendCode").getValue(String::class.java)
            ?: ch.child("uid5").getValue(String::class.java)
            ?: "").trim().filter { it.isDigit() }
        return PaymentRequestItem(
            reqId = reqId,
            uid = uidStr,
            friendCode = codeStr,
            name = ch.child("name").getValue(String::class.java)?.trim()?.ifBlank { "Student" } ?: "Student",
            email = ch.child("email").getValue(String::class.java)?.trim().orEmpty(),
            plan = planNorm,
            amount = amt,
            utr = ch.child("utr").getValue(String::class.java)?.trim().orEmpty(),
            upiUsed = ch.child("upiUsed").getValue(String::class.java)?.trim().orEmpty(),
            status = ch.child("status").getValue(String::class.java)?.trim()?.lowercase(Locale.ENGLISH)?.ifBlank { "pending" } ?: "pending",
            declineReason = ch.child("declineReason").getValue(String::class.java)?.trim().orEmpty(),
            createdAt = (ch.child("createdAt").value as? Number)?.toLong() ?: 0L,
            resolvedAt = (ch.child("resolvedAt").value as? Number)?.toLong() ?: 0L,
            dbKey = snapKeyStr.ifBlank { reqId },
            userNotified = (ch.child("userNotified").value as? Boolean) == true
        )
    }

    private fun ensurePaymentNotificationChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ADMIN_PAY) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ADMIN_PAY, "Admin Payment Approvals", NotificationManager.IMPORTANCE_HIGH).apply {
                        description = "Instant Approve/Decline notifications for user Premium payments"
                        enableLights(true)
                        lightColor = Color.parseColor("#FACC15")
                        enableVibration(true)
                    }
                )
            }
            if (nm.getNotificationChannel(CHANNEL_USER_PAY) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_USER_PAY, "Premium Activation Alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                        description = "Instant Approved or Declined notifications for your NovaMusic Premium plan"
                        enableLights(true)
                        lightColor = Color.parseColor("#1ED760")
                        enableVibration(true)
                    }
                )
            }
        } catch (_: Throwable) {}
    }

    private fun loadNotifLargeLogo(ctx: Context): Bitmap? = try {
        val d = ContextCompat.getDrawable(ctx, R.drawable.ic_app_logo)
        if (d != null) {
            val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            d.setBounds(0, 0, 128, 128)
            d.draw(c)
            bmp
        } else {
            BitmapFactory.decodeResource(ctx.resources, R.drawable.ic_app_logo)
        }
    } catch (_: Throwable) { null }

    private fun postAdminPaymentNotif(ctx: Context, req: PaymentRequestItem) {
        try {
            ensurePaymentNotificationChannels(ctx)
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val openIntent = Intent(ctx, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse("novapulse://admin_payments?req=${req.reqId}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pi = PendingIntent.getActivity(
                ctx, (req.reqId.hashCode() and 0x7FFF), openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val pName = getPlanDisplayName(req.plan)
            val builder = NotificationCompat.Builder(ctx, CHANNEL_ADMIN_PAY)
                .setSmallIcon(R.drawable.ic_clock)
                .setColor(Color.parseColor("#FACC15"))
                .setSubText("PAYMENT APPROVAL")
                .setContentTitle("Approve / Decline • ₹${req.amount} $pName")
                .setContentText("${req.name} (UID ${req.friendCode}) • UTR ${req.utr}")
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        "${req.name} (UID: ${req.friendCode}) paid ₹${req.amount} for $pName.\nUTR: ${req.utr}\nTap to Approve or Decline now."
                    )
                )
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi)
            loadNotifLargeLogo(ctx)?.let { builder.setLargeIcon(it) }
            nm.notify(88200 + (req.reqId.hashCode() and 0x0FFF), builder.build())
        } catch (_: Throwable) {}
    }

    private fun postUserPaymentStatusNotif(ctx: Context, req: PaymentRequestItem) {
        try {
            ensurePaymentNotificationChannels(ctx)
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val openIntent = Intent(ctx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pi = PendingIntent.getActivity(
                ctx, (req.reqId.hashCode() and 0x7FFF) + 9, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val pName = getPlanDisplayName(req.plan)
            val ok = req.status == "approved"
            val title = if (ok) "Payment Approved • $pName Live!" else "Payment Declined • $pName"
            val body = if (ok) {
                "Your $pName Lifetime plan is active for UID ${req.friendCode}! Open NovaMusic to unbox your Golden Lifafa."
            } else {
                "UTR ${req.utr} declined: ${req.declineReason.ifBlank { "Please verify UTR or contact Admin." }}"
            }
            val builder = NotificationCompat.Builder(ctx, CHANNEL_USER_PAY)
                .setSmallIcon(R.drawable.ic_clock)
                .setColor(Color.parseColor(if (ok) "#1ED760" else "#EF4444"))
                .setSubText(if (ok) "APPROVED" else "DECLINED")
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi)
            loadNotifLargeLogo(ctx)?.let { builder.setLargeIcon(it) }
            nm.notify(89200 + (req.reqId.hashCode() and 0x0FFF), builder.build())
        } catch (_: Throwable) {}
    }

    fun submitPaymentRequest(
        ctx: Context,
        planTier: String,
        utrRaw: String,
        upiUsed: String = "",
        explicitCode5: String = "",
        explicitName: String = "",
        onDone: (Boolean, String) -> Unit
    ) {
        val cleanTier = normalizeTier(planTier)
        if (cleanTier == TIER_FREE) {
            onDone(false, "Choose a valid Premium plan")
            return
        }
        val cleanUtr = utrRaw.filter { it.isDigit() }
        if (cleanUtr.length < 8) {
            onDone(false, "Enter a valid 12-digit UTR / Reference number")
            return
        }
        val app = ctx.applicationContext
        val myUid = NovaFriendZone.resolveMyUid(app)
        val myCode = explicitCode5.filter { it.isDigit() }.takeIf { it.length == 5 } ?: NovaFriendZone.getMyFriendCode(app)
        val user = NovaCloudHub.getCurrentUser()
        val dispName = explicitName.trim().ifBlank {
            try { WidgetRefreshHelper.resolveFullUserName(app, PrefsManager(app)) } catch (_: Throwable) { user?.displayName ?: "Student" }
        }
        val email = user?.email.orEmpty()
        val now = System.currentTimeMillis()
        val reqId = "pay_${myCode}_${now}"
        val amount = planPriceInr(cleanTier)

        val payload = hashMapOf<String, Any>(
            "reqId" to reqId,
            "uid" to myUid,
            "friendCode" to myCode,
            "name" to dispName,
            "email" to email,
            "plan" to cleanTier,
            "amount" to amount,
            "utr" to cleanUtr,
            "upiUsed" to upiUsed.trim().ifBlank { "Gateway Server" },
            "status" to "pending",
            "declineReason" to "",
            "createdAt" to now,
            "resolvedAt" to 0L
        )

        try {
            primaryPayRef().child(reqId).setValue(payload)
                .addOnSuccessListener {
                    // Add immediately to local cache so user sees it right away inside Notifications -> Payments!
                    val localItem = PaymentRequestItem(
                        reqId, myUid, myCode, dispName, email, cleanTier, amount, cleanUtr,
                        upiUsed.trim().ifBlank { "Gateway Server" }, "pending", "", now, 0L
                    )
                    primaryPayMap[reqId] = localItem
                    rebuildMergedPaymentCache(app, isAdminUser())
                    mainHandler.post {
                        onDone(true, "Payment sent to Admin! You will get an instant Approve/Decline notification.")
                    }
                }
                .addOnFailureListener { err ->
                    // Fallback write to legacy node if primary ever rejected
                    try {
                        legacyPayRef().child(reqId).setValue(payload)
                            .addOnSuccessListener {
                                mainHandler.post {
                                    onDone(true, "Payment sent to Admin! You will get an instant Approve/Decline notification.")
                                }
                            }
                            .addOnFailureListener { err2 ->
                                mainHandler.post {
                                    onDone(false, "Firebase write failed: ${err2.localizedMessage ?: err.localizedMessage ?: "Check internet"}")
                                }
                            }
                    } catch (_: Throwable) {
                        mainHandler.post {
                            onDone(false, "Could not send payment: ${err.localizedMessage ?: "Network error"}")
                        }
                    }
                }
        } catch (t: Throwable) {
            mainHandler.post { onDone(false, "Network unavailable: ${t.message}") }
        }
    }

    /**
     * One-shot force refresh (called on Inbox open, Payment Approvals open, & onResume)
     * so Admin NEVER misses a request even after sleep/network switch!
     */
    fun refreshPaymentsNow(ctx: Context, onDone: (() -> Unit)? = null) {
        val app = ctx.applicationContext
        val adminMode = isAdminUser()
        try {
            primaryPayRef().get().addOnCompleteListener { t1 ->
                if (t1.isSuccessful) {
                    val snap = t1.result
                    primaryPayMap.clear()
                    snap?.children?.forEach { ch -> parsePayReqSnap(ch)?.let { primaryPayMap[it.reqId] = it } }
                }
                legacyPayRef().get().addOnCompleteListener { t2 ->
                    if (t2.isSuccessful) {
                        val snap2 = t2.result
                        legacyPayMap.clear()
                        snap2?.children?.forEach { ch -> parsePayReqSnap(ch)?.let { legacyPayMap[it.reqId] = it } }
                    }
                    rebuildMergedPaymentCache(app, adminMode)
                    onDone?.invoke()
                }
            }
        } catch (_: Throwable) {
            onDone?.invoke()
        }
    }

    /**
     * Background BroadcastReceiver check (runs via CloudNotifSyncReceiver even when Admin's app is CLOSED!)
     */
    fun checkPendingPaymentsOnceForBackground(appCtx: Context, onDone: () -> Unit = {}) {
        if (!isAdminUser()) {
            onDone()
            return
        }
        refreshPaymentsNow(appCtx) { onDone() }
    }

    fun startPaymentWatchers(ctx: Context) {
        val app = ctx.applicationContext
        syncCheckoutUrlFromCloud(app)
        ensurePaymentNotificationChannels(app)
        val adminNow = isAdminUser()

        if (adminNow) {
            if (adminPaymentWatcherAttached) return
            adminPaymentWatcherAttached = true
            try {
                primaryPayRef().addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        ioExec.execute {
                            primaryPayMap.clear()
                            for (ch in snapshot.children) {
                                parsePayReqSnap(ch)?.let { primaryPayMap[it.reqId] = it }
                            }
                            rebuildMergedPaymentCache(app, true)
                        }
                    }
                    override fun onCancelled(error: DatabaseError) {}
                })
                legacyPayRef().addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        ioExec.execute {
                            legacyPayMap.clear()
                            for (ch in snapshot.children) {
                                parsePayReqSnap(ch)?.let { legacyPayMap[it.reqId] = it }
                            }
                            rebuildMergedPaymentCache(app, true)
                        }
                    }
                    override fun onCancelled(error: DatabaseError) {}
                })
            } catch (_: Throwable) {
                adminPaymentWatcherAttached = false
            }
        } else {
            val myUid = NovaFriendZone.resolveMyUid(app)
            if (myUid == userPaymentWatcherUid) return
            userPaymentWatcherUid = myUid
            try {
                primaryPayRef().addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        ioExec.execute {
                            primaryPayMap.clear()
                            for (ch in snapshot.children) {
                                parsePayReqSnap(ch)?.let { primaryPayMap[it.reqId] = it }
                            }
                            rebuildMergedPaymentCache(app, isAdminUser())
                        }
                    }
                    override fun onCancelled(error: DatabaseError) {}
                })
            } catch (_: Throwable) {}
        }
    }

    fun approvePaymentRequest(ctx: Context, req: PaymentRequestItem, onDone: (Boolean, String) -> Unit) {
        if (!isAdminUser()) {
            onDone(false, "Admin permission required")
            return
        }
        val appCtx = ctx.applicationContext
        val actualKey = req.dbKey.trim().ifBlank { req.reqId }
        val now = System.currentTimeMillis()
        val upd = mapOf<String, Any>(
            "status" to "approved",
            "resolvedAt" to now,
            "approvedBy" to (NovaCloudHub.getCurrentUser()?.email ?: "admin")
        )

        adminGrantPlanToUser(
            ctx = appCtx,
            targetUid = req.uid,
            targetCode = req.friendCode,
            targetName = req.name,
            planTier = req.plan,
            customSpecialTag = "",
            giftNote = "Payment Approved (UTR ${req.utr})! Welcome to ${getPlanDisplayName(req.plan)} Lifetime!"
        ) { ok, grantMsg ->
            if (!ok) {
                mainHandler.post { onDone(false, grantMsg) }
                return@adminGrantPlanToUser
            }
            val inPrimary = primaryPayMap.containsKey(req.reqId) || primaryPayMap.values.any { it.dbKey == actualKey }
            val inLegacy = legacyPayMap.containsKey(req.reqId) || legacyPayMap.values.any { it.dbKey == actualKey }

            val targetRef = if (inLegacy && !inPrimary) legacyPayRef().child(actualKey) else primaryPayRef().child(actualKey)
            targetRef.updateChildren(upd)
                .addOnSuccessListener {
                    if (inLegacy && inPrimary) {
                        try { legacyPayRef().child(actualKey).updateChildren(upd) } catch (_: Throwable) {}
                    }
                    if (actualKey != req.reqId && req.reqId.isNotBlank()) {
                        try { primaryPayRef().child(req.reqId).updateChildren(upd) } catch (_: Throwable) {}
                    }
                    val resolvedItem = req.copy(status = "approved", resolvedAt = now)
                    primaryPayMap[req.reqId] = resolvedItem
                    if (legacyPayMap.containsKey(req.reqId)) legacyPayMap[req.reqId] = resolvedItem
                    rebuildMergedPaymentCache(appCtx, true)
                    mainHandler.post { onDone(true, "Approved! ${getPlanDisplayName(req.plan)} + Lifafa sent to ${req.name} (UID ${req.friendCode})") }
                }
                .addOnFailureListener { err ->
                    // Even if status write needed legacy fallback, try legacy directly
                    try {
                        legacyPayRef().child(actualKey).updateChildren(upd)
                            .addOnSuccessListener {
                                val resolvedItem = req.copy(status = "approved", resolvedAt = now)
                                legacyPayMap[req.reqId] = resolvedItem
                                rebuildMergedPaymentCache(appCtx, true)
                                mainHandler.post { onDone(true, "Approved! ${getPlanDisplayName(req.plan)} granted to ${req.name}") }
                            }
                            .addOnFailureListener { err2 ->
                                mainHandler.post { onDone(false, "Plan granted, status update failed: ${err2.localizedMessage ?: err.localizedMessage}") }
                            }
                    } catch (_: Throwable) {
                        mainHandler.post { onDone(false, "Status update failed: ${err.localizedMessage ?: "Check Firebase rules"}") }
                    }
                }
        }
    }

    fun declinePaymentRequest(ctx: Context, req: PaymentRequestItem, reason: String, onDone: (Boolean, String) -> Unit) {
        if (!isAdminUser()) {
            onDone(false, "Admin permission required")
            return
        }
        val appCtx = ctx.applicationContext
        val actualKey = req.dbKey.trim().ifBlank { req.reqId }
        val cleanReason = reason.trim().ifBlank { "UTR could not be verified — please check and resubmit." }
        val now = System.currentTimeMillis()
        val upd = mapOf<String, Any>("status" to "declined", "declineReason" to cleanReason, "resolvedAt" to now)
        val inPrimary = primaryPayMap.containsKey(req.reqId) || primaryPayMap.values.any { it.dbKey == actualKey }
        val inLegacy = legacyPayMap.containsKey(req.reqId) || legacyPayMap.values.any { it.dbKey == actualKey }
        val targetRef = if (inLegacy && !inPrimary) legacyPayRef().child(actualKey) else primaryPayRef().child(actualKey)
        try {
            targetRef.updateChildren(upd)
                .addOnSuccessListener {
                    if (inLegacy && inPrimary) {
                        try { legacyPayRef().child(actualKey).updateChildren(upd) } catch (_: Throwable) {}
                    }
                    val resolvedItem = req.copy(status = "declined", declineReason = cleanReason, resolvedAt = now)
                    primaryPayMap[req.reqId] = resolvedItem
                    if (legacyPayMap.containsKey(req.reqId)) legacyPayMap[req.reqId] = resolvedItem
                    rebuildMergedPaymentCache(appCtx, true)
                    mainHandler.post { onDone(true, "Declined payment request for UID ${req.friendCode}") }
                }
                .addOnFailureListener { e ->
                    mainHandler.post { onDone(false, "Failed: ${e.localizedMessage ?: "Network error"}") }
                }
        } catch (t: Throwable) {
            mainHandler.post { onDone(false, "Network error: ${t.message}") }
        }
    }

    fun showInAppUtrSubmitDialog(activity: Activity, planTier: String) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val cleanTier = normalizeTier(planTier).let { if (it == TIER_FREE) TIER_PRO else it }
        val myCode = NovaFriendZone.getMyFriendCode(activity)
        val pName = getPlanDisplayName(cleanTier)
        val priceLbl = planPriceLabel(cleanTier)

        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(6))
        }
        box.addView(TextView(activity).apply {
            text = "Plan: $pName ($priceLbl Lifetime)\nAuto-Fetched UID: $myCode"
            textSize = 12.5f; setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, dp(10))
        })
        val etUtr = EditText(activity).apply {
            hint = "Enter 12-digit UPI UTR / Ref Number"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
        }
        box.addView(etUtr)
        AlertDialog.Builder(activity)
            .setTitle("Submit Payment UTR")
            .setView(box)
            .setPositiveButton("Send to Admin") { _, _ ->
                submitPaymentRequest(activity, cleanTier, etUtr.text.toString()) { _, msg ->
                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ================= ADMIN: GRANT LIFETIME PLAN & MERGE GIFT STATUS =================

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
        startAdminReceiptWatcher(ctx)
        val cleanTier = normalizeTier(planTier)
        val cleanCode = targetCode.filter { it.isDigit() }
        val cleanTag = customSpecialTag.trim().uppercase(Locale.ENGLISH).take(22)

        val appCtx = ctx.applicationContext
        ioExec.execute {
            try {
                val db = FirebaseDatabase.getInstance()
                val root = db.getReference("novapulse_music_premium_v2")
                val friendsRoot = db.getReference("novapulse_friends_v1")

                fun writeGrant(resolvedUid: String, resolvedCode: String) {
                    val nowTs = System.currentTimeMillis()
                    val senderName = try {
                        WidgetRefreshHelper.resolveFullUserName(appCtx, PrefsManager(appCtx)).takeIf { it.isNotBlank() }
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
                        put("giftOpenedId", 0L)
                        put("giftClaimedId", 0L)
                        put("giftClaimedAt", 0L)
                        put("giftStatus", if (cleanTier == TIER_FREE) "" else "sent")
                        put("giftFrom", senderName)
                        put("lifetime", true)
                        put("grantedAt", nowTs)
                        put("grantedBy", NovaCloudHub.getCurrentUser()?.email ?: "admin")
                    }

                    val primaryWriteRef = when {
                        resolvedCode.length == 5 -> root.child("by_code").child(resolvedCode)
                        resolvedUid.isNotBlank() -> root.child("by_uid").child(resolvedUid)
                        else -> {
                            mainHandler.post { onDone(false, "Missing valid UID or 5-digit code") }
                            return
                        }
                    }

                    primaryWriteRef.setValue(payload)
                        .addOnSuccessListener {
                            if (resolvedUid.isNotBlank()) {
                                root.child("by_uid").child(resolvedUid).setValue(payload)
                                val profRef = friendsRoot.child("users").child(resolvedUid).child("profile")
                                profRef.child("planTier").setValue(cleanTier)
                                if (cleanTag.isNotBlank()) profRef.child("specialTag").setValue(cleanTag)
                            }
                            if (cleanTier != TIER_FREE) {
                                root.child("gift_receipts").child(nowTs.toString()).setValue(
                                    hashMapOf<String, Any>(
                                        "giftId" to nowTs,
                                        "uid" to resolvedUid,
                                        "friendCode" to resolvedCode,
                                        "recipientName" to targetName.ifBlank { "Listener #$resolvedCode" },
                                        "plan" to cleanTier,
                                        "status" to "sent",
                                        "sentAt" to nowTs
                                    )
                                )
                            }
                            val myUid = NovaFriendZone.resolveMyUid(appCtx)
                            val myCode = NovaFriendZone.getMyFriendCode(appCtx)
                            if (resolvedUid == myUid || (resolvedCode.isNotBlank() && resolvedCode == myCode)) {
                                applySyncedPlanFromMap(appCtx, payload)
                            }
                            val planLbl = getPlanDisplayName(cleanTier)
                            val dispTarget = if (targetName.isNotBlank()) "$targetName (UID: $resolvedCode)" else "UID: $resolvedCode"
                            mainHandler.post { onDone(true, "Granted $planLbl (Lifetime) + Lifafa sent to $dispTarget!") }
                        }
                        .addOnFailureListener { err ->
                            mainHandler.post { onDone(false, "Firebase write failed: ${err.localizedMessage ?: "Check internet"}") }
                        }
                }

                if (targetUid.isNotBlank() && targetUid != "web_guest") {
                    writeGrant(targetUid, cleanCode)
                } else if (cleanCode.length == 5) {
                    friendsRoot.child("codes").child(cleanCode).get()
                        .addOnSuccessListener { snap ->
                            val resolvedUid = snap.getValue(String::class.java)?.trim().orEmpty()
                            writeGrant(resolvedUid, cleanCode)
                        }
                        .addOnFailureListener {
                            writeGrant("", cleanCode)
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
        val db = try { FirebaseDatabase.getInstance() } catch (_: Throwable) {
            mainHandler.post { onResult(emptyList()) }
            return
        }
        val userMap = LinkedHashMap<String, AdminUserItem>()
        val mergeLock = Any()
        val remaining = AtomicInteger(3)
        var deliveredFinal = false

        fun snapshotSorted(): List<AdminUserItem> = synchronized(mergeLock) {
            userMap.values.sortedWith(
                compareByDescending<AdminUserItem> { tierRank(it.currentPlan) }
                    .thenBy { it.name.lowercase(Locale.ENGLISH) }
            )
        }

        fun onNodeDone() {
            val left = remaining.decrementAndGet()
            val curList = snapshotSorted()
            if (left <= 0) {
                deliveredFinal = true
                mainHandler.post { onResult(curList) }
            } else if (curList.isNotEmpty()) {
                // Progressive UI render so Admin sees users IMMEDIATELY even if one node is slow!
                mainHandler.post { onResult(curList) }
            }
        }

        // Safety timeout: never leave Give Premium stuck blank if Firebase is slow/offline
        mainHandler.postDelayed({
            if (!deliveredFinal) {
                deliveredFinal = true
                onResult(snapshotSorted())
            }
        }, 7000L)

        // Source 1: Friend Zone profiles (novapulse_friends_v1/users)
        val friendsUsersRef = db.getReference("novapulse_friends_v1").child("users")
        fun parseFriendsSnap(snap: DataSnapshot?) {
            if (snap == null) return
            synchronized(mergeLock) {
                for (ch in snap.children) {
                    val uid = ch.key.orEmpty().trim()
                    if (uid.isBlank()) continue
                    val p = ch.child("profile")
                    val code = p.child("friendCode").value?.toString().orEmpty().trim()
                    val name = p.child("name").value?.toString()?.trim()?.ifBlank { "Listener" } ?: "Listener"
                    val tier = normalizeTier(p.child("planTier").value?.toString())
                    val tag = p.child("specialTag").value?.toString().orEmpty().trim()
                    val existing = userMap[uid]
                    if (existing == null) {
                        userMap[uid] = AdminUserItem(uid, code, name, tier, tag)
                    } else {
                        userMap[uid] = existing.copy(
                            friendCode = existing.friendCode.ifBlank { code },
                            name = if (existing.name.isBlank() || existing.name == "Listener") name else existing.name,
                            specialTag = existing.specialTag.ifBlank { tag }
                        )
                    }
                }
            }
        }
        friendsUsersRef.get().addOnCompleteListener { t ->
            if (t.isSuccessful && t.result != null) {
                parseFriendsSnap(t.result)
                onNodeDone()
            } else {
                friendsUsersRef.addListenerForSingleValueEvent(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) { parseFriendsSnap(snapshot); onNodeDone() }
                    override fun onCancelled(error: DatabaseError) { onNodeDone() }
                })
            }
        }

        // Source 2: Premium records (novapulse_music_premium_v2/by_uid) — authoritative plan & Lifafa status
        val premByUidRef = db.getReference("novapulse_music_premium_v2").child("by_uid")
        fun parsePremSnap(snap: DataSnapshot?) {
            if (snap == null) return
            synchronized(mergeLock) {
                for (ch in snap.children) {
                    val uid = ch.key.orEmpty().trim()
                    if (uid.isBlank()) continue
                    val existing = userMap[uid]
                    val gId = (ch.child("giftId").value as? Number)?.toLong()
                        ?: (ch.child("grantedAt").value as? Number)?.toLong() ?: 0L
                    val gOpen = (ch.child("giftOpenedId").value as? Number)?.toLong() ?: 0L
                    val gClaim = (ch.child("giftClaimedId").value as? Number)?.toLong() ?: 0L
                    val gClaimAt = (ch.child("giftClaimedAt").value as? Number)?.toLong() ?: 0L
                    val gStatus = ch.child("giftStatus").value?.toString().orEmpty()
                    val pTier = normalizeTier(ch.child("plan").value?.toString() ?: existing?.currentPlan)
                    val pTag = ch.child("specialTag").value?.toString()?.trim()?.ifBlank { existing?.specialTag.orEmpty() }
                        ?: existing?.specialTag.orEmpty()
                    val code = ch.child("friendCode").value?.toString().orEmpty().trim()
                    val name = ch.child("name").value?.toString()?.trim().orEmpty()
                    userMap[uid] = (existing ?: AdminUserItem(uid, code, name.ifBlank { "Listener" }, pTier, pTag)).copy(
                        friendCode = (existing?.friendCode.orEmpty()).ifBlank { code },
                        name = if (!existing?.name.isNullOrBlank() && existing?.name != "Listener") existing!!.name else name.ifBlank { "Listener" },
                        currentPlan = pTier,
                        specialTag = pTag,
                        giftId = gId,
                        giftOpenedId = gOpen,
                        giftClaimedId = gClaim,
                        giftClaimedAt = gClaimAt,
                        giftStatus = gStatus
                    )
                }
            }
        }
        premByUidRef.get().addOnCompleteListener { t ->
            if (t.isSuccessful && t.result != null) {
                parsePremSnap(t.result)
                onNodeDone()
            } else {
                premByUidRef.addListenerForSingleValueEvent(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) { parsePremSnap(snapshot); onNodeDone() }
                    override fun onCancelled(error: DatabaseError) { onNodeDone() }
                })
            }
        }

        // Source 3: Registered app users node (users) — ensures even users who haven't opened Friend Zone appear!
        val globalUsersRef = db.getReference("users")
        fun parseGlobalUsersSnap(snap: DataSnapshot?) {
            if (snap == null) return
            synchronized(mergeLock) {
                for (ch in snap.children) {
                    val rawKey = ch.key.orEmpty().trim()
                    val email = ch.child("email").value?.toString()?.trim()?.lowercase(Locale.ENGLISH).orEmpty()
                    val uid = if (email.isNotBlank()) email.replace(Regex("[^A-Za-z0-9_-]"), "_").take(48) else rawKey
                    if (uid.isBlank()) continue
                    val name = ch.child("name").value?.toString()?.trim()?.takeIf { it.isNotBlank() }
                        ?: ch.child("displayName").value?.toString()?.trim()?.takeIf { it.isNotBlank() }
                        ?: email.substringBefore("@").ifBlank { "User" }
                    val code = ch.child("friendCode").value?.toString().orEmpty().trim()
                    val existing = userMap[uid]
                    if (existing == null) {
                        userMap[uid] = AdminUserItem(uid, code, name, TIER_FREE, "")
                    } else {
                        userMap[uid] = existing.copy(
                            friendCode = existing.friendCode.ifBlank { code },
                            name = if (existing.name.isBlank() || existing.name == "Listener") name else existing.name
                        )
                    }
                }
            }
        }
        globalUsersRef.get().addOnCompleteListener { t ->
            if (t.isSuccessful && t.result != null) {
                parseGlobalUsersSnap(t.result)
                onNodeDone()
            } else {
                globalUsersRef.addListenerForSingleValueEvent(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) { parseGlobalUsersSnap(snapshot); onNodeDone() }
                    override fun onCancelled(error: DatabaseError) { onNodeDone() }
                })
            }
        }
    }

    // ================= CLEAN UPGRADE PROMPT & PLANS SHEET =================

    fun showUpgradePromptDialog(
        activity: Activity,
        featureTitle: String,
        reason: String,
        recommendedTier: String = TIER_LITE,
        onViewPlans: () -> Unit
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val normTier = normalizeTier(recommendedTier).let { if (it == TIER_FREE) TIER_PLUS else it }
        val planSpec = ALL_MUSIC_PLANS.firstOrNull { it.id == normTier } ?: ALL_MUSIC_PLANS[1]
        val acc = getPlanAccentColor(normTier)
        val priceTag = planPriceLabel(normTier)

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val sheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FC151B28"), Color.parseColor("#FE090B12"))
            ).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.argb(135, Color.red(acc), Color.green(acc), Color.blue(acc)))
            }
            setPadding(dp(20), dp(12), dp(20), dp(24))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        sheet.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(16) }
            background = GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(Color.parseColor("#55FFFFFF")) }
        })

        val badgeRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        val sealBox = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) }
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.argb(38, Color.red(acc), Color.green(acc), Color.blue(acc)))
                setStroke(dp(1), Color.argb(120, Color.red(acc), Color.green(acc), Color.blue(acc)))
            }
            createVerifiedBadgeDrawable(normTier)?.let { dr ->
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)
                    setImageDrawable(dr)
                })
            }
        }
        val headCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        headCol.addView(TextView(activity).apply {
            text = "${planSpec.name.uppercase(Locale.ENGLISH)}  •  $priceTag LIFETIME"
            setTextColor(acc); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
        })
        headCol.addView(TextView(activity).apply {
            text = featureTitle
            setTextColor(Color.WHITE); textSize = 20f; setTypeface(null, Typeface.BOLD); setPadding(0, dp(2), 0, 0)
        })
        badgeRow.addView(sealBox); badgeRow.addView(headCol)
        sheet.addView(badgeRow)

        sheet.addView(TextView(activity).apply {
            text = reason
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 13.2f
            setLineSpacing(dp(3).toFloat(), 1.15f); setPadding(0, 0, 0, dp(14))
        })

        val hlBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(Color.parseColor("#14FFFFFF")); setStroke(dp(1), Color.parseColor("#22FFFFFF")) }
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(16) }
        }
        for (h in planSpec.features.take(4)) {
            val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(3), 0, dp(3)) }
            row.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).apply { marginEnd = dp(9) }
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(acc) }
            })
            row.addView(TextView(activity).apply { text = h; setTextColor(Color.WHITE); textSize = 12f })
            hlBox.addView(row)
        }
        sheet.addView(hlBox)

        val btnRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val btnLater = TextView(activity).apply {
            text = "Not Now"; setTextColor(Color.parseColor("#9DA3B4")); textSize = 13f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(Color.parseColor("#1DFFFFFF")); setStroke(dp(1), Color.parseColor("#24FFFFFF")) }
            setPadding(dp(14), dp(13), dp(14), dp(13))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f).apply { marginEnd = dp(10) }
            setOnClickListener { dlg.dismiss() }
        }
        val curRankForPrompt = tierRank(getMusicPlan(activity))
        val btnUpgrade = TextView(activity).apply {
            text = when {
                curRankForPrompt >= tierRank(TIER_ULTRA) -> "View Active Plan"
                curRankForPrompt > 0 -> "Upgrade to ${planSpec.name} ($priceTag)"
                else -> "Buy ${planSpec.name} ($priceTag)"
            }
            setTextColor(Color.parseColor("#080A10")); textSize = 13.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(acc, Color.WHITE)).apply { cornerRadius = dp(16).toFloat() }
            setPadding(dp(14), dp(13), dp(14), dp(13))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.45f)
            setOnClickListener { dlg.dismiss(); onViewPlans() }
        }
        applySpring(btnLater, 0.94f); applySpring(btnUpgrade, 0.94f)
        btnRow.addView(btnLater); btnRow.addView(btnUpgrade)
        sheet.addView(btnRow)

        dlg.setContentView(sheet)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.72f)
        }
        dlg.show()
        sheet.translationY = dp(220).toFloat()
        sheet.animate().translationY(0f).setDuration(210L).setInterpolator(DecelerateInterpolator()).start()
    }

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

        sheet.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12) }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#55FFFFFF")) }
        })

        val topBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        val titleCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        titleCol.addView(TextView(activity).apply { text = "NovaMusic Plans"; setTextColor(Color.WHITE); textSize = 20.5f; setTypeface(null, Typeface.BOLD) })
        titleCol.addView(TextView(activity).apply { text = "Lifetime Music & Social Tiers  •  All Widgets 100% Free"; setTextColor(Color.parseColor("#9DA3B4")); textSize = 11f })
        val btnClose = TextView(activity).apply {
            text = "✕"; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22FFFFFF")); setStroke(dp(1), Color.parseColor("#33FFFFFF")) }
            setOnClickListener { dlg.dismiss() }
        }
        topBar.addView(titleCol); topBar.addView(btnClose)
        sheet.addView(topBar)

        val scroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
        }
        val body = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(10)) }

        val hero = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.argb(56, Color.red(curAccent), Color.green(curAccent), Color.blue(curAccent)), Color.parseColor("#161923"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.argb(135, Color.red(curAccent), Color.green(curAccent), Color.blue(curAccent)))
            }
            setPadding(dp(15), dp(14), dp(15), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
        }
        val hRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val hLeft = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        hLeft.addView(TextView(activity).apply { text = "YOUR ACTIVE MEMBERSHIP"; setTextColor(Color.parseColor("#9DA3B4")); textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.14f })
        hLeft.addView(TextView(activity).apply {
            text = getPlanDisplayName(curPlan) + if (curPlan != TIER_FREE) " • Lifetime" else ""
            setTextColor(Color.WHITE); textSize = 18.5f; setTypeface(null, Typeface.BOLD); setPadding(0, dp(3), 0, 0)
        })
        hRow.addView(hLeft)
        hRow.addView(TextView(activity).apply {
            text = getPlanBadgeText(curPlan); setTextColor(Color.parseColor("#0B0C10")); textSize = 9.5f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(curAccent) }
            setPadding(dp(9), dp(4), dp(9), dp(4))
        })
        hero.addView(hRow)

        fun makeHeroStat(lbl: String, valTxt: String, accent: Int): LinearLayout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#880B0D13")); setStroke(dp(1), Color.parseColor("#1FFFFFFF")) }
            setPadding(dp(11), dp(8), dp(11), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(activity).apply { text = lbl; setTextColor(Color.parseColor("#9DA3B4")); textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f })
            addView(TextView(activity).apply { text = valTxt; setTextColor(accent); textSize = 12f; setTypeface(null, Typeface.BOLD); setPadding(0, dp(2), 0, 0); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        }
        val statRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(11) }
        }
        statRow.addView(makeHeroStat("AUDIO STREAM", getAudioQualityShortTag(activity), Color.WHITE).apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8) })
        statRow.addView(makeHeroStat("OFFLINE QUOTA", getWeeklyDownloadStatusText(activity).removePrefix("Downloads: "), curAccent))
        hero.addView(statRow)

        val metaFooter = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
        }
        metaFooter.addView(TextView(activity).apply {
            val tagTxt = if (canUseSpecialTags(activity)) "  •  Tag: ${getUserSpecialTag(activity)}" else ""
            text = "UID: $myCode$tagTxt"; setTextColor(Color.parseColor("#CBD5E1")); textSize = 11f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        if (canUseSpecialTags(activity)) {
            metaFooter.addView(TextView(activity).apply {
                text = "Change Tag"; setTextColor(Color.WHITE); textSize = 10.5f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(Color.parseColor("#26FFFFFF")); setStroke(dp(1), Color.parseColor("#38FFFFFF")) }
                setPadding(dp(10), dp(5), dp(10), dp(5))
                setOnClickListener { openSpecialTagPickerDialog(activity) { onUpdated(); dlg.dismiss() } }
            })
        }
        hero.addView(metaFooter)
        body.addView(hero)

        body.addView(TextView(activity).apply {
            text = "EXPLORE LIFETIME PLANS"; setTextColor(Color.parseColor("#9DA3B4")); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.14f
            setPadding(dp(2), 0, 0, dp(8))
        })

        var focusedPlanId = if (curPlan != TIER_FREE) curPlan else TIER_PRO
        val tabsRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply { cornerRadius = dp(15).toFloat(); setColor(Color.parseColor("#161923")); setStroke(dp(1), Color.parseColor("#1FFFFFFF")) }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        val tabViews = LinkedHashMap<String, TextView>()
        val showcaseHost = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
        }

        val curPlanRank = tierRank(curPlan)
        val isMaxPlanActive = curPlanRank >= tierRank(TIER_ULTRA)
        val nextUpgradeTierId: String? = ALL_MUSIC_PLANS.firstOrNull { tierRank(it.id) > curPlanRank }?.id

        fun renderFocusedPlanCard() {
            val plan = ALL_MUSIC_PLANS.firstOrNull { it.id == focusedPlanId } ?: ALL_MUSIC_PLANS.first()
            val accent = Color.parseColor(plan.accentHex)
            val focusedRank = tierRank(plan.id)
            val isCurrent = curPlan == plan.id
            val isIncludedLower = curPlanRank > focusedRank
            for ((pid, tv) in tabViews) {
                val sel = pid == focusedPlanId
                tv.setTextColor(if (sel) Color.parseColor("#0B0C10") else Color.parseColor("#CBD5E1"))
                tv.background = if (sel) GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(getPlanAccentColor(pid)) } else null
            }
            showcaseHost.removeAllViews()
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor(plan.bgStartHex), Color.parseColor(plan.bgEndHex))).apply {
                    cornerRadius = dp(20).toFloat()
                    setStroke(dp(if (isCurrent) 2 else 1), if (isCurrent) accent else Color.argb(115, Color.red(accent), Color.green(accent), Color.blue(accent)))
                }
                setPadding(dp(16), dp(15), dp(16), dp(15))
            }
            val cTop = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            cTop.addView(TextView(activity).apply { text = plan.name; setTextColor(Color.WHITE); textSize = 19.5f; setTypeface(null, Typeface.BOLD); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
            val cardBadgeText = when {
                isCurrent -> "ACTIVE PLAN"
                isIncludedLower -> "INCLUDED"
                curPlanRank > 0 -> "UPGRADE"
                else -> "LIFETIME"
            }
            cTop.addView(TextView(activity).apply {
                text = cardBadgeText; setTextColor(Color.parseColor("#0B0C10")); textSize = 9.5f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(accent) }; setPadding(dp(9), dp(4), dp(9), dp(4))
            })
            card.addView(cTop)
            card.addView(TextView(activity).apply { text = plan.tagline; setTextColor(Color.parseColor("#CBD5E1")); textSize = 12f; setPadding(0, dp(4), 0, dp(12)) })
            val sGrid = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) } }
            val dlLabel = if (plan.weeklyDownloads == Int.MAX_VALUE) "Unlimited" else "${plan.weeklyDownloads} / Week"
            sGrid.addView(makeHeroStat("AUDIO QUALITY", plan.audioLabel, accent).apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8) })
            sGrid.addView(makeHeroStat("DEVICE DOWNLOADS", dlLabel, Color.WHITE))
            card.addView(sGrid)
            for (feat in plan.features) {
                val fRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP; setPadding(0, dp(3), 0, dp(3)) }
                fRow.addView(TextView(activity).apply { text = "✓"; setTextColor(accent); textSize = 12f; setTypeface(null, Typeface.BOLD); setPadding(0, 0, dp(8), 0) })
                fRow.addView(TextView(activity).apply { text = feat; setTextColor(Color.parseColor("#F1F5F9")); textSize = 12.2f; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                card.addView(fRow)
            }
            showcaseHost.addView(card)
        }

        for (plan in ALL_MUSIC_PLANS) {
            val tab = TextView(activity).apply {
                text = plan.name.removePrefix("Nova "); textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(6), dp(9), dp(6), dp(9)); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { focusedPlanId = plan.id; renderFocusedPlanCard() }
            }
            tabViews[plan.id] = tab; tabsRow.addView(tab)
        }
        body.addView(tabsRow); body.addView(showcaseHost); renderFocusedPlanCard()

        body.addView(TextView(activity).apply {
            text = "QUICK COMPARISON"; setTextColor(Color.parseColor("#9DA3B4")); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.14f
            setPadding(dp(2), 0, 0, dp(8))
        })
        val cmpCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(Color.parseColor("#151822")); setStroke(dp(1), Color.parseColor("#1EFFFFFF")) }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        fun addCmpRow(c1: String, c2: String, c3: String, c4: String, isHeader: Boolean = false, accentCol: Int = Color.WHITE) {
            val r = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(6), 0, dp(6)) }
            fun cell(txt: String, w: Float, col: Int, bold: Boolean) = TextView(activity).apply {
                text = txt; setTextColor(col); textSize = if (isHeader) 9.8f else 11f; setTypeface(null, if (bold) Typeface.BOLD else Typeface.NORMAL)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            }
            r.addView(cell(c1, 1.0f, if (isHeader) Color.parseColor("#9DA3B4") else accentCol, true))
            r.addView(cell(c2, 0.9f, if (isHeader) Color.parseColor("#9DA3B4") else Color.WHITE, isHeader))
            r.addView(cell(c3, 0.95f, if (isHeader) Color.parseColor("#9DA3B4") else Color.parseColor("#E2E8F0"), isHeader))
            r.addView(cell(c4, 1.35f, if (isHeader) Color.parseColor("#9DA3B4") else Color.parseColor("#CBD5E1"), isHeader))
            cmpCard.addView(r)
            if (!isHeader) cmpCard.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)); setBackgroundColor(Color.parseColor("#12FFFFFF")) })
        }
        addCmpRow("PLAN", "AUDIO", "DOWNLOAD", "UNLOCKS", isHeader = true)
        addCmpRow("Lite", "160k High", "5 / week", "Badge + Offline", false, getPlanAccentColor(TIER_LITE))
        addCmpRow("Plus", "320k HD", "15 / week", "+ Edit Profile", false, getPlanAccentColor(TIER_PLUS))
        addCmpRow("Pro", "320k HD", "35 / week", "+ Friends, Rooms, Tags", false, getPlanAccentColor(TIER_PRO))
        addCmpRow("Ultra", "Ultra HD", "Unlimited", "+ Host Rooms, Rare Tags", false, getPlanAccentColor(TIER_ULTRA))
        body.addView(cmpCard)

        body.addView(TextView(activity).apply {
            text = if (isMaxPlanActive) {
                "You hold the highest Lifetime tier (UID: $myCode) — all Audio, Social & Room perks are unlocked forever."
            } else {
                "Your 5-digit UID ($myCode) auto-fills on UPI Checkout. Weekly downloads reset every Monday."
            }
            setTextColor(Color.parseColor("#8A91A3")); textSize = 10.5f; gravity = Gravity.CENTER; setPadding(dp(4), dp(12), dp(4), dp(4))
        })

        scroll.addView(body); sheet.addView(scroll)

        val buyDock = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
        }
        val tvMaxTierBadge = TextView(activity).apply {
            text = "✓ Max Tier Active • All Lifetime Perks Unlocked"
            setTextColor(Color.parseColor("#FEF08A")); textSize = 12.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(15).toFloat()
                setColor(Color.parseColor("#1EFACC15"))
                setStroke(dp(1), Color.parseColor("#55FACC15"))
            }
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            visibility = if (isMaxPlanActive) View.VISIBLE else View.GONE
        }
        buyDock.addView(tvMaxTierBadge)

        val btnBuyFocused = TextView(activity).apply {
            textSize = 14f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(dp(16), dp(13), dp(16), dp(13))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        var checkoutTargetTier = focusedPlanId
        fun syncBuyCta() {
            if (isMaxPlanActive) {
                btnBuyFocused.visibility = View.GONE
                return
            }
            val focusedRank = tierRank(focusedPlanId)
            val targetTier = if (focusedRank > curPlanRank) {
                focusedPlanId
            } else {
                nextUpgradeTierId ?: TIER_ULTRA
            }
            checkoutTargetTier = targetTier
            val acc = getPlanAccentColor(targetTier)
            val pName = getPlanDisplayName(targetTier)
            val pPrice = planPriceLabel(targetTier)
            btnBuyFocused.visibility = View.VISIBLE
            btnBuyFocused.text = when {
                curPlanRank == 0 -> "Buy $pName • $pPrice (Auto UPI QR)"
                focusedRank > curPlanRank -> "Upgrade to $pName • $pPrice (Auto UPI QR)"
                else -> "Upgrade Plan → $pName • $pPrice"
            }
            btnBuyFocused.setTextColor(Color.parseColor("#080A10"))
            btnBuyFocused.background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(acc, Color.WHITE)).apply { cornerRadius = dp(16).toFloat() }
        }
        syncBuyCta()
        for ((pid, tabTv) in tabViews) {
            tabTv.setOnClickListener {
                focusedPlanId = pid
                renderFocusedPlanCard()
                syncBuyCta()
            }
        }
        btnBuyFocused.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            launchWebCheckout(activity, checkoutTargetTier)
        }
        applySpring(btnBuyFocused, 0.95f)
        buyDock.addView(btnBuyFocused)

        val hasAdminGrantBtn = isAdminUser() && onOpenAdminGrant != null
        val secRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = if (!isMaxPlanActive || hasAdminGrantBtn) View.VISIBLE else View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        val btnSubmitUtr = TextView(activity).apply {
            text = "Already Paid? Submit UTR"
            setTextColor(Color.parseColor("#BAE6FD")); textSize = 11.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#1D38BDF8")); setStroke(dp(1), Color.parseColor("#4438BDF8")) }
            setPadding(dp(10), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            visibility = if (isMaxPlanActive) View.GONE else View.VISIBLE
            setOnClickListener { showInAppUtrSubmitDialog(activity, checkoutTargetTier) }
        }
        applySpring(btnSubmitUtr, 0.95f)
        secRow.addView(btnSubmitUtr)

        if (hasAdminGrantBtn) {
            val btnAdmin = TextView(activity).apply {
                text = "Admin Give / Revoke"
                setTextColor(Color.parseColor("#0B0C10")); textSize = 11.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#FACC15")) }
                setPadding(dp(11), dp(9), dp(11), dp(9))
                layoutParams = if (isMaxPlanActive) {
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                } else {
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(8) }
                }
                setOnClickListener { dlg.dismiss(); onOpenAdminGrant!!() }
            }
            applySpring(btnAdmin, 0.94f)
            secRow.addView(btnAdmin)
        }
        buyDock.addView(secRow)
        sheet.addView(buyDock)

        dlg.setContentView(sheet)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, sheetHeight)
            setDimAmount(0.68f)
        }
        dlg.show()
        sheet.translationY = dp(260).toFloat()
        sheet.animate().translationY(0f).setDuration(230L).setInterpolator(DecelerateInterpolator()).start()
    }

    fun openSpecialTagPickerDialog(activity: Activity, onDone: () -> Unit = {}) {
        if (!canUseSpecialTags(activity)) {
            showUpgradePromptDialog(activity, "Special Profile Tags", "Special Tags unlock with Nova Pro, and Exclusive Rare + Custom Tags unlock with Nova Ultra!", TIER_PRO) {
                openPremiumPlansDialog(activity = activity, onUpdated = onDone)
            }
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
                    val et = EditText(activity).apply { hint = "e.g. DARK LEGEND"; setText(cur); setSingleLine(true) }
                    AlertDialog.Builder(activity)
                        .setTitle("Set Custom Ultra Tag")
                        .setView(et)
                        .setPositiveButton("Save") { _, _ ->
                            val v = et.text.toString().trim()
                            if (v.isNotBlank()) { setUserSpecialTag(activity, v); Toast.makeText(activity, "Special Tag set to ${v.uppercase(Locale.ENGLISH)}", Toast.LENGTH_SHORT).show(); onDone() }
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                } else {
                    setUserSpecialTag(activity, picked); Toast.makeText(activity, "Special Tag set to $picked", Toast.LENGTH_SHORT).show(); onDone()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ================= ADMIN "GIVE PREMIUM" OVERLAY (WITH COPY ID + LIVE SEEN/CLAIMED STATUS!) =================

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
        val timeFmt = SimpleDateFormat("h:mm a", Locale.ENGLISH)

        val SOLID_BG = Color.parseColor("#0B0C10")
        val SOLID_CARD = Color.parseColor("#15171E")
        val SOLID_CARD_2 = Color.parseColor("#1F2330")
        val GREEN = Color.parseColor("#1ED760")
        val SKY = Color.parseColor("#38BDF8")
        val AMBER = Color.parseColor("#FACC15")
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

        val head = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(makeBackBtn { onClose() })
        val hTxt = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) }
        }
        hTxt.addView(TextView(activity).apply { text = "Give Premium"; setTextColor(Color.WHITE); textSize = 20f; setTypeface(null, Typeface.BOLD) })
        hTxt.addView(TextView(activity).apply { text = "Grant Lifetime Plans • Track Lifafa Opened / Claimed"; setTextColor(SUB); textSize = 11f })
        val btnReloadUsers = TextView(activity).apply {
            text = "Refresh"
            setTextColor(SKY); textSize = 11.2f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(SOLID_CARD_2); setStroke(dp(1), Color.parseColor("#3838BDF8")) }
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        applySpring(btnReloadUsers, 0.92f)
        head.addView(hTxt)
        head.addView(btnReloadUsers)
        col.addView(head)

        val masterScroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(4) }
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        }
        val bodyCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(36))
        }
        masterScroll.addView(bodyCol)
        col.addView(masterScroll)

        var selectedPlan = TIER_PRO
        var selectedUser: AdminUserItem? = null
        var allUsersCache: List<AdminUserItem> = emptyList()

        bodyCol.addView(TextView(activity).apply {
            text = "1. SELECT LIFETIME PLAN"; setTextColor(SUB); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
            setPadding(dp(2), dp(14), 0, dp(7))
        })

        val planPillsRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val planDefs = listOf(TIER_FREE to "Free", TIER_LITE to "Lite", TIER_PLUS to "Plus", TIER_PRO to "Pro", TIER_ULTRA to "Ultra")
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
                setOnClickListener { selectedPlan = tierKey; stylePlanButtons() }
            }
            planBtnMap[tierKey] = tv; planPillsRow.addView(tv)
        }
        stylePlanButtons()
        bodyCol.addView(planPillsRow)

        val etCustomTag = EditText(activity).apply {
            hint = "Optional Special Tag (e.g. FOUNDER CIRCLE)"
            setHintTextColor(Color.parseColor("#6D7485")); setTextColor(Color.WHITE); textSize = 13f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(SOLID_CARD); setStroke(dp(1), Color.parseColor("#26FFFFFF")) }
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(9) }
        }
        bodyCol.addView(etCustomTag)

        val etGiftNote = EditText(activity).apply {
            hint = "Personal Gift Note (appears inside the animated Lifafa card)"
            setHintTextColor(Color.parseColor("#6D7485")); setTextColor(Color.WHITE); textSize = 12.8f; maxLines = 3
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(SOLID_CARD); setStroke(dp(1), Color.parseColor("#3538BDF8")) }
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(7) }
        }
        bodyCol.addView(etGiftNote)

        bodyCol.addView(TextView(activity).apply {
            text = "2. SELECT USER (NAME + 5-DIGIT UID)"; setTextColor(SUB); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
            setPadding(dp(2), dp(13), 0, dp(6))
        })

        val tvSelectedUserBanner = TextView(activity).apply {
            text = "No user selected yet — pick from list or type 5-digit UID below"
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.8f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(SOLID_CARD); setStroke(dp(1), Color.parseColor("#381ED760")) }
            setPadding(dp(12), dp(9), dp(12), dp(9))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
        }
        bodyCol.addView(tvSelectedUserBanner)

        val etSearchUser = EditText(activity).apply {
            hint = "Search by Name or enter 5-digit UID..."
            setHintTextColor(Color.parseColor("#6D7485")); setTextColor(Color.WHITE); textSize = 13.5f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(SOLID_CARD_2); setStroke(dp(1), Color.parseColor("#30FFFFFF")) }
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(9) }
        }
        bodyCol.addView(etSearchUser)

        val ctaRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(9) }
        }
        val btnGrant = TextView(activity).apply {
            text = "Send Lifafa + Premium"
            setTextColor(Color.parseColor("#0B0C10")); textSize = 13.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(SKY, AMBER)).apply { cornerRadius = dp(16).toFloat() }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f).apply { marginEnd = dp(8) }
        }
        val btnPreviewCard = TextView(activity).apply {
            text = "Preview Lifafa"
            setTextColor(Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(SOLID_CARD_2); setStroke(dp(1), Color.parseColor("#3838BDF8")) }
            setPadding(dp(10), dp(12), dp(10), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.95f)
            setOnClickListener {
                showPremiumGiftGreetingCard(
                    activity = activity,
                    planTier = selectedPlan,
                    personalNote = etGiftNote.text.toString(),
                    fromName = try { WidgetRefreshHelper.resolveFullUserName(activity, PrefsManager(activity)) } catch (_: Throwable) { "Mohammad Arshad" },
                    specialTag = etCustomTag.text.toString().trim().uppercase(Locale.ENGLISH),
                    giftId = 0L,
                    isPreview = true
                )
            }
        }
        applySpring(btnGrant, 0.94f); applySpring(btnPreviewCard, 0.94f)
        ctaRow.addView(btnGrant); ctaRow.addView(btnPreviewCard)
        bodyCol.addView(ctaRow)

        val btnRevoke = TextView(activity).apply {
            text = "Revoke Premium (Remove & Set to FREE)"
            setTextColor(Color.parseColor("#FCA5A5")); textSize = 12.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#2B7F1D1D"))
                setStroke(dp(1), Color.parseColor("#88EF4444"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(9) }
            setOnClickListener {
                val typedDigits = etSearchUser.text.toString().filter { it.isDigit() }
                val u = selectedUser
                val tUid = u?.uid ?: ""
                val tCode = u?.friendCode?.takeIf { it.length == 5 } ?: if (typedDigits.length == 5) typedDigits else ""
                if (tUid.isBlank() && tCode.length != 5) {
                    Toast.makeText(activity, "Select a user or type their 5-digit UID to revoke", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                AlertDialog.Builder(activity)
                    .setTitle("Revoke Premium?")
                    .setMessage("Remove Premium plan from ${u?.name ?: "UID $tCode"} and reset to FREE?")
                    .setPositiveButton("Revoke Now") { _, _ ->
                        adminGrantPlanToUser(activity, tUid, tCode, u?.name ?: "", TIER_FREE, "", "") { ok, _ ->
                            if (ok) {
                                Toast.makeText(activity, "Premium REVOKED — account reset to FREE!", Toast.LENGTH_LONG).show()
                                onPremiumChanged()
                                fetchAllUsersForAdmin { list ->
                                    allUsersCache = list
                                    adminReceiptRefreshCallback?.invoke()
                                }
                            } else {
                                Toast.makeText(activity, "Could not revoke — check internet", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }
        applySpring(btnRevoke, 0.95f)
        bodyCol.addView(btnRevoke)

        val tvGiftStatsBar = TextView(activity).apply {
            text = "Gifts Sent: 0  •  Claimed: 0  •  Pending: 0"
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 10.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(SOLID_CARD); setStroke(dp(1), Color.parseColor("#1DFFFFFF")) }
            setPadding(dp(10), dp(7), dp(10), dp(7))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        bodyCol.addView(tvGiftStatsBar)

        val tvUsersListHeader = TextView(activity).apply {
            text = "USERS LIST (0)"
            setTextColor(SUB); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
            setPadding(dp(2), dp(4), 0, dp(7))
        }
        bodyCol.addView(tvUsersListHeader)
        val usersCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        bodyCol.addView(usersCol)

        fun renderUserDirectory() {
            usersCol.removeAllViews()
            val totalSent = allUsersCache.count { it.giftId > 0L && it.currentPlan != TIER_FREE }
            val totalClaimed = allUsersCache.count { it.giftId > 0L && it.giftClaimedId >= it.giftId }
            val totalPending = (totalSent - totalClaimed).coerceAtLeast(0)
            tvGiftStatsBar.text = "Gifts Sent: $totalSent  •  Claimed: $totalClaimed  •  Pending: $totalPending"

            val q = etSearchUser.text.toString().trim().lowercase(Locale.ENGLISH)
            val filtered = allUsersCache.filter { u ->
                q.isEmpty() || u.name.lowercase(Locale.ENGLISH).contains(q) || u.friendCode.contains(q) || u.uid.lowercase(Locale.ENGLISH).contains(q)
            }
            tvUsersListHeader.text = "USERS LIST (${filtered.size} / ${allUsersCache.size})"
            if (filtered.isEmpty()) {
                usersCol.addView(TextView(activity).apply {
                    text = if (q.length == 5 && q.all { it.isDigit() }) "Tap 'Send Lifafa + Premium' above to grant directly to UID: $q" else "No matching users found yet."
                    setTextColor(SUB); textSize = 12f; setPadding(dp(4), dp(10), dp(4), dp(10))
                })
                return
            }
            for (u in filtered) {
                val isSel = selectedUser?.uid == u.uid
                val planCol = getPlanAccentColor(u.currentPlan)
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(if (isSel) Color.parseColor("#241ED760") else SOLID_CARD)
                        setStroke(dp(1), if (isSel) GREEN else Color.parseColor("#18FFFFFF"))
                    }
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
                    setOnClickListener {
                        selectedUser = u
                        tvSelectedUserBanner.text = "Selected: ${u.name}  •  UID: ${u.friendCode.ifBlank { "-----" }}"
                        tvSelectedUserBanner.setTextColor(GREEN)
                        renderUserDirectory()
                    }
                }

                val topLine = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                val tCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) } }
                tCol.addView(TextView(activity).apply {
                    text = u.name; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })

                val chipLine = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(3), 0, 0) }
                val tvIdChip = TextView(activity).apply {
                    text = "ID • ${u.friendCode.ifBlank { "-----" }}  [Copy]"
                    setTextColor(Color.parseColor("#BAE6FD")); textSize = 10.6f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(7).toFloat(); setColor(SOLID_CARD_2); setStroke(dp(1), Color.parseColor("#2AFFFFFF")) }
                    setPadding(dp(7), dp(3), dp(7), dp(3))
                    setOnClickListener {
                        if (u.friendCode.isNotBlank()) {
                            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("NovaMusic User ID", u.friendCode))
                            Toast.makeText(activity, "Copied ${u.name}'s ID: ${u.friendCode}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                chipLine.addView(tvIdChip)
                if (u.specialTag.isNotBlank()) {
                    chipLine.addView(TextView(activity).apply { text = "  •  ${u.specialTag}"; setTextColor(SUB); textSize = 10f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                }
                tCol.addView(chipLine)

                val badge = TextView(activity).apply {
                    text = getPlanBadgeText(u.currentPlan)
                    setTextColor(Color.parseColor("#0B0C10")); textSize = 9.5f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(planCol) }
                    setPadding(dp(8), dp(4), dp(8), dp(4))
                }
                topLine.addView(tCol); topLine.addView(badge)
                row.addView(topLine)

                if (u.giftId > 0L && u.currentPlan != TIER_FREE) {
                    val (statusLabel, stCol) = when {
                        u.giftClaimedId >= u.giftId -> {
                            val tStr = if (u.giftClaimedAt > 0L) " • ${timeFmt.format(Date(u.giftClaimedAt))}" else ""
                            "LIFAFA CLAIMED ✓$tStr" to GREEN
                        }
                        u.giftOpenedId >= u.giftId || u.giftStatus.equals("opened", true) -> {
                            "LIFAFA OPENED • Claim Pending" to SKY
                        }
                        else -> "LIFAFA SENT • Waiting to open" to AMBER
                    }
                    row.addView(TextView(activity).apply {
                        text = statusLabel
                        setTextColor(stCol); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.04f
                        background = GradientDrawable().apply {
                            cornerRadius = dp(8).toFloat()
                            setColor(Color.argb(26, Color.red(stCol), Color.green(stCol), Color.blue(stCol)))
                            setStroke(dp(1), Color.argb(85, Color.red(stCol), Color.green(stCol), Color.blue(stCol)))
                        }
                        setPadding(dp(8), dp(3), dp(8), dp(3))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(7) }
                    })
                }
                usersCol.addView(row)
            }
        }

        fun reloadUsers() {
            if (allUsersCache.isEmpty()) {
                usersCol.removeAllViews()
                tvUsersListHeader.text = "USERS LIST (Loading...)"
                usersCol.addView(TextView(activity).apply {
                    text = "Loading users from cloud..."
                    setTextColor(SUB); textSize = 12.2f; setPadding(dp(4), dp(12), dp(4), dp(12))
                })
            }
            startAdminReceiptWatcher(activity)
            fetchAllUsersForAdmin { list ->
                allUsersCache = list
                renderUserDirectory()
            }
        }
        btnReloadUsers.setOnClickListener {
            Toast.makeText(activity, "Refreshing users...", Toast.LENGTH_SHORT).show()
            reloadUsers()
        }

        adminReceiptRefreshCallback = {
            if (overlay.visibility == View.VISIBLE) reloadUsers()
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
                if (ok) { onPremiumChanged(); reloadUsers() }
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

    @SuppressLint("SetTextI18n")
    fun buildAdminPaymentApprovalsOverlay(
        activity: Activity,
        rootFrame: FrameLayout,
        insertBefore: View,
        makeBackBtn: (() -> Unit) -> View,
        onPremiumChanged: () -> Unit,
        onClose: () -> Unit
    ): Pair<FrameLayout, () -> Unit> {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val timeFmt = SimpleDateFormat("d MMM • hh:mm a", Locale.ENGLISH)
        var filterStatus = "pending"

        val overlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#FF060912"))
            visibility = View.GONE
            isClickable = true; isFocusable = true
        }
        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(26), dp(14), dp(18))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        }
        topRow.addView(makeBackBtn { onClose() })
        val hCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) }
        }
        hCol.addView(TextView(activity).apply { text = "PAYMENT APPROVALS"; setTextColor(Color.parseColor("#FACC15")); textSize = 14f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.09f })
        hCol.addView(TextView(activity).apply { text = "Approve (Auto-Grant) or Decline User UPI Proofs"; setTextColor(Color.parseColor("#9DA3B4")); textSize = 10.5f })
        topRow.addView(hCol)
        col.addView(topRow)

        val urlRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10); bottomMargin = dp(10) }
        }
        val etUrl = EditText(activity).apply {
            setText(getCheckoutBaseUrl(activity))
            hint = "Hosted novamusic-premium.html URL"
            setTextColor(Color.WHITE); setHintTextColor(Color.parseColor("#64748B")); textSize = 11.5f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#161A26")); setStroke(dp(1), Color.parseColor("#28FFFFFF")) }
            setPadding(dp(11), dp(8), dp(11), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(7) }
        }
        val btnSaveUrl = TextView(activity).apply {
            text = "Save URL"; setTextColor(Color.parseColor("#080A10")); textSize = 11f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#38BDF8")) }
            setPadding(dp(11), dp(9), dp(11), dp(9))
            setOnClickListener {
                setCheckoutBaseUrl(activity, etUrl.text.toString())
                Toast.makeText(activity, "Checkout URL synced globally!", Toast.LENGTH_SHORT).show()
            }
        }
        urlRow.addView(etUrl); urlRow.addView(btnSaveUrl)
        col.addView(urlRow)

        val chipRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }
        val chipBtns = LinkedHashMap<String, TextView>()
        val listScroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
        }
        val listCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        listScroll.addView(listCol)

        lateinit var renderList: () -> Unit
        renderList = {
            for ((k, tv) in chipBtns) {
                val sel = k == filterStatus
                tv.setTextColor(if (sel) Color.parseColor("#080A10") else Color.parseColor("#CBD5E1"))
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (sel) Color.parseColor("#FACC15") else Color.parseColor("#161A26"))
                    if (!sel) setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                }
            }
            listCol.removeAllViews()
            val items = getCachedPaymentRequests().filter { it.status == filterStatus }
            if (items.isEmpty()) {
                listCol.addView(TextView(activity).apply {
                    text = "No $filterStatus payment requests right now."
                    setTextColor(Color.parseColor("#9DA3B4")); textSize = 13f; gravity = Gravity.CENTER; setPadding(dp(12), dp(28), dp(12), dp(28))
                })
            } else {
                for (req in items) {
                    val acc = getPlanAccentColor(req.plan)
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(18).toFloat()
                            setColor(Color.parseColor("#141824"))
                            setStroke(dp(1), Color.argb(95, Color.red(acc), Color.green(acc), Color.blue(acc)))
                        }
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
                    }
                    card.addView(TextView(activity).apply {
                        text = "${req.name}  •  UID ${req.friendCode}"
                        setTextColor(Color.WHITE); textSize = 14.5f; setTypeface(null, Typeface.BOLD)
                    })
                    card.addView(TextView(activity).apply {
                        text = "${getPlanDisplayName(req.plan)} (₹${req.amount})  •  ${if (req.createdAt > 0L) timeFmt.format(Date(req.createdAt)) else "Now"}"
                        setTextColor(acc); textSize = 11.5f; setTypeface(null, Typeface.BOLD)
                    })
                    val utrRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#1AFFFFFF")) }
                        setPadding(dp(10), dp(7), dp(10), dp(7))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
                        setOnClickListener {
                            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("UTR", req.utr))
                            Toast.makeText(activity, "Copied UTR: ${req.utr}", Toast.LENGTH_SHORT).show()
                        }
                    }
                    utrRow.addView(TextView(activity).apply {
                        text = "UTR: ${req.utr}"
                        setTextColor(Color.parseColor("#E2E8F0")); textSize = 11.2f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    utrRow.addView(TextView(activity).apply { text = "COPY"; setTextColor(Color.parseColor("#38BDF8")); textSize = 9.5f; setTypeface(null, Typeface.BOLD) })
                    card.addView(utrRow)

                    if (req.status == "pending") {
                        val actRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
                        }
                        val btnApp = TextView(activity).apply {
                            text = "Approve & Grant"; setTextColor(Color.parseColor("#080A10")); textSize = 12.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#1ED760")) }
                            setPadding(dp(10), dp(10), dp(10), dp(10))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f).apply { marginEnd = dp(8) }
                            setOnClickListener { v ->
                                val tvBtn = v as TextView
                                if (!tvBtn.isEnabled) return@setOnClickListener
                                tvBtn.isEnabled = false
                                tvBtn.text = "Approving..."
                                approvePaymentRequest(activity, req) { ok, msg ->
                                    tvBtn.isEnabled = true
                                    tvBtn.text = "Approve & Grant"
                                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                                    if (ok) { onPremiumChanged(); renderList() }
                                }
                            }
                        }
                        val btnDec = TextView(activity).apply {
                            text = "Decline"; setTextColor(Color.parseColor("#FCA5A5")); textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#2B7F1D1D")); setStroke(dp(1), Color.parseColor("#77EF4444")) }
                            setPadding(dp(10), dp(10), dp(10), dp(10))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f)
                            setOnClickListener {
                                val etR = EditText(activity).apply { hint = "Reason (e.g. UTR not found)"; setSingleLine(true) }
                                AlertDialog.Builder(activity)
                                    .setTitle("Decline Payment?")
                                    .setView(etR)
                                    .setPositiveButton("Decline") { _, _ ->
                                        declinePaymentRequest(activity, req, etR.text.toString()) { ok, msg ->
                                            Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                                            if (ok) renderList()
                                        }
                                    }
                                    .setNegativeButton("Cancel", null)
                                    .show()
                            }
                        }
                        applySpring(btnApp, 0.94f); applySpring(btnDec, 0.94f)
                        actRow.addView(btnApp); actRow.addView(btnDec)
                        card.addView(actRow)
                    } else if (req.status == "declined" && req.declineReason.isNotBlank()) {
                        card.addView(TextView(activity).apply {
                            text = "Reason: ${req.declineReason}"
                            setTextColor(Color.parseColor("#FCA5A5")); textSize = 11f; setPadding(0, dp(6), 0, 0)
                        })
                    }
                    listCol.addView(card)
                }
            }
        }

        for ((k, lbl) in listOf("pending" to "Pending", "approved" to "Approved", "declined" to "Declined")) {
            val tv = TextView(activity).apply {
                text = lbl; textSize = 11.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (k != "declined") marginEnd = dp(7)
                }
                setOnClickListener { filterStatus = k; renderList() }
            }
            chipBtns[k] = tv
            chipRow.addView(tv)
        }
        col.addView(chipRow); col.addView(listScroll)
        overlay.addView(col)

        addPaymentRequestsListener {
            if (overlay.visibility == View.VISIBLE) renderList()
        }

        val idx = rootFrame.indexOfChild(insertBefore).coerceAtLeast(0)
        rootFrame.addView(overlay, idx)
        return overlay to {
            startPaymentWatchers(activity)
            refreshPaymentsNow(activity) { mainHandler.post { if (overlay.visibility == View.VISIBLE) renderList() } }
            etUrl.setText(getCheckoutBaseUrl(activity))
            renderList()
        }
    }
}
