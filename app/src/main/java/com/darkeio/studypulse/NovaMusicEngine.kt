package com.darkeio.studypulse

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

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

    private const val LOADING_LOCK_TIMEOUT_MS = 6500L

    private val executor = Executors.newSingleThreadExecutor()
    private val downloadExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<(NovaTrack?, Boolean) -> Unit>()
    private val playedHistoryIds = LinkedHashSet<String>()
    private val downloadingInFlight = ConcurrentHashMap.newKeySet<String>()
    private val playbackToken = AtomicLong(0L)
    private val legacyCachePurged = AtomicBoolean(false)

    private var player: MediaPlayer? = null
    private var queue: List<NovaTrack> = emptyList()
    private var currentIndex: Int = -1
    private var cachedLocalTracks: List<NovaTrack> = emptyList()

    @Volatile
    private var loadingStartedAtMs: Long = 0L

    @Volatile
    var currentTrack: NovaTrack? = null
        private set

    @Volatile
    var isPlaying: Boolean = false
        private set

    @Volatile
    var isLoading: Boolean = false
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

    private fun isTransitionLocked(): Boolean {
        return isLoading && (System.currentTimeMillis() - loadingStartedAtMs) < LOADING_LOCK_TIMEOUT_MS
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

    // ================= ZERO AUTO-CACHE STORAGE GUARD + MANUAL MP3 DOWNLOAD =================

    private fun getLegacyCacheDir(context: Context): File =
        File(context.applicationContext.filesDir, "novamusic_cache")

    private fun sanitizeId(id: String): String =
        id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48)

    fun getCachedAudioFile(context: Context, trackId: String): File =
        File(getLegacyCacheDir(context), "${sanitizeId(trackId)}.audio")

    fun getCachedArtFile(context: Context, trackId: String): File =
        File(getLegacyCacheDir(context), "${sanitizeId(trackId)}.art")

    /**
     * 20-day background auto-cache is permanently disabled to protect phone storage.
     * Only songs explicitly saved/stored on the device count as offline.
     */
    fun isTrackCachedOffline(context: Context, track: NovaTrack): Boolean {
        return track.isLocal
    }

    fun getCachedArtPath(context: Context, track: NovaTrack): String? {
        return null
    }

    /**
     * Purges any leftover files from the old 20-day auto-cache folder once to reclaim phone storage.
     */
    fun cleanupExpiredCacheAsync(context: Context) {
        if (!legacyCachePurged.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        downloadExecutor.execute {
            purgeLegacyAutoCacheSync(appCtx)
        }
    }

    private fun purgeLegacyAutoCacheSync(appContext: Context) {
        try {
            val dir = getLegacyCacheDir(appContext)
            if (dir.exists()) {
                dir.listFiles()?.forEach { f ->
                    try {
                        f.delete()
                    } catch (_: Exception) {
                    }
                }
                dir.delete()
            }
        } catch (_: Exception) {
        }
    }

    fun downloadTrackToDevice(
        context: Context,
        track: NovaTrack,
        onComplete: (Boolean, String) -> Unit
    ) {
        val appCtx = context.applicationContext
        if (track.isLocal) {
            mainHandler.post { onComplete(true, "Already saved in phone storage") }
            return
        }
        if (!downloadingInFlight.add(track.id)) {
            mainHandler.post { onComplete(false, "Already downloading...") }
            return
        }

        downloadExecutor.execute {
            var tempFile: File? = null
            try {
                val tmp = File(appCtx.cacheDir, "novapulse_dl_${sanitizeId(track.id)}_${System.currentTimeMillis()}.tmp")
                tempFile = tmp
                val ok = downloadFileSync(track.streamUrl, tmp, maxBytes = 35L * 1024 * 1024)
                if (!ok) {
                    mainHandler.post { onComplete(false, "Download failed. Check internet.") }
                    return@execute
                }

                val safeTitle = track.title.replace(Regex("[^a-zA-Z0-9 ._-]"), "").trim().take(42).ifBlank { "NovaSong" }
                val safeArtist = track.artist.substringBefore(",").replace(Regex("[^a-zA-Z0-9 ._-]"), "").trim().take(24)
                val ext = if (track.streamUrl.lowercase(Locale.ENGLISH).contains(".mp3")) "mp3" else "m4a"
                val mime = if (ext == "mp3") "audio/mpeg" else "audio/mp4"
                val displayName = if (safeArtist.isNotBlank()) "$safeTitle - $safeArtist.$ext" else "$safeTitle.$ext"

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                        put(MediaStore.Audio.Media.TITLE, track.title)
                        put(MediaStore.Audio.Media.ARTIST, track.artist)
                        put(MediaStore.Audio.Media.MIME_TYPE, mime)
                        put(MediaStore.Audio.Media.IS_MUSIC, 1)
                        put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/NovaPulse")
                        put(MediaStore.Audio.Media.IS_PENDING, 1)
                    }
                    val uri = appCtx.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                    if (uri == null) {
                        mainHandler.post { onComplete(false, "Could not create audio file") }
                        return@execute
                    }
                    appCtx.contentResolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(tmp).use { inp -> inp.copyTo(out) }
                    }
                    val doneValues = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
                    appCtx.contentResolver.update(uri, doneValues, null, null)
                } else {
                    @Suppress("DEPRECATION")
                    val musicDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "NovaPulse")
                    if (!musicDir.exists()) musicDir.mkdirs()
                    val dest = File(musicDir, displayName)
                    FileInputStream(tmp).use { inp ->
                        FileOutputStream(dest).use { out -> inp.copyTo(out) }
                    }
                }

                mainHandler.post { onComplete(true, "Saved to Music/NovaPulse!") }
            } catch (_: Exception) {
                mainHandler.post { onComplete(false, "Save failed. Check storage space.") }
            } finally {
                try {
                    tempFile?.delete()
                } catch (_: Exception) {
                }
                downloadingInFlight.remove(track.id)
            }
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
                setRequestProperty("User-Agent", "NovaPulse/5.0 (Android)")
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
        cleanupExpiredCacheAsync(appCtx)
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
                setRequestProperty("User-Agent", "NovaPulse/5.0 (Android)")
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

    // ================= STRICT ONE-CLICK = ONE-SONG PLAYBACK ENGINE =================

    fun playFromQueue(context: Context, tracks: List<NovaTrack>, index: Int) {
        if (tracks.isEmpty() || index !in tracks.indices) return
        val token = playbackToken.incrementAndGet()
        queue = tracks.toList()
        currentIndex = index
        playTrackInternal(context.applicationContext, queue[index], token)
    }

    private fun playTrackInternal(appContext: Context, track: NovaTrack, token: Long) {
        if (token != playbackToken.get()) return
        cleanupExpiredCacheAsync(appContext)
        releasePlayerOnly()
        currentTrack = track
        isPlaying = false
        isLoading = true
        loadingStartedAtMs = System.currentTimeMillis()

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

            // Direct streaming for online tracks — zero background disk caching
            if (track.isLocal) {
                mp.setDataSource(appContext, Uri.parse(track.streamUrl))
            } else {
                mp.setDataSource(track.streamUrl)
            }

            mp.setOnPreparedListener { readyPlayer ->
                if (token != playbackToken.get()) {
                    try {
                        readyPlayer.release()
                    } catch (_: Exception) {
                    }
                    return@setOnPreparedListener
                }
                try {
                    readyPlayer.start()
                    isLoading = false
                    isPlaying = true
                    notifyState(appContext)
                } catch (_: Exception) {
                    isLoading = false
                    isPlaying = false
                    notifyState(appContext)
                }
            }
            mp.setOnCompletionListener {
                if (token != playbackToken.get()) return@setOnCompletionListener
                handleTrackFinished(appContext, track, forceAutoNext = false)
            }
            mp.setOnErrorListener { _, _, _ ->
                if (token != playbackToken.get()) return@setOnErrorListener true
                isLoading = false
                isPlaying = false
                notifyState(appContext)
                true
            }
            mp.prepareAsync()
            player = mp
        } catch (_: Exception) {
            isLoading = false
            isPlaying = false
            notifyState(appContext)
        }
    }

    private fun handleTrackFinished(appContext: Context, finishedTrack: NovaTrack, forceAutoNext: Boolean) {
        if (!forceAutoNext && repeatOneEnabled) {
            val token = playbackToken.incrementAndGet()
            playTrackInternal(appContext, finishedTrack, token)
            return
        }

        val prefs = PrefsManager(appContext)
        if (!forceAutoNext && !prefs.musicAutoNextSimilar) {
            // Keep paused at end like real music apps instead of killing the player
            isPlaying = false
            isLoading = false
            try {
                player?.seekTo(0)
            } catch (_: Exception) {
            }
            notifyState(appContext)
            return
        }

        if (finishedTrack.isLocal) {
            val pool = if (cachedLocalTracks.isNotEmpty()) cachedLocalTracks else queue.filter { it.isLocal }
            val nextLocal = pickBestLocalMatch(pool, finishedTrack)
            if (nextLocal != null) {
                val token = playbackToken.incrementAndGet()
                queue = pool
                currentIndex = pool.indexOf(nextLocal).coerceAtLeast(0)
                playTrackInternal(appContext, nextLocal, token)
            } else {
                isPlaying = false
                isLoading = false
                notifyState(appContext)
            }
            return
        }

        // Lock state immediately so extra rapid clicks never stack up!
        val token = playbackToken.incrementAndGet()
        releasePlayerOnly()
        isPlaying = false
        isLoading = true
        loadingStartedAtMs = System.currentTimeMillis()
        notifyState(appContext)

        executor.execute {
            if (token != playbackToken.get()) return@execute
            val similar = fetchSimilarTracksSync(appContext, finishedTrack)
            if (token != playbackToken.get()) return@execute

            val nextPick = similar.firstOrNull { !playedHistoryIds.contains(it.id) }
                ?: similar.firstOrNull { it.id != finishedTrack.id }

            mainHandler.post {
                if (token != playbackToken.get()) return@post
                if (nextPick != null) {
                    queue = similar
                    currentIndex = similar.indexOf(nextPick).coerceAtLeast(0)
                    playTrackInternal(appContext, nextPick, token)
                } else if (queue.size > 1 && currentIndex + 1 < queue.size) {
                    currentIndex++
                    playTrackInternal(appContext, queue[currentIndex], token)
                } else {
                    isLoading = false
                    isPlaying = false
                    notifyState(appContext)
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
        if (isTransitionLocked()) return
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
        // If player was released while a track is still loaded, cleanly restart that track
        val track = currentTrack
        if (track != null) {
            val token = playbackToken.incrementAndGet()
            playTrackInternal(appCtx, track, token)
            return
        }
        MediaListenerService.togglePlayPause(appCtx)
    }

    /**
     * Strict 1-click = 1-song skip! Ignores spam clicks while loading and jumps instantly inside queue
     */
    fun playNext(context: Context) {
        if (isTransitionLocked()) return
        val appCtx = context.applicationContext

        if (queue.size > 1 && currentIndex in queue.indices) {
            val nextIdx = if (shuffleEnabled) {
                val others = queue.indices.filter { it != currentIndex }
                others.random()
            } else if (currentIndex + 1 < queue.size) {
                currentIndex + 1
            } else {
                -1
            }

            if (nextIdx in queue.indices) {
                val token = playbackToken.incrementAndGet()
                currentIndex = nextIdx
                playTrackInternal(appCtx, queue[nextIdx], token)
                return
            }
        }

        val cur = currentTrack
        if (cur != null && PrefsManager(appCtx).musicAutoNextSimilar) {
            handleTrackFinished(appCtx, cur, forceAutoNext = true)
            return
        }

        if (queue.isNotEmpty()) {
            val token = playbackToken.incrementAndGet()
            currentIndex = 0
            playTrackInternal(appCtx, queue[0], token)
        } else {
            MediaListenerService.skipNext(appCtx)
        }
    }

    fun playPrevious(context: Context) {
        if (isTransitionLocked()) return
        val appCtx = context.applicationContext
        if (queue.isNotEmpty() && currentIndex >= 0) {
            val token = playbackToken.incrementAndGet()
            currentIndex = if (currentIndex - 1 < 0) queue.lastIndex else currentIndex - 1
            playTrackInternal(appCtx, queue[currentIndex], token)
        } else {
            MediaListenerService.skipPrevious(appCtx)
        }
    }

    fun getCurrentPositionMs(): Int = try { player?.currentPosition ?: 0 } catch (_: Exception) { 0 }

    fun getDurationMs(): Int = try { player?.duration ?: 0 } catch (_: Exception) { 0 }

    fun seekTo(ms: Int) {
        if (isLoading) return
        try {
            player?.seekTo(ms.coerceAtLeast(0))
        } catch (_: Exception) {
        }
    }

    fun stopAndRelease(context: Context? = null) {
        playbackToken.incrementAndGet()
        releasePlayerOnly()
        currentTrack = null
        isPlaying = false
        isLoading = false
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
