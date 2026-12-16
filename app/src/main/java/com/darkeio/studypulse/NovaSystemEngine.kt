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
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * NovaSystemEngine v2.0 — THE SYSTEM: BOARD ASCENSION (Solo Leveling Edition)
 *
 * Upgraded Features:
 * - Strict Wake-Up Window: ONLY active between 3:50 AM and 7:00 AM (locked rest of day!)
 * - Daily Quiz Quest: Multi-file JSON Quiz on getnovapulse.vercel.app/quiz.html + Firebase & Deep-Link live sync
 * - Extra Snowy + Snow White Frost Pack: 30 Coins in Shop (Auto-Unlocked FREE for Developer/Admin account!)
 * - 5 Rarity Tiers (Common Grey, Rare Blue, Epic Yellow, Legendary Red, Mythic Yellow+Red Gradient)
 * - Dedicated Titles & Achievements System with 24h Unlock Buffs + Permanent Low Buffs (>60C Paid & Ultra-Rare Free)
 * - Grand Mythic Reward: Ascended Monarch (S-Rank + 85%+ Board / Mastery)
 * - Polished 4x2 Solo Leveling [SYSTEM] Widget: Exact centered Rank Hexagon, zero snowflake overlap, crisp spacing
 */
object NovaSystemEngine {

    const val ACTION_OPEN_SYSTEM = "com.darkeio.studypulse.ACTION_OPEN_SYSTEM"
    const val ACTION_OPEN_DUNGEON = "com.darkeio.studypulse.ACTION_OPEN_DUNGEON"
    const val ACTION_SYSTEM_WAKE_ALARM = "com.darkeio.studypulse.ACTION_SYSTEM_WAKE_ALARM"
    const val ACTION_SYSTEM_REFRESH_WIDGET = "com.darkeio.studypulse.ACTION_SYSTEM_REFRESH_WIDGET"

    private const val PREFS_NAME = "novapulse_solo_system_v1"
    private const val WAKE_CHANNEL_ID = "novapulse_system_wake_v1"
    const val WEEKLY_XP_CAP = 1850
    private const val DUNGEON_XP_PER_HOUR = 15
    private const val BASE_DUNGEON_MAX_XP_PER_DAY = 45
    private const val DUNGEON_COINS_PER_HOUR = 3
    private const val DUNGEON_MAX_COINS_PER_DAY = 9
    private const val DAILY_PRACTICE_QUIZ_XP_CAP = 30
    private const val DAILY_QUIZ_COIN_CAP = 10
    private const val WEEKLY_QUIZ_COIN_CAP = 60
    private const val BASE_WEEKLY_GAME_LIMIT_MIN = 540 // 9 hours
    private const val AWAKE_CHECK_INTERVAL_MS = 40L * 60L * 1000L
    private const val AWAKE_CHECK_WINDOW_MS = 2L * 60L * 1000L
    private const val MAX_PERM_XP_BUFF_PCT = 15
    private const val WAKE_OPEN_MIN_OF_DAY = 3 * 60 + 50 // 3:50 AM
    private const val WAKE_CLOSE_MIN_OF_DAY = 7 * 60     // 7:00 AM

    enum class SoundKind { OPEN, NOTIFY, CLEAR, RANK_UP, WARNING }

    enum class RarityTier(
        val label: String,
        val primaryHex: String,
        val secondaryHex: String
    ) {
        COMMON("COMMON", "#94A3B8", "#64748B"),
        RARE("RARE", "#38BDF8", "#0284C7"),
        EPIC("EPIC", "#FDE047", "#F59E0B"),
        LEGENDARY("LEGENDARY", "#EF4444", "#B91C1C"),
        MYTHIC("MYTHIC", "#FDE047", "#EF4444")
    }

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
        val isCosmetic: Boolean = false,
        val rarity: RarityTier = RarityTier.RARE
    )

    data class TitleAchievementDef(
        val id: String,
        val name: String,
        val rarity: RarityTier,
        val iconKind: String,
        val unlockHint: String,
        val isPaid: Boolean,
        val costCoins: Int,
        val tempBuffPct: Int,
        val permXpBonusPct: Int,
        val permExtraNote: String
    )

    data class TitleProgress(
        val def: TitleAchievementDef,
        val owned: Boolean,
        val equipped: Boolean,
        val currentVal: Int,
        val targetVal: Int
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
        val dungeonXpToday: Int,
        val dungeonMaxXpToday: Int
    )

    data class DailyQuizQuestSpec(
        val questId: String,
        val mode: String, // "daily_mix", "special", "speed_blitz", "accuracy"
        val badgeLabel: String,
        val title: String,
        val targetSubjectId: String, // "ALL" or "physics", "chemistry", "maths", "english"
        val targetSubjectName: String,
        val questionCount: Int,
        val minPassPct: Int,
        val secsPerQ: Int,
        val xpReward: Int,
        val coinBonus80: Int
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
        val equippedTitleId: String,
        val equippedTitle: String,
        val equippedTitleRarity: RarityTier,
        val equippedTitleIcon: String,
        val equippedSkin: HologramSkin,
        val isHolidayToday: Boolean,
        val isSundayAuto: Boolean,
        val wakeTargetLabel: String,
        val wakeDoneToday: Boolean,
        val wakeWindowOpenNow: Boolean,
        val wakeWindowHint: String,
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
        val daysToBoard: Int,
        // v2.0 New Fields: Daily Random Quiz Quest, UID Tracking, Buffs, Winter Snow Pack, Achievements
        val dailyQuizQuest: DailyQuizQuestSpec,
        val linkedUidShort: String,
        val todayQuizDone: Boolean,
        val todayQuizScore: Int,
        val todayQuizTotal: Int,
        val todayQuizSubject: String,
        val totalQuiz80Passes: Int,
        val totalQuiz85Mastery: Int,
        val snowPackOwned: Boolean,
        val extraSnowyActive: Boolean,
        val snowWhiteThemeActive: Boolean,
        val permXpBuffPct: Int,
        val tempBuffPct: Int,
        val tempBuffRemainingMs: Long,
        val tempBuffLabel: String,
        val ownedTitlesCount: Int,
        val totalTitlesCount: Int,
        val equippedNameGlowId: String,
        val equippedPfpAnimId: String,
        val weeklyTop1Active: Boolean,
        val weeklyTop1RemainingMs: Long,
        val activeWidgetEffectId: String,
        val customEffectPhotoUri: String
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

    data class RegisteredUserSummary(
        val uid: String,
        val name: String,
        val rankCode: String,
        val totalXp: Int,
        val coins: Int
    )

    data class LeaderboardEntry(
        val uid: String,
        val name: String,
        val rankCode: String,
        val weeklyXp: Int,
        val totalXp: Int,
        val streakDays: Int,
        val nameGlowId: String,
        val pfpAnimId: String,
        val isBot: Boolean,
        val isHidden: Boolean,
        val isCurrentUser: Boolean,
        val isWeeklyTop1: Boolean
    )

    private val RANKS = listOf(
        RankInfo("E", "E-RANK", "Awakened Student", 0, 1000, "#38BDF8", "#0EA5E9"),
        RankInfo("D", "D-RANK", "Consistent Learner", 1000, 2500, "#22D3EE", "#06B6D4"),
        RankInfo("C", "C-RANK", "Deep Focus Hunter", 2500, 4500, "#34D399", "#10B981"),
        RankInfo("B", "B-RANK", "Board Challenger", 4500, 7000, "#818CF8", "#6366F1"),
        RankInfo("A", "A-RANK", "Topper Contender", 7000, 10000, "#F59E0B", "#D97706"),
        RankInfo("S", "S-RANK", "Shadow Monarch", 10000, 14000, "#FDE047", "#F59E0B")
    )

    val SKINS = listOf(
        HologramSkin("skin_blue", "System Blue", "#00E5FF", "#38BDF8", "#071832", "#030A18"),
        HologramSkin("skin_shadow", "Shadow Violet", "#C084FC", "#818CF8", "#170C30", "#070414"),
        HologramSkin("skin_ice", "Ice Monarch", "#BAE6FD", "#7DD3FC", "#082038", "#030D1B"),
        HologramSkin("skin_redgate", "Red Gate", "#FB7185", "#F97316", "#2A0B18", "#0D040A")
    )

    val TITLES = listOf(
        TitleAchievementDef(
            id = "title_early_riser",
            name = "Early Riser",
            rarity = RarityTier.COMMON,
            iconKind = "sunrise",
            unlockHint = "Complete 7 Wake-Up Quests between 3:50 AM – 5:30 AM",
            isPaid = false,
            costCoins = 0,
            tempBuffPct = 5,
            permXpBonusPct = 0,
            permExtraNote = "24h +5% XP Buff on unlock"
        ),
        TitleAchievementDef(
            id = "title_quiz_hunter",
            name = "Quiz Hunter",
            rarity = RarityTier.RARE,
            iconKind = "bolt_book",
            unlockHint = "Pass 10 Daily Quizzes with 80%+ accuracy",
            isPaid = false,
            costCoins = 0,
            tempBuffPct = 8,
            permXpBonusPct = 0,
            permExtraNote = "24h +8% XP Buff on unlock"
        ),
        TitleAchievementDef(
            id = "title_winter_grinder",
            name = "Winter Grinder",
            rarity = RarityTier.RARE,
            iconKind = "snowflake",
            unlockHint = "Unlock in System Shop for 40 Coins",
            isPaid = true,
            costCoins = 40,
            tempBuffPct = 8,
            permXpBonusPct = 0,
            permExtraNote = "24h +8% XP Buff on unlock"
        ),
        TitleAchievementDef(
            id = "title_frost_sovereign",
            name = "Frost Sovereign",
            rarity = RarityTier.EPIC,
            iconKind = "ice_crown",
            unlockHint = "Unlock in System Shop for 65 Coins (>60C Permanent Buff)",
            isPaid = true,
            costCoins = 65,
            tempBuffPct = 10,
            permXpBonusPct = 3,
            permExtraNote = "PERM +3% Study XP + 24h +10% Buff"
        ),
        TitleAchievementDef(
            id = "title_monarch",
            name = "Board Monarch",
            rarity = RarityTier.EPIC,
            iconKind = "dragon",
            unlockHint = "Unlock in System Shop for 100 Coins (>60C Permanent Buff)",
            isPaid = true,
            costCoins = 100,
            tempBuffPct = 10,
            permXpBonusPct = 4,
            permExtraNote = "PERM +4% XP & +15m Weekly Offline Quota"
        ),
        TitleAchievementDef(
            id = "title_shadow_strategist",
            name = "Shadow Strategist",
            rarity = RarityTier.EPIC,
            iconKind = "shadow_eye",
            unlockHint = "Unlock in System Shop for 120 Coins (>60C Permanent Buff)",
            isPaid = true,
            costCoins = 120,
            tempBuffPct = 12,
            permXpBonusPct = 5,
            permExtraNote = "PERM +5% XP & +1 Coin on Weekly Boss"
        ),
        TitleAchievementDef(
            id = "title_iron_monk",
            name = "Iron Monk",
            rarity = RarityTier.LEGENDARY,
            iconKind = "lotus_shield",
            unlockHint = "Ultra-Rare Free: Hit 14-day study streak with 0 penalties",
            isPaid = false,
            costCoins = 0,
            tempBuffPct = 12,
            permXpBonusPct = 4,
            permExtraNote = "PERM +4% XP & +2 Sunday Clean Coins"
        ),
        TitleAchievementDef(
            id = "title_dungeon_sovereign",
            name = "Dungeon Sovereign",
            rarity = RarityTier.LEGENDARY,
            iconKind = "gate_sword",
            unlockHint = "Ultra-Rare Free: Complete 30 hours (1800m) verified Dungeon study",
            isPaid = false,
            costCoins = 0,
            tempBuffPct = 12,
            permXpBonusPct = 4,
            permExtraNote = "PERM +4% XP & Dungeon Cap 45 -> 54 XP/day"
        ),
        TitleAchievementDef(
            id = "title_ascended_monarch",
            name = "Ascended Monarch",
            rarity = RarityTier.MYTHIC,
            iconKind = "mythic_crown",
            unlockHint = "MYTHIC GRAND REWARD: Reach S-Rank (10,000 XP) — Board 85%+ Guaranteed!",
            isPaid = false,
            costCoins = 0,
            tempBuffPct = 15,
            permXpBonusPct = 6,
            permExtraNote = "MYTHIC PERM +6% XP + Fire-Gold Widget Aura"
        )
    )

    val SHOP_ITEMS = listOf(
        // === BUFF SECTION ===
        ShopItem("offline_boost", "Offline Quota +1h", "Adds +60 min to this week's 30% offline quota (max 1/week)", 45, "WEEKLY", false, RarityTier.RARE),
        ShopItem("game_pass", "+1h Game Quota Pass", "Adds +60 min legal BGMI/game time this week (max 1/week)", 65, "WEEKLY", false, RarityTier.RARE),
        ShopItem("streak_shield", "Streak Shield", "Auto-protects streak & blocks 1 Penalty Zone (max 1 in bag)", 85, "DEFENSE", false, RarityTier.EPIC),
        ShopItem("mercy_scroll", "Penalty Mercy Scroll", "Instantly clears active Penalty Zone (max 1/month)", 130, "RARE", false, RarityTier.LEGENDARY),

        // === TITLE SECTION ===
        ShopItem("title_winter_grinder", "Title: Winter Grinder", "Rare Winter badge with 24h +8% XP unlock buff", 40, "TITLE", true, RarityTier.RARE),
        ShopItem("title_frost_sovereign", "Title: Frost Sovereign", "Epic Title (>60C) with PERM +3% Study XP buff + 24h boost", 65, "TITLE", true, RarityTier.EPIC),
        ShopItem("title_monarch", "Title: Board Monarch", "Epic Title (>60C): PERM +4% Study XP + 15m extra weekly offline quota", 100, "TITLE", true, RarityTier.EPIC),
        ShopItem("title_shadow_strategist", "Title: Shadow Strategist", "Epic Title (>60C): PERM +5% Study XP + 1 extra Boss Raid Coin", 120, "TITLE", true, RarityTier.EPIC),

        // === ITEM SECTION (Name Glows, PFP Animations, Winter Pack & Skins) ===
        ShopItem("extra_snowy_pack", "Extra Snowy + White Frost", "Unlocks Fluffy Snowdrift, Icicles & Snow-White Glass Theme on ALL widgets! (Free on Dev account)", 30, "WINTER", true, RarityTier.RARE),
        ShopItem("glow_cyan", "Name Glow: Cyber Cyan", "Makes your name glow in neon Electric Cyan on Leaderboard & Status!", 35, "NAME_GLOW", true, RarityTier.RARE),
        ShopItem("pfp_halo_cyan", "PFP Anim: Cyber Halo", "Animated rotating neon Cyan halo ring around your Leaderboard avatar!", 50, "PFP_ANIM", true, RarityTier.RARE),
        ShopItem("glow_violet", "Name Glow: Shadow Violet", "Makes your name glow in Shadow Monarch Violet on Leaderboard & Status!", 55, "NAME_GLOW", true, RarityTier.EPIC),
        ShopItem("skin_shadow", "Shadow Violet Skin", "Unlocks Arise Shadow Monarch purple hologram theme", 70, "SKIN", true, RarityTier.EPIC),
        ShopItem("pfp_halo_frost", "PFP Anim: Frost Pulse", "Pulsing Ice-Crystal aura animation around your Leaderboard avatar!", 75, "PFP_ANIM", true, RarityTier.EPIC),
        ShopItem("glow_crimson", "Name Glow: Crimson Flame", "Fiery Crimson-Gold name glow on Leaderboard & Status!", 80, "NAME_GLOW", true, RarityTier.LEGENDARY),
        ShopItem("skin_ice", "Ice Monarch Skin", "Unlocks Winter Frost crystal hologram theme", 90, "SKIN", true, RarityTier.EPIC),
        ShopItem("pfp_halo_monarch", "PFP Anim: Monarch Fire", "Spinning Gold-Red fire ring animation around your Leaderboard avatar!", 110, "PFP_ANIM", true, RarityTier.LEGENDARY),
        ShopItem("skin_redgate", "Red Gate Crimson Skin", "Unlocks elite Red Gate glowing crimson theme", 120, "SKIN", true, RarityTier.LEGENDARY),
        ShopItem("eff_cyber_grid", "Effect: Cyber Grid Scan", "Precision cyber-scanlines & electric cyan corner pulses on widget", 35, "ITEM", true, RarityTier.RARE),
        ShopItem("eff_aurora_wave", "Effect: Aurora Neon Wave", "Northern-light cyan & violet glow wave across widget", 45, "ITEM", true, RarityTier.RARE),
        ShopItem("eff_frost_shard", "Effect: Frost Shard Aura", "Sharp crystalline ice shards & frosted rim accents", 55, "ITEM", true, RarityTier.EPIC),
        ShopItem("eff_monarch_spark", "Effect: Monarch Ember Sparks", "Golden & crimson floating spark particles on widget", 65, "ITEM", true, RarityTier.EPIC),
        ShopItem("eff_shadow_mist", "Effect: Shadow Mist Veil", "Deep shadow-monarch violet mist & glowing rim", 75, "ITEM", true, RarityTier.EPIC),
        ShopItem("eff_crimson_pulse", "Effect: Crimson Gate Pulse", "High-energy crimson-gold pulse aura on widget", 80, "ITEM", true, RarityTier.LEGENDARY)
    )

    private val SOCIAL_PACKAGES = setOf(
        "com.instagram.android",
        "com.instagram.lite",
        "com.snapchat.android",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.twitter.android",
        "com.instagram.barcelona",
        "in.mohalla.video",
        "com.eterno.shortvideos",
        "in.mohalla.sharechat",
        "com.zhiliaoapp.musically"
    )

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
        "com.google.android.apps.nbu.paisa.user",
        "com.phonepe.app",
        "net.one97.paytm",
        "in.org.npci.upiapp",
        "com.google.android.apps.messaging",
        "com.android.mms",
        "com.android.systemui"
    )

    private val KNOWN_GAME_HINTS = listOf(
        "com.pubg.imobile",
        "com.tencent.ig",
        "com.dts.freefireth",
        "com.dts.freefiremax",
        "com.mojang.minecraftpe",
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

    private val BGMI_ONLY_PACKAGES = setOf("com.pubg.imobile", "com.tencent.ig")
    private val FACEBOOK_PACKAGES = setOf("com.facebook.katana", "com.facebook.lite")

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
    private var quizSyncRef: DatabaseReference? = null
    private var quizSyncListener: ValueEventListener? = null
    private var quizSyncWatchKey: String = ""
    private var coinGiftRef: DatabaseReference? = null
    private var coinGiftListener: ValueEventListener? = null
    private var coinGiftWatchUid: String = "" 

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

    // ================= FREE SNOW FOR ALL + BUYABLE WIDGET EFFECTS (30-80 COINS) + PHOTO PREVIEW =================

    data class WidgetEffectDef(
        val id: String,
        val name: String,
        val tag: String,
        val desc: String,
        val accentHex: String,
        val coinCost: Int,
        val isFreeForAll: Boolean
    )

    val WIDGET_EFFECTS = listOf(
        WidgetEffectDef("none", "Clean Minimal", "NONE", "Zero extra snow or particles — pure crisp hologram.", "#94A3B8", 0, true),
        WidgetEffectDef("snow_free", "Winter Snow (Free)", "FREE", "Soft snow crystals & frost mist across widget (Free for all!).", "#BAE6FD", 0, true),
        WidgetEffectDef("extra_snow_drifts", "Heavy Snow (Free)", "FREE", "Fluffy snowdrifts + hanging icicles + dense flakes (Free for all!).", "#38BDF8", 0, true),
        WidgetEffectDef("snow_white_frost", "White Frost (Free)", "FREE", "Translucent snow-white glass surface across widget (Free for all!).", "#E0F2FE", 0, true),
        WidgetEffectDef("eff_cyber_grid", "Cyber Grid Scan", "35 C", "Precision cyber-scanlines & electric cyan corner pulses.", "#00E5FF", 35, false),
        WidgetEffectDef("eff_aurora_wave", "Aurora Neon Wave", "45 C", "Northern-light cyan & violet glow wave across widget.", "#38BDF8", 45, false),
        WidgetEffectDef("eff_frost_shard", "Frost Shard Aura", "55 C", "Sharp crystalline ice shards & frosted rim accents.", "#7DD3FC", 55, false),
        WidgetEffectDef("eff_monarch_spark", "Monarch Ember Sparks", "65 C", "Golden & crimson floating spark particles.", "#FDE047", 65, false),
        WidgetEffectDef("eff_shadow_mist", "Shadow Mist Veil", "75 C", "Deep shadow-monarch violet mist & glowing rim.", "#C084FC", 75, false),
        WidgetEffectDef("eff_crimson_pulse", "Crimson Gate Pulse", "80 C", "High-energy crimson-gold pulse aura on widget.", "#FB7185", 80, false)
    )

    fun isSnowPackOwned(ctx: Context): Boolean = true

    fun isExtraSnowyEnabled(ctx: Context): Boolean {
        val eff = getActiveWidgetEffectId(ctx)
        return eff == "snow_free" || eff == "extra_snow_drifts"
    }

    fun isSnowWhiteThemeEnabled(ctx: Context): Boolean {
        return getActiveWidgetEffectId(ctx) == "snow_white_frost"
    }

    fun getActiveWidgetEffectId(ctx: Context): String {
        val p = prefs(ctx)
        if (!p.contains("widget_effect_id")) return "none"
        return p.getString("widget_effect_id", "none") ?: "none"
    }

    fun getOwnedEffectIds(ctx: Context): Set<String> {
        val base = setOf("none", "snow_free", "extra_snow_drifts", "snow_white_frost")
        val saved = prefs(ctx).getStringSet("owned_widget_effects", emptySet()) ?: emptySet()
        return base + saved
    }

    fun getCustomEffectPhotoUri(ctx: Context, effectId: String): String {
        return prefs(ctx).getString("effect_photo_$effectId", "") ?: ""
    }

    fun setCustomEffectPhotoUri(ctx: Context, effectId: String, uriStr: String) {
        prefs(ctx).edit().putString("effect_photo_$effectId", uriStr).apply()
        try { WidgetRefreshHelper.refreshAllWidgets(ctx.applicationContext) } catch (_: Throwable) {}
        notifyStateChanged(ctx)
    }

    fun selectOrBuyWidgetEffect(ctx: Context, effectId: String): Pair<Boolean, String> {
        ensureDayAndWeekRollover(ctx)
        val def = WIDGET_EFFECTS.firstOrNull { it.id == effectId } ?: return false to "Effect not found"
        val p = prefs(ctx)
        val owned = getOwnedEffectIds(ctx).toMutableSet()

        // Free effects or already owned -> equip directly!
        if (def.isFreeForAll || def.coinCost <= 0 || owned.contains(def.id)) {
            p.edit()
                .putString("widget_effect_id", def.id)
                .putBoolean("extra_snowy_enabled", def.id == "snow_free" || def.id == "extra_snow_drifts")
                .putBoolean("snow_white_theme_enabled", def.id == "snow_white_frost")
                .apply()
            playSystemSound(ctx, SoundKind.NOTIFY)
            try { WidgetRefreshHelper.refreshAllWidgets(ctx.applicationContext) } catch (_: Throwable) {}
            notifyStateChanged(ctx)
            return true to "Equipped effect: ${def.name}!"
        }

        val coins = p.getInt("coins", 0)
        if (coins < def.coinCost) {
            return false to "Need ${def.coinCost} Coins for ${def.name} (You have $coins Coins)."
        }

        owned.add(def.id)
        p.edit()
            .putInt("coins", coins - def.coinCost)
            .putStringSet("owned_widget_effects", owned)
            .putString("widget_effect_id", def.id)
            .putBoolean("extra_snowy_enabled", false)
            .putBoolean("snow_white_theme_enabled", false)
            .apply()
        playSystemSound(ctx, SoundKind.RANK_UP)
        backupToFirebaseQuietly(ctx)
        try { WidgetRefreshHelper.refreshAllWidgets(ctx.applicationContext) } catch (_: Throwable) {}
        notifyStateChanged(ctx)
        return true to "Unlocked & Equipped ${def.name} (-${def.coinCost} Coins)!"
    }

    fun setWidgetEffect(ctx: Context, effectId: String): Pair<Boolean, String> {
        return selectOrBuyWidgetEffect(ctx, effectId)
    }

    fun toggleExtraSnowy(ctx: Context): Pair<Boolean, String> {
        val cur = getActiveWidgetEffectId(ctx)
        val nextId = if (cur == "extra_snow_drifts") "snow_free" else "extra_snow_drifts"
        val (_, msg) = setWidgetEffect(ctx, nextId)
        return true to msg
    }

    fun toggleSnowWhiteTheme(ctx: Context): Pair<Boolean, String> {
        val cur = getActiveWidgetEffectId(ctx)
        val nextId = if (cur == "snow_white_frost") "none" else "snow_white_frost"
        val (_, msg) = setWidgetEffect(ctx, nextId)
        return true to msg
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
        val holidayDays = (1 + extraHolidays).coerceAtMost(7)
        val normalDays = (7 - holidayDays).coerceAtLeast(0)
        val totalWeeklyMin = normalDays * 240 + holidayDays * 360
        val baseOfflineQuota = ((totalWeeklyMin * 30) / 100)
        val boostMin = if (p.getString("offline_boost_week", "") == wKey) 60 else 0
        val monarchBonusMin = if (getOwnedItems(ctx).contains("title_monarch")) 15 else 0
        return totalWeeklyMin to (baseOfflineQuota + boostMin + monarchBonusMin)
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

    fun isFreeForDevItem(item: ShopItem): Boolean {
        if (!isDeveloperAccount()) return false
        return item.tag == "SKIN" || item.id.startsWith("eff_") || item.id == "extra_snowy_pack"
    }

    fun getOwnedItems(ctx: Context): Set<String> {
        val base = (prefs(ctx).getStringSet("owned_cosmetics", setOf("skin_blue")) ?: setOf("skin_blue")).toMutableSet()
        if (isDeveloperAccount()) {
            SHOP_ITEMS.filter { isFreeForDevItem(it) }.forEach { base.add(it.id) }
        }
        return base
    }

    // ================= TITLES, ACHIEVEMENTS & BUFF ENGINE =================

    fun getPermanentXpBuffPct(ctx: Context): Int {
        val owned = getOwnedItems(ctx)
        val sum = TITLES.filter { owned.contains(it.id) }.sumOf { it.permXpBonusPct }
        return sum.coerceIn(0, MAX_PERM_XP_BUFF_PCT)
    }

    fun getActiveTempBuff(ctx: Context): Triple<Int, Long, String> {
        val p = prefs(ctx)
        val until = p.getLong("temp_buff_until_ms", 0L)
        val rem = (until - System.currentTimeMillis()).coerceAtLeast(0L)
        if (rem <= 0L) return Triple(0, 0L, "")
        val pct = p.getInt("temp_buff_pct", 0)
        val label = p.getString("temp_buff_label", "Title Boost") ?: "Title Boost"
        return Triple(pct, rem, label)
    }

    private fun activateTempBuff(ctx: Context, pct: Int, durationHours: Int, label: String) {
        if (pct <= 0) return
        val p = prefs(ctx)
        val curPct = if (p.getLong("temp_buff_until_ms", 0L) > System.currentTimeMillis()) p.getInt("temp_buff_pct", 0) else 0
        val finalPct = maxOf(curPct, pct)
        val untilMs = System.currentTimeMillis() + durationHours * 3_600_000L
        p.edit()
            .putInt("temp_buff_pct", finalPct)
            .putLong("temp_buff_until_ms", untilMs)
            .putString("temp_buff_label", label)
            .apply()
    }

    fun getDungeonDailyXpCap(ctx: Context): Int {
        return if (getOwnedItems(ctx).contains("title_dungeon_sovereign")) 54 else BASE_DUNGEON_MAX_XP_PER_DAY
    }

    fun getAllTitleProgressList(ctx: Context): List<TitleProgress> {
        val p = prefs(ctx)
        val owned = getOwnedItems(ctx)
        val eqId = p.getString("equipped_title_id", "") ?: ""
        val totalXp = p.getInt("total_xp", 0)
        val earlyWakes = p.getInt("total_early_wakes", 0)
        val quiz80 = p.getInt("total_quiz_80_passes", 0)
        val quiz85 = p.getInt("total_quiz_85_mastery", 0)
        val streak = p.getInt("streak_days", 0)
        val dunMin = p.getInt("total_lifetime_dungeon_min", 0)
        val board85 = p.getBoolean("board_85_verified", false)

        return TITLES.map { def ->
            val isOwned = owned.contains(def.id)
            val (cur, tgt) = when (def.id) {
                "title_early_riser" -> earlyWakes.coerceAtMost(7) to 7
                "title_quiz_hunter" -> quiz80.coerceAtMost(10) to 10
                "title_iron_monk" -> streak.coerceAtMost(14) to 14
                "title_dungeon_sovereign" -> dunMin.coerceAtMost(1800) to 1800
                "title_ascended_monarch" -> totalXp.coerceAtMost(10000) to 10000
                else -> (if (isOwned) 1 else 0) to 1
            }
            TitleProgress(
                def = def,
                owned = isOwned,
                equipped = isOwned && eqId == def.id,
                currentVal = cur,
                targetVal = tgt
            )
        }
    }

    fun equipTitle(ctx: Context, titleId: String): Pair<Boolean, String> {
        val def = TITLES.firstOrNull { it.id == titleId } ?: return false to "Title not found"
        if (!getOwnedItems(ctx).contains(titleId)) {
            return false to "Locked! ${def.unlockHint}"
        }
        prefs(ctx).edit()
            .putString("equipped_title_id", def.id)
            .putString("equipped_title", def.name)
            .apply()
        playSystemSound(ctx, SoundKind.OPEN)
        notifyStateChanged(ctx)
        return true to "Equipped [${def.name}] (${def.rarity.label})!"
    }

    fun checkAndUnlockAutoAchievements(ctx: Context): List<TitleAchievementDef> {
        val p = prefs(ctx)
        val owned = getOwnedItems(ctx).toMutableSet()
        val newlyUnlocked = mutableListOf<TitleAchievementDef>()

        val totalXp = p.getInt("total_xp", 0)
        val earlyWakes = p.getInt("total_early_wakes", 0)
        val quiz80 = p.getInt("total_quiz_80_passes", 0)
        val quiz85 = p.getInt("total_quiz_85_mastery", 0)
        val streak = p.getInt("streak_days", 0)
        val penalties = p.getInt("weekly_penalty_count", 0)
        val dunMin = p.getInt("total_lifetime_dungeon_min", 0)
        val board85 = p.getBoolean("board_85_verified", false)

        fun tryUnlock(id: String, condition: Boolean) {
            if (condition && !owned.contains(id)) {
                val def = TITLES.firstOrNull { it.id == id } ?: return
                owned.add(id)
                newlyUnlocked.add(def)
                activateTempBuff(ctx, def.tempBuffPct, 24, "${def.name} Unlock Boost")
            }
        }

        tryUnlock("title_early_riser", earlyWakes >= 7)
        tryUnlock("title_quiz_hunter", quiz80 >= 10)
        tryUnlock("title_iron_monk", streak >= 14 && penalties == 0)
        tryUnlock("title_dungeon_sovereign", dunMin >= 1800)
        tryUnlock("title_ascended_monarch", totalXp >= 10000)

        if (newlyUnlocked.isNotEmpty()) {
            p.edit().putStringSet("owned_cosmetics", owned).apply()
            // Bonus 7-day Collector Buff if all non-Mythic titles unlocked!
            val allBasicOwned = TITLES.filter { it.rarity != RarityTier.MYTHIC }.all { owned.contains(it.id) }
            if (allBasicOwned && !p.getBoolean("collector_7d_claimed", false)) {
                p.edit().putBoolean("collector_7d_claimed", true).apply()
                activateTempBuff(ctx, 12, 24 * 7, "7-Day Collector Mastery Buff")
            }
            playSystemSound(ctx, SoundKind.RANK_UP)
            backupToFirebaseQuietly(ctx)
            notifyStateChanged(ctx)
        }
        return newlyUnlocked
    }

    // ================= DAILY RANDOM QUIZ QUEST ENGINE + UID TRACKING =================

    fun resolveTrackedUserId(ctx: Context): String {
        val cloudUid = NovaCloudHub.getCurrentUser()?.uid?.trim().orEmpty()
        if (cloudUid.isNotBlank()) return cloudUid
        val p = prefs(ctx)
        var localId = p.getString("local_player_uid", "") ?: ""
        if (localId.isBlank()) {
            localId = "np_${p.getLong("first_init_ms", System.currentTimeMillis()).toString(36)}"
            p.edit().putString("local_player_uid", localId).apply()
        }
        return localId
    }

    /**
     * Generates ONE exciting Random Daily Quiz Quest each day (deterministic per day + user):
     * - Daily Mix (All Subjects combined!)
     * - Special Subject Gate (Physics / Chemistry / Maths / English)
     * - Speed Blitz Trial (All-Subject fast 20s/Q!)
     * - Sniper Accuracy Gate (Daily Mix 80%+!)
     */
    fun getTodayRandomQuizQuest(ctx: Context): DailyQuizQuestSpec {
        val tKey = todayKey()
        val uid = resolveTrackedUserId(ctx)
        val seed = kotlin.math.abs("$tKey::$uid::v3".hashCode())
        val roll = seed % 7

        return when (roll) {
            0, 3 -> DailyQuizQuestSpec(
                questId = "dq_${tKey}_daily_mix",
                mode = "daily_mix",
                badgeLabel = "DAILY MIX",
                title = "All-Subject Daily Mix Gate",
                targetSubjectId = "ALL",
                targetSubjectName = "All Subjects Mix",
                questionCount = 10,
                minPassPct = 70,
                secsPerQ = 30,
                xpReward = 35,
                coinBonus80 = 2
            )
            1 -> DailyQuizQuestSpec(
                questId = "dq_${tKey}_special_phy",
                mode = "special",
                badgeLabel = "SPECIAL: PHYSICS",
                title = "Physics Special Subject Raid",
                targetSubjectId = "physics",
                targetSubjectName = "Physics",
                questionCount = 10,
                minPassPct = 70,
                secsPerQ = 30,
                xpReward = 38,
                coinBonus80 = 2
            )
            2 -> DailyQuizQuestSpec(
                questId = "dq_${tKey}_special_chem",
                mode = "special",
                badgeLabel = "SPECIAL: CHEMISTRY",
                title = "Chemistry Special Subject Raid",
                targetSubjectId = "chemistry",
                targetSubjectName = "Chemistry",
                questionCount = 10,
                minPassPct = 70,
                secsPerQ = 30,
                xpReward = 38,
                coinBonus80 = 2
            )
            4 -> DailyQuizQuestSpec(
                questId = "dq_${tKey}_speed_blitz",
                mode = "speed_blitz",
                badgeLabel = "SPEED BLITZ",
                title = "Speed Blitz — All Subjects (20s/Q)",
                targetSubjectId = "ALL",
                targetSubjectName = "Speed Blitz Mix",
                questionCount = 8,
                minPassPct = 75,
                secsPerQ = 20,
                xpReward = 38,
                coinBonus80 = 2
            )
            5 -> DailyQuizQuestSpec(
                questId = "dq_${tKey}_special_math",
                mode = "special",
                badgeLabel = "SPECIAL: MATHS",
                title = "Maths Special Subject Raid",
                targetSubjectId = "maths",
                targetSubjectName = "Maths",
                questionCount = 10,
                minPassPct = 70,
                secsPerQ = 35,
                xpReward = 38,
                coinBonus80 = 2
            )
            else -> DailyQuizQuestSpec(
                questId = "dq_${tKey}_accuracy_mix",
                mode = "accuracy",
                badgeLabel = "SNIPER 80%",
                title = "High-Accuracy Mix Trial (80%+)",
                targetSubjectId = "ALL",
                targetSubjectName = "Accuracy Daily Mix",
                questionCount = 10,
                minPassPct = 80,
                secsPerQ = 30,
                xpReward = 45,
                coinBonus80 = 3
            )
        }
    }

    fun buildQuizLaunchUrl(ctx: Context, asQuest: Boolean = true): String {
        val uid = resolveTrackedUserId(ctx)
        val snap = getSnapshot(ctx)
        val q = snap.dailyQuizQuest
        val dbUrl = try {
            FirebaseDatabase.getInstance().reference.toString().trimEnd('/')
        } catch (_: Throwable) {
            ""
        }
        return Uri.parse("https://getnovapulse.vercel.app/quiz.html").buildUpon()
            .appendQueryParameter("uid", uid)
            .appendQueryParameter("name", snap.playerName)
            .appendQueryParameter("date", todayKey())
            .appendQueryParameter("from", if (asQuest) "quest" else "practice")
            .appendQueryParameter("qid", q.questId)
            .appendQueryParameter("mode", q.mode)
            .appendQueryParameter("subject", q.targetSubjectId)
            .appendQueryParameter("qtitle", q.title)
            .appendQueryParameter("qbadge", q.badgeLabel)
            .appendQueryParameter("count", q.questionCount.toString())
            .appendQueryParameter("passPct", q.minPassPct.toString())
            .appendQueryParameter("secPerQ", q.secsPerQ.toString())
            .apply { if (dbUrl.isNotBlank()) appendQueryParameter("db", dbUrl) }
            .build()
            .toString()
    }

    private fun awardQuizCoinsWithCarry(ctx: Context, correctCount: Int, pct: Int, isFirstQuestClear: Boolean): Int {
        val p = prefs(ctx)
        val curDay = todayKey()
        val curWeek = weekKey()
        val dayCoinKey = "quiz_coins_day_$curDay"
        val weekCoinKey = "quiz_coins_week_$curWeek"
        val dayCoinsUsed = p.getInt(dayCoinKey, 0)
        val weekCoinsUsed = p.getInt(weekCoinKey, 0)

        // 25:2 carry ratio: every 25 correct answers across quizzes awards 2 coins!
        val totalCarry = p.getInt("quiz_correct_carry", 0) + correctCount.coerceAtLeast(0)
        val packsOf25 = totalCarry / 25
        val remCarry = totalCarry % 25
        p.edit().putInt("quiz_correct_carry", remCarry).apply()

        var desiredCoins = packsOf25 * 2
        if (isFirstQuestClear && pct >= 80 && desiredCoins == 0 && correctCount >= 8) {
            desiredCoins = 1
        }
        val remDayCap = (DAILY_QUIZ_COIN_CAP - dayCoinsUsed).coerceAtLeast(0)
        val remWeekCap = (WEEKLY_QUIZ_COIN_CAP - weekCoinsUsed).coerceAtLeast(0)
        val coinsAdded = desiredCoins.coerceAtMost(remDayCap).coerceAtMost(remWeekCap).coerceAtLeast(0)
        if (coinsAdded > 0) {
            addCoinsInternal(ctx, coinsAdded)
            p.edit()
                .putInt(dayCoinKey, dayCoinsUsed + coinsAdded)
                .putInt(weekCoinKey, weekCoinsUsed + coinsAdded)
                .apply()
        }
        return coinsAdded
    }

    fun recordDailyQuizResult(
        ctx: Context,
        subject: String,
        score: Int,
        total: Int,
        dateKey: String = todayKey(),
        incomingUid: String = "",
        incomingQuestId: String = ""
    ): Pair<Boolean, String> {
        ensureDayAndWeekRollover(ctx)
        val myUid = resolveTrackedUserId(ctx)
        if (incomingUid.isNotBlank() && incomingUid != myUid) {
            return false to "UID Mismatch! This quiz result belongs to a different account."
        }
        val safeTotal = total.coerceAtLeast(1)
        val safeScore = score.coerceIn(0, safeTotal)
        val pct = (safeScore * 100) / safeTotal
        val p = prefs(ctx)
        val quest = getTodayRandomQuizQuest(ctx)
        val cleanSub = subject.trim().ifBlank { quest.targetSubjectName }

        if (dateKey != todayKey()) {
            return false to "Quiz result is from $dateKey (only today's quiz counts)."
        }

        // If today's main Daily Quest is already cleared, still reward Practice Quiz XP (+1 XP/correct, cap 30/day) + 25:2 Coins!
        if (p.getBoolean("today_quiz_done", false)) {
            val usedPracXp = p.getInt("today_practice_quiz_xp", 0)
            val remPracXp = (DAILY_PRACTICE_QUIZ_XP_CAP - usedPracXp).coerceAtLeast(0)
            val rawPracXp = safeScore.coerceAtMost(remPracXp)
            val xpAdded = if (rawPracXp > 0 && !p.getBoolean("penalty_active", false)) {
                addXpInternal(ctx, rawPracXp, respectWeeklyCap = true)
            } else 0
            if (xpAdded > 0) {
                p.edit().putInt("today_practice_quiz_xp", usedPracXp + xpAdded).apply()
            }
            val coinsAdded = awardQuizCoinsWithCarry(ctx, safeScore, pct, isFirstQuestClear = false)
            if (xpAdded > 0 || coinsAdded > 0) {
                incrementStat(ctx, "stat_int", 1)
                playSystemSound(ctx, SoundKind.CLEAR)
                backupToFirebaseQuietly(ctx)
                notifyStateChanged(ctx)
                val cNote = if (coinsAdded > 0) " • +$coinsAdded Coins" else ""
                return true to "PRACTICE QUIZ SYNCED ($cleanSub: $safeScore/$safeTotal)! +$xpAdded XP$cNote"
            }
            return true to "Practice Quiz logged ($safeScore/$safeTotal). Daily Practice XP cap ($DAILY_PRACTICE_QUIZ_XP_CAP XP) reached!"
        }

        val reqPct = quest.minPassPct
        if (pct < reqPct) {
            // Even if main quest not passed yet, give small practice effort XP if >= 50% so effort isn't wasted
            val effortXp = if (pct >= 50 && !p.getBoolean("penalty_active", false)) {
                val usedPracXp = p.getInt("today_practice_quiz_xp", 0)
                val remPracXp = (DAILY_PRACTICE_QUIZ_XP_CAP - usedPracXp).coerceAtLeast(0)
                val grant = (safeScore / 2).coerceAtMost(remPracXp)
                if (grant > 0) {
                    p.edit().putInt("today_practice_quiz_xp", usedPracXp + grant).apply()
                    addXpInternal(ctx, grant, respectWeeklyCap = true)
                } else 0
            } else 0
            p.edit()
                .putInt("today_quiz_score", safeScore)
                .putInt("today_quiz_total", safeTotal)
                .putString("today_quiz_subject", cleanSub)
                .apply()
            notifyStateChanged(ctx)
            val effNote = if (effortXp > 0) " (+$effortXp effort XP)" else ""
            return false to "Scored $safeScore/$safeTotal ($pct%) in $cleanSub$effNote. Need $reqPct%+ to clear [${quest.badgeLabel}] — try again!"
        }

        val prev80 = p.getInt("total_quiz_80_passes", 0)
        val prev85 = p.getInt("total_quiz_85_mastery", 0)
        val new80 = if (pct >= 80) prev80 + 1 else prev80
        val new85 = if (pct >= 85) prev85 + 1 else prev85

        // Balanced Quiz XP: ~40 to 65+ XP based on quest tier + accuracy
        val baseQuizXp = quest.xpReward + ((safeScore * 12) / safeTotal) + (if (pct >= 85) 10 else 0)
        val xpAdded = if (p.getBoolean("penalty_active", false)) 0 else addXpInternal(ctx, baseQuizXp, respectWeeklyCap = true)
        val coinsAdded = awardQuizCoinsWithCarry(ctx, safeScore, pct, isFirstQuestClear = true)
        incrementStat(ctx, "stat_int", 2)

        p.edit()
            .putBoolean("today_quiz_done", true)
            .putInt("today_quiz_score", safeScore)
            .putInt("today_quiz_total", safeTotal)
            .putString("today_quiz_subject", cleanSub)
            .putString("today_quiz_qid", incomingQuestId.ifBlank { quest.questId })
            .putInt("total_quiz_80_passes", new80)
            .putInt("total_quiz_85_mastery", new85)
            .apply()

        checkAndUnlockAutoAchievements(ctx)
        playSystemSound(ctx, SoundKind.CLEAR)
        backupToFirebaseQuietly(ctx)
        notifyStateChanged(ctx)
        val coinNote = if (coinsAdded > 0) " • +$coinsAdded Coins" else ""
        return true to "QUEST CLEARED [${quest.badgeLabel}] ($cleanSub: $safeScore/$safeTotal • $pct%)! +$xpAdded XP$coinNote"
    }

    private fun handleRemoteQuizSnapshot(
        ctx: Context,
        snap: DataSnapshot,
        fallbackUid: String,
        tKey: String,
        isLiveAutoSync: Boolean
    ): Pair<Boolean, String> {
        if (!snap.exists()) {
            return false to "No submitted quiz found for your ID today yet."
        }
        val score = (snap.child("score").getValue(Long::class.java) ?: 0L).toInt()
        val total = (snap.child("total").getValue(Long::class.java) ?: 10L).toInt()
        val subject = snap.child("subject").getValue(String::class.java) ?: "Daily Mix"
        val qid = snap.child("qid").getValue(String::class.java) ?: ""
        val rUid = snap.child("uid").getValue(String::class.java) ?: fallbackUid
        val ts = snap.child("ts").getValue(Long::class.java) ?: 0L

        val p = prefs(ctx)
        val lastTs = p.getLong("last_synced_quiz_ts", 0L)
        val alreadyDone = p.getBoolean("today_quiz_done", false)

        if (isLiveAutoSync && ts > 0L && ts <= lastTs) {
            return false to ""
        }

        val (ok, msg) = recordDailyQuizResult(ctx, subject, score, total, tKey, rUid, qid)
        if (ts > lastTs) {
            p.edit().putLong("last_synced_quiz_ts", ts).apply()
        }

        if (isLiveAutoSync) {
            if (ok) {
                NovaSystemUi.showFloatingSystemAlert(
                    ctx.applicationContext,
                    "QUEST CLEARED!",
                    msg,
                    isWarning = false,
                    autoDismissMs = 6000L
                )
                postQuizResultSystemNotification(ctx.applicationContext, "[SYSTEM] QUEST CLEARED!", msg)
            } else if (ts > lastTs && !alreadyDone && msg.isNotBlank()) {
                NovaSystemUi.showFloatingSystemAlert(
                    ctx.applicationContext,
                    "QUEST ATTEMPT LOGGED",
                    msg,
                    isWarning = true,
                    autoDismissMs = 5000L
                )
            }
        }
        return ok to msg
    }

    /**
     * Attaches a Real-Time Firebase listener on today's quiz result node so the EXACT moment
     * the user finishes the quiz in browser, NovaPulse auto-syncs XP & pops a Solo Leveling Notification!
     */
    fun startListeningForTodayQuizSync(ctx: Context) {
        val appCtx = ctx.applicationContext
        val uid = resolveTrackedUserId(appCtx)
        if (uid.isBlank()) return
        val tKey = todayKey()
        val watchKey = "$uid::$tKey"
        if (quizSyncWatchKey == watchKey && quizSyncListener != null) return

        stopListeningForTodayQuizSync()
        try {
            val ref = FirebaseDatabase.getInstance()
                .getReference("system_quiz_results")
                .child(uid)
                .child(tKey)
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) return
                    handleRemoteQuizSnapshot(appCtx, snapshot, uid, tKey, isLiveAutoSync = true)
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            ref.addValueEventListener(listener)
            quizSyncRef = ref
            quizSyncListener = listener
            quizSyncWatchKey = watchKey
        } catch (_: Throwable) {
        }
    }

    fun stopListeningForTodayQuizSync() {
        try {
            val l = quizSyncListener
            if (l != null) quizSyncRef?.removeEventListener(l)
        } catch (_: Throwable) {
        }
        quizSyncListener = null
        quizSyncRef = null
        quizSyncWatchKey = ""
    }

    fun syncQuizResultFromFirebase(ctx: Context, onResult: ((Boolean, String) -> Unit)? = null) {
        val uid = resolveTrackedUserId(ctx)
        if (uid.isBlank()) {
            onResult?.invoke(false, "Sign in with Google to auto-sync Quiz from Firebase.")
            return
        }
        val tKey = todayKey()
        try {
            FirebaseDatabase.getInstance()
                .getReference("system_quiz_results")
                .child(uid)
                .child(tKey)
                .get()
                .addOnSuccessListener { snap ->
                    val (ok, msg) = handleRemoteQuizSnapshot(ctx, snap, uid, tKey, isLiveAutoSync = false)
                    onResult?.invoke(ok, msg)
                }
                .addOnFailureListener {
                    onResult?.invoke(false, "Could not reach Firebase right now.")
                }
        } catch (_: Throwable) {
            onResult?.invoke(false, "Firebase quiz sync unavailable.")
        }
    }

    fun postQuizResultSystemNotification(ctx: Context, title: String, message: String) {
        val appCtx = ctx.applicationContext
        try {
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        WAKE_CHANNEL_ID,
                        "THE SYSTEM Quests & Alerts",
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
                8825,
                Intent(appCtx, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(WidgetRefreshHelper.EXTRA_WIDGET_ACTION, ACTION_OPEN_SYSTEM)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val n = NotificationCompat.Builder(appCtx, WAKE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_clock)
                .setColor(Color.parseColor("#00E5FF"))
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(openPi)
                .build()
            nm.notify(8825, n)
        } catch (_: Throwable) {
        }
    }

    // ================= DAY / WEEK ROLLOVER & XP WITH BUFF MULTIPLIER =================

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
                .putBoolean("today_50_coin_claimed", false)
                .putBoolean("today_pass_xp_claimed", false)
                .putInt("today_dungeon_coins", 0)
                .putInt("today_practice_quiz_xp", 0)
                .putInt("today_social_penalty_buckets", 0)
                .putBoolean("today_quiz_done", false)
                .putInt("today_quiz_score", 0)
                .putInt("today_quiz_total", 10)
                .putString("today_quiz_subject", "")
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
        val passReqMin = if (wasHoliday) 252 else 192
        val socialMin = p.getInt("today_social_cached_min", 0)
        val socialLimit = if (wasHoliday) 180 else 90

        if (socialMin <= socialLimit && studiedMin >= 30) {
            val pct = (socialMin * 100) / socialLimit.coerceAtLeast(1)
            addXpInternal(ctx, 20, respectWeeklyCap = true)
            if (pct <= 10) {
                addXpInternal(ctx, 20, respectWeeklyCap = true)
                addCoinsInternal(ctx, 5)
                incrementStat(ctx, "stat_dis", 2)
            } else if (pct <= 20) {
                addXpInternal(ctx, 10, respectWeeklyCap = true)
                incrementStat(ctx, "stat_dis", 1)
            }
        }

        val curXpCheck = p.getInt("total_xp", 0)
        if (studiedMin >= passReqMin) {
            val nextStreak = p.getInt("streak_days", 0) + 1
            p.edit().putInt("streak_days", nextStreak).apply()
            incrementStat(ctx, "stat_con", 1)
            checkAndUnlockAutoAchievements(ctx)
        } else if (curXpCheck > 0 || studiedMin >= 15) {
            // Grace for brand-new day-0 accounts so they don't immediately hit a penalty lock
            val shields = p.getInt("streak_shields", 0)
            if (shields > 0) {
                p.edit().putInt("streak_shields", shields - 1).apply()
            } else {
                val newXp = (curXpCheck - 60).coerceAtLeast(0)
                val penCount = p.getInt("weekly_penalty_count", 0) + 1
                p.edit()
                    .putInt("total_xp", newXp)
                    .putInt("streak_days", 0)
                    .putBoolean("penalty_active", true)
                    .putInt("penalty_remaining_min", 30)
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
            addXpInternal(ctx, 100, respectWeeklyCap = false)
            val monkBonus = if (getOwnedItems(ctx).contains("title_iron_monk")) 2 else 0
            addCoinsInternal(ctx, 25 + monkBonus)
            incrementStat(ctx, "stat_dis", 2)
        }
    }

    private fun addXpInternal(ctx: Context, delta: Int, respectWeeklyCap: Boolean): Int {
        if (delta == 0) return 0
        val p = prefs(ctx)
        val oldXp = p.getInt("total_xp", 0)
        val oldRank = getRankForXp(oldXp).code
        val weekEarned = p.getInt("weekly_xp_earned", 0)

        // Apply active permanent + temporary title buffs on positive XP gains (still strictly under 780 XP/week cap!)
        val boostedDelta = if (delta > 0) {
            val permPct = getPermanentXpBuffPct(ctx)
            val (tempPct, _, _) = getActiveTempBuff(ctx)
            val totalBonusPct = (permPct + tempPct).coerceAtMost(25)
            delta + ((delta * totalBonusPct) / 100)
        } else delta

        val allowedDelta = if (boostedDelta > 0 && respectWeeklyCap) {
            (WEEKLY_XP_CAP - weekEarned).coerceAtLeast(0).let { boostedDelta.coerceAtMost(it) }
        } else boostedDelta

        val newXp = (oldXp + allowedDelta).coerceAtLeast(0)
        val newWeekEarned = if (allowedDelta > 0) weekEarned + allowedDelta else weekEarned
        p.edit()
            .putInt("total_xp", newXp)
            .putInt("weekly_xp_earned", newWeekEarned)
            .apply()

        val newRankInfo = getRankForXp(newXp)
        if (newRankInfo.code != oldRank && newXp > oldXp) {
            playSystemSound(ctx, SoundKind.RANK_UP)
            val claimedRanks = (p.getStringSet("claimed_rank_bonuses", emptySet()) ?: emptySet()).toMutableSet()
            if (!claimedRanks.contains(newRankInfo.code)) {
                val rankCoinBonus = when (newRankInfo.code) {
                    "D" -> 25
                    "C" -> 40
                    "B" -> 60
                    "A" -> 80
                    "S" -> 150
                    else -> 0
                }
                if (rankCoinBonus > 0) {
                    claimedRanks.add(newRankInfo.code)
                    p.edit().putStringSet("claimed_rank_bonuses", claimedRanks).apply()
                    addCoinsInternal(ctx, rankCoinBonus)
                    NovaSystemUi.showFloatingSystemAlert(
                        ctx.applicationContext,
                        "RANK UP -> ${newRankInfo.label}!",
                        "Congratulations! You reached ${newRankInfo.label} (${newRankInfo.title}) • Milestone Reward: +$rankCoinBonus Coins!",
                        isWarning = false,
                        autoDismissMs = 6200L
                    )
                }
            }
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

        if (UsageTrackerManager.hasUsageAccessPermission(ctx)) {
            val socialMin = queryTodaySocialMinutes(ctx)
            val gameMin = queryWeeklyGameMinutes(ctx)
            p.edit()
                .putInt("today_social_cached_min", socialMin)
                .putInt("weekly_game_cached_min", gameMin)
                .apply()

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

        checkDailyStudyMilestones(ctx)
        tickDungeonWatchdog(ctx)
        checkAndUnlockAutoAchievements(ctx)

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

        // Live Study XP: Every 30 minutes of verified study immediately grants +15 XP!
        if (!p.getBoolean("penalty_active", false)) {
            val xpCarry = p.getInt("live_study_xp_min_carry", 0) + addedMinutes
            if (xpCarry >= 30) {
                val blocks = xpCarry / 30
                p.edit().putInt("live_study_xp_min_carry", xpCarry % 30).apply()
                addXpInternal(ctx, blocks * 15, respectWeeklyCap = true)
            } else {
                p.edit().putInt("live_study_xp_min_carry", xpCarry).apply()
            }
        }
    }

    private fun checkDailyStudyMilestones(ctx: Context) {
        val p = prefs(ctx)
        if (p.getBoolean("penalty_active", false)) return
        val holiday = isHolidayToday(ctx)
        val targetMin = if (holiday) 360 else 240
        val passMin = if (holiday) 252 else 192
        val totalToday = p.getInt("today_app_study_min", 0) +
            p.getInt("today_dungeon_min", 0) +
            p.getInt("today_offline_min", 0)

        val halfTargetMin = (targetMin / 2).coerceAtLeast(60)
        if (totalToday >= halfTargetMin && !p.getBoolean("today_50_coin_claimed", false)) {
            addCoinsInternal(ctx, 3)
            p.edit().putBoolean("today_50_coin_claimed", true).apply()
        }
        if (totalToday >= passMin && !p.getBoolean("today_pass_xp_claimed", false)) {
            addXpInternal(ctx, 30, respectWeeklyCap = true)
            p.edit().putBoolean("today_pass_xp_claimed", true).apply()
            playSystemSound(ctx, SoundKind.CLEAR)
        }
        if (totalToday >= targetMin && !p.getBoolean("today_100_claimed", false)) {
            val coinsEarned = if (holiday) 15 else 10
            addXpInternal(ctx, 30, respectWeeklyCap = true)
            addCoinsInternal(ctx, coinsEarned)
            incrementStat(ctx, "stat_int", 1)
            p.edit().putBoolean("today_100_claimed", true).apply()
            playSystemSound(ctx, SoundKind.CLEAR)
        }
    }

    // ================= STRICT WAKE-UP QUEST (3:50 AM – 7:00 AM ONLY!) =================

    fun isWakeWindowOpenNow(): Boolean {
        val cal = Calendar.getInstance()
        val minsOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return minsOfDay in WAKE_OPEN_MIN_OF_DAY..WAKE_CLOSE_MIN_OF_DAY
    }

    fun getWakeWindowHint(ctx: Context): String {
        val holiday = isHolidayToday(ctx)
        val cal = Calendar.getInstance()
        val mins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return when {
            mins < WAKE_OPEN_MIN_OF_DAY -> "LOCKED — Opens strictly at 3:50 AM (till 7:00 AM)"
            mins > WAKE_CLOSE_MIN_OF_DAY -> "WINDOW CLOSED (7:00 AM passed) — Opens tomorrow at 3:50 AM"
            holiday -> "OPEN NOW (3:50 AM – 7:00 AM) • Holiday full reward active!"
            mins <= (5 * 60 + 30) -> "OPEN NOW (3:50 AM – 5:30 AM) • Full XP + Early Bird active!"
            else -> "OPEN NOW (Late Window till 7:00 AM) • +5 XP check-in"
        }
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
        if (minsOfDay < WAKE_OPEN_MIN_OF_DAY || minsOfDay > WAKE_CLOSE_MIN_OF_DAY) {
            return false to "Wake-Up Quest ONLY works between 3:50 AM and 7:00 AM!"
        }

        val holiday = isHolidayToday(ctx)
        val targetMins = if (holiday) (7 * 60) else (5 * 60 + 30)
        val isEarly = minsOfDay <= (targetMins - 15)
        val onTime = minsOfDay <= targetMins

        p.edit().putBoolean("today_wake_done", true).apply()
        if (onTime) {
            p.edit().putInt("total_early_wakes", p.getInt("total_early_wakes", 0) + 1).apply()
        }
        cancelTodayWakeAlarm(ctx)

        val msg = when {
            isEarly -> {
                val xp = addXpInternal(ctx, 35, respectWeeklyCap = true)
                addCoinsInternal(ctx, 2)
                incrementStat(ctx, "stat_dis", 2)
                playSystemSound(ctx, SoundKind.CLEAR)
                "EARLY BIRD AWAKENING! +$xp XP • +2 Coins • +2 DIS (Alarm auto-cancelled)"
            }
            onTime -> {
                val xp = addXpInternal(ctx, 25, respectWeeklyCap = true)
                addCoinsInternal(ctx, 2)
                incrementStat(ctx, "stat_dis", 1)
                playSystemSound(ctx, SoundKind.CLEAR)
                "WAKE-UP QUEST CLEARED! +$xp XP • +2 Coins • +1 DIS"
            }
            else -> {
                val xp = addXpInternal(ctx, 10, respectWeeklyCap = true)
                playSystemSound(ctx, SoundKind.NOTIFY)
                "Late Check-in logged (+$xp XP). Aim before 5:30 AM tomorrow!"
            }
        }
        checkAndUnlockAutoAchievements(ctx)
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

    // ================= ENTER DUNGEON (5 XP/HOUR, MAX 15/18 XP/DAY + PARENT PAUSE + AWAKE CHECK) =================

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
        return DungeonState(active, paused, pauseReason, liveElapsed, pending, deadline, xpToday, getDungeonDailyXpCap(ctx))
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
        return true to "DUNGEON ENTERED! Lock phone & study. Rate: 15 XP & 3 Coins/hr (max ${getDungeonDailyXpCap(ctx)} XP/day)."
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

        val maxCap = getDungeonDailyXpCap(ctx)
        val rawXp = ((totalMin * DUNGEON_XP_PER_HOUR) / 60).coerceAtLeast(if (totalMin >= 15) 1 else 0)
        val xpAlreadyToday = p.getInt("today_dungeon_xp", 0)
        val remainingCap = (maxCap - xpAlreadyToday).coerceAtLeast(0)
        val grantedDungeonXp = if (p.getBoolean("penalty_active", false)) 0 else rawXp.coerceAtMost(remainingCap)

        val actualAddedXp = if (grantedDungeonXp > 0) addXpInternal(ctx, grantedDungeonXp, respectWeeklyCap = true) else 0
        val prevDunCoins = p.getInt("today_dungeon_coins", 0)
        val rawDunCoins = ((totalMin * DUNGEON_COINS_PER_HOUR) / 60).coerceAtLeast(if (totalMin >= 25) 1 else 0)
        val dunCoinsAdded = rawDunCoins.coerceAtMost((DUNGEON_MAX_COINS_PER_DAY - prevDunCoins).coerceAtLeast(0))
        if (dunCoinsAdded > 0) {
            addCoinsInternal(ctx, dunCoinsAdded)
        }
        val newTodayDungeonMin = p.getInt("today_dungeon_min", 0) + totalMin
        val newWeekStudy = p.getInt("weekly_total_study_min", 0) + totalMin
        val newLifetimeDun = p.getInt("total_lifetime_dungeon_min", 0) + totalMin

        p.edit()
            .putInt("today_dungeon_min", newTodayDungeonMin)
            .putInt("today_dungeon_xp", xpAlreadyToday + actualAddedXp)
            .putInt("today_dungeon_coins", prevDunCoins + dunCoinsAdded)
            .putInt("weekly_total_study_min", newWeekStudy)
            .putInt("total_lifetime_dungeon_min", newLifetimeDun)
            .apply()

        if (totalMin >= 45) {
            incrementStat(ctx, "stat_foc", totalMin / 45)
        }
        applyStudyProgressToPenaltyAndStats(ctx, totalMin)
        checkDailyStudyMilestones(ctx)
        checkAndUnlockAutoAchievements(ctx)
        playSystemSound(ctx, SoundKind.CLEAR)
        notifyStateChanged(ctx)

        val capNote = if (xpAlreadyToday + actualAddedXp >= maxCap) " ($maxCap XP/day Dungeon cap hit)" else ""
        val coinNote = if (dunCoinsAdded > 0) " • +$dunCoinsAdded Coins" else ""
        return true to "DUNGEON CLEARED! +$totalMin min study • +$actualAddedXp XP$coinNote$capNote"
    }

    fun tickDungeonWatchdog(ctx: Context): String? {
        val p = prefs(ctx)
        if (!p.getBoolean("dungeon_active", false)) return null
        if (p.getBoolean("dungeon_paused", false)) return null

        val now = System.currentTimeMillis()
        val startMs = p.getLong("dungeon_run_start_ms", now)
        val runDelta = (now - startMs).coerceAtLeast(0L)
        val awakeTotal = p.getLong("dungeon_awake_accum_ms", 0L) + runDelta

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
        val xp = addXpInternal(ctx, 100, respectWeeklyCap = true)
        val extraBossCoin = if (getOwnedItems(ctx).contains("title_shadow_strategist")) 1 else 0
        val totalCoins = 20 + extraBossCoin
        addCoinsInternal(ctx, totalCoins)
        incrementStat(ctx, "stat_int", 2)
        incrementStat(ctx, "stat_foc", 2)
        p.edit()
            .putBoolean("weekly_boss_done", true)
            .putString("last_boss_title", clean)
            .apply()
        playSystemSound(ctx, SoundKind.RANK_UP)
        notifyStateChanged(ctx)
        return true to "BOSS RAID CONQUERED ($clean)! +$xp XP & +$totalCoins Coins"
    }

    fun getWeeklyReport(ctx: Context): WeeklyReport {
        val snap = getSnapshot(ctx)
        val p = prefs(ctx)
        val weekStudy = p.getInt("weekly_total_study_min", snap.todayTotalStudyMin)
        val penalties = p.getInt("weekly_penalty_count", 0)
        val clean = penalties == 0 && snap.weeklyGameMin <= snap.weeklyGameLimitMin

        val weeksLeft = (snap.daysToBoard / 7.0).coerceAtLeast(1.0)
        val weeklyPace = snap.weeklyXpEarned.coerceAtLeast(1450)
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
            "extra_snowy_pack" -> if (isSnowPackOwned(ctx)) 1 else 0
            "offline_boost" -> if (p.getString("offline_boost_week", "") == wKey) 1 else 0
            "game_pass" -> if (p.getString("game_pass_week", "") == wKey) 1 else 0
            "streak_shield" -> p.getInt("streak_shields", 0).coerceAtLeast(0)
            "mercy_scroll" -> p.getInt("mercy_scrolls", 0).coerceAtLeast(0)
            else -> if (owned.contains(itemId)) 1 else 0
        }
    }

    fun getOwnedCosmeticCount(ctx: Context): Int {
        val owned = getOwnedItems(ctx)
        return SHOP_ITEMS.count { it.isCosmetic && (owned.contains(it.id) || (it.id == "extra_snowy_pack" && isSnowPackOwned(ctx))) }
    }

    fun buyOrEquipShopItem(ctx: Context, itemId: String): Pair<Boolean, String> {
        ensureDayAndWeekRollover(ctx)
        val item = SHOP_ITEMS.firstOrNull { it.id == itemId } ?: return false to "Item not found"
        val p = prefs(ctx)
        val owned = getOwnedItems(ctx).toMutableSet()
        val coins = p.getInt("coins", 0)
        val wKey = weekKey()
        val mKey = monthKey()

        // Extra Snowy Pack already unlocked (or Dev account!) -> toggle Snow White Frost Theme
        if (item.id == "extra_snowy_pack" && isSnowPackOwned(ctx)) {
            return toggleSnowWhiteTheme(ctx)
        }

        // Cosmetic Skin / Title / Name Glow / PFP Anim already owned -> equip directly!
        if (item.isCosmetic && owned.contains(item.id)) {
            when (item.tag) {
                "SKIN" -> {
                    p.edit().putString("equipped_skin", item.id).apply()
                    playSystemSound(ctx, SoundKind.OPEN)
                    backupToFirebaseQuietly(ctx)
                    notifyStateChanged(ctx)
                    return true to "Equipped ${item.name}!"
                }
                "TITLE" -> return equipTitle(ctx, item.id)
                "NAME_GLOW" -> {
                    val cur = p.getString("equipped_name_glow", "") ?: ""
                    val next = if (cur == item.id) "" else item.id
                    p.edit().putString("equipped_name_glow", next).apply()
                    playSystemSound(ctx, SoundKind.OPEN)
                    backupToFirebaseQuietly(ctx)
                    notifyStateChanged(ctx)
                    return true to if (next.isNotBlank()) "Equipped ${item.name}!" else "Name Glow turned off"
                }
                "PFP_ANIM" -> {
                    val cur = p.getString("equipped_pfp_anim", "") ?: ""
                    val next = if (cur == item.id) "" else item.id
                    p.edit().putString("equipped_pfp_anim", next).apply()
                    playSystemSound(ctx, SoundKind.OPEN)
                    backupToFirebaseQuietly(ctx)
                    notifyStateChanged(ctx)
                    return true to if (next.isNotBlank()) "Equipped ${item.name}!" else "PFP Animation turned off"
                }
            }
        }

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

        when (item.id) {
            "offline_boost" -> if (p.getString("offline_boost_week", "") == wKey) return false to "Already active this week (Owned: 1). Resets Monday."
            "game_pass" -> if (p.getString("game_pass_week", "") == wKey) return false to "Already active this week (Owned: 1). Max 1/week!"
            "streak_shield" -> if (p.getInt("streak_shields", 0) >= 1) return false to "Max 1 Streak Shield allowed in bag at a time!"
            "mercy_scroll" -> {
                if (p.getInt("mercy_scrolls", 0) >= 1) return false to "You already hold 1 Mercy Scroll in bag!"
                if (p.getString("mercy_scroll_month", "") == mKey) return false to "Penalty Mercy Scroll can only be bought once per month!"
            }
        }

        if (coins < item.cost) {
            return false to "Need ${item.cost} Coins (You have $coins). Hit 100% study targets to earn!"
        }

        p.edit().putInt("coins", coins - item.cost).apply()

        val msg = when {
            item.id == "extra_snowy_pack" -> {
                owned.add("extra_snowy_pack")
                p.edit()
                    .putStringSet("owned_cosmetics", owned)
                    .putBoolean("extra_snowy_enabled", true)
                    .putBoolean("snow_white_theme_enabled", true)
                    .apply()
                try { WidgetRefreshHelper.refreshAllWidgets(ctx.applicationContext) } catch (_: Throwable) {}
                "Extra Snowy + Snow-White Frost Pack UNLOCKED & Activated on all widgets!"
            }
            item.id == "offline_boost" -> {
                p.edit().putString("offline_boost_week", wKey).apply()
                "Activated +1h Offline Study Quota for this week!"
            }
            item.id == "game_pass" -> {
                p.edit().putString("game_pass_week", wKey).apply()
                "Activated +1h Legal Game Quota (Now 10h this week)!"
            }
            item.id == "streak_shield" -> {
                p.edit().putInt("streak_shields", 1).apply()
                "Streak Shield stored! Will auto-protect your streak once."
            }
            item.id == "mercy_scroll" -> {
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
            item.tag == "TITLE" -> {
                val tDef = TITLES.firstOrNull { it.id == item.id }
                owned.add(item.id)
                p.edit()
                    .putStringSet("owned_cosmetics", owned)
                    .putString("equipped_title_id", item.id)
                    .putString("equipped_title", tDef?.name ?: item.name)
                    .apply()
                if (tDef != null) {
                    activateTempBuff(ctx, tDef.tempBuffPct, 24, "${tDef.name} Unlock Boost")
                }
                "Unlocked & Equipped [${tDef?.name ?: item.name}]! ${tDef?.permExtraNote ?: ""}"
            }
            item.tag == "NAME_GLOW" -> {
                owned.add(item.id)
                p.edit()
                    .putStringSet("owned_cosmetics", owned)
                    .putString("equipped_name_glow", item.id)
                    .apply()
                "Unlocked & Equipped ${item.name} on Leaderboard & Status!"
            }
            item.tag == "PFP_ANIM" -> {
                owned.add(item.id)
                p.edit()
                    .putStringSet("owned_cosmetics", owned)
                    .putString("equipped_pfp_anim", item.id)
                    .apply()
                "Unlocked & Equipped ${item.name} on your Avatar!"
            }
            item.id.startsWith("eff_") -> {
                val ownedEffs = getOwnedEffectIds(ctx).toMutableSet().apply { add(item.id) }
                p.edit()
                    .putStringSet("owned_cosmetics", owned)
                    .putStringSet("owned_widget_effects", ownedEffs)
                    .putString("widget_effect_id", item.id)
                    .putBoolean("extra_snowy_enabled", false)
                    .putBoolean("snow_white_theme_enabled", false)
                    .apply()
                try { WidgetRefreshHelper.refreshAllWidgets(ctx.applicationContext) } catch (_: Throwable) {}
                "Unlocked & Equipped ${item.name}!"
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
                    UsageEvents.Event.ACTIVITY_RESUMED -> activeStarts[pkg] = ev.timeStamp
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
        if (isDeveloperAccount() && FACEBOOK_PACKAGES.contains(pkg)) return false
        return true
    }

    private fun isTrackedGamePackage(pkg: String, installedGamePkgs: Set<String>, ignored: Set<String>): Boolean {
        if (isDeveloperAccount()) {
            return BGMI_ONLY_PACKAGES.contains(pkg)
        }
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
            if (isTrackedSocialPackage(pkg) || isTrackedGamePackage(pkg, installedGames, ignored)) {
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

        val eqTitleId = p.getString("equipped_title_id", "") ?: ""
        val eqTitleDef = TITLES.firstOrNull { it.id == eqTitleId && getOwnedItems(ctx).contains(it.id) }
        val equippedTitle = eqTitleDef?.name ?: p.getString("equipped_title", "")?.takeIf { it.isNotBlank() } ?: rank.title
        val equippedTitleRarity = eqTitleDef?.rarity ?: RarityTier.COMMON
        val equippedTitleIcon = eqTitleDef?.iconKind ?: "sunrise"

        val user = NovaCloudHub.getCurrentUser()
        val playerName = WidgetRefreshHelper.getCustomDisplayName(ctx).ifBlank {
            user?.displayName ?: PrefsManager(ctx).devName.ifBlank { "Player" }
        }
        val daysToBoard = try { PrefsManager(ctx).getDaysUntilExam() } catch (_: Throwable) { 52 }
        val (tempPct, tempRem, tempLbl) = getActiveTempBuff(ctx)
        val ownedSet = getOwnedItems(ctx)
        val ownedTitlesCnt = TITLES.count { ownedSet.contains(it.id) }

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
            equippedTitleId = eqTitleDef?.id ?: "",
            equippedTitle = equippedTitle,
            equippedTitleRarity = equippedTitleRarity,
            equippedTitleIcon = equippedTitleIcon,
            equippedSkin = getEquippedSkin(ctx),
            isHolidayToday = holiday,
            isSundayAuto = isTodaySunday(),
            wakeTargetLabel = if (holiday) "7:00 AM" else "5:30 AM",
            wakeDoneToday = p.getBoolean("today_wake_done", false),
            wakeWindowOpenNow = isWakeWindowOpenNow(),
            wakeWindowHint = getWakeWindowHint(ctx),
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
            daysToBoard = daysToBoard,
            dailyQuizQuest = getTodayRandomQuizQuest(ctx),
            linkedUidShort = resolveTrackedUserId(ctx).take(8).uppercase(Locale.ENGLISH),
            todayQuizDone = p.getBoolean("today_quiz_done", false),
            todayQuizScore = p.getInt("today_quiz_score", 0),
            todayQuizTotal = p.getInt("today_quiz_total", 10),
            todayQuizSubject = p.getString("today_quiz_subject", "") ?: "",
            totalQuiz80Passes = p.getInt("total_quiz_80_passes", 0),
            totalQuiz85Mastery = p.getInt("total_quiz_85_mastery", 0),
            snowPackOwned = isSnowPackOwned(ctx),
            extraSnowyActive = isExtraSnowyEnabled(ctx),
            snowWhiteThemeActive = isSnowWhiteThemeEnabled(ctx),
            permXpBuffPct = getPermanentXpBuffPct(ctx),
            tempBuffPct = tempPct,
            tempBuffRemainingMs = tempRem,
            tempBuffLabel = tempLbl,
            ownedTitlesCount = ownedTitlesCnt,
            totalTitlesCount = TITLES.size,
            equippedNameGlowId = getEffectiveNameGlowId(ctx),
            equippedPfpAnimId = p.getString("equipped_pfp_anim", "") ?: "",
            weeklyTop1Active = isWeeklyTop1Active(ctx),
            weeklyTop1RemainingMs = (p.getLong("weekly_top1_until_ms", 0L) - System.currentTimeMillis()).coerceAtLeast(0L),
            activeWidgetEffectId = getActiveWidgetEffectId(ctx),
            customEffectPhotoUri = getCustomEffectPhotoUri(ctx, getActiveWidgetEffectId(ctx))
        )
    }

    fun formatMinShort(mins: Int): String {
        val m = mins.coerceAtLeast(0)
        val h = m / 60
        val rem = m % 60
        return if (h > 0) "${h}h ${rem}m" else "${rem}m"
    }

    fun formatHoursRemaining(ms: Long): String {
        val totalMin = (ms / 60_000L).toInt().coerceAtLeast(0)
        val h = totalMin / 60
        val m = totalMin % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    fun isWeeklyTop1Active(ctx: Context): Boolean {
        return prefs(ctx).getLong("weekly_top1_until_ms", 0L) > System.currentTimeMillis()
    }

    fun getEffectiveNameGlowId(ctx: Context): String {
        val p = prefs(ctx)
        val manual = p.getString("equipped_name_glow", "") ?: ""
        if (manual.isNotBlank()) return manual
        if (isWeeklyTop1Active(ctx)) return "glow_top1_gold"
        return ""
    }

    fun claimWeeklyTop1RewardIfEligible(ctx: Context, topUid: String): String? {
        val myUid = resolveTrackedUserId(ctx)
        if (myUid.isBlank() || topUid != myUid) return null
        val p = prefs(ctx)
        val wKey = weekKey()
        if (p.getString("weekly_top1_claimed_week", "") == wKey) return null
        val myWeeklyXp = p.getInt("weekly_xp_earned", 0)
        if (myWeeklyXp < 50) return null

        val sevenDaysMs = 7L * 24L * 3_600_000L
        p.edit()
            .putString("weekly_top1_claimed_week", wKey)
            .putLong("weekly_top1_until_ms", System.currentTimeMillis() + sevenDaysMs)
            .apply()
        activateTempBuff(ctx, 10, 24 * 7, "#1 Weekly Monarch (+10% XP)")
        addCoinsInternal(ctx, 20)
        playSystemSound(ctx, SoundKind.RANK_UP)
        backupToFirebaseQuietly(ctx)
        notifyStateChanged(ctx)
        return "WEEKLY #1 CROWNED! Unlocked FREE #1 Gold Name Glow (7d) + 10% XP Buff (7d) + 20 Coins!"
    }


    // ================= ADMIN COIN MANAGER (SELF + ANY USER + AUTO-CREDIT LISTENER) =================

    fun adminAdjustOwnCoins(ctx: Context, delta: Int, note: String = "Admin Adjustment"): Pair<Boolean, String> {
        if (!isDeveloperAccount()) return false to "Admin access only!"
        if (delta == 0) return false to "Enter a non-zero coin amount."
        ensureDayAndWeekRollover(ctx)
        addCoinsInternal(ctx, delta)
        val newBal = prefs(ctx).getInt("coins", 0)
        playSystemSound(ctx, if (delta > 0) SoundKind.RANK_UP else SoundKind.NOTIFY)
        backupToFirebaseQuietly(ctx)
        notifyStateChanged(ctx)
        val sign = if (delta > 0) "+$delta" else "$delta"
        val cleanNote = note.trim().ifBlank { "Admin Vault Update" }
        return true to "$sign Coins applied ($cleanNote)! New Balance: $newBal C"
    }

    fun adminFetchRegisteredUsers(ctx: Context, onResult: (List<RegisteredUserSummary>) -> Unit) {
        if (!isDeveloperAccount()) {
            mainHandler.post { onResult(emptyList()) }
            return
        }
        try {
            FirebaseDatabase.getInstance().getReference("system_profiles").get()
                .addOnSuccessListener { snap ->
                    val list = mutableListOf<RegisteredUserSummary>()
                    snap.children.forEach { ch ->
                        val uid = ch.key ?: return@forEach
                        val name = ch.child("playerName").getValue(String::class.java)?.takeIf { it.isNotBlank() } ?: "Student"
                        val rCode = ch.child("rankCode").getValue(String::class.java)?.takeIf { it.isNotBlank() } ?: "E"
                        val xp = (ch.child("totalXp").getValue(Long::class.java) ?: 0L).toInt()
                        val coins = (ch.child("coins").getValue(Long::class.java) ?: 0L).toInt()
                        list.add(RegisteredUserSummary(uid, name, rCode, xp, coins))
                    }
                    val sorted = list.sortedByDescending { it.totalXp }
                    mainHandler.post { onResult(sorted) }
                }
                .addOnFailureListener {
                    mainHandler.post { onResult(emptyList()) }
                }
        } catch (_: Throwable) {
            mainHandler.post { onResult(emptyList()) }
        }
    }

    fun adminSendCoinsToUser(
        ctx: Context,
        targetUid: String,
        amount: Int,
        note: String,
        onDone: (Boolean, String) -> Unit
    ) {
        if (!isDeveloperAccount()) {
            onDone(false, "Admin access only!")
            return
        }
        val cleanUid = targetUid.trim()
        if (cleanUid.length < 4) {
            onDone(false, "Select a user or enter a valid UID.")
            return
        }
        if (amount == 0) {
            onDone(false, "Coin amount cannot be 0.")
            return
        }
        val cleanNote = note.trim().ifBlank { if (amount > 0) "Reward from Admin" else "Admin Balance Adjustment" }
        val myUid = resolveTrackedUserId(ctx)
        if (cleanUid == myUid) {
            val (ok, msg) = adminAdjustOwnCoins(ctx, amount, cleanNote)
            onDone(ok, msg)
            return
        }

        val giftId = "gift_${System.currentTimeMillis().toString(36)}"
        val payload = hashMapOf<String, Any>(
            "amount" to amount,
            "note" to cleanNote,
            "sender" to "Admin",
            "ts" to System.currentTimeMillis(),
            "claimed" to false
        )
        try {
            FirebaseDatabase.getInstance()
                .getReference("system_coin_gifts")
                .child(cleanUid)
                .child(giftId)
                .setValue(payload)
                .addOnSuccessListener {
                    val sign = if (amount > 0) "+$amount" else "$amount"
                    mainHandler.post {
                        onDone(true, "Sent $sign Coins to user (${cleanUid.take(8)})! Will auto-credit on their app.")
                    }
                }
                .addOnFailureListener { e ->
                    mainHandler.post { onDone(false, "Failed to send coins: ${e.message}") }
                }
        } catch (t: Throwable) {
            onDone(false, "Firebase error: ${t.message}")
        }
    }

    fun startListeningForAdminCoinGifts(ctx: Context) {
        val appCtx = ctx.applicationContext
        val uid = NovaCloudHub.getCurrentUser()?.uid?.trim().orEmpty()
        if (uid.isBlank()) return
        if (coinGiftWatchUid == uid && coinGiftListener != null) return

        stopListeningForAdminCoinGifts()
        try {
            val ref = FirebaseDatabase.getInstance()
                .getReference("system_coin_gifts")
                .child(uid)
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) return
                    var totalAdded = 0
                    var lastNote = ""
                    val claimedKeys = mutableListOf<String>()
                    snapshot.children.forEach { ch ->
                        val gKey = ch.key ?: return@forEach
                        val claimed = ch.child("claimed").getValue(Boolean::class.java) ?: false
                        if (claimed) return@forEach
                        val amt = (ch.child("amount").getValue(Long::class.java) ?: 0L).toInt()
                        val note = ch.child("note").getValue(String::class.java) ?: "Admin Reward"
                        if (amt != 0) {
                            totalAdded += amt
                            lastNote = note
                        }
                        claimedKeys.add(gKey)
                    }
                    if (claimedKeys.isNotEmpty()) {
                        for (k in claimedKeys) {
                            ref.child(k).child("claimed").setValue(true)
                        }
                        if (totalAdded != 0) {
                            addCoinsInternal(appCtx, totalAdded)
                            backupToFirebaseQuietly(appCtx)
                            notifyStateChanged(appCtx)
                            val sign = if (totalAdded > 0) "+$totalAdded" else "$totalAdded"
                            val bal = prefs(appCtx).getInt("coins", 0)
                            val msg = "$sign Coins credited ($lastNote) • Balance: $bal C"
                            NovaSystemUi.showFloatingSystemAlert(
                                appCtx,
                                if (totalAdded > 0) "ADMIN GIFT RECEIVED!" else "COIN BALANCE UPDATED",
                                msg,
                                isWarning = totalAdded < 0,
                                autoDismissMs = 6000L
                            )
                            postQuizResultSystemNotification(appCtx, "[SYSTEM] COIN WALLET", msg)
                        }
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            ref.addValueEventListener(listener)
            coinGiftRef = ref
            coinGiftListener = listener
            coinGiftWatchUid = uid
        } catch (_: Throwable) {
        }
    }

    fun stopListeningForAdminCoinGifts() {
        try {
            val l = coinGiftListener
            if (l != null) coinGiftRef?.removeEventListener(l)
        } catch (_: Throwable) {
        }
        coinGiftListener = null
        coinGiftRef = null
        coinGiftWatchUid = ""
    }

    fun backupToFirebaseQuietly(ctx: Context) {
        val uid = NovaCloudHub.getCurrentUser()?.uid ?: return
        ioExecutor.execute {
            try {
                val p = prefs(ctx)
                val user = NovaCloudHub.getCurrentUser()
                val pName = WidgetRefreshHelper.getCustomDisplayName(ctx).ifBlank {
                    user?.displayName ?: PrefsManager(ctx).devName.ifBlank { "Player" }
                }
                val totalXp = p.getInt("total_xp", 0)
                val weeklyXp = p.getInt("weekly_xp_earned", 0)
                val participated = weeklyXp > 0 || p.getBoolean("today_quiz_done", false) || p.getInt("today_total_study_min", 0) > 0
                val map = hashMapOf<String, Any>(
                    "playerName" to pName,
                    "rankCode" to getRankForXp(totalXp).code,
                    "totalXp" to totalXp,
                    "weeklyXp" to weeklyXp,
                    "weekKey" to weekKey(),
                    "participated" to participated,
                    "coins" to p.getInt("coins", 0),
                    "streakDays" to p.getInt("streak_days", 0),
                    "streakShields" to p.getInt("streak_shields", 0),
                    "statInt" to p.getInt("stat_int", 10),
                    "statFoc" to p.getInt("stat_foc", 10),
                    "statDis" to p.getInt("stat_dis", 10),
                    "statCon" to p.getInt("stat_con", 10),
                    "equippedSkin" to (p.getString("equipped_skin", "skin_blue") ?: "skin_blue"),
                    "equippedTitle" to (p.getString("equipped_title", "") ?: ""),
                    "equippedTitleId" to (p.getString("equipped_title_id", "") ?: ""),
                    "equippedNameGlow" to getEffectiveNameGlowId(ctx),
                    "equippedPfpAnim" to (p.getString("equipped_pfp_anim", "") ?: ""),
                    "ownedCsv" to getOwnedItems(ctx).joinToString(","),
                    "updatedAtMs" to System.currentTimeMillis()
                )
                FirebaseDatabase.getInstance().getReference("system_profiles").child(uid).updateChildren(map)
            } catch (_: Throwable) {
            }
        }
    }

    // ================= WEEKLY HUNTER LEADERBOARD + BOTS + ADMIN VISIBILITY CONTROL =================

    fun fetchWeeklyLeaderboard(
        ctx: Context,
        onResult: (List<LeaderboardEntry>, Boolean) -> Unit
    ) {
        val myUid = resolveTrackedUserId(ctx)
        val isAdmin = isDeveloperAccount()
        val curWeek = weekKey()
        val db = try { FirebaseDatabase.getInstance() } catch (_: Throwable) {
            onResult(emptyList(), true); return
        }

        // Push latest local stats first so current user is always fresh
        backupToFirebaseQuietly(ctx)

        db.getReference("system_leaderboard_config").get().addOnCompleteListener { cfgTask ->
            val botsEnabled = cfgTask.result?.child("botsEnabled")?.getValue(Boolean::class.java) ?: true

            db.getReference("system_leaderboard_hidden").get().addOnCompleteListener { hidTask ->
                val hiddenSet = HashSet<String>()
                hidTask.result?.children?.forEach { ch ->
                    val k = ch.key
                    val v = ch.getValue(Boolean::class.java) ?: false
                    if (!k.isNullOrBlank() && v) hiddenSet.add(k)
                }

                db.getReference("system_profiles").get().addOnCompleteListener { profTask ->
                    val rows = mutableListOf<LeaderboardEntry>()
                    profTask.result?.children?.forEach { ch ->
                        val uId = ch.key ?: return@forEach
                        val pWeek = ch.child("weekKey").getValue(String::class.java) ?: ""
                        val wXp = if (pWeek == curWeek || pWeek.isBlank()) {
                            (ch.child("weeklyXp").getValue(Long::class.java) ?: 0L).toInt()
                        } else 0
                        val tXp = (ch.child("totalXp").getValue(Long::class.java) ?: 0L).toInt()
                        val part = ch.child("participated").getValue(Boolean::class.java) ?: (wXp > 0)
                        // Strict participation rule: ONLY users who participated in Quiz or System this week!
                        if (!part && wXp <= 0) return@forEach

                        val isHid = hiddenSet.contains(uId)
                        if (isHid && !isAdmin) return@forEach

                        val name = ch.child("playerName").getValue(String::class.java)?.takeIf { it.isNotBlank() } ?: "Hunter"
                        val rCode = ch.child("rankCode").getValue(String::class.java)?.takeIf { it.isNotBlank() } ?: getRankForXp(tXp).code
                        val streak = (ch.child("streakDays").getValue(Long::class.java) ?: 0L).toInt()
                        val glow = ch.child("equippedNameGlow").getValue(String::class.java) ?: ""
                        val pfp = ch.child("equippedPfpAnim").getValue(String::class.java) ?: ""

                        rows.add(
                            LeaderboardEntry(
                                uid = uId,
                                name = name,
                                rankCode = rCode,
                                weeklyXp = wXp,
                                totalXp = tXp,
                                streakDays = streak,
                                nameGlowId = glow,
                                pfpAnimId = pfp,
                                isBot = false,
                                isHidden = isHid,
                                isCurrentUser = (uId == myUid),
                                isWeeklyTop1 = false
                            )
                        )
                    }

                    db.getReference("system_leaderboard_bots").get().addOnCompleteListener { botTask ->
                        if (botsEnabled) {
                            botTask.result?.children?.forEach { bCh ->
                                val bId = bCh.key ?: return@forEach
                                val bName = bCh.child("name").getValue(String::class.java)?.takeIf { it.isNotBlank() } ?: return@forEach
                                val bWxp = (bCh.child("weeklyXp").getValue(Long::class.java) ?: 0L).toInt()
                                val bTxp = (bCh.child("totalXp").getValue(Long::class.java) ?: (bWxp * 3L)).toInt()
                                val bGlow = bCh.child("nameGlowId").getValue(String::class.java) ?: ""
                                val bPfp = bCh.child("pfpAnimId").getValue(String::class.java) ?: ""
                                val bStreak = (bCh.child("streakDays").getValue(Long::class.java) ?: 3L).toInt()
                                rows.add(
                                    LeaderboardEntry(
                                        uid = bId,
                                        name = bName,
                                        rankCode = getRankForXp(bTxp).code,
                                        weeklyXp = bWxp,
                                        totalXp = bTxp,
                                        streakDays = bStreak,
                                        nameGlowId = bGlow,
                                        pfpAnimId = bPfp,
                                        isBot = true,
                                        isHidden = false,
                                        isCurrentUser = false,
                                        isWeeklyTop1 = false
                                    )
                                )
                            }
                        }

                        val visibleSorted = rows.filter { !it.isHidden }.sortedWith(
                            compareByDescending<LeaderboardEntry> { it.weeklyXp }.thenByDescending { it.totalXp }
                        ).mapIndexed { idx, e ->
                            if (idx == 0) e.copy(isWeeklyTop1 = true, nameGlowId = e.nameGlowId.ifBlank { "glow_top1_gold" }) else e
                        }
                        val hiddenRows = rows.filter { it.isHidden }.sortedByDescending { it.weeklyXp }
                        val finalRows = visibleSorted + hiddenRows

                        // Auto-grant Weekly #1 reward if current user is #1!
                        visibleSorted.firstOrNull()?.let { top ->
                            if (top.isCurrentUser) {
                                val rewardMsg = claimWeeklyTop1RewardIfEligible(ctx, top.uid)
                                if (rewardMsg != null) {
                                    NovaSystemUi.showFloatingSystemAlert(ctx, "WEEKLY #1 MONARCH!", rewardMsg, isWarning = false, autoDismissMs = 6500L)
                                }
                            }
                        }

                        mainHandler.post { onResult(finalRows, botsEnabled) }
                    }
                }
            }
        }
    }

    fun setLeaderboardUserHidden(ctx: Context, targetUid: String, hidden: Boolean, onDone: (Boolean, String) -> Unit) {
        if (!isDeveloperAccount()) { onDone(false, "Admin only!"); return }
        try {
            val ref = FirebaseDatabase.getInstance().getReference("system_leaderboard_hidden").child(targetUid)
            val task = if (hidden) ref.setValue(true) else ref.removeValue()
            task.addOnSuccessListener {
                onDone(true, if (hidden) "User hidden from Leaderboard!" else "User restored to Leaderboard!")
            }.addOnFailureListener {
                onDone(false, "Failed to update visibility.")
            }
        } catch (_: Throwable) {
            onDone(false, "Firebase unavailable.")
        }
    }

    fun setLeaderboardBotsEnabled(ctx: Context, enabled: Boolean, onDone: (Boolean, String) -> Unit) {
        if (!isDeveloperAccount()) { onDone(false, "Admin only!"); return }
        try {
            FirebaseDatabase.getInstance().getReference("system_leaderboard_config").child("botsEnabled")
                .setValue(enabled)
                .addOnSuccessListener {
                    onDone(true, if (enabled) "Leaderboard Bots ENABLED!" else "All Leaderboard Bots HIDDEN!")
                }
                .addOnFailureListener { onDone(false, "Failed to update bot toggle.") }
        } catch (_: Throwable) {
            onDone(false, "Firebase unavailable.")
        }
    }

    fun addOrUpdateLeaderboardBot(ctx: Context, name: String, weeklyXp: Int, onDone: (Boolean, String) -> Unit) {
        if (!isDeveloperAccount()) { onDone(false, "Admin only!"); return }
        val clean = name.trim()
        if (clean.length < 2) { onDone(false, "Enter a valid Bot name."); return }
        val botId = "bot_${System.currentTimeMillis().toString(36)}"
        val safeXp = weeklyXp.coerceIn(10, WEEKLY_XP_CAP)
        val payload = hashMapOf<String, Any>(
            "name" to clean,
            "weeklyXp" to safeXp,
            "totalXp" to (safeXp * 4),
            "streakDays" to (2..9).random(),
            "nameGlowId" to if (safeXp >= 250) "glow_cyan" else "",
            "pfpAnimId" to if (safeXp >= 200) "pfp_halo_cyan" else ""
        )
        try {
            FirebaseDatabase.getInstance().getReference("system_leaderboard_bots").child(botId)
                .setValue(payload)
                .addOnSuccessListener { onDone(true, "Added Bot '$clean' ($safeXp XP)!") }
                .addOnFailureListener { onDone(false, "Failed to add bot.") }
        } catch (_: Throwable) {
            onDone(false, "Firebase unavailable.")
        }
    }

    fun deleteLeaderboardBot(ctx: Context, botId: String, onDone: (Boolean, String) -> Unit) {
        if (!isDeveloperAccount()) { onDone(false, "Admin only!"); return }
        try {
            FirebaseDatabase.getInstance().getReference("system_leaderboard_bots").child(botId)
                .removeValue()
                .addOnSuccessListener { onDone(true, "Bot removed from Leaderboard!") }
                .addOnFailureListener { onDone(false, "Failed to delete bot.") }
        } catch (_: Throwable) {
            onDone(false, "Firebase unavailable.")
        }
    }

    fun seedDefaultLeaderboardBots(ctx: Context, onDone: (Boolean, String) -> Unit) {
        if (!isDeveloperAccount()) { onDone(false, "Admin only!"); return }
        val defaults = mapOf(
            "bot_aarav" to mapOf("name" to "Aarav Sharma", "weeklyXp" to 285, "totalXp" to 1140, "streakDays" to 6, "nameGlowId" to "glow_cyan", "pfpAnimId" to "pfp_halo_cyan"),
            "bot_rohit" to mapOf("name" to "Rohit Verma", "weeklyXp" to 210, "totalXp" to 890, "streakDays" to 5, "nameGlowId" to "glow_violet", "pfpAnimId" to ""),
            "bot_ananya" to mapOf("name" to "Ananya Tiwari", "weeklyXp" to 165, "totalXp" to 720, "streakDays" to 4, "nameGlowId" to "", "pfpAnimId" to "pfp_halo_frost"),
            "bot_kabir" to mapOf("name" to "Kabir Singh", "weeklyXp" to 120, "totalXp" to 540, "streakDays" to 3, "nameGlowId" to "", "pfpAnimId" to ""),
            "bot_priya" to mapOf("name" to "Priya Yadav", "weeklyXp" to 85, "totalXp" to 380, "streakDays" to 2, "nameGlowId" to "", "pfpAnimId" to "")
        )
        try {
            val db = FirebaseDatabase.getInstance()
            db.getReference("system_leaderboard_config").child("botsEnabled").setValue(true)
            db.getReference("system_leaderboard_bots").updateChildren(defaults)
                .addOnSuccessListener { onDone(true, "Seeded 5 active Bots on Leaderboard!") }
                .addOnFailureListener { onDone(false, "Failed to seed bots.") }
        } catch (_: Throwable) {
            onDone(false, "Firebase unavailable.")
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
                        val ownedCsv = snap.child("ownedCsv").getValue(String::class.java) ?: ""
                        val restoredOwned = ownedCsv.split(",").filter { it.isNotBlank() }.toMutableSet().apply { add("skin_blue") }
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
                            .putString("equipped_title_id", snap.child("equippedTitleId").getValue(String::class.java) ?: "")
                            .putStringSet("owned_cosmetics", restoredOwned)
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
                .setContentTitle("[SYSTEM] WAKE-UP QUEST OPEN ($targetStr)")
                .setContentText("Window open 3:50 AM – 7:00 AM! Tap now & verify to claim +15 XP.")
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

    // ================= 4x2 POLISHED SOLO LEVELING WIDGET (EXACT CENTERED 'E', ZERO OVERLAP, SNOW WHITE & EXTRA SNOWY!) =================

    private fun drawCrystalSnowflake(c: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        for (i in 0 until 6) {
            val ang = (PI / 3.0) * i - PI / 2.0
            val ex = cx + (radius * cos(ang)).toFloat()
            val ey = cy + (radius * sin(ang)).toFloat()
            c.drawLine(cx, cy, ex, ey, paint)
            val midX = cx + (radius * 0.60f * cos(ang)).toFloat()
            val midY = cy + (radius * 0.60f * sin(ang)).toFloat()
            val brLen = radius * 0.34f
            for (side in intArrayOf(-1, 1)) {
                val bAng = ang + side * (PI / 4.2)
                c.drawLine(
                    midX, midY,
                    midX + (brLen * cos(bAng)).toFloat(),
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

        val effId = getActiveWidgetEffectId(ctx)
        val isWhite = (effId == "snow_white_frost" || snap.snowWhiteThemeActive) && !snap.penaltyActive
        val isSnowBasic = effId == "snow_free" || effId == "extra_snow_drifts"
        val isExtraSnow = effId == "extra_snow_drifts"
        val isMythicEquipped = snap.equippedTitleRarity == RarityTier.MYTHIC && !snap.penaltyActive

        val accentHex = when {
            snap.penaltyActive -> "#EF4444"
            isMythicEquipped -> "#FDE047"
            isWhite -> "#0284C7"
            else -> snap.equippedSkin.primaryHex
        }
        val secHex = when {
            snap.penaltyActive -> "#FB7185"
            isMythicEquipped -> "#EF4444"
            isWhite -> "#38BDF8"
            else -> snap.equippedSkin.secondaryHex
        }
        val accent = Color.parseColor(accentHex)
        val sec = Color.parseColor(secHex)
        val gold = Color.parseColor(if (isWhite) "#B45309" else "#FDE047")
        val textPrimary = if (isWhite) Color.parseColor("#0B1E3D") else Color.WHITE
        val textSub = if (isWhite) Color.parseColor("#334155") else Color.parseColor("#CBD5E1")
        val textMuted = if (isWhite) Color.parseColor("#475569") else Color.parseColor("#94A3B8")

        val outerRect = RectF(10f, 10f, w - 10f, h - 10f)
        val cardPath = buildChamferPath(outerRect, 30f)

        // 1. Backdrop Gradient (Snow-White Translucent Frost OR Obsidian Hologram)
        c.drawPath(cardPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = if (isWhite) {
                LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(Color.parseColor("#EEF8FCFF"), Color.parseColor("#E6E6F4FF"), Color.parseColor("#ECDBEFFE")),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
            } else {
                val bgTopHex = if (snap.penaltyActive) "#2B0814" else snap.equippedSkin.bgTopHex
                val bgBotHex = if (snap.penaltyActive) "#0C0207" else snap.equippedSkin.bgBotHex
                LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(Color.parseColor(bgTopHex), Color.parseColor("#040D1E"), Color.parseColor(bgBotHex)),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        })

        c.save()
        c.clipPath(cardPath)

        // 2. Ambient Rank Aura (left) + Winter Frost Top Cap (strictly background — ZERO text overlap!)
        c.drawCircle(124f, 148f, 185f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                124f, 148f, 185f,
                Color.argb(if (isWhite) 52 else 85, Color.red(accent), Color.green(accent), Color.blue(accent)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        })

        // Top Frost Mist
        c.drawRect(RectF(10f, 10f, w - 10f, if (isExtraSnow) 72f else 54f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 10f, 0f, if (isExtraSnow) 72f else 54f,
                Color.argb(if (isExtraSnow) 95 else 48, 224, 242, 254),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        })

        // Extra Snowy Fluffy Snowdrift + Hanging Icicles along top rim!
        if (isExtraSnow) {
            val snowCap = Path().apply {
                moveTo(10f, 10f); lineTo(w - 10f, 10f); lineTo(w - 10f, 24f)
                cubicTo(w * 0.78f, 34f, w * 0.60f, 18f, w * 0.42f, 30f)
                cubicTo(w * 0.25f, 38f, w * 0.12f, 20f, 10f, 28f)
                close()
            }
            c.drawPath(snowCap, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 10f, 0f, 36f, Color.argb(230, 255, 255, 255), Color.argb(90, 186, 230, 253), Shader.TileMode.CLAMP)
            })
            val icicleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(175, 224, 242, 254) }
            val icicleXs = floatArrayOf(46f, 206f, 456f, 668f, 842f)
            for (ix in icicleXs) {
                val ic = Path().apply {
                    moveTo(ix - 6f, 22f); lineTo(ix + 6f, 22f); lineTo(ix, 40f); close()
                }
                c.drawPath(ic, icicleP)
            }
        }

        if (isSnowBasic || isExtraSnow) {
            val crystalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.0f
                strokeCap = Paint.Cap.ROUND
                color = if (isWhite) Color.argb(120, 2, 132, 199) else Color.argb(if (isExtraSnow) 145 else 105, 224, 242, 254)
            }
            drawCrystalSnowflake(c, 456f, 52f, 11f, crystalPaint)
            drawCrystalSnowflake(c, 818f, 136f, 15f, crystalPaint)
            drawCrystalSnowflake(c, 58f, 212f, 11f, crystalPaint)
            if (isExtraSnow) {
                drawCrystalSnowflake(c, 742f, 166f, 10f, crystalPaint)
                drawCrystalSnowflake(c, 558f, 344f, 11f, crystalPaint)
            }
        } else if (effId == "eff_cyber_grid") {
            val gP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f; color = Color.argb(46, 0, 229, 255) }
            var gx = 240f
            while (gx < w - 40f) { c.drawLine(gx, 24f, gx, h - 24f, gP); gx += 56f }
        } else if (effId == "eff_aurora_wave") {
            c.drawCircle(w * 0.68f, 44f, 175f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(w * 0.68f, 44f, 175f, Color.argb(85, 56, 189, 248), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            c.drawCircle(w * 0.84f, 220f, 140f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(w * 0.84f, 220f, 140f, Color.argb(70, 168, 85, 247), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
        } else if (effId == "eff_frost_shard") {
            val sP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.0f; color = Color.argb(120, 186, 230, 253) }
            drawCrystalSnowflake(c, 460f, 54f, 12f, sP)
            drawCrystalSnowflake(c, 816f, 138f, 14f, sP)
        } else if (effId == "eff_monarch_spark") {
            val spP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(185, 253, 224, 71) }
            for ((sx0, sy0, sr0) in listOf(Triple(462f, 54f, 4.5f), Triple(816f, 138f, 5.5f), Triple(740f, 174f, 4f), Triple(562f, 342f, 4.5f), Triple(640f, 96f, 3.5f))) {
                c.drawCircle(sx0, sy0, sr0, spP)
            }
        } else if (effId == "eff_shadow_mist") {
            c.drawCircle(w * 0.72f, 150f, 180f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(w * 0.72f, 150f, 180f, Color.argb(82, 192, 132, 252), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
        } else if (effId == "eff_crimson_pulse") {
            c.drawCircle(w * 0.76f, 80f, 165f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(w * 0.76f, 80f, 165f, Color.argb(85, 251, 113, 133), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
        }

        val scanPaint = Paint().apply {
            color = if (isWhite) Color.argb(14, 2, 132, 199) else Color.argb(14, 125, 211, 252)
            strokeWidth = 1.4f
        }
        var sy = 26f
        while (sy < h - 18f) {
            c.drawLine(16f, sy, w - 16f, sy, scanPaint)
            sy += 14f
        }
        c.restore()

        // 3. Double Chamfered Border (Mythic gets Yellow+Red fire border!)
        c.drawPath(cardPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.4f
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), accent, sec, Shader.TileMode.CLAMP)
        })
        c.drawPath(buildChamferPath(RectF(21f, 21f, w - 21f, h - 21f), 24f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent))
        })

        // 4. LEFT RANK CREST — EXACT CENTERED 'E' + CLEAN 'RANK' SUBLABEL (ZERO COLLISION!)
        val rx = 122f
        val ry = 148f
        val xpSpan = (snap.rank.nextXp - snap.rank.minXp).coerceAtLeast(1)
        val xpFrac = ((snap.totalXp - snap.rank.minXp).toFloat() / xpSpan.toFloat()).coerceIn(0f, 1f)

        val ringRect = RectF(rx - 84f, ry - 84f, rx + 84f, ry + 84f)
        c.drawArc(ringRect, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7f
            color = if (isWhite) Color.argb(45, 15, 23, 42) else Color.argb(55, 148, 163, 184)
        })
        c.drawArc(ringRect, -90f, (360f * xpFrac).coerceAtLeast(16f), false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7.5f
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(ringRect.left, ringRect.top, ringRect.right, ringRect.bottom, accent, sec, Shader.TileMode.CLAMP)
        })

        val rr = 66f
        val hexPath = Path()
        for (i in 0..5) {
            val ang = (PI / 3.0) * i - (PI / 2.0)
            val px = rx + (rr * cos(ang)).toFloat()
            val py = ry + (rr * sin(ang)).toFloat()
            if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
        }
        hexPath.close()
        c.drawPath(hexPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = if (isWhite) {
                LinearGradient(rx, ry - rr, rx, ry + rr, Color.parseColor("#FF0B2545"), Color.parseColor("#FF164E63"), Shader.TileMode.CLAMP)
            } else {
                LinearGradient(rx, ry - rr, rx, ry + rr, Color.argb(128, Color.red(accent), Color.green(accent), Color.blue(accent)), Color.parseColor("#E6041024"), Shader.TileMode.CLAMP)
            }
        })
        c.drawPath(hexPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.6f
            color = Color.parseColor("#E0F2FE")
        })

        // Exact FontMetrics-centered Rank Letter slightly above center, leaving clean room for RANK below
        val rankLetterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 62f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(10f, 0f, 0f, accent)
        }
        val fmL = rankLetterPaint.fontMetrics
        val letterCenterY = ry - 8f
        val letterBaseline = letterCenterY - (fmL.ascent + fmL.descent) / 2f
        c.drawText(snap.rank.code, rx, letterBaseline, rankLetterPaint)

        val rankSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FDE047")
            textSize = 15.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.16f
        }
        val fmS = rankSubPaint.fontMetrics
        val subCenterY = ry + 33f
        c.drawText("RANK", rx, subCenterY - (fmS.ascent + fmS.descent) / 2f, rankSubPaint)

        // 5. TOP HUD ROW: [THE SYSTEM] + CLEAN 52D PILL + CLEAN COINS PILL
        val headerTag = if (snap.penaltyActive) "[ ! PENALTY ZONE ]" else "[ THE SYSTEM ]"
        c.drawText(headerTag, 228f, 64f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 21f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.08f
        })

        val daysPill = RectF(492f, 37f, 666f, 75f)
        c.drawRoundRect(daysPill, 19f, 19f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isWhite) Color.parseColor("#DBEAFE") else Color.argb(65, 56, 189, 248)
        })
        c.drawRoundRect(daysPill, 19f, 19f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.8f; color = accent
        })
        val daysTextP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isWhite) Color.parseColor("#0C4A6E") else Color.parseColor("#E0F2FE")
            textSize = 17f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val fmD = daysTextP.fontMetrics
        c.drawText("${snap.daysToBoard}D TO BOARD", daysPill.centerX(), daysPill.centerY() - (fmD.ascent + fmD.descent) / 2f, daysTextP)

        val coinPill = RectF(680f, 37f, w - 38f, 75f)
        c.drawRoundRect(coinPill, 19f, 19f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isWhite) Color.parseColor("#FEF3C7") else Color.parseColor("#4DF59E0B")
        })
        c.drawRoundRect(coinPill, 19f, 19f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f; color = Color.parseColor("#F59E0B")
        })
        c.drawCircle(coinPill.left + 22f, coinPill.centerY(), 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FDE047") })
        val cDotP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#78350F"); textSize = 14f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
        }
        val fmC = cDotP.fontMetrics
        c.drawText("C", coinPill.left + 22f, coinPill.centerY() - (fmC.ascent + fmC.descent) / 2f, cDotP)
        val cValP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold; textSize = 18.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
        }
        val fmCv = cValP.fontMetrics
        c.drawText("${snap.coins} C", coinPill.centerX() + 12f, coinPill.centerY() - (fmCv.ascent + fmCv.descent) / 2f, cValP)

        // 6. Player Name + Equipped Title (tinted in its Rarity color!) + XP Bar
        c.drawText(snap.playerName, 228f, 114f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 33f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })

        val titleCol = if (isWhite && snap.equippedTitleRarity == RarityTier.EPIC) Color.parseColor("#B45309")
        else Color.parseColor(snap.equippedTitleRarity.primaryHex)
        val buffSuffix = if (snap.permXpBuffPct + snap.tempBuffPct > 0) "  •  +${snap.permXpBuffPct + snap.tempBuffPct}% XP" else ""
        c.drawText("[${snap.equippedTitle}]  •  STREAK ${snap.streakDays}d$buffSuffix", 228f, 146f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = titleCol
            textSize = 18.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        })

        c.drawText("XP ${snap.totalXp} / ${snap.rank.nextXp}   (WEEK ${snap.weeklyXpEarned}/$WEEKLY_XP_CAP)", 228f, 182f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSub
            textSize = 17.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        })
        val xpBarL = 228f
        val xpBarR = w - 40f
        val xpBarY = 196f
        c.drawRoundRect(RectF(xpBarL, xpBarY, xpBarR, xpBarY + 13f), 6.5f, 6.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isWhite) Color.argb(42, 15, 23, 42) else Color.argb(65, 148, 163, 184)
        })
        c.drawRoundRect(RectF(xpBarL, xpBarY, xpBarL + (xpBarR - xpBarL) * xpFrac.coerceAtLeast(0.03f), xpBarY + 13f), 6.5f, 6.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(xpBarL, xpBarY, xpBarR, xpBarY, accent, sec, Shader.TileMode.CLAMP)
        })

        // 7. Study Progress Strip
        val studyPct = ((snap.todayTotalStudyMin * 100) / snap.todayTargetStudyMin.coerceAtLeast(1)).coerceIn(0, 100)
        val modeTxt = if (snap.isHolidayToday) "HOLIDAY 6H" else "SCHOOL 4H"
        c.drawText(
            "STUDY ($modeTxt): ${formatMinShort(snap.todayTotalStudyMin)} / ${formatMinShort(snap.todayTargetStudyMin)}",
            44f, 260f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textPrimary
                textSize = 21.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
        )
        c.drawText(
            "$studyPct%",
            w - 42f, 260f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isWhite) Color.parseColor("#059669") else Color.parseColor("#34D399")
                textSize = 22.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
        )

        val stY = 274f
        c.drawRoundRect(RectF(44f, stY, w - 40f, stY + 16f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isWhite) Color.argb(38, 15, 23, 42) else Color.argb(60, 148, 163, 184)
        })
        val stFillR = 44f + (w - 84f) * (studyPct / 100f).coerceAtLeast(0.025f)
        c.drawRoundRect(RectF(44f, stY, stFillR, stY + 16f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(44f, stY, w - 40f, stY, Color.parseColor("#0EA5E9"), Color.parseColor("#10B981"), Shader.TileMode.CLAMP)
        })

        // 8. Bottom Left: 4 Clean Attribute Pills + Larger Crisp Limits Row
        val statItems = listOf(
            Triple("INT", snap.statInt, if (isWhite) "#0284C7" else "#38BDF8"),
            Triple("FOC", snap.statFoc, if (isWhite) "#7C3AED" else "#C084FC"),
            Triple("DIS", snap.statDis, if (isWhite) "#B45309" else "#FDE047"),
            Triple("CON", snap.statCon, if (isWhite) "#059669" else "#34D399")
        )
        var sx = 44f
        for ((lbl, v, colHex) in statItems) {
            val pill = RectF(sx, 310f, sx + 122f, 352f)
            val colInt = Color.parseColor(colHex)
            c.drawRoundRect(pill, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isWhite) Color.parseColor("#D9FFFFFF") else Color.parseColor("#B506142A")
            })
            c.drawRoundRect(pill, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.8f; color = Color.argb(140, Color.red(colInt), Color.green(colInt), Color.blue(colInt))
            })
            val stP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colInt; textSize = 19f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            }
            val fmSt = stP.fontMetrics
            c.drawText("$lbl $v", pill.centerX(), pill.centerY() - (fmSt.ascent + fmSt.descent) / 2f, stP)
            sx += 132f
        }

        val gameTag = if (snap.isDeveloperMode) "BGMI" else "GAME"
        val limitsLine = "$gameTag: ${formatMinShort(snap.weeklyGameMin)}/${snap.weeklyGameLimitMin / 60}h   •   SOCIAL: ${formatMinShort(snap.todaySocialMin)}/${formatMinShort(snap.todaySocialLimitMin)}"
        c.drawText(limitsLine, 44f, 396f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        })

        // 9. Bottom-Right: Chamfered High-Impact ENTER DUNGEON CTA Button
        val btnRect = RectF(w - 278f, 314f, w - 38f, 396f)
        val btnPath = buildChamferPath(btnRect, 16f)
        c.drawPath(btnPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                btnRect.left, btnRect.top, btnRect.right, btnRect.bottom,
                if (snap.dungeon.active) intArrayOf(Color.parseColor("#34D399"), Color.parseColor("#047857"))
                else intArrayOf(Color.parseColor("#0EA5E9"), Color.parseColor("#1D4ED8")),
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
        val btnP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 21.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(8f, 0f, 2f, Color.parseColor("#99000000"))
        }
        val fmB = btnP.fontMetrics
        c.drawText(btnLabel, btnRect.centerX(), btnRect.centerY() - (fmB.ascent + fmB.descent) / 2f, btnP)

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
