package com.darkeio.studypulse

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * NovaPremiumSystem v1.0 — Full Multi-Tier Subscription, Watermark Branding & Admin Cloud Grant Engine
 *
 * Plans:
 * - FREE         : Max 3 widgets on Home Screen, standard widgets, NOVAPULSE watermark locked
 * - BASIC        : ₹49/month  — Max 5 widgets, Custom Photo/GIF/Video on widgets, Hide/Custom Watermark
 * - PRO_MONTHLY  : ₹99/month  — Unlimited widgets, ALL 36 widgets, Download Music (Save MP3), VIP Gold ID Card
 * - PRO_YEARLY   : ₹499/year  — All Pro benefits for 365 days
 * - PRO_LIFETIME : ₹9999/life — All Pro benefits forever + LIFETIME VIP badge
 * - ADMIN        : moharshad687@gmail.com / mohammadarshad6307@gmail.com -> 100% ALL UNLOCKED automatically!
 *
 * Cloud Sync: Auto-detects Firebase Firestore OR Firebase Realtime Database at runtime via safe reflection,
 * so Admin grants propagate to any user's phone live with ZERO extra gradle dependencies!
 */
object NovaPremiumSystem {

    private const val PREFS_NAME = "novapulse_premium_sys_v1"
    private const val COLLECTION_PREMIUM = "premium_users"

    const val TIER_FREE = "FREE"
    const val TIER_BASIC = "BASIC"
    const val TIER_PRO_MONTHLY = "PRO_MONTHLY"
    const val TIER_PRO_YEARLY = "PRO_YEARLY"
    const val TIER_PRO_LIFETIME = "PRO_LIFETIME"

    private val ADMIN_EMAILS = setOf(
        "moharshad687@gmail.com",
        "mohammadarshad6307@gmail.com"
    )

    private val FREE_WIDGET_IDS = setOf(
        "classic_clock_weather",
        "classic_countdown",
        "classic_focus",
        "classic_square_watch",
        "classic_greetings",
        "classic_vibes",
        "classic_notes",
        "classic_photo",
        "classic_signature",
        "classic_tourbillon",
        "classic_google",
        "classic_music"
    )

    private val BASIC_WIDGET_IDS = FREE_WIDGET_IDS + setOf(
        "wid_reborn_polaroid",
        "wid_reborn_typo",
        "wid_reborn_monolith",
        "wid_flip_date",
        "wid_routine_list",
        "wid_year_matrix",
        "wid_weekly_calendar",
        "wid_quote_photo",
        "wid_photo_folder",
        "wid_royal_greeting"
    )

    data class PlanSpec(
        val tierId: String,
        val title: String,
        val priceLabel: String,
        val durationDays: Int, // 0 = lifetime / free
        val maxWidgets: Int,   // 999 = unlimited
        val badgeText: String,
        val accentHex: String,
        val highlights: List<String>
    )

    val ALL_PLANS = listOf(
        PlanSpec(
            tierId = TIER_BASIC,
            title = "NovaPulse Basic",
            priceLabel = "₹49 / month",
            durationDays = 30,
            maxWidgets = 5,
            badgeText = "WIDGETS+",
            accentHex = "#38BDF8",
            highlights = listOf(
                "Up to 5 widgets on Home Screen (vs 3 Free)",
                "Custom BG Photo, Animated GIF & Video Polaroid",
                "Remove NOVAPULSE watermark or set Custom Text",
                "Unlocks 10 extra Editorial & Photo widgets"
            )
        ),
        PlanSpec(
            tierId = TIER_PRO_MONTHLY,
            title = "NovaPulse Pro",
            priceLabel = "₹99 / month",
            durationDays = 30,
            maxWidgets = 999,
            badgeText = "POPULAR",
            accentHex = "#FACC15",
            highlights = listOf(
                "Everything in Basic + UNLIMITED Home Widgets",
                "Unlock ALL 36 Flagship Widgets (Dynamic Island, 45W Reactor, Radar)",
                "Download Music (Save MP3 to device) unlocked",
                "Luxury Gold & Holographic VIP ID Card Widget"
            )
        ),
        PlanSpec(
            tierId = TIER_PRO_YEARLY,
            title = "NovaPulse Pro Yearly",
            priceLabel = "₹499 / year",
            durationDays = 365,
            maxWidgets = 999,
            badgeText = "SAVE 58%",
            accentHex = "#34D399",
            highlights = listOf(
                "Full Pro access for 12 full months (only ₹41/mo)",
                "Unlimited Widgets + All 36 Widgets + Save MP3",
                "Custom Watermark + Animated Video/GIF Polaroid",
                "Luxury Gold VIP ID Card + Priority Updates"
            )
        ),
        PlanSpec(
            tierId = TIER_PRO_LIFETIME,
            title = "NovaPulse Lifetime VIP",
            priceLabel = "₹9,999 / lifetime",
            durationDays = 0,
            maxWidgets = 999,
            badgeText = "FOREVER VIP",
            accentHex = "#F472B6",
            highlights = listOf(
                "One-time activation — NEVER expires",
                "Permanent Unlimited Access to all current & future widgets",
                "Exclusive LIFETIME VIP Gold Holographic ID Card",
                "All Pro Music, Custom Watermark & Motion Media unlocked"
            )
        )
    )

    data class UserEntitlement(
        val email: String,
        val tier: String,
        val expiresAt: Long, // 0L = forever / free
        val grantedBy: String = "",
        val note: String = "",
        val updatedAt: Long = 0L
    )

    data class WatermarkConfig(
        val hideWatermark: Boolean = false,
        val customText: String = ""
    )

    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var cachedWidgetCount: Int = -1
    @Volatile
    private var cachedWidgetCountTs: Long = 0L

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun currentUserEmail(): String {
        return try {
            NovaCloudHub.getCurrentUser()?.email?.trim()?.lowercase(Locale.ENGLISH).orEmpty()
        } catch (_: Throwable) {
            ""
        }
    }

    fun isAdminUser(): Boolean {
        return try {
            if (NovaCloudHub.isCurrentUserAdmin()) return true
            val mail = currentUserEmail()
            mail.isNotBlank() && mail in ADMIN_EMAILS
        } catch (_: Throwable) {
            false
        }
    }

    /** Optional Admin-only preview override ("real", "FREE", "BASIC", "PRO_MONTHLY") for testing UI */
    fun getAdminPreviewOverride(ctx: Context): String {
        if (!isAdminUser()) return "real"
        return prefs(ctx).getString("admin_preview_tier", "real") ?: "real"
    }

    fun setAdminPreviewOverride(ctx: Context, mode: String) {
        prefs(ctx).edit().putString("admin_preview_tier", mode).apply()
    }

    fun getLocalEntitlement(ctx: Context): UserEntitlement {
        val p = prefs(ctx)
        val email = currentUserEmail()
        val storedEmail = p.getString("ent_email", "") ?: ""
        if (email.isNotBlank() && storedEmail.isNotBlank() && !storedEmail.equals(email, ignoreCase = true)) {
            // Different account signed in -> return FREE until cloud sync populates
            return UserEntitlement(email, TIER_FREE, 0L)
        }
        val tier = p.getString("ent_tier", TIER_FREE) ?: TIER_FREE
        val exp = p.getLong("ent_exp", 0L)
        val by = p.getString("ent_by", "") ?: ""
        val note = p.getString("ent_note", "") ?: ""
        val upd = p.getLong("ent_upd", 0L)

        // Check expiration for non-lifetime plans
        val isExpired = tier != TIER_FREE && tier != TIER_PRO_LIFETIME && exp > 0L && System.currentTimeMillis() > exp
        val effectiveTier = if (isExpired) TIER_FREE else tier
        return UserEntitlement(
            email = email.ifBlank { storedEmail },
            tier = effectiveTier,
            expiresAt = if (isExpired) 0L else exp,
            grantedBy = by,
            note = note,
            updatedAt = upd
        )
    }

    private fun saveLocalEntitlement(ctx: Context, ent: UserEntitlement) {
        prefs(ctx).edit()
            .putString("ent_email", ent.email.trim().lowercase(Locale.ENGLISH))
            .putString("ent_tier", ent.tier)
            .putLong("ent_exp", ent.expiresAt)
            .putString("ent_by", ent.grantedBy)
            .putString("ent_note", ent.note)
            .putLong("ent_upd", ent.updatedAt)
            .apply()
    }

    fun getEffectiveTier(ctx: Context): String {
        if (isAdminUser()) {
            val ov = getAdminPreviewOverride(ctx)
            if (ov != "real") return ov
            return TIER_PRO_LIFETIME
        }
        return getLocalEntitlement(ctx).tier
    }

    fun hasBasicAccess(ctx: Context): Boolean {
        val t = getEffectiveTier(ctx)
        return t == TIER_BASIC || t == TIER_PRO_MONTHLY || t == TIER_PRO_YEARLY || t == TIER_PRO_LIFETIME
    }

    fun hasProAccess(ctx: Context): Boolean {
        val t = getEffectiveTier(ctx)
        return t == TIER_PRO_MONTHLY || t == TIER_PRO_YEARLY || t == TIER_PRO_LIFETIME
    }

    fun isLifetimeVip(ctx: Context): Boolean = getEffectiveTier(ctx) == TIER_PRO_LIFETIME

    fun getMaxHomeWidgets(ctx: Context): Int = when (getEffectiveTier(ctx)) {
        TIER_FREE -> 3
        TIER_BASIC -> 5
        else -> 999
    }

    fun getTierDisplayLabel(ctx: Context): String {
        if (isAdminUser() && getAdminPreviewOverride(ctx) == "real") return "ADMIN VIP"
        return when (getEffectiveTier(ctx)) {
            TIER_BASIC -> "BASIC ₹49"
            TIER_PRO_MONTHLY -> "PRO ₹99"
            TIER_PRO_YEARLY -> "PRO YEARLY"
            TIER_PRO_LIFETIME -> "LIFETIME VIP"
            else -> "FREE PLAN"
        }
    }

    fun getTierShortBadge(tier: String): String = when (tier) {
        TIER_BASIC -> "BASIC"
        TIER_PRO_MONTHLY -> "PRO 30D"
        TIER_PRO_YEARLY -> "PRO 1YR"
        TIER_PRO_LIFETIME -> "LIFETIME"
        else -> "FREE"
    }

    fun getRequiredTierForWidget(widgetId: String): String = when {
        widgetId in FREE_WIDGET_IDS -> TIER_FREE
        widgetId in BASIC_WIDGET_IDS -> TIER_BASIC
        else -> TIER_PRO_MONTHLY
    }

    fun canUseWidget(ctx: Context, widgetId: String): Boolean {
        val req = getRequiredTierForWidget(widgetId)
        return when (req) {
            TIER_FREE -> true
            TIER_BASIC -> hasBasicAccess(ctx)
            else -> hasProAccess(ctx)
        }
    }

    fun canUseCustomMediaOnWidgets(ctx: Context): Boolean = hasBasicAccess(ctx)
    fun canCustomizeWatermark(ctx: Context): Boolean = hasBasicAccess(ctx)
    fun canDownloadMusic(ctx: Context): Boolean = hasProAccess(ctx)

    // ================= ACTIVE HOME SCREEN WIDGET COUNTER (CACHED FOR ZERO LAG) =================

    fun invalidateWidgetCountCache() {
        cachedWidgetCount = -1
        cachedWidgetCountTs = 0L
    }

    fun countActiveNovaWidgets(ctx: Context, force: Boolean = false): Int {
        val now = System.currentTimeMillis()
        if (!force && cachedWidgetCount >= 0 && (now - cachedWidgetCountTs) < 2500L) {
            return cachedWidgetCount
        }
        val total = try {
            val mgr = AppWidgetManager.getInstance(ctx)
            val providers = listOf(
                ClockWeatherWidgetProvider::class.java,
                BoardCountdownWidgetProvider::class.java,
                StudyFocusWidgetProvider::class.java,
                SignatureNameWidgetProvider::class.java,
                AnalogWatchWidgetProvider::class.java,
                SquareWatchWidgetProvider::class.java,
                MusicBarWidgetProvider::class.java,
                SocialVibesWidgetProvider::class.java,
                QuickNotesWidgetProvider::class.java,
                PhotoFrameWidgetProvider::class.java,
                GoogleSearchWidgetProvider::class.java,
                GreetingsWidgetProvider::class.java,
                CyberFlipClockWidgetProvider::class.java,
                OrbitalSkyClockWidgetProvider::class.java,
                RoyalGreetingBannerWidgetProvider::class.java,
                WeeklyCalendarStripWidgetProvider::class.java,
                ExamHourglassWidgetProvider::class.java,
                DeviceMonitorHudWidgetProvider::class.java,
                BatteryPulseRingWidgetProvider::class.java,
                StackedPhotoFolderWidgetProvider::class.java,
                QuotePhotoCardWidgetProvider::class.java,
                ProfileRankCardWidgetProvider::class.java,
                HyperReactorChargingWidgetProvider::class.java,
                GoogleSpatialHubWidgetProvider::class.java,
                CassetteDeckWidgetProvider::class.java,
                MatrixRadarClockWidgetProvider::class.java,
                RoutineChecklistWidgetProvider::class.java,
                YearMatrixWidgetProvider::class.java,
                NetSpeedHudWidgetProvider::class.java,
                FlipDateCubeWidgetProvider::class.java,
                DynamicIslandNowBarWidgetProvider::class.java,
                EditorialTypoClockWidgetProvider::class.java,
                CarbonAppFolderWidgetProvider::class.java,
                DayTimelineWidgetProvider::class.java,
                PolaroidMotionWidgetProvider::class.java,
                CountdownMonolithWidgetProvider::class.java
            )
            var sum = 0
            for (cls in providers) {
                sum += try { mgr.getAppWidgetIds(ComponentName(ctx, cls)).size } catch (_: Throwable) { 0 }
            }
            sum
        } catch (_: Throwable) {
            0
        }
        cachedWidgetCount = total
        cachedWidgetCountTs = now
        return total
    }

    // ================= SUBTLE LUXURY WATCH-STYLE WATERMARK ENGINE =================

    fun getWatermarkConfig(ctx: Context): WatermarkConfig {
        val p = prefs(ctx)
        return WatermarkConfig(
            hideWatermark = p.getBoolean("wm_hide", false),
            customText = p.getString("wm_text", "")?.trim().orEmpty()
        )
    }

    fun saveWatermarkConfig(ctx: Context, cfg: WatermarkConfig) {
        prefs(ctx).edit()
            .putBoolean("wm_hide", cfg.hideWatermark)
            .putString("wm_text", cfg.customText.trim().take(18))
            .apply()
    }

    /**
     * Resolves the exact micro-branding string to engrave on widgets:
     * - Free User -> ALWAYS "NOVAPULSE"
     * - Basic / Pro / Admin -> "" (if Hidden), or Custom Text (if set), or "NOVAPULSE"
     */
    fun resolveWatermarkText(ctx: Context): String {
        if (!canCustomizeWatermark(ctx)) return "NOVAPULSE"
        val cfg = getWatermarkConfig(ctx)
        if (cfg.hideWatermark) return ""
        return cfg.customText.ifBlank { "NOVAPULSE" }.uppercase(Locale.ENGLISH).take(18)
    }

    /**
     * Draws a tasteful, Swiss-watch-style micro-engraved watermark ("NOVAPULSE" or Premium custom text)
     * in a quiet inner edge of any widget card — crisp, subtle, never distracting or overlapping!
     */
    fun drawWidgetWatermark(
        ctx: Context,
        canvas: Canvas,
        rect: RectF,
        isLightCard: Boolean = false,
        alignCenterBottom: Boolean = true
    ) {
        val txt = resolveWatermarkText(ctx)
        if (txt.isBlank()) return
        val w = rect.width()
        val h = rect.height()
        if (w < 160f || h < 110f) return

        val m = minOf(w, h)
        val txtSz = (m * 0.028f).coerceIn(10.5f, 15.5f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = if (isLightCard) Color.argb(115, 15, 23, 42) else Color.argb(118, 255, 255, 255)
            this.textSize = txtSz
            this.letterSpacing = 0.24f
            this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            this.textAlign = if (alignCenterBottom) Paint.Align.CENTER else Paint.Align.RIGHT
        }
        val y = rect.bottom - (m * 0.022f).coerceIn(8f, 15f)
        val x = if (alignCenterBottom) rect.centerX() else (rect.right - (m * 0.06f).coerceIn(18f, 32f))
        canvas.drawText(txt, x, y, p)
    }

    fun showWatermarkEditorDialog(activity: Activity, onSaved: () -> Unit) {
        if (!canCustomizeWatermark(activity)) {
            showUpgradePromptDialog(
                activity,
                featureTitle = "Custom Watermark & Hide Branding",
                reason = "Free plan widgets include the subtle NOVAPULSE mark. Upgrade to Basic (₹49/mo) or Pro (₹99/mo) to remove it or put your own custom name/brand on every widget!",
                recommendedTier = TIER_BASIC
            )
            return
        }
        val cur = getWatermarkConfig(activity)
        val d = activity.resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(18), px(12), px(18), px(8))
        }
        val cbHide = CheckBox(activity).apply {
            text = "Hide watermark completely on all widgets"
            isChecked = cur.hideWatermark
        }
        val etText = EditText(activity).apply {
            hint = "Custom watermark (e.g. MOH ARSHAD, blank = NOVAPULSE)"
            setText(cur.customText)
            setSingleLine(true)
            isEnabled = !cur.hideWatermark
        }
        cbHide.setOnCheckedChangeListener { _, checked ->
            etText.isEnabled = !checked
            etText.alpha = if (checked) 0.45f else 1f
        }
        root.addView(cbHide)
        root.addView(etText)

        AlertDialog.Builder(activity)
            .setTitle("Widget Watermark & Custom Brand")
            .setView(root)
            .setPositiveButton("Save & Apply") { _, _ ->
                saveWatermarkConfig(activity, WatermarkConfig(cbHide.isChecked, etText.text.toString()))
                onSaved()
                Toast.makeText(activity, "Widget watermark updated!", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Reset to NOVAPULSE") { _, _ ->
                saveWatermarkConfig(activity, WatermarkConfig(false, ""))
                onSaved()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ================= CLOUD SYNC ENGINE (SAFE REFLECTION FOR FIRESTORE & REALTIME DB!) =================

    private fun sanitizeEmailKey(email: String): String {
        return email.trim().lowercase(Locale.ENGLISH)
            .replace(".", "_dot_")
            .replace("@", "_at_")
            .replace(Regex("[^a-z0-9_]"), "_")
    }

    private fun parseEntitlementFromMap(fallbackEmail: String, map: Map<*, *>): UserEntitlement {
        val email = (map["email"] as? String)?.trim()?.lowercase(Locale.ENGLISH).orEmpty().ifBlank { fallbackEmail }
        val tier = (map["tier"] as? String)?.trim()?.uppercase(Locale.ENGLISH).orEmpty().ifBlank { TIER_FREE }
        val exp = (map["expiresAt"] as? Number)?.toLong() ?: 0L
        val by = (map["grantedBy"] as? String) ?: ""
        val note = (map["note"] as? String) ?: ""
        val upd = (map["updatedAt"] as? Number)?.toLong() ?: 0L
        return UserEntitlement(email, tier, exp, by, note, upd)
    }

    private fun addTaskSuccessListener(task: Any, onSuccess: (Any?) -> Unit, onFailure: ((Throwable) -> Unit)? = null) {
        try {
            val onSuccCls = Class.forName("com.google.android.gms.tasks.OnSuccessListener")
            val proxy = Proxy.newProxyInstance(onSuccCls.classLoader, arrayOf(onSuccCls), InvocationHandler { _, method, args ->
                if (method.name == "onSuccess") {
                    onSuccess(args?.firstOrNull())
                }
                null
            })
            task.javaClass.getMethod("addOnSuccessListener", onSuccCls).invoke(task, proxy)

            if (onFailure != null) {
                val onFailCls = Class.forName("com.google.android.gms.tasks.OnFailureListener")
                val failProxy = Proxy.newProxyInstance(onFailCls.classLoader, arrayOf(onFailCls), InvocationHandler { _, method, args ->
                    if (method.name == "onFailure") {
                        val ex = (args?.firstOrNull() as? Throwable) ?: RuntimeException("Cloud error")
                        onFailure(ex)
                    }
                    null
                })
                task.javaClass.getMethod("addOnFailureListener", onFailCls).invoke(task, failProxy)
            }
        } catch (t: Throwable) {
            onFailure?.invoke(t)
        }
    }

    /**
     * Pulls the currently signed-in user's Premium status from Firebase Firestore or Realtime DB!
     */
    fun syncFromCloud(ctx: Context, onDone: ((UserEntitlement) -> Unit)? = null) {
        val email = currentUserEmail()
        if (email.isBlank()) {
            onDone?.invoke(getLocalEntitlement(ctx))
            return
        }
        val key = sanitizeEmailKey(email)
        val appCtx = ctx.applicationContext

        ioExecutor.execute {
            // Try Firestore first
            try {
                val fsCls = Class.forName("com.google.firebase.firestore.FirebaseFirestore")
                val fs = fsCls.getMethod("getInstance").invoke(null)
                val col = fs.javaClass.getMethod("collection", String::class.java).invoke(fs, COLLECTION_PREMIUM)
                val docRef = col.javaClass.getMethod("document", String::class.java).invoke(col, key)
                val getTask = docRef.javaClass.getMethod("get").invoke(docRef)
                addTaskSuccessListener(
                    getTask,
                    onSuccess = { snap ->
                        try {
                            val exists = snap?.javaClass?.getMethod("exists")?.invoke(snap) as? Boolean ?: false
                            if (exists) {
                                val data = snap?.javaClass?.getMethod("getData")?.invoke(snap) as? Map<*, *>
                                if (data != null) {
                                    val ent = parseEntitlementFromMap(email, data)
                                    saveLocalEntitlement(appCtx, ent)
                                    mainHandler.post { onDone?.invoke(getLocalEntitlement(appCtx)) }
                                    return@addTaskSuccessListener
                                }
                            }
                            saveLocalEntitlement(appCtx, UserEntitlement(email, TIER_FREE, 0L))
                            mainHandler.post { onDone?.invoke(getLocalEntitlement(appCtx)) }
                        } catch (_: Throwable) {
                            mainHandler.post { onDone?.invoke(getLocalEntitlement(appCtx)) }
                        }
                    },
                    onFailure = {
                        mainHandler.post { onDone?.invoke(getLocalEntitlement(appCtx)) }
                    }
                )
                return@execute
            } catch (_: Throwable) {
            }

            // Fallback: Firebase Realtime Database
            try {
                val dbCls = Class.forName("com.google.firebase.database.FirebaseDatabase")
                val db = dbCls.getMethod("getInstance").invoke(null)
                val rootRef = db.javaClass.getMethod("getReference", String::class.java).invoke(db, COLLECTION_PREMIUM)
                val childRef = rootRef.javaClass.getMethod("child", String::class.java).invoke(rootRef, key)
                val getTask = childRef.javaClass.getMethod("get").invoke(childRef)
                addTaskSuccessListener(
                    getTask,
                    onSuccess = { snap ->
                        try {
                            val map = snap?.javaClass?.getMethod("getValue")?.invoke(snap) as? Map<*, *>
                            if (map != null) {
                                val ent = parseEntitlementFromMap(email, map)
                                saveLocalEntitlement(appCtx, ent)
                            } else {
                                saveLocalEntitlement(appCtx, UserEntitlement(email, TIER_FREE, 0L))
                            }
                        } catch (_: Throwable) {
                        }
                        mainHandler.post { onDone?.invoke(getLocalEntitlement(appCtx)) }
                    },
                    onFailure = {
                        mainHandler.post { onDone?.invoke(getLocalEntitlement(appCtx)) }
                    }
                )
                return@execute
            } catch (_: Throwable) {
                mainHandler.post { onDone?.invoke(getLocalEntitlement(appCtx)) }
            }
        }
    }

    /**
     * Admin Cloud Grant: Grants or revokes ANY user's Premium tier by Gmail directly in Firebase!
     */
    fun adminGrantPremiumToUser(
        ctx: Context,
        targetEmailRaw: String,
        tier: String,
        daysOverride: Int? = null,
        note: String = "",
        onComplete: (Boolean, String) -> Unit
    ) {
        if (!isAdminUser()) {
            onComplete(false, "Admin access required")
            return
        }
        val targetEmail = targetEmailRaw.trim().lowercase(Locale.ENGLISH)
        if (!targetEmail.contains("@") || targetEmail.length < 5) {
            onComplete(false, "Enter a valid Gmail address")
            return
        }

        val now = System.currentTimeMillis()
        val days = daysOverride ?: when (tier) {
            TIER_BASIC -> 30
            TIER_PRO_MONTHLY -> 30
            TIER_PRO_YEARLY -> 365
            else -> 0
        }
        val expiresAt = if (tier == TIER_FREE || tier == TIER_PRO_LIFETIME || days <= 0) {
            0L
        } else {
            now + days.toLong() * 86_400_000L
        }

        val payload = HashMap<String, Any>().apply {
            put("email", targetEmail)
            put("tier", tier)
            put("expiresAt", expiresAt)
            put("grantedBy", currentUserEmail().ifBlank { "admin" })
            put("note", note.trim())
            put("updatedAt", now)
        }
        val key = sanitizeEmailKey(targetEmail)
        val appCtx = ctx.applicationContext

        // Also update local cache immediately if admin is modifying own email
        if (targetEmail == currentUserEmail()) {
            saveLocalEntitlement(appCtx, UserEntitlement(targetEmail, tier, expiresAt, currentUserEmail(), note, now))
        }

        ioExecutor.execute {
            // Try Firestore
            try {
                val fsCls = Class.forName("com.google.firebase.firestore.FirebaseFirestore")
                val fs = fsCls.getMethod("getInstance").invoke(null)
                val col = fs.javaClass.getMethod("collection", String::class.java).invoke(fs, COLLECTION_PREMIUM)
                val docRef = col.javaClass.getMethod("document", String::class.java).invoke(col, key)
                val setTask = docRef.javaClass.getMethod("set", Any::class.java).invoke(docRef, payload)
                addTaskSuccessListener(
                    setTask,
                    onSuccess = {
                        val msg = if (tier == TIER_FREE) "Revoked premium for $targetEmail"
                        else "Granted ${getTierShortBadge(tier)} to $targetEmail!"
                        mainHandler.post { onComplete(true, msg) }
                    },
                    onFailure = { ex ->
                        mainHandler.post { onComplete(false, "Cloud save failed: ${ex.message}") }
                    }
                )
                return@execute
            } catch (_: Throwable) {
            }

            // Fallback: Realtime DB
            try {
                val dbCls = Class.forName("com.google.firebase.database.FirebaseDatabase")
                val db = dbCls.getMethod("getInstance").invoke(null)
                val rootRef = db.javaClass.getMethod("getReference", String::class.java).invoke(db, COLLECTION_PREMIUM)
                val childRef = rootRef.javaClass.getMethod("child", String::class.java).invoke(rootRef, key)
                val setTask = childRef.javaClass.getMethod("setValue", Any::class.java).invoke(childRef, payload)
                addTaskSuccessListener(
                    setTask,
                    onSuccess = {
                        val msg = if (tier == TIER_FREE) "Revoked premium for $targetEmail"
                        else "Granted ${getTierShortBadge(tier)} to $targetEmail!"
                        mainHandler.post { onComplete(true, msg) }
                    },
                    onFailure = { ex ->
                        mainHandler.post { onComplete(false, "DB save failed: ${ex.message}") }
                    }
                )
                return@execute
            } catch (t: Throwable) {
                mainHandler.post { onComplete(false, "Firebase DB unavailable: ${t.message}") }
            }
        }
    }

    fun adminFetchAllPremiumUsers(onLoaded: (List<UserEntitlement>) -> Unit) {
        if (!isAdminUser()) {
            onLoaded(emptyList())
            return
        }
        ioExecutor.execute {
            // Try Firestore
            try {
                val fsCls = Class.forName("com.google.firebase.firestore.FirebaseFirestore")
                val fs = fsCls.getMethod("getInstance").invoke(null)
                val col = fs.javaClass.getMethod("collection", String::class.java).invoke(fs, COLLECTION_PREMIUM)
                val getTask = col.javaClass.getMethod("get").invoke(col)
                addTaskSuccessListener(
                    getTask,
                    onSuccess = { querySnap ->
                        val out = mutableListOf<UserEntitlement>()
                        try {
                            val docs = querySnap?.javaClass?.getMethod("getDocuments")?.invoke(querySnap) as? List<*>
                            docs?.forEach { doc ->
                                val map = doc?.javaClass?.getMethod("getData")?.invoke(doc) as? Map<*, *>
                                if (map != null) {
                                    val ent = parseEntitlementFromMap("", map)
                                    if (ent.email.isNotBlank() && ent.tier != TIER_FREE) out.add(ent)
                                }
                            }
                        } catch (_: Throwable) {
                        }
                        mainHandler.post { onLoaded(out.sortedByDescending { it.updatedAt }) }
                    },
                    onFailure = { mainHandler.post { onLoaded(emptyList()) } }
                )
                return@execute
            } catch (_: Throwable) {
            }

            // Fallback: Realtime DB
            try {
                val dbCls = Class.forName("com.google.firebase.database.FirebaseDatabase")
                val db = dbCls.getMethod("getInstance").invoke(null)
                val rootRef = db.javaClass.getMethod("getReference", String::class.java).invoke(db, COLLECTION_PREMIUM)
                val getTask = rootRef.javaClass.getMethod("get").invoke(rootRef)
                addTaskSuccessListener(
                    getTask,
                    onSuccess = { snap ->
                        val out = mutableListOf<UserEntitlement>()
                        try {
                            val children = snap?.javaClass?.getMethod("getChildren")?.invoke(snap) as? Iterable<*>
                            children?.forEach { ch ->
                                val map = ch?.javaClass?.getMethod("getValue")?.invoke(ch) as? Map<*, *>
                                if (map != null) {
                                    val ent = parseEntitlementFromMap("", map)
                                    if (ent.email.isNotBlank() && ent.tier != TIER_FREE) out.add(ent)
                                }
                            }
                        } catch (_: Throwable) {
                        }
                        mainHandler.post { onLoaded(out.sortedByDescending { it.updatedAt }) }
                    },
                    onFailure = { mainHandler.post { onLoaded(emptyList()) } }
                )
                return@execute
            } catch (_: Throwable) {
                mainHandler.post { onLoaded(emptyList()) }
            }
        }
    }

    // ================= SLEEK UPGRADE PROMPT & FULL-SCREEN PREMIUM PLANS OVERLAY =================

    fun showUpgradePromptDialog(
        activity: Activity,
        featureTitle: String,
        reason: String,
        recommendedTier: String = TIER_PRO_MONTHLY,
        onOpenPlans: (() -> Unit)? = null
    ) {
        AlertDialog.Builder(activity)
            .setTitle("Unlock $featureTitle")
            .setMessage(reason)
            .setPositiveButton("View Plans (${if (recommendedTier == TIER_BASIC) "from ₹49" else "from ₹99"})") { _, _ ->
                if (onOpenPlans != null) onOpenPlans()
                else openPremiumPlansDialog(activity)
            }
            .setNegativeButton("Later", null)
            .show()
    }

    fun openPremiumPlansDialog(activity: Activity, onPlanRefreshed: (() -> Unit)? = null) {
        val d = activity.resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#040915"))
            setPadding(px(14), px(14), px(14), px(18))
        }

        // Current Plan Status Hero Banner
        val ent = getLocalEntitlement(activity)
        val activeLabel = getTierDisplayLabel(activity)
        val activeWidgets = countActiveNovaWidgets(activity, force = true)
        val maxWidgets = getMaxHomeWidgets(activity)
        val slotsStr = if (maxWidgets >= 999) "$activeWidgets / Unlimited Widgets" else "$activeWidgets / $maxWidgets Home Widgets"
        val expStr = when {
            isAdminUser() && getAdminPreviewOverride(activity) == "real" -> "Founder Admin — All Features Unlocked Forever"
            ent.tier == TIER_PRO_LIFETIME -> "Lifetime VIP — Never Expires"
            ent.expiresAt > System.currentTimeMillis() -> {
                val daysLeft = ((ent.expiresAt - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(1L)
                "Active • $daysLeft days remaining (until ${SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(Date(ent.expiresAt))})"
            }
            else -> "Free Tier • Max 3 widgets • NOVAPULSE watermark"
        }

        val statusCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FF102446"), Color.parseColor("#FF060E1F"))
            ).apply {
                cornerRadius = px(18).toFloat()
                setStroke(px(1), Color.parseColor("#AAFACC15"))
            }
            setPadding(px(14), px(13), px(14), px(13))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = px(12)
            }
        }
        statusCard.addView(TextView(activity).apply {
            text = "ACTIVE PLAN: $activeLabel"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 14f; setTypeface(null, Typeface.BOLD)
        })
        statusCard.addView(TextView(activity).apply {
            text = "$expStr\n$slotsStr"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11.2f; setPadding(0, px(4), 0, px(8))
        })

        val btnRefreshPlan = TextView(activity).apply {
            text = "Refresh Cloud Plan Status"
            setTextColor(Color.parseColor("#040915"))
            textSize = 11.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#7DD3FC"))
            ).apply { cornerRadius = px(12).toFloat() }
            setPadding(px(12), px(8), px(12), px(8))
            setOnClickListener {
                syncFromCloud(activity) { updated ->
                    Toast.makeText(activity, "Synced! Active plan: ${getTierDisplayLabel(activity)}", Toast.LENGTH_SHORT).show()
                    onPlanRefreshed?.invoke()
                }
            }
        }
        statusCard.addView(btnRefreshPlan)
        root.addView(statusCard)

        // All 4 Sleek Plan Cards (₹49 / ₹99 / ₹499 / ₹9999)
        val userEmail = currentUserEmail().ifBlank { "Sign in with Gmail" }
        for (plan in ALL_PLANS) {
            val accCol = Color.parseColor(plan.accentHex)
            val isCurrent = getEffectiveTier(activity) == plan.tierId
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#FF0B1426"), Color.parseColor("#FF04070F"))
                ).apply {
                    cornerRadius = px(18).toFloat()
                    setStroke(px(if (isCurrent) 2 else 1), accCol)
                }
                setPadding(px(14), px(13), px(14), px(13))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = px(10)
                }
            }

            val top = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val titleCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            titleCol.addView(TextView(activity).apply {
                text = plan.title
                setTextColor(Color.WHITE); textSize = 14.5f; setTypeface(null, Typeface.BOLD)
            })
            titleCol.addView(TextView(activity).apply {
                text = plan.priceLabel
                setTextColor(accCol); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
            })

            val badge = TextView(activity).apply {
                text = if (isCurrent) "ACTIVE" else plan.badgeText
                setTextColor(NovaWidgetEffectsEngine.contrastTextOn(accCol))
                textSize = 9.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply { cornerRadius = px(10).toFloat(); setColor(accCol) }
                setPadding(px(9), px(4), px(9), px(4))
            }
            top.addView(titleCol); top.addView(badge)
            card.addView(top)

            for (hLine in plan.highlights) {
                card.addView(TextView(activity).apply {
                    text = "•  $hLine"
                    setTextColor(Color.parseColor("#E2E8F0"))
                    textSize = 11.2f; setPadding(0, px(4), 0, 0)
                })
            }

            if (!isCurrent) {
                val btnReq = TextView(activity).apply {
                    text = "Activate ${plan.title} (${plan.priceLabel})"
                    setTextColor(NovaWidgetEffectsEngine.contrastTextOn(accCol))
                    textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                    background = GradientDrawable().apply { cornerRadius = px(13).toFloat(); setColor(accCol) }
                    setPadding(px(12), px(10), px(12), px(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = px(10)
                    }
                    setOnClickListener {
                        val reqText = "NovaPulse Premium Activation Request\nGmail: $userEmail\nPlan: ${plan.title} (${plan.priceLabel})"
                        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("NovaPulse Premium Request", reqText))
                        try {
                            val mailIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:moharshad687@gmail.com")).apply {
                                putExtra(Intent.EXTRA_SUBJECT, "NovaPulse Premium: ${plan.title}")
                                putExtra(Intent.EXTRA_TEXT, reqText)
                            }
                            activity.startActivity(mailIntent)
                        } catch (_: Throwable) {
                        }
                        Toast.makeText(activity, "Request copied! Send to Admin (moharshad687@gmail.com) for instant activation.", Toast.LENGTH_LONG).show()
                    }
                }
                card.addView(btnReq)
            }
            root.addView(card)
        }

        val scroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(root)
        }

        AlertDialog.Builder(activity)
            .setTitle("NovaPulse Premium Plans")
            .setView(scroll)
            .setNegativeButton("Close", null)
            .show()
    }

    // ================= FULL-SCREEN ADMIN PREMIUM ACCESS MANAGER OVERLAY =================

    fun buildAdminPremiumManagerOverlay(
        activity: Activity,
        rootFrame: FrameLayout,
        insertBefore: View,
        makeBackBtn: (() -> Unit) -> View,
        onPremiumChanged: () -> Unit,
        onClose: () -> Unit
    ): Pair<FrameLayout, () -> Unit> {
        val d = activity.resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()

        var selectedTier = TIER_PRO_MONTHLY

        val overlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#FF030815"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        val outerCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setPadding(px(14), px(42), px(14), px(14))
        }

        // Top Bar
        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(48))
        }
        val titleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = px(10) }
        }
        titleCol.addView(TextView(activity).apply {
            text = "Admin Premium Manager"
            setTextColor(Color.parseColor("#FDE047")); textSize = 18f; setTypeface(null, Typeface.BOLD)
        })
        titleCol.addView(TextView(activity).apply {
            text = "Grant / Extend / Revoke User Subscriptions Live"
            setTextColor(Color.parseColor("#94A3B8")); textSize = 10.5f
        })
        topRow.addView(makeBackBtn(onClose))
        topRow.addView(titleCol)
        outerCol.addView(topRow)

        val scroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = px(10) }
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val content = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

        // CARD 1: Grant Premium to Any Gmail User
        val grantCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#E60D1E3B"), Color.parseColor("#E6050B18"))
            ).apply {
                cornerRadius = px(18).toFloat()
                setStroke(px(1), Color.parseColor("#99FACC15"))
            }
            setPadding(px(14), px(14), px(14), px(14))
        }
        grantCard.addView(TextView(activity).apply {
            text = "GRANT / UPDATE USER PREMIUM"
            setTextColor(Color.parseColor("#FDE047")); textSize = 11.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
        })

        val etEmail = EditText(activity).apply {
            hint = "Enter user Gmail (e.g. student@gmail.com)"
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE); textSize = 13.5f; setSingleLine(true)
            background = GradientDrawable().apply {
                cornerRadius = px(12).toFloat(); setColor(Color.parseColor("#CC050A15")); setStroke(px(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(px(12), px(10), px(12), px(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(10) }
        }
        grantCard.addView(etEmail)

        // 5 Plan Selector Chips
        val tierOptions = listOf(
            TIER_BASIC to "BASIC ₹49",
            TIER_PRO_MONTHLY to "PRO ₹99",
            TIER_PRO_YEARLY to "1YR ₹499",
            TIER_PRO_LIFETIME to "LIFE ₹9999",
            TIER_FREE to "REVOKE"
        )
        val tierRow1 = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(10) }
        }
        val tierRow2 = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(6) }
        }
        val tierBtns = LinkedHashMap<String, TextView>()
        fun syncTierChips() {
            for ((tid, tv) in tierBtns) {
                val sel = tid == selectedTier
                tv.setTextColor(if (sel) Color.parseColor("#040812") else Color.WHITE)
                tv.background = GradientDrawable().apply {
                    cornerRadius = px(10).toFloat()
                    if (sel) {
                        setColor(Color.parseColor(if (tid == TIER_FREE) "#F87171" else "#FACC15"))
                    } else {
                        setColor(Color.parseColor("#CC071225"))
                        setStroke(px(1), Color.parseColor("#4438BDF8"))
                    }
                }
            }
        }
        tierOptions.forEachIndexed { idx, (tid, lbl) ->
            val tv = TextView(activity).apply {
                text = lbl; textSize = 10.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(px(6), px(9), px(6), px(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = px(6) }
                setOnClickListener { selectedTier = tid; syncTierChips() }
            }
            tierBtns[tid] = tv
            if (idx < 3) tierRow1.addView(tv) else tierRow2.addView(tv)
        }
        syncTierChips()
        grantCard.addView(tierRow1)
        grantCard.addView(tierRow2)

        val optRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(10) }
        }
        val etDays = EditText(activity).apply {
            hint = "Custom Days (opt)"
            setHintTextColor(Color.parseColor("#64748B")); setTextColor(Color.WHITE); textSize = 12f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = px(10).toFloat(); setColor(Color.parseColor("#CC050A15")); setStroke(px(1), Color.parseColor("#3338BDF8")) }
            setPadding(px(10), px(8), px(10), px(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = px(6) }
        }
        val etNote = EditText(activity).apply {
            hint = "Note (e.g. UPI Paid)"
            setHintTextColor(Color.parseColor("#64748B")); setTextColor(Color.WHITE); textSize = 12f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = px(10).toFloat(); setColor(Color.parseColor("#CC050A15")); setStroke(px(1), Color.parseColor("#3338BDF8")) }
            setPadding(px(10), px(8), px(10), px(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f)
        }
        optRow.addView(etDays); optRow.addView(etNote)
        grantCard.addView(optRow)

        val usersListContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(6) }
        }
        val tvListCount = TextView(activity).apply {
            text = "ACTIVE PREMIUM USERS (Loading...)"
            setTextColor(Color.parseColor("#7DD3FC")); textSize = 11.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
            setPadding(px(4), px(16), 0, px(6))
        }

        fun reloadUsersList() {
            tvListCount.text = "ACTIVE PREMIUM USERS (Syncing...)"
            adminFetchAllPremiumUsers { list ->
                tvListCount.text = "ACTIVE PREMIUM USERS (${list.size})"
                usersListContainer.removeAllViews()
                if (list.isEmpty()) {
                    usersListContainer.addView(TextView(activity).apply {
                        text = "No users granted yet. Enter a Gmail above and tap Grant Plan!"
                        setTextColor(Color.parseColor("#94A3B8")); textSize = 12f; setPadding(px(6), px(10), px(6), px(10))
                    })
                    return@adminFetchAllPremiumUsers
                }
                val dateFmt = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH)
                for (u in list) {
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = px(14).toFloat(); setColor(Color.parseColor("#CC071225")); setStroke(px(1), Color.parseColor("#4438BDF8"))
                        }
                        setPadding(px(12), px(10), px(10), px(10))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = px(8) }
                    }
                    val info = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = px(8) }
                    }
                    info.addView(TextView(activity).apply {
                        text = u.email
                        setTextColor(Color.WHITE); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    })
                    val expTxt = if (u.tier == TIER_PRO_LIFETIME || u.expiresAt <= 0L) "Lifetime" else {
                        val dLeft = ((u.expiresAt - System.currentTimeMillis()) / 86_400_000L)
                        if (dLeft <= 0L) "EXPIRED" else "${dLeft}d left (${dateFmt.format(Date(u.expiresAt))})"
                    }
                    val noteSuffix = if (u.note.isNotBlank()) " • ${u.note}" else ""
                    info.addView(TextView(activity).apply {
                        text = "${getTierShortBadge(u.tier)} • $expTxt$noteSuffix"
                        setTextColor(Color.parseColor(if (expTxt == "EXPIRED") "#F87171" else "#7DD3FC"))
                        textSize = 10.5f; setPadding(0, px(2), 0, 0)
                    })

                    val btnExt = TextView(activity).apply {
                        text = "+30d"
                        setTextColor(Color.parseColor("#040915")); textSize = 10f; setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply { cornerRadius = px(10).toFloat(); setColor(Color.parseColor("#34D399")) }
                        setPadding(px(9), px(6), px(9), px(6))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = px(6) }
                        setOnClickListener {
                            adminGrantPremiumToUser(activity, u.email, u.tier, 30, u.note) { _, msg ->
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                reloadUsersList()
                            }
                        }
                    }
                    val btnRev = TextView(activity).apply {
                        text = "Revoke"
                        setTextColor(Color.parseColor("#FCA5A5")); textSize = 10f; setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply { cornerRadius = px(10).toFloat(); setColor(Color.parseColor("#3B1219")); setStroke(px(1), Color.parseColor("#88F87171")) }
                        setPadding(px(9), px(6), px(9), px(6))
                        setOnClickListener {
                            adminGrantPremiumToUser(activity, u.email, TIER_FREE, 0, "Revoked") { _, msg ->
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                reloadUsersList()
                                onPremiumChanged()
                            }
                        }
                    }
                    row.addView(info)
                    if (u.tier != TIER_PRO_LIFETIME) row.addView(btnExt)
                    row.addView(btnRev)
                    usersListContainer.addView(row)
                }
            }
        }

        val btnGrant = TextView(activity).apply {
            text = "Apply Plan to User (Instant Cloud Sync)"
            setTextColor(Color.parseColor("#040915")); textSize = 13f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"))
            ).apply { cornerRadius = px(14).toFloat() }
            setPadding(px(14), px(12), px(14), px(12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(12) }
            setOnClickListener {
                val customDays = etDays.text.toString().trim().toIntOrNull()
                adminGrantPremiumToUser(
                    ctx = activity,
                    targetEmailRaw = etEmail.text.toString(),
                    tier = selectedTier,
                    daysOverride = customDays,
                    note = etNote.text.toString()
                ) { ok, msg ->
                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                    if (ok) {
                        etEmail.setText(""); etDays.setText(""); etNote.setText("")
                        reloadUsersList()
                        onPremiumChanged()
                    }
                }
            }
        }
        grantCard.addView(btnGrant)
        content.addView(grantCard)

        // CARD 2: Admin Self-Test Preview Switcher (Test Free / Basic / Pro / Admin VIP cleanly!)
        val testCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = px(16).toFloat(); setColor(Color.parseColor("#CC08152C")); setStroke(px(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(px(12), px(11), px(12), px(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(12) }
        }
        testCard.addView(TextView(activity).apply {
            text = "ADMIN TEST PREVIEW MODE (YOUR ACCOUNT IS ALWAYS ALL-UNLOCKED)"
            setTextColor(Color.parseColor("#7DD3FC")); textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
        })
        val pRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(8) }
        }
        val pModes = listOf("real" to "ADMIN ALL", TIER_FREE to "Test Free", TIER_BASIC to "Test Basic", TIER_PRO_MONTHLY to "Test Pro")
        val pBtns = LinkedHashMap<String, TextView>()
        fun syncPreviewBtns() {
            val curM = getAdminPreviewOverride(activity)
            for ((k, tv) in pBtns) {
                val sel = k == curM
                tv.setTextColor(if (sel) Color.parseColor("#040812") else Color.WHITE)
                tv.background = GradientDrawable().apply {
                    cornerRadius = px(9).toFloat()
                    setColor(if (sel) Color.parseColor("#38BDF8") else Color.parseColor("#1AFFFFFF"))
                }
            }
        }
        for ((k, lbl) in pModes) {
            val tv = TextView(activity).apply {
                text = lbl; textSize = 10f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(px(4), px(8), px(4), px(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = px(5) }
                setOnClickListener {
                    setAdminPreviewOverride(activity, k)
                    syncPreviewBtns()
                    onPremiumChanged()
                    Toast.makeText(activity, "Previewing as: $lbl", Toast.LENGTH_SHORT).show()
                }
            }
            pBtns[k] = tv; pRow.addView(tv)
        }
        syncPreviewBtns()
        testCard.addView(pRow)
        content.addView(testCard)

        content.addView(tvListCount)
        content.addView(usersListContainer)
        scroll.addView(content)
        outerCol.addView(scroll)
        overlay.addView(outerCol)

        val idx = rootFrame.indexOfChild(insertBefore).coerceAtLeast(0)
        rootFrame.addView(overlay, idx)
        return overlay to {
            syncPreviewBtns()
            reloadUsersList()
        }
    }
}
