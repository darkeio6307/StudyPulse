package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.SpannableStringBuilder
import android.text.style.ImageSpan
import android.util.LruCache
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.provider.OpenableColumns
import android.text.style.BackgroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.TypefaceSpan
import android.view.ViewTreeObserver
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import androidx.core.content.FileProvider
import android.text.SpannableString
import android.text.Spanned
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.Random
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/**
 * NovaFriendZone v2.1 — VVIP Social Music Engine + Local-First Chat + Ephemeral Bridge (Build-Verified)
 * - Physical Draggable Bottom Sheets (pull handle UP to expand, DOWN to dismiss!)
 * - Search-First Add Friend Flow: Search by Name OR 5-digit ID -> [ Profile  (View Eye)  (Send Request) ]
 * - 1-Tap Copy User ID Chip on Search Results, Requests, Friends List, Profile Sheet & Header!
 * - Real-time Friend Requests (Incoming + Sent) & Live Friends List with instant state updates
 * - Pure GPU scaleX/scaleY springs (zero offscreen .alpha() FBO lag!)
 */
object NovaFriendZone {

    private const val PREFS_NAME = "novapulse_friend_zone_v1"
    private const val INVITE_CHANNEL_ID = "novapulse_room_invites_v1"
    private const val CHAT_CHANNEL_ID = "novapulse_friend_chat_v1"
    private const val CHAT_NOTIF_STACK_PREFS = "novapulse_chat_notif_stack_v1"
    private const val CHAT_PUSH_ENDPOINT = "https://getnovapulse.vercel.app/api/chat-push"
    private const val CHAT_PUSH_SECRET = "novapulse_chat_v1_secret"
    private const val CLOUDINARY_CLOUD_NAME = "omwo2g8n"
    private const val CLOUDINARY_UPLOAD_PRESET = "Novapulse"
    private const val CLOUDINARY_DELETE_ENDPOINT = "https://getnovapulse.vercel.app/api/delete-media"
    private const val CHAT_MEDIA_MAX_BYTES = 50L * 1024L * 1024L
    private const val CHAT_IMAGE_COMPRESS_THRESHOLD_BYTES = 10L * 1024L * 1024L
    private const val CHAT_RAW_FILE_MAX_BYTES = 10L * 1024L * 1024L
    private const val CHAT_MEDIA_MAX_SELECT = 5
    private const val CHAT_MEDIA_AUTO_DELETE_DELAY_MS = 10L * 60_000L
    private const val DIRECTORY_CACHE_TTL_MS = 25_000L

    data class FriendProfile(
        val uid: String,
        val friendCode: String,
        val name: String,
        val photoUrl: String,
        val primaryLang: String,
        val mood: String,
        val topArtists: String,
        val nowPlayingId: String,
        val nowPlayingTitle: String,
        val nowPlayingArtist: String,
        val nowPlayingArt: String,
        val isPlaying: Boolean,
        val roomCode: String,
        val roomName: String,
        val lastSeenMs: Long,
        val planTier: String = "free",
        val specialTag: String = "",
        val authUid: String = "",
        val isOnline: Boolean = true
    ) {
        fun isRecentlyOnline(): Boolean = isOnline && lastSeenMs > 0L && (System.currentTimeMillis() - lastSeenMs) < 3L * 60_000L
        fun isActivelyListening(): Boolean = isOnline && isPlaying && nowPlayingTitle.isNotBlank() && isRecentlyOnline()
    }

    data class FriendRequestItem(
        val uid: String,
        val code: String,
        val name: String,
        val photoUrl: String,
        val ts: Long
    )

    data class RoomInviteItem(
        val id: String,
        val fromUid: String,
        val fromName: String,
        val fromCode: String,
        val roomCode: String,
        val roomName: String,
        val ts: Long
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExec = Executors.newSingleThreadExecutor()

    @Volatile private var initialized = false
    @Volatile private var appCtx: Context? = null
    @Volatile private var listenersAttached = false
    @Volatile private var listenersUid: String = ""

    @Volatile private var directoryCache: List<FriendProfile> = emptyList()
    @Volatile private var directoryCacheTs: Long = 0L

    data class BlockedUserItem(
        val uid: String,
        val code: String,
        val name: String,
        val ts: Long
    )

    private val friendUids = ConcurrentHashMap.newKeySet<String>()
    private val friendProfiles = ConcurrentHashMap<String, FriendProfile>()
    private val blockedUsers = ConcurrentHashMap<String, BlockedUserItem>()
    private val observedFriendProfiles = ConcurrentHashMap.newKeySet<String>()
    private val incomingRequests = ConcurrentHashMap<String, FriendRequestItem>()
    private val sentRequests = ConcurrentHashMap<String, FriendRequestItem>()
    private val roomInvites = ConcurrentHashMap<String, RoomInviteItem>()
    private val notifiedInviteIds = ConcurrentHashMap.newKeySet<String>()
    private val notifiedFriendReqIds = ConcurrentHashMap.newKeySet<String>()
    private val activeFriendListeners = CopyOnWriteArrayList<Pair<DatabaseReference, ValueEventListener>>()

    private val badgeListeners = LinkedHashSet<() -> Unit>()
    private var uiRefreshCallback: (() -> Unit)? = null
    @Volatile private var friendZonePendingRefresh: Boolean = false
    private var overlayBackHandler: (() -> Boolean)? = null
    private var lastPushedPresenceKey = ""
    @Volatile private var lastPushedPresenceAtMs = 0L
    @Volatile private var isAppInForeground: Boolean = true
    @Volatile private var onDisconnectArmedUid: String = ""
    @Volatile private var activeChatOnForegroundResume: (() -> Unit)? = null
    @Volatile private var hiddenChatsUnlockedSession: Boolean = false
    private val mediaIoExec = Executors.newFixedThreadPool(2)
    private val mediaTransferProgress = ConcurrentHashMap<String, Int>()
    private val mediaTransferLabel = ConcurrentHashMap<String, String>()
    private val mediaTransferErrors = ConcurrentHashMap<String, String>()
    private val mediaProgressListeners = CopyOnWriteArrayList<(String, Int, String) -> Unit>()
    private val chatFontCache = ConcurrentHashMap<String, Typeface>()
    private val chatFontChangeListeners = CopyOnWriteArrayList<(String, String) -> Unit>()
    private val chatScreenshotListeners = CopyOnWriteArrayList<(String, Boolean) -> Unit>()
    private val pendingChatFileWrites = ConcurrentHashMap<String, Boolean>()
    private var lastFriendsCacheSaveMs = 0L

    private fun dispatchMediaProgressInPlace(msgId: String, pct: Int, subLabel: String) {
        mediaTransferProgress[msgId] = pct
        mediaTransferLabel[msgId] = subLabel
        mainHandler.post {
            for (l in mediaProgressListeners) {
                try { l.invoke(msgId, pct, subLabel) } catch (_: Throwable) {}
            }
        }
    }
    @Volatile private var mediaPickerLauncherHook: ((Array<String>) -> Unit)? = null
    @Volatile private var pendingMediaPickerTarget: Pair<FriendProfile, ((List<Uri>) -> Unit)>? = null
    private val profileChangeListeners = CopyOnWriteArrayList<(String) -> Unit>()

    fun setChatMediaPickerTrigger(trigger: ((Array<String>) -> Unit)?) {
        mediaPickerLauncherHook = trigger
    }

    fun deliverPickedChatMediaUris(ctx: Context, uris: List<Uri>) {
        val target = pendingMediaPickerTarget ?: return
        pendingMediaPickerTarget = null
        val capped = if (uris.size > CHAT_MEDIA_MAX_SELECT) {
            mainHandler.post {
                Toast.makeText(ctx, "Max $CHAT_MEDIA_MAX_SELECT files at once — sending first $CHAT_MEDIA_MAX_SELECT", Toast.LENGTH_LONG).show()
            }
            uris.take(CHAT_MEDIA_MAX_SELECT)
        } else uris
        mainHandler.post { target.second.invoke(capped) }
    }

    private fun isChatActivelyVisible(fKey: String): Boolean =
        isAppInForeground && activeOpenChatFriendUid == fKey

    fun onAppForegroundChanged(ctx: Context, foreground: Boolean) {
        isAppInForeground = foreground
        if (foreground) {
            appCtx = ctx.applicationContext
            if (activeOpenChatFriendUid.isNotBlank()) {
                mainHandler.post { activeChatOnForegroundResume?.invoke() }
            }
            pushMyProfileAndPresence(ctx, force = false)
            processPendingMediaDeletesAsync(ctx)
        } else {
            if (hiddenChatsUnlockedSession) {
                hiddenChatsUnlockedSession = false
                scheduleUiNotify()
            }
        }
    }

    fun onAppStopped(ctx: Context) {
        isAppInForeground = false
        if (hiddenChatsUnlockedSession) {
            hiddenChatsUnlockedSession = false
            scheduleUiNotify()
        }
        if (!NovaMusicEngine.isPlaying) {
            markOfflineImmediately(ctx)
        }
    }

    fun markOfflineImmediately(ctx: Context) {
        isAppInForeground = false
        hiddenChatsUnlockedSession = false
        val app = ctx.applicationContext
        val uid = resolveMyUid(app)
        if (uid.isBlank()) return
        lastPushedPresenceKey = ""
        val now = System.currentTimeMillis()
        try {
            val patch = hashMapOf<String, Any>(
                "isOnline" to false,
                "isPlaying" to false,
                "roomCode" to "",
                "roomName" to "",
                "lastSeenMs" to now
            )
            getRootRef()?.child("users")?.child(uid)?.child("profile")?.updateChildren(patch)
        } catch (_: Throwable) {}
    }

    private fun cleanProfileSongTitle(raw: String): String =
        raw.replace(Regex("""\s*\(From\s+["“']?.*?["”']?\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\[[^\]]*\]"""), "")
            .trim()
            .ifBlank { raw.trim() }

    /**
     * Multi-query resilient player for Friend Profile / Contact Info songs (NEVER falsely fails with "Song not available"!).
     */
    fun resolveAndToggleFriendProfileSong(
        activity: Activity,
        friend: FriendProfile,
        onLoadingChanged: ((Boolean) -> Unit)? = null
    ) {
        val rawTitle = friend.nowPlayingTitle.trim()
        val rawArtist = friend.nowPlayingArtist.trim()
        val targetId = friend.nowPlayingId.trim()
        if (rawTitle.isBlank()) {
            onLoadingChanged?.invoke(false)
            Toast.makeText(activity, "No song found", Toast.LENGTH_SHORT).show()
            return
        }
        val cur = NovaMusicEngine.currentTrack
        val isSameCur = cur != null && (
            (targetId.isNotBlank() && cur.id == targetId) ||
                cur.title.equals(rawTitle, ignoreCase = true) ||
                cleanProfileSongTitle(cur.title).equals(cleanProfileSongTitle(rawTitle), ignoreCase = true)
            )
        if (isSameCur) {
            onLoadingChanged?.invoke(false)
            NovaMusicEngine.togglePlayPause(activity)
            return
        }
        onLoadingChanged?.invoke(true)
        val app = activity.applicationContext
        ioExec.execute {
            val cleanTitle = cleanProfileSongTitle(rawTitle)
            val primaryArt = rawArtist.split(",", "&").firstOrNull()?.trim().orEmpty()
            val queries = LinkedHashSet<String>().apply {
                if (primaryArt.isNotBlank()) add("$cleanTitle $primaryArt".trim())
                add(cleanTitle)
                if (rawArtist.isNotBlank()) add("$rawTitle $rawArtist".trim())
                add(rawTitle)
            }
            var bestMatch: NovaTrack? = null
            var bestList: List<NovaTrack> = emptyList()
            for (q in queries) {
                if (q.isBlank()) continue
                val hits = NovaMusicEngine.searchCatalogTracksListSync(app, q, 8)
                val valid = hits.filter { !it.isLocal && it.streamUrl.startsWith("http") }
                if (valid.isEmpty()) continue
                bestMatch = valid.firstOrNull { targetId.isNotBlank() && it.id == targetId }
                    ?: valid.firstOrNull { it.title.equals(rawTitle, true) || cleanProfileSongTitle(it.title).equals(cleanTitle, true) }
                    ?: valid.firstOrNull()
                if (bestMatch != null) {
                    bestList = valid
                    break
                }
            }
            val finalTrack = bestMatch
            val finalList = bestList
            mainHandler.post {
                onLoadingChanged?.invoke(false)
                if (activity.isFinishing || activity.isDestroyed) return@post
                if (finalTrack != null) {
                    NovaSpotifyTasteEngine.playTrackWithSmartQueue(activity, finalTrack, finalList)
                } else {
                    Toast.makeText(activity, "Could not stream \"$rawTitle\"", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val presencePushRunnable = Runnable {
        appCtx?.let { pushMyProfileAndPresence(it) }
    }

    private val musicListener: (NovaTrack?, Boolean) -> Unit = { _, _ ->
        schedulePresencePush()
    }

    private val notifyUiRunnable = Runnable {
        try { uiRefreshCallback?.invoke() } catch (_: Throwable) {}
        for (l in badgeListeners.toList()) {
            try { l.invoke() } catch (_: Throwable) {}
        }
    }

    private fun scheduleUiNotify() {
        mainHandler.removeCallbacks(notifyUiRunnable)
        mainHandler.postDelayed(notifyUiRunnable, 120L)
    }

    fun addBadgeListener(listener: () -> Unit) { badgeListeners.add(listener) }
    fun removeBadgeListener(listener: () -> Unit) { badgeListeners.remove(listener) }


    data class DirectChatMessage(
        val id: String,
        val senderUid: String,
        val text: String,
        val tsMs: Long,
        val editedAtMs: Long = 0L,
        val deliveredAtMs: Long = 0L,
        val readAtMs: Long = 0L,
        val songId: String = "",
        val songTitle: String = "",
        val songArtist: String = "",
        val songArtUrl: String = "",
        val songStreamUrl: String = "",
        val isAiReply: Boolean = false,
        val aiBlocksJson: String = "[]",
        val aiSongsJson: String = "[]",
        val sentToCloud: Boolean = false,
        val reactionsJson: String = "{}",
        val replyToId: String = "",
        val replyToSender: String = "",
        val replyToPreview: String = "",
        val replyIsQuote: Boolean = false,
        val roomInviteCode: String = "",
        val roomInviteName: String = "",
        val mediaType: String = "",
        val mediaUrl: String = "",
        val mediaLocalPath: String = "",
        val mediaFileName: String = "",
        val mediaSizeBytes: Long = 0L,
        val mediaMime: String = "",
        val mediaPublicId: String = "",
        val mediaResourceType: String = "",
        val albumItemsJson: String = "[]",
        val isSystemMsg: Boolean = false
    )

    private const val DELETE_FOR_EVERYONE_WINDOW_MS = 6L * 3_600_000L

    private fun canDeleteMessageForEveryone(m: DirectChatMessage, myUid: String): Boolean {
        if (m.isAiReply || m.senderUid != myUid) return false
        return (System.currentTimeMillis() - m.tsMs) <= DELETE_FOR_EVERYONE_WINDOW_MS
    }

    private fun parseReactionsMap(raw: String): LinkedHashMap<String, String> {
        val out = LinkedHashMap<String, String>()
        if (raw.isBlank() || raw == "{}") return out
        try {
            val obj = JSONObject(raw)
            val ks = obj.keys()
            while (ks.hasNext()) {
                val k = ks.next()
                val v = obj.optString(k, "").trim()
                if (k.isNotBlank() && v.isNotBlank()) out[k] = v
            }
        } catch (_: Throwable) {}
        return out
    }

    private fun serializeReactionsMap(map: Map<String, String>): String {
        if (map.isEmpty()) return "{}"
        val obj = JSONObject()
        for ((k, v) in map) {
            if (k.isNotBlank() && v.isNotBlank()) obj.put(k, v)
        }
        return obj.toString()
    }

    // ================= SYNTHESIZED TG/WA IN-CHAT SEND & RECEIVE SOUND FX (ZERO EXTERNAL FILES, ZERO AUDIOFOCUS STEAL!) =================
    @Volatile private var sendSoundPcm: ShortArray? = null
    @Volatile private var recvSoundPcm: ShortArray? = null
    private val soundExec = Executors.newSingleThreadExecutor()

    private fun buildSendPcm24k(): ShortArray {
        val sr = 24000
        val durSamples = (sr * 0.068).toInt()
        val pcm = ShortArray(durSamples)
        var phase = 0.0
        for (i in 0 until durSamples) {
            val t = i.toDouble() / durSamples.toDouble()
            // Crisp upward soft pop (540Hz -> 980Hz) with smooth raised-cosine envelope
            val freq = 540.0 + 440.0 * (t * t)
            phase += 2.0 * Math.PI * freq / sr
            val env = kotlin.math.sin(Math.PI * t) * kotlin.math.exp(-2.2 * t)
            val sample = (kotlin.math.sin(phase) * 0.78 + kotlin.math.sin(phase * 2.0) * 0.22) * env * 0.26
            pcm[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return pcm
    }

    private fun buildReceivePcm24k(): ShortArray {
        val sr = 24000
        val durSamples = (sr * 0.145).toInt()
        val split = (sr * 0.058).toInt()
        val pcm = ShortArray(durSamples)
        var phase = 0.0
        for (i in 0 until durSamples) {
            val sample = if (i < split) {
                val u = i.toDouble() / split.toDouble()
                phase += 2.0 * Math.PI * 660.0 / sr
                val env = kotlin.math.sin(Math.PI * u) * kotlin.math.exp(-1.6 * u)
                (kotlin.math.sin(phase) * 0.82 + kotlin.math.sin(phase * 2.0) * 0.18) * env * 0.24
            } else {
                val u = (i - split).toDouble() / (durSamples - split).toDouble()
                phase += 2.0 * Math.PI * 988.0 / sr
                val env = kotlin.math.sin(Math.PI * u.coerceAtMost(0.25) / 0.25) * kotlin.math.exp(-3.8 * u)
                (kotlin.math.sin(phase) * 0.85 + kotlin.math.sin(phase * 2.0) * 0.15) * env * 0.27
            }
            pcm[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return pcm
    }

    private fun playChatSoundFx(ctx: Context, isSend: Boolean) {
        val app = ctx.applicationContext
        if (!isChatSoundEnabled(app)) return
        soundExec.execute {
            try {
                val am = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return@execute
                if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return@execute
                val pcm = if (isSend) {
                    sendSoundPcm ?: buildSendPcm24k().also { sendSoundPcm = it }
                } else {
                    recvSoundPcm ?: buildReceivePcm24k().also { recvSoundPcm = it }
                }
                val sr = 24000
                val byteLen = pcm.size * 2
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val fmt = AudioFormat.Builder()
                    .setSampleRate(sr)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val at = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(fmt)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(byteLen)
                    .build()
                at.write(pcm, 0, pcm.size)
                at.play()
                val holdMs = if (isSend) 130L else 210L
                Thread.sleep(holdMs)
                try { at.stop() } catch (_: Throwable) {}
                try { at.release() } catch (_: Throwable) {}
            } catch (_: Throwable) {}
        }
    }

    private const val LOCAL_CHAT_PREFS = "novapulse_local_chats_v1"
    private val localChatsMem = ConcurrentHashMap<String, MutableList<DirectChatMessage>>()
    private val unreadChatCounts = ConcurrentHashMap<String, Int>()
    private val activeChatRefreshListeners = CopyOnWriteArrayList<(String) -> Unit>()
    private val activeChatStatusListeners = CopyOnWriteArrayList<(String, String, Long, Long, Boolean) -> Unit>()
    private val activeTypingListeners = CopyOnWriteArrayList<(String, Boolean) -> Unit>()
    @Volatile private var activeOpenChatFriendUid: String = ""
    @Volatile private var chatBridgeAttachedUid: String = ""
    private var chatInboxRef: DatabaseReference? = null
    private var chatInboxChildListener: ChildEventListener? = null
    private val pushExec = Executors.newSingleThreadExecutor()

    private fun chatPrefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(LOCAL_CHAT_PREFS, Context.MODE_PRIVATE)

    private fun chatNotifStackPrefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(CHAT_NOTIF_STACK_PREFS, Context.MODE_PRIVATE)

    private fun isChatLightTheme(ctx: Context): Boolean =
        fPrefs(ctx).getBoolean("chat_theme_light_v1", true)

    private fun setChatLightTheme(ctx: Context, light: Boolean) {
        fPrefs(ctx).edit().putBoolean("chat_theme_light_v1", light).apply()
    }

    private fun canonicalChatKey(uidA: String, uidB: String): String {
        val a = safeKey(uidA); val b = safeKey(uidB)
        return if (a <= b) "${a}__${b}" else "${b}__${a}"
    }

    // Store ephemeral chat inbox & typing INSIDE `novapulse_friends_v1` (same proven RTDB rules as friends & roomInvites!)
    private fun getChatInboxRefForUid(uid: String): DatabaseReference? =
        getRootRef()?.child("users")?.child(safeKey(uid))?.child("chatInbox")

    private fun getChatTypingRef(chatKey: String, uid: String): DatabaseReference? =
        getRootRef()?.child("chatTyping")?.child(chatKey)?.child(safeKey(uid))

    private fun scopedChatKey(ctx: Context, friendUid: String): String {
        val myUid = safeKey(resolveMyUid(ctx).ifBlank { "guest" })
        return "${myUid}__${safeKey(friendUid)}"
    }

    private fun detachEphemeralChatBridgeListener() {
        val ref = chatInboxRef
        val lst = chatInboxChildListener
        chatInboxRef = null
        chatInboxChildListener = null
        chatBridgeAttachedUid = ""
        if (ref != null && lst != null) {
            try { ref.removeEventListener(lst) } catch (_: Throwable) {}
            try { ref.keepSynced(false) } catch (_: Throwable) {}
        }
    }

    fun resetForAccountSwitch() {
        localChatsMem.clear()
        unreadChatCounts.clear()
        friendUids.clear()
        friendProfiles.clear()
        blockedUsers.clear()
        observedFriendProfiles.clear()
        incomingRequests.clear()
        sentRequests.clear()
        roomInvites.clear()
        notifiedInviteIds.clear()
        activeOpenChatFriendUid = ""
        localFriendsHydratedUid = ""
        detachEphemeralChatBridgeListener()
        detachRealtimeListeners()
        notifiedFriendReqIds.clear()
        lastPushedPresenceKey = ""
        lastPushedPresenceAtMs = 0L
        directoryCacheTs = 0L
    }

    private fun getChatDbDir(ctx: Context): java.io.File {
        val dir = java.io.File(ctx.applicationContext.filesDir, "nova_chats_db_v2")
        if (!dir.exists()) try { dir.mkdirs() } catch (_: Throwable) {}
        return dir
    }

    private fun getChatDbFile(ctx: Context, scopedKey: String): java.io.File =
        java.io.File(getChatDbDir(ctx), "chat_${scopedKey.replace(Regex("[^A-Za-z0-9_.-]"), "_")}.json")

    private fun parseChatMessageObj(o: JSONObject): DirectChatMessage? {
        val id = o.optString("id", "").trim()
        if (id.isBlank()) return null
        val delMs = o.optLong("deliveredAtMs", 0L)
        val rdMs = o.optLong("readAtMs", 0L)
        return DirectChatMessage(
            id = id,
            senderUid = o.optString("senderUid", ""),
            text = o.optString("text", ""),
            tsMs = o.optLong("tsMs", 0L),
            editedAtMs = o.optLong("editedAtMs", 0L),
            deliveredAtMs = delMs,
            readAtMs = rdMs,
            songId = o.optString("songId", ""),
            songTitle = o.optString("songTitle", ""),
            songArtist = o.optString("songArtist", ""),
            songArtUrl = o.optString("songArtUrl", ""),
            songStreamUrl = o.optString("songStreamUrl", ""),
            isAiReply = o.optBoolean("isAiReply", false),
            aiBlocksJson = o.optString("aiBlocksJson", "[]"),
            aiSongsJson = o.optString("aiSongsJson", "[]"),
            sentToCloud = o.optBoolean("sentToCloud", delMs > 0L || rdMs > 0L),
            reactionsJson = o.optString("reactionsJson", "{}"),
            replyToId = o.optString("replyToId", ""),
            replyToSender = o.optString("replyToSender", ""),
            replyToPreview = o.optString("replyToPreview", ""),
            replyIsQuote = o.optBoolean("replyIsQuote", false),
            roomInviteCode = o.optString("roomInviteCode", ""),
            roomInviteName = o.optString("roomInviteName", ""),
            mediaType = o.optString("mediaType", ""),
            mediaUrl = o.optString("mediaUrl", ""),
            mediaLocalPath = o.optString("mediaLocalPath", ""),
            mediaFileName = o.optString("mediaFileName", ""),
            mediaSizeBytes = o.optLong("mediaSizeBytes", 0L),
            mediaMime = o.optString("mediaMime", ""),
            mediaPublicId = o.optString("mediaPublicId", ""),
            mediaResourceType = o.optString("mediaResourceType", ""),
            albumItemsJson = o.optString("albumItemsJson", "[]"),
            isSystemMsg = o.optBoolean("isSystemMsg", false)
        )
    }

    private fun isChatHydratedInMem(ctx: Context, friendUid: String): Boolean =
        localChatsMem.containsKey(scopedChatKey(ctx, friendUid))

    fun getLocalMessagesWith(ctx: Context, friendUid: String): List<DirectChatMessage> {
        val key = scopedChatKey(ctx, friendUid)
        localChatsMem[key]?.let { return it.toList() }
        val list = ArrayList<DirectChatMessage>()
        try {
            val dbFile = getChatDbFile(ctx, key)
            val raw = when {
                dbFile.exists() && dbFile.length() > 2L -> dbFile.readText(Charsets.UTF_8)
                else -> {
                    val legacy = chatPrefs(ctx).getString("chat_$key", "[]") ?: "[]"
                    if (legacy.length > 2) {
                        val app = ctx.applicationContext
                        ioExec.execute {
                            try {
                                val tmp = java.io.File(getChatDbDir(app), "${dbFile.name}.tmp")
                                tmp.writeText(legacy, Charsets.UTF_8)
                                if (dbFile.exists()) dbFile.delete()
                                tmp.renameTo(dbFile)
                                chatPrefs(app).edit().remove("chat_$key").apply()
                            } catch (_: Throwable) {}
                        }
                    }
                    legacy
                }
            }
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                parseChatMessageObj(o)?.let { list.add(it) }
            }
        } catch (_: Throwable) {}
        val sorted = list.sortedBy { it.tsMs }.toMutableList()
        localChatsMem[key] = sorted
        return sorted.toList()
    }

    fun getLastChatMessageWith(ctx: Context, friendUid: String): DirectChatMessage? =
        getLocalMessagesWith(ctx, friendUid).lastOrNull()

    private fun scheduleChatFileWrite(ctx: Context, key: String) {
        if (pendingChatFileWrites.putIfAbsent(key, true) != null) return
        val app = ctx.applicationContext
        ioExec.execute {
            try {
                Thread.sleep(90L)
                pendingChatFileWrites.remove(key)
                val snap = localChatsMem[key]?.toList() ?: return@execute
                val arr = JSONArray()
                for (m in snap) {
                    arr.put(JSONObject().apply {
                        put("id", m.id)
                        put("senderUid", m.senderUid)
                        put("text", m.text)
                        put("tsMs", m.tsMs)
                        if (m.editedAtMs > 0L) put("editedAtMs", m.editedAtMs)
                        if (m.deliveredAtMs > 0L) put("deliveredAtMs", m.deliveredAtMs)
                        if (m.readAtMs > 0L) put("readAtMs", m.readAtMs)
                        if (m.songId.isNotBlank()) put("songId", m.songId)
                        if (m.songTitle.isNotBlank()) put("songTitle", m.songTitle)
                        if (m.songArtist.isNotBlank()) put("songArtist", m.songArtist)
                        if (m.songArtUrl.isNotBlank()) put("songArtUrl", m.songArtUrl)
                        if (m.songStreamUrl.isNotBlank()) put("songStreamUrl", m.songStreamUrl)
                        if (m.sentToCloud) put("sentToCloud", true)
                        if (m.isAiReply) put("isAiReply", true)
                        if (m.aiBlocksJson.isNotBlank() && m.aiBlocksJson != "[]") put("aiBlocksJson", m.aiBlocksJson)
                        if (m.aiSongsJson.isNotBlank() && m.aiSongsJson != "[]") put("aiSongsJson", m.aiSongsJson)
                        if (m.reactionsJson.isNotBlank() && m.reactionsJson != "{}") put("reactionsJson", m.reactionsJson)
                        if (m.replyToId.isNotBlank()) put("replyToId", m.replyToId)
                        if (m.replyToSender.isNotBlank()) put("replyToSender", m.replyToSender)
                        if (m.replyToPreview.isNotBlank()) put("replyToPreview", m.replyToPreview)
                        if (m.replyIsQuote) put("replyIsQuote", true)
                        if (m.roomInviteCode.isNotBlank()) put("roomInviteCode", m.roomInviteCode)
                        if (m.roomInviteName.isNotBlank()) put("roomInviteName", m.roomInviteName)
                        if (m.mediaType.isNotBlank()) put("mediaType", m.mediaType)
                        if (m.mediaUrl.isNotBlank()) put("mediaUrl", m.mediaUrl)
                        if (m.mediaLocalPath.isNotBlank()) put("mediaLocalPath", m.mediaLocalPath)
                        if (m.mediaFileName.isNotBlank()) put("mediaFileName", m.mediaFileName)
                        if (m.mediaSizeBytes > 0L) put("mediaSizeBytes", m.mediaSizeBytes)
                        if (m.mediaMime.isNotBlank()) put("mediaMime", m.mediaMime)
                        if (m.mediaPublicId.isNotBlank()) put("mediaPublicId", m.mediaPublicId)
                        if (m.mediaResourceType.isNotBlank()) put("mediaResourceType", m.mediaResourceType)
                        if (m.albumItemsJson.isNotBlank() && m.albumItemsJson != "[]") put("albumItemsJson", m.albumItemsJson)
                        if (m.isSystemMsg) put("isSystemMsg", true)
                    })
                }
                val dbFile = getChatDbFile(app, key)
                val tmp = java.io.File(getChatDbDir(app), "${dbFile.name}.tmp")
                tmp.writeText(arr.toString(), Charsets.UTF_8)
                if (dbFile.exists()) dbFile.delete()
                tmp.renameTo(dbFile)
            } catch (_: Throwable) {
                pendingChatFileWrites.remove(key)
            }
        }
    }

    private fun appendLocalMessageFast(ctx: Context, friendUid: String, msg: DirectChatMessage) {
        val key = scopedChatKey(ctx, friendUid)
        val existing = localChatsMem[key]
        if (existing != null) {
            existing.add(msg)
            scheduleChatFileWrite(ctx, key)
        } else {
            val loaded = getLocalMessagesWith(ctx, friendUid).toMutableList()
            loaded.add(msg)
            localChatsMem[key] = loaded
            scheduleChatFileWrite(ctx, key)
        }
    }

    private fun dispatchStatusTickO1(fKey: String, msgId: String, delMs: Long, rdMs: Long, sent: Boolean) {
        mainHandler.post {
            for (sl in activeChatStatusListeners) {
                try { sl.invoke(fKey, msgId, delMs, rdMs, sent) } catch (_: Throwable) {}
            }
        }
    }

    private fun saveLocalMessagesWith(ctx: Context, friendUid: String, list: List<DirectChatMessage>) {
        val key = scopedChatKey(ctx, friendUid)
        // UNLIMITED CHAT HISTORY (Thousands / Lakhs of messages, ZERO 180-message cap!)
        val sorted = list.sortedBy { it.tsMs }.toMutableList()
        localChatsMem[key] = sorted
        scheduleChatFileWrite(ctx, key)
    }

    fun getUnreadChatCountFor(friendUid: String): Int = unreadChatCounts[safeKey(friendUid)] ?: 0
    fun getTotalUnreadChatCount(): Int = unreadChatCounts.values.sum()

    fun clearLocalChatWith(ctx: Context, friendUid: String) {
        val fKey = safeKey(friendUid)
        val key = scopedChatKey(ctx, friendUid)
        localChatsMem[key] = mutableListOf()
        unreadChatCounts.remove(fKey)
        chatPrefs(ctx).edit().remove("chat_$key").apply()
        try { getChatDbFile(ctx, key).delete() } catch (_: Throwable) {}
        clearChatNotificationForFriend(ctx, friendUid)
        notifyChatUpdated(fKey)
    }

    private fun notifyChatUpdated(friendUidKey: String) {
        val now = System.currentTimeMillis()
        if (now - lastFriendsCacheSaveMs > 2200L) {
            lastFriendsCacheSaveMs = now
            appCtx?.let { saveFriendsToLocalCacheAsync(it) }
        }
        mainHandler.post {
            for (l in activeChatRefreshListeners) {
                try { l.invoke(friendUidKey) } catch (_: Throwable) {}
            }
            if (activeOpenChatFriendUid != friendUidKey) {
                for (b in badgeListeners.toList()) {
                    try { b.invoke() } catch (_: Throwable) {}
                }
                scheduleUiNotify()
            } else {
                friendZonePendingRefresh = true
            }
        }
    }

    // ================= WA / IG / TG STACKED MessagingStyle CHAT NOTIFICATIONS (WORKS EVEN WHEN APP IS KILLED!) =================

    private fun ensureChatNotificationChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHAT_CHANNEL_ID) == null) {
                    val ch = NotificationChannel(
                        CHAT_CHANNEL_ID,
                        "Friend Chat Messages",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Instant real-time messages from Friend Zone"
                        enableLights(true)
                        lightColor = Color.parseColor("#2AABEE")
                        enableVibration(true)
                    }
                    nm.createNotificationChannel(ch)
                }
            } catch (_: Throwable) {}
        }
    }

    private fun chatNotificationIdFor(friendUid: String): Int =
        (safeKey(friendUid).hashCode() and 0x7FFF) + 9100

    private fun clearChatNotificationForFriend(ctx: Context, friendUid: String) {
        val fKey = safeKey(friendUid)
        try {
            chatNotifStackPrefs(ctx).edit().remove("stack_$fKey").apply()
            val nm = ctx.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(chatNotificationIdFor(fKey))
        } catch (_: Throwable) {}
    }

    private fun postStackedChatNotification(
        ctx: Context,
        fromUid: String,
        fromNameRaw: String,
        msgId: String,
        previewText: String,
        tsMs: Long,
        isAiReply: Boolean = false
    ) {
        val app = ctx.applicationContext
        val fKey = safeKey(fromUid)
        if (isChatActivelyVisible(fKey)) return
        if (isFriendChatMuted(app, fromUid)) return
        try {
            ensureChatNotificationChannel(app)
            val resolvedName = fromNameRaw.takeIf { it.isNotBlank() }
                ?: friendProfiles[fromUid]?.name
                ?: friendProfiles[fKey]?.name
                ?: "Friend"
            val isLocked = isFriendChatLocked(app, fromUid)
            val isHidden = isFriendChatHidden(app, fromUid)
            val isPrivateNotif = isLocked || isHidden

            val sp = chatNotifStackPrefs(app)
            val rawArr = sp.getString("stack_$fKey", "[]") ?: "[]"
            val arr = try { JSONArray(rawArr) } catch (_: Throwable) { JSONArray() }

            // Deduplicate by msgId so RTDB + OneSignal never double-stack the same message!
            for (i in 0 until arr.length()) {
                if (arr.optJSONObject(i)?.optString("id") == msgId) return
            }
            val storedText = if (isPrivateNotif) "Received a new message" else previewText.ifBlank { "New message" }
            val storedSender = when {
                isHidden -> "NovaPulse"
                isLocked -> "Locked Chat"
                isAiReply -> "Nova AI"
                else -> resolvedName
            }
            arr.put(JSONObject().apply {
                put("id", msgId)
                put("sender", storedSender)
                put("text", storedText)
                put("ts", if (tsMs > 0L) tsMs else System.currentTimeMillis())
            })
            val trimmed = JSONArray()
            val startIdx = (arr.length() - 8).coerceAtLeast(0)
            for (i in startIdx until arr.length()) trimmed.put(arr.get(i))
            sp.edit().putString("stack_$fKey", trimmed.toString()).apply()

            val openIntent = Intent(app, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                if (!isHidden) {
                    putExtra("open_chat_friend_uid", fromUid)
                    putExtra("open_chat_friend_name", resolvedName)
                } else {
                    putExtra("open_friend_zone", true)
                }
            }
            val pi = PendingIntent.getActivity(
                app,
                chatNotificationIdFor(fKey),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notif = if (isPrivateNotif) {
                val cnt = trimmed.length()
                val titlePrivate = if (isHidden) "NovaPulse" else resolvedName
                val bodyPrivate = if (cnt <= 1) "Received a new message" else "Received $cnt new messages"
                NotificationCompat.Builder(app, CHAT_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_clock)
                    .setColor(Color.parseColor("#2AABEE"))
                    .setContentTitle(titlePrivate)
                    .setContentText(bodyPrivate)
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    .setNumber(cnt)
                    .setOnlyAlertOnce(false)
                    .setAutoCancel(true)
                    .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setDefaults(NotificationCompat.DEFAULT_ALL)
                    .setContentIntent(pi)
                    .build()
            } else {
                val mePerson = Person.Builder().setName("You").build()
                val style = NotificationCompat.MessagingStyle(mePerson)
                    .setConversationTitle(resolvedName)
                for (i in 0 until trimmed.length()) {
                    val o = trimmed.optJSONObject(i) ?: continue
                    val sName = o.optString("sender", resolvedName)
                    val p = Person.Builder().setName(sName).setKey(if (sName == "Nova AI") "nova_ai" else fKey).build()
                    style.addMessage(o.optString("text", ""), o.optLong("ts", System.currentTimeMillis()), p)
                }
                val latestText = trimmed.optJSONObject(trimmed.length() - 1)?.optString("text", previewText) ?: previewText
                NotificationCompat.Builder(app, CHAT_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_clock)
                    .setColor(Color.parseColor("#2AABEE"))
                    .setContentTitle(resolvedName)
                    .setContentText(latestText)
                    .setStyle(style)
                    .setNumber(trimmed.length())
                    .setOnlyAlertOnce(false)
                    .setAutoCancel(true)
                    .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setDefaults(NotificationCompat.DEFAULT_ALL)
                    .setContentIntent(pi)
                    .build()
            }

            val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(chatNotificationIdFor(fKey), notif)
        } catch (_: Throwable) {}
    }

    /**
     * Called by OneSignal NovaChatPushExtension even when the app is COMPLETELY CLOSED/KILLED!
     * Saves message locally (deduped by msgId) and updates the single WA/IG/TG stacked notification.
     */
    fun handleIncomingPushFromBackground(ctx: Context, data: JSONObject): Boolean {
        val app = ctx.applicationContext
        val fromUid = data.optString("fromUid", "").trim()
        val msgId = data.optString("msgId", "").trim()
        if (fromUid.isBlank() || msgId.isBlank()) return false
        val myUid = resolveMyUid(app)
        if (fromUid == myUid) return true

        val fKey = safeKey(fromUid)
        val fromName = data.optString("fromName", "").trim()
        val text = data.optString("text", "").trim()
        val songId = data.optString("songId", "").trim()
        val songTitle = data.optString("songTitle", "").trim()
        val songArtist = data.optString("songArtist", "").trim()
        val songArtUrl = data.optString("songArtUrl", "").trim()
        val songStreamUrl = data.optString("songStreamUrl", "").trim()
        val isAi = data.optBoolean("isAiReply", false)
        val tsMs = data.optLong("tsMs", System.currentTimeMillis())
        val now = System.currentTimeMillis()
        val isOpenNow = isChatActivelyVisible(fKey)
        val rInvCode = data.optString("roomInviteCode", "").trim()
        val rInvName = data.optString("roomInviteName", "").trim()
        val mType = data.optString("mediaType", "").trim().uppercase(Locale.ENGLISH)
        val mUrl = data.optString("mediaUrl", "").trim()
        val mFileName = data.optString("mediaFileName", "").trim()
        val mSize = data.optLong("mediaSizeBytes", 0L)
        val mMime = data.optString("mediaMime", "").trim()
        val mPubId = data.optString("mediaPublicId", "").trim()
        val mResType = data.optString("mediaResourceType", "").trim()

        val curList = getLocalMessagesWith(app, fKey).toMutableList()
        if (curList.none { it.id == msgId }) {
            val newMsg = DirectChatMessage(
                id = msgId,
                senderUid = if (isAi) "__nova_ai__" else fromUid,
                text = text,
                tsMs = tsMs,
                deliveredAtMs = now,
                readAtMs = if (isOpenNow) now else 0L,
                songId = songId,
                songTitle = songTitle,
                songArtist = songArtist,
                songArtUrl = songArtUrl,
                songStreamUrl = songStreamUrl,
                isAiReply = isAi,
                sentToCloud = true,
                replyToId = data.optString("replyToId", "").trim(),
                replyToSender = data.optString("replyToSender", "").trim(),
                replyToPreview = data.optString("replyToPreview", "").trim(),
                replyIsQuote = data.optBoolean("replyIsQuote", false),
                roomInviteCode = rInvCode,
                roomInviteName = rInvName,
                mediaType = mType,
                mediaUrl = mUrl,
                mediaFileName = mFileName,
                mediaSizeBytes = mSize,
                mediaMime = mMime,
                mediaPublicId = mPubId,
                mediaResourceType = mResType
            )
            curList.add(newMsg)
            if (mType == "IMAGE" && mUrl.startsWith("http")) {
                downloadMediaMessageLocallyAsync(app, fromUid, newMsg, silent = true)
            }
            saveLocalMessagesWith(app, fKey, curList)
            if (!isOpenNow) {
                unreadChatCounts[fKey] = (unreadChatCounts[fKey] ?: 0) + 1
            }
            pushEphemeralBridgePacket(
                targetUid = fromUid,
                pktId = "ack_${msgId}_${now}",
                payload = hashMapOf(
                    "type" to (if (isOpenNow) "READ_ACK" else "DELIVERED_ACK"),
                    "fromUid" to myUid,
                    "msgId" to msgId,
                    "ackAtMs" to now
                )
            )
            notifyChatUpdated(fKey)
        }

        if (!isOpenNow) {
            val preview = text.ifBlank {
                if (songTitle.isNotBlank()) "Song: $songTitle" else "New message"
            }
            postStackedChatNotification(app, fromUid, fromName, msgId, preview, tsMs, isAi)
        }
        return true
    }

    private fun triggerVercelChatPushAsync(
        app: Context,
        friend: FriendProfile,
        msgId: String,
        text: String,
        song: NovaTrack?,
        tsMs: Long,
        isAiReply: Boolean = false
    ) {
        val myUid = resolveMyUid(app)
        val myName = resolveMyName(app)
        val myPhoto = resolveMyPhotoUrl(app)
        val targetAuth = friend.authUid.ifBlank { friendProfiles[friend.uid]?.authUid.orEmpty() }
        val targetFz = safeKey(friend.uid)
        pushExec.execute {
            var conn: HttpURLConnection? = null
            try {
                val payload = JSONObject().apply {
                    put("secret", CHAT_PUSH_SECRET)
                    put("targetAuthUid", targetAuth)
                    put("targetFzUid", targetFz)
                    put("fromUid", myUid)
                    put("fromName", myName)
                    put("fromPhotoUrl", myPhoto)
                    put("msgId", msgId)
                    put("text", text)
                    put("songId", song?.id.orEmpty())
                    put("songTitle", song?.title.orEmpty())
                    put("songArtist", song?.artist.orEmpty())
                    put("songArtUrl", song?.artworkUrl.orEmpty())
                    put("songStreamUrl", song?.streamUrl.orEmpty())
                    put("tsMs", tsMs)
                    put("isAiReply", isAiReply)
                }
                conn = (URL(CHAT_PUSH_ENDPOINT).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 7000
                    readTimeout = 9000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { w ->
                    w.write(payload.toString())
                    w.flush()
                }
                conn.responseCode
            } catch (_: Throwable) {
            } finally {
                try { conn?.disconnect() } catch (_: Throwable) {}
            }
        }
    }

    /**
     * Opens a friend's chat directly (used when user taps a stacked chat notification!).
     */
    fun openChatByUidWhenReady(
        activity: Activity,
        friendUid: String,
        fallbackName: String = "",
        onPlaySong: (NovaTrack) -> Unit = { NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, it) }
    ) {
        val cleanUid = friendUid.trim()
        if (cleanUid.isBlank()) return
        clearChatNotificationForFriend(activity, cleanUid)
        val existing = friendProfiles[cleanUid] ?: friendProfiles[safeKey(cleanUid)]
        if (existing != null) {
            openFriendChatDialog(activity, existing, onPlaySong = onPlaySong)
            return
        }
        val stub = FriendProfile(
            uid = cleanUid,
            friendCode = "",
            name = fallbackName.ifBlank { "Friend" },
            photoUrl = "",
            primaryLang = "Hindi",
            mood = "Romantic",
            topArtists = "",
            nowPlayingId = "",
            nowPlayingTitle = "",
            nowPlayingArtist = "",
            nowPlayingArt = "",
            isPlaying = false,
            roomCode = "",
            roomName = "",
            lastSeenMs = System.currentTimeMillis()
        )
        fetchFriendProfileOnce(cleanUid)
        openFriendChatDialog(activity, stub, onPlaySong = onPlaySong)
    }

    private fun pushEphemeralBridgePacket(
        targetUid: String,
        pktId: String,
        payload: HashMap<String, Any>,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) {
        val node = getChatInboxRefForUid(targetUid)?.child(safeKey(pktId))
        if (node == null) {
            onResult?.invoke(false, "Cloud database unavailable")
            return
        }
        node.setValue(payload)
            .addOnSuccessListener { onResult?.invoke(true, null) }
            .addOnFailureListener { err -> onResult?.invoke(false, err.message ?: "Network error") }
    }

    private fun processSingleInboxPacket(app: Context, myUid: String, inboxRef: DatabaseReference, ch: DataSnapshot) {
        val pktKey = ch.key.orEmpty()
        val map = ch.value as? Map<*, *> ?: return
        val now = System.currentTimeMillis()
        val type = map["type"]?.toString()?.uppercase(Locale.ENGLISH).orEmpty()
        val fromUid = map["fromUid"]?.toString()?.trim().orEmpty()
        val fromName = map["fromName"]?.toString()?.trim().orEmpty()
        if (fromUid.isBlank() || fromUid == myUid) {
            if (pktKey.isNotBlank()) try { inboxRef.child(pktKey).removeValue() } catch (_: Throwable) {}
            return
        }

        val fKey = safeKey(fromUid)
        val curList = getLocalMessagesWith(app, fKey).toMutableList()
        when (type) {
            "MSG" -> {
                val msgId = map["msgId"]?.toString().orEmpty().ifBlank { pktKey }
                if (curList.none { it.id == msgId }) {
                    val isOpenNow = isChatActivelyVisible(fKey)
                    val isAiMsg = (map["isAiReply"] as? Boolean) == true
                    val txt = map["text"]?.toString().orEmpty()
                    val sTitle = map["songTitle"]?.toString().orEmpty()
                    val rInvCode = map["roomInviteCode"]?.toString().orEmpty().trim()
                    val rInvName = map["roomInviteName"]?.toString().orEmpty().trim()
                    val mType = map["mediaType"]?.toString().orEmpty().trim().uppercase(Locale.ENGLISH)
                    val mUrl = map["mediaUrl"]?.toString().orEmpty().trim()
                    val mFileName = map["mediaFileName"]?.toString().orEmpty().trim()
                    val mSize = (map["mediaSizeBytes"] as? Number)?.toLong() ?: 0L
                    val mMime = map["mediaMime"]?.toString().orEmpty().trim()
                    val mPubId = map["mediaPublicId"]?.toString().orEmpty().trim()
                    val mResType = map["mediaResourceType"]?.toString().orEmpty().trim()
                    val albJson = map["albumItemsJson"]?.toString().orEmpty().ifBlank { "[]" }
                    val isSys = (map["isSystemMsg"] as? Boolean) == true
                    val ts = (map["tsMs"] as? Number)?.toLong() ?: now
                    val msg = DirectChatMessage(
                        id = msgId,
                        senderUid = if (isAiMsg) "__nova_ai__" else fromUid,
                        text = txt,
                        tsMs = ts,
                        deliveredAtMs = now,
                        readAtMs = if (isOpenNow) now else 0L,
                        songId = map["songId"]?.toString().orEmpty(),
                        songTitle = sTitle,
                        songArtist = map["songArtist"]?.toString().orEmpty(),
                        songArtUrl = map["songArtUrl"]?.toString().orEmpty(),
                        songStreamUrl = map["songStreamUrl"]?.toString().orEmpty(),
                        isAiReply = isAiMsg,
                        aiBlocksJson = map["aiBlocksJson"]?.toString().orEmpty().ifBlank { "[]" },
                        aiSongsJson = map["aiSongsJson"]?.toString().orEmpty().ifBlank { "[]" },
                        sentToCloud = true,
                        replyToId = map["replyToId"]?.toString().orEmpty(),
                        replyToSender = map["replyToSender"]?.toString().orEmpty(),
                        replyToPreview = map["replyToPreview"]?.toString().orEmpty(),
                        replyIsQuote = (map["replyIsQuote"] as? Boolean) == true,
                        roomInviteCode = rInvCode,
                        roomInviteName = rInvName,
                        mediaType = mType,
                        mediaUrl = mUrl,
                        mediaFileName = mFileName,
                        mediaSizeBytes = mSize,
                        mediaMime = mMime,
                        mediaPublicId = mPubId,
                        mediaResourceType = mResType,
                        albumItemsJson = albJson,
                        isSystemMsg = isSys
                    )
                    curList.add(msg)
                    saveLocalMessagesWith(app, fKey, curList)
                    if (mType == "ALBUM" && albJson != "[]") {
                        downloadAlbumLocallyAsync(app, fromUid, msg)
                    } else if (mUrl.startsWith("http") && (mType == "IMAGE" || (mSize in 1L..(15L * 1024L * 1024L)))) {
                        downloadMediaMessageLocallyAsync(app, fromUid, msg, silent = true)
                    }
                    if (!isOpenNow) {
                        unreadChatCounts[fKey] = (unreadChatCounts[fKey] ?: 0) + 1
                        val preview = txt.ifBlank {
                            when {
                                mType == "ALBUM" -> "Album (${try { JSONArray(albJson).length() } catch (_: Throwable) { 2 }} items)"
                                mType == "IMAGE" -> "Photo"
                                mType == "VIDEO" -> "Video${if (mFileName.isNotBlank()) " • $mFileName" else ""}"
                                mType == "PDF" -> "PDF • ${mFileName.ifBlank { "Document.pdf" }}"
                                mType == "FILE" -> "File • ${mFileName.ifBlank { "Attachment" }}"
                                rInvCode.isNotBlank() -> "Live Room Invite: ${rInvName.ifBlank { rInvCode }}"
                                sTitle.isNotBlank() -> "Song: $sTitle"
                                else -> "New message"
                            }
                        }
                        postStackedChatNotification(app, fromUid, fromName, msgId, preview, ts, isAiMsg)
                    } else if (!isFriendChatMuted(app, fromUid)) {
                        playChatSoundFx(app, isSend = false)
                    }
                    // Instant DELIVERED or READ ack back to sender!
                    val ackType = if (isOpenNow) "READ_ACK" else "DELIVERED_ACK"
                    pushEphemeralBridgePacket(
                        targetUid = fromUid,
                        pktId = "ack_${msgId}_${now}",
                        payload = hashMapOf(
                            "type" to ackType,
                            "fromUid" to myUid,
                            "msgId" to msgId,
                            "ackAtMs" to now
                        )
                    )
                    notifyChatUpdated(fKey)
                }
            }
            "EDIT" -> {
                val msgId = map["msgId"]?.toString().orEmpty()
                val newText = map["text"]?.toString().orEmpty()
                val editedAt = (map["editedAtMs"] as? Number)?.toLong() ?: now
                val idx = curList.indexOfFirst { it.id == msgId }
                if (idx >= 0) {
                    curList[idx] = curList[idx].copy(text = newText, editedAtMs = editedAt)
                    saveLocalMessagesWith(app, fKey, curList)
                    notifyChatUpdated(fKey)
                }
            }
            "DELETE_BOTH" -> {
                val msgId = map["msgId"]?.toString().orEmpty()
                if (msgId.isNotBlank()) {
                    val idx = curList.indexOfFirst { it.id == msgId && (it.senderUid == fromUid || safeKey(it.senderUid) == fKey) }
                    if (idx >= 0) {
                        curList.removeAt(idx)
                        saveLocalMessagesWith(app, fKey, curList)
                        notifyChatUpdated(fKey)
                    }
                }
            }
            "REACT" -> {
                val msgId = map["msgId"]?.toString().orEmpty()
                val emoji = map["emoji"]?.toString()?.trim().orEmpty()
                val idx = curList.indexOfFirst { it.id == msgId }
                if (idx >= 0) {
                    val rMap = parseReactionsMap(curList[idx].reactionsJson)
                    rMap.remove(fromUid)
                    val normFrom = safeKey(fromUid)
                    if (emoji.isBlank()) rMap.remove(normFrom)
                    else rMap[normFrom] = emoji
                    curList[idx] = curList[idx].copy(reactionsJson = serializeReactionsMap(rMap))
                    saveLocalMessagesWith(app, fKey, curList)
                    notifyChatUpdated(fKey)
                }
            }
            "CHAT_FONT" -> {
                val fontKey = map["fontKey"]?.toString()?.trim().orEmpty()
                val fontLabel = map["fontName"]?.toString()?.trim().orEmpty()
                    .ifBlank { loadAvailableChatFonts(app).firstOrNull { it.first == fontKey }?.second ?: "Default" }
                setChatFontKeyLocal(app, myUid, fromUid, fontKey)
                val who = fromName.ifBlank { friendProfiles[fromUid]?.name ?: "Friend" }
                val sysId = "sys_fnt_${now}_${(10..99).random()}"
                curList.add(
                    DirectChatMessage(
                        id = sysId,
                        senderUid = "__system__",
                        text = "$who changed the chat font to $fontLabel",
                        tsMs = now,
                        sentToCloud = true,
                        isSystemMsg = true
                    )
                )
                saveLocalMessagesWith(app, fKey, curList)
                notifyChatUpdated(fKey)
                mainHandler.post {
                    for (fl in chatFontChangeListeners) {
                        try { fl.invoke(fKey, fontKey) } catch (_: Throwable) {}
                    }
                }
            }
            "CHAT_SCREENSHOT_BLOCK" -> {
                val blocked = (map["blocked"] as? Boolean) == true
                setChatScreenshotBlockedLocal(app, myUid, fromUid, blocked)
                val who = fromName.ifBlank { friendProfiles[fromUid]?.name ?: "Friend" }
                val sysId = "sys_ss_${now}_${(10..99).random()}"
                curList.add(
                    DirectChatMessage(
                        id = sysId,
                        senderUid = "__system__",
                        text = if (blocked) "$who turned on Screenshot Protection (both sides)" else "$who turned off Screenshot Protection",
                        tsMs = now,
                        sentToCloud = true,
                        isSystemMsg = true
                    )
                )
                saveLocalMessagesWith(app, fKey, curList)
                notifyChatUpdated(fKey)
                mainHandler.post {
                    for (sl in chatScreenshotListeners) {
                        try { sl.invoke(fKey, blocked) } catch (_: Throwable) {}
                    }
                }
            }
            "READ_ACK", "DELIVERED_ACK" -> {
                val msgId = map["msgId"]?.toString().orEmpty()
                val ackMs = (map["ackAtMs"] as? Number)?.toLong() ?: now
                var patched = false
                for (idx in curList.indices) {
                    val m = curList[idx]
                    if (m.senderUid == myUid && (msgId == "ALL" || m.id == msgId)) {
                        val nextDel = if (m.deliveredAtMs <= 0L) ackMs else m.deliveredAtMs
                        val nextRead = if (type == "READ_ACK" && m.readAtMs <= 0L) ackMs else m.readAtMs
                        if (nextDel != m.deliveredAtMs || nextRead != m.readAtMs || !m.sentToCloud) {
                            curList[idx] = m.copy(deliveredAtMs = nextDel, readAtMs = nextRead, sentToCloud = true)
                            patched = true
                        }
                    }
                }
                if (patched) {
                    saveLocalMessagesWith(app, fKey, curList)
                    notifyChatUpdated(fKey)
                }
            }
        }
        // Delete packet from Firebase ephemeral inbox immediately after local save!
        if (pktKey.isNotBlank()) {
            try { inboxRef.child(pktKey).removeValue() } catch (_: Throwable) {}
        }
    }

    /**
     * Lightweight public entry called from NovaCloudHub on app start so incoming messages
     * arrive instantly on ANY tab without loading full Friend Zone directory!
     */
    fun attachIncomingChatBridgeOnly(ctx: Context) {
        val app = ctx.applicationContext
        appCtx = app
        hydrateFriendsFromLocalCache(app)
        prewarmTopVipEmojisAsync(app)
        attachEphemeralChatBridgeListener(app)
    }

    /**
     * Direct Firebase SDK ChildEventListener Ephemeral Delivery Bridge (Millisecond Real-Time!):
     * Fires `onChildAdded` instantaneously for each packet without scanning the full inbox!
     */
    private fun attachEphemeralChatBridgeListener(ctx: Context) {
        val myUid = resolveMyUid(ctx)
        if (myUid.isBlank()) return
        if (chatBridgeAttachedUid == myUid && chatInboxChildListener != null) return
        val app = ctx.applicationContext
        val inboxRef = getChatInboxRefForUid(myUid) ?: return

        detachEphemeralChatBridgeListener()
        chatBridgeAttachedUid = myUid
        try { inboxRef.keepSynced(true) } catch (_: Throwable) {}

        val listener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                try { processSingleInboxPacket(app, myUid, inboxRef, snapshot) } catch (_: Throwable) {}
            }
            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {
                try { processSingleInboxPacket(app, myUid, inboxRef, snapshot) } catch (_: Throwable) {}
            }
            override fun onChildRemoved(snapshot: DataSnapshot) {}
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) {}
            override fun onCancelled(error: DatabaseError) {}
        }
        chatInboxRef = inboxRef
        chatInboxChildListener = listener
        inboxRef.addChildEventListener(listener)
    }

    private fun forcePullChatInboxOnce(ctx: Context) {
        val myUid = resolveMyUid(ctx)
        if (myUid.isBlank()) return
        val app = ctx.applicationContext
        val inboxRef = getChatInboxRefForUid(myUid) ?: return
        inboxRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                for (ch in snapshot.children) {
                    try { processSingleInboxPacket(app, myUid, inboxRef, ch) } catch (_: Throwable) {}
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    fun sendDirectMessageToFriend(
        ctx: Context,
        friend: FriendProfile,
        text: String,
        song: NovaTrack? = null,
        replyToId: String = "",
        replyToSender: String = "",
        replyToPreview: String = "",
        replyIsQuote: Boolean = false,
        roomInviteCode: String = "",
        roomInviteName: String = "",
        skipOpenChatNotify: Boolean = false
    ): DirectChatMessage {
        val app = ctx.applicationContext
        val myUid = resolveMyUid(app)
        val myName = resolveMyName(app)
        val now = System.currentTimeMillis()
        val msgId = "m_${now}_${(100..999).random()}"
        val cleanText = text.trim()
        val msg = DirectChatMessage(
            id = msgId,
            senderUid = myUid,
            text = cleanText,
            tsMs = now,
            songId = song?.id.orEmpty(),
            songTitle = song?.title.orEmpty(),
            songArtist = song?.artist.orEmpty(),
            songArtUrl = song?.artworkUrl.orEmpty(),
            songStreamUrl = song?.streamUrl.orEmpty(),
            sentToCloud = false,
            replyToId = replyToId.trim(),
            replyToSender = replyToSender.trim(),
            replyToPreview = replyToPreview.trim().take(160),
            replyIsQuote = replyIsQuote,
            roomInviteCode = roomInviteCode.trim().uppercase(Locale.ENGLISH),
            roomInviteName = roomInviteName.trim()
        )
        val fKey = safeKey(friend.uid)
        // O(1) direct append in memory — ZERO full list copy or sort on main thread!
        appendLocalMessageFast(app, fKey, msg)
        if (!skipOpenChatNotify) {
            notifyChatUpdated(fKey)
        } else {
            friendZonePendingRefresh = true
        }

        val payload = hashMapOf<String, Any>(
            "type" to "MSG",
            "msgId" to msgId,
            "fromUid" to myUid,
            "fromName" to myName,
            "text" to cleanText,
            "tsMs" to now,
            "songId" to msg.songId,
            "songTitle" to msg.songTitle,
            "songArtist" to msg.songArtist,
            "songArtUrl" to msg.songArtUrl,
            "songStreamUrl" to msg.songStreamUrl,
            "replyToId" to msg.replyToId,
            "replyToSender" to msg.replyToSender,
            "replyToPreview" to msg.replyToPreview,
            "replyIsQuote" to msg.replyIsQuote,
            "roomInviteCode" to msg.roomInviteCode,
            "roomInviteName" to msg.roomInviteName
        )
        // 100% off-thread network dispatch so the Send tap frame stays locked at 144Hz!
        ioExec.execute {
            try { touchMyPresenceNow(app) } catch (_: Throwable) {}
            pushEphemeralBridgePacket(friend.uid, msgId, payload) { ok, err ->
                if (ok) {
                    val key = scopedChatKey(app, fKey)
                    val mem = localChatsMem[key]
                    if (mem != null) {
                        val idx = mem.indexOfLast { it.id == msgId }
                        if (idx >= 0 && !mem[idx].sentToCloud) {
                            val patched = mem[idx].copy(sentToCloud = true)
                            mem[idx] = patched
                            scheduleChatFileWrite(app, key)
                            // O(1) single-icon tick update (ZERO renderChatMessages rebuild/diff!)
                            dispatchStatusTickO1(fKey, msgId, patched.deliveredAtMs, patched.readAtMs, true)
                        }
                    }
                    triggerVercelChatPushAsync(app, friend, msgId, cleanText, song, now, isAiReply = false)
                } else {
                    mainHandler.post {
                        Toast.makeText(app, "Message send failed: ${err ?: "Check internet"}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        return msg
    }

    private fun sendAiReplyMessageInFriendChat(
        ctx: Context,
        friend: FriendProfile,
        reply: NovaAiAssistantReply
    ): DirectChatMessage {
        val app = ctx.applicationContext
        val myUid = resolveMyUid(app)
        val myName = resolveMyName(app)
        val now = System.currentTimeMillis()
        val msgId = "ai_${now}_${(100..999).random()}"
        val songsJson = NovaAiAssistant.serializeTracksToJson(reply.songs)
        val blocksJson = reply.richBlocksJson.ifBlank { "[]" }
        val msg = DirectChatMessage(
            id = msgId,
            senderUid = "__nova_ai__",
            text = reply.replyText,
            tsMs = now,
            deliveredAtMs = now,
            readAtMs = now,
            isAiReply = true,
            aiBlocksJson = blocksJson,
            aiSongsJson = songsJson,
            sentToCloud = true
        )
        val fKey = safeKey(friend.uid)
        val cur = getLocalMessagesWith(app, fKey).toMutableList()
        cur.add(msg)
        saveLocalMessagesWith(app, fKey, cur)
        notifyChatUpdated(fKey)

        pushEphemeralBridgePacket(
            targetUid = friend.uid,
            pktId = msgId,
            payload = hashMapOf(
                "type" to "MSG",
                "msgId" to msgId,
                "fromUid" to myUid,
                "fromName" to myName,
                "text" to reply.replyText,
                "tsMs" to now,
                "isAiReply" to true,
                "aiBlocksJson" to blocksJson,
                "aiSongsJson" to songsJson
            )
        ) { ok, _ ->
            if (ok) triggerVercelChatPushAsync(app, friend, msgId, reply.replyText.take(180), null, now, isAiReply = true)
        }
        return msg
    }

    private fun editLocalAndBridgeMessage(ctx: Context, friendUid: String, msgId: String, newText: String) {
        val clean = newText.trim()
        if (clean.isBlank()) return
        val app = ctx.applicationContext
        val myUid = resolveMyUid(app)
        val fKey = safeKey(friendUid)
        val now = System.currentTimeMillis()
        val cur = getLocalMessagesWith(app, fKey).toMutableList()
        val idx = cur.indexOfFirst { it.id == msgId && it.senderUid == myUid }
        if (idx < 0) return
        cur[idx] = cur[idx].copy(text = clean, editedAtMs = now)
        saveLocalMessagesWith(app, fKey, cur)
        notifyChatUpdated(fKey)

        pushEphemeralBridgePacket(
            targetUid = friendUid,
            pktId = "ed_${msgId}_${now}",
            payload = hashMapOf(
                "type" to "EDIT",
                "fromUid" to myUid,
                "msgId" to msgId,
                "text" to clean,
                "editedAtMs" to now
            )
        )
    }

    private fun deleteLocalMessageForMe(ctx: Context, friendUid: String, msgId: String) {
        deleteMessagesWithSync(ctx, friendUid, listOf(msgId), forEveryone = false)
    }

    private fun deleteMessagesWithSync(
        ctx: Context,
        friendUid: String,
        msgIds: List<String>,
        forEveryone: Boolean
    ) {
        if (msgIds.isEmpty()) return
        val app = ctx.applicationContext
        val myUid = resolveMyUid(app)
        val fKey = safeKey(friendUid)
        val idSet = msgIds.toHashSet()
        val existing = getLocalMessagesWith(app, fKey)
        val now = System.currentTimeMillis()
        val eligibleForBoth = if (forEveryone) {
            existing.filter { it.id in idSet && canDeleteMessageForEveryone(it, myUid) }.map { it.id }
        } else emptyList()

        val remaining = existing.filterNot { it.id in idSet }
        saveLocalMessagesWith(app, fKey, remaining)
        notifyChatUpdated(fKey)

        for (mid in eligibleForBoth) {
            pushEphemeralBridgePacket(
                targetUid = friendUid,
                pktId = "del_${mid}_${now}",
                payload = hashMapOf(
                    "type" to "DELETE_BOTH",
                    "fromUid" to myUid,
                    "msgId" to mid,
                    "deletedAtMs" to now
                )
            )
        }
    }

    private fun incrementVipReactionUsage(ctx: Context, emojiUnicode: String) {
        if (emojiUnicode.isBlank()) return
        try {
            val sp = fPrefs(ctx)
            val obj = JSONObject(sp.getString("vip_react_freq_v1", "{}") ?: "{}")
            obj.put(emojiUnicode, obj.optInt(emojiUnicode, 0) + 1)
            sp.edit().putString("vip_react_freq_v1", obj.toString()).apply()
        } catch (_: Throwable) {}
    }

    private fun readVipReactionFreqMap(ctx: Context): Map<String, Int> {
        val out = HashMap<String, Int>()
        try {
            val raw = fPrefs(ctx).getString("vip_react_freq_v1", "{}") ?: "{}"
            val obj = JSONObject(raw)
            val ks = obj.keys()
            while (ks.hasNext()) {
                val k = ks.next()
                val v = obj.optInt(k, 0)
                if (v > 0) out[k] = v
            }
        } catch (_: Throwable) {}
        return out
    }

    private fun toggleVipReactionOnMessage(
        ctx: Context,
        friendUid: String,
        msgId: String,
        emojiUnicode: String
    ): Boolean {
        val app = ctx.applicationContext
        ensureCustomEmojisScanned(app)
        if (emojiUnicode.isNotBlank() && !availableCustomEmojiAssets.containsKey(emojiUnicode)) {
            return false
        }
        val myUid = resolveMyUid(app)
        val myKey = safeKey(myUid)
        val fKey = safeKey(friendUid)
        val cur = getLocalMessagesWith(app, fKey).toMutableList()
        val idx = cur.indexOfFirst { it.id == msgId }
        if (idx < 0) return false
        val rMap = parseReactionsMap(cur[idx].reactionsJson)
        val prevMine = rMap[myKey] ?: rMap[myUid]
        rMap.remove(myUid)
        val finalEmoji = if (emojiUnicode.isBlank() || prevMine == emojiUnicode) {
            rMap.remove(myKey)
            ""
        } else {
            rMap[myKey] = emojiUnicode
            incrementVipReactionUsage(app, emojiUnicode)
            emojiUnicode
        }
        cur[idx] = cur[idx].copy(reactionsJson = serializeReactionsMap(rMap))
        saveLocalMessagesWith(app, fKey, cur)
        notifyChatUpdated(fKey)

        val now = System.currentTimeMillis()
        pushEphemeralBridgePacket(
            targetUid = friendUid,
            pktId = "rx_${msgId}_${now}",
            payload = hashMapOf(
                "type" to "REACT",
                "fromUid" to myUid,
                "msgId" to msgId,
                "emoji" to finalEmoji,
                "tsMs" to now
            )
        )
        return true
    }

    private val PREFERRED_VIP_REACTIONS = listOf("❤️", "😂", "😍", "🔥", "🥺", "👍", "😭", "😮", "🙏", "✨", "😎", "🎉")

    private fun getTopVipReactionEmojis(ctx: Context, limit: Int = 6): List<String> {
        ensureCustomEmojisScanned(ctx)
        if (availableCustomEmojiAssets.isEmpty()) return emptyList()
        val freq = readVipReactionFreqMap(ctx)
        val out = LinkedHashSet<String>()

        // 1. Most-used VIP reactions bubble to the front automatically!
        if (freq.isNotEmpty()) {
            val byUsage = freq.entries
                .filter { availableCustomEmojiAssets.containsKey(it.key) }
                .sortedByDescending { it.value }
            for (e in byUsage) {
                out.add(e.key)
                if (out.size >= limit) break
            }
        }
        // 2. Fill remaining slots with curated VIP defaults
        if (out.size < limit) {
            for (e in PREFERRED_VIP_REACTIONS) {
                if (availableCustomEmojiAssets.containsKey(e)) out.add(e)
                if (out.size >= limit) break
            }
        }
        // 3. Fallback to any other available VIP emoji
        if (out.size < limit) {
            for ((uni, _, _) in CUSTOM_EMOJI_REGISTRY) {
                if (availableCustomEmojiAssets.containsKey(uni)) out.add(uni)
                if (out.size >= limit) break
            }
        }
        return out.toList()
    }

    private fun prewarmTopVipEmojisAsync(ctx: Context) {
        val app = ctx.applicationContext
        ioExec.execute {
            try {
                if (sendSoundPcm == null) sendSoundPcm = buildSendPcm24k()
                if (recvSoundPcm == null) recvSoundPcm = buildReceivePcm24k()
                ensureCustomEmojisScanned(app)
                for (uni in getTopVipReactionEmojis(app, 18)) {
                    val path = availableCustomEmojiAssets[uni] ?: continue
                    loadCustomEmojiBitmap(app, path)
                }
            } catch (_: Throwable) {}
        }
    }

    private fun markChatReadWith(ctx: Context, friendUid: String) {
        if (!isAppInForeground) return
        val app = ctx.applicationContext
        val myUid = resolveMyUid(app)
        val fKey = safeKey(friendUid)
        clearChatNotificationForFriend(app, friendUid)
        val hadUnread = (unreadChatCounts.remove(fKey) ?: 0) > 0
        val now = System.currentTimeMillis()
        val cur = getLocalMessagesWith(app, fKey).toMutableList()
        var markedAny = false
        for (i in cur.indices) {
            if (cur[i].senderUid != myUid && cur[i].readAtMs <= 0L) {
                cur[i] = cur[i].copy(readAtMs = now)
                markedAny = true
            }
        }
        if (markedAny) saveLocalMessagesWith(app, fKey, cur)
        if (hadUnread || markedAny) {
            pushEphemeralBridgePacket(
                targetUid = friendUid,
                pktId = "rd_${myUid}_${now}",
                payload = hashMapOf(
                    "type" to "READ_ACK",
                    "fromUid" to myUid,
                    "msgId" to "ALL",
                    "ackAtMs" to now
                )
            )
            notifyChatUpdated(fKey)
        }
    }

    private fun setEphemeralTypingSignal(ctx: Context, friendUid: String, typing: Boolean) {
        val app = ctx.applicationContext
        ioExec.execute {
            try {
                val myUid = resolveMyUid(app)
                if (myUid.isBlank()) return@execute
                val chatKey = canonicalChatKey(myUid, friendUid)
                val tNode = getChatTypingRef(chatKey, myUid) ?: return@execute
                if (typing) {
                    tNode.setValue(System.currentTimeMillis())
                    touchMyPresenceNow(app)
                } else {
                    tNode.removeValue()
                }
            } catch (_: Throwable) {}
        }
    }

    private fun touchMyPresenceNow(ctx: Context) {
        val now = System.currentTimeMillis()
        if (now - lastPushedPresenceAtMs < 20_000L) return
        val uid = resolveMyUid(ctx)
        if (uid.isBlank()) return
        lastPushedPresenceAtMs = now
        val patch = hashMapOf<String, Any>("lastSeenMs" to now, "isOnline" to true)
        getRootRef()?.child("users")?.child(uid)?.child("profile")?.updateChildren(patch)
    }

    private fun formatChatDayDivider(tsMs: Long): String {
        if (tsMs <= 0L) return "Today"
        val nowCal = Calendar.getInstance()
        val msgCal = Calendar.getInstance().apply { timeInMillis = tsMs }
        val sameYear = nowCal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR)
        val dayDiff = nowCal.get(Calendar.DAY_OF_YEAR) - msgCal.get(Calendar.DAY_OF_YEAR)
        return when {
            sameYear && dayDiff == 0 -> "Today"
            sameYear && dayDiff == 1 -> "Yesterday"
            else -> try { SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(tsMs)) } catch (_: Throwable) { "Earlier" }
        }
    }

    private fun chatDayBucket(tsMs: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = tsMs }
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    // ================= INSTANT 0ms LOCAL FRIEND & CHAT LIST CACHE =================

    @Volatile private var localFriendsHydratedUid: String = ""

    private fun friendsCacheKey(uid: String) = "cached_friends_v2_${safeKey(uid)}"
    private fun unreadCacheKey(uid: String) = "cached_unread_v2_${safeKey(uid)}"

    private fun hydrateFriendsFromLocalCache(ctx: Context) {
        val myUid = resolveMyUid(ctx)
        if (myUid.isBlank()) return
        if (localFriendsHydratedUid == myUid && (friendUids.isNotEmpty() || friendProfiles.isNotEmpty())) return
        localFriendsHydratedUid = myUid
        try {
            val sp = fPrefs(ctx)
            val raw = sp.getString(friendsCacheKey(myUid), "[]") ?: "[]"
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val uid = o.optString("uid", "").trim()
                if (uid.isBlank() || uid == myUid) continue
                friendUids.add(uid)
                if (!friendProfiles.containsKey(uid)) {
                    friendProfiles[uid] = FriendProfile(
                        uid = uid,
                        friendCode = o.optString("friendCode", ""),
                        name = o.optString("name", "Friend").ifBlank { "Friend" },
                        photoUrl = o.optString("photoUrl", ""),
                        primaryLang = o.optString("primaryLang", "Hindi").ifBlank { "Hindi" },
                        mood = o.optString("mood", "Romantic").ifBlank { "Romantic" },
                        topArtists = o.optString("topArtists", ""),
                        nowPlayingId = o.optString("nowPlayingId", ""),
                        nowPlayingTitle = o.optString("nowPlayingTitle", ""),
                        nowPlayingArtist = o.optString("nowPlayingArtist", ""),
                        nowPlayingArt = o.optString("nowPlayingArt", ""),
                        isPlaying = o.optBoolean("isPlaying", false),
                        roomCode = o.optString("roomCode", ""),
                        roomName = o.optString("roomName", ""),
                        lastSeenMs = o.optLong("lastSeenMs", 0L),
                        planTier = NovaPremiumSystem.normalizeTier(o.optString("planTier", "free")),
                        specialTag = o.optString("specialTag", ""),
                        authUid = o.optString("authUid", "")
                    )
                }
            }
            val uRaw = sp.getString(unreadCacheKey(myUid), "{}") ?: "{}"
            val uObj = JSONObject(uRaw)
            val keys = uObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val cnt = uObj.optInt(k, 0)
                if (cnt > 0 && !unreadChatCounts.containsKey(k)) {
                    unreadChatCounts[k] = cnt
                }
            }
        } catch (_: Throwable) {}
    }

    private fun saveFriendsToLocalCacheAsync(ctx: Context) {
        val app = ctx.applicationContext
        val myUid = resolveMyUid(app)
        if (myUid.isBlank()) return
        val uidsSnap = friendUids.toList()
        val profSnap = uidsSnap.map { u ->
            friendProfiles[u] ?: FriendProfile(u, "", "Friend", "", "Hindi", "Romantic", "", "", "", "", "", false, "", "", 0L)
        }
        val unreadSnap = HashMap(unreadChatCounts)
        ioExec.execute {
            try {
                val arr = JSONArray()
                for (p in profSnap) {
                    arr.put(JSONObject().apply {
                        put("uid", p.uid)
                        put("friendCode", p.friendCode)
                        put("name", p.name)
                        put("photoUrl", p.photoUrl)
                        put("primaryLang", p.primaryLang)
                        put("mood", p.mood)
                        put("topArtists", p.topArtists)
                        put("nowPlayingId", p.nowPlayingId)
                        put("nowPlayingTitle", p.nowPlayingTitle)
                        put("nowPlayingArtist", p.nowPlayingArtist)
                        put("nowPlayingArt", p.nowPlayingArt)
                        put("isPlaying", p.isPlaying)
                        put("roomCode", p.roomCode)
                        put("roomName", p.roomName)
                        put("lastSeenMs", p.lastSeenMs)
                        put("planTier", p.planTier)
                        put("specialTag", p.specialTag)
                        put("authUid", p.authUid)
                    })
                }
                val uObj = JSONObject()
                for ((k, v) in unreadSnap) {
                    if (v > 0) uObj.put(k, v)
                }
                fPrefs(app).edit()
                    .putString(friendsCacheKey(myUid), arr.toString())
                    .putString(unreadCacheKey(myUid), uObj.toString())
                    .apply()
            } catch (_: Throwable) {}
        }
    }

    // ================= AUTO-DETECT FULL CUSTOM EMOJI ENGINE (209 EMOJIS — assets/emojis/) =================

    private val CUSTOM_EMOJI_REGISTRY: List<Triple<String, String, String>> = listOf(
        Triple("😊", "face_smile", "FACE"),
        Triple("😄", "face_grin", "FACE"),
        Triple("😂", "face_laugh_tears", "FACE"),
        Triple("🤣", "face_rofl", "FACE"),
        Triple("🙂", "face_slightly_smile", "FACE"),
        Triple("😉", "face_wink", "FACE"),
        Triple("🥰", "face_blush_hearts", "FACE"),
        Triple("😍", "face_heart_eyes", "FACE"),
        Triple("😘", "face_kiss_heart", "FACE"),
        Triple("🤩", "face_star_struck", "FACE"),
        Triple("😎", "face_sunglasses", "FACE"),
        Triple("😏", "face_smirk", "FACE"),
        Triple("😋", "face_yum", "FACE"),
        Triple("😜", "face_tongue_wink", "FACE"),
        Triple("🤗", "face_hug", "FACE"),
        Triple("🫡", "face_salute", "FACE"),
        Triple("😔", "face_sad", "FACE"),
        Triple("😞", "face_disappointed", "FACE"),
        Triple("😢", "face_cry", "FACE"),
        Triple("😭", "face_loud_cry", "FACE"),
        Triple("🥺", "face_pleading", "FACE"),
        Triple("🥹", "face_holding_tears", "FACE"),
        Triple("😠", "face_angry", "FACE"),
        Triple("😡", "face_rage", "FACE"),
        Triple("😤", "face_triumph", "FACE"),
        Triple("🙄", "face_eye_roll", "FACE"),
        Triple("😒", "face_unamused", "FACE"),
        Triple("🤔", "face_thinking", "FACE"),
        Triple("🤨", "face_raised_eyebrow", "FACE"),
        Triple("🧐", "face_monocle", "FACE"),
        Triple("😳", "face_flushed", "FACE"),
        Triple("😅", "face_sweat_smile", "FACE"),
        Triple("😱", "face_shocked", "FACE"),
        Triple("🤯", "face_mind_blown", "FACE"),
        Triple("🫠", "face_melting", "FACE"),
        Triple("💀", "face_skull", "FACE"),
        Triple("🤡", "face_clown", "FACE"),
        Triple("😴", "face_sleep", "FACE"),
        Triple("🤐", "face_zipper", "FACE"),
        Triple("🤫", "face_shush", "FACE"),
        Triple("😀", "face_grinning", "FACE"),
        Triple("😁", "face_beaming", "FACE"),
        Triple("😆", "face_squint_laugh", "FACE"),
        Triple("🙃", "face_upside_down", "FACE"),
        Triple("😇", "face_angel", "FACE"),
        Triple("😌", "face_relieved", "FACE"),
        Triple("🥳", "face_party", "FACE"),
        Triple("🤪", "face_zany", "FACE"),
        Triple("😝", "face_squint_tongue", "FACE"),
        Triple("🤑", "face_money_mouth", "FACE"),
        Triple("🤓", "face_nerd", "FACE"),
        Triple("😈", "face_devil_smile", "FACE"),
        Triple("👿", "face_devil_angry", "FACE"),
        Triple("🤬", "face_cursing", "FACE"),
        Triple("😶", "face_no_mouth", "FACE"),
        Triple("😐", "face_neutral", "FACE"),
        Triple("😑", "face_expressionless", "FACE"),
        Triple("😬", "face_grimace", "FACE"),
        Triple("😮‍💨", "face_exhale", "FACE"),
        Triple("😪", "face_sleepy", "FACE"),
        Triple("🥱", "face_yawn", "FACE"),
        Triple("😵", "face_dizzy", "FACE"),
        Triple("🤢", "face_nauseated", "FACE"),
        Triple("🤮", "face_vomit", "FACE"),
        Triple("🤧", "face_sneeze", "FACE"),
        Triple("🤒", "face_sick", "FACE"),
        Triple("🤕", "face_bandage", "FACE"),
        Triple("🥶", "face_cold", "FACE"),
        Triple("🥵", "face_hot", "FACE"),
        Triple("👻", "face_ghost", "FACE"),
        Triple("😃", "face_big_smile", "FACE"),
        Triple("🥲", "face_smile_tear", "FACE"),
        Triple("🤭", "face_giggle", "FACE"),
        Triple("🫢", "face_gasp", "FACE"),
        Triple("🫣", "face_peeking", "FACE"),
        Triple("😮", "face_open_mouth", "FACE"),
        Triple("😲", "face_astonished", "FACE"),
        Triple("😨", "face_fearful", "FACE"),
        Triple("😰", "face_anxious_sweat", "FACE"),
        Triple("😥", "face_sad_relieved", "FACE"),
        Triple("😓", "face_downcast_sweat", "FACE"),
        Triple("😩", "face_weary", "FACE"),
        Triple("😫", "face_tired", "FACE"),
        Triple("🫤", "face_diagonal_mouth", "FACE"),
        Triple("😕", "face_confused", "FACE"),
        Triple("😟", "face_worried", "FACE"),
        Triple("🙁", "face_frown", "FACE"),
        Triple("🥸", "face_disguise", "FACE"),
        Triple("🤠", "face_cowboy", "FACE"),
        Triple("🤥", "face_lying", "FACE"),
        Triple("🤤", "face_drooling", "FACE"),
        Triple("🥴", "face_woozy", "FACE"),
        Triple("😵‍💫", "face_spiral_eyes", "FACE"),
        Triple("😶‍🌫️", "face_in_clouds", "FACE"),
        Triple("🫨", "face_shaking", "FACE"),
        Triple("😛", "face_tongue", "FACE"),
        Triple("😖", "face_confounded", "FACE"),
        Triple("☠️", "face_skull_crossbones", "FACE"),
        Triple("☺️", "face_warm_smile", "FACE"),
        Triple("😗", "face_kissing", "FACE"),
        Triple("😚", "face_kissing_closed_eyes", "FACE"),
        Triple("😙", "face_kissing_smiling_eyes", "FACE"),
        Triple("🫥", "face_dotted_line", "FACE"),
        Triple("😷", "face_medical_mask", "FACE"),
        Triple("☹️", "face_big_frown", "FACE"),
        Triple("😯", "face_hushed", "FACE"),
        Triple("😦", "face_frown_open_mouth", "FACE"),
        Triple("😧", "face_anguished", "FACE"),
        Triple("😣", "face_persevering", "FACE"),
        Triple("🙂‍↔️", "face_head_shake_no", "FACE"),
        Triple("🙂‍↕️", "face_head_nod_yes", "FACE"),
        Triple("🫩", "face_bags_under_eyes", "FACE"),
        Triple("👺", "char_goblin", "FACE"),
        Triple("👾", "char_alien_monster", "FACE"),
        Triple("😺", "cat_grinning", "FACE"),
        Triple("😸", "cat_grin_eyes", "FACE"),
        Triple("😹", "cat_joy_tears", "FACE"),
        Triple("😻", "cat_heart_eyes", "FACE"),
        Triple("😼", "cat_smirk", "FACE"),
        Triple("😽", "cat_kissing", "FACE"),
        Triple("🙀", "cat_weary", "FACE"),
        Triple("😿", "cat_crying", "FACE"),
        Triple("😾", "cat_pouting", "FACE"),
        Triple("❤️", "heart_red", "HEART"),
        Triple("🖤", "heart_black", "HEART"),
        Triple("🤍", "heart_white", "HEART"),
        Triple("💙", "heart_blue", "HEART"),
        Triple("💜", "heart_purple", "HEART"),
        Triple("🩷", "heart_pink", "HEART"),
        Triple("🧡", "heart_orange", "HEART"),
        Triple("💛", "heart_yellow", "HEART"),
        Triple("💚", "heart_green", "HEART"),
        Triple("🩵", "heart_light_blue", "HEART"),
        Triple("💔", "heart_broken", "HEART"),
        Triple("❤️‍🔥", "heart_fire", "HEART"),
        Triple("❤️‍🩹", "heart_mending", "HEART"),
        Triple("❣️", "heart_exclamation", "HEART"),
        Triple("💕", "heart_two", "HEART"),
        Triple("💖", "heart_sparkle", "HEART"),
        Triple("💘", "heart_arrow", "HEART"),
        Triple("💝", "heart_ribbon", "HEART"),
        Triple("💋", "symbol_kiss_mark", "HEART"),
        Triple("💌", "symbol_love_letter", "HEART"),
        Triple("🫶", "hand_heart", "HAND"),
        Triple("🫰", "hand_finger_heart", "HAND"),
        Triple("👍", "hand_thumbs_up", "HAND"),
        Triple("👎", "hand_thumbs_down", "HAND"),
        Triple("👌", "hand_ok", "HAND"),
        Triple("✌️", "hand_peace", "HAND"),
        Triple("🤞", "hand_fingers_crossed", "HAND"),
        Triple("🤟", "hand_love_you", "HAND"),
        Triple("🙏", "hand_pray", "HAND"),
        Triple("👏", "hand_clap", "HAND"),
        Triple("🙌", "hand_raised", "HAND"),
        Triple("🤝", "hand_shake", "HAND"),
        Triple("💪", "hand_muscle", "HAND"),
        Triple("👋", "hand_wave", "HAND"),
        Triple("🤙", "hand_call_me", "HAND"),
        Triple("👊", "hand_fist_bump", "HAND"),
        Triple("✊", "hand_raised_fist", "HAND"),
        Triple("🤘", "hand_rock_on", "HAND"),
        Triple("🫵", "hand_pointing_you", "HAND"),
        Triple("💅", "hand_nail_polish", "HAND"),
        Triple("🤦", "person_facepalm", "HAND"),
        Triple("🤷", "person_shrug", "HAND"),
        Triple("🫂", "person_hug_people", "HAND"),
        Triple("🔥", "react_fire", "VIBE"),
        Triple("✨", "react_sparkles", "VIBE"),
        Triple("💯", "react_hundred", "VIBE"),
        Triple("💥", "react_boom", "VIBE"),
        Triple("⚡", "react_bolt", "VIBE"),
        Triple("👑", "react_crown", "VIBE"),
        Triple("🎉", "react_party_popper", "VIBE"),
        Triple("🌹", "react_rose", "VIBE"),
        Triple("🥀", "react_wilted_rose", "VIBE"),
        Triple("🎵", "react_music", "VIBE"),
        Triple("👀", "react_eyes", "VIBE"),
        Triple("🎧", "vibe_headphones", "VIBE"),
        Triple("🎤", "vibe_mic", "VIBE"),
        Triple("🎸", "vibe_guitar", "VIBE"),
        Triple("📚", "study_books", "VIBE"),
        Triple("💻", "tech_laptop", "VIBE"),
        Triple("🎮", "game_controller", "VIBE"),
        Triple("🏆", "react_trophy", "VIBE"),
        Triple("🎯", "react_bullseye", "VIBE"),
        Triple("🚀", "react_rocket", "VIBE"),
        Triple("🌙", "nature_moon", "VIBE"),
        Triple("⭐", "nature_star", "VIBE"),
        Triple("🌈", "nature_rainbow", "VIBE"),
        Triple("☕", "food_coffee", "VIBE"),
        Triple("🍕", "food_pizza", "VIBE"),
        Triple("🎂", "party_cake", "VIBE"),
        Triple("🍿", "food_popcorn", "VIBE"),
        Triple("✅", "symbol_check", "VIBE"),
        Triple("❌", "symbol_cross", "VIBE"),
        Triple("💤", "symbol_zzz", "VIBE"),
        Triple("💢", "symbol_anger", "VIBE"),
        Triple("🗿", "meme_moai", "MEME"),
        Triple("🗣️", "meme_speaking", "MEME"),
        Triple("👽", "char_alien", "MEME"),
        Triple("🤖", "char_robot", "MEME"),
        Triple("💩", "char_poop", "MEME"),
        Triple("👹", "char_oni", "MEME"),
        Triple("🙈", "animal_see_no_evil", "MEME"),
        Triple("🙉", "animal_hear_no_evil", "MEME"),
        Triple("🙊", "animal_speak_no_evil", "MEME"),
        Triple("🐱", "animal_cat", "MEME"),
        Triple("🐶", "animal_dog", "MEME"),
        Triple("🦋", "animal_butterfly", "MEME")
    )

    @Volatile private var customEmojiScanned = false
    private val availableCustomEmojiAssets = ConcurrentHashMap<String, String>()
    // Sorted longest-first (with & without \uFE0F variants) so ZWJ emojis like ❤️‍🔥 or 😮‍💨 NEVER collide with ❤️ or 😮!
    @Volatile private var sortedActiveEmojiMatchers: List<Pair<String, String>> = emptyList()
    @Volatile private var emojiMatchersByFirstChar: Map<Char, List<Pair<String, String>>> = emptyMap()
    private val customEmojiBitmapCache = LruCache<String, Bitmap>(240)
    private val NOVA_AI_MENTION_RX = Regex("""(?i)@nova\s*ai\b""")
    private val SORTED_EMOJI_TOKENS: List<String> by lazy {
        val set = LinkedHashSet<String>()
        for ((uni, _, _) in CUSTOM_EMOJI_REGISTRY) {
            set.add(uni)
            val noFe0f = uni.replace("\uFE0F", "")
            if (noFe0f != uni && noFe0f.isNotEmpty()) set.add(noFe0f)
        }
        set.sortedByDescending { it.length }
    }

    private fun containsPossibleEmojiChar(s: CharSequence): Boolean {
        for (i in 0 until s.length) {
            val c = s[i]
            if (Character.isSurrogate(c) || c.code >= 0x2000) return true
        }
        return false
    }

    // ================= PER-FRIEND MUTE, CHAT SOUNDS & 4-DIGIT CHAT LOCK HELPERS =================

    fun isChatSoundEnabled(ctx: Context): Boolean =
        fPrefs(ctx).getBoolean("chat_sounds_enabled_v1", true)

    fun setChatSoundEnabled(ctx: Context, enabled: Boolean) {
        fPrefs(ctx).edit().putBoolean("chat_sounds_enabled_v1", enabled).apply()
    }

    fun isFriendChatMuted(ctx: Context, friendUid: String): Boolean =
        fPrefs(ctx).getBoolean("chat_muted_${safeKey(friendUid)}", false)

    fun setFriendChatMuted(ctx: Context, friendUid: String, muted: Boolean) {
        fPrefs(ctx).edit().putBoolean("chat_muted_${safeKey(friendUid)}", muted).apply()
        scheduleUiNotify()
    }

    fun isFriendChatLocked(ctx: Context, friendUid: String): Boolean =
        fPrefs(ctx).getBoolean("chat_locked_${safeKey(friendUid)}", false)

    fun setFriendChatLocked(ctx: Context, friendUid: String, locked: Boolean) {
        fPrefs(ctx).edit().putBoolean("chat_locked_${safeKey(friendUid)}", locked).apply()
        scheduleUiNotify()
    }

    private fun getChatLockPin(ctx: Context): String =
        fPrefs(ctx).getString("chat_lock_pin_v1", "").orEmpty()

    private fun setChatLockPin(ctx: Context, pin: String) {
        fPrefs(ctx).edit().putString("chat_lock_pin_v1", pin).apply()
    }

    fun isFriendChatHidden(ctx: Context, friendUid: String): Boolean =
        fPrefs(ctx).getBoolean("chat_hidden_${safeKey(friendUid)}", false)

    fun setFriendChatHidden(ctx: Context, friendUid: String, hidden: Boolean) {
        fPrefs(ctx).edit().putBoolean("chat_hidden_${safeKey(friendUid)}", hidden).apply()
        scheduleUiNotify()
    }

    fun hasAnyHiddenChats(ctx: Context): Boolean {
        for (uid in friendUids) {
            if (isFriendChatHidden(ctx, uid)) return true
        }
        return false
    }

    private fun showChangeChatLockPinFlow(activity: Activity, lightMode: Boolean, onChanged: (() -> Unit)? = null) {
        val existing = getChatLockPin(activity)
        if (existing.length != 4) {
            showChatLockPinGate(
                activity = activity,
                title = "Create Chat Lock PIN",
                subtitle = "Set a 4-digit PIN for Locked & Hidden chats",
                isSetupMode = true,
                lightMode = lightMode
            ) {
                Toast.makeText(activity, "Chat Lock PIN saved!", Toast.LENGTH_SHORT).show()
                onChanged?.invoke()
            }
        } else {
            showChatLockPinGate(
                activity = activity,
                title = "Verify Current PIN",
                subtitle = "Enter your current 4-digit PIN to change it",
                isSetupMode = false,
                lightMode = lightMode
            ) {
                showChatLockPinGate(
                    activity = activity,
                    title = "Set New 4-Digit PIN",
                    subtitle = "Choose your new Chat Lock & Hidden Chat PIN",
                    isSetupMode = true,
                    lightMode = lightMode
                ) {
                    Toast.makeText(activity, "Chat Lock PIN updated!", Toast.LENGTH_SHORT).show()
                    onChanged?.invoke()
                }
            }
        }
    }

    // ================= SYNCED BOTH-SIDES CHAT FONT ENGINE (assets/fonts/ + Built-ins) =================

    private fun loadAvailableChatFonts(ctx: Context): List<Triple<String, String, Typeface>> {
        val out = ArrayList<Triple<String, String, Typeface>>()
        out.add(Triple("builtin:default", "Default Clean", Typeface.DEFAULT))
        try {
            val files = ctx.applicationContext.assets.list("fonts")?.sorted().orEmpty()
            for (fn in files) {
                val low = fn.lowercase(Locale.ENGLISH)
                if (!low.endsWith(".ttf") && !low.endsWith(".otf")) continue
                val key = "asset:$fn"
                val tf = chatFontCache.getOrPut(key) {
                    try { Typeface.createFromAsset(ctx.applicationContext.assets, "fonts/$fn") }
                    catch (_: Throwable) { Typeface.DEFAULT }
                }
                val nice = fn.substringBeforeLast('.')
                    .replace('_', ' ').replace('-', ' ').trim()
                    .split(Regex("""\s+"""))
                    .joinToString(" ") { w -> w.replaceFirstChar { it.uppercaseChar() } }
                    .take(20).ifBlank { "Custom Font" }
                out.add(Triple(key, nice, tf))
            }
        } catch (_: Throwable) {}
        val builtins = listOf(
            Triple("builtin:serif", "Classic Serif", Typeface.SERIF),
            Triple("builtin:mono", "Studio Mono", Typeface.MONOSPACE),
            Triple("builtin:condensed", "Sleek Condensed", Typeface.create("sans-serif-condensed", Typeface.NORMAL)),
            Triple("builtin:italic", "Editorial Italic", Typeface.create(Typeface.SERIF, Typeface.ITALIC))
        )
        for (b in builtins) {
            chatFontCache.putIfAbsent(b.first, b.third)
            out.add(b)
        }
        return out
    }

    private fun resolveChatTypeface(ctx: Context, fontKey: String): Typeface {
        val k = fontKey.trim()
        if (k.isBlank() || k == "builtin:default") return Typeface.DEFAULT
        chatFontCache[k]?.let { return it }
        if (k.startsWith("asset:")) {
            val fname = k.removePrefix("asset:")
            return try {
                val tf = Typeface.createFromAsset(ctx.applicationContext.assets, "fonts/$fname")
                chatFontCache[k] = tf
                tf
            } catch (_: Throwable) { Typeface.DEFAULT }
        }
        return when (k) {
            "builtin:serif" -> Typeface.SERIF
            "builtin:mono" -> Typeface.MONOSPACE
            "builtin:condensed" -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
            "builtin:italic" -> Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            else -> Typeface.DEFAULT
        }
    }

    private fun getChatFontKeyLocal(ctx: Context, myUid: String, friendUid: String): String {
        val ck = canonicalChatKey(myUid, friendUid)
        return fPrefs(ctx).getString("chat_font_$ck", "builtin:default").orEmpty().ifBlank { "builtin:default" }
    }

    private fun setChatFontKeyLocal(ctx: Context, myUid: String, friendUid: String, fontKey: String) {
        val ck = canonicalChatKey(myUid, friendUid)
        fPrefs(ctx).edit().putString("chat_font_$ck", fontKey.ifBlank { "builtin:default" }).apply()
    }

    // ================= 3-MODE FINGERPRINT + PIN BIOMETRIC SECURITY & WA SECRET CODE =================

    private const val LOCK_MODE_PIN_ONLY = "PIN_ONLY"
    private const val LOCK_MODE_BIO_OR_PIN = "BIO_OR_PIN"
    private const val LOCK_MODE_BIO_AND_PIN = "BIO_AND_PIN"

    private fun getChatLockMode(ctx: Context): String =
        fPrefs(ctx).getString("chat_lock_mode_v1", LOCK_MODE_BIO_OR_PIN).orEmpty().ifBlank { LOCK_MODE_BIO_OR_PIN }

    private fun setChatLockMode(ctx: Context, mode: String) {
        fPrefs(ctx).edit().putString("chat_lock_mode_v1", mode).apply()
    }

    private fun formatChatLockModeLabel(mode: String): String = when (mode) {
        LOCK_MODE_PIN_ONLY -> "Only PIN"
        LOCK_MODE_BIO_AND_PIN -> "Fingerprint + PIN (Both)"
        else -> "Fingerprint or PIN"
    }

    private const val HIDDEN_ACCESS_CODE_ONLY = "CODE_ONLY"
    private const val HIDDEN_ACCESS_PULL_ONLY = "PULL_ONLY"
    private const val HIDDEN_ACCESS_BOTH = "BOTH"

    private fun getHiddenAccessMode(ctx: Context): String =
        fPrefs(ctx).getString("hidden_access_mode_v1", HIDDEN_ACCESS_CODE_ONLY).orEmpty().ifBlank { HIDDEN_ACCESS_CODE_ONLY }

    private fun setHiddenAccessMode(ctx: Context, mode: String) {
        fPrefs(ctx).edit().putString("hidden_access_mode_v1", mode).apply()
    }

    private fun formatHiddenAccessModeLabel(mode: String): String = when (mode) {
        HIDDEN_ACCESS_PULL_ONLY -> "Pull-Down Slide Only"
        HIDDEN_ACCESS_BOTH -> "Both (Slide + Secret Code)"
        else -> "Search Secret Code Only"
    }

    private fun getHiddenChatSecretCode(ctx: Context): String {
        val custom = fPrefs(ctx).getString("hidden_chat_secret_word_v1", "").orEmpty().trim()
        return if (custom.isNotBlank()) custom else getChatLockPin(ctx)
    }

    private fun setHiddenChatSecretCode(ctx: Context, word: String) {
        fPrefs(ctx).edit().putString("hidden_chat_secret_word_v1", word.trim()).apply()
    }

    private fun showSetSecretCodeDialog(activity: Activity, lightMode: Boolean, onSaved: (String) -> Unit) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val ink = if (lightMode) Color.parseColor("#0F172A") else Color.parseColor("#F1F5F9")
        val sub = if (lightMode) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        val surf = if (lightMode) Color.WHITE else Color.parseColor("#131928")
        val stroke = if (lightMode) Color.parseColor("#1F0F172A") else Color.parseColor("#2AFFFFFF")
        val inBg = if (lightMode) Color.parseColor("#F1F5F9") else Color.parseColor("#1D2538")
        val sDlg = Dialog(activity)
        sDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(surf); setStroke(dp(1), stroke) }
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }
        box.addView(TextView(activity).apply { text = "Secret Search Code (WhatsApp Style)"; setTextColor(ink); textSize = 15.5f; setTypeface(null, Typeface.BOLD) })
        box.addView(TextView(activity).apply { text = "Type this word/code in Friend Zone Search to unlock Hidden Chats directly (no extra PIN!)."; setTextColor(sub); textSize = 11.4f; setPadding(0, dp(4), 0, dp(10)) })
        val etSw = EditText(activity).apply {
            setText(getHiddenChatSecretCode(activity))
            hint = "e.g. secret / 2026 / nova"
            setTextColor(ink); setHintTextColor(sub); textSize = 14.5f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(inBg); setStroke(dp(1), Color.parseColor("#3B82F6")) }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        box.addView(etSw)
        val btnSaveSw = TextView(activity).apply {
            text = "Save Secret Code"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#EC4899")) }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            setOnClickListener {
                val w = etSw.text.toString().trim()
                if (w.length < 2) { Toast.makeText(activity, "Enter at least 2 characters", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
                setHiddenChatSecretCode(activity, w)
                sDlg.dismiss()
                onSaved(w)
            }
        }
        box.addView(btnSaveSw)
        sDlg.setContentView(box)
        sDlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.CENTER)
            setLayout((activity.resources.displayMetrics.widthPixels * 0.86f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.55f)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        }
        sDlg.show()
        etSw.requestFocus()
    }

    private fun canUseNativeBiometric(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return try {
            val pm = ctx.packageManager
            pm.hasSystemFeature(android.content.pm.PackageManager.FEATURE_FINGERPRINT)
        } catch (_: Throwable) { false }
    }

    private fun showChatSecurityGate(
        activity: Activity,
        title: String,
        subtitle: String,
        lightMode: Boolean,
        onSuccess: () -> Unit
    ) {
        val mode = getChatLockMode(activity)
        val hasBio = canUseNativeBiometric(activity)
        if (!hasBio || mode == LOCK_MODE_PIN_ONLY || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            showChatLockPinGate(activity, title, subtitle, isSetupMode = false, lightMode = lightMode) { onSuccess() }
            return
        }
        try {
            val cancelSig = CancellationSignal()
            val prompt = BiometricPrompt.Builder(activity)
                .setTitle(title)
                .setSubtitle(if (mode == LOCK_MODE_BIO_AND_PIN) "Step 1 of 2 • Verify Fingerprint first" else subtitle)
                .setNegativeButton(if (mode == LOCK_MODE_BIO_AND_PIN) "Cancel" else "Use PIN", activity.mainExecutor) { _, _ ->
                    if (mode == LOCK_MODE_BIO_OR_PIN) {
                        showChatLockPinGate(activity, title, subtitle, isSetupMode = false, lightMode = lightMode) { onSuccess() }
                    }
                }
                .build()
            prompt.authenticate(cancelSig, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    mainHandler.post {
                        if (activity.isFinishing || activity.isDestroyed) return@post
                        if (mode == LOCK_MODE_BIO_AND_PIN) {
                            showChatLockPinGate(
                                activity = activity,
                                title = "Step 2 of 2 • Enter PIN",
                                subtitle = "Fingerprint verified! Enter your 4-digit PIN",
                                isSetupMode = false,
                                lightMode = lightMode
                            ) { onSuccess() }
                        } else {
                            onSuccess()
                        }
                    }
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS ||
                        errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT ||
                        errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE
                    ) {
                        mainHandler.post {
                            if (!activity.isFinishing && !activity.isDestroyed) {
                                showChatLockPinGate(activity, title, subtitle, isSetupMode = false, lightMode = lightMode) { onSuccess() }
                            }
                        }
                    }
                }
            })
        } catch (_: Throwable) {
            showChatLockPinGate(activity, title, subtitle, isSetupMode = false, lightMode = lightMode) { onSuccess() }
        }
    }

    private fun changeAndSyncChatFont(ctx: Context, friendUid: String, fontKey: String, fontName: String) {
        val app = ctx.applicationContext
        val myUid = resolveMyUid(app)
        val myName = resolveMyName(app)
        val clean = fontKey.ifBlank { "builtin:default" }
        setChatFontKeyLocal(app, myUid, friendUid, clean)
        val fKey = safeKey(friendUid)
        val now = System.currentTimeMillis()
        val cur = getLocalMessagesWith(app, fKey).toMutableList()
        cur.add(
            DirectChatMessage(
                id = "sys_fnt_${now}_${(10..99).random()}",
                senderUid = "__system__",
                text = "You changed the chat font to $fontName",
                tsMs = now,
                sentToCloud = true,
                isSystemMsg = true
            )
        )
        saveLocalMessagesWith(app, fKey, cur)
        notifyChatUpdated(fKey)
        mainHandler.post {
            for (fl in chatFontChangeListeners) {
                try { fl.invoke(fKey, clean) } catch (_: Throwable) {}
            }
        }
        pushEphemeralBridgePacket(
            targetUid = friendUid,
            pktId = "fnt_${myUid}_$now",
            payload = hashMapOf(
                "type" to "CHAT_FONT",
                "fromUid" to myUid,
                "fromName" to myName,
                "fontKey" to clean,
                "fontName" to fontName,
                "tsMs" to now
            )
        )
    }

    private fun isChatScreenshotBlocked(ctx: Context, myUid: String, friendUid: String): Boolean {
        val ck = canonicalChatKey(myUid, friendUid)
        return fPrefs(ctx).getBoolean("chat_ss_block_$ck", false)
    }

    private fun setChatScreenshotBlockedLocal(ctx: Context, myUid: String, friendUid: String, blocked: Boolean) {
        val ck = canonicalChatKey(myUid, friendUid)
        fPrefs(ctx).edit().putBoolean("chat_ss_block_$ck", blocked).apply()
    }

    private fun toggleAndSyncChatScreenshotBlock(ctx: Context, friendUid: String, blocked: Boolean) {
        val app = ctx.applicationContext
        val myUid = resolveMyUid(app)
        val myName = resolveMyName(app)
        setChatScreenshotBlockedLocal(app, myUid, friendUid, blocked)
        val fKey = safeKey(friendUid)
        val now = System.currentTimeMillis()
        val cur = getLocalMessagesWith(app, fKey).toMutableList()
        cur.add(
            DirectChatMessage(
                id = "sys_ss_${now}_${(10..99).random()}",
                senderUid = "__system__",
                text = if (blocked) "You turned on Screenshot Protection (both sides)" else "You turned off Screenshot Protection",
                tsMs = now,
                sentToCloud = true,
                isSystemMsg = true
            )
        )
        saveLocalMessagesWith(app, fKey, cur)
        notifyChatUpdated(fKey)
        mainHandler.post {
            for (sl in chatScreenshotListeners) {
                try { sl.invoke(fKey, blocked) } catch (_: Throwable) {}
            }
        }
        pushEphemeralBridgePacket(
            targetUid = friendUid,
            pktId = "ss_${myUid}_$now",
            payload = hashMapOf(
                "type" to "CHAT_SCREENSHOT_BLOCK",
                "fromUid" to myUid,
                "fromName" to myName,
                "blocked" to blocked,
                "tsMs" to now
            )
        )
    }

    private fun saveMediaFileToGallery(
        activity: Activity,
        file: java.io.File,
        mediaType: String,
        displayNameRaw: String
    ) {
        val app = activity.applicationContext
        val isVideo = mediaType.equals("VIDEO", ignoreCase = true)
        val ext = if (isVideo) "mp4" else "jpg"
        val cleanName = displayNameRaw.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "NovaPulse_${System.currentTimeMillis()}.$ext" }
        val finalName = if (cleanName.contains('.')) cleanName else "$cleanName.$ext"
        val mime = if (isVideo) "video/mp4" else if (finalName.endsWith(".png", true)) "image/png" else "image/jpeg"

        mediaIoExec.execute {
            var ok = false
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = android.content.ContentValues().apply {
                        put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, finalName)
                        put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mime)
                        put(
                            android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                            if (isVideo) "${android.os.Environment.DIRECTORY_MOVIES}/NovaPulse"
                            else "${android.os.Environment.DIRECTORY_PICTURES}/NovaPulse"
                        )
                        put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val colUri = if (isVideo) android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    else android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    val uri = app.contentResolver.insert(colUri, values)
                    if (uri != null) {
                        app.contentResolver.openOutputStream(uri)?.use { out ->
                            java.io.FileInputStream(file).use { fis -> fis.copyTo(out, 64 * 1024) }
                        }
                        values.clear()
                        values.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0)
                        app.contentResolver.update(uri, values, null, null)
                        ok = true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val pubDir = java.io.File(
                        android.os.Environment.getExternalStoragePublicDirectory(
                            if (isVideo) android.os.Environment.DIRECTORY_MOVIES else android.os.Environment.DIRECTORY_PICTURES
                        ),
                        "NovaPulse"
                    ).apply { mkdirs() }
                    val dst = java.io.File(pubDir, finalName)
                    file.copyTo(dst, overwrite = true)
                    android.media.MediaScannerConnection.scanFile(app, arrayOf(dst.absolutePath), arrayOf(mime), null)
                    ok = true
                }
            } catch (_: Throwable) {}
            mainHandler.post {
                Toast.makeText(
                    activity,
                    if (ok) "Saved to Gallery (NovaPulse)!" else "Could not save to Gallery",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // ================= 50MB PHOTO / VIDEO / PDF / FILE ENGINE (CLOUDINARY + 10-MIN AUTO-DELETE!) =================

    private fun getChatMediaDir(ctx: Context): java.io.File {
        val dir = java.io.File(ctx.applicationContext.filesDir, "nova_chat_media_v1")
        if (!dir.exists()) try { dir.mkdirs() } catch (_: Throwable) {}
        return dir
    }

    private fun formatMediaSizeShort(bytes: Long): String {
        if (bytes <= 0L) return ""
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.ENGLISH, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.ENGLISH, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    private fun queryUriMeta(ctx: Context, uri: Uri): Triple<String, Long, String> {
        var name = "file_${System.currentTimeMillis()}"
        var size = -1L
        val mime = ctx.contentResolver.getType(uri).orEmpty()
        try {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val n = c.getString(0)
                    if (!n.isNullOrBlank()) name = n
                    if (!c.isNull(1)) size = c.getLong(1)
                }
            }
        } catch (_: Throwable) {}
        return Triple(name, size, mime)
    }

    private fun classifyChatMediaType(mime: String, fileName: String): Pair<String, String> {
        val m = mime.lowercase(Locale.ENGLISH)
        val f = fileName.lowercase(Locale.ENGLISH)
        return when {
            m.startsWith("image/") || f.endsWith(".jpg") || f.endsWith(".jpeg") || f.endsWith(".png") || f.endsWith(".webp") -> "IMAGE" to "image"
            m.startsWith("video/") || f.endsWith(".mp4") || f.endsWith(".mkv") || f.endsWith(".mov") || f.endsWith(".webm") -> "VIDEO" to "video"
            m == "application/pdf" || f.endsWith(".pdf") -> "PDF" to "raw"
            else -> "FILE" to "raw"
        }
    }

    /**
     * Gentle Photo Compression (~25-30% reduction ONLY, preserves crisp detail!):
     * - Caps max edge at 1920px & saves JPEG at 84% quality.
     * - Videos, PDFs, and Files are copied byte-for-byte with ZERO quality loss!
     */
    private fun prepareLocalMediaFileForSend(
        ctx: Context,
        uri: Uri,
        msgId: String,
        origName: String,
        mediaType: String
    ): java.io.File? {
        val dir = getChatMediaDir(ctx)
        val safeBase = origName.replace(Regex("[^A-Za-z0-9._-]"), "_").takeLast(44).ifBlank { "media.bin" }
        val targetFile = java.io.File(dir, "${msgId}_$safeBase")
        try {
            val hardLimit = when (mediaType) {
                "VIDEO" -> CHAT_MEDIA_MAX_BYTES
                "PDF", "FILE" -> CHAT_RAW_FILE_MAX_BYTES
                else -> CHAT_MEDIA_MAX_BYTES
            }
            ctx.contentResolver.openInputStream(uri)?.use { ins ->
                java.io.BufferedOutputStream(java.io.FileOutputStream(targetFile), 64 * 1024).use { bos ->
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val r = ins.read(buf)
                        if (r <= 0) break
                        total += r
                        if (total > hardLimit) {
                            try { targetFile.delete() } catch (_: Throwable) {}
                            return null
                        }
                        bos.write(buf, 0, r)
                    }
                }
            }
            if (!targetFile.exists() || targetFile.length() <= 0L) return null

            // Photo <= 10MB -> 100% ORIGINAL HD (Zero compression!)
            if (mediaType != "IMAGE" || targetFile.length() <= CHAT_IMAGE_COMPRESS_THRESHOLD_BYTES) {
                return targetFile
            }

            // Photo > 10MB -> gentle compression ONLY so it fits Cloudinary's 10MB free image limit
            val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(targetFile.absolutePath, optsBounds)
            val bw = optsBounds.outWidth; val bh = optsBounds.outHeight
            if (bw > 0 && bh > 0) {
                var sample = 1
                val maxEdge = maxOf(bw, bh)
                while (maxEdge / sample > 3000) sample *= 2
                val decoded = BitmapFactory.decodeFile(targetFile.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                if (decoded != null) {
                    val jpgOut = java.io.File(dir, "${msgId}_hd_${safeBase.substringBeforeLast('.')}.jpg")
                    var quality = 90
                    while (quality >= 65) {
                        java.io.FileOutputStream(jpgOut).use { fos -> decoded.compress(Bitmap.CompressFormat.JPEG, quality, fos) }
                        if (jpgOut.length() <= 9_600_000L) break
                        quality -= 8
                    }
                    try { decoded.recycle() } catch (_: Throwable) {}
                    if (jpgOut.exists() && jpgOut.length() in 1L..CHAT_IMAGE_COMPRESS_THRESHOLD_BYTES) {
                        try { targetFile.delete() } catch (_: Throwable) {}
                        return jpgOut
                    }
                }
            }
            return targetFile
        } catch (_: Throwable) {
            try { targetFile.delete() } catch (_: Throwable) {}
            return null
        }
    }

    private fun downloadAlbumLocallyAsync(ctx: Context, friendUid: String, msg: DirectChatMessage) {
        val app = ctx.applicationContext
        val fKey = safeKey(friendUid)
        mediaIoExec.execute {
            try {
                val arr = JSONArray(msg.albumItemsJson.ifBlank { "[]" })
                var changed = false
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val existing = item.optString("localPath", "")
                    if (existing.isNotBlank() && java.io.File(existing).exists()) continue
                    val u = item.optString("url", "")
                    if (!u.startsWith("http")) continue
                    val mType = item.optString("mediaType", "IMAGE")
                    val fName = item.optString("fileName", "item_$i.jpg").replace(Regex("[^A-Za-z0-9._-]"), "_").takeLast(40)
                    val dst = java.io.File(getChatMediaDir(app), "alb_${msg.id}_${i}_$fName")
                    var conn: HttpURLConnection? = null
                    try {
                        conn = (URL(u).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 15_000; readTimeout = 90_000; instanceFollowRedirects = true
                        }
                        if (conn.responseCode in 200..299) {
                            conn.inputStream.use { ins ->
                                java.io.BufferedOutputStream(java.io.FileOutputStream(dst), 64 * 1024).use { bos ->
                                    ins.copyTo(bos, 64 * 1024)
                                }
                            }
                            if (dst.exists() && dst.length() > 0L) {
                                item.put("localPath", dst.absolutePath)
                                changed = true
                                val pubId = item.optString("publicId", "")
                                val resT = item.optString("resourceType", if (mType == "VIDEO") "video" else "image")
                                if (pubId.isNotBlank()) scheduleMediaAutoDeleteAfter10Min(app, pubId, resT)
                            }
                        }
                    } catch (_: Throwable) {
                    } finally {
                        try { conn?.disconnect() } catch (_: Throwable) {}
                    }
                }
                if (changed) {
                    val cur = getLocalMessagesWith(app, fKey).toMutableList()
                    val idx = cur.indexOfFirst { it.id == msg.id }
                    if (idx >= 0) {
                        cur[idx] = cur[idx].copy(albumItemsJson = arr.toString())
                        saveLocalMessagesWith(app, fKey, cur)
                        notifyChatUpdated(fKey)
                    }
                }
            } catch (_: Throwable) {}
        }
    }

    private fun uploadFileToCloudinaryStreaming(
        file: java.io.File,
        resourceType: String,
        mimeType: String,
        onProgress: (Int) -> Unit
    ): Triple<String, String, String>? {
        val boundary = "----NovaPulseBoundary${System.currentTimeMillis()}"
        val endpoint = "https://api.cloudinary.com/v1_1/$CLOUDINARY_CLOUD_NAME/$resourceType/upload"
        var conn: HttpURLConnection? = null
        return try {
            val headBytes = buildString {
                append("--$boundary\r\n")
                append("Content-Disposition: form-data; name=\"upload_preset\"\r\n\r\n")
                append("$CLOUDINARY_UPLOAD_PRESET\r\n")
                append("--$boundary\r\n")
                append("Content-Disposition: form-data; name=\"folder\"\r\n\r\n")
                append("novapulse_chat_media\r\n")
                append("--$boundary\r\n")
                append("Content-Disposition: form-data; name=\"file\"; filename=\"${file.name}\"\r\n")
                append("Content-Type: ${mimeType.ifBlank { "application/octet-stream" }}\r\n\r\n")
            }.toByteArray(Charsets.UTF_8)
            val tailBytes = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)
            val totalSize = file.length().coerceAtLeast(1L)

            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                doInput = true
                useCaches = false
                connectTimeout = 20_000
                readTimeout = 120_000
                setChunkedStreamingMode(64 * 1024)
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }
            conn.outputStream.use { out ->
                out.write(headBytes)
                java.io.FileInputStream(file).use { fis ->
                    val buf = ByteArray(64 * 1024)
                    var sent = 0L
                    var lastPct = -1
                    while (true) {
                        val r = fis.read(buf)
                        if (r <= 0) break
                        out.write(buf, 0, r)
                        sent += r
                        val pct = ((sent * 96L) / totalSize).toInt().coerceIn(1, 96)
                        if (pct != lastPct && (pct - lastPct >= 3 || pct == 96)) {
                            lastPct = pct
                            onProgress(pct)
                        }
                    }
                }
                out.write(tailBytes)
                out.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
                val j = JSONObject(body)
                val secureUrl = j.optString("secure_url", "").trim()
                val pubId = j.optString("public_id", "").trim()
                val rType = j.optString("resource_type", resourceType).trim().ifBlank { resourceType }
                if (secureUrl.startsWith("http")) {
                    onProgress(100)
                    Triple(secureUrl, pubId, rType)
                } else null
            } else {
                val errMsg = try { JSONObject(body).optJSONObject("error")?.optString("message").orEmpty() } catch (_: Throwable) { "" }
                throw RuntimeException(errMsg.ifBlank { "Upload failed (HTTP $code)" })
            }
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun scheduleMediaAutoDeleteAfter10Min(ctx: Context, publicId: String, resourceType: String) {
        if (publicId.isBlank()) return
        val app = ctx.applicationContext
        val deleteAtMs = System.currentTimeMillis() + CHAT_MEDIA_AUTO_DELETE_DELAY_MS
        try {
            val sp = fPrefs(app)
            val arr = try { JSONArray(sp.getString("pending_media_del_v1", "[]") ?: "[]") } catch (_: Throwable) { JSONArray() }
            for (i in 0 until arr.length()) {
                if (arr.optJSONObject(i)?.optString("publicId") == publicId) return
            }
            arr.put(JSONObject().apply {
                put("publicId", publicId)
                put("resourceType", resourceType.ifBlank { "image" })
                put("deleteAtMs", deleteAtMs)
            })
            sp.edit().putString("pending_media_del_v1", arr.toString()).apply()
            mainHandler.postDelayed({ processPendingMediaDeletesAsync(app) }, CHAT_MEDIA_AUTO_DELETE_DELAY_MS + 2000L)
        } catch (_: Throwable) {}
    }

    fun processPendingMediaDeletesAsync(ctx: Context) {
        val app = ctx.applicationContext
        pushExec.execute {
            try {
                val sp = fPrefs(app)
                val raw = sp.getString("pending_media_del_v1", "[]") ?: "[]"
                val arr = JSONArray(raw)
                if (arr.length() == 0) return@execute
                val now = System.currentTimeMillis()
                val keep = JSONArray()
                var changed = false
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val pubId = o.optString("publicId", "").trim()
                    val rType = o.optString("resourceType", "image").trim()
                    val delAt = o.optLong("deleteAtMs", 0L)
                    if (pubId.isBlank()) { changed = true; continue }
                    if (now >= delAt) {
                        var deletedOk = false
                        var conn: HttpURLConnection? = null
                        try {
                            val body = JSONObject().apply {
                                put("secret", CHAT_PUSH_SECRET)
                                put("publicId", pubId)
                                put("resourceType", rType)
                            }
                            conn = (URL(CLOUDINARY_DELETE_ENDPOINT).openConnection() as HttpURLConnection).apply {
                                requestMethod = "POST"
                                connectTimeout = 7000
                                readTimeout = 9000
                                doOutput = true
                                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                            }
                            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
                            deletedOk = conn.responseCode in 200..299
                        } catch (_: Throwable) {
                        } finally {
                            try { conn?.disconnect() } catch (_: Throwable) {}
                        }
                        if (deletedOk || (now - delAt) > 24L * 3_600_000L) {
                            changed = true
                        } else {
                            keep.put(o)
                        }
                    } else {
                        keep.put(o)
                    }
                }
                if (changed) {
                    sp.edit().putString("pending_media_del_v1", keep.toString()).apply()
                }
            } catch (_: Throwable) {}
        }
    }

    private fun downloadMediaMessageLocallyAsync(
        ctx: Context,
        friendUid: String,
        msg: DirectChatMessage,
        silent: Boolean = false,
        onReady: ((java.io.File?) -> Unit)? = null
    ) {
        val app = ctx.applicationContext
        val fKey = safeKey(friendUid)
        if (msg.mediaLocalPath.isNotBlank()) {
            val ex = java.io.File(msg.mediaLocalPath)
            if (ex.exists() && ex.length() > 0L) {
                mainHandler.post { onReady?.invoke(ex) }
                return
            }
        }
        if (!msg.mediaUrl.startsWith("http")) {
            mainHandler.post { onReady?.invoke(null) }
            return
        }
        if (mediaTransferProgress.containsKey(msg.id)) return
        mediaTransferProgress[msg.id] = 2
        if (!silent) notifyChatUpdated(fKey)

        mediaIoExec.execute {
            var conn: HttpURLConnection? = null
            var savedFile: java.io.File? = null
            try {
                val safeName = msg.mediaFileName.replace(Regex("[^A-Za-z0-9._-]"), "_").takeLast(44).ifBlank {
                    when (msg.mediaType) {
                        "IMAGE" -> "photo.jpg"
                        "VIDEO" -> "video.mp4"
                        "PDF" -> "document.pdf"
                        else -> "file.bin"
                    }
                }
                val dst = java.io.File(getChatMediaDir(app), "dl_${msg.id}_$safeName")
                val tmp = java.io.File(getChatMediaDir(app), "tmp_${msg.id}_$safeName")
                conn = (URL(msg.mediaUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 90_000
                    instanceFollowRedirects = true
                }
                if (conn.responseCode in 200..299) {
                    val total = conn.contentLengthLong.takeIf { it > 0L } ?: msg.mediaSizeBytes.coerceAtLeast(1L)
                    conn.inputStream.use { ins ->
                        java.io.BufferedOutputStream(java.io.FileOutputStream(tmp), 64 * 1024).use { bos ->
                            val buf = ByteArray(64 * 1024)
                            var got = 0L
                            var lastPct = 2
                            while (true) {
                                val r = ins.read(buf)
                                if (r <= 0) break
                                bos.write(buf, 0, r)
                                got += r
                                val pct = ((got * 100L) / total).toInt().coerceIn(5, 99)
                                if (pct - lastPct >= 8) {
                                    lastPct = pct
                                    mediaTransferProgress[msg.id] = pct
                                    if (!silent) notifyChatUpdated(fKey)
                                }
                            }
                        }
                    }
                    if (tmp.exists() && tmp.length() > 0L) {
                        if (dst.exists()) dst.delete()
                        tmp.renameTo(dst)
                        savedFile = dst
                    }
                }
            } catch (_: Throwable) {
            } finally {
                try { conn?.disconnect() } catch (_: Throwable) {}
                mediaTransferProgress.remove(msg.id)
            }

            val finalF = savedFile
            if (finalF != null) {
                val cur = getLocalMessagesWith(app, fKey).toMutableList()
                val idx = cur.indexOfFirst { it.id == msg.id }
                if (idx >= 0) {
                    cur[idx] = cur[idx].copy(mediaLocalPath = finalF.absolutePath)
                    saveLocalMessagesWith(app, fKey, cur)
                }
                if (msg.mediaPublicId.isNotBlank()) {
                    scheduleMediaAutoDeleteAfter10Min(app, msg.mediaPublicId, msg.mediaResourceType.ifBlank { "image" })
                }
                notifyChatUpdated(fKey)
            }
            mainHandler.post { onReady?.invoke(finalF) }
        }
    }

    private fun uploadAndSendMediaUrisToFriend(
        activity: Activity,
        friend: FriendProfile,
        uris: List<Uri>,
        captionText: String,
        replyToId: String = "",
        replyToSender: String = "",
        replyToPreview: String = "",
        replyIsQuote: Boolean = false
    ) {
        val app = activity.applicationContext
        val myUid = resolveMyUid(app)
        val myName = resolveMyName(app)
        val fKey = safeKey(friend.uid)

        val metas = uris.map { u ->
            val (nm, sz, mm) = queryUriMeta(app, u)
            val (mt, rt) = classifyChatMediaType(mm, nm)
            Triple(u, Triple(nm, sz, mm), mt to rt)
        }
        val visualBatch = metas.filter { it.third.first == "IMAGE" || it.third.first == "VIDEO" }
        val singleBatch = if (visualBatch.size >= 2) metas.filterNot { it.third.first == "IMAGE" || it.third.first == "VIDEO" } else metas

        // 1. ALWAYS-ON TELEGRAM ALBUM UPLOAD (2..5 photos/videos in ONE mosaic bubble!)
        if (visualBatch.size >= 2) {
            val now = System.currentTimeMillis()
            val msgId = "alb_${now}_${(100..999).random()}"
            val cap = captionText.trim()
            val initArr = JSONArray()
            for ((u, meta, types) in visualBatch) {
                initArr.put(JSONObject().apply {
                    put("mediaType", types.first)
                    put("resourceType", types.second)
                    put("fileName", meta.first)
                    put("sizeBytes", meta.second.coerceAtLeast(0L))
                    put("mime", meta.third)
                    put("uri", u.toString())
                    put("localPath", "")
                    put("url", "")
                    put("publicId", "")
                })
            }
            val totalEstBytes = visualBatch.sumOf { it.second.second.coerceAtLeast(0L) }
            val placeholder = DirectChatMessage(
                id = msgId,
                senderUid = myUid,
                text = cap,
                tsMs = now,
                sentToCloud = false,
                replyToId = replyToId,
                replyToSender = replyToSender,
                replyToPreview = replyToPreview,
                replyIsQuote = replyIsQuote,
                mediaType = "ALBUM",
                mediaFileName = "${visualBatch.size} items",
                mediaSizeBytes = totalEstBytes,
                albumItemsJson = initArr.toString()
            )
            mediaTransferProgress[msgId] = 1
            mediaTransferLabel[msgId] = "0/${visualBatch.size}"
            mediaTransferErrors.remove(msgId)
            val cur = getLocalMessagesWith(app, fKey).toMutableList()
            cur.add(placeholder)
            saveLocalMessagesWith(app, fKey, cur)
            notifyChatUpdated(fKey)
            touchMyPresenceNow(app)

            mediaIoExec.execute {
                val finalArr = JSONArray()
                var totalActual = 0L
                val nItems = visualBatch.size
                try {
                    visualBatch.forEachIndexed { i, (u, meta, types) ->
                        val localF = prepareLocalMediaFileForSend(app, u, "${msgId}_$i", meta.first, types.first)
                            ?: throw RuntimeException("\"${meta.first}\" exceeds limit")
                        totalActual += localF.length()
                        val itemObj = JSONObject().apply {
                            put("mediaType", types.first)
                            put("resourceType", types.second)
                            put("fileName", meta.first)
                            put("sizeBytes", localF.length())
                            put("mime", meta.third)
                            put("localPath", localF.absolutePath)
                            put("url", "")
                            put("publicId", "")
                        }
                        finalArr.put(itemObj)
                    }
                    val curPrep = getLocalMessagesWith(app, fKey).toMutableList()
                    val pIdx = curPrep.indexOfFirst { it.id == msgId }
                    if (pIdx >= 0) {
                        curPrep[pIdx] = curPrep[pIdx].copy(albumItemsJson = finalArr.toString(), mediaSizeBytes = totalActual)
                        saveLocalMessagesWith(app, fKey, curPrep)
                        notifyChatUpdated(fKey)
                    }

                    for (i in 0 until nItems) {
                        val obj = finalArr.getJSONObject(i)
                        val f = java.io.File(obj.getString("localPath"))
                        val resT = obj.optString("resourceType", "image")
                        val mm = obj.optString("mime", "")
                        val uploaded = uploadFileToCloudinaryStreaming(f, resT, mm) { itemPct ->
                            val overall = (((i * 100) + itemPct) / nItems).coerceIn(1, 99)
                            dispatchMediaProgressInPlace(msgId, overall, "${i + 1}/$nItems • ${formatMediaSizeShort(f.length())}")
                        } ?: throw RuntimeException("Upload failed on item ${i + 1}")
                        obj.put("url", uploaded.first)
                        obj.put("publicId", uploaded.second)
                        obj.put("resourceType", uploaded.third)
                    }

                    mediaTransferProgress.remove(msgId)
                    mediaTransferLabel.remove(msgId)

                    val wireArr = JSONArray()
                    for (i in 0 until finalArr.length()) {
                        val o = finalArr.getJSONObject(i)
                        wireArr.put(JSONObject().apply {
                            put("mediaType", o.optString("mediaType"))
                            put("resourceType", o.optString("resourceType"))
                            put("fileName", o.optString("fileName"))
                            put("sizeBytes", o.optLong("sizeBytes"))
                            put("mime", o.optString("mime"))
                            put("url", o.optString("url"))
                            put("publicId", o.optString("publicId"))
                        })
                    }

                    val curDone = getLocalMessagesWith(app, fKey).toMutableList()
                    val dIdx = curDone.indexOfFirst { it.id == msgId }
                    if (dIdx >= 0) {
                        curDone[dIdx] = curDone[dIdx].copy(
                            albumItemsJson = finalArr.toString(),
                            sentToCloud = true
                        )
                        saveLocalMessagesWith(app, fKey, curDone)
                        notifyChatUpdated(fKey)
                    }

                    val payload = hashMapOf<String, Any>(
                        "type" to "MSG",
                        "msgId" to msgId,
                        "fromUid" to myUid,
                        "fromName" to myName,
                        "text" to cap,
                        "tsMs" to now,
                        "replyToId" to replyToId,
                        "replyToSender" to replyToSender,
                        "replyToPreview" to replyToPreview,
                        "replyIsQuote" to replyIsQuote,
                        "mediaType" to "ALBUM",
                        "mediaFileName" to "$nItems items",
                        "mediaSizeBytes" to totalActual,
                        "albumItemsJson" to wireArr.toString()
                    )
                    pushEphemeralBridgePacket(friend.uid, msgId, payload) { ok, err ->
                        if (ok) {
                            triggerVercelChatPushAsync(app, friend, msgId, cap.ifBlank { "Sent $nItems photos/videos" }, null, now, isAiReply = false)
                        } else {
                            mainHandler.post { Toast.makeText(app, "Album send failed: ${err ?: "Check internet"}", Toast.LENGTH_SHORT).show() }
                        }
                    }
                } catch (e: Throwable) {
                    mediaTransferProgress.remove(msgId)
                    mediaTransferLabel.remove(msgId)
                    mediaTransferErrors[msgId] = e.message ?: "Upload failed"
                    notifyChatUpdated(fKey)
                    mainHandler.post { Toast.makeText(app, "Album upload failed: ${e.message ?: "Error"}", Toast.LENGTH_LONG).show() }
                }
            }
        }

        // 2. SINGLE PHOTO / VIDEO / PDF / FILE UPLOADS
        singleBatch.forEachIndexed { idx, (uri, meta, types) ->
            val (origName, rawSize, mime) = meta
            val (mType, resType) = types
            val maxAllowed = if (mType == "PDF" || mType == "FILE") CHAT_RAW_FILE_MAX_BYTES else CHAT_MEDIA_MAX_BYTES
            if (rawSize > maxAllowed) {
                val limMb = (maxAllowed / (1024L * 1024L)).toInt()
                mainHandler.post {
                    Toast.makeText(activity, "\"$origName\" is over ${limMb}MB limit!", Toast.LENGTH_LONG).show()
                }
                return@forEachIndexed
            }
            val now = System.currentTimeMillis() + idx + 10
            val msgId = "med_${now}_${(100..999).random()}"
            val cap = if (visualBatch.size < 2 && idx == 0) captionText.trim() else ""

            val placeholderMsg = DirectChatMessage(
                id = msgId,
                senderUid = myUid,
                text = cap,
                tsMs = now,
                sentToCloud = false,
                replyToId = if (visualBatch.size < 2 && idx == 0) replyToId else "",
                replyToSender = if (visualBatch.size < 2 && idx == 0) replyToSender else "",
                replyToPreview = if (visualBatch.size < 2 && idx == 0) replyToPreview else "",
                replyIsQuote = visualBatch.size < 2 && idx == 0 && replyIsQuote,
                mediaType = mType,
                mediaFileName = origName,
                mediaSizeBytes = rawSize.coerceAtLeast(0L),
                mediaMime = mime,
                mediaResourceType = resType
            )
            mediaTransferProgress[msgId] = 1
            mediaTransferLabel[msgId] = formatMediaSizeShort(rawSize.coerceAtLeast(0L))
            mediaTransferErrors.remove(msgId)
            val cur = getLocalMessagesWith(app, fKey).toMutableList()
            cur.add(placeholderMsg)
            saveLocalMessagesWith(app, fKey, cur)
            notifyChatUpdated(fKey)
            touchMyPresenceNow(app)

            mediaIoExec.execute {
                val localFile = prepareLocalMediaFileForSend(app, uri, msgId, origName, mType)
                if (localFile == null || !localFile.exists()) {
                    mediaTransferProgress.remove(msgId)
                    mediaTransferLabel.remove(msgId)
                    mediaTransferErrors[msgId] = "File exceeds limit or unreadable"
                    notifyChatUpdated(fKey)
                    mainHandler.post { Toast.makeText(app, "Could not prepare \"$origName\"", Toast.LENGTH_LONG).show() }
                    return@execute
                }
                val actualSize = localFile.length()
                val curPrepared = getLocalMessagesWith(app, fKey).toMutableList()
                val pIdx = curPrepared.indexOfFirst { it.id == msgId }
                if (pIdx >= 0) {
                    curPrepared[pIdx] = curPrepared[pIdx].copy(
                        mediaLocalPath = localFile.absolutePath,
                        mediaSizeBytes = actualSize
                    )
                    saveLocalMessagesWith(app, fKey, curPrepared)
                    notifyChatUpdated(fKey)
                }

                try {
                    val sizeStr = formatMediaSizeShort(actualSize)
                    val uploaded = uploadFileToCloudinaryStreaming(
                        file = localFile,
                        resourceType = resType,
                        mimeType = mime
                    ) { pct ->
                        dispatchMediaProgressInPlace(msgId, pct, sizeStr)
                    }
                    if (uploaded == null) throw RuntimeException("Upload failed")
                    val (secureUrl, pubId, finalResType) = uploaded
                    mediaTransferProgress.remove(msgId)
                    mediaTransferLabel.remove(msgId)

                    val curDone = getLocalMessagesWith(app, fKey).toMutableList()
                    val dIdx = curDone.indexOfFirst { it.id == msgId }
                    if (dIdx >= 0) {
                        curDone[dIdx] = curDone[dIdx].copy(
                            mediaUrl = secureUrl,
                            mediaPublicId = pubId,
                            mediaResourceType = finalResType,
                            sentToCloud = true
                        )
                        saveLocalMessagesWith(app, fKey, curDone)
                        notifyChatUpdated(fKey)
                    }

                    val payload = hashMapOf<String, Any>(
                        "type" to "MSG",
                        "msgId" to msgId,
                        "fromUid" to myUid,
                        "fromName" to myName,
                        "text" to cap,
                        "tsMs" to now,
                        "replyToId" to placeholderMsg.replyToId,
                        "replyToSender" to placeholderMsg.replyToSender,
                        "replyToPreview" to placeholderMsg.replyToPreview,
                        "replyIsQuote" to placeholderMsg.replyIsQuote,
                        "mediaType" to mType,
                        "mediaUrl" to secureUrl,
                        "mediaFileName" to origName,
                        "mediaSizeBytes" to actualSize,
                        "mediaMime" to mime,
                        "mediaPublicId" to pubId,
                        "mediaResourceType" to finalResType
                    )
                    pushEphemeralBridgePacket(friend.uid, msgId, payload) { ok, err ->
                        if (ok) {
                            val pushLabel = when (mType) {
                                "IMAGE" -> cap.ifBlank { "Sent a photo" }
                                "VIDEO" -> cap.ifBlank { "Sent a video ($origName)" }
                                "PDF" -> cap.ifBlank { "Sent a PDF: $origName" }
                                else -> cap.ifBlank { "Sent a file: $origName" }
                            }
                            triggerVercelChatPushAsync(app, friend, msgId, pushLabel, null, now, isAiReply = false)
                        } else {
                            mainHandler.post { Toast.makeText(app, "Send failed: ${err ?: "Check internet"}", Toast.LENGTH_SHORT).show() }
                        }
                    }
                } catch (e: Throwable) {
                    mediaTransferProgress.remove(msgId)
                    mediaTransferLabel.remove(msgId)
                    mediaTransferErrors[msgId] = e.message ?: "Upload failed"
                    notifyChatUpdated(fKey)
                    mainHandler.post {
                        Toast.makeText(app, "Upload failed: ${e.message ?: "Network / size limit"}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun resolveChatFileProviderUri(activity: Activity, file: java.io.File): Uri? {
        val auth = "${activity.packageName}.fileprovider"
        try {
            return FileProvider.getUriForFile(activity, auth, file)
        } catch (_: Throwable) {}
        val altDirs = listOfNotNull(activity.cacheDir, activity.externalCacheDir, activity.getExternalFilesDir(null))
        for (d in altDirs) {
            try {
                val target = java.io.File(java.io.File(d, "shared_media").apply { mkdirs() }, file.name)
                if (!target.exists() || target.length() != file.length()) file.copyTo(target, overwrite = true)
                return FileProvider.getUriForFile(activity, auth, target)
            } catch (_: Throwable) {}
        }
        return Uri.fromFile(file)
    }

    @SuppressLint("SetTextI18n")
    private fun openChatMediaViewer(activity: Activity, friendUid: String, m: DirectChatMessage) {
        val blockSsNow = isChatScreenshotBlocked(activity, resolveMyUid(activity), friendUid)
        fun openFileNow(localFile: java.io.File) {
            when (m.mediaType) {
                "IMAGE" -> {
                    val vDlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                    val root = FrameLayout(activity).apply { setBackgroundColor(Color.parseColor("#F505070B")) }
                    val iv = ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setOnClickListener { vDlg.dismiss() }
                    }
                    Glide.with(activity).load(localFile).into(iv)
                    val d = activity.resources.displayMetrics.density
                    val btnSave = TextView(activity).apply {
                        text = "Save"; setTextColor(Color.WHITE); textSize = 12.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                        background = GradientDrawable().apply { cornerRadius = (20 * d); setColor(Color.parseColor("#AA10B981")) }
                        setPadding((14 * d).toInt(), (8 * d).toInt(), (14 * d).toInt(), (8 * d).toInt())
                        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (40 * d).toInt(), Gravity.TOP or Gravity.END).apply {
                            topMargin = (38 * d).toInt(); marginEnd = (66 * d).toInt()
                        }
                        setOnClickListener { saveMediaFileToGallery(activity, localFile, "IMAGE", m.mediaFileName) }
                    }
                    val btnClose = TextView(activity).apply {
                        text = "✕"; setTextColor(Color.WHITE); textSize = 18f; gravity = Gravity.CENTER
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#88000000")) }
                        layoutParams = FrameLayout.LayoutParams((40 * d).toInt(), (40 * d).toInt(), Gravity.TOP or Gravity.END).apply {
                            topMargin = (38 * d).toInt(); marginEnd = (16 * d).toInt()
                        }
                        setOnClickListener { vDlg.dismiss() }
                    }
                    root.addView(iv); root.addView(btnSave); root.addView(btnClose)
                    vDlg.setContentView(root)
                    if (blockSsNow) vDlg.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    vDlg.show()
                }
                "VIDEO" -> {
                    val vDlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                    val root = FrameLayout(activity).apply { setBackgroundColor(Color.BLACK) }
                    val vv = VideoView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER)
                        setVideoPath(localFile.absolutePath)
                        val mc = android.widget.MediaController(activity)
                        mc.setAnchorView(this)
                        setMediaController(mc)
                        setOnPreparedListener { mp -> mp.isLooping = false; start() }
                    }
                    val d = activity.resources.displayMetrics.density
                    val btnSave = TextView(activity).apply {
                        text = "Save"; setTextColor(Color.WHITE); textSize = 12.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                        background = GradientDrawable().apply { cornerRadius = (20 * d); setColor(Color.parseColor("#AA10B981")) }
                        setPadding((14 * d).toInt(), (8 * d).toInt(), (14 * d).toInt(), (8 * d).toInt())
                        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (40 * d).toInt(), Gravity.TOP or Gravity.END).apply {
                            topMargin = (38 * d).toInt(); marginEnd = (66 * d).toInt()
                        }
                        setOnClickListener { saveMediaFileToGallery(activity, localFile, "VIDEO", m.mediaFileName) }
                    }
                    val btnClose = TextView(activity).apply {
                        text = "✕"; setTextColor(Color.WHITE); textSize = 18f; gravity = Gravity.CENTER
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#88000000")) }
                        layoutParams = FrameLayout.LayoutParams((40 * d).toInt(), (40 * d).toInt(), Gravity.TOP or Gravity.END).apply {
                            topMargin = (38 * d).toInt(); marginEnd = (16 * d).toInt()
                        }
                        setOnClickListener { try { vv.stopPlayback() } catch (_: Throwable) {}; vDlg.dismiss() }
                    }
                    root.addView(vv); root.addView(btnSave); root.addView(btnClose)
                    vDlg.setContentView(root)
                    if (blockSsNow) vDlg.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    vDlg.show()
                }
                "PDF" -> {
                    try {
                        val contentUri = resolveChatFileProviderUri(activity, localFile) ?: Uri.fromFile(localFile)
                        val intent = Intent(activity, PdfReaderActivity::class.java).apply {
                            putExtra(PdfReaderActivity.EXTRA_PDF_URI, contentUri.toString())
                            putExtra(PdfReaderActivity.EXTRA_PDF_TITLE, m.mediaFileName.ifBlank { "Chat PDF" })
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        activity.startActivity(intent)
                    } catch (_: Throwable) {
                        Toast.makeText(activity, "Could not open PDF in built-in reader", Toast.LENGTH_SHORT).show()
                    }
                }
                else -> {
                    try {
                        val contentUri = resolveChatFileProviderUri(activity, localFile) ?: return
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(contentUri, m.mediaMime.ifBlank { "*/*" })
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        activity.startActivity(Intent.createChooser(intent, "Open ${m.mediaFileName.ifBlank { "File" }}"))
                    } catch (_: Throwable) {
                        Toast.makeText(activity, "No app installed to open this file", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        val existing = m.mediaLocalPath.takeIf { it.isNotBlank() }?.let { java.io.File(it) }
        if (existing != null && existing.exists() && existing.length() > 0L) {
            openFileNow(existing)
        } else if (m.mediaUrl.startsWith("http")) {
            Toast.makeText(activity, "Downloading ${m.mediaFileName.ifBlank { "media" }}...", Toast.LENGTH_SHORT).show()
            downloadMediaMessageLocallyAsync(activity, friendUid, m, silent = false) { f ->
                if (f != null && f.exists()) openFileNow(f)
                else Toast.makeText(activity, "Media expired or download failed", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(activity, "Media not ready yet", Toast.LENGTH_SHORT).show()
        }
    }

    @SuppressLint("SetTextI18n")
    private fun openAlbumGalleryViewer(activity: Activity, friendUid: String, m: DirectChatMessage, startIndex: Int) {
        val arr = try { JSONArray(m.albumItemsJson.ifBlank { "[]" }) } catch (_: Throwable) { JSONArray() }
        if (arr.length() == 0) return
        var curIdx = startIndex.coerceIn(0, arr.length() - 1)
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        val vDlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val root = FrameLayout(activity).apply { setBackgroundColor(Color.parseColor("#F805070B")) }
        val contentSlot = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val tvCounter = TextView(activity).apply {
            setTextColor(Color.WHITE); textSize = 13.5f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#88000000")) }
            setPadding(dp(12), dp(6), dp(12), dp(6))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                topMargin = dp(40); marginStart = dp(16)
            }
        }
        var activeVideo: VideoView? = null
        fun renderSlide() {
            try { activeVideo?.stopPlayback() } catch (_: Throwable) {}
            activeVideo = null
            contentSlot.removeAllViews()
            val item = arr.optJSONObject(curIdx) ?: return
            val mType = item.optString("mediaType", "IMAGE")
            val lp = item.optString("localPath", "")
            val url = item.optString("url", "")
            val sz = formatMediaSizeShort(item.optLong("sizeBytes", 0L))
            tvCounter.text = "${curIdx + 1} / ${arr.length()}${if (sz.isNotBlank()) " • $sz" else ""}"
            val localFile = lp.takeIf { it.isNotBlank() }?.let { java.io.File(it) }?.takeIf { it.exists() }
            if (mType == "VIDEO") {
                val vv = VideoView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER)
                    if (localFile != null) setVideoPath(localFile.absolutePath)
                    else if (url.startsWith("http")) setVideoURI(Uri.parse(url))
                    val mc = android.widget.MediaController(activity)
                    mc.setAnchorView(this)
                    setMediaController(mc)
                    setOnPreparedListener { start() }
                }
                activeVideo = vv
                contentSlot.addView(vv)
            } else {
                val iv = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
                val src: Any? = localFile ?: url.takeIf { it.startsWith("http") }
                if (src != null) Glide.with(activity).load(src).into(iv)
                contentSlot.addView(iv)
            }
        }
        val btnSaveSlide = TextView(activity).apply {
            text = "Save"; setTextColor(Color.WHITE); textSize = 12.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(Color.parseColor("#AA10B981")) }
            setPadding(dp(14), dp(8), dp(14), dp(8))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40), Gravity.TOP or Gravity.END).apply {
                topMargin = dp(38); marginEnd = dp(66)
            }
            setOnClickListener {
                val item = arr.optJSONObject(curIdx) ?: return@setOnClickListener
                val lp = item.optString("localPath", "")
                val f = lp.takeIf { it.isNotBlank() }?.let { java.io.File(it) }?.takeIf { it.exists() }
                if (f != null) {
                    saveMediaFileToGallery(activity, f, item.optString("mediaType", "IMAGE"), item.optString("fileName", ""))
                } else {
                    Toast.makeText(activity, "Downloading item first...", Toast.LENGTH_SHORT).show()
                    downloadAlbumLocallyAsync(activity, friendUid, m)
                }
            }
        }
        val btnClose = TextView(activity).apply {
            text = "✕"; setTextColor(Color.WHITE); textSize = 18f; gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#88000000")) }
            layoutParams = FrameLayout.LayoutParams(dp(40), dp(40), Gravity.TOP or Gravity.END).apply {
                topMargin = dp(38); marginEnd = dp(16)
            }
            setOnClickListener { try { activeVideo?.stopPlayback() } catch (_: Throwable) {}; vDlg.dismiss() }
        }
        val btnPrev = TextView(activity).apply {
            text = "‹"; setTextColor(Color.WHITE); textSize = 26f; gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#77000000")) }
            layoutParams = FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER_VERTICAL or Gravity.START).apply { marginStart = dp(10) }
            setOnClickListener { curIdx = if (curIdx <= 0) arr.length() - 1 else curIdx - 1; renderSlide() }
        }
        val btnNext = TextView(activity).apply {
            text = "›"; setTextColor(Color.WHITE); textSize = 26f; gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#77000000")) }
            layoutParams = FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER_VERTICAL or Gravity.END).apply { marginEnd = dp(10) }
            setOnClickListener { curIdx = if (curIdx >= arr.length() - 1) 0 else curIdx + 1; renderSlide() }
        }
        root.addView(contentSlot); root.addView(tvCounter); root.addView(btnSaveSlide); root.addView(btnClose)
        if (arr.length() > 1) { root.addView(btnPrev); root.addView(btnNext) }
        renderSlide()
        vDlg.setContentView(root)
        if (isChatScreenshotBlocked(activity, resolveMyUid(activity), friendUid)) {
            vDlg.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        vDlg.show()
    }

    private class CircularProgressRingView(ctx: Context) : View(ctx) {
        private val d = ctx.resources.displayMetrics.density
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#AA0B1220")
            style = Paint.Style.FILL
        }
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#44FFFFFF")
            style = Paint.Style.STROKE
            strokeWidth = 3.2f * d
        }
        private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#38BDF8")
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 3.6f * d
        }
        private val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = 11.5f * d
            typeface = Typeface.DEFAULT_BOLD
        }
        private val rect = RectF()
        var progress: Int = 0
            set(value) {
                val c = value.coerceIn(0, 100)
                if (field != c) {
                    field = c
                    postInvalidateOnAnimation()
                }
            }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val cx = w / 2f; val cy = h / 2f
            val r = (minOf(w, h) / 2f) - 4f * d
            canvas.drawCircle(cx, cy, r + 2f * d, bgPaint)
            rect.set(cx - r, cy - r, cx + r, cy + r)
            canvas.drawArc(rect, 0f, 360f, false, trackPaint)
            val sweep = (progress.coerceAtLeast(4) / 100f) * 360f
            canvas.drawArc(rect, -90f, sweep, false, arcPaint)
            val fm = txtPaint.fontMetrics
            val ty = cy - (fm.ascent + fm.descent) / 2f
            canvas.drawText("$progress%", cx, ty, txtPaint)
        }
    }

    private class DustDisintegrateView(
        ctx: Context,
        private val startX: Float,
        private val startY: Float,
        private val boxW: Float,
        private val boxH: Float,
        baseColor: Int
    ) : View(ctx) {
        private val count = 52
        private val px = FloatArray(count)
        private val py = FloatArray(count)
        private val vx = FloatArray(count)
        private val vy = FloatArray(count)
        private val rad = FloatArray(count)
        private val cols = IntArray(count)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private var frac = 0f

        init {
            val rnd = Random()
            val d = ctx.resources.displayMetrics.density
            val palette = intArrayOf(baseColor, Color.parseColor("#93C5FD"), Color.parseColor("#FDE047"), Color.WHITE)
            for (i in 0 until count) {
                px[i] = startX + rnd.nextFloat() * boxW.coerceAtLeast(20f)
                py[i] = startY + rnd.nextFloat() * boxH.coerceAtLeast(16f)
                vx[i] = (rnd.nextFloat() - 0.35f) * 85f * d
                vy[i] = (-18f - rnd.nextFloat() * 64f) * d
                rad[i] = (1.6f + rnd.nextFloat() * 2.8f) * d
                cols[i] = palette[i % palette.size]
            }
        }

        fun startAndCleanup(parent: ViewGroup) {
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 390L
                interpolator = DecelerateInterpolator(1.3f)
                addUpdateListener { a ->
                    frac = a.animatedValue as Float
                    invalidate()
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        try { parent.removeView(this@DustDisintegrateView) } catch (_: Throwable) {}
                    }
                })
                start()
            }
        }

        override fun onDraw(canvas: Canvas) {
            val alpha = ((1f - frac) * 255f).toInt().coerceIn(0, 255)
            for (i in 0 until count) {
                paint.color = cols[i]
                paint.alpha = alpha
                val cx = px[i] + vx[i] * frac
                val cy = py[i] + vy[i] * frac
                val rr = rad[i] * (1f - frac * 0.55f)
                canvas.drawCircle(cx, cy, rr, paint)
            }
        }
    }

    @SuppressLint("SetTextI18n")
    private fun showChatLockPinGate(
        activity: Activity,
        title: String,
        subtitle: String,
        isSetupMode: Boolean,
        lightMode: Boolean,
        onSuccess: (String) -> Unit
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val pDlg = Dialog(activity)
        pDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val inkCol = if (lightMode) Color.parseColor("#0F172A") else Color.parseColor("#F1F5F9")
        val subCol = if (lightMode) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        val cardBg = if (lightMode) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC")) else intArrayOf(Color.parseColor("#161D2E"), Color.parseColor("#0C101A"))
        val strokeCol = if (lightMode) Color.parseColor("#200F172A") else Color.parseColor("#2AFFFFFF")
        val inputBg = if (lightMode) Color.parseColor("#F1F5F9") else Color.parseColor("#1D2538")
        val accentBlue = Color.parseColor("#2563EB")

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, cardBg).apply {
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), strokeCol)
            }
            setPadding(dp(22), dp(22), dp(22), dp(18))
        }
        card.addView(FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)).apply { bottomMargin = dp(12) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(30, 37, 99, 235))
                setStroke(dp(1), Color.argb(90, 37, 99, 235))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                setImageDrawable(FzGlyph("lock", accentBlue))
            })
        })
        card.addView(TextView(activity).apply {
            text = title; setTextColor(inkCol); textSize = 17.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
        })
        card.addView(TextView(activity).apply {
            text = subtitle; setTextColor(subCol); textSize = 12.2f; gravity = Gravity.CENTER
            setPadding(dp(6), dp(5), dp(6), dp(14))
        })

        val etPin = EditText(activity).apply {
            hint = "• • • •"
            setHintTextColor(subCol)
            setTextColor(inkCol)
            textSize = 22f
            letterSpacing = 0.45f
            gravity = Gravity.CENTER
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(android.text.InputFilter.LengthFilter(4))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(inputBg)
                setStroke(dp(1), Color.parseColor("#553B82F6"))
            }
            setPadding(dp(16), dp(12), dp(16), dp(12))
            layoutParams = LinearLayout.LayoutParams(dp(188), ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        val tvErr = TextView(activity).apply {
            text = ""
            setTextColor(Color.parseColor("#EF4444"))
            textSize = 11.4f
            setTypeface(null, Typeface.BOLD)
            visibility = View.GONE
            setPadding(0, 0, 0, dp(8))
        }
        card.addView(etPin)
        card.addView(tvErr)

        val btnRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        val btnCancel = TextView(activity).apply {
            text = "Cancel"; gravity = Gravity.CENTER; setTextColor(inkCol); textSize = 13f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(inputBg) }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            setOnClickListener { pDlg.dismiss() }
        }
        fun verifyOrSave() {
            val entered = etPin.text.toString().trim()
            if (entered.length != 4 || !entered.all { it.isDigit() }) {
                tvErr.text = "Enter a 4-digit PIN"; tvErr.visibility = View.VISIBLE
                return
            }
            if (isSetupMode) {
                setChatLockPin(activity, entered)
                pDlg.dismiss()
                onSuccess(entered)
            } else {
                val saved = getChatLockPin(activity)
                if (saved.isBlank() || entered == saved) {
                    pDlg.dismiss()
                    onSuccess(entered)
                } else {
                    etPin.setText("")
                    tvErr.text = "Incorrect PIN. Try again."; tvErr.visibility = View.VISIBLE
                    card.animate().translationX(dp(10).toFloat()).setDuration(50L).withEndAction {
                        card.animate().translationX(-dp(10).toFloat()).setDuration(50L).withEndAction {
                            card.animate().translationX(0f).setDuration(50L).start()
                        }.start()
                    }.start()
                }
            }
        }
        val btnConfirm = TextView(activity).apply {
            text = if (isSetupMode) "Set PIN" else "Unlock"
            gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#3B82F6"), accentBlue)
            ).apply { cornerRadius = dp(14).toFloat() }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { verifyOrSave() }
        }
        etPin.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                if (tvErr.visibility == View.VISIBLE) tvErr.visibility = View.GONE
                if (!isSetupMode && (s?.length ?: 0) == 4) {
                    mainHandler.postDelayed({ if (pDlg.isShowing) verifyOrSave() }, 110L)
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        btnRow.addView(btnCancel); btnRow.addView(btnConfirm)
        card.addView(btnRow)

        pDlg.setContentView(card)
        pDlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.CENTER)
            setLayout((activity.resources.displayMetrics.widthPixels * 0.84f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.62f)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        }
        pDlg.show()
        etPin.requestFocus()
    }

    private fun ensureCustomEmojisScanned(ctx: Context) {
        if (customEmojiScanned) return
        synchronized(this) {
            if (customEmojiScanned) return
            try {
                val files = ctx.applicationContext.assets.list("emojis") ?: emptyArray()
                val byBase = HashMap<String, String>()
                for (fn in files) {
                    val low = fn.lowercase(Locale.ENGLISH)
                    if (low.endsWith(".png") || low.endsWith(".webp") || low.endsWith(".jpg") || low.endsWith(".jpeg")) {
                        val base = low.substringBeforeLast('.')
                        if (!byBase.containsKey(base) || low.endsWith(".webp") || low.endsWith(".png")) {
                            byBase[base] = "emojis/$fn"
                        }
                    }
                }
                val matchMap = LinkedHashMap<String, String>()
                for ((uni, baseName, _) in CUSTOM_EMOJI_REGISTRY) {
                    val assetPath = byBase[baseName]
                    if (assetPath != null) {
                        availableCustomEmojiAssets[uni] = assetPath
                        matchMap[uni] = assetPath
                        val noFe0f = uni.replace("\uFE0F", "")
                        if (noFe0f != uni && noFe0f.isNotEmpty() && !matchMap.containsKey(noFe0f)) {
                            matchMap[noFe0f] = assetPath
                        }
                    }
                }
                val sortedList = matchMap.entries
                    .sortedByDescending { it.key.length }
                    .map { it.key to it.value }
                sortedActiveEmojiMatchers = sortedList
                val byFirst = HashMap<Char, MutableList<Pair<String, String>>>()
                for (pair in sortedList) {
                    if (pair.first.isNotEmpty()) {
                        byFirst.getOrPut(pair.first[0]) { ArrayList() }.add(pair)
                    }
                }
                emojiMatchersByFirstChar = byFirst
            } catch (_: Throwable) {}
            customEmojiScanned = true
        }
    }

    /**
     * Automatic In-App Emoji Cleaner & Tight-Cropper (runs ONCE per emoji & caches in LruCache!):
     * 1. Removes opaque solid black or white matte borders via edge BFS flood-fill + 1px anti-alias feathering.
     * 2. Detects & erases tiny disconnected bottom-right corner watermarks (e.g. sparkle icons) without touching emoji details.
     * 3. Tightly crops all empty/transparent outer padding into a crisp centered square so every emoji fits edge-to-edge!
     */
    private fun trimAndCleanEmojiBitmap(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 16 || h < 16 || w > 1024 || h > 1024) return src
        return try {
            val n = w * h
            val pixels = IntArray(n)
            src.getPixels(pixels, 0, w, 0, 0, w, h)

            fun maxCh(c: Int): Int {
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF
                return maxOf(r, maxOf(g, b))
            }
            fun minCh(c: Int): Int {
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF
                return minOf(r, minOf(g, b))
            }

            val c0 = pixels[0]
            val c1 = pixels[w - 1]
            val c2 = pixels[(h - 1) * w]
            val c3 = pixels[n - 1]
            val opaqueDarkBg = ((c0 ushr 24) >= 240 && maxCh(c0) <= 32) &&
                ((c1 ushr 24) >= 240 && maxCh(c1) <= 32) &&
                ((c2 ushr 24) >= 240 && maxCh(c2) <= 32) &&
                ((c3 ushr 24) >= 240 && maxCh(c3) <= 32)
            val opaqueLightBg = !opaqueDarkBg &&
                ((c0 ushr 24) >= 240 && minCh(c0) >= 235) &&
                ((c1 ushr 24) >= 240 && minCh(c1) >= 235) &&
                ((c2 ushr 24) >= 240 && minCh(c2) >= 235) &&
                ((c3 ushr 24) >= 240 && minCh(c3) >= 235)

            if (opaqueDarkBg || opaqueLightBg) {
                val bg = BooleanArray(n)
                val queue = IntArray(n)
                var head = 0
                var tail = 0
                fun isBgColor(c: Int): Boolean =
                    if (opaqueDarkBg) maxCh(c) <= 34 else minCh(c) >= 228

                for (x in 0 until w) {
                    val topIdx = x
                    if (!bg[topIdx] && isBgColor(pixels[topIdx])) { bg[topIdx] = true; queue[tail++] = topIdx }
                    val botIdx = (h - 1) * w + x
                    if (!bg[botIdx] && isBgColor(pixels[botIdx])) { bg[botIdx] = true; queue[tail++] = botIdx }
                }
                for (y in 0 until h) {
                    val lIdx = y * w
                    if (!bg[lIdx] && isBgColor(pixels[lIdx])) { bg[lIdx] = true; queue[tail++] = lIdx }
                    val rIdx = y * w + (w - 1)
                    if (!bg[rIdx] && isBgColor(pixels[rIdx])) { bg[rIdx] = true; queue[tail++] = rIdx }
                }
                while (head < tail) {
                    val idx = queue[head++]
                    val cx = idx % w
                    val cy = idx / w
                    if (cx > 0) {
                        val ni = idx - 1
                        if (!bg[ni] && isBgColor(pixels[ni])) { bg[ni] = true; queue[tail++] = ni }
                    }
                    if (cx + 1 < w) {
                        val ni = idx + 1
                        if (!bg[ni] && isBgColor(pixels[ni])) { bg[ni] = true; queue[tail++] = ni }
                    }
                    if (cy > 0) {
                        val ni = idx - w
                        if (!bg[ni] && isBgColor(pixels[ni])) { bg[ni] = true; queue[tail++] = ni }
                    }
                    if (cy + 1 < h) {
                        val ni = idx + w
                        if (!bg[ni] && isBgColor(pixels[ni])) { bg[ni] = true; queue[tail++] = ni }
                    }
                }
                for (i in 0 until n) {
                    if (bg[i]) pixels[i] = 0
                }
                // Soft 1px edge anti-aliasing so zero jagged black/white halo remains
                for (y in 1 until h - 1) {
                    val rowOff = y * w
                    for (x in 1 until w - 1) {
                        val i = rowOff + x
                        if (!bg[i] && (bg[i - 1] || bg[i + 1] || bg[i - w] || bg[i + w])) {
                            val c = pixels[i]
                            val a = (c ushr 24) and 0xFF
                            if (opaqueDarkBg) {
                                val lum = maxCh(c)
                                if (lum < 72) {
                                    val na = ((a * lum) / 72).coerceIn(0, 255)
                                    pixels[i] = (na shl 24) or (c and 0x00FFFFFF)
                                }
                            } else {
                                val inv = 255 - minCh(c)
                                if (inv < 52) {
                                    val na = ((a * inv) / 52).coerceIn(0, 255)
                                    pixels[i] = (na shl 24) or (c and 0x00FFFFFF)
                                }
                            }
                        }
                    }
                }
            }

            // Remove small disconnected corner watermark (e.g. tiny bottom-right sparkle in generated PNGs)
            val vis = BooleanArray(n) { ((pixels[it] ushr 24) and 0xFF) > 24 }
            val seen = BooleanArray(n)
            val compQueue = IntArray(n)
            val compPts = IntArray(n)
            val brMinX = (w * 0.72f).toInt()
            val brMinY = (h * 0.72f).toInt()
            val smallThresh = (n * 0.015f).toInt().coerceAtLeast(180)
            for (y in brMinY until h) {
                val rowOff = y * w
                for (x in brMinX until w) {
                    val start = rowOff + x
                    if (vis[start] && !seen[start]) {
                        var qh = 0; var qt = 0; var cnt = 0
                        var cMinX = x; var cMinY = y
                        seen[start] = true
                        compQueue[qt++] = start
                        while (qh < qt) {
                            val idx = compQueue[qh++]
                            if (cnt < compPts.size) compPts[cnt++] = idx
                            val cx = idx % w; val cy = idx / w
                            if (cx < cMinX) cMinX = cx
                            if (cy < cMinY) cMinY = cy
                            if (cx > 0) { val ni = idx - 1; if (vis[ni] && !seen[ni]) { seen[ni] = true; compQueue[qt++] = ni } }
                            if (cx + 1 < w) { val ni = idx + 1; if (vis[ni] && !seen[ni]) { seen[ni] = true; compQueue[qt++] = ni } }
                            if (cy > 0) { val ni = idx - w; if (vis[ni] && !seen[ni]) { seen[ni] = true; compQueue[qt++] = ni } }
                            if (cy + 1 < h) { val ni = idx + w; if (vis[ni] && !seen[ni]) { seen[ni] = true; compQueue[qt++] = ni } }
                        }
                        if (cnt < smallThresh && cMinX >= brMinX && cMinY >= brMinY) {
                            for (k in 0 until cnt) {
                                pixels[compPts[k]] = 0
                                vis[compPts[k]] = false
                            }
                        }
                    }
                }
            }

            // Tight Bounding Box Crop + Centered Square Padding (2.5% breathing margin!)
            var minX = w; var minY = h; var maxX = -1; var maxY = -1
            for (y in 0 until h) {
                val rowOff = y * w
                for (x in 0 until w) {
                    if (((pixels[rowOff + x] ushr 24) and 0xFF) > 24) {
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                }
            }
            if (maxX <= minX || maxY <= minY) return src

            val cleanedFull = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            cleanedFull.setPixels(pixels, 0, w, 0, 0, w, h)

            val cw = maxX - minX + 1
            val ch = maxY - minY + 1
            val side = maxOf(cw, ch)
            val pad = (side * 0.025f).toInt().coerceAtLeast(2)
            val outSide = side + pad * 2
            val outBmp = Bitmap.createBitmap(outSide, outSide, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outBmp)
            val dstLeft = (outSide - cw) / 2
            val dstTop = (outSide - ch) / 2
            val srcRect = android.graphics.Rect(minX, minY, maxX + 1, maxY + 1)
            val dstRect = android.graphics.Rect(dstLeft, dstTop, dstLeft + cw, dstTop + ch)
            canvas.drawBitmap(cleanedFull, srcRect, dstRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            if (cleanedFull !== src) cleanedFull.recycle()
            outBmp
        } catch (_: Throwable) {
            src
        }
    }

    private fun getCleanEmojiCacheFile(ctx: Context, assetPath: String): java.io.File {
        val dir = java.io.File(ctx.applicationContext.cacheDir, "nova_clean_emojis_v1")
        if (!dir.exists()) try { dir.mkdirs() } catch (_: Throwable) {}
        val safeName = assetPath.replace('/', '_').replace('.', '_') + ".png"
        return java.io.File(dir, safeName)
    }

    private fun loadCustomEmojiBitmap(ctx: Context, assetPath: String): Bitmap? {
        customEmojiBitmapCache.get(assetPath)?.let { return it }
        return try {
            val app = ctx.applicationContext
            val diskFile = getCleanEmojiCacheFile(app, assetPath)
            if (diskFile.exists() && diskFile.length() > 120L) {
                val cachedBmp = BitmapFactory.decodeFile(diskFile.absolutePath)
                if (cachedBmp != null) {
                    customEmojiBitmapCache.put(assetPath, cachedBmp)
                    return cachedBmp
                }
            }
            app.assets.open(assetPath).use { stream ->
                val rawBmp = BitmapFactory.decodeStream(stream) ?: return null
                val cleanBmp = trimAndCleanEmojiBitmap(rawBmp)
                if (cleanBmp !== rawBmp) {
                    try { rawBmp.recycle() } catch (_: Throwable) {}
                }
                val finalBmp = if (cleanBmp.width > 128 || cleanBmp.height > 128) {
                    val scaled = Bitmap.createScaledBitmap(cleanBmp, 128, 128, true)
                    if (scaled !== cleanBmp) try { cleanBmp.recycle() } catch (_: Throwable) {}
                    scaled
                } else cleanBmp
                customEmojiBitmapCache.put(assetPath, finalBmp)
                // Persist trimmed PNG asynchronously so future app launches load in <0.5ms with ZERO BFS loops!
                ioExec.execute {
                    try {
                        java.io.FileOutputStream(diskFile).use { fos ->
                            finalBmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                        }
                    } catch (_: Throwable) {}
                }
                finalBmp
            }
        } catch (_: Throwable) {
            null
        }
    }

    private class CenteredEmojiSpan(
        drawable: Drawable,
        private val liftPx: Int = 0,
        val assetKey: String = ""
    ) : ImageSpan(drawable, ALIGN_BASELINE) {
        override fun getSize(
            paint: Paint,
            text: CharSequence?,
            start: Int,
            end: Int,
            fm: Paint.FontMetricsInt?
        ): Int {
            val rect = drawable.bounds
            if (fm != null) {
                val pfm = paint.fontMetricsInt
                val fontH = pfm.descent - pfm.ascent
                val drH = rect.height()
                if (drH > fontH) {
                    val halfExtra = (drH - fontH) / 2 + 2
                    fm.ascent = pfm.ascent - halfExtra - liftPx
                    fm.top = fm.ascent
                    fm.descent = pfm.descent + halfExtra - liftPx
                    fm.bottom = fm.descent
                } else {
                    fm.ascent = pfm.ascent
                    fm.top = pfm.top
                    fm.descent = pfm.descent
                    fm.bottom = pfm.bottom
                }
            }
            return rect.width()
        }

        override fun draw(
            canvas: Canvas,
            text: CharSequence,
            start: Int,
            end: Int,
            x: Float,
            top: Int,
            y: Int,
            bottom: Int,
            paint: Paint
        ) {
            val d = drawable
            canvas.save()
            val fm = paint.fontMetricsInt
            val centerY = y + (fm.descent + fm.ascent) / 2
            val transY = centerY - d.bounds.height() / 2 - liftPx
            canvas.translate(x, transY.toFloat())
            d.draw(canvas)
            canvas.restore()
        }
    }

    private fun countPureShortEmojiMessage(raw: String): Int {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 22) return 0
        // 0.001ms fast-path for normal text (English / Hinglish / Devanagari)
        if (!containsPossibleEmojiChar(trimmed)) return 0
        var i = 0
        var count = 0
        val n = trimmed.length
        while (i < n) {
            val ch = trimmed[i]
            if (ch == ' ' || ch == '\uFE0F') { i++; continue }
            var matchedLen = 0
            for (tok in SORTED_EMOJI_TOKENS) {
                if (trimmed.startsWith(tok, i)) {
                    matchedLen = tok.length
                    break
                }
            }
            if (matchedLen == 0) return 0
            count++
            if (count > 3) return 0
            i += matchedLen
        }
        return if (count in 1..3) count else 0
    }

    private fun isPureShortEmojiMessage(raw: String): Boolean = countPureShortEmojiMessage(raw) in 1..3

    private fun scanEmojiMatchesFast(raw: String): ArrayList<Triple<Int, Int, String>> {
        val out = ArrayList<Triple<Int, Int, String>>()
        val byFirst = emojiMatchersByFirstChar
        if (raw.isEmpty() || byFirst.isEmpty() || !containsPossibleEmojiChar(raw)) return out
        var i = 0
        val n = raw.length
        while (i < n) {
            val bucket = byFirst[raw[i]]
            if (bucket != null) {
                var matched: Pair<String, String>? = null
                for (cand in bucket) {
                    if (raw.startsWith(cand.first, i)) {
                        matched = cand
                        break
                    }
                }
                if (matched != null) {
                    out.add(Triple(i, i + matched.first.length, matched.second))
                    i += matched.first.length
                    continue
                }
            }
            i++
        }
        return out
    }

    /**
     * 144Hz Zero-Lag Live VIP Emoji renderer for typing boxes (etMsg & etEd):
     * - 0.001ms instant return for plain English / Hinglish / Hindi typing!
     * - O(len) first-char bucket scan when emojis are present!
     * - Non-blocking async decode if an uncached emoji is typed (never stalls a keystroke!).
     */
    private fun applyCustomEmojisToEditable(
        ctx: Context,
        editable: Editable,
        emojiPx: Int,
        liftPx: Int,
        onAsyncDecoded: (() -> Unit)? = null
    ) {
        if (editable.isEmpty()) return
        val hasCandidateChar = containsPossibleEmojiChar(editable)
        if (!hasCandidateChar) {
            val existing = editable.getSpans(0, editable.length, CenteredEmojiSpan::class.java)
            for (sp in existing) editable.removeSpan(sp)
            return
        }
        ensureCustomEmojisScanned(ctx)
        if (emojiMatchersByFirstChar.isEmpty()) return

        val raw = editable.toString()
        val desired = scanEmojiMatchesFast(raw)

        val existing = editable.getSpans(0, editable.length, CenteredEmojiSpan::class.java)
        val keptKeys = HashSet<String>()
        for (sp in existing) {
            val s = editable.getSpanStart(sp)
            val e = editable.getSpanEnd(sp)
            val exactMatch = desired.any { it.first == s && it.second == e && it.third == sp.assetKey }
            if (exactMatch) {
                keptKeys.add("$s:$e:${sp.assetKey}")
            } else {
                editable.removeSpan(sp)
            }
        }

        val missingPaths = ArrayList<String>()
        for ((idx, endIdx, assetPath) in desired) {
            if (keptKeys.contains("$idx:$endIdx:$assetPath")) continue
            val bmp = customEmojiBitmapCache.get(assetPath)
            if (bmp != null) {
                val bd = BitmapDrawable(ctx.resources, bmp).apply {
                    setBounds(0, 0, emojiPx, emojiPx)
                }
                editable.setSpan(CenteredEmojiSpan(bd, liftPx, assetPath), idx, endIdx, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else if (onAsyncDecoded != null) {
                missingPaths.add(assetPath)
            } else {
                val loaded = loadCustomEmojiBitmap(ctx, assetPath) ?: continue
                val bd = BitmapDrawable(ctx.resources, loaded).apply { setBounds(0, 0, emojiPx, emojiPx) }
                editable.setSpan(CenteredEmojiSpan(bd, liftPx, assetPath), idx, endIdx, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        if (missingPaths.isNotEmpty() && onAsyncDecoded != null) {
            val app = ctx.applicationContext
            ioExec.execute {
                var loadedAny = false
                for (p in missingPaths) {
                    if (loadCustomEmojiBitmap(app, p) != null) loadedAny = true
                }
                if (loadedAny) mainHandler.post { onAsyncDecoded() }
            }
        }
    }

    private val CHAT_URL_RX = Regex("""https?://\S+|www\.\S+""", RegexOption.IGNORE_CASE)

    private fun extractFirstUrlFromText(raw: String): String? {
        val hit = CHAT_URL_RX.find(raw)?.value?.trimEnd('.', ',', ')', ']', '!', '?') ?: return null
        return if (hit.startsWith("http", ignoreCase = true)) hit else "https://$hit"
    }

    private val MD_BOLD2_RX = Regex("""\*\*([^\s*](?:.*?[^\s*])?)\*\*""")
    private val MD_BOLD1_RX = Regex("""(?<!\*)\*([^\s*](?:[^*\n]*?[^\s*])?)\*(?!\*)""")
    private val MD_ITALIC_RX = Regex("""(?<!\w)_([^\s_](?:[^_\n]*?[^\s_])?)_(?!\w)""")
    private val MD_STRIKE_RX = Regex("""~~?([^\s~](?:[^~\n]*?[^\s~])?)~~?""")
    private val MD_CODE_RX = Regex("""`([^`\n]+)`""")

    private fun hasRichBlockSyntaxFast(raw: String): Boolean {
        if (raw.length < 4) return false
        return raw.contains("```") ||
            raw.contains("$$") ||
            raw.contains("\\[") ||
            raw.contains("\\boxed{") ||
            (raw.contains("|") && raw.contains("---"))
    }

    private class ChatRoundedPillSpan(
        private val bgColor: Int,
        private val borderColor: Int,
        private val textColor: Int,
        private val density: Float
    ) : android.text.style.ReplacementSpan() {
        private val padH = 8.5f * density
        private val padV = 2.4f * density
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = bgColor }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.1f * density; color = borderColor }

        override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int {
            val prevS = paint.textSize; val prevB = paint.isFakeBoldText
            paint.textSize = prevS * 0.86f; paint.isFakeBoldText = true
            val w = paint.measureText(text, start, end) + padH * 2f + 4f * density
            if (fm != null) {
                val extra = (padV + 1.5f * density).toInt()
                val pfm = paint.fontMetricsInt
                fm.ascent = minOf(fm.ascent, pfm.ascent - extra)
                fm.top = minOf(fm.top, pfm.top - extra)
                fm.descent = maxOf(fm.descent, pfm.descent + extra)
                fm.bottom = maxOf(fm.bottom, pfm.bottom + extra)
            }
            paint.textSize = prevS; paint.isFakeBoldText = prevB
            return w.toInt()
        }

        override fun draw(canvas: Canvas, text: CharSequence, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
            val prevC = paint.color; val prevS = paint.textSize; val prevB = paint.isFakeBoldText
            paint.textSize = prevS * 0.86f; paint.isFakeBoldText = true
            val tw = paint.measureText(text, start, end)
            val fm = paint.fontMetrics
            val rectTop = y + fm.ascent - padV
            val rectBot = y + fm.descent + padV
            val rect = RectF(x + 2f * density, rectTop, x + 2f * density + tw + padH * 2f, rectBot)
            val pillRad = rect.height() / 2f
            canvas.drawRoundRect(rect, pillRad, pillRad, bgPaint)
            canvas.drawRoundRect(rect, pillRad, pillRad, rimPaint)
            paint.color = textColor
            val textY = rect.centerY() - (fm.ascent + fm.descent) / 2f
            canvas.drawText(text, start, end, rect.left + padH, textY, paint)
            paint.color = prevC; paint.textSize = prevS; paint.isFakeBoldText = prevB
        }
    }

    private class ChatQuoteFlashSpan(
        private val bgColor: Int,
        private val borderColor: Int,
        private val textColor: Int,
        private val density: Float
    ) : android.text.style.ReplacementSpan() {
        private val padH = 4f * density
        private val padV = 1.5f * density
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = bgColor }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * density; color = borderColor }

        override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int {
            return (paint.measureText(text, start, end) + padH * 2f).toInt()
        }

        override fun draw(canvas: Canvas, text: CharSequence, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
            val prevC = paint.color
            val tw = paint.measureText(text, start, end)
            val fm = paint.fontMetrics
            val rect = RectF(x, y + fm.ascent - padV, x + tw + padH * 2f, y + fm.descent + padV)
            val r = 6f * density
            canvas.drawRoundRect(rect, r, r, bgPaint)
            canvas.drawRoundRect(rect, r, r, rimPaint)
            paint.color = textColor
            canvas.drawText(text, start, end, x + padH, y.toFloat(), paint)
            paint.color = prevC
        }
    }

    private val MD_LINK_RX = Regex("""\[([^\]\n]+)\]\((https?://[^\s)]+|www\.[^\s)]+)\)""", RegexOption.IGNORE_CASE)

    private fun hasInlineRichMathOrPillFast(raw: String): Boolean {
        if (raw.length < 3) return false
        return raw.contains("$") || raw.contains("\\") || raw.contains("[[") ||
            raw.contains("](") ||
            raw.startsWith("#") || raw.contains("\n#") ||
            raw.startsWith("> ") || raw.contains("\n> ") ||
            raw.contains("\n---") || raw == "---"
    }

    private fun convertFriendChatLatexSafe(raw: String): String {
        if (!raw.contains("\\") && !raw.contains("$") && !raw.contains("^") && !raw.contains("_")) return raw
        // Protect URLs and inline code spans so underscores/slashes inside links or code are NEVER altered!
        val stash = ArrayList<String>()
        var protectedStr = Regex("""`([^`\n]+)`|https?://\S+|www\.\S+""", RegexOption.IGNORE_CASE).replace(raw) { m ->
            val key = "\uE010STASH${stash.size}\uE011"
            stash.add(m.value)
            key
        }
        protectedStr = NovaAiAssistant.convertLatexSymbolsToUnicode(protectedStr)
        stash.forEachIndexed { idx, orig ->
            protectedStr = protectedStr.replace("\uE010STASH${idx}\uE011", orig)
        }
        return protectedStr
    }

    private fun buildRichChatTextWithCustomEmojis(
        ctx: Context,
        raw: String,
        emojiPx: Int,
        mentionColor: Int,
        liftPx: Int = 0,
        searchHighlightQuery: String = "",
        onDarkBg: Boolean = true
    ): CharSequence {
        val hasMention = raw.contains('@')
        val hasUrl = raw.contains("http", ignoreCase = true) || raw.contains("www.", ignoreCase = true)
        val hasEmoji = containsPossibleEmojiChar(raw)
        val hasMd = raw.contains('*') || raw.contains('_') || raw.contains('~') || raw.contains('`')
        val hasRich = hasInlineRichMathOrPillFast(raw)
        val hasSearch = searchHighlightQuery.isNotBlank()
        if (!hasMention && !hasUrl && !hasEmoji && !hasMd && !hasRich && !hasSearch) return "$raw\u200A"

        // Stash inline `code` spans FIRST so `[[green:Done]]`, `**bold**`, `# Heading`, `---` inside backticks stay literal!
        val inlineCodeStash = ArrayList<String>()
        val stashedInput = if (raw.contains('`')) {
            MD_CODE_RX.replace(raw) { m ->
                val tok = "\uE020C${inlineCodeStash.size}\uE021"
                inlineCodeStash.add(m.groupValues[1])
                tok
            }
        } else raw

        val preText = if (hasRich) convertFriendChatLatexSafe(stashedInput) else stashedInput
        val ssb = SpannableStringBuilder(preText)
        val dNow = ctx.resources.displayMetrics.density

        // Headings (#, ##, ###), blockquotes (> ), bullets (- ), dividers (---)
        if (hasRich) {
            val lineStartOffsets = ArrayList<Pair<Int, Int>>()
            var pos = 0
            val strNow = ssb.toString()
            while (pos <= strNow.length) {
                val nl = strNow.indexOf('\n', pos)
                val end = if (nl < 0) strNow.length else nl
                lineStartOffsets.add(pos to end)
                if (nl < 0) break
                pos = nl + 1
            }
            for ((ls, le) in lineStartOffsets.reversed()) {
                val seg = ssb.substring(ls, le)
                val tr = seg.trim()
                when {
                    tr.startsWith("# ") -> {
                        val hTxt = tr.substring(2).trim()
                        ssb.replace(ls, le, hTxt)
                        ssb.setSpan(StyleSpan(Typeface.BOLD), ls, ls + hTxt.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        ssb.setSpan(android.text.style.RelativeSizeSpan(1.42f), ls, ls + hTxt.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    tr.startsWith("## ") -> {
                        val hTxt = tr.substring(3).trim()
                        ssb.replace(ls, le, hTxt)
                        ssb.setSpan(StyleSpan(Typeface.BOLD), ls, ls + hTxt.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        ssb.setSpan(android.text.style.RelativeSizeSpan(1.22f), ls, ls + hTxt.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    tr.startsWith("### ") -> {
                        val hTxt = tr.substring(4).trim()
                        ssb.replace(ls, le, hTxt)
                        ssb.setSpan(StyleSpan(Typeface.BOLD), ls, ls + hTxt.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        ssb.setSpan(android.text.style.RelativeSizeSpan(1.08f), ls, ls + hTxt.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    tr == "---" || tr == "***" -> {
                        val div = "──────────────"
                        ssb.replace(ls, le, div)
                        ssb.setSpan(ForegroundColorSpan(Color.argb(120, 148, 163, 184)), ls, ls + div.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    tr.startsWith("> ") -> {
                        val qTxt = "▎ " + tr.substring(2)
                        ssb.replace(ls, le, qTxt)
                        ssb.setSpan(StyleSpan(Typeface.ITALIC), ls, ls + qTxt.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    tr.startsWith("- ") -> {
                        val bTxt = "• " + tr.substring(2)
                        ssb.replace(ls, le, bTxt)
                    }
                }
            }

            // Unescape markdown punctuation like 2\. -> 2.
            val escHits = Regex("""\\([.#*_\-])""").findAll(ssb.toString()).toList().reversed()
            for (em in escHits) {
                ssb.replace(em.range.first, em.range.last + 1, em.groupValues[1])
            }

            // Telegram-style Markdown Links: [Label](https://...)
            val linkHits = MD_LINK_RX.findAll(ssb.toString()).toList().reversed()
            for (lm in linkHits) {
                val s = lm.range.first; val e = lm.range.last + 1
                val label = lm.groupValues[1].trim()
                val rawUrl = lm.groupValues[2].trim()
                val fullUrl = if (rawUrl.startsWith("http", ignoreCase = true)) rawUrl else "https://$rawUrl"
                ssb.replace(s, e, label)
                ssb.setSpan(object : android.text.style.ClickableSpan() {
                    override fun onClick(widget: View) {
                        try {
                            widget.context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fullUrl)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            })
                        } catch (_: Throwable) {}
                    }
                    override fun updateDrawState(ds: android.text.TextPaint) {
                        ds.color = mentionColor
                        ds.isUnderlineText = true
                        ds.isFakeBoldText = true
                    }
                }, s, s + label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            // Boxed formulas ⟪ ... ⟫ (rounded golden pill!)
            val boxHits = Regex("""⟪([^⟫]+)⟫""").findAll(ssb.toString()).toList().reversed()
            for (bm in boxHits) {
                val s = bm.range.first; val e = bm.range.last + 1
                val inner = bm.groupValues[1].trim()
                ssb.replace(s, e, inner)
                val (bBg, bRim, bFg) = if (onDarkBg) {
                    Triple(Color.parseColor("#44FACC15"), Color.parseColor("#AAFEF08A"), Color.parseColor("#FEF9C3"))
                } else {
                    Triple(Color.parseColor("#FEF3C7"), Color.parseColor("#F59E0B"), Color.parseColor("#92400E"))
                }
                ssb.setSpan(ChatRoundedPillSpan(bBg, bRim, bFg, dNow), s, s + inner.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            // Inline rounded colored pills [[tone:Label]] (GOL / Capsule-shaped, crisp on BOTH dark/blue AND white bubbles!)
            val pillHits = Regex("""\[\[([a-zA-Z]+):([^\]]+)\]\]""").findAll(ssb.toString()).toList().reversed()
            for (pm in pillHits) {
                val s = pm.range.first; val e = pm.range.last + 1
                val tone = pm.groupValues[1].lowercase(Locale.ENGLISH)
                val lbl = pm.groupValues[2].trim()
                val (pBg, pRim, pFg) = if (onDarkBg) {
                    when (tone) {
                        "green", "success", "done" -> Triple(Color.parseColor("#4D10B981"), Color.parseColor("#CC34D399"), Color.parseColor("#ECFDF5"))
                        "red", "danger", "error" -> Triple(Color.parseColor("#52EF4444"), Color.parseColor("#CCF87171"), Color.parseColor("#FEF2F2"))
                        "gold", "amber", "warn", "pending" -> Triple(Color.parseColor("#52F59E0B"), Color.parseColor("#CCFBBF24"), Color.parseColor("#FFFBEB"))
                        "purple", "violet" -> Triple(Color.parseColor("#52A855F7"), Color.parseColor("#CCC084FC"), Color.parseColor("#FAF5FF"))
                        else -> Triple(Color.parseColor("#4D38BDF8"), Color.parseColor("#CC7DD3FC"), Color.parseColor("#F0F9FF"))
                    }
                } else {
                    when (tone) {
                        "green", "success", "done" -> Triple(Color.parseColor("#DCFCE7"), Color.parseColor("#4ADE80"), Color.parseColor("#15803D"))
                        "red", "danger", "error" -> Triple(Color.parseColor("#FEE2E2"), Color.parseColor("#F87171"), Color.parseColor("#B91C1C"))
                        "gold", "amber", "warn", "pending" -> Triple(Color.parseColor("#FEF3C7"), Color.parseColor("#F59E0B"), Color.parseColor("#B45309"))
                        "purple", "violet" -> Triple(Color.parseColor("#F3E8FF"), Color.parseColor("#C084FC"), Color.parseColor("#7E22CE"))
                        else -> Triple(Color.parseColor("#E0F2FE"), Color.parseColor("#38BDF8"), Color.parseColor("#0369A1"))
                    }
                }
                ssb.replace(s, e, lbl)
                ssb.setSpan(ChatRoundedPillSpan(pBg, pRim, pFg, dNow), s, s + lbl.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            // Inline math $...$ (currency-safe: skips $50 / $10.50!)
            val mathHits = Regex("""(?<!\$)\$([^$\n]+)\$(?!\$)""").findAll(ssb.toString()).toList().reversed()
            for (mm in mathHits) {
                val cand = mm.groupValues[1]
                val isCurr = cand.isEmpty() || cand.first().isWhitespace() || cand.last().isWhitespace() ||
                    (!cand.any { it in "=+-*/^_\\→⇌αβγθλμπσΩΔ√" } && Regex("""^\d[\d,.]*$""").matches(cand))
                if (!isCurr) {
                    val s = mm.range.first; val e = mm.range.last + 1
                    val inner = cand.trim()
                    ssb.replace(s, e, inner)
                    ssb.setSpan(StyleSpan(Typeface.BOLD), s, s + inner.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    ssb.setSpan(TypefaceSpan("monospace"), s, s + inner.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }

        if (hasMd) {
            fun applyMd(rx: Regex, spanMaker: () -> Any) {
                val hits = rx.findAll(ssb.toString()).toList().reversed()
                for (m in hits) {
                    val s = m.range.first; val e = m.range.last + 1
                    val inner = m.groupValues[1]
                    ssb.replace(s, e, inner)
                    ssb.setSpan(spanMaker(), s, s + inner.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            applyMd(MD_BOLD2_RX) { StyleSpan(Typeface.BOLD) }
            applyMd(MD_BOLD1_RX) { StyleSpan(Typeface.BOLD) }
            applyMd(MD_ITALIC_RX) { StyleSpan(Typeface.ITALIC) }
            applyMd(MD_STRIKE_RX) { StrikethroughSpan() }
        }

        // Restore stashed inline `code` spans as clean monospace chips (untouched by markdown/pills/headings!)
        if (inlineCodeStash.isNotEmpty()) {
            val codeBg = if (onDarkBg) Color.parseColor("#30000000") else Color.parseColor("#E2E8F0")
            for (ci in inlineCodeStash.indices.reversed()) {
                val tok = "\uE020C${ci}\uE021"
                val curStr = ssb.toString()
                val idx = curStr.indexOf(tok)
                if (idx >= 0) {
                    val valTxt = " ${inlineCodeStash[ci]} "
                    ssb.replace(idx, idx + tok.length, valTxt)
                    ssb.setSpan(BackgroundColorSpan(codeBg), idx, idx + valTxt.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    ssb.setSpan(TypefaceSpan("monospace"), idx, idx + valTxt.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        val cleanText = ssb.toString()
        if (hasMention) {
            for (m in NOVA_AI_MENTION_RX.findAll(cleanText)) {
                ssb.setSpan(ForegroundColorSpan(mentionColor), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                ssb.setSpan(StyleSpan(Typeface.BOLD), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        if (hasUrl) {
            for (m in CHAT_URL_RX.findAll(cleanText)) {
                ssb.setSpan(ForegroundColorSpan(mentionColor), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                ssb.setSpan(android.text.style.UnderlineSpan(), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        if (hasSearch) {
            val lowClean = cleanText.lowercase(Locale.ENGLISH)
            val lowQ = searchHighlightQuery.lowercase(Locale.ENGLISH)
            var idx = lowClean.indexOf(lowQ)
            while (idx >= 0) {
                ssb.setSpan(BackgroundColorSpan(Color.parseColor("#CCFEF08A")), idx, idx + lowQ.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                ssb.setSpan(ForegroundColorSpan(Color.parseColor("#0F172A")), idx, idx + lowQ.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                idx = lowClean.indexOf(lowQ, idx + lowQ.length)
            }
        }
        if (hasEmoji) {
            ensureCustomEmojisScanned(ctx)
            val matches = scanEmojiMatchesFast(cleanText)
            for ((idx, endIdx, assetPath) in matches) {
                val bmp = loadCustomEmojiBitmap(ctx, assetPath) ?: continue
                val bd = BitmapDrawable(ctx.resources, bmp).apply {
                    setBounds(0, 0, emojiPx, emojiPx)
                }
                ssb.setSpan(CenteredEmojiSpan(bd, liftPx, assetPath), idx, endIdx, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        ssb.append("\u200A")
        return ssb
    }

    /**
     * Redesigned Dual-Theme Chat Canvas:
     * - Aero Frost Light Mode: Clean ivory-sky mist with subtle ambient radial glow (zero noisy dots!)
     * - Obsidian Midnight Dark Mode: Deep velvet obsidian with soft ambient sapphire glow
     */
    private class ChatWallpaperView(ctx: Context, var lightMode: Boolean) : View(ctx) {
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glowTopPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glowBotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var cachedW = 0
        private var cachedH = 0
        private var cachedLight = !lightMode

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            if (width != cachedW || height != cachedH || cachedLight != lightMode) {
                cachedW = width; cachedH = height; cachedLight = lightMode
                if (lightMode) {
                    bgPaint.shader = LinearGradient(
                        0f, 0f, w * 0.4f, h,
                        intArrayOf(Color.parseColor("#F5F8FD"), Color.parseColor("#ECF2FA"), Color.parseColor("#F3F6FC")),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    glowTopPaint.shader = RadialGradient(
                        w * 0.85f, h * 0.12f, w * 0.72f,
                        intArrayOf(Color.parseColor("#283B82F6"), Color.TRANSPARENT),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    glowBotPaint.shader = RadialGradient(
                        w * 0.14f, h * 0.82f, w * 0.65f,
                        intArrayOf(Color.parseColor("#206366F1"), Color.TRANSPARENT),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                } else {
                    bgPaint.shader = LinearGradient(
                        0f, 0f, w * 0.35f, h,
                        intArrayOf(Color.parseColor("#070A10"), Color.parseColor("#0C111C"), Color.parseColor("#080B12")),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    glowTopPaint.shader = RadialGradient(
                        w * 0.82f, h * 0.14f, w * 0.72f,
                        intArrayOf(Color.parseColor("#243B82F6"), Color.TRANSPARENT),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    glowBotPaint.shader = RadialGradient(
                        w * 0.16f, h * 0.86f, w * 0.62f,
                        intArrayOf(Color.parseColor("#1D6366F1"), Color.TRANSPARENT),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            }
            canvas.drawRect(0f, 0f, w, h, bgPaint)
            canvas.drawRect(0f, 0f, w, h, glowTopPaint)
            canvas.drawRect(0f, 0f, w, h, glowBotPaint)
        }
    }

    private fun formatChatClockTime(tsMs: Long): String {
        if (tsMs <= 0L) return ""
        return try { SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(tsMs)) } catch (_: Throwable) { "" }
    }

    private fun formatFriendLastSeen(f: FriendProfile): String {
        if (f.isActivelyListening()) return "Listening: ${f.nowPlayingTitle}"
        if (f.isRecentlyOnline()) return "Online"
        if (f.lastSeenMs <= 0L) return "Offline"
        val nowMs = System.currentTimeMillis()
        val diffMs = (nowMs - f.lastSeenMs).coerceAtLeast(0L)
        val diffMin = diffMs / 60_000L
        if (diffMin < 1L) return "Last seen just now"
        if (diffMin < 60L) return "Last seen ${diffMin}m ago"
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val seenCal = Calendar.getInstance().apply { timeInMillis = f.lastSeenMs }
        val yestCal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val sameToday = nowCal.get(Calendar.YEAR) == seenCal.get(Calendar.YEAR) &&
            nowCal.get(Calendar.DAY_OF_YEAR) == seenCal.get(Calendar.DAY_OF_YEAR)
        val isYesterday = yestCal.get(Calendar.YEAR) == seenCal.get(Calendar.YEAR) &&
            yestCal.get(Calendar.DAY_OF_YEAR) == seenCal.get(Calendar.DAY_OF_YEAR)
        return when {
            sameToday -> "Last seen today at ${formatChatClockTime(f.lastSeenMs)}"
            isYesterday -> "Last seen yesterday at ${formatChatClockTime(f.lastSeenMs)}"
            else -> {
                val dt = try { SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH).format(Date(f.lastSeenMs)) } catch (_: Throwable) { "recently" }
                "Last seen $dt"
            }
        }
    }

    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    fun openFriendChatDialog(
        activity: Activity,
        friend: FriendProfile,
        onPlaySong: (NovaTrack) -> Unit,
        onViewProfile: (() -> Unit)? = null,
        onJoinRoomCode: ((String) -> Unit)? = null
    ) {
        if (isFriendChatLocked(activity, friend.uid)) {
            showChatSecurityGate(
                activity = activity,
                title = "Chat Locked",
                subtitle = "Verify to open chat with ${friend.name}",
                lightMode = isChatLightTheme(activity)
            ) {
                openFriendChatDialogUnlocked(activity, friend, onPlaySong, onViewProfile, onJoinRoomCode)
            }
            return
        }
        openFriendChatDialogUnlocked(activity, friend, onPlaySong, onViewProfile, onJoinRoomCode)
    }

    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    private fun openFriendChatDialogUnlocked(
        activity: Activity,
        friend: FriendProfile,
        onPlaySong: (NovaTrack) -> Unit,
        onViewProfile: (() -> Unit)? = null,
        onJoinRoomCode: ((String) -> Unit)? = null
    ) {
        ensureCustomEmojisScanned(activity)
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        fun springTap(v: View, down: Float = 0.92f) {
            v.setOnTouchListener { t, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        t.animate().cancel()
                        t.animate().scaleX(down).scaleY(down).setDuration(64L).setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        t.animate().cancel()
                        t.animate().scaleX(1f).scaleY(1f).setDuration(165L).setInterpolator(OvershootInterpolator(1.65f)).start()
                    }
                }
                false
            }
        }

        var isLight = isChatLightTheme(activity)
        val ACCENT_BLUE = Color.parseColor("#2563EB")
        val ACCENT_SKY = Color.parseColor("#3B82F6")
        val GREEN = Color.parseColor("#10B981")
        val GOLD_BRIGHT = Color.parseColor("#F5D67B")

        fun colTextPrimary() = if (isLight) Color.parseColor("#0F172A") else Color.parseColor("#F1F5F9")
        fun colTextSub() = if (isLight) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        fun colMetaMine() = Color.parseColor("#DBEAFE")
        fun colMetaPeer() = if (isLight) Color.parseColor("#94A3B8") else Color.parseColor("#7C8DA6")
        fun colHeaderBg() = if (isLight) intArrayOf(Color.parseColor("#FAFFFFFF"), Color.parseColor("#F4F8FAFF")) else intArrayOf(Color.parseColor("#F2121826"), Color.parseColor("#F70D121E"))
        fun colHeaderStroke() = if (isLight) Color.parseColor("#180F172A") else Color.parseColor("#24FFFFFF")
        fun colIconPillBg() = if (isLight) Color.parseColor("#F1F5F9") else Color.parseColor("#1C2436")
        fun colIconTint() = if (isLight) Color.parseColor("#1E293B") else Color.parseColor("#F1F5F9")
        fun colComposerBg() = if (isLight) intArrayOf(Color.parseColor("#FCFFFFFF"), Color.parseColor("#FAFFFFFF")) else intArrayOf(Color.parseColor("#F2131928"), Color.parseColor("#F60E1421"))
        fun colMenuBg() = if (isLight) Color.parseColor("#FCFFFFFF") else Color.parseColor("#F8141B2B")
        fun colDatePillBg() = if (isLight) Color.parseColor("#DCE6F4") else Color.parseColor("#C2162033")
        fun colDatePillFg() = if (isLight) Color.parseColor("#475569") else Color.parseColor("#CBD5E1")

        val myUid = resolveMyUid(activity)
        val fKey = safeKey(friend.uid)
        val chatKey = canonicalChatKey(myUid, friend.uid)
        activeOpenChatFriendUid = fKey
        clearChatNotificationForFriend(activity, friend.uid)
        unreadChatCounts.remove(fKey)

        var isClosingChat = false
        var closeChatAction: (() -> Unit)? = null
        val dlg = object : Dialog(activity) {
            @Suppress("DEPRECATION")
            override fun onBackPressed() {
                closeChatAction?.invoke() ?: super.onBackPressed()
            }
        }
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val dialogHost = FrameLayout(activity).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.TRANSPARENT)
        }
        val scrimView = View(activity).apply {
            setBackgroundColor(Color.BLACK)
            alpha = 0f
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val rootFrame = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        dialogHost.addView(scrimView)
        dialogHost.addView(rootFrame)
        val wallpaperView = ChatWallpaperView(activity, isLight).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        rootFrame.addView(wallpaperView)

        // 1. FULL-BLEED SCROLL AREA WITH INSTANT AUTO-SCROLL ON KEYBOARD / EMOJI TRAY OPEN
        val msgScroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val msgCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(80), dp(12), dp(70))
        }
        msgScroll.addView(msgCol)
        rootFrame.addView(msgScroll)

        var activeScrollAnim: ObjectAnimator? = null
        var pendingPreDrawScroll: ViewTreeObserver.OnPreDrawListener? = null
        val gpuGlideCurve = PathInterpolator(0.18f, 0.96f, 0.24f, 1f)

        // BRAND-NEW TELEGRAM-GRADE 144Hz GPU SCROLL ENGINE:
        // Snaps ScrollView BEFORE draw (inside OnPreDrawListener) & animates ONLY visible bottom bubbles via GPU translationY!
        // Result: ZERO CPU scrollY polling, ZERO dropped frames, ZERO send jhatka!
        fun glideToBottomGpuFast(newRow: View?) {
            val prevScrollY = msgScroll.scrollY
            val prevColH = msgCol.height
            activeScrollAnim?.cancel()
            pendingPreDrawScroll?.let { old ->
                try { if (msgCol.viewTreeObserver.isAlive) msgCol.viewTreeObserver.removeOnPreDrawListener(old) } catch (_: Throwable) {}
            }
            pendingPreDrawScroll = null

            val vto = msgCol.viewTreeObserver
            if (vto.isAlive) {
                val preDraw = object : ViewTreeObserver.OnPreDrawListener {
                    override fun onPreDraw(): Boolean {
                        try { if (msgCol.viewTreeObserver.isAlive) msgCol.viewTreeObserver.removeOnPreDrawListener(this) } catch (_: Throwable) {}
                        if (pendingPreDrawScroll === this) pendingPreDrawScroll = null
                        if (!dlg.isShowing || activity.isFinishing || activity.isDestroyed) return true
                        val newMaxY = (msgCol.height - msgScroll.height).coerceAtLeast(0)
                        val scrollDelta = (newMaxY - prevScrollY).coerceAtLeast(0)
                        msgScroll.scrollTo(0, newMaxY)
                        val liftPx = (if (scrollDelta > 0) scrollDelta else (msgCol.height - prevColH).coerceAtLeast(dp(26)))
                            .coerceIn(dp(18), dp(124)).toFloat()
                        val cnt = msgCol.childCount
                        val startIdx = (cnt - 12).coerceAtLeast(0)
                        for (i in startIdx until cnt) {
                            val ch = msgCol.getChildAt(i) ?: continue
                            ch.animate().cancel()
                            val extra = if (ch === newRow) dp(8).toFloat() else 0f
                            ch.translationY = liftPx + extra
                            ch.animate()
                                .translationY(0f)
                                .setDuration(145L)
                                .setInterpolator(gpuGlideCurve)
                                .start()
                        }
                        return true
                    }
                }
                pendingPreDrawScroll = preDraw
                vto.addOnPreDrawListener(preDraw)
                msgCol.requestLayout()
            } else {
                msgScroll.post {
                    val maxY = (msgCol.height - msgScroll.height).coerceAtLeast(0)
                    msgScroll.scrollTo(0, maxY)
                }
            }
        }

        fun scrollChatToBottom(smooth: Boolean = false) {
            if (smooth) {
                glideToBottomGpuFast(null)
                return
            }
            fun snapNow() {
                if (!dlg.isShowing || activity.isFinishing || activity.isDestroyed) return
                activeScrollAnim?.cancel()
                val maxScrollY = (msgCol.height - msgScroll.height).coerceAtLeast(0)
                msgScroll.scrollTo(0, maxScrollY)
            }
            pendingPreDrawScroll?.let { old ->
                try { if (msgCol.viewTreeObserver.isAlive) msgCol.viewTreeObserver.removeOnPreDrawListener(old) } catch (_: Throwable) {}
            }
            pendingPreDrawScroll = null
            val vto = msgCol.viewTreeObserver
            if (vto.isAlive) {
                val preDraw = object : ViewTreeObserver.OnPreDrawListener {
                    override fun onPreDraw(): Boolean {
                        try { if (msgCol.viewTreeObserver.isAlive) msgCol.viewTreeObserver.removeOnPreDrawListener(this) } catch (_: Throwable) {}
                        if (pendingPreDrawScroll === this) pendingPreDrawScroll = null
                        snapNow()
                        return true
                    }
                }
                pendingPreDrawScroll = preDraw
                vto.addOnPreDrawListener(preDraw)
                msgCol.invalidate()
            } else {
                msgScroll.post { snapNow() }
            }
            msgScroll.postDelayed({ snapNow() }, 55L)
        }

        var chatSearchActiveRef = false
        msgScroll.addOnLayoutChangeListener { _, _, _, _, bottom, _, _, _, oldBottom ->
            if (oldBottom > 0 && bottom < oldBottom && !chatSearchActiveRef) {
                scrollChatToBottom(false)
            }
        }

        // 2. PRO FULL-SCREEN WHATSAPP-STYLE FRIEND PROFILE PAGE (Wired below after theme/chat hooks)
        lateinit var openInChatFriendProfileInfo: () -> Unit

        // 3. FLOATING HEADER CAPSULE
        val headerDock = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false; clipToPadding = false
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)
        }
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            elevation = dp(8).toFloat()
            setPadding(dp(9), dp(7), dp(9), dp(7))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58))
        }
        val ivBackGlyph = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
        }
        val btnBack = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(9) }
            addView(ivBackGlyph)
            setOnClickListener { dlg.dismiss() }
        }
        springTap(btnBack, 0.88f)

        val avBox = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
        }
        val ivPfp = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setOval(0, 0, v.width, v.height) }
            }
            clipToOutline = true
        }
        if (friend.photoUrl.startsWith("http")) {
            Glide.with(activity).load(friend.photoUrl).override(96, 96).centerCrop().into(ivPfp)
        } else {
            ivPfp.setBackgroundColor(ACCENT_BLUE)
            ivPfp.setImageDrawable(FzGlyph("user_avatar", Color.WHITE))
        }
        val onlineDot = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.BOTTOM or Gravity.END).apply {
                marginEnd = dp(1); bottomMargin = dp(1)
            }
        }
        avBox.addView(ivPfp); avBox.addView(onlineDot)

        val headTextCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        }
        val nameRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val tvFriendName = TextView(activity).apply {
            text = friend.name; textSize = 15.8f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        nameRow.addView(tvFriendName)
        NovaPremiumSystem.createVerifiedBadgeDrawable(friend.planTier, isOwner = false)?.let { vh ->
            nameRow.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginStart = dp(5) }
                setImageDrawable(vh)
            })
        }
        val tvFriendStatus = TextView(activity).apply {
            text = formatFriendLastSeen(friend)
            textSize = 11.2f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        headTextCol.addView(nameRow); headTextCol.addView(tvFriendStatus)

        val profileTapArea = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(avBox); addView(headTextCol)
            setOnClickListener { openInChatFriendProfileInfo() }
        }
        springTap(profileTapArea, 0.96f)

        val ivSearchGlyph = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
        }
        val btnSearchChat = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(6) }
            addView(ivSearchGlyph)
        }
        springTap(btnSearchChat, 0.88f)

        val ivMenuGlyph = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
        }
        val btnMenu = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            addView(ivMenuGlyph)
        }
        springTap(btnMenu, 0.88f)

        header.addView(btnBack); header.addView(profileTapArea); header.addView(btnSearchChat); header.addView(btnMenu)
        headerDock.addView(header)

        // TELEGRAM-STYLE IN-CHAT SEARCH HEADER (Shows Total Messages + Match Index + Up/Down Jump!)
        var chatSearchActive = false
        var searchMatchIds = ArrayList<String>()
        var searchMatchCursor = -1
        val chatSearchHeader = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            elevation = dp(8).toFloat()
            visibility = View.GONE
            setPadding(dp(8), dp(6), dp(8), dp(6))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58))
        }
        val ivSrClose = ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER) }
        val btnSrClose = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(6) }
            addView(ivSrClose)
        }
        val etChatSearch = EditText(activity).apply {
            hint = "Search chat..."
            textSize = 13.8f
            setSingleLine(true)
            background = null
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvSrStats = TextView(activity).apply {
            text = "0 msgs"
            textSize = 10.2f; setTypeface(null, Typeface.BOLD)
            setPadding(dp(4), 0, dp(6), 0)
        }
        val ivSrPrev = ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER) }
        val btnSrPrev = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(4) }
            addView(ivSrPrev)
        }
        val ivSrNext = ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER) }
        val btnSrNext = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
            addView(ivSrNext)
        }
        springTap(btnSrClose, 0.88f); springTap(btnSrPrev, 0.86f); springTap(btnSrNext, 0.86f)
        chatSearchHeader.addView(btnSrClose)
        chatSearchHeader.addView(etChatSearch)
        chatSearchHeader.addView(tvSrStats)
        chatSearchHeader.addView(btnSrPrev)
        chatSearchHeader.addView(btnSrNext)
        headerDock.addView(chatSearchHeader)

        // MULTI-SELECT WA/TG ACTION BAR (swaps cleanly in place of header with 0 layout jump!)
        val selectedMsgIds = LinkedHashSet<String>()
        var multiSelectActive = false

        val multiSelectHeader = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            elevation = dp(8).toFloat()
            visibility = View.GONE
            setPadding(dp(9), dp(7), dp(9), dp(7))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58))
        }
        val ivSelClose = ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER) }
        val btnSelClose = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
            addView(ivSelClose)
        }
        val tvSelCount = TextView(activity).apply {
            text = "1 selected"
            textSize = 15.8f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val ivSelCopy = ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER) }
        val btnSelCopy = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(8) }
            addView(ivSelCopy)
        }
        val ivSelDelete = ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER) }
        val btnSelDelete = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            addView(ivSelDelete)
        }
        springTap(btnSelClose, 0.88f); springTap(btnSelCopy, 0.88f); springTap(btnSelDelete, 0.88f)
        multiSelectHeader.addView(btnSelClose)
        multiSelectHeader.addView(tvSelCount)
        multiSelectHeader.addView(btnSelCopy)
        multiSelectHeader.addView(btnSelDelete)
        headerDock.addView(multiSelectHeader)

        rootFrame.addView(headerDock)

        // 4. FLOATING GLASS FOOTER + COMPOSER + CUSTOM FACE EMOJI PICKER TRAY
        val floatingBottomWrap = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(6), dp(12), dp(8))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
        }

        val typingRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(6), dp(14), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(7); marginStart = dp(4)
            }
        }
        val tvTypingLbl = TextView(activity).apply {
            text = "${friend.name} is typing..."
            textSize = 11.4f; setTypeface(null, Typeface.BOLD)
        }
        typingRow.addView(tvTypingLbl)
        floatingBottomWrap.addView(typingRow)

        // Non-focus-stealing @NovaAI Quick-Mention Pill (tapping keeps keyboard smoothly open!)
        val aiMentionSuggestPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            isFocusable = false
            isFocusableInTouchMode = false
            setPadding(dp(11), dp(7), dp(13), dp(7))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(7); marginStart = dp(4)
            }
        }
        val ivAiSuggestIcon = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(8) }
            setImageDrawable(NovaAiAssistant.createNovaAiEmblemDrawable())
        }
        val tvAiSuggestLbl = TextView(activity).apply {
            text = "@NovaAI  •  Ask AI inside chat"
            textSize = 11.8f; setTypeface(null, Typeface.BOLD)
        }
        aiMentionSuggestPill.addView(ivAiSuggestIcon)
        aiMentionSuggestPill.addView(tvAiSuggestLbl)
        floatingBottomWrap.addView(aiMentionSuggestPill)

        // Active Chat Font (Synced Both Sides!)
        var activeChatFontKey = getChatFontKeyLocal(activity, myUid, friend.uid)
        var activeChatTypeface: Typeface = resolveChatTypeface(activity, activeChatFontKey)

        // Swipe-to-Reply / TG Partial-Quote Live Preview Bar above Composer
        var activeReplyTarget: DirectChatMessage? = null
        var activeReplyCustomQuote: String? = null
        val replyPreviewBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(10), dp(7), dp(8), dp(7))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(7)
            }
        }
        val replyAccentStrip = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(3), dp(28)).apply { marginEnd = dp(9) }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(ACCENT_SKY) }
        }
        val replyTextCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val tvReplyTitle = TextView(activity).apply {
            text = "Replying"; textSize = 11f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        val tvReplySub = TextView(activity).apply {
            text = ""; textSize = 11.4f
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        replyTextCol.addView(tvReplyTitle); replyTextCol.addView(tvReplySub)
        val ivReplyCancel = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER)
        }
        val btnReplyCancel = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
            isFocusable = false
            addView(ivReplyCancel)
        }
        springTap(btnReplyCancel, 0.86f)
        replyPreviewBar.addView(replyAccentStrip)
        replyPreviewBar.addView(replyTextCol)
        replyPreviewBar.addView(btnReplyCancel)
        floatingBottomWrap.addView(replyPreviewBar)

        val composerPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            elevation = dp(8).toFloat()
            setPadding(dp(7), dp(5), dp(5), dp(5))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        var emojiTrayOpen = false
        val ivEmojiToggle = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
        }
        val btnEmojiToggle = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(3) }
            isFocusable = false
            addView(ivEmojiToggle)
        }
        springTap(btnEmojiToggle, 0.86f)

        val ivAttachGlyph = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
        }
        val btnAttachMedia = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(4) }
            isFocusable = false
            addView(ivAttachGlyph)
        }
        springTap(btnAttachMedia, 0.86f)

        val etMsg = EditText(activity).apply {
            hint = "Message ${friend.name}... (or @NovaAI)"
            textSize = 14.4f
            typeface = activeChatTypeface
            maxLines = 4
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            isFocusable = true
            isFocusableInTouchMode = true
            background = null
            setPadding(dp(4), dp(9), dp(8), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnSend = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(ACCENT_SKY, ACCENT_BLUE)
            ).apply { shape = GradientDrawable.OVAL }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                setImageDrawable(FzGlyph("send", Color.WHITE))
            })
        }
        springTap(btnSend, 0.85f)
        composerPill.addView(btnEmojiToggle); composerPill.addView(btnAttachMedia); composerPill.addView(etMsg); composerPill.addView(btnSend)
        floatingBottomWrap.addView(composerPill)

        val emojiTrayCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            elevation = dp(6).toFloat()
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(224)).apply {
                topMargin = dp(8)
            }
        }
        floatingBottomWrap.addView(emojiTrayCard)
        rootFrame.addView(floatingBottomWrap)

        var lastSysTop = 0
        var lastEffBottom = 0
        fun updateMsgListBottomPadding() {
            val trayH = if (emojiTrayOpen) dp(232) else 0
            val replyH = if (replyPreviewBar.visibility == View.VISIBLE) dp(46) else 0
            val measuredWrapH = floatingBottomWrap.height
            val targetBottom = if (measuredWrapH > dp(44)) {
                measuredWrapH + dp(2)
            } else {
                dp(68) + lastEffBottom + trayH + replyH
            }
            val targetTop = dp(80) + lastSysTop
            if (msgCol.paddingTop != targetTop || msgCol.paddingBottom != targetBottom) {
                msgCol.setPadding(dp(12), targetTop, dp(12), targetBottom)
            }
        }
        floatingBottomWrap.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if ((bottom - top) != (oldBottom - oldTop)) {
                updateMsgListBottomPadding()
            }
        }

        fun resolveReplySenderLabel(m: DirectChatMessage): String = when {
            m.isAiReply || m.senderUid == "__nova_ai__" -> "Nova AI"
            m.senderUid == myUid -> "You"
            else -> friend.name
        }

        fun resolveReplyPreviewLine(m: DirectChatMessage): String = when {
            m.text.isNotBlank() -> m.text.replace('\n', ' ').trim().take(120)
            m.mediaType == "IMAGE" -> "Photo${if (m.mediaFileName.isNotBlank()) " • ${m.mediaFileName}" else ""}"
            m.mediaType == "VIDEO" -> "Video${if (m.mediaFileName.isNotBlank()) " • ${m.mediaFileName}" else ""}"
            m.mediaType == "PDF" -> "PDF • ${m.mediaFileName.ifBlank { "Document.pdf" }}"
            m.mediaType == "FILE" -> "File • ${m.mediaFileName.ifBlank { "Attachment" }}"
            m.roomInviteCode.isNotBlank() -> "Live Room • ${m.roomInviteName.ifBlank { m.roomInviteCode }}"
            m.songTitle.isNotBlank() -> "Song • ${m.songTitle}"
            else -> "Message"
        }

        fun setReplyTarget(target: DirectChatMessage?, openKeyboard: Boolean = true, customQuote: String? = null) {
            activeReplyTarget = target
            activeReplyCustomQuote = customQuote?.trim()?.takeIf { it.isNotBlank() }
            if (target == null) {
                replyPreviewBar.visibility = View.GONE
            } else {
                val isPartial = activeReplyCustomQuote != null
                tvReplyTitle.text = if (isPartial) "Quoting ${resolveReplySenderLabel(target)}" else "Replying to ${resolveReplySenderLabel(target)}"
                tvReplySub.text = activeReplyCustomQuote?.let { "\"$it\"" } ?: resolveReplyPreviewLine(target)
                replyPreviewBar.visibility = View.VISIBLE
                replyPreviewBar.alpha = 0f
                replyPreviewBar.translationY = dp(10).toFloat()
                replyPreviewBar.animate().alpha(1f).translationY(0f).setDuration(145L).setInterpolator(DecelerateInterpolator()).start()
                if (openKeyboard) {
                    if (emojiTrayOpen) {
                        emojiTrayOpen = false
                        emojiTrayCard.visibility = View.GONE
                    }
                    etMsg.requestFocus()
                    try {
                        val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                        imm?.showSoftInput(etMsg, InputMethodManager.SHOW_IMPLICIT)
                    } catch (_: Throwable) {}
                }
            }
            updateMsgListBottomPadding()
        }
        btnReplyCancel.setOnClickListener { setReplyTarget(null, openKeyboard = false) }

        fun openAttachMediaSheet() {
            val trigger = mediaPickerLauncherHook
            if (trigger == null) {
                Toast.makeText(activity, "Media picker ready after reopening app", Toast.LENGTH_SHORT).show()
                return
            }
            val aDlg = Dialog(activity)
            aDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
                    else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
                ).apply {
                    val r = dp(24).toFloat()
                    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                    setStroke(dp(1), colHeaderStroke())
                }
                setPadding(dp(16), dp(12), dp(16), dp(22))
            }
            card.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12) }
                background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(colTextSub()) }
            })
            card.addView(TextView(activity).apply {
                text = "Send Media or Files"
                setTextColor(colTextPrimary()); textSize = 16f; setTypeface(null, Typeface.BOLD)
            })
            card.addView(TextView(activity).apply {
                text = "Up to $CHAT_MEDIA_MAX_SELECT items at once • Max 50 MB each • Auto-cleans cloud 10m after delivery"
                setTextColor(colTextSub()); textSize = 11f; setPadding(0, dp(3), 0, dp(14))
            })

            fun openMediaSendPreviewDialog(initialUris: List<Uri>) {
                val chosenUris = initialUris.toMutableList()
                if (chosenUris.isEmpty()) return
                var selIdx = 0
                val pDlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                val pRoot = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundColor(Color.parseColor("#FF070A10"))
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    setPadding(dp(12), dp(38), dp(12), dp(16))
                }
                val pTop = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
                }
                val btnPClose = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#24FFFFFF")) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                        setImageDrawable(FzGlyph("close", Color.WHITE))
                    })
                    setOnClickListener { pDlg.dismiss() }
                }
                val tvPTitle = TextView(activity).apply {
                    setTextColor(Color.WHITE); textSize = 15.5f; setTypeface(null, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val tvPBadge = TextView(activity).apply {
                    setTextColor(Color.parseColor("#0B0C10")); textSize = 10.2f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#38BDF8")) }
                    setPadding(dp(9), dp(4), dp(9), dp(4))
                }
                pTop.addView(btnPClose); pTop.addView(tvPTitle); pTop.addView(tvPBadge)
                pRoot.addView(pTop)

                val bigPreviewBox = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { bottomMargin = dp(12) }
                    background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(Color.parseColor("#111623")) }
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(18).toFloat()) }
                    }
                    clipToOutline = true
                }
                pRoot.addView(bigPreviewBox)

                val thumbStripRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                val thumbScroll = HorizontalScrollView(activity).apply {
                    isHorizontalScrollBarEnabled = false
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
                    addView(thumbStripRow)
                }
                pRoot.addView(thumbScroll)

                val botRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(26).toFloat()
                        setColor(Color.parseColor("#182032"))
                        setStroke(dp(1), Color.parseColor("#33FFFFFF"))
                    }
                    setPadding(dp(14), dp(5), dp(6), dp(5))
                }
                val etCap = EditText(activity).apply {
                    setText(etMsg.text.toString().trim())
                    hint = "Add a caption..."
                    setHintTextColor(Color.parseColor("#94A3B8"))
                    setTextColor(Color.WHITE); textSize = 14f; maxLines = 3; background = null
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val btnPSend = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
                    background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(ACCENT_SKY, ACCENT_BLUE)).apply { shape = GradientDrawable.OVAL }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
                        setImageDrawable(FzGlyph("send", Color.WHITE))
                    })
                }
                botRow.addView(etCap); botRow.addView(btnPSend)
                pRoot.addView(botRow)

                fun refreshPreviewUi() {
                    if (chosenUris.isEmpty()) { pDlg.dismiss(); return }
                    selIdx = selIdx.coerceIn(0, chosenUris.lastIndex)
                    val curU = chosenUris[selIdx]
                    val (nm, sz, mm) = queryUriMeta(activity, curU)
                    val (mt, _) = classifyChatMediaType(mm, nm)
                    val visualCnt = chosenUris.count { u ->
                        val (fn, _, fm) = queryUriMeta(activity, u)
                        val t = classifyChatMediaType(fm, fn).first
                        t == "IMAGE" || t == "VIDEO"
                    }
                    tvPTitle.text = "Preview (${selIdx + 1}/${chosenUris.size}) • ${formatMediaSizeShort(sz)}"
                    tvPBadge.text = when {
                        visualCnt >= 2 -> "HD ALBUM ($visualCnt)"
                        mt == "IMAGE" && sz <= CHAT_IMAGE_COMPRESS_THRESHOLD_BYTES -> "ORIGINAL HD"
                        mt == "IMAGE" -> "AUTO FIT 10MB"
                        mt == "VIDEO" -> "HD VIDEO"
                        else -> mt
                    }

                    bigPreviewBox.removeAllViews()
                    if (mt == "IMAGE" || mt == "VIDEO") {
                        val iv = ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                            scaleType = ImageView.ScaleType.FIT_CENTER
                        }
                        Glide.with(activity).load(curU).into(iv)
                        bigPreviewBox.addView(iv)
                        if (mt == "VIDEO") {
                            bigPreviewBox.addView(TextView(activity).apply {
                                text = "VIDEO • $nm (${formatMediaSizeShort(sz)})"
                                setTextColor(Color.WHITE); textSize = 11.5f; setTypeface(null, Typeface.BOLD)
                                background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#AA000000")) }
                                setPadding(dp(10), dp(5), dp(10), dp(5))
                                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(12) }
                            })
                        }
                    } else {
                        val docV = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(24), dp(24), dp(24), dp(24))
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        }
                        docV.addView(FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(74), dp(74)).apply { bottomMargin = dp(14) }
                            background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(if (mt == "PDF") Color.parseColor("#EF4444") else ACCENT_SKY) }
                            addView(ImageView(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER)
                                setImageDrawable(FzGlyph("file_doc", Color.WHITE))
                            })
                        })
                        docV.addView(TextView(activity).apply { text = nm; setTextColor(Color.WHITE); textSize = 15.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER })
                        docV.addView(TextView(activity).apply {
                            text = "${formatMediaSizeShort(sz)} • ${if (sz > CHAT_RAW_FILE_MAX_BYTES) "Exceeds 10MB raw limit!" else "Ready to send"}"
                            setTextColor(if (sz > CHAT_RAW_FILE_MAX_BYTES) Color.parseColor("#FCA5A5") else Color.parseColor("#94A3B8"))
                            textSize = 12f; setPadding(0, dp(6), 0, 0)
                        })
                        bigPreviewBox.addView(docV)
                    }

                    thumbStripRow.removeAllViews()
                    chosenUris.forEachIndexed { idx, u ->
                        val (tn, _, tm) = queryUriMeta(activity, u)
                        val (tt, _) = classifyChatMediaType(tm, tn)
                        val isCur = idx == selIdx
                        val box = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64)).apply { marginEnd = dp(8) }
                            background = GradientDrawable().apply {
                                cornerRadius = dp(12).toFloat()
                                setColor(Color.parseColor("#182032"))
                                setStroke(dp(if (isCur) 2 else 1), if (isCur) Color.parseColor("#38BDF8") else Color.parseColor("#33FFFFFF"))
                            }
                            outlineProvider = object : ViewOutlineProvider() {
                                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(12).toFloat()) }
                            }
                            clipToOutline = true
                            setOnClickListener { selIdx = idx; refreshPreviewUi() }
                        }
                        if (tt == "IMAGE" || tt == "VIDEO") {
                            val tiv = ImageView(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                                scaleType = ImageView.ScaleType.CENTER_CROP
                            }
                            Glide.with(activity).load(u).override(140, 140).centerCrop().into(tiv)
                            box.addView(tiv)
                        } else {
                            box.addView(ImageView(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)
                                setImageDrawable(FzGlyph("file_doc", if (tt == "PDF") Color.parseColor("#EF4444") else ACCENT_SKY))
                            })
                        }
                        val rm = TextView(activity).apply {
                            text = "✕"; setTextColor(Color.WHITE); textSize = 9.5f; gravity = Gravity.CENTER
                            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#CCEF4444")) }
                            layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.TOP or Gravity.END).apply { topMargin = dp(3); marginEnd = dp(3) }
                            setOnClickListener {
                                chosenUris.removeAt(idx)
                                refreshPreviewUi()
                            }
                        }
                        box.addView(rm)
                        thumbStripRow.addView(box)
                    }
                }

                btnPSend.setOnClickListener {
                    val finalList = chosenUris.toList()
                    val cap = etCap.text.toString().trim()
                    pDlg.dismiss()
                    if (finalList.isEmpty()) return@setOnClickListener
                    val rRef = activeReplyTarget
                    val rQ = activeReplyCustomQuote
                    etMsg.text?.clear()
                    setReplyTarget(null, openKeyboard = false)
                    playChatSoundFx(activity, isSend = true)
                    uploadAndSendMediaUrisToFriend(
                        activity = activity,
                        friend = friend,
                        uris = finalList,
                        captionText = cap,
                        replyToId = rRef?.id.orEmpty(),
                        replyToSender = rRef?.let { resolveReplySenderLabel(it) }.orEmpty(),
                        replyToPreview = rQ ?: rRef?.let { resolveReplyPreviewLine(it) }.orEmpty(),
                        replyIsQuote = rQ != null
                    )
                }

                refreshPreviewUi()
                pDlg.setContentView(pRoot)
                pDlg.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                pDlg.show()
            }

            fun launchPick(mimes: Array<String>) {
                aDlg.dismiss()
                pendingMediaPickerTarget = friend to { pickedUris ->
                    openMediaSendPreviewDialog(pickedUris)
                }
                trigger.invoke(mimes)
            }

            fun addPickTile(iconKind: String, title: String, subtitle: String, tint: Int, onTap: () -> Unit) {
                val r = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        setColor(colIconPillBg())
                        setStroke(dp(1), colHeaderStroke())
                    }
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(9) }
                    setOnClickListener { onTap() }
                }
                r.addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(12) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.argb(34, Color.red(tint), Color.green(tint), Color.blue(tint)))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
                        setImageDrawable(FzGlyph(iconKind, tint))
                    })
                })
                val tc = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                tc.addView(TextView(activity).apply { text = title; setTextColor(colTextPrimary()); textSize = 14f; setTypeface(null, Typeface.BOLD) })
                tc.addView(TextView(activity).apply { text = subtitle; setTextColor(colTextSub()); textSize = 11.2f })
                r.addView(tc)
                springTap(r, 0.95f)
                card.addView(r)
            }

            addPickTile("photo_img", "Photos & Videos", "HD quality (gentle compression) • Up to 50 MB", ACCENT_BLUE) {
                launchPick(arrayOf("image/*", "video/*"))
            }
            addPickTile("file_doc", "PDFs & Documents", "Opens PDFs directly in NovaPulse PDF Reader • Max 50 MB", Color.parseColor("#EF4444")) {
                launchPick(arrayOf("application/pdf", "*/*"))
            }

            aDlg.setContentView(card)
            aDlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setGravity(Gravity.BOTTOM)
                setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setDimAmount(0.55f)
            }
            aDlg.show()
        }
        btnAttachMedia.setOnClickListener { openAttachMediaSheet() }

        aiMentionSuggestPill.setOnClickListener {
            val ed = etMsg.text ?: return@setOnClickListener
            val curStr = ed.toString()
            val sel = etMsg.selectionStart.coerceIn(0, curStr.length)
            val atPos = curStr.lastIndexOf('@', (sel - 1).coerceAtLeast(0))
            val insertTxt = "@NovaAI "
            if (atPos >= 0) {
                ed.replace(atPos, sel, insertTxt)
            } else {
                ed.insert(sel, insertTxt)
            }
            aiMentionSuggestPill.visibility = View.GONE
            etMsg.requestFocus()
        }

        fun syncEmojiToggleIcon() {
            btnEmojiToggle.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (emojiTrayOpen) Color.argb(34, 37, 99, 235) else colIconPillBg())
            }
            ivEmojiToggle.setImageDrawable(
                FzGlyph(if (emojiTrayOpen) "keyboard" else "smiley", if (emojiTrayOpen) ACCENT_BLUE else colIconTint())
            )
        }

        var activeEmojiCat = "FACE"
        fun populateEmojiTray() {
            emojiTrayCard.removeAllViews()
            emojiTrayCard.background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(colMenuBg())
                setStroke(dp(1), colHeaderStroke())
            }
            val customCnt = availableCustomEmojiAssets.size
            val headRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(7)
                }
            }
            headRow.addView(TextView(activity).apply {
                text = if (customCnt > 0) "Nova Emojis ($customCnt Custom)" else "Emojis (${CUSTOM_EMOJI_REGISTRY.size})"
                setTextColor(colTextSub()); textSize = 10.8f; setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            val btnBackspace = TextView(activity).apply {
                text = "⌫"; setTextColor(colTextPrimary()); textSize = 14f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(colIconPillBg()) }
                setPadding(dp(10), dp(3), dp(10), dp(3))
                setOnClickListener {
                    val cur = etMsg.text ?: return@setOnClickListener
                    val selStart = etMsg.selectionStart.coerceAtLeast(0)
                    if (selStart > 0) {
                        val delStart = Character.offsetByCodePoints(cur, selStart, -1).coerceAtLeast(0)
                        cur.delete(delStart, selStart)
                    }
                }
            }
            headRow.addView(btnBackspace)
            emojiTrayCard.addView(headRow)

            // Sleek Category Filter Pills: Faces | Hearts | Hands | Vibes | Memes | All
            val cats = listOf(
                "FACE" to "Faces",
                "HEART" to "Hearts",
                "HAND" to "Hands",
                "VIBE" to "Vibes",
                "MEME" to "Memes",
                "ALL" to "All"
            )
            val catRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            for ((ck, clbl) in cats) {
                val sel = ck == activeEmojiCat
                val pill = TextView(activity).apply {
                    text = clbl
                    setTextColor(if (sel) Color.WHITE else colTextSub())
                    textSize = 10.6f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(if (sel) ACCENT_BLUE else colIconPillBg())
                    }
                    setPadding(dp(10), dp(4), dp(10), dp(4))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        marginEnd = dp(6)
                    }
                    setOnClickListener {
                        activeEmojiCat = ck
                        populateEmojiTray()
                    }
                }
                catRow.addView(pill)
            }
            emojiTrayCard.addView(HorizontalScrollView(activity).apply {
                isHorizontalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(8)
                }
                addView(catRow)
            })

            val filtered = if (activeEmojiCat == "ALL") CUSTOM_EMOJI_REGISTRY
            else CUSTOM_EMOJI_REGISTRY.filter { it.third == activeEmojiCat }

            val sc = ScrollView(activity).apply {
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            val gridCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            val cols = 6
            var r = 0
            while (r < filtered.size) {
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(6)
                    }
                }
                for (c in 0 until cols) {
                    val idx = r + c
                    if (idx < filtered.size) {
                        val (uni, _, _) = filtered[idx]
                        val customPath = availableCustomEmojiAssets[uni]
                        val cell = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f)
                            setOnClickListener {
                                val st = etMsg.selectionStart.coerceAtLeast(0)
                                val ed = etMsg.selectionEnd.coerceAtLeast(0)
                                etMsg.text.replace(minOf(st, ed), maxOf(st, ed), uni)
                            }
                        }
                        if (customPath != null) {
                            val bmp = loadCustomEmojiBitmap(activity, customPath)
                            if (bmp != null) {
                                cell.addView(ImageView(activity).apply {
                                    layoutParams = FrameLayout.LayoutParams(dp(29), dp(29), Gravity.CENTER)
                                    setImageBitmap(bmp)
                                    scaleType = ImageView.ScaleType.FIT_CENTER
                                })
                            } else {
                                cell.addView(TextView(activity).apply { text = uni; textSize = 22f; gravity = Gravity.CENTER })
                            }
                        } else {
                            cell.addView(TextView(activity).apply {
                                text = uni; textSize = 22f; gravity = Gravity.CENTER
                                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                            })
                        }
                        springTap(cell, 0.84f)
                        row.addView(cell)
                    } else {
                        row.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f) })
                    }
                }
                gridCol.addView(row)
                r += cols
            }
            sc.addView(gridCol)
            emojiTrayCard.addView(sc)
        }

        fun setEmojiTrayVisible(show: Boolean) {
            if (emojiTrayOpen == show) return
            emojiTrayOpen = show
            if (show) {
                try {
                    val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.hideSoftInputFromWindow(etMsg.windowToken, 0)
                } catch (_: Throwable) {}
                populateEmojiTray()
                emojiTrayCard.visibility = View.VISIBLE
                emojiTrayCard.alpha = 0f
                emojiTrayCard.translationY = dp(24).toFloat()
                emojiTrayCard.animate().alpha(1f).translationY(0f).setDuration(165L).setInterpolator(DecelerateInterpolator()).start()
            } else {
                emojiTrayCard.visibility = View.GONE
            }
            syncEmojiToggleIcon()
            updateMsgListBottomPadding()
            scrollChatToBottom(false)
        }

        btnEmojiToggle.setOnClickListener {
            if (emojiTrayOpen) {
                setEmojiTrayVisible(false)
                etMsg.requestFocus()
                try {
                    val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.showSoftInput(etMsg, InputMethodManager.SHOW_IMPLICIT)
                } catch (_: Throwable) {}
            } else {
                setEmojiTrayVisible(true)
            }
        }
        etMsg.setOnClickListener {
            if (emojiTrayOpen) setEmojiTrayVisible(false)
            scrollChatToBottom(false)
        }
        etMsg.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus && emojiTrayOpen) setEmojiTrayVisible(false)
            if (hasFocus) scrollChatToBottom(false)
        }

        // 5. TOP-RIGHT 3-DOT GLASS OVERFLOW MENU
        val menuBackdrop = FrameLayout(activity).apply {
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#44000000"))
            isClickable = true; isFocusable = true
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val menuCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            elevation = dp(12).toFloat()
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = FrameLayout.LayoutParams(dp(220), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
                topMargin = dp(74); marginEnd = dp(12)
            }
        }
        menuBackdrop.addView(menuCard)
        rootFrame.addView(menuBackdrop)

        fun closeMenu() {
            menuBackdrop.visibility = View.GONE
            menuBackdrop.isClickable = false; menuBackdrop.isFocusable = false
        }

        fun showGlassConfirmSheet(
            title: String,
            subtitle: String,
            confirmLabel: String,
            confirmBg: Int,
            confirmTextCol: Int,
            onConfirm: () -> Unit
        ) {
            val cDlg = Dialog(activity)
            cDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    if (isLight) intArrayOf(Color.parseColor("#FCFFFFFF"), Color.parseColor("#FCF4F7FC"))
                    else intArrayOf(Color.parseColor("#F8141B2B"), Color.parseColor("#FC090D16"))
                ).apply {
                    cornerRadius = dp(22).toFloat()
                    setStroke(dp(1), colHeaderStroke())
                }
                setPadding(dp(18), dp(16), dp(18), dp(16))
            }
            card.addView(TextView(activity).apply { text = title; setTextColor(colTextPrimary()); textSize = 16.5f; setTypeface(null, Typeface.BOLD) })
            card.addView(TextView(activity).apply { text = subtitle; setTextColor(colTextSub()); textSize = 12.6f; setPadding(0, dp(6), 0, dp(16)) })
            val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            val btnCan = TextView(activity).apply {
                text = "Cancel"; gravity = Gravity.CENTER; setTextColor(colTextPrimary()); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(colIconPillBg()) }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                setOnClickListener { cDlg.dismiss() }
            }
            val btnOk = TextView(activity).apply {
                text = confirmLabel; gravity = Gravity.CENTER; setTextColor(confirmTextCol); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(confirmBg) }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { cDlg.dismiss(); onConfirm() }
            }
            springTap(btnCan, 0.94f); springTap(btnOk, 0.94f)
            row.addView(btnCan); row.addView(btnOk)
            card.addView(row)
            cDlg.setContentView(card)
            cDlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setGravity(Gravity.CENTER)
                setLayout((activity.resources.displayMetrics.widthPixels * 0.84f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
                setDimAmount(0.55f)
            }
            cDlg.show()
        }

        fun showGlassEditMessageSheet(m: DirectChatMessage) {
            val eDlg = Dialog(activity)
            eDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    if (isLight) intArrayOf(Color.parseColor("#FCFFFFFF"), Color.parseColor("#FCF4F7FC"))
                    else intArrayOf(Color.parseColor("#FA141B2B"), Color.parseColor("#FC090D16"))
                ).apply {
                    val r = dp(24).toFloat()
                    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                    setStroke(dp(1), colHeaderStroke())
                }
                setPadding(dp(18), dp(12), dp(18), dp(18))
            }
            card.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12) }
                background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(ACCENT_BLUE) }
            })
            card.addView(TextView(activity).apply { text = "Edit Message"; setTextColor(ACCENT_SKY); textSize = 14.5f; setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, dp(10)) })
            val etEd = EditText(activity).apply {
                setText(m.text); setSelection(m.text.length)
                setTextColor(colTextPrimary()); setHintTextColor(colTextSub()); textSize = 14f; maxLines = 4
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(colIconPillBg())
                    setStroke(dp(1), Color.parseColor("#553B82F6"))
                }
                setPadding(dp(13), dp(11), dp(13), dp(11))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
            }
            var editingEmojisNow = false
            etEd.text?.let { applyCustomEmojisToEditable(activity, it, dp(24), dp(1)) }
            etEd.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    if (s == null || editingEmojisNow) return
                    editingEmojisNow = true
                    try { applyCustomEmojisToEditable(activity, s, dp(24), dp(1)) } catch (_: Throwable) {} finally { editingEmojisNow = false }
                }
            })
            card.addView(etEd)
            val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            val btnCan = TextView(activity).apply {
                text = "Cancel"; gravity = Gravity.CENTER; setTextColor(colTextPrimary()); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(colIconPillBg()) }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                setOnClickListener { eDlg.dismiss() }
            }
            val btnSave = TextView(activity).apply {
                text = "Save"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(ACCENT_SKY, ACCENT_BLUE)
                ).apply { cornerRadius = dp(14).toFloat() }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    val updated = etEd.text.toString().trim()
                    if (updated.isNotBlank() && updated != m.text) {
                        editLocalAndBridgeMessage(activity, friend.uid, m.id, updated)
                    }
                    eDlg.dismiss()
                }
            }
            springTap(btnCan, 0.94f); springTap(btnSave, 0.94f)
            row.addView(btnCan); row.addView(btnSave)
            card.addView(row)
            eDlg.setContentView(card)
            eDlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setGravity(Gravity.BOTTOM)
                setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setDimAmount(0.55f)
                setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            }
            eDlg.show()
            etEd.requestFocus()
        }

        // 6. COMPACT ANCHORED LIQUID-GLASS MESSAGE ACTION BOX
        val msgPopupBackdrop = FrameLayout(activity).apply {
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#3B04060B"))
            isClickable = true; isFocusable = true
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val msgPopupCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            elevation = dp(14).toFloat()
            setPadding(dp(7), dp(7), dp(7), dp(7))
            layoutParams = FrameLayout.LayoutParams(dp(196), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START)
        }
        val vipReactionBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            elevation = dp(15).toFloat()
            visibility = View.GONE
            setPadding(dp(8), dp(6), dp(8), dp(6))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START)
        }
        // Telegram-Style Inline Selectable Bubble Overlay (Drag to highlight ANY words -> native "Quote | Copy" toolbar!)
        val popupSelectableHost = FrameLayout(activity).apply {
            visibility = View.GONE
            elevation = dp(16).toFloat()
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START)
        }
        msgPopupBackdrop.addView(popupSelectableHost)
        msgPopupBackdrop.addView(vipReactionBar)
        msgPopupBackdrop.addView(msgPopupCard)
        rootFrame.addView(msgPopupBackdrop)

        fun closeMsgPopup() {
            if (msgPopupBackdrop.visibility != View.VISIBLE) return
            popupSelectableHost.removeAllViews()
            popupSelectableHost.visibility = View.GONE
            msgPopupBackdrop.visibility = View.GONE
            vipReactionBar.visibility = View.GONE
            msgPopupBackdrop.isClickable = false; msgPopupBackdrop.isFocusable = false
        }
        msgPopupBackdrop.setOnClickListener { closeMsgPopup() }

        // IME & System Bar Insets — Instant Auto-Lift when Keyboard opens (zero re-layout during close!)
        ViewCompat.setOnApplyWindowInsetsListener(rootFrame) { _, insets ->
            if (isClosingChat) return@setOnApplyWindowInsetsListener insets
            val sysTop = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            val effBottom = maxOf(imeBottom, navBottom)
            lastSysTop = sysTop
            lastEffBottom = effBottom
            if (imeBottom > 0 && emojiTrayOpen) {
                emojiTrayOpen = false
                emojiTrayCard.visibility = View.GONE
                syncEmojiToggleIcon()
            }
            headerDock.setPadding(dp(12), dp(10) + sysTop, dp(12), dp(10))
            (menuCard.layoutParams as FrameLayout.LayoutParams).topMargin = dp(74) + sysTop
            floatingBottomWrap.setPadding(dp(12), dp(6), dp(12), dp(8) + effBottom)
            updateMsgListBottomPadding()
            if (imeBottom > 0) {
                scrollChatToBottom(false)
            }
            insets
        }

        // SINGLE-SOURCE-OF-TRUTH Play/Pause sync across ALL Song Cards
        data class FcPlayBinding(val trackId: String, val trackTitle: String, val iconView: ImageView)
        val fcPlayBindings = mutableListOf<FcPlayBinding>()
        var fcOptimisticId = ""
        var fcOptimisticTitle = ""
        var fcOptimisticUntilMs = 0L

        var lastChatSongTapMs = 0L

        fun syncFriendChatPlayIcons() {
            val cur = NovaMusicEngine.currentTrack
            val playing = NovaMusicEngine.isPlaying
            val loading = NovaMusicEngine.isLoading
            val now = System.currentTimeMillis()
            val useOptimistic = now < fcOptimisticUntilMs && (fcOptimisticId.isNotBlank() || fcOptimisticTitle.isNotBlank())
            val pTint = if (isLight) Color.WHITE else Color.parseColor("#080A10")

            for (b in fcPlayBindings) {
                val showPause = if (useOptimistic) {
                    (fcOptimisticId.isNotBlank() && fcOptimisticId == b.trackId) ||
                        (fcOptimisticTitle.isNotBlank() && b.trackTitle.equals(fcOptimisticTitle, true))
                } else {
                    val same = cur != null && (cur.id == b.trackId || (b.trackTitle.isNotBlank() && cur.title.equals(b.trackTitle, true)))
                    same && (playing || loading)
                }
                val stateTag = "${if (showPause) "pause" else "play"}_$pTint"
                if (b.iconView.tag != stateTag) {
                    b.iconView.tag = stateTag
                    b.iconView.setImageDrawable(FzGlyph(if (showPause) "pause" else "play", pTint))
                }
            }
        }

        fun handleChatSongToggle(trkObj: NovaTrack) {
            val now = System.currentTimeMillis()
            if (now - lastChatSongTapMs < 420L) return
            lastChatSongTapMs = now

            val c = NovaMusicEngine.currentTrack
            val same = c != null && (c.id == trkObj.id || c.title.equals(trkObj.title, true))
            val optimisticallyPlayingThis = now < fcOptimisticUntilMs &&
                ((fcOptimisticId.isNotBlank() && fcOptimisticId == trkObj.id) ||
                    (fcOptimisticTitle.isNotBlank() && fcOptimisticTitle.equals(trkObj.title, true)))

            if (same && (NovaMusicEngine.isPlaying || NovaMusicEngine.isLoading || optimisticallyPlayingThis)) {
                fcOptimisticId = ""; fcOptimisticTitle = ""; fcOptimisticUntilMs = 0L
                NovaMusicEngine.togglePlayPause(activity)
                syncFriendChatPlayIcons()
            } else if (same) {
                // Instant 0ms resume of the same paused track (no restart / re-buffer!)
                fcOptimisticId = trkObj.id
                fcOptimisticTitle = trkObj.title
                fcOptimisticUntilMs = now + 2200L
                syncFriendChatPlayIcons()
                NovaMusicEngine.togglePlayPause(activity)
            } else {
                fcOptimisticId = trkObj.id
                fcOptimisticTitle = trkObj.title
                fcOptimisticUntilMs = now + 4500L
                syncFriendChatPlayIcons()
                if (trkObj.streamUrl.startsWith("http")) {
                    NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, trkObj)
                } else {
                    NovaMusicEngine.searchOnlineJioSaavnPaged(activity, "${trkObj.title} ${trkObj.artist}".trim(), 1) { res ->
                        val found = res.firstOrNull { it.id == trkObj.id }
                            ?: res.firstOrNull { it.title.equals(trkObj.title, true) }
                            ?: res.firstOrNull()
                        if (found != null) {
                            fcOptimisticId = found.id
                            fcOptimisticTitle = found.title
                            fcOptimisticUntilMs = System.currentTimeMillis() + 4500L
                            NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, found)
                        } else {
                            fcOptimisticUntilMs = 0L
                            onPlaySong(trkObj)
                        }
                        if (dlg.isShowing) syncFriendChatPlayIcons()
                    }
                }
            }
        }

        val fcMusicListener: (NovaTrack?, Boolean) -> Unit = { trk, playing ->
            mainHandler.post {
                if (!dlg.isShowing) return@post
                // Only release optimistic lock when REAL playback starts (playing == true), never during transient buffering!
                if (trk != null && playing) {
                    if (trk.id == fcOptimisticId || trk.title.equals(fcOptimisticTitle, true)) {
                        fcOptimisticUntilMs = 0L
                    }
                }
                syncFriendChatPlayIcons()
            }
        }
        NovaMusicEngine.addListener(fcMusicListener)

        var isLoadingEarlierMsgs = false
        var loadingMsgsDotStep = 0
        fun refreshFriendHeaderStatus() {
            if (!dlg.isShowing || activity.isFinishing || activity.isDestroyed) return
            val freshFriend = friendProfiles[friend.uid] ?: friend
            if (!isLoadingEarlierMsgs) {
                tvFriendName.text = freshFriend.name
                tvFriendName.setTextColor(colTextPrimary())
                tvFriendStatus.text = formatFriendLastSeen(freshFriend)
                tvFriendStatus.setTextColor(if (freshFriend.isRecentlyOnline()) GREEN else colTextSub())
            }
            onlineDot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (freshFriend.isRecentlyOnline()) GREEN else Color.parseColor("#94A3B8"))
                setStroke(dp(2), if (isLight) Color.WHITE else Color.parseColor("#0D121E"))
            }
        }

        val headerLoadingDotsRunnable = object : Runnable {
            override fun run() {
                if (!dlg.isShowing || !isLoadingEarlierMsgs) return
                val dots = when (loadingMsgsDotStep++ % 4) { 0 -> ""; 1 -> "."; 2 -> ".."; else -> "..." }
                tvFriendName.text = "Loading messages$dots"
                tvFriendName.setTextColor(ACCENT_SKY)
                tvFriendStatus.text = "Fetching earlier chat history"
                tvFriendStatus.setTextColor(colTextSub())
                mainHandler.postDelayed(this, 240L)
            }
        }

        lateinit var openChatFontPickerSheet: () -> Unit
        lateinit var enterChatSearchMode: () -> Unit
        lateinit var exitChatSearchMode: () -> Unit

        var friendIsTypingLive = false
        var aiIsThinkingInFriendChat = false
        fun syncTypingBanner() {
            when {
                aiIsThinkingInFriendChat -> {
                    typingRow.visibility = View.VISIBLE
                    tvTypingLbl.text = "Nova AI is thinking..."
                    tvTypingLbl.setTextColor(if (isLight) Color.parseColor("#6366F1") else GOLD_BRIGHT)
                }
                friendIsTypingLive -> {
                    typingRow.visibility = View.VISIBLE
                    tvTypingLbl.text = "${friend.name} is typing..."
                    tvTypingLbl.setTextColor(ACCENT_SKY)
                }
                else -> typingRow.visibility = View.GONE
            }
        }

        val seenRenderedIds = HashSet<String>()
        var hasCompletedInitialRender = false

        lateinit var applyThemeChrome: () -> Unit
        lateinit var renderChatMessages: (Boolean) -> Unit

        fun rebuildOverflowMenu() {
            menuCard.removeAllViews()
            menuCard.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(colMenuBg())
                setStroke(dp(1), colHeaderStroke())
            }
            fun addMenuRow(iconKind: String, title: String, tint: Int, onClick: () -> Unit) {
                val item = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(11), dp(10), dp(11), dp(10))
                    setOnClickListener { closeMenu(); onClick() }
                }
                item.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(10) }
                    setImageDrawable(FzGlyph(iconKind, tint))
                })
                item.addView(TextView(activity).apply {
                    text = title; setTextColor(tint); textSize = 13.2f; setTypeface(null, Typeface.BOLD)
                })
                springTap(item, 0.94f)
                menuCard.addView(item)
            }
            addMenuRow("user_avatar", "View Profile", colTextPrimary()) { openInChatFriendProfileInfo() }
            addMenuRow("search", "Search Chat", colTextPrimary()) { enterChatSearchMode() }
            addMenuRow("font", "Chat Font (Both Sides)", Color.parseColor("#8B5CF6")) { openChatFontPickerSheet() }
            if (getChatLockPin(activity).length == 4) {
                addMenuRow("key_pin", "Change Lock PIN", Color.parseColor("#F59E0B")) {
                    showChangeChatLockPinFlow(activity, isLight)
                }
            }
            addMenuRow(
                if (isLight) "moon" else "sun",
                if (isLight) "Obsidian Dark Theme" else "Aero Frost Light Theme",
                ACCENT_SKY
            ) {
                isLight = !isLight
                setChatLightTheme(activity, isLight)
                applyThemeChrome()
                if (emojiTrayOpen) populateEmojiTray()
                renderChatMessages(false)
            }
            val sndOn = isChatSoundEnabled(activity)
            addMenuRow(
                if (sndOn) "volume" else "volume_off",
                if (sndOn) "Chat Sounds: ON" else "Chat Sounds: OFF",
                if (sndOn) GREEN else colTextSub()
            ) {
                val next = !isChatSoundEnabled(activity)
                setChatSoundEnabled(activity, next)
                rebuildOverflowMenu()
                Toast.makeText(activity, if (next) "Chat sounds turned ON" else "Chat sounds turned OFF", Toast.LENGTH_SHORT).show()
            }
            addMenuRow("room_invite", "Invite to Live Room", if (isLight) Color.parseColor("#059669") else GREEN) {
                inviteFriendToRoom(activity, friend) { _, msg -> Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show() }
            }
            addMenuRow("trash", "Clear All Chat", colTextSub()) {
                showGlassConfirmSheet(
                    title = "Clear All Chat?",
                    subtitle = "Remove all local chat messages with ${friend.name}?",
                    confirmLabel = "Clear",
                    confirmBg = Color.parseColor("#EF4444"),
                    confirmTextCol = Color.WHITE
                ) {
                    clearLocalChatWith(activity, friend.uid)
                    Toast.makeText(activity, "Chat cleared", Toast.LENGTH_SHORT).show()
                }
            }
            addMenuRow("block", "Block ${friend.name}", Color.parseColor("#EF4444")) {
                showGlassConfirmSheet(
                    title = "Block ${friend.name}?",
                    subtitle = "Block ${friend.name} and stop receiving messages?",
                    confirmLabel = "Block",
                    confirmBg = Color.parseColor("#EF4444"),
                    confirmTextCol = Color.WHITE
                ) {
                    blockUser(activity, friend) {
                        Toast.makeText(activity, "Blocked ${friend.name}", Toast.LENGTH_SHORT).show()
                        dlg.dismiss()
                    }
                }
            }
        }

        applyThemeChrome = {
            wallpaperView.lightMode = isLight
            wallpaperView.invalidate()

            headerDock.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (isLight) intArrayOf(Color.parseColor("#EEF5F8FD"), Color.parseColor("#88F5F8FD"), Color.TRANSPARENT)
                else intArrayOf(Color.parseColor("#F0070A10"), Color.parseColor("#99070A10"), Color.TRANSPARENT)
            )
            header.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, colHeaderBg()).apply {
                cornerRadius = dp(29).toFloat()
                setStroke(dp(1), colHeaderStroke())
            }
            multiSelectHeader.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, colHeaderBg()).apply {
                cornerRadius = dp(29).toFloat()
                setStroke(dp(1), Color.parseColor("#663B82F6"))
            }
            btnSelClose.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivSelClose.setImageDrawable(FzGlyph("close", colIconTint()))
            tvSelCount.setTextColor(colTextPrimary())
            btnSelCopy.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivSelCopy.setImageDrawable(FzGlyph("copy", ACCENT_SKY))
            btnSelDelete.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22EF4444")) }
            ivSelDelete.setImageDrawable(FzGlyph("trash", Color.parseColor("#EF4444")))
            btnBack.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivBackGlyph.setImageDrawable(FzGlyph("back", colIconTint()))
            btnSearchChat.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivSearchGlyph.setImageDrawable(FzGlyph("search", colIconTint()))
            btnMenu.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivMenuGlyph.setImageDrawable(FzGlyph("more_dots", colIconTint()))
            chatSearchHeader.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, colHeaderBg()).apply {
                cornerRadius = dp(29).toFloat()
                setStroke(dp(1), Color.parseColor("#663B82F6"))
            }
            btnSrClose.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivSrClose.setImageDrawable(FzGlyph("back", colIconTint()))
            etChatSearch.setTextColor(colTextPrimary())
            etChatSearch.setHintTextColor(colTextSub())
            tvSrStats.setTextColor(ACCENT_SKY)
            btnSrPrev.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivSrPrev.setImageDrawable(FzGlyph("arrow_up", colIconTint()))
            btnSrNext.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivSrNext.setImageDrawable(FzGlyph("arrow_down", colIconTint()))
            btnAttachMedia.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivAttachGlyph.setImageDrawable(FzGlyph("attach", colIconTint()))
            tvFriendName.setTextColor(colTextPrimary())

            floatingBottomWrap.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (isLight) intArrayOf(Color.TRANSPARENT, Color.parseColor("#D8EDF3FB"), Color.parseColor("#FAEDF3FB"))
                else intArrayOf(Color.TRANSPARENT, Color.parseColor("#D4070A10"), Color.parseColor("#FA070A10"))
            )
            typingRow.background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(if (isLight) Color.parseColor("#FAFFFFFF") else Color.parseColor("#F0131928"))
                setStroke(dp(1), colHeaderStroke())
            }
            aiMentionSuggestPill.background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(if (isLight) Color.parseColor("#FAFFFFFF") else Color.parseColor("#F2151C2E"))
                setStroke(dp(1), Color.parseColor(if (isLight) "#552563EB" else "#66F5D67B"))
            }
            tvAiSuggestLbl.setTextColor(if (isLight) ACCENT_BLUE else GOLD_BRIGHT)
            replyPreviewBar.background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(if (isLight) Color.parseColor("#FAFFFFFF") else Color.parseColor("#F0141B2B"))
                setStroke(dp(1), colHeaderStroke())
            }
            tvReplyTitle.setTextColor(if (isLight) ACCENT_BLUE else Color.parseColor("#93C5FD"))
            tvReplySub.setTextColor(colTextSub())
            btnReplyCancel.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivReplyCancel.setImageDrawable(FzGlyph("close", colIconTint()))
            composerPill.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, colComposerBg()).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), colHeaderStroke())
            }
            etMsg.setTextColor(colTextPrimary())
            etMsg.setHintTextColor(if (isLight) Color.parseColor("#94A3B8") else Color.parseColor("#64748B"))
            syncEmojiToggleIcon()
            refreshFriendHeaderStatus()
            rebuildOverflowMenu()
        }

        menuBackdrop.setOnClickListener { closeMenu() }
        btnMenu.setOnClickListener {
            if (menuBackdrop.visibility == View.VISIBLE) closeMenu()
            else {
                menuBackdrop.visibility = View.VISIBLE; menuBackdrop.isClickable = true; menuBackdrop.isFocusable = true
                menuCard.alpha = 0f; menuCard.scaleX = 0.90f; menuCard.scaleY = 0.90f
                menuCard.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(150L).setInterpolator(DecelerateInterpolator()).start()
            }
        }

        fun resolveCircleStatus(m: DirectChatMessage, onBlueBubble: Boolean = true): Pair<String, Int> {
            return when {
                m.readAtMs > 0L -> "circle_check_big" to (if (onBlueBubble) Color.parseColor("#A5F3FC") else Color.parseColor("#0EA5E9"))
                m.deliveredAtMs > 0L -> "circle_check" to (if (onBlueBubble) Color.parseColor("#E0F2FE") else GREEN)
                m.sentToCloud -> "circle_arrow_up" to (if (onBlueBubble) Color.parseColor("#BFDBFE") else colTextSub())
                else -> "circle_ellipsis" to (if (onBlueBubble) Color.parseColor("#93C5FD") else colTextSub())
            }
        }

        // ================= MULTI-SELECT (CLEAN WA HIGHLIGHT — ZERO SIDE BOXES!) & REACTIONS ENGINE =================
        val myUidKey = safeKey(myUid)
        val renderedRowWraps = LinkedHashMap<String, LinearLayout>()
        val renderedContentSigs = HashMap<String, String>()
        val renderedStatusIcons = HashMap<String, Pair<ImageView, Boolean>>()
        val renderedReactionBars = HashMap<String, LinearLayout>()
        val renderedProgressRings = HashMap<String, Triple<View, CircularProgressRingView, TextView>>()
        val renderedSelectableTvs = HashMap<String, Pair<TextView, DirectChatMessage>>()
        val renderedMessageTextViews = HashMap<String, MutableList<TextView>>()
        var activeQuoteFlashTask: Runnable? = null
        var activeSearchQueryText = ""
        var lastRenderedMsgIds = ArrayList<String>()
        var lastRenderedDayBucket = -1
        var lastRenderedIsLight: Boolean? = null
        var visibleMsgLimit = 14
        var emptyPlaceholderView: View? = null
        var loadMorePillView: View? = null

        fun getFreshMessageById(msgId: String): DirectChatMessage? =
            getLocalMessagesWith(activity, fKey).firstOrNull { it.id == msgId }

        fun getMyReactionInMap(rMap: Map<String, String>): String? =
            rMap[myUidKey] ?: rMap[myUid]

        fun updateSelectionVisualForId(id: String) {
            val isSel = selectedMsgIds.contains(id)
            renderedRowWraps[id]?.background = if (isSel) {
                GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(if (isLight) Color.parseColor("#4D1E3A8A") else Color.parseColor("#6B1D4ED8"))
                }
            } else null
        }

        fun syncMultiSelectBarUi() {
            if (multiSelectActive && selectedMsgIds.isEmpty()) {
                multiSelectActive = false
            }
            if (multiSelectActive) {
                header.visibility = View.GONE
                multiSelectHeader.visibility = View.VISIBLE
                tvSelCount.text = "${selectedMsgIds.size} selected"
            } else {
                multiSelectHeader.visibility = View.GONE
                header.visibility = View.VISIBLE
            }
            val singleSelId = if (multiSelectActive && selectedMsgIds.size == 1) selectedMsgIds.first() else null
            for (id in renderedRowWraps.keys) updateSelectionVisualForId(id)
            for ((id, pair) in renderedSelectableTvs) {
                val tv = pair.first
                val msgObj = pair.second
                val allowSelect = (id == singleSelId)
                if (tv.isTextSelectable != allowSelect) {
                    tv.setTextIsSelectable(allowSelect)
                    if (allowSelect) {
                        tv.customSelectionActionModeCallback = object : android.view.ActionMode.Callback {
                            private val QUOTE_MENU_ID = 98765
                            override fun onCreateActionMode(mode: android.view.ActionMode?, menu: android.view.Menu?): Boolean {
                                menu?.add(0, QUOTE_MENU_ID, 0, "Quote")?.setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS)
                                return true
                            }
                            override fun onPrepareActionMode(mode: android.view.ActionMode?, menu: android.view.Menu?): Boolean = false
                            override fun onActionItemClicked(mode: android.view.ActionMode?, item: android.view.MenuItem?): Boolean {
                                if (item?.itemId == QUOTE_MENU_ID) {
                                    val fullStr = tv.text?.toString().orEmpty()
                                    val st = tv.selectionStart.coerceIn(0, fullStr.length)
                                    val ed = tv.selectionEnd.coerceIn(0, fullStr.length)
                                    val a = minOf(st, ed); val b = maxOf(st, ed)
                                    val picked = if (b > a) fullStr.substring(a, b).trim() else msgObj.text.trim()
                                    mode?.finish()
                                    selectedMsgIds.clear()
                                    multiSelectActive = false
                                    syncMultiSelectBarUi()
                                    if (picked.isNotBlank()) {
                                        setReplyTarget(msgObj, openKeyboard = true, customQuote = picked)
                                    }
                                    return true
                                }
                                return false
                            }
                            override fun onDestroyActionMode(mode: android.view.ActionMode?) {}
                        }
                    } else {
                        tv.customSelectionActionModeCallback = null
                    }
                }
            }
        }

        fun exitMultiSelectMode() {
            if (!multiSelectActive && selectedMsgIds.isEmpty()) return
            selectedMsgIds.clear()
            multiSelectActive = false
            syncMultiSelectBarUi()
        }

        fun toggleMessageSelection(msgId: String) {
            if (!multiSelectActive) multiSelectActive = true
            if (selectedMsgIds.contains(msgId)) selectedMsgIds.remove(msgId)
            else selectedMsgIds.add(msgId)
            rootFrame.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            syncMultiSelectBarUi()
        }

        fun showFloatingReactionBurst(anchorView: View, emojiUnicode: String) {
            val ap = availableCustomEmojiAssets[emojiUnicode] ?: return
            val bmp = loadCustomEmojiBitmap(activity, ap) ?: return
            val rootLoc = IntArray(2)
            val ancLoc = IntArray(2)
            rootFrame.getLocationOnScreen(rootLoc)
            anchorView.getLocationOnScreen(ancLoc)
            val cx = (ancLoc[0] - rootLoc[0]) + anchorView.width / 2 - dp(24)
            val cy = (ancLoc[1] - rootLoc[1]) + anchorView.height / 2 - dp(24)
            val burst = ImageView(activity).apply {
                setImageBitmap(bmp)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.START).apply {
                    leftMargin = cx.coerceIn(dp(12), (rootFrame.width - dp(60)).coerceAtLeast(dp(12)))
                    topMargin = cy.coerceIn(dp(64), (rootFrame.height - dp(120)).coerceAtLeast(dp(64)))
                }
                scaleX = 0.25f; scaleY = 0.25f; alpha = 0f
            }
            rootFrame.addView(burst)
            burst.animate()
                .scaleX(1.22f).scaleY(1.22f).alpha(1f).translationY(-dp(26).toFloat())
                .setDuration(220L)
                .setInterpolator(OvershootInterpolator(2.0f))
                .withEndAction {
                    burst.animate()
                        .scaleX(0.7f).scaleY(0.7f).alpha(0f).translationY(-dp(52).toFloat())
                        .setDuration(200L)
                        .withEndAction { try { rootFrame.removeView(burst) } catch (_: Throwable) {} }
                        .start()
                }
                .start()
        }

        fun triggerDoubleTapVipReaction(msgId: String, anchorView: View) {
            val topEmoji = getTopVipReactionEmojis(activity, 1).firstOrNull() ?: return
            anchorView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val fresh = getFreshMessageById(msgId)
            val prevMine = fresh?.let { getMyReactionInMap(parseReactionsMap(it.reactionsJson)) }
            toggleVipReactionOnMessage(activity, friend.uid, msgId, topEmoji)
            if (prevMine != topEmoji) {
                showFloatingReactionBurst(anchorView, topEmoji)
            }
        }

        fun showSmartDeleteMessagesSheet(targetMsgs: List<DirectChatMessage>) {
            if (targetMsgs.isEmpty()) return
            val allEligibleBoth = targetMsgs.all { canDeleteMessageForEveryone(it, myUid) }
            val dDlg = Dialog(activity)
            dDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    if (isLight) intArrayOf(Color.parseColor("#FCFFFFFF"), Color.parseColor("#FCF4F7FC"))
                    else intArrayOf(Color.parseColor("#F8141B2B"), Color.parseColor("#FC090D16"))
                ).apply {
                    cornerRadius = dp(24).toFloat()
                    setStroke(dp(1), colHeaderStroke())
                }
                setPadding(dp(18), dp(18), dp(18), dp(16))
            }
            val cnt = targetMsgs.size
            card.addView(TextView(activity).apply {
                text = if (cnt == 1) "Delete Message?" else "Delete $cnt Messages?"
                setTextColor(colTextPrimary()); textSize = 17f; setTypeface(null, Typeface.BOLD)
            })
            card.addView(TextView(activity).apply {
                text = if (allEligibleBoth) {
                    "Sent within 6 hours — you can delete for both sides or only on your phone."
                } else {
                    "Delete ${if (cnt == 1) "this message" else "these $cnt messages"} from your device?"
                }
                setTextColor(colTextSub()); textSize = 12.2f; setPadding(0, dp(6), 0, dp(14))
            })

            val ids = targetMsgs.map { it.id }
            if (allEligibleBoth) {
                val btnBoth = TextView(activity).apply {
                    text = if (cnt == 1) "Delete for Everyone" else "Delete for Everyone ($cnt)"
                    gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13.2f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#EF4444")) }
                    setPadding(dp(12), dp(11), dp(12), dp(11))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                    setOnClickListener {
                        dDlg.dismiss()
                        exitMultiSelectMode()
                        deleteMessagesWithSync(activity, friend.uid, ids, forEveryone = true)
                        Toast.makeText(activity, "Deleted for everyone", Toast.LENGTH_SHORT).show()
                    }
                }
                springTap(btnBoth, 0.95f)
                card.addView(btnBoth)
            }

            val btnMe = TextView(activity).apply {
                text = if (cnt == 1) "Delete for Me" else "Delete for Me ($cnt)"
                gravity = Gravity.CENTER
                setTextColor(if (allEligibleBoth) Color.parseColor("#EF4444") else Color.WHITE)
                textSize = 13.2f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (allEligibleBoth) Color.parseColor("#1AEF4444") else Color.parseColor("#EF4444"))
                }
                setPadding(dp(12), dp(11), dp(12), dp(11))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                setOnClickListener {
                    dDlg.dismiss()
                    exitMultiSelectMode()
                    deleteMessagesWithSync(activity, friend.uid, ids, forEveryone = false)
                }
            }
            val btnCan = TextView(activity).apply {
                text = "Cancel"; gravity = Gravity.CENTER; setTextColor(colTextPrimary()); textSize = 13f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(colIconPillBg()) }
                setPadding(dp(12), dp(11), dp(12), dp(11))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setOnClickListener { dDlg.dismiss() }
            }
            springTap(btnMe, 0.95f); springTap(btnCan, 0.95f)
            card.addView(btnMe); card.addView(btnCan)

            dDlg.setContentView(card)
            dDlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setGravity(Gravity.CENTER)
                setLayout((activity.resources.displayMetrics.widthPixels * 0.84f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
                setDimAmount(0.55f)
            }
            dDlg.show()
        }

        btnSelClose.setOnClickListener { exitMultiSelectMode() }
        btnSelCopy.setOnClickListener {
            val allMsgs = getLocalMessagesWith(activity, fKey)
            val chosen = allMsgs.filter { it.id in selectedMsgIds }
            val combined = chosen.mapNotNull { m ->
                when {
                    m.text.isNotBlank() -> m.text
                    m.songTitle.isNotBlank() -> "${m.songTitle} - ${m.songArtist}"
                    else -> null
                }
            }.joinToString("\n")
            if (combined.isNotBlank()) {
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Selected Messages", combined))
                Toast.makeText(activity, "Copied ${chosen.size} message${if (chosen.size == 1) "" else "s"}", Toast.LENGTH_SHORT).show()
            }
            exitMultiSelectMode()
        }
        btnSelDelete.setOnClickListener {
            val allMsgs = getLocalMessagesWith(activity, fKey)
            val chosen = allMsgs.filter { it.id in selectedMsgIds }
            if (chosen.isNotEmpty()) showSmartDeleteMessagesSheet(chosen)
        }

        // VIP-ONLY EMOJI REACTION PICKER SHEET (for '+' button on reaction bar)
        fun openVipReactionPickerSheet(msgId: String) {
            ensureCustomEmojisScanned(activity)
            val freqMap = readVipReactionFreqMap(activity)
            val allVip = CUSTOM_EMOJI_REGISTRY.map { it.first }
                .filter { availableCustomEmojiAssets.containsKey(it) }
                .sortedByDescending { freqMap[it] ?: 0 }
            if (allVip.isEmpty()) {
                Toast.makeText(activity, "VIP emojis only — add custom emojis in assets/emojis/", Toast.LENGTH_SHORT).show()
                return
            }
            val rDlg = Dialog(activity)
            rDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val sheet = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
                    else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
                ).apply {
                    val r = dp(24).toFloat()
                    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                    setStroke(dp(1), colHeaderStroke())
                }
                setPadding(dp(14), dp(12), dp(14), dp(18))
            }
            sheet.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
                background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(colTextSub()) }
            })
            sheet.addView(TextView(activity).apply {
                text = "VIP Emoji Reactions (${allVip.size})"
                setTextColor(colTextPrimary()); textSize = 14f; setTypeface(null, Typeface.BOLD)
                setPadding(dp(4), 0, 0, dp(10))
            })
            val sc = ScrollView(activity).apply {
                isVerticalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(260))
            }
            val grid = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            val cols = 6
            var r = 0
            while (r < allVip.size) {
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                }
                for (c in 0 until cols) {
                    val idx = r + c
                    if (idx < allVip.size) {
                        val uni = allVip[idx]
                        val ap = availableCustomEmojiAssets[uni]
                        val bmp = ap?.let { loadCustomEmojiBitmap(activity, it) }
                        val cell = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f)
                            setOnClickListener {
                                rDlg.dismiss()
                                toggleVipReactionOnMessage(activity, friend.uid, msgId, uni)
                            }
                        }
                        if (bmp != null) {
                            cell.addView(ImageView(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER)
                                setImageBitmap(bmp); scaleType = ImageView.ScaleType.FIT_CENTER
                            })
                        }
                        springTap(cell, 0.84f)
                        row.addView(cell)
                    } else {
                        row.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f) })
                    }
                }
                grid.addView(row)
                r += cols
            }
            sc.addView(grid)
            sheet.addView(sc)
            rDlg.setContentView(sheet)
            rDlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setGravity(Gravity.BOTTOM)
                setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setDimAmount(0.55f)
            }
            rDlg.show()
        }

        // WA/TG REACTION DETAILS & QUICK-ADD SHEET (tapping any reaction pill under a message shows WHO reacted + lets you add/change YOUR reaction or remove ONLY yours!)
        fun openReactionDetailsSheet(msgId: String) {
            val freshMsg = getFreshMessageById(msgId) ?: return
            val rMap = parseReactionsMap(freshMsg.reactionsJson)
            val myCur = getMyReactionInMap(rMap)
            val topVip = getTopVipReactionEmojis(activity, 6)

            val rdDlg = Dialog(activity)
            rdDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val sheet = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
                    else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
                ).apply {
                    val r = dp(24).toFloat()
                    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                    setStroke(dp(1), colHeaderStroke())
                }
                setPadding(dp(16), dp(12), dp(16), dp(20))
            }
            sheet.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12) }
                background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(colTextSub()) }
            })
            sheet.addView(TextView(activity).apply {
                text = if (myCur == null) "Add Your Reaction" else "Reactions"
                setTextColor(colTextPrimary()); textSize = 15.5f; setTypeface(null, Typeface.BOLD)
                setPadding(dp(2), 0, 0, dp(10))
            })

            // 1. Quick VIP Bar to ADD or SWITCH your reaction in 1 tap!
            if (topVip.isNotEmpty()) {
                val quickBar = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(colIconPillBg()) }
                    setPadding(dp(8), dp(7), dp(8), dp(7))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
                }
                for (uni in topVip) {
                    val ap = availableCustomEmojiAssets[uni] ?: continue
                    val bmp = loadCustomEmojiBitmap(activity, ap) ?: continue
                    val isMineSel = uni == myCur
                    val btn = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
                        background = if (isMineSel) GradientDrawable().apply {
                            shape = GradientDrawable.OVAL; setColor(Color.argb(46, 37, 99, 235))
                        } else null
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(27), dp(27), Gravity.CENTER)
                            setImageBitmap(bmp); scaleType = ImageView.ScaleType.FIT_CENTER
                        })
                        setOnClickListener {
                            rdDlg.dismiss()
                            toggleVipReactionOnMessage(activity, friend.uid, msgId, uni)
                        }
                    }
                    springTap(btn, 0.82f)
                    quickBar.addView(btn)
                }
                if (availableCustomEmojiAssets.size > topVip.size) {
                    val plusBtn = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colMenuBg()) }
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                            setImageDrawable(FzGlyph("plus", colIconTint()))
                        })
                        setOnClickListener {
                            rdDlg.dismiss()
                            openVipReactionPickerSheet(msgId)
                        }
                    }
                    springTap(plusBtn, 0.84f)
                    quickBar.addView(plusBtn)
                }
                sheet.addView(quickBar)
            }

            // 2. Who Reacted List (You can remove ONLY yours; Friend's reaction is clearly labeled!)
            val seenUsers = HashSet<String>()
            for ((uKey, em) in rMap) {
                if (!availableCustomEmojiAssets.containsKey(em)) continue
                val normU = safeKey(uKey)
                if (!seenUsers.add(normU)) continue
                val isSelfR = (normU == myUidKey || uKey == myUid)
                val ap = availableCustomEmojiAssets[em] ?: continue
                val bmp = loadCustomEmojiBitmap(activity, ap) ?: continue
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(4), dp(9), dp(4), dp(9))
                    if (isSelfR) {
                        setOnClickListener {
                            rdDlg.dismiss()
                            toggleVipReactionOnMessage(activity, friend.uid, msgId, em)
                        }
                    }
                }
                val txtCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                txtCol.addView(TextView(activity).apply {
                    text = if (isSelfR) "You" else friend.name
                    setTextColor(colTextPrimary()); textSize = 14f; setTypeface(null, Typeface.BOLD)
                })
                txtCol.addView(TextView(activity).apply {
                    text = if (isSelfR) "Tap to remove your reaction" else "Reacted"
                    setTextColor(if (isSelfR) Color.parseColor("#EF4444") else colTextSub()); textSize = 11f
                })
                row.addView(txtCol)
                row.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
                    setImageBitmap(bmp); scaleType = ImageView.ScaleType.FIT_CENTER
                })
                sheet.addView(row)
            }

            rdDlg.setContentView(sheet)
            rdDlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setGravity(Gravity.BOTTOM)
                setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setDimAmount(0.55f)
            }
            rdDlg.show()
        }

        // Populates the overlapping VIP-emoji reaction pill on any bubble in O(1) with snappy pop!
        fun bindReactionStrip(strip: LinearLayout, m: DirectChatMessage, animatePop: Boolean) {
            val rMap = parseReactionsMap(m.reactionsJson)
            val counts = LinkedHashMap<String, Int>()
            val mineSet = HashSet<String>()
            val seenU = HashSet<String>()
            for ((uidKey, em) in rMap) {
                if (availableCustomEmojiAssets.containsKey(em)) {
                    val normU = safeKey(uidKey)
                    if (!seenU.add(normU)) continue
                    counts[em] = (counts[em] ?: 0) + 1
                    if (normU == myUidKey || uidKey == myUid) mineSet.add(em)
                }
            }
            strip.removeAllViews()
            if (counts.isEmpty()) {
                strip.visibility = View.GONE
                return
            }
            strip.visibility = View.VISIBLE
            for ((em, cnt) in counts) {
                val isMineR = em in mineSet
                val ap = availableCustomEmojiAssets[em] ?: continue
                val bmp = loadCustomEmojiBitmap(activity, ap) ?: continue
                val chip = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(
                            if (isMineR) (if (isLight) Color.parseColor("#DBEAFE") else Color.parseColor("#283B82F6"))
                            else (if (isLight) Color.WHITE else Color.parseColor("#1D2538"))
                        )
                        setStroke(dp(1), if (isMineR) ACCENT_SKY else colHeaderStroke())
                    }
                    elevation = dp(2).toFloat()
                    setPadding(dp(6), dp(3), dp(6), dp(3))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        marginEnd = dp(4)
                    }
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        openReactionDetailsSheet(m.id)
                    }
                }
                chip.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(17), dp(17))
                    setImageBitmap(bmp); scaleType = ImageView.ScaleType.FIT_CENTER
                })
                if (cnt > 1) {
                    chip.addView(TextView(activity).apply {
                        text = "$cnt"; setTextColor(if (isMineR) ACCENT_BLUE else colTextPrimary())
                        textSize = 10.2f; setTypeface(null, Typeface.BOLD)
                        setPadding(dp(4), 0, 0, 0)
                    })
                }
                springTap(chip, 0.88f)
                strip.addView(chip)
            }
            if (animatePop) {
                strip.scaleX = 0.72f; strip.scaleY = 0.72f
                strip.animate().scaleX(1f).scaleY(1f).setDuration(175L).setInterpolator(OvershootInterpolator(1.6f)).start()
            }
        }

        fun showMessageTapPopup(msgId: String, anchorView: View) {
            val m = getFreshMessageById(msgId) ?: return
            val isAi = m.isAiReply || m.senderUid == "__nova_ai__"
            val isMine = !isAi && m.senderUid == myUid
            val (statusIcon, statusCol) = if (isMine) resolveCircleStatus(m, onBlueBubble = false) else ("circle_check" to colTextSub())
            val statusStr = when {
                isAi -> "Nova AI • ${formatChatClockTime(m.tsMs)}"
                !isMine -> "Received • ${formatChatClockTime(m.tsMs)}"
                m.readAtMs > 0L -> "Read • ${formatChatClockTime(m.readAtMs)}"
                m.deliveredAtMs > 0L -> "Delivered • ${formatChatClockTime(m.deliveredAtMs)}"
                m.sentToCloud -> "Sent • ${formatChatClockTime(m.tsMs)}"
                else -> "Sending • ${formatChatClockTime(m.tsMs)}"
            }

            // 1. Build Most-Used VIP-Emoji-Only Floating Reaction Bar right above popup!
            val topVip = getTopVipReactionEmojis(activity, 6)
            val myCurReact = getMyReactionInMap(parseReactionsMap(m.reactionsJson))
            vipReactionBar.removeAllViews()
            if (topVip.isNotEmpty()) {
                vipReactionBar.background = GradientDrawable().apply {
                    cornerRadius = dp(24).toFloat()
                    setColor(colMenuBg())
                    setStroke(dp(1), colHeaderStroke())
                }
                for (uni in topVip) {
                    val ap = availableCustomEmojiAssets[uni] ?: continue
                    val bmp = loadCustomEmojiBitmap(activity, ap) ?: continue
                    val activeR = uni == myCurReact
                    val rBtn = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(3) }
                        background = if (activeR) GradientDrawable().apply {
                            shape = GradientDrawable.OVAL; setColor(Color.argb(46, 37, 99, 235))
                        } else null
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(25), dp(25), Gravity.CENTER)
                            setImageBitmap(bmp); scaleType = ImageView.ScaleType.FIT_CENTER
                        })
                        setOnClickListener {
                            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            closeMsgPopup()
                            toggleVipReactionOnMessage(activity, friend.uid, m.id, uni)
                        }
                    }
                    springTap(rBtn, 0.80f)
                    vipReactionBar.addView(rBtn)
                }
                if (availableCustomEmojiAssets.size > topVip.size) {
                    val moreR = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                            setImageDrawable(FzGlyph("plus", colIconTint()))
                        })
                        setOnClickListener {
                            closeMsgPopup()
                            openVipReactionPickerSheet(m.id)
                        }
                    }
                    springTap(moreR, 0.84f)
                    vipReactionBar.addView(moreR)
                }
            }

            // 2. Build Compact Action Card
            msgPopupCard.removeAllViews()
            msgPopupCard.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(colMenuBg())
                setStroke(dp(1), colHeaderStroke())
            }

            val statusRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(colIconPillBg()) }
                setPadding(dp(9), dp(6), dp(9), dp(6))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(4) }
            }
            statusRow.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginEnd = dp(6) }
                setImageDrawable(FzGlyph(statusIcon, statusCol))
            })
            statusRow.addView(TextView(activity).apply {
                text = statusStr; setTextColor(statusCol); textSize = 10.6f; setTypeface(null, Typeface.BOLD)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            msgPopupCard.addView(statusRow)

            fun addCompactAction(iconKind: String, label: String, tint: Int, onTap: () -> Unit) {
                val r = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(9), dp(8), dp(9), dp(8))
                    setOnClickListener { closeMsgPopup(); onTap() }
                }
                r.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(9) }
                    setImageDrawable(FzGlyph(iconKind, tint))
                })
                r.addView(TextView(activity).apply {
                    text = label; setTextColor(tint); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                springTap(r, 0.94f)
                msgPopupCard.addView(r)
            }

            addCompactAction("chat", "Reply", ACCENT_SKY) {
                setReplyTarget(m, openKeyboard = true)
            }
            val detectedLink = extractFirstUrlFromText(m.text)
            if (detectedLink != null) {
                addCompactAction("room_invite", "Open Link", GREEN) {
                    try {
                        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(detectedLink)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        })
                    } catch (_: Throwable) {
                        Toast.makeText(activity, "Could not open link", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            if ((m.mediaType == "IMAGE" || m.mediaType == "VIDEO") && (m.mediaLocalPath.isNotBlank() || m.mediaUrl.startsWith("http"))) {
                addCompactAction("circle_arrow_up", "Save to Gallery", GREEN) {
                    val f = m.mediaLocalPath.takeIf { it.isNotBlank() }?.let { java.io.File(it) }?.takeIf { it.exists() }
                    if (f != null) {
                        saveMediaFileToGallery(activity, f, m.mediaType, m.mediaFileName)
                    } else {
                        Toast.makeText(activity, "Downloading to save...", Toast.LENGTH_SHORT).show()
                        downloadMediaMessageLocallyAsync(activity, friend.uid, m, silent = false) { dlF ->
                            if (dlF != null && dlF.exists()) saveMediaFileToGallery(activity, dlF, m.mediaType, m.mediaFileName)
                        }
                    }
                }
            }
            if (m.text.isNotBlank() && !isPureShortEmojiMessage(m.text)) {
                addCompactAction("chat", "Select & Quote", Color.parseColor("#8B5CF6")) {
                    selectedMsgIds.clear()
                    multiSelectActive = true
                    selectedMsgIds.add(m.id)
                    syncMultiSelectBarUi()
                    Toast.makeText(activity, "Long-press any word in the bubble to Quote!", Toast.LENGTH_SHORT).show()
                }
            }
            if (m.text.isNotBlank()) {
                addCompactAction("copy", "Copy", colTextPrimary()) {
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Chat Message", m.text))
                    Toast.makeText(activity, "Copied", Toast.LENGTH_SHORT).show()
                }
            }
            if (isMine && m.text.isNotBlank()) {
                addCompactAction("chat", "Edit", ACCENT_SKY) { showGlassEditMessageSheet(m) }
            }
            if (m.songTitle.isNotBlank()) {
                addCompactAction("play", "Play Song", GREEN) {
                    val trk = NovaTrack(
                        id = m.songId.ifBlank { "chat_${m.id}" },
                        title = m.songTitle,
                        artist = m.songArtist,
                        streamUrl = m.songStreamUrl,
                        artworkUrl = m.songArtUrl.takeIf { it.isNotBlank() },
                        isLocal = false
                    )
                    handleChatSongToggle(trk)
                }
            }
            addCompactAction("check", "Select", colTextPrimary()) {
                toggleMessageSelection(m.id)
            }
            addCompactAction("trash", if (canDeleteMessageForEveryone(m, myUid)) "Delete..." else "Delete", Color.parseColor("#EF4444")) {
                showSmartDeleteMessagesSheet(listOf(m))
            }

            val rootLoc = IntArray(2)
            val ancLoc = IntArray(2)
            rootFrame.getLocationOnScreen(rootLoc)
            anchorView.getLocationOnScreen(ancLoc)

            val popW = dp(200)
            val estPopH = dp(40 + (msgPopupCard.childCount - 1) * 35 + 16)
            val reactH = if (topVip.isNotEmpty()) dp(50) else 0
            val relLeft = ancLoc[0] - rootLoc[0]
            val relTop = ancLoc[1] - rootLoc[1]
            val relBottom = relTop + anchorView.height
            val rootW = rootFrame.width.coerceAtLeast(dp(320))
            val rootH = rootFrame.height.coerceAtLeast(dp(500))

            val targetX = if (isMine) {
                (relLeft + anchorView.width - popW).coerceIn(dp(12), rootW - popW - dp(12))
            } else {
                relLeft.coerceIn(dp(12), rootW - popW - dp(12))
            }
            val spaceBelow = rootH - relBottom - dp(96)
            val minPopTop = dp(76) + reactH
            val targetY = if (spaceBelow >= estPopH) {
                (relBottom + dp(6)).coerceAtLeast(minPopTop)
            } else {
                (relTop - estPopH - dp(6)).coerceIn(minPopTop, (rootH - estPopH - dp(96)).coerceAtLeast(minPopTop))
            }

            popupSelectableHost.removeAllViews()
            popupSelectableHost.visibility = View.GONE
            if (false && m.text.isNotBlank() && !isPureShortEmojiMessage(m.text)) {
                val maxSelW = (rootW * 0.78f).toInt().coerceIn(dp(180), dp(312))
                val selBubble = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        if (isMine) intArrayOf(Color.parseColor("#3B82F6"), Color.parseColor("#2563EB"))
                        else if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F8FAFD"))
                        else intArrayOf(Color.parseColor("#182032"), Color.parseColor("#121826"))
                    ).apply {
                        cornerRadius = dp(18).toFloat()
                        setStroke(dp(1), if (isMine) Color.parseColor("#88BAE6FD") else Color.parseColor("#663B82F6"))
                    }
                    setPadding(dp(12), dp(9), dp(12), dp(8))
                }
                val selTv = TextView(activity).apply {
                    text = m.text
                    typeface = activeChatTypeface
                    setTextColor(if (isMine) Color.WHITE else colTextPrimary())
                    textSize = 14.6f
                    setLineSpacing(dp(2).toFloat(), 1.14f)
                    maxWidth = maxSelW - dp(24)
                    maxLines = 8
                    setTextIsSelectable(true)
                    highlightColor = if (isMine) Color.parseColor("#66FEF08A") else Color.parseColor("#551D4ED8")
                }
                selTv.customSelectionActionModeCallback = object : android.view.ActionMode.Callback {
                    private val QUOTE_MENU_ID = 98765
                    override fun onCreateActionMode(mode: android.view.ActionMode?, menu: android.view.Menu?): Boolean {
                        menu?.add(0, QUOTE_MENU_ID, 0, "Quote")?.setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS)
                        return true
                    }
                    override fun onPrepareActionMode(mode: android.view.ActionMode?, menu: android.view.Menu?): Boolean = false
                    override fun onActionItemClicked(mode: android.view.ActionMode?, item: android.view.MenuItem?): Boolean {
                        if (item?.itemId == QUOTE_MENU_ID) {
                            val st = selTv.selectionStart.coerceIn(0, m.text.length)
                            val ed = selTv.selectionEnd.coerceIn(0, m.text.length)
                            val a = minOf(st, ed); val b = maxOf(st, ed)
                            val picked = if (b > a) m.text.substring(a, b).trim() else m.text.trim()
                            mode?.finish()
                            closeMsgPopup()
                            if (picked.isNotBlank()) {
                                setReplyTarget(m, openKeyboard = true, customQuote = picked)
                            }
                            return true
                        }
                        return false
                    }
                    override fun onDestroyActionMode(mode: android.view.ActionMode?) {}
                }
                selBubble.addView(selTv)
                selBubble.addView(TextView(activity).apply {
                    text = "Hold text to select & Quote"
                    setTextColor(if (isMine) Color.parseColor("#CCDBEAFE") else colTextSub())
                    textSize = 9.4f
                    setPadding(0, dp(4), 0, 0)
                })
                popupSelectableHost.addView(selBubble)
                val selX = relLeft.coerceIn(dp(12), (rootW - maxSelW - dp(12)).coerceAtLeast(dp(12)))
                val selY = relTop.coerceIn(dp(64) + lastSysTop, (rootH - dp(180)).coerceAtLeast(dp(64)))
                popupSelectableHost.layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                    leftMargin = selX; topMargin = selY
                }
                popupSelectableHost.visibility = View.VISIBLE
            } else {
                popupSelectableHost.visibility = View.GONE
            }

            msgPopupCard.layoutParams = FrameLayout.LayoutParams(popW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                leftMargin = targetX; topMargin = targetY
            }

            if (topVip.isNotEmpty()) {
                val estBarW = dp(16 + topVip.size * 37 + (if (availableCustomEmojiAssets.size > topVip.size) 30 else 0))
                val barX = if (isMine) {
                    (rootW - estBarW - dp(14)).coerceIn(dp(12), (rootW - estBarW - dp(12)).coerceAtLeast(dp(12)))
                } else {
                    targetX.coerceIn(dp(12), (rootW - estBarW - dp(12)).coerceAtLeast(dp(12)))
                }
                val barY = (targetY - dp(54)).coerceAtLeast(dp(68) + lastSysTop)
                vipReactionBar.layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                    leftMargin = barX; topMargin = barY
                }
                vipReactionBar.visibility = View.VISIBLE
                vipReactionBar.alpha = 0f; vipReactionBar.scaleX = 0.82f; vipReactionBar.scaleY = 0.82f
                vipReactionBar.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(155L).setInterpolator(OvershootInterpolator(1.22f)).start()
            } else {
                vipReactionBar.visibility = View.GONE
            }

            msgPopupBackdrop.visibility = View.VISIBLE
            msgPopupBackdrop.isClickable = true; msgPopupBackdrop.isFocusable = true
            msgPopupCard.pivotX = if (isMine) popW.toFloat() else 0f
            msgPopupCard.pivotY = if (spaceBelow >= estPopH) 0f else estPopH.toFloat()
            msgPopupCard.alpha = 0f; msgPopupCard.scaleX = 0.86f; msgPopupCard.scaleY = 0.86f
            msgPopupCard.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(150L).setInterpolator(OvershootInterpolator(1.14f)).start()
        }

        // Single-message Row Builder (used ONLY for brand-new / edited messages — ZERO full rebuilds!)
        val songCardTargetW = (activity.resources.displayMetrics.widthPixels * 0.78f).toInt().coerceIn(dp(276), dp(334))
        val bubbleTextMaxW = (activity.resources.displayMetrics.widthPixels * 0.72f).toInt().coerceIn(dp(220), dp(304))

        fun applyZeroCutTextLayout(tv: TextView, maxW: Int) {
            tv.maxWidth = maxW
            tv.setHorizontallyScrolling(false)
            tv.maxLines = Int.MAX_VALUE
            tv.ellipsize = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                tv.hyphenationFrequency = android.text.Layout.HYPHENATION_FREQUENCY_NONE
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tv.breakStrategy = android.graphics.text.LineBreaker.BREAK_STRATEGY_SIMPLE
            }
        }

        fun jumpToAndHighlightQuotedMessage(targetMsgId: String, quotedSnippet: String, isPartialQuote: Boolean) {
            if (targetMsgId.isBlank()) return
            fun executeJumpAndFlash(origRow: View) {
                val targetY = (origRow.top - (msgScroll.height / 3).coerceAtLeast(dp(110))).coerceAtLeast(0)
                activeScrollAnim?.cancel()
                activeScrollAnim = ObjectAnimator.ofInt(msgScroll, "scrollY", msgScroll.scrollY, targetY).apply {
                    duration = 220L
                    interpolator = PathInterpolator(0.20f, 0.94f, 0.25f, 1f)
                    start()
                }
                val cleanSnippet = quotedSnippet.trim()
                if (isPartialQuote && cleanSnippet.isNotBlank()) {
                    val tvList = renderedMessageTextViews[targetMsgId].orEmpty()
                    var highlightedTv: TextView? = null
                    var prevCharSeq: CharSequence? = null
                    for (tv in tvList) {
                        val curCs = tv.text ?: continue
                        val fullStr = curCs.toString()
                        val idx = fullStr.indexOf(cleanSnippet, ignoreCase = true)
                        if (idx >= 0) {
                            val ssb = SpannableStringBuilder(curCs)
                            val endIdx = (idx + cleanSnippet.length).coerceAtMost(ssb.length)
                            val isDarkText = tv.currentTextColor == Color.WHITE
                            val flashSpan = ChatQuoteFlashSpan(
                                bgColor = if (isDarkText) Color.parseColor("#D9FDE047") else Color.parseColor("#CCFEF08A"),
                                borderColor = if (isDarkText) Color.parseColor("#FFFACC15") else Color.parseColor("#FFF59E0B"),
                                textColor = Color.parseColor("#0F172A"),
                                density = d
                            )
                            ssb.setSpan(flashSpan, idx, endIdx, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            prevCharSeq = curCs
                            highlightedTv = tv
                            tv.text = ssb
                            break
                        }
                    }
                    if (highlightedTv != null && prevCharSeq != null) {
                        activeQuoteFlashTask?.let { mainHandler.removeCallbacks(it) }
                        val restoreTv = highlightedTv
                        val restoreCs = prevCharSeq
                        val restoreTask = Runnable {
                            if (dlg.isShowing) {
                                try { restoreTv.text = restoreCs } catch (_: Throwable) {}
                            }
                        }
                        activeQuoteFlashTask = restoreTask
                        mainHandler.postDelayed(restoreTask, 2100L)
                        return
                    }
                }
                // Whole-message reply fallback: smooth Telegram row highlight flash (no bouncy scale jitter!)
                val flashBg = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#443B82F6"))
                }
                origRow.background = flashBg
                ValueAnimator.ofInt(68, 0).apply {
                    duration = 1150L
                    startDelay = 280L
                    addUpdateListener { a ->
                        val av = a.animatedValue as Int
                        flashBg.setColor(Color.argb(av, 59, 130, 246))
                    }
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            if (!selectedMsgIds.contains(targetMsgId)) origRow.background = null
                        }
                    })
                    start()
                }
            }

            val existing = renderedRowWraps[targetMsgId]
            if (existing != null) {
                executeJumpAndFlash(existing)
                return
            }
            // Original message is older than current window -> auto-load it and jump + highlight!
            val allNow = getLocalMessagesWith(activity, fKey)
            val idxInAll = allNow.indexOfFirst { it.id == targetMsgId }
            if (idxInAll >= 0) {
                visibleMsgLimit = maxOf(visibleMsgLimit, allNow.size - idxInAll + 4)
                hasCompletedInitialRender = false
                renderChatMessages(false)
                msgCol.post {
                    renderedRowWraps[targetMsgId]?.let { executeJumpAndFlash(it) }
                }
            }
        }

        fun buildSingleMessageRowView(m: DirectChatMessage, sameSenderAsNext: Boolean): LinearLayout {
            if (m.isSystemMsg || m.senderUid == "__system__") {
                return LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dp(4); bottomMargin = dp(8)
                    }
                    addView(TextView(activity).apply {
                        text = m.text
                        setTextColor(colDatePillFg())
                        textSize = 11f
                        setTypeface(null, Typeface.BOLD)
                        gravity = Gravity.CENTER
                        background = GradientDrawable().apply {
                            cornerRadius = dp(13).toFloat()
                            setColor(colDatePillBg())
                        }
                        setPadding(dp(12), dp(5), dp(12), dp(5))
                    })
                }
            }
            val isAi = m.isAiReply || m.senderUid == "__nova_ai__"
            val isMine = !isAi && m.senderUid == myUid

            val rowWrap = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = if (isMine) Gravity.END or Gravity.CENTER_VERTICAL else Gravity.START or Gravity.CENTER_VERTICAL
                setPadding(dp(2), dp(1), dp(2), dp(1))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = if (sameSenderAsNext) dp(3) else dp(10)
                }
            }

            val bubbleStack = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = if (isMine) Gravity.END else Gravity.START
                layoutParams = LinearLayout.LayoutParams(
                    if (isAi) 0 else ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    if (isAi) 1f else 0f
                )
            }

            fun addQuotedReplyStripIfAny(parent: LinearLayout, onBlueBg: Boolean) {
                if (m.replyToPreview.isBlank()) return
                val quoteMaxTextW = (bubbleTextMaxW - dp(36)).coerceAtLeast(dp(156))
                val origMsg = if (m.replyToId.isNotBlank()) getFreshMessageById(m.replyToId) else null
                val thumbAny: Any? = when {
                    origMsg == null -> null
                    origMsg.mediaType == "IMAGE" || origMsg.mediaType == "VIDEO" -> {
                        origMsg.mediaLocalPath.takeIf { it.isNotBlank() && java.io.File(it).exists() }?.let { java.io.File(it) }
                            ?: origMsg.mediaUrl.takeIf { it.startsWith("http") }
                    }
                    origMsg.mediaType == "ALBUM" -> {
                        val firstObj = try { JSONArray(origMsg.albumItemsJson.ifBlank { "[]" }).optJSONObject(0) } catch (_: Throwable) { null }
                        val lp = firstObj?.optString("localPath", "").orEmpty()
                        val u = firstObj?.optString("url", "").orEmpty()
                        lp.takeIf { it.isNotBlank() && java.io.File(it).exists() }?.let { java.io.File(it) } ?: u.takeIf { it.startsWith("http") }
                    }
                    origMsg.songArtUrl.startsWith("http") -> origMsg.songArtUrl
                    else -> null
                }

                val quoteBox = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    minimumWidth = dp(116)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(
                            when {
                                onBlueBg -> Color.parseColor("#330A1633")
                                isLight -> Color.parseColor("#EEF3FA")
                                else -> Color.parseColor("#1D2538")
                            }
                        )
                    }
                    setPadding(dp(8), dp(6), dp(9), dp(6))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(5)
                    }
                    setOnClickListener {
                        if (m.replyToId.isNotBlank()) {
                            jumpToAndHighlightQuotedMessage(m.replyToId, m.replyToPreview, m.replyIsQuote)
                        }
                    }
                }
                quoteBox.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(3), dp(30)).apply { marginEnd = dp(8) }
                    background = GradientDrawable().apply {
                        cornerRadius = dp(2).toFloat()
                        setColor(
                            when {
                                m.replyIsQuote && onBlueBg -> Color.parseColor("#FDE047")
                                m.replyIsQuote -> Color.parseColor("#8B5CF6")
                                onBlueBg -> Color.parseColor("#BAE6FD")
                                else -> ACCENT_SKY
                            }
                        )
                    }
                })
                if (thumbAny != null) {
                    val qThumb = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(8) }
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(6).toFloat()) }
                        }
                        clipToOutline = true
                    }
                    try { Glide.with(activity).load(thumbAny).override(72, 72).centerCrop().into(qThumb) } catch (_: Throwable) {}
                    quoteBox.addView(qThumb)
                }
                val qCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                val qHeadRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                val accentTitleCol = if (onBlueBg) Color.parseColor("#FEF08A") else if (m.replyIsQuote) Color.parseColor("#8B5CF6") else ACCENT_SKY
                qHeadRow.addView(TextView(activity).apply {
                    text = m.replyToSender.ifBlank { "Reply" }
                    setTextColor(accentTitleCol)
                    textSize = 11f; setTypeface(null, Typeface.BOLD)
                    maxWidth = (quoteMaxTextW - dp(18)).coerceAtLeast(dp(80))
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                if (m.replyIsQuote) {
                    qHeadRow.addView(TextView(activity).apply {
                        text = "”"
                        setTextColor(accentTitleCol)
                        textSize = 14f; setTypeface(null, Typeface.BOLD)
                        includeFontPadding = false
                        setPadding(dp(8), 0, 0, 0)
                    })
                }
                qCol.addView(qHeadRow)
                qCol.addView(TextView(activity).apply {
                    text = m.replyToPreview
                    typeface = activeChatTypeface
                    setTextColor(if (onBlueBg) Color.parseColor("#F1F5F9") else colTextSub())
                    textSize = 11.8f
                    maxWidth = quoteMaxTextW
                    maxLines = 2; ellipsize = TextUtils.TruncateAt.END
                })
                quoteBox.addView(qCol)
                parent.addView(quoteBox)
            }

            fun wireBubbleTapAndLongPress(target: View, onNormalTap: (() -> Unit)? = null) {
                var lastTapAtMs = 0L
                var pendingSingleTap: Runnable? = null
                var swipeStartX = 0f
                var swipeStartY = 0f
                var isSwipingReply = false
                var swipeTriggeredHaptic = false
                var suppressLongPressUntilMs = 0L
                val swipeThreshold = dp(42).toFloat()
                val swipeMaxPx = dp(58).toFloat()
                val touchSlop = dp(10).toFloat()

                target.setOnTouchListener { v, ev ->
                    if (multiSelectActive) return@setOnTouchListener false
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            swipeStartX = ev.rawX
                            swipeStartY = ev.rawY
                            isSwipingReply = false
                            swipeTriggeredHaptic = false
                            false
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = ev.rawX - swipeStartX
                            val dy = ev.rawY - swipeStartY
                            if (kotlin.math.abs(dx) > dp(6) || kotlin.math.abs(dy) > dp(8)) {
                                v.cancelLongPress()
                                v.isPressed = false
                            }
                            if (!isSwipingReply && dx > touchSlop && dx > kotlin.math.abs(dy) * 1.25f) {
                                isSwipingReply = true
                                suppressLongPressUntilMs = System.currentTimeMillis() + 600L
                                v.cancelLongPress()
                                v.isPressed = false
                                pendingSingleTap?.let { mainHandler.removeCallbacks(it) }
                                pendingSingleTap = null
                                v.parent?.requestDisallowInterceptTouchEvent(true)
                            }
                            if (isSwipingReply) {
                                val clamped = (dx * 0.62f).coerceIn(0f, swipeMaxPx)
                                bubbleStack.translationX = clamped
                                if (clamped >= swipeThreshold && !swipeTriggeredHaptic) {
                                    swipeTriggeredHaptic = true
                                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                }
                                true
                            } else false
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            if (isSwipingReply) {
                                v.cancelLongPress()
                                v.isPressed = false
                                suppressLongPressUntilMs = System.currentTimeMillis() + 450L
                                v.parent?.requestDisallowInterceptTouchEvent(false)
                                val shouldReply = bubbleStack.translationX >= swipeThreshold && ev.actionMasked == MotionEvent.ACTION_UP
                                bubbleStack.animate()
                                    .translationX(0f)
                                    .setDuration(180L)
                                    .setInterpolator(OvershootInterpolator(1.25f))
                                    .start()
                                isSwipingReply = false
                                if (shouldReply) {
                                    setReplyTarget(m, openKeyboard = true)
                                }
                                true
                            } else false
                        }
                        else -> false
                    }
                }

                target.setOnClickListener { v ->
                    if (isSwipingReply || System.currentTimeMillis() < suppressLongPressUntilMs) return@setOnClickListener
                    if (multiSelectActive) {
                        pendingSingleTap?.let { mainHandler.removeCallbacks(it) }
                        pendingSingleTap = null
                        toggleMessageSelection(m.id)
                        return@setOnClickListener
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastTapAtMs <= 215L) {
                        lastTapAtMs = 0L
                        pendingSingleTap?.let { mainHandler.removeCallbacks(it) }
                        pendingSingleTap = null
                        triggerDoubleTapVipReaction(m.id, v)
                    } else {
                        lastTapAtMs = now
                        val singleAction = Runnable {
                            pendingSingleTap = null
                            if (!dlg.isShowing || multiSelectActive || isSwipingReply) return@Runnable
                            if (onNormalTap != null) onNormalTap()
                            else showMessageTapPopup(m.id, v)
                        }
                        pendingSingleTap = singleAction
                        mainHandler.postDelayed(singleAction, 215L)
                    }
                }
                target.setOnLongClickListener {
                    if (isSwipingReply || System.currentTimeMillis() < suppressLongPressUntilMs || bubbleStack.translationX > dp(2)) {
                        return@setOnLongClickListener false
                    }
                    pendingSingleTap?.let { mainHandler.removeCallbacks(it) }
                    pendingSingleTap = null
                    toggleMessageSelection(m.id)
                    true
                }
            }

            rowWrap.setOnClickListener {
                if (multiSelectActive) toggleMessageSelection(m.id)
            }

            if (isAi) {
                val aiBubble = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F5F7FF"))
                        else intArrayOf(Color.parseColor("#111726"), Color.parseColor("#161E31"))
                    ).apply {
                        cornerRadius = dp(20).toFloat()
                        setStroke(dp(1), Color.parseColor(if (isLight) "#346366F1" else "#426366F1"))
                    }
                    elevation = dp(if (isLight) 4 else 2).toFloat()
                    setPadding(dp(14), dp(12), dp(14), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                wireBubbleTapAndLongPress(aiBubble)
                val aiSongs = NovaAiAssistant.deserializeTracksFromJson(m.aiSongsJson)
                NovaAiAssistant.populateRichReplyIntoFriendBubble(
                    activity = activity,
                    bubble = aiBubble,
                    replyText = m.text,
                    richBlocksJson = m.aiBlocksJson,
                    songs = aiSongs,
                    onPlaySong = { trk -> handleChatSongToggle(trk) },
                    onOpenPlaylist = null,
                    onRegisterPlayIcon = { tid, tTitle, iv -> fcPlayBindings.add(FcPlayBinding(tid, tTitle, iv)) },
                    onSongCardToggle = { trk -> handleChatSongToggle(trk) },
                    lightMode = isLight
                )
                aiBubble.addView(TextView(activity).apply {
                    text = formatChatClockTime(m.tsMs)
                    setTextColor(colTextSub())
                    textSize = 9.6f; gravity = Gravity.END; setPadding(0, dp(6), 0, 0)
                })
                bubbleStack.addView(aiBubble)
            } else if (m.songTitle.isNotBlank()) {
                // WIDER STANDALONE PRO MUSIC CARD (Zero ugly blue outer bubble!)
                val trkObj = NovaTrack(
                    id = m.songId.ifBlank { "chat_${m.id}" },
                    title = m.songTitle,
                    artist = m.songArtist,
                    streamUrl = m.songStreamUrl,
                    artworkUrl = m.songArtUrl.takeIf { it.isNotBlank() },
                    isLocal = false
                )
                val ivPlayBtn = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                    setImageDrawable(FzGlyph("play", if (isLight) Color.WHITE else Color.parseColor("#080A10")))
                }
                fcPlayBindings.add(FcPlayBinding(trkObj.id, trkObj.title, ivPlayBtn))

                val cardShell = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F8FAFD"))
                        else intArrayOf(Color.parseColor("#182033"), Color.parseColor("#111624"))
                    ).apply {
                        cornerRadius = dp(20).toFloat()
                        setStroke(dp(1), if (isLight) Color.parseColor("#180F172A") else Color.parseColor("#24FFFFFF"))
                    }
                    elevation = dp(if (isLight) 4 else 2).toFloat()
                    setPadding(dp(12), dp(12), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(songCardTargetW, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                wireBubbleTapAndLongPress(cardShell) { handleChatSongToggle(trkObj) }
                springTap(cardShell, 0.98f)

                val topMusicRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val ivArt = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)).apply { marginEnd = dp(12) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(13).toFloat()) }
                    }
                    clipToOutline = true
                    setBackgroundColor(if (isLight) Color.parseColor("#E2E8F0") else Color.parseColor("#1E293B"))
                }
                if (m.songArtUrl.startsWith("http")) {
                    Glide.with(activity).load(m.songArtUrl).override(140, 140).centerCrop().into(ivArt)
                } else {
                    ivArt.setBackgroundColor(ACCENT_BLUE)
                    ivArt.setImageDrawable(FzGlyph("headphones", Color.WHITE))
                }

                val sCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(10) }
                }
                sCol.addView(TextView(activity).apply {
                    text = m.songTitle
                    setTextColor(colTextPrimary()); textSize = 14.2f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                sCol.addView(TextView(activity).apply {
                    text = m.songArtist.ifBlank { "NovaMusic Track" }
                    setTextColor(colTextSub()); textSize = 11.4f
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(2), 0, dp(5))
                })
                val tagPill = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(7).toFloat()
                        setColor(if (isLight) Color.parseColor("#DCFCE7") else Color.parseColor("#1E1ED760"))
                    }
                    setPadding(dp(7), dp(2), dp(7), dp(2))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(9), dp(9)).apply { marginEnd = dp(4) }
                        setImageDrawable(FzGlyph("music_note", if (isLight) Color.parseColor("#15803D") else Color.parseColor("#4ADE80")))
                    })
                    addView(TextView(activity).apply {
                        text = "NovaMusic"
                        setTextColor(if (isLight) Color.parseColor("#15803D") else Color.parseColor("#4ADE80"))
                        textSize = 9.4f; setTypeface(null, Typeface.BOLD)
                    })
                }
                sCol.addView(tagPill)

                val btnPlayCircle = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        if (isLight) intArrayOf(Color.parseColor("#10B981"), Color.parseColor("#059669"))
                        else intArrayOf(Color.parseColor("#22C55E"), Color.parseColor("#1ED760"))
                    ).apply { shape = GradientDrawable.OVAL }
                    addView(ivPlayBtn)
                    setOnClickListener {
                        if (multiSelectActive) toggleMessageSelection(m.id)
                        else handleChatSongToggle(trkObj)
                    }
                }
                springTap(btnPlayCircle, 0.86f)
                topMusicRow.addView(ivArt); topMusicRow.addView(sCol); topMusicRow.addView(btnPlayCircle)
                cardShell.addView(topMusicRow)

                if (m.text.isNotBlank()) {
                    cardShell.addView(View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                            topMargin = dp(9); bottomMargin = dp(7)
                        }
                        setBackgroundColor(if (isLight) Color.parseColor("#E2E8F0") else Color.parseColor("#1AFFFFFF"))
                    })
                    cardShell.addView(TextView(activity).apply {
                        text = buildRichChatTextWithCustomEmojis(activity, m.text, dp(25), if (isLight) ACCENT_BLUE else Color.parseColor("#93C5FD"), liftPx = dp(3))
                        setTextColor(colTextPrimary()); textSize = 13.6f
                        setLineSpacing(dp(2).toFloat(), 1.12f)
                    })
                }

                val footRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(2), dp(8), dp(2), 0)
                }
                footRow.addView(TextView(activity).apply {
                    text = if (isMine) "You shared a track" else "${friend.name} shared a track"
                    setTextColor(colTextSub()); textSize = 9.8f
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                footRow.addView(TextView(activity).apply {
                    text = formatChatClockTime(m.tsMs)
                    setTextColor(colTextSub()); textSize = 9.8f
                })
                if (isMine) {
                    val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = false)
                    val ivStat = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginStart = dp(4) }
                        setImageDrawable(FzGlyph(icKind, icCol))
                    }
                    renderedStatusIcons[m.id] = ivStat to false
                    footRow.addView(ivStat)
                }
                cardShell.addView(footRow)
                bubbleStack.addView(cardShell)
            } else if (m.mediaType.isNotBlank()) {
                val progPct = mediaTransferProgress[m.id]
                val errMsg = mediaTransferErrors[m.id]
                val hasLocal = m.mediaLocalPath.isNotBlank() && java.io.File(m.mediaLocalPath).exists()
                val mCardW = (activity.resources.displayMetrics.widthPixels * 0.72f).toInt().coerceIn(dp(236), dp(306))
                val mCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        if (isMine) {
                            if (isLight) intArrayOf(Color.parseColor("#3B82F6"), Color.parseColor("#2563EB"))
                            else intArrayOf(Color.parseColor("#2E4BC8"), Color.parseColor("#1E3A8A"))
                        } else {
                            if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F8FAFD"))
                            else intArrayOf(Color.parseColor("#161E30"), Color.parseColor("#111725"))
                        }
                    ).apply {
                        cornerRadius = dp(20).toFloat()
                        if (!isMine) setStroke(dp(1), if (isLight) Color.parseColor("#160F172A") else Color.parseColor("#22FFFFFF"))
                    }
                    elevation = dp(if (isLight) 3 else 1).toFloat()
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                    layoutParams = LinearLayout.LayoutParams(mCardW, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                wireBubbleTapAndLongPress(mCard) { openChatMediaViewer(activity, friend.uid, m) }
                addQuotedReplyStripIfAny(mCard, onBlueBg = isMine)

                fun attachCircularProgressOverlay(host: FrameLayout) {
                    if (progPct == null) return
                    val ov = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                        setBackgroundColor(Color.parseColor("#66050810"))
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    }
                    val ring = CircularProgressRingView(activity).apply {
                        progress = progPct
                        layoutParams = LinearLayout.LayoutParams(dp(58), dp(58))
                    }
                    val lbl = TextView(activity).apply {
                        text = mediaTransferLabel[m.id]?.takeIf { it.isNotBlank() } ?: formatMediaSizeShort(m.mediaSizeBytes)
                        setTextColor(Color.WHITE); textSize = 10.2f; setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(Color.parseColor("#990B1220")) }
                        setPadding(dp(8), dp(3), dp(8), dp(3))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) }
                    }
                    ov.addView(ring); ov.addView(lbl)
                    renderedProgressRings[m.id] = Triple(ov, ring, lbl)
                    host.addView(ov)
                }

                if (m.mediaType == "ALBUM") {
                    val albArr = try { JSONArray(m.albumItemsJson.ifBlank { "[]" }) } catch (_: Throwable) { JSONArray() }
                    val nAlb = albArr.length()
                    val mosaicHost = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(14).toFloat()) }
                        }
                        clipToOutline = true
                    }
                    val gridCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    }
                    fun makeAlbumCell(idx: Int, cellH: Int, endGap: Int): FrameLayout {
                        val o = albArr.optJSONObject(idx)
                        val lp = o?.optString("localPath", "").orEmpty()
                        val u = o?.optString("url", "").orEmpty()
                        val uriStr = o?.optString("uri", "").orEmpty()
                        val mt = o?.optString("mediaType", "IMAGE").orEmpty()
                        val cell = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(0, cellH, 1f).apply { if (endGap > 0) marginEnd = endGap }
                            setBackgroundColor(Color.parseColor("#111827"))
                            setOnClickListener {
                                if (multiSelectActive) toggleMessageSelection(m.id)
                                else openAlbumGalleryViewer(activity, friend.uid, m, idx)
                            }
                        }
                        val iv = ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                            scaleType = ImageView.ScaleType.CENTER_CROP
                        }
                        val srcA: Any? = when {
                            lp.isNotBlank() && java.io.File(lp).exists() -> java.io.File(lp)
                            u.startsWith("http") -> u
                            uriStr.isNotBlank() -> Uri.parse(uriStr)
                            else -> null
                        }
                        if (srcA != null) try { Glide.with(activity).load(srcA).override(360, 360).centerCrop().into(iv) } catch (_: Throwable) {}
                        cell.addView(iv)
                        if (mt == "VIDEO") {
                            cell.addView(FrameLayout(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER)
                                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#99000000")) }
                                addView(ImageView(activity).apply {
                                    layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                                    setImageDrawable(FzGlyph("play", Color.WHITE))
                                })
                            })
                        }
                        return cell
                    }
                    val gGap = dp(2)
                    when {
                        nAlb == 2 -> {
                            val r1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                            r1.addView(makeAlbumCell(0, dp(164), gGap))
                            r1.addView(makeAlbumCell(1, dp(164), 0))
                            gridCol.addView(r1)
                        }
                        nAlb == 3 -> {
                            val r1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = gGap } }
                            r1.addView(makeAlbumCell(0, dp(144), 0))
                            val r2 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                            r2.addView(makeAlbumCell(1, dp(104), gGap))
                            r2.addView(makeAlbumCell(2, dp(104), 0))
                            gridCol.addView(r1); gridCol.addView(r2)
                        }
                        nAlb == 4 -> {
                            val r1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = gGap } }
                            r1.addView(makeAlbumCell(0, dp(116), gGap)); r1.addView(makeAlbumCell(1, dp(116), 0))
                            val r2 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                            r2.addView(makeAlbumCell(2, dp(116), gGap)); r2.addView(makeAlbumCell(3, dp(116), 0))
                            gridCol.addView(r1); gridCol.addView(r2)
                        }
                        nAlb >= 5 -> {
                            val r1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = gGap } }
                            r1.addView(makeAlbumCell(0, dp(120), gGap)); r1.addView(makeAlbumCell(1, dp(120), 0))
                            val r2 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                            r2.addView(makeAlbumCell(2, dp(88), gGap)); r2.addView(makeAlbumCell(3, dp(88), gGap)); r2.addView(makeAlbumCell(4, dp(88), 0))
                            gridCol.addView(r1); gridCol.addView(r2)
                        }
                    }
                    mosaicHost.addView(gridCol)
                    attachCircularProgressOverlay(mosaicHost)
                    if (!errMsg.isNullOrBlank()) {
                        mosaicHost.addView(TextView(activity).apply {
                            text = "Failed: $errMsg"; setTextColor(Color.WHITE); textSize = 10.6f; gravity = Gravity.CENTER
                            setBackgroundColor(Color.parseColor("#BB991B1B")); setPadding(dp(8), dp(6), dp(8), dp(6))
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
                        })
                    }
                    mCard.addView(mosaicHost)
                } else if (m.mediaType == "IMAGE" || m.mediaType == "VIDEO") {
                    val thumbBox = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(196))
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(14).toFloat()) }
                        }
                        clipToOutline = true
                        setBackgroundColor(Color.parseColor("#111827"))
                    }
                    val ivThumb = ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        scaleType = ImageView.ScaleType.CENTER_CROP
                    }
                    val srcAny: Any? = when {
                        hasLocal -> java.io.File(m.mediaLocalPath)
                        m.mediaUrl.startsWith("http") -> m.mediaUrl
                        else -> null
                    }
                    if (srcAny != null) {
                        try {
                            Glide.with(activity).load(srcAny).override(480, 480).centerCrop().into(ivThumb)
                        } catch (_: Throwable) {}
                    }
                    thumbBox.addView(ivThumb)

                    if (m.mediaType == "VIDEO" && progPct == null) {
                        thumbBox.addView(FrameLayout(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER)
                            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#AA000000")) }
                            addView(ImageView(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                                setImageDrawable(FzGlyph("play", Color.WHITE))
                            })
                        })
                        val sizeTxt = formatMediaSizeShort(m.mediaSizeBytes)
                        if (sizeTxt.isNotBlank()) {
                            thumbBox.addView(TextView(activity).apply {
                                text = "VIDEO • $sizeTxt"
                                setTextColor(Color.WHITE); textSize = 9.6f; setTypeface(null, Typeface.BOLD)
                                background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(Color.parseColor("#AA000000")) }
                                setPadding(dp(7), dp(3), dp(7), dp(3))
                                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                                    topMargin = dp(8); marginStart = dp(8)
                                }
                            })
                        }
                    }
                    attachCircularProgressOverlay(thumbBox)
                    if (!errMsg.isNullOrBlank()) {
                        thumbBox.addView(TextView(activity).apply {
                            text = "Failed: $errMsg"
                            setTextColor(Color.WHITE); textSize = 10.6f; gravity = Gravity.CENTER
                            setBackgroundColor(Color.parseColor("#BB991B1B"))
                            setPadding(dp(8), dp(6), dp(8), dp(6))
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
                        })
                    }
                    mCard.addView(thumbBox)
                } else {
                    val isPdf = m.mediaType == "PDF"
                    val docRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(14).toFloat()
                            setColor(if (isMine) Color.parseColor("#2B0A1633") else colIconPillBg())
                        }
                        setPadding(dp(10), dp(10), dp(10), dp(10))
                    }
                    val docIconCol = if (isPdf) Color.parseColor("#EF4444") else ACCENT_SKY
                    docRow.addView(FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(10) }
                        background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(docIconCol) }
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                            setImageDrawable(FzGlyph("file_doc", Color.WHITE))
                        })
                    })
                    val dCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    dCol.addView(TextView(activity).apply {
                        text = m.mediaFileName.ifBlank { if (isPdf) "Document.pdf" else "Attachment" }
                        setTextColor(if (isMine) Color.WHITE else colTextPrimary())
                        textSize = 13.4f; setTypeface(null, Typeface.BOLD)
                        maxLines = 2; ellipsize = TextUtils.TruncateAt.END
                    })
                    val statusSub = when {
                        progPct != null -> if (isMine) "Uploading $progPct%..." else "Downloading $progPct%..."
                        !errMsg.isNullOrBlank() -> "Failed • $errMsg"
                        isPdf -> "${formatMediaSizeShort(m.mediaSizeBytes).ifBlank { "PDF" }} • Tap to open in PDF Reader"
                        else -> "${formatMediaSizeShort(m.mediaSizeBytes).ifBlank { "File" }} • Tap to open"
                    }
                    dCol.addView(TextView(activity).apply {
                        text = statusSub
                        setTextColor(if (isMine) Color.parseColor("#DBEAFE") else colTextSub())
                        textSize = 10.6f; setPadding(0, dp(2), 0, 0)
                    })
                    docRow.addView(dCol)
                    mCard.addView(docRow)
                }

                if (m.text.isNotBlank()) {
                    mCard.addView(TextView(activity).apply {
                        text = buildRichChatTextWithCustomEmojis(activity, m.text, dp(24), if (isMine) Color.parseColor("#FEF08A") else ACCENT_BLUE, liftPx = dp(2))
                        typeface = activeChatTypeface
                        setTextColor(if (isMine) Color.WHITE else colTextPrimary())
                        textSize = 13.8f; setLineSpacing(dp(2).toFloat(), 1.12f)
                        setPadding(dp(4), dp(7), dp(4), dp(2))
                        applyZeroCutTextLayout(this, mCardW - dp(20))
                    })
                }
                val mFoot = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END or Gravity.CENTER_VERTICAL
                    setPadding(dp(4), dp(5), dp(4), 0)
                }
                mFoot.addView(TextView(activity).apply {
                    text = formatChatClockTime(m.tsMs)
                    setTextColor(if (isMine) colMetaMine() else colMetaPeer()); textSize = 9.6f
                })
                if (isMine) {
                    val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = true)
                    val ivStat = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginStart = dp(4) }
                        setImageDrawable(FzGlyph(icKind, icCol))
                    }
                    renderedStatusIcons[m.id] = ivStat to true
                    mFoot.addView(ivStat)
                }
                mCard.addView(mFoot)
                bubbleStack.addView(mCard)
            } else if (m.roomInviteCode.isNotBlank()) {
                // LIVE ROOM INVITE CARD INSIDE CHAT WITH 1-TAP JOIN BUTTON!
                val rCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F0FDF4"))
                        else intArrayOf(Color.parseColor("#132524"), Color.parseColor("#101724"))
                    ).apply {
                        cornerRadius = dp(20).toFloat()
                        setStroke(dp(1), Color.parseColor(if (isLight) "#5510B981" else "#551ED760"))
                    }
                    elevation = dp(if (isLight) 4 else 2).toFloat()
                    setPadding(dp(13), dp(12), dp(13), dp(11))
                    layoutParams = LinearLayout.LayoutParams(songCardTargetW, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                wireBubbleTapAndLongPress(rCard)
                addQuotedReplyStripIfAny(rCard, onBlueBg = false)

                val topBadge = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(7)
                    }
                }
                topBadge.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(6) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(GREEN) }
                })
                topBadge.addView(TextView(activity).apply {
                    text = "LIVE MUSIC ROOM INVITE"
                    setTextColor(GREEN); textSize = 9.6f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                topBadge.addView(TextView(activity).apply {
                    text = m.roomInviteCode
                    setTextColor(if (isLight) Color.parseColor("#065F46") else Color.parseColor("#A7F3D0"))
                    textSize = 10f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(if (isLight) Color.parseColor("#DCFCE7") else Color.parseColor("#241ED760"))
                    }
                    setPadding(dp(7), dp(2), dp(7), dp(2))
                })
                rCard.addView(topBadge)

                rCard.addView(TextView(activity).apply {
                    text = m.roomInviteName.ifBlank { "Music Room ${m.roomInviteCode}" }
                    setTextColor(colTextPrimary()); textSize = 15.2f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                rCard.addView(TextView(activity).apply {
                    text = if (isMine) "You invited ${friend.name} to listen together" else "${friend.name} invited you to listen in live sync"
                    setTextColor(colTextSub()); textSize = 11.4f
                    setPadding(0, dp(2), 0, dp(10))
                })

                val btnJoinRoomCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor("#10B981"), Color.parseColor("#059669"))
                    ).apply { cornerRadius = dp(14).toFloat() }
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(7) }
                        setImageDrawable(FzGlyph("headphones", Color.WHITE))
                    })
                    addView(TextView(activity).apply {
                        text = "Join Live Room"
                        setTextColor(Color.WHITE); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                    })
                    setOnClickListener {
                        if (multiSelectActive) { toggleMessageSelection(m.id); return@setOnClickListener }
                        val codeToJoin = m.roomInviteCode
                        Toast.makeText(activity, "Joining room $codeToJoin...", Toast.LENGTH_SHORT).show()
                        if (onJoinRoomCode != null) {
                            dlg.dismiss()
                            onJoinRoomCode(codeToJoin)
                        } else {
                            NovaLiveHub.joinRoomByInviteInput(activity, codeToJoin) { ok, msgRes ->
                                Toast.makeText(activity, msgRes, Toast.LENGTH_LONG).show()
                                if (ok) dlg.dismiss()
                            }
                        }
                    }
                }
                springTap(btnJoinRoomCard, 0.94f)
                rCard.addView(btnJoinRoomCard)

                val rFoot = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END or Gravity.CENTER_VERTICAL
                    setPadding(dp(2), dp(7), dp(2), 0)
                }
                rFoot.addView(TextView(activity).apply {
                    text = formatChatClockTime(m.tsMs); setTextColor(colTextSub()); textSize = 9.8f
                })
                if (isMine) {
                    val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = false)
                    val ivStat = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginStart = dp(4) }
                        setImageDrawable(FzGlyph(icKind, icCol))
                    }
                    renderedStatusIcons[m.id] = ivStat to false
                    rFoot.addView(ivStat)
                }
                rCard.addView(rFoot)
                bubbleStack.addView(rCard)
            } else {
                val pureEmojiCount = if (m.replyToPreview.isBlank()) countPureShortEmojiMessage(m.text) else 0
                val isJumboEmoji = pureEmojiCount in 1..3

                if (isJumboEmoji) {
                    val jumboWrap = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = if (isMine) Gravity.END else Gravity.START
                        setPadding(dp(4), dp(2), dp(4), dp(2))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    }
                    wireBubbleTapAndLongPress(jumboWrap)
                    val jumboPx = if (pureEmojiCount == 1) dp(56) else dp(44)
                    jumboWrap.addView(TextView(activity).apply {
                        text = buildRichChatTextWithCustomEmojis(activity, m.text.trim(), jumboPx, ACCENT_BLUE, liftPx = dp(2))
                        setTextColor(colTextPrimary())
                        textSize = if (pureEmojiCount == 1) 44f else 34f
                        includeFontPadding = false
                        setPadding(dp(2), dp(2), dp(2), dp(4))
                    })
                    val metaPill = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(if (isLight) Color.parseColor("#CCFFFFFF") else Color.parseColor("#B8162033"))
                            setStroke(dp(1), if (isLight) Color.parseColor("#140F172A") else Color.parseColor("#1FFFFFFF"))
                        }
                        setPadding(dp(7), dp(2), dp(7), dp(2))
                    }
                    metaPill.addView(TextView(activity).apply {
                        text = formatChatClockTime(m.tsMs)
                        setTextColor(colTextSub()); textSize = 9.6f
                    })
                    if (isMine) {
                        val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = false)
                        val ivStat = ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginStart = dp(4) }
                            setImageDrawable(FzGlyph(icKind, icCol))
                        }
                        renderedStatusIcons[m.id] = ivStat to false
                        metaPill.addView(ivStat)
                    }
                    jumboWrap.addView(metaPill)
                    bubbleStack.addView(jumboWrap)
                } else {
                    val rBig = dp(19).toFloat()
                    val rTail = if (sameSenderAsNext) dp(12).toFloat() else dp(5).toFloat()
                    val radii = if (isMine) {
                        floatArrayOf(rBig, rBig, rBig, rBig, rTail, rTail, rBig, rBig)
                    } else {
                        floatArrayOf(rBig, rBig, rBig, rBig, rBig, rBig, rTail, rTail)
                    }
                    val bubbleBg = if (isMine) {
                        GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            if (isLight) intArrayOf(Color.parseColor("#3B82F6"), Color.parseColor("#2563EB"))
                            else intArrayOf(Color.parseColor("#3B5BDB"), Color.parseColor("#2563EB"))
                        ).apply { cornerRadii = radii }
                    } else {
                        GradientDrawable().apply {
                            cornerRadii = radii
                            setColor(if (isLight) Color.WHITE else Color.parseColor("#151C2A"))
                            setStroke(dp(1), if (isLight) Color.parseColor("#120F172A") else Color.parseColor("#1EFFFFFF"))
                        }
                    }
                    val bubbleTextCol = if (isMine) Color.WHITE else colTextPrimary()
                    val mentionCol = if (isMine) Color.parseColor("#FEF08A") else (if (isLight) ACCENT_BLUE else Color.parseColor("#93C5FD"))

                    val bubble = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = bubbleBg
                        elevation = 0f
                        if (m.replyToPreview.isNotBlank()) minimumWidth = dp(132)
                        setPadding(dp(12), dp(8), dp(11), dp(7))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    }
                    wireBubbleTapAndLongPress(bubble)

                    fun buildMetaChip(): LinearLayout {
                        val metaCol = if (isMine) colMetaMine() else colMetaPeer()
                        val mr = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        }
                        val timeStr = buildString {
                            if (m.editedAtMs > 0L) append("edited ")
                            append(formatChatClockTime(m.tsMs))
                        }
                        mr.addView(TextView(activity).apply {
                            text = timeStr; setTextColor(metaCol); textSize = 9.8f
                        })
                        if (isMine) {
                            val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = true)
                            val ivStat = ImageView(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginStart = dp(4) }
                                setImageDrawable(FzGlyph(icKind, icCol))
                            }
                            renderedStatusIcons[m.id] = ivStat to true
                            mr.addView(ivStat)
                        }
                        return mr
                    }

                    addQuotedReplyStripIfAny(bubble, onBlueBg = isMine)
                    val hasRichBlocksNow = hasRichBlockSyntaxFast(m.text)
                    val hasUrlInBody = m.text.contains("http", ignoreCase = true) || m.text.contains("www.", ignoreCase = true)
                    val isShortSingleLine = !hasRichBlocksNow && m.replyToPreview.isBlank() && !hasUrlInBody && m.text.isNotBlank() && m.text.length <= 16 && !m.text.contains('\n')

                    if (isShortSingleLine) {
                        val formattedBody = buildRichChatTextWithCustomEmojis(activity, m.text, dp(26), mentionCol, liftPx = dp(3), searchHighlightQuery = activeSearchQueryText, onDarkBg = isMine || !isLight)
                        val inlineRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.BOTTOM
                        }
                        val shortTv = TextView(activity).apply {
                            text = formattedBody
                            typeface = activeChatTypeface
                            setTextColor(bubbleTextCol); textSize = 14.8f
                            highlightColor = if (isMine) Color.parseColor("#88FDE047") else Color.parseColor("#553B82F6")
                            applyZeroCutTextLayout(this, (bubbleTextMaxW - dp(64)).coerceAtLeast(dp(120)))
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                marginEnd = dp(8)
                            }
                        }
                        renderedSelectableTvs[m.id] = shortTv to m
                        renderedMessageTextViews.getOrPut(m.id) { ArrayList() }.add(shortTv)
                        inlineRow.addView(shortTv)
                        inlineRow.addView(buildMetaChip().apply { setPadding(0, 0, 0, dp(1)) })
                        bubble.addView(inlineRow)
                    } else if (hasRichBlocksNow) {
                        // AI-GRADE FRIEND CHAT RICH RENDERER: Full-width rich bubble (ZERO narrow squishing!) + Code + Math + Tables
                        val richMaxW = (activity.resources.displayMetrics.widthPixels * 0.80f).toInt().coerceIn(dp(260), dp(340))
                        bubble.layoutParams = LinearLayout.LayoutParams(richMaxW, ViewGroup.LayoutParams.WRAP_CONTENT)
                        val innerRichW = (richMaxW - dp(24)).coerceAtLeast(dp(220))
                        val srcLines = m.text.split("\n")
                        val textAcc = StringBuilder()

                        fun flushTextAcc() {
                            val t = textAcc.toString().trim()
                            textAcc.setLength(0)
                            if (t.isBlank()) return
                            val tvPart = TextView(activity).apply {
                                text = buildRichChatTextWithCustomEmojis(activity, t, dp(25), mentionCol, liftPx = dp(3), searchHighlightQuery = activeSearchQueryText, onDarkBg = isMine || !isLight)
                                typeface = activeChatTypeface
                                setTextColor(bubbleTextCol)
                                textSize = 14.4f
                                setLineSpacing(dp(3).toFloat(), 1.14f)
                                if (t.contains("](")) {
                                    movementMethod = android.text.method.LinkMovementMethod.getInstance()
                                    linksClickable = true
                                }
                                applyZeroCutTextLayout(this, innerRichW)
                                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                    bottomMargin = dp(5)
                                }
                            }
                            tvPart.highlightColor = if (isMine) Color.parseColor("#88FDE047") else Color.parseColor("#553B82F6")
                            if (!renderedSelectableTvs.containsKey(m.id)) renderedSelectableTvs[m.id] = tvPart to m
                            renderedMessageTextViews.getOrPut(m.id) { ArrayList() }.add(tvPart)
                            bubble.addView(tvPart)
                        }

                        var li = 0
                        while (li < srcLines.size) {
                            val lineRaw = srcLines[li]
                            val tr = lineRaw.trim()

                            // A) Fenced Code Block: ```lang ... ```
                            if (tr.startsWith("```")) {
                                flushTextAcc()
                                val langTag = tr.removePrefix("```").trim().ifBlank { "CODE" }.uppercase(Locale.ENGLISH)
                                val codeSb = StringBuilder()
                                li++
                                while (li < srcLines.size && !srcLines[li].trim().startsWith("```")) {
                                    if (codeSb.isNotEmpty()) codeSb.append("\n")
                                    codeSb.append(srcLines[li])
                                    li++
                                }
                                if (li < srcLines.size) li++
                                val codeBody = codeSb.toString().trimEnd()
                                if (codeBody.isNotBlank()) {
                                    val codeCard = LinearLayout(activity).apply {
                                        orientation = LinearLayout.VERTICAL
                                        background = GradientDrawable().apply {
                                            cornerRadius = dp(13).toFloat()
                                            setColor(Color.parseColor("#0B101D"))
                                            setStroke(dp(1), Color.parseColor(if (isMine) "#5593C5FD" else "#3338BDF8"))
                                        }
                                        setPadding(dp(10), dp(8), dp(10), dp(10))
                                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                            topMargin = dp(4); bottomMargin = dp(6)
                                        }
                                    }
                                    val cHead = LinearLayout(activity).apply {
                                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
                                    }
                                    cHead.addView(TextView(activity).apply {
                                        text = langTag; setTextColor(Color.parseColor("#7DD3FC")); textSize = 9.6f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                                        background = GradientDrawable().apply { cornerRadius = dp(7).toFloat(); setColor(Color.parseColor("#2438BDF8")) }
                                        setPadding(dp(7), dp(2), dp(7), dp(2))
                                    })
                                    cHead.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                                    val btnCopyCode = TextView(activity).apply {
                                        text = "Copy"; setTextColor(Color.parseColor("#E2E8F0")); textSize = 10f; setTypeface(null, Typeface.BOLD)
                                        background = GradientDrawable().apply { cornerRadius = dp(7).toFloat(); setColor(Color.parseColor("#22FFFFFF")) }
                                        setPadding(dp(8), dp(3), dp(8), dp(3))
                                        setOnClickListener {
                                            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Code", codeBody))
                                            Toast.makeText(activity, "Code copied!", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    cHead.addView(btnCopyCode)
                                    codeCard.addView(cHead)
                                    codeCard.addView(HorizontalScrollView(activity).apply {
                                        isHorizontalScrollBarEnabled = false
                                        addView(TextView(activity).apply {
                                            text = codeBody
                                            setTextColor(Color.parseColor("#BAE6FD"))
                                            textSize = 11.8f
                                            typeface = Typeface.MONOSPACE
                                            setLineSpacing(dp(2).toFloat(), 1.15f)
                                        })
                                    })
                                    bubble.addView(codeCard)
                                }
                                continue
                            }

                            // B) Display Math / Chemistry Equation Block: $$...$$ or \[...\]
                            if (tr.startsWith("$$") || tr.startsWith("\\[")) {
                                flushTextAcc()
                                val isBr = tr.startsWith("\\[")
                                val endTok = if (isBr) "\\]" else "$$"
                                val openTok = if (isBr) "\\[" else "$$"
                                val eqSb = StringBuilder()
                                val afterOpen = tr.removePrefix(openTok)
                                if (afterOpen.contains(endTok)) {
                                    eqSb.append(afterOpen.substringBefore(endTok).trim())
                                    li++
                                } else {
                                    if (afterOpen.isNotBlank()) eqSb.append(afterOpen.trim())
                                    li++
                                    while (li < srcLines.size && !srcLines[li].contains(endTok)) {
                                        if (eqSb.isNotEmpty()) eqSb.append(" ")
                                        eqSb.append(srcLines[li].trim())
                                        li++
                                    }
                                    if (li < srcLines.size) {
                                        val tail = srcLines[li].substringBefore(endTok).trim()
                                        if (tail.isNotBlank()) {
                                            if (eqSb.isNotEmpty()) eqSb.append(" ")
                                            eqSb.append(tail)
                                        }
                                        li++
                                    }
                                }
                                val renderedEq = NovaAiAssistant.convertLatexSymbolsToUnicode(eqSb.toString().trim())
                                    .replace("$$", "").replace("$", "").trim()
                                if (renderedEq.isNotBlank()) {
                                    val eqCard = HorizontalScrollView(activity).apply {
                                        isHorizontalScrollBarEnabled = false
                                        background = GradientDrawable().apply {
                                            cornerRadius = dp(12).toFloat()
                                            setColor(if (isMine) Color.parseColor("#330B1430") else if (isLight) Color.parseColor("#EEF6FF") else Color.parseColor("#182236"))
                                            setStroke(dp(1), if (isMine) Color.parseColor("#55BAE6FD") else Color.parseColor("#4438BDF8"))
                                        }
                                        setPadding(dp(11), dp(8), dp(11), dp(8))
                                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                            topMargin = dp(3); bottomMargin = dp(6)
                                        }
                                        addView(TextView(activity).apply {
                                            text = renderedEq
                                            setTextColor(if (isMine) Color.parseColor("#FEF08A") else if (isLight) Color.parseColor("#0369A1") else Color.parseColor("#BAE6FD"))
                                            textSize = 13.4f
                                            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                                        })
                                    }
                                    bubble.addView(eqCard)
                                }
                                continue
                            }

                            // C) Markdown Pipe Table: | Col1 | Col2 |
                            if (tr.startsWith("|") && tr.endsWith("|") && li + 1 < srcLines.size && srcLines[li + 1].trim().let { it.startsWith("|") && it.contains("---") }) {
                                flushTextAcc()
                                val headers = tr.trim('|').split("|").map { it.trim() }
                                val rowsList = ArrayList<List<String>>()
                                li += 2
                                while (li < srcLines.size) {
                                    val rt = srcLines[li].trim()
                                    if (!rt.startsWith("|") || !rt.endsWith("|")) break
                                    rowsList.add(rt.trim('|').split("|").map { it.trim() })
                                    li++
                                }
                                if (headers.isNotEmpty() && rowsList.isNotEmpty()) {
                                    val cCnt = headers.size
                                    val colW = IntArray(cCnt) { c ->
                                        var ml = headers[c].length
                                        for (rr in rowsList) {
                                            val cl = NovaAiAssistant.convertLatexSymbolsToUnicode(rr.getOrNull(c).orEmpty()).length
                                            if (cl > ml) ml = cl
                                        }
                                        dp((ml * 7 + 22).coerceIn(76, 196))
                                    }
                                    val tWrap = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                                    val hR = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(2), 0, dp(5)) }
                                    for (c in 0 until cCnt) {
                                        hR.addView(TextView(activity).apply {
                                            text = headers[c]
                                            setTextColor(if (isMine) Color.parseColor("#FEF08A") else colTextSub())
                                            textSize = 11f; setTypeface(null, Typeface.BOLD)
                                            setPadding(dp(4), 0, dp(4), 0)
                                            layoutParams = LinearLayout.LayoutParams(colW[c], ViewGroup.LayoutParams.WRAP_CONTENT)
                                        })
                                    }
                                    tWrap.addView(hR)
                                    for (rr in rowsList) {
                                        tWrap.addView(View(activity).apply {
                                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                                            setBackgroundColor(if (isMine) Color.parseColor("#33FFFFFF") else Color.parseColor("#2294A3B8"))
                                        })
                                        val rV = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(5), 0, dp(5)) }
                                        for (c in 0 until cCnt) {
                                            rV.addView(TextView(activity).apply {
                                                text = buildRichChatTextWithCustomEmojis(activity, rr.getOrNull(c).orEmpty(), dp(18), mentionCol, onDarkBg = isMine || !isLight)
                                                setTextColor(bubbleTextCol); textSize = 12f
                                                setLineSpacing(dp(3).toFloat(), 1.18f)
                                                setPadding(dp(4), dp(3), dp(4), dp(3))
                                                layoutParams = LinearLayout.LayoutParams(colW[c], ViewGroup.LayoutParams.WRAP_CONTENT)
                                            })
                                        }
                                        tWrap.addView(rV)
                                    }
                                    val tCard = HorizontalScrollView(activity).apply {
                                        isHorizontalScrollBarEnabled = false
                                        background = GradientDrawable().apply {
                                            cornerRadius = dp(12).toFloat()
                                            setColor(if (isMine) Color.parseColor("#2B0A1633") else if (isLight) Color.parseColor("#F8FAFC") else Color.parseColor("#111726"))
                                            setStroke(dp(1), if (isMine) Color.parseColor("#44FFFFFF") else Color.parseColor("#24FFFFFF"))
                                        }
                                        setPadding(dp(8), dp(7), dp(8), dp(7))
                                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                            topMargin = dp(3); bottomMargin = dp(6)
                                        }
                                        addView(tWrap)
                                    }
                                    bubble.addView(tCard)
                                }
                                continue
                            }

                            if (textAcc.isNotEmpty()) textAcc.append("\n")
                            textAcc.append(lineRaw)
                            li++
                        }
                        flushTextAcc()

                        bubble.addView(buildMetaChip().apply {
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                gravity = Gravity.END; topMargin = dp(3)
                            }
                        })
                    } else {
                        val formattedBody = buildRichChatTextWithCustomEmojis(activity, m.text, dp(26), mentionCol, liftPx = dp(3), searchHighlightQuery = activeSearchQueryText, onDarkBg = isMine || !isLight)
                        if (m.text.isNotBlank()) {
                            val bodyTv = TextView(activity).apply {
                                text = formattedBody
                                typeface = activeChatTypeface
                                setTextColor(bubbleTextCol)
                                textSize = 14.8f
                                setLineSpacing(dp(3).toFloat(), 1.16f)
                                if (m.text.contains("](")) {
                                    movementMethod = android.text.method.LinkMovementMethod.getInstance()
                                    linksClickable = true
                                }
                                applyZeroCutTextLayout(this, bubbleTextMaxW)
                            }
                            // Measure longest line so custom fonts / multi-line spans NEVER squish down to timestamp width (45dp)!
                            if (m.text.length > 22 || m.text.contains('\n')) {
                                val plainStr = formattedBody.toString()
                                var maxLinePx = 0f
                                for (ln in plainStr.split('\n')) {
                                    val w = bodyTv.paint.measureText(ln)
                                    if (w > maxLinePx) maxLinePx = w
                                    if (maxLinePx >= bubbleTextMaxW) break
                                }
                                val targetTvW = (maxLinePx + dp(14)).toInt().coerceIn(dp(72), bubbleTextMaxW)
                                bodyTv.layoutParams = LinearLayout.LayoutParams(targetTvW, ViewGroup.LayoutParams.WRAP_CONTENT)
                            }
                            bodyTv.highlightColor = if (isMine) Color.parseColor("#88FDE047") else Color.parseColor("#553B82F6")
                            renderedSelectableTvs[m.id] = bodyTv to m
                            renderedMessageTextViews.getOrPut(m.id) { ArrayList() }.add(bodyTv)
                            bubble.addView(bodyTv)
                        }
                        bubble.addView(buildMetaChip().apply {
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                gravity = Gravity.END; topMargin = dp(3)
                            }
                        })
                    }
                    bubbleStack.addView(bubble)
                }
            }

            // Attached VIP-Only Reaction Pill Row (overlaps bottom corner cleanly!)
            val reactBar = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = if (isMine) Gravity.END else Gravity.START
                visibility = View.GONE
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(3)
                }
            }
            renderedReactionBars[m.id] = reactBar
            bindReactionStrip(reactBar, m, animatePop = false)
            bubbleStack.addView(reactBar)

            rowWrap.addView(bubbleStack)
            return rowWrap
        }

        fun contentSig(m: DirectChatMessage): String {
            val uploading = mediaTransferProgress.containsKey(m.id)
            val err = mediaTransferErrors[m.id].orEmpty()
            return "${m.text}|${m.editedAtMs}|${m.songId}|${m.songTitle}|${m.isAiReply}|${m.aiBlocksJson.length}|${m.replyToId}|${m.replyIsQuote}|${m.roomInviteCode}|${m.mediaType}|${m.mediaLocalPath}|${m.albumItemsJson.length}|$uploading|$err|$activeChatFontKey|$activeSearchQueryText"
        }

        val smoothMsgCurve = PathInterpolator(0.20f, 0.95f, 0.25f, 1f)
        fun animateMessageEntrance(rowView: View, isAiMsg: Boolean) {
            rowView.alpha = 1f
            rowView.translationY = dp(if (isAiMsg) 12 else 9).toFloat()
            rowView.animate()
                .translationY(0f)
                .setDuration(if (isAiMsg) 170L else 135L)
                .setInterpolator(smoothMsgCurve)
                .start()
        }

        renderChatMessages = { scrollBottom ->
            if (dlg.isShowing && !activity.isFinishing && !activity.isDestroyed) {
                refreshFriendHeaderStatus()
                val allMsgs = getLocalMessagesWith(activity, fKey)
                val needFullRebuild = lastRenderedIsLight != isLight || !hasCompletedInitialRender
                val allIdSet = allMsgs.map { it.id }.toHashSet()
                // Anchor strictly to the first already-rendered message so older unrendered messages NEVER dump at the bottom on send!
                val visibleMsgs = if (needFullRebuild || renderedRowWraps.isEmpty()) {
                    if (allMsgs.size > visibleMsgLimit) allMsgs.takeLast(visibleMsgLimit) else allMsgs
                } else {
                    val anchorIdx = allMsgs.indexOfFirst { it.id in renderedRowWraps }
                    if (anchorIdx >= 0) {
                        val slice = allMsgs.subList(anchorIdx, allMsgs.size)
                        if (slice.size > visibleMsgLimit) visibleMsgLimit = slice.size
                        slice
                    } else {
                        if (allMsgs.size > visibleMsgLimit) allMsgs.takeLast(visibleMsgLimit) else allMsgs
                    }
                }

                if (visibleMsgs.isEmpty()) {
                    fcPlayBindings.clear()
                    renderedRowWraps.clear()
                    renderedContentSigs.clear()
                    renderedStatusIcons.clear()
                    renderedReactionBars.clear()
                    renderedSelectableTvs.clear()
                    renderedMessageTextViews.clear()
                    lastRenderedMsgIds.clear()
                    lastRenderedDayBucket = -1
                    msgCol.removeAllViews()
                    emptyPlaceholderView = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                        background = GradientDrawable().apply {
                            cornerRadius = dp(20).toFloat()
                            setColor(if (isLight) Color.parseColor("#E6FFFFFF") else Color.parseColor("#C8131A29"))
                            setStroke(dp(1), colHeaderStroke())
                        }
                        setPadding(dp(20), dp(18), dp(20), dp(18))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(48)
                        }
                        addView(TextView(activity).apply {
                            text = "Say hi to ${friend.name}"
                            setTextColor(colTextPrimary()); textSize = 14.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                        })
                        addView(TextView(activity).apply {
                            text = "Private instant chat • Share songs or tag @NovaAI"
                            setTextColor(colTextSub()); textSize = 11.6f; gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0)
                        })
                    }
                    msgCol.addView(emptyPlaceholderView)
                    lastRenderedIsLight = isLight
                    hasCompletedInitialRender = true
                } else if (needFullRebuild) {
                    fcPlayBindings.clear()
                    renderedRowWraps.clear()
                    renderedContentSigs.clear()
                    renderedStatusIcons.clear()
                    renderedReactionBars.clear()
                    renderedSelectableTvs.clear()
                    renderedMessageTextViews.clear()
                    lastRenderedMsgIds.clear()
                    lastRenderedDayBucket = -1
                    emptyPlaceholderView = null
                    msgCol.removeAllViews()

                    loadMorePillView = null

                    var lastDayBucket = -1
                    for (idx in visibleMsgs.indices) {
                        val m = visibleMsgs[idx]
                        val nextM = visibleMsgs.getOrNull(idx + 1)
                        val dayB = chatDayBucket(m.tsMs)
                        if (dayB != lastDayBucket) {
                            lastDayBucket = dayB
                            msgCol.addView(TextView(activity).apply {
                                text = formatChatDayDivider(m.tsMs)
                                setTextColor(colDatePillFg()); textSize = 10.6f; setTypeface(null, Typeface.BOLD)
                                background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(colDatePillBg()) }
                                setPadding(dp(11), dp(4), dp(11), dp(4))
                                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                    gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(8); bottomMargin = dp(10)
                                }
                            })
                        }
                        val isAi = m.isAiReply || m.senderUid == "__nova_ai__"
                        val sameSenderAsNext = nextM != null &&
                            !(nextM.isAiReply || nextM.senderUid == "__nova_ai__") &&
                            !isAi &&
                            nextM.senderUid == m.senderUid &&
                            chatDayBucket(nextM.tsMs) == dayB &&
                            (nextM.tsMs - m.tsMs) < 3L * 60_000L

                        val row = buildSingleMessageRowView(m, sameSenderAsNext)
                        renderedRowWraps[m.id] = row
                        renderedContentSigs[m.id] = contentSig(m)
                        seenRenderedIds.add(m.id)
                        lastRenderedMsgIds.add(m.id)
                        msgCol.addView(row)
                    }
                    lastRenderedDayBucket = lastDayBucket
                    lastRenderedIsLight = isLight
                    hasCompletedInitialRender = true
                    syncFriendChatPlayIcons()
                    if (scrollBottom) scrollChatToBottom(false)
                } else {
                    // TRUE O(1) INCREMENTAL DIFF — ZERO FULL REBUILD ON SEND / ACK / REACT / EDIT / DELETE!
                    emptyPlaceholderView?.let {
                        msgCol.removeView(it)
                        emptyPlaceholderView = null
                    }
                    val visibleIdSet = visibleMsgs.map { it.id }.toHashSet()

                    // 1. Remove ONLY genuinely deleted messages (never window shifts!) with UPPER messages gliding DOWN!
                    val removedIds = lastRenderedMsgIds.filter { it !in allIdSet }
                    val hadDeletes = removedIds.isNotEmpty()
                    for (rid in removedIds) {
                        val rowToKill = renderedRowWraps.remove(rid)
                        renderedContentSigs.remove(rid)
                        renderedStatusIcons.remove(rid)
                        renderedReactionBars.remove(rid)
                        renderedProgressRings.remove(rid)
                        renderedSelectableTvs.remove(rid)
                        renderedMessageTextViews.remove(rid)
                        selectedMsgIds.remove(rid)
                        if (rowToKill != null) {
                            val rLoc = IntArray(2); val cLoc = IntArray(2)
                            rootFrame.getLocationOnScreen(rLoc); rowToKill.getLocationOnScreen(cLoc)
                            val relX = (cLoc[0] - rLoc[0]).toFloat()
                            val relY = (cLoc[1] - rLoc[1]).toFloat()
                            val rw = rowToKill.width.toFloat().coerceAtLeast(dp(120).toFloat())
                            val rh = rowToKill.height.toFloat().coerceAtLeast(dp(36).toFloat())
                            if (relY in -rh..(rootFrame.height.toFloat() + rh)) {
                                val dust = DustDisintegrateView(activity, relX, relY, rw, rh, ACCENT_SKY).apply {
                                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                                }
                                rootFrame.addView(dust)
                                dust.startAndCleanup(rootFrame)
                            }
                            val killH = (rowToKill.height + dp(6)).toFloat()
                            val killIdx = msgCol.indexOfChild(rowToKill)
                            val siblingsAbove = ArrayList<View>()
                            if (killIdx > 0) {
                                val startIdx = (killIdx - 12).coerceAtLeast(0)
                                for (si in startIdx until killIdx) {
                                    siblingsAbove.add(msgCol.getChildAt(si))
                                }
                            }
                            rowToKill.animate().cancel()
                            rowToKill.animate()
                                .alpha(0f)
                                .scaleX(0.94f)
                                .scaleY(0.94f)
                                .setDuration(140L)
                                .setInterpolator(DecelerateInterpolator())
                                .withEndAction {
                                    val prevSy = msgScroll.scrollY
                                    try { msgCol.removeView(rowToKill) } catch (_: Throwable) {}
                                    // Keep lower messages anchored in place while upper messages glide smoothly DOWN!
                                    val targetSy = (prevSy - killH.toInt()).coerceAtLeast(0)
                                    if (prevSy > 0) msgScroll.scrollTo(0, targetSy)
                                    for (sib in siblingsAbove) {
                                        sib.translationY = -killH
                                        sib.animate()
                                            .translationY(0f)
                                            .setDuration(190L)
                                            .setInterpolator(PathInterpolator(0.20f, 0.95f, 0.25f, 1f))
                                            .start()
                                    }
                                }
                                .start()
                        }
                    }
                    if (hadDeletes && multiSelectActive) syncMultiSelectBarUi()

                    val firstRenderedTs = lastRenderedMsgIds.firstOrNull()?.let { fid ->
                        visibleMsgs.firstOrNull { it.id == fid }?.tsMs
                    } ?: Long.MAX_VALUE
                    var appendedAny = false
                    var lastExistingDay = lastRenderedMsgIds.lastOrNull()?.let { lid ->
                        visibleMsgs.firstOrNull { it.id == lid }?.let { chatDayBucket(it.tsMs) }
                    } ?: -1

                    for (idx in visibleMsgs.indices) {
                        val m = visibleMsgs[idx]
                        val nextM = visibleMsgs.getOrNull(idx + 1)
                        val isAi = m.isAiReply || m.senderUid == "__nova_ai__"
                        val existingRow = renderedRowWraps[m.id]

                        if (existingRow == null) {
                            // If a deletion caused an older message to enter visibleMsgs at top, prepend it silently without bottom-scroll!
                            if (hadDeletes && m.tsMs < firstRenderedTs) {
                                val olderRow = buildSingleMessageRowView(m, sameSenderAsNext = false)
                                renderedRowWraps[m.id] = olderRow
                                renderedContentSigs[m.id] = contentSig(m)
                                seenRenderedIds.add(m.id)
                                msgCol.addView(olderRow, 0)
                                continue
                            }
                            // Brand new message -> append ONLY this 1 row + smooth 144Hz animation!
                            val dayB = chatDayBucket(m.tsMs)
                            if (dayB != lastExistingDay) {
                                lastExistingDay = dayB
                                msgCol.addView(TextView(activity).apply {
                                    text = formatChatDayDivider(m.tsMs)
                                    setTextColor(colDatePillFg()); textSize = 10.6f; setTypeface(null, Typeface.BOLD)
                                    background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(colDatePillBg()) }
                                    setPadding(dp(11), dp(4), dp(11), dp(4))
                                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                        gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(8); bottomMargin = dp(10)
                                    }
                                })
                            }
                            val newRow = buildSingleMessageRowView(m, sameSenderAsNext = false)
                            renderedRowWraps[m.id] = newRow
                            renderedContentSigs[m.id] = contentSig(m)
                            msgCol.addView(newRow)
                            if (seenRenderedIds.add(m.id)) {
                                animateMessageEntrance(newRow, isAi)
                            }
                            appendedAny = true
                        } else {
                            // Existing message: check if content edited (replace ONLY 1 row) vs status/reaction update (O(1) in-place!)
                            val newSig = contentSig(m)
                            if (renderedContentSigs[m.id] != newSig) {
                                val posInCol = msgCol.indexOfChild(existingRow)
                                if (posInCol >= 0) {
                                    val sameNext = nextM != null && nextM.senderUid == m.senderUid && (nextM.tsMs - m.tsMs) < 3L * 60_000L
                                    val updatedRow = buildSingleMessageRowView(m, sameNext)
                                    msgCol.removeViewAt(posInCol)
                                    msgCol.addView(updatedRow, posInCol)
                                    renderedRowWraps[m.id] = updatedRow
                                    renderedContentSigs[m.id] = newSig
                                    updateSelectionVisualForId(m.id)
                                    if (m.editedAtMs > 0L) {
                                        updatedRow.scaleX = 0.96f; updatedRow.scaleY = 0.96f
                                        updatedRow.animate().scaleX(1f).scaleY(1f).setDuration(170L).setInterpolator(OvershootInterpolator(1.4f)).start()
                                    }
                                }
                            } else {
                                // O(1) Status Icon Update (Sent / Delivered / Read)
                                renderedStatusIcons[m.id]?.let { (ivStat, onBlue) ->
                                    val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = onBlue)
                                    val sTag = "${icKind}_$icCol"
                                    if (ivStat.tag != sTag) {
                                        ivStat.tag = sTag
                                        ivStat.setImageDrawable(FzGlyph(icKind, icCol))
                                    }
                                }
                                // O(1) Reaction Pill Update
                                renderedReactionBars[m.id]?.let { rBar ->
                                    if (rBar.tag != m.reactionsJson) {
                                        val hadPrev = rBar.tag != null
                                        rBar.tag = m.reactionsJson
                                        bindReactionStrip(rBar, m, animatePop = hadPrev)
                                    }
                                }
                            }
                        }
                    }

                    if (lastExistingDay != -1) lastRenderedDayBucket = lastExistingDay
                    lastRenderedMsgIds = ArrayList(visibleMsgs.map { it.id })
                    if (appendedAny && !hadDeletes) {
                        syncFriendChatPlayIcons()
                        if (scrollBottom) glideToBottomGpuFast(null)
                    }
                }
            }
        }

        // BRAND-NEW TRUE O(1) DIRECT SEND APPENDER — 0 full scans, 0 HashSets, 0 header redraws, 100% 144Hz GPU glide!
        fun appendSentRowDirectO1(sentMsg: DirectChatMessage) {
            if (!dlg.isShowing || activity.isFinishing || activity.isDestroyed) return
            if (!hasCompletedInitialRender) {
                renderChatMessages(true)
                return
            }
            emptyPlaceholderView?.let {
                msgCol.removeView(it)
                emptyPlaceholderView = null
            }
            val dayB = chatDayBucket(sentMsg.tsMs)
            if (dayB != lastRenderedDayBucket) {
                lastRenderedDayBucket = dayB
                msgCol.addView(TextView(activity).apply {
                    text = formatChatDayDivider(sentMsg.tsMs)
                    setTextColor(colDatePillFg()); textSize = 10.6f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(colDatePillBg()) }
                    setPadding(dp(11), dp(4), dp(11), dp(4))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(8); bottomMargin = dp(10)
                    }
                })
            }
            val newRow = buildSingleMessageRowView(sentMsg, sameSenderAsNext = false)
            renderedRowWraps[sentMsg.id] = newRow
            renderedContentSigs[sentMsg.id] = contentSig(sentMsg)
            seenRenderedIds.add(sentMsg.id)
            lastRenderedMsgIds.add(sentMsg.id)
            visibleMsgLimit = maxOf(visibleMsgLimit, lastRenderedMsgIds.size)
            msgCol.addView(newRow)
            glideToBottomGpuFast(newRow)
        }

        // ZERO-JUMP TRUE PREPEND AUTO-LOAD WHEN USER SCROLLS TO TOP (0% full rebuild, 0% visual jump!)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            msgScroll.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                if (!dlg.isShowing || isLoadingEarlierMsgs || !hasCompletedInitialRender) return@setOnScrollChangeListener
                if (scrollY <= dp(40) && scrollY < oldScrollY) {
                    val allNow = getLocalMessagesWith(activity, fKey)
                    if (allNow.size > visibleMsgLimit) {
                        isLoadingEarlierMsgs = true
                        loadingMsgsDotStep = 0
                        mainHandler.removeCallbacks(headerLoadingDotsRunnable)
                        mainHandler.post(headerLoadingDotsRunnable)
                        mainHandler.postDelayed({
                            if (!dlg.isShowing) return@postDelayed
                            val oldStart = (allNow.size - visibleMsgLimit).coerceAtLeast(0)
                            val newLimit = (visibleMsgLimit + 28).coerceAtMost(allNow.size)
                            val newStart = (allNow.size - newLimit).coerceAtLeast(0)
                            val prependBatch = if (newStart < oldStart) allNow.subList(newStart, oldStart) else emptyList()
                            visibleMsgLimit = newLimit
                            if (prependBatch.isEmpty()) {
                                isLoadingEarlierMsgs = false
                                mainHandler.removeCallbacks(headerLoadingDotsRunnable)
                                refreshFriendHeaderStatus()
                                return@postDelayed
                            }
                            val prevColH = msgCol.height
                            val prevScrollY = msgScroll.scrollY
                            var insertAt = 0
                            var lastB = -1
                            val prependedIds = ArrayList<String>(prependBatch.size)
                            for (idx in prependBatch.indices) {
                                val m = prependBatch[idx]
                                val nextM = prependBatch.getOrNull(idx + 1)
                                val dayB = chatDayBucket(m.tsMs)
                                if (dayB != lastB) {
                                    lastB = dayB
                                    msgCol.addView(TextView(activity).apply {
                                        text = formatChatDayDivider(m.tsMs)
                                        setTextColor(colDatePillFg()); textSize = 10.6f; setTypeface(null, Typeface.BOLD)
                                        background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(colDatePillBg()) }
                                        setPadding(dp(11), dp(4), dp(11), dp(4))
                                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                            gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(8); bottomMargin = dp(10)
                                        }
                                    }, insertAt++)
                                }
                                val isAi = m.isAiReply || m.senderUid == "__nova_ai__"
                                val sameNext = nextM != null && !isAi && nextM.senderUid == m.senderUid && (nextM.tsMs - m.tsMs) < 3L * 60_000L
                                val row = buildSingleMessageRowView(m, sameNext)
                                renderedRowWraps[m.id] = row
                                renderedContentSigs[m.id] = contentSig(m)
                                seenRenderedIds.add(m.id)
                                prependedIds.add(m.id)
                                msgCol.addView(row, insertAt++)
                            }
                            lastRenderedMsgIds = ArrayList(prependedIds + lastRenderedMsgIds)
                            msgCol.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                                override fun onPreDraw(): Boolean {
                                    msgCol.viewTreeObserver.removeOnPreDrawListener(this)
                                    val deltaH = (msgCol.height - prevColH).coerceAtLeast(0)
                                    msgScroll.scrollTo(0, (prevScrollY + deltaH).coerceAtLeast(0))
                                    isLoadingEarlierMsgs = false
                                    mainHandler.removeCallbacks(headerLoadingDotsRunnable)
                                    refreshFriendHeaderStatus()
                                    return false
                                }
                            })
                        }, 140L)
                    }
                }
            }
        }

        // SYNCED BOTH-SIDES CHAT FONT PICKER SHEET (assets/fonts/ + Built-ins)
        openChatFontPickerSheet = {
            val fonts = loadAvailableChatFonts(activity)
            val fDlg = Dialog(activity)
            fDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val sheet = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
                    else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
                ).apply {
                    val r = dp(24).toFloat()
                    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                    setStroke(dp(1), colHeaderStroke())
                }
                setPadding(dp(16), dp(12), dp(16), dp(20))
            }
            sheet.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
                background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#8B5CF6")) }
            })
            sheet.addView(TextView(activity).apply {
                text = "Chat Font (Syncs Both Sides)"
                setTextColor(colTextPrimary()); textSize = 16f; setTypeface(null, Typeface.BOLD)
            })
            sheet.addView(TextView(activity).apply {
                text = "Changing font here updates the chat font for both you and ${friend.name}."
                setTextColor(colTextSub()); textSize = 11.4f; setPadding(0, dp(3), 0, dp(12))
            })
            val sc = ScrollView(activity).apply {
                isVerticalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(300))
            }
            val listCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            for ((fk, fName, tf) in fonts) {
                val isSel = fk == activeChatFontKey
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(15).toFloat()
                        setColor(if (isSel) Color.argb(30, 59, 130, 246) else colIconPillBg())
                        setStroke(dp(1), if (isSel) ACCENT_SKY else colHeaderStroke())
                    }
                    setPadding(dp(13), dp(11), dp(13), dp(11))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                    setOnClickListener {
                        fDlg.dismiss()
                        activeChatFontKey = fk
                        activeChatTypeface = tf
                        etMsg.typeface = tf
                        changeAndSyncChatFont(activity, friend.uid, fk, fName)
                        hasCompletedInitialRender = false
                        renderChatMessages(false)
                        Toast.makeText(activity, "Chat font set to $fName (synced!)", Toast.LENGTH_SHORT).show()
                    }
                }
                val colT = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                colT.addView(TextView(activity).apply {
                    text = fName; typeface = tf
                    setTextColor(if (isSel) ACCENT_SKY else colTextPrimary()); textSize = 14.5f
                })
                colT.addView(TextView(activity).apply {
                    text = "Hey ${friend.name}, kaise ho? ✨"; typeface = tf
                    setTextColor(colTextSub()); textSize = 12f; setPadding(0, dp(2), 0, 0)
                })
                row.addView(colT)
                if (isSel) {
                    row.addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
                        setImageDrawable(FzGlyph("check", ACCENT_SKY))
                    })
                }
                springTap(row, 0.96f)
                listCol.addView(row)
            }
            sc.addView(listCol)
            sheet.addView(sc)
            fDlg.setContentView(sheet)
            fDlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setGravity(Gravity.BOTTOM)
                setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setDimAmount(0.55f)
            }
            fDlg.show()
        }

        // TELEGRAM-STYLE IN-CHAT SEARCH LOGIC (Debounced, Exact Substring Highlight, Accurate Scroll, Zero Stale Yellow!)
        var activeSearchHighlightedRow: View? = null
        var clearSearchHighlightTask: Runnable? = null
        var searchDebounceTask: Runnable? = null

        fun clearActiveSearchRowHighlight() {
            clearSearchHighlightTask?.let { mainHandler.removeCallbacks(it) }
            clearSearchHighlightTask = null
            activeSearchHighlightedRow?.background = null
            activeSearchHighlightedRow = null
        }

        fun jumpToSearchMatch(index: Int) {
            if (searchMatchIds.isEmpty()) return
            clearActiveSearchRowHighlight()
            val safeIdx = index.coerceIn(0, searchMatchIds.lastIndex)
            searchMatchCursor = safeIdx
            val targetId = searchMatchIds[safeIdx]
            val allNow = getLocalMessagesWith(activity, fKey)
            val totalMsgs = allNow.size
            tvSrStats.text = "${safeIdx + 1}/${searchMatchIds.size} • $totalMsgs"
            if (!renderedRowWraps.containsKey(targetId)) {
                val posInAll = allNow.indexOfFirst { it.id == targetId }
                val needed = if (posInAll >= 0) (allNow.size - posInAll + 8) else totalMsgs
                visibleMsgLimit = needed.coerceAtLeast(visibleMsgLimit)
                hasCompletedInitialRender = false
                renderChatMessages(false)
            }
            msgCol.post {
                renderedRowWraps[targetId]?.let { rowV ->
                    val targetY = (rowV.top - dp(124)).coerceAtLeast(0)
                    activeScrollAnim?.cancel()
                    msgScroll.scrollTo(0, targetY)
                    activeSearchHighlightedRow = rowV
                    rowV.background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(Color.parseColor("#44FACC15"))
                    }
                    rowV.animate().scaleX(1.025f).scaleY(1.025f).setDuration(110L).withEndAction {
                        rowV.animate().scaleX(1f).scaleY(1f).setDuration(150L).start()
                    }.start()
                    val clr = Runnable {
                        if (dlg.isShowing && activeSearchHighlightedRow === rowV) {
                            rowV.background = null
                            activeSearchHighlightedRow = null
                        }
                    }
                    clearSearchHighlightTask = clr
                    mainHandler.postDelayed(clr, 1600L)
                }
            }
        }

        fun runChatSearch(queryRaw: String) {
            clearActiveSearchRowHighlight()
            val allNow = getLocalMessagesWith(activity, fKey)
            val q = queryRaw.trim().lowercase(Locale.ENGLISH)
            val prevQ = activeSearchQueryText
            activeSearchQueryText = q
            searchMatchIds.clear()
            searchMatchCursor = -1
            if (q.isEmpty()) {
                tvSrStats.text = "Total: ${allNow.size}"
                if (prevQ.isNotEmpty()) renderChatMessages(false)
                return
            }
            for (m in allNow) {
                if (m.isSystemMsg) continue
                val hay = "${m.text} ${m.songTitle} ${m.mediaFileName} ${m.roomInviteName}".lowercase(Locale.ENGLISH)
                if (hay.contains(q)) searchMatchIds.add(m.id)
            }
            renderChatMessages(false)
            if (searchMatchIds.isEmpty()) {
                tvSrStats.text = "0/${allNow.size}"
            } else {
                jumpToSearchMatch(searchMatchIds.lastIndex)
            }
        }

        enterChatSearchMode = {
            chatSearchActive = true
            chatSearchActiveRef = true
            header.visibility = View.GONE
            multiSelectHeader.visibility = View.GONE
            chatSearchHeader.visibility = View.VISIBLE
            etChatSearch.setText("")
            tvSrStats.text = "Total: ${getLocalMessagesWith(activity, fKey).size}"
            etChatSearch.requestFocus()
            try {
                val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showSoftInput(etChatSearch, InputMethodManager.SHOW_IMPLICIT)
            } catch (_: Throwable) {}
        }

        exitChatSearchMode = {
            if (chatSearchActive) {
                searchDebounceTask?.let { mainHandler.removeCallbacks(it) }
                clearActiveSearchRowHighlight()
                chatSearchActive = false
                chatSearchActiveRef = false
                val hadQuery = activeSearchQueryText.isNotEmpty()
                activeSearchQueryText = ""
                searchMatchIds.clear()
                searchMatchCursor = -1
                chatSearchHeader.visibility = View.GONE
                header.visibility = if (multiSelectActive) View.GONE else View.VISIBLE
                if (hadQuery) renderChatMessages(false)
                try {
                    val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.hideSoftInputFromWindow(etChatSearch.windowToken, 0)
                } catch (_: Throwable) {}
            }
        }

        btnSearchChat.setOnClickListener { enterChatSearchMode() }
        btnSrClose.setOnClickListener { exitChatSearchMode() }
        btnSrPrev.setOnClickListener {
            if (searchMatchIds.isNotEmpty()) {
                val prev = if (searchMatchCursor <= 0) searchMatchIds.lastIndex else searchMatchCursor - 1
                jumpToSearchMatch(prev)
            }
        }
        btnSrNext.setOnClickListener {
            if (searchMatchIds.isNotEmpty()) {
                val nxt = if (searchMatchCursor >= searchMatchIds.lastIndex) 0 else searchMatchCursor + 1
                jumpToSearchMatch(nxt)
            }
        }
        etChatSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                if (!chatSearchActive) return
                searchDebounceTask?.let { mainHandler.removeCallbacks(it) }
                val qText = s?.toString().orEmpty()
                val task = Runnable { if (chatSearchActive && dlg.isShowing) runChatSearch(qText) }
                searchDebounceTask = task
                mainHandler.postDelayed(task, 180L)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        // PRO FULL-SCREEN WHATSAPP-STYLE SLIDE-IN FRIEND PROFILE VIEW (Zero bottom sheet — enters full contact screen!)
        openInChatFriendProfileInfo = {
            val fresh = friendProfiles[friend.uid] ?: friend
            var pClosing = false
            var pCloseAction: (() -> Unit)? = null
            val pDlg = object : Dialog(activity) {
                @Suppress("DEPRECATION")
                override fun onBackPressed() {
                    pCloseAction?.invoke() ?: super.onBackPressed()
                }
            }
            pDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

            val pageBgCol = if (isLight) Color.parseColor("#F4F7FC") else Color.parseColor("#070A10")
            val cardSurface = if (isLight) Color.WHITE else Color.parseColor("#111726")
            val cardStroke = if (isLight) Color.parseColor("#160F172A") else Color.parseColor("#1FFFFFFF")
            val divCol = if (isLight) Color.parseColor("#E2E8F0") else Color.parseColor("#16FFFFFF")
            val screenW = activity.resources.displayMetrics.widthPixels.toFloat()

            val pHost = FrameLayout(activity).apply {
                setBackgroundColor(Color.TRANSPARENT)
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
            val pScrim = View(activity).apply {
                setBackgroundColor(Color.BLACK)
                alpha = 0f
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            }
            val pRoot = FrameLayout(activity).apply {
                setBackgroundColor(pageBgCol)
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            }
            pHost.addView(pScrim)
            pHost.addView(pRoot)

            fun dismissSlideOut() {
                if (pClosing) return
                pClosing = true
                pScrim.animate().cancel()
                pRoot.animate().cancel()
                pScrim.animate().alpha(0f).setDuration(175L).start()
                pRoot.animate()
                    .translationX(screenW)
                    .setDuration(190L)
                    .setInterpolator(PathInterpolator(0.25f, 0.85f, 0.25f, 1.0f))
                    .withEndAction { try { pDlg.dismiss() } catch (_: Throwable) {} }
                    .start()
            }
            pCloseAction = { dismissSlideOut() }

            val pScroll = ScrollView(activity).apply {
                isVerticalScrollBarEnabled = false
                clipToPadding = false
                overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            }
            val pCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(16), dp(80) + lastSysTop, dp(16), dp(38) + lastEffBottom)
            }
            pScroll.addView(pCol)
            pRoot.addView(pScroll)

            // Sticky Frosted Top App Bar with live WindowInsets (ZERO clipped avatar ever!)
            val pTopBar = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    if (isLight) intArrayOf(Color.parseColor("#FCF4F7FC"), Color.parseColor("#F2F4F7FC"))
                    else intArrayOf(Color.parseColor("#FC070A10"), Color.parseColor("#F2070A10"))
                )
                elevation = dp(4).toFloat()
                setPadding(dp(14), dp(12) + lastSysTop, dp(14), dp(12))
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)
            }
            ViewCompat.setOnApplyWindowInsetsListener(pRoot) { _, insets ->
                val sTop = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top.coerceAtLeast(lastSysTop)
                val nBot = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom.coerceAtLeast(lastEffBottom)
                pTopBar.setPadding(dp(14), dp(12) + sTop, dp(14), dp(12))
                pCol.setPadding(dp(16), dp(78) + sTop, dp(16), dp(38) + nBot)
                insets
            }
            val pBackBtn = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(cardSurface)
                    setStroke(dp(1), cardStroke)
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                    setImageDrawable(FzGlyph("back", colIconTint()))
                })
                setOnClickListener { dismissSlideOut() }
            }
            springTap(pBackBtn, 0.88f)
            pTopBar.addView(pBackBtn)
            pTopBar.addView(TextView(activity).apply {
                text = "Contact Info"
                setTextColor(colTextPrimary()); textSize = 17.5f; setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            if (fresh.friendCode.isNotBlank()) {
                val topIdBtn = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat(); setColor(cardSurface); setStroke(dp(1), cardStroke)
                    }
                    setPadding(dp(10), dp(7), dp(10), dp(7))
                    addView(TextView(activity).apply {
                        text = "ID • ${fresh.friendCode}"
                        setTextColor(colTextPrimary()); textSize = 11f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginStart = dp(6) }
                        setImageDrawable(FzGlyph("copy", ACCENT_BLUE))
                    })
                    setOnClickListener {
                        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Friend ID", fresh.friendCode))
                        Toast.makeText(activity, "Copied ID: ${fresh.friendCode}", Toast.LENGTH_SHORT).show()
                    }
                }
                springTap(topIdBtn, 0.92f)
                pTopBar.addView(topIdBtn)
            }
            pRoot.addView(pTopBar)

            // Custom Smooth Pill Toggle Builder (WhatsApp / iOS Pro Switch!)
            fun buildProSwitchView(initialOn: Boolean): Pair<FrameLayout, (Boolean) -> Unit> {
                val track = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (initialOn) ACCENT_BLUE else (if (isLight) Color.parseColor("#CBD5E1") else Color.parseColor("#2A3348")))
                }
                val thumb = View(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER_VERTICAL or Gravity.START).apply {
                        marginStart = dp(3)
                    }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
                    elevation = dp(2).toFloat()
                    translationX = if (initialOn) dp(18).toFloat() else 0f
                }
                val sw = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(44), dp(26))
                    background = track
                    addView(thumb)
                }
                val setter: (Boolean) -> Unit = { on ->
                    track.setColor(if (on) ACCENT_BLUE else (if (isLight) Color.parseColor("#CBD5E1") else Color.parseColor("#2A3348")))
                    thumb.animate().translationX(if (on) dp(18).toFloat() else 0f).setDuration(155L).setInterpolator(DecelerateInterpolator()).start()
                }
                return sw to setter
            }

            // 1. COHESIVE FLAGSHIP HERO PROFILE CARD
            val heroCard = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    if (isLight) intArrayOf(Color.parseColor("#FFFFFF"), Color.parseColor("#F8FAFF"))
                    else intArrayOf(Color.parseColor("#141B2D"), Color.parseColor("#0F1523"))
                ).apply {
                    cornerRadius = dp(24).toFloat()
                    setStroke(dp(1), cardStroke)
                }
                elevation = dp(if (isLight) 3 else 2).toFloat()
                setPadding(dp(16), dp(20), dp(16), dp(18))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(4); bottomMargin = dp(14)
                }
            }

            val heroAvRing = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(96), dp(96)).apply { bottomMargin = dp(12) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(cardSurface)
                    setStroke(dp(3), if (fresh.isRecentlyOnline()) GREEN else Color.parseColor("#553B82F6"))
                }
                setPadding(dp(4), dp(4), dp(4), dp(4))
            }
            val ivHeroAv = ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                scaleType = ImageView.ScaleType.CENTER_CROP
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, o: Outline) { o.setOval(0, 0, v.width, v.height) }
                }
                clipToOutline = true
            }
            if (fresh.photoUrl.startsWith("http")) {
                Glide.with(activity).load(fresh.photoUrl).override(240, 240).centerCrop().into(ivHeroAv)
            } else {
                ivHeroAv.setBackgroundColor(ACCENT_BLUE)
                ivHeroAv.setImageDrawable(FzGlyph("user_avatar", Color.WHITE))
            }
            heroAvRing.addView(ivHeroAv)
            heroAvRing.addView(View(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.BOTTOM or Gravity.END).apply {
                    marginEnd = dp(3); bottomMargin = dp(3)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (fresh.isRecentlyOnline()) GREEN else Color.parseColor("#94A3B8"))
                    setStroke(dp(3), cardSurface)
                }
            })
            heroCard.addView(heroAvRing)

            val hNameRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            hNameRow.addView(TextView(activity).apply {
                text = fresh.name; setTextColor(colTextPrimary()); textSize = 21.5f; setTypeface(null, Typeface.BOLD)
            })
            NovaPremiumSystem.createVerifiedBadgeDrawable(fresh.planTier, isOwner = false)?.let { vd ->
                hNameRow.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(19), dp(19)).apply { marginStart = dp(6) }
                    setImageDrawable(vd)
                })
            }
            heroCard.addView(hNameRow)

            heroCard.addView(TextView(activity).apply {
                text = formatFriendLastSeen(fresh)
                setTextColor(if (fresh.isRecentlyOnline()) GREEN else colTextSub())
                textSize = 12.2f; gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(10))
            })

            val hBadges = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            }
            val pColAcc = NovaPremiumSystem.getPlanAccentColor(fresh.planTier)
            hBadges.addView(TextView(activity).apply {
                text = NovaPremiumSystem.getPlanBadgeText(fresh.planTier)
                setTextColor(pColAcc); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.06f
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.argb(26, Color.red(pColAcc), Color.green(pColAcc), Color.blue(pColAcc)))
                    setStroke(dp(1), Color.argb(90, Color.red(pColAcc), Color.green(pColAcc), Color.blue(pColAcc)))
                }
                setPadding(dp(10), dp(4), dp(10), dp(4))
            })
            if (fresh.specialTag.isNotBlank()) {
                hBadges.addView(TextView(activity).apply {
                    text = fresh.specialTag
                    setTextColor(ACCENT_SKY); textSize = 10f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(Color.argb(24, 59, 130, 246))
                        setStroke(dp(1), Color.argb(80, 59, 130, 246))
                    }
                    setPadding(dp(10), dp(4), dp(10), dp(4))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(7) }
                })
            }
            heroCard.addView(hBadges)
            pCol.addView(heroCard)

            // 2. WHATSAPP-PRO 4-CARD QUICK ACTION ROW: [Message] [Mute] [Live Room] [Lock]
            var mutedNow = isFriendChatMuted(activity, friend.uid)
            var lockedNow = isFriendChatLocked(activity, friend.uid)

            val quickGrid = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(16) }
            }
            fun makeQuickTile(icon: String, label: String, tint: Int, addEndMargin: Boolean, onTap: () -> Unit): Triple<LinearLayout, ImageView, TextView> {
                val iv = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { bottomMargin = dp(6) }
                    setImageDrawable(FzGlyph(icon, tint))
                }
                val tv = TextView(activity).apply {
                    text = label; setTextColor(colTextPrimary()); textSize = 11f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                    maxLines = 1
                }
                val tile = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(cardSurface); setStroke(dp(1), cardStroke) }
                    elevation = dp(if (isLight) 2 else 1).toFloat()
                    setPadding(dp(6), dp(13), dp(6), dp(12))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (addEndMargin) marginEnd = dp(8)
                    }
                    addView(iv); addView(tv)
                    setOnClickListener { onTap() }
                }
                springTap(tile, 0.91f)
                return Triple(tile, iv, tv)
            }

            lateinit var syncMuteUi: () -> Unit
            lateinit var syncLockUi: () -> Unit

            val (qMsgTile, _, _) = makeQuickTile("chat", "Message", ACCENT_BLUE, true) { dismissSlideOut() }
            val (qMuteTile, qMuteIv, qMuteTv) = makeQuickTile(
                if (mutedNow) "bell_off" else "bell",
                if (mutedNow) "Unmute" else "Mute",
                if (mutedNow) Color.parseColor("#F59E0B") else ACCENT_BLUE,
                true
            ) {
                mutedNow = !mutedNow
                setFriendChatMuted(activity, friend.uid, mutedNow)
                syncMuteUi()
                Toast.makeText(activity, if (mutedNow) "Notifications muted for ${fresh.name}" else "Notifications unmuted", Toast.LENGTH_SHORT).show()
            }
            val (qRoomTile, _, _) = makeQuickTile("room_invite", "Live Room", GREEN, true) {
                inviteFriendToRoom(activity, fresh) { _, msg -> Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show() }
            }
            val (qLockTile, qLockIv, qLockTv) = makeQuickTile(
                if (lockedNow) "lock" else "unlock",
                if (lockedNow) "Locked" else "Lock",
                if (lockedNow) Color.parseColor("#8B5CF6") else ACCENT_BLUE,
                false
            ) {
                val hasPin = getChatLockPin(activity).length == 4
                if (!lockedNow) {
                    if (!hasPin) {
                        showChatLockPinGate(activity, "Create Chat Lock PIN", "Set a 4-digit PIN to lock private chats", isSetupMode = true, lightMode = isLight) {
                            lockedNow = true; setFriendChatLocked(activity, friend.uid, true); syncLockUi()
                            Toast.makeText(activity, "Chat locked with PIN!", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        lockedNow = true; setFriendChatLocked(activity, friend.uid, true); syncLockUi()
                        Toast.makeText(activity, "Chat locked!", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    showChatLockPinGate(activity, "Unlock Chat Lock", "Enter your 4-digit PIN to turn off Chat Lock", isSetupMode = false, lightMode = isLight) {
                        lockedNow = false; setFriendChatLocked(activity, friend.uid, false); syncLockUi()
                        Toast.makeText(activity, "Chat lock disabled", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            quickGrid.addView(qMsgTile); quickGrid.addView(qMuteTile); quickGrid.addView(qRoomTile); quickGrid.addView(qLockTile)
            pCol.addView(quickGrid)

            // 3. LIVE NOW PLAYING / LAST PLAYED CARD
            if (fresh.nowPlayingTitle.isNotBlank()) {
                val npCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(18).toFloat(); setColor(cardSurface)
                        setStroke(dp(1), if (fresh.isActivelyListening()) Color.parseColor("#5510B981") else cardStroke)
                    }
                    elevation = dp(if (isLight) 2 else 1).toFloat()
                    setPadding(dp(12), dp(11), dp(12), dp(11))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
                }
                val ivNpArt = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(12) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(11).toFloat()) }
                    }
                    clipToOutline = true
                }
                if (fresh.nowPlayingArt.startsWith("http")) Glide.with(activity).load(fresh.nowPlayingArt).override(120, 120).centerCrop().into(ivNpArt)
                else { ivNpArt.setBackgroundColor(ACCENT_BLUE); ivNpArt.setImageDrawable(FzGlyph("headphones", Color.WHITE)) }

                val npCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                }
                npCol.addView(TextView(activity).apply {
                    text = if (fresh.isActivelyListening()) "LISTENING NOW" else "LAST PLAYED"
                    setTextColor(if (fresh.isActivelyListening()) GREEN else colTextSub())
                    textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
                })
                npCol.addView(TextView(activity).apply {
                    text = fresh.nowPlayingTitle; setTextColor(colTextPrimary()); textSize = 13.8f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                npCol.addView(TextView(activity).apply {
                    text = fresh.nowPlayingArtist.ifBlank { "NovaMusic" }; setTextColor(colTextSub()); textSize = 11.2f
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                val ivNpPlayGlyph = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                    setImageDrawable(FzGlyph("play", Color.WHITE))
                }
                val pbNpLoading = ProgressBar(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                    isIndeterminate = true
                    indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
                    visibility = View.GONE
                }
                var isResolvingProfileSong = false
                fun syncContactInfoPlayGlyph(animatePop: Boolean) {
                    val cur = NovaMusicEngine.currentTrack
                    val same = cur != null && (
                        (fresh.nowPlayingId.isNotBlank() && cur.id == fresh.nowPlayingId) ||
                            cur.title.equals(fresh.nowPlayingTitle, true) ||
                            cleanProfileSongTitle(cur.title).equals(cleanProfileSongTitle(fresh.nowPlayingTitle), true)
                        )
                    val isBufferingNow = isResolvingProfileSong || (same && NovaMusicEngine.isLoading)
                    if (isBufferingNow) {
                        ivNpPlayGlyph.visibility = View.GONE
                        pbNpLoading.visibility = View.VISIBLE
                        return
                    }
                    pbNpLoading.visibility = View.GONE
                    ivNpPlayGlyph.visibility = View.VISIBLE
                    val showPause = same && NovaMusicEngine.isPlaying
                    val wantTag = if (showPause) "pause" else "play"
                    if (ivNpPlayGlyph.tag != wantTag) {
                        ivNpPlayGlyph.tag = wantTag
                        if (animatePop) {
                            ivNpPlayGlyph.animate().cancel()
                            ivNpPlayGlyph.animate().scaleX(0.55f).scaleY(0.55f).rotation(if (showPause) 90f else -90f).setDuration(85L).withEndAction {
                                ivNpPlayGlyph.setImageDrawable(FzGlyph(wantTag, Color.WHITE))
                                ivNpPlayGlyph.rotation = if (showPause) -70f else 70f
                                ivNpPlayGlyph.animate().scaleX(1f).scaleY(1f).rotation(0f).setDuration(175L).setInterpolator(OvershootInterpolator(1.8f)).start()
                            }.start()
                        } else {
                            ivNpPlayGlyph.setImageDrawable(FzGlyph(wantTag, Color.WHITE))
                        }
                    }
                }
                val contactInfoMusicListener: (NovaTrack?, Boolean) -> Unit = { _, _ ->
                    mainHandler.post { if (pDlg.isShowing) syncContactInfoPlayGlyph(animatePop = true) }
                }
                NovaMusicEngine.addListener(contactInfoMusicListener)
                pDlg.setOnDismissListener {
                    NovaMusicEngine.removeListener(contactInfoMusicListener)
                }
                syncContactInfoPlayGlyph(animatePop = false)

                val npPlayBtn = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(GREEN) }
                    addView(ivNpPlayGlyph)
                    addView(pbNpLoading)
                    setOnClickListener {
                        if (isResolvingProfileSong) return@setOnClickListener
                        resolveAndToggleFriendProfileSong(activity, fresh) { loading ->
                            isResolvingProfileSong = loading
                            if (pDlg.isShowing) syncContactInfoPlayGlyph(animatePop = !loading)
                        }
                        syncContactInfoPlayGlyph(animatePop = true)
                    }
                }
                springTap(npPlayBtn, 0.86f)
                npCard.addView(ivNpArt); npCard.addView(npCol); npCard.addView(npPlayBtn)
                pCol.addView(npCard)
            }

            // 4. MUSIC TASTE & VIBE CARD
            val tasteGroup = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(cardSurface); setStroke(dp(1), cardStroke) }
                elevation = dp(if (isLight) 2 else 1).toFloat()
                setPadding(dp(12), dp(13), dp(12), dp(13))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
            }
            fun addVibeCol(lbl: String, v: String) {
                tasteGroup.addView(LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    addView(TextView(activity).apply { text = lbl; setTextColor(colTextSub()); textSize = 10f; setTypeface(null, Typeface.BOLD) })
                    addView(TextView(activity).apply {
                        text = v.ifBlank { "—" }; setTextColor(colTextPrimary()); textSize = 13f; setTypeface(null, Typeface.BOLD)
                        setPadding(0, dp(3), 0, 0); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    })
                })
            }
            addVibeCol("LANGUAGE", fresh.primaryLang)
            addVibeCol("VIBE MOOD", fresh.mood)
            addVibeCol("TOP ARTIST", fresh.topArtists)
            pCol.addView(tasteGroup)

            // 5. SHARED SONGS IN THIS CHAT (Media & Links Strip like WhatsApp!)
            val sharedSongs = getLocalMessagesWith(activity, fKey).filter { it.songTitle.isNotBlank() }.reversed().take(10)
            if (sharedSongs.isNotEmpty()) {
                val mediaCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(cardSurface); setStroke(dp(1), cardStroke) }
                    elevation = dp(if (isLight) 2 else 1).toFloat()
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
                }
                mediaCard.addView(TextView(activity).apply {
                    text = "Shared Songs (${sharedSongs.size})"
                    setTextColor(colTextPrimary()); textSize = 13f; setTypeface(null, Typeface.BOLD)
                    setPadding(0, 0, 0, dp(9))
                })
                val songStrip = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                for (sm in sharedSongs) {
                    val tile = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(colIconPillBg()) }
                        setPadding(dp(8), dp(8), dp(8), dp(8))
                        layoutParams = LinearLayout.LayoutParams(dp(110), ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) }
                        setOnClickListener {
                            handleChatSongToggle(
                                NovaTrack(
                                    id = sm.songId.ifBlank { "sh_${sm.id}" },
                                    title = sm.songTitle,
                                    artist = sm.songArtist,
                                    streamUrl = sm.songStreamUrl,
                                    artworkUrl = sm.songArtUrl.takeIf { it.isNotBlank() },
                                    isLocal = false
                                )
                            )
                        }
                    }
                    val ivT = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(94), dp(74)).apply { bottomMargin = dp(6) }
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(9).toFloat()) }
                        }
                        clipToOutline = true
                    }
                    if (sm.songArtUrl.startsWith("http")) Glide.with(activity).load(sm.songArtUrl).override(140, 140).centerCrop().into(ivT)
                    else { ivT.setBackgroundColor(ACCENT_BLUE); ivT.setImageDrawable(FzGlyph("headphones", Color.WHITE)) }
                    tile.addView(ivT)
                    tile.addView(TextView(activity).apply {
                        text = sm.songTitle; setTextColor(colTextPrimary()); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    })
                    tile.addView(TextView(activity).apply {
                        text = sm.songArtist.ifBlank { "NovaMusic" }; setTextColor(colTextSub()); textSize = 9.8f
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    })
                    springTap(tile, 0.94f)
                    songStrip.addView(tile)
                }
                mediaCard.addView(HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false; addView(songStrip) })
                pCol.addView(mediaCard)
            }

            // 6. CLEAN GROUPED iOS/TELEGRAM-STYLE SETTINGS SECTIONS (Zero messy mega-card!)
            fun createGroupedSectionCard(sectionTitle: String): LinearLayout {
                pCol.addView(TextView(activity).apply {
                    text = sectionTitle.uppercase(Locale.ENGLISH)
                    setTextColor(colTextSub()); textSize = 10.6f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.09f
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dp(4); bottomMargin = dp(7); marginStart = dp(6)
                    }
                })
                val card = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(cardSurface); setStroke(dp(1), cardStroke) }
                    elevation = dp(if (isLight) 2 else 1).toFloat()
                    setPadding(dp(14), dp(4), dp(14), dp(4))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
                }
                pCol.addView(card)
                return card
            }

            var activeSettingsHost: LinearLayout = createGroupedSectionCard("Chat & Appearance")

            var soundsOnNow = isChatSoundEnabled(activity)
            val (muteSw, setMuteSw) = buildProSwitchView(mutedNow)
            val (soundSw, setSoundSw) = buildProSwitchView(soundsOnNow)
            val (lockSw, setLockSw) = buildProSwitchView(lockedNow)

            fun addSettingsRow(
                iconKind: String,
                iconTint: Int,
                title: String,
                subtitle: String,
                trailingView: View? = null,
                showDividerTop: Boolean = true,
                onTap: () -> Unit
            ): Pair<ImageView, TextView> {
                if (showDividerTop && activeSettingsHost.childCount > 0) {
                    activeSettingsHost.addView(View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                        setBackgroundColor(divCol)
                    })
                }
                val iv = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                    setImageDrawable(FzGlyph(iconKind, iconTint))
                }
                val tvSub = TextView(activity).apply {
                    text = subtitle; setTextColor(colTextSub()); textSize = 11f
                }
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(11), 0, dp(11))
                    setOnClickListener { onTap() }
                }
                row.addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(12) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.argb(26, Color.red(iconTint), Color.green(iconTint), Color.blue(iconTint)))
                    }
                    addView(iv)
                })
                row.addView(LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                    addView(TextView(activity).apply { text = title; setTextColor(colTextPrimary()); textSize = 13.8f; setTypeface(null, Typeface.BOLD) })
                    addView(tvSub)
                })
                trailingView?.let { row.addView(it) }
                activeSettingsHost.addView(row)
                return iv to tvSub
            }

            val (muteRowIv, muteRowSub) = addSettingsRow(
                iconKind = if (mutedNow) "bell_off" else "bell",
                iconTint = if (mutedNow) Color.parseColor("#F59E0B") else ACCENT_BLUE,
                title = "Mute Notifications",
                subtitle = if (mutedNow) "Muted — silent message delivery" else "Alerts enabled for ${fresh.name}",
                trailingView = muteSw,
                showDividerTop = false
            ) {
                mutedNow = !mutedNow
                setFriendChatMuted(activity, friend.uid, mutedNow)
                syncMuteUi()
            }

            lateinit var syncSoundUi: () -> Unit
            val (soundRowIv, soundRowSub) = addSettingsRow(
                iconKind = if (soundsOnNow) "volume" else "volume_off",
                iconTint = if (soundsOnNow) GREEN else colTextSub(),
                title = "Chat Sounds",
                subtitle = if (soundsOnNow) "Play send & receive tones inside chat" else "In-chat tones muted",
                trailingView = soundSw,
                showDividerTop = true
            ) {
                soundsOnNow = !soundsOnNow
                setChatSoundEnabled(activity, soundsOnNow)
                syncSoundUi()
                rebuildOverflowMenu()
            }
            syncSoundUi = {
                setSoundSw(soundsOnNow)
                soundRowIv.setImageDrawable(FzGlyph(if (soundsOnNow) "volume" else "volume_off", if (soundsOnNow) GREEN else colTextSub()))
                soundRowSub.text = if (soundsOnNow) "Play send & receive tones inside chat" else "In-chat tones muted"
            }

            val allChatMsgsInfo = getLocalMessagesWith(activity, fKey)
            val sharedMediaList = allChatMsgsInfo.filter { it.mediaType.isNotBlank() }.reversed().take(12)
            if (sharedMediaList.isNotEmpty()) {
                val smCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(cardSurface); setStroke(dp(1), cardStroke) }
                    elevation = dp(if (isLight) 2 else 1).toFloat()
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
                }
                smCard.addView(TextView(activity).apply {
                    text = "Shared Media & Files (${sharedMediaList.size}) • ${allChatMsgsInfo.size} total msgs"
                    setTextColor(colTextPrimary()); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                    setPadding(0, 0, 0, dp(9))
                })
                val strip = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                for (mm in sharedMediaList) {
                    val tile = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(82), dp(82)).apply { marginEnd = dp(8) }
                        background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(colIconPillBg()) }
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(13).toFloat()) }
                        }
                        clipToOutline = true
                        setOnClickListener { openChatMediaViewer(activity, friend.uid, mm) }
                    }
                    if (mm.mediaType == "IMAGE" || mm.mediaType == "VIDEO") {
                        val ivM = ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                            scaleType = ImageView.ScaleType.CENTER_CROP
                        }
                        val srcM: Any? = mm.mediaLocalPath.takeIf { it.isNotBlank() && java.io.File(it).exists() }?.let { java.io.File(it) }
                            ?: mm.mediaUrl.takeIf { it.startsWith("http") }
                        if (srcM != null) Glide.with(activity).load(srcM).override(180, 180).centerCrop().into(ivM)
                        tile.addView(ivM)
                        if (mm.mediaType == "VIDEO") {
                            tile.addView(ImageView(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                                setImageDrawable(FzGlyph("play", Color.WHITE))
                            })
                        }
                    } else {
                        val docCol = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(6), dp(6), dp(6), dp(6))
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        }
                        docCol.addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
                            setImageDrawable(FzGlyph("file_doc", if (mm.mediaType == "PDF") Color.parseColor("#EF4444") else ACCENT_SKY))
                        })
                        docCol.addView(TextView(activity).apply {
                            text = mm.mediaFileName.ifBlank { mm.mediaType }
                            setTextColor(colTextPrimary()); textSize = 9.4f; gravity = Gravity.CENTER
                            maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(4), 0, 0)
                        })
                        tile.addView(docCol)
                    }
                    springTap(tile, 0.92f)
                    strip.addView(tile)
                }
                smCard.addView(HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false; addView(strip) })
                pCol.addView(smCard)
            }

            val curFontNice = loadAvailableChatFonts(activity).firstOrNull { it.first == activeChatFontKey }?.second ?: "Default Clean"
            addSettingsRow(
                iconKind = "font",
                iconTint = Color.parseColor("#8B5CF6"),
                title = "Chat Font",
                subtitle = "$curFontNice — changes both sides live",
                showDividerTop = true
            ) {
                openChatFontPickerSheet()
            }

            addSettingsRow(
                iconKind = if (isLight) "moon" else "sun",
                iconTint = ACCENT_SKY,
                title = "Chat Theme",
                subtitle = if (isLight) "Aero Frost Light — tap for Obsidian Dark" else "Obsidian Dark — tap for Aero Frost Light",
                showDividerTop = true
            ) {
                isLight = !isLight
                setChatLightTheme(activity, isLight)
                applyThemeChrome()
                if (emojiTrayOpen) populateEmojiTray()
                renderChatMessages(false)
                pDlg.dismiss()
                openInChatFriendProfileInfo()
            }

            activeSettingsHost = createGroupedSectionCard("Privacy & Chat Lock")
            var hiddenNow = isFriendChatHidden(activity, friend.uid)
            val (hideSw, setHideSw) = buildProSwitchView(hiddenNow)

            var ssBlockedNow = isChatScreenshotBlocked(activity, myUid, friend.uid)
            val (ssSw, setSsSw) = buildProSwitchView(ssBlockedNow)
            var ssRowSub: TextView? = null
            ssRowSub = addSettingsRow(
                iconKind = "lock",
                iconTint = Color.parseColor("#EF4444"),
                title = "Block Screenshots (Both Sides)",
                subtitle = if (ssBlockedNow) "ON • Screenshots blocked on both phones (Gallery Save still works)" else "OFF • Allow screenshots in this chat",
                trailingView = ssSw,
                showDividerTop = true
            ) {
                ssBlockedNow = !ssBlockedNow
                setSsSw(ssBlockedNow)
                ssRowSub?.text = if (ssBlockedNow) "ON • Screenshots blocked on both phones (Gallery Save still works)" else "OFF • Allow screenshots in this chat"
                toggleAndSyncChatScreenshotBlock(activity, friend.uid, ssBlockedNow)
                Toast.makeText(
                    activity,
                    if (ssBlockedNow) "Screenshot block ON for both sides!" else "Screenshot block turned OFF",
                    Toast.LENGTH_SHORT
                ).show()
            }.second

            val (lockRowIv, lockRowSub) = addSettingsRow(
                iconKind = if (lockedNow) "lock" else "unlock",
                iconTint = if (lockedNow) Color.parseColor("#8B5CF6") else GREEN,
                title = "Chat Lock",
                subtitle = if (lockedNow) "Protected with 4-digit PIN • Private alerts" else "Lock this chat with a 4-digit PIN",
                trailingView = lockSw,
                showDividerTop = true
            ) {
                qLockTile.performClick()
            }

            var lockModeSub: TextView? = null
            lockModeSub = addSettingsRow(
                iconKind = "fingerprint",
                iconTint = Color.parseColor("#06B6D4"),
                title = "Lock Method (Fingerprint / PIN)",
                subtitle = formatChatLockModeLabel(getChatLockMode(activity)),
                showDividerTop = true
            ) {
                val modes = listOf(
                    LOCK_MODE_PIN_ONLY to "Only 4-Digit PIN (Blocks all phone fingerprints)",
                    LOCK_MODE_BIO_OR_PIN to "Fingerprint or PIN (Fast unlock + PIN fallback)",
                    LOCK_MODE_BIO_AND_PIN to "Fingerprint + PIN Both (Maximum double security)"
                )
                val mDlg = Dialog(activity)
                mDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
                val box = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(cardSurface); setStroke(dp(1), cardStroke) }
                    setPadding(dp(16), dp(16), dp(16), dp(16))
                }
                box.addView(TextView(activity).apply { text = "Choose Lock Method"; setTextColor(colTextPrimary()); textSize = 16f; setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, dp(10)) })
                val curMode = getChatLockMode(activity)
                for ((mk, desc) in modes) {
                    val isM = mk == curMode
                    val item = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(14).toFloat()
                            setColor(if (isM) Color.argb(28, 37, 99, 235) else colIconPillBg())
                            setStroke(dp(1), if (isM) ACCENT_SKY else cardStroke)
                        }
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                        addView(TextView(activity).apply { text = formatChatLockModeLabel(mk); setTextColor(if (isM) ACCENT_SKY else colTextPrimary()); textSize = 13.6f; setTypeface(null, Typeface.BOLD) })
                        addView(TextView(activity).apply { text = desc; setTextColor(colTextSub()); textSize = 11f; setPadding(0, dp(2), 0, 0) })
                        setOnClickListener {
                            setChatLockMode(activity, mk)
                            lockModeSub?.text = formatChatLockModeLabel(mk)
                            mDlg.dismiss()
                            Toast.makeText(activity, "Lock method: ${formatChatLockModeLabel(mk)}", Toast.LENGTH_SHORT).show()
                        }
                    }
                    box.addView(item)
                }
                mDlg.setContentView(box)
                mDlg.window?.apply {
                    setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                    setGravity(Gravity.CENTER)
                    setLayout((activity.resources.displayMetrics.widthPixels * 0.86f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
                    setDimAmount(0.55f)
                }
                mDlg.show()
            }.second

            addSettingsRow(
                iconKind = "key_pin",
                iconTint = Color.parseColor("#F59E0B"),
                title = if (getChatLockPin(activity).length == 4) "Change Chat Lock PIN" else "Set Chat Lock PIN",
                subtitle = "Update your 4-digit PIN for Locked & Hidden chats",
                showDividerTop = true
            ) {
                showChangeChatLockPinFlow(activity, isLight)
            }

            activeSettingsHost = createGroupedSectionCard("Hidden Chats")
            var hiddenAccessSub: TextView? = null
            hiddenAccessSub = addSettingsRow(
                iconKind = "unlock",
                iconTint = Color.parseColor("#A855F7"),
                title = "Hidden Chat Unlock Style",
                subtitle = formatHiddenAccessModeLabel(getHiddenAccessMode(activity)),
                showDividerTop = true
            ) {
                val hModes = listOf(
                    HIDDEN_ACCESS_CODE_ONLY to "Type secret code in Search -> unlocks directly (No extra PIN!)",
                    HIDDEN_ACCESS_PULL_ONLY to "Pull down Friend Zone chat list -> unlock with Fingerprint/PIN",
                    HIDDEN_ACCESS_BOTH to "Use either Search Secret Code (no PIN) OR Pull-Down Slide"
                )
                val hDlg = Dialog(activity)
                hDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
                val box = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(cardSurface); setStroke(dp(1), cardStroke) }
                    setPadding(dp(16), dp(16), dp(16), dp(16))
                }
                box.addView(TextView(activity).apply { text = "Hidden Chat Access Style"; setTextColor(colTextPrimary()); textSize = 16f; setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, dp(10)) })
                val curH = getHiddenAccessMode(activity)
                for ((hk, hDesc) in hModes) {
                    val isSelH = hk == curH
                    val item = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(14).toFloat()
                            setColor(if (isSelH) Color.argb(28, 168, 85, 247) else colIconPillBg())
                            setStroke(dp(1), if (isSelH) Color.parseColor("#A855F7") else cardStroke)
                        }
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                        addView(TextView(activity).apply { text = formatHiddenAccessModeLabel(hk); setTextColor(if (isSelH) Color.parseColor("#A855F7") else colTextPrimary()); textSize = 13.6f; setTypeface(null, Typeface.BOLD) })
                        addView(TextView(activity).apply { text = hDesc; setTextColor(colTextSub()); textSize = 11f; setPadding(0, dp(2), 0, 0) })
                        setOnClickListener {
                            setHiddenAccessMode(activity, hk)
                            hiddenAccessSub?.text = formatHiddenAccessModeLabel(hk)
                            hDlg.dismiss()
                            Toast.makeText(activity, "Hidden access: ${formatHiddenAccessModeLabel(hk)}", Toast.LENGTH_SHORT).show()
                        }
                    }
                    box.addView(item)
                }
                hDlg.setContentView(box)
                hDlg.window?.apply {
                    setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                    setGravity(Gravity.CENTER)
                    setLayout((activity.resources.displayMetrics.widthPixels * 0.86f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
                    setDimAmount(0.55f)
                }
                hDlg.show()
            }.second

            var secretWordSub: TextView? = null
            secretWordSub = addSettingsRow(
                iconKind = "search",
                iconTint = Color.parseColor("#EC4899"),
                title = "Hidden Chat Secret Code",
                subtitle = "Type \"${getHiddenChatSecretCode(activity).ifBlank { "not set" }}\" in Friend Zone Search (direct unlock, no PIN)",
                showDividerTop = true
            ) {
                showSetSecretCodeDialog(activity, isLight) { w ->
                    secretWordSub?.text = "Type \"$w\" in Friend Zone Search (direct unlock, no PIN)"
                    Toast.makeText(activity, "Secret code saved!", Toast.LENGTH_SHORT).show()
                }
            }.second

            lateinit var syncHideUi: () -> Unit
            val (hideRowIv, hideRowSub) = addSettingsRow(
                iconKind = "eye_off",
                iconTint = Color.parseColor("#EC4899"),
                title = "Hide Chat",
                subtitle = if (hiddenNow) "Hidden • ${formatHiddenAccessModeLabel(getHiddenAccessMode(activity))}" else "Hide from Friend Zone • Alerts stay active",
                trailingView = hideSw,
                showDividerTop = true
            ) {
                val hMode = getHiddenAccessMode(activity)
                val hasSecret = getHiddenChatSecretCode(activity).length >= 2
                val hasPin = getChatLockPin(activity).length == 4
                if (!hiddenNow) {
                    if (hMode == HIDDEN_ACCESS_CODE_ONLY && !hasSecret) {
                        showSetSecretCodeDialog(activity, isLight) { w ->
                            secretWordSub?.text = "Type \"$w\" in Friend Zone Search (direct unlock, no PIN)"
                            hiddenNow = true; setFriendChatHidden(activity, friend.uid, true); syncHideUi()
                            Toast.makeText(activity, "Chat hidden! Type \"$w\" in Search to unlock.", Toast.LENGTH_LONG).show()
                        }
                    } else if (hMode != HIDDEN_ACCESS_CODE_ONLY && !hasPin) {
                        showChatLockPinGate(activity, "Create Secret PIN", "Set a 4-digit PIN for Hidden Chats", isSetupMode = true, lightMode = isLight) {
                            hiddenNow = true; setFriendChatHidden(activity, friend.uid, true); syncHideUi()
                            Toast.makeText(activity, "Chat hidden!", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        hiddenNow = true; setFriendChatHidden(activity, friend.uid, true); syncHideUi()
                        Toast.makeText(activity, "Chat hidden!", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    hiddenNow = false; setFriendChatHidden(activity, friend.uid, false); syncHideUi()
                    Toast.makeText(activity, "${fresh.name} is visible again", Toast.LENGTH_SHORT).show()
                }
            }
            syncHideUi = {
                setHideSw(hiddenNow)
                hideRowIv.setImageDrawable(FzGlyph("eye_off", if (hiddenNow) Color.parseColor("#EC4899") else colTextSub()))
                hideRowSub.text = if (hiddenNow) "Hidden • ${formatHiddenAccessModeLabel(getHiddenAccessMode(activity))}" else "Hide from Friend Zone • Alerts stay active"
            }

            syncMuteUi = {
                setMuteSw(mutedNow)
                val mc = if (mutedNow) Color.parseColor("#F59E0B") else ACCENT_BLUE
                qMuteIv.setImageDrawable(FzGlyph(if (mutedNow) "bell_off" else "bell", mc))
                qMuteTv.text = if (mutedNow) "Unmute" else "Mute"
                muteRowIv.setImageDrawable(FzGlyph(if (mutedNow) "bell_off" else "bell", mc))
                muteRowSub.text = if (mutedNow) "Muted — silent message delivery" else "Alerts enabled for ${fresh.name}"
            }
            syncLockUi = {
                setLockSw(lockedNow)
                val lc = if (lockedNow) Color.parseColor("#8B5CF6") else ACCENT_BLUE
                qLockIv.setImageDrawable(FzGlyph(if (lockedNow) "lock" else "unlock", lc))
                qLockTv.text = if (lockedNow) "Locked" else "Lock"
                lockRowIv.setImageDrawable(FzGlyph(if (lockedNow) "lock" else "unlock", if (lockedNow) Color.parseColor("#8B5CF6") else GREEN))
                lockRowSub.text = if (lockedNow) "Protected with 4-digit PIN" else "Lock and hide this chat with a PIN"
            }

            // 7. DANGER ZONE CARD (Clear Chat / Block / Unfriend)
            pCol.addView(TextView(activity).apply {
                text = "DANGER ZONE"
                setTextColor(Color.parseColor("#EF4444")); textSize = 10.6f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.09f
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(4); bottomMargin = dp(7); marginStart = dp(6)
                }
            })
            val dangerCard = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(cardSurface); setStroke(dp(1), Color.parseColor("#33EF4444")) }
                elevation = dp(if (isLight) 2 else 1).toFloat()
                setPadding(dp(14), dp(6), dp(14), dp(6))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            fun addDangerRow(iconKind: String, title: String, showDiv: Boolean, onTap: () -> Unit) {
                if (showDiv) {
                    dangerCard.addView(View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                        setBackgroundColor(divCol)
                    })
                }
                val redCol = Color.parseColor("#EF4444")
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(12), 0, dp(12))
                    setOnClickListener { onTap() }
                    addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(13) }
                        setImageDrawable(FzGlyph(iconKind, redCol))
                    })
                    addView(TextView(activity).apply {
                        text = title; setTextColor(redCol); textSize = 14f; setTypeface(null, Typeface.BOLD)
                    })
                }
                springTap(row, 0.96f)
                dangerCard.addView(row)
            }
            addDangerRow("trash", "Clear Chat", false) {
                showGlassConfirmSheet("Clear All Chat?", "Remove all local chat messages with ${fresh.name}?", "Clear", Color.parseColor("#EF4444"), Color.WHITE) {
                    clearLocalChatWith(activity, friend.uid)
                    Toast.makeText(activity, "Chat cleared", Toast.LENGTH_SHORT).show()
                }
            }
            addDangerRow("block", "Block ${fresh.name}", true) {
                showGlassConfirmSheet("Block ${fresh.name}?", "Block ${fresh.name} and stop receiving messages?", "Block", Color.parseColor("#EF4444"), Color.WHITE) {
                    blockUser(activity, fresh) {
                        Toast.makeText(activity, "Blocked ${fresh.name}", Toast.LENGTH_SHORT).show()
                        pDlg.dismiss()
                        dlg.dismiss()
                    }
                }
            }
            addDangerRow("user_minus", "Unfriend ${fresh.name}", true) {
                showGlassConfirmSheet("Unfriend ${fresh.name}?", "Remove ${fresh.name} from your Friend Zone?", "Unfriend", Color.parseColor("#EF4444"), Color.WHITE) {
                    removeFriend(activity, fresh.uid) {
                        Toast.makeText(activity, "Removed ${fresh.name}", Toast.LENGTH_SHORT).show()
                        pDlg.dismiss()
                        dlg.dismiss()
                    }
                }
            }
            pCol.addView(dangerCard)

            pDlg.setContentView(pHost)
            pDlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                setWindowAnimations(0)
                setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                try {
                    val pBackCb = android.window.OnBackInvokedCallback { dismissSlideOut() }
                    pDlg.onBackInvokedDispatcher.registerOnBackInvokedCallback(
                        android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, pBackCb
                    )
                    pRoot.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                        override fun onViewAttachedToWindow(v: View) {}
                        override fun onViewDetachedFromWindow(v: View) {
                            try { pDlg.onBackInvokedDispatcher.unregisterOnBackInvokedCallback(pBackCb) } catch (_: Throwable) {}
                        }
                    })
                } catch (_: Throwable) {}
            }
            pRoot.translationX = screenW
            pScrim.alpha = 0f
            pDlg.show()
            pRoot.post {
                if (!pClosing && pDlg.isShowing) {
                    pScrim.animate().alpha(0.32f).setDuration(200L).start()
                    pRoot.animate()
                        .translationX(0f)
                        .setDuration(210L)
                        .setInterpolator(PathInterpolator(0.20f, 0.90f, 0.20f, 1.0f))
                        .start()
                }
            }
        }

        var isApplyingInputEmojis = false
        var suppressTypingWatcher = false
        var lastTypingPushMs = 0L
        var clearTypingTask: Runnable? = null
        var sendBtnBoosted = false
        etMsg.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                if (suppressTypingWatcher) return
                clearTypingTask?.let { mainHandler.removeCallbacks(it) }
                val hasTxt = !s.isNullOrBlank()
                (composerPill.background as? GradientDrawable)?.setStroke(
                    dp(1),
                    if (hasTxt) Color.parseColor("#663B82F6") else colHeaderStroke()
                )
                sendBtnBoosted = hasTxt
                val rawStr = s?.toString().orEmpty()
                val selIdx = etMsg.selectionStart.coerceIn(0, rawStr.length)
                val beforeCursor = rawStr.substring(0, selIdx)
                val lastWord = beforeCursor.substringAfterLast(' ').substringAfterLast('\n')
                val showAiPill = lastWord.startsWith("@") &&
                    !lastWord.equals("@novaai", ignoreCase = true) &&
                    "@novaai".startsWith(lastWord.lowercase(Locale.ENGLISH))
                aiMentionSuggestPill.visibility = if (showAiPill) View.VISIBLE else View.GONE

                if (hasTxt) {
                    val now = System.currentTimeMillis()
                    if (now - lastTypingPushMs > 2500L) {
                        lastTypingPushMs = now
                        setEphemeralTypingSignal(activity, friend.uid, true)
                    }
                    val clr = Runnable { setEphemeralTypingSignal(activity, friend.uid, false) }
                    clearTypingTask = clr
                    mainHandler.postDelayed(clr, 3600L)
                } else {
                    setEphemeralTypingSignal(activity, friend.uid, false)
                }
            }
            override fun afterTextChanged(s: Editable?) {
                if (s == null || isApplyingInputEmojis) return
                // Fast-path: skip span work if no emoji characters exist -> ZERO @NovaAI keyboard/IME glitch!
                if (!containsPossibleEmojiChar(s)) return
                isApplyingInputEmojis = true
                try {
                    applyCustomEmojisToEditable(activity, s, dp(24), dp(1)) {
                        val curEditable = etMsg.text
                        if (dlg.isShowing && curEditable != null && !isApplyingInputEmojis && containsPossibleEmojiChar(curEditable)) {
                            isApplyingInputEmojis = true
                            try { applyCustomEmojisToEditable(activity, curEditable, dp(24), dp(1)) } catch (_: Throwable) {} finally { isApplyingInputEmojis = false }
                        }
                    }
                } catch (_: Throwable) {
                } finally {
                    isApplyingInputEmojis = false
                }
            }
        })

        btnSend.setOnClickListener {
            val txt = etMsg.text.toString().trim()
            if (txt.isEmpty()) return@setOnClickListener
            val replyRef = activeReplyTarget
            val replyQuoteOnly = activeReplyCustomQuote
            if (replyRef != null || activeReplyCustomQuote != null) {
                setReplyTarget(null, openKeyboard = false)
            }
            if (aiMentionSuggestPill.visibility == View.VISIBLE) {
                aiMentionSuggestPill.visibility = View.GONE
            }
            suppressTypingWatcher = true
            try {
                etMsg.text?.clear()
                (composerPill.background as? GradientDrawable)?.setStroke(dp(1), colHeaderStroke())
                sendBtnBoosted = false
            } finally {
                suppressTypingWatcher = false
            }
            val sentMsg = sendDirectMessageToFriend(
                ctx = activity,
                friend = friend,
                text = txt,
                song = null,
                replyToId = replyRef?.id.orEmpty(),
                replyToSender = replyRef?.let { resolveReplySenderLabel(it) }.orEmpty(),
                replyToPreview = replyQuoteOnly ?: replyRef?.let { resolveReplyPreviewLine(it) }.orEmpty(),
                replyIsQuote = replyQuoteOnly != null,
                skipOpenChatNotify = true
            )
            // True O(1) direct bubble append + 144Hz GPU RenderThread glide!
            appendSentRowDirectO1(sentMsg)
            // Defer audio + typing-off signal 1 frame so tap frame stays 100% pure UI!
            rootFrame.post {
                playChatSoundFx(activity, isSend = true)
                setEphemeralTypingSignal(activity, friend.uid, false)
            }

            val aiQuery = NovaAiAssistant.extractNovaAiMentionQuery(txt)
            if (aiQuery != null && !aiIsThinkingInFriendChat) {
                aiIsThinkingInFriendChat = true
                syncTypingBanner()
                val recentHist = getLocalMessagesWith(activity, fKey).takeLast(8).map { m ->
                    val role = if (m.isAiReply || m.senderUid == "__nova_ai__") "assistant" else "user"
                    NovaAiChatTurn(role, m.text)
                }
                NovaAiAssistant.askAssistant(
                    context = activity,
                    userMessage = aiQuery,
                    history = recentHist,
                    attachedTrack = null
                ) { reply ->
                    aiIsThinkingInFriendChat = false
                    syncTypingBanner()
                    playChatSoundFx(activity, isSend = false)
                    sendAiReplyMessageInFriendChat(activity, friend, reply)
                    if (reply.action == "PLAY_SONG" && reply.songs.isNotEmpty()) {
                        handleChatSongToggle(reply.songs.first())
                    }
                }
            }
        }

        var typingDotsTick = 0
        val typingDotsAnim = object : Runnable {
            override fun run() {
                if (!dlg.isShowing || (!friendIsTypingLive && !aiIsThinkingInFriendChat)) return
                val dots = when (typingDotsTick++ % 3) { 0 -> "."; 1 -> ".."; else -> "..." }
                tvTypingLbl.text = if (aiIsThinkingInFriendChat) "Nova AI is thinking$dots" else "${friend.name} is typing$dots"
                mainHandler.postDelayed(this, 360L)
            }
        }
        val typingRef: DatabaseReference? = getChatTypingRef(chatKey, friend.uid)
        val typingListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val ts = (snapshot.value as? Number)?.toLong() ?: 0L
                val isTyping = ts > 0L && (System.currentTimeMillis() - ts) < 6500L
                mainHandler.post {
                    if (dlg.isShowing) {
                        friendIsTypingLive = isTyping
                        syncTypingBanner()
                        mainHandler.removeCallbacks(typingDotsAnim)
                        if (friendIsTypingLive || aiIsThinkingInFriendChat) mainHandler.post(typingDotsAnim)
                    }
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        val deferredNetSync = Runnable {
            if (!dlg.isShowing || activity.isFinishing || activity.isDestroyed) return@Runnable
            typingRef?.addValueEventListener(typingListener)
            markChatReadWith(activity, friend.uid)
            attachEphemeralChatBridgeListener(activity)
            forcePullChatInboxOnce(activity)
            observeFriendProfile(friend.uid)
            fetchFriendProfileOnce(friend.uid)
            pushMyProfileAndPresence(activity, force = true)
        }
        mainHandler.postDelayed(deferredNetSync, 220L)

        val profileLiveListener: (String) -> Unit = { updatedUid ->
            if (updatedUid == friend.uid || safeKey(updatedUid) == fKey) {
                mainHandler.post { refreshFriendHeaderStatus() }
            }
        }
        profileChangeListeners.add(profileLiveListener)

        val presenceHeartbeat = object : Runnable {
            override fun run() {
                if (!dlg.isShowing) return
                refreshFriendHeaderStatus()
                touchMyPresenceNow(activity)
                mainHandler.postDelayed(this, 25_000L)
            }
        }
        mainHandler.postDelayed(presenceHeartbeat, 25_000L)

        val mediaProgListener: (String, Int, String) -> Unit = { mid, pct, lbl ->
            renderedProgressRings[mid]?.let { (_, ring, tv) ->
                ring.progress = pct
                if (lbl.isNotBlank()) tv.text = lbl
            }
        }
        mediaProgressListeners.add(mediaProgListener)

        val fontSyncListener: (String, String) -> Unit = { changedKey, newFontKey ->
            if (changedKey == fKey && dlg.isShowing) {
                activeChatFontKey = newFontKey
                activeChatTypeface = resolveChatTypeface(activity, newFontKey)
                etMsg.typeface = activeChatTypeface
                hasCompletedInitialRender = false
                renderChatMessages(false)
            }
        }
        chatFontChangeListeners.add(fontSyncListener)

        fun applyChatScreenshotFlag(blocked: Boolean) {
            if (!dlg.isShowing) return
            if (blocked) dlg.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            else dlg.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        val ssSyncListener: (String, Boolean) -> Unit = { changedKey, blocked ->
            if (changedKey == fKey && dlg.isShowing) {
                applyChatScreenshotFlag(blocked)
            }
        }
        chatScreenshotListeners.add(ssSyncListener)

        val chatListener: (String) -> Unit = { changedKey ->
            if (changedKey == fKey) {
                if (isAppInForeground && (unreadChatCounts[fKey] ?: 0) > 0) {
                    markChatReadWith(activity, friend.uid)
                }
                renderChatMessages(true)
            }
        }
        activeChatRefreshListeners.add(chatListener)
        val statusTickListener: (String, String, Long, Long, Boolean) -> Unit = { changedKey, mid, delMs, rdMs, sent ->
            if (changedKey == fKey && dlg.isShowing) {
                renderedStatusIcons[mid]?.let { (ivStat, onBlue) ->
                    val fakeM = DirectChatMessage(id = mid, senderUid = myUid, text = "", tsMs = 0L, deliveredAtMs = delMs, readAtMs = rdMs, sentToCloud = sent)
                    val (icKind, icCol) = resolveCircleStatus(fakeM, onBlueBubble = onBlue)
                    val sTag = "${icKind}_$icCol"
                    if (ivStat.tag != sTag) {
                        ivStat.tag = sTag
                        ivStat.setImageDrawable(FzGlyph(icKind, icCol))
                    }
                }
            }
        }
        activeChatStatusListeners.add(statusTickListener)
        activeChatOnForegroundResume = {
            if (dlg.isShowing && isAppInForeground && activeOpenChatFriendUid == fKey) {
                markChatReadWith(activity, friend.uid)
                renderChatMessages(false)
            }
        }

        val screenWChat = activity.resources.displayMetrics.widthPixels.toFloat()
        val enterCurve = PathInterpolator(0.20f, 0.90f, 0.20f, 1.0f)
        val exitCurve = PathInterpolator(0.25f, 0.85f, 0.25f, 1.0f)
        var backInvokedCb: Any? = null

        fun closeChatSmoothly() {
            if (isClosingChat) return
            if (msgPopupBackdrop.visibility == View.VISIBLE) { closeMsgPopup(); return }
            if (menuBackdrop.visibility == View.VISIBLE) { closeMenu(); return }
            if (chatSearchActive) { exitChatSearchMode(); return }
            if (multiSelectActive) { exitMultiSelectMode(); return }
            if (emojiTrayOpen) { setEmojiTrayVisible(false); return }
            isClosingChat = true
            // Stop all live UI callbacks BEFORE sliding so ZERO redraws or keyboard relayouts stutter the exit!
            activeChatRefreshListeners.remove(chatListener)
            profileChangeListeners.remove(profileLiveListener)
            clearTypingTask?.let { mainHandler.removeCallbacks(it) }
            mainHandler.removeCallbacks(deferredNetSync)
            mainHandler.removeCallbacks(typingDotsAnim)
            mainHandler.removeCallbacks(presenceHeartbeat)
            try {
                val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.hideSoftInputFromWindow(etMsg.windowToken, 0)
            } catch (_: Throwable) {}

            scrimView.animate().cancel()
            rootFrame.animate().cancel()
            scrimView.animate().alpha(0f).setDuration(180L).start()
            rootFrame.animate()
                .translationX(screenWChat)
                .setDuration(190L)
                .setInterpolator(exitCurve)
                .withEndAction {
                    try { dlg.dismiss() } catch (_: Throwable) {}
                }
                .start()
        }
        closeChatAction = { closeChatSmoothly() }
        btnBack.setOnClickListener { closeChatSmoothly() }

        dlg.setOnDismissListener {
            pendingPreDrawScroll?.let { old ->
                try { if (msgCol.viewTreeObserver.isAlive) msgCol.viewTreeObserver.removeOnPreDrawListener(old) } catch (_: Throwable) {}
            }
            pendingPreDrawScroll = null
            activeScrollAnim?.cancel()
            activeOpenChatFriendUid = ""
            activeChatOnForegroundResume = null
            activeChatRefreshListeners.remove(chatListener)
            activeChatStatusListeners.remove(statusTickListener)
            activeQuoteFlashTask?.let { mainHandler.removeCallbacks(it) }
            activeQuoteFlashTask = null
            chatFontChangeListeners.remove(fontSyncListener)
            chatScreenshotListeners.remove(ssSyncListener)
            mediaProgressListeners.remove(mediaProgListener)
            searchDebounceTask?.let { mainHandler.removeCallbacks(it) }
            clearSearchHighlightTask?.let { mainHandler.removeCallbacks(it) }
            mainHandler.removeCallbacks(headerLoadingDotsRunnable)
            profileChangeListeners.remove(profileLiveListener)
            NovaMusicEngine.removeListener(fcMusicListener)
            clearTypingTask?.let { mainHandler.removeCallbacks(it) }
            mainHandler.removeCallbacks(deferredNetSync)
            mainHandler.removeCallbacks(typingDotsAnim)
            mainHandler.removeCallbacks(presenceHeartbeat)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                (backInvokedCb as? android.window.OnBackInvokedCallback)?.let { cb ->
                    try { dlg.onBackInvokedDispatcher.unregisterOnBackInvokedCallback(cb) } catch (_: Throwable) {}
                }
            }
            // Offload network/listener teardown off the dismiss frame so Friend Zone behind stays locked at 144Hz!
            ioExec.execute {
                try { setEphemeralTypingSignal(activity, friend.uid, false) } catch (_: Throwable) {}
                try { typingRef?.removeEventListener(typingListener) } catch (_: Throwable) {}
            }
            if (friendZonePendingRefresh) {
                mainHandler.postDelayed({
                    if (activeOpenChatFriendUid.isEmpty() && friendZonePendingRefresh) {
                        friendZonePendingRefresh = false
                        scheduleUiNotify()
                    }
                }, 130L)
            }
        }

        applyThemeChrome()
        dlg.setContentView(dialogHost)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            if (isChatScreenshotBlocked(activity, myUid, friend.uid)) {
                addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            setWindowAnimations(0)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                val cb = android.window.OnBackInvokedCallback { closeChatSmoothly() }
                backInvokedCb = cb
                dlg.onBackInvokedDispatcher.registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb
                )
            } catch (_: Throwable) {}
        }
        rootFrame.translationX = screenWChat
        scrimView.alpha = 0f
        dlg.show()
        // TRUE 0ms OPEN: Start 144Hz GPU slide-in IMMEDIATELY on frame 1; render 14 rows asynchronously so opening NEVER freezes 1-2s!
        rootFrame.post {
            if (!isClosingChat && dlg.isShowing) {
                scrimView.animate().alpha(0.32f).setDuration(185L).start()
                rootFrame.animate()
                    .translationX(0f)
                    .setDuration(195L)
                    .setInterpolator(enterCurve)
                    .start()
            }
        }
        if (isChatHydratedInMem(activity, fKey)) {
            rootFrame.postDelayed({
                if (dlg.isShowing && !isClosingChat && !activity.isFinishing && !activity.isDestroyed) {
                    renderChatMessages(true)
                }
            }, 18L)
        } else {
            ioExec.execute {
                getLocalMessagesWith(activity, fKey)
                mainHandler.post {
                    if (dlg.isShowing && !isClosingChat && !activity.isFinishing && !activity.isDestroyed) {
                        renderChatMessages(true)
                    }
                }
            }
        }
    }

    fun getPendingBadgeCount(): Int = incomingRequests.size + roomInvites.size + getTotalUnreadChatCount()

    fun handleBackPress(): Boolean {
        return try { overlayBackHandler?.invoke() == true } catch (_: Throwable) { false }
    }

    fun getFriendsList(): List<FriendProfile> {
        return friendUids.map { uid ->
            friendProfiles[uid] ?: FriendProfile(uid, "", "Friend", "", "Hindi", "Romantic", "", "", "", "", "", false, "", "", 0L)
        }.sortedWith(
            compareByDescending<FriendProfile> { it.isActivelyListening() }
                .thenByDescending { it.isRecentlyOnline() }
                .thenBy { it.name.lowercase(Locale.ENGLISH) }
        )
    }

    fun inviteFriendToSpecificRoom(
        ctx: Context,
        friend: FriendProfile,
        roomCode: String,
        roomName: String,
        onDone: (Boolean, String) -> Unit
    ) {
        pushRoomInvitePayload(ctx, friend, roomCode, roomName, onDone)
    }

    fun init(ctx: Context) {
        val app = ctx.applicationContext
        appCtx = app
        hydrateFriendsFromLocalCache(app)
        if (initialized) return
        initialized = true
        ensureInviteNotificationChannel(app)
        NovaMusicEngine.addListener(musicListener)
        ioExec.execute {
            ensureMyCodeRegistered(app)
            pushMyProfileAndPresence(app)
            prewarmTopVipEmojisAsync(app)
            attachRealtimeListeners(app)
            attachEphemeralChatBridgeListener(app)
            processPendingMediaDeletesAsync(app)
        }
    }

    fun refreshNow(ctx: Context) {
        val app = ctx.applicationContext
        appCtx = app
        ioExec.execute {
            ensureMyCodeRegistered(app)
            pushMyProfileAndPresence(app, force = true)
            val uid = resolveMyUid(app)
            if (!listenersAttached || listenersUid != uid) {
                attachRealtimeListeners(app)
            } else {
                forcePullMySocialStateOnce(app, uid)
            }
            attachEphemeralChatBridgeListener(app)
            forcePullChatInboxOnce(app)
            for (fUid in friendUids) fetchFriendProfileOnce(fUid)
            val allStoryUids = (friendUids.toList() + uid).distinct()
            NovaLiveHub.refreshStoriesForUids(app, allStoryUids) {
                scheduleUiNotify()
            }
        }
    }

    private fun detachRealtimeListeners() {
        for ((ref, lst) in activeFriendListeners.toList()) {
            try { ref.removeEventListener(lst) } catch (_: Throwable) {}
        }
        activeFriendListeners.clear()
        listenersAttached = false
        listenersUid = ""
    }

    // ================= 5-DIGIT UNIQUE USER ID =================

    private fun fPrefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun resolveMyUid(ctx: Context): String {
        val u = try { NovaCloudHub.getCurrentUser() } catch (_: Throwable) { null }
        val email = u?.email?.trim()?.lowercase(Locale.ENGLISH)
        if (!email.isNullOrBlank()) return safeKey(email)
        val sp = ctx.applicationContext.getSharedPreferences("novapulse_room_id_v1", Context.MODE_PRIVATE)
        val cached = sp.getString("anon_uid", null)
        if (!cached.isNullOrBlank()) return cached
        val gen = "u_${System.currentTimeMillis().toString(36)}"
        sp.edit().putString("anon_uid", gen).apply()
        return gen
    }

    fun getMyFriendCode(ctx: Context): String {
        val sp = fPrefs(ctx)
        val uid = resolveMyUid(ctx)
        val savedUid = sp.getString("code_owner_uid", "")
        val savedCode = sp.getString("my_5digit_code", "")
        if (savedUid == uid && !savedCode.isNullOrBlank() && savedCode.length == 5 && savedCode.all { it.isDigit() }) {
            return savedCode
        }
        val h = kotlin.math.abs(uid.hashCode())
        val code = (10000 + (h % 90000)).toString()
        sp.edit().putString("code_owner_uid", uid).putString("my_5digit_code", code).apply()
        return code
    }

    private fun resolveMyName(ctx: Context): String {
        val prefs = PrefsManager(ctx)
        val fromHelper = try { WidgetRefreshHelper.resolveFullUserName(ctx, prefs) } catch (_: Throwable) { "" }
        if (fromHelper.isNotBlank() && !fromHelper.equals("Student", true)) return fromHelper
        val u = try { NovaCloudHub.getCurrentUser() } catch (_: Throwable) { null }
        return u?.displayName?.takeIf { it.isNotBlank() }
            ?: u?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "Listener"
    }

    private fun resolveMyPhotoUrl(ctx: Context): String {
        try {
            val u = NovaCloudHub.getCurrentUser()
            val photoObj = u?.javaClass?.methods?.firstOrNull { it.name == "getPhotoUrl" }?.invoke(u)
            val s = photoObj?.toString().orEmpty()
            if (s.startsWith("http")) return s
        } catch (_: Throwable) {}
        return ""
    }

    private fun safeKey(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9_-]"), "_").take(48).ifBlank { "user" }

    // ================= DIRECT FIREBASE RTDB SDK HELPERS (ZERO REFLECTION, 100% R8-SAFE) =================

    private fun getRootRef(): DatabaseReference? {
        return try {
            FirebaseDatabase.getInstance().getReference("novapulse_friends_v1")
        } catch (_: Throwable) {
            null
        }
    }

    private fun child(parent: DatabaseReference?, key: String): DatabaseReference? = parent?.child(key)

    private fun setVal(ref: DatabaseReference?, value: Any?) {
        try { ref?.setValue(value) } catch (_: Throwable) {}
    }

    private fun removeVal(ref: DatabaseReference?) {
        try { ref?.removeValue() } catch (_: Throwable) {}
    }

    private fun singleListen(ref: DatabaseReference?, onError: (() -> Unit)? = null, onSnap: (DataSnapshot) -> Unit) {
        if (ref == null) {
            onError?.invoke()
            return
        }
        ref.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try { onSnap(snapshot) } catch (_: Throwable) { onError?.invoke() }
            }
            override fun onCancelled(error: DatabaseError) {
                try { onError?.invoke() } catch (_: Throwable) {}
            }
        })
    }

    private fun liveListen(ref: DatabaseReference?, trackForDetach: Boolean = true, onSnap: (DataSnapshot) -> Unit) {
        if (ref == null) return
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try { onSnap(snapshot) } catch (_: Throwable) {}
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        if (trackForDetach) {
            activeFriendListeners.add(ref to listener)
        }
    }

    private fun snapValue(snap: DataSnapshot?): Any? = snap?.value
    private fun snapChildren(snap: DataSnapshot?): Iterable<DataSnapshot>? = snap?.children
    private fun snapKey(snap: DataSnapshot?): String = snap?.key.orEmpty()

    private fun ensureMyCodeRegistered(ctx: Context) {
        val root = getRootRef() ?: return
        val uid = resolveMyUid(ctx)
        val initialCode = getMyFriendCode(ctx)
        val codeRef = root.child("codes").child(initialCode)
        singleListen(codeRef) { snap ->
            val owner = snap.value?.toString().orEmpty()
            if (owner.isBlank() || owner == uid) {
                codeRef.setValue(uid)
            } else {
                val fresh = (10000 + Random().nextInt(90000)).toString()
                fPrefs(ctx).edit().putString("code_owner_uid", uid).putString("my_5digit_code", fresh).apply()
                root.child("codes").child(fresh).setValue(uid)
                pushMyProfileAndPresence(ctx)
                scheduleUiNotify()
            }
        }
    }

    fun schedulePresencePush() {
        mainHandler.removeCallbacks(presencePushRunnable)
        mainHandler.postDelayed(presencePushRunnable, 850L)
    }

    fun pushMyProfileAndPresence(ctx: Context, force: Boolean = false) {
        val app = ctx.applicationContext
        ioExec.execute {
            val root = getRootRef() ?: return@execute
            val uid = resolveMyUid(app)
            val code = getMyFriendCode(app)
            val name = resolveMyName(app)
            val photo = resolveMyPhotoUrl(app)
            val lp = NovaSpotifyTasteEngine.getLanguageProfile(app)
            val mood = NovaSpotifyTasteEngine.moodLabel(NovaSpotifyTasteEngine.getActiveMoodCode(app))
            val topArts = NovaSpotifyTasteEngine.getTopArtists(app, 3)
                .joinToString(", ") { a -> a.split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercaseChar() } } }
            val trk = NovaMusicEngine.currentTrack
            val playing = NovaMusicEngine.isPlaying && trk != null
            val room = NovaLiveHub.getActiveRoom()

            val planTier = try { NovaPremiumSystem.getMusicPlan(app) } catch (_: Throwable) { "free" }
            val specialTag = try { NovaPremiumSystem.getUserSpecialTag(app) } catch (_: Throwable) { "" }

            val now = System.currentTimeMillis()
            val dedupKey = "$uid|$code|$name|$photo|${trk?.id}|$playing|${room?.code}|${lp.primaryLanguage}|$mood|$planTier|$specialTag"
            if (!force && dedupKey == lastPushedPresenceKey && (now - lastPushedPresenceAtMs) < 35_000L) return@execute
            lastPushedPresenceKey = dedupKey
            lastPushedPresenceAtMs = now

            val payload = HashMap<String, Any>().apply {
                put("uid", uid)
                put("friendCode", code)
                put("name", name)
                put("photoUrl", photo)
                put("primaryLang", lp.primaryLanguage)
                put("mood", mood)
                put("topArtists", topArts)
                put("nowPlayingId", if (trk != null && !trk.isLocal) trk.id else "")
                put("nowPlayingTitle", trk?.title ?: "")
                put("nowPlayingArtist", trk?.artist ?: "")
                put("nowPlayingArt", if (trk != null && !trk.isLocal) (trk.artworkUrl ?: "") else "")
                put("isPlaying", playing)
                put("roomCode", room?.code ?: "")
                put("roomName", room?.name ?: "")
                put("planTier", planTier)
                put("specialTag", specialTag)
                put("authUid", try { NovaCloudHub.getCurrentUser()?.uid.orEmpty() } catch (_: Throwable) { "" })
                put("lastSeenMs", System.currentTimeMillis())
                put("isOnline", true)
            }
            val atomic = HashMap<String, Any>().apply {
                put("users/$uid/profile", payload)
                put("codes/$code", uid)
            }
            root.updateChildren(atomic)
            if (onDisconnectArmedUid != uid) {
                onDisconnectArmedUid = uid
                try {
                    val pRef = root.child("users").child(uid).child("profile")
                    pRef.child("isOnline").onDisconnect().setValue(false)
                    pRef.child("isPlaying").onDisconnect().setValue(false)
                    pRef.child("roomCode").onDisconnect().setValue("")
                    pRef.child("roomName").onDisconnect().setValue("")
                } catch (_: Throwable) {}
            }
        }
    }

    private fun parseProfile(fallbackUid: String, map: Map<*, *>): FriendProfile {
        val canonicalUid = fallbackUid.takeIf { it.isNotBlank() } ?: map["uid"]?.toString().orEmpty()
        return FriendProfile(
            uid = canonicalUid,
            friendCode = map["friendCode"]?.toString().orEmpty(),
            name = map["name"]?.toString()?.takeIf { it.isNotBlank() } ?: "Listener",
            photoUrl = map["photoUrl"]?.toString().orEmpty(),
            primaryLang = map["primaryLang"]?.toString()?.takeIf { it.isNotBlank() } ?: "Hindi",
            mood = map["mood"]?.toString()?.takeIf { it.isNotBlank() } ?: "Romantic",
            topArtists = map["topArtists"]?.toString().orEmpty(),
            nowPlayingId = map["nowPlayingId"]?.toString().orEmpty(),
            nowPlayingTitle = map["nowPlayingTitle"]?.toString().orEmpty(),
            nowPlayingArtist = map["nowPlayingArtist"]?.toString().orEmpty(),
            nowPlayingArt = map["nowPlayingArt"]?.toString().orEmpty(),
            isPlaying = map["isPlaying"] as? Boolean ?: false,
            roomCode = map["roomCode"]?.toString().orEmpty(),
            roomName = map["roomName"]?.toString().orEmpty(),
            lastSeenMs = (map["lastSeenMs"] as? Number)?.toLong() ?: 0L,
            planTier = NovaPremiumSystem.normalizeTier(map["planTier"]?.toString()),
            specialTag = map["specialTag"]?.toString().orEmpty(),
            authUid = map["authUid"]?.toString().orEmpty(),
            isOnline = map["isOnline"] as? Boolean ?: true
        )
    }

    private fun applyIncomingRequestsSnap(ctx: Context, snap: DataSnapshot) {
        val now = System.currentTimeMillis()
        incomingRequests.clear()
        for (ch in snap.children) {
            val map = ch.value as? Map<*, *> ?: continue
            val fromUid = ch.key?.takeIf { it.isNotBlank() } ?: map["uid"]?.toString().orEmpty()
            if (fromUid.isNotBlank() && !blockedUsers.containsKey(fromUid) && !friendUids.contains(fromUid)) {
                val item = FriendRequestItem(
                    uid = fromUid,
                    code = map["code"]?.toString().orEmpty(),
                    name = map["name"]?.toString()?.takeIf { it.isNotBlank() } ?: "Listener",
                    photoUrl = map["photoUrl"]?.toString().orEmpty(),
                    ts = (map["ts"] as? Number)?.toLong() ?: 0L
                )
                incomingRequests[fromUid] = item
                if (notifiedFriendReqIds.add(fromUid) && item.ts > 0L && (now - item.ts) < 10L * 60_000L) {
                    postFriendRequestNotification(ctx, item)
                }
            }
        }
        scheduleUiNotify()
    }

    private fun applySentRequestsSnap(snap: DataSnapshot) {
        sentRequests.clear()
        for (ch in snap.children) {
            val map = ch.value as? Map<*, *> ?: continue
            val toUid = ch.key?.takeIf { it.isNotBlank() } ?: map["uid"]?.toString().orEmpty()
            if (toUid.isNotBlank() && !friendUids.contains(toUid)) {
                sentRequests[toUid] = FriendRequestItem(
                    uid = toUid,
                    code = map["code"]?.toString().orEmpty(),
                    name = map["name"]?.toString()?.takeIf { it.isNotBlank() } ?: "Listener",
                    photoUrl = map["photoUrl"]?.toString().orEmpty(),
                    ts = (map["ts"] as? Number)?.toLong() ?: 0L
                )
            }
        }
        scheduleUiNotify()
    }

    private fun forcePullMySocialStateOnce(ctx: Context, myUid: String) {
        val myNode = getRootRef()?.child("users")?.child(myUid) ?: return
        singleListen(myNode.child("incomingRequests")) { applyIncomingRequestsSnap(ctx, it) }
        singleListen(myNode.child("sentRequests")) { applySentRequestsSnap(it) }
        singleListen(myNode.child("friends")) { snap ->
            val freshUids = HashSet<String>()
            for (ch in snap.children) {
                val fUid = ch.key.orEmpty()
                if (fUid.isNotBlank() && fUid != myUid) freshUids.add(fUid)
            }
            friendUids.clear()
            friendUids.addAll(freshUids)
            for (fUid in freshUids) observeFriendProfile(fUid)
            scheduleUiNotify()
        }
    }

    private fun postFriendRequestNotification(ctx: Context, req: FriendRequestItem) {
        try {
            ensureInviteNotificationChannel(ctx)
            val intent = Intent(ctx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_friend_zone", true)
            }
            val pi = PendingIntent.getActivity(
                ctx,
                (req.uid.hashCode() and 0x7FFF) + 400,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(ctx, INVITE_CHANNEL_ID)
            } else {
                @Suppress("DEPRECATION") Notification.Builder(ctx)
            }
            val n = builder
                .setSmallIcon(R.drawable.ic_clock)
                .setContentTitle("New Friend Request")
                .setContentText("${req.name} (ID ${req.code}) wants to connect in Friend Zone")
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify((req.uid.hashCode() and 0x7FFF) + 8200, n)
        } catch (_: Throwable) {}
    }

    private fun attachRealtimeListeners(ctx: Context) {
        val myUid = resolveMyUid(ctx)
        if (listenersAttached && listenersUid == myUid) return
        val root = getRootRef() ?: return
        detachRealtimeListeners()
        listenersAttached = true
        listenersUid = myUid
        val myNode = root.child("users").child(myUid)
        try { myNode.keepSynced(true) } catch (_: Throwable) {}

        liveListen(myNode.child("friends")) { snap ->
            val freshUids = HashSet<String>()
            for (ch in snap.children) {
                val fUid = ch.key.orEmpty()
                if (fUid.isNotBlank() && fUid != myUid) freshUids.add(fUid)
            }
            friendUids.clear()
            friendUids.addAll(freshUids)
            for (oldKey in friendProfiles.keys.toList()) {
                if (oldKey !in freshUids) friendProfiles.remove(oldKey)
            }
            for (fUid in freshUids) {
                incomingRequests.remove(fUid)
                sentRequests.remove(fUid)
                observeFriendProfile(fUid)
            }
            saveFriendsToLocalCacheAsync(ctx)
            scheduleUiNotify()
        }

        liveListen(myNode.child("incomingRequests")) { snap ->
            applyIncomingRequestsSnap(ctx, snap)
        }

        liveListen(myNode.child("sentRequests")) { snap ->
            applySentRequestsSnap(snap)
        }

        liveListen(myNode.child("roomInvites")) { snap ->
            val now = System.currentTimeMillis()
            roomInvites.clear()
            for (ch in snap.children) {
                val map = ch.value as? Map<*, *> ?: continue
                val invId = map["id"]?.toString()?.takeIf { it.isNotBlank() } ?: ch.key.orEmpty()
                val ts = (map["ts"] as? Number)?.toLong() ?: 0L
                val rCode = map["roomCode"]?.toString().orEmpty()
                if (invId.isBlank() || rCode.isBlank()) continue
                if (ts > 0L && (now - ts) > 30L * 60_000L) {
                    myNode.child("roomInvites").child(invId).removeValue()
                    continue
                }
                val item = RoomInviteItem(
                    id = invId,
                    fromUid = map["fromUid"]?.toString().orEmpty(),
                    fromName = map["fromName"]?.toString()?.takeIf { it.isNotBlank() } ?: "Friend",
                    fromCode = map["fromCode"]?.toString().orEmpty(),
                    roomCode = rCode,
                    roomName = map["roomName"]?.toString()?.takeIf { it.isNotBlank() } ?: "Music Room",
                    ts = ts
                )
                roomInvites[invId] = item
                if (notifiedInviteIds.add(invId) && (now - ts) < 8L * 60_000L) {
                    postRoomInviteNotification(ctx, item)
                }
            }
            scheduleUiNotify()
        }

        liveListen(myNode.child("blockedUsers")) { snap ->
            blockedUsers.clear()
            for (ch in snap.children) {
                val bUid = ch.key.orEmpty()
                val map = ch.value as? Map<*, *>
                if (bUid.isNotBlank()) {
                    blockedUsers[bUid] = BlockedUserItem(
                        uid = bUid,
                        code = map?.get("code")?.toString().orEmpty(),
                        name = map?.get("name")?.toString()?.takeIf { it.isNotBlank() } ?: "User",
                        ts = (map?.get("ts") as? Number)?.toLong() ?: 0L
                    )
                    incomingRequests.remove(bUid)
                }
            }
            scheduleUiNotify()
        }
    }

    private fun observeFriendProfile(friendUid: String) {
        if (!observedFriendProfiles.add(friendUid)) return
        val root = getRootRef() ?: return
        val pRef = root.child("users").child(friendUid).child("profile")
        liveListen(pRef) { snap ->
            val map = snap.value as? Map<*, *> ?: return@liveListen
            friendProfiles[friendUid] = parseProfile(friendUid, map)
            appCtx?.let { saveFriendsToLocalCacheAsync(it) }
            for (pl in profileChangeListeners) { try { pl.invoke(friendUid) } catch (_: Throwable) {} }
            scheduleUiNotify()
        }
    }

    private fun fetchFriendProfileOnce(friendUid: String) {
        val root = getRootRef() ?: return
        singleListen(root.child("users").child(friendUid).child("profile")) { snap ->
            val map = snap.value as? Map<*, *> ?: return@singleListen
            friendProfiles[friendUid] = parseProfile(friendUid, map)
            appCtx?.let { saveFriendsToLocalCacheAsync(it) }
            for (pl in profileChangeListeners) { try { pl.invoke(friendUid) } catch (_: Throwable) {} }
            scheduleUiNotify()
        }
    }

    // ================= FAST LIVE USER SEARCH (BY 5-DIGIT ID OR NAME) =================

    private fun filterProfiles(list: List<FriendProfile>, rawQuery: String, myUid: String): List<FriendProfile> {
        val q = rawQuery.trim().lowercase(Locale.ENGLISH)
        if (q.isEmpty()) return emptyList()
        val qDigits = q.filter { it.isDigit() }
        return list.filter { p ->
            !blockedUsers.containsKey(p.uid) && (
                p.name.lowercase(Locale.ENGLISH).contains(q) ||
                    (qDigits.isNotEmpty() && p.friendCode.contains(qDigits)) ||
                    p.uid.lowercase(Locale.ENGLISH).contains(q)
                )
        }.sortedWith(
            compareByDescending<FriendProfile> { it.friendCode == qDigits && qDigits.length == 5 }
                .thenByDescending { it.name.equals(q, ignoreCase = true) }
                .thenByDescending { it.name.lowercase(Locale.ENGLISH).startsWith(q) }
                .thenBy { it.uid == myUid }
                .thenByDescending { it.isRecentlyOnline() }
                .thenBy { it.name.lowercase(Locale.ENGLISH) }
        ).take(20)
    }

    fun searchUsersDirectory(
        ctx: Context,
        rawQuery: String,
        forceRefresh: Boolean = false,
        onResult: (List<FriendProfile>, String?) -> Unit
    ) {
        val q = rawQuery.trim()
        if (q.isEmpty()) {
            onResult(emptyList(), null)
            return
        }
        val root = getRootRef()
        if (root == null) {
            onResult(emptyList(), "Network unavailable")
            return
        }
        val myUid = resolveMyUid(ctx)
        val digitsOnly = q.filter { it.isDigit() }
        val isExactCode = digitsOnly.length == 5 && q.all { it.isDigit() }

        val cacheValid = !forceRefresh && directoryCache.isNotEmpty() &&
            (System.currentTimeMillis() - directoryCacheTs) < DIRECTORY_CACHE_TTL_MS
        if (cacheValid) {
            val hits = filterProfiles(directoryCache, q, myUid)
            if (hits.isNotEmpty() || !isExactCode) {
                onResult(hits, null)
                return
            }
        }

        if (isExactCode) {
            singleListen(
                root.child("codes").child(digitsOnly),
                onError = { mainHandler.post { onResult(emptyList(), "Could not search right now") } }
            ) { snap ->
                val targetUid = snap.value?.toString().orEmpty()
                if (targetUid.isBlank()) {
                    fetchDirectoryAndFilter(root, q, myUid, onResult)
                    return@singleListen
                }
                singleListen(
                    root.child("users").child(targetUid).child("profile"),
                    onError = { mainHandler.post { onResult(emptyList(), "Could not load profile") } }
                ) { pSnap ->
                    val pMap = pSnap.value as? Map<*, *>
                    if (pMap != null) {
                        val prof = parseProfile(targetUid, pMap)
                        mainHandler.post { onResult(listOf(prof), null) }
                    } else {
                        val placeholder = FriendProfile(
                            uid = targetUid,
                            friendCode = digitsOnly,
                            name = "Listener #$digitsOnly",
                            photoUrl = "",
                            primaryLang = "Hindi",
                            mood = "Romantic",
                            topArtists = "",
                            nowPlayingId = "",
                            nowPlayingTitle = "",
                            nowPlayingArtist = "",
                            nowPlayingArt = "",
                            isPlaying = false,
                            roomCode = "",
                            roomName = "",
                            lastSeenMs = 0L
                        )
                        mainHandler.post { onResult(listOf(placeholder), null) }
                    }
                }
            }
        } else {
            fetchDirectoryAndFilter(root, q, myUid, onResult)
        }
    }

    private fun fetchDirectoryAndFilter(
        root: DatabaseReference,
        q: String,
        myUid: String,
        onResult: (List<FriendProfile>, String?) -> Unit
    ) {
        singleListen(
            root.child("users"),
            onError = { mainHandler.post { onResult(emptyList(), "Could not load users list") } }
        ) { snap ->
            val fresh = ArrayList<FriendProfile>()
            for (userNode in snap.children) {
                val uid = userNode.key.orEmpty()
                val uMap = userNode.value as? Map<*, *> ?: continue
                val pMap = uMap["profile"] as? Map<*, *> ?: continue
                if (uid.isNotBlank()) fresh.add(parseProfile(uid, pMap))
            }
            directoryCache = fresh
            directoryCacheTs = System.currentTimeMillis()
            val hits = filterProfiles(fresh, q, myUid)
            mainHandler.post { onResult(hits, null) }
        }
    }

    // ================= FRIEND ACTIONS (ATOMIC RTDB WRITES + REAL SUCCESS/FAILURE CALLBACKS) =================

    fun sendFriendRequestToProfile(ctx: Context, target: FriendProfile, onDone: (Boolean, String) -> Unit) {
        val app = ctx.applicationContext
        val myUid = resolveMyUid(app)
        val myCode = getMyFriendCode(app)
        if (target.uid == myUid || (target.friendCode.isNotBlank() && target.friendCode == myCode)) {
            onDone(false, "That is your own User ID")
            return
        }
        if (blockedUsers.containsKey(target.uid)) {
            onDone(false, "You blocked ${target.name} — unblock them first")
            return
        }
        if (friendUids.contains(target.uid)) {
            onDone(false, "Already in your Friend Zone")
            return
        }
        val existingIncoming = incomingRequests[target.uid]
        if (existingIncoming != null) {
            acceptFriendRequest(app, existingIncoming) { msg -> onDone(true, msg) }
            return
        }
        if (sentRequests.containsKey(target.uid)) {
            onDone(false, "Request already pending")
            return
        }
        val root = getRootRef()
        if (root == null) {
            onDone(false, "Network unavailable")
            return
        }

        pushMyProfileAndPresence(app)
        if (!listenersAttached || listenersUid != myUid) attachRealtimeListeners(app)

        fun dispatchAtomicWrite(resolvedTargetUid: String) {
            if (resolvedTargetUid.isBlank() || resolvedTargetUid == myUid) {
                mainHandler.post { onDone(false, "Invalid target user") }
                return
            }
            val now = System.currentTimeMillis()
            val myReqPayload = HashMap<String, Any>().apply {
                put("uid", myUid)
                put("code", myCode)
                put("name", resolveMyName(app))
                put("photoUrl", resolveMyPhotoUrl(app))
                put("ts", now)
            }
            val sentPayload = HashMap<String, Any>().apply {
                put("uid", resolvedTargetUid)
                put("code", target.friendCode)
                put("name", target.name)
                put("photoUrl", target.photoUrl)
                put("ts", now)
            }
            sentRequests[resolvedTargetUid] = FriendRequestItem(resolvedTargetUid, target.friendCode, target.name, target.photoUrl, now)
            scheduleUiNotify()

            val atomicUpdates = hashMapOf<String, Any>(
                "users/$resolvedTargetUid/incomingRequests/$myUid" to myReqPayload,
                "users/$myUid/sentRequests/$resolvedTargetUid" to sentPayload
            )
            root.updateChildren(atomicUpdates)
                .addOnSuccessListener {
                    mainHandler.post { onDone(true, "Friend request sent to ${target.name}!") }
                }
                .addOnFailureListener { err ->
                    sentRequests.remove(resolvedTargetUid)
                    scheduleUiNotify()
                    mainHandler.post { onDone(false, "Request failed: ${err.message ?: "Check internet / DB rules"}") }
                }
        }

        val cleanCode = target.friendCode.filter { it.isDigit() }
        if (cleanCode.length == 5) {
            singleListen(
                root.child("codes").child(cleanCode),
                onError = { dispatchAtomicWrite(target.uid) }
            ) { snap ->
                val canonical = snap.value?.toString()?.takeIf { it.isNotBlank() } ?: target.uid
                dispatchAtomicWrite(canonical)
            }
        } else {
            dispatchAtomicWrite(target.uid)
        }
    }

    fun sendFriendRequestByCode(ctx: Context, rawCode: String, onDone: (Boolean, String) -> Unit) {
        val code = rawCode.filter { it.isDigit() }
        if (code.length != 5) {
            onDone(false, "Enter a valid 5-digit User ID")
            return
        }
        searchUsersDirectory(ctx, code, forceRefresh = true) { hits, err ->
            if (err != null) {
                onDone(false, err)
            } else {
                val match = hits.firstOrNull { it.friendCode == code } ?: hits.firstOrNull()
                if (match == null) onDone(false, "No user found with ID $code")
                else sendFriendRequestToProfile(ctx, match, onDone)
            }
        }
    }

    fun acceptFriendRequest(ctx: Context, req: FriendRequestItem, onDone: (String) -> Unit) {
        val root = getRootRef() ?: return
        val myUid = resolveMyUid(ctx)
        incomingRequests.remove(req.uid)
        sentRequests.remove(req.uid)
        friendUids.add(req.uid)
        saveFriendsToLocalCacheAsync(ctx)
        scheduleUiNotify()

        val updates = hashMapOf<String, Any?>(
            "users/$myUid/friends/${req.uid}" to true,
            "users/${req.uid}/friends/$myUid" to true,
            "users/$myUid/incomingRequests/${req.uid}" to null,
            "users/${req.uid}/sentRequests/$myUid" to null,
            "users/$myUid/sentRequests/${req.uid}" to null,
            "users/${req.uid}/incomingRequests/$myUid" to null
        )
        root.updateChildren(updates)
            .addOnSuccessListener {
                observeFriendProfile(req.uid)
                fetchFriendProfileOnce(req.uid)
                mainHandler.post { onDone("${req.name} added to Friend Zone!") }
            }
            .addOnFailureListener { err ->
                mainHandler.post { onDone("Accept failed: ${err.message ?: "Network error"}") }
            }
    }

    fun declineFriendRequest(ctx: Context, req: FriendRequestItem) {
        val root = getRootRef() ?: return
        val myUid = resolveMyUid(ctx)
        incomingRequests.remove(req.uid)
        scheduleUiNotify()
        val updates = hashMapOf<String, Any?>(
            "users/$myUid/incomingRequests/${req.uid}" to null,
            "users/${req.uid}/sentRequests/$myUid" to null
        )
        root.updateChildren(updates)
    }

    fun cancelSentRequest(ctx: Context, req: FriendRequestItem) {
        val root = getRootRef() ?: return
        val myUid = resolveMyUid(ctx)
        sentRequests.remove(req.uid)
        scheduleUiNotify()
        val updates = hashMapOf<String, Any?>(
            "users/$myUid/sentRequests/${req.uid}" to null,
            "users/${req.uid}/incomingRequests/$myUid" to null
        )
        root.updateChildren(updates)
    }

    fun removeFriend(ctx: Context, friendUid: String, onDone: () -> Unit) {
        val root = getRootRef() ?: return
        val myUid = resolveMyUid(ctx)
        friendUids.remove(friendUid)
        friendProfiles.remove(friendUid)
        saveFriendsToLocalCacheAsync(ctx)
        scheduleUiNotify()
        val updates = hashMapOf<String, Any?>(
            "users/$myUid/friends/$friendUid" to null,
            "users/$friendUid/friends/$myUid" to null
        )
        root.updateChildren(updates).addOnCompleteListener { mainHandler.post { onDone() } }
    }

    fun blockUser(ctx: Context, target: FriendProfile, onDone: () -> Unit) {
        val root = getRootRef() ?: return
        val myUid = resolveMyUid(ctx)
        val now = System.currentTimeMillis()
        friendUids.remove(target.uid)
        friendProfiles.remove(target.uid)
        incomingRequests.remove(target.uid)
        sentRequests.remove(target.uid)
        blockedUsers[target.uid] = BlockedUserItem(target.uid, target.friendCode, target.name, now)
        saveFriendsToLocalCacheAsync(ctx)
        scheduleUiNotify()
        val payload = hashMapOf<String, Any>(
            "uid" to target.uid,
            "code" to target.friendCode,
            "name" to target.name,
            "ts" to now
        )
        val updates = hashMapOf<String, Any?>(
            "users/$myUid/friends/${target.uid}" to null,
            "users/${target.uid}/friends/$myUid" to null,
            "users/$myUid/incomingRequests/${target.uid}" to null,
            "users/$myUid/sentRequests/${target.uid}" to null,
            "users/${target.uid}/sentRequests/$myUid" to null,
            "users/${target.uid}/incomingRequests/$myUid" to null,
            "users/$myUid/blockedUsers/${target.uid}" to payload
        )
        root.updateChildren(updates).addOnCompleteListener { mainHandler.post { onDone() } }
    }

    fun unblockUser(ctx: Context, targetUid: String, onDone: () -> Unit = {}) {
        val root = getRootRef() ?: return
        val myUid = resolveMyUid(ctx)
        blockedUsers.remove(targetUid)
        scheduleUiNotify()
        root.child("users").child(myUid).child("blockedUsers").child(targetUid)
            .removeValue()
            .addOnCompleteListener { mainHandler.post { onDone() } }
    }

    fun dismissRoomInvite(ctx: Context, inviteId: String) {
        roomInvites.remove(inviteId)
        val root = getRootRef() ?: return
        val myUid = resolveMyUid(ctx)
        ioExec.execute {
            removeVal(child(child(child(child(root, "users"), myUid), "roomInvites"), inviteId))
        }
        scheduleUiNotify()
    }

    fun inviteFriendToRoom(ctx: Context, friend: FriendProfile, onDone: (Boolean, String) -> Unit) {
        val existingRoom = NovaLiveHub.getActiveRoom()
        if (existingRoom != null) {
            pushRoomInvitePayload(ctx, friend, existingRoom.code, existingRoom.name, onDone)
        } else {
            NovaLiveHub.createInstantRoom(ctx) { newRoom ->
                schedulePresencePush()
                pushRoomInvitePayload(ctx, friend, newRoom.code, newRoom.name, onDone)
            }
        }
    }

    private fun pushRoomInvitePayload(
        ctx: Context,
        friend: FriendProfile,
        roomCode: String,
        roomName: String,
        onDone: (Boolean, String) -> Unit
    ) {
        val root = getRootRef()
        if (root == null) {
            onDone(false, "Could not send invite")
            return
        }
        val myUid = resolveMyUid(ctx)
        val myCode = getMyFriendCode(ctx)
        val myName = resolveMyName(ctx)
        val invId = "inv_${myUid.take(10)}_${System.currentTimeMillis()}"
        val payload = HashMap<String, Any>().apply {
            put("id", invId)
            put("fromUid", myUid)
            put("fromName", myName)
            put("fromCode", myCode)
            put("roomCode", roomCode)
            put("roomName", roomName)
            put("ts", System.currentTimeMillis())
        }
        ioExec.execute {
            setVal(child(child(child(child(root, "users"), friend.uid), "roomInvites"), invId), payload)
            mainHandler.post {
                sendDirectMessageToFriend(
                    ctx = ctx,
                    friend = friend,
                    text = "",
                    song = null,
                    roomInviteCode = roomCode,
                    roomInviteName = roomName
                )
                onDone(true, "Room invite sent to ${friend.name}")
            }
        }
    }

    // ================= ROOM INVITE SYSTEM NOTIFICATION =================

    private fun ensureInviteNotificationChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(INVITE_CHANNEL_ID) == null) {
                    val ch = NotificationChannel(
                        INVITE_CHANNEL_ID,
                        "Music Room Invites",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Instant room invites from friends in NovaMusic"
                    }
                    nm.createNotificationChannel(ch)
                }
            } catch (_: Throwable) {}
        }
    }

    @Suppress("DEPRECATION")
    private fun postRoomInviteNotification(ctx: Context, invite: RoomInviteItem) {
        try {
            ensureInviteNotificationChannel(ctx)
            val joinIntent = Intent(ctx, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse("novapulse://room?room=${invite.roomCode}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
            val pi = PendingIntent.getActivity(ctx, invite.id.hashCode(), joinIntent, flags)

            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(ctx, INVITE_CHANNEL_ID)
            } else {
                Notification.Builder(ctx)
            }
            val notif = builder
                .setSmallIcon(R.drawable.ic_app_logo)
                .setContentTitle("Room Invite from ${invite.fromName}")
                .setContentText("Tap to join \"${invite.roomName}\" and listen together")
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()

            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(7700 + (kotlin.math.abs(invite.id.hashCode()) % 200), notif)
        } catch (_: Throwable) {}
    }

    // ================= VVIP FRIEND ZONE OVERLAY UI (DRAGGABLE SHEETS + SEARCH-FIRST + COPY ID!) =================

    fun buildFriendZoneOverlay(
        activity: Activity,
        parentFrame: FrameLayout,
        topInsetPx: Int,
        onJoinRoomCode: (String) -> Unit,
        onPlayFriendSong: (FriendProfile) -> Unit,
        onClose: () -> Unit
    ): Pair<FrameLayout, () -> Unit> {
        hydrateFriendsFromLocalCache(activity)
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val screenH = activity.resources.displayMetrics.heightPixels

        val SOLID_BG = Color.parseColor("#0B0C10")
        val SOLID_CARD = Color.parseColor("#15171E")
        val SOLID_CARD_2 = Color.parseColor("#1E212B")
        val GLASS_TOP = Color.parseColor("#F5191D29")
        val GLASS_BOT = Color.parseColor("#F810121A")
        val GREEN = Color.parseColor("#1ED760")
        val SKY = Color.parseColor("#7DD3FC")
        val AMBER = Color.parseColor("#FDE047")
        val SUB = Color.parseColor("#9DA3B4")

        fun glyph(kind: String, tint: Int) = FzGlyph(kind, tint)

        val circleOut = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) { outline.setOval(0, 0, view.width, view.height) }
        }
        fun roundOut(rDp: Int) = object : ViewOutlineProvider() {
            val r = dp(rDp).toFloat()
            override fun getOutline(view: View, outline: Outline) { outline.setRoundRect(0, 0, view.width, view.height, r) }
        }

        // Pure GPU scale spring (zero .alpha() offscreen FBO lag!)
        @SuppressLint("ClickableViewAccessibility")
        fun spring(v: View, down: Float = 0.93f) {
            v.setOnTouchListener { t, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        t.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        t.animate().cancel()
                        t.animate().scaleX(down).scaleY(down).setDuration(68L).setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        t.animate().cancel()
                        t.animate().scaleX(1f).scaleY(1f).setDuration(175L).setInterpolator(OvershootInterpolator(1.75f)).start()
                    }
                }
                false
            }
        }

        fun showFriendZoneGlassConfirm(
            title: String,
            subtitle: String,
            confirmLabel: String,
            confirmBg: Int,
            onConfirm: () -> Unit
        ) {
            val cDlg = Dialog(activity)
            cDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#FA171D2C"), Color.parseColor("#FC0B0E17"))
                ).apply {
                    cornerRadius = dp(22).toFloat()
                    setStroke(dp(1), Color.parseColor("#4AD4AF37"))
                }
                setPadding(dp(18), dp(16), dp(18), dp(16))
            }
            card.addView(TextView(activity).apply { text = title; setTextColor(Color.WHITE); textSize = 16.5f; setTypeface(null, Typeface.BOLD) })
            card.addView(TextView(activity).apply { text = subtitle; setTextColor(SUB); textSize = 12.6f; setPadding(0, dp(6), 0, dp(16)) })
            val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            val btnCan = TextView(activity).apply {
                text = "Cancel"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#1DFFFFFF")); setStroke(dp(1), Color.parseColor("#2AFFFFFF")) }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                setOnClickListener { cDlg.dismiss() }
            }
            val btnOk = TextView(activity).apply {
                text = confirmLabel; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(confirmBg) }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { cDlg.dismiss(); onConfirm() }
            }
            spring(btnCan, 0.94f); spring(btnOk, 0.94f)
            row.addView(btnCan); row.addView(btnOk)
            card.addView(row)
            cDlg.setContentView(card)
            cDlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setGravity(Gravity.CENTER)
                setLayout((activity.resources.displayMetrics.widthPixels * 0.84f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
                setDimAmount(0.65f)
            }
            cDlg.show()
        }

        fun hideKeyboard() {
            try {
                val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return
                val target = activity.currentFocus ?: parentFrame
                target.clearFocus()
                imm.hideSoftInputFromWindow(target.windowToken, 0)
            } catch (_: Throwable) {}
        }

        // Universal 1-Tap Copy User ID Chip with crisp green checkmark swap!
        fun makeCopyableIdChip(code: String, prefix: String = "ID • ", compact: Boolean = false): LinearLayout {
            val cleanCode = code.trim()
            val chipBg = GradientDrawable().apply {
                cornerRadius = dp(if (compact) 8 else 11).toFloat()
                setColor(SOLID_CARD_2)
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            val tvId = TextView(activity).apply {
                text = "$prefix${cleanCode.ifBlank { "-----" }}"
                setTextColor(Color.parseColor("#E2E8F0"))
                textSize = if (compact) 10.2f else 11.2f
                setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val ivCopy = ImageView(activity).apply {
                val sz = dp(if (compact) 11 else 13)
                layoutParams = LinearLayout.LayoutParams(sz, sz).apply { marginStart = dp(5) }
                setImageDrawable(glyph("copy", GREEN))
            }
            var resetTask: Runnable? = null
            return LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = chipBg
                setPadding(dp(if (compact) 7 else 9), dp(if (compact) 3 else 5), dp(if (compact) 7 else 8), dp(if (compact) 3 else 5))
                addView(tvId)
                addView(ivCopy)
                setOnClickListener {
                    if (cleanCode.isBlank()) {
                        Toast.makeText(activity, "ID not available yet", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("NovaMusic User ID", cleanCode))
                    Toast.makeText(activity, "Copied ID: $cleanCode", Toast.LENGTH_SHORT).show()
                    resetTask?.let { r -> mainHandler.removeCallbacks(r) }
                    chipBg.setColor(Color.parseColor("#2A1ED760"))
                    chipBg.setStroke(dp(1), GREEN)
                    tvId.text = "Copied!"
                    tvId.setTextColor(GREEN)
                    ivCopy.setImageDrawable(glyph("check", GREEN))
                    val r = Runnable {
                        chipBg.setColor(SOLID_CARD_2)
                        chipBg.setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                        tvId.text = "$prefix$cleanCode"
                        tvId.setTextColor(Color.parseColor("#E2E8F0"))
                        ivCopy.setImageDrawable(glyph("copy", GREEN))
                    }
                    resetTask = r
                    mainHandler.postDelayed(r, 1250L)
                }
                spring(this, 0.91f)
            }
        }

        // Physical Draggable Sheet Touch Binder (pull UP to expand, pull DOWN to dismiss!)
        @SuppressLint("ClickableViewAccessibility")
        fun attachSheetDrag(
            dragTarget: View,
            pillBar: View,
            sheetView: ViewGroup,
            expandable: Boolean,
            minH: Int,
            baseH: Int,
            maxH: Int,
            onDismiss: () -> Unit
        ) {
            var startRawY = 0f
            var startH = baseH
            var downMs = 0L

            dragTarget.setOnTouchListener { v, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        startRawY = ev.rawY
                        startH = sheetView.height.coerceAtLeast(minH)
                        downMs = System.currentTimeMillis()
                        sheetView.animate().cancel()
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        pillBar.animate().scaleX(1.28f).setDuration(90L).start()
                        (pillBar.background as? GradientDrawable)?.setColor(GREEN)
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dy = ev.rawY - startRawY
                        if (expandable) {
                            if (dy < 0f || startH > baseH) {
                                val nextH = (startH - dy.toInt()).coerceIn(minH, maxH)
                                if (startH - dy.toInt() < minH) {
                                    sheetView.layoutParams = (sheetView.layoutParams as FrameLayout.LayoutParams).apply { height = minH }
                                    sheetView.translationY = (minH - (startH - dy)).coerceAtLeast(0f)
                                } else {
                                    sheetView.translationY = 0f
                                    sheetView.layoutParams = (sheetView.layoutParams as FrameLayout.LayoutParams).apply { height = nextH }
                                }
                            } else {
                                sheetView.translationY = dy.coerceAtLeast(0f)
                            }
                        } else {
                            if (dy < 0f) {
                                sheetView.translationY = (dy * 0.14f).coerceAtLeast(-dp(18).toFloat())
                            } else {
                                sheetView.translationY = dy
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        pillBar.animate().scaleX(1f).setDuration(140L).start()
                        (pillBar.background as? GradientDrawable)?.setColor(Color.parseColor("#55FFFFFF"))
                        val totalDy = ev.rawY - startRawY
                        val dt = (System.currentTimeMillis() - downMs).coerceAtLeast(1L)
                        val fastDown = totalDy > dp(52) && dt < 260L
                        val fastUp = expandable && totalDy < -dp(52) && dt < 260L
                        val curH = sheetView.layoutParams?.height?.takeIf { it > 0 } ?: sheetView.height.coerceAtLeast(baseH)

                        if (sheetView.translationY > dp(105) || (fastDown && curH <= baseH + dp(24))) {
                            onDismiss()
                        } else {
                            sheetView.animate()
                                .translationY(0f)
                                .setDuration(200L)
                                .setInterpolator(OvershootInterpolator(1.08f))
                                .start()
                            if (expandable) {
                                val targetH = when {
                                    fastUp -> maxH
                                    fastDown -> baseH
                                    curH >= (baseH + maxH) / 2 -> maxH
                                    curH <= (minH + baseH) / 2 -> minH
                                    else -> baseH
                                }
                                if (curH != targetH) {
                                    android.animation.ValueAnimator.ofInt(curH, targetH).apply {
                                        duration = 195L
                                        interpolator = DecelerateInterpolator()
                                        addUpdateListener { anim ->
                                            val h = anim.animatedValue as Int
                                            sheetView.layoutParams = (sheetView.layoutParams as FrameLayout.LayoutParams).apply { height = h }
                                        }
                                        start()
                                    }
                                }
                            }
                        }
                        true
                    }
                    else -> false
                }
            }
        }

        fun loadAvatar(iv: ImageView, url: String, fallbackSeed: String) {
            iv.outlineProvider = circleOut
            iv.clipToOutline = true
            if (url.startsWith("http")) {
                iv.background = null
                iv.setPadding(0, 0, 0, 0)
                try {
                    Glide.with(activity)
                        .load(url)
                        .override(140, 140)
                        .format(DecodeFormat.PREFER_RGB_565)
                        .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                        .dontAnimate()
                        .centerCrop()
                        .error(R.drawable.ic_app_logo)
                        .into(iv)
                } catch (_: Throwable) {
                    iv.setImageResource(R.drawable.ic_app_logo)
                }
            } else {
                iv.setImageDrawable(glyph("user_avatar", Color.parseColor("#CBD5E1")))
                val colors = listOf("#1E3A5F", "#3B1F5B", "#144332", "#4A2511", "#1E293B")
                val bgCol = Color.parseColor(colors[kotlin.math.abs(fallbackSeed.hashCode()) % colors.size])
                iv.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(bgCol) }
                iv.setPadding(dp(10), dp(10), dp(10), dp(10))
            }
        }

        val root = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(SOLID_BG)
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        val mainCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setPadding(dp(15), topInsetPx + dp(10), dp(15), dp(16))
        }

        // ---- 1. TOP HEADER: [<- Back]   Friend Zone   [ ID • 93913  Copy ] ----
        val topBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46))
        }
        val btnBack = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(SOLID_CARD_2)
                setStroke(dp(1), Color.parseColor("#1EFFFFFF"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                setImageDrawable(glyph("back", Color.WHITE))
            })
            setOnClickListener { hideKeyboard(); onClose() }
        }
        spring(btnBack, 0.88f)

        val tvHeaderTitle = TextView(activity).apply {
            text = "Friend Zone"
            setTextColor(Color.WHITE)
            textSize = 21f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val tvMyIdPillText = TextView(activity).apply {
            text = "ID • ${getMyFriendCode(activity)}"
            setTextColor(Color.WHITE)
            textSize = 11.8f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val ivMyIdCopyIcon = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginStart = dp(7) }
            setImageDrawable(glyph("copy", GREEN))
        }
        val myIdFillSweep = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(0, 0)
            setBackgroundColor(GREEN)
            pivotX = 0f
            scaleX = 0f
            alpha = 0f
        }
        val myIdFgRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
            setPadding(dp(12), dp(7), dp(11), dp(7))
            addView(tvMyIdPillText)
            addView(ivMyIdCopyIcon)
        }
        var myIdResetTask: Runnable? = null
        val myIdPill = object : FrameLayout(activity) {
            override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
                super.onLayout(changed, left, top, right, bottom)
                myIdFillSweep.layout(0, 0, right - left, bottom - top)
            }
        }.apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(SOLID_CARD_2)
                setStroke(dp(1), Color.parseColor("#381ED760"))
            }
            outlineProvider = roundOut(18)
            clipToOutline = true
            addView(myIdFillSweep)
            addView(myIdFgRow)
            setOnClickListener { v ->
                if (v.width > 0) v.minimumWidth = v.width
                val code = getMyFriendCode(activity)
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("NovaMusic User ID", code))
                myIdResetTask?.let { mainHandler.removeCallbacks(it) }
                myIdFillSweep.animate().cancel()
                myIdFillSweep.pivotX = 0f
                myIdFillSweep.scaleX = 0f
                myIdFillSweep.alpha = 1f
                myIdFillSweep.animate().scaleX(1f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
                tvMyIdPillText.text = "Copied!"
                tvMyIdPillText.setTextColor(Color.parseColor("#0B0C10"))
                ivMyIdCopyIcon.setImageDrawable(glyph("check", Color.parseColor("#0B0C10")))
                ivMyIdCopyIcon.scaleX = 0.65f; ivMyIdCopyIcon.scaleY = 0.65f
                ivMyIdCopyIcon.animate().scaleX(1f).scaleY(1f).setDuration(195L).setInterpolator(OvershootInterpolator(2.0f)).start()
                val reset = Runnable {
                    myIdFillSweep.animate().alpha(0f).scaleX(0f).setDuration(180L).start()
                    tvMyIdPillText.text = "ID • ${getMyFriendCode(activity)}"
                    tvMyIdPillText.setTextColor(Color.WHITE)
                    ivMyIdCopyIcon.setImageDrawable(glyph("copy", GREEN))
                }
                myIdResetTask = reset
                mainHandler.postDelayed(reset, 1500L)
            }
        }
        spring(myIdPill, 0.92f)

        topBar.addView(btnBack)
        topBar.addView(tvHeaderTitle)
        topBar.addView(myIdPill)
        mainCol.addView(topBar)

        // ---- 2. ACTION BAR: [ Add Friend Icon + Badge ]   [ Search Current Friends ] ----
        val actionBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48)).apply {
                topMargin = dp(14)
            }
        }
        val addFriendDot = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(9), dp(9), Gravity.TOP or Gravity.END).apply {
                topMargin = dp(5); marginEnd = dp(5)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(GREEN)
                setStroke(dp(1), SOLID_BG)
            }
            visibility = View.GONE
        }

        lateinit var openAddFriendSheet: () -> Unit

        val btnAddFriendIcon = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(10) }
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#251ED760"), Color.parseColor("#181D26"))
            ).apply {
                cornerRadius = dp(15).toFloat()
                setStroke(dp(1), Color.parseColor("#551ED760"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                setImageDrawable(glyph("user_plus", GREEN))
            })
            addView(addFriendDot)
            setOnClickListener { openAddFriendSheet() }
        }
        spring(btnAddFriendIcon, 0.90f)

        val searchBoxIdle = GradientDrawable().apply {
            cornerRadius = dp(15).toFloat()
            setColor(SOLID_CARD)
            setStroke(dp(1), Color.parseColor("#20FFFFFF"))
        }
        val searchBoxFocused = GradientDrawable().apply {
            cornerRadius = dp(15).toFloat()
            setColor(SOLID_CARD_2)
            setStroke(dp(1), Color.parseColor("#881ED760"))
        }
        val searchWrap = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
            background = searchBoxIdle
            setPadding(dp(13), 0, dp(10), 0)
        }
        searchWrap.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(9) }
            setImageDrawable(glyph("search", SUB))
        })
        val etFriendSearch = EditText(activity).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            background = null
            hint = "Search friends by name or ID..."
            setHintTextColor(Color.parseColor("#6D7485"))
            setTextColor(Color.WHITE)
            textSize = 13.5f
            setSingleLine(true)
            setOnFocusChangeListener { _, hasFocus ->
                searchWrap.background = if (hasFocus) searchBoxFocused else searchBoxIdle
            }
        }
        val btnClearFriendSearch = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1FFFFFFF")) }
            visibility = View.GONE
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(12), dp(12), Gravity.CENTER)
                setImageDrawable(glyph("close", Color.WHITE))
            })
            setOnClickListener { etFriendSearch.setText("") }
        }
        searchWrap.addView(etFriendSearch)
        searchWrap.addView(btnClearFriendSearch)

        actionBar.addView(btnAddFriendIcon)
        actionBar.addView(searchWrap)
        mainCol.addView(actionBar)

        // ---- 3. SCROLLABLE BODY (INCOMING ROOM INVITES + SOLID FRIENDS LIST) ----
        // WHATSAPP-STYLE PULL-DOWN REVEALED HIDDEN CHATS BAR (Active ONLY when Pull-Down or Both is selected!)
        var pullRevealShown = false
        var justUnlockedHiddenAnim = false
        val pullHiddenDrawer = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#24EC4899"), Color.parseColor("#243B82F6"))
            ).apply {
                cornerRadius = dp(15).toFloat()
                setStroke(dp(1), Color.parseColor("#66EC4899"))
            }
            setPadding(dp(13), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            }
        }
        pullHiddenDrawer.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply { marginEnd = dp(10) }
            setImageDrawable(glyph("lock", Color.parseColor("#F472B6")))
        })
        val tvPullHiddenTitle = TextView(activity).apply {
            text = "Hidden Chats"
            setTextColor(Color.WHITE); textSize = 13.6f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvPullHiddenBadge = TextView(activity).apply {
            text = "Unlock"
            setTextColor(Color.WHITE); textSize = 10.6f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#EC4899")) }
            setPadding(dp(10), dp(5), dp(10), dp(5))
        }
        pullHiddenDrawer.addView(tvPullHiddenTitle); pullHiddenDrawer.addView(tvPullHiddenBadge)
        pullHiddenDrawer.setOnClickListener {
            showChatSecurityGate(
                activity = activity,
                title = "Hidden Chats",
                subtitle = "Verify to view hidden chats",
                lightMode = false
            ) {
                hiddenChatsUnlockedSession = true
                justUnlockedHiddenAnim = true
                pullRevealShown = false
                pullHiddenDrawer.visibility = View.GONE
                scheduleUiNotify()
            }
        }
        spring(pullHiddenDrawer, 0.96f)

        val scroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(12) }
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        var pullStartY = 0f
        scroll.setOnTouchListener { _, ev ->
            val hAccess = getHiddenAccessMode(activity)
            val pullEnabled = hAccess == HIDDEN_ACCESS_PULL_ONLY || hAccess == HIDDEN_ACCESS_BOTH
            if (pullEnabled && !hiddenChatsUnlockedSession && hasAnyHiddenChats(activity)) {
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { pullStartY = ev.rawY }
                    MotionEvent.ACTION_MOVE -> {
                        if (scroll.scrollY == 0) {
                            val dy = ev.rawY - pullStartY
                            if (dy > dp(64) && !pullRevealShown) {
                                pullRevealShown = true
                                val hCnt = friendUids.count { isFriendChatHidden(activity, it) }
                                tvPullHiddenTitle.text = "Hidden Chats ($hCnt)"
                                pullHiddenDrawer.visibility = View.VISIBLE
                                pullHiddenDrawer.alpha = 0f; pullHiddenDrawer.translationY = -dp(14).toFloat()
                                pullHiddenDrawer.animate().alpha(1f).translationY(0f).setDuration(180L).setInterpolator(DecelerateInterpolator()).start()
                                scroll.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            } else if (dy < -dp(24) && pullRevealShown) {
                                pullRevealShown = false
                                pullHiddenDrawer.visibility = View.GONE
                            }
                        }
                    }
                }
            }
            false
        }
        val bodyCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(24))
        }
        bodyCol.addView(pullHiddenDrawer)
        val storiesSection = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        val storiesHead = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        storiesHead.addView(TextView(activity).apply {
            text = "24H MUSIC STORIES"
            setTextColor(SUB); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val tvStoryQuotaChip = TextView(activity).apply {
            text = NovaPremiumSystem.getStoryQuotaLabel(activity)
            setTextColor(Color.parseColor("#D4AF37")); textSize = 9.6f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(Color.parseColor("#1ED4AF37"))
                setStroke(dp(1), Color.parseColor("#55D4AF37"))
            }
            setPadding(dp(8), dp(3), dp(8), dp(3))
        }
        storiesHead.addView(tvStoryQuotaChip)
        storiesSection.addView(storiesHead)

        val storiesRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        storiesSection.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(9)
            }
            addView(storiesRow)
        })

        val invitesContainer = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val tvFriendsLabel = TextView(activity).apply {
            text = "FRIENDS"
            setTextColor(SUB)
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.12f
            setPadding(dp(2), dp(6), 0, dp(8))
        }
        val friendsListCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        bodyCol.addView(storiesSection)
        bodyCol.addView(invitesContainer)
        bodyCol.addView(tvFriendsLabel)
        bodyCol.addView(friendsListCol)
        scroll.addView(bodyCol)
        mainCol.addView(scroll)
        root.addView(mainCol)

        // ---- 4. DRAGGABLE SMOKED-GLASS "ADD FRIEND & REQUESTS" SHEET (SEARCH-FIRST!) ----
        val addMinH = (screenH * 0.50f).toInt()
        val addBaseH = (screenH * 0.78f).toInt()
        val addMaxH = (screenH * 0.94f).toInt()

        val addBackdrop = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#9E000000"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }
        val addSheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(GLASS_TOP, GLASS_BOT)).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#38FFFFFF"))
            }
            setPadding(dp(18), dp(6), dp(18), dp(20))
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                addBaseH,
                Gravity.BOTTOM
            )
        }

        // Generous Draggable Handle Zone (pull UP -> 94%, pull DOWN -> peek/dismiss!)
        val addPillBar = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(46), dp(4), Gravity.CENTER)
            background = GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(Color.parseColor("#55FFFFFF")) }
        }
        val addHandleZone = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(30))
            isClickable = true
            isFocusable = true
            addView(addPillBar)
        }
        addSheet.addView(addHandleZone)

        var lastSearchHits: List<FriendProfile> = emptyList()
        var lastSearchError: String? = null
        var isSearchingUsers = false
        var searchDebounceTask: Runnable? = null

        fun closeAddSheet() {
            if (addBackdrop.visibility != View.VISIBLE) return
            hideKeyboard()
            searchDebounceTask?.let { mainHandler.removeCallbacks(it) }
            addSheet.animate().translationY(addSheet.height.toFloat().coerceAtLeast(dp(300).toFloat())).setDuration(170L).setInterpolator(DecelerateInterpolator()).start()
            addBackdrop.animate().alpha(0f).setDuration(175L).withEndAction {
                addBackdrop.visibility = View.GONE
                addSheet.translationY = 0f
                addSheet.layoutParams = (addSheet.layoutParams as FrameLayout.LayoutParams).apply { height = addBaseH }
            }.start()
        }
        addBackdrop.setOnClickListener { closeAddSheet() }

        val addHead = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(2), 0, dp(2))
        }
        val tvAddTitle = TextView(activity).apply {
            text = "Add Friend & Requests"
            setTextColor(Color.WHITE); textSize = 18.5f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnCloseAdd = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SOLID_CARD_2) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                setImageDrawable(glyph("close", Color.WHITE))
            })
            setOnClickListener { closeAddSheet() }
        }
        spring(btnCloseAdd, 0.88f)
        addHead.addView(tvAddTitle)
        addHead.addView(btnCloseAdd)
        addSheet.addView(addHead)

        // Bind physical drag to BOTH handle bar AND title text so pulling anywhere at top works effortlessly!
        attachSheetDrag(addHandleZone, addPillBar, addSheet, expandable = true, minH = addMinH, baseH = addBaseH, maxH = addMaxH) { closeAddSheet() }
        attachSheetDrag(tvAddTitle, addPillBar, addSheet, expandable = true, minH = addMinH, baseH = addBaseH, maxH = addMaxH) { closeAddSheet() }

        // SEARCH-FIRST BAR: [ Search name or 5-digit ID...   (X)  (Search Btn) ]
        val searchAddRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(SOLID_BG)
                setStroke(dp(1), Color.parseColor("#35FFFFFF"))
            }
            setPadding(dp(13), dp(4), dp(6), dp(4))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52)).apply { topMargin = dp(12) }
        }
        searchAddRow.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply { marginEnd = dp(9) }
            setImageDrawable(glyph("search", GREEN))
        })
        val etAddQuery = EditText(activity).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            background = null
            hint = "Search name or 5-digit ID..."
            setHintTextColor(Color.parseColor("#6D7485"))
            setTextColor(Color.WHITE)
            textSize = 14f
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setSingleLine(true)
        }
        val btnClearAddQ = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginEnd = dp(5) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1EFFFFFF")) }
            visibility = View.GONE
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER)
                setImageDrawable(glyph("close", Color.WHITE))
            })
        }
        val btnSearchUser = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(GREEN) }
            setPadding(dp(13), dp(9), dp(13), dp(9))
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(5) }
                setImageDrawable(glyph("search", Color.BLACK))
            })
            addView(TextView(activity).apply {
                text = "Search"
                setTextColor(Color.BLACK); textSize = 12.2f; setTypeface(null, Typeface.BOLD)
            })
        }
        spring(btnSearchUser, 0.92f)
        searchAddRow.addView(etAddQuery)
        searchAddRow.addView(btnClearAddQ)
        searchAddRow.addView(btnSearchUser)
        addSheet.addView(searchAddRow)

        val reqScroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(12) }
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val reqBodyCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(22)) }
        val searchResultsCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val requestsCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        reqBodyCol.addView(searchResultsCol)
        reqBodyCol.addView(requestsCol)
        reqScroll.addView(reqBodyCol)
        addSheet.addView(reqScroll)
        addBackdrop.addView(addSheet)
        root.addView(addBackdrop)

        // ---- 5. DRAGGABLE SMOKED-GLASS USER PROFILE SHEET (WORKS FOR FRIENDS & SEARCHED USERS!) ----
        val profBackdrop = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#A6000000"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }
        val profSheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(GLASS_TOP, GLASS_BOT)).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#3EFFFFFF"))
            }
            setPadding(dp(20), dp(6), dp(20), dp(24))
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        }
        profBackdrop.addView(profSheet)
        root.addView(profBackdrop)

        fun closeProfileSheet() {
            if (profBackdrop.visibility != View.VISIBLE) return
            profSheet.animate().translationY(profSheet.height.toFloat().coerceAtLeast(dp(260).toFloat())).setDuration(165L).setInterpolator(DecelerateInterpolator()).start()
            profBackdrop.animate().alpha(0f).setDuration(170L).withEndAction {
                profBackdrop.visibility = View.GONE
                profSheet.translationY = 0f
            }.start()
        }
        profBackdrop.setOnClickListener { closeProfileSheet() }

        lateinit var renderSearchResultsInsideAddSheet: () -> Unit

        fun openUserProfileSheet(user: FriendProfile) {
            hideKeyboard()
            profSheet.removeAllViews()

            val myUid = resolveMyUid(activity)
            val isSelf = user.uid == myUid
            val isFriend = friendUids.contains(user.uid)
            val incomingReq = incomingRequests[user.uid]
            val sentReq = sentRequests[user.uid]

            val profPillBar = View(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(46), dp(4), Gravity.CENTER)
                background = GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(Color.parseColor("#55FFFFFF")) }
            }
            val profHandleZone = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(28)).apply { bottomMargin = dp(8) }
                isClickable = true
                isFocusable = true
                addView(profPillBar)
            }
            profSheet.addView(profHandleZone)
            attachSheetDrag(profHandleZone, profPillBar, profSheet, expandable = false, minH = 0, baseH = 0, maxH = 0) { closeProfileSheet() }

            // Hero Row
            val heroRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val userStories = NovaLiveHub.getActiveStoriesForUid(user.uid)
            val userHasUnseen = NovaLiveHub.hasUnseenStories(activity, user.uid)
            val avRing = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(66), dp(66)).apply { marginEnd = dp(14) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(SOLID_CARD)
                    setStroke(
                        dp(if (userStories.isNotEmpty()) 3 else 2),
                        when {
                            userHasUnseen -> Color.parseColor("#D4AF37")
                            userStories.isNotEmpty() -> GREEN
                            user.isActivelyListening() -> GREEN
                            else -> Color.parseColor("#38FFFFFF")
                        }
                    )
                }
                setPadding(dp(3), dp(3), dp(3), dp(3))
                if (userStories.isNotEmpty()) {
                    setOnClickListener {
                        closeProfileSheet()
                        NovaLiveHub.openMusicStoryViewerDialog(
                            activity = activity,
                            stories = userStories,
                            onPlayFullSong = { trk ->
                                val q = "${trk.title} ${trk.artist}".trim()
                                NovaMusicEngine.searchOnlineJioSaavnPaged(activity, q, 1) { res ->
                                    val match = res.firstOrNull { it.id == trk.id } ?: res.firstOrNull()
                                    if (match != null) NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, match)
                                }
                            },
                            onStoryDeleted = { scheduleUiNotify() }
                        )
                    }
                }
            }
            val ivAv = ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            loadAvatar(ivAv, user.photoUrl, user.uid)
            avRing.addView(ivAv)

            val metaCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val profNameRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            profNameRow.addView(TextView(activity).apply {
                text = user.name
                setTextColor(Color.WHITE); textSize = 19.5f; setTypeface(null, Typeface.BOLD)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END; maxWidth = dp(172)
            })
            NovaPremiumSystem.createVerifiedBadgeDrawable(user.planTier)?.let { vb ->
                profNameRow.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(19), dp(19)).apply { marginStart = dp(6) }
                    setImageDrawable(vb)
                })
            }
            metaCol.addView(profNameRow)

            val subChipsRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) }
            }
            val idChip = makeCopyableIdChip(user.friendCode, prefix = "ID • ", compact = false).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) }
            }
            val statusTxt = when {
                isSelf -> "YOU"
                user.roomCode.isNotBlank() && user.isRecentlyOnline() -> "IN ROOM"
                user.isActivelyListening() -> "LISTENING"
                user.isRecentlyOnline() -> "ONLINE"
                else -> "OFFLINE"
            }
            val statusCol = if (isSelf || user.isActivelyListening() || (user.roomCode.isNotBlank() && user.isRecentlyOnline())) GREEN else SUB
            val stPill = TextView(activity).apply {
                text = statusTxt
                setTextColor(statusCol); textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.argb(34, Color.red(statusCol), Color.green(statusCol), Color.blue(statusCol)))
                }
                setPadding(dp(8), dp(4), dp(8), dp(4))
            }
            subChipsRow.addView(idChip); subChipsRow.addView(stPill)
            metaCol.addView(subChipsRow)

            if (user.planTier != NovaPremiumSystem.TIER_FREE || user.specialTag.isNotBlank()) {
                val badgeRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) }
                }
                if (user.planTier != NovaPremiumSystem.TIER_FREE) {
                    val pCol = NovaPremiumSystem.getPlanAccentColor(user.planTier)
                    badgeRow.addView(TextView(activity).apply {
                        text = NovaPremiumSystem.getPlanBadgeText(user.planTier)
                        setTextColor(Color.parseColor("#0B0C10")); textSize = 9.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.06f
                        background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(pCol) }
                        setPadding(dp(7), dp(3), dp(7), dp(3))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                    })
                }
                if (user.specialTag.isNotBlank()) {
                    val tCol = NovaPremiumSystem.getPlanAccentColor(user.planTier)
                    badgeRow.addView(TextView(activity).apply {
                        text = user.specialTag
                        setTextColor(tCol); textSize = 9.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.06f
                        background = GradientDrawable().apply {
                            cornerRadius = dp(8).toFloat()
                            setColor(Color.argb(30, Color.red(tCol), Color.green(tCol), Color.blue(tCol)))
                            setStroke(dp(1), Color.argb(95, Color.red(tCol), Color.green(tCol), Color.blue(tCol)))
                        }
                        setPadding(dp(7), dp(3), dp(7), dp(3))
                    })
                }
                metaCol.addView(badgeRow)
            }

            val btnCloseP = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SOLID_CARD_2) }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                    setImageDrawable(glyph("close", Color.WHITE))
                })
                setOnClickListener { closeProfileSheet() }
            }
            spring(btnCloseP, 0.88f)
            heroRow.addView(avRing); heroRow.addView(metaCol); heroRow.addView(btnCloseP)
            profSheet.addView(heroRow)

            // Live Now Playing Card
            val npBox = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(SOLID_BG)
                    setStroke(dp(1), Color.parseColor(if (user.isActivelyListening()) "#451ED760" else "#1AFFFFFF"))
                }
                setPadding(dp(12), dp(11), dp(12), dp(11))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) }
            }
            if (user.nowPlayingTitle.isNotBlank()) {
                val ivArt = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)).apply { marginEnd = dp(12) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    outlineProvider = roundOut(10); clipToOutline = true
                }
                try {
                    Glide.with(activity).load(user.nowPlayingArt.ifBlank { R.drawable.img_music_cover_default })
                        .override(120, 120).centerCrop().dontAnimate().error(R.drawable.img_music_cover_default).into(ivArt)
                } catch (_: Throwable) { ivArt.setImageResource(R.drawable.img_music_cover_default) }

                val songCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                }
                val lblRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                lblRow.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginEnd = dp(5) }
                    setImageDrawable(glyph("eq_bars", if (user.isActivelyListening()) GREEN else SUB))
                })
                lblRow.addView(TextView(activity).apply {
                    text = if (user.isActivelyListening()) "LISTENING NOW" else "LAST PLAYED"
                    setTextColor(if (user.isActivelyListening()) GREEN else SUB)
                    textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
                })
                songCol.addView(lblRow)
                songCol.addView(TextView(activity).apply {
                    text = user.nowPlayingTitle; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(2), 0, 0)
                })
                songCol.addView(TextView(activity).apply {
                    text = user.nowPlayingArtist.ifBlank { "NovaMusic" }; setTextColor(SUB); textSize = 11.2f
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })

                val btnPlayTheir = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(GREEN) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                        setImageResource(R.drawable.ic_play); setColorFilter(Color.BLACK)
                    })
                    setOnClickListener {
                        closeProfileSheet()
                        onPlayFriendSong(user)
                    }
                }
                spring(btnPlayTheir, 0.88f)
                npBox.addView(ivArt); npBox.addView(songCol); npBox.addView(btnPlayTheir)
            } else {
                npBox.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(10) }
                    setImageDrawable(glyph("headphones", SUB))
                })
                npBox.addView(TextView(activity).apply {
                    text = "Not playing anything right now"
                    setTextColor(SUB); textSize = 12.5f
                })
            }
            profSheet.addView(npBox)

            // Music Vibe Tiles
            val infoRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
            }
            fun makeInfoTile(label: String, value: String): LinearLayout {
                return LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat(); setColor(SOLID_CARD); setStroke(dp(1), Color.parseColor("#16FFFFFF"))
                    }
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    addView(TextView(activity).apply { text = label; setTextColor(SUB); textSize = 10f; setTypeface(null, Typeface.BOLD) })
                    addView(TextView(activity).apply {
                        text = value; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD)
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(3), 0, 0)
                    })
                }
            }
            val langTile = makeInfoTile("LANGUAGE", user.primaryLang).apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8) }
            val moodTile = makeInfoTile("VIBE MOOD", user.mood)
            infoRow.addView(langTile); infoRow.addView(moodTile)
            profSheet.addView(infoRow)

            if (user.topArtists.isNotBlank()) {
                val artTile = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat(); setColor(SOLID_CARD); setStroke(dp(1), Color.parseColor("#16FFFFFF"))
                    }
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
                    addView(TextView(activity).apply { text = "TOP ARTISTS"; setTextColor(SUB); textSize = 10f; setTypeface(null, Typeface.BOLD) })
                    addView(TextView(activity).apply {
                        text = user.topArtists; setTextColor(Color.WHITE); textSize = 12.5f; setTypeface(null, Typeface.BOLD)
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(3), 0, 0)
                    })
                }
                profSheet.addView(artTile)
            }

            // Smart Bottom Action Bar (Friend vs Stranger vs Request vs Self!)
            val btnRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) }
            }

            when {
                isFriend -> {
                    val btnInvite = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                        background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(GREEN) }
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                        addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(7) }
                            setImageDrawable(glyph("room_invite", Color.BLACK))
                        })
                        addView(TextView(activity).apply { text = "Invite to Room"; setTextColor(Color.BLACK); textSize = 13f; setTypeface(null, Typeface.BOLD) })
                        setOnClickListener {
                            closeProfileSheet()
                            inviteFriendToRoom(activity, user) { _, msg -> Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show() }
                        }
                    }
                    spring(btnInvite, 0.94f)
                    btnRow.addView(btnInvite)

                    if (user.roomCode.isNotBlank() && user.isRecentlyOnline()) {
                        val btnJoin = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                            background = GradientDrawable().apply {
                                cornerRadius = dp(16).toFloat(); setColor(SOLID_CARD_2); setStroke(dp(1), Color.parseColor("#441ED760"))
                            }
                            setPadding(dp(12), dp(12), dp(12), dp(12))
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) }
                            addView(TextView(activity).apply { text = "Join Room"; setTextColor(GREEN); textSize = 12.5f; setTypeface(null, Typeface.BOLD) })
                            setOnClickListener { closeProfileSheet(); onClose(); onJoinRoomCode(user.roomCode) }
                        }
                        spring(btnJoin, 0.94f)
                        btnRow.addView(btnJoin)
                    }

                    val dangerRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
                    }
                    val btnUnfriend = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                        background = GradientDrawable().apply {
                            cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#24EF4444")); setStroke(dp(1), Color.parseColor("#55EF4444"))
                        }
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                        addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(6) }
                            setImageDrawable(glyph("user_minus", Color.parseColor("#FCA5A5")))
                        })
                        addView(TextView(activity).apply { text = "Unfriend"; setTextColor(Color.parseColor("#FCA5A5")); textSize = 12.2f; setTypeface(null, Typeface.BOLD) })
                        setOnClickListener {
                            showFriendZoneGlassConfirm(
                                title = "Unfriend ${user.name}?",
                                subtitle = "${user.name} will be removed from both Friend Zones. You can always add them again later.",
                                confirmLabel = "Unfriend",
                                confirmBg = Color.parseColor("#EF4444")
                            ) {
                                removeFriend(activity, user.uid) {
                                    closeProfileSheet()
                                    Toast.makeText(activity, "Removed ${user.name} from Friend Zone", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                    val btnBlock = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                        background = GradientDrawable().apply {
                            cornerRadius = dp(14).toFloat(); setColor(SOLID_CARD_2); setStroke(dp(1), Color.parseColor("#35F87171"))
                        }
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(6) }
                            setImageDrawable(glyph("block", Color.parseColor("#F87171")))
                        })
                        addView(TextView(activity).apply { text = "Block"; setTextColor(Color.parseColor("#F87171")); textSize = 12.2f; setTypeface(null, Typeface.BOLD) })
                        setOnClickListener {
                            showFriendZoneGlassConfirm(
                                title = "Block ${user.name}?",
                                subtitle = "This removes ${user.name} from Friend Zone and blocks their friend requests until you unblock them.",
                                confirmLabel = "Block",
                                confirmBg = Color.parseColor("#EF4444")
                            ) {
                                blockUser(activity, user) {
                                    closeProfileSheet()
                                    Toast.makeText(activity, "Blocked ${user.name}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                    spring(btnUnfriend, 0.94f); spring(btnBlock, 0.94f)
                    dangerRow.addView(btnUnfriend); dangerRow.addView(btnBlock)
                    profSheet.addView(btnRow)
                    profSheet.addView(dangerRow)
                }
                incomingReq != null -> {
                    val btnAccept = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                        background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(GREEN) }
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f).apply { marginEnd = dp(8) }
                        addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(6) }
                            setImageDrawable(glyph("check", Color.BLACK))
                        })
                        addView(TextView(activity).apply { text = "Accept Request"; setTextColor(Color.BLACK); textSize = 13f; setTypeface(null, Typeface.BOLD) })
                        setOnClickListener {
                            acceptFriendRequest(activity, incomingReq) { msg ->
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                closeProfileSheet()
                            }
                        }
                    }
                    val btnDecline = TextView(activity).apply {
                        text = "Decline"; setTextColor(Color.parseColor("#FCA5A5")); textSize = 12.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                        background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(Color.parseColor("#2AEF4444")) }
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.8f)
                        setOnClickListener {
                            declineFriendRequest(activity, incomingReq)
                            closeProfileSheet()
                        }
                    }
                    spring(btnAccept, 0.94f); spring(btnDecline, 0.94f)
                    btnRow.addView(btnAccept); btnRow.addView(btnDecline)
                }
                sentReq != null -> {
                    val btnCancelSent = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                        background = GradientDrawable().apply {
                            cornerRadius = dp(16).toFloat(); setColor(Color.parseColor("#24FDE047")); setStroke(dp(1), Color.parseColor("#55FDE047"))
                        }
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(7) }
                            setImageDrawable(glyph("clock", AMBER))
                        })
                        addView(TextView(activity).apply { text = "Request Pending • Tap to Cancel"; setTextColor(AMBER); textSize = 12.8f; setTypeface(null, Typeface.BOLD) })
                        setOnClickListener {
                            cancelSentRequest(activity, sentReq)
                            Toast.makeText(activity, "Request cancelled", Toast.LENGTH_SHORT).show()
                            closeProfileSheet()
                            renderSearchResultsInsideAddSheet()
                        }
                    }
                    spring(btnCancelSent, 0.94f)
                    btnRow.addView(btnCancelSent)
                }
                isSelf -> {
                    val btnCopySelf = TextView(activity).apply {
                        text = "Copy My User ID (${user.friendCode})"
                        setTextColor(Color.BLACK); textSize = 13f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                        background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(GREEN) }
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        setOnClickListener {
                            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("NovaMusic User ID", user.friendCode))
                            Toast.makeText(activity, "Copied your ID: ${user.friendCode}", Toast.LENGTH_SHORT).show()
                        }
                    }
                    spring(btnCopySelf, 0.94f)
                    btnRow.addView(btnCopySelf)
                }
                else -> {
                    val btnSend = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                        background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(GREEN) }
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(7) }
                            setImageDrawable(glyph("user_plus", Color.BLACK))
                        })
                        addView(TextView(activity).apply { text = "Send Friend Request"; setTextColor(Color.BLACK); textSize = 13.2f; setTypeface(null, Typeface.BOLD) })
                        setOnClickListener {
                            sendFriendRequestToProfile(activity, user) { _, msg ->
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                closeProfileSheet()
                                renderSearchResultsInsideAddSheet()
                            }
                        }
                    }
                    spring(btnSend, 0.94f)
                    btnRow.addView(btnSend)
                }
            }
            if (btnRow.parent == null) profSheet.addView(btnRow)

            profBackdrop.visibility = View.VISIBLE
            profBackdrop.alpha = 0f
            profBackdrop.animate().alpha(1f).setDuration(155L).start()
            profSheet.translationY = dp(240).toFloat()
            profSheet.animate().translationY(0f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
        }

        // ---- RENDER SEARCH RESULTS: [ Profile  (View Eye Icon)  (Send Request Icon) ] ----
        renderSearchResultsInsideAddSheet = {
            searchResultsCol.removeAllViews()
            val q = etAddQuery.text.toString().trim()
            if (q.isNotEmpty()) {
                searchResultsCol.addView(TextView(activity).apply {
                    text = if (isSearchingUsers) "SEARCHING USERS..." else "SEARCH RESULTS (${lastSearchHits.size})"
                    setTextColor(GREEN); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
                    setPadding(0, dp(2), 0, dp(8))
                })
                when {
                    isSearchingUsers -> {
                        searchResultsCol.addView(TextView(activity).apply {
                            text = "Looking up \"$q\"..."
                            setTextColor(SUB); textSize = 12.2f
                            setPadding(dp(4), dp(6), dp(4), dp(14))
                        })
                    }
                    lastSearchError != null -> {
                        searchResultsCol.addView(TextView(activity).apply {
                            text = lastSearchError
                            setTextColor(Color.parseColor("#FCA5A5")); textSize = 12.2f
                            setPadding(dp(4), dp(6), dp(4), dp(14))
                        })
                    }
                    lastSearchHits.isEmpty() -> {
                        searchResultsCol.addView(TextView(activity).apply {
                            text = "No user found matching \"$q\""
                            setTextColor(SUB); textSize = 12.2f
                            setPadding(dp(4), dp(6), dp(4), dp(14))
                        })
                    }
                    else -> {
                        val myUid = resolveMyUid(activity)
                        for (u in lastSearchHits) {
                            val isSelf = u.uid == myUid
                            val isFriend = friendUids.contains(u.uid)
                            val isIncoming = incomingRequests.containsKey(u.uid)
                            val isSent = sentRequests.containsKey(u.uid)

                            val row = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                                background = GradientDrawable().apply {
                                    cornerRadius = dp(16).toFloat()
                                    setColor(SOLID_CARD)
                                    setStroke(dp(1), Color.parseColor("#2A1ED760"))
                                }
                                setPadding(dp(10), dp(10), dp(9), dp(10))
                                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                                setOnClickListener { openUserProfileSheet(u) }
                            }
                            spring(row, 0.97f)

                            val iv = ImageView(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(11) }
                                scaleType = ImageView.ScaleType.CENTER_CROP
                            }
                            loadAvatar(iv, u.photoUrl, u.uid)

                            val infoCol = LinearLayout(activity).apply {
                                orientation = LinearLayout.VERTICAL
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                            }
                            val nameRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                            nameRow.addView(TextView(activity).apply {
                                text = u.name; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD)
                                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                            })
                            NovaPremiumSystem.createVerifiedBadgeDrawable(u.planTier)?.let { vb ->
                                nameRow.addView(ImageView(activity).apply {
                                    layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginStart = dp(5) }
                                    setImageDrawable(vb)
                                })
                            }
                            infoCol.addView(nameRow)

                            val chipLine = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) }
                            }
                            chipLine.addView(makeCopyableIdChip(u.friendCode, prefix = "ID • ", compact = true))
                            if (u.planTier != NovaPremiumSystem.TIER_FREE) {
                                val pCol = NovaPremiumSystem.getPlanAccentColor(u.planTier)
                                chipLine.addView(TextView(activity).apply {
                                    text = NovaPremiumSystem.getPlanBadgeText(u.planTier).removePrefix("NOVA ")
                                    setTextColor(pCol); textSize = 8.2f; setTypeface(null, Typeface.BOLD)
                                    background = GradientDrawable().apply {
                                        cornerRadius = dp(6).toFloat()
                                        setColor(Color.argb(28, Color.red(pCol), Color.green(pCol), Color.blue(pCol)))
                                    }
                                    setPadding(dp(5), dp(2), dp(5), dp(2))
                                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(6) }
                                })
                            }
                            infoCol.addView(chipLine)

                            // View Profile Icon (Eye)
                            val btnViewProf = FrameLayout(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(7) }
                                background = GradientDrawable().apply {
                                    shape = GradientDrawable.OVAL
                                    setColor(SOLID_CARD_2)
                                    setStroke(dp(1), Color.parseColor("#35FFFFFF"))
                                }
                                addView(ImageView(activity).apply {
                                    layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                                    setImageDrawable(glyph("eye", Color.WHITE))
                                })
                                setOnClickListener { openUserProfileSheet(u) }
                            }
                            spring(btnViewProf, 0.86f)

                            row.addView(iv)
                            row.addView(infoCol)
                            row.addView(btnViewProf)

                            // Smart Action Icon (Send Request / Pending / Accept / Invite / You)
                            when {
                                isSelf -> {
                                    row.addView(TextView(activity).apply {
                                        text = "YOU"; setTextColor(SKY); textSize = 9.8f; setTypeface(null, Typeface.BOLD)
                                        background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#247DD3FC")) }
                                        setPadding(dp(8), dp(5), dp(8), dp(5))
                                    })
                                }
                                isFriend -> {
                                    val btnInv = FrameLayout(activity).apply {
                                        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#247DD3FC")); setStroke(dp(1), Color.parseColor("#557DD3FC")) }
                                        addView(ImageView(activity).apply {
                                            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                                            setImageDrawable(glyph("room_invite", SKY))
                                        })
                                        setOnClickListener {
                                            inviteFriendToRoom(activity, u) { _, msg -> Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show() }
                                        }
                                    }
                                    spring(btnInv, 0.86f)
                                    row.addView(btnInv)
                                }
                                isIncoming -> {
                                    val incObj = incomingRequests[u.uid] ?: FriendRequestItem(u.uid, u.friendCode, u.name, u.photoUrl, 0L)
                                    val btnAcc = FrameLayout(activity).apply {
                                        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(GREEN) }
                                        addView(ImageView(activity).apply {
                                            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                                            setImageDrawable(glyph("check", Color.BLACK))
                                        })
                                        setOnClickListener {
                                            acceptFriendRequest(activity, incObj) { msg -> Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show() }
                                        }
                                    }
                                    spring(btnAcc, 0.86f)
                                    row.addView(btnAcc)
                                }
                                isSent -> {
                                    val sObj = sentRequests[u.uid] ?: FriendRequestItem(u.uid, u.friendCode, u.name, u.photoUrl, 0L)
                                    val btnPend = FrameLayout(activity).apply {
                                        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#28FDE047")); setStroke(dp(1), Color.parseColor("#66FDE047")) }
                                        addView(ImageView(activity).apply {
                                            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                                            setImageDrawable(glyph("clock", AMBER))
                                        })
                                        setOnClickListener {
                                            cancelSentRequest(activity, sObj)
                                            Toast.makeText(activity, "Request cancelled", Toast.LENGTH_SHORT).show()
                                            renderSearchResultsInsideAddSheet()
                                        }
                                    }
                                    spring(btnPend, 0.86f)
                                    row.addView(btnPend)
                                }
                                else -> {
                                    val btnSendReq = FrameLayout(activity).apply {
                                        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(GREEN) }
                                        addView(ImageView(activity).apply {
                                            layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                                            setImageDrawable(glyph("user_plus", Color.BLACK))
                                        })
                                        setOnClickListener {
                                            sendFriendRequestToProfile(activity, u) { _, msg ->
                                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                                renderSearchResultsInsideAddSheet()
                                            }
                                        }
                                    }
                                    spring(btnSendReq, 0.86f)
                                    row.addView(btnSendReq)
                                }
                            }
                            searchResultsCol.addView(row)
                        }
                    }
                }
                searchResultsCol.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply { topMargin = dp(6); bottomMargin = dp(10) }
                    setBackgroundColor(Color.parseColor("#18FFFFFF"))
                })
            }
        }

        fun runUserSearch(forceRefresh: Boolean) {
            val q = etAddQuery.text.toString().trim()
            if (q.isEmpty()) {
                lastSearchHits = emptyList()
                lastSearchError = null
                isSearchingUsers = false
                renderSearchResultsInsideAddSheet()
                return
            }
            isSearchingUsers = true
            lastSearchError = null
            renderSearchResultsInsideAddSheet()
            searchUsersDirectory(activity, q, forceRefresh = forceRefresh) { hits, err ->
                if (etAddQuery.text.toString().trim() != q) return@searchUsersDirectory
                isSearchingUsers = false
                lastSearchHits = hits
                lastSearchError = err
                renderSearchResultsInsideAddSheet()
            }
        }

        btnClearAddQ.setOnClickListener {
            etAddQuery.setText("")
            lastSearchHits = emptyList()
            lastSearchError = null
            isSearchingUsers = false
            renderSearchResultsInsideAddSheet()
        }
        btnSearchUser.setOnClickListener {
            hideKeyboard()
            runUserSearch(forceRefresh = true)
        }
        etAddQuery.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard()
                runUserSearch(forceRefresh = true)
                true
            } else false
        }
        etAddQuery.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                btnClearAddQ.visibility = if (s.isNullOrBlank()) View.GONE else View.VISIBLE
                searchDebounceTask?.let { mainHandler.removeCallbacks(it) }
                val txt = s?.toString()?.trim().orEmpty()
                if (txt.isEmpty()) {
                    lastSearchHits = emptyList()
                    lastSearchError = null
                    isSearchingUsers = false
                    renderSearchResultsInsideAddSheet()
                    return
                }
                val task = Runnable { runUserSearch(forceRefresh = false) }
                searchDebounceTask = task
                mainHandler.postDelayed(task, 280L)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        fun renderRequestsInsideAddSheet() {
            requestsCol.removeAllViews()
            val inc = incomingRequests.values.sortedByDescending { it.ts }
            val sent = sentRequests.values.sortedByDescending { it.ts }

            requestsCol.addView(TextView(activity).apply {
                text = "INCOMING REQUESTS (${inc.size})"
                setTextColor(SUB); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
                setPadding(0, dp(2), 0, dp(8))
            })
            if (inc.isEmpty()) {
                requestsCol.addView(TextView(activity).apply {
                    text = "No pending requests right now"
                    setTextColor(Color.parseColor("#6D7485")); textSize = 12f
                    setPadding(0, dp(4), 0, dp(14))
                })
            } else {
                for (r in inc) {
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(SOLID_CARD) }
                        setPadding(dp(10), dp(9), dp(10), dp(9))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
                        setOnClickListener {
                            val stub = friendProfiles[r.uid] ?: FriendProfile(r.uid, r.code, r.name, r.photoUrl, "Hindi", "Romantic", "", "", "", "", "", false, "", "", 0L)
                            openUserProfileSheet(stub)
                        }
                    }
                    val iv = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
                        scaleType = ImageView.ScaleType.CENTER_CROP
                    }
                    loadAvatar(iv, r.photoUrl, r.uid)
                    val tc = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
                    }
                    tc.addView(TextView(activity).apply { text = r.name; setTextColor(Color.WHITE); textSize = 13.5f; setTypeface(null, Typeface.BOLD); maxLines = 1 })
                    tc.addView(LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        setPadding(0, dp(3), 0, 0)
                        addView(makeCopyableIdChip(r.code, prefix = "ID • ", compact = true))
                    })

                    val btnAcc = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(7) }
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(GREEN) }
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                            setImageDrawable(glyph("check", Color.BLACK))
                        })
                        setOnClickListener {
                            acceptFriendRequest(activity, r) { msg -> Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show() }
                        }
                    }
                    val btnDec = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#26EF4444")) }
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                            setImageDrawable(glyph("close", Color.parseColor("#F87171")))
                        })
                        setOnClickListener { declineFriendRequest(activity, r) }
                    }
                    spring(btnAcc, 0.88f); spring(btnDec, 0.88f)
                    row.addView(iv); row.addView(tc); row.addView(btnAcc); row.addView(btnDec)
                    requestsCol.addView(row)
                }
            }

            if (sent.isNotEmpty()) {
                requestsCol.addView(TextView(activity).apply {
                    text = "SENT REQUESTS (${sent.size})"
                    setTextColor(SUB); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
                    setPadding(0, dp(10), 0, dp(8))
                })
                for (s in sent) {
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(SOLID_CARD) }
                        setPadding(dp(10), dp(9), dp(10), dp(9))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
                        setOnClickListener {
                            val stub = friendProfiles[s.uid] ?: FriendProfile(s.uid, s.code, s.name, s.photoUrl, "Hindi", "Romantic", "", "", "", "", "", false, "", "", 0L)
                            openUserProfileSheet(stub)
                        }
                    }
                    val tc = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
                    }
                    tc.addView(TextView(activity).apply { text = s.name; setTextColor(Color.WHITE); textSize = 13.5f; setTypeface(null, Typeface.BOLD) })
                    tc.addView(LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, dp(3), 0, 0)
                        addView(makeCopyableIdChip(s.code, prefix = "ID • ", compact = true))
                        addView(TextView(activity).apply {
                            text = "  • Pending"
                            setTextColor(AMBER); textSize = 10.2f
                        })
                    })
                    val btnCancel = TextView(activity).apply {
                        text = "Cancel"; setTextColor(Color.parseColor("#FCA5A5")); textSize = 11.5f; setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#24EF4444")) }
                        setPadding(dp(10), dp(6), dp(10), dp(6))
                        setOnClickListener { cancelSentRequest(activity, s) }
                    }
                    spring(btnCancel, 0.92f)
                    row.addView(tc); row.addView(btnCancel)
                    requestsCol.addView(row)
                }
            }

            val blockedList = blockedUsers.values.sortedByDescending { it.ts }
            if (blockedList.isNotEmpty()) {
                requestsCol.addView(TextView(activity).apply {
                    text = "BLOCKED USERS (${blockedList.size})"
                    setTextColor(Color.parseColor("#F87171")); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
                    setPadding(0, dp(12), 0, dp(8))
                })
                for (b in blockedList) {
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(SOLID_CARD); setStroke(dp(1), Color.parseColor("#24EF4444")) }
                        setPadding(dp(12), dp(9), dp(10), dp(9))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
                    }
                    val tc = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                    }
                    tc.addView(TextView(activity).apply { text = b.name; setTextColor(Color.WHITE); textSize = 13.5f; setTypeface(null, Typeface.BOLD) })
                    if (b.code.isNotBlank()) {
                        tc.addView(TextView(activity).apply { text = "ID • ${b.code} • Blocked"; setTextColor(SUB); textSize = 10.5f })
                    }
                    val btnUnblock = TextView(activity).apply {
                        text = "Unblock"; setTextColor(GREEN); textSize = 11.5f; setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#221ED760")); setStroke(dp(1), Color.parseColor("#4D1ED760")) }
                        setPadding(dp(10), dp(6), dp(10), dp(6))
                        setOnClickListener {
                            unblockUser(activity, b.uid) {
                                Toast.makeText(activity, "Unblocked ${b.name}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    spring(btnUnblock, 0.92f)
                    row.addView(tc); row.addView(btnUnblock)
                    requestsCol.addView(row)
                }
            }
        }

        openAddFriendSheet = {
            refreshNow(activity)
            renderSearchResultsInsideAddSheet()
            renderRequestsInsideAddSheet()
            addSheet.layoutParams = (addSheet.layoutParams as FrameLayout.LayoutParams).apply { height = addBaseH }
            addBackdrop.visibility = View.VISIBLE
            addBackdrop.alpha = 0f
            addBackdrop.animate().alpha(1f).setDuration(155L).start()
            addSheet.translationY = dp(280).toFloat()
            addSheet.animate().translationY(0f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
        }

        fun launchCreateStoryFlow(onPostedRefresh: () -> Unit) {
            val (allowed, limitMsg) = NovaPremiumSystem.canPostStoryToday(activity)
            if (!allowed) {
                NovaPremiumSystem.showUpgradePromptDialog(
                    activity = activity,
                    featureTitle = "Daily Music Story Limit",
                    reason = limitMsg,
                    recommendedTier = NovaPremiumSystem.TIER_PRO
                ) {
                    NovaPremiumSystem.openPremiumPlansDialog(activity)
                }
                return
            }

            val prefsLocal = PrefsManager(activity)
            val curTrack = NovaMusicEngine.currentTrack
            val baseMap = LinkedHashMap<String, NovaTrack>()
            if (curTrack != null && !curTrack.isLocal) baseMap[curTrack.id] = curTrack
            prefsLocal.getRecentTracks().filterNot { it.isLocal }.take(14).forEach { baseMap.putIfAbsent(it.id, it) }
            prefsLocal.getLikedTracks().filterNot { it.isLocal }.take(10).forEach { baseMap.putIfAbsent(it.id, it) }
            val baseList = baseMap.values.toList()

            val dlg = Dialog(activity)
            dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val sheetH = (screenH * 0.80f).toInt()
            val sheet = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(GLASS_TOP, GLASS_BOT)
                ).apply {
                    val r = dp(28).toFloat()
                    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                    setStroke(dp(1), Color.parseColor("#3EFFFFFF"))
                }
                setPadding(dp(16), dp(10), dp(16), dp(16))
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sheetH)
            }

            // Drag handle pill
            sheet.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(4)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10)
                }
                background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#55FFFFFF")) }
            })

            // Header Row: Title + Quota Chip + Close Button
            val headRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val hCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }
            hCol.addView(TextView(activity).apply {
                text = "Pick a Song for Story"
                setTextColor(Color.WHITE); textSize = 18.5f; setTypeface(null, Typeface.BOLD)
            })
            hCol.addView(TextView(activity).apply {
                text = "${NovaPremiumSystem.getStoryQuotaLabel(activity)} • Auto best-hook audio"
                setTextColor(Color.parseColor("#D4AF37")); textSize = 10.8f; setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(2), 0, 0)
            })
            val btnClosePick = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SOLID_CARD_2); setStroke(dp(1), Color.parseColor("#2AFFFFFF")) }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                    setImageDrawable(glyph("close", Color.WHITE))
                })
                setOnClickListener { dlg.dismiss() }
            }
            spring(btnClosePick, 0.88f)
            headRow.addView(hCol); headRow.addView(btnClosePick)
            sheet.addView(headRow)

            // Live Song Search Bar inside Picker Sheet (search ANY song online OR pick recent/liked!)
            val searchRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(15).toFloat()
                    setColor(SOLID_BG)
                    setStroke(dp(1), Color.parseColor("#30FFFFFF"))
                }
                setPadding(dp(12), dp(2), dp(8), dp(2))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)).apply {
                    topMargin = dp(12); bottomMargin = dp(10)
                }
            }
            searchRow.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply { marginEnd = dp(9) }
                setImageDrawable(glyph("search", GREEN))
            })
            val etSongQ = EditText(activity).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                background = null
                hint = "Search any song or pick below..."
                setHintTextColor(Color.parseColor("#6D7485"))
                setTextColor(Color.WHITE); textSize = 13.5f; setSingleLine(true)
                imeOptions = EditorInfo.IME_ACTION_SEARCH
            }
            val btnClearSongQ = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22FFFFFF")) }
                visibility = View.GONE
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER)
                    setImageDrawable(glyph("close", Color.WHITE))
                })
                setOnClickListener { etSongQ.setText("") }
            }
            searchRow.addView(etSongQ); searchRow.addView(btnClearSongQ)
            sheet.addView(searchRow)

            val tvSectionLbl = TextView(activity).apply {
                text = "RECENT & NOW PLAYING"
                setTextColor(SUB); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
                setPadding(dp(2), 0, 0, dp(8))
            }
            sheet.addView(tvSectionLbl)

            val listScroll = ScrollView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
                isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            }
            val listCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(10)) }
            listScroll.addView(listCol)
            sheet.addView(listScroll)

            fun renderSongRows(tracks: List<NovaTrack>, sectionTitle: String) {
                tvSectionLbl.text = sectionTitle
                listCol.removeAllViews()
                if (tracks.isEmpty()) {
                    listCol.addView(TextView(activity).apply {
                        text = "No songs found yet — type a song name above to search!"
                        setTextColor(SUB); textSize = 12.5f; gravity = Gravity.CENTER
                        setPadding(dp(12), dp(26), dp(12), dp(26))
                    })
                    return
                }
                for (t in tracks) {
                    val isNow = curTrack?.id == t.id
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(16).toFloat()
                            setColor(if (isNow) Color.parseColor("#1D1ED760") else SOLID_CARD)
                            setStroke(dp(1), Color.parseColor(if (isNow) "#551ED760" else "#18FFFFFF"))
                        }
                        setPadding(dp(9), dp(9), dp(10), dp(9))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = dp(8)
                        }
                        setOnClickListener {
                            dlg.dismiss()
                            NovaLiveHub.openSongShareAndStoryStudio(activity, t, initialMode = "STORY") { onPostedRefresh() }
                        }
                    }
                    spring(card, 0.96f)

                    // Rounded Album Artwork Photo
                    val ivArt = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)).apply { marginEnd = dp(12) }
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        outlineProvider = roundOut(11)
                        clipToOutline = true
                    }
                    try {
                        val cachedArt = NovaMusicEngine.getCachedArtPath(activity, t)
                        val src: Any = when {
                            !cachedArt.isNullOrBlank() && java.io.File(cachedArt).exists() -> java.io.File(cachedArt)
                            !t.artworkUrl.isNullOrBlank() -> t.artworkUrl
                            else -> R.drawable.img_music_cover_default
                        }
                        Glide.with(activity).load(src).override(120, 120)
                            .format(DecodeFormat.PREFER_RGB_565).diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                            .dontAnimate().centerCrop().error(R.drawable.img_music_cover_default).into(ivArt)
                    } catch (_: Throwable) { ivArt.setImageResource(R.drawable.img_music_cover_default) }

                    // Song Title + Artist + NOW PLAYING badge
                    val infoCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(10) }
                    }
                    val titleRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                    titleRow.addView(TextView(activity).apply {
                        text = t.title
                        setTextColor(if (isNow) GREEN else Color.WHITE)
                        textSize = 14.2f; setTypeface(null, Typeface.BOLD)
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    if (isNow) {
                        titleRow.addView(TextView(activity).apply {
                            text = "PLAYING"
                            setTextColor(Color.BLACK); textSize = 8.4f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.06f
                            background = GradientDrawable().apply { cornerRadius = dp(6).toFloat(); setColor(GREEN) }
                            setPadding(dp(6), dp(2), dp(6), dp(2))
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(6) }
                        })
                    }
                    infoCol.addView(titleRow)
                    infoCol.addView(TextView(activity).apply {
                        text = t.artist.ifBlank { "NovaMusic" }
                        setTextColor(SUB); textSize = 11.4f
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                        setPadding(0, dp(3), 0, 0)
                    })

                    // Crisp Circular '+' Add Button on Right Side!
                    val btnPlusAdd = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(if (isNow) GREEN else Color.parseColor("#241ED760"))
                            setStroke(dp(1), if (isNow) GREEN else Color.parseColor("#661ED760"))
                        }
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                            setImageDrawable(glyph("plus", if (isNow) Color.BLACK else GREEN))
                        })
                        setOnClickListener {
                            dlg.dismiss()
                            NovaLiveHub.openSongShareAndStoryStudio(activity, t, initialMode = "STORY") { onPostedRefresh() }
                        }
                    }
                    spring(btnPlusAdd, 0.86f)

                    card.addView(ivArt); card.addView(infoCol); card.addView(btnPlusAdd)
                    listCol.addView(card)
                }
            }

            var songSearchTask: Runnable? = null
            etSongQ.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                    val q = s?.toString()?.trim().orEmpty()
                    btnClearSongQ.visibility = if (q.isEmpty()) View.GONE else View.VISIBLE
                    songSearchTask?.let { mainHandler.removeCallbacks(it) }
                    if (q.isEmpty()) {
                        renderSongRows(baseList, "RECENT & NOW PLAYING (${baseList.size})")
                        return
                    }
                    val localMatch = baseList.filter {
                        it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true)
                    }
                    if (localMatch.isNotEmpty()) {
                        renderSongRows(localMatch, "MATCHING RECENT • SEARCHING MORE...")
                    } else {
                        tvSectionLbl.text = "SEARCHING \"$q\"..."
                    }
                    val runSearch = Runnable {
                        NovaMusicEngine.searchOnlineJioSaavnPaged(activity, q, 1) { res ->
                            if (!dlg.isShowing || etSongQ.text.toString().trim() != q) return@searchOnlineJioSaavnPaged
                            val clean = res.filterNot { it.isLocal }.take(16)
                            renderSongRows(clean, "SEARCH RESULTS (${clean.size})")
                        }
                    }
                    songSearchTask = runSearch
                    mainHandler.postDelayed(runSearch, 340L)
                }
                override fun afterTextChanged(s: Editable?) {}
            })

            renderSongRows(baseList, "RECENT & NOW PLAYING (${baseList.size})")
            dlg.setOnDismissListener { songSearchTask?.let { mainHandler.removeCallbacks(it) } }
            dlg.setContentView(sheet)
            dlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setGravity(Gravity.BOTTOM)
                setLayout(WindowManager.LayoutParams.MATCH_PARENT, sheetH)
                setDimAmount(0.72f)
            }
            dlg.show()
            sheet.translationY = dp(240).toFloat()
            sheet.alpha = 0f
            sheet.animate().translationY(0f).alpha(1f).setDuration(210L).setInterpolator(DecelerateInterpolator()).start()
        }

        fun openStoryViewerFor(list: List<NovaLiveHub.MusicStoryItem>, onRefresh: () -> Unit) {
            NovaLiveHub.openMusicStoryViewerDialog(
                activity = activity,
                stories = list,
                onPlayFullSong = { trk ->
                    val q = "${trk.title} ${trk.artist}".trim()
                    NovaMusicEngine.searchOnlineJioSaavnPaged(activity, q, 1) { res ->
                        val match = res.firstOrNull { it.id == trk.id } ?: res.firstOrNull()
                        if (match != null) NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, match)
                    }
                },
                onStoryDeleted = { onRefresh() }
            )
        }

        fun renderMainFriendZone() {
            if (activity.isFinishing || activity.isDestroyed) return
            tvMyIdPillText.text = "ID • ${getMyFriendCode(activity)}"
            tvStoryQuotaChip.text = NovaPremiumSystem.getStoryQuotaLabel(activity)
            addFriendDot.visibility = if (incomingRequests.isNotEmpty()) View.VISIBLE else View.GONE
            if (addBackdrop.visibility == View.VISIBLE) {
                renderRequestsInsideAddSheet()
                if (etAddQuery.text.isNotBlank() && !isSearchingUsers) {
                    renderSearchResultsInsideAddSheet()
                }
            }

            // ---- RENDER 24H MUSIC STORIES STRIP ----
            storiesRow.removeAllViews()
            val myUidNow = resolveMyUid(activity)
            val myStories = NovaLiveHub.getActiveStoriesForUid(myUidNow)
            val myPhoto = resolveMyPhotoUrl(activity)

            fun addStoryBubble(
                label: String,
                photoUrl: String,
                seedKey: String,
                hasStories: Boolean,
                hasUnseen: Boolean,
                isMe: Boolean,
                onTapBubble: () -> Unit,
                onTapPlus: (() -> Unit)? = null
            ) {
                val itemCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(dp(72), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        marginEnd = dp(10)
                    }
                    setOnClickListener { onTapBubble() }
                }
                spring(itemCol, 0.92f)
                val ringBox = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(62), dp(62))
                }
                val ringBorder = FrameLayout(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(60), dp(60), Gravity.CENTER)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(SOLID_CARD)
                        setStroke(
                            dp(if (hasStories) 3 else 1),
                            when {
                                hasUnseen -> Color.parseColor("#D4AF37")
                                hasStories -> GREEN
                                else -> Color.parseColor("#44FFFFFF")
                            }
                        )
                    }
                    setPadding(dp(3), dp(3), dp(3), dp(3))
                }
                val iv = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
                loadAvatar(iv, photoUrl, seedKey)
                ringBorder.addView(iv)
                ringBox.addView(ringBorder)

                if (isMe) {
                    val plusDot = FrameLayout(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.BOTTOM or Gravity.END)
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(GREEN)
                            setStroke(dp(2), SOLID_BG)
                        }
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(12), dp(12), Gravity.CENTER)
                            setImageDrawable(glyph("plus", Color.BLACK))
                        })
                        setOnClickListener { onTapPlus?.invoke() ?: onTapBubble() }
                    }
                    ringBox.addView(plusDot)
                }

                itemCol.addView(ringBox)
                itemCol.addView(TextView(activity).apply {
                    text = label
                    setTextColor(if (hasUnseen || isMe) Color.WHITE else SUB)
                    textSize = 10.6f
                    setTypeface(null, if (hasUnseen) Typeface.BOLD else Typeface.NORMAL)
                    gravity = Gravity.CENTER
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(5), 0, 0)
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                })
                storiesRow.addView(itemCol)
            }

            addStoryBubble(
                label = if (myStories.isNotEmpty()) "Your Story (${myStories.size})" else "Add Story",
                photoUrl = myPhoto,
                seedKey = myUidNow,
                hasStories = myStories.isNotEmpty(),
                hasUnseen = myStories.isNotEmpty(),
                isMe = true,
                onTapBubble = {
                    if (myStories.isNotEmpty()) {
                        openStoryViewerFor(myStories) { renderMainFriendZone() }
                    } else {
                        launchCreateStoryFlow { renderMainFriendZone() }
                    }
                },
                onTapPlus = {
                    launchCreateStoryFlow { renderMainFriendZone() }
                }
            )

            for (fUid in friendUids) {
                val fStories = NovaLiveHub.getActiveStoriesForUid(fUid)
                if (fStories.isEmpty()) continue
                val fp = friendProfiles[fUid]
                val dispName = fp?.name ?: fStories.first().authorName
                val pUrl = fp?.photoUrl?.ifBlank { fStories.first().authorPhotoUrl } ?: fStories.first().authorPhotoUrl
                val unseen = NovaLiveHub.hasUnseenStories(activity, fUid)
                addStoryBubble(
                    label = dispName,
                    photoUrl = pUrl,
                    seedKey = fUid,
                    hasStories = true,
                    hasUnseen = unseen,
                    isMe = false,
                    onTapBubble = { openStoryViewerFor(fStories) { renderMainFriendZone() } }
                )
            }

            invitesContainer.removeAllViews()
            val pendingFriendReqs = incomingRequests.values.sortedByDescending { it.ts }
            for (req in pendingFriendReqs) {
                val rCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor("#2638BDF8"), Color.parseColor("#181A22"))
                    ).apply {
                        cornerRadius = dp(16).toFloat()
                        setStroke(dp(1), Color.parseColor("#667DD3FC"))
                    }
                    setPadding(dp(11), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(9) }
                }
                val ivReq = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
                loadAvatar(ivReq, req.photoUrl, req.uid)
                val rCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                }
                rCol.addView(TextView(activity).apply {
                    text = "${req.name} sent a Friend Request"
                    setTextColor(Color.WHITE); textSize = 12.8f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                rCol.addView(TextView(activity).apply {
                    text = if (req.code.isNotBlank()) "ID • ${req.code}  •  Tap Accept to connect" else "Tap Accept to connect"
                    setTextColor(SKY); textSize = 10.8f; maxLines = 1
                })
                val btnAccMain = TextView(activity).apply {
                    text = "Accept"; setTextColor(Color.BLACK); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(GREEN) }
                    setPadding(dp(11), dp(7), dp(11), dp(7))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                    setOnClickListener {
                        acceptFriendRequest(activity, req) { msg ->
                            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                            renderMainFriendZone()
                        }
                    }
                }
                val btnDecMain = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#24EF4444")) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(12), dp(12), Gravity.CENTER)
                        setImageDrawable(glyph("close", Color.parseColor("#FCA5A5")))
                    })
                    setOnClickListener {
                        declineFriendRequest(activity, req)
                        renderMainFriendZone()
                    }
                }
                spring(btnAccMain, 0.90f)
                rCard.addView(ivReq); rCard.addView(rCol); rCard.addView(btnAccMain); rCard.addView(btnDecMain)
                invitesContainer.addView(rCard)
            }
            val invList = roomInvites.values.sortedByDescending { it.ts }
            for (inv in invList) {
                val card = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor("#241ED760"), Color.parseColor("#181A22"))
                    ).apply {
                        cornerRadius = dp(16).toFloat()
                        setStroke(dp(1), Color.parseColor("#661ED760"))
                    }
                    setPadding(dp(12), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
                }
                val icBox = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#261ED760")) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                        setImageDrawable(glyph("room_invite", GREEN))
                    })
                }
                val col = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                }
                col.addView(TextView(activity).apply {
                    text = "${inv.fromName} invited you"; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD); maxLines = 1
                })
                col.addView(TextView(activity).apply {
                    text = "Room: ${inv.roomName}"; setTextColor(GREEN); textSize = 11f; maxLines = 1
                })
                val btnJoinInv = TextView(activity).apply {
                    text = "Join"; setTextColor(Color.BLACK); textSize = 11.5f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(GREEN) }
                    setPadding(dp(12), dp(7), dp(12), dp(7))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                    setOnClickListener {
                        dismissRoomInvite(activity, inv.id)
                        onClose()
                        onJoinRoomCode(inv.roomCode)
                    }
                }
                val btnDisInv = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1FFFFFFF")) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(12), dp(12), Gravity.CENTER)
                        setImageDrawable(glyph("close", SUB))
                    })
                    setOnClickListener { dismissRoomInvite(activity, inv.id) }
                }
                spring(btnJoinInv, 0.90f)
                card.addView(icBox); card.addView(col); card.addView(btnJoinInv); card.addView(btnDisInv)
                invitesContainer.addView(card)
            }

            val q = etFriendSearch.text.toString().trim().lowercase(Locale.ENGLISH)
            val allFriends = friendUids.map { uid ->
                friendProfiles[uid] ?: FriendProfile(uid, "", "Loading...", "", "Hindi", "Romantic", "", "", "", "", "", false, "", "", 0L)
            }.filter { f ->
                val isHiddenChat = isFriendChatHidden(activity, f.uid)
                val visibleByPrivacy = !isHiddenChat || hiddenChatsUnlockedSession
                visibleByPrivacy && (q.isEmpty() || f.name.lowercase(Locale.ENGLISH).contains(q) || f.friendCode.contains(q))
            }.sortedWith(
                compareByDescending<FriendProfile> { hiddenChatsUnlockedSession && isFriendChatHidden(activity, it.uid) }
                    .thenByDescending { getUnreadChatCountFor(it.uid) > 0 }
                    .thenByDescending { getLocalMessagesWith(activity, it.uid).lastOrNull()?.tsMs ?: 0L }
                    .thenByDescending { it.isActivelyListening() }
                    .thenByDescending { it.isRecentlyOnline() }
                    .thenBy { it.name.lowercase(Locale.ENGLISH) }
            )

            tvFriendsLabel.text = "CHATS & FRIENDS (${allFriends.size})"
            friendsListCol.removeAllViews()

            // WHATSAPP-STYLE SECRET CODE IN SEARCH -> DIRECT 1-TAP UNLOCK (NO EXTRA PIN!) + SMOOTH WA UNLOCK ANIMATION!
            val hAccessModeNow = getHiddenAccessMode(activity)
            val codeSearchEnabled = hAccessModeNow == HIDDEN_ACCESS_CODE_ONLY || hAccessModeNow == HIDDEN_ACCESS_BOTH
            val secretCode = getHiddenChatSecretCode(activity).lowercase(Locale.ENGLISH)
            val matchedSecretWord = codeSearchEnabled && !hiddenChatsUnlockedSession && secretCode.isNotBlank() && q == secretCode && hasAnyHiddenChats(activity)
            if (matchedSecretWord) {
                val hCnt = friendUids.count { isFriendChatHidden(activity, it) }
                val secretCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor("#3310B981"), Color.parseColor("#2A3B82F6"))
                    ).apply {
                        cornerRadius = dp(16).toFloat()
                        setStroke(dp(1), Color.parseColor("#8810B981"))
                    }
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
                    setOnClickListener { v ->
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        // Direct unlock — ZERO extra PIN / Fingerprint!
                        try {
                            val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                            imm?.hideSoftInputFromWindow(etFriendSearch.windowToken, 0)
                        } catch (_: Throwable) {}
                        v.animate().scaleX(1.03f).scaleY(1.03f).setDuration(90L).withEndAction {
                            hiddenChatsUnlockedSession = true
                            justUnlockedHiddenAnim = true
                            etFriendSearch.setText("")
                            scheduleUiNotify()
                        }.start()
                    }
                }
                spring(secretCard, 0.96f)
                secretCard.addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(12) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#3310B981")) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                        setImageDrawable(glyph("unlock", Color.parseColor("#4ADE80")))
                    })
                })
                val scCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                scCol.addView(TextView(activity).apply { text = "Hidden Chats ($hCnt)"; setTextColor(Color.WHITE); textSize = 14.6f; setTypeface(null, Typeface.BOLD) })
                scCol.addView(TextView(activity).apply { text = "Secret code matched • Tap to open"; setTextColor(Color.parseColor("#A7F3D0")); textSize = 11.2f })
                secretCard.addView(scCol)
                secretCard.alpha = 0f; secretCard.translationY = -dp(8).toFloat()
                secretCard.animate().alpha(1f).translationY(0f).setDuration(165L).setInterpolator(DecelerateInterpolator()).start()
                friendsListCol.addView(secretCard)
            }

            // PINNED NOVA AI CHAT ENTRY INSIDE FRIEND ZONE
            if (q.isEmpty() || "nova ai".contains(q)) {
                val aiRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        setColor(Color.parseColor("#11141D"))
                        setStroke(dp(1), Color.parseColor("#66D4AF37"))
                    }
                    setPadding(dp(10), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(10)
                    }
                    setOnClickListener {
                        NovaLiveHub.openNovaAiChatSheet(
                            activity = activity,
                            initialTrack = null,
                            onPlaySong = { trk -> onPlayFriendSong(FriendProfile(uid = "", friendCode = "", name = "Nova AI", photoUrl = "", primaryLang = "Hindi", mood = "Romantic", topArtists = "", nowPlayingId = trk.id, nowPlayingTitle = trk.title, nowPlayingArtist = trk.artist, nowPlayingArt = trk.artworkUrl.orEmpty(), isPlaying = true, roomCode = "", roomName = "", lastSeenMs = System.currentTimeMillis())) }
                        )
                    }
                }
                spring(aiRow, 0.96f)
                val ivAiEmb = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(12) }
                    setImageDrawable(NovaLiveHub.createNovaAiEmblemDrawable())
                }
                val aiCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                }
                val aiTop = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                aiTop.addView(TextView(activity).apply {
                    text = "Nova AI"; setTextColor(Color.WHITE); textSize = 14.8f; setTypeface(null, Typeface.BOLD)
                })
                aiTop.addView(TextView(activity).apply {
                    text = "SMART AI"; setTextColor(Color.parseColor("#0B0C10")); textSize = 8.4f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
                    background = GradientDrawable().apply { cornerRadius = dp(6).toFloat(); setColor(Color.parseColor("#D4AF37")) }
                    setPadding(dp(6), dp(2), dp(6), dp(2))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(7) }
                })
                aiCol.addView(aiTop)
                aiCol.addView(TextView(activity).apply {
                    text = "Songs, playlists, share links & app help • Smart Router"
                    setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.2f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(2), 0, 0)
                })
                val aiGo = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#24D4AF37")); setStroke(dp(1), Color.parseColor("#66D4AF37")) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                        setImageDrawable(FzGlyph("chat", Color.parseColor("#F3D98B")))
                    })
                }
                aiRow.addView(ivAiEmb); aiRow.addView(aiCol); aiRow.addView(aiGo)
                friendsListCol.addView(aiRow)
            }

            val animateRevealThisPass = justUnlockedHiddenAnim && hiddenChatsUnlockedSession
            if (animateRevealThisPass) justUnlockedHiddenAnim = false
            if (hiddenChatsUnlockedSession) {
                val hBar = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor("#2E10B981"), Color.parseColor("#24EC4899"))
                    ).apply {
                        cornerRadius = dp(15).toFloat()
                        setStroke(dp(1), Color.parseColor("#7710B981"))
                    }
                    setPadding(dp(12), dp(9), dp(10), dp(9))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
                }
                val ivUnl = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply { marginEnd = dp(8) }
                    setImageDrawable(glyph("unlock", Color.parseColor("#4ADE80")))
                }
                hBar.addView(ivUnl)
                hBar.addView(TextView(activity).apply {
                    text = "Hidden Chats Unlocked"
                    setTextColor(Color.parseColor("#D1FAE5")); textSize = 12.2f; setTypeface(null, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                val btnReLock = TextView(activity).apply {
                    text = "Lock Now"
                    setTextColor(Color.WHITE); textSize = 10.6f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#EC4899")) }
                    setPadding(dp(10), dp(5), dp(10), dp(5))
                    setOnClickListener {
                        hiddenChatsUnlockedSession = false
                        scheduleUiNotify()
                    }
                }
                hBar.addView(btnReLock)
                if (animateRevealThisPass) {
                    hBar.alpha = 0f; hBar.scaleX = 0.92f; hBar.scaleY = 0.92f; hBar.translationY = -dp(12).toFloat()
                    hBar.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f).setDuration(240L)
                        .setInterpolator(OvershootInterpolator(1.35f)).start()
                    ivUnl.rotation = -32f
                    ivUnl.animate().rotation(0f).setDuration(280L).setInterpolator(OvershootInterpolator(1.8f)).start()
                }
                friendsListCol.addView(hBar)
            }

            if (allFriends.isEmpty()) {
                val empty = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(20).toFloat()
                        setColor(SOLID_CARD)
                        setStroke(dp(1), Color.parseColor("#1CFFFFFF"))
                    }
                    setPadding(dp(22), dp(28), dp(22), dp(26))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                val iconCircle = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)).apply {
                        gravity = Gravity.CENTER_HORIZONTAL
                        bottomMargin = dp(14)
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#1F1ED760"))
                        setStroke(dp(1), Color.parseColor("#441ED760"))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER)
                        setImageDrawable(glyph("user_plus", GREEN))
                    })
                }
                empty.addView(iconCircle)
                empty.addView(TextView(activity).apply {
                    text = if (q.isNotEmpty()) "No matching friend found" else "No friends added yet"
                    setTextColor(Color.WHITE); textSize = 15.5f; setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                })
                empty.addView(TextView(activity).apply {
                    text = if (q.isNotEmpty()) "Try another name or 5-digit User ID." else "Tap the Add Friend button above to search by name or 5-digit User ID."
                    setTextColor(SUB); textSize = 12f; gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER
                    setLineSpacing(dp(2).toFloat(), 1.15f); setPadding(dp(6), dp(6), dp(6), 0)
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                })
                friendsListCol.addView(empty)
                return
            }

            var hiddenRevealStagger = 0
            for (f in allFriends) {
                val listening = f.isActivelyListening()
                val isHiddenRowNow = isFriendChatHidden(activity, f.uid)
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        setColor(SOLID_CARD)
                        setStroke(dp(1), Color.parseColor(if (listening) "#3B1ED760" else "#14FFFFFF"))
                    }
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                    setOnClickListener {
                        openFriendChatDialog(
                            activity = activity,
                            friend = f,
                            onPlaySong = { trk ->
                                onPlayFriendSong(
                                    f.copy(
                                        nowPlayingId = trk.id,
                                        nowPlayingTitle = trk.title,
                                        nowPlayingArtist = trk.artist,
                                        nowPlayingArt = trk.artworkUrl.orEmpty(),
                                        isPlaying = true
                                    )
                                )
                            },
                            onViewProfile = { openUserProfileSheet(f) },
                            onJoinRoomCode = { rCode -> onClose(); onJoinRoomCode(rCode) }
                        )
                    }
                }
                spring(row, 0.97f)
                if (animateRevealThisPass && isHiddenRowNow) {
                    val delayMs = (hiddenRevealStagger++ * 45L).coerceAtMost(220L)
                    row.alpha = 0f; row.translationY = -dp(14).toFloat(); row.scaleX = 0.96f; row.scaleY = 0.96f
                    row.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                        .setStartDelay(delayMs).setDuration(220L)
                        .setInterpolator(PathInterpolator(0.22f, 1f, 0.36f, 1f)).start()
                }

                val fStoriesRow = NovaLiveHub.getActiveStoriesForUid(f.uid)
                val fHasUnseenStory = NovaLiveHub.hasUnseenStories(activity, f.uid)
                val avWrap = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(12) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(SOLID_CARD_2)
                        setStroke(
                            dp(if (fStoriesRow.isNotEmpty()) 3 else 2),
                            when {
                                fHasUnseenStory -> Color.parseColor("#D4AF37")
                                fStoriesRow.isNotEmpty() -> GREEN
                                listening -> GREEN
                                else -> Color.parseColor("#24FFFFFF")
                            }
                        )
                    }
                    setPadding(dp(2), dp(2), dp(2), dp(2))
                    if (fStoriesRow.isNotEmpty()) {
                        setOnClickListener { openStoryViewerFor(fStoriesRow) { renderMainFriendZone() } }
                    }
                }
                val iv = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
                loadAvatar(iv, f.photoUrl, f.uid)
                avWrap.addView(iv)

                val infoCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                }
                val fNameRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                fNameRow.addView(TextView(activity).apply {
                    text = f.name; setTextColor(Color.WHITE); textSize = 14.2f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END; maxWidth = dp(148)
                })
                NovaPremiumSystem.createVerifiedBadgeDrawable(f.planTier)?.let { vb ->
                    fNameRow.addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginStart = dp(5) }
                        setImageDrawable(vb)
                    })
                }
                if (f.planTier != NovaPremiumSystem.TIER_FREE) {
                    val pCol = NovaPremiumSystem.getPlanAccentColor(f.planTier)
                    fNameRow.addView(TextView(activity).apply {
                        text = NovaPremiumSystem.getPlanBadgeText(f.planTier).removePrefix("NOVA ")
                        setTextColor(pCol); textSize = 8.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.06f
                        background = GradientDrawable().apply {
                            cornerRadius = dp(6).toFloat()
                            setColor(Color.argb(28, Color.red(pCol), Color.green(pCol), Color.blue(pCol)))
                            setStroke(dp(1), Color.argb(80, Color.red(pCol), Color.green(pCol), Color.blue(pCol)))
                        }
                        setPadding(dp(5), dp(2), dp(5), dp(2))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(6) }
                    })
                }
                // Crisp Online / Offline Status Dot Icon right beside [ULTRA] / Name!
                val isOnlineNow = f.isRecentlyOnline()
                fNameRow.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginStart = dp(6) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (isOnlineNow) GREEN else Color.parseColor("#64748B"))
                        setStroke(dp(1), if (isOnlineNow) Color.parseColor("#661ED760") else Color.parseColor("#3394A3B8"))
                    }
                })
                val unreadCnt = getUnreadChatCountFor(f.uid)
                if (isFriendChatLocked(activity, f.uid)) {
                    fNameRow.addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginStart = dp(6) }
                        setImageDrawable(glyph("lock", Color.parseColor("#A78BFA")))
                    })
                }
                if (isFriendChatMuted(activity, f.uid)) {
                    fNameRow.addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginStart = dp(5) }
                        setImageDrawable(glyph("bell_off", SUB))
                    })
                }
                infoCol.addView(fNameRow)

                val lastChatMsg = getLastChatMessageWith(activity, f.uid)
                val myUidRow = resolveMyUid(activity)
                val stRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(3) }
                }
                if (listening) {
                    stRow.addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginEnd = dp(5) }
                        setImageDrawable(glyph("eq_bars", GREEN))
                    })
                    stRow.addView(TextView(activity).apply {
                        text = f.nowPlayingTitle; setTextColor(GREEN); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                } else if (f.roomCode.isNotBlank() && isOnlineNow) {
                    stRow.addView(TextView(activity).apply {
                        text = "In Room • ${f.roomName}"; setTextColor(SKY); textSize = 11.4f
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                } else if (lastChatMsg != null && !isFriendChatLocked(activity, f.uid)) {
                    val senderPrefix = when {
                        lastChatMsg.isAiReply || lastChatMsg.senderUid == "__nova_ai__" -> "Nova AI: "
                        lastChatMsg.senderUid == myUidRow -> "You: "
                        else -> ""
                    }
                    val previewBody = when {
                        lastChatMsg.mediaType == "ALBUM" -> "Album (${lastChatMsg.mediaFileName.ifBlank { "Photos" }})${if (lastChatMsg.text.isNotBlank()) " • ${lastChatMsg.text}" else ""}"
                        lastChatMsg.mediaType == "IMAGE" -> "Photo${if (lastChatMsg.text.isNotBlank()) " • ${lastChatMsg.text}" else ""}"
                        lastChatMsg.mediaType == "VIDEO" -> "Video${if (lastChatMsg.text.isNotBlank()) " • ${lastChatMsg.text}" else ""}"
                        lastChatMsg.mediaType == "PDF" -> "PDF • ${lastChatMsg.mediaFileName.ifBlank { "Document.pdf" }}"
                        lastChatMsg.mediaType == "FILE" -> "File • ${lastChatMsg.mediaFileName.ifBlank { "Attachment" }}"
                        lastChatMsg.roomInviteCode.isNotBlank() -> "Room Invite • ${lastChatMsg.roomInviteName.ifBlank { lastChatMsg.roomInviteCode }}"
                        lastChatMsg.songTitle.isNotBlank() -> "Song • ${lastChatMsg.songTitle}"
                        lastChatMsg.text.isNotBlank() -> lastChatMsg.text.replace('\n', ' ').trim()
                        else -> "Message"
                    }
                    stRow.addView(TextView(activity).apply {
                        text = "$senderPrefix$previewBody"
                        setTextColor(if (unreadCnt > 0) Color.WHITE else SUB)
                        textSize = 11.4f
                        setTypeface(null, if (unreadCnt > 0) Typeface.BOLD else Typeface.NORMAL)
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
                    })
                    if (lastChatMsg.tsMs > 0L) {
                        stRow.addView(TextView(activity).apply {
                            text = formatChatClockTime(lastChatMsg.tsMs)
                            setTextColor(if (unreadCnt > 0) SKY else Color.parseColor("#64748B"))
                            textSize = 9.8f
                            setTypeface(null, if (unreadCnt > 0) Typeface.BOLD else Typeface.NORMAL)
                        })
                    }
                } else {
                    stRow.addView(makeCopyableIdChip(f.friendCode, prefix = "ID • ", compact = true))
                }
                infoCol.addView(stRow)

                // Unread New Message Count Badge (Replaces duplicate side Copy button!)
                val unreadSlotView: View? = if (unreadCnt > 0) {
                    TextView(activity).apply {
                        text = if (unreadCnt > 99) "99+" else "$unreadCnt"
                        setTextColor(Color.WHITE)
                        textSize = 11.4f
                        setTypeface(null, Typeface.BOLD)
                        gravity = Gravity.CENTER
                        minWidth = dp(26)
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            intArrayOf(Color.parseColor("#3B82F6"), Color.parseColor("#2563EB"))
                        ).apply {
                            cornerRadius = dp(13).toFloat()
                            setStroke(dp(1), Color.parseColor("#5593C5FD"))
                        }
                        setPadding(dp(7), dp(3), dp(7), dp(3))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(26)).apply {
                            marginEnd = dp(8)
                        }
                    }
                } else null

                val btnInvQuick = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#1F1ED760"))
                        setStroke(dp(1), Color.parseColor("#4D1ED760"))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                        setImageDrawable(glyph("room_invite", GREEN))
                    })
                    setOnClickListener {
                        inviteFriendToRoom(activity, f) { _, msg ->
                            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                spring(btnInvQuick, 0.86f)

                val btnMoreFriend = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginStart = dp(6) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(SOLID_CARD_2)
                        setStroke(dp(1), Color.parseColor("#22FFFFFF"))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                        setImageDrawable(glyph("more_dots", Color.parseColor("#CBD5E1")))
                    })
                    setOnClickListener {
                        val mDlg = Dialog(activity)
                        mDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
                        val sheet = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            background = GradientDrawable(
                                GradientDrawable.Orientation.TOP_BOTTOM,
                                intArrayOf(Color.parseColor("#FA171D2C"), Color.parseColor("#FC0A0D16"))
                            ).apply {
                                val r = dp(26).toFloat()
                                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                                setStroke(dp(1), Color.parseColor("#4AD4AF37"))
                            }
                            setPadding(dp(18), dp(10), dp(18), dp(22))
                        }
                        sheet.addView(View(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply {
                                gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(14)
                            }
                            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#66D4AF37")) }
                        })

                        // Top Friend Mini Header inside Glass Sheet
                        val headRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                            background = GradientDrawable().apply {
                                cornerRadius = dp(16).toFloat()
                                setColor(Color.parseColor("#111623"))
                                setStroke(dp(1), Color.parseColor("#22FFFFFF"))
                            }
                            setPadding(dp(11), dp(10), dp(11), dp(10))
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
                        }
                        val ivShAv = ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(11) }
                            scaleType = ImageView.ScaleType.CENTER_CROP
                        }
                        loadAvatar(ivShAv, f.photoUrl, f.uid)
                        val shCol = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                        }
                        val shNmRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                        shNmRow.addView(TextView(activity).apply {
                            text = f.name; setTextColor(Color.WHITE); textSize = 15.2f; setTypeface(null, Typeface.BOLD)
                            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                        })
                        NovaPremiumSystem.createVerifiedBadgeDrawable(f.planTier)?.let { vb ->
                            shNmRow.addView(ImageView(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginStart = dp(5) }
                                setImageDrawable(vb)
                            })
                        }
                        shCol.addView(shNmRow)
                        shCol.addView(TextView(activity).apply {
                            text = formatFriendLastSeen(f)
                            setTextColor(if (f.isRecentlyOnline()) GREEN else SUB); textSize = 11f
                            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                        })
                        headRow.addView(ivShAv); headRow.addView(shCol)
                        if (f.friendCode.isNotBlank()) headRow.addView(makeCopyableIdChip(f.friendCode, prefix = "ID • ", compact = true))
                        sheet.addView(headRow)

                        fun addSheetAction(iconKind: String, title: String, subtitle: String, tint: Int, iconBg: Int, onTap: () -> Unit) {
                            val item = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                                background = GradientDrawable().apply {
                                    cornerRadius = dp(15).toFloat()
                                    setColor(Color.parseColor("#131826"))
                                    setStroke(dp(1), Color.parseColor("#1AFFFFFF"))
                                }
                                setPadding(dp(11), dp(10), dp(12), dp(10))
                                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
                                setOnClickListener { mDlg.dismiss(); onTap() }
                            }
                            item.addView(FrameLayout(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(11) }
                                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(iconBg) }
                                addView(ImageView(activity).apply {
                                    layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                                    setImageDrawable(glyph(iconKind, tint))
                                })
                            })
                            val tCol = LinearLayout(activity).apply {
                                orientation = LinearLayout.VERTICAL
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            }
                            tCol.addView(TextView(activity).apply { text = title; setTextColor(tint); textSize = 13.6f; setTypeface(null, Typeface.BOLD) })
                            if (subtitle.isNotBlank()) {
                                tCol.addView(TextView(activity).apply { text = subtitle; setTextColor(SUB); textSize = 10.8f })
                            }
                            item.addView(tCol)
                            spring(item, 0.95f)
                            sheet.addView(item)
                        }

                        addSheetAction("chat", "Open Chat", "Send messages, songs or @NovaAI", Color.parseColor("#7DD3FC"), Color.parseColor("#242AABEE")) {
                            openFriendChatDialog(
                                activity = activity,
                                friend = f,
                                onPlaySong = { trk ->
                                    onPlayFriendSong(
                                        f.copy(
                                            nowPlayingId = trk.id,
                                            nowPlayingTitle = trk.title,
                                            nowPlayingArtist = trk.artist,
                                            nowPlayingArt = trk.artworkUrl.orEmpty(),
                                            isPlaying = true
                                        )
                                    )
                                },
                                onViewProfile = { openUserProfileSheet(f) },
                                onJoinRoomCode = { rCode -> onClose(); onJoinRoomCode(rCode) }
                            )
                        }
                        addSheetAction("user_avatar", "View Profile", "Music taste, live song & badges", Color.WHITE, Color.parseColor("#20FFFFFF")) {
                            openUserProfileSheet(f)
                        }
                        addSheetAction("copy", "Copy User ID", f.friendCode.ifBlank { "-----" }, Color.parseColor("#F5D67B"), Color.parseColor("#24D4AF37")) {
                            if (f.friendCode.isNotBlank()) {
                                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Friend ID", f.friendCode))
                                Toast.makeText(activity, "Copied ID: ${f.friendCode}", Toast.LENGTH_SHORT).show()
                            }
                        }
                        addSheetAction("room_invite", "Invite to Live Room", "Listen together in real-time sync", GREEN, Color.parseColor("#221ED760")) {
                            inviteFriendToRoom(activity, f) { _, msg -> Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show() }
                        }
                        val isHidRow = isFriendChatHidden(activity, f.uid)
                        addSheetAction(
                            "eye_off",
                            if (isHidRow) "Unhide Chat" else "Hide Chat",
                            if (isHidRow) "Move back to normal Friend Zone list" else "Pull down list or type secret code in Search to view",
                            Color.parseColor("#F472B6"),
                            Color.parseColor("#24EC4899")
                        ) {
                            if (!isHidRow) {
                                if (getChatLockPin(activity).length != 4) {
                                    showChatLockPinGate(activity, "Create Secret PIN", "Set a 4-digit PIN for Hidden Chats", isSetupMode = true, lightMode = false) {
                                        setFriendChatHidden(activity, f.uid, true)
                                        Toast.makeText(activity, "Chat hidden! Pull down or search your secret code.", Toast.LENGTH_LONG).show()
                                    }
                                } else {
                                    setFriendChatHidden(activity, f.uid, true)
                                    Toast.makeText(activity, "Chat hidden! Pull down or search your secret code.", Toast.LENGTH_LONG).show()
                                }
                            } else {
                                setFriendChatHidden(activity, f.uid, false)
                                Toast.makeText(activity, "${f.name} is visible again", Toast.LENGTH_SHORT).show()
                            }
                        }

                        // Compact Danger Row at bottom: [ Unfriend ] | [ Block ]
                        val dRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(5) }
                        }
                        val bUnf = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#22EF4444")); setStroke(dp(1), Color.parseColor("#44EF4444")) }
                            setPadding(dp(10), dp(11), dp(10), dp(11))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                            addView(ImageView(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(6) }
                                setImageDrawable(glyph("user_minus", Color.parseColor("#FCA5A5")))
                            })
                            addView(TextView(activity).apply { text = "Unfriend"; setTextColor(Color.parseColor("#FCA5A5")); textSize = 12.6f; setTypeface(null, Typeface.BOLD) })
                            setOnClickListener {
                                mDlg.dismiss()
                                showFriendZoneGlassConfirm(
                                    title = "Unfriend ${f.name}?",
                                    subtitle = "Remove ${f.name} from your Friend Zone?",
                                    confirmLabel = "Unfriend",
                                    confirmBg = Color.parseColor("#EF4444")
                                ) {
                                    removeFriend(activity, f.uid) { Toast.makeText(activity, "Removed ${f.name}", Toast.LENGTH_SHORT).show() }
                                }
                            }
                        }
                        val bBlk = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#1DFFFFFF")); setStroke(dp(1), Color.parseColor("#44F87171")) }
                            setPadding(dp(10), dp(11), dp(10), dp(11))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            addView(ImageView(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(6) }
                                setImageDrawable(glyph("block", Color.parseColor("#F87171")))
                            })
                            addView(TextView(activity).apply { text = "Block"; setTextColor(Color.parseColor("#F87171")); textSize = 12.6f; setTypeface(null, Typeface.BOLD) })
                            setOnClickListener {
                                mDlg.dismiss()
                                showFriendZoneGlassConfirm(
                                    title = "Block ${f.name}?",
                                    subtitle = "Remove & block ${f.name} so they can't send messages or requests?",
                                    confirmLabel = "Block",
                                    confirmBg = Color.parseColor("#EF4444")
                                ) {
                                    blockUser(activity, f) { Toast.makeText(activity, "Blocked ${f.name}", Toast.LENGTH_SHORT).show() }
                                }
                            }
                        }
                        spring(bUnf, 0.94f); spring(bBlk, 0.94f)
                        dRow.addView(bUnf); dRow.addView(bBlk)
                        sheet.addView(dRow)

                        mDlg.setContentView(sheet)
                        mDlg.window?.apply {
                            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                            setGravity(Gravity.BOTTOM)
                            setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                            setDimAmount(0.68f)
                        }
                        mDlg.show()
                        sheet.translationY = dp(240).toFloat()
                        sheet.animate().translationY(0f).setDuration(205L).setInterpolator(DecelerateInterpolator()).start()
                    }
                }
                spring(btnMoreFriend, 0.86f)

                row.addView(avWrap); row.addView(infoCol); unreadSlotView?.let { row.addView(it) }; row.addView(btnInvQuick); row.addView(btnMoreFriend)
                friendsListCol.addView(row)
            }
        }

        etFriendSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                btnClearFriendSearch.visibility = if (s.isNullOrBlank()) View.GONE else View.VISIBLE
                renderMainFriendZone()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        overlayBackHandler = {
            when {
                profBackdrop.visibility == View.VISIBLE -> { closeProfileSheet(); true }
                addBackdrop.visibility == View.VISIBLE -> { closeAddSheet(); true }
                else -> false
            }
        }
        uiRefreshCallback = {
            if (root.visibility == View.VISIBLE) {
                if (activeOpenChatFriendUid.isNotEmpty()) {
                    friendZonePendingRefresh = true
                } else {
                    friendZonePendingRefresh = false
                    renderMainFriendZone()
                }
            }
        }
        parentFrame.addView(root)
        return root to { renderMainFriendZone() }
    }

    // ================= VVIP PRECISION VECTOR ICONS (ZERO EMOJIS!) =================

    private class FzGlyph(private val kind: String, tint: Int) : Drawable() {
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint; style = Paint.Style.STROKE; strokeWidth = 2.0f
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tint; style = Paint.Style.FILL }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val s = minOf(b.width(), b.height()).toFloat()
            canvas.save()
            canvas.translate(b.left + (b.width() - s) / 2f, b.top + (b.height() - s) / 2f)
            canvas.scale(s / 24f, s / 24f)
            when (kind) {
                "back" -> {
                    canvas.drawLine(18.5f, 12f, 6.2f, 12f, stroke)
                    canvas.drawPath(Path().apply { moveTo(11.4f, 6.8f); lineTo(6.0f, 12f); lineTo(11.4f, 17.2f) }, stroke)
                }
                "close" -> {
                    canvas.drawLine(6.5f, 6.5f, 17.5f, 17.5f, stroke)
                    canvas.drawLine(17.5f, 6.5f, 6.5f, 17.5f, stroke)
                }
                "plus" -> {
                    canvas.drawLine(12f, 5.2f, 12f, 18.8f, stroke)
                    canvas.drawLine(5.2f, 12f, 18.8f, 12f, stroke)
                }
                "check" -> {
                    canvas.drawPath(Path().apply { moveTo(5.2f, 12.6f); lineTo(9.8f, 17.2f); lineTo(18.8f, 7.6f) }, stroke)
                }
                "copy" -> {
                    canvas.drawRoundRect(RectF(8.5f, 8.5f, 19.2f, 19.2f), 2.2f, 2.2f, stroke)
                    canvas.drawPath(Path().apply {
                        moveTo(15.2f, 8.2f); lineTo(15.2f, 5.5f); lineTo(5.5f, 5.5f); lineTo(5.5f, 15.2f); lineTo(8.2f, 15.2f)
                    }, stroke)
                }
                "search" -> {
                    canvas.drawCircle(10.6f, 10.6f, 6.4f, stroke)
                    canvas.drawLine(15.4f, 15.4f, 20.2f, 20.2f, stroke)
                }
                "eye" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(2.4f, 12f)
                        cubicTo(5.2f, 6.8f, 8.6f, 5.0f, 12f, 5.0f)
                        cubicTo(15.4f, 5.0f, 18.8f, 6.8f, 21.6f, 12f)
                        cubicTo(18.8f, 17.2f, 15.4f, 19.0f, 12f, 19.0f)
                        cubicTo(8.6f, 19.0f, 5.2f, 17.2f, 2.4f, 12f)
                        close()
                    }, stroke)
                    canvas.drawCircle(12f, 12f, 2.7f, fill)
                }
                "clock" -> {
                    canvas.drawCircle(12f, 12f, 8.4f, stroke)
                    canvas.drawLine(12f, 7.2f, 12f, 12.2f, stroke)
                    canvas.drawLine(12f, 12.2f, 15.5f, 14.3f, stroke)
                }
                "user_plus" -> {
                    canvas.drawCircle(9.2f, 8.0f, 3.3f, stroke)
                    canvas.drawPath(Path().apply {
                        moveTo(3.5f, 18.8f); cubicTo(3.5f, 15.4f, 6.1f, 13.8f, 9.2f, 13.8f); cubicTo(12.3f, 13.8f, 14.9f, 15.4f, 14.9f, 18.8f)
                    }, stroke)
                    canvas.drawLine(18.5f, 8.8f, 18.5f, 14.6f, stroke)
                    canvas.drawLine(15.6f, 11.7f, 21.4f, 11.7f, stroke)
                }
                "user_avatar" -> {
                    canvas.drawCircle(12f, 8.5f, 3.8f, fill)
                    canvas.drawPath(Path().apply {
                        moveTo(5.2f, 19.8f); cubicTo(5.2f, 15.8f, 8.2f, 13.8f, 12f, 13.8f)
                        cubicTo(15.8f, 13.8f, 18.8f, 15.8f, 18.8f, 19.8f); close()
                    }, fill)
                }
                "room_invite" -> {
                    canvas.drawCircle(12f, 12f, 2.4f, fill)
                    canvas.drawArc(RectF(7.2f, 7.2f, 16.8f, 16.8f), -46f, 92f, false, stroke)
                    canvas.drawArc(RectF(7.2f, 7.2f, 16.8f, 16.8f), 134f, 92f, false, stroke)
                    canvas.drawArc(RectF(3.6f, 3.6f, 20.4f, 20.4f), -46f, 92f, false, stroke)
                    canvas.drawArc(RectF(3.6f, 3.6f, 20.4f, 20.4f), 134f, 92f, false, stroke)
                }
                "eq_bars" -> {
                    canvas.drawRoundRect(RectF(3.6f, 11f, 7.2f, 20.4f), 1.5f, 1.5f, fill)
                    canvas.drawRoundRect(RectF(10.2f, 4.4f, 13.8f, 20.4f), 1.5f, 1.5f, fill)
                    canvas.drawRoundRect(RectF(16.8f, 8.6f, 20.4f, 20.4f), 1.5f, 1.5f, fill)
                }
                "headphones" -> {
                    canvas.drawArc(RectF(4.4f, 4.8f, 19.6f, 19.6f), 180f, 180f, false, stroke)
                    canvas.drawRoundRect(RectF(3.8f, 12.2f, 7.8f, 19.2f), 2.0f, 2.0f, fill)
                    canvas.drawRoundRect(RectF(16.2f, 12.2f, 20.2f, 19.2f), 2.0f, 2.0f, fill)
                }
                "trash" -> {
                    canvas.drawLine(5.4f, 6.6f, 18.6f, 6.6f, stroke)
                    canvas.drawLine(9.5f, 4.0f, 14.5f, 4.0f, stroke)
                    canvas.drawRoundRect(RectF(7.0f, 6.6f, 17.0f, 19.6f), 1.8f, 1.8f, stroke)
                }
                "more_dots" -> {
                    canvas.drawCircle(12f, 5.8f, 1.7f, fill)
                    canvas.drawCircle(12f, 12f, 1.7f, fill)
                    canvas.drawCircle(12f, 18.2f, 1.7f, fill)
                }
                "user_minus" -> {
                    canvas.drawCircle(9.2f, 8.0f, 3.3f, stroke)
                    canvas.drawPath(Path().apply {
                        moveTo(3.5f, 18.8f); cubicTo(3.5f, 15.4f, 6.1f, 13.8f, 9.2f, 13.8f); cubicTo(12.3f, 13.8f, 14.9f, 15.4f, 14.9f, 18.8f)
                    }, stroke)
                    canvas.drawLine(15.6f, 11.7f, 21.4f, 11.7f, stroke)
                }
                "send" -> {
                    val p = Path().apply {
                        moveTo(4.2f, 12f); lineTo(20.2f, 4.6f); lineTo(16.2f, 19.6f); lineTo(11.4f, 14.0f); close()
                    }
                    canvas.drawPath(p, fill)
                }
                "chat" -> {
                    canvas.drawRoundRect(RectF(4.2f, 4.8f, 19.8f, 16.4f), 3.4f, 3.4f, stroke)
                    canvas.drawPath(Path().apply { moveTo(8.4f, 16.4f); lineTo(6.2f, 20.0f); lineTo(11.8f, 16.4f) }, stroke)
                }
                "block" -> {
                    canvas.drawCircle(12f, 12f, 8.2f, stroke)
                    canvas.drawLine(6.4f, 6.4f, 17.6f, 17.6f, stroke)
                }
                "play" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(7.8f, 5.2f); lineTo(19.2f, 12f); lineTo(7.8f, 18.8f); close()
                    }, fill)
                }
                "pause" -> {
                    canvas.drawRoundRect(RectF(6.8f, 5.2f, 10.5f, 18.8f), 1.4f, 1.4f, fill)
                    canvas.drawRoundRect(RectF(13.5f, 5.2f, 17.2f, 18.8f), 1.4f, 1.4f, fill)
                }
                "circle_ellipsis" -> {
                    canvas.drawCircle(12f, 12f, 8.8f, stroke)
                    canvas.drawCircle(8.4f, 12f, 1.25f, fill)
                    canvas.drawCircle(12f, 12f, 1.25f, fill)
                    canvas.drawCircle(15.6f, 12f, 1.25f, fill)
                }
                "circle_arrow_up" -> {
                    canvas.drawCircle(12f, 12f, 8.8f, stroke)
                    canvas.drawLine(12f, 15.8f, 12f, 8.4f, stroke)
                    canvas.drawPath(Path().apply { moveTo(8.8f, 11.4f); lineTo(12f, 8.2f); lineTo(15.2f, 11.4f) }, stroke)
                }
                "circle_check" -> {
                    canvas.drawCircle(12f, 12f, 8.8f, stroke)
                    canvas.drawPath(Path().apply { moveTo(8.5f, 12.2f); lineTo(11.0f, 14.7f); lineTo(15.8f, 9.6f) }, stroke)
                }
                "circle_check_big" -> {
                    // Lucide circle-check-big: open arc circle with crisp tick breaking out top-right!
                    canvas.drawArc(RectF(3.2f, 3.2f, 20.8f, 20.8f), 8f, 304f, false, stroke)
                    canvas.drawPath(Path().apply { moveTo(9.0f, 11.6f); lineTo(12.0f, 14.6f); lineTo(20.6f, 5.8f) }, stroke)
                }
                "moon" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(19.5f, 14.5f)
                        cubicTo(17.6f, 15.3f, 15.4f, 15.1f, 13.6f, 13.9f)
                        cubicTo(11.1f, 12.2f, 10.2f, 8.8f, 11.5f, 6.0f)
                        cubicTo(11.8f, 5.3f, 12.2f, 4.7f, 12.7f, 4.2f)
                        cubicTo(8.4f, 4.5f, 5.0f, 8.1f, 5.0f, 12.5f)
                        cubicTo(5.0f, 17.1f, 8.7f, 20.8f, 13.3f, 20.8f)
                        cubicTo(16.3f, 20.8f, 18.9f, 19.2f, 20.3f, 16.8f)
                        close()
                    }, stroke)
                }
                "sun" -> {
                    canvas.drawCircle(12f, 12f, 4.0f, stroke)
                    canvas.drawLine(12f, 3.5f, 12f, 5.6f, stroke)
                    canvas.drawLine(12f, 18.4f, 12f, 20.5f, stroke)
                    canvas.drawLine(3.5f, 12f, 5.6f, 12f, stroke)
                    canvas.drawLine(18.4f, 12f, 20.5f, 12f, stroke)
                    canvas.drawLine(6.0f, 6.0f, 7.5f, 7.5f, stroke)
                    canvas.drawLine(16.5f, 16.5f, 18.0f, 18.0f, stroke)
                    canvas.drawLine(18.0f, 6.0f, 16.5f, 7.5f, stroke)
                    canvas.drawLine(7.5f, 16.5f, 6.0f, 18.0f, stroke)
                }
                "smiley" -> {
                    canvas.drawCircle(12f, 12f, 8.8f, stroke)
                    canvas.drawCircle(9.0f, 9.8f, 1.15f, fill)
                    canvas.drawCircle(15.0f, 9.8f, 1.15f, fill)
                    canvas.drawArc(RectF(7.6f, 9.0f, 16.4f, 16.8f), 20f, 140f, false, stroke)
                }
                "keyboard" -> {
                    canvas.drawRoundRect(RectF(3.2f, 6.2f, 20.8f, 17.8f), 2.4f, 2.4f, stroke)
                    canvas.drawCircle(7.2f, 10.0f, 0.9f, fill)
                    canvas.drawCircle(10.4f, 10.0f, 0.9f, fill)
                    canvas.drawCircle(13.6f, 10.0f, 0.9f, fill)
                    canvas.drawCircle(16.8f, 10.0f, 0.9f, fill)
                    canvas.drawLine(7.8f, 14.4f, 16.2f, 14.4f, stroke)
                }
                "bell" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(6.2f, 16.0f)
                        lineTo(6.2f, 10.5f)
                        cubicTo(6.2f, 7.0f, 8.8f, 4.6f, 12f, 4.6f)
                        cubicTo(15.2f, 4.6f, 17.8f, 7.0f, 17.8f, 10.5f)
                        lineTo(17.8f, 16.0f)
                    }, stroke)
                    canvas.drawLine(4.4f, 16.2f, 19.6f, 16.2f, stroke)
                    canvas.drawArc(RectF(9.8f, 17.2f, 14.2f, 20.6f), 0f, 180f, false, stroke)
                }
                "bell_off" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(6.2f, 16.0f)
                        lineTo(6.2f, 10.5f)
                        cubicTo(6.2f, 7.2f, 8.8f, 4.8f, 12f, 4.8f)
                        cubicTo(15.2f, 4.8f, 17.8f, 7.2f, 17.8f, 10.5f)
                        lineTo(17.8f, 16.0f)
                    }, stroke)
                    canvas.drawLine(4.4f, 16.2f, 19.6f, 16.2f, stroke)
                    canvas.drawLine(4.2f, 4.2f, 19.8f, 19.8f, stroke)
                }
                "lock" -> {
                    canvas.drawRoundRect(RectF(5.2f, 10.6f, 18.8f, 19.8f), 2.8f, 2.8f, stroke)
                    canvas.drawPath(Path().apply {
                        moveTo(8.2f, 10.6f)
                        lineTo(8.2f, 7.8f)
                        cubicTo(8.2f, 5.4f, 9.9f, 4.0f, 12f, 4.0f)
                        cubicTo(14.1f, 4.0f, 15.8f, 5.4f, 15.8f, 7.8f)
                        lineTo(15.8f, 10.6f)
                    }, stroke)
                    canvas.drawCircle(12f, 15.0f, 1.3f, fill)
                }
                "unlock" -> {
                    canvas.drawRoundRect(RectF(5.2f, 10.6f, 18.8f, 19.8f), 2.8f, 2.8f, stroke)
                    canvas.drawPath(Path().apply {
                        moveTo(8.2f, 10.6f)
                        lineTo(8.2f, 7.6f)
                        cubicTo(8.2f, 5.4f, 9.9f, 4.0f, 12f, 4.0f)
                        cubicTo(13.8f, 4.0f, 15.2f, 5.0f, 15.6f, 6.6f)
                    }, stroke)
                    canvas.drawCircle(12f, 15.0f, 1.3f, fill)
                }
                "music_note" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(10f, 17.5f); lineTo(10f, 6.8f); lineTo(18.5f, 5.0f); lineTo(18.5f, 15.5f)
                    }, stroke)
                    canvas.drawCircle(7.8f, 17.6f, 2.3f, fill)
                    canvas.drawCircle(16.2f, 15.8f, 2.3f, fill)
                }
                "volume" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(4.2f, 9.6f); lineTo(8.2f, 9.6f); lineTo(13.0f, 5.6f)
                        lineTo(13.0f, 18.4f); lineTo(8.2f, 14.4f); lineTo(4.2f, 14.4f); close()
                    }, stroke)
                    canvas.drawArc(RectF(12.2f, 8.2f, 17.6f, 15.8f), -52f, 104f, false, stroke)
                    canvas.drawArc(RectF(14.0f, 5.4f, 20.6f, 18.6f), -52f, 104f, false, stroke)
                }
                "volume_off" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(4.2f, 9.6f); lineTo(8.2f, 9.6f); lineTo(13.0f, 5.6f)
                        lineTo(13.0f, 18.4f); lineTo(8.2f, 14.4f); lineTo(4.2f, 14.4f); close()
                    }, stroke)
                    canvas.drawLine(15.6f, 9.2f, 20.4f, 14.8f, stroke)
                    canvas.drawLine(20.4f, 9.2f, 15.6f, 14.8f, stroke)
                }
                "attach" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(18.5f, 10.5f)
                        lineTo(10.8f, 18.2f)
                        cubicTo(9.0f, 20.0f, 6.2f, 20.0f, 4.5f, 18.2f)
                        cubicTo(2.8f, 16.5f, 2.8f, 13.7f, 4.5f, 12.0f)
                        lineTo(13.2f, 3.3f)
                        cubicTo(14.4f, 2.1f, 16.4f, 2.1f, 17.6f, 3.3f)
                        cubicTo(18.8f, 4.5f, 18.8f, 6.5f, 17.6f, 7.7f)
                        lineTo(9.2f, 16.1f)
                        cubicTo(8.6f, 16.7f, 7.6f, 16.7f, 7.0f, 16.1f)
                        cubicTo(6.4f, 15.5f, 6.4f, 14.5f, 7.0f, 13.9f)
                        lineTo(14.2f, 6.7f)
                    }, stroke)
                }
                "font" -> {
                    canvas.drawLine(5.5f, 19.0f, 11.2f, 5.0f, stroke)
                    canvas.drawLine(11.2f, 5.0f, 16.9f, 19.0f, stroke)
                    canvas.drawLine(7.6f, 14.4f, 14.8f, 14.4f, stroke)
                    canvas.drawLine(18.5f, 12.0f, 18.5f, 19.0f, stroke)
                    canvas.drawCircle(18.5f, 9.2f, 1.1f, fill)
                }
                "file_doc" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(6.0f, 3.4f); lineTo(14.2f, 3.4f); lineTo(18.2f, 7.4f)
                        lineTo(18.2f, 20.6f); lineTo(6.0f, 20.6f); close()
                    }, stroke)
                    canvas.drawLine(9.0f, 12.0f, 15.2f, 12.0f, stroke)
                    canvas.drawLine(9.0f, 15.8f, 13.8f, 15.8f, stroke)
                }
                "photo_img" -> {
                    canvas.drawRoundRect(RectF(3.6f, 4.4f, 20.4f, 19.6f), 2.8f, 2.8f, stroke)
                    canvas.drawCircle(8.6f, 9.2f, 1.6f, fill)
                    canvas.drawPath(Path().apply {
                        moveTo(4.4f, 17.6f); lineTo(9.8f, 12.4f); lineTo(13.6f, 16.0f); lineTo(16.4f, 13.4f); lineTo(19.6f, 17.6f)
                    }, stroke)
                }
                "eye_off" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(3.2f, 12.0f); quadTo(12.0f, 4.2f, 20.8f, 12.0f)
                        quadTo(12.0f, 19.8f, 3.2f, 12.0f)
                    }, stroke)
                    canvas.drawCircle(12.0f, 12.0f, 2.6f, stroke)
                    canvas.drawLine(4.2f, 4.2f, 19.8f, 19.8f, stroke)
                }
                "arrow_up" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(6.5f, 14.5f); lineTo(12.0f, 8.8f); lineTo(17.5f, 14.5f)
                    }, stroke)
                }
                "arrow_down" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(6.5f, 9.5f); lineTo(12.0f, 15.2f); lineTo(17.5f, 9.5f)
                    }, stroke)
                }
                "key_pin" -> {
                    canvas.drawCircle(8.6f, 12.0f, 3.8f, stroke)
                    canvas.drawLine(12.4f, 12.0f, 20.4f, 12.0f, stroke)
                    canvas.drawLine(17.2f, 12.0f, 17.2f, 15.4f, stroke)
                    canvas.drawLine(20.0f, 12.0f, 20.0f, 14.8f, stroke)
                }
                "fingerprint" -> {
                    canvas.drawArc(RectF(5.0f, 4.2f, 19.0f, 18.2f), 205f, 130f, false, stroke)
                    canvas.drawArc(RectF(7.4f, 6.8f, 16.6f, 16.4f), 195f, 155f, false, stroke)
                    canvas.drawArc(RectF(9.8f, 9.4f, 14.2f, 14.4f), 190f, 170f, false, stroke)
                    canvas.drawLine(12.0f, 11.8f, 12.0f, 19.8f, stroke)
                    canvas.drawLine(8.8f, 13.8f, 8.8f, 18.8f, stroke)
                    canvas.drawLine(15.2f, 13.8f, 15.2f, 18.4f, stroke)
                }
            }
            canvas.restore()
        }

        override fun setAlpha(a: Int) { stroke.alpha = a; fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { stroke.colorFilter = cf; fill.colorFilter = cf }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
