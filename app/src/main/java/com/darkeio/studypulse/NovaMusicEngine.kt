package com.darkeio.studypulse

import android.content.ContentUris
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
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
    private val cacheExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<(NovaTrack?, Boolean) -> Unit>()
    private val playedHistoryIds = LinkedHashSet<String>()
    private val cachingInFlight = ConcurrentHashMap.newKeySet<String>()

    private var player: MediaPlayer? = null
    private var queue: List<NovaTrack> = emptyList()
    private var currentIndex: Int = -1
    private var cachedLocalTracks: List<NovaTrack> = emptyList()

    @Volatile
    var currentTrack: NovaTrack? = null
        private set

    @Volatile
    var isPlaying: Boolean = false
        private set

    @Volatile
    var shuffleEnabled: Boolean = false

    @Volatile
    var repeatOneEnabled: Boolean = false

    fun addListener(listener: (NovaTrack?, Boolean) -> Unit) {
        listeners.addIfAbsent(listener)
        listener(currentTrack, isPlaying)
    }

    fun removeListener(listener: (NovaTrack?, Boolean) -> Unit) {
        listeners.remove(listener)
    }

    private fun notifyState(context: Context? = null) {
        val track = currentTrack
        val playing = isPlaying
        if (context != null) {
            MusicPlaybackService.syncService(context)
            WidgetRefreshHelper.refreshAllWidgets(context.applicationContext)
        }
        mainHandler.post {
            for (l in listeners) {
                l(track, playing)
            }
        }
    }

    // ================= AUTO-OFFLINE CACHE ENGINE =================

    private fun getCacheDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, "novamusic_cache")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun sanitizeId(id: String): String =
        id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48)

    fun getCachedAudioFile(context: Context, trackId: String): File =
        File(getCacheDir(context), "${sanitizeId(trackId)}.audio")

    fun getCachedArtFile(context: Context, trackId: String): File =
        File(getCacheDir(context), "${sanitizeId(trackId)}.art")

    fun isTrackCachedOffline(context: Context, track: NovaTrack): Boolean {
        if (track.isLocal) return true
        val f = getCachedAudioFile(context, track.id)
        return f.exists() && f.length() > 16_384L
    }

    fun getCachedArtPath(context: Context, track: NovaTrack): String? {
        val f = getCachedArtFile(context, track.id)
        return if (f.exists() && f.length() > 512L) f.absolutePath else null
    }

    private fun cacheTrackInBackground(appContext: Context, track: NovaTrack) {
        if (track.isLocal || !track.streamUrl.startsWith("http")) return
        val audioFile = getCachedAudioFile(appContext, track.id)
        if (audioFile.exists() && audioFile.length() > 16_384L) {
            audioFile.setLastModified(System.currentTimeMillis())
            return
        }
        if (!cachingInFlight.add(track.id)) return

        cacheExecutor.execute {
            try {
                // 1. Download audio stream to temp file, then atomically rename
                val tmpAudio = File(getCacheDir(appContext), "${sanitizeId(track.id)}.tmp")
                if (downloadFileSync(track.streamUrl, tmpAudio, maxBytes = 25L * 1024 * 1024)) {
                    if (audioFile.exists()) audioFile.delete()
                    tmpAudio.renameTo(audioFile)
                } else {
                    tmpAudio.delete()
                }

                // 2. Also cache album artwork so Home Page cards look sharp even offline
                val artUrl = track.artworkUrl
                if (!artUrl.isNullOrBlank() && artUrl.startsWith("http")) {
                    val artFile = getCachedArtFile(appContext, track.id)
                    if (!artFile.exists() || artFile.length() < 512L) {
                        val tmpArt = File(getCacheDir(appContext), "${sanitizeId(track.id)}.arttmp")
                        if (downloadFileSync(artUrl, tmpArt, maxBytes = 2L * 1024 * 1024)) {
                            if (artFile.exists()) artFile.delete()
                            tmpArt.renameTo(artFile)
                        } else {
                            tmpArt.delete()
                        }
                    }
                }

                trimOfflineCache(appContext, maxSongs = 30)
                mainHandler.post { notifyState(appContext) }
            } catch (_: Exception) {
            } finally {
                cachingInFlight.remove(track.id)
            }
        }
    }

    private fun trimOfflineCache(appContext: Context, maxSongs: Int) {
        try {
            val dir = getCacheDir(appContext)
            val audioFiles = dir.listFiles { f -> f.name.endsWith(".audio") } ?: return
            if (audioFiles.size <= maxSongs) return
            val sorted = audioFiles.sortedBy { it.lastModified() }
            val toDelete = sorted.take(audioFiles.size - maxSongs)
            for (old in toDelete) {
                val base = old.name.removeSuffix(".audio")
                old.delete()
                File(dir, "$base.art").delete()
            }
        } catch (_: Exception) {
        }
    }

    private fun downloadFileSync(urlStr: String, target: File, maxBytes: Long): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 9000
                readTimeout = 15000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "NovaPulse/4.3 (Android)")
            }
            if (conn.responseCode !in 200..299) return false
            var total = 0L
            conn.inputStream.use { input ->
                FileOutputStream(target).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > maxBytes) return false
                        output.write(buf, 0, n)
                    }
                }
            }
            total > 1024L
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    // ================= LOCAL & ONLINE LIBRARY =================

    fun getCachedLocalSongs(): List<NovaTrack> = cachedLocalTracks

    fun loadLocalSongs(context: Context, onLoaded: (List<NovaTrack>) -> Unit) {
        val appCtx = context.applicationContext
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
                // Broadened filter so downloaded songs without IS_MUSIC flag also appear
                val selection = "${MediaStore.Audio.Media.DURATION} >= 15000"
                val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

                appCtx.contentResolver.query(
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
                    while (cursor.moveToNext() && count < 200) {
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
            cachedLocalTracks = list
            mainHandler.post { onLoaded(list) }
        }
    }

    private fun getBaseApiMirrors(context: Context): List<String> {
        val custom = PrefsManager(context).customMusicApiUrl
        val defaults = listOf(
            "https://saavn.dev",
            "https://jiosaavn-api-privatecvc2.vercel.app"
        )
        return if (custom.isNotBlank()) listOf(custom) + defaults else defaults
    }

    fun testApiMirror(baseUrl: String, onResult: (Boolean, String) -> Unit) {
        val clean = baseUrl.trim().trimEnd('/')
        if (!clean.startsWith("http")) {
            onResult(false, "URL must start with https://")
            return
        }
        executor.execute {
            val body = httpGet("$clean/api/search/songs?query=kesariya&limit=2")
                ?: httpGet("$clean/search/songs?query=kesariya&limit=2")
            val ok = body != null && parseSaavnResponse(body).isNotEmpty()
            mainHandler.post {
                if (ok) onResult(true, "API Connected & Working!")
                else onResult(false, "API failed to return valid songs")
            }
        }
    }

    fun searchOnlineJioSaavn(context: Context, query: String, onResult: (List<NovaTrack>) -> Unit) {
        val cleanQ = query.trim()
        if (cleanQ.isEmpty()) {
            onResult(emptyList())
            return
        }
        val mirrors = getBaseApiMirrors(context)
        executor.execute {
            val found = searchOnlineSync(mirrors, cleanQ, 20)
            mainHandler.post { onResult(found) }
        }
    }

    fun searchOnlineJioSaavn(query: String, onResult: (List<NovaTrack>) -> Unit) {
        val cleanQ = query.trim()
        if (cleanQ.isEmpty()) {
            onResult(emptyList())
            return
        }
        val mirrors = listOf("https://saavn.dev", "https://jiosaavn-api-privatecvc2.vercel.app")
        executor.execute {
            val found = searchOnlineSync(mirrors, cleanQ, 20)
            mainHandler.post { onResult(found) }
        }
    }

    private fun searchOnlineSync(mirrors: List<String>, query: String, limit: Int): List<NovaTrack> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        for (base in mirrors) {
            val urls = listOf(
                "$base/api/search/songs?query=$encoded&limit=$limit",
                "$base/search/songs?query=$encoded&limit=$limit"
            )
            for (u in urls) {
                val body = httpGet(u) ?: continue
                val parsed = parseSaavnResponse(body)
                if (parsed.isNotEmpty()) return parsed
            }
        }
        return emptyList()
    }

    private fun fetchSimilarTracksSync(context: Context, finishedTrack: NovaTrack): List<NovaTrack> {
        val mirrors = getBaseApiMirrors(context)

        if (!finishedTrack.isLocal && !finishedTrack.id.startsWith("s_")) {
            val encodedId = URLEncoder.encode(finishedTrack.id, "UTF-8")
            for (base in mirrors) {
                val urls = listOf(
                    "$base/api/songs/$encodedId/suggestions?limit=10",
                    "$base/songs/$encodedId/suggestions?limit=10"
                )
                for (u in urls) {
                    val body = httpGet(u) ?: continue
                    val parsed = parseSaavnResponse(body)
                    if (parsed.isNotEmpty()) return parsed
                }
            }
        }

        val primaryArtist = finishedTrack.artist
            .substringBefore(",")
            .takeIf { it.isNotBlank() && it != "Local Audio" && it != "JioSaavn Stream" }
        val seedQuery = if (primaryArtist != null) {
            "$primaryArtist songs"
        } else {
            val cleanTitle = finishedTrack.title
                .replace(Regex("\\(.*?\\)|\\[.*?\\]"), "")
                .trim()
                .split(" ")
                .take(3)
                .joinToString(" ")
            cleanTitle.ifBlank { PrefsManager(context).recentMusicSeed }
        }
        return searchOnlineSync(mirrors, seedQuery, 12)
    }

    private fun parseSaavnResponse(body: String): List<NovaTrack> {
        val list = mutableListOf<NovaTrack>()
        try {
            val root = JSONObject(body)
            val dataObj = root.optJSONObject("data")
            val results = dataObj?.optJSONArray("results")
                ?: root.optJSONArray("data")
                ?: root.optJSONArray("results")
                ?: return emptyList()

            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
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

    private fun extractBestMediaUrl(arr: JSONArray?): String? {
        if (arr == null || arr.length() == 0) return null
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
                connectTimeout = 6500
                readTimeout = 6500
                setRequestProperty("User-Agent", "NovaPulse/4.3 (Android)")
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

    // ================= PLAYBACK & SMART AUTO-NEXT =================

    fun playFromQueue(context: Context, tracks: List<NovaTrack>, index: Int) {
        if (tracks.isEmpty() || index !in tracks.indices) return
        queue = tracks
        currentIndex = index
        playTrackInternal(context.applicationContext, tracks[index])
    }

    private fun playTrackInternal(appContext: Context, track: NovaTrack) {
        releasePlayerOnly()
        currentTrack = track
        isPlaying = false
        playedHistoryIds.add(track.id)
        if (playedHistoryIds.size > 40) {
            val first = playedHistoryIds.firstOrNull()
            if (first != null) playedHistoryIds.remove(first)
        }

        val prefs = PrefsManager(appContext)
        prefs.addRecentTrack(track)
        val tasteSeed = if (track.artist != "Local Audio" && track.artist != "JioSaavn Stream") {
            track.artist.substringBefore(",")
        } else {
            track.title
        }
        prefs.recentMusicSeed = tasteSeed
        notifyState(appContext)

        try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )

            val cachedFile = getCachedAudioFile(appContext, track.id)
            when {
                track.isLocal -> mp.setDataSource(appContext, Uri.parse(track.streamUrl))
                cachedFile.exists() && cachedFile.length() > 16_384L -> {
                    // Instant zero-buffer offline playback from cache!
                    cachedFile.setLastModified(System.currentTimeMillis())
                    mp.setDataSource(cachedFile.absolutePath)
                }
                else -> {
                    mp.setDataSource(track.streamUrl)
                    cacheTrackInBackground(appContext, track)
                }
            }

            mp.setOnPreparedListener { readyPlayer ->
                try {
                    readyPlayer.start()
                    isPlaying = true
                    notifyState(appContext)
                } catch (_: Exception) {
                }
            }
            mp.setOnCompletionListener {
                handleTrackFinished(appContext, track)
            }
            mp.setOnErrorListener { _, _, _ ->
                isPlaying = false
                notifyState(appContext)
                true
            }
            mp.prepareAsync()
            player = mp
        } catch (_: Exception) {
            isPlaying = false
            notifyState(appContext)
        }
    }

    private fun handleTrackFinished(appContext: Context, finishedTrack: NovaTrack) {
        if (repeatOneEnabled) {
            playTrackInternal(appContext, finishedTrack)
            return
        }

        val prefs = PrefsManager(appContext)
        if (!prefs.musicAutoNextSimilar) {
            stopAndRelease(appContext)
            return
        }

        if (finishedTrack.isLocal) {
            val pool = if (cachedLocalTracks.isNotEmpty()) cachedLocalTracks else queue.filter { it.isLocal }
            val nextLocal = pickBestLocalMatch(pool, finishedTrack)
            if (nextLocal != null) {
                queue = pool
                currentIndex = pool.indexOf(nextLocal).coerceAtLeast(0)
                playTrackInternal(appContext, nextLocal)
            } else {
                stopAndRelease(appContext)
            }
            return
        }

        executor.execute {
            val similar = fetchSimilarTracksSync(appContext, finishedTrack)
            val nextPick = similar.firstOrNull { !playedHistoryIds.contains(it.id) }
                ?: similar.firstOrNull { it.id != finishedTrack.id }

            mainHandler.post {
                if (nextPick != null) {
                    queue = similar
                    currentIndex = similar.indexOf(nextPick).coerceAtLeast(0)
                    playTrackInternal(appContext, nextPick)
                } else {
                    // Offline fallback: play another cached recent song if internet is OFF
                    val cachedFallback = prefs.getRecentTracks().firstOrNull {
                        it.id != finishedTrack.id && isTrackCachedOffline(appContext, it)
                    }
                    if (cachedFallback != null) {
                        playTrackInternal(appContext, cachedFallback)
                    } else if (queue.size > 1 && currentIndex + 1 < queue.size) {
                        currentIndex++
                        playTrackInternal(appContext, queue[currentIndex])
                    } else {
                        stopAndRelease(appContext)
                    }
                }
            }
        }
    }

    private fun pickBestLocalMatch(pool: List<NovaTrack>, current: NovaTrack): NovaTrack? {
        if (pool.isEmpty()) return null
        val unplayed = pool.filter { !playedHistoryIds.contains(it.id) }
        val candidates = unplayed.ifEmpty { pool.filter { it.id != current.id } }
        if (candidates.isEmpty()) return null
        if (shuffleEnabled) return candidates.random()

        val artistLower = current.artist.lowercase(Locale.ENGLISH)
        val sameArtist = candidates.firstOrNull {
            artistLower != "local audio" && it.artist.lowercase(Locale.ENGLISH).contains(artistLower)
        }
        return sameArtist ?: candidates.first()
    }

    fun togglePlayPause(context: Context) {
        val appCtx = context.applicationContext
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
                notifyState(appCtx)
                return
            } catch (_: Exception) {
            }
        }
        MediaListenerService.togglePlayPause(appCtx)
    }

    fun playNext(context: Context) {
        val appCtx = context.applicationContext
        val cur = currentTrack
        if (cur != null && PrefsManager(appCtx).musicAutoNextSimilar) {
            handleTrackFinished(appCtx, cur)
            return
        }
        if (queue.isNotEmpty() && currentIndex >= 0) {
            currentIndex = if (shuffleEnabled) queue.indices.random() else (currentIndex + 1) % queue.size
            playTrackInternal(appCtx, queue[currentIndex])
        } else {
            MediaListenerService.skipNext(appCtx)
        }
    }

    fun playPrevious(context: Context) {
        val appCtx = context.applicationContext
        if (queue.isNotEmpty() && currentIndex >= 0) {
            currentIndex = if (currentIndex - 1 < 0) queue.lastIndex else currentIndex - 1
            playTrackInternal(appCtx, queue[currentIndex])
        } else {
            MediaListenerService.skipPrevious(appCtx)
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

    fun stopAndRelease(context: Context? = null) {
        releasePlayerOnly()
        currentTrack = null
        isPlaying = false
        notifyState(context)
    }

    private fun releasePlayerOnly() {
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
