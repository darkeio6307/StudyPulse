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
import android.graphics.ColorFilter
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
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
            badgeText = "CUSTOMIZE+",
            accentHex = "#38BDF8",
            highlights = listOf(
                "Unlock Full Widget Customization (Customization Lock OFF)",
                "360° Color Wheel, Pro Palettes, Glass Sliders & Visual FX",
                "Custom BG Photos, Animated GIF & Video Polaroid",
                "Edit Widget Logos, ID Card, Text & Hide/Custom Watermark",
                "Up to 5 Active Home Screen Widgets (vs 3 Free)"
            )
        ),
        PlanSpec(
            tierId = TIER_PRO_MONTHLY,
            title = "NovaPulse Pro",
            priceLabel = "₹99 / month",
            durationDays = 30,
            maxWidgets = 999,
            badgeText = "MOST POPULAR",
            accentHex = "#FACC15",
            highlights = listOf(
                "Everything in Basic + UNLIMITED Home Screen Widgets",
                "Brushed-Gold Metal VIP Finish on ALL 36 Widgets",
                "Download Music (Save MP3 directly to phone storage)",
                "All 36 Flagship Widgets + Full Studio Customization"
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
                "Full Pro & Customization access for 12 months (₹41/mo)",
                "Unlimited Widgets + Brushed-Gold VIP Finish (All 36) + Save MP3",
                "Custom Watermark + Animated Video/GIF Polaroid",
                "Priority Cloud Sync & Future Flagship Widgets"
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
                "Permanent Unlimited Access to all current & future features",
                "Permanent Brushed-Gold Metal VIP Finish on ALL 36 Widgets",
                "Full Customization, Save MP3 & Custom Branding forever"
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

    // ALL 36 widgets are free to add; Customization Lock protects editing, custom media, color studio & branding!
    fun getRequiredTierForWidget(widgetId: String): String = TIER_FREE

    fun canUseWidget(ctx: Context, widgetId: String): Boolean = true

    fun canCustomizeWidgets(ctx: Context): Boolean = hasBasicAccess(ctx)
    fun canUseCustomMediaOnWidgets(ctx: Context): Boolean = hasBasicAccess(ctx)
    fun canCustomizeWatermark(ctx: Context): Boolean = hasBasicAccess(ctx)
    fun canDownloadMusic(ctx: Context): Boolean = hasProAccess(ctx)

    // ================= PRO VIP BRUSHED-GOLD METAL EDITION (ALL 36 WIDGETS!) =================

    val GOLD_BRIGHT: Int = Color.parseColor("#FEF9C3")
    val GOLD_LIGHT: Int = Color.parseColor("#FDE047")
    val GOLD_MID: Int = Color.parseColor("#EAB308")
    val GOLD_WARM: Int = Color.parseColor("#CA8A04")
    val GOLD_DEEP: Int = Color.parseColor("#854D0E")
    val GOLD_ACCENT_SOFT: Int = Color.parseColor("#FEF08A")

    /** Pro users get the full Brushed-Gold Metal VIP Edition on ALL 36 widgets by default (toggleable 1-tap in Studio). */
    fun isProGoldEditionEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean("pro_gold_all_widgets", true)

    fun setProGoldEditionEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean("pro_gold_all_widgets", enabled).apply()
    }

    fun isProGoldActive(ctx: Context): Boolean =
        hasProAccess(ctx) && isProGoldEditionEnabled(ctx)

    /**
     * Draws the signature ID-Card-grade Brushed-Gold Metal VIP interior finish inside ANY widget card:
     * - Obsidian-gold ambient metallic sheen
     * - Delicate golden micro-circuit traces + glowing nodes (proportionally scaled to 4x1, 4x2, 2x2 or circle)
     * - Inner luxury brushed-gold hairline frame lifted safely above the bottom micro-watermark (zero overlap!)
     * - 4 golden corner micro-rivets on rounded cards (or concentric gold bezel halo on circular watch dials)
     */
    fun drawProGoldInnerFinish(
        canvas: Canvas,
        rect: RectF,
        radius: Float,
        customClipPath: Path? = null,
        hasWatermark: Boolean = false
    ) {
        val w = rect.width()
        val h = rect.height()
        if (w < 60f || h < 60f) return
        val m = minOf(w, h)
        val isCircle = customClipPath != null && radius >= m * 0.45f

        // 1. Deep Obsidian-Gold ambient metallic gradient finish
        canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(
                    Color.argb(62, 250, 204, 21),
                    Color.argb(14, 12, 14, 22),
                    Color.argb(44, 180, 83, 9)
                ),
                floatArrayOf(0f, 0.50f, 1f),
                Shader.TileMode.CLAMP
            )
        })

        // 2. Subtle golden micro-circuit traces + glowing nodes in quiet bottom-right zone
        if (w >= 140f && h >= 110f && !isCircle) {
            val traceW = (m * 0.0032f).coerceIn(1.2f, 2.2f)
            val traceP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                this.strokeWidth = traceW
                this.color = Color.argb(36, 253, 224, 71)
            }
            val nodeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.FILL
                this.color = Color.argb(56, 253, 224, 71)
            }
            val t1 = Path().apply {
                moveTo(rect.left + w * 0.62f, rect.top + h * 0.80f)
                lineTo(rect.left + w * 0.71f, rect.top + h * 0.69f)
                lineTo(rect.left + w * 0.71f, rect.top + h * 0.55f)
                lineTo(rect.left + w * 0.82f, rect.top + h * 0.44f)
            }
            val t2 = Path().apply {
                moveTo(rect.left + w * 0.74f, rect.top + h * 0.80f)
                lineTo(rect.left + w * 0.82f, rect.top + h * 0.70f)
                lineTo(rect.left + w * 0.91f, rect.top + h * 0.70f)
            }
            val t3 = Path().apply {
                moveTo(rect.left + w * 0.52f, rect.top + h * 0.80f)
                lineTo(rect.left + w * 0.59f, rect.top + h * 0.71f)
                lineTo(rect.left + w * 0.59f, rect.top + h * 0.61f)
            }
            canvas.drawPath(t1, traceP)
            canvas.drawPath(t2, traceP)
            canvas.drawPath(t3, traceP)
            val nR = (m * 0.0056f).coerceIn(2.0f, 3.6f)
            canvas.drawCircle(rect.left + w * 0.82f, rect.top + h * 0.44f, nR, nodeP)
            canvas.drawCircle(rect.left + w * 0.91f, rect.top + h * 0.70f, nR, nodeP)
            canvas.drawCircle(rect.left + w * 0.59f, rect.top + h * 0.61f, nR * 0.88f, nodeP)
        }

        // 3. Soft warm golden corner aura in top-left
        val auraR = maxOf(w, h) * 0.36f
        canvas.drawCircle(rect.left + w * 0.16f, rect.top + h * 0.22f, auraR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = RadialGradient(
                rect.left + w * 0.16f, rect.top + h * 0.22f, auraR,
                Color.argb(46, 250, 204, 21),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        })

        // 4. Inner luxury brushed-gold metallic hairline frame + corner micro-rivets
        val frameStroke = (m * 0.0034f).coerceIn(1.3f, 2.2f)
        if (isCircle) {
            val insetR = (m / 2f) - (m * 0.032f).coerceIn(6f, 16f)
            if (insetR > 20f) {
                canvas.drawCircle(rect.centerX(), rect.centerY(), insetR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    this.strokeWidth = frameStroke
                    this.shader = LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        intArrayOf(GOLD_LIGHT, Color.argb(85, 255, 255, 255), GOLD_MID, GOLD_DEEP),
                        floatArrayOf(0f, 0.35f, 0.72f, 1f),
                        Shader.TileMode.CLAMP
                    )
                })
            }
        } else if (customClipPath == null && w >= 120f && h >= 100f) {
            val insetSide = (m * 0.036f).coerceIn(6f, 20f)
            val insetTop = (m * 0.036f).coerceIn(6f, 20f)
            val insetBot = if (hasWatermark) (m * 0.062f).coerceIn(14f, 34f) else insetTop
            val innerR = RectF(
                rect.left + insetSide,
                rect.top + insetTop,
                rect.right - insetSide,
                rect.bottom - insetBot
            )
            if (innerR.width() > 40f && innerR.height() > 40f) {
                val inRad = (radius - insetSide * 0.62f).coerceAtLeast(8f)
                canvas.drawRoundRect(innerR, inRad, inRad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    this.strokeWidth = frameStroke
                    this.shader = LinearGradient(
                        innerR.left, innerR.top, innerR.right, innerR.bottom,
                        intArrayOf(GOLD_LIGHT, Color.argb(80, 255, 255, 255), GOLD_MID, GOLD_DEEP),
                        floatArrayOf(0f, 0.34f, 0.72f, 1f),
                        Shader.TileMode.CLAMP
                    )
                })
                // Subtle golden corner micro-rivets on spacious cards
                if (w >= 200f && h >= 170f) {
                    val rvOff = (m * 0.024f).coerceIn(7f, 14f)
                    val rvR = (m * 0.0055f).coerceIn(1.8f, 3.2f)
                    val rvPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(165, 254, 240, 138) }
                    canvas.drawCircle(innerR.left + rvOff, innerR.top + rvOff, rvR, rvPaint)
                    canvas.drawCircle(innerR.right - rvOff, innerR.top + rvOff, rvR, rvPaint)
                    canvas.drawCircle(innerR.left + rvOff, innerR.bottom - rvOff, rvR, rvPaint)
                    canvas.drawCircle(innerR.right - rvOff, innerR.bottom - rvOff, rvR, rvPaint)
                }
            }
        }
    }

    /**
     * Draws the crisp 4-stop Brushed-Gold Metal outer bevel rim around ANY widget shell!
     */
    fun drawProGoldOuterRim(
        canvas: Canvas,
        rect: RectF,
        radius: Float,
        strokeW: Float,
        customClipPath: Path? = null
    ) {
        val rimP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            this.strokeWidth = strokeW.coerceIn(2.0f, 4.2f)
            this.shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(GOLD_BRIGHT, GOLD_MID, GOLD_DEEP, GOLD_LIGHT),
                floatArrayOf(0f, 0.36f, 0.70f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        if (customClipPath != null) {
            canvas.drawPath(customClipPath, rimP)
        } else {
            canvas.drawRoundRect(rect, radius, radius, rimP)
        }
    }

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

    // ================= RAZOR-SHARP VECTOR GLYPHS & LUXURY GLASS HELPERS =================

    private class PremiumGlyphDrawable(
        private val kind: String,
        private val tintColor: Int,
        private val strokeW: Float = 2.1f
    ) : Drawable() {
        private val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = tintColor
            this.style = Paint.Style.STROKE
            this.strokeCap = Paint.Cap.ROUND
            this.strokeJoin = Paint.Join.ROUND
            this.strokeWidth = strokeW
        }
        private val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = tintColor
            this.style = Paint.Style.FILL
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val side = minOf(b.width(), b.height()).toFloat()
            val sc = side / 24f
            canvas.save()
            canvas.translate(b.left + (b.width() - side) / 2f, b.top + (b.height() - side) / 2f)
            canvas.scale(sc, sc)
            when (kind) {
                "lock" -> {
                    canvas.drawRoundRect(RectF(5f, 10.5f, 19f, 20.5f), 2.5f, 2.5f, strokeP)
                    val arc = Path().apply {
                        moveTo(8f, 10.5f)
                        lineTo(8f, 7.2f)
                        arcTo(RectF(8f, 3.2f, 16f, 11.2f), 180f, 180f, false)
                        lineTo(16f, 10.5f)
                    }
                    canvas.drawPath(arc, strokeP)
                    canvas.drawCircle(12f, 15.2f, 1.35f, fillP)
                }
                "crown" -> {
                    val cr = Path().apply {
                        moveTo(4f, 17.5f)
                        lineTo(3.2f, 8.2f)
                        lineTo(8.5f, 12.2f)
                        lineTo(12f, 5.5f)
                        lineTo(15.5f, 12.2f)
                        lineTo(20.8f, 8.2f)
                        lineTo(20f, 17.5f)
                        close()
                    }
                    canvas.drawPath(cr, fillP)
                    canvas.drawLine(4.5f, 20f, 19.5f, 20f, strokeP)
                }
                "check" -> {
                    val p = Path().apply {
                        moveTo(5.2f, 12.5f)
                        lineTo(10.0f, 17.2f)
                        lineTo(18.8f, 7.2f)
                    }
                    canvas.drawPath(p, strokeP)
                }
                "close" -> {
                    canvas.drawLine(6.5f, 6.5f, 17.5f, 17.5f, strokeP)
                    canvas.drawLine(17.5f, 6.5f, 6.5f, 17.5f, strokeP)
                }
                "sync" -> {
                    canvas.drawArc(RectF(4.5f, 4.5f, 19.5f, 19.5f), -35f, 255f, false, strokeP)
                    val arr = Path().apply {
                        moveTo(16.8f, 4.2f)
                        lineTo(19.6f, 7.6f)
                        lineTo(15.4f, 8.4f)
                    }
                    canvas.drawPath(arr, strokeP)
                }
                "sparkle" -> {
                    val sp = Path().apply {
                        moveTo(12f, 2.5f)
                        lineTo(14.5f, 9.5f)
                        lineTo(21.5f, 12f)
                        lineTo(14.5f, 14.5f)
                        lineTo(12f, 21.5f)
                        lineTo(9.5f, 14.5f)
                        lineTo(2.5f, 12f)
                        lineTo(9.5f, 9.5f)
                        close()
                    }
                    canvas.drawPath(sp, fillP)
                }
            }
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {
            strokeP.alpha = alpha
            fillP.alpha = alpha
        }

        override fun setColorFilter(cf: ColorFilter?) {
            strokeP.colorFilter = cf
            fillP.colorFilter = cf
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private fun makeGlyphView(ctx: Context, kind: String, sizeDp: Int, color: Int, strokeW: Float = 2.2f): ImageView {
        val d = ctx.resources.displayMetrics.density
        val sz = (sizeDp * d).toInt()
        return ImageView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(sz, sz)
            setImageDrawable(PremiumGlyphDrawable(kind, color, strokeW))
        }
    }

    private fun styleFloatingGlassDialog(dlg: AlertDialog, activity: Activity, maxWidthFraction: Float = 0.94f) {
        try {
            dlg.window?.let { win ->
                win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                val dm = activity.resources.displayMetrics
                val lp = win.attributes
                lp.width = (dm.widthPixels * maxWidthFraction).toInt()
                lp.height = WindowManager.LayoutParams.WRAP_CONTENT
                lp.dimAmount = 0.78f
                win.attributes = lp
                win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            }
        } catch (_: Throwable) {
        }
    }

    private class MembershipHeroCardView(
        ctx: Context,
        private val tierTitle: String,
        private val statusSubtitle: String,
        private val emailLabel: String,
        private val slotsVal: String,
        private val customizeVal: String,
        private val brandVal: String,
        private val isVipTier: Boolean,
        private val isBasicTier: Boolean
    ) : View(ctx) {

        private val d = ctx.resources.displayMetrics.density

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val w = MeasureSpec.getSize(widthMeasureSpec)
            val h = (168f * d).toInt()
            setMeasuredDimension(w, h)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val r = 22f * d
            val rect = RectF(1.5f * d, 1.5f * d, w - 1.5f * d, h - 1.5f * d)

            val accLight = when {
                isVipTier -> Color.parseColor("#FEF08A")
                isBasicTier -> Color.parseColor("#7DD3FC")
                else -> Color.parseColor("#94A3B8")
            }
            val accMain = when {
                isVipTier -> Color.parseColor("#EAB308")
                isBasicTier -> Color.parseColor("#38BDF8")
                else -> Color.parseColor("#64748B")
            }
            val accDeep = when {
                isVipTier -> Color.parseColor("#854D0E")
                isBasicTier -> Color.parseColor("#0369A1")
                else -> Color.parseColor("#334155")
            }

            val clip = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clip)

            canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(
                        if (isVipTier) Color.parseColor("#181409") else if (isBasicTier) Color.parseColor("#0A1A32") else Color.parseColor("#0E1422"),
                        Color.parseColor("#070B14"),
                        if (isVipTier) Color.parseColor("#140E05") else Color.parseColor("#050811")
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            })

            canvas.drawCircle(w * 0.86f, h * 0.16f, w * 0.42f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = RadialGradient(
                    w * 0.86f, h * 0.16f, w * 0.42f,
                    Color.argb(if (isVipTier) 64 else 52, Color.red(accMain), Color.green(accMain), Color.blue(accMain)),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            })

            val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(30, Color.red(accLight), Color.green(accLight), Color.blue(accLight))
            }
            val step = 11f * d
            var gx = w * 0.54f
            while (gx < w - 12f * d) {
                var gy = 14f * d
                while (gy < h * 0.55f) {
                    canvas.drawCircle(gx, gy, 1.15f * d, dotP)
                    gy += step
                }
                gx += step
            }

            val beam = Path().apply {
                moveTo(w * 0.62f, 0f); lineTo(w * 0.78f, 0f)
                lineTo(w * 0.46f, h); lineTo(w * 0.30f, h); close()
            }
            canvas.drawPath(beam, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(14, 255, 255, 255)
            })

            val padX = 16f * d
            canvas.drawText("ACTIVE PASS", padX, 24f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = accLight
                this.textSize = 9.5f * d
                this.letterSpacing = 0.18f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })

            val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.textSize = 20f * d
                this.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                this.shader = LinearGradient(padX, 26f * d, w * 0.7f, 52f * d, Color.WHITE, accLight, Shader.TileMode.CLAMP)
            }
            canvas.drawText(tierTitle, padX, 48f * d, titleP)

            canvas.drawText(statusSubtitle, padX, 66f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.parseColor("#CBD5E1")
                this.textSize = 10.8f * d
            })
            if (emailLabel.isNotBlank()) {
                canvas.drawText(emailLabel, padX, 82f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.parseColor("#64748B")
                    this.textSize = 9.5f * d
                    this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                })
            }

            val boxTop = 98f * d
            val boxBot = h - 14f * d
            val gap = 8f * d
            val boxW = (w - padX * 2f - gap * 2f) / 3f
            val metrics = listOf(
                Triple("WIDGET SLOTS", slotsVal, "#38BDF8"),
                Triple("CUSTOMIZATION", customizeVal, if (customizeVal == "UNLOCKED") "#34D399" else "#FBBF24"),
                Triple("WATERMARK", brandVal, "#FDE047")
            )
            val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(155, 3, 7, 16) }
            val boxRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; this.strokeWidth = 1f * d
                this.color = Color.argb(58, Color.red(accLight), Color.green(accLight), Color.blue(accLight))
            }
            val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.parseColor("#64748B"); this.textSize = 7.8f * d
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.CENTER
            }
            val valP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.textSize = 11.2f * d; this.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                this.textAlign = Paint.Align.CENTER
            }
            metrics.forEachIndexed { idx, (lbl, vStr, hex) ->
                val bx = padX + idx * (boxW + gap)
                val br = RectF(bx, boxTop, bx + boxW, boxBot)
                canvas.drawRoundRect(br, 12f * d, 12f * d, boxFill)
                canvas.drawRoundRect(br, 12f * d, 12f * d, boxRim)
                canvas.drawText(lbl, br.centerX(), br.top + 18f * d, lblP)
                valP.color = Color.parseColor(hex)
                canvas.drawText(vStr.take(10), br.centerX(), br.bottom - 13f * d, valP)
            }

            canvas.restore()

            canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                this.strokeWidth = 1.6f * d
                this.shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(accLight, accMain, accDeep, accLight),
                    floatArrayOf(0f, 0.38f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
            })
        }
    }

    fun showWatermarkEditorDialog(activity: Activity, onSaved: () -> Unit) {
        if (!canCustomizeWatermark(activity)) {
            showUpgradePromptDialog(
                activity,
                featureTitle = "Custom Watermark & Branding",
                reason = "Watermark customization is behind Customization Lock on Free plan. Upgrade to Basic (₹49/mo) or Pro (₹99/mo) to remove NOVAPULSE or engrave your own custom brand text on every widget!",
                recommendedTier = TIER_BASIC
            )
            return
        }
        val cur = getWatermarkConfig(activity)
        val d = activity.resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()

        lateinit var dlg: AlertDialog
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FF0B1528"), Color.parseColor("#FF04070F"))
            ).apply {
                cornerRadius = px(26).toFloat()
                setStroke(px(1), Color.parseColor("#8838BDF8"))
            }
            setPadding(px(18), px(18), px(18), px(16))
        }

        val headRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        val iconRing = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(px(36), px(36)).apply { marginEnd = px(10) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.parseColor("#2438BDF8"))
                setStroke(px(1), Color.parseColor("#7738BDF8"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(px(18), px(18), Gravity.CENTER)
                setImageDrawable(PremiumGlyphDrawable("sparkle", Color.parseColor("#7DD3FC")))
            })
        }
        val titleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(activity).apply {
            text = "WIDGET BRANDING"
            setTextColor(Color.parseColor("#38BDF8")); textSize = 9.2f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); letterSpacing = 0.14f
        })
        titleCol.addView(TextView(activity).apply {
            text = "Watermark & Custom Mark"
            setTextColor(Color.WHITE); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
        })
        val btnX = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(px(32), px(32))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1FFFFFFF")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(px(16), px(16), Gravity.CENTER)
                setImageDrawable(PremiumGlyphDrawable("close", Color.parseColor("#CBD5E1"), 2.3f))
            })
            setOnClickListener { dlg.dismiss() }
        }
        headRow.addView(iconRing); headRow.addView(titleCol); headRow.addView(btnX)
        card.addView(headRow)

        val previewBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = px(16).toFloat(); setColor(Color.parseColor("#FF050812"))
                setStroke(px(1), Color.parseColor("#33FFFFFF"))
            }
            setPadding(px(14), px(12), px(14), px(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = px(14) }
        }
        previewBox.addView(TextView(activity).apply {
            text = "LIVE ENGRAVED PREVIEW"
            setTextColor(Color.parseColor("#475569")); textSize = 8.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); letterSpacing = 0.14f
        })
        val tvLiveWm = TextView(activity).apply {
            setTextColor(Color.argb(180, 255, 255, 255)); textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); letterSpacing = 0.24f
            setPadding(0, px(5), 0, 0)
        }
        previewBox.addView(tvLiveWm)
        card.addView(previewBox)

        val cbHide = CheckBox(activity).apply {
            text = "Hide watermark completely on all widgets"
            setTextColor(Color.parseColor("#E2E8F0")); textSize = 12.2f
            isChecked = cur.hideWatermark
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = px(12) }
        }
        val etText = EditText(activity).apply {
            hint = "Custom text (e.g. DARK_EIO, blank = NOVAPULSE)"
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE); textSize = 13.2f; setSingleLine(true)
            setText(cur.customText)
            isEnabled = !cur.hideWatermark
            alpha = if (cur.hideWatermark) 0.45f else 1f
            background = GradientDrawable().apply {
                cornerRadius = px(14).toFloat(); setColor(Color.parseColor("#CC050A14"))
                setStroke(px(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(px(14), px(11), px(14), px(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = px(8) }
        }
        fun syncPreview() {
            tvLiveWm.text = if (cbHide.isChecked) "— HIDDEN (CLEAN EDGE) —"
            else etText.text.toString().trim().ifBlank { "NOVAPULSE" }.uppercase(Locale.ENGLISH).take(18)
        }
        syncPreview()
        cbHide.setOnCheckedChangeListener { _, checked ->
            etText.isEnabled = !checked
            etText.alpha = if (checked) 0.45f else 1f
            syncPreview()
        }
        etText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) { syncPreview() }
            override fun afterTextChanged(s: Editable?) {}
        })
        card.addView(cbHide)
        card.addView(etText)

        val btnRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = px(16) }
        }
        val btnReset = TextView(activity).apply {
            text = "Reset Default"
            setTextColor(Color.parseColor("#94A3B8")); textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = px(14).toFloat(); setColor(Color.parseColor("#18FFFFFF"))
                setStroke(px(1), Color.parseColor("#33FFFFFF"))
            }
            setPadding(px(10), px(12), px(10), px(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f).apply { marginEnd = px(8) }
            setOnClickListener {
                saveWatermarkConfig(activity, WatermarkConfig(false, ""))
                onSaved(); dlg.dismiss()
                Toast.makeText(activity, "Watermark reset to NOVAPULSE", Toast.LENGTH_SHORT).show()
            }
        }
        val btnSave = TextView(activity).apply {
            text = "Save & Apply"
            setTextColor(Color.parseColor("#040812")); textSize = 12.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#FDE047"))
            ).apply { cornerRadius = px(14).toFloat() }
            setPadding(px(12), px(12), px(12), px(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f)
            setOnClickListener {
                saveWatermarkConfig(activity, WatermarkConfig(cbHide.isChecked, etText.text.toString()))
                onSaved(); dlg.dismiss()
                Toast.makeText(activity, "Widget watermark updated!", Toast.LENGTH_SHORT).show()
            }
        }
        btnRow.addView(btnReset); btnRow.addView(btnSave)
        card.addView(btnRow)

        dlg = AlertDialog.Builder(activity).setView(card).create()
        dlg.show()
        styleFloatingGlassDialog(dlg, activity, 0.92f)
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

    // ================= FLAGSHIP OBSIDIAN-GLASS CUSTOMIZATION LOCK & PREMIUM PLANS UI =================

    fun showUpgradePromptDialog(
        activity: Activity,
        featureTitle: String,
        reason: String,
        recommendedTier: String = TIER_BASIC,
        onOpenPlans: (() -> Unit)? = null
    ) {
        val d = activity.resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        val isBasicRec = recommendedTier == TIER_BASIC
        val accentHex = if (isBasicRec) "#38BDF8" else "#FACC15"
        val accentCol = Color.parseColor(accentHex)

        lateinit var dlg: AlertDialog
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FF0D1A30"), Color.parseColor("#FF040710"))
            ).apply {
                cornerRadius = px(28).toFloat()
                setStroke(px(1), Color.argb(185, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
            }
            setPadding(px(20), px(20), px(20), px(18))
        }

        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        val badgeChip = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = px(14).toFloat(); setColor(accentCol)
            }
            setPadding(px(10), px(5), px(11), px(5))
            addView(makeGlyphView(activity, if (isBasicRec) "lock" else "crown", 13, Color.parseColor("#040812"), 2.4f).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = px(6)
            })
            addView(TextView(activity).apply {
                text = if (isBasicRec) "CUSTOMIZATION LOCK" else "PRO VIP FEATURE"
                setTextColor(Color.parseColor("#040812")); textSize = 9.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); letterSpacing = 0.10f
            })
        }
        val spc = View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) }
        val btnX = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(px(32), px(32))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1FFFFFFF")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(px(15), px(15), Gravity.CENTER)
                setImageDrawable(PremiumGlyphDrawable("close", Color.parseColor("#CBD5E1"), 2.3f))
            })
            setOnClickListener { dlg.dismiss() }
        }
        topRow.addView(badgeChip); topRow.addView(spc); topRow.addView(btnX)
        card.addView(topRow)

        card.addView(TextView(activity).apply {
            text = featureTitle
            setTextColor(Color.WHITE); textSize = 19f; setTypeface(null, Typeface.BOLD)
            setPadding(0, px(14), 0, px(6))
        })

        card.addView(TextView(activity).apply {
            text = reason
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 12.2f
            setLineSpacing(px(3).toFloat(), 1.12f)
        })

        val perkBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = px(18).toFloat()
                setColor(Color.parseColor("#99050914"))
                setStroke(px(1), Color.argb(72, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
            }
            setPadding(px(13), px(11), px(13), px(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = px(14) }
        }
        val perks = if (isBasicRec) listOf(
            "Unlock Full Widget Customization (BG Photo, GIF/Video, Text)",
            "360° Color Wheel, Pro Palettes, Glass Darkness & Visual FX",
            "Hide NOVAPULSE or engrave Custom Brand Watermark",
            "Up to 5 Active Home Screen Widgets — Basic ₹49/mo"
        ) else listOf(
            "UNLIMITED Home Screen Widgets + Full Customization",
            "Brushed-Gold Metal VIP Finish on ALL 36 Widgets",
            "Download Music (Save MP3 offline) directly to phone",
            "Pro ₹99/mo  •  Yearly ₹499/yr  •  Lifetime ₹9,999"
        )
        for (pk in perks) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(0, px(3), 0, px(3))
            }
            row.addView(makeGlyphView(activity, "check", 13, accentCol, 2.5f).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = px(8)
            })
            row.addView(TextView(activity).apply {
                text = pk; setTextColor(Color.parseColor("#E2E8F0")); textSize = 11.2f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            perkBox.addView(row)
        }
        card.addView(perkBox)

        val btnPlans = TextView(activity).apply {
            text = if (isBasicRec) "Unlock Customization  •  From ₹49/mo" else "Upgrade to Pro VIP  •  From ₹99/mo"
            setTextColor(Color.parseColor("#040812")); textSize = 13.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                if (isBasicRec) intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#7DD3FC"))
                else intArrayOf(Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"))
            ).apply { cornerRadius = px(16).toFloat() }
            setPadding(px(14), px(13), px(14), px(13))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = px(16) }
            setOnClickListener {
                dlg.dismiss()
                if (onOpenPlans != null) onOpenPlans() else openPremiumPlansDialog(activity)
            }
        }
        card.addView(btnPlans)

        val btnLater = TextView(activity).apply {
            text = "Continue with Free (All 36 Widgets Free to Add)"
            setTextColor(Color.parseColor("#94A3B8")); textSize = 11.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(px(10), px(11), px(10), px(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = px(4) }
            setOnClickListener { dlg.dismiss() }
        }
        card.addView(btnLater)

        dlg = AlertDialog.Builder(activity).setView(card).create()
        dlg.show()
        styleFloatingGlassDialog(dlg, activity, 0.92f)
    }

    fun openPremiumPlansDialog(activity: Activity, onPlanRefreshed: (() -> Unit)? = null) {
        val d = activity.resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()

        lateinit var dlg: AlertDialog

        val outerShell = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FF0B1426"), Color.parseColor("#FF03060E"))
            ).apply {
                cornerRadius = px(28).toFloat()
                setStroke(px(1), Color.parseColor("#AAFACC15"))
            }
            setPadding(px(15), px(16), px(15), px(14))
        }

        val topHeader = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = px(12) }
        }
        val crownCircle = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(px(38), px(38)).apply { marginEnd = px(10) }
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FEF08A"), Color.parseColor("#CA8A04"))
            ).apply { shape = GradientDrawable.OVAL }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(px(19), px(19), Gravity.CENTER)
                setImageDrawable(PremiumGlyphDrawable("crown", Color.parseColor("#0B0802"), 2.1f))
            })
        }
        val hCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        hCol.addView(TextView(activity).apply {
            text = "NOVAPULSE STUDIO PASS"
            setTextColor(Color.parseColor("#FDE047")); textSize = 9.2f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); letterSpacing = 0.15f
        })
        hCol.addView(TextView(activity).apply {
            text = "Premium & Customization"
            setTextColor(Color.WHITE); textSize = 17.5f; setTypeface(null, Typeface.BOLD)
        })

        val btnSync = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = px(14).toFloat(); setColor(Color.parseColor("#2438BDF8"))
                setStroke(px(1), Color.parseColor("#7738BDF8"))
            }
            setPadding(px(9), px(6), px(10), px(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = px(7) }
            addView(makeGlyphView(activity, "sync", 13, Color.parseColor("#7DD3FC"), 2.2f).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = px(4)
            })
            addView(TextView(activity).apply {
                text = "Sync"; setTextColor(Color.parseColor("#7DD3FC")); textSize = 10.5f; setTypeface(null, Typeface.BOLD)
            })
            setOnClickListener {
                syncFromCloud(activity) {
                    Toast.makeText(activity, "Synced! Active: ${getTierDisplayLabel(activity)}", Toast.LENGTH_SHORT).show()
                    onPlanRefreshed?.invoke()
                    dlg.dismiss()
                    openPremiumPlansDialog(activity, onPlanRefreshed)
                }
            }
        }
        val btnClose = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(px(34), px(34))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.parseColor("#20FFFFFF"))
                setStroke(px(1), Color.parseColor("#33FFFFFF"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(px(16), px(16), Gravity.CENTER)
                setImageDrawable(PremiumGlyphDrawable("close", Color.parseColor("#E2E8F0"), 2.3f))
            })
            setOnClickListener { dlg.dismiss() }
        }
        topHeader.addView(crownCircle); topHeader.addView(hCol); topHeader.addView(btnSync); topHeader.addView(btnClose)
        outerShell.addView(topHeader)

        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

        val ent = getLocalEntitlement(activity)
        val activeLabel = getTierDisplayLabel(activity)
        val activeWidgets = countActiveNovaWidgets(activity, force = true)
        val maxWidgets = getMaxHomeWidgets(activity)
        val slotsVal = if (maxWidgets >= 999) "$activeWidgets / ∞" else "$activeWidgets / $maxWidgets"
        val custUnlocked = canCustomizeWidgets(activity)
        val wmNow = resolveWatermarkText(activity).ifBlank { "HIDDEN" }
        val userEmail = currentUserEmail().ifBlank { "Sign in with Gmail" }
        val expStr = when {
            isAdminUser() && getAdminPreviewOverride(activity) == "real" -> "Founder Admin  •  All Access Forever"
            ent.tier == TIER_PRO_LIFETIME -> "Lifetime VIP  •  Never Expires"
            ent.expiresAt > System.currentTimeMillis() -> {
                val daysLeft = ((ent.expiresAt - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(1L)
                "Active  •  $daysLeft days left (${SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(Date(ent.expiresAt))})"
            }
            else -> "All 36 Widgets Free to Add  •  Customize Locked"
        }

        val heroCard = MembershipHeroCardView(
            ctx = activity,
            tierTitle = activeLabel,
            statusSubtitle = expStr,
            emailLabel = userEmail,
            slotsVal = slotsVal,
            customizeVal = if (custUnlocked) "UNLOCKED" else "LOCKED",
            brandVal = wmNow,
            isVipTier = hasProAccess(activity),
            isBasicTier = hasBasicAccess(activity) && !hasProAccess(activity)
        ).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = px(12) }
        }
        root.addView(heroCard)

        val matrixCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = px(18).toFloat()
                setColor(Color.parseColor("#B8050A15"))
                setStroke(px(1), Color.parseColor("#2AFFFFFF"))
            }
            setPadding(px(12), px(10), px(12), px(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = px(12) }
        }
        matrixCard.addView(TextView(activity).apply {
            text = "WHY UPGRADE — QUICK COMPARE"
            setTextColor(Color.parseColor("#64748B")); textSize = 8.8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); letterSpacing = 0.14f
            setPadding(0, 0, 0, px(8))
        })

        fun addMatrixRow(feature: String, freeTxt: String, basicTxt: String, proTxt: String, isHeader: Boolean = false) {
            val r = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(0, px(4), 0, px(4))
            }
            r.addView(TextView(activity).apply {
                text = feature
                setTextColor(if (isHeader) Color.parseColor("#94A3B8") else Color.parseColor("#E2E8F0"))
                textSize = if (isHeader) 9f else 10.5f
                setTypeface(null, if (isHeader) Typeface.BOLD else Typeface.NORMAL)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.55f)
            })
            fun cell(t: String, hex: String) = TextView(activity).apply {
                text = t; setTextColor(Color.parseColor(hex)); textSize = if (isHeader) 9f else 10f
                setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f)
            }
            r.addView(cell(freeTxt, if (isHeader) "#94A3B8" else "#64748B"))
            r.addView(cell(basicTxt, if (isHeader) "#38BDF8" else "#7DD3FC"))
            r.addView(cell(proTxt, if (isHeader) "#FACC15" else "#FDE047"))
            matrixCard.addView(r)
        }
        addMatrixRow("Feature", "FREE", "BASIC", "PRO", isHeader = true)
        addMatrixRow("All 36 Widgets", "YES", "YES", "YES")
        addMatrixRow("Home Slots", "3 Max", "5 Max", "Unlimited")
        addMatrixRow("Customization", "Locked", "Full", "Full")
        addMatrixRow("Custom Watermark", "Locked", "Yes", "Yes")
        addMatrixRow("All-36 Gold VIP & MP3", "—", "—", "Yes")
        root.addView(matrixCard)

        for (plan in ALL_PLANS) {
            val accCol = Color.parseColor(plan.accentHex)
            val isCurrent = getEffectiveTier(activity) == plan.tierId
            val isPopular = plan.tierId == TIER_PRO_MONTHLY

            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(
                        when {
                            isCurrent -> Color.parseColor("#FF142542")
                            isPopular -> Color.parseColor("#FF161A28")
                            else -> Color.parseColor("#FF0B1324")
                        },
                        Color.parseColor("#FF04070F")
                    )
                ).apply {
                    cornerRadius = px(20).toFloat()
                    setStroke(
                        px(if (isCurrent || isPopular) 2 else 1),
                        if (isCurrent || isPopular) accCol
                        else Color.argb(115, Color.red(accCol), Color.green(accCol), Color.blue(accCol))
                    )
                }
                setPadding(px(15), px(14), px(15), px(14))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = px(11) }
            }

            val top = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val titleCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            titleCol.addView(TextView(activity).apply {
                text = plan.title
                setTextColor(Color.WHITE); textSize = 15.2f; setTypeface(null, Typeface.BOLD)
            })
            titleCol.addView(TextView(activity).apply {
                text = plan.priceLabel
                setTextColor(accCol); textSize = 19f; setTypeface(null, Typeface.BOLD)
            })

            val badge = TextView(activity).apply {
                text = if (isCurrent) "ACTIVE" else plan.badgeText
                setTextColor(NovaWidgetEffectsEngine.contrastTextOn(accCol))
                textSize = 9.0f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply { cornerRadius = px(10).toFloat(); setColor(accCol) }
                setPadding(px(10), px(4), px(10), px(4))
            }
            top.addView(titleCol); top.addView(badge)
            card.addView(top)

            card.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(1)).apply {
                    topMargin = px(10); bottomMargin = px(8)
                }
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(accCol, Color.TRANSPARENT)
                ).apply { alpha = 95 }
            })

            for (hLine in plan.highlights) {
                val hRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, px(3), 0, px(3))
                }
                hRow.addView(makeGlyphView(activity, "check", 13, accCol, 2.5f).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = px(8)
                })
                hRow.addView(TextView(activity).apply {
                    text = hLine; setTextColor(Color.parseColor("#E2E8F0")); textSize = 11.4f
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                card.addView(hRow)
            }

            if (!isCurrent) {
                val btnReq = TextView(activity).apply {
                    text = "Activate ${plan.title}  •  ${plan.priceLabel}"
                    setTextColor(NovaWidgetEffectsEngine.contrastTextOn(accCol))
                    textSize = 12.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                    background = GradientDrawable().apply { cornerRadius = px(14).toFloat(); setColor(accCol) }
                    setPadding(px(12), px(12), px(12), px(12))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = px(12) }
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
                        Toast.makeText(activity, "Request copied! Send to Admin for instant activation.", Toast.LENGTH_LONG).show()
                    }
                }
                card.addView(btnReq)
            }
            root.addView(card)
        }

        val scroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (activity.resources.displayMetrics.heightPixels * 0.72f).toInt()
            )
            addView(root)
        }
        outerShell.addView(scroll)

        dlg = AlertDialog.Builder(activity).setView(outerShell).create()
        dlg.show()
        styleFloatingGlassDialog(dlg, activity, 0.95f)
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
