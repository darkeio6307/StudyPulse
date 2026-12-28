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
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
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
import android.text.Editable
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
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.io.File
import java.io.FileOutputStream
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import org.json.JSONArray
import org.json.JSONObject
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
        val byName: String,
        val trackStreamUrl: String = "",
        val byUid: String = "",
        val syncSeq: Long = 0L,
        val memberEntries: Map<String, String> = emptyMap()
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
    @Volatile private var lastPushedTrackId = ""
    @Volatile private var lastPushedPlaying = false
    @Volatile private var lastPushedPosMs = -1L
    @Volatile private var lastPushedAtMs = 0L
    @Volatile private var lastAppliedRemoteKey = ""
    @Volatile private var lastAppliedRemoteTrackId = ""
    @Volatile private var lastAppliedResolvedTrackId = ""
    @Volatile private var lastKnownSyncSeq = 0L
    @Volatile private var hasSeenCloudRoomSnapshot = false
    @Volatile private var directoryAttached = false

    private var roomStatusListener: (() -> Unit)? = null
    private var uiRefreshCallback: (() -> Unit)? = null
    private var musicListenerAttached = false

    // Active direct Firebase RTDB listener handles for clean detach
    private var activeRoomRef: DatabaseReference? = null
    private var activeRoomListener: ValueEventListener? = null
    private var remoteSyncClearTask: Runnable? = null

    private val driftWatchdogTask: Runnable = object : Runnable {
        override fun run() {
            val ctx = appCtx
            val room = activeRoom
            if (ctx == null || room == null || currentRoomCode != room.code) return
            if (!applyingRemoteSync && room.trackId.isNotBlank() && !NovaMusicEngine.isLoading) {
                val cur = NovaMusicEngine.currentTrack
                val matchesRoomTrack = cur != null && (
                    cur.id == room.trackId ||
                        cur.id == lastAppliedResolvedTrackId ||
                        (room.trackTitle.isNotBlank() && cur.title.equals(room.trackTitle, ignoreCase = true))
                    )
                if (!matchesRoomTrack && room.byUid != resolveUserUid(ctx)) {
                    // Self-heal if local player drifted onto a different song!
                    lastAppliedRemoteKey = ""
                    lastAppliedRemoteTrackId = ""
                    maybeApplyRemoteTrackSync(ctx, null, room)
                } else if (matchesRoomTrack) {
                    val elapsed = (System.currentTimeMillis() - room.updatedAt).coerceIn(0L, 600_000L)
                    val expectedPos = (room.positionMs + if (room.isPlaying) elapsed else 0L).toInt().coerceAtLeast(0)
                    if (NovaMusicEngine.isPlaying != room.isPlaying) {
                        markApplyingRemoteSync(1400L)
                        lastPushedPlaying = room.isPlaying
                        NovaMusicEngine.togglePlayPause(ctx)
                    } else if (room.isPlaying) {
                        val myPos = NovaMusicEngine.getCurrentPositionMs()
                        val dur = NovaMusicEngine.getDurationMs()
                        if (dur > 5000 && expectedPos in 1000 until (dur - 1500) && kotlin.math.abs(expectedPos - myPos) > 2600) {
                            markApplyingRemoteSync(1200L)
                            lastPushedPosMs = expectedPos.toLong()
                            lastPushedAtMs = System.currentTimeMillis()
                            NovaMusicEngine.seekTo(expectedPos)
                        }
                    }
                }
            }
            mainHandler.postDelayed(this, 4500L)
        }
    }

    private fun startDriftWatchdog() {
        mainHandler.removeCallbacks(driftWatchdogTask)
        mainHandler.postDelayed(driftWatchdogTask, 4500L)
    }

    private fun stopDriftWatchdog() {
        mainHandler.removeCallbacks(driftWatchdogTask)
    }

    private fun markApplyingRemoteSync(holdMs: Long) {
        applyingRemoteSync = true
        remoteSyncClearTask?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable { applyingRemoteSync = false }
        remoteSyncClearTask = r
        mainHandler.postDelayed(r, holdMs)
    }

    const val AI_DJ_HOST_UID = "__nova_ai_dj__"
    const val AI_DJ_HOST_NAME = "NovaAI"

    private val aiDjLock = Any()
    private val aiDjQueue = ArrayList<NovaTrack>()
    @Volatile private var aiDjVibeSeed: String = "bollywood romantic hits"
    @Volatile private var aiDjAdvancing: Boolean = false

    fun isAiDjRoomActive(): Boolean {
        val room = activeRoom ?: return false
        return room.hostUid == AI_DJ_HOST_UID
    }

    fun shouldSuppressLocalAutoNext(ctx: Context): Boolean {
        val room = activeRoom ?: return false
        if (room.hostUid == AI_DJ_HOST_UID) return false
        val myUid = resolveUserUid(ctx)
        // Guests in a Live Room wait for Host/Room sync instead of jumping to a random local queue song!
        return room.hostUid.isNotBlank() && room.hostUid != myUid
    }

    /**
     * Creates a REAL Firebase-synced Live Music Room hosted by "NovaAI" (AI DJ Mode):
     * - Automatically queues songs, starts the first track immediately, and advances tracks seamlessly!
     */
    fun createAiDjRoom(
        ctx: Context,
        customName: String? = null,
        initialSongs: List<NovaTrack> = emptyList(),
        vibeSeed: String = "",
        onDone: ((LiveRoom) -> Unit)? = null
    ) {
        ensureMusicSyncAttached(ctx)
        val app = ctx.applicationContext
        activeRoom?.let { existing ->
            val myUidNow = resolveUserUid(app)
            if (existing.hostUid == myUidNow) closeActiveRoom(app) else leaveActiveRoom(app)
        }
        val code = generateRoomCode()
        val roomName = customName?.trim()?.takeIf { it.isNotBlank() }?.take(28) ?: "NovaAI DJ Lounge"
        val myUid = resolveUserUid(app)
        val myName = resolveUserName(app)
        val now = System.currentTimeMillis()
        val cleanInitial = initialSongs.filter { !it.isLocal && it.streamUrl.startsWith("http") }
        val firstTrack = cleanInitial.firstOrNull()
        synchronized(aiDjLock) {
            aiDjQueue.clear()
            if (cleanInitial.size > 1) aiDjQueue.addAll(cleanInitial.drop(1))
            if (vibeSeed.isNotBlank()) aiDjVibeSeed = vibeSeed.trim()
        }

        val membersMap = linkedMapOf(
            AI_DJ_HOST_UID to AI_DJ_HOST_NAME,
            myUid to myName
        )
        val room = LiveRoom(
            code = code,
            name = roomName,
            hostUid = AI_DJ_HOST_UID,
            hostName = AI_DJ_HOST_NAME,
            locked = false,
            memberCount = membersMap.size,
            members = membersMap.values.toList(),
            trackId = firstTrack?.id.orEmpty(),
            trackTitle = firstTrack?.title.orEmpty(),
            trackArtist = firstTrack?.artist.orEmpty(),
            trackArtworkUrl = firstTrack?.artworkUrl.orEmpty(),
            isPlaying = firstTrack != null,
            positionMs = 0L,
            updatedAt = now,
            byName = AI_DJ_HOST_NAME,
            trackStreamUrl = firstTrack?.streamUrl.orEmpty(),
            byUid = AI_DJ_HOST_UID,
            syncSeq = now,
            memberEntries = membersMap
        )

        activeRoom = room
        currentRoomCode = code
        hasSeenCloudRoomSnapshot = false
        lastPushedTrackId = room.trackId
        lastPushedPlaying = room.isPlaying
        lastPushedPosMs = 0L
        lastPushedAtMs = now
        lastKnownSyncSeq = now
        lastAppliedRemoteKey = ""
        lastAppliedRemoteTrackId = room.trackId
        lastAppliedResolvedTrackId = room.trackId
        notifyStatusAndUi()

        val payload = HashMap<String, Any>().apply {
            put("code", code)
            put("name", roomName)
            put("hostUid", AI_DJ_HOST_UID)
            put("hostName", AI_DJ_HOST_NAME)
            put("locked", false)
            put("active", true)
            put("isAiDjRoom", true)
            put("memberCount", membersMap.size)
            put("members", HashMap(membersMap))
            put("trackId", room.trackId)
            put("trackTitle", room.trackTitle)
            put("trackArtist", room.trackArtist)
            put("trackArtworkUrl", room.trackArtworkUrl)
            put("trackStreamUrl", room.trackStreamUrl)
            put("isPlaying", room.isPlaying)
            put("positionMs", 0L)
            put("updatedAt", now)
            put("byName", AI_DJ_HOST_NAME)
            put("byUid", AI_DJ_HOST_UID)
            put("syncSeq", now)
        }

        val ref = getRoomsRootRef()?.child(code)
        if (ref != null) {
            try { ref.keepSynced(true) } catch (_: Throwable) {}
            ref.setValue(payload)
                .addOnSuccessListener {
                    if (currentRoomCode == code) {
                        attachActiveRoomListener(app, code)
                        try { NovaFriendZone.schedulePresencePush() } catch (_: Throwable) {}
                    }
                    onDone?.invoke(room)
                }
                .addOnFailureListener {
                    if (currentRoomCode == code) attachActiveRoomListener(app, code)
                    onDone?.invoke(room)
                }
        } else {
            onDone?.invoke(room)
        }

        // Auto-start DJ playback immediately on creator's device & sync to room!
        if (firstTrack != null) {
            mainHandler.post {
                markApplyingRemoteSync(1200L)
                NovaMusicEngine.playTrackAtPosition(app, firstTrack, 0)
            }
        } else {
            advanceAiDjRoomTrack(app)
        }
    }

    /**
     * Advances the active NovaAI DJ Room to the next queued song (or fetches fresh hits automatically)
     * and pushes the synced track to Firebase so every member in the room transitions together!
     */
    fun advanceAiDjRoomTrack(
        ctx: Context,
        requestedTrack: NovaTrack? = null,
        onPicked: ((NovaTrack?) -> Unit)? = null
    ) {
        val room = activeRoom ?: run { onPicked?.invoke(null); return }
        if (room.hostUid != AI_DJ_HOST_UID) { onPicked?.invoke(null); return }
        if (aiDjAdvancing && requestedTrack == null) return
        val app = ctx.applicationContext
        val roomCode = room.code

        fun dispatchDjTrack(nextTrack: NovaTrack) {
            val now = System.currentTimeMillis()
            val nextSeq = maxOf(lastKnownSyncSeq + 1L, now)
            lastKnownSyncSeq = nextSeq
            lastPushedTrackId = nextTrack.id
            lastPushedPlaying = true
            lastPushedPosMs = 0L
            lastPushedAtMs = now
            lastAppliedRemoteTrackId = nextTrack.id
            lastAppliedResolvedTrackId = nextTrack.id
            activeRoom = activeRoom?.copy(
                trackId = nextTrack.id,
                trackTitle = nextTrack.title,
                trackArtist = nextTrack.artist,
                trackArtworkUrl = nextTrack.artworkUrl ?: "",
                trackStreamUrl = nextTrack.streamUrl,
                isPlaying = true,
                positionMs = 0L,
                updatedAt = now,
                byName = AI_DJ_HOST_NAME,
                byUid = AI_DJ_HOST_UID,
                syncSeq = nextSeq
            )
            val patch = hashMapOf<String, Any>(
                "trackId" to nextTrack.id,
                "trackTitle" to nextTrack.title,
                "trackArtist" to nextTrack.artist,
                "trackArtworkUrl" to (nextTrack.artworkUrl ?: ""),
                "trackStreamUrl" to nextTrack.streamUrl,
                "isPlaying" to true,
                "positionMs" to 0L,
                "updatedAt" to now,
                "byName" to AI_DJ_HOST_NAME,
                "byUid" to AI_DJ_HOST_UID,
                "syncSeq" to nextSeq
            )
            getRoomsRootRef()?.child(roomCode)?.updateChildren(patch)
            mainHandler.post {
                markApplyingRemoteSync(1350L)
                NovaMusicEngine.playTrackAtPosition(app, nextTrack, 0)
                notifyStatusAndUi()
                onPicked?.invoke(nextTrack)
            }
        }

        if (requestedTrack != null && !requestedTrack.isLocal && requestedTrack.streamUrl.startsWith("http")) {
            dispatchDjTrack(requestedTrack)
            return
        }

        val queuedNext: NovaTrack? = synchronized(aiDjLock) {
            var picked: NovaTrack? = null
            while (aiDjQueue.isNotEmpty() && picked == null) {
                val cand = aiDjQueue.removeAt(0)
                if (cand.id != room.trackId && cand.streamUrl.startsWith("http")) picked = cand
            }
            picked
        }
        if (queuedNext != null) {
            dispatchDjTrack(queuedNext)
            return
        }

        aiDjAdvancing = true
        ioExec.execute {
            try {
                val seed = aiDjVibeSeed.ifBlank { "bollywood trending hits" }
                val fresh = NovaMusicEngine.searchCatalogTracksListSync(app, seed, 10)
                    .filter { !it.isLocal && it.streamUrl.startsWith("http") && it.id != room.trackId && NovaMusicEngine.isAutoplayCleanTrack(app, it) }
                val pick = fresh.firstOrNull()
                if (pick != null) {
                    synchronized(aiDjLock) {
                        if (fresh.size > 1) aiDjQueue.addAll(fresh.drop(1))
                    }
                    dispatchDjTrack(pick)
                } else {
                    mainHandler.post { onPicked?.invoke(null) }
                }
            } catch (_: Throwable) {
                mainHandler.post { onPicked?.invoke(null) }
            } finally {
                aiDjAdvancing = false
            }
        }
    }

    private val musicSyncListener: (NovaTrack?, Boolean) -> Unit = { track, playing ->
        val ctx = appCtx
        val room = activeRoom
        if (ctx != null && room != null) {
            // Release remote sync lock early once the synced track has actually started playing cleanly!
            if (applyingRemoteSync && playing && !NovaMusicEngine.isLoading && track != null &&
                (track.id == room.trackId || track.id == lastAppliedResolvedTrackId)
            ) {
                lastPushedTrackId = track.id
                lastPushedPlaying = true
                lastPushedPosMs = NovaMusicEngine.getCurrentPositionMs().toLong().coerceAtLeast(0L)
                lastPushedAtMs = System.currentTimeMillis()
                markApplyingRemoteSync(650L)
            } else if (!applyingRemoteSync) {
                val myUid = resolveUserUid(ctx)
                val canControl = !room.locked || room.hostUid == myUid || room.hostUid == AI_DJ_HOST_UID
                if (canControl && track != null && !track.isLocal) {
                    val isLoadingNow = NovaMusicEngine.isLoading
                    val isSameAsRoomTrack = track.id == lastPushedTrackId ||
                        track.id == room.trackId ||
                        track.id == lastAppliedResolvedTrackId
                    val trackChanged = !isSameAsRoomTrack
                    // CRITICAL: When user taps a new song, MediaPlayer fires (playing=false, isLoading=true) before preparing!
                    // NEVER push a fake "paused" state while a new song is still buffering — push playing=true intent instead!
                    val effectivePlaying = if (trackChanged && isLoadingNow && !playing) true else playing
                    val posMs = if (trackChanged && isLoadingNow) 0L else NovaMusicEngine.getCurrentPositionMs().toLong().coerceAtLeast(0L)
                    val now = System.currentTimeMillis()
                    val stateChanged = effectivePlaying != lastPushedPlaying
                    val expectedLocalPos = lastPushedPosMs + if (lastPushedPlaying) (now - lastPushedAtMs) else 0L
                    val seekedSignificantly = !trackChanged && !isLoadingNow && lastPushedPosMs >= 0L &&
                        kotlin.math.abs(posMs - expectedLocalPos) > 2800L

                    val shouldPush = trackChanged || (!isLoadingNow && (stateChanged || seekedSignificantly))
                    if (shouldPush) {
                        lastPushedTrackId = track.id
                        lastPushedPlaying = effectivePlaying
                        lastPushedPosMs = posMs
                        lastPushedAtMs = now
                        pushRoomPlaybackState(ctx, room.code, track, effectivePlaying, posMs)
                    }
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
        return try {
            NovaFriendZone.resolveMyUid(ctx)
        } catch (_: Throwable) {
            val u = try { NovaCloudHub.getCurrentUser() } catch (_: Throwable) { null }
            val email = u?.email?.trim()?.lowercase(Locale.ENGLISH)
            if (!email.isNullOrBlank()) return safeKey(email)
            val sp = ctx.applicationContext.getSharedPreferences("novapulse_room_id_v1", Context.MODE_PRIVATE)
            val cached = sp.getString("anon_uid", null)
            if (!cached.isNullOrBlank()) return cached
            val gen = "u_${System.currentTimeMillis().toString(36)}"
            sp.edit().putString("anon_uid", gen).apply()
            gen
        }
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
        "https://getnovapulse.vercel.app/?r=${code.uppercase(Locale.ENGLISH)}"

    // ================= DIRECT FIREBASE RTDB SDK ENGINE (ZERO REFLECTION, 100% REAL-TIME) =================

    private fun getRoomsRootRef(): DatabaseReference? {
        return try {
            FirebaseDatabase.getInstance().getReference("novapulse_live_rooms")
        } catch (_: Throwable) {
            null
        }
    }

    private fun parseRoomSnapshot(snap: DataSnapshot): LiveRoom? {
        return try {
            if (!snap.exists()) return null
            val map = snap.value as? Map<*, *> ?: return null
            val code = map["code"]?.toString()?.trim()?.uppercase(Locale.ENGLISH)
                ?.takeIf { it.length >= 4 }
                ?: snap.key?.trim()?.uppercase(Locale.ENGLISH).orEmpty()
            if (code.length < 4) return null
            val activeFlag = map["active"] as? Boolean ?: true
            if (!activeFlag) return null

            val updatedAt = (map["updatedAt"] as? Number)?.toLong() ?: 0L
            if (updatedAt > 0L && (System.currentTimeMillis() - updatedAt) > 6L * 3_600_000L) return null

            val membersMap = map["members"] as? Map<*, *>
            val parsedEntries = LinkedHashMap<String, String>()
            membersMap?.entries?.forEach { (k, v) ->
                val mk = k?.toString()?.trim().orEmpty()
                val mv = v?.toString()?.trim().orEmpty()
                if (mk.isNotBlank() && mv.isNotBlank()) parsedEntries[mk] = mv
            }
            val memberNames = parsedEntries.values.toList()
            // Count actual unique UIDs in members map (NEVER collapse users with same display name!)
            val memberCount = when {
                parsedEntries.isNotEmpty() -> parsedEntries.size
                else -> ((map["memberCount"] as? Number)?.toInt() ?: 1).coerceAtLeast(1)
            }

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
                byName = map["byName"]?.toString().orEmpty(),
                trackStreamUrl = map["trackStreamUrl"]?.toString().orEmpty(),
                byUid = map["byUid"]?.toString().orEmpty(),
                syncSeq = (map["syncSeq"] as? Number)?.toLong() ?: updatedAt,
                memberEntries = parsedEntries
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun attachDirectoryListeners() {
        // Zero-waste Firebase policy: connects ONLY to the active room code when creating/joining a room.
    }

    private fun detachActiveRoomListener() {
        stopDriftWatchdog()
        val ref = activeRoomRef
        val lst = activeRoomListener
        activeRoomRef = null
        activeRoomListener = null
        hasSeenCloudRoomSnapshot = false
        if (ref != null && lst != null) {
            try { ref.removeEventListener(lst) } catch (_: Throwable) {}
            try { ref.keepSynced(false) } catch (_: Throwable) {}
        }
    }

    private fun attachMemberOnDisconnect(ref: DatabaseReference, uid: String, isSoloHost: Boolean) {
        try {
            if (isSoloHost) {
                ref.child("members").child(uid).onDisconnect().removeValue()
            } else {
                ref.child("members").child(uid).onDisconnect().removeValue()
            }
        } catch (_: Throwable) {}
    }

    private fun attachActiveRoomListener(ctx: Context, code: String) {
        detachActiveRoomListener()
        val app = ctx.applicationContext
        val ref = getRoomsRootRef()?.child(code) ?: return
        try { ref.keepSynced(true) } catch (_: Throwable) {}
        val myUid = resolveUserUid(app)
        attachMemberOnDisconnect(ref, myUid, activeRoom?.hostUid == myUid)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (currentRoomCode != code) return
                val parsed = parseRoomSnapshot(snapshot)
                if (parsed == null) {
                    // Only close room if we ALREADY saw it live on server (never drop due to initial empty cache!)
                    if (hasSeenCloudRoomSnapshot && currentRoomCode == code) {
                        activeRoom = null
                        currentRoomCode = null
                        detachActiveRoomListener()
                        notifyStatusAndUi()
                    }
                } else {
                    hasSeenCloudRoomSnapshot = true
                    val prev = activeRoom
                    activeRoom = parsed
                    if (parsed.syncSeq > lastKnownSyncSeq) lastKnownSyncSeq = parsed.syncSeq
                    maybeApplyRemoteTrackSync(app, prev, parsed)
                    notifyStatusAndUi()
                }
            }

            override fun onCancelled(error: DatabaseError) {}
        }
        activeRoomRef = ref
        activeRoomListener = listener
        ref.addValueEventListener(listener)
        startDriftWatchdog()
    }

    private fun cleanTitleForFallbackLookup(rawTitle: String): String {
        return rawTitle
            .replace(Regex("""\s*\(From\s+["“']?.*?["”']?\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\[[^\]]*\]"""), "")
            .trim()
            .ifBlank { rawTitle.trim() }
    }

    private fun maybeApplyRemoteTrackSync(ctx: Context, prev: LiveRoom?, next: LiveRoom) {
        if (next.trackTitle.isBlank() && next.trackId.isBlank()) return
        val myUid = resolveUserUid(ctx)
        // Strict UID check (NEVER use byName — two users can share the same display name!)
        if (next.byUid.isNotBlank() && next.byUid == myUid) return
        if (next.byUid.isBlank()) {
            val myName = resolveUserName(ctx)
            if (next.byName.equals(myName, ignoreCase = true) && !myName.equals("Listener", true)) return
        }

        val curTrack = NovaMusicEngine.currentTrack
        val sameAsCur = curTrack != null && (
            curTrack.id == next.trackId ||
                curTrack.id == lastAppliedResolvedTrackId ||
                (next.trackTitle.isNotBlank() && curTrack.title.equals(next.trackTitle, ignoreCase = true))
            )
        val syncKey = "${next.trackId}|${next.isPlaying}|${next.syncSeq}"
        if (syncKey == lastAppliedRemoteKey && sameAsCur) return

        val needsTrackStart = next.trackId.isNotBlank() &&
            (!sameAsCur || lastAppliedRemoteTrackId != next.trackId)

        val elapsed = (System.currentTimeMillis() - next.updatedAt).coerceIn(0L, 600_000L)
        val targetPos = (next.positionMs + if (next.isPlaying) elapsed else 0L).toInt().coerceAtLeast(0)

        if (needsTrackStart) {
            lastAppliedRemoteKey = syncKey
            lastAppliedRemoteTrackId = next.trackId
            lastPushedTrackId = next.trackId
            lastPushedPlaying = next.isPlaying
            lastPushedPosMs = targetPos.toLong()
            lastPushedAtMs = System.currentTimeMillis()
            markApplyingRemoteSync(5200L)

            fun startSyncedTrack(resolved: NovaTrack) {
                lastAppliedResolvedTrackId = resolved.id
                lastPushedTrackId = resolved.id
                NovaMusicEngine.playTrackAtPosition(ctx, resolved, if (targetPos > 1500) targetPos else 0)
                if (!next.isPlaying) {
                    mainHandler.postDelayed({
                        val rmNow = activeRoom
                        if (rmNow != null && (rmNow.trackId == next.trackId || rmNow.trackId == resolved.id) && !rmNow.isPlaying && NovaMusicEngine.isPlaying) {
                            markApplyingRemoteSync(1400L)
                            NovaMusicEngine.togglePlayPause(ctx)
                        }
                    }, 1250L)
                }
            }

            // FAST PATH (0ms): Play direct synced streamUrl immediately!
            if (next.trackStreamUrl.startsWith("http")) {
                val directTrack = NovaTrack(
                    id = next.trackId,
                    title = next.trackTitle.ifBlank { "Synced Track" },
                    artist = next.trackArtist,
                    streamUrl = next.trackStreamUrl,
                    artworkUrl = next.trackArtworkUrl.ifBlank { null },
                    isLocal = false
                )
                startSyncedTrack(directTrack)
                return
            }

            // FALLBACK PATH: Multi-query clean JioSaavn resolution (handles multi-artist & "(From ...)" titles cleanly!)
            ioExec.execute {
                val cleanTitle = cleanTitleForFallbackLookup(next.trackTitle)
                val primaryArtist = next.trackArtist.split(",", "&").firstOrNull()?.trim().orEmpty()
                val queries = LinkedHashSet<String>().apply {
                    if (primaryArtist.isNotBlank()) add("$cleanTitle $primaryArtist".trim())
                    add(cleanTitle)
                    add("${next.trackTitle} ${next.trackArtist}".trim())
                }
                var bestMatch: NovaTrack? = null
                for (q in queries) {
                    if (q.isBlank()) continue
                    val hits = NovaMusicEngine.searchCatalogTracksListSync(ctx, q, 6)
                    bestMatch = hits.firstOrNull { it.id == next.trackId }
                        ?: hits.firstOrNull { it.title.equals(next.trackTitle, true) || it.title.equals(cleanTitle, true) }
                        ?: hits.firstOrNull()
                    if (bestMatch != null && bestMatch.streamUrl.startsWith("http")) break
                }
                val finalMatch = bestMatch
                mainHandler.post {
                    if (finalMatch != null && currentRoomCode == next.code && activeRoom?.trackId == next.trackId) {
                        startSyncedTrack(finalMatch)
                    } else {
                        lastAppliedRemoteTrackId = ""
                    }
                }
            }
            return
        }

        // SAME TRACK: Tight Beat-Sync Play / Pause & Seek drift (> 2.5s)!
        if (sameAsCur) {
            lastAppliedRemoteKey = syncKey
            val myPlaying = NovaMusicEngine.isPlaying
            val myLoading = NovaMusicEngine.isLoading
            if (!myLoading && myPlaying != next.isPlaying) {
                markApplyingRemoteSync(1400L)
                lastPushedPlaying = next.isPlaying
                mainHandler.post {
                    if (NovaMusicEngine.isPlaying != next.isPlaying) {
                        NovaMusicEngine.togglePlayPause(ctx)
                    }
                }
            }
            if (!myLoading && next.isPlaying) {
                val myPos = NovaMusicEngine.getCurrentPositionMs()
                val drift = kotlin.math.abs(targetPos - myPos)
                if (drift > 2500 && targetPos > 1000) {
                    markApplyingRemoteSync(1200L)
                    lastPushedPosMs = targetPos.toLong()
                    lastPushedAtMs = System.currentTimeMillis()
                    mainHandler.post { NovaMusicEngine.seekTo(targetPos) }
                }
            }
        }
    }

    // ================= ROOM LIFECYCLE (ONE TIME ONLY ONE ROOM + INSTANT CREATE, RENAME, LOCK, LEAVE, CLOSE, JOIN) =================

    fun createInstantRoom(ctx: Context, customName: String? = null, onDone: ((LiveRoom) -> Unit)? = null) {
        ensureMusicSyncAttached(ctx)
        val app = ctx.applicationContext
        // STRICT ONE-ROOM POLICY: Automatically leave/close any existing active room before creating a new one!
        activeRoom?.let { existing ->
            val myUidNow = resolveUserUid(app)
            if (existing.hostUid == myUidNow) closeActiveRoom(app) else leaveActiveRoom(app)
        }
        val code = generateRoomCode()
        val roomName = customName?.trim()?.takeIf { it.isNotBlank() } ?: pickRandomRoomName()
        val uid = resolveUserUid(app)
        val userName = resolveUserName(app)
        val cur = NovaMusicEngine.currentTrack
        val now = System.currentTimeMillis()
        val isOnlineCur = cur != null && !cur.isLocal
        val playing = isOnlineCur && (NovaMusicEngine.isPlaying || NovaMusicEngine.isLoading)
        val posMs = if (isOnlineCur) NovaMusicEngine.getCurrentPositionMs().toLong().coerceAtLeast(0L) else 0L

        val room = LiveRoom(
            code = code,
            name = roomName,
            hostUid = uid,
            hostName = userName,
            locked = false,
            memberCount = 1,
            members = listOf(userName),
            trackId = if (isOnlineCur) cur!!.id else "",
            trackTitle = if (isOnlineCur) cur!!.title else "",
            trackArtist = if (isOnlineCur) cur!!.artist else "",
            trackArtworkUrl = if (isOnlineCur) (cur!!.artworkUrl ?: "") else "",
            isPlaying = playing,
            positionMs = posMs,
            updatedAt = now,
            byName = userName,
            trackStreamUrl = if (isOnlineCur) cur!!.streamUrl else "",
            byUid = uid,
            syncSeq = now,
            memberEntries = linkedMapOf(uid to userName)
        )

        activeRoom = room
        currentRoomCode = code
        hasSeenCloudRoomSnapshot = false
        lastPushedTrackId = room.trackId
        lastPushedPlaying = room.isPlaying
        lastPushedPosMs = room.positionMs
        lastPushedAtMs = now
        lastKnownSyncSeq = now
        lastAppliedRemoteKey = ""
        lastAppliedRemoteTrackId = room.trackId
        lastAppliedResolvedTrackId = room.trackId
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
            put("trackStreamUrl", room.trackStreamUrl)
            put("isPlaying", room.isPlaying)
            put("positionMs", room.positionMs)
            put("updatedAt", now)
            put("byName", userName)
            put("byUid", uid)
            put("syncSeq", now)
        }

        val ref = getRoomsRootRef()?.child(code) ?: return
        try { ref.keepSynced(true) } catch (_: Throwable) {}
        ref.setValue(payload)
            .addOnSuccessListener {
                if (currentRoomCode == code) {
                    attachActiveRoomListener(app, code)
                    try { NovaFriendZone.schedulePresencePush() } catch (_: Throwable) {}
                }
            }
            .addOnFailureListener {
                if (currentRoomCode == code) {
                    attachActiveRoomListener(app, code)
                }
            }
    }

    fun renameActiveRoom(ctx: Context, newName: String) {
        val clean = newName.trim().take(28)
        val room = activeRoom ?: return
        if (clean.isBlank()) return
        val now = System.currentTimeMillis()
        activeRoom = room.copy(name = clean, updatedAt = now)
        notifyStatusAndUi()
        val patch = hashMapOf<String, Any>("name" to clean, "updatedAt" to now)
        getRoomsRootRef()?.child(room.code)?.updateChildren(patch)
    }

    fun toggleLockActiveRoom(ctx: Context) {
        val room = activeRoom ?: return
        val nextLocked = !room.locked
        val now = System.currentTimeMillis()
        activeRoom = room.copy(locked = nextLocked, updatedAt = now)
        notifyStatusAndUi()
        val patch = hashMapOf<String, Any>("locked" to nextLocked, "updatedAt" to now)
        getRoomsRootRef()?.child(room.code)?.updateChildren(patch)
    }

    fun leaveActiveRoom(ctx: Context) {
        val room = activeRoom ?: return
        val uid = resolveUserUid(ctx)
        val code = room.code
        activeRoom = null
        currentRoomCode = null
        lastPushedTrackId = ""
        lastAppliedRemoteKey = ""
        lastAppliedRemoteTrackId = ""
        detachActiveRoomListener()
        notifyStatusAndUi()
        try { NovaFriendZone.schedulePresencePush() } catch (_: Throwable) {}

        val ref = getRoomsRootRef()?.child(code) ?: return
        if (room.hostUid == AI_DJ_HOST_UID) { synchronized(aiDjLock) { aiDjQueue.clear() } }
        if ((room.hostUid == uid && room.memberCount <= 1) || (room.hostUid == AI_DJ_HOST_UID && room.memberCount <= 2)) {
            ref.removeValue()
        } else {
            val patch = hashMapOf<String, Any?>(
                "members/$uid" to null,
                "memberCount" to (room.memberCount - 1).coerceAtLeast(1),
                "updatedAt" to System.currentTimeMillis()
            )
            ref.updateChildren(patch)
        }
    }

    fun closeActiveRoom(ctx: Context) {
        val room = activeRoom ?: return
        val code = room.code
        activeRoom = null
        currentRoomCode = null
        lastPushedTrackId = ""
        lastAppliedRemoteKey = ""
        lastAppliedRemoteTrackId = ""
        synchronized(aiDjLock) { aiDjQueue.clear() }
        detachActiveRoomListener()
        notifyStatusAndUi()
        try { NovaFriendZone.schedulePresencePush() } catch (_: Throwable) {}
        getRoomsRootRef()?.child(code)?.removeValue()
    }

    /**
     * Deletes/closes the active Live Room (or finds & deletes any active room hosted by the user / NovaAI)
     * when requested via Nova AI chat!
     */
    fun deleteOrCloseRoomForAi(ctx: Context, onDone: (Boolean, String) -> Unit) {
        val app = ctx.applicationContext
        val myUid = resolveUserUid(app)
        val isAdmin = try { NovaCloudHub.isCurrentUserAdmin() } catch (_: Throwable) { false }
        val room = activeRoom
        if (room != null) {
            val rName = room.name.ifBlank { "Live Room ${room.code}" }
            val rCode = room.code
            val canDelete = room.hostUid == myUid || room.hostUid == AI_DJ_HOST_UID || isAdmin
            if (canDelete) {
                closeActiveRoom(app)
                onDone(true, "Done! Live Room **$rName** (`$rCode`) delete kar diya gaya hai.")
            } else {
                leaveActiveRoom(app)
                onDone(true, "Done! Tum **$rName** room se bahar aa gaye ho.")
            }
            return
        }
        val ref = getRoomsRootRef()
        if (ref == null) {
            onDone(false, "Abhi koi active Live Room nahi chal raha hai.")
            return
        }
        ref.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                var deletedName = ""
                var deletedCode = ""
                for (ch in snapshot.children) {
                    val parsed = parseRoomSnapshot(ch) ?: continue
                    val hostedByMe = parsed.hostUid == myUid
                    val myAiRoom = parsed.hostUid == AI_DJ_HOST_UID && parsed.members.isNotEmpty() &&
                        ch.child("members").hasChild(myUid)
                    if (hostedByMe || myAiRoom) {
                        deletedName = parsed.name.ifBlank { "Live Room ${parsed.code}" }
                        deletedCode = parsed.code
                        try { ref.child(parsed.code).removeValue() } catch (_: Throwable) {}
                        synchronized(aiDjLock) { aiDjQueue.clear() }
                        break
                    }
                }
                if (deletedCode.isNotBlank()) {
                    try { NovaFriendZone.schedulePresencePush() } catch (_: Throwable) {}
                    notifyStatusAndUi()
                    onDone(true, "Done! Live Room **$deletedName** (`$deletedCode`) permanently delete kar diya gaya hai.")
                } else {
                    onDone(false, "Abhi koi active Live Room nahi mila jo delete kiya ja sake.")
                }
            }
            override fun onCancelled(error: DatabaseError) {
                onDone(false, "Room check nahi ho paya — internet check karke dobara bolo.")
            }
        })
    }

    private fun pushRoomPlaybackState(ctx: Context, code: String, track: NovaTrack, playing: Boolean, posMs: Long) {
        val byName = resolveUserName(ctx)
        val byUid = resolveUserUid(ctx)
        val now = System.currentTimeMillis()
        val nextSeq = maxOf(lastKnownSyncSeq + 1L, now)
        lastKnownSyncSeq = nextSeq
        activeRoom = activeRoom?.copy(
            trackId = track.id,
            trackTitle = track.title,
            trackArtist = track.artist,
            trackArtworkUrl = track.artworkUrl ?: "",
            trackStreamUrl = track.streamUrl,
            isPlaying = playing,
            positionMs = posMs,
            updatedAt = now,
            byName = byName,
            byUid = byUid,
            syncSeq = nextSeq
        )
        notifyStatusAndUi()
        val patch = hashMapOf<String, Any>(
            "trackId" to track.id,
            "trackTitle" to track.title,
            "trackArtist" to track.artist,
            "trackArtworkUrl" to (track.artworkUrl ?: ""),
            "trackStreamUrl" to track.streamUrl,
            "isPlaying" to playing,
            "positionMs" to posMs,
            "updatedAt" to now,
            "byName" to byName,
            "byUid" to byUid,
            "syncSeq" to nextSeq
        )
        getRoomsRootRef()?.child(code)?.updateChildren(patch)
    }

    private fun extractCodeFromInput(raw: String): String {
        val trimmed = raw.trim()
        try {
            val u = Uri.parse(trimmed)
            val q = u.getQueryParameter("r") ?: u.getQueryParameter("room") ?: u.getQueryParameter("code")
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
        val app = ctx.applicationContext
        val code = extractCodeFromInput(rawInput)
        if (code.length < 4) {
            mainHandler.post { onDone(false, "Invalid room code") }
            return
        }
        // STRICT ONE-ROOM POLICY: If already in this exact room, just re-sync; if in another room, leave/close it first!
        val curExisting = activeRoom
        if (curExisting != null) {
            if (curExisting.code.equals(code, ignoreCase = true)) {
                lastAppliedRemoteKey = ""
                lastAppliedRemoteTrackId = ""
                maybeApplyRemoteTrackSync(app, null, curExisting)
                mainHandler.post { onDone(true, "Already in \"${curExisting.name}\" • Synced!") }
                return
            } else {
                val myUidPrev = resolveUserUid(app)
                if (curExisting.hostUid == myUidPrev && curExisting.memberCount <= 1) closeActiveRoom(app)
                else leaveActiveRoom(app)
            }
        }
        val uid = resolveUserUid(app)
        val userName = resolveUserName(app)

        val ref = getRoomsRootRef()?.child(code)
        if (ref == null) {
            mainHandler.post { onDone(false, "Cloud sync unavailable") }
            return
        }
        try { ref.keepSynced(true) } catch (_: Throwable) {}

        ref.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val parsed = parseRoomSnapshot(snapshot)
                if (parsed == null) {
                    mainHandler.post { onDone(false, "Room \"$code\" not found or closed") }
                    return
                }
                val rawMembers = (snapshot.child("members").value as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()
                rawMembers[uid] = userName
                val updatedEntries = LinkedHashMap<String, String>()
                rawMembers.entries.forEach { (k, v) ->
                    val mk = k?.toString()?.trim().orEmpty()
                    val mv = v?.toString()?.trim().orEmpty()
                    if (mk.isNotBlank() && mv.isNotBlank()) updatedEntries[mk] = mv
                }
                val updatedMemberNames = updatedEntries.values.toList()
                val updatedCount = updatedEntries.size.coerceAtLeast(1)
                val now = System.currentTimeMillis()

                val joinPatch = hashMapOf<String, Any>(
                    "members/$uid" to userName,
                    "memberCount" to updatedCount,
                    "updatedAt" to now
                )
                ref.updateChildren(joinPatch)
                    .addOnSuccessListener {
                        val joined = parsed.copy(
                            members = updatedMemberNames,
                            memberCount = updatedCount,
                            memberEntries = updatedEntries
                        )
                        activeRoom = joined
                        currentRoomCode = code
                        hasSeenCloudRoomSnapshot = true
                        lastAppliedRemoteKey = ""
                        lastAppliedRemoteTrackId = ""
                        lastAppliedResolvedTrackId = ""
                        lastPushedTrackId = joined.trackId
                        lastPushedPlaying = joined.isPlaying
                        lastKnownSyncSeq = maxOf(lastKnownSyncSeq, joined.syncSeq)
                        attachActiveRoomListener(app, code)
                        maybeApplyRemoteTrackSync(app, null, joined)
                        notifyStatusAndUi()
                        try { NovaFriendZone.schedulePresencePush() } catch (_: Throwable) {}
                        mainHandler.post { onDone(true, "Joined \"${joined.name}\"!") }
                    }
                    .addOnFailureListener { err ->
                        mainHandler.post { onDone(false, "Join failed: ${err.message ?: "Network error"}") }
                    }
            }

            override fun onCancelled(error: DatabaseError) {
                mainHandler.post { onDone(false, "Room error: ${error.message}") }
            }
        })
    }

    fun shutdown() {
        detachActiveRoomListener()
        directoryAttached = false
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
                append(curRoom?.members?.joinToString(",")).append('|')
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
                    text = "getnovapulse.vercel.app/?r=${curRoom.code}"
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
                    openRoomInviteFriendsSheet(activity, curRoom) {
                        openPosterShareStudio?.invoke(curRoom)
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

                // Live Room Members Panel (Shows EVERY member clearly with Host Crown + Live Dot!)
                val membersBox = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(18).toFloat()
                        setColor(Color.parseColor("#12FFFFFF"))
                        setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                    }
                    setPadding(dp(12), dp(10), dp(12), dp(11))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dp(12)
                    }
                }
                val memHead = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(8)
                    }
                }
                memHead.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(7) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1ED760")) }
                })
                memHead.addView(TextView(activity).apply {
                    text = "MEMBERS IN ROOM (${curRoom.memberCount})"
                    setTextColor(Color.parseColor("#CBD5E1"))
                    textSize = 9.8f
                    setTypeface(null, Typeface.BOLD)
                    letterSpacing = 0.12f
                })
                membersBox.addView(memHead)

                val memList = if (curRoom.memberEntries.isNotEmpty()) {
                    curRoom.memberEntries.entries.map { it.key to it.value }
                } else {
                    curRoom.members.mapIndexed { idx, nm -> "m_$idx" to nm }
                }
                val chipsScroll = HorizontalScrollView(activity).apply {
                    isHorizontalScrollBarEnabled = false
                    overScrollMode = View.OVER_SCROLL_NEVER
                }
                val chipsRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                for ((mUid, mName) in memList) {
                    val isMemHost = mUid == curRoom.hostUid || (curRoom.memberEntries.isEmpty() && mName == curRoom.hostName)
                    val isMemMe = mUid == myUid
                    val chip = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(14).toFloat()
                            setColor(if (isMemHost) Color.parseColor("#24D4AF37") else Color.parseColor("#1CFFFFFF"))
                            setStroke(dp(1), if (isMemHost) Color.parseColor("#66D4AF37") else Color.parseColor("#2EFFFFFF"))
                        }
                        setPadding(dp(9), dp(5), dp(10), dp(5))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            marginEnd = dp(7)
                        }
                    }
                    if (isMemHost) {
                        chip.addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginEnd = dp(5) }
                            setImageDrawable(glyph("crown", Color.parseColor("#FDE047")))
                        })
                    } else {
                        chip.addView(View(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).apply { marginEnd = dp(6) }
                            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1ED760")) }
                        })
                    }
                    chip.addView(TextView(activity).apply {
                        text = buildString {
                            append(mName)
                            if (isMemMe) append(" (You)")
                        }
                        setTextColor(if (isMemHost) Color.parseColor("#FEF08A") else Color.WHITE)
                        textSize = 11.4f
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                    })
                    if (isMemHost) {
                        chip.addView(TextView(activity).apply {
                            text = "HOST"
                            setTextColor(Color.parseColor("#0B0D12"))
                            textSize = 7.8f
                            setTypeface(null, Typeface.BOLD)
                            background = GradientDrawable().apply { cornerRadius = dp(5).toFloat(); setColor(Color.parseColor("#FDE047")) }
                            setPadding(dp(4), dp(1), dp(4), dp(1))
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                marginStart = dp(5)
                            }
                        })
                    }
                    chipsRow.addView(chip)
                }
                chipsScroll.addView(chipsRow)
                membersBox.addView(chipsScroll)
                activeCard.addView(membersBox)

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
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener { onTap() }
                }
                val circle = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply {
                        gravity = Gravity.CENTER_HORIZONTAL
                    }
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
                    text = label
                    setTextColor(if (primary) Color.WHITE else Color.parseColor("#CBD5E1"))
                    textSize = 10.8f
                    setTypeface(null, if (primary) Typeface.BOLD else Typeface.NORMAL)
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                    maxLines = 1
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(6) }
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
        c.drawText("getnovapulse.vercel.app/?r=${room.code}", 148f, 1158f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 214, 220, 236); textSize = 21f })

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
                    // Stylish curved forward share arrow
                    val p = Path().apply {
                        moveTo(14.0f, 5.2f)
                        lineTo(20.5f, 11.2f)
                        lineTo(14.0f, 17.2f)
                        lineTo(14.0f, 13.5f)
                        cubicTo(9.2f, 13.5f, 6.2f, 15.2f, 4.2f, 19.0f)
                        cubicTo(4.6f, 13.4f, 7.6f, 9.0f, 14.0f, 8.8f)
                        close()
                    }
                    canvas.drawPath(p, fill)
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
                "star" -> {
                    val p = Path().apply {
                        moveTo(12f, 2.8f); lineTo(14.9f, 8.8f); lineTo(21.4f, 9.7f)
                        lineTo(16.7f, 14.2f); lineTo(17.8f, 20.8f); lineTo(12f, 17.7f)
                        lineTo(6.2f, 20.8f); lineTo(7.3f, 14.2f); lineTo(2.6f, 9.7f)
                        lineTo(9.1f, 8.8f); close()
                    }
                    canvas.drawPath(p, fill)
                }
                "grid" -> {
                    canvas.drawRoundRect(RectF(4f, 4f, 10.6f, 10.6f), 1.8f, 1.8f, stroke)
                    canvas.drawRoundRect(RectF(13.4f, 4f, 20f, 10.6f), 1.8f, 1.8f, stroke)
                    canvas.drawRoundRect(RectF(4f, 13.4f, 10.6f, 20f), 1.8f, 1.8f, stroke)
                    canvas.drawRoundRect(RectF(13.4f, 13.4f, 20f, 20f), 1.8f, 1.8f, stroke)
                }
                "text_aa" -> {
                    canvas.drawLine(5.5f, 6.2f, 18.5f, 6.2f, stroke)
                    canvas.drawLine(12f, 6.2f, 12f, 18.8f, stroke)
                    canvas.drawLine(9.2f, 18.8f, 14.8f, 18.8f, stroke)
                }
                "move" -> {
                    canvas.drawLine(12f, 4.2f, 12f, 19.8f, stroke)
                    canvas.drawLine(4.2f, 12f, 19.8f, 12f, stroke)
                    canvas.drawPath(Path().apply { moveTo(9.4f, 6.8f); lineTo(12f, 4.2f); lineTo(14.6f, 6.8f) }, stroke)
                    canvas.drawPath(Path().apply { moveTo(9.4f, 17.2f); lineTo(12f, 19.8f); lineTo(14.6f, 17.2f) }, stroke)
                    canvas.drawPath(Path().apply { moveTo(6.8f, 9.4f); lineTo(4.2f, 12f); lineTo(6.8f, 14.6f) }, stroke)
                    canvas.drawPath(Path().apply { moveTo(17.2f, 9.4f); lineTo(19.8f, 12f); lineTo(17.2f, 14.6f) }, stroke)
                }
                "reset" -> {
                    canvas.drawArc(RectF(4.8f, 4.8f, 19.2f, 19.2f), 40f, 285f, false, stroke)
                    canvas.drawPath(Path().apply { moveTo(15.6f, 4.4f); lineTo(18.8f, 7.6f); lineTo(14.6f, 8.8f) }, stroke)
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
                "whatsapp" -> {
                    // Crisp authentic WhatsApp speech bubble + phone handset
                    val waStroke = Paint(stroke).apply { strokeWidth = 1.95f }
                    canvas.drawArc(RectF(3.6f, 3.6f, 20.4f, 20.4f), -130f, 282f, false, waStroke)
                    canvas.drawPath(Path().apply {
                        moveTo(4.7f, 16.4f); lineTo(3.5f, 20.5f); lineTo(7.8f, 19.3f)
                    }, waStroke)
                    val phone = Path().apply {
                        moveTo(9.2f, 7.8f)
                        cubicTo(8.5f, 7.8f, 7.9f, 8.6f, 7.9f, 9.5f)
                        cubicTo(7.9f, 12.7f, 11.3f, 16.1f, 14.5f, 16.1f)
                        cubicTo(15.4f, 16.1f, 16.2f, 15.5f, 16.2f, 14.8f)
                        lineTo(16.2f, 13.8f)
                        lineTo(14.1f, 12.8f)
                        lineTo(13.2f, 13.7f)
                        cubicTo(12.0f, 13.2f, 10.8f, 12.0f, 10.3f, 10.8f)
                        lineTo(11.2f, 9.9f)
                        lineTo(10.2f, 7.8f)
                        close()
                    }
                    canvas.drawPath(phone, fill)
                }
                "telegram" -> {
                    // Crisp Telegram paper plane
                    val tgPlane = Path().apply {
                        moveTo(20.6f, 4.8f)
                        lineTo(3.4f, 11.4f)
                        lineTo(9.2f, 13.6f)
                        lineTo(17.2f, 8.2f)
                        lineTo(11.1f, 14.4f)
                        lineTo(16.6f, 18.8f)
                        close()
                    }
                    canvas.drawPath(tgPlane, fill)
                    canvas.drawPath(Path().apply {
                        moveTo(9.4f, 14.0f); lineTo(10.4f, 18.8f); lineTo(12.9f, 16.4f)
                    }, fill)
                }
                "facebook" -> {
                    canvas.drawCircle(12f, 12f, 8.6f, stroke)
                    canvas.drawPath(Path().apply {
                        moveTo(13.8f, 7.6f); lineTo(12.6f, 7.6f)
                        cubicTo(11.4f, 7.6f, 11.2f, 8.4f, 11.2f, 9.6f)
                        lineTo(11.2f, 17.6f)
                    }, stroke)
                    canvas.drawLine(9.4f, 12.2f, 13.6f, 12.2f, stroke)
                }
                "instagram" -> {
                    canvas.drawRoundRect(RectF(4.5f, 4.5f, 19.5f, 19.5f), 4.4f, 4.4f, stroke)
                    canvas.drawCircle(12f, 12f, 3.6f, stroke)
                    canvas.drawCircle(16.4f, 7.6f, 1.05f, fill)
                }
                "send" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(4.0f, 12f); lineTo(20.2f, 4.5f); lineTo(16.2f, 19.6f); lineTo(11.4f, 14.0f); close()
                    }, fill)
                }
                "story_plus" -> {
                    canvas.drawCircle(12f, 12f, 8.4f, stroke)
                    canvas.drawLine(12f, 8.2f, 12f, 15.8f, stroke)
                    canvas.drawLine(8.2f, 12f, 15.8f, 12f, stroke)
                }
                "search" -> {
                    canvas.drawCircle(10.6f, 10.6f, 6.2f, stroke)
                    canvas.drawLine(15.3f, 15.3f, 20.0f, 20.0f, stroke)
                }
                "sliders" -> {
                    canvas.drawLine(4.5f, 7.5f, 19.5f, 7.5f, stroke)
                    canvas.drawLine(4.5f, 12f, 19.5f, 12f, stroke)
                    canvas.drawLine(4.5f, 16.5f, 19.5f, 16.5f, stroke)
                    canvas.drawCircle(9.0f, 7.5f, 1.8f, fill)
                    canvas.drawCircle(15.2f, 12f, 1.8f, fill)
                    canvas.drawCircle(10.5f, 16.5f, 1.8f, fill)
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
    // PRO 5-TEMPLATE DRAG-ANYWHERE SONG STUDIO + ULTRA-SHORT LINKS + ZERO-CROP 24H STORIES (0% LAG!)
    // =================================================================================================

    data class StoryViewerEntry(
        val uid: String,
        val name: String,
        val photoUrl: String = "",
        val viewedAtMs: Long = 0L,
        val reaction: String = ""
    )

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
        val expiresAt: Long,
        val templateIdx: Int = 0,
        val clipStartMs: Int = 30_000,
        val clipDurationMs: Int = 15_000,
        val textSizeMode: Int = 1,
        val stickerPos: Int = 0,
        val textXFrac: Float = -1f,
        val textYFrac: Float = -1f,
        val stickerXFrac: Float = -1f,
        val stickerYFrac: Float = -1f,
        val textBgStyle: Int = 0,
        val textTiltDeg: Float = 0f,
        val artFilterIdx: Int = 0,
        val frameStyleIdx: Int = 0,
        val stickerSizeMode: Int = 1,
        val showDots: Boolean = true,
        val viewers: List<StoryViewerEntry> = emptyList()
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

    private val STUDIO_TEMPLATES = listOf(
        "VIP Pass",
        "Vinyl Deck",
        "Polaroid",
        "Glass Player",
        "Poster Mag"
    )

    private val STUDIO_FRAME_STYLES = listOf("Glass", "Gold", "Neon", "Clean")
    private val STUDIO_ART_FILTERS = listOf("Normal", "Warm", "Cyber", "Noir", "Vivid")
    private val STUDIO_TEXT_BOXES = listOf("No Box", "Glass", "Solid", "Outline", "Shadow")
    private val STUDIO_TEXT_TILTS = listOf(-12f, -6f, 0f, 6f, 12f)

    // Theme #0 is Auto Album Aura (dynamically extracted from song artwork!); #1..#6 are luxury curated themes
    private val STORY_THEMES = listOf(
        StoryThemeSpec("Auto Aura", "#07080E", "#161B2E", "#080A0F", Color.argb(136, 56, 189, 248), Color.argb(110, 212, 175, 55), "#BAE6FD"),
        StoryThemeSpec("Obsidian Gold", "#090A0F", "#1D1910", "#090A0F", Color.argb(132, 212, 175, 55), Color.argb(95, 56, 189, 248), "#D4AF37"),
        StoryThemeSpec("Emerald Neon", "#060C09", "#0E281B", "#070B09", Color.argb(136, 30, 215, 96), Color.argb(95, 56, 189, 248), "#1ED760"),
        StoryThemeSpec("Midnight Sky", "#060914", "#112244", "#070B16", Color.argb(134, 56, 189, 248), Color.argb(104, 129, 140, 248), "#BAE6FD"),
        StoryThemeSpec("Crimson Velvet", "#12070B", "#2B1019", "#0D070A", Color.argb(138, 244, 63, 94), Color.argb(98, 251, 146, 60), "#FDA4AF"),
        StoryThemeSpec("Aurora Violet", "#0A0714", "#211438", "#0A0814", Color.argb(134, 168, 85, 247), Color.argb(98, 236, 72, 153), "#DDD6FE"),
        StoryThemeSpec("Arctic Glass", "#0B0E14", "#1D2432", "#0D1017", Color.argb(92, 226, 232, 240), Color.argb(74, 148, 163, 184), "#E2E8F0")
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
        "star" to "Star",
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

    fun recordStoryViewInCloud(ctx: Context, story: MusicStoryItem) {
        val myUid = NovaFriendZone.resolveMyUid(ctx)
        if (myUid.isBlank() || story.id.isBlank() || story.uid.isBlank() || story.uid == myUid) return
        val myName = resolveUserName(ctx)
        val myPhoto = try { NovaFriendZone.resolveMyPhotoUrl(ctx) } catch (_: Throwable) { "" }
        val now = System.currentTimeMillis()
        val existing = story.viewers.firstOrNull { it.uid == myUid }
        val entry = StoryViewerEntry(
            uid = myUid,
            name = myName,
            photoUrl = myPhoto,
            viewedAtMs = existing?.viewedAtMs?.takeIf { it > 0L } ?: now,
            reaction = existing?.reaction.orEmpty()
        )
        // Update local cache immediately
        val cached = storiesByUidCache[story.uid].orEmpty()
        if (cached.isNotEmpty()) {
            storiesByUidCache[story.uid] = cached.map { s ->
                if (s.id == story.id) {
                    val others = s.viewers.filterNot { it.uid == myUid }
                    s.copy(viewers = (others + entry).sortedByDescending { it.viewedAtMs })
                } else s
            }
        }
        try {
            val vRef = getStoriesRootRef()?.child(story.uid)?.child(story.id)?.child("views")?.child(myUid) ?: return
            val payload = hashMapOf<String, Any>(
                "uid" to myUid,
                "name" to myName,
                "photoUrl" to myPhoto,
                "viewedAtMs" to entry.viewedAtMs
            )
            if (entry.reaction.isNotBlank()) payload["reaction"] = entry.reaction
            vRef.updateChildren(payload)
        } catch (_: Throwable) {}
    }

    fun sendStoryReactionInCloud(ctx: Context, story: MusicStoryItem, emoji: String) {
        val myUid = NovaFriendZone.resolveMyUid(ctx)
        if (myUid.isBlank() || story.id.isBlank() || story.uid.isBlank() || story.uid == myUid || emoji.isBlank()) return
        val myName = resolveUserName(ctx)
        val myPhoto = try { NovaFriendZone.resolveMyPhotoUrl(ctx) } catch (_: Throwable) { "" }
        val now = System.currentTimeMillis()
        val entry = StoryViewerEntry(uid = myUid, name = myName, photoUrl = myPhoto, viewedAtMs = now, reaction = emoji)
        val cached = storiesByUidCache[story.uid].orEmpty()
        if (cached.isNotEmpty()) {
            storiesByUidCache[story.uid] = cached.map { s ->
                if (s.id == story.id) {
                    val others = s.viewers.filterNot { it.uid == myUid }
                    s.copy(viewers = (others + entry).sortedByDescending { it.viewedAtMs })
                } else s
            }
        }
        try {
            val vRef = getStoriesRootRef()?.child(story.uid)?.child(story.id)?.child("views")?.child(myUid) ?: return
            val payload = hashMapOf<String, Any>(
                "uid" to myUid,
                "name" to myName,
                "photoUrl" to myPhoto,
                "viewedAtMs" to now,
                "reaction" to emoji
            )
            vRef.updateChildren(payload)
        } catch (_: Throwable) {}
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

    private fun formatClipTimeMs(ms: Int): String {
        val totalSec = (ms / 1000).coerceAtLeast(0)
        return String.format(Locale.ENGLISH, "%d:%02d", totalSec / 60, totalSec % 60)
    }

    private fun buildArtMoodColorFilter(filterIdx: Int): ColorFilter? {
        return when (filterIdx) {
            1 -> { // Warm Film
                val cm = ColorMatrix(floatArrayOf(
                    1.14f, 0.05f, 0f, 0f, 10f,
                    0f, 1.04f, 0f, 0f, 4f,
                    0f, 0f, 0.86f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f
                ))
                ColorMatrixColorFilter(cm)
            }
            2 -> { // Cool Cyber
                val cm = ColorMatrix(floatArrayOf(
                    0.88f, 0f, 0.06f, 0f, -6f,
                    0f, 1.05f, 0.06f, 0f, 2f,
                    0f, 0.04f, 1.18f, 0f, 14f,
                    0f, 0f, 0f, 1f, 0f
                ))
                ColorMatrixColorFilter(cm)
            }
            3 -> { // B&W Noir
                val cm = ColorMatrix()
                cm.setSaturation(0f)
                ColorMatrixColorFilter(cm)
            }
            4 -> { // Vivid Pop
                val cm = ColorMatrix()
                cm.setSaturation(1.42f)
                ColorMatrixColorFilter(cm)
            }
            else -> null
        }
    }

    private fun extractAlbumAuraPalette(bmp: Bitmap?): StoryThemeSpec {
        if (bmp == null || bmp.isRecycled) return STORY_THEMES[1]
        return try {
            val small = Bitmap.createScaledBitmap(bmp, 12, 12, true)
            var bestVivid = Color.parseColor("#38BDF8")
            var bestScore = -1f
            var secondVivid = Color.parseColor("#D4AF37")
            var secondScore = -1f
            val hsv = FloatArray(3)
            val bestHsv = FloatArray(3)
            for (y in 0 until 12) {
                for (x in 0 until 12) {
                    val px = small.getPixel(x, y)
                    Color.colorToHSV(px, hsv)
                    val sat = hsv[1]
                    val bri = hsv[2]
                    if (bri < 0.22f || bri > 0.96f) continue
                    val score = sat * 1.6f + (1f - kotlin.math.abs(bri - 0.62f))
                    if (score > bestScore) {
                        bestScore = score
                        bestVivid = px
                        System.arraycopy(hsv, 0, bestHsv, 0, 3)
                    }
                }
            }
            for (y in 0 until 12) {
                for (x in 0 until 12) {
                    val px = small.getPixel(x, y)
                    Color.colorToHSV(px, hsv)
                    val hueDiff = kotlin.math.abs(hsv[0] - bestHsv[0]).let { minOf(it, 360f - it) }
                    if (hueDiff < 38f || hsv[2] < 0.22f) continue
                    val score = hsv[1] * 1.4f + (1f - kotlin.math.abs(hsv[2] - 0.62f))
                    if (score > secondScore) {
                        secondScore = score
                        secondVivid = px
                    }
                }
            }
            if (small !== bmp) small.recycle()

            val accHsv = FloatArray(3)
            Color.colorToHSV(bestVivid, accHsv)
            accHsv[1] = accHsv[1].coerceIn(0.45f, 0.88f)
            accHsv[2] = accHsv[2].coerceIn(0.76f, 0.96f)
            val brightAccent = Color.HSVToColor(accHsv)

            val topHsv = FloatArray(3)
            Color.colorToHSV(bestVivid, topHsv)
            topHsv[1] = (topHsv[1] * 0.72f).coerceIn(0.25f, 0.65f)
            topHsv[2] = 0.20f
            val darkTop = Color.HSVToColor(topHsv)

            val orb1 = Color.argb(145, Color.red(brightAccent), Color.green(brightAccent), Color.blue(brightAccent))
            val orb2 = Color.argb(110, Color.red(secondVivid), Color.green(secondVivid), Color.blue(secondVivid))
            val accHex = String.format(Locale.ENGLISH, "#%06X", 0xFFFFFF and brightAccent)
            val topHex = String.format(Locale.ENGLISH, "#%06X", 0xFFFFFF and darkTop)
            StoryThemeSpec("Auto Aura", "#07080D", topHex, "#08090E", orb1, orb2, accHex)
        } catch (_: Throwable) {
            STORY_THEMES[1]
        }
    }

    private fun detectBestHookFromLyrics(
        lines: List<NovaSpotifyTasteEngine.LrcLine>,
        trackDurationMs: Long
    ): Pair<Int, String> {
        val dur = if (trackDurationMs > 30_000L) trackDurationMs.toInt() else 180_000
        val vocalLines = lines.filter { l ->
            val t = l.text.trim()
            l.timeMs >= 14_000 && t.length in 10..86 && !t.startsWith("[") && !t.equals("music", true) && !t.equals("instrumental", true)
        }
        if (vocalLines.isEmpty()) {
            val firstVocal = lines.firstOrNull { it.timeMs >= 8_000 && it.text.trim().length >= 8 }
            if (firstVocal != null) return firstVocal.timeMs to firstVocal.text.trim()
            val smartFallback = (dur * 0.28f).toInt().coerceIn(22_000, maxOf(22_000, dur - 22_000))
            return smartFallback to ""
        }
        val freqMap = HashMap<String, Int>()
        for (l in vocalLines) {
            val norm = l.text.lowercase(Locale.ENGLISH).replace(Regex("[^a-z0-9\\u0900-\\u097f\\s]"), "").trim()
            if (norm.length >= 8) freqMap[norm] = (freqMap[norm] ?: 0) + 1
        }
        var best = vocalLines.first()
        var bestScore = -999f
        for (l in vocalLines) {
            val norm = l.text.lowercase(Locale.ENGLISH).replace(Regex("[^a-z0-9\\u0900-\\u097f\\s]"), "").trim()
            val repCount = freqMap[norm] ?: 1
            val posFrac = l.timeMs.toFloat() / dur.coerceAtLeast(40_000).toFloat()
            var sc = 0f
            if (repCount >= 2) sc += 45f + minOf(repCount, 4) * 10f
            if (posFrac in 0.20f..0.58f) sc += 32f
            else if (posFrac in 0.12f..0.72f) sc += 14f
            if (l.text.length in 18..54) sc += 18f
            if (l.timeMs > dur - 18_000) sc -= 40f
            if (sc > bestScore) {
                bestScore = sc
                best = l
            }
        }
        return best.timeMs to best.text.trim()
    }

    // ================= FIREBASE SHARED SONGS (ULTRA-SHORT LINKS!) & 24H STORIES SYNC =================

    private fun getSharedSongsRootRef(): DatabaseReference? = try {
        FirebaseDatabase.getInstance().getReference("novapulse_shared_songs")
    } catch (_: Throwable) { null }

    private fun getStoriesRootRef(): DatabaseReference? = try {
        FirebaseDatabase.getInstance().getReference("novapulse_music_stories")
    } catch (_: Throwable) { null }

    private fun childRef(parent: DatabaseReference?, child: String): DatabaseReference? = parent?.child(child)

    private fun generateSongShareCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rnd = Random()
        return "SG" + (1..4).map { chars[rnd.nextInt(chars.length)] }.joinToString("")
    }

    // ULTRA-SHORT 38-char link! All song metadata lives in Firebase -> zero messy query params!
    fun buildSongQrUrl(code: String): String =
        "https://getnovapulse.vercel.app/?s=${code.uppercase(Locale.ENGLISH)}"

    fun buildSongRichShareUrl(code: String, track: NovaTrack, senderName: String): String =
        buildSongQrUrl(code)

    fun publishSharedSongToCloud(
        ctx: Context,
        track: NovaTrack,
        senderName: String,
        onDone: (String, String, String) -> Unit
    ) {
        val code = generateSongShareCode()
        val shortUrl = buildSongQrUrl(code)
        val payload = hashMapOf<String, Any>(
            "code" to code,
            "id" to track.id,
            "title" to track.title,
            "artist" to track.artist,
            "artworkUrl" to (track.artworkUrl ?: ""),
            "senderName" to senderName,
            "ts" to System.currentTimeMillis()
        )
        val ref = getSharedSongsRootRef()?.child(code)
        if (ref != null) {
            ref.setValue(payload)
                .addOnCompleteListener { mainHandler.post { onDone(code, shortUrl, shortUrl) } }
        } else {
            mainHandler.post { onDone(code, shortUrl, shortUrl) }
        }
    }

    fun fetchSharedSongByCode(rawCode: String, onResult: (NovaTrack?) -> Unit) {
        val clean = rawCode.trim().replace(Regex("[^A-Za-z0-9_-]"), "").uppercase(Locale.ENGLISH)
        if (clean.isBlank()) {
            mainHandler.post { onResult(null) }
            return
        }
        val ref = getSharedSongsRootRef()?.child(clean)
        if (ref == null) {
            mainHandler.post { onResult(null) }
            return
        }
        ref.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val map = snapshot.value as? Map<*, *>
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
            }
            override fun onCancelled(error: DatabaseError) {
                mainHandler.post { onResult(null) }
            }
        })
    }

    fun postMusicStoryToCloud(
        ctx: Context,
        track: NovaTrack,
        caption: String,
        themeIdx: Int,
        fontKey: String,
        textColorHex: String,
        stickerKind: String,
        templateIdx: Int = 0,
        clipStartMs: Int = 30_000,
        clipDurationMs: Int = 15_000,
        textSizeMode: Int = 1,
        stickerPos: Int = 0,
        textXFrac: Float = -1f,
        textYFrac: Float = -1f,
        stickerXFrac: Float = -1f,
        stickerYFrac: Float = -1f,
        textBgStyle: Int = 0,
        textTiltDeg: Float = 0f,
        artFilterIdx: Int = 0,
        frameStyleIdx: Int = 0,
        stickerSizeMode: Int = 1,
        showDots: Boolean = true,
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
        val authorPhoto = NovaFriendZone.resolveMyPhotoUrl(ctx)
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
            expiresAt = expiresAt,
            templateIdx = templateIdx.coerceIn(0, STUDIO_TEMPLATES.lastIndex),
            clipStartMs = clipStartMs.coerceAtLeast(0),
            clipDurationMs = clipDurationMs.coerceIn(10_000, 25_000),
            textSizeMode = textSizeMode.coerceIn(0, 2),
            stickerPos = stickerPos.coerceIn(0, 2),
            textXFrac = textXFrac,
            textYFrac = textYFrac,
            stickerXFrac = stickerXFrac,
            stickerYFrac = stickerYFrac,
            textBgStyle = textBgStyle.coerceIn(0, STUDIO_TEXT_BOXES.lastIndex),
            textTiltDeg = textTiltDeg.coerceIn(-18f, 18f),
            artFilterIdx = artFilterIdx.coerceIn(0, STUDIO_ART_FILTERS.lastIndex),
            frameStyleIdx = frameStyleIdx.coerceIn(0, STUDIO_FRAME_STYLES.lastIndex),
            stickerSizeMode = stickerSizeMode.coerceIn(0, 2),
            showDots = showDots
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
            "expiresAt" to item.expiresAt,
            "templateIdx" to item.templateIdx,
            "clipStartMs" to item.clipStartMs,
            "clipDurationMs" to item.clipDurationMs,
            "textSizeMode" to item.textSizeMode,
            "stickerPos" to item.stickerPos,
            "textXFrac" to item.textXFrac.toDouble(),
            "textYFrac" to item.textYFrac.toDouble(),
            "stickerXFrac" to item.stickerXFrac.toDouble(),
            "stickerYFrac" to item.stickerYFrac.toDouble(),
            "textBgStyle" to item.textBgStyle,
            "textTiltDeg" to item.textTiltDeg.toDouble(),
            "artFilterIdx" to item.artFilterIdx,
            "frameStyleIdx" to item.frameStyleIdx,
            "stickerSizeMode" to item.stickerSizeMode,
            "showDots" to item.showDots
        )

        NovaPremiumSystem.recordStoryPosted(ctx)
        val curList = getActiveStoriesForUid(uid).toMutableList()
        curList.add(item)
        storiesByUidCache[uid] = curList
        notifyStoriesChanged()

        val ref = getStoriesRootRef()?.child(uid)?.child(storyId)
        if (ref != null) {
            ref.setValue(payload)
                .addOnSuccessListener { mainHandler.post { onDone(true, "Story posted for 24H! ($quotaMsg)", item) } }
                .addOnFailureListener { t -> mainHandler.post { onDone(false, "Could not sync story: ${t.message}", item) } }
        } else {
            mainHandler.post { onDone(false, "Cloud sync unavailable", item) }
        }
    }

    fun deleteMusicStory(ctx: Context, storyId: String, onDone: (() -> Unit)? = null) {
        val uid = NovaFriendZone.resolveMyUid(ctx)
        val filtered = getActiveStoriesForUid(uid).filterNot { it.id == storyId }
        storiesByUidCache[uid] = filtered
        notifyStoriesChanged()
        getStoriesRootRef()?.child(uid)?.child(storyId)?.removeValue()
        mainHandler.post { onDone?.invoke() }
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
                                        expiresAt = exp,
                                        templateIdx = ((map["templateIdx"] as? Number)?.toInt() ?: 0).coerceIn(0, STUDIO_TEMPLATES.lastIndex),
                                        clipStartMs = ((map["clipStartMs"] as? Number)?.toInt() ?: 30_000).coerceAtLeast(0),
                                        clipDurationMs = ((map["clipDurationMs"] as? Number)?.toInt() ?: 15_000).coerceIn(10_000, 25_000),
                                        textSizeMode = ((map["textSizeMode"] as? Number)?.toInt() ?: 1).coerceIn(0, 2),
                                        stickerPos = ((map["stickerPos"] as? Number)?.toInt() ?: 0).coerceIn(0, 2),
                                        textXFrac = (map["textXFrac"] as? Number)?.toFloat() ?: -1f,
                                        textYFrac = (map["textYFrac"] as? Number)?.toFloat() ?: -1f,
                                        stickerXFrac = (map["stickerXFrac"] as? Number)?.toFloat() ?: -1f,
                                        stickerYFrac = (map["stickerYFrac"] as? Number)?.toFloat() ?: -1f,
                                        textBgStyle = ((map["textBgStyle"] as? Number)?.toInt() ?: 0).coerceIn(0, STUDIO_TEXT_BOXES.lastIndex),
                                        textTiltDeg = ((map["textTiltDeg"] as? Number)?.toFloat() ?: 0f).coerceIn(-18f, 18f),
                                        artFilterIdx = ((map["artFilterIdx"] as? Number)?.toInt() ?: 0).coerceIn(0, STUDIO_ART_FILTERS.lastIndex),
                                        frameStyleIdx = ((map["frameStyleIdx"] as? Number)?.toInt() ?: 0).coerceIn(0, STUDIO_FRAME_STYLES.lastIndex),
                                        stickerSizeMode = ((map["stickerSizeMode"] as? Number)?.toInt() ?: 1).coerceIn(0, 2),
                                        showDots = (map["showDots"] as? Boolean) ?: true,
                                        viewers = run {
                                            val rawViews = map["views"] as? Map<*, *>
                                            if (rawViews == null) emptyList()
                                            else rawViews.entries.mapNotNull { (vk, vv) ->
                                                val vm = vv as? Map<*, *> ?: return@mapNotNull null
                                                val vUid = vm["uid"]?.toString()?.trim().orEmpty().ifBlank { vk?.toString().orEmpty() }
                                                if (vUid.isBlank()) return@mapNotNull null
                                                StoryViewerEntry(
                                                    uid = vUid,
                                                    name = vm["name"]?.toString()?.trim().orEmpty().ifBlank { "Friend" },
                                                    photoUrl = vm["photoUrl"]?.toString()?.trim().orEmpty(),
                                                    viewedAtMs = (vm["viewedAtMs"] as? Number)?.toLong() ?: 0L,
                                                    reaction = vm["reaction"]?.toString()?.trim().orEmpty()
                                                )
                                            }.sortedByDescending { it.viewedAtMs }
                                        }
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

    // ================= PRO 5-TEMPLATE HD CARD RENDERER (SUPPORTS FREE-DRAG TEXT & STICKER + FILTERS + FRAMES!) =================

    private fun wrapMultilineText(text: String, maxWidth: Float, paint: Paint, maxLines: Int = 3): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val lines = ArrayList<String>(maxLines)
        var current = ""
        for (w in words) {
            val cand = if (current.isEmpty()) w else "$current $w"
            if (paint.measureText(cand) <= maxWidth || current.isEmpty()) {
                current = cand
            } else {
                lines.add(current)
                current = w
                if (lines.size == maxLines - 1) break
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) lines.add(current)
        if (lines.size == maxLines && words.size > lines.sumOf { it.split(" ").size }) {
            var last = lines.last()
            while (paint.measureText("$last…") > maxWidth && last.length > 4) {
                last = last.dropLast(1).trimEnd()
            }
            lines[lines.lastIndex] = "$last…"
        }
        return lines
    }

    private fun renderProSongCardBitmap(
        ctx: Context,
        track: NovaTrack,
        coverArt: Bitmap?,
        caption: String,
        templateIdx: Int,
        themeIndex: Int,
        fontKey: String,
        textColorHex: String,
        stickerKind: String,
        stickerPos: Int,
        textSizeMode: Int,
        senderName: String,
        shareCode: String,
        qrUrl: String,
        clipStartMs: Int,
        clipDurationMs: Int,
        showQrDock: Boolean,
        isStoryAspect: Boolean,
        renderScale: Float = 1.0f,
        textXFrac: Float = -1f,
        textYFrac: Float = -1f,
        stickerXFrac: Float = -1f,
        stickerYFrac: Float = -1f,
        textBgStyle: Int = 0,
        textTiltDeg: Float = 0f,
        artFilterIdx: Int = 0,
        frameStyleIdx: Int = 0,
        stickerSizeMode: Int = 1,
        showDots: Boolean = true
    ): Bitmap {
        val baseW = 1080f
        val baseH = if (isStoryAspect) 1920f else 1080f
        val outW = (baseW * renderScale).toInt().coerceAtLeast(360)
        val outH = (baseH * renderScale).toInt().coerceAtLeast(360)
        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(outW / baseW, outH / baseH)

        val w = baseW
        val h = baseH
        val th = if (themeIndex == 0) extractAlbumAuraPalette(coverArt) else STORY_THEMES[themeIndex.coerceIn(0, STORY_THEMES.lastIndex)]
        val accentCol = Color.parseColor(th.accentHex)
        val userTextCol = try { Color.parseColor(textColorHex) } catch (_: Throwable) { Color.WHITE }
        val customTf = resolveStoryTypeface(ctx, fontKey)
        val textMult = when (textSizeMode) { 0 -> 0.86f; 2 -> 1.18f; else -> 1.0f }
        val stickerRadBase = when (stickerSizeMode) { 0 -> 28f; 2 -> 48f; else -> 37f }
        val artFilter = buildArtMoodColorFilter(artFilterIdx)
        val hasCustomTextPos = textXFrac in 0.05f..0.95f && textYFrac in 0.05f..0.95f
        val hasCustomStickerPos = stickerXFrac in 0.05f..0.95f && stickerYFrac in 0.05f..0.95f

        // 1. Rich Multi-Orb Aurora Backdrop
        c.drawRect(0f, 0f, w, h, Paint().apply {
            shader = LinearGradient(0f, 0f, w, h, Color.parseColor(th.gradTopHex), Color.parseColor(th.gradBotHex), Shader.TileMode.CLAMP)
        })
        val orbP = Paint(Paint.ANTI_ALIAS_FLAG)
        orbP.shader = RadialGradient(w * 0.18f, h * 0.16f, w * 0.68f, th.orb1, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(w * 0.18f, h * 0.16f, w * 0.68f, orbP)
        orbP.shader = RadialGradient(w * 0.85f, h * 0.72f, w * 0.64f, th.orb2, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(w * 0.85f, h * 0.72f, w * 0.64f, orbP)
        orbP.shader = RadialGradient(w * 0.50f, h * 0.96f, w * 0.50f, Color.argb(65, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(w * 0.50f, h * 0.96f, w * 0.50f, orbP)

        if (showDots) {
            val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(17, 255, 255, 255) }
            var dy = 44f
            while (dy < h) {
                var dx = 44f
                while (dx < w) {
                    c.drawCircle(dx, dy, 1.5f, dotP)
                    dx += 44f
                }
                dy += 44f
            }
        }

        fun resolveFrameRimColor(defaultRim: Int): Int = when (frameStyleIdx) {
            1 -> Color.parseColor("#E8D4AF37") // Gold Luxury
            2 -> accentCol // Neon Accent Glow
            3 -> Color.TRANSPARENT // Borderless Clean
            else -> defaultRim
        }

        fun drawGlass(rect: RectF, rad: Float, fillCol: Int, rimCol: Int, isMainCard: Boolean = false) {
            c.drawRoundRect(rect, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillCol; style = Paint.Style.FILL })
            val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(rect.left, rect.top, rect.left, rect.top + 130f, Color.argb(26, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            }
            c.save()
            c.clipPath(Path().apply { addRoundRect(rect, rad, rad, Path.Direction.CW) })
            c.drawRect(rect.left, rect.top, rect.right, rect.top + 130f, sheen)
            c.restore()
            val finalRim = if (isMainCard) resolveFrameRimColor(rimCol) else rimCol
            if (finalRim != Color.TRANSPARENT) {
                if (isMainCard && frameStyleIdx == 2) {
                    c.drawRoundRect(rect, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(72, Color.red(finalRim), Color.green(finalRim), Color.blue(finalRim))
                        style = Paint.Style.STROKE; strokeWidth = 10f
                    })
                }
                c.drawRoundRect(rect, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = finalRim; style = Paint.Style.STROKE; strokeWidth = if (isMainCard && frameStyleIdx == 1) 3.8f else 2.6f
                })
            }
        }

        fun drawAlbumArt(rect: RectF, rad: Float, withEqBadge: Boolean = true) {
            c.save()
            c.clipPath(Path().apply { addRoundRect(rect, rad, rad, Path.Direction.CW) })
            if (coverArt != null && !coverArt.isRecycled) {
                val sq = minOf(coverArt.width, coverArt.height)
                val sx = (coverArt.width - sq) / 2
                val sy = (coverArt.height - sq) / 2
                val imgP = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    if (artFilter != null) colorFilter = artFilter
                }
                c.drawBitmap(coverArt, Rect(sx, sy, sx + sq, sy + sq), rect, imgP)
            } else {
                c.drawRect(rect, Paint().apply {
                    shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, accentCol, Color.parseColor("#11141D"), Shader.TileMode.CLAMP)
                })
            }
            c.drawRect(
                rect.left, rect.top + rect.height() * 0.64f, rect.right, rect.bottom,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, rect.top + rect.height() * 0.64f, 0f, rect.bottom, Color.TRANSPARENT, Color.argb(180, 8, 10, 16), Shader.TileMode.CLAMP)
                }
            )
            c.restore()
            c.drawRoundRect(rect, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(105, 255, 255, 255); style = Paint.Style.STROKE; strokeWidth = 2.8f
            })
            if (withEqBadge) {
                val eqR = RectF(rect.right - 82f, rect.top + 18f, rect.right - 18f, rect.top + 64f)
                drawGlass(eqR, 18f, Color.argb(180, 11, 13, 20), Color.argb(95, 255, 255, 255))
                val eqP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol; style = Paint.Style.FILL }
                val hs = floatArrayOf(12f, 23f, 16f, 26f, 14f)
                hs.forEachIndexed { i, bh ->
                    val bx = eqR.left + 14f + i * 8.4f
                    c.drawRoundRect(RectF(bx, eqR.centerY() - bh / 2f, bx + 4.4f, eqR.centerY() + bh / 2f), 2.2f, 2.2f, eqP)
                }
            }
        }

        fun drawStickerEmblem(cx: Float, cy: Float, radius: Float = stickerRadBase) {
            if (stickerKind.isBlank()) return
            val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            drawGlass(rect, radius, Color.argb(66, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)), Color.argb(175, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
            val dr = RoomGlyph(stickerKind, accentCol)
            val pad = (radius * 0.40f).toInt()
            dr.setBounds((rect.left + pad).toInt(), (rect.top + pad).toInt(), (rect.right - pad).toInt(), (rect.bottom - pad).toInt())
            dr.draw(c)
        }

        // Draws Styled Caption (0=No Box pure clean text, 1=Glass, 2=Solid, 3=Outline, 4=Heavy Shadow)
        fun drawStyledCaptionAt(text: String, cx: Float, cy: Float, maxBoxW: Float, baseFontPx: Float, maxLines: Int = 2) {
            if (text.isBlank()) return
            val quote = "\u201C${text.trim()}\u201D"
            val pText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (textBgStyle == 2) Color.parseColor("#0B0C10") else userTextCol
                textSize = baseFontPx * textMult
                typeface = customTf
                textAlign = Paint.Align.CENTER
                if (textBgStyle == 0) setShadowLayer(8f, 0f, 3f, Color.argb(165, 0, 0, 0))
                else if (textBgStyle == 4) setShadowLayer(18f, 0f, 6f, Color.argb(240, 0, 0, 0))
            }
            val lines = wrapMultilineText(quote, maxBoxW - 64f, pText, maxLines)
            if (lines.isEmpty()) return
            val maxLineW = lines.maxOf { pText.measureText(it) }
            val lineStep = pText.textSize * 1.24f
            val boxW = (maxLineW + 76f).coerceIn(220f, maxBoxW)
            val boxH = (lines.size * lineStep + 46f).coerceAtLeast(82f)
            val boxRect = RectF(cx - boxW / 2f, cy - boxH / 2f, cx + boxW / 2f, cy + boxH / 2f)

            c.save()
            if (kotlin.math.abs(textTiltDeg) > 0.2f) c.rotate(textTiltDeg, cx, cy)
            when (textBgStyle) {
                0 -> { /* Pure Clean Floating Text: ZERO box, ZERO border! */ }
                1 -> drawGlass(boxRect, 28f, Color.argb(46, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)), Color.argb(115, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
                2 -> c.drawRoundRect(boxRect, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol; style = Paint.Style.FILL })
                3 -> {
                    c.drawRoundRect(boxRect, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(140, 9, 11, 16); style = Paint.Style.FILL })
                    c.drawRoundRect(boxRect, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = userTextCol; style = Paint.Style.STROKE; strokeWidth = 3.2f })
                }
                else -> { /* Heavy Shadow Only: pure text with deep drop shadow */ }
            }
            val totalTextH = (lines.size - 1) * lineStep
            var ty = cy - totalTextH / 2f + pText.textSize * 0.34f
            for (ln in lines) {
                c.drawText(ln, cx, ty, pText)
                ty += lineStep
            }
            c.restore()
        }

        fun drawBottomPassDock(dockRect: RectF) {
            if (showQrDock && qrUrl.isNotBlank()) {
                drawGlass(dockRect, 32f, Color.argb(26, 255, 255, 255), Color.argb(66, 255, 255, 255))
                val qrBox = dockRect.height() - 32f
                val qrL = dockRect.right - qrBox - 18f
                val qrT = dockRect.centerY() - qrBox / 2f
                c.drawRoundRect(RectF(qrL, qrT, qrL + qrBox, qrT + qrBox), 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                drawRealQrCode(c, qrL + 10f, qrT + 10f, qrBox - 20f, qrUrl)

                val tx = dockRect.left + 32f
                c.drawText("SCAN TO PLAY ON NOVAMUSIC", tx, dockRect.top + 52f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentCol; textSize = 19.5f; typeface = Typeface.create("sans-serif", Typeface.BOLD); letterSpacing = 0.08f
                })
                c.drawText(shareCode.toCharArray().joinToString(" "), tx, dockRect.top + 112f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 50f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                })
                c.drawText("getnovapulse.vercel.app/?s=$shareCode", tx, dockRect.bottom - 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(205, 203, 213, 225); textSize = 19.5f
                })
            } else {
                drawGlass(dockRect, 30f, Color.argb(30, 255, 255, 255), Color.argb(72, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
                val tx = dockRect.left + 32f
                c.drawCircle(tx + 10f, dockRect.top + 48f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol })
                c.drawText("24H MUSIC STORY  •  BEST HOOK", tx + 30f, dockRect.top + 55f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentCol; textSize = 20f; typeface = Typeface.create("sans-serif", Typeface.BOLD); letterSpacing = 0.08f
                })
                val hookLabel = "${formatClipTimeMs(clipStartMs)}  —  ${formatClipTimeMs(clipStartMs + clipDurationMs)}"
                c.drawText(hookLabel, tx, dockRect.top + 108f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 36f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                })
                val barP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol; style = Paint.Style.FILL }
                val bars = floatArrayOf(22f, 44f, 64f, 36f, 76f, 52f, 38f, 60f, 30f)
                var bx = dockRect.right - 220f
                for (bh in bars) {
                    c.drawRoundRect(RectF(bx, dockRect.centerY() - bh / 2f, bx + 11f, dockRect.centerY() + bh / 2f), 6f, 6f, barP)
                    bx += 22f
                }
            }
        }

        val cleanCap = caption.trim()

        when (templateIdx.coerceIn(0, STUDIO_TEMPLATES.lastIndex)) {
            // ==================== TEMPLATE 1: VINYL DECK ====================
            1 -> {
                val cardM = if (isStoryAspect) 68f else 48f
                val cardTop = if (isStoryAspect) 136f else 44f
                val cardBot = if (isStoryAspect) h - 148f else h - 44f
                val cardRect = RectF(cardM, cardTop, w - cardM, cardBot)
                drawGlass(cardRect, 54f, Color.argb(198, 13, 16, 24), Color.argb(115, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)), isMainCard = true)

                c.drawText("NOVAMUSIC VINYL", cardRect.left + 48f, cardRect.top + 74f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentCol; textSize = 28f; typeface = Typeface.create("sans-serif", Typeface.BOLD); letterSpacing = 0.12f
                })
                c.drawText("33 RPM  •  ${senderName.uppercase(Locale.ENGLISH).take(16)}", cardRect.left + 48f, cardRect.top + 108f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(185, 203, 213, 225); textSize = 19f; letterSpacing = 0.08f
                })

                val sleeveSide = if (isStoryAspect) 460f else 325f
                val sleeveL = cardRect.left + if (isStoryAspect) 74f else 94f
                val sleeveT = cardRect.top + if (isStoryAspect) 182f else 136f
                val vinylR = sleeveSide * 0.47f
                val vinylCx = sleeveL + sleeveSide * 0.94f
                val vinylCy = sleeveT + sleeveSide * 0.50f

                c.drawCircle(vinylCx, vinylCy, vinylR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B0C10") })
                c.drawCircle(vinylCx, vinylCy, vinylR - 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(vinylCx - vinylR, vinylCy - vinylR, vinylCx + vinylR, vinylCy + vinylR,
                        intArrayOf(Color.parseColor("#2A2E3A"), Color.parseColor("#090A0E"), Color.parseColor("#242834"), Color.parseColor("#0B0C10")),
                        null, Shader.TileMode.CLAMP)
                })
                val grooveP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f; color = Color.argb(58, 255, 255, 255) }
                var gr = vinylR * 0.42f
                while (gr < vinylR - 14f) {
                    c.drawCircle(vinylCx, vinylCy, gr, grooveP)
                    gr += 14f
                }
                c.drawCircle(vinylCx, vinylCy, vinylR * 0.34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol })
                c.drawCircle(vinylCx, vinylCy, vinylR * 0.10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B0C10") })
                c.drawCircle(vinylCx, vinylCy, vinylR, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.argb(95, 255, 255, 255) })

                val sleeveRect = RectF(sleeveL, sleeveT, sleeveL + sleeveSide, sleeveT + sleeveSide)
                drawAlbumArt(sleeveRect, 34f, withEqBadge = true)

                if (!hasCustomStickerPos && stickerKind.isNotBlank()) {
                    val sx = if (stickerPos == 1) cardRect.left + 84f else cardRect.right - 84f
                    val sy = if (stickerPos == 2) sleeveRect.bottom - 18f else cardRect.top + 80f
                    drawStickerEmblem(sx, sy)
                }

                val ty = sleeveRect.bottom + if (isStoryAspect) 96f else 64f
                c.drawText(ellipsizeText(track.title, 24), w / 2f, ty, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = userTextCol; textSize = (if (isStoryAspect) 54f else 42f) * textMult; typeface = customTf; textAlign = Paint.Align.CENTER
                })
                c.drawText(ellipsizeText(track.artist, 34), w / 2f, ty + (if (isStoryAspect) 50f else 38f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(215, 203, 213, 225); textSize = (if (isStoryAspect) 28f else 22f); textAlign = Paint.Align.CENTER
                })
                if (!hasCustomTextPos && cleanCap.isNotBlank()) {
                    drawStyledCaptionAt(cleanCap, w / 2f, ty + if (isStoryAspect) 154f else 102f, cardRect.width() - 96f, if (isStoryAspect) 30f else 23f, 2)
                }
                val dockH = if (isStoryAspect) 196f else 168f
                drawBottomPassDock(RectF(cardRect.left + 44f, cardRect.bottom - dockH - 34f, cardRect.right - 44f, cardRect.bottom - 34f))
            }

            // ==================== TEMPLATE 2: LYRICS POLAROID ====================
            2 -> {
                val cardM = if (isStoryAspect) 68f else 54f
                val cardTop = if (isStoryAspect) 136f else 44f
                val cardBot = if (isStoryAspect) h - 144f else h - 44f
                val cardRect = RectF(cardM, cardTop, w - cardM, cardBot)
                drawGlass(cardRect, 48f, Color.argb(185, 16, 19, 28), Color.argb(95, 255, 255, 255), isMainCard = true)

                val polW = if (isStoryAspect) 550f else 330f
                val polH = if (isStoryAspect) 640f else 390f
                val polL = (w - polW) / 2f
                val polT = cardRect.top + if (isStoryAspect) 72f else 46f
                val polRect = RectF(polL, polT, polL + polW, polT + polH)

                c.save()
                c.rotate(-2.4f, polRect.centerX(), polRect.centerY())
                c.drawRoundRect(polRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F4F4F5") })
                val photoPad = 24f
                val photoSide = polW - photoPad * 2f
                drawAlbumArt(RectF(polRect.left + photoPad, polRect.top + photoPad, polRect.right - photoPad, polRect.top + photoPad + photoSide), 14f, withEqBadge = false)
                c.drawText(ellipsizeText(track.title, 24), polRect.left + 28f, polRect.bottom - 52f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#11141D"); textSize = if (isStoryAspect) 30f else 22f; typeface = customTf
                })
                c.drawText("${ellipsizeText(track.artist, 22)}  •  ${formatClipTimeMs(clipStartMs)}", polRect.left + 28f, polRect.bottom - 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#525866"); textSize = if (isStoryAspect) 20f else 15f
                })
                c.restore()

                if (!hasCustomStickerPos && stickerKind.isNotBlank()) {
                    val sx = if (stickerPos == 1) polRect.left + 20f else polRect.right - 20f
                    drawStickerEmblem(sx, polRect.top + 24f)
                }

                val quoteText = cleanCap.ifBlank { "${track.title} — ${track.artist}" }
                if (!hasCustomTextPos) {
                    val qCenterY = polRect.bottom + if (isStoryAspect) 200f else 118f
                    drawStyledCaptionAt(quoteText, w / 2f, qCenterY, cardRect.width() - 96f, if (isStoryAspect) 40f else 28f, if (isStoryAspect) 3 else 2)
                }

                val dockH = if (isStoryAspect) 190f else 160f
                drawBottomPassDock(RectF(cardRect.left + 44f, cardRect.bottom - dockH - 32f, cardRect.right - 44f, cardRect.bottom - 32f))
            }

            // ==================== TEMPLATE 3: GLASS PLAYER ====================
            3 -> {
                if (coverArt != null && !coverArt.isRecycled) {
                    val sq = minOf(coverArt.width, coverArt.height)
                    val sx = (coverArt.width - sq) / 2
                    val sy = (coverArt.height - sq) / 2
                    c.drawBitmap(coverArt, Rect(sx, sy, sx + sq, sy + sq), RectF(0f, 0f, w, h), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        alpha = 72
                        if (artFilter != null) colorFilter = artFilter
                    })
                    c.drawRect(0f, 0f, w, h, Paint().apply {
                        shader = LinearGradient(0f, 0f, 0f, h, Color.argb(175, 8, 10, 16), Color.argb(232, 7, 9, 14), Shader.TileMode.CLAMP)
                    })
                }
                val pCardM = if (isStoryAspect) 72f else 60f
                val pTop = if (isStoryAspect) 196f else 56f
                val pBot = if (isStoryAspect) h - 196f else h - 56f
                val pRect = RectF(pCardM, pTop, w - pCardM, pBot)
                drawGlass(pRect, 54f, Color.argb(192, 18, 22, 34), Color.argb(135, 255, 255, 255), isMainCard = true)

                val badgeR = RectF(pRect.left + 46f, pRect.top + 42f, pRect.left + 356f, pRect.top + 94f)
                drawGlass(badgeR, 26f, Color.argb(38, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)), Color.argb(115, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
                c.drawCircle(badgeR.left + 26f, badgeR.centerY(), 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol })
                c.drawText("NOW PLAYING • HD", badgeR.left + 48f, badgeR.centerY() + 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 21f; typeface = Typeface.create("sans-serif", Typeface.BOLD); letterSpacing = 0.08f
                })
                if (!hasCustomStickerPos && stickerKind.isNotBlank()) {
                    drawStickerEmblem(if (stickerPos == 1) pRect.left + 80f else pRect.right - 80f, pRect.top + 70f)
                }

                val artSide = if (isStoryAspect) 510f else 296f
                val artL = (w - artSide) / 2f
                val artT = pRect.top + if (isStoryAspect) 136f else 118f
                val artR = RectF(artL, artT, artL + artSide, artT + artSide)
                drawAlbumArt(artR, 38f, withEqBadge = false)

                val infoY = artR.bottom + if (isStoryAspect) 78f else 54f
                c.drawText(ellipsizeText(track.title, 24), pRect.left + 56f, infoY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = userTextCol; textSize = (if (isStoryAspect) 50f else 38f) * textMult; typeface = customTf
                })
                c.drawText(ellipsizeText(track.artist, 32), pRect.left + 56f, infoY + if (isStoryAspect) 46f else 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(210, 203, 213, 225); textSize = if (isStoryAspect) 27f else 22f
                })

                val barY = infoY + if (isStoryAspect) 96f else 70f
                val barL = pRect.left + 56f
                val barR = pRect.right - 56f
                val totalDur = (track.durationMs.takeIf { it > 30_000L } ?: 210_000L).toFloat()
                val frac = (clipStartMs / totalDur).coerceIn(0.14f, 0.86f)
                val thumbX = barL + (barR - barL) * frac
                c.drawRoundRect(RectF(barL, barY - 6f, barR, barY + 6f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(55, 255, 255, 255) })
                c.drawRoundRect(RectF(barL, barY - 6f, thumbX, barY + 6f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol })
                c.drawCircle(thumbX, barY, 15f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                c.drawText(formatClipTimeMs(clipStartMs), barL, barY + 38f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol; textSize = 21f; typeface = Typeface.MONOSPACE })
                c.drawText(formatClipTimeMs(totalDur.toInt()), barR, barY + 38f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(185, 203, 213, 225); textSize = 21f; typeface = Typeface.MONOSPACE; textAlign = Paint.Align.RIGHT })

                if (!hasCustomTextPos && cleanCap.isNotBlank()) {
                    drawStyledCaptionAt(cleanCap, w / 2f, barY + if (isStoryAspect) 142f else 92f, pRect.width() - 96f, if (isStoryAspect) 30f else 22f, 2)
                }

                val dockH = if (isStoryAspect) 190f else 160f
                drawBottomPassDock(RectF(pRect.left + 42f, pRect.bottom - dockH - 34f, pRect.right - 42f, pRect.bottom - 34f))
            }

            // ==================== TEMPLATE 4: POSTER MAG (SAFE SIDE MARGINS, ZERO CUTOFF!) ====================
            4 -> {
                val safePad = 76f
                val heroH = h * if (isStoryAspect) 0.56f else 0.54f
                if (coverArt != null && !coverArt.isRecycled) {
                    val sq = minOf(coverArt.width, coverArt.height)
                    val sx = (coverArt.width - sq) / 2
                    val sy = (coverArt.height - sq) / 2
                    val imgP = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        if (artFilter != null) colorFilter = artFilter
                    }
                    c.drawBitmap(coverArt, Rect(sx, sy, sx + sq, sy + sq), RectF(0f, 0f, w, heroH), imgP)
                }
                c.drawRect(0f, heroH * 0.35f, w, heroH + 60f, Paint().apply {
                    shader = LinearGradient(0f, heroH * 0.35f, 0f, heroH + 40f, Color.TRANSPARENT, Color.parseColor(th.gradBotHex), Shader.TileMode.CLAMP)
                })
                c.drawRect(0f, 0f, w, 210f, Paint().apply {
                    shader = LinearGradient(0f, 0f, 0f, 210f, Color.argb(175, 6, 8, 12), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                })

                // Subtle outer frame border if selected
                if (frameStyleIdx != 3) {
                    val outerRim = resolveFrameRimColor(Color.argb(72, 255, 255, 255))
                    c.drawRoundRect(RectF(28f, 28f, w - 28f, h - 28f), 38f, 38f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = outerRim; style = Paint.Style.STROKE; strokeWidth = 3f
                    })
                }

                c.drawText("NOVAMUSIC", safePad, 122f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 52f; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); letterSpacing = 0.14f
                })
                c.drawText("EDITION • ${senderName.uppercase(Locale.ENGLISH).take(16)}", safePad, 160f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentCol; textSize = 22f; typeface = Typeface.create("sans-serif", Typeface.BOLD); letterSpacing = 0.12f
                })
                if (!hasCustomStickerPos && stickerKind.isNotBlank()) {
                    drawStickerEmblem(if (stickerPos == 1) 114f else w - 114f, 114f)
                }

                val headY = heroH - 22f
                c.drawRoundRect(RectF(safePad, headY - 68f, safePad + 94f, headY - 56f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol })
                c.drawText(ellipsizeText(track.title, 20), safePad, headY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = userTextCol; textSize = (if (isStoryAspect) 64f else 48f) * textMult; typeface = customTf
                })
                c.drawText(ellipsizeText(track.artist, 32), safePad, headY + if (isStoryAspect) 52f else 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(225, 226, 232, 240); textSize = if (isStoryAspect) 29f else 23f
                })

                if (!hasCustomTextPos && cleanCap.isNotBlank()) {
                    drawStyledCaptionAt(cleanCap, w / 2f, headY + if (isStoryAspect) 186f else 112f, w - safePad * 2f, if (isStoryAspect) 33f else 24f, 2)
                }

                val dockH = if (isStoryAspect) 196f else 168f
                drawBottomPassDock(RectF(safePad, h - dockH - if (isStoryAspect) 90f else 48f, w - safePad, h - if (isStoryAspect) 90f else 48f))
            }

            // ==================== TEMPLATE 0: VIP PASS ====================
            else -> {
                val cardMarginX = if (isStoryAspect) 70f else 54f
                val cardTop = if (isStoryAspect) 142f else 46f
                val cardBot = if (isStoryAspect) h - 148f else h - 46f
                val cardRect = RectF(cardMarginX, cardTop, w - cardMarginX, cardBot)
                drawGlass(cardRect, 54f, Color.argb(198, 15, 18, 26), Color.argb(115, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)), isMainCard = true)

                val padX = cardRect.left + 50f
                val topY = cardRect.top + 76f
                c.drawText("NOVAMUSIC", padX, topY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentCol; textSize = 31f; typeface = Typeface.create("sans-serif", Typeface.BOLD); letterSpacing = 0.10f
                })
                c.drawText("SHARED BY ${senderName.uppercase(Locale.ENGLISH).take(18)}", padX, topY + 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(190, 203, 213, 225); textSize = 19.5f; letterSpacing = 0.08f
                })

                if (!hasCustomStickerPos && stickerKind.isNotBlank()) {
                    val sx = if (stickerPos == 1) cardRect.left + 84f else cardRect.right - 84f
                    drawStickerEmblem(sx, cardRect.top + 78f)
                } else if (stickerKind.isBlank()) {
                    val pillR = RectF(cardRect.right - 252f, cardRect.top + 48f, cardRect.right - 46f, cardRect.top + 104f)
                    drawGlass(pillR, 28f, Color.argb(30, 255, 255, 255), Color.argb(80, 255, 255, 255))
                    c.drawCircle(pillR.left + 28f, pillR.centerY(), 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentCol })
                    c.drawText("STUDIO HD", pillR.left + 50f, pillR.centerY() + 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE; textSize = 21f; typeface = Typeface.create("sans-serif", Typeface.BOLD)
                    })
                }

                val artSide = if (isStoryAspect) 510f else 326f
                val artL = (w - artSide) / 2f
                val artT = cardRect.top + if (isStoryAspect) 150f else 126f
                val artRect = RectF(artL, artT, artL + artSide, artT + artSide)
                drawAlbumArt(artRect, 40f, withEqBadge = true)

                val titleY = artRect.bottom + if (isStoryAspect) 82f else 60f
                c.drawText(ellipsizeText(track.title, 24), w / 2f, titleY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = userTextCol; textSize = (if (isStoryAspect) 54f else 42f) * textMult; typeface = customTf; textAlign = Paint.Align.CENTER
                })
                c.drawText(ellipsizeText(track.artist, 34), w / 2f, titleY + if (isStoryAspect) 48f else 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(215, 203, 213, 225); textSize = if (isStoryAspect) 28f else 23f; textAlign = Paint.Align.CENTER
                })

                if (!hasCustomTextPos && cleanCap.isNotBlank()) {
                    drawStyledCaptionAt(cleanCap, w / 2f, titleY + if (isStoryAspect) 142f else 94f, cardRect.width() - 96f, if (isStoryAspect) 29f else 22f, 2)
                }

                val dockH = if (isStoryAspect) 196f else 170f
                val perfY = cardRect.bottom - dockH - 64f
                val dashP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(60, 255, 255, 255); strokeWidth = 2.4f }
                var px = cardRect.left + 44f
                while (px < cardRect.right - 50f) {
                    c.drawLine(px, perfY, px + 11f, perfY, dashP)
                    px += 24f
                }
                val notchP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(th.gradBotHex) }
                c.drawCircle(cardRect.left, perfY, 22f, notchP)
                c.drawCircle(cardRect.right, perfY, 22f, notchP)

                drawBottomPassDock(RectF(cardRect.left + 44f, cardRect.bottom - dockH - 32f, cardRect.right - 44f, cardRect.bottom - 32f))
            }
        }

        // FREE-DRAGGED OVERLAY LAYERS (drawn on top at exact user-dragged coordinates!)
        if (hasCustomTextPos && cleanCap.isNotBlank()) {
            val tx = (w * textXFrac).coerceIn(180f, w - 180f)
            val ty = (h * textYFrac).coerceIn(130f, h - 130f)
            drawStyledCaptionAt(cleanCap, tx, ty, w - 160f, if (isStoryAspect) 34f else 26f, 3)
        }
        if (hasCustomStickerPos && stickerKind.isNotBlank()) {
            val sx = (w * stickerXFrac).coerceIn(76f, w - 76f)
            val sy = (h * stickerYFrac).coerceIn(76f, h - 76f)
            drawStickerEmblem(sx, sy)
        }

        if (isStoryAspect && showQrDock) {
            c.drawText("NOVAPULSE  •  SCAN QR OR TAP SHORT LINK TO PLAY DIRECTLY", w / 2f, h - 72f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(180, 186, 200, 220); textSize = 20f; letterSpacing = 0.08f; textAlign = Paint.Align.CENTER
            })
        }
        return bmp
    }

    /**
     * REDESIGNED FLAGSHIP 144Hz SONG & STORY STUDIO (Zero Clutter, Ultra-Informative, Draggable Up/Down Sheet!)
     * - Physical 144Hz Draggable Top Handle + Header: Drag UP to expand to 97% fullscreen, drag DOWN to peek/dismiss!
     * - Clear 2-Mode Switcher (24H Story vs Share Card) + floating 9:16 / 1:1 ratio pill on preview stage
     * - Direct Finger Drag-and-Drop for Text & Sticker with 100% GPU Ghost + Magnetic Center Snap
     * - Optional Text Box (Default = "No Box" clean floating text, ZERO forced border!)
     * - Unified 5-Icon CapCut/IG Pro Bottom Tool Dock (Layout | Audio | Text | Style | Sticker)
     * - Zero broken Unicode arrows (clean ASCII + custom vector RoomGlyph icons everywhere!)
     */
    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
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

        var isStoryMode = initialMode.equals("STORY", true)
        val lastCardPrefs = loadLastStudioCardPrefs(activity)
        var cardAspectSquare = lastCardPrefs.cardAspectSquare
        var activeToolTab = 0
        var dragTarget = 0
        var templateIdx = lastCardPrefs.templateIdx
        var themeIdx = lastCardPrefs.themeIdx
        var fontIdx = 0
        var textColorIdx = 0
        var textSizeMode = 1
        var textBgStyle = lastCardPrefs.textBgStyle
        var textTiltDeg = 0f
        var artFilterIdx = lastCardPrefs.artFilterIdx
        var frameStyleIdx = lastCardPrefs.frameStyleIdx
        var showDots = lastCardPrefs.showDots
        var stickerIdx = 0
        var stickerPos = 0
        var stickerSizeMode = 1
        var customCaption = ""

        var textXFrac = -1f
        var textYFrac = -1f
        var stickerXFrac = -1f
        var stickerYFrac = -1f

        val engDurMs = if (NovaMusicEngine.currentTrack?.id == track.id) {
            NovaMusicEngine.getDurationMs().toLong().takeIf { it > 30_000L }
        } else null
        val totalDurMs = (track.durationMs.takeIf { it > 30_000L } ?: engDurMs ?: 210_000L).toInt()
        var clipStartMs = (totalDurMs * 0.28f).toInt().coerceIn(22_000, maxOf(22_000, totalDurMs - 20_000))
        val clipDurationMs = 15_000

        var cachedCoverBmp: Bitmap? = null
        var syncedLyricLines: List<NovaSpotifyTasteEngine.LrcLine> = emptyList()
        var lyricsLoaded = false
        var cachedShareCode = ""
        var cachedQrUrl = ""
        var cachedRichUrl = ""
        var previewCode = generateSongShareCode()
        var previewRenderTask: Runnable? = null
        var renderVersion = 0

        fun springTap(v: View, down: Float = 0.93f) {
            v.setOnTouchListener { t, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        t.animate().cancel()
                        t.animate().scaleX(down).scaleY(down).setDuration(68L).setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        t.animate().cancel()
                        t.animate().scaleX(1f).scaleY(1f).setDuration(180L).setInterpolator(OvershootInterpolator(1.7f)).start()
                    }
                }
                false
            }
        }

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val screenH = activity.resources.displayMetrics.heightPixels
        val minSheetH = (screenH * 0.62f).toInt()
        val normalSheetH = (screenH * 0.90f).toInt()
        val maxSheetH = (screenH * 0.97f).toInt()

        val rootCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FC141824"), Color.parseColor("#FE090B11"))
            ).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#38FFFFFF"))
            }
            setPadding(dp(15), dp(6), dp(15), dp(14))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, normalSheetH)
        }

        // 1. PHYSICAL 144Hz DRAGGABLE TOP HANDLE + HEADER (Pull UP -> 97% Fullscreen, Pull DOWN -> Peek/Dismiss!)
        val handlePill = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(46), dp(4), Gravity.CENTER)
            background = GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(Color.parseColor("#66FFFFFF")) }
        }
        val dragZone = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            isClickable = true
            isFocusable = true
        }
        val handleBox = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(22))
            addView(handlePill)
        }
        dragZone.addView(handleBox)

        val head = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        val hCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) } }
        val tvStudioTitle = TextView(activity).apply {
            text = if (isStoryMode) "Story Studio" else "Share Card Studio"
            setTextColor(Color.WHITE); textSize = 18.5f; setTypeface(null, Typeface.BOLD)
        }
        val tvStudioSub = TextView(activity).apply {
            text = "24H Friend Story  •  15s clip from ${formatClipTimeMs(clipStartMs)}"
            setTextColor(Color.parseColor("#9DA3B4")); textSize = 10.8f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        hCol.addView(tvStudioTitle); hCol.addView(tvStudioSub)

        val btnClose = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1DFFFFFF")); setStroke(dp(1), Color.parseColor("#30FFFFFF")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                setImageDrawable(RoomGlyph("close", Color.WHITE))
            })
            setOnClickListener { dlg.dismiss() }
        }
        springTap(btnClose, 0.88f)
        head.addView(hCol); head.addView(btnClose)
        dragZone.addView(head)
        rootCard.addView(dragZone)

        // Smooth 144Hz Physical Drag Controller on Top Handle + Header
        var dragStartRawY = 0f
        var dragStartH = normalSheetH
        var dragDownTime = 0L
        dragZone.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragStartRawY = ev.rawY
                    dragStartH = dlg.window?.attributes?.height?.takeIf { it > 0 } ?: rootCard.height.coerceAtLeast(normalSheetH)
                    dragDownTime = System.currentTimeMillis()
                    rootCard.animate().cancel()
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    handlePill.animate().scaleX(1.30f).setDuration(90L).start()
                    (handlePill.background as? GradientDrawable)?.setColor(Color.parseColor("#BAE6FD"))
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = ev.rawY - dragStartRawY
                    if (dy < 0f) {
                        rootCard.translationY = 0f
                        val newH = (dragStartH - dy.toInt()).coerceIn(minSheetH, maxSheetH)
                        dlg.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, newH)
                        rootCard.layoutParams = rootCard.layoutParams?.apply { height = newH }
                    } else {
                        val candidateH = dragStartH - dy.toInt()
                        if (candidateH >= minSheetH) {
                            rootCard.translationY = 0f
                            dlg.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, candidateH)
                            rootCard.layoutParams = rootCard.layoutParams?.apply { height = candidateH }
                        } else {
                            dlg.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, minSheetH)
                            rootCard.layoutParams = rootCard.layoutParams?.apply { height = minSheetH }
                            rootCard.translationY = (minSheetH - candidateH).toFloat()
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handlePill.animate().scaleX(1f).setDuration(140L).start()
                    (handlePill.background as? GradientDrawable)?.setColor(Color.parseColor("#66FFFFFF"))
                    val totalDy = ev.rawY - dragStartRawY
                    val dt = (System.currentTimeMillis() - dragDownTime).coerceAtLeast(1L)
                    val fastDown = totalDy > dp(58) && dt < 240L
                    val fastUp = totalDy < -dp(58) && dt < 240L
                    val curH = dlg.window?.attributes?.height?.takeIf { it > 0 } ?: normalSheetH

                    if (rootCard.translationY > dp(90) || (fastDown && dragStartH <= normalSheetH + dp(16))) {
                        rootCard.animate()
                            .translationY(rootCard.height.toFloat().coerceAtLeast(dp(340).toFloat()))
                            .setDuration(170L).setInterpolator(DecelerateInterpolator())
                            .withEndAction { dlg.dismiss() }.start()
                    } else {
                        if (rootCard.translationY > 0f) {
                            rootCard.animate().translationY(0f).setDuration(190L).setInterpolator(OvershootInterpolator(1.1f)).start()
                        }
                        val targetH = when {
                            fastUp -> maxSheetH
                            fastDown -> minSheetH
                            curH >= (normalSheetH + maxSheetH) / 2 -> maxSheetH
                            curH <= (minSheetH + normalSheetH) / 2 -> minSheetH
                            else -> normalSheetH
                        }
                        if (curH != targetH) {
                            android.animation.ValueAnimator.ofInt(curH, targetH).apply {
                                duration = 200L
                                interpolator = DecelerateInterpolator()
                                addUpdateListener { anim ->
                                    val h = anim.animatedValue as Int
                                    dlg.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, h)
                                    rootCard.layoutParams = rootCard.layoutParams?.apply { height = h }
                                }
                                start()
                            }
                        }
                    }
                    true
                }
                else -> false
            }
        }

        // 2. CLEAN 2-WAY PURPOSE SWITCHER: [ 24H Story ]  |  [ Share Card ]
        val modeBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#111420")); setStroke(dp(1), Color.parseColor("#24FFFFFF")) }
            setPadding(dp(3), dp(3), dp(3), dp(3))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        fun makeModeSeg(icon: String, label: String): Triple<LinearLayout, ImageView, TextView> {
            val iv = ImageView(activity).apply { layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(6) } }
            val tv = TextView(activity).apply { text = label; textSize = 11.8f; setTypeface(null, Typeface.BOLD) }
            val seg = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                setPadding(dp(8), dp(8), dp(8), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(iv); addView(tv)
            }
            return Triple(seg, iv, tv)
        }
        val (segStory, ivSegStory, tvSegStory) = makeModeSeg("sparkle", "24H Story")
        val (segShare, ivSegShare, tvSegShare) = makeModeSeg("share", "Share Card")
        modeBar.addView(segStory); modeBar.addView(segShare)
        rootCard.addView(modeBar)

        // 3. FOCUSED WYSIWYG CANVAS PREVIEW STAGE (With Floating Ratio Pill + Clean Drag Pill!)
        val stageH = (screenH * 0.36f).toInt().coerceIn(dp(220), dp(330))
        val previewBox = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, stageH).apply { bottomMargin = dp(9) }
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(Color.parseColor("#0B0D14"))
                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        val ivLivePoster = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.FIT_CENTER
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(16).toFloat()) }
            }
            clipToOutline = true
        }
        val snapGuideLine = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(1), FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER_HORIZONTAL)
            setBackgroundColor(Color.parseColor("#B8D4AF37"))
            visibility = View.GONE
        }
        val dragGhostPill = TextView(activity).apply {
            setTextColor(Color.parseColor("#0B0C10"))
            textSize = 11f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#F0BAE6FD")); setStroke(dp(1), Color.WHITE)
            }
            setPadding(dp(12), dp(6), dp(12), dp(6))
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END; maxWidth = dp(170)
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START)
            visibility = View.GONE
        }
        val pbStage = ProgressBar(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER)
            visibility = View.VISIBLE
        }

        val ratioPill = TextView(activity).apply {
            text = "9:16"
            setTextColor(Color.WHITE); textSize = 10.4f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#CC141824")); setStroke(dp(1), Color.parseColor("#44FFFFFF")) }
            setPadding(dp(10), dp(5), dp(10), dp(5))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
                topMargin = dp(8); marginEnd = dp(8)
            }
        }
        springTap(ratioPill, 0.90f)

        val floatingDragBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(Color.parseColor("#CC0E111B")); setStroke(dp(1), Color.parseColor("#32FFFFFF")) }
            setPadding(dp(4), dp(3), dp(4), dp(3))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                bottomMargin = dp(6)
            }
        }
        val btnDragText = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(dp(9), dp(4), dp(9), dp(4))
        }
        val ivDragT = ImageView(activity).apply { layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginEnd = dp(4) } }
        val tvDragT = TextView(activity).apply { text = "Move Text"; textSize = 9.8f; setTypeface(null, Typeface.BOLD) }
        btnDragText.addView(ivDragT); btnDragText.addView(tvDragT)

        val btnDragSticker = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(dp(9), dp(4), dp(9), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(3) }
        }
        val ivDragS = ImageView(activity).apply { layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginEnd = dp(4) } }
        val tvDragS = TextView(activity).apply { text = "Sticker"; textSize = 9.8f; setTypeface(null, Typeface.BOLD) }
        btnDragSticker.addView(ivDragS); btnDragSticker.addView(tvDragS)

        val btnResetPos = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(24)).apply { marginStart = dp(4) }
            background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#1DFFFFFF")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER)
                setImageDrawable(RoomGlyph("reset", Color.parseColor("#CBD5E1")))
            })
        }
        floatingDragBar.addView(btnDragText); floatingDragBar.addView(btnDragSticker); floatingDragBar.addView(btnResetPos)

        previewBox.addView(ivLivePoster)
        previewBox.addView(snapGuideLine)
        previewBox.addView(dragGhostPill)
        previewBox.addView(ratioPill)
        previewBox.addView(floatingDragBar)
        previewBox.addView(pbStage)
        rootCard.addView(previewBox)

        // 4. PROFESSIONAL UNIFIED 5-ICON EDITOR DOCK (Layout | Audio | Text | Style | Sticker)
        val dockBox = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#121622"))
                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        data class DockTabRef(val slot: LinearLayout, val icon: ImageView, val label: TextView, val glyphKind: String)
        val dockSpecs = listOf(
            "grid" to "Layout",
            "headphones" to "Audio",
            "text_aa" to "Text",
            "sparkle" to "Style",
            "star" to "Sticker"
        )
        val dockTabs = ArrayList<DockTabRef>()
        dockSpecs.forEachIndexed { idx, (iconKind, lbl) ->
            val slot = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setPadding(dp(4), dp(6), dp(4), dp(6))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val iv = ImageView(activity).apply { layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)) }
            val tv = TextView(activity).apply {
                text = lbl; textSize = 9.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(0, dp(3), 0, 0)
            }
            slot.addView(iv); slot.addView(tv)
            springTap(slot, 0.92f)
            dockTabs.add(DockTabRef(slot, iv, tv, iconKind))
            dockBox.addView(slot)
        }
        rootCard.addView(dockBox)

        // 5. STRUCTURED INSPECTOR PANEL CARD
        val inspectorWrap = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#10131E"))
                setStroke(dp(1), Color.parseColor("#1EFFFFFF"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val panelScroll = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
        }
        val panelCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        panelScroll.addView(panelCol)
        inspectorWrap.addView(panelScroll)
        rootCard.addView(inspectorWrap)

        // 6. CLEAN SYMMETRICAL BOTTOM ACTION BAR: [ Primary Action Pill ]  [ Save ]  [ Link ]
        val footerBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(9) }
        }
        val ivPrimaryIcon = ImageView(activity).apply { layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(7) } }
        val tvPrimaryLbl = TextView(activity).apply { textSize = 13.4f; setTypeface(null, Typeface.BOLD); setTextColor(Color.parseColor("#0B0C10")) }
        val btnPrimary = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(8) }
            addView(ivPrimaryIcon); addView(tvPrimaryLbl)
        }
        springTap(btnPrimary, 0.95f)

        fun makeFooterMiniAction(iconKind: String, lbl: String): LinearLayout {
            val box = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                background = GradientDrawable().apply { cornerRadius = dp(15).toFloat(); setColor(Color.parseColor("#191D2B")); setStroke(dp(1), Color.parseColor("#2AFFFFFF")) }
                setPadding(dp(12), dp(11), dp(12), dp(11))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(46))
                addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(5) }
                    setImageDrawable(RoomGlyph(iconKind, Color.WHITE))
                })
                addView(TextView(activity).apply { text = lbl; setTextColor(Color.WHITE); textSize = 11.5f; setTypeface(null, Typeface.BOLD) })
            }
            springTap(box, 0.92f)
            return box
        }
        val btnSaveHd = makeFooterMiniAction("download", "Save").apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(7) }
        val btnCopyLnk = makeFooterMiniAction("link", "Link")
        footerBar.addView(btnPrimary); footerBar.addView(btnSaveHd); footerBar.addView(btnCopyLnk)
        rootCard.addView(footerBar)

        fun currentAccentColor(): Int {
            val th = if (themeIdx == 0 && cachedCoverBmp != null) extractAlbumAuraPalette(cachedCoverBmp) else STORY_THEMES[themeIdx.coerceIn(0, STORY_THEMES.lastIndex)]
            return Color.parseColor(th.accentHex)
        }

        fun scheduleLivePosterPreview(immediate: Boolean = false) {
            saveLastStudioCardPrefs(
                activity,
                StudioCardPrefs(
                    templateIdx = templateIdx,
                    themeIdx = themeIdx,
                    textBgStyle = textBgStyle,
                    frameStyleIdx = frameStyleIdx,
                    artFilterIdx = artFilterIdx,
                    cardAspectSquare = cardAspectSquare,
                    showDots = showDots
                )
            )
            previewRenderTask?.let { mainHandler.removeCallbacks(it) }
            val ver = ++renderVersion
            val task = Runnable {
                val tIdx = templateIdx; val thIdx = themeIdx
                val fKey = fonts[fontIdx.coerceIn(0, fonts.lastIndex)].first
                val tcHex = STORY_TEXT_COLORS[textColorIdx].first
                val stK = STORY_STICKERS[stickerIdx].first
                val stP = stickerPos; val stSm = stickerSizeMode
                val tsM = textSizeMode; val tbS = textBgStyle; val tTilt = textTiltDeg
                val afI = artFilterIdx; val frI = frameStyleIdx; val dotsOn = showDots
                val capNow = customCaption
                val isStoryAsp = isStoryMode || !cardAspectSquare
                val showQr = !isStoryMode
                val cStart = clipStartMs
                val codeUse = cachedShareCode.ifBlank { previewCode }
                val qrUse = buildSongQrUrl(codeUse)
                val txF = textXFrac; val tyF = textYFrac
                val sxF = stickerXFrac; val syF = stickerYFrac

                posterExec.execute {
                    if (cachedCoverBmp == null) {
                        val cachedPath = NovaMusicEngine.getCachedArtPath(activity, track)
                        cachedCoverBmp = loadCoverBitmapBlocking(activity, cachedPath, track.artworkUrl.orEmpty())
                    }
                    val bmp = renderProSongCardBitmap(
                        ctx = activity,
                        track = track,
                        coverArt = cachedCoverBmp,
                        caption = capNow,
                        templateIdx = tIdx,
                        themeIndex = thIdx,
                        fontKey = fKey,
                        textColorHex = tcHex,
                        stickerKind = stK,
                        stickerPos = stP,
                        textSizeMode = tsM,
                        senderName = senderName,
                        shareCode = codeUse,
                        qrUrl = qrUse,
                        clipStartMs = cStart,
                        clipDurationMs = clipDurationMs,
                        showQrDock = showQr,
                        isStoryAspect = isStoryAsp,
                        renderScale = 0.48f,
                        textXFrac = txF,
                        textYFrac = tyF,
                        stickerXFrac = sxF,
                        stickerYFrac = syF,
                        textBgStyle = tbS,
                        textTiltDeg = tTilt,
                        artFilterIdx = afI,
                        frameStyleIdx = frI,
                        stickerSizeMode = stSm,
                        showDots = dotsOn
                    )
                    mainHandler.post {
                        if (ver == renderVersion && dlg.isShowing && !activity.isFinishing && !activity.isDestroyed) {
                            ivLivePoster.setImageBitmap(bmp)
                            pbStage.visibility = View.GONE
                        }
                    }
                }
            }
            previewRenderTask = task
            mainHandler.postDelayed(task, if (immediate) 15L else 65L)
        }

        fun computeDisplayedPosterRect(): RectF {
            val vw = ivLivePoster.width.toFloat().coerceAtLeast(1f)
            val vh = ivLivePoster.height.toFloat().coerceAtLeast(1f)
            val isSq = !isStoryMode && cardAspectSquare
            val aspect = if (isSq) 1f else (1080f / 1920f)
            val dispW: Float
            val dispH: Float
            if (vw / vh > aspect) {
                dispH = vh; dispW = vh * aspect
            } else {
                dispW = vw; dispH = vw / aspect
            }
            val left = (vw - dispW) / 2f + previewBox.paddingLeft
            val top = (vh - dispH) / 2f + previewBox.paddingTop
            return RectF(left, top, left + dispW, top + dispH)
        }

        previewBox.setOnTouchListener { v, ev ->
            val rect = computeDisplayedPosterRect()
            val normX = ((ev.x - rect.left) / rect.width().coerceAtLeast(1f)).coerceIn(0.10f, 0.90f)
            val normY = ((ev.y - rect.top) / rect.height().coerceAtLeast(1f)).coerceIn(0.08f, 0.90f)
            val snappedX = if (kotlin.math.abs(normX - 0.50f) < 0.04f) 0.50f else normX

            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    if (dragTarget == 0 && customCaption.isBlank()) {
                        customCaption = "${track.title} - ${track.artist}"
                    }
                    if (dragTarget == 1 && stickerIdx == 0) {
                        stickerIdx = 1
                    }
                    dragGhostPill.text = if (dragTarget == 0) customCaption.take(22) else STORY_STICKERS[stickerIdx].second
                    dragGhostPill.visibility = View.VISIBLE
                    val px = rect.left + snappedX * rect.width()
                    val py = rect.top + normY * rect.height()
                    dragGhostPill.translationX = (px - dragGhostPill.width / 2f).coerceIn(dp(6).toFloat(), (previewBox.width - dp(80)).toFloat())
                    dragGhostPill.translationY = (py - dragGhostPill.height / 2f).coerceIn(dp(6).toFloat(), (previewBox.height - dp(32)).toFloat())
                    snapGuideLine.visibility = if (snappedX == 0.50f) View.VISIBLE else View.GONE
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val px = rect.left + snappedX * rect.width()
                    val py = rect.top + normY * rect.height()
                    dragGhostPill.translationX = (px - dragGhostPill.width / 2f).coerceIn(dp(6).toFloat(), (previewBox.width - dragGhostPill.width - dp(6)).coerceAtLeast(dp(6)).toFloat())
                    dragGhostPill.translationY = (py - dragGhostPill.height / 2f).coerceIn(dp(6).toFloat(), (previewBox.height - dragGhostPill.height - dp(6)).coerceAtLeast(dp(6)).toFloat())
                    snapGuideLine.visibility = if (snappedX == 0.50f) View.VISIBLE else View.GONE
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                    dragGhostPill.visibility = View.GONE
                    snapGuideLine.visibility = View.GONE
                    if (dragTarget == 0) {
                        textXFrac = snappedX
                        textYFrac = normY
                    } else {
                        stickerXFrac = snappedX
                        stickerYFrac = normY
                    }
                    scheduleLivePosterPreview(immediate = true)
                    true
                }
                else -> false
            }
        }

        fun syncChromeBars() {
            val acc = currentAccentColor()
            val darkInk = Color.parseColor("#0B0C10")

            tvStudioTitle.text = if (isStoryMode) "Story Studio" else "Share Card Studio"
            tvStudioSub.text = if (isStoryMode) {
                "${NovaPremiumSystem.getStoryQuotaLabel(activity)}  •  15s clip from ${formatClipTimeMs(clipStartMs)}"
            } else {
                "${STUDIO_TEMPLATES[templateIdx]}  •  HD ${if (cardAspectSquare) "1:1" else "9:16"} Poster + Short QR"
            }

            segStory.background = if (isStoryMode) GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(acc) } else null
            tvSegStory.setTextColor(if (isStoryMode) darkInk else Color.parseColor("#CBD5E1"))
            ivSegStory.setImageDrawable(RoomGlyph("sparkle", if (isStoryMode) darkInk else Color.parseColor("#9DA3B4")))

            segShare.background = if (!isStoryMode) GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(acc) } else null
            tvSegShare.setTextColor(if (!isStoryMode) darkInk else Color.parseColor("#CBD5E1"))
            ivSegShare.setImageDrawable(RoomGlyph("share", if (!isStoryMode) darkInk else Color.parseColor("#9DA3B4")))

            ratioPill.visibility = if (isStoryMode) View.GONE else View.VISIBLE
            ratioPill.text = if (cardAspectSquare) "1:1 Square" else "9:16 Story"

            val dt0 = dragTarget == 0
            btnDragText.background = if (dt0) GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(acc) } else null
            tvDragT.setTextColor(if (dt0) darkInk else Color.parseColor("#CBD5E1"))
            ivDragT.setImageDrawable(RoomGlyph("move", if (dt0) darkInk else Color.parseColor("#9DA3B4")))

            btnDragSticker.background = if (!dt0) GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(acc) } else null
            tvDragS.setTextColor(if (!dt0) darkInk else Color.parseColor("#CBD5E1"))
            ivDragS.setImageDrawable(RoomGlyph("move", if (!dt0) darkInk else Color.parseColor("#9DA3B4")))

            dockTabs.forEachIndexed { idx, ref ->
                val sel = idx == activeToolTab
                ref.slot.background = if (sel) GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.argb(40, Color.red(acc), Color.green(acc), Color.blue(acc)))
                    setStroke(dp(1), Color.argb(120, Color.red(acc), Color.green(acc), Color.blue(acc)))
                } else null
                ref.icon.setImageDrawable(RoomGlyph(ref.glyphKind, if (sel) acc else Color.parseColor("#9DA3B4")))
                ref.label.setTextColor(if (sel) Color.WHITE else Color.parseColor("#8D96AA"))
            }

            btnPrimary.background = GradientDrawable().apply { cornerRadius = dp(15).toFloat(); setColor(acc) }
            ivPrimaryIcon.setImageDrawable(RoomGlyph(if (isStoryMode) "sparkle" else "share", darkInk))
            tvPrimaryLbl.text = if (isStoryMode) "Post 24H Story (${formatClipTimeMs(clipStartMs)})" else "Share HD Card"
        }

        fun addSectionHint(title: String, hint: String) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
            }
            row.addView(TextView(activity).apply {
                text = title; setTextColor(Color.WHITE); textSize = 11.8f; setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            if (hint.isNotBlank()) {
                row.addView(TextView(activity).apply {
                    text = hint; setTextColor(Color.parseColor("#8D96AA")); textSize = 10f
                })
            }
            panelCol.addView(row)
        }

        fun renderActiveToolPanel() {
            panelCol.removeAllViews()
            val acc = currentAccentColor()
            val darkInk = Color.parseColor("#0B0C10")

            when (activeToolTab) {
                0 -> {
                    addSectionHint("Card Layout", "5 studio designs")
                    val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                    val tplDesc = listOf("Ticket + QR", "3D Vinyl", "Film Frame", "iOS Player", "Mag Cover")
                    STUDIO_TEMPLATES.forEachIndexed { idx, name ->
                        val sel = idx == templateIdx
                        val card = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                            background = GradientDrawable().apply {
                                cornerRadius = dp(14).toFloat()
                                setColor(if (sel) Color.argb(46, Color.red(acc), Color.green(acc), Color.blue(acc)) else Color.parseColor("#181C29"))
                                setStroke(dp(if (sel) 2 else 1), if (sel) acc else Color.parseColor("#22FFFFFF"))
                            }
                            setPadding(dp(12), dp(10), dp(12), dp(10))
                            layoutParams = LinearLayout.LayoutParams(dp(104), ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(7) }
                            setOnClickListener {
                                templateIdx = idx
                                renderActiveToolPanel(); syncChromeBars(); scheduleLivePosterPreview(immediate = true)
                            }
                        }
                        springTap(card, 0.94f)
                        card.addView(TextView(activity).apply { text = name; setTextColor(if (sel) acc else Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER })
                        card.addView(TextView(activity).apply { text = tplDesc[idx]; setTextColor(Color.parseColor("#8D96AA")); textSize = 9.6f; gravity = Gravity.CENTER; setPadding(0, dp(2), 0, 0) })
                        row.addView(card)
                    }
                    panelCol.addView(HorizontalScrollView(activity).apply {
                        isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(11) }
                        addView(row)
                    })

                    addSectionHint("Outer Card Frame", "Border finish")
                    val fRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                    STUDIO_FRAME_STYLES.forEachIndexed { idx, lbl ->
                        val sel = idx == frameStyleIdx
                        val pill = TextView(activity).apply {
                            text = lbl; textSize = 11.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                            setTextColor(if (sel) darkInk else Color.WHITE)
                            background = GradientDrawable().apply {
                                cornerRadius = dp(11).toFloat()
                                setColor(if (sel) acc else Color.parseColor("#181C29"))
                                if (!sel) setStroke(dp(1), Color.parseColor("#22FFFFFF"))
                            }
                            setPadding(dp(8), dp(8), dp(8), dp(8))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (idx < STUDIO_FRAME_STYLES.lastIndex) marginEnd = dp(6) }
                            setOnClickListener { frameStyleIdx = idx; renderActiveToolPanel(); scheduleLivePosterPreview(immediate = true) }
                        }
                        springTap(pill, 0.93f)
                        fRow.addView(pill)
                    }
                    panelCol.addView(fRow)
                }

                1 -> {
                    val clipHead = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
                    }
                    val clipCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                    clipCol.addView(TextView(activity).apply { text = "15s Song Clip"; setTextColor(Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD) })
                    val tvClipRange = TextView(activity).apply {
                        text = "${formatClipTimeMs(clipStartMs)} to ${formatClipTimeMs(clipStartMs + clipDurationMs)}"
                        setTextColor(acc); textSize = 11f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                    }
                    clipCol.addView(tvClipRange)

                    val btnAutoHook = TextView(activity).apply {
                        text = "Best Hook"; setTextColor(darkInk); textSize = 10.6f; setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(acc) }
                        setPadding(dp(10), dp(6), dp(10), dp(6))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                        setOnClickListener {
                            val (bestMs, bestLine) = detectBestHookFromLyrics(syncedLyricLines, totalDurMs.toLong())
                            clipStartMs = bestMs
                            if (bestLine.isNotBlank()) customCaption = bestLine
                            renderActiveToolPanel(); syncChromeBars(); scheduleLivePosterPreview(immediate = true)
                            Toast.makeText(activity, "Best hook set at ${formatClipTimeMs(bestMs)}", Toast.LENGTH_SHORT).show()
                        }
                    }
                    val btnPreviewClip = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                        background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(Color.parseColor("#22FFFFFF")); setStroke(dp(1), Color.parseColor("#38FFFFFF")) }
                        setPadding(dp(10), dp(6), dp(10), dp(6))
                        addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginEnd = dp(4) }
                            setImageDrawable(RoomGlyph("play", Color.WHITE))
                        })
                        addView(TextView(activity).apply { text = "Listen"; setTextColor(Color.WHITE); textSize = 10.6f; setTypeface(null, Typeface.BOLD) })
                        setOnClickListener {
                            val targetMs = clipStartMs
                            if (NovaMusicEngine.currentTrack?.id == track.id) {
                                NovaMusicEngine.seekTo(targetMs)
                                if (!NovaMusicEngine.isPlaying) NovaMusicEngine.togglePlayPause(activity)
                            } else {
                                val q = "${track.title} ${track.artist}".trim()
                                NovaMusicEngine.searchOnlineJioSaavnPaged(activity, q, 1) { res ->
                                    val match = res.firstOrNull { it.id == track.id } ?: res.firstOrNull()
                                    if (match != null) {
                                        NovaMusicEngine.playFromQueue(activity, listOf(match), 0)
                                        mainHandler.postDelayed({ NovaMusicEngine.seekTo(targetMs) }, 750L)
                                    }
                                }
                            }
                            Toast.makeText(activity, "Playing clip from ${formatClipTimeMs(targetMs)}", Toast.LENGTH_SHORT).show()
                        }
                    }
                    springTap(btnAutoHook, 0.92f); springTap(btnPreviewClip, 0.92f)
                    clipHead.addView(clipCol); clipHead.addView(btnAutoHook); clipHead.addView(btnPreviewClip)
                    panelCol.addView(clipHead)

                    val maxStart = (totalDurMs - clipDurationMs).coerceAtLeast(15_000)
                    panelCol.addView(SeekBar(activity).apply {
                        max = maxStart; progress = clipStartMs.coerceIn(0, maxStart)
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                                if (fromUser) {
                                    clipStartMs = p
                                    tvClipRange.text = "${formatClipTimeMs(p)} to ${formatClipTimeMs(p + clipDurationMs)}"
                                    syncChromeBars()
                                }
                            }
                            override fun onStartTrackingTouch(s: SeekBar?) {}
                            override fun onStopTrackingTouch(s: SeekBar?) { scheduleLivePosterPreview(immediate = false) }
                        })
                    })

                    addSectionHint(
                        "Synced Lyrics",
                        if (!lyricsLoaded) "Loading..." else if (syncedLyricLines.isEmpty()) "Use slider above" else "Tap line to quote + sync"
                    )
                    if (syncedLyricLines.isNotEmpty()) {
                        val vocalLines = syncedLyricLines.filter { it.text.trim().length >= 8 && it.timeMs >= 8_000 }.take(18)
                        for (ln in vocalLines) {
                            val sel = customCaption == ln.text.trim()
                            val lineRow = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                                background = GradientDrawable().apply {
                                    cornerRadius = dp(12).toFloat()
                                    setColor(if (sel) Color.argb(44, Color.red(acc), Color.green(acc), Color.blue(acc)) else Color.parseColor("#181C29"))
                                    setStroke(dp(1), if (sel) acc else Color.parseColor("#1CFFFFFF"))
                                }
                                setPadding(dp(10), dp(8), dp(10), dp(8))
                                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(5) }
                                setOnClickListener {
                                    customCaption = ln.text.trim()
                                    clipStartMs = ln.timeMs
                                    renderActiveToolPanel(); syncChromeBars(); scheduleLivePosterPreview(immediate = true)
                                }
                            }
                            springTap(lineRow, 0.96f)
                            lineRow.addView(TextView(activity).apply {
                                text = formatClipTimeMs(ln.timeMs)
                                setTextColor(acc); textSize = 10.2f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                                layoutParams = LinearLayout.LayoutParams(dp(42), ViewGroup.LayoutParams.WRAP_CONTENT)
                            })
                            lineRow.addView(TextView(activity).apply {
                                text = ln.text.trim(); setTextColor(Color.WHITE); textSize = 12f
                                setTypeface(null, if (sel) Typeface.BOLD else Typeface.NORMAL)
                                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            })
                            panelCol.addView(lineRow)
                        }
                    }
                }

                2 -> {
                    val capRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#181C29")); setStroke(dp(1), Color.parseColor("#2AFFFFFF")) }
                        setPadding(dp(11), dp(2), dp(6), dp(2))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)).apply { bottomMargin = dp(9) }
                    }
                    val etCap = EditText(activity).apply {
                        hint = "Type quote or lyric (drag on card to place)"
                        setText(customCaption)
                        setHintTextColor(Color.parseColor("#7D8597")); setTextColor(Color.WHITE); textSize = 12.6f; setSingleLine(true)
                        background = null
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                        addTextChangedListener(object : TextWatcher {
                            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                                customCaption = s?.toString()?.trim().orEmpty()
                                scheduleLivePosterPreview(immediate = false)
                            }
                            override fun afterTextChanged(s: Editable?) {}
                        })
                    }
                    val btnClearCap = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#20FFFFFF")) }
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER)
                            setImageDrawable(RoomGlyph("close", Color.WHITE))
                        })
                        setOnClickListener { etCap.setText("") }
                    }
                    capRow.addView(etCap); capRow.addView(btnClearCap)
                    panelCol.addView(capRow)

                    addSectionHint("Text Background", "Choose No Box for clean text")
                    val boxRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                    STUDIO_TEXT_BOXES.forEachIndexed { bIdx, bLbl ->
                        val sel = bIdx == textBgStyle
                        val pill = TextView(activity).apply {
                            text = bLbl; textSize = 11f; setTypeface(null, Typeface.BOLD)
                            setTextColor(if (sel) darkInk else Color.WHITE)
                            background = GradientDrawable().apply {
                                cornerRadius = dp(11).toFloat()
                                setColor(if (sel) acc else Color.parseColor("#181C29"))
                                if (!sel) setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                            }
                            setPadding(dp(11), dp(7), dp(11), dp(7))
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                            setOnClickListener { textBgStyle = bIdx; renderActiveToolPanel(); scheduleLivePosterPreview(immediate = true) }
                        }
                        springTap(pill, 0.93f)
                        boxRow.addView(pill)
                    }
                    panelCol.addView(HorizontalScrollView(activity).apply {
                        isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(9) }
                        addView(boxRow)
                    })

                    addSectionHint("Font Style", "${fonts.size} loaded")
                    val fontRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                    fonts.forEachIndexed { idx, (keyAndName, tf) ->
                        val sel = idx == fontIdx
                        val pill = TextView(activity).apply {
                            text = keyAndName.substringAfter('|', "Font"); textSize = 11.4f; typeface = tf
                            setTextColor(if (sel) darkInk else Color.WHITE)
                            background = GradientDrawable().apply {
                                cornerRadius = dp(11).toFloat()
                                setColor(if (sel) acc else Color.parseColor("#181C29"))
                                if (!sel) setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                            }
                            setPadding(dp(11), dp(6), dp(11), dp(6))
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                            setOnClickListener { fontIdx = idx; renderActiveToolPanel(); scheduleLivePosterPreview(immediate = true) }
                        }
                        springTap(pill, 0.93f)
                        fontRow.addView(pill)
                    }
                    panelCol.addView(HorizontalScrollView(activity).apply {
                        isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(9) }
                        addView(fontRow)
                    })

                    val scRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                    listOf("S", "M", "L").forEachIndexed { sIdx, sLbl ->
                        val sel = sIdx == textSizeMode
                        scRow.addView(TextView(activity).apply {
                            text = sLbl; textSize = 10.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                            setTextColor(if (sel) darkInk else Color.WHITE)
                            background = GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(if (sel) acc else Color.parseColor("#181C29")) }
                            layoutParams = LinearLayout.LayoutParams(dp(28), dp(26)).apply { marginEnd = dp(5) }
                            setOnClickListener { textSizeMode = sIdx; renderActiveToolPanel(); scheduleLivePosterPreview(immediate = true) }
                        })
                    }
                    scRow.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(dp(6), 1) })
                    STORY_TEXT_COLORS.forEachIndexed { idx, pair ->
                        val sel = idx == textColorIdx
                        val cHex = Color.parseColor(pair.first)
                        scRow.addView(FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply { marginEnd = dp(7) }
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL; setColor(cHex)
                                setStroke(dp(if (sel) 3 else 1), if (sel) acc else Color.parseColor("#44FFFFFF"))
                            }
                            setOnClickListener { textColorIdx = idx; renderActiveToolPanel(); scheduleLivePosterPreview(immediate = true) }
                        })
                    }
                    scRow.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(dp(6), 1) })
                    STUDIO_TEXT_TILTS.forEach { deg ->
                        val sel = kotlin.math.abs(textTiltDeg - deg) < 0.5f
                        scRow.addView(TextView(activity).apply {
                            text = "${deg.toInt()}°"; textSize = 10f; setTypeface(null, Typeface.BOLD)
                            setTextColor(if (sel) darkInk else Color.parseColor("#CBD5E1"))
                            background = GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(if (sel) acc else Color.parseColor("#181C29")) }
                            setPadding(dp(8), dp(5), dp(8), dp(5))
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(4) }
                            setOnClickListener { textTiltDeg = deg; renderActiveToolPanel(); scheduleLivePosterPreview(immediate = true) }
                        })
                    }
                    panelCol.addView(HorizontalScrollView(activity).apply {
                        isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
                        addView(scRow)
                    })
                }

                3 -> {
                    addSectionHint("Color Theme", "Auto Aura matches song art")
                    val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                    STORY_THEMES.forEachIndexed { idx, spec ->
                        val sel = idx == themeIdx
                        val chipCol = if (idx == 0 && cachedCoverBmp != null) Color.parseColor(extractAlbumAuraPalette(cachedCoverBmp).accentHex) else Color.parseColor(spec.accentHex)
                        val pill = TextView(activity).apply {
                            text = spec.name; textSize = 11.2f; setTypeface(null, Typeface.BOLD)
                            setTextColor(if (sel) darkInk else Color.WHITE)
                            background = GradientDrawable().apply {
                                cornerRadius = dp(12).toFloat()
                                setColor(if (sel) chipCol else Color.parseColor("#181C29"))
                                if (!sel) setStroke(dp(1), Color.argb(100, Color.red(chipCol), Color.green(chipCol), Color.blue(chipCol)))
                            }
                            setPadding(dp(12), dp(8), dp(12), dp(8))
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(7) }
                            setOnClickListener { themeIdx = idx; renderActiveToolPanel(); syncChromeBars(); scheduleLivePosterPreview(immediate = true) }
                        }
                        springTap(pill, 0.93f)
                        row.addView(pill)
                    }
                    panelCol.addView(HorizontalScrollView(activity).apply {
                        isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
                        addView(row)
                    })

                    addSectionHint("Cover Filter & Texture", "Photo mood")
                    val fxRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                    STUDIO_ART_FILTERS.forEachIndexed { idx, fName ->
                        val sel = idx == artFilterIdx
                        val pill = TextView(activity).apply {
                            text = fName; textSize = 11f; setTypeface(null, Typeface.BOLD)
                            setTextColor(if (sel) darkInk else Color.WHITE)
                            background = GradientDrawable().apply {
                                cornerRadius = dp(11).toFloat()
                                setColor(if (sel) acc else Color.parseColor("#181C29"))
                                if (!sel) setStroke(dp(1), Color.parseColor("#22FFFFFF"))
                            }
                            setPadding(dp(11), dp(7), dp(11), dp(7))
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                            setOnClickListener { artFilterIdx = idx; renderActiveToolPanel(); scheduleLivePosterPreview(immediate = true) }
                        }
                        springTap(pill, 0.93f)
                        fxRow.addView(pill)
                    }
                    val dotBtn = TextView(activity).apply {
                        text = if (showDots) "Dots: ON" else "Dots: OFF"
                        textSize = 11f; setTypeface(null, Typeface.BOLD)
                        setTextColor(if (showDots) acc else Color.parseColor("#9DA3B4"))
                        background = GradientDrawable().apply {
                            cornerRadius = dp(11).toFloat(); setColor(Color.parseColor("#181C29"))
                            setStroke(dp(1), if (showDots) acc else Color.parseColor("#24FFFFFF"))
                        }
                        setPadding(dp(11), dp(7), dp(11), dp(7))
                        setOnClickListener { showDots = !showDots; renderActiveToolPanel(); scheduleLivePosterPreview(immediate = true) }
                    }
                    springTap(dotBtn, 0.93f)
                    fxRow.addView(dotBtn)
                    panelCol.addView(HorizontalScrollView(activity).apply {
                        isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
                        addView(fxRow)
                    })
                }

                4 -> {
                    addSectionHint("Sticker Badge", "Pick & drag anywhere on card")
                    val sRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                    STORY_STICKERS.forEachIndexed { idx, (code, label) ->
                        val sel = idx == stickerIdx
                        val box = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                            background = GradientDrawable().apply {
                                cornerRadius = dp(12).toFloat()
                                setColor(if (sel) Color.argb(54, Color.red(acc), Color.green(acc), Color.blue(acc)) else Color.parseColor("#181C29"))
                                setStroke(dp(1), if (sel) acc else Color.parseColor("#22FFFFFF"))
                            }
                            setPadding(dp(10), dp(7), dp(11), dp(7))
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                            if (code.isNotBlank()) {
                                addView(ImageView(activity).apply {
                                    layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(5) }
                                    setImageDrawable(RoomGlyph(code, if (sel) acc else Color.WHITE))
                                })
                            }
                            addView(TextView(activity).apply { text = label; setTextColor(Color.WHITE); textSize = 11f; setTypeface(null, Typeface.BOLD) })
                            setOnClickListener {
                                stickerIdx = idx
                                if (idx > 0) dragTarget = 1
                                syncChromeBars(); renderActiveToolPanel(); scheduleLivePosterPreview(immediate = true)
                            }
                        }
                        springTap(box, 0.93f)
                        sRow.addView(box)
                    }
                    panelCol.addView(HorizontalScrollView(activity).apply {
                        isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(9) }
                        addView(sRow)
                    })

                    val szPosRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                    listOf("S", "M", "L").forEachIndexed { sIdx, sLbl ->
                        val sel = sIdx == stickerSizeMode
                        szPosRow.addView(TextView(activity).apply {
                            text = sLbl; textSize = 10.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                            setTextColor(if (sel) darkInk else Color.WHITE)
                            background = GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(if (sel) acc else Color.parseColor("#181C29")) }
                            layoutParams = LinearLayout.LayoutParams(dp(30), dp(28)).apply { marginEnd = dp(5) }
                            setOnClickListener { stickerSizeMode = sIdx; renderActiveToolPanel(); scheduleLivePosterPreview(immediate = true) }
                        })
                    }
                    listOf("Top R", "Top L", "Cover").forEachIndexed { pIdx, pLbl ->
                        val sel = stickerXFrac < 0f && pIdx == stickerPos
                        szPosRow.addView(TextView(activity).apply {
                            text = pLbl; textSize = 10.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                            setTextColor(if (sel) darkInk else Color.WHITE)
                            background = GradientDrawable().apply {
                                cornerRadius = dp(10).toFloat()
                                setColor(if (sel) acc else Color.parseColor("#181C29"))
                                if (!sel) setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                            }
                            setPadding(dp(9), dp(7), dp(9), dp(7))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(5) }
                            setOnClickListener {
                                stickerXFrac = -1f; stickerYFrac = -1f; stickerPos = pIdx
                                renderActiveToolPanel(); scheduleLivePosterPreview(immediate = true)
                            }
                        })
                    }
                    panelCol.addView(szPosRow)
                }
            }
        }

        segStory.setOnClickListener { isStoryMode = true; syncChromeBars(); scheduleLivePosterPreview(immediate = true) }
        segShare.setOnClickListener { isStoryMode = false; syncChromeBars(); scheduleLivePosterPreview(immediate = true) }
        ratioPill.setOnClickListener { cardAspectSquare = !cardAspectSquare; syncChromeBars(); scheduleLivePosterPreview(immediate = true) }
        btnDragText.setOnClickListener { dragTarget = 0; syncChromeBars() }
        btnDragSticker.setOnClickListener { dragTarget = 1; syncChromeBars() }
        btnResetPos.setOnClickListener {
            textXFrac = -1f; textYFrac = -1f; stickerXFrac = -1f; stickerYFrac = -1f; textTiltDeg = 0f
            scheduleLivePosterPreview(immediate = true)
            Toast.makeText(activity, "Positions reset", Toast.LENGTH_SHORT).show()
        }
        dockTabs.forEachIndexed { idx, ref ->
            ref.slot.setOnClickListener {
                activeToolTab = idx
                if (idx == 2) dragTarget = 0
                else if (idx == 4) dragTarget = 1
                syncChromeBars()
                renderActiveToolPanel()
            }
        }

        fun ensurePublishedSongCode(onReady: (String, String, String) -> Unit) {
            if (cachedShareCode.isNotBlank()) { onReady(cachedShareCode, cachedQrUrl, cachedRichUrl); return }
            publishSharedSongToCloud(activity, track, senderName) { code, qr, rich ->
                cachedShareCode = code; cachedQrUrl = qr; cachedRichUrl = rich; previewCode = code
                onReady(code, qr, rich)
            }
        }

        fun renderFullHdExport(isStoryAspect: Boolean, onBitmapReady: (Bitmap, String, String) -> Unit) {
            Toast.makeText(activity, "Exporting 1080p HD Card...", Toast.LENGTH_SHORT).show()
            val tIdx = templateIdx; val thIdx = themeIdx
            val fKey = fonts[fontIdx.coerceIn(0, fonts.lastIndex)].first
            val tcHex = STORY_TEXT_COLORS[textColorIdx].first
            val stK = STORY_STICKERS[stickerIdx].first
            val stP = stickerPos; val stSm = stickerSizeMode
            val tsM = textSizeMode; val tbS = textBgStyle; val tTilt = textTiltDeg
            val afI = artFilterIdx; val frI = frameStyleIdx; val dotsOn = showDots
            val capNow = customCaption; val cStart = clipStartMs
            val txF = textXFrac; val tyF = textYFrac; val sxF = stickerXFrac; val syF = stickerYFrac

            ensurePublishedSongCode { code, qrUrl, shortUrl ->
                posterExec.execute {
                    if (cachedCoverBmp == null) {
                        val cachedPath = NovaMusicEngine.getCachedArtPath(activity, track)
                        cachedCoverBmp = loadCoverBitmapBlocking(activity, cachedPath, track.artworkUrl.orEmpty())
                    }
                    val rendered = renderProSongCardBitmap(
                        ctx = activity,
                        track = track,
                        coverArt = cachedCoverBmp,
                        caption = capNow,
                        templateIdx = tIdx,
                        themeIndex = thIdx,
                        fontKey = fKey,
                        textColorHex = tcHex,
                        stickerKind = stK,
                        stickerPos = stP,
                        textSizeMode = tsM,
                        senderName = senderName,
                        shareCode = code,
                        qrUrl = qrUrl,
                        clipStartMs = cStart,
                        clipDurationMs = clipDurationMs,
                        showQrDock = true,
                        isStoryAspect = isStoryAspect,
                        renderScale = 1.0f,
                        textXFrac = txF,
                        textYFrac = tyF,
                        stickerXFrac = sxF,
                        stickerYFrac = syF,
                        textBgStyle = tbS,
                        textTiltDeg = tTilt,
                        artFilterIdx = afI,
                        frameStyleIdx = frI,
                        stickerSizeMode = stSm,
                        showDots = dotsOn
                    )
                    mainHandler.post {
                        if (!activity.isFinishing && !activity.isDestroyed) onBitmapReady(rendered, code, shortUrl)
                    }
                }
            }
        }

        btnPrimary.setOnClickListener {
            if (isStoryMode) {
                val (allowed, msg) = NovaPremiumSystem.canPostStoryToday(activity)
                if (!allowed) {
                    NovaPremiumSystem.showUpgradePromptDialog(activity, "Daily Music Story Limit", msg, NovaPremiumSystem.TIER_PRO) {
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
                    stickerKind = STORY_STICKERS[stickerIdx].first,
                    templateIdx = templateIdx,
                    clipStartMs = clipStartMs,
                    clipDurationMs = clipDurationMs,
                    textSizeMode = textSizeMode,
                    stickerPos = stickerPos,
                    textXFrac = textXFrac,
                    textYFrac = textYFrac,
                    stickerXFrac = stickerXFrac,
                    stickerYFrac = stickerYFrac,
                    textBgStyle = textBgStyle,
                    textTiltDeg = textTiltDeg,
                    artFilterIdx = artFilterIdx,
                    frameStyleIdx = frameStyleIdx,
                    stickerSizeMode = stickerSizeMode,
                    showDots = showDots
                ) { ok, resMsg, _ ->
                    Toast.makeText(activity, resMsg, Toast.LENGTH_LONG).show()
                    if (ok) { onStoryPosted?.invoke(); dlg.dismiss() }
                }
            } else {
                renderFullHdExport(isStoryAspect = !cardAspectSquare) { bmp, code, shortUrl ->
                    val uri = savePosterToGallery(activity, bmp, "Song_$code")
                    val txt = formatSongShareText(track, shortUrl)
                    try {
                        if (uri != null) {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri); putExtra(Intent.EXTRA_TEXT, txt)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            activity.startActivity(Intent.createChooser(share, "Share HD Song Card"))
                        } else {
                            activity.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"; putExtra(Intent.EXTRA_TEXT, txt)
                            }, "Share Song"))
                        }
                    } catch (_: Throwable) {
                        Toast.makeText(activity, "HD Card saved! Short link ready.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        btnSaveHd.setOnClickListener {
            renderFullHdExport(isStoryAspect = (isStoryMode || !cardAspectSquare)) { bmp, code, _ ->
                val u = savePosterToGallery(activity, bmp, "Song_$code")
                Toast.makeText(activity, if (u != null) "1080p HD Card saved to Gallery!" else "Save failed", Toast.LENGTH_SHORT).show()
            }
        }

        btnCopyLnk.setOnClickListener {
            ensurePublishedSongCode { _, _, shortUrl ->
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("NovaMusic Song Link", shortUrl))
                Toast.makeText(activity, "Copied: $shortUrl", Toast.LENGTH_SHORT).show()
            }
        }

        NovaSpotifyTasteEngine.fetchSyncedLyricsForTrack(track.title, track.artist, totalDurMs / 1000) { payload ->
            lyricsLoaded = true
            syncedLyricLines = payload?.synced.orEmpty()
            val (bestMs, bestLine) = detectBestHookFromLyrics(syncedLyricLines, totalDurMs.toLong())
            clipStartMs = bestMs
            if (customCaption.isBlank() && bestLine.isNotBlank()) {
                customCaption = bestLine
            }
            if (dlg.isShowing && !activity.isFinishing && !activity.isDestroyed) {
                syncChromeBars()
                if (activeToolTab == 1) renderActiveToolPanel()
                scheduleLivePosterPreview(immediate = true)
            }
        }

        dlg.setOnDismissListener { previewRenderTask?.let { mainHandler.removeCallbacks(it) } }
        syncChromeBars()
        renderActiveToolPanel()
        dlg.setContentView(rootCard)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, normalSheetH)
            setDimAmount(0.76f)
        }
        dlg.show()
        rootCard.translationY = dp(260).toFloat()
        rootCard.alpha = 0f
        rootCard.animate().translationY(0f).alpha(1f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
        scheduleLivePosterPreview(immediate = true)
    }

    // ================= ZERO-CROP FULL-SCREEN 144Hz STORY VIEWER (FIT_CENTER STAGE BETWEEN HEADER & FOOTER!) =================

    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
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
        var pendingSeekTrackId = ""
        var pendingSeekMs = 0
        var hasAppliedHookSeek = false

        val hookSeekListener: (NovaTrack?, Boolean) -> Unit = { trk, playing ->
            if (playing && !hasAppliedHookSeek && pendingSeekMs > 2000 && trk != null &&
                (pendingSeekTrackId.isBlank() || trk.id == pendingSeekTrackId)
            ) {
                hasAppliedHookSeek = true
                val targetMs = pendingSeekMs
                mainHandler.postDelayed({
                    if (dlg.isShowing) NovaMusicEngine.seekTo(targetMs)
                }, 180L)
            }
        }
        NovaMusicEngine.addListener(hookSeekListener)

        val root = FrameLayout(activity).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#07080D"))
        }

        val mainCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setPadding(dp(14), dp(30), dp(14), dp(18))
        }

        // 1. Segmented Progress Bars (Cleanly ABOVE the card — zero overlap!)
        val segRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3)).apply { bottomMargin = dp(10) }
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
                pivotX = 0f; scaleX = 0f
            }
            seg.addView(fill); segFills.add(fill); segRow.addView(seg)
        }
        mainCol.addView(segRow)

        // 2. Author Header Row (Cleanly ABOVE the card — NEVER overlaps NOVAMUSIC masthead!)
        val headRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }
        val authorCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        val tvAuthorName = TextView(activity).apply { setTextColor(Color.WHITE); textSize = 15.5f; setTypeface(null, Typeface.BOLD) }
        val tvHookMeta = TextView(activity).apply { setTextColor(Color.parseColor("#CBD5E1")); textSize = 11f }
        authorCol.addView(tvAuthorName); authorCol.addView(tvHookMeta)
        val btnCloseViewer = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#2AFFFFFF")); setStroke(dp(1), Color.parseColor("#38FFFFFF")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                setImageDrawable(RoomGlyph("close", Color.WHITE))
            })
            setOnClickListener { dlg.dismiss() }
        }
        headRow.addView(authorCol); headRow.addView(btnCloseViewer)
        mainCol.addView(headRow)

        // 3. ZERO-CROP CENTER CARD STAGE (FIT_CENTER shows 100% of every 9:16 card with ZERO edge cut on ANY phone!)
        val cardStage = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                bottomMargin = dp(12)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(Color.parseColor("#0D1018"))
                setStroke(dp(1), Color.parseColor("#22FFFFFF"))
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val ivStoryPoster = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.FIT_CENTER
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(18).toFloat()) }
            }
            clipToOutline = true
        }
        val pbViewer = ProgressBar(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER)
        }
        cardStage.addView(ivStoryPoster)
        cardStage.addView(pbViewer)
        mainCol.addView(cardStage)

        // 4a. Friend Story Quick Emoji Reaction Bar (Visible ONLY on Friend's Stories!)
        val quickReactBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#24151A28"))
                setStroke(dp(1), Color.parseColor("#2EFFFFFF"))
            }
            setPadding(dp(8), dp(6), dp(8), dp(6))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            }
        }
        val storyQuickEmojis = listOf("❤️", "🔥", "😍", "😂", "👏", "🥺")
        val quickReactBtns = LinkedHashMap<String, TextView>()
        for (em in storyQuickEmojis) {
            val tvEm = TextView(activity).apply {
                text = em
                textSize = 20f
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(4), dp(4), dp(4))
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f)
            }
            quickReactBtns[em] = tvEm
            quickReactBar.addView(tvEm)
        }
        mainCol.addView(quickReactBar)

        // 4b. Bottom Controls (Cleanly BELOW the card — zero overlap!)
        val botRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val tvSeenCount = TextView(activity).apply {
            text = "0"
            setTextColor(Color.WHITE); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
        }
        val btnViewersPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#2E1E293B"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) }
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(6) }
                setImageDrawable(RoomGlyph("eye", Color.parseColor("#7DD3FC")))
            })
            addView(tvSeenCount)
        }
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
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#2AFFFFFF")); setStroke(dp(1), Color.parseColor("#44FFFFFF")) }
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
        botRow.addView(btnViewersPill); botRow.addView(btnPlayFull); botRow.addView(btnShareFromStory); botRow.addView(btnDeleteOwn)
        mainCol.addView(botRow)
        root.addView(mainCol)

        fun openStoryViewersSheet(stNow: MusicStoryItem) {
            storyAutoAdvance?.let { mainHandler.removeCallbacks(it) }
            segFills.getOrNull(curIdx)?.animate()?.cancel()
            val vDlg = Dialog(activity)
            vDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val sheet = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#FA151B2A"), Color.parseColor("#FC090D16"))
                ).apply {
                    val r = dp(24).toFloat()
                    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                    setStroke(dp(1), Color.parseColor("#4438BDF8"))
                }
                setPadding(dp(18), dp(12), dp(18), dp(22))
            }
            sheet.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12) }
                background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#55FFFFFF")) }
            })
            val freshStory = getActiveStoriesForUid(stNow.uid).firstOrNull { it.id == stNow.id } ?: stNow
            val viewersList = freshStory.viewers.filter { it.uid != myUid }
            val reactCount = viewersList.count { it.reaction.isNotBlank() }
            sheet.addView(TextView(activity).apply {
                text = "Seen by ${viewersList.size}" + if (reactCount > 0) "  •  $reactCount reaction${if (reactCount == 1) "" else "s"}" else ""
                setTextColor(Color.WHITE); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
                setPadding(0, 0, 0, dp(12))
            })
            if (viewersList.isEmpty()) {
                sheet.addView(TextView(activity).apply {
                    text = "No one has viewed this story yet."
                    setTextColor(Color.parseColor("#94A3B8")); textSize = 12.8f; gravity = Gravity.CENTER
                    setPadding(dp(10), dp(26), dp(10), dp(26))
                })
            } else {
                val scV = ScrollView(activity).apply {
                    isVerticalScrollBarEnabled = false
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(260).coerceAtMost(viewersList.size * dp(62) + dp(16)))
                }
                val colV = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                val nowMs = System.currentTimeMillis()
                for (vw in viewersList) {
                    val vRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#141B2B")); setStroke(dp(1), Color.parseColor("#1DFFFFFF"))
                        }
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
                    }
                    val avCircle = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) }
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#2563EB")) }
                        addView(TextView(activity).apply {
                            text = vw.name.firstOrNull()?.uppercaseChar()?.toString() ?: "F"
                            setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        })
                    }
                    val tCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    tCol.addView(TextView(activity).apply {
                        text = vw.name; setTextColor(Color.WHITE); textSize = 13.8f; setTypeface(null, Typeface.BOLD)
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    })
                    val minsAgo = ((nowMs - vw.viewedAtMs) / 60_000L).coerceAtLeast(0L)
                    val agoLbl = when {
                        vw.viewedAtMs <= 0L -> "Viewed"
                        minsAgo < 1L -> "Just now"
                        minsAgo < 60L -> "${minsAgo}m ago"
                        else -> "${minsAgo / 60L}h ago"
                    }
                    tCol.addView(TextView(activity).apply {
                        text = agoLbl; setTextColor(Color.parseColor("#94A3B8")); textSize = 11f
                    })
                    vRow.addView(avCircle); vRow.addView(tCol)
                    if (vw.reaction.isNotBlank()) {
                        vRow.addView(TextView(activity).apply {
                            text = vw.reaction; textSize = 20f; gravity = Gravity.CENTER
                            setPadding(dp(8), 0, dp(2), 0)
                        })
                    }
                    colV.addView(vRow)
                }
                scV.addView(colV)
                sheet.addView(scV)
            }
            vDlg.setContentView(sheet)
            vDlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setGravity(Gravity.BOTTOM)
                setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setDimAmount(0.62f)
            }
            vDlg.show()
        }

        fun showStoryAt(index: Int) {
            storyAutoAdvance?.let { mainHandler.removeCallbacks(it) }
            if (index !in stories.indices) {
                dlg.dismiss()
                return
            }
            curIdx = index
            val st = stories[index]
            markStorySeen(activity, st.id)
            if (st.uid != myUid) {
                recordStoryViewInCloud(activity, st)
            }

            val thBg = STORY_THEMES[st.themeIdx.coerceIn(0, STORY_THEMES.lastIndex)]
            root.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor(thBg.gradTopHex), Color.parseColor(thBg.gradBotHex), Color.parseColor("#06070B"))
            )

            val ageMins = ((System.currentTimeMillis() - st.createdAt) / 60_000L).coerceAtLeast(1L)
            val agoTxt = if (ageMins < 60L) "${ageMins}m ago" else "${ageMins / 60L}h ago"
            val hookMs = if (st.clipStartMs >= 8_000) st.clipStartMs else 28_000
            val durMs = st.clipDurationMs.coerceIn(12_000, 20_000)

            val isMyStory = (st.uid == myUid)
            tvAuthorName.text = st.authorName
            tvHookMeta.text = "$agoTxt  •  Best Hook @ ${formatClipTimeMs(hookMs)}"
            btnDeleteOwn.visibility = if (isMyStory) View.VISIBLE else View.GONE
            btnViewersPill.visibility = if (isMyStory) View.VISIBLE else View.GONE
            quickReactBar.visibility = if (!isMyStory) View.VISIBLE else View.GONE
            if (isMyStory) {
                val freshSt = getActiveStoriesForUid(st.uid).firstOrNull { it.id == st.id } ?: st
                val seenCnt = freshSt.viewers.count { it.uid != myUid }
                val latestReact = freshSt.viewers.firstOrNull { it.uid != myUid && it.reaction.isNotBlank() }?.reaction.orEmpty()
                tvSeenCount.text = if (latestReact.isNotBlank()) "$seenCnt $latestReact" else "$seenCnt"
                btnViewersPill.setOnClickListener { openStoryViewersSheet(freshSt) }
            } else {
                val myPrevReact = (getActiveStoriesForUid(st.uid).firstOrNull { it.id == st.id } ?: st)
                    .viewers.firstOrNull { it.uid == myUid }?.reaction.orEmpty()
                for ((em, tvBtn) in quickReactBtns) {
                    val active = (em == myPrevReact)
                    tvBtn.background = if (active) GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#44EC4899"))
                        setStroke(dp(1), Color.parseColor("#88F472B6"))
                    } else null
                    tvBtn.setOnClickListener { v ->
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        sendStoryReactionInCloud(activity, st, em)
                        for ((k2, b2) in quickReactBtns) {
                            b2.background = if (k2 == em) GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(Color.parseColor("#44EC4899"))
                                setStroke(dp(1), Color.parseColor("#88F472B6"))
                            } else null
                        }
                        // Crisp floating emoji pop animation!
                        val popTv = TextView(activity).apply {
                            text = em; textSize = 36f; gravity = Gravity.CENTER
                            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                                bottomMargin = dp(120)
                            }
                        }
                        root.addView(popTv)
                        popTv.scaleX = 0.5f; popTv.scaleY = 0.5f; popTv.alpha = 1f
                        popTv.animate()
                            .translationY(-dp(180).toFloat()).scaleX(1.35f).scaleY(1.35f).alpha(0f)
                            .setDuration(680L).setInterpolator(DecelerateInterpolator())
                            .withEndAction { try { root.removeView(popTv) } catch (_: Throwable) {} }
                            .start()
                        Toast.makeText(activity, "Reacted $em to ${st.authorName}'s story", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            pbViewer.visibility = View.VISIBLE

            val stTrack = NovaTrack(st.songId, st.songTitle, st.songArtist, "", st.artworkUrl.ifBlank { null }, isLocal = false)

            posterExec.execute {
                val cachedPath = NovaMusicEngine.getCachedArtPath(activity, stTrack)
                val coverBmp = loadCoverBitmapBlocking(activity, cachedPath, st.artworkUrl)
                val bmp = renderProSongCardBitmap(
                    ctx = activity,
                    track = stTrack,
                    coverArt = coverBmp,
                    caption = st.caption,
                    templateIdx = st.templateIdx,
                    themeIndex = st.themeIdx,
                    fontKey = st.fontKey,
                    textColorHex = st.textColorHex,
                    stickerKind = st.stickerKind,
                    stickerPos = st.stickerPos,
                    textSizeMode = st.textSizeMode,
                    senderName = st.authorName,
                    shareCode = "",
                    qrUrl = "",
                    clipStartMs = hookMs,
                    clipDurationMs = durMs,
                    showQrDock = false,
                    isStoryAspect = true,
                    renderScale = 0.62f,
                    textXFrac = st.textXFrac,
                    textYFrac = st.textYFrac,
                    stickerXFrac = st.stickerXFrac,
                    stickerYFrac = st.stickerYFrac,
                    textBgStyle = st.textBgStyle,
                    textTiltDeg = st.textTiltDeg,
                    artFilterIdx = st.artFilterIdx,
                    frameStyleIdx = st.frameStyleIdx,
                    stickerSizeMode = st.stickerSizeMode,
                    showDots = st.showDots
                )
                mainHandler.post {
                    if (dlg.isShowing && curIdx == index && !activity.isFinishing && !activity.isDestroyed) {
                        ivStoryPoster.setImageBitmap(bmp)
                        pbViewer.visibility = View.GONE
                    }
                }
            }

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

            // Auto-play story audio DIRECTLY AT BEST HOOK TIMESTAMP
            pendingSeekTrackId = st.songId
            pendingSeekMs = hookMs
            hasAppliedHookSeek = false
            if (NovaMusicEngine.currentTrack?.id == st.songId) {
                NovaMusicEngine.seekTo(hookMs)
                if (!NovaMusicEngine.isPlaying) NovaMusicEngine.togglePlayPause(activity)
                hasAppliedHookSeek = true
            } else if (st.songTitle.isNotBlank()) {
                val q = "${st.songTitle} ${st.songArtist}".trim()
                NovaMusicEngine.searchOnlineJioSaavnPaged(activity, q, 1) { res ->
                    if (!dlg.isShowing || curIdx != index) return@searchOnlineJioSaavnPaged
                    val match = res.firstOrNull { it.id == st.songId } ?: res.firstOrNull()
                    if (match != null) {
                        pendingSeekTrackId = match.id
                        NovaMusicEngine.playFromQueue(activity, listOf(match), 0)
                        mainHandler.postDelayed({
                            if (dlg.isShowing && curIdx == index && !hasAppliedHookSeek) {
                                hasAppliedHookSeek = true
                                NovaMusicEngine.seekTo(hookMs)
                            }
                        }, 900L)
                    }
                }
            }

            segFills.forEachIndexed { i, f ->
                f.animate().cancel()
                f.scaleX = if (i < index) 1f else 0f
            }
            segFills[index].animate()
                .scaleX(1f)
                .setDuration(durMs.toLong())
                .setInterpolator(android.view.animation.LinearInterpolator())
                .start()

            val nextRun = Runnable { if (dlg.isShowing) showStoryAt(index + 1) }
            storyAutoAdvance = nextRun
            mainHandler.postDelayed(nextRun, durMs.toLong())
        }

        cardStage.setOnTouchListener { v, ev ->
            if (ev.actionMasked == MotionEvent.ACTION_UP) {
                if (ev.x < v.width * 0.34f) showStoryAt((curIdx - 1).coerceAtLeast(0))
                else showStoryAt(curIdx + 1)
            }
            true
        }

        dlg.setOnDismissListener {
            storyAutoAdvance?.let { mainHandler.removeCallbacks(it) }
            NovaMusicEngine.removeListener(hookSeekListener)
        }
        dlg.setContentView(root)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.BLACK))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        }
        dlg.show()
        showStoryAt(0)
    }

    // =================================================================================================
    // BRAND-NEW NOVA AI EMBLEM + INSTANT DIRECT-APP SHARE + IG-BEATING SHARE SHEET + PRO NOVA AI CHAT
    // =================================================================================================

    data class StudioCardPrefs(
        val templateIdx: Int = 0,
        val themeIdx: Int = 0,
        val textBgStyle: Int = 0,
        val frameStyleIdx: Int = 0,
        val artFilterIdx: Int = 0,
        val cardAspectSquare: Boolean = false,
        val showDots: Boolean = true
    )

    private const val STUDIO_PREFS_NAME = "novapulse_story_studio_prefs_v1"

    private fun saveLastStudioCardPrefs(ctx: Context, p: StudioCardPrefs) {
        try {
            ctx.applicationContext.getSharedPreferences(STUDIO_PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putInt("templateIdx", p.templateIdx)
                .putInt("themeIdx", p.themeIdx)
                .putInt("textBgStyle", p.textBgStyle)
                .putInt("frameStyleIdx", p.frameStyleIdx)
                .putInt("artFilterIdx", p.artFilterIdx)
                .putBoolean("cardAspectSquare", p.cardAspectSquare)
                .putBoolean("showDots", p.showDots)
                .apply()
        } catch (_: Throwable) {}
    }

    private fun loadLastStudioCardPrefs(ctx: Context): StudioCardPrefs {
        return try {
            val sp = ctx.applicationContext.getSharedPreferences(STUDIO_PREFS_NAME, Context.MODE_PRIVATE)
            StudioCardPrefs(
                templateIdx = sp.getInt("templateIdx", 0).coerceIn(0, STUDIO_TEMPLATES.lastIndex),
                themeIdx = sp.getInt("themeIdx", 0).coerceIn(0, STORY_THEMES.lastIndex),
                textBgStyle = sp.getInt("textBgStyle", 0).coerceIn(0, STUDIO_TEXT_BOXES.lastIndex),
                frameStyleIdx = sp.getInt("frameStyleIdx", 0).coerceIn(0, STUDIO_FRAME_STYLES.lastIndex),
                artFilterIdx = sp.getInt("artFilterIdx", 0).coerceIn(0, STUDIO_ART_FILTERS.lastIndex),
                cardAspectSquare = sp.getBoolean("cardAspectSquare", false),
                showDots = sp.getBoolean("showDots", true)
            )
        } catch (_: Throwable) {
            StudioCardPrefs()
        }
    }

    fun createNovaAiEmblemDrawable(): Drawable = NovaAiAssistant.createNovaAiEmblemDrawable()

    fun resolveUserNamePublic(ctx: Context): String = resolveUserName(ctx)

    fun formatSongShareText(track: NovaTrack, shortUrl: String): String {
        val rawArtists = track.artist.split(",").map { it.trim() }.filter { it.isNotBlank() }
        val formattedArtist = when {
            rawArtists.isEmpty() -> "NovaMusic"
            rawArtists.size == 1 -> rawArtists.first()
            else -> rawArtists.dropLast(1).joinToString(", ") + " & " + rawArtists.last()
        }
        return "🎧 ${track.title}\n👤 $formattedArtist\n\n♫ Listen on NovaMusic\n🔗 $shortUrl"
    }

    /**
     * INSTANT ZERO-EDIT DIRECT SHARE:
     * Uses the user's LAST SELECTED card type (template/theme/aspect/frame) automatically,
     * renders 1080p HD card off-thread, and opens WhatsApp / Facebook / Instagram / Android Share DIRECTLY!
     */
    fun instantShareSongCardToApp(
        activity: Activity,
        track: NovaTrack,
        targetPackage: String? = null,
        appLabel: String = "Share"
    ) {
        val last = loadLastStudioCardPrefs(activity)
        val senderName = resolveUserName(activity)
        Toast.makeText(activity, "Opening $appLabel with your card...", Toast.LENGTH_SHORT).show()

        publishSharedSongToCloud(activity, track, senderName) { code, qrUrl, shortUrl ->
            posterExec.execute {
                val cachedPath = NovaMusicEngine.getCachedArtPath(activity, track)
                val coverBmp = loadCoverBitmapBlocking(activity, cachedPath, track.artworkUrl.orEmpty())
                val rendered = renderProSongCardBitmap(
                    ctx = activity,
                    track = track,
                    coverArt = coverBmp,
                    caption = "",
                    templateIdx = last.templateIdx,
                    themeIndex = last.themeIdx,
                    fontKey = "builtin:sans",
                    textColorHex = "#FFFFFF",
                    stickerKind = "",
                    stickerPos = 0,
                    textSizeMode = 1,
                    senderName = senderName,
                    shareCode = code,
                    qrUrl = qrUrl,
                    clipStartMs = 30_000,
                    clipDurationMs = 15_000,
                    showQrDock = true,
                    isStoryAspect = !last.cardAspectSquare,
                    renderScale = 1.0f,
                    textBgStyle = last.textBgStyle,
                    artFilterIdx = last.artFilterIdx,
                    frameStyleIdx = last.frameStyleIdx,
                    showDots = last.showDots
                )
                val uri = savePosterToGallery(activity, rendered, "Song_$code")
                val shareTxt = formatSongShareText(track, shortUrl)
                mainHandler.post {
                    if (activity.isFinishing || activity.isDestroyed) return@post
                    val baseIntent = if (uri != null) {
                        Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_TEXT, shareTxt)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    } else {
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareTxt)
                        }
                    }
                    if (!targetPackage.isNullOrBlank()) {
                        try {
                            val direct = Intent(baseIntent).apply { setPackage(targetPackage) }
                            activity.startActivity(direct)
                            return@post
                        } catch (_: Throwable) {
                            // Target app not installed -> fall back smoothly to Android Share Sheet
                        }
                    }
                    try {
                        activity.startActivity(Intent.createChooser(baseIntent, "Share ${track.title}"))
                    } catch (_: Throwable) {
                        Toast.makeText(activity, "Card saved! Link copied.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    /**
     * IG-BEATING DRAGGABLE OBSIDIAN-GLASS SHARE SHEET:
     * - Top: Search Friends + Friends Avatar Grid (multi-select -> instant Send clean [Song Card] + Message!)
     * - Bottom Row: Copy link | Nova AI (Custom Emblem) | Add to story | WhatsApp | Facebook | Instagram | Share
     * - WhatsApp / Facebook / Instagram / Share open DIRECTLY with last selected card type (ZERO edit delay!)
     */
    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    fun openQuickSongShareSheet(
        activity: Activity,
        track: NovaTrack,
        onPlaySong: (NovaTrack) -> Unit = { NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, it) },
        onOpenPlaylist: ((NovaSpotifyTasteEngine.UserPlaylist) -> Unit)? = null
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        fun springTap(v: View, down: Float = 0.92f) {
            v.setOnTouchListener { t, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        t.animate().cancel()
                        t.animate().scaleX(down).scaleY(down).setDuration(68L).setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        t.animate().cancel()
                        t.animate().scaleX(1f).scaleY(1f).setDuration(175L).setInterpolator(OvershootInterpolator(1.7f)).start()
                    }
                }
                false
            }
        }

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val screenH = activity.resources.displayMetrics.heightPixels
        val normalH = (screenH * 0.72f).toInt().coerceIn(dp(460), (screenH * 0.85f).toInt())
        val maxH = (screenH * 0.93f).toInt()
        val minH = (screenH * 0.50f).toInt()

        val rootCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FC141824"), Color.parseColor("#FE090B11"))
            ).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#4AD4AF37"))
            }
            setPadding(dp(15), dp(6), dp(15), dp(14))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, normalH)
        }

        // Draggable Top Handle + Song Preview Header
        val handlePill = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(46), dp(4), Gravity.CENTER)
            background = GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(Color.parseColor("#77D4AF37")) }
        }
        val dragZone = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; isClickable = true; isFocusable = true }
        dragZone.addView(FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(22))
            addView(handlePill)
        })

        val songStrip = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(15).toFloat(); setColor(Color.parseColor("#11141D")); setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            setPadding(dp(9), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }
        val ivSong = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(10) }
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(10).toFloat()) }
            }
            clipToOutline = true
        }
        if (!track.artworkUrl.isNullOrBlank()) {
            Glide.with(activity).load(track.artworkUrl).override(96, 96).centerCrop().into(ivSong)
        } else {
            ivSong.setImageResource(R.drawable.img_music_cover_default)
        }
        val sCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) } }
        sCol.addView(TextView(activity).apply {
            text = track.title; setTextColor(Color.WHITE); textSize = 13.8f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        sCol.addView(TextView(activity).apply {
            text = track.artist; setTextColor(Color.parseColor("#9DA3B4")); textSize = 11f
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        val btnStudioPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#22D4AF37")); setStroke(dp(1), Color.parseColor("#66D4AF37")) }
            setPadding(dp(9), dp(6), dp(10), dp(6))
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginEnd = dp(4) }
                setImageDrawable(RoomGlyph("sliders", Color.parseColor("#F5D67B")))
            })
            addView(TextView(activity).apply { text = "Edit Card"; setTextColor(Color.parseColor("#F5D67B")); textSize = 10.4f; setTypeface(null, Typeface.BOLD) })
            setOnClickListener {
                dlg.dismiss()
                openSongShareAndStoryStudio(activity, track, initialMode = "SHARE")
            }
        }
        springTap(btnStudioPill, 0.92f)
        songStrip.addView(ivSong); songStrip.addView(sCol); songStrip.addView(btnStudioPill)
        dragZone.addView(songStrip)
        rootCard.addView(dragZone)

        // Smooth 144Hz Draggable Up/Down Controller
        var dStartY = 0f; var dStartH = normalH; var dDownAt = 0L
        dragZone.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dStartY = ev.rawY
                    dStartH = dlg.window?.attributes?.height?.takeIf { it > 0 } ?: normalH
                    dDownAt = System.currentTimeMillis()
                    rootCard.animate().cancel()
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = ev.rawY - dStartY
                    val candH = dStartH - dy.toInt()
                    if (candH >= minH) {
                        val hClamped = candH.coerceAtMost(maxH)
                        rootCard.translationY = 0f
                        dlg.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, hClamped)
                        rootCard.layoutParams = rootCard.layoutParams?.apply { height = hClamped }
                    } else {
                        dlg.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, minH)
                        rootCard.layoutParams = rootCard.layoutParams?.apply { height = minH }
                        rootCard.translationY = (minH - candH).toFloat()
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dy = ev.rawY - dStartY
                    val dt = (System.currentTimeMillis() - dDownAt).coerceAtLeast(1L)
                    val fastDown = dy > dp(56) && dt < 240L
                    if (rootCard.translationY > dp(85) || (fastDown && dStartH <= normalH + dp(18))) {
                        rootCard.animate().translationY(dp(340).toFloat()).setDuration(160L).withEndAction { dlg.dismiss() }.start()
                    } else {
                        rootCard.animate().translationY(0f).setDuration(170L).start()
                        val curH = dlg.window?.attributes?.height?.takeIf { it > 0 } ?: normalH
                        val target = if (dy < -dp(56) && dt < 240L) maxH else if (curH > (normalH + maxH) / 2) maxH else normalH
                        dlg.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, target)
                        rootCard.layoutParams = rootCard.layoutParams?.apply { height = target }
                    }
                    true
                }
                else -> false
            }
        }

        // Search Friends Bar
        val searchBox = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#161A26")); setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            setPadding(dp(12), dp(2), dp(12), dp(2))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)).apply { bottomMargin = dp(10) }
        }
        searchBox.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(8) }
            setImageDrawable(RoomGlyph("search", Color.parseColor("#9DA3B4")))
        })
        val etSearchFr = EditText(activity).apply {
            hint = "Search friends..."
            setHintTextColor(Color.parseColor("#7D8597")); setTextColor(Color.WHITE); textSize = 13.4f; setSingleLine(true)
            background = null
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        searchBox.addView(etSearchFr)
        rootCard.addView(searchBox)

        // Friends 3-Column Selection Grid (IG-beating Obsidian Design!)
        val selectedFriends = LinkedHashMap<String, NovaFriendZone.FriendProfile>()
        val friendsScroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
        }
        val friendsGrid = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        friendsScroll.addView(friendsGrid)
        rootCard.addView(friendsScroll)

        // Slide-In Message + Send Bar (Appears cleanly when 1+ friends are tapped!)
        val sendBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat(); setColor(Color.parseColor("#151925")); setStroke(dp(1), Color.parseColor("#55D4AF37"))
            }
            setPadding(dp(12), dp(6), dp(7), dp(6))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8); bottomMargin = dp(8)
            }
        }
        val etShareMsg = EditText(activity).apply {
            hint = "Write a message..."
            setHintTextColor(Color.parseColor("#7D8597")); setTextColor(Color.WHITE); textSize = 13.4f; setSingleLine(true)
            background = null
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val tvSendBtn = TextView(activity).apply {
            text = "Send"; setTextColor(Color.parseColor("#0B0C10")); textSize = 12.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#D4AF37")) }
            setPadding(dp(16), dp(9), dp(16), dp(9))
        }
        springTap(tvSendBtn, 0.92f)
        sendBar.addView(etShareMsg); sendBar.addView(tvSendBtn)
        rootCard.addView(sendBar)

        fun renderFriendsGrid(filter: String = "") {
            friendsGrid.removeAllViews()
            val q = filter.trim().lowercase(Locale.ENGLISH)
            val friends = NovaFriendZone.getFriendsList().filter { f ->
                q.isEmpty() || f.name.lowercase(Locale.ENGLISH).contains(q) || f.friendCode.contains(q)
            }
            sendBar.visibility = if (selectedFriends.isNotEmpty()) View.VISIBLE else View.GONE
            tvSendBtn.text = if (selectedFriends.size > 1) "Send (${selectedFriends.size})" else "Send"

            if (friends.isEmpty()) {
                friendsGrid.addView(TextView(activity).apply {
                    text = if (q.isNotEmpty()) "No friend matching \"$filter\"" else "Add friends in Friend Zone to send songs directly in chat, or share using the bar below!"
                    setTextColor(Color.parseColor("#8E98AE")); textSize = 12f; gravity = Gravity.CENTER
                    setPadding(dp(16), dp(24), dp(16), dp(24))
                })
                return
            }

            val cols = 3
            for (r in friends.indices step cols) {
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(12)
                    }
                }
                for (c in 0 until cols) {
                    val idx = r + c
                    if (idx >= friends.size) {
                        row.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                        continue
                    }
                    val f = friends[idx]
                    val isSel = selectedFriends.containsKey(f.uid)
                    val cell = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        setPadding(dp(4), dp(4), dp(4), dp(4))
                        setOnClickListener {
                            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            if (selectedFriends.containsKey(f.uid)) selectedFriends.remove(f.uid)
                            else selectedFriends[f.uid] = f
                            renderFriendsGrid(etSearchFr.text.toString())
                        }
                    }
                    springTap(cell, 0.90f)

                    val avRing = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(62), dp(62))
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(Color.parseColor("#191D2A"))
                            setStroke(dp(if (isSel) 3 else 1), if (isSel) Color.parseColor("#D4AF37") else Color.parseColor("#2AFFFFFF"))
                        }
                        setPadding(dp(3), dp(3), dp(3), dp(3))
                    }
                    val ivAv = ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) { o.setOval(0, 0, v.width, v.height) }
                        }
                        clipToOutline = true
                    }
                    if (f.photoUrl.startsWith("http")) {
                        Glide.with(activity).load(f.photoUrl).override(120, 120).centerCrop().into(ivAv)
                    } else {
                        ivAv.setImageDrawable(RoomGlyph("headphones", Color.parseColor("#BAE6FD")))
                    }
                    avRing.addView(ivAv)

                    if (isSel) {
                        avRing.addView(FrameLayout(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.BOTTOM or Gravity.END)
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL; setColor(Color.parseColor("#D4AF37")); setStroke(dp(2), Color.parseColor("#0B0D14"))
                            }
                            addView(TextView(activity).apply {
                                text = "✓"; setTextColor(Color.parseColor("#0B0C10")); textSize = 10f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                            })
                        })
                    } else if (f.isRecentlyOnline()) {
                        avRing.addView(View(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(12), dp(12), Gravity.BOTTOM or Gravity.END)
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1ED760")); setStroke(dp(2), Color.parseColor("#0B0D14"))
                            }
                        })
                    }

                    cell.addView(avRing)
                    cell.addView(TextView(activity).apply {
                        text = f.name
                        setTextColor(if (isSel) Color.parseColor("#F5D67B") else Color.WHITE)
                        textSize = 11.4f; setTypeface(null, if (isSel) Typeface.BOLD else Typeface.NORMAL)
                        gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                        setPadding(dp(2), dp(5), dp(2), 0)
                    })
                    row.addView(cell)
                }
                friendsGrid.addView(row)
            }
        }

        etSearchFr.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) { renderFriendsGrid(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: Editable?) {}
        })

        tvSendBtn.setOnClickListener {
            val note = etShareMsg.text.toString().trim()
            val targets = selectedFriends.values.toList()
            if (targets.isEmpty()) return@setOnClickListener
            for (f in targets) {
                NovaFriendZone.sendDirectMessageToFriend(activity, f, note, track)
            }
            val msgTxt = if (targets.size == 1) "Sent to ${targets.first().name}!" else "Sent to ${targets.size} friends!"
            Toast.makeText(activity, msgTxt, Toast.LENGTH_SHORT).show()
            dlg.dismiss()
        }

        // Divider above Bottom Apps & Nova AI Row
        rootCard.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply { topMargin = dp(4); bottomMargin = dp(10) }
            setBackgroundColor(Color.parseColor("#1AFFFFFF"))
        })

        // BOTTOM ACTION DOCK: Copy link | Nova AI (Place #1!) | Add to story | WhatsApp | Facebook | Instagram | Share
        val appsRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        fun addShareCircleAction(
            label: String,
            bgCol: Int,
            strokeCol: Int,
            customDrawable: Drawable?,
            glyphKind: String = "",
            glyphTint: Int = Color.WHITE,
            onTap: () -> Unit
        ) {
            val col = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(dp(70), ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(4) }
                setOnClickListener { onTap() }
            }
            springTap(col, 0.88f)
            val circle = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(50), dp(50))
                if (customDrawable != null) {
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(50), dp(50), Gravity.CENTER)
                        setImageDrawable(customDrawable)
                    })
                } else {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL; setColor(bgCol); setStroke(dp(1), strokeCol)
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                        setImageDrawable(RoomGlyph(glyphKind, glyphTint))
                    })
                }
            }
            col.addView(circle)
            col.addView(TextView(activity).apply {
                text = label; setTextColor(Color.parseColor("#E2E8F0")); textSize = 10.4f; gravity = Gravity.CENTER
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(6), 0, 0)
            })
            appsRow.addView(col)
        }

        addShareCircleAction("Copy link", Color.parseColor("#1D2130"), Color.parseColor("#32FFFFFF"), null, "link", Color.WHITE) {
            publishSharedSongToCloud(activity, track, resolveUserName(activity)) { _, _, shortUrl ->
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("NovaMusic Song Link", shortUrl))
                Toast.makeText(activity, "Copied: $shortUrl", Toast.LENGTH_SHORT).show()
                dlg.dismiss()
            }
        }
        addShareCircleAction("Nova AI", 0, 0, createNovaAiEmblemDrawable()) {
            dlg.dismiss()
            openNovaAiChatSheet(activity, initialTrack = track, onPlaySong = onPlaySong, onOpenPlaylist = onOpenPlaylist)
        }
        addShareCircleAction("Add story", Color.parseColor("#1D2130"), Color.parseColor("#44D4AF37"), null, "story_plus", Color.parseColor("#F5D67B")) {
            dlg.dismiss()
            openSongShareAndStoryStudio(activity, track, initialMode = "STORY")
        }
        addShareCircleAction("WhatsApp", Color.parseColor("#183825"), Color.parseColor("#8825D366"), null, "whatsapp", Color.parseColor("#25D366")) {
            dlg.dismiss()
            instantShareSongCardToApp(activity, track, "com.whatsapp", "WhatsApp")
        }
        addShareCircleAction("Telegram", Color.parseColor("#122B3E"), Color.parseColor("#8829A9EB"), null, "telegram", Color.parseColor("#29A9EB")) {
            dlg.dismiss()
            instantShareSongCardToApp(activity, track, "org.telegram.messenger", "Telegram")
        }
        addShareCircleAction("Facebook", Color.parseColor("#172742"), Color.parseColor("#661877F2"), null, "facebook", Color.parseColor("#60A5FA")) {
            dlg.dismiss()
            instantShareSongCardToApp(activity, track, "com.facebook.katana", "Facebook")
        }
        addShareCircleAction("Instagram", Color.parseColor("#35192B"), Color.parseColor("#66E1306C"), null, "instagram", Color.parseColor("#F472B6")) {
            dlg.dismiss()
            instantShareSongCardToApp(activity, track, "com.instagram.android", "Instagram")
        }
        addShareCircleAction("Share", Color.parseColor("#1D2130"), Color.parseColor("#38FFFFFF"), null, "share", Color.WHITE) {
            dlg.dismiss()
            instantShareSongCardToApp(activity, track, null, "Share")
        }

        rootCard.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            addView(appsRow)
        })

        renderFriendsGrid()
        dlg.setContentView(rootCard)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, normalH)
            setDimAmount(0.72f)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        dlg.show()
        rootCard.translationY = dp(240).toFloat()
        rootCard.alpha = 0f
        rootCard.animate().translationY(0f).alpha(1f).setDuration(200L).setInterpolator(DecelerateInterpolator()).start()
    }

    /**
     * SHARE-CARD STYLE DRAGGABLE OBSIDIAN-GOLD ROOM INVITE SHEET (Zero ugly grey AlertDialog!)
     * Matches openQuickSongShareSheet 1:1: Search Friends + 3-Col Avatar Grid + Multi-Select Gold Check + Bottom Quick Share Dock!
     */
    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    fun openRoomInviteFriendsSheet(
        activity: Activity,
        room: LiveRoom,
        onOpenPosterCard: (() -> Unit)? = null
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        fun springTap(v: View, down: Float = 0.92f) {
            v.setOnTouchListener { t, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        t.animate().cancel()
                        t.animate().scaleX(down).scaleY(down).setDuration(68L).setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        t.animate().cancel()
                        t.animate().scaleX(1f).scaleY(1f).setDuration(175L).setInterpolator(OvershootInterpolator(1.7f)).start()
                    }
                }
                false
            }
        }

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val screenH = activity.resources.displayMetrics.heightPixels
        val normalH = (screenH * 0.70f).toInt().coerceIn(dp(440), (screenH * 0.84f).toInt())
        val maxH = (screenH * 0.92f).toInt()
        val minH = (screenH * 0.48f).toInt()

        val rootCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FC141824"), Color.parseColor("#FE090B11"))
            ).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#4AD4AF37"))
            }
            setPadding(dp(15), dp(6), dp(15), dp(14))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, normalH)
        }

        // Draggable Handle + Room Preview Strip
        val handlePill = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(46), dp(4), Gravity.CENTER)
            background = GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(Color.parseColor("#77D4AF37")) }
        }
        val dragZone = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; isClickable = true; isFocusable = true }
        dragZone.addView(FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(22))
            addView(handlePill)
        })

        val roomStrip = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(15).toFloat(); setColor(Color.parseColor("#11141D")); setStroke(dp(1), Color.parseColor("#2E1ED760"))
            }
            setPadding(dp(10), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }
        val iconCircle = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.parseColor("#221ED760")); setStroke(dp(1), Color.parseColor("#551ED760"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
                setImageDrawable(RoomGlyph("headphones", Color.parseColor("#1ED760")))
            })
        }
        val rCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) } }
        rCol.addView(TextView(activity).apply {
            text = "Invite to ${room.name}"
            setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        rCol.addView(TextView(activity).apply {
            text = "LIVE • Code ${room.code} • ${room.memberCount} listening"
            setTextColor(Color.parseColor("#1ED760")); textSize = 10.8f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        val btnPosterPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#22D4AF37")); setStroke(dp(1), Color.parseColor("#66D4AF37")) }
            setPadding(dp(9), dp(6), dp(10), dp(6))
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginEnd = dp(4) }
                setImageDrawable(RoomGlyph("sparkle", Color.parseColor("#F5D67B")))
            })
            addView(TextView(activity).apply { text = "Pass Card"; setTextColor(Color.parseColor("#F5D67B")); textSize = 10.4f; setTypeface(null, Typeface.BOLD) })
            setOnClickListener {
                dlg.dismiss()
                onOpenPosterCard?.invoke()
            }
        }
        springTap(btnPosterPill, 0.92f)
        roomStrip.addView(iconCircle); roomStrip.addView(rCol); roomStrip.addView(btnPosterPill)
        dragZone.addView(roomStrip)
        rootCard.addView(dragZone)

        // Smooth Draggable Up/Down Controller
        var dStartY = 0f; var dStartH = normalH; var dDownAt = 0L
        dragZone.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dStartY = ev.rawY
                    dStartH = dlg.window?.attributes?.height?.takeIf { it > 0 } ?: normalH
                    dDownAt = System.currentTimeMillis()
                    rootCard.animate().cancel()
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = ev.rawY - dStartY
                    val candH = dStartH - dy.toInt()
                    if (candH >= minH) {
                        val hClamped = candH.coerceAtMost(maxH)
                        rootCard.translationY = 0f
                        dlg.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, hClamped)
                        rootCard.layoutParams = rootCard.layoutParams?.apply { height = hClamped }
                    } else {
                        dlg.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, minH)
                        rootCard.layoutParams = rootCard.layoutParams?.apply { height = minH }
                        rootCard.translationY = (minH - candH).toFloat()
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dy = ev.rawY - dStartY
                    val dt = (System.currentTimeMillis() - dDownAt).coerceAtLeast(1L)
                    val fastDown = dy > dp(56) && dt < 240L
                    if (rootCard.translationY > dp(85) || (fastDown && dStartH <= normalH + dp(18))) {
                        rootCard.animate().translationY(dp(340).toFloat()).setDuration(160L).withEndAction { dlg.dismiss() }.start()
                    } else {
                        rootCard.animate().translationY(0f).setDuration(170L).start()
                        val curH = dlg.window?.attributes?.height?.takeIf { it > 0 } ?: normalH
                        val target = if (dy < -dp(56) && dt < 240L) maxH else if (curH > (normalH + maxH) / 2) maxH else normalH
                        dlg.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, target)
                        rootCard.layoutParams = rootCard.layoutParams?.apply { height = target }
                    }
                    true
                }
                else -> false
            }
        }

        // Search Friends Bar
        val searchBox = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#161A26")); setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            setPadding(dp(12), dp(2), dp(12), dp(2))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)).apply { bottomMargin = dp(10) }
        }
        searchBox.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(8) }
            setImageDrawable(RoomGlyph("search", Color.parseColor("#9DA3B4")))
        })
        val etSearchFr = EditText(activity).apply {
            hint = "Search friends to invite..."
            setHintTextColor(Color.parseColor("#7D8597")); setTextColor(Color.WHITE); textSize = 13.4f; setSingleLine(true)
            background = null
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        searchBox.addView(etSearchFr)
        rootCard.addView(searchBox)

        // 3-Column Circular Friends Avatar Grid (Multi-Select!)
        val selectedFriends = LinkedHashMap<String, NovaFriendZone.FriendProfile>()
        val friendsScroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
        }
        val friendsGrid = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        friendsScroll.addView(friendsGrid)
        rootCard.addView(friendsScroll)

        // Slide-In Golden Send Invite Button Bar
        val btnSendInv = TextView(activity).apply {
            text = "Send Room Invite"; setTextColor(Color.parseColor("#0B0C10")); textSize = 13.4f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            visibility = View.GONE
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#FDE68A"), Color.parseColor("#D4AF37"))
            ).apply { cornerRadius = dp(16).toFloat() }
            setPadding(dp(16), dp(12), dp(16), dp(12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8); bottomMargin = dp(8)
            }
        }
        springTap(btnSendInv, 0.94f)
        rootCard.addView(btnSendInv)

        fun renderFriendsGrid(filter: String = "") {
            friendsGrid.removeAllViews()
            val q = filter.trim().lowercase(Locale.ENGLISH)
            val friends = NovaFriendZone.getFriendsList().filter { f ->
                q.isEmpty() || f.name.lowercase(Locale.ENGLISH).contains(q) || f.friendCode.contains(q)
            }
            btnSendInv.visibility = if (selectedFriends.isNotEmpty()) View.VISIBLE else View.GONE
            btnSendInv.text = if (selectedFriends.size > 1) "Send Room Invite (${selectedFriends.size})" else "Send Room Invite"

            if (friends.isEmpty()) {
                friendsGrid.addView(TextView(activity).apply {
                    text = if (q.isNotEmpty()) "No friend matching \"$filter\"" else "No friends added yet — open Friend Zone to add by 5-digit ID, or share the invite code below!"
                    setTextColor(Color.parseColor("#8E98AE")); textSize = 12f; gravity = Gravity.CENTER
                    setPadding(dp(16), dp(24), dp(16), dp(24))
                })
                return
            }

            val cols = 3
            for (r in friends.indices step cols) {
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(12)
                    }
                }
                for (c in 0 until cols) {
                    val idx = r + c
                    if (idx >= friends.size) {
                        row.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                        continue
                    }
                    val f = friends[idx]
                    val isSel = selectedFriends.containsKey(f.uid)
                    val cell = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        setPadding(dp(4), dp(4), dp(4), dp(4))
                        setOnClickListener {
                            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            if (selectedFriends.containsKey(f.uid)) selectedFriends.remove(f.uid)
                            else selectedFriends[f.uid] = f
                            renderFriendsGrid(etSearchFr.text.toString())
                        }
                    }
                    springTap(cell, 0.90f)

                    val avRing = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(62), dp(62))
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(Color.parseColor("#191D2A"))
                            setStroke(dp(if (isSel) 3 else 1), if (isSel) Color.parseColor("#D4AF37") else Color.parseColor("#2AFFFFFF"))
                        }
                        setPadding(dp(3), dp(3), dp(3), dp(3))
                    }
                    val ivAv = ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) { o.setOval(0, 0, v.width, v.height) }
                        }
                        clipToOutline = true
                    }
                    if (f.photoUrl.startsWith("http")) {
                        Glide.with(activity).load(f.photoUrl).override(120, 120).centerCrop().into(ivAv)
                    } else {
                        ivAv.setImageDrawable(RoomGlyph("headphones", Color.parseColor("#BAE6FD")))
                    }
                    avRing.addView(ivAv)

                    if (isSel) {
                        avRing.addView(FrameLayout(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.BOTTOM or Gravity.END)
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL; setColor(Color.parseColor("#D4AF37")); setStroke(dp(2), Color.parseColor("#0B0D14"))
                            }
                            addView(TextView(activity).apply {
                                text = "✓"; setTextColor(Color.parseColor("#0B0C10")); textSize = 10f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                            })
                        })
                    } else if (f.isRecentlyOnline()) {
                        avRing.addView(View(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(12), dp(12), Gravity.BOTTOM or Gravity.END)
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1ED760")); setStroke(dp(2), Color.parseColor("#0B0D14"))
                            }
                        })
                    }

                    cell.addView(avRing)
                    cell.addView(TextView(activity).apply {
                        text = f.name
                        setTextColor(if (isSel) Color.parseColor("#F5D67B") else Color.WHITE)
                        textSize = 11.4f; setTypeface(null, if (isSel) Typeface.BOLD else Typeface.NORMAL)
                        gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                        setPadding(dp(2), dp(5), dp(2), 0)
                    })
                    cell.addView(TextView(activity).apply {
                        text = when {
                            f.isActivelyListening() -> "Listening"
                            f.isRecentlyOnline() -> "Online"
                            else -> "Offline"
                        }
                        setTextColor(if (f.isRecentlyOnline()) Color.parseColor("#1ED760") else Color.parseColor("#7D8597"))
                        textSize = 9.5f; gravity = Gravity.CENTER; maxLines = 1
                    })
                    row.addView(cell)
                }
                friendsGrid.addView(row)
            }
        }

        etSearchFr.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) { renderFriendsGrid(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: Editable?) {}
        })

        btnSendInv.setOnClickListener {
            val targets = selectedFriends.values.toList()
            if (targets.isEmpty()) return@setOnClickListener
            for (t in targets) {
                NovaFriendZone.inviteFriendToSpecificRoom(activity, t, room.code, room.name) { _, _ -> }
            }
            val msgTxt = if (targets.size == 1) "Room invite sent to ${targets.first().name}!" else "Room invite sent to ${targets.size} friends!"
            Toast.makeText(activity, msgTxt, Toast.LENGTH_SHORT).show()
            dlg.dismiss()
        }

        // Divider + Bottom Quick Share Dock (Matches Song Share Sheet 1:1!)
        rootCard.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply { topMargin = dp(4); bottomMargin = dp(10) }
            setBackgroundColor(Color.parseColor("#1AFFFFFF"))
        })

        val appsRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        fun addDockAction(label: String, bgCol: Int, strokeCol: Int, glyphKind: String, glyphTint: Int, onTap: () -> Unit) {
            val col = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(dp(70), ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(4) }
                setOnClickListener { onTap() }
            }
            springTap(col, 0.88f)
            val circle = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(50), dp(50))
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(bgCol); setStroke(dp(1), strokeCol) }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                    setImageDrawable(RoomGlyph(glyphKind, glyphTint))
                })
            }
            col.addView(circle)
            col.addView(TextView(activity).apply {
                text = label; setTextColor(Color.parseColor("#E2E8F0")); textSize = 10.4f; gravity = Gravity.CENTER
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(6), 0, 0)
            })
            appsRow.addView(col)
        }

        val invUrl = roomInviteUrl(room.code)
        val invText = "🎧 Join my Live Music Room \"${room.name}\" on NovaPulse!\n🔑 Code: ${room.code}\n🔗 $invUrl"

        addDockAction("Copy code", Color.parseColor("#1D2130"), Color.parseColor("#32FFFFFF"), "copy", Color.WHITE) {
            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Room Code", room.code))
            Toast.makeText(activity, "Room code ${room.code} copied!", Toast.LENGTH_SHORT).show()
            dlg.dismiss()
        }
        addDockAction("Copy link", Color.parseColor("#1D2130"), Color.parseColor("#32FFFFFF"), "link", Color.WHITE) {
            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Room Link", invUrl))
            Toast.makeText(activity, "Invite link copied!", Toast.LENGTH_SHORT).show()
            dlg.dismiss()
        }
        addDockAction("Pass card", Color.parseColor("#241F13"), Color.parseColor("#66D4AF37"), "sparkle", Color.parseColor("#F5D67B")) {
            dlg.dismiss()
            onOpenPosterCard?.invoke()
        }
        addDockAction("WhatsApp", Color.parseColor("#183825"), Color.parseColor("#8825D366"), "whatsapp", Color.parseColor("#25D366")) {
            dlg.dismiss()
            try {
                activity.startActivity(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"; putExtra(Intent.EXTRA_TEXT, invText); setPackage("com.whatsapp")
                })
            } catch (_: Throwable) {
                activity.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"; putExtra(Intent.EXTRA_TEXT, invText)
                }, "Share Room Invite"))
            }
        }
        addDockAction("Telegram", Color.parseColor("#122B3E"), Color.parseColor("#8829A9EB"), "telegram", Color.parseColor("#29A9EB")) {
            dlg.dismiss()
            try {
                activity.startActivity(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"; putExtra(Intent.EXTRA_TEXT, invText); setPackage("org.telegram.messenger")
                })
            } catch (_: Throwable) {
                activity.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"; putExtra(Intent.EXTRA_TEXT, invText)
                }, "Share Room Invite"))
            }
        }
        addDockAction("Share", Color.parseColor("#1D2130"), Color.parseColor("#38FFFFFF"), "share", Color.WHITE) {
            dlg.dismiss()
            try {
                activity.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"; putExtra(Intent.EXTRA_TEXT, invText)
                }, "Share Room Invite"))
            } catch (_: Throwable) {}
        }

        rootCard.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            addView(appsRow)
        })

        renderFriendsGrid()
        dlg.setContentView(rootCard)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, normalH)
            setDimAmount(0.72f)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        dlg.show()
        rootCard.translationY = dp(240).toFloat()
        rootCard.alpha = 0f
        rootCard.animate().translationY(0f).alpha(1f).setDuration(200L).setInterpolator(DecelerateInterpolator()).start()
    }

    // ================= NOVA AI DELEGATION (MOVED TO DEDICATED NovaAiAssistant.kt) =================

    fun openNovaAiChatSheet(
        activity: Activity,
        initialTrack: NovaTrack? = null,
        onPlaySong: (NovaTrack) -> Unit = { NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, it) },
        onOpenPlaylist: ((NovaSpotifyTasteEngine.UserPlaylist) -> Unit)? = null
    ) {
        NovaAiAssistant.openNovaAiChatSheet(activity, initialTrack, onPlaySong, onOpenPlaylist)
    }
}
