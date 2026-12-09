package com.darkeio.studypulse

import android.content.ContentUris
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

data class NovaTrack(
    val id: String,
    val title: String,
    val artist: String,
    val streamUrl: String,
    val artworkUrl: String?,
    val isLocal: Boolean,
    val durationMs: Long = 0L
)

object NovaMusicEngine {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<(NovaTrack?, Boolean) -> Unit>()

    private var player: MediaPlayer? = null
    private var queue: List<NovaTrack> = emptyList()
    private var currentIndex: Int = -1

    @Volatile
    var currentTrack: NovaTrack? = null
        private set

    @Volatile
    var isPlaying: Boolean = false
        private set

    fun addListener(listener: (NovaTrack?, Boolean) -> Unit) {
        listeners.addIfAbsent(listener)
        listener(currentTrack, isPlaying)
    }

    fun removeListener(listener: (NovaTrack?, Boolean) -> Unit) {
        listeners.remove(listener)
    }

    private fun notifyState() {
        val track = currentTrack
        val playing = isPlaying
        mainHandler.post {
            for (l in listeners) {
                l(track, playing)
            }
        }
    }

    fun loadLocalSongs(context: Context, onLoaded: (List<NovaTrack>) -> Unit) {
        executor.execute {
            val list = mutableListOf<NovaTrack>()
            try {
                val projection = arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.TITLE,
                    MediaStore.Audio.Media.ARTIST,
                    MediaStore.Audio.Media.DURATION,
                    MediaStore.Audio.Media.ALBUM_ID
                )
                val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 15000"
                val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

                context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    null,
                    sortOrder
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)

                    var count = 0
                    while (cursor.moveToNext() && count < 120) {
                        val id = cursor.getLong(idCol)
                        val title = cursor.getString(titleCol) ?: "Unknown Track"
                        val artist = cursor.getString(artistCol)?.takeIf { it != "<unknown>" } ?: "Local Audio"
                        val dur = cursor.getLong(durCol)
                        val albumId = cursor.getLong(albumCol)

                        val contentUri = ContentUris.withAppendedId(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            id
                        )
                        val artUri = ContentUris.withAppendedId(
                            Uri.parse("content://media/external/audio/albumart"),
                            albumId
                        )

                        list.add(
                            NovaTrack(
                                id = "local_$id",
                                title = title,
                                artist = artist,
                                streamUrl = contentUri.toString(),
                                artworkUrl = artUri.toString(),
                                isLocal = true,
                                durationMs = dur
                            )
                        )
                        count++
                    }
                }
            } catch (_: Exception) {
            }
            mainHandler.post { onLoaded(list) }
        }
    }

    fun searchOnlineJioSaavn(query: String, onResult: (List<NovaTrack>) -> Unit) {
        val cleanQ = query.trim()
        if (cleanQ.isEmpty()) {
            onResult(emptyList())
            return
        }
        executor.execute {
            val encoded = URLEncoder.encode(cleanQ, "UTF-8")
            val endpoints = listOf(
                "https://saavn.dev/api/search/songs?query=$encoded&limit=15",
                "https://jiosaavn-api-privatecvc2.vercel.app/search/songs?query=$encoded&limit=15"
            )
            var found = emptyList<NovaTrack>()
            for (url in endpoints) {
                val body = httpGet(url) ?: continue
                val parsed = parseSaavnResponse(body)
                if (parsed.isNotEmpty()) {
                    found = parsed
                    break
                }
            }
            mainHandler.post { onResult(found) }
        }
    }

    private fun parseSaavnResponse(body: String): List<NovaTrack> {
        val list = mutableListOf<NovaTrack>()
        try {
            val root = JSONObject(body)
            val data = root.optJSONObject("data") ?: return emptyList()
            val results = data.optJSONArray("results") ?: return emptyList()

            for (i in 0 until results.length()) {
                val obj = results.getJSONObject(i)
                val id = obj.optString("id", "s_$i")
                val rawName = obj.optString("name", obj.optString("title", "Unknown"))
                val title = decodeHtml(rawName)

                val artist = extractArtist(obj)
                val streamUrl = extractBestMediaUrl(obj.optJSONArray("downloadUrl")) ?: continue
                val artUrl = extractBestMediaUrl(obj.optJSONArray("image"))
                val durSec = obj.optLong("duration", 0L)

                list.add(
                    NovaTrack(
                        id = id,
                        title = title,
                        artist = artist,
                        streamUrl = streamUrl,
                        artworkUrl = artUrl,
                        isLocal = false,
                        durationMs = durSec * 1000L
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun extractArtist(obj: JSONObject): String {
        val primaryStr = obj.optString("primaryArtists")
        if (primaryStr.isNotBlank()) return decodeHtml(primaryStr)
        val artistsObj = obj.optJSONObject("artists")
        val primaryArr = artistsObj?.optJSONArray("primary")
        if (primaryArr != null && primaryArr.length() > 0) {
            val names = mutableListOf<String>()
            for (i in 0 until minOf(primaryArr.length(), 2)) {
                val n = primaryArr.getJSONObject(i).optString("name")
                if (n.isNotBlank()) names.add(decodeHtml(n))
            }
            if (names.isNotEmpty()) return names.joinToString(", ")
        }
        return "JioSaavn Stream"
    }

    private fun extractBestMediaUrl(arr: org.json.JSONArray?): String? {
        if (arr == null || arr.length() == 0) return null
        // Last item in Saavn arrays is usually highest quality (320kbps / 500x500)
        for (i in arr.length() - 1 downTo 0) {
            val item = arr.optJSONObject(i) ?: continue
            val u = item.optString("url").ifBlank { item.optString("link") }
            if (u.startsWith("http")) return u
        }
        return null
    }

    private fun decodeHtml(text: String): String {
        return text
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&amp;", "&")
            .trim()
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("User-Agent", "NovaPulse/4.0 (Android)")
            }
            if (conn.responseCode == 200) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun playFromQueue(context: Context, tracks: List<NovaTrack>, index: Int) {
        if (tracks.isEmpty() || index !in tracks.indices) return
        queue = tracks
        currentIndex = index
        playTrackInternal(context.applicationContext, tracks[index])
    }

    private fun playTrackInternal(appContext: Context, track: NovaTrack) {
        releasePlayer()
        currentTrack = track
        isPlaying = false
        notifyState()

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                if (track.isLocal) {
                    setDataSource(appContext, Uri.parse(track.streamUrl))
                } else {
                    setDataSource(track.streamUrl)
                }
                setOnPreparedListener { readyPlayer ->
                    readyPlayer.start()
                    isPlaying = true
                    notifyState()
                    WidgetRefreshHelper.refreshAllWidgets(appContext)
                }
                setOnCompletionListener {
                    playNext(appContext)
                }
                setOnErrorListener { _, _, _ ->
                    isPlaying = false
                    notifyState()
                    true
                }
                prepareAsync()
            }
            player = mp
        } catch (_: Exception) {
            isPlaying = false
            notifyState()
        }
    }

    fun togglePlayPause(context: Context) {
        val mp = player
        if (mp != null) {
            try {
                if (mp.isPlaying) {
                    mp.pause()
                    isPlaying = false
                } else {
                    mp.start()
                    isPlaying = true
                }
                notifyState()
                WidgetRefreshHelper.refreshAllWidgets(context.applicationContext)
                return
            } catch (_: Exception) {
            }
        }
        // Fallback to external music player (Spotify / YT Music) if in-app player is idle
        MediaListenerService.togglePlayPause(context)
    }

    fun playNext(context: Context) {
        if (queue.isNotEmpty() && currentIndex >= 0) {
            currentIndex = (currentIndex + 1) % queue.size
            playTrackInternal(context.applicationContext, queue[currentIndex])
        } else {
            MediaListenerService.skipNext(context)
        }
    }

    fun playPrevious(context: Context) {
        if (queue.isNotEmpty() && currentIndex >= 0) {
            currentIndex = if (currentIndex - 1 < 0) queue.lastIndex else currentIndex - 1
            playTrackInternal(context.applicationContext, queue[currentIndex])
        } else {
            MediaListenerService.skipPrevious(context)
        }
    }

    fun getCurrentPositionMs(): Int = try { player?.currentPosition ?: 0 } catch (_: Exception) { 0 }

    fun getDurationMs(): Int = try { player?.duration ?: 0 } catch (_: Exception) { 0 }

    fun seekTo(ms: Int) {
        try {
            player?.seekTo(ms.coerceAtLeast(0))
        } catch (_: Exception) {
        }
    }

    fun stopAndRelease() {
        releasePlayer()
        currentTrack = null
        isPlaying = false
        notifyState()
    }

    private fun releasePlayer() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }
}
