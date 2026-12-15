package com.darkeio.studypulse

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.google.firebase.database.FirebaseDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * NovaSystemEngine v1.0 — THE SYSTEM: BOARD ASCENSION (Solo Leveling Edition)
 *
 * Core Rules (Board Target: 5 Feb 2027):
 * - Daily Study: School/Normal Day = 4h (80% = 3h 12m pass, 100% = +15 XP + 5 Coins)
 *                Sunday/Holiday    = 6h (70% = 4h 12m pass, 100% = +20 XP + 10 Coins)
 * - Weekly Offline Study Quota: 30% of weekly total target (requires topic note; locks at cap)
 * - Enter Dungeon: 5 XP/hour, MAX 15 XP/day hard cap (anti-cheat!), Parent Pause, Safe Apps Whitelist,
 *                  40-min Awake Check (auto-pauses during Parent Pause!)
 * - Wake-Up Quest: School = 5:30 AM, Sunday/Holiday = 7:00 AM, Early Bird window from 4:00 AM
 * - Weekly Game Limit: 9h/week (All installed games default; Monday-locked Ignored Games for shared phones)
 * - Daily Social Media Limit: School = 1.5h, Holiday = 3h (IG, Snapchat, FB, X; excludes YouTube & WhatsApp)
 *   -> <=20% used = +5 XP | <=10% used (Monk Mode) = +10 XP + 2 Coins
 * - Strict XP Ladder: S-Rank = 5000 XP with 780 XP/week cap -> unlocks 2-6 days before 5 Feb 2027!
 * - Pure Study Stats: INT, FOC, DIS, CON (zero workout!)
 * - Pure Native PCM Sci-Fi Sound Synthesizer + 4x2 Winter Frost Solo Leveling Home Screen Widget
 */
object NovaSystemEngine {

    const val ACTION_OPEN_SYSTEM = "com.darkeio.studypulse.ACTION_OPEN_SYSTEM"
    const val ACTION_OPEN_DUNGEON = "com.darkeio.studypulse.ACTION_OPEN_DUNGEON"
    const val ACTION_SYSTEM_WAKE_ALARM = "com.darkeio.studypulse.ACTION_SYSTEM_WAKE_ALARM"
    const val ACTION_SYSTEM_REFRESH_WIDGET = "com.darkeio.studypulse.ACTION_SYSTEM_REFRESH_WIDGET"

    private const val PREFS_NAME = "novapulse_solo_system_v1"
    private const val WAKE_CHANNEL_ID = "novapulse_system_wake_v1"
    private const val WEEKLY_XP_CAP = 780
    private const val DUNGEON_XP_PER_HOUR = 5
    private const val DUNGEON_MAX_XP_PER_DAY = 15
    private const val BASE_WEEKLY_GAME_LIMIT_MIN = 540 // 9 hours
    private const val AWAKE_CHECK_INTERVAL_MS = 40L * 60L * 1000L // 40 minutes
    private const val AWAKE_CHECK_WINDOW_MS = 2L * 60L * 1000L // 2 minutes confirm window

    enum class SoundKind { OPEN, NOTIFY, CLEAR, RANK_UP, WARNING }

    data class RankInfo(
        val code: String,
        val label: String,
        val title: String,
        val minXp: Int,
        val nextXp: Int,
        val primaryHex: String,
        val glowHex: String
    )

    data class HologramSkin(
        val id: String,
        val name: String,
        val primaryHex: String,
        val secondaryHex: String,
        val bgTopHex: String,
        val bgBotHex: String
    )

    data class ShopItem(
        val id: String,
        val name: String,
        val desc: String,
        val cost: Int,
        val tag: String,
        val isCosmetic: Boolean = false
    )

    data class OfflineLogEntry(
        val timestampMs: Long,
        val minutes: Int,
        val topic: String
    )

    data class AppUsageEntry(
        val packageName: String,
        val label: String,
        val minutes: Int
    )

    data class DungeonState(
        val active: Boolean,
        val paused: Boolean,
        val pauseReason: String,
        val elapsedMs: Long,
        val awakeCheckPending: Boolean,
        val awakeDeadlineMs: Long,
        val dungeonXpToday: Int
    )

    data class SystemSnapshot(
        val playerName: String,
        val totalXp: Int,
        val weeklyXpEarned: Int,
        val coins: Int,
        val streakDays: Int,
        val streakShields: Int,
        val mercyScrolls: Int,
        val isDeveloperMode: Boolean,
        val statInt: Int,
        val statFoc: Int,
        val statDis: Int,
        val statCon: Int,
        val rank: RankInfo,
        val equippedTitle: String,
        val equippedSkin: HologramSkin,
        val isHolidayToday: Boolean,
        val isSundayAuto: Boolean,
        val wakeTargetLabel: String,
        val wakeDoneToday: Boolean,
        val earlyBirdEligible: Boolean,
        val todayAppStudyMin: Int,
        val todayDungeonMin: Int,
        val todayOfflineMin: Int,
        val todayTotalStudyMin: Int,
        val todayTargetStudyMin: Int,
        val todayPassStudyMin: Int,
        val todayPassPctReq: Int,
        val today100RewardClaimed: Boolean,
        val weeklyOfflineUsedMin: Int,
        val weeklyOfflineQuotaMin: Int,
        val weeklyTargetTotalMin: Int,
        val todaySocialMin: Int,
        val todaySocialLimitMin: Int,
        val weeklyGameMin: Int,
        val weeklyGameLimitMin: Int,
        val bossRaidDoneThisWeek: Boolean,
        val penaltyActive: Boolean,
        val penaltyRemainingMin: Int,
        val dungeon: DungeonState,
        val soundEnabled: Boolean,
        val ignoredGamesCount: Int,
        val canEditIgnoredGamesNow: Boolean,
        val daysToBoard: Int
    )

    data class WeeklyReport(
        val weekKey: String,
        val totalStudyMin: Int,
        val targetStudyMin: Int,
        val offlineUsedMin: Int,
        val offlineQuotaMin: Int,
        val gameUsedMin: Int,
        val gameLimitMin: Int,
        val socialTodayMin: Int,
        val weeklyXp: Int,
        val cleanWeekEligible: Boolean,
        val projectedRankByBoard: String
    )

    private val RANKS = listOf(
        RankInfo("E", "E-RANK", "Awakened Student", 0, 500, "#38BDF8", "#0EA5E9"),
        RankInfo("D", "D-RANK", "Consistent Learner", 500, 1300, "#22D3EE", "#06B6D4"),
        RankInfo("C", "C-RANK", "Deep Focus Hunter", 1300, 2400, "#34D399", "#10B981"),
        RankInfo("B", "B-RANK", "Board Challenger", 2400, 3600, "#818CF8", "#6366F1"),
        RankInfo("A", "A-RANK", "Topper Contender", 3600, 5000, "#F59E0B", "#D97706"),
        RankInfo("S", "S-RANK", "Shadow Monarch", 5000, 6500, "#FDE047", "#F59E0B")
    )

    val SKINS = listOf(
        HologramSkin("skin_blue", "System Blue", "#00E5FF", "#38BDF8", "#071832", "#030A18"),
        HologramSkin("skin_shadow", "Shadow Violet", "#C084FC", "#818CF8", "#170C30", "#070414"),
        HologramSkin("skin_ice", "Ice Monarch", "#BAE6FD", "#7DD3FC", "#082038", "#030D1B"),
        HologramSkin("skin_redgate", "Red Gate", "#FB7185", "#F97316", "#2A0B18", "#0D040A")
    )

    val SHOP_ITEMS = listOf(
        ShopItem("offline_boost", "Offline Quota +1h", "Adds +60 min to this week's 30% offline quota (max 1/week)", 45, "WEEKLY"),
        ShopItem("game_pass", "+1h Game Quota Pass", "Adds +60 min legal BGMI/game time this week (max 1/week)", 65, "WEEKLY"),
        ShopItem("streak_shield", "Streak Shield", "Auto-protects streak & blocks 1 Penalty Zone (max 1 in bag)", 85, "DEFENSE"),
        ShopItem("skin_shadow", "Shadow Violet Skin", "Unlocks Arise Shadow Monarch purple hologram theme", 70, "SKIN", true),
        ShopItem("skin_ice", "Ice Monarch Skin", "Unlocks Winter Frost crystal hologram theme", 90, "SKIN", true),
        ShopItem("title_monarch", "Title: Board Monarch", "Equips rare [Board Monarch] title on Status & Widget", 100, "TITLE", true),
        ShopItem("skin_redgate", "Red Gate Crimson Skin", "Unlocks elite Red Gate glowing crimson theme", 120, "SKIN", true),
        ShopItem("mercy_scroll", "Penalty Mercy Scroll", "Instantly clears active Penalty Zone (max 1/month)", 130, "RARE")
    )

    // Social Media packages (Explicitly EXCLUDES YouTube & WhatsApp!)
    private val SOCIAL_PACKAGES = setOf(
        "com.instagram.android",
        "com.instagram.lite",
        "com.snapchat.android",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.twitter.android",
        "com.instagram.barcelona", // Threads
        "in.mohalla.video", // Moj
        "com.eterno.shortvideos", // Josh
        "in.mohalla.sharechat",
        "com.zhiliaoapp.musically"
    )

    // Safe apps that PAUSE Dungeon instead of failing it (Mummy/Papa phone safety!)
    private val SAFE_DUNGEON_PACKAGES = setOf(
        "com.darkeio.studypulse",
        "com.whatsapp",
        "com.whatsapp.w4b",
        "com.google.android.dialer",
        "com.android.dialer",
        "com.android.incallui",
        "com.android.phone",
        "com.android.contacts",
        "com.google.android.contacts",
        "com.android.settings",
        "com.android.camera",
        "com.android.camera2",
        "com.transsion.camera",
        "com.google.android.apps.nbu.paisa.user", // GPay
        "com.phonepe.app",
        "net.one97.paytm",
        "in.org.npci.upiapp",
        "com.google.android.apps.messaging",
        "com.android.mms",
        "com.android.systemui"
    )

    // Known mobile game package keywords for Android devices where CATEGORY_GAME may be unset
    private val KNOWN_GAME_HINTS = listOf(
        "com.pubg.imobile", // BGMI
        "com.tencent.ig",
        "com.dts.freefireth", // Free Fire
        "com.dts.freefiremax", // Free Fire MAX
        "com.mojang.minecraftpe", // Minecraft
        "com.activision.callofduty.shooter",
        "com.supercell.",
        "com.garena.",
        "com.mihoyo.",
        "com.roblox.client",
        "com.ludo.king",
        "com.kiloo.subwaysurf",
        "com.imangi.templerun",
        "com.ea.gp.",
        "com.gameloft."
    )

    // Developer/Admin strict filters: ONLY BGMI tracked in games, Facebook excluded from social!
    private val BGMI_ONLY_PACKAGES = setOf(
        "com.pubg.imobile",
        "com.tencent.ig"
    )
    private val FACEBOOK_PACKAGES = setOf(
        "com.facebook.katana",
        "com.facebook.lite"
    )

    // Clean display names so Android 11+ package visibility never shows raw package IDs
    private val FRIENDLY_APP_NAMES = mapOf(
        "com.pubg.imobile" to "BGMI",
        "com.tencent.ig" to "PUBG Mobile",
        "com.dts.freefiremax" to "Free Fire MAX",
        "com.dts.freefireth" to "Free Fire",
        "com.mojang.minecraftpe" to "Minecraft",
        "com.activision.callofduty.shooter" to "Call of Duty Mobile",
        "com.roblox.client" to "Roblox",
        "com.ludo.king" to "Ludo King",
        "com.kiloo.subwaysurf" to "Subway Surfers",
        "com.imangi.templerun" to "Temple Run",
        "com.imangi.templerun2" to "Temple Run 2",
        "com.supercell.clashofclans" to "Clash of Clans",
        "com.supercell.clashroyale" to "Clash Royale",
        "com.supercell.brawlstars" to "Brawl Stars",
        "com.instagram.android" to "Instagram",
        "com.instagram.lite" to "Instagram Lite",
        "com.snapchat.android" to "Snapchat",
        "com.facebook.katana" to "Facebook",
        "com.facebook.lite" to "Facebook Lite",
        "com.twitter.android" to "X (Twitter)",
        "com.instagram.barcelona" to "Threads",
        "in.mohalla.video" to "Moj",
        "com.eterno.shortvideos" to "Josh",
        "in.mohalla.sharechat" to "ShareChat"
    )

    fun isDeveloperAccount(): Boolean = NovaCloudHub.isCurrentUserAdmin()

    fun resolveAppLabel(ctx: Context, pkg: String): String {
        FRIENDLY_APP_NAMES[pkg]?.let { return it }
        return try {
            val ai = ctx.packageManager.getApplicationInfo(pkg, 0)
            ctx.packageManager.getApplicationLabel(ai).toString().ifBlank { pkg }
        } catch (_: Throwable) {
            pkg.substringAfterLast('.').replaceFirstChar { it.uppercase(Locale.ENGLISH) }
        }
    }

    private val soundExecutor = Executors.newSingleThreadExecutor()
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var stateChangeListener: (() -> Unit)? = null

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun setOnStateChangedListener(cb: (() -> Unit)?) {
        stateChangeListener = cb
    }

    private fun notifyStateChanged(ctx: Context) {
        mainHandler.post {
            try {
                stateChangeListener?.invoke()
            } catch (_: Throwable) {
            }
        }
        try {
            SystemStatusWidgetProvider.updateAll(ctx.applicationContext)
        } catch (_: Throwable) {
        }
    }

    // ================= PURE NATIVE SOLO LEVELING SOUND SYNTHESIZER =================

    fun isSoundEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean("sound_enabled", true)

    fun toggleSoundEnabled(ctx: Context): Boolean {
        val next = !isSoundEnabled(ctx)
        prefs(ctx).edit().putBoolean("sound_enabled", next).apply()
        if (next) playSystemSound(ctx, SoundKind.NOTIFY)
        notifyStateChanged(ctx)
        return next
    }

    fun playSystemSound(ctx: Context, kind: SoundKind) {
        if (!isSoundEnabled(ctx)) return
        soundExecutor.execute {
            var track: AudioTrack? = null
            try {
                val sampleRate = 22050
                val samples = when (kind) {
                    SoundKind.OPEN -> synthSweepChime(sampleRate, 460.0, 1180.0, 920.0, 260)
                    SoundKind.NOTIFY -> synthDoubleBlip(sampleRate, 980.0, 1480.0, 190)
                    SoundKind.CLEAR -> synthArpeggio(sampleRate, doubleArrayOf(587.3, 880.0, 1174.7), 340)
                    SoundKind.RANK_UP -> synthArpeggio(sampleRate, doubleArrayOf(392.0, 587.3, 784.0, 1174.7), 560)
                    SoundKind.WARNING -> synthWarningPulse(sampleRate, 210.0, 380)
                }
                val bufBytes = samples.size * 2
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, samples.size)
                track.play()
                val durMs = ((samples.size * 1000L) / sampleRate) + 60L
                Thread.sleep(durMs)
            } catch (_: Throwable) {
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun synthSweepChime(sr: Int, fStart: Double, fPeak: Double, fHarm: Double, ms: Int): ShortArray {
        val n = (sr * ms) / 1000
        val out = ShortArray(n)
        var phase1 = 0.0
        var phase2 = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / n.toDouble()
            val f1 = fStart + (fPeak - fStart) * (1.0 - exp(-5.5 * t))
            val env = sin(PI * t.coerceAtMost(0.12) / 0.12).coerceAtMost(1.0) * exp(-3.2 * t)
            phase1 += 2.0 * PI * f1 / sr
            phase2 += 2.0 * PI * fHarm / sr
            val v = (0.62 * sin(phase1) + 0.38 * sin(phase2)) * env * 15500.0
            out[i] = v.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthDoubleBlip(sr: Int, f1: Double, f2: Double, ms: Int): ShortArray {
        val n = (sr * ms) / 1000
        val half = n / 2
        val out = ShortArray(n)
        for (i in 0 until n) {
            val local = if (i < half) i else (i - half)
            val segLen = half.coerceAtLeast(1)
            val t = local.toDouble() / segLen.toDouble()
            val freq = if (i < half) f1 else f2
            val env = exp(-5.0 * t) * sin(PI * t.coerceAtMost(0.15) / 0.15)
            val v = (0.75 * sin(2.0 * PI * freq * i / sr) + 0.25 * sin(4.0 * PI * freq * i / sr)) * env * 14500.0
            out[i] = v.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthArpeggio(sr: Int, notes: DoubleArray, ms: Int): ShortArray {
        val n = (sr * ms) / 1000
        val out = ShortArray(n)
        val seg = (n / notes.size.coerceAtLeast(1)).coerceAtLeast(1)
        for (i in 0 until n) {
            val idx = (i / seg).coerceIn(0, notes.lastIndex)
            val local = i - idx * seg
            val t = local.toDouble() / seg.toDouble()
            val env = exp(-3.0 * t) * sin(PI * t.coerceAtMost(0.10) / 0.10)
            val f = notes[idx]
            val v = (0.72 * sin(2.0 * PI * f * i / sr) + 0.28 * sin(2.0 * PI * (f * 1.5) * i / sr)) * env * 15500.0
            out[i] = v.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthWarningPulse(sr: Int, baseF: Double, ms: Int): ShortArray {
        val n = (sr * ms) / 1000
        val half = n / 2
        val out = ShortArray(n)
        for (i in 0 until n) {
            val local = if (i < half) i else (i - half)
            val t = local.toDouble() / half.coerceAtLeast(1).toDouble()
            val env = if (t < 0.72) exp(-1.8 * t) else 0.0
            val v = (0.65 * sin(2.0 * PI * baseF * i / sr) + 0.35 * sin(2.0 * PI * (baseF * 1.41) * i / sr)) * env * 16500.0
            out[i] = v.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    // ================= DATE / WEEK KEYS & ROLLOVER ENGINE =================

    fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date())

    fun weekKey(): String {
        val cal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
        }
        return String.format(Locale.ENGLISH, "%d-W%02d", cal.get(Calendar.YEAR), cal.get(Calendar.WEEK_OF_YEAR))
    }

    fun monthKey(): String = SimpleDateFormat("yyyy-MM", Locale.ENGLISH).format(Date())

    private fun isTodaySunday(): Boolean = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY

    fun isHolidayToday(ctx: Context): Boolean {
        val p = prefs(ctx)
        val tKey = todayKey()
        if (isTodaySunday()) return true
        val savedHolidays = p.getStringSet("holiday_dates_${weekKey()}", emptySet()) ?: emptySet()
        return savedHolidays.contains(tKey)
    }

    fun toggleTodayHoliday(ctx: Context): Pair<Boolean, String> {
        if (isTodaySunday()) {
            return false to "Sunday is automatically Holiday Mode (6h target, 7:00 AM wake-up)"
        }
        val p = prefs(ctx)
        val wKey = weekKey()
        val tKey = todayKey()
        val set = (p.getStringSet("holiday_dates_$wKey", emptySet()) ?: emptySet()).toMutableSet()
        val nowHoliday = if (set.contains(tKey)) {
            set.remove(tKey)
            false
        } else {
            set.add(tKey)
            true
        }
        p.edit().putStringSet("holiday_dates_$wKey", set).apply()
        scheduleMorningWakeAlarm(ctx)
        notifyStateChanged(ctx)
        val msg = if (nowHoliday) {
            "Holiday Mode ON: 6h target (70% pass) • 7:00 AM wake-up • 3h social limit"
        } else {
            "School Day Mode ON: 4h target (80% pass) • 5:30 AM wake-up • 1.5h social limit"
        }
        return true to msg
    }

    private fun computeWeeklyTargets(ctx: Context): Pair<Int, Int> {
        val p = prefs(ctx)
        val wKey = weekKey()
        val extraHolidays = (p.getStringSet("holiday_dates_$wKey", emptySet()) ?: emptySet()).size
        val holidayDays = (1 + extraHolidays).coerceAtMost(7) // 1 Sunday + any manual holidays
        val normalDays = (7 - holidayDays).coerceAtLeast(0)
        val totalWeeklyMin = normalDays * 240 + holidayDays * 360
        val baseOfflineQuota = ((totalWeeklyMin * 30) / 100)
        val boostMin = if (p.getString("offline_boost_week", "") == wKey) 60 else 0
        return totalWeeklyMin to (baseOfflineQuota + boostMin)
    }

    fun getRankForXp(xp: Int): RankInfo {
        var matched = RANKS.first()
        for (r in RANKS) {
            if (xp >= r.minXp) matched = r
        }
        return matched
    }

    fun getEquippedSkin(ctx: Context): HologramSkin {
        val id = prefs(ctx).getString("equipped_skin", "skin_blue") ?: "skin_blue"
        return SKINS.firstOrNull { it.id == id } ?: SKINS.first()
    }

    fun getOwnedItems(ctx: Context): Set<String> {
        return prefs(ctx).getStringSet("owned_cosmetics", setOf("skin_blue")) ?: setOf("skin_blue")
    }

    private fun ensureDayAndWeekRollover(ctx: Context) {
        val p = prefs(ctx)
        if (!p.contains("first_init_ms")) {
            p.edit().putLong("first_init_ms", System.currentTimeMillis()).apply()
            scheduleMorningWakeAlarm(ctx)
        }
        val tKey = todayKey()
        val wKey = weekKey()
        val lastDay = p.getString("active_day_key", "") ?: ""
        val lastWeek = p.getString("active_week_key", "") ?: ""

        if (lastDay.isNotEmpty() && lastDay != tKey) {
            evaluateFinishedDay(ctx, lastDay)
            p.edit()
                .putString("active_day_key", tKey)
                .putInt("today_dungeon_min", 0)
                .putInt("today_dungeon_xp", 0)
                .putInt("today_offline_min", 0)
                .putInt("today_app_study_min", 0)
                .putBoolean("today_wake_done", false)
                .putBoolean("today_100_claimed", false)
                .putBoolean("today_pass_xp_claimed", false)
                .putInt("today_social_penalty_buckets", 0)
                .apply()
            scheduleMorningWakeAlarm(ctx)
        } else if (lastDay.isEmpty()) {
            p.edit().putString("active_day_key", tKey).apply()
        }

        if (lastWeek.isNotEmpty() && lastWeek != wKey) {
            evaluateFinishedWeek(ctx, lastWeek)
            p.edit()
                .putString("active_week_key", wKey)
                .putInt("weekly_xp_earned", 0)
                .putInt("weekly_offline_used_min", 0)
                .putInt("weekly_total_study_min", 0)
                .putBoolean("weekly_boss_done", false)
                .putInt("weekly_game_penalty_buckets", 0)
                .putInt("weekly_penalty_count", 0)
                .apply()
        } else if (lastWeek.isEmpty()) {
            p.edit().putString("active_week_key", wKey).apply()
        }
    }

    private fun evaluateFinishedDay(ctx: Context, finishedDayKey: String) {
        val p = prefs(ctx)
        val studiedMin = p.getInt("today_app_study_min", 0) +
            p.getInt("today_dungeon_min", 0) +
            p.getInt("today_offline_min", 0)
        val wasHoliday = p.getBoolean("day_was_holiday_$finishedDayKey", false)
        val passReqMin = if (wasHoliday) 252 else 192 // 70% of 6h = 252m, 80% of 4h = 192m
        val socialMin = p.getInt("today_social_cached_min", 0)
        val socialLimit = if (wasHoliday) 180 else 90

        // Social media self-control rewards for completed day
        if (socialMin <= socialLimit && studiedMin >= 30) {
            val pct = (socialMin * 100) / socialLimit.coerceAtLeast(1)
            addXpInternal(ctx, 15, respectWeeklyCap = true)
            if (pct <= 10) {
                addXpInternal(ctx, 10, respectWeeklyCap = true)
                addCoinsInternal(ctx, 2)
                incrementStat(ctx, "stat_dis", 2)
            } else if (pct <= 20) {
                addXpInternal(ctx, 5, respectWeeklyCap = true)
                incrementStat(ctx, "stat_dis", 1)
            }
        }

        if (studiedMin >= passReqMin) {
            val nextStreak = p.getInt("streak_days", 0) + 1
            p.edit().putInt("streak_days", nextStreak).apply()
            incrementStat(ctx, "stat_con", 1)
        } else {
            val shields = p.getInt("streak_shields", 0)
            if (shields > 0) {
                p.edit().putInt("streak_shields", shields - 1).apply()
            } else {
                val curXp = p.getInt("total_xp", 0)
                val newXp = (curXp - 60).coerceAtLeast(0)
                val penCount = p.getInt("weekly_penalty_count", 0) + 1
                p.edit()
                    .putInt("total_xp", newXp)
                    .putInt("streak_days", 0)
                    .putBoolean("penalty_active", true)
                    .putInt("penalty_remaining_min", 45)
                    .putInt("weekly_penalty_count", penCount)
                    .apply()
            }
        }
    }

    private fun evaluateFinishedWeek(ctx: Context, finishedWeekKey: String) {
        val p = prefs(ctx)
        val penalties = p.getInt("weekly_penalty_count", 0)
        val gameMin = p.getInt("weekly_game_cached_min", 0)
        val gameLimit = BASE_WEEKLY_GAME_LIMIT_MIN + if (p.getString("game_pass_week", "") == finishedWeekKey) 60 else 0
        val totalStudied = p.getInt("weekly_total_study_min", 0)
        if (penalties == 0 && gameMin <= gameLimit && totalStudied >= 900) {
            addXpInternal(ctx, 40, respectWeeklyCap = false)
            addCoinsInternal(ctx, 10)
            incrementStat(ctx, "stat_dis", 2)
        }
    }

    private fun addXpInternal(ctx: Context, delta: Int, respectWeeklyCap: Boolean): Int {
        if (delta == 0) return 0
        val p = prefs(ctx)
        val oldXp = p.getInt("total_xp", 0)
        val oldRank = getRankForXp(oldXp).code
        val weekEarned = p.getInt("weekly_xp_earned", 0)
        val allowedDelta = if (delta > 0 && respectWeeklyCap) {
            (WEEKLY_XP_CAP - weekEarned).coerceAtLeast(0).let { delta.coerceAtMost(it) }
        } else delta

        val newXp = (oldXp + allowedDelta).coerceAtLeast(0)
        val newWeekEarned = if (allowedDelta > 0) weekEarned + allowedDelta else weekEarned
        p.edit()
            .putInt("total_xp", newXp)
            .putInt("weekly_xp_earned", newWeekEarned)
            .apply()

        val newRank = getRankForXp(newXp).code
        if (newRank != oldRank && newXp > oldXp) {
            playSystemSound(ctx, SoundKind.RANK_UP)
        }
        backupToFirebaseQuietly(ctx)
        return allowedDelta
    }

    private fun addCoinsInternal(ctx: Context, delta: Int) {
        val p = prefs(ctx)
        val cur = p.getInt("coins", 0)
        p.edit().putInt("coins", (cur + delta).coerceAtLeast(0)).apply()
    }

    private fun incrementStat(ctx: Context, key: String, amount: Int) {
        val p = prefs(ctx)
        val cur = p.getInt(key, 10)
        p.edit().putInt(key, cur + amount).apply()
    }

    // ================= REAL-TIME STUDY + USAGE STATS SYNC =================

    fun syncRealTimeMetrics(ctx: Context, appStudySecondsToday: Long? = null): SystemSnapshot {
        ensureDayAndWeekRollover(ctx)
        val p = prefs(ctx)
        val tKey = todayKey()
        val holiday = isHolidayToday(ctx)
        p.edit().putBoolean("day_was_holiday_$tKey", holiday).apply()

        // 1. Sync in-app PDF + tracked study apps minutes
        val studySec = appStudySecondsToday ?: try {
            UsageTrackerManager.getTodayStats(ctx).totalStudySeconds
        } catch (_: Throwable) {
            0L
        }
        val appMin = (studySec / 60L).toInt().coerceAtLeast(0)
        val prevAppMin = p.getInt("today_app_study_min", 0)
        if (appMin > prevAppMin) {
            val deltaMin = appMin - prevAppMin
            val weekSum = p.getInt("weekly_total_study_min", 0) + deltaMin
            p.edit()
                .putInt("today_app_study_min", appMin)
                .putInt("weekly_total_study_min", weekSum)
                .apply()
            applyStudyProgressToPenaltyAndStats(ctx, deltaMin)
        }

        // 2. Real-Time Social Media (Daily) & Games (Weekly 9h) via UsageStatsManager
        if (UsageTrackerManager.hasUsageAccessPermission(ctx)) {
            val socialMin = queryTodaySocialMinutes(ctx)
            val gameMin = queryWeeklyGameMinutes(ctx)
            p.edit()
                .putInt("today_social_cached_min", socialMin)
                .putInt("weekly_game_cached_min", gameMin)
                .apply()

            // Deduct over-limit social XP (per extra 15 min bucket)
            val socialLimit = if (holiday) 180 else 90
            if (socialMin > socialLimit) {
                val buckets = (socialMin - socialLimit) / 15
                val prevBuckets = p.getInt("today_social_penalty_buckets", 0)
                if (buckets > prevBuckets) {
                    val diff = buckets - prevBuckets
                    addXpInternal(ctx, -(diff * 10), respectWeeklyCap = false)
                    p.edit().putInt("today_social_penalty_buckets", buckets).apply()
                }
            }

            // Deduct over-limit weekly game XP (per extra 15 min bucket)
            val gameLimit = getWeeklyGameLimitMinutes(ctx)
            if (gameMin > gameLimit) {
                val buckets = (gameMin - gameLimit) / 15
                val prevBuckets = p.getInt("weekly_game_penalty_buckets", 0)
                if (buckets > prevBuckets) {
                    val diff = buckets - prevBuckets
                    addXpInternal(ctx, -(diff * 20), respectWeeklyCap = false)
                    p.edit().putInt("weekly_game_penalty_buckets", buckets).apply()
                }
            }
        }

        // 3. Check Today's Study Pass (80%/70%) & 100% Coin Reward
        checkDailyStudyMilestones(ctx)

        // 4. Update active Dungeon heartbeat (Awake check + Safe App / Distraction check)
        tickDungeonWatchdog(ctx)

        return getSnapshot(ctx)
    }

    private fun applyStudyProgressToPenaltyAndStats(ctx: Context, addedMinutes: Int) {
        if (addedMinutes <= 0) return
        val p = prefs(ctx)
        if (p.getBoolean("penalty_active", false)) {
            val rem = (p.getInt("penalty_remaining_min", 45) - addedMinutes).coerceAtLeast(0)
            if (rem == 0) {
                p.edit().putBoolean("penalty_active", false).putInt("penalty_remaining_min", 0).apply()
                playSystemSound(ctx, SoundKind.CLEAR)
            } else {
                p.edit().putInt("penalty_remaining_min", rem).apply()
            }
        }
        val intCarry = p.getInt("int_min_carry", 0) + addedMinutes
        if (intCarry >= 60) {
            incrementStat(ctx, "stat_int", intCarry / 60)
            p.edit().putInt("int_min_carry", intCarry % 60).apply()
        } else {
            p.edit().putInt("int_min_carry", intCarry).apply()
        }
    }

    private fun checkDailyStudyMilestones(ctx: Context) {
        val p = prefs(ctx)
        if (p.getBoolean("penalty_active", false)) return // No new XP until Penalty cleared!
        val holiday = isHolidayToday(ctx)
        val targetMin = if (holiday) 360 else 240
        val passMin = if (holiday) 252 else 192
        val totalToday = p.getInt("today_app_study_min", 0) +
            p.getInt("today_dungeon_min", 0) +
            p.getInt("today_offline_min", 0)

        if (totalToday >= passMin && !p.getBoolean("today_pass_xp_claimed", false)) {
            val passXp = if (holiday) 45 else 35
            addXpInternal(ctx, passXp, respectWeeklyCap = true)
            p.edit().putBoolean("today_pass_xp_claimed", true).apply()
            playSystemSound(ctx, SoundKind.CLEAR)
        }
        if (totalToday >= targetMin && !p.getBoolean("today_100_claimed", false)) {
            val bonusXp = if (holiday) 20 else 15
            val coinsEarned = if (holiday) 10 else 5
            addXpInternal(ctx, bonusXp, respectWeeklyCap = true)
            addCoinsInternal(ctx, coinsEarned)
            incrementStat(ctx, "stat_int", 1)
            p.edit().putBoolean("today_100_claimed", true).apply()
            playSystemSound(ctx, SoundKind.CLEAR)
        }
    }

    // ================= WAKE-UP QUEST (EARLY BIRD FROM 4:00 AM) =================

    fun isEarlyBirdWindowNow(ctx: Context): Boolean {
        val cal = Calendar.getInstance()
        val minsOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val targetMins = if (isHolidayToday(ctx)) (7 * 60) else (5 * 60 + 30)
        return minsOfDay in (4 * 60)..(targetMins + 20)
    }

    fun generateWakeChallenge(): Triple<String, Int, String> {
        val kind = (System.currentTimeMillis() % 4).toInt()
        return when (kind) {
            0 -> {
                val a = (14..38).random()
                val b = (11..29).random()
                Triple("$a + $b = ?", a + b, "Quick Mental Warm-up")
            }
            1 -> {
                val a = (7..16).random()
                val b = (4..9).random()
                Triple("$a x $b = ?", a * b, "Multiplication Check")
            }
            2 -> {
                val a = (5..14).random()
                Triple("$a^2 + 10 = ?", a * a + 10, "Square Check")
            }
            else -> {
                val v = (12..36).random()
                val r = (2..6).random()
                Triple("V = ${v * r} V, R = $r ohm -> I (A) = ?", v, "Ohm's Law (I = V/R)")
            }
        }
    }

    fun completeWakeUpCheckIn(ctx: Context): Pair<Boolean, String> {
        ensureDayAndWeekRollover(ctx)
        val p = prefs(ctx)
        if (p.getBoolean("today_wake_done", false)) {
            return false to "Wake-Up Quest already cleared for today!"
        }
        val cal = Calendar.getInstance()
        val minsOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val holiday = isHolidayToday(ctx)
        val targetMins = if (holiday) (7 * 60) else (5 * 60 + 30)

        if (minsOfDay < 4 * 60) {
            return false to "Early Bird Wake-Up opens at 4:00 AM!"
        }

        val isEarly = minsOfDay <= (targetMins - 15)
        val onTime = minsOfDay <= (targetMins + 15)

        p.edit().putBoolean("today_wake_done", true).apply()
        cancelTodayWakeAlarm(ctx)

        val msg = when {
            isEarly -> {
                val xp = addXpInternal(ctx, 20, respectWeeklyCap = true)
                incrementStat(ctx, "stat_dis", 2)
                playSystemSound(ctx, SoundKind.CLEAR)
                "EARLY BIRD AWAKENING! +$xp XP & +2 DIS (Alarm auto-cancelled)"
            }
            onTime -> {
                val xp = addXpInternal(ctx, 15, respectWeeklyCap = true)
                incrementStat(ctx, "stat_dis", 1)
                playSystemSound(ctx, SoundKind.CLEAR)
                "WAKE-UP QUEST CLEARED! +$xp XP & +1 DIS"
            }
            else -> {
                val xp = addXpInternal(ctx, 5, respectWeeklyCap = true)
                playSystemSound(ctx, SoundKind.NOTIFY)
                "Late Check-in logged (+$xp XP). Aim before ${if (holiday) "7:00 AM" else "5:30 AM"} tomorrow!"
            }
        }
        notifyStateChanged(ctx)
        return true to msg
    }

    fun scheduleMorningWakeAlarm(ctx: Context) {
        try {
            val appCtx = ctx.applicationContext
            val am = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val cal = Calendar.getInstance()
            val nowMs = cal.timeInMillis

            val todayHoliday = isHolidayToday(appCtx)
            cal.set(Calendar.HOUR_OF_DAY, if (todayHoliday) 7 else 5)
            cal.set(Calendar.MINUTE, if (todayHoliday) 0 else 30)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)

            if (cal.timeInMillis <= nowMs || prefs(appCtx).getBoolean("today_wake_done", false)) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                val tomorrowSun = cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
                cal.set(Calendar.HOUR_OF_DAY, if (tomorrowSun) 7 else 5)
                cal.set(Calendar.MINUTE, if (tomorrowSun) 0 else 30)
            }

            val pi = PendingIntent.getBroadcast(
                appCtx,
                8812,
                Intent(appCtx, SystemAlarmReceiver::class.java).apply { action = ACTION_SYSTEM_WAKE_ALARM },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                } else {
                    am.setExact(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                }
            } catch (_: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                } else {
                    am.set(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun cancelTodayWakeAlarm(ctx: Context) {
        try {
            val appCtx = ctx.applicationContext
            val am = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(
                appCtx,
                8812,
                Intent(appCtx, SystemAlarmReceiver::class.java).apply { action = ACTION_SYSTEM_WAKE_ALARM },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.cancel(pi)
            scheduleMorningWakeAlarm(appCtx)
        } catch (_: Throwable) {
        }
    }

    // ================= 30% WEEKLY OFFLINE STUDY QUOTA =================

    fun getOfflineLogs(ctx: Context): List<OfflineLogEntry> {
        val raw = prefs(ctx).getString("offline_logs_json", "[]") ?: "[]"
        val out = mutableListOf<OfflineLogEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(
                    OfflineLogEntry(
                        timestampMs = o.optLong("ts", 0L),
                        minutes = o.optInt("min", 0),
                        topic = o.optString("topic", "")
                    )
                )
            }
        } catch (_: Throwable) {
        }
        return out
    }

    fun claimOfflineStudyMinutes(ctx: Context, minutes: Int, topicNote: String): Pair<Boolean, String> {
        ensureDayAndWeekRollover(ctx)
        val cleanTopic = topicNote.trim()
        if (minutes < 15) return false to "Minimum 15 minutes required per offline entry"
        if (cleanTopic.length < 4) return false to "Write what you studied (e.g. Physics Ray Optics numericals)"

        val p = prefs(ctx)
        val (_, weeklyQuota) = computeWeeklyTargets(ctx)
        val used = p.getInt("weekly_offline_used_min", 0)
        val remaining = (weeklyQuota - used).coerceAtLeast(0)
        if (remaining <= 0) {
            return false to "Weekly 30% Offline Quota exhausted! Unlocks Monday 5:00 AM (or use Shop Boost)"
        }
        val accepted = minutes.coerceAtMost(remaining)
        val newUsed = used + accepted
        val todayOff = p.getInt("today_offline_min", 0) + accepted
        val weekTotal = p.getInt("weekly_total_study_min", 0) + accepted

        val logs = getOfflineLogs(ctx).toMutableList()
        logs.add(0, OfflineLogEntry(System.currentTimeMillis(), accepted, cleanTopic))
        val arr = JSONArray()
        for (item in logs.take(25)) {
            arr.put(JSONObject().apply {
                put("ts", item.timestampMs)
                put("min", item.minutes)
                put("topic", item.topic)
            })
        }

        p.edit()
            .putInt("weekly_offline_used_min", newUsed)
            .putInt("today_offline_min", todayOff)
            .putInt("weekly_total_study_min", weekTotal)
            .putString("offline_logs_json", arr.toString())
            .apply()

        applyStudyProgressToPenaltyAndStats(ctx, accepted)
        checkDailyStudyMilestones(ctx)
        playSystemSound(ctx, SoundKind.CLEAR)
        notifyStateChanged(ctx)
        return true to "Logged +$accepted min offline study ($cleanTopic). Remaining weekly quota: ${weeklyQuota - newUsed} min"
    }

    // ================= ENTER DUNGEON (5 XP/HOUR, MAX 15 XP/DAY + PARENT PAUSE + AWAKE CHECK) =================

    fun getDungeonState(ctx: Context): DungeonState {
        val p = prefs(ctx)
        val active = p.getBoolean("dungeon_active", false)
        val paused = p.getBoolean("dungeon_paused", false)
        val pauseReason = p.getString("dungeon_pause_reason", "") ?: ""
        val accum = p.getLong("dungeon_accum_ms", 0L)
        val startMs = p.getLong("dungeon_run_start_ms", 0L)
        val now = System.currentTimeMillis()
        val liveElapsed = if (active && !paused && startMs > 0L) {
            accum + (now - startMs).coerceAtLeast(0L)
        } else accum
        val pending = p.getBoolean("dungeon_awake_pending", false)
        val deadline = p.getLong("dungeon_awake_deadline_ms", 0L)
        val xpToday = p.getInt("today_dungeon_xp", 0)
        return DungeonState(active, paused, pauseReason, liveElapsed, pending, deadline, xpToday)
    }

    fun startDungeon(ctx: Context): Pair<Boolean, String> {
        ensureDayAndWeekRollover(ctx)
        val p = prefs(ctx)
        if (p.getBoolean("dungeon_active", false)) {
            return false to "Study Dungeon is already running!"
        }
        val now = System.currentTimeMillis()
        p.edit()
            .putBoolean("dungeon_active", true)
            .putBoolean("dungeon_paused", false)
            .putString("dungeon_pause_reason", "")
            .putLong("dungeon_accum_ms", 0L)
            .putLong("dungeon_run_start_ms", now)
            .putLong("dungeon_awake_accum_ms", 0L)
            .putBoolean("dungeon_awake_pending", false)
            .putLong("dungeon_awake_deadline_ms", 0L)
            .apply()
        playSystemSound(ctx, SoundKind.OPEN)
        notifyStateChanged(ctx)
        return true to "DUNGEON ENTERED! Lock phone & study. Rate: 5 XP/hr (max 15 XP/day)."
    }

    fun pauseDungeon(ctx: Context, reason: String = "Parent / Safe Pause"): Pair<Boolean, String> {
        val p = prefs(ctx)
        if (!p.getBoolean("dungeon_active", false)) return false to "No active Dungeon"
        if (p.getBoolean("dungeon_paused", false)) return false to "Dungeon already paused"
        val now = System.currentTimeMillis()
        val startMs = p.getLong("dungeon_run_start_ms", now)
        val delta = (now - startMs).coerceAtLeast(0L)
        val newAccum = p.getLong("dungeon_accum_ms", 0L) + delta
        val newAwakeAccum = p.getLong("dungeon_awake_accum_ms", 0L) + delta
        p.edit()
            .putBoolean("dungeon_paused", true)
            .putString("dungeon_pause_reason", reason)
            .putLong("dungeon_accum_ms", newAccum)
            .putLong("dungeon_awake_accum_ms", newAwakeAccum)
            .putLong("dungeon_run_start_ms", 0L)
            .putBoolean("dungeon_awake_pending", false)
            .apply()
        playSystemSound(ctx, SoundKind.NOTIFY)
        notifyStateChanged(ctx)
        return true to "Dungeon safely paused ($reason). Awake check frozen!"
    }

    fun resumeDungeon(ctx: Context): Pair<Boolean, String> {
        val p = prefs(ctx)
        if (!p.getBoolean("dungeon_active", false)) return false to "No active Dungeon"
        if (!p.getBoolean("dungeon_paused", false)) return false to "Dungeon already running"
        val now = System.currentTimeMillis()
        p.edit()
            .putBoolean("dungeon_paused", false)
            .putString("dungeon_pause_reason", "")
            .putLong("dungeon_run_start_ms", now)
            .putBoolean("dungeon_awake_pending", false)
            .apply()
        playSystemSound(ctx, SoundKind.OPEN)
        notifyStateChanged(ctx)
        return true to "Dungeon resumed! Stay locked in."
    }

    fun confirmDungeonAwakeCheck(ctx: Context): Pair<Boolean, String> {
        val p = prefs(ctx)
        if (!p.getBoolean("dungeon_active", false)) return false to "No active Dungeon"
        val now = System.currentTimeMillis()
        val wasPaused = p.getBoolean("dungeon_paused", false)
        p.edit()
            .putBoolean("dungeon_awake_pending", false)
            .putLong("dungeon_awake_deadline_ms", 0L)
            .putLong("dungeon_awake_accum_ms", 0L)
            .apply()
        if (wasPaused) {
            p.edit()
                .putBoolean("dungeon_paused", false)
                .putString("dungeon_pause_reason", "")
                .putLong("dungeon_run_start_ms", now)
                .apply()
        }
        playSystemSound(ctx, SoundKind.NOTIFY)
        notifyStateChanged(ctx)
        return true to "Awake confirmed! Next check in 40 minutes."
    }

    fun finishDungeon(ctx: Context): Pair<Boolean, String> {
        ensureDayAndWeekRollover(ctx)
        val state = getDungeonState(ctx)
        val p = prefs(ctx)
        if (!state.active) return false to "No active Dungeon"

        val totalMin = (state.elapsedMs / 60_000L).toInt().coerceAtLeast(0)
        p.edit()
            .putBoolean("dungeon_active", false)
            .putBoolean("dungeon_paused", false)
            .putString("dungeon_pause_reason", "")
            .putLong("dungeon_accum_ms", 0L)
            .putLong("dungeon_run_start_ms", 0L)
            .putLong("dungeon_awake_accum_ms", 0L)
            .putBoolean("dungeon_awake_pending", false)
            .apply()

        if (totalMin < 10) {
            notifyStateChanged(ctx)
            return false to "Session under 10 min ($totalMin min) — not counted."
        }

        // Strict anti-cheat Dungeon XP: 5 XP/hour, MAX 15 XP/day cap!
        val rawXp = ((totalMin * DUNGEON_XP_PER_HOUR) / 60).coerceAtLeast(if (totalMin >= 15) 1 else 0)
        val xpAlreadyToday = p.getInt("today_dungeon_xp", 0)
        val remainingCap = (DUNGEON_MAX_XP_PER_DAY - xpAlreadyToday).coerceAtLeast(0)
        val grantedDungeonXp = if (p.getBoolean("penalty_active", false)) 0 else rawXp.coerceAtMost(remainingCap)

        val actualAddedXp = if (grantedDungeonXp > 0) addXpInternal(ctx, grantedDungeonXp, respectWeeklyCap = true) else 0
        val newTodayDungeonMin = p.getInt("today_dungeon_min", 0) + totalMin
        val newWeekStudy = p.getInt("weekly_total_study_min", 0) + totalMin

        p.edit()
            .putInt("today_dungeon_min", newTodayDungeonMin)
            .putInt("today_dungeon_xp", xpAlreadyToday + actualAddedXp)
            .putInt("weekly_total_study_min", newWeekStudy)
            .apply()

        if (totalMin >= 45) {
            incrementStat(ctx, "stat_foc", totalMin / 45)
        }
        applyStudyProgressToPenaltyAndStats(ctx, totalMin)
        checkDailyStudyMilestones(ctx)
        playSystemSound(ctx, SoundKind.CLEAR)
        notifyStateChanged(ctx)

        val capNote = if (xpAlreadyToday + actualAddedXp >= DUNGEON_MAX_XP_PER_DAY) " (15 XP/day Dungeon cap hit)" else ""
        return true to "DUNGEON CLEARED! +$totalMin min study • +$actualAddedXp XP$capNote"
    }

    fun tickDungeonWatchdog(ctx: Context): String? {
        val p = prefs(ctx)
        if (!p.getBoolean("dungeon_active", false)) return null
        if (p.getBoolean("dungeon_paused", false)) return null

        val now = System.currentTimeMillis()
        val startMs = p.getLong("dungeon_run_start_ms", now)
        val runDelta = (now - startMs).coerceAtLeast(0L)
        val awakeTotal = p.getLong("dungeon_awake_accum_ms", 0L) + runDelta

        // 1. Check if user opened a Distraction app (BGMI/IG/Snapchat/Games) > 20s during active Dungeon
        if (UsageTrackerManager.hasUsageAccessPermission(ctx)) {
            val badApp = detectRecentDistractionInWindow(ctx, (now - 90_000L).coerceAtLeast(startMs), now)
            if (badApp != null) {
                p.edit()
                    .putBoolean("dungeon_active", false)
                    .putBoolean("dungeon_paused", false)
                    .putLong("dungeon_accum_ms", 0L)
                    .putLong("dungeon_run_start_ms", 0L)
                    .putBoolean("dungeon_awake_pending", false)
                    .apply()
                playSystemSound(ctx, SoundKind.WARNING)
                notifyStateChanged(ctx)
                return "DUNGEON FAILED! Distraction detected ($badApp)."
            }
        }

        // 2. 40-minute Awake Check (ONLY while active & NOT paused!)
        val pending = p.getBoolean("dungeon_awake_pending", false)
        if (!pending && awakeTotal >= AWAKE_CHECK_INTERVAL_MS) {
            p.edit()
                .putBoolean("dungeon_awake_pending", true)
                .putLong("dungeon_awake_deadline_ms", now + AWAKE_CHECK_WINDOW_MS)
                .apply()
            vibrateGentle(ctx)
            playSystemSound(ctx, SoundKind.NOTIFY)
            notifyStateChanged(ctx)
            return "AWAKE CHECK: Tap Confirm within 2 min to keep Dungeon running!"
        } else if (pending) {
            val deadline = p.getLong("dungeon_awake_deadline_ms", 0L)
            if (deadline > 0L && now > deadline) {
                pauseDungeon(ctx, "Auto-Paused (Missed 40m Awake Check)")
                return "Dungeon auto-paused (Awake check timed out — no fake time added)."
            }
        }
        return null
    }

    private fun vibrateGentle(ctx: Context) {
        try {
            val vib = ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(260L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(260L)
            }
        } catch (_: Throwable) {
        }
    }

    // ================= WEEKLY BOSS RAID & SUNDAY BOSS REPORT =================

    fun completeWeeklyBossRaid(ctx: Context, raidTitle: String): Pair<Boolean, String> {
        ensureDayAndWeekRollover(ctx)
        val p = prefs(ctx)
        if (p.getBoolean("weekly_boss_done", false)) {
            return false to "Weekly Boss Raid already conquered! Next Boss Raid unlocks Monday."
        }
        val clean = raidTitle.trim().ifEmpty { "3-Hour Full PYQ Paper Raid" }
        val xp = addXpInternal(ctx, 40, respectWeeklyCap = true)
        addCoinsInternal(ctx, 10)
        incrementStat(ctx, "stat_int", 2)
        incrementStat(ctx, "stat_foc", 2)
        p.edit()
            .putBoolean("weekly_boss_done", true)
            .putString("last_boss_title", clean)
            .apply()
        playSystemSound(ctx, SoundKind.RANK_UP)
        notifyStateChanged(ctx)
        return true to "BOSS RAID CONQUERED ($clean)! +$xp XP & +10 Coins"
    }

    fun getWeeklyReport(ctx: Context): WeeklyReport {
        val snap = getSnapshot(ctx)
        val p = prefs(ctx)
        val weekStudy = p.getInt("weekly_total_study_min", snap.todayTotalStudyMin)
        val penalties = p.getInt("weekly_penalty_count", 0)
        val clean = penalties == 0 && snap.weeklyGameMin <= snap.weeklyGameLimitMin

        val weeksLeft = (snap.daysToBoard / 7.0).coerceAtLeast(1.0)
        val weeklyPace = snap.weeklyXpEarned.coerceAtLeast(350)
        val projectedTotal = snap.totalXp + (weeklyPace * weeksLeft).toInt()
        val projectedRank = getRankForXp(projectedTotal).label

        return WeeklyReport(
            weekKey = weekKey(),
            totalStudyMin = weekStudy,
            targetStudyMin = snap.weeklyTargetTotalMin,
            offlineUsedMin = snap.weeklyOfflineUsedMin,
            offlineQuotaMin = snap.weeklyOfflineQuotaMin,
            gameUsedMin = snap.weeklyGameMin,
            gameLimitMin = snap.weeklyGameLimitMin,
            socialTodayMin = snap.todaySocialMin,
            weeklyXp = snap.weeklyXpEarned,
            cleanWeekEligible = clean,
            projectedRankByBoard = projectedRank
        )
    }

    // ================= STRICT SYSTEM COIN SHOP =================

    fun getShopItemOwnedCount(ctx: Context, itemId: String): Int {
        val p = prefs(ctx)
        val wKey = weekKey()
        val owned = getOwnedItems(ctx)
        return when (itemId) {
            "offline_boost" -> if (p.getString("offline_boost_week", "") == wKey) 1 else 0
            "game_pass" -> if (p.getString("game_pass_week", "") == wKey) 1 else 0
            "streak_shield" -> p.getInt("streak_shields", 0).coerceAtLeast(0)
            "mercy_scroll" -> p.getInt("mercy_scrolls", 0).coerceAtLeast(0)
            else -> if (owned.contains(itemId)) 1 else 0
        }
    }

    fun getOwnedCosmeticCount(ctx: Context): Int {
        val owned = getOwnedItems(ctx)
        return SHOP_ITEMS.count { it.isCosmetic && owned.contains(it.id) }
    }

    fun buyOrEquipShopItem(ctx: Context, itemId: String): Pair<Boolean, String> {
        ensureDayAndWeekRollover(ctx)
        val item = SHOP_ITEMS.firstOrNull { it.id == itemId } ?: return false to "Item not found"
        val p = prefs(ctx)
        val owned = getOwnedItems(ctx).toMutableSet()
        val coins = p.getInt("coins", 0)
        val wKey = weekKey()
        val mKey = monthKey()

        // Cosmetic already owned -> equip directly!
        if (item.isCosmetic && owned.contains(item.id)) {
            if (item.tag == "SKIN") {
                p.edit().putString("equipped_skin", item.id).apply()
                playSystemSound(ctx, SoundKind.OPEN)
                notifyStateChanged(ctx)
                return true to "Equipped ${item.name}!"
            } else if (item.tag == "TITLE") {
                p.edit().putString("equipped_title", "Board Monarch").apply()
                playSystemSound(ctx, SoundKind.OPEN)
                notifyStateChanged(ctx)
                return true to "Equipped [Board Monarch] title!"
            }
        }

        // If user already owns a stored Mercy Scroll & penalty is active -> activate it free!
        if (item.id == "mercy_scroll" && p.getInt("mercy_scrolls", 0) > 0 && p.getBoolean("penalty_active", false)) {
            p.edit()
                .putInt("mercy_scrolls", (p.getInt("mercy_scrolls", 1) - 1).coerceAtLeast(0))
                .putBoolean("penalty_active", false)
                .putInt("penalty_remaining_min", 0)
                .apply()
            playSystemSound(ctx, SoundKind.RANK_UP)
            notifyStateChanged(ctx)
            return true to "Used stored Mercy Scroll! Penalty Zone cleared."
        }

        // Strict cooldown & inventory checks
        when (item.id) {
            "offline_boost" -> {
                if (p.getString("offline_boost_week", "") == wKey) {
                    return false to "Already active this week (Owned: 1). Resets Monday."
                }
            }
            "game_pass" -> {
                if (p.getString("game_pass_week", "") == wKey) {
                    return false to "Already active this week (Owned: 1). Max 1/week!"
                }
            }
            "streak_shield" -> {
                if (p.getInt("streak_shields", 0) >= 1) {
                    return false to "Max 1 Streak Shield allowed in bag at a time!"
                }
            }
            "mercy_scroll" -> {
                if (p.getInt("mercy_scrolls", 0) >= 1) {
                    return false to "You already hold 1 Mercy Scroll in bag!"
                }
                if (p.getString("mercy_scroll_month", "") == mKey) {
                    return false to "Penalty Mercy Scroll can only be bought once per month!"
                }
            }
        }

        if (coins < item.cost) {
            return false to "Need ${item.cost} Coins (You have $coins). Hit 100% study targets to earn!"
        }

        p.edit().putInt("coins", coins - item.cost).apply()

        val msg = when (item.id) {
            "offline_boost" -> {
                p.edit().putString("offline_boost_week", wKey).apply()
                "Activated +1h Offline Study Quota for this week!"
            }
            "game_pass" -> {
                p.edit().putString("game_pass_week", wKey).apply()
                "Activated +1h Legal Game Quota (Now 10h this week)!"
            }
            "streak_shield" -> {
                p.edit().putInt("streak_shields", 1).apply()
                "Streak Shield stored! Will auto-protect your streak once."
            }
            "mercy_scroll" -> {
                if (p.getBoolean("penalty_active", false)) {
                    p.edit()
                        .putBoolean("penalty_active", false)
                        .putInt("penalty_remaining_min", 0)
                        .putString("mercy_scroll_month", mKey)
                        .apply()
                    "Penalty Mercy Scroll activated! Penalty Zone cleared."
                } else {
                    p.edit()
                        .putInt("mercy_scrolls", 1)
                        .putString("mercy_scroll_month", mKey)
                        .apply()
                    "Mercy Scroll stored in bag (Owned: 1)! Tap again if Penalty activates."
                }
            }
            "title_monarch" -> {
                owned.add(item.id)
                p.edit()
                    .putStringSet("owned_cosmetics", owned)
                    .putString("equipped_title", "Board Monarch")
                    .apply()
                "Unlocked & Equipped [Board Monarch] title!"
            }
            else -> {
                owned.add(item.id)
                p.edit()
                    .putStringSet("owned_cosmetics", owned)
                    .putString("equipped_skin", item.id)
                    .apply()
                "Unlocked & Equipped ${item.name}!"
            }
        }

        playSystemSound(ctx, SoundKind.RANK_UP)
        backupToFirebaseQuietly(ctx)
        notifyStateChanged(ctx)
        return true to msg
    }

    fun resetToDefaultSkin(ctx: Context) {
        prefs(ctx).edit().putString("equipped_skin", "skin_blue").apply()
        playSystemSound(ctx, SoundKind.OPEN)
        notifyStateChanged(ctx)
    }

    // ================= GAMES & SOCIAL MEDIA USAGE TRACKER =================

    fun getWeeklyGameLimitMinutes(ctx: Context): Int {
        val p = prefs(ctx)
        val bonus = if (p.getString("game_pass_week", "") == weekKey()) 60 else 0
        return BASE_WEEKLY_GAME_LIMIT_MIN + bonus
    }

    fun getIgnoredGamePackages(ctx: Context): Set<String> {
        return prefs(ctx).getStringSet("ignored_game_pkgs", emptySet()) ?: emptySet()
    }

    fun canEditIgnoredGamesNow(ctx: Context): Boolean {
        val p = prefs(ctx)
        val firstInit = p.getLong("first_init_ms", System.currentTimeMillis())
        val withinFirst24h = (System.currentTimeMillis() - firstInit) < 24L * 3_600_000L
        val isMonday = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.MONDAY
        return withinFirst24h || isMonday
    }

    fun saveIgnoredGamePackages(ctx: Context, pkgs: Set<String>): Pair<Boolean, String> {
        if (!canEditIgnoredGamesNow(ctx)) {
            return false to "Anti-Cheat Lock: Ignored Games can only be changed on Mondays!"
        }
        prefs(ctx).edit().putStringSet("ignored_game_pkgs", pkgs).apply()
        notifyStateChanged(ctx)
        return true to "Updated! ${pkgs.size} game(s) excluded from your weekly 9h tracker."
    }

    fun getInstalledGamesList(ctx: Context): List<Pair<String, String>> {
        val pm = ctx.packageManager
        val out = mutableListOf<Pair<String, String>>()
        try {
            val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            for (ai in apps) {
                if (ai.packageName == ctx.packageName) continue
                val isCatGame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ai.category == ApplicationInfo.CATEGORY_GAME
                } else false
                val isKnown = KNOWN_GAME_HINTS.any { ai.packageName.startsWith(it, ignoreCase = true) }
                if (isCatGame || isKnown) {
                    val lbl = try { pm.getApplicationLabel(ai).toString() } catch (_: Throwable) { ai.packageName }
                    out.add(ai.packageName to lbl)
                }
            }
        } catch (_: Throwable) {
        }
        // Merge games detected in recent usage events (covers Android 11+ package visibility)
        try {
            val existingPkgs = out.map { it.first }.toMutableSet()
            val now = System.currentTimeMillis()
            val recentMap = queryForegroundMsMap(ctx, now - 7L * 86_400_000L, now)
            for (pkg in recentMap.keys) {
                if (existingPkgs.contains(pkg)) continue
                if (KNOWN_GAME_HINTS.any { pkg.startsWith(it, ignoreCase = true) }) {
                    existingPkgs.add(pkg)
                    out.add(pkg to resolveAppLabel(ctx, pkg))
                }
            }
        } catch (_: Throwable) {
        }
        return out.sortedBy { it.second.lowercase(Locale.ENGLISH) }
    }

    private fun queryForegroundMsMap(ctx: Context, startMs: Long, endMs: Long): Map<String, Long> {
        val out = HashMap<String, Long>()
        try {
            val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return out
            val events = usm.queryEvents(startMs, endMs) ?: return out
            val ev = UsageEvents.Event()
            val activeStarts = HashMap<String, Long>()
            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                val pkg = ev.packageName ?: continue
                when (ev.eventType) {
                    UsageEvents.Event.MOVE_TO_FOREGROUND,
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        activeStarts[pkg] = ev.timeStamp
                    }
                    UsageEvents.Event.MOVE_TO_BACKGROUND,
                    UsageEvents.Event.ACTIVITY_PAUSED -> {
                        val st = activeStarts.remove(pkg)
                        if (st != null && ev.timeStamp > st) {
                            val d = (ev.timeStamp - st).coerceAtMost(4L * 3_600_000L)
                            out[pkg] = (out[pkg] ?: 0L) + d
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }
        return out
    }

    private fun isTrackedSocialPackage(pkg: String): Boolean {
        if (!SOCIAL_PACKAGES.contains(pkg)) return false
        // Developer/Admin excludes Facebook automatically; all other users track Facebook too!
        if (isDeveloperAccount() && FACEBOOK_PACKAGES.contains(pkg)) return false
        return true
    }

    private fun isTrackedGamePackage(pkg: String, installedGamePkgs: Set<String>, ignored: Set<String>): Boolean {
        // Developer/Admin: strictly track ONLY BGMI (Free Fire & brother's other games auto-excluded!)
        if (isDeveloperAccount()) {
            return BGMI_ONLY_PACKAGES.contains(pkg)
        }
        // All other users: track BGMI, Free Fire, Free Fire MAX & all installed games (minus Ignored list)
        if (ignored.contains(pkg)) return false
        return installedGamePkgs.contains(pkg) || KNOWN_GAME_HINTS.any { pkg.startsWith(it, true) }
    }

    private fun detectRecentDistractionInWindow(ctx: Context, startMs: Long, endMs: Long): String? {
        val ignored = getIgnoredGamePackages(ctx)
        val installedGames = getInstalledGamesList(ctx).map { it.first }.toSet()
        val usage = queryForegroundMsMap(ctx, startMs, endMs)
        for ((pkg, ms) in usage) {
            if (ms < 20_000L) continue
            if (SAFE_DUNGEON_PACKAGES.contains(pkg)) continue
            val isSocial = isTrackedSocialPackage(pkg)
            val isTrackedGame = isTrackedGamePackage(pkg, installedGames, ignored)
            if (isSocial || isTrackedGame) {
                return resolveAppLabel(ctx, pkg)
            }
        }
        return null
    }

    fun queryTodaySocialBreakdown(ctx: Context): List<AppUsageEntry> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val map = queryForegroundMsMap(ctx, cal.timeInMillis, System.currentTimeMillis())
        val list = mutableListOf<AppUsageEntry>()
        for ((pkg, ms) in map) {
            if (isTrackedSocialPackage(pkg) && ms >= 30_000L) {
                list.add(AppUsageEntry(pkg, resolveAppLabel(ctx, pkg), (ms / 60_000L).toInt().coerceAtLeast(1)))
            }
        }
        return list.sortedByDescending { it.minutes }
    }

    fun queryTodaySocialMinutes(ctx: Context): Int = queryTodaySocialBreakdown(ctx).sumOf { it.minutes }

    fun queryWeeklyGameBreakdown(ctx: Context): List<AppUsageEntry> {
        val cal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val startMs = if (cal.timeInMillis > System.currentTimeMillis()) {
            cal.timeInMillis - 7L * 86_400_000L
        } else cal.timeInMillis

        val ignored = getIgnoredGamePackages(ctx)
        val installedGames = getInstalledGamesList(ctx).map { it.first }.toSet()
        val map = queryForegroundMsMap(ctx, startMs, System.currentTimeMillis())
        val out = mutableListOf<AppUsageEntry>()
        for ((pkg, ms) in map) {
            if (isTrackedGamePackage(pkg, installedGames, ignored) && ms >= 30_000L) {
                out.add(AppUsageEntry(pkg, resolveAppLabel(ctx, pkg), (ms / 60_000L).toInt().coerceAtLeast(1)))
            }
        }
        return out.sortedByDescending { it.minutes }
    }

    fun queryWeeklyGameMinutes(ctx: Context): Int = queryWeeklyGameBreakdown(ctx).sumOf { it.minutes }

    // ================= SNAPSHOT & FIREBASE CLOUD BACKUP =================

    fun getSnapshot(ctx: Context): SystemSnapshot {
        ensureDayAndWeekRollover(ctx)
        val p = prefs(ctx)
        val holiday = isHolidayToday(ctx)
        val totalXp = p.getInt("total_xp", 0)
        val rank = getRankForXp(totalXp)
        val (weekTargetMin, weekOfflineQuota) = computeWeeklyTargets(ctx)
        val appMin = p.getInt("today_app_study_min", 0)
        val dunMin = p.getInt("today_dungeon_min", 0)
        val offMin = p.getInt("today_offline_min", 0)
        val targetMin = if (holiday) 360 else 240
        val passMin = if (holiday) 252 else 192
        val passPct = if (holiday) 70 else 80
        val equippedTitle = p.getString("equipped_title", "")?.takeIf { it.isNotBlank() } ?: rank.title

        val user = NovaCloudHub.getCurrentUser()
        val playerName = WidgetRefreshHelper.getCustomDisplayName(ctx).ifBlank {
            user?.displayName ?: PrefsManager(ctx).devName.ifBlank { "Player" }
        }
        val daysToBoard = try { PrefsManager(ctx).getDaysUntilExam() } catch (_: Throwable) { 52 }

        return SystemSnapshot(
            playerName = playerName,
            totalXp = totalXp,
            weeklyXpEarned = p.getInt("weekly_xp_earned", 0),
            coins = p.getInt("coins", 0),
            streakDays = p.getInt("streak_days", 0),
            streakShields = p.getInt("streak_shields", 0),
            mercyScrolls = p.getInt("mercy_scrolls", 0),
            isDeveloperMode = isDeveloperAccount(),
            statInt = p.getInt("stat_int", 10),
            statFoc = p.getInt("stat_foc", 10),
            statDis = p.getInt("stat_dis", 10),
            statCon = p.getInt("stat_con", 10),
            rank = rank,
            equippedTitle = equippedTitle,
            equippedSkin = getEquippedSkin(ctx),
            isHolidayToday = holiday,
            isSundayAuto = isTodaySunday(),
            wakeTargetLabel = if (holiday) "7:00 AM" else "5:30 AM",
            wakeDoneToday = p.getBoolean("today_wake_done", false),
            earlyBirdEligible = isEarlyBirdWindowNow(ctx),
            todayAppStudyMin = appMin,
            todayDungeonMin = dunMin,
            todayOfflineMin = offMin,
            todayTotalStudyMin = appMin + dunMin + offMin,
            todayTargetStudyMin = targetMin,
            todayPassStudyMin = passMin,
            todayPassPctReq = passPct,
            today100RewardClaimed = p.getBoolean("today_100_claimed", false),
            weeklyOfflineUsedMin = p.getInt("weekly_offline_used_min", 0),
            weeklyOfflineQuotaMin = weekOfflineQuota,
            weeklyTargetTotalMin = weekTargetMin,
            todaySocialMin = p.getInt("today_social_cached_min", 0),
            todaySocialLimitMin = if (holiday) 180 else 90,
            weeklyGameMin = p.getInt("weekly_game_cached_min", 0),
            weeklyGameLimitMin = getWeeklyGameLimitMinutes(ctx),
            bossRaidDoneThisWeek = p.getBoolean("weekly_boss_done", false),
            penaltyActive = p.getBoolean("penalty_active", false),
            penaltyRemainingMin = p.getInt("penalty_remaining_min", 0),
            dungeon = getDungeonState(ctx),
            soundEnabled = isSoundEnabled(ctx),
            ignoredGamesCount = getIgnoredGamePackages(ctx).size,
            canEditIgnoredGamesNow = canEditIgnoredGamesNow(ctx),
            daysToBoard = daysToBoard
        )
    }

    fun formatMinShort(mins: Int): String {
        val m = mins.coerceAtLeast(0)
        val h = m / 60
        val rem = m % 60
        return if (h > 0) "${h}h ${rem}m" else "${rem}m"
    }

    fun backupToFirebaseQuietly(ctx: Context) {
        val uid = NovaCloudHub.getCurrentUser()?.uid ?: return
        ioExecutor.execute {
            try {
                val p = prefs(ctx)
                val map = hashMapOf<String, Any>(
                    "totalXp" to p.getInt("total_xp", 0),
                    "coins" to p.getInt("coins", 0),
                    "streakDays" to p.getInt("streak_days", 0),
                    "streakShields" to p.getInt("streak_shields", 0),
                    "statInt" to p.getInt("stat_int", 10),
                    "statFoc" to p.getInt("stat_foc", 10),
                    "statDis" to p.getInt("stat_dis", 10),
                    "statCon" to p.getInt("stat_con", 10),
                    "equippedSkin" to (p.getString("equipped_skin", "skin_blue") ?: "skin_blue"),
                    "equippedTitle" to (p.getString("equipped_title", "") ?: ""),
                    "updatedAtMs" to System.currentTimeMillis()
                )
                FirebaseDatabase.getInstance().getReference("system_profiles").child(uid).updateChildren(map)
            } catch (_: Throwable) {
            }
        }
    }

    fun restoreFromFirebaseIfEmpty(ctx: Context) {
        val uid = NovaCloudHub.getCurrentUser()?.uid ?: return
        val p = prefs(ctx)
        if (p.getInt("total_xp", 0) > 0 || p.getInt("coins", 0) > 0) return
        try {
            FirebaseDatabase.getInstance().getReference("system_profiles").child(uid).get()
                .addOnSuccessListener { snap ->
                    if (!snap.exists()) return@addOnSuccessListener
                    val xp = (snap.child("totalXp").getValue(Long::class.java) ?: 0L).toInt()
                    val coins = (snap.child("coins").getValue(Long::class.java) ?: 0L).toInt()
                    if (xp > 0 || coins > 0) {
                        p.edit()
                            .putInt("total_xp", xp)
                            .putInt("coins", coins)
                            .putInt("streak_days", (snap.child("streakDays").getValue(Long::class.java) ?: 0L).toInt())
                            .putInt("streak_shields", (snap.child("streakShields").getValue(Long::class.java) ?: 0L).toInt())
                            .putInt("stat_int", (snap.child("statInt").getValue(Long::class.java) ?: 10L).toInt())
                            .putInt("stat_foc", (snap.child("statFoc").getValue(Long::class.java) ?: 10L).toInt())
                            .putInt("stat_dis", (snap.child("statDis").getValue(Long::class.java) ?: 10L).toInt())
                            .putInt("stat_con", (snap.child("statCon").getValue(Long::class.java) ?: 10L).toInt())
                            .putString("equipped_skin", snap.child("equippedSkin").getValue(String::class.java) ?: "skin_blue")
                            .putString("equipped_title", snap.child("equippedTitle").getValue(String::class.java) ?: "")
                            .apply()
                        notifyStateChanged(ctx)
                    }
                }
        } catch (_: Throwable) {
        }
    }

    fun postMorningWakeNotification(ctx: Context) {
        val appCtx = ctx.applicationContext
        if (prefs(appCtx).getBoolean("today_wake_done", false)) return
        val holiday = isHolidayToday(appCtx)
        val targetStr = if (holiday) "7:00 AM (Holiday)" else "5:30 AM (School Day)"
        try {
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        WAKE_CHANNEL_ID,
                        "THE SYSTEM Wake-Up Quests",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        enableVibration(true)
                        enableLights(true)
                        lightColor = Color.parseColor("#00E5FF")
                    }
                )
            }
            val openPi = PendingIntent.getActivity(
                appCtx,
                8819,
                Intent(appCtx, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(WidgetRefreshHelper.EXTRA_WIDGET_ACTION, ACTION_OPEN_SYSTEM)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val n = NotificationCompat.Builder(appCtx, WAKE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_clock)
                .setColor(Color.parseColor("#00E5FF"))
                .setContentTitle("[SYSTEM] WAKE-UP QUEST ACTIVE ($targetStr)")
                .setContentText("Tap now & solve 2 quick checks to claim +15 XP & protect your Discipline!")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(openPi)
                .build()
            nm.notify(8819, n)
        } catch (_: Throwable) {
        }
    }

    // ================= 4x2 FLAGSHIP SOLO LEVELING WINTER FROST WIDGET RENDERER =================

    private fun drawCrystalSnowflake(c: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        for (i in 0 until 6) {
            val ang = (PI / 3.0) * i
            val ex = cx + (radius * kotlin.math.cos(ang)).toFloat()
            val ey = cy + (radius * sin(ang)).toFloat()
            c.drawLine(cx, cy, ex, ey, paint)
            val midX = cx + (radius * 0.60f * kotlin.math.cos(ang)).toFloat()
            val midY = cy + (radius * 0.60f * sin(ang)).toFloat()
            val brLen = radius * 0.34f
            for (side in intArrayOf(-1, 1)) {
                val bAng = ang + side * (PI / 4.2)
                c.drawLine(
                    midX, midY,
                    midX + (brLen * kotlin.math.cos(bAng)).toFloat(),
                    midY + (brLen * sin(bAng)).toFloat(),
                    paint
                )
            }
        }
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

    fun renderSystemWidgetBitmap(ctx: Context): Bitmap {
        val snap = getSnapshot(ctx)
        val w = 880
        val h = 440
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val accentHex = if (snap.penaltyActive) "#EF4444" else snap.equippedSkin.primaryHex
        val secHex = if (snap.penaltyActive) "#FB7185" else snap.equippedSkin.secondaryHex
        val bgTopHex = if (snap.penaltyActive) "#2B0814" else snap.equippedSkin.bgTopHex
        val bgBotHex = if (snap.penaltyActive) "#0C0207" else snap.equippedSkin.bgBotHex
        val accent = Color.parseColor(accentHex)
        val sec = Color.parseColor(secHex)
        val gold = Color.parseColor("#FDE047")

        val outerRect = RectF(10f, 10f, w - 10f, h - 10f)
        val cardPath = buildChamferPath(outerRect, 30f)

        // 1. Deep Obsidian + Midnight Frost Backdrop
        c.drawPath(cardPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(Color.parseColor(bgTopHex), Color.parseColor("#040D1E"), Color.parseColor(bgBotHex)),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        })

        c.save()
        c.clipPath(cardPath)

        // 2. Dual Hologram Aurora Glows (Left Rank Aura + Top-Right Frost Glow)
        c.drawCircle(130f, 155f, 195f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                130f, 155f, 195f,
                Color.argb(92, Color.red(accent), Color.green(accent), Color.blue(accent)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        })
        c.drawCircle(w - 110f, 55f, 250f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w - 110f, 55f, 250f,
                Color.argb(66, 186, 230, 253),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        })

        // 3. Winter Frost Top Ice Rim + Crisp 6-Point Crystalline Snowflakes
        c.drawRect(RectF(10f, 10f, w - 10f, 64f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 10f, 0f, 64f,
                Color.argb(58, 224, 242, 254),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        })
        val crystalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.0f
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(115, 224, 242, 254)
        }
        drawCrystalSnowflake(c, 810f, 54f, 18f, crystalPaint)
        drawCrystalSnowflake(c, 642f, 44f, 12f, crystalPaint)
        drawCrystalSnowflake(c, 224f, 42f, 10f, crystalPaint)
        drawCrystalSnowflake(c, 774f, 255f, 14f, crystalPaint)

        val dotSnow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(130, 224, 242, 254) }
        val microFlakes = arrayOf(
            floatArrayOf(92f, 42f, 3.0f), floatArrayOf(342f, 34f, 2.5f), floatArrayOf(498f, 48f, 2.8f),
            floatArrayOf(712f, 88f, 2.4f), floatArrayOf(835f, 122f, 3.2f), floatArrayOf(560f, 126f, 2.2f),
            floatArrayOf(70f, 272f, 2.5f), floatArrayOf(612f, 286f, 2.3f)
        )
        for (f in microFlakes) c.drawCircle(f[0], f[1], f[2], dotSnow)

        // Subtle Cyber Scanlines + Vertical Grid Accents
        val scanPaint = Paint().apply { color = Color.argb(16, 125, 211, 252); strokeWidth = 1.4f }
        var sy = 24f
        while (sy < h - 18f) {
            c.drawLine(16f, sy, w - 16f, sy, scanPaint)
            sy += 13f
        }
        c.restore()

        // 4. Double Chamfered Hologram Frame + Luminous Corner Tech Brackets
        c.drawPath(cardPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.2f
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), accent, sec, Shader.TileMode.CLAMP)
        })
        val innerPath = buildChamferPath(RectF(21f, 21f, w - 21f, h - 21f), 24f)
        c.drawPath(innerPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent))
        })

        // Glowing top & bottom center energy bars on border
        val barGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E0F2FE")
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }
        c.drawLine(w / 2f - 68f, 11f, w / 2f + 68f, 11f, barGlow)
        c.drawLine(w / 2f - 54f, h - 11f, w / 2f + 54f, h - 11f, barGlow)

        // 5. Left 3D-Layered Rank Crest + Circular XP Arc Ring
        val rx = 122f
        val ry = 152f
        val xpSpan = (snap.rank.nextXp - snap.rank.minXp).coerceAtLeast(1)
        val xpFrac = ((snap.totalXp - snap.rank.minXp).toFloat() / xpSpan.toFloat()).coerceIn(0f, 1f)

        // Outer XP Ring Track + Active Arc
        val ringRect = RectF(rx - 82f, ry - 82f, rx + 82f, ry + 82f)
        c.drawArc(ringRect, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7f
            color = Color.argb(55, 148, 163, 184)
        })
        c.drawArc(ringRect, -90f, (360f * xpFrac).coerceAtLeast(14f), false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7f
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(ringRect.left, ringRect.top, ringRect.right, ringRect.bottom, accent, gold, Shader.TileMode.CLAMP)
        })

        // Inner Glowing Hexagon Emblem
        val rr = 64f
        val hexPath = Path()
        for (i in 0..5) {
            val ang = (PI / 3.0) * i - (PI / 2.0)
            val px = rx + (rr * kotlin.math.cos(ang)).toFloat()
            val py = ry + (rr * sin(ang)).toFloat()
            if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
        }
        hexPath.close()
        c.drawPath(hexPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(rx, ry - rr, rx, ry + rr, Color.argb(120, Color.red(accent), Color.green(accent), Color.blue(accent)), Color.parseColor("#CC051329"), Shader.TileMode.CLAMP)
        })
        c.drawPath(hexPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.8f
            color = Color.parseColor("#E0F2FE")
        })
        c.drawText(snap.rank.code, rx, ry + 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 72f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(14f, 0f, 0f, accent)
        })
        c.drawText("RANK", rx, ry + 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            textSize = 15f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.16f
        })

        // 6. Top HUD Header Row: [THE SYSTEM] + Board Days Pill + Golden Coins Pill
        val headerTag = if (snap.penaltyActive) "[ ! PENALTY ZONE ]" else "[ THE SYSTEM ]"
        c.drawText(headerTag, 230f, 64f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 21f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.10f
        })

        // Board Days Pill
        val daysPill = RectF(500f, 38f, 668f, 74f)
        c.drawRoundRect(daysPill, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(55, 56, 189, 248)
        })
        c.drawRoundRect(daysPill, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.8f; color = accent
        })
        c.drawText("${snap.daysToBoard}D TO BOARD", daysPill.centerX(), daysPill.centerY() + 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E0F2FE")
            textSize = 16.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        })

        // Golden Coins Pill
        val coinPill = RectF(682f, 38f, w - 38f, 74f)
        c.drawRoundRect(coinPill, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#44F59E0B")
        })
        c.drawRoundRect(coinPill, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f; color = gold
        })
        // Mini golden coin circle
        c.drawCircle(coinPill.left + 22f, coinPill.centerY(), 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold })
        c.drawText("C", coinPill.left + 22f, coinPill.centerY() + 5.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#78350F"); textSize = 14f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
        })
        c.drawText("${snap.coins} C", coinPill.centerX() + 12f, coinPill.centerY() + 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold; textSize = 18f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
        })

        // Player Name + Equipped Title
        c.drawText(snap.playerName, 230f, 114f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 33f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        c.drawText("${snap.equippedTitle}  •  STREAK ${snap.streakDays}d", 230f, 146f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7DD3FC")
            textSize = 19.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        })

        // XP Line + Bar
        c.drawText("XP  ${snap.totalXp} / ${snap.rank.nextXp}   (WEEK ${snap.weeklyXpEarned}/780)", 230f, 182f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 17.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        })
        val xpBarL = 230f
        val xpBarR = w - 40f
        val xpBarY = 196f
        c.drawRoundRect(RectF(xpBarL, xpBarY, xpBarR, xpBarY + 13f), 6.5f, 6.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(65, 148, 163, 184)
        })
        c.drawRoundRect(RectF(xpBarL, xpBarY, xpBarL + (xpBarR - xpBarL) * xpFrac.coerceAtLeast(0.03f), xpBarY + 13f), 6.5f, 6.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(xpBarL, xpBarY, xpBarR, xpBarY, accent, gold, Shader.TileMode.CLAMP)
        })

        // 7. Divider + Study Progress Bar
        val studyPct = ((snap.todayTotalStudyMin * 100) / snap.todayTargetStudyMin.coerceAtLeast(1)).coerceIn(0, 100)
        val modeTxt = if (snap.isHolidayToday) "HOLIDAY 6H" else "SCHOOL 4H"
        c.drawText(
            "STUDY ($modeTxt): ${formatMinShort(snap.todayTotalStudyMin)} / ${formatMinShort(snap.todayTargetStudyMin)}",
            44f, 266f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E0F2FE")
                textSize = 21f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
        )
        c.drawText(
            "$studyPct%",
            w - 42f, 266f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#34D399")
                textSize = 22f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
        )

        val stY = 280f
        c.drawRoundRect(RectF(44f, stY, w - 40f, stY + 16f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(60, 148, 163, 184)
        })
        val stFillR = 44f + (w - 84f) * (studyPct / 100f).coerceAtLeast(0.025f)
        c.drawRoundRect(RectF(44f, stY, stFillR, stY + 16f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(44f, stY, w - 40f, stY, Color.parseColor("#38BDF8"), Color.parseColor("#34D399"), Shader.TileMode.CLAMP)
        })

        // 8. Bottom Left: 4 Neon Attribute Pills + Limits Line
        val statItems = listOf(
            Triple("INT", snap.statInt, "#38BDF8"),
            Triple("FOC", snap.statFoc, "#C084FC"),
            Triple("DIS", snap.statDis, "#FDE047"),
            Triple("CON", snap.statCon, "#34D399")
        )
        var sx = 44f
        for ((lbl, v, colHex) in statItems) {
            val pill = RectF(sx, 318f, sx + 122f, 360f)
            val colInt = Color.parseColor(colHex)
            c.drawRoundRect(pill, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#AA06142A") })
            c.drawRoundRect(pill, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.6f; color = Color.argb(120, Color.red(colInt), Color.green(colInt), Color.blue(colInt))
            })
            c.drawText("$lbl $v", pill.centerX(), pill.centerY() + 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colInt; textSize = 18.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            })
            sx += 132f
        }

        val gameTag = if (snap.isDeveloperMode) "BGMI" else "GAME"
        val limitsLine = "$gameTag: ${formatMinShort(snap.weeklyGameMin)}/${snap.weeklyGameLimitMin / 60}h  •  SOCIAL: ${formatMinShort(snap.todaySocialMin)}/${formatMinShort(snap.todaySocialLimitMin)}"
        c.drawText(limitsLine, 44f, 396f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 18f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        })

        // 9. Bottom-Right: Chamfered High-Impact ENTER DUNGEON CTA Button
        val btnRect = RectF(w - 278f, 322f, w - 38f, 398f)
        val btnPath = buildChamferPath(btnRect, 16f)
        c.drawPath(btnPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                btnRect.left, btnRect.top, btnRect.right, btnRect.bottom,
                if (snap.dungeon.active) intArrayOf(Color.parseColor("#34D399"), Color.parseColor("#047857"))
                else intArrayOf(accent, Color.parseColor("#1D4ED8")),
                null,
                Shader.TileMode.CLAMP
            )
        })
        c.drawPath(btnPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            color = Color.parseColor("#E0F2FE")
        })
        val btnLabel = if (snap.dungeon.active) "DUNGEON LIVE" else "ENTER DUNGEON"
        c.drawText(btnLabel, btnRect.centerX(), btnRect.centerY() + 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 21f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(8f, 0f, 2f, Color.parseColor("#99000000"))
        })

        return bmp
    }
}

class SystemAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: ""
        when (action) {
            NovaSystemEngine.ACTION_SYSTEM_WAKE_ALARM -> {
                NovaSystemEngine.postMorningWakeNotification(context)
                NovaSystemEngine.scheduleMorningWakeAlarm(context)
            }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                NovaSystemEngine.scheduleMorningWakeAlarm(context)
                SystemStatusWidgetProvider.updateAll(context)
            }
            NovaSystemEngine.ACTION_SYSTEM_REFRESH_WIDGET -> {
                SystemStatusWidgetProvider.updateAll(context)
            }
        }
    }
}

class SystemStatusWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateOne(context, appWidgetManager, id)
        }
    }

    companion object {
        fun updateAll(context: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, SystemStatusWidgetProvider::class.java))
                for (id in ids) {
                    updateOne(context, mgr, id)
                }
            } catch (_: Throwable) {
            }
        }

        private fun updateOne(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            try {
                val rv = RemoteViews(context.packageName, R.layout.widget_system_status)
                val bmp = NovaSystemEngine.renderSystemWidgetBitmap(context)
                rv.setImageViewBitmap(R.id.ivSystemWidgetArt, bmp)

                val openSystemPi = PendingIntent.getActivity(
                    context,
                    9101 + widgetId,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra(WidgetRefreshHelper.EXTRA_WIDGET_ACTION, NovaSystemEngine.ACTION_OPEN_SYSTEM)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val openDungeonPi = PendingIntent.getActivity(
                    context,
                    9201 + widgetId,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra(WidgetRefreshHelper.EXTRA_WIDGET_ACTION, NovaSystemEngine.ACTION_OPEN_DUNGEON)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                rv.setOnClickPendingIntent(R.id.btnWidgetSystemRoot, openSystemPi)
                rv.setOnClickPendingIntent(R.id.btnWidgetOpenSystem, openSystemPi)
                rv.setOnClickPendingIntent(R.id.btnWidgetEnterDungeon, openDungeonPi)

                mgr.updateAppWidget(widgetId, rv)
            } catch (_: Throwable) {
            }
        }
    }
}
