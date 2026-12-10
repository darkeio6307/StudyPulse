package com.darkeio.studypulse

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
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
 * NovaLiveHub v2:
 * 1. Public Music Rooms — ZERO separate search bar! Whatever online song you play in NovaMusic
 *    automatically syncs live to everyone in your active room (Lock = Host only, Unlock = Anyone).
 * 2. Shareable Invite Link (https://novapulse.app/room/CODE & novapulse://room/CODE) + 6-char Room Code.
 * 3. Crystal-clear Flagship Active Room UI & Bulletproof Live Radio.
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
    private var radioStatusText: String = "Select any station to tune in live"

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

    /**
     * Global NovaMusicEngine hook:
     * 1. Auto-stops Live Radio if user plays a song in NovaMusic.
     * 2. Auto-broadcasts whatever online song user plays in NovaMusic directly into their Active Room!
     */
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

    private const val WEB_BRIDGE_BASE = "https://darkeio6307.github.io/StudyPulse/"

    fun buildInviteLink(room: MusicRoom): String {
        val code = room.roomCode.ifBlank { room.id }
        return "$WEB_BRIDGE_BASE?room=$code"
    }

    fun extractInviteToken(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()
        // 1. Query param ?room=CODE or &room=CODE (Smart Web Bridge)
        val queryRegex = Regex("""[?&](?:room|code)=([A-Za-z0-9_-]{4,24})""", RegexOption.IGNORE_CASE)
        queryRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.trim() }

        // 2. Direct scheme novapulse://room/CODE or https://novapulse.app/room/CODE
        val urlRegex = Regex("""(?:novapulse://room/|https?://novapulse\.app/room/)([A-Za-z0-9_-]{4,24})""", RegexOption.IGNORE_CASE)
        urlRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.trim() }

        // 3. Shared message text "Room Code: XXXXXX"
        val codeRegex = Regex("""(?:code\s*[:#-]\s*)([A-Za-z0-9_-]{4,24})""", RegexOption.IGNORE_CASE)
        codeRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.trim() }

        // 4. Bare 6-char room code
        val bare = trimmed.substringAfterLast('/').substringBefore('?').trim()
        if (bare.matches(Regex("""[A-Za-z0-9_-]{5,24}"""))) return bare
        return ""
    }

    fun detectClipboardRoomCode(context: Context): String? {
        return try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
            val clip = cm.primaryClip ?: return null
            if (clip.itemCount <= 0) return null
            val txt = clip.getItemAt(0).coerceToText(context)?.toString() ?: return null
            if (!txt.contains("novapulse", ignoreCase = true) &&
                !txt.contains("studypulse", ignoreCase = true) &&
                !txt.contains("Room Code", ignoreCase = true) &&
                !txt.matches(Regex("""^[A-Z0-9]{6}$"""))
            ) {
                return null
            }
            val token = extractInviteToken(txt).uppercase(Locale.ENGLISH)
            if (token.length in 5..24) token else null
        } catch (_: Throwable) {
            null
        }
    }

    fun shareRoomInvite(activity: Activity, room: MusicRoom) {
        val bridgeLink = buildInviteLink(room)
        val code = room.roomCode.ifBlank { room.id }
        val deepLink = "novapulse://room/$code"
        val lockText = if (room.locked) "Host Only" else "Open (Anyone can play songs)"
        val text = buildString {
            append("Join my NovaPulse Music Room: ").append(room.name).append("\n")
            append("Mode: ").append(lockText).append("\n\n")
            append("Tap to Join: ").append(bridgeLink).append("\n")
            append("Direct App Link: ").append(deepLink).append("\n")
            append("Room Code: ").append(code)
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

        // 1. Instant match from already-loaded directory
        val cachedMatch = roomsList.firstOrNull {
            it.id == token || it.roomCode.equals(tokenUpper, ignoreCase = true)
        }
        if (cachedMatch != null) {
            joinMusicRoom(context, cachedMatch.id)
            onDone(true, "Joined room: ${cachedMatch.name}")
            return
        }

        // 2. Live lookup in Firebase (works even immediately on cold app launch from deep link)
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
        radioStatusText = "Connecting to ${station.name}..."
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
                    try {
                        ready.release()
                    } catch (_: Throwable) {
                    }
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
            try {
                radioPlayer?.stop()
            } catch (_: Throwable) {
            }
            try {
                radioPlayer?.reset()
            } catch (_: Throwable) {
            }
            try {
                radioPlayer?.release()
            } catch (_: Throwable) {
            }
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

    // ================= PUBLIC MUSIC ROOMS (AUTO-SYNC WITH NOVAMUSIC) =================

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

        // If user already has an online song playing in NovaMusic, seed the room with it immediately!
        val cur = NovaMusicEngine.currentTrack
        val seedOnline = cur != null && !cur.isLocal && cur.streamUrl.startsWith("http")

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
                "trackTitle" to (if (seedOnline) cur!!.title else "No song playing yet"),
                "trackArtist" to (if (seedOnline) cur!!.artist.substringBefore(" • Room:").trim() else "Play any online song in NovaMusic"),
                "streamUrl" to (if (seedOnline) cur!!.streamUrl else ""),
                "artworkUrl" to (if (seedOnline) (cur!!.artworkUrl ?: "") else ""),
                "isPlaying" to (seedOnline && NovaMusicEngine.isPlaying),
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
                    onDone(true, if (nextLocked) "Room LOCKED (Only Host changes songs)" else "Room UNLOCKED (Everyone can play songs)")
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
        try {
            val updates = hashMapOf<String, Any>(
                "trackId" to track.id,
                "trackTitle" to track.title,
                "trackArtist" to track.artist,
                "streamUrl" to track.streamUrl,
                "artworkUrl" to (track.artworkUrl ?: ""),
                "isPlaying" to playing,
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
            onDone(false, "Room is LOCKED — only host (${room.hostName}) can control playback")
            return
        }
        if (room.streamUrl.isBlank()) {
            onDone(false, "Play any online song in NovaMusic first")
            return
        }
        try {
            val nextPlay = !room.isPlaying
            FirebaseDatabase.getInstance().getReference("music_rooms")
                .child(room.id)
                .updateChildren(
                    hashMapOf<String, Any>(
                        "isPlaying" to nextPlay,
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
        suppressOutboundSyncUntilMs = System.currentTimeMillis() + 2000L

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
                NovaMusicEngine.playFromQueue(appCtx, listOf(track), 0)
            }
        } else {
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
        val trackTitle = child.child("trackTitle").getValue(String::class.java) ?: "No song playing yet"
        val trackArtist = child.child("trackArtist").getValue(String::class.java) ?: ""
        val streamUrl = child.child("streamUrl").getValue(String::class.java) ?: ""
        val artworkUrl = child.child("artworkUrl").getValue(String::class.java) ?: ""
        val isPlaying = child.child("isPlaying").getValue(Boolean::class.java) ?: false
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

    // ================= FLAGSHIP MUSIC ROOMS & LIVE RADIO OVERLAY UI =================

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

        val scroll = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val inner = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(14), dp(22), dp(14), dp(42))
        }

        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        }
        val btnBack = makeBackBtn { onClose() }
        val tvTitle = TextView(activity).apply {
            text = "MUSIC ROOMS & RADIO"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.12f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(40)
            }
        }
        topRow.addView(btnBack)
        topRow.addView(tvTitle)
        inner.addView(topRow)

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
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#CC071326"))
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        val btnTabRooms = TextView(activity).apply {
            text = "Music Rooms"
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnTabRadio = TextView(activity).apply {
            text = "Live Radio"
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        tabRow.addView(btnTabRooms)
        tabRow.addView(btnTabRadio)
        inner.addView(tabRow)

        fun selectSection(idx: Int) {
            val roomsActive = idx == 0
            btnTabRooms.background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                if (roomsActive) {
                    colors = intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
                    orientation = GradientDrawable.Orientation.LEFT_RIGHT
                } else {
                    setColor(Color.TRANSPARENT)
                }
            }
            btnTabRooms.setTextColor(if (roomsActive) Color.WHITE else Color.parseColor("#94A3B8"))

            btnTabRadio.background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                if (!roomsActive) {
                    colors = intArrayOf(Color.parseColor("#FBBF24"), Color.parseColor("#D97706"))
                    orientation = GradientDrawable.Orientation.LEFT_RIGHT
                } else {
                    setColor(Color.TRANSPARENT)
                }
            }
            btnTabRadio.setTextColor(if (!roomsActive) Color.parseColor("#030917") else Color.parseColor("#FDE047"))

            roomsPanel.visibility = if (roomsActive) View.VISIBLE else View.GONE
            radioPanel.visibility = if (!roomsActive) View.VISIBLE else View.GONE
        }

        btnTabRooms.setOnClickListener { selectSection(0) }
        btnTabRadio.setOnClickListener { selectSection(1) }

        // ================== PANEL 0: CRYSTAL-CLEAR MUSIC ROOMS ==================

        // 1. ACTIVE ROOM HERO STAGE (Shown at the very top whenever user is inside a room!)
        val activeRoomCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#EE0B2246"), Color.parseColor("#EE061124"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#BBFBBF24"))
            }
            setPadding(dp(15), dp(15), dp(15), dp(15))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        roomsPanel.addView(activeRoomCard)

        // Auto-Clipboard Room Banner (detects copied room link/code automatically!)
        val clipJoinBanner = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#DD143B2E"), Color.parseColor("#DD0A2540"))
            ).apply {
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#4ADE80"))
            }
            setPadding(dp(12), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        val clipCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val tvClipTitle = TextView(activity).apply {
            text = "Invite Link Detected in Clipboard!"
            setTextColor(Color.parseColor("#4ADE80"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
        }
        val tvClipSub = TextView(activity).apply {
            text = "Room Code: ------"
            setTextColor(Color.WHITE)
            textSize = 11.5f
        }
        clipCol.addView(tvClipTitle)
        clipCol.addView(tvClipSub)
        val btnJoinClip = TextView(activity).apply {
            text = "Join Now"
            setTextColor(Color.parseColor("#030917"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#4ADE80"))
            }
            setPadding(dp(13), dp(8), dp(13), dp(8))
        }
        clipJoinBanner.addView(clipCol)
        clipJoinBanner.addView(btnJoinClip)
        roomsPanel.addView(clipJoinBanner)

        // 2. JOIN BY INVITE LINK OR CODE BAR
        val joinLinkCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#CC071326"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(14), dp(13), dp(14), dp(13))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        joinLinkCard.addView(TextView(activity).apply {
            text = "Join with Invite Link or Code"
            setTextColor(Color.WHITE)
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
        })
        joinLinkCard.addView(TextView(activity).apply {
            text = "Paste a friend's invite link or 6-letter room code"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11f
            setPadding(0, dp(2), 0, dp(9))
        })

        val joinRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val etInviteCode = EditText(activity).apply {
            hint = "Paste link or code (e.g. K7M9P2)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_GO
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val btnJoinByCode = TextView(activity).apply {
            text = "Join"
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
            ).apply { cornerRadius = dp(12).toFloat() }
            setPadding(dp(16), dp(10), dp(16), dp(10))
            setOnClickListener {
                val input = etInviteCode.text.toString().trim()
                if (input.isEmpty()) {
                    Toast.makeText(activity, "Paste invite link or room code first", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                joinRoomByInviteInput(activity, input) { ok, msg ->
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    if (ok) etInviteCode.setText("")
                }
            }
        }
        joinRow.addView(etInviteCode)
        joinRow.addView(btnJoinByCode)
        joinLinkCard.addView(joinRow)
        roomsPanel.addView(joinLinkCard)

        // 3. CREATE NEW ROOM CARD (Clear Side-by-Side Lock / Unlock Selector)
        val createCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#CC071326"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        createCard.addView(TextView(activity).apply {
            text = "Create Your Own Music Room"
            setTextColor(Color.WHITE)
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
        })
        createCard.addView(TextView(activity).apply {
            text = "Whatever song you play in NovaMusic plays live for everyone in your room!"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11f
            setPadding(0, dp(2), 0, dp(10))
        })

        val etRoomName = EditText(activity).apply {
            hint = "Room Name (e.g. Late Night Study Vibe)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 13f
            setSingleLine(true)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        var createLocked = true
        val modeRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        val btnModeLock = TextView(activity).apply {
            text = "🔒 Lock\nOnly Host changes"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(9), dp(8), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5) }
        }
        val btnModeUnlock = TextView(activity).apply {
            text = "🔓 Unlock\nAnyone can change"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(9), dp(8), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(5) }
        }

        fun updateCreateModePills() {
            btnModeLock.background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                if (createLocked) {
                    setColor(Color.parseColor("#38FBBF24"))
                    setStroke(dp(1), Color.parseColor("#FDE047"))
                } else {
                    setColor(Color.parseColor("#88040C1C"))
                    setStroke(dp(1), Color.parseColor("#3364748B"))
                }
            }
            btnModeLock.setTextColor(Color.parseColor(if (createLocked) "#FDE047" else "#94A3B8"))

            btnModeUnlock.background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                if (!createLocked) {
                    setColor(Color.parseColor("#3322C55E"))
                    setStroke(dp(1), Color.parseColor("#4ADE80"))
                } else {
                    setColor(Color.parseColor("#88040C1C"))
                    setStroke(dp(1), Color.parseColor("#3364748B"))
                }
            }
            btnModeUnlock.setTextColor(Color.parseColor(if (!createLocked) "#4ADE80" else "#94A3B8"))
        }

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
            text = "+ Create Room & Get Invite Link"
            setTextColor(Color.WHITE)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
            ).apply { cornerRadius = dp(14).toFloat() }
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
                        joinMusicRoom(activity, newRoomId)
                    }
                }
            }
        }

        createCard.addView(etRoomName)
        createCard.addView(modeRow)
        createCard.addView(btnCreateRoom)
        roomsPanel.addView(createCard)

        // 4. PUBLIC LIVE ROOMS DIRECTORY
        val dirHeaderRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(18); bottomMargin = dp(6) }
        }
        dirHeaderRow.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(4), dp(18)).apply { marginEnd = dp(8) }
            background = GradientDrawable().apply {
                cornerRadius = dp(4).toFloat()
                setColor(Color.parseColor("#38BDF8"))
            }
        })
        val tvRoomsDirTitle = TextView(activity).apply {
            text = "Live Public Rooms"
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvRoomsCountPill = TextView(activity).apply {
            text = "0 Live"
            setTextColor(Color.parseColor("#4ADE80"))
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#143B2E"))
                setStroke(dp(1), Color.parseColor("#22C55E"))
            }
            setPadding(dp(8), dp(3), dp(8), dp(3))
        }
        dirHeaderRow.addView(tvRoomsDirTitle)
        dirHeaderRow.addView(tvRoomsCountPill)
        roomsPanel.addView(dirHeaderRow)

        val roomsDirectoryContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }
        roomsPanel.addView(roomsDirectoryContainer)

        // ================== PANEL 1: BULLETPROOF LIVE RADIO ==================

        val radioStatusCard = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#DD0C2142"), Color.parseColor("#DD071326"))
            ).apply {
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.parseColor("#88FBBF24"))
            }
            setPadding(dp(14), dp(14), dp(12), dp(14))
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
        }
        val tvRadioNowSub = TextView(activity).apply {
            text = radioStatusText
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 11.5f
            setPadding(0, dp(3), 0, 0)
        }
        radioStatusCol.addView(tvRadioNowTitle)
        radioStatusCol.addView(tvRadioNowSub)

        val radioSpinner = ProgressBar(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(8) }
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
        radioStatusCard.addView(radioStatusCol)
        radioStatusCard.addView(radioSpinner)
        radioStatusCard.addView(btnRadioStop)
        radioPanel.addView(radioStatusCard)

        // Admin-Only Add Radio Station Card
        val adminAddStationCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (NovaCloudHub.isCurrentUserAdmin()) View.VISIBLE else View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#CC071326"))
                setStroke(dp(1), Color.parseColor("#55FBBF24"))
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        adminAddStationCard.addView(TextView(activity).apply {
            text = "Admin: Add Live Radio Station (Firebase)"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
        })
        val etStName = EditText(activity).apply {
            hint = "Station Name (e.g. Study Lo-Fi FM)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setSingleLine(true)
        }
        val etStGenre = EditText(activity).apply {
            hint = "Genre (e.g. Hindi Chill / Instrumental)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setSingleLine(true)
        }
        val etStUrl = EditText(activity).apply {
            hint = "Direct MP3/AAC Stream URL (https://...)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setSingleLine(true)
        }
        val btnAddStation = TextView(activity).apply {
            text = "+ Add Station to Firebase"
            setTextColor(Color.parseColor("#030917"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#FDE047"))
            }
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

        // ================== LIVE UI REFRESH RENDERER ==================
        val renderAll: () -> Unit = {
            adminAddStationCard.visibility = if (NovaCloudHub.isCurrentUserAdmin()) View.VISIBLE else View.GONE

            val detectedCode = detectClipboardRoomCode(activity)
            val alreadyInDetected = detectedCode != null && (
                activeRoomData?.roomCode.equals(detectedCode, ignoreCase = true) ||
                activeRoomId == detectedCode
            )
            if (detectedCode != null && !alreadyInDetected) {
                clipJoinBanner.visibility = View.VISIBLE
                tvClipSub.text = "Copied Room Code: $detectedCode"
                btnJoinClip.setOnClickListener {
                    joinRoomByInviteInput(activity, detectedCode) { ok, msg ->
                        Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                        if (ok) clipJoinBanner.visibility = View.GONE
                    }
                }
            } else {
                clipJoinBanner.visibility = View.GONE
            }

            // 1. RENDER CRYSTAL-CLEAR ACTIVE ROOM STAGE
            val joined = activeRoomData
            if (joined == null) {
                activeRoomCard.visibility = View.GONE
            } else {
                activeRoomCard.visibility = View.VISIBLE
                activeRoomCard.removeAllViews()

                val canControl = canCurrentUserControlRoom(joined)
                val isHost = isCurrentUserRoomHost(joined)

                // Top Status Row: ● LIVE + Room Name + Leave
                val topStatusRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val liveBadge = TextView(activity).apply {
                    text = "● LIVE"
                    setTextColor(Color.parseColor("#4ADE80"))
                    textSize = 9.5f
                    setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(Color.parseColor("#143B2E"))
                        setStroke(dp(1), Color.parseColor("#22C55E"))
                    }
                    setPadding(dp(8), dp(3), dp(8), dp(3))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(8) }
                }
                val tvRoomHeading = TextView(activity).apply {
                    text = joined.name
                    setTextColor(Color.WHITE)
                    textSize = 17f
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
                    setPadding(dp(11), dp(6), dp(11), dp(6))
                    setOnClickListener { leaveCurrentRoom(silent = false) }
                }
                topStatusRow.addView(liveBadge)
                topStatusRow.addView(tvRoomHeading)
                topStatusRow.addView(btnLeave)
                activeRoomCard.addView(topStatusRow)

                // Mode & Listeners Pills Row
                val metaPillsRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(8) }
                }
                metaPillsRow.addView(TextView(activity).apply {
                    text = if (joined.locked) "🔒 Host Only" else "🔓 Open to All"
                    setTextColor(Color.parseColor(if (joined.locked) "#FDE047" else "#4ADE80"))
                    textSize = 10.5f
                    setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(Color.parseColor(if (joined.locked) "#33FBBF24" else "#2222C55E"))
                        setStroke(dp(1), Color.parseColor(if (joined.locked) "#88FBBF24" else "#664ADE80"))
                    }
                    setPadding(dp(8), dp(4), dp(8), dp(4))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(6) }
                })
                metaPillsRow.addView(TextView(activity).apply {
                    text = "${joined.memberCount} Listening • Host: ${joined.hostName}"
                    setTextColor(Color.parseColor("#CBD5E1"))
                    textSize = 11f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                activeRoomCard.addView(metaPillsRow)

                // VISUAL NOW-PLAYING STAGE (Album Art + Track + Play/Pause)
                val npCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        setColor(Color.parseColor("#CC040C1C"))
                        setStroke(dp(1), Color.parseColor("#6638BDF8"))
                    }
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(12) }
                }
                val ivArt = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(58), dp(58)).apply { marginEnd = dp(12) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageResource(R.drawable.img_music_cover_default)
                }
                clipRounded(ivArt, 12)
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
                    text = if (joined.streamUrl.isBlank()) "WAITING FOR SONG" else if (joined.isPlaying) "NOW PLAYING LIVE" else "PAUSED IN ROOM"
                    setTextColor(Color.parseColor(if (joined.isPlaying) "#4ADE80" else "#7DD3FC"))
                    textSize = 9f
                    setTypeface(null, Typeface.BOLD)
                    letterSpacing = 0.1f
                })
                npTextCol.addView(TextView(activity).apply {
                    text = joined.trackTitle
                    setTextColor(Color.WHITE)
                    textSize = 14.5f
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
                    val btnPlayToggle = TextView(activity).apply {
                        text = if (joined.isPlaying) "⏸" else "▶"
                        setTextColor(Color.WHITE)
                        textSize = 16f
                        setTypeface(null, Typeface.BOLD)
                        gravity = Gravity.CENTER
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
                        ).apply { shape = GradientDrawable.OVAL }
                        layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
                        setOnClickListener {
                            toggleRoomPlayPause(joined) { _, msg ->
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    npCard.addView(btnPlayToggle)
                }
                activeRoomCard.addView(npCard)

                // CRYSTAL-CLEAR AUTO-SYNC GUIDE + 1-TAP BUTTON TO OPEN NOVAMUSIC (NO SEPARATE SEARCH BAR!)
                val guideBox = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(Color.parseColor(if (canControl) "#2238BDF8" else "#22FBBF24"))
                        setStroke(dp(1), Color.parseColor(if (canControl) "#6638BDF8" else "#66FBBF24"))
                    }
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(10) }
                }
                guideBox.addView(TextView(activity).apply {
                    text = if (canControl) {
                        "Auto-Sync ON: Play any online song in NovaMusic and it plays live here for everyone!"
                    } else {
                        "Listening live with ${joined.hostName}. Host has locked song controls."
                    }
                    setTextColor(Color.parseColor(if (canControl) "#BAE6FD" else "#FEF08A"))
                    textSize = 11.5f
                })

                if (canControl) {
                    guideBox.addView(TextView(activity).apply {
                        text = "Open NovaMusic & Play Song"
                        setTextColor(Color.WHITE)
                        textSize = 12.5f
                        setTypeface(null, Typeface.BOLD)
                        gravity = Gravity.CENTER
                        background = GradientDrawable(
                            GradientDrawable.Orientation.LEFT_RIGHT,
                            intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
                        ).apply { cornerRadius = dp(12).toFloat() }
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(8) }
                        setOnClickListener { onPickSongInMusicTab() }
                    })
                }
                activeRoomCard.addView(guideBox)

                // INVITE LINK & ROOM CODE STRIP (Share Link + Copy Link)
                val inviteCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(Color.parseColor("#99040C1C"))
                        setStroke(dp(1), Color.parseColor("#44FBBF24"))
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
                    text = "darkeio6307.github.io/StudyPulse/?room=${joined.roomCode}"
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 10f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })

                val btnCopyLink = TextView(activity).apply {
                    text = "Copy"
                    setTextColor(Color.WHITE)
                    textSize = 11f
                    setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(Color.parseColor("#1E3A5F"))
                        setStroke(dp(1), Color.parseColor("#5538BDF8"))
                    }
                    setPadding(dp(10), dp(7), dp(10), dp(7))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(6) }
                    setOnClickListener { copyRoomInvite(activity, joined) }
                }
                val btnShareLink = TextView(activity).apply {
                    text = "Share Link"
                    setTextColor(Color.parseColor("#030917"))
                    textSize = 11f
                    setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"))
                    ).apply { cornerRadius = dp(10).toFloat() }
                    setPadding(dp(11), dp(7), dp(11), dp(7))
                    setOnClickListener { shareRoomInvite(activity, joined) }
                }
                inviteCard.addView(invCol)
                inviteCard.addView(btnCopyLink)
                inviteCard.addView(btnShareLink)
                activeRoomCard.addView(inviteCard)

                // Live Listeners Names Strip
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

                // Host Controls: Switch Lock/Unlock + Close Room
                if (isHost) {
                    val hostRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(10) }
                    }
                    val btnSwitchLock = TextView(activity).apply {
                        text = if (joined.locked) "🔓 Unlock for Everyone" else "🔒 Lock (Host Only)"
                        setTextColor(Color.parseColor("#FDE047"))
                        textSize = 11.5f
                        setTypeface(null, Typeface.BOLD)
                        gravity = Gravity.CENTER
                        background = GradientDrawable().apply {
                            cornerRadius = dp(12).toFloat()
                            setColor(Color.parseColor("#26FBBF24"))
                            setStroke(dp(1), Color.parseColor("#88FBBF24"))
                        }
                        setPadding(dp(8), dp(9), dp(8), dp(9))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f).apply { marginEnd = dp(6) }
                        setOnClickListener {
                            toggleRoomLockMode(joined) { _, msg ->
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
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
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.8f)
                        setOnClickListener {
                            deleteMusicRoom(joined) { _, msg ->
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    hostRow.addView(btnSwitchLock)
                    hostRow.addView(btnCloseRoom)
                    activeRoomCard.addView(hostRow)
                }
            }

            // 2. RENDER PUBLIC ROOMS DIRECTORY
            tvRoomsCountPill.text = "${roomsList.size} Live"
            roomsDirectoryContainer.removeAllViews()
            if (roomsList.isEmpty()) {
                roomsDirectoryContainer.addView(TextView(activity).apply {
                    text = "No active public rooms yet. Create one above and share the invite link with friends!"
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 12f
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        setColor(Color.parseColor("#99071326"))
                        setStroke(dp(1), Color.parseColor("#3338BDF8"))
                    }
                    setPadding(dp(16), dp(18), dp(16), dp(18))
                })
            } else {
                for (r in roomsList) {
                    val isHere = activeRoomId == r.id
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable(
                            GradientDrawable.Orientation.LEFT_RIGHT,
                            if (isHere) intArrayOf(Color.parseColor("#DD0E2B54"), Color.parseColor("#DD071832"))
                            else intArrayOf(Color.parseColor("#CC08172E"), Color.parseColor("#CC050E20"))
                        ).apply {
                            cornerRadius = dp(16).toFloat()
                            setStroke(dp(1), Color.parseColor(if (isHere) "#BBFBBF24" else "#4438BDF8"))
                        }
                        setPadding(dp(12), dp(11), dp(10), dp(11))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(8) }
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
                        textSize = 14f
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
                            cornerRadius = dp(6).toFloat()
                            setColor(Color.parseColor("#26FBBF24"))
                        }
                        setPadding(dp(6), dp(2), dp(6), dp(2))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { marginStart = dp(6) }
                    })

                    col.addView(nameRow)
                    col.addView(TextView(activity).apply {
                        val lockTag = if (r.locked) "🔒 Host Only" else "🔓 Open"
                        text = "$lockTag • ${r.memberCount} live • Host: ${r.hostName}"
                        setTextColor(Color.parseColor("#7DD3FC"))
                        textSize = 10.5f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(0, dp(2), 0, 0)
                    })
                    col.addView(TextView(activity).apply {
                        text = "♪ ${r.trackTitle}"
                        setTextColor(Color.parseColor("#CBD5E1"))
                        textSize = 11f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(0, dp(2), 0, 0)
                    })

                    val btnJoin = TextView(activity).apply {
                        text = if (isHere) "ACTIVE" else "JOIN"
                        setTextColor(if (isHere) Color.parseColor("#4ADE80") else Color.WHITE)
                        textSize = 11f
                        setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(12).toFloat()
                            setColor(Color.parseColor(if (isHere) "#143B2E" else "#0284C7"))
                            if (isHere) setStroke(dp(1), Color.parseColor("#22C55E"))
                        }
                        setPadding(dp(13), dp(8), dp(13), dp(8))
                        setOnClickListener {
                            if (!isHere) {
                                joinMusicRoom(activity, r.id)
                                scroll.smoothScrollTo(0, 0)
                            }
                        }
                    }
                    card.addView(col)
                    card.addView(btnJoin)
                    roomsDirectoryContainer.addView(card)
                }
            }

            // 3. RENDER BULLETPROOF LIVE RADIO
            tvRadioNowTitle.text = activeRadioStation?.name ?: "NovaPulse Live Radio"
            tvRadioNowSub.text = radioStatusText
            radioSpinner.visibility = if (isRadioBuffering) View.VISIBLE else View.GONE
            btnRadioStop.visibility = if (isRadioPlaying || isRadioBuffering) View.VISIBLE else View.GONE

            stationsContainer.removeAllViews()
            val stations = getAllRadioStations()
            val isAdminNow = NovaCloudHub.isCurrentUserAdmin()
            for (st in stations) {
                val isCur = activeRadioStation?.id == st.id && (isRadioPlaying || isRadioBuffering)
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(15).toFloat()
                        setColor(Color.parseColor(if (isCur) "#CC14294A" else "#CC071326"))
                        setStroke(dp(1), Color.parseColor(if (isCur) "#BBFBBF24" else "#4438BDF8"))
                    }
                    setPadding(dp(12), dp(11), dp(10), dp(11))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(8) }
                    setOnClickListener { playRadioStation(activity, st) }
                }
                val col = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                }
                col.addView(TextView(activity).apply {
                    text = st.name
                    setTextColor(if (isCur) Color.parseColor("#FDE047") else Color.WHITE)
                    textSize = 13.5f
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
                })
                val pill = TextView(activity).apply {
                    text = when {
                        isCur && isRadioBuffering -> "TUNING..."
                        isCur && isRadioPlaying -> "ON AIR"
                        else -> "PLAY"
                    }
                    setTextColor(Color.parseColor(if (isCur) "#030917" else "#7DD3FC"))
                    textSize = 10.5f
                    setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(Color.parseColor(if (isCur) "#FDE047" else "#152B49"))
                    }
                    setPadding(dp(10), dp(6), dp(10), dp(6))
                }
                row.addView(col)
                row.addView(pill)

                if (isAdminNow && st.fromCloud) {
                    row.addView(TextView(activity).apply {
                        text = "✕"
                        setTextColor(Color.parseColor("#F87171"))
                        textSize = 14f
                        setTypeface(null, Typeface.BOLD)
                        setPadding(dp(10), dp(4), dp(4), dp(4))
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

        uiRefreshCallback = {
            if (!activity.isFinishing && !activity.isDestroyed && overlay.visibility == View.VISIBLE) {
                renderAll()
            }
        }

        return Triple(overlay, ::selectSection, renderAll)
    }
}
