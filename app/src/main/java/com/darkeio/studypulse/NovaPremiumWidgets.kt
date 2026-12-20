package com.darkeio.studypulse

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import android.graphics.drawable.Icon
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RemoteViews
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * NovaPremiumWidgets v8.0 — OMEGA-22 NEXT-GEN EDITION (100% Free, Zero System, Zero Emojis, Exact 1-Sec Native Clock)
 *
 * All 10 Next-Gen Widgets:
 * 1) wid_cyber_flip      (4x2) -> Hyper-Depth Magazine Clock (3D depth numerals behind layered alpine peaks)
 * 2) wid_orbital_sky     (4x2) -> Dual-Pod Mechanical Chrono (LIVE 1-sec native AnalogClock pod + Weather Sparkline pod)
 * 3) wid_royal_greeting  (4x2) -> Royal Signature Monolith Pro (3D gold crown seal + year watermark + ticker bar)
 * 4) wid_weekly_calendar (4x1) -> Asymmetric Split Calendar (pop-out hero date block + interactive week strip)
 * 5) wid_exam_hourglass  (4x1) -> Exam Mission Gate HUD (chamfered octagonal frame + liquid-plasma bar + radar orb)
 * 6) wid_device_monitor  (4x1) -> Supercar Cockpit Telemetry (slanted RPM bars + vertical liquid tank + 5G+ tower)
 * 7) wid_battery_pulse   (2x2) -> Liquid Plasma Battery (dual-wave plasma fill + rising bubbles + vector bolt)
 * 8) wid_photo_folder    (2x2) -> Spatial 3D Photo Prism (ambient photo-color backlight bleed + 3D prism deck)
 * 9) wid_quote_photo     (2x2) -> Swiss Editorial Quote Poster (mixed hollow-outline + bold magazine typography)
 * 10) wid_profile_rank   (2x2) -> Editable Custom ID Card (100% customizable Name, ID, Badge, Role, Stats & Progress)
 */
object NovaPremiumWidgetsHub {

    private const val PREFS_NAME = "novapulse_premium_widgets_v3"
    const val ACTION_CYCLE_PHOTO_FOLDER = "com.darkeio.studypulse.ACTION_CYCLE_PHOTO_FOLDER"
    const val ACTION_CYCLE_QUOTE_CARD = "com.darkeio.studypulse.ACTION_CYCLE_QUOTE_CARD"

    data class PremiumWidgetSpec(
        val id: String,
        val title: String,
        val sizeTag: String,
        val desc: String,
        val supportsPhoto: Boolean,
        val isMultiPhotoFolder: Boolean,
        val supportsCustomText: Boolean,
        val isEditableIdCard: Boolean,
        val providerClass: Class<*>
    )

    data class CustomIdConfig(
        val displayName: String,
        val idCode: String,
        val badgePlate: String,
        val miniPill: String,
        val roleText: String,
        val leftStat: String,
        val rightStat: String,
        val progressPct: Int,
        val showCrown: Boolean
    )

    val ALL_SPECS = listOf(
        PremiumWidgetSpec(
            id = "wid_cyber_flip",
            title = "Hyper-Depth Magazine Clock",
            sizeTag = "4x2",
            desc = "3D depth numerals layered behind backlit alpine peaks + optional photo",
            supportsPhoto = true,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            isEditableIdCard = false,
            providerClass = CyberFlipClockWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_orbital_sky",
            title = "Dual-Pod Mechanical Chrono",
            sizeTag = "4x2",
            desc = "Live 1-second mechanical watch pod + weather sparkline capsule",
            supportsPhoto = true,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            isEditableIdCard = false,
            providerClass = OrbitalSkyClockWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_royal_greeting",
            title = "Royal Signature Monolith",
            sizeTag = "4x2",
            desc = "Gold crown seal + foil shimmer + custom tagline ticker bar",
            supportsPhoto = true,
            isMultiPhotoFolder = false,
            supportsCustomText = true,
            isEditableIdCard = false,
            providerClass = RoyalGreetingBannerWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_weekly_calendar",
            title = "Asymmetric Split Calendar",
            sizeTag = "4x1",
            desc = "Pop-out accent date block + 7-day strip with event indicators",
            supportsPhoto = true,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            isEditableIdCard = false,
            providerClass = WeeklyCalendarStripWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_exam_hourglass",
            title = "Exam Mission Gate HUD",
            sizeTag = "4x1",
            desc = "Chamfered octagonal HUD + liquid-plasma bar + sweeping radar orb",
            supportsPhoto = false,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            isEditableIdCard = false,
            providerClass = ExamHourglassWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_device_monitor",
            title = "Supercar Cockpit Telemetry",
            sizeTag = "4x1",
            desc = "F1 slanted RPM bars (Battery/RAM) + liquid ROM tank + 5G+ tower",
            supportsPhoto = false,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            isEditableIdCard = false,
            providerClass = DeviceMonitorHudWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_battery_pulse",
            title = "Liquid Plasma Battery",
            sizeTag = "2x2",
            desc = "Dual-wave liquid plasma fill + rising energy bubbles + vector bolt",
            supportsPhoto = false,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            isEditableIdCard = false,
            providerClass = BatteryPulseRingWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_photo_folder",
            title = "Spatial 3D Photo Prism",
            sizeTag = "2x2",
            desc = "Ambient photo-color backlight bleed + 3D stacked deck (tap to flip)",
            supportsPhoto = true,
            isMultiPhotoFolder = true,
            supportsCustomText = false,
            isEditableIdCard = false,
            providerClass = StackedPhotoFolderWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_quote_photo",
            title = "Swiss Editorial Quote Poster",
            sizeTag = "2x2",
            desc = "Mixed hollow-outline + bold poster typography (tap to cycle)",
            supportsPhoto = true,
            isMultiPhotoFolder = false,
            supportsCustomText = true,
            isEditableIdCard = false,
            providerClass = QuotePhotoCardWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_profile_rank",
            title = "Editable Custom ID Card",
            sizeTag = "2x2",
            desc = "Holographic foil ID card — edit Name, Code, Badge, Role & Progress",
            supportsPhoto = true,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            isEditableIdCard = true,
            providerClass = ProfileRankCardWidgetProvider::class.java
        )
    )

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** All 10 Next-Gen widgets are 100% free & unlocked! */
    fun isWidgetUnlocked(ctx: Context, widgetIdKey: String): Boolean = NovaPremiumSystem.canUseWidget(ctx, widgetIdKey)

    fun getWidgetPhotoUri(ctx: Context, widgetIdKey: String): String {
        return prefs(ctx).getString("photo_$widgetIdKey", "") ?: ""
    }

    fun setWidgetPhotoUri(ctx: Context, widgetIdKey: String, uriStr: String) {
        prefs(ctx).edit().putString("photo_$widgetIdKey", uriStr).apply()
        refreshAllPremiumWidgets(ctx)
    }

    fun getFolderPhotoUris(ctx: Context): List<String> {
        val raw = prefs(ctx).getString("folder_photos_json", "[]") ?: "[]"
        val out = mutableListOf<String>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val u = arr.optString(i, "")
                if (u.isNotBlank()) out.add(u)
            }
        } catch (_: Throwable) {
        }
        return out
    }

    fun setFolderPhotoUris(ctx: Context, uris: List<String>) {
        val arr = JSONArray()
        uris.filter { it.isNotBlank() }.distinct().take(24).forEach { arr.put(it) }
        prefs(ctx).edit()
            .putString("folder_photos_json", arr.toString())
            .putInt("folder_photo_index", 0)
            .apply()
        refreshAllPremiumWidgets(ctx)
    }

    fun cycleFolderPhoto(ctx: Context) {
        val list = getFolderPhotoUris(ctx)
        if (list.isEmpty()) return
        val p = prefs(ctx)
        val next = (p.getInt("folder_photo_index", 0) + 1) % list.size
        p.edit().putInt("folder_photo_index", next).apply()
        StackedPhotoFolderWidgetProvider.updateAll(ctx)
    }

    fun getCustomText(ctx: Context, widgetIdKey: String, defaultVal: String): String {
        val v = prefs(ctx).getString("custom_text_$widgetIdKey", "")?.trim().orEmpty()
        return if (v.isNotBlank()) v else defaultVal
    }

    fun setCustomText(ctx: Context, widgetIdKey: String, value: String) {
        prefs(ctx).edit().putString("custom_text_$widgetIdKey", value.trim()).apply()
        refreshAllPremiumWidgets(ctx)
    }

    fun cycleQuoteCard(ctx: Context) {
        val p = prefs(ctx)
        val next = (p.getInt("quote_card_idx", 0) + 1) % DEFAULT_QUOTES.size
        p.edit().putInt("quote_card_idx", next).apply()
        QuotePhotoCardWidgetProvider.updateAll(ctx)
    }

    // ================= EDITABLE CUSTOM ID CARD STORAGE & EDITOR =================

    fun getCustomIdConfig(ctx: Context): CustomIdConfig {
        val p = prefs(ctx)
        val fallbackName = WidgetRefreshHelper.resolveFullUserName(ctx, PrefsManager(ctx))
        return CustomIdConfig(
            displayName = p.getString("cid_name", "")?.takeIf { it.isNotBlank() } ?: fallbackName,
            idCode = p.getString("cid_code", "#NP-2027")?.takeIf { it.isNotBlank() } ?: "#NP-2027",
            badgePlate = p.getString("cid_badge", "PRO-ID")?.takeIf { it.isNotBlank() } ?: "PRO-ID",
            miniPill = p.getString("cid_mini", "CLASS 12")?.takeIf { it.isNotBlank() } ?: "CLASS 12",
            roleText = p.getString("cid_role", "DEVELOPER  •  STUDENT")?.takeIf { it.isNotBlank() } ?: "DEVELOPER  •  STUDENT",
            leftStat = p.getString("cid_lstat", "85%+ GOAL")?.takeIf { it.isNotBlank() } ?: "85%+ GOAL",
            rightStat = p.getString("cid_rstat", "LOCKED IN")?.takeIf { it.isNotBlank() } ?: "LOCKED IN",
            progressPct = p.getInt("cid_pct", 72).coerceIn(0, 100),
            showCrown = p.getBoolean("cid_crown", true)
        )
    }

    fun saveCustomIdConfig(ctx: Context, cfg: CustomIdConfig) {
        prefs(ctx).edit()
            .putString("cid_name", cfg.displayName.trim())
            .putString("cid_code", cfg.idCode.trim())
            .putString("cid_badge", cfg.badgePlate.trim())
            .putString("cid_mini", cfg.miniPill.trim())
            .putString("cid_role", cfg.roleText.trim())
            .putString("cid_lstat", cfg.leftStat.trim())
            .putString("cid_rstat", cfg.rightStat.trim())
            .putInt("cid_pct", cfg.progressPct.coerceIn(0, 100))
            .putBoolean("cid_crown", cfg.showCrown)
            .apply()
        ProfileRankCardWidgetProvider.updateAll(ctx)
    }

    fun showCustomIdEditorDialog(activity: Activity, onSaved: () -> Unit) {
        val cur = getCustomIdConfig(activity)
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(10))
        }

        fun addField(label: String, value: String, hintTxt: String): EditText {
            root.addView(TextView(activity).apply {
                text = label
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(8), 0, dp(2))
            })
            val et = EditText(activity).apply {
                setText(value)
                hint = hintTxt
                setSingleLine(true)
            }
            root.addView(et)
            return et
        }

        val etName = addField("Display Name", cur.displayName, "Mohammad Arshad")
        val etCode = addField("Top-Right ID Code", cur.idCode, "#NP-2027")
        val etBadge = addField("Slashed Badge Plate", cur.badgePlate, "PRO-ID / S-CLASS")
        val etMini = addField("Mini Pill Tag", cur.miniPill, "CLASS 12 / DEV")
        val etRole = addField("Role / Subtitle", cur.roleText, "DEVELOPER  •  STUDENT")
        val etLeft = addField("Bottom-Left Stat", cur.leftStat, "85%+ GOAL")
        val etRight = addField("Bottom-Right Stat", cur.rightStat, "LOCKED IN")

        var pctVal = cur.progressPct
        val tvPct = TextView(activity).apply {
            text = "Progress Bar: $pctVal%"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(10), 0, dp(4))
        }
        val sbPct = SeekBar(activity).apply {
            max = 100
            progress = pctVal
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    pctVal = p.coerceIn(0, 100)
                    tvPct.text = "Progress Bar: $pctVal%"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        val cbCrown = CheckBox(activity).apply {
            text = "Show Gold Crown above DP"
            isChecked = cur.showCrown
            setPadding(0, dp(8), 0, dp(4))
        }

        root.addView(tvPct)
        root.addView(sbPct)
        root.addView(cbCrown)

        val scroll = ScrollView(activity).apply { addView(root) }

        AlertDialog.Builder(activity)
            .setTitle("Edit Custom ID Card")
            .setView(scroll)
            .setPositiveButton("Save & Update") { _, _ ->
                saveCustomIdConfig(
                    activity,
                    CustomIdConfig(
                        displayName = etName.text.toString(),
                        idCode = etCode.text.toString(),
                        badgePlate = etBadge.text.toString(),
                        miniPill = etMini.text.toString(),
                        roleText = etRole.text.toString(),
                        leftStat = etLeft.text.toString(),
                        rightStat = etRight.text.toString(),
                        progressPct = pctVal,
                        showCrown = cbCrown.isChecked
                    )
                )
                onSaved()
                Toast.makeText(activity, "Custom ID Card updated!", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Reset") { _, _ ->
                val defName = WidgetRefreshHelper.resolveFullUserName(activity, PrefsManager(activity))
                saveCustomIdConfig(
                    activity,
                    CustomIdConfig(defName, "#NP-2027", "PRO-ID", "CLASS 12", "DEVELOPER  •  STUDENT", "85%+ GOAL", "LOCKED IN", 72, true)
                )
                onSaved()
                Toast.makeText(activity, "Custom ID Card reset", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    fun refreshAllPremiumWidgets(ctx: Context) {
        try { CyberFlipClockWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { OrbitalSkyClockWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { RoyalGreetingBannerWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { WeeklyCalendarStripWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { ExamHourglassWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { DeviceMonitorHudWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { BatteryPulseRingWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { StackedPhotoFolderWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { QuotePhotoCardWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { ProfileRankCardWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { NovaOmegaMaxHub.refreshAllOmegaWidgets(ctx) } catch (_: Throwable) {}
        try { NovaRebornHub.refreshAllRebornWidgets(ctx) } catch (_: Throwable) {}
    }

    // ================= EXACT ASPECT-RATIO RESOLVER =================

    internal fun resolveWidgetDims(
        mgr: AppWidgetManager,
        widgetId: Int,
        overrideOpts: Bundle?,
        defaultWDp: Int,
        defaultHDp: Int
    ): Pair<Int, Int> {
        return try {
            val opts = overrideOpts ?: mgr.getAppWidgetOptions(widgetId)
            val wDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, defaultWDp)
                .let { if (it > 40) it else defaultWDp }
            val hDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, defaultHDp)
                .let { if (it > 40) it else defaultHDp }
            wDp.coerceIn(100, 480) to hDp.coerceIn(64, 480)
        } catch (_: Throwable) {
            defaultWDp to defaultHDp
        }
    }

    private fun computeCanvasSize(wDp: Int, hDp: Int, maxDimPx: Int): Pair<Int, Int> {
        val ratio = (wDp.toFloat() / hDp.coerceAtLeast(1).toFloat()).coerceIn(0.65f, 4.4f)
        return if (ratio >= 1f) {
            val w = maxDimPx
            val h = (maxDimPx / ratio).roundToInt().coerceIn(220, maxDimPx)
            w to h
        } else {
            val h = maxDimPx
            val w = (maxDimPx * ratio).roundToInt().coerceIn(240, maxDimPx)
            w to h
        }
    }

    // ================= SHARED ENGINE HELPERS =================

    private val DEFAULT_QUOTES = listOf(
        "LOCK IN. WIN BIG.",
        "DISCIPLINE BEATS TALENT.",
        "SILENT WORK. LOUD RESULTS.",
        "DREAM. LEARN. ACHIEVE.",
        "STAY SHARP. 85%+ IS YOURS.",
        "BUILT DIFFERENT. STAY READY."
    )

    internal fun loadSampledPhoto(ctx: Context, uriStr: String?, reqW: Int, reqH: Int): Bitmap? {
        if (uriStr.isNullOrBlank()) return null
        return try {
            val uri = Uri.parse(uriStr)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= reqW && bounds.outHeight / (sample * 2) >= reqH) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (_: Throwable) {
            null
        }
    }

    internal fun drawCenterCropPhoto(c: Canvas, photo: Bitmap, dst: RectF, imgAlpha: Int = 255) {
        val srcRatio = photo.width.toFloat() / photo.height.coerceAtLeast(1).toFloat()
        val dstRatio = dst.width() / dst.height().coerceAtLeast(1f)
        val src = if (srcRatio > dstRatio) {
            val cw = (photo.height * dstRatio).roundToInt().coerceIn(1, photo.width)
            val l = (photo.width - cw) / 2
            Rect(l, 0, l + cw, photo.height)
        } else {
            val ch = (photo.width / dstRatio).roundToInt().coerceIn(1, photo.height)
            val t = (photo.height - ch) / 2
            Rect(0, t, photo.width, t + ch)
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply { this.alpha = imgAlpha }
        c.drawBitmap(photo, src, dst, p)
    }

    private fun extractDominantGlowColor(bmp: Bitmap, fallback: Int): Int {
        return try {
            val stepX = (bmp.width / 8).coerceAtLeast(1)
            val stepY = (bmp.height / 8).coerceAtLeast(1)
            var rSum = 0L; var gSum = 0L; var bSum = 0L; var cnt = 0L
            var x = stepX
            while (x < bmp.width - stepX) {
                var y = stepY
                while (y < bmp.height - stepY) {
                    val px = bmp.getPixel(x, y)
                    rSum += Color.red(px); gSum += Color.green(px); bSum += Color.blue(px); cnt++
                    y += stepY
                }
                x += stepX
            }
            if (cnt == 0L) fallback else Color.rgb((rSum / cnt).toInt().coerceIn(40, 255), (gSum / cnt).toInt().coerceIn(40, 255), (bSum / cnt).toInt().coerceIn(40, 255))
        } catch (_: Throwable) {
            fallback
        }
    }

    internal data class StylePack(
        val c1: Int,
        val c2: Int,
        val bg1: Int,
        val bgMid: Int,
        val bg2: Int,
        val isWhite: Boolean,
        val isNothing: Boolean,
        val textMain: Int,
        val textSub: Int,
        val effId: String,
        val cfg: NovaWidgetEffectsEngine.WidgetColorConfig
    )

    internal fun resolveStyle(ctx: Context): StylePack {
        val effId = NovaWidgetEffectsEngine.getActiveEffectId(ctx)
        val isWhite = effId == "snow_white_frost"
        val cfg = NovaWidgetEffectsEngine.getWidgetColorConfig(ctx)
        val hasPerWidgetCol = NovaWidgetEffectsEngine.hasCustomWidgetColor(ctx, NovaWidgetEffectsEngine.getActiveScopedWidgetKey())
        val proGold = !hasPerWidgetCol && NovaPremiumSystem.isProGoldActive(ctx) && !isWhite
        if (proGold) {
            return StylePack(
                c1 = NovaPremiumSystem.GOLD_ACCENT_SOFT,
                c2 = NovaPremiumSystem.GOLD_MID,
                bg1 = NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#181308"), cfg.glassOpacityPct),
                bgMid = NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#0A0804"), cfg.glassOpacityPct),
                bg2 = NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#130E05"), cfg.glassOpacityPct),
                isWhite = false,
                isNothing = false,
                textMain = Color.WHITE,
                textSub = Color.parseColor("#FDE68A"),
                effId = effId,
                cfg = cfg
            )
        }
        val (c1, c2) = NovaWidgetEffectsEngine.resolveAccentPair(
            ctx,
            Color.parseColor("#F8FAFC"),
            Color.parseColor("#EF4444")
        )
        val (bg1, bgMid, bg2) = NovaWidgetEffectsEngine.resolveSurfaceStops(ctx, isWhite)
        val isNothing = cfg.paletteId == "nothing_os" && !cfg.useCustom
        return StylePack(
            c1 = c1,
            c2 = c2,
            bg1 = bg1,
            bgMid = bgMid,
            bg2 = bg2,
            isWhite = isWhite,
            isNothing = isNothing,
            textMain = if (isWhite) Color.parseColor("#081326") else Color.WHITE,
            textSub = if (isWhite) Color.parseColor("#334155") else Color.parseColor("#94A3B8"),
            effId = effId,
            cfg = cfg
        )
    }

    private fun buildChamferPath(rect: RectF, cut: Float): Path {
        return Path().apply {
            moveTo(rect.left + cut, rect.top)
            lineTo(rect.right - cut, rect.top)
            lineTo(rect.right, rect.top + cut)
            lineTo(rect.right, rect.bottom - cut)
            lineTo(rect.right - cut, rect.bottom)
            lineTo(rect.left + cut, rect.bottom)
            lineTo(rect.left, rect.bottom - cut)
            lineTo(rect.left, rect.top + cut)
            close()
        }
    }

    private fun drawNothingDotGrid(c: Canvas, rect: RectF, spacing: Float, dotR: Float, alphaVal: Int = 24) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(alphaVal, 255, 255, 255) }
        var x = rect.left + spacing
        while (x < rect.right - spacing * 0.5f) {
            var y = rect.top + spacing
            while (y < rect.bottom - spacing * 0.5f) {
                c.drawCircle(x, y, dotR, p)
                y += spacing
            }
            x += spacing
        }
    }

    private fun drawGlassPill(
        c: Canvas,
        rect: RectF,
        text: String,
        textSizePx: Float,
        accentColor: Int,
        isLightCard: Boolean,
        filledAccent: Boolean = false
    ) {
        val r = rect.height() / 2f
        if (filledAccent) {
            c.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = accentColor })
        } else {
            val fillCol = if (isLightCard) Color.argb(232, 7, 15, 32) else Color.argb(225, 6, 8, 14)
            c.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = fillCol })
            c.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                this.strokeWidth = (rect.height() * 0.048f).coerceIn(1.5f, 2.4f)
                this.color = Color.argb(175, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
            })
        }
        val inkColor = if (filledAccent) NovaWidgetEffectsEngine.contrastTextOn(accentColor) else Color.WHITE
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = inkColor
            this.textSize = textSizePx
            this.letterSpacing = 0.09f
            this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            this.textAlign = Paint.Align.CENTER
        }
        val fm = tp.fontMetrics
        c.drawText(text, rect.centerX(), rect.centerY() - (fm.ascent + fm.descent) / 2f, tp)
    }

    internal fun drawPremiumCardShell(
        ctx: Context,
        c: Canvas,
        rect: RectF,
        radius: Float,
        sp: StylePack,
        photoUri: String? = null,
        scrimAlpha: Int = 158,
        customClipPath: Path? = null,
        showWatermark: Boolean = true,
        drawContent: (Canvas) -> Unit
    ) {
        val clip = customClipPath ?: Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        val isSnowEff = NovaWidgetEffectsEngine.isSnowStyleEffect(sp.effId)

        c.drawPath(clip, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(sp.bg1, sp.bgMid, sp.bg2),
                floatArrayOf(0f, 0.50f, 1f),
                Shader.TileMode.CLAMP
            )
        })

        c.save()
        c.clipPath(clip)

        val bgPhoto = loadSampledPhoto(ctx, photoUri, rect.width().toInt().coerceAtLeast(320), rect.height().toInt().coerceAtLeast(240))
        if (bgPhoto != null) {
            drawCenterCropPhoto(c, bgPhoto, rect, imgAlpha = 248)
            bgPhoto.recycle()
            val scrimScale = (sp.cfg.glassOpacityPct / 95f).coerceIn(0.55f, 1.25f)
            val aTop = ((scrimAlpha - 28) * scrimScale).toInt().coerceIn(58, 220)
            val aMid = ((scrimAlpha - 6) * scrimScale).toInt().coerceIn(78, 232)
            val aBot = ((scrimAlpha + 38) * scrimScale).toInt().coerceIn(98, 246)
            c.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(
                    rect.left, rect.top, rect.left, rect.bottom,
                    intArrayOf(Color.argb(aTop, 4, 5, 10), Color.argb(aMid, 4, 5, 10), Color.argb(aBot, 2, 3, 8)),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
            })
        } else {
            if (sp.isNothing && !sp.isWhite) {
                val step = (minOf(rect.width(), rect.height()) * 0.068f).coerceIn(22f, 34f)
                drawNothingDotGrid(c, rect, step, (step * 0.075f).coerceIn(1.6f, 2.6f), alphaVal = 24)
            }
            val gA = ((sp.cfg.glowPct * (if (sp.isNothing) 44 else 68)) / 100).coerceIn(0, 78)
            if (gA > 4) {
                val rGlow = maxOf(rect.width(), rect.height()) * 0.50f
                val orb1Col = if (sp.isNothing) sp.c2 else sp.c1
                c.drawCircle(rect.left + rect.width() * 0.14f, rect.top + rect.height() * 0.18f, rGlow, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = RadialGradient(
                        rect.left + rect.width() * 0.14f, rect.top + rect.height() * 0.18f, rGlow,
                        Color.argb(gA, Color.red(orb1Col), Color.green(orb1Col), Color.blue(orb1Col)),
                        Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                })
                if (!sp.isNothing) {
                    c.drawCircle(rect.right - rect.width() * 0.12f, rect.bottom - rect.height() * 0.16f, rGlow * 0.86f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.shader = RadialGradient(
                            rect.right - rect.width() * 0.12f, rect.bottom - rect.height() * 0.16f, rGlow * 0.86f,
                            Color.argb((gA * 0.80f).toInt(), Color.red(sp.c2), Color.green(sp.c2), Color.blue(sp.c2)),
                            Color.TRANSPARENT, Shader.TileMode.CLAMP
                        )
                    })
                }
            }
        }

        if (sp.effId != "none" && sp.effId.isNotBlank() && !isSnowEff) {
            c.save()
            c.translate(rect.left, rect.top)
            NovaWidgetEffectsEngine.drawWidgetEffectOverlay(
                c = c, w = rect.width(), h = rect.height(),
                effectId = sp.effId, isWhiteBg = sp.isWhite && bgPhoto == null,
                animPhase = 0f, intensityPct = sp.cfg.snowIntensityPct
            )
            c.restore()
        }

        val hasPerWidgetCol = NovaWidgetEffectsEngine.hasCustomWidgetColor(ctx, NovaWidgetEffectsEngine.getActiveScopedWidgetKey())
        val proGoldShell = !hasPerWidgetCol && NovaPremiumSystem.isProGoldActive(ctx) && !(sp.isWhite && bgPhoto == null)
        val snowyFrostShell = !proGoldShell && !(sp.isWhite && bgPhoto == null) && NovaWidgetEffectsEngine.isSnowyFrostConfig(sp.cfg)
        val hasActiveWm = showWatermark && NovaPremiumSystem.resolveWatermarkText(ctx).isNotBlank()
        if (proGoldShell) {
            NovaPremiumSystem.drawProGoldInnerFinish(c, rect, radius, customClipPath, hasWatermark = hasActiveWm)
        } else if (snowyFrostShell) {
            NovaWidgetEffectsEngine.drawSnowyFrostFinish(c, rect, radius, customClipPath, hasWatermark = hasActiveWm)
        }

        drawContent(c)

        if (showWatermark) {
            NovaPremiumSystem.drawWidgetWatermark(
                ctx = ctx,
                canvas = c,
                rect = rect,
                isLightCard = sp.isWhite && bgPhoto == null,
                alignCenterBottom = true
            )
        }

        if (isSnowEff) {
            c.save()
            c.translate(rect.left, rect.top)
            NovaWidgetEffectsEngine.drawWidgetEffectOverlay(
                c = c, w = rect.width(), h = rect.height(),
                effectId = sp.effId, isWhiteBg = sp.isWhite && bgPhoto == null,
                animPhase = 0f, intensityPct = sp.cfg.snowIntensityPct
            )
            c.restore()
        }

        c.restore()

        if (proGoldShell) {
            val goldRimW = (minOf(rect.width(), rect.height()) * 0.0066f).coerceIn(2.2f, 3.6f)
            NovaPremiumSystem.drawProGoldOuterRim(c, rect, radius, goldRimW, customClipPath)
        } else if (snowyFrostShell) {
            val frostRimW = (minOf(rect.width(), rect.height()) * 0.0062f).coerceIn(2.0f, 3.4f)
            NovaWidgetEffectsEngine.drawSnowyFrostOuterRim(c, rect, radius, frostRimW, customClipPath)
        } else {
            val rimAlpha = ((sp.cfg.borderOpacityPct * 220) / 100).coerceIn(0, 230)
            if (rimAlpha > 6) {
                val rimW = (minOf(rect.width(), rect.height()) * 0.0056f).coerceIn(1.8f, 3.0f)
                c.drawPath(clip, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    this.strokeWidth = rimW
                    this.shader = LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        intArrayOf(
                            Color.argb(rimAlpha, 255, 255, 255),
                            Color.argb((rimAlpha * 0.72f).toInt(), Color.red(sp.c1), Color.green(sp.c1), Color.blue(sp.c1)),
                            Color.argb((rimAlpha * 0.85f).toInt(), Color.red(sp.c2), Color.green(sp.c2), Color.blue(sp.c2))
                        ),
                        floatArrayOf(0f, 0.48f, 1f),
                        Shader.TileMode.CLAMP
                    )
                })
            }
        }
    }

    // ================= NATIVE 1-SECOND PRECISION ANALOG CLOCK BITMAP BUILDERS (API 31+ AnalogClock) =================

    /**
     * Renders a crisp square transparent dial bitmap (no hands) for Android's native 1-sec AnalogClock!
     * `tourbillon = true` adds the 6 o'clock exposed skeleton escapement gear ring for the 2x2 Tourbillon Watch.
     */
    fun renderNativeAnalogDialBitmap(ctx: Context, sizePx: Int = 460, tourbillon: Boolean = false): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val pad = sizePx * 0.025f
        val rect = RectF(pad, pad, sizePx - pad, sizePx - pad)
        val dialR = rect.width() / 2f
        val sc = sizePx / 460f
        val circleClip = Path().apply { addCircle(rect.centerX(), rect.centerY(), dialR, Path.Direction.CW) }

        drawPremiumCardShell(ctx, c, rect, dialR, st, photoUri = null, customClipPath = circleClip, showWatermark = false) { canvas ->
            val cx = rect.centerX(); val cy = rect.centerY()
            val innerR = dialR - 14f * sc

            // Inner metallic bezel ring
            canvas.drawCircle(cx, cy, innerR - 26f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; this.strokeWidth = 1.6f * sc; this.color = Color.argb(46, 255, 255, 255)
            })

            // 60 Precision Chronograph Ticks
            val tkP = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.strokeCap = Paint.Cap.ROUND }
            for (i in 0 until 60) {
                val isCard = i % 15 == 0
                val isMaj = i % 5 == 0
                val a = Math.toRadians(i * 6.0 - 90.0)
                val rIn = innerR - (if (isCard) 24f else if (isMaj) 15f else 8f) * sc
                tkP.strokeWidth = (if (isCard) 4.4f else if (isMaj) 2.5f else 1.2f) * sc
                tkP.color = when {
                    isCard -> if (i == 0) st.c2 else st.c1
                    isMaj -> Color.argb(205, 255, 255, 255)
                    else -> Color.argb(72, 255, 255, 255)
                }
                canvas.drawLine(
                    cx + (rIn * cos(a)).toFloat(), cy + (rIn * sin(a)).toFloat(),
                    cx + (innerR * cos(a)).toFloat(), cy + (innerR * sin(a)).toFloat(),
                    tkP
                )
            }

            // Subtle 12 o'clock brand mark (customizable or hideable for Premium users!)
            val dialBrand = NovaPremiumSystem.resolveWatermarkText(ctx)
            if (dialBrand.isNotBlank()) canvas.drawText(dialBrand, cx, cy - dialR * 0.34f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(150, 255, 255, 255); this.textSize = 16.5f * sc; this.letterSpacing = 0.18f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.CENTER
            })

            if (tourbillon) {
                // Exposed Mechanical Tourbillon Skeleton Cage at 6 o'clock!
                val gCx = cx; val gCy = cy + dialR * 0.42f; val gR = dialR * 0.21f
                canvas.drawCircle(gCx, gCy, gR + 5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.parseColor("#E6020408") })
                canvas.drawCircle(gCx, gCy, gR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE; this.strokeWidth = 2.6f * sc; this.color = st.c2
                })
                val toothP = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = st.c1; this.strokeWidth = 2.2f * sc; this.strokeCap = Paint.Cap.ROUND }
                for (t in 0 until 12) {
                    val ta = Math.toRadians(t * 30.0)
                    canvas.drawLine(
                        gCx + (gR * 0.42f * cos(ta)).toFloat(), gCy + (gR * 0.42f * sin(ta)).toFloat(),
                        gCx + (gR * 0.96f * cos(ta)).toFloat(), gCy + (gR * 0.96f * sin(ta)).toFloat(),
                        toothP
                    )
                }
                canvas.drawCircle(gCx, gCy, gR * 0.34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.parseColor("#F59E0B") })
                canvas.drawCircle(gCx, gCy, gR * 0.14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.WHITE })
            } else {
                // Clean Date Pill at 6 o'clock
                val dateSub = SimpleDateFormat("EEE d", Locale.ENGLISH).format(Date()).uppercase(Locale.ENGLISH)
                val subW = 114f * sc; val subH = 36f * sc
                val subRect = RectF(cx - subW / 2f, cy + dialR * 0.35f, cx + subW / 2f, cy + dialR * 0.35f + subH)
                drawGlassPill(canvas, subRect, dateSub, 16.5f * sc, st.c2, isLightCard = false, filledAccent = false)
            }
        }
        return bmp
    }

    /**
     * Renders a single transparent hand bitmap pointing straight UP (12 o'clock) for native Android AnalogClock!
     * Android rotates this bitmap smoothly around its exact center every 1,000 ms (exact 1-second sync!).
     */
    fun renderNativeAnalogHandBitmap(ctx: Context, kind: String, sizePx: Int = 460): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val cx = sizePx / 2f; val cy = sizePx / 2f
        val sc = sizePx / 460f
        val dialR = sizePx * 0.46f

        when (kind) {
            "hour" -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.WHITE; this.strokeWidth = 10.5f * sc; this.strokeCap = Paint.Cap.ROUND
                    setShadowLayer(8f * sc, 0f, 2f * sc, Color.argb(165, 0, 0, 0))
                }
                c.drawLine(cx, cy + 18f * sc, cx, cy - dialR * 0.48f, p)
                // Inner dark skeleton channel for luxury watch look
                c.drawLine(cx, cy - 16f * sc, cx, cy - dialR * 0.36f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.parseColor("#CC05070C"); this.strokeWidth = 3.2f * sc; this.strokeCap = Paint.Cap.ROUND
                })
            }
            "minute" -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = st.c1; this.strokeWidth = 7.0f * sc; this.strokeCap = Paint.Cap.ROUND
                    setShadowLayer(8f * sc, 0f, 2f * sc, Color.argb(165, 0, 0, 0))
                }
                c.drawLine(cx, cy + 22f * sc, cx, cy - dialR * 0.72f, p)
            }
            else -> {
                // Signature Accent Second Hand + Counterbalance Tail + Center Cap
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = st.c2; this.strokeWidth = 3.4f * sc; this.strokeCap = Paint.Cap.ROUND
                    setShadowLayer(6f * sc, 0f, 1f * sc, Color.argb(160, 0, 0, 0))
                }
                c.drawLine(cx, cy + 32f * sc, cx, cy - dialR * 0.80f, p)
                c.drawCircle(cx, cy + 28f * sc, 5.5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = st.c2 })
                c.drawCircle(cx, cy, 11.5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = st.c2 })
                c.drawCircle(cx, cy, 5.2f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.parseColor("#050507") })
            }
        }
        return bmp
    }

    internal fun pushBitmapWidget(
        ctx: Context,
        mgr: AppWidgetManager,
        widgetId: Int,
        bmp: Bitmap,
        clickPi: PendingIntent
    ) {
        val views = RemoteViews(ctx.packageName, R.layout.widget_greetings)
        views.setImageViewBitmap(R.id.ivGreetingsBg, bmp)
        views.setOnClickPendingIntent(R.id.widgetGreetingsRoot, clickPi)
        views.setOnClickPendingIntent(R.id.ivGreetingsBg, clickPi)
        WidgetRefreshHelper.safeUpdate(mgr, widgetId, views)
    }

    fun buildLivePreviewRemoteViews(ctx: Context, widgetIdKey: String): RemoteViews {
        val bmp = renderPreviewOrWidgetBitmap(ctx, widgetIdKey)
        return RemoteViews(ctx.packageName, R.layout.widget_greetings).apply {
            setImageViewBitmap(R.id.ivGreetingsBg, bmp)
        }
    }

    private fun readBatteryPctAndCharging(ctx: Context): Pair<Int, Boolean> {
        return try {
            val intent = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val lvl = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val pct = if (lvl >= 0 && scale > 0) ((lvl * 100) / scale).coerceIn(0, 100) else 86
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            pct to charging
        } catch (_: Throwable) {
            86 to false
        }
    }

    private fun readStorageUsedPct(): Int {
        return try {
            val sf = StatFs(Environment.getDataDirectory().path)
            val total = sf.totalBytes.coerceAtLeast(1L)
            val avail = sf.availableBytes.coerceIn(0L, total)
            (((total - avail) * 100L) / total).toInt().coerceIn(0, 100)
        } catch (_: Throwable) {
            67
        }
    }

    private fun readRamUsedPct(ctx: Context): Int {
        return try {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 74
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            val total = mi.totalMem.coerceAtLeast(1L)
            val avail = mi.availMem.coerceIn(0L, total)
            (((total - avail) * 100L) / total).toInt().coerceIn(0, 100)
        } catch (_: Throwable) {
            74
        }
    }

    private fun readNetworkLabel(ctx: Context): Pair<String, String> {
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return "OFF" to "OFFLINE"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val net = cm.activeNetwork ?: return "OFF" to "OFFLINE"
                val caps = cm.getNetworkCapabilities(net) ?: return "OFF" to "OFFLINE"
                when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi" to "CONNECTED"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "5G+" to "CONNECTED"
                    else -> "LIVE" to "ONLINE"
                }
            } else {
                "5G+" to "CONNECTED"
            }
        } catch (_: Throwable) {
            "5G+" to "CONNECTED"
        }
    }

    // ================= 10 NEXT-GEN CANVAS WIDGET RENDERERS (ZERO EMOJIS) =================

    fun renderPreviewOrWidgetBitmap(ctx: Context, widgetIdKey: String): Bitmap =
        NovaWidgetEffectsEngine.withWidgetScope(ctx, widgetIdKey) {
            when (widgetIdKey) {
            "wid_cyber_flip" -> renderCyberFlipClock(ctx, 320, 160)
            "wid_orbital_sky" -> renderOrbitalSkyClock(ctx, 320, 160)
            "wid_royal_greeting" -> renderRoyalGreetingBanner(ctx, 320, 160)
            "wid_weekly_calendar" -> renderWeeklyCalendarStrip(ctx, 320, 96)
            "wid_exam_hourglass" -> renderExamHourglassHud(ctx, 320, 96)
            "wid_device_monitor" -> renderDeviceMonitorHud(ctx, 320, 96)
            "wid_battery_pulse" -> renderBatteryPulseRing(ctx, 168, 168)
            "wid_photo_folder" -> renderStackedPhotoFolder(ctx, 168, 168)
            "wid_quote_photo" -> renderQuotePhotoCard(ctx, 168, 168)
            else -> renderProfileRankCard(ctx, 168, 168)
            }
        }

    // #1: HYPER-DEPTH MAGAZINE CLOCK (4x2)
    fun renderCyberFlipClock(ctx: Context, wDp: Int = 320, hDp: Int = 160): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 960)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val pad = minOf(w, h) * 0.020f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val sc = h / 460f
        val photoUri = getWidgetPhotoUri(ctx, "wid_cyber_flip")

        val now = Date()
        val timeStr = SimpleDateFormat("hh:mm", Locale.ENGLISH).format(now)
        val ampm = SimpleDateFormat("a", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        val dateStr = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        val weather = PrefsManager(ctx).getCachedWeather()
        val tempStr = if (weather != null) "${weather.tempC}°C" else "15°C"
        val condStr = weather?.let { WeatherManager.describeCode(it.weatherCode) } ?: "Clear Sky"

        drawPremiumCardShell(ctx, c, rect, 56f * sc, st, photoUri = photoUri, scrimAlpha = 148, showWatermark = false) { canvas ->
            if (photoUri.isBlank()) {
                val moonCx = w * 0.80f; val moonCy = h * 0.25f
                canvas.drawCircle(moonCx, moonCy, 118f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = RadialGradient(moonCx, moonCy, 118f * sc, Color.argb(65, Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                })
                canvas.drawCircle(moonCx, moonCy, 28f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = RadialGradient(moonCx - 6f * sc, moonCy - 6f * sc, 36f * sc, Color.argb(220, 255, 255, 255), Color.argb(95, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)), Shader.TileMode.CLAMP)
                })
                val stP = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(125, 255, 255, 255) }
                for (pt in arrayOf(floatArrayOf(0.14f, 0.28f), floatArrayOf(0.28f, 0.16f), floatArrayOf(0.54f, 0.18f), floatArrayOf(0.67f, 0.28f), floatArrayOf(0.90f, 0.19f))) {
                    canvas.drawCircle(w * pt[0], h * pt[1], 2.4f * sc, stP)
                }
            }

            val topY = pad + 26f * sc
            val datePill = RectF(pad + 30f * sc, topY, pad + 258f * sc, topY + 46f * sc)
            drawGlassPill(canvas, datePill, dateStr, 18.5f * sc, st.c1, st.isWhite, filledAccent = false)

            val wxText = "$tempStr  |  ${condStr.uppercase(Locale.ENGLISH).take(10)}"
            val wxPillW = 256f * sc
            val wxPill = RectF(w - pad - 30f * sc - wxPillW, topY, w - pad - 30f * sc, topY + 46f * sc)
            drawGlassPill(canvas, wxPill, wxText, 16.5f * sc, st.c2, st.isWhite, filledAccent = false)

            val bigClockP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.textSize = 248f * sc
                this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
                this.textAlign = Paint.Align.CENTER
                this.letterSpacing = -0.02f
                this.shader = LinearGradient(
                    0f, h * 0.24f, 0f, h * 0.84f,
                    intArrayOf(Color.WHITE, Color.argb(245, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)), Color.argb(165, Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2))),
                    floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP
                )
                setShadowLayer(24f * sc, 0f, 8f * sc, Color.argb(190, 0, 0, 0))
            }
            val fm = bigClockP.fontMetrics
            canvas.drawText(timeStr, w / 2f, h * 0.59f - (fm.ascent + fm.descent) / 2f, bigClockP)

            val backPeak = Path().apply {
                moveTo(pad, h - pad); lineTo(pad, h * 0.72f); lineTo(w * 0.17f, h * 0.56f)
                lineTo(w * 0.34f, h * 0.74f); lineTo(w * 0.53f, h * 0.62f); lineTo(w * 0.71f, h * 0.75f)
                lineTo(w * 0.86f, h * 0.54f); lineTo(w - pad, h * 0.68f); lineTo(w - pad, h - pad); close()
            }
            canvas.drawPath(backPeak, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(0f, h * 0.54f, 0f, h.toFloat(), Color.argb(215, 16, 22, 34), Color.argb(248, 4, 6, 12), Shader.TileMode.CLAMP)
            })

            val frontPeak = Path().apply {
                moveTo(pad, h - pad); lineTo(pad, h * 0.80f); lineTo(w * 0.12f, h * 0.68f)
                lineTo(w * 0.27f, h * 0.82f); lineTo(w * 0.45f, h * 0.70f); lineTo(w * 0.64f, h * 0.83f)
                lineTo(w * 0.80f, h * 0.65f); lineTo(w - pad, h * 0.78f); lineTo(w - pad, h - pad); close()
            }
            canvas.drawPath(frontPeak, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(0f, h * 0.65f, 0f, h.toFloat(), Color.parseColor("#FA07090F"), Color.parseColor("#FF020306"), Shader.TileMode.CLAMP)
            })
            val ridgeStroke = Path().apply {
                moveTo(pad, h * 0.80f); lineTo(w * 0.12f, h * 0.68f); lineTo(w * 0.27f, h * 0.82f)
                lineTo(w * 0.45f, h * 0.70f); lineTo(w * 0.64f, h * 0.83f); lineTo(w * 0.80f, h * 0.65f); lineTo(w - pad, h * 0.78f)
            }
            canvas.drawPath(ridgeStroke, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; this.strokeWidth = 2.6f * sc; this.strokeJoin = Paint.Join.ROUND
                this.shader = LinearGradient(pad, 0f, w - pad, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })

            val botY = h - pad - 28f * sc
            canvas.drawCircle(pad + 38f * sc, botY - 8f * sc, 5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = st.c2 })
            canvas.drawText("HYPER-DEPTH  |  $ampm", pad + 56f * sc, botY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.parseColor("#CBD5E1"); this.textSize = 18.5f * sc; this.letterSpacing = 0.14f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            val cfBrand = NovaPremiumSystem.resolveWatermarkText(ctx)
            if (cfBrand.isNotBlank()) canvas.drawText(cfBrand, w - pad - 34f * sc, botY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c1; this.textSize = 18.5f * sc; this.letterSpacing = 0.16f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.RIGHT
            })
        }
        return bmp
    }


    // #1-LIVE-SKY: Layer 1 (Sky + Moon + Date/Weather Pills — NO frozen clock text!)
    fun renderCyberFlipSkyLayer(ctx: Context, wDp: Int = 320, hDp: Int = 160): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 900)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val pad = minOf(w, h) * 0.020f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val sc = h / 460f
        val photoUri = getWidgetPhotoUri(ctx, "wid_cyber_flip")

        val now = Date()
        val dateStr = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        val weather = PrefsManager(ctx).getCachedWeather()
        val tempStr = if (weather != null) "${weather.tempC}°C" else "15°C"
        val condStr = weather?.let { WeatherManager.describeCode(it.weatherCode) } ?: "Clear Sky"

        drawPremiumCardShell(ctx, c, rect, 56f * sc, st, photoUri = photoUri, scrimAlpha = 148, showWatermark = false) { canvas ->
            if (photoUri.isBlank()) {
                val moonCx = w * 0.80f; val moonCy = h * 0.25f
                canvas.drawCircle(moonCx, moonCy, 118f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = RadialGradient(moonCx, moonCy, 118f * sc, Color.argb(65, Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                })
                canvas.drawCircle(moonCx, moonCy, 28f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = RadialGradient(moonCx - 6f * sc, moonCy - 6f * sc, 36f * sc, Color.argb(220, 255, 255, 255), Color.argb(95, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)), Shader.TileMode.CLAMP)
                })
                val stP = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(125, 255, 255, 255) }
                for (pt in arrayOf(floatArrayOf(0.14f, 0.28f), floatArrayOf(0.28f, 0.16f), floatArrayOf(0.54f, 0.18f), floatArrayOf(0.67f, 0.28f), floatArrayOf(0.90f, 0.19f))) {
                    canvas.drawCircle(w * pt[0], h * pt[1], 2.4f * sc, stP)
                }
            }

            val topY = pad + 26f * sc
            val datePill = RectF(pad + 30f * sc, topY, pad + 258f * sc, topY + 46f * sc)
            drawGlassPill(canvas, datePill, dateStr, 18.5f * sc, st.c1, st.isWhite, filledAccent = false)

            val wxText = "$tempStr  |  ${condStr.uppercase(Locale.ENGLISH).take(10)}"
            val wxPillW = 256f * sc
            val wxPill = RectF(w - pad - 30f * sc - wxPillW, topY, w - pad - 30f * sc, topY + 46f * sc)
            drawGlassPill(canvas, wxPill, wxText, 16.5f * sc, st.c2, st.isWhite, filledAccent = false)
        }
        return bmp
    }

    // #1-LIVE-PEAKS: Layer 3 Transparent 3D Alpine Peaks Foreground (Sits OVER Native Live TextClock!)
    fun renderCyberFlipPeaksLayer(ctx: Context, wDp: Int = 320, hDp: Int = 160): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 900)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val pad = minOf(w, h) * 0.020f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val sc = h / 460f
        val radius = 56f * sc
        val clip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }

        c.save()
        c.clipPath(clip)

        val backPeak = Path().apply {
            moveTo(pad, h - pad); lineTo(pad, h * 0.72f); lineTo(w * 0.17f, h * 0.58f)
            lineTo(w * 0.34f, h * 0.75f); lineTo(w * 0.53f, h * 0.64f); lineTo(w * 0.71f, h * 0.76f)
            lineTo(w * 0.86f, h * 0.56f); lineTo(w - pad, h * 0.69f); lineTo(w - pad, h - pad); close()
        }
        c.drawPath(backPeak, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = LinearGradient(0f, h * 0.56f, 0f, h.toFloat(), Color.argb(215, 16, 22, 34), Color.argb(248, 4, 6, 12), Shader.TileMode.CLAMP)
        })

        val frontPeak = Path().apply {
            moveTo(pad, h - pad); lineTo(pad, h * 0.80f); lineTo(w * 0.12f, h * 0.69f)
            lineTo(w * 0.27f, h * 0.82f); lineTo(w * 0.45f, h * 0.71f); lineTo(w * 0.64f, h * 0.83f)
            lineTo(w * 0.80f, h * 0.66f); lineTo(w - pad, h * 0.78f); lineTo(w - pad, h - pad); close()
        }
        c.drawPath(frontPeak, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = LinearGradient(0f, h * 0.66f, 0f, h.toFloat(), Color.parseColor("#FA07090F"), Color.parseColor("#FF020306"), Shader.TileMode.CLAMP)
        })

        val ridgeStroke = Path().apply {
            moveTo(pad, h * 0.80f); lineTo(w * 0.12f, h * 0.69f); lineTo(w * 0.27f, h * 0.82f)
            lineTo(w * 0.45f, h * 0.71f); lineTo(w * 0.64f, h * 0.83f); lineTo(w * 0.80f, h * 0.66f); lineTo(w - pad, h * 0.78f)
        }
        c.drawPath(ridgeStroke, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE; this.strokeWidth = 2.6f * sc; this.strokeJoin = Paint.Join.ROUND
            this.shader = LinearGradient(pad, 0f, w - pad, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
        })

        val botY = h - pad - 28f * sc
        c.drawCircle(pad + 34f * sc, botY - 8f * sc, 5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = st.c2 })

        val cfBrand = NovaPremiumSystem.resolveWatermarkText(ctx)
        if (cfBrand.isNotBlank()) c.drawText(cfBrand, w - pad - 34f * sc, botY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = st.c1; this.textSize = 18.5f * sc; this.letterSpacing = 0.16f
            this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.RIGHT
        })

        c.restore()

        val proGoldShell = NovaPremiumSystem.isProGoldActive(ctx)
        val snowyFrostShell = !proGoldShell && NovaWidgetEffectsEngine.isSnowyFrostConfig(st.cfg)
        if (proGoldShell) {
            NovaPremiumSystem.drawProGoldOuterRim(c, rect, radius, (minOf(rect.width(), rect.height()) * 0.0066f).coerceIn(2.2f, 3.6f), null)
        } else if (snowyFrostShell) {
            NovaWidgetEffectsEngine.drawSnowyFrostOuterRim(c, rect, radius, (minOf(rect.width(), rect.height()) * 0.0062f).coerceIn(2.0f, 3.4f), null)
        } else {
            val rimAlpha = ((st.cfg.borderOpacityPct * 220) / 100).coerceIn(0, 230)
            if (rimAlpha > 6) {
                c.drawPath(clip, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    this.strokeWidth = (minOf(rect.width(), rect.height()) * 0.0056f).coerceIn(1.8f, 3.0f)
                    this.shader = LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        intArrayOf(
                            Color.argb(rimAlpha, 255, 255, 255),
                            Color.argb((rimAlpha * 0.72f).toInt(), Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)),
                            Color.argb((rimAlpha * 0.85f).toInt(), Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2))
                        ),
                        floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP
                    )
                })
            }
        }
        return bmp
    }

    // #2a: Right Weather + Hourly Sparkline Pod ONLY (paired with live 1-sec native AnalogClock on Android 12+!)
    fun renderDualPodWeatherPodOnly(ctx: Context, wDp: Int = 180, hDp: Int = 160): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 540)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val pad = minOf(w, h) * 0.025f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val sc = h / 460f
        val photoUri = getWidgetPhotoUri(ctx, "wid_orbital_sky")
        val now = Date()
        val dayShort = SimpleDateFormat("EEE", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        val dateFull = SimpleDateFormat("d MMM", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        val weather = PrefsManager(ctx).getCachedWeather()

        drawPremiumCardShell(ctx, c, rect, 54f * sc, st, photoUri = photoUri, scrimAlpha = 148) { canvas ->
            val rx = rect.left + 30f * sc
            val rr = rect.right - 30f * sc
            val rTop = rect.top + 28f * sc

            val dPill = RectF(rx, rTop, rx + 96f * sc, rTop + 40f * sc)
            drawGlassPill(canvas, dPill, dayShort, 18f * sc, st.c2, st.isWhite, filledAccent = true)
            canvas.drawText(dateFull, rr, rTop + 29f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = if (photoUri.isNotBlank()) Color.WHITE else st.textMain
                this.textSize = 25f * sc; this.letterSpacing = 0.08f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.RIGHT
            })

            val tempBase = weather?.tempC ?: 15
            val midY = rect.top + rect.height() * 0.50f
            canvas.drawText("${tempBase}°", rx, midY + 26f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = if (photoUri.isNotBlank()) Color.WHITE else st.textMain
                this.textSize = 98f * sc; this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            })
            val icSz = 92f * sc
            val wIcon = LiquidGlassWidgetPainter.renderPremiumWeatherIconBitmap(weather?.weatherCode ?: 0, weather?.isDay ?: true)
            canvas.drawBitmap(wIcon, null, RectF(rr - icSz, midY - icSz * 0.58f, rr, midY + icSz * 0.42f), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

            val desc = weather?.let { WeatherManager.describeCode(it.weatherCode) } ?: "Clear Sky"
            canvas.drawText(desc.uppercase(Locale.ENGLISH), rx, midY + 62f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c1; this.textSize = 19f * sc; this.letterSpacing = 0.12f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })

            val spTop = rect.bottom - 94f * sc
            val spBot = rect.bottom - 28f * sc
            val ptsY = floatArrayOf(0.72f, 0.48f, 0.25f, 0.34f, 0.18f, 0.56f)
            val stepX = (rr - rx) / (ptsY.size - 1)
            val curve = Path(); val fillCurve = Path()
            ptsY.forEachIndexed { idx, frac ->
                val px = rx + idx * stepX; val py = spTop + (spBot - spTop) * frac
                if (idx == 0) {
                    curve.moveTo(px, py); fillCurve.moveTo(px, spBot); fillCurve.lineTo(px, py)
                } else {
                    val prevX = rx + (idx - 1) * stepX; val prevY = spTop + (spBot - spTop) * ptsY[idx - 1]
                    val midX = (prevX + px) / 2f
                    curve.cubicTo(midX, prevY, midX, py, px, py)
                    fillCurve.cubicTo(midX, prevY, midX, py, px, py)
                }
            }
            fillCurve.lineTo(rr, spBot); fillCurve.close()

            canvas.drawPath(fillCurve, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(0f, spTop, 0f, spBot, Color.argb(72, Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            canvas.drawPath(curve, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; this.strokeWidth = 4.2f * sc; this.strokeCap = Paint.Cap.ROUND
                this.shader = LinearGradient(rx, 0f, rr, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
            val pkX = rx + 4 * stepX; val pkY = spTop + (spBot - spTop) * ptsY[4]
            canvas.drawCircle(pkX, pkY, 10f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = RadialGradient(pkX, pkY, 10f * sc, Color.argb(190, Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            canvas.drawCircle(pkX, pkY, 4.5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.WHITE })
        }
        return bmp
    }

    // #2b: Full Combined Dual-Pod Mechanical Chrono (used for in-app previews & API < 31 fallback)
    fun renderOrbitalSkyClock(ctx: Context, wDp: Int = 320, hDp: Int = 160): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 960)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pad = minOf(w, h) * 0.022f
        val sc = h / 460f
        val gap = 20f * sc

        val dialDia = (h - pad * 2f).coerceAtMost(w * 0.45f)
        val dialBmp = renderNativeAnalogDialBitmap(ctx, 460, tourbillon = false)
        val hrBmp = renderNativeAnalogHandBitmap(ctx, "hour", 460)
        val minBmp = renderNativeAnalogHandBitmap(ctx, "minute", 460)
        val secBmp = renderNativeAnalogHandBitmap(ctx, "second", 460)

        val cal = Calendar.getInstance()
        val hrDeg = ((cal.get(Calendar.HOUR) % 12) + cal.get(Calendar.MINUTE) / 60f) * 30f
        val minDeg = (cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60f) * 6f
        val secDeg = cal.get(Calendar.SECOND) * 6f

        val leftRect = RectF(pad, (h - dialDia) / 2f, pad + dialDia, (h + dialDia) / 2f)
        val bp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        c.drawBitmap(dialBmp, null, leftRect, bp)
        c.save(); c.rotate(hrDeg, leftRect.centerX(), leftRect.centerY()); c.drawBitmap(hrBmp, null, leftRect, bp); c.restore()
        c.save(); c.rotate(minDeg, leftRect.centerX(), leftRect.centerY()); c.drawBitmap(minBmp, null, leftRect, bp); c.restore()
        c.save(); c.rotate(secDeg, leftRect.centerX(), leftRect.centerY()); c.drawBitmap(secBmp, null, leftRect, bp); c.restore()
        dialBmp.recycle(); hrBmp.recycle(); minBmp.recycle(); secBmp.recycle()

        val wxBmp = renderDualPodWeatherPodOnly(ctx, ((wDp * 54) / 100).coerceAtLeast(140), hDp)
        val rightRect = RectF(leftRect.right + gap, pad, w - pad, h - pad)
        c.drawBitmap(wxBmp, null, rightRect, bp)
        wxBmp.recycle()
        return bmp
    }

    // #3: EDITORIAL SIGNATURE MONOLITH PRO (4x2 — Crisp Title-Case, Auto Year 2026->2027, Editable Name & Motto!)
    fun renderRoyalGreetingBanner(ctx: Context, wDp: Int = 320, hDp: Int = 160): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 960)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val pad = minOf(w, h) * 0.022f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val sc = h / 440f
        val photoUri = getWidgetPhotoUri(ctx, "wid_royal_greeting")
        val hasPhoto = photoUri.isNotBlank()
        val fgMain = if (hasPhoto) Color.WHITE else st.textMain

        val prefs = PrefsManager(ctx)
        val customNameOverride = NovaWidgetEffectsEngine.getWidgetMeta(ctx, "wid_royal_greeting").customTitle
        val rawName = customNameOverride.ifBlank { WidgetRefreshHelper.resolveFullUserName(ctx, prefs) }
        // Auto-convert lowercase "moh arshad" -> crisp Title Case "Moh Arshad"
        val fullName = rawName.trim().split(Regex("\\s+")).joinToString(" ") { word ->
            if (word.isBlank()) "" else word.lowercase(Locale.ENGLISH).replaceFirstChar { it.uppercaseChar() }
        }.ifBlank { "NovaPulse" }

        val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val greetWord = when (hr) {
            in 5..11 -> "GOOD MORNING"
            in 12..16 -> "GOOD AFTERNOON"
            in 17..20 -> "GOOD EVENING"
            else -> "GOOD NIGHT"
        }
        // Automatically rolls over on Jan 1 every year (2026 -> 2027 -> 2028...)!
        val yrStr = SimpleDateFormat("yyyy", Locale.ENGLISH).format(Date())
        val tagline = getCustomText(ctx, "wid_royal_greeting", "THINK DIFFERENT  •  CREATE INFINITE").uppercase(Locale.ENGLISH)

        drawPremiumCardShell(ctx, c, rect, 52f * sc, st, photoUri = photoUri, scrimAlpha = 164, showWatermark = false) { canvas ->
            // Subtle architectural diagonal light sheen
            val foilPath = Path().apply {
                moveTo(w * 0.60f, pad); lineTo(w * 0.78f, pad)
                lineTo(w * 0.46f, h - pad); lineTo(w * 0.28f, h - pad); close()
            }
            canvas.drawPath(foilPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(w * 0.28f, pad, w * 0.78f, h - pad, Color.TRANSPARENT, Color.argb(20, 255, 255, 255), Shader.TileMode.MIRROR)
            })

            // Giant subtle auto-year editorial watermark on right
            canvas.drawText(yrStr, w - pad - 28f * sc, h * 0.56f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(24, 255, 255, 255); this.textSize = 196f * sc
                this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); this.textAlign = Paint.Align.RIGHT
            })

            val leftX = pad + 40f * sc

            // Top Row: Crisp Glowing Accent Dot + Greeting Pill + Right Status Tag
            val gpTop = pad + 32f * sc
            val gpH = 44f * sc
            val gpRect = RectF(leftX, gpTop, leftX + 244f * sc, gpTop + gpH)
            drawGlassPill(canvas, gpRect, greetWord, 17f * sc, st.c2, st.isWhite, filledAccent = false)

            canvas.drawText("EDITION $yrStr", w - pad - 38f * sc, gpTop + 29f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c2; this.textSize = 17.5f * sc; this.letterSpacing = 0.14f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.RIGHT
            })

            // Glowing vertical accent spine beside the Editorial Display Name
            val spineTop = h * 0.36f; val spineBot = h * 0.66f
            canvas.drawRoundRect(RectF(leftX, spineTop, leftX + 8f * sc, spineBot), 4f * sc, 4f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(0f, spineTop, 0f, spineBot, st.c2, st.c1, Shader.TileMode.CLAMP)
            })

            // Crisp Editorial Display Name (replaces blurry lowercase cursive!)
            val nameX = leftX + 28f * sc
            val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
                this.textSize = 98f * sc
                this.letterSpacing = 0.01f
                this.shader = LinearGradient(
                    nameX, spineTop, w * 0.86f, spineBot,
                    intArrayOf(Color.WHITE, fgMain, st.c1),
                    floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
                )
                setShadowLayer(16f * sc, 0f, 4f * sc, Color.argb(185, 0, 0, 0))
            }
            val maxNameW = w - nameX - pad - 42f * sc
            while (nameP.measureText(fullName) > maxNameW && nameP.textSize > 44f * sc) nameP.textSize -= 2f
            val fmN = nameP.fontMetrics
            canvas.drawText(fullName, nameX, ((spineTop + spineBot) / 2f) - (fmN.ascent + fmN.descent) / 2f, nameP)

            // Bottom Matte-Carbon Ticker Capsule
            val tickH = 60f * sc
            val tickR = RectF(pad + 28f * sc, h - pad - 26f * sc - tickH, w - pad - 28f * sc, h - pad - 26f * sc)
            canvas.drawRoundRect(tickR, 22f * sc, 22f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(210, 4, 6, 11) })
            canvas.drawRoundRect(tickR, 22f * sc, 22f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; this.strokeWidth = 1.6f * sc; this.color = Color.argb(72, 255, 255, 255)
            })

            canvas.drawCircle(tickR.left + 26f * sc, tickR.centerY(), 5.5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = st.c2 })
            val tP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE; this.textSize = 18.5f * sc; this.letterSpacing = 0.14f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val fmT = tP.fontMetrics
            val tY = tickR.centerY() - (fmT.ascent + fmT.descent) / 2f
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(tagline, tP, tickR.width() * 0.68f), tickR.left + 44f * sc, tY, tP)

            val edP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c1; this.textSize = 17f * sc; this.letterSpacing = 0.14f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.RIGHT
            }
            val royalBrand = NovaPremiumSystem.resolveWatermarkText(ctx)
            if (royalBrand.isNotBlank()) canvas.drawText(royalBrand, tickR.right - 22f * sc, tY, edP)
        }
        return bmp
    }

    // #4: ASYMMETRIC SPLIT CALENDAR (4x1)
    fun renderWeeklyCalendarStrip(ctx: Context, wDp: Int = 320, hDp: Int = 96): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 1040)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val pad = minOf(w, h) * 0.03f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val sc = h / 300f
        val photoUri = getWidgetPhotoUri(ctx, "wid_weekly_calendar")
        val hasPhoto = photoUri.isNotBlank()
        val fgMain = if (hasPhoto) Color.WHITE else st.textMain
        val fgSub = if (hasPhoto) Color.parseColor("#CBD5E1") else st.textSub

        val cal = Calendar.getInstance()
        val todayDay = cal.get(Calendar.DAY_OF_MONTH)
        val todayDowStr = SimpleDateFormat("EEE", Locale.ENGLISH).format(cal.time).uppercase(Locale.ENGLISH)
        val monthShort = SimpleDateFormat("MMM", Locale.ENGLISH).format(cal.time).uppercase(Locale.ENGLISH)
        val monthFull = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)
        val weekStart = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY) }
        val dayChars = arrayOf("S", "M", "T", "W", "T", "F", "S")

        drawPremiumCardShell(ctx, c, rect, 48f * sc, st, photoUri = photoUri, scrimAlpha = 165) { canvas ->
            val heroW = (w * 0.245f).coerceIn(210f * sc, 270f * sc)
            val heroR = RectF(pad + 18f * sc, pad + 18f * sc, pad + 18f * sc + heroW, h - pad - 18f * sc)
            val heroFillCol = if (st.isNothing) st.c2 else st.c1
            val heroGradEnd = if (st.isNothing) Color.parseColor("#B91C1C") else st.c2
            canvas.drawRoundRect(heroR, 34f * sc, 34f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(heroR.left, heroR.top, heroR.right, heroR.bottom, heroFillCol, heroGradEnd, Shader.TileMode.CLAMP)
            })
            val heroInk = NovaWidgetEffectsEngine.contrastTextOn(heroFillCol)

            canvas.drawText("$todayDowStr  /  $monthShort", heroR.centerX(), heroR.top + 48f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = heroInk; this.textSize = 20f * sc; this.letterSpacing = 0.10f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.CENTER
            })
            val bigDP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = heroInk; this.textSize = 118f * sc
                this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); this.textAlign = Paint.Align.CENTER
            }
            val fmD = bigDP.fontMetrics
            canvas.drawText(todayDay.toString(), heroR.centerX(), (heroR.centerY() + 24f * sc) - (fmD.ascent + fmD.descent) / 2f, bigDP)

            val rightL = heroR.right + 28f * sc
            val rightR = w - pad - 28f * sc
            val headY = pad + 56f * sc

            canvas.drawText(monthFull, rightL, headY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = fgMain; this.textSize = 31f * sc; this.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            })
            val wkNum = cal.get(Calendar.WEEK_OF_YEAR)
            canvas.drawText("WK $wkNum", rightR, headY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c2; this.textSize = 21f * sc; this.letterSpacing = 0.10f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.RIGHT
            })

            canvas.drawLine(rightL, headY + 20f * sc, rightR, headY + 20f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.strokeWidth = 1.6f * sc; this.color = Color.argb(46, 255, 255, 255)
            })

            val colStep = (rightR - rightL) / 7f
            val tmp = weekStart.clone() as Calendar
            val lblY = headY + 62f * sc
            val numCy = h - pad - 72f * sc
            val dotY = h - pad - 28f * sc

            for (i in 0 until 7) {
                val cx = rightL + colStep * i + colStep / 2f
                val dNum = tmp.get(Calendar.DAY_OF_MONTH)
                val isToday = dNum == todayDay && tmp.get(Calendar.MONTH) == cal.get(Calendar.MONTH)

                canvas.drawText(dayChars[i], cx, lblY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = if (isToday) st.c2 else fgSub
                    this.textSize = 21f * sc; this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.CENTER
                })

                if (isToday) {
                    val ringR = 32f * sc
                    canvas.drawCircle(cx, numCy, ringR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.style = Paint.Style.STROKE; this.strokeWidth = 3.2f * sc; this.color = heroFillCol
                    })
                    canvas.drawCircle(cx, numCy, ringR - 2f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.color = Color.argb(42, Color.red(heroFillCol), Color.green(heroFillCol), Color.blue(heroFillCol))
                    })
                }

                val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = if (isToday) Color.WHITE else fgMain
                    this.textSize = if (isToday) 35f * sc else 32f * sc
                    this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); this.textAlign = Paint.Align.CENTER
                }
                val fm = numP.fontMetrics
                canvas.drawText(dNum.toString(), cx, numCy - (fm.ascent + fm.descent) / 2f, numP)

                if (isToday || i == 1 || i == 3 || i == 5) {
                    canvas.drawCircle(cx, dotY, if (isToday) 5f * sc else 3.5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.color = if (isToday) st.c2 else Color.argb(135, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1))
                    })
                }
                tmp.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return bmp
    }

    // #5: EXAM MISSION GATE HUD (4x1)
    fun renderExamHourglassHud(ctx: Context, wDp: Int = 320, hDp: Int = 96): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 1040)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val pad = minOf(w, h) * 0.03f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val sc = h / 290f
        val prefs = PrefsManager(ctx)
        val daysLeft = prefs.getDaysUntilExam()
        val pct = prefs.getCountdownProgress().coerceIn(0, 100)

        val cut = 34f * sc
        val octPath = buildChamferPath(rect, cut)

        drawPremiumCardShell(ctx, c, rect, 0f, st, customClipPath = octPath) { canvas ->
            val bevP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; this.strokeWidth = 3.6f * sc; this.strokeCap = Paint.Cap.ROUND; this.color = st.c2
            }
            val bOff = 12f * sc; val bLen = 28f * sc
            canvas.drawLine(rect.left + cut + bOff, rect.top + bOff, rect.left + cut + bOff + bLen, rect.top + bOff, bevP)
            canvas.drawLine(rect.right - cut - bOff - bLen, rect.top + bOff, rect.right - cut - bOff, rect.top + bOff, bevP)
            canvas.drawLine(rect.left + cut + bOff, rect.bottom - bOff, rect.left + cut + bOff + bLen, rect.bottom - bOff, bevP)
            canvas.drawLine(rect.right - cut - bOff - bLen, rect.bottom - bOff, rect.right - cut - bOff, rect.bottom - bOff, bevP)

            val r = (h * 0.355f).coerceAtMost(100f * sc)
            val rx = w - pad - r - 40f * sc
            val ry = h / 2f

            canvas.drawCircle(rx, ry, r * 1.24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = RadialGradient(rx, ry, r * 1.24f, Color.argb(95, Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            canvas.drawCircle(rx, ry, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.parseColor("#F003060E") })

            val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.STROKE; this.strokeWidth = 1.4f * sc; this.color = Color.argb(52, 255, 255, 255) }
            canvas.drawCircle(rx, ry, r * 0.66f, gridP)
            canvas.drawCircle(rx, ry, r * 0.34f, gridP)
            canvas.drawLine(rx - r, ry, rx + r, ry, gridP)
            canvas.drawLine(rx, ry - r, rx, ry + r, gridP)

            val radarArc = RectF(rx - r, ry - r, rx + r, ry + r)
            canvas.drawArc(radarArc, -110f, 65f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = SweepGradient(rx, ry, intArrayOf(Color.TRANSPARENT, Color.argb(120, Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2)), Color.TRANSPARENT), floatArrayOf(0f, 0.2f, 1f))
            })
            canvas.drawArc(radarArc, -90f, (360f * pct / 100f).coerceAtLeast(24f), false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; this.strokeWidth = 8.0f * sc; this.strokeCap = Paint.Cap.ROUND
                this.shader = LinearGradient(radarArc.left, radarArc.top, radarArc.right, radarArc.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
            })

            val dP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE; this.textSize = r * 0.72f
                this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); this.textAlign = Paint.Align.CENTER
                setShadowLayer(12f * sc, 0f, 0f, st.c2)
            }
            val fm = dP.fontMetrics
            canvas.drawText(daysLeft.toString(), rx, (ry - r * 0.12f) - (fm.ascent + fm.descent) / 2f, dP)
            canvas.drawText("DAYS", rx, ry + r * 0.44f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c2; this.textSize = r * 0.21f; this.letterSpacing = 0.16f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.CENTER
            })

            val lx = pad + 44f * sc
            val maxRight = rx - r - 38f * sc

            canvas.drawText("[ MISSION ACTIVE  |  ${prefs.getFormattedExamDate().uppercase(Locale.ENGLISH)} ]", lx, pad + 56f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c2; this.textSize = 20.5f * sc; this.letterSpacing = 0.09f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })

            val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.textMain; this.textSize = 44f * sc; this.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(prefs.boardExamTitle, titleP, maxRight - lx), lx, h * 0.53f, titleP)

            val barTop = h * 0.69f
            val barH = 22f * sc
            val barEnd = maxRight - 84f * sc
            val barR = RectF(lx, barTop, barEnd, barTop + barH)
            canvas.drawRoundRect(barR, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(56, 255, 255, 255) })
            val fillX = barR.left + barR.width() * (pct / 100f).coerceAtLeast(0.06f)
            val fillR = RectF(barR.left, barR.top, fillX, barR.bottom)
            canvas.drawRoundRect(fillR, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(fillR.left, 0f, fillR.right, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
            canvas.drawLine(fillR.left + 10f * sc, fillR.centerY(), (fillX - 8f * sc).coerceAtLeast(fillR.left + 12f * sc), fillR.centerY(), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(175, 255, 255, 255); this.strokeWidth = 4.2f * sc; this.strokeCap = Paint.Cap.ROUND
            })
            canvas.drawCircle(fillX, fillR.centerY(), 14f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = RadialGradient(fillX, fillR.centerY(), 14f * sc, Color.argb(225, Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            canvas.drawCircle(fillX, fillR.centerY(), 5.5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.WHITE })

            canvas.drawText("$pct%", maxRight, barR.centerY() + 10f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c1; this.textSize = 28f * sc; this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.RIGHT
            })
        }
        return bmp
    }

    // #6: SUPERCAR COCKPIT TELEMETRY (4x1 — Zero Emojis)
    fun renderDeviceMonitorHud(ctx: Context, wDp: Int = 320, hDp: Int = 96): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 1040)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val pad = minOf(w, h) * 0.03f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val sc = h / 280f

        val (batPct, charging) = readBatteryPctAndCharging(ctx)
        val storPct = readStorageUsedPct()
        val ramPct = readRamUsedPct(ctx)
        val (netTitle, netSub) = readNetworkLabel(ctx)

        drawPremiumCardShell(ctx, c, rect, 48f * sc, st) { canvas ->
            val inPad = pad + 26f * sc
            val gap = 18f * sc
            val podTop = pad + 22f * sc
            val podBot = h - pad - 22f * sc

            val rpmL = inPad
            val rpmR = inPad + (w - inPad * 2f) * 0.43f
            val rpmPod = RectF(rpmL, podTop, rpmR, podBot)
            canvas.drawRoundRect(rpmPod, 28f * sc, 28f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(175, 4, 6, 12) })
            canvas.drawRoundRect(rpmPod, 28f * sc, 28f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; this.strokeWidth = 1.5f * sc; this.color = Color.argb(56, 255, 255, 255)
            })

            fun drawSlantedRpmRow(topY: Float, label: String, pct: Int, colLow: Int, colHigh: Int) {
                val lx = rpmPod.left + 20f * sc; val rx = rpmPod.right - 20f * sc
                canvas.drawText(label, lx, topY + 20f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = st.textSub; this.textSize = 18f * sc; this.letterSpacing = 0.12f
                    this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                })
                canvas.drawText("$pct%", rx, topY + 20f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.WHITE; this.textSize = 22f * sc; this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.RIGHT
                })
                val segs = 14
                val lit = ((pct * segs) / 100f).roundToInt().coerceIn(1, segs)
                val barTop = topY + 32f * sc; val barH = 34f * sc
                val sGap = 6f * sc; val sw = ((rx - lx) - sGap * (segs - 1)) / segs
                val slant = 7f * sc
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until segs) {
                    val sx = lx + i * (sw + sGap)
                    val para = Path().apply {
                        moveTo(sx + slant, barTop); lineTo(sx + sw + slant, barTop)
                        lineTo(sx + sw, barTop + barH); lineTo(sx, barTop + barH); close()
                    }
                    if (i < lit) {
                        val t = i.toFloat() / (segs - 1).coerceAtLeast(1)
                        p.color = Color.rgb(
                            (Color.red(colLow) + (Color.red(colHigh) - Color.red(colLow)) * t).toInt(),
                            (Color.green(colLow) + (Color.green(colHigh) - Color.green(colLow)) * t).toInt(),
                            (Color.blue(colLow) + (Color.blue(colHigh) - Color.blue(colLow)) * t).toInt()
                        )
                    } else {
                        p.color = Color.argb(38, 255, 255, 255)
                    }
                    canvas.drawPath(para, p)
                }
            }
            drawSlantedRpmRow(rpmPod.top + 18f * sc, if (charging) "BATTERY CHG" else "BATTERY", batPct, Color.parseColor("#34D399"), st.c1)
            drawSlantedRpmRow(rpmPod.centerY() + 10f * sc, "RAM LOAD", ramPct, Color.parseColor("#818CF8"), st.c2)

            val tankL = rpmR + gap
            val tankW = (w - inPad * 2f) * 0.25f
            val tankPod = RectF(tankL, podTop, tankL + tankW, podBot)
            val tankClip = Path().apply { addRoundRect(tankPod, 28f * sc, 28f * sc, Path.Direction.CW) }
            canvas.drawPath(tankClip, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(185, 4, 6, 12) })

            canvas.save()
            canvas.clipPath(tankClip)
            val liquidH = tankPod.height() * (storPct / 100f).coerceIn(0.14f, 0.96f)
            val liqTop = tankPod.bottom - liquidH
            val wavePath = Path().apply {
                moveTo(tankPod.left, tankPod.bottom); lineTo(tankPod.left, liqTop)
                cubicTo(tankPod.left + tankW * 0.35f, liqTop - 16f * sc, tankPod.left + tankW * 0.65f, liqTop + 16f * sc, tankPod.right, liqTop)
                lineTo(tankPod.right, tankPod.bottom); close()
            }
            canvas.drawPath(wavePath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(0f, liqTop, 0f, tankPod.bottom, Color.argb(210, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)), Color.argb(220, Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2)), Shader.TileMode.CLAMP)
            })
            val grP = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(95, 255, 255, 255); this.strokeWidth = 2f * sc }
            for (g in 1..4) {
                val gy = tankPod.top + tankPod.height() * (g / 5f)
                canvas.drawLine(tankPod.right - 16f * sc, gy, tankPod.right - 4f * sc, gy, grP)
            }
            canvas.restore()

            canvas.drawPath(tankClip, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; this.strokeWidth = 1.8f * sc; this.color = Color.argb(105, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1))
            })
            canvas.drawText("ROM", tankPod.centerX(), tankPod.top + 38f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE; this.textSize = 18.5f * sc; this.letterSpacing = 0.14f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.CENTER
                setShadowLayer(8f * sc, 0f, 2f * sc, Color.argb(180, 0, 0, 0))
            })
            val stValP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE; this.textSize = 52f * sc
                this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); this.textAlign = Paint.Align.CENTER
                setShadowLayer(12f * sc, 0f, 3f * sc, Color.argb(200, 0, 0, 0))
            }
            val fmS = stValP.fontMetrics
            canvas.drawText("$storPct%", tankPod.centerX(), (tankPod.centerY() + 18f * sc) - (fmS.ascent + fmS.descent) / 2f, stValP)

            val netL = tankPod.right + gap
            val netPod = RectF(netL, podTop, w - inPad, podBot)
            canvas.drawRoundRect(netPod, 28f * sc, 28f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(175, 4, 6, 12) })
            canvas.drawRoundRect(netPod, 28f * sc, 28f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; this.strokeWidth = 1.6f * sc; this.color = Color.argb(65, Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2))
            })

            canvas.drawText(netTitle, netPod.left + 22f * sc, netPod.top + 48f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE; this.textSize = 38f * sc; this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            })
            canvas.drawCircle(netPod.right - 26f * sc, netPod.top + 32f * sc, 6.5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = if (netTitle == "OFF") Color.parseColor("#EF4444") else Color.parseColor("#34D399")
            })

            val bars = 5
            val bGap = 10f * sc
            val bAreaL = netPod.left + 22f * sc; val bAreaR = netPod.right - 22f * sc
            val bw = ((bAreaR - bAreaL) - bGap * (bars - 1)) / bars
            val bBaseY = netPod.bottom - 42f * sc
            val maxBH = 82f * sc
            val litBars = if (netTitle == "OFF") 0 else 5
            for (bi in 0 until bars) {
                val bh = maxBH * (0.28f + 0.18f * bi)
                val bx = bAreaL + bi * (bw + bGap)
                val br = RectF(bx, bBaseY - bh, bx + bw, bBaseY)
                canvas.drawRoundRect(br, 6f * sc, 6f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    if (bi < litBars) {
                        this.shader = LinearGradient(0f, br.top, 0f, br.bottom, st.c2, st.c1, Shader.TileMode.CLAMP)
                    } else {
                        this.color = Color.argb(42, 255, 255, 255)
                    }
                })
            }

            canvas.drawText(netSub, netPod.centerX(), netPod.bottom - 14f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c2; this.textSize = 16.5f * sc; this.letterSpacing = 0.12f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.CENTER
            })
        }
        return bmp
    }

    // #7: LIQUID PLASMA BATTERY PRO (2x2 — LIVE Sloshing Plasma Wave + Rising Bubbles when Charging!)
    fun renderBatteryPulseRing(
        ctx: Context,
        wDp: Int = 168,
        hDp: Int = 168,
        animPhase: Float = 0f,
        maxDimPx: Int = 600
    ): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, maxDimPx)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val m = minOf(w, h).toFloat()
        val pad = m * 0.024f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val pwr = NovaOmegaMaxHub.readLivePowerTelemetry(ctx)
        val batPct = pwr.pct
        val charging = pwr.isCharging
        val ph = ((animPhase % 1f) + 1f) % 1f
        val ang = ph * 2.0 * PI

        drawPremiumCardShell(ctx, c, rect, m * 0.14f, st) { canvas ->
            val fillFrac = (batPct / 100f).coerceIn(0.14f, 0.94f)
            val surfY = rect.bottom - rect.height() * fillFrac
            val waveAmp = m * (if (charging) 0.052f else 0.036f)

            val cWave1 = if (charging) pwr.modeAccent else st.c2
            val cWave2 = if (charging) Color.parseColor("#34D399") else st.c1

            // Phase-locked continuous sloshing dual plasma waves!
            val sinA = sin(ang).toFloat()
            val cosA = cos(ang).toFloat()

            val backWave = Path().apply {
                moveTo(rect.left, rect.bottom)
                lineTo(rect.left, surfY - waveAmp * 0.45f * cosA)
                cubicTo(
                    rect.left + rect.width() * 0.32f, surfY + waveAmp * (0.95f * sinA + 0.35f * cosA),
                    rect.left + rect.width() * 0.68f, surfY - waveAmp * (1.05f * sinA - 0.25f * cosA),
                    rect.right, surfY - waveAmp * 0.45f * cosA
                )
                lineTo(rect.right, rect.bottom); close()
            }
            canvas.drawPath(backWave, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(115, Color.red(cWave2), Color.green(cWave2), Color.blue(cWave2))
            })

            val frontWave = Path().apply {
                moveTo(rect.left, rect.bottom)
                lineTo(rect.left, surfY + waveAmp * 0.42f * sinA)
                cubicTo(
                    rect.left + rect.width() * 0.34f, surfY - waveAmp * (1.15f * cosA - 0.25f * sinA),
                    rect.left + rect.width() * 0.66f, surfY + waveAmp * (1.10f * cosA + 0.30f * sinA),
                    rect.right, surfY + waveAmp * 0.42f * sinA
                )
                lineTo(rect.right, rect.bottom); close()
            }
            canvas.drawPath(frontWave, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(
                    0f, surfY, 0f, rect.bottom,
                    intArrayOf(
                        Color.argb(232, Color.red(cWave1), Color.green(cWave1), Color.blue(cWave1)),
                        Color.argb(238, Color.red(cWave2), Color.green(cWave2), Color.blue(cWave2)),
                        Color.argb(248, 6, 10, 20)
                    ),
                    floatArrayOf(0f, 0.56f, 1f), Shader.TileMode.CLAMP
                )
            })

            val rimLine = Path().apply {
                moveTo(rect.left, surfY + waveAmp * 0.42f * sinA)
                cubicTo(
                    rect.left + rect.width() * 0.34f, surfY - waveAmp * (1.15f * cosA - 0.25f * sinA),
                    rect.left + rect.width() * 0.66f, surfY + waveAmp * (1.10f * cosA + 0.30f * sinA),
                    rect.right, surfY + waveAmp * 0.42f * sinA
                )
            }
            canvas.drawPath(rimLine, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; this.strokeWidth = (m * (if (charging) 0.009f else 0.007f)).coerceIn(2.4f, 5.4f)
                this.color = Color.argb(235, 255, 255, 255)
            })

            // Continuously rising electron energy bubbles!
            val bubP = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(if (charging) 195 else 135, 255, 255, 255) }
            val bubStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.STROKE; this.strokeWidth = (m * 0.0034f).coerceIn(1.2f, 2.2f); this.color = Color.argb(225, 255, 255, 255) }
            val bubbleSeeds = arrayOf(
                floatArrayOf(0.22f, 0.24f, 0.022f), floatArrayOf(0.76f, 0.36f, 0.028f),
                floatArrayOf(0.36f, 0.60f, 0.018f), floatArrayOf(0.66f, 0.70f, 0.022f),
                floatArrayOf(0.18f, 0.76f, 0.016f), floatArrayOf(0.82f, 0.16f, 0.018f),
                floatArrayOf(0.50f, 0.84f, 0.020f), floatArrayOf(0.48f, 0.44f, 0.016f)
            )
            for ((idx, b) in bubbleSeeds.withIndex()) {
                val riseFrac = if (charging) ((b[1] - ph + 1f) % 1f) else b[1]
                val swayX = if (charging) (sin(ang + idx * 1.1).toFloat() * 0.024f) else 0f
                val bx = rect.left + rect.width() * (b[0] + swayX).coerceIn(0.08f, 0.92f)
                val by = surfY + (rect.bottom - surfY) * riseFrac
                val br = m * b[2]
                if (by < rect.bottom - br * 1.5f && by > surfY + br * 0.8f) {
                    canvas.drawCircle(bx, by, br, bubP)
                    canvas.drawCircle(bx, by, br, bubStroke)
                }
            }

            // Top-Left Live Wattage or Core Tag
            val topTag = if (charging) String.format(Locale.ENGLISH, "%.1fW LIVE", pwr.watts) else String.format(Locale.ENGLISH, "%.1f°C CORE", pwr.tempC)
            canvas.drawText(topTag, pad + m * 0.072f, pad + m * 0.112f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = if (charging) cWave1 else Color.argb(215, 255, 255, 255)
                this.textSize = m * 0.042f; this.letterSpacing = 0.10f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                setShadowLayer(8f, 0f, 2f, Color.argb(190, 0, 0, 0))
            })

            val bCx = w - pad - m * 0.112f; val bCy = pad + m * 0.105f; val bR = m * 0.064f
            if (charging) {
                val pulseScale = 1.48f + 0.35f * (0.5f + 0.5f * sinA)
                canvas.drawCircle(bCx, bCy, bR * pulseScale, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = RadialGradient(bCx, bCy, bR * pulseScale, Color.argb(185, Color.red(cWave1), Color.green(cWave1), Color.blue(cWave1)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                })
            }
            canvas.drawCircle(bCx, bCy, bR, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(210, 4, 6, 12) })
            canvas.drawCircle(bCx, bCy, bR, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.STROKE; this.strokeWidth = 2.2f; this.color = cWave1 })
            val bSc = bR * 0.45f
            val bolt = Path().apply {
                moveTo(bCx + bSc * 0.25f, bCy - bSc * 1.25f); lineTo(bCx - bSc * 0.75f, bCy + bSc * 0.05f)
                lineTo(bCx - bSc * 0.05f, bCy + bSc * 0.05f); lineTo(bCx - bSc * 0.30f, bCy + bSc * 1.25f)
                lineTo(bCx + bSc * 0.78f, bCy - bSc * 0.10f); lineTo(bCx + bSc * 0.08f, bCy - bSc * 0.10f); close()
            }
            canvas.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = if (charging) cWave1 else Color.parseColor("#FACC15") })

            val cx = w / 2f; val cy = h * 0.46f
            val pctP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE; this.textSize = m * 0.255f
                this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); this.textAlign = Paint.Align.CENTER
                setShadowLayer(16f, 0f, 4f, Color.argb(225, 0, 0, 0))
            }
            val fm = pctP.fontMetrics
            canvas.drawText("$batPct%", cx, cy - (fm.ascent + fm.descent) / 2f, pctP)

            if (charging) {
                val subStat = String.format(Locale.ENGLISH, "%.1fV  |  %.1fA  |  %.0f°C", pwr.voltageV, pwr.currentA, pwr.tempC)
                canvas.drawText(subStat, cx, cy + m * 0.185f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.WHITE; this.textSize = m * 0.036f; this.letterSpacing = 0.06f
                    this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.CENTER
                    setShadowLayer(10f, 0f, 2f, Color.argb(220, 0, 0, 0))
                })
            }

            val pillW = w * 0.74f; val pillH = m * 0.098f
            val pRect = RectF(cx - pillW / 2f, h - pad - m * 0.065f - pillH, cx + pillW / 2f, h - pad - m * 0.065f)
            drawGlassPill(canvas, pRect, if (charging) pwr.modeCode else "ENERGY CORE", m * 0.036f, cWave1, isLightCard = false, filledAccent = charging)
        }
        return bmp
    }

    // #8: SPATIAL 3D PHOTO PRISM (2x2)
    fun renderStackedPhotoFolder(ctx: Context, wDp: Int = 168, hDp: Int = 168): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 640)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val m = minOf(w, h).toFloat()
        val pad = m * 0.024f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val uris = getFolderPhotoUris(ctx)
        val idx = if (uris.isNotEmpty()) prefs(ctx).getInt("folder_photo_index", 0) % uris.size else 0

        if (uris.isEmpty()) {
            drawPremiumCardShell(ctx, c, rect, m * 0.14f, st) { canvas ->
                val cx = w / 2f; val cy = h * 0.44f
                val cw = m * 0.42f; val ch = m * 0.48f
                for ((rot, ox, oy, al) in listOf(
                    floatArrayOf(-12f, -m * 0.07f, 0f, 105f),
                    floatArrayOf(0f, 0f, 0f, 165f),
                    floatArrayOf(10f, m * 0.07f, 0f, 235f)
                )) {
                    canvas.save(); canvas.translate(cx + ox, cy + oy); canvas.rotate(rot)
                    val r = RectF(-cw / 2f, -ch / 2f, cw / 2f, ch / 2f)
                    canvas.drawRoundRect(r, m * 0.06f, m * 0.06f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(al.toInt(), 10, 12, 20) })
                    canvas.drawRoundRect(r, m * 0.06f, m * 0.06f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.STROKE; this.strokeWidth = 2.6f; this.color = Color.argb(al.toInt(), 255, 255, 255) })
                    canvas.restore()
                }
                val plusP = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = st.c2; this.strokeWidth = 6f; this.strokeCap = Paint.Cap.ROUND }
                val pr = m * 0.058f
                canvas.drawLine(cx + m * 0.07f - pr, cy, cx + m * 0.07f + pr, cy, plusP)
                canvas.drawLine(cx + m * 0.07f, cy - pr, cx + m * 0.07f, cy + pr, plusP)
                canvas.drawText("Add Photos in Studio", cx, h - pad - m * 0.095f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = st.textSub; this.textSize = m * 0.048f; this.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); this.textAlign = Paint.Align.CENTER
                })
            }
            return bmp
        }

        val cx = w / 2f; val cy = h / 2f
        val cardW = w * 0.80f; val cardH = h * 0.80f
        val cardR = m * 0.115f

        val proGoldPrism = NovaPremiumSystem.isProGoldActive(ctx)
        val frontBmp = loadSampledPhoto(ctx, uris[idx], cardW.toInt().coerceAtLeast(380), cardH.toInt().coerceAtLeast(380))
        val bleedCol = if (proGoldPrism) NovaPremiumSystem.GOLD_MID else if (frontBmp != null) extractDominantGlowColor(frontBmp, st.c2) else st.c2

        c.drawCircle(cx, cy, m * 0.49f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = RadialGradient(cx, cy, m * 0.49f, Color.argb(155, Color.red(bleedCol), Color.green(bleedCol), Color.blue(bleedCol)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })

        fun drawPrismLayer(rotDeg: Float, offX: Float, offY: Float, preloaded: Bitmap?, photoUri: String?, scale: Float, borderAl: Int, isFront: Boolean) {
            if (preloaded == null && photoUri == null) return
            c.save(); c.translate(cx + offX, cy + offY); c.rotate(rotDeg); c.scale(scale, scale)
            val cr = RectF(-cardW / 2f, -cardH / 2f, cardW / 2f, cardH / 2f)
            val cp = Path().apply { addRoundRect(cr, cardR, cardR, Path.Direction.CW) }

            c.drawRoundRect(RectF(cr.left, cr.top + 14f, cr.right, cr.bottom + 14f), cardR, cardR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(185, 0, 0, 0)
                this.maskFilter = BlurMaskFilter(20f, BlurMaskFilter.Blur.NORMAL)
            })

            c.save(); c.clipPath(cp)
            val photo = preloaded ?: loadSampledPhoto(ctx, photoUri, cardW.toInt().coerceAtLeast(360), cardH.toInt().coerceAtLeast(360))
            if (photo != null) {
                drawCenterCropPhoto(c, photo, cr, imgAlpha = 255)
                if (preloaded == null) photo.recycle()
            }
            if (isFront) {
                val prismGlint = Path().apply {
                    moveTo(cr.left + cardW * 0.10f, cr.top); lineTo(cr.left + cardW * 0.34f, cr.top)
                    lineTo(cr.left, cr.top + cardH * 0.36f); lineTo(cr.left, cr.top + cardH * 0.14f); close()
                }
                c.drawPath(prismGlint, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(38, 255, 255, 255) })
                c.drawRect(RectF(cr.left, cr.bottom - cardH * 0.24f, cr.right, cr.bottom), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = LinearGradient(0f, cr.bottom - cardH * 0.24f, 0f, cr.bottom, Color.TRANSPARENT, Color.argb(155, 0, 0, 0), Shader.TileMode.CLAMP)
                })
            }
            c.restore()

            c.drawPath(cp, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; this.strokeWidth = if (isFront) (if (proGoldPrism) 4.4f else 3.6f) else 2.6f
                if (proGoldPrism) {
                    this.shader = LinearGradient(
                        cr.left, cr.top, cr.right, cr.bottom,
                        intArrayOf(NovaPremiumSystem.GOLD_BRIGHT, NovaPremiumSystem.GOLD_MID, NovaPremiumSystem.GOLD_DEEP, NovaPremiumSystem.GOLD_LIGHT),
                        floatArrayOf(0f, 0.36f, 0.70f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    this.alpha = borderAl
                } else {
                    this.color = Color.argb(borderAl, 255, 255, 255)
                }
            })
            c.restore()
        }

        if (uris.size >= 3) drawPrismLayer(-9.5f, -m * 0.056f, m * 0.016f, null, uris[(idx + 2) % uris.size], 0.88f, 130, false)
        if (uris.size >= 2) drawPrismLayer(7.5f, m * 0.052f, m * 0.012f, null, uris[(idx + 1) % uris.size], 0.94f, 185, false)
        drawPrismLayer(0f, 0f, -m * 0.010f, frontBmp, null, 1.0f, 250, true)
        frontBmp?.recycle()

        if (uris.size > 1) {
            val badgeTxt = "${idx + 1}/${uris.size}"
            val bw = m * 0.165f; val bh = m * 0.076f
            val br = RectF(cx + cardW / 2f - m * 0.042f - bw, cy + cardH / 2f - m * 0.042f - bh, cx + cardW / 2f - m * 0.042f, cy + cardH / 2f - m * 0.042f)
            drawGlassPill(c, br, badgeTxt, m * 0.036f, bleedCol, isLightCard = false, filledAccent = false)

            val dotCount = uris.size.coerceAtMost(5)
            val dStartX = cx - cardW / 2f + m * 0.062f
            for (di in 0 until dotCount) {
                val activeD = (di == (idx % dotCount))
                c.drawCircle(dStartX + di * m * 0.034f, br.centerY(), if (activeD) m * 0.011f else m * 0.007f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = if (activeD) Color.WHITE else Color.argb(135, 255, 255, 255)
                })
            }
        }
        return bmp
    }

    // #9: SWISS EDITORIAL QUOTE POSTER (2x2 — Zero Emojis)
    fun renderQuotePhotoCard(ctx: Context, wDp: Int = 168, hDp: Int = 168): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 600)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val m = minOf(w, h).toFloat()
        val pad = m * 0.024f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val photoUri = getWidgetPhotoUri(ctx, "wid_quote_photo")
        val hasPhoto = photoUri.isNotBlank()
        val fgMain = if (hasPhoto) Color.WHITE else st.textMain

        val qIdx = prefs(ctx).getInt("quote_card_idx", 0) % DEFAULT_QUOTES.size
        val customQ = prefs(ctx).getString("custom_text_wid_quote_photo", "")?.trim().orEmpty()
        val quoteTxt = (if (customQ.isNotBlank()) customQ else DEFAULT_QUOTES[qIdx]).uppercase(Locale.ENGLISH)

        drawPremiumCardShell(ctx, c, rect, m * 0.14f, st, photoUri = photoUri, scrimAlpha = 168) { canvas ->
            val lx = pad + m * 0.075f
            val rx = w - pad - m * 0.075f

            val headY = pad + m * 0.105f
            canvas.drawCircle(lx + m * 0.014f, headY - m * 0.012f, m * 0.014f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = st.c2 })
            canvas.drawText("ISSUE 0${qIdx + 1}", lx + m * 0.044f, headY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = fgMain; this.textSize = m * 0.036f; this.letterSpacing = 0.14f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            canvas.drawText("0${qIdx + 1}/0${DEFAULT_QUOTES.size}", rx, headY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.textSub; this.textSize = m * 0.034f; this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.RIGHT
            })

            val ruleTop = headY + m * 0.036f
            canvas.drawLine(lx, ruleTop, rx, ruleTop, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.strokeWidth = 2.0f; this.color = Color.argb(65, 255, 255, 255) })

            val solidP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = fgMain; this.textSize = m * 0.118f
                this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            }
            val hollowP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; this.strokeWidth = m * 0.0065f
                this.color = Color.argb(225, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1))
                this.textSize = m * 0.118f
                this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            }

            val lines = LiquidGlassWidgetPainter.wrapLines(quoteTxt, solidP, rx - lx, maxLines = 4)
            val lineH = m * 0.132f
            val totalH = lines.size * lineH
            var y = (h * 0.54f) - (totalH / 2f) + lineH * 0.72f
            lines.forEachIndexed { li, ln ->
                when {
                    li == 0 && lines.size >= 2 -> canvas.drawText(ln, lx, y, hollowP)
                    li == lines.lastIndex && lines.size >= 2 -> {
                        solidP.color = st.c2
                        canvas.drawText(ln, lx, y, solidP)
                    }
                    else -> {
                        solidP.color = fgMain
                        canvas.drawText(ln, lx, y, solidP)
                    }
                }
                y += lineH
            }

            val botRuleY = h - pad - m * 0.125f
            canvas.drawLine(lx, botRuleY, rx, botRuleY, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.strokeWidth = 1.8f; this.color = Color.argb(52, 255, 255, 255) })

            val footY = h - pad - m * 0.062f
            canvas.drawText("SWISS POSTER", lx, footY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.textSub; this.textSize = m * 0.030f; this.letterSpacing = 0.12f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            canvas.drawText("TAP NEXT >", rx, footY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c2; this.textSize = m * 0.032f; this.letterSpacing = 0.10f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.RIGHT
            })
        }
        return bmp
    }

    // #10: EDITABLE CUSTOM ID CARD (2x2 — Flagship Brushed-Gold Metal VIP Edition + Clean Standard Edition)
    fun renderProfileRankCard(ctx: Context, wDp: Int = 168, hDp: Int = 168): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 600)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val m = minOf(w, h).toFloat()
        val pad = m * 0.022f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val bgPhotoUri = getWidgetPhotoUri(ctx, "wid_profile_rank")
        val hasBg = bgPhotoUri.isNotBlank()
        val fgMain = if (hasBg) Color.WHITE else st.textMain
        val fgSub = if (hasBg) Color.parseColor("#CBD5E1") else st.textSub

        val isVip = NovaPremiumSystem.hasProAccess(ctx)
        val proGoldShellDone = NovaPremiumSystem.isProGoldActive(ctx) && !(st.isWhite && !hasBg)
        val isBasic = NovaPremiumSystem.hasBasicAccess(ctx)
        val isFounder = NovaPremiumSystem.isAdminUser() && NovaPremiumSystem.getAdminPreviewOverride(ctx) == "real"
        val isLife = NovaPremiumSystem.isLifetimeVip(ctx)
        val hasWm = NovaPremiumSystem.resolveWatermarkText(ctx).isNotBlank()

        val goldBright = Color.parseColor("#FEF9C3")
        val goldLight = Color.parseColor("#FDE047")
        val goldMid = Color.parseColor("#EAB308")
        val goldWarm = Color.parseColor("#CA8A04")
        val goldDeep = Color.parseColor("#854D0E")
        val accentMain = if (isVip) goldMid else st.c2
        val accentSec = if (isVip) goldLight else st.c1

        val cid = getCustomIdConfig(ctx)
        val dpUri = PrefsManager(ctx).devPhotoUri
        val xpFrac = (cid.progressPct / 100f).coerceIn(0.05f, 1f)

        drawPremiumCardShell(
            ctx = ctx,
            c = c,
            rect = rect,
            radius = m * 0.135f,
            sp = st,
            photoUri = bgPhotoUri,
            scrimAlpha = if (isVip) 184 else 165,
            showWatermark = true
        ) { canvas ->
            if (isVip && !proGoldShellDone) {
                canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        intArrayOf(
                            Color.argb(66, 250, 204, 21),
                            Color.argb(16, 12, 14, 22),
                            Color.argb(42, 180, 83, 9)
                        ),
                        floatArrayOf(0f, 0.52f, 1f),
                        Shader.TileMode.CLAMP
                    )
                })
                val traceP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    this.strokeWidth = 1.6f
                    this.color = Color.argb(40, 253, 224, 71)
                }
                val nodeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.FILL
                    this.color = Color.argb(60, 253, 224, 71)
                }
                val t1 = Path().apply {
                    moveTo(w * 0.56f, h * 0.76f)
                    lineTo(w * 0.66f, h * 0.67f)
                    lineTo(w * 0.66f, h * 0.54f)
                    lineTo(w * 0.78f, h * 0.44f)
                }
                val t2 = Path().apply {
                    moveTo(w * 0.68f, h * 0.76f)
                    lineTo(w * 0.77f, h * 0.67f)
                    lineTo(w * 0.87f, h * 0.67f)
                }
                val t3 = Path().apply {
                    moveTo(w * 0.44f, h * 0.76f)
                    lineTo(w * 0.52f, h * 0.68f)
                    lineTo(w * 0.52f, h * 0.60f)
                }
                canvas.drawPath(t1, traceP)
                canvas.drawPath(t2, traceP)
                canvas.drawPath(t3, traceP)
                canvas.drawCircle(w * 0.78f, h * 0.44f, 3.4f, nodeP)
                canvas.drawCircle(w * 0.87f, h * 0.67f, 3.4f, nodeP)
                canvas.drawCircle(w * 0.52f, h * 0.60f, 3.0f, nodeP)
            } else {
                val sheen = Path().apply {
                    moveTo(w * 0.48f, pad); lineTo(w * 0.68f, pad)
                    lineTo(w * 0.24f, h - pad); lineTo(w * 0.06f, h - pad); close()
                }
                canvas.drawPath(sheen, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.argb(20, 255, 255, 255)
                })
            }

            // Inner metallic double-bevel frame lifted cleanly ABOVE bottom micro-watermark so ZERO overlap!
            val innerSide = m * 0.038f
            val innerTop = m * 0.038f
            val innerBottom = if (hasWm) m * 0.062f else m * 0.038f
            val innerR = RectF(
                rect.left + innerSide,
                rect.top + innerTop,
                rect.right - innerSide,
                rect.bottom - innerBottom
            )

            if (isVip && !proGoldShellDone) {
                canvas.drawRoundRect(
                    RectF(rect.left + 2f, rect.top + 2f, rect.right - 2f, rect.bottom - 2f),
                    m * 0.132f, m * 0.132f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.style = Paint.Style.STROKE
                        this.strokeWidth = 3.2f
                        this.shader = LinearGradient(
                            rect.left, rect.top, rect.right, rect.bottom,
                            intArrayOf(goldBright, goldMid, goldDeep, goldLight),
                            floatArrayOf(0f, 0.36f, 0.70f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                )
                canvas.drawRoundRect(innerR, m * 0.095f, m * 0.095f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    this.strokeWidth = 1.9f
                    this.shader = LinearGradient(
                        innerR.left, innerR.top, innerR.right, innerR.bottom,
                        intArrayOf(goldLight, Color.argb(85, 255, 255, 255), goldMid, goldDeep),
                        floatArrayOf(0f, 0.34f, 0.72f, 1f),
                        Shader.TileMode.CLAMP
                    )
                })
                val rvOff = m * 0.024f
                val rvR = m * 0.006f
                val rvPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(175, 254, 240, 138) }
                canvas.drawCircle(innerR.left + rvOff, innerR.top + rvOff, rvR, rvPaint)
                canvas.drawCircle(innerR.right - rvOff, innerR.top + rvOff, rvR, rvPaint)
                canvas.drawCircle(innerR.left + rvOff, innerR.bottom - rvOff, rvR, rvPaint)
                canvas.drawCircle(innerR.right - rvOff, innerR.bottom - rvOff, rvR, rvPaint)

                canvas.drawCircle(w * 0.23f, h * 0.31f, m * 0.30f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = RadialGradient(
                        w * 0.23f, h * 0.31f, m * 0.30f,
                        Color.argb(58, 250, 204, 21),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                })
            }

            val leftX = innerR.left + m * 0.048f
            val rightX = innerR.right - m * 0.048f
            val headY = innerR.top + m * 0.068f

            val tierTag = when {
                isFounder -> "FOUNDER ADMIN"
                isLife -> "LIFETIME VIP"
                isVip -> "PRO VIP CARD"
                isBasic -> "BASIC PASS"
                else -> "CUSTOM ID"
            }
            canvas.drawCircle(leftX + m * 0.010f, headY - m * 0.010f, m * 0.011f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = if (isVip) goldLight else if (isBasic) Color.parseColor("#38BDF8") else Color.parseColor("#34D399")
            })
            canvas.drawText(tierTag, leftX + m * 0.032f, headY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = if (isVip) goldBright else st.textSub
                this.textSize = m * 0.030f
                this.letterSpacing = 0.11f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            canvas.drawText(cid.idCode.uppercase(Locale.ENGLISH).take(12), rightX, headY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = if (isVip) goldLight else accentMain
                this.textSize = m * 0.029f
                this.letterSpacing = 0.10f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                this.textAlign = Paint.Align.RIGHT
            })

            val r = m * 0.136f
            val dpCx = leftX + r + m * 0.008f
            val dpCy = headY + m * 0.088f + r

            val dpPath = Path().apply { addCircle(dpCx, dpCy, r - 4f, Path.Direction.CW) }
            canvas.save(); canvas.clipPath(dpPath)
            val dpBmp = loadSampledPhoto(ctx, dpUri, (r * 2.4f).toInt(), (r * 2.4f).toInt())
            if (dpBmp != null) {
                drawCenterCropPhoto(canvas, dpBmp, RectF(dpCx - r, dpCy - r, dpCx + r, dpCy + r))
                dpBmp.recycle()
            } else {
                canvas.drawRect(RectF(dpCx - r, dpCy - r, dpCx + r, dpCy + r), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = LinearGradient(
                        dpCx - r, dpCy - r, dpCx + r, dpCy + r,
                        Color.parseColor("#182032"), Color.parseColor("#05060A"), Shader.TileMode.CLAMP
                    )
                })
                val initP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = if (isVip) goldLight else Color.WHITE
                    this.textSize = r * 0.85f
                    this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    this.textAlign = Paint.Align.CENTER
                }
                val fmI = initP.fontMetrics
                canvas.drawText(cid.displayName.take(1).uppercase(Locale.ENGLISH), dpCx, dpCy - (fmI.ascent + fmI.descent) / 2f, initP)
            }
            canvas.restore()

            canvas.drawCircle(dpCx, dpCy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                this.strokeWidth = m * (if (isVip) 0.013f else 0.010f)
                this.shader = LinearGradient(dpCx - r, dpCy - r, dpCx + r, dpCy + r, accentSec, accentMain, Shader.TileMode.CLAMP)
            })
            if (isVip) {
                canvas.drawCircle(dpCx, dpCy, r + m * 0.011f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    this.strokeWidth = 1.6f
                    this.color = Color.argb(115, 254, 240, 138)
                })
            }

            if (cid.showCrown || isVip) {
                val crS = m * 0.034f
                val crY = dpCy - r - crS * 0.62f
                val cr = Path().apply {
                    moveTo(dpCx - crS * 0.92f, crY + crS * 0.44f)
                    lineTo(dpCx - crS * 1.05f, crY - crS * 0.40f)
                    lineTo(dpCx - crS * 0.38f, crY + crS * 0.05f)
                    lineTo(dpCx, crY - crS * 0.72f)
                    lineTo(dpCx + crS * 0.38f, crY + crS * 0.05f)
                    lineTo(dpCx + crS * 1.05f, crY - crS * 0.40f)
                    lineTo(dpCx + crS * 0.92f, crY + crS * 0.44f)
                    close()
                }
                canvas.drawPath(cr, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = LinearGradient(dpCx - crS, crY - crS, dpCx + crS, crY + crS, goldBright, goldWarm, Shader.TileMode.CLAMP)
                })
            }

            // RIGHT PANEL: Luxury Rounded Brushed-Gold Capsule Plate + Symmetrical EMV Chip & Class Pill!
            val plateL = dpCx + r + m * 0.056f
            val plateTop = dpCy - r + m * 0.008f
            val plateH = m * 0.132f
            val plateRect = RectF(plateL, plateTop, rightX, plateTop + plateH)
            val plateRad = plateH * 0.48f

            canvas.drawRoundRect(plateRect, plateRad, plateRad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(
                    plateRect.left, plateRect.top, plateRect.right, plateRect.bottom,
                    if (isVip) intArrayOf(goldBright, goldLight, goldMid, goldWarm)
                    else intArrayOf(accentSec, accentMain),
                    if (isVip) floatArrayOf(0f, 0.32f, 0.70f, 1f) else null,
                    Shader.TileMode.CLAMP
                )
            })
            canvas.drawRoundRect(
                RectF(plateRect.left + 2.5f, plateRect.top + 2.5f, plateRect.right - 2.5f, plateRect.bottom - 2.5f),
                plateRad - 2f, plateRad - 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    this.strokeWidth = 1.6f
                    this.color = Color.argb(120, 255, 255, 255)
                }
            )
            val plateInk = if (isVip) Color.parseColor("#181003") else NovaWidgetEffectsEngine.contrastTextOn(accentMain)
            val rkTxt = cid.badgePlate.uppercase(Locale.ENGLISH).take(10)
            val rkP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = plateInk
                this.textSize = if (rkTxt.length > 7) m * 0.048f else m * 0.060f
                this.letterSpacing = 0.06f
                this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
                this.textAlign = Paint.Align.CENTER
            }
            val fmR = rkP.fontMetrics
            canvas.drawText(rkTxt, plateRect.centerX(), plateRect.centerY() - (fmR.ascent + fmR.descent) / 2f, rkP)

            val subTop = plateRect.bottom + m * 0.036f
            val subH = m * 0.076f
            if (isVip) {
                val chipW = m * 0.104f
                val chipR = RectF(plateL, subTop, plateL + chipW, subTop + subH)
                canvas.drawRoundRect(chipR, m * 0.016f, m * 0.016f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = LinearGradient(chipR.left, chipR.top, chipR.right, chipR.bottom, goldBright, goldWarm, Shader.TileMode.CLAMP)
                })
                canvas.drawRoundRect(chipR, m * 0.016f, m * 0.016f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE; this.strokeWidth = 1.5f; this.color = goldDeep
                })
                val chLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.argb(165, 92, 42, 8); this.strokeWidth = 1.6f; this.style = Paint.Style.STROKE
                }
                canvas.drawLine(chipR.left + chipW * 0.34f, chipR.top + 3f, chipR.left + chipW * 0.34f, chipR.bottom - 3f, chLine)
                canvas.drawLine(chipR.left + chipW * 0.66f, chipR.top + 3f, chipR.left + chipW * 0.66f, chipR.bottom - 3f, chLine)
                canvas.drawLine(chipR.left + 3f, chipR.centerY(), chipR.right - 3f, chipR.centerY(), chLine)
                canvas.drawRoundRect(
                    RectF(chipR.left + chipW * 0.34f, chipR.top + subH * 0.28f, chipR.left + chipW * 0.66f, chipR.bottom - subH * 0.28f),
                    3f, 3f, chLine
                )

                val pillR = RectF(chipR.right + m * 0.024f, subTop, rightX, subTop + subH)
                canvas.drawRoundRect(pillR, subH / 2f, subH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.argb(175, 9, 12, 20)
                })
                canvas.drawRoundRect(pillR, subH / 2f, subH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE; this.strokeWidth = 1.6f; this.color = Color.argb(190, 234, 179, 8)
                })
                val pillP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = goldBright
                    this.textSize = m * 0.028f
                    this.letterSpacing = 0.08f
                    this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    this.textAlign = Paint.Align.CENTER
                }
                val fmP = pillP.fontMetrics
                canvas.drawText(
                    cid.miniPill.uppercase(Locale.ENGLISH).take(10),
                    pillR.centerX(),
                    pillR.centerY() - (fmP.ascent + fmP.descent) / 2f,
                    pillP
                )
            } else {
                val pillR = RectF(plateL, subTop, rightX, subTop + subH)
                drawGlassPill(canvas, pillR, cid.miniPill.uppercase(Locale.ENGLISH).take(12), m * 0.030f, Color.parseColor("#38BDF8"), isLightCard = false, filledAccent = false)
            }

            val nameY = dpCy + r + m * 0.098f
            val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.textSize = m * 0.068f
                this.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                if (isVip) {
                    this.shader = LinearGradient(leftX, nameY - 28f, rightX, nameY, Color.WHITE, goldBright, Shader.TileMode.CLAMP)
                } else {
                    this.color = fgMain
                }
            }
            val availNameW = (rightX - leftX) - (if (isVip) m * 0.078f else 0f)
            val drawnName = LiquidGlassWidgetPainter.ellipsizeText(cid.displayName, nameP, availNameW)
            canvas.drawText(drawnName, leftX, nameY, nameP)

            if (isVip) {
                val vCx = (leftX + nameP.measureText(drawnName) + m * 0.044f).coerceAtMost(rightX - m * 0.024f)
                val vCy = nameY - m * 0.023f
                val vR = m * 0.024f
                canvas.drawCircle(vCx, vCy, vR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = LinearGradient(vCx - vR, vCy - vR, vCx + vR, vCy + vR, goldBright, goldMid, Shader.TileMode.CLAMP)
                })
                val tick = Path().apply {
                    moveTo(vCx - vR * 0.44f, vCy + vR * 0.02f)
                    lineTo(vCx - vR * 0.08f, vCy + vR * 0.36f)
                    lineTo(vCx + vR * 0.46f, vCy - vR * 0.34f)
                }
                canvas.drawPath(tick, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    this.strokeWidth = 3.2f
                    this.strokeCap = Paint.Cap.ROUND
                    this.strokeJoin = Paint.Join.ROUND
                    this.color = Color.parseColor("#140D02")
                })
            }

            val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = if (isVip) Color.parseColor("#FDE68A") else accentMain
                this.textSize = m * 0.031f
                this.letterSpacing = 0.09f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            canvas.drawText(
                LiquidGlassWidgetPainter.ellipsizeText(cid.roleText.uppercase(Locale.ENGLISH), subP, rightX - leftX),
                leftX,
                nameY + m * 0.048f,
                subP
            )

            val barY = innerR.bottom - m * 0.125f
            val barH = m * 0.022f
            val cells = 10
            val cGap = m * 0.012f
            val cellW = ((rightX - leftX) - cGap * (cells - 1)) / cells
            val litCells = (xpFrac * cells).roundToInt().coerceIn(0, cells)
            val fillP = Paint(Paint.ANTI_ALIAS_FLAG)
            val strokeCellP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                this.strokeWidth = 1.4f
                this.color = if (isVip) Color.argb(95, 250, 204, 21) else Color.argb(65, 255, 255, 255)
            }
            for (ci in 0 until cells) {
                val sx = leftX + ci * (cellW + cGap)
                val segR = RectF(sx, barY, sx + cellW, barY + barH)
                if (ci < litCells) {
                    fillP.shader = LinearGradient(leftX, 0f, rightX, 0f, accentMain, accentSec, Shader.TileMode.CLAMP)
                    canvas.drawRoundRect(segR, barH / 2f, barH / 2f, fillP)
                } else {
                    fillP.shader = null
                    fillP.color = Color.argb(42, 255, 255, 255)
                    canvas.drawRoundRect(segR, barH / 2f, barH / 2f, fillP)
                    canvas.drawRoundRect(segR, barH / 2f, barH / 2f, strokeCellP)
                }
            }

            val footY = innerR.bottom - m * 0.046f
            val footP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = fgSub
                this.textSize = m * 0.031f
                this.letterSpacing = 0.06f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            canvas.drawText(cid.leftStat.uppercase(Locale.ENGLISH).take(14), leftX, footY, footP)
            footP.textAlign = Paint.Align.RIGHT
            footP.color = if (isVip) goldBright else Color.parseColor("#34D399")
            canvas.drawText(cid.rightStat.uppercase(Locale.ENGLISH).take(16), rightX, footY, footP)
        }
        return bmp
    }
}

// ================= 10 SEPARATE ASPECT-AWARE ANDROID APP WIDGET PROVIDERS =================

class CyberFlipClockWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_TIME_CHANGED || a == Intent.ACTION_DATE_CHANGED) updateAll(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, CyberFlipClockWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            NovaWidgetEffectsEngine.withWidgetScope(ctx, "wid_cyber_flip") {
                val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 320, 160)
                val views = RemoteViews(ctx.packageName, R.layout.widget_cyber_flip_clock)
                views.setImageViewBitmap(R.id.ivCyberFlipSky, NovaPremiumWidgetsHub.renderCyberFlipSkyLayer(ctx, wDp, hDp))
                views.setImageViewBitmap(R.id.ivCyberFlipPeaks, NovaPremiumWidgetsHub.renderCyberFlipPeaksLayer(ctx, wDp, hDp))
                views.setOnClickPendingIntent(R.id.cyberFlipRoot, WidgetRefreshHelper.buildDirectPhoneClockPendingIntent(ctx, 11001 + id))
                WidgetRefreshHelper.safeUpdate(mgr, id, views)
            }
        }
    }
}

/**
 * Dual-Pod Mechanical Chrono Provider — Uses Native Android 12+ AnalogClock for EXACT 1-Second Smooth Ticking!
 */
class OrbitalSkyClockWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_TIME_CHANGED || a == Intent.ACTION_DATE_CHANGED) updateAll(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, OrbitalSkyClockWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            NovaWidgetEffectsEngine.withWidgetScope(ctx, "wid_orbital_sky") {
                val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 320, 160)
                val views = RemoteViews(ctx.packageName, R.layout.widget_dual_pod_chrono)
                val clockPi = WidgetRefreshHelper.buildDirectPhoneClockPendingIntent(ctx, 11101 + id)
                val weatherPi = WidgetRefreshHelper.buildDirectPhoneWeatherPendingIntent(ctx, 11151 + id)
    
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    views.setViewVisibility(R.id.ivDualPodFallback, View.GONE)
                    views.setViewVisibility(R.id.dualPodLiveContainer, View.VISIBLE)
                    val dialBmp = NovaPremiumWidgetsHub.renderNativeAnalogDialBitmap(ctx, 460, tourbillon = false)
                    val hrBmp = NovaPremiumWidgetsHub.renderNativeAnalogHandBitmap(ctx, "hour", 460)
                    val minBmp = NovaPremiumWidgetsHub.renderNativeAnalogHandBitmap(ctx, "minute", 460)
                    val secBmp = NovaPremiumWidgetsHub.renderNativeAnalogHandBitmap(ctx, "second", 460)
                    views.setIcon(R.id.dualPodAnalogClock, "setDial", Icon.createWithBitmap(dialBmp))
                    views.setIcon(R.id.dualPodAnalogClock, "setHourHand", Icon.createWithBitmap(hrBmp))
                    views.setIcon(R.id.dualPodAnalogClock, "setMinuteHand", Icon.createWithBitmap(minBmp))
                    views.setIcon(R.id.dualPodAnalogClock, "setSecondHand", Icon.createWithBitmap(secBmp))
                    val wxBmp = NovaPremiumWidgetsHub.renderDualPodWeatherPodOnly(ctx, ((wDp * 54) / 100).coerceAtLeast(140), hDp)
                    views.setImageViewBitmap(R.id.ivDualPodWeather, wxBmp)
                    views.setOnClickPendingIntent(R.id.dualPodClockSlot, clockPi)
                    views.setOnClickPendingIntent(R.id.ivDualPodWeather, weatherPi)
                } else {
                    views.setViewVisibility(R.id.dualPodLiveContainer, View.GONE)
                    views.setViewVisibility(R.id.ivDualPodFallback, View.VISIBLE)
                    views.setImageViewBitmap(R.id.ivDualPodFallback, NovaPremiumWidgetsHub.renderOrbitalSkyClock(ctx, wDp, hDp))
                    views.setOnClickPendingIntent(R.id.dualPodRoot, clockPi)
                }
                WidgetRefreshHelper.safeUpdate(mgr, id, views)
            }
        }
    }
}

class RoyalGreetingBannerWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_TIME_CHANGED || a == Intent.ACTION_DATE_CHANGED) updateAll(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, RoyalGreetingBannerWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            NovaWidgetEffectsEngine.withWidgetScope(ctx, "wid_royal_greeting") {
                val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 320, 160)
                NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderRoyalGreetingBanner(ctx, wDp, hDp), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 11201 + id))
            }
        }
    }
}

class WeeklyCalendarStripWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_DATE_CHANGED || a == Intent.ACTION_TIME_CHANGED) updateAll(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, WeeklyCalendarStripWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            NovaWidgetEffectsEngine.withWidgetScope(ctx, "wid_weekly_calendar") {
                val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 320, 96)
                NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderWeeklyCalendarStrip(ctx, wDp, hDp), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 11301 + id))
            }
        }
    }
}

class ExamHourglassWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_DATE_CHANGED) updateAll(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, ExamHourglassWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            NovaWidgetEffectsEngine.withWidgetScope(ctx, "wid_exam_hourglass") {
                val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 320, 96)
                NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderExamHourglassHud(ctx, wDp, hDp), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 11401 + id))
            }
        }
    }
}

class DeviceMonitorHudWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS) updateAll(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, DeviceMonitorHudWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            NovaWidgetEffectsEngine.withWidgetScope(ctx, "wid_device_monitor") {
                val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 320, 96)
                NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderDeviceMonitorHud(ctx, wDp, hDp), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 11501 + id))
            }
        }
    }
}

class BatteryPulseRingWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_POWER_CONNECTED || a == Intent.ACTION_POWER_DISCONNECTED) {
            updateAll(context)
        }
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, BatteryPulseRingWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            NovaWidgetEffectsEngine.withWidgetScope(ctx, "wid_battery_pulse") {
                val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 168, 168)
                val pwr = NovaOmegaMaxHub.readLivePowerTelemetry(ctx)
                val views = RemoteViews(ctx.packageName, R.layout.widget_live_charging)
                val pi = PendingIntent.getBroadcast(
                    ctx, 11601 + id,
                    Intent(ctx, BatteryPulseRingWidgetProvider::class.java).apply { action = BootReceiver.ACTION_REFRESH_WIDGETS },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.chargeAnimRoot, pi)
                if (pwr.isCharging) {
                    views.setViewVisibility(R.id.ivChargeStatic, View.GONE)
                    views.setViewVisibility(R.id.vfChargeLive, View.VISIBLE)
                    views.setInt(R.id.vfChargeLive, "setFlipInterval", 115)
                    val fIds = intArrayOf(
                        R.id.ivChargeF0, R.id.ivChargeF1, R.id.ivChargeF2, R.id.ivChargeF3,
                        R.id.ivChargeF4, R.id.ivChargeF5, R.id.ivChargeF6, R.id.ivChargeF7
                    )
                    for (i in 0 until 8) {
                        val bmp = NovaPremiumWidgetsHub.renderBatteryPulseRing(ctx, wDp, hDp, animPhase = i / 8f, maxDimPx = 260)
                        views.setImageViewBitmap(fIds[i], bmp)
                    }
                } else {
                    views.setViewVisibility(R.id.vfChargeLive, View.GONE)
                    views.setViewVisibility(R.id.ivChargeStatic, View.VISIBLE)
                    views.setImageViewBitmap(R.id.ivChargeStatic, NovaPremiumWidgetsHub.renderBatteryPulseRing(ctx, wDp, hDp, animPhase = 0f, maxDimPx = 600))
                }
                WidgetRefreshHelper.safeUpdate(mgr, id, views)
            }
        }
    }
}

class StackedPhotoFolderWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            NovaPremiumWidgetsHub.ACTION_CYCLE_PHOTO_FOLDER -> NovaPremiumWidgetsHub.cycleFolderPhoto(context)
            BootReceiver.ACTION_REFRESH_WIDGETS -> updateAll(context)
        }
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, StackedPhotoFolderWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) =
            NovaWidgetEffectsEngine.withWidgetScope(ctx, "wid_photo_folder") {
                val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 168, 168)
                val pi = if (NovaPremiumWidgetsHub.getFolderPhotoUris(ctx).isEmpty()) {
                    WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 11701 + id)
                } else {
                    PendingIntent.getBroadcast(
                        ctx, 11701 + id,
                        Intent(ctx, StackedPhotoFolderWidgetProvider::class.java).apply {
                            action = NovaPremiumWidgetsHub.ACTION_CYCLE_PHOTO_FOLDER
                            setPackage(ctx.packageName)
                            addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                            data = Uri.parse("novapulse://photo_folder/$id")
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                }
                NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderStackedPhotoFolder(ctx, wDp, hDp), pi)
            }
    }
}

class QuotePhotoCardWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            NovaPremiumWidgetsHub.ACTION_CYCLE_QUOTE_CARD -> NovaPremiumWidgetsHub.cycleQuoteCard(context)
            BootReceiver.ACTION_REFRESH_WIDGETS -> updateAll(context)
        }
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, QuotePhotoCardWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) =
            NovaWidgetEffectsEngine.withWidgetScope(ctx, "wid_quote_photo") {
                val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 168, 168)
                val pi = PendingIntent.getBroadcast(
                    ctx, 11801 + id,
                    Intent(ctx, QuotePhotoCardWidgetProvider::class.java).apply {
                        action = NovaPremiumWidgetsHub.ACTION_CYCLE_QUOTE_CARD
                        setPackage(ctx.packageName)
                        addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                        data = Uri.parse("novapulse://quote_card/$id")
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderQuotePhotoCard(ctx, wDp, hDp), pi)
            }
    }
}

class ProfileRankCardWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS) updateAll(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, ProfileRankCardWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            NovaWidgetEffectsEngine.withWidgetScope(ctx, "wid_profile_rank") {
                val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 168, 168)
                NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderProfileRankCard(ctx, wDp, hDp), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_ID_EDITOR, 11901 + id))
            }
        }
    }
}
