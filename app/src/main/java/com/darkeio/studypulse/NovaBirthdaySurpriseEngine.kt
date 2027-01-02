package com.darkeio.studypulse

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.bumptech.glide.Glide
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

import com.darkeio.studypulse.NovaChatEngine.appendLocalMessageFast
import com.darkeio.studypulse.NovaChatEngine.canonicalChatKey
import com.darkeio.studypulse.NovaChatEngine.notifyChatUpdated
import com.darkeio.studypulse.NovaChatEngine.pushEphemeralBridgePacket
import com.darkeio.studypulse.NovaFriendZone.DirectChatMessage
import com.darkeio.studypulse.NovaFriendZone.FriendProfile
import com.darkeio.studypulse.NovaFriendZone.fPrefs
import com.darkeio.studypulse.NovaFriendZone.friendProfiles
import com.darkeio.studypulse.NovaFriendZone.ioExec
import com.darkeio.studypulse.NovaFriendZone.mainHandler
import com.darkeio.studypulse.NovaFriendZone.resolveMyName
import com.darkeio.studypulse.NovaFriendZone.resolveMyUid
import com.darkeio.studypulse.NovaFriendZone.safeKey

/**
 * NovaBirthdaySurpriseEngine — Flagship Live Co-op Birthday Surprise System:
 * - Strictly Owner-Only by default + Owner Access Control Manager to grant/revoke any user UID
 * - 100% Surprise Partner Profile Setup (annual auto-repeat date, sky cracker text, 3D luxury gift card,
 *   NovaMusic song + 10s Soft Fade-In -> Beat-Drop timeline, built-in Preview)
 * - Birthday-day Live Celebrate trigger (active ONLY when both users are active/online)
 * - Synchronized 5-Act Show on both phones:
 *   Act 1: Pro Horology Orbital 10s Countdown + Real-Time Progressive Blur + Ultra-Soft Music Fade-In
 *   Act 2: Beat-Drop 10s Pro 144Hz Fireworks & Custom Cracker-Text
 *   Act 3: Tangible 3D Satin-Ribbon & Wax-Seal Luxury Gift Card (Tap to Unseal + 3D Flip)
 *   Act 4: Live Co-op Synchronized 6-Slice 3D Cake Cutting (Candles + 6 Slices + Slice Share)
 *   Act 5: Permanent Annual Birthday Memory Card saved in chat history
 */
internal object NovaBirthdaySurpriseEngine {

    private const val ACCESS_DB_NODE = "novapulse_global_config/birthday_feature_access"
    private const val PREF_ACCESS_CACHE = "bday_access_cache_v1"
    private const val PREF_CFG_PREFIX = "bday_surprise_cfg_v1_"

    internal data class BirthdaySurpriseConfig(
        val friendUid: String,
        val partnerName: String,
        val day: Int,
        val month: Int,
        val skyLine1: String = "HAPPY BIRTHDAY",
        val skyLine2: String = "",
        val cardTheme: String = "ROYAL_GOLD",
        val cardTitle: String = "Happy Birthday",
        val cardMessage: String = "Wishing you a year filled with warmth, laughter, and every dream your heart quietly holds.",
        val cardFrom: String = "",
        val songId: String = "",
        val songTitle: String = "",
        val songArtist: String = "",
        val songStreamUrl: String = "",
        val songArtUrl: String = "",
        val beatDropSec: Int = 38,
        val lastCelebratedYear: Int = 0,
        val skyLine3: String = "STAY BLESSED"
    ) {
        fun toJson(): JSONObject = JSONObject().apply {
            put("friendUid", friendUid)
            put("partnerName", partnerName)
            put("day", day)
            put("month", month)
            put("skyLine1", skyLine1)
            put("skyLine2", skyLine2)
            put("cardTheme", cardTheme)
            put("cardTitle", cardTitle)
            put("cardMessage", cardMessage)
            put("cardFrom", cardFrom)
            put("songId", songId)
            put("songTitle", songTitle)
            put("songArtist", songArtist)
            put("songStreamUrl", songStreamUrl)
            put("songArtUrl", songArtUrl)
            put("beatDropSec", beatDropSec)
            put("lastCelebratedYear", lastCelebratedYear)
            put("skyLine3", skyLine3)
        }

        companion object {
            fun fromJson(o: JSONObject, fallbackFriendUid: String = "", fallbackName: String = ""): BirthdaySurpriseConfig {
                return BirthdaySurpriseConfig(
                    friendUid = o.optString("friendUid", fallbackFriendUid).ifBlank { fallbackFriendUid },
                    partnerName = o.optString("partnerName", fallbackName).ifBlank { fallbackName },
                    day = o.optInt("day", 1).coerceIn(1, 31),
                    month = o.optInt("month", 1).coerceIn(1, 12),
                    skyLine1 = o.optString("skyLine1", "HAPPY BIRTHDAY").ifBlank { "HAPPY BIRTHDAY" },
                    skyLine2 = o.optString("skyLine2", ""),
                    cardTheme = o.optString("cardTheme", "ROYAL_GOLD").ifBlank { "ROYAL_GOLD" },
                    cardTitle = o.optString("cardTitle", "Happy Birthday").ifBlank { "Happy Birthday" },
                    cardMessage = o.optString("cardMessage", "Wishing you endless joy and unforgettable moments today and always."),
                    cardFrom = o.optString("cardFrom", ""),
                    songId = o.optString("songId", ""),
                    songTitle = o.optString("songTitle", ""),
                    songArtist = o.optString("songArtist", ""),
                    songStreamUrl = o.optString("songStreamUrl", ""),
                    songArtUrl = o.optString("songArtUrl", ""),
                    beatDropSec = o.optInt("beatDropSec", 38).coerceIn(10, 240),
                    lastCelebratedYear = o.optInt("lastCelebratedYear", 0),
                    skyLine3 = o.optString("skyLine3", "STAY BLESSED").ifBlank { "STAY BLESSED" }
                )
            }
        }
    }

    internal data class LiveShowPayload(
        val sessionId: String,
        val friendUid: String,
        val senderUid: String,
        val senderName: String,
        val year: Int,
        val isPreview: Boolean,
        val config: BirthdaySurpriseConfig
    )

    internal data class CoopSyncEvent(
        val sessionId: String,
        val friendUidKey: String,
        val action: String,
        val index: Int,
        val actorName: String,
        val extraText: String = ""
    )

    private val grantedAccessMap = ConcurrentHashMap<String, String>() // safeKey/code -> label
    @Volatile private var accessListenerAttached = false
    internal val birthdayShowLaunchListeners = CopyOnWriteArrayList<(String, LiveShowPayload) -> Unit>()
    private val activeCoopListeners = CopyOnWriteArrayList<(CoopSyncEvent) -> Unit>()
    private val pendingLiveShowsByFriendKey = ConcurrentHashMap<String, LiveShowPayload>()
    private val activeSessionsSeen = ConcurrentHashMap.newKeySet<String>()

    private val MONTH_NAMES = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    internal fun formatBirthdayDate(day: Int, month: Int): String {
        val mName = MONTH_NAMES[(month - 1).coerceIn(0, 11)]
        return "${day.coerceIn(1, 31)} $mName"
    }

    internal fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

    internal fun isBirthdayToday(cfg: BirthdaySurpriseConfig?): Boolean {
        if (cfg == null) return false
        val cal = Calendar.getInstance()
        return cal.get(Calendar.DAY_OF_MONTH) == cfg.day && (cal.get(Calendar.MONTH) + 1) == cfg.month
    }

    internal fun daysUntilBirthday(cfg: BirthdaySurpriseConfig): Int {
        val now = Calendar.getInstance()
        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val target = Calendar.getInstance().apply {
            set(Calendar.YEAR, now.get(Calendar.YEAR))
            set(Calendar.MONTH, (cfg.month - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, cfg.day.coerceIn(1, getActualMaximum(Calendar.DAY_OF_MONTH)))
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis < todayStart.timeInMillis) {
            target.add(Calendar.YEAR, 1)
        }
        return ((target.timeInMillis - todayStart.timeInMillis) / 86_400_000L).toInt().coerceAtLeast(0)
    }

    // ================= OWNER-ONLY ACCESS CONTROL + CLOUD ALLOWLIST =================

    internal fun syncFeatureAccessFromCloudAsync(ctx: Context) {
        val app = ctx.applicationContext
        hydrateAccessCacheLocal(app)
        if (accessListenerAttached) return
        accessListenerAttached = true
        ioExec.execute {
            try {
                val ref = FirebaseDatabase.getInstance().reference.child(ACCESS_DB_NODE)
                ref.addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val fresh = HashMap<String, String>()
                        for (ch in snapshot.children) {
                            val k = ch.key?.trim().orEmpty()
                            if (k.isBlank()) continue
                            val enabled = ch.child("enabled").getValue(Boolean::class.java)
                                ?: (ch.getValue(Boolean::class.java) == true)
                            if (enabled) {
                                val lbl = ch.child("label").getValue(String::class.java).orEmpty().ifBlank { k }
                                fresh[k] = lbl
                            }
                        }
                        grantedAccessMap.clear()
                        grantedAccessMap.putAll(fresh)
                        saveAccessCacheLocal(app, fresh)
                    }

                    override fun onCancelled(error: DatabaseError) {}
                })
            } catch (_: Throwable) {
                accessListenerAttached = false
            }
        }
    }

    private fun hydrateAccessCacheLocal(ctx: Context) {
        if (grantedAccessMap.isNotEmpty()) return
        try {
            val raw = fPrefs(ctx).getString(PREF_ACCESS_CACHE, "{}").orEmpty()
            val obj = JSONObject(raw)
            val it = obj.keys()
            while (it.hasNext()) {
                val k = it.next()
                grantedAccessMap[k] = obj.optString(k, k)
            }
        } catch (_: Throwable) {}
    }

    private fun saveAccessCacheLocal(ctx: Context, map: Map<String, String>) {
        try {
            val obj = JSONObject()
            for ((k, v) in map) obj.put(k, v)
            fPrefs(ctx).edit().putString(PREF_ACCESS_CACHE, obj.toString()).apply()
        } catch (_: Throwable) {}
    }

    internal fun isOwnerAccount(): Boolean = try {
        NovaCloudHub.isCurrentUserAdmin()
    } catch (_: Throwable) {
        false
    }

    internal fun canCurrentUserUseBirthdayFeature(ctx: Context): Boolean {
        if (isOwnerAccount()) return true
        hydrateAccessCacheLocal(ctx)
        val myUid = resolveMyUid(ctx)
        if (myUid.isBlank()) return false
        val sk = safeKey(myUid)
        if (grantedAccessMap.containsKey(sk) || grantedAccessMap.containsKey(myUid)) return true
        val myCode = try {
            fPrefs(ctx).getString("my_friend_code_v1", "").orEmpty().trim().uppercase(Locale.ENGLISH)
        } catch (_: Throwable) { "" }
        return myCode.isNotBlank() && grantedAccessMap.containsKey("code_$myCode")
    }

    internal fun isUserGrantedBirthdayAccess(uidOrCodeKey: String): Boolean {
        val k = safeKey(uidOrCodeKey)
        return grantedAccessMap.containsKey(k) || grantedAccessMap.containsKey(uidOrCodeKey)
    }

    internal fun setUserBirthdayFeatureAccess(
        ctx: Context,
        targetKeyRaw: String,
        label: String,
        enabled: Boolean,
        onDone: ((Boolean) -> Unit)? = null
    ) {
        if (!isOwnerAccount()) {
            onDone?.invoke(false)
            return
        }
        val clean = targetKeyRaw.trim()
        if (clean.isBlank()) {
            onDone?.invoke(false)
            return
        }
        val dbKey = if (clean.length == 5 && clean.all { it.isLetterOrDigit() }) {
            "code_${clean.uppercase(Locale.ENGLISH)}"
        } else {
            safeKey(clean)
        }
        if (enabled) grantedAccessMap[dbKey] = label.ifBlank { clean }
        else grantedAccessMap.remove(dbKey)
        saveAccessCacheLocal(ctx.applicationContext, grantedAccessMap)

        val ref = FirebaseDatabase.getInstance().reference.child(ACCESS_DB_NODE).child(dbKey)
        val task = if (enabled) {
            ref.setValue(
                hashMapOf<String, Any>(
                    "enabled" to true,
                    "label" to label.ifBlank { clean },
                    "updatedAtMs" to System.currentTimeMillis()
                )
            )
        } else {
            ref.removeValue()
        }
        task.addOnCompleteListener { t ->
            mainHandler.post { onDone?.invoke(t.isSuccessful) }
        }
    }

    // ================= LOCAL SURPRISE CONFIG STORAGE (100% PRIVATE TO SENDER) =================

    internal fun getPartnerBirthdayConfig(ctx: Context, myUid: String, friendUid: String): BirthdaySurpriseConfig? {
        val ck = canonicalChatKey(myUid, friendUid)
        val raw = fPrefs(ctx).getString("$PREF_CFG_PREFIX${safeKey(myUid)}__$ck", "").orEmpty()
        if (raw.isBlank()) return null
        return try {
            BirthdaySurpriseConfig.fromJson(JSONObject(raw), friendUid)
        } catch (_: Throwable) {
            null
        }
    }

    internal fun savePartnerBirthdayConfig(ctx: Context, myUid: String, friendUid: String, cfg: BirthdaySurpriseConfig) {
        val ck = canonicalChatKey(myUid, friendUid)
        fPrefs(ctx).edit().putString("$PREF_CFG_PREFIX${safeKey(myUid)}__$ck", cfg.toJson().toString()).apply()
    }

    internal fun deletePartnerBirthdayConfig(ctx: Context, myUid: String, friendUid: String) {
        val ck = canonicalChatKey(myUid, friendUid)
        fPrefs(ctx).edit().remove("$PREF_CFG_PREFIX${safeKey(myUid)}__$ck").apply()
    }

    // ================= E2EE LIVE PACKET HANDLING (`CHAT_BIRTHDAY`) =================

    internal fun consumePendingLiveShowFor(friendUidKey: String): LiveShowPayload? {
        return pendingLiveShowsByFriendKey.remove(friendUidKey)
    }

    internal fun handleIncomingBirthdayPacket(
        app: Context,
        myUid: String,
        fromUid: String,
        fromName: String,
        fKey: String,
        map: Map<String, Any>
    ) {
        val action = map["action"]?.toString()?.trim()?.uppercase(Locale.ENGLISH).orEmpty()
        val sessionId = map["sessionId"]?.toString()?.trim().orEmpty()
        if (sessionId.isBlank()) return

        when (action) {
            "START_SHOW" -> {
                if (!activeSessionsSeen.add("rx_$sessionId")) return
                val cfgStr = map["cfgJson"]?.toString().orEmpty()
                val cfg = try {
                    BirthdaySurpriseConfig.fromJson(JSONObject(cfgStr), fromUid, fromName)
                } catch (_: Throwable) {
                    BirthdaySurpriseConfig(friendUid = fromUid, partnerName = resolveMyName(app), day = 1, month = 1)
                }
                val yr = (map["year"] as? Number)?.toInt() ?: currentYear()
                val payload = LiveShowPayload(
                    sessionId = sessionId,
                    friendUid = fromUid,
                    senderUid = fromUid,
                    senderName = fromName.ifBlank { "Friend" },
                    year = yr,
                    isPreview = false,
                    config = cfg
                )
                mainHandler.post {
                    var delivered = false
                    for (l in birthdayShowLaunchListeners) {
                        try {
                            l(fKey, payload)
                            delivered = true
                        } catch (_: Throwable) {}
                    }
                    if (!delivered) {
                        pendingLiveShowsByFriendKey[fKey] = payload
                    }
                }
            }
            "CANDLE", "SLICE", "SHARE_SLICE", "SKY_BURST", "LANTERN", "BALLOON", "SPARKLER", "FEED_BITE", "TOAST_POP" -> {
                val idx = (map["idx"] as? Number)?.toInt() ?: 0
                val actor = map["actorName"]?.toString().orEmpty().ifBlank { fromName.ifBlank { "Partner" } }
                val extraTxt = map["extraText"]?.toString().orEmpty()
                val ev = CoopSyncEvent(sessionId, fKey, action, idx, actor, extraTxt)
                mainHandler.post {
                    for (l in activeCoopListeners) {
                        try { l(ev) } catch (_: Throwable) {}
                    }
                }
            }
            "MEMORY_SYNC" -> {
                val msgId = map["msgId"]?.toString().orEmpty().ifBlank { "bday_mem_$sessionId" }
                val metaJson = map["metaJson"]?.toString().orEmpty()
                val summaryText = map["summaryText"]?.toString().orEmpty().ifBlank { "Birthday Memory" }
                val ts = (map["tsMs"] as? Number)?.toLong() ?: System.currentTimeMillis()
                saveBirthdayMemoryMessageLocally(app, fKey, fromUid, msgId, summaryText, metaJson, ts)
            }
        }
    }

    internal fun triggerLiveBirthdayCelebration(
        activity: Activity,
        friend: FriendProfile,
        cfg: BirthdaySurpriseConfig,
        blurTargetView: View?,
        isPreview: Boolean = false
    ) {
        val myUid = resolveMyUid(activity)
        val myName = resolveMyName(activity).ifBlank { "You" }
        val yr = currentYear()
        val sessionId = if (isPreview) "prev_${System.currentTimeMillis()}" else "bday_${yr}_${System.currentTimeMillis()}_${(100..999).random()}"

        val payload = LiveShowPayload(
            sessionId = sessionId,
            friendUid = friend.uid,
            senderUid = myUid,
            senderName = myName,
            year = yr,
            isPreview = isPreview,
            config = cfg.copy(cardFrom = cfg.cardFrom.ifBlank { myName })
        )

        if (!isPreview) {
            savePartnerBirthdayConfig(activity, myUid, friend.uid, cfg.copy(lastCelebratedYear = yr))
            val pkt = hashMapOf<String, Any>(
                "type" to "CHAT_BIRTHDAY",
                "action" to "START_SHOW",
                "sessionId" to sessionId,
                "fromUid" to myUid,
                "fromName" to myName,
                "year" to yr,
                "cfgJson" to payload.config.toJson().toString(),
                "tsMs" to System.currentTimeMillis()
            )
            ioExec.execute {
                pushEphemeralBridgePacket(friend.uid, "bday_start_$sessionId", pkt)
            }
        }

        launchBirthdayCelebrationShow(activity, friend, payload, blurTargetView)
    }

    private fun broadcastCoopAction(
        ctx: Context,
        friendUid: String,
        sessionId: String,
        action: String,
        idx: Int,
        isPreview: Boolean,
        extraText: String = ""
    ) {
        if (isPreview) return
        val myUid = resolveMyUid(ctx)
        val myName = resolveMyName(ctx).ifBlank { "Partner" }
        val pkt = hashMapOf<String, Any>(
            "type" to "CHAT_BIRTHDAY",
            "action" to action,
            "sessionId" to sessionId,
            "fromUid" to myUid,
            "fromName" to myName,
            "actorName" to myName,
            "idx" to idx,
            "extraText" to extraText,
            "tsMs" to System.currentTimeMillis()
        )
        ioExec.execute {
            pushEphemeralBridgePacket(friendUid, "bday_${action}_${sessionId}_${idx}_${System.currentTimeMillis() % 10000}", pkt)
        }
    }

    private fun saveBirthdayMemoryMessageLocally(
        ctx: Context,
        fKey: String,
        senderUid: String,
        msgId: String,
        summaryText: String,
        metaJson: String,
        tsMs: Long
    ) {
        val existing = NovaChatEngine.getLocalMessagesWith(ctx, fKey)
        if (existing.any { it.id == msgId }) return
        val memMsg = DirectChatMessage(
            id = msgId,
            senderUid = senderUid,
            text = summaryText,
            tsMs = tsMs,
            sentToCloud = true,
            mediaType = "BIRTHDAY_MEMORY",
            mediaFileName = metaJson
        )
        appendLocalMessageFast(ctx, fKey, memMsg)
        notifyChatUpdated(fKey)
    }

    private fun commitAnnualMemoryCard(
        ctx: Context,
        friend: FriendProfile,
        payload: LiveShowPayload,
        slicesCut: Int,
        sharedSlices: Int,
        lanternsReleased: Int = 0,
        balloonsPopped: Int = 0
    ) {
        if (payload.isPreview) return
        val myUid = resolveMyUid(ctx)
        val fKey = safeKey(friend.uid)
        val msgId = "bday_mem_${payload.sessionId}"
        val now = System.currentTimeMillis()
        val meta = JSONObject().apply {
            put("year", payload.year)
            put("partnerName", payload.config.partnerName)
            put("day", payload.config.day)
            put("month", payload.config.month)
            put("skyLine1", payload.config.skyLine1)
            put("skyLine2", payload.config.skyLine2)
            put("cardTheme", payload.config.cardTheme)
            put("cardTitle", payload.config.cardTitle)
            put("cardMessage", payload.config.cardMessage)
            put("cardFrom", payload.config.cardFrom.ifBlank { payload.senderName })
            put("songTitle", payload.config.songTitle)
            put("songArtist", payload.config.songArtist)
            put("slicesCut", slicesCut)
            put("sharedSlices", sharedSlices)
            put("lanternsReleased", lanternsReleased)
            put("balloonsPopped", balloonsPopped)
            put("skyLine3", payload.config.skyLine3)
        }.toString()
        val summary = "${payload.config.cardTitle} • ${payload.year} Birthday Memory"
        saveBirthdayMemoryMessageLocally(ctx, fKey, payload.senderUid, msgId, summary, meta, now)
        if (myUid == payload.senderUid) {
            val pkt = hashMapOf<String, Any>(
                "type" to "CHAT_BIRTHDAY",
                "action" to "MEMORY_SYNC",
                "sessionId" to payload.sessionId,
                "fromUid" to myUid,
                "fromName" to payload.senderName,
                "msgId" to msgId,
                "summaryText" to summary,
                "metaJson" to meta,
                "tsMs" to now
            )
            ioExec.execute {
                pushEphemeralBridgePacket(friend.uid, "bday_mem_${payload.sessionId}", pkt)
            }
        }
    }

    // ================= STUDIO 44.1kHz REALISTIC FOLEY & PYROTECHNIC SFX ENGINE =================

    private class BirthdayProFoleySfxEngine {
        private val sr = 44100
        @Volatile private var muted = false
        @Volatile private var released = false
        private val activeVoices = AtomicInteger(0)
        private val maxVoices = 6
        private val lastPlayMs = ConcurrentHashMap<String, Long>()
        private val sfxExec = Executors.newFixedThreadPool(4) { task ->
            Thread({
                try { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO) } catch (_: Throwable) {}
                task.run()
            }, "NovaBdaySfx").apply { isDaemon = true }
        }

        // Pre-synthesized Studio 44.1kHz 16-bit PCM Foley Buffers (synthesized off-thread, 0 UI jank!)
        @Volatile private var pcmTick: ShortArray? = null
        @Volatile private var pcmTickFinal: ShortArray? = null
        @Volatile private var pcmRocket: ShortArray? = null
        @Volatile private var pcmBurstDeep: ShortArray? = null
        @Volatile private var pcmBurstCrackle: ShortArray? = null
        @Volatile private var pcmBurstShimmer: ShortArray? = null
        @Volatile private var pcmPaperOpen: ShortArray? = null
        @Volatile private var pcmPaperClose: ShortArray? = null
        @Volatile private var pcmLantern: ShortArray? = null
        @Volatile private var pcmBalloonPop: ShortArray? = null
        @Volatile private var pcmCandleBlow: ShortArray? = null
        @Volatile private var pcmSparkler: ShortArray? = null
        @Volatile private var pcmCakeSlice: ShortArray? = null
        @Volatile private var pcmSweetBite: ShortArray? = null
        @Volatile private var pcmPartyPopper: ShortArray? = null

        fun setMuted(m: Boolean) { muted = m }

        fun prewarmAsync() {
            ioExec.execute {
                if (released) return@execute
                try {
                    pcmTick = synthHorologyTick(finalThree = false)
                    pcmTickFinal = synthHorologyTick(finalThree = true)
                    pcmRocket = synthRocketLaunch()
                    pcmBurstDeep = synthFireworkBurst(heavy = true, crackle = false)
                    pcmBurstCrackle = synthFireworkBurst(heavy = true, crackle = true)
                    pcmBurstShimmer = synthFireworkBurst(heavy = false, crackle = true)
                    pcmPaperOpen = synthPaperFold(opening = true)
                    pcmPaperClose = synthPaperFold(opening = false)
                    pcmLantern = synthLanternRelease()
                    pcmBalloonPop = synthBalloonPop()
                    pcmCandleBlow = synthCandleBlow()
                    pcmSparkler = synthSparklerBurst()
                    pcmCakeSlice = synthCakeSlice()
                    pcmSweetBite = synthSweetBiteChime()
                    pcmPartyPopper = synthPartyPopper()
                } catch (_: Throwable) {}
            }
        }

        fun release() {
            released = true
            try { sfxExec.shutdownNow() } catch (_: Throwable) {}
            pcmTick = null; pcmTickFinal = null; pcmRocket = null
            pcmBurstDeep = null; pcmBurstCrackle = null; pcmBurstShimmer = null
            pcmPaperOpen = null; pcmPaperClose = null; pcmLantern = null
            pcmBalloonPop = null; pcmCandleBlow = null; pcmSparkler = null
            pcmCakeSlice = null; pcmSweetBite = null; pcmPartyPopper = null
        }

        // ---- Public Semantic Triggers ----
        fun playHorologyTick(finalThree: Boolean) = playBuffer(if (finalThree) "tickF" else "tick", if (finalThree) pcmTickFinal else pcmTick, 0.72f, 180L)
        fun playRocketLaunch() = playBuffer("rocket", pcmRocket, 0.42f, 190L)
        fun playFireworkBurst(heavy: Boolean = true, crackle: Boolean = false) {
            val buf = when {
                heavy && crackle -> pcmBurstCrackle
                heavy -> pcmBurstDeep
                else -> pcmBurstShimmer
            }
            playBuffer(if (heavy) "fwH" else "fwS", buf, if (heavy) 0.86f else 0.72f, 175L)
        }
        fun playPaperFold(opening: Boolean) = playBuffer("paper", if (opening) pcmPaperOpen else pcmPaperClose, 0.78f, 200L)
        fun playLanternRelease() = playBuffer("lantern", pcmLantern, 0.68f, 220L)
        fun playBalloonPop() = playBuffer("balloon", pcmBalloonPop, 0.88f, 75L)
        fun playCandleBlow() = playBuffer("candle", pcmCandleBlow, 0.78f, 120L)
        fun playSparklerBurst() = playBuffer("sparkler", pcmSparkler, 0.74f, 450L)
        fun playCakeSlice() = playBuffer("slice", pcmCakeSlice, 0.82f, 180L)
        fun playSweetBiteChime() = playBuffer("bite", pcmSweetBite, 0.76f, 220L)
        fun playPartyPopper() = playBuffer("popper", pcmPartyPopper, 0.90f, 260L)

        private fun playBuffer(tag: String, pcm: ShortArray?, gain: Float, minGapMs: Long) {
            if (released || muted || pcm == null || pcm.isEmpty()) return
            val now = android.os.SystemClock.uptimeMillis()
            val prev = lastPlayMs[tag] ?: 0L
            if (now - prev < minGapMs) return
            lastPlayMs[tag] = now
            if (activeVoices.get() >= maxVoices) return

            try {
                sfxExec.execute {
                    if (released || muted) return@execute
                    if (activeVoices.incrementAndGet() > maxVoices) {
                        activeVoices.decrementAndGet()
                        return@execute
                    }
                    var at: AudioTrack? = null
                    try {
                        val byteLen = pcm.size * 2
                        val attrs = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                        val fmt = AudioFormat.Builder()
                            .setSampleRate(sr)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                        at = AudioTrack.Builder()
                            .setAudioAttributes(attrs)
                            .setAudioFormat(fmt)
                            .setTransferMode(AudioTrack.MODE_STATIC)
                            .setBufferSizeInBytes(byteLen)
                            .build()
                        at.write(pcm, 0, pcm.size)
                        val effGain = gain.coerceIn(0.05f, 1.0f)
                        try { at.setVolume(effGain) } catch (_: Throwable) {}
                        at.play()
                        val holdMs = ((pcm.size.toLong() * 1000L) / sr.toLong()) + 45L
                        Thread.sleep(holdMs.coerceIn(60L, 2600L))
                    } catch (_: Throwable) {
                    } finally {
                        try { at?.stop() } catch (_: Throwable) {}
                        try { at?.release() } catch (_: Throwable) {}
                        activeVoices.decrementAndGet()
                    }
                }
            } catch (_: Throwable) {}
        }

        // ---- Studio Acoustic DSP Primitives (44.1 kHz Floating-Point Mastering -> Soft-Clipped 16-bit PCM) ----

        private fun toMasteredPcm16(buf: DoubleArray, drive: Double = 1.15, peakScale: Double = 0.92): ShortArray {
            var peak = 0.0001
            for (v in buf) {
                val av = abs(v)
                if (av > peak) peak = av
            }
            val norm = (peakScale / peak).coerceAtMost(2.8)
            val out = ShortArray(buf.size)
            for (i in buf.indices) {
                val s = kotlin.math.tanh(buf[i] * norm * drive)
                out[i] = (s * 32000.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            return out
        }

        private fun addMultiTapReverb(buf: DoubleArray, wet: Double, tapMs: IntArray, tapGains: DoubleArray) {
            val n = buf.size
            val copy = buf.copyOf()
            for (t in tapMs.indices) {
                val dSamp = (tapMs[t] * sr) / 1000
                val g = tapGains[t] * wet
                if (dSamp <= 0 || dSamp >= n) continue
                var lp = 0.0
                for (i in dSamp until n) {
                    lp += 0.22 * (copy[i - dSamp] - lp)
                    buf[i] += lp * g
                }
            }
        }

        // 1. Swiss Mechanical Watch Horology Tick (+ Crystal Harmonic Bloom on final 3s)
        private fun synthHorologyTick(finalThree: Boolean): ShortArray {
            val durSec = if (finalThree) 0.58 else 0.14
            val n = (sr * durSec).toInt()
            val buf = DoubleArray(n)
            val rng = java.util.Random(if (finalThree) 12L else 11L)
            for (i in 0 until n) {
                val t = i.toDouble() / sr
                // Escapement metallic double-click (impulse 1 at 0ms, impulse 2 at 16ms)
                var sig = 0.0
                if (t < 0.015) {
                    val env = kotlin.math.exp(-t * 380.0)
                    sig += (sin(2.0 * PI * 3650.0 * t) * 0.65 + sin(2.0 * PI * 6180.0 * t) * 0.35 + (rng.nextDouble() * 2.0 - 1.0) * 0.28) * env * 0.85
                }
                if (t in 0.014..0.032) {
                    val u = t - 0.014
                    val env = kotlin.math.exp(-u * 420.0)
                    sig += (sin(2.0 * PI * 4280.0 * u) * 0.55 + sin(2.0 * PI * 7400.0 * u) * 0.30) * env * 0.48
                }
                // Warm mahogany watch-case body thump
                sig += sin(2.0 * PI * 240.0 * t) * kotlin.math.exp(-t * 140.0) * 0.38
                if (finalThree) {
                    val att = min(1.0, t / 0.012)
                    val dec = kotlin.math.exp(-t * 5.2)
                    sig += (sin(2.0 * PI * 523.25 * t) * 0.42 + sin(2.0 * PI * 659.25 * t) * 0.28 + sin(2.0 * PI * 1046.5 * t) * 0.18) * att * dec * 0.55
                }
                buf[i] = sig
            }
            addMultiTapReverb(buf, 0.28, intArrayOf(28, 63, 112), doubleArrayOf(0.55, 0.32, 0.18))
            return toMasteredPcm16(buf, drive = 1.05, peakScale = 0.85)
        }

        // 2. Authentic Night-Sky Firework Rocket Whistle & Air Whoosh
        private fun synthRocketLaunch(): ShortArray {
            val durSec = 0.48
            val n = (sr * durSec).toInt()
            val buf = DoubleArray(n)
            val rng = java.util.Random(21L)
            var phase = 0.0
            var bpLow = 0.0
            var bpBand = 0.0
            for (i in 0 until n) {
                val t = i.toDouble() / sr
                val u = t / durSec
                val env = sin(PI * u) * (1.0 - 0.25 * u)
                // Air rushing whoosh (State-Variable Bandpass sweeping 450 -> 2100 Hz)
                val white = rng.nextDouble() * 2.0 - 1.0
                val fc = 450.0 + 1650.0 * u * u
                val f = (2.0 * sin(PI * fc / sr)).coerceIn(0.01, 0.85)
                val q = 0.28
                val hp = white - bpLow - q * bpBand
                bpBand += f * hp
                bpLow += f * bpBand
                // Subtle authentic paper-tube mortar whistle sweeping 940 -> 2250 Hz with airy flutter
                val freq = 940.0 + 1310.0 * (u * u) + sin(t * 42.0) * 32.0
                phase += 2.0 * PI * freq / sr
                val whistle = sin(phase) * 0.22 * (0.45 + 0.55 * abs(sin(t * 28.0)))
                buf[i] = (bpBand * 0.72 + whistle) * env
            }
            addMultiTapReverb(buf, 0.24, intArrayOf(45, 96), doubleArrayOf(0.45, 0.24))
            return toMasteredPcm16(buf, drive = 1.08, peakScale = 0.78)
        }

        // 3. Hollywood Realistic Outdoor Fireworks Explosion (Sub-Bass Mortar Boom + Crack + Rolling Sky Thunder + Crackle Stars!)
        private fun synthFireworkBurst(heavy: Boolean, crackle: Boolean): ShortArray {
            val durSec = if (heavy) 1.65 else 1.25
            val n = (sr * durSec).toInt()
            val buf = DoubleArray(n)
            val rng = java.util.Random(if (heavy && crackle) 33L else if (heavy) 31L else 32L)

            // Pre-plan randomized crackling star micro-pops (real chrysanthemum sizzle!)
            val popTimes = if (crackle) {
                val cnt = if (heavy) 36 else 28
                IntArray(cnt) { ((0.22 + rng.nextDouble() * (durSec - 0.38)) * sr).toInt().coerceIn(0, n - 1) }
            } else IntArray(0)
            val crackleTrack = DoubleArray(n)
            for (pt in popTimes) {
                val len = 65 + rng.nextInt(115)
                val amp = 0.28 + rng.nextDouble() * 0.52
                var hpPrev = 0.0
                for (k in 0 until len) {
                    val idx = pt + k
                    if (idx >= n) break
                    val env = kotlin.math.exp(-k.toDouble() / (16.0 + (len * 0.14)))
                    val w = rng.nextDouble() * 2.0 - 1.0
                    val hp = w - hpPrev * 0.82
                    hpPrev = w
                    crackleTrack[idx] += hp * env * amp
                }
            }

            var subPhase = 0.0
            var lp1 = 0.0
            var lp2 = 0.0
            // Paul Kellet Pink Noise state for rich organic explosion roar
            var b0 = 0.0; var b1 = 0.0; var b2 = 0.0
            for (i in 0 until n) {
                val t = i.toDouble() / sr
                val white = rng.nextDouble() * 2.0 - 1.0
                b0 = 0.99765 * b0 + white * 0.0990460
                b1 = 0.96300 * b1 + white * 0.2965164
                b2 = 0.57000 * b2 + white * 1.0526913
                val pink = (b0 + b1 + b2 + white * 0.1848) * 0.22

                // Layer A: Sub-bass mortar chest boom (128 Hz -> 32 Hz exponential drop)
                val subFreq = (if (heavy) 128.0 else 152.0) * kotlin.math.exp(-t * 14.5) + 30.0
                subPhase += 2.0 * PI * subFreq / sr
                val subEnv = min(1.0, t / 0.004) * kotlin.math.exp(-t * (if (heavy) 4.8 else 7.2))
                val subBoom = sin(subPhase) * subEnv * (if (heavy) 1.05 else 0.72)

                // Layer B: Sharp initial shell break shockwave crack (0..32ms)
                val crackEnv = min(1.0, t / 0.0015) * kotlin.math.exp(-t * 58.0)
                val shockCrack = white * crackEnv * 0.92

                // Layer C: 2-Pole Sweeping Low-Pass Rolling Night-Sky Thunder Rumble
                val cutoff = (980.0 * kotlin.math.exp(-t * 2.6) + 115.0).coerceIn(90.0, 1200.0)
                val alpha = (2.0 * PI * cutoff / sr).coerceIn(0.005, 0.55)
                lp1 += alpha * (pink - lp1)
                lp2 += alpha * (lp1 - lp2)
                val rumbleEnv = min(1.0, t / 0.025) * kotlin.math.exp(-t * (if (heavy) 1.95 else 2.65))
                val skyRumble = lp2 * rumbleEnv * 2.35

                buf[i] = subBoom + shockCrack + skyRumble + crackleTrack[i] * 0.62
            }
            // Open-air distant sky reflection echoes (95ms, 195ms, 340ms)
            addMultiTapReverb(buf, 0.36, intArrayOf(92, 188, 330), doubleArrayOf(0.55, 0.34, 0.18))
            return toMasteredPcm16(buf, drive = 1.32, peakScale = 0.94)
        }

        // 4. Authentic Heavy Archival Cotton Paper Card Fold / Unfold Foley
        private fun synthPaperFold(opening: Boolean): ShortArray {
            val durSec = 0.56
            val n = (sr * durSec).toInt()
            val buf = DoubleArray(n)
            val rng = java.util.Random(if (opening) 41L else 42L)
            var low1 = 0.0; var band1 = 0.0
            var low2 = 0.0; var band2 = 0.0
            for (i in 0 until n) {
                val t = i.toDouble() / sr
                val u = t / durSec
                val white = rng.nextDouble() * 2.0 - 1.0

                // Sweeping cardstock air-brush resonance
                val fc1 = if (opening) (780.0 + 1100.0 * u) else (1750.0 - 1050.0 * u)
                val f1 = (2.0 * sin(PI * fc1 / sr)).coerceIn(0.02, 0.75)
                val hp1 = white - low1 - 0.55 * band1
                band1 += f1 * hp1; low1 += f1 * band1

                // High-frequency crisp cotton paper fiber rustle
                val fc2 = if (opening) (2800.0 + 1400.0 * sin(PI * u)) else (3600.0 - 1200.0 * u)
                val f2 = (2.0 * sin(PI * fc2 / sr)).coerceIn(0.05, 0.85)
                val hp2 = white - low2 - 0.45 * band2
                band2 += f2 * hp2; low2 += f2 * band2

                // Organic motion envelope (swells smoothly in middle of fold, soft cushioned thud at close)
                val mainEnv = sin(PI * u) * (0.72 + 0.28 * sin(PI * u * 3.0))
                var sig = (band1 * 0.65 + band2 * 0.52) * mainEnv
                if (opening && t in 0.14..0.24) {
                    // Subtle crisp paper spine flex tick
                    val cu = t - 0.14
                    sig += band2 * kotlin.math.exp(-cu * 48.0) * 0.55
                } else if (!opening && t > 0.44) {
                    // Soft cushioned paper-on-paper thump as card folds shut
                    val cu = t - 0.44
                    sig += sin(2.0 * PI * 135.0 * cu) * kotlin.math.exp(-cu * 42.0) * 0.48
                }
                buf[i] = sig
            }
            addMultiTapReverb(buf, 0.16, intArrayOf(18, 42), doubleArrayOf(0.45, 0.22))
            return toMasteredPcm16(buf, drive = 1.05, peakScale = 0.82)
        }

        // 5. Realistic Latex Balloon Pop (Sharp Pressure Shockwave + Rubber Snap + Room Clap Tail)
        private fun synthBalloonPop(): ShortArray {
            val durSec = 0.28
            val n = (sr * durSec).toInt()
            val buf = DoubleArray(n)
            val rng = java.util.Random(51L)
            var snapPhase = 0.0
            var lp = 0.0
            for (i in 0 until n) {
                val t = i.toDouble() / sr
                val white = rng.nextDouble() * 2.0 - 1.0
                // Sharp acoustic N-wave shock (0..4ms)
                val shock = if (t < 0.004) (1.0 - t / 0.002) * 1.45 else 0.0
                // High-tension latex membrane snap (1950 Hz -> 320 Hz in 14ms)
                val freq = 1950.0 * kotlin.math.exp(-t * 145.0) + 280.0
                snapPhase += 2.0 * PI * freq / sr
                val snap = sin(snapPhase) * kotlin.math.exp(-t * 95.0) * 0.95
                // Crisp slap transient burst
                val burst = white * kotlin.math.exp(-t * 48.0) * 1.15
                lp += 0.18 * (white - lp)
                val tail = lp * kotlin.math.exp(-t * 18.0) * 0.35
                buf[i] = shock + snap + burst + tail
            }
            addMultiTapReverb(buf, 0.32, intArrayOf(14, 31, 58, 94), doubleArrayOf(0.60, 0.42, 0.25, 0.14))
            return toMasteredPcm16(buf, drive = 1.38, peakScale = 0.95)
        }

        // 6. Realistic Human Candle Blow-Out Breath Whoosh + Delicate Ember Sizzle
        private fun synthCandleBlow(): ShortArray {
            val durSec = 0.44
            val n = (sr * durSec).toInt()
            val buf = DoubleArray(n)
            val rng = java.util.Random(61L)
            var low1 = 0.0; var band1 = 0.0
            var low2 = 0.0; var band2 = 0.0
            for (i in 0 until n) {
                val t = i.toDouble() / sr
                val u = t / durSec
                val white = rng.nextDouble() * 2.0 - 1.0
                // Breath puff envelope (fast soft swell 0..75ms -> airy taper)
                val env = min(1.0, t / 0.065) * kotlin.math.exp(-((t - 0.065).coerceAtLeast(0.0)) * 7.8)
                // Formant 1 (warm air stream ~390 Hz)
                val f1 = (2.0 * sin(PI * (390.0 - 110.0 * u) / sr)).coerceIn(0.01, 0.5)
                val hp1 = white - low1 - 0.48 * band1
                band1 += f1 * hp1; low1 += f1 * band1
                // Formant 2 (lip-air rush ~1480 Hz)
                val f2 = (2.0 * sin(PI * (1480.0 - 380.0 * u) / sr)).coerceIn(0.02, 0.7)
                val hp2 = white - low2 - 0.42 * band2
                band2 += f2 * hp2; low2 += f2 * band2
                // Tiny delicate extinguished wick sizzle at 0.18..0.34s
                val sizzle = if (t in 0.16..0.34) (white - band1) * kotlin.math.exp(-(t - 0.16) * 24.0) * 0.14 else 0.0
                buf[i] = (band1 * 0.85 + band2 * 0.55) * env + sizzle
            }
            return toMasteredPcm16(buf, drive = 1.08, peakScale = 0.84)
        }

        // 7. Authentic Magnesium Cake Fountain Sparkler Ignition & Sizzle
        private fun synthSparklerBurst(): ShortArray {
            val durSec = 1.35
            val n = (sr * durSec).toInt()
            val buf = DoubleArray(n)
            val rng = java.util.Random(71L)
            var hpPrev = 0.0
            for (i in 0 until n) {
                val t = i.toDouble() / sr
                val env = min(1.0, t / 0.045) * kotlin.math.exp(-((t - 0.25).coerceAtLeast(0.0)) * 2.1)
                val w = rng.nextDouble() * 2.0 - 1.0
                val hp = w - 0.88 * hpPrev
                hpPrev = w
                // Initial match ignition puff + continuous bright metallic hiss
                val puff = if (t < 0.14) w * kotlin.math.exp(-t * 24.0) * 0.75 else 0.0
                buf[i] = hp * env * 0.42 + puff
            }
            // 68 crisp randomized magnesium micro-crackles!
            for (k in 0 until 68) {
                val pos = ((0.03 + rng.nextDouble() * (durSec - 0.09)) * sr).toInt().coerceIn(0, n - 1)
                val len = 35 + rng.nextInt(70)
                val amp = 0.35 + rng.nextDouble() * 0.55
                for (j in 0 until len) {
                    val idx = pos + j
                    if (idx >= n) break
                    val e = kotlin.math.exp(-j.toDouble() / 12.0)
                    buf[idx] += (rng.nextDouble() * 2.0 - 1.0) * e * amp
                }
            }
            addMultiTapReverb(buf, 0.20, intArrayOf(22, 54), doubleArrayOf(0.45, 0.22))
            return toMasteredPcm16(buf, drive = 1.15, peakScale = 0.86)
        }

        // 8. Patisserie Cake Knife Slice (Chocolate Ganache Snap + Velvet Cream Glide + Porcelain Plate Ping!)
        private fun synthCakeSlice(): ShortArray {
            val durSec = 0.46
            val n = (sr * durSec).toInt()
            val buf = DoubleArray(n)
            val rng = java.util.Random(81L)
            var low = 0.0; var band = 0.0
            for (i in 0 until n) {
                val t = i.toDouble() / sr
                val white = rng.nextDouble() * 2.0 - 1.0
                // Soft smooth frosting/sponge knife glide (0..220ms)
                var sig = 0.0
                if (t < 0.25) {
                    val u = t / 0.25
                    val fc = 640.0 + 480.0 * u
                    val f = (2.0 * sin(PI * fc / sr)).coerceIn(0.01, 0.6)
                    val hp = white - low - 0.52 * band
                    band += f * hp; low += f * band
                    val env = sin(PI * u)
                    sig += band * env * 0.68
                    // Crisp dark chocolate glaze micro-crack at 12..35ms
                    if (t in 0.012..0.042) {
                        val cu = t - 0.012
                        sig += white * kotlin.math.exp(-cu * 140.0) * 0.42
                    }
                }
                // Delicate porcelain plate touch ping at 210ms (2.88 kHz + 4.38 kHz crystal resonance)
                if (t >= 0.20) {
                    val pu = t - 0.20
                    val pEnv = min(1.0, pu / 0.003) * kotlin.math.exp(-pu * 18.0)
                    sig += (sin(2.0 * PI * 2880.0 * pu) * 0.52 + sin(2.0 * PI * 4380.0 * pu) * 0.30 + sin(2.0 * PI * 1440.0 * pu) * 0.18) * pEnv * 0.48
                }
                buf[i] = sig
            }
            addMultiTapReverb(buf, 0.24, intArrayOf(24, 58), doubleArrayOf(0.50, 0.25))
            return toMasteredPcm16(buf, drive = 1.06, peakScale = 0.84)
        }

        // 9. Floating Sky Wish Lantern Release (Warm Flame Air Bloom + Uplifting Celesta Triad)
        private fun synthLanternRelease(): ShortArray {
            val durSec = 0.92
            val n = (sr * durSec).toInt()
            val buf = DoubleArray(n)
            val rng = java.util.Random(91L)
            var low = 0.0; var band = 0.0
            val notes = doubleArrayOf(392.00, 493.88, 587.33, 783.99) // G4, B4, D5, G5
            val starts = doubleArrayOf(0.06, 0.17, 0.28, 0.40)
            for (i in 0 until n) {
                val t = i.toDouble() / sr
                val u = t / durSec
                val white = rng.nextDouble() * 2.0 - 1.0
                // Warm rising flame air whoosh
                val fc = 180.0 + 340.0 * u
                val f = (2.0 * sin(PI * fc / sr)).coerceIn(0.01, 0.45)
                val hp = white - low - 0.55 * band
                band += f * hp; low += f * band
                var sig = band * sin(PI * min(1.0, u * 1.4)) * 0.48
                // Ethereal celesta arpeggio
                for (k in notes.indices) {
                    val dtN = t - starts[k]
                    if (dtN >= 0.0) {
                        val att = min(1.0, dtN / 0.010)
                        val dec = kotlin.math.exp(-dtN * 5.2)
                        val f0 = notes[k]
                        sig += (sin(2.0 * PI * f0 * dtN) * 0.72 + sin(2.0 * PI * f0 * 2.0 * dtN) * 0.20 + sin(2.0 * PI * f0 * 3.0 * dtN) * 0.08) * att * dec * 0.34
                    }
                }
                buf[i] = sig
            }
            addMultiTapReverb(buf, 0.34, intArrayOf(65, 138, 225), doubleArrayOf(0.55, 0.32, 0.18))
            return toMasteredPcm16(buf, drive = 1.04, peakScale = 0.85)
        }

        // 10. Playful Sweet Cake Bite + Sparkling Magical Harp Glissando
        private fun synthSweetBiteChime(): ShortArray {
            val durSec = 0.85
            val n = (sr * durSec).toInt()
            val buf = DoubleArray(n)
            val notes = doubleArrayOf(523.25, 659.25, 783.99, 987.77, 1046.50) // C5 E5 G5 B5 C6
            val starts = doubleArrayOf(0.02, 0.09, 0.16, 0.23, 0.31)
            for (i in 0 until n) {
                val t = i.toDouble() / sr
                var sig = 0.0
                for (k in notes.indices) {
                    val dtN = t - starts[k]
                    if (dtN >= 0.0) {
                        val att = min(1.0, dtN / 0.006)
                        val dec = kotlin.math.exp(-dtN * 6.0)
                        val f0 = notes[k]
                        sig += (sin(2.0 * PI * f0 * dtN) * 0.76 + sin(2.0 * PI * f0 * 2.0 * dtN) * 0.18 + sin(2.0 * PI * f0 * 3.0 * dtN) * 0.06) * att * dec * 0.34
                    }
                }
                buf[i] = sig
            }
            addMultiTapReverb(buf, 0.32, intArrayOf(48, 108, 185), doubleArrayOf(0.52, 0.30, 0.16))
            return toMasteredPcm16(buf, drive = 1.04, peakScale = 0.85)
        }

        // 11. Realistic Party Popper / Confetti Cannon (Pressurized Cork-Pop + Paper Burst + Foil Confetti Shimmer!)
        private fun synthPartyPopper(): ShortArray {
            val durSec = 1.05
            val n = (sr * durSec).toInt()
            val buf = DoubleArray(n)
            val rng = java.util.Random(101L)
            var corkPhase = 0.0
            var hpPrev = 0.0
            val chord = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
            for (i in 0 until n) {
                val t = i.toDouble() / sr
                val white = rng.nextDouble() * 2.0 - 1.0
                // Pressurized cork-pop punch (195 Hz -> 52 Hz in 32ms)
                val cFreq = 195.0 * kotlin.math.exp(-t * 48.0) + 48.0
                corkPhase += 2.0 * PI * cFreq / sr
                val corkPop = sin(corkPhase) * kotlin.math.exp(-t * 28.0) * 1.15
                // Sharp paper tube burst
                val tubeSnap = white * kotlin.math.exp(-t * 42.0) * 1.05
                // Fluttering metallic foil confetti rain (0.06..0.95s)
                val hp = white - 0.85 * hpPrev
                hpPrev = white
                val flutter = 0.55 + 0.45 * sin(t * 58.0) * cos(t * 31.0)
                val foilEnv = if (t > 0.05) min(1.0, (t - 0.05) / 0.08) * kotlin.math.exp(-(t - 0.05) * 2.8) else 0.0
                val confettiShimmer = hp * flutter * foilEnv * 0.46
                // Celebratory shimmer chord
                var chime = 0.0
                if (t > 0.04) {
                    val ct = t - 0.04
                    val ce = min(1.0, ct / 0.015) * kotlin.math.exp(-ct * 3.4)
                    for (cf in chord) chime += sin(2.0 * PI * cf * ct) * ce * 0.14
                }
                buf[i] = corkPop + tubeSnap + confettiShimmer + chime
            }
            addMultiTapReverb(buf, 0.30, intArrayOf(35, 82, 155), doubleArrayOf(0.50, 0.30, 0.16))
            return toMasteredPcm16(buf, drive = 1.28, peakScale = 0.94)
        }
    }

    // ================= PRO AUDIO CONTROLLER (AUTO URL REFRESH + DRIFT-COMPENSATED BEAT DROP + DYNAMIC MIX + 44.1kHz PIANO FALLBACK) =================

    private class BirthdaySoftAudioController(
        private val activity: Activity,
        private val streamUrl: String,
        private val beatDropSec: Int,
        private val songId: String = "",
        private val songTitle: String = "",
        private val songArtist: String = ""
    ) {
        private val ctx: Context = activity.applicationContext
        private var mp: MediaPlayer? = null
        private var chimeThread: Thread? = null
        @Volatile private var released = false
        @Volatile private var muted = false
        @Volatile private var currentVol = 0.025f
        @Volatile private var stageTargetCap = 0.86f
        @Volatile private var activeStage = 0
        @Volatile private var triedFreshRefresh = false
        private var pausedMainMusic = false
        private val fadeHandler = Handler(Looper.getMainLooper())
        private var startAtMs = 0L

        private val rampTask = object : Runnable {
            override fun run() {
                if (released) return
                val elapsedSec = ((System.currentTimeMillis() - startAtMs) / 1000f).coerceAtLeast(0f)
                // Smooth logarithmic studio fader:
                // Act 1 (0..10s): gentle S-curve 0.03 -> 0.54; Act 2 Beat Drop: surges to 0.88; Act 3..7: dynamic stage mix!
                val desiredVol = if (activeStage == 0 && elapsedSec < 10.2f) {
                    val u = (elapsedSec / 10f).coerceIn(0f, 1f)
                    val sCurve = u * u * (3f - 2f * u)
                    0.03f + sCurve * 0.51f
                } else {
                    stageTargetCap
                }
                // Soft cross-dip near the very end of a looped track so 5-minute loops never jump harshly
                var loopDuck = 1f
                try {
                    val p = mp
                    if (p != null && p.isPlaying) {
                        val dur = p.duration
                        val pos = p.currentPosition
                        if (dur > 8000) {
                            val remain = dur - pos
                            if (remain in 1..1500) loopDuck = (remain / 1500f).coerceIn(0.25f, 1f)
                            else if (pos in 0..900 && elapsedSec > 18f) loopDuck = (pos / 900f).coerceIn(0.25f, 1f)
                        }
                    }
                } catch (_: Throwable) {}

                val finalTarget = desiredVol * loopDuck
                currentVol += (finalTarget - currentVol) * 0.16f
                applyVolume()
                fadeHandler.postDelayed(this, 60L)
            }
        }

        fun setStageMixProfile(stageIdx: Int) {
            activeStage = stageIdx
            stageTargetCap = when (stageIdx) {
                0 -> 0.54f // Countdown build-up
                1 -> 0.88f // Fireworks Beat Drop — full cinema energy!
                2 -> 0.56f // Physical Paper Wish Card — warm intimate reading volume
                3 -> 0.68f // Floating Wish Lanterns — dreamy night sky
                4 -> 0.78f // Balloon Pop Party — festive upbeat
                5 -> 0.74f // Mega Cake Cutting — balanced so candle/knife/sparkler foley pop clearly!
                else -> 0.88f // Grand Finale — full celebration!
            }
        }

        private fun applyVolume() {
            val v = if (muted) 0f else currentVol.coerceIn(0f, 1f)
            try { mp?.setVolume(v, v) } catch (_: Throwable) {}
        }

        fun setMuted(m: Boolean) {
            muted = m
            applyVolume()
        }

        fun isMuted(): Boolean = muted

        fun start() {
            released = false
            startAtMs = System.currentTimeMillis()
            try {
                if (NovaMusicEngine.isPlaying) {
                    NovaMusicEngine.togglePlayPause(ctx)
                    pausedMainMusic = true
                }
            } catch (_: Throwable) {}

            fadeHandler.post(rampTask)

            if (streamUrl.startsWith("http", ignoreCase = true)) {
                prepareMediaUrlAsync(streamUrl)
            } else if (songTitle.isNotBlank()) {
                refreshExpiredStreamUrlAndPlay()
            } else {
                startWarmPianoMusicBoxFallback()
            }
        }

        private fun prepareMediaUrlAsync(urlToPlay: String) {
            ioExec.execute {
                if (released) return@execute
                try {
                    try { mp?.release() } catch (_: Throwable) {}
                    val player = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        setDataSource(urlToPlay)
                        isLooping = true
                        setVolume(0.02f, 0.02f)
                        setOnPreparedListener { p ->
                            if (released) {
                                try { p.release() } catch (_: Throwable) {}
                                return@setOnPreparedListener
                            }
                            // MILLISECOND-ACCURATE BEAT-DROP DRIFT COMPENSATION!
                            // Adds exact network buffering latency so beatDropSec ALWAYS hits at Countdown = 0!
                            val prepElapsedMs = (System.currentTimeMillis() - startAtMs).coerceIn(0L, 12_000L)
                            val fadeStartMs = (((beatDropSec - 10).coerceAtLeast(0)) * 1000L + prepElapsedMs).toInt()
                            val dur = try { p.duration } catch (_: Throwable) { 0 }
                            if (dur > 0 && fadeStartMs in 1 until (dur - 4000)) {
                                try { p.seekTo(fadeStartMs) } catch (_: Throwable) {}
                            }
                            applyVolume()
                            try { p.start() } catch (_: Throwable) {}
                        }
                        setOnErrorListener { p, _, _ ->
                            try { p.release() } catch (_: Throwable) {}
                            mp = null
                            if (!triedFreshRefresh && songTitle.isNotBlank()) {
                                refreshExpiredStreamUrlAndPlay()
                            } else {
                                startWarmPianoMusicBoxFallback()
                            }
                            true
                        }
                        prepareAsync()
                    }
                    mp = player
                } catch (_: Throwable) {
                    if (!triedFreshRefresh && songTitle.isNotBlank()) {
                        refreshExpiredStreamUrlAndPlay()
                    } else {
                        startWarmPianoMusicBoxFallback()
                    }
                }
            }
        }

        private fun refreshExpiredStreamUrlAndPlay() {
            if (released || triedFreshRefresh) {
                startWarmPianoMusicBoxFallback()
                return
            }
            triedFreshRefresh = true
            val query = "$songTitle $songArtist".trim()
            if (query.isBlank() || activity.isFinishing || activity.isDestroyed) {
                startWarmPianoMusicBoxFallback()
                return
            }
            mainHandler.post {
                if (released) return@post
                try {
                    NovaMusicEngine.searchOnlineJioSaavnPaged(activity, query, 1) { res ->
                        if (released) return@searchOnlineJioSaavnPaged
                        val matched = res.firstOrNull { songId.isNotBlank() && it.id == songId && it.streamUrl.startsWith("http", true) }
                            ?: res.firstOrNull { it.streamUrl.startsWith("http", true) }
                        if (matched != null) {
                            prepareMediaUrlAsync(matched.streamUrl)
                        } else {
                            startWarmPianoMusicBoxFallback()
                        }
                    }
                } catch (_: Throwable) {
                    startWarmPianoMusicBoxFallback()
                }
            }
        }

        // Studio 44.1 kHz Warm Acoustic Piano + Celesta Music-Box Fallback (zero harsh 8-bit tones!)
        private fun startWarmPianoMusicBoxFallback() {
            if (released || chimeThread != null) return
            chimeThread = Thread {
                var track: AudioTrack? = null
                try {
                    val sr = 44100
                    val minBuf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                    track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sr)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(minBuf.coerceAtLeast(sr))
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()
                    track.play()
                    // Melody + Warm Piano Bass Harmony (melodyHz, bassHz, durationMs)
                    val score = arrayOf(
                        Triple(261.63, 130.81, 360), Triple(261.63, 130.81, 220), Triple(293.66, 174.61, 560),
                        Triple(261.63, 130.81, 560), Triple(349.23, 174.61, 560), Triple(329.63, 130.81, 960),
                        Triple(261.63, 130.81, 360), Triple(261.63, 130.81, 220), Triple(293.66, 196.00, 560),
                        Triple(261.63, 196.00, 560), Triple(392.00, 196.00, 560), Triple(349.23, 174.61, 960),
                        Triple(261.63, 130.81, 360), Triple(261.63, 130.81, 220), Triple(523.25, 130.81, 560),
                        Triple(440.00, 174.61, 560), Triple(349.23, 174.61, 560), Triple(329.63, 130.81, 560),
                        Triple(293.66, 196.00, 880),
                        Triple(466.16, 116.54, 360), Triple(466.16, 116.54, 220), Triple(440.00, 174.61, 560),
                        Triple(349.23, 174.61, 560), Triple(392.00, 196.00, 560), Triple(349.23, 174.61, 1080)
                    )
                    var ni = 0
                    while (!released) {
                        val (melHz, bassHz, durMs) = score[ni % score.size]
                        ni++
                        val totalSamples = (sr * durMs) / 1000
                        val buf = ShortArray(totalSamples)
                        val volScale = if (muted) 0f else (currentVol * 0.52f)
                        for (i in 0 until totalSamples) {
                            val t = i.toDouble() / sr.toDouble()
                            val envM = (min(1.0, i / 420.0) * kotlin.math.exp(-t * 3.1)).toFloat()
                            val envB = (min(1.0, i / 650.0) * kotlin.math.exp(-t * 2.1)).toFloat()
                            val mel = sin(2.0 * PI * melHz * t) * 0.68 + sin(2.0 * PI * melHz * 2.0 * t) * 0.22 + sin(2.0 * PI * melHz * 3.0 * t) * 0.08
                            val bass = sin(2.0 * PI * bassHz * t) * 0.65 + sin(2.0 * PI * bassHz * 2.0 * t) * 0.25
                            val mix = kotlin.math.tanh((mel * envM * 0.72 + bass * envB * 0.36) * volScale * 1.4)
                            buf[i] = (mix * 21000.0).toInt().coerceIn(-32767, 32767).toShort()
                        }
                        if (!released) track.write(buf, 0, buf.size)
                    }
                } catch (_: Throwable) {
                } finally {
                    try { track?.stop(); track?.release() } catch (_: Throwable) {}
                }
            }.apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY + 1
                start()
            }
        }

        fun release() {
            released = true
            fadeHandler.removeCallbacks(rampTask)
            try { mp?.stop() } catch (_: Throwable) {}
            try { mp?.release() } catch (_: Throwable) {}
            mp = null
            chimeThread = null
            if (pausedMainMusic) {
                pausedMainMusic = false
                mainHandler.postDelayed({
                    try {
                        if (!NovaMusicEngine.isPlaying) NovaMusicEngine.togglePlayPause(ctx)
                    } catch (_: Throwable) {}
                }, 420L)
            }
        }
    }

    // ================= SHARED STUDIO ATMOSPHERE & PROCEDURAL PAPER TEXTURE HELPERS =================

    private fun createArchivalPaperTextureBitmap(baseCol: Int, grainDarkCol: Int, grainLightCol: Int, seed: Long): Bitmap {
        val sz = 128
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val pix = IntArray(sz * sz)
        val br = Color.red(baseCol)
        val bg = Color.green(baseCol)
        val bb = Color.blue(baseCol)
        val dr = Color.red(grainDarkCol)
        val dg = Color.green(grainDarkCol)
        val db = Color.blue(grainDarkCol)
        val lr = Color.red(grainLightCol)
        val lg = Color.green(grainLightCol)
        val lb = Color.blue(grainLightCol)
        val r = java.util.Random(seed)
        for (y in 0 until sz) {
            val rowBias = if (y % 4 == 0) 0.05f else 0f
            for (x in 0 until sz) {
                val colBias = if (x % 6 == 0) 0.035f else 0f
                val n = r.nextFloat()
                val mix = when {
                    n < 0.32f -> -(0.04f + r.nextFloat() * 0.07f + rowBias)
                    n > 0.72f -> (0.04f + r.nextFloat() * 0.07f + colBias)
                    else -> (r.nextFloat() - 0.5f) * 0.04f
                }
                val cr: Int
                val cg: Int
                val cb: Int
                if (mix < 0f) {
                    val t = (-mix).coerceIn(0f, 0.28f)
                    cr = (br + (dr - br) * t).toInt().coerceIn(0, 255)
                    cg = (bg + (dg - bg) * t).toInt().coerceIn(0, 255)
                    cb = (bb + (db - bb) * t).toInt().coerceIn(0, 255)
                } else {
                    val t = mix.coerceIn(0f, 0.28f)
                    cr = (br + (lr - br) * t).toInt().coerceIn(0, 255)
                    cg = (bg + (lg - bg) * t).toInt().coerceIn(0, 255)
                    cb = (bb + (lb - bb) * t).toInt().coerceIn(0, 255)
                }
                pix[y * sz + x] = (0xFF shl 24) or (cr shl 16) or (cg shl 8) or cb
            }
        }
        bmp.setPixels(pix, 0, sz, 0, 0, sz, sz)
        return bmp
    }

    // ================= ACT 1: CINEMATIC COSMIC HOROLOGY 10s COUNTDOWN VIEW =================

    private class BirthdayOrbitalCountdownView(
        ctx: Context,
        private val partnerName: String,
        private val songTitle: String
    ) : View(ctx) {
        private val d = resources.displayMetrics.density
        private var progress = 0f
        private var currentSec = 10
        private var secPop = 1f

        private val starCount = 56
        private val sx = FloatArray(starCount)
        private val sy = FloatArray(starCount)
        private val sPhase = FloatArray(starCount)
        private val sSize = FloatArray(starCount)

        private val bokehCount = 16
        private val bx = FloatArray(bokehCount)
        private val by = FloatArray(bokehCount)
        private val bRad = FloatArray(bokehCount)
        private val bCol = IntArray(bokehCount)
        private val bPhase = FloatArray(bokehCount)

        private val bgPaint = Paint()
        private val bokehPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val outerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f * d }
        private val innerFiligreePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.0f * d }
        private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        private val trackArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 6.8f * d; color = Color.argb(42, 255, 255, 255)
        }
        private val progressGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 13f * d; strokeCap = Paint.Cap.ROUND
        }
        private val progressArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 6.4f * d; strokeCap = Paint.Cap.ROUND
        }
        private val dialFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val dialGlassSheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val dialRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.0f * d }
        private val numShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 80f * d
            typeface = Typeface.create("serif", Typeface.BOLD)
            color = Color.argb(150, 0, 0, 0)
        }
        private val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 80f * d
            typeface = Typeface.create("serif", Typeface.BOLD)
        }
        private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 11.4f * d
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.26f
            color = Color.parseColor("#F5D67B")
        }
        private val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 14.4f * d
            typeface = Typeface.create("serif", Typeface.ITALIC)
            color = Color.parseColor("#F1F5F9")
        }
        private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 11.2f * d
            color = Color.parseColor("#94A3B8")
        }
        private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val orbDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val arcRect = RectF()
        private val glassClip = Path()
        private val barRect = RectF()

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w <= 0 || h <= 0) return
            val cx = w * 0.5f
            val cy = h * 0.45f
            val r = min(w, h) * 0.31f

            val rng = java.util.Random(77L)
            val bPalette = intArrayOf(
                Color.parseColor("#FDE047"), Color.parseColor("#F472B6"),
                Color.parseColor("#38BDF8"), Color.parseColor("#C084FC")
            )
            for (i in 0 until starCount) {
                sx[i] = rng.nextFloat() * w
                sy[i] = rng.nextFloat() * h
                sPhase[i] = rng.nextFloat() * 6.28f
                sSize[i] = (0.8f + rng.nextFloat() * 1.4f) * d
            }
            for (i in 0 until bokehCount) {
                bx[i] = rng.nextFloat() * w
                by[i] = rng.nextFloat() * h
                bRad[i] = (14f + rng.nextFloat() * 34f) * d
                bCol[i] = bPalette[i % bPalette.size]
                bPhase[i] = rng.nextFloat() * 6.28f
            }

            bgPaint.shader = RadialGradient(
                cx, cy, h * 0.78f,
                intArrayOf(Color.parseColor("#131C3A"), Color.parseColor("#080D1F"), Color.parseColor("#03050C")),
                floatArrayOf(0f, 0.54f, 1f), Shader.TileMode.CLAMP
            )
            auraPaint.shader = RadialGradient(
                cx, cy, r * 2.05f,
                intArrayOf(Color.argb(105, 250, 204, 21), Color.argb(46, 244, 114, 182), Color.argb(28, 56, 189, 248), Color.TRANSPARENT),
                floatArrayOf(0f, 0.42f, 0.72f, 1f), Shader.TileMode.CLAMP
            )
            progressGlowPaint.shader = LinearGradient(
                cx - r, cy - r, cx + r, cy + r,
                intArrayOf(Color.argb(85, 56, 189, 248), Color.argb(115, 253, 224, 71), Color.argb(95, 244, 114, 182)),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
            progressArcPaint.shader = LinearGradient(
                cx - r, cy - r, cx + r, cy + r,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"), Color.parseColor("#F472B6")),
                floatArrayOf(0f, 0.40f, 0.74f, 1f), Shader.TileMode.CLAMP
            )
            dialFillPaint.shader = RadialGradient(
                cx - r * 0.2f, cy - r * 0.28f, r * 1.15f,
                intArrayOf(Color.argb(235, 24, 34, 58), Color.argb(245, 9, 13, 26), Color.argb(252, 4, 6, 14)),
                floatArrayOf(0f, 0.65f, 1f), Shader.TileMode.CLAMP
            )
            dialGlassSheenPaint.shader = LinearGradient(
                cx, cy - r * 0.9f, cx, cy + r * 0.1f,
                intArrayOf(Color.argb(46, 255, 255, 255), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP
            )
            dialRimPaint.shader = LinearGradient(
                cx - r, cy - r, cx + r, cy + r,
                intArrayOf(Color.parseColor("#FEF08A"), Color.parseColor("#B4882D"), Color.parseColor("#FFFBEB"), Color.parseColor("#38BDF8")),
                floatArrayOf(0f, 0.35f, 0.68f, 1f), Shader.TileMode.CLAMP
            )
            numPaint.shader = LinearGradient(
                cx, cy - 42f * d, cx, cy + 40f * d,
                intArrayOf(Color.WHITE, Color.parseColor("#FEF08A"), Color.parseColor("#D4AF37")),
                floatArrayOf(0f, 0.58f, 1f), Shader.TileMode.CLAMP
            )
            outerRingPaint.shader = LinearGradient(
                cx - r * 1.28f, cy, cx + r * 1.28f, cy,
                intArrayOf(Color.argb(28, 245, 214, 123), Color.argb(195, 254, 240, 138), Color.argb(40, 56, 189, 248)),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            innerFiligreePaint.color = Color.argb(72, 245, 214, 123)
        }

        fun updateProgress(p: Float, sec: Int, pop: Float) {
            progress = p.coerceIn(0f, 1f)
            currentSec = sec.coerceIn(1, 10)
            secPop = pop
            postInvalidateOnAnimation()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val cx = w * 0.5f
            val cy = h * 0.45f
            val r = min(w, h) * 0.31f

            canvas.drawRect(0f, 0f, w, h, bgPaint)

            starPaint.color = Color.WHITE
            for (i in 0 until starCount) {
                val tw = abs(sin((progress * 18f + sPhase[i]).toDouble())).toFloat()
                starPaint.alpha = (45 + 145 * tw).toInt().coerceIn(30, 195)
                canvas.drawCircle(sx[i], sy[i], sSize[i], starPaint)
            }

            for (i in 0 until bokehCount) {
                val driftY = (by[i] - progress * 56f * d + h) % h
                val driftX = bx[i] + sin((progress * 6f + bPhase[i]).toDouble()).toFloat() * 14f * d
                val col = bCol[i]
                bokehPaint.color = Color.argb(18, Color.red(col), Color.green(col), Color.blue(col))
                canvas.drawCircle(driftX, driftY, bRad[i], bokehPaint)
            }

            val pulseScale = 0.94f + 0.12f * sin(progress * 10f * PI.toFloat() * 2f)
            canvas.save()
            canvas.scale(pulseScale, pulseScale, cx, cy)
            canvas.drawCircle(cx, cy, r * 2.0f, auraPaint)
            canvas.restore()

            val orbitR = r * 1.27f
            canvas.save()
            canvas.rotate(progress * 180f, cx, cy)
            canvas.drawCircle(cx, cy, orbitR, outerRingPaint)
            orbDotPaint.color = Color.argb(75, 254, 240, 138)
            canvas.drawCircle(cx + orbitR, cy, 8.5f * d, orbDotPaint)
            orbDotPaint.color = Color.parseColor("#FEF08A")
            canvas.drawCircle(cx + orbitR, cy, 3.8f * d, orbDotPaint)
            orbDotPaint.color = Color.argb(70, 56, 189, 248)
            canvas.drawCircle(cx - orbitR, cy, 7.2f * d, orbDotPaint)
            orbDotPaint.color = Color.parseColor("#7DD3FC")
            canvas.drawCircle(cx - orbitR, cy, 3.0f * d, orbDotPaint)
            canvas.restore()

            val litTicks = (progress * 60f).toInt().coerceIn(0, 60)
            val tickInner = r * 1.07f
            for (i in 0 until 60) {
                val angle = Math.toRadians(i * 6.0 - 90.0)
                val isMajor = i % 5 == 0
                val len = if (isMajor) 10.5f * d else 4.8f * d
                val isLit = i <= litTicks
                tickPaint.strokeWidth = if (isMajor) 2.4f * d else 1.2f * d
                tickPaint.color = when {
                    isLit && isMajor -> Color.parseColor("#FEF08A")
                    isLit -> Color.argb(225, 125, 211, 252)
                    else -> Color.argb(48, 226, 232, 240)
                }
                val ca = cos(angle).toFloat()
                val sa = sin(angle).toFloat()
                canvas.drawLine(
                    cx + tickInner * ca, cy + tickInner * sa,
                    cx + (tickInner + len) * ca, cy + (tickInner + len) * sa,
                    tickPaint
                )
            }

            val dialR = r * 0.89f
            canvas.drawCircle(cx, cy, dialR, dialFillPaint)
            canvas.save()
            glassClip.reset()
            glassClip.addCircle(cx, cy, dialR - 1.5f * d, Path.Direction.CW)
            canvas.clipPath(glassClip)
            canvas.drawOval(cx - dialR * 0.92f, cy - dialR * 1.15f, cx + dialR * 0.92f, cy - dialR * 0.05f, dialGlassSheenPaint)
            canvas.restore()
            canvas.drawCircle(cx, cy, dialR, dialRimPaint)
            canvas.drawCircle(cx, cy, dialR * 0.86f, innerFiligreePaint)

            arcRect.set(cx - r * 0.97f, cy - r * 0.97f, cx + r * 0.97f, cy + r * 0.97f)
            canvas.drawArc(arcRect, -90f, 360f, false, trackArcPaint)
            val sweep = (progress * 360f).coerceAtLeast(4f)
            canvas.drawArc(arcRect, -90f, sweep, false, progressGlowPaint)
            canvas.drawArc(arcRect, -90f, sweep, false, progressArcPaint)

            val numStr = currentSec.toString()
            val fm = numPaint.fontMetrics
            val baseline = cy - (fm.ascent + fm.descent) * 0.5f - 2f * d
            canvas.save()
            val numScale = 0.88f + 0.18f * secPop
            canvas.scale(numScale, numScale, cx, cy)
            canvas.drawText(numStr, cx, baseline + 3f * d, numShadowPaint)
            canvas.drawText(numStr, cx, baseline, numPaint)
            canvas.restore()

            canvas.drawText("GRAND PARTY FOR ${partnerName.uppercase(Locale.ENGLISH).take(16)}", cx, cy - r * 1.50f, badgePaint)

            val caption = when {
                currentSec >= 8 -> "Get ready… a 5-minute birthday celebration begins"
                currentSec >= 5 -> "Lighting the night sky & unsealing surprises"
                currentSec >= 2 -> "Eyes on the sky… fireworks show incoming"
                else -> "Happy Birthday…"
            }
            canvas.drawText(caption, cx, cy + r * 1.48f, captionPaint)

            val waveCy = cy + r * 1.74f
            val barCount = 11
            val barGap = 8.0f * d
            val startX = cx - ((barCount - 1) * barGap) * 0.5f
            for (bi in 0 until barCount) {
                val ph = progress * 48f + bi * 0.82f
                val hBar = (4f + abs(sin(ph.toDouble())).toFloat() * (8f + progress * 11f)) * d
                wavePaint.color = when (bi % 3) {
                    0 -> Color.argb(205, 253, 224, 71)
                    1 -> Color.argb(195, 125, 211, 252)
                    else -> Color.argb(195, 244, 114, 182)
                }
                val bxPos = startX + bi * barGap
                barRect.set(bxPos - 1.8f * d, waveCy - hBar * 0.5f, bxPos + 1.8f * d, waveCy + hBar * 0.5f)
                canvas.drawRoundRect(barRect, 2f * d, 2f * d, wavePaint)
            }

            if (songTitle.isNotBlank()) {
                canvas.drawText("♪  ${songTitle.take(30)}  •  Soft Fade-In", cx, waveCy + 26f * d, subPaint)
            } else {
                canvas.drawText("♪  Soft Birthday Music Box  •  Live Party Sync", cx, waveCy + 26f * d, subPaint)
            }
        }
    }

    // ================= ACT 2: GRAND 4-CHAPTER 45s INTERACTIVE FIREWORKS + MULTI-MESSAGE SKY WRITING =================

    private class BirthdayFireworksCanvasView(
        ctx: Context,
        private val line1: String,
        private val line2: String,
        private val extraWish: String,
        private val partyYear: Int,
        private val onChapterChanged: (Int, String) -> Unit,
        private val onUserSkyTap: (Float, Float) -> Unit,
        private val sfx: BirthdayProFoleySfxEngine? = null
    ) : View(ctx) {
        private val d = resources.displayMetrics.density
        private val rng = java.util.Random(2027L)

        // 1. Free Aerial Firework Sparks with Real Motion-History Trails
        private val maxP = 1450
        private val px = FloatArray(maxP)
        private val py = FloatArray(maxP)
        private val pPrevX = FloatArray(maxP)
        private val pPrevY = FloatArray(maxP)
        private val pvx = FloatArray(maxP)
        private val pvy = FloatArray(maxP)
        private val pLife = FloatArray(maxP)
        private val pMaxLife = FloatArray(maxP)
        private val pCol = IntArray(maxP)
        private val pRad = FloatArray(maxP)
        private val pGrav = FloatArray(maxP)
        private val pDrag = FloatArray(maxP)
        private val pTwinkle = BooleanArray(maxP)
        private val pCrackle = BooleanArray(maxP)
        private var pCursor = 0

        // 2. Illuminated Pyrotechnic Smoke Puffs
        private val maxSmoke = 84
        private val smX = FloatArray(maxSmoke)
        private val smY = FloatArray(maxSmoke)
        private val smVx = FloatArray(maxSmoke)
        private val smVy = FloatArray(maxSmoke)
        private val smRad = FloatArray(maxSmoke)
        private val smLife = FloatArray(maxSmoke)
        private val smMaxLife = FloatArray(maxSmoke)
        private val smCol = IntArray(maxSmoke)
        private var smCursor = 0

        // 3. Multi-Chapter Particle-Written Sky Formations (4 Full Chapters — Text + Heart + Year + Finale!)
        private var textPCount = 0
        private val maxTextP = 960
        private val tpX = FloatArray(maxTextP)
        private val tpY = FloatArray(maxTextP)
        private val tpTargetX = FloatArray(maxTextP)
        private val tpTargetY = FloatArray(maxTextP)
        private val tpCol = IntArray(maxTextP)
        private val tpPhase = FloatArray(maxTextP)
        private val tpSize = FloatArray(maxTextP)
        private val tpActive = BooleanArray(maxTextP)
        private var currentChapter = -1
        private var currentChapterFired = false

        // 4. Launching Aerial Rockets
        private val maxRockets = 22
        private val rx = FloatArray(maxRockets)
        private val ry = FloatArray(maxRockets)
        private val rStartX = FloatArray(maxRockets)
        private val rStartY = FloatArray(maxRockets)
        private val rtx = FloatArray(maxRockets)
        private val rty = FloatArray(maxRockets)
        private val rProg = FloatArray(maxRockets) { 1f }
        private val rSpeed = FloatArray(maxRockets) { 1.85f }
        private val rCol = IntArray(maxRockets)
        private val rCol2 = IntArray(maxRockets)
        private val rKind = IntArray(maxRockets) // 0=willow, 1=double-ring, 2=heart, 3=chrysanthemum, 4=igniteChapter

        // 5. Night Sky Stars + Crescent Moon + Distant Skyline
        private val starCount = 104
        private val sx = FloatArray(starCount)
        private val sy = FloatArray(starCount)
        private val sp = FloatArray(starCount)
        private val sRad = FloatArray(starCount)

        private var flashAlpha = 0f
        private var flashCol = Color.parseColor("#FDE047")
        private var flashX = 0f
        private var flashY = 0f

        private val bgPaint = Paint()
        private val horizonPaint = Paint()
        private val hillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#030610") }
        private val hillPath = Path()
        private val pPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val smokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
        }
        private val rocketTrailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = 2.6f * d
        }

        private val goldCols = intArrayOf(Color.parseColor("#FFFBEB"), Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"), Color.parseColor("#FB923C"))
        private val pinkCols = intArrayOf(Color.parseColor("#FCE7F3"), Color.parseColor("#F472B6"), Color.parseColor("#EC4899"), Color.parseColor("#FB7185"))
        private val blueCols = intArrayOf(Color.parseColor("#E0F2FE"), Color.parseColor("#38BDF8"), Color.parseColor("#60A5FA"), Color.parseColor("#22D3EE"))
        private val purpleCols = intArrayOf(Color.parseColor("#F3E8FF"), Color.parseColor("#C084FC"), Color.parseColor("#A855F7"), Color.parseColor("#818CF8"))
        private val allHeroCols = intArrayOf(
            Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"),
            Color.parseColor("#F472B6"), Color.parseColor("#FB7185"),
            Color.parseColor("#38BDF8"), Color.parseColor("#67E8F9"),
            Color.parseColor("#C084FC"), Color.parseColor("#A855F7")
        )

        private var running = false
        private var startMs = 0L
        private var lastMs = 0L
        private var elapsedMs = 0L
        private var nextAutoShellMs = 0L
        private var dripTimer = 0f

        private val frameTicker = object : Runnable {
            override fun run() {
                if (!running) return
                val now = System.currentTimeMillis()
                val dt = ((now - lastMs).coerceIn(6L, 34L)) / 1000f
                lastMs = now
                elapsedMs = now - startMs
                stepSimulation(dt)
                postInvalidateOnAnimation()
                postOnAnimation(this)
            }
        }

        private fun dissolveActiveTextIntoFallingSparks() {
            for (i in 0 until textPCount) {
                if (!tpActive[i]) continue
                if (i % 2 == 0) {
                    val ang = rng.nextFloat() * (2f * PI.toFloat())
                    val spd = (24f + rng.nextFloat() * 78f) * d
                    emitSpark(
                        tpX[i], tpY[i], cos(ang) * spd, sin(ang) * spd - 16f * d,
                        life = 0.85f + rng.nextFloat() * 0.55f,
                        col = tpCol[i], rad = tpSize[i] * 0.9f,
                        grav = 95f * d, drag = 0.95f, twinkle = true
                    )
                }
                tpActive[i] = false
            }
        }

        private fun buildChapterFormation(chapterIdx: Int) {
            val w = width; val h = height
            if (w < 80 || h < 120) return
            dissolveActiveTextIntoFallingSparks()
            textPCount = 0
            currentChapter = chapterIdx
            currentChapterFired = false

            val nameClean = line2.trim().ifBlank { "STAR" }.uppercase(Locale.ENGLISH)
            val l1Clean = line1.trim().ifBlank { "HAPPY BIRTHDAY" }.uppercase(Locale.ENGLISH)
            val wishClean = extraWish.trim().ifBlank { "STAY BLESSED" }.uppercase(Locale.ENGLISH)

            val scale = 0.5f
            val bw = (w * scale).toInt().coerceIn(180, 620)
            val bh = (h * scale).toInt().coerceIn(260, 900)
            val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
                letterSpacing = 0.08f
            }

            fun sampleText(text: String, cyNorm: Float, maxWNorm: Float, maxSp: Float, budget: Int, paletteMode: Int, szScale: Float) {
                if (text.isBlank()) return
                c.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
                var ts = maxSp * d * scale
                tp.textSize = ts
                val maxW = bw * maxWNorm
                val measured = tp.measureText(text)
                if (measured > maxW && measured > 1f) {
                    ts *= (maxW / measured)
                    tp.textSize = ts
                }
                val fm = tp.fontMetrics
                val cy = bh * cyNorm
                c.drawText(text, bw * 0.5f, cy - (fm.ascent + fm.descent) * 0.5f, tp)

                val minY = (cy + fm.ascent - 6f).toInt().coerceIn(0, bh - 1)
                val maxY = (cy + fm.descent + 6f).toInt().coerceIn(0, bh - 1)
                val pixels = IntArray(bw * (maxY - minY + 1))
                bmp.getPixels(pixels, 0, bw, 0, minY, bw, maxY - minY + 1)

                val candidates = ArrayList<Int>(budget * 3)
                for (yy in minY..maxY step 2) {
                    val rowOff = (yy - minY) * bw
                    for (xx in 0 until bw step 2) {
                        if (((pixels[rowOff + xx] ushr 24) and 0xFF) > 128) {
                            candidates.add((xx shl 16) or yy)
                        }
                    }
                }
                if (candidates.isEmpty()) return

                val takeCount = min(budget, maxTextP - textPCount)
                if (takeCount <= 0) return
                val pickStep = (candidates.size.toFloat() / takeCount.toFloat()).coerceAtLeast(1f)
                val burstY = h * cyNorm
                var acc = 0f
                var added = 0
                while (added < takeCount && acc.toInt() < candidates.size && textPCount < maxTextP) {
                    val packed = candidates[acc.toInt()]
                    acc += pickStep
                    val gx = ((packed ushr 16) and 0xFFFF) / scale
                    val gy = (packed and 0xFFFF) / scale
                    val idx = textPCount++
                    tpTargetX[idx] = gx
                    tpTargetY[idx] = gy
                    val cluster = ((gx / w.toFloat()).coerceIn(0.15f, 0.85f) * 3f).toInt().coerceIn(0, 2)
                    val ox = if (cluster == 0) w * 0.28f else if (cluster == 1) w * 0.50f else w * 0.72f
                    tpX[idx] = ox + (rng.nextFloat() - 0.5f) * 20f * d
                    tpY[idx] = burstY + (rng.nextFloat() - 0.5f) * 20f * d
                    tpActive[idx] = false
                    tpPhase[idx] = rng.nextFloat() * 6.28f
                    tpSize[idx] = (1.55f + rng.nextFloat() * 0.95f) * d * szScale

                    val xr = (gx / w.toFloat()).coerceIn(0f, 1f)
                    tpCol[idx] = when (paletteMode) {
                        0 -> if (rng.nextFloat() < 0.22f) Color.WHITE else goldCols[rng.nextInt(goldCols.size)]
                        1 -> when {
                            rng.nextFloat() < 0.20f -> Color.WHITE
                            xr < 0.28f -> goldCols[rng.nextInt(goldCols.size)]
                            xr < 0.54f -> pinkCols[rng.nextInt(pinkCols.size)]
                            xr < 0.78f -> blueCols[rng.nextInt(blueCols.size)]
                            else -> purpleCols[rng.nextInt(purpleCols.size)]
                        }
                        2 -> if (rng.nextFloat() < 0.22f) Color.WHITE else if (rng.nextFloat() < 0.55f) pinkCols[rng.nextInt(pinkCols.size)] else goldCols[rng.nextInt(goldCols.size)]
                        else -> if (rng.nextFloat() < 0.22f) Color.WHITE else if (xr < 0.5f) blueCols[rng.nextInt(blueCols.size)] else purpleCols[rng.nextInt(purpleCols.size)]
                    }
                    added++
                }
            }

            fun sampleHeartEmblem(cxNorm: Float, cyNorm: Float, scaleRad: Float, count: Int) {
                val cxH = w * cxNorm
                val cyH = h * cyNorm
                val take = min(count, maxTextP - textPCount)
                for (k in 0 until take) {
                    val t = (k.toFloat() / take.toFloat()) * (2f * PI.toFloat())
                    val hx = 16f * sin(t) * sin(t) * sin(t)
                    val hy = -(13f * cos(t) - 5f * cos(2f * t) - 2f * cos(3f * t) - cos(4f * t))
                    val idx = textPCount++
                    tpTargetX[idx] = cxH + hx * scaleRad
                    tpTargetY[idx] = cyH + hy * scaleRad
                    tpX[idx] = cxH + (rng.nextFloat() - 0.5f) * 14f * d
                    tpY[idx] = cyH + (rng.nextFloat() - 0.5f) * 14f * d
                    tpActive[idx] = false
                    tpPhase[idx] = rng.nextFloat() * 6.28f
                    tpSize[idx] = (1.9f + rng.nextFloat() * 1.1f) * d
                    tpCol[idx] = if (k % 5 == 0) Color.WHITE else if (k % 2 == 0) pinkCols[rng.nextInt(pinkCols.size)] else goldCols[rng.nextInt(goldCols.size)]
                }
            }

            val label: String
            when (chapterIdx) {
                0 -> {
                    sampleText(l1Clean, 0.39f, 0.88f, 34f, 430, 0, 1.0f)
                    sampleText(nameClean, 0.525f, 0.88f, 58f, 490, 1, 1.22f)
                    label = "1/4  •  $l1Clean $nameClean"
                }
                1 -> {
                    // Giant Glowing Firework Heart + Custom Extra Sky Wish (e.g. STAY BLESSED)!
                    sampleHeartEmblem(0.50f, 0.33f, min(w, h) * 0.0115f, 175)
                    sampleText(wishClean, 0.515f, 0.88f, 42f, 440, 2, 1.12f)
                    sampleText("ALWAYS KEEP SMILING", 0.62f, 0.84f, 22f, 280, 0, 0.90f)
                    label = "2/4  •  $wishClean"
                }
                2 -> {
                    // MAKE A BIG WISH + YEAR (e.g. 2027) in Blue & Purple Electric Fireworks!
                    sampleText("MAKE A BIG WISH", 0.385f, 0.88f, 34f, 420, 3, 1.05f)
                    sampleText(partyYear.toString(), 0.525f, 0.72f, 66f, 380, 1, 1.26f)
                    label = "3/4  •  MAKE A BIG WISH $partyYear"
                }
                else -> {
                    // Grand Finale: SHINE FOREVER + PARTNER NAME!
                    sampleText("SHINE FOREVER", 0.39f, 0.88f, 36f, 430, 0, 1.08f)
                    sampleText(nameClean, 0.53f, 0.88f, 58f, 490, 1, 1.24f)
                    label = "4/4  •  GRAND FINALE"
                }
            }
            bmp.recycle()
            onChapterChanged(chapterIdx, label)
            // Fire a hero rocket straight into center sky to ignite this chapter's firework letters!
            launchRocket(w * 0.50f, h * 0.45f, allHeroCols[chapterIdx % allHeroCols.size], Color.WHITE, 4, speed = 2.45f)
        }

        private fun igniteCurrentChapter() {
            currentChapterFired = true
            sfx?.playFireworkBurst(heavy = true, crackle = true)
            val w = width.toFloat(); val h = height.toFloat()
            val cFlash = allHeroCols[(currentChapter.coerceAtLeast(0) * 2) % allHeroCols.size]
            triggerSkyFlash(w * 0.5f, h * 0.46f, cFlash, 0.30f)
            emitSmoke(w * 0.30f, h * 0.45f, cFlash, 3)
            emitSmoke(w * 0.50f, h * 0.46f, Color.parseColor("#38BDF8"), 4)
            emitSmoke(w * 0.70f, h * 0.45f, Color.parseColor("#F472B6"), 3)
            for (cxFrac in floatArrayOf(0.28f, 0.50f, 0.72f)) {
                val cPick = allHeroCols[rng.nextInt(allHeroCols.size)]
                for (k in 0 until 28) {
                    val ang = rng.nextFloat() * (2f * PI.toFloat())
                    val spd = (42f + rng.nextFloat() * 120f) * d
                    emitSpark(
                        w * cxFrac, h * 0.46f, cos(ang) * spd, sin(ang) * spd,
                        life = 0.85f + rng.nextFloat() * 0.55f, col = cPick,
                        rad = (1.5f + rng.nextFloat() * 1.1f) * d, grav = 56f * d, drag = 0.95f, twinkle = true
                    )
                }
            }
            for (i in 0 until textPCount) tpActive[i] = true
        }

        fun launchInteractiveBurstAt(xNorm: Float, yNorm: Float) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val tx = (xNorm.coerceIn(0.08f, 0.92f)) * w
            val ty = (yNorm.coerceIn(0.10f, 0.76f)) * h
            val c1 = allHeroCols[rng.nextInt(allHeroCols.size)]
            val c2 = allHeroCols[rng.nextInt(allHeroCols.size)]
            val kind = rng.nextInt(4)
            launchRocket(tx, ty, c1, c2, kind, speed = 2.35f)
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w <= 0 || h <= 0) return
            bgPaint.shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(Color.parseColor("#02040D"), Color.parseColor("#070D24"), Color.parseColor("#111738"), Color.parseColor("#090C1C")),
                floatArrayOf(0f, 0.42f, 0.82f, 1f), Shader.TileMode.CLAMP
            )
            horizonPaint.shader = RadialGradient(
                w * 0.5f, h * 0.96f, w * 0.88f,
                intArrayOf(Color.argb(68, 245, 158, 11), Color.argb(40, 192, 132, 252), Color.TRANSPARENT),
                floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
            )
            hillPath.reset()
            hillPath.moveTo(0f, h.toFloat())
            hillPath.lineTo(0f, h * 0.92f)
            hillPath.cubicTo(w * 0.22f, h * 0.885f, w * 0.42f, h * 0.935f, w * 0.64f, h * 0.905f)
            hillPath.cubicTo(w * 0.82f, h * 0.885f, w * 0.92f, h * 0.915f, w.toFloat(), h * 0.90f)
            hillPath.lineTo(w.toFloat(), h.toFloat())
            hillPath.close()

            for (i in 0 until starCount) {
                sx[i] = rng.nextFloat() * w
                sy[i] = rng.nextFloat() * h * 0.86f
                sp[i] = rng.nextFloat() * 6.28f
                sRad[i] = (0.7f + rng.nextFloat() * 1.4f) * d
            }
            if (running && currentChapter < 0) {
                buildChapterFormation(0)
            }
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(ev: MotionEvent): Boolean {
            if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
                val w = width.toFloat().coerceAtLeast(1f)
                val h = height.toFloat().coerceAtLeast(1f)
                // Keep outer 11% strips open for side navigation
                if (ev.x < w * 0.11f || ev.x > w * 0.89f) return false
                val xn = (ev.x / w).coerceIn(0.10f, 0.90f)
                val yn = (ev.y / h).coerceIn(0.12f, 0.74f)
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                launchInteractiveBurstAt(xn, yn)
                onUserSkyTap(xn, yn)
                return true
            }
            return false
        }

        fun startShow() {
            if (running) return
            running = true
            startMs = System.currentTimeMillis()
            lastMs = startMs
            elapsedMs = 0L
            nextAutoShellMs = 150L
            currentChapter = -1
            currentChapterFired = false
            flashAlpha = 0f
            for (i in 0 until maxP) pLife[i] = 0f
            for (i in 0 until maxSmoke) smLife[i] = 0f
            for (i in 0 until maxRockets) rProg[i] = 1f
            if (width > 80 && height > 120) {
                buildChapterFormation(0)
            }
            postOnAnimation(frameTicker)
        }

        fun stopShow() {
            running = false
            removeCallbacks(frameTicker)
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            stopShow()
        }

        override fun onVisibilityChanged(changedView: View, visibility: Int) {
            super.onVisibilityChanged(changedView, visibility)
            if (visibility != VISIBLE) removeCallbacks(frameTicker)
            else if (running) postOnAnimation(frameTicker)
        }

        private fun triggerSkyFlash(cx: Float, cy: Float, col: Int, strength: Float = 0.24f) {
            flashX = cx
            flashY = cy
            flashCol = col
            flashAlpha = (flashAlpha + strength).coerceAtMost(0.32f)
        }

        private fun emitSmoke(cx: Float, cy: Float, col: Int, count: Int = 5) {
            for (k in 0 until count) {
                val i = smCursor
                smCursor = (smCursor + 1) % maxSmoke
                smX[i] = cx + (rng.nextFloat() - 0.5f) * 34f * d
                smY[i] = cy + (rng.nextFloat() - 0.5f) * 26f * d
                smVx[i] = (rng.nextFloat() - 0.35f) * 14f * d
                smVy[i] = (-8f - rng.nextFloat() * 14f) * d
                smRad[i] = (24f + rng.nextFloat() * 30f) * d
                smLife[i] = 2.4f + rng.nextFloat() * 1.4f
                smMaxLife[i] = smLife[i]
                smCol[i] = col
            }
        }

        private fun emitSpark(
            x: Float, y: Float, vx: Float, vy: Float,
            life: Float, col: Int, rad: Float, grav: Float, drag: Float,
            twinkle: Boolean, crackle: Boolean = false
        ) {
            val i = pCursor
            pCursor = (pCursor + 1) % maxP
            px[i] = x; py[i] = y
            pPrevX[i] = x; pPrevY[i] = y
            pvx[i] = vx; pvy[i] = vy
            pLife[i] = life; pMaxLife[i] = life
            pCol[i] = col; pRad[i] = rad
            pGrav[i] = grav; pDrag[i] = drag
            pTwinkle[i] = twinkle; pCrackle[i] = crackle
        }

        private fun launchRocket(tx: Float, ty: Float, col1: Int, col2: Int, kind: Int, speed: Float = 1.95f) {
            val h = height.toFloat().coerceAtLeast(1f)
            for (i in 0 until maxRockets) {
                if (rProg[i] >= 1f) {
                    rStartX[i] = tx + (rng.nextFloat() - 0.5f) * 48f * d
                    rStartY[i] = h * 0.94f
                    rx[i] = rStartX[i]; ry[i] = rStartY[i]
                    rtx[i] = tx; rty[i] = ty
                    rProg[i] = 0f
                    rSpeed[i] = speed
                    rCol[i] = col1; rCol2[i] = col2
                    rKind[i] = kind
                    sfx?.playRocketLaunch()
                    return
                }
            }
            explodeShell(tx, ty, col1, col2, kind)
        }

        private fun explodeShell(cx: Float, cy: Float, col1: Int, col2: Int, kind: Int) {
            if (kind == 4) { igniteCurrentChapter(); return }
            sfx?.playFireworkBurst(heavy = (kind == 0 || kind == 3), crackle = (kind == 0 || kind == 3))
            triggerSkyFlash(cx, cy, col1, 0.20f)
            emitSmoke(cx, cy, col1, 5)
            when (kind) {
                0 -> {
                    for (i in 0 until 115) {
                        val ang = rng.nextFloat() * (2f * PI.toFloat())
                        val spd = (42f + rng.nextFloat() * 185f) * d
                        val c = if (i % 4 == 0) Color.WHITE else if (i % 2 == 0) col1 else col2
                        emitSpark(
                            cx, cy, cos(ang) * spd, sin(ang) * spd,
                            life = 1.65f + rng.nextFloat() * 1.05f, col = c,
                            rad = (1.8f + rng.nextFloat() * 1.6f) * d,
                            grav = 98f * d, drag = 0.962f, twinkle = (i % 2 == 0), crackle = (i % 13 == 0)
                        )
                    }
                }
                1 -> {
                    val outerN = 76
                    for (i in 0 until outerN) {
                        val ang = (i.toFloat() / outerN) * (2f * PI.toFloat())
                        val spd = (132f + rng.nextFloat() * 18f) * d
                        emitSpark(
                            cx, cy, cos(ang) * spd, sin(ang) * spd,
                            life = 1.40f + rng.nextFloat() * 0.45f,
                            col = if (i % 5 == 0) Color.WHITE else col1,
                            rad = (2.1f + rng.nextFloat() * 0.9f) * d,
                            grav = 52f * d, drag = 0.960f, twinkle = true
                        )
                    }
                    for (i in 0 until 42) {
                        val ang = rng.nextFloat() * (2f * PI.toFloat())
                        val spd = (36f + rng.nextFloat() * 68f) * d
                        emitSpark(
                            cx, cy, cos(ang) * spd, sin(ang) * spd,
                            life = 1.15f + rng.nextFloat() * 0.4f, col = col2,
                            rad = (1.7f + rng.nextFloat() * 0.9f) * d,
                            grav = 48f * d, drag = 0.955f, twinkle = true
                        )
                    }
                }
                2 -> {
                    val count = 92
                    for (i in 0 until count) {
                        val t = (i.toFloat() / count) * (2f * PI.toFloat())
                        val hx = 16f * sin(t) * sin(t) * sin(t)
                        val hy = -(13f * cos(t) - 5f * cos(2f * t) - 2f * cos(3f * t) - cos(4f * t))
                        val spd = 7.6f * d
                        emitSpark(
                            cx, cy, hx * spd, hy * spd,
                            life = 1.80f + rng.nextFloat() * 0.55f,
                            col = if (i % 4 == 0) Color.WHITE else col1,
                            rad = (2.1f + rng.nextFloat() * 1.1f) * d,
                            grav = 42f * d, drag = 0.968f, twinkle = true
                        )
                    }
                }
                else -> {
                    for (i in 0 until 128) {
                        val ang = rng.nextFloat() * (2f * PI.toFloat())
                        val layerSpd = if (i % 3 == 0) (140f + rng.nextFloat() * 65f) else (55f + rng.nextFloat() * 95f)
                        val spd = layerSpd * d
                        val c = if (i % 5 == 0) Color.WHITE else if (i % 2 == 0) col1 else col2
                        emitSpark(
                            cx, cy, cos(ang) * spd, sin(ang) * spd,
                            life = 1.45f + rng.nextFloat() * 0.75f, col = c,
                            rad = (1.7f + rng.nextFloat() * 1.5f) * d,
                            grav = 72f * d, drag = 0.964f, twinkle = true, crackle = (i % 10 == 0)
                        )
                    }
                }
            }
        }

        private fun stepSimulation(dt: Float) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            // 4-Chapter Continuous 45-Second Choreographed Sky Show!
            val targetChapter = when {
                elapsedMs < 11_000L -> 0
                elapsedMs < 22_000L -> 1
                elapsedMs < 33_000L -> 2
                else -> 3
            }
            if (targetChapter != currentChapter) {
                buildChapterFormation(targetChapter)
            }
            // Safety ignite if rocket took >900ms
            if (!currentChapterFired && (elapsedMs % 11_000L) > 950L) {
                igniteCurrentChapter()
            }

            // Continuous varied multi-height fireworks barrage synchronized across all 4 chapters!
            if (elapsedMs >= nextAutoShellMs) {
                val finaleBoost = targetChapter == 3
                nextAutoShellMs = elapsedMs + (if (finaleBoost) 680L else 1050L) + rng.nextInt(450).toLong()
                val side = rng.nextInt(3)
                val tx = when (side) {
                    0 -> w * (0.14f + rng.nextFloat() * 0.20f)
                    1 -> w * (0.66f + rng.nextFloat() * 0.20f)
                    else -> w * (0.30f + rng.nextFloat() * 0.40f)
                }
                val ty = if (side == 2) h * (0.16f + rng.nextFloat() * 0.12f) else h * (0.18f + rng.nextFloat() * 0.56f)
                val c1 = allHeroCols[rng.nextInt(allHeroCols.size)]
                val c2 = allHeroCols[rng.nextInt(allHeroCols.size)]
                val kind = rng.nextInt(4)
                launchRocket(tx, ty, c1, c2, kind, speed = 1.85f + rng.nextFloat() * 0.45f)
                if (finaleBoost && rng.nextFloat() < 0.65f) {
                    launchRocket(w - tx, h * (0.16f + rng.nextFloat() * 0.18f), Color.parseColor("#FDE047"), c1, 0, speed = 2.05f)
                }
            }

            if (flashAlpha > 0f) flashAlpha = (flashAlpha - dt * 0.65f).coerceAtLeast(0f)

            for (i in 0 until maxRockets) {
                if (rProg[i] >= 1f) continue
                val prevX = rx[i]; val prevY = ry[i]
                rProg[i] = (rProg[i] + dt * rSpeed[i]).coerceAtMost(1f)
                val p = rProg[i]
                val ease = 1f - (1f - p) * (1f - p)
                rx[i] = rStartX[i] + (rtx[i] - rStartX[i]) * p + sin(p * PI).toFloat() * 14f * d
                ry[i] = rStartY[i] + (rty[i] - rStartY[i]) * ease
                emitSpark(
                    rx[i], ry[i],
                    (prevX - rx[i]) * 2.2f + (rng.nextFloat() - 0.5f) * 24f * d,
                    (prevY - ry[i]) * 2.2f + 42f * d,
                    life = 0.26f + rng.nextFloat() * 0.14f,
                    col = Color.parseColor("#FEF08A"),
                    rad = (1.35f + rng.nextFloat() * 0.6f) * d,
                    grav = 62f * d, drag = 0.90f, twinkle = false
                )
                if (p >= 1f) explodeShell(rtx[i], rty[i], rCol[i], rCol2[i], rKind[i])
            }

            dripTimer += dt
            val emitDripNow = dripTimer >= 0.045f
            if (emitDripNow) dripTimer = 0f

            for (i in 0 until textPCount) {
                if (!tpActive[i]) continue
                val springRate = (dt * 6.5f).coerceAtMost(0.38f)
                tpX[i] += (tpTargetX[i] - tpX[i]) * springRate
                tpY[i] += (tpTargetY[i] - tpY[i]) * springRate
                if (emitDripNow && rng.nextFloat() < 0.022f) {
                    emitSpark(
                        tpX[i], tpY[i],
                        (rng.nextFloat() - 0.5f) * 18f * d,
                        (18f + rng.nextFloat() * 34f) * d,
                        life = 0.55f + rng.nextFloat() * 0.45f,
                        col = tpCol[i],
                        rad = (1.15f + rng.nextFloat() * 0.65f) * d,
                        grav = 92f * d, drag = 0.95f, twinkle = true
                    )
                }
            }

            for (i in 0 until maxP) {
                val lf = pLife[i]
                if (lf <= 0f) continue
                pPrevX[i] = px[i]
                pPrevY[i] = py[i]
                val nextLf = lf - dt
                pLife[i] = nextLf
                pvx[i] *= pDrag[i]
                pvy[i] = pvy[i] * pDrag[i] + pGrav[i] * dt
                px[i] += pvx[i] * dt
                py[i] += pvy[i] * dt
                if (pCrackle[i] && nextLf <= 0.14f) {
                    pCrackle[i] = false
                    for (k in 0 until 4) {
                        val a = rng.nextFloat() * (2f * PI.toFloat())
                        val s = (24f + rng.nextFloat() * 44f) * d
                        emitSpark(
                            px[i], py[i], cos(a) * s, sin(a) * s,
                            life = 0.24f + rng.nextFloat() * 0.12f, col = Color.WHITE,
                            rad = 1.3f * d, grav = 55f * d, drag = 0.92f, twinkle = true
                        )
                    }
                }
            }

            for (i in 0 until maxSmoke) {
                val lf = smLife[i]
                if (lf <= 0f) continue
                smLife[i] = lf - dt
                smX[i] += smVx[i] * dt
                smY[i] += smVy[i] * dt
                smRad[i] += 11f * d * dt
            }
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val tSec = elapsedMs / 1000f

            canvas.drawRect(0f, 0f, w, h, bgPaint)
            canvas.drawCircle(w * 0.5f, h * 0.96f, w * 0.88f, horizonPaint)

            if (flashAlpha > 0.005f) {
                glowPaint.color = Color.argb((flashAlpha * 255f).toInt().coerceIn(0, 88), Color.red(flashCol), Color.green(flashCol), Color.blue(flashCol))
                canvas.drawCircle(flashX, flashY, w * 0.65f, glowPaint)
            }

            pPaint.color = Color.WHITE
            for (i in 0 until starCount) {
                val a = (48 + 152 * abs(sin((tSec * 2.2f + sp[i]).toDouble()))).toInt().coerceIn(30, 210)
                pPaint.alpha = a
                canvas.drawCircle(sx[i], sy[i], sRad[i], pPaint)
            }

            for (i in 0 until maxSmoke) {
                val lf = smLife[i]
                if (lf <= 0f) continue
                val ratio = (lf / smMaxLife[i]).coerceIn(0f, 1f)
                val alpha = (ratio * ratio * 30f).toInt().coerceIn(0, 34)
                val col = smCol[i]
                val sr = ((Color.red(col) + 140) / 2).coerceIn(0, 255)
                val sg = ((Color.green(col) + 145) / 2).coerceIn(0, 255)
                val sb = ((Color.blue(col) + 165) / 2).coerceIn(0, 255)
                smokePaint.color = Color.argb(alpha, sr, sg, sb)
                canvas.drawCircle(smX[i], smY[i], smRad[i], smokePaint)
            }

            for (i in 0 until maxRockets) {
                if (rProg[i] >= 1f) continue
                rocketTrailPaint.color = Color.argb(230, 254, 240, 138)
                canvas.drawLine(rx[i], ry[i], rx[i], ry[i] + 24f * d, rocketTrailPaint)
                glowPaint.color = Color.argb(120, 254, 240, 138)
                canvas.drawCircle(rx[i], ry[i], 6.5f * d, glowPaint)
                pPaint.color = Color.WHITE
                canvas.drawCircle(rx[i], ry[i], 2.7f * d, pPaint)
            }

            for (i in 0 until maxP) {
                val lf = pLife[i]
                if (lf <= 0f) continue
                val ratio = (lf / pMaxLife[i]).coerceIn(0f, 1f)
                val tw = if (pTwinkle[i]) (0.62f + 0.38f * abs(sin((tSec * 24f + i * 1.3f).toDouble()).toFloat())) else 1f
                val alpha = (255f * ratio * tw).toInt().coerceIn(0, 255)
                val col = pCol[i]
                val r = pRad[i] * (0.42f + 0.58f * ratio)
                val cr = Color.red(col); val cg = Color.green(col); val cb = Color.blue(col)

                val txEnd = px[i] - (px[i] - pPrevX[i]) * 4.2f
                val tyEnd = py[i] - (py[i] - pPrevY[i]) * 4.2f
                streakPaint.strokeWidth = r * 1.25f
                streakPaint.color = Color.argb((alpha * 0.52f).toInt(), cr, cg, cb)
                canvas.drawLine(txEnd, tyEnd, px[i], py[i], streakPaint)

                glowPaint.color = Color.argb((alpha * 0.24f).toInt(), cr, cg, cb)
                canvas.drawCircle(px[i], py[i], r * 2.9f, glowPaint)
                pPaint.color = Color.argb(alpha, cr, cg, cb)
                canvas.drawCircle(px[i], py[i], r, pPaint)
                if (ratio > 0.55f) {
                    pPaint.color = Color.argb((alpha * 0.78f).toInt(), 255, 255, 255)
                    canvas.drawCircle(px[i], py[i], r * 0.48f, pPaint)
                }
            }

            if (currentChapterFired) {
                val floatY = sin((tSec * 1.85f).toDouble()).toFloat() * 3.2f * d
                glowPaint.color = Color.argb(26, 253, 224, 71)
                canvas.drawOval(w * 0.08f, h * 0.30f + floatY, w * 0.92f, h * 0.64f + floatY, glowPaint)

                for (i in 0 until textPCount) {
                    if (!tpActive[i]) continue
                    val ph = tpPhase[i]
                    val jitterX = sin((tSec * 14f + ph).toDouble()).toFloat() * 0.9f * d
                    val jitterY = cos((tSec * 13f + ph * 1.3f).toDouble()).toFloat() * 0.9f * d
                    val cxP = tpX[i] + jitterX
                    val cyP = tpY[i] + floatY + jitterY
                    val twinkle = 0.66f + 0.34f * abs(sin((tSec * 18f + ph * 2.1f).toDouble()).toFloat())
                    val col = tpCol[i]
                    val cr = Color.red(col); val cg = Color.green(col); val cb = Color.blue(col)
                    val sz = tpSize[i] * (0.85f + 0.30f * twinkle)

                    glowPaint.color = Color.argb((74 * twinkle).toInt().coerceIn(22, 95), cr, cg, cb)
                    canvas.drawCircle(cxP, cyP, sz * 2.75f, glowPaint)
                    pPaint.color = Color.argb((245 * twinkle).toInt().coerceIn(135, 255), cr, cg, cb)
                    canvas.drawCircle(cxP, cyP, sz, pPaint)
                    if (twinkle > 0.78f) {
                        pPaint.color = Color.argb((225 * twinkle).toInt().coerceIn(100, 245), 255, 255, 255)
                        canvas.drawCircle(cxP, cyP, sz * 0.48f, pPaint)
                        streakPaint.strokeWidth = 0.85f * d
                        streakPaint.color = Color.argb((145 * twinkle).toInt(), 255, 255, 255)
                        val flare = sz * 2.2f
                        canvas.drawLine(cxP - flare, cyP, cxP + flare, cyP, streakPaint)
                        canvas.drawLine(cxP, cyP - flare, cxP, cyP + flare, streakPaint)
                    }
                }
            }

            canvas.drawPath(hillPath, hillPaint)
        }
    }

    // ================= ACT 3: REAL PHYSICAL 3D FOLDED PAPER WISH CARD =================

    private class StudioBokehBackdropView(ctx: Context, private val accentCol: Int) : View(ctx) {
        private val d = resources.displayMetrics.density
        private val count = 22
        private val ox = FloatArray(count)
        private val oy = FloatArray(count)
        private val oRad = FloatArray(count)
        private val oSpd = FloatArray(count)
        private val oPhase = FloatArray(count)
        private val bgPaint = Paint()
        private val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private var animT = 0f
        private var lastMs = System.currentTimeMillis()
        private var active = true

        private val ticker = object : Runnable {
            override fun run() {
                if (!active) return
                val now = System.currentTimeMillis()
                val dt = ((now - lastMs).coerceIn(8L, 35L)) / 1000f
                lastMs = now
                animT += dt
                postInvalidateOnAnimation()
                postOnAnimation(this)
            }
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w <= 0 || h <= 0) return
            bgPaint.shader = RadialGradient(
                w * 0.5f, h * 0.44f, h * 0.78f,
                intArrayOf(
                    Color.argb(255, (18 + Color.red(accentCol) / 14).coerceAtMost(48), (16 + Color.green(accentCol) / 16).coerceAtMost(42), (24 + Color.blue(accentCol) / 14).coerceAtMost(54)),
                    Color.parseColor("#0B0D18"),
                    Color.parseColor("#04050B")
                ),
                floatArrayOf(0f, 0.56f, 1f), Shader.TileMode.CLAMP
            )
            val r = java.util.Random(909L)
            for (i in 0 until count) {
                ox[i] = r.nextFloat() * w
                oy[i] = r.nextFloat() * h
                oRad[i] = (6f + r.nextFloat() * 26f) * d
                oSpd[i] = (8f + r.nextFloat() * 14f) * d
                oPhase[i] = r.nextFloat() * 6.28f
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            active = true
            lastMs = System.currentTimeMillis()
            postOnAnimation(ticker)
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            active = false
            removeCallbacks(ticker)
        }

        override fun onVisibilityChanged(changedView: View, visibility: Int) {
            super.onVisibilityChanged(changedView, visibility)
            if (visibility != VISIBLE) removeCallbacks(ticker)
            else if (active) postOnAnimation(ticker)
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            canvas.drawRect(0f, 0f, w, h, bgPaint)
            val cr = Color.red(accentCol); val cg = Color.green(accentCol); val cb = Color.blue(accentCol)
            for (i in 0 until count) {
                val y = (oy[i] - animT * oSpd[i] % h + h) % h
                val x = ox[i] + sin((animT * 0.8f + oPhase[i]).toDouble()).toFloat() * 14f * d
                val pulse = 0.55f + 0.45f * sin((animT * 1.6f + oPhase[i]).toDouble()).toFloat()
                orbPaint.color = Color.argb((22 * pulse).toInt().coerceIn(6, 30), cr, cg, cb)
                canvas.drawCircle(x, y, oRad[i], orbPaint)
                orbPaint.color = Color.argb((75 * pulse).toInt().coerceIn(18, 95), 255, 250, 230)
                canvas.drawCircle(x, y, oRad[i] * 0.14f, orbPaint)
            }
        }
    }

    private class PhysicalPaperCoverView(
        ctx: Context,
        private val cardTheme: String,
        private val titleText: String,
        private val partnerName: String,
        private val year: Int,
        private val dateLabel: String
    ) : View(ctx) {
        private val d = resources.displayMetrics.density
        private var paperBmp: Bitmap? = null
        private val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val coverGradPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val foilStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val foilFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val spineCreasePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val thicknessEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val sheenOverlayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val waxShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.argb(125, 0, 0, 0) }
        private val waxOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val waxInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f * d }
        private val waxHiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.argb(90, 255, 255, 255) }
        private val serifTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER; typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
        }
        private val smallCapsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); letterSpacing = 0.22f
        }
        private val namePlatePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER; typeface = Typeface.create("serif", Typeface.BOLD)
        }
        private val rectF = RectF()
        private val clipPath = Path()
        private val ornPath = Path()
        private val coverRadii = FloatArray(8)
        private var foldLightFactor = 0f

        private val coverCols: IntArray
        private val foilBright: Int
        private val foilMid: Int
        private val foilDark: Int
        private val waxCols: IntArray

        init {
            when (cardTheme) {
                "ROSE_VELVET" -> {
                    coverCols = intArrayOf(Color.parseColor("#3B1324"), Color.parseColor("#250A16"), Color.parseColor("#14050C"))
                    foilBright = Color.parseColor("#FDE2EB")
                    foilMid = Color.parseColor("#F4A4C0")
                    foilDark = Color.parseColor("#A65B76")
                    waxCols = intArrayOf(Color.parseColor("#F472B6"), Color.parseColor("#BE185D"), Color.parseColor("#701037"))
                }
                "MIDNIGHT_SAPPHIRE" -> {
                    coverCols = intArrayOf(Color.parseColor("#132852"), Color.parseColor("#0B1836"), Color.parseColor("#060D21"))
                    foilBright = Color.parseColor("#E0F2FE")
                    foilMid = Color.parseColor("#93C5FD")
                    foilDark = Color.parseColor("#5478A8")
                    waxCols = intArrayOf(Color.parseColor("#FDE68A"), Color.parseColor("#D4AF37"), Color.parseColor("#8A6216"))
                }
                else -> {
                    coverCols = intArrayOf(Color.parseColor("#261E14"), Color.parseColor("#17120C"), Color.parseColor("#0C0906"))
                    foilBright = Color.parseColor("#FEF3C7")
                    foilMid = Color.parseColor("#E5B94C")
                    foilDark = Color.parseColor("#966E1E")
                    waxCols = intArrayOf(Color.parseColor("#DC2626"), Color.parseColor("#991B1B"), Color.parseColor("#5C0D0D"))
                }
            }
        }

        fun setFoldLightFactor(f: Float) {
            foldLightFactor = f.coerceIn(0f, 1f)
            invalidate()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w <= 0 || h <= 0) return
            try { paperBmp?.recycle() } catch (_: Throwable) {}
            paperBmp = createArchivalPaperTextureBitmap(coverCols[1], Color.BLACK, Color.WHITE, 101L)
            paperPaint.shader = BitmapShader(paperBmp!!, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            coverGradPaint.shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(
                    Color.argb(175, Color.red(coverCols[0]), Color.green(coverCols[0]), Color.blue(coverCols[0])),
                    Color.argb(145, Color.red(coverCols[1]), Color.green(coverCols[1]), Color.blue(coverCols[1])),
                    Color.argb(215, Color.red(coverCols[2]), Color.green(coverCols[2]), Color.blue(coverCols[2]))
                ),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            foilStrokePaint.shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(foilBright, foilMid, foilBright, foilDark),
                floatArrayOf(0f, 0.36f, 0.68f, 1f), Shader.TileMode.CLAMP
            )
            foilFillPaint.shader = LinearGradient(
                w * 0.2f, h * 0.15f, w * 0.8f, h * 0.85f,
                intArrayOf(foilBright, foilMid, foilBright),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            spineCreasePaint.shader = LinearGradient(
                0f, 0f, 22f * d, 0f,
                intArrayOf(Color.argb(135, 0, 0, 0), Color.argb(45, 255, 255, 255), Color.TRANSPARENT),
                floatArrayOf(0f, 0.28f, 1f), Shader.TileMode.CLAMP
            )
            serifTitlePaint.shader = foilFillPaint.shader
            namePlatePaint.shader = foilFillPaint.shader
            smallCapsPaint.color = foilMid
            thicknessEdgePaint.color = Color.parseColor("#E8DEC8")
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            try { paperBmp?.recycle() } catch (_: Throwable) {}
            paperBmp = null
        }

        private fun drawCornerFlourish(canvas: Canvas, x: Float, y: Float, sx: Float, sy: Float) {
            canvas.save()
            canvas.translate(x, y)
            canvas.scale(sx, sy)
            ornPath.reset()
            ornPath.moveTo(0f, 22f * d)
            ornPath.lineTo(0f, 4f * d)
            ornPath.quadTo(0f, 0f, 4f * d, 0f)
            ornPath.lineTo(22f * d, 0f)
            ornPath.moveTo(5f * d, 14f * d)
            ornPath.quadTo(5f * d, 5f * d, 14f * d, 5f * d)
            canvas.drawPath(ornPath, foilStrokePaint)
            canvas.drawCircle(7f * d, 7f * d, 1.8f * d, foilFillPaint)
            canvas.restore()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val rad = 14f * d
            val edgeThick = 4.5f * d

            rectF.set(edgeThick, edgeThick * 0.7f, w, h)
            canvas.drawRoundRect(rectF, rad, rad, thicknessEdgePaint)
            thicknessEdgePaint.color = Color.parseColor("#C7B99D")
            canvas.drawRect(w - edgeThick + 1f * d, rad, w - edgeThick + 2.2f * d, h - rad, thicknessEdgePaint)
            thicknessEdgePaint.color = Color.parseColor("#E8DEC8")

            val cw = w - edgeThick
            val ch = h - edgeThick * 0.7f
            rectF.set(0f, 0f, cw, ch)
            coverRadii[0] = 4f * d; coverRadii[1] = 4f * d; coverRadii[2] = rad; coverRadii[3] = rad
            coverRadii[4] = rad; coverRadii[5] = rad; coverRadii[6] = 4f * d; coverRadii[7] = 4f * d
            clipPath.reset()
            clipPath.addRoundRect(rectF, coverRadii, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawRect(0f, 0f, cw, ch, paperPaint)
            canvas.drawRect(0f, 0f, cw, ch, coverGradPaint)

            canvas.drawRect(0f, 0f, 22f * d, ch, spineCreasePaint)
            foilStrokePaint.strokeWidth = 0.8f * d
            canvas.drawLine(11f * d, 10f * d, 11f * d, ch - 10f * d, foilStrokePaint)

            val m1 = 15f * d
            foilStrokePaint.strokeWidth = 1.6f * d
            rectF.set(m1 + 4f * d, m1, cw - m1, ch - m1)
            canvas.drawRoundRect(rectF, 8f * d, 8f * d, foilStrokePaint)
            foilStrokePaint.strokeWidth = 0.8f * d
            rectF.set(m1 + 8.5f * d, m1 + 4.5f * d, cw - m1 - 4.5f * d, ch - m1 - 4.5f * d)
            canvas.drawRoundRect(rectF, 5f * d, 5f * d, foilStrokePaint)

            foilStrokePaint.strokeWidth = 1.4f * d
            drawCornerFlourish(canvas, m1 + 11f * d, m1 + 7f * d, 1f, 1f)
            drawCornerFlourish(canvas, cw - m1 - 7f * d, m1 + 7f * d, -1f, 1f)
            drawCornerFlourish(canvas, m1 + 11f * d, ch - m1 - 7f * d, 1f, -1f)
            drawCornerFlourish(canvas, cw - m1 - 7f * d, ch - m1 - 7f * d, -1f, -1f)

            val centerX = cw * 0.52f
            smallCapsPaint.textSize = 9.4f * d
            canvas.drawText("LIMITED EDITION  •  $year", centerX, ch * 0.165f, smallCapsPaint)

            val crestY = ch * 0.305f
            foilStrokePaint.strokeWidth = 1.3f * d
            canvas.drawCircle(centerX, crestY, 24f * d, foilStrokePaint)
            foilStrokePaint.strokeWidth = 0.75f * d
            canvas.drawCircle(centerX, crestY, 19.5f * d, foilStrokePaint)
            ornPath.reset()
            ornPath.moveTo(centerX, crestY - 12f * d)
            ornPath.quadTo(centerX + 2.5f * d, crestY - 2.5f * d, centerX + 12f * d, crestY)
            ornPath.quadTo(centerX + 2.5f * d, crestY + 2.5f * d, centerX, crestY + 12f * d)
            ornPath.quadTo(centerX - 2.5f * d, crestY + 2.5f * d, centerX - 12f * d, crestY)
            ornPath.quadTo(centerX - 2.5f * d, crestY - 2.5f * d, centerX, crestY - 12f * d)
            ornPath.close()
            canvas.drawPath(ornPath, foilFillPaint)

            val cleanTitle = titleText.ifBlank { "Happy Birthday" }
            serifTitlePaint.textSize = if (cleanTitle.length <= 15) 26f * d else 21f * d
            canvas.drawText(cleanTitle, centerX, ch * 0.495f, serifTitlePaint)

            foilStrokePaint.strokeWidth = 1.0f * d
            canvas.drawLine(centerX - 54f * d, ch * 0.545f, centerX - 10f * d, ch * 0.545f, foilStrokePaint)
            canvas.drawLine(centerX + 10f * d, ch * 0.545f, centerX + 54f * d, ch * 0.545f, foilStrokePaint)
            canvas.drawCircle(centerX, ch * 0.545f, 2.4f * d, foilFillPaint)

            smallCapsPaint.textSize = 9.0f * d
            canvas.drawText("SPECIALLY FOR", centerX, ch * 0.625f, smallCapsPaint)
            val cleanName = partnerName.ifBlank { "You" }.take(18)
            namePlatePaint.textSize = if (cleanName.length <= 11) 22f * d else 17.5f * d
            canvas.drawText(cleanName, centerX, ch * 0.705f, namePlatePaint)

            val waxX = centerX
            val waxY = ch * 0.835f
            val waxR = 23f * d
            canvas.drawCircle(waxX + 2f * d, waxY + 3.5f * d, waxR + 2f * d, waxShadowPaint)
            waxOuterPaint.shader = RadialGradient(
                waxX - waxR * 0.28f, waxY - waxR * 0.30f, waxR * 1.25f,
                waxCols, floatArrayOf(0f, 0.58f, 1f), Shader.TileMode.CLAMP
            )
            ornPath.reset()
            for (k in 0 until 24) {
                val a = k * (2.0 * PI / 24.0)
                val wobble = 1.0 + 0.065 * sin(k * 3.0) + 0.04 * cos(k * 5.0)
                val pxW = waxX + (waxR * wobble * cos(a)).toFloat()
                val pyW = waxY + (waxR * wobble * sin(a)).toFloat()
                if (k == 0) ornPath.moveTo(pxW, pyW) else ornPath.lineTo(pxW, pyW)
            }
            ornPath.close()
            canvas.drawPath(ornPath, waxOuterPaint)
            waxInnerPaint.color = Color.argb(145, 254, 240, 138)
            canvas.drawCircle(waxX, waxY, waxR * 0.72f, waxInnerPaint)
            canvas.drawOval(waxX - waxR * 0.48f, waxY - waxR * 0.54f, waxX - waxR * 0.05f, waxY - waxR * 0.24f, waxHiPaint)
            smallCapsPaint.textSize = 7.6f * d
            smallCapsPaint.color = Color.parseColor("#FEF3C7")
            canvas.drawText(dateLabel.uppercase(Locale.ENGLISH), waxX, waxY + 2.8f * d, smallCapsPaint)
            smallCapsPaint.color = foilMid

            if (foldLightFactor > 0.01f) {
                sheenOverlayPaint.shader = LinearGradient(
                    0f, 0f, cw, 0f,
                    intArrayOf(
                        Color.argb((foldLightFactor * 75f).toInt(), 0, 0, 0),
                        Color.argb((foldLightFactor * 42f).toInt(), 255, 248, 225),
                        Color.argb((foldLightFactor * 95f).toInt(), 0, 0, 0)
                    ),
                    floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, cw, ch, sheenOverlayPaint)
            }
            canvas.restore()
        }
    }

    private class PhysicalPaperStationeryBgView(
        ctx: Context,
        private val cardTheme: String,
        private val isLeftPage: Boolean
    ) : View(ctx) {
        private val d = resources.displayMetrics.density
        private var paperBmp: Bitmap? = null
        private val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val tintGradPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val gutterShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val castShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val cornerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val edgeStackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val rectF = RectF()
        private val clipPath = Path()
        private val pageRadii = FloatArray(8)
        private var coverShadowStrength = 0f

        private val paperBase: Int
        private val paperEdge: Int
        private val foilColor: Int

        init {
            when (cardTheme) {
                "ROSE_VELVET" -> {
                    paperBase = Color.parseColor("#FFF8FA")
                    paperEdge = Color.parseColor("#F5DCE5")
                    foilColor = Color.parseColor("#C26A8A")
                }
                "MIDNIGHT_SAPPHIRE" -> {
                    paperBase = Color.parseColor("#F6F9FE")
                    paperEdge = Color.parseColor("#DCE6F5")
                    foilColor = Color.parseColor("#4B76B2")
                }
                else -> {
                    paperBase = Color.parseColor("#FCF8EE")
                    paperEdge = Color.parseColor("#EBE0C8")
                    foilColor = Color.parseColor("#B8892D")
                }
            }
        }

        fun setCoverShadowStrength(s: Float) {
            coverShadowStrength = s.coerceIn(0f, 1f)
            invalidate()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w <= 0 || h <= 0) return
            try { paperBmp?.recycle() } catch (_: Throwable) {}
            paperBmp = createArchivalPaperTextureBitmap(paperBase, paperEdge, Color.WHITE, if (isLeftPage) 202L else 303L)
            paperPaint.shader = BitmapShader(paperBmp!!, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            tintGradPaint.shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(Color.argb(65, 255, 255, 255), Color.TRANSPARENT, Color.argb(72, Color.red(paperEdge), Color.green(paperEdge), Color.blue(paperEdge))),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
            gutterShadowPaint.shader = if (isLeftPage) {
                LinearGradient(
                    w - 28f * d, 0f, w.toFloat(), 0f,
                    intArrayOf(Color.TRANSPARENT, Color.argb(26, 35, 22, 10), Color.argb(82, 24, 15, 6)),
                    floatArrayOf(0f, 0.65f, 1f), Shader.TileMode.CLAMP
                )
            } else {
                LinearGradient(
                    0f, 0f, 30f * d, 0f,
                    intArrayOf(Color.argb(88, 24, 15, 6), Color.argb(28, 35, 22, 10), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP
                )
            }
            borderPaint.color = Color.argb(125, Color.red(foilColor), Color.green(foilColor), Color.blue(foilColor))
            cornerDotPaint.color = foilColor
            edgeStackPaint.color = paperEdge
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            try { paperBmp?.recycle() } catch (_: Throwable) {}
            paperBmp = null
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val rad = 12f * d
            val stackW = 3.5f * d

            if (!isLeftPage) {
                rectF.set(0f, stackW * 0.6f, w, h)
                canvas.drawRoundRect(rectF, rad, rad, edgeStackPaint)
            }
            val pw = if (isLeftPage) w else (w - stackW)
            val ph = h - stackW * 0.6f

            rectF.set(0f, 0f, pw, ph)
            if (isLeftPage) {
                pageRadii[0] = rad; pageRadii[1] = rad; pageRadii[2] = 2f * d; pageRadii[3] = 2f * d
                pageRadii[4] = 2f * d; pageRadii[5] = 2f * d; pageRadii[6] = rad; pageRadii[7] = rad
            } else {
                pageRadii[0] = 2f * d; pageRadii[1] = 2f * d; pageRadii[2] = rad; pageRadii[3] = rad
                pageRadii[4] = rad; pageRadii[5] = rad; pageRadii[6] = 2f * d; pageRadii[7] = 2f * d
            }
            clipPath.reset()
            clipPath.addRoundRect(rectF, pageRadii, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(clipPath)

            canvas.drawRect(0f, 0f, pw, ph, paperPaint)
            canvas.drawRect(0f, 0f, pw, ph, tintGradPaint)

            val pad = 11f * d
            borderPaint.strokeWidth = 1.0f * d
            rectF.set(pad, pad, pw - pad, ph - pad)
            canvas.drawRoundRect(rectF, 6f * d, 6f * d, borderPaint)
            canvas.drawCircle(pad + 5f * d, pad + 5f * d, 1.5f * d, cornerDotPaint)
            canvas.drawCircle(pw - pad - 5f * d, pad + 5f * d, 1.5f * d, cornerDotPaint)
            canvas.drawCircle(pad + 5f * d, ph - pad - 5f * d, 1.5f * d, cornerDotPaint)
            canvas.drawCircle(pw - pad - 5f * d, ph - pad - 5f * d, 1.5f * d, cornerDotPaint)

            if (isLeftPage) {
                canvas.drawRect(pw - 28f * d, 0f, pw, ph, gutterShadowPaint)
            } else {
                canvas.drawRect(0f, 0f, 30f * d, ph, gutterShadowPaint)
            }

            if (!isLeftPage && coverShadowStrength > 0.01f) {
                val shadowW = pw * (0.28f + 0.72f * coverShadowStrength)
                castShadowPaint.shader = LinearGradient(
                    0f, 0f, shadowW, 0f,
                    intArrayOf(
                        Color.argb((155 * coverShadowStrength).toInt().coerceIn(0, 175), 14, 10, 6),
                        Color.argb((68 * coverShadowStrength).toInt().coerceIn(0, 90), 14, 10, 6),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, shadowW, ph, castShadowPaint)
            }
            canvas.restore()
        }
    }

    // ================= ACT 4: FLOATING GLOWING SKY WISH LANTERNS (LIVE CO-OP) =================

    private class BirthdaySkyLanternsView(
        ctx: Context,
        private val onSwipeRelease: () -> Unit
    ) : View(ctx) {
        private val d = resources.displayMetrics.density
        private val rng = java.util.Random(404L)
        private val maxLanterns = 22
        private val lx = FloatArray(maxLanterns)
        private val ly = FloatArray(maxLanterns)
        private val lScale = FloatArray(maxLanterns)
        private val lSpeed = FloatArray(maxLanterns)
        private val lPhase = FloatArray(maxLanterns)
        private val lActive = BooleanArray(maxLanterns)
        private val lText = Array(maxLanterns) { "" }
        private val lHue = IntArray(maxLanterns) // 0=amber gold, 1=warm rose, 2=peach honey
        private var lCursor = 0

        private val starCount = 72
        private val sx = FloatArray(starCount)
        private val sy = FloatArray(starCount)
        private val sp = FloatArray(starCount)
        private val sRad = FloatArray(starCount)

        private val bgPaint = Paint()
        private val moonGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#FEF9C3") }
        private val moonCutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#0A132C") }
        private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.WHITE }
        private val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val silkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val ribPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.0f * d; color = Color.argb(95, 120, 48, 12) }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f * d; color = Color.parseColor("#78350F") }
        private val flamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val wishTxtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
            color = Color.parseColor("#451A03")
        }
        private val lanternPath = Path()
        private val rectF = RectF()
        private var animT = 0f
        private var lastMs = System.currentTimeMillis()
        private var active = true
        private var downY = 0f

        private val ticker = object : Runnable {
            override fun run() {
                if (!active) return
                val now = System.currentTimeMillis()
                val dt = ((now - lastMs).coerceIn(8L, 35L)) / 1000f
                lastMs = now
                animT += dt
                val h = height.toFloat().coerceAtLeast(1f)
                for (i in 0 until maxLanterns) {
                    if (!lActive[i]) continue
                    ly[i] -= lSpeed[i] * dt
                    lx[i] += sin((animT * 1.15f + lPhase[i]).toDouble()).toFloat() * 14f * d * dt
                    if (ly[i] < -95f * d) {
                        // Gently respawn background ambient lanterns; keep user-released ones recycling softly so sky stays magical!
                        ly[i] = h + 65f * d
                    }
                }
                postInvalidateOnAnimation()
                postOnAnimation(this)
            }
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w <= 0 || h <= 0) return
            bgPaint.shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(Color.parseColor("#04091B"), Color.parseColor("#0C1838"), Color.parseColor("#1D1B3A"), Color.parseColor("#281A2E")),
                floatArrayOf(0f, 0.42f, 0.78f, 1f), Shader.TileMode.CLAMP
            )
            moonGlowPaint.shader = RadialGradient(
                w * 0.80f, h * 0.19f, 76f * d,
                intArrayOf(Color.argb(95, 254, 243, 199), Color.argb(30, 147, 197, 253), Color.TRANSPARENT),
                floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP
            )
            for (i in 0 until starCount) {
                sx[i] = rng.nextFloat() * w
                sy[i] = rng.nextFloat() * h * 0.72f
                sp[i] = rng.nextFloat() * 6.28f
                sRad[i] = (0.7f + rng.nextFloat() * 1.35f) * d
            }
            // Seed 6 distant ambient golden lanterns already drifting softly in the twilight sky
            if (!lActive[0]) {
                for (k in 0 until 6) {
                    val idx = lCursor
                    lCursor = (lCursor + 1) % maxLanterns
                    lx[idx] = w * (0.12f + rng.nextFloat() * 0.76f)
                    ly[idx] = h * (0.20f + rng.nextFloat() * 0.65f)
                    lScale[idx] = 0.44f + rng.nextFloat() * 0.28f
                    lSpeed[idx] = (14f + rng.nextFloat() * 12f) * d
                    lPhase[idx] = rng.nextFloat() * 6.28f
                    lActive[idx] = true
                    lText[idx] = ""
                    lHue[idx] = k % 3
                }
            }
        }

        fun spawnWishLantern(wishText: String) {
            val w = width.toFloat().coerceAtLeast(300f)
            val h = height.toFloat().coerceAtLeast(500f)
            val idx = lCursor
            lCursor = (lCursor + 1) % maxLanterns
            lx[idx] = w * (0.24f + rng.nextFloat() * 0.52f)
            ly[idx] = h * 0.78f
            lScale[idx] = 0.96f + rng.nextFloat() * 0.16f
            lSpeed[idx] = (28f + rng.nextFloat() * 10f) * d
            lPhase[idx] = rng.nextFloat() * 6.28f
            lActive[idx] = true
            lText[idx] = wishText.trim().take(18)
            lHue[idx] = rng.nextInt(3)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val edgeW = width * 0.13f
                    if (ev.x < edgeW || ev.x > width - edgeW) return false
                    downY = ev.y
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (downY - ev.y > 38f * d) {
                        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        onSwipeRelease()
                    }
                    return true
                }
            }
            return false
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            active = true
            lastMs = System.currentTimeMillis()
            postOnAnimation(ticker)
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            active = false
            removeCallbacks(ticker)
        }

        override fun onVisibilityChanged(changedView: View, visibility: Int) {
            super.onVisibilityChanged(changedView, visibility)
            if (visibility != VISIBLE) removeCallbacks(ticker)
            else if (active) postOnAnimation(ticker)
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            canvas.drawRect(0f, 0f, w, h, bgPaint)

            // Stars & Crescent Moon
            for (i in 0 until starCount) {
                val a = (45 + 145 * abs(sin((animT * 1.9f + sp[i]).toDouble()))).toInt().coerceIn(25, 200)
                starPaint.alpha = a
                canvas.drawCircle(sx[i], sy[i], sRad[i], starPaint)
            }
            val mx = w * 0.80f; val my = h * 0.19f
            canvas.drawCircle(mx, my, 76f * d, moonGlowPaint)
            canvas.drawCircle(mx, my, 21f * d, moonPaint)
            canvas.drawCircle(mx - 8f * d, my - 5f * d, 19f * d, moonCutPaint)

            // Draw All Floating 3D Glowing Silk Sky Lanterns
            for (i in 0 until maxLanterns) {
                if (!lActive[i]) continue
                val sc = lScale[i]
                val cxL = lx[i]; val cyL = ly[i]
                val lw = 34f * d * sc
                val lh = 46f * d * sc
                val flick = 0.90f + 0.10f * sin((animT * 9.5f + lPhase[i]).toDouble()).toFloat()

                canvas.save()
                canvas.translate(cxL, cyL)
                val tilt = sin((animT * 1.3f + lPhase[i]).toDouble()).toFloat() * 5.5f
                canvas.rotate(tilt)

                // Soft Warm Candlelight Halo around lantern
                auraPaint.shader = RadialGradient(
                    0f, lh * 0.1f, lw * 2.35f,
                    intArrayOf(Color.argb((110 * flick).toInt(), 255, 192, 82), Color.argb((38 * flick).toInt(), 249, 115, 22), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP
                )
                canvas.drawCircle(0f, lh * 0.1f, lw * 2.35f, auraPaint)

                // Curved Translucent Silk Paper Lantern Silhouette
                lanternPath.reset()
                lanternPath.moveTo(-lw * 0.56f, -lh * 0.52f)
                lanternPath.quadTo(0f, -lh * 0.64f, lw * 0.56f, -lh * 0.52f)
                lanternPath.cubicTo(lw * 0.88f, -lh * 0.16f, lw * 0.72f, lh * 0.25f, lw * 0.42f, lh * 0.48f)
                lanternPath.lineTo(-lw * 0.42f, lh * 0.48f)
                lanternPath.cubicTo(-lw * 0.72f, lh * 0.25f, -lw * 0.88f, -lh * 0.16f, -lw * 0.56f, -lh * 0.52f)
                lanternPath.close()

                val topC = when (lHue[i]) {
                    1 -> Color.parseColor("#FB7185")
                    2 -> Color.parseColor("#F97316")
                    else -> Color.parseColor("#EA580C")
                }
                val midC = when (lHue[i]) {
                    1 -> Color.parseColor("#FDE047")
                    else -> Color.parseColor("#FBBF24")
                }
                silkPaint.shader = RadialGradient(
                    0f, lh * 0.28f, lh * 0.92f,
                    intArrayOf(Color.parseColor("#FFFBEB"), midC, topC),
                    floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP
                )
                canvas.drawPath(lanternPath, silkPaint)

                // Curved Bamboo Lantern Ribs
                canvas.drawLine(-lw * 0.22f, -lh * 0.56f, -lw * 0.18f, lh * 0.48f, ribPaint)
                canvas.drawLine(lw * 0.22f, -lh * 0.56f, lw * 0.18f, lh * 0.48f, ribPaint)

                // Bottom Bamboo Rim + Bright Inner Flame Core
                rectF.set(-lw * 0.42f, lh * 0.42f, lw * 0.42f, lh * 0.54f)
                canvas.drawOval(rectF, rimPaint)
                flamePaint.color = Color.argb((235 * flick).toInt(), 255, 251, 215)
                canvas.drawCircle(0f, lh * 0.40f, 5.5f * d * sc, flamePaint)

                // Wish Text softly glowing on foreground lanterns
                val wt = lText[i]
                if (wt.isNotBlank() && sc > 0.72f) {
                    wishTxtPaint.textSize = 7.8f * d * sc
                    canvas.drawText(wt.take(15), 0f, -lh * 0.02f, wishTxtPaint)
                }
                canvas.restore()
            }
        }
    }

    // ================= ACT 5: BALLOON POP SURPRISE PARTY + METALLIC CONFETTI (LIVE CO-OP) =================

    private class BirthdayBalloonPopPartyView(
        ctx: Context,
        private val onBalloonPopped: (Int, String) -> Unit
    ) : View(ctx) {
        private val d = resources.displayMetrics.density
        private val rng = java.util.Random(707L)

        private val blessings = arrayOf(
            "Pure Gold Heart 💛", "Endless Smiles ✨", "All Dreams Come True 🌟",
            "Superstar Energy ⭐", "Best Year Ahead 🏆", "Unstoppable Glow 🔥",
            "Forever Special 💖", "Peace & Good Vibes 🕊️", "Lucky Charm 🍀",
            "Countless Laughs 😊", "Royal Treatment 👑", "Big Adventures Await 🚀"
        )
        private val balloonCount = 12
        private val bx = FloatArray(balloonCount)
        private val by = FloatArray(balloonCount)
        private val bRad = FloatArray(balloonCount)
        private val bPhase = FloatArray(balloonCount)
        private val bColLight = IntArray(balloonCount)
        private val bColMid = IntArray(balloonCount)
        private val bColDark = IntArray(balloonCount)
        val bPopped = BooleanArray(balloonCount) { false }
        private val popRingProg = FloatArray(balloonCount) { 1f }
        private val popRingX = FloatArray(balloonCount)
        private val popRingY = FloatArray(balloonCount)

        // Metallic Confetti Pieces
        private val maxConf = 260
        private val cxP = FloatArray(maxConf)
        private val cyP = FloatArray(maxConf)
        private val cvx = FloatArray(maxConf)
        private val cvy = FloatArray(maxConf)
        private val cRot = FloatArray(maxConf)
        private val cVRot = FloatArray(maxConf)
        private val cLife = FloatArray(maxConf)
        private val cCol = IntArray(maxConf)
        private var confCursor = 0

        // Floating Revealed Blessing Text
        private var lastBlessingText = ""
        private var lastBlessingAlpha = 0f
        private var lastBlessingX = 0f
        private var lastBlessingY = 0f

        private val bgPaint = Paint()
        private val balloonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.argb(135, 255, 255, 255) }
        private val stringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * d; color = Color.argb(145, 226, 232, 240) }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.6f * d }
        private val confPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val badgeNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER; textSize = 14f * d; color = Color.argb(215, 255, 255, 255)
            typeface = Typeface.create("serif", Typeface.BOLD)
        }
        private val revealPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER; textSize = 17f * d; color = Color.parseColor("#FEF08A")
            typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
        }
        private val stringPath = Path()
        private val rectF = RectF()
        private var animT = 0f
        private var lastMs = System.currentTimeMillis()
        private var active = true

        private val ticker = object : Runnable {
            override fun run() {
                if (!active) return
                val now = System.currentTimeMillis()
                val dt = ((now - lastMs).coerceIn(8L, 35L)) / 1000f
                lastMs = now
                animT += dt
                for (i in 0 until balloonCount) {
                    if (popRingProg[i] < 1f) popRingProg[i] = (popRingProg[i] + dt * 2.6f).coerceAtMost(1f)
                }
                for (i in 0 until maxConf) {
                    if (cLife[i] <= 0f) continue
                    cLife[i] -= dt
                    cxP[i] += cvx[i] * dt
                    cyP[i] += cvy[i] * dt
                    cvx[i] *= 0.97f
                    cvy[i] = cvy[i] * 0.97f + 165f * d * dt
                    cRot[i] += cVRot[i] * dt
                }
                if (lastBlessingAlpha > 0f) {
                    lastBlessingY -= 16f * d * dt
                    lastBlessingAlpha = (lastBlessingAlpha - dt * 0.42f).coerceAtLeast(0f)
                }
                postInvalidateOnAnimation()
                postOnAnimation(this)
            }
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w <= 0 || h <= 0) return
            bgPaint.shader = RadialGradient(
                w * 0.5f, h * 0.42f, h * 0.78f,
                intArrayOf(Color.parseColor("#1D1336"), Color.parseColor("#0D0B1F"), Color.parseColor("#04060E")),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
            val cols = arrayOf(
                intArrayOf(Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"), Color.parseColor("#92400E")),
                intArrayOf(Color.parseColor("#FBCFE8"), Color.parseColor("#EC4899"), Color.parseColor("#831843")),
                intArrayOf(Color.parseColor("#BAE6FD"), Color.parseColor("#0EA5E9"), Color.parseColor("#0C4A6E")),
                intArrayOf(Color.parseColor("#E9D5FF"), Color.parseColor("#A855F7"), Color.parseColor("#581C87"))
            )
            // Distribute 12 studio balloons cleanly across 3 balanced rows x 4 columns
            val colsN = 4; val rowsN = 3
            val usableW = w * 0.80f; val startX = w * 0.10f
            val usableH = h * 0.58f; val startY = h * 0.20f
            for (i in 0 until balloonCount) {
                val c = i % colsN; val r = i / colsN
                val cellW = usableW / colsN; val cellH = usableH / rowsN
                bx[i] = startX + cellW * (c + 0.5f) + ((r % 2) * 8f - 4f) * d
                by[i] = startY + cellH * (r + 0.5f) + ((c % 2) * 14f - 7f) * d
                bRad[i] = (min(cellW, cellH) * 0.36f).coerceIn(24f * d, 35f * d)
                bPhase[i] = rng.nextFloat() * 6.28f
                val pal = cols[i % cols.size]
                bColLight[i] = pal[0]; bColMid[i] = pal[1]; bColDark[i] = pal[2]
            }
        }

        fun popCount(): Int = bPopped.count { it }

        fun popBalloonAt(idx: Int, fromRemote: Boolean = false) {
            if (idx !in 0 until balloonCount || bPopped[idx]) return
            bPopped[idx] = true
            val pxB = bx[idx]
            val pyB = by[idx] + sin((animT * 2.0f + bPhase[idx]).toDouble()).toFloat() * 9f * d
            popRingX[idx] = pxB; popRingY[idx] = pyB; popRingProg[idx] = 0f

            val confPalette = intArrayOf(
                Color.parseColor("#FDE047"), Color.parseColor("#F472B6"),
                Color.parseColor("#38BDF8"), Color.parseColor("#C084FC"), Color.WHITE
            )
            for (k in 0 until 32) {
                val ci = confCursor
                confCursor = (confCursor + 1) % maxConf
                val ang = rng.nextFloat() * (2f * PI.toFloat())
                val spd = (65f + rng.nextFloat() * 175f) * d
                cxP[ci] = pxB; cyP[ci] = pyB
                cvx[ci] = cos(ang) * spd; cvy[ci] = sin(ang) * spd - 65f * d
                cRot[ci] = rng.nextFloat() * 360f
                cVRot[ci] = (rng.nextFloat() - 0.5f) * 420f
                cLife[ci] = 1.4f + rng.nextFloat() * 0.8f
                cCol[ci] = confPalette[k % confPalette.size]
            }

            val blessing = blessings[idx % blessings.size]
            lastBlessingText = blessing
            lastBlessingX = pxB.coerceIn(width * 0.25f, width * 0.75f)
            lastBlessingY = (pyB - 14f * d).coerceAtLeast(height * 0.18f)
            lastBlessingAlpha = 1f

            if (!fromRemote) {
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onBalloonPopped(idx, blessing)
            }
        }

        fun popRandomRemainingLocal() {
            val rem = (0 until balloonCount).filter { !bPopped[it] }
            if (rem.isNotEmpty()) popBalloonAt(rem[rng.nextInt(rem.size)], fromRemote = false)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(ev: MotionEvent): Boolean {
            if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
                val edgeW = width * 0.11f
                if (ev.x < edgeW || ev.x > width - edgeW) return false
                for (i in 0 until balloonCount) {
                    if (bPopped[i]) continue
                    val bobY = by[i] + sin((animT * 2.0f + bPhase[i]).toDouble()).toFloat() * 9f * d
                    val bobX = bx[i] + cos((animT * 1.4f + bPhase[i]).toDouble()).toFloat() * 5f * d
                    if (hypot(ev.x - bobX, ev.y - bobY) <= bRad[i] * 1.38f) {
                        popBalloonAt(i, fromRemote = false)
                        return true
                    }
                }
            }
            return false
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            active = true
            lastMs = System.currentTimeMillis()
            postOnAnimation(ticker)
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            active = false
            removeCallbacks(ticker)
        }

        override fun onVisibilityChanged(changedView: View, visibility: Int) {
            super.onVisibilityChanged(changedView, visibility)
            if (visibility != VISIBLE) removeCallbacks(ticker)
            else if (active) postOnAnimation(ticker)
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            canvas.drawRect(0f, 0f, w, h, bgPaint)

            // Draw Unpopped Glossy 3D Balloons
            for (i in 0 until balloonCount) {
                if (bPopped[i]) continue
                val r = bRad[i]
                val cxB = bx[i] + cos((animT * 1.4f + bPhase[i]).toDouble()).toFloat() * 5f * d
                val cyB = by[i] + sin((animT * 2.0f + bPhase[i]).toDouble()).toFloat() * 9f * d

                // Curly floating balloon string
                stringPath.reset()
                stringPath.moveTo(cxB, cyB + r * 1.24f)
                val sw = sin((animT * 2.4f + bPhase[i]).toDouble()).toFloat() * 6f * d
                stringPath.cubicTo(cxB + sw, cyB + r * 1.75f, cxB - sw, cyB + r * 2.15f, cxB + sw * 0.5f, cyB + r * 2.65f)
                canvas.drawPath(stringPath, stringPaint)

                // Balloon Knot Triangle
                balloonPaint.shader = null
                balloonPaint.color = bColDark[i]
                canvas.drawCircle(cxB, cyB + r * 1.20f, 3.2f * d, balloonPaint)

                // 3D Glossy Metallic Balloon Body
                balloonPaint.shader = RadialGradient(
                    cxB - r * 0.30f, cyB - r * 0.36f, r * 1.45f,
                    intArrayOf(bColLight[i], bColMid[i], bColDark[i]),
                    floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
                )
                rectF.set(cxB - r * 0.94f, cyB - r * 1.12f, cxB + r * 0.94f, cyB + r * 1.16f)
                canvas.drawOval(rectF, balloonPaint)
                balloonPaint.shader = null

                // Crisp Curved Studio Specular Catchlight
                canvas.save()
                canvas.rotate(-22f, cxB - r * 0.36f, cyB - r * 0.44f)
                rectF.set(cxB - r * 0.52f, cyB - r * 0.72f, cxB - r * 0.22f, cyB - r * 0.22f)
                canvas.drawOval(rectF, sheenPaint)
                canvas.restore()

                canvas.drawText("✦", cxB, cyB + 5f * d, badgeNumPaint)
            }

            // Pop Shockwave Rings
            for (i in 0 until balloonCount) {
                val p = popRingProg[i]
                if (p >= 1f) continue
                val a = ((1f - p) * 230f).toInt().coerceIn(0, 230)
                ringPaint.color = Color.argb(a, Color.red(bColLight[i]), Color.green(bColLight[i]), Color.blue(bColLight[i]))
                canvas.drawCircle(popRingX[i], popRingY[i], bRad[i] * (0.8f + p * 1.45f), ringPaint)
            }

            // Spinning Metallic Confetti Ribbons
            for (i in 0 until maxConf) {
                val lf = cLife[i]
                if (lf <= 0f) continue
                val a = (255f * (lf / 1.8f).coerceIn(0f, 1f)).toInt()
                val col = cCol[i]
                confPaint.color = Color.argb(a, Color.red(col), Color.green(col), Color.blue(col))
                canvas.save()
                canvas.translate(cxP[i], cyP[i])
                canvas.rotate(cRot[i])
                rectF.set(-4.2f * d, -2.1f * d, 4.2f * d, 2.1f * d)
                canvas.drawRect(rectF, confPaint)
                canvas.restore()
            }

            // Floating Blessing Reveal Text
            if (lastBlessingAlpha > 0.02f && lastBlessingText.isNotBlank()) {
                revealPaint.alpha = (255f * lastBlessingAlpha).toInt().coerceIn(0, 255)
                canvas.drawText(lastBlessingText, lastBlessingX, lastBlessingY, revealPaint)
            }
        }
    }

    // ================= ACT 6: MEGA TWO-TIER 3D PATISSERIE CAKE CUTTING CEREMONY (8 SLICES + SPARKLERS + FEED BITE) =================

    private class BirthdayCoopCakeView(
        ctx: Context,
        private val partnerName: String,
        private val onSparklersLit: () -> Unit,
        private val onCandleBlown: (Int) -> Unit,
        private val onSliceCut: (Int) -> Unit,
        private val onSliceTapped: (Int) -> Unit
    ) : View(ctx) {
        private val d = resources.displayMetrics.density
        val candleCount = 7
        val sliceTotal = 8
        val candleLit = BooleanArray(candleCount) { true }
        val candleSmoke = FloatArray(candleCount) { 0f }
        var sparklersActive = false
            private set
        var slicesCutCount = 0
            private set
        private val sliceOffsets = FloatArray(sliceTotal) { 0f }
        private var selectedSliceIdx = -1
        private var animTime = 0f
        private var lastFrameMs = System.currentTimeMillis()
        private var knifeX = 0f
        private var knifeY = 0f
        private var knifeDragging = false
        private var knifeStartY = 0f
        private var cutCommittedInDrag = false
        private var cutBeamAlpha = 0f
        private var cutBeamX = 0f
        private var activeAnim = true

        // Flying Sweet Bite Animation (when feeding a slice bite to partner!)
        private var biteAnimProg = 1f
        private var biteStartX = 0f
        private var biteStartY = 0f
        private var biteBannerText = ""

        // Celebration Sparkles, Fountain Sparkler Micro-Sparks & Party Popper Confetti
        private val spMax = 220
        private val spX = FloatArray(spMax)
        private val spY = FloatArray(spMax)
        private val spVx = FloatArray(spMax)
        private val spVy = FloatArray(spMax)
        private val spLife = FloatArray(spMax)
        private val spMaxLife = FloatArray(spMax)
        private val spCol = IntArray(spMax)
        private val spRad = FloatArray(spMax)
        private val spIsConf = BooleanArray(spMax)
        private var spIdx = 0
        private var sparklerEmitAccum = 0f
        private val rng = java.util.Random()

        // Studio Lighting & Marble Table Paints
        private val studioBgPaint = Paint()
        private val tableTopPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val tableHorizonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * d }
        private val candleAuraPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val pedestalShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val pedestalStemPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val pedestalFootPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val plateUnderPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val plateTopPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val plateSpecPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.2f * d }
        private val cakeContactAoPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Two-Tier Artisanal Frosting & Tempered Belgian Chocolate Ganache Paints
        private val frostingBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val frostingHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val upperTierBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val ganacheTopPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val ganacheSpecPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val ganacheRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * d; color = Color.argb(120, 255, 236, 200) }
        private val dripBasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val dripShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.argb(85, 22, 8, 6) }
        private val dripGlossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.argb(145, 255, 248, 240) }
        private val goldBandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.BUTT }
        private val shellShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#D6C3B3") }
        private val shellBasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#FFF8F0") }
        private val shellHiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.WHITE }

        // Interior Slice Cross-Section (Velvet Sponge + Mascarpone Cream + Ruby Compote)
        private val spongeLightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#8C392B") }
        private val spongeDarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#66251C") }
        private val crumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.argb(75, 42, 12, 8) }
        private val creamLayerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#FFF8F4") }
        private val berryLayerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#BE123C") }
        private val cutEdgeLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f * d }
        private val cutBeamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = 4.5f * d }

        // Decorations: Strawberries, Blueberries, Rosettes, Gold Pearls & Twin Fountain Sparklers
        private val berryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val berrySeedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#FDE68A") }
        private val leafPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#15803D") }
        private val leafHiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#4ADE80") }
        private val blueberryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val rosetteShadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#E9D5C8") }
        private val rosetteMidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#FFF7F2") }
        private val rosetteSwirlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.3f * d; strokeCap = Paint.Cap.ROUND; color = Color.parseColor("#E2C6B8") }
        private val goldPearlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val sparklerTubePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        // Candles, Subsurface Glow, Multi-Layer Flames & Smoke
        private val candleShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.argb(95, 18, 8, 4) }
        private val candleBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val candleSubsurfacePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val candleStripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * d; color = Color.argb(135, 255, 255, 255) }
        private val brassHolderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val wickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f * d; strokeCap = Paint.Cap.ROUND; color = Color.parseColor("#27272A") }
        private val flamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val smokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        // Plaque, Knife & Bite Toast
        private val plaqueBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val plaqueRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f * d; color = Color.parseColor("#F5D67B") }
        private val plaqueTxtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER; textSize = 11.4f * d; color = Color.parseColor("#FEF3C7")
            typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
        }
        private val knifeBladePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val knifeEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.0f * d; color = Color.WHITE }
        private val knifeHandlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val knifeGoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * d; color = Color.parseColor("#F5D67B") }
        private val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val biteToastPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER; textSize = 15.2f * d; color = Color.parseColor("#FEF08A")
            typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
        }
        private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER; textSize = 11.6f * d; color = Color.parseColor("#E2E8F0")
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }

        private val rectF = RectF()
        private val rectTop = RectF()
        private val rectBot = RectF()
        private val wallPath = Path()
        private val facePath = Path()
        private val dripPath = Path()
        private val flamePath = Path()
        private val berryPath = Path()
        private val stemPath = Path()
        private val knifePath = Path()

        // 8-Slice Depth Order (45 deg each: 0=0..45, 1=45..90, 2=90..135, 3=135..180, 4=180..225, 5=225..270, 6=270..315, 7=315..360)
        // Back-center (5,6) -> Back sides (4,7) -> Front sides (3,0) -> Front center (2,1)
        private val sliceDrawOrder = intArrayOf(5, 6, 4, 7, 3, 0, 2, 1)

        private val ticker = object : Runnable {
            override fun run() {
                if (!activeAnim) return
                val now = System.currentTimeMillis()
                val dt = ((now - lastFrameMs).coerceIn(6L, 35L)) / 1000f
                lastFrameMs = now
                animTime += dt
                for (i in 0 until candleCount) {
                    if (!candleLit[i] && candleSmoke[i] < 1f) {
                        candleSmoke[i] = (candleSmoke[i] + dt * 0.65f).coerceAtMost(1f)
                    }
                }
                for (s in 0 until sliceTotal) {
                    val target = if (s < slicesCutCount) (if (s == selectedSliceIdx) 26f * d else 12f * d) else 0f
                    sliceOffsets[s] += (target - sliceOffsets[s]) * 0.16f
                }
                if (cutBeamAlpha > 0f) cutBeamAlpha = (cutBeamAlpha - dt * 1.9f).coerceAtLeast(0f)
                if (biteAnimProg < 1f) biteAnimProg = (biteAnimProg + dt * 0.85f).coerceAtMost(1f)

                // Emit continuous golden fountain micro-sparks when Twin Cake Sparklers are lit!
                if (sparklersActive && width > 40) {
                    sparklerEmitAccum += dt
                    if (sparklerEmitAccum >= 0.028f) {
                        sparklerEmitAccum = 0f
                        val w = width.toFloat(); val h = height.toFloat()
                        val cx = w * 0.5f; val cy = h * 0.57f
                        val rx = min(w * 0.39f, 150f * d)
                        val tipY = cy - 76f * d
                        val tipCols = intArrayOf(Color.WHITE, Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"), Color.parseColor("#FDE68A"))
                        for (side in intArrayOf(-1, 1)) {
                            val sxTip = cx + side * (rx * 0.78f)
                            for (k in 0 until 4) {
                                val ang = -PI.toFloat() * 0.5f + (rng.nextFloat() - 0.5f) * 1.15f
                                val spd = (55f + rng.nextFloat() * 115f) * d
                                emitParticle(
                                    sxTip, tipY, cos(ang) * spd, sin(ang) * spd,
                                    life = 0.42f + rng.nextFloat() * 0.32f,
                                    col = tipCols[rng.nextInt(tipCols.size)],
                                    rad = (1.3f + rng.nextFloat() * 1.1f) * d, isConf = false
                                )
                            }
                        }
                    }
                }

                for (i in 0 until spMax) {
                    if (spLife[i] <= 0f) continue
                    spLife[i] -= dt
                    spX[i] += spVx[i] * dt
                    spY[i] += spVy[i] * dt
                    if (spIsConf[i]) {
                        spVx[i] *= 0.97f
                        spVy[i] = spVy[i] * 0.97f + 135f * d * dt
                    } else {
                        spVy[i] += 185f * d * dt
                    }
                }
                postInvalidateOnAnimation()
                postOnAnimation(this)
            }
        }

        init {
            postOnAnimation(ticker)
        }

        private fun emitParticle(x: Float, y: Float, vx: Float, vy: Float, life: Float, col: Int, rad: Float, isConf: Boolean) {
            val i = spIdx
            spIdx = (spIdx + 1) % spMax
            spX[i] = x; spY[i] = y; spVx[i] = vx; spVy[i] = vy
            spLife[i] = life; spMaxLife[i] = life; spCol[i] = col; spRad[i] = rad; spIsConf[i] = isConf
        }

        private fun burstSparkles(cx: Float, cy: Float, count: Int = 26, includeConfetti: Boolean = false) {
            val cols = intArrayOf(Color.parseColor("#FEF08A"), Color.parseColor("#F9A8D4"), Color.parseColor("#7DD3FC"), Color.parseColor("#C084FC"), Color.WHITE)
            for (k in 0 until count) {
                val a = rng.nextFloat() * (2f * PI.toFloat())
                val spd = (45f + rng.nextFloat() * 150f) * d
                emitParticle(
                    cx, cy, cos(a) * spd, sin(a) * spd - 55f * d,
                    life = 0.85f + rng.nextFloat() * 0.70f,
                    col = cols[k % cols.size],
                    rad = (2.2f + rng.nextFloat() * 1.6f) * d,
                    isConf = includeConfetti && (k % 2 == 0)
                )
            }
        }

        fun igniteSparklers(fromRemote: Boolean = false) {
            if (sparklersActive) return
            sparklersActive = true
            burstSparkles(width * 0.5f, height * 0.42f, 30, includeConfetti = false)
            if (!fromRemote) {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                onSparklersLit()
            }
        }

        fun triggerFeedBiteAnim(label: String) {
            biteStartX = width * 0.5f
            biteStartY = height * 0.54f
            biteBannerText = label
            biteAnimProg = 0f
            burstSparkles(biteStartX, biteStartY - 12f * d, 32, includeConfetti = true)
        }

        fun firePartyPopperToast() {
            val w = width.toFloat(); val h = height.toFloat()
            burstSparkles(w * 0.22f, h * 0.36f, 44, includeConfetti = true)
            burstSparkles(w * 0.78f, h * 0.36f, 44, includeConfetti = true)
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            activeAnim = false
            removeCallbacks(ticker)
        }

        override fun onVisibilityChanged(changedView: View, visibility: Int) {
            super.onVisibilityChanged(changedView, visibility)
            if (visibility != VISIBLE) removeCallbacks(ticker)
            else if (activeAnim) postOnAnimation(ticker)
        }

        fun allCandlesOut(): Boolean = candleLit.none { it }

        fun extinguishCandleExternal(idx: Int) {
            if (idx in candleLit.indices && candleLit[idx]) {
                candleLit[idx] = false
                candleSmoke[idx] = 0.01f
            }
        }

        fun extinguishAllCandlesLocal() {
            for (i in candleLit.indices) {
                if (candleLit[i]) {
                    candleLit[i] = false
                    candleSmoke[i] = 0.01f
                    onCandleBlown(i)
                }
            }
            burstSparkles(width * 0.5f, height * 0.34f, 30)
        }

        fun cutNextSliceLocal(): Int {
            if (!allCandlesOut() || slicesCutCount >= sliceTotal) return -1
            val idx = slicesCutCount
            slicesCutCount++
            selectedSliceIdx = idx
            cutBeamX = width * 0.5f
            cutBeamAlpha = 1f
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            burstSparkles(width * 0.5f, height * 0.52f, 32, includeConfetti = (slicesCutCount == sliceTotal))
            onSliceCut(idx)
            return idx
        }

        fun applyRemoteSlice(idx: Int) {
            if (idx in 0 until sliceTotal && slicesCutCount <= idx) {
                slicesCutCount = (idx + 1).coerceAtMost(sliceTotal)
                selectedSliceIdx = idx
                cutBeamX = width * 0.5f
                cutBeamAlpha = 0.9f
                burstSparkles(width * 0.5f, height * 0.52f, 22)
            }
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w <= 0 || h <= 0) return
            val cx = w * 0.5f
            val cy = h * 0.57f
            val rx = min(w * 0.40f, 154f * d)
            val topCy = cy - 36f * d
            val cakeH = 78f * d
            val tableY = topCy + cakeH + rx * 0.35f + 10f * d

            studioBgPaint.shader = RadialGradient(
                cx, cy - 42f * d, h * 0.74f,
                intArrayOf(Color.parseColor("#1D1528"), Color.parseColor("#0B0C18"), Color.parseColor("#04050B")),
                floatArrayOf(0f, 0.54f, 1f), Shader.TileMode.CLAMP
            )
            tableTopPaint.shader = LinearGradient(
                0f, tableY, 0f, h.toFloat(),
                intArrayOf(Color.parseColor("#171926"), Color.parseColor("#0B0D16"), Color.parseColor("#05060B")),
                floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
            )
            tableHorizonPaint.shader = LinearGradient(
                0f, tableY, w.toFloat(), tableY,
                intArrayOf(Color.TRANSPARENT, Color.argb(85, 245, 214, 123), Color.TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            pedestalShadowPaint.shader = RadialGradient(
                cx, tableY + 42f * d, rx * 1.15f,
                intArrayOf(Color.argb(215, 0, 0, 0), Color.argb(95, 0, 0, 0), Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
            pedestalStemPaint.shader = LinearGradient(
                cx - 26f * d, 0f, cx + 26f * d, 0f,
                intArrayOf(Color.parseColor("#5C451A"), Color.parseColor("#E8C872"), Color.parseColor("#FFF4C8"), Color.parseColor("#A57B29"), Color.parseColor("#3B2B0E")),
                floatArrayOf(0f, 0.25f, 0.46f, 0.78f, 1f), Shader.TileMode.CLAMP
            )
            pedestalFootPaint.shader = LinearGradient(
                cx - rx * 0.55f, 0f, cx + rx * 0.55f, 0f,
                intArrayOf(Color.parseColor("#3F2E10"), Color.parseColor("#C9A143"), Color.parseColor("#FEF3C7"), Color.parseColor("#8A651D"), Color.parseColor("#2A1E0A")),
                floatArrayOf(0f, 0.28f, 0.50f, 0.78f, 1f), Shader.TileMode.CLAMP
            )
            plateUnderPaint.shader = LinearGradient(
                cx - rx * 1.26f, 0f, cx + rx * 1.26f, 0f,
                intArrayOf(Color.parseColor("#5C4418"), Color.parseColor("#DFBA5D"), Color.parseColor("#FFF8DC"), Color.parseColor("#9C7628"), Color.parseColor("#3E2D0F")),
                floatArrayOf(0f, 0.24f, 0.48f, 0.78f, 1f), Shader.TileMode.CLAMP
            )
            plateTopPaint.shader = RadialGradient(
                cx - rx * 0.26f, topCy + cakeH + 8f * d, rx * 1.38f,
                intArrayOf(Color.parseColor("#F8F5F0"), Color.parseColor("#E7E0D6"), Color.parseColor("#BFB5A7")),
                floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP
            )
            plateSpecPaint.shader = LinearGradient(
                cx - rx * 1.26f, 0f, cx + rx * 1.26f, 0f,
                intArrayOf(Color.parseColor("#B5892E"), Color.parseColor("#FEF3C7"), Color.parseColor("#D4AF37"), Color.parseColor("#7E5D1A")),
                floatArrayOf(0f, 0.34f, 0.70f, 1f), Shader.TileMode.CLAMP
            )
            cakeContactAoPaint.shader = RadialGradient(
                cx, topCy + cakeH + 4f * d, rx * 1.08f,
                intArrayOf(Color.argb(145, 22, 12, 8), Color.argb(65, 22, 12, 8), Color.TRANSPARENT),
                floatArrayOf(0.72f, 0.90f, 1f), Shader.TileMode.CLAMP
            )
            frostingBodyPaint.shader = LinearGradient(
                cx - rx, 0f, cx + rx, 0f,
                intArrayOf(
                    Color.parseColor("#B89E8E"), Color.parseColor("#F6EAE0"), Color.parseColor("#FFFBF7"),
                    Color.parseColor("#F8EDE4"), Color.parseColor("#DEC7B8"), Color.parseColor("#B59786"), Color.parseColor("#D7C2B4")
                ),
                floatArrayOf(0f, 0.16f, 0.32f, 0.52f, 0.74f, 0.90f, 1f), Shader.TileMode.CLAMP
            )
            upperTierBodyPaint.shader = LinearGradient(
                cx - rx * 0.66f, 0f, cx + rx * 0.66f, 0f,
                intArrayOf(
                    Color.parseColor("#B07A86"), Color.parseColor("#FADCE4"), Color.parseColor("#FFF5F8"),
                    Color.parseColor("#F7D4DF"), Color.parseColor("#C78A9A"), Color.parseColor("#9B6372")
                ),
                floatArrayOf(0f, 0.18f, 0.36f, 0.62f, 0.84f, 1f), Shader.TileMode.CLAMP
            )
            frostingHighlightPaint.shader = LinearGradient(
                0f, topCy, 0f, topCy + cakeH,
                intArrayOf(Color.argb(38, 45, 18, 12), Color.TRANSPARENT, Color.argb(54, 42, 24, 16)),
                floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP
            )
            ganacheTopPaint.shader = RadialGradient(
                cx - rx * 0.25f, topCy - rx * 0.12f, rx * 1.20f,
                intArrayOf(Color.parseColor("#6B3326"), Color.parseColor("#421A14"), Color.parseColor("#240C09")),
                floatArrayOf(0f, 0.56f, 1f), Shader.TileMode.CLAMP
            )
            ganacheSpecPaint.shader = RadialGradient(
                cx - rx * 0.28f, topCy - rx * 0.10f, rx * 0.65f,
                intArrayOf(Color.argb(95, 255, 232, 210), Color.argb(28, 255, 224, 195), Color.TRANSPARENT),
                floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
            )
            dripBasePaint.shader = LinearGradient(
                0f, topCy - 44f * d, 0f, topCy + 42f * d,
                intArrayOf(Color.parseColor("#3B1611"), Color.parseColor("#542219"), Color.parseColor("#260C09")),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
            goldBandPaint.shader = LinearGradient(
                cx - rx, 0f, cx + rx, 0f,
                intArrayOf(Color.parseColor("#9C7624"), Color.parseColor("#FEF08A"), Color.parseColor("#D4AF37"), Color.parseColor("#8A651A")),
                floatArrayOf(0f, 0.34f, 0.68f, 1f), Shader.TileMode.CLAMP
            )
            plaqueBgPaint.shader = LinearGradient(
                cx - 60f * d, 0f, cx + 60f * d, 0f,
                intArrayOf(Color.parseColor("#2E120E"), Color.parseColor("#4A1E17"), Color.parseColor("#230D0A")),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            knifeBladePaint.shader = LinearGradient(
                -66f * d, -9f * d, 18f * d, 9f * d,
                intArrayOf(Color.parseColor("#FFFFFF"), Color.parseColor("#E2E8F0"), Color.parseColor("#94A3B8"), Color.parseColor("#F8FAFC")),
                floatArrayOf(0f, 0.40f, 0.72f, 1f), Shader.TileMode.CLAMP
            )
            knifeHandlePaint.shader = LinearGradient(
                16f * d, -6f * d, 58f * d, 6f * d,
                intArrayOf(Color.parseColor("#451A03"), Color.parseColor("#78350F"), Color.parseColor("#271104")),
                floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
            )
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(ev: MotionEvent): Boolean {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return false
            val cx = w * 0.5f
            val cy = h * 0.57f
            val rx = min(w * 0.40f, 154f * d)
            val ry = rx * 0.34f
            val topCy = cy - 36f * d
            val upperTopCy = topCy - 40f * d

            if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
                val edgeW = w * 0.12f
                if (ev.x < edgeW || ev.x > w - edgeW) return false
            }

            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (!allCandlesOut()) {
                        checkCandleTouch(ev.x, ev.y, cx, if (slicesCutCount == 0) upperTopCy else topCy, rx * 0.68f)
                        return true
                    }
                    if (slicesCutCount > 0) {
                        for (s in 0 until slicesCutCount) {
                            val midAngle = Math.toRadians((s * 45f + 22.5f).toDouble())
                            val sxPos = cx + cos(midAngle).toFloat() * (rx * 0.56f + sliceOffsets[s])
                            val syPos = topCy + 22f * d + sin(midAngle).toFloat() * (ry * 0.65f + sliceOffsets[s] * 0.45f)
                            if (hypot(ev.x - sxPos, ev.y - syPos) < 34f * d) {
                                selectedSliceIdx = s
                                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                onSliceTapped(s)
                                return true
                            }
                        }
                    }
                    if (slicesCutCount < sliceTotal) {
                        knifeDragging = true
                        cutCommittedInDrag = false
                        knifeStartY = ev.y
                        knifeX = ev.x
                        knifeY = ev.y
                        return true
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!allCandlesOut()) {
                        checkCandleTouch(ev.x, ev.y, cx, if (slicesCutCount == 0) upperTopCy else topCy, rx * 0.68f)
                        return true
                    }
                    if (knifeDragging) {
                        knifeX = ev.x
                        knifeY = ev.y
                        if (!cutCommittedInDrag && ev.y - knifeStartY > 38f * d && abs(ev.x - cx) < rx * 1.15f) {
                            cutCommittedInDrag = true
                            cutNextSliceLocal()
                        }
                        return true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    knifeDragging = false
                    cutCommittedInDrag = false
                }
            }
            return true
        }

        private fun checkCandleTouch(tx: Float, ty: Float, cx: Float, candleBaseY: Float, spreadW: Float) {
            for (i in 0 until candleCount) {
                if (!candleLit[i]) continue
                val frac = (i - 3) / 3f
                val kx = cx + frac * spreadW
                val flameY = candleBaseY - 48f * d
                if (hypot(tx - kx, ty - flameY) < 38f * d) {
                    candleLit[i] = false
                    candleSmoke[i] = 0.01f
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    burstSparkles(kx, flameY, 12)
                    onCandleBlown(i)
                }
            }
        }

        private fun drawCutFace(canvas: Canvas, cx: Float, topCy: Float, ex: Float, ey: Float, cakeH: Float, darker: Boolean) {
            facePath.reset()
            facePath.moveTo(cx, topCy)
            facePath.lineTo(ex, ey)
            facePath.lineTo(ex, ey + cakeH)
            facePath.lineTo(cx, topCy + cakeH)
            facePath.close()
            canvas.drawPath(facePath, if (darker) spongeDarkPaint else spongeLightPaint)

            for (k in 1..6) {
                val t = k / 7f
                val mx = cx + (ex - cx) * t
                val my = topCy + (ey - topCy) * t
                canvas.drawCircle(mx, my + cakeH * (0.16f + (k % 3) * 0.04f), 1.3f * d, crumbPaint)
                canvas.drawCircle(mx, my + cakeH * (0.56f + (k % 2) * 0.05f), 1.2f * d, crumbPaint)
                canvas.drawCircle(mx, my + cakeH * (0.86f - (k % 3) * 0.03f), 1.2f * d, crumbPaint)
            }

            facePath.reset()
            facePath.moveTo(cx, topCy + cakeH * 0.28f)
            facePath.lineTo(ex, ey + cakeH * 0.28f)
            facePath.lineTo(ex, ey + cakeH * 0.41f)
            facePath.lineTo(cx, topCy + cakeH * 0.41f)
            facePath.close()
            canvas.drawPath(facePath, creamLayerPaint)

            facePath.reset()
            facePath.moveTo(cx, topCy + cakeH * 0.41f)
            facePath.lineTo(ex, ey + cakeH * 0.41f)
            facePath.lineTo(ex, ey + cakeH * 0.49f)
            facePath.lineTo(cx, topCy + cakeH * 0.49f)
            facePath.close()
            canvas.drawPath(facePath, berryLayerPaint)

            facePath.reset()
            facePath.moveTo(cx, topCy + cakeH * 0.67f)
            facePath.lineTo(ex, ey + cakeH * 0.67f)
            facePath.lineTo(ex, ey + cakeH * 0.79f)
            facePath.lineTo(cx, topCy + cakeH * 0.79f)
            facePath.close()
            canvas.drawPath(facePath, creamLayerPaint)
        }

        private fun drawCurvedOuterWallArc(
            canvas: Canvas, cx: Float, topCy: Float, rx: Float, ry: Float, cakeH: Float,
            startDeg: Float, sweepDeg: Float, wallPaint: Paint, withDrips: Boolean
        ) {
            val sDeg = startDeg.coerceIn(0f, 180f)
            val eDeg = (startDeg + sweepDeg).coerceIn(0f, 180f)
            val sw = eDeg - sDeg
            if (sw <= 0.5f) return

            rectTop.set(cx - rx, topCy - ry, cx + rx, topCy + ry)
            rectBot.set(cx - rx, topCy + cakeH - ry, cx + rx, topCy + cakeH + ry)

            val radStart = Math.toRadians(sDeg.toDouble())
            val radEnd = Math.toRadians(eDeg.toDouble())
            val x1 = cx + rx * cos(radStart).toFloat()
            val y1 = topCy + ry * sin(radStart).toFloat()
            val x2 = cx + rx * cos(radEnd).toFloat()
            val y2 = topCy + ry * sin(radEnd).toFloat()

            wallPath.reset()
            wallPath.moveTo(x1, y1)
            wallPath.arcTo(rectTop, sDeg, sw, false)
            wallPath.lineTo(x2, y2 + cakeH)
            wallPath.arcTo(rectBot, eDeg, -sw, false)
            wallPath.close()
            canvas.drawPath(wallPath, wallPaint)
            canvas.drawPath(wallPath, frostingHighlightPaint)

            goldBandPaint.strokeWidth = 2.4f * d
            rectF.set(cx - rx, topCy + cakeH * 0.78f - ry, cx + rx, topCy + cakeH * 0.78f + ry)
            canvas.drawArc(rectF, sDeg, sw, false, goldBandPaint)

            val shellCount = ((sw / 11f).toInt()).coerceAtLeast(3)
            for (k in 0 until shellCount) {
                val deg = sDeg + ((k + 0.5f) / shellCount) * sw
                val rad = Math.toRadians(deg.toDouble())
                val bx = cx + rx * 0.99f * cos(rad).toFloat()
                val by = topCy + cakeH + ry * 0.99f * sin(rad).toFloat()
                canvas.drawCircle(bx, by + 1.3f * d, 4.9f * d, shellShadowPaint)
                canvas.drawCircle(bx, by - 0.3f * d, 4.4f * d, shellBasePaint)
                canvas.drawCircle(bx - 1.1f * d, by - 1.6f * d, 1.8f * d, shellHiPaint)
            }

            if (withDrips) {
                val dripCount = ((sw / 19f).toInt()).coerceAtLeast(2)
                for (k in 0 until dripCount) {
                    val frac = (k + 0.5f) / dripCount.toFloat()
                    val deg = sDeg + frac * sw
                    val rad = Math.toRadians(deg.toDouble())
                    val dx = cx + rx * cos(rad).toFloat()
                    val dy = topCy + ry * sin(rad).toFloat()
                    val seed = (deg * 1.7f + k * 23f).toInt()
                    val dripLen = (12f + (abs(seed) % 21)) * d
                    val topW = (5.8f + (abs(seed) % 3) * 0.8f) * d
                    val bulbW = topW * 0.74f

                    dripPath.reset()
                    dripPath.moveTo(dx - topW + 1.2f * d, dy)
                    dripPath.lineTo(dx + topW + 1.4f * d, dy)
                    dripPath.cubicTo(dx + topW * 0.65f + 1.4f * d, dy + dripLen * 0.55f, dx + bulbW + 1.4f * d, dy + dripLen * 0.85f, dx + 1.2f * d, dy + dripLen + 4.2f * d)
                    dripPath.cubicTo(dx - bulbW + 1.2f * d, dy + dripLen * 0.85f, dx - topW * 0.65f + 1.2f * d, dy + dripLen * 0.55f, dx - topW + 1.2f * d, dy)
                    dripPath.close()
                    canvas.drawPath(dripPath, dripShadowPaint)

                    dripPath.reset()
                    dripPath.moveTo(dx - topW, dy - 1f * d)
                    dripPath.lineTo(dx + topW, dy - 1f * d)
                    dripPath.cubicTo(dx + topW * 0.62f, dy + dripLen * 0.55f, dx + bulbW, dy + dripLen * 0.86f, dx, dy + dripLen + 3.5f * d)
                    dripPath.cubicTo(dx - bulbW, dy + dripLen * 0.86f, dx - topW * 0.62f, dy + dripLen * 0.55f, dx - topW, dy - 1f * d)
                    dripPath.close()
                    canvas.drawPath(dripPath, dripBasePaint)
                    canvas.drawOval(dx - bulbW * 0.42f, dy + dripLen * 0.66f, dx - bulbW * 0.05f, dy + dripLen * 0.90f, dripGlossPaint)
                }
            }
        }

        private fun drawPipedRosette(canvas: Canvas, x: Float, y: Float, sc: Float = 1f) {
            canvas.drawCircle(x + 0.8f * d * sc, y + 2.0f * d * sc, 6.8f * d * sc, rosetteShadePaint)
            canvas.drawCircle(x, y, 6.2f * d * sc, rosetteMidPaint)
            rectF.set(x - 4.1f * d * sc, y - 4.1f * d * sc, x + 4.1f * d * sc, y + 4.1f * d * sc)
            canvas.drawArc(rectF, 15f, 250f, false, rosetteSwirlPaint)
            canvas.drawCircle(x - 1.1f * d * sc, y - 1.5f * d * sc, 2.0f * d * sc, shellHiPaint)
        }

        private fun drawRealisticStrawberry(canvas: Canvas, x: Float, y: Float, scale: Float = 1f) {
            val r = 7.0f * d * scale
            canvas.save()
            canvas.translate(x, y)
            canvas.drawOval(-r * 0.9f, r * 0.25f, r * 0.95f, r * 0.95f, candleShadowPaint)
            berryPath.reset()
            berryPath.moveTo(0f, -r * 1.15f)
            berryPath.cubicTo(r * 0.95f, -r * 0.65f, r * 1.05f, r * 0.45f, 0f, r * 0.88f)
            berryPath.cubicTo(-r * 1.05f, r * 0.45f, -r * 0.95f, -r * 0.65f, 0f, -r * 1.15f)
            berryPath.close()
            berryPaint.shader = RadialGradient(
                -r * 0.28f, -r * 0.35f, r * 1.4f,
                intArrayOf(Color.parseColor("#FF4D6D"), Color.parseColor("#DC2626"), Color.parseColor("#7F1D1D")),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawPath(berryPath, berryPaint)
            canvas.drawCircle(-r * 0.32f, -r * 0.05f, 0.72f * d, berrySeedPaint)
            canvas.drawCircle(r * 0.28f, -r * 0.12f, 0.72f * d, berrySeedPaint)
            canvas.drawCircle(0f, r * 0.22f, 0.72f * d, berrySeedPaint)
            canvas.drawOval(-r * 0.46f, -r * 0.62f, -r * 0.14f, -r * 0.22f, dripGlossPaint)
            canvas.drawOval(-r * 0.58f, -r * 1.25f, r * 0.05f, -r * 0.82f, leafPaint)
            canvas.drawOval(-r * 0.05f, -r * 1.25f, r * 0.58f, -r * 0.82f, leafHiPaint)
            canvas.restore()
        }

        private fun drawBlueberryAndGoldPearl(canvas: Canvas, x: Float, y: Float) {
            val r = 4.0f * d
            blueberryPaint.shader = RadialGradient(
                x - r * 0.3f, y - r * 0.35f, r * 1.4f,
                intArrayOf(Color.parseColor("#60A5FA"), Color.parseColor("#1E3A8A"), Color.parseColor("#0F172A")),
                floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawCircle(x, y, r, blueberryPaint)
            canvas.drawCircle(x - r * 0.32f, y - r * 0.35f, r * 0.28f, dripGlossPaint)

            val gx = x + 6.0f * d; val gy = y + 1.8f * d
            goldPearlPaint.shader = RadialGradient(
                gx - 1.2f * d, gy - 1.2f * d, 3.4f * d,
                intArrayOf(Color.WHITE, Color.parseColor("#FDE047"), Color.parseColor("#926517")),
                floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawCircle(gx, gy, 2.5f * d, goldPearlPaint)
        }

        private fun drawCrownDecorationsOnAngle(canvas: Canvas, cx: Float, topCy: Float, rx: Float, ry: Float, deg: Float, idx: Int, sc: Float = 1f) {
            val rad = Math.toRadians(deg.toDouble())
            val dx = cx + rx * 0.80f * cos(rad).toFloat()
            val dy = topCy + ry * 0.80f * sin(rad).toFloat()
            drawPipedRosette(canvas, dx, dy, sc)
            if (idx % 2 == 0) {
                drawRealisticStrawberry(canvas, dx, dy - 3.0f * d * sc, scale = 0.88f * sc)
            } else {
                drawBlueberryAndGoldPearl(canvas, dx - 2f * d, dy - 2f * d)
            }
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val cx = w * 0.5f
            val cy = h * 0.57f
            val rx = min(w * 0.40f, 154f * d)
            val ry = rx * 0.34f
            val cakeH = 78f * d
            val topCy = cy - 36f * d
            val tableY = topCy + cakeH + ry + 10f * d

            val litCount = candleLit.count { it }
            val litRatio = (litCount.toFloat() / candleCount.toFloat())
            val sparkBoost = if (sparklersActive) 0.45f else 0f
            val flicker = 1f + 0.048f * sin((animTime * 11.5f).toDouble()).toFloat()

            // 1. Studio Backdrop & Polished Marble Tabletop
            canvas.drawRect(0f, 0f, w, h, studioBgPaint)
            canvas.drawRect(0f, tableY, w, h, tableTopPaint)
            canvas.drawLine(0f, tableY, w, tableY, tableHorizonPaint)

            val auraAlpha = ((26 + (litRatio + sparkBoost).coerceAtMost(1.3f) * 66f) * flicker).toInt().coerceIn(18, 118)
            candleAuraPaint.shader = RadialGradient(
                cx, topCy - 64f * d, rx * 2.25f,
                intArrayOf(Color.argb(auraAlpha, 255, 198, 92), Color.argb((auraAlpha * 0.42f).toInt(), 244, 114, 182), Color.TRANSPARENT),
                floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, topCy - 64f * d, rx * 2.25f, candleAuraPaint)

            // 2. Sculpted Turned Brushed-Gold & Porcelain Pedestal Stand
            val footY = tableY + 38f * d
            canvas.drawOval(cx - rx * 1.10f, footY - 11f * d, cx + rx * 1.10f, footY + 24f * d, pedestalShadowPaint)
            rectF.set(cx - rx * 0.52f, footY - 8f * d, cx + rx * 0.52f, footY + 12f * d)
            canvas.drawOval(rectF, pedestalFootPaint)
            rectF.set(cx - rx * 0.44f, footY - 11f * d, cx + rx * 0.44f, footY + 5f * d)
            canvas.drawOval(rectF, pedestalFootPaint)

            val platterBottomY = topCy + cakeH + ry * 0.96f
            stemPath.reset()
            stemPath.moveTo(cx - 24f * d, platterBottomY - 6f * d)
            stemPath.cubicTo(cx - 12f * d, (platterBottomY + footY) * 0.5f, cx - 14f * d, footY - 14f * d, cx - 32f * d, footY - 4f * d)
            stemPath.lineTo(cx + 32f * d, footY - 4f * d)
            stemPath.cubicTo(cx + 14f * d, footY - 14f * d, cx + 12f * d, (platterBottomY + footY) * 0.5f, cx + 24f * d, platterBottomY - 6f * d)
            stemPath.close()
            canvas.drawPath(stemPath, pedestalStemPaint)

            rectF.set(cx - rx * 1.24f, topCy + cakeH - ry * 0.52f + 7f * d, cx + rx * 1.24f, topCy + cakeH + ry * 1.16f + 7f * d)
            canvas.drawOval(rectF, plateUnderPaint)
            rectF.set(cx - rx * 1.24f, topCy + cakeH - ry * 0.58f, cx + rx * 1.24f, topCy + cakeH + ry * 1.10f)
            canvas.drawOval(rectF, plateTopPaint)
            canvas.drawOval(rectF, plateSpecPaint)
            canvas.drawOval(cx - rx * 1.07f, topCy + cakeH - ry * 0.85f, cx + rx * 1.07f, topCy + cakeH + ry * 1.05f, cakeContactAoPaint)

            val upperRx = rx * 0.65f
            val upperRy = ry * 0.65f
            val upperH = 42f * d
            val upperTopCy = topCy - upperH + 4f * d

            // 3. Render GRAND TWO-TIER PATISSERIE CAKE (Uncut) OR 8-SLICE SEPARATED WEDGES (When Cutting!)
            if (slicesCutCount == 0) {
                // Lower Grand Tier
                drawCurvedOuterWallArc(canvas, cx, topCy, rx, ry, cakeH, 0f, 180f, frostingBodyPaint, withDrips = true)
                rectTop.set(cx - rx, topCy - ry, cx + rx, topCy + ry)
                canvas.drawOval(rectTop, ganacheTopPaint)
                canvas.drawOval(rectTop, ganacheSpecPaint)
                canvas.drawOval(rectTop, ganacheRimPaint)

                // Lower Tier front corner rosettes & berries
                for (rIdx in 0 until 8) {
                    val deg = rIdx * 45f + 22.5f
                    if (deg <= 180f) drawCrownDecorationsOnAngle(canvas, cx, topCy, rx * 0.94f, ry * 0.94f, deg, rIdx, sc = 0.82f)
                }

                // Upper Tier Contact Shadow + Upper Rose-Velvet Tier with Chocolate Ganache Crown!
                canvas.drawOval(cx - upperRx * 1.08f, topCy - upperRy * 0.90f, cx + upperRx * 1.08f, topCy + upperRy * 1.12f, candleShadowPaint)
                drawCurvedOuterWallArc(canvas, cx, upperTopCy, upperRx, upperRy, upperH, 0f, 180f, upperTierBodyPaint, withDrips = true)
                rectTop.set(cx - upperRx, upperTopCy - upperRy, cx + upperRx, upperTopCy + upperRy)
                canvas.drawOval(rectTop, ganacheTopPaint)
                canvas.drawOval(rectTop, ganacheSpecPaint)
                canvas.drawOval(rectTop, ganacheRimPaint)

                // Twin Golden Fountain Sparkler Tubes mounted on left & right shoulders of the lower tier!
                for (side in intArrayOf(-1, 1)) {
                    val sxBase = cx + side * (rx * 0.78f)
                    val syBase = topCy - 4f * d
                    val syTop = cy - 76f * d
                    sparklerTubePaint.shader = LinearGradient(
                        sxBase - 3.6f * d, 0f, sxBase + 3.6f * d, 0f,
                        intArrayOf(Color.parseColor("#785516"), Color.parseColor("#FEF08A"), Color.parseColor("#926517")),
                        null, Shader.TileMode.CLAMP
                    )
                    rectF.set(sxBase - 3.4f * d, syTop, sxBase + 3.4f * d, syBase)
                    canvas.drawRoundRect(rectF, 2f * d, 2f * d, sparklerTubePaint)
                    if (sparklersActive) {
                        flamePaint.shader = RadialGradient(
                            sxBase, syTop, 18f * d,
                            intArrayOf(Color.WHITE, Color.argb(215, 253, 224, 71), Color.TRANSPARENT),
                            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
                        )
                        canvas.drawCircle(sxBase, syTop, 18f * d, flamePaint)
                        flamePaint.shader = null
                    }
                }

                // Embossed Dark-Chocolate & 24K Gold Name Plaque on Front Face of Lower Tier
                val cleanName = partnerName.trim().ifBlank { "Birthday Star" }.take(15)
                val pw = (plaqueTxtPaint.measureText(cleanName) + 30f * d).coerceIn(88f * d, rx * 1.16f)
                val ph = 24f * d
                val py = topCy + ry + cakeH * 0.44f
                rectF.set(cx - pw * 0.5f + 1.5f * d, py - ph * 0.5f + 2.5f * d, cx + pw * 0.5f + 1.5f * d, py + ph * 0.5f + 2.5f * d)
                canvas.drawRoundRect(rectF, 11f * d, 11f * d, candleShadowPaint)
                rectF.set(cx - pw * 0.5f, py - ph * 0.5f, cx + pw * 0.5f, py + ph * 0.5f)
                canvas.drawRoundRect(rectF, 11f * d, 11f * d, plaqueBgPaint)
                canvas.drawRoundRect(rectF, 11f * d, 11f * d, plaqueRimPaint)
                val pfm = plaqueTxtPaint.fontMetrics
                canvas.drawText(cleanName, cx, py - (pfm.ascent + pfm.descent) * 0.5f, plaqueTxtPaint)
            } else {
                // 8-SLICE DEPTH-SORTED CEREMONIAL SEPARATION (45° each slice!)
                for (s in sliceDrawOrder) {
                    val startDeg = s * 45f
                    val endDeg = startDeg + 45f
                    val midRad = Math.toRadians((startDeg + 22.5f).toDouble())
                    val off = sliceOffsets[s]
                    val ox = (cos(midRad) * off).toFloat()
                    val oy = (sin(midRad) * off * 0.46f).toFloat()

                    canvas.save()
                    canvas.translate(ox, oy)

                    val x1 = cx + rx * cos(Math.toRadians(startDeg.toDouble())).toFloat()
                    val y1 = topCy + ry * sin(Math.toRadians(startDeg.toDouble())).toFloat()
                    val x2 = cx + rx * cos(Math.toRadians(endDeg.toDouble())).toFloat()
                    val y2 = topCy + ry * sin(Math.toRadians(endDeg.toDouble())).toFloat()

                    val isCut = s < slicesCutCount
                    if (isCut) {
                        drawCutFace(canvas, cx, topCy, x1, y1, cakeH, darker = false)
                        drawCutFace(canvas, cx, topCy, x2, y2, cakeH, darker = true)
                    }

                    drawCurvedOuterWallArc(canvas, cx, topCy, rx, ry, cakeH, startDeg, 45f, frostingBodyPaint, withDrips = true)
                    rectTop.set(cx - rx, topCy - ry, cx + rx, topCy + ry)
                    canvas.drawArc(rectTop, startDeg, 45f, true, ganacheTopPaint)
                    canvas.drawArc(rectTop, startDeg, 45f, true, ganacheSpecPaint)

                    if (isCut) {
                        cutEdgeLinePaint.strokeWidth = if (s == selectedSliceIdx) 2.4f * d else 1.1f * d
                        cutEdgeLinePaint.color = if (s == selectedSliceIdx) Color.parseColor("#FEF08A") else Color.argb(120, 245, 214, 123)
                        canvas.drawArc(rectTop, startDeg, 45f, true, cutEdgeLinePaint)
                    }

                    drawCrownDecorationsOnAngle(canvas, cx, topCy, rx, ry, startDeg + 22.5f, s, sc = 0.92f)
                    canvas.restore()
                }
            }

            // 4. Seven Realistic Subsurface-Lit Wax Taper Candles (Mounted on Upper Tier Crown when uncut!)
            val candleAnchorY = if (slicesCutCount == 0) upperTopCy else topCy
            val candleSpread = if (slicesCutCount == 0) upperRx * 0.72f else rx * 0.64f
            val waxPalettes = arrayOf(
                intArrayOf(Color.parseColor("#FEF3C7"), Color.parseColor("#F5D67B"), Color.parseColor("#B8892D")),
                intArrayOf(Color.parseColor("#FCE7F3"), Color.parseColor("#F472B6"), Color.parseColor("#AD3A74")),
                intArrayOf(Color.parseColor("#E0F2FE"), Color.parseColor("#38BDF8"), Color.parseColor("#0284C7")),
                intArrayOf(Color.parseColor("#FFFDF7"), Color.parseColor("#F1E4CF"), Color.parseColor("#B59E7D")),
                intArrayOf(Color.parseColor("#E0F2FE"), Color.parseColor("#38BDF8"), Color.parseColor("#0284C7")),
                intArrayOf(Color.parseColor("#FCE7F3"), Color.parseColor("#F472B6"), Color.parseColor("#AD3A74")),
                intArrayOf(Color.parseColor("#FEF3C7"), Color.parseColor("#F5D67B"), Color.parseColor("#B8892D"))
            )
            for (i in 0 until candleCount) {
                val frac = (i - 3) / 3f
                val kx = cx + frac * candleSpread
                val baseKy = candleAnchorY + abs(frac) * 7f * d - 2f * d
                val ch = (42f - abs(frac) * 5f) * d
                val cw = 7.4f * d

                canvas.drawOval(kx - cw * 0.9f, baseKy - 2f * d, kx + cw * 1.15f, baseKy + 5f * d, candleShadowPaint)
                brassHolderPaint.shader = LinearGradient(
                    kx - cw * 0.8f, baseKy, kx + cw * 0.8f, baseKy,
                    intArrayOf(Color.parseColor("#785516"), Color.parseColor("#FEF08A"), Color.parseColor("#B8892D")),
                    null, Shader.TileMode.CLAMP
                )
                rectF.set(kx - cw * 0.78f, baseKy - 3.5f * d, kx + cw * 0.78f, baseKy + 2.8f * d)
                canvas.drawOval(rectF, brassHolderPaint)

                val pal = waxPalettes[i]
                candleBodyPaint.shader = LinearGradient(
                    kx - cw * 0.5f, 0f, kx + cw * 0.5f, 0f,
                    intArrayOf(pal[2], pal[0], pal[1], pal[2]),
                    floatArrayOf(0f, 0.34f, 0.72f, 1f), Shader.TileMode.CLAMP
                )
                rectF.set(kx - cw * 0.5f, baseKy - ch, kx + cw * 0.5f, baseKy)
                canvas.drawRoundRect(rectF, 3.4f * d, 3.4f * d, candleBodyPaint)

                for (st in 0..2) {
                    val syStripe = baseKy - ch * (0.24f + st * 0.24f)
                    canvas.drawLine(kx - cw * 0.42f, syStripe + 2f * d, kx + cw * 0.42f, syStripe - 2.8f * d, candleStripePaint)
                }

                if (candleLit[i]) {
                    candleSubsurfacePaint.shader = LinearGradient(
                        kx, baseKy - ch, kx, baseKy - ch * 0.55f,
                        intArrayOf(Color.argb(170, 255, 185, 60), Color.TRANSPARENT),
                        null, Shader.TileMode.CLAMP
                    )
                    rectF.set(kx - cw * 0.48f, baseKy - ch, kx + cw * 0.48f, baseKy - ch * 0.55f)
                    canvas.drawRoundRect(rectF, 3.2f * d, 3.2f * d, candleSubsurfacePaint)
                }

                canvas.drawLine(kx, baseKy - ch, kx + 0.5f * d, baseKy - ch - 5f * d, wickPaint)

                if (candleLit[i]) {
                    val sway1 = sin((animTime * 11.5f + i * 1.9f).toDouble()).toFloat()
                    val sway2 = cos((animTime * 19.0f + i * 2.7f).toDouble()).toFloat()
                    val tipDx = (sway1 * 1.9f + sway2 * 0.7f) * d
                    val stretch = (1f + 0.08f * sway2)
                    val flameBaseY = baseKy - ch - 4f * d
                    val flameH = 19.5f * d * stretch
                    val flameW = 5.5f * d

                    flamePaint.shader = RadialGradient(
                        kx + tipDx * 0.35f, flameBaseY - flameH * 0.48f, 23f * d,
                        intArrayOf(Color.argb(100, 255, 196, 68), Color.argb(35, 251, 146, 60), Color.TRANSPARENT),
                        floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(kx + tipDx * 0.35f, flameBaseY - flameH * 0.48f, 23f * d, flamePaint)
                    flamePaint.shader = null

                    flamePath.reset()
                    flamePath.moveTo(kx, flameBaseY)
                    flamePath.cubicTo(kx - flameW, flameBaseY - flameH * 0.25f, kx - flameW * 0.65f + tipDx * 0.4f, flameBaseY - flameH * 0.72f, kx + tipDx, flameBaseY - flameH)
                    flamePath.cubicTo(kx + flameW * 0.65f + tipDx * 0.4f, flameBaseY - flameH * 0.72f, kx + flameW, flameBaseY - flameH * 0.25f, kx, flameBaseY)
                    flamePath.close()
                    flamePaint.shader = LinearGradient(
                        kx, flameBaseY, kx + tipDx, flameBaseY - flameH,
                        intArrayOf(Color.parseColor("#3B82F6"), Color.parseColor("#F59E0B"), Color.parseColor("#FDE047"), Color.parseColor("#FFFBEB")),
                        floatArrayOf(0f, 0.22f, 0.62f, 1f), Shader.TileMode.CLAMP
                    )
                    canvas.drawPath(flamePath, flamePaint)
                    flamePaint.shader = null

                    flamePaint.color = Color.argb(235, 255, 253, 232)
                    rectF.set(kx - 2.1f * d + tipDx * 0.22f, flameBaseY - flameH * 0.62f, kx + 2.1f * d + tipDx * 0.22f, flameBaseY - 2.4f * d)
                    canvas.drawOval(rectF, flamePaint)
                } else if (candleSmoke[i] in 0.01f..0.99f) {
                    val sm = candleSmoke[i]
                    if (sm < 0.28f) {
                        flamePaint.color = Color.argb(((1f - sm / 0.28f) * 235f).toInt(), 251, 146, 60)
                        canvas.drawCircle(kx + 0.5f * d, baseKy - ch - 5f * d, 2.0f * d, flamePaint)
                    }
                    for (puff in 0 until 4) {
                        val pSm = (sm - puff * 0.11f).coerceIn(0f, 1f)
                        if (pSm <= 0f) continue
                        val a = ((1f - pSm) * 115f).toInt().coerceIn(0, 120)
                        smokePaint.color = Color.argb(a, 226, 232, 240)
                        val syP = baseKy - ch - 8f * d - pSm * 44f * d
                        val sxP = kx + sin((pSm * 7.5f + i + puff * 0.9f).toDouble()).toFloat() * (6f + pSm * 9f) * d
                        canvas.drawCircle(sxP, syP, (2.4f + pSm * 6.4f) * d, smokePaint)
                    }
                }
            }

            // Front berries on Upper Tier Crown (drawn after candles for 3D foreground overlap)
            if (slicesCutCount == 0) {
                for (rIdx in 0 until 8) {
                    val deg = rIdx * 45f + 22.5f
                    if (deg <= 180f) drawCrownDecorationsOnAngle(canvas, cx, upperTopCy, upperRx, upperRy, deg, rIdx, sc = 0.78f)
                }
            }

            // Glowing Golden Slice Cut-Beam flash right through the cake!
            if (cutBeamAlpha > 0.02f) {
                cutBeamPaint.color = Color.argb((cutBeamAlpha * 230f).toInt().coerceIn(0, 230), 254, 240, 138)
                canvas.drawLine(cutBeamX, topCy - 45f * d, cutBeamX, topCy + cakeH + 14f * d, cutBeamPaint)
            }

            // 5. Mirror-Chrome & Walnut-Handle Patisserie Cake Server Knife
            if (allCandlesOut() && slicesCutCount < sliceTotal) {
                val kx = if (knifeDragging) knifeX else (cx + rx * 0.85f + sin(animTime * 2.6f).toFloat() * 5.5f * d)
                val ky = if (knifeDragging) knifeY else (topCy - 56f * d + cos(animTime * 2.6f).toFloat() * 4.5f * d)
                canvas.save()
                canvas.translate(kx, ky)
                canvas.rotate(if (knifeDragging) -15f else -27f)
                knifePath.reset()
                knifePath.moveTo(-66f * d, 0f)
                knifePath.quadTo(-22f * d, -11.5f * d, 16f * d, -6.5f * d)
                knifePath.lineTo(16f * d, 6.2f * d)
                knifePath.lineTo(-66f * d, 3.8f * d)
                knifePath.close()
                canvas.drawPath(knifePath, knifeBladePaint)
                canvas.drawLine(-58f * d, -1.5f * d, 14f * d, -4.5f * d, knifeEdgePaint)
                rectF.set(16f * d, -6.0f * d, 58f * d, 6.0f * d)
                canvas.drawRoundRect(rectF, 5.5f * d, 5.5f * d, knifeHandlePaint)
                canvas.drawRoundRect(rectF, 5.5f * d, 5.5f * d, knifeGoldPaint)
                canvas.restore()
            }

            // 6. Fountain Sparkler Micro-Sparks + Party Popper Confetti
            for (i in 0 until spMax) {
                val lf = spLife[i]
                if (lf <= 0f) continue
                val ratio = (lf / spMaxLife[i]).coerceIn(0f, 1f)
                val a = (255f * ratio).toInt().coerceIn(0, 255)
                val col = spCol[i]
                sparkPaint.color = Color.argb(a, Color.red(col), Color.green(col), Color.blue(col))
                if (spIsConf[i]) {
                    rectF.set(spX[i] - 3.6f * d, spY[i] - 1.8f * d, spX[i] + 3.6f * d, spY[i] + 1.8f * d)
                    canvas.drawRect(rectF, sparkPaint)
                } else {
                    canvas.drawCircle(spX[i], spY[i], spRad[i] * (0.4f + 0.6f * ratio), sparkPaint)
                }
            }

            // 7. Playful Flying Sweet-Bite Toast Floating Upward
            if (biteAnimProg < 1f && biteBannerText.isNotBlank()) {
                val a = ((1f - biteAnimProg) * 255f).toInt().coerceIn(0, 255)
                biteToastPaint.alpha = a
                canvas.drawText(biteBannerText, biteStartX, biteStartY - 62f * d - biteAnimProg * 68f * d, biteToastPaint)
            }

            val hintTxt = when {
                !sparklersActive && !allCandlesOut() -> "Ignite Sparklers or swipe across the 7 candles to blow them out"
                !allCandlesOut() -> "Swipe across the 7 glowing candles to blow them out together"
                slicesCutCount == 0 -> "Drag the cake knife down to slice our 8-piece cake!"
                slicesCutCount < sliceTotal -> "Keep slicing ($slicesCutCount/$sliceTotal) • Tap any cut slice to Feed a Bite!"
                else -> "All 8/8 slices cut! Feed a bite or fire the Party Popper 🎉"
            }
            canvas.drawText(hintTxt, cx, footY + 38f * d, hintPaint)
        }
    }

    // ================= ACT 7: GRAND 5-MINUTE PARTY FINALE CONFETTI & CELEBRATION BACKDROP =================

    private class BirthdayFinaleConfettiView(ctx: Context) : View(ctx) {
        private val d = resources.displayMetrics.density
        private val rng = java.util.Random(999L)
        private val maxP = 180
        private val px = FloatArray(maxP)
        private val py = FloatArray(maxP)
        private val vx = FloatArray(maxP)
        private val vy = FloatArray(maxP)
        private val rot = FloatArray(maxP)
        private val vRot = FloatArray(maxP)
        private val col = IntArray(maxP)
        private val bgPaint = Paint()
        private val cPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val rectF = RectF()
        private var lastMs = System.currentTimeMillis()
        private var active = true

        private val palette = intArrayOf(
            Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"),
            Color.parseColor("#F472B6"), Color.parseColor("#38BDF8"),
            Color.parseColor("#C084FC"), Color.WHITE
        )

        private val ticker = object : Runnable {
            override fun run() {
                if (!active) return
                val now = System.currentTimeMillis()
                val dt = ((now - lastMs).coerceIn(8L, 35L)) / 1000f
                lastMs = now
                val w = width.toFloat().coerceAtLeast(1f)
                val h = height.toFloat().coerceAtLeast(1f)
                for (i in 0 until maxP) {
                    px[i] += vx[i] * dt
                    py[i] += vy[i] * dt
                    vx[i] *= 0.992f
                    vy[i] = (vy[i] + 38f * d * dt).coerceAtMost(125f * d)
                    rot[i] += vRot[i] * dt
                    if (py[i] > h + 20f * d) {
                        px[i] = rng.nextFloat() * w
                        py[i] = -18f * d - rng.nextFloat() * 40f * d
                        vx[i] = (rng.nextFloat() - 0.5f) * 32f * d
                        vy[i] = (34f + rng.nextFloat() * 54f) * d
                    }
                }
                postInvalidateOnAnimation()
                postOnAnimation(this)
            }
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w <= 0 || h <= 0) return
            bgPaint.shader = RadialGradient(
                w * 0.5f, h * 0.36f, h * 0.78f,
                intArrayOf(Color.parseColor("#211635"), Color.parseColor("#0D0F22"), Color.parseColor("#04060E")),
                floatArrayOf(0f, 0.54f, 1f), Shader.TileMode.CLAMP
            )
            for (i in 0 until maxP) {
                px[i] = rng.nextFloat() * w
                py[i] = rng.nextFloat() * h
                vx[i] = (rng.nextFloat() - 0.5f) * 28f * d
                vy[i] = (28f + rng.nextFloat() * 55f) * d
                rot[i] = rng.nextFloat() * 360f
                vRot[i] = (rng.nextFloat() - 0.5f) * 260f
                col[i] = palette[i % palette.size]
            }
        }

        fun fireCannonBlast() {
            val w = width.toFloat().coerceAtLeast(300f)
            val h = height.toFloat().coerceAtLeast(500f)
            for (i in 0 until maxP) {
                val fromLeft = i % 2 == 0
                px[i] = if (fromLeft) w * 0.08f else w * 0.92f
                py[i] = h * 0.82f
                val ang = if (fromLeft) (-1.15f + rng.nextFloat() * 0.65f) else (-2.65f + rng.nextFloat() * 0.65f)
                val spd = (190f + rng.nextFloat() * 260f) * d
                vx[i] = cos(ang) * spd
                vy[i] = sin(ang) * spd
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            active = true
            lastMs = System.currentTimeMillis()
            postOnAnimation(ticker)
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            active = false
            removeCallbacks(ticker)
        }

        override fun onVisibilityChanged(changedView: View, visibility: Int) {
            super.onVisibilityChanged(changedView, visibility)
            if (visibility != VISIBLE) removeCallbacks(ticker)
            else if (active) postOnAnimation(ticker)
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            canvas.drawRect(0f, 0f, w, h, bgPaint)
            for (i in 0 until maxP) {
                cPaint.color = col[i]
                cPaint.alpha = 205
                canvas.save()
                canvas.translate(px[i], py[i])
                canvas.rotate(rot[i])
                rectF.set(-4.0f * d, -1.9f * d, 4.0f * d, 1.9f * d)
                canvas.drawRect(rectF, cPaint)
                canvas.restore()
            }
        }
    }

    // ================= MAIN 7-ACT 5-MINUTE GRAND BIRTHDAY PARTY DIALOG =================

    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    internal fun launchBirthdayCelebrationShow(
        activity: Activity,
        friend: FriendProfile,
        payload: LiveShowPayload,
        blurTargetView: View?
    ) {
        if (activity.isFinishing || activity.isDestroyed) return
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val cfg = payload.config
        val totalStages = 7 // 0=Countdown, 1=Fireworks(4 Chapters), 2=WishCard, 3=SkyLanterns, 4=BalloonPop, 5=MegaCake, 6=Finale

        val showDlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        showDlg.setCancelable(false)

        val root = FrameLayout(activity).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#04060E"))
        }

        val stageHost = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        root.addView(stageHost)

        val sfxEngine = BirthdayProFoleySfxEngine().apply { prewarmAsync() }
        val audioCtrl = BirthdaySoftAudioController(
            activity = activity,
            streamUrl = cfg.songStreamUrl,
            beatDropSec = cfg.beatDropSec,
            songId = cfg.songId,
            songTitle = cfg.songTitle,
            songArtist = cfg.songArtist
        )
        val partyStartUptimeMs = System.currentTimeMillis()
        var showActive = true
        var memoryCommitted = false
        var fireworksTappedCount = 0
        var lanternsReleasedCount = 0
        var balloonsPoppedCount = 0
        var slicesCutFinal = 0
        var bitesSharedFinal = 0

        var activeStageIdx = 0
        var activeCountdownAnim: ValueAnimator? = null
        var activeFireworksNextTask: Runnable? = null
        var activeFireworksView: BirthdayFireworksCanvasView? = null
        var activeLanternView: BirthdaySkyLanternsView? = null
        var activeBalloonView: BirthdayBalloonPopPartyView? = null
        var activeCakeView: BirthdayCoopCakeView? = null
        var activeFinaleView: BirthdayFinaleConfettiView? = null

        var coopStatusPill: TextView? = null
        var coopBannerTv: TextView? = null
        var lanternCoopTv: TextView? = null
        var balloonCountTv: TextView? = null
        var balloonCoopTv: TextView? = null

        fun applyChatBlur(radiusPx: Float) {
            if (blurTargetView == null) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try {
                    if (radiusPx <= 0.5f) {
                        blurTargetView.setRenderEffect(null)
                    } else {
                        val r = radiusPx.coerceIn(1f, 36f)
                        blurTargetView.setRenderEffect(RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP))
                    }
                } catch (_: Throwable) {}
            }
        }

        val stageTitles = arrayOf(
            "Act 1 • Countdown",
            "Act 2 • Sky Fireworks",
            "Act 3 • Wish Card",
            "Act 4 • Wish Lanterns",
            "Act 5 • Balloon Pop",
            "Act 6 • Mega Cake Cut",
            "Act 7 • Party Finale"
        )

        // Ultra-Clean 7-Segment Stories Top Bar + Live 05:00 Party Clock + Mute/Close
        val topContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(36), dp(12), dp(6))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)
        }
        val progressRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3)).apply { bottomMargin = dp(8) }
        }
        val progressSegViews = Array(totalStages) { idx ->
            View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(3), 1f).apply {
                    if (idx < totalStages - 1) marginEnd = dp(4)
                }
                background = GradientDrawable().apply {
                    cornerRadius = dp(2).toFloat()
                    setColor(Color.argb(68, 255, 255, 255))
                }
            }
        }
        for (sv in progressSegViews) progressRow.addView(sv)
        topContainer.addView(progressRow)

        val miniControlsRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val tvSubtleTag = TextView(activity).apply {
            text = "Act 1 • Countdown  •  00:00 / 05:00"
            setTextColor(Color.argb(215, 241, 245, 249))
            textSize = 10.6f; setTypeface(null, Typeface.BOLD)
            setPadding(dp(4), 0, 0, 0)
        }
        val btnMute = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(8) }
            setPadding(dp(7), dp(7), dp(7), dp(7))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(115, 10, 14, 24))
            }
            setImageDrawable(FzGlyph("volume", Color.WHITE))
            setOnClickListener {
                val next = !audioCtrl.isMuted()
                audioCtrl.setMuted(next)
                sfxEngine.setMuted(next)
                setImageDrawable(FzGlyph(if (next) "volume_off" else "volume", if (next) Color.parseColor("#94A3B8") else Color.WHITE))
            }
        }
        val btnCloseX = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
            setPadding(dp(7), dp(7), dp(7), dp(7))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(115, 10, 14, 24))
            }
            setImageDrawable(FzGlyph("close", Color.WHITE))
        }
        miniControlsRow.addView(tvSubtleTag)
        miniControlsRow.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        miniControlsRow.addView(btnMute)
        miniControlsRow.addView(btnCloseX)
        topContainer.addView(miniControlsRow)

        fun formatElapsedClock(): String {
            val sec = ((System.currentTimeMillis() - partyStartUptimeMs) / 1000L).coerceAtLeast(0L)
            return String.format(Locale.ENGLISH, "%02d:%02d", sec / 60L, sec % 60L)
        }

        fun syncStoryProgressBars(stageIdx: Int) {
            for (i in 0 until totalStages) {
                val col = when {
                    i < stageIdx -> Color.argb(235, 253, 224, 71)
                    i == stageIdx -> Color.WHITE
                    else -> Color.argb(60, 255, 255, 255)
                }
                (progressSegViews[i].background as? GradientDrawable)?.setColor(col)
            }
            val title = stageTitles[stageIdx.coerceIn(0, totalStages - 1)]
            val prefix = if (payload.isPreview) "Preview • " else ""
            tvSubtleTag.text = "$prefix$title  •  ${formatElapsedClock()} / 05:00"
        }

        val partyClockTicker = object : Runnable {
            override fun run() {
                if (!showActive) return
                syncStoryProgressBars(activeStageIdx)
                mainHandler.postDelayed(this, 1000L)
            }
        }
        mainHandler.postDelayed(partyClockTicker, 1000L)

        // Live Co-op Sync Listener for ALL 7 Party Acts!
        val coopListener: (CoopSyncEvent) -> Unit = { ev ->
            if (showActive && ev.sessionId == payload.sessionId) {
                when (ev.action) {
                    "SKY_BURST" -> {
                        val xn = (ev.index / 1000) / 100f
                        val yn = (ev.index % 1000) / 100f
                        fireworksTappedCount++
                        activeFireworksView?.launchInteractiveBurstAt(xn, yn)
                    }
                    "LANTERN" -> {
                        lanternsReleasedCount++
                        activeLanternView?.spawnWishLantern(ev.extraText.ifBlank { "Birthday Wish ✨" })
                        sfxEngine.playLanternRelease()
                        lanternCoopTv?.let { tv ->
                            tv.text = "${ev.actorName} released a wish lantern: \"${ev.extraText.take(22)}\" 🏮"
                            tv.visibility = View.VISIBLE
                        }
                    }
                    "BALLOON" -> {
                        activeBalloonView?.popBalloonAt(ev.index, fromRemote = true)
                        sfxEngine.playBalloonPop()
                        balloonsPoppedCount = activeBalloonView?.popCount() ?: (balloonsPoppedCount + 1)
                        balloonCountTv?.text = "$balloonsPoppedCount / 12 Surprise Balloons Popped!"
                        balloonCoopTv?.let { tv ->
                            tv.text = "${ev.actorName} popped a surprise balloon! 🎈✨"
                            tv.visibility = View.VISIBLE
                        }
                    }
                    "SPARKLER" -> {
                        activeCakeView?.igniteSparklers(fromRemote = true)
                        sfxEngine.playSparklerBurst()
                        coopBannerTv?.let { tv ->
                            tv.text = "${ev.actorName} lit the Golden Cake Sparklers! ✨"
                            tv.visibility = View.VISIBLE
                        }
                    }
                    "CANDLE" -> {
                        activeCakeView?.extinguishCandleExternal(ev.index)
                        sfxEngine.playCandleBlow()
                        coopBannerTv?.let { tv ->
                            tv.text = "${ev.actorName} blew out candle #${ev.index + 1} 🕯️"
                            tv.visibility = View.VISIBLE
                        }
                    }
                    "SLICE" -> {
                        activeCakeView?.applyRemoteSlice(ev.index)
                        sfxEngine.playCakeSlice()
                        slicesCutFinal = activeCakeView?.slicesCutCount ?: slicesCutFinal
                        coopStatusPill?.text = "Cut Together • $slicesCutFinal/8 Slices"
                        coopBannerTv?.let { tv ->
                            tv.text = "${ev.actorName} sliced piece #${ev.index + 1} 🎂"
                            tv.visibility = View.VISIBLE
                        }
                    }
                    "FEED_BITE" -> {
                        bitesSharedFinal++
                        activeCakeView?.triggerFeedBiteAnim("${ev.actorName} fed you a sweet bite! 🍰💖")
                        sfxEngine.playSweetBiteChime()
                        coopBannerTv?.let { tv ->
                            tv.text = "${ev.actorName} fed you a bite of Slice #${ev.index + 1}! 🍰💖"
                            tv.visibility = View.VISIBLE
                        }
                    }
                    "TOAST_POP" -> {
                        activeCakeView?.firePartyPopperToast()
                        activeFinaleView?.fireCannonBlast()
                        sfxEngine.playPartyPopper()
                        coopBannerTv?.let { tv ->
                            tv.text = "${ev.actorName} popped the Golden Party Cannon! 🎉"
                            tv.visibility = View.VISIBLE
                        }
                    }
                    "SHARE_SLICE" -> {
                        bitesSharedFinal++
                        coopBannerTv?.let { tv ->
                            tv.text = "${ev.actorName} shared slice #${ev.index + 1} in chat! 🍰"
                            tv.visibility = View.VISIBLE
                        }
                    }
                }
            }
        }
        activeCoopListeners.add(coopListener)

        fun stopStageTimers() {
            activeCountdownAnim?.cancel()
            activeCountdownAnim = null
            activeFireworksNextTask?.let { mainHandler.removeCallbacks(it) }
            activeFireworksNextTask = null
            activeFireworksView?.stopShow()
            activeFireworksView = null
            activeLanternView = null
            activeBalloonView = null
            activeCakeView = null
            activeFinaleView = null
        }

        fun finishAndDismiss(commitMemory: Boolean) {
            if (!showActive) return
            showActive = false
            mainHandler.removeCallbacks(partyClockTicker)
            stopStageTimers()
            activeCoopListeners.remove(coopListener)
            audioCtrl.release()
            sfxEngine.release()
            applyChatBlur(0f)
            if (commitMemory && !memoryCommitted) {
                memoryCommitted = true
                commitAnnualMemoryCard(activity, friend, payload, slicesCutFinal, bitesSharedFinal, lanternsReleasedCount, balloonsPoppedCount)
            }
            root.animate().alpha(0f).setDuration(240L).withEndAction {
                try { showDlg.dismiss() } catch (_: Throwable) {}
            }.start()
        }
        btnCloseX.setOnClickListener { finishAndDismiss(commitMemory = (activeStageIdx >= 5)) }

        lateinit var goToStage: (Int) -> Unit

        // ---- ACT 7: GRAND 5-MINUTE PARTY FINALE & KEEPSAKE CERTIFICATE ----
        fun enterFinaleStage() {
            if (!showActive) return
            stopStageTimers()
            activeStageIdx = 6
            syncStoryProgressBars(6)
            stageHost.removeAllViews()

            val wrap = FrameLayout(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                alpha = 0f
            }
            val confettiBg = BirthdayFinaleConfettiView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            }
            activeFinaleView = confettiBg
            wrap.addView(confettiBg)

            val content = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(22), dp(92), dp(22), dp(28))
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            }

            val certCard = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#E81D182C"), Color.parseColor("#EE0E101D"))
                ).apply {
                    cornerRadius = dp(24).toFloat()
                    setStroke((1.6f * d).toInt(), Color.parseColor("#F5D67B"))
                }
                setPadding(dp(20), dp(22), dp(20), dp(20))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(18)
                }
            }

            certCard.addView(TextView(activity).apply {
                text = "✦  OFFICIAL PARTY KEEPSAKE  •  ${payload.year}  ✦"
                setTextColor(Color.parseColor("#F5D67B")); textSize = 10.4f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.18f
                gravity = Gravity.CENTER
            })
            certCard.addView(TextView(activity).apply {
                text = "Happy Birthday,\n${cfg.partnerName}!"
                setTextColor(Color.WHITE); textSize = 26f; typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
                gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(6))
            })
            certCard.addView(TextView(activity).apply {
                text = "Celebrated together on ${formatBirthdayDate(cfg.day, cfg.month)}, ${payload.year}"
                setTextColor(Color.parseColor("#CBD5E1")); textSize = 12f; gravity = Gravity.CENTER
                setPadding(0, 0, 0, dp(14))
            })

            fun addStatRow(label: String, value: String) {
                val r = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.argb(46, 255, 255, 255)) }
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
                }
                r.addView(TextView(activity).apply {
                    text = label; setTextColor(Color.parseColor("#E2E8F0")); textSize = 12.2f
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                r.addView(TextView(activity).apply {
                    text = value; setTextColor(Color.parseColor("#FEF08A")); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
                })
                certCard.addView(r)
            }
            addStatRow("Party Duration", formatElapsedClock())
            addStatRow("Sky Fireworks Fired", "${14 + fireworksTappedCount} Shells")
            addStatRow("Wish Lanterns Released", "${lanternsReleasedCount.coerceAtLeast(1)} Glowing")
            addStatRow("Surprise Balloons Popped", "$balloonsPoppedCount / 12")
            addStatRow("Mega Cake Cut & Bites", "$slicesCutFinal/8 Slices • $bitesSharedFinal Bites")

            content.addView(certCard)

            val btnRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val btnCannon = TextView(activity).apply {
                text = "🎉 Confetti"
                setTextColor(Color.parseColor("#FEF08A")); textSize = 12.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor("#26F5D67B"))
                    setStroke(dp(1), Color.parseColor("#88F5D67B"))
                }
                setPadding(dp(16), dp(13), dp(16), dp(13))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(10) }
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    confettiBg.fireCannonBlast()
                    sfxEngine.playPartyPopper()
                    broadcastCoopAction(activity, friend.uid, payload.sessionId, "TOAST_POP", 1, payload.isPreview)
                }
            }
            val btnFinish = TextView(activity).apply {
                text = if (payload.isPreview) "End Party Preview ✨" else "Save Birthday Memory ✨"
                setTextColor(Color.parseColor("#0B0F1A")); textSize = 13.4f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"))
                ).apply { cornerRadius = dp(16).toFloat() }
                setPadding(dp(18), dp(13), dp(18), dp(13))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { finishAndDismiss(commitMemory = true) }
            }
            btnRow.addView(btnCannon); btnRow.addView(btnFinish)
            content.addView(btnRow)

            wrap.addView(content)
            stageHost.addView(wrap)
            confettiBg.post { confettiBg.fireCannonBlast(); sfxEngine.playPartyPopper() }
            wrap.animate().alpha(1f).setDuration(380L).start()
        }

        // ---- ACT 6: MEGA TWO-TIER 3D CAKE CUTTING CEREMONY ----
        fun enterCakeStage() {
            if (!showActive) return
            stopStageTimers()
            activeStageIdx = 5
            syncStoryProgressBars(5)
            stageHost.removeAllViews()

            val cakeWrap = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setBackgroundColor(Color.parseColor("#04050B"))
                setPadding(dp(14), dp(82), dp(14), dp(20))
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                alpha = 0f
            }

            cakeWrap.addView(TextView(activity).apply {
                text = "GRAND CAKE CEREMONY  •  ${cfg.partnerName.uppercase(Locale.ENGLISH)}"
                setTextColor(Color.parseColor("#F5D67B")); textSize = 11.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.16f
                gravity = Gravity.CENTER
            })

            val pill = TextView(activity).apply {
                text = "Step 1: Light Sparklers & Blow 7 Candles"
                setTextColor(Color.WHITE); textSize = 15.2f; typeface = Typeface.create("serif", Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(0, dp(3), 0, dp(3))
            }
            coopStatusPill = pill
            cakeWrap.addView(pill)

            val banner = TextView(activity).apply {
                text = ""
                setTextColor(Color.parseColor("#7DD3FC")); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                visibility = View.INVISIBLE
                setPadding(dp(12), dp(2), dp(12), dp(2))
            }
            coopBannerTv = banner
            cakeWrap.addView(banner)

            lateinit var btnPrimaryCake: TextView
            lateinit var btnSecondaryCake: TextView
            lateinit var btnPopperCake: TextView
            var lastTappedSlice = 0

            val cakeView = BirthdayCoopCakeView(
                ctx = activity,
                partnerName = cfg.partnerName,
                onSparklersLit = {
                    sfxEngine.playSparklerBurst()
                    broadcastCoopAction(activity, friend.uid, payload.sessionId, "SPARKLER", 1, payload.isPreview)
                    banner.text = "Twin Golden Fountain Sparklers Ignited! ✨"
                    banner.visibility = View.VISIBLE
                    btnSecondaryCake.text = "Blow 7 Candles"
                },
                onCandleBlown = { idx ->
                    sfxEngine.playCandleBlow()
                    broadcastCoopAction(activity, friend.uid, payload.sessionId, "CANDLE", idx, payload.isPreview)
                    if (activeCakeView?.allCandlesOut() == true) {
                        pill.text = "Step 2: Slice Our 8-Piece Cake (0/8)"
                        btnPrimaryCake.text = "Slice Piece #1 🔪"
                        btnSecondaryCake.text = "🎉 Popper"
                    }
                },
                onSliceCut = { sliceIdx ->
                    sfxEngine.playCakeSlice()
                    slicesCutFinal = activeCakeView?.slicesCutCount ?: (sliceIdx + 1)
                    lastTappedSlice = sliceIdx
                    broadcastCoopAction(activity, friend.uid, payload.sessionId, "SLICE", sliceIdx, payload.isPreview)
                    pill.text = "Cut Together • $slicesCutFinal/8 Slices"
                    btnSecondaryCake.text = "🍰 Feed Bite #${sliceIdx + 1}"
                    btnPopperCake.visibility = View.VISIBLE
                    if (slicesCutFinal >= 8) {
                        btnPrimaryCake.text = "Grand Finale →"
                    } else {
                        btnPrimaryCake.text = "Slice Piece #${slicesCutFinal + 1} 🔪"
                    }
                },
                onSliceTapped = { sliceIdx ->
                    lastTappedSlice = sliceIdx
                    btnSecondaryCake.text = "🍰 Feed Bite #${sliceIdx + 1}"
                    banner.text = "Lifted Slice #${sliceIdx + 1} onto Gold Plate — Feed a Bite!"
                    banner.visibility = View.VISIBLE
                }
            ).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            activeCakeView = cakeView
            cakeWrap.addView(cakeView)

            val btnRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(6)
                }
            }

            btnSecondaryCake = TextView(activity).apply {
                text = "✨ Sparklers"
                setTextColor(Color.parseColor("#FDE68A")); textSize = 12.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor("#24F5D67B"))
                    setStroke(dp(1), Color.parseColor("#88F5D67B"))
                }
                setPadding(dp(13), dp(11), dp(13), dp(11))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(7) }
                setOnClickListener {
                    val cv = activeCakeView ?: return@setOnClickListener
                    when {
                        !cv.sparklersActive -> cv.igniteSparklers(fromRemote = false)
                        !cv.allCandlesOut() -> cv.extinguishAllCandlesLocal()
                        cv.slicesCutCount > 0 -> {
                            bitesSharedFinal++
                            sfxEngine.playSweetBiteChime()
                            cv.triggerFeedBiteAnim("Fed Slice #${lastTappedSlice + 1} to ${cfg.partnerName}! 🍰💖")
                            broadcastCoopAction(activity, friend.uid, payload.sessionId, "FEED_BITE", lastTappedSlice, payload.isPreview)
                            if (!payload.isPreview) {
                                NovaChatEngine.sendDirectMessageToFriend(
                                    ctx = activity,
                                    friend = friend,
                                    text = "Fed you a sweet bite of Birthday Cake Slice #${lastTappedSlice + 1}! 🍰✨"
                                )
                            }
                            banner.text = "Fed a sweet bite of Slice #${lastTappedSlice + 1} to ${cfg.partnerName}! 🍰💖"
                            banner.visibility = View.VISIBLE
                        }
                        else -> {
                            cv.firePartyPopperToast()
                            sfxEngine.playPartyPopper()
                            broadcastCoopAction(activity, friend.uid, payload.sessionId, "TOAST_POP", 1, payload.isPreview)
                        }
                    }
                }
            }

            btnPopperCake = TextView(activity).apply {
                text = "🎉"
                setTextColor(Color.WHITE); textSize = 14f; gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor("#28EC4899"))
                    setStroke(dp(1), Color.parseColor("#88F472B6"))
                }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                visibility = View.GONE
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(7) }
                setOnClickListener {
                    activeCakeView?.firePartyPopperToast()
                    sfxEngine.playPartyPopper()
                    broadcastCoopAction(activity, friend.uid, payload.sessionId, "TOAST_POP", 1, payload.isPreview)
                    banner.text = "Golden Party Popper Fired! 🎉✨"
                    banner.visibility = View.VISIBLE
                }
            }

            btnPrimaryCake = TextView(activity).apply {
                text = "Blow 7 Candles 🕯️"
                setTextColor(Color.parseColor("#0B0F1A")); textSize = 13.0f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#FEF08A"), Color.parseColor("#D4AF37"))
                ).apply { cornerRadius = dp(16).toFloat() }
                setPadding(dp(16), dp(11), dp(16), dp(11))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    val cv = activeCakeView ?: return@setOnClickListener
                    when {
                        !cv.allCandlesOut() -> cv.extinguishAllCandlesLocal()
                        cv.slicesCutCount < cv.sliceTotal -> cv.cutNextSliceLocal()
                        else -> goToStage(6)
                    }
                }
            }
            btnRow.addView(btnSecondaryCake)
            btnRow.addView(btnPopperCake)
            btnRow.addView(btnPrimaryCake)
            cakeWrap.addView(btnRow)

            stageHost.addView(cakeWrap)
            cakeWrap.animate().alpha(1f).setDuration(360L).start()
        }

        // ---- ACT 5: BALLOON POP SURPRISE PARTY ----
        fun enterBalloonStage() {
            if (!showActive) return
            stopStageTimers()
            activeStageIdx = 4
            syncStoryProgressBars(4)
            stageHost.removeAllViews()

            val wrap = FrameLayout(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                alpha = 0f
            }

            lateinit var tvCount: TextView
            lateinit var tvCoop: TextView
            val balloonView = BirthdayBalloonPopPartyView(activity) { idx, blessing ->
                sfxEngine.playBalloonPop()
                balloonsPoppedCount = activeBalloonView?.popCount() ?: (balloonsPoppedCount + 1)
                tvCount.text = "$balloonsPoppedCount / 12 Surprise Balloons Popped!"
                tvCoop.text = "Unlocked: $blessing"
                tvCoop.visibility = View.VISIBLE
                broadcastCoopAction(activity, friend.uid, payload.sessionId, "BALLOON", idx, payload.isPreview, blessing)
            }.apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            }
            activeBalloonView = balloonView
            wrap.addView(balloonView)

            val topInfo = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(20), dp(84), dp(20), 0)
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)
            }
            topInfo.addView(TextView(activity).apply {
                text = "POP THE SURPRISE BALLOONS 🎈"
                setTextColor(Color.parseColor("#F5D67B")); textSize = 11.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.16f
            })
            tvCount = TextView(activity).apply {
                text = "Tap any balloon to unlock hidden blessings! (0/12)"
                setTextColor(Color.WHITE); textSize = 13.4f; typeface = Typeface.create("serif", Typeface.BOLD)
                gravity = Gravity.CENTER; setPadding(0, dp(3), 0, dp(2))
            }
            tvCoop = TextView(activity).apply {
                text = ""
                setTextColor(Color.parseColor("#F9A8D4")); textSize = 11.6f; setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER; visibility = View.INVISIBLE
            }
            balloonCountTv = tvCount; balloonCoopTv = tvCoop
            topInfo.addView(tvCount); topInfo.addView(tvCoop)
            wrap.addView(topInfo)

            val bottomBar = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                setPadding(dp(16), dp(8), dp(16), dp(22))
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
            }
            val btnPopOne = TextView(activity).apply {
                text = "Pop Random 🎈"
                setTextColor(Color.parseColor("#F9A8D4")); textSize = 12.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor("#2A18122E"))
                    setStroke(dp(1), Color.parseColor("#88F472B6"))
                }
                setPadding(dp(16), dp(12), dp(16), dp(12))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(10) }
                setOnClickListener { balloonView.popRandomRemainingLocal() }
            }
            val btnNextCake = TextView(activity).apply {
                text = "Bring Out Mega Cake →"
                setTextColor(Color.parseColor("#0B0F1A")); textSize = 13.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"))
                ).apply { cornerRadius = dp(16).toFloat() }
                setPadding(dp(18), dp(12), dp(18), dp(12))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { goToStage(5) }
            }
            bottomBar.addView(btnPopOne); bottomBar.addView(btnNextCake)
            wrap.addView(bottomBar)

            stageHost.addView(wrap)
            wrap.animate().alpha(1f).setDuration(360L).start()
        }

        // ---- ACT 4: FLOATING GLOWING SKY WISH LANTERNS ----
        fun enterLanternStage() {
            if (!showActive) return
            stopStageTimers()
            activeStageIdx = 3
            syncStoryProgressBars(3)
            stageHost.removeAllViews()

            val wrap = FrameLayout(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                alpha = 0f
            }

            val quickWishes = arrayOf("Always Smile ✨", "Big Dreams 🌟", "Pure Happiness 💛", "Forever Best 💖")
            var selectedWish = quickWishes[0]

            lateinit var tvLiveLantern: TextView
            lateinit var lanternView: BirthdaySkyLanternsView

            fun releaseWishNow(wishTxt: String) {
                val clean = wishTxt.trim().ifBlank { "Happy Birthday ✨" }
                lanternsReleasedCount++
                sfxEngine.playLanternRelease()
                lanternView.spawnWishLantern(clean)
                tvLiveLantern.text = "Released Wish #$lanternsReleasedCount: \"$clean\" 🏮"
                tvLiveLantern.visibility = View.VISIBLE
                broadcastCoopAction(activity, friend.uid, payload.sessionId, "LANTERN", lanternsReleasedCount, payload.isPreview, clean)
            }

            lanternView = BirthdaySkyLanternsView(activity) {
                releaseWishNow(selectedWish)
            }.apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            }
            activeLanternView = lanternView
            wrap.addView(lanternView)

            val topInfo = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(20), dp(84), dp(20), 0)
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)
            }
            topInfo.addView(TextView(activity).apply {
                text = "FLOATING WISH LANTERNS 🏮"
                setTextColor(Color.parseColor("#F5D67B")); textSize = 11.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.16f
            })
            topInfo.addView(TextView(activity).apply {
                text = "Pick a wish & swipe up (or tap Release) to float lanterns together"
                setTextColor(Color.WHITE); textSize = 12.6f; gravity = Gravity.CENTER; setPadding(0, dp(3), 0, dp(3))
            })
            tvLiveLantern = TextView(activity).apply {
                text = ""
                setTextColor(Color.parseColor("#FDE68A")); textSize = 11.6f; setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER; visibility = View.INVISIBLE
            }
            lanternCoopTv = tvLiveLantern
            topInfo.addView(tvLiveLantern)
            wrap.addView(topInfo)

            val bottomPanel = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(10), dp(14), dp(20))
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
            }
            val chipsRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            val chipViews = ArrayList<TextView>()
            fun styleChips() {
                for (i in quickWishes.indices) {
                    val active = quickWishes[i] == selectedWish
                    chipViews[i].setTextColor(if (active) Color.parseColor("#0B0F1A") else Color.parseColor("#FDE68A"))
                    chipViews[i].background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(if (active) Color.parseColor("#F5D67B") else Color.argb(145, 16, 20, 36))
                        setStroke(dp(1), Color.parseColor("#77F5D67B"))
                    }
                }
            }
            for (qw in quickWishes) {
                val cv = TextView(activity).apply {
                    text = qw; textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                    setPadding(dp(11), dp(7), dp(11), dp(7))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(7) }
                    setOnClickListener {
                        selectedWish = qw
                        styleChips()
                    }
                }
                chipViews.add(cv); chipsRow.addView(cv)
            }
            styleChips()
            bottomPanel.addView(HorizontalScrollView(activity).apply {
                isHorizontalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
                addView(chipsRow)
            })

            val btnRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            val btnRelease = TextView(activity).apply {
                text = "Release Lantern 🏮"
                setTextColor(Color.parseColor("#0B0F1A")); textSize = 13f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#FEF08A"), Color.parseColor("#F97316"))
                ).apply { cornerRadius = dp(16).toFloat() }
                setPadding(dp(16), dp(12), dp(16), dp(12))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    releaseWishNow(selectedWish)
                }
            }
            val btnNextBalloons = TextView(activity).apply {
                text = "Balloon Party →"
                setTextColor(Color.WHITE); textSize = 12.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.argb(165, 22, 28, 48))
                    setStroke(dp(1), Color.parseColor("#66FFFFFF"))
                }
                setPadding(dp(15), dp(12), dp(15), dp(12))
                setOnClickListener { goToStage(4) }
            }
            btnRow.addView(btnRelease); btnRow.addView(btnNextBalloons)
            bottomPanel.addView(btnRow)
            wrap.addView(bottomPanel)

            stageHost.addView(wrap)
            wrap.animate().alpha(1f).setDuration(380L).start()
        }

        // ---- ACT 3: REAL PHYSICAL 3D FOLDED PAPER WISH CARD STAGE ----
        fun enterGiftCardStage() {
            if (!showActive) return
            stopStageTimers()
            activeStageIdx = 2
            syncStoryProgressBars(2)
            stageHost.removeAllViews()

            val wrap = buildLuxuryGiftCardStage(
                activity = activity,
                cfg = cfg,
                year = payload.year,
                primaryCtaLabel = "Release Wish Lanterns →",
                onPrimaryCta = { goToStage(3) },
                startUnsealed = false,
                sfx = sfxEngine
            )
            stageHost.addView(wrap)
        }

        // ---- ACT 2: GRAND 4-CHAPTER 45-SECOND INTERACTIVE FIREWORKS + MULTI-MESSAGE SKY WRITING ----
        fun enterFireworksStage() {
            if (!showActive) return
            stopStageTimers()
            activeStageIdx = 1
            syncStoryProgressBars(1)
            stageHost.removeAllViews()
            applyChatBlur(0f)

            val wrap = FrameLayout(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                alpha = 0f
            }

            lateinit var tvChapterBadge: TextView
            val fwView = BirthdayFireworksCanvasView(
                ctx = activity,
                line1 = cfg.skyLine1.ifBlank { "HAPPY BIRTHDAY" },
                line2 = cfg.skyLine2.ifBlank { cfg.partnerName },
                extraWish = cfg.skyLine3.ifBlank { "STAY BLESSED" },
                partyYear = payload.year,
                onChapterChanged = { _, lbl ->
                    mainHandler.post { if (showActive && activeStageIdx == 1) tvChapterBadge.text = "$lbl  •  Tap sky for extra rockets!" }
                },
                onUserSkyTap = { xn, yn ->
                    fireworksTappedCount++
                    val packed = ((xn * 100f).toInt().coerceIn(8, 92) * 1000) + (yn * 100f).toInt().coerceIn(10, 76)
                    broadcastCoopAction(activity, friend.uid, payload.sessionId, "SKY_BURST", packed, payload.isPreview)
                },
                sfx = sfxEngine
            ).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            }
            activeFireworksView = fwView
            wrap.addView(fwView)

            val bottomHud = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(8), dp(16), dp(22))
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
            }
            tvChapterBadge = TextView(activity).apply {
                text = "1/4  •  Tap sky to fire extra rockets!"
                setTextColor(Color.parseColor("#FEF08A")); textSize = 11.2f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.argb(128, 8, 12, 26))
                    setStroke(dp(1), Color.argb(72, 253, 224, 71))
                }
                setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }
            val btnOpenCard = TextView(activity).apply {
                text = "Open Wish Card →"
                setTextColor(Color.parseColor("#0B0F1A")); textSize = 12.2f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"))
                ).apply { cornerRadius = dp(14).toFloat() }
                setPadding(dp(14), dp(9), dp(14), dp(9))
                setOnClickListener { goToStage(2) }
            }
            bottomHud.addView(tvChapterBadge); bottomHud.addView(btnOpenCard)
            wrap.addView(bottomHud)

            stageHost.addView(wrap)
            fwView.startShow()
            wrap.animate().alpha(1f).setDuration(260L).start()

            // Auto-advance after full 45-second 4-Chapter Fireworks Sky Show!
            val nextRunnable = Runnable {
                if (!showActive || activeStageIdx != 1) return@Runnable
                goToStage(2)
            }
            activeFireworksNextTask = nextRunnable
            mainHandler.postDelayed(nextRunnable, 45_500L)
        }

        // ---- ACT 1: COSMIC HOROLOGY 10s COUNTDOWN ----
        fun enterCountdownStage() {
            if (!showActive) return
            stopStageTimers()
            activeStageIdx = 0
            syncStoryProgressBars(0)
            stageHost.removeAllViews()

            val countdownView = BirthdayOrbitalCountdownView(activity, cfg.partnerName, cfg.songTitle).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            }
            stageHost.addView(countdownView)

            var lastSec = 11
            var secPop = 1f
            val anim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 10_000L
                interpolator = android.view.animation.LinearInterpolator()
                addUpdateListener { a ->
                    if (!showActive || activeStageIdx != 0) return@addUpdateListener
                    val p = a.animatedValue as Float
                    val sec = (10 - (p * 10f).toInt()).coerceIn(1, 10)
                    if (sec != lastSec) {
                        lastSec = sec
                        secPop = 1f
                        try { countdownView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) } catch (_: Throwable) {}
                        sfxEngine.playHorologyTick(finalThree = (sec <= 3))
                        val stepBlur = 2.5f + ((10 - sec) * 3.5f)
                        applyChatBlur(stepBlur)
                    } else {
                        secPop *= 0.88f
                    }
                    countdownView.updateProgress(p, sec, secPop)
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (showActive && activeStageIdx == 0) {
                            goToStage(1)
                        }
                    }
                })
            }
            activeCountdownAnim = anim
            countdownView.post { if (showActive && activeStageIdx == 0) anim.start() }
        }

        goToStage = { targetIdx ->
            audioCtrl.setStageMixProfile(targetIdx.coerceIn(0, 6))
            when {
                targetIdx <= 0 -> enterCountdownStage()
                targetIdx == 1 -> enterFireworksStage()
                targetIdx == 2 -> enterGiftCardStage()
                targetIdx == 3 -> enterLanternStage()
                targetIdx == 4 -> enterBalloonStage()
                targetIdx == 5 -> enterCakeStage()
                targetIdx == 6 -> enterFinaleStage()
                else -> finishAndDismiss(commitMemory = true)
            }
        }

        // Clean narrow side-screen tap zones (36dp edges so all interactive sky/lanterns/balloons/card/cake stay unobstructed!)
        val leftTapZone = View(activity).apply {
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(dp(36), FrameLayout.LayoutParams.MATCH_PARENT, Gravity.START).apply {
                topMargin = dp(86); bottomMargin = dp(104)
            }
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                if (activeStageIdx > 0) goToStage(activeStageIdx - 1) else goToStage(0)
            }
        }
        val rightTapZone = View(activity).apply {
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(dp(36), FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END).apply {
                topMargin = dp(86); bottomMargin = dp(104)
            }
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                goToStage(activeStageIdx + 1)
            }
        }

        root.addView(leftTapZone)
        root.addView(rightTapZone)
        root.addView(topContainer)

        showDlg.setContentView(root)
        showDlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.parseColor("#04060E")))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            statusBarColor = Color.parseColor("#04060E")
            navigationBarColor = Color.parseColor("#04060E")
        }
        showDlg.setOnDismissListener {
            showActive = false
            mainHandler.removeCallbacks(partyClockTicker)
            stopStageTimers()
            activeCoopListeners.remove(coopListener)
            audioCtrl.release()
            sfxEngine.release()
            applyChatBlur(0f)
        }
        showDlg.show()
        audioCtrl.start()
        goToStage(0)
    }

    // ================= REAL PHYSICAL 3D FOLDING PAPER WISH CARD BUILDER (SHOW + MEMORY VIEWER) =================

    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    private fun buildLuxuryGiftCardStage(
        activity: Activity,
        cfg: BirthdaySurpriseConfig,
        year: Int,
        primaryCtaLabel: String,
        onPrimaryCta: () -> Unit,
        startUnsealed: Boolean = false,
        sfx: BirthdayProFoleySfxEngine? = null
    ): FrameLayout {
        val d = activity.resources.displayMetrics.density
        val screenW = activity.resources.displayMetrics.widthPixels
        fun dp(v: Int) = (v * d).toInt()

        val themeColors = when (cfg.cardTheme) {
            "ROSE_VELVET" -> intArrayOf(
                Color.parseColor("#F9A8D4"), Color.parseColor("#DB2777"),
                Color.parseColor("#3B1022"), Color.parseColor("#7D425A"), Color.parseColor("#B84A76")
            )
            "MIDNIGHT_SAPPHIRE" -> intArrayOf(
                Color.parseColor("#93C5FD"), Color.parseColor("#2563EB"),
                Color.parseColor("#0F1D3A"), Color.parseColor("#475569"), Color.parseColor("#3B6EB0")
            )
            else -> intArrayOf(
                Color.parseColor("#FDE68A"), Color.parseColor("#D4AF37"),
                Color.parseColor("#2B1E12"), Color.parseColor("#6B5540"), Color.parseColor("#A67C23")
            )
        }
        val accentCol = themeColors[0]
        val rimCol = themeColors[1]
        val inkPri = themeColors[2]
        val inkSub = themeColors[3]
        val foilInk = themeColors[4]

        val outer = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#05060D"))
            alpha = 0f
            clipChildren = false
            clipToPadding = false
        }

        outer.addView(StudioBokehBackdropView(activity, accentCol).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        })

        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            clipChildren = false
            clipToPadding = false
            setPadding(dp(12), dp(80), dp(12), dp(24))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }

        val topCaption = TextView(activity).apply {
            text = if (startUnsealed) "ARCHIVAL BIRTHDAY KEEPSAKE  •  $year" else "A HANDCRAFTED WISH CARD FOR YOU"
            setTextColor(accentCol); textSize = 10.6f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.22f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
        }
        col.addView(topCaption)

        val maxSpreadW = (screenW - dp(24)).coerceIn(dp(290), dp(420))
        val pageW = (maxSpreadW * 0.495f).toInt()
        val pageH = (pageW * 1.66f).toInt().coerceIn(dp(292), dp(378))

        val bookStage = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(pageW * 2, pageH + dp(24)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(12)
            }
            clipChildren = false
            clipToPadding = false
        }

        val tableShadow = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(pageW + dp(18), pageH + dp(14), Gravity.TOP or Gravity.START).apply {
                leftMargin = pageW - dp(6); topMargin = dp(10)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.argb(135, 0, 0, 0))
            }
        }
        val leftShadow = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(pageW + dp(12), pageH + dp(14), Gravity.TOP or Gravity.START).apply {
                leftMargin = -dp(4); topMargin = dp(10)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.argb(115, 0, 0, 0))
            }
            alpha = 0f
        }
        bookStage.addView(leftShadow)
        bookStage.addView(tableShadow)

        val rightPageHolder = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(pageW, pageH, Gravity.TOP or Gravity.START).apply {
                leftMargin = pageW; topMargin = dp(4)
            }
            elevation = dp(4).toFloat()
        }
        val rightPaperBg = PhysicalPaperStationeryBgView(activity, cfg.cardTheme, isLeftPage = false).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        rightPageHolder.addView(rightPaperBg)

        val rightContent = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(20), dp(16), dp(18))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        rightContent.addView(TextView(activity).apply {
            text = "✦"
            setTextColor(foilInk); textSize = 14f; gravity = Gravity.CENTER
        })
        rightContent.addView(TextView(activity).apply {
            text = cfg.cardTitle.ifBlank { "Happy Birthday" }
            setTextColor(inkPri); textSize = 18.2f
            typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(2))
        })
        rightContent.addView(TextView(activity).apply {
            text = "Dearest ${cfg.partnerName},"
            setTextColor(foilInk); textSize = 11.4f
            typeface = Typeface.create("serif", Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(8))
        })
        rightContent.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(1)).apply { bottomMargin = dp(10) }
            setBackgroundColor(Color.argb(135, Color.red(foilInk), Color.green(foilInk), Color.blue(foilInk)))
        })
        val msgScroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        msgScroll.addView(TextView(activity).apply {
            text = cfg.cardMessage
            setTextColor(inkPri); textSize = 12.6f; gravity = Gravity.CENTER
            typeface = Typeface.create("serif", Typeface.NORMAL)
            setLineSpacing(dp(3).toFloat(), 1.16f)
        })
        rightContent.addView(msgScroll)
        rightContent.addView(TextView(activity).apply {
            text = "— ${cfg.cardFrom.ifBlank { "With Love" }}"
            setTextColor(foilInk); textSize = 12.4f
            typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        })
        rightPageHolder.addView(rightContent)
        bookStage.addView(rightPageHolder)

        val swingingLeaf = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(pageW, pageH, Gravity.TOP or Gravity.START).apply {
                leftMargin = pageW; topMargin = dp(4)
            }
            cameraDistance = 14000f * d
            pivotX = 0f
            pivotY = pageH * 0.5f
            elevation = dp(8).toFloat()
        }

        val frontCoverView = PhysicalPaperCoverView(
            ctx = activity,
            cardTheme = cfg.cardTheme,
            titleText = cfg.cardTitle.ifBlank { "Happy Birthday" },
            partnerName = cfg.partnerName,
            year = year,
            dateLabel = formatBirthdayDate(cfg.day, cfg.month)
        ).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }

        val insideLeftHolder = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            scaleX = -1f
            visibility = View.GONE
        }
        insideLeftHolder.addView(PhysicalPaperStationeryBgView(activity, cfg.cardTheme, isLeftPage = true).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        })
        val leftInnerCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(22), dp(18), dp(20))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        leftInnerCol.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { bottomMargin = dp(10) }
            setImageDrawable(FzGlyph("gift", foilInk))
        })
        leftInnerCol.addView(TextView(activity).apply {
            text = "KEEPSAKE\nEDITION"
            setTextColor(foilInk); textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.22f
            gravity = Gravity.CENTER
        })
        leftInnerCol.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(1)).apply { topMargin = dp(10); bottomMargin = dp(10) }
            setBackgroundColor(Color.argb(120, Color.red(foilInk), Color.green(foilInk), Color.blue(foilInk)))
        })
        leftInnerCol.addView(TextView(activity).apply {
            text = formatBirthdayDate(cfg.day, cfg.month)
            setTextColor(inkPri); textSize = 17.5f; typeface = Typeface.create("serif", Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        leftInnerCol.addView(TextView(activity).apply {
            text = year.toString()
            setTextColor(inkSub); textSize = 11.8f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.16f
            gravity = Gravity.CENTER; setPadding(0, dp(2), 0, dp(12))
        })
        if (cfg.songTitle.isNotBlank()) {
            leftInnerCol.addView(TextView(activity).apply {
                text = "♪ ${cfg.songTitle.take(22)}"
                setTextColor(inkSub); textSize = 10.2f; typeface = Typeface.create("serif", Typeface.ITALIC)
                gravity = Gravity.CENTER; maxLines = 2; ellipsize = TextUtils.TruncateAt.END
            })
        }
        leftInnerCol.addView(TextView(activity).apply {
            text = "Saved forever in\nNovaPulse Chat"
            setTextColor(Color.argb(165, Color.red(inkSub), Color.green(inkSub), Color.blue(inkSub)))
            textSize = 9.4f; gravity = Gravity.CENTER; setPadding(0, dp(14), 0, 0)
        })
        insideLeftHolder.addView(leftInnerCol)

        swingingLeaf.addView(frontCoverView)
        swingingLeaf.addView(insideLeftHolder)
        bookStage.addView(swingingLeaf)
        col.addView(bookStage)

        val tvPrompt = TextView(activity).apply {
            text = if (startUnsealed) "Tap card or button to fold closed" else "Tap or swipe the card to unfold it"
            setTextColor(Color.argb(205, 226, 232, 240)); textSize = 11.6f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        col.addView(tvPrompt)

        val actRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = dp(10); rightMargin = dp(10)
            }
        }
        val btnToggleFold = TextView(activity).apply {
            text = if (startUnsealed) "Close Card" else "Open Card"
            setTextColor(accentCol); textSize = 12.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.argb(34, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
                setStroke(dp(1), Color.argb(120, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
            }
            setPadding(dp(16), dp(12), dp(16), dp(12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(10) }
        }
        val btnCta = TextView(activity).apply {
            text = primaryCtaLabel
            setTextColor(Color.parseColor("#0B0F1A")); textSize = 13.4f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(accentCol, rimCol)
            ).apply { cornerRadius = dp(16).toFloat() }
            setPadding(dp(18), dp(12), dp(18), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            alpha = if (startUnsealed) 1f else 0.78f
            setOnClickListener { onPrimaryCta() }
        }
        actRow.addView(btnToggleFold)
        actRow.addView(btnCta)
        col.addView(actRow)

        var openProgress = if (startUnsealed) 1f else 0f
        var isCardOpen = startUnsealed
        var foldAnimator: ValueAnimator? = null

        fun applyFoldState(pRaw: Float) {
            val p = pRaw.coerceIn(0f, 1f)
            openProgress = p
            bookStage.translationX = -(1f - p) * (pageW * 0.5f)
            swingingLeaf.rotationY = -180f * p

            val showInsideLeft = p >= 0.5f
            if (showInsideLeft) {
                if (frontCoverView.visibility != View.GONE) frontCoverView.visibility = View.GONE
                if (insideLeftHolder.visibility != View.VISIBLE) insideLeftHolder.visibility = View.VISIBLE
            } else {
                if (frontCoverView.visibility != View.VISIBLE) frontCoverView.visibility = View.VISIBLE
                if (insideLeftHolder.visibility != View.GONE) insideLeftHolder.visibility = View.GONE
            }

            frontCoverView.setFoldLightFactor(sin((p * PI).coerceIn(0.0, PI)).toFloat())
            rightPaperBg.setCoverShadowStrength((1f - p * 1.12f).coerceIn(0f, 1f))
            val msgReveal = ((p - 0.18f) / 0.55f).coerceIn(0f, 1f)
            rightContent.alpha = 0.25f + 0.75f * msgReveal
            leftShadow.alpha = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)
            swingingLeaf.elevation = dp(4) + sin(p * PI).toFloat() * dp(14)
        }

        fun animateFoldTo(targetOpen: Boolean) {
            isCardOpen = targetOpen
            foldAnimator?.cancel()
            val targetP = if (targetOpen) 1f else 0f
            try { bookStage.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) } catch (_: Throwable) {}
            sfx?.playPaperFold(opening = targetOpen)
            foldAnimator = ValueAnimator.ofFloat(openProgress, targetP).apply {
                duration = 980L
                interpolator = PathInterpolator(0.22f, 0.90f, 0.24f, 1.0f)
                addUpdateListener { a -> applyFoldState(a.animatedValue as Float) }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        btnToggleFold.text = if (isCardOpen) "Close Card" else "Open Card"
                        tvPrompt.text = if (isCardOpen) "Swipe or tap Close Card to fold it shut" else "Tap or swipe the card to unfold it"
                        if (isCardOpen) btnCta.animate().alpha(1f).setDuration(260L).start()
                    }
                })
                start()
            }
        }

        applyFoldState(openProgress)
        if (!startUnsealed) {
            bookStage.scaleX = 0.94f; bookStage.scaleY = 0.94f
            bookStage.animate().scaleX(1f).scaleY(1f).setDuration(480L).setInterpolator(DecelerateInterpolator()).start()
        }

        btnToggleFold.setOnClickListener { animateFoldTo(!isCardOpen) }

        var downX = 0f
        var downY = 0f
        swingingLeaf.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = ev.rawX; downY = ev.rawY; true }
                MotionEvent.ACTION_UP -> {
                    val dx = ev.rawX - downX
                    val dy = ev.rawY - downY
                    when {
                        abs(dx) < dp(16) && abs(dy) < dp(16) -> animateFoldTo(!isCardOpen)
                        dx < -dp(24) && !isCardOpen -> animateFoldTo(true)
                        dx > dp(24) && isCardOpen -> animateFoldTo(false)
                    }
                    true
                }
                else -> true
            }
        }

        outer.addView(col)
        outer.animate().alpha(1f).setDuration(380L).start()
        return outer
    }

    // ================= IN-CHAT ANNUAL BIRTHDAY MEMORY CARD RENDERER (EMBOSSED LUXURY STATIONERY) =================

    @SuppressLint("SetTextI18n")
    internal fun buildBirthdayMemoryCardView(
        activity: Activity,
        msg: DirectChatMessage,
        isLight: Boolean,
        chatTypeface: Typeface
    ): LinearLayout {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val meta = try { JSONObject(msg.mediaFileName) } catch (_: Throwable) { JSONObject() }
        val year = meta.optInt("year", currentYear())
        val partnerName = meta.optString("partnerName", "Special Day")
        val cardTitle = meta.optString("cardTitle", "Happy Birthday")
        val cardMsg = meta.optString("cardMessage", msg.text)
        val cardFrom = meta.optString("cardFrom", "")
        val songTitle = meta.optString("songTitle", "")
        val day = meta.optInt("day", 1)
        val month = meta.optInt("month", 1)
        val cardTheme = meta.optString("cardTheme", "ROYAL_GOLD")
        val sky1 = meta.optString("skyLine1", "HAPPY BIRTHDAY")
        val sky2 = meta.optString("skyLine2", partnerName)
        val sky3 = meta.optString("skyLine3", "STAY BLESSED")
        val slicesCut = meta.optInt("slicesCut", 0)
        val lanterns = meta.optInt("lanternsReleased", 0)
        val balloons = meta.optInt("balloonsPopped", 0)

        val accCol: Int
        val deepCol: Int
        val gradCols: IntArray
        when (cardTheme) {
            "ROSE_VELVET" -> {
                accCol = Color.parseColor("#F9A8D4")
                deepCol = Color.parseColor("#BE185D")
                gradCols = if (isLight) intArrayOf(Color.parseColor("#FFF8FA"), Color.parseColor("#FCE7F3"))
                else intArrayOf(Color.parseColor("#2B101C"), Color.parseColor("#140910"))
            }
            "MIDNIGHT_SAPPHIRE" -> {
                accCol = Color.parseColor("#7DD3FC")
                deepCol = Color.parseColor("#1D4ED8")
                gradCols = if (isLight) intArrayOf(Color.parseColor("#F6FAFF"), Color.parseColor("#E0F2FE"))
                else intArrayOf(Color.parseColor("#0F1D3A"), Color.parseColor("#081022"))
            }
            else -> {
                accCol = Color.parseColor("#F5D67B")
                deepCol = Color.parseColor("#B4882D")
                gradCols = if (isLight) intArrayOf(Color.parseColor("#FCF8EE"), Color.parseColor("#F7EBD2"))
                else intArrayOf(Color.parseColor("#231B10"), Color.parseColor("#110E09"))
            }
        }

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, gradCols).apply {
                cornerRadius = dp(18).toFloat()
                setStroke((1.5f * d).toInt(), accCol)
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                (activity.resources.displayMetrics.widthPixels * 0.74f).toInt().coerceIn(dp(236), dp(312)),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val topRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        topRow.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(7) }
            setImageDrawable(FzGlyph("gift", if (isLight) deepCol else accCol))
        })
        topRow.addView(TextView(activity).apply {
            text = "KEEPSAKE CARD  •  $year"
            setTextColor(if (isLight) deepCol else accCol); textSize = 9.8f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.14f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        topRow.addView(TextView(activity).apply {
            text = formatBirthdayDate(day, month)
            setTextColor(if (isLight) Color.parseColor("#574635") else Color.parseColor("#CBD5E1"))
            textSize = 10f; setTypeface(null, Typeface.BOLD)
        })
        card.addView(topRow)

        card.addView(TextView(activity).apply {
            text = "$cardTitle, $partnerName"
            typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
            setTextColor(if (isLight) Color.parseColor("#1C140C") else Color.WHITE)
            textSize = 16.4f
            setPadding(0, dp(7), 0, dp(4))
        })

        card.addView(TextView(activity).apply {
            text = cardMsg
            typeface = chatTypeface
            setTextColor(if (isLight) Color.parseColor("#44372B") else Color.parseColor("#CBD5E1"))
            textSize = 12.6f; maxLines = 3; ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(dp(2).toFloat(), 1.14f)
        })

        if (slicesCut > 0 || lanterns > 0 || balloons > 0) {
            card.addView(TextView(activity).apply {
                text = "🎂 $slicesCut slices  •  🏮 $lanterns wishes  •  🎈 $balloons popped"
                setTextColor(if (isLight) deepCol else Color.parseColor("#FDE68A"))
                textSize = 10.4f; setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(5), 0, 0)
            })
        } else if (songTitle.isNotBlank()) {
            card.addView(TextView(activity).apply {
                text = "♪ $songTitle"
                setTextColor(if (isLight) deepCol else Color.parseColor("#93C5FD"))
                textSize = 10.8f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(5), 0, 0)
            })
        }

        val btnOpenCard = TextView(activity).apply {
            text = "Unfold Wish Card ›"
            setTextColor(Color.parseColor("#0B0F1A")); textSize = 12.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(accCol, deepCol)
            ).apply { cornerRadius = dp(12).toFloat() }
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
            setOnClickListener {
                val cfg = BirthdaySurpriseConfig(
                    friendUid = "",
                    partnerName = partnerName,
                    day = day,
                    month = month,
                    skyLine1 = sky1,
                    skyLine2 = sky2,
                    cardTheme = cardTheme,
                    cardTitle = cardTitle,
                    cardMessage = cardMsg,
                    cardFrom = cardFrom,
                    songTitle = songTitle,
                    skyLine3 = sky3
                )
                openMemoryKeepsakeViewer(activity, cfg, year)
            }
        }
        card.addView(btnOpenCard)
        return card
    }

    private fun openMemoryKeepsakeViewer(activity: Activity, cfg: BirthdaySurpriseConfig, year: Int) {
        val dlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val memSfx = BirthdayProFoleySfxEngine().apply { prewarmAsync() }
        val stage = buildLuxuryGiftCardStage(
            activity = activity,
            cfg = cfg,
            year = year,
            primaryCtaLabel = "Close Keepsake",
            onPrimaryCta = { try { dlg.dismiss() } catch (_: Throwable) {} },
            startUnsealed = false,
            sfx = memSfx
        )
        dlg.setOnDismissListener { memSfx.release() }
        dlg.setContentView(stage)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.parseColor("#05060D")))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            statusBarColor = Color.parseColor("#05060D")
            navigationBarColor = Color.parseColor("#05060D")
        }
        dlg.show()
    }

    // ================= PARTNER PROFILE SETUP SHEET + BEAT-DROP TIMELINE + PREVIEW + OWNER ACCESS =================

    @SuppressLint("SetTextI18n")
    internal fun openBirthdaySetupSheet(
        activity: Activity,
        friend: FriendProfile,
        isLight: Boolean,
        blurTargetView: View?,
        onSaved: () -> Unit
    ) {
        if (!canCurrentUserUseBirthdayFeature(activity)) {
            Toast.makeText(activity, "Birthday Surprise is currently Owner-exclusive", Toast.LENGTH_SHORT).show()
            return
        }
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val myUid = resolveMyUid(activity)
        val myName = resolveMyName(activity).ifBlank { "You" }
        val existing = getPartnerBirthdayConfig(activity, myUid, friend.uid)

        val cal = Calendar.getInstance()
        var selDay = existing?.day ?: cal.get(Calendar.DAY_OF_MONTH)
        var selMonth = existing?.month ?: (cal.get(Calendar.MONTH) + 1)
        var selTheme = existing?.cardTheme ?: "ROYAL_GOLD"
        var selSongId = existing?.songId.orEmpty()
        var selSongTitle = existing?.songTitle.orEmpty()
        var selSongArtist = existing?.songArtist.orEmpty()
        var selSongStream = existing?.songStreamUrl.orEmpty()
        var selSongArt = existing?.songArtUrl.orEmpty()
        var selBeatDrop = existing?.beatDropSec ?: 38

        var timelinePreviewAudio: BirthdaySoftAudioController? = null

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val bgCols = if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F5F7FC"))
        else intArrayOf(Color.parseColor("#FA141926"), Color.parseColor("#FC090C14"))
        val txtPri = if (isLight) Color.parseColor("#0F172A") else Color.WHITE
        val txtSub = if (isLight) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        val pillBg = if (isLight) Color.parseColor("#EEF2F9") else Color.parseColor("#182032")
        val strokeCol = if (isLight) Color.parseColor("#220F172A") else Color.parseColor("#33F5D67B")
        val gold = Color.parseColor("#F5D67B")

        val sheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, bgCols).apply {
                val r = dp(24).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), strokeCol)
            }
            setPadding(dp(16), dp(12), dp(16), dp(18))
        }

        // Handle bar
        sheet.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(gold) }
        })

        // Title + Owner Access Manager button (Strictly Owner Only!)
        val titleRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val titleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(activity).apply {
            text = "Birthday Surprise • ${friend.name}"
            setTextColor(txtPri); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
        })
        titleCol.addView(TextView(activity).apply {
            text = "100% hidden from ${friend.name} • Auto-repeats every year"
            setTextColor(txtSub); textSize = 11.2f; setPadding(0, dp(2), 0, 0)
        })
        titleRow.addView(titleCol)

        if (isOwnerAccount()) {
            titleRow.addView(TextView(activity).apply {
                text = "Access"
                setTextColor(gold); textSize = 11f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.parseColor("#24F5D67B"))
                    setStroke(dp(1), Color.parseColor("#77F5D67B"))
                }
                setPadding(dp(10), dp(6), dp(10), dp(6))
                setOnClickListener { openOwnerAccessManagerSheet(activity, isLight) }
            })
        }
        sheet.addView(titleRow)

        val sc = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (activity.resources.displayMetrics.heightPixels * 0.62f).toInt()).apply {
                topMargin = dp(12); bottomMargin = dp(12)
            }
        }
        val body = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        sc.addView(body)
        sheet.addView(sc)

        fun addSectionLbl(t: String) {
            body.addView(TextView(activity).apply {
                text = t.uppercase(Locale.ENGLISH)
                setTextColor(gold); textSize = 10.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
                setPadding(dp(2), dp(10), 0, dp(6))
            })
        }

        fun makeInput(hintTxt: String, initVal: String, multiLine: Boolean = false): EditText = EditText(activity).apply {
            hint = hintTxt
            setText(initVal)
            setTextColor(txtPri); setHintTextColor(txtSub); textSize = 13.4f
            if (!multiLine) setSingleLine(true) else { minLines = 3; maxLines = 5; gravity = Gravity.TOP }
            background = GradientDrawable().apply {
                cornerRadius = dp(13).toFloat(); setColor(pillBg); setStroke(dp(1), strokeCol)
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }

        // 1. Partner Birthday Date (Day + Month chips)
        addSectionLbl("1. Birthday Date (Repeats Every Year)")
        val tvDateBadge = TextView(activity).apply {
            text = "Selected: ${formatBirthdayDate(selDay, selMonth)} (Annual Auto-Repeat)"
            setTextColor(txtPri); textSize = 13.2f; setTypeface(null, Typeface.BOLD)
            setPadding(dp(2), 0, 0, dp(6))
        }
        body.addView(tvDateBadge)

        val monthRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val monthChips = ArrayList<TextView>()
        fun styleMonthChips() {
            for (mi in 0 until 12) {
                val active = (mi + 1) == selMonth
                monthChips[mi].setTextColor(if (active) Color.parseColor("#0B0F1A") else txtSub)
                monthChips[mi].background = GradientDrawable().apply {
                    cornerRadius = dp(11).toFloat()
                    setColor(if (active) gold else pillBg)
                }
            }
            tvDateBadge.text = "Selected: ${formatBirthdayDate(selDay, selMonth)} (Annual Auto-Repeat)"
        }
        for (mi in 0 until 12) {
            val ch = TextView(activity).apply {
                text = MONTH_NAMES[mi]; textSize = 11.6f; setTypeface(null, Typeface.BOLD)
                setPadding(dp(11), dp(7), dp(11), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                setOnClickListener { selMonth = mi + 1; styleMonthChips() }
            }
            monthChips.add(ch); monthRow.addView(ch)
        }
        body.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
            addView(monthRow)
        })

        val dayRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val tvDayLbl = TextView(activity).apply {
            text = "Day: $selDay"
            setTextColor(txtPri); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val sbDay = SeekBar(activity).apply {
            max = 30
            progress = (selDay - 1).coerceIn(0, 30)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    selDay = (p + 1).coerceIn(1, 31)
                    tvDayLbl.text = "Day: $selDay"
                    tvDateBadge.text = "Selected: ${formatBirthdayDate(selDay, selMonth)} (Annual Auto-Repeat)"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        dayRow.addView(tvDayLbl); dayRow.addView(sbDay)
        body.addView(dayRow)
        styleMonthChips()

        // 2. Custom Names, Sky Cracker Text & Luxury Gift Card
        addSectionLbl("2. Custom Sky Fireworks & Luxury Gift Card")
        val etPartnerName = makeInput("Partner Name (on Card & Cake)", existing?.partnerName ?: friend.name)
        val etSky1 = makeInput("Fireworks Sky Line 1 (e.g. HAPPY BIRTHDAY)", existing?.skyLine1 ?: "HAPPY BIRTHDAY")
        val etSky2 = makeInput("Fireworks Sky Line 2 (e.g. Partner Name / DARK_EIO)", existing?.skyLine2 ?: friend.name.uppercase(Locale.ENGLISH))
        val etSky3 = makeInput("Fireworks Extra Sky Wish (e.g. STAY BLESSED)", existing?.skyLine3 ?: "STAY BLESSED")
        body.addView(etPartnerName); body.addView(etSky1); body.addView(etSky2); body.addView(etSky3)

        // Gift Card Theme Selector
        val themeRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        val themes = listOf("ROYAL_GOLD" to "24K Gold", "ROSE_VELVET" to "Rose Velvet", "MIDNIGHT_SAPPHIRE" to "Sapphire")
        val themeBtns = ArrayList<TextView>()
        fun styleThemeBtns() {
            for (i in themes.indices) {
                val active = themes[i].first == selTheme
                themeBtns[i].setTextColor(if (active) Color.parseColor("#0B0F1A") else txtSub)
                themeBtns[i].background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(if (active) gold else pillBg)
                    if (!active) setStroke(dp(1), strokeCol)
                }
            }
        }
        for ((tid, tlbl) in themes) {
            val tb = TextView(activity).apply {
                text = tlbl; gravity = Gravity.CENTER; textSize = 11.8f; setTypeface(null, Typeface.BOLD)
                setPadding(dp(8), dp(8), dp(8), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
                setOnClickListener { selTheme = tid; styleThemeBtns() }
            }
            themeBtns.add(tb); themeRow.addView(tb)
        }
        body.addView(themeRow)
        styleThemeBtns()

        val etCardTitle = makeInput("Gift Card Heading", existing?.cardTitle ?: "Happy Birthday")
        val etCardMsg = makeInput("Your Custom Birthday Wish Message...", existing?.cardMessage ?: "Wishing you a year filled with warmth, peace, and every dream your heart quietly holds.", multiLine = true)
        val etCardFrom = makeInput("Signature / From Name", existing?.cardFrom?.ifBlank { myName } ?: myName)
        body.addView(etCardTitle); body.addView(etCardMsg); body.addView(etCardFrom)

        // 3. Soft Background Song + Beat-Drop Timeline Sync
        addSectionLbl("3. Soft Background Song & Beat-Drop Timeline")
        val songCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(pillBg); setStroke(dp(1), strokeCol) }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        val tvSongPicked = TextView(activity).apply {
            text = if (selSongTitle.isNotBlank()) "♪ $selSongTitle — $selSongArtist" else "♪ Default: Soft Birthday Music Box (Tap below to pick any song)"
            setTextColor(txtPri); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
            maxLines = 2; ellipsize = TextUtils.TruncateAt.END
        }
        songCard.addView(tvSongPicked)

        val tvTimelineInfo = TextView(activity).apply {
            setTextColor(Color.parseColor("#7DD3FC")); textSize = 11.4f; setPadding(0, dp(6), 0, dp(4))
        }
        fun fmtSec(s: Int): String = String.format(Locale.ENGLISH, "%d:%02d", s / 60, s % 60)
        fun syncTimelineLabel() {
            val fadeStart = (selBeatDrop - 10).coerceAtLeast(0)
            tvTimelineInfo.text = "Soft Fade-In: ${fmtSec(fadeStart)}  →  10s Countdown  →  Beat Drop Fireworks: ${fmtSec(selBeatDrop)}"
        }
        syncTimelineLabel()
        songCard.addView(tvTimelineInfo)

        val sbBeat = SeekBar(activity).apply {
            max = 230 // 10s..240s
            progress = (selBeatDrop - 10).coerceIn(0, 230)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    selBeatDrop = (p + 10).coerceIn(10, 240)
                    syncTimelineLabel()
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        songCard.addView(sbBeat)

        val songActRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        val btnPickSong = TextView(activity).apply {
            text = "Pick NovaMusic Song"
            setTextColor(Color.WHITE); textSize = 11.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#2563EB")) }
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            setOnClickListener {
                openBirthdaySongSearchDialog(activity, isLight) { trk ->
                    selSongId = trk.id
                    selSongTitle = trk.title
                    selSongArtist = trk.artist
                    selSongStream = trk.streamUrl
                    selSongArt = trk.artworkUrl.orEmpty()
                    tvSongPicked.text = "♪ $selSongTitle — $selSongArtist"
                }
            }
        }
        val btnTestAudio = TextView(activity).apply {
            text = "▶ Test Fade-In"
            setTextColor(gold); textSize = 11.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#22F5D67B")); setStroke(dp(1), Color.parseColor("#77F5D67B"))
            }
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener {
                if (timelinePreviewAudio != null) {
                    timelinePreviewAudio?.release()
                    timelinePreviewAudio = null
                    text = "▶ Test Fade-In"
                } else {
                    val ctrl = BirthdaySoftAudioController(activity, selSongStream, selBeatDrop, selSongId, selSongTitle, selSongArtist)
                    timelinePreviewAudio = ctrl
                    ctrl.start()
                    text = "■ Stop"
                }
            }
        }
        songActRow.addView(btnPickSong); songActRow.addView(btnTestAudio)
        songCard.addView(songActRow)
        body.addView(songCard)

        fun collectConfig(): BirthdaySurpriseConfig = BirthdaySurpriseConfig(
            friendUid = friend.uid,
            partnerName = etPartnerName.text?.toString()?.trim().orEmpty().ifBlank { friend.name },
            day = selDay,
            month = selMonth,
            skyLine1 = etSky1.text?.toString()?.trim().orEmpty().ifBlank { "HAPPY BIRTHDAY" },
            skyLine2 = etSky2.text?.toString()?.trim().orEmpty(),
            cardTheme = selTheme,
            cardTitle = etCardTitle.text?.toString()?.trim().orEmpty().ifBlank { "Happy Birthday" },
            cardMessage = etCardMsg.text?.toString()?.trim().orEmpty().ifBlank { "Wishing you endless happiness!" },
            cardFrom = etCardFrom.text?.toString()?.trim().orEmpty().ifBlank { myName },
            songId = selSongId,
            songTitle = selSongTitle,
            songArtist = selSongArtist,
            songStreamUrl = selSongStream,
            songArtUrl = selSongArt,
            beatDropSec = selBeatDrop,
            lastCelebratedYear = existing?.lastCelebratedYear ?: 0,
            skyLine3 = etSky3.text?.toString()?.trim().orEmpty().ifBlank { "STAY BLESSED" }
        )

        // Bottom CTA Row: [Preview Show]  [Save Surprise]
        val footerRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val btnPreview = TextView(activity).apply {
            text = "Preview Show"
            setTextColor(gold); textSize = 13f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(15).toFloat(); setColor(Color.parseColor("#24F5D67B")); setStroke(dp(1), Color.parseColor("#88F5D67B"))
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            setOnClickListener {
                timelinePreviewAudio?.release(); timelinePreviewAudio = null
                val cfgNow = collectConfig()
                savePartnerBirthdayConfig(activity, myUid, friend.uid, cfgNow)
                onSaved()
                dlg.dismiss()
                triggerLiveBirthdayCelebration(activity, friend, cfgNow, blurTargetView, isPreview = true)
            }
        }
        val btnSave = TextView(activity).apply {
            text = "Save Surprise"
            setTextColor(Color.parseColor("#0B0F1A")); textSize = 13.4f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"))
            ).apply { cornerRadius = dp(15).toFloat() }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                timelinePreviewAudio?.release(); timelinePreviewAudio = null
                val cfgNow = collectConfig()
                savePartnerBirthdayConfig(activity, myUid, friend.uid, cfgNow)
                onSaved()
                dlg.dismiss()
                Toast.makeText(activity, "Birthday surprise saved secretly for ${cfgNow.partnerName} (${formatBirthdayDate(cfgNow.day, cfgNow.month)})!", Toast.LENGTH_SHORT).show()
            }
        }
        footerRow.addView(btnPreview); footerRow.addView(btnSave)
        sheet.addView(footerRow)

        dlg.setOnDismissListener {
            timelinePreviewAudio?.release()
            timelinePreviewAudio = null
        }
        dlg.setContentView(sheet)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.60f)
        }
        dlg.show()
    }

    // ================= INLINE NOVAMUSIC SONG PICKER FOR BIRTHDAY TIMELINE =================

    @SuppressLint("SetTextI18n")
    private fun openBirthdaySongSearchDialog(activity: Activity, isLight: Boolean, onPicked: (NovaTrack) -> Unit) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val sDlg = Dialog(activity)
        sDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val txtPri = if (isLight) Color.parseColor("#0F172A") else Color.WHITE
        val txtSub = if (isLight) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        val pillBg = if (isLight) Color.parseColor("#EEF2F9") else Color.parseColor("#182032")

        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                val r = dp(22).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setColor(if (isLight) Color.WHITE else Color.parseColor("#FA121724"))
            }
            setPadding(dp(16), dp(14), dp(16), dp(18))
        }
        box.addView(TextView(activity).apply {
            text = "Pick Birthday Song (NovaMusic)"
            setTextColor(txtPri); textSize = 15.8f; setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, dp(8))
        })
        val etQ = EditText(activity).apply {
            hint = "Search romantic / birthday song..."
            setTextColor(txtPri); setHintTextColor(txtSub); textSize = 13.6f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(pillBg) }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        box.addView(etQ)

        val sc = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(310)).apply { topMargin = dp(10) }
        }
        val listCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        sc.addView(listCol)
        box.addView(sc)

        fun renderTracks(list: List<NovaTrack>, badge: String = "") {
            listCol.removeAllViews()
            if (list.isEmpty()) {
                listCol.addView(TextView(activity).apply {
                    text = "Search any song above or use your currently playing track"
                    setTextColor(txtSub); textSize = 12f; gravity = Gravity.CENTER; setPadding(0, dp(24), 0, dp(24))
                })
                return
            }
            for (trk in list.take(15)) {
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(pillBg) }
                    setPadding(dp(10), dp(8), dp(10), dp(8))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
                    setOnClickListener {
                        sDlg.dismiss()
                        onPicked(trk)
                    }
                }
                val iv = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
                if (!trk.artworkUrl.isNullOrBlank()) {
                    try { Glide.with(activity).load(trk.artworkUrl).override(96, 96).centerCrop().into(iv) } catch (_: Throwable) {}
                } else {
                    iv.setImageDrawable(FzGlyph("music_note", Color.parseColor("#38BDF8")))
                }
                val tc = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                tc.addView(TextView(activity).apply {
                    text = if (badge.isNotBlank()) "$badge • ${trk.title}" else trk.title
                    setTextColor(txtPri); textSize = 13.2f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                tc.addView(TextView(activity).apply {
                    text = trk.artist.ifBlank { "NovaMusic" }
                    setTextColor(txtSub); textSize = 11.2f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                row.addView(iv); row.addView(tc)
                listCol.addView(row)
            }
        }

        NovaMusicEngine.currentTrack?.let { cur -> renderTracks(listOf(cur), "NOW PLAYING") } ?: renderTracks(emptyList())

        var seq = 0
        etQ.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val q = s?.toString()?.trim().orEmpty()
                if (q.length < 2) return
                val curSeq = ++seq
                mainHandler.postDelayed({
                    if (!sDlg.isShowing || curSeq != seq) return@postDelayed
                    NovaMusicEngine.searchOnlineJioSaavnPaged(activity, q, 1) { res ->
                        if (sDlg.isShowing && curSeq == seq) renderTracks(res)
                    }
                }, 320L)
            }
        })

        sDlg.setContentView(box)
        sDlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.58f)
        }
        sDlg.show()
    }

    // ================= OWNER-ONLY ACCESS MANAGER SHEET (GRANT/REVOKE OTHER USERS) =================

    @SuppressLint("SetTextI18n")
    internal fun openOwnerAccessManagerSheet(activity: Activity, isLight: Boolean) {
        if (!isOwnerAccount()) return
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val txtPri = if (isLight) Color.parseColor("#0F172A") else Color.WHITE
        val txtSub = if (isLight) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        val pillBg = if (isLight) Color.parseColor("#EEF2F9") else Color.parseColor("#182032")
        val gold = Color.parseColor("#F5D67B")

        val sheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                val r = dp(22).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setColor(if (isLight) Color.WHITE else Color.parseColor("#FA121724"))
            }
            setPadding(dp(16), dp(14), dp(16), dp(18))
        }
        sheet.addView(TextView(activity).apply {
            text = "Owner Control • Birthday Feature Access"
            setTextColor(gold); textSize = 15.8f; setTypeface(null, Typeface.BOLD)
        })
        sheet.addView(TextView(activity).apply {
            text = "Owner always has full access. Enable or revoke Birthday Surprise for specific friends or UIDs below."
            setTextColor(txtSub); textSize = 11.4f; setPadding(0, dp(3), 0, dp(10))
        })

        // Manual UID / 5-digit code grant row
        val addRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }
        val etTarget = EditText(activity).apply {
            hint = "Enter 5-digit Code or UID..."
            setTextColor(txtPri); setHintTextColor(txtSub); textSize = 13f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(pillBg) }
            setPadding(dp(11), dp(9), dp(11), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val listCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

        fun rebuildAccessList() {
            listCol.removeAllViews()
            val friends = friendProfiles.values.distinctBy { it.uid }.sortedBy { it.name.lowercase(Locale.ENGLISH) }
            for (fp in friends) {
                val allowed = isUserGrantedBirthdayAccess(fp.uid) || (fp.friendCode.isNotBlank() && grantedAccessMap.containsKey("code_${fp.friendCode.uppercase(Locale.ENGLISH)}"))
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(pillBg) }
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
                }
                val tc = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                tc.addView(TextView(activity).apply {
                    text = fp.name; setTextColor(txtPri); textSize = 13.4f; setTypeface(null, Typeface.BOLD)
                })
                tc.addView(TextView(activity).apply {
                    text = "Code: ${fp.friendCode.ifBlank { fp.uid.take(8) }}"
                    setTextColor(txtSub); textSize = 11f
                })
                val btnToggle = TextView(activity).apply {
                    text = if (allowed) "ENABLED ✓" else "GRANT"
                    setTextColor(if (allowed) Color.parseColor("#0B0F1A") else gold)
                    textSize = 11.2f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(11).toFloat()
                        setColor(if (allowed) Color.parseColor("#22C55E") else Color.parseColor("#22F5D67B"))
                    }
                    setPadding(dp(11), dp(6), dp(11), dp(6))
                    setOnClickListener {
                        setUserBirthdayFeatureAccess(activity, fp.uid, fp.name, !allowed) {
                            rebuildAccessList()
                            Toast.makeText(activity, if (!allowed) "Enabled for ${fp.name}" else "Revoked for ${fp.name}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                row.addView(tc); row.addView(btnToggle)
                listCol.addView(row)
            }
            if (friends.isEmpty() && grantedAccessMap.isEmpty()) {
                listCol.addView(TextView(activity).apply {
                    text = "No extra users granted yet. Enter a UID or 5-digit Friend Code above."
                    setTextColor(txtSub); textSize = 11.8f; gravity = Gravity.CENTER; setPadding(0, dp(20), 0, dp(20))
                })
            }
        }

        val btnAdd = TextView(activity).apply {
            text = "Grant"
            setTextColor(Color.parseColor("#0B0F1A")); textSize = 12.2f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(gold) }
            setPadding(dp(14), dp(9), dp(14), dp(9))
            setOnClickListener {
                val target = etTarget.text?.toString()?.trim().orEmpty()
                if (target.isBlank()) return@setOnClickListener
                setUserBirthdayFeatureAccess(activity, target, target, true) { ok ->
                    if (ok) {
                        etTarget.setText("")
                        rebuildAccessList()
                        Toast.makeText(activity, "Granted Birthday access to $target!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        addRow.addView(etTarget); addRow.addView(btnAdd)
        sheet.addView(addRow)

        val sc = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(270))
            addView(listCol)
        }
        sheet.addView(sc)
        rebuildAccessList()

        dlg.setContentView(sheet)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.58f)
        }
        dlg.show()
    }
}
