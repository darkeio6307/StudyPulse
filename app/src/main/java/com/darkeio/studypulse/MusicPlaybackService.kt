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
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat

class MusicPlaybackService : Service() {

    private var mediaSession: MediaSession? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        setupMediaSession()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PREV -> NovaMusicEngine.playPrevious(this)
            ACTION_TOGGLE -> NovaMusicEngine.togglePlayPause(this)
            ACTION_NEXT -> NovaMusicEngine.playNext(this)
            ACTION_STOP -> {
                NovaMusicEngine.stopAndRelease(this)
                stopCleanly()
                return START_NOT_STICKY
            }
            else -> updateNotificationAndSession()
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        NovaMusicEngine.stopAndRelease(this)
        stopCleanly()
        super.onTaskRemoved(rootIntent)
    }

    private fun setupMediaSession() {
        try {
            val session = MediaSession(this, "NovaMusicSession")
            session.setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    if (!NovaMusicEngine.isPlaying) NovaMusicEngine.togglePlayPause(this@MusicPlaybackService)
                }

                override fun onPause() {
                    if (NovaMusicEngine.isPlaying) NovaMusicEngine.togglePlayPause(this@MusicPlaybackService)
                }

                override fun onSkipToNext() {
                    NovaMusicEngine.playNext(this@MusicPlaybackService)
                }

                override fun onSkipToPrevious() {
                    NovaMusicEngine.playPrevious(this@MusicPlaybackService)
                }

                override fun onStop() {
                    NovaMusicEngine.stopAndRelease(this@MusicPlaybackService)
                    stopCleanly()
                }

                override fun onSeekTo(pos: Long) {
                    NovaMusicEngine.seekTo(pos.toInt())
                    updateNotificationAndSession()
                }
            })
            session.isActive = true
            mediaSession = session
        } catch (_: Exception) {
        }
    }

    private fun loadSafeArtBitmap(track: NovaTrack): Bitmap {
        try {
            val cachedArt = NovaMusicEngine.getCachedArtPath(this, track)
            if (!cachedArt.isNullOrBlank()) {
                val decoded = BitmapFactory.decodeFile(cachedArt)
                if (decoded != null) return decoded
            }
        } catch (_: Exception) {
        }

        // Safely render vector logo into a real Bitmap (BitmapFactory returns null on VectorDrawable!)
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
        return bmp
    }

    private fun updateNotificationAndSession() {
        val track = NovaMusicEngine.currentTrack
        val playing = NovaMusicEngine.isPlaying

        if (track == null || !playing) {
            stopCleanly()
            return
        }

        try {
            val artBitmap = loadSafeArtBitmap(track)
            val durMs = NovaMusicEngine.getDurationMs().toLong().coerceAtLeast(track.durationMs)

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
                    PlaybackState.STATE_PLAYING,
                    NovaMusicEngine.getCurrentPositionMs().toLong(),
                    1.0f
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
                servicePi(ACTION_PREV, 602)
            ).build()

            val pauseAction = Notification.Action.Builder(
                Icon.createWithResource(this, android.R.drawable.ic_media_pause),
                "Pause",
                servicePi(ACTION_TOGGLE, 603)
            ).build()

            val nextAction = Notification.Action.Builder(
                Icon.createWithResource(this, android.R.drawable.ic_media_next),
                "Next",
                servicePi(ACTION_NEXT, 604)
            ).build()

            val stopAction = Notification.Action.Builder(
                Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                "Stop",
                servicePi(ACTION_STOP, 605)
            ).build()

            val style = Notification.MediaStyle()
                .setMediaSession(mediaSession?.sessionToken)
                .setShowActionsInCompactView(0, 1, 2)

            val modeLabel = when {
                track.isLocal -> "LOCAL"
                NovaMusicEngine.isTrackCachedOffline(this, track) -> "OFFLINE CACHED"
                else -> "ONLINE"
            }

            val notif = Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_clock)
                .setLargeIcon(artBitmap)
                .setContentTitle(track.title)
                .setContentText("${track.artist} • $modeLabel")
                .setContentIntent(openAppPi)
                .setStyle(style)
                .addAction(prevAction)
                .addAction(pauseAction)
                .addAction(nextAction)
                .addAction(stopAction)
                .setOngoing(true)
                .build()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIF_ID, notif)
            }
        } catch (_: Exception) {
            // Never crash the app if system restricts foreground notification
        }
    }

    private fun stopCleanly() {
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        try {
            stopSelf()
        } catch (_: Exception) {
        }
    }

    private fun servicePi(action: String, reqCode: Int): PendingIntent {
        val i = Intent(this, MusicPlaybackService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            reqCode,
            i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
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

        const val ACTION_SYNC = "com.darkeio.studypulse.MUSIC_SYNC"
        const val ACTION_PREV = "com.darkeio.studypulse.MUSIC_PREV"
        const val ACTION_TOGGLE = "com.darkeio.studypulse.MUSIC_TOGGLE"
        const val ACTION_NEXT = "com.darkeio.studypulse.MUSIC_NEXT"
        const val ACTION_STOP = "com.darkeio.studypulse.MUSIC_STOP"

        fun syncService(context: Context) {
            val appCtx = context.applicationContext
            if (NovaMusicEngine.isPlaying && NovaMusicEngine.currentTrack != null) {
                try {
                    ContextCompat.startForegroundService(
                        appCtx,
                        Intent(appCtx, MusicPlaybackService::class.java).apply { action = ACTION_SYNC }
                    )
                } catch (_: Exception) {
                }
            } else {
                try {
                    appCtx.stopService(Intent(appCtx, MusicPlaybackService::class.java))
                } catch (_: Exception) {
                }
            }
        }
    }
}
