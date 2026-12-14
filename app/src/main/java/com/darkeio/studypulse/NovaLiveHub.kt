package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

/**
 * NovaLiveHub v5.5 — Flagship Glassmorphism Music Rooms & Live Radio Studio:
 * - Zero Clipboard Spam: reads clipboard ONLY when user taps the 1-tap Paste button!
 * - True Timestamp Position Sync (drift-compensated live playback sync like Spotify Jam)
 * - Crisp custom vector icons (zero raw emojis), album-art room cards, spring touch animations
 * - Signature-diffed UI rendering for locked 0% lag on every device
 */
object NovaLiveHub {

    data class MusicRoom(
        val id: String,
        val roomCode: String,
        val name: String,
        val hostUid: String,
        val hostName: String,
        val locked: Boolean,
        val trackId: String,
        val trackTitle: String,
        val trackArtist: String,
        val streamUrl: String,
        val artworkUrl: String,
        val isPlaying: Boolean,
        val positionMs: Long,
        val updatedAtMs: Long,
        val updatedBy: String,
        val memberCount: Int,
        val memberNames: List<String>
    )

    data class RadioStation(
        val id: String,
        val name: String,
        val genre: String,
        val streamUrl: String,
        val fromCloud: Boolean = false
    )

    private val defaultStations = listOf(
        RadioStation(
            id = "def_lofi_study",
            name = "Lo-Fi Study Beats",
            genre = "Focus • Chill Instrumental",
            streamUrl = "https://streams.ilovemusic.de/iloveradio17.mp3",
            fromCloud = false
        ),
        RadioStation(
            id = "def_chill_lounge",
            name = "Midnight Chill Lounge",
            genre = "Ambient • Late Night Study",
            streamUrl = "https://streams.ilovemusic.de/iloveradio7.mp3",
            fromCloud = false
        ),
        RadioStation(
            id = "def_soma_groove",
            name = "Groove Salad Focus",
            genre = "Downtempo • Deep Work",
            streamUrl = "https://ice1.somafm.com/groovesalad-128-mp3",
            fromCloud = false
        ),
        RadioStation(
            id = "def_soma_drone",
            name = "Space Station Study",
            genre = "Ambient • Zero Distraction",
            streamUrl = "https://ice1.somafm.com/spacestation-128-mp3",
            fromCloud = false
        ),
        RadioStation(
            id = "def_hindi_hits",
            name = "Radio Mirchi & Bollywood Mix",
            genre = "Hindi • Desi Vibes",
            streamUrl = "https://stream.zeno.fm/0r0xa792kwzuv",
            fromCloud = false
        )
    )

    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val WEB_BRIDGE_BASE = "https://getnovapulse.vercel.app/"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val radioLock = Any()
    private val radioToken = AtomicLong(0L)
    private var radioPlayer: MediaPlayer? = null
    private var radioTimeoutRunnable: Runnable? = null

    @Volatile
    var activeRadioStation: RadioStation? = null
        private set

    @Volatile
    var isRadioPlaying: Boolean = false
        private set

    @Volatile
    var isRadioBuffering: Boolean = false
        private set

    @Volatile
    private var radioStatusText: String = "Tap any station below to tune in live"

    @Volatile
    private var roomsList: List<MusicRoom> = emptyList()

    @Volatile
    private var cloudStationsList: List<RadioStation> = emptyList()

    @Volatile
    private var activeRoomId: String? = null

    @Volatile
    private var activeRoomData: MusicRoom? = null

    @Volatile
    private var lastSyncedRoomTrackKey: String = ""

    @Volatile
    private var suppressOutboundSyncUntilMs: Long = 0L

    @Volatile
    private var lastBroadcastSignature: String = ""

    private var roomsListListener: ValueEventListener? = null
    private var stationsListListener: ValueEventListener? = null
    private var activeRoomListener: ValueEventListener? = null
    private var uiRefreshCallback: (() -> Unit)? = null
    private var roomStatusChangedCallback: (() -> Unit)? = null
    private var musicEngineHooked = false

    private val novaMusicSyncListener: (NovaTrack?, Boolean) -> Unit = { track, playing ->
        if (playing && (isRadioPlaying || isRadioBuffering)) {
            stopRadioInternal("Paused for NovaMusic")
        }

        val room = activeRoomData
        val now = System.currentTimeMillis()
        if (room != null && canCurrentUserControlRoom(room) && now >= suppressOutboundSyncUntilMs) {
            if (track != null && !track.isLocal && track.streamUrl.startsWith("http")) {
                val cleanArtist = track.artist.substringBefore(" • Room:").trim()
                val alreadySame = (room.trackId == track.id && room.streamUrl == track.streamUrl && room.isPlaying == playing)
                val sig = "${room.id}|${track.id}|${track.streamUrl}|$playing"
                if (!alreadySame && sig != lastBroadcastSignature) {
                    lastBroadcastSignature = sig
                    pushTrackStateQuietly(room, track.copy(artist = cleanArtist), playing)
                }
            }
        }
    }

    private fun ensureMusicEngineHooked() {
        if (!musicEngineHooked) {
            musicEngineHooked = true
            NovaMusicEngine.addListener(novaMusicSyncListener)
        }
    }

    fun setRoomStatusListener(cb: (() -> Unit)?) {
        roomStatusChangedCallback = cb
    }

    fun getAllRadioStations(): List<RadioStation> {
        return if (cloudStationsList.isNotEmpty()) cloudStationsList else defaultStations
    }

    fun getActiveRoom(): MusicRoom? = activeRoomData

    private fun notifyUi() {
        mainHandler.post {
            try {
                uiRefreshCallback?.invoke()
            } catch (_: Throwable) {
            }
            try {
                roomStatusChangedCallback?.invoke()
            } catch (_: Throwable) {
            }
        }
    }

    // ================= INVITE LINK & ROOM CODE HELPERS =================

    private fun generateRoomCode(): String {
        val sb = StringBuilder(6)
        repeat(6) {
            sb.append(CODE_ALPHABET[Random.nextInt(CODE_ALPHABET.length)])
        }
        return sb.toString()
    }

    fun buildInviteLink(room: MusicRoom): String {
        val code = room.roomCode.ifBlank { room.id }
        val activeBase = NovaPyqHub.getActiveShareBaseUrl()
            .trim()
            .ifBlank { WEB_BRIDGE_BASE }
            .let { if (it.endsWith("/")) it else "$it/" }
        return "${activeBase}?room=${Uri.encode(code)}"
    }

    fun extractInviteToken(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()
        val queryRegex = Regex("""[?&](?:room|code)=([A-Za-z0-9_-]{4,24})""", RegexOption.IGNORE_CASE)
        queryRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.trim() }

        val urlRegex = Regex("""(?:novapulse://room/|https?://novapulse\.app/room/)([A-Za-z0-9_-]{4,24})""", RegexOption.IGNORE_CASE)
        urlRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.trim() }

        val codeRegex = Regex("""(?:code\s*[:#-]\s*)([A-Za-z0-9_-]{4,24})""", RegexOption.IGNORE_CASE)
        codeRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.trim() }

        val bare = trimmed.substringAfterLast('/').substringBefore('?').trim()
        if (bare.matches(Regex("""[A-Za-z0-9_-]{5,24}"""))) return bare
        return ""
    }

    fun readClipboardTokenExplicit(context: Context): String? {
        return try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
            val clip = cm.primaryClip ?: return null
            if (clip.itemCount <= 0) return null
            val txt = clip.getItemAt(0).coerceToText(context)?.toString() ?: return null
            val token = extractInviteToken(txt).uppercase(Locale.ENGLISH)
            if (token.length in 5..24) token else txt.trim().take(24).ifBlank { null }
        } catch (_: Throwable) {
            null
        }
    }

    fun shareRoomInvite(activity: Activity, room: MusicRoom) {
        val bridgeLink = buildInviteLink(room)
        val code = room.roomCode.ifBlank { room.id }
        val lockText = if (room.locked) "Host Only" else "Open (Anyone can play songs)"
        val text = buildString {
            append("🎵 Join my NovaPulse Music Room: ").append(room.name).append("\n")
            append("Mode: ").append(lockText).append(" • Code: ").append(code).append("\n\n")
            append("Tap to Join (or download NovaPulse App):\n")
            append(bridgeLink)
        }
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Join NovaPulse Music Room")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            activity.startActivity(Intent.createChooser(intent, "Share Room Invite Link"))
        } catch (_: Throwable) {
            copyRoomInvite(activity, room)
        }
    }

    fun copyRoomInvite(activity: Activity, room: MusicRoom) {
        val link = buildInviteLink(room)
        val code = room.roomCode.ifBlank { room.id }
        val clipText = "$link (Code: $code)"
        try {
            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("NovaPulse Room Invite", clipText))
            Toast.makeText(activity, "Invite Link & Code ($code) copied!", Toast.LENGTH_SHORT).show()
        } catch (_: Throwable) {
        }
    }

    fun joinRoomByInviteInput(context: Context, rawInput: String, onDone: (Boolean, String) -> Unit) {
        val token = extractInviteToken(rawInput)
        if (token.isEmpty()) {
            onDone(false, "Paste a valid Invite Link or Room Code")
            return
        }
        val tokenUpper = token.uppercase(Locale.ENGLISH)

        val cachedMatch = roomsList.firstOrNull {
            it.id == token || it.roomCode.equals(tokenUpper, ignoreCase = true)
        }
        if (cachedMatch != null) {
            joinMusicRoom(context, cachedMatch.id)
            onDone(true, "Joined room: ${cachedMatch.name}")
            return
        }

        try {
            FirebaseDatabase.getInstance().getReference("music_rooms").get()
                .addOnSuccessListener { snap ->
                    var found: MusicRoom? = null
                    for (child in snap.children) {
                        val parsed = parseRoomSnapshot(child) ?: continue
                        if (parsed.id == token || parsed.roomCode.equals(tokenUpper, ignoreCase = true)) {
                            found = parsed
                            break
                        }
                    }
                    if (found != null) {
                        joinMusicRoom(context, found.id)
                        onDone(true, "Joined room: ${found.name}")
                    } else {
                        onDone(false, "Room '$tokenUpper' not found or already closed")
                    }
                }
                .addOnFailureListener { e ->
                    onDone(false, "Could not join room: ${e.message}")
                }
        } catch (t: Throwable) {
            onDone(false, "Error: ${t.message}")
        }
    }

    // ================= BULLETPROOF LIVE RADIO ENGINE =================

    fun playRadioStation(context: Context, station: RadioStation) {
        val appCtx = context.applicationContext
        ensureMusicEngineHooked()

        if (activeRadioStation?.id == station.id && (isRadioPlaying || isRadioBuffering)) {
            stopRadioInternal("Radio stopped")
            return
        }

        try {
            if (NovaMusicEngine.isPlaying) {
                NovaMusicEngine.togglePlayPause(appCtx)
            }
        } catch (_: Throwable) {
        }

        val token = radioToken.incrementAndGet()
        releaseRadioPlayerLocked()

        activeRadioStation = station
        isRadioPlaying = false
        isRadioBuffering = true
        radioStatusText = "Tuning into ${station.name}..."
        notifyUi()

        cancelRadioTimeout()
        val watchdog = Runnable {
            if (token == radioToken.get() && isRadioBuffering) {
                releaseRadioPlayerLocked()
                isRadioBuffering = false
                isRadioPlaying = false
                radioStatusText = "${station.name} timed out. Try another station."
                notifyUi()
            }
        }
        radioTimeoutRunnable = watchdog
        mainHandler.postDelayed(watchdog, 12_000L)

        try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mp.setDataSource(station.streamUrl)
            mp.setOnPreparedListener { ready ->
                if (token != radioToken.get()) {
                    try { ready.release() } catch (_: Throwable) {}
                    return@setOnPreparedListener
                }
                cancelRadioTimeout()
                try {
                    ready.start()
                    isRadioBuffering = false
                    isRadioPlaying = true
                    radioStatusText = "ON AIR • ${station.name}"
                    notifyUi()
                } catch (_: Throwable) {
                    releaseRadioPlayerLocked()
                    isRadioBuffering = false
                    isRadioPlaying = false
                    radioStatusText = "Playback interrupted. Tap to retry."
                    notifyUi()
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                if (token != radioToken.get()) return@setOnErrorListener true
                cancelRadioTimeout()
                releaseRadioPlayerLocked()
                isRadioBuffering = false
                isRadioPlaying = false
                radioStatusText = "Station offline or network weak. Try another."
                notifyUi()
                true
            }
            mp.setOnCompletionListener {
                if (token != radioToken.get()) return@setOnCompletionListener
                cancelRadioTimeout()
                releaseRadioPlayerLocked()
                isRadioBuffering = false
                isRadioPlaying = false
                radioStatusText = "Stream ended. Tap station to reconnect."
                notifyUi()
            }
            synchronized(radioLock) {
                radioPlayer = mp
            }
            mp.prepareAsync()
        } catch (_: Throwable) {
            cancelRadioTimeout()
            releaseRadioPlayerLocked()
            isRadioBuffering = false
            isRadioPlaying = false
            radioStatusText = "Could not open stream. Check internet."
            notifyUi()
        }
    }

    fun stopRadio() {
        stopRadioInternal("Radio stopped")
    }

    private fun stopRadioInternal(statusMsg: String) {
        radioToken.incrementAndGet()
        cancelRadioTimeout()
        releaseRadioPlayerLocked()
        isRadioBuffering = false
        isRadioPlaying = false
        radioStatusText = statusMsg
        notifyUi()
    }

    private fun cancelRadioTimeout() {
        radioTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        radioTimeoutRunnable = null
    }

    private fun releaseRadioPlayerLocked() {
        synchronized(radioLock) {
            try { radioPlayer?.stop() } catch (_: Throwable) {}
            try { radioPlayer?.reset() } catch (_: Throwable) {}
            try { radioPlayer?.release() } catch (_: Throwable) {}
            radioPlayer = null
        }
    }

    fun addCloudRadioStation(name: String, genre: String, streamUrl: String, onDone: (Boolean, String) -> Unit) {
        if (!NovaCloudHub.isCurrentUserAdmin()) {
            onDone(false, "Only Admin can add global radio stations")
            return
        }
        val cleanName = name.trim()
        val cleanUrl = streamUrl.trim()
        if (cleanName.isEmpty() || !cleanUrl.startsWith("http")) {
            onDone(false, "Enter valid station name and https:// stream URL")
            return
        }
        try {
            val ref = FirebaseDatabase.getInstance().getReference("radio_stations").push()
            val map = hashMapOf<String, Any>(
                "name" to cleanName,
                "genre" to genre.trim().ifEmpty { "Live Radio" },
                "streamUrl" to cleanUrl
            )
            ref.setValue(map)
                .addOnSuccessListener { onDone(true, "Radio station added for all users!") }
                .addOnFailureListener { e -> onDone(false, "Error: ${e.message}") }
        } catch (t: Throwable) {
            onDone(false, "Error: ${t.message}")
        }
    }

    fun deleteCloudRadioStation(stationId: String, onDone: (Boolean, String) -> Unit) {
        if (!NovaCloudHub.isCurrentUserAdmin()) {
            onDone(false, "Admin access required")
            return
        }
        try {
            FirebaseDatabase.getInstance().getReference("radio_stations").child(stationId).removeValue()
                .addOnSuccessListener { onDone(true, "Station removed") }
                .addOnFailureListener { e -> onDone(false, "Failed: ${e.message}") }
        } catch (t: Throwable) {
            onDone(false, "Error: ${t.message}")
        }
    }

    // ================= PUBLIC MUSIC ROOMS (EXACT-SECOND SYNC) =================

    fun canCurrentUserControlRoom(room: MusicRoom): Boolean {
        val user = NovaCloudHub.getCurrentUser() ?: return false
        if (!room.locked) return true
        if (NovaCloudHub.isCurrentUserAdmin()) return true
        return room.hostUid == user.uid
    }

    fun isCurrentUserRoomHost(room: MusicRoom): Boolean {
        val user = NovaCloudHub.getCurrentUser() ?: return false
        return room.hostUid == user.uid || NovaCloudHub.isCurrentUserAdmin()
    }

    fun createMusicRoom(roomName: String, locked: Boolean, onDone: (Boolean, String, String?) -> Unit) {
        val user = NovaCloudHub.getCurrentUser()
        if (user == null) {
            onDone(false, "Please sign in with Google first", null)
            return
        }
        val cleanName = roomName.trim()
        if (cleanName.isEmpty()) {
            onDone(false, "Enter a room name", null)
            return
        }
        ensureMusicEngineHooked()
        val displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Student"
        val code = generateRoomCode()

        val cur = NovaMusicEngine.currentTrack
        val seedOnline = cur != null && !cur.isLocal && cur.streamUrl.startsWith("http")
        val curPos = if (seedOnline) NovaMusicEngine.getCurrentPositionMs().toLong() else 0L

        try {
            val db = FirebaseDatabase.getInstance()
            val ref = db.getReference("music_rooms").push()
            val roomId = ref.key ?: return
            val payload = hashMapOf<String, Any>(
                "roomCode" to code,
                "name" to cleanName,
                "hostUid" to user.uid,
                "hostName" to displayName,
                "locked" to locked,
                "trackId" to (if (seedOnline) cur!!.id else ""),
                "trackTitle" to (if (seedOnline) cur!!.title else "Waiting for first song"),
                "trackArtist" to (if (seedOnline) cur!!.artist.substringBefore(" • Room:").trim() else "Play any online song in NovaMusic"),
                "streamUrl" to (if (seedOnline) cur!!.streamUrl else ""),
                "artworkUrl" to (if (seedOnline) (cur!!.artworkUrl ?: "") else ""),
                "isPlaying" to (seedOnline && NovaMusicEngine.isPlaying),
                "positionMs" to curPos,
                "updatedAtMs" to System.currentTimeMillis(),
                "updatedBy" to displayName
            )
            ref.setValue(payload)
                .addOnSuccessListener {
                    ref.child("members").child(user.uid).setValue(displayName)
                    onDone(true, "Room '$cleanName' live! Code: $code", roomId)
                }
                .addOnFailureListener { e ->
                    onDone(false, "Failed: ${e.message}", null)
                }
        } catch (t: Throwable) {
            onDone(false, "Error: ${t.message}", null)
        }
    }

    fun joinMusicRoom(context: Context, roomId: String) {
        val appCtx = context.applicationContext
        ensureMusicEngineHooked()
        leaveCurrentRoom(silent = true)

        activeRoomId = roomId
        lastSyncedRoomTrackKey = ""
        lastBroadcastSignature = ""
        val user = NovaCloudHub.getCurrentUser()
        val displayName = user?.displayName ?: user?.email?.substringBefore("@") ?: "Guest"

        try {
            val roomRef = FirebaseDatabase.getInstance().getReference("music_rooms").child(roomId)
            if (user != null) {
                roomRef.child("members").child(user.uid).setValue(displayName)
                roomRef.child("members").child(user.uid).onDisconnect().removeValue()
            }

            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) {
                        activeRoomId = null
                        activeRoomData = null
                        notifyUi()
                        return
                    }
                    val room = parseRoomSnapshot(snapshot) ?: return
                    activeRoomData = room
                    syncPlaybackFromRoom(appCtx, room)
                    notifyUi()
                }

                override fun onCancelled(error: DatabaseError) {}
            }
            activeRoomListener = listener
            roomRef.addValueEventListener(listener)
        } catch (_: Throwable) {
        }
    }

    fun leaveCurrentRoom(silent: Boolean = false) {
        val roomId = activeRoomId
        val user = NovaCloudHub.getCurrentUser()
        if (roomId != null) {
            try {
                val roomRef = FirebaseDatabase.getInstance().getReference("music_rooms").child(roomId)
                activeRoomListener?.let { roomRef.removeEventListener(it) }
                if (user != null) {
                    roomRef.child("members").child(user.uid).removeValue()
                }
            } catch (_: Throwable) {
            }
        }
        activeRoomListener = null
        activeRoomId = null
        activeRoomData = null
        lastSyncedRoomTrackKey = ""
        lastBroadcastSignature = ""
        if (!silent) notifyUi()
    }

    fun toggleRoomLockMode(room: MusicRoom, onDone: (Boolean, String) -> Unit) {
        if (!isCurrentUserRoomHost(room)) {
            onDone(false, "Only room host can switch Lock / Unlock mode")
            return
        }
        val nextLocked = !room.locked
        try {
            FirebaseDatabase.getInstance().getReference("music_rooms")
                .child(room.id)
                .child("locked")
                .setValue(nextLocked)
                .addOnSuccessListener {
                    onDone(true, if (nextLocked) "Room Locked (Host Only)" else "Room Unlocked (Open to All)")
                }
                .addOnFailureListener { e -> onDone(false, "Failed: ${e.message}") }
        } catch (t: Throwable) {
            onDone(false, "Error: ${t.message}")
        }
    }

    fun deleteMusicRoom(room: MusicRoom, onDone: (Boolean, String) -> Unit) {
        if (!isCurrentUserRoomHost(room)) {
            onDone(false, "Only room host can close this room")
            return
        }
        leaveCurrentRoom(silent = true)
        try {
            FirebaseDatabase.getInstance().getReference("music_rooms").child(room.id).removeValue()
                .addOnSuccessListener {
                    notifyUi()
                    onDone(true, "Room closed")
                }
                .addOnFailureListener { e -> onDone(false, "Failed: ${e.message}") }
        } catch (t: Throwable) {
            onDone(false, "Error: ${t.message}")
        }
    }

    private fun pushTrackStateQuietly(room: MusicRoom, track: NovaTrack, playing: Boolean) {
        val user = NovaCloudHub.getCurrentUser()
        val who = user?.displayName ?: user?.email?.substringBefore("@") ?: "Member"
        val curPos = NovaMusicEngine.getCurrentPositionMs().toLong().coerceAtLeast(0L)
        try {
            val updates = hashMapOf<String, Any>(
                "trackId" to track.id,
                "trackTitle" to track.title,
                "trackArtist" to track.artist,
                "streamUrl" to track.streamUrl,
                "artworkUrl" to (track.artworkUrl ?: ""),
                "isPlaying" to playing,
                "positionMs" to curPos,
                "updatedAtMs" to System.currentTimeMillis(),
                "updatedBy" to who
            )
            FirebaseDatabase.getInstance().getReference("music_rooms")
                .child(room.id)
                .updateChildren(updates)
        } catch (_: Throwable) {
        }
    }

    fun toggleRoomPlayPause(room: MusicRoom, onDone: (Boolean, String) -> Unit) {
        if (!canCurrentUserControlRoom(room)) {
            onDone(false, "Room is locked — only host (${room.hostName}) can control playback")
            return
        }
        if (room.streamUrl.isBlank()) {
            onDone(false, "Play any online song in NovaMusic first")
            return
        }
        try {
            val nextPlay = !room.isPlaying
            val curPos = NovaMusicEngine.getCurrentPositionMs().toLong().coerceAtLeast(0L)
            FirebaseDatabase.getInstance().getReference("music_rooms")
                .child(room.id)
                .updateChildren(
                    hashMapOf<String, Any>(
                        "isPlaying" to nextPlay,
                        "positionMs" to curPos,
                        "updatedAtMs" to System.currentTimeMillis()
                    )
                )
                .addOnSuccessListener { onDone(true, if (nextPlay) "Resumed for everyone" else "Paused for everyone") }
                .addOnFailureListener { e -> onDone(false, "Failed: ${e.message}") }
        } catch (t: Throwable) {
            onDone(false, "Error: ${t.message}")
        }
    }

    private fun syncPlaybackFromRoom(appCtx: Context, room: MusicRoom) {
        if (room.streamUrl.isBlank()) return
        val key = "${room.trackId}|${room.streamUrl}|${room.isPlaying}|${room.updatedAtMs}"
        if (key == lastSyncedRoomTrackKey) return
        val prevTrackId = lastSyncedRoomTrackKey.substringBefore("|")
        lastSyncedRoomTrackKey = key

        if (isRadioPlaying || isRadioBuffering) {
            stopRadioInternal("Switched to Music Room")
        }

        val currentId = NovaMusicEngine.currentTrack?.id
        val currentUrl = NovaMusicEngine.currentTrack?.streamUrl
        suppressOutboundSyncUntilMs = System.currentTimeMillis() + 2200L

        val driftMs = if (room.isPlaying && room.updatedAtMs > 0L) {
            (System.currentTimeMillis() - room.updatedAtMs).coerceIn(0L, 480_000L)
        } else 0L
        val targetPosMs = (room.positionMs + driftMs).toInt().coerceAtLeast(0)

        if (room.trackId != prevTrackId || currentId != room.trackId || currentUrl != room.streamUrl) {
            if (room.isPlaying) {
                val track = NovaTrack(
                    id = room.trackId.ifBlank { "room_${room.updatedAtMs}" },
                    title = room.trackTitle,
                    artist = "${room.trackArtist} • Room: ${room.name}",
                    streamUrl = room.streamUrl,
                    artworkUrl = room.artworkUrl.ifBlank { null },
                    isLocal = false
                )
                NovaMusicEngine.playTrackAtPosition(appCtx, track, targetPosMs)
            }
        } else {
            val localPos = NovaMusicEngine.getCurrentPositionMs()
            if (room.isPlaying && kotlin.math.abs(localPos - targetPosMs) > 4500) {
                NovaMusicEngine.seekTo(targetPosMs)
            }
            if (room.isPlaying && !NovaMusicEngine.isPlaying && !NovaMusicEngine.isLoading) {
                NovaMusicEngine.togglePlayPause(appCtx)
            } else if (!room.isPlaying && NovaMusicEngine.isPlaying) {
                NovaMusicEngine.togglePlayPause(appCtx)
            }
        }
    }

    private fun parseRoomSnapshot(child: DataSnapshot): MusicRoom? {
        val id = child.key ?: return null
        val name = child.child("name").getValue(String::class.java) ?: return null
        val code = child.child("roomCode").getValue(String::class.java)?.takeIf { it.isNotBlank() }
            ?: id.takeLast(6).uppercase(Locale.ENGLISH)
        val hostUid = child.child("hostUid").getValue(String::class.java) ?: ""
        val hostName = child.child("hostName").getValue(String::class.java) ?: "Host"
        val locked = child.child("locked").getValue(Boolean::class.java) ?: true
        val trackId = child.child("trackId").getValue(String::class.java) ?: ""
        val trackTitle = child.child("trackTitle").getValue(String::class.java) ?: "Waiting for song"
        val trackArtist = child.child("trackArtist").getValue(String::class.java) ?: ""
        val streamUrl = child.child("streamUrl").getValue(String::class.java) ?: ""
        val artworkUrl = child.child("artworkUrl").getValue(String::class.java) ?: ""
        val isPlaying = child.child("isPlaying").getValue(Boolean::class.java) ?: false
        val posMs = child.child("positionMs").getValue(Long::class.java) ?: 0L
        val updatedAt = child.child("updatedAtMs").getValue(Long::class.java) ?: 0L
        val updatedBy = child.child("updatedBy").getValue(String::class.java) ?: hostName

        val membersSnap = child.child("members")
        val names = mutableListOf<String>()
        for (m in membersSnap.children) {
            val nm = m.getValue(String::class.java)?.trim()
            if (!nm.isNullOrBlank()) names.add(nm)
        }
        val memberCount = membersSnap.childrenCount.toInt().coerceAtLeast(1)

        return MusicRoom(
            id = id,
            roomCode = code,
            name = name,
            hostUid = hostUid,
            hostName = hostName,
            locked = locked,
            trackId = trackId,
            trackTitle = trackTitle,
            trackArtist = trackArtist,
            streamUrl = streamUrl,
            artworkUrl = artworkUrl,
            isPlaying = isPlaying,
            positionMs = posMs,
            updatedAtMs = updatedAt,
            updatedBy = updatedBy,
            memberCount = memberCount,
            memberNames = names
        )
    }

    fun attachDirectoryListeners() {
        ensureMusicEngineHooked()
        try {
            val db = FirebaseDatabase.getInstance()
            if (roomsListListener == null) {
                val rl = object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val list = mutableListOf<MusicRoom>()
                        for (child in snapshot.children) {
                            parseRoomSnapshot(child)?.let { list.add(it) }
                        }
                        roomsList = list.sortedByDescending { it.updatedAtMs }
                        notifyUi()
                    }

                    override fun onCancelled(error: DatabaseError) {}
                }
                roomsListListener = rl
                db.getReference("music_rooms").limitToLast(40).addValueEventListener(rl)
            }

            if (stationsListListener == null) {
                val sl = object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val list = mutableListOf<RadioStation>()
                        for (child in snapshot.children) {
                            val id = child.key ?: continue
                            val name = child.child("name").getValue(String::class.java) ?: continue
                            val genre = child.child("genre").getValue(String::class.java) ?: "Live Radio"
                            val url = child.child("streamUrl").getValue(String::class.java) ?: continue
                            if (url.startsWith("http")) {
                                list.add(RadioStation(id, name, genre, url, fromCloud = true))
                            }
                        }
                        cloudStationsList = list
                        notifyUi()
                    }

                    override fun onCancelled(error: DatabaseError) {}
                }
                stationsListListener = sl
                db.getReference("radio_stations").limitToLast(40).addValueEventListener(sl)
            }
        } catch (_: Throwable) {
        }
    }

    fun shutdown() {
        leaveCurrentRoom(silent = true)
        stopRadioInternal("Stopped")
        if (musicEngineHooked) {
            NovaMusicEngine.removeListener(novaMusicSyncListener)
            musicEngineHooked = false
        }
        try {
            val db = FirebaseDatabase.getInstance()
            roomsListListener?.let { db.getReference("music_rooms").removeEventListener(it) }
            stationsListListener?.let { db.getReference("radio_stations").removeEventListener(it) }
        } catch (_: Throwable) {
        }
        roomsListListener = null
        stationsListListener = null
        uiRefreshCallback = null
        roomStatusChangedCallback = null
    }

    // ================= CRISP VECTOR GLYPHS (ZERO EMOJIS!) =================

    private class LiveVectorDrawable(
        private val kind: String,
        private val tintColor: Int,
        private val stroke24: Float = 2.1f
    ) : Drawable() {
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = tintColor
            this.style = Paint.Style.STROKE
            this.strokeCap = Paint.Cap.ROUND
            this.strokeJoin = Paint.Join.ROUND
            this.strokeWidth = stroke24
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = tintColor
            this.style = Paint.Style.FILL
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val side = minOf(b.width(), b.height()).toFloat()
            val scale = side / 24f
            val dx = b.left + (b.width() - side) / 2f
            val dy = b.top + (b.height() - side) / 2f

            canvas.save()
            canvas.translate(dx, dy)
            canvas.scale(scale, scale)

            when (kind) {
                "lock" -> {
                    canvas.drawRoundRect(RectF(5f, 11f, 19f, 21f), 2.5f, 2.5f, strokePaint)
                    val shackle = Path().apply {
                        moveTo(8f, 11f)
                        lineTo(8f, 7.5f)
                        cubicTo(8f, 4.5f, 16f, 4.5f, 16f, 7.5f)
                        lineTo(16f, 11f)
                    }
                    canvas.drawPath(shackle, strokePaint)
                    canvas.drawCircle(12f, 16f, 1.3f, fillPaint)
                }
                "unlock" -> {
                    canvas.drawRoundRect(RectF(5f, 11f, 19f, 21f), 2.5f, 2.5f, strokePaint)
                    val shackle = Path().apply {
                        moveTo(8f, 11f)
                        lineTo(8f, 7.5f)
                        cubicTo(8f, 4.5f, 15.5f, 4.2f, 16.5f, 6.8f)
                    }
                    canvas.drawPath(shackle, strokePaint)
                    canvas.drawCircle(12f, 16f, 1.3f, fillPaint)
                }
                "plus" -> {
                    canvas.drawLine(12f, 5f, 12f, 19f, strokePaint)
                    canvas.drawLine(5f, 12f, 19f, 12f, strokePaint)
                }
                "link" -> {
                    canvas.drawRoundRect(RectF(3f, 8.5f, 12.5f, 15.5f), 3.5f, 3.5f, strokePaint)
                    canvas.drawRoundRect(RectF(11.5f, 8.5f, 21f, 15.5f), 3.5f, 3.5f, strokePaint)
                }
                "paste" -> {
                    canvas.drawRoundRect(RectF(6f, 5f, 18f, 20.5f), 2.2f, 2.2f, strokePaint)
                    canvas.drawRoundRect(RectF(9f, 3f, 15f, 6.5f), 1.2f, 1.2f, strokePaint)
                    canvas.drawLine(9.5f, 11.5f, 14.5f, 11.5f, strokePaint)
                    canvas.drawLine(9.5f, 15.5f, 13.5f, 15.5f, strokePaint)
                }
                "copy" -> {
                    canvas.drawRoundRect(RectF(8.5f, 8.5f, 19.5f, 19.5f), 2f, 2f, strokePaint)
                    val back = Path().apply {
                        moveTo(15.5f, 8.5f)
                        lineTo(15.5f, 5.5f)
                        lineTo(5.5f, 5.5f)
                        lineTo(5.5f, 15.5f)
                        lineTo(8.5f, 15.5f)
                    }
                    canvas.drawPath(back, strokePaint)
                }
                "share" -> {
                    canvas.drawCircle(17.5f, 6f, 2.3f, fillPaint)
                    canvas.drawCircle(6.5f, 12f, 2.3f, fillPaint)
                    canvas.drawCircle(17.5f, 18f, 2.3f, fillPaint)
                    canvas.drawLine(8.5f, 11f, 15.5f, 7f, strokePaint)
                    canvas.drawLine(8.5f, 13f, 15.5f, 17f, strokePaint)
                }
                "radio" -> {
                    canvas.drawCircle(12f, 13f, 2.4f, fillPaint)
                    canvas.drawArc(RectF(7f, 8f, 17f, 18f), 140f, 80f, false, strokePaint)
                    canvas.drawArc(RectF(7f, 8f, 17f, 18f), -40f, 80f, false, strokePaint)
                    canvas.drawArc(RectF(3.5f, 4.5f, 20.5f, 21.5f), 140f, 80f, false, strokePaint)
                    canvas.drawArc(RectF(3.5f, 4.5f, 20.5f, 21.5f), -40f, 80f, false, strokePaint)
                }
                "headphones" -> {
                    canvas.drawArc(RectF(4f, 4f, 20f, 20f), 180f, 180f, false, strokePaint)
                    canvas.drawRoundRect(RectF(3.5f, 12f, 7.5f, 19.5f), 2f, 2f, strokePaint)
                    canvas.drawRoundRect(RectF(16.5f, 12f, 20.5f, 19.5f), 2f, 2f, strokePaint)
                }
                "music" -> {
                    val stem = Path().apply {
                        moveTo(9f, 17.5f)
                        lineTo(9f, 6.2f)
                        lineTo(19f, 4.2f)
                        lineTo(19f, 15.5f)
                    }
                    canvas.drawPath(stem, strokePaint)
                    canvas.drawCircle(6.8f, 17.5f, 2.4f, fillPaint)
                    canvas.drawCircle(16.8f, 15.5f, 2.4f, fillPaint)
                }
                "wave" -> {
                    canvas.drawLine(4f, 10f, 4f, 14f, strokePaint)
                    canvas.drawLine(8f, 7f, 8f, 17f, strokePaint)
                    canvas.drawLine(12f, 4f, 12f, 20f, strokePaint)
                    canvas.drawLine(16f, 8f, 16f, 16f, strokePaint)
                    canvas.drawLine(20f, 10.5f, 20f, 13.5f, strokePaint)
                }
                "play" -> {
                    val p = Path().apply {
                        moveTo(7.5f, 5.5f)
                        lineTo(18.5f, 12f)
                        lineTo(7.5f, 18.5f)
                        close()
                    }
                    canvas.drawPath(p, fillPaint)
                }
                "pause" -> {
                    canvas.drawRoundRect(RectF(6.5f, 5.5f, 10.2f, 18.5f), 1.2f, 1.2f, fillPaint)
                    canvas.drawRoundRect(RectF(13.8f, 5.5f, 17.5f, 18.5f), 1.2f, 1.2f, fillPaint)
                }
                "close" -> {
                    canvas.drawLine(6.5f, 6.5f, 17.5f, 17.5f, strokePaint)
                    canvas.drawLine(17.5f, 6.5f, 6.5f, 17.5f, strokePaint)
                }
                "users" -> {
                    canvas.drawCircle(9.5f, 8.5f, 3f, strokePaint)
                    canvas.drawArc(RectF(4f, 13.5f, 15f, 21f), 180f, 180f, false, strokePaint)
                    canvas.drawCircle(16.5f, 9.5f, 2.2f, strokePaint)
                    canvas.drawArc(RectF(13.5f, 14.5f, 20.5f, 20.5f), 200f, 140f, false, strokePaint)
                }
            }
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {
            strokePaint.alpha = alpha
            fillPaint.alpha = alpha
        }

        override fun setColorFilter(cf: ColorFilter?) {
            strokePaint.colorFilter = cf
            fillPaint.colorFilter = cf
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    // ================= FLAGSHIP GLASSMORPHISM MUSIC ROOMS & LIVE RADIO UI =================

    @SuppressLint("ClickableViewAccessibility")
    fun buildLiveRoomsAndRadioOverlay(
        activity: Activity,
        rootFrame: FrameLayout,
        insertBefore: View,
        makeBackBtn: (() -> Unit) -> View,
        onClose: () -> Unit,
        onPickSongInMusicTab: () -> Unit = { onClose() }
    ): Triple<FrameLayout, (Int) -> Unit, () -> Unit> {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        fun clipRounded(view: View, cornerDp: Int) {
            val r = dp(cornerDp).toFloat()
            view.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, outline: Outline) {
                    outline.setRoundRect(0, 0, v.width, v.height, r)
                }
            }
            view.clipToOutline = true
        }

        fun iconView(kind: String, sizeDp: Int, color: Int, stroke: Float = 2.1f): ImageView {
            return ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
                setImageDrawable(LiveVectorDrawable(kind, color, stroke))
            }
        }

        fun applySpringTouch(target: View) {
            target.setOnTouchListener { v, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        v.animate().scaleX(0.96f).scaleY(0.96f).alpha(0.9f).setDuration(85L)
                            .setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(165L)
                            .setInterpolator(OvershootInterpolator(2.0f)).start()
                    }
                }
                false
            }
        }

        fun makeRipplePill(
            startHex: String,
            endHex: String,
            strokeHex: String? = null,
            cornerDp: Int = 16
        ): Drawable {
            val base = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor(startHex), Color.parseColor(endHex))
            ).apply {
                cornerRadius = dp(cornerDp).toFloat()
                if (strokeHex != null) setStroke(dp(1), Color.parseColor(strokeHex))
            }
            return RippleDrawable(ColorStateList.valueOf(Color.parseColor("#55FFFFFF")), base, null)
        }

        fun makeGlassCardBg(
            topHex: String = "#CC0C1D3A",
            botHex: String = "#CC061024",
            strokeHex: String = "#5538BDF8",
            cornerDp: Int = 20
        ): GradientDrawable {
            return GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor(topHex), Color.parseColor(botHex))
            ).apply {
                cornerRadius = dp(cornerDp).toFloat()
                setStroke(dp(1), Color.parseColor(strokeHex))
            }
        }

        val overlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#FF030917"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        // Ambient Cosmic Glass Backdrop (replaces flat boring black screen)
        val cosmicBg = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = 0.42f
        }
        try {
            Glide.with(activity)
                .load(R.drawable.bg_app_cosmic)
                .override(540, 1080)
                .format(DecodeFormat.PREFER_RGB_565)
                .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                .centerCrop()
                .into(cosmicBg)
        } catch (_: Throwable) {
            cosmicBg.setImageResource(R.drawable.bg_app_cosmic)
        }
        cosmicBg.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        val ambientScrim = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.parseColor("#B8040C1E"),
                    Color.parseColor("#D6030917"),
                    Color.parseColor("#F0030917")
                )
            )
        }
        overlay.addView(cosmicBg)
        overlay.addView(ambientScrim)

        val scroll = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            isSmoothScrollingEnabled = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val inner = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(14), dp(26), dp(14), dp(46))
        }

        // ---- TOP GLASS HEADER ----
        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(50))
        }
        val btnBack = makeBackBtn { onClose() }
        val headerTitleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        headerTitleCol.addView(TextView(activity).apply {
            text = "LIVE STUDIO"
            setTextColor(Color.WHITE)
            textSize = 15.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.14f
        })
        val tvHeaderSub = TextView(activity).apply {
            text = "Synced Rooms • 24/7 Streams"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 10.5f
        }
        headerTitleCol.addView(tvHeaderSub)

        val tvTopLiveChip = TextView(activity).apply {
            text = "0 LIVE"
            setTextColor(Color.parseColor("#4ADE80"))
            textSize = 9.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#22143B2E"))
                setStroke(dp(1), Color.parseColor("#884ADE80"))
            }
            setPadding(dp(9), dp(5), dp(9), dp(5))
        }
        topRow.addView(btnBack)
        topRow.addView(headerTitleCol)
        topRow.addView(tvTopLiveChip)
        inner.addView(topRow)

        // ---- GLASS SEGMENTED SWITCHER (MUSIC ROOMS | LIVE RADIO) ----
        val roomsPanel = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val radioPanel = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }

        val tabRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#CC08152C"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }

        val btnTabRooms = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val ivTabRooms = iconView("headphones", 15, Color.WHITE).apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(7)
        }
        val tvTabRooms = TextView(activity).apply {
            text = "Music Rooms"
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
        }
        btnTabRooms.addView(ivTabRooms)
        btnTabRooms.addView(tvTabRooms)

        val btnTabRadio = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val ivTabRadio = iconView("radio", 15, Color.parseColor("#FDE047")).apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(7)
        }
        val tvTabRadio = TextView(activity).apply {
            text = "Live Radio"
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
        }
        btnTabRadio.addView(ivTabRadio)
        btnTabRadio.addView(tvTabRadio)

        tabRow.addView(btnTabRooms)
        tabRow.addView(btnTabRadio)
        inner.addView(tabRow)

        fun selectSection(idx: Int) {
            val roomsActive = idx == 0
            btnTabRooms.background = if (roomsActive) {
                makeRipplePill("#38BDF8", "#0284C7", "#BAE6FD", 16)
            } else {
                GradientDrawable().apply { setColor(Color.TRANSPARENT) }
            }
            tvTabRooms.setTextColor(if (roomsActive) Color.WHITE else Color.parseColor("#94A3B8"))
            ivTabRooms.setImageDrawable(LiveVectorDrawable("headphones", if (roomsActive) Color.WHITE else Color.parseColor("#94A3B8")))

            btnTabRadio.background = if (!roomsActive) {
                makeRipplePill("#FDE047", "#F59E0B", "#FEF08A", 16)
            } else {
                GradientDrawable().apply { setColor(Color.TRANSPARENT) }
            }
            tvTabRadio.setTextColor(if (!roomsActive) Color.parseColor("#030917") else Color.parseColor("#FDE047"))
            ivTabRadio.setImageDrawable(LiveVectorDrawable("radio", if (!roomsActive) Color.parseColor("#030917") else Color.parseColor("#FDE047")))

            val showView = if (roomsActive) roomsPanel else radioPanel
            val hideView = if (roomsActive) radioPanel else roomsPanel
            hideView.visibility = View.GONE
            if (showView.visibility != View.VISIBLE) {
                showView.visibility = View.VISIBLE
                showView.alpha = 0f
                showView.translationY = dp(10).toFloat()
                showView.animate().alpha(1f).translationY(0f).setDuration(190L)
                    .setInterpolator(DecelerateInterpolator()).start()
            }
        }

        applySpringTouch(btnTabRooms)
        applySpringTouch(btnTabRadio)
        btnTabRooms.setOnClickListener { selectSection(0) }
        btnTabRadio.setOnClickListener { selectSection(1) }

        // ================== PANEL 0: FLAGSHIP MUSIC ROOMS ==================

        // 1. ACTIVE ROOM HERO STAGE (Shown when joined!)
        val activeRoomCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = makeGlassCardBg("#EB0D254D", "#EB050F24", "#BBFBBF24", 22)
            setPadding(dp(15), dp(15), dp(15), dp(15))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }
        activeRoomCard.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        roomsPanel.addView(activeRoomCard)

        // 2. SPOTLIGHT HERO BANNER (Photo-backed Glass Banner + Quick Toggle Pills for Create / Join)
        val heroBanner = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(158)
            ).apply { bottomMargin = dp(12) }
            background = makeGlassCardBg("#CC0A1C3A", "#CC040C1C", "#8838BDF8", 22)
        }
        clipRounded(heroBanner, 22)
        heroBanner.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        val heroImg = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val roomBgRes = activity.resources.getIdentifier("img_music_room_bg", "drawable", activity.packageName)
        val fallbackHero = if (roomBgRes != 0) roomBgRes else R.drawable.img_mix_card_bg
        try {
            Glide.with(activity)
                .load(fallbackHero)
                .override(760, 380)
                .format(DecodeFormat.PREFER_RGB_565)
                .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                .centerCrop()
                .into(heroImg)
        } catch (_: Throwable) {
            heroImg.setImageResource(fallbackHero)
        }

        val heroScrim = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(
                    Color.parseColor("#EB040B1B"),
                    Color.parseColor("#C206142B"),
                    Color.parseColor("#5506142B")
                )
            )
        }

        val heroInner = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }

        val heroTag = TextView(activity).apply {
            text = "REAL-TIME AUDIO SYNC"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 9.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        val heroTitle = TextView(activity).apply {
            text = "Listen Together Live"
            setTextColor(Color.WHITE)
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(2), 0, dp(2))
        }
        val heroSub = TextView(activity).apply {
            text = "Play any track in NovaMusic — friends hear the exact same beat in sync."
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11.5f
            setPadding(0, 0, 0, dp(12))
        }

        val heroActionRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val btnToggleCreate = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = makeRipplePill("#38BDF8", "#0284C7", "#BAE6FD", 16)
            setPadding(dp(14), dp(9), dp(15), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f).apply { marginEnd = dp(8) }
        }
        btnToggleCreate.addView(iconView("plus", 14, Color.WHITE, 2.4f).apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
        })
        btnToggleCreate.addView(TextView(activity).apply {
            text = "Create Room"
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
        })
        applySpringTouch(btnToggleCreate)

        val btnToggleJoin = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = makeRipplePill("#CC0A1C3A", "#CC061329", "#99FDE047", 16)
            setPadding(dp(14), dp(9), dp(14), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        btnToggleJoin.addView(iconView("link", 14, Color.parseColor("#FDE047")).apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
        })
        btnToggleJoin.addView(TextView(activity).apply {
            text = "Join Code"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
        })
        applySpringTouch(btnToggleJoin)

        heroActionRow.addView(btnToggleCreate)
        heroActionRow.addView(btnToggleJoin)
        heroInner.addView(heroTag)
        heroInner.addView(heroTitle)
        heroInner.addView(heroSub)
        heroInner.addView(heroActionRow)

        heroBanner.addView(heroImg)
        heroBanner.addView(heroScrim)
        heroBanner.addView(heroInner)
        roomsPanel.addView(heroBanner)

        // 3. COMPACT COLLAPSIBLE JOIN DRAWER (With 1-Tap Paste Button — ZERO automatic clipboard spam!)
        val joinDrawer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = makeGlassCardBg("#DD0B1E3D", "#DD061124", "#88FBBF24", 18)
            setPadding(dp(14), dp(13), dp(14), dp(13))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        val joinTopRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        joinTopRow.addView(TextView(activity).apply {
            text = "Join via Invite Link or Code"
            setTextColor(Color.WHITE)
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val btnCloseJoin = iconView("close", 18, Color.parseColor("#94A3B8")).apply {
            setPadding(dp(2), dp(2), dp(2), dp(2))
            setOnClickListener { joinDrawer.visibility = View.GONE }
        }
        joinTopRow.addView(btnCloseJoin)
        joinDrawer.addView(joinTopRow)

        val joinRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        val etInviteCode = EditText(activity).apply {
            hint = "Room code (e.g. NGXBUA)"
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            textSize = 13f
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_GO
            background = GradientDrawable().apply {
                cornerRadius = dp(13).toFloat()
                setColor(Color.parseColor("#B8030A18"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(12), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        }

        // Explicit 1-tap Paste button (NO background clipboard popup!)
        val btnPasteCode = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(6) }
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#CC14294A"))
                setStroke(dp(1), Color.parseColor("#667DD3FC"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                setImageDrawable(LiveVectorDrawable("paste", Color.parseColor("#7DD3FC")))
            })
            setOnClickListener {
                val pasted = readClipboardTokenExplicit(activity)
                if (!pasted.isNullOrBlank()) {
                    etInviteCode.setText(pasted)
                    etInviteCode.setSelection(pasted.length)
                } else {
                    Toast.makeText(activity, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                }
            }
        }
        applySpringTouch(btnPasteCode)

        val btnJoinByCode = TextView(activity).apply {
            text = "Join"
            setTextColor(Color.parseColor("#030917"))
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = makeRipplePill("#FDE047", "#F59E0B", null, 12)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            setOnClickListener {
                val input = etInviteCode.text.toString().trim()
                if (input.isEmpty()) {
                    Toast.makeText(activity, "Paste invite link or room code first", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                joinRoomByInviteInput(activity, input) { ok, msg ->
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    if (ok) {
                        etInviteCode.setText("")
                        joinDrawer.visibility = View.GONE
                    }
                }
            }
        }
        applySpringTouch(btnJoinByCode)
        joinRow.addView(etInviteCode)
        joinRow.addView(btnPasteCode)
        joinRow.addView(btnJoinByCode)
        joinDrawer.addView(joinRow)
        roomsPanel.addView(joinDrawer)

        // 4. COMPACT COLLAPSIBLE CREATE DRAWER (With Vector Lock/Unlock Cards)
        val createDrawer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = makeGlassCardBg("#DD0B1E3D", "#DD061124", "#8838BDF8", 18)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        val createTopRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        createTopRow.addView(TextView(activity).apply {
            text = "Start a New Music Room"
            setTextColor(Color.WHITE)
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        createTopRow.addView(iconView("close", 18, Color.parseColor("#94A3B8")).apply {
            setOnClickListener { createDrawer.visibility = View.GONE }
        })
        createDrawer.addView(createTopRow)

        val etRoomName = EditText(activity).apply {
            hint = "Room Name (e.g. Late Night Study Vibe)"
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            textSize = 13f
            setSingleLine(true)
            background = GradientDrawable().apply {
                cornerRadius = dp(13).toFloat()
                setColor(Color.parseColor("#B8030A18"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }

        var createLocked = true
        val modeRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }

        val btnModeLock = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5) }
        }
        val ivLockMode = iconView("lock", 15, Color.parseColor("#FDE047")).apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(7)
        }
        val tvLockMode = TextView(activity).apply {
            text = "Host Only"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
        }
        btnModeLock.addView(ivLockMode)
        btnModeLock.addView(tvLockMode)

        val btnModeUnlock = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(5) }
        }
        val ivUnlockMode = iconView("unlock", 15, Color.parseColor("#94A3B8")).apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(7)
        }
        val tvUnlockMode = TextView(activity).apply {
            text = "Open Room"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
        }
        btnModeUnlock.addView(ivUnlockMode)
        btnModeUnlock.addView(tvUnlockMode)

        fun updateCreateModePills() {
            btnModeLock.background = GradientDrawable().apply {
                cornerRadius = dp(13).toFloat()
                if (createLocked) {
                    setColor(Color.parseColor("#38FBBF24"))
                    setStroke(dp(1), Color.parseColor("#FDE047"))
                } else {
                    setColor(Color.parseColor("#88040C1C"))
                    setStroke(dp(1), Color.parseColor("#3364748B"))
                }
            }
            val lockCol = Color.parseColor(if (createLocked) "#FDE047" else "#94A3B8")
            tvLockMode.setTextColor(lockCol)
            ivLockMode.setImageDrawable(LiveVectorDrawable("lock", lockCol))

            btnModeUnlock.background = GradientDrawable().apply {
                cornerRadius = dp(13).toFloat()
                if (!createLocked) {
                    setColor(Color.parseColor("#3322C55E"))
                    setStroke(dp(1), Color.parseColor("#4ADE80"))
                } else {
                    setColor(Color.parseColor("#88040C1C"))
                    setStroke(dp(1), Color.parseColor("#3364748B"))
                }
            }
            val unlockCol = Color.parseColor(if (!createLocked) "#4ADE80" else "#94A3B8")
            tvUnlockMode.setTextColor(unlockCol)
            ivUnlockMode.setImageDrawable(LiveVectorDrawable("unlock", unlockCol))
        }

        applySpringTouch(btnModeLock)
        applySpringTouch(btnModeUnlock)
        btnModeLock.setOnClickListener {
            createLocked = true
            updateCreateModePills()
        }
        btnModeUnlock.setOnClickListener {
            createLocked = false
            updateCreateModePills()
        }
        updateCreateModePills()
        modeRow.addView(btnModeLock)
        modeRow.addView(btnModeUnlock)

        val btnCreateRoom = TextView(activity).apply {
            text = "Launch Live Room"
            setTextColor(Color.WHITE)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = makeRipplePill("#38BDF8", "#0284C7", "#BAE6FD", 14)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
            setOnClickListener {
                createMusicRoom(etRoomName.text.toString(), createLocked) { ok, msg, newRoomId ->
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    if (ok && newRoomId != null) {
                        etRoomName.setText("")
                        createDrawer.visibility = View.GONE
                        joinMusicRoom(activity, newRoomId)
                    }
                }
            }
        }
        applySpringTouch(btnCreateRoom)

        createDrawer.addView(etRoomName)
        createDrawer.addView(modeRow)
        createDrawer.addView(btnCreateRoom)
        roomsPanel.addView(createDrawer)

        fun toggleDrawer(target: View, other: View) {
            other.visibility = View.GONE
            if (target.visibility == View.VISIBLE) {
                target.visibility = View.GONE
            } else {
                target.visibility = View.VISIBLE
                target.alpha = 0f
                target.translationY = -dp(8).toFloat()
                target.animate().alpha(1f).translationY(0f).setDuration(180L)
                    .setInterpolator(DecelerateInterpolator()).start()
            }
        }
        btnToggleCreate.setOnClickListener { toggleDrawer(createDrawer, joinDrawer) }
        btnToggleJoin.setOnClickListener { toggleDrawer(joinDrawer, createDrawer) }

        // 5. LIVE PUBLIC ROOMS DIRECTORY HEADER
        val dirHeaderRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6); bottomMargin = dp(6) }
        }
        dirHeaderRow.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(4), dp(18)).apply { marginEnd = dp(8) }
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#FBBF24"))
            ).apply { cornerRadius = dp(4).toFloat() }
        })
        dirHeaderRow.addView(TextView(activity).apply {
            text = "Live Public Rooms"
            setTextColor(Color.WHITE)
            textSize = 15.5f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val tvRoomsCountPill = TextView(activity).apply {
            text = "0 Active"
            setTextColor(Color.parseColor("#4ADE80"))
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#26143B2E"))
                setStroke(dp(1), Color.parseColor("#6622C55E"))
            }
            setPadding(dp(9), dp(4), dp(9), dp(4))
        }
        dirHeaderRow.addView(tvRoomsCountPill)
        roomsPanel.addView(dirHeaderRow)

        val roomsDirectoryContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }
        roomsPanel.addView(roomsDirectoryContainer)

        // ================== PANEL 1: FLAGSHIP LIVE RADIO STUDIO ==================

        val radioHeroCard = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeGlassCardBg("#E610264C", "#E6061124", "#BBFBBF24", 20)
            setPadding(dp(14), dp(15), dp(12), dp(15))
        }
        radioHeroCard.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        val radioDisc = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)).apply { marginEnd = dp(12) }
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#D97706"))
            ).apply { shape = GradientDrawable.OVAL }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)
                setImageDrawable(LiveVectorDrawable("radio", Color.parseColor("#030917"), 2.3f))
            })
        }
        val radioStatusCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val tvRadioNowTitle = TextView(activity).apply {
            text = "NovaPulse Live Radio"
            setTextColor(Color.WHITE)
            textSize = 15.5f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val tvRadioNowSub = TextView(activity).apply {
            text = radioStatusText
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 11.5f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(3), 0, 0)
        }
        radioStatusCol.addView(tvRadioNowTitle)
        radioStatusCol.addView(tvRadioNowSub)

        val radioSpinner = ProgressBar(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(8) }
            indeterminateTintList = ColorStateList.valueOf(Color.parseColor("#FDE047"))
            visibility = View.GONE
        }
        val btnRadioStop = TextView(activity).apply {
            text = "STOP"
            setTextColor(Color.parseColor("#FCA5A5"))
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#3B1219"))
                setStroke(dp(1), Color.parseColor("#F87171"))
            }
            setPadding(dp(12), dp(7), dp(12), dp(7))
            setOnClickListener { stopRadio() }
        }
        applySpringTouch(btnRadioStop)
        radioHeroCard.addView(radioDisc)
        radioHeroCard.addView(radioStatusCol)
        radioHeroCard.addView(radioSpinner)
        radioHeroCard.addView(btnRadioStop)
        radioPanel.addView(radioHeroCard)

        // Admin-Only Add Radio Station Card
        val adminAddStationCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (NovaCloudHub.isCurrentUserAdmin()) View.VISIBLE else View.GONE
            background = makeGlassCardBg("#CC0A1A36", "#CC050E20", "#55FBBF24", 18)
            setPadding(dp(13), dp(12), dp(13), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        adminAddStationCard.addView(TextView(activity).apply {
            text = "Admin: Add Live Radio Station"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
        })
        val etStName = EditText(activity).apply {
            hint = "Station Name (e.g. Study Lo-Fi FM)"
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setSingleLine(true)
        }
        val etStGenre = EditText(activity).apply {
            hint = "Genre (e.g. Hindi Chill / Instrumental)"
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setSingleLine(true)
        }
        val etStUrl = EditText(activity).apply {
            hint = "Direct MP3/AAC Stream URL (https://...)"
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setSingleLine(true)
        }
        val btnAddStation = TextView(activity).apply {
            text = "+ Add Station to Cloud"
            setTextColor(Color.parseColor("#030917"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = makeRipplePill("#FDE047", "#F59E0B", null, 12)
            setPadding(dp(10), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
            setOnClickListener {
                addCloudRadioStation(
                    etStName.text.toString(),
                    etStGenre.text.toString(),
                    etStUrl.text.toString()
                ) { ok, msg ->
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    if (ok) {
                        etStName.setText("")
                        etStGenre.setText("")
                        etStUrl.setText("")
                    }
                }
            }
        }
        applySpringTouch(btnAddStation)
        adminAddStationCard.addView(etStName)
        adminAddStationCard.addView(etStGenre)
        adminAddStationCard.addView(etStUrl)
        adminAddStationCard.addView(btnAddStation)
        radioPanel.addView(adminAddStationCard)

        val stationsContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        radioPanel.addView(stationsContainer)

        inner.addView(roomsPanel)
        inner.addView(radioPanel)
        scroll.addView(inner)
        overlay.addView(scroll)

        val idx = rootFrame.indexOfChild(insertBefore).coerceAtLeast(0)
        rootFrame.addView(overlay, idx)
        selectSection(0)

        // ================== 0% LAG SIGNATURE-DIFFED UI RENDERER ==================
        var lastActiveSig = ""
        var lastDirectorySig = ""
        var lastRadioSig = ""

        val renderAll: () -> Unit = {
            val isAdminNow = NovaCloudHub.isCurrentUserAdmin()
            adminAddStationCard.visibility = if (isAdminNow) View.VISIBLE else View.GONE
            tvTopLiveChip.text = "${roomsList.size} LIVE"
            tvRoomsCountPill.text = "${roomsList.size} Active"

            // 1. DIFFED ACTIVE ROOM STAGE
            val joined = activeRoomData
            val activeSig = if (joined == null) "NONE" else {
                "${joined.id}|${joined.locked}|${joined.trackId}|${joined.trackTitle}|${joined.isPlaying}|${joined.memberCount}|${joined.memberNames.joinToString(",")}|$isAdminNow|${NovaPyqHub.getActiveShareBaseUrl()}"
            }
            if (activeSig != lastActiveSig) {
                lastActiveSig = activeSig
                if (joined == null) {
                    activeRoomCard.visibility = View.GONE
                    heroBanner.visibility = View.VISIBLE
                } else {
                    heroBanner.visibility = View.GONE
                    joinDrawer.visibility = View.GONE
                    createDrawer.visibility = View.GONE
                    activeRoomCard.visibility = View.VISIBLE
                    activeRoomCard.removeAllViews()

                    val canControl = canCurrentUserControlRoom(joined)
                    val isHost = isCurrentUserRoomHost(joined)

                    // Top Status Row
                    val topStatusRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    val liveChip = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(Color.parseColor("#22143B2E"))
                            setStroke(dp(1), Color.parseColor("#4ADE80"))
                        }
                        setPadding(dp(8), dp(4), dp(8), dp(4))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { marginEnd = dp(8) }
                    }
                    liveChip.addView(View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).apply { marginEnd = dp(5) }
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(Color.parseColor("#4ADE80"))
                        }
                    })
                    liveChip.addView(TextView(activity).apply {
                        text = "LIVE"
                        setTextColor(Color.parseColor("#4ADE80"))
                        textSize = 9.5f
                        setTypeface(null, Typeface.BOLD)
                    })

                    val tvRoomHeading = TextView(activity).apply {
                        text = joined.name
                        setTextColor(Color.WHITE)
                        textSize = 18f
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                    }
                    val btnLeave = TextView(activity).apply {
                        text = "Leave"
                        setTextColor(Color.parseColor("#FCA5A5"))
                        textSize = 11f
                        setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(12).toFloat()
                            setColor(Color.parseColor("#3B1219"))
                            setStroke(dp(1), Color.parseColor("#F87171"))
                        }
                        setPadding(dp(12), dp(6), dp(12), dp(6))
                        setOnClickListener { leaveCurrentRoom(silent = false) }
                    }
                    applySpringTouch(btnLeave)
                    topStatusRow.addView(liveChip)
                    topStatusRow.addView(tvRoomHeading)
                    topStatusRow.addView(btnLeave)
                    activeRoomCard.addView(topStatusRow)

                    // Meta Row with Crisp Vector Icons
                    val metaRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(8) }
                    }
                    val lockBadge = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(Color.parseColor(if (joined.locked) "#33FBBF24" else "#2222C55E"))
                            setStroke(dp(1), Color.parseColor(if (joined.locked) "#88FBBF24" else "#664ADE80"))
                        }
                        setPadding(dp(8), dp(4), dp(9), dp(4))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { marginEnd = dp(8) }
                    }
                    val modeTint = Color.parseColor(if (joined.locked) "#FDE047" else "#4ADE80")
                    lockBadge.addView(iconView(if (joined.locked) "lock" else "unlock", 12, modeTint).apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(5)
                    })
                    lockBadge.addView(TextView(activity).apply {
                        text = if (joined.locked) "Host Only" else "Open Room"
                        setTextColor(modeTint)
                        textSize = 10.5f
                        setTypeface(null, Typeface.BOLD)
                    })
                    metaRow.addView(lockBadge)
                    metaRow.addView(iconView("users", 13, Color.parseColor("#7DD3FC")).apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(5)
                    })
                    metaRow.addView(TextView(activity).apply {
                        text = "${joined.memberCount} live • Host: ${joined.hostName}"
                        setTextColor(Color.parseColor("#CBD5E1"))
                        textSize = 11f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    activeRoomCard.addView(metaRow)

                    // Visual Now-Playing Stage
                    val npCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(16).toFloat()
                            setColor(Color.parseColor("#CC040B1B"))
                            setStroke(dp(1), Color.parseColor("#7738BDF8"))
                        }
                        setPadding(dp(10), dp(10), dp(10), dp(10))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(12) }
                    }
                    val ivArt = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(62), dp(62)).apply { marginEnd = dp(12) }
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        setImageResource(R.drawable.img_music_cover_default)
                    }
                    clipRounded(ivArt, 14)
                    if (joined.artworkUrl.isNotBlank()) {
                        try {
                            Glide.with(activity)
                                .load(Uri.parse(joined.artworkUrl))
                                .override(160, 160)
                                .format(DecodeFormat.PREFER_RGB_565)
                                .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                                .dontAnimate()
                                .centerCrop()
                                .error(R.drawable.img_music_cover_default)
                                .into(ivArt)
                        } catch (_: Throwable) {
                        }
                    }

                    val npTextCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                    }
                    npTextCol.addView(TextView(activity).apply {
                        text = if (joined.streamUrl.isBlank()) "WAITING FOR SONG" else if (joined.isPlaying) "SYNCED LIVE NOW" else "PAUSED IN ROOM"
                        setTextColor(Color.parseColor(if (joined.isPlaying) "#4ADE80" else "#7DD3FC"))
                        textSize = 9f
                        setTypeface(null, Typeface.BOLD)
                        letterSpacing = 0.12f
                    })
                    npTextCol.addView(TextView(activity).apply {
                        text = joined.trackTitle
                        setTextColor(Color.WHITE)
                        textSize = 15f
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(0, dp(2), 0, 0)
                    })
                    npTextCol.addView(TextView(activity).apply {
                        text = if (joined.streamUrl.isBlank()) {
                            "Pick any online song in NovaMusic"
                        } else {
                            "${joined.trackArtist.ifBlank { "Online Track" }} • By ${joined.updatedBy}"
                        }
                        setTextColor(Color.parseColor("#94A3B8"))
                        textSize = 11f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(0, dp(2), 0, 0)
                    })

                    npCard.addView(ivArt)
                    npCard.addView(npTextCol)

                    if (canControl && joined.streamUrl.isNotBlank()) {
                        val btnPlayToggle = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
                            background = makeRipplePill("#38BDF8", "#0284C7", "#BAE6FD", 21)
                            addView(ImageView(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                                setImageDrawable(LiveVectorDrawable(if (joined.isPlaying) "pause" else "play", Color.WHITE))
                            })
                            setOnClickListener {
                                toggleRoomPlayPause(joined) { _, msg ->
                                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        applySpringTouch(btnPlayToggle)
                        npCard.addView(btnPlayToggle)
                    }
                    activeRoomCard.addView(npCard)

                    if (canControl) {
                        val btnPickSong = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER
                            background = makeRipplePill("#38BDF8", "#0284C7", "#BAE6FD", 14)
                            setPadding(dp(12), dp(11), dp(12), dp(11))
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { topMargin = dp(10) }
                            setOnClickListener { onPickSongInMusicTab() }
                        }
                        btnPickSong.addView(iconView("music", 15, Color.WHITE).apply {
                            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
                        })
                        btnPickSong.addView(TextView(activity).apply {
                            text = "Open NovaMusic & Play Song"
                            setTextColor(Color.WHITE)
                            textSize = 12.5f
                            setTypeface(null, Typeface.BOLD)
                        })
                        applySpringTouch(btnPickSong)
                        activeRoomCard.addView(btnPickSong)
                    }

                    // Invite Link & Room Code Strip
                    val inviteCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(14).toFloat()
                            setColor(Color.parseColor("#99040C1C"))
                            setStroke(dp(1), Color.parseColor("#55FBBF24"))
                        }
                        setPadding(dp(12), dp(10), dp(10), dp(10))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(10) }
                    }
                    val invCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                    }
                    invCol.addView(TextView(activity).apply {
                        text = "Room Code: ${joined.roomCode}"
                        setTextColor(Color.parseColor("#FDE047"))
                        textSize = 12.5f
                        setTypeface(null, Typeface.BOLD)
                    })
                    invCol.addView(TextView(activity).apply {
                        text = buildInviteLink(joined).removePrefix("https://").removePrefix("http://")
                        setTextColor(Color.parseColor("#94A3B8"))
                        textSize = 9.8f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })

                    val btnCopyLink = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(36), dp(34)).apply { marginEnd = dp(6) }
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(Color.parseColor("#1E3A5F"))
                            setStroke(dp(1), Color.parseColor("#5538BDF8"))
                        }
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                            setImageDrawable(LiveVectorDrawable("copy", Color.WHITE))
                        })
                        setOnClickListener { copyRoomInvite(activity, joined) }
                    }
                    applySpringTouch(btnCopyLink)

                    val btnShareLink = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER
                        background = makeRipplePill("#FDE047", "#F59E0B", null, 10)
                        setPadding(dp(11), dp(8), dp(11), dp(8))
                        setOnClickListener { shareRoomInvite(activity, joined) }
                    }
                    btnShareLink.addView(iconView("share", 13, Color.parseColor("#030917")).apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(5)
                    })
                    btnShareLink.addView(TextView(activity).apply {
                        text = "Share"
                        setTextColor(Color.parseColor("#030917"))
                        textSize = 11f
                        setTypeface(null, Typeface.BOLD)
                    })
                    applySpringTouch(btnShareLink)

                    inviteCard.addView(invCol)
                    inviteCard.addView(btnCopyLink)
                    inviteCard.addView(btnShareLink)
                    activeRoomCard.addView(inviteCard)

                    if (joined.memberNames.isNotEmpty()) {
                        activeRoomCard.addView(TextView(activity).apply {
                            text = "Listening now: ${joined.memberNames.take(8).joinToString(", ")}"
                            setTextColor(Color.parseColor("#94A3B8"))
                            textSize = 10.5f
                            maxLines = 2
                            ellipsize = TextUtils.TruncateAt.END
                            setPadding(dp(2), dp(8), dp(2), 0)
                        })
                    }

                    if (isHost) {
                        val hostRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { topMargin = dp(10) }
                        }
                        val btnSwitchLock = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER
                            background = GradientDrawable().apply {
                                cornerRadius = dp(12).toFloat()
                                setColor(Color.parseColor("#26FBBF24"))
                                setStroke(dp(1), Color.parseColor("#88FBBF24"))
                            }
                            setPadding(dp(8), dp(9), dp(8), dp(9))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.25f).apply { marginEnd = dp(6) }
                            setOnClickListener {
                                toggleRoomLockMode(joined) { _, msg ->
                                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        btnSwitchLock.addView(iconView(if (joined.locked) "unlock" else "lock", 13, Color.parseColor("#FDE047")).apply {
                            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
                        })
                        btnSwitchLock.addView(TextView(activity).apply {
                            text = if (joined.locked) "Unlock Room" else "Lock (Host Only)"
                            setTextColor(Color.parseColor("#FDE047"))
                            textSize = 11.5f
                            setTypeface(null, Typeface.BOLD)
                        })
                        applySpringTouch(btnSwitchLock)

                        val btnCloseRoom = TextView(activity).apply {
                            text = "Close Room"
                            setTextColor(Color.parseColor("#FCA5A5"))
                            textSize = 11.5f
                            setTypeface(null, Typeface.BOLD)
                            gravity = Gravity.CENTER
                            background = GradientDrawable().apply {
                                cornerRadius = dp(12).toFloat()
                                setColor(Color.parseColor("#3B1219"))
                                setStroke(dp(1), Color.parseColor("#88F87171"))
                            }
                            setPadding(dp(8), dp(9), dp(8), dp(9))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.75f)
                            setOnClickListener {
                                deleteMusicRoom(joined) { _, msg ->
                                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        applySpringTouch(btnCloseRoom)
                        hostRow.addView(btnSwitchLock)
                        hostRow.addView(btnCloseRoom)
                        activeRoomCard.addView(hostRow)
                    }
                }
            }

            // 2. DIFFED ALBUM-ART PUBLIC ROOMS DIRECTORY
            val dirSig = "$activeRoomId|" + roomsList.joinToString(";") {
                "${it.id}:${it.name}:${it.locked}:${it.memberCount}:${it.trackTitle}:${it.artworkUrl}:${it.isPlaying}"
            }
            if (dirSig != lastDirectorySig) {
                lastDirectorySig = dirSig
                roomsDirectoryContainer.removeAllViews()
                if (roomsList.isEmpty()) {
                    val emptyCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        background = makeGlassCardBg("#B80A1934", "#B8050E20", "#4438BDF8", 18)
                        setPadding(dp(18), dp(22), dp(18), dp(22))
                    }
                    emptyCard.addView(iconView("headphones", 28, Color.parseColor("#7DD3FC")).apply {
                        (layoutParams as LinearLayout.LayoutParams).bottomMargin = dp(8)
                    })
                    emptyCard.addView(TextView(activity).apply {
                        text = "No Live Rooms Right Now"
                        setTextColor(Color.WHITE)
                        textSize = 14f
                        setTypeface(null, Typeface.BOLD)
                    })
                    emptyCard.addView(TextView(activity).apply {
                        text = "Tap 'Create Room' above to start a live listening session with friends."
                        setTextColor(Color.parseColor("#94A3B8"))
                        textSize = 11.5f
                        gravity = Gravity.CENTER
                        setPadding(0, dp(3), 0, 0)
                    })
                    roomsDirectoryContainer.addView(emptyCard)
                } else {
                    for (r in roomsList) {
                        val isHere = activeRoomId == r.id
                        val card = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = makeGlassCardBg(
                                if (isHere) "#E6112E5B" else "#CC0B1C38",
                                if (isHere) "#E6071834" else "#CC050E20",
                                if (isHere) "#CCFBBF24" else "#5538BDF8",
                                18
                            )
                            setPadding(dp(10), dp(10), dp(10), dp(10))
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { topMargin = dp(8) }
                            setOnClickListener {
                                if (!isHere) {
                                    joinMusicRoom(activity, r.id)
                                    scroll.smoothScrollTo(0, 0)
                                }
                            }
                        }
                        applySpringTouch(card)

                        // Rounded 54dp Album Artwork Thumbnail
                        val artFrame = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(54), dp(54)).apply { marginEnd = dp(11) }
                        }
                        clipRounded(artFrame, 13)
                        val ivThumb = ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            setImageResource(R.drawable.img_music_cover_default)
                        }
                        if (r.artworkUrl.isNotBlank()) {
                            try {
                                Glide.with(activity)
                                    .load(Uri.parse(r.artworkUrl))
                                    .override(140, 140)
                                    .format(DecodeFormat.PREFER_RGB_565)
                                    .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                                    .dontAnimate()
                                    .centerCrop()
                                    .error(R.drawable.img_music_cover_default)
                                    .into(ivThumb)
                            } catch (_: Throwable) {
                            }
                        }
                        artFrame.addView(ivThumb)
                        if (r.isPlaying) {
                            artFrame.addView(View(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(10), dp(10), Gravity.TOP or Gravity.END).apply {
                                    topMargin = dp(5); marginEnd = dp(5)
                                }
                                background = GradientDrawable().apply {
                                    shape = GradientDrawable.OVAL
                                    setColor(Color.parseColor("#4ADE80"))
                                    setStroke(dp(1), Color.parseColor("#030917"))
                                }
                            })
                        }

                        val col = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                        }
                        val nameRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                        }
                        nameRow.addView(TextView(activity).apply {
                            text = r.name
                            setTextColor(Color.WHITE)
                            textSize = 14.5f
                            setTypeface(null, Typeface.BOLD)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        nameRow.addView(TextView(activity).apply {
                            text = r.roomCode
                            setTextColor(Color.parseColor("#FDE047"))
                            textSize = 9.5f
                            setTypeface(null, Typeface.BOLD)
                            background = GradientDrawable().apply {
                                cornerRadius = dp(7).toFloat()
                                setColor(Color.parseColor("#2E3B2809"))
                                setStroke(dp(1), Color.parseColor("#66FBBF24"))
                            }
                            setPadding(dp(6), dp(2), dp(6), dp(2))
                            layoutParams = LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { marginStart = dp(6) }
                        })

                        val metaSubRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { topMargin = dp(3) }
                        }
                        metaSubRow.addView(iconView(if (r.locked) "lock" else "unlock", 11, Color.parseColor(if (r.locked) "#FDE047" else "#4ADE80")).apply {
                            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(4)
                        })
                        metaSubRow.addView(TextView(activity).apply {
                            val modeStr = if (r.locked) "Host Only" else "Open"
                            text = "$modeStr • ${r.memberCount} live • ${r.hostName}"
                            setTextColor(Color.parseColor("#7DD3FC"))
                            textSize = 10.5f
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        })

                        val trackSubRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { topMargin = dp(3) }
                        }
                        trackSubRow.addView(iconView(if (r.isPlaying) "wave" else "music", 11, Color.parseColor(if (r.isPlaying) "#4ADE80" else "#94A3B8")).apply {
                            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(5)
                        })
                        trackSubRow.addView(TextView(activity).apply {
                            text = r.trackTitle
                            setTextColor(Color.parseColor("#CBD5E1"))
                            textSize = 11f
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        })

                        col.addView(nameRow)
                        col.addView(metaSubRow)
                        col.addView(trackSubRow)

                        val btnJoin = TextView(activity).apply {
                            text = if (isHere) "LIVE" else "JOIN"
                            setTextColor(if (isHere) Color.parseColor("#4ADE80") else Color.WHITE)
                            textSize = 11f
                            setTypeface(null, Typeface.BOLD)
                            background = if (isHere) {
                                GradientDrawable().apply {
                                    cornerRadius = dp(12).toFloat()
                                    setColor(Color.parseColor("#22143B2E"))
                                    setStroke(dp(1), Color.parseColor("#4ADE80"))
                                }
                            } else {
                                makeRipplePill("#38BDF8", "#0284C7", "#BAE6FD", 12)
                            }
                            setPadding(dp(14), dp(8), dp(14), dp(8))
                            setOnClickListener {
                                if (!isHere) {
                                    joinMusicRoom(activity, r.id)
                                    scroll.smoothScrollTo(0, 0)
                                }
                            }
                        }
                        applySpringTouch(btnJoin)

                        card.addView(artFrame)
                        card.addView(col)
                        card.addView(btnJoin)
                        roomsDirectoryContainer.addView(card)
                    }
                }
            }

            // 3. DIFFED LIVE RADIO STUDIO
            val stations = getAllRadioStations()
            val radioSig = "${activeRadioStation?.id}|$isRadioPlaying|$isRadioBuffering|$radioStatusText|$isAdminNow|" +
                stations.joinToString(";") { "${it.id}:${it.name}" }
            if (radioSig != lastRadioSig) {
                lastRadioSig = radioSig
                tvRadioNowTitle.text = activeRadioStation?.name ?: "NovaPulse Live Radio"
                tvRadioNowSub.text = radioStatusText
                radioSpinner.visibility = if (isRadioBuffering) View.VISIBLE else View.GONE
                btnRadioStop.visibility = if (isRadioPlaying || isRadioBuffering) View.VISIBLE else View.GONE

                stationsContainer.removeAllViews()
                for (st in stations) {
                    val isCur = activeRadioStation?.id == st.id && (isRadioPlaying || isRadioBuffering)
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = makeGlassCardBg(
                            if (isCur) "#DD132B52" else "#CC0A1934",
                            if (isCur) "#DD081732" else "#CC050E20",
                            if (isCur) "#CCFBBF24" else "#4438BDF8",
                            16
                        )
                        setPadding(dp(11), dp(11), dp(10), dp(11))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(8) }
                        setOnClickListener { playRadioStation(activity, st) }
                    }
                    applySpringTouch(row)

                    val emblem = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(11) }
                        background = GradientDrawable().apply {
                            cornerRadius = dp(12).toFloat()
                            setColor(Color.parseColor(if (isCur) "#33FBBF24" else "#2238BDF8"))
                            setStroke(dp(1), Color.parseColor(if (isCur) "#FDE047" else "#5538BDF8"))
                        }
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                            setImageDrawable(
                                LiveVectorDrawable(
                                    if (isCur && isRadioPlaying) "wave" else "radio",
                                    Color.parseColor(if (isCur) "#FDE047" else "#7DD3FC")
                                )
                            )
                        })
                    }

                    val col = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                    }
                    col.addView(TextView(activity).apply {
                        text = st.name
                        setTextColor(if (isCur) Color.parseColor("#FDE047") else Color.WHITE)
                        textSize = 14f
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    col.addView(TextView(activity).apply {
                        text = st.genre
                        setTextColor(Color.parseColor("#94A3B8"))
                        textSize = 10.5f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(0, dp(2), 0, 0)
                    })

                    val pill = TextView(activity).apply {
                        text = when {
                            isCur && isRadioBuffering -> "TUNING"
                            isCur && isRadioPlaying -> "ON AIR"
                            else -> "PLAY"
                        }
                        setTextColor(Color.parseColor(if (isCur) "#030917" else "#7DD3FC"))
                        textSize = 10.5f
                        setTypeface(null, Typeface.BOLD)
                        background = if (isCur) {
                            makeRipplePill("#FDE047", "#F59E0B", null, 12)
                        } else {
                            GradientDrawable().apply {
                                cornerRadius = dp(12).toFloat()
                                setColor(Color.parseColor("#152B49"))
                                setStroke(dp(1), Color.parseColor("#4438BDF8"))
                            }
                        }
                        setPadding(dp(11), dp(6), dp(11), dp(6))
                    }
                    row.addView(emblem)
                    row.addView(col)
                    row.addView(pill)

                    if (isAdminNow && st.fromCloud) {
                        row.addView(iconView("close", 16, Color.parseColor("#F87171")).apply {
                            setPadding(dp(8), dp(4), dp(2), dp(4))
                            setOnClickListener {
                                deleteCloudRadioStation(st.id) { _, m ->
                                    Toast.makeText(activity, m, Toast.LENGTH_SHORT).show()
                                }
                            }
                        })
                    }
                    stationsContainer.addView(row)
                }
            }
        }

        uiRefreshCallback = {
            if (!activity.isFinishing && !activity.isDestroyed && overlay.visibility == View.VISIBLE) {
                renderAll()
            }
        }

        return Triple(overlay, ::selectSection, renderAll)
    }
}
