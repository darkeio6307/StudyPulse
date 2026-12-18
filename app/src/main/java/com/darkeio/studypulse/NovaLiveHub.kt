package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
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
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.TextUtils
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
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import java.io.File
import java.io.FileOutputStream
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.util.Locale
import java.util.Random
import java.util.concurrent.Executors

/**
 * NovaLiveHub v3.0 — Smoked Liquid-Glass Music Rooms + Live In-App Custom Invite Poster Studio
 * - Pure Smoked Obsidian & Frosted Crystal Glass UI (ZERO ugly green paint, ZERO Live Radio clutter!)
 * - 1-Tap Instant Create Room with cool random names + Pencil icon to rename anytime
 * - Sleek Vector Glass Icon Buttons with tactile spring animations (Leave, Lock, Close, Pick Song, Copy, Share)
 * - Real HD Song Album Artwork in Active Room, Public Rooms & Generated Poster Card
 * - Live In-App Custom Room Invite Poster Studio (1080x1350 HD, 4 Live Themes, Custom Note, Share Card + Code, Save to Gallery)
 * - Real-time Firebase RTDB Room Sync (reflection-safe, 0% lag signature-diffed rendering)
 */
object NovaLiveHub {

    data class LiveRoom(
        val code: String,
        val name: String,
        val hostUid: String,
        val hostName: String,
        val locked: Boolean,
        val memberCount: Int,
        val members: List<String>,
        val trackId: String,
        val trackTitle: String,
        val trackArtist: String,
        val trackArtworkUrl: String,
        val isPlaying: Boolean,
        val positionMs: Long,
        val updatedAt: Long,
        val byName: String
    )

    private val RANDOM_ROOM_NAMES = listOf(
        "Midnight Vibes", "Velvet Lounge", "Starlight Drift", "After Hours",
        "Neon Mirage", "Cloud Nine", "Moonlit Club", "Lo-Fi Haven",
        "Electric Dusk", "Cosmic Vinyl", "Aura Session", "Silent Pulse",
        "Echo Chamber", "Night Owl FM", "Dreamscape", "Glass Studio"
    )

    private val CARD_THEMES = listOf("Aurora", "Obsidian", "Midnight", "Velvet")

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExec = Executors.newSingleThreadExecutor()
    private val posterExec = Executors.newSingleThreadExecutor()

    private var appCtx: Context? = null
    @Volatile private var activeRoom: LiveRoom? = null
    @Volatile private var publicRooms: List<LiveRoom> = emptyList()
    @Volatile private var currentRoomCode: String? = null
    @Volatile private var applyingRemoteSync = false
    @Volatile private var lastSyncedTrackKey = ""
    @Volatile private var directoryAttached = false

    private var roomStatusListener: (() -> Unit)? = null
    private var uiRefreshCallback: (() -> Unit)? = null
    private var musicListenerAttached = false

    // Active RTDB reflection listener handles for clean detach
    private var directoryRefObj: Any? = null
    private var directoryListenerObj: Any? = null
    private var activeRoomRefObj: Any? = null
    private var activeRoomListenerObj: Any? = null

    private val musicSyncListener: (NovaTrack?, Boolean) -> Unit = { track, playing ->
        val ctx = appCtx
        val room = activeRoom
        if (ctx != null && room != null && !applyingRemoteSync) {
            val myUid = resolveUserUid(ctx)
            val canControl = !room.locked || room.hostUid == myUid
            if (canControl && track != null && !track.isLocal) {
                val posMs = NovaMusicEngine.getCurrentPositionMs().toLong().coerceAtLeast(0L)
                val key = "${track.id}|$playing|${posMs / 4000L}"
                if (key != lastSyncedTrackKey) {
                    lastSyncedTrackKey = key
                    pushRoomPlaybackState(ctx, room.code, track, playing, posMs)
                }
            }
        }
        mainHandler.post { uiRefreshCallback?.invoke() }
    }

    fun getActiveRoom(): LiveRoom? = activeRoom

    fun setRoomStatusListener(listener: () -> Unit) {
        roomStatusListener = listener
    }

    private fun notifyStatusAndUi() {
        mainHandler.post {
            try { roomStatusListener?.invoke() } catch (_: Throwable) {}
            try { uiRefreshCallback?.invoke() } catch (_: Throwable) {}
        }
    }

    private fun ensureMusicSyncAttached(ctx: Context) {
        appCtx = ctx.applicationContext
        if (!musicListenerAttached) {
            musicListenerAttached = true
            NovaMusicEngine.addListener(musicSyncListener)
        }
    }

    private fun resolveUserUid(ctx: Context): String {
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

    private fun resolveUserName(ctx: Context): String {
        val prefs = PrefsManager(ctx)
        val fromHelper = try { WidgetRefreshHelper.resolveFullUserName(ctx, prefs) } catch (_: Throwable) { "" }
        if (fromHelper.isNotBlank() && !fromHelper.equals("Student", true)) return fromHelper
        val u = try { NovaCloudHub.getCurrentUser() } catch (_: Throwable) { null }
        return u?.displayName?.takeIf { it.isNotBlank() }
            ?: u?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "Listener"
    }

    private fun safeKey(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9_-]"), "_").take(48).ifBlank { "user" }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rnd = Random()
        return (1..6).map { chars[rnd.nextInt(chars.length)] }.joinToString("")
    }

    private fun pickRandomRoomName(): String =
        RANDOM_ROOM_NAMES[Random().nextInt(RANDOM_ROOM_NAMES.size)]

    private fun roomInviteUrl(code: String): String =
        "https://getnovapulse.vercel.app/?room=${code.uppercase(Locale.ENGLISH)}"

    // ================= FIREBASE RTDB REFLECTION ENGINE =================

    private fun getRoomsRootRef(): Any? {
        return try {
            val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
            db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_live_rooms")
        } catch (_: Throwable) {
            null
        }
    }

    private fun childRef(parent: Any?, child: String): Any? {
        return try {
            parent?.javaClass?.getMethod("child", String::class.java)?.invoke(parent, child)
        } catch (_: Throwable) {
            null
        }
    }

    private fun parseRoomSnapshot(snap: Any?): LiveRoom? {
        if (snap == null) return null
        return try {
            val map = snap.javaClass.getMethod("getValue").invoke(snap) as? Map<*, *> ?: return null
            val code = map["code"]?.toString()?.trim()?.uppercase(Locale.ENGLISH).orEmpty()
            if (code.length < 4) return null
            val activeFlag = map["active"] as? Boolean ?: true
            if (!activeFlag) return null

            val updatedAt = (map["updatedAt"] as? Number)?.toLong() ?: 0L
            // Ignore stale ghost rooms older than 6 hours
            if (updatedAt > 0L && (System.currentTimeMillis() - updatedAt) > 6L * 3_600_000L) return null

            val membersMap = map["members"] as? Map<*, *>
            val memberNames = membersMap?.values?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }?.distinct().orEmpty()
            val memberCount = maxOf(memberNames.size, (map["memberCount"] as? Number)?.toInt() ?: 1)

            LiveRoom(
                code = code,
                name = map["name"]?.toString()?.takeIf { it.isNotBlank() } ?: "Music Room",
                hostUid = map["hostUid"]?.toString().orEmpty(),
                hostName = map["hostName"]?.toString()?.takeIf { it.isNotBlank() } ?: "Host",
                locked = map["locked"] as? Boolean ?: false,
                memberCount = memberCount,
                members = memberNames,
                trackId = map["trackId"]?.toString().orEmpty(),
                trackTitle = map["trackTitle"]?.toString().orEmpty(),
                trackArtist = map["trackArtist"]?.toString().orEmpty(),
                trackArtworkUrl = map["trackArtworkUrl"]?.toString().orEmpty(),
                isPlaying = map["isPlaying"] as? Boolean ?: false,
                positionMs = (map["positionMs"] as? Number)?.toLong() ?: 0L,
                updatedAt = updatedAt,
                byName = map["byName"]?.toString().orEmpty()
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun attachDirectoryListeners() {
        if (directoryAttached) return
        directoryAttached = true
        ioExec.execute {
            try {
                val root = getRoomsRootRef() ?: run { directoryAttached = false; return@execute }
                val listenerCls = Class.forName("com.google.firebase.database.ValueEventListener")
                val proxy = Proxy.newProxyInstance(listenerCls.classLoader, arrayOf(listenerCls), InvocationHandler { _, method, args ->
                    if (method.name == "onDataChange" && args != null && args.isNotEmpty()) {
                        try {
                            val children = args[0].javaClass.getMethod("getChildren").invoke(args[0]) as? Iterable<*>
                            val list = mutableListOf<LiveRoom>()
                            children?.forEach { ch -> parseRoomSnapshot(ch)?.let { list.add(it) } }
                            publicRooms = list.sortedByDescending { it.updatedAt }
                            notifyStatusAndUi()
                        } catch (_: Throwable) {}
                    }
                    null
                })
                root.javaClass.getMethod("addValueEventListener", listenerCls).invoke(root, proxy)
                directoryRefObj = root
                directoryListenerObj = proxy
            } catch (_: Throwable) {
                directoryAttached = false
            }
        }
    }

    private fun detachActiveRoomListener() {
        val ref = activeRoomRefObj
        val lst = activeRoomListenerObj
        activeRoomRefObj = null
        activeRoomListenerObj = null
        if (ref != null && lst != null) {
            ioExec.execute {
                try {
                    val listenerCls = Class.forName("com.google.firebase.database.ValueEventListener")
                    ref.javaClass.getMethod("removeEventListener", listenerCls).invoke(ref, lst)
                } catch (_: Throwable) {}
            }
        }
    }

    private fun attachActiveRoomListener(ctx: Context, code: String) {
        detachActiveRoomListener()
        val app = ctx.applicationContext
        ioExec.execute {
            try {
                val ref = childRef(getRoomsRootRef(), code) ?: return@execute
                val listenerCls = Class.forName("com.google.firebase.database.ValueEventListener")
                val proxy = Proxy.newProxyInstance(listenerCls.classLoader, arrayOf(listenerCls), InvocationHandler { _, method, args ->
                    if (method.name == "onDataChange" && args != null && args.isNotEmpty()) {
                        val parsed = parseRoomSnapshot(args[0])
                        if (parsed == null) {
                            if (currentRoomCode == code) {
                                activeRoom = null
                                currentRoomCode = null
                                detachActiveRoomListener()
                                notifyStatusAndUi()
                            }
                        } else {
                            val prev = activeRoom
                            activeRoom = parsed
                            maybeApplyRemoteTrackSync(app, prev, parsed)
                            notifyStatusAndUi()
                        }
                    }
                    null
                })
                ref.javaClass.getMethod("addValueEventListener", listenerCls).invoke(ref, proxy)
                activeRoomRefObj = ref
                activeRoomListenerObj = proxy
            } catch (_: Throwable) {}
        }
    }

    private fun maybeApplyRemoteTrackSync(ctx: Context, prev: LiveRoom?, next: LiveRoom) {
        if (next.trackTitle.isBlank()) return
        val myName = resolveUserName(ctx)
        if (next.byName.equals(myName, ignoreCase = true)) return

        val curTrack = NovaMusicEngine.currentTrack
        val trackChanged = next.trackId.isNotBlank() && curTrack?.id != next.trackId && prev?.trackId != next.trackId
        val playStateChanged = prev != null && prev.isPlaying != next.isPlaying

        if (trackChanged) {
            applyingRemoteSync = true
            NovaMusicEngine.searchOnlineJioSaavnPaged(ctx, "${next.trackTitle} ${next.trackArtist}".trim(), 1) { res ->
                val match = res.firstOrNull { it.id == next.trackId }
                    ?: res.firstOrNull { it.title.equals(next.trackTitle, true) }
                    ?: res.firstOrNull()
                if (match != null) {
                    NovaMusicEngine.playFromQueue(ctx, listOf(match), 0)
                    val elapsed = (System.currentTimeMillis() - next.updatedAt).coerceIn(0L, 12_000L)
                    val targetPos = (next.positionMs + if (next.isPlaying) elapsed else 0L).toInt()
                    if (targetPos > 2500) {
                        mainHandler.postDelayed({ NovaMusicEngine.seekTo(targetPos) }, 900L)
                    }
                    if (!next.isPlaying) {
                        mainHandler.postDelayed({ if (NovaMusicEngine.isPlaying) NovaMusicEngine.togglePlayPause(ctx) }, 950L)
                    }
                }
                mainHandler.postDelayed({ applyingRemoteSync = false }, 1600L)
            }
        } else if (playStateChanged && curTrack?.id == next.trackId) {
            applyingRemoteSync = true
            mainHandler.post {
                if (NovaMusicEngine.isPlaying != next.isPlaying) {
                    NovaMusicEngine.togglePlayPause(ctx)
                }
                mainHandler.postDelayed({ applyingRemoteSync = false }, 900L)
            }
        }
    }

    // ================= ROOM LIFECYCLE (1-TAP INSTANT CREATE, RENAME, LOCK, LEAVE, CLOSE, JOIN) =================

    fun createInstantRoom(ctx: Context, customName: String? = null, onDone: ((LiveRoom) -> Unit)? = null) {
        ensureMusicSyncAttached(ctx)
        val code = generateRoomCode()
        val roomName = customName?.trim()?.takeIf { it.isNotBlank() } ?: pickRandomRoomName()
        val uid = resolveUserUid(ctx)
        val userName = resolveUserName(ctx)
        val cur = NovaMusicEngine.currentTrack
        val now = System.currentTimeMillis()
        val playing = NovaMusicEngine.isPlaying && cur != null && !cur.isLocal
        val posMs = if (cur != null && !cur.isLocal) NovaMusicEngine.getCurrentPositionMs().toLong().coerceAtLeast(0L) else 0L

        val room = LiveRoom(
            code = code,
            name = roomName,
            hostUid = uid,
            hostName = userName,
            locked = false,
            memberCount = 1,
            members = listOf(userName),
            trackId = if (cur != null && !cur.isLocal) cur.id else "",
            trackTitle = if (cur != null && !cur.isLocal) cur.title else "",
            trackArtist = if (cur != null && !cur.isLocal) cur.artist else "",
            trackArtworkUrl = if (cur != null && !cur.isLocal) (cur.artworkUrl ?: "") else "",
            isPlaying = playing,
            positionMs = posMs,
            updatedAt = now,
            byName = userName
        )

        activeRoom = room
        currentRoomCode = code
        notifyStatusAndUi()
        onDone?.invoke(room)

        val payload = HashMap<String, Any>().apply {
            put("code", code)
            put("name", roomName)
            put("hostUid", uid)
            put("hostName", userName)
            put("locked", false)
            put("active", true)
            put("memberCount", 1)
            put("members", hashMapOf(uid to userName))
            put("trackId", room.trackId)
            put("trackTitle", room.trackTitle)
            put("trackArtist", room.trackArtist)
            put("trackArtworkUrl", room.trackArtworkUrl)
            put("isPlaying", room.isPlaying)
            put("positionMs", room.positionMs)
            put("updatedAt", now)
            put("byName", userName)
        }

        ioExec.execute {
            try {
                val ref = childRef(getRoomsRootRef(), code)
                ref?.javaClass?.getMethod("setValue", Any::class.java)?.invoke(ref, payload)
            } catch (_: Throwable) {}
            attachActiveRoomListener(ctx, code)
            attachDirectoryListeners()
        }
    }

    fun renameActiveRoom(ctx: Context, newName: String) {
        val clean = newName.trim().take(28)
        val room = activeRoom ?: return
        if (clean.isBlank()) return
        val updated = room.copy(name = clean, updatedAt = System.currentTimeMillis())
        activeRoom = updated
        notifyStatusAndUi()
        ioExec.execute {
            try {
                val ref = childRef(getRoomsRootRef(), room.code)
                val patch = hashMapOf<String, Any>("name" to clean, "updatedAt" to updated.updatedAt)
                ref?.javaClass?.getMethod("updateChildren", Map::class.java)?.invoke(ref, patch)
            } catch (_: Throwable) {}
        }
    }

    fun toggleLockActiveRoom(ctx: Context) {
        val room = activeRoom ?: return
        val nextLocked = !room.locked
        val updated = room.copy(locked = nextLocked, updatedAt = System.currentTimeMillis())
        activeRoom = updated
        notifyStatusAndUi()
        ioExec.execute {
            try {
                val ref = childRef(getRoomsRootRef(), room.code)
                val patch = hashMapOf<String, Any>("locked" to nextLocked, "updatedAt" to updated.updatedAt)
                ref?.javaClass?.getMethod("updateChildren", Map::class.java)?.invoke(ref, patch)
            } catch (_: Throwable) {}
        }
    }

    fun leaveActiveRoom(ctx: Context) {
        val room = activeRoom ?: return
        val uid = resolveUserUid(ctx)
        val code = room.code
        activeRoom = null
        currentRoomCode = null
        detachActiveRoomListener()
        notifyStatusAndUi()

        ioExec.execute {
            try {
                val ref = childRef(getRoomsRootRef(), code)
                if (room.hostUid == uid && room.memberCount <= 1) {
                    ref?.javaClass?.getMethod("removeValue")?.invoke(ref)
                } else {
                    val mRef = childRef(childRef(ref, "members"), uid)
                    mRef?.javaClass?.getMethod("removeValue")?.invoke(mRef)
                    val patch = hashMapOf<String, Any>(
                        "memberCount" to (room.memberCount - 1).coerceAtLeast(1),
                        "updatedAt" to System.currentTimeMillis()
                    )
                    ref?.javaClass?.getMethod("updateChildren", Map::class.java)?.invoke(ref, patch)
                }
            } catch (_: Throwable) {}
        }
    }

    fun closeActiveRoom(ctx: Context) {
        val room = activeRoom ?: return
        val code = room.code
        activeRoom = null
        currentRoomCode = null
        detachActiveRoomListener()
        notifyStatusAndUi()
        ioExec.execute {
            try {
                val ref = childRef(getRoomsRootRef(), code)
                ref?.javaClass?.getMethod("removeValue")?.invoke(ref)
            } catch (_: Throwable) {}
        }
    }

    private fun pushRoomPlaybackState(ctx: Context, code: String, track: NovaTrack, playing: Boolean, posMs: Long) {
        val byName = resolveUserName(ctx)
        val now = System.currentTimeMillis()
        activeRoom = activeRoom?.copy(
            trackId = track.id,
            trackTitle = track.title,
            trackArtist = track.artist,
            trackArtworkUrl = track.artworkUrl ?: "",
            isPlaying = playing,
            positionMs = posMs,
            updatedAt = now,
            byName = byName
        )
        notifyStatusAndUi()
        ioExec.execute {
            try {
                val ref = childRef(getRoomsRootRef(), code)
                val patch = hashMapOf<String, Any>(
                    "trackId" to track.id,
                    "trackTitle" to track.title,
                    "trackArtist" to track.artist,
                    "trackArtworkUrl" to (track.artworkUrl ?: ""),
                    "isPlaying" to playing,
                    "positionMs" to posMs,
                    "updatedAt" to now,
                    "byName" to byName
                )
                ref?.javaClass?.getMethod("updateChildren", Map::class.java)?.invoke(ref, patch)
            } catch (_: Throwable) {}
        }
    }

    private fun extractCodeFromInput(raw: String): String {
        val trimmed = raw.trim()
        try {
            val u = Uri.parse(trimmed)
            val q = u.getQueryParameter("room") ?: u.getQueryParameter("code")
            if (!q.isNullOrBlank()) return q.trim().uppercase(Locale.ENGLISH)
            val seg = u.lastPathSegment
            if (!seg.isNullOrBlank() && seg.length in 4..8 && seg.all { it.isLetterOrDigit() }) {
                return seg.uppercase(Locale.ENGLISH)
            }
        } catch (_: Throwable) {}
        return trimmed.replace(Regex("[^A-Za-z0-9]"), "").uppercase(Locale.ENGLISH).take(8)
    }

    fun joinRoomByInviteInput(ctx: Context, rawInput: String, onDone: (Boolean, String) -> Unit) {
        ensureMusicSyncAttached(ctx)
        val code = extractCodeFromInput(rawInput)
        if (code.length < 4) {
            mainHandler.post { onDone(false, "Invalid room code") }
            return
        }
        val uid = resolveUserUid(ctx)
        val userName = resolveUserName(ctx)

        ioExec.execute {
            try {
                val ref = childRef(getRoomsRootRef(), code)
                if (ref == null) {
                    mainHandler.post { onDone(false, "Cloud sync unavailable") }
                    return@execute
                }
                val listenerCls = Class.forName("com.google.firebase.database.ValueEventListener")
                val proxy = Proxy.newProxyInstance(listenerCls.classLoader, arrayOf(listenerCls), InvocationHandler { _, method, args ->
                    if (method.name == "onDataChange" && args != null && args.isNotEmpty()) {
                        val parsed = parseRoomSnapshot(args[0])
                        if (parsed == null) {
                            mainHandler.post { onDone(false, "Room \"$code\" not found or closed") }
                        } else {
                            val mRef = childRef(childRef(ref, "members"), uid)
                            try { mRef?.javaClass?.getMethod("setValue", Any::class.java)?.invoke(mRef, userName) } catch (_: Throwable) {}
                            val updatedMembers = (parsed.members + userName).distinct()
                            val joined = parsed.copy(members = updatedMembers, memberCount = updatedMembers.size)
                            activeRoom = joined
                            currentRoomCode = code
                            try {
                                val patch = hashMapOf<String, Any>("memberCount" to updatedMembers.size, "updatedAt" to System.currentTimeMillis())
                                ref.javaClass.getMethod("updateChildren", Map::class.java).invoke(ref, patch)
                            } catch (_: Throwable) {}
                            attachActiveRoomListener(ctx, code)
                            maybeApplyRemoteTrackSync(ctx, null, joined)
                            notifyStatusAndUi()
                            mainHandler.post { onDone(true, "Joined \"${joined.name}\"!") }
                        }
                    }
                    null
                })
                ref.javaClass.getMethod("addListenerForSingleValueEvent", listenerCls).invoke(ref, proxy)
            } catch (_: Throwable) {
                mainHandler.post { onDone(false, "Could not connect to room") }
            }
        }
    }

    fun shutdown() {
        detachActiveRoomListener()
        val dRef = directoryRefObj
        val dLst = directoryListenerObj
        directoryRefObj = null
        directoryListenerObj = null
        directoryAttached = false
        if (dRef != null && dLst != null) {
            ioExec.execute {
                try {
                    val listenerCls = Class.forName("com.google.firebase.database.ValueEventListener")
                    dRef.javaClass.getMethod("removeEventListener", listenerCls).invoke(dRef, dLst)
                } catch (_: Throwable) {}
            }
        }
        if (musicListenerAttached) {
            musicListenerAttached = false
            NovaMusicEngine.removeListener(musicSyncListener)
        }
    }

    // ================= SMOKED LIQUID-GLASS BOTTOM-SHEET UI (ZERO GREEN PAINT, PURE ICONS, NO RADIO!) =================

    fun buildLiveRoomsAndRadioOverlay(
        activity: Activity,
        rootFrame: FrameLayout,
        insertBefore: View,
        makeBackBtn: (() -> Unit) -> View,
        onClose: () -> Unit,
        onPickSongInMusicTab: () -> Unit
    ): Triple<FrameLayout, (Int) -> Unit, () -> Unit> {
        ensureMusicSyncAttached(activity)
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        // Fresh lightweight RoomGlyph per ImageView -> ZERO icon bounds clipping!
        fun glyph(kind: String, tint: Int): RoomGlyph = RoomGlyph(kind, tint)

        val roundedOutline14 = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(14).toFloat()) }
        }
        val roundedOutline10 = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(10).toFloat()) }
        }

        @SuppressLint("ClickableViewAccessibility")
        fun applyGlassSpring(v: View, scaleDown: Float = 0.91f) {
            v.setOnTouchListener { target, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        target.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        target.animate().scaleX(scaleDown).scaleY(scaleDown).alpha(0.86f).setDuration(75L)
                            .setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        target.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(165L)
                            .setInterpolator(OvershootInterpolator(2.1f)).start()
                    }
                }
                false
            }
        }

        fun makeGlassCardBg(radiusDp: Int = 22, elevated: Boolean = false): GradientDrawable =
            GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                if (elevated) {
                    intArrayOf(Color.parseColor("#2EFFFFFF"), Color.parseColor("#18FFFFFF"), Color.parseColor("#12FFFFFF"))
                } else {
                    intArrayOf(Color.parseColor("#1EFFFFFF"), Color.parseColor("#10FFFFFF"))
                }
            ).apply {
                cornerRadius = dp(radiusDp).toFloat()
                setStroke(dp(1), Color.parseColor(if (elevated) "#48FFFFFF" else "#28FFFFFF"))
            }

        fun makeGlassIconBtn(
            iconKind: String,
            iconTint: Int = Color.WHITE,
            bgColor: Int = Color.parseColor("#20FFFFFF"),
            strokeColor: Int = Color.parseColor("#3BFFFFFF"),
            sizeDp: Int = 38,
            onClick: () -> Unit
        ): FrameLayout {
            return FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(bgColor)
                    setStroke(dp(1), strokeColor)
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(sizeDp * 48 / 100), dp(sizeDp * 48 / 100), Gravity.CENTER)
                    setImageDrawable(glyph(iconKind, iconTint))
                })
                setOnClickListener { onClick() }
                applyGlassSpring(this, 0.88f)
            }
        }

        fun loadRealSongArt(iv: ImageView, artworkUrl: String?, trackId: String?) {
            try {
                var src: Any? = null
                val cur = NovaMusicEngine.currentTrack
                if (cur != null && (trackId.isNullOrBlank() || cur.id == trackId)) {
                    val cached = NovaMusicEngine.getCachedArtPath(activity, cur)
                    if (!cached.isNullOrBlank() && File(cached).exists()) src = File(cached)
                    else if (!cur.artworkUrl.isNullOrBlank()) src = cur.artworkUrl
                }
                if (src == null && !artworkUrl.isNullOrBlank()) src = artworkUrl
                if (src == null) {
                    val defUri = PrefsManager(activity).defaultMusicCoverUri
                    if (!defUri.isNullOrBlank()) src = Uri.parse(defUri)
                }
                val finalSrc: Any = src ?: R.drawable.img_music_cover_default
                val tagKey = "room_art|$finalSrc"
                if (iv.tag == tagKey && iv.drawable != null) return
                iv.tag = tagKey
                iv.clearColorFilter() // CRITICAL: NEVER tint song artwork!
                Glide.with(activity)
                    .load(finalSrc)
                    .override(160, 160)
                    .format(DecodeFormat.PREFER_RGB_565)
                    .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                    .dontAnimate()
                    .centerCrop()
                    .error(R.drawable.img_music_cover_default)
                    .into(iv)
            } catch (_: Throwable) {
                iv.clearColorFilter()
                iv.setImageResource(R.drawable.img_music_cover_default)
            }
        }

        // Root Dim Backdrop (Tap outside sheet to dismiss smoothly)
        val overlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#B8040508"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
            setOnClickListener { onClose() }
        }

        val sheetH = (activity.resources.displayMetrics.heightPixels * 0.84f).toInt()
        val sheet = LinearLayout(activity).apply {
            tag = "nova_rooms_sheet_card"
            orientation = LinearLayout.VERTICAL
            isClickable = true
            isFocusable = true
            background = ObsidianAuroraSheetDrawable(dp(30).toFloat(), dp(1).coerceAtLeast(2).toFloat())
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                sheetH,
                Gravity.BOTTOM
            )
            setPadding(dp(16), dp(10), dp(16), dp(16))
        }

        // Specular Top Drag Handle
        sheet.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(12)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(2).toFloat()
                setColor(Color.parseColor("#66FFFFFF"))
            }
        })

        // Clean Glass Header (NO Radio tab! Pure Music Rooms!)
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val hTitleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        hTitleCol.addView(TextView(activity).apply {
            text = "Music Rooms"
            setTextColor(Color.WHITE)
            textSize = 21f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = -0.01f
        })
        hTitleCol.addView(TextView(activity).apply {
            text = "Listen together in real-time sync"
            setTextColor(Color.parseColor("#A1A1AA"))
            textSize = 11.5f
        })

        val liveCountPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#1EFFFFFF"))
                setStroke(dp(1), Color.parseColor("#35FFFFFF"))
            }
            setPadding(dp(10), dp(6), dp(11), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(8)
            }
        }
        liveCountPill.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(6) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#FF4B5C")) }
        })
        val tvHeaderLiveCnt = TextView(activity).apply {
            text = "0 LIVE"
            setTextColor(Color.WHITE)
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        liveCountPill.addView(tvHeaderLiveCnt)

        val btnCloseSheet = makeGlassIconBtn("close", Color.WHITE, sizeDp = 36) { onClose() }
        header.addView(hTitleCol)
        header.addView(liveCountPill)
        header.addView(btnCloseSheet)
        sheet.addView(header)

        // Scrollable Body inside Bottom Sheet
        val scroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(14)
            }
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val bodyCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(18))
        }
        scroll.addView(bodyCol)
        sheet.addView(scroll)
        overlay.addView(sheet)

        // Forward declaration for Live Poster Card Share Studio Modal
        var openPosterShareStudio: ((LiveRoom) -> Unit)? = null

        fun showJoinByCodeDialog() {
            val et = EditText(activity).apply {
                hint = "Enter 6-char code or paste invite link"
                setSingleLine(true)
            }
            val wrap = LinearLayout(activity).apply {
                setPadding(dp(20), dp(12), dp(20), dp(4))
                addView(et)
            }
            AlertDialog.Builder(activity)
                .setTitle("Join Music Room")
                .setView(wrap)
                .setPositiveButton("Join") { _, _ ->
                    val input = et.text.toString().trim()
                    if (input.isNotBlank()) {
                        joinRoomByInviteInput(activity, input) { _, msg ->
                            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        fun showRenameRoomDialog(room: LiveRoom) {
            val et = EditText(activity).apply {
                hint = "Room name"
                setText(room.name)
                setSelection(room.name.length)
                setSingleLine(true)
            }
            val wrap = LinearLayout(activity).apply {
                setPadding(dp(20), dp(12), dp(20), dp(4))
                addView(et)
            }
            AlertDialog.Builder(activity)
                .setTitle("Rename Room")
                .setView(wrap)
                .setPositiveButton("Save") { _, _ ->
                    val v = et.text.toString().trim()
                    if (v.isNotBlank()) {
                        renameActiveRoom(activity, v)
                        Toast.makeText(activity, "Room renamed to \"$v\"", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        var lastRenderedSig = ""

        fun renderRoomsBody(force: Boolean = false) {
            val curRoom = activeRoom
            val allPub = publicRooms
            val curTrk = NovaMusicEngine.currentTrack
            val isEngPlaying = NovaMusicEngine.isPlaying
            val liveCnt = maxOf(allPub.size, if (curRoom != null) 1 else 0)
            tvHeaderLiveCnt.text = "$liveCnt LIVE"

            val sig = buildString {
                append(curRoom?.code).append('|').append(curRoom?.name).append('|')
                append(curRoom?.locked).append('|').append(curRoom?.memberCount).append('|')
                append(curRoom?.trackId).append('|').append(curRoom?.isPlaying).append('|')
                append(curTrk?.id).append('|').append(isEngPlaying).append('|')
                append(allPub.joinToString(",") { "${it.code}:${it.name}:${it.memberCount}:${it.trackId}" })
            }
            if (!force && sig == lastRenderedSig && bodyCol.childCount > 0) return
            lastRenderedSig = sig
            bodyCol.removeAllViews()

            val myUid = resolveUserUid(activity)

            // 1. TOP CARD: EITHER HERO CREATE/JOIN OR ACTIVE LIVE ROOM
            if (curRoom == null) {
                val hero = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = makeGlassCardBg(24, elevated = true)
                    setPadding(dp(18), dp(18), dp(18), dp(18))
                }
                hero.addView(TextView(activity).apply {
                    text = "REAL-TIME AUDIO SYNC"
                    setTextColor(Color.parseColor("#CBD5E1"))
                    textSize = 10f
                    setTypeface(null, Typeface.BOLD)
                    letterSpacing = 0.14f
                })
                hero.addView(TextView(activity).apply {
                    text = "Listen Together Live"
                    setTextColor(Color.WHITE)
                    textSize = 20f
                    setTypeface(null, Typeface.BOLD)
                    setPadding(0, dp(4), 0, dp(4))
                })
                hero.addView(TextView(activity).apply {
                    text = "Tap + to spin up an instant room with a cool name — edit anytime with the pencil icon."
                    setTextColor(Color.parseColor("#A1A1AA"))
                    textSize = 12f
                })

                // Action Row: Primary Frosted White Pill (+ Create) + Smoked Glass Icon Pill (Join)
                val actRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dp(16)
                    }
                }
                val btnCreate = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        cornerRadius = dp(24).toFloat()
                        setColor(Color.parseColor("#F5F5F7"))
                    }
                    setPadding(dp(16), dp(12), dp(18), dp(12))
                    layoutParams = LinearLayout.LayoutParams(0, dp(46), 1.35f).apply { marginEnd = dp(10) }
                    setOnClickListener {
                        if (!NovaPremiumSystem.canHostLiveRooms(activity)) {
                            NovaPremiumSystem.showUpgradePromptDialog(
                                activity = activity,
                                featureTitle = "Host & Create Live Rooms",
                                reason = "Joining Live Rooms is unlocked with Nova Pro. Hosting & creating your own private Live Rooms unlocks with Nova Ultra (Lifetime)!",
                                recommendedTier = NovaPremiumSystem.TIER_ULTRA
                            ) { NovaPremiumSystem.openPremiumPlansDialog(activity) }
                            return@setOnClickListener
                        }
                        createInstantRoom(activity) { created ->
                            Toast.makeText(activity, "Live Room \"${created.name}\" created!", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                btnCreate.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(7) }
                    setImageDrawable(glyph("plus", Color.parseColor("#0B0D12")))
                })
                btnCreate.addView(TextView(activity).apply {
                    text = "Create Room"
                    setTextColor(Color.parseColor("#0B0D12"))
                    textSize = 13.5f
                    setTypeface(null, Typeface.BOLD)
                })
                applyGlassSpring(btnCreate, 0.94f)

                val btnJoin = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        cornerRadius = dp(24).toFloat()
                        setColor(Color.parseColor("#20FFFFFF"))
                        setStroke(dp(1), Color.parseColor("#42FFFFFF"))
                    }
                    setPadding(dp(14), dp(12), dp(16), dp(12))
                    layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f)
                    setOnClickListener { showJoinByCodeDialog() }
                }
                btnJoin.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply { marginEnd = dp(7) }
                    setImageDrawable(glyph("link", Color.WHITE))
                })
                btnJoin.addView(TextView(activity).apply {
                    text = "Join Code"
                    setTextColor(Color.WHITE)
                    textSize = 13f
                    setTypeface(null, Typeface.BOLD)
                })
                applyGlassSpring(btnJoin, 0.94f)

                actRow.addView(btnCreate)
                actRow.addView(btnJoin)
                hero.addView(actRow)
                bodyCol.addView(hero)
            } else {
                // ACTIVE ROOM LIQUID-GLASS CARD (Pure Icon Controls + Pencil Rename + Real Song Art!)
                val isHost = curRoom.hostUid == myUid
                val activeCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = makeGlassCardBg(24, elevated = true)
                    setPadding(dp(16), dp(16), dp(16), dp(16))
                }

                // Row 1: [● LIVE]  Room Name [✎]   .....   [🔒] [🚪 Leave] [✕ Close]
                val topRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val liveBadge = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply { marginEnd = dp(8) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#FF4B5C")) }
                }
                val tvRoomName = TextView(activity).apply {
                    text = curRoom.name
                    setTextColor(Color.WHITE)
                    textSize = 19f
                    setTypeface(null, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                topRow.addView(liveBadge)
                topRow.addView(tvRoomName)

                if (isHost) {
                    val btnRename = makeGlassIconBtn("pencil", Color.WHITE, sizeDp = 34) {
                        showRenameRoomDialog(curRoom)
                    }.apply { (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6) }
                    topRow.addView(btnRename)

                    val btnLock = makeGlassIconBtn(
                        iconKind = if (curRoom.locked) "lock" else "unlock",
                        iconTint = if (curRoom.locked) Color.parseColor("#FDE047") else Color.WHITE,
                        bgColor = if (curRoom.locked) Color.parseColor("#2EFDE047") else Color.parseColor("#20FFFFFF"),
                        strokeColor = if (curRoom.locked) Color.parseColor("#66FDE047") else Color.parseColor("#3BFFFFFF"),
                        sizeDp = 34
                    ) {
                        toggleLockActiveRoom(activity)
                        Toast.makeText(activity, if (!curRoom.locked) "Room locked (Host only)" else "Room unlocked (Open)", Toast.LENGTH_SHORT).show()
                    }.apply { (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6) }
                    topRow.addView(btnLock)
                }

                val btnLeave = makeGlassIconBtn(
                    iconKind = "leave",
                    iconTint = Color.parseColor("#FCA5A5"),
                    bgColor = Color.parseColor("#26EF4444"),
                    strokeColor = Color.parseColor("#55F87171"),
                    sizeDp = 34
                ) {
                    leaveActiveRoom(activity)
                    Toast.makeText(activity, "Left room", Toast.LENGTH_SHORT).show()
                }.apply { (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6) }
                topRow.addView(btnLeave)

                if (isHost) {
                    val btnCloseRm = makeGlassIconBtn(
                        iconKind = "power",
                        iconTint = Color.parseColor("#FF6B7A"),
                        bgColor = Color.parseColor("#33DC2626"),
                        strokeColor = Color.parseColor("#66EF4444"),
                        sizeDp = 34
                    ) {
                        closeActiveRoom(activity)
                        Toast.makeText(activity, "Room closed", Toast.LENGTH_SHORT).show()
                    }.apply { (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6) }
                    topRow.addView(btnCloseRm)
                }
                activeCard.addView(topRow)

                // Row 2: Status Meta Pills (Open/Locked • Live Count • Host)
                val metaLine = "${if (curRoom.locked) "Host Only" else "Open Room"}  •  ${curRoom.memberCount} listening  •  Host: ${curRoom.hostName}"
                activeCard.addView(TextView(activity).apply {
                    text = metaLine
                    setTextColor(Color.parseColor("#A1A1AA"))
                    textSize = 11.5f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(5), 0, dp(12))
                })

                // Row 3: REAL ALBUM ARTWORK NOW-PLAYING GLASS CARD + [Play/Pause] [Pick Song] Icons!
                val displayTitle = curRoom.trackTitle.ifBlank { curTrk?.title ?: "No song playing yet" }
                val displayArtist = curRoom.trackArtist.ifBlank { curTrk?.artist ?: "Tap the music icon to pick a track" }
                val displayArtUrl = curRoom.trackArtworkUrl.ifBlank { curTrk?.artworkUrl ?: "" }
                val displayTrackId = curRoom.trackId.ifBlank { curTrk?.id ?: "" }
                val isCurrentlySpinning = if (curTrk != null && (displayTrackId.isBlank() || curTrk.id == displayTrackId)) isEngPlaying else curRoom.isPlaying

                val trackCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(18).toFloat()
                        setColor(Color.parseColor("#1AFFFFFF"))
                        setStroke(dp(1), Color.parseColor("#2EFFFFFF"))
                    }
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                }

                val ivArt = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(62), dp(62)).apply { marginEnd = dp(12) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    outlineProvider = roundedOutline14
                    clipToOutline = true
                    setOnClickListener { onPickSongInMusicTab() }
                }
                loadRealSongArt(ivArt, displayArtUrl, displayTrackId)

                val tCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                }
                tCol.addView(TextView(activity).apply {
                    text = if (isCurrentlySpinning) "PLAYING IN SYNC" else if (curRoom.trackTitle.isNotBlank() || curTrk != null) "PAUSED IN ROOM" else "READY TO PLAY"
                    setTextColor(if (isCurrentlySpinning) Color.parseColor("#E4E4E7") else Color.parseColor("#94A3B8"))
                    textSize = 9.5f
                    setTypeface(null, Typeface.BOLD)
                    letterSpacing = 0.12f
                })
                tCol.addView(TextView(activity).apply {
                    text = displayTitle
                    setTextColor(Color.WHITE)
                    textSize = 14.5f
                    setTypeface(null, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(2), 0, dp(1))
                })
                tCol.addView(TextView(activity).apply {
                    text = displayArtist
                    setTextColor(Color.parseColor("#A1A1AA"))
                    textSize = 11.5f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })

                val btnPlayPause = makeGlassIconBtn(
                    iconKind = if (isCurrentlySpinning) "pause" else "play",
                    iconTint = Color.parseColor("#0B0D12"),
                    bgColor = Color.parseColor("#F5F5F7"),
                    strokeColor = Color.WHITE,
                    sizeDp = 38
                ) {
                    if (NovaMusicEngine.currentTrack == null) {
                        onPickSongInMusicTab()
                    } else {
                        NovaMusicEngine.togglePlayPause(activity)
                    }
                }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(7) }

                val btnPickSong = makeGlassIconBtn("music_add", Color.WHITE, sizeDp = 38) {
                    onPickSongInMusicTab()
                }

                trackCard.addView(ivArt)
                trackCard.addView(tCol)
                trackCard.addView(btnPlayPause)
                trackCard.addView(btnPickSong)
                activeCard.addView(trackCard)

                // Row 4: Frosted Invite Code Dock + [Copy Icon] + [Share Poster Card Icon]
                val inviteDock = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(18).toFloat()
                        setColor(Color.parseColor("#14FFFFFF"))
                        setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                    }
                    setPadding(dp(14), dp(11), dp(10), dp(11))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dp(12)
                    }
                }
                val codeCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                }
                codeCol.addView(TextView(activity).apply {
                    text = "INVITE CODE"
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 9.5f
                    setTypeface(null, Typeface.BOLD)
                    letterSpacing = 0.14f
                })
                codeCol.addView(TextView(activity).apply {
                    text = curRoom.code
                    setTextColor(Color.WHITE)
                    textSize = 18.5f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    letterSpacing = 0.16f
                })
                codeCol.addView(TextView(activity).apply {
                    text = "getnovapulse.vercel.app/?room=${curRoom.code}"
                    setTextColor(Color.parseColor("#A1A1AA"))
                    textSize = 10.5f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })

                val btnInviteFriend = makeGlassIconBtn(
                    iconKind = "user_plus",
                    iconTint = Color.parseColor("#1ED760"),
                    bgColor = Color.parseColor("#241ED760"),
                    strokeColor = Color.parseColor("#661ED760"),
                    sizeDp = 40
                ) {
                    val friends = NovaFriendZone.getFriendsList()
                    if (friends.isEmpty()) {
                        Toast.makeText(activity, "No friends added yet — open Friend Zone (top-right) to add by 5-digit ID!", Toast.LENGTH_LONG).show()
                    } else {
                        val labels = friends.map { f ->
                            val st = when {
                                f.isActivelyListening() -> "Listening: ${f.nowPlayingTitle}"
                                f.isRecentlyOnline() -> "Online"
                                else -> "Offline"
                            }
                            "${f.name}  •  $st"
                        }.toTypedArray()
                        AlertDialog.Builder(activity)
                            .setTitle("Invite Friend to \"${curRoom.name}\"")
                            .setItems(labels) { _, which ->
                                val target = friends[which]
                                NovaFriendZone.inviteFriendToSpecificRoom(activity, target, curRoom.code, curRoom.name) { _, msg ->
                                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                }
                            }
                            .setNegativeButton("Close", null)
                            .show()
                    }
                }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8) }

                val btnCopyCode = makeGlassIconBtn("copy", Color.WHITE, sizeDp = 40) {
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Room Code", curRoom.code))
                    Toast.makeText(activity, "Room code ${curRoom.code} copied!", Toast.LENGTH_SHORT).show()
                }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8) }

                val btnSharePoster = makeGlassIconBtn(
                    iconKind = "share",
                    iconTint = Color.parseColor("#0B0D12"),
                    bgColor = Color.parseColor("#F5F5F7"),
                    strokeColor = Color.WHITE,
                    sizeDp = 40
                ) {
                    openPosterShareStudio?.invoke(curRoom)
                }

                inviteDock.addView(codeCol)
                inviteDock.addView(btnInviteFriend)
                inviteDock.addView(btnCopyCode)
                inviteDock.addView(btnSharePoster)
                activeCard.addView(inviteDock)

                // Listeners list
                if (curRoom.members.isNotEmpty()) {
                    activeCard.addView(TextView(activity).apply {
                        text = "Listening now: ${curRoom.members.joinToString(", ")}"
                        setTextColor(Color.parseColor("#8E8E98"))
                        textSize = 11f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(dp(4), dp(10), dp(4), 0)
                    })
                }

                bodyCol.addView(activeCard)
            }

            // 2. LIVE PUBLIC ROOMS LIST
            val secRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(20); bottomMargin = dp(10)
                }
            }
            secRow.addView(TextView(activity).apply {
                text = "Live Public Rooms"
                setTextColor(Color.WHITE)
                textSize = 16.5f
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            secRow.addView(TextView(activity).apply {
                text = "${allPub.size} Active"
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.parseColor("#18FFFFFF"))
                    setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                }
                setPadding(dp(10), dp(4), dp(10), dp(4))
            })
            bodyCol.addView(secRow)

            if (allPub.isEmpty()) {
                val emptyGlass = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = makeGlassCardBg(22, elevated = false)
                    setPadding(dp(20), dp(26), dp(20), dp(26))
                }
                emptyGlass.addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { bottomMargin = dp(10) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#18FFFFFF"))
                        setStroke(dp(1), Color.parseColor("#33FFFFFF"))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                        setImageDrawable(glyph("headphones", Color.WHITE))
                    })
                })
                emptyGlass.addView(TextView(activity).apply {
                    text = "No Live Rooms Right Now"
                    setTextColor(Color.WHITE)
                    textSize = 14.5f
                    setTypeface(null, Typeface.BOLD)
                })
                emptyGlass.addView(TextView(activity).apply {
                    text = "Tap '+ Create Room' above to start a synced session with friends."
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 11.8f
                    gravity = Gravity.CENTER
                    setPadding(0, dp(4), 0, 0)
                })
                bodyCol.addView(emptyGlass)
            } else {
                for (rm in allPub) {
                    val isMine = curRoom?.code == rm.code
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = makeGlassCardBg(18, elevated = isMine)
                        setPadding(dp(11), dp(11), dp(12), dp(11))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = dp(9)
                        }
                        setOnClickListener {
                            if (!isMine) {
                                joinRoomByInviteInput(activity, rm.code) { _, msg ->
                                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                    applyGlassSpring(row, 0.96f)

                    val ivThumb = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)).apply { marginEnd = dp(12) }
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        outlineProvider = roundedOutline10
                        clipToOutline = true
                    }
                    loadRealSongArt(ivThumb, rm.trackArtworkUrl, rm.trackId)

                    val infoCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                    }
                    infoCol.addView(TextView(activity).apply {
                        text = rm.name
                        setTextColor(Color.WHITE)
                        textSize = 14.5f
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    infoCol.addView(TextView(activity).apply {
                        text = "${rm.memberCount} live • ${rm.hostName}"
                        setTextColor(Color.parseColor("#A1A1AA"))
                        textSize = 11f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    if (rm.trackTitle.isNotBlank()) {
                        infoCol.addView(TextView(activity).apply {
                            text = "♪ ${rm.trackTitle}"
                            setTextColor(Color.parseColor("#E4E4E7"))
                            textSize = 11f
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                            setPadding(0, dp(2), 0, 0)
                        })
                    }

                    val codeTag = TextView(activity).apply {
                        text = if (isMine) "JOINED" else rm.code
                        setTextColor(if (isMine) Color.parseColor("#0B0D12") else Color.WHITE)
                        textSize = 10f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(if (isMine) Color.parseColor("#F5F5F7") else Color.parseColor("#22FFFFFF"))
                            if (!isMine) setStroke(dp(1), Color.parseColor("#38FFFFFF"))
                        }
                        setPadding(dp(9), dp(5), dp(9), dp(5))
                    }

                    row.addView(ivThumb)
                    row.addView(infoCol)
                    row.addView(codeTag)
                    bodyCol.addView(row)
                }
            }
        }

        // ================= LIVE IN-APP CUSTOM ROOM POSTER SHARE STUDIO MODAL =================
        var posterModal: FrameLayout? = null
        var posterCardView: LinearLayout? = null
        var ivPosterPreview: ImageView? = null
        var pbPosterLoading: ProgressBar? = null
        var currentPosterBitmap: Bitmap? = null
        var activeThemeIdx = 0
        var customPosterNote = "Join in NovaPulse App  •  Real-Time Beat Sync"
        var posterRoomRef: LiveRoom? = null
        val themePills = mutableListOf<TextView>()

        fun regeneratePosterPreview() {
            val rm = posterRoomRef ?: return
            pbPosterLoading?.visibility = View.VISIBLE
            val themeIdxNow = activeThemeIdx
            val noteNow = customPosterNote
            val curTrk = NovaMusicEngine.currentTrack
            val artUrl = rm.trackArtworkUrl.ifBlank { curTrk?.artworkUrl ?: "" }
            val artCached = if (curTrk != null && (rm.trackId.isBlank() || curTrk.id == rm.trackId)) {
                NovaMusicEngine.getCachedArtPath(activity, curTrk)
            } else null

            posterExec.execute {
                val coverBmp = loadCoverBitmapBlocking(activity, artCached, artUrl)
                val rendered = renderCustomRoomPosterBitmap(
                    room = rm.copy(
                        trackTitle = rm.trackTitle.ifBlank { curTrk?.title ?: "Live Listening Session" },
                        trackArtist = rm.trackArtist.ifBlank { curTrk?.artist ?: "NovaMusic Synced Room" }
                    ),
                    coverArt = coverBmp,
                    themeIndex = themeIdxNow,
                    footerNote = noteNow
                )
                mainHandler.post {
                    if (activity.isFinishing || activity.isDestroyed) return@post
                    currentPosterBitmap = rendered
                    ivPosterPreview?.setImageBitmap(rendered)
                    pbPosterLoading?.visibility = View.GONE
                }
            }
        }

        fun ensurePosterModal(): FrameLayout {
            posterModal?.let { return it }

            val modal = FrameLayout(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                setBackgroundColor(Color.parseColor("#D8040508"))
                visibility = View.GONE
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    animate().alpha(0f).setDuration(140L).withEndAction { visibility = View.GONE }.start()
                }
            }

            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                isClickable = true
                isFocusable = true
                background = ObsidianAuroraSheetDrawable(dp(28).toFloat(), dp(1).coerceAtLeast(2).toFloat())
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM
                )
                setPadding(dp(16), dp(12), dp(16), dp(22))
            }

            // Header
            val mHead = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
            }
            val mTitleCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            mTitleCol.addView(TextView(activity).apply {
                text = "Room Invite Card"
                setTextColor(Color.WHITE); textSize = 18f; setTypeface(null, Typeface.BOLD)
            })
            mTitleCol.addView(TextView(activity).apply {
                text = "Live generated HD pass • Customize & share"
                setTextColor(Color.parseColor("#A1A1AA")); textSize = 11f
            })
            val btnEditNote = makeGlassIconBtn("pencil", Color.WHITE, sizeDp = 34) {
                val et = EditText(activity).apply { hint = "Custom tagline on card"; setText(customPosterNote); setSingleLine(true) }
                val wrap = LinearLayout(activity).apply { setPadding(dp(20), dp(10), dp(20), dp(4)); addView(et) }
                AlertDialog.Builder(activity)
                    .setTitle("Customize Card Tagline")
                    .setView(wrap)
                    .setPositiveButton("Apply") { _, _ ->
                        customPosterNote = et.text.toString().trim().ifBlank { "Join in NovaPulse App  •  Real-Time Beat Sync" }
                        regeneratePosterPreview()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8) }
            val btnCloseModal = makeGlassIconBtn("close", Color.WHITE, sizeDp = 34) {
                modal.animate().alpha(0f).setDuration(140L).withEndAction { modal.visibility = View.GONE }.start()
            }
            mHead.addView(mTitleCol); mHead.addView(btnEditNote); mHead.addView(btnCloseModal)
            card.addView(mHead)

            // Live HD Poster Preview Frame
            val previewH = (activity.resources.displayMetrics.heightPixels * 0.44f).toInt().coerceIn(dp(260), dp(390))
            val previewBox = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, previewH)
            }
            val ivPrev = ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                scaleType = ImageView.ScaleType.FIT_CENTER
                outlineProvider = roundedOutline14
                clipToOutline = true
            }
            val pb = ProgressBar(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER)
                visibility = View.GONE
            }
            previewBox.addView(ivPrev); previewBox.addView(pb)
            ivPosterPreview = ivPrev; pbPosterLoading = pb
            card.addView(previewBox)

            // 4 Live Card Theme Pills
            val themeRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(12); bottomMargin = dp(14)
                }
            }
            themePills.clear()
            fun syncThemePills() {
                themePills.forEachIndexed { idx, tv ->
                    val sel = idx == activeThemeIdx
                    tv.setTextColor(if (sel) Color.parseColor("#0B0D12") else Color.parseColor("#D4D4D8"))
                    tv.background = GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        setColor(if (sel) Color.parseColor("#F5F5F7") else Color.parseColor("#1AFFFFFF"))
                        if (!sel) setStroke(dp(1), Color.parseColor("#2EFFFFFF"))
                    }
                }
            }
            CARD_THEMES.forEachIndexed { idx, name ->
                val pill = TextView(activity).apply {
                    text = name; textSize = 11.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                    setPadding(dp(12), dp(7), dp(12), dp(7))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (idx < CARD_THEMES.lastIndex) marginEnd = dp(6)
                    }
                    setOnClickListener {
                        activeThemeIdx = idx
                        syncThemePills()
                        regeneratePosterPreview()
                    }
                }
                applyGlassSpring(pill, 0.93f)
                themePills.add(pill); themeRow.addView(pill)
            }
            syncThemePills()
            card.addView(themeRow)

            // 4 Advanced Glass Icon Actions: [Share Card+Code]  [Save]  [Code]  [Link]
            val shareActRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            }
            fun makeShareTile(icon: String, label: String, primary: Boolean, onTap: () -> Unit): LinearLayout {
                val col = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, if (primary) 1.35f else 1f)
                    setOnClickListener { onTap() }
                }
                val circle = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(46), dp(46))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (primary) Color.parseColor("#F5F5F7") else Color.parseColor("#20FFFFFF"))
                        setStroke(dp(1), if (primary) Color.WHITE else Color.parseColor("#3BFFFFFF"))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                        setImageDrawable(glyph(icon, if (primary) Color.parseColor("#0B0D12") else Color.WHITE))
                    })
                }
                val lbl = TextView(activity).apply {
                    text = label; setTextColor(if (primary) Color.WHITE else Color.parseColor("#CBD5E1"))
                    textSize = 10.5f; setTypeface(null, if (primary) Typeface.BOLD else Typeface.NORMAL)
                    setPadding(0, dp(5), 0, 0)
                }
                col.addView(circle); col.addView(lbl)
                applyGlassSpring(col, 0.90f)
                return col
            }

            shareActRow.addView(makeShareTile("share", "Share Card", true) {
                val rm = posterRoomRef ?: return@makeShareTile
                val bmp = currentPosterBitmap
                if (bmp == null) {
                    Toast.makeText(activity, "Generating card, wait a moment...", Toast.LENGTH_SHORT).show()
                    return@makeShareTile
                }
                sharePosterBitmapWithInvite(activity, bmp, rm)
            })
            shareActRow.addView(makeShareTile("download", "Save", false) {
                val rm = posterRoomRef ?: return@makeShareTile
                val bmp = currentPosterBitmap ?: return@makeShareTile
                val saved = savePosterToGallery(activity, bmp, rm.code)
                Toast.makeText(activity, if (saved != null) "Poster saved to Gallery!" else "Could not save poster", Toast.LENGTH_SHORT).show()
            })
            shareActRow.addView(makeShareTile("copy", "Code", false) {
                val rm = posterRoomRef ?: return@makeShareTile
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Room Code", rm.code))
                Toast.makeText(activity, "Code ${rm.code} copied!", Toast.LENGTH_SHORT).show()
            })
            shareActRow.addView(makeShareTile("link", "Link", false) {
                val rm = posterRoomRef ?: return@makeShareTile
                val link = roomInviteUrl(rm.code)
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Room Link", link))
                Toast.makeText(activity, "Invite link copied!", Toast.LENGTH_SHORT).show()
            })
            card.addView(shareActRow)

            modal.addView(card)
            overlay.addView(modal)
            posterModal = modal
            posterCardView = card
            return modal
        }

        openPosterShareStudio = { rm ->
            posterRoomRef = rm
            val m = ensurePosterModal()
            m.visibility = View.VISIBLE
            m.alpha = 0f
            m.animate().alpha(1f).setDuration(170L).start()
            posterCardView?.let { c ->
                c.translationY = dp(200).toFloat()
                c.animate().translationY(0f).setDuration(230L).setInterpolator(DecelerateInterpolator()).start()
            }
            regeneratePosterPreview()
        }

        // Attach cleanly above all app content
        rootFrame.addView(overlay)
        uiRefreshCallback = { renderRoomsBody(force = false) }
        renderRoomsBody(force = true)

        val selectSectionFn: (Int) -> Unit = { _ -> renderRoomsBody(force = true) }
        val refreshFn: () -> Unit = { renderRoomsBody(force = true) }
        return Triple(overlay, selectSectionFn, refreshFn)
    }

    // ================= IN-APP LIVE HD 1080x1350 POSTER CARD CANVAS ENGINE =================

    private fun loadCoverBitmapBlocking(ctx: Context, cachedFilePath: String?, artUrl: String): Bitmap? {
        try {
            if (!cachedFilePath.isNullOrBlank()) {
                val f = File(cachedFilePath)
                if (f.exists()) {
                    BitmapFactory.decodeFile(f.absolutePath)?.let { return it }
                }
            }
            if (artUrl.isNotBlank()) {
                return Glide.with(ctx.applicationContext).asBitmap().load(artUrl).submit(430, 430).get()
            }
            val defUri = PrefsManager(ctx).defaultMusicCoverUri
            if (!defUri.isNullOrBlank()) {
                return Glide.with(ctx.applicationContext).asBitmap().load(Uri.parse(defUri)).submit(430, 430).get()
            }
        } catch (_: Throwable) {}
        return null
    }

    private fun renderCustomRoomPosterBitmap(
        room: LiveRoom,
        coverArt: Bitmap?,
        themeIndex: Int,
        footerNote: String
    ): Bitmap {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        // Theme Orbs (0=Aurora, 1=Obsidian Mono, 2=Midnight, 3=Velvet)
        val (bgHex, orb1, orb2, orb3) = when (themeIndex) {
            1 -> listOf(Color.parseColor("#09090B"), Color.argb(65, 220, 224, 235), Color.argb(48, 120, 128, 145), Color.argb(40, 180, 186, 198))
            2 -> listOf(Color.parseColor("#060914"), Color.argb(120, 56, 130, 246), Color.argb(108, 124, 58, 237), Color.argb(80, 34, 211, 238))
            3 -> listOf(Color.parseColor("#11070A"), Color.argb(135, 225, 29, 72), Color.argb(100, 190, 90, 40), Color.argb(85, 136, 19, 55))
            else -> listOf(Color.parseColor("#07080C"), Color.argb(115, 190, 68, 98), Color.argb(105, 72, 88, 220), Color.argb(78, 215, 125, 65))
        }
        c.drawColor(bgHex)

        // Soft ambient blurred aurora orbs
        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        orbPaint.shader = RadialGradient(240f, 240f, 620f, orb1, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(240f, 240f, 620f, orbPaint)
        orbPaint.shader = RadialGradient(860f, 520f, 560f, orb2, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(860f, 520f, 560f, orbPaint)
        orbPaint.shader = RadialGradient(520f, 1150f, 540f, orb3, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(520f, 1150f, 540f, orbPaint)

        // Subtle Nothing-OS dot matrix
        val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(16, 255, 255, 255) }
        var yy = 44f
        while (yy < h) {
            var xx = 44f
            while (xx < w) {
                c.drawCircle(xx, yy, 1.5f, dotP)
                xx += 42f
            }
            yy += 42f
        }

        fun drawGlassBox(rect: RectF, rad: Float, fillColor: Int, borderColor: Int) {
            val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor; style = Paint.Style.FILL }
            c.drawRoundRect(rect, rad, rad, fillP)
            val sheenP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(rect.left, rect.top, rect.left, rect.top + 130f, Color.argb(26, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            }
            c.save()
            val clipP = Path().apply { addRoundRect(rect, rad, rad, Path.Direction.CW) }
            c.clipPath(clipP)
            c.drawRect(rect.left, rect.top, rect.right, rect.top + 130f, sheenP)
            c.restore()
            val rimP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = borderColor; style = Paint.Style.STROKE; strokeWidth = 2.4f }
            c.drawRoundRect(rect, rad, rad, rimP)
        }

        // Main Frosted Pass Card
        val cardRect = RectF(64f, 72f, w - 64f, h - 72f)
        drawGlassBox(cardRect, 54f, Color.argb(182, 16, 18, 25), Color.argb(68, 255, 255, 255))

        // Header: NOVAMUSIC + LIVE SYNC pill
        val pBrand = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 34f; typeface = Typeface.create("sans-serif", Typeface.BOLD) }
        val pSub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(195, 185, 193, 210); textSize = 21f; letterSpacing = 0.08f }
        c.drawText("NOVAMUSIC", 118f, 154f, pBrand)
        c.drawText("LIVE LISTENING ROOM", 118f, 186f, pSub)

        val livePill = RectF(734f, 122f, 956f, 182f)
        drawGlassBox(livePill, 30f, Color.argb(26, 255, 255, 255), Color.argb(72, 255, 255, 255))
        c.drawCircle(766f, 152f, 8.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF4B5C") })
        c.drawText("LIVE SYNC", 788f, 161f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 24f; typeface = Typeface.create("sans-serif", Typeface.BOLD) })

        // Centerpiece Real Album Art (430x430 rounded 38px)
        val artSide = 430f
        val artL = (w - artSide) / 2f
        val artT = 236f
        val artRect = RectF(artL, artT, artL + artSide, artT + artSide)

        c.save()
        val artPath = Path().apply { addRoundRect(artRect, 38f, 38f, Path.Direction.CW) }
        c.clipPath(artPath)
        if (coverArt != null && !coverArt.isRecycled) {
            val srcSize = minOf(coverArt.width, coverArt.height)
            val sx = (coverArt.width - srcSize) / 2
            val sy = (coverArt.height - srcSize) / 2
            c.drawBitmap(coverArt, Rect(sx, sy, sx + srcSize, sy + srcSize), artRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        } else {
            // Premium vinyl fallback graphic (if no song chosen yet)
            val vGrad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(artL, artT, artL, artT + artSide, Color.parseColor("#D94A5A"), Color.parseColor("#2A2246"), Shader.TileMode.CLAMP)
            }
            c.drawRect(artRect, vGrad)
            val cx = artRect.centerX(); val cy = artRect.centerY() - 20f
            c.drawCircle(cx, cy, 118f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 255, 200, 150) })
            c.drawCircle(cx, cy, 95f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 232, 95, 108) })
            val grP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(55, 255, 255, 255); style = Paint.Style.STROKE; strokeWidth = 2f }
            for (r in 36..110 step 16) c.drawCircle(cx, cy, r.toFloat(), grP)
            c.drawCircle(cx, cy, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#12101B") })
        }
        // Bottom vignette on artwork
        c.drawRect(
            artL, artT + artSide * 0.58f, artL + artSide, artT + artSide,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, artT + artSide * 0.58f, 0f, artT + artSide, Color.TRANSPARENT, Color.argb(205, 10, 11, 16), Shader.TileMode.CLAMP)
            }
        )
        c.drawText("NOW SPINNING", artL + 26f, artT + artSide - 56f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(210, 240, 220, 215); textSize = 18f; typeface = Typeface.create("sans-serif", Typeface.BOLD); letterSpacing = 0.08f })
        val shortSong = ellipsizeText(room.trackTitle.ifBlank { "Live Listening Room" }, 22)
        c.drawText(shortSong, artL + 26f, artT + artSide - 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 28f; typeface = Typeface.create("sans-serif", Typeface.BOLD) })
        c.restore()
        c.drawRoundRect(artRect, 38f, 38f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 255, 255, 255); style = Paint.Style.STROKE; strokeWidth = 2.6f })

        // Mini EQ Glass Badge on Top-Right of Artwork
        val eqRect = RectF(artRect.right - 84f, artRect.top + 20f, artRect.right - 20f, artRect.top + 68f)
        drawGlassBox(eqRect, 18f, Color.argb(175, 12, 14, 20), Color.argb(82, 255, 255, 255))
        val eqP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        val heights = floatArrayOf(13f, 24f, 18f, 26f, 14f)
        heights.forEachIndexed { idx, bh ->
            val bx = eqRect.left + 15f + idx * 8.5f
            c.drawRoundRect(RectF(bx, eqRect.centerY() - bh / 2f, bx + 4.2f, eqRect.centerY() + bh / 2f), 2f, 2f, eqP)
        }

        // Room Name + Host & Live Count (Centered)
        val rnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 58f; typeface = Typeface.create("sans-serif", Typeface.BOLD); textAlign = Paint.Align.CENTER
        }
        c.drawText(ellipsizeText(room.name, 22), w / 2f, 744f, rnPaint)

        val hostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 198, 205, 220); textSize = 25f; textAlign = Paint.Align.CENTER
        }
        c.drawText("Hosted by ${ellipsizeText(room.hostName, 22)}  •  ${room.memberCount} Listening Now", w / 2f, 792f, hostPaint)

        // Now Playing Glass Strip
        val npRect = RectF(122f, 834f, w - 122f, 922f)
        drawGlassBox(npRect, 26f, Color.argb(22, 255, 255, 255), Color.argb(52, 255, 255, 255))
        c.drawCircle(168f, npRect.centerY(), 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(242, 255, 255, 255) })
        val tri = Path().apply {
            moveTo(162f, npRect.centerY() - 10f); lineTo(162f, npRect.centerY() + 10f); lineTo(179f, npRect.centerY()); close()
        }
        c.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B0D12") })
        c.drawText(ellipsizeText(room.trackTitle, 34), 212f, 874f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 25f; typeface = Typeface.create("sans-serif", Typeface.BOLD) })
        c.drawText(ellipsizeText("${room.trackArtist}  •  Synced Beat-to-Beat", 44), 212f, 904f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 178, 186, 204); textSize = 19.5f })

        // Ticket Perforation Line + Side Cutout Notches
        val perfY = 964f
        val dashP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(54, 255, 255, 255); strokeWidth = 2.4f }
        var px = 112f
        while (px < w - 118f) {
            c.drawLine(px, perfY, px + 11f, perfY, dashP)
            px += 24f
        }
        val notchP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgHex }
        c.drawCircle(cardRect.left, perfY, 22f, notchP)
        c.drawCircle(cardRect.right, perfY, 22f, notchP)

        // Bottom Invite Code + Link + Crisp Stylized QR Pass Block
        val passRect = RectF(110f, 1002f, w - 110f, 1186f)
        drawGlassBox(passRect, 32f, Color.argb(18, 255, 255, 255), Color.argb(56, 255, 255, 255))

        c.drawText("ROOM INVITE CODE", 148f, 1044f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 172, 182, 200); textSize = 20f; typeface = Typeface.create("sans-serif", Typeface.BOLD); letterSpacing = 0.08f })
        val spacedCode = room.code.toCharArray().joinToString(" ")
        c.drawText(spacedCode, 148f, 1114f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 62f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
        c.drawText("getnovapulse.vercel.app/?room=${room.code}", 148f, 1158f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 214, 220, 236); textSize = 21f })

        // Stylized Pass QR Box on right
        val qrSize = 136f
        val qrL = passRect.right - qrSize - 26f
        val qrT = passRect.centerY() - qrSize / 2f
        c.drawRoundRect(RectF(qrL, qrT, qrL + qrSize, qrT + qrSize), 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(245, 255, 255, 255) })
        drawStylizedQrMatrix(c, qrL + 14f, qrT + 14f, 108f, room.code)

        // Footer Note
        c.drawText(ellipsizeText(footerNote, 52), w / 2f, 1236f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(195, 175, 184, 202); textSize = 22f; textAlign = Paint.Align.CENTER
        })

        return bmp
    }

    private fun drawStylizedQrMatrix(c: Canvas, ox: Float, oy: Float, size: Float, seedText: String) {
        val n = 12
        val cell = size / n
        val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0D0F16") }
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

        fun finder(gx: Int, gy: Int) {
            val fx = ox + gx * cell; val fy = oy + gy * cell
            c.drawRoundRect(RectF(fx, fy, fx + 3 * cell, fy + 3 * cell), 4f, 4f, dark)
            c.drawRect(fx + cell * 0.55f, fy + cell * 0.55f, fx + cell * 2.45f, fy + cell * 2.45f, white)
            c.drawRect(fx + cell * 1.0f, fy + cell * 1.0f, fx + cell * 2.0f, fy + cell * 2.0f, dark)
        }
        finder(0, 0); finder(n - 3, 0); finder(0, n - 3)
        val rnd = Random(seedText.hashCode().toLong())
        for (gy in 0 until n) {
            for (gx in 0 until n) {
                if ((gx < 4 && gy < 4) || (gx >= n - 4 && gy < 4) || (gx < 4 && gy >= n - 4)) continue
                if (rnd.nextFloat() > 0.44f) {
                    val rx = ox + gx * cell + 1f; val ry = oy + gy * cell + 1f
                    c.drawRoundRect(RectF(rx, ry, rx + cell - 2f, ry + cell - 2f), 2f, 2f, dark)
                }
            }
        }
    }

    private fun ellipsizeText(s: String, maxChars: Int): String =
        if (s.length <= maxChars) s else s.take(maxChars - 1).trimEnd() + "…"

    private fun savePosterToGallery(ctx: Context, bmp: Bitmap, code: String): Uri? {
        return try {
            val fileName = "NovaRoom_${code}_${System.currentTimeMillis() % 10000}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val vals = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NovaPulse")
                }
                val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, vals) ?: return null
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 96, out)
                }
                uri
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "NovaPulse")
                if (!dir.exists()) dir.mkdirs()
                val f = File(dir, fileName)
                FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 96, it) }
                Uri.fromFile(f)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun sharePosterBitmapWithInvite(activity: Activity, bmp: Bitmap, room: LiveRoom) {
        val inviteText = buildString {
            append("Join my Live Music Room on NovaPulse!\n")
            append("Room: ${room.name}\n")
            append("Code: ${room.code}\n")
            append("Join Link: ${roomInviteUrl(room.code)}")
        }
        val uri = savePosterToGallery(activity, bmp, room.code)
        try {
            if (uri != null) {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, inviteText)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                activity.startActivity(Intent.createChooser(share, "Share Room Poster & Invite"))
            } else {
                val fallback = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, inviteText)
                }
                activity.startActivity(Intent.createChooser(fallback, "Share Room Invite"))
            }
        } catch (t: Throwable) {
            Toast.makeText(activity, "Share failed: ${t.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // ================= SMOKED OBSIDIAN LIQUID-GLASS SHEET BACKDROP (ZERO GREEN!) =================

    private class ObsidianAuroraSheetDrawable(private val cornerPx: Float, private val strokePx: Float) : Drawable() {
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val orb1Paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val orb2Paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
        }
        private val path = Path()
        private var lastW = -1; private var lastH = -1

        override fun draw(canvas: Canvas) {
            val b = bounds
            val w = b.width(); val h = b.height()
            if (w <= 0 || h <= 0) return
            if (w != lastW || h != lastH) {
                lastW = w; lastH = h
                path.reset()
                path.addRoundRect(
                    RectF(0f, 0f, w.toFloat(), h.toFloat()),
                    floatArrayOf(cornerPx, cornerPx, cornerPx, cornerPx, 0f, 0f, 0f, 0f),
                    Path.Direction.CW
                )
                bgPaint.shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    intArrayOf(Color.parseColor("#F013151D"), Color.parseColor("#F70D0E14"), Color.parseColor("#FC090A0E")),
                    floatArrayOf(0f, 0.35f, 1f),
                    Shader.TileMode.CLAMP
                )
                orb1Paint.shader = RadialGradient(
                    w * 0.16f, h * 0.04f, w * 0.62f,
                    Color.argb(46, 195, 76, 112), Color.TRANSPARENT, Shader.TileMode.CLAMP
                )
                orb2Paint.shader = RadialGradient(
                    w * 0.86f, h * 0.14f, w * 0.56f,
                    Color.argb(44, 88, 102, 225), Color.TRANSPARENT, Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, 0f, w.toFloat(), 0f,
                    intArrayOf(Color.parseColor("#18FFFFFF"), Color.parseColor("#66FFFFFF"), Color.parseColor("#38FFFFFF"), Color.parseColor("#18FFFFFF")),
                    floatArrayOf(0f, 0.30f, 0.70f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.save()
            canvas.clipPath(path)
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)
            canvas.drawCircle(w * 0.16f, h * 0.04f, w * 0.62f, orb1Paint)
            canvas.drawCircle(w * 0.86f, h * 0.14f, w * 0.56f, orb2Paint)
            canvas.restore()
            canvas.drawPath(path, rimPaint)
        }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(cf: ColorFilter?) {}
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    // ================= PURE VECTOR ICON SET FOR ROOMS & POSTER SHARE =================

    private class RoomGlyph(private val kind: String, tint: Int) : Drawable() {
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint; style = Paint.Style.STROKE; strokeWidth = 2.1f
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
                "close" -> {
                    canvas.drawLine(6.5f, 6.5f, 17.5f, 17.5f, stroke)
                    canvas.drawLine(17.5f, 6.5f, 6.5f, 17.5f, stroke)
                }
                "plus" -> {
                    canvas.drawLine(12f, 5f, 12f, 19f, stroke)
                    canvas.drawLine(5f, 12f, 19f, 12f, stroke)
                }
                "user_plus" -> {
                    canvas.drawCircle(9.2f, 8.0f, 3.3f, stroke)
                    canvas.drawPath(Path().apply {
                        moveTo(3.5f, 18.8f); cubicTo(3.5f, 15.4f, 6.1f, 13.8f, 9.2f, 13.8f); cubicTo(12.3f, 13.8f, 14.9f, 15.4f, 14.9f, 18.8f)
                    }, stroke)
                    canvas.drawLine(18.5f, 8.8f, 18.5f, 14.6f, stroke)
                    canvas.drawLine(15.6f, 11.7f, 21.4f, 11.7f, stroke)
                }
                "pencil" -> {
                    val p = Path().apply {
                        moveTo(4f, 20f); lineTo(8.5f, 19f); lineTo(19f, 8.5f); lineTo(15.5f, 5f); lineTo(5f, 15.5f); close()
                    }
                    canvas.drawPath(p, stroke)
                }
                "lock" -> {
                    canvas.drawRoundRect(RectF(5f, 11f, 19f, 20f), 2.2f, 2.2f, stroke)
                    canvas.drawArc(RectF(8f, 4.5f, 16f, 14f), 180f, 180f, false, stroke)
                }
                "unlock" -> {
                    canvas.drawRoundRect(RectF(5f, 11f, 19f, 20f), 2.2f, 2.2f, stroke)
                    canvas.drawArc(RectF(8f, 4.5f, 16f, 14f), 180f, 140f, false, stroke)
                }
                "leave" -> {
                    canvas.drawPath(Path().apply { moveTo(10f, 4.5f); lineTo(5f, 4.5f); lineTo(5f, 19.5f); lineTo(10f, 19.5f) }, stroke)
                    canvas.drawLine(10f, 12f, 19.5f, 12f, stroke)
                    canvas.drawPath(Path().apply { moveTo(15.5f, 8f); lineTo(19.5f, 12f); lineTo(15.5f, 16f) }, stroke)
                }
                "power" -> {
                    canvas.drawLine(12f, 4f, 12f, 12f, stroke)
                    canvas.drawArc(RectF(5f, 5.5f, 19f, 19.5f), -50f, 280f, false, stroke)
                }
                "play" -> {
                    canvas.drawPath(Path().apply { moveTo(8f, 5.5f); lineTo(19f, 12f); lineTo(8f, 18.5f); close() }, fill)
                }
                "pause" -> {
                    canvas.drawRoundRect(RectF(7f, 5.5f, 10.5f, 18.5f), 1.4f, 1.4f, fill)
                    canvas.drawRoundRect(RectF(13.5f, 5.5f, 17f, 18.5f), 1.4f, 1.4f, fill)
                }
                "music_add" -> {
                    canvas.drawPath(Path().apply { moveTo(9f, 17f); lineTo(9f, 6.5f); lineTo(18f, 4.5f); lineTo(18f, 14.5f) }, stroke)
                    canvas.drawCircle(7f, 17f, 2.3f, fill)
                    canvas.drawCircle(16f, 14.8f, 2.3f, fill)
                }
                "copy" -> {
                    canvas.drawRoundRect(RectF(9f, 9f, 19f, 19f), 2f, 2f, stroke)
                    canvas.drawPath(Path().apply { moveTo(6.5f, 15f); lineTo(5f, 15f); lineTo(5f, 5f); lineTo(15f, 5f); lineTo(15f, 6.5f) }, stroke)
                }
                "share" -> {
                    canvas.drawCircle(17.5f, 6f, 2.4f, fill)
                    canvas.drawCircle(6.5f, 12f, 2.4f, fill)
                    canvas.drawCircle(17.5f, 18f, 2.4f, fill)
                    canvas.drawLine(8.6f, 10.8f, 15.4f, 7.2f, stroke)
                    canvas.drawLine(8.6f, 13.2f, 15.4f, 16.8f, stroke)
                }
                "link" -> {
                    canvas.drawRoundRect(RectF(4f, 9f, 13f, 15f), 3f, 3f, stroke)
                    canvas.drawRoundRect(RectF(11f, 9f, 20f, 15f), 3f, 3f, stroke)
                }
                "download" -> {
                    canvas.drawLine(12f, 4.5f, 12f, 15f, stroke)
                    canvas.drawPath(Path().apply { moveTo(7.5f, 11f); lineTo(12f, 15.5f); lineTo(16.5f, 11f) }, stroke)
                    canvas.drawPath(Path().apply { moveTo(5f, 18f); lineTo(5f, 19.5f); lineTo(19f, 19.5f); lineTo(19f, 18f) }, stroke)
                }
                "headphones" -> {
                    canvas.drawArc(RectF(4.5f, 5f, 19.5f, 20f), 180f, 180f, false, stroke)
                    canvas.drawRoundRect(RectF(4f, 12.5f, 7.8f, 19f), 1.8f, 1.8f, fill)
                    canvas.drawRoundRect(RectF(16.2f, 12.5f, 20f, 19f), 1.8f, 1.8f, fill)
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
