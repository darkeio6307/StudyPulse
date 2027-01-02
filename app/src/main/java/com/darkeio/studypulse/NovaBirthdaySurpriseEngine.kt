package com.darkeio.studypulse

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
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
        val lastCelebratedYear: Int = 0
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
                    lastCelebratedYear = o.optInt("lastCelebratedYear", 0)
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
        val action: String, // "CANDLE" | "SLICE" | "SHARE_SLICE"
        val index: Int,
        val actorName: String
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
            "CANDLE", "SLICE", "SHARE_SLICE" -> {
                val idx = (map["idx"] as? Number)?.toInt() ?: 0
                val actor = map["actorName"]?.toString().orEmpty().ifBlank { fromName.ifBlank { "Partner" } }
                val ev = CoopSyncEvent(sessionId, fKey, action, idx, actor)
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

    private fun broadcastCoopAction(ctx: Context, friendUid: String, sessionId: String, action: String, idx: Int, isPreview: Boolean) {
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

    private fun commitAnnualMemoryCard(ctx: Context, friend: FriendProfile, payload: LiveShowPayload, slicesCut: Int, sharedSlices: Int) {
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

    // ================= SOFT AUDIO CONTROLLER (ULTRA-GENTLE FADE-IN -> BEAT DROP + MUSIC-BOX FALLBACK) =================

    private class BirthdaySoftAudioController(
        private val ctx: Context,
        private val streamUrl: String,
        private val beatDropSec: Int
    ) {
        private var mp: MediaPlayer? = null
        private var chimeThread: Thread? = null
        @Volatile private var released = false
        @Volatile private var muted = false
        @Volatile private var currentVol = 0.02f
        private var pausedMainMusic = false
        private val fadeHandler = Handler(Looper.getMainLooper())
        private var startAtMs = 0L

        private val rampTask = object : Runnable {
            override fun run() {
                if (released) return
                val elapsedSec = ((System.currentTimeMillis() - startAtMs) / 1000f).coerceAtLeast(0f)
                // Ultra-soft ramp: 0.02 -> 0.34 over 10s countdown -> gentle 0.46 cap at beat drop!
                val targetVol = when {
                    elapsedSec < 10f -> 0.025f + (elapsedSec / 10f) * 0.315f
                    elapsedSec < 13f -> 0.34f + ((elapsedSec - 10f) / 3f) * 0.12f
                    else -> 0.46f
                }
                currentVol = targetVol
                applyVolume()
                fadeHandler.postDelayed(this, 140L)
            }
        }

        private fun applyVolume() {
            val v = if (muted) 0f else currentVol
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
                ioExec.execute {
                    if (released) return@execute
                    try {
                        val player = MediaPlayer().apply {
                            setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                    .build()
                            )
                            setDataSource(streamUrl)
                            isLooping = true
                            setVolume(0.02f, 0.02f)
                            setOnPreparedListener { p ->
                                if (released) {
                                    try { p.release() } catch (_: Throwable) {}
                                    return@setOnPreparedListener
                                }
                                val fadeStartMs = ((beatDropSec - 10).coerceAtLeast(0)) * 1000
                                val dur = try { p.duration } catch (_: Throwable) { 0 }
                                if (dur > 0 && fadeStartMs in 1 until (dur - 5000)) {
                                    try { p.seekTo(fadeStartMs) } catch (_: Throwable) {}
                                }
                                applyVolume()
                                try { p.start() } catch (_: Throwable) {}
                            }
                            setOnErrorListener { _, _, _ ->
                                startWarmMusicBoxFallback()
                                true
                            }
                            prepareAsync()
                        }
                        mp = player
                    } catch (_: Throwable) {
                        startWarmMusicBoxFallback()
                    }
                }
            } else {
                startWarmMusicBoxFallback()
            }
        }

        private fun startWarmMusicBoxFallback() {
            if (released || chimeThread != null) return
            chimeThread = Thread {
                var track: AudioTrack? = null
                try {
                    val sr = 22050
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
                        .setBufferSizeInBytes(minBuf.coerceAtLeast(sr / 2))
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()
                    track.play()
                    // Gentle celesta Happy Birthday melody (Hz, duration ms)
                    val notes = arrayOf(
                        261.63 to 360, 261.63 to 220, 293.66 to 560, 261.63 to 560, 349.23 to 560, 329.63 to 960,
                        261.63 to 360, 261.63 to 220, 293.66 to 560, 261.63 to 560, 392.00 to 560, 349.23 to 960,
                        261.63 to 360, 261.63 to 220, 523.25 to 560, 440.00 to 560, 349.23 to 560, 329.63 to 560, 293.66 to 880,
                        466.16 to 360, 466.16 to 220, 440.00 to 560, 349.23 to 560, 392.00 to 560, 349.23 to 1080
                    )
                    var ni = 0
                    while (!released) {
                        val (freq, durMs) = notes[ni % notes.size]
                        ni++
                        val totalSamples = (sr * durMs) / 1000
                        val buf = ShortArray(totalSamples)
                        val volScale = if (muted) 0f else (currentVol * 0.42f)
                        for (i in 0 until totalSamples) {
                            val t = i.toDouble() / sr.toDouble()
                            val env = (min(1.0, i / 400.0) * kotlin.math.exp(-t * 3.4)).toFloat()
                            val sig = sin(2.0 * PI * freq * t) * 0.72 + sin(2.0 * PI * freq * 2.0 * t) * 0.20 + sin(2.0 * PI * freq * 3.0 * t) * 0.08
                            buf[i] = (sig * env * volScale * 14000.0).toInt().coerceIn(-32767, 32767).toShort()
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
        }
    }

    // ================= ACT 1: UPGRADED PRO HOROLOGY ORBITAL 10s COUNTDOWN VIEW =================

    private class BirthdayOrbitalCountdownView(
        ctx: Context,
        private val partnerName: String,
        private val songTitle: String
    ) : View(ctx) {
        private val d = resources.displayMetrics.density
        private var progress = 0f // 0..1 across 10 seconds
        private var currentSec = 10
        private var secPop = 1f

        private val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val outerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f * d }
        private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        private val trackArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 6.5f * d; color = Color.argb(46, 255, 255, 255)
        }
        private val progressArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 6.5f * d; strokeCap = Paint.Cap.ROUND
        }
        private val dialFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val dialRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f * d }
        private val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 78f * d
            typeface = Typeface.create("sans-serif-light", Typeface.BOLD)
        }
        private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 11.2f * d
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.24f
            color = Color.parseColor("#F5D67B")
        }
        private val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 14.2f * d
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            color = Color.parseColor("#E6EEF9")
        }
        private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 11.2f * d
            color = Color.parseColor("#94A3B8")
        }
        private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val orbDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val arcRect = RectF()
        private val barRect = RectF()

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w <= 0 || h <= 0) return
            val cx = w * 0.5f
            val cy = h * 0.45f
            val r = min(w, h) * 0.31f

            auraPaint.shader = RadialGradient(
                cx, cy, r * 1.95f,
                intArrayOf(Color.argb(95, 245, 208, 108), Color.argb(42, 56, 189, 248), Color.TRANSPARENT),
                floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
            )
            progressArcPaint.shader = LinearGradient(
                cx - r, cy - r, cx + r, cy + r,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#FDE047"), Color.parseColor("#F59E0B")),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
            dialFillPaint.shader = RadialGradient(
                cx, cy - r * 0.25f, r * 1.05f,
                intArrayOf(Color.argb(215, 20, 28, 46), Color.argb(232, 7, 10, 19)),
                null, Shader.TileMode.CLAMP
            )
            dialRimPaint.shader = LinearGradient(
                cx - r, cy - r, cx + r, cy + r,
                intArrayOf(Color.argb(190, 245, 214, 123), Color.argb(95, 148, 163, 184), Color.argb(190, 56, 189, 248)),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            numPaint.shader = LinearGradient(
                cx, cy - 42f * d, cx, cy + 40f * d,
                intArrayOf(Color.WHITE, Color.parseColor("#FDE68A"), Color.parseColor("#D4AF37")),
                floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP
            )
            outerRingPaint.shader = LinearGradient(
                cx - r * 1.25f, cy, cx + r * 1.25f, cy,
                intArrayOf(Color.argb(20, 245, 214, 123), Color.argb(175, 245, 214, 123), Color.argb(25, 56, 189, 248)),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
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

            // Ambient breathing veil (deepens softly as countdown approaches 0)
            val veilAlpha = (82 + (progress * 118f)).toInt().coerceIn(82, 200)
            canvas.drawColor(Color.argb(veilAlpha, 4, 7, 16))

            // Golden ambient halo pulse
            val pulseScale = 0.94f + 0.11f * sin(progress * 10f * PI.toFloat() * 2f)
            canvas.save()
            canvas.scale(pulseScale, pulseScale, cx, cy)
            canvas.drawCircle(cx, cy, r * 1.9f, auraPaint)
            canvas.restore()

            // Rotating Filigree Outer Ring + 2 Orbiting Celestial Diamonds
            val orbitR = r * 1.26f
            canvas.save()
            canvas.rotate(progress * 140f, cx, cy)
            canvas.drawCircle(cx, cy, orbitR, outerRingPaint)
            orbDotPaint.color = Color.parseColor("#FDE68A")
            canvas.drawCircle(cx + orbitR, cy, 3.6f * d, orbDotPaint)
            orbDotPaint.color = Color.parseColor("#38BDF8")
            canvas.drawCircle(cx - orbitR, cy, 2.8f * d, orbDotPaint)
            canvas.restore()

            // 60 Precision Horology Ticks
            val litTicks = (progress * 60f).toInt().coerceIn(0, 60)
            val tickInner = r * 1.07f
            for (i in 0 until 60) {
                val angle = Math.toRadians(i * 6.0 - 90.0)
                val isMajor = i % 5 == 0
                val len = if (isMajor) 9.5f * d else 4.8f * d
                val isLit = i <= litTicks
                tickPaint.strokeWidth = if (isMajor) 2.2f * d else 1.2f * d
                tickPaint.color = when {
                    isLit && isMajor -> Color.parseColor("#FDE047")
                    isLit -> Color.argb(215, 56, 189, 248)
                    else -> Color.argb(55, 226, 232, 240)
                }
                val ca = cos(angle).toFloat()
                val sa = sin(angle).toFloat()
                canvas.drawLine(
                    cx + tickInner * ca, cy + tickInner * sa,
                    cx + (tickInner + len) * ca, cy + (tickInner + len) * sa,
                    tickPaint
                )
            }

            // Inner Glass Medallion Dial
            canvas.drawCircle(cx, cy, r * 0.90f, dialFillPaint)
            canvas.drawCircle(cx, cy, r * 0.90f, dialRimPaint)

            // Main Glowing Sweep Arc
            arcRect.set(cx - r * 0.97f, cy - r * 0.97f, cx + r * 0.97f, cy + r * 0.97f)
            canvas.drawArc(arcRect, -90f, 360f, false, trackArcPaint)
            canvas.drawArc(arcRect, -90f, (progress * 360f).coerceAtLeast(4f), false, progressArcPaint)

            // Crisp Metallic Numeral with Per-Second Elastic Pop
            val numStr = currentSec.toString()
            val fm = numPaint.fontMetrics
            val baseline = cy - (fm.ascent + fm.descent) * 0.5f - 2f * d
            canvas.save()
            val numScale = 0.88f + 0.16f * secPop
            canvas.scale(numScale, numScale, cx, cy)
            canvas.drawText(numStr, cx, baseline, numPaint)
            canvas.restore()

            // Top Crown Label
            canvas.drawText("A SURPRISE FOR ${partnerName.uppercase(Locale.ENGLISH).take(16)}", cx, cy - r * 1.48f, badgePaint)

            // Dynamic Cinematic Caption Below Dial
            val caption = when {
                currentSec >= 8 -> "Take a breath… something special begins"
                currentSec >= 5 -> "Softly turning up the magic for you"
                currentSec >= 2 -> "Eyes on the sky… beat drop incoming"
                else -> "Make a wish…"
            }
            canvas.drawText(caption, cx, cy + r * 1.46f, captionPaint)

            // Subtle Reactive Soft-Audio Waveform Pill
            val waveCy = cy + r * 1.72f
            val barCount = 9
            val barGap = 8.5f * d
            val startX = cx - ((barCount - 1) * barGap) * 0.5f
            for (bi in 0 until barCount) {
                val ph = progress * 46f + bi * 0.85f
                val hBar = (4f + abs(sin(ph.toDouble())).toFloat() * (8f + progress * 10f)) * d
                wavePaint.color = if (bi % 2 == 0) Color.argb(195, 245, 214, 123) else Color.argb(185, 56, 189, 248)
                val bx = startX + bi * barGap
                barRect.set(bx - 1.8f * d, waveCy - hBar * 0.5f, bx + 1.8f * d, waveCy + hBar * 0.5f)
                canvas.drawRoundRect(barRect, 2f * d, 2f * d, wavePaint)
            }

            if (songTitle.isNotBlank()) {
                canvas.drawText("♪  ${songTitle.take(30)}  •  Soft Fade-In", cx, waveCy + 26f * d, subPaint)
            } else {
                canvas.drawText("♪  Soft Birthday Music Box  •  Live Sync", cx, waveCy + 26f * d, subPaint)
            }
        }
    }

    // ================= ACT 2: PRO 10-SECOND 144Hz FIREWORKS + CRACKER-TEXT ENGINE =================

    private class BirthdayFireworksCanvasView(
        ctx: Context,
        private val line1: String,
        private val line2: String
    ) : View(ctx) {
        private val d = resources.displayMetrics.density
        private val maxP = 960
        private val px = FloatArray(maxP)
        private val py = FloatArray(maxP)
        private val pvx = FloatArray(maxP)
        private val pvy = FloatArray(maxP)
        private val pLife = FloatArray(maxP)
        private val pMaxLife = FloatArray(maxP)
        private val pCol = IntArray(maxP)
        private val pRad = FloatArray(maxP)
        private val pGrav = FloatArray(maxP)
        private val pDrag = FloatArray(maxP)
        private val pTwinkle = BooleanArray(maxP)
        private var pCursor = 0

        // Launching Rockets (with glowing upward streak before bursting!)
        private val maxRockets = 14
        private val rx = FloatArray(maxRockets)
        private val ry = FloatArray(maxRockets)
        private val rtx = FloatArray(maxRockets)
        private val rty = FloatArray(maxRockets)
        private val rStartY = FloatArray(maxRockets)
        private val rProg = FloatArray(maxRockets) { 1f }
        private val rCol = IntArray(maxRockets)
        private val rKind = IntArray(maxRockets) // 0=willow, 1=ring, 2=heart

        private val starCount = 72
        private val sx = FloatArray(starCount)
        private val sy = FloatArray(starCount)
        private val sp = FloatArray(starCount)
        private val sRad = FloatArray(starCount)
        private val rng = java.util.Random(42L)

        private val bgPaint = Paint()
        private val pPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = 2.6f * d
        }
        private val badgeLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.1f * d; strokeCap = Paint.Cap.ROUND
        }
        private val titleShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
            color = Color.argb(190, 4, 8, 22)
        }
        private val titleGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
        private val titleMainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
        }
        private val nameShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            color = Color.argb(210, 4, 7, 20)
        }
        private val nameGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
        private val nameMainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        }
        private val subGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.24f
            textSize = 10.6f * d
        }

        private val palette = intArrayOf(
            Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"),
            Color.parseColor("#38BDF8"), Color.parseColor("#67E8F9"),
            Color.parseColor("#F472B6"), Color.parseColor("#FB7185"),
            Color.parseColor("#C084FC"), Color.parseColor("#FFFFFF")
        )

        private var running = false
        private var startMs = 0L
        private var lastMs = 0L
        private var elapsedMs = 0L
        private var nextBurstIdx = 0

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

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w <= 0 || h <= 0) return
            bgPaint.shader = RadialGradient(
                w * 0.5f, h * 0.42f, h * 0.78f,
                intArrayOf(Color.parseColor("#131E3E"), Color.parseColor("#080E22"), Color.parseColor("#030612")),
                floatArrayOf(0f, 0.54f, 1f), Shader.TileMode.CLAMP
            )
            for (i in 0 until starCount) {
                sx[i] = rng.nextFloat() * w
                sy[i] = rng.nextFloat() * h * 0.90f
                sp[i] = rng.nextFloat() * 6.28f
                sRad[i] = (0.85f + rng.nextFloat() * 1.45f) * d
            }
            val clean1 = line1.trim().ifBlank { "HAPPY BIRTHDAY" }
            val clean2 = line2.trim()
            val t1Sz = when {
                clean1.length <= 12 -> 28f * d
                clean1.length <= 16 -> 24f * d
                else -> 20f * d
            }
            titleShadowPaint.textSize = t1Sz
            titleGlowPaint.textSize = t1Sz
            titleGlowPaint.strokeWidth = 6f * d
            titleMainPaint.textSize = t1Sz
            titleMainPaint.shader = LinearGradient(
                w * 0.15f, h * 0.40f, w * 0.85f, h * 0.48f,
                intArrayOf(Color.parseColor("#FEF08A"), Color.WHITE, Color.parseColor("#F59E0B")),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )

            val t2Sz = when {
                clean2.length <= 8 -> 46f * d
                clean2.length <= 12 -> 38f * d
                clean2.length <= 16 -> 30f * d
                else -> 24f * d
            }
            nameShadowPaint.textSize = t2Sz
            nameGlowPaint.textSize = t2Sz
            nameGlowPaint.strokeWidth = 8.5f * d
            nameMainPaint.textSize = t2Sz
            nameMainPaint.shader = LinearGradient(
                w * 0.12f, h * 0.48f, w * 0.88f, h * 0.58f,
                intArrayOf(Color.parseColor("#BAE6FD"), Color.WHITE, Color.parseColor("#FDE68A"), Color.parseColor("#F9A8D4")),
                floatArrayOf(0f, 0.34f, 0.68f, 1f), Shader.TileMode.CLAMP
            )
        }

        fun startShow() {
            if (running) return
            running = true
            startMs = System.currentTimeMillis()
            lastMs = startMs
            elapsedMs = 0L
            nextBurstIdx = 0
            for (i in 0 until maxP) pLife[i] = 0f
            for (i in 0 until maxRockets) rProg[i] = 1f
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

        private fun emit(
            x: Float, y: Float, vx: Float, vy: Float,
            life: Float, col: Int, rad: Float, grav: Float, drag: Float, twinkle: Boolean
        ) {
            val i = pCursor
            pCursor = (pCursor + 1) % maxP
            px[i] = x; py[i] = y; pvx[i] = vx; pvy[i] = vy
            pLife[i] = life; pMaxLife[i] = life
            pCol[i] = col; pRad[i] = rad
            pGrav[i] = grav; pDrag[i] = drag; pTwinkle[i] = twinkle
        }

        private fun launchRocket(tx: Float, ty: Float, col: Int, kind: Int) {
            val h = height.toFloat().coerceAtLeast(1f)
            for (i in 0 until maxRockets) {
                if (rProg[i] >= 1f) {
                    rStartY[i] = h * 0.94f
                    rx[i] = tx + (rng.nextFloat() - 0.5f) * 32f * d
                    ry[i] = rStartY[i]
                    rtx[i] = tx
                    rty[i] = ty
                    rProg[i] = 0f
                    rCol[i] = col
                    rKind[i] = kind
                    return
                }
            }
            spawnBurstByKind(tx, ty, col, kind)
        }

        private fun spawnBurstByKind(cx: Float, cy: Float, col: Int, kind: Int) {
            when (kind) {
                1 -> spawnRingBurst(cx, cy, col, 68)
                2 -> spawnHeartBurst(cx, cy, col)
                else -> spawnWillowBurst(cx, cy, col, Color.WHITE, 105)
            }
        }

        private fun spawnWillowBurst(cx: Float, cy: Float, col1: Int, col2: Int, count: Int = 100) {
            for (i in 0 until count) {
                val ang = rng.nextFloat() * (2f * PI.toFloat())
                val spd = (48f + rng.nextFloat() * 195f) * d
                val c = if (i % 3 == 0) col2 else col1
                emit(
                    cx, cy, cos(ang) * spd, sin(ang) * spd,
                    life = 1.45f + rng.nextFloat() * 0.95f,
                    col = c,
                    rad = (1.7f + rng.nextFloat() * 1.9f) * d,
                    grav = 86f * d, drag = 0.964f, twinkle = (i % 2 == 0)
                )
            }
        }

        private fun spawnRingBurst(cx: Float, cy: Float, col: Int, count: Int = 68) {
            for (i in 0 until count) {
                val ang = (i.toFloat() / count) * (2f * PI.toFloat())
                val spd = (120f + rng.nextFloat() * 16f) * d
                emit(
                    cx, cy, cos(ang) * spd, sin(ang) * spd,
                    life = 1.35f + rng.nextFloat() * 0.45f,
                    col = if (i % 5 == 0) Color.WHITE else col,
                    rad = (2.0f + rng.nextFloat() * 0.9f) * d,
                    grav = 48f * d, drag = 0.962f, twinkle = true
                )
            }
        }

        private fun spawnHeartBurst(cx: Float, cy: Float, col: Int) {
            val count = 88
            for (i in 0 until count) {
                val t = (i.toFloat() / count) * (2f * PI.toFloat())
                val hx = 16f * sin(t) * sin(t) * sin(t)
                val hy = -(13f * cos(t) - 5f * cos(2f * t) - 2f * cos(3f * t) - cos(4f * t))
                val spd = 7.4f * d
                emit(
                    cx, cy, hx * spd, hy * spd,
                    life = 1.75f + rng.nextFloat() * 0.55f,
                    col = if (i % 4 == 0) Color.WHITE else col,
                    rad = (2.0f + rng.nextFloat() * 1.1f) * d,
                    grav = 42f * d, drag = 0.969f, twinkle = true
                )
            }
        }

        private fun spawnNameHaloSparkles(centerY: Float) {
            val w = width.toFloat()
            for (i in 0 until 72) {
                val x = w * (0.14f + rng.nextFloat() * 0.72f)
                val y = centerY + (rng.nextFloat() - 0.5f) * 86f * d
                emit(
                    x, y,
                    (rng.nextFloat() - 0.5f) * 44f * d,
                    (-18f - rng.nextFloat() * 48f) * d,
                    life = 1.25f + rng.nextFloat() * 0.85f,
                    col = palette[i % palette.size],
                    rad = (1.6f + rng.nextFloat() * 1.5f) * d,
                    grav = 28f * d, drag = 0.96f, twinkle = true
                )
            }
        }

        private fun stepSimulation(dt: Float) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val scheduleMs = longArrayOf(60, 520, 1150, 1900, 2750, 3600, 4550, 5500, 6450, 7400, 8350, 9100)
            while (nextBurstIdx < scheduleMs.size && elapsedMs >= scheduleMs[nextBurstIdx]) {
                when (nextBurstIdx) {
                    0 -> {
                        spawnWillowBurst(w * 0.50f, h * 0.24f, palette[0], Color.WHITE, 125)
                        spawnRingBurst(w * 0.50f, h * 0.24f, palette[2], 60)
                    }
                    1 -> {
                        launchRocket(w * 0.22f, h * 0.26f, palette[4], 0)
                        launchRocket(w * 0.78f, h * 0.24f, palette[2], 1)
                    }
                    2 -> spawnNameHaloSparkles(h * 0.49f)
                    3 -> {
                        launchRocket(w * 0.50f, h * 0.22f, Color.parseColor("#FB7185"), 2)
                        launchRocket(w * 0.26f, h * 0.72f, palette[0], 0)
                    }
                    4 -> {
                        launchRocket(w * 0.74f, h * 0.70f, palette[3], 1)
                        spawnHeartBurst(w * 0.22f, h * 0.30f, Color.parseColor("#F472B6"))
                    }
                    5 -> {
                        launchRocket(w * 0.78f, h * 0.29f, Color.parseColor("#38BDF8"), 2)
                        spawnNameHaloSparkles(h * 0.49f)
                    }
                    6 -> {
                        launchRocket(w * 0.30f, h * 0.22f, palette[6], 0)
                        launchRocket(w * 0.70f, h * 0.22f, palette[0], 0)
                    }
                    7 -> spawnHeartBurst(w * 0.50f, h * 0.25f, Color.parseColor("#FB7185"))
                    8 -> {
                        launchRocket(w * 0.20f, h * 0.68f, palette[4], 1)
                        launchRocket(w * 0.80f, h * 0.68f, palette[0], 1)
                    }
                    9 -> {
                        spawnWillowBurst(w * 0.24f, h * 0.24f, palette[0], Color.WHITE, 96)
                        spawnWillowBurst(w * 0.76f, h * 0.24f, palette[2], Color.WHITE, 96)
                    }
                    10 -> {
                        spawnWillowBurst(w * 0.50f, h * 0.22f, palette[0], palette[4], 130)
                        spawnNameHaloSparkles(h * 0.49f)
                    }
                    11 -> spawnRingBurst(w * 0.50f, h * 0.26f, Color.parseColor("#FDE047"), 74)
                }
                nextBurstIdx++
            }

            // Advance Rockets
            for (i in 0 until maxRockets) {
                if (rProg[i] >= 1f) continue
                val prevX = rx[i]; val prevY = ry[i]
                rProg[i] = (rProg[i] + dt * 1.95f).coerceAtMost(1f)
                val p = rProg[i]
                val ease = 1f - (1f - p) * (1f - p)
                rx[i] = prevX + (rtx[i] - prevX) * 0.18f
                ry[i] = rStartY[i] + (rty[i] - rStartY[i]) * ease
                // Sparkle tail behind rocket
                emit(
                    rx[i], ry[i],
                    (rng.nextFloat() - 0.5f) * 18f * d,
                    36f * d,
                    life = 0.28f, col = Color.parseColor("#FEF08A"),
                    rad = 1.4f * d, grav = 45f * d, drag = 0.92f, twinkle = false
                )
                if (p >= 1f) {
                    spawnBurstByKind(rtx[i], rty[i], rCol[i], rKind[i])
                }
            }

            // Advance Embers
            for (i in 0 until maxP) {
                val lf = pLife[i]
                if (lf <= 0f) continue
                pLife[i] = lf - dt
                pvx[i] *= pDrag[i]
                pvy[i] = pvy[i] * pDrag[i] + pGrav[i] * dt
                px[i] += pvx[i] * dt
                py[i] += pvy[i] * dt
            }
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            canvas.drawRect(0f, 0f, w, h, bgPaint)

            // 1. Twinkling Deep Night Sky Stars
            val tSec = elapsedMs / 1000f
            pPaint.color = Color.WHITE
            for (i in 0 until starCount) {
                val a = (55 + 145 * abs(sin((tSec * 2.1f + sp[i]).toDouble()))).toInt().coerceIn(35, 210)
                pPaint.alpha = a
                canvas.drawCircle(sx[i], sy[i], sRad[i], pPaint)
            }

            // 2. Firework Embers & Rockets (BEHIND the crisp typography so text is always 100% readable!)
            for (i in 0 until maxRockets) {
                if (rProg[i] >= 1f) continue
                trailPaint.color = Color.argb(215, 254, 240, 138)
                canvas.drawLine(rx[i], ry[i], rx[i], ry[i] + 22f * d, trailPaint)
                pPaint.color = Color.WHITE
                canvas.drawCircle(rx[i], ry[i], 2.8f * d, pPaint)
            }
            for (i in 0 until maxP) {
                val lf = pLife[i]
                if (lf <= 0f) continue
                val ratio = (lf / pMaxLife[i]).coerceIn(0f, 1f)
                val tw = if (pTwinkle[i]) (0.68f + 0.32f * abs(sin((tSec * 20f + i).toDouble()).toFloat())) else 1f
                val alpha = (255f * ratio * tw).toInt().coerceIn(0, 255)
                val col = pCol[i]
                val r = pRad[i] * (0.45f + 0.55f * ratio)
                glowPaint.color = Color.argb((alpha * 0.28f).toInt(), Color.red(col), Color.green(col), Color.blue(col))
                canvas.drawCircle(px[i], py[i], r * 2.5f, glowPaint)
                pPaint.color = Color.argb(alpha, Color.red(col), Color.green(col), Color.blue(col))
                canvas.drawCircle(px[i], py[i], r, pPaint)
            }

            // 3. CRYSTAL-CLEAR RADIANT CINEMA SKY TYPOGRAPHY (Always sharp, glowing, and unmistakably readable!)
            val revealP = ((elapsedMs - 380L).coerceAtLeast(0L) / 720f).coerceIn(0f, 1f)
            if (revealP > 0.01f) {
                val ease = 1f - (1f - revealP) * (1f - revealP) * (1f - revealP)
                val textAlpha = (255f * ease).toInt().coerceIn(0, 255)
                val floatY = sin((tSec * 2.0f).toDouble()).toFloat() * 3.5f * d
                val scalePop = 0.84f + 0.16f * ease
                val cx = w * 0.5f
                val cy = h * 0.50f + floatY

                canvas.save()
                canvas.scale(scalePop, scalePop, cx, cy)

                // Soft warm cinematic halo behind the name so sky sparkles never reduce contrast
                glowPaint.color = Color.argb((58 * ease).toInt(), 250, 204, 21)
                canvas.drawCircle(cx, cy, w * 0.34f, glowPaint)

                // Ornamental gold hairline accents above
                val lineHalfW = 54f * d * ease
                badgeLinePaint.color = Color.argb((180 * ease).toInt(), 245, 214, 123)
                canvas.drawLine(cx - lineHalfW - 22f * d, cy - 58f * d, cx - 22f * d, cy - 58f * d, badgeLinePaint)
                canvas.drawLine(cx + 22f * d, cy - 58f * d, cx + lineHalfW + 22f * d, cy - 58f * d, badgeLinePaint)
                subGlowPaint.color = Color.argb(textAlpha, 245, 214, 123)
                canvas.drawText("✦", cx, cy - 54f * d, subGlowPaint)

                // Line 1: "HAPPY BIRTHDAY"
                val l1 = line1.trim().ifBlank { "HAPPY BIRTHDAY" }.uppercase(Locale.ENGLISH)
                val y1 = cy - 18f * d
                titleShadowPaint.alpha = (195 * ease).toInt()
                canvas.drawText(l1, cx, y1 + 3f * d, titleShadowPaint)
                titleGlowPaint.color = Color.argb((95 * ease).toInt(), 253, 224, 71)
                canvas.drawText(l1, cx, y1, titleGlowPaint)
                titleMainPaint.alpha = textAlpha
                canvas.drawText(l1, cx, y1, titleMainPaint)

                // Line 2: PARTNER NAME (Huge, ultra-crisp, impossible to miss!)
                val l2 = line2.trim().uppercase(Locale.ENGLISH)
                if (l2.isNotBlank()) {
                    val y2 = cy + 38f * d
                    nameShadowPaint.alpha = (225 * ease).toInt()
                    canvas.drawText(l2, cx, y2 + 4f * d, nameShadowPaint)
                    nameGlowPaint.color = Color.argb((115 * ease).toInt(), 56, 189, 248)
                    canvas.drawText(l2, cx, y2, nameGlowPaint)
                    nameMainPaint.alpha = textAlpha
                    canvas.drawText(l2, cx, y2, nameMainPaint)
                }

                // Bottom shimmer accent
                subGlowPaint.color = Color.argb((210 * ease).toInt(), 186, 230, 253)
                canvas.drawText("MAKE A WISH", cx, cy + 72f * d, subGlowPaint)

                canvas.restore()
            }
        }
    }

    // ================= ACT 4: LUXURY 3D VELVET-GANACHE 6-SLICE CAKE CUTTING VIEW =================

    private class BirthdayCoopCakeView(
        ctx: Context,
        private val partnerName: String,
        private val onCandleBlown: (Int) -> Unit,
        private val onSliceCut: (Int) -> Unit,
        private val onSliceTapped: (Int) -> Unit
    ) : View(ctx) {
        private val d = resources.displayMetrics.density
        val candleLit = BooleanArray(5) { true }
        val candleSmoke = FloatArray(5) { 0f }
        var slicesCutCount = 0
            private set
        private val sliceOffsets = FloatArray(6) { 0f }
        private var selectedSliceIdx = -1
        private var animTime = 0f
        private var lastFrameMs = System.currentTimeMillis()
        private var knifeX = 0f
        private var knifeY = 0f
        private var knifeDragging = false
        private var knifeStartY = 0f
        private var cutCommittedInDrag = false
        private var activeAnim = true

        // Sparkle feedback particles on blow / slice
        private val spMax = 48
        private val spX = FloatArray(spMax)
        private val spY = FloatArray(spMax)
        private val spVx = FloatArray(spMax)
        private val spVy = FloatArray(spMax)
        private val spLife = FloatArray(spMax)
        private val spCol = IntArray(spMax)
        private var spIdx = 0
        private val rng = java.util.Random()

        private val spotlightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val plateBasePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val plateTopPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val plateRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.0f * d; color = Color.parseColor("#CCF5D67B") }
        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val topPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val topRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f * d; color = Color.parseColor("#66FDE68A") }
        private val dripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#3B1418") }
        private val dripHiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#55FFFFFF") }
        private val creamBandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.BUTT; color = Color.parseColor("#FCE7F3") }
        private val berryBandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.BUTT; color = Color.parseColor("#F43F5E") }
        private val spongePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#783526") }
        private val spongeDarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#59231B") }
        private val creamFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#FFF1F2") }
        private val jamFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#E11D48") }
        private val rosettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#FFF5F7") }
        private val rosetteShadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#FBCFE8") }
        private val pearlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#FDE68A") }
        private val candlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val candleStripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f * d; color = Color.argb(125, 255, 255, 255) }
        private val holderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#D4AF37") }
        private val flamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val smokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val cutLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.0f * d; color = Color.parseColor("#FDE68A") }
        private val plaqueBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#EE1E1114") }
        private val plaqueRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * d; color = Color.parseColor("#F5D67B") }
        private val plaqueTxtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER; textSize = 11.2f * d; color = Color.parseColor("#FEF08A")
            typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
        }
        private val knifeBladePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val knifeHandlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#1E293B") }
        private val knifeGoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f * d; color = Color.parseColor("#F5D67B") }
        private val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER; textSize = 11.6f * d; color = Color.parseColor("#CBD5E1")
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        private val rectF = RectF()
        private val rectTop = RectF()
        private val rectBot = RectF()
        private val wallPath = Path()
        private val facePath = Path()
        private val dripPath = Path()
        private val knifePath = Path()

        // Depth-ordered slice indices: Back-center (240..300) -> Back sides -> Front sides -> Front-center (60..120)
        private val sliceDrawOrder = intArrayOf(4, 3, 5, 2, 0, 1)

        private val ticker = object : Runnable {
            override fun run() {
                if (!activeAnim) return
                val now = System.currentTimeMillis()
                val dt = ((now - lastFrameMs).coerceIn(6L, 35L)) / 1000f
                lastFrameMs = now
                animTime += dt
                for (i in 0 until 5) {
                    if (!candleLit[i] && candleSmoke[i] < 1f) {
                        candleSmoke[i] = (candleSmoke[i] + dt * 0.85f).coerceAtMost(1f)
                    }
                }
                for (s in 0 until 6) {
                    val target = if (s < slicesCutCount) (if (s == selectedSliceIdx) 22f * d else 11f * d) else 0f
                    sliceOffsets[s] += (target - sliceOffsets[s]) * 0.18f
                }
                for (i in 0 until spMax) {
                    if (spLife[i] > 0f) {
                        spLife[i] -= dt
                        spX[i] += spVx[i] * dt
                        spY[i] += spVy[i] * dt
                        spVy[i] += 130f * d * dt
                    }
                }
                postInvalidateOnAnimation()
                postOnAnimation(this)
            }
        }

        init {
            postOnAnimation(ticker)
        }

        private fun burstSparkles(cx: Float, cy: Float, count: Int = 18) {
            val cols = intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#F9A8D4"), Color.parseColor("#7DD3FC"), Color.WHITE)
            for (k in 0 until count) {
                val i = spIdx
                spIdx = (spIdx + 1) % spMax
                val a = rng.nextFloat() * (2f * PI.toFloat())
                val spd = (35f + rng.nextFloat() * 115f) * d
                spX[i] = cx; spY[i] = cy
                spVx[i] = cos(a) * spd; spVy[i] = sin(a) * spd - 40f * d
                spLife[i] = 0.65f + rng.nextFloat() * 0.45f
                spCol[i] = cols[k % cols.size]
            }
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            activeAnim = false
            removeCallbacks(ticker)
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
            burstSparkles(width * 0.5f, height * 0.38f, 22)
        }

        fun cutNextSliceLocal(): Int {
            if (!allCandlesOut() || slicesCutCount >= 6) return -1
            val idx = slicesCutCount
            slicesCutCount++
            selectedSliceIdx = idx
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            burstSparkles(width * 0.5f, height * 0.52f, 24)
            onSliceCut(idx)
            return idx
        }

        fun applyRemoteSlice(idx: Int) {
            if (idx in 0..5 && slicesCutCount <= idx) {
                slicesCutCount = (idx + 1).coerceAtMost(6)
                selectedSliceIdx = idx
                burstSparkles(width * 0.5f, height * 0.52f, 18)
            }
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w <= 0 || h <= 0) return
            val cx = w * 0.5f; val cy = h * 0.56f
            val rx = min(w * 0.38f, 146f * d)
            spotlightPaint.shader = RadialGradient(
                cx, cy - 34f * d, rx * 1.95f,
                intArrayOf(Color.argb(62, 245, 208, 120), Color.argb(24, 244, 114, 182), Color.TRANSPARENT),
                floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
            )
            shadowPaint.shader = RadialGradient(
                cx, cy + 68f * d, rx * 1.42f,
                intArrayOf(Color.argb(180, 2, 4, 10), Color.TRANSPARENT),
                floatArrayOf(0.45f, 1f), Shader.TileMode.CLAMP
            )
            plateBasePaint.shader = LinearGradient(
                cx - rx * 1.32f, cy, cx + rx * 1.32f, cy,
                intArrayOf(Color.parseColor("#1E293B"), Color.parseColor("#475569"), Color.parseColor("#0F172A")),
                floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
            )
            plateTopPaint.shader = RadialGradient(
                cx - rx * 0.2f, cy + 44f * d, rx * 1.35f,
                intArrayOf(Color.parseColor("#3B4963"), Color.parseColor("#1E293B"), Color.parseColor("#0F172A")),
                floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP
            )
            bodyPaint.shader = LinearGradient(
                cx - rx, cy, cx + rx, cy,
                intArrayOf(Color.parseColor("#3D1819"), Color.parseColor("#8C3B34"), Color.parseColor("#6A2825"), Color.parseColor("#2E1012")),
                floatArrayOf(0f, 0.30f, 0.72f, 1f), Shader.TileMode.CLAMP
            )
            topPaint.shader = RadialGradient(
                cx - rx * 0.24f, cy - 42f * d, rx * 1.18f,
                intArrayOf(Color.parseColor("#A44A40"), Color.parseColor("#6E2A26"), Color.parseColor("#3F1616")),
                floatArrayOf(0f, 0.58f, 1f), Shader.TileMode.CLAMP
            )
            knifeBladePaint.shader = LinearGradient(
                -60f * d, -8f * d, 18f * d, 8f * d,
                intArrayOf(Color.parseColor("#FFFFFF"), Color.parseColor("#E2E8F0"), Color.parseColor("#94A3B8")),
                floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
            )
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(ev: MotionEvent): Boolean {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return false
            val cx = w * 0.5f
            val cy = h * 0.56f
            val rx = min(w * 0.38f, 146f * d)
            val ry = rx * 0.35f
            val topCy = cy - 40f * d

            // Allow left/right screen edge taps to pass through to Stories navigation when not dragging knife!
            if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
                val edgeW = w * 0.14f
                if (ev.x < edgeW || ev.x > w - edgeW) return false
            }

            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (!allCandlesOut()) {
                        checkCandleTouch(ev.x, ev.y, cx, topCy, rx)
                        return true
                    }
                    if (slicesCutCount > 0) {
                        for (s in 0 until slicesCutCount) {
                            val midAngle = Math.toRadians((s * 60f + 30f).toDouble())
                            val sxPos = cx + cos(midAngle).toFloat() * (rx * 0.55f + sliceOffsets[s])
                            val syPos = topCy + 20f * d + sin(midAngle).toFloat() * (ry * 0.65f + sliceOffsets[s] * 0.45f)
                            if (hypot(ev.x - sxPos, ev.y - syPos) < 34f * d) {
                                selectedSliceIdx = s
                                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                onSliceTapped(s)
                                return true
                            }
                        }
                    }
                    if (slicesCutCount < 6) {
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
                        checkCandleTouch(ev.x, ev.y, cx, topCy, rx)
                        return true
                    }
                    if (knifeDragging) {
                        knifeX = ev.x
                        knifeY = ev.y
                        if (!cutCommittedInDrag && ev.y - knifeStartY > 42f * d && abs(ev.x - cx) < rx * 1.15f) {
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

        private fun checkCandleTouch(tx: Float, ty: Float, cx: Float, topCy: Float, rx: Float) {
            val spread = rx * 0.66f
            for (i in 0 until 5) {
                if (!candleLit[i]) continue
                val frac = (i - 2) / 2f
                val kx = cx + frac * spread
                val flameY = topCy - 54f * d
                if (hypot(tx - kx, ty - flameY) < 38f * d) {
                    candleLit[i] = false
                    candleSmoke[i] = 0.01f
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    burstSparkles(kx, flameY, 10)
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
            canvas.drawPath(facePath, if (darker) spongeDarkPaint else spongePaint)

            // Fluffy buttercream layer 1
            facePath.reset()
            facePath.moveTo(cx, topCy + cakeH * 0.30f)
            facePath.lineTo(ex, ey + cakeH * 0.30f)
            facePath.lineTo(ex, ey + cakeH * 0.42f)
            facePath.lineTo(cx, topCy + cakeH * 0.42f)
            facePath.close()
            canvas.drawPath(facePath, creamFillPaint)

            // Berry jam ribbon
            facePath.reset()
            facePath.moveTo(cx, topCy + cakeH * 0.42f)
            facePath.lineTo(ex, ey + cakeH * 0.42f)
            facePath.lineTo(ex, ey + cakeH * 0.50f)
            facePath.lineTo(cx, topCy + cakeH * 0.50f)
            facePath.close()
            canvas.drawPath(facePath, jamFillPaint)

            // Fluffy buttercream layer 2
            facePath.reset()
            facePath.moveTo(cx, topCy + cakeH * 0.68f)
            facePath.lineTo(ex, ey + cakeH * 0.68f)
            facePath.lineTo(ex, ey + cakeH * 0.78f)
            facePath.lineTo(cx, topCy + cakeH * 0.78f)
            facePath.close()
            canvas.drawPath(facePath, creamFillPaint)
        }

        private fun drawCurvedOuterWallArc(canvas: Canvas, cx: Float, topCy: Float, rx: Float, ry: Float, cakeH: Float, startDeg: Float, sweepDeg: Float) {
            // Restrict wall strictly to front-visible hemisphere [0..180] so back wall NEVER bleeds through!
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

            // True curved cylindrical wall using arcTo (ZERO jagged straight lines!)
            wallPath.reset()
            wallPath.moveTo(x1, y1)
            wallPath.arcTo(rectTop, sDeg, sw, false)
            wallPath.lineTo(x2, y2 + cakeH)
            wallPath.arcTo(rectBot, eDeg, -sw, false)
            wallPath.close()
            canvas.drawPath(wallPath, bodyPaint)

            // Smooth curved cream + berry mid-band hugging the exact cylinder contour!
            creamBandPaint.strokeWidth = 7.5f * d
            rectF.set(cx - rx, topCy + cakeH * 0.50f - ry, cx + rx, topCy + cakeH * 0.50f + ry)
            canvas.drawArc(rectF, sDeg, sw, false, creamBandPaint)
            berryBandPaint.strokeWidth = 2.6f * d
            rectF.set(cx - rx, topCy + cakeH * 0.55f - ry, cx + rx, topCy + cakeH * 0.55f + ry)
            canvas.drawArc(rectF, sDeg, sw, false, berryBandPaint)

            // Glossy dark chocolate ganache drips cascading neatly over the front top rim
            val dripCount = ((sw / 26f).toInt()).coerceAtLeast(2)
            for (k in 0 until dripCount) {
                val frac = (k + 0.5f) / dripCount.toFloat()
                val deg = sDeg + frac * sw
                val rad = Math.toRadians(deg.toDouble())
                val dx = cx + rx * cos(rad).toFloat()
                val dy = topCy + ry * sin(rad).toFloat()
                val dripLen = (14f + ((k * 11 + sDeg.toInt()) % 17)) * d
                val dripW = 6.2f * d
                dripPath.reset()
                dripPath.moveTo(dx - dripW, dy - 1f * d)
                dripPath.lineTo(dx + dripW, dy - 1f * d)
                dripPath.lineTo(dx + dripW * 0.65f, dy + dripLen - dripW * 0.6f)
                dripPath.quadTo(dx, dy + dripLen + 4f * d, dx - dripW * 0.65f, dy + dripLen - dripW * 0.6f)
                dripPath.close()
                canvas.drawPath(dripPath, dripPaint)
                canvas.drawCircle(dx - 1.5f * d, dy + dripLen * 0.58f, 1.4f * d, dripHiPaint)
            }
        }

        private fun drawRosette(canvas: Canvas, x: Float, y: Float) {
            canvas.drawCircle(x, y + 1.4f * d, 6.2f * d, rosetteShadePaint)
            canvas.drawCircle(x, y, 5.4f * d, rosettePaint)
            canvas.drawCircle(x, y - 0.8f * d, 2.3f * d, pearlPaint)
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val cx = w * 0.5f
            val cy = h * 0.56f
            val rx = min(w * 0.38f, 146f * d)
            val ry = rx * 0.35f
            val cakeH = 78f * d
            val topCy = cy - 40f * d

            // 0. Warm golden celebration spotlight + soft drop shadow
            canvas.drawCircle(cx, cy - 34f * d, rx * 1.95f, spotlightPaint)
            canvas.drawOval(cx - rx * 1.38f, topCy + cakeH - ry * 0.25f, cx + rx * 1.38f, topCy + cakeH + ry * 1.55f, shadowPaint)

            // 1. Luxury 3D Porcelain & Gold-Rim Cake Stand
            rectF.set(cx - rx * 1.28f, topCy + cakeH - ry * 0.52f + 7f * d, cx + rx * 1.28f, topCy + cakeH + ry * 1.24f + 7f * d)
            canvas.drawOval(rectF, plateBasePaint)
            rectF.set(cx - rx * 1.28f, topCy + cakeH - ry * 0.58f, cx + rx * 1.28f, topCy + cakeH + ry * 1.18f)
            canvas.drawOval(rectF, plateTopPaint)
            canvas.drawOval(rectF, plateRimPaint)

            // 2. Render 3D Cake (Continuous Luxury Cylinder when uncut; Depth-Sorted Curved Wedges when sliced!)
            if (slicesCutCount == 0) {
                drawCurvedOuterWallArc(canvas, cx, topCy, rx, ry, cakeH, 0f, 180f)
                rectTop.set(cx - rx, topCy - ry, cx + rx, topCy + ry)
                canvas.drawOval(rectTop, topPaint)
                canvas.drawOval(rectTop, topRimPaint)

                // Piped cream rosettes & golden pearls around top rim
                for (rIdx in 0 until 12) {
                    val deg = rIdx * 30f + 15f
                    val rad = Math.toRadians(deg.toDouble())
                    drawRosette(canvas, cx + rx * 0.84f * cos(rad).toFloat(), topCy + ry * 0.84f * sin(rad).toFloat())
                }

                // Luxury Golden Chocolate Name Plaque on the front face
                val cleanName = partnerName.trim().ifBlank { "Birthday Star" }.take(14)
                val pw = (plaqueTxtPaint.measureText(cleanName) + 28f * d).coerceIn(82f * d, rx * 1.18f)
                val ph = 23f * d
                val py = topCy + ry + cakeH * 0.44f
                rectF.set(cx - pw * 0.5f, py - ph * 0.5f, cx + pw * 0.5f, py + ph * 0.5f)
                canvas.drawRoundRect(rectF, 10f * d, 10f * d, plaqueBgPaint)
                canvas.drawRoundRect(rectF, 10f * d, 10f * d, plaqueRimPaint)
                val pfm = plaqueTxtPaint.fontMetrics
                canvas.drawText(cleanName, cx, py - (pfm.ascent + pfm.descent) * 0.5f, plaqueTxtPaint)
            } else {
                // True Back-to-Front Painter's Algorithm Depth Sorting -> ZERO overlapping/bleeding polygons!
                for (s in sliceDrawOrder) {
                    val startDeg = s * 60f
                    val endDeg = startDeg + 60f
                    val midRad = Math.toRadians((startDeg + 30f).toDouble())
                    val off = sliceOffsets[s]
                    val ox = (cos(midRad) * off).toFloat()
                    val oy = (sin(midRad) * off * 0.46f).toFloat()

                    canvas.save()
                    canvas.translate(ox, oy)

                    val x1 = cx + rx * cos(Math.toRadians(startDeg.toDouble())).toFloat()
                    val y1 = topCy + ry * sin(Math.toRadians(startDeg.toDouble())).toFloat()
                    val x2 = cx + rx * cos(Math.toRadians(endDeg.toDouble())).toFloat()
                    val y2 = topCy + ry * sin(Math.toRadians(endDeg.toDouble())).toFloat()

                    // Interior sponge + buttercream + berry jam cut faces ONLY when this slice or its neighbor is separated
                    val isCut = s < slicesCutCount
                    if (isCut) {
                        drawCutFace(canvas, cx, topCy, x1, y1, cakeH, darker = false)
                        drawCutFace(canvas, cx, topCy, x2, y2, cakeH, darker = true)
                    }

                    // Curved cylindrical outer wall ONLY for front-facing arc portion [0..180]
                    drawCurvedOuterWallArc(canvas, cx, topCy, rx, ry, cakeH, startDeg, 60f)

                    // Top ganache wedge
                    rectTop.set(cx - rx, topCy - ry, cx + rx, topCy + ry)
                    canvas.drawArc(rectTop, startDeg, 60f, true, topPaint)

                    // Subtle golden selection highlight on cut slice
                    if (isCut) {
                        cutLinePaint.strokeWidth = if (s == selectedSliceIdx) 2.4f * d else 1.1f * d
                        cutLinePaint.color = if (s == selectedSliceIdx) Color.parseColor("#FDE047") else Color.argb(115, 245, 214, 123)
                        canvas.drawArc(rectTop, startDeg, 60f, true, cutLinePaint)
                    }

                    // Two cream rosettes per wedge
                    for (subR in 0..1) {
                        val rDeg = startDeg + if (subR == 0) 18f else 42f
                        val rRad = Math.toRadians(rDeg.toDouble())
                        drawRosette(canvas, cx + rx * 0.82f * cos(rRad).toFloat(), topCy + ry * 0.82f * sin(rRad).toFloat())
                    }
                    canvas.restore()
                }
            }

            // 3. Five Realistic 3D Striped Wax Candles + Gold Holders + Flickering Flames / Smoke Wisps
            val spread = rx * 0.66f
            val candleColors = intArrayOf(
                Color.parseColor("#FDE68A"), Color.parseColor("#F9A8D4"),
                Color.parseColor("#7DD3FC"), Color.parseColor("#F9A8D4"), Color.parseColor("#FDE68A")
            )
            for (i in 0 until 5) {
                val frac = (i - 2) / 2f
                val kx = cx + frac * spread
                val baseKy = topCy + abs(frac) * 7f * d - 4f * d
                val ch = 44f * d
                val cw = 8.4f * d

                // Metallic gold candle holder cup
                rectF.set(kx - cw * 0.72f, baseKy - 3.5f * d, kx + cw * 0.72f, baseKy + 2.5f * d)
                canvas.drawOval(rectF, holderPaint)

                // Striped 3D wax body
                candlePaint.color = candleColors[i]
                rectF.set(kx - cw * 0.5f, baseKy - ch, kx + cw * 0.5f, baseKy)
                canvas.drawRoundRect(rectF, 3.5f * d, 3.5f * d, candlePaint)
                for (st in 0..2) {
                    val syStripe = baseKy - ch * (0.25f + st * 0.25f)
                    canvas.drawLine(kx - cw * 0.44f, syStripe + 2f * d, kx + cw * 0.44f, syStripe - 3f * d, candleStripePaint)
                }

                // Wick
                cutLinePaint.color = Color.parseColor("#CBD5E1"); cutLinePaint.strokeWidth = 1.5f * d
                canvas.drawLine(kx, baseKy - ch, kx, baseKy - ch - 5.5f * d, cutLinePaint)

                if (candleLit[i]) {
                    val flick = sin((animTime * 13f + i * 1.7f).toDouble()).toFloat() * 2.2f * d
                    val fy = baseKy - ch - 14f * d
                    flamePaint.color = Color.argb(72, 253, 224, 71)
                    canvas.drawCircle(kx + flick * 0.3f, fy, 19f * d, flamePaint)
                    flamePaint.color = Color.parseColor("#F59E0B")
                    rectF.set(kx - 5.4f * d + flick * 0.3f, fy - 10f * d, kx + 5.4f * d + flick * 0.3f, fy + 8.5f * d)
                    canvas.drawOval(rectF, flamePaint)
                    flamePaint.color = Color.parseColor("#FEF9C3")
                    rectF.set(kx - 2.7f * d + flick * 0.2f, fy - 4.5f * d, kx + 2.7f * d + flick * 0.2f, fy + 5.5f * d)
                    canvas.drawOval(rectF, flamePaint)
                } else if (candleSmoke[i] in 0.01f..0.99f) {
                    val sm = candleSmoke[i]
                    val a = ((1f - sm) * 150f).toInt().coerceIn(0, 150)
                    smokePaint.color = Color.argb(a, 226, 232, 240)
                    val sy = baseKy - ch - 8f * d - sm * 36f * d
                    val sx = kx + sin((sm * 8f + i).toDouble()).toFloat() * 7.5f * d
                    canvas.drawCircle(sx, sy, (3.2f + sm * 5.8f) * d, smokePaint)
                }
            }

            // 4. Shimmering Silver-Gold Cake Knife (Appears once candles are blown out!)
            if (allCandlesOut() && slicesCutCount < 6) {
                val kx = if (knifeDragging) knifeX else (cx + rx * 0.84f + sin(animTime * 2.8f).toFloat() * 5.5f * d)
                val ky = if (knifeDragging) knifeY else (topCy - 52f * d + cos(animTime * 2.8f).toFloat() * 4.5f * d)
                canvas.save()
                canvas.translate(kx, ky)
                canvas.rotate(if (knifeDragging) -16f else -28f)
                knifePath.reset()
                knifePath.moveTo(-60f * d, 0f)
                knifePath.quadTo(-20f * d, -10.5f * d, 16f * d, -6f * d)
                knifePath.lineTo(16f * d, 6f * d)
                knifePath.lineTo(-60f * d, 4f * d)
                knifePath.close()
                canvas.drawPath(knifePath, knifeBladePaint)
                rectF.set(16f * d, -5.8f * d, 56f * d, 5.8f * d)
                canvas.drawRoundRect(rectF, 5f * d, 5f * d, knifeHandlePaint)
                canvas.drawRoundRect(rectF, 5f * d, 5f * d, knifeGoldPaint)
                canvas.restore()
            }

            // 5. Celebratory Sparkles
            for (i in 0 until spMax) {
                val lf = spLife[i]
                if (lf <= 0f) continue
                val a = (255f * (lf / 1.1f).coerceIn(0f, 1f)).toInt()
                val col = spCol[i]
                sparkPaint.color = Color.argb(a, Color.red(col), Color.green(col), Color.blue(col))
                canvas.drawCircle(spX[i], spY[i], 2.6f * d, sparkPaint)
            }

            val hintTxt = when {
                !allCandlesOut() -> "Swipe across the candles to blow them out"
                slicesCutCount == 0 -> "Drag knife down across the cake to cut together"
                slicesCutCount < 6 -> "Keep slicing (${slicesCutCount}/6) • Tap any cut slice to share"
                else -> "All 6/6 slices cut! Tap any slice to share in chat"
            }
            canvas.drawText(hintTxt, cx, topCy + cakeH + ry * 1.72f, hintPaint)
        }
    }

    // ================= MAIN 4-ACT LIVE SHOW DIALOG (CLEAN STORIES-STYLE SIDE-SCREEN TAP NAV!) =================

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

        val showDlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        showDlg.setCancelable(false)

        val root = FrameLayout(activity).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#040712"))
        }

        val stageHost = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        root.addView(stageHost)

        val audioCtrl = BirthdaySoftAudioController(activity.applicationContext, cfg.songStreamUrl, cfg.beatDropSec)
        var showActive = true
        var memoryCommitted = false
        var slicesCutFinal = 0
        var sharedSlicesFinal = 0
        var currentCakeView: BirthdayCoopCakeView? = null
        var coopStatusPill: TextView? = null
        var coopBannerTv: TextView? = null
        var activeStageIdx = 0 // 0=Countdown, 1=Fireworks, 2=GiftCard, 3=Cake
        var activeCountdownAnim: ValueAnimator? = null
        var activeFireworksNextTask: Runnable? = null
        var activeFireworksView: BirthdayFireworksCanvasView? = null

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

        // Ultra-Clean Instagram/WhatsApp Stories Top Bar: 4 Hairline Progress Bars + Discreet Mute & Close (ZERO clunky pills!)
        val topContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(36), dp(12), dp(6))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)
        }
        val progressRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3)).apply { bottomMargin = dp(10) }
        }
        val progressSegViews = Array(4) { idx ->
            View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(3), 1f).apply {
                    if (idx < 3) marginEnd = dp(5)
                }
                background = GradientDrawable().apply {
                    cornerRadius = dp(2).toFloat()
                    setColor(Color.argb(72, 255, 255, 255))
                }
            }
        }
        for (sv in progressSegViews) progressRow.addView(sv)
        topContainer.addView(progressRow)

        fun syncStoryProgressBars(stageIdx: Int) {
            for (i in 0..3) {
                val col = when {
                    i < stageIdx -> Color.argb(235, 253, 224, 71)
                    i == stageIdx -> Color.WHITE
                    else -> Color.argb(64, 255, 255, 255)
                }
                (progressSegViews[i].background as? GradientDrawable)?.setColor(col)
            }
        }

        val miniControlsRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val tvSubtleTag = TextView(activity).apply {
            text = if (payload.isPreview) "Preview  •  Tap sides" else "Live Together  •  Tap sides"
            setTextColor(Color.argb(175, 226, 232, 240))
            textSize = 10.6f; setTypeface(null, Typeface.BOLD)
            setPadding(dp(4), 0, 0, 0)
        }
        val btnMute = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(8) }
            setPadding(dp(7), dp(7), dp(7), dp(7))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(95, 10, 14, 24))
            }
            setImageDrawable(FzGlyph("volume", Color.WHITE))
            setOnClickListener {
                val next = !audioCtrl.isMuted()
                audioCtrl.setMuted(next)
                setImageDrawable(FzGlyph(if (next) "volume_off" else "volume", if (next) Color.parseColor("#94A3B8") else Color.WHITE))
            }
        }
        val btnCloseX = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
            setPadding(dp(7), dp(7), dp(7), dp(7))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(95, 10, 14, 24))
            }
            setImageDrawable(FzGlyph("close", Color.WHITE))
        }
        miniControlsRow.addView(tvSubtleTag)
        miniControlsRow.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        miniControlsRow.addView(btnMute)
        miniControlsRow.addView(btnCloseX)
        topContainer.addView(miniControlsRow)

        val coopListener: (CoopSyncEvent) -> Unit = { ev ->
            if (showActive && ev.sessionId == payload.sessionId) {
                when (ev.action) {
                    "CANDLE" -> {
                        currentCakeView?.extinguishCandleExternal(ev.index)
                        coopBannerTv?.let { tv ->
                            tv.text = "${ev.actorName} blew out a candle ✨"
                            tv.visibility = View.VISIBLE
                        }
                    }
                    "SLICE" -> {
                        currentCakeView?.applyRemoteSlice(ev.index)
                        slicesCutFinal = currentCakeView?.slicesCutCount ?: slicesCutFinal
                        coopStatusPill?.text = "Cut Together • $slicesCutFinal/6 Slices"
                        coopBannerTv?.let { tv ->
                            tv.text = "${ev.actorName} sliced piece #${ev.index + 1} 🎂"
                            tv.visibility = View.VISIBLE
                        }
                    }
                    "SHARE_SLICE" -> {
                        sharedSlicesFinal++
                        coopBannerTv?.let { tv ->
                            tv.text = "${ev.actorName} shared slice #${ev.index + 1} with you!"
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
        }

        fun finishAndDismiss(commitMemory: Boolean) {
            if (!showActive) return
            showActive = false
            stopStageTimers()
            activeCoopListeners.remove(coopListener)
            audioCtrl.release()
            applyChatBlur(0f)
            if (commitMemory && !memoryCommitted) {
                memoryCommitted = true
                commitAnnualMemoryCard(activity, friend, payload, slicesCutFinal, sharedSlicesFinal)
            }
            root.animate().alpha(0f).setDuration(240L).withEndAction {
                try { showDlg.dismiss() } catch (_: Throwable) {}
            }.start()
        }
        btnCloseX.setOnClickListener { finishAndDismiss(commitMemory = (activeStageIdx >= 3)) }

        lateinit var goToStage: (Int) -> Unit

        // ---- ACT 4: LIVE CO-OP 6-SLICE CAKE STAGE ----
        fun enterCakeStage() {
            if (!showActive) return
            stopStageTimers()
            activeStageIdx = 3
            syncStoryProgressBars(3)
            stageHost.removeAllViews()

            val cakeWrap = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#FF0B1022"), Color.parseColor("#FF060814"), Color.parseColor("#FF04060E"))
                )
                setPadding(dp(16), dp(88), dp(16), dp(26))
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                alpha = 0f
            }

            cakeWrap.addView(TextView(activity).apply {
                text = "CUT TOGETHER • ${cfg.partnerName.uppercase(Locale.ENGLISH)}"
                setTextColor(Color.parseColor("#F5D67B")); textSize = 11.4f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.16f
                gravity = Gravity.CENTER
            })

            val pill = TextView(activity).apply {
                text = "Step 1: Blow Out Candles Together"
                setTextColor(Color.WHITE); textSize = 15.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(0, dp(4), 0, dp(4))
            }
            coopStatusPill = pill
            cakeWrap.addView(pill)

            val banner = TextView(activity).apply {
                text = ""
                setTextColor(Color.parseColor("#7DD3FC")); textSize = 11.6f; setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                visibility = View.INVISIBLE
                setPadding(dp(12), dp(3), dp(12), dp(3))
            }
            coopBannerTv = banner
            cakeWrap.addView(banner)

            lateinit var btnPrimaryCake: TextView
            lateinit var btnShareSlice: TextView
            var lastTappedSlice = 0

            val cakeView = BirthdayCoopCakeView(
                ctx = activity,
                partnerName = cfg.partnerName,
                onCandleBlown = { idx ->
                    broadcastCoopAction(activity, friend.uid, payload.sessionId, "CANDLE", idx, payload.isPreview)
                    if (currentCakeView?.allCandlesOut() == true) {
                        pill.text = "Step 2: Slice Cake Together (0/6)"
                        btnPrimaryCake.text = "Slice Piece #1"
                    }
                },
                onSliceCut = { sliceIdx ->
                    slicesCutFinal = currentCakeView?.slicesCutCount ?: (sliceIdx + 1)
                    lastTappedSlice = sliceIdx
                    broadcastCoopAction(activity, friend.uid, payload.sessionId, "SLICE", sliceIdx, payload.isPreview)
                    pill.text = "Cut Together • $slicesCutFinal/6 Slices"
                    btnShareSlice.visibility = View.VISIBLE
                    btnShareSlice.text = "Share Slice #${sliceIdx + 1}"
                    if (slicesCutFinal >= 6) {
                        btnPrimaryCake.text = if (payload.isPreview) "End Preview" else "Save Birthday Memory ✨"
                    } else {
                        btnPrimaryCake.text = "Slice Piece #${slicesCutFinal + 1}"
                    }
                },
                onSliceTapped = { sliceIdx ->
                    lastTappedSlice = sliceIdx
                    btnShareSlice.visibility = View.VISIBLE
                    btnShareSlice.text = "Share Slice #${sliceIdx + 1}"
                    banner.text = "Selected Slice #${sliceIdx + 1} — tap Share Slice!"
                    banner.visibility = View.VISIBLE
                }
            ).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            currentCakeView = cakeView
            cakeWrap.addView(cakeView)

            val btnRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(8)
                }
            }

            btnShareSlice = TextView(activity).apply {
                text = "Share Slice #1"
                setTextColor(Color.parseColor("#FDE68A")); textSize = 12.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(Color.parseColor("#22F5D67B"))
                    setStroke(dp(1), Color.parseColor("#88F5D67B"))
                }
                setPadding(dp(16), dp(12), dp(16), dp(12))
                visibility = View.GONE
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(10) }
                setOnClickListener {
                    sharedSlicesFinal++
                    broadcastCoopAction(activity, friend.uid, payload.sessionId, "SHARE_SLICE", lastTappedSlice, payload.isPreview)
                    if (!payload.isPreview) {
                        NovaChatEngine.sendDirectMessageToFriend(
                            ctx = activity,
                            friend = friend,
                            text = "Shared Birthday Cake Slice #${lastTappedSlice + 1} with you! 🎂✨"
                        )
                    }
                    banner.text = "Shared Slice #${lastTappedSlice + 1} in chat! ✨"
                    banner.visibility = View.VISIBLE
                }
            }

            btnPrimaryCake = TextView(activity).apply {
                text = "Blow All Candles"
                setTextColor(Color.parseColor("#0B0F1A")); textSize = 13.4f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"))
                ).apply { cornerRadius = dp(18).toFloat() }
                setPadding(dp(20), dp(12), dp(20), dp(12))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    val cv = currentCakeView ?: return@setOnClickListener
                    when {
                        !cv.allCandlesOut() -> cv.extinguishAllCandlesLocal()
                        cv.slicesCutCount < 6 -> cv.cutNextSliceLocal()
                        else -> finishAndDismiss(commitMemory = true)
                    }
                }
            }
            btnRow.addView(btnShareSlice)
            btnRow.addView(btnPrimaryCake)
            cakeWrap.addView(btnRow)

            stageHost.addView(cakeWrap)
            cakeWrap.animate().alpha(1f).setDuration(320L).start()
        }

        // ---- ACT 3: PRO 3D TANGIBLE LUXURY GIFT CARD STAGE ----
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
                primaryCtaLabel = "Bring Out the Cake →",
                onPrimaryCta = { goToStage(3) }
            )
            // Make backdrop fully opaque so screen behind NEVER bleeds through!
            wrap.setBackgroundColor(Color.parseColor("#FF060914"))
            stageHost.addView(wrap)
        }

        // ---- ACT 2: BEAT-DROP 10-SECOND PRO FIREWORKS & GLOWING NAME STAGE ----
        fun enterFireworksStage() {
            if (!showActive) return
            stopStageTimers()
            activeStageIdx = 1
            syncStoryProgressBars(1)
            stageHost.removeAllViews()
            applyChatBlur(0f)

            val fwView = BirthdayFireworksCanvasView(
                ctx = activity,
                line1 = cfg.skyLine1.ifBlank { "HAPPY BIRTHDAY" },
                line2 = cfg.skyLine2.ifBlank { cfg.partnerName }
            ).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            }
            activeFireworksView = fwView
            stageHost.addView(fwView)
            fwView.startShow()

            val nextRunnable = Runnable {
                if (!showActive || activeStageIdx != 1) return@Runnable
                goToStage(2)
            }
            activeFireworksNextTask = nextRunnable
            mainHandler.postDelayed(nextRunnable, 10_200L)
        }

        // ---- ACT 1: PRO ORBITAL 10s COUNTDOWN ----
        fun enterCountdownStage() {
            if (!showActive) return
            stopStageTimers()
            activeStageIdx = 0
            syncStoryProgressBars(0)
            stageHost.removeAllViews()

            val countdownView = BirthdayOrbitalCountdownView(activity, cfg.partnerName, cfg.songTitle).apply {
                setBackgroundColor(Color.parseColor("#FF050814"))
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
            when {
                targetIdx <= 0 -> enterCountdownStage()
                targetIdx == 1 -> enterFireworksStage()
                targetIdx == 2 -> enterGiftCardStage()
                targetIdx == 3 -> enterCakeStage()
                else -> finishAndDismiss(commitMemory = true)
            }
        }

        // SIDE-SCREEN CLICK NAVIGATION ZONES (Instagram / WhatsApp Stories Style: Left = Previous, Right = Next!)
        val leftTapZone = View(activity).apply {
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(dp(58), FrameLayout.LayoutParams.MATCH_PARENT, Gravity.START).apply {
                topMargin = dp(84); bottomMargin = dp(96)
            }
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                if (activeStageIdx > 0) goToStage(activeStageIdx - 1)
                else goToStage(0)
            }
        }
        val rightTapZone = View(activity).apply {
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(dp(58), FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END).apply {
                topMargin = dp(84); bottomMargin = dp(96)
            }
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                goToStage(activeStageIdx + 1)
            }
        }
        // On Countdown & Fireworks (no interactive center widget), tap anywhere left/right half to switch smoothly!
        stageHost.setOnTouchListener { v, ev ->
            if (activeStageIdx <= 1 && ev.actionMasked == MotionEvent.ACTION_UP) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                if (ev.x < v.width * 0.34f) {
                    if (activeStageIdx > 0) goToStage(activeStageIdx - 1) else goToStage(0)
                } else {
                    goToStage(activeStageIdx + 1)
                }
                true
            } else false
        }

        root.addView(leftTapZone)
        root.addView(rightTapZone)
        root.addView(topContainer)

        showDlg.setContentView(root)
        showDlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.parseColor("#040712")))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            statusBarColor = Color.parseColor("#040712")
            navigationBarColor = Color.parseColor("#040712")
        }
        showDlg.setOnDismissListener {
            showActive = false
            stopStageTimers()
            activeCoopListeners.remove(coopListener)
            audioCtrl.release()
            applyChatBlur(0f)
        }
        showDlg.show()
        audioCtrl.start()
        goToStage(0)
    }

    // ================= TANGIBLE 3D LUXURY GIFT CARD BUILDER (REUSED FOR SHOW + MEMORY VIEWER) =================

    @SuppressLint("SetTextI18n")
    private fun buildLuxuryGiftCardStage(
        activity: Activity,
        cfg: BirthdaySurpriseConfig,
        year: Int,
        primaryCtaLabel: String,
        onPrimaryCta: () -> Unit,
        startUnsealed: Boolean = false
    ): FrameLayout {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val (bgCols, accentCol, rimCol) = when (cfg.cardTheme) {
            "ROSE_VELVET" -> Triple(
                intArrayOf(Color.parseColor("#2B101C"), Color.parseColor("#180A12"), Color.parseColor("#0D060B")),
                Color.parseColor("#F9A8D4"), Color.parseColor("#F472B6")
            )
            "MIDNIGHT_SAPPHIRE" -> Triple(
                intArrayOf(Color.parseColor("#0D1E3D"), Color.parseColor("#081226"), Color.parseColor("#050A17")),
                Color.parseColor("#7DD3FC"), Color.parseColor("#38BDF8")
            )
            else -> Triple(
                intArrayOf(Color.parseColor("#1F1A11"), Color.parseColor("#12100C"), Color.parseColor("#09090B")),
                Color.parseColor("#FDE68A"), Color.parseColor("#D4AF37")
            )
        }

        val outer = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#EC050812"))
            alpha = 0f
        }

        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(22), dp(82), dp(22), dp(28))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }

        val topCaption = TextView(activity).apply {
            text = if (startUnsealed) "ANNUAL BIRTHDAY KEEPSAKE • $year" else "A PERSONAL GIFT CARD FOR YOU"
            setTextColor(accentCol); textSize = 10.8f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.20f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(18) }
        }
        col.addView(topCaption)

        // 3D Flippable Tangible Gift Card Container
        val cardFrame = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(338)).apply { bottomMargin = dp(18) }
            cameraDistance = 9000f * d
        }

        // FRONT FACE (Gold-Foil Luxury Gift Card)
        val frontCard = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, bgCols).apply {
                cornerRadius = dp(24).toFloat()
                setStroke((1.8f * d).toInt(), rimCol)
            }
            elevation = dp(12).toFloat()
        }

        // Inner Gold Filigree Frame
        val innerBorder = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.TRANSPARENT)
                setStroke(dp(1), Color.argb(90, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
            }
            setPadding(dp(20), dp(20), dp(20), dp(18))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT).apply {
                setMargins(dp(10), dp(10), dp(10), dp(10))
            }
        }

        val headRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        headRow.addView(TextView(activity).apply {
            text = "✦  GIFT CARD  •  $year"
            setTextColor(accentCol); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.16f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        headRow.addView(TextView(activity).apply {
            text = formatBirthdayDate(cfg.day, cfg.month).uppercase(Locale.ENGLISH)
            setTextColor(Color.argb(200, 255, 255, 255)); textSize = 10f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.argb(35, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
            }
            setPadding(dp(8), dp(3), dp(8), dp(3))
        })
        innerBorder.addView(headRow)

        innerBorder.addView(TextView(activity).apply {
            text = cfg.cardTitle.ifBlank { "Happy Birthday" }
            setTextColor(accentCol); textSize = 26f
            typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(18); bottomMargin = dp(6)
            }
        })

        innerBorder.addView(TextView(activity).apply {
            text = "FOR ${cfg.partnerName.uppercase(Locale.ENGLISH)}"
            setTextColor(Color.argb(215, 226, 232, 240)); textSize = 11f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.22f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(14)
            }
        })

        // Delicate gold divider
        innerBorder.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(72), dp(1)).apply { bottomMargin = dp(14) }
            setBackgroundColor(Color.argb(135, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
        })

        val msgScroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        msgScroll.addView(TextView(activity).apply {
            text = cfg.cardMessage
            setTextColor(Color.parseColor("#F1F5F9")); textSize = 14.5f; gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1.18f)
            typeface = Typeface.create("serif", Typeface.NORMAL)
        })
        innerBorder.addView(msgScroll)

        innerBorder.addView(TextView(activity).apply {
            text = "— ${cfg.cardFrom.ifBlank { "With Love" }}"
            setTextColor(accentCol); textSize = 13.4f; typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        })
        frontCard.addView(innerBorder)

        // BACK FACE (Keepsake Seal Plaque)
        val backCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            background = GradientDrawable(GradientDrawable.Orientation.BL_TR, bgCols).apply {
                cornerRadius = dp(24).toFloat()
                setStroke((1.8f * d).toInt(), rimCol)
            }
            setPadding(dp(26), dp(26), dp(26), dp(26))
            visibility = View.GONE
            rotationY = -180f
        }
        backCard.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { bottomMargin = dp(12) }
            setImageDrawable(FzGlyph("gift", accentCol))
        })
        backCard.addView(TextView(activity).apply {
            text = "NOVAPULSE KEEPSAKE"
            setTextColor(accentCol); textSize = 12f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.22f
            gravity = Gravity.CENTER
        })
        backCard.addView(TextView(activity).apply {
            text = "${cfg.partnerName}'s Birthday\n${formatBirthdayDate(cfg.day, cfg.month)}, $year"
            setTextColor(Color.WHITE); textSize = 17f; typeface = Typeface.create("serif", Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(10))
        })
        if (cfg.songTitle.isNotBlank()) {
            backCard.addView(TextView(activity).apply {
                text = "♪ Soundtrack: ${cfg.songTitle}"
                setTextColor(Color.parseColor("#CBD5E1")); textSize = 12.2f; gravity = Gravity.CENTER
            })
        }
        backCard.addView(TextView(activity).apply {
            text = "Saved permanently in chat • Repeats every year"
            setTextColor(Color.parseColor("#94A3B8")); textSize = 11f; gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, 0)
        })

        // SATIN RIBBON + 3D WAX SEAL OVERLAY (Unties smoothly on tap!)
        val ribbonOverlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, bgCols).apply {
                cornerRadius = dp(24).toFloat()
                setStroke((2f * d).toInt(), rimCol)
            }
            visibility = if (startUnsealed) View.GONE else View.VISIBLE
        }
        val ribH = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(26), Gravity.CENTER_VERTICAL)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.argb(230, Color.red(rimCol), Color.green(rimCol), Color.blue(rimCol)), accentCol, rimCol)
            )
        }
        val ribV = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(26), FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER_HORIZONTAL)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.argb(230, Color.red(rimCol), Color.green(rimCol), Color.blue(rimCol)), accentCol, rimCol)
            )
        }
        val waxSeal = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(dp(112), dp(112), Gravity.CENTER)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FDE68A"), Color.parseColor("#D4AF37"), Color.parseColor("#926517"))
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(3), Color.parseColor("#FFFBEB"))
            }
            elevation = dp(10).toFloat()
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
                setImageDrawable(FzGlyph("gift", Color.parseColor("#1C1408")))
            })
            addView(TextView(activity).apply {
                text = "TAP TO\nUNSEAL"
                setTextColor(Color.parseColor("#1C1408")); textSize = 9.5f; setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER; letterSpacing = 0.08f
                setPadding(0, dp(3), 0, 0)
            })
        }
        ribbonOverlay.addView(ribH)
        ribbonOverlay.addView(ribV)
        ribbonOverlay.addView(waxSeal)

        cardFrame.addView(frontCard)
        cardFrame.addView(backCard)
        cardFrame.addView(ribbonOverlay)
        col.addView(cardFrame)

        // Action Buttons Row (Flip + Primary CTA)
        val actRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            visibility = if (startUnsealed) View.VISIBLE else View.INVISIBLE
        }
        var showingBack = false
        val btnFlip = TextView(activity).apply {
            text = "↻ Flip Card"
            setTextColor(accentCol); textSize = 12.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.argb(32, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
                setStroke(dp(1), Color.argb(110, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
            }
            setPadding(dp(16), dp(12), dp(16), dp(12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(10) }
            setOnClickListener {
                val outV = if (showingBack) backCard else frontCard
                val inV = if (showingBack) frontCard else backCard
                showingBack = !showingBack
                outV.animate().rotationY(90f).setDuration(180L).withEndAction {
                    outV.visibility = View.GONE
                    inV.rotationY = -90f
                    inV.visibility = View.VISIBLE
                    inV.animate().rotationY(0f).setDuration(200L).setInterpolator(DecelerateInterpolator()).start()
                }.start()
            }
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
            setOnClickListener { onPrimaryCta() }
        }
        actRow.addView(btnFlip)
        actRow.addView(btnCta)
        col.addView(actRow)

        ribbonOverlay.setOnClickListener {
            ribbonOverlay.isClickable = false
            try { ribbonOverlay.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) } catch (_: Throwable) {}
            waxSeal.animate().scaleX(1.35f).scaleY(1.35f).alpha(0f).setDuration(260L).start()
            ribH.animate().translationX(dp(360).toFloat()).alpha(0f).setDuration(360L).start()
            ribV.animate().translationY(-dp(360).toFloat()).alpha(0f).setDuration(360L).start()
            ribbonOverlay.animate().alpha(0f).setDuration(380L).withEndAction {
                ribbonOverlay.visibility = View.GONE
                actRow.visibility = View.VISIBLE
                actRow.alpha = 0f
                actRow.animate().alpha(1f).setDuration(300L).start()
            }.start()
        }

        outer.addView(col)
        outer.animate().alpha(1f).setDuration(380L).start()
        return outer
    }

    // ================= IN-CHAT ANNUAL BIRTHDAY MEMORY CARD RENDERER =================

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

        val accent = when (cardTheme) {
            "ROSE_VELVET" -> Color.parseColor("#F472B6")
            "MIDNIGHT_SAPPHIRE" -> Color.parseColor("#38BDF8")
            else -> Color.parseColor("#F5D67B")
        }

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                if (isLight) intArrayOf(Color.parseColor("#FFFDF7"), Color.parseColor("#FEF3C7"))
                else intArrayOf(Color.parseColor("#211A10"), Color.parseColor("#11131C"))
            ).apply {
                cornerRadius = dp(18).toFloat()
                setStroke((1.4f * d).toInt(), accent)
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                (activity.resources.displayMetrics.widthPixels * 0.74f).toInt().coerceIn(dp(230), dp(305)),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val topRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        topRow.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(7) }
            setImageDrawable(FzGlyph("gift", accent))
        })
        topRow.addView(TextView(activity).apply {
            text = "BIRTHDAY MEMORY • $year"
            setTextColor(accent); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        topRow.addView(TextView(activity).apply {
            text = formatBirthdayDate(day, month)
            setTextColor(if (isLight) Color.parseColor("#78350F") else Color.parseColor("#CBD5E1"))
            textSize = 10f; setTypeface(null, Typeface.BOLD)
        })
        card.addView(topRow)

        card.addView(TextView(activity).apply {
            text = "$cardTitle, $partnerName"
            typeface = chatTypeface
            setTextColor(if (isLight) Color.parseColor("#1C1917") else Color.WHITE)
            textSize = 15.8f; setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(7), 0, dp(3))
        })

        card.addView(TextView(activity).apply {
            text = cardMsg
            typeface = chatTypeface
            setTextColor(if (isLight) Color.parseColor("#44403C") else Color.parseColor("#CBD5E1"))
            textSize = 12.6f; maxLines = 3; ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(dp(2).toFloat(), 1.12f)
        })

        if (songTitle.isNotBlank()) {
            card.addView(TextView(activity).apply {
                text = "♪ $songTitle"
                setTextColor(if (isLight) Color.parseColor("#92400E") else Color.parseColor("#93C5FD"))
                textSize = 10.8f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(5), 0, 0)
            })
        }

        // Dedicated interactive CTA button (never overwritten by outer wireBubbleTapAndLongPress!)
        val btnOpenCard = TextView(activity).apply {
            text = "Open Gift Card ›"
            setTextColor(Color.parseColor("#0B0F1A")); textSize = 12.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(accent, Color.parseColor("#D4AF37"))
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
                    songTitle = songTitle
                )
                openMemoryKeepsakeViewer(activity, cfg, year)
            }
        }
        card.addView(btnOpenCard)
        return card
    }

    private fun openMemoryKeepsakeViewer(activity: Activity, cfg: BirthdaySurpriseConfig, year: Int) {
        val dlg = Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen)
        val stage = buildLuxuryGiftCardStage(
            activity = activity,
            cfg = cfg,
            year = year,
            primaryCtaLabel = "Close Keepsake",
            onPrimaryCta = { try { dlg.dismiss() } catch (_: Throwable) {} },
            startUnsealed = true
        )
        dlg.setContentView(stage)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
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
        val etSky2 = makeInput("Fireworks Sky Line 2 (e.g. Partner Name / Wish)", existing?.skyLine2 ?: friend.name.uppercase(Locale.ENGLISH))
        body.addView(etPartnerName); body.addView(etSky1); body.addView(etSky2)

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
                    val ctrl = BirthdaySoftAudioController(activity.applicationContext, selSongStream, selBeatDrop)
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
            lastCelebratedYear = existing?.lastCelebratedYear ?: 0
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
