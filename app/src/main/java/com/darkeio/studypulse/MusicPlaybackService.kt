package com.darkeio.studypulse

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.content.ContextCompat
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MusicPlaybackService : Service() {

    private var mediaSession: MediaSession? = null
    private val artExecutor = Executors.newSingleThreadExecutor { task ->
        Thread({
            try { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) } catch (_: Throwable) {}
            task.run()
        }, "NovaMusicArt").apply { isDaemon = true }
    }
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var cachedArtTrackId: String? = null

    @Volatile
    private var cachedArtBitmap: Bitmap? = null

    @Volatile
    private var fetchingArtTrackId: String? = null

    @Volatile
    private var fallbackLogoCache: Bitmap? = null

    @Volatile
    private var lastNotifSig: String = ""

    @Volatile
    private var isInForeground: Boolean = false

    @Volatile
    private var lastTransportEventMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        createChannel()
        setupMediaSession()
    }

    private fun allowTransportTrigger(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastTransportEventMs < 360L) return false
        lastTransportEventMs = now
        return true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        activeInstance = this
        when (intent?.action) {
            ACTION_PREV -> {
                // Keep foreground alive FIRST without detaching before skip!
                updateNotificationAndSession(allowDetachWhenPaused = false)
                if (allowTransportTrigger()) {
                    NovaMusicEngine.playPrevious(this)
                }
            }
            ACTION_TOGGLE -> {
                updateNotificationAndSession(allowDetachWhenPaused = false)
                if (allowTransportTrigger()) {
                    NovaMusicEngine.togglePlayPause(this)
                }
                updateNotificationAndSession(allowDetachWhenPaused = true)
            }
            ACTION_NEXT -> {
                // Keep foreground alive FIRST without detaching before skip (fixes Android 12–15 background FGS crash & loop!)
                updateNotificationAndSession(allowDetachWhenPaused = false)
                if (allowTransportTrigger()) {
                    NovaMusicEngine.playNext(this)
                }
            }
            ACTION_STOP -> {
                NovaMusicEngine.stopAndRelease(this)
                try { NovaFriendZone.schedulePresencePush() } catch (_: Throwable) {}
                stopCleanly()
                return START_NOT_STICKY
            }
            else -> updateNotificationAndSession(allowDetachWhenPaused = true)
        }
        return START_NOT_STICKY
    }

    /**
     * Instant cleanup when user swipes the app away from Recents:
     * Immediately stops playback, leaves any active Live Room, marks user Offline, and clears notification.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        try { NovaLiveHub.leaveActiveRoom(this) } catch (_: Throwable) {}
        try { NovaFriendZone.markOfflineImmediately(this) } catch (_: Throwable) {}
        try { NovaMusicEngine.stopAndRelease(this) } catch (_: Throwable) {}
        stopCleanly()
        super.onTaskRemoved(rootIntent)
    }

    private fun setupMediaSession() {
        try {
            val session = MediaSession(this, "NovaMusicSession")
            session.setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    if (!NovaMusicEngine.isPlaying && allowTransportTrigger()) {
                        NovaMusicEngine.togglePlayPause(this@MusicPlaybackService)
                    }
                }

                override fun onPause() {
                    if (NovaMusicEngine.isPlaying && allowTransportTrigger()) {
                        NovaMusicEngine.togglePlayPause(this@MusicPlaybackService)
                    }
                }

                override fun onSkipToNext() {
                    if (allowTransportTrigger()) {
                        NovaMusicEngine.playNext(this@MusicPlaybackService)
                    }
                }

                override fun onSkipToPrevious() {
                    if (allowTransportTrigger()) {
                        NovaMusicEngine.playPrevious(this@MusicPlaybackService)
                    }
                }

                override fun onStop() {
                    NovaMusicEngine.stopAndRelease(this@MusicPlaybackService)
                    stopCleanly()
                }

                override fun onSeekTo(pos: Long) {
                    NovaMusicEngine.seekTo(pos.toInt())
                    updateNotificationAndSession(allowDetachWhenPaused = true, force = true)
                }
            })
            session.isActive = true
            mediaSession = session
        } catch (_: Exception) {
        }
    }

    private fun renderFallbackLogoBitmap(): Bitmap {
        fallbackLogoCache?.takeIf { !it.isRecycled }?.let { return it }
        val bmp = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
        try {
            val drawable = ContextCompat.getDrawable(this, R.drawable.ic_app_logo)
            if (drawable != null) {
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
            }
        } catch (_: Exception) {
        }
        fallbackLogoCache = bmp
        return bmp
    }

    /**
     * Loads track album art in RAM only (zero disk cache bloat) and updates the notification once ready.
     */
    private fun loadSafeArtBitmap(track: NovaTrack): Bitmap {
        if (cachedArtTrackId == track.id && cachedArtBitmap?.isRecycled == false) {
            return cachedArtBitmap!!
        }

        val artUrl = track.artworkUrl
        if (!artUrl.isNullOrBlank() && fetchingArtTrackId != track.id) {
            fetchingArtTrackId = track.id
            val targetId = track.id
            artExecutor.execute {
                val bmp = decodeArtworkInMemory(artUrl)
                if (bmp != null) {
                    cachedArtTrackId = targetId
                    cachedArtBitmap = bmp
                    mainHandler.post {
                        if (NovaMusicEngine.currentTrack?.id == targetId && activeInstance === this@MusicPlaybackService) {
                            updateNotificationAndSession(allowDetachWhenPaused = true, force = true)
                        }
                    }
                }
                if (fetchingArtTrackId == targetId) {
                    fetchingArtTrackId = null
                }
            }
        }

        return renderFallbackLogoBitmap()
    }

    private fun decodeArtworkInMemory(artSource: String): Bitmap? {
        return try {
            if (artSource.startsWith("http")) {
                var conn: HttpURLConnection? = null
                try {
                    conn = (URL(artSource).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 5000
                        readTimeout = 7000
                        instanceFollowRedirects = true
                    }
                    if (conn.responseCode in 200..299) {
                        val raw = conn.inputStream.use { it.readBytes() }
                        decodeScaledBitmap(raw)
                    } else null
                } finally {
                    conn?.disconnect()
                }
            } else {
                contentResolver.openInputStream(Uri.parse(artSource))?.use { inp ->
                    decodeScaledBitmap(inp.readBytes())
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeScaledBitmap(bytes: ByteArray): Bitmap? {
        if (bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > 256 || bounds.outHeight / sample > 256) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    internal fun requestSyncOnMain() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            updateNotificationAndSession(allowDetachWhenPaused = true)
        } else {
            mainHandler.post {
                if (activeInstance === this@MusicPlaybackService) {
                    updateNotificationAndSession(allowDetachWhenPaused = true)
                }
            }
        }
    }

    private fun updateNotificationAndSession(
        allowDetachWhenPaused: Boolean = true,
        force: Boolean = false
    ) {
        val track = NovaMusicEngine.currentTrack
        val playing = NovaMusicEngine.isPlaying
        val loading = NovaMusicEngine.isLoading

        // Only stop when the user explicitly stopped/cleared playback (track == null).
        if (track == null) {
            stopCleanly()
            return
        }

        val hasArtNow = (cachedArtTrackId == track.id && cachedArtBitmap?.isRecycled == false)
        val durMs = NovaMusicEngine.getDurationMs().toLong().coerceAtLeast(track.durationMs)
        val sig = "${track.id}|$playing|$loading|$hasArtNow|$durMs|$allowDetachWhenPaused"
        if (!force && sig == lastNotifSig && isInForeground) return
        lastNotifSig = sig

        try {
            val artBitmap = loadSafeArtBitmap(track)
            val playbackStateCode = when {
                loading -> PlaybackState.STATE_BUFFERING
                playing -> PlaybackState.STATE_PLAYING
                else -> PlaybackState.STATE_PAUSED
            }

            val state = PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackState.ACTION_SEEK_TO or
                        PlaybackState.ACTION_STOP
                )
                .setState(
                    playbackStateCode,
                    NovaMusicEngine.getCurrentPositionMs().toLong(),
                    if (playing) 1.0f else 0.0f
                )
                .build()

            val meta = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, track.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, track.artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, durMs)
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artBitmap)
                .build()

            mediaSession?.setPlaybackState(state)
            mediaSession?.setMetadata(meta)

            val openAppPi = PendingIntent.getActivity(
                this,
                601,
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(WidgetRefreshHelper.EXTRA_WIDGET_ACTION, WidgetRefreshHelper.ACTION_OPEN_MUSIC)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val prevAction = Notification.Action.Builder(
                Icon.createWithResource(this, android.R.drawable.ic_media_previous),
                "Previous",
                servicePi(ACTION_PREV, 602, foreground = true)
            ).build()

            val toggleIconRes = if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            val toggleTitle = if (playing) "Pause" else "Play"
            val toggleAction = Notification.Action.Builder(
                Icon.createWithResource(this, toggleIconRes),
                toggleTitle,
                servicePi(ACTION_TOGGLE, 603, foreground = true)
            ).build()

            val nextAction = Notification.Action.Builder(
                Icon.createWithResource(this, android.R.drawable.ic_media_next),
                "Next",
                servicePi(ACTION_NEXT, 604, foreground = true)
            ).build()

            val stopAction = Notification.Action.Builder(
                Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                "Close",
                servicePi(ACTION_STOP, 605, foreground = false)
            ).build()

            val style = Notification.MediaStyle()
                .setMediaSession(mediaSession?.sessionToken)
                .setShowActionsInCompactView(0, 1, 2)

            val statusLabel = when {
                loading -> "LOADING..."
                !playing -> "PAUSED"
                track.isLocal -> "LOCAL"
                else -> "ONLINE"
            }

            val notif = Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notif_music)
                .setColor(android.graphics.Color.parseColor("#1ED760"))
                .setLargeIcon(artBitmap)
                .setContentTitle(track.title)
                .setContentText("${track.artist} • $statusLabel")
                .setContentIntent(openAppPi)
                .setDeleteIntent(servicePi(ACTION_STOP, 606, foreground = false))
                .setStyle(style)
                .addAction(prevAction)
                .addAction(toggleAction)
                .addAction(nextAction)
                .addAction(stopAction)
                .setOngoing(playing || loading)
                .build()

            // Safe foreground bind (never crashes on Android 12-15 background restrictions!)
            val shouldBeFg = playing || loading || !allowDetachWhenPaused
            if (shouldBeFg || !isInForeground) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
                    } else {
                        startForeground(NOTIF_ID, notif)
                    }
                    isInForeground = true
                } catch (_: Throwable) {
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(NOTIF_ID, notif)
                }
            } else {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIF_ID, notif)
            }

            // When paused & safe to detach, keep notification alive & swipeable without crashing future resumes!
            if (allowDetachWhenPaused && !playing && !loading && isInForeground) {
                try {
                    stopForeground(STOP_FOREGROUND_DETACH)
                    isInForeground = false
                } catch (_: Throwable) {}
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIF_ID, notif)
            }
        } catch (_: Throwable) {
            // Never crash the app if system restricts notification updates
        }
    }

    private fun stopCleanly() {
        isInForeground = false
        lastNotifSig = ""
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(NOTIF_ID)
        } catch (_: Exception) {
        }
        try {
            stopSelf()
        } catch (_: Exception) {
        }
    }

    private fun servicePi(action: String, reqCode: Int, foreground: Boolean): PendingIntent {
        val i = Intent(this, MusicPlaybackService::class.java).apply { this.action = action }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return if (foreground && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(this, reqCode, i, flags)
        } else {
            PendingIntent.getService(this, reqCode, i, flags)
        }
    }

    private fun createChannel() {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "NovaMusic Playback Controls",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        if (activeInstance === this) activeInstance = null
        isInForeground = false
        mainHandler.removeCallbacksAndMessages(null)
        try {
            artExecutor.shutdownNow()
        } catch (_: Exception) {
        }
        try {
            mediaSession?.isActive = false
            mediaSession?.release()
        } catch (_: Exception) {
        }
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "novamusic_playback_channel"
        private const val NOTIF_ID = 205

        @Volatile
        private var activeInstance: MusicPlaybackService? = null

        const val ACTION_SYNC = "com.darkeio.studypulse.MUSIC_SYNC"
        const val ACTION_PREV = "com.darkeio.studypulse.MUSIC_PREV"
        const val ACTION_TOGGLE = "com.darkeio.studypulse.MUSIC_TOGGLE"
        const val ACTION_NEXT = "com.darkeio.studypulse.MUSIC_NEXT"
        const val ACTION_STOP = "com.darkeio.studypulse.MUSIC_STOP"

        fun syncService(context: Context) {
            val appCtx = context.applicationContext
            val running = activeInstance
            if (NovaMusicEngine.currentTrack != null) {
                // Fast zero-IPC in-process update when service is already alive (fixes Android 12-15 background FGS crash!)
                if (running != null) {
                    running.requestSyncOnMain()
                    return
                }
                // Only cold-start foreground service when actually playing or loading (never crash from background pause!)
                if (NovaMusicEngine.isPlaying || NovaMusicEngine.isLoading) {
                    try {
                        ContextCompat.startForegroundService(
                            appCtx,
                            Intent(appCtx, MusicPlaybackService::class.java).apply { action = ACTION_SYNC }
                        )
                    } catch (_: Throwable) {
                    }
                }
            } else {
                if (running != null) {
                    running.requestSyncOnMain()
                } else {
                    try {
                        appCtx.stopService(Intent(appCtx, MusicPlaybackService::class.java))
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }
}
