package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.ClipData
import android.graphics.drawable.ColorDrawable
import android.view.Window
import android.view.WindowManager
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
import android.widget.HorizontalScrollView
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
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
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
        // Zero-waste Firebase policy: Public room directory is removed, so NEVER open idle root listeners!
        // Firebase connects ONLY to the specific room code when creating/joining a room, and detaches on leave.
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

        // Interactive Draggable Top Handle (----) — Grab & slide UP to expand, DOWN to peek or dismiss!
        val screenH = activity.resources.displayMetrics.heightPixels
        val minPeekH = (screenH * 0.54f).toInt()
        val normalH = sheetH
        val maxExpandH = (screenH * 0.94f).toInt()

        val handlePill = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(48), dp(4), Gravity.CENTER)
            background = GradientDrawable().apply {
                cornerRadius = dp(3).toFloat()
                setColor(Color.parseColor("#7AFFFFFF"))
            }
        }
        val handleTouchZone = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(30)).apply {
                bottomMargin = dp(4)
            }
            isClickable = true
            isFocusable = true
            addView(handlePill)
        }
        var dragStartRawY = 0f
        var dragStartH = normalH
        var dragDownTime = 0L
        handleTouchZone.setOnTouchListener { v, ev ->
            val lp = sheet.layoutParams as? FrameLayout.LayoutParams ?: return@setOnTouchListener false
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragStartRawY = ev.rawY
                    dragStartH = lp.height.takeIf { it > 0 } ?: sheet.height.coerceAtLeast(normalH)
                    dragDownTime = System.currentTimeMillis()
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    handlePill.animate().scaleX(1.28f).alpha(1f).setDuration(100L).start()
                    (handlePill.background as? GradientDrawable)?.setColor(Color.parseColor("#E0F2FE"))
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = ev.rawY - dragStartRawY
                    if (dy < 0f) {
                        // Pulling UP -> smoothly expand sheet height up to 94% screen!
                        sheet.translationY = 0f
                        lp.height = (dragStartH - dy.toInt()).coerceIn(minPeekH, maxExpandH)
                        sheet.layoutParams = lp
                    } else {
                        val candidateH = dragStartH - dy.toInt()
                        if (candidateH >= minPeekH) {
                            sheet.translationY = 0f
                            lp.height = candidateH
                            sheet.layoutParams = lp
                        } else {
                            // Past peek floor -> smoothly translate sheet down toward dismiss!
                            lp.height = minPeekH
                            sheet.layoutParams = lp
                            sheet.translationY = (minPeekH - candidateH).toFloat()
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handlePill.animate().scaleX(1f).setDuration(140L).start()
                    (handlePill.background as? GradientDrawable)?.setColor(Color.parseColor("#7AFFFFFF"))
                    val totalDy = ev.rawY - dragStartRawY
                    val dt = (System.currentTimeMillis() - dragDownTime).coerceAtLeast(1L)
                    val fastDown = totalDy > dp(64) && dt < 240L
                    val fastUp = totalDy < -dp(64) && dt < 240L

                    if (sheet.translationY > dp(95) || (fastDown && dragStartH <= normalH + dp(12))) {
                        // Smoothly slide off-screen & close
                        sheet.animate()
                            .translationY(sheet.height.toFloat().coerceAtLeast(dp(340).toFloat()))
                            .setDuration(175L)
                            .setInterpolator(DecelerateInterpolator())
                            .withEndAction {
                                lp.height = normalH
                                sheet.layoutParams = lp
                                sheet.translationY = 0f
                                onClose()
                            }
                            .start()
                    } else {
                        val targetH = when {
                            fastUp -> maxExpandH
                            fastDown -> minPeekH
                            lp.height >= (normalH + maxExpandH) / 2 -> maxExpandH
                            lp.height <= (minPeekH + normalH) / 2 -> minPeekH
                            else -> normalH
                        }
                        if (sheet.translationY > 0f) {
                            sheet.animate().translationY(0f).setDuration(190L).setInterpolator(DecelerateInterpolator()).start()
                        }
                        val curH = lp.height.takeIf { it > 0 } ?: normalH
                        android.animation.ValueAnimator.ofInt(curH, targetH).apply {
                            duration = 210L
                            interpolator = DecelerateInterpolator()
                            addUpdateListener { anim ->
                                lp.height = anim.animatedValue as Int
                                sheet.layoutParams = lp
                            }
                            start()
                        }
                    }
                    true
                }
                else -> false
            }
        }
        sheet.addView(handleTouchZone)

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
            if (curRoom != null) {
                liveCountPill.visibility = View.VISIBLE
                tvHeaderLiveCnt.text = "${curRoom.memberCount} LIVE"
            } else {
                liveCountPill.visibility = View.GONE
            }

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

            // Compact height when no room joined (zero empty bottom void!)
            val lpSheet = sheet.layoutParams as? FrameLayout.LayoutParams
            if (lpSheet != null) {
                val desiredH = if (curRoom == null) (screenH * 0.46f).toInt() else normalH
                if (lpSheet.height != desiredH) {
                    lpSheet.height = desiredH
                    sheet.layoutParams = lpSheet
                }
            }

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

        // 100% REAL Scannable QR Pass Box on right (encodes full room invite URL!)
        val qrSize = 152f
        val qrL = passRect.right - qrSize - 20f
        val qrT = passRect.centerY() - qrSize / 2f
        c.drawRoundRect(RectF(qrL, qrT, qrL + qrSize, qrT + qrSize), 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        drawRealQrCode(c, qrL + 11f, qrT + 11f, qrSize - 22f, roomInviteUrl(room.code))

        // Footer Note
        c.drawText(ellipsizeText(footerNote, 52), w / 2f, 1236f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(195, 175, 184, 202); textSize = 22f; textAlign = Paint.Align.CENTER
        })

        return bmp
    }

    // ================= 100% REAL ISO/IEC 18004 SCANNABLE QR CODE ENGINE (VERSIONS 1..5, EC LEVEL L) =================

    private val qrGfExp = IntArray(512).also { exp ->
        var x = 1
        for (i in 0 until 255) {
            exp[i] = x
            x = x shl 1
            if ((x and 0x100) != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) exp[i] = exp[i - 255]
    }

    private val qrGfLog = IntArray(256).also { log ->
        for (i in 0 until 255) log[qrGfExp[i]] = i
    }

    private fun qrGfMul(a: Int, b: Int): Int =
        if (a == 0 || b == 0) 0 else qrGfExp[qrGfLog[a] + qrGfLog[b]]

    private fun qrReedSolomonEncode(dataBytes: IntArray, ecLen: Int): IntArray {
        var gen = intArrayOf(1)
        for (i in 0 until ecLen) {
            val nxt = IntArray(gen.size + 1)
            val alpha = qrGfExp[i]
            for (j in gen.indices) {
                nxt[j] = nxt[j] xor gen[j]
                nxt[j + 1] = nxt[j + 1] xor qrGfMul(gen[j], alpha)
            }
            gen = nxt
        }
        val rem = IntArray(dataBytes.size + ecLen)
        System.arraycopy(dataBytes, 0, rem, 0, dataBytes.size)
        for (i in dataBytes.indices) {
            val coef = rem[i]
            if (coef != 0) {
                for (j in 1 until gen.size) {
                    rem[i + j] = rem[i + j] xor qrGfMul(gen[j], coef)
                }
            }
        }
        return rem.copyOfRange(dataBytes.size, rem.size)
    }

    private fun encodeRealQrMatrix(content: String): Array<BooleanArray> {
        val rawFull = content.toByteArray(Charsets.UTF_8)
        // Versions 1..5 EC Level L (single block): (ver, size, dataCw, ecCw, alignPos)
        val specs = arrayOf(
            intArrayOf(1, 21, 19, 7, 0),
            intArrayOf(2, 25, 34, 10, 18),
            intArrayOf(3, 29, 55, 15, 22),
            intArrayOf(4, 33, 80, 20, 26),
            intArrayOf(5, 37, 108, 26, 30)
        )
        var chosen = specs.last()
        for (sp in specs) {
            if (rawFull.size <= sp[2] - 2) {
                chosen = sp
                break
            }
        }
        val ver = chosen[0]
        val size = chosen[1]
        val dataCw = chosen[2]
        val ecCw = chosen[3]
        val alignEnd = chosen[4]
        val raw = if (rawFull.size > dataCw - 2) rawFull.copyOf(dataCw - 2) else rawFull

        val bits = ArrayList<Int>(dataCw * 8)
        fun pushBits(value: Int, count: Int) {
            for (k in count - 1 downTo 0) bits.add((value ushr k) and 1)
        }
        pushBits(0b0100, 4) // Byte mode
        pushBits(raw.size, 8)
        for (b in raw) pushBits(b.toInt() and 0xFF, 8)
        val capBits = dataCw * 8
        pushBits(0, minOf(4, capBits - bits.size))
        while (bits.size % 8 != 0) bits.add(0)

        val codewords = IntArray(dataCw)
        var cwIdx = 0
        var bi = 0
        while (bi < bits.size && cwIdx < dataCw) {
            var v = 0
            for (j in 0 until 8) v = (v shl 1) or bits[bi + j]
            codewords[cwIdx++] = v
            bi += 8
        }
        var pi = 0
        while (cwIdx < dataCw) {
            codewords[cwIdx++] = if ((pi and 1) == 0) 0xEC else 0x11
            pi++
        }

        val ec = qrReedSolomonEncode(codewords, ecCw)
        val allCw = IntArray(dataCw + ecCw)
        System.arraycopy(codewords, 0, allCw, 0, dataCw)
        System.arraycopy(ec, 0, allCw, dataCw, ecCw)

        val mat = Array(size) { BooleanArray(size) }
        val isFunc = Array(size) { BooleanArray(size) }

        fun setFunc(x: Int, y: Int, dark: Boolean) {
            if (x in 0 until size && y in 0 until size) {
                mat[y][x] = dark
                isFunc[y][x] = true
            }
        }

        fun drawFinder(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val xx = cx + dx; val yy = cy + dy
                    if (xx in 0 until size && yy in 0 until size) {
                        val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                        setFunc(xx, yy, dist != 2 && dist != 4)
                    }
                }
            }
        }
        drawFinder(3, 3)
        drawFinder(size - 4, 3)
        drawFinder(3, size - 4)

        if (alignEnd > 0) {
            for (dy in -2..2) {
                for (dx in -2..2) {
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    setFunc(alignEnd + dx, alignEnd + dy, dist != 1)
                }
            }
        }

        for (i in 8 until size - 8) {
            setFunc(i, 6, (i % 2) == 0)
            setFunc(6, i, (i % 2) == 0)
        }
        setFunc(8, 4 * ver + 9, true)

        for (i in 0 until 9) {
            if (i != 6) {
                setFunc(8, i, false)
                setFunc(i, 8, false)
            }
        }
        for (i in 0 until 8) setFunc(size - 1 - i, 8, false)
        for (i in 0 until 7) setFunc(8, size - 1 - i, false)

        val stream = IntArray(allCw.size * 8)
        var sIdx = 0
        for (cw in allCw) {
            for (k in 7 downTo 0) stream[sIdx++] = (cw ushr k) and 1
        }
        var ptr = 0
        var upward = true
        var col = size - 1
        while (col >= 1) {
            if (col == 6) col--
            for (step in 0 until size) {
                val row = if (upward) (size - 1 - step) else step
                for (dx in 0 downTo -1) {
                    val xx = col + dx
                    if (!isFunc[row][xx]) {
                        mat[row][xx] = if (ptr < stream.size) (stream[ptr] == 1) else false
                        ptr++
                    }
                }
            }
            upward = !upward
            col -= 2
        }

        fun maskCond(m: Int, r: Int, c: Int): Boolean = when (m) {
            0 -> ((r + c) % 2) == 0
            1 -> (r % 2) == 0
            2 -> (c % 3) == 0
            3 -> ((r + c) % 3) == 0
            4 -> (((r / 2) + (c / 3)) % 2) == 0
            5 -> (((r * c) % 2) + ((r * c) % 3)) == 0
            6 -> ((((r * c) % 2) + ((r * c) % 3)) % 2) == 0
            else -> ((((r + c) % 2) + ((r * c) % 3)) % 2) == 0
        }

        fun formatBits(maskId: Int): Int {
            val data5 = (0b01 shl 3) or maskId // EC Level L = 01
            var rem = data5 shl 10
            for (i in 14 downTo 10) {
                if (((rem ushr i) and 1) != 0) rem = rem xor (0b10100110111 shl (i - 10))
            }
            return ((data5 shl 10) or rem) xor 0b101010000010010
        }

        val c1X = intArrayOf(0, 1, 2, 3, 4, 5, 7, 8, 8, 8, 8, 8, 8, 8, 8)
        val c1Y = intArrayOf(8, 8, 8, 8, 8, 8, 8, 8, 7, 5, 4, 3, 2, 1, 0)
        val c2X = intArrayOf(8, 8, 8, 8, 8, 8, 8, size - 8, size - 7, size - 6, size - 5, size - 4, size - 3, size - 2, size - 1)
        val c2Y = intArrayOf(size - 1, size - 2, size - 3, size - 4, size - 5, size - 6, size - 7, 8, 8, 8, 8, 8, 8, 8, 8)

        var bestGrid: Array<BooleanArray>? = null
        var bestPen = Int.MAX_VALUE
        for (m in 0 until 8) {
            val g = Array(size) { r -> BooleanArray(size) { c -> mat[r][c] } }
            for (r in 0 until size) {
                for (c in 0 until size) {
                    if (!isFunc[r][c] && maskCond(m, r, c)) g[r][c] = !g[r][c]
                }
            }
            val fb = formatBits(m)
            for (idx in 0 until 15) {
                val bit = ((fb ushr (14 - idx)) and 1) == 1
                g[c1Y[idx]][c1X[idx]] = bit
                g[c2Y[idx]][c2X[idx]] = bit
            }
            var dark = 0
            var pen = 0
            for (r in 0 until size) {
                var run = 1
                if (g[r][0]) dark++
                for (c in 1 until size) {
                    if (g[r][c]) dark++
                    if (g[r][c] == g[r][c - 1]) {
                        run++
                        if (run == 5) pen += 3 else if (run > 5) pen += 1
                    } else run = 1
                }
            }
            pen += kotlin.math.abs(dark * 20 - size * size * 10)
            if (pen < bestPen) {
                bestPen = pen
                bestGrid = g
            }
        }
        return bestGrid ?: mat
    }

    fun drawRealQrCode(c: Canvas, ox: Float, oy: Float, size: Float, content: String) {
        val grid = encodeRealQrMatrix(content)
        val n = grid.size
        val cell = size / n.toFloat()
        val dark = Paint().apply {
            color = Color.parseColor("#0A0C12")
            style = Paint.Style.FILL
            isAntiAlias = false
        }
        for (gy in 0 until n) {
            val top = oy + gy * cell
            val bottom = oy + (gy + 1) * cell + 0.35f
            for (gx in 0 until n) {
                if (grid[gy][gx]) {
                    val left = ox + gx * cell
                    val right = ox + (gx + 1) * cell + 0.35f
                    c.drawRect(left, top, right, bottom, dark)
                }
            }
        }
    }

    // ================= VVIP PLAYLIST SHARE CARD POSTER STUDIO (MATCHES ROOM INVITE CARD + REAL QR!) =================

    private fun renderPlaylistSharePosterBitmap(
        playlistName: String,
        creatorName: String,
        songCount: Int,
        topSongTitle: String,
        topSongArtist: String,
        shareCode: String,
        shareUrl: String,
        covers: List<Bitmap>,
        themeIndex: Int
    ): Bitmap {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val (bgHex, orb1, orb2, orb3) = when (themeIndex) {
            1 -> listOf(Color.parseColor("#09090B"), Color.argb(65, 220, 224, 235), Color.argb(48, 120, 128, 145), Color.argb(40, 180, 186, 198))
            2 -> listOf(Color.parseColor("#060914"), Color.argb(120, 56, 130, 246), Color.argb(108, 124, 58, 237), Color.argb(80, 34, 211, 238))
            3 -> listOf(Color.parseColor("#11070A"), Color.argb(135, 225, 29, 72), Color.argb(100, 190, 90, 40), Color.argb(85, 136, 19, 55))
            else -> listOf(Color.parseColor("#070A0D"), Color.argb(110, 30, 215, 96), Color.argb(100, 56, 130, 246), Color.argb(80, 168, 85, 247))
        }
        c.drawColor(bgHex)

        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        orbPaint.shader = RadialGradient(240f, 240f, 620f, orb1, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(240f, 240f, 620f, orbPaint)
        orbPaint.shader = RadialGradient(860f, 520f, 560f, orb2, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(860f, 520f, 560f, orbPaint)
        orbPaint.shader = RadialGradient(520f, 1150f, 540f, orb3, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(520f, 1150f, 540f, orbPaint)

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
            c.drawRoundRect(rect, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor; style = Paint.Style.FILL })
            val sheenP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(rect.left, rect.top, rect.left, rect.top + 130f, Color.argb(26, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            }
            c.save()
            c.clipPath(Path().apply { addRoundRect(rect, rad, rad, Path.Direction.CW) })
            c.drawRect(rect.left, rect.top, rect.right, rect.top + 130f, sheenP)
            c.restore()
            c.drawRoundRect(rect, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = borderColor; style = Paint.Style.STROKE; strokeWidth = 2.4f })
        }

        val cardRect = RectF(64f, 72f, w - 64f, h - 72f)
        drawGlassBox(cardRect, 54f, Color.argb(182, 16, 18, 25), Color.argb(68, 255, 255, 255))

        // Header
        c.drawText("NOVAMUSIC", 118f, 154f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 34f; typeface = Typeface.create("sans-serif", Typeface.BOLD) })
        c.drawText("CURATED PLAYLIST PASS", 118f, 186f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(195, 185, 193, 210); textSize = 21f; letterSpacing = 0.08f })

        val pillRect = RectF(726f, 122f, 956f, 182f)
        drawGlassBox(pillRect, 30f, Color.argb(30, 30, 215, 96), Color.argb(95, 30, 215, 96))
        c.drawCircle(760f, 152f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1ED760") })
        c.drawText("$songCount TRACKS", 780f, 161f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 23f; typeface = Typeface.create("sans-serif", Typeface.BOLD) })

        // Centerpiece Artwork (Single or 2x2 Album Collage!)
        val artSide = 430f
        val artL = (w - artSide) / 2f
        val artT = 236f
        val artRect = RectF(artL, artT, artL + artSide, artT + artSide)

        c.save()
        c.clipPath(Path().apply { addRoundRect(artRect, 38f, 38f, Path.Direction.CW) })
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (covers.size >= 4) {
            val half = artSide / 2f
            for (r in 0..1) {
                for (col in 0..1) {
                    val cv = covers[r * 2 + col]
                    val s = minOf(cv.width, cv.height)
                    val sx = (cv.width - s) / 2; val sy = (cv.height - s) / 2
                    val dst = RectF(artL + col * half, artT + r * half, artL + (col + 1) * half, artT + (r + 1) * half)
                    c.drawBitmap(cv, Rect(sx, sy, sx + s, sy + s), dst, bmpPaint)
                }
            }
        } else if (covers.isNotEmpty()) {
            val cv = covers.first()
            val s = minOf(cv.width, cv.height)
            val sx = (cv.width - s) / 2; val sy = (cv.height - s) / 2
            c.drawBitmap(cv, Rect(sx, sy, sx + s, sy + s), artRect, bmpPaint)
        } else {
            val vGrad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(artL, artT, artL, artT + artSide, Color.parseColor("#1ED760"), Color.parseColor("#1E293B"), Shader.TileMode.CLAMP)
            }
            c.drawRect(artRect, vGrad)
        }
        c.drawRect(
            artL, artT + artSide * 0.62f, artL + artSide, artT + artSide,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, artT + artSide * 0.62f, 0f, artT + artSide, Color.TRANSPARENT, Color.argb(205, 10, 11, 16), Shader.TileMode.CLAMP)
            }
        )
        c.drawText("NOVAMUSIC PLAYLIST", artL + 26f, artT + artSide - 54f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 30, 215, 96); textSize = 18f; typeface = Typeface.create("sans-serif", Typeface.BOLD); letterSpacing = 0.08f })
        c.drawText(ellipsizeText(playlistName, 20), artL + 26f, artT + artSide - 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 28f; typeface = Typeface.create("sans-serif", Typeface.BOLD) })
        c.restore()
        c.drawRoundRect(artRect, 38f, 38f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 255, 255, 255); style = Paint.Style.STROKE; strokeWidth = 2.6f })

        // Playlist Name & Creator
        c.drawText(ellipsizeText(playlistName, 22), w / 2f, 744f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 56f; typeface = Typeface.create("sans-serif", Typeface.BOLD); textAlign = Paint.Align.CENTER
        })
        c.drawText("Curated by ${ellipsizeText(creatorName, 22)}  •  $songCount Songs", w / 2f, 792f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 198, 205, 220); textSize = 25f; textAlign = Paint.Align.CENTER
        })

        // Featured Track Strip
        val npRect = RectF(122f, 834f, w - 122f, 922f)
        drawGlassBox(npRect, 26f, Color.argb(22, 255, 255, 255), Color.argb(52, 255, 255, 255))
        c.drawCircle(168f, npRect.centerY(), 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1ED760") })
        val tri = Path().apply {
            moveTo(162f, npRect.centerY() - 10f); lineTo(162f, npRect.centerY() + 10f); lineTo(179f, npRect.centerY()); close()
        }
        c.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B0D12") })
        c.drawText(ellipsizeText(topSongTitle.ifBlank { playlistName }, 34), 212f, 874f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 25f; typeface = Typeface.create("sans-serif", Typeface.BOLD) })
        c.drawText(ellipsizeText("${topSongArtist.ifBlank { "NovaMusic" }}  •  +${(songCount - 1).coerceAtLeast(0)} more tracks", 44), 212f, 904f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 178, 186, 204); textSize = 19.5f })

        // Ticket Perforation Line + Cutout Notches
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

        // Bottom Share Code + Link + 100% REAL Scannable QR Box!
        val passRect = RectF(110f, 1002f, w - 110f, 1186f)
        drawGlassBox(passRect, 32f, Color.argb(18, 255, 255, 255), Color.argb(56, 255, 255, 255))

        c.drawText("PLAYLIST SHARE CODE", 148f, 1044f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 172, 182, 200); textSize = 20f; typeface = Typeface.create("sans-serif", Typeface.BOLD); letterSpacing = 0.08f })
        val spacedCode = shareCode.toCharArray().joinToString(" ")
        c.drawText(spacedCode, 148f, 1114f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 52f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
        c.drawText("getnovapulse.vercel.app/?playlist=$shareCode", 148f, 1158f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 214, 220, 236); textSize = 19.5f })

        val qrSize = 152f
        val qrL = passRect.right - qrSize - 20f
        val qrT = passRect.centerY() - qrSize / 2f
        c.drawRoundRect(RectF(qrL, qrT, qrL + qrSize, qrT + qrSize), 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        drawRealQrCode(c, qrL + 11f, qrT + 11f, qrSize - 22f, shareUrl)

        c.drawText("Scan QR or import code inside NovaMusic Library", w / 2f, 1236f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(195, 175, 184, 202); textSize = 22f; textAlign = Paint.Align.CENTER
        })

        return bmp
    }

    @SuppressLint("SetTextI18n")
    fun openPlaylistShareCardDialog(
        activity: Activity,
        playlistName: String,
        tracks: List<NovaTrack>,
        shareCode: String,
        shareUrl: String,
        creatorName: String
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FA151822"), Color.parseColor("#FC0B0D13"))
            ).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#38FFFFFF"))
            }
            setPadding(dp(16), dp(10), dp(16), dp(18))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        // Top Drag Pill
        card.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#55FFFFFF")) }
        })

        // Header
        val head = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val hCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        hCol.addView(TextView(activity).apply { text = "Share Playlist Card"; setTextColor(Color.WHITE); textSize = 18.5f; setTypeface(null, Typeface.BOLD) })
        hCol.addView(TextView(activity).apply { text = "Scan real QR or share HD pass card"; setTextColor(Color.parseColor("#9DA3B4")); textSize = 11f })
        val btnClose = TextView(activity).apply {
            text = "✕"; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22FFFFFF")); setStroke(dp(1), Color.parseColor("#33FFFFFF")) }
            setOnClickListener { dlg.dismiss() }
        }
        head.addView(hCol); head.addView(btnClose)
        card.addView(head)

        // Live Poster Preview
        val previewBox = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(340)).apply { topMargin = dp(12); bottomMargin = dp(10) }
            background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(Color.parseColor("#0D0F16")) }
        }
        val ivPreview = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val prog = ProgressBar(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER)
        }
        previewBox.addView(ivPreview); previewBox.addView(prog)
        card.addView(previewBox)

        // 4 Theme Switcher Pills
        var themeIdx = 0
        var latestPoster: Bitmap? = null
        var loadedCovers: List<Bitmap>? = null
        val themeNames = listOf("Aurora", "Obsidian", "Midnight", "Velvet")
        val themeRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        val themeBtns = mutableListOf<TextView>()

        fun regenPoster() {
            prog.visibility = View.VISIBLE
            val pickTheme = themeIdx
            ioExec.execute {
                val covers = loadedCovers ?: run {
                    val urls = tracks.mapNotNull { it.artworkUrl?.takeIf { u -> u.isNotBlank() } }.distinct().take(4)
                    val bmps = mutableListOf<Bitmap>()
                    for (u in urls) {
                        loadCoverBitmapBlocking(activity, null, u)?.let { bmps.add(it) }
                    }
                    loadedCovers = bmps
                    bmps
                }
                val topT = tracks.firstOrNull()
                val bmp = renderPlaylistSharePosterBitmap(
                    playlistName = playlistName,
                    creatorName = creatorName,
                    songCount = tracks.size,
                    topSongTitle = topT?.title ?: playlistName,
                    topSongArtist = topT?.artist ?: creatorName,
                    shareCode = shareCode,
                    shareUrl = shareUrl,
                    covers = covers,
                    themeIndex = pickTheme
                )
                latestPoster = bmp
                mainHandler.post {
                    prog.visibility = View.GONE
                    ivPreview.setImageBitmap(bmp)
                }
            }
        }

        fun styleThemes() {
            themeBtns.forEachIndexed { idx, tv ->
                val sel = idx == themeIdx
                tv.setTextColor(if (sel) Color.parseColor("#0B0C10") else Color.WHITE)
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(11).toFloat()
                    setColor(if (sel) Color.parseColor("#1ED760") else Color.parseColor("#1C1F2B"))
                    if (!sel) setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                }
            }
        }

        themeNames.forEachIndexed { idx, nm ->
            val tv = TextView(activity).apply {
                text = nm; textSize = 11.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(6), dp(8), dp(6), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < themeNames.lastIndex) marginEnd = dp(6)
                }
                setOnClickListener {
                    themeIdx = idx
                    styleThemes()
                    regenPoster()
                }
            }
            themeBtns.add(tv); themeRow.addView(tv)
        }
        styleThemes()
        card.addView(themeRow)

        // 4 Crisp Bottom Action Buttons (Share Card | Save | Copy Code | Copy Link)
        val actRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        fun makeActBtn(label: String, primary: Boolean, onTap: () -> Unit): TextView {
            return TextView(activity).apply {
                text = label; textSize = 11.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setTextColor(if (primary) Color.parseColor("#0B0C10") else Color.WHITE)
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (primary) Color.parseColor("#1ED760") else Color.parseColor("#1E222E"))
                    if (!primary) setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                }
                setPadding(dp(6), dp(11), dp(6), dp(11))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { onTap() }
            }
        }

        val btnShare = makeActBtn("Share Card", true) {
            val bmp = latestPoster ?: return@makeActBtn
            val shareTxt = "Listen to my NovaMusic playlist \"$playlistName\" (${tracks.size} songs)!\nCode: $shareCode\nOpen: $shareUrl"
            val uri = savePosterToGallery(activity, bmp, shareCode)
            try {
                if (uri != null) {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_TEXT, shareTxt)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    activity.startActivity(Intent.createChooser(share, "Share Playlist Card"))
                } else {
                    val fb = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareTxt)
                    }
                    activity.startActivity(Intent.createChooser(fb, "Share Playlist"))
                }
            } catch (_: Throwable) {
                Toast.makeText(activity, "Copied share link!", Toast.LENGTH_SHORT).show()
            }
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6) }

        val btnSave = makeActBtn("Save", false) {
            val bmp = latestPoster ?: return@makeActBtn
            val u = savePosterToGallery(activity, bmp, shareCode)
            Toast.makeText(activity, if (u != null) "Saved card to Pictures/NovaPulse!" else "Save failed", Toast.LENGTH_SHORT).show()
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6) }

        val btnCopyCode = makeActBtn("Code", false) {
            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Playlist Code", shareCode))
            Toast.makeText(activity, "Copied code: $shareCode", Toast.LENGTH_SHORT).show()
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6) }

        val btnCopyLink = makeActBtn("Link", false) {
            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Playlist Link", shareUrl))
            Toast.makeText(activity, "Playlist link copied!", Toast.LENGTH_SHORT).show()
        }

        actRow.addView(btnShare); actRow.addView(btnSave); actRow.addView(btnCopyCode); actRow.addView(btnCopyLink)
        card.addView(actRow)

        dlg.setContentView(card)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.72f)
        }
        dlg.show()

        card.translationY = dp(240).toFloat()
        card.alpha = 0f
        card.animate().translationY(0f).alpha(1f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
        regenPoster()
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
                "sparkle" -> {
                    val p = Path().apply {
                        moveTo(12f, 2.6f); lineTo(14.3f, 9.7f); lineTo(21.4f, 12f)
                        lineTo(14.3f, 14.3f); lineTo(12f, 21.4f); lineTo(9.7f, 14.3f)
                        lineTo(2.6f, 12f); lineTo(9.7f, 9.7f); close()
                    }
                    canvas.drawPath(p, fill)
                }
                "heart" -> {
                    val p = Path().apply {
                        moveTo(12f, 19.8f)
                        cubicTo(5.2f, 14.8f, 3.2f, 10.6f, 3.2f, 7.8f)
                        cubicTo(3.2f, 5.1f, 5.5f, 3.4f, 8.1f, 3.4f)
                        cubicTo(9.8f, 3.4f, 11.2f, 4.3f, 12f, 5.6f)
                        cubicTo(12.8f, 4.3f, 14.2f, 3.4f, 15.9f, 3.4f)
                        cubicTo(18.5f, 3.4f, 20.8f, 5.1f, 20.8f, 7.8f)
                        cubicTo(20.8f, 10.6f, 18.8f, 14.8f, 12f, 19.8f)
                        close()
                    }
                    canvas.drawPath(p, fill)
                }
                "crown" -> {
                    val p = Path().apply {
                        moveTo(4f, 17.5f); lineTo(5.4f, 8.2f); lineTo(9.5f, 12.0f)
                        lineTo(12f, 6.2f); lineTo(14.5f, 12.0f); lineTo(18.6f, 8.2f)
                        lineTo(20f, 17.5f); close()
                    }
                    canvas.drawPath(p, fill)
                }
                "moon" -> {
                    val p = Path().apply {
                        moveTo(16.8f, 15.6f)
                        cubicTo(12.2f, 16.0f, 8.4f, 12.2f, 8.8f, 7.4f)
                        cubicTo(9.0f, 5.7f, 9.7f, 4.2f, 10.8f, 3.2f)
                        cubicTo(6.2f, 3.9f, 3.2f, 8.2f, 4.2f, 13.0f)
                        cubicTo(5.1f, 17.4f, 9.2f, 20.5f, 13.8f, 20.2f)
                        cubicTo(16.8f, 20.0f, 19.2f, 18.4f, 20.4f, 16.0f)
                        cubicTo(19.2f, 15.8f, 18.0f, 15.5f, 16.8f, 15.6f)
                        close()
                    }
                    canvas.drawPath(p, fill)
                }
                "pulse" -> {
                    val p = Path().apply {
                        moveTo(2.5f, 12f); lineTo(6.8f, 12f); lineTo(9.6f, 5.2f)
                        lineTo(13.2f, 18.8f); lineTo(16.4f, 9.5f); lineTo(18.4f, 12f); lineTo(21.5f, 12f)
                    }
                    canvas.drawPath(p, stroke)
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

    // =================================================================================================
    // UNIFIED SONG SHARE STUDIO (IG/WA 9:16 + 1:1 + SCANNABLE QR) & 24H MUSIC STORIES ENGINE (0% LAG!)
    // =================================================================================================

    data class MusicStoryItem(
        val id: String,
        val uid: String,
        val friendCode: String,
        val authorName: String,
        val authorPhotoUrl: String,
        val authorPlanTier: String,
        val songId: String,
        val songTitle: String,
        val songArtist: String,
        val artworkUrl: String,
        val caption: String,
        val themeIdx: Int,
        val fontKey: String,
        val textColorHex: String,
        val stickerKind: String,
        val createdAt: Long,
        val expiresAt: Long
    )

    private data class StoryThemeSpec(
        val name: String,
        val bgHex: String,
        val gradTopHex: String,
        val gradBotHex: String,
        val orb1: Int,
        val orb2: Int,
        val accentHex: String
    )

    private val STORY_THEMES = listOf(
        StoryThemeSpec("Obsidian Gold", "#090A0F", "#1D1910", "#090A0F", Color.argb(128, 212, 175, 55), Color.argb(90, 56, 189, 248), "#D4AF37"),
        StoryThemeSpec("Emerald Neon", "#060C09", "#0E281B", "#070B09", Color.argb(132, 30, 215, 96), Color.argb(95, 56, 189, 248), "#1ED760"),
        StoryThemeSpec("Midnight Sky", "#060914", "#112244", "#070B16", Color.argb(130, 56, 189, 248), Color.argb(100, 129, 140, 248), "#BAE6FD"),
        StoryThemeSpec("Crimson Velvet", "#12070B", "#2B1019", "#0D070A", Color.argb(135, 244, 63, 94), Color.argb(95, 251, 146, 60), "#FDA4AF"),
        StoryThemeSpec("Aurora Violet", "#0A0714", "#211438", "#0A0814", Color.argb(132, 168, 85, 247), Color.argb(95, 236, 72, 153), "#DDD6FE"),
        StoryThemeSpec("Arctic Glass", "#0B0E14", "#1D2432", "#0D1017", Color.argb(86, 226, 232, 240), Color.argb(72, 148, 163, 184), "#E2E8F0")
    )

    private val STORY_TEXT_COLORS = listOf(
        "#FFFFFF" to "White",
        "#FEF08A" to "Gold",
        "#1ED760" to "Mint",
        "#BAE6FD" to "Sky",
        "#FDA4AF" to "Rose",
        "#DDD6FE" to "Lilac"
    )

    private val STORY_STICKERS = listOf(
        "" to "None",
        "sparkle" to "Sparkle",
        "heart" to "Heart",
        "crown" to "Crown",
        "headphones" to "Vibe",
        "pulse" to "Beat",
        "moon" to "Night"
    )

    private val customFontCache = ConcurrentHashMap<String, Typeface>()
    private val storiesByUidCache = ConcurrentHashMap<String, List<MusicStoryItem>>()
    private val storyChangeListeners = LinkedHashSet<() -> Unit>()

    fun addStoryChangeListener(listener: () -> Unit) {
        storyChangeListeners.add(listener)
    }

    fun removeStoryChangeListener(listener: () -> Unit) {
        storyChangeListeners.remove(listener)
    }

    private fun notifyStoriesChanged() {
        mainHandler.post {
            for (l in storyChangeListeners.toList()) {
                try { l.invoke() } catch (_: Throwable) {}
            }
        }
    }

    private fun seenStoriesPrefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("novapulse_seen_stories_v1", Context.MODE_PRIVATE)

    fun markStorySeen(ctx: Context, storyId: String) {
        if (storyId.isBlank()) return
        val sp = seenStoriesPrefs(ctx)
        val cur = (sp.getStringSet("seen_ids", emptySet()) ?: emptySet()).toMutableSet()
        if (cur.add(storyId)) {
            val trimmed = cur.toList().takeLast(160).toSet()
            sp.edit().putStringSet("seen_ids", trimmed).apply()
            notifyStoriesChanged()
        }
    }

    fun isStorySeen(ctx: Context, storyId: String): Boolean {
        return seenStoriesPrefs(ctx).getStringSet("seen_ids", emptySet())?.contains(storyId) == true
    }

    fun getActiveStoriesForUid(uid: String): List<MusicStoryItem> {
        val now = System.currentTimeMillis()
        return storiesByUidCache[uid].orEmpty().filter { it.expiresAt > now }.sortedBy { it.createdAt }
    }

    fun hasUnseenStories(ctx: Context, uid: String): Boolean {
        val active = getActiveStoriesForUid(uid)
        if (active.isEmpty()) return false
        return active.any { !isStorySeen(ctx, it.id) }
    }

    /**
     * Auto-scans app/src/main/assets/fonts/ for ANY .ttf / .otf files uploaded by the developer
     * + clean built-in fallbacks. Cached in memory -> 0% lag on every tap!
     */
    fun loadAvailableStoryFonts(ctx: Context): List<Pair<String, Typeface>> {
        val out = ArrayList<Pair<String, Typeface>>()
        try {
            val list = ctx.assets.list("fonts")?.sorted().orEmpty()
            for (fname in list) {
                val low = fname.lowercase(Locale.ENGLISH)
                if (!low.endsWith(".ttf") && !low.endsWith(".otf")) continue
                val key = "asset:$fname"
                val tf = customFontCache.getOrPut(key) {
                    try {
                        Typeface.createFromAsset(ctx.assets, "fonts/$fname")
                    } catch (_: Throwable) {
                        Typeface.DEFAULT_BOLD
                    }
                }
                val cleanName = fname.substringBeforeLast('.')
                    .replace('_', ' ')
                    .replace('-', ' ')
                    .trim()
                    .split(Regex("\\s+"))
                    .joinToString(" ") { w -> w.replaceFirstChar { it.uppercaseChar() } }
                    .take(16)
                    .ifBlank { "Custom" }
                out.add("$key|$cleanName" to tf)
            }
        } catch (_: Throwable) {}

        val builtins = listOf(
            "builtin:sans|Modern" to Typeface.create("sans-serif", Typeface.BOLD),
            "builtin:serif|Classic" to Typeface.create(Typeface.SERIF, Typeface.BOLD),
            "builtin:mono|Mono" to Typeface.create(Typeface.MONOSPACE, Typeface.BOLD),
            "builtin:condensed|Poster" to Typeface.create("sans-serif-condensed", Typeface.BOLD),
            "builtin:italic|Script" to Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        )
        for ((k, tf) in builtins) {
            customFontCache.putIfAbsent(k.substringBefore('|'), tf)
            out.add(k to tf)
        }
        return out
    }

    private fun resolveStoryTypeface(ctx: Context, fontKeyRaw: String): Typeface {
        val key = fontKeyRaw.substringBefore('|').trim()
        customFontCache[key]?.let { return it }
        if (key.startsWith("asset:")) {
            val fname = key.removePrefix("asset:")
            return try {
                val tf = Typeface.createFromAsset(ctx.assets, "fonts/$fname")
                customFontCache[key] = tf
                tf
            } catch (_: Throwable) {
                Typeface.create("sans-serif", Typeface.BOLD)
            }
        }
        return when (key) {
            "builtin:serif" -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
            "builtin:mono" -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            "builtin:condensed" -> Typeface.create("sans-serif-condensed", Typeface.BOLD)
            "builtin:italic" -> Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
            else -> Typeface.create("sans-serif", Typeface.BOLD)
        }
    }

    // ================= FIREBASE SHARED SONGS & 24H STORIES SYNC =================

    private fun getSharedSongsRootRef(): Any? = try {
        val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
        db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_shared_songs")
    } catch (_: Throwable) { null }

    private fun getStoriesRootRef(): Any? = try {
        val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
        db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_music_stories")
    } catch (_: Throwable) { null }

    private fun generateSongShareCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rnd = Random()
        return "SG" + (1..4).map { chars[rnd.nextInt(chars.length)] }.joinToString("")
    }

    fun buildSongQrUrl(code: String): String =
        "https://getnovapulse.vercel.app/?song=${code.uppercase(Locale.ENGLISH)}"

    fun buildSongRichShareUrl(code: String, track: NovaTrack, senderName: String): String {
        fun enc(s: String): String = try { URLEncoder.encode(s, "UTF-8") } catch (_: Throwable) { s }
        val sb = StringBuilder(buildSongQrUrl(code))
        if (track.title.isNotBlank()) sb.append("&t=").append(enc(track.title.take(64)))
        if (track.artist.isNotBlank()) sb.append("&a=").append(enc(track.artist.take(56)))
        val art = track.artworkUrl.orEmpty()
        if (art.startsWith("http")) sb.append("&img=").append(enc(art))
        if (senderName.isNotBlank()) sb.append("&by=").append(enc(senderName.take(28)))
        return sb.toString()
    }

    fun publishSharedSongToCloud(
        ctx: Context,
        track: NovaTrack,
        senderName: String,
        onDone: (String, String, String) -> Unit
    ) {
        val code = generateSongShareCode()
        val qrUrl = buildSongQrUrl(code)
        val richUrl = buildSongRichShareUrl(code, track, senderName)
        val payload = hashMapOf<String, Any>(
            "code" to code,
            "id" to track.id,
            "title" to track.title,
            "artist" to track.artist,
            "artworkUrl" to (track.artworkUrl ?: ""),
            "senderName" to senderName,
            "ts" to System.currentTimeMillis()
        )
        ioExec.execute {
            try {
                val ref = childRef(getSharedSongsRootRef(), code)
                ref?.javaClass?.getMethod("setValue", Any::class.java)?.invoke(ref, payload)
            } catch (_: Throwable) {}
            mainHandler.post { onDone(code, qrUrl, richUrl) }
        }
    }

    fun fetchSharedSongByCode(rawCode: String, onResult: (NovaTrack?) -> Unit) {
        val clean = rawCode.trim().replace(Regex("[^A-Za-z0-9_-]"), "").uppercase(Locale.ENGLISH)
        if (clean.isBlank()) {
            mainHandler.post { onResult(null) }
            return
        }
        ioExec.execute {
            try {
                val ref = childRef(getSharedSongsRootRef(), clean)
                if (ref == null) {
                    mainHandler.post { onResult(null) }
                    return@execute
                }
                val listenerCls = Class.forName("com.google.firebase.database.ValueEventListener")
                val proxy = Proxy.newProxyInstance(listenerCls.classLoader, arrayOf(listenerCls), InvocationHandler { _, method, args ->
                    if (method.name == "onDataChange" && args != null && args.isNotEmpty()) {
                        val map = try { args[0].javaClass.getMethod("getValue").invoke(args[0]) as? Map<*, *> } catch (_: Throwable) { null }
                        val trk = if (map != null) {
                            val title = map["title"]?.toString().orEmpty()
                            if (title.isBlank()) null else NovaTrack(
                                id = map["id"]?.toString().orEmpty().ifBlank { "shared_$clean" },
                                title = title,
                                artist = map["artist"]?.toString().orEmpty(),
                                streamUrl = "",
                                artworkUrl = map["artworkUrl"]?.toString()?.takeIf { it.isNotBlank() },
                                isLocal = false
                            )
                        } else null
                        mainHandler.post { onResult(trk) }
                    } else if (method.name == "onCancelled") {
                        mainHandler.post { onResult(null) }
                    }
                    null
                })
                ref.javaClass.getMethod("addListenerForSingleValueEvent", listenerCls).invoke(ref, proxy)
            } catch (_: Throwable) {
                mainHandler.post { onResult(null) }
            }
        }
    }

    fun postMusicStoryToCloud(
        ctx: Context,
        track: NovaTrack,
        caption: String,
        themeIdx: Int,
        fontKey: String,
        textColorHex: String,
        stickerKind: String,
        onDone: (Boolean, String, MusicStoryItem?) -> Unit
    ) {
        val (allowed, quotaMsg) = NovaPremiumSystem.canPostStoryToday(ctx)
        if (!allowed) {
            onDone(false, quotaMsg, null)
            return
        }
        val uid = NovaFriendZone.resolveMyUid(ctx)
        val code5 = NovaFriendZone.getMyFriendCode(ctx)
        val authorName = resolveUserName(ctx)
        val authorPhoto = try {
            val u = NovaCloudHub.getCurrentUser()
            val pObj = u?.javaClass?.methods?.firstOrNull { it.name == "getPhotoUrl" }?.invoke(u)
            pObj?.toString()?.takeIf { it.startsWith("http") }.orEmpty()
        } catch (_: Throwable) { "" }
        val planTier = NovaPremiumSystem.getMusicPlan(ctx)
        val now = System.currentTimeMillis()
        val expiresAt = now + 24L * 3_600_000L
        val storyId = "st_${now}_${Random().nextInt(900) + 100}"

        val item = MusicStoryItem(
            id = storyId,
            uid = uid,
            friendCode = code5,
            authorName = authorName,
            authorPhotoUrl = authorPhoto,
            authorPlanTier = planTier,
            songId = track.id,
            songTitle = track.title,
            songArtist = track.artist,
            artworkUrl = track.artworkUrl.orEmpty(),
            caption = caption.trim().take(120),
            themeIdx = themeIdx.coerceIn(0, STORY_THEMES.lastIndex),
            fontKey = fontKey.substringBefore('|'),
            textColorHex = textColorHex,
            stickerKind = stickerKind,
            createdAt = now,
            expiresAt = expiresAt
        )

        val payload = hashMapOf<String, Any>(
            "id" to item.id,
            "uid" to item.uid,
            "friendCode" to item.friendCode,
            "authorName" to item.authorName,
            "authorPhotoUrl" to item.authorPhotoUrl,
            "authorPlanTier" to item.authorPlanTier,
            "songId" to item.songId,
            "songTitle" to item.songTitle,
            "songArtist" to item.songArtist,
            "artworkUrl" to item.artworkUrl,
            "caption" to item.caption,
            "themeIdx" to item.themeIdx,
            "fontKey" to item.fontKey,
            "textColorHex" to item.textColorHex,
            "stickerKind" to item.stickerKind,
            "createdAt" to item.createdAt,
            "expiresAt" to item.expiresAt
        )

        // Optimistic local update + quota record
        NovaPremiumSystem.recordStoryPosted(ctx)
        val curList = getActiveStoriesForUid(uid).toMutableList()
        curList.add(item)
        storiesByUidCache[uid] = curList
        notifyStoriesChanged()

        ioExec.execute {
            try {
                val ref = childRef(childRef(getStoriesRootRef(), uid), storyId)
                ref?.javaClass?.getMethod("setValue", Any::class.java)?.invoke(ref, payload)
                mainHandler.post { onDone(true, "Story posted for 24H! ($quotaMsg)", item) }
            } catch (t: Throwable) {
                mainHandler.post { onDone(false, "Could not sync story: ${t.message}", item) }
            }
        }
    }

    fun deleteMusicStory(ctx: Context, storyId: String, onDone: (() -> Unit)? = null) {
        val uid = NovaFriendZone.resolveMyUid(ctx)
        val filtered = getActiveStoriesForUid(uid).filterNot { it.id == storyId }
        storiesByUidCache[uid] = filtered
        notifyStoriesChanged()
        ioExec.execute {
            try {
                val ref = childRef(childRef(getStoriesRootRef(), uid), storyId)
                ref?.javaClass?.getMethod("removeValue")?.invoke(ref)
            } catch (_: Throwable) {}
            mainHandler.post { onDone?.invoke() }
        }
    }

    fun refreshStoriesForUids(ctx: Context, uids: Collection<String>, onDone: (() -> Unit)? = null) {
        val uniqueUids = uids.filter { it.isNotBlank() }.distinct()
        if (uniqueUids.isEmpty()) {
            onDone?.invoke()
            return
        }
        val now = System.currentTimeMillis()
        ioExec.execute {
            val root = getStoriesRootRef()
            if (root == null) {
                mainHandler.post { onDone?.invoke() }
                return@execute
            }
            var remaining = uniqueUids.size
            val lock = Any()
            val listenerCls = try { Class.forName("com.google.firebase.database.ValueEventListener") } catch (_: Throwable) { null }
            if (listenerCls == null) {
                mainHandler.post { onDone?.invoke() }
                return@execute
            }
            for (uid in uniqueUids) {
                val uRef = childRef(root, uid)
                if (uRef == null) {
                    synchronized(lock) { remaining--; if (remaining <= 0) mainHandler.post { notifyStoriesChanged(); onDone?.invoke() } }
                    continue
                }
                val proxy = Proxy.newProxyInstance(listenerCls.classLoader, arrayOf(listenerCls), InvocationHandler { _, method, args ->
                    if (method.name == "onDataChange" && args != null && args.isNotEmpty()) {
                        val list = ArrayList<MusicStoryItem>()
                        try {
                            val children = args[0].javaClass.getMethod("getChildren").invoke(args[0]) as? Iterable<*>
                            children?.forEach { ch ->
                                val map = ch?.javaClass?.getMethod("getValue")?.invoke(ch) as? Map<*, *> ?: return@forEach
                                val sid = map["id"]?.toString().orEmpty()
                                val exp = (map["expiresAt"] as? Number)?.toLong() ?: 0L
                                if (sid.isBlank()) return@forEach
                                if (exp <= now) {
                                    // Clean up expired 24H story quietly
                                    try { childRef(uRef, sid)?.javaClass?.getMethod("removeValue")?.invoke(childRef(uRef, sid)) } catch (_: Throwable) {}
                                    return@forEach
                                }
                                list.add(
                                    MusicStoryItem(
                                        id = sid,
                                        uid = map["uid"]?.toString().orEmpty().ifBlank { uid },
                                        friendCode = map["friendCode"]?.toString().orEmpty(),
                                        authorName = map["authorName"]?.toString().orEmpty().ifBlank { "Friend" },
                                        authorPhotoUrl = map["authorPhotoUrl"]?.toString().orEmpty(),
                                        authorPlanTier = NovaPremiumSystem.normalizeTier(map["authorPlanTier"]?.toString()),
                                        songId = map["songId"]?.toString().orEmpty(),
                                        songTitle = map["songTitle"]?.toString().orEmpty(),
                                        songArtist = map["songArtist"]?.toString().orEmpty(),
                                        artworkUrl = map["artworkUrl"]?.toString().orEmpty(),
                                        caption = map["caption"]?.toString().orEmpty(),
                                        themeIdx = ((map["themeIdx"] as? Number)?.toInt() ?: 0).coerceIn(0, STORY_THEMES.lastIndex),
                                        fontKey = map["fontKey"]?.toString().orEmpty(),
                                        textColorHex = map["textColorHex"]?.toString().orEmpty().ifBlank { "#FFFFFF" },
                                        stickerKind = map["stickerKind"]?.toString().orEmpty(),
                                        createdAt = (map["createdAt"] as? Number)?.toLong() ?: 0L,
                                        expiresAt = exp
                                    )
                                )
                            }
                        } catch (_: Throwable) {}
                        storiesByUidCache[uid] = list.sortedBy { it.createdAt }
                        synchronized(lock) {
                            remaining--
                            if (remaining <= 0) {
                                notifyStoriesChanged()
                                mainHandler.post { onDone?.invoke() }
                            }
                        }
                    } else if (method.name == "onCancelled") {
                        synchronized(lock) {
                            remaining--
                            if (remaining <= 0) mainHandler.post { onDone?.invoke() }
                        }
                    }
                    null
                })
                try {
                    uRef.javaClass.getMethod("addListenerForSingleValueEvent", listenerCls).invoke(uRef, proxy)
                } catch (_: Throwable) {
                    synchronized(lock) {
                        remaining--
                        if (remaining <= 0) mainHandler.post { onDone?.invoke() }
                    }
                }
            }
        }
    }

    // ================= HD 1080x1920 (STORY) & 1080x1080 (SQUARE) SONG SHARE CARD RENDERER =================

    private fun renderCustomSongShareCardBitmap(
        ctx: Context,
        track: NovaTrack,
        coverArt: Bitmap?,
        caption: String,
        themeIndex: Int,
        fontKey: String,
        textColorHex: String,
        stickerKind: String,
        senderName: String,
        shareCode: String,
        qrUrl: String,
        isStoryAspect: Boolean
    ): Bitmap {
        val w = 1080
        val h = if (isStoryAspect) 1920 else 1080
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val th = STORY_THEMES[themeIndex.coerceIn(0, STORY_THEMES.lastIndex)]
        val accentCol = Color.parseColor(th.accentHex)
        val userTextCol = try { Color.parseColor(textColorHex) } catch (_: Throwable) { Color.WHITE }
        val customTf = resolveStoryTypeface(ctx, fontKey)

        // 1. Deep Ambient Gradient Backdrop + Dual Aurora Glow Orbs
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), Color.parseColor(th.gradTopHex), Color.parseColor(th.gradBotHex), Shader.TileMode.CLAMP)
        })
        val orbP = Paint(Paint.ANTI_ALIAS_FLAG)
        orbP.shader = RadialGradient(w * 0.22f, h * 0.18f, w * 0.62f, th.orb1, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(w * 0.22f, h * 0.18f, w * 0.62f, orbP)
        orbP.shader = RadialGradient(w * 0.82f, h * 0.78f, w * 0.58f, th.orb2, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(w * 0.82f, h * 0.78f, w * 0.58f, orbP)

        // Subtle dot matrix texture
        val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(15, 255, 255, 255) }
        var dy = 48f
        while (dy < h) {
            var dx = 48f
            while (dx < w) {
                c.drawCircle(dx, dy, 1.5f, dotP)
                dx += 48f
            }
            dy += 48f
        }

        fun drawGlass(rect: RectF, rad: Float, fillCol: Int, rimCol: Int) {
            c.drawRoundRect(rect, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillCol; style = Paint.Style.FILL })
            c.drawRoundRect(rect, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = rimCol; style = Paint.Style.STROKE; strokeWidth = 2.6f })
        }

        val cardMarginX = if (isStoryAspect) 78f else 62f
        val cardTop = if (isStoryAspect) 210f else 56f
        val cardBot = if (isStoryAspect) h - 220f else h - 56f
        val cardRect = RectF(cardMarginX, cardTop, w - cardMarginX, cardBot)
        drawGlass(cardRect, 52f, Color.argb(205, 17, 20, 29), Color.argb(115, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))

        // Top Brand Strip inside Card
        val padX = cardRect.left + 52f
        val topY = cardRect.top + 78f
        c.drawText("NOVAMUSIC", padX, topY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentCol; textSize = 30f; typeface = Typeface.create("sans-serif", Typeface.BOLD); letterSpacing = 0.10f
        })
        c.drawText("SHARED BY ${senderName.uppercase(Locale.ENGLISH).take(18)}", padX, topY + 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 203, 213, 225); textSize = 19f; letterSpacing = 0.08f
        })

        // Optional Vector Sticker Crest on Top-Right of Card
        if (stickerKind.isNotBlank()) {
            val stSize = 68
            val stL = (cardRect.right - 52f - stSize).toInt()
            val stT = (cardRect.top + 44f).toInt()
            val badgeRect = RectF(stL.toFloat(), stT.toFloat(), (stL + stSize).toFloat(), (stT + stSize).toFloat())
            drawGlass(badgeRect, 34f, Color.argb(46, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)), Color.argb(120, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
            val dr = RoomGlyph(stickerKind, accentCol)
            dr.setBounds(stL + 15, stT + 15, stL + stSize - 15, stT + stSize - 15)
            dr.draw(c)
        }

        // Centerpiece HD Album Cover
        val artSide = if (isStoryAspect) 560f else 360f
        val artL = (w - artSide) / 2f
        val artT = if (isStoryAspect) cardRect.top + 168f else cardRect.top + 136f
        val artRect = RectF(artL, artT, artL + artSide, artT + artSide)

        c.save()
        c.clipPath(Path().apply { addRoundRect(artRect, 40f, 40f, Path.Direction.CW) })
        if (coverArt != null && !coverArt.isRecycled) {
            val sq = minOf(coverArt.width, coverArt.height)
            val sx = (coverArt.width - sq) / 2
            val sy = (coverArt.height - sq) / 2
            c.drawBitmap(coverArt, Rect(sx, sy, sx + sq, sy + sq), artRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        } else {
            c.drawRect(artRect, Paint().apply {
                shader = LinearGradient(artL, artT, artL + artSide, artT + artSide, accentCol, Color.parseColor("#11141D"), Shader.TileMode.CLAMP)
            })
        }
        c.restore()
        c.drawRoundRect(artRect, 40f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(115, 255, 255, 255); style = Paint.Style.STROKE; strokeWidth = 3f
        })

        // Song Title & Artist in Selected Custom Font & Color!
        val titleY = artRect.bottom + if (isStoryAspect) 86f else 64f
        c.drawText(
            ellipsizeText(track.title, if (isStoryAspect) 24 else 26),
            w / 2f,
            titleY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = userTextCol
                textSize = if (isStoryAspect) 54f else 44f
                typeface = customTf
                textAlign = Paint.Align.CENTER
            }
        )
        c.drawText(
            ellipsizeText(track.artist, 34),
            w / 2f,
            titleY + if (isStoryAspect) 48f else 38f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 203, 213, 225)
                textSize = if (isStoryAspect) 29f else 24f
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
        )

        // Custom Caption Quote Pill (if user wrote one!)
        val cleanCap = caption.trim()
        if (cleanCap.isNotBlank()) {
            val capY = titleY + if (isStoryAspect) 128f else 90f
            val capBox = RectF(cardRect.left + 58f, capY - 46f, cardRect.right - 58f, capY + 26f)
            drawGlass(capBox, 26f, Color.argb(28, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)), Color.argb(80, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
            c.drawText(
                "\u201C${ellipsizeText(cleanCap, 38)}\u201D",
                w / 2f,
                capY - 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = userTextCol
                    textSize = if (isStoryAspect) 28f else 23f
                    typeface = customTf
                    textAlign = Paint.Align.CENTER
                }
            )
        }

        // Stylized Soundwave Bars (Story mode only for clean breathing room)
        if (isStoryAspect) {
            val waveY = cardRect.bottom - 290f
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol; style = Paint.Style.FILL }
            val bars = floatArrayOf(18f, 34f, 52f, 28f, 66f, 44f, 74f, 36f, 58f, 30f, 68f, 42f, 50f, 26f, 36f, 20f)
            val barW = 12f
            val gap = 16f
            val totalW = bars.size * barW + (bars.size - 1) * gap
            val startX = (w - totalW) / 2f
            bars.forEachIndexed { idx, bh ->
                val x = startX + idx * (barW + gap)
                barPaint.alpha = if (idx in 4..11) 245 else 155
                c.drawRoundRect(RectF(x, waveY - bh / 2f, x + barW, waveY + bh / 2f), 6f, 6f, barPaint)
            }
        }

        // Bottom Scannable QR Pass Dock (100% Real ISO/IEC 18004 QR -> getnovapulse.vercel.app/?song=CODE!)
        val qrDockH = if (isStoryAspect) 202f else 178f
        val qrDockRect = RectF(cardRect.left + 44f, cardRect.bottom - qrDockH - 36f, cardRect.right - 44f, cardRect.bottom - 36f)
        drawGlass(qrDockRect, 32f, Color.argb(30, 255, 255, 255), Color.argb(65, 255, 255, 255))

        val qrBoxSize = qrDockH - 34f
        val qrL = qrDockRect.right - qrBoxSize - 20f
        val qrT = qrDockRect.centerY() - qrBoxSize / 2f
        c.drawRoundRect(RectF(qrL, qrT, qrL + qrBoxSize, qrT + qrBoxSize), 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        drawRealQrCode(c, qrL + 11f, qrT + 11f, qrBoxSize - 22f, qrUrl)

        val qrTxtX = qrDockRect.left + 32f
        c.drawText("SCAN TO PLAY ON NOVAMUSIC", qrTxtX, qrDockRect.top + 54f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentCol; textSize = 20f; typeface = Typeface.create("sans-serif", Typeface.BOLD); letterSpacing = 0.08f
        })
        c.drawText(shareCode.toCharArray().joinToString(" "), qrTxtX, qrDockRect.top + 114f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 50f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        })
        c.drawText("getnovapulse.vercel.app/?song=$shareCode", qrTxtX, qrDockRect.bottom - 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(200, 203, 213, 225); textSize = 19.5f
        })

        // Story Mode Bottom Watermark
        if (isStoryAspect) {
            c.drawText("NOVAPULSE  •  SCAN QR OR OPEN LINK TO LISTEN AD-FREE", w / 2f, h - 104f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(180, 186, 200, 220); textSize = 21f; letterSpacing = 0.10f; textAlign = Paint.Align.CENTER
            })
        }

        return bmp
    }

    /**
     * Unified 0%-Lag Song Share & 24H Music Story Card Studio Dialog:
     * - Real-time GPU card editing (Themes, Custom Caption, Auto-loaded Custom Fonts from assets/fonts/, Text Color, Vector Sticker!)
     * - Supports IG/WA 9:16 Story Share (with Scannable QR), 1:1 Square Card Share, AND Posting to 24H Friend Zone Music Stories (Plan-limited max 5/day)!
     */
    @SuppressLint("SetTextI18n")
    fun openSongShareAndStoryStudio(
        activity: Activity,
        track: NovaTrack,
        initialMode: String = "SHARE",
        onStoryPosted: (() -> Unit)? = null
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val fonts = loadAvailableStoryFonts(activity)
        val senderName = resolveUserName(activity)

        var selectedMode = if (initialMode.equals("STORY", true)) "STORY" else "IG_STORY" // IG_STORY | SQUARE | STORY
        var themeIdx = 0
        var fontIdx = 0
        var textColorIdx = 0
        var stickerIdx = 1 // Sparkle default
        var customCaption = ""
        var cachedShareCode = ""
        var cachedQrUrl = ""
        var cachedRichUrl = ""

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val sheetH = (activity.resources.displayMetrics.heightPixels * 0.90f).toInt()

        val rootCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FA151822"), Color.parseColor("#FC090B10"))
            ).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#38FFFFFF"))
            }
            setPadding(dp(16), dp(10), dp(16), dp(16))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sheetH)
        }

        rootCard.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#55FFFFFF")) }
        })

        // Header
        val head = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val hCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        hCol.addView(TextView(activity).apply { text = "Song Card & Story Studio"; setTextColor(Color.WHITE); textSize = 18.5f; setTypeface(null, Typeface.BOLD) })
        val tvStudioSub = TextView(activity).apply {
            text = "${NovaPremiumSystem.getStoryQuotaLabel(activity)} • Scannable QR Ready"
            setTextColor(Color.parseColor("#9DA3B4")); textSize = 11f
        }
        hCol.addView(tvStudioSub)
        val btnClose = TextView(activity).apply {
            text = "✕"; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22FFFFFF")); setStroke(dp(1), Color.parseColor("#33FFFFFF")) }
            setOnClickListener { dlg.dismiss() }
        }
        head.addView(hCol); head.addView(btnClose)
        rootCard.addView(head)

        // Mode Switcher Bar: [ IG / WA Story ] | [ Square Card ] | [ 24H Story ]
        val modeBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#141722")); setStroke(dp(1), Color.parseColor("#22FFFFFF")) }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10); bottomMargin = dp(10) }
        }
        val modeSpecs = listOf("IG_STORY" to "IG / WA Story", "SQUARE" to "Square 1:1", "STORY" to "24H Story")
        val modeBtns = LinkedHashMap<String, TextView>()

        val scroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
        }
        val body = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(8)) }

        // ---- REAL-TIME 0%-LAG GPU PREVIEW CARD ----
        val previewCardBg = GradientDrawable().apply { cornerRadius = dp(22).toFloat() }
        val previewCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = previewCardBg
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }

        val prevTopRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val tvPrevBrand = TextView(activity).apply {
            text = "NOVAMUSIC  •  ${senderName.uppercase(Locale.ENGLISH).take(14)}"
            textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val ivPrevSticker = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
            setPadding(dp(5), dp(5), dp(5), dp(5))
        }
        prevTopRow.addView(tvPrevBrand); prevTopRow.addView(ivPrevSticker)
        previewCard.addView(prevTopRow)

        val ivPrevArt = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(122), dp(122)).apply { topMargin = dp(10); bottomMargin = dp(10) }
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(16).toFloat()) }
            }
            clipToOutline = true
        }
        try {
            val cachedArt = NovaMusicEngine.getCachedArtPath(activity, track)
            val src: Any = when {
                !cachedArt.isNullOrBlank() && File(cachedArt).exists() -> File(cachedArt)
                !track.artworkUrl.isNullOrBlank() -> track.artworkUrl
                else -> R.drawable.img_music_cover_default
            }
            Glide.with(activity).load(src).override(260, 260).centerCrop().dontAnimate().error(R.drawable.img_music_cover_default).into(ivPrevArt)
        } catch (_: Throwable) { ivPrevArt.setImageResource(R.drawable.img_music_cover_default) }
        previewCard.addView(ivPrevArt)

        val tvPrevTitle = TextView(activity).apply {
            text = track.title; textSize = 17.5f; gravity = Gravity.CENTER
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val tvPrevArtist = TextView(activity).apply {
            text = track.artist; setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.8f; gravity = Gravity.CENTER
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(2), 0, 0)
        }
        val tvPrevCaption = TextView(activity).apply {
            text = "Tap to add custom caption..."
            textSize = 12f; gravity = Gravity.CENTER; maxLines = 2; ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(12), dp(6), dp(12), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        val tvPrevQrBadge = TextView(activity).apply {
            text = "QR PASS  •  getnovapulse.vercel.app"
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 9.5f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(9) }
        }
        previewCard.addView(tvPrevTitle)
        previewCard.addView(tvPrevArtist)
        previewCard.addView(tvPrevCaption)
        previewCard.addView(tvPrevQrBadge)
        body.addView(previewCard)

        // Caption Input Box (live instant update!)
        val etCaption = EditText(activity).apply {
            hint = "Add custom text / vibe caption on card..."
            setHintTextColor(Color.parseColor("#7D8597")); setTextColor(Color.WHITE); textSize = 13f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#161A26")); setStroke(dp(1), Color.parseColor("#2AFFFFFF")) }
            setPadding(dp(13), dp(10), dp(13), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }
        body.addView(etCaption)

        fun addControlLabel(txt: String) {
            body.addView(TextView(activity).apply {
                text = txt; setTextColor(Color.parseColor("#9DA3B4")); textSize = 9.8f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
                setPadding(dp(2), dp(4), 0, dp(6))
            })
        }

        // Theme Row
        addControlLabel("CARD THEME")
        val themeRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val themeViews = mutableListOf<TextView>()
        body.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
            addView(themeRow)
        })

        // Font Row (auto-loaded from assets/fonts/ + built-ins!)
        addControlLabel("FONT STYLE (${fonts.size} AVAILABLE)")
        val fontRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val fontViews = mutableListOf<TextView>()
        body.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
            addView(fontRow)
        })

        // Sticker / Icon Row
        addControlLabel("STICKER ICON")
        val stickerRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val stickerViews = mutableListOf<LinearLayout>()
        body.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
            addView(stickerRow)
        })

        // Text Color Dots Row
        addControlLabel("TEXT COLOR")
        val colorRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val colorViews = mutableListOf<FrameLayout>()
        body.addView(colorRow)

        scroll.addView(body)

        // Bottom CTA Bar
        val btnPrimary = TextView(activity).apply {
            textSize = 13.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#0B0C10"))
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.45f).apply { marginEnd = dp(8) }
        }
        val btnSecondary = TextView(activity).apply {
            text = "Save HD"; textSize = 12.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply { cornerRadius = dp(15).toFloat(); setColor(Color.parseColor("#1E222E")); setStroke(dp(1), Color.parseColor("#2EFFFFFF")) }
            setPadding(dp(10), dp(12), dp(10), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f).apply { marginEnd = dp(8) }
        }
        val btnCopyLnk = TextView(activity).apply {
            text = "Link"; textSize = 12.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply { cornerRadius = dp(15).toFloat(); setColor(Color.parseColor("#1E222E")); setStroke(dp(1), Color.parseColor("#2EFFFFFF")) }
            setPadding(dp(10), dp(12), dp(10), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.65f)
        }
        val footerBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
            addView(btnPrimary); addView(btnSecondary); addView(btnCopyLnk)
        }

        fun syncPreviewAndPills() {
            val th = STORY_THEMES[themeIdx]
            val acc = Color.parseColor(th.accentHex)
            val txtCol = Color.parseColor(STORY_TEXT_COLORS[textColorIdx].first)
            val fontPair = fonts[fontIdx.coerceIn(0, fonts.lastIndex)]
            val stickerCode = STORY_STICKERS[stickerIdx].first

            previewCardBg.colors = intArrayOf(Color.parseColor(th.gradTopHex), Color.parseColor(th.gradBotHex))
            previewCardBg.orientation = GradientDrawable.Orientation.TL_BR
            previewCardBg.setStroke(dp(1), Color.argb(135, Color.red(acc), Color.green(acc), Color.blue(acc)))

            tvPrevBrand.setTextColor(acc)
            tvPrevTitle.setTextColor(txtCol)
            tvPrevTitle.typeface = fontPair.second

            if (customCaption.isNotBlank()) {
                tvPrevCaption.visibility = View.VISIBLE
                tvPrevCaption.text = "\u201C$customCaption\u201D"
                tvPrevCaption.setTextColor(txtCol)
                tvPrevCaption.typeface = fontPair.second
                tvPrevCaption.background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.argb(34, Color.red(acc), Color.green(acc), Color.blue(acc)))
                    setStroke(dp(1), Color.argb(75, Color.red(acc), Color.green(acc), Color.blue(acc)))
                }
            } else {
                tvPrevCaption.visibility = View.GONE
            }

            if (stickerCode.isNotBlank()) {
                ivPrevSticker.visibility = View.VISIBLE
                ivPrevSticker.setImageDrawable(RoomGlyph(stickerCode, acc))
                ivPrevSticker.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(40, Color.red(acc), Color.green(acc), Color.blue(acc)))
                    setStroke(dp(1), Color.argb(95, Color.red(acc), Color.green(acc), Color.blue(acc)))
                }
            } else {
                ivPrevSticker.visibility = View.GONE
            }

            tvPrevQrBadge.visibility = if (selectedMode == "STORY") View.GONE else View.VISIBLE
            tvPrevQrBadge.background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#24FFFFFF"))
            }

            for ((mk, tv) in modeBtns) {
                val sel = mk == selectedMode
                tv.setTextColor(if (sel) Color.parseColor("#0B0C10") else Color.parseColor("#CBD5E1"))
                tv.background = if (sel) GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(acc) } else null
            }

            themeViews.forEachIndexed { idx, tv ->
                val sel = idx == themeIdx
                val c = Color.parseColor(STORY_THEMES[idx].accentHex)
                tv.setTextColor(if (sel) Color.parseColor("#0B0C10") else Color.WHITE)
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(if (sel) c else Color.parseColor("#1A1E2B"))
                    if (!sel) setStroke(dp(1), Color.argb(90, Color.red(c), Color.green(c), Color.blue(c)))
                }
            }

            fontViews.forEachIndexed { idx, tv ->
                val sel = idx == fontIdx
                tv.setTextColor(if (sel) Color.parseColor("#0B0C10") else Color.WHITE)
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(if (sel) acc else Color.parseColor("#1A1E2B"))
                    if (!sel) setStroke(dp(1), Color.parseColor("#26FFFFFF"))
                }
            }

            stickerViews.forEachIndexed { idx, box ->
                val sel = idx == stickerIdx
                box.background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(if (sel) Color.argb(55, Color.red(acc), Color.green(acc), Color.blue(acc)) else Color.parseColor("#1A1E2B"))
                    setStroke(dp(1), if (sel) acc else Color.parseColor("#24FFFFFF"))
                }
            }

            colorViews.forEachIndexed { idx, dot ->
                val sel = idx == textColorIdx
                val cHex = Color.parseColor(STORY_TEXT_COLORS[idx].first)
                dot.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(cHex)
                    setStroke(dp(if (sel) 3 else 1), if (sel) acc else Color.parseColor("#44FFFFFF"))
                }
            }

            btnPrimary.background = GradientDrawable().apply { cornerRadius = dp(15).toFloat(); setColor(acc) }
            btnPrimary.text = when (selectedMode) {
                "STORY" -> "Post 24H Story"
                "SQUARE" -> "Share 1:1 Card + QR"
                else -> "Share IG / WA Story"
            }
            tvStudioSub.text = if (selectedMode == "STORY") {
                "${NovaPremiumSystem.getStoryQuotaLabel(activity)} • 24H Friend Zone Story"
            } else {
                "HD ${if (selectedMode == "SQUARE") "1080×1080" else "1080×1920"} PNG • Real Scannable QR"
            }
        }

        for ((mk, ml) in modeSpecs) {
            val tv = TextView(activity).apply {
                text = ml; textSize = 11.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(6), dp(8), dp(6), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { selectedMode = mk; syncPreviewAndPills() }
            }
            modeBtns[mk] = tv; modeBar.addView(tv)
        }
        rootCard.addView(modeBar)
        rootCard.addView(scroll)
        rootCard.addView(footerBar)

        STORY_THEMES.forEachIndexed { idx, spec ->
            val tv = TextView(activity).apply {
                text = spec.name; textSize = 11.2f; setTypeface(null, Typeface.BOLD)
                setPadding(dp(12), dp(7), dp(12), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(7) }
                setOnClickListener { themeIdx = idx; syncPreviewAndPills() }
            }
            themeViews.add(tv); themeRow.addView(tv)
        }

        fonts.forEachIndexed { idx, (keyAndName, tf) ->
            val dispName = keyAndName.substringAfter('|', "Font")
            val tv = TextView(activity).apply {
                text = dispName; textSize = 11.5f; typeface = tf
                setPadding(dp(12), dp(7), dp(12), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(7) }
                setOnClickListener { fontIdx = idx; syncPreviewAndPills() }
            }
            fontViews.add(tv); fontRow.addView(tv)
        }

        STORY_STICKERS.forEachIndexed { idx, (code, label) ->
            val box = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(7), dp(11), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(7) }
                if (code.isNotBlank()) {
                    addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(5) }
                        setImageDrawable(RoomGlyph(code, Color.WHITE))
                    })
                }
                addView(TextView(activity).apply { text = label; setTextColor(Color.WHITE); textSize = 11f; setTypeface(null, Typeface.BOLD) })
                setOnClickListener { stickerIdx = idx; syncPreviewAndPills() }
            }
            stickerViews.add(box); stickerRow.addView(box)
        }

        STORY_TEXT_COLORS.forEachIndexed { idx, _ ->
            val dot = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(10) }
                setOnClickListener { textColorIdx = idx; syncPreviewAndPills() }
            }
            colorViews.add(dot); colorRow.addView(dot)
        }

        etCaption.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                customCaption = s?.toString()?.trim().orEmpty()
                syncPreviewAndPills()
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })

        fun ensurePublishedSongCode(onReady: (String, String, String) -> Unit) {
            if (cachedShareCode.isNotBlank()) {
                onReady(cachedShareCode, cachedQrUrl, cachedRichUrl)
                return
            }
            publishSharedSongToCloud(activity, track, senderName) { code, qr, rich ->
                cachedShareCode = code; cachedQrUrl = qr; cachedRichUrl = rich
                onReady(code, qr, rich)
            }
        }

        fun renderAndRun(isStoryMode: Boolean, onBitmapReady: (Bitmap, String, String) -> Unit) {
            Toast.makeText(activity, "Rendering HD Card + QR...", Toast.LENGTH_SHORT).show()
            val tIdx = themeIdx
            val fKey = fonts[fontIdx.coerceIn(0, fonts.lastIndex)].first
            val tColHex = STORY_TEXT_COLORS[textColorIdx].first
            val stKind = STORY_STICKERS[stickerIdx].first
            val capNow = customCaption
            ensurePublishedSongCode { code, qrUrl, richUrl ->
                posterExec.execute {
                    val cachedPath = NovaMusicEngine.getCachedArtPath(activity, track)
                    val coverBmp = loadCoverBitmapBlocking(activity, cachedPath, track.artworkUrl.orEmpty())
                    val rendered = renderCustomSongShareCardBitmap(
                        ctx = activity,
                        track = track,
                        coverArt = coverBmp,
                        caption = capNow,
                        themeIndex = tIdx,
                        fontKey = fKey,
                        textColorHex = tColHex,
                        stickerKind = stKind,
                        senderName = senderName,
                        shareCode = code,
                        qrUrl = qrUrl,
                        isStoryAspect = isStoryMode
                    )
                    mainHandler.post {
                        if (!activity.isFinishing && !activity.isDestroyed) {
                            onBitmapReady(rendered, code, richUrl)
                        }
                    }
                }
            }
        }

        btnPrimary.setOnClickListener {
            if (selectedMode == "STORY") {
                val (allowed, msg) = NovaPremiumSystem.canPostStoryToday(activity)
                if (!allowed) {
                    NovaPremiumSystem.showUpgradePromptDialog(
                        activity = activity,
                        featureTitle = "Daily Music Story Limit",
                        reason = msg,
                        recommendedTier = NovaPremiumSystem.TIER_PRO
                    ) {
                        NovaPremiumSystem.openPremiumPlansDialog(activity)
                    }
                    return@setOnClickListener
                }
                val fKey = fonts[fontIdx.coerceIn(0, fonts.lastIndex)].first
                postMusicStoryToCloud(
                    ctx = activity,
                    track = track,
                    caption = customCaption,
                    themeIdx = themeIdx,
                    fontKey = fKey,
                    textColorHex = STORY_TEXT_COLORS[textColorIdx].first,
                    stickerKind = STORY_STICKERS[stickerIdx].first
                ) { ok, resMsg, _ ->
                    Toast.makeText(activity, resMsg, Toast.LENGTH_LONG).show()
                    if (ok) {
                        onStoryPosted?.invoke()
                        dlg.dismiss()
                    }
                }
            } else {
                renderAndRun(isStoryMode = (selectedMode == "IG_STORY")) { bmp, code, richUrl ->
                    val uri = savePosterToGallery(activity, bmp, "Song_$code")
                    val txt = "Listen to \"${track.title}\" by ${track.artist} on NovaMusic!\nOpen: $richUrl"
                    try {
                        if (uri != null) {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_TEXT, txt)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            activity.startActivity(Intent.createChooser(share, "Share Song Card to IG / WA"))
                        } else {
                            activity.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"; putExtra(Intent.EXTRA_TEXT, txt)
                            }, "Share Song"))
                        }
                    } catch (_: Throwable) {
                        Toast.makeText(activity, "Saved card! Share link copied.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        btnSecondary.setOnClickListener {
            renderAndRun(isStoryMode = (selectedMode != "SQUARE")) { bmp, code, _ ->
                val u = savePosterToGallery(activity, bmp, "Song_$code")
                Toast.makeText(activity, if (u != null) "HD Song Card saved to Pictures/NovaPulse!" else "Save failed", Toast.LENGTH_SHORT).show()
            }
        }

        btnCopyLnk.setOnClickListener {
            ensurePublishedSongCode { _, _, richUrl ->
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("NovaMusic Song Link", richUrl))
                Toast.makeText(activity, "Song share link copied!", Toast.LENGTH_SHORT).show()
            }
        }

        syncPreviewAndPills()
        dlg.setContentView(rootCard)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, sheetH)
            setDimAmount(0.75f)
        }
        dlg.show()
        rootCard.translationY = dp(260).toFloat()
        rootCard.alpha = 0f
        rootCard.animate().translationY(0f).alpha(1f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
    }

    // ================= FULL-SCREEN 144HZ MUSIC STORY VIEWER (TAP LEFT/RIGHT + AUTO-PLAY SONG!) =================

    @SuppressLint("SetTextI18n")
    fun openMusicStoryViewerDialog(
        activity: Activity,
        stories: List<MusicStoryItem>,
        onPlayFullSong: (NovaTrack) -> Unit,
        onStoryDeleted: (() -> Unit)? = null
    ) {
        if (stories.isEmpty()) return
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val myUid = NovaFriendZone.resolveMyUid(activity)

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        var curIdx = 0
        var storyAutoAdvance: Runnable? = null

        val root = FrameLayout(activity).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#090A0F"))
        }

        val bgView = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        root.addView(bgView)

        val mainCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setPadding(dp(16), dp(36), dp(16), dp(24))
        }

        // Segmented Progress Bars at Top
        val segRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3)).apply { bottomMargin = dp(12) }
        }
        val segFills = ArrayList<View>()
        for (i in stories.indices) {
            val seg = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(3), 1f).apply { if (i < stories.lastIndex) marginEnd = dp(4) }
                background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#44FFFFFF")) }
            }
            val fill = View(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.WHITE) }
                pivotX = 0f
                scaleX = 0f
            }
            seg.addView(fill); segFills.add(fill); segRow.addView(seg)
        }
        mainCol.addView(segRow)

        // Author Header Row
        val headRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val tvAuthorName = TextView(activity).apply {
            setTextColor(Color.WHITE); textSize = 15.5f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvTimeAgo = TextView(activity).apply {
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.2f
            setPadding(0, 0, dp(10), 0)
        }
        val btnCloseViewer = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#33000000")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                setImageDrawable(RoomGlyph("close", Color.WHITE))
            })
            setOnClickListener { dlg.dismiss() }
        }
        headRow.addView(tvAuthorName); headRow.addView(tvTimeAgo); headRow.addView(btnCloseViewer)
        mainCol.addView(headRow)

        // Center Custom Card Stage (Tap Left = Prev, Tap Right = Next!)
        val stageWrap = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(18); bottomMargin = dp(16) }
        }
        val storyCardBg = GradientDrawable().apply { cornerRadius = dp(26).toFloat() }
        val storyCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = storyCardBg
            setPadding(dp(22), dp(24), dp(22), dp(24))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        }
        val ivStickerTop = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { bottomMargin = dp(12) }
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        val ivArt = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(210), dp(210)).apply { bottomMargin = dp(18) }
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(22).toFloat()) }
            }
            clipToOutline = true
        }
        val tvSongTitle = TextView(activity).apply {
            textSize = 23f; gravity = Gravity.CENTER; maxLines = 2; ellipsize = TextUtils.TruncateAt.END
        }
        val tvSongArtist = TextView(activity).apply {
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 14f; gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0)
        }
        val tvStoryCap = TextView(activity).apply {
            textSize = 14.5f; gravity = Gravity.CENTER; setPadding(dp(14), dp(8), dp(14), dp(8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(14) }
        }
        storyCard.addView(ivStickerTop); storyCard.addView(ivArt); storyCard.addView(tvSongTitle); storyCard.addView(tvSongArtist); storyCard.addView(tvStoryCap)
        stageWrap.addView(storyCard)
        mainCol.addView(stageWrap)

        // Bottom Controls: [ Play Full Song ]  [ Share Card ]  [ Delete (if mine) ]
        val botRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val btnPlayFull = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(Color.parseColor("#1ED760")) }
            setPadding(dp(16), dp(12), dp(16), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f).apply { marginEnd = dp(8) }
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(7) }
                setImageDrawable(RoomGlyph("play", Color.BLACK))
            })
            addView(TextView(activity).apply { text = "Play Full Song"; setTextColor(Color.BLACK); textSize = 13f; setTypeface(null, Typeface.BOLD) })
        }
        val btnShareFromStory = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(8) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#24FFFFFF")); setStroke(dp(1), Color.parseColor("#44FFFFFF")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                setImageDrawable(RoomGlyph("share", Color.WHITE))
            })
        }
        val btnDeleteOwn = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#33EF4444")); setStroke(dp(1), Color.parseColor("#66F87171")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                setImageDrawable(RoomGlyph("trash", Color.parseColor("#FCA5A5")))
            })
            visibility = View.GONE
        }
        botRow.addView(btnPlayFull); botRow.addView(btnShareFromStory); botRow.addView(btnDeleteOwn)
        mainCol.addView(botRow)
        root.addView(mainCol)

        fun showStoryAt(index: Int) {
            storyAutoAdvance?.let { mainHandler.removeCallbacks(it) }
            if (index !in stories.indices) {
                dlg.dismiss()
                return
            }
            curIdx = index
            val st = stories[index]
            markStorySeen(activity, st.id)

            val th = STORY_THEMES[st.themeIdx.coerceIn(0, STORY_THEMES.lastIndex)]
            val acc = Color.parseColor(th.accentHex)
            val txtCol = try { Color.parseColor(st.textColorHex) } catch (_: Throwable) { Color.WHITE }
            val tf = resolveStoryTypeface(activity, st.fontKey)

            bgView.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor(th.gradTopHex), Color.parseColor(th.gradBotHex)))
            storyCardBg.colors = intArrayOf(Color.parseColor("#D811141D"), Color.parseColor("#EA0A0D14"))
            storyCardBg.setStroke(dp(1), Color.argb(145, Color.red(acc), Color.green(acc), Color.blue(acc)))

            tvAuthorName.text = st.authorName
            val ageMins = ((System.currentTimeMillis() - st.createdAt) / 60_000L).coerceAtLeast(1L)
            tvTimeAgo.text = if (ageMins < 60L) "${ageMins}m ago" else "${ageMins / 60L}h ago"

            if (st.stickerKind.isNotBlank()) {
                ivStickerTop.visibility = View.VISIBLE
                ivStickerTop.setImageDrawable(RoomGlyph(st.stickerKind, acc))
                ivStickerTop.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(42, Color.red(acc), Color.green(acc), Color.blue(acc)))
                    setStroke(dp(1), acc)
                }
            } else {
                ivStickerTop.visibility = View.GONE
            }

            try {
                Glide.with(activity).load(st.artworkUrl.ifBlank { R.drawable.img_music_cover_default })
                    .override(360, 360).centerCrop().dontAnimate().error(R.drawable.img_music_cover_default).into(ivArt)
            } catch (_: Throwable) { ivArt.setImageResource(R.drawable.img_music_cover_default) }

            tvSongTitle.text = st.songTitle
            tvSongTitle.setTextColor(txtCol)
            tvSongTitle.typeface = tf
            tvSongArtist.text = st.songArtist

            if (st.caption.isNotBlank()) {
                tvStoryCap.visibility = View.VISIBLE
                tvStoryCap.text = "\u201C${st.caption}\u201D"
                tvStoryCap.setTextColor(txtCol)
                tvStoryCap.typeface = tf
                tvStoryCap.background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.argb(38, Color.red(acc), Color.green(acc), Color.blue(acc)))
                    setStroke(dp(1), Color.argb(85, Color.red(acc), Color.green(acc), Color.blue(acc)))
                }
            } else {
                tvStoryCap.visibility = View.GONE
            }

            btnDeleteOwn.visibility = if (st.uid == myUid) View.VISIBLE else View.GONE

            val stTrack = NovaTrack(st.songId, st.songTitle, st.songArtist, "", st.artworkUrl.ifBlank { null }, isLocal = false)
            btnPlayFull.setOnClickListener {
                dlg.dismiss()
                onPlayFullSong(stTrack)
            }
            btnShareFromStory.setOnClickListener {
                dlg.dismiss()
                openSongShareAndStoryStudio(activity, stTrack, initialMode = "IG_STORY")
            }
            btnDeleteOwn.setOnClickListener {
                deleteMusicStory(activity, st.id) {
                    Toast.makeText(activity, "Story deleted", Toast.LENGTH_SHORT).show()
                    onStoryDeleted?.invoke()
                    dlg.dismiss()
                }
            }

            // Auto-play story song gently if not already playing!
            if (NovaMusicEngine.currentTrack?.id != st.songId && st.songTitle.isNotBlank()) {
                val q = "${st.songTitle} ${st.songArtist}".trim()
                NovaMusicEngine.searchOnlineJioSaavnPaged(activity, q, 1) { res ->
                    if (!dlg.isShowing || curIdx != index) return@searchOnlineJioSaavnPaged
                    val match = res.firstOrNull { it.id == st.songId } ?: res.firstOrNull()
                    if (match != null) NovaMusicEngine.playFromQueue(activity, listOf(match), 0)
                }
            }

            // Animate progress segments (12s per story)
            segFills.forEachIndexed { i, f ->
                f.animate().cancel()
                f.scaleX = if (i < index) 1f else 0f
            }
            segFills[index].animate()
                .scaleX(1f)
                .setDuration(12_000L)
                .setInterpolator(android.view.animation.LinearInterpolator())
                .start()

            val nextRun = Runnable {
                if (dlg.isShowing) showStoryAt(index + 1)
            }
            storyAutoAdvance = nextRun
            mainHandler.postDelayed(nextRun, 12_000L)
        }

        stageWrap.setOnTouchListener { v, ev ->
            if (ev.actionMasked == MotionEvent.ACTION_UP) {
                if (ev.x < v.width * 0.34f) {
                    showStoryAt((curIdx - 1).coerceAtLeast(0))
                } else {
                    showStoryAt(curIdx + 1)
                }
            }
            true
        }

        dlg.setOnDismissListener {
            storyAutoAdvance?.let { mainHandler.removeCallbacks(it) }
        }
        dlg.setContentView(root)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.BLACK))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        }
        dlg.show()
        showStoryAt(0)
    }
}
