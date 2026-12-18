package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.util.Locale
import java.util.Random
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * NovaFriendZone v1.0 — VVIP Social Music Engine & Smoked-Glass UI (0% Lag, 0 Emojis!)
 * - 5-Digit Unique User ID (10000-99999) synced via Firebase RTDB
 * - Real-time Friend Requests (Incoming + Sent) & Live Friends List with Search
 * - Live Listening Status (pushes only on track/play/room change -> 0% lag!)
 * - VVIP Friend Profile Sheet (Now Playing + 1-Tap Play + Music Vibe + Invite / Join Room)
 * - Direct Room Invites with native Android Notifications (works even in Only Music Mode!)
 */
object NovaFriendZone {

    private const val PREFS_NAME = "novapulse_friend_zone_v1"
    private const val INVITE_CHANNEL_ID = "novapulse_room_invites_v1"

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
        val specialTag: String = ""
    ) {
        fun isRecentlyOnline(): Boolean = lastSeenMs > 0L && (System.currentTimeMillis() - lastSeenMs) < 12L * 60_000L
        fun isActivelyListening(): Boolean = isPlaying && nowPlayingTitle.isNotBlank() && isRecentlyOnline()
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

    private val friendUids = ConcurrentHashMap.newKeySet<String>()
    private val friendProfiles = ConcurrentHashMap<String, FriendProfile>()
    private val observedFriendProfiles = ConcurrentHashMap.newKeySet<String>()
    private val incomingRequests = ConcurrentHashMap<String, FriendRequestItem>()
    private val sentRequests = ConcurrentHashMap<String, FriendRequestItem>()
    private val roomInvites = ConcurrentHashMap<String, RoomInviteItem>()
    private val notifiedInviteIds = ConcurrentHashMap.newKeySet<String>()

    private val badgeListeners = LinkedHashSet<() -> Unit>()
    private var uiRefreshCallback: (() -> Unit)? = null
    private var lastPushedPresenceKey = ""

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
        mainHandler.postDelayed(notifyUiRunnable, 140L)
    }

    fun addBadgeListener(listener: () -> Unit) { badgeListeners.add(listener) }
    fun removeBadgeListener(listener: () -> Unit) { badgeListeners.remove(listener) }

    fun getPendingBadgeCount(): Int = incomingRequests.size + roomInvites.size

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
        if (initialized) return
        initialized = true
        ensureInviteNotificationChannel(app)
        NovaMusicEngine.addListener(musicListener)
        ioExec.execute {
            ensureMyCodeRegistered(app)
            pushMyProfileAndPresence(app)
            attachRealtimeListeners(app)
        }
    }

    fun refreshNow(ctx: Context) {
        val app = ctx.applicationContext
        appCtx = app
        ioExec.execute {
            ensureMyCodeRegistered(app)
            pushMyProfileAndPresence(app)
            if (!listenersAttached) attachRealtimeListeners(app)
            for (fUid in friendUids) fetchFriendProfileOnce(fUid)
        }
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
        // Deterministic 5-digit starting seed (10000..99999) so the same Google account keeps a clean 5-digit ID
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

    // ================= FIREBASE RTDB REFLECTION HELPERS =================

    private fun getRootRef(): Any? {
        return try {
            val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
            db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_friends_v1")
        } catch (_: Throwable) {
            null
        }
    }

    private fun child(parent: Any?, key: String): Any? {
        return try {
            parent?.javaClass?.getMethod("child", String::class.java)?.invoke(parent, key)
        } catch (_: Throwable) {
            null
        }
    }

    private fun setVal(ref: Any?, value: Any?) {
        try {
            ref?.javaClass?.getMethod("setValue", Any::class.java)?.invoke(ref, value)
        } catch (_: Throwable) {}
    }

    private fun removeVal(ref: Any?) {
        try {
            ref?.javaClass?.getMethod("removeValue")?.invoke(ref)
        } catch (_: Throwable) {}
    }

    private fun singleListen(ref: Any?, onSnap: (Any?) -> Unit) {
        if (ref == null) return
        try {
            val cls = Class.forName("com.google.firebase.database.ValueEventListener")
            val proxy = Proxy.newProxyInstance(cls.classLoader, arrayOf(cls), InvocationHandler { _, m, args ->
                if (m.name == "onDataChange" && args != null && args.isNotEmpty()) {
                    try { onSnap(args[0]) } catch (_: Throwable) {}
                }
                null
            })
            ref.javaClass.getMethod("addListenerForSingleValueEvent", cls).invoke(ref, proxy)
        } catch (_: Throwable) {}
    }

    private fun liveListen(ref: Any?, onSnap: (Any?) -> Unit) {
        if (ref == null) return
        try {
            val cls = Class.forName("com.google.firebase.database.ValueEventListener")
            val proxy = Proxy.newProxyInstance(cls.classLoader, arrayOf(cls), InvocationHandler { _, m, args ->
                if (m.name == "onDataChange" && args != null && args.isNotEmpty()) {
                    try { onSnap(args[0]) } catch (_: Throwable) {}
                }
                null
            })
            ref.javaClass.getMethod("addValueEventListener", cls).invoke(ref, proxy)
        } catch (_: Throwable) {}
    }

    private fun snapValue(snap: Any?): Any? {
        return try { snap?.javaClass?.getMethod("getValue")?.invoke(snap) } catch (_: Throwable) { null }
    }

    private fun snapChildren(snap: Any?): Iterable<*>? {
        return try { snap?.javaClass?.getMethod("getChildren")?.invoke(snap) as? Iterable<*> } catch (_: Throwable) { null }
    }

    private fun snapKey(snap: Any?): String {
        return try { snap?.javaClass?.getMethod("getKey")?.invoke(snap)?.toString().orEmpty() } catch (_: Throwable) { "" }
    }

    private fun ensureMyCodeRegistered(ctx: Context) {
        val root = getRootRef() ?: return
        val uid = resolveMyUid(ctx)
        var code = getMyFriendCode(ctx)
        val codeRef = child(child(root, "codes"), code)
        singleListen(codeRef) { snap ->
            val owner = snapValue(snap)?.toString().orEmpty()
            if (owner.isBlank() || owner == uid) {
                setVal(codeRef, uid)
            } else {
                // Collision -> pick a fresh random 5-digit ID
                val fresh = (10000 + Random().nextInt(90000)).toString()
                fPrefs(ctx).edit().putString("code_owner_uid", uid).putString("my_5digit_code", fresh).apply()
                code = fresh
                setVal(child(child(root, "codes"), fresh), uid)
                pushMyProfileAndPresence(ctx)
                scheduleUiNotify()
            }
        }
    }

    fun schedulePresencePush() {
        mainHandler.removeCallbacks(presencePushRunnable)
        mainHandler.postDelayed(presencePushRunnable, 850L)
    }

    fun pushMyProfileAndPresence(ctx: Context) {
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

            val dedupKey = "$uid|$code|$name|${trk?.id}|$playing|${room?.code}|${lp.primaryLanguage}|$mood|$planTier|$specialTag"
            if (dedupKey == lastPushedPresenceKey) return@execute
            lastPushedPresenceKey = dedupKey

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
                put("lastSeenMs", System.currentTimeMillis())
            }
            setVal(child(child(child(root, "users"), uid), "profile"), payload)
            setVal(child(child(root, "codes"), code), uid)
        }
    }

    private fun parseProfile(fallbackUid: String, map: Map<*, *>): FriendProfile {
        return FriendProfile(
            uid = map["uid"]?.toString()?.takeIf { it.isNotBlank() } ?: fallbackUid,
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
            specialTag = map["specialTag"]?.toString().orEmpty()
        )
    }

    private fun attachRealtimeListeners(ctx: Context) {
        if (listenersAttached) return
        val root = getRootRef() ?: return
        listenersAttached = true
        val myUid = resolveMyUid(ctx)
        val myNode = child(child(root, "users"), myUid)

        // 1. Friends list
        liveListen(child(myNode, "friends")) { snap ->
            val freshUids = HashSet<String>()
            snapChildren(snap)?.forEach { ch ->
                val fUid = snapKey(ch)
                if (fUid.isNotBlank() && fUid != myUid) freshUids.add(fUid)
            }
            friendUids.clear()
            friendUids.addAll(freshUids)
            for (oldKey in friendProfiles.keys.toList()) {
                if (oldKey !in freshUids) friendProfiles.remove(oldKey)
            }
            for (fUid in freshUids) {
                observeFriendProfile(fUid)
            }
            scheduleUiNotify()
        }

        // 2. Incoming Requests
        liveListen(child(myNode, "incomingRequests")) { snap ->
            incomingRequests.clear()
            snapChildren(snap)?.forEach { ch ->
                val map = snapValue(ch) as? Map<*, *> ?: return@forEach
                val fromUid = map["uid"]?.toString()?.takeIf { it.isNotBlank() } ?: snapKey(ch)
                if (fromUid.isNotBlank()) {
                    incomingRequests[fromUid] = FriendRequestItem(
                        uid = fromUid,
                        code = map["code"]?.toString().orEmpty(),
                        name = map["name"]?.toString()?.takeIf { it.isNotBlank() } ?: "Listener",
                        photoUrl = map["photoUrl"]?.toString().orEmpty(),
                        ts = (map["ts"] as? Number)?.toLong() ?: 0L
                    )
                }
            }
            scheduleUiNotify()
        }

        // 3. Sent Requests
        liveListen(child(myNode, "sentRequests")) { snap ->
            sentRequests.clear()
            snapChildren(snap)?.forEach { ch ->
                val map = snapValue(ch) as? Map<*, *> ?: return@forEach
                val toUid = map["uid"]?.toString()?.takeIf { it.isNotBlank() } ?: snapKey(ch)
                if (toUid.isNotBlank()) {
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

        // 4. Live Room Invites -> Posts native Notification (works even in Only Music Mode!)
        liveListen(child(myNode, "roomInvites")) { snap ->
            val now = System.currentTimeMillis()
            roomInvites.clear()
            snapChildren(snap)?.forEach { ch ->
                val map = snapValue(ch) as? Map<*, *> ?: return@forEach
                val invId = map["id"]?.toString()?.takeIf { it.isNotBlank() } ?: snapKey(ch)
                val ts = (map["ts"] as? Number)?.toLong() ?: 0L
                val rCode = map["roomCode"]?.toString().orEmpty()
                if (invId.isBlank() || rCode.isBlank()) return@forEach
                // Drop expired invites (> 30 min old)
                if (ts > 0L && (now - ts) > 30L * 60_000L) {
                    removeVal(child(child(myNode, "roomInvites"), invId))
                    return@forEach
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
    }

    private fun observeFriendProfile(friendUid: String) {
        if (!observedFriendProfiles.add(friendUid)) return
        val root = getRootRef() ?: return
        val pRef = child(child(child(root, "users"), friendUid), "profile")
        liveListen(pRef) { snap ->
            val map = snapValue(snap) as? Map<*, *> ?: return@liveListen
            friendProfiles[friendUid] = parseProfile(friendUid, map)
            scheduleUiNotify()
        }
    }

    private fun fetchFriendProfileOnce(friendUid: String) {
        val root = getRootRef() ?: return
        val pRef = child(child(child(root, "users"), friendUid), "profile")
        singleListen(pRef) { snap ->
            val map = snapValue(snap) as? Map<*, *> ?: return@singleListen
            friendProfiles[friendUid] = parseProfile(friendUid, map)
            scheduleUiNotify()
        }
    }

    // ================= FRIEND ACTIONS =================

    fun sendFriendRequestByCode(ctx: Context, rawCode: String, onDone: (Boolean, String) -> Unit) {
        val code = rawCode.filter { it.isDigit() }
        if (code.length != 5) {
            onDone(false, "Enter a valid 5-digit User ID")
            return
        }
        val myUid = resolveMyUid(ctx)
        val myCode = getMyFriendCode(ctx)
        if (code == myCode) {
            onDone(false, "That is your own User ID")
            return
        }
        val root = getRootRef()
        if (root == null) {
            onDone(false, "Network unavailable")
            return
        }
        ioExec.execute {
            singleListen(child(child(root, "codes"), code)) { snap ->
                val targetUid = snapValue(snap)?.toString().orEmpty()
                if (targetUid.isBlank()) {
                    mainHandler.post { onDone(false, "No user found with ID $code") }
                    return@singleListen
                }
                if (targetUid == myUid) {
                    mainHandler.post { onDone(false, "That is your own User ID") }
                    return@singleListen
                }
                if (friendUids.contains(targetUid)) {
                    mainHandler.post { onDone(false, "Already in your Friend Zone") }
                    return@singleListen
                }
                singleListen(child(child(child(root, "users"), targetUid), "profile")) { pSnap ->
                    val pMap = snapValue(pSnap) as? Map<*, *>
                    val targetName = pMap?.get("name")?.toString()?.takeIf { it.isNotBlank() } ?: "Listener #$code"
                    val targetPhoto = pMap?.get("photoUrl")?.toString().orEmpty()
                    val now = System.currentTimeMillis()

                    val myReqPayload = HashMap<String, Any>().apply {
                        put("uid", myUid)
                        put("code", myCode)
                        put("name", resolveMyName(ctx))
                        put("photoUrl", resolveMyPhotoUrl(ctx))
                        put("ts", now)
                    }
                    val sentPayload = HashMap<String, Any>().apply {
                        put("uid", targetUid)
                        put("code", code)
                        put("name", targetName)
                        put("photoUrl", targetPhoto)
                        put("ts", now)
                    }
                    val usersRef = child(root, "users")
                    setVal(child(child(child(usersRef, targetUid), "incomingRequests"), myUid), myReqPayload)
                    setVal(child(child(child(usersRef, myUid), "sentRequests"), targetUid), sentPayload)
                    mainHandler.post { onDone(true, "Request sent to $targetName") }
                }
            }
        }
    }

    fun acceptFriendRequest(ctx: Context, req: FriendRequestItem, onDone: (String) -> Unit) {
        val root = getRootRef() ?: return
        val myUid = resolveMyUid(ctx)
        ioExec.execute {
            val usersRef = child(root, "users")
            setVal(child(child(child(usersRef, myUid), "friends"), req.uid), true)
            setVal(child(child(child(usersRef, req.uid), "friends"), myUid), true)
            removeVal(child(child(child(usersRef, myUid), "incomingRequests"), req.uid))
            removeVal(child(child(child(usersRef, req.uid), "sentRequests"), myUid))
            observeFriendProfile(req.uid)
            mainHandler.post { onDone("${req.name} added to Friend Zone") }
        }
    }

    fun declineFriendRequest(ctx: Context, req: FriendRequestItem) {
        val root = getRootRef() ?: return
        val myUid = resolveMyUid(ctx)
        ioExec.execute {
            val usersRef = child(root, "users")
            removeVal(child(child(child(usersRef, myUid), "incomingRequests"), req.uid))
            removeVal(child(child(child(usersRef, req.uid), "sentRequests"), myUid))
        }
    }

    fun cancelSentRequest(ctx: Context, req: FriendRequestItem) {
        val root = getRootRef() ?: return
        val myUid = resolveMyUid(ctx)
        ioExec.execute {
            val usersRef = child(root, "users")
            removeVal(child(child(child(usersRef, myUid), "sentRequests"), req.uid))
            removeVal(child(child(child(usersRef, req.uid), "incomingRequests"), myUid))
        }
    }

    fun removeFriend(ctx: Context, friendUid: String, onDone: () -> Unit) {
        val root = getRootRef() ?: return
        val myUid = resolveMyUid(ctx)
        ioExec.execute {
            val usersRef = child(root, "users")
            removeVal(child(child(child(usersRef, myUid), "friends"), friendUid))
            removeVal(child(child(child(usersRef, friendUid), "friends"), myUid))
            mainHandler.post { onDone() }
        }
    }

    fun dismissRoomInvite(ctx: Context, inviteId: String) {
        roomInvites.remove(inviteId)
        val root = getRootRef() ?: return
        val myUid = resolveMyUid(ctx)
        ioExec.execute {
            removeVal(child(child(child(root, "users"), myUid), "roomInvites").let { child(it, inviteId) })
        }
        scheduleUiNotify()
    }

    /**
     * 1-Tap Room Invite: invites friend to current active room (or creates an instant room and invites automatically!)
     */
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
            mainHandler.post { onDone(true, "Room invite sent to ${friend.name}") }
        }
    }

    // ================= ROOM INVITE SYSTEM NOTIFICATION (WORKS EVEN IN ONLY MUSIC MODE!) =================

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

    // ================= VVIP FRIEND ZONE OVERLAY UI (SOLID BASE + SMOKED GLASS MODALS + ZERO EMOJIS!) =================

    fun buildFriendZoneOverlay(
        activity: Activity,
        parentFrame: FrameLayout,
        topInsetPx: Int,
        onJoinRoomCode: (String) -> Unit,
        onPlayFriendSong: (FriendProfile) -> Unit,
        onClose: () -> Unit
    ): Pair<FrameLayout, () -> Unit> {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        val SOLID_BG = Color.parseColor("#0B0C10")
        val SOLID_CARD = Color.parseColor("#15171E")
        val SOLID_CARD_2 = Color.parseColor("#1E212B")
        val GLASS_TOP = Color.parseColor("#F4191D29")
        val GLASS_BOT = Color.parseColor("#F710121A")
        val GREEN = Color.parseColor("#1ED760")
        val SUB = Color.parseColor("#9DA3B4")

        // Fresh lightweight FzGlyph per ImageView -> ZERO bounds collision / ZERO icon clipping!
        fun glyph(kind: String, tint: Int) = FzGlyph(kind, tint)

        val circleOut = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) { outline.setOval(0, 0, view.width, view.height) }
        }
        fun roundOut(rDp: Int) = object : ViewOutlineProvider() {
            val r = dp(rDp).toFloat()
            override fun getOutline(view: View, outline: Outline) { outline.setRoundRect(0, 0, view.width, view.height, r) }
        }

        @SuppressLint("ClickableViewAccessibility")
        fun spring(v: View, down: Float = 0.94f) {
            v.setOnTouchListener { t, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        t.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        t.animate().cancel()
                        t.animate().scaleX(down).scaleY(down).alpha(0.88f).setDuration(68L).setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        t.animate().cancel()
                        t.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(155L).setInterpolator(OvershootInterpolator(1.75f)).start()
                    }
                }
                false
            }
        }

        fun loadAvatar(iv: ImageView, url: String, fallbackSeed: String) {
            iv.outlineProvider = circleOut
            iv.clipToOutline = true
            if (url.startsWith("http")) {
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

        // ---- 1. TOP HEADER: [<- Back]   Friend Zone   [ ID • 48291  Copy ] ----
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
            setOnClickListener { onClose() }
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
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(18).toFloat()) }
            }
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
                myIdFillSweep.animate().scaleX(1f).setDuration(230L).setInterpolator(DecelerateInterpolator()).start()
                tvMyIdPillText.text = "Copied!"
                tvMyIdPillText.setTextColor(Color.parseColor("#0B0C10"))
                ivMyIdCopyIcon.setImageDrawable(glyph("check", Color.parseColor("#0B0C10")))
                ivMyIdCopyIcon.scaleX = 0.65f; ivMyIdCopyIcon.scaleY = 0.65f
                ivMyIdCopyIcon.animate().scaleX(1f).scaleY(1f).setDuration(200L).setInterpolator(OvershootInterpolator(2.0f)).start()
                val reset = Runnable {
                    myIdFillSweep.animate().alpha(0f).scaleX(0f).setDuration(190L).start()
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

        // ---- 2. EXACT REQUESTED ACTION BAR: [ Add Friend VVIP Icon + Unread Dot ]  [ Search Current Friends ] ----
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
        val scroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(12) }
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val bodyCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(24))
        }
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
        bodyCol.addView(invitesContainer)
        bodyCol.addView(tvFriendsLabel)
        bodyCol.addView(friendsListCol)
        scroll.addView(bodyCol)
        mainCol.addView(scroll)
        root.addView(mainCol)

        // ---- 4. SMOKED-GLASS ADD FRIEND & REQUESTS SHEET ----
        val addBackdrop = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#99000000"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }
        val addSheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(GLASS_TOP, GLASS_BOT)).apply {
                val r = dp(26).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#36FFFFFF"))
            }
            setPadding(dp(18), dp(12), dp(18), dp(22))
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                (activity.resources.displayMetrics.heightPixels * 0.78f).toInt(),
                Gravity.BOTTOM
            )
        }
        addSheet.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12) }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#44FFFFFF")) }
        })

        fun closeAddSheet() {
            if (addBackdrop.visibility != View.VISIBLE) return
            addSheet.animate().translationY(dp(260).toFloat()).setDuration(155L).start()
            addBackdrop.animate().alpha(0f).setDuration(160L).withEndAction {
                addBackdrop.visibility = View.GONE
                addSheet.translationY = 0f
            }.start()
        }
        addBackdrop.setOnClickListener { closeAddSheet() }

        val addHead = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        addHead.addView(TextView(activity).apply {
            text = "Add Friend & Requests"
            setTextColor(Color.WHITE); textSize = 18.5f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val btnCloseAdd = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SOLID_CARD_2) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                setImageDrawable(glyph("close", Color.WHITE))
            })
            setOnClickListener { closeAddSheet() }
        }
        addHead.addView(btnCloseAdd)
        addSheet.addView(addHead)

        // 5-Digit ID Input Row
        val inputRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(SOLID_BG)
                setStroke(dp(1), Color.parseColor("#35FFFFFF"))
            }
            setPadding(dp(14), dp(4), dp(6), dp(4))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52)).apply { topMargin = dp(14) }
        }
        val etAddCode = EditText(activity).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            background = null
            hint = "Enter 5-digit User ID"
            setHintTextColor(Color.parseColor("#6D7485"))
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            inputType = InputType.TYPE_CLASS_NUMBER
            filters = arrayOf(InputFilter.LengthFilter(5))
            setSingleLine(true)
        }
        val btnSendReq = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(GREEN) }
            setPadding(dp(14), dp(9), dp(14), dp(9))
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(6) }
                setImageDrawable(glyph("user_plus", Color.BLACK))
            })
            addView(TextView(activity).apply {
                text = "Send"
                setTextColor(Color.BLACK); textSize = 12.5f; setTypeface(null, Typeface.BOLD)
            })
            setOnClickListener {
                val entered = etAddCode.text.toString().trim()
                sendFriendRequestByCode(activity, entered) { ok, msg ->
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    if (ok) etAddCode.setText("")
                }
            }
        }
        spring(btnSendReq, 0.92f)
        inputRow.addView(etAddCode)
        inputRow.addView(btnSendReq)
        addSheet.addView(inputRow)

        val reqScroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(14) }
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val reqListCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        reqScroll.addView(reqListCol)
        addSheet.addView(reqScroll)
        addBackdrop.addView(addSheet)
        root.addView(addBackdrop)

        // ---- 5. VVIP FRIEND PROFILE SMOKED-GLASS SHEET ----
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
            setPadding(dp(20), dp(12), dp(20), dp(24))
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
            profSheet.animate().translationY(dp(240).toFloat()).setDuration(155L).start()
            profBackdrop.animate().alpha(0f).setDuration(160L).withEndAction {
                profBackdrop.visibility = View.GONE
                profSheet.translationY = 0f
            }.start()
        }
        profBackdrop.setOnClickListener { closeProfileSheet() }

        fun openFriendProfileSheet(friend: FriendProfile) {
            profSheet.removeAllViews()
            // Top handle
            profSheet.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(16) }
                background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#44FFFFFF")) }
            })

            // Hero Row (Avatar + Name + 5-Digit ID + Live Status Pill)
            val heroRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val avRing = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(66), dp(66)).apply { marginEnd = dp(14) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(SOLID_CARD)
                    setStroke(dp(2), if (friend.isActivelyListening()) GREEN else Color.parseColor("#38FFFFFF"))
                }
                setPadding(dp(3), dp(3), dp(3), dp(3))
            }
            val ivAv = ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            loadAvatar(ivAv, friend.photoUrl, friend.uid)
            avRing.addView(ivAv)

            val metaCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val profNameRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            }
            profNameRow.addView(TextView(activity).apply {
                text = friend.name
                setTextColor(Color.WHITE); textSize = 19.5f; setTypeface(null, Typeface.BOLD)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END; maxWidth = dp(172)
            })
            NovaPremiumSystem.createVerifiedBadgeDrawable(friend.planTier)?.let { vb ->
                profNameRow.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(19), dp(19)).apply { marginStart = dp(6) }
                    setImageDrawable(vb)
                })
            }
            metaCol.addView(profNameRow)

            val subChipsRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(5) }
            }
            val idChip = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(SOLID_CARD_2) }
                setPadding(dp(9), dp(4), dp(8), dp(4))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) }
                addView(TextView(activity).apply {
                    text = "ID • ${friend.friendCode.ifBlank { "-----" }}"
                    setTextColor(Color.parseColor("#E2E8F0")); textSize = 11f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                })
                addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginStart = dp(5) }
                    setImageDrawable(glyph("copy", SUB))
                })
                setOnClickListener {
                    if (friend.friendCode.isNotBlank()) {
                        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Friend ID", friend.friendCode))
                        Toast.makeText(activity, "Copied ID: ${friend.friendCode}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            val statusTxt = when {
                friend.roomCode.isNotBlank() && friend.isRecentlyOnline() -> "IN ROOM"
                friend.isActivelyListening() -> "LISTENING"
                friend.isRecentlyOnline() -> "ONLINE"
                else -> "OFFLINE"
            }
            val statusCol = if (friend.isActivelyListening() || (friend.roomCode.isNotBlank() && friend.isRecentlyOnline())) GREEN else SUB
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

            // Show User's Active Lifetime Plan Badge + Special Tag inside their ID Profile!
            if (friend.planTier != NovaPremiumSystem.TIER_FREE || friend.specialTag.isNotBlank()) {
                val badgeRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) }
                }
                if (friend.planTier != NovaPremiumSystem.TIER_FREE) {
                    val pCol = NovaPremiumSystem.getPlanAccentColor(friend.planTier)
                    badgeRow.addView(TextView(activity).apply {
                        text = NovaPremiumSystem.getPlanBadgeText(friend.planTier)
                        setTextColor(Color.parseColor("#0B0C10")); textSize = 9.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.06f
                        background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(pCol) }
                        setPadding(dp(7), dp(3), dp(7), dp(3))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                    })
                }
                if (friend.specialTag.isNotBlank()) {
                    val tCol = NovaPremiumSystem.getPlanAccentColor(friend.planTier)
                    badgeRow.addView(TextView(activity).apply {
                        text = friend.specialTag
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
            heroRow.addView(avRing); heroRow.addView(metaCol); heroRow.addView(btnCloseP)
            profSheet.addView(heroRow)

            // Live Now Playing Solid-Contrast Card
            val npBox = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(SOLID_BG)
                    setStroke(dp(1), Color.parseColor(if (friend.isActivelyListening()) "#451ED760" else "#1AFFFFFF"))
                }
                setPadding(dp(12), dp(11), dp(12), dp(11))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) }
            }
            if (friend.nowPlayingTitle.isNotBlank()) {
                val ivArt = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)).apply { marginEnd = dp(12) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    outlineProvider = roundOut(10); clipToOutline = true
                }
                try {
                    Glide.with(activity).load(friend.nowPlayingArt.ifBlank { R.drawable.img_music_cover_default })
                        .override(120, 120).centerCrop().dontAnimate().error(R.drawable.img_music_cover_default).into(ivArt)
                } catch (_: Throwable) { ivArt.setImageResource(R.drawable.img_music_cover_default) }

                val songCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                }
                val lblRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                lblRow.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginEnd = dp(5) }
                    setImageDrawable(glyph("eq_bars", if (friend.isActivelyListening()) GREEN else SUB))
                })
                lblRow.addView(TextView(activity).apply {
                    text = if (friend.isActivelyListening()) "LISTENING NOW" else "LAST PLAYED"
                    setTextColor(if (friend.isActivelyListening()) GREEN else SUB)
                    textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
                })
                songCol.addView(lblRow)
                songCol.addView(TextView(activity).apply {
                    text = friend.nowPlayingTitle; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(2), 0, 0)
                })
                songCol.addView(TextView(activity).apply {
                    text = friend.nowPlayingArtist.ifBlank { "NovaMusic" }; setTextColor(SUB); textSize = 11.2f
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
                        onPlayFriendSong(friend)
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

            // Music Vibe & Info Grid (Solid Cards)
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
            val langTile = makeInfoTile("LANGUAGE", friend.primaryLang).apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8) }
            val moodTile = makeInfoTile("VIBE MOOD", friend.mood)
            infoRow.addView(langTile); infoRow.addView(moodTile)
            profSheet.addView(infoRow)

            if (friend.topArtists.isNotBlank()) {
                val artTile = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat(); setColor(SOLID_CARD); setStroke(dp(1), Color.parseColor("#16FFFFFF"))
                    }
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
                    addView(TextView(activity).apply { text = "TOP ARTISTS"; setTextColor(SUB); textSize = 10f; setTypeface(null, Typeface.BOLD) })
                    addView(TextView(activity).apply {
                        text = friend.topArtists; setTextColor(Color.WHITE); textSize = 12.5f; setTypeface(null, Typeface.BOLD)
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(3), 0, 0)
                    })
                }
                profSheet.addView(artTile)
            }

            // Bottom Action Buttons: [ Invite to Room ]  [ Join Room (if active) ]  [ Remove ]
            val btnRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) }
            }
            val btnInvite = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(GREEN) }
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(7) }
                    setImageDrawable(glyph("room_invite", Color.BLACK))
                })
                addView(TextView(activity).apply {
                    text = "Invite to Room"; setTextColor(Color.BLACK); textSize = 13f; setTypeface(null, Typeface.BOLD)
                })
                setOnClickListener {
                    closeProfileSheet()
                    inviteFriendToRoom(activity, friend) { _, msg ->
                        Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            spring(btnInvite, 0.94f)
            btnRow.addView(btnInvite)

            if (friend.roomCode.isNotBlank() && friend.isRecentlyOnline()) {
                val btnJoin = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat(); setColor(SOLID_CARD_2); setStroke(dp(1), Color.parseColor("#441ED760"))
                    }
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) }
                    addView(TextView(activity).apply {
                        text = "Join Room"; setTextColor(GREEN); textSize = 12.5f; setTypeface(null, Typeface.BOLD)
                    })
                    setOnClickListener {
                        closeProfileSheet()
                        onClose()
                        onJoinRoomCode(friend.roomCode)
                    }
                }
                spring(btnJoin, 0.94f)
                btnRow.addView(btnJoin)
            }

            val btnRem = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#2AEF4444"))
                    setStroke(dp(1), Color.parseColor("#55EF4444"))
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                    setImageDrawable(glyph("trash", Color.parseColor("#F87171")))
                })
                setOnClickListener {
                    AlertDialog.Builder(activity)
                        .setTitle("Remove Friend")
                        .setMessage("Remove ${friend.name} from your Friend Zone?")
                        .setPositiveButton("Remove") { _, _ ->
                            removeFriend(activity, friend.uid) {
                                closeProfileSheet()
                                Toast.makeText(activity, "Removed ${friend.name}", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }
            }
            spring(btnRem, 0.90f)
            btnRow.addView(btnRem)
            profSheet.addView(btnRow)

            profBackdrop.visibility = View.VISIBLE
            profBackdrop.alpha = 0f
            profBackdrop.animate().alpha(1f).setDuration(155L).start()
            profSheet.translationY = dp(220).toFloat()
            profSheet.animate().translationY(0f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
        }

        fun renderRequestsInsideAddSheet() {
            reqListCol.removeAllViews()
            val inc = incomingRequests.values.sortedByDescending { it.ts }
            val sent = sentRequests.values.sortedByDescending { it.ts }

            reqListCol.addView(TextView(activity).apply {
                text = "INCOMING REQUESTS (${inc.size})"
                setTextColor(SUB); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
                setPadding(0, dp(2), 0, dp(8))
            })
            if (inc.isEmpty()) {
                reqListCol.addView(TextView(activity).apply {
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
                    }
                    val iv = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
                        scaleType = ImageView.ScaleType.CENTER_CROP
                    }
                    loadAvatar(iv, r.photoUrl, r.uid)
                    val tc = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    tc.addView(TextView(activity).apply { text = r.name; setTextColor(Color.WHITE); textSize = 13.5f; setTypeface(null, Typeface.BOLD); maxLines = 1 })
                    tc.addView(TextView(activity).apply { text = "ID • ${r.code}"; setTextColor(SUB); textSize = 11f; setTypeface(Typeface.MONOSPACE, Typeface.NORMAL) })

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
                    reqListCol.addView(row)
                }
            }

            if (sent.isNotEmpty()) {
                reqListCol.addView(TextView(activity).apply {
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
                    }
                    val tc = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    tc.addView(TextView(activity).apply { text = s.name; setTextColor(Color.WHITE); textSize = 13.5f; setTypeface(null, Typeface.BOLD) })
                    tc.addView(TextView(activity).apply { text = "ID • ${s.code}  •  Pending"; setTextColor(SUB); textSize = 11f })
                    val btnCancel = TextView(activity).apply {
                        text = "Cancel"; setTextColor(Color.parseColor("#FCA5A5")); textSize = 11.5f; setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#24EF4444")) }
                        setPadding(dp(10), dp(6), dp(10), dp(6))
                        setOnClickListener { cancelSentRequest(activity, s) }
                    }
                    row.addView(tc); row.addView(btnCancel)
                    reqListCol.addView(row)
                }
            }
        }

        openAddFriendSheet = {
            renderRequestsInsideAddSheet()
            addBackdrop.visibility = View.VISIBLE
            addBackdrop.alpha = 0f
            addBackdrop.animate().alpha(1f).setDuration(155L).start()
            addSheet.translationY = dp(260).toFloat()
            addSheet.animate().translationY(0f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
        }

        fun renderMainFriendZone() {
            tvMyIdPillText.text = "ID • ${getMyFriendCode(activity)}"
            addFriendDot.visibility = if (incomingRequests.isNotEmpty()) View.VISIBLE else View.GONE
            if (addBackdrop.visibility == View.VISIBLE) renderRequestsInsideAddSheet()

            // Render Incoming Room Invites Strip (Smoked Glass)
            invitesContainer.removeAllViews()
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

            // Filter & sort friends (Listening first -> Online -> Alphabetical)
            val q = etFriendSearch.text.toString().trim().lowercase(Locale.ENGLISH)
            val allFriends = friendUids.map { uid ->
                friendProfiles[uid] ?: FriendProfile(uid, "", "Loading...", "", "Hindi", "Romantic", "", "", "", "", "", false, "", "", 0L)
            }.filter { f ->
                q.isEmpty() || f.name.lowercase(Locale.ENGLISH).contains(q) || f.friendCode.contains(q)
            }.sortedWith(compareByDescending<FriendProfile> { it.isActivelyListening() }.thenByDescending { it.isRecentlyOnline() }.thenBy { it.name.lowercase(Locale.ENGLISH) })

            tvFriendsLabel.text = "FRIENDS (${allFriends.size})"
            friendsListCol.removeAllViews()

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
                    setTextColor(Color.WHITE)
                    textSize = 15.5f
                    setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                })
                empty.addView(TextView(activity).apply {
                    text = if (q.isNotEmpty()) "Try another name or 5-digit User ID." else "Tap the Add Friend button above and enter a 5-digit User ID to listen together."
                    setTextColor(SUB)
                    textSize = 12f
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                    setLineSpacing(dp(2).toFloat(), 1.15f)
                    setPadding(dp(6), dp(6), dp(6), 0)
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                })
                friendsListCol.addView(empty)
                return
            }

            for (f in allFriends) {
                val listening = f.isActivelyListening()
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        setColor(SOLID_CARD)
                        setStroke(dp(1), Color.parseColor(if (listening) "#3B1ED760" else "#14FFFFFF"))
                    }
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                    setOnClickListener { openFriendProfileSheet(f) }
                }
                spring(row, 0.97f)

                val avWrap = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(12) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(SOLID_CARD_2)
                        setStroke(dp(2), if (listening) GREEN else Color.parseColor("#24FFFFFF"))
                    }
                    setPadding(dp(2), dp(2), dp(2), dp(2))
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
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END; maxWidth = dp(156)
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
                infoCol.addView(fNameRow)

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
                        text = f.nowPlayingTitle; setTextColor(GREEN); textSize = 11.5f; setTypeface(null, Typeface.BOLD)
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    })
                } else if (f.roomCode.isNotBlank() && f.isRecentlyOnline()) {
                    stRow.addView(TextView(activity).apply {
                        text = "In Room • ${f.roomName}"; setTextColor(Color.parseColor("#7DD3FC")); textSize = 11.5f
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    })
                } else {
                    stRow.addView(TextView(activity).apply {
                        text = if (f.isRecentlyOnline()) "Online • ID ${f.friendCode}" else "Offline • ID ${f.friendCode}"
                        setTextColor(SUB); textSize = 11.2f; maxLines = 1
                    })
                }
                infoCol.addView(stRow)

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

                row.addView(avWrap); row.addView(infoCol); row.addView(btnInvQuick)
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

        uiRefreshCallback = { if (root.visibility == View.VISIBLE) renderMainFriendZone() }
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
            }
            canvas.restore()
        }

        override fun setAlpha(a: Int) { stroke.alpha = a; fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { stroke.colorFilter = cf; fill.colorFilter = cf }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
