package com.darkeio.studypulse

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.view.View
import android.widget.RemoteViews
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * NovaRebornWidgets v1.0 — 6 Flagship Swiss Editorial / Nothing OS Home Screen Widgets
 *
 * 1) wid_reborn_island   (4x1) -> Dynamic Island Now-Bar PRO (Live Time + Weather + Battery/45W + Tap-to-Cycle Pill + BG)
 * 2) wid_reborn_typo     (2x2) -> Editorial Vertical Typo Clock PRO (60s Trace Rim + 3 Typo Styles + BG + Tag)
 * 3) wid_reborn_folder   (2x2) -> Monochrome Carbon App Folder PRO (4 Clickable Monochrome Tiles + DEV/STUDY/CHILL + BG)
 * 4) wid_reborn_timeline (4x2) -> Live Day Timeline & Next-Up PRO (05:30->23:00 Live Rail + Editable NOW/NEXT + BG)
 * 5) wid_reborn_polaroid (2x2) -> Issue 01 Motion Polaroid (Animated VIDEO + GIF + Static PHOTO via native ViewFlipper!)
 * 6) wid_reborn_monolith (2x2) -> Minimalist Countdown Monolith (Giant Editorial Numeral + Progress Rail + BG)
 */
object NovaRebornHub {

    private const val PREFS_NAME = "novapulse_reborn_widgets_v1"

    const val ACTION_CYCLE_ISLAND_PILL = "com.darkeio.studypulse.CYCLE_ISLAND_PILL"
    const val ACTION_CYCLE_TYPO_STYLE = "com.darkeio.studypulse.CYCLE_TYPO_STYLE"
    const val ACTION_CYCLE_FOLDER_PACK = "com.darkeio.studypulse.CYCLE_FOLDER_PACK"

    const val TYPO_HOLLOW = 0
    const val TYPO_DUOTONE = 1
    const val TYPO_SPLIT = 2

    const val FOLDER_PACK_DEV = 0
    const val FOLDER_PACK_STUDY = 1
    const val FOLDER_PACK_CHILL = 2

    data class RebornWidgetSpec(
        val id: String,
        val title: String,
        val sizeTag: String,
        val category: String,
        val desc: String,
        val providerClass: Class<*>
    )

    val ALL_REBORN_SPECS = listOf(
        RebornWidgetSpec(
            id = "wid_reborn_polaroid",
            title = "Issue 01 Motion Polaroid",
            sizeTag = "2x2",
            category = "CLASSIC",
            desc = "Camera viewfinder frame with Animated Video, GIF & Static Photo playback",
            providerClass = PolaroidMotionWidgetProvider::class.java
        ),
        RebornWidgetSpec(
            id = "wid_reborn_island",
            title = "Dynamic Island Now-Bar PRO",
            sizeTag = "4x1",
            category = "CLOCK",
            desc = "Slim all-in-one pill: live clock, weather, battery/Watts & tap-to-cycle status + BG",
            providerClass = DynamicIslandNowBarWidgetProvider::class.java
        ),
        RebornWidgetSpec(
            id = "wid_reborn_typo",
            title = "Editorial Vertical Typo Clock",
            sizeTag = "2x2",
            category = "CLOCK",
            desc = "Stacked HH/MM numerals (Hollow/Duotone/Split), outer rim trace, date & custom BG",
            providerClass = EditorialTypoClockWidgetProvider::class.java
        ),
        RebornWidgetSpec(
            id = "wid_reborn_folder",
            title = "Monochrome Carbon App Folder",
            sizeTag = "2x2",
            category = "CLASSIC",
            desc = "4 recessed monochrome app launch tiles (DEV / STUDY / CHILL packs) + custom BG",
            providerClass = CarbonAppFolderWidgetProvider::class.java
        ),
        RebornWidgetSpec(
            id = "wid_reborn_timeline",
            title = "Live Day Timeline & Next-Up",
            sizeTag = "4x2",
            category = "STUDY",
            desc = "05:30 to 23:00 live day needle rail + editable NOW & NEXT UP blocks + custom BG",
            providerClass = DayTimelineWidgetProvider::class.java
        ),
        RebornWidgetSpec(
            id = "wid_reborn_monolith",
            title = "Minimalist Countdown Monolith",
            sizeTag = "2x2",
            category = "STUDY",
            desc = "Ultra-clean giant days-left monolith synced with exam date + custom BG",
            providerClass = CountdownMonolithWidgetProvider::class.java
        )
    )

    data class PolaroidMotionConfig(
        val mediaUri: String = "",
        val mediaType: String = "", // "video", "gif", "photo", ""
        val issueTag: String = "ISSUE 01",
        val caption: String = "WINTER FRAME",
        val dateStamp: String = "",
        val flipMs: Int = 180
    )

    data class TimelineConfig(
        val nowTitle: String = "Physics Revision",
        val nowTime: String = "NOW",
        val nextTitle: String = "Organic PYQs",
        val nextTime: String = "20:30"
    )

    data class FolderTile(
        val code: String,
        val label: String,
        val pkgList: List<String>,
        val fallbackAction: String
    )

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // ================= CONFIG GETTERS / SETTERS =================

    fun getPolaroidConfig(ctx: Context): PolaroidMotionConfig {
        val p = prefs(ctx)
        return PolaroidMotionConfig(
            mediaUri = p.getString("pol_uri", "") ?: "",
            mediaType = p.getString("pol_type", "") ?: "",
            issueTag = p.getString("pol_issue", "ISSUE 01")?.takeIf { it.isNotBlank() } ?: "ISSUE 01",
            caption = p.getString("pol_cap", "WINTER FRAME")?.takeIf { it.isNotBlank() } ?: "WINTER FRAME",
            dateStamp = p.getString("pol_date", "") ?: "",
            flipMs = p.getInt("pol_flip", 85).coerceIn(65, 260)
        )
    }

    fun savePolaroidConfig(ctx: Context, cfg: PolaroidMotionConfig) {
        prefs(ctx).edit()
            .putString("pol_uri", cfg.mediaUri.trim())
            .putString("pol_type", cfg.mediaType.trim())
            .putString("pol_issue", cfg.issueTag.trim().ifBlank { "ISSUE 01" })
            .putString("pol_cap", cfg.caption.trim().ifBlank { "WINTER FRAME" })
            .putString("pol_date", cfg.dateStamp.trim())
            .putInt("pol_flip", cfg.flipMs.coerceIn(65, 260))
            .apply()
    }

    fun detectMediaType(ctx: Context, uri: Uri): String {
        val mime = try { ctx.contentResolver.getType(uri)?.lowercase(Locale.ENGLISH) ?: "" } catch (_: Throwable) { "" }
        val path = uri.toString().lowercase(Locale.ENGLISH)
        return when {
            mime.startsWith("video/") || path.endsWith(".mp4") || path.endsWith(".webm") || path.endsWith(".mkv") || path.endsWith(".mov") || path.endsWith(".3gp") -> "video"
            mime == "image/gif" || path.endsWith(".gif") -> "gif"
            else -> "photo"
        }
    }

    fun getIslandPillIdx(ctx: Context): Int = prefs(ctx).getInt("island_pill_idx", 0) % 3
    fun cycleIslandPillIdx(ctx: Context) {
        val next = (getIslandPillIdx(ctx) + 1) % 3
        prefs(ctx).edit().putInt("island_pill_idx", next).apply()
    }

    fun getTypoStyle(ctx: Context): Int = prefs(ctx).getInt("typo_style", TYPO_HOLLOW).coerceIn(0, 2)
    fun setTypoStyle(ctx: Context, s: Int) {
        prefs(ctx).edit().putInt("typo_style", s.coerceIn(0, 2)).apply()
    }
    fun cycleTypoStyle(ctx: Context) = setTypoStyle(ctx, (getTypoStyle(ctx) + 1) % 3)

    fun getFolderPack(ctx: Context): Int = prefs(ctx).getInt("folder_pack", FOLDER_PACK_DEV).coerceIn(0, 2)
    fun setFolderPack(ctx: Context, pIdx: Int) {
        prefs(ctx).edit().putInt("folder_pack", pIdx.coerceIn(0, 2)).apply()
    }
    fun cycleFolderPack(ctx: Context) = setFolderPack(ctx, (getFolderPack(ctx) + 1) % 3)

    fun getFolderPackName(packIdx: Int): String = when (packIdx) {
        FOLDER_PACK_STUDY -> "STUDY"
        FOLDER_PACK_CHILL -> "CHILL"
        else -> "DEV"
    }

    fun getFolderTilesForPack(packIdx: Int): List<FolderTile> = when (packIdx) {
        FOLDER_PACK_STUDY -> listOf(
            FolderTile("PDF", "READER", emptyList(), WidgetRefreshHelper.ACTION_OPEN_STUDY_HUB),
            FolderTile("NOTE", "NOTES", emptyList(), WidgetRefreshHelper.ACTION_OPEN_NOTES),
            FolderTile("CLK", "CLOCK", listOf("com.transsion.deskclock", "com.google.android.deskclock", "com.android.deskclock"), WidgetRefreshHelper.ACTION_OPEN_CLOCK),
            FolderTile("WEB", "CHROME", listOf("com.android.chrome", "com.brave.browser"), WidgetRefreshHelper.ACTION_OPEN_GOOGLE_SEARCH)
        )
        FOLDER_PACK_CHILL -> listOf(
            FolderTile("MUS", "MUSIC", emptyList(), WidgetRefreshHelper.ACTION_OPEN_MUSIC),
            FolderTile("YT", "YOUTUBE", listOf("com.google.android.youtube"), WidgetRefreshHelper.ACTION_OPEN_HOME),
            FolderTile("CAM", "CAMERA", listOf("com.transsion.camera", "com.android.camera", "com.google.android.GoogleCamera"), "camera"),
            FolderTile("WA", "CHAT", listOf("com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger"), WidgetRefreshHelper.ACTION_OPEN_SOCIAL)
        )
        else -> listOf(
            FolderTile("WEB", "CHROME", listOf("com.android.chrome", "com.brave.browser"), WidgetRefreshHelper.ACTION_OPEN_GOOGLE_SEARCH),
            FolderTile("MAIL", "GMAIL", listOf("com.google.android.gm"), WidgetRefreshHelper.ACTION_OPEN_HOME),
            FolderTile("YT", "YOUTUBE", listOf("com.google.android.youtube"), WidgetRefreshHelper.ACTION_OPEN_HOME),
            FolderTile("SET", "SYSTEM", emptyList(), "settings")
        )
    }

    fun getTimelineConfig(ctx: Context): TimelineConfig {
        val p = prefs(ctx)
        return TimelineConfig(
            nowTitle = p.getString("tl_now_t", "Physics Revision")?.takeIf { it.isNotBlank() } ?: "Physics Revision",
            nowTime = p.getString("tl_now_tm", "NOW")?.takeIf { it.isNotBlank() } ?: "NOW",
            nextTitle = p.getString("tl_next_t", "Organic PYQs")?.takeIf { it.isNotBlank() } ?: "Organic PYQs",
            nextTime = p.getString("tl_next_tm", "20:30")?.takeIf { it.isNotBlank() } ?: "20:30"
        )
    }

    fun saveTimelineConfig(ctx: Context, cfg: TimelineConfig) {
        prefs(ctx).edit()
            .putString("tl_now_t", cfg.nowTitle.trim().ifBlank { "Physics Revision" })
            .putString("tl_now_tm", cfg.nowTime.trim().ifBlank { "NOW" })
            .putString("tl_next_t", cfg.nextTitle.trim().ifBlank { "Organic PYQs" })
            .putString("tl_next_tm", cfg.nextTime.trim().ifBlank { "20:30" })
            .apply()
    }

    private fun computeSize(wDp: Int, hDp: Int, maxPx: Int): Pair<Int, Int> {
        val ratio = (wDp.toFloat() / hDp.coerceAtLeast(1).toFloat()).coerceIn(0.65f, 4.4f)
        return if (ratio >= 1f) maxPx to (maxPx / ratio).roundToInt().coerceIn(200, maxPx)
        else (maxPx * ratio).roundToInt().coerceIn(220, maxPx) to maxPx
    }

    // ================= #1: DYNAMIC ISLAND NOW-BAR PRO (4x1) =================

    fun renderDynamicIslandNowBar(ctx: Context, wDp: Int = 324, hDp: Int = 78): Bitmap {
        val (w, h) = computeSize(wDp, hDp, 860)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = NovaPremiumWidgetsHub.resolveStyle(ctx)
        val meta = NovaWidgetEffectsEngine.getWidgetMeta(ctx, "wid_reborn_island")
        val pad = minOf(w, h) * 0.045f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val radius = rect.height() / 2f
        val sc = h / 220f
        val scrimA = ((meta.scrimPct * 255) / 100).coerceIn(55, 238)

        val now = Date()
        val timeStr = SimpleDateFormat("hh:mm", Locale.ENGLISH).format(now)
        val weather = PrefsManager(ctx).getCachedWeather()
        val tempTxt = if (weather != null) "${weather.tempC}°" else "19°"
        val pwr = NovaOmegaMaxHub.readLivePowerTelemetry(ctx)
        val prefsMgr = PrefsManager(ctx)
        val pillIdx = getIslandPillIdx(ctx)

        val statusTxt = meta.customTitle.ifBlank {
            when (pillIdx) {
                0 -> "${prefsMgr.getDaysUntilExam()}D EXAM"
                1 -> {
                    val trk = NovaMusicEngine.currentTrack?.title ?: "NOVAMUSIC"
                    if (NovaMusicEngine.isPlaying) "PLAY ${trk.take(8).uppercase(Locale.ENGLISH)}" else "MUSIC IDLE"
                }
                else -> "${prefsMgr.dailyGoalMinutes / 60}H FOCUS"
            }
        }.uppercase(Locale.ENGLISH).take(13)

        NovaPremiumWidgetsHub.drawPremiumCardShell(ctx, c, rect, radius, st, photoUri = meta.bgPhotoUri, scrimAlpha = scrimA) { canvas ->
            val cy = rect.centerY()
            val divP = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(55, 255, 255, 255); this.strokeWidth = 2f * sc }

            // SLOT 1: Pulsing 1s Accent Dot + Live Time
            val s1X = rect.left + 38f * sc
            canvas.drawCircle(s1X + 8f * sc, cy, 13f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = RadialGradient(s1X + 8f * sc, cy, 13f * sc, Color.argb(180, Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            canvas.drawCircle(s1X + 8f * sc, cy, 6.5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = st.c2 })

            val timeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE; this.textSize = 54f * sc
                this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            }
            val fmT = timeP.fontMetrics
            canvas.drawText(timeStr, s1X + 28f * sc, cy - (fmT.ascent + fmT.descent) / 2f, timeP)

            val d1X = rect.left + rect.width() * 0.27f
            canvas.drawLine(d1X, rect.top + 38f * sc, d1X, rect.bottom - 38f * sc, divP)

            // SLOT 2: Weather Icon Dot + Temp
            val s2Cx = rect.left + rect.width() * 0.37f
            val wCol = Color.parseColor("#FACC15")
            canvas.drawCircle(s2Cx - 38f * sc, cy, 14f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = wCol })
            val wxP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE; this.textSize = 44f * sc
                this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            }
            val fmW = wxP.fontMetrics
            canvas.drawText(tempTxt, s2Cx - 12f * sc, cy - (fmW.ascent + fmW.descent) / 2f, wxP)

            val d2X = rect.left + rect.width() * 0.48f
            canvas.drawLine(d2X, rect.top + 38f * sc, d2X, rect.bottom - 38f * sc, divP)

            // SLOT 3: Live Battery % + Mini Charging Bar (or Watt tag when charging!)
            val s3L = d2X + 20f * sc
            val batCol = if (pwr.isCharging) pwr.modeAccent else Color.parseColor("#34D399")
            val batStr = if (pwr.isCharging) "${pwr.pct}% ${pwr.watts.roundToInt()}W" else "${pwr.pct}%"
            val batP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = batCol; this.textSize = 31f * sc
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            canvas.drawText(batStr, s3L, cy - 4f * sc, batP)
            val barW = 112f * sc; val barH = 10f * sc
            val barR = RectF(s3L, cy + 16f * sc, s3L + barW, cy + 16f * sc + barH)
            canvas.drawRoundRect(barR, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(46, 255, 255, 255) })
            canvas.drawRoundRect(RectF(barR.left, barR.top, barR.left + barW * (pwr.pct / 100f).coerceIn(0.08f, 1f), barR.bottom), barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = batCol })

            // SLOT 4: Tap-to-Cycle Accent Pill on Right
            val pW = 248f * sc; val pH = 96f * sc
            val pR = RectF(rect.right - 26f * sc - pW, cy - pH / 2f, rect.right - 26f * sc, cy + pH / 2f)
            canvas.drawRoundRect(pR, pH / 2f, pH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(pR.left, 0f, pR.right, 0f, st.c2, st.c1, Shader.TileMode.CLAMP)
            })
            val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = NovaWidgetEffectsEngine.contrastTextOn(st.c2)
                this.textSize = 26f * sc; this.letterSpacing = 0.08f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.CENTER
            }
            val fmS = sp.fontMetrics
            canvas.drawText(statusTxt, pR.centerX(), pR.centerY() - (fmS.ascent + fmS.descent) / 2f, sp)
        }
        return bmp
    }

    // ================= #2: EDITORIAL VERTICAL TYPO CLOCK PRO (2x2) =================

    fun renderEditorialTypoClock(ctx: Context, wDp: Int = 168, hDp: Int = 168): Bitmap {
        val (w, h) = computeSize(wDp, hDp, 600)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = NovaPremiumWidgetsHub.resolveStyle(ctx)
        val meta = NovaWidgetEffectsEngine.getWidgetMeta(ctx, "wid_reborn_typo")
        val typoMode = getTypoStyle(ctx)
        val m = minOf(w, h).toFloat()
        val pad = m * 0.026f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val scrimA = ((meta.scrimPct * 255) / 100).coerceIn(52, 238)

        val cal = Calendar.getInstance()
        val now = cal.time
        val hh = SimpleDateFormat("hh", Locale.ENGLISH).format(now)
        val mm = SimpleDateFormat("mm", Locale.ENGLISH).format(now)
        val secFrac = cal.get(Calendar.SECOND) / 60f
        val vDate = SimpleDateFormat("EEE  dd  MMM", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        val cornerTag = meta.customTitle.ifBlank { "LKO • UP" }.uppercase(Locale.ENGLISH).take(12)

        NovaPremiumWidgetsHub.drawPremiumCardShell(ctx, c, rect, m * 0.14f, st, photoUri = meta.bgPhotoUri, scrimAlpha = scrimA) { canvas ->
            val lx = pad + m * 0.072f
            val topY = pad + m * 0.10f

            // Top-left editable location/status tag + accent dot
            canvas.drawCircle(lx + m * 0.012f, topY - m * 0.012f, m * 0.013f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = st.c2 })
            canvas.drawText(cornerTag, lx + m * 0.042f, topY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.textSub; this.textSize = m * 0.036f; this.letterSpacing = 0.14f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })

            // Stacked Giant Editorial Numerals (HH on top, MM below)
            val bigSz = m * 0.385f
            val numX = pad + m * 0.068f
            val hhY = h * 0.50f
            val mmY = h * 0.87f

            val solidWhiteP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE; this.textSize = bigSz
                this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); this.letterSpacing = -0.04f
            }
            val hollowP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; this.strokeWidth = m * 0.012f
                this.color = st.c2; this.textSize = bigSz
                this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); this.letterSpacing = -0.04f
            }
            val accentSolidP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c2; this.textSize = bigSz
                this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); this.letterSpacing = -0.04f
            }

            when (typoMode) {
                TYPO_DUOTONE -> {
                    canvas.drawText(hh, numX, hhY, solidWhiteP)
                    canvas.drawText(mm, numX, mmY, accentSolidP)
                }
                TYPO_SPLIT -> {
                    canvas.drawText(hh, numX, hhY, hollowP)
                    canvas.drawText(mm, numX, mmY, solidWhiteP)
                }
                else -> {
                    canvas.drawText(hh, numX, hhY, solidWhiteP)
                    canvas.drawText(mm, numX, mmY, hollowP)
                }
            }

            // Right Edge Rotated Vertical Editorial Date Stamp
            canvas.save()
            val vX = w - pad - m * 0.088f
            val vY = h * 0.54f
            canvas.rotate(-90f, vX, vY)
            canvas.drawText(vDate, vX, vY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(215, 255, 255, 255); this.textSize = m * 0.042f; this.letterSpacing = 0.22f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.CENTER
            })
            canvas.restore()

            // Outer 60-Second Progress Trace Bar along bottom margin
            val railY = h - pad - m * 0.045f
            val railL = lx; val railR = w - pad - m * 0.072f
            canvas.drawLine(railL, railY, railR, railY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(46, 255, 255, 255); this.strokeWidth = 5f; this.strokeCap = Paint.Cap.ROUND
            })
            val endX = railL + (railR - railL) * secFrac.coerceIn(0.06f, 1f)
            canvas.drawLine(railL, railY, endX, railY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(railL, 0f, railR, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
                this.strokeWidth = 5.5f; this.strokeCap = Paint.Cap.ROUND
            })
        }
        return bmp
    }

    // ================= #3: MONOCHROME CARBON APP FOLDER PRO (2x2) =================

    fun renderCarbonAppFolder(ctx: Context, wDp: Int = 168, hDp: Int = 168): Bitmap {
        val (w, h) = computeSize(wDp, hDp, 600)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = NovaPremiumWidgetsHub.resolveStyle(ctx)
        val meta = NovaWidgetEffectsEngine.getWidgetMeta(ctx, "wid_reborn_folder")
        val packIdx = getFolderPack(ctx)
        val tiles = getFolderTilesForPack(packIdx)
        val m = minOf(w, h).toFloat()
        val pad = m * 0.024f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val scrimA = ((meta.scrimPct * 255) / 100).coerceIn(55, 238)

        NovaPremiumWidgetsHub.drawPremiumCardShell(ctx, c, rect, m * 0.14f, st, photoUri = meta.bgPhotoUri, scrimAlpha = scrimA) { canvas ->
            val lx = pad + m * 0.068f; val rx = w - pad - m * 0.068f
            val headY = pad + m * 0.10f

            val titleTxt = meta.customTitle.ifBlank { "CARBON DOCK" }.uppercase(Locale.ENGLISH).take(13)
            canvas.drawText(titleTxt, lx, headY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE; this.textSize = m * 0.040f; this.letterSpacing = 0.12f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            canvas.drawText(getFolderPackName(packIdx), rx, headY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c2; this.textSize = m * 0.038f; this.letterSpacing = 0.14f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.RIGHT
            })

            // 2x2 Recessed Carbon App Tiles
            val gridTop = h * 0.21f; val gridBot = h - pad - m * 0.065f
            val gap = m * 0.038f
            val tileW = ((rx - lx) - gap) / 2f
            val tileH = ((gridBot - gridTop) - gap) / 2f

            tiles.take(4).forEachIndexed { idx, tile ->
                val col = idx % 2; val row = idx / 2
                val tl = lx + col * (tileW + gap)
                val tt = gridTop + row * (tileH + gap)
                val tr = RectF(tl, tt, tl + tileW, tt + tileH)

                canvas.drawRoundRect(tr, m * 0.065f, m * 0.065f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.argb(205, 6, 8, 14)
                })
                canvas.drawRoundRect(tr, m * 0.065f, m * 0.065f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE; this.strokeWidth = 2.0f
                    this.color = if (idx == 0) Color.argb(145, Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2)) else Color.argb(62, 255, 255, 255)
                })

                // Subtle corner LED dot
                canvas.drawCircle(tr.right - m * 0.036f, tr.top + m * 0.036f, m * 0.009f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = if (idx == 0) st.c2 else Color.argb(110, 255, 255, 255)
                })

                // Big Monochrome Glyph Tag
                val codeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.WHITE; this.textSize = m * 0.095f
                    this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); this.textAlign = Paint.Align.CENTER
                }
                val fm = codeP.fontMetrics
                canvas.drawText(tile.code, tr.centerX(), (tr.centerY() - m * 0.025f) - (fm.ascent + fm.descent) / 2f, codeP)

                canvas.drawText(tile.label, tr.centerX(), tr.bottom - m * 0.038f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = st.textSub; this.textSize = m * 0.031f; this.letterSpacing = 0.12f
                    this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.CENTER
                })
            }
        }
        return bmp
    }

    // ================= #4: LIVE DAY TIMELINE & NEXT-UP PRO (4x2) =================

    fun renderDayTimeline(ctx: Context, wDp: Int = 320, hDp: Int = 160): Bitmap {
        val (w, h) = computeSize(wDp, hDp, 820)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = NovaPremiumWidgetsHub.resolveStyle(ctx)
        val meta = NovaWidgetEffectsEngine.getWidgetMeta(ctx, "wid_reborn_timeline")
        val tl = getTimelineConfig(ctx)
        val pad = minOf(w, h) * 0.022f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val sc = h / 460f
        val scrimA = ((meta.scrimPct * 255) / 100).coerceIn(55, 238)

        val cal = Calendar.getInstance()
        val minsNow = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val startMin = 5 * 60 + 30 // 05:30
        val endMin = 23 * 60       // 23:00
        val dayFrac = ((minsNow - startMin).toFloat() / (endMin - startMin).toFloat()).coerceIn(0.03f, 1f)
        val dayPct = (dayFrac * 100f).roundToInt().coerceIn(1, 100)
        val timeNowStr = SimpleDateFormat("HH:mm", Locale.ENGLISH).format(cal.time)
        val dayStr = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(cal.time).uppercase(Locale.ENGLISH)

        NovaPremiumWidgetsHub.drawPremiumCardShell(ctx, c, rect, 52f * sc, st, photoUri = meta.bgPhotoUri, scrimAlpha = scrimA) { canvas ->
            val lx = pad + 34f * sc; val rx = w - pad - 34f * sc
            val topY = pad + 42f * sc

            // Header: Day Timeline + Live % Completed
            canvas.drawText("DAY TIMELINE  |  $dayStr", lx, topY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.textSub; this.textSize = 18.5f * sc; this.letterSpacing = 0.12f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            canvas.drawText("$dayPct% DAY", rx, topY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c2; this.textSize = 21f * sc; this.letterSpacing = 0.10f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.RIGHT
            })

            // Live 05:30 -> 23:00 Timeline Rail with Glowing Current Time Needle!
            val railY = h * 0.34f
            val railH = 14f * sc
            canvas.drawRoundRect(RectF(lx, railY - railH / 2f, rx, railY + railH / 2f), railH / 2f, railH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(46, 255, 255, 255)
            })
            val needleX = lx + (rx - lx) * dayFrac
            canvas.drawRoundRect(RectF(lx, railY - railH / 2f, needleX, railY + railH / 2f), railH / 2f, railH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(lx, 0f, rx, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
            // Vertical glowing time needle + live timestamp pill
            canvas.drawCircle(needleX, railY, 22f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = RadialGradient(needleX, railY, 22f * sc, Color.argb(200, Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            canvas.drawCircle(needleX, railY, 9f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.WHITE })

            val labelX = needleX.coerceIn(lx + 64f * sc, rx - 64f * sc)
            canvas.drawText(timeNowStr, labelX, railY - 26f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE; this.textSize = 20f * sc; this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.CENTER
            })

            // Scale labels 05:30 | 14:00 | 23:00
            val scP = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = st.textSub; this.textSize = 15.5f * sc; this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }
            canvas.drawText("05:30", lx, railY + 34f * sc, scP)
            scP.textAlign = Paint.Align.CENTER
            canvas.drawText("14:00", (lx + rx) / 2f, railY + 34f * sc, scP)
            scP.textAlign = Paint.Align.RIGHT
            canvas.drawText("23:00", rx, railY + 34f * sc, scP)

            // Bottom 2 Glass Schedule Blocks: NOW (active glow) + NEXT UP
            val boxTop = h * 0.54f; val boxBot = h - pad - 28f * sc
            val gap = 20f * sc; val boxW = ((rx - lx) - gap) / 2f

            // NOW Block
            val nowR = RectF(lx, boxTop, lx + boxW, boxBot)
            canvas.drawRoundRect(nowR, 28f * sc, 28f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(210, 5, 8, 14) })
            canvas.drawRoundRect(nowR, 28f * sc, 28f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; this.strokeWidth = 2.2f * sc; this.color = st.c2
            })
            canvas.drawCircle(nowR.left + 26f * sc, nowR.top + 36f * sc, 6.5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = st.c2 })
            canvas.drawText(tl.nowTime.uppercase(Locale.ENGLISH), nowR.left + 44f * sc, nowR.top + 43f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c2; this.textSize = 17.5f * sc; this.letterSpacing = 0.12f; this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            val nowTitleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.WHITE; this.textSize = 31f * sc; this.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD) }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(tl.nowTitle, nowTitleP, nowR.width() - 44f * sc), nowR.left + 22f * sc, nowR.bottom - 36f * sc, nowTitleP)

            // NEXT UP Block
            val nextR = RectF(nowR.right + gap, boxTop, rx, boxBot)
            canvas.drawRoundRect(nextR, 28f * sc, 28f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(190, 5, 8, 14) })
            canvas.drawRoundRect(nextR, 28f * sc, 28f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; this.strokeWidth = 1.6f * sc; this.color = Color.argb(72, 255, 255, 255)
            })
            canvas.drawText("NEXT  |  ${tl.nextTime.uppercase(Locale.ENGLISH)}", nextR.left + 24f * sc, nextR.top + 43f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c1; this.textSize = 17.5f * sc; this.letterSpacing = 0.12f; this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            val nextTitleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.parseColor("#E2E8F0"); this.textSize = 31f * sc; this.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD) }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(tl.nextTitle, nextTitleP, nextR.width() - 44f * sc), nextR.left + 24f * sc, nextR.bottom - 36f * sc, nextTitleP)
        }
        return bmp
    }

    // ================= #5: ISSUE 01 MOTION POLAROID (REDESIGNED ROUNDED SWISS CAMERA + VIDEO / GIF / PHOTO!) =================

    fun renderPolaroidChassisBg(ctx: Context): Bitmap {
        val w = 320; val h = 340
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = NovaPremiumWidgetsHub.resolveStyle(ctx)
        val pad = 5f
        val rect = RectF(pad, pad, w - pad, h - pad)
        NovaPremiumWidgetsHub.drawPremiumCardShell(ctx, c, rect, 44f, st, showWatermark = false) { canvas ->
            // Subtle horizontal hairline divider beneath top ISSUE 01 header and above bottom caption
            val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(42, 255, 255, 255); this.strokeWidth = 1.5f
            }
            canvas.drawLine(24f, 48f, w - 24f, 48f, lineP)
            canvas.drawLine(24f, h - 48f, w - 24f, h - 48f, lineP)
        }
        return bmp
    }

    private fun drawCameraReticleOnFrame(c: Canvas, w: Float, h: Float, accent: Int, isMotion: Boolean, cornerR: Float) {
        // Subtle bottom cinematic dark vignette inside viewfinder
        c.drawRect(RectF(0f, h * 0.72f, w, h), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = LinearGradient(0f, h * 0.72f, 0f, h, Color.TRANSPARENT, Color.argb(120, 0, 0, 0), Shader.TileMode.CLAMP)
        })

        // Clean minimalist viewfinder L-corner focus brackets
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE; this.strokeWidth = 2.2f; this.strokeCap = Paint.Cap.ROUND; this.color = Color.argb(185, 255, 255, 255)
        }
        val m = 12f; val len = 14f
        c.drawLine(m, m, m + len, m, p); c.drawLine(m, m, m, m + len, p)
        c.drawLine(w - m, m, w - m - len, m, p); c.drawLine(w - m, m, w - m, m + len, p)
        c.drawLine(m, h - m, m + len, h - m, p); c.drawLine(m, h - m, m, h - m - len, p)
        c.drawLine(w - m, h - m, w - m - len, h - m, p); c.drawLine(w - m, h - m, w - m, h - m - len, p)

        if (isMotion) {
            // Glowing REC pulse dot at top-right inside viewfinder
            c.drawCircle(w - 20f, 20f, 8.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = RadialGradient(w - 20f, 20f, 8.5f, Color.argb(180, Color.red(accent), Color.green(accent), Color.blue(accent)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            c.drawCircle(w - 20f, 20f, 4.2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = accent })
        }

        // Crisp rounded specular glass border around viewfinder window
        c.drawRoundRect(RectF(1.2f, 1.2f, w - 1.2f, h - 1.2f), cornerR, cornerR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE; this.strokeWidth = 2.0f; this.color = Color.argb(95, 255, 255, 255)
        })
    }

    /**
     * Clips any Video/GIF/Photo frame to razor-sharp ROUNDED corners (ARGB_8888) with camera reticle!
     * Eliminates ugly sharp square boxes on every Android launcher.
     */
    internal fun centerCropToFrame(src: Bitmap, targetW: Int, targetH: Int, accent: Int, isMotion: Boolean): Bitmap {
        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val cornerR = min(targetW, targetH) * 0.14f
        val clip = Path().apply { addRoundRect(RectF(0f, 0f, targetW.toFloat(), targetH.toFloat()), cornerR, cornerR, Path.Direction.CW) }

        c.save()
        c.clipPath(clip)
        val srcRatio = src.width.toFloat() / src.height.coerceAtLeast(1).toFloat()
        val dstRatio = targetW.toFloat() / targetH.toFloat()
        val srcR = if (srcRatio > dstRatio) {
            val cw = (src.height * dstRatio).roundToInt().coerceIn(1, src.width)
            val l = (src.width - cw) / 2
            Rect(l, 0, l + cw, src.height)
        } else {
            val ch = (src.width / dstRatio).roundToInt().coerceIn(1, src.height)
            val t = (src.height - ch) / 2
            Rect(0, t, src.width, t + ch)
        }
        c.drawBitmap(src, srcR, Rect(0, 0, targetW, targetH), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        drawCameraReticleOnFrame(c, targetW.toFloat(), targetH.toFloat(), accent, isMotion, cornerR)
        c.restore()
        return out
    }

    /**
     * Sleek Leica / Nothing OS Camera Aperture Placeholder (ZERO double-nested borders or duplicate headers!)
     */
    internal fun renderDefaultCameraPlaceholderFrame(ctx: Context, targetW: Int = 260, targetH: Int = 210): Bitmap {
        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val st = NovaPremiumWidgetsHub.resolveStyle(ctx)
        val cornerR = min(targetW, targetH) * 0.14f
        val clip = Path().apply { addRoundRect(RectF(0f, 0f, targetW.toFloat(), targetH.toFloat()), cornerR, cornerR, Path.Direction.CW) }

        c.save()
        c.clipPath(clip)
        c.drawRect(0f, 0f, targetW.toFloat(), targetH.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = LinearGradient(0f, 0f, targetW.toFloat(), targetH.toFloat(), Color.parseColor("#FF141822"), Color.parseColor("#FF05070B"), Shader.TileMode.CLAMP)
        })

        // Subtle atmospheric horizon glow + alpine peak silhouette
        val cx = targetW / 2f; val cy = targetH * 0.44f
        val r = min(targetW, targetH) * 0.28f
        c.drawCircle(cx, cy, r * 1.9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = RadialGradient(cx, cy, r * 1.9f, Color.argb(72, Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })

        // Minimalist Leica Camera Aperture Concentric Rings
        c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(190, 4, 6, 10) })
        c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.STROKE; this.strokeWidth = 2.6f; this.color = st.c1 })
        c.drawCircle(cx, cy, r * 0.68f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.STROKE; this.strokeWidth = 1.6f; this.color = Color.argb(115, 255, 255, 255) })
        c.drawCircle(cx, cy, r * 0.40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.STROKE; this.strokeWidth = 2.4f; this.color = st.c2 })
        c.drawCircle(cx, cy, r * 0.14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.WHITE })
        // Lens glint reflection
        c.drawCircle(cx - r * 0.26f, cy - r * 0.24f, r * 0.08f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(180, 255, 255, 255) })

        c.drawText("VIDEO  •  GIF  •  PHOTO", cx, targetH - 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.parseColor("#CBD5E1"); this.textSize = (targetW * 0.048f).coerceIn(10f, 16f); this.letterSpacing = 0.10f
            this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.CENTER
        })

        drawCameraReticleOnFrame(c, targetW.toFloat(), targetH.toFloat(), st.c2, isMotion = false, cornerR = cornerR)
        c.restore()
        return out
    }

    /**
     * Extracts 16 consecutive real-time video frames (~100ms apart using OPTION_CLOSEST) from ANY Video (.mp4/.webm)
     * or Animated GIF (.gif) so it plays like a genuinely smooth looping video clip instead of a choppy slideshow!
     * 176x140 ARGB_8888 x 16 frames = ~1.58 MB total -> crisp rounded viewfinder & safe on Android 12-15.
     */
    @Suppress("DEPRECATION")
    fun extractMotionFrames(ctx: Context, uriStr: String, mediaType: String, frameCount: Int = 16): List<Bitmap> {
        if (uriStr.isBlank()) return emptyList()
        val st = NovaPremiumWidgetsHub.resolveStyle(ctx)
        val targetW = 176; val targetH = 140
        val uri = Uri.parse(uriStr)
        val out = mutableListOf<Bitmap>()

        if (mediaType == "video") {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(ctx, uri)
                val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.coerceAtLeast(600L) ?: 2400L
                // Sample a tight real-time continuous 1.6s motion window (NOT 14s keyframe jumps!)
                val startMs = if (durMs > 2600L) 300L else 0L
                val clipMs = (durMs - startMs).coerceIn(700L, 1750L)
                val stepMs = clipMs.toFloat() / frameCount.coerceAtLeast(1).toFloat()
                for (i in 0 until frameCount) {
                    val tUs = (startMs + (stepMs * i).toLong()) * 1000L
                    var raw = try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                            retriever.getScaledFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST, 260, 260)
                        } else {
                            retriever.getFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST)
                        }
                    } catch (_: Throwable) {
                        null
                    }
                    if (raw == null) {
                        raw = try {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                                retriever.getScaledFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 260, 260)
                            } else {
                                retriever.getFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            }
                        } catch (_: Throwable) {
                            null
                        }
                    }
                    if (raw != null) {
                        out.add(centerCropToFrame(raw, targetW, targetH, st.c2, isMotion = true))
                        raw.recycle()
                    }
                }
            } catch (_: Throwable) {
            } finally {
                try { retriever.release() } catch (_: Throwable) {}
            }
            return out
        }

        if (mediaType == "gif") {
            try {
                val bytes = ctx.contentResolver.openInputStream(uri)?.use { ins ->
                    val bos = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val n = ins.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > 12 * 1024 * 1024) break
                        bos.write(buf, 0, n)
                    }
                    bos.toByteArray()
                }
                if (bytes != null && bytes.isNotEmpty()) {
                    val movie = Movie.decodeByteArray(bytes, 0, bytes.size)
                    if (movie != null && movie.width() > 0 && movie.height() > 0) {
                        val dur = movie.duration().let { if (it > 0) it else 1400 }
                        val clipDur = dur.coerceAtMost(2400)
                        val mw = movie.width(); val mh = movie.height()
                        val temp = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
                        val tc = Canvas(temp)
                        for (i in 0 until frameCount) {
                            val t = (clipDur * i) / frameCount.coerceAtLeast(1)
                            movie.setTime(t)
                            temp.eraseColor(Color.BLACK)
                            movie.draw(tc, 0f, 0f)
                            out.add(centerCropToFrame(temp, targetW, targetH, st.c2, isMotion = true))
                        }
                        temp.recycle()
                    }
                }
            } catch (_: Throwable) {
            }
            return out
        }

        return emptyList()
    }

    fun renderPolaroidPreviewBitmap(ctx: Context): Bitmap {
        val w = 520; val h = 560
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = NovaPremiumWidgetsHub.resolveStyle(ctx)
        val cfg = getPolaroidConfig(ctx)
        val pad = 12f
        val rect = RectF(pad, pad, w - pad, h - pad)

        NovaPremiumWidgetsHub.drawPremiumCardShell(ctx, c, rect, 64f, st, showWatermark = true) { canvas ->
            val lx = 44f; val rx = w - 44f
            canvas.drawText(cfg.issueTag.uppercase(Locale.ENGLISH), lx, 68f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE; this.textSize = 24f; this.letterSpacing = 0.14f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            val modeBadge = when (cfg.mediaType) {
                "video" -> "VIDEO LOOP"
                "gif" -> "GIF LOOP"
                "photo" -> "35MM STILL"
                else -> "35MM"
            }
            canvas.drawText(modeBadge, rx, 68f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c2; this.textSize = 21f; this.letterSpacing = 0.10f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.RIGHT
            })

            val winR = RectF(lx, 96f, rx, h - 104f)
            val previewFrame: Bitmap? = when {
                cfg.mediaUri.isNotBlank() && (cfg.mediaType == "video" || cfg.mediaType == "gif") ->
                    extractMotionFrames(ctx, cfg.mediaUri, cfg.mediaType, frameCount = 1).firstOrNull()
                cfg.mediaUri.isNotBlank() ->
                    NovaPremiumWidgetsHub.loadSampledPhoto(ctx, cfg.mediaUri, 420, 360)?.let { raw ->
                        val f = centerCropToFrame(raw, 420, 360, st.c2, isMotion = false)
                        raw.recycle()
                        f
                    }
                else -> null
            }
            val drawn = previewFrame ?: renderDefaultCameraPlaceholderFrame(ctx, 420, 360)
            canvas.drawBitmap(drawn, null, winR, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            drawn.recycle()

            val dateTxt = cfg.dateStamp.ifBlank { SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(Date()).uppercase(Locale.ENGLISH) }
            canvas.drawText(cfg.caption.uppercase(Locale.ENGLISH), lx, h - 46f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE; this.textSize = 27f; this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            })
            canvas.drawText(dateTxt, rx, h - 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.textSub; this.textSize = 20f; this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.RIGHT
            })
        }
        return bmp
    }

    // ================= #6: MINIMALIST COUNTDOWN MONOLITH (2x2) =================

    fun renderCountdownMonolith(ctx: Context, wDp: Int = 168, hDp: Int = 168): Bitmap {
        val (w, h) = computeSize(wDp, hDp, 600)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = NovaPremiumWidgetsHub.resolveStyle(ctx)
        val meta = NovaWidgetEffectsEngine.getWidgetMeta(ctx, "wid_reborn_monolith")
        val prefsMgr = PrefsManager(ctx)
        val daysLeft = prefsMgr.getDaysUntilExam()
        val pct = prefsMgr.getCountdownProgress().coerceIn(0, 100)
        val m = minOf(w, h).toFloat()
        val pad = m * 0.024f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val scrimA = ((meta.scrimPct * 255) / 100).coerceIn(55, 238)

        NovaPremiumWidgetsHub.drawPremiumCardShell(ctx, c, rect, m * 0.14f, st, photoUri = meta.bgPhotoUri, scrimAlpha = scrimA) { canvas ->
            val lx = pad + m * 0.075f; val rx = w - pad - m * 0.075f
            val topY = pad + m * 0.105f

            val subTag = meta.customSubtitle.ifBlank { "TARGET LOCK" }.uppercase(Locale.ENGLISH).take(14)
            canvas.drawCircle(lx + m * 0.012f, topY - m * 0.012f, m * 0.013f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = st.c2 })
            canvas.drawText(subTag, lx + m * 0.042f, topY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.c2; this.textSize = m * 0.036f; this.letterSpacing = 0.14f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            canvas.drawText("$pct%", rx, topY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.textSub; this.textSize = m * 0.036f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); this.textAlign = Paint.Align.RIGHT
            })

            // Giant Ultra-Clean Monolith Days Numeral
            val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.textSize = if (daysLeft >= 100) m * 0.34f else m * 0.43f
                this.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
                this.letterSpacing = -0.03f
                this.shader = LinearGradient(lx, h * 0.24f, lx, h * 0.68f, Color.WHITE, st.c1, Shader.TileMode.CLAMP)
            }
            canvas.drawText(daysLeft.toString(), lx, h * 0.62f, numP)

            // Vertical Accent Progress Rail on right side
            val railX = rx - m * 0.025f
            val railTop = h * 0.24f; val railBot = h * 0.64f
            canvas.drawLine(railX, railTop, railX, railBot, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(46, 255, 255, 255); this.strokeWidth = 10f; this.strokeCap = Paint.Cap.ROUND
            })
            val fillTop = railBot - (railBot - railTop) * (pct / 100f).coerceIn(0.08f, 1f)
            canvas.drawLine(railX, fillTop, railX, railBot, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(0f, railTop, 0f, railBot, st.c2, st.c1, Shader.TileMode.CLAMP)
                this.strokeWidth = 10f; this.strokeCap = Paint.Cap.ROUND
            })

            // Bottom Event Title & Target Date
            val titleTxt = meta.customTitle.ifBlank { prefsMgr.boardExamTitle }
            val tP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE; this.textSize = m * 0.064f; this.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(titleTxt, tP, rx - lx), lx, h - pad - m * 0.145f, tP)
            canvas.drawText("DAYS LEFT  |  ${prefsMgr.getFormattedExamDate().uppercase(Locale.ENGLISH)}", lx, h - pad - m * 0.072f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = st.textSub; this.textSize = m * 0.034f; this.letterSpacing = 0.08f
                this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
        }
        return bmp
    }

    // ================= PREVIEW & GLOBAL REFRESH HELPERS =================

    fun renderRebornPreviewBitmap(ctx: Context, id: String): Bitmap =
        NovaWidgetEffectsEngine.withWidgetScope(ctx, id) {
            when (id) {
                "wid_reborn_island" -> renderDynamicIslandNowBar(ctx, 324, 78)
                "wid_reborn_typo" -> renderEditorialTypoClock(ctx, 168, 168)
                "wid_reborn_folder" -> renderCarbonAppFolder(ctx, 168, 168)
                "wid_reborn_timeline" -> renderDayTimeline(ctx, 320, 160)
                "wid_reborn_polaroid" -> renderPolaroidPreviewBitmap(ctx)
                else -> renderCountdownMonolith(ctx, 168, 168)
            }
        }

    fun buildRebornPreviewRemoteViews(ctx: Context, id: String): RemoteViews {
        val bmp = renderRebornPreviewBitmap(ctx, id)
        return RemoteViews(ctx.packageName, R.layout.widget_greetings).apply {
            setImageViewBitmap(R.id.ivGreetingsBg, bmp)
        }
    }

    fun refreshAllRebornWidgets(ctx: Context) {
        try { DynamicIslandNowBarWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { EditorialTypoClockWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { CarbonAppFolderWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { DayTimelineWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { PolaroidMotionWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { CountdownMonolithWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
    }

    internal fun buildAppLaunchPendingIntent(ctx: Context, tile: FolderTile, reqCode: Int): PendingIntent {
        val pm = ctx.packageManager
        for (pkg in tile.pkgList) {
            val launch = try { pm.getLaunchIntentForPackage(pkg) } catch (_: Throwable) { null }
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return PendingIntent.getActivity(ctx, reqCode, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            }
        }
        if (tile.fallbackAction == "camera") {
            val cam = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            return PendingIntent.getActivity(ctx, reqCode, cam, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        if (tile.fallbackAction == "settings") {
            val st = Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            return PendingIntent.getActivity(ctx, reqCode, st, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        return WidgetRefreshHelper.buildMainPendingIntent(ctx, tile.fallbackAction, reqCode)
    }
}

// ================= 6 NEW OMEGA-REBORN ANDROID APP WIDGET PROVIDERS =================

class DynamicIslandNowBarWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            NovaRebornHub.ACTION_CYCLE_ISLAND_PILL -> {
                NovaRebornHub.cycleIslandPillIdx(context)
                updateAll(context)
            }
            BootReceiver.ACTION_REFRESH_WIDGETS,
            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_POWER_DISCONNECTED,
            Intent.ACTION_TIME_CHANGED -> updateAll(context)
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
            for (id in m.getAppWidgetIds(ComponentName(ctx, DynamicIslandNowBarWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) =
            NovaWidgetEffectsEngine.withWidgetScope(ctx, "wid_reborn_island") {
                val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 324, 78)
                val pi = PendingIntent.getBroadcast(
                    ctx, 14001 + id,
                    Intent(ctx, DynamicIslandNowBarWidgetProvider::class.java).apply {
                        action = NovaRebornHub.ACTION_CYCLE_ISLAND_PILL
                        setPackage(ctx.packageName)
                        addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                        data = Uri.parse("novapulse://reborn_island/$id")
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaRebornHub.renderDynamicIslandNowBar(ctx, wDp, hDp), pi)
            }
    }
}

class EditorialTypoClockWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            NovaRebornHub.ACTION_CYCLE_TYPO_STYLE -> {
                NovaRebornHub.cycleTypoStyle(context)
                updateAll(context)
            }
            BootReceiver.ACTION_REFRESH_WIDGETS,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_DATE_CHANGED -> updateAll(context)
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
            for (id in m.getAppWidgetIds(ComponentName(ctx, EditorialTypoClockWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) =
            NovaWidgetEffectsEngine.withWidgetScope(ctx, "wid_reborn_typo") {
                val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 168, 168)
                val pi = PendingIntent.getBroadcast(
                    ctx, 14101 + id,
                    Intent(ctx, EditorialTypoClockWidgetProvider::class.java).apply {
                        action = NovaRebornHub.ACTION_CYCLE_TYPO_STYLE
                        setPackage(ctx.packageName)
                        addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                        data = Uri.parse("novapulse://reborn_typo/$id")
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaRebornHub.renderEditorialTypoClock(ctx, wDp, hDp), pi)
            }
    }
}

class CarbonAppFolderWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            NovaRebornHub.ACTION_CYCLE_FOLDER_PACK -> {
                NovaRebornHub.cycleFolderPack(context)
                updateAll(context)
            }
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
            for (id in m.getAppWidgetIds(ComponentName(ctx, CarbonAppFolderWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) =
            NovaWidgetEffectsEngine.withWidgetScope(ctx, "wid_reborn_folder") {
                try {
                    val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 168, 168)
                    val views = RemoteViews(ctx.packageName, R.layout.widget_carbon_folder)
                    views.setImageViewBitmap(R.id.ivCarbonFolderBg, NovaRebornHub.renderCarbonAppFolder(ctx, wDp, hDp))

                    val cyclePi = PendingIntent.getBroadcast(
                        ctx, 14201 + id,
                        Intent(ctx, CarbonAppFolderWidgetProvider::class.java).apply {
                            action = NovaRebornHub.ACTION_CYCLE_FOLDER_PACK
                            setPackage(ctx.packageName)
                            addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                            data = Uri.parse("novapulse://reborn_folder/$id")
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.hitFolderHeader, cyclePi)

                    val tiles = NovaRebornHub.getFolderTilesForPack(NovaRebornHub.getFolderPack(ctx))
                    val hitIds = intArrayOf(R.id.hitFolderApp0, R.id.hitFolderApp1, R.id.hitFolderApp2, R.id.hitFolderApp3)
                    for (i in 0 until 4) {
                        val tile = tiles.getOrNull(i) ?: continue
                        views.setOnClickPendingIntent(hitIds[i], NovaRebornHub.buildAppLaunchPendingIntent(ctx, tile, 14220 + i * 20 + id))
                    }
                    WidgetRefreshHelper.safeUpdate(mgr, id, views)
                } catch (_: Throwable) {}
            }
    }
}

class DayTimelineWidgetProvider : AppWidgetProvider() {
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
            for (id in m.getAppWidgetIds(ComponentName(ctx, DayTimelineWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) =
            NovaWidgetEffectsEngine.withWidgetScope(ctx, "wid_reborn_timeline") {
                val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 320, 160)
                NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaRebornHub.renderDayTimeline(ctx, wDp, hDp), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 14301 + id))
            }
    }
}

/**
 * ISSUE 01 Motion Polaroid WidgetProvider — Plays Animated Video (.mp4/.webm), Animated GIF (.gif), or Static Photo
 * directly on the Home Screen via Android's native low-power ViewFlipper!
 */
class PolaroidMotionWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_DATE_CHANGED) {
            val pr = goAsync()
            val appCtx = context.applicationContext
            decodeExecutor.execute {
                try { updateAll(appCtx) } finally { try { pr.finish() } catch (_: Throwable) {} }
            }
        }
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val pr = goAsync()
        val appCtx = context.applicationContext
        decodeExecutor.execute {
            try { updateSingle(appCtx, appWidgetManager, appWidgetId) } finally { try { pr.finish() } catch (_: Throwable) {} }
        }
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pr = goAsync()
        val appCtx = context.applicationContext
        decodeExecutor.execute {
            try {
                for (id in appWidgetIds) updateSingle(appCtx, appWidgetManager, id)
            } finally {
                try { pr.finish() } catch (_: Throwable) {}
            }
        }
    }
    companion object {
        private val decodeExecutor = Executors.newSingleThreadExecutor()

        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, PolaroidMotionWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int) =
            NovaWidgetEffectsEngine.withWidgetScope(ctx, "wid_reborn_polaroid") {
            try {
                val cfg = NovaRebornHub.getPolaroidConfig(ctx)
                val views = RemoteViews(ctx.packageName, R.layout.widget_polaroid_motion)
                views.setImageViewBitmap(R.id.ivPolaroidShellBg, NovaRebornHub.renderPolaroidChassisBg(ctx))
                views.setTextViewText(R.id.tvPolaroidIssue, cfg.issueTag.uppercase(Locale.ENGLISH))
                views.setTextViewText(R.id.tvPolaroidCaption, cfg.caption.uppercase(Locale.ENGLISH))
                val dateTxt = cfg.dateStamp.ifBlank { SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(Date()).uppercase(Locale.ENGLISH) }
                views.setTextViewText(R.id.tvPolaroidDate, dateTxt)
                views.setViewVisibility(R.id.ivPolaroidReticle, View.GONE)

                val isMotion = cfg.mediaUri.isNotBlank() && (cfg.mediaType == "video" || cfg.mediaType == "gif")
                val frames = if (isMotion) NovaRebornHub.extractMotionFrames(ctx, cfg.mediaUri, cfg.mediaType, frameCount = 16) else emptyList()

                if (frames.size >= 2) {
                    views.setTextViewText(R.id.tvPolaroidMode, if (cfg.mediaType == "video") "LIVE VID" else "LIVE GIF")
                    views.setViewVisibility(R.id.ivPolaroidStatic, View.GONE)
                    views.setViewVisibility(R.id.vfPolaroidMotion, View.VISIBLE)
                    views.setInt(R.id.vfPolaroidMotion, "setFlipInterval", cfg.flipMs.coerceIn(65, 260))
                    val fIds = intArrayOf(
                        R.id.ivPolaroidF0, R.id.ivPolaroidF1, R.id.ivPolaroidF2, R.id.ivPolaroidF3,
                        R.id.ivPolaroidF4, R.id.ivPolaroidF5, R.id.ivPolaroidF6, R.id.ivPolaroidF7,
                        R.id.ivPolaroidF8, R.id.ivPolaroidF9, R.id.ivPolaroidF10, R.id.ivPolaroidF11,
                        R.id.ivPolaroidF12, R.id.ivPolaroidF13, R.id.ivPolaroidF14, R.id.ivPolaroidF15
                    )
                    for (i in fIds.indices) {
                        val fb = frames[i % frames.size]
                        views.setImageViewBitmap(fIds[i], fb)
                    }
                } else {
                    views.setViewVisibility(R.id.vfPolaroidMotion, View.GONE)
                    views.setViewVisibility(R.id.ivPolaroidStatic, View.VISIBLE)
                    val st = NovaPremiumWidgetsHub.resolveStyle(ctx)
                    if (cfg.mediaUri.isNotBlank()) {
                        views.setTextViewText(R.id.tvPolaroidMode, "PHOTO")
                        val raw = NovaPremiumWidgetsHub.loadSampledPhoto(ctx, cfg.mediaUri, 320, 260)
                        if (raw != null) {
                            val framed = NovaRebornHub.centerCropToFrame(raw, 260, 210, st.c2, isMotion = false)
                            raw.recycle()
                            views.setImageViewBitmap(R.id.ivPolaroidStatic, framed)
                        } else {
                            views.setImageViewBitmap(R.id.ivPolaroidStatic, NovaRebornHub.renderDefaultCameraPlaceholderFrame(ctx, 260, 210))
                        }
                    } else {
                        views.setTextViewText(R.id.tvPolaroidMode, "35MM")
                        views.setImageViewBitmap(R.id.ivPolaroidStatic, NovaRebornHub.renderDefaultCameraPlaceholderFrame(ctx, 260, 210))
                    }
                }

                views.setOnClickPendingIntent(
                    R.id.polaroidRoot,
                    WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 14401 + id)
                )
                WidgetRefreshHelper.safeUpdate(mgr, id, views)
            } catch (_: Throwable) {
            }
            }
    }
}

class CountdownMonolithWidgetProvider : AppWidgetProvider() {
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
            for (id in m.getAppWidgetIds(ComponentName(ctx, CountdownMonolithWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) =
            NovaWidgetEffectsEngine.withWidgetScope(ctx, "wid_reborn_monolith") {
                val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 168, 168)
                NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaRebornHub.renderCountdownMonolith(ctx, wDp, hDp), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 14501 + id))
            }
    }
}
