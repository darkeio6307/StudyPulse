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
 * NovaFriendZone v3.4 — Modular Social Hub (Friends, Directory, Live Presence, Drafts, Pins, Voice & View-Once)
 * Chat Engine -> NovaChatEngine.kt | 144Hz Virtualized Chat UI -> NovaChatUi.kt
 */
object NovaFriendZone {

    private const val PREFS_NAME = "novapulse_friend_zone_v1"
    private const val INVITE_CHANNEL_ID = "novapulse_room_invites_v1"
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
        val isOnline: Boolean = true,
        val oneSignalSubId: String = "",
        val e2eePubKey: String = "",
        val e2eeKeyId: String = ""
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

    internal val mainHandler = Handler(Looper.getMainLooper())
    internal val ioExec = Executors.newSingleThreadExecutor()

    @Volatile private var initialized = false
    @Volatile internal var appCtx: Context? = null
    @Volatile private var listenersAttached = false
    @Volatile private var listenersUid: String = ""

    @Volatile private var directoryCache: List<FriendProfile> = emptyList()
    @Volatile internal var directoryCacheTs: Long = 0L

    data class BlockedUserItem(
        val uid: String,
        val code: String,
        val name: String,
        val ts: Long
    )

    internal val friendUids = ConcurrentHashMap.newKeySet<String>()
    internal val friendProfiles = ConcurrentHashMap<String, FriendProfile>()
    private val blockedUsers = ConcurrentHashMap<String, BlockedUserItem>()
    private val observedFriendProfiles = ConcurrentHashMap.newKeySet<String>()
    private val incomingRequests = ConcurrentHashMap<String, FriendRequestItem>()
    private val sentRequests = ConcurrentHashMap<String, FriendRequestItem>()
    private val roomInvites = ConcurrentHashMap<String, RoomInviteItem>()
    private val notifiedInviteIds = ConcurrentHashMap.newKeySet<String>()
    private val notifiedFriendReqIds = ConcurrentHashMap.newKeySet<String>()
    private val activeFriendListeners = CopyOnWriteArrayList<Pair<DatabaseReference, ValueEventListener>>()

    internal val badgeListeners = LinkedHashSet<() -> Unit>()
    private var uiRefreshCallback: (() -> Unit)? = null
    @Volatile internal var friendZonePendingRefresh: Boolean = false
    private var overlayBackHandler: (() -> Boolean)? = null
    private var lastPushedPresenceKey = ""
    @Volatile internal var lastPushedPresenceAtMs = 0L
    @Volatile internal var isAppInForeground: Boolean = true
    @Volatile private var onDisconnectArmedUid: String = ""
    @Volatile internal var activeChatOnForegroundResume: (() -> Unit)? = null
    @Volatile private var hiddenChatsUnlockedSession: Boolean = false
    internal val profileChangeListeners = CopyOnWriteArrayList<(String) -> Unit>()

    // ================= PUBLIC CHAT FACADE (100% BACKWARD-COMPATIBLE DELEGATES) =================
    fun setChatMediaPickerTrigger(trigger: ((Array<String>) -> Unit)?) = NovaChatEngine.setChatMediaPickerTrigger(trigger)
    fun deliverPickedChatMediaUris(ctx: Context, uris: List<Uri>) = NovaChatEngine.deliverPickedChatMediaUris(ctx, uris)
    fun getLocalMessagesWith(ctx: Context, friendUid: String): List<DirectChatMessage> = NovaChatEngine.getLocalMessagesWith(ctx, friendUid)
    fun getLastChatMessageWith(ctx: Context, friendUid: String): DirectChatMessage? = NovaChatEngine.getLastChatMessageWith(ctx, friendUid)
    fun getUnreadChatCountFor(friendUid: String): Int = NovaChatEngine.getUnreadChatCountFor(friendUid)
    fun getTotalUnreadChatCount(): Int = NovaChatEngine.getTotalUnreadChatCount()
    fun clearLocalChatWith(ctx: Context, friendUid: String) = NovaChatEngine.clearLocalChatWith(ctx, friendUid)
    fun handleIncomingPushFromBackground(ctx: Context, data: JSONObject): Boolean = NovaChatEngine.handleIncomingPushFromBackground(ctx, data)
    fun openChatByUidWhenReady(activity: Activity, friendUid: String, fallbackName: String = "", onPlaySong: (NovaTrack) -> Unit = { NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, it) }) = NovaChatEngine.openChatByUidWhenReady(activity, friendUid, fallbackName, onPlaySong)
    fun attachIncomingChatBridgeOnly(ctx: Context) = NovaChatEngine.attachIncomingChatBridgeOnly(ctx)
    fun sendDirectMessageToFriend(ctx: Context, friend: FriendProfile, text: String, song: NovaTrack? = null, replyToId: String = "", replyToSender: String = "", replyToPreview: String = "", replyIsQuote: Boolean = false, roomInviteCode: String = "", roomInviteName: String = "", skipOpenChatNotify: Boolean = false, useMarkdown: Boolean = false): DirectChatMessage = NovaChatEngine.sendDirectMessageToFriend(ctx, friend, text, song, replyToId, replyToSender, replyToPreview, replyIsQuote, roomInviteCode, roomInviteName, skipOpenChatNotify, false, useMarkdown)
    fun isChatSoundEnabled(ctx: Context): Boolean = NovaChatEngine.isChatSoundEnabled(ctx)
    fun setChatSoundEnabled(ctx: Context, enabled: Boolean) = NovaChatEngine.setChatSoundEnabled(ctx, enabled)
    fun isFriendChatMuted(ctx: Context, friendUid: String): Boolean = NovaChatEngine.isFriendChatMuted(ctx, friendUid)
    fun setFriendChatMuted(ctx: Context, friendUid: String, muted: Boolean) = NovaChatEngine.setFriendChatMuted(ctx, friendUid, muted)
    fun isFriendChatLocked(ctx: Context, friendUid: String): Boolean = NovaChatEngine.isFriendChatLocked(ctx, friendUid)
    fun setFriendChatLocked(ctx: Context, friendUid: String, locked: Boolean) = NovaChatEngine.setFriendChatLocked(ctx, friendUid, locked)
    fun isFriendChatHidden(ctx: Context, friendUid: String): Boolean = NovaChatEngine.isFriendChatHidden(ctx, friendUid)
    fun setFriendChatHidden(ctx: Context, friendUid: String, hidden: Boolean) = NovaChatEngine.setFriendChatHidden(ctx, friendUid, hidden)
    fun hasAnyHiddenChats(ctx: Context): Boolean = NovaChatEngine.hasAnyHiddenChats(ctx)
    fun processPendingMediaDeletesAsync(ctx: Context) = NovaChatEngine.processPendingMediaDeletesAsync(ctx)
    fun openFriendChatDialog(activity: Activity, friend: FriendProfile, onPlaySong: (NovaTrack) -> Unit, onViewProfile: (() -> Unit)? = null, onJoinRoomCode: ((String) -> Unit)? = null) = NovaChatUi.openFriendChatDialog(activity, friend, onPlaySong, onViewProfile, onJoinRoomCode)
    fun getChatDraftFor(ctx: Context, friendUid: String): String = NovaChatEngine.getChatDraftFor(ctx, friendUid)
    fun setChatDraftFor(ctx: Context, friendUid: String, draft: String) = NovaChatEngine.setChatDraftFor(ctx, friendUid, draft)
    fun getPinnedMessageIdFor(ctx: Context, friendUid: String): String = NovaChatEngine.getPinnedMessageIdFor(ctx, friendUid)

    fun resetForAccountSwitch() {
        NovaChatEngine.resetChatStateForAccountSwitch()
        friendUids.clear()
        friendProfiles.clear()
        blockedUsers.clear()
        observedFriendProfiles.clear()
        incomingRequests.clear()
        sentRequests.clear()
        roomInvites.clear()
        notifiedInviteIds.clear()
        localFriendsHydratedUid = ""
        detachRealtimeListeners()
        notifiedFriendReqIds.clear()
        lastPushedPresenceKey = ""
        lastPushedPresenceAtMs = 0L
        directoryCacheTs = 0L
    }

    fun onAppForegroundChanged(ctx: Context, foreground: Boolean) {
        isAppInForeground = foreground
        if (foreground) {
            appCtx = ctx.applicationContext
            if (NovaChatEngine.activeOpenChatFriendUid.isNotBlank()) {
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

    internal fun cleanProfileSongTitle(raw: String): String =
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

    internal fun scheduleUiNotify() {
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
        val isSystemMsg: Boolean = false,
        val isForwarded: Boolean = false,
        val voiceDurationMs: Long = 0L,
        val voiceWaveform: String = "",
        val isViewOnce: Boolean = false,
        val viewOnceOpenedAtMs: Long = 0L,
        val useMarkdown: Boolean = false
    )

    // ================= INSTANT 0ms LOCAL FRIEND & CHAT LIST CACHE =================

    @Volatile private var localFriendsHydratedUid: String = ""

    private fun friendsCacheKey(uid: String) = "cached_friends_v2_${safeKey(uid)}"
    private fun unreadCacheKey(uid: String) = "cached_unread_v2_${safeKey(uid)}"

    internal fun hydrateFriendsFromLocalCache(ctx: Context) {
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
                        authUid = o.optString("authUid", ""),
                        oneSignalSubId = o.optString("oneSignalSubId", ""),
                        e2eePubKey = o.optString("e2eePubKey", ""),
                        e2eeKeyId = o.optString("e2eeKeyId", "")
                    )
                }
            }
            val uRaw = sp.getString(unreadCacheKey(myUid), "{}") ?: "{}"
            val uObj = JSONObject(uRaw)
            val keys = uObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val cnt = uObj.optInt(k, 0)
                if (cnt > 0 && !NovaChatEngine.unreadChatCounts.containsKey(k)) {
                    NovaChatEngine.unreadChatCounts[k] = cnt
                }
            }
            NovaChatEngine.hydrateUnreadReactionsFromCache(ctx)
        } catch (_: Throwable) {}
    }

    internal fun saveFriendsToLocalCacheAsync(ctx: Context) {
        val app = ctx.applicationContext
        val myUid = resolveMyUid(app)
        if (myUid.isBlank()) return
        val uidsSnap = friendUids.toList()
        val profSnap = uidsSnap.map { u ->
            friendProfiles[u] ?: FriendProfile(u, "", "Friend", "", "Hindi", "Romantic", "", "", "", "", "", false, "", "", 0L)
        }
        val unreadSnap = HashMap(NovaChatEngine.unreadChatCounts)
        NovaChatEngine.saveUnreadReactionsToCacheAsync(app)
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
                        put("oneSignalSubId", p.oneSignalSubId)
                        if (p.e2eePubKey.isNotBlank()) put("e2eePubKey", p.e2eePubKey)
                        if (p.e2eeKeyId.isNotBlank()) put("e2eeKeyId", p.e2eeKeyId)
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

    fun getUnreadReactionCountFor(friendUid: String): Int = NovaChatEngine.getUnreadReactionCountFor(friendUid)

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
            syncMusicProfilePhotoToCloudAsync(app, force = false)
            pushMyProfileAndPresence(app)
            NovaChatEngine.prewarmTopVipEmojisAsync(app)
            attachRealtimeListeners(app)
            NovaChatEngine.attachEphemeralChatBridgeListener(app)
            processPendingMediaDeletesAsync(app)
        }
    }

    fun refreshNow(ctx: Context) {
        val app = ctx.applicationContext
        appCtx = app
        ioExec.execute {
            ensureMyCodeRegistered(app)
            syncMusicProfilePhotoToCloudAsync(app, force = false)
            pushMyProfileAndPresence(app, force = true)
            val uid = resolveMyUid(app)
            if (!listenersAttached || listenersUid != uid) {
                attachRealtimeListeners(app)
            } else {
                forcePullMySocialStateOnce(app, uid)
            }
            NovaChatEngine.attachEphemeralChatBridgeListener(app)
            NovaChatEngine.forcePullChatInboxOnce(app)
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

    internal fun fPrefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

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

    internal fun resolveMyName(ctx: Context): String {
        val prefs = PrefsManager(ctx)
        val fromHelper = try { WidgetRefreshHelper.resolveFullUserName(ctx, prefs) } catch (_: Throwable) { "" }
        if (fromHelper.isNotBlank() && !fromHelper.equals("Student", true)) return fromHelper
        val u = try { NovaCloudHub.getCurrentUser() } catch (_: Throwable) { null }
        return u?.displayName?.takeIf { it.isNotBlank() }
            ?: u?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "Listener"
    }

    private val pfpUploadInFlight = java.util.concurrent.atomic.AtomicBoolean(false)

    private fun buildMusicPfpSourceSig(raw: String): String {
        if (raw.isBlank()) return ""
        return try {
            if (!raw.startsWith("http", ignoreCase = true) && !raw.startsWith("content://", ignoreCase = true)) {
                val path = if (raw.startsWith("file://", ignoreCase = true)) Uri.parse(raw).path.orEmpty() else raw
                val f = java.io.File(path)
                if (f.exists()) "$raw|${f.length()}|${f.lastModified()}" else raw
            } else raw
        } catch (_: Throwable) { raw }
    }

    fun syncMusicProfilePhotoToCloudAsync(ctx: Context, force: Boolean = false) {
        val app = ctx.applicationContext
        val raw = try { PrefsManager(app).devPhotoUri?.trim().orEmpty() } catch (_: Throwable) { "" }
        val sp = fPrefs(app)
        if (raw.isBlank()) {
            if (sp.getString("music_pfp_cloud_url", "").orEmpty().isNotBlank()) {
                sp.edit().remove("music_pfp_cloud_src").remove("music_pfp_cloud_url").apply()
                pushMyProfileAndPresence(app, force = true)
            }
            return
        }
        val sig = buildMusicPfpSourceSig(raw)
        if (raw.startsWith("http", ignoreCase = true)) {
            if (sp.getString("music_pfp_cloud_url", "") != raw) {
                sp.edit().putString("music_pfp_cloud_src", sig).putString("music_pfp_cloud_url", raw).apply()
                pushMyProfileAndPresence(app, force = true)
            }
            return
        }
        val savedSrc = sp.getString("music_pfp_cloud_src", "").orEmpty()
        val savedUrl = sp.getString("music_pfp_cloud_url", "").orEmpty()
        if (!force && savedSrc == sig && savedUrl.startsWith("http")) return
        if (!pfpUploadInFlight.compareAndSet(false, true)) return

        NovaChatEngine.mediaUploadExec.execute {
            var tmpFile: java.io.File? = null
            try {
                val decoded: Bitmap? = when {
                    raw.startsWith("content://", ignoreCase = true) || raw.startsWith("file://", ignoreCase = true) -> {
                        NovaChatEngine.decodeBitmapWithExifSafe(app, Uri.parse(raw), 512)
                    }
                    else -> {
                        val f = java.io.File(raw)
                        if (f.exists()) NovaChatEngine.decodeBitmapWithExifSafe(app, Uri.fromFile(f), 512)
                            ?: BitmapFactory.decodeFile(f.absolutePath)
                        else null
                    }
                }
                if (decoded != null && !decoded.isRecycled) {
                    val side = minOf(decoded.width, decoded.height).coerceAtLeast(1)
                    val sx = ((decoded.width - side) / 2).coerceAtLeast(0)
                    val sy = ((decoded.height - side) / 2).coerceAtLeast(0)
                    val sq = Bitmap.createBitmap(decoded, sx, sy, side, side)
                    val targetPx = side.coerceAtMost(360)
                    val scaled = if (side > targetPx) Bitmap.createScaledBitmap(sq, targetPx, targetPx, true) else sq
                    val outF = java.io.File(app.cacheDir, "nova_music_pfp_${System.currentTimeMillis()}.jpg")
                    tmpFile = outF
                    java.io.FileOutputStream(outF).use { fos ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, 86, fos)
                    }
                    if (scaled !== sq) try { scaled.recycle() } catch (_: Throwable) {}
                    if (sq !== decoded) try { sq.recycle() } catch (_: Throwable) {}
                    try { decoded.recycle() } catch (_: Throwable) {}

                    if (outF.exists() && outF.length() > 300L) {
                        val up = NovaChatEngine.uploadFileToCloudinaryStreaming(outF, "image", "image/jpeg") {}
                        val secureUrl = up?.first.orEmpty()
                        if (secureUrl.startsWith("http")) {
                            sp.edit()
                                .putString("music_pfp_cloud_src", sig)
                                .putString("music_pfp_cloud_url", secureUrl)
                                .apply()
                            pushMyProfileAndPresence(app, force = true)
                            try {
                                val authUid = NovaCloudHub.getCurrentUser()?.uid.orEmpty()
                                if (authUid.isNotBlank()) {
                                    FirebaseDatabase.getInstance().getReference("users")
                                        .child(authUid).child("photoUrl").setValue(secureUrl)
                                }
                            } catch (_: Throwable) {}
                            scheduleUiNotify()
                        }
                    }
                }
            } catch (_: Throwable) {
            } finally {
                try { tmpFile?.delete() } catch (_: Throwable) {}
                pfpUploadInFlight.set(false)
            }
        }
    }

    internal fun resolveMyDisplayPhotoLocalOrCloud(ctx: Context): String {
        val localRaw = try { PrefsManager(ctx).devPhotoUri?.trim().orEmpty() } catch (_: Throwable) { "" }
        if (localRaw.isNotBlank()) {
            val cloud = fPrefs(ctx).getString("music_pfp_cloud_url", "").orEmpty()
            val sig = buildMusicPfpSourceSig(localRaw)
            if (fPrefs(ctx).getString("music_pfp_cloud_src", "") != sig || !cloud.startsWith("http")) {
                syncMusicProfilePhotoToCloudAsync(ctx, force = false)
            }
            return localRaw
        }
        return resolveMyPhotoUrl(ctx)
    }

    internal fun resolveMyPhotoUrl(ctx: Context): String {
        val localRaw = try { PrefsManager(ctx).devPhotoUri?.trim().orEmpty() } catch (_: Throwable) { "" }
        if (localRaw.isNotBlank()) {
            if (localRaw.startsWith("http", ignoreCase = true)) return localRaw
            val sp = fPrefs(ctx)
            val savedSrc = sp.getString("music_pfp_cloud_src", "").orEmpty()
            val savedUrl = sp.getString("music_pfp_cloud_url", "").orEmpty()
            val sig = buildMusicPfpSourceSig(localRaw)
            if (savedSrc == sig && savedUrl.startsWith("http")) return savedUrl
            syncMusicProfilePhotoToCloudAsync(ctx, force = false)
            if (savedUrl.startsWith("http")) return savedUrl
        }
        try {
            val u = NovaCloudHub.getCurrentUser()
            val photoObj = u?.javaClass?.methods?.firstOrNull { it.name == "getPhotoUrl" }?.invoke(u)
            val s = photoObj?.toString().orEmpty()
            if (s.startsWith("http")) return s
        } catch (_: Throwable) {}
        return ""
    }

    internal fun safeKey(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9_-]"), "_").take(48).ifBlank { "user" }

    // ================= DIRECT FIREBASE RTDB SDK HELPERS (ZERO REFLECTION, 100% R8-SAFE) =================

    internal fun getRootRef(): DatabaseReference? {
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

    private fun isSignedInCloudAccount(): Boolean =
        try { !NovaCloudHub.getCurrentUser()?.email.isNullOrBlank() } catch (_: Throwable) { false }

    private fun ensureMyCodeRegistered(ctx: Context) {
        if (!isSignedInCloudAccount()) return
        val root = getRootRef() ?: return
        val uid = resolveMyUid(ctx)
        if (uid.isBlank() || uid.startsWith("u_")) return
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
        if (!isSignedInCloudAccount()) return
        val app = ctx.applicationContext
        ioExec.execute {
            val root = getRootRef() ?: return@execute
            val uid = resolveMyUid(app)
            if (uid.isBlank() || uid.startsWith("u_")) return@execute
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
            val osSubId = try { com.onesignal.OneSignal.User.pushSubscription.id.trim() } catch (_: Throwable) { "" }
            val (myE2eePub, myE2eeKid) = try { NovaChatEngine.getMyE2eePublicKeyAndId(app) } catch (_: Throwable) { "" to "" }

            val now = System.currentTimeMillis()
            val dedupKey = "$uid|$code|$name|$photo|${trk?.id}|$playing|${room?.code}|${lp.primaryLanguage}|$mood|$planTier|$specialTag|$osSubId|$myE2eeKid"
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
                if (osSubId.isNotBlank()) put("oneSignalSubId", osSubId)
                if (myE2eePub.isNotBlank()) put("e2eePubKey", myE2eePub)
                if (myE2eeKid.isNotBlank()) put("e2eeKeyId", myE2eeKid)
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
            isOnline = map["isOnline"] as? Boolean ?: true,
            oneSignalSubId = map["oneSignalSubId"]?.toString().orEmpty(),
            e2eePubKey = map["e2eePubKey"]?.toString().orEmpty(),
            e2eeKeyId = map["e2eeKeyId"]?.toString().orEmpty()
        ).also { parsed ->
            if (parsed.e2eePubKey.isNotBlank()) {
                NovaChatEngine.cachePeerE2eeKeyFromProfile(parsed.uid, parsed.e2eePubKey, parsed.e2eeKeyId)
            }
        }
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
                .setSmallIcon(R.drawable.ic_notif_chat)
                .setColor(Color.parseColor("#2AABEE"))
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

    internal fun observeFriendProfile(friendUid: String) {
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

    internal fun fetchFriendProfileOnce(friendUid: String) {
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
                if (uid.isBlank() || uid.startsWith("u_")) continue
                val uMap = userNode.value as? Map<*, *> ?: continue
                val pMap = uMap["profile"] as? Map<*, *> ?: continue
                fresh.add(parseProfile(uid, pMap))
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
                .setSmallIcon(R.drawable.ic_notif_music)
                .setColor(Color.parseColor("#1ED760"))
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
            val model: Any? = when {
                url.startsWith("http", ignoreCase = true) -> url
                url.startsWith("content://", ignoreCase = true) || url.startsWith("file://", ignoreCase = true) -> Uri.parse(url)
                url.isNotBlank() && java.io.File(url).exists() -> java.io.File(url)
                else -> null
            }
            if (model != null) {
                iv.background = null
                iv.setPadding(0, 0, 0, 0)
                try {
                    Glide.with(activity)
                        .load(model)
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
            NovaChatEngine.showChatSecurityGate(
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
            val hAccess = NovaChatEngine.getHiddenAccessMode(activity)
            val pullEnabled = hAccess == NovaChatEngine.HIDDEN_ACCESS_PULL_ONLY || hAccess == NovaChatEngine.HIDDEN_ACCESS_BOTH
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
            val myPhoto = resolveMyDisplayPhotoLocalOrCloud(activity)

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
            val hAccessModeNow = NovaChatEngine.getHiddenAccessMode(activity)
            val codeSearchEnabled = hAccessModeNow == NovaChatEngine.HIDDEN_ACCESS_CODE_ONLY || hAccessModeNow == NovaChatEngine.HIDDEN_ACCESS_BOTH
            val secretCode = NovaChatEngine.getHiddenChatSecretCode(activity).lowercase(Locale.ENGLISH)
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
                } else if (!isFriendChatLocked(activity, f.uid) && getChatDraftFor(activity, f.uid).isNotBlank()) {
                    val draftClean = getChatDraftFor(activity, f.uid).replace('\n', ' ').trim()
                    val draftSsb = SpannableStringBuilder().apply {
                        val pfx = "Draft: "
                        append(pfx)
                        setSpan(ForegroundColorSpan(Color.parseColor("#F87171")), 0, pfx.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        setSpan(StyleSpan(Typeface.BOLD), 0, pfx.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        append(draftClean)
                    }
                    stRow.addView(TextView(activity).apply {
                        text = draftSsb
                        setTextColor(Color.parseColor("#E2E8F0"))
                        textSize = 11.4f
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
                    })
                    if (lastChatMsg != null && lastChatMsg.tsMs > 0L) {
                        stRow.addView(TextView(activity).apply {
                            text = NovaChatEngine.formatChatClockTime(lastChatMsg.tsMs)
                            setTextColor(Color.parseColor("#64748B"))
                            textSize = 9.8f
                        })
                    }
                } else if (lastChatMsg != null && !isFriendChatLocked(activity, f.uid)) {
                    val senderPrefix = when {
                        lastChatMsg.isAiReply || lastChatMsg.senderUid == "__nova_ai__" -> "Nova AI: "
                        lastChatMsg.senderUid == myUidRow -> "You: "
                        else -> ""
                    }
                    val previewBody = when {
                        lastChatMsg.isViewOnce -> if (lastChatMsg.viewOnceOpenedAtMs > 0L) "View Once • Opened" else if (lastChatMsg.mediaType == "VIDEO") "View Once • Video" else "View Once • Photo"
                        lastChatMsg.mediaType == "VOICE" -> "Voice message (${NovaChatEngine.formatVoiceDurationShort(lastChatMsg.voiceDurationMs)})"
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
                            text = NovaChatEngine.formatChatClockTime(lastChatMsg.tsMs)
                            setTextColor(if (unreadCnt > 0) SKY else Color.parseColor("#64748B"))
                            textSize = 9.8f
                            setTypeface(null, if (unreadCnt > 0) Typeface.BOLD else Typeface.NORMAL)
                        })
                    }
                } else {
                    stRow.addView(makeCopyableIdChip(f.friendCode, prefix = "ID • ", compact = true))
                }
                infoCol.addView(stRow)

                // Unread Reaction Heart Badge (Telegram-style ♡ right beside unread count!)
                val unreadReactCnt = if (isFriendChatLocked(activity, f.uid)) 0 else getUnreadReactionCountFor(f.uid)
                val unreadReactSlotView: View? = if (unreadReactCnt > 0) {
                    LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            intArrayOf(Color.parseColor("#F43F5E"), Color.parseColor("#EC4899"))
                        ).apply {
                            cornerRadius = dp(13).toFloat()
                            setStroke(dp(1), Color.parseColor("#66FBCFE8"))
                        }
                        setPadding(dp(if (unreadReactCnt > 1) 7 else 6), dp(3), dp(if (unreadReactCnt > 1) 7 else 6), dp(3))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(26)).apply {
                            marginEnd = dp(6)
                        }
                        addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(13), dp(13))
                            setImageDrawable(glyph("heart_outline", Color.WHITE))
                        })
                        if (unreadReactCnt > 1) {
                            addView(TextView(activity).apply {
                                text = if (unreadReactCnt > 9) "9+" else "$unreadReactCnt"
                                setTextColor(Color.WHITE)
                                textSize = 10.6f
                                setTypeface(null, Typeface.BOLD)
                                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                    marginStart = dp(3)
                                }
                            })
                        }
                    }
                } else null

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
                            text = NovaChatEngine.formatFriendLastSeen(f)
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
                                if (NovaChatEngine.getChatLockPin(activity).length != 4) {
                                    NovaChatEngine.showChatLockPinGate(activity, "Create Secret PIN", "Set a 4-digit PIN for Hidden Chats", isSetupMode = true, lightMode = false) {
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

                row.addView(avWrap); row.addView(infoCol); unreadReactSlotView?.let { row.addView(it) }; unreadSlotView?.let { row.addView(it) }; row.addView(btnInvQuick); row.addView(btnMoreFriend)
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
                if (NovaChatEngine.activeOpenChatFriendUid.isNotEmpty()) {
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

}
