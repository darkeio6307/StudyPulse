package com.darkeio.studypulse

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.view.KeyEvent
import java.util.concurrent.CopyOnWriteArrayList

class MediaListenerService : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            updateFromController(activeController)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            updateFromController(activeController)
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        attachBestController(controllers)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        startListening()
    }

    override fun onDestroy() {
        stopListening()
        instance = null
        super.onDestroy()
    }

    private fun startListening() {
        try {
            val sm = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            sessionManager = sm
            val cn = ComponentName(this, MediaListenerService::class.java)
            sm.addOnActiveSessionsChangedListener(sessionsListener, cn)
            attachBestController(sm.getActiveSessions(cn))
        } catch (_: SecurityException) {
            notifyState(false, "Allow Music Access in App")
        } catch (_: Exception) {
        }
    }

    private fun stopListening() {
        try {
            activeController?.unregisterCallback(controllerCallback)
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Exception) {
        }
        activeController = null
    }

    private fun attachBestController(controllers: List<MediaController>?) {
        try {
            activeController?.unregisterCallback(controllerCallback)
        } catch (_: Exception) {
        }

        if (controllers.isNullOrEmpty()) {
            activeController = null
            notifyState(false, "No music playing")
            return
        }

        val playing = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.first()

        activeController = playing
        try {
            playing.registerCallback(controllerCallback)
        } catch (_: Exception) {
        }
        updateFromController(playing)
    }

    private fun updateFromController(controller: MediaController?) {
        if (controller == null) {
            notifyState(false, "No music playing")
            return
        }
        val state = controller.playbackState?.state
        val playing = state == PlaybackState.STATE_PLAYING
        val meta = controller.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
        val label = when {
            !title.isNullOrBlank() && !artist.isNullOrBlank() -> "$title • $artist"
            !title.isNullOrBlank() -> title
            playing -> "Playing Music"
            else -> "Paused"
        }
        notifyState(playing, label)
    }

    companion object {
        @Volatile
        private var instance: MediaListenerService? = null

        @Volatile
        var isPlaying: Boolean = false
            private set

        @Volatile
        var currentTrack: String = "No music playing"
            private set

        private val listeners = CopyOnWriteArrayList<(Boolean, String) -> Unit>()

        fun addListener(listener: (Boolean, String) -> Unit) {
            listeners.add(listener)
            listener(isPlaying, currentTrack)
        }

        fun removeListener(listener: (Boolean, String) -> Unit) {
            listeners.remove(listener)
        }

        private fun notifyState(playing: Boolean, track: String) {
            isPlaying = playing
            currentTrack = track
            for (l in listeners) {
                try {
                    l(playing, track)
                } catch (_: Exception) {
                }
            }
        }

        fun togglePlayPause(context: Context) {
            val ctrl = instance?.activeController
            if (ctrl != null) {
                try {
                    if (isPlaying) ctrl.transportControls.pause() else ctrl.transportControls.play()
                    return
                } catch (_: Exception) {
                }
            }
            dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }

        fun skipNext(context: Context) {
            val ctrl = instance?.activeController
            if (ctrl != null) {
                try {
                    ctrl.transportControls.skipToNext()
                    return
                } catch (_: Exception) {
                }
            }
            dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
        }

        fun skipPrevious(context: Context) {
            val ctrl = instance?.activeController
            if (ctrl != null) {
                try {
                    ctrl.transportControls.skipToPrevious()
                    return
                } catch (_: Exception) {
                }
            }
            dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }

        private fun dispatchMediaKey(context: Context, keyCode: Int) {
            try {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
                am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            } catch (_: Exception) {
            }
        }
    }
}
