package com.darkeio.studypulse

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * NovaLiveHub:
 * 1. Public Music Rooms (Any user can create/join; Lock Mode = host/admin only, Unlock Mode = any member can change songs)
 * 2. Bulletproof Live Radio (Firebase synced stations + safe fallbacks, timeout watchdog, zero crash/overlap)
 */
object NovaLiveHub {

    data class MusicRoom(
        val id: String,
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
        val memberCount: Int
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

    private var roomsListListener: ValueEventListener? = null
    private var stationsListListener: ValueEventListener? = null
    private var activeRoomListener: ValueEventListener? = null
    private var uiRefreshCallback: (() -> Unit)? = null
    private var musicEngineHooked = false

    private val musicConflictGuard: (NovaTrack?, Boolean) -> Unit = { _, playing ->
        if (playing && (isRadioPlaying || isRadioBuffering)) {
            stopRadioInternal("Paused for NovaMusic")
        }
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
        }
    }

    // ================= BULLETPROOF LIVE RADIO ENGINE =================

    fun playRadioStation(context: Context, station: RadioStation) {
        val appCtx = context.applicationContext
        if (!musicEngineHooked) {
            musicEngineHooked = true
            NovaMusicEngine.addListener(musicConflictGuard)
        }

        // Toggle off if tapping the currently playing station
        if (activeRadioStation?.id == station.id && (isRadioPlaying || isRadioBuffering)) {
            stopRadioInternal("Radio stopped")
            return
        }

        // Cleanly pause/stop regular song playback so two audio streams never clash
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

        // 12-second watchdog so a dead stream never hangs forever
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

    // ================= PUBLIC MUSIC ROOMS (LOCK / UNLOCK REALTIME SYNC) =================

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
        val displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Student"
        try {
            val db = FirebaseDatabase.getInstance()
            val ref = db.getReference("music_rooms").push()
            val roomId = ref.key ?: return
            val payload = hashMapOf<String, Any>(
                "name" to cleanName,
                "hostUid" to user.uid,
                "hostName" to displayName,
                "locked" to locked,
                "trackId" to "",
                "trackTitle" to "Waiting for first song...",
                "trackArtist" to "Search below to play together",
                "streamUrl" to "",
                "artworkUrl" to "",
                "isPlaying" to false,
                "updatedAtMs" to System.currentTimeMillis(),
                "updatedBy" to displayName
            )
            ref.setValue(payload)
                .addOnSuccessListener {
                    ref.child("members").child(user.uid).setValue(displayName)
                    onDone(true, "Room "$cleanName" created!", roomId)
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
        leaveCurrentRoom(silent = true)

        activeRoomId = roomId
        lastSyncedRoomTrackKey = ""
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
        if (!silent) notifyUi()
    }

    fun toggleRoomLockMode(room: MusicRoom, onDone: (Boolean, String) -> Unit) {
        if (!isCurrentUserRoomHost(room)) {
            onDone(false, "Only room host can change Lock / Unlock mode")
            return
        }
        val nextLocked = !room.locked
        try {
            FirebaseDatabase.getInstance().getReference("music_rooms")
                .child(room.id)
                .child("locked")
                .setValue(nextLocked)
                .addOnSuccessListener {
                    onDone(true, if (nextLocked) "Room LOCKED (Host only)" else "Room UNLOCKED (All members can change songs)")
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

    fun pushTrackToActiveRoom(room: MusicRoom, track: NovaTrack, onDone: (Boolean, String) -> Unit) {
        if (!canCurrentUserControlRoom(room)) {
            onDone(false, "Room is LOCKED — only host (${room.hostName}) can change songs")
            return
        }
        if (track.isLocal || !track.streamUrl.startsWith("http")) {
            onDone(false, "Pick an online song so everyone in the room can hear it")
            return
        }
        val user = NovaCloudHub.getCurrentUser()
        val who = user?.displayName ?: user?.email?.substringBefore("@") ?: "Member"
        try {
            val updates = hashMapOf<String, Any>(
                "trackId" to track.id,
                "trackTitle" to track.title,
                "trackArtist" to track.artist,
                "streamUrl" to track.streamUrl,
                "artworkUrl" to (track.artworkUrl ?: ""),
                "isPlaying" to true,
                "updatedAtMs" to System.currentTimeMillis(),
                "updatedBy" to who
            )
            FirebaseDatabase.getInstance().getReference("music_rooms")
                .child(room.id)
                .updateChildren(updates)
                .addOnSuccessListener { onDone(true, "Now playing in room: ${track.title}") }
                .addOnFailureListener { e -> onDone(false, "Failed: ${e.message}") }
        } catch (t: Throwable) {
            onDone(false, "Error: ${t.message}")
        }
    }

    fun toggleRoomPlayPause(room: MusicRoom, onDone: (Boolean, String) -> Unit) {
        if (!canCurrentUserControlRoom(room)) {
            onDone(false, "Room is LOCKED — only host can play/pause")
            return
        }
        if (room.streamUrl.isBlank()) {
            onDone(false, "Pick a song first")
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
                .addOnSuccessListener { onDone(true, if (nextPlay) "Resumed for room" else "Paused for room") }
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

        // Ensure radio doesn't clash with room music
        if (isRadioPlaying || isRadioBuffering) {
            stopRadioInternal("Switched to Music Room")
        }

        val currentId = NovaMusicEngine.currentTrack?.id
        if (room.trackId != prevTrackId || currentId != room.trackId) {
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
        val hostUid = child.child("hostUid").getValue(String::class.java) ?: ""
        val hostName = child.child("hostName").getValue(String::class.java) ?: "Host"
        val locked = child.child("locked").getValue(Boolean::class.java) ?: true
        val trackId = child.child("trackId").getValue(String::class.java) ?: ""
        val trackTitle = child.child("trackTitle").getValue(String::class.java) ?: "Waiting for song..."
        val trackArtist = child.child("trackArtist").getValue(String::class.java) ?: ""
        val streamUrl = child.child("streamUrl").getValue(String::class.java) ?: ""
        val artworkUrl = child.child("artworkUrl").getValue(String::class.java) ?: ""
        val isPlaying = child.child("isPlaying").getValue(Boolean::class.java) ?: false
        val updatedAt = child.child("updatedAtMs").getValue(Long::class.java) ?: 0L
        val updatedBy = child.child("updatedBy").getValue(String::class.java) ?: hostName
        val memberCount = child.child("members").childrenCount.toInt().coerceAtLeast(1)
        return MusicRoom(
            id, name, hostUid, hostName, locked,
            trackId, trackTitle, trackArtist, streamUrl, artworkUrl,
            isPlaying, updatedAt, updatedBy, memberCount
        )
    }

    fun attachDirectoryListeners() {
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
            NovaMusicEngine.removeListener(musicConflictGuard)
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
    }

    // ================= FULL-SCREEN MUSIC ROOMS & LIVE RADIO OVERLAY UI =================

    fun buildLiveRoomsAndRadioOverlay(
        activity: Activity,
        rootFrame: FrameLayout,
        insertBefore: View,
        makeBackBtn: (() -> Unit) -> View,
        onClose: () -> Unit
    ): Triple<FrameLayout, (Int) -> Unit, () -> Unit> {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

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
            setPadding(dp(14), dp(22), dp(14), dp(36))
        }

        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        }
        val btnBack = makeBackBtn { onClose() }
        val tvTitle = TextView(activity).apply {
            text = "MUSIC ROOMS & LIVE RADIO"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.1f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(40)
            }
        }
        topRow.addView(btnBack)
        topRow.addView(tvTitle)
        inner.addView(topRow)

        // Two main mode tabs: 0 = Music Rooms, 1 = Live Radio
        var currentSection = 0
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
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        }
        val btnTabRadio = TextView(activity).apply {
            text = "Live Radio"
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(6) }
        }
        tabRow.addView(btnTabRooms)
        tabRow.addView(btnTabRadio)
        inner.addView(tabRow)

        fun selectSection(idx: Int) {
            currentSection = idx
            val roomsActive = idx == 0
            btnTabRooms.background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                if (roomsActive) {
                    colors = intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
                    orientation = GradientDrawable.Orientation.LEFT_RIGHT
                } else {
                    setColor(Color.parseColor("#CC08152C"))
                    setStroke(dp(1), Color.parseColor("#4438BDF8"))
                }
            }
            btnTabRooms.setTextColor(Color.WHITE)

            btnTabRadio.background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                if (!roomsActive) {
                    colors = intArrayOf(Color.parseColor("#FBBF24"), Color.parseColor("#D97706"))
                    orientation = GradientDrawable.Orientation.LEFT_RIGHT
                } else {
                    setColor(Color.parseColor("#CC08152C"))
                    setStroke(dp(1), Color.parseColor("#44FBBF24"))
                }
            }
            btnTabRadio.setTextColor(if (!roomsActive) Color.parseColor("#030917") else Color.parseColor("#FDE047"))

            roomsPanel.visibility = if (roomsActive) View.VISIBLE else View.GONE
            radioPanel.visibility = if (!roomsActive) View.VISIBLE else View.GONE
        }

        btnTabRooms.setOnClickListener { selectSection(0) }
        btnTabRadio.setOnClickListener { selectSection(1) }

        // ================== PANEL 0: PUBLIC MUSIC ROOMS ==================

        // Create Room Card
        val createCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#CC071326"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        createCard.addView(TextView(activity).apply {
            text = "Create a Music Room"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
        })
        createCard.addView(TextView(activity).apply {
            text = "Anyone can create or join! Lock = only host changes songs; Unlock = any member can change songs."
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11f
            setPadding(0, dp(2), 0, dp(10))
        })

        val etRoomName = EditText(activity).apply {
            hint = "Room Name (e.g. Late Night Physics Chill)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 13f
            setSingleLine(true)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        var createLocked = true
        val modeRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        val btnToggleCreateMode = TextView(activity).apply {
            text = "🔒 Lock Mode (Host Only)"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#33FBBF24"))
                setStroke(dp(1), Color.parseColor("#88FBBF24"))
            }
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f).apply { marginEnd = dp(6) }
            setOnClickListener {
                createLocked = !createLocked
                text = if (createLocked) "🔒 Lock Mode (Host Only)" else "🔓 Unlock Mode (Everyone)"
                setTextColor(Color.parseColor(if (createLocked) "#FDE047" else "#4ADE80"))
            }
        }
        val btnCreateRoom = TextView(activity).apply {
            text = "+ Create"
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
            ).apply { cornerRadius = dp(12).toFloat() }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.8f)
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
        modeRow.addView(btnToggleCreateMode)
        modeRow.addView(btnCreateRoom)
        createCard.addView(etRoomName)
        createCard.addView(modeRow)
        roomsPanel.addView(createCard)

        // Active Room Stage Card (shown when joined into a room)
        val activeRoomCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#DD0A1D3B"))
                setStroke(dp(1), Color.parseColor("#BBFBBF24"))
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        roomsPanel.addView(activeRoomCard)

        val activeRoomSongResults = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        }

        // Public Active Rooms List
        roomsPanel.addView(TextView(activity).apply {
            text = "Active Public Rooms"
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(2), dp(16), 0, dp(6))
        })
        val roomsDirectoryContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }
        roomsPanel.addView(roomsDirectoryContainer)

        // ================== PANEL 1: BULLETPROOF LIVE RADIO ==================

        val radioStatusCard = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#CC0A1B36"))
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
            textSize = 15f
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

            // 1. Render Active Room Stage
            val joined = activeRoomData
            if (joined == null) {
                activeRoomCard.visibility = View.GONE
            } else {
                activeRoomCard.visibility = View.VISIBLE
                activeRoomCard.removeAllViews()

                val canControl = canCurrentUserControlRoom(joined)
                val isHost = isCurrentUserRoomHost(joined)

                val headRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val hCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                hCol.addView(TextView(activity).apply {
                    text = "${joined.name} (${joined.memberCount} Live)"
                    setTextColor(Color.WHITE)
                    textSize = 15.5f
                    setTypeface(null, Typeface.BOLD)
                })
                hCol.addView(TextView(activity).apply {
                    text = (if (joined.locked) "🔒 LOCKED (Host Only)" else "🔓 UNLOCKED (All Members)") + " • Host: ${joined.hostName}"
                    setTextColor(Color.parseColor(if (joined.locked) "#FDE047" else "#4ADE80"))
                    textSize = 10.5f
                })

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
                    setPadding(dp(10), dp(6), dp(10), dp(6))
                    setOnClickListener { leaveCurrentRoom(silent = false) }
                }
                headRow.addView(hCol)
                headRow.addView(btnLeave)
                activeRoomCard.addView(headRow)

                // Now Playing Box
                val npBox = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(Color.parseColor("#99040C1C"))
                        setStroke(dp(1), Color.parseColor("#5538BDF8"))
                    }
                    setPadding(dp(12), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(10) }
                }
                val npCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                }
                npCol.addView(TextView(activity).apply {
                    text = joined.trackTitle
                    setTextColor(Color.WHITE)
                    textSize = 13.5f
                    setTypeface(null, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                npCol.addView(TextView(activity).apply {
                    text = "${joined.trackArtist} • By ${joined.updatedBy}"
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 10.5f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })

                if (canControl) {
                    val btnPlayToggle = TextView(activity).apply {
                        text = if (joined.isPlaying) "⏸ Pause" else "▶ Play"
                        setTextColor(Color.WHITE)
                        textSize = 11.5f
                        setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(12).toFloat()
                            setColor(Color.parseColor("#0284C7"))
                        }
                        setPadding(dp(10), dp(7), dp(10), dp(7))
                        setOnClickListener {
                            toggleRoomPlayPause(joined) { _, msg ->
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    npBox.addView(npCol)
                    npBox.addView(btnPlayToggle)
                } else {
                    npBox.addView(npCol)
                }
                activeRoomCard.addView(npBox)

                // Host controls: Toggle Lock / Unlock + Close Room
                if (isHost) {
                    val hostRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(8) }
                    }
                    val btnSwitchLock = TextView(activity).apply {
                        text = if (joined.locked) "Unlock for Members" else "Lock (Host Only)"
                        setTextColor(Color.parseColor("#FDE047"))
                        textSize = 11f
                        setTypeface(null, Typeface.BOLD)
                        gravity = Gravity.CENTER
                        background = GradientDrawable().apply {
                            cornerRadius = dp(12).toFloat()
                            setColor(Color.parseColor("#22FBBF24"))
                            setStroke(dp(1), Color.parseColor("#88FBBF24"))
                        }
                        setPadding(dp(8), dp(8), dp(8), dp(8))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
                        setOnClickListener {
                            toggleRoomLockMode(joined) { _, msg ->
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    val btnCloseRoom = TextView(activity).apply {
                        text = "Close Room"
                        setTextColor(Color.parseColor("#FCA5A5"))
                        textSize = 11f
                        setTypeface(null, Typeface.BOLD)
                        gravity = Gravity.CENTER
                        background = GradientDrawable().apply {
                            cornerRadius = dp(12).toFloat()
                            setColor(Color.parseColor("#3B1219"))
                            setStroke(dp(1), Color.parseColor("#88F87171"))
                        }
                        setPadding(dp(8), dp(8), dp(8), dp(8))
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

                // Song search inside room (visible if Host OR if Room is Unlocked)
                if (canControl) {
                    val searchRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(10) }
                    }
                    val etRoomSong = EditText(activity).apply {
                        hint = "Search song to play for everyone..."
                        setHintTextColor(Color.parseColor("#94A3B8"))
                        setTextColor(Color.WHITE)
                        textSize = 12.5f
                        setSingleLine(true)
                        imeOptions = EditorInfo.IME_ACTION_SEARCH
                        background = GradientDrawable().apply {
                            cornerRadius = dp(12).toFloat()
                            setColor(Color.parseColor("#99040C1C"))
                            setStroke(dp(1), Color.parseColor("#5538BDF8"))
                        }
                        setPadding(dp(10), dp(8), dp(10), dp(8))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
                    }
                    val btnFind = TextView(activity).apply {
                        text = "Search"
                        setTextColor(Color.WHITE)
                        textSize = 11.5f
                        setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(12).toFloat()
                            setColor(Color.parseColor("#38BDF8"))
                        }
                        setPadding(dp(12), dp(9), dp(12), dp(9))
                        setOnClickListener {
                            val q = etRoomSong.text.toString().trim()
                            if (q.isEmpty()) return@setOnClickListener
                            activeRoomSongResults.removeAllViews()
                            activeRoomSongResults.addView(TextView(activity).apply {
                                text = "Searching "$q"..."
                                setTextColor(Color.parseColor("#7DD3FC"))
                                textSize = 11.5f
                            })
                            NovaMusicEngine.searchOnlineJioSaavn(activity, q) { found ->
                                activeRoomSongResults.removeAllViews()
                                if (found.isEmpty()) {
                                    activeRoomSongResults.addView(TextView(activity).apply {
                                        text = "No songs found."
                                        setTextColor(Color.parseColor("#94A3B8"))
                                        textSize = 11.5f
                                    })
                                    return@searchOnlineJioSaavn
                                }
                                for (t in found.take(6)) {
                                    val pickRow = LinearLayout(activity).apply {
                                        orientation = LinearLayout.HORIZONTAL
                                        gravity = Gravity.CENTER_VERTICAL
                                        background = GradientDrawable().apply {
                                            cornerRadius = dp(10).toFloat()
                                            setColor(Color.parseColor("#99040C1C"))
                                            setStroke(dp(1), Color.parseColor("#3838BDF8"))
                                        }
                                        setPadding(dp(10), dp(8), dp(10), dp(8))
                                        layoutParams = LinearLayout.LayoutParams(
                                            LinearLayout.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.WRAP_CONTENT
                                        ).apply { topMargin = dp(5) }
                                        setOnClickListener {
                                            val liveRoom = activeRoomData ?: return@setOnClickListener
                                            pushTrackToActiveRoom(liveRoom, t) { _, m ->
                                                Toast.makeText(activity, m, Toast.LENGTH_SHORT).show()
                                            }
                                            activeRoomSongResults.removeAllViews()
                                        }
                                    }
                                    val pCol = LinearLayout(activity).apply {
                                        orientation = LinearLayout.VERTICAL
                                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                                    }
                                    pCol.addView(TextView(activity).apply {
                                        text = t.title
                                        setTextColor(Color.WHITE)
                                        textSize = 12.5f
                                        setTypeface(null, Typeface.BOLD)
                                        maxLines = 1
                                        ellipsize = TextUtils.TruncateAt.END
                                    })
                                    pCol.addView(TextView(activity).apply {
                                        text = t.artist
                                        setTextColor(Color.parseColor("#94A3B8"))
                                        textSize = 10f
                                        maxLines = 1
                                        ellipsize = TextUtils.TruncateAt.END
                                    })
                                    pickRow.addView(pCol)
                                    pickRow.addView(TextView(activity).apply {
                                        text = "PLAY"
                                        setTextColor(Color.parseColor("#4ADE80"))
                                        textSize = 10.5f
                                        setTypeface(null, Typeface.BOLD)
                                    })
                                    activeRoomSongResults.addView(pickRow)
                                }
                            }
                        }
                    }
                    searchRow.addView(etRoomSong)
                    searchRow.addView(btnFind)
                    activeRoomCard.addView(searchRow)
                    (activeRoomSongResults.parent as? ViewGroup)?.removeView(activeRoomSongResults)
                    activeRoomCard.addView(activeRoomSongResults)
                }
            }

            // 2. Render Public Rooms Directory
            roomsDirectoryContainer.removeAllViews()
            if (roomsList.isEmpty()) {
                roomsDirectoryContainer.addView(TextView(activity).apply {
                    text = "No active music rooms right now. Create one above and invite friends!"
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 12f
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(Color.parseColor("#99071326"))
                        setStroke(dp(1), Color.parseColor("#3338BDF8"))
                    }
                    setPadding(dp(14), dp(14), dp(14), dp(14))
                })
            } else {
                for (r in roomsList) {
                    val isHere = activeRoomId == r.id
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(14).toFloat()
                            setColor(Color.parseColor(if (isHere) "#CC0B2648" else "#CC071326"))
                            setStroke(dp(1), Color.parseColor(if (isHere) "#BB38BDF8" else "#4438BDF8"))
                        }
                        setPadding(dp(12), dp(10), dp(10), dp(10))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(8) }
                    }
                    val col = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                    }
                    col.addView(TextView(activity).apply {
                        text = r.name
                        setTextColor(Color.WHITE)
                        textSize = 13.5f
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    col.addView(TextView(activity).apply {
                        val lockTag = if (r.locked) "🔒 Locked" else "🔓 Open"
                        text = "$lockTag • ${r.memberCount} live • ${r.trackTitle}"
                        setTextColor(Color.parseColor("#94A3B8"))
                        textSize = 10.5f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(0, dp(2), 0, 0)
                    })
                    val btnJoin = TextView(activity).apply {
                        text = if (isHere) "JOINED" else "JOIN"
                        setTextColor(if (isHere) Color.parseColor("#4ADE80") else Color.WHITE)
                        textSize = 11f
                        setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(12).toFloat()
                            setColor(Color.parseColor(if (isHere) "#143B2E" else "#0284C7"))
                        }
                        setPadding(dp(12), dp(7), dp(12), dp(7))
                        setOnClickListener {
                            if (!isHere) joinMusicRoom(activity, r.id)
                        }
                    }
                    card.addView(col)
                    card.addView(btnJoin)
                    roomsDirectoryContainer.addView(card)
                }
            }

            // 3. Render Bulletproof Live Radio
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
                        cornerRadius = dp(14).toFloat()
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
