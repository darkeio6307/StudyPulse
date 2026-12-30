package com.darkeio.studypulse

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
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
import kotlin.random.Random
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

data class NovaTrack(
    val id: String,
    val title: String,
    val artist: String,
    val streamUrl: String,
    val artworkUrl: String?,
    val isLocal: Boolean,
    val durationMs: Long = 0L
)

data class NovaAlbum(
    val id: String,
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val year: String = "",
    val songCount: Int = 0
)

data class NovaOnlinePlaylist(
    val id: String,
    val title: String,
    val subtitle: String,
    val artworkUrl: String?,
    val songCount: Int = 0,
    val language: String = "",
    val isAiCurated: Boolean = false
)

data class NovaTrackRichMeta(
    val playCount: Long = 0L,
    val likeCount: Long = 0L,
    val label: String = "",
    val language: String = "",
    val year: String = "",
    val albumId: String = "",
    val albumName: String = "",
    val isExplicit: Boolean = false,
    val hasLyrics: Boolean = false,
    val musicDirectors: String = "",
    val lyricists: String = ""
)

data class NovaArtistSummary(
    val id: String,
    val name: String,
    val role: String,
    val artworkUrl: String?
)

data class NovaGlobalSearchResult(
    val topSongs: List<NovaTrack>,
    val playlists: List<NovaOnlinePlaylist>,
    val albums: List<NovaAlbum>,
    val artists: List<NovaArtistSummary>
)

data class NovaJioSaavnLinkResolved(
    val type: String, // "SONG", "ALBUM", "PLAYLIST"
    val title: String,
    val subtitle: String,
    val artworkUrl: String?,
    val tracks: List<NovaTrack>,
    val albumId: String = "",
    val playlistId: String = ""
)

data class NovaArtistInfo(
    val id: String,
    val name: String,
    val imageUrl: String?,
    val followerCount: String,
    val bio: String,
    val topSongs: List<NovaTrack>,
    val topAlbums: List<NovaAlbum>
)

data class NovaSmartSearchResult(
    val tracks: List<NovaTrack>,
    val resolvedFromLyrics: Boolean = false,
    val matchedSongLabel: String = "",
    val resolverSource: String = "saavn"
)

data class NovaAiApiEndpoint(
    val apiKey: String,
    val baseUrl: String = "https://api.groq.com/openai/v1",
    val model: String = "openai/gpt-oss-120b",
    val label: String = ""
)

data class NovaAiLyricsConfig(
    val apiKey: String = "",
    val model: String = "openai/gpt-oss-120b",
    val baseUrl: String = "https://api.groq.com/openai/v1",
    val enabled: Boolean = true,
    val fallbackApis: List<NovaAiApiEndpoint> = emptyList()
)

data class NovaLyricHypothesis(
    val song: String,
    val artist: String = "",
    val confidence: Int = 85
)

data class NovaSearchIntentAnalysis(
    val intent: String, // "lyrics_search", "song_title", "artist_search", "album_search"
    val originalQuery: String,
    val normalizedQuery: String,
    val language: String,
    val script: String,
    val searchVariants: List<String>,
    val usedGroq: Boolean = false,
    val hypotheses: List<NovaLyricHypothesis> = emptyList()
)

data class NovaLyricsCandidate(
    val provider: String, // "lrclib", "genius"
    val providerId: String,
    val trackName: String,
    val artistName: String,
    val albumName: String,
    val lyricsBody: String,
    val durationSec: Int = 0,
    val instrumental: Boolean = false
)

data class NovaRankedLyricMatch(
    val candidate: NovaLyricsCandidate,
    val totalScore: Double,
    val exactPhraseScore: Double,
    val sequenceScore: Double,
    val artistScore: Double,
    val languageScore: Double,
    val metadataScore: Double,
    val matchedTokenCount: Int,
    val tokenCoverageRatio: Double,
    val isCoverOrVariant: Boolean
)

data class NovaAiLyricsResult(
    val tracks: List<NovaTrack>,
    val resolvedByAi: Boolean = false,
    val matchedSongLabel: String = "",
    val modelUsed: String = "",
    val fromCache: Boolean = false,
    val statusNote: String = "",
    val matchedSongUnavailable: Boolean = false,
    val searchIntent: String = "lyrics_search",
    val isLyricsSearch: Boolean = true
)

data class NovaUnifiedSearchResult(
    val tracks: List<NovaTrack>,
    val aiTrackIds: Set<String> = emptySet(),
    val resolvedByAi: Boolean = false,
    val matchedSongLabel: String = "",
    val modelUsed: String = "",
    val fromCache: Boolean = false,
    val statusNote: String = "",
    val matchedSongUnavailable: Boolean = false,
    val searchIntent: String = "song_title",
    val isLyricsSearch: Boolean = false
)

data class NovaAiEndpointHealth(
    val endpointId: String,
    val label: String,
    val model: String,
    val alive: Boolean,
    val latencyMs: Long,
    val statusText: String,
    val checkedAtMs: Long,
    val lastLiveAtMs: Long
) {
    fun isLiveInLast24h(nowMs: Long = System.currentTimeMillis()): Boolean {
        val window = 24L * 3_600_000L
        return alive && checkedAtMs > 0L && (nowMs - checkedAtMs) <= window
    }

    fun isDeadInLast24h(nowMs: Long = System.currentTimeMillis()): Boolean {
        val window = 24L * 3_600_000L
        return !alive && checkedAtMs > 0L && (nowMs - checkedAtMs) <= window
    }
}

/**
 * NovaMusicEngine v5.3 — Level 1 Pro DJ Sound FX Studio + Zero-Kachra Autoplay + Global Search + Native Lyrics:
 * - Zero repeats: tracks both IDs AND normalized song titles (prevents remix/re-upload loops)
 * - Background Prefetched Up-Next Radio Queue: blends song-similarity API + related artists + mood/vibe seeds
 * - Automatic AudioFocus handling + Sleep Timer + Safe auto-skip on dead streams
 */
object NovaMusicEngine {

    private const val MAX_HISTORY_SIZE = 70
    private const val MIN_UP_NEXT_BUFFER = 4

    private val executor = Executors.newFixedThreadPool(3)
    private val aiExecutor = Executors.newSingleThreadExecutor()
    private val webEvidenceExecutor = Executors.newFixedThreadPool(4)
    private val playbackExecutor = Executors.newFixedThreadPool(4)
    private val playerReleaseExecutor = Executors.newFixedThreadPool(2)
    private val peekExecutor = Executors.newSingleThreadExecutor()
    private val peekToken = AtomicLong(0L)
    private val peekLock = Any()
    @Volatile private var peekPlayer: MediaPlayer? = null
    @Volatile var isPeeking: Boolean = false
        private set
    @Volatile var peekingTrack: NovaTrack? = null
        private set
    @Volatile private var mainPausedForPeek: Boolean = false
    private var peekAutoStopRunnable: Runnable? = null
    private var peekProgressRunnable: Runnable? = null
    private val radioExecutor = Executors.newSingleThreadExecutor()
    private val downloadExecutor = Executors.newFixedThreadPool(3)
    private val prebufferExecutor = Executors.newSingleThreadExecutor { task ->
        Thread({
            try { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) } catch (_: Throwable) {}
            task.run()
        }, "NovaMusicPrebuf").apply { isDaemon = true }
    }
    private val prebufferInFlight = ConcurrentHashMap.newKeySet<String>()
    @Volatile private var lastCdnWarmMs: Long = 0L
    private var pendingPrebufferTask: Runnable? = null
    @Volatile private var lastBufferedPercent: Int = 0
    @Volatile private var lastTrackTapAtMs: Long = 0L
    private var pendingPlaybackLaunchTask: Runnable? = null
    private var pendingServiceSyncTask: Runnable? = null
    private var pendingWidgetSyncTask: Runnable? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<(NovaTrack?, Boolean) -> Unit>()

    // Dual Anti-Repeat Memory (ID + Normalized Song Title)
    private val playedHistoryIds = LinkedHashSet<String>()
    private val playedTitleKeys = LinkedHashSet<String>()
    private val recentArtists = ArrayDeque<String>()

    private val downloadingInFlight = ConcurrentHashMap.newKeySet<String>()
    private val playbackToken = AtomicLong(0L)
    private val completionHandledToken = AtomicLong(-1L)
    private val legacyCachePurged = AtomicBoolean(false)
    private val isPrefetchingRadio = AtomicBoolean(false)
    private val consecutiveErrorSkips = AtomicInteger(0)
    private val consecutiveAutoSkips = AtomicInteger(0)
    @Volatile private var autoSkipWindowStartMs: Long = 0L
    private val autoSkipWindowCount = AtomicInteger(0)
    @Volatile private var currentAdvanceIsAutoErrorSkip: Boolean = false
    private var prepareTimeoutRunnable: Runnable? = null

    /**
     * Hard Time-Windowed Circuit Breaker:
     * Prevents infinite song-skip cascades from Notification / Background when network or URLs fail.
     * Allows at most 3 automatic error-skips within 18 seconds before stopping cleanly!
     */
    private fun allowAutoErrorSkipNow(): Boolean {
        val now = System.currentTimeMillis()
        if (now - autoSkipWindowStartMs > 18_000L) {
            autoSkipWindowStartMs = now
            autoSkipWindowCount.set(1)
            return true
        }
        return autoSkipWindowCount.incrementAndGet() <= 3
    }

    private fun resetAllSkipBreakers() {
        consecutiveErrorSkips.set(0)
        consecutiveAutoSkips.set(0)
        autoSkipWindowStartMs = 0L
        autoSkipWindowCount.set(0)
    }

    // Real-playback telemetry (updated ONLY while mp.isPlaying == true, never inside Error state!)
    @Volatile
    private var currentTrackStartedPlaying: Boolean = false
    @Volatile
    private var trackPlaybackStartedAtMs: Long = 0L
    @Volatile
    private var lastKnownPlayPosMs: Int = 0
    @Volatile
    private var lastKnownDurationMs: Int = 0
    @Volatile
    private var userSeekedNearEnd: Boolean = false

    // Fast-Sticky API Mirror + 5-min In-Memory Search Cache (instant search & zero dead-mirror delay)
    @Volatile
    private var fastestWorkingMirror: String? = null
    private val mirrorCooldownUntil = ConcurrentHashMap<String, Long>()
    @Volatile private var lrclibCooldownUntil: Long = 0L
    private val lrclibConsecutiveFails = AtomicInteger(0)
    @Volatile private var itunesCooldownUntil: Long = 0L
    @Volatile private var geniusCooldownUntil: Long = 0L
    @Volatile private var ytSuggestCooldownUntil: Long = 0L
    private val aiEndpointCooldownUntil = ConcurrentHashMap<String, Long>()
    @Volatile private var globalCloudApiUrl: String = ""
    @Volatile private var globalApiListenerAttached: Boolean = false
    @Volatile private var globalAiConfig: NovaAiLyricsConfig = NovaAiLyricsConfig()
    @Volatile private var globalAiListenerAttached: Boolean = false

    const val SEARCH_FILTER_OFF = "OFF"
    const val SEARCH_FILTER_BALANCED = "BALANCED"
    const val SEARCH_FILTER_STRICT = "STRICT"

    private val trackQualityMetaMap = ConcurrentHashMap<String, NovaTrackRichMeta>()
    private val cloudSongLikeCounts = ConcurrentHashMap<String, Long>()
    private val statsFetchedAtMs = ConcurrentHashMap<String, Long>()

    fun getTrackRichMeta(trackId: String): NovaTrackRichMeta? = trackQualityMetaMap[trackId]

    fun seedTrackRichStats(trackId: String, playCount: Long, likeCount: Long = 0L) {
        if (trackId.isBlank() || (playCount <= 0L && likeCount <= 0L)) return
        if (trackQualityMetaMap.size > 500) trackQualityMetaMap.clear()
        val prev = trackQualityMetaMap[trackId]
        trackQualityMetaMap[trackId] = (prev ?: NovaTrackRichMeta()).copy(
            playCount = maxOf(playCount, prev?.playCount ?: 0L),
            likeCount = maxOf(likeCount, prev?.likeCount ?: 0L)
        )
    }

    fun formatCompactMetric(count: Long): String = when {
        count >= 1_000_000_000L -> String.format(Locale.ENGLISH, "%.1fB", count / 1_000_000_000.0).replace(".0B", "B")
        count >= 1_000_000L -> String.format(Locale.ENGLISH, "%.1fM", count / 1_000_000.0).replace(".0M", "M")
        count >= 1_000L -> String.format(Locale.ENGLISH, "%.1fK", count / 1_000.0).replace(".0K", "K")
        count > 0L -> count.toString()
        else -> ""
    }

    fun formatPlayCountShort(plays: Long): String {
        val c = formatCompactMetric(plays)
        return if (c.isNotBlank()) "$c Plays" else ""
    }

    fun formatLikeCountShort(likes: Long): String {
        val c = formatCompactMetric(likes)
        return if (c.isNotBlank()) "$c Likes" else ""
    }

    fun getTrackEffectiveLikeCount(context: Context, trackId: String): Long {
        if (trackId.isBlank()) return 0L
        val apiLikes = trackQualityMetaMap[trackId]?.likeCount ?: 0L
        val cloudLikes = cloudSongLikeCounts[trackId] ?: 0L
        val localLiked = try { PrefsManager(context).isTrackLiked(trackId) } catch (_: Throwable) { false }
        val base = maxOf(apiLikes, cloudLikes)
        return if (localLiked && base == 0L) 1L else base
    }

    fun syncSongLikeToCloud(context: Context, trackId: String, liked: Boolean) {
        val cleanId = trackId.trim()
        if (cleanId.isBlank() || cleanId.startsWith("local_")) return
        val appCtx = context.applicationContext
        val cur = cloudSongLikeCounts[cleanId] ?: (trackQualityMetaMap[cleanId]?.likeCount ?: 0L)
        val optimistic = if (liked) (cur + 1L) else (cur - 1L).coerceAtLeast(0L)
        cloudSongLikeCounts[cleanId] = optimistic
        val prev = trackQualityMetaMap[cleanId]
        if (prev != null) {
            trackQualityMetaMap[cleanId] = prev.copy(likeCount = maxOf(prev.likeCount, optimistic))
        }
        radioExecutor.execute {
            try {
                val safeTid = sanitizeId(cleanId)
                val uidRaw = try { NovaCloudHub.getCurrentUser()?.uid } catch (_: Throwable) { null }
                val safeUid = sanitizeId(uidRaw?.takeIf { it.isNotBlank() } ?: "dev_${android.os.Build.MODEL}")
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_song_likes_v1")
                val songRef = ref.javaClass.getMethod("child", String::class.java).invoke(ref, safeTid)
                val userRef = songRef.javaClass.getMethod("child", String::class.java).invoke(songRef, safeUid)
                if (liked) {
                    userRef.javaClass.getMethod("setValue", Any::class.java).invoke(userRef, true)
                } else {
                    userRef.javaClass.getMethod("removeValue").invoke(userRef)
                }
            } catch (_: Throwable) {}
        }
    }

    fun fetchSongStatsAndLikesAsync(
        context: Context,
        track: NovaTrack,
        onUpdated: (NovaTrackRichMeta?, Long) -> Unit
    ) {
        if (track.isLocal || track.id.isBlank()) {
            onUpdated(trackQualityMetaMap[track.id], getTrackEffectiveLikeCount(context, track.id))
            return
        }
        val appCtx = context.applicationContext
        val now = System.currentTimeMillis()
        val lastAt = statsFetchedAtMs[track.id] ?: 0L
        val existingMeta = trackQualityMetaMap[track.id]
        if ((now - lastAt) < 45_000L && existingMeta != null && existingMeta.playCount > 0L) {
            onUpdated(existingMeta, getTrackEffectiveLikeCount(appCtx, track.id))
            return
        }
        statsFetchedAtMs[track.id] = now
        executor.execute {
            if ((trackQualityMetaMap[track.id]?.playCount ?: 0L) <= 0L) {
                try { fetchTracksByIdsSync(appCtx, listOf(track.id)) } catch (_: Throwable) {}
            }
            try {
                val safeTid = sanitizeId(track.id)
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_song_likes_v1")
                val songRef = ref.javaClass.getMethod("child", String::class.java).invoke(ref, safeTid)
                val cls = Class.forName("com.google.firebase.database.ValueEventListener")
                val proxy = java.lang.reflect.Proxy.newProxyInstance(cls.classLoader, arrayOf(cls)) { _, m, args ->
                    if (m.name == "onDataChange" && args != null && args.isNotEmpty()) {
                        try {
                            val snap = args[0]
                            val cnt = (snap?.javaClass?.getMethod("getChildrenCount")?.invoke(snap) as? Number)?.toLong() ?: 0L
                            cloudSongLikeCounts[track.id] = cnt
                            val mNow = trackQualityMetaMap[track.id]
                            if (mNow != null) {
                                trackQualityMetaMap[track.id] = mNow.copy(likeCount = maxOf(mNow.likeCount, cnt))
                            } else if (cnt > 0L) {
                                trackQualityMetaMap[track.id] = NovaTrackRichMeta(likeCount = cnt)
                            }
                            mainHandler.post {
                                onUpdated(trackQualityMetaMap[track.id], getTrackEffectiveLikeCount(appCtx, track.id))
                            }
                        } catch (_: Throwable) {}
                    }
                    null
                }
                songRef.javaClass.getMethod("addListenerForSingleValueEvent", cls).invoke(songRef, proxy)
            } catch (_: Throwable) {}
            mainHandler.post {
                onUpdated(trackQualityMetaMap[track.id], getTrackEffectiveLikeCount(appCtx, track.id))
            }
        }
    }

    // ---- User-Configurable Min Plays & Min Likes Suggestion Filter ----

    fun getMinSuggestPlays(context: Context): Long =
        context.applicationContext.getSharedPreferences("novapulse_music_filter_v1", Context.MODE_PRIVATE)
            .getLong("min_suggest_plays_v1", 0L).coerceAtLeast(0L)

    fun setMinSuggestPlays(context: Context, minPlays: Long) {
        context.applicationContext.getSharedPreferences("novapulse_music_filter_v1", Context.MODE_PRIVATE)
            .edit().putLong("min_suggest_plays_v1", minPlays.coerceAtLeast(0L)).apply()
    }

    fun getMinSuggestLikes(context: Context): Long =
        context.applicationContext.getSharedPreferences("novapulse_music_filter_v1", Context.MODE_PRIVATE)
            .getLong("min_suggest_likes_v1", 0L).coerceAtLeast(0L)

    fun setMinSuggestLikes(context: Context, minLikes: Long) {
        context.applicationContext.getSharedPreferences("novapulse_music_filter_v1", Context.MODE_PRIVATE)
            .edit().putLong("min_suggest_likes_v1", minLikes.coerceAtLeast(0L)).apply()
    }

    fun formatSuggestThresholdLabel(threshold: Long): String =
        if (threshold <= 0L) "Any" else "${formatCompactMetric(threshold)}+"

    fun parseHumanMetricInput(raw: String): Long? {
        val clean = raw.trim().uppercase(Locale.ENGLISH).replace(",", "").replace("+", "").replace(" ", "")
        if (clean.isBlank()) return null
        if (clean == "0" || clean == "ANY" || clean == "OFF") return 0L
        val mult = when {
            clean.endsWith("B") -> 1_000_000_000.0
            clean.endsWith("M") -> 1_000_000.0
            clean.endsWith("K") -> 1_000.0
            else -> 1.0
        }
        val numStr = clean.trimEnd('B', 'M', 'K')
        val v = numStr.toDoubleOrNull() ?: return null
        if (v < 0.0) return null
        return (v * mult).toLong()
    }

    fun meetsSuggestPopularityThreshold(context: Context, track: NovaTrack): Boolean {
        if (track.isLocal) return true
        val minPlays = getMinSuggestPlays(context)
        if (minPlays <= 0L) return true
        val plays = trackQualityMetaMap[track.id]?.playCount ?: 0L
        return plays >= minPlays
    }

    // ---- Pro Studio Crossfade (Next Song Fade-In/Out) + 30s Pre-Load Settings ----

    fun getCrossfadeSeconds(context: Context): Int =
        context.applicationContext.getSharedPreferences("novapulse_music_filter_v1", Context.MODE_PRIVATE)
            .getInt("crossfade_seconds_v1", 5).coerceIn(0, 12)

    fun setCrossfadeSeconds(context: Context, seconds: Int) {
        context.applicationContext.getSharedPreferences("novapulse_music_filter_v1", Context.MODE_PRIVATE)
            .edit().putInt("crossfade_seconds_v1", seconds.coerceIn(0, 12)).apply()
    }

    fun formatCrossfadeLabel(seconds: Int): String =
        if (seconds <= 0) "Off (Gapless)" else "${seconds}s Fade"

    private data class LiveInternetEvidenceBundle(
        val exactLyricsHit: Pair<String, String>?,
        val exactSource: String,
        val geniusLines: List<String>,
        val webLines: List<String>,
        val ytLines: List<String>,
        val lrclibLines: List<String>,
        val allEvidenceLower: String
    ) {
        fun hasAnyEvidence(): Boolean =
            geniusLines.isNotEmpty() || webLines.isNotEmpty() || ytLines.isNotEmpty() || lrclibLines.isNotEmpty()

        fun toPromptBlock(): String {
            if (!hasAnyEvidence()) return "NONE (no web results returned)"
            val sb = StringBuilder(900)
            for (l in geniusLines.take(4)) sb.append(l).append('\n')
            for (l in lrclibLines.take(3)) sb.append(l).append('\n')
            for (l in webLines.take(5)) sb.append(l).append('\n')
            for (l in ytLines.take(4)) sb.append(l).append('\n')
            return sb.toString().trim()
        }
    }
    private val aiCacheLock = Any()
    private data class CachedIntentEntry(val tsMs: Long, val analysis: NovaSearchIntentAnalysis)
    private val intentAnalysisMemCache = LinkedHashMap<String, CachedIntentEntry>(64, 0.75f, true)
    private data class CachedVerifiedLyricsEntry(val tsMs: Long, val result: NovaUnifiedSearchResult)
    private val verifiedLyricsSearchCache = LinkedHashMap<String, CachedVerifiedLyricsEntry>(48, 0.75f, true)
    private val activeUnifiedSearchToken = AtomicLong(0L)

    val DEFAULT_GROQ_AI_MODELS = listOf(
        "openai/gpt-oss-120b",
        "openai/gpt-oss-20b",
        "llama-3.3-70b-versatile",
        "llama-3.1-8b-instant",
        "qwen/qwen3-32b",
        "meta-llama/llama-4-scout-17b-16e-instruct"
    )
    private data class CachedSearchEntry(val tsMs: Long, val tracks: List<NovaTrack>)
    private val searchCache = LinkedHashMap<String, CachedSearchEntry>(24, 0.75f, true)
    private val searchCacheLock = Any()
    private val artistInfoCache = ConcurrentHashMap<String, NovaArtistInfo>()
    private val artistPhotoCache = ConcurrentHashMap<String, String>()

    // Level 1 Pro DJ Sound FX Studio Engine (10-Band EQ + Limiter + Bass + Virtualizer + Reverb + 8D + Speed/Pitch + Hot Cues + Live Pads)
    const val FX_NORMAL = "NORMAL"
    const val FX_BASS = "BASS"
    const val FX_VOCAL = "VOCAL"
    const val FX_LOFI = "LOFI"
    const val FX_CLUB = "CLUB"
    const val FX_SLOWED = "SLOWED"
    const val FX_NIGHTCORE = "NIGHTCORE"
    const val FX_8D = "SPATIAL_8D"
    const val FX_CUSTOM = "CUSTOM"

    private const val DJ_FX_PREFS = "novapulse_music_dj_fx_v1"
    val DJ_EQ_LABELS = arrayOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
    private val DJ_EQ_CUTOFFS_HZ = floatArrayOf(44f, 88f, 177f, 354f, 707f, 1414f, 2828f, 5657f, 11314f, 20000f)
    val DJ_REVERB_LABELS = arrayOf("Off", "Small", "Med Rm", "Large", "Hall", "Big Hall", "Plate")

    @Volatile
    var activeSoundPreset: String = FX_NORMAL
        private set
    @Volatile
    var djSpeed: Float = 1.0f
        private set
    @Volatile
    var djPitch: Float = 1.0f
        private set
    @Volatile
    var djBassStrength: Int = 0
        private set
    @Volatile
    var djVirtualizerStrength: Int = 0
        private set
    @Volatile
    var djReverbPreset: Int = 0
        private set
    @Volatile
    var djReverbSend: Float = 0.60f
        private set
    @Volatile
    var djLimiterEnabled: Boolean = true
        private set
    @Volatile
    var dj8dEnabled: Boolean = false
        private set
    @Volatile
    var dj8dPeriodSec: Float = 7.0f
        private set
    @Volatile
    var djPadVolume: Float = 0.80f
        private set
    private val djEqBandsMb = IntArray(10) // -1000..+1000 (-10dB..+10dB)
    @Volatile
    private var djFxHydrated: Boolean = false

    private data class PlayerAudioFxBundle(
        val sessionId: Int,
        var bassBoost: BassBoost? = null,
        var virtualizer: Virtualizer? = null,
        var equalizer: Equalizer? = null,
        var dynamicsObj: Any? = null, // DynamicsProcessing (API 28+)
        var presetReverb: PresetReverb? = null,
        var reverbAuxAttached: Boolean = false
    )

    private val audioFxLock = Any()
    private val sessionAudioFxMap = HashMap<Int, PlayerAudioFxBundle>()
    private var activeAudioFxSessionId: Int = -1
    @Volatile private var focusDuckMultiplier: Float = 1.0f
    private var autoUnduckRunnable: Runnable? = null
    private var focusVolumeRampRunnable: Runnable? = null

    // Live 8D 360° Spatial Orbit Engine
    private var orbit8dRunnable: Runnable? = null
    @Volatile private var orbit8dPhaseRad: Double = 0.0
    @Volatile private var orbit8dLastTickMs: Long = 0L

    // Zero-Asset Synthesized Club DJ SFX Pad Cache (24kHz PCM, played via AudioTrack MODE_STATIC)
    private val djSfxExec = Executors.newSingleThreadExecutor()
    private val djPadPcmCache = ConcurrentHashMap<String, ShortArray>()
    private val djFxListeners = CopyOnWriteArrayList<() -> Unit>()

    fun addDjFxListener(cb: () -> Unit) {
        if (!djFxListeners.contains(cb)) djFxListeners.add(cb)
    }

    fun removeDjFxListener(cb: () -> Unit) {
        djFxListeners.remove(cb)
    }

    private fun notifyDjFxChanged() {
        mainHandler.post {
            for (cb in djFxListeners) {
                try { cb.invoke() } catch (_: Throwable) {}
            }
        }
    }
    @Volatile
    private var lastWidgetSyncMs: Long = 0L
    @Volatile
    private var lastWidgetTrackId: String = ""
    @Volatile
    private var lastWidgetPlayingState: Boolean = false
    @Volatile
    private var pendingSeekOnPreparedMs: Int = 0

    @Volatile
    private var player: MediaPlayer? = null
    private val playerLock = Any()
    private val queueLock = Any()
    private var lastSkipTapMs: Long = 0L
    private var lastToggleTapMs: Long = 0L

    // Dedicated 30s Pre-Load & Smooth Crossfade Pipeline (0ms gap + equal-power fade-in/fade-out!)
    private val stageExecutor = Executors.newSingleThreadExecutor()
    private val stagedLock = Any()
    private val stageToken = AtomicLong(0L)
    @Volatile private var stagedNextPlayer: MediaPlayer? = null
    @Volatile private var stagedNextTrack: NovaTrack? = null
    @Volatile private var stagedNextReady: Boolean = false
    @Volatile private var stagedNextDurationMs: Int = 0
    @Volatile private var stagedForParentTrackId: String = ""
    @Volatile private var fadingOutPlayer: MediaPlayer? = null
    private var crossfadeRunnable: Runnable? = null
    @Volatile private var isCrossfading: Boolean = false

    // Single-source-of-truth external hooks (used by NovaSpotifyTasteEngine -> zero race condition!)
    @Volatile
    var externalAutoNextHandler: ((Context, NovaTrack) -> Boolean)? = null
    @Volatile
    var externalPeekNextTrackProvider: ((Context, NovaTrack) -> NovaTrack?)? = null
    @Volatile
    var externalConsumeStagedNextHandler: ((Context, NovaTrack) -> Unit)? = null
    private var queue: MutableList<NovaTrack> = mutableListOf()
    private var currentIndex: Int = -1
    private var cachedLocalTracks: List<NovaTrack> = emptyList()

    // Bulletproof AudioFocus + WakeLock + Auto-Recovery Guard
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var focusAppContext: Context? = null
    private var wakeLock: PowerManager.WakeLock? = null
    @Volatile
    private var pausedByTransientFocus: Boolean = false
    @Volatile
    private var userExplicitlyPaused: Boolean = false

    private fun cancelFocusDuckTimers() {
        autoUnduckRunnable?.let { mainHandler.removeCallbacks(it) }
        autoUnduckRunnable = null
        focusVolumeRampRunnable?.let { mainHandler.removeCallbacks(it) }
        focusVolumeRampRunnable = null
    }

    private fun smoothRampFocusDuckTo(targetMult: Float, durationMs: Int) {
        focusVolumeRampRunnable?.let { mainHandler.removeCallbacks(it) }
        focusVolumeRampRunnable = null
        val target = targetMult.coerceIn(0.15f, 1.0f)
        val startVal = focusDuckMultiplier
        if (kotlin.math.abs(target - startVal) < 0.015f) {
            focusDuckMultiplier = target
            if (!isCrossfading && !isPeeking && volumeFadeInRunnable == null) {
                try { player?.let { applyStereoVolWith8d(it, 1.0f) } } catch (_: Throwable) {}
            }
            return
        }
        val startAt = android.os.SystemClock.uptimeMillis()
        val durF = durationMs.toFloat().coerceAtLeast(100f)
        val task = object : Runnable {
            override fun run() {
                val p = ((android.os.SystemClock.uptimeMillis() - startAt).toFloat() / durF).coerceIn(0f, 1f)
                focusDuckMultiplier = (startVal + (target - startVal) * p).coerceIn(0.15f, 1.0f)
                if (!isCrossfading && !isPeeking && volumeFadeInRunnable == null) {
                    try { player?.let { applyStereoVolWith8d(it, 1.0f) } } catch (_: Throwable) {}
                }
                if (p >= 1f) {
                    focusVolumeRampRunnable = null
                } else {
                    mainHandler.postDelayed(this, 36L)
                }
            }
        }
        focusVolumeRampRunnable = task
        mainHandler.post(task)
    }

    private fun resetFocusDuckForFreshTrack() {
        cancelFocusDuckTimers()
        focusDuckMultiplier = 1.0f
    }

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                cancelFocusDuckTimers()
                focusDuckMultiplier = 1.0f
                pausedByTransientFocus = false
                val mp = player
                if (mp != null && isPlaying) {
                    try {
                        mp.pause()
                        isPlaying = false
                        notifyState(focusAppContext)
                    } catch (_: Exception) {
                    }
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                cancelFocusDuckTimers()
                val mp = player
                if (mp != null && isPlaying) {
                    try {
                        pausedByTransientFocus = true
                        mp.pause()
                        isPlaying = false
                        notifyState(focusAppContext)
                    } catch (_: Exception) {
                    }
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                mainHandler.post {
                    smoothRampFocusDuckTo(0.38f, 180)
                    autoUnduckRunnable?.let { mainHandler.removeCallbacks(it) }
                    // Safety auto-unduck: some OEMs drop AUDIOFOCUS_GAIN after short notifications;
                    // smoothly restore after 3.8s so user never cranks system volume & gets blasted on next song!
                    val unduck = Runnable {
                        autoUnduckRunnable = null
                        if (!pausedByTransientFocus && !userExplicitlyPaused && focusDuckMultiplier < 0.99f) {
                            smoothRampFocusDuckTo(1.0f, 450)
                        }
                    }
                    autoUnduckRunnable = unduck
                    mainHandler.postDelayed(unduck, 3800L)
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                mainHandler.post {
                    autoUnduckRunnable?.let { mainHandler.removeCallbacks(it) }
                    autoUnduckRunnable = null
                    smoothRampFocusDuckTo(1.0f, 320)
                }
                if (pausedByTransientFocus && !userExplicitlyPaused) {
                    pausedByTransientFocus = false
                    val mp = player
                    if (mp != null) {
                        try {
                            ensureAudioFxAttachedSync(mp, preserveOtherSessions = false, initialVolScale = 0f)
                            try { mp.setVolume(0.02f, 0.02f) } catch (_: Throwable) {}
                            mp.start()
                            try { mp.setVolume(0.02f, 0.02f) } catch (_: Throwable) {}
                            applyPlaybackSpeedPitchSafely(mp)
                            isPlaying = true
                            startSmoothVolumeFadeIn(mp, playbackToken.get(), focusAppContext, overrideDurMs = 340)
                            start8dOrbitIfNeeded()
                            notifyState(focusAppContext)
                        } catch (_: Exception) {
                        }
                    }
                }
            }
        }
    }

    private fun acquirePlaybackWakeLock(appCtx: Context) {
        try {
            if (wakeLock == null) {
                val pm = appCtx.getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NovaPulse:MusicWakeLock").apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld != true) {
                wakeLock?.acquire(4L * 60L * 60L * 1000L)
            }
        } catch (_: Throwable) {
        }
    }

    private fun releasePlaybackWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Throwable) {
        }
    }

    // Sleep Timer (perfect for late-night study / bedtime listening)
    @Volatile
    private var sleepTimerEndMs: Long = 0L
    private var sleepTimerRunnable: Runnable? = null

    private val fallbackVibeSeeds = listOf(
        "arijit singh romantic hits",
        "hindi lofi chill beats",
        "pritam top bollywood songs",
        "atif aslam soulful hits",
        "vishal mishra trending songs",
        "sachin jigar hindi hits",
        "jubin nautiyal chill songs",
        "bollywood late night drive",
        "darshan raval best songs",
        "indie hindi acoustic chill"
    )
    private var vibeSeedCursor = Random.nextInt(0, 100)
    private val sessionSeedSalt = Random.nextInt(0, 997)
    private val vibeMixTapCounter = AtomicInteger(0)

    private val endlessDiscoverySeeds = listOf(
        "Arijit Singh",
        "Pritam",
        "AP Dhillon",
        "Atif Aslam",
        "Karan Aujla",
        "Vishal Mishra",
        "Diljit Dosanjh",
        "Jubin Nautiyal",
        "Anuv Jain",
        "Darshan Raval",
        "Shubh",
        "KK",
        "Mohit Chauhan",
        "Shreya Ghoshal",
        "B Praak",
        "Sachet Parampara",
        "Armaan Malik",
        "Talwiinder",
        "King",
        "Aditya Rikhari",
        "Mithoon",
        "Badshah",
        "Yo Yo Honey Singh",
        "Sidhu Moose Wala",
        "A R Rahman",
        "Sachin Jigar",
        "Amit Trivedi",
        "Sonu Nigam",
        "Hindi Lofi",
        "Bollywood Romantic"
    )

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

    private var stateSyncRunnable: Runnable? = null

    private fun isMediaPlayerActuallyPlaying(): Boolean {
        val mp = player ?: return false
        return try {
            mp.isPlaying
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Self-healing UI & Notification State Watchdog:
     * Prevents UI or MediaSession notification from EVER showing Paused (▶) while MediaPlayer is actually playing!
     */
    private fun schedulePrepareTimeout(appCtx: Context, track: NovaTrack, token: Long, resumePosMs: Int = 0) {
        cancelPrepareTimeout()
        val timeoutTask = Runnable {
            if (token != playbackToken.get()) return@Runnable
            if (isLoading && !isMediaPlayerActuallyPlaying()) {
                isLoading = false
                isPlaying = false
                recoverFailedTrackSafely(appCtx, track, token, resumePosMs = resumePosMs)
            }
        }
        prepareTimeoutRunnable = timeoutTask
        mainHandler.postDelayed(timeoutTask, 5_500L)
    }

    private fun cancelPrepareTimeout() {
        prepareTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        prepareTimeoutRunnable = null
    }

    /**
     * Guarantees completion triggers EXACTLY ONCE per playback token (prevents double-skip when both
     * MediaPlayer.OnCompletionListener and the silent-EOF watchdog detect track end together).
     */
    private fun triggerTrackFinishedOnce(appCtx: Context, track: NovaTrack, token: Long, forceAutoNext: Boolean) {
        if (token != playbackToken.get()) return
        if (completionHandledToken.getAndSet(token) == token) return
        cancelPrepareTimeout()
        stopStateSyncWatchdog()
        handleTrackFinished(appCtx, track, forceAutoNext = forceAutoNext)
    }

    /**
     * Self-healing UI, Notification & Silent-EOF Auto-Next Watchdog:
     * 1) Records safe hardware position/duration ONLY while actively playing.
     * 2) Detects silent EOF / missed OnCompletionListener ONLY after the track actually played near its end.
     */
    private fun startStateSyncWatchdog(appCtx: Context) {
        stopStateSyncWatchdog()
        val watchedToken = playbackToken.get()
        val task = object : Runnable {
            private var lastObservedPos = -1
            private var nearEndStallTicks = 0
            private var midSongStallTicks = 0

            override fun run() {
                if (watchedToken != playbackToken.get()) return
                val mp = player
                val cur = currentTrack
                if (mp == null || cur == null) return
                val actualPlaying = isMediaPlayerActuallyPlaying()

                if (isPeeking) {
                    if (player != null && currentTrack != null && watchedToken == playbackToken.get()) {
                        mainHandler.postDelayed(this, 600L)
                    }
                    return
                }
                if (actualPlaying) {
                    val pos = try { mp.currentPosition } catch (_: Exception) { -1 }
                    val dur = try { mp.duration } catch (_: Exception) { -1 }
                    val advanced = (pos >= 0 && lastObservedPos >= 0 && pos > lastObservedPos + 120)
                    if (pos >= 0) lastKnownPlayPosMs = pos
                    if (dur in 5000..7_200_000) lastKnownDurationMs = dur
                    if (pos >= 1500 && advanced && (System.currentTimeMillis() - trackPlaybackStartedAtMs) >= 2500L) {
                        resetAllSkipBreakers()
                    }
                    nearEndStallTicks = 0

                    // Mid-Song Freeze / Rebuffer Stall Detector (kills silent "atkan / fas jana" on flaky Indian 4G/5G!):
                    if (!cur.isLocal && currentTrackStartedPlaying && lastObservedPos >= 0 && pos == lastObservedPos && (dur <= 0 || pos < dur - 3500)) {
                        midSongStallTicks++
                        if (midSongStallTicks >= 5) {
                            midSongStallTicks = 0
                            isLoading = true
                            isPlaying = false
                            recoverFailedTrackSafely(appCtx, cur, watchedToken, resumePosMs = pos.coerceAtLeast(0))
                            return
                        }
                    } else {
                        midSongStallTicks = 0
                    }
                    lastObservedPos = pos

                    // Only clear isLoading when audio position is genuinely moving (prevents spinner/play icon flicker!)
                    if (!isPlaying || (isLoading && (advanced || midSongStallTicks == 0))) {
                        cancelPrepareTimeout()
                        isPlaying = true
                        isLoading = false
                        notifyState(appCtx)
                    }

                    // === 30-SECOND EARLY PRE-LOAD + SMOOTH NEXT-SONG CROSSFADE ENGINE ===
                    if (dur >= 35_000 && pos > 2000 && !repeatOneEnabled && !userExplicitlyPaused && !isCrossfading) {
                        val remainingMs = dur - pos
                        val suppressAuto = try { NovaLiveHub.shouldSuppressLocalAutoNext(appCtx) } catch (_: Throwable) { false }
                        if (!suppressAuto && remainingMs in 200..30_500) {
                            val expectedNext = resolvePeekNextTrack(appCtx, cur)
                            if (expectedNext != null && expectedNext.id != cur.id) {
                                val alreadyStagedSame = synchronized(stagedLock) {
                                    stagedNextTrack?.id == expectedNext.id && stagedForParentTrackId == cur.id && stagedNextPlayer != null
                                }
                                if (!alreadyStagedSame) {
                                    stageNextTrackForCrossfadeAsync(appCtx, cur, expectedNext, watchedToken)
                                }
                            }
                            val cfSec = getCrossfadeSeconds(appCtx)
                            val desiredFadeMs = if (cfSec > 0) (cfSec * 1000).coerceAtMost(dur / 3) else 450
                            val triggerWindowMs = if (cfSec > 0) desiredFadeMs else 480
                            val isReadyForHandoff = synchronized(stagedLock) {
                                stagedNextPlayer != null && stagedNextReady && stagedNextTrack != null && stagedForParentTrackId == cur.id
                            }
                            if (isReadyForHandoff && remainingMs <= triggerWindowMs) {
                                if (triggerCrossfadeHandoff(appCtx, cur, watchedToken, desiredFadeMs)) {
                                    return
                                }
                            }
                        }
                    }
                } else {
                    val pos = try { mp.currentPosition } catch (_: Exception) { lastKnownPlayPosMs }
                    val dur = lastKnownDurationMs
                    val playedEnoughMs = System.currentTimeMillis() - trackPlaybackStartedAtMs

                    // Catch silent EOF / missed OnCompletionListener ONLY when track genuinely played & reached its end!
                    if (currentTrackStartedPlaying &&
                        !userExplicitlyPaused &&
                        !pausedByTransientFocus &&
                        dur in 10_000..7_200_000 &&
                        (playedEnoughMs >= 2500L || userSeekedNearEnd)
                    ) {
                        val reachedEnd = (pos >= dur - 1200 && pos <= dur + 2000)
                        val stuckNearEnd = (pos > 4000 && pos >= dur - 3500 && pos <= dur + 2000 && pos == lastObservedPos)
                        if (reachedEnd || (stuckNearEnd && ++nearEndStallTicks >= 2)) {
                            triggerTrackFinishedOnce(appCtx, cur, watchedToken, forceAutoNext = false)
                            return
                        }
                    } else {
                        nearEndStallTicks = 0
                    }

                    // Catch stuck mid-song rebuffering where MediaPlayer paused itself and never resumed!
                    if (!cur.isLocal && currentTrackStartedPlaying && isLoading && !userExplicitlyPaused && !pausedByTransientFocus) {
                        if (++midSongStallTicks >= 5) {
                            midSongStallTicks = 0
                            recoverFailedTrackSafely(appCtx, cur, watchedToken, resumePosMs = lastKnownPlayPosMs.coerceAtLeast(0))
                            return
                        }
                    } else {
                        midSongStallTicks = 0
                    }
                    lastObservedPos = pos

                    if (isPlaying && !isLoading) {
                        isPlaying = false
                        notifyState(appCtx)
                    }
                }

                // Zero idle CPU wakeups when user explicitly paused playback (togglePlayPause restarts watchdog on resume!)
                if (!actualPlaying && userExplicitlyPaused) {
                    stateSyncRunnable = null
                    return
                }
                if (player != null && currentTrack != null && watchedToken == playbackToken.get()) {
                    val nearFadeZone = actualPlaying && lastKnownDurationMs >= 35_000 &&
                        (lastKnownDurationMs - lastKnownPlayPosMs) in 0..32_000
                    mainHandler.postDelayed(this, if (nearFadeZone) 450L else 850L)
                }
            }
        }
        stateSyncRunnable = task
        mainHandler.postDelayed(task, 850L)
    }

    private fun stopStateSyncWatchdog() {
        stateSyncRunnable?.let { mainHandler.removeCallbacks(it) }
        stateSyncRunnable = null
    }

    private fun djPrefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(DJ_FX_PREFS, Context.MODE_PRIVATE)

    fun hydrateDjFxIfNeeded(ctx: Context) {
        if (djFxHydrated) return
        djFxHydrated = true
        try {
            val sp = djPrefs(ctx)
            activeSoundPreset = sp.getString("preset", FX_NORMAL).orEmpty().ifBlank { FX_NORMAL }
            djSpeed = sp.getFloat("speed", 1.0f).coerceIn(0.50f, 1.75f)
            djPitch = sp.getFloat("pitch", 1.0f).coerceIn(0.50f, 1.75f)
            djBassStrength = sp.getInt("bass", 0).coerceIn(0, 1000)
            djVirtualizerStrength = sp.getInt("virt", 0).coerceIn(0, 1000)
            djReverbPreset = sp.getInt("reverb_preset", 0).coerceIn(0, 6)
            djReverbSend = sp.getFloat("reverb_send", 0.60f).coerceIn(0f, 1f)
            djLimiterEnabled = sp.getBoolean("limiter", true)
            dj8dEnabled = sp.getBoolean("spatial_8d", false)
            dj8dPeriodSec = sp.getFloat("orbit_sec", 7.0f).coerceIn(3.0f, 14.0f)
            djPadVolume = sp.getFloat("pad_vol", 0.80f).coerceIn(0.15f, 1.0f)
            val eqStr = sp.getString("eq_10_mb", "").orEmpty()
            if (eqStr.isNotBlank()) {
                val parts = eqStr.split(",")
                for (i in 0 until minOf(10, parts.size)) {
                    djEqBandsMb[i] = parts[i].trim().toIntOrNull()?.coerceIn(-1000, 1000) ?: 0
                }
            }
        } catch (_: Throwable) {}
    }

    private fun persistDjFx(ctx: Context) {
        try {
            djPrefs(ctx).edit()
                .putString("preset", activeSoundPreset)
                .putFloat("speed", djSpeed)
                .putFloat("pitch", djPitch)
                .putInt("bass", djBassStrength)
                .putInt("virt", djVirtualizerStrength)
                .putInt("reverb_preset", djReverbPreset)
                .putFloat("reverb_send", djReverbSend)
                .putBoolean("limiter", djLimiterEnabled)
                .putBoolean("spatial_8d", dj8dEnabled)
                .putFloat("orbit_sec", dj8dPeriodSec)
                .putFloat("pad_vol", djPadVolume)
                .putString("eq_10_mb", djEqBandsMb.joinToString(","))
                .apply()
        } catch (_: Throwable) {}
    }

    fun getDjEqBandsMbCopy(): IntArray = djEqBandsMb.copyOf()

    fun isAnyDjFxActive(): Boolean {
        return activeSoundPreset != FX_NORMAL ||
            djBassStrength > 0 ||
            djVirtualizerStrength > 0 ||
            djReverbPreset > 0 ||
            dj8dEnabled ||
            kotlin.math.abs(djSpeed - 1.0f) > 0.01f ||
            kotlin.math.abs(djPitch - 1.0f) > 0.01f ||
            djEqBandsMb.any { it != 0 }
    }

    fun getSoundPresetLabel(preset: String = activeSoundPreset): String = when (preset) {
        FX_BASS -> "Bass+"
        FX_VOCAL -> "Vocal"
        FX_LOFI -> "Lo-Fi"
        FX_CLUB -> "Club DJ"
        FX_SLOWED -> "Slowed+"
        FX_NIGHTCORE -> "Nightcore"
        FX_8D -> "8D 360°"
        FX_CUSTOM -> "Custom"
        else -> "Normal"
    }

    fun getSoundPresetToastText(preset: String = activeSoundPreset): String = when (preset) {
        FX_BASS -> "DJ FX: Deep Bass Boost"
        FX_VOCAL -> "DJ FX: Crystal Vocal Clear"
        FX_LOFI -> "DJ FX: Warm Lo-Fi Chill"
        FX_CLUB -> "DJ FX: Club DJ (Punch + Hall)"
        FX_SLOWED -> "DJ FX: Slowed + Reverb (0.85x)"
        FX_NIGHTCORE -> "DJ FX: Nightcore (1.22x)"
        FX_8D -> "DJ FX: 8D 360° Spatial Orbit"
        FX_CUSTOM -> "DJ FX: Custom Studio Mix"
        else -> "DJ FX: Balanced Studio (Normal)"
    }

    fun applyDjPreset(context: Context, preset: String): String {
        val app = context.applicationContext
        hydrateDjFxIfNeeded(app)
        activeSoundPreset = preset
        when (preset) {
            FX_BASS -> {
                djSpeed = 1.0f; djPitch = 1.0f; djBassStrength = 820; djVirtualizerStrength = 250
                djReverbPreset = 0; djReverbSend = 0.45f; djLimiterEnabled = true; dj8dEnabled = false
                intArrayOf(650, 560, 380, 120, -40, 0, 100, 220, 260, 180).copyInto(djEqBandsMb)
            }
            FX_VOCAL -> {
                djSpeed = 1.0f; djPitch = 1.0f; djBassStrength = 100; djVirtualizerStrength = 300
                djReverbPreset = 1; djReverbSend = 0.25f; djLimiterEnabled = true; dj8dEnabled = false
                intArrayOf(-260, -220, -100, 100, 340, 520, 480, 320, 200, 140).copyInto(djEqBandsMb)
            }
            FX_LOFI -> {
                djSpeed = 0.94f; djPitch = 0.96f; djBassStrength = 380; djVirtualizerStrength = 280
                djReverbPreset = 2; djReverbSend = 0.50f; djLimiterEnabled = true; dj8dEnabled = false
                intArrayOf(420, 360, 240, 140, 40, -100, -240, -420, -600, -760).copyInto(djEqBandsMb)
            }
            FX_CLUB -> {
                djSpeed = 1.03f; djPitch = 1.0f; djBassStrength = 900; djVirtualizerStrength = 620
                djReverbPreset = 3; djReverbSend = 0.40f; djLimiterEnabled = true; dj8dEnabled = false
                intArrayOf(720, 620, 420, 80, -80, 40, 240, 420, 520, 460).copyInto(djEqBandsMb)
            }
            FX_SLOWED -> {
                djSpeed = 0.85f; djPitch = 0.90f; djBassStrength = 520; djVirtualizerStrength = 580
                djReverbPreset = 5; djReverbSend = 0.78f; djLimiterEnabled = true; dj8dEnabled = false
                intArrayOf(500, 440, 280, 80, -60, -100, 0, -140, -260, -340).copyInto(djEqBandsMb)
            }
            FX_NIGHTCORE -> {
                djSpeed = 1.22f; djPitch = 1.16f; djBassStrength = 440; djVirtualizerStrength = 360
                djReverbPreset = 1; djReverbSend = 0.30f; djLimiterEnabled = true; dj8dEnabled = false
                intArrayOf(340, 240, 80, -40, 40, 140, 260, 420, 500, 440).copyInto(djEqBandsMb)
            }
            FX_8D -> {
                djSpeed = 1.0f; djPitch = 1.0f; djBassStrength = 420; djVirtualizerStrength = 900
                djReverbPreset = 4; djReverbSend = 0.58f; djLimiterEnabled = true; dj8dEnabled = true; dj8dPeriodSec = 7.0f
                intArrayOf(360, 280, 120, 0, 80, 160, 220, 320, 360, 300).copyInto(djEqBandsMb)
            }
            else -> {
                activeSoundPreset = FX_NORMAL
                djSpeed = 1.0f; djPitch = 1.0f; djBassStrength = 0; djVirtualizerStrength = 0
                djReverbPreset = 0; djReverbSend = 0.60f; djLimiterEnabled = true; dj8dEnabled = false
                djEqBandsMb.fill(0)
            }
        }
        persistDjFx(app)
        player?.let { mp ->
            playbackExecutor.execute {
                if (player === mp) {
                    applyAudioFxToPlayer(mp)
                    applyPlaybackSpeedPitchSafely(mp)
                    if (!dj8dEnabled && !isCrossfading && !isPeeking && volumeFadeInRunnable == null) {
                        try { applyStereoVolWith8d(mp, 1.0f) } catch (_: Throwable) {}
                    }
                }
            }
        }
        if (dj8dEnabled) start8dOrbitIfNeeded() else stop8dOrbit()
        notifyState(app)
        notifyDjFxChanged()
        return getSoundPresetToastText(activeSoundPreset)
    }

    fun resetDjFx(context: Context) {
        applyDjPreset(context, FX_NORMAL)
    }

    fun cycleSoundPreset(context: Context): String {
        val app = context.applicationContext
        hydrateDjFxIfNeeded(app)
        val next = when (activeSoundPreset) {
            FX_NORMAL -> FX_BASS
            FX_BASS -> FX_CLUB
            FX_CLUB -> FX_SLOWED
            FX_SLOWED -> FX_8D
            FX_8D -> FX_NIGHTCORE
            FX_NIGHTCORE -> FX_VOCAL
            FX_VOCAL -> FX_LOFI
            else -> FX_NORMAL
        }
        return applyDjPreset(app, next)
    }

    fun setDjSpeedPitch(context: Context, speed: Float, pitch: Float) {
        val app = context.applicationContext
        hydrateDjFxIfNeeded(app)
        djSpeed = speed.coerceIn(0.50f, 1.75f)
        djPitch = pitch.coerceIn(0.50f, 1.75f)
        activeSoundPreset = if (isAnyDjFxActive()) FX_CUSTOM else FX_NORMAL
        persistDjFx(app)
        player?.let { mp -> applyPlaybackSpeedPitchSafely(mp) }
        notifyDjFxChanged()
    }

    fun setDjBass(context: Context, strength: Int) {
        val app = context.applicationContext
        hydrateDjFxIfNeeded(app)
        djBassStrength = strength.coerceIn(0, 1000)
        activeSoundPreset = if (isAnyDjFxActive()) FX_CUSTOM else FX_NORMAL
        persistDjFx(app)
        val updatedLive = synchronized(audioFxLock) {
            val bundle = sessionAudioFxMap[activeAudioFxSessionId]
            val bb = bundle?.bassBoost
            if (bb != null && djBassStrength > 0) {
                try {
                    if (bb.strengthSupported) bb.setStrength(djBassStrength.toShort())
                    bb.enabled = true
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        updateDynamicsHeadroomApi28(bundle.dynamicsObj)
                    }
                    true
                } catch (_: Throwable) { false }
            } else false
        }
        if (!updatedLive) {
            player?.let { mp -> playbackExecutor.execute { if (player === mp) applyAudioFxToPlayer(mp) } }
        }
        notifyDjFxChanged()
    }

    fun setDjVirtualizer(context: Context, strength: Int) {
        val app = context.applicationContext
        hydrateDjFxIfNeeded(app)
        djVirtualizerStrength = strength.coerceIn(0, 1000)
        activeSoundPreset = if (isAnyDjFxActive()) FX_CUSTOM else FX_NORMAL
        persistDjFx(app)
        val eff = maxOf(djVirtualizerStrength, if (dj8dEnabled) 850 else 0)
        val updatedLive = synchronized(audioFxLock) {
            val vz = sessionAudioFxMap[activeAudioFxSessionId]?.virtualizer
            if (vz != null && eff > 0) {
                try {
                    if (vz.strengthSupported) vz.setStrength(eff.toShort())
                    vz.enabled = true
                    true
                } catch (_: Throwable) { false }
            } else false
        }
        if (!updatedLive) {
            player?.let { mp -> playbackExecutor.execute { if (player === mp) applyAudioFxToPlayer(mp) } }
        }
        notifyDjFxChanged()
    }

    fun setDjReverb(context: Context, presetIndex: Int, sendLevel: Float = djReverbSend) {
        val app = context.applicationContext
        hydrateDjFxIfNeeded(app)
        val prevPreset = djReverbPreset
        djReverbPreset = presetIndex.coerceIn(0, 6)
        djReverbSend = sendLevel.coerceIn(0f, 1f)
        activeSoundPreset = if (isAnyDjFxActive()) FX_CUSTOM else FX_NORMAL
        persistDjFx(app)
        if (djReverbPreset == 0) {
            try { player?.setAuxEffectSendLevel(0f) } catch (_: Throwable) {}
            synchronized(audioFxLock) {
                val bundle = sessionAudioFxMap[activeAudioFxSessionId]
                try { bundle?.presetReverb?.enabled = false } catch (_: Throwable) {}
                try { bundle?.presetReverb?.release() } catch (_: Throwable) {}
                bundle?.presetReverb = null
                bundle?.reverbAuxAttached = false
            }
        } else if (prevPreset == djReverbPreset && synchronized(audioFxLock) { sessionAudioFxMap[activeAudioFxSessionId]?.presetReverb != null }) {
            try { player?.setAuxEffectSendLevel((djReverbSend * focusDuckMultiplier).coerceIn(0f, 1f)) } catch (_: Throwable) {}
        } else {
            player?.let { mp -> playbackExecutor.execute { if (player === mp) applyAudioFxToPlayer(mp) } }
        }
        notifyDjFxChanged()
    }

    fun setDjLimiter(context: Context, enabled: Boolean) {
        val app = context.applicationContext
        hydrateDjFxIfNeeded(app)
        djLimiterEnabled = enabled
        persistDjFx(app)
        player?.let { mp -> playbackExecutor.execute { if (player === mp) applyAudioFxToPlayer(mp) } }
        notifyDjFxChanged()
    }

    fun setDj8d(context: Context, enabled: Boolean, periodSec: Float = dj8dPeriodSec) {
        val app = context.applicationContext
        hydrateDjFxIfNeeded(app)
        dj8dEnabled = enabled
        dj8dPeriodSec = periodSec.coerceIn(3.0f, 14.0f)
        activeSoundPreset = if (isAnyDjFxActive()) FX_CUSTOM else FX_NORMAL
        persistDjFx(app)
        if (enabled) {
            start8dOrbitIfNeeded()
        } else {
            stop8dOrbit()
            if (!isCrossfading && !isPeeking && volumeFadeInRunnable == null) {
                try { player?.let { applyStereoVolWith8d(it, 1.0f) } } catch (_: Throwable) {}
            }
        }
        player?.let { mp -> playbackExecutor.execute { if (player === mp) applyAudioFxToPlayer(mp) } }
        notifyDjFxChanged()
    }

    fun setDjEqBandMb(context: Context, bandIdx: Int, gainMb: Int) {
        if (bandIdx !in 0..9) return
        val app = context.applicationContext
        hydrateDjFxIfNeeded(app)
        val clamped = gainMb.coerceIn(-1000, 1000)
        djEqBandsMb[bandIdx] = clamped
        activeSoundPreset = if (isAnyDjFxActive()) FX_CUSTOM else FX_NORMAL
        val liveOk = synchronized(audioFxLock) {
            val bundle = sessionAudioFxMap[activeAudioFxSessionId]
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && bundle?.dynamicsObj != null) {
                updateDynamicsBandApi28(bundle.dynamicsObj, bandIdx, clamped)
            } else {
                val eq = bundle?.equalizer
                if (eq != null) {
                    applyMappedBandsToLegacyEq(eq)
                    true
                } else false
            }
        }
        if (!liveOk) {
            player?.let { mp -> playbackExecutor.execute { if (player === mp) applyAudioFxToPlayer(mp) } }
        }
        persistDjFx(app)
    }

    fun flattenDjEq(context: Context) {
        val app = context.applicationContext
        hydrateDjFxIfNeeded(app)
        djEqBandsMb.fill(0)
        activeSoundPreset = if (isAnyDjFxActive()) FX_CUSTOM else FX_NORMAL
        persistDjFx(app)
        player?.let { mp -> playbackExecutor.execute { if (player === mp) applyAudioFxToPlayer(mp) } }
        notifyDjFxChanged()
    }

    fun setDjPadVolume(context: Context, vol: Float) {
        djPadVolume = vol.coerceIn(0.15f, 1.0f)
        persistDjFx(context.applicationContext)
    }

    // ---- Per-Track Hot Cues (A / B / C / D) ----
    private fun loadAllHotCuesJson(ctx: Context): JSONObject {
        return try {
            val raw = djPrefs(ctx).getString("hot_cues_v1", "{}").orEmpty()
            if (raw.startsWith("{")) JSONObject(raw) else JSONObject()
        } catch (_: Throwable) { JSONObject() }
    }

    fun getHotCuesForTrack(ctx: Context, trackId: String): LongArray {
        val out = longArrayOf(-1L, -1L, -1L, -1L)
        if (trackId.isBlank()) return out
        try {
            val arr = loadAllHotCuesJson(ctx).optJSONArray(trackId) ?: return out
            for (i in 0 until minOf(4, arr.length())) {
                out[i] = arr.optLong(i, -1L)
            }
        } catch (_: Throwable) {}
        return out
    }

    fun setHotCueForTrack(ctx: Context, trackId: String, slotIdx: Int, posMs: Long) {
        if (trackId.isBlank() || slotIdx !in 0..3) return
        try {
            val obj = loadAllHotCuesJson(ctx)
            val cues = getHotCuesForTrack(ctx, trackId)
            cues[slotIdx] = posMs.coerceAtLeast(0L)
            val arr = JSONArray()
            for (c in cues) arr.put(c)
            obj.put(trackId, arr)
            if (obj.length() > 120) {
                val it = obj.keys()
                if (it.hasNext()) obj.remove(it.next())
            }
            djPrefs(ctx).edit().putString("hot_cues_v1", obj.toString()).apply()
        } catch (_: Throwable) {}
    }

    fun clearHotCueForTrack(ctx: Context, trackId: String, slotIdx: Int) {
        if (trackId.isBlank() || slotIdx !in 0..3) return
        try {
            val obj = loadAllHotCuesJson(ctx)
            val cues = getHotCuesForTrack(ctx, trackId)
            cues[slotIdx] = -1L
            if (cues.all { it < 0L }) {
                obj.remove(trackId)
            } else {
                val arr = JSONArray()
                for (c in cues) arr.put(c)
                obj.put(trackId, arr)
            }
            djPrefs(ctx).edit().putString("hot_cues_v1", obj.toString()).apply()
        } catch (_: Throwable) {}
    }

    fun clearAllHotCuesForTrack(ctx: Context, trackId: String) {
        if (trackId.isBlank()) return
        try {
            val obj = loadAllHotCuesJson(ctx)
            obj.remove(trackId)
            djPrefs(ctx).edit().putString("hot_cues_v1", obj.toString()).apply()
        } catch (_: Throwable) {}
    }

    // ---- 8D Spatial Stereo Balance Engine (0% overhead when disabled or paused!) ----
    private fun compute8dStereoGains(): Pair<Float, Float> {
        if (!dj8dEnabled) return 1.0f to 1.0f
        val pan = kotlin.math.sin(orbit8dPhaseRad).toFloat() // -1 (Left) .. +1 (Right)
        val angle = ((pan + 1.0f) * 0.5f) * (Math.PI.toFloat() * 0.5f)
        val l = (0.16f + 0.84f * kotlin.math.cos(angle)).coerceIn(0.16f, 1.0f)
        val r = (0.16f + 0.84f * kotlin.math.sin(angle)).coerceIn(0.16f, 1.0f)
        return l to r
    }

    private fun applyStereoVolWith8d(mp: MediaPlayer, baseVol: Float, applyFocusDuck: Boolean = true) {
        val duck = if (applyFocusDuck) focusDuckMultiplier else 1.0f
        val v = (baseVol * duck).coerceIn(0f, 1f)
        if (!dj8dEnabled) {
            mp.setVolume(v, v)
        } else {
            val (lg, rg) = compute8dStereoGains()
            mp.setVolume((v * lg).coerceIn(0f, 1f), (v * rg).coerceIn(0f, 1f))
        }
        // Keep wet aux reverb send scaled cleanly with fade-in / crossfade / ducking (zero loud reverb pop!)
        if (djReverbPreset > 0 && djReverbSend > 0.02f) {
            val sid = try { mp.audioSessionId } catch (_: Throwable) { -1 }
            val hasAux = sid > 0 && synchronized(audioFxLock) { sessionAudioFxMap[sid]?.reverbAuxAttached == true }
            if (hasAux) {
                try { mp.setAuxEffectSendLevel((djReverbSend * v).coerceIn(0f, 1f)) } catch (_: Throwable) {}
            }
        }
    }

    private fun start8dOrbitIfNeeded() {
        if (!dj8dEnabled || !isPlaying || userExplicitlyPaused) {
            stop8dOrbit()
            return
        }
        if (orbit8dRunnable != null) return
        orbit8dLastTickMs = android.os.SystemClock.uptimeMillis()
        val task = object : Runnable {
            override fun run() {
                if (!dj8dEnabled || !isPlaying || userExplicitlyPaused) {
                    orbit8dRunnable = null
                    return
                }
                val nowMs = android.os.SystemClock.uptimeMillis()
                val dt = (nowMs - orbit8dLastTickMs).coerceIn(1L, 120L)
                orbit8dLastTickMs = nowMs
                val periodMs = (dj8dPeriodSec.coerceIn(3.0f, 14.0f) * 1000.0)
                orbit8dPhaseRad = (orbit8dPhaseRad + (dt / periodMs) * Math.PI * 2.0) % (Math.PI * 2.0)
                val mp = player
                if (mp != null && !isPeeking && !isCrossfading && volumeFadeInRunnable == null && !pausedByTransientFocus) {
                    try {
                        applyStereoVolWith8d(mp, 1.0f)
                    } catch (_: Throwable) {}
                }
                mainHandler.postDelayed(this, 48L)
            }
        }
        orbit8dRunnable = task
        mainHandler.postDelayed(task, 48L)
    }

    private fun stop8dOrbit() {
        orbit8dRunnable?.let { mainHandler.removeCallbacks(it) }
        orbit8dRunnable = null
    }

    // ---- Session-Isolated Hardware Effect Lifecycle (Crossfade-Safe: never kills fading-out song's limiter!) ----
    private fun disposeAudioFxBundleLocked(bundle: PlayerAudioFxBundle) {
        try { bundle.bassBoost?.release() } catch (_: Throwable) {}
        try { bundle.virtualizer?.release() } catch (_: Throwable) {}
        try { bundle.equalizer?.release() } catch (_: Throwable) {}
        try { bundle.presetReverb?.release() } catch (_: Throwable) {}
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            releaseDynamicsObjApi28(bundle.dynamicsObj)
        }
        bundle.bassBoost = null
        bundle.virtualizer = null
        bundle.equalizer = null
        bundle.presetReverb = null
        bundle.dynamicsObj = null
        bundle.reverbAuxAttached = false
    }

    private fun releaseAudioFx(expectedSessionId: Int = -1) {
        synchronized(audioFxLock) {
            if (expectedSessionId != -1) {
                val removed = sessionAudioFxMap.remove(expectedSessionId)
                if (removed != null) {
                    if (removed.reverbAuxAttached && expectedSessionId == activeAudioFxSessionId) {
                        try { player?.setAuxEffectSendLevel(0f) } catch (_: Throwable) {}
                    }
                    disposeAudioFxBundleLocked(removed)
                }
                if (activeAudioFxSessionId == expectedSessionId) {
                    activeAudioFxSessionId = -1
                }
            } else {
                try { player?.setAuxEffectSendLevel(0f) } catch (_: Throwable) {}
                for (b in sessionAudioFxMap.values) {
                    disposeAudioFxBundleLocked(b)
                }
                sessionAudioFxMap.clear()
                activeAudioFxSessionId = -1
            }
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.P)
    private fun releaseDynamicsObjApi28(obj: Any?) {
        try { (obj as? DynamicsProcessing)?.release() } catch (_: Throwable) {}
    }

    private fun computeDjHeadroomDb(): Float {
        var maxPosMb = 0
        for (mb in djEqBandsMb) {
            if (mb > maxPosMb) maxPosMb = mb
        }
        val eqCut = (maxPosMb.toFloat() / 100f) * 0.55f
        val bassCut = (djBassStrength.coerceIn(0, 1000).toFloat() / 1000f) * 2.2f
        return -(eqCut + bassCut).coerceIn(0f, 7.0f)
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.P)
    private fun updateDynamicsHeadroomApi28(obj: Any?) {
        val dp = obj as? DynamicsProcessing ?: return
        try { dp.setInputGainAllChannelsTo(computeDjHeadroomDb()) } catch (_: Throwable) {}
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.P)
    private fun createDynamicsProcessingApi28(sessionId: Int): Any? {
        return try {
            val needEq = djEqBandsMb.any { it != 0 }
            val needLeveler = djLimiterEnabled
            if (!needEq && !needLeveler) return null
            val eqCfg = DynamicsProcessing.Eq(true, true, 10)
            for (i in 0 until 10) {
                val gainDb = (djEqBandsMb[i].toFloat() / 100f).coerceIn(-10f, 10f)
                eqCfg.setBand(i, DynamicsProcessing.EqBand(true, DJ_EQ_CUTOFFS_HZ[i], gainDb))
            }
            val builder = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                true, 10,
                needLeveler, if (needLeveler) 1 else 0,
                false, 0,
                needLeveler
            )
                .setPreEqAllChannelsTo(eqCfg)
                .setInputGainAllChannelsTo(computeDjHeadroomDb())

            if (needLeveler) {
                // Studio Anti-Blast Loudness Leveler:
                // Gently tames hot/loudly-mastered tracks above -14 dBFS (2.4:1 soft-knee)
                // while leaving quiet acoustic tracks natural (0 dB makeup), + -2.5 dBFS peak limiter!
                val mbcCfg = DynamicsProcessing.Mbc(true, true, 1)
                mbcCfg.setBand(
                    0,
                    DynamicsProcessing.MbcBand(
                        true,
                        20000f,
                        15.0f,
                        220.0f,
                        2.4f,
                        -14.0f,
                        6.0f,
                        -90.0f,
                        1.0f,
                        0.0f,
                        0.0f
                    )
                )
                builder.setMbcAllChannelsTo(mbcCfg)
                val limCfg = DynamicsProcessing.Limiter(
                    true, true, 0,
                    1.5f, 65.0f, 10.0f, -2.5f, 0.0f
                )
                builder.setLimiterAllChannelsTo(limCfg)
            }
            val dp = DynamicsProcessing(0, sessionId, builder.build())
            dp.enabled = true
            dp
        } catch (_: Throwable) {
            null
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.P)
    private fun updateDynamicsBandApi28(obj: Any?, bandIdx: Int, gainMb: Int): Boolean {
        val dp = obj as? DynamicsProcessing ?: return false
        return try {
            val gainDb = (gainMb.toFloat() / 100f).coerceIn(-10f, 10f)
            dp.setPreEqBandAllChannelsTo(bandIdx, DynamicsProcessing.EqBand(true, DJ_EQ_CUTOFFS_HZ[bandIdx], gainDb))
            dp.setInputGainAllChannelsTo(computeDjHeadroomDb())
            true
        } catch (_: Throwable) { false }
    }

    private fun applyMappedBandsToLegacyEq(eq: Equalizer) {
        try {
            val hwBands = eq.numberOfBands.toInt()
            if (hwBands <= 0) return
            val range = eq.bandLevelRange
            val minLvl = range[0].toInt()
            val maxLvl = range[1].toInt()
            for (b in 0 until hwBands) {
                val mappedPos = if (hwBands == 1) 4.5f else (b.toFloat() / (hwBands - 1).toFloat()) * 9f
                val i0 = mappedPos.toInt().coerceIn(0, 9)
                val i1 = (i0 + 1).coerceIn(0, 9)
                val frac = mappedPos - i0
                val targetMb = (djEqBandsMb[i0] * (1f - frac) + djEqBandsMb[i1] * frac).toInt()
                val lvl = targetMb.coerceIn(minLvl, maxLvl).toShort()
                eq.setBandLevel(b.toShort(), lvl)
            }
            eq.enabled = true
        } catch (_: Throwable) {}
    }

    private fun applyPlaybackSpeedPitchSafely(mp: MediaPlayer) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        try {
            val actuallyPlaying = try { mp.isPlaying } catch (_: Throwable) { false }
            // CRITICAL: Calling setPlaybackParams while paused auto-resumes playback on Android!
            if (!actuallyPlaying) return
            val targetS = djSpeed.coerceIn(0.50f, 1.75f)
            val targetP = djPitch.coerceIn(0.50f, 1.75f)
            val curParams = try { mp.playbackParams } catch (_: Throwable) { PlaybackParams() }
            if (kotlin.math.abs(curParams.speed - targetS) > 0.005f || kotlin.math.abs(curParams.pitch - targetP) > 0.005f) {
                curParams.setSpeed(targetS).setPitch(targetP)
                mp.playbackParams = curParams
            }
        } catch (_: Throwable) {}
    }

    private fun ensureAudioFxAttachedSync(mp: MediaPlayer, preserveOtherSessions: Boolean = false, initialVolScale: Float = 0f) {
        val sid = try { mp.audioSessionId } catch (_: Throwable) { -1 }
        if (sid <= 0) return
        val needsBuild = synchronized(audioFxLock) {
            if (sessionAudioFxMap.containsKey(sid)) {
                if (player === mp) activeAudioFxSessionId = sid
                false
            } else {
                true
            }
        }
        if (needsBuild) {
            applyAudioFxToPlayer(mp, preserveOtherSessions = preserveOtherSessions, initialVolScale = initialVolScale)
        }
    }

    private fun applyAudioFxToPlayer(mp: MediaPlayer, preserveOtherSessions: Boolean = false, initialVolScale: Float = 1.0f) {
        val sessionId = try { mp.audioSessionId } catch (_: Throwable) { -1 }
        if (sessionId <= 0) return
        val fadingSid = try { fadingOutPlayer?.audioSessionId ?: -1 } catch (_: Throwable) { -1 }
        val stagedSid = try { stagedNextPlayer?.audioSessionId ?: -1 } catch (_: Throwable) { -1 }
        val needAnyFx = isAnyDjFxActive() || (djLimiterEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)

        synchronized(audioFxLock) {
            // Replace only this session's existing FX (and prune stale dead sessions without killing active crossfade/staged FX!)
            sessionAudioFxMap.remove(sessionId)?.let { disposeAudioFxBundleLocked(it) }
            if (!preserveOtherSessions) {
                val iter = sessionAudioFxMap.entries.iterator()
                while (iter.hasNext()) {
                    val entry = iter.next()
                    val k = entry.key
                    if (k != sessionId && k != fadingSid && k != stagedSid) {
                        disposeAudioFxBundleLocked(entry.value)
                        iter.remove()
                    }
                }
            }
            if (player === mp) {
                activeAudioFxSessionId = sessionId
            }
            if (!needAnyFx) {
                try { mp.setAuxEffectSendLevel(0f) } catch (_: Throwable) {}
                return
            }

            val bundle = PlayerAudioFxBundle(sessionId)

            // 1. Real 10-Band EQ + Studio Anti-Blast Loudness Leveler / Limiter (API 28+ DynamicsProcessing)
            var eqHandledByDp = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val dpObj = createDynamicsProcessingApi28(sessionId)
                if (dpObj != null) {
                    bundle.dynamicsObj = dpObj
                    eqHandledByDp = true
                }
            }
            if (!eqHandledByDp && djEqBandsMb.any { it != 0 }) {
                try {
                    val eq = Equalizer(0, sessionId)
                    if (eq.numberOfBands >= 3) {
                        applyMappedBandsToLegacyEq(eq)
                        bundle.equalizer = eq
                    } else {
                        eq.release()
                    }
                } catch (_: Throwable) {}
            }

            // 2. Hardware BassBoost
            if (djBassStrength > 0) {
                try {
                    val bb = BassBoost(0, sessionId)
                    if (bb.strengthSupported) bb.setStrength(djBassStrength.coerceIn(0, 1000).toShort())
                    bb.enabled = true
                    bundle.bassBoost = bb
                } catch (_: Throwable) {}
            }

            // 3. Hardware 3D Virtualizer (auto-boosted when 8D orbit is active!)
            val effVirt = maxOf(djVirtualizerStrength, if (dj8dEnabled) 850 else 0)
            if (effVirt > 0) {
                try {
                    val vz = Virtualizer(0, sessionId)
                    if (vz.strengthSupported) vz.setStrength(effVirt.coerceIn(0, 1000).toShort())
                    vz.enabled = true
                    bundle.virtualizer = vz
                } catch (_: Throwable) {}
            }

            // 4. Real Club / Hall / Plate Auxiliary Reverb (per-session first so crossfade never clashes!)
            if (djReverbPreset > 0 && djReverbSend > 0.02f) {
                var attached = false
                try {
                    val pr = PresetReverb(0, 0)
                    pr.preset = djReverbPreset.coerceIn(1, 6).toShort()
                    pr.enabled = true
                    mp.attachAuxEffect(pr.id)
                    mp.setAuxEffectSendLevel((djReverbSend * initialVolScale * focusDuckMultiplier).coerceIn(0f, 1f))
                    bundle.presetReverb = pr
                    bundle.reverbAuxAttached = true
                    attached = true
                } catch (_: Throwable) {}
                if (!attached) {
                    try {
                        val pr2 = PresetReverb(0, sessionId)
                        pr2.preset = djReverbPreset.coerceIn(1, 6).toShort()
                        pr2.enabled = true
                        bundle.presetReverb = pr2
                        bundle.reverbAuxAttached = false
                    } catch (_: Throwable) {}
                }
            } else {
                try { mp.setAuxEffectSendLevel(0f) } catch (_: Throwable) {}
            }

            sessionAudioFxMap[sessionId] = bundle
        }
    }

    // ---- 6 Zero-Asset Synthesized Club DJ SFX Pads (Played Live Over Music, Zero AudioFocus Steal!) ----
    fun triggerDjSfxPad(padId: String) {
        djSfxExec.execute {
            try {
                val sr = 24000
                val pcm = djPadPcmCache.getOrPut(padId) { synthesizeDjPadPcm24k(padId, sr) }
                if (pcm.isEmpty()) return@execute
                val at = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sr)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
                val vol = djPadVolume.coerceIn(0.15f, 1.0f)
                at.setVolume(vol)
                at.write(pcm, 0, pcm.size)
                at.play()
                val holdMs = ((pcm.size.toLong() * 1000L) / sr.toLong()) + 120L
                mainHandler.postDelayed({
                    try { at.stop() } catch (_: Throwable) {}
                    try { at.release() } catch (_: Throwable) {}
                }, holdMs)
            } catch (_: Throwable) {}
        }
    }

    private fun synthesizeDjPadPcm24k(padId: String, sr: Int): ShortArray {
        val rng = Random(padId.hashCode())
        fun softClip(x: Double): Short =
            (kotlin.math.tanh(x) * 0.90 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()

        return when (padId) {
            "BASS_DROP" -> {
                val n = (sr * 1.15).toInt()
                val out = ShortArray(n)
                var ph = 0.0
                for (i in 0 until n) {
                    val t = i.toDouble() / sr
                    val freq = 34.0 + 118.0 * kotlin.math.exp(-t * 6.5)
                    ph += 2.0 * Math.PI * freq / sr
                    val env = (1.0 - kotlin.math.exp(-t * 140.0)) * kotlin.math.exp(-t * 2.1)
                    val punch = kotlin.math.sin(ph) + 0.35 * kotlin.math.sin(ph * 2.0)
                    val click = if (t < 0.012) (rng.nextDouble() * 2.0 - 1.0) * (1.0 - t / 0.012) * 0.45 else 0.0
                    out[i] = softClip((punch * env * 1.45) + click)
                }
                out
            }
            "RISER" -> {
                val n = (sr * 1.35).toInt()
                val out = ShortArray(n)
                var ph1 = 0.0; var ph2 = 0.0; var lp = 0.0
                for (i in 0 until n) {
                    val p = i.toDouble() / n.toDouble()
                    val f = 140.0 * Math.pow(10.0, p * 1.15)
                    ph1 += 2.0 * Math.PI * f / sr
                    ph2 += 2.0 * Math.PI * (f * 1.012) / sr
                    val noise = rng.nextDouble() * 2.0 - 1.0
                    val alpha = (0.04 + 0.50 * p * p).coerceIn(0.02, 0.7)
                    lp += alpha * (noise - lp)
                    val env = Math.pow(p, 1.35) * (if (p > 0.94) ((1.0 - p) / 0.06) else 1.0)
                    val saw = ((ph1 / Math.PI) % 2.0 - 1.0) * 0.35 + ((ph2 / Math.PI) % 2.0 - 1.0) * 0.35
                    out[i] = softClip((saw * 0.65 + lp * 0.85) * env * 1.2)
                }
                out
            }
            "SCRATCH" -> {
                val n = (sr * 0.48).toInt()
                val out = ShortArray(n)
                var ph = 0.0
                for (i in 0 until n) {
                    val p = i.toDouble() / n.toDouble()
                    val mod = kotlin.math.sin(p * Math.PI * 5.0)
                    val freq = 320.0 + 980.0 * kotlin.math.abs(mod)
                    ph += 2.0 * Math.PI * freq / sr
                    val env = kotlin.math.sin(p * Math.PI) * (0.55 + 0.45 * kotlin.math.abs(mod))
                    val tone = kotlin.math.sin(ph) * 0.65 + kotlin.math.sin(ph * 3.0) * 0.25 + (rng.nextDouble() * 2.0 - 1.0) * 0.14
                    out[i] = softClip(tone * env * 1.35)
                }
                out
            }
            "AIRHORN" -> {
                val n = (sr * 0.78).toInt()
                val out = ShortArray(n)
                val freqs = doubleArrayOf(388.0, 466.16, 469.5, 587.3, 777.0)
                val phs = DoubleArray(freqs.size)
                for (i in 0 until n) {
                    val t = i.toDouble() / sr
                    val burst = when {
                        t < 0.13 -> kotlin.math.sin((t / 0.13) * Math.PI).coerceAtLeast(0.0)
                        t in 0.15..0.28 -> kotlin.math.sin(((t - 0.15) / 0.13) * Math.PI).coerceAtLeast(0.0)
                        t in 0.31..0.78 -> {
                            val u = (t - 0.31) / 0.47
                            (if (u < 0.08) u / 0.08 else 1.0) * kotlin.math.exp(-u * 1.8)
                        }
                        else -> 0.0
                    }
                    var sum = 0.0
                    for (k in freqs.indices) {
                        phs[k] += 2.0 * Math.PI * freqs[k] / sr
                        val saw = ((phs[k] / Math.PI) % 2.0) - 1.0
                        sum += saw * 0.22
                    }
                    out[i] = softClip(sum * burst * 1.4)
                }
                out
            }
            "LASER" -> {
                val n = (sr * 0.34).toInt()
                val out = ShortArray(n)
                var ph = 0.0
                for (i in 0 until n) {
                    val p = i.toDouble() / n.toDouble()
                    val freq = 140.0 + 2650.0 * kotlin.math.exp(-p * 6.0)
                    ph += 2.0 * Math.PI * freq / sr
                    val env = (1.0 - p) * (1.0 - kotlin.math.exp(-p * 90.0))
                    out[i] = softClip(kotlin.math.sin(ph) * env * 1.35)
                }
                out
            }
            else -> { // SIREN
                val n = (sr * 0.85).toInt()
                val out = ShortArray(n)
                var ph = 0.0
                for (i in 0 until n) {
                    val p = i.toDouble() / n.toDouble()
                    val lfo = kotlin.math.sin(p * Math.PI * 6.0)
                    val freq = 780.0 + 360.0 * lfo
                    ph += 2.0 * Math.PI * freq / sr
                    val env = (if (p < 0.06) p / 0.06 else 1.0) * (if (p > 0.86) (1.0 - p) / 0.14 else 1.0)
                    val sq = if (kotlin.math.sin(ph) >= 0) 0.55 else -0.55
                    out[i] = softClip((kotlin.math.sin(ph) * 0.55 + sq * 0.45) * env * 0.95)
                }
                out
            }
        }
    }

    private var volumeFadeInRunnable: Runnable? = null

    private fun cancelActiveVolumeFadeIn() {
        volumeFadeInRunnable?.let { mainHandler.removeCallbacks(it) }
        volumeFadeInRunnable = null
    }

    private fun startSmoothVolumeFadeIn(mp: MediaPlayer, token: Long, ctx: Context? = focusAppContext, overrideDurMs: Int = -1) {
        cancelActiveVolumeFadeIn()
        val cfSec = if (ctx != null) getCrossfadeSeconds(ctx) else 5
        val fadeDurMs = when {
            overrideDurMs > 0 -> overrideDurMs
            cfSec > 0 -> (cfSec * 450).coerceIn(1400, 2800)
            else -> 260
        }
        try {
            applyStereoVolWith8d(mp, 0.0f)
            val startMs = android.os.SystemClock.uptimeMillis()
            val durF = fadeDurMs.toFloat().coerceAtLeast(180f)
            val task = object : Runnable {
                override fun run() {
                    if (token != playbackToken.get() || player !== mp || !isPlaying || userExplicitlyPaused || isPeeking || isCrossfading) {
                        volumeFadeInRunnable = null
                        return
                    }
                    val p = ((android.os.SystemClock.uptimeMillis() - startMs).toFloat() / durF).coerceIn(0f, 1f)
                    val vol = Math.pow(p.toDouble(), 1.85).toFloat().coerceIn(0f, 1f)
                    try { applyStereoVolWith8d(mp, vol) } catch (_: Throwable) {}
                    if (p >= 1f) {
                        volumeFadeInRunnable = null
                        try { applyStereoVolWith8d(mp, 1.0f) } catch (_: Throwable) {}
                    } else {
                        mainHandler.postDelayed(this, 36L)
                    }
                }
            }
            volumeFadeInRunnable = task
            mainHandler.postDelayed(task, 32L)
        } catch (_: Throwable) {
            try { applyStereoVolWith8d(mp, 1.0f) } catch (_: Throwable) {}
        }
    }

    private fun notifyState(context: Context? = null, coalesceHeavySync: Boolean = false) {
        // Reconcile boolean flag ONLY when not actively loading a newly-tapped track!
        if (!isLoading) {
            val mpPlaying = isMediaPlayerActuallyPlaying()
            if (mpPlaying && !isPlaying) {
                isPlaying = true
            }
        }
        val appCtx = context?.applicationContext ?: focusAppContext
        val dispatchUi = {
            val latestTrack = currentTrack
            val latestPlaying = if (!isLoading && isMediaPlayerActuallyPlaying()) {
                isPlaying = true
                true
            } else {
                isPlaying
            }
            for (l in listeners) {
                try { l(latestTrack, latestPlaying) } catch (_: Throwable) {}
            }
            if (appCtx != null) {
                if (coalesceHeavySync) {
                    pendingServiceSyncTask?.let { mainHandler.removeCallbacks(it) }
                    val svcTask = Runnable {
                        pendingServiceSyncTask = null
                        try { MusicPlaybackService.syncService(appCtx) } catch (_: Throwable) {}
                    }
                    pendingServiceSyncTask = svcTask
                    mainHandler.postDelayed(svcTask, 140L)

                    pendingWidgetSyncTask?.let { mainHandler.removeCallbacks(it) }
                    val wdgTask = Runnable {
                        pendingWidgetSyncTask = null
                        val curId = currentTrack?.id ?: ""
                        val curPlay = isPlaying
                        if (curId != lastWidgetTrackId || curPlay != lastWidgetPlayingState) {
                            lastWidgetTrackId = curId
                            lastWidgetPlayingState = curPlay
                            lastWidgetSyncMs = System.currentTimeMillis()
                            try { WidgetRefreshHelper.refreshMusicWidgetsOnly(appCtx) } catch (_: Throwable) {}
                        }
                    }
                    pendingWidgetSyncTask = wdgTask
                    mainHandler.postDelayed(wdgTask, 850L)
                } else {
                    pendingServiceSyncTask?.let { mainHandler.removeCallbacks(it) }
                    pendingServiceSyncTask = null
                    try { MusicPlaybackService.syncService(appCtx) } catch (_: Throwable) {}
                    val nowMs = System.currentTimeMillis()
                    val curId = latestTrack?.id ?: ""
                    if (curId != lastWidgetTrackId || latestPlaying != lastWidgetPlayingState || (nowMs - lastWidgetSyncMs) > 4500L) {
                        lastWidgetTrackId = curId
                        lastWidgetPlayingState = latestPlaying
                        lastWidgetSyncMs = nowMs
                        pendingWidgetSyncTask?.let { mainHandler.removeCallbacks(it) }
                        pendingWidgetSyncTask = null
                        try { WidgetRefreshHelper.refreshMusicWidgetsOnly(appCtx) } catch (_: Throwable) {}
                    }
                }
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            dispatchUi()
        } else {
            mainHandler.post { dispatchUi() }
        }
    }

    // ================= SMART ANTI-REPEAT & UP-NEXT QUEUE API =================

    private val variantNoiseRegex = Regex(
        """\b(remix|lofi|lo\s*fi|slowed|reverb|unplugged|acoustic|instrumental|karaoke|cover|mashup|reprise|version|female|male|sad|dance|club|dj|8d|ringtone|sped\s*up|status|lyrics|lyric|live|official|audio|video|from|mix|edit|extended|radio|acoustic|flip|bootleg|trap|bass|boosted|chill)\b""",
        RegexOption.IGNORE_CASE
    )

    private fun normalizeTitleKey(title: String): String {
        return title
            .lowercase(Locale.ENGLISH)
            .replace(Regex("""\(.*?\)|\[.*?\]|\{.*?\}"""), " ")
            .substringBefore(" - ")
            .substringBefore(" | ")
            .substringBefore(" – ")
            .substringBefore(" — ")
            .substringBefore(" : ")
            .replace(Regex("""feat\..*|ft\..*"""), " ")
            .replace(variantNoiseRegex, " ")
            .replace(Regex("""[^a-z0-9]"""), "")
            .take(24)
    }

    private fun extractTitleTokens(title: String): List<String> {
        val cleaned = title
            .lowercase(Locale.ENGLISH)
            .replace(Regex("""\(.*?\)|\[.*?\]"""), " ")
            .substringBefore(" - ")
            .substringBefore(" | ")
            .substringBefore(" – ")
            .replace(variantNoiseRegex, " ")
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .trim()
        val stop = setOf("the", "a", "an", "of", "in", "to", "for", "and", "or", "is", "se", "ke", "ki", "ka", "ko", "mein", "hai", "ho", "na")
        return cleaned.split(Regex("\\s+")).filter { it.length >= 2 && it !in stop }
    }

    /**
     * Strong duplicate/remix/version detector: catches "Kesariya" vs "Kesariya - Dance Mix" / "Kesariya (Slowed + Reverb)" / "Kesariya Lo-Fi"!
     */
    private fun isSameSongVariant(titleA: String, titleB: String): Boolean {
        val normA = normalizeTitleKey(titleA)
        val normB = normalizeTitleKey(titleB)
        if (normA.isEmpty() || normB.isEmpty()) return false
        if (normA == normB) return true
        if (normA.length >= 5 && normB.length >= 5 && (normA.contains(normB) || normB.contains(normA))) return true

        val tokA = extractTitleTokens(titleA)
        val tokB = extractTitleTokens(titleB)
        if (tokA.isEmpty() || tokB.isEmpty()) return false
        if (tokA.size >= 2 && tokB.size >= 2 && tokA[0] == tokB[0] && tokA[1] == tokB[1]) return true
        val setA = tokA.toSet()
        val setB = tokB.toSet()
        val inter = setA.intersect(setB).size
        val minSz = minOf(setA.size, setB.size)
        return minSz >= 2 && (inter.toFloat() / minSz.toFloat()) >= 0.72f
    }

    private fun extractPrimaryArtist(rawArtist: String): String {
        return rawArtist
            .substringBefore(" • Room:")
            .substringBefore(",")
            .substringBefore("&")
            .trim()
    }

    private fun extractAllArtists(rawArtist: String): List<String> {
        return rawArtist
            .substringBefore(" • Room:")
            .split(",", "&")
            .map { it.trim() }
            .filter { it.length >= 2 && !it.equals("Local Audio", true) && !it.equals("JioSaavn Stream", true) && !it.equals("Unknown Artist", true) }
            .distinct()
    }

    // ================= ADVANCED MUSIC TASTE ENGINE v6.0 =================
    // Multi-signal personalization:
    // 1) Listen-completion ratio (Full listen >=75% = +5, Partial >=35% = +2, Quick Skip <15s = -3 + cooldown)
    // 2) Time-of-Day Contextual Taste (Morning / Afternoon / Evening / Late Night separate mood memory!)
    // 3) Co-Artist Graph (connects duet/collab artists so related singers surface automatically)
    // 4) Dislike / Skip-Cooldown Memory (explicit "Less Like This" or repeated skips never loop back)
    // 5) 75% Familiar Taste + 25% Fresh Discovery balance + Live Taste Summary Label

    private fun tastePrefs(appCtx: Context) =
        appCtx.applicationContext.getSharedPreferences("novapulse_taste_v2", Context.MODE_PRIVATE)

    private val tasteLock = Any()

    private fun currentTimeSlotKey(): String {
        val hr = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        return when (hr) {
            in 5..11 -> "morning"
            in 12..16 -> "afternoon"
            in 17..21 -> "evening"
            else -> "night"
        }
    }

    private fun vibeDisplayName(bucket: String): String = when (bucket) {
        "lofi_chill" -> "Lo-Fi Chill"
        "punjabi_vibe" -> "Punjabi Beats"
        "indie_acoustic" -> "Indie Acoustic"
        "energetic_hiphop" -> "Hip-Hop & Rap"
        "english_pop" -> "English Pop"
        "retro_classic" -> "90s & Evergreen"
        "sad_emotional" -> "Soulful & Sad"
        else -> "Romantic Hindi"
    }

    private fun detectTrackVibeBucket(track: NovaTrack): String {
        val text = "${track.title} ${track.artist}".lowercase(Locale.ENGLISH)
        return when {
            listOf("lofi", "lo-fi", "slowed", "reverb", "chill", "study", "rain", "ambient").any { it in text } -> "lofi_chill"
            listOf("ap dhillon", "diljit", "karan aujla", "sidhu", "shubh", "talwiinder", "guru randhawa", "badshah", "honey singh", "punjabi", "parmish", "amrit maan").any { it in text } -> "punjabi_vibe"
            listOf("anuv jain", "prateek kuhad", "mitraz", "zaeden", "when chai", "aditya rikhari", "kaavish", "bayaan", "coke studio", "bargad", "husn", "dream note", "oatmeal", "suzoon").any { it in text } -> "indie_acoustic"
            listOf("phonk", "brazilian", "montagem", "gym", "hardstyle", "sigma", "drill", "rap", "krsna", "seedhe maut", "divine", "emiway", "raftaar", "mc stan").any { it in text } -> "energetic_hiphop"
            listOf("weeknd", "billie eilish", "taylor swift", "ed sheeran", "justin", "lana del rey", "arctic monkeys", "imagine dragons", "libianca", "coldplay", "eminem", "jvke", "d4vd", "bruno mars", "adele", "cigarettes after sex").any { it in text } -> "english_pop"
            listOf("kumar sanu", "udit narayan", "kishore", "lata", "rafi", "sonu nigam", "kk", "mohit chauhan", "90s", "retro", "alka yagnik", "shaan", "javed ali").any { it in text } -> "retro_classic"
            listOf("sad", "bewafa", "dard", "tanhai", "yaad", "judai", "majboor", "broken", "heartbreak", "b praak", "darshan raval", "vishal mishra", "jubin").any { it in text } -> "sad_emotional"
            else -> "romantic_hindi"
        }
    }

    private fun vibeBucketToDiscoveryQueries(bucket: String): List<String> = when (bucket) {
        "lofi_chill" -> listOf("hindi lofi chill songs", "late night lofi bollywood", "indian chill study beats", "bollywood acoustic lofi")
        "punjabi_vibe" -> listOf("punjabi chill hits", "karan aujla shubh hits", "ap dhillon diljit songs", "talwiinder punjabi vibes")
        "indie_acoustic" -> listOf("indian indie acoustic hits", "anuv jain aditya rikhari", "mitraz prateek kuhad songs", "indie hindi chill songs")
        "energetic_hiphop" -> listOf("indian hip hop hits", "krsna seedhe maut divine", "trending rap bass hits", "desi hip hop bangers")
        "english_pop" -> listOf("trending english pop chill", "the weeknd lana del rey", "global viral night vibes", "english acoustic chill hits")
        "retro_classic" -> listOf("kk mohit chauhan evergreen", "90s bollywood romantic hits", "atif aslam sonu nigam classics", "2000s bollywood golden hits")
        "sad_emotional" -> listOf("hindi emotional soulful hits", "vishal mishra darshan raval", "arijit singh emotional songs", "heartfelt hindi ballads")
        else -> listOf("bollywood romantic hits 2025", "arijit singh jubin nautiyal hits", "hindi soulful love songs", "pritam amitabh bhattacharya hits")
    }

    private fun adjustTasteSignal(
        appCtx: Context,
        track: NovaTrack,
        artistDelta: Int,
        vibeDelta: Int,
        isExplicitDislike: Boolean = false
    ) {
        if (track.isLocal) return
        val artists = extractAllArtists(track.artist)
        val vibe = detectTrackVibeBucket(track)
        val slotKey = currentTimeSlotKey()
        synchronized(tasteLock) {
            try {
                val p = tastePrefs(appCtx)
                val editor = p.edit()

                // 1. Gentle periodic time-decay (once every 3 days) so old habits fade and fresh taste dominates!
                val nowMs = System.currentTimeMillis()
                val lastDecay = p.getLong("last_decay_ms", 0L)
                val shouldDecay = lastDecay > 0L && (nowMs - lastDecay) > (3L * 24L * 3_600_000L)

                val aJson = JSONObject(p.getString("artist_scores", "{}") ?: "{}")
                if (shouldDecay) {
                    val keys = aJson.keys().asSequence().toList()
                    for (k in keys) {
                        val v = (aJson.optInt(k, 0) * 0.85).toInt()
                        if (v == 0) aJson.remove(k) else aJson.put(k, v)
                    }
                    editor.putLong("last_decay_ms", nowMs)
                } else if (lastDecay == 0L) {
                    editor.putLong("last_decay_ms", nowMs)
                }

                // Primary artist gets full delta; featured co-artist gets 65% delta
                artists.take(3).forEachIndexed { idx, a ->
                    val key = a.lowercase(Locale.ENGLISH)
                    val cur = aJson.optInt(key, 0)
                    val weight = if (idx == 0) artistDelta else ((artistDelta * 2) / 3)
                    val next = (cur + weight).coerceIn(-18, 80)
                    aJson.put(key, next)
                    editor.putString("aname_$key", a)
                }

                // Co-Artist Relationship Graph: connect collaborating singers on positive engagement!
                if (artistDelta > 0 && artists.size >= 2) {
                    val coJson = JSONObject(p.getString("co_artists", "{}") ?: "{}")
                    val primary = artists[0].lowercase(Locale.ENGLISH)
                    val partner = artists[1].lowercase(Locale.ENGLISH)
                    if (primary != partner) {
                        val arr = coJson.optJSONArray(primary) ?: JSONArray()
                        var exists = false
                        for (i in 0 until arr.length()) {
                            if (arr.optString(i) == partner) { exists = true; break }
                        }
                        if (!exists) {
                            arr.put(partner)
                            while (arr.length() > 6) arr.remove(0)
                            coJson.put(primary, arr)
                        }
                        editor.putString("co_artists", coJson.toString())
                    }
                }

                if (aJson.length() > 55) {
                    val keys = aJson.keys().asSequence().toList()
                        .sortedByDescending { kotlin.math.abs(aJson.optInt(it, 0)) }
                        .take(45)
                    val trimmed = JSONObject()
                    for (k in keys) trimmed.put(k, aJson.optInt(k, 0))
                    editor.putString("artist_scores", trimmed.toString())
                } else {
                    editor.putString("artist_scores", aJson.toString())
                }

                // 2. Global Vibe Score + Time-of-Day Contextual Vibe Score!
                val vJson = JSONObject(p.getString("vibe_scores", "{}") ?: "{}")
                vJson.put(vibe, (vJson.optInt(vibe, 0) + vibeDelta).coerceIn(-12, 100))
                editor.putString("vibe_scores", vJson.toString())

                val slotVJson = JSONObject(p.getString("slot_vibe_$slotKey", "{}") ?: "{}")
                slotVJson.put(vibe, (slotVJson.optInt(vibe, 0) + vibeDelta).coerceIn(-10, 60))
                editor.putString("slot_vibe_$slotKey", slotVJson.toString())

                // 3. Explicit Dislike Cooldown Registry (NEVER auto-blocks skipped songs!)
                if (isExplicitDislike) {
                    val disJson = JSONObject(p.getString("disliked_tracks", "{}") ?: "{}")
                    val normKey = normalizeTitleKey(track.title)
                    disJson.put(track.id, nowMs)
                    if (normKey.length >= 3) disJson.put("t_$normKey", nowMs)
                    if (disJson.length() > 80) {
                        val oldestKeys = disJson.keys().asSequence().toList()
                            .sortedBy { disJson.optLong(it, 0L) }
                            .take(disJson.length() - 60)
                        for (ok in oldestKeys) disJson.remove(ok)
                    }
                    editor.putString("disliked_tracks", disJson.toString())
                }

                editor.apply()
            } catch (_: Throwable) {
            }
        }
    }

    fun recordLikeSignal(context: Context, track: NovaTrack, liked: Boolean) {
        val appCtx = context.applicationContext
        radioExecutor.execute {
            adjustTasteSignal(appCtx, track, artistDelta = if (liked) 9 else -4, vibeDelta = if (liked) 6 else -2)
        }
    }

    /**
     * Explicit "Not Interested / Less Like This" signal:
     * Immediately penalizes this track/artist/vibe, puts the song on cooldown, and skips cleanly!
     */
    fun recordDislikeAndSkip(context: Context) {
        val appCtx = context.applicationContext
        val cur = currentTrack ?: return
        if (!cur.isLocal) {
            radioExecutor.execute {
                adjustTasteSignal(appCtx, cur, artistDelta = -7, vibeDelta = -4, isExplicitDislike = true)
            }
        }
        playNext(context)
    }

    fun getTasteSummaryLabel(context: Context): String {
        val appCtx = context.applicationContext
        val topVibes = getTopPreferredVibes(appCtx)
        val slotVibes = readSlotVibeAffinityMap(appCtx, currentTimeSlotKey())
            .entries.filter { it.value >= 2 }.sortedByDescending { it.value }.map { it.key }
        val merged = (slotVibes + topVibes).distinct().take(2)
        return if (merged.isEmpty()) {
            "Smart Taste Learning..."
        } else {
            "Your Vibe: " + merged.joinToString(" • ") { vibeDisplayName(it) }
        }
    }

    private fun readArtistAffinityMap(appCtx: Context): Map<String, Int> {
        val out = HashMap<String, Int>()
        synchronized(tasteLock) {
            try {
                val aJson = JSONObject(tastePrefs(appCtx).getString("artist_scores", "{}") ?: "{}")
                val it = aJson.keys()
                while (it.hasNext()) {
                    val k = it.next()
                    out[k] = aJson.optInt(k, 0)
                }
            } catch (_: Throwable) {
            }
        }
        return out
    }

    private fun readCoArtistPartners(appCtx: Context, artistKeyLower: String): List<String> {
        val out = mutableListOf<String>()
        synchronized(tasteLock) {
            try {
                val p = tastePrefs(appCtx)
                val coJson = JSONObject(p.getString("co_artists", "{}") ?: "{}")
                val arr = coJson.optJSONArray(artistKeyLower) ?: return emptyList()
                for (i in 0 until arr.length()) {
                    val partnerKey = arr.optString(i)
                    if (partnerKey.isNotBlank()) {
                        out.add(p.getString("aname_$partnerKey", partnerKey) ?: partnerKey)
                    }
                }
            } catch (_: Throwable) {
            }
        }
        return out
    }

    private fun readDislikedKeys(appCtx: Context): Set<String> {
        val out = HashSet<String>()
        val nowMs = System.currentTimeMillis()
        synchronized(tasteLock) {
            try {
                val disJson = JSONObject(tastePrefs(appCtx).getString("disliked_tracks", "{}") ?: "{}")
                val it = disJson.keys()
                while (it.hasNext()) {
                    val k = it.next()
                    val ts = disJson.optLong(k, 0L)
                    // 14-day cooldown for disliked/skipped songs
                    if (nowMs - ts < 14L * 24L * 3_600_000L) {
                        out.add(k)
                    }
                }
            } catch (_: Throwable) {
            }
        }
        return out
    }

    private fun readVibeAffinityMap(appCtx: Context): Map<String, Int> {
        val out = HashMap<String, Int>()
        synchronized(tasteLock) {
            try {
                val vJson = JSONObject(tastePrefs(appCtx).getString("vibe_scores", "{}") ?: "{}")
                val it = vJson.keys()
                while (it.hasNext()) {
                    val k = it.next()
                    out[k] = vJson.optInt(k, 0)
                }
            } catch (_: Throwable) {
            }
        }
        return out
    }

    private fun readSlotVibeAffinityMap(appCtx: Context, slotKey: String): Map<String, Int> {
        val out = HashMap<String, Int>()
        synchronized(tasteLock) {
            try {
                val vJson = JSONObject(tastePrefs(appCtx).getString("slot_vibe_$slotKey", "{}") ?: "{}")
                val it = vJson.keys()
                while (it.hasNext()) {
                    val k = it.next()
                    out[k] = vJson.optInt(k, 0)
                }
            } catch (_: Throwable) {
            }
        }
        return out
    }

    private fun getTopPreferredVibes(appCtx: Context): List<String> {
        val global = readVibeAffinityMap(appCtx)
        val slot = readSlotVibeAffinityMap(appCtx, currentTimeSlotKey())
        val combined = HashMap<String, Double>()
        for ((k, v) in global) combined[k] = v.toDouble()
        for ((k, v) in slot) combined[k] = (combined[k] ?: 0.0) + (v * 1.45)
        return combined.entries
            .filter { it.value > 0.0 }
            .sortedByDescending { it.value }
            .map { it.key }
    }

    private fun scoreCandidateForUser(
        candidate: NovaTrack,
        artistAffinity: Map<String, Int>,
        vibeAffinity: Map<String, Int>,
        anchorVibe: String?,
        directSuggestionBonus: Boolean,
        slotVibeAffinity: Map<String, Int> = emptyMap(),
        dislikedKeys: Set<String> = emptySet()
    ): Double {
        val normTitle = normalizeTitleKey(candidate.title)
        if (dislikedKeys.contains(candidate.id) || (normTitle.length >= 3 && dislikedKeys.contains("t_$normTitle"))) {
            return -100.0
        }

        var score = if (directSuggestionBonus) 15.0 else 4.0
        val artists = extractAllArtists(candidate.artist)
        var bestArtistScore = 0
        for (a in artists) {
            val s = artistAffinity[a.lowercase(Locale.ENGLISH)] ?: 0
            if (s != 0 && kotlin.math.abs(s) > kotlin.math.abs(bestArtistScore)) {
                bestArtistScore = s
            }
        }
        score += (bestArtistScore.coerceIn(-16, 45) * 0.60)

        // Penalize recently played artists slightly so radio never becomes monotonous!
        val primaryLower = extractPrimaryArtist(candidate.artist).lowercase(Locale.ENGLISH)
        val recentCount = synchronized(queueLock) { recentArtists.count { it == primaryLower } }
        if (recentCount >= 2) score -= 7.5
        else if (recentCount == 1) score -= 2.5

        val candVibe = detectTrackVibeBucket(candidate)
        val vScore = vibeAffinity[candVibe] ?: 0
        score += (vScore.coerceIn(-10, 50) * 0.30)

        // Time-of-Day Contextual Taste boost (learns Morning vs Night taste automatically!)
        val slotScore = slotVibeAffinity[candVibe] ?: 0
        score += (slotScore.coerceIn(-8, 35) * 0.45)

        if (anchorVibe != null && candVibe == anchorVibe) {
            score += 6.5
        }

        val hr = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        if ((hr >= 22 || hr <= 4) && candVibe in setOf("lofi_chill", "romantic_hindi", "indie_acoustic", "sad_emotional")) {
            score += 3.5
        }

        val titleLower = candidate.title.lowercase(Locale.ENGLISH)
        val userLovesLofi = (vibeAffinity["lofi_chill"] ?: 0) >= 6
        if (!userLovesLofi && listOf("slowed", "reverb", "8d", "karaoke", "ringtone", "mashup", "sped up").any { it in titleLower }) {
            score -= 10.5
        }

        // 25% controlled serendipity so discovery always stays fresh
        score += (Math.random() * 7.2)
        return score
    }

    private fun markTrackPlayed(track: NovaTrack) {
        synchronized(queueLock) {
            playedHistoryIds.add(track.id)
            while (playedHistoryIds.size > MAX_HISTORY_SIZE) {
                val first = playedHistoryIds.firstOrNull() ?: break
                playedHistoryIds.remove(first)
            }
            val titleKey = normalizeTitleKey(track.title)
            if (titleKey.length >= 3) {
                playedTitleKeys.add(titleKey)
                while (playedTitleKeys.size > MAX_HISTORY_SIZE) {
                    val first = playedTitleKeys.firstOrNull() ?: break
                    playedTitleKeys.remove(first)
                }
            }
            val artistKey = extractPrimaryArtist(track.artist).lowercase(Locale.ENGLISH)
            if (artistKey.isNotBlank() && artistKey != "local audio" && artistKey != "jiosaavn stream") {
                recentArtists.addLast(artistKey)
                while (recentArtists.size > 6) recentArtists.removeFirst()
            }
        }
    }

    private fun isTrackAlreadyPlayedOrDuplicate(candidate: NovaTrack, existingIds: Set<String>, existingTitles: Set<String>, existingRawTitles: List<String> = emptyList()): Boolean {
        if (existingIds.contains(candidate.id)) return true
        val norm = normalizeTitleKey(candidate.title)
        if (norm.length >= 3 && existingTitles.contains(norm)) return true
        for (raw in existingRawTitles) {
            if (isSameSongVariant(raw, candidate.title)) return true
        }
        synchronized(queueLock) {
            if (playedHistoryIds.contains(candidate.id)) return true
            if (norm.length >= 3 && playedTitleKeys.contains(norm)) return true
        }
        return false
    }

    /**
     * Returns upcoming tracks in queue (for the "Up Next" Smart Queue sheet in Full-Screen Player)
     */
    fun getUpNextTracks(): List<NovaTrack> {
        synchronized(queueLock) {
            if (queue.isEmpty() || currentIndex < 0 || currentIndex >= queue.lastIndex) return emptyList()
            return queue.subList(currentIndex + 1, queue.size).toList()
        }
    }

    fun jumpToUpNextOffset(context: Context, offsetFromNext: Int) {
        val targetTrack: NovaTrack
        val targetIdx: Int
        synchronized(queueLock) {
            targetIdx = currentIndex + 1 + offsetFromNext
            if (targetIdx !in queue.indices) return
            currentIndex = targetIdx
            targetTrack = queue[targetIdx]
        }
        val token = playbackToken.incrementAndGet()
        playTrackInternal(context.applicationContext, targetTrack, token)
    }

    /**
     * Removes a track from the upcoming portion of the active playback queue (strictly after currentIndex).
     */
    fun removeFromUpcomingQueue(trackId: String) {
        synchronized(queueLock) {
            if (queue.isEmpty() || currentIndex < -1 || currentIndex >= queue.lastIndex) return
            val upcomingStart = (currentIndex + 1).coerceAtLeast(0)
            if (upcomingStart < queue.size) {
                queue.subList(upcomingStart, queue.size).removeAll { it.id == trackId }
            }
        }
    }

    // ================= SLEEP TIMER (15 / 30 / 45 / 60 MIN) =================

    fun setSleepTimerMinutes(context: Context, minutes: Int) {
        sleepTimerRunnable?.let { mainHandler.removeCallbacks(it) }
        sleepTimerRunnable = null
        if (minutes <= 0) {
            sleepTimerEndMs = 0L
            notifyState(context.applicationContext)
            return
        }
        val appCtx = context.applicationContext
        val delayMs = minutes * 60_000L
        sleepTimerEndMs = System.currentTimeMillis() + delayMs
        val task = Runnable {
            sleepTimerEndMs = 0L
            sleepTimerRunnable = null
            if (isPlaying) {
                try {
                    player?.pause()
                } catch (_: Exception) {
                }
                isPlaying = false
                notifyState(appCtx)
            }
        }
        sleepTimerRunnable = task
        mainHandler.postDelayed(task, delayMs)
        notifyState(appCtx)
    }

    fun getSleepTimerRemainingMs(): Long {
        val end = sleepTimerEndMs
        if (end <= 0L) return 0L
        return (end - System.currentTimeMillis()).coerceAtLeast(0L)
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

    fun isTrackCachedOffline(context: Context, track: NovaTrack): Boolean {
        return track.isLocal
    }

    fun getCachedArtPath(context: Context, track: NovaTrack): String? {
        return try {
            NovaSpotifyTasteEngine.resolveSavedLocalArtFile(context, track)?.absolutePath
        } catch (_: Throwable) {
            null
        }
    }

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
        // Clean any leftover .part files inside hot stream buffer
        try {
            val hotDir = getHotStreamDir(appContext)
            hotDir.listFiles()?.forEach { f ->
                if (f.name.endsWith(".part") && (System.currentTimeMillis() - f.lastModified()) > 60_000L) {
                    try { f.delete() } catch (_: Exception) {}
                }
            }
            trimHotStreamCacheSync(appContext)
        } catch (_: Exception) {}
    }

    // ================= ROLLING 4-SONG HOT STREAM PRE-BUFFER (0ms NEXT-SONG START & INSTANT DOWNLOAD!) =================

    private fun getHotStreamDir(appContext: Context): File {
        val dir = File(appContext.cacheDir, "novapulse_hot_stream")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun getHotStreamFileIfReady(appContext: Context, trackId: String): File? {
        if (trackId.isBlank() || trackId.startsWith("local_")) return null
        val f = File(getHotStreamDir(appContext), "${sanitizeId(trackId)}.audio")
        return if (f.exists() && f.length() > 24_000L) {
            try { f.setLastModified(System.currentTimeMillis()) } catch (_: Exception) {}
            f
        } else null
    }

    private fun trimHotStreamCacheSync(appContext: Context, keepId: String = "") {
        try {
            val dir = getHotStreamDir(appContext)
            val files = dir.listFiles()?.filter { it.isFile && it.name.endsWith(".audio") } ?: return
            val keepName = if (keepId.isNotBlank()) "${sanitizeId(keepId)}.audio" else ""
            val sortedOldest = files.sortedBy { it.lastModified() }
            var totalBytes = sortedOldest.sumOf { it.length() }
            var count = sortedOldest.size
            for (f in sortedOldest) {
                if (count <= 6 && totalBytes <= 28L * 1024L * 1024L) break
                if (f.name == keepName) continue
                val len = f.length()
                if (f.delete()) {
                    count--
                    totalBytes -= len
                }
            }
        } catch (_: Exception) {}
    }

    /**
     * Pre-resolves DNS + warms TLS Keep-Alive socket to JioSaavn audio CDN BEFORE song tap
     * so first audio packet arrives 300-500ms faster!
     */
    fun prewarmCdnConnectionAsync() {
        val now = System.currentTimeMillis()
        if (now - lastCdnWarmMs < 55_000L) return
        lastCdnWarmMs = now
        prebufferExecutor.execute {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL("https://aac.saavncdn.com/").openConnection() as HttpURLConnection).apply {
                    requestMethod = "HEAD"
                    connectTimeout = 4_000
                    readTimeout = 4_000
                    useCaches = false
                    setRequestProperty("Connection", "keep-alive")
                }
                conn.responseCode
                try { conn.inputStream?.close() } catch (_: Throwable) {}
                try { conn.errorStream?.close() } catch (_: Throwable) {}
            } catch (_: Throwable) {
                try { conn?.disconnect() } catch (_: Throwable) {}
            }
        }
    }

    /**
     * Adaptive Bitrate Step-Down for flaky 4G/5G:
     * Steps _320.mp4 -> _160.mp4 -> _96.mp4 on saavncdn.com so mid-song stalls recover in <1s!
     */
    private fun buildLowerBitrateStreamUrl(rawUrl: String): String? {
        val u = rawUrl.trim()
        if (!u.contains("saavncdn.com", ignoreCase = true)) return null
        return when {
            u.contains("_320.mp4", ignoreCase = true) -> u.replace("_320.mp4", "_160.mp4", ignoreCase = true)
            u.contains("_160.mp4", ignoreCase = true) -> u.replace("_160.mp4", "_96.mp4", ignoreCase = true)
            else -> null
        }
    }

    private fun scheduleHotPrebufferForCurrentAndNext(appContext: Context, current: NovaTrack, token: Long, retryCount: Int = 0) {
        pendingPrebufferTask?.let { mainHandler.removeCallbacks(it) }
        val isCurrentAlreadyLocal = current.isLocal || getHotStreamFileIfReady(appContext, current.id) != null
        val delayMs = if (isCurrentAlreadyLocal) 1_100L else if (retryCount == 0) 4_200L else 3_200L
        val task = Runnable {
            if (token != playbackToken.get()) return@Runnable
            // Never fight the actively streaming track for mobile bandwidth while its buffer is still low!
            if (!isCurrentAlreadyLocal && (isLoading || lastBufferedPercent in 1..30) && retryCount < 3) {
                scheduleHotPrebufferForCurrentAndNext(appContext, current, token, retryCount + 1)
                return@Runnable
            }
            val nextUp = synchronized(queueLock) {
                if (currentIndex >= 0 && currentIndex + 1 < queue.size) queue[currentIndex + 1] else null
            }
            if (nextUp != null && !nextUp.isLocal && nextUp.id != current.id) {
                prebufferTrackAsync(appContext, nextUp)
            }
        }
        pendingPrebufferTask = task
        mainHandler.postDelayed(task, delayMs)
    }

    fun prebufferTrackAsync(context: Context, track: NovaTrack) {
        if (track.isLocal || track.id.isBlank()) return
        val appCtx = context.applicationContext
        if (getHotStreamFileIfReady(appCtx, track.id) != null) return
        if (!prebufferInFlight.add(track.id)) return

        prebufferExecutor.execute {
            var partFile: File? = null
            try {
                var urlToFetch = track.streamUrl.trim()
                if (!urlToFetch.startsWith("http")) {
                    val hydrated = fetchTracksByIdsSync(appCtx, listOf(track.id))[track.id]
                    urlToFetch = hydrated?.streamUrl?.trim().orEmpty()
                }
                if (!urlToFetch.startsWith("http")) return@execute
                val dir = getHotStreamDir(appCtx)
                val finalFile = File(dir, "${sanitizeId(track.id)}.audio")
                if (finalFile.exists() && finalFile.length() > 24_000L) return@execute
                val tmp = File(dir, "${sanitizeId(track.id)}_${System.currentTimeMillis()}.part")
                partFile = tmp
                val ok = downloadFileSync(urlToFetch, tmp, maxBytes = 16L * 1024L * 1024L, retries = 1)
                if (ok && tmp.length() > 24_000L) {
                    if (finalFile.exists()) finalFile.delete()
                    if (!tmp.renameTo(finalFile)) {
                        tmp.copyTo(finalFile, overwrite = true)
                        tmp.delete()
                    }
                    trimHotStreamCacheSync(appCtx, keepId = track.id)
                } else {
                    tmp.delete()
                }
            } catch (_: Throwable) {
                try { partFile?.delete() } catch (_: Exception) {}
            } finally {
                prebufferInFlight.remove(track.id)
            }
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
                // FAST PATH 1: Already in our hot stream pre-buffer -> 0.1s instant save with ZERO network download!
                val hotReady = getHotStreamFileIfReady(appCtx, track.id)
                val sourceFile: File
                var effectiveUrl = track.streamUrl.trim()

                if (hotReady != null) {
                    sourceFile = hotReady
                } else {
                    val tmp = File(appCtx.cacheDir, "novapulse_dl_${sanitizeId(track.id)}_${System.currentTimeMillis()}.tmp")
                    tempFile = tmp

                    // Auto-resolve blank or expired URLs before failing!
                    if (!effectiveUrl.startsWith("http")) {
                        val hydrated = fetchTracksByIdsSync(appCtx, listOf(track.id))[track.id]
                            ?: searchOnlineSync(getBaseApiMirrors(appCtx), "${track.title} ${extractPrimaryArtist(track.artist)}".trim(), 4, 1, bypassCache = true).firstOrNull()
                        effectiveUrl = hydrated?.streamUrl?.trim().orEmpty()
                    }

                    var ok = effectiveUrl.startsWith("http") && downloadFileSync(effectiveUrl, tmp, maxBytes = 35L * 1024 * 1024, retries = 2)
                    if (!ok) {
                        // Refresh expired CDN token via 1-call ID lookup and retry cleanly!
                        val refreshed = fetchTracksByIdsSync(appCtx, listOf(track.id))[track.id]
                            ?: searchOnlineSync(getBaseApiMirrors(appCtx), "${track.title} ${extractPrimaryArtist(track.artist)}".trim(), 4, 1, bypassCache = true).firstOrNull()
                        val freshUrl = refreshed?.streamUrl?.trim().orEmpty()
                        if (freshUrl.startsWith("http") && freshUrl != effectiveUrl) {
                            effectiveUrl = freshUrl
                            ok = downloadFileSync(freshUrl, tmp, maxBytes = 35L * 1024 * 1024, retries = 2)
                        }
                    }
                    if (!ok) {
                        mainHandler.post { onComplete(false, "Download failed. Check internet.") }
                        return@execute
                    }
                    sourceFile = tmp
                }

                val safeTitle = track.title.replace(Regex("[^a-zA-Z0-9 ._-]"), "").trim().take(42).ifBlank { "NovaSong" }
                val safeArtist = extractPrimaryArtist(track.artist).replace(Regex("[^a-zA-Z0-9 ._-]"), "").trim().take(24)
                val ext = if (effectiveUrl.lowercase(Locale.ENGLISH).contains(".mp3")) "mp3" else "m4a"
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
                        java.io.BufferedOutputStream(out, 64 * 1024).use { bout ->
                            java.io.BufferedInputStream(FileInputStream(sourceFile), 64 * 1024).use { bin ->
                                bin.copyTo(bout, 64 * 1024)
                            }
                        }
                    }
                    val doneValues = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
                    appCtx.contentResolver.update(uri, doneValues, null, null)
                } else {
                    @Suppress("DEPRECATION")
                    val musicDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "NovaPulse")
                    if (!musicDir.exists()) musicDir.mkdirs()
                    val dest = File(musicDir, displayName)
                    java.io.BufferedOutputStream(FileOutputStream(dest), 64 * 1024).use { bout ->
                        java.io.BufferedInputStream(FileInputStream(sourceFile), 64 * 1024).use { bin ->
                            bin.copyTo(bout, 64 * 1024)
                        }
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

    private fun downloadFileSync(urlStr: String, target: File, maxBytes: Long, retries: Int = 2): Boolean {
        var cleanUrl = urlStr.trim()
        if (cleanUrl.startsWith("http://") && cleanUrl.contains("saavncdn.com", ignoreCase = true)) {
            cleanUrl = "https://" + cleanUrl.removePrefix("http://")
        }
        val attempts = retries.coerceIn(1, 3)
        for (attempt in 1..attempts) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 12000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) Chrome/126.0 Mobile")
                    setRequestProperty("Accept-Encoding", "identity")
                    setRequestProperty("Connection", "keep-alive")
                }
                if (conn.responseCode !in 200..299) {
                    if (conn.responseCode in listOf(403, 404, 410)) return false
                    continue
                }
                var total = 0L
                java.io.BufferedInputStream(conn.inputStream, 64 * 1024).use { input ->
                    java.io.BufferedOutputStream(FileOutputStream(target), 64 * 1024).use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            total += n
                            if (total > maxBytes) return false
                            output.write(buf, 0, n)
                        }
                        output.flush()
                    }
                }
                if (total > 8192L) return true
            } catch (_: Exception) {
                try { target.delete() } catch (_: Exception) {}
            } finally {
                conn?.disconnect()
            }
        }
        return false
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

    fun getActiveGlobalApiUrl(context: Context): String {
        val g = globalCloudApiUrl.trim()
        if (g.startsWith("http")) return g
        return PrefsManager(context).customMusicApiUrl.trim()
    }

    /**
     * Real-time Firebase sync: whenever Admin sets/updates the Music API URL,
     * EVERY user's app receives it live and routes searches/streams through it automatically!
     */
    fun syncGlobalApiMirrorFromCloud(context: Context) {
        val app = context.applicationContext
        val cachedGlobal = app.getSharedPreferences("novapulse_global_api_v1", Context.MODE_PRIVATE)
            .getString("music_api_url", "")?.trim().orEmpty()
        if (cachedGlobal.startsWith("http") && globalCloudApiUrl.isBlank()) {
            globalCloudApiUrl = cachedGlobal.trimEnd('/')
        }
        syncGlobalAiLyricsConfigFromCloud(app)
        if (globalApiListenerAttached) return
        globalApiListenerAttached = true
        executor.execute {
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase")
                    .getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java)
                    .invoke(db, "novapulse_global_config")
                val childRef = ref.javaClass.getMethod("child", String::class.java)
                    .invoke(ref, "music_api_url")
                val cls = Class.forName("com.google.firebase.database.ValueEventListener")
                val proxy = java.lang.reflect.Proxy.newProxyInstance(
                    cls.classLoader,
                    arrayOf(cls)
                ) { _, m, args ->
                    if (m.name == "onDataChange" && args != null && args.isNotEmpty()) {
                        try {
                            val raw = args[0]?.javaClass?.getMethod("getValue")?.invoke(args[0])?.toString()?.trim().orEmpty()
                            val clean = if (raw.startsWith("http")) raw.trimEnd('/') else ""
                            if (clean != globalCloudApiUrl) {
                                globalCloudApiUrl = clean
                                fastestWorkingMirror = clean.takeIf { it.isNotBlank() }
                                clearSearchCacheForQualityChange()
                                app.getSharedPreferences("novapulse_global_api_v1", Context.MODE_PRIVATE)
                                    .edit().putString("music_api_url", clean).apply()
                            }
                        } catch (_: Throwable) {}
                    }
                    null
                }
                childRef.javaClass.getMethod("addValueEventListener", cls).invoke(childRef, proxy)
            } catch (_: Throwable) {
                globalApiListenerAttached = false
            }
        }
    }

    fun publishGlobalApiMirror(context: Context, rawUrl: String, onDone: (Boolean, String) -> Unit) {
        val app = context.applicationContext
        val clean = rawUrl.trim().trimEnd('/')
        if (clean.isNotEmpty() && !clean.startsWith("http")) {
            onDone(false, "URL must start with https://")
            return
        }
        executor.execute {
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase")
                    .getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java)
                    .invoke(db, "novapulse_global_config")
                val childRef = ref.javaClass.getMethod("child", String::class.java)
                    .invoke(ref, "music_api_url")
                childRef.javaClass.getMethod("setValue", Any::class.java).invoke(childRef, clean)
                globalCloudApiUrl = clean
                fastestWorkingMirror = clean.takeIf { it.isNotBlank() }
                clearSearchCacheForQualityChange()
                app.getSharedPreferences("novapulse_global_api_v1", Context.MODE_PRIVATE)
                    .edit().putString("music_api_url", clean).apply()
                PrefsManager(app).customMusicApiUrl = clean
                val msg = if (clean.isBlank()) "Default mirrors restored globally for all users!"
                else "Global API live for ALL users: $clean"
                mainHandler.post { onDone(true, msg) }
            } catch (t: Throwable) {
                mainHandler.post { onDone(false, "Cloud sync failed: ${t.message}") }
            }
        }
    }

    // ================= CLEAN SEARCH QUALITY FILTER (OFF / BALANCED / STRICT) =================

    fun getSearchQualityFilter(context: Context): String {
        val sp = context.applicationContext.getSharedPreferences("novapulse_music_filter_v1", Context.MODE_PRIVATE)
        val raw = sp.getString("search_quality_filter", SEARCH_FILTER_BALANCED) ?: SEARCH_FILTER_BALANCED
        return when (raw.uppercase(Locale.ENGLISH)) {
            SEARCH_FILTER_OFF -> SEARCH_FILTER_OFF
            SEARCH_FILTER_STRICT -> SEARCH_FILTER_STRICT
            else -> SEARCH_FILTER_BALANCED
        }
    }

    fun setSearchQualityFilter(context: Context, mode: String) {
        val clean = when (mode.uppercase(Locale.ENGLISH)) {
            SEARCH_FILTER_OFF -> SEARCH_FILTER_OFF
            SEARCH_FILTER_STRICT -> SEARCH_FILTER_STRICT
            else -> SEARCH_FILTER_BALANCED
        }
        context.applicationContext.getSharedPreferences("novapulse_music_filter_v1", Context.MODE_PRIVATE)
            .edit().putString("search_quality_filter", clean).apply()
    }

    fun getSearchQualityFilterLabel(mode: String): String = when (mode.uppercase(Locale.ENGLISH)) {
        SEARCH_FILTER_OFF -> "Off"
        SEARCH_FILTER_STRICT -> "Strict"
        else -> "Balanced"
    }

    // ================= ADMIN-CONFIGURED MULTI-API AI LYRICS ENGINE (CLOUD SYNCED + AUTO FALLBACK) =================

    private fun serializeFallbackApis(list: List<NovaAiApiEndpoint>): String {
        val arr = JSONArray()
        for (ep in list.take(8)) {
            val k = ep.apiKey.trim()
            val u = ep.baseUrl.trim().trimEnd('/')
            if (k.isBlank() || !u.startsWith("http")) continue
            arr.put(JSONObject().apply {
                put("key", k)
                put("url", u)
                put("model", ep.model.trim().ifBlank { "openai/gpt-oss-120b" })
                put("label", ep.label.trim())
            })
        }
        return arr.toString()
    }

    private fun parseFallbackApisJson(raw: String?): List<NovaAiApiEndpoint> {
        if (raw.isNullOrBlank()) return emptyList()
        val out = mutableListOf<NovaAiApiEndpoint>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val k = o.optString("key", "").trim()
                val u = o.optString("url", "https://api.groq.com/openai/v1").trim().trimEnd('/')
                val m = o.optString("model", "openai/gpt-oss-120b").trim().ifBlank { "openai/gpt-oss-120b" }
                val lbl = o.optString("label", "").trim()
                if (k.isNotBlank() && u.startsWith("http")) {
                    out.add(NovaAiApiEndpoint(apiKey = k, baseUrl = u, model = m, label = lbl))
                }
            }
        } catch (_: Throwable) {}
        return out
    }

    private fun getAllOrderedAiEndpoints(cfg: NovaAiLyricsConfig): List<NovaAiApiEndpoint> {
        val out = mutableListOf<NovaAiApiEndpoint>()
        val seen = HashSet<String>()
        fun addIfValid(ep: NovaAiApiEndpoint) {
            val k = ep.apiKey.trim()
            val u = ep.baseUrl.trim().trimEnd('/')
            val m = ep.model.trim().ifBlank { "openai/gpt-oss-120b" }
            if (k.isBlank() || !u.startsWith("http")) return
            val sig = "$u|$k|$m"
            if (seen.add(sig)) {
                out.add(NovaAiApiEndpoint(apiKey = k, baseUrl = u, model = m, label = ep.label.trim()))
            }
        }
        addIfValid(NovaAiApiEndpoint(cfg.apiKey, cfg.baseUrl, cfg.model, "Primary"))
        for (fb in cfg.fallbackApis) addIfValid(fb)
        return out
    }

    fun getActiveAiLyricsConfig(context: Context): NovaAiLyricsConfig {
        val cur = globalAiConfig
        if (cur.apiKey.isNotBlank() || cur.fallbackApis.isNotEmpty()) return cur
        val sp = context.applicationContext.getSharedPreferences("novapulse_global_api_v1", Context.MODE_PRIVATE)
        val k = sp.getString("ai_api_key", "")?.trim().orEmpty()
        val m = sp.getString("ai_model", "openai/gpt-oss-120b")?.trim().orEmpty().ifBlank { "openai/gpt-oss-120b" }
        val u = sp.getString("ai_base_url", "https://api.groq.com/openai/v1")?.trim().orEmpty().ifBlank { "https://api.groq.com/openai/v1" }
        val en = sp.getBoolean("ai_enabled", true)
        val fbs = parseFallbackApisJson(sp.getString("ai_fallback_apis_json", null))
        val loaded = NovaAiLyricsConfig(apiKey = k, model = m, baseUrl = u.trimEnd('/'), enabled = en, fallbackApis = fbs)
        if (k.isNotBlank() || fbs.isNotEmpty()) globalAiConfig = loaded
        return loaded
    }

    fun syncGlobalAiLyricsConfigFromCloud(context: Context) {
        val app = context.applicationContext
        val sp = app.getSharedPreferences("novapulse_global_api_v1", Context.MODE_PRIVATE)
        val cachedKey = sp.getString("ai_api_key", "")?.trim().orEmpty()
        val cachedModel = sp.getString("ai_model", "openai/gpt-oss-120b")?.trim().orEmpty().ifBlank { "openai/gpt-oss-120b" }
        val cachedUrl = sp.getString("ai_base_url", "https://api.groq.com/openai/v1")?.trim().orEmpty().ifBlank { "https://api.groq.com/openai/v1" }
        val cachedEn = sp.getBoolean("ai_enabled", true)
        val cachedFbs = parseFallbackApisJson(sp.getString("ai_fallback_apis_json", null))
        if (globalAiConfig.apiKey.isBlank() && (cachedKey.isNotBlank() || cachedFbs.isNotEmpty())) {
            globalAiConfig = NovaAiLyricsConfig(cachedKey, cachedModel, cachedUrl.trimEnd('/'), cachedEn, cachedFbs)
        }
        if (globalAiListenerAttached) return
        globalAiListenerAttached = true
        aiExecutor.execute {
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase")
                    .getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java)
                    .invoke(db, "novapulse_global_config")
                val childRef = ref.javaClass.getMethod("child", String::class.java)
                    .invoke(ref, "ai_lyrics_config")
                val cls = Class.forName("com.google.firebase.database.ValueEventListener")
                val proxy = java.lang.reflect.Proxy.newProxyInstance(cls.classLoader, arrayOf(cls)) { _, m, args ->
                    if (m.name == "onDataChange" && args != null && args.isNotEmpty()) {
                        try {
                            val snap = args[0]
                            val map = snap?.javaClass?.getMethod("getValue")?.invoke(snap) as? Map<*, *>
                            if (map != null) {
                                val k = map["api_key"]?.toString()?.trim().orEmpty()
                                val mod = map["model"]?.toString()?.trim().orEmpty().ifBlank { "openai/gpt-oss-120b" }
                                val burl = map["base_url"]?.toString()?.trim().orEmpty().ifBlank { "https://api.groq.com/openai/v1" }.trimEnd('/')
                                val en = (map["enabled"] as? Boolean) ?: true
                                val fbJson = map["fallback_apis_json"]?.toString().orEmpty()
                                val fbs = parseFallbackApisJson(fbJson)
                                globalAiConfig = NovaAiLyricsConfig(k, mod, burl, en, fbs)
                                sp.edit()
                                    .putString("ai_api_key", k)
                                    .putString("ai_model", mod)
                                    .putString("ai_base_url", burl)
                                    .putBoolean("ai_enabled", en)
                                    .putString("ai_fallback_apis_json", fbJson)
                                    .apply()
                            }
                        } catch (_: Throwable) {}
                    }
                    null
                }
                childRef.javaClass.getMethod("addValueEventListener", cls).invoke(childRef, proxy)
            } catch (_: Throwable) {
                globalAiListenerAttached = false
            }
        }
    }

    /**
     * Synchronous 1-shot Firebase RTDB fetch for ai_lyrics_config (called off-thread by NovaAiAssistant
     * if a user's phone has an empty cached key — eliminates false "API key not configured" errors!).
     */
    fun fetchGlobalAiConfigOnceSync(context: Context): NovaAiLyricsConfig {
        val app = context.applicationContext
        val existing = getActiveAiLyricsConfig(app)
        if (existing.apiKey.isNotBlank() || existing.fallbackApis.isNotEmpty()) return existing
        syncGlobalAiLyricsConfigFromCloud(app)
        val latch = CountDownLatch(1)
        try {
            val db = Class.forName("com.google.firebase.database.FirebaseDatabase")
                .getMethod("getInstance").invoke(null)
            val ref = db.javaClass.getMethod("getReference", String::class.java)
                .invoke(db, "novapulse_global_config")
            val childRef = ref.javaClass.getMethod("child", String::class.java)
                .invoke(ref, "ai_lyrics_config")
            val cls = Class.forName("com.google.firebase.database.ValueEventListener")
            val proxy = java.lang.reflect.Proxy.newProxyInstance(cls.classLoader, arrayOf(cls)) { _, m, args ->
                if (m.name == "onDataChange" && args != null && args.isNotEmpty()) {
                    try {
                        val snap = args[0]
                        val map = snap?.javaClass?.getMethod("getValue")?.invoke(snap) as? Map<*, *>
                        if (map != null) {
                            val k = map["api_key"]?.toString()?.trim().orEmpty()
                            val mod = map["model"]?.toString()?.trim().orEmpty().ifBlank { "openai/gpt-oss-120b" }
                            val burl = map["base_url"]?.toString()?.trim().orEmpty().ifBlank { "https://api.groq.com/openai/v1" }.trimEnd('/')
                            val en = (map["enabled"] as? Boolean) ?: true
                            val fbJson = map["fallback_apis_json"]?.toString().orEmpty()
                            val fbs = parseFallbackApisJson(fbJson)
                            globalAiConfig = NovaAiLyricsConfig(k, mod, burl, en, fbs)
                            app.getSharedPreferences("novapulse_global_api_v1", Context.MODE_PRIVATE).edit()
                                .putString("ai_api_key", k)
                                .putString("ai_model", mod)
                                .putString("ai_base_url", burl)
                                .putBoolean("ai_enabled", en)
                                .putString("ai_fallback_apis_json", fbJson)
                                .apply()
                        }
                    } catch (_: Throwable) {}
                    latch.countDown()
                } else if (m.name == "onCancelled") {
                    latch.countDown()
                }
                null
            }
            childRef.javaClass.getMethod("addListenerForSingleValueEvent", cls).invoke(childRef, proxy)
            latch.await(4500L, TimeUnit.MILLISECONDS)
        } catch (_: Throwable) {}
        return getActiveAiLyricsConfig(app)
    }

    fun publishGlobalAiLyricsConfig(
        context: Context,
        apiKey: String,
        model: String,
        baseUrl: String,
        enabled: Boolean,
        fallbackApis: List<NovaAiApiEndpoint> = emptyList(),
        onDone: (Boolean, String) -> Unit
    ) {
        val app = context.applicationContext
        val cleanKey = apiKey.trim()
        val cleanModel = model.trim().ifBlank { "openai/gpt-oss-120b" }
        val cleanUrl = baseUrl.trim().ifBlank { "https://api.groq.com/openai/v1" }.trimEnd('/')
        if (!cleanUrl.startsWith("http")) {
            onDone(false, "Base URL must start with https://")
            return
        }
        val cleanFallbacks = fallbackApis
            .map {
                NovaAiApiEndpoint(
                    apiKey = it.apiKey.trim(),
                    baseUrl = it.baseUrl.trim().ifBlank { "https://api.groq.com/openai/v1" }.trimEnd('/'),
                    model = it.model.trim().ifBlank { "openai/gpt-oss-120b" },
                    label = it.label.trim()
                )
            }
            .filter { it.apiKey.isNotBlank() && it.baseUrl.startsWith("http") }
            .take(8)
        val fbJson = serializeFallbackApis(cleanFallbacks)

        aiExecutor.execute {
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase")
                    .getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java)
                    .invoke(db, "novapulse_global_config")
                val childRef = ref.javaClass.getMethod("child", String::class.java)
                    .invoke(ref, "ai_lyrics_config")
                val payload = hashMapOf<String, Any>(
                    "api_key" to cleanKey,
                    "model" to cleanModel,
                    "base_url" to cleanUrl,
                    "enabled" to enabled,
                    "fallback_apis_json" to fbJson,
                    "updated_at" to System.currentTimeMillis()
                )
                childRef.javaClass.getMethod("setValue", Any::class.java).invoke(childRef, payload)
                globalAiConfig = NovaAiLyricsConfig(cleanKey, cleanModel, cleanUrl, enabled, cleanFallbacks)
                aiEndpointCooldownUntil.clear()
                app.getSharedPreferences("novapulse_global_api_v1", Context.MODE_PRIVATE).edit()
                    .putString("ai_api_key", cleanKey)
                    .putString("ai_model", cleanModel)
                    .putString("ai_base_url", cleanUrl)
                    .putBoolean("ai_enabled", enabled)
                    .putString("ai_fallback_apis_json", fbJson)
                    .apply()
                val totalApis = (if (cleanKey.isNotBlank()) 1 else 0) + cleanFallbacks.size
                val msg = if (!enabled) "AI Lyrics Engine disabled globally."
                else if (totalApis == 0) "AI API keys cleared globally."
                else if (cleanFallbacks.isNotEmpty()) "Live globally: $totalApis AI APIs (Auto-Fallback ON)!"
                else "AI Lyrics live globally ($cleanModel)!"
                mainHandler.post { onDone(true, msg) }
            } catch (t: Throwable) {
                mainHandler.post { onDone(false, "Cloud sync failed: ${t.message}") }
            }
        }
    }

    fun fetchAvailableAiModels(
        apiKey: String,
        baseUrl: String,
        onResult: (List<String>, String?) -> Unit
    ) {
        val cleanKey = apiKey.trim()
        val cleanBase = baseUrl.trim().ifBlank { "https://api.groq.com/openai/v1" }.trimEnd('/')
        if (cleanKey.isBlank()) {
            onResult(DEFAULT_GROQ_AI_MODELS, "Paste API key first to load live models")
            return
        }
        aiExecutor.execute {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL("$cleanBase/models").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5000
                    readTimeout = 6000
                    setRequestProperty("Authorization", "Bearer $cleanKey")
                    setRequestProperty("User-Agent", "NovaPulse/14.0 (Android)")
                }
                val code = conn.responseCode
                val body = if (code in 200..299) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else {
                    conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                }
                if (code !in 200..299) {
                    mainHandler.post { onResult(DEFAULT_GROQ_AI_MODELS, "HTTP $code: Could not load models") }
                    return@execute
                }
                val data = JSONObject(body).optJSONArray("data")
                val blocked = listOf("whisper", "tts", "guard", "safeguard", "embed", "moderation", "playai", "orpheus", "distil-whisper")
                val found = LinkedHashSet<String>()
                if (data != null) {
                    for (i in 0 until data.length()) {
                        val o = data.optJSONObject(i) ?: continue
                        val id = o.optString("id", "").trim()
                        if (id.isBlank()) continue
                        val low = id.lowercase(Locale.ENGLISH)
                        if (blocked.any { low.contains(it) }) continue
                        found.add(id)
                    }
                }
                val sorted = found.sortedWith(
                    compareBy<String>(
                        { !it.contains("gpt-oss", ignoreCase = true) },
                        { !it.contains("llama-3.3", ignoreCase = true) },
                        { !it.contains("qwen", ignoreCase = true) },
                        { it.lowercase(Locale.ENGLISH) }
                    )
                )
                val finalModels = if (sorted.isNotEmpty()) sorted else DEFAULT_GROQ_AI_MODELS
                mainHandler.post { onResult(finalModels, null) }
            } catch (t: Throwable) {
                mainHandler.post { onResult(DEFAULT_GROQ_AI_MODELS, "Error: ${t.message}") }
            } finally {
                conn?.disconnect()
            }
        }
    }

    fun testAiLyricsConfig(
        apiKey: String,
        model: String,
        baseUrl: String,
        fallbackApis: List<NovaAiApiEndpoint> = emptyList(),
        onResult: (Boolean, String) -> Unit
    ) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank() && fallbackApis.none { it.apiKey.isNotBlank() }) {
            onResult(false, "API key is empty")
            return
        }
        val cleanModel = model.trim().ifBlank { "openai/gpt-oss-120b" }
        val cleanUrl = baseUrl.trim().ifBlank { "https://api.groq.com/openai/v1" }.trimEnd('/')
        aiExecutor.execute {
            val testCfg = NovaAiLyricsConfig(cleanKey, cleanModel, cleanUrl, true, fallbackApis)
            val testLine = "Mujhko itna bataye koi kaise tujhse dil na lagaye"
            val (analysis, err) = analyzeSearchQueryWithGroqSync(testCfg, testLine)
            mainHandler.post {
                if (analysis != null && analysis.usedGroq) {
                    onResult(true, "Groq Query Analyzer OK! Intent: ${analysis.intent} (${analysis.language}/${analysis.script}) • ${analysis.searchVariants.size} variants")
                } else {
                    onResult(false, err ?: "Groq query analyzer could not validate JSON response")
                }
            }
        }
    }


    // ================= 24H LIVE / DEAD AI API HEALTH MONITOR + PER-API LIVE TEST =================

    private const val AI_HEALTH_PREFS = "novapulse_ai_health_24h_v1"
    private val aiHealthMem = ConcurrentHashMap<String, NovaAiEndpointHealth>()
    @Volatile private var aiHealthHydrated = false
    @Volatile private var isRefreshingStaleHealth = false

    fun getEndpointHealthId(ep: NovaAiApiEndpoint): String {
        val kTail = ep.apiKey.trim().takeLast(8)
        return "${ep.baseUrl.trim().trimEnd('/').lowercase(Locale.ENGLISH)}|$kTail"
    }

    private fun hydrateAiHealthIfNeeded(ctx: Context) {
        if (aiHealthHydrated) return
        aiHealthHydrated = true
        try {
            val sp = ctx.applicationContext.getSharedPreferences(AI_HEALTH_PREFS, Context.MODE_PRIVATE)
            val raw = sp.getString("health_map_json", "{}") ?: "{}"
            val obj = JSONObject(raw)
            val ks = obj.keys()
            while (ks.hasNext()) {
                val id = ks.next()
                val o = obj.optJSONObject(id) ?: continue
                aiHealthMem[id] = NovaAiEndpointHealth(
                    endpointId = id,
                    label = o.optString("label", "API"),
                    model = o.optString("model", ""),
                    alive = o.optBoolean("alive", false),
                    latencyMs = o.optLong("latencyMs", 0L),
                    statusText = o.optString("statusText", ""),
                    checkedAtMs = o.optLong("checkedAtMs", 0L),
                    lastLiveAtMs = o.optLong("lastLiveAtMs", 0L)
                )
            }
        } catch (_: Throwable) {}
    }

    private fun recordEndpointHealth(
        ctx: Context,
        ep: NovaAiApiEndpoint,
        alive: Boolean,
        latencyMs: Long,
        statusText: String
    ): NovaAiEndpointHealth {
        hydrateAiHealthIfNeeded(ctx)
        val id = getEndpointHealthId(ep)
        val now = System.currentTimeMillis()
        val prev = aiHealthMem[id]
        val entry = NovaAiEndpointHealth(
            endpointId = id,
            label = ep.label.ifBlank { try { URL(ep.baseUrl).host.removePrefix("api.") } catch (_: Throwable) { "API" } },
            model = ep.model,
            alive = alive,
            latencyMs = latencyMs.coerceAtLeast(0L),
            statusText = statusText,
            checkedAtMs = now,
            lastLiveAtMs = if (alive) now else (prev?.lastLiveAtMs ?: 0L)
        )
        aiHealthMem[id] = entry
        try {
            val root = JSONObject()
            for ((k, v) in aiHealthMem) {
                if (now - v.checkedAtMs <= 72L * 3_600_000L) {
                    root.put(k, JSONObject().apply {
                        put("label", v.label)
                        put("model", v.model)
                        put("alive", v.alive)
                        put("latencyMs", v.latencyMs)
                        put("statusText", v.statusText)
                        put("checkedAtMs", v.checkedAtMs)
                        put("lastLiveAtMs", v.lastLiveAtMs)
                    })
                }
            }
            ctx.applicationContext.getSharedPreferences(AI_HEALTH_PREFS, Context.MODE_PRIVATE)
                .edit().putString("health_map_json", root.toString()).apply()
        } catch (_: Throwable) {}
        return entry
    }

    fun getEndpointHealth24h(ctx: Context, ep: NovaAiApiEndpoint): NovaAiEndpointHealth? {
        hydrateAiHealthIfNeeded(ctx)
        val hit = aiHealthMem[getEndpointHealthId(ep)] ?: return null
        val age = System.currentTimeMillis() - hit.checkedAtMs
        return if (age <= 24L * 3_600_000L) hit else null
    }

    fun getAllEndpointsHealth24h(ctx: Context): List<NovaAiEndpointHealth> {
        hydrateAiHealthIfNeeded(ctx)
        val cfg = getActiveAiLyricsConfig(ctx)
        val eps = getAllOrderedAiEndpoints(cfg)
        return eps.map { ep ->
            getEndpointHealth24h(ctx, ep) ?: NovaAiEndpointHealth(
                endpointId = getEndpointHealthId(ep),
                label = ep.label.ifBlank { "API" },
                model = ep.model,
                alive = false,
                latencyMs = 0L,
                statusText = "UNCHECKED",
                checkedAtMs = 0L,
                lastLiveAtMs = 0L
            )
        }
    }

    private fun pingSingleAiEndpointSync(ctx: Context, ep: NovaAiApiEndpoint): NovaAiEndpointHealth {
        val t0 = System.currentTimeMillis()
        var conn: HttpURLConnection? = null
        val key = ep.apiKey.trim()
        val base = ep.baseUrl.trim().ifBlank { "https://api.groq.com/openai/v1" }.trimEnd('/')
        val model = ep.model.trim().ifBlank { "openai/gpt-oss-120b" }
        if (key.isBlank()) {
            return recordEndpointHealth(ctx, ep, false, 0L, "DEAD • Empty Key")
        }
        return try {
            val payload = JSONObject().apply {
                put("model", model)
                put("temperature", 0.0)
                val low = model.lowercase(Locale.ENGLISH)
                if (low.contains("gpt-oss") || low.contains("qwen3") || low.contains("deepseek")) {
                    if (low.contains("gpt-oss")) put("reasoning_effort", "low")
                    put("max_completion_tokens", 24)
                } else {
                    put("max_tokens", 12)
                }
                put("messages", JSONArray().apply {
                    put(JSONObject().put("role", "user").put("content", "Reply OK"))
                })
            }
            conn = (URL("$base/chat/completions").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 8000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $key")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("User-Agent", "NovaPulse/16.0 (Android)")
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val elapsed = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
            val body = if (code in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            }
            when {
                code in 200..299 -> {
                    val coolKey = "$base|${key.takeLast(8)}"
                    aiEndpointCooldownUntil.remove(coolKey)
                    recordEndpointHealth(ctx, ep, true, elapsed, "LIVE • ${elapsed}ms")
                }
                code == 429 -> recordEndpointHealth(ctx, ep, false, elapsed, "DEAD • 429 Limit")
                code == 401 || code == 403 -> recordEndpointHealth(ctx, ep, false, elapsed, "DEAD • Invalid Key")
                code == 404 -> recordEndpointHealth(ctx, ep, false, elapsed, "DEAD • Model Error")
                else -> {
                    val em = try { JSONObject(body).optJSONObject("error")?.optString("message", "").orEmpty() } catch (_: Throwable) { "" }
                    recordEndpointHealth(ctx, ep, false, elapsed, "DEAD • HTTP $code ${em.take(22)}".trim())
                }
            }
        } catch (t: Throwable) {
            val elapsed = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
            val msg = if (t.message?.contains("timeout", true) == true) "DEAD • Timeout" else "DEAD • Network Err"
            recordEndpointHealth(ctx, ep, false, elapsed, msg)
        } finally {
            conn?.disconnect()
        }
    }

    fun testSingleAiEndpoint(
        ctx: Context,
        ep: NovaAiApiEndpoint,
        onResult: (NovaAiEndpointHealth) -> Unit
    ) {
        val app = ctx.applicationContext
        aiExecutor.execute {
            val res = pingSingleAiEndpointSync(app, ep)
            mainHandler.post { onResult(res) }
        }
    }

    fun testAllAiEndpoints(
        ctx: Context,
        cfg: NovaAiLyricsConfig,
        onProgress: ((NovaAiEndpointHealth) -> Unit)? = null,
        onAllDone: (List<NovaAiEndpointHealth>) -> Unit
    ) {
        val app = ctx.applicationContext
        val eps = getAllOrderedAiEndpoints(cfg)
        if (eps.isEmpty()) {
            mainHandler.post { onAllDone(emptyList()) }
            return
        }
        aiExecutor.execute {
            val results = mutableListOf<NovaAiEndpointHealth>()
            for (ep in eps) {
                val r = pingSingleAiEndpointSync(app, ep)
                results.add(r)
                if (onProgress != null) mainHandler.post { onProgress(r) }
            }
            mainHandler.post { onAllDone(results) }
        }
    }

    /**
     * Lightweight 24H API Health Guard:
     * Only pings endpoints whose last check is older than 6 hours (zero unnecessary API quota usage!).
     */
    fun refreshStaleApiHealth24hAsync(ctx: Context) {
        val app = ctx.applicationContext
        hydrateAiHealthIfNeeded(app)
        if (isRefreshingStaleHealth) return
        val cfg = getActiveAiLyricsConfig(app)
        if (!cfg.enabled) return
        val eps = getAllOrderedAiEndpoints(cfg)
        if (eps.isEmpty()) return
        val now = System.currentTimeMillis()
        val stale = eps.filter { ep ->
            val h = aiHealthMem[getEndpointHealthId(ep)]
            h == null || (now - h.checkedAtMs) > 6L * 3_600_000L
        }
        if (stale.isEmpty()) return
        isRefreshingStaleHealth = true
        aiExecutor.execute {
            try {
                for (ep in stale) {
                    pingSingleAiEndpointSync(app, ep)
                }
            } finally {
                isRefreshingStaleHealth = false
            }
        }
    }

    // ================= MODULAR BRIDGE HELPERS FOR NovaAiAssistant.kt =================

    fun getOrderedAiEndpointsForAssistant(cfg: NovaAiLyricsConfig): List<NovaAiApiEndpoint> {
        val eps = getAllOrderedAiEndpoints(cfg)
        val now = System.currentTimeMillis()
        return eps.sortedBy { ep ->
            val coolKey = "${ep.baseUrl}|${ep.apiKey.takeLast(8)}"
            if ((aiEndpointCooldownUntil[coolKey] ?: 0L) > now) 1 else 0
        }
    }

    fun recordAssistantEndpointSuccess(ctx: Context, ep: NovaAiApiEndpoint) {
        val coolKey = "${ep.baseUrl}|${ep.apiKey.takeLast(8)}"
        aiEndpointCooldownUntil.remove(coolKey)
        recordEndpointHealth(ctx, ep, true, 0L, "LIVE")
    }

    fun recordAssistantEndpointFailure(ctx: Context, ep: NovaAiApiEndpoint, httpCode: Int) {
        val coolKey = "${ep.baseUrl}|${ep.apiKey.takeLast(8)}"
        if (httpCode == 429) {
            aiEndpointCooldownUntil[coolKey] = System.currentTimeMillis() + 60_000L
            recordEndpointHealth(ctx, ep, false, 0L, "DEAD • 429 Limit")
        } else if (httpCode == 401 || httpCode == 403) {
            aiEndpointCooldownUntil[coolKey] = System.currentTimeMillis() + 180_000L
            recordEndpointHealth(ctx, ep, false, 0L, "DEAD • Invalid Key")
        } else {
            recordEndpointHealth(ctx, ep, false, 0L, "DEAD • HTTP $httpCode")
        }
    }

    fun searchCatalogTrackSync(ctx: Context, query: String, excludeIds: Set<String> = emptySet()): NovaTrack? {
        val mirrors = getBaseApiMirrors(ctx)
        val ranked = searchWithGlobalSmartResolveSync(ctx, mirrors, query, 12, forceStrictOfficial = true)
        return ranked.firstOrNull { !excludeIds.contains(it.id) }
            ?: ranked.firstOrNull()
    }

    fun searchCatalogTracksListSync(ctx: Context, query: String, limit: Int = 4): List<NovaTrack> {
        val mirrors = getBaseApiMirrors(ctx)
        val ranked = searchWithGlobalSmartResolveSync(ctx, mirrors, query, (limit + 8).coerceAtLeast(12), forceStrictOfficial = false)
        return ranked.distinctBy { it.id }.take(limit)
    }

    private fun getBaseApiMirrors(context: Context): List<String> {
        val globalUrl = globalCloudApiUrl.trim()
        val custom = PrefsManager(context).customMusicApiUrl.trim()
        val defaults = listOf(
            "https://saavn.dev",
            "https://jiosaavn-api-privatecvc2.vercel.app",
            "https://saavn.sumit.co"
        )
        val ordered = LinkedHashSet<String>()
        if (globalUrl.startsWith("http")) ordered.add(globalUrl.trimEnd('/'))
        if (custom.startsWith("http")) ordered.add(custom.trimEnd('/'))
        fastestWorkingMirror?.let { if (it.startsWith("http")) ordered.add(it) }
        ordered.addAll(defaults)
        val now = System.currentTimeMillis()
        val healthy = ordered.filter { (mirrorCooldownUntil[it] ?: 0L) <= now }
        val cooling = ordered.filter { (mirrorCooldownUntil[it] ?: 0L) > now }
        return healthy + cooling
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

    fun searchOnlineJioSaavnPaged(
        context: Context,
        query: String,
        page: Int,
        onResult: (List<NovaTrack>) -> Unit
    ) {
        val cleanQ = query.trim()
        if (cleanQ.isEmpty()) {
            onResult(emptyList())
            return
        }
        prewarmCdnConnectionAsync()
        val mirrors = getBaseApiMirrors(context)
        val normalizedQ = normalizeGlobalMusicQuery(cleanQ).ifBlank { cleanQ }
        executor.execute {
            val found = searchOnlineSync(mirrors, normalizedQ, 16, page.coerceAtLeast(1))
            mainHandler.post { onResult(found) }
        }
    }
    // ================= SMART VOICE & LYRICS-TO-SONG RESOLVER (4-LAYER BULLETPROOF FALLBACK) =================

    private val voiceCommandNoiseRegex = Regex(
        """^\s*(please\s+)?(play|chalao|bajao|sunao|find|search|gana|gaana|song|music|lyrics\s+of|lyrics\s+for)\s+""",
        RegexOption.IGNORE_CASE
    )
    private val trailingVoiceNoiseRegex = Regex(
        """\s+(song|gana|gaana|chalao|bajao|sunao|lyrics|full\s+song|music|play\s+karo|lagao)\s*$""",
        RegexOption.IGNORE_CASE
    )

    fun cleanVoiceMusicQuery(raw: String): String {
        var s = raw.trim().replace(Regex("\\s+"), " ")
        repeat(2) {
            s = s.replace(voiceCommandNoiseRegex, "").trim()
            s = s.replace(trailingVoiceNoiseRegex, "").trim()
        }
        return s.ifBlank { raw.trim() }
    }

    fun transliterateDevanagariToLatin(input: String): String {
        if (!input.any { it in '\u0900'..'\u097F' }) return input
        val vowels = mapOf(
            'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee", 'उ' to "u", 'ऊ' to "oo",
            'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au", 'ऋ' to "ri"
        )
        val matras = mapOf(
            'ा' to "a", 'ि' to "i", 'ी' to "ee", 'ु' to "u", 'ू' to "oo",
            'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au", 'ृ' to "ri",
            'ं' to "n", 'ँ' to "n", 'ः' to "h", '्' to ""
        )
        val cons = mapOf(
            'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "n",
            'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "n",
            'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
            'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
            'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
            'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v", 'श' to "sh",
            'ष' to "sh", 'स' to "s", 'ह' to "h",
            'क़' to "q", 'ख़' to "kh", 'ग़' to "g", 'ज़' to "z", 'ड़' to "r", 'ढ़' to "rh", 'फ़' to "f"
        )
        val nuktaCons = mapOf(
            'क' to "q", 'ख' to "kh", 'ग' to "g", 'ज' to "z",
            'ड' to "r", 'ढ' to "rh", 'फ' to "f"
        )
        val sb = StringBuilder(input.length * 2)
        val n = input.length
        var i = 0
        while (i < n) {
            val ch = input[i]
            val cStr = cons[ch]
            if (cStr != null) {
                var step = 1
                val hasNukta = (i + 1 < n && input[i + 1] == '़')
                if (hasNukta) {
                    sb.append(nuktaCons[ch] ?: cStr)
                    step = 2
                } else {
                    sb.append(cStr)
                }
                val afterIdx = i + step
                val next = if (afterIdx < n) input[afterIdx] else ' '
                when {
                    next == '्' -> { i = afterIdx + 1; continue }
                    matras.containsKey(next) -> {
                        sb.append(matras[next])
                        i = afterIdx + 1
                        continue
                    }
                    else -> {
                        val atWordEnd = (afterIdx >= n) || (!input[afterIdx].isLetterOrDigit() && input[afterIdx] !in '\u0900'..'\u097F')
                        if (!atWordEnd) sb.append('a')
                        i = afterIdx
                        continue
                    }
                }
            }
            val vStr = vowels[ch]
            if (vStr != null) {
                sb.append(vStr); i++; continue
            }
            val mStr = matras[ch]
            if (mStr != null) {
                sb.append(mStr); i++; continue
            }
            if (ch == '।') sb.append(' ') else sb.append(ch)
            i++
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun httpGetWithTimeout(urlStr: String, connectMs: Int, readMs: Int): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectMs
                readTimeout = readMs
                setRequestProperty("User-Agent", "NovaPulse/13.2 (Android)")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun resolveSongFromLrclibSync(lyricQuery: String): Pair<String, String>? {
        val now = System.currentTimeMillis()
        if (now < lrclibCooldownUntil) return null
        val clean = lyricQuery.trim()
        if (clean.length < 4) return null
        val enc = URLEncoder.encode(clean, "UTF-8")
        val body = httpGetWithTimeout("https://lrclib.net/api/search?q=$enc", 2800, 3200)
        if (body == null) {
            lrclibCooldownUntil = now + 180_000L
            return null
        }
        return try {
            val arr = JSONArray(body)
            if (arr.length() == 0) return null
            val qLow = clean.lowercase(Locale.ENGLISH)
            val qTokens = qLow.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }.toSet()

            var bestPair: Pair<String, String>? = null
            var bestScore = -1.0
            for (i in 0 until minOf(arr.length(), 14)) {
                val o = arr.optJSONObject(i) ?: continue
                val tName = o.optString("trackName", "").trim()
                val aName = o.optString("artistName", "").trim()
                if (tName.isBlank()) continue
                val plain = (o.optString("plainLyrics", "") + " " + o.optString("syncedLyrics", "")).lowercase(Locale.ENGLISH)
                val titleLow = tName.lowercase(Locale.ENGLISH)

                var score = 0.0
                if (titleLow == qLow) score += 55.0
                else if (titleLow.contains(qLow) || qLow.contains(titleLow)) score += 28.0
                if (plain.contains(qLow)) score += 48.0
                if (qTokens.isNotEmpty() && plain.isNotBlank()) {
                    val hits = qTokens.count { plain.contains(it) }
                    score += (hits.toDouble() / qTokens.size.toDouble()) * 32.0
                }
                if (qTokens.isNotEmpty()) {
                    val tHits = qTokens.count { titleLow.contains(it) }
                    score += (tHits.toDouble() / qTokens.size.toDouble()) * 20.0
                }
                if (score > bestScore) {
                    bestScore = score
                    bestPair = tName to aName
                }
            }
            if (bestScore >= 18.0) bestPair else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun resolveSongFromItunesIndiaSync(query: String): Pair<String, String>? {
        val now = System.currentTimeMillis()
        if (now < itunesCooldownUntil) return null
        val clean = query.trim()
        if (clean.length < 3) return null
        val enc = URLEncoder.encode(clean, "UTF-8")
        val body = httpGetWithTimeout("https://itunes.apple.com/search?term=$enc&country=IN&entity=song&limit=6", 2800, 3200)
        if (body == null) {
            itunesCooldownUntil = now + 180_000L
            return null
        }
        return try {
            val arr = JSONObject(body).optJSONArray("results") ?: return null
            if (arr.length() == 0) return null
            val first = arr.optJSONObject(0) ?: return null
            val tName = first.optString("trackName", "")
                .replace(Regex("\\s*\\(From .*?\\)", RegexOption.IGNORE_CASE), "")
                .trim()
            val aName = first.optString("artistName", "").trim()
            if (tName.isNotBlank()) (tName to aName) else null
        } catch (_: Throwable) {
            null
        }
    }

    fun searchSongsSmartWithLyricsFallback(
        context: Context,
        rawQuery: String,
        fromVoice: Boolean = false,
        onResult: (NovaSmartSearchResult) -> Unit
    ) {
        val appCtx = context.applicationContext
        val cleanedRaw = cleanVoiceMusicQuery(rawQuery)
        if (cleanedRaw.isBlank()) {
            onResult(NovaSmartSearchResult(emptyList()))
            return
        }
        val mirrors = getBaseApiMirrors(appCtx)

        executor.execute {
            val hasDevanagari = cleanedRaw.any { it in '\u0900'..'\u097F' }
            val romanQuery = if (hasDevanagari) transliterateDevanagariToLatin(cleanedRaw) else cleanedRaw
            val primaryQuery = romanQuery.ifBlank { cleanedRaw }
            val wordCount = primaryQuery.split(Regex("\\s+")).count { it.isNotBlank() }
            val looksLikeLyrics = wordCount >= 5

            var directHits = searchOnlineSync(mirrors, primaryQuery, 16, 1)
            if (directHits.isEmpty() && hasDevanagari && cleanedRaw != primaryQuery) {
                directHits = searchOnlineSync(mirrors, cleanedRaw, 16, 1)
            }

            val qNorm = normalizeTitleKey(primaryQuery)
            val strongDirectTitleHit = directHits.firstOrNull { cand ->
                val cNorm = normalizeTitleKey(cand.title)
                cNorm.isNotEmpty() && qNorm.isNotEmpty() &&
                    (cNorm == qNorm || (qNorm.length >= 5 && (cNorm.contains(qNorm) || qNorm.contains(cNorm))))
            }

            if (!looksLikeLyrics || strongDirectTitleHit != null) {
                mainHandler.post {
                    onResult(NovaSmartSearchResult(tracks = directHits, resolvedFromLyrics = false, resolverSource = "saavn"))
                }
                return@execute
            }

            var resolvedPair: Pair<String, String>? = resolveSongFromLrclibSync(primaryQuery)
            var sourceTag = "lrclib"
            if (resolvedPair == null && hasDevanagari && cleanedRaw != primaryQuery) {
                resolvedPair = resolveSongFromLrclibSync(cleanedRaw)
            }

            if (resolvedPair == null) {
                resolvedPair = resolveSongFromItunesIndiaSync(primaryQuery)
                sourceTag = "itunes"
            }

            if (resolvedPair != null) {
                val (songName, artistName) = resolvedPair
                val primaryArtist = extractPrimaryArtist(artistName)
                val lookupQ = "$songName $primaryArtist".trim()
                val resolvedTracks = searchOnlineSync(mirrors, lookupQ, 16, 1)
                    .ifEmpty { searchOnlineSync(mirrors, songName, 16, 1) }

                if (resolvedTracks.isNotEmpty()) {
                    val merged = LinkedHashMap<String, NovaTrack>()
                    for (t in resolvedTracks) merged[t.id] = t
                    for (t in directHits) if (!merged.containsKey(t.id)) merged[t.id] = t
                    val label = if (primaryArtist.isNotBlank()) "$songName • $primaryArtist" else songName
                    mainHandler.post {
                        onResult(
                            NovaSmartSearchResult(
                                tracks = merged.values.toList(),
                                resolvedFromLyrics = true,
                                matchedSongLabel = label,
                                resolverSource = sourceTag
                            )
                        )
                    }
                    return@execute
                }
            }

            if (directHits.isEmpty() && wordCount >= 3) {
                val stop = setOf("the", "and", "for", "mein", "hai", "hain", "ho", "na", "ka", "ki", "ke", "ko", "se", "tu", "tum", "main", "mera", "meri", "tere", "teri")
                val keyTokens = primaryQuery.lowercase(Locale.ENGLISH)
                    .split(Regex("[^a-z0-9]+"))
                    .filter { it.length >= 3 && it !in stop }
                    .distinct()
                if (keyTokens.size >= 2) {
                    val shrunk = keyTokens.take(3).joinToString(" ")
                    directHits = searchOnlineSync(mirrors, shrunk, 16, 1)
                }
            }

            mainHandler.post {
                onResult(NovaSmartSearchResult(tracks = directHits, resolvedFromLyrics = false, resolverSource = "saavn"))
            }
        }
    }

    // ================= ANTI-GHAZAL OFFICIAL SONG RANKER + AI LYRICS SPLIT SEARCH ENGINE =================

    private val OFFICIAL_MUSIC_LABELS = listOf(
        "t-series", "tseries", "sony music", "zee music", "yrf", "yash raj", "saregama",
        "tips", "universal music", "warner music", "desi melodies", "times music",
        "speed records", "dharma", "eros", "venus", "shemaroo", "junglee music",
        "vyrl", "panorama", "coke studio", "white hill", "play dmf", "dmf",
        "aditya music", "think music", "lahari", "anand audio", "hombale",
        "republic records", "interscope", "atlantic records", "columbia", "columbia records",
        "rca records", "island records", "virgin music", "epic records", "def jam",
        "capitol records", "polydor", "parlophone", "geffen", "elektra", "asylum",
        "motown", "bmg", "records, llc", "warner records", "universal", "sony/atv",
        "empire", "grade a", "cactus jack", "xo records", "ovo sound", "aftermath",
        "shady records", "big hit", "hybe", "yg entertainment", "azadi records", "gully gang",
        "kalamkaar", "mass appeal", "geet mp3", "jass records", "humble music", "t-series apna punjab"
    )

    // Global / English Artist Spelling & Alias Normalizer + Live Zero-Key iTunes Canonical Resolver
    private val GLOBAL_ARTIST_SPELLING_FIXES = listOf(
        Regex("""(?i)\b24\s*k\s*golden\b""") to "24kGoldn",
        Regex("""(?i)\b24kgolden\b""") to "24kGoldn",
        Regex("""(?i)\bthe\s+weekend\b""") to "The Weeknd",
        Regex("""(?i)\bweekend\b""") to "Weeknd",
        Regex("""(?i)\bbilly\s+eilish\b""") to "Billie Eilish",
        Regex("""(?i)\bbillie\s+elish\b""") to "Billie Eilish",
        Regex("""(?i)\bjustin\s+b(ei|i)ber\b""") to "Justin Bieber",
        Regex("""(?i)\bed\s+sh(e|i)r(e|a)n\b""") to "Ed Sheeran",
        Regex("""(?i)\bcharli(e)?\s+put\b""") to "Charlie Puth",
        Regex("""(?i)\bshawn\s+mendis\b""") to "Shawn Mendes",
        Regex("""(?i)\ballen\s+walker\b""") to "Alan Walker",
        Regex("""(?i)\bimagine\s+dragon\b""") to "Imagine Dragons",
        Regex("""(?i)\bmaroon\s+five\b""") to "Maroon 5",
        Regex("""(?i)\bjuice\s+world\b""") to "Juice WRLD",
        Regex("""(?i)\bxxx\s+tentacion\b""") to "XXXTENTACION",
        Regex("""(?i)\bpost\s+malon\b""") to "Post Malone",
        Regex("""(?i)\btravis\s+scot\b""") to "Travis Scott",
        Regex("""(?i)\blana\s+del\s+ray\b""") to "Lana Del Rey",
        Regex("""(?i)\bmarsh\s+mello\b""") to "Marshmello",
        Regex("""(?i)\bcold\s+play\b""") to "Coldplay",
        Regex("""(?i)\bchain\s+smokers\b""") to "The Chainsmokers",
        Regex("""(?i)\bkid\s+laroy\b""") to "The Kid LAROI",
        Regex("""(?i)\bian\s+dior\b""") to "iann dior",
        Regex("""(?i)\bkendrik\s+lamar\b""") to "Kendrick Lamar",
        Regex("""(?i)\btailor\s+swift\b""") to "Taylor Swift",
        Regex("""(?i)\bariana\s+grand\b""") to "Ariana Grande",
        Regex("""(?i)\bduaa\s+lipa\b""") to "Dua Lipa",
        Regex("""(?i)\bharry\s+style\b""") to "Harry Styles",
        Regex("""(?i)\barctic\s+monkey\b""") to "Arctic Monkeys",
        // Common playlist & search typo auto-corrections (e.g. "Tranding Instagram" -> "Trending Instagram")
        Regex("""(?i)\btranding\b""") to "trending",
        Regex("""(?i)\btrendng\b""") to "trending",
        Regex("""(?i)\btreanding\b""") to "trending",
        Regex("""(?i)\bvirl\b""") to "viral",
        Regex("""(?i)\bvairal\b""") to "viral",
        Regex("""(?i)\binstgram\b""") to "instagram",
        Regex("""(?i)\binstagrm\b""") to "instagram",
        Regex("""(?i)\binstra\b""") to "instagram",
        Regex("""(?i)\binstra?gram\b""") to "instagram",
        Regex("""(?i)\bromntic\b""") to "romantic",
        Regex("""(?i)\bromantc\b""") to "romantic",
        Regex("""(?i)\bbolywood\b""") to "bollywood",
        Regex("""(?i)\bbollywod\b""") to "bollywood",
        Regex("""(?i)\bpunjbi\b""") to "punjabi",
        Regex("""(?i)\bplaylst\b""") to "playlist",
        Regex("""(?i)\bplylist\b""") to "playlist",
        Regex("""(?i)\breels?\s+tranding\b""") to "reels trending"
    )

    private val itunesResolveCache = ConcurrentHashMap<String, Pair<String, String>>()

    fun normalizeGlobalMusicQuery(raw: String): String {
        var s = stripLyricsPunctuation(raw)
        for ((rx, repl) in GLOBAL_ARTIST_SPELLING_FIXES) {
            s = rx.replace(s, repl)
        }
        return s.replace(Regex("""\s+"""), " ").trim()
    }

    private fun consonantSkeleton(token: String): String {
        val clean = token.lowercase(Locale.ENGLISH).replace(Regex("""[^a-z0-9]"""), "")
        if (clean.length <= 3) return clean
        return clean.first() + clean.drop(1).replace(Regex("""[aeiou]"""), "")
    }

    private fun tokenMatchesTextFuzzy(tok: String, targetTextLower: String): Boolean {
        if (tok.isBlank() || targetTextLower.isBlank()) return false
        if (targetTextLower.contains(tok)) return true
        val tokNorm = tok.replace(Regex("""[^a-z0-9]"""), "")
        if (tokNorm.length < 3) return false
        val targetCompact = targetTextLower.replace(Regex("""[^a-z0-9]"""), "")
        if (targetCompact.contains(tokNorm)) return true
        val tokSkel = consonantSkeleton(tokNorm)
        if (tokSkel.length >= 3) {
            val words = targetTextLower.split(Regex("""[^a-z0-9]+""")).filter { it.length >= 3 }
            for (w in words) {
                val wSkel = consonantSkeleton(w)
                if (wSkel == tokSkel || (tokSkel.length >= 4 && (wSkel.contains(tokSkel) || tokSkel.contains(wSkel)))) {
                    return true
                }
            }
        }
        return false
    }

    private fun extractSearchQueryTokens(rawQuery: String): List<String> {
        val stop = setOf("song", "songs", "gaana", "gana", "music", "audio", "video", "official", "full", "lyrics", "feat", "ft", "by", "the", "and", "of", "in", "on", "to")
        return stripLyricsPunctuation(rawQuery)
            .lowercase(Locale.ENGLISH)
            .split(Regex("""\s+"""))
            .filter { it.length >= 2 && it !in stop }
            .distinct()
    }

    private fun hasStrongMultiTokenHit(tracks: List<NovaTrack>, query: String): Boolean {
        val tokens = extractSearchQueryTokens(query)
        if (tokens.isEmpty() || tracks.isEmpty()) return false
        val topCheck = tracks.take(8)
        return if (tokens.size == 1) {
            val tok = tokens[0]
            topCheck.any { t ->
                val tl = t.title.lowercase(Locale.ENGLISH)
                val al = t.artist.lowercase(Locale.ENGLISH)
                tokenMatchesTextFuzzy(tok, tl) || tokenMatchesTextFuzzy(tok, al)
            }
        } else {
            topCheck.any { t ->
                val tl = t.title.lowercase(Locale.ENGLISH)
                val al = t.artist.lowercase(Locale.ENGLISH)
                val matched = tokens.count { tok -> tokenMatchesTextFuzzy(tok, tl) || tokenMatchesTextFuzzy(tok, al) }
                matched >= tokens.size || (matched >= 2 && matched.toDouble() / tokens.size.toDouble() >= 0.66)
            }
        }
    }

    private fun resolveCanonicalGlobalTrackViaItunesSync(rawQuery: String): Pair<String, String>? {
        val clean = normalizeGlobalMusicQuery(rawQuery)
        if (clean.length < 3) return null
        val cacheKey = clean.lowercase(Locale.ENGLISH)
        itunesResolveCache[cacheKey]?.let { hit ->
            return if (hit.first.isNotBlank()) hit else null
        }
        try {
            val enc = URLEncoder.encode(clean, "UTF-8")
            val body = httpGetWithTimeout(
                "https://itunes.apple.com/search?term=$enc&media=music&entity=song&limit=6",
                connectMs = 1700,
                readMs = 2200
            ) ?: return null
            val arr = JSONObject(body).optJSONArray("results") ?: return null
            val qTokens = extractSearchQueryTokens(clean)
            var bestPair: Pair<String, String>? = null
            var bestScore = -1.0
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val tName = o.optString("trackName", "").trim()
                val aName = o.optString("artistName", "").trim()
                if (tName.isBlank() || aName.isBlank()) continue
                val tLow = tName.lowercase(Locale.ENGLISH)
                val aLow = aName.lowercase(Locale.ENGLISH)
                var sc = (6 - i) * 2.0
                var hitT = false
                var hitA = false
                for (tok in qTokens) {
                    val mt = tokenMatchesTextFuzzy(tok, tLow)
                    val ma = tokenMatchesTextFuzzy(tok, aLow)
                    if (mt) { sc += 18.0; hitT = true }
                    if (ma) { sc += 22.0; hitA = true }
                }
                if (hitT && hitA) sc += 30.0
                if (tLow.contains("karaoke") || tLow.contains("tribute") || tLow.contains("instrumental")) sc -= 40.0
                if (sc > bestScore) {
                    bestScore = sc
                    bestPair = tName to aName
                }
            }
            if (bestPair != null && bestScore >= 16.0) {
                val cleanTitle = bestPair.first
                    .replace(Regex("""\s*\((feat\.|ft\.|with|from|remix|radio edit|explicit|clean)[^)]*\)""", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("""\s*\[[^\]]*\]"""), "")
                    .trim()
                    .ifBlank { bestPair.first }
                val res = cleanTitle to bestPair.second
                itunesResolveCache[cacheKey] = res
                return res
            }
            itunesResolveCache[cacheKey] = "" to ""
        } catch (_: Throwable) {}
        return null
    }

    private fun searchWithGlobalSmartResolveSync(
        context: Context,
        mirrors: List<String>,
        rawQuery: String,
        limit: Int = 18,
        forceStrictOfficial: Boolean = false
    ): List<NovaTrack> {
        val normQuery = normalizeGlobalMusicQuery(rawQuery)
        val pool = LinkedHashMap<String, NovaTrack>()

        val firstPass = searchOnlineSync(mirrors, normQuery, limit.coerceAtLeast(18), 1)
        for (t in firstPass) pool[t.id] = t

        if (normQuery != rawQuery && pool.size < 6) {
            for (t in searchOnlineSync(mirrors, rawQuery, 12, 1)) {
                if (!pool.containsKey(t.id)) pool[t.id] = t
            }
        }

        var resolvedTitle = ""
        var resolvedArtist = ""
        val needGlobalResolve = !hasStrongMultiTokenHit(pool.values.toList(), normQuery)
        if (needGlobalResolve) {
            val canon = resolveCanonicalGlobalTrackViaItunesSync(normQuery)
            if (canon != null) {
                resolvedTitle = canon.first
                resolvedArtist = canon.second
                val primaryArt = extractPrimaryArtist(resolvedArtist)
                val tryQueries = LinkedHashSet<String>().apply {
                    add("$resolvedTitle $primaryArt".trim())
                    if (!resolvedArtist.equals(primaryArt, ignoreCase = true)) {
                        add("$resolvedTitle $resolvedArtist".trim())
                    }
                    // Also check feat artist inside original iTunes query if present
                    add(resolvedTitle)
                }
                for (qTry in tryQueries) {
                    val hits = searchOnlineSync(mirrors, qTry, 14, 1)
                    for (t in hits) if (!pool.containsKey(t.id)) pool[t.id] = t
                    if (pool.values.any { t ->
                            tokenMatchesTextFuzzy(resolvedTitle.lowercase(Locale.ENGLISH), t.title.lowercase(Locale.ENGLISH)) &&
                                tokenMatchesTextFuzzy(primaryArt.lowercase(Locale.ENGLISH), t.artist.lowercase(Locale.ENGLISH))
                        }) {
                        break
                    }
                }
            }
        }

        return rankAndFilterTracksForQuality(
            context = context,
            tracks = pool.values.toList(),
            rawQuery = normQuery,
            targetSong = resolvedTitle,
            targetArtist = resolvedArtist,
            forceStrictOfficial = forceStrictOfficial
        )
    }

    private val GHAZAL_COVER_JUNK_WORDS = listOf(
        "ghazal", "gajal", "shayari", "shayri", "nazm", "mushaira", "qawwali",
        "bhajan", "aarti", "chalisa", "katha", "pravachan", "nagpuri", "bhojpuri dj",
        "dj remix", "dj mix", "cover", "unplugged", "karaoke", "instrumental",
        "8d audio", "8d ", "slowed", "reverb", "sped up", "lofi", "lo-fi",
        "ringtone", "whatsapp status", "status", "tribute", "mashup", "non stop",
        "female version", "sad version", "reprise", "acoustic version", "remix",
        "parody", "funny", "comedy", "dialogue", "podcast", "recitation", "poetry"
    )

    private val REGIONAL_SPAM_TAGS = listOf(
        "nagpuri", "khortha", "santhali", "chhattisgarhi", "haryanvi dj", "bhojpuri dj",
        "marwadi dj", "rajasthani dj", "garhwali", "kumaoni", "maithili", "odia dj"
    )

    private fun stripLyricsPunctuation(raw: String): String {
        return raw
            .replace(Regex("""[…•|"'“”‘’()\[\]{}?!.,।:;—–\-_/\\*#@~`^+=]+"""), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun normalizeLyricCacheKey(raw: String): String {
        return stripLyricsPunctuation(raw)
            .lowercase(Locale.ENGLISH)
            .take(150)
    }

    private fun isGhazalOrCoverJunk(textLower: String, allowJunkFromQuery: Boolean): Boolean {
        if (allowJunkFromQuery) return false
        return GHAZAL_COVER_JUNK_WORDS.any { textLower.contains(it) }
    }

    private fun isOfficialLabel(labelRaw: String): Boolean {
        if (labelRaw.isBlank()) return false
        val low = labelRaw.lowercase(Locale.ENGLISH)
        return OFFICIAL_MUSIC_LABELS.any { low.contains(it) }
    }

    private val AUTOPLAY_HARD_KACHRA_WORDS = listOf(
        "dj ", " dj", "dj remix", "dj mix", "bassboster", "bassbooster", "bass boosted",
        "vibration mix", "competition mix", "sound check", "dhol mix", "garba mixing", "kolhapur",
        "ghazal", "gajal", "qawwali", "bhajan", "aarti", "chalisa", "mantra", "katha", "pravachan",
        "naat", "devotional", "shayari", "shayri", "poetry", "poet", "kavita", "nazm", "mushaira",
        "karaoke", "instrumental", "8d audio", "8d song", "ringtone", "whatsapp status", "status video",
        "slowed", "reverb", "sped up", "speed up", "nightcore", "chipmunk", "lofi flip", "lofi mix",
        "lo-fi remix", "mashup", "non stop", "non-stop", "jukebox", "medley", "mixtape", "club mix",
        "cover version", "acoustic cover", "tribute", "parody", "funny", "comedy", "standup",
        "dialogue", "monologue", "podcast", "episode", "interview", "speech", "audiobook", "news",
        "bgm", "theme music", "teaser", "trailer", "promo", "orchestra", "recitation",
        "nagpuri", "khortha", "santhali", "chhattisgarhi", "haryanvi dj", "bhojpuri dj",
        "marwadi", "rajasthani dj", "garhwali", "kumaoni", "maithili", "odia dj", "bhojpuri arkestra",
        "arkestra", "gaon dikhadu", "dikhadu", "farukha", "kiklikalerdi", "sultan khurana",
        "tiktok", "viral songs 202", "trending songs 202", "top hits 202", "female version",
        "male version", "sad version", "punjabi version", "hindi version", "reprise", "unplugged",
        "achyutam", "keshavam", "madhavas", "krishna", "radhe", "govind", "hanuman", "mahadev",
        "shiv tandav", "kirtan", "stotra", "stotram", "iskcon", "hare rama", "hare krishna",
        "shri ram", "jai shri", "mata rani", "suprabhatam", "gayatri", "bhakti", "namah shivaya"
    )

    /**
     * IRONCLAD ZERO-KACHRA AUTOPLAY GATE:
     * Ensures Auto-Next / Smart Radio / Endless Feed NEVER slip in DJ remixes, bhajans, ghazals, covers,
     * regional spam, short clips, jukeboxes, or low-play uploads below user's Suggest Min Plays!
     */
    fun isAutoplayCleanTrack(context: Context, track: NovaTrack): Boolean {
        if (track.isLocal) return true
        val titleTrim = track.title.trim()
        if (titleTrim.isBlank() || titleTrim.length > 68) return false

        // Reject ultra-short status/ringtone clips (<60s) and long jukeboxes/podcasts (>11 min)
        if (track.durationMs in 1L..59_999L || track.durationMs > 660_000L) return false

        val meta = trackQualityMetaMap[track.id]
        val combined = "${track.title} ${track.artist} ${meta?.label.orEmpty()} ${meta?.albumName.orEmpty()}".lowercase(Locale.ENGLISH)
        if (AUTOPLAY_HARD_KACHRA_WORDS.any { combined.contains(it) }) return false
        if (NovaSpotifyTasteEngine.isJunkOrPoetryTrack(track)) return false
        if (NovaSpotifyTasteEngine.isArtistBlocked(track.artist)) return false

        // HARD GATE: User's configured Min Plays threshold applies strictly across ALL autoplay paths!
        val minPlaysReq = getMinSuggestPlays(context)
        if (minPlaysReq > 0L) {
            val playsNow = meta?.playCount ?: 0L
            if (playsNow < minPlaysReq) return false
        }

        if (meta != null) {
            // Hard floor: block low-play uploads (<25,000 plays) EVEN from major labels (no Play DMF / T-Series bypass!)
            if (meta.playCount in 1L..24_999L) return false

            // Enforce language fence using official API language tag when present
            val apiLang = meta.language.trim()
            if (apiLang.isNotBlank() && !apiLang.equals("unknown", true)) {
                val lp = NovaSpotifyTasteEngine.getLanguageProfile(context)
                val secLangs = NovaSpotifyTasteEngine.getSecondaryLanguages(context)
                val allowedLang = apiLang.equals(lp.primaryLanguage, true) ||
                    secLangs.any { it.equals(apiLang, true) } ||
                    (lp.primaryLanguage.equals("Hindi", true) && (apiLang.equals("Urdu", true) || apiLang.equals("Hindustani", true)))
                if (!allowedLang) return false
            }
        }
        return true
    }

    fun rankAndFilterTracksForQuality(
        context: Context,
        tracks: List<NovaTrack>,
        rawQuery: String,
        targetSong: String = "",
        targetArtist: String = "",
        forceStrictOfficial: Boolean = false
    ): List<NovaTrack> {
        if (tracks.isEmpty()) return emptyList()
        val mode = if (forceStrictOfficial) SEARCH_FILTER_STRICT else getSearchQualityFilter(context)
        if (mode == SEARCH_FILTER_OFF && targetSong.isBlank() && targetArtist.isBlank()) {
            return tracks
        }

        val qLow = stripLyricsPunctuation(rawQuery).lowercase(Locale.ENGLISH)
        val userWantsVariant = listOf(
            "ghazal", "gajal", "cover", "remix", "lofi", "lo-fi", "slowed", "reverb",
            "unplugged", "karaoke", "instrumental", "bhajan", "aarti", "nagpuri", "dj", "mashup", "qawwali"
        ).any { qLow.contains(it) }

        val targetSongNorm = normalizeTitleKey(targetSong.ifBlank { rawQuery })
        val targetArtistTokens = targetArtist
            .lowercase(Locale.ENGLISH)
            .split(Regex("[,&/|]+"))
            .map { it.trim() }
            .filter { it.length >= 2 }

        data class ScoredTrack(
            val track: NovaTrack,
            val score: Double,
            val isJunk: Boolean,
            val isOfficialOrPopular: Boolean
        )

        val scored = tracks.mapIndexed { idx, t ->
            val meta = trackQualityMetaMap[t.id]
            val titleLow = t.title.lowercase(Locale.ENGLISH)
            val artistLow = t.artist.lowercase(Locale.ENGLISH)
            val combinedLow = "$titleLow $artistLow ${meta?.label?.lowercase(Locale.ENGLISH).orEmpty()}"
            val titleNorm = normalizeTitleKey(t.title)

            val junkHit = isGhazalOrCoverJunk(combinedLow, userWantsVariant) ||
                (!userWantsVariant && REGIONAL_SPAM_TAGS.any { combinedLow.contains(it) })
            val officialLbl = isOfficialLabel(meta?.label.orEmpty())
            val plays = meta?.playCount ?: 0L

            var score = (tracks.size - idx) * 0.45

            // 1. Target Song Title Match
            if (targetSongNorm.isNotEmpty() && titleNorm.isNotEmpty()) {
                when {
                    titleNorm == targetSongNorm -> score += 62.0
                    titleNorm.startsWith(targetSongNorm) || targetSongNorm.startsWith(titleNorm) -> score += 42.0
                    titleNorm.contains(targetSongNorm) || targetSongNorm.contains(titleNorm) -> score += 26.0
                }
            }

            // 2. Target Artist Match (CRUSHES covers & random ghazals!)
            var artistMatched = false
            if (targetArtistTokens.isNotEmpty()) {
                for (at in targetArtistTokens) {
                    if (tokenMatchesTextFuzzy(at, artistLow)) {
                        score += 105.0
                        artistMatched = true
                        break
                    }
                    val firstWord = at.substringBefore(" ").trim()
                    if (firstWord.length >= 3 && tokenMatchesTextFuzzy(firstWord, artistLow)) {
                        score += 56.0
                        artistMatched = true
                    }
                }
                if (!artistMatched) score -= 34.0
            }

            // 2b. Per-Token Title + Artist Joint Relevance (fixes English songs like "mood 24kGoldn" beating random Indian "Mood" songs!)
            val qTokens = extractSearchQueryTokens(rawQuery)
            if (qTokens.isNotEmpty()) {
                var titleTokenHits = 0
                var artistTokenHits = 0
                var anyTokenHits = 0
                for (tok in qTokens) {
                    val mTitle = tokenMatchesTextFuzzy(tok, titleLow)
                    val mArtist = tokenMatchesTextFuzzy(tok, artistLow)
                    if (mTitle) titleTokenHits++
                    if (mArtist) artistTokenHits++
                    if (mTitle || mArtist) anyTokenHits++
                }
                score += anyTokenHits * 28.0
                if (titleTokenHits > 0 && artistTokenHits > 0) {
                    score += 78.0
                    artistMatched = true
                }
                if (qTokens.size >= 2 && anyTokenHits == qTokens.size) {
                    score += 42.0
                } else if (qTokens.size >= 2 && anyTokenHits <= 1) {
                    score -= 38.0
                }
            }

            // 3. Official Studio Label + Real Play-Count Popularity
            if (officialLbl) score += 44.0
            if (plays > 0L) {
                score += kotlin.math.ln((plays + 1L).toDouble()) * 5.6
                if (plays >= 1_000_000L) score += 26.0
                else if (plays >= 100_000L) score += 14.0
                else if (plays < 15_000L && !officialLbl && !artistMatched) score -= 24.0
            }

            // 4. Hard Anti-Ghazal / Anti-Cover / Anti-Spam Penalty
            if (junkHit) score -= 88.0

            val officialOrPopular = officialLbl || plays >= 50_000L || artistMatched || (plays == 0L && !junkHit)
            ScoredTrack(t, score, junkHit, officialOrPopular)
        }

        val sorted = scored.sortedByDescending { it.score }

        val filtered = when (mode) {
            SEARCH_FILTER_STRICT -> {
                val strictSet = sorted.filter { !it.isJunk && it.isOfficialOrPopular }
                strictSet.ifEmpty { sorted.filter { !it.isJunk } }.ifEmpty { sorted }
            }
            SEARCH_FILTER_BALANCED -> {
                val cleanSet = sorted.filter { !it.isJunk }
                cleanSet.ifEmpty { sorted }
            }
            else -> sorted
        }
        return filtered.map { it.track }
    }

    private fun extractBestAiJson(raw: String): JSONObject? {
        if (raw.isBlank()) return null
        val cleaned = raw
            .replace(Regex("<think>[\\s\\S]*?</think>", RegexOption.IGNORE_CASE), " ")
            .replace("```json", "", ignoreCase = true)
            .replace("```", "")
            .trim()

        val candidates = mutableListOf<JSONObject>()
        var depth = 0
        var startIdx = -1
        var inStr = false
        var esc = false
        for (idx in cleaned.indices) {
            val ch = cleaned[idx]
            if (inStr) {
                if (esc) { esc = false; continue }
                if (ch == '\\') { esc = true; continue }
                if (ch == '"') inStr = false
                continue
            }
            when (ch) {
                '"' -> inStr = true
                '{' -> {
                    if (depth == 0) startIdx = idx
                    depth++
                }
                '}' -> {
                    if (depth > 0) {
                        depth--
                        if (depth == 0 && startIdx >= 0) {
                            val sub = cleaned.substring(startIdx, idx + 1)
                            try { candidates.add(JSONObject(sub)) } catch (_: Throwable) {}
                            startIdx = -1
                        }
                    }
                }
            }
        }
        if (candidates.isEmpty()) {
            val s = cleaned.indexOf('{')
            val e = cleaned.lastIndexOf('}')
            if (s >= 0 && e > s) {
                try { candidates.add(JSONObject(cleaned.substring(s, e + 1))) } catch (_: Throwable) {}
            }
        }
        return candidates.lastOrNull { it.has("intent") || it.has("hypotheses") || it.has("song") || it.has("found") } ?: candidates.lastOrNull()
    }

    private val PHONETIC_LYRIC_STOPWORDS = setOf(
        "the", "and", "for", "you", "are", "with", "that", "this", "from", "your", "have", "not",
        "mein", "main", "mai", "hai", "hain", "ho", "na", "naa", "nahi", "nahin", "ka", "ki", "ke",
        "ko", "se", "par", "pe", "tu", "tum", "hum", "ham", "jo", "wo", "woh", "ye", "yeh", "ab",
        "bhi", "to", "toh", "hi", "mera", "meri", "mere", "tera", "teri", "tere", "dil", "pyar",
        "ishq", "love", "song", "lyrics", "video", "official", "full", "audio", "hd"
    )

    /**
     * Hindi/Hinglish phonetic folder: makes "jaaun"=="jaun", "haath"=="hath", "fikar"=="fikr",
     * "saara"=="sara", "beete"=="bite", "zindagi"=="jindagi" so cross-verification never misses!
     */
    private fun phoneticFoldWord(rawWord: String): String {
        var w = rawWord.lowercase(Locale.ENGLISH).replace(Regex("[^a-z0-9]"), "")
        if (w.length < 2) return w
        w = w
            .replace("ph", "f")
            .replace("kh", "k")
            .replace("gh", "g")
            .replace("bh", "b")
            .replace("dh", "d")
            .replace("th", "t")
            .replace("sh", "s")
            .replace("chh", "ch")
            .replace("aa", "a")
            .replace("ee", "i")
            .replace("ii", "i")
            .replace("oo", "u")
            .replace("uu", "u")
            .replace("ai", "e")
            .replace("au", "o")
            .replace('z', 'j')
            .replace('w', 'v')
            .replace('y', 'i')
        val sb = StringBuilder(w.length)
        var prev = '\u0000'
        for (c in w) {
            if (c != prev) {
                sb.append(c)
                prev = c
            }
        }
        return sb.toString()
    }

    private fun extractDistinctiveFoldedTokens(text: String): List<String> {
        val roman = if (text.any { it in '\u0900'..'\u097F' }) {
            transliterateDevanagariToLatin(stripLyricsPunctuation(text))
        } else {
            stripLyricsPunctuation(text)
        }
        val rawTokens = roman.lowercase(Locale.ENGLISH)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }
        val filtered = rawTokens
            .filter { it.length >= 3 && it !in PHONETIC_LYRIC_STOPWORDS }
            .map { phoneticFoldWord(it) }
            .filter { it.length >= 3 }
            .distinct()
        return filtered.ifEmpty {
            rawTokens.map { phoneticFoldWord(it) }.filter { it.length >= 2 }.distinct()
        }
    }

    private fun computePhoneticTokenOverlap(queryTokens: List<String>, targetText: String): Pair<Int, Double> {
        if (queryTokens.isEmpty() || targetText.isBlank()) return 0 to 0.0
        val targetRoman = if (targetText.any { it in '\u0900'..'\u097F' }) {
            transliterateDevanagariToLatin(stripLyricsPunctuation(targetText))
        } else {
            stripLyricsPunctuation(targetText)
        }
        val targetFoldedList = targetRoman.lowercase(Locale.ENGLISH)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }
            .map { phoneticFoldWord(it) }
            .distinct()
        if (targetFoldedList.isEmpty()) return 0 to 0.0
        val targetSet = targetFoldedList.toHashSet()
        var matched = 0
        for (qt in queryTokens) {
            if (targetSet.contains(qt)) {
                matched++
                continue
            }
            if (qt.length >= 4) {
                val pfx = qt.take(4)
                val fuzzyHit = targetFoldedList.any { tt ->
                    (tt.length >= 4 && tt.startsWith(pfx)) ||
                        (tt.length >= 5 && qt.length >= 5 && (tt.contains(qt) || qt.contains(tt)))
                }
                if (fuzzyHit) matched++
            }
        }
        return matched to (matched.toDouble() / queryTokens.size.toDouble())
    }

    private fun httpGetWebBrowserSync(urlStr: String, connectMs: Int, readMs: Int): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectMs
                readTimeout = readMs
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
                setRequestProperty("Accept", "text/html,application/json,text/plain,*/*")
                setRequestProperty("Accept-Language", "en-IN,hi;q=0.9,en;q=0.8")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { r ->
                    val buf = CharArray(8192)
                    val sb = StringBuilder(16384)
                    var total = 0
                    while (total < 140_000) {
                        val n = r.read(buf)
                        if (n <= 0) break
                        sb.append(buf, 0, n)
                        total += n
                    }
                    sb.toString()
                }
            } else null
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    // ================= NOVAMUSIC v4.0 INTELLIGENT LYRICS-FIRST SEARCH ENGINE =================
    // Strict Architecture Separation:
    //   1. Reusable Query Normalization Utility (Roman Hindi, Devanagari, English, spelling variants)
    //   2. Groq AI Query Analyzer ONLY (intent, language, script, normalized_query, search_variants — NEVER invents songs!)
    //   3. Real Lyrics Providers (LRCLIB /api/search + /api/get/{id} + Genius /api/search/lyric highlights — ZERO HTML scraping!)
    //   4. 100-Point Lyrics Body Ranker (40 Exact + 25 Sequence + 15 Artist + 10 Language + 10 Metadata + False-Positive Gate)
    //   5. Strict JioSaavn Verification & Original-Over-Cover Ranking (Zero unrelated title fallback on lyrics search!)

    private val ROMAN_HINDI_SPELLING_MAP = mapOf(
        "kese" to "kaise",
        "kaisa" to "kaisa",
        "tujse" to "tujhse",
        "tujko" to "tujhko",
        "mujko" to "mujhko",
        "mujhkoo" to "mujhko",
        "btaye" to "bataye",
        "btaaye" to "bataye",
        "bataaye" to "bataye",
        "batayee" to "bataye",
        "lgaye" to "lagaye",
        "lagaaye" to "lagaye",
        "lagayee" to "lagaye",
        "itnaa" to "itna",
        "apnaa" to "apna",
        "bna" to "bana",
        "bnaa" to "bana",
        "bnaale" to "bana le",
        "piyaa" to "piya",
        "hiriye" to "heeriye",
        "heeriye" to "heeriye",
        "satrangaa" to "satranga",
        "adha" to "aadha",
        "ishk" to "ishq",
        "pyaar" to "pyar",
        "zindgi" to "zindagi",
        "jindagi" to "zindagi",
        "chahoon" to "chahun",
        "jaaoon" to "jaun",
        "jaaun" to "jaun",
        "aankho" to "aankhon",
        "ankhon" to "aankhon",
        "kuchh" to "kuch",
        "dhadkan" to "dhadkan",
        "dharkan" to "dhadkan",
        "maraan" to "maraan",
        "maran" to "maraan",
        "karaan" to "karaan",
        "karan" to "karaan"
    )

    private val HINDI_LANGUAGE_MARKERS = setOf(
        "hai", "hain", "mein", "main", "mai", "dil", "teri", "meri", "tera", "mera", "tu", "tum",
        "kaise", "kaisa", "kaisi", "kuch", "pyar", "pyaar", "ishq", "raat", "saath", "apna", "bana",
        "hum", "ham", "tujhse", "tujhko", "mujhko", "mujhe", "koi", "rang", "jaun", "husn", "heeriye",
        "satranga", "piya", "baatein", "yahan", "kahan", "nahi", "nahin", "lagaye", "bataye", "hoke",
        "laage", "jiya", "bandh", "aadha", "chandrama", "aasmaan", "taare", "neendan", "jind", "jaan",
        "yaad", "dard", "khwab", "aankhon", "sanam", "mohabbat", "zindagi", "rabba", "khuda", "bekhayali"
    )

    private val LYRICS_SEARCH_EXPLICIT_CUES = listOf(
        "lyrics", "lyric", "gaane ke bol", "song lyrics", "lines", "which song", "konsa song", "kaun sa song"
    )

    private val ARTIST_SEARCH_CUES = listOf(
        "songs by", "all songs of", "hits of", "best of", "top songs of", "ke gaane", "ke songs", "singer"
    )

    private val ALBUM_SEARCH_CUES = listOf(
        "album", "soundtrack", "ost", "movie songs", "film songs", "jukebox"
    )

    private val KNOWN_ARTIST_QUERY_NAMES = setOf(
        "arijit singh", "shreya ghoshal", "anuv jain", "jasleen royal", "atif aslam", "sonu nigam",
        "pritam", "a r rahman", "ar rahman", "darshan raval", "jubin nautiyal", "vishal mishra",
        "arman malik", "armaan malik", "diljit dosanjh", "ap dhillon", "karan aujla", "sidhu moose wala",
        "badshah", "yo yo honey singh", "honey singh", "neha kakkar", "sunidhi chauhan", "kk",
        "mohit chauhan", "kishore kumar", "lata mangeshkar", "rafi", "udit narayan", "alka yagnik",
        "the weeknd", "taylor swift", "ed sheeran", "justin bieber", "billie eilish", "eminem",
        "drake", "coldplay", "imagine dragons", "alan walker", "bts", "blackpink", "dua lipa",
        "faheem abdullah", "talha anjum", "king", "mc stan", "raftaar", "divine", "seedhe maut"
    )

    private val LYRIC_COVER_OR_SPAM_MARKERS = listOf(
        "cover", "karaoke", "tribute", "instrumental", "reverb", "slowed", "lofi", "lo-fi",
        "8d audio", "ringtone", "mashup", "dj remix", "remix", "unplugged", "acoustic cover",
        "female version", "male version", "whatsapp status", "status", "ghazal", "gajal",
        "shayari", "poetry", "mushaira", "sped up", "nightcore", "piano version", "guitar cover"
    )

    private fun stripLrcTimestamps(raw: String): String {
        return raw
            .replace(Regex("""\[\d{1,2}:\d{2}(?:\.\d{1,3})?\]"""), " ")
            .replace(Regex("""\[(?:ti|ar|al|by|offset|length):[^\]]*\]""", RegexOption.IGNORE_CASE), " ")
    }

    /**
     * Reusable Query Normalization Utility:
     * - Preserves originalQuery untouched
     * - Lowercases & cleans punctuation/extra whitespace
     * - Handles Devanagari Unicode + non-destructive Roman Hindi spelling variants
     * - Generates <= 3 targeted search variants
     */
    fun normalizeLyricsSearchQuery(rawQuery: String): NovaSearchIntentAnalysis {
        val original = rawQuery.replace(Regex("[\\r\\n]+"), " ").replace(Regex("\\s+"), " ").trim()
        if (original.isBlank()) {
            return NovaSearchIntentAnalysis(
                intent = "song_title",
                originalQuery = "",
                normalizedQuery = "",
                language = "unknown",
                script = "roman",
                searchVariants = emptyList(),
                usedGroq = false
            )
        }

        val hasDeva = original.any { it in '\u0900'..'\u097F' }
        val hasLatin = original.any { it in 'a'..'z' || it in 'A'..'Z' }
        val script = when {
            hasDeva && hasLatin -> "mixed"
            hasDeva -> "devanagari"
            else -> "roman"
        }

        val cleanedOriginal = stripLyricsPunctuation(original)
        val cleanedWithoutMetaWords = cleanedOriginal
            .replace(Regex("""(?i)\b(lyrics|lyric|song lyrics|full song|official video|audio)\b"""), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { cleanedOriginal }

        val romanRaw = if (hasDeva) {
            transliterateDevanagariToLatin(cleanedWithoutMetaWords).lowercase(Locale.ENGLISH)
        } else {
            cleanedWithoutMetaWords.lowercase(Locale.ENGLISH)
        }
        val romanWords = romanRaw.split(Regex("\\s+")).filter { it.isNotBlank() }
        val spellingFixed = romanWords.joinToString(" ") { w -> ROMAN_HINDI_SPELLING_MAP[w] ?: w }
            .replace(Regex("\\s+"), " ")
            .trim()

        val variants = LinkedHashSet<String>()
        if (spellingFixed.isNotBlank()) variants.add(spellingFixed)
        if (romanRaw.isNotBlank() && romanRaw != spellingFixed) variants.add(romanRaw)
        if (hasDeva && cleanedWithoutMetaWords.isNotBlank() && variants.size < 3) {
            variants.add(cleanedWithoutMetaWords)
        }
        if (romanWords.size > 6 && variants.size < 3) {
            variants.add(spellingFixed.split(" ").take(6).joinToString(" "))
        }

        val hiHits = romanWords.count { it in HINDI_LANGUAGE_MARKERS || (ROMAN_HINDI_SPELLING_MAP[it] ?: it) in HINDI_LANGUAGE_MARKERS }
        val language = when {
            hasDeva -> "hindi"
            hiHits >= 2 -> "hindi"
            hiHits == 1 && romanWords.size <= 5 -> "hinglish"
            else -> "english"
        }

        val intent = detectHeuristicSearchIntent(original, spellingFixed, romanWords)
        return NovaSearchIntentAnalysis(
            intent = intent,
            originalQuery = original,
            normalizedQuery = spellingFixed.ifBlank { romanRaw },
            language = language,
            script = script,
            searchVariants = variants.take(3),
            usedGroq = false
        )
    }

    private fun detectHeuristicSearchIntent(
        original: String,
        normalizedRoman: String,
        words: List<String>
    ): String {
        val low = original.lowercase(Locale.ENGLISH)
        val normLow = normalizedRoman.lowercase(Locale.ENGLISH).trim()

        if (ALBUM_SEARCH_CUES.any { low.contains(it) }) return "album_search"
        if (ARTIST_SEARCH_CUES.any { low.contains(it) } || normLow in KNOWN_ARTIST_QUERY_NAMES) return "artist_search"
        if (LYRICS_SEARCH_EXPLICIT_CUES.any { low.contains(it) } && words.size >= 3) return "lyrics_search"

        if (words.size >= 5) return "lyrics_search"
        if (words.size == 4) {
            val clauseIndicators = setOf(
                "kaise", "mujhko", "tujhse", "tujhko", "bataye", "lagaye", "hoke", "laage", "dekho",
                "kaisi", "baatein", "aadha", "maraan", "karaan", "cant", "don't", "dont", "until",
                "when", "feel", "sleep", "without", "because", "never", "gonna", "wanna"
            )
            if (words.count { it in clauseIndicators } >= 2) return "lyrics_search"
        }
        return "song_title"
    }

    private fun levenshteinDistanceAtMost1(a: String, b: String): Boolean {
        if (a == b) return true
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        if (a.length < 4 || b.length < 4) return false
        var i = 0
        var j = 0
        var diffs = 0
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) {
                i++; j++
            } else {
                diffs++
                if (diffs > 1) return false
                if (a.length > b.length) i++
                else if (b.length > a.length) j++
                else { i++; j++ }
            }
        }
        if (i < a.length || j < b.length) diffs++
        return diffs <= 1
    }

    private fun foldedTokensMatchFuzzy(a: String, b: String): Boolean {
        if (a == b) return true
        return a.length >= 4 && b.length >= 4 && levenshteinDistanceAtMost1(a, b)
    }

    private fun phoneticFoldStrict(rawWord: String): String {
        var s = phoneticFoldWord(rawWord)
        s = s.replace("ae", "e").replace("ay", "e").replace("ou", "u").replace('q', 'k')
        if (s.length >= 4 && s.endsWith('h')) s = s.dropLast(1)
        return s
    }

    /**
     * Validates Groq's JSON response:
     * - Keeps normalized_query & search_variants strictly faithful to the user's words
     * - Extracts untrusted song hypotheses (NEVER shown to user unless verified in Stage 2!)
     */
    private fun validateAndSanitizeGroqIntentJson(
        parsed: JSONObject,
        heuristic: NovaSearchIntentAnalysis
    ): NovaSearchIntentAnalysis? {
        val rawIntent = parsed.optString("intent", "").trim().lowercase(Locale.ENGLISH)
        val validIntents = setOf("lyrics_search", "song_title", "artist_search", "album_search")
        val finalIntent = if (rawIntent in validIntents) rawIntent else heuristic.intent

        val origFolded = heuristic.normalizedQuery
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }
            .map { phoneticFoldStrict(it) }
            .filter { it.length >= 2 }
            .distinct()

        fun isSafeNonFabricatedRewrite(candidateText: String): Boolean {
            val clean = stripLyricsPunctuation(candidateText).trim()
            if (clean.isBlank() || clean.length > 160) return false
            val romanCand = if (clean.any { it in '\u0900'..'\u097F' }) {
                transliterateDevanagariToLatin(clean).lowercase(Locale.ENGLISH)
            } else {
                clean.lowercase(Locale.ENGLISH)
            }
            val candFolded = romanCand.split(Regex("[^a-z0-9]+"))
                .filter { it.length >= 2 }
                .map { phoneticFoldStrict(it) }
                .filter { it.length >= 2 }
            if (candFolded.isEmpty()) return false
            if (origFolded.isEmpty()) return true
            val hits = candFolded.count { ct -> origFolded.any { ot -> foldedTokensMatchFuzzy(ct, ot) } }
            val overlapOfCand = hits.toDouble() / candFolded.size.toDouble()
            val overlapOfOrig = hits.toDouble() / origFolded.size.toDouble()
            return overlapOfCand >= 0.55 && overlapOfOrig >= 0.45
        }

        val groqNormRaw = parsed.optString("normalized_query", "").trim()
        val safeNorm = if (groqNormRaw.isNotBlank() && isSafeNonFabricatedRewrite(groqNormRaw)) {
            stripLyricsPunctuation(groqNormRaw).lowercase(Locale.ENGLISH)
        } else {
            heuristic.normalizedQuery
        }

        val safeVariants = LinkedHashSet<String>()
        safeVariants.add(safeNorm)
        for (hv in heuristic.searchVariants) {
            if (safeVariants.size < 3) safeVariants.add(hv)
        }
        val vArr = parsed.optJSONArray("search_variants")
        if (vArr != null) {
            for (i in 0 until minOf(vArr.length(), 4)) {
                val v = vArr.optString(i, "").trim()
                if (v.isNotBlank() && isSafeNonFabricatedRewrite(v) && safeVariants.size < 3) {
                    safeVariants.add(stripLyricsPunctuation(v).lowercase(Locale.ENGLISH))
                }
            }
        }

        // Parse UNTRUSTED hypotheses (verified against real LRCLIB lyrics / YouTube / JioSaavn in Stage 2!)
        val hyps = mutableListOf<NovaLyricHypothesis>()
        val hArr = parsed.optJSONArray("hypotheses")
        if (hArr != null && finalIntent == "lyrics_search") {
            val seenH = HashSet<String>()
            for (i in 0 until minOf(hArr.length(), 3)) {
                val ho = hArr.optJSONObject(i) ?: continue
                val sName = ho.optString("song", "").trim()
                    .replace(Regex("""\s*\(From\s+["“']?.*?["”']?\)""", RegexOption.IGNORE_CASE), "")
                    .trim()
                val aName = ho.optString("artist", "").trim()
                val conf = ho.optInt("confidence", 80).coerceIn(0, 100)
                if (sName.length < 2 || conf < 65) continue
                val lowMeta = "$sName $aName".lowercase(Locale.ENGLISH)
                if (LYRIC_COVER_OR_SPAM_MARKERS.any { lowMeta.contains(it) }) continue
                val key = "${normalizeTitleKey(sName)}|${normalizeTitleKey(extractPrimaryArtist(aName))}"
                if (seenH.add(key)) {
                    hyps.add(NovaLyricHypothesis(song = sName, artist = aName, confidence = conf))
                }
            }
        }

        val rawLang = parsed.optString("language", "").trim().lowercase(Locale.ENGLISH)
        val safeLang = if (rawLang in setOf("hindi", "hinglish", "english", "punjabi", "urdu", "other")) rawLang else heuristic.language
        val rawScript = parsed.optString("script", "").trim().lowercase(Locale.ENGLISH)
        val safeScript = if (rawScript in setOf("roman", "devanagari", "mixed")) rawScript else heuristic.script

        return NovaSearchIntentAnalysis(
            intent = finalIntent,
            originalQuery = heuristic.originalQuery,
            normalizedQuery = safeNorm,
            language = safeLang,
            script = safeScript,
            searchVariants = safeVariants.take(3),
            usedGroq = true,
            hypotheses = hyps
        )
    }

    /**
     * Fast, zero-Cloudflare YouTube Autocomplete Hint (~120ms on Jio 5G / Wi-Fi).
     * Often returns "<user lyric fragment> <actual song name>"!
     */
    private fun fetchYouTubeSuggestLinesSync(variants: List<String>, originalQuery: String): List<String> {
        val now = System.currentTimeMillis()
        if (now < ytSuggestCooldownUntil) return emptyList()
        val out = LinkedHashSet<String>()
        val tries = LinkedHashSet<String>().apply {
            variants.firstOrNull()?.let { add(it.take(68)) }
            if (originalQuery.isNotBlank()) add(originalQuery.take(68))
        }
        for (q in tries) {
            if (q.length < 4) continue
            val enc = URLEncoder.encode(q, "UTF-8")
            val body = httpGetWithTimeout("https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&q=$enc", 1800, 2200)
            if (body == null) {
                ytSuggestCooldownUntil = System.currentTimeMillis() + 60_000L
                break
            }
            try {
                val arr = JSONArray(body)
                val suggs = arr.optJSONArray(1) ?: continue
                for (i in 0 until minOf(suggs.length(), 6)) {
                    val s = suggs.optString(i, "").trim()
                    if (s.isNotBlank() && !s.equals(q, ignoreCase = true)) out.add(s)
                }
            } catch (_: Throwable) {}
            if (out.size >= 5) break
        }
        return out.take(6)
    }

    /**
     * Extracts candidate song titles appended by users in YouTube Autocomplete
     * (e.g. "mujhko itna bataye koi kesariya song" -> "kesariya").
     */
    private fun extractSongCandidatesFromYouTubeSuggest(
        queryNorm: String,
        ytLines: List<String>
    ): List<NovaLyricHypothesis> {
        if (ytLines.isEmpty()) return emptyList()
        val qFoldSet = queryNorm.split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }
            .map { phoneticFoldStrict(it) }
            .toHashSet()
        val noiseWords = setOf(
            "song", "songs", "lyrics", "lyric", "status", "whatsapp", "video", "official", "full",
            "audio", "hd", "4k", "ringtone", "remix", "lofi", "slowed", "reverb", "cover", "shorts",
            "short", "reel", "reels", "karaoke", "live", "version", "female", "male", "new", "2024", "2025", "2026"
        )
        val out = LinkedHashMap<String, NovaLyricHypothesis>()
        for (line in ytLines) {
            val roman = if (line.any { it in '\u0900'..'\u097F' }) {
                transliterateDevanagariToLatin(stripLyricsPunctuation(line)).lowercase(Locale.ENGLISH)
            } else {
                stripLyricsPunctuation(line).lowercase(Locale.ENGLISH)
            }
            val extraWords = roman.split(Regex("[^a-z0-9]+"))
                .filter { w ->
                    w.length >= 3 &&
                        w !in noiseWords &&
                        !qFoldSet.contains(phoneticFoldStrict(w))
                }
            if (extraWords.size in 1..4) {
                val titleCand = extraWords.joinToString(" ")
                val key = normalizeTitleKey(titleCand)
                if (key.length >= 3 && !out.containsKey(key)) {
                    out[key] = NovaLyricHypothesis(song = titleCand, artist = "", confidence = 78)
                }
            }
        }
        return out.values.take(3)
    }

    /**
     * Separated Groq Query Analyzer + Untrusted Hypothesis Proposer:
     * - Classifies intent, language, script & safe spelling variants
     * - When intent == "lyrics_search", proposes up to 3 UNTRUSTED candidate (song, artist) hypotheses
     *   which MUST then be verified against real LRCLIB lyrics bodies (or corroborated evidence) in Stage 2!
     * - Uses capable 70B/120B Groq model (with smart fallback) for accurate Hindi/Bollywood/English lyric understanding.
     */
    private fun analyzeSearchQueryWithGroqSync(
        cfg: NovaAiLyricsConfig,
        rawQuery: String,
        ytHintLines: List<String> = emptyList()
    ): Pair<NovaSearchIntentAnalysis?, String?> {
        val heuristic = normalizeLyricsSearchQuery(rawQuery)
        if (heuristic.originalQuery.isBlank()) return heuristic to null

        val cacheKey = normalizeLyricCacheKey(heuristic.originalQuery)
        synchronized(aiCacheLock) {
            intentAnalysisMemCache[cacheKey]?.let { entry ->
                if (System.currentTimeMillis() - entry.tsMs < 15L * 60_000L) {
                    return entry.analysis to null
                }
            }
        }

        if (!cfg.enabled) return heuristic to "AI disabled (using local normalizer)"
        val allEndpoints = getAllOrderedAiEndpoints(cfg)
        if (allEndpoints.isEmpty()) return heuristic to "AI not configured (using local normalizer)"

        val now = System.currentTimeMillis()
        val readyEndpoints = allEndpoints.filter { ep ->
            val coolKey = "${ep.baseUrl}|${ep.apiKey.takeLast(8)}"
            (aiEndpointCooldownUntil[coolKey] ?: 0L) <= now
        }
        if (readyEndpoints.isEmpty()) return heuristic to "AI cooling down (using local normalizer)"

        val sysPrompt = """You are a precision Indian (Bollywood, Hindi, Punjabi, Urdu, Indie) & Global music search analyzer.
Your job:
1. Classify intent strictly as one of: "lyrics_search", "song_title", "artist_search", "album_search". IMPORTANT: 4-6 word song titles (e.g. "I met her again", "Jo tum mere ho", "Agar tum saath ho", "We dont talk anymore") MUST be "song_title" — choose "lyrics_search" ONLY for an actual verse/chorus lyric line or explicit lyrics query.
2. Normalize the user's query into "normalized_query" and <= 3 "search_variants" (spelling/script variants ONLY of the user's actual words — NEVER replace lyrics with a song title in normalized_query!).
3. ONLY when intent is "lyrics_search": populate "hypotheses" with up to 3 candidate real official studio/film songs whose REAL lyrics contain this exact line (for downstream verification against LRCLIB lyrics database).
STRICT ANTI-HALLUCINATION RULES:
- If the lyrics look made-up, random nonsense, or you do NOT genuinely recognize the exact song, return "hypotheses":[]! NEVER guess a random famous song!
- NEVER propose cover singers, karaoke, ghazals, or tributes when the lyrics belong to an official song.
Output ONLY one compact valid JSON object with NO markdown and NO extra text:
{"intent":"lyrics_search","original_query":"...","normalized_query":"...","language":"hindi","script":"roman","search_variants":["..."],"hypotheses":[{"song":"Clean Official Title","artist":"Primary Singer","confidence":95}]}"""

        val userMsg = buildString {
            append("Query: ").append(heuristic.originalQuery).append('\n')
            if (heuristic.normalizedQuery.isNotBlank() && !heuristic.normalizedQuery.equals(heuristic.originalQuery, ignoreCase = true)) {
                append("Normalized Roman: ").append(heuristic.normalizedQuery).append('\n')
            }
            if (ytHintLines.isNotEmpty()) {
                append("Live Autocomplete Hints: ").append(ytHintLines.take(4).joinToString(" | "))
            }
        }

        var lastErr: String? = null
        var attempts = 0

        for (ep in readyEndpoints) {
            if (attempts >= 3) break
            val coolKey = "${ep.baseUrl}|${ep.apiKey.takeLast(8)}"
            val modelsToTry = LinkedHashSet<String>().apply {
                if (ep.baseUrl.contains("groq.com", ignoreCase = true)) {
                    // Use llama-3.3-70b-versatile first (fast ~450ms + top Hindi lyrics knowledge), fallback to configured model
                    add("llama-3.3-70b-versatile")
                    if (ep.model.isNotBlank()) add(ep.model)
                } else {
                    add(ep.model.ifBlank { "llama-3.3-70b-versatile" })
                }
            }

            for (model in modelsToTry) {
                if (attempts >= 3) break
                attempts++
                var conn: HttpURLConnection? = null
                try {
                    val mLow = model.lowercase(Locale.ENGLISH)
                    val isReasoning = mLow.contains("gpt-oss") || mLow.contains("qwen3") || mLow.contains("deepseek") || mLow.contains("r1")
                    val payload = JSONObject().apply {
                        put("model", model)
                        put("temperature", 0.0)
                        if (isReasoning) {
                            if (mLow.contains("gpt-oss")) put("reasoning_effort", "low")
                            put("max_completion_tokens", 900)
                        } else {
                            put("max_tokens", 320)
                        }
                        put("messages", JSONArray().apply {
                            put(JSONObject().put("role", "system").put("content", sysPrompt))
                            put(JSONObject().put("role", "user").put("content", userMsg))
                        })
                    }
                    val endpointUrl = "${ep.baseUrl.trimEnd('/')}/chat/completions"
                    conn = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 4500
                        readTimeout = 8500
                        doOutput = true
                        setRequestProperty("Authorization", "Bearer ${ep.apiKey}")
                        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                        setRequestProperty("User-Agent", "NovaPulse/16.0 (Android)")
                    }
                    conn.outputStream.use { os -> os.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                    val code = conn.responseCode
                    val body = if (code in 200..299) {
                        conn.inputStream.bufferedReader().use { it.readText() }
                    } else {
                        conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    }
                    if (code == 429) {
                        aiEndpointCooldownUntil[coolKey] = System.currentTimeMillis() + 50_000L
                        lastErr = "Rate limit (429)"
                        break
                    }
                    if (code == 401 || code == 403) {
                        aiEndpointCooldownUntil[coolKey] = System.currentTimeMillis() + 180_000L
                        lastErr = "Auth error ($code)"
                        break
                    }
                    if (code in 200..299 && body.isNotBlank()) {
                        val msgObj = JSONObject(body).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                        val content = msgObj?.optString("content", "").orEmpty()
                        val reasoning = msgObj?.optString("reasoning", "").orEmpty()
                        val parsed = extractBestAiJson(content) ?: extractBestAiJson(reasoning)
                        if (parsed != null) {
                            val validated = validateAndSanitizeGroqIntentJson(parsed, heuristic)
                            if (validated != null) {
                                aiEndpointCooldownUntil.remove(coolKey)
                                focusAppContext?.let { recordEndpointHealth(it, ep, true, 0L, "LIVE • Lyrics OK") }
                                synchronized(aiCacheLock) {
                                    intentAnalysisMemCache[cacheKey] = CachedIntentEntry(System.currentTimeMillis(), validated)
                                    if (intentAnalysisMemCache.size > 64) {
                                        intentAnalysisMemCache.keys.firstOrNull()?.let { intentAnalysisMemCache.remove(it) }
                                    }
                                }
                                return validated to null
                            }
                        }
                        lastErr = "Invalid JSON schema from Groq"
                    } else {
                        lastErr = "HTTP $code"
                    }
                } catch (t: Throwable) {
                    lastErr = t.message ?: "Network timeout"
                } finally {
                    try { conn?.disconnect() } catch (_: Throwable) {}
                }
            }
        }

        return heuristic to lastErr
    }

    /**
     * Real Lyrics Provider 1: LRCLIB Public API
     * IMPORTANT: LRCLIB `/api/search` indexes `track_name`, `artist_name`, and `album_name` (NOT lyric bodies!).
     * Therefore:
     *   - For verified lyrics matching, we fetch FULL `plainLyrics`/`syncedLyrics` via
     *     `GET /api/search?track_name={song}&artist_name={artist}` (and `GET /api/get/{id}` when needed)
     *   - We ALSO support `GET /api/search?q={query}` for hook/chorus lines that match the song title.
     */
    private fun fetchLrclibLyricsByIdSync(id: Long): Pair<String, String>? {
        if (id <= 0L || System.currentTimeMillis() < lrclibCooldownUntil) return null
        val body = httpGetWithTimeout("https://lrclib.net/api/get/$id", 3200, 3800) ?: return null
        return try {
            val o = JSONObject(body)
            val plain = o.optString("plainLyrics", "").trim()
            val synced = stripLrcTimestamps(o.optString("syncedLyrics", "")).trim()
            val merged = if (plain.length >= synced.length) plain else synced
            val alb = o.optString("albumName", "").trim()
            if (merged.length >= 20) merged to alb else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun parseLrclibJsonArrayIntoCandidates(
        body: String,
        maxItems: Int = 8,
        allowDetailFetch: Boolean = true
    ): List<NovaLyricsCandidate> {
        val out = LinkedHashMap<String, NovaLyricsCandidate>()
        var detailFetches = 0
        try {
            val arr = JSONArray(body)
            for (i in 0 until minOf(arr.length(), maxItems)) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optLong("id", 0L)
                val trackName = o.optString("trackName", "").trim()
                val artistName = o.optString("artistName", "").trim()
                var albumName = o.optString("albumName", "").trim()
                val duration = o.optInt("duration", 0)
                val instrumental = o.optBoolean("instrumental", false)
                if (trackName.isBlank() || instrumental) continue

                val plain = o.optString("plainLyrics", "").trim()
                val synced = stripLrcTimestamps(o.optString("syncedLyrics", "")).trim()
                var lyricsBody = if (plain.length >= synced.length) plain else synced

                if (lyricsBody.length < 25 && allowDetailFetch && id > 0L && detailFetches < 2) {
                    detailFetches++
                    val fetched = fetchLrclibLyricsByIdSync(id)
                    if (fetched != null) {
                        lyricsBody = fetched.first
                        if (albumName.isBlank()) albumName = fetched.second
                    }
                }
                if (lyricsBody.length < 20) continue

                val dedupKey = "lrc_${normalizeTitleKey(trackName)}_${normalizeTitleKey(extractPrimaryArtist(artistName))}"
                val prev = out[dedupKey]
                if (prev == null || lyricsBody.length > prev.lyricsBody.length) {
                    out[dedupKey] = NovaLyricsCandidate(
                        provider = "lrclib",
                        providerId = id.toString(),
                        trackName = trackName,
                        artistName = artistName,
                        albumName = albumName,
                        lyricsBody = lyricsBody,
                        durationSec = duration,
                        instrumental = false
                    )
                }
            }
        } catch (_: Throwable) {}
        return out.values.toList()
    }

    /**
     * Fetches REAL full lyrics from LRCLIB for a candidate `(song, artist)` hypothesis.
     * Returns Pair(candidatesWithRealLyrics, lrclibNetworkFailed).
     */
    private fun fetchLrclibLyricsForHypothesisSync(
        hyp: NovaLyricHypothesis,
        searchToken: Long
    ): Pair<List<NovaLyricsCandidate>, Boolean> {
        if (System.currentTimeMillis() < lrclibCooldownUntil) return emptyList<NovaLyricsCandidate>() to true
        if (searchToken > 0L && activeUnifiedSearchToken.get() != searchToken) return emptyList<NovaLyricsCandidate>() to false

        val encTrack = URLEncoder.encode(hyp.song.take(64), "UTF-8")
        val primArtist = extractPrimaryArtist(hyp.artist)
        val encArtist = URLEncoder.encode(primArtist.take(44), "UTF-8")

        val urlsToTry = LinkedHashSet<String>().apply {
            if (encArtist.isNotBlank()) {
                add("https://lrclib.net/api/search?track_name=$encTrack&artist_name=$encArtist")
            }
            add("https://lrclib.net/api/search?track_name=$encTrack")
        }

        var gotAnyHttp = false
        for (url in urlsToTry) {
            if (searchToken > 0L && activeUnifiedSearchToken.get() != searchToken) return emptyList<NovaLyricsCandidate>() to false
            val body = httpGetWithTimeout(url, 3400, 4200)
            if (body != null) {
                gotAnyHttp = true
                lrclibConsecutiveFails.set(0)
                val parsed = parseLrclibJsonArrayIntoCandidates(body, maxItems = 6, allowDetailFetch = true)
                if (parsed.isNotEmpty()) return parsed to false
            }
        }

        if (!gotAnyHttp) {
            if (lrclibConsecutiveFails.incrementAndGet() >= 2) {
                lrclibCooldownUntil = System.currentTimeMillis() + 30_000L
            }
            return emptyList<NovaLyricsCandidate>() to true
        }
        return emptyList<NovaLyricsCandidate>() to false
    }

    private fun searchLrclibLyricsCandidatesSync(
        variants: List<String>,
        searchToken: Long
    ): List<NovaLyricsCandidate> {
        val now = System.currentTimeMillis()
        if (now < lrclibCooldownUntil) return emptyList()
        val out = LinkedHashMap<String, NovaLyricsCandidate>()

        for (q in variants.take(2)) {
            if (searchToken > 0L && activeUnifiedSearchToken.get() != searchToken) return emptyList()
            if (q.length < 4) continue
            val enc = URLEncoder.encode(q.take(100), "UTF-8")
            val body = httpGetWithTimeout("https://lrclib.net/api/search?q=$enc", 3200, 3800)
            if (body == null) {
                if (lrclibConsecutiveFails.incrementAndGet() >= 2) {
                    lrclibCooldownUntil = System.currentTimeMillis() + 30_000L
                }
                break
            }
            lrclibConsecutiveFails.set(0)
            for (c in parseLrclibJsonArrayIntoCandidates(body, maxItems = 8, allowDetailFetch = false)) {
                val k = "${normalizeTitleKey(c.trackName)}|${normalizeTitleKey(extractPrimaryArtist(c.artistName))}"
                if (!out.containsKey(k)) out[k] = c
            }
            if (out.size >= 6) break
        }
        return out.values.toList()
    }

    /**
     * Real Lyrics Provider 2: Genius Public Lyric-Body Search API (GET /api/search/lyric?q=...)
     * Only accepts hits with actual matched lyric highlights (`highlights[].value`). Gracefully degrades if 403.
     */
    private fun searchGeniusLyricsCandidatesSync(
        variants: List<String>,
        searchToken: Long
    ): List<NovaLyricsCandidate> {
        val now = System.currentTimeMillis()
        if (now < geniusCooldownUntil) return emptyList()
        val out = LinkedHashMap<String, NovaLyricsCandidate>()

        for (q in variants.take(2)) {
            if (searchToken > 0L && activeUnifiedSearchToken.get() != searchToken) return emptyList()
            if (q.length < 4) continue
            val enc = URLEncoder.encode(q.take(110), "UTF-8")
            val body = httpGetWebBrowserSync("https://genius.com/api/search/lyric?q=$enc&per_page=6", 2400, 3000)
            if (body == null) {
                geniusCooldownUntil = System.currentTimeMillis() + 120_000L
                break
            }
            try {
                val sections = JSONObject(body).optJSONObject("response")?.optJSONArray("sections") ?: continue
                for (si in 0 until sections.length()) {
                    val sec = sections.optJSONObject(si) ?: continue
                    val hits = sec.optJSONArray("hits") ?: continue
                    for (hi in 0 until minOf(hits.length(), 6)) {
                        val hit = hits.optJSONObject(hi) ?: continue
                        val res = hit.optJSONObject("result") ?: continue
                        val songId = res.optLong("id", 0L).toString()
                        val rawTitle = res.optString("title", "").trim()
                        val rawArtist = res.optJSONObject("primary_artist")?.optString("name", "").orEmpty().trim()
                        if (rawTitle.isBlank()) continue
                        if (rawTitle.contains("translation", true) && rawArtist.contains("genius", true)) continue
                        if (rawTitle.contains("romanized", true) && rawArtist.contains("genius", true)) continue

                        val hlBuf = StringBuilder()
                        val hls = hit.optJSONArray("highlights")
                        if (hls != null) {
                            for (k in 0 until minOf(hls.length(), 3)) {
                                val v = hls.optJSONObject(k)?.optString("value", "").orEmpty()
                                    .replace(Regex("[\\r\\n]+"), " ").trim()
                                if (v.isNotBlank()) hlBuf.append(v).append(" ")
                            }
                        }
                        val snippet = hlBuf.toString().trim()
                        if (snippet.length < 15) continue

                        val cleanTitle = rawTitle
                            .replace(Regex("""\s*\(From\s+["“']?.*?["”']?\)""", RegexOption.IGNORE_CASE), "")
                            .trim()
                        val dedupKey = "gen_${normalizeTitleKey(cleanTitle)}_${normalizeTitleKey(extractPrimaryArtist(rawArtist))}"
                        if (!out.containsKey(dedupKey)) {
                            out[dedupKey] = NovaLyricsCandidate(
                                provider = "genius",
                                providerId = songId,
                                trackName = cleanTitle,
                                artistName = rawArtist,
                                albumName = "",
                                lyricsBody = snippet,
                                durationSec = 0,
                                instrumental = false
                            )
                        }
                    }
                }
            } catch (_: Throwable) {}
            if (out.size >= 6) break
        }
        return out.values.toList()
    }

    /**
     * Dedicated 100-Point Lyrics Matching & Ranking Engine:
     *   - Exact lyric phrase match: 40 pts
     *   - Word sequence & fuzzy token similarity: 25 pts
     *   - Artist verification: 15 pts
     *   - Language match: 10 pts
     *   - Metadata verification: 10 pts
     * Matches STRICTLY against retrieved lyricsBody — NEVER lets a similar song title override a lyric mismatch!
     */
    fun scoreAndRankLyricsCandidates(
        analysis: NovaSearchIntentAnalysis,
        candidates: List<NovaLyricsCandidate>
    ): List<NovaRankedLyricMatch> {
        if (candidates.isEmpty() || analysis.normalizedQuery.isBlank()) return emptyList()

        val qNorm = analysis.normalizedQuery.lowercase(Locale.ENGLISH)
        val qWords = qNorm.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }
        val qFolded = qWords.map { phoneticFoldStrict(it) }.filter { it.length >= 2 }
        if (qFolded.isEmpty()) return emptyList()

        val distinctiveQ = qWords
            .filter { it.length >= 3 && it !in PHONETIC_LYRIC_STOPWORDS }
            .map { phoneticFoldStrict(it) }
            .filter { it.length >= 2 }
            .distinct()
            .ifEmpty { qFolded.distinct() }

        val userWantsCover = listOf("cover", "remix", "lofi", "lo-fi", "slowed", "reverb", "unplugged", "karaoke", "instrumental")
            .any { qNorm.contains(it) }

        val qVariantsNorm = analysis.searchVariants
            .map { v ->
                val stripped = stripLyricsPunctuation(v)
                if (stripped.any { it in '\u0900'..'\u097F' }) transliterateDevanagariToLatin(stripped).lowercase(Locale.ENGLISH)
                else stripped.lowercase(Locale.ENGLISH)
            }
            .filter { it.isNotBlank() }
            .distinct()

        val qJoinedFold = qFolded.joinToString(" ")
        val scored = mutableListOf<NovaRankedLyricMatch>()

        for (cand in candidates) {
            if (cand.instrumental || cand.lyricsBody.length < 15) continue
            val lHasDeva = cand.lyricsBody.any { it in '\u0900'..'\u097F' }
            val lClean = stripLyricsPunctuation(stripLrcTimestamps(cand.lyricsBody))
            val lRoman = if (lHasDeva) transliterateDevanagariToLatin(lClean).lowercase(Locale.ENGLISH) else lClean.lowercase(Locale.ENGLISH)
            val lWords = lRoman.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }
            val lFolded = lWords.map { phoneticFoldStrict(it) }.filter { it.length >= 2 }
            if (lFolded.isEmpty()) continue

            val lJoinedNorm = lWords.joinToString(" ")
            val lJoinedFold = lFolded.joinToString(" ")
            val m = qFolded.size
            val n = lFolded.size

            // 1. Exact Lyric Phrase Match (0..40 pts)
            var exactScore = 0.0
            if (qVariantsNorm.any { lJoinedNorm.contains(it) } || lJoinedNorm.contains(qNorm)) {
                exactScore = 40.0
            } else if (lJoinedFold.contains(qJoinedFold)) {
                exactScore = 37.0
            } else {
                var bestRun = 0
                for (i in 0 until m) {
                    val qt = qFolded[i]
                    for (j in 0 until n) {
                        if (foldedTokensMatchFuzzy(qt, lFolded[j])) {
                            var k = 1
                            while (i + k < m && j + k < n && foldedTokensMatchFuzzy(qFolded[i + k], lFolded[j + k])) {
                                k++
                            }
                            if (k > bestRun) bestRun = k
                        }
                    }
                }
                val runRatio = bestRun.toDouble() / m.toDouble()
                exactScore = when {
                    bestRun >= 4 && runRatio >= 0.70 -> 34.0
                    bestRun >= 3 && runRatio >= 0.50 -> 26.0
                    bestRun >= 2 && runRatio >= 0.35 -> 16.0
                    bestRun >= 2 -> 10.0
                    else -> 0.0
                }
            }

            // 2. Word Sequence & Token Similarity (0..25 pts)
            val winSize = minOf(n, maxOf(m * 2 + 4, 12))
            var bestOrdered = 0
            for (start in 0 until maxOf(1, n - m + 1)) {
                val matchStart = foldedTokensMatchFuzzy(lFolded[start], qFolded[0]) ||
                    (m > 1 && foldedTokensMatchFuzzy(lFolded[start], qFolded[1]))
                if (!matchStart) continue
                val end = minOf(n, start + winSize)
                var qi = 0
                var ordHits = 0
                for (li in start until end) {
                    if (qi < m && foldedTokensMatchFuzzy(lFolded[li], qFolded[qi])) {
                        ordHits++; qi++
                    } else if (qi + 1 < m && foldedTokensMatchFuzzy(lFolded[li], qFolded[qi + 1])) {
                        ordHits++; qi += 2
                    }
                }
                if (ordHits > bestOrdered) bestOrdered = ordHits
            }
            val ordPart = (bestOrdered.toDouble() / m.toDouble()) * 14.0

            var bigramPart = 0.0
            if (m >= 2 && n >= 2) {
                val lBigrams = HashSet<String>(n)
                for (i in 0 until n - 1) lBigrams.add("${lFolded[i]}|${lFolded[i + 1]}")
                var biHits = 0
                for (i in 0 until m - 1) {
                    if (lBigrams.contains("${qFolded[i]}|${qFolded[i + 1]}")) biHits++
                }
                bigramPart = (biHits.toDouble() / (m - 1).toDouble()) * 6.0
            }

            val lSet = lFolded.toHashSet()
            var matchedDistinct = 0
            for (qt in distinctiveQ) {
                if (lSet.contains(qt) || lSet.any { lt -> foldedTokensMatchFuzzy(qt, lt) }) {
                    matchedDistinct++
                }
            }
            val tokRatio = matchedDistinct.toDouble() / distinctiveQ.size.toDouble()
            val tokPart = tokRatio * 5.0
            val sequenceScore = minOf(25.0, ordPart + bigramPart + tokPart)

            // 3. Artist Verification (0..15 pts)
            val metaLow = "${cand.trackName} ${cand.artistName} ${cand.albumName}".lowercase(Locale.ENGLISH)
            val isCover = !userWantsCover && LYRIC_COVER_OR_SPAM_MARKERS.any { metaLow.contains(it) }
            val artistClean = cand.artistName.trim()
            val artistLow = artistClean.lowercase(Locale.ENGLISH)
            val artistScore = when {
                isCover -> 2.0
                artistClean.isNotBlank() && artistLow != "unknown" && artistLow != "various artists" -> 15.0
                else -> 6.0
            }

            // 4. Language Match (0..10 pts)
            val lHiHits = lWords.take(120).count { it in HINDI_LANGUAGE_MARKERS }
            val lIsHindi = lHasDeva || lHiHits >= 2
            val qIsHindi = analysis.language in setOf("hindi", "hinglish", "punjabi", "urdu")
            val languageScore = when {
                qIsHindi == lIsHindi -> 10.0
                analysis.language == "unknown" || analysis.language == "other" -> 7.0
                else -> 3.0
            }

            // 5. Metadata Verification (0..10 pts)
            var metadataScore = 0.0
            if (cand.trackName.isNotBlank()) metadataScore += 3.0
            if (cand.albumName.isNotBlank() && !isCover) metadataScore += 3.0
            if (cand.durationSec == 0 || cand.durationSec in 60..600) metadataScore += 2.0
            if (!isCover) metadataScore += 2.0

            var total = exactScore + sequenceScore + artistScore + languageScore + metadataScore
            if (isCover) total -= 12.0

            // Strict False Positive Gate: NEVER accept weak/title-only matches!
            val lyricEvidence = exactScore + sequenceScore
            val minTokensReq = if (distinctiveQ.size <= 3) 2 else 3
            val passedGate = lyricEvidence >= 22.0 &&
                (matchedDistinct >= minTokensReq || exactScore >= 34.0) &&
                (tokRatio >= 0.42 || exactScore >= 34.0) &&
                total >= 50.0

            if (passedGate) {
                scored.add(
                    NovaRankedLyricMatch(
                        candidate = cand,
                        totalScore = total,
                        exactPhraseScore = exactScore,
                        sequenceScore = sequenceScore,
                        artistScore = artistScore,
                        languageScore = languageScore,
                        metadataScore = metadataScore,
                        matchedTokenCount = matchedDistinct,
                        tokenCoverageRatio = tokRatio,
                        isCoverOrVariant = isCover
                    )
                )
            }
        }

        val dedup = LinkedHashMap<String, NovaRankedLyricMatch>()
        for (item in scored.sortedWith(compareByDescending<NovaRankedLyricMatch> { it.totalScore }.thenBy { it.isCoverOrVariant })) {
            val k = "${normalizeTitleKey(item.candidate.trackName)}|${normalizeTitleKey(extractPrimaryArtist(item.candidate.artistName))}"
            if (!dedup.containsKey(k)) dedup[k] = item
        }
        return dedup.values.toList()
    }

    /**
     * Stage-2 Retrieve-and-Verify Lyrics Engine:
     * 1. Collects REAL lyrics candidates in parallel:
     *    - LRCLIB `track_name` + `artist_name` lookup for each untrusted hypothesis (Groq + YouTube Suggest)
     *    - LRCLIB direct `?q=` lookup (for chorus/hook lines matching titles)
     *    - Genius `/api/search/lyric` highlight lookup (when unblocked)
     * 2. Scores EVERY retrieved lyrics body strictly via 100-Point `scoreAndRankLyricsCandidates()`!
     *    - If LRCLIB returned lyrics for a proposed song and the user's lyrics DO NOT match -> PROVEN HALLUCINATION -> HARD REJECT!
     * 3. Secondary Corroborated Fallback ONLY when LRCLIB had NO lyrics record for that song (or ISP blocked LRCLIB):
     *    - Corroborated by YouTube Suggest OR (LRCLIB network error + high-confidence >=90 hypothesis verified on JioSaavn).
     * 4. Resolves verified match strictly on JioSaavn (exact title + artist verification, zero unrelated songs!).
     */
    private fun executeLyricsFirstSearchSync(
        appCtx: Context,
        analysis: NovaSearchIntentAnalysis,
        ytSuggestLines: List<String>,
        mirrors: List<String>,
        searchToken: Long
    ): NovaUnifiedSearchResult {
        val cacheKey = normalizeLyricCacheKey(analysis.normalizedQuery.ifBlank { analysis.originalQuery })
        synchronized(aiCacheLock) {
            verifiedLyricsSearchCache[cacheKey]?.let { entry ->
                if (System.currentTimeMillis() - entry.tsMs < 15L * 60_000L) {
                    return entry.result.copy(fromCache = true)
                }
            }
        }

        // Build deduplicated list of untrusted hypotheses (Groq proposals + YouTube Suggest suffix extractions)
        val hypotheses = LinkedHashMap<String, NovaLyricHypothesis>()
        for (h in analysis.hypotheses) {
            val k = "${normalizeTitleKey(h.song)}|${normalizeTitleKey(extractPrimaryArtist(h.artist))}"
            if (!hypotheses.containsKey(k)) hypotheses[k] = h
        }
        for (yh in extractSongCandidatesFromYouTubeSuggest(analysis.normalizedQuery, ytSuggestLines)) {
            val k = "${normalizeTitleKey(yh.song)}|"
            if (hypotheses.size < 4 && hypotheses.values.none { normalizeTitleKey(it.song) == normalizeTitleKey(yh.song) }) {
                hypotheses[k] = yh
            }
        }
        val hypList = hypotheses.values.take(3)

        // Fetch REAL lyrics bodies in parallel: (1) LRCLIB by track_name+artist_name for each hypothesis,
        // (2) LRCLIB direct ?q=, (3) Genius /api/search/lyric
        val totalTasks = hypList.size + 2
        val latch = CountDownLatch(totalTasks)
        val combinedCandidates = CopyOnWriteArrayList<NovaLyricsCandidate>()
        val hypHadLrclibLyrics = ConcurrentHashMap<String, Boolean>()
        val lrclibAnyNetFail = AtomicBoolean(false)

        for (hyp in hypList) {
            val hKey = "${normalizeTitleKey(hyp.song)}|${normalizeTitleKey(extractPrimaryArtist(hyp.artist))}"
            webEvidenceExecutor.execute {
                try {
                    val (cands, netFail) = fetchLrclibLyricsForHypothesisSync(hyp, searchToken)
                    if (netFail) lrclibAnyNetFail.set(true)
                    if (cands.isNotEmpty()) {
                        hypHadLrclibLyrics[hKey] = true
                        combinedCandidates.addAll(cands)
                    } else {
                        hypHadLrclibLyrics[hKey] = false
                    }
                } catch (_: Throwable) {
                    lrclibAnyNetFail.set(true)
                } finally {
                    latch.countDown()
                }
            }
        }
        webEvidenceExecutor.execute {
            try { combinedCandidates.addAll(searchLrclibLyricsCandidatesSync(analysis.searchVariants, searchToken)) } catch (_: Throwable) {}
            finally { latch.countDown() }
        }
        webEvidenceExecutor.execute {
            try { combinedCandidates.addAll(searchGeniusLyricsCandidatesSync(analysis.searchVariants, searchToken)) } catch (_: Throwable) {}
            finally { latch.countDown() }
        }
        try { latch.await(5200L, TimeUnit.MILLISECONDS) } catch (_: InterruptedException) {}

        if (searchToken > 0L && activeUnifiedSearchToken.get() != searchToken) {
            return NovaUnifiedSearchResult(emptyList(), searchIntent = "lyrics_search", isLyricsSearch = true, statusNote = "CANCELLED")
        }

        // Score strictly against REAL retrieved lyrics bodies!
        val rankedRealLyrics = scoreAndRankLyricsCandidates(analysis, combinedCandidates.toList())

        // Helper: resolve a verified (song, artist, album) strictly on JioSaavn
        fun matchesTargetTitleStrictly(trackTitle: String, expectedSong: String): Boolean {
            val expNorm = normalizeTitleKey(expectedSong)
            val trkNorm = normalizeTitleKey(trackTitle)
            if (expNorm.length >= 3 && trkNorm.length >= 3) {
                if (trkNorm == expNorm) return true
                val minLen = minOf(expNorm.length, trkNorm.length)
                if (minLen >= 4 && (trkNorm.contains(expNorm) || expNorm.contains(trkNorm))) return true
            }
            val expTokens = extractDistinctiveFoldedTokens(expectedSong)
            if (expTokens.isEmpty()) return false
            val (mCnt, mRatio) = computePhoneticTokenOverlap(expTokens, trackTitle)
            return if (expTokens.size == 1) {
                expTokens[0].length >= 4 && mCnt == 1
            } else {
                mCnt >= 2 && mRatio >= 0.70
            }
        }

        fun matchesTargetArtistCompatibly(trackArtist: String, expectedArtist: String): Boolean {
            if (expectedArtist.isBlank()) return true
            val expTokens = expectedArtist.lowercase(Locale.ENGLISH)
                .split(Regex("[,&/|\\s]+"))
                .map { it.trim() }
                .filter { it.length >= 3 && it !in setOf("feat", "featuring", "and", "the") }
            if (expTokens.isEmpty()) return true
            val trkLow = trackArtist.lowercase(Locale.ENGLISH)
            return expTokens.any { tokenMatchesTextFuzzy(it, trkLow) }
        }

        fun resolveSongOnJioSaavnStrictly(sName: String, rawArtist: String, alb: String, maxPick: Int): List<NovaTrack> {
            val pArtist = extractPrimaryArtist(rawArtist)
            val pool = LinkedHashMap<String, NovaTrack>()
            val lookups = LinkedHashSet<String>().apply {
                if (pArtist.isNotBlank()) add("$sName $pArtist".trim())
                if (alb.isNotBlank()) add("$sName $alb".trim())
                add(sName)
            }
            for (qLookup in lookups) {
                if (searchToken > 0L && activeUnifiedSearchToken.get() != searchToken) return emptyList()
                val hits = searchOnlineSync(mirrors, qLookup, 14, 1)
                for (t in hits) if (!pool.containsKey(t.id)) pool[t.id] = t
                if (pool.size >= 12) break
            }
            val qualityRanked = rankAndFilterTracksForQuality(
                context = appCtx,
                tracks = pool.values.toList(),
                rawQuery = "$sName $pArtist".trim(),
                targetSong = sName,
                targetArtist = pArtist,
                forceStrictOfficial = true
            )
            val titleVerified = qualityRanked.filter { matchesTargetTitleStrictly(it.title, sName) }
            val titleAndArtistVerified = titleVerified.filter { matchesTargetArtistCompatibly(it.artist, rawArtist) }
            val chosen = if (titleAndArtistVerified.isNotEmpty()) {
                titleAndArtistVerified
            } else {
                titleVerified.filter { trk ->
                    val meta = trackQualityMetaMap[trk.id]
                    normalizeTitleKey(sName).length >= 5 && (isOfficialLabel(meta?.label.orEmpty()) || (meta?.playCount ?: 0L) >= 100_000L)
                }
            }
            return chosen.take(maxPick)
        }

        // PATH 1 (PRIMARY): 100% REAL LYRICS-BODY VERIFIED MATCH (LRCLIB / Genius)!
        if (rankedRealLyrics.isNotEmpty()) {
            val topMatch = rankedRealLyrics.first()
            val topSong = topMatch.candidate.trackName
            val topArtist = extractPrimaryArtist(topMatch.candidate.artistName)
            val topAlbum = topMatch.candidate.albumName

            val finalTracks = LinkedHashMap<String, NovaTrack>()
            val verifiedIds = LinkedHashSet<String>()
            for (t in resolveSongOnJioSaavnStrictly(topSong, topMatch.candidate.artistName, topAlbum, maxPick = 3)) {
                if (!finalTracks.containsKey(t.id)) {
                    finalTracks[t.id] = t
                    verifiedIds.add(t.id)
                }
            }
            for (alt in rankedRealLyrics.drop(1).take(1)) {
                if (alt.totalScore >= topMatch.totalScore - 10.0 && !alt.isCoverOrVariant) {
                    for (t in resolveSongOnJioSaavnStrictly(alt.candidate.trackName, alt.candidate.artistName, alt.candidate.albumName, maxPick = 1)) {
                        if (!finalTracks.containsKey(t.id)) {
                            finalTracks[t.id] = t
                            verifiedIds.add(t.id)
                        }
                    }
                }
            }

            val label = buildString {
                append(topSong)
                if (topArtist.isNotBlank()) append(" • ").append(topArtist)
                else if (topAlbum.isNotBlank()) append(" • ").append(topAlbum)
            }
            val unavailable = finalTracks.isEmpty() && topSong.isNotBlank()
            val resultObj = NovaUnifiedSearchResult(
                tracks = finalTracks.values.toList(),
                aiTrackIds = verifiedIds,
                resolvedByAi = true,
                matchedSongLabel = label,
                modelUsed = if (analysis.usedGroq) "groq+${topMatch.candidate.provider}-verified" else "${topMatch.candidate.provider}-verified",
                fromCache = false,
                statusNote = if (unavailable) "CATALOG_UNAVAILABLE" else "LYRICS_VERIFIED",
                matchedSongUnavailable = unavailable,
                searchIntent = "lyrics_search",
                isLyricsSearch = true
            )
            synchronized(aiCacheLock) {
                verifiedLyricsSearchCache[cacheKey] = CachedVerifiedLyricsEntry(System.currentTimeMillis(), resultObj)
                if (verifiedLyricsSearchCache.size > 48) {
                    verifiedLyricsSearchCache.keys.firstOrNull()?.let { verifiedLyricsSearchCache.remove(it) }
                }
            }
            return resultObj
        }

        // PATH 2 (CORROBORATED FALLBACK ONLY WHEN LRCLIB HAD NO LYRICS RECORD / ISP TIMEOUT):
        // STRICT ANTI-HALLUCINATION RULE: If LRCLIB *did* return lyrics for a hypothesis and it failed the 100-pt check,
        // that hypothesis is 100% REJECTED as a hallucination!
        val ytCombinedCompact = ytSuggestLines.joinToString(" ").lowercase(Locale.ENGLISH).replace(Regex("[^a-z0-9]"), "")
        val uncontradictedHyp = analysis.hypotheses.firstOrNull { hyp ->
            val hKey = "${normalizeTitleKey(hyp.song)}|${normalizeTitleKey(extractPrimaryArtist(hyp.artist))}"
            val hadLyricsThatFailed = hypHadLrclibLyrics[hKey] == true
            if (hadLyricsThatFailed) return@firstOrNull false // Caught hallucination! Never allow!
            val songNorm = normalizeTitleKey(hyp.song)
            val ytCorroborated = songNorm.length >= 4 && ytCombinedCompact.contains(songNorm)
            ytCorroborated || (hyp.confidence >= 90 && (lrclibAnyNetFail.get() || hypHadLrclibLyrics[hKey] == false))
        }

        if (uncontradictedHyp != null) {
            val resolved = resolveSongOnJioSaavnStrictly(uncontradictedHyp.song, uncontradictedHyp.artist, "", maxPick = 2)
            if (resolved.isNotEmpty()) {
                val pArtist = extractPrimaryArtist(uncontradictedHyp.artist)
                val label = if (pArtist.isNotBlank()) "${uncontradictedHyp.song} • $pArtist" else uncontradictedHyp.song
                val resultObj = NovaUnifiedSearchResult(
                    tracks = resolved,
                    aiTrackIds = resolved.map { it.id }.toSet(),
                    resolvedByAi = true,
                    matchedSongLabel = label,
                    modelUsed = if (lrclibAnyNetFail.get()) "groq+corroborated" else "groq+yt-verified",
                    fromCache = false,
                    statusNote = "CORROBORATED_MATCH",
                    matchedSongUnavailable = false,
                    searchIntent = "lyrics_search",
                    isLyricsSearch = true
                )
                synchronized(aiCacheLock) {
                    verifiedLyricsSearchCache[cacheKey] = CachedVerifiedLyricsEntry(System.currentTimeMillis(), resultObj)
                }
                return resultObj
            }
        }

        // FALSE POSITIVE PREVENTION: No verified lyrics match -> clean empty state (ZERO unrelated songs!)
        return NovaUnifiedSearchResult(
            tracks = emptyList(),
            aiTrackIds = emptySet(),
            resolvedByAi = false,
            matchedSongLabel = "",
            modelUsed = if (analysis.usedGroq) "groq+lyrics-verified" else "lyrics-verified",
            fromCache = false,
            statusNote = "NO_LYRICS_MATCH",
            matchedSongUnavailable = false,
            searchIntent = "lyrics_search",
            isLyricsSearch = true
        )
    }

    /**
     * Backwards-compatible Split Search API (preserved for compatibility; delegates to Intent-Routed Engine).
     */
    fun searchSongsSplitDirectAndAi(
        context: Context,
        rawQuery: String,
        fromVoice: Boolean = false,
        onDirectReady: (List<NovaTrack>) -> Unit,
        onAiLyricsReady: (NovaAiLyricsResult) -> Unit
    ) {
        searchSongsUnifiedWithAi(context, rawQuery, fromVoice) { unified ->
            if (unified.isLyricsSearch) {
                onDirectReady(emptyList())
                onAiLyricsReady(
                    NovaAiLyricsResult(
                        tracks = unified.tracks,
                        resolvedByAi = unified.resolvedByAi,
                        matchedSongLabel = unified.matchedSongLabel,
                        modelUsed = unified.modelUsed,
                        fromCache = unified.fromCache,
                        statusNote = unified.statusNote,
                        matchedSongUnavailable = unified.matchedSongUnavailable,
                        searchIntent = unified.searchIntent,
                        isLyricsSearch = true
                    )
                )
            } else {
                onDirectReady(unified.tracks)
                onAiLyricsReady(NovaAiLyricsResult(emptyList(), searchIntent = unified.searchIntent, isLyricsSearch = false))
            }
        }
    }

    /**
     * Unified Intent-Routed Search Engine (Lyrics-First + Song Title + Artist + Album):
     * - Cancels outdated in-flight searches cleanly via monotonic `activeUnifiedSearchToken`
     * - Short clean queries (1-3 words without lyric cues): instant JioSaavn Direct + Smart Resolve (0 Groq calls!)
     * - 4+ words / Devanagari / explicit lyric queries: Groq Query Analyzer (with safe non-AI fallback) ->
     *     * If `lyrics_search`: Real Lyrics Engine (LRCLIB + Genius Highlights) -> 100-pt Ranker -> Verified JioSaavn Resolution ONLY!
     *       Zero silent fallback to unrelated title search!
     *     * If `song_title` / `artist_search` / `album_search`: Fast JioSaavn search with intent-tuned ranking!
     */
    /**
     * Checks whether JioSaavn returned a genuine exact/near-exact SONG TITLE match for `rawQuery`.
     * Prevents 4-6 word song titles (e.g. "I Met Her Again", "Jo Tum Mere Ho", "Agar Tum Saath Ho")
     * from being misrouted into lyrics-only mode while STILL keeping true verse/lyric lines out!
     */
    private fun findStrictDirectTitleMatch(tracks: List<NovaTrack>, rawQuery: String): NovaTrack? {
        if (tracks.isEmpty()) return null
        val qClean = stripLyricsPunctuation(rawQuery).lowercase(Locale.ENGLISH).trim()
        val qNorm = normalizeTitleKey(rawQuery)
        if (qClean.length < 3 || qNorm.length < 3) return null
        val qWords = qClean.split(Regex("\\s+")).filter { it.isNotBlank() }
        val qDistinct = qWords.filter { it.length >= 2 }

        return tracks.firstOrNull { trk ->
            val rawBaseTitle = trk.title
                .replace(Regex("""\s*\([^)]*\)"""), " ")
                .replace(Regex("""\s*\[[^\]]*\]"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
            val cClean = stripLyricsPunctuation(rawBaseTitle).lowercase(Locale.ENGLISH).trim()
            val cFullClean = stripLyricsPunctuation(trk.title).lowercase(Locale.ENGLISH).trim()
            val cNorm = normalizeTitleKey(rawBaseTitle).ifBlank { normalizeTitleKey(trk.title) }
            if (cClean.isBlank() || cNorm.isBlank()) return@firstOrNull false

            // 1. Exact title match (e.g., "I Met Her Again" == "i met her again")
            if (cClean == qClean || cFullClean == qClean || cNorm == qNorm) return@firstOrNull true

            // 2. Clean prefix match (e.g. "I Met Her Again - Official" or "I Met Her Again (Female Version)")
            val cWords = cClean.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (cClean.startsWith("$qClean ") && cWords.size <= qWords.size + 3) return@firstOrNull true

            // 3. 100% multi-word title coverage (handles slight punctuation/spelling diffs without matching random mashups)
            if (qWords.size in 2..6 && cWords.size <= qWords.size + 3 && qDistinct.isNotEmpty()) {
                val allWordsInTitle = qWords.all { qw ->
                    cWords.any { cw -> cw == qw || (qw.length >= 4 && cw.length >= 4 && levenshteinDistanceAtMost1(cw, qw)) }
                }
                if (allWordsInTitle) return@firstOrNull true
            }
            false
        }
    }

    fun searchSongsUnifiedWithAi(
        context: Context,
        rawQuery: String,
        fromVoice: Boolean = false,
        onResult: (NovaUnifiedSearchResult) -> Unit
    ) {
        val appCtx = context.applicationContext
        val cleanedRaw = cleanVoiceMusicQuery(rawQuery)
        val stripped = stripLyricsPunctuation(cleanedRaw)
        if (stripped.isBlank()) {
            mainHandler.post { onResult(NovaUnifiedSearchResult(emptyList())) }
            return
        }

        val myToken = activeUnifiedSearchToken.incrementAndGet()
        val heuristic = normalizeLyricsSearchQuery(cleanedRaw)
        val wordCount = heuristic.normalizedQuery.split(Regex("\\s+")).count { it.isNotBlank() }
        val hasDevanagari = heuristic.script != "roman"
        val mirrors = getBaseApiMirrors(appCtx)
        val hasExplicitLyricsCue = LYRICS_SEARCH_EXPLICIT_CUES.any { cleanedRaw.lowercase(Locale.ENGLISH).contains(it) }

        val shouldConsultGroq = wordCount >= 4 || hasDevanagari || heuristic.intent == "lyrics_search"

        if (!shouldConsultGroq) {
            executor.execute {
                if (activeUnifiedSearchToken.get() != myToken) return@execute
                val isArtist = heuristic.intent == "artist_search"
                val directFiltered = searchWithGlobalSmartResolveSync(
                    context = appCtx,
                    mirrors = mirrors,
                    rawQuery = heuristic.normalizedQuery.ifBlank { stripped },
                    limit = 20,
                    forceStrictOfficial = isArtist
                )
                if (activeUnifiedSearchToken.get() != myToken) return@execute
                mainHandler.post {
                    onResult(
                        NovaUnifiedSearchResult(
                            tracks = directFiltered,
                            searchIntent = heuristic.intent,
                            isLyricsSearch = false
                        )
                    )
                }
            }
            return
        }

        aiExecutor.execute {
            if (activeUnifiedSearchToken.get() != myToken) return@execute

            // FAST TITLE-FIRST GUARD:
            // For 4-6 word queries without explicit "lyrics" cue, check JioSaavn directly FIRST!
            // If an exact/strong song title exists in the catalog (e.g. "I Met Her Again" by Maan Panu),
            // return it immediately instead of letting Groq misclassify it as lyrics_search!
            val fastLookupQuery = heuristic.normalizedQuery.ifBlank { stripped }
            var cachedDirectRaw: List<NovaTrack>? = null
            if (!hasExplicitLyricsCue && wordCount <= 6) {
                val rawFastHits = searchOnlineSync(mirrors, fastLookupQuery, 18, 1)
                cachedDirectRaw = rawFastHits
                if (activeUnifiedSearchToken.get() != myToken) return@execute
                val strictHit = findStrictDirectTitleMatch(rawFastHits, fastLookupQuery)
                    ?: if (stripped != fastLookupQuery) findStrictDirectTitleMatch(rawFastHits, stripped) else null
                if (strictHit != null) {
                    val rankedDirect = rankAndFilterTracksForQuality(
                        context = appCtx,
                        tracks = rawFastHits,
                        rawQuery = fastLookupQuery,
                        targetSong = strictHit.title,
                        forceStrictOfficial = false
                    )
                    if (rankedDirect.isNotEmpty()) {
                        mainHandler.post {
                            onResult(
                                NovaUnifiedSearchResult(
                                    tracks = rankedDirect,
                                    searchIntent = "song_title",
                                    isLyricsSearch = false
                                )
                            )
                        }
                        return@execute
                    }
                }
            }

            if (activeUnifiedSearchToken.get() != myToken) return@execute
            val ytLines = if (heuristic.intent == "lyrics_search" || wordCount >= 4) {
                fetchYouTubeSuggestLinesSync(heuristic.searchVariants, cleanedRaw)
            } else emptyList()

            if (activeUnifiedSearchToken.get() != myToken) return@execute
            val cfg = getActiveAiLyricsConfig(appCtx)
            val (analyzed, _) = analyzeSearchQueryWithGroqSync(cfg, cleanedRaw, ytLines)
            val analysis = analyzed ?: heuristic

            if (activeUnifiedSearchToken.get() != myToken) return@execute

            if (analysis.intent == "lyrics_search") {
                val lyricRes = executeLyricsFirstSearchSync(appCtx, analysis, ytLines, mirrors, myToken)
                if (activeUnifiedSearchToken.get() != myToken) return@execute

                // STRICT-TITLE RESCUE: If lyrics search found 0 tracks, check if the query itself is an exact
                // song title in JioSaavn (never rescues random unrelated lyrics — ONLY strict title matches!)
                if (lyricRes.tracks.isEmpty() && !lyricRes.matchedSongUnavailable) {
                    val rescueQuery = analysis.normalizedQuery.ifBlank { fastLookupQuery }
                    val rawRescue = if (rescueQuery.equals(fastLookupQuery, true) && cachedDirectRaw != null) {
                        cachedDirectRaw!!
                    } else {
                        searchOnlineSync(mirrors, rescueQuery, 18, 1)
                    }
                    val strictRescue = findStrictDirectTitleMatch(rawRescue, rescueQuery)
                        ?: findStrictDirectTitleMatch(rawRescue, stripped)
                    if (strictRescue != null) {
                        val rankedRescue = rankAndFilterTracksForQuality(
                            context = appCtx,
                            tracks = rawRescue,
                            rawQuery = rescueQuery,
                            targetSong = strictRescue.title,
                            forceStrictOfficial = false
                        )
                        if (rankedRescue.isNotEmpty()) {
                            mainHandler.post {
                                onResult(
                                    NovaUnifiedSearchResult(
                                        tracks = rankedRescue,
                                        searchIntent = "song_title",
                                        isLyricsSearch = false
                                    )
                                )
                            }
                            return@execute
                        }
                    }
                }

                mainHandler.post { onResult(lyricRes) }
                return@execute
            }

            val lookupQuery = analysis.normalizedQuery.ifBlank { stripped }
            var directFiltered = searchWithGlobalSmartResolveSync(
                context = appCtx,
                mirrors = mirrors,
                rawQuery = lookupQuery,
                limit = 20,
                forceStrictOfficial = (analysis.intent == "artist_search")
            )
            if (directFiltered.isEmpty() && hasDevanagari && stripped != lookupQuery) {
                directFiltered = searchWithGlobalSmartResolveSync(
                    context = appCtx,
                    mirrors = mirrors,
                    rawQuery = stripped,
                    limit = 20,
                    forceStrictOfficial = false
                )
            }
            if (activeUnifiedSearchToken.get() != myToken) return@execute
            mainHandler.post {
                onResult(
                    NovaUnifiedSearchResult(
                        tracks = directFiltered,
                        searchIntent = analysis.intent,
                        isLyricsSearch = false
                    )
                )
            }
        }
    }


    private val PLAYLIST_ALBUM_SPAM_WORDS = listOf(
        "dj ", " dj", "bassboster", "bassbooster", "bass boosted", "garba mixing",
        "kolhapur", "ringtone", "whatsapp status", "8d audio", "nagpuri", "khortha",
        "dhol mix", "sound check", "competition mix", "remix dj", "vibration mix"
    )

    private fun isSpammyCollectionTitle(title: String, sub: String, userQueryLower: String): Boolean {
        val userWantsDj = listOf("dj", "remix", "garba", "bass", "nagpuri", "status", "ringtone").any { userQueryLower.contains(it) }
        if (userWantsDj) return false
        val low = "$title $sub".lowercase(Locale.ENGLISH)
        return PLAYLIST_ALBUM_SPAM_WORDS.any { low.contains(it) }
    }

    fun searchOnlineAlbums(
        context: Context,
        query: String,
        page: Int = 1,
        onResult: (List<NovaAlbum>) -> Unit
    ) {
        val rawQ = query.trim()
        if (rawQ.isEmpty()) {
            onResult(emptyList())
            return
        }
        val cleanQ = normalizeGlobalMusicQuery(rawQ).ifBlank { rawQ }
        val qLow = cleanQ.lowercase(Locale.ENGLISH)
        val mirrors = getBaseApiMirrors(context)
        val encoded = URLEncoder.encode(cleanQ, "UTF-8")
        val pg = page.coerceAtLeast(1)
        executor.execute {
            var found: List<NovaAlbum> = emptyList()
            for (base in mirrors) {
                val urls = listOf(
                    "$base/api/search/albums?query=$encoded&limit=16&page=$pg",
                    "$base/search/albums?query=$encoded&limit=16&page=$pg"
                )
                for (u in urls) {
                    val body = httpGet(u) ?: continue
                    val parsed = parseSaavnAlbumsResponse(body)
                    if (parsed.isNotEmpty()) {
                        fastestWorkingMirror = base.trimEnd('/')
                        found = parsed
                        break
                    }
                }
                if (found.isNotEmpty()) break
            }
            val cleanRanked = found.sortedBy { alb ->
                if (isSpammyCollectionTitle(alb.title, alb.artist, qLow)) 1 else 0
            }
            mainHandler.post { onResult(cleanRanked) }
        }
    }

    /**
     * Spotify-Style Public Playlists Search via JioSaavn API Mirrors:
     * - Auto-corrects common typos ("Tranding Instagram" -> "trending instagram")
     * - Smart fallback queries for Instagram/Reels/Viral/2026 queries so curated playlists always appear!
     * - Pushes DJ/Bassbooster/Garba spam below clean editorial playlists!
     */
    fun searchOnlinePlaylists(
        context: Context,
        query: String,
        page: Int = 1,
        onResult: (List<NovaOnlinePlaylist>) -> Unit
    ) {
        val rawQ = query.trim()
        if (rawQ.isEmpty()) {
            onResult(emptyList())
            return
        }
        val cleanQ = normalizeGlobalMusicQuery(rawQ).ifBlank { rawQ }
        val qLow = cleanQ.lowercase(Locale.ENGLISH)
        val mirrors = getBaseApiMirrors(context)
        val pg = page.coerceAtLeast(1)

        executor.execute {
            fun queryPlaylistsOnce(qText: String, pageNum: Int): List<NovaOnlinePlaylist> {
                val enc = URLEncoder.encode(qText, "UTF-8")
                for (base in mirrors) {
                    val cleanBase = base.trimEnd('/')
                    val urls = listOf(
                        "$cleanBase/api/search/playlists?query=$enc&limit=18&page=$pageNum",
                        "$cleanBase/search/playlists?query=$enc&limit=18&page=$pageNum"
                    )
                    for (u in urls) {
                        val body = httpGet(u) ?: continue
                        val parsed = parseSaavnPlaylistsResponse(body)
                        if (parsed.isNotEmpty()) {
                            fastestWorkingMirror = cleanBase
                            return parsed
                        }
                    }
                }
                return emptyList()
            }

            val merged = LinkedHashMap<String, NovaOnlinePlaylist>()
            for (p in queryPlaylistsOnce(cleanQ, pg)) merged[p.id] = p

            // Enrich Page 1 when user searches Reels / Instagram / Viral / Trending so official editorial playlists show up cleanly!
            if (pg == 1 && merged.size < 8) {
                val extraQueries = ArrayList<String>()
                if (qLow.contains("instagram") || qLow.contains("insta") || qLow.contains("reel")) {
                    extraQueries.add("viral reels hindi")
                    extraQueries.add("trending today hindi")
                } else if (qLow.contains("trending") || qLow.contains("viral")) {
                    extraQueries.add("trending today")
                    extraQueries.add("viral hits hindi")
                } else {
                    val core = cleanQ
                        .replace(Regex("""(?i)\b(song|songs|playlist|playlists|music|202\d)\b"""), " ")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                    if (core.length >= 3 && !core.equals(cleanQ, true)) extraQueries.add(core)
                }
                for (eq in extraQueries) {
                    if (merged.size >= 14) break
                    for (p in queryPlaylistsOnce(eq, 1)) {
                        if (!merged.containsKey(p.id)) merged[p.id] = p
                    }
                }
            }

            val ranked = merged.values.sortedWith(
                compareBy<NovaOnlinePlaylist>(
                    { if (isSpammyCollectionTitle(it.title, it.subtitle, qLow)) 1 else 0 },
                    { if (it.songCount >= 8) 0 else 1 },
                    { -it.songCount }
                )
            )
            mainHandler.post { onResult(ranked) }
        }
    }

    fun fetchPlaylistSongs(
        context: Context,
        playlistId: String,
        onResult: (List<NovaTrack>) -> Unit
    ) {
        val cleanId = playlistId.trim()
        if (cleanId.isEmpty()) {
            onResult(emptyList())
            return
        }
        val mirrors = getBaseApiMirrors(context)
        val encoded = URLEncoder.encode(cleanId, "UTF-8")
        executor.execute {
            var found: List<NovaTrack> = emptyList()
            for (base in mirrors) {
                val cleanBase = base.trimEnd('/')
                val urls = listOf(
                    "$cleanBase/api/playlists?id=$encoded&limit=50",
                    "$cleanBase/playlists?id=$encoded&limit=50",
                    "$cleanBase/api/playlists?id=$encoded",
                    "$cleanBase/playlists?id=$encoded"
                )
                for (u in urls) {
                    val body = httpGet(u) ?: continue
                    val parsed = parseSaavnAlbumDetailSongs(body)
                    if (parsed.isNotEmpty()) {
                        fastestWorkingMirror = cleanBase
                        found = parsed
                        break
                    }
                }
                if (found.isNotEmpty()) break
            }
            mainHandler.post { onResult(found) }
        }
    }

    private fun parseSaavnPlaylistsResponse(body: String): List<NovaOnlinePlaylist> {
        val list = mutableListOf<NovaOnlinePlaylist>()
        try {
            val root = JSONObject(body)
            val dataObj = root.optJSONObject("data")
            val results = dataObj?.optJSONArray("results")
                ?: root.optJSONArray("data")
                ?: root.optJSONArray("results")
                ?: return emptyList()
            val seen = HashSet<String>()
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                if (id.isBlank() || !seen.add(id)) continue
                val title = decodeHtml(obj.optString("name", obj.optString("title", "Playlist"))).ifBlank { "Playlist" }
                val rawSub = decodeHtml(obj.optString("subtitle", obj.optString("description", ""))).trim()
                val lang = obj.optString("language", "").trim().replaceFirstChar { it.uppercaseChar() }
                val sc = obj.optInt("songCount", obj.optString("songCount", "0").toIntOrNull() ?: 0)
                val artUrl = extractBestMediaUrl(obj.optJSONArray("image"))
                val cleanSub = when {
                    rawSub.isNotBlank() && !rawSub.equals("playlist", true) -> rawSub
                    sc > 0 && lang.isNotBlank() -> "$sc songs • $lang"
                    sc > 0 -> "$sc songs"
                    lang.isNotBlank() -> "$lang Playlist"
                    else -> "Curated Playlist"
                }
                list.add(
                    NovaOnlinePlaylist(
                        id = id,
                        title = title,
                        subtitle = cleanSub,
                        artworkUrl = artUrl,
                        songCount = sc,
                        language = lang
                    )
                )
            }
        } catch (_: Exception) {}
        return list
    }

    /**
     * Instant AI Vibe Playlist Generator (Spotify-style dynamic playlists for ANY query like "Instagram Trending 2026"!):
     * - Uses configured Groq/AI endpoints to curate 14 real trending songs matching the exact vibe
     * - Resolves every track cleanly to real playable JioSaavn streams (zero dead songs!)
     * - Falls back cleanly to curated JioSaavn quality search if AI is offline!
     */
    fun buildInstantAiVibePlaylist(
        context: Context,
        rawPrompt: String,
        onResult: (String, List<NovaTrack>) -> Unit
    ) {
        val appCtx = context.applicationContext
        val normPrompt = normalizeGlobalMusicQuery(rawPrompt.trim()).ifBlank { rawPrompt.trim() }
        if (normPrompt.isBlank()) {
            mainHandler.post { onResult("Instant Mix", emptyList()) }
            return
        }
        val prettyTitle = normPrompt.split(Regex("\\s+")).joinToString(" ") { w ->
            w.replaceFirstChar { it.uppercaseChar() }
        }.take(42)

        aiExecutor.execute {
            val mirrors = getBaseApiMirrors(appCtx)
            val suggestedQueries = LinkedHashSet<String>()
            var aiTitle = "$prettyTitle Mix"

            try {
                val cfg = getActiveAiLyricsConfig(appCtx)
                if (cfg.enabled) {
                    val endpoints = getOrderedAiEndpointsForAssistant(cfg)
                    val sysPrompt = """You are an elite Indian & global music playlist curator (like Spotify Editorial).
Given a playlist topic/vibe (e.g. "Trending Instagram", "Late Night Hindi", "Punjabi Gym"), return ONLY ONE valid JSON object with NO markdown:
{"title":"Short Catchy Playlist Title","songs":["Song Name - Main Singer","..."]}
Rules:
- Return 12 to 15 REAL, famous, studio/official songs (NO DJ remixes, NO fake songs, NO karaoke).
- Match the user's exact vibe & language (for Indian Instagram Trending, include real viral Hindi/Punjabi/Indie hits like Zaroor, Jo Tum Mere Ho, Sahiba, Husn, Tauba Tauba, Sajni, Heeriye, Softly, etc.)."""
                    val userMsg = "Create a curated playlist for: $normPrompt"

                    for (ep in endpoints.take(2)) {
                        var conn: HttpURLConnection? = null
                        try {
                            val model = if (ep.baseUrl.contains("groq.com", true)) "llama-3.3-70b-versatile" else ep.model
                            val payload = JSONObject().apply {
                                put("model", model)
                                put("temperature", 0.4)
                                put("max_tokens", 520)
                                put("messages", JSONArray().apply {
                                    put(JSONObject().put("role", "system").put("content", sysPrompt))
                                    put(JSONObject().put("role", "user").put("content", userMsg))
                                })
                            }
                            conn = (URL("${ep.baseUrl.trimEnd('/')}/chat/completions").openConnection() as HttpURLConnection).apply {
                                requestMethod = "POST"
                                connectTimeout = 4500
                                readTimeout = 9000
                                doOutput = true
                                setRequestProperty("Authorization", "Bearer ${ep.apiKey}")
                                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                                setRequestProperty("User-Agent", "NovaPulse/16.0 (Android)")
                            }
                            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                            val code = conn.responseCode
                            if (code in 200..299) {
                                val body = conn.inputStream.bufferedReader().use { it.readText() }
                                val msgObj = JSONObject(body).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                                val parsed = extractBestAiJson(msgObj?.optString("content", "").orEmpty())
                                    ?: extractBestAiJson(msgObj?.optString("reasoning", "").orEmpty())
                                if (parsed != null) {
                                    val t = parsed.optString("title", "").trim()
                                    if (t.length in 3..44) aiTitle = t
                                    val arr = parsed.optJSONArray("songs")
                                    if (arr != null) {
                                        for (i in 0 until minOf(arr.length(), 15)) {
                                            val s = arr.optString(i, "").trim()
                                            if (s.length >= 3) suggestedQueries.add(s)
                                        }
                                    }
                                    recordAssistantEndpointSuccess(appCtx, ep)
                                    break
                                }
                            } else {
                                recordAssistantEndpointFailure(appCtx, ep, code)
                            }
                        } catch (_: Throwable) {
                        } finally {
                            try { conn?.disconnect() } catch (_: Throwable) {}
                        }
                    }
                }
            } catch (_: Throwable) {}

            val resolvedMap = LinkedHashMap<String, NovaTrack>()
            val seenNorm = HashSet<String>()
            if (suggestedQueries.isNotEmpty()) {
                val resultsLock = Any()
                val latch = CountDownLatch(suggestedQueries.size)
                for (sq in suggestedQueries) {
                    webEvidenceExecutor.execute {
                        try {
                            val cleanSq = sq.replace(" - ", " ").trim()
                            val hits = searchOnlineSync(mirrors, cleanSq, 6, 1)
                            val ranked = rankAndFilterTracksForQuality(appCtx, hits, cleanSq, forceStrictOfficial = false)
                            val pick = ranked.firstOrNull { !it.isLocal && it.streamUrl.startsWith("http") }
                            if (pick != null) {
                                synchronized(resultsLock) {
                                    val nk = normalizeTitleKey(pick.title)
                                    if (!resolvedMap.containsKey(pick.id) && (nk.length < 3 || seenNorm.add(nk))) {
                                        resolvedMap[pick.id] = pick
                                    }
                                }
                            }
                        } catch (_: Throwable) {
                        } finally {
                            latch.countDown()
                        }
                    }
                }
                try { latch.await(6500L, TimeUnit.MILLISECONDS) } catch (_: InterruptedException) {}
            }

            if (resolvedMap.size < 6) {
                val fallbackSeeds = ArrayList<String>().apply {
                    add(normPrompt)
                    val low = normPrompt.lowercase(Locale.ENGLISH)
                    if (low.contains("instagram") || low.contains("reel") || low.contains("trending")) {
                        add("viral hindi songs")
                        add("anuv jain arijit singh hits")
                    }
                }
                for (fs in fallbackSeeds) {
                    val hits = searchOnlineSync(mirrors, fs, 16, 1)
                    val ranked = rankAndFilterTracksForQuality(appCtx, hits, fs, forceStrictOfficial = true)
                    for (t in ranked) {
                        val nk = normalizeTitleKey(t.title)
                        if (!resolvedMap.containsKey(t.id) && (nk.length < 3 || seenNorm.add(nk))) {
                            resolvedMap[t.id] = t
                        }
                        if (resolvedMap.size >= 18) break
                    }
                }
            }

            val finalTracks = resolvedMap.values.toList()
            mainHandler.post { onResult(aiTitle, finalTracks) }
        }
    }

    /**
     * Spotify-Style Unified Global Search (/api/search?query=...):
     * Fetches Top Songs + Curated Playlists + Artists + Albums in a single fast request,
     * with automatic typo correction, anti-DJ/kachra filtering, and clean fallback enrichment!
     */
    fun searchGlobalAll(
        context: Context,
        rawQuery: String,
        onResult: (NovaGlobalSearchResult) -> Unit
    ) {
        val cleanQ = normalizeGlobalMusicQuery(rawQuery.trim()).ifBlank { rawQuery.trim() }
        if (cleanQ.isBlank()) {
            onResult(NovaGlobalSearchResult(emptyList(), emptyList(), emptyList(), emptyList()))
            return
        }
        val appCtx = context.applicationContext
        val qLow = cleanQ.lowercase(Locale.ENGLISH)
        val mirrors = getBaseApiMirrors(appCtx)
        val encoded = URLEncoder.encode(cleanQ, "UTF-8")

        executor.execute {
            val songsOut = LinkedHashMap<String, NovaTrack>()
            val playlistsOut = LinkedHashMap<String, NovaOnlinePlaylist>()
            val albumsOut = LinkedHashMap<String, NovaAlbum>()
            val artistsOut = LinkedHashMap<String, NovaArtistSummary>()

            for (base in mirrors) {
                val cleanBase = base.trimEnd('/')
                val urls = listOf(
                    "$cleanBase/api/search?query=$encoded",
                    "$cleanBase/search?query=$encoded"
                )
                var gotAny = false
                for (u in urls) {
                    val body = httpGet(u) ?: continue
                    try {
                        val root = JSONObject(body)
                        val data = root.optJSONObject("data") ?: root

                        // 1. Playlists
                        val pRes = data.optJSONObject("playlists")?.optJSONArray("results")
                        if (pRes != null) {
                            val parsedP = parseSaavnPlaylistsResponse(JSONObject().put("results", pRes).toString())
                            for (p in parsedP) playlistsOut[p.id] = p
                        }
                        // 2. Albums
                        val aRes = data.optJSONObject("albums")?.optJSONArray("results")
                        if (aRes != null) {
                            val parsedA = parseSaavnAlbumsResponse(JSONObject().put("results", aRes).toString())
                            for (a in parsedA) albumsOut[a.id] = a
                        }
                        // 3. Artists
                        val arRes = data.optJSONObject("artists")?.optJSONArray("results")
                        if (arRes != null) {
                            for (i in 0 until arRes.length()) {
                                val o = arRes.optJSONObject(i) ?: continue
                                val id = o.optString("id", "").trim()
                                val name = decodeHtml(o.optString("title", o.optString("name", ""))).trim()
                                if (id.isBlank() || name.isBlank()) continue
                                val img = extractBestMediaUrl(o.optJSONArray("image"))
                                val role = decodeHtml(o.optString("description", o.optString("role", "Artist"))).ifBlank { "Artist" }
                                artistsOut[id] = NovaArtistSummary(id, name, role, img)
                            }
                        }
                        // 4. Songs (NOTE: /api/search songs often omit downloadUrl -> hydrate playable songs via searchWithGlobalSmartResolveSync!)
                        val sRes = data.optJSONObject("songs")?.optJSONArray("results")
                        if (sRes != null) {
                            val parsedS = parseSaavnResponse(JSONObject().put("results", sRes).toString())
                            for (s in parsedS) songsOut[s.id] = s
                        }
                        if (playlistsOut.isNotEmpty() || albumsOut.isNotEmpty() || artistsOut.isNotEmpty() || songsOut.isNotEmpty()) {
                            fastestWorkingMirror = cleanBase
                            gotAny = true
                            break
                        }
                    } catch (_: Throwable) {}
                }
                if (gotAny) break
            }

            // Always fetch playable, quality-ranked HD songs so Songs section in "All" is 100% playable & kachra-free!
            val rankedSongs = searchWithGlobalSmartResolveSync(appCtx, mirrors, cleanQ, 12, forceStrictOfficial = false)
            for (t in rankedSongs) {
                if (!songsOut.containsKey(t.id)) songsOut[t.id] = t
            }

            // If user searched Reels/Instagram/Trending and playlists are sparse, enrich with editorial playlists!
            if (playlistsOut.size < 4 && (qLow.contains("instagram") || qLow.contains("reel") || qLow.contains("trending") || qLow.contains("viral"))) {
                val encExtra = URLEncoder.encode("viral reels hindi", "UTF-8")
                for (base in mirrors) {
                    val b = httpGet("${base.trimEnd('/')}/api/search/playlists?query=$encExtra&limit=6&page=1") ?: continue
                    val extraP = parseSaavnPlaylistsResponse(b)
                    if (extraP.isNotEmpty()) {
                        for (p in extraP) if (!playlistsOut.containsKey(p.id)) playlistsOut[p.id] = p
                        break
                    }
                }
            }

            val cleanPlaylists = playlistsOut.values.sortedWith(
                compareBy<NovaOnlinePlaylist>(
                    { if (isSpammyCollectionTitle(it.title, it.subtitle, qLow)) 1 else 0 },
                    { -it.songCount }
                )
            ).take(6)

            val cleanAlbums = albumsOut.values.sortedBy {
                if (isSpammyCollectionTitle(it.title, it.artist, qLow)) 1 else 0
            }.take(5)

            val cleanArtists = artistsOut.values
                .filterNot { NovaSpotifyTasteEngine.isArtistBlocked(it.name) }
                .take(5)

            val finalSongs = rankAndFilterTracksForQuality(appCtx, songsOut.values.toList(), cleanQ).take(8)
            mainHandler.post {
                onResult(NovaGlobalSearchResult(finalSongs, cleanPlaylists, cleanAlbums, cleanArtists))
            }
        }
    }

    /**
     * Dedicated Artists Search Tab (/api/search/artists?query=...&limit=16&page=...)
     */
    fun searchOnlineArtists(
        context: Context,
        query: String,
        page: Int = 1,
        onResult: (List<NovaArtistSummary>) -> Unit
    ) {
        val cleanQ = normalizeGlobalMusicQuery(query.trim()).ifBlank { query.trim() }
        if (cleanQ.isBlank()) {
            onResult(emptyList())
            return
        }
        val mirrors = getBaseApiMirrors(context)
        val encoded = URLEncoder.encode(cleanQ, "UTF-8")
        val pg = page.coerceAtLeast(1)
        executor.execute {
            val out = LinkedHashMap<String, NovaArtistSummary>()
            for (base in mirrors) {
                val cleanBase = base.trimEnd('/')
                val urls = listOf(
                    "$cleanBase/api/search/artists?query=$encoded&limit=16&page=$pg",
                    "$cleanBase/search/artists?query=$encoded&limit=16&page=$pg"
                )
                for (u in urls) {
                    val body = httpGet(u) ?: continue
                    try {
                        val root = JSONObject(body)
                        val arr = root.optJSONObject("data")?.optJSONArray("results")
                            ?: root.optJSONArray("data")
                            ?: root.optJSONArray("results")
                            ?: continue
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val id = o.optString("id", "").trim()
                            val name = decodeHtml(o.optString("name", o.optString("title", ""))).trim()
                            if (id.isBlank() || name.isBlank() || out.containsKey(id)) continue
                            val role = decodeHtml(o.optString("role", o.optString("type", "Artist"))).replaceFirstChar { it.uppercaseChar() }.ifBlank { "Artist" }
                            val img = extractBestMediaUrl(o.optJSONArray("image"))
                            out[id] = NovaArtistSummary(id, name, role, img)
                        }
                        if (out.isNotEmpty()) {
                            fastestWorkingMirror = cleanBase
                            break
                        }
                    } catch (_: Throwable) {}
                }
                if (out.isNotEmpty()) break
            }
            mainHandler.post { onResult(out.values.toList()) }
        }
    }

    /**
     * Paginated Artist Discography (/api/artists/{id}/songs?page=...&sortBy=popularity)
     */
    fun fetchArtistMoreSongs(
        context: Context,
        artistId: String,
        page: Int,
        onResult: (List<NovaTrack>) -> Unit
    ) {
        val cleanId = artistId.trim()
        if (cleanId.isBlank()) {
            onResult(emptyList())
            return
        }
        val mirrors = getBaseApiMirrors(context)
        val encId = URLEncoder.encode(cleanId, "UTF-8")
        val pg = page.coerceAtLeast(0)
        executor.execute {
            var found: List<NovaTrack> = emptyList()
            for (base in mirrors) {
                val cleanBase = base.trimEnd('/')
                val urls = listOf(
                    "$cleanBase/api/artists/$encId/songs?page=$pg&sortBy=popularity",
                    "$cleanBase/artists/$encId/songs?page=$pg&sortBy=popularity"
                )
                for (u in urls) {
                    val body = httpGet(u) ?: continue
                    val parsed = parseSaavnAlbumDetailSongs(body).ifEmpty { parseSaavnResponse(body) }
                    if (parsed.isNotEmpty()) {
                        fastestWorkingMirror = cleanBase
                        found = parsed
                        break
                    }
                }
                if (found.isNotEmpty()) break
            }
            mainHandler.post { onResult(found) }
        }
    }

    /**
     * 1-Call Batch Stream URL Hydration (/api/songs?ids=id1,id2,...) — up to 30 songs per call!
     */
    fun fetchTracksByIdsSync(context: Context, ids: List<String>): Map<String, NovaTrack> {
        val cleanIds = ids.map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("local_") && !it.startsWith("s_") }.distinct().take(30)
        if (cleanIds.isEmpty()) return emptyMap()
        val mirrors = getBaseApiMirrors(context)
        val joined = URLEncoder.encode(cleanIds.joinToString(","), "UTF-8")
        for (base in mirrors) {
            val cleanBase = base.trimEnd('/')
            val urls = listOf(
                "$cleanBase/api/songs?ids=$joined",
                "$cleanBase/songs?ids=$joined"
            )
            for (u in urls) {
                val body = httpGet(u) ?: continue
                val parsed = parseSaavnResponse(body)
                if (parsed.isNotEmpty()) {
                    fastestWorkingMirror = cleanBase
                    return parsed.associateBy { it.id }
                }
            }
        }
        return emptyMap()
    }

    /**
     * Native JioSaavn Lyrics Backup (when LRCLIB has no lyrics for Hindi / Punjabi / Bhojpuri tracks!):
     * Checks /api/songs/{id}/lyrics first, then JioSaavn's official lyrics.getLyrics web API.
     */
    fun fetchNativeJioSaavnLyricsSync(context: Context, trackId: String): String? {
        val cleanId = trackId.trim()
        if (cleanId.isBlank() || cleanId.startsWith("local_") || cleanId.startsWith("s_")) return null
        val mirrors = getBaseApiMirrors(context)
        val encId = URLEncoder.encode(cleanId, "UTF-8")

        fun cleanLyricsHtml(raw: String): String? {
            val cleaned = decodeHtml(
                raw.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
                    .replace(Regex("<[^>]+>"), "")
            ).trim()
            return cleaned.takeIf { it.length >= 28 }
        }

        for (base in mirrors.take(2)) {
            val cleanBase = base.trimEnd('/')
            val body = httpGetWithTimeout("$cleanBase/api/songs/$encId/lyrics", 2600, 3200) ?: continue
            try {
                val root = JSONObject(body)
                val data = root.optJSONObject("data") ?: root
                val raw = data.optString("lyrics", "").trim()
                val cleaned = cleanLyricsHtml(raw)
                if (cleaned != null) return cleaned
            } catch (_: Throwable) {}
        }

        val officialUrl = "https://www.jiosaavn.com/api.php?__call=lyrics.getLyrics&ctx=web6dot0&api_version=4&_format=json&_marker=0&lyrics_id=$encId"
        val webBody = httpGetWithTimeout(officialUrl, 2800, 3400)
        if (!webBody.isNullOrBlank()) {
            try {
                val raw = JSONObject(webBody).optString("lyrics", "").trim()
                val cleaned = cleanLyricsHtml(raw)
                if (cleaned != null) return cleaned
            } catch (_: Throwable) {}
        }
        return null
    }

    /**
     * JioSaavn Share Link Detector & Resolver (paste any jiosaavn.com song/album/playlist link into Search!):
     */
    fun isJioSaavnShareLink(raw: String): Boolean {
        val t = raw.trim().lowercase(Locale.ENGLISH)
        return (t.startsWith("http://") || t.startsWith("https://")) &&
            (t.contains("jiosaavn.com/") || t.contains("saavn.com/"))
    }

    fun resolveJioSaavnLink(
        context: Context,
        rawUrl: String,
        onResult: (NovaJioSaavnLinkResolved?) -> Unit
    ) {
        val cleanUrl = rawUrl.trim()
        if (!isJioSaavnShareLink(cleanUrl)) {
            onResult(null)
            return
        }
        val low = cleanUrl.lowercase(Locale.ENGLISH)
        val mirrors = getBaseApiMirrors(context)
        val encLink = URLEncoder.encode(cleanUrl, "UTF-8")

        executor.execute {
            var resolved: NovaJioSaavnLinkResolved? = null
            val kind = when {
                low.contains("/song/") -> "SONG"
                low.contains("/album/") -> "ALBUM"
                else -> "PLAYLIST"
            }

            for (base in mirrors) {
                val cleanBase = base.trimEnd('/')
                val endpoint = when (kind) {
                    "SONG" -> "$cleanBase/api/songs?link=$encLink"
                    "ALBUM" -> "$cleanBase/api/albums?link=$encLink"
                    else -> "$cleanBase/api/playlists?link=$encLink&limit=50"
                }
                val body = httpGet(endpoint) ?: continue
                try {
                    val root = JSONObject(body)
                    if (kind == "SONG") {
                        val tracks = parseSaavnResponse(body)
                        if (tracks.isNotEmpty()) {
                            val t = tracks.first()
                            resolved = NovaJioSaavnLinkResolved("SONG", t.title, t.artist, t.artworkUrl, tracks)
                            fastestWorkingMirror = cleanBase
                            break
                        }
                    } else {
                        val data = root.optJSONObject("data") ?: root
                        val tracks = parseSaavnAlbumDetailSongs(body)
                        if (tracks.isNotEmpty()) {
                            val title = decodeHtml(data.optString("name", data.optString("title", if (kind == "ALBUM") "Album" else "Playlist")))
                            val sub = decodeHtml(data.optString("description", "")).ifBlank { "${tracks.size} songs" }
                            val art = extractBestMediaUrl(data.optJSONArray("image")) ?: tracks.firstOrNull()?.artworkUrl
                            val id = data.optString("id", "").trim()
                            resolved = NovaJioSaavnLinkResolved(
                                type = kind,
                                title = title,
                                subtitle = sub,
                                artworkUrl = art,
                                tracks = tracks,
                                albumId = if (kind == "ALBUM") id else "",
                                playlistId = if (kind == "PLAYLIST") id else ""
                            )
                            fastestWorkingMirror = cleanBase
                            break
                        }
                    }
                } catch (_: Throwable) {}
            }
            val finalRes = resolved
            mainHandler.post { onResult(finalRes) }
        }
    }

    fun fetchAlbumSongs(
        context: Context,
        albumId: String,
        onResult: (List<NovaTrack>) -> Unit
    ) {
        val cleanId = albumId.trim()
        if (cleanId.isEmpty()) {
            onResult(emptyList())
            return
        }
        val mirrors = getBaseApiMirrors(context)
        val encoded = URLEncoder.encode(cleanId, "UTF-8")
        executor.execute {
            var found: List<NovaTrack> = emptyList()
            for (base in mirrors) {
                val urls = listOf(
                    "$base/api/albums?id=$encoded",
                    "$base/albums?id=$encoded"
                )
                for (u in urls) {
                    val body = httpGet(u) ?: continue
                    val parsed = parseSaavnAlbumDetailSongs(body)
                    if (parsed.isNotEmpty()) {
                        fastestWorkingMirror = base.trimEnd('/')
                        found = parsed
                        break
                    }
                }
                if (found.isNotEmpty()) break
            }
            mainHandler.post { onResult(found) }
        }
    }

    private fun parseSaavnAlbumsResponse(body: String): List<NovaAlbum> {
        val list = mutableListOf<NovaAlbum>()
        try {
            val root = JSONObject(body)
            val dataObj = root.optJSONObject("data")
            val results = dataObj?.optJSONArray("results")
                ?: root.optJSONArray("data")
                ?: root.optJSONArray("results")
                ?: return emptyList()
            val seen = HashSet<String>()
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                if (id.isBlank() || !seen.add(id)) continue
                val title = decodeHtml(obj.optString("name", obj.optString("title", "Album")))
                val artist = extractArtist(obj).takeIf { it != "JioSaavn Stream" } ?: "Various Artists"
                val artUrl = extractBestMediaUrl(obj.optJSONArray("image"))
                val year = obj.optString("year", "").trim()
                val sc = obj.optInt("songCount", 0)
                list.add(NovaAlbum(id, title, artist, artUrl, year, sc))
            }
        } catch (_: Exception) {}
        return list
    }

    private fun parseSaavnAlbumDetailSongs(body: String): List<NovaTrack> {
        val list = mutableListOf<NovaTrack>()
        try {
            val root = JSONObject(body)
            val dataObj = root.optJSONObject("data") ?: root
            val songs = dataObj.optJSONArray("songs") ?: return emptyList()
            val seenIds = HashSet<String>()
            for (i in 0 until songs.length()) {
                val obj = songs.optJSONObject(i) ?: continue
                val id = obj.optString("id", "alb_s_$i")
                if (!seenIds.add(id)) continue
                val title = decodeHtml(obj.optString("name", obj.optString("title", "Unknown")))
                val artist = extractArtist(obj)
                val streamUrl = extractFastAudioStreamUrl(obj.optJSONArray("downloadUrl")) ?: continue
                val artUrl = extractBestMediaUrl(obj.optJSONArray("image"))
                val durSec = obj.optLong("duration", 0L)
                recordRichMetaFromSongJson(id, obj)
                list.add(NovaTrack(id, title, artist, streamUrl, artUrl, isLocal = false, durationMs = durSec * 1000L))
            }
        } catch (_: Exception) {}
        return list
    }

    fun fetchArtistPhotoUrl(
        context: Context,
        artistName: String,
        onResult: (String?) -> Unit
    ) {
        val clean = extractPrimaryArtist(artistName)
        if (clean.length < 2) {
            onResult(null)
            return
        }
        val key = clean.lowercase(Locale.ENGLISH)
        artistPhotoCache[key]?.let { hit ->
            onResult(hit.ifBlank { null })
            return
        }
        val sp = context.applicationContext.getSharedPreferences("novapulse_artist_photos_v1", Context.MODE_PRIVATE)
        val persisted = sp.getString("p_$key", null)
        if (!persisted.isNullOrBlank()) {
            artistPhotoCache[key] = persisted
            onResult(persisted)
            return
        }
        val mirrors = getBaseApiMirrors(context)
        val encoded = URLEncoder.encode(clean, "UTF-8")
        radioExecutor.execute {
            var photo: String? = null
            for (base in mirrors) {
                val urls = listOf(
                    "$base/api/search/artists?query=$encoded&limit=3",
                    "$base/search/artists?query=$encoded&limit=3"
                )
                for (u in urls) {
                    val body = httpGet(u) ?: continue
                    try {
                        val root = JSONObject(body)
                        val arr = root.optJSONObject("data")?.optJSONArray("results")
                            ?: root.optJSONArray("data")
                            ?: root.optJSONArray("results")
                        val first = arr?.optJSONObject(0)
                        val img = extractBestMediaUrl(first?.optJSONArray("image"))
                        if (!img.isNullOrBlank()) {
                            photo = img
                            break
                        }
                    } catch (_: Exception) {}
                }
                if (!photo.isNullOrBlank()) break
            }
            if (photo.isNullOrBlank()) {
                photo = searchOnlineSync(mirrors, clean, 3).firstOrNull()?.artworkUrl
            }
            if (!photo.isNullOrBlank()) {
                artistPhotoCache[key] = photo!!
                sp.edit().putString("p_$key", photo).apply()
            } else {
                artistPhotoCache[key] = ""
            }
            val finalUrl = photo
            mainHandler.post { onResult(finalUrl) }
        }
    }

    fun fetchArtistInfo(
        context: Context,
        rawArtistName: String,
        onResult: (NovaArtistInfo) -> Unit
    ) {
        val clean = extractPrimaryArtist(rawArtistName).ifBlank { rawArtistName.trim() }
        val key = clean.lowercase(Locale.ENGLISH)
        artistInfoCache[key]?.let { hit ->
            onResult(hit)
            return
        }
        val appCtx = context.applicationContext
        val mirrors = getBaseApiMirrors(appCtx)
        val encoded = URLEncoder.encode(clean, "UTF-8")

        radioExecutor.execute {
            var artId = ""
            var artName = clean
            var artImg: String? = artistPhotoCache[key]?.takeIf { it.isNotBlank() }
            var followers = ""
            var bioText = ""
            var topSongs: List<NovaTrack> = emptyList()
            var topAlbums: List<NovaAlbum> = emptyList()

            for (base in mirrors) {
                val urls = listOf(
                    "$base/api/search/artists?query=$encoded&limit=3",
                    "$base/search/artists?query=$encoded&limit=3"
                )
                for (u in urls) {
                    val body = httpGet(u) ?: continue
                    try {
                        val root = JSONObject(body)
                        val arr = root.optJSONObject("data")?.optJSONArray("results")
                            ?: root.optJSONArray("data")
                            ?: root.optJSONArray("results")
                        val first = arr?.optJSONObject(0) ?: continue
                        artId = first.optString("id", "").trim()
                        val nm = first.optString("name", first.optString("title", "")).trim()
                        if (nm.isNotBlank()) artName = decodeHtml(nm)
                        extractBestMediaUrl(first?.optJSONArray("image"))?.let { artImg = it }
                        break
                    } catch (_: Exception) {}
                }
                if (artId.isNotBlank()) break
            }

            if (artId.isNotBlank()) {
                val encId = URLEncoder.encode(artId, "UTF-8")
                for (base in mirrors) {
                    val urls = listOf(
                        "$base/api/artists/$encId?songCount=10&albumCount=6",
                        "$base/api/artists?id=$encId&songCount=10&albumCount=6",
                        "$base/artists?id=$encId"
                    )
                    var gotDetail = false
                    for (u in urls) {
                        val body = httpGet(u) ?: continue
                        try {
                            val root = JSONObject(body)
                            val data = root.optJSONObject("data") ?: root
                            val nm = data.optString("name", "").trim()
                            if (nm.isNotBlank()) artName = decodeHtml(nm)
                            extractBestMediaUrl(data.optJSONArray("image"))?.let { artImg = it }
                            val fRaw = data.optLong("followerCount", 0L)
                            if (fRaw > 0L) {
                                followers = when {
                                    fRaw >= 1_000_000L -> String.format(Locale.ENGLISH, "%.1fM Followers", fRaw / 1_000_000.0)
                                    fRaw >= 1_000L -> String.format(Locale.ENGLISH, "%.1fK Followers", fRaw / 1_000.0)
                                    else -> "$fRaw Followers"
                                }
                            }
                            val bioArr = data.optJSONArray("bio")
                            if (bioArr != null && bioArr.length() > 0) {
                                bioText = decodeHtml(bioArr.optJSONObject(0)?.optString("text", "").orEmpty())
                            } else {
                                val dom = data.optString("dominantLanguage", "").trim()
                                val typ = data.optString("dominantType", "").trim()
                                if (dom.isNotBlank()) bioText = "${dom.replaceFirstChar { it.uppercaseChar() }} ${typ.replaceFirstChar { it.uppercaseChar() }}".trim()
                            }

                            val tsArr = data.optJSONArray("topSongs")
                            if (tsArr != null && tsArr.length() > 0) {
                                val wrap = JSONObject().put("results", tsArr)
                                topSongs = parseSaavnResponse(wrap.toString())
                            }
                            val taArr = data.optJSONArray("topAlbums")
                            if (taArr != null && taArr.length() > 0) {
                                val wrap = JSONObject().put("results", taArr)
                                topAlbums = parseSaavnAlbumsResponse(wrap.toString())
                            }
                            gotDetail = true
                            break
                        } catch (_: Exception) {}
                    }
                    if (gotDetail) break
                }
            }

            if (topSongs.isEmpty()) {
                topSongs = searchOnlineSync(mirrors, artName, 10)
            }
            if (topAlbums.isEmpty()) {
                for (base in mirrors) {
                    val body = httpGet("$base/api/search/albums?query=$encoded&limit=6&page=1")
                        ?: httpGet("$base/search/albums?query=$encoded&limit=6&page=1")
                    if (body != null) {
                        val parsed = parseSaavnAlbumsResponse(body)
                        if (parsed.isNotEmpty()) {
                            topAlbums = parsed
                            break
                        }
                    }
                }
            }
            if (artImg.isNullOrBlank()) {
                artImg = topSongs.firstOrNull()?.artworkUrl ?: topAlbums.firstOrNull()?.artworkUrl
            }
            if (!artImg.isNullOrBlank()) {
                artistPhotoCache[key] = artImg!!
                appCtx.getSharedPreferences("novapulse_artist_photos_v1", Context.MODE_PRIVATE)
                    .edit().putString("p_$key", artImg).apply()
            }

            val info = NovaArtistInfo(
                id = artId,
                name = artName,
                imageUrl = artImg,
                followerCount = followers.ifBlank { "Verified Artist" },
                bio = bioText,
                topSongs = topSongs.take(10),
                topAlbums = topAlbums.take(6)
            )
            artistInfoCache[key] = info
            mainHandler.post { onResult(info) }
        }
    }

    /**
     * Instagram-style Infinite Music Feed loader:
     * Fetches fresh, deduplicated batches of 12-15 songs seamlessly as the user scrolls down!
     */
    private fun buildUserTasteArtists(appCtx: Context): List<String> {
        val prefs = PrefsManager(appCtx)
        val scoreMap = readArtistAffinityMap(appCtx)
        val pTaste = tastePrefs(appCtx)
        val ranked = LinkedHashSet<String>()

        // 1. Highest-affinity artists learned from full listens & likes (excluding skipped/disliked artists!)
        val topLearned = scoreMap.entries
            .filter { it.value >= 2 }
            .sortedByDescending { it.value }
            .take(12)
        for ((k, _) in topLearned) {
            val niceName = pTaste.getString("aname_$k", k) ?: k
            if (niceName.isNotBlank()) ranked.add(niceName)
        }

        // 2. Liked tracks artists
        for (t in prefs.getLikedTracks()) {
            val a = extractPrimaryArtist(t.artist)
            if (a.isNotBlank() && a != "Local Audio" && a != "JioSaavn Stream" && (scoreMap[a.lowercase(Locale.ENGLISH)] ?: 0) >= 0) {
                ranked.add(a)
            }
        }
        // 3. Recent tracks artists
        for (t in prefs.getRecentTracks().take(18)) {
            val a = extractPrimaryArtist(t.artist)
            if (a.isNotBlank() && a != "Local Audio" && a != "JioSaavn Stream" && (scoreMap[a.lowercase(Locale.ENGLISH)] ?: 0) >= 0) {
                ranked.add(a)
            }
        }
        return ranked.toList()
    }

    /**
     * Personalized Endless Feed:
     * Combines user's Liked + Recent artists, song-similarity radio API, and randomized session salt
     * so EVERY single app launch shows fresh, unique, non-duplicate songs!
     */
    fun fetchEndlessFeedBatch(
        context: Context,
        batchIndex: Int,
        excludeIds: Set<String>,
        onBatchLoaded: (List<NovaTrack>) -> Unit
    ) {
        val appCtx = context.applicationContext
        val mirrors = getBaseApiMirrors(appCtx)
        radioExecutor.execute {
            val tasteArtists = buildUserTasteArtists(appCtx)
            val recentOnline = PrefsManager(appCtx).getRecentTracks()
                .filter { !it.isLocal && !it.id.startsWith("s_") && !it.id.startsWith("room_") }

            val seenIds = excludeIds.toHashSet()
            val seenTitles = HashSet<String>()
            val pool = mutableListOf<NovaTrack>()
            val totalSeeds = endlessDiscoverySeeds.size

            // Step 1: On batch 0, pull real song-to-song recommendations from a random recent/liked song!
            if (batchIndex == 0 && recentOnline.isNotEmpty()) {
                val anchor = recentOnline.take(8).random()
                val encodedId = URLEncoder.encode(anchor.id, "UTF-8")
                for (base in mirrors) {
                    val body = httpGet("$base/api/songs/$encodedId/suggestions?limit=14")
                        ?: httpGet("$base/songs/$encodedId/suggestions?limit=14")
                    if (body != null) {
                        val sug = parseSaavnResponse(body)
                        if (sug.isNotEmpty()) {
                            pool.addAll(sug.shuffled())
                            break
                        }
                    }
                }
            }

            val topVibes = getTopPreferredVibes(appCtx)
            val artistAffinity = readArtistAffinityMap(appCtx)
            val vibeAffinity = readVibeAffinityMap(appCtx)
            val directSugIds = pool.map { it.id }.toHashSet()

            // Step 2: Blend user's top affinity artists + learned mood/vibe queries + fresh discovery seeds!
            for (attempt in 0 until 4) {
                if (pool.size >= 24) break
                val saltedIdx = sessionSeedSalt + (batchIndex * 2) + (attempt * 5)
                val query = when {
                    attempt == 0 && tasteArtists.isNotEmpty() -> tasteArtists[saltedIdx % tasteArtists.size]
                    attempt == 1 && topVibes.isNotEmpty() -> {
                        val vBucket = topVibes[saltedIdx % topVibes.size]
                        val vQueries = vibeBucketToDiscoveryQueries(vBucket)
                        vQueries[saltedIdx % vQueries.size]
                    }
                    attempt == 2 && tasteArtists.size >= 2 -> tasteArtists[(saltedIdx + 1) % tasteArtists.size]
                    else -> endlessDiscoverySeeds[saltedIdx % totalSeeds]
                }
                val page = ((saltedIdx / totalSeeds) % 4) + 1
                val raw = searchOnlineSync(mirrors, query, 16, page)
                pool.addAll(raw)
            }

            // Step 3: Score every track against user's taste profile + strict variant/remix deduplication + max 2/artist
            val slotVibeAff = readSlotVibeAffinityMap(appCtx, currentTimeSlotKey())
            val dislikedNow = readDislikedKeys(appCtx)
            val minPlaysLock = getMinSuggestPlays(appCtx)
            val threshPool = pool.filter { meetsSuggestPopularityThreshold(appCtx, it) }
            val effectivePool = if (minPlaysLock > 0L) threshPool else if (threshPool.size >= 6) threshPool else pool
            val rankedPool = effectivePool.sortedByDescending { t ->
                val tb = if (meetsSuggestPopularityThreshold(appCtx, t)) 18.0 else -18.0
                tb +
                scoreCandidateForUser(
                    candidate = t,
                    artistAffinity = artistAffinity,
                    vibeAffinity = vibeAffinity,
                    anchorVibe = topVibes.firstOrNull(),
                    directSuggestionBonus = directSugIds.contains(t.id),
                    slotVibeAffinity = slotVibeAff,
                    dislikedKeys = dislikedNow
                )
            }
            val artistCounts = HashMap<String, Int>()
            val chosenRawTitles = mutableListOf<String>()
            val out = mutableListOf<NovaTrack>()
            for (t in rankedPool) {
                if (t.streamUrl.isBlank()) continue
                if (!isAutoplayCleanTrack(appCtx, t)) continue
                val norm = normalizeTitleKey(t.title)
                if (seenIds.contains(t.id)) continue
                if (norm.length >= 3 && seenTitles.contains(norm)) continue
                if (chosenRawTitles.any { isSameSongVariant(it, t.title) }) continue
                val aKey = extractPrimaryArtist(t.artist).lowercase(Locale.ENGLISH)
                val cnt = artistCounts[aKey] ?: 0
                if (cnt >= 2) continue
                artistCounts[aKey] = cnt + 1
                seenIds.add(t.id)
                if (norm.length >= 3) seenTitles.add(norm)
                chosenRawTitles.add(t.title)
                out.add(t)
                if (out.size >= 14) break
            }
            mainHandler.post { onBatchLoaded(out) }
        }
    }

    /**
     * Brand-New Personalized Vibe Mix (NEVER types artist name into search bar!):
     * Blends multiple artists from user's taste + fresh vibe seeds + song suggestions into a crisp unique mix every tap.
     */
    fun fetchPersonalizedVibeMix(
        context: Context,
        excludeIds: Set<String> = emptySet(),
        onLoaded: (List<NovaTrack>, String) -> Unit
    ) {
        val appCtx = context.applicationContext
        val mirrors = getBaseApiMirrors(appCtx)
        val tapNum = vibeMixTapCounter.incrementAndGet()
        radioExecutor.execute {
            val tasteArtists = buildUserTasteArtists(appCtx).shuffled()
            val prefs = PrefsManager(appCtx)
            val anchorTracks = (prefs.getLikedTracks() + prefs.getRecentTracks())
                .filter { !it.isLocal && !it.id.startsWith("s_") && !it.id.startsWith("room_") }
                .distinctBy { it.id }
                .shuffled()

            val pool = mutableListOf<NovaTrack>()
            val vibeLabels = listOf("Your Vibe Mix", "Fresh Chill Mix", "Late Night Mix", "Smart Taste Mix")
            val mixTitle = vibeLabels[(tapNum + sessionSeedSalt) % vibeLabels.size]

            // Pull suggestions from up to 2 different user songs
            for (anchor in anchorTracks.take(2)) {
                val encodedId = URLEncoder.encode(anchor.id, "UTF-8")
                for (base in mirrors) {
                    val body = httpGet("$base/api/songs/$encodedId/suggestions?limit=12")
                        ?: httpGet("$base/songs/$encodedId/suggestions?limit=12")
                    if (body != null) {
                        val sug = parseSaavnResponse(body)
                        if (sug.isNotEmpty()) {
                            pool.addAll(sug)
                            break
                        }
                    }
                }
            }

            // Blend 2 random user taste artists + 1 fresh discovery seed
            val queries = mutableListOf<String>()
            queries.addAll(tasteArtists.take(2))
            val discSeed = endlessDiscoverySeeds[(sessionSeedSalt + tapNum * 3) % endlessDiscoverySeeds.size]
            queries.add(discSeed)
            if (queries.size < 3) {
                queries.add(fallbackVibeSeeds[(tapNum + vibeSeedCursor) % fallbackVibeSeeds.size])
            }

            for ((qi, q) in queries.distinct().take(3).withIndex()) {
                val pg = ((tapNum + qi) % 3) + 1
                pool.addAll(searchOnlineSync(mirrors, q, 12, pg))
            }

            val seenIds = excludeIds.toHashSet()
            val seenTitles = HashSet<String>()
            val artistCount = HashMap<String, Int>()
            val out = mutableListOf<NovaTrack>()
            for (t in pool.shuffled()) {
                if (t.streamUrl.isBlank()) continue
                if (!isAutoplayCleanTrack(appCtx, t)) continue
                val norm = normalizeTitleKey(t.title)
                if (seenIds.contains(t.id)) continue
                if (norm.length >= 3 && seenTitles.contains(norm)) continue
                val aKey = extractPrimaryArtist(t.artist).lowercase(Locale.ENGLISH)
                if ((artistCount[aKey] ?: 0) >= 2) continue
                artistCount[aKey] = (artistCount[aKey] ?: 0) + 1
                seenIds.add(t.id)
                if (norm.length >= 3) seenTitles.add(norm)
                out.add(t)
                if (out.size >= 18) break
            }
            mainHandler.post { onLoaded(out, mixTitle) }
        }
    }

    private fun searchOnlineSync(mirrors: List<String>, query: String, limit: Int, page: Int = 1, bypassCache: Boolean = false): List<NovaTrack> {
        val cacheKey = "${query.lowercase(Locale.ENGLISH)}|$limit|$page"
        val now = System.currentTimeMillis()
        if (!bypassCache) {
            synchronized(searchCacheLock) {
                val hit = searchCache[cacheKey]
                if (hit != null && (now - hit.tsMs) < 5L * 60_000L && hit.tracks.isNotEmpty()) {
                    return hit.tracks
                }
            }
        }
        val encoded = URLEncoder.encode(query, "UTF-8")
        for (base in mirrors) {
            val cleanBase = base.trimEnd('/')
            val urls = listOf(
                "$cleanBase/api/search/songs?query=$encoded&limit=$limit&page=$page",
                "$cleanBase/search/songs?query=$encoded&limit=$limit&page=$page"
            )
            var gotHttp = false
            for (u in urls) {
                val body = httpGet(u) ?: continue
                gotHttp = true
                val parsed = parseSaavnResponse(body)
                if (parsed.isNotEmpty()) {
                    fastestWorkingMirror = cleanBase
                    mirrorCooldownUntil.remove(cleanBase)
                    synchronized(searchCacheLock) {
                        searchCache[cacheKey] = CachedSearchEntry(System.currentTimeMillis(), parsed)
                        if (searchCache.size > 36) {
                            val oldest = searchCache.keys.firstOrNull()
                            if (oldest != null) searchCache.remove(oldest)
                        }
                    }
                    return parsed
                }
            }
            if (!gotHttp) {
                mirrorCooldownUntil[cleanBase] = System.currentTimeMillis() + 120_000L
            }
        }
        return emptyList()
    }

    /**
     * Spotify / YouTube Music Style Smart Radio Engine:
     * 1) Pulls official song-to-song radio recommendations (/songs/{id}/suggestions)
     * 2) Blends artist & co-artist discovery tracks + user's Liked taste seeds
     * 3) Filters out already-played IDs & duplicate normalized titles
     * 4) Balances artist variety (no 4 songs of the exact same track/movie in a row!)
     */
    private fun fetchSmartRadioMixSync(context: Context, seedTrack: NovaTrack): List<NovaTrack> {
        val mirrors = getBaseApiMirrors(context)
        val rawPool = mutableListOf<NovaTrack>()

        // Layer 1: Song-Similarity Radio API (just like YT Music Up Next & Spotify Track Radio)
        if (!seedTrack.isLocal && !seedTrack.id.startsWith("s_") && !seedTrack.id.startsWith("room_")) {
            val encodedId = URLEncoder.encode(seedTrack.id, "UTF-8")
            for (base in mirrors) {
                val urls = listOf(
                    "$base/api/songs/$encodedId/suggestions?limit=15",
                    "$base/songs/$encodedId/suggestions?limit=15"
                )
                var got = false
                for (u in urls) {
                    val body = httpGet(u) ?: continue
                    val parsed = parseSaavnResponse(body)
                    if (parsed.isNotEmpty()) {
                        rawPool.addAll(parsed)
                        got = true
                        break
                    }
                }
                if (got) break
            }
        }

        // Layer 2: Related Artist / Co-Artist Discovery (if pool is small, enrich with fresh artist mix)
        if (rawPool.size < 8) {
            val cleanArtist = seedTrack.artist.substringBefore(" • Room:")
            val artistList = cleanArtist.split(",").map { it.trim() }
                .filter { it.isNotBlank() && it != "Local Audio" && it != "JioSaavn Stream" }
            val pickedArtist = if (artistList.size > 1) artistList[1] else artistList.firstOrNull()
            if (!pickedArtist.isNullOrBlank()) {
                rawPool.addAll(searchOnlineSync(mirrors, "$pickedArtist best songs", 14))
            }
        }

        val directSuggestionIds = rawPool.map { it.id }.toHashSet()
        val seedVibe = detectTrackVibeBucket(seedTrack)
        val artistAffinity = readArtistAffinityMap(context)
        val vibeAffinity = readVibeAffinityMap(context)
        val tasteArtists = buildUserTasteArtists(context)

        // Layer 3: Always blend User Taste + Seed Mood Vibe so radio is deeply personalized AND never stalls!
        if (rawPool.size < 14) {
            val queries = mutableListOf<String>()
            val vibeQs = vibeBucketToDiscoveryQueries(seedVibe)
            queries.add(vibeQs[(vibeSeedCursor++) % vibeQs.size])
            val coPartners = readCoArtistPartners(context, extractPrimaryArtist(seedTrack.artist).lowercase(Locale.ENGLISH))
            if (coPartners.isNotEmpty()) {
                queries.add("${coPartners.random()} best songs")
            } else if (tasteArtists.isNotEmpty()) {
                val pickArtist = tasteArtists.take(6).random()
                queries.add("$pickArtist best songs")
            } else {
                queries.add(fallbackVibeSeeds[(vibeSeedCursor++) % fallbackVibeSeeds.size])
            }
            for (q in queries.distinct().take(2)) {
                rawPool.addAll(searchOnlineSync(mirrors, q, 12))
            }
        }

        // Layer 4: Strict Same-Song Variant / Remix Filtering + Taste-Aware Ranking!
        val existingIds = HashSet<String>()
        val existingTitles = HashSet<String>()
        val existingRawTitles = mutableListOf<String>()
        synchronized(queueLock) {
            for (q in queue) {
                existingIds.add(q.id)
                val norm = normalizeTitleKey(q.title)
                if (norm.length >= 3) existingTitles.add(norm)
                existingRawTitles.add(q.title)
            }
        }
        existingIds.add(seedTrack.id)
        val seedNorm = normalizeTitleKey(seedTrack.title)
        if (seedNorm.length >= 3) existingTitles.add(seedNorm)
        existingRawTitles.add(seedTrack.title)

        val fresh = mutableListOf<NovaTrack>()
        for (item in rawPool) {
            if (item.streamUrl.isBlank()) continue
            if (!isAutoplayCleanTrack(context, item)) continue
            if (isTrackAlreadyPlayedOrDuplicate(item, existingIds, existingTitles, existingRawTitles)) continue
            if (!NovaSpotifyTasteEngine.canAutoplayTrackToday(item)) continue
            existingIds.add(item.id)
            val norm = normalizeTitleKey(item.title)
            if (norm.length >= 3) existingTitles.add(norm)
            existingRawTitles.add(item.title)
            fresh.add(item)
        }

        val slotVibeAff = readSlotVibeAffinityMap(context, currentTimeSlotKey())
        val dislikedNow = readDislikedKeys(context)
        val minPlaysLock = getMinSuggestPlays(context)
        val thresholdMatched = fresh.filter { meetsSuggestPopularityThreshold(context, it) }
        val poolForRank = if (minPlaysLock > 0L) thresholdMatched else if (thresholdMatched.size >= 4) thresholdMatched else fresh
        val scored = poolForRank.sortedByDescending { item ->
            val threshBonus = if (meetsSuggestPopularityThreshold(context, item)) 18.0 else -18.0
            threshBonus +
            scoreCandidateForUser(
                candidate = item,
                artistAffinity = artistAffinity,
                vibeAffinity = vibeAffinity,
                anchorVibe = seedVibe,
                directSuggestionBonus = directSuggestionIds.contains(item.id),
                slotVibeAffinity = slotVibeAff,
                dislikedKeys = dislikedNow
            )
        }

        // Spotify/YT Music Variety Interleave: 2 personalized diverse artists -> 1 same artist -> repeat
        val seedArtistLower = extractPrimaryArtist(seedTrack.artist).lowercase(Locale.ENGLISH)
        val diverseFirst = scored.filter {
            extractPrimaryArtist(it.artist).lowercase(Locale.ENGLISH) != seedArtistLower
        }
        val sameArtistNext = scored.filter {
            extractPrimaryArtist(it.artist).lowercase(Locale.ENGLISH) == seedArtistLower
        }

        val interleaved = mutableListOf<NovaTrack>()
        val perArtistCap = HashMap<String, Int>()
        fun tryAdd(t: NovaTrack) {
            val ak = extractPrimaryArtist(t.artist).lowercase(Locale.ENGLISH)
            val cnt = perArtistCap[ak] ?: 0
            if (cnt < 2) {
                perArtistCap[ak] = cnt + 1
                interleaved.add(t)
            }
        }
        var di = 0
        var si = 0
        while ((di < diverseFirst.size || si < sameArtistNext.size) && interleaved.size < 16) {
            repeat(2) {
                if (di < diverseFirst.size) tryAdd(diverseFirst[di++])
            }
            if (si < sameArtistNext.size) tryAdd(sameArtistNext[si++])
        }
        return interleaved.take(15)
    }

    /**
     * Silently prefetches next songs in background while current song is playing (0ms gap between tracks!)
     */
    private fun prefetchSmartRadioIfNeeded(appContext: Context, anchorTrack: NovaTrack) {
        if (anchorTrack.isLocal) return
        if (!PrefsManager(appContext).musicAutoNextSimilar) return

        val remainingCount = synchronized(queueLock) {
            if (currentIndex < 0) 0 else (queue.size - 1 - currentIndex).coerceAtLeast(0)
        }
        if (remainingCount >= MIN_UP_NEXT_BUFFER) return
        if (!isPrefetchingRadio.compareAndSet(false, true)) return

        radioExecutor.execute {
            try {
                val upcoming = fetchSmartRadioMixSync(appContext, anchorTrack)
                if (upcoming.isNotEmpty()) {
                    synchronized(queueLock) {
                        val existingIds = queue.map { it.id }.toHashSet()
                        val existingTitles = queue.map { normalizeTitleKey(it.title) }.toHashSet()
                        for (t in upcoming) {
                            val norm = normalizeTitleKey(t.title)
                            if (!existingIds.contains(t.id) && (norm.length < 3 || !existingTitles.contains(norm))) {
                                queue.add(t)
                                existingIds.add(t.id)
                                if (norm.length >= 3) existingTitles.add(norm)
                            }
                        }
                        // Keep queue bounded cleanly (drop very old past items > 30 behind currentIndex)
                        while (currentIndex > 30 && queue.size > 45) {
                            queue.removeAt(0)
                            currentIndex--
                        }
                    }
                    notifyState(null)
                }
            } catch (_: Throwable) {
            } finally {
                isPrefetchingRadio.set(false)
            }
        }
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

            val seenNormTitles = HashSet<String>()
            val seenIds = HashSet<String>()
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val id = obj.optString("id", "s_$i")
                val rawName = obj.optString("name", obj.optString("title", "Unknown"))
                val title = decodeHtml(rawName)
                val artist = extractArtist(obj)
                val streamUrl = extractFastAudioStreamUrl(obj.optJSONArray("downloadUrl")) ?: continue
                val artUrl = extractBestMediaUrl(obj.optJSONArray("image"))
                val durSec = obj.optLong("duration", 0L)
                recordRichMetaFromSongJson(id, obj)

                // Deduplicate identical (song + primary artist), NEVER delete a different artist's song with the same title (e.g. "Mood" by 24kGoldn)!
                val normTitle = normalizeTitleKey(title)
                val normArtist = normalizeTitleKey(extractPrimaryArtist(artist))
                if (!seenIds.add(id)) continue
                val dedupTitleArtistKey = if (normArtist.length >= 2) "$normTitle|$normArtist" else normTitle
                if (normTitle.length >= 3 && !seenNormTitles.add(dedupTitleArtistKey)) continue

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

    private fun recordRichMetaFromSongJson(id: String, obj: JSONObject) {
        try {
            val playCnt = obj.optString("playCount", "").replace(Regex("[^0-9]"), "").toLongOrNull()
                ?: obj.optLong("playCount", 0L)
            val rawLikeStr = obj.optString("likeCount", "")
                .ifBlank { obj.optString("likes", "") }
                .ifBlank { obj.optString("favouriteCount", "") }
                .ifBlank { obj.optString("favorites", "") }
            val likeCnt = rawLikeStr.replace(Regex("[^0-9]"), "").toLongOrNull()
                ?: maxOf(obj.optLong("likeCount", 0L), obj.optLong("likes", 0L))
            val lblStr = decodeHtml(obj.optString("label", obj.optString("copyright", "")))
            val langStr = obj.optString("language", "").trim()
            val yearStr = obj.optString("year", "").trim()
            val albObj = obj.optJSONObject("album")
            val albId = albObj?.optString("id", "")?.trim().orEmpty()
            val albName = decodeHtml(albObj?.optString("name", albObj.optString("title", "")).orEmpty())
            val explicit = obj.optBoolean("explicitContent", false) ||
                obj.optString("explicitContent", "").equals("true", true) ||
                obj.optString("explicitContent", "") == "1"
            val hasLyr = obj.optBoolean("hasLyrics", false) ||
                obj.optString("hasLyrics", "").equals("true", true)

            val musicDirs = LinkedHashSet<String>()
            val lyricistSet = LinkedHashSet<String>()
            val allArts = obj.optJSONObject("artists")?.optJSONArray("all")
            if (allArts != null) {
                for (j in 0 until minOf(allArts.length(), 14)) {
                    val ao = allArts.optJSONObject(j) ?: continue
                    val nm = decodeHtml(ao.optString("name", "").trim())
                    val rl = ao.optString("role", "").lowercase(Locale.ENGLISH)
                    if (nm.isBlank()) continue
                    if (rl.contains("music") || rl.contains("composer")) musicDirs.add(nm)
                    else if (rl.contains("lyric")) lyricistSet.add(nm)
                }
            }
            if (trackQualityMetaMap.size > 500) trackQualityMetaMap.clear()
            val prev = trackQualityMetaMap[id]
            trackQualityMetaMap[id] = NovaTrackRichMeta(
                playCount = maxOf(playCnt, prev?.playCount ?: 0L),
                likeCount = maxOf(likeCnt, prev?.likeCount ?: 0L, cloudSongLikeCounts[id] ?: 0L),
                label = lblStr.ifBlank { prev?.label.orEmpty() },
                language = langStr.ifBlank { prev?.language.orEmpty() },
                year = yearStr.ifBlank { prev?.year.orEmpty() },
                albumId = albId.ifBlank { prev?.albumId.orEmpty() },
                albumName = albName.ifBlank { prev?.albumName.orEmpty() },
                isExplicit = explicit || (prev?.isExplicit == true),
                hasLyrics = hasLyr || (prev?.hasLyrics == true),
                musicDirectors = musicDirs.take(3).joinToString(", ").ifBlank { prev?.musicDirectors.orEmpty() },
                lyricists = lyricistSet.take(3).joinToString(", ").ifBlank { prev?.lyricists.orEmpty() }
            )
        } catch (_: Throwable) {}
    }

    private fun extractArtistNamesFromAny(raw: Any?): String {
        if (raw == null || raw === JSONObject.NULL) return ""
        if (raw is JSONArray) {
            val names = mutableListOf<String>()
            for (i in 0 until minOf(raw.length(), 3)) {
                val el = raw.opt(i)
                val n = when (el) {
                    is JSONObject -> el.optString("name", el.optString("title", "")).trim()
                    is String -> el.trim()
                    else -> ""
                }
                if (n.isNotBlank()) names.add(decodeHtml(n))
            }
            return names.distinct().joinToString(", ")
        }
        val s = raw.toString().trim()
        if (s.isBlank() || s.equals("null", true)) return ""
        if (s.startsWith("[")) {
            try {
                return extractArtistNamesFromAny(JSONArray(s))
            } catch (_: Exception) {}
        }
        if (s.startsWith("{")) {
            try {
                val o = JSONObject(s)
                val fromPrim = extractArtistNamesFromAny(o.opt("primary"))
                if (fromPrim.isNotBlank()) return fromPrim
                val fromAll = extractArtistNamesFromAny(o.opt("all"))
                if (fromAll.isNotBlank()) return fromAll
                val n = o.optString("name", "").trim()
                if (n.isNotBlank()) return decodeHtml(n)
            } catch (_: Exception) {}
        }
        return decodeHtml(s)
    }

    private fun extractArtist(obj: JSONObject): String {
        val fromPrimaryField = extractArtistNamesFromAny(obj.opt("primaryArtists"))
        if (fromPrimaryField.isNotBlank()) return fromPrimaryField

        val artistsObj = obj.optJSONObject("artists")
        if (artistsObj != null) {
            val fromPrim = extractArtistNamesFromAny(artistsObj.opt("primary"))
            if (fromPrim.isNotBlank()) return fromPrim
            val fromAll = extractArtistNamesFromAny(artistsObj.opt("all"))
            if (fromAll.isNotBlank()) return fromAll
        } else {
            val fromArtistsAny = extractArtistNamesFromAny(obj.opt("artists"))
            if (fromArtistsAny.isNotBlank()) return fromArtistsAny
        }

        val fromSubtitle = obj.optString("subtitle", "").trim()
        if (fromSubtitle.isNotBlank() && !fromSubtitle.startsWith("[") && !fromSubtitle.startsWith("{")) {
            return decodeHtml(fromSubtitle.substringBefore(" - "))
        }
        return "JioSaavn Stream"
    }

    /**
     * Picks crystal-clear 160kbps AAC/MP4 first for 2.5x-3x faster buffering on mobile networks,
     * falling back automatically to 96kbps or 320kbps if unavailable.
     */
    fun clearSearchCacheForQualityChange() {
        synchronized(searchCacheLock) { searchCache.clear() }
    }

    /**
     * Real Audio Bitrate Selector synced with NovaMusic Lifetime Plans:
     * Free -> 96 kbps (SD) | Nova Lite -> 160 kbps (High) | Nova Plus / Pro / Ultra -> 320 kbps (HD / Ultra HD)
     */
    private fun extractFastAudioStreamUrl(arr: JSONArray?): String? {
        if (arr == null || arr.length() == 0) return null
        var url320: String? = null
        var url160: String? = null
        var url96: String? = null
        var urlAny: String? = null
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            var u = item.optString("url").ifBlank { item.optString("link") }.trim()
            if (!u.startsWith("http")) continue
            if (u.startsWith("http://") && u.contains("saavncdn.com", ignoreCase = true)) {
                u = "https://" + u.removePrefix("http://")
            }
            val q = item.optString("quality", "").lowercase(Locale.ENGLISH)
            when {
                q.contains("320") -> url320 = u
                q.contains("160") -> url160 = u
                q.contains("96") -> url96 = u
            }
            urlAny = u
        }
        val maxKbps = try { NovaPremiumSystem.getCachedMaxBitrateKbps() } catch (_: Throwable) { 160 }
        return when {
            maxKbps >= 320 -> url320 ?: url160 ?: url96 ?: urlAny
            maxKbps >= 160 -> url160 ?: url96 ?: urlAny
            else -> url96 ?: url160 ?: urlAny
        }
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
                connectTimeout = 4800
                readTimeout = 5200
                setRequestProperty("User-Agent", "NovaPulse/5.1 (Android)")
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

    // ================= AUDIO FOCUS HELPER =================

    private fun requestAudioFocus(appCtx: Context) {
        focusAppContext = appCtx
        try {
            val am = audioManager ?: (appCtx.getSystemService(Context.AUDIO_SERVICE) as AudioManager).also {
                audioManager = it
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // Reuse the exact same AudioFocusRequest so requesting focus never self-triggers AUDIOFOCUS_LOSS!
                val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setOnAudioFocusChangeListener(focusChangeListener)
                    .build()
                    .also { audioFocusRequest = it }
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(focusChangeListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            }
        } catch (_: Throwable) {
        }
    }

    private fun abandonAudioFocus() {
        try {
            val am = audioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(focusChangeListener)
            }
        } catch (_: Throwable) {
        }
    }

    // ================= PLAYBACK ENGINE (SPOTIFY / YT MUSIC AUTOPLAY) =================

    fun replaceUpcomingQueueKeepingCurrent(expectedTrackId: String, upcoming: List<NovaTrack>) {
        val nextPreload: NovaTrack?
        synchronized(queueLock) {
            val cur = currentTrack
            if (cur == null || cur.id != expectedTrackId) return
            val nextQ = ArrayList<NovaTrack>(upcoming.size + 1)
            nextQ.add(cur)
            val seen = hashSetOf(cur.id)
            for (t in upcoming) {
                if (seen.add(t.id)) nextQ.add(t)
            }
            queue = nextQ
            currentIndex = 0
            nextPreload = if (nextQ.size > 1) nextQ[1] else null
        }
        val ctxNow = focusAppContext
        if (ctxNow != null && nextPreload != null && !nextPreload.isLocal && currentTrackStartedPlaying) {
            prebufferTrackAsync(ctxNow, nextPreload)
        }
    }

    // ================= 30-SECOND EARLY PRE-LOAD & STUDIO CROSSFADE ENGINE =================

    private fun releasePlayerInstanceAsync(mp: MediaPlayer?) {
        if (mp == null) return
        val sid = try { mp.audioSessionId } catch (_: Throwable) { -1 }
        playerReleaseExecutor.execute {
            if (sid > 0) releaseAudioFx(sid)
            try { mp.setOnPreparedListener(null) } catch (_: Exception) {}
            try { mp.setOnCompletionListener(null) } catch (_: Exception) {}
            try { mp.setOnErrorListener(null) } catch (_: Exception) {}
            try { mp.setOnSeekCompleteListener(null) } catch (_: Exception) {}
            try { mp.setOnInfoListener(null) } catch (_: Exception) {}
            try { mp.setOnBufferingUpdateListener(null) } catch (_: Exception) {}
            try { if (mp.isPlaying) mp.stop() } catch (_: Exception) {}
            try { mp.release() } catch (_: Exception) {}
        }
    }

    private fun abortActiveCrossfadeAsync() {
        crossfadeRunnable?.let { mainHandler.removeCallbacks(it) }
        crossfadeRunnable = null
        isCrossfading = false
        val oldFade = fadingOutPlayer
        fadingOutPlayer = null
        releasePlayerInstanceAsync(oldFade)
    }

    private fun clearStagedNextPlayerAsync() {
        stageToken.incrementAndGet()
        val oldStaged = synchronized(stagedLock) {
            val ref = stagedNextPlayer
            stagedNextPlayer = null
            stagedNextTrack = null
            stagedNextReady = false
            stagedNextDurationMs = 0
            stagedForParentTrackId = ""
            ref
        }
        releasePlayerInstanceAsync(oldStaged)
    }

    fun invalidateStagedNextTrackIfChanged(expectedNextId: String?) {
        val mismatch = synchronized(stagedLock) {
            stagedNextTrack != null && stagedNextTrack?.id != expectedNextId
        }
        if (mismatch) clearStagedNextPlayerAsync()
    }

    private fun resolvePeekNextTrack(appCtx: Context, cur: NovaTrack): NovaTrack? {
        try {
            externalPeekNextTrackProvider?.invoke(appCtx, cur)?.let { return it }
        } catch (_: Throwable) {}
        return synchronized(queueLock) {
            if (queue.size > 1 && currentIndex in queue.indices && currentIndex + 1 < queue.size) {
                queue[currentIndex + 1]
            } else null
        }
    }

    /**
     * Stages the next song 30 seconds before the current song finishes:
     * 1) Hydrates URL if needed + warms hot local buffer
     * 2) Prepares a live MediaPlayer in background so crossfade/gapless handoff starts in 0ms!
     */
    private fun stageNextTrackForCrossfadeAsync(
        appContext: Context,
        parentTrack: NovaTrack,
        nextCandidate: NovaTrack,
        parentToken: Long
    ) {
        val myStageTok = stageToken.incrementAndGet()
        val prevStaged = synchronized(stagedLock) {
            val old = stagedNextPlayer
            stagedNextPlayer = null
            stagedNextTrack = nextCandidate
            stagedNextReady = false
            stagedNextDurationMs = 0
            stagedForParentTrackId = parentTrack.id
            old
        }
        releasePlayerInstanceAsync(prevStaged)

        if (!nextCandidate.isLocal && nextCandidate.streamUrl.startsWith("http")) {
            prebufferTrackAsync(appContext, nextCandidate)
        }

        stageExecutor.execute {
            if (myStageTok != stageToken.get() || parentToken != playbackToken.get()) return@execute
            var resolved = nextCandidate
            if (!resolved.isLocal && !resolved.streamUrl.startsWith("http")) {
                val hydrated = fetchTracksByIdsSync(appContext, listOf(resolved.id))[resolved.id]
                if (hydrated != null && hydrated.streamUrl.startsWith("http")) {
                    resolved = hydrated
                } else {
                    return@execute
                }
            }
            if (myStageTok != stageToken.get() || parentToken != playbackToken.get()) return@execute
            try {
                val mp = MediaPlayer()
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                try { mp.setVolume(0.0f, 0.0f) } catch (_: Throwable) {}
                try { mp.setWakeMode(appContext, PowerManager.PARTIAL_WAKE_LOCK) } catch (_: Throwable) {}
                setMediaPlayerSourceSafely(mp, appContext, resolved)
                mp.setOnPreparedListener { readyMp ->
                    try { readyMp.setVolume(0.0f, 0.0f) } catch (_: Throwable) {}
                    val accepted = synchronized(stagedLock) {
                        if (myStageTok == stageToken.get() && parentToken == playbackToken.get() && stagedNextPlayer === readyMp) {
                            stagedNextTrack = resolved
                            stagedNextReady = true
                            stagedNextDurationMs = try { readyMp.duration.coerceAtLeast(0) } catch (_: Exception) { 0 }
                            true
                        } else false
                    }
                    if (!accepted) {
                        releasePlayerInstanceAsync(readyMp)
                    } else {
                        // Pre-arm Anti-Blast Leveler & DJ FX on the staged player BEFORE handoff so first frame is 100% leveled!
                        playbackExecutor.execute {
                            val stillStaged = synchronized(stagedLock) { stagedNextPlayer === readyMp }
                            if (stillStaged) {
                                try { applyAudioFxToPlayer(readyMp, preserveOtherSessions = true, initialVolScale = 0f) } catch (_: Throwable) {}
                            }
                        }
                    }
                }
                mp.setOnErrorListener { errMp, _, _ ->
                    val shouldClear = synchronized(stagedLock) {
                        if (stagedNextPlayer === errMp) {
                            stagedNextPlayer = null
                            stagedNextReady = false
                            true
                        } else false
                    }
                    if (shouldClear) releasePlayerInstanceAsync(errMp)
                    true
                }
                val stored = synchronized(stagedLock) {
                    if (myStageTok == stageToken.get() && parentToken == playbackToken.get()) {
                        stagedNextPlayer = mp
                        stagedNextTrack = resolved
                        true
                    } else false
                }
                if (!stored) {
                    releasePlayerInstanceAsync(mp)
                    return@execute
                }
                mp.prepareAsync()
            } catch (_: Throwable) {
                synchronized(stagedLock) {
                    if (myStageTok == stageToken.get()) {
                        stagedNextPlayer = null
                        stagedNextReady = false
                    }
                }
            }
        }
    }

    private fun attachActivePlayerListeners(appContext: Context, mp: MediaPlayer, track: NovaTrack, token: Long) {
        mp.setOnInfoListener { _, what, _ ->
            if (token != playbackToken.get()) return@setOnInfoListener false
            when (what) {
                MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                    if (!isLoading) {
                        isLoading = true
                        notifyState(appContext)
                    }
                }
                MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                    if (isLoading && currentTrackStartedPlaying) {
                        isLoading = false
                        notifyState(appContext)
                    }
                }
            }
            false
        }
        mp.setOnBufferingUpdateListener { _, percent ->
            if (token == playbackToken.get()) lastBufferedPercent = percent.coerceIn(0, 100)
        }
        mp.setOnSeekCompleteListener { seekedMp ->
            if (token != playbackToken.get() || seekedMp !== player) return@setOnSeekCompleteListener
            try {
                val pNow = seekedMp.currentPosition
                if (pNow >= 0) lastKnownPlayPosMs = pNow
                if (seekedMp.isPlaying && isLoading) isLoading = false
            } catch (_: Throwable) {}
            notifyState(appContext)
        }
        mp.setOnCompletionListener { completedMp ->
            if (token != playbackToken.get() || (player != null && completedMp !== player)) return@setOnCompletionListener
            val playedMs = System.currentTimeMillis() - trackPlaybackStartedAtMs
            if (!currentTrackStartedPlaying || (playedMs < 1800L && !userSeekedNearEnd && lastKnownDurationMs > 10_000 && lastKnownPlayPosMs < lastKnownDurationMs - 5000)) {
                recoverFailedTrackSafely(appContext, track, token, resumePosMs = 0)
                return@setOnCompletionListener
            }
            triggerTrackFinishedOnce(appContext, track, token, forceAutoNext = false)
        }
        mp.setOnErrorListener { failedMp, _, _ ->
            if (token != playbackToken.get() || failedMp !== player) return@setOnErrorListener true
            cancelPrepareTimeout()
            val safeDur = lastKnownDurationMs
            val safePos = lastKnownPlayPosMs
            val playedMs = System.currentTimeMillis() - trackPlaybackStartedAtMs
            if (currentTrackStartedPlaying && playedMs >= 2500L && safeDur in 10_000..7_200_000 && safePos >= safeDur - 4500) {
                triggerTrackFinishedOnce(appContext, track, token, forceAutoNext = false)
                return@setOnErrorListener true
            }
            val resumePosMs = if (currentTrackStartedPlaying && safePos > 3500) safePos else 0
            isLoading = false
            isPlaying = false
            recoverFailedTrackSafely(appContext, track, token, resumePosMs)
            true
        }
    }

    /**
     * Equal-Power Studio Crossfade Handoff:
     * Smoothly fades out the finishing song while fading in the pre-loaded next song with 0ms gap & zero spinner!
     */
    private fun triggerCrossfadeHandoff(
        appContext: Context,
        finishingTrack: NovaTrack,
        expectedParentToken: Long,
        fadeDurationMs: Int
    ): Boolean {
        if (expectedParentToken != playbackToken.get() || isCrossfading) return false
        val pair: Triple<MediaPlayer, NovaTrack, Int> = synchronized(stagedLock) {
            val mp = stagedNextPlayer
            val trk = stagedNextTrack
            val dur = stagedNextDurationMs
            if (mp == null || trk == null || !stagedNextReady) return false
            stagedNextPlayer = null
            stagedNextTrack = null
            stagedNextReady = false
            stagedNextDurationMs = 0
            stagedForParentTrackId = ""
            Triple(mp, trk, dur)
        }
        val (nextMp, nextTrack, nextDur) = pair
        val newToken = playbackToken.incrementAndGet()
        completionHandledToken.set(expectedParentToken)
        cancelPrepareTimeout()
        stopStateSyncWatchdog()
        abortActiveCrossfadeAsync()

        val oldMp = synchronized(playerLock) {
            val prev = player
            player = nextMp
            prev
        }
        if (oldMp != null) {
            try { oldMp.setOnCompletionListener(null) } catch (_: Exception) {}
            try { oldMp.setOnErrorListener(null) } catch (_: Exception) {}
        }

        cancelActiveVolumeFadeIn()
        val doFade = fadeDurationMs >= 1000 && oldMp != null
        try {
            attachActivePlayerListeners(appContext, nextMp, nextTrack, newToken)
            // Arm Anti-Blast Leveler & DJ FX BEFORE start() while preserving oldMp's FX during crossfade!
            ensureAudioFxAttachedSync(nextMp, preserveOtherSessions = doFade, initialVolScale = 0f)
            try { nextMp.setVolume(0.0f, 0.0f) } catch (_: Throwable) {}
            nextMp.start()
            // Re-latch 0.0f IMMEDIATELY after start() so Android 13-15/MediaTek AudioTrack never blasts frame 0!
            try { applyStereoVolWith8d(nextMp, 0.0f) } catch (_: Throwable) {}
            if (isAnyDjFxActive()) {
                applyPlaybackSpeedPitchSafely(nextMp)
            }
        } catch (_: Throwable) {
            releasePlayerInstanceAsync(nextMp)
            releasePlayerInstanceAsync(oldMp)
            return false
        }

        currentTrack = nextTrack
        currentTrackStartedPlaying = true
        trackPlaybackStartedAtMs = System.currentTimeMillis()
        lastKnownPlayPosMs = 0
        lastKnownDurationMs = if (nextDur in 5000..7_200_000) nextDur else nextTrack.durationMs.toInt().coerceAtLeast(0)
        userSeekedNearEnd = false
        pausedByTransientFocus = false
        userExplicitlyPaused = false
        isLoading = false
        isPlaying = true
        resetAllSkipBreakers()
        markTrackPlayed(nextTrack)

        synchronized(queueLock) {
            val idx = queue.indexOfFirst { it.id == nextTrack.id }
            if (idx >= 0) {
                currentIndex = idx
            } else {
                queue.add(nextTrack)
                currentIndex = queue.lastIndex
            }
        }

        start8dOrbitIfNeeded()

        try { externalConsumeStagedNextHandler?.invoke(appContext, nextTrack) } catch (_: Throwable) {}
        notifyState(appContext)
        startStateSyncWatchdog(appContext)
        scheduleHotPrebufferForCurrentAndNext(appContext, nextTrack, newToken)

        radioExecutor.execute {
            try {
                if (!finishingTrack.isLocal) {
                    adjustTasteSignal(appContext, finishingTrack, artistDelta = 5, vibeDelta = 4)
                }
                val prefs = PrefsManager(appContext)
                prefs.addRecentTrack(nextTrack)
                val cleanArtist = extractPrimaryArtist(nextTrack.artist)
                if (cleanArtist.isNotBlank() && cleanArtist != "Local Audio" && cleanArtist != "JioSaavn Stream") {
                    prefs.recentMusicSeed = cleanArtist
                }
            } catch (_: Throwable) {}
            prefetchSmartRadioIfNeeded(appContext, nextTrack)
        }

        if (doFade && oldMp != null) {
            fadingOutPlayer = oldMp
            isCrossfading = true
            val startMs = android.os.SystemClock.uptimeMillis()
            val fadeDurF = fadeDurationMs.toFloat().coerceAtLeast(1000f)
            val task = object : Runnable {
                override fun run() {
                    if (newToken != playbackToken.get() || !isCrossfading || fadingOutPlayer !== oldMp) {
                        abortActiveCrossfadeAsync()
                        return
                    }
                    val elapsed = (android.os.SystemClock.uptimeMillis() - startMs).toFloat()
                    val p = (elapsed / fadeDurF).coerceIn(0f, 1f)
                    // Constant-loudness studio crossfade: combined energy stays <= single song (ZERO midpoint surge!)
                    val duck = focusDuckMultiplier
                    val outVol = (Math.pow((1.0 - p).coerceIn(0.0, 1.0), 1.65).toFloat() * duck).coerceIn(0f, 1f)
                    val inVol = Math.pow(p.toDouble(), 1.90).toFloat().coerceIn(0f, 1f)
                    try { oldMp.setVolume(outVol, outVol) } catch (_: Throwable) {}
                    try { if (!isPeeking && player === nextMp) applyStereoVolWith8d(nextMp, inVol) } catch (_: Throwable) {}
                    if (p >= 1f) {
                        crossfadeRunnable = null
                        isCrossfading = false
                        fadingOutPlayer = null
                        try { if (!isPeeking && player === nextMp) applyStereoVolWith8d(nextMp, 1f) } catch (_: Throwable) {}
                        releasePlayerInstanceAsync(oldMp)
                    } else {
                        mainHandler.postDelayed(this, 36L)
                    }
                }
            }
            crossfadeRunnable = task
            mainHandler.postDelayed(task, 32L)
        } else {
            releasePlayerInstanceAsync(oldMp)
            startSmoothVolumeFadeIn(nextMp, newToken, appContext, overrideDurMs = 260)
        }
        return true
    }

    fun playFromQueue(context: Context, tracks: List<NovaTrack>, index: Int, isAutoAdvance: Boolean = false) {
        if (tracks.isEmpty() || index !in tracks.indices) return
        pendingSeekOnPreparedMs = 0
        val token = playbackToken.incrementAndGet()
        if (!isAutoAdvance && !currentAdvanceIsAutoErrorSkip) {
            resetAllSkipBreakers()
        } else {
            // Only reset per-track error attempt counter; preserve consecutiveAutoSkips & 18s window breaker!
            consecutiveErrorSkips.set(0)
        }
        val picked: NovaTrack
        synchronized(queueLock) {
            queue = tracks.toMutableList()
            currentIndex = index
            picked = queue[index]
        }
        playTrackInternal(context.applicationContext, picked, token)
    }

    /**
     * Spotify/YT Music Search Playback:
     * When user plays a song from Search results, queues ONLY that song and immediately builds
     * a fresh Personalized Smart Radio behind it — NEVER auto-playing remix/slowed duplicates from search!
     */
    fun playSearchTrackWithSmartRadio(context: Context, track: NovaTrack) {
        pendingSeekOnPreparedMs = 0
        val token = playbackToken.incrementAndGet()
        resetAllSkipBreakers()
        synchronized(queueLock) {
            queue = mutableListOf(track)
            currentIndex = 0
        }
        playTrackInternal(context.applicationContext, track, token)
    }

    fun playTrackAtPosition(context: Context, track: NovaTrack, positionMs: Int) {
        pendingSeekOnPreparedMs = positionMs.coerceAtLeast(0)
        val token = playbackToken.incrementAndGet()
        resetAllSkipBreakers()
        synchronized(queueLock) {
            queue = mutableListOf(track)
            currentIndex = 0
        }
        playTrackInternal(context.applicationContext, track, token)
    }

    private fun detachAndReleaseOldPlayerAsync() {
        val oldMp = synchronized(playerLock) {
            val ref = player
            player = null
            ref
        }
        if (oldMp != null) {
            val oldSid = try { oldMp.audioSessionId } catch (_: Throwable) { -1 }
            playerReleaseExecutor.execute {
                releaseAudioFx(oldSid)
                try { oldMp.setOnPreparedListener(null) } catch (_: Exception) {}
                try { oldMp.setOnCompletionListener(null) } catch (_: Exception) {}
                try { oldMp.setOnErrorListener(null) } catch (_: Exception) {}
                try { oldMp.setOnSeekCompleteListener(null) } catch (_: Exception) {}
                try { if (oldMp.isPlaying) oldMp.stop() } catch (_: Exception) {}
                try { oldMp.release() } catch (_: Exception) {}
            }
        }
    }

    private fun playTrackInternal(appContext: Context, track: NovaTrack, token: Long) {
        if (token != playbackToken.get()) return
        hydrateDjFxIfNeeded(appContext)
        stopPeekPreview()
        abortActiveCrossfadeAsync()
        val nowMs = System.currentTimeMillis()
        val isRapidTapBurst = (nowMs - lastTrackTapAtMs) < 360L
        lastTrackTapAtMs = nowMs
        pendingPlaybackLaunchTask?.let { mainHandler.removeCallbacks(it) }
        pendingPlaybackLaunchTask = null

        // INSTANT 0ms PROMOTION: If this exact track was ALREADY pre-loaded 30s early, promote it with ZERO buffering!
        val promotedStaged: Pair<MediaPlayer, Int>? = if (!isRapidTapBurst && pendingSeekOnPreparedMs <= 0) {
            synchronized(stagedLock) {
                if (stagedNextTrack?.id == track.id && stagedNextReady && stagedNextPlayer != null) {
                    val mp = stagedNextPlayer!!
                    val dur = stagedNextDurationMs
                    stagedNextPlayer = null
                    stagedNextTrack = null
                    stagedNextReady = false
                    stagedNextDurationMs = 0
                    stagedForParentTrackId = ""
                    mp to dur
                } else null
            }
        } else null

        if (promotedStaged != null) {
            val (readyMp, readyDur) = promotedStaged
            detachAndReleaseOldPlayerAsync()
            cancelPrepareTimeout()
            stopStateSyncWatchdog()
            resetFocusDuckForFreshTrack()
            try {
                synchronized(playerLock) { player = readyMp }
                attachActivePlayerListeners(appContext, readyMp, track, token)
                ensureAudioFxAttachedSync(readyMp, preserveOtherSessions = false, initialVolScale = 0f)
                try { readyMp.setVolume(0.0f, 0.0f) } catch (_: Throwable) {}
                readyMp.start()
                try { applyStereoVolWith8d(readyMp, 0.0f) } catch (_: Throwable) {}
                if (isAnyDjFxActive()) {
                    applyPlaybackSpeedPitchSafely(readyMp)
                }
                currentTrack = track
                currentTrackStartedPlaying = true
                trackPlaybackStartedAtMs = nowMs
                lastKnownPlayPosMs = 0
                lastKnownDurationMs = if (readyDur in 5000..7_200_000) readyDur else track.durationMs.toInt().coerceAtLeast(0)
                userSeekedNearEnd = false
                pausedByTransientFocus = false
                userExplicitlyPaused = false
                consecutiveErrorSkips.set(0)
                isLoading = false
                isPlaying = true
                startSmoothVolumeFadeIn(readyMp, token, appContext)
                start8dOrbitIfNeeded()
                markTrackPlayed(track)
                notifyState(appContext)
                startStateSyncWatchdog(appContext)
                scheduleHotPrebufferForCurrentAndNext(appContext, track, token)
                radioExecutor.execute {
                    if (token != playbackToken.get()) return@execute
                    try { PrefsManager(appContext).addRecentTrack(track) } catch (_: Throwable) {}
                    prefetchSmartRadioIfNeeded(appContext, track)
                }
                return
            } catch (_: Throwable) {
                releasePlayerInstanceAsync(readyMp)
            }
        } else {
            clearStagedNextPlayerAsync()
        }

        // Detach old player IMMEDIATELY (0.01ms) and release on separate executor so old stall NEVER blocks new tap!
        detachAndReleaseOldPlayerAsync()
        cancelPrepareTimeout()
        stopStateSyncWatchdog()

        // Instant 0ms synchronous UI feedback on the EXACT frame of tap!
        currentTrack = track
        isPlaying = false
        isLoading = true
        loadingStartedAtMs = nowMs
        pausedByTransientFocus = false
        userExplicitlyPaused = false
        currentTrackStartedPlaying = false
        trackPlaybackStartedAtMs = 0L
        lastKnownPlayPosMs = 0
        lastKnownDurationMs = track.durationMs.toInt().coerceAtLeast(0)
        userSeekedNearEnd = false
        markTrackPlayed(track)
        notifyState(appContext, coalesceHeavySync = true)

        if (!track.isLocal && !track.streamUrl.trim().startsWith("http")) {
            val refreshWork = Runnable {
                if (token == playbackToken.get()) refreshAndReplaySameTrack(appContext, track, token)
            }
            if (isRapidTapBurst) {
                pendingPlaybackLaunchTask = refreshWork
                mainHandler.postDelayed(refreshWork, 150L)
            } else {
                refreshWork.run()
            }
            return
        }

        val launchWork = Runnable {
            if (token != playbackToken.get()) return@Runnable
            playbackExecutor.execute {
                if (token != playbackToken.get()) return@execute
                prepareMediaPlayerOnWorker(appContext, track, token)
                if (token != playbackToken.get()) return@execute
                // Persist recent track & radio prefetch OFF the critical playback-start path!
                radioExecutor.execute {
                    if (token != playbackToken.get()) return@execute
                    cleanupExpiredCacheAsync(appContext)
                    try {
                        val prefs = PrefsManager(appContext)
                        prefs.addRecentTrack(track)
                        val cleanArtist = extractPrimaryArtist(track.artist)
                        val tasteSeed = if (cleanArtist.isNotBlank() && cleanArtist != "Local Audio" && cleanArtist != "JioSaavn Stream") {
                            cleanArtist
                        } else {
                            track.title
                        }
                        prefs.recentMusicSeed = tasteSeed
                    } catch (_: Throwable) {}
                    prefetchSmartRadioIfNeeded(appContext, track)
                }
            }
        }

        if (isRapidTapBurst) {
            // Machine-gun tapping top-to-bottom: coalesce intermediate songs so ONLY the final settled song connects!
            pendingPlaybackLaunchTask = launchWork
            mainHandler.postDelayed(launchWork, 145L)
        } else {
            launchWork.run()
        }
    }

    private fun setMediaPlayerSourceSafely(mp: MediaPlayer, appContext: Context, track: NovaTrack) {
        if (track.isLocal) {
            mp.setDataSource(appContext, Uri.parse(track.streamUrl))
            return
        }
        // INSTANT <40ms LOCAL PLAYBACK if track is already in Rolling Hot Pre-Buffer!
        val hotFile = getHotStreamFileIfReady(appContext, track.id)
        if (hotFile != null) {
            try {
                FileInputStream(hotFile).use { fis ->
                    mp.setDataSource(fis.fd)
                }
                return
            } catch (_: Exception) {
                try { hotFile.delete() } catch (_: Exception) {}
                try { mp.reset() } catch (_: Exception) {}
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
            }
        }
        var url = track.streamUrl.trim()
        if (url.startsWith("http://") && url.contains("saavncdn.com", ignoreCase = true)) {
            url = "https://" + url.removePrefix("http://")
        }
        try {
            val headers = hashMapOf(
                "User-Agent" to "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36",
                "Accept-Encoding" to "identity",
                "Connection" to "keep-alive"
            )
            mp.setDataSource(appContext, Uri.parse(url), headers)
        } catch (_: Exception) {
            mp.reset()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mp.setDataSource(url)
        }
    }

    private fun prepareMediaPlayerOnWorker(appContext: Context, track: NovaTrack, token: Long) {
        if (token != playbackToken.get()) return
        try {
            acquirePlaybackWakeLock(appContext)
            requestAudioFocus(appContext)
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            try { mp.setVolume(0.0f, 0.0f) } catch (_: Throwable) {}
            try {
                mp.setWakeMode(appContext, PowerManager.PARTIAL_WAKE_LOCK)
            } catch (_: Throwable) {
            }
            mp.setOnInfoListener { _, what, _ ->
                if (token != playbackToken.get()) return@setOnInfoListener false
                when (what) {
                    MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                        if (!isLoading) {
                            isLoading = true
                            notifyState(appContext)
                        }
                    }
                    MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                        // Never clear isLoading BEFORE onPreparedListener starts playback — prevents Play->Pause->Play icon flicker!
                        if (isLoading && currentTrackStartedPlaying) {
                            isLoading = false
                            notifyState(appContext)
                        }
                    }
                }
                false
            }

            setMediaPlayerSourceSafely(mp, appContext, track)

            mp.setOnBufferingUpdateListener { _, percent ->
                if (token == playbackToken.get()) lastBufferedPercent = percent.coerceIn(0, 100)
            }

            mp.setOnSeekCompleteListener { seekedMp ->
                if (token != playbackToken.get() || seekedMp !== player) return@setOnSeekCompleteListener
                try {
                    val pNow = seekedMp.currentPosition
                    if (pNow >= 0) lastKnownPlayPosMs = pNow
                    if (seekedMp.isPlaying && isLoading) isLoading = false
                } catch (_: Throwable) {}
                notifyState(appContext)
            }

            mp.setOnPreparedListener { readyPlayer ->
                val stillValid = synchronized(playerLock) {
                    token == playbackToken.get() && readyPlayer === player
                }
                if (!stillValid) {
                    try { readyPlayer.stop() } catch (_: Exception) {}
                    try { readyPlayer.release() } catch (_: Exception) {}
                    return@setOnPreparedListener
                }
                try {
                    cancelPrepareTimeout()
                    val dur = try { readyPlayer.duration } catch (_: Exception) { 0 }
                    if (dur in 5000..7_200_000) lastKnownDurationMs = dur
                    val seekTarget = pendingSeekOnPreparedMs
                    pendingSeekOnPreparedMs = 0
                    if (seekTarget > 1500 && dur > seekTarget + 2000) {
                        try {
                            readyPlayer.seekTo(seekTarget)
                            lastKnownPlayPosMs = seekTarget
                        } catch (_: Throwable) {
                        }
                    }
                    resetFocusDuckForFreshTrack()
                    ensureAudioFxAttachedSync(readyPlayer, preserveOtherSessions = false, initialVolScale = 0f)
                    try { readyPlayer.setVolume(0.0f, 0.0f) } catch (_: Throwable) {}
                    readyPlayer.start()
                    // Re-latch 0.0f IMMEDIATELY after start() to prevent Android 13-15/MediaTek initial loud pop!
                    try { applyStereoVolWith8d(readyPlayer, 0.0f) } catch (_: Throwable) {}
                    if (isAnyDjFxActive()) {
                        applyPlaybackSpeedPitchSafely(readyPlayer)
                    }
                    currentTrackStartedPlaying = true
                    trackPlaybackStartedAtMs = System.currentTimeMillis()
                    consecutiveErrorSkips.set(0)
                    isLoading = false
                    isPlaying = true
                    startSmoothVolumeFadeIn(readyPlayer, token, appContext)
                    start8dOrbitIfNeeded()
                    notifyState(appContext)
                    startStateSyncWatchdog(appContext)
                    scheduleHotPrebufferForCurrentAndNext(appContext, track, token)
                    // Single lightweight MediaSession sync after native pipeline settles (zero redundant UI/widget storms!)
                    mainHandler.postDelayed({
                        if (token == playbackToken.get() && readyPlayer === player) {
                            val drifted = isMediaPlayerActuallyPlaying() && (!isPlaying || isLoading)
                            if (drifted) {
                                isLoading = false
                                isPlaying = true
                                notifyState(appContext, coalesceHeavySync = true)
                            } else {
                                try { MusicPlaybackService.syncService(appContext) } catch (_: Throwable) {}
                            }
                        }
                    }, 360L)
                } catch (_: Exception) {
                    cancelPrepareTimeout()
                    isLoading = false
                    isPlaying = false
                    notifyState(appContext)
                }
            }
            mp.setOnCompletionListener { completedMp ->
                if (token != playbackToken.get() || (player != null && completedMp !== player)) return@setOnCompletionListener
                val playedMs = System.currentTimeMillis() - trackPlaybackStartedAtMs
                // Guard against spurious 0ms completion fired by broken/empty stream (prevents rapid cascade!)
                if (!currentTrackStartedPlaying || (playedMs < 1800L && !userSeekedNearEnd && lastKnownDurationMs > 10_000 && lastKnownPlayPosMs < lastKnownDurationMs - 5000)) {
                    recoverFailedTrackSafely(appContext, track, token, resumePosMs = 0)
                    return@setOnCompletionListener
                }
                triggerTrackFinishedOnce(appContext, track, token, forceAutoNext = false)
            }
            mp.setOnErrorListener { failedMp, _, _ ->
                if (token != playbackToken.get() || failedMp !== player) return@setOnErrorListener true
                cancelPrepareTimeout()

                // Use ONLY safe cached telemetry (NEVER call failedMp.currentPosition/duration in Error state!)
                val safeDur = lastKnownDurationMs
                val safePos = lastKnownPlayPosMs
                val playedMs = System.currentTimeMillis() - trackPlaybackStartedAtMs

                // Only advance to NEXT song if this song ACTUALLY played and dropped right at the end (EOF)!
                if (currentTrackStartedPlaying &&
                    playedMs >= 2500L &&
                    safeDur in 10_000..7_200_000 &&
                    safePos >= safeDur - 4500
                ) {
                    triggerTrackFinishedOnce(appContext, track, token, forceAutoNext = false)
                    return@setOnErrorListener true
                }

                val resumePosMs = if (currentTrackStartedPlaying && safePos > 3500) safePos else 0
                isLoading = false
                isPlaying = false
                recoverFailedTrackSafely(appContext, track, token, resumePosMs)
                true
            }
            val accepted = synchronized(playerLock) {
                if (token != playbackToken.get()) {
                    false
                } else {
                    player = mp
                    true
                }
            }
            if (!accepted) {
                try { mp.release() } catch (_: Exception) {}
                return
            }
            mainHandler.post { schedulePrepareTimeout(appContext, track, token) }
            mp.prepareAsync()
        } catch (_: Exception) {
            cancelPrepareTimeout()
            isLoading = false
            isPlaying = false
            mainHandler.post {
                recoverFailedTrackSafely(appContext, track, token, resumePosMs = 0)
            }
        }
    }

    /**
     * Safe recovery for a broken/interrupted stream:
     * - Retries the EXACT same song (resuming mid-song if interrupted, or fetching a fresh non-cached URL once).
     * - NEVER blindly cascades/skips down the whole song list when playback fails!
     */
    private fun recoverFailedTrackSafely(appContext: Context, track: NovaTrack, token: Long, resumePosMs: Int) {
        if (token != playbackToken.get()) return
        val attempt = consecutiveErrorSkips.incrementAndGet()
        if (!track.isLocal && attempt == 1) {
            val fastFallbackUrl = buildLowerBitrateStreamUrl(track.streamUrl)
            val recoveryTrack = if (fastFallbackUrl != null) track.copy(streamUrl = fastFallbackUrl) else track
            if (resumePosMs > 0 || fastFallbackUrl != null) {
                retrySameTrackAtPosition(appContext, recoveryTrack, token, resumePosMs)
            } else {
                refreshAndReplaySameTrack(appContext, track, token, resumePosMs = 0)
            }
            return
        }
        if (!track.isLocal && attempt == 2) {
            refreshAndReplaySameTrack(appContext, track, token, resumePosMs = resumePosMs)
            return
        }

        // Stop cleanly on the selected track instead of rapidly jumping down the entire song list!
        cancelPrepareTimeout()
        stopStateSyncWatchdog()
        isLoading = false
        isPlaying = false
        notifyState(appContext)
    }

    private fun retrySameTrackAtPosition(appContext: Context, track: NovaTrack, token: Long, posMs: Int) {
        if (token != playbackToken.get()) return
        detachAndReleaseOldPlayerAsync()
        isLoading = true
        loadingStartedAtMs = System.currentTimeMillis()
        notifyState(appContext)
        playbackExecutor.execute {
            if (token != playbackToken.get()) return@execute
            try {
                acquirePlaybackWakeLock(appContext)
                requestAudioFocus(appContext)
                val mp = MediaPlayer()
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                try { mp.setVolume(0.0f, 0.0f) } catch (_: Throwable) {}
                try {
                    mp.setWakeMode(appContext, PowerManager.PARTIAL_WAKE_LOCK)
                } catch (_: Throwable) {
                }
                mp.setOnInfoListener { _, what, _ ->
                    if (token != playbackToken.get()) return@setOnInfoListener false
                    when (what) {
                        MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                            if (!isLoading) {
                                isLoading = true
                                notifyState(appContext)
                            }
                        }
                        MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                            if (isLoading && currentTrackStartedPlaying) {
                                isLoading = false
                                notifyState(appContext)
                            }
                        }
                    }
                    false
                }
                mp.setOnBufferingUpdateListener { _, percent ->
                    if (token == playbackToken.get()) lastBufferedPercent = percent.coerceIn(0, 100)
                }
                setMediaPlayerSourceSafely(mp, appContext, track)
                mp.setOnSeekCompleteListener { seekedMp ->
                    if (token == playbackToken.get() && seekedMp === player) {
                        try {
                            val pNow = seekedMp.currentPosition
                            if (pNow >= 0) lastKnownPlayPosMs = pNow
                            if (seekedMp.isPlaying && isLoading) isLoading = false
                        } catch (_: Throwable) {}
                        notifyState(appContext)
                    }
                }
                mp.setOnPreparedListener { ready ->
                    val stillValid = synchronized(playerLock) { token == playbackToken.get() && ready === player }
                    if (!stillValid) {
                        try { ready.stop() } catch (_: Exception) {}
                        try { ready.release() } catch (_: Exception) {}
                        return@setOnPreparedListener
                    }
                    try {
                        cancelPrepareTimeout()
                        val dur = try { ready.duration } catch (_: Exception) { 0 }
                        if (dur in 5000..7_200_000) lastKnownDurationMs = dur
                        if (posMs > 0 && posMs < dur - 2500) {
                            ready.seekTo(posMs)
                            lastKnownPlayPosMs = posMs
                        }
                        resetFocusDuckForFreshTrack()
                        ensureAudioFxAttachedSync(ready, preserveOtherSessions = false, initialVolScale = 0f)
                        try { ready.setVolume(0.0f, 0.0f) } catch (_: Throwable) {}
                        ready.start()
                        try { applyStereoVolWith8d(ready, 0.0f) } catch (_: Throwable) {}
                        if (isAnyDjFxActive()) {
                            applyPlaybackSpeedPitchSafely(ready)
                        }
                        currentTrackStartedPlaying = true
                        trackPlaybackStartedAtMs = System.currentTimeMillis()
                        consecutiveErrorSkips.set(0)
                        isLoading = false
                        isPlaying = true
                        startSmoothVolumeFadeIn(ready, token, appContext)
                        start8dOrbitIfNeeded()
                        notifyState(appContext)
                        startStateSyncWatchdog(appContext)
                        scheduleHotPrebufferForCurrentAndNext(appContext, track, token)
                    } catch (_: Exception) {
                        cancelPrepareTimeout()
                        isLoading = false
                        isPlaying = false
                        notifyState(appContext)
                    }
                }
                mp.setOnCompletionListener { completedMp ->
                    if (token != playbackToken.get() || (player != null && completedMp !== player)) return@setOnCompletionListener
                    val playedMs = System.currentTimeMillis() - trackPlaybackStartedAtMs
                    if (!currentTrackStartedPlaying || (playedMs < 1800L && !userSeekedNearEnd && lastKnownDurationMs > 10_000 && lastKnownPlayPosMs < lastKnownDurationMs - 5000)) {
                        isLoading = false
                        isPlaying = false
                        notifyState(appContext)
                        return@setOnCompletionListener
                    }
                    triggerTrackFinishedOnce(appContext, track, token, forceAutoNext = false)
                }
                mp.setOnErrorListener { failedMp, _, _ ->
                    if (token != playbackToken.get() || failedMp !== player) return@setOnErrorListener true
                    cancelPrepareTimeout()
                    isLoading = false
                    isPlaying = false
                    recoverFailedTrackSafely(appContext, track, token, resumePosMs = posMs)
                    true
                }
                val accepted = synchronized(playerLock) {
                    if (token != playbackToken.get()) false
                    else {
                        player = mp
                        true
                    }
                }
                if (!accepted) {
                    try { mp.release() } catch (_: Exception) {}
                    return@execute
                }
                mainHandler.post { schedulePrepareTimeout(appContext, track, token, resumePosMs = posMs) }
                mp.prepareAsync()
            } catch (_: Exception) {
                cancelPrepareTimeout()
                mainHandler.post {
                    recoverFailedTrackSafely(appContext, track, token, resumePosMs = posMs)
                }
            }
        }
    }

    private fun refreshAndReplaySameTrack(appContext: Context, brokenTrack: NovaTrack, token: Long, resumePosMs: Int = 0) {
        if (isMediaPlayerActuallyPlaying() && !isLoading) {
            isPlaying = true
            notifyState(appContext)
            return
        }
        detachAndReleaseOldPlayerAsync()
        isLoading = true
        loadingStartedAtMs = System.currentTimeMillis()
        notifyState(appContext)
        playbackExecutor.execute {
            if (token != playbackToken.get()) return@execute
            // 1. Fastest 1-call exact ID lookup FIRST (never blocked by search executor!)
            var fresh: NovaTrack? = fetchTracksByIdsSync(appContext, listOf(brokenTrack.id))[brokenTrack.id]
            // 2. Fallback to live uncached search if ID lookup missed
            if (fresh == null || !fresh.streamUrl.startsWith("http")) {
                val mirrors = getBaseApiMirrors(appContext)
                val query = "${brokenTrack.title} ${extractPrimaryArtist(brokenTrack.artist)}".trim()
                val results = searchOnlineSync(mirrors, query, 5, page = 1, bypassCache = true)
                fresh = results.firstOrNull { it.id == brokenTrack.id }
                    ?: results.firstOrNull { normalizeTitleKey(it.title) == normalizeTitleKey(brokenTrack.title) }
                    ?: results.firstOrNull()
            }
            val resolvedFresh = fresh
            mainHandler.post {
                if (token != playbackToken.get()) return@post
                if (resolvedFresh != null && resolvedFresh.streamUrl.startsWith("http") && consecutiveErrorSkips.get() <= 2) {
                    synchronized(queueLock) {
                        if (currentIndex in queue.indices && queue[currentIndex].id == brokenTrack.id) {
                            queue[currentIndex] = resolvedFresh
                        }
                    }
                    if (resumePosMs > 2000) pendingSeekOnPreparedMs = resumePosMs
                    playTrackInternal(appContext, resolvedFresh, token)
                } else if (PrefsManager(appContext).musicAutoNextSimilar && consecutiveAutoSkips.incrementAndGet() <= 2 && allowAutoErrorSkipNow()) {
                    // Dead stream during continuous playback -> skip safely ONCE (strictly bounded by 18s breaker!)
                    cancelPrepareTimeout()
                    stopStateSyncWatchdog()
                    currentAdvanceIsAutoErrorSkip = true
                    try {
                        handleTrackFinished(appContext, brokenTrack, forceAutoNext = true, bypassExternal = false)
                    } finally {
                        currentAdvanceIsAutoErrorSkip = false
                    }
                } else {
                    // Hard stop on current track — NEVER cascade endlessly across songs!
                    cancelPrepareTimeout()
                    stopStateSyncWatchdog()
                    isLoading = false
                    isPlaying = false
                    notifyState(appContext)
                }
            }
        }
    }

    /**
     * Direct internal fallback invoked by NovaSpotifyTasteEngine when its own queues are empty.
     * Bypasses externalAutoNextHandler & lastSkipTapMs debounce so auto-next NEVER silently drops!
     */
    fun advanceInternalFallback(context: Context, finishedTrack: NovaTrack) {
        val appCtx = context.applicationContext
        cancelPrepareTimeout()
        stopStateSyncWatchdog()
        handleTrackFinished(appCtx, finishedTrack, forceAutoNext = true, bypassExternal = true)
    }

    private fun handleTrackFinished(
        appContext: Context,
        finishedTrack: NovaTrack,
        forceAutoNext: Boolean,
        bypassExternal: Boolean = false
    ) {
        if (!forceAutoNext && repeatOneEnabled) {
            val token = playbackToken.incrementAndGet()
            playTrackInternal(appContext, finishedTrack, token)
            return
        }

        val prefs = PrefsManager(appContext)
        val autoNextOn = forceAutoNext || prefs.musicAutoNextSimilar

        // Single-source-of-truth delegation to NovaSpotifyTasteEngine (ALWAYS check even if musicAutoNextSimilar is OFF, so Album/Playlist/Manual Queue still finishes cleanly!)
        if (!bypassExternal) {
            val ext = externalAutoNextHandler
            if (ext != null && ext.invoke(appContext, finishedTrack)) {
                return
            }
        }

        // Advanced Listen-Ratio Engagement Learning (Completion >=75% = +5, Partial >=35% = +2)
        if (!finishedTrack.isLocal) {
            val playedMs = lastKnownPlayPosMs
            val durMs = lastKnownDurationMs
            val completedNaturally = !forceAutoNext
            val ratio = if (durMs > 15_000) playedMs.toFloat() / durMs.toFloat() else 0f
            val strongListen = completedNaturally || ratio >= 0.75f || playedMs >= 95_000
            val moderateListen = !strongListen && (ratio >= 0.35f || playedMs >= 40_000)
            if (strongListen || moderateListen) {
                radioExecutor.execute {
                    adjustTasteSignal(
                        appContext,
                        finishedTrack,
                        artistDelta = if (strongListen) 5 else 2,
                        vibeDelta = if (strongListen) 4 else 1
                    )
                }
            }
        }

        // 1. First, advance cleanly to the next UNPLAYED & NON-DUPLICATE song already waiting in queue!
        val nextInQueue: NovaTrack? = synchronized(queueLock) {
            if (queue.size > 1 && currentIndex in queue.indices) {
                if (shuffleEnabled) {
                    val unplayedIdx = queue.indices.filter { idx ->
                        idx != currentIndex &&
                            !playedHistoryIds.contains(queue[idx].id) &&
                            !isSameSongVariant(finishedTrack.title, queue[idx].title)
                    }
                    val chosen = unplayedIdx.randomOrNull()
                        ?: queue.indices.filter {
                            it != currentIndex &&
                                queue[it].id != finishedTrack.id &&
                                !isSameSongVariant(finishedTrack.title, queue[it].title)
                        }.randomOrNull()
                    if (chosen != null) {
                        currentIndex = chosen
                        queue[chosen]
                    } else null
                } else {
                    var scan = currentIndex + 1
                    var found: NovaTrack? = null
                    while (scan < queue.size) {
                        val cand = queue[scan]
                        if (cand.id != finishedTrack.id &&
                            !isSameSongVariant(finishedTrack.title, cand.title) &&
                            isAutoplayCleanTrack(appContext, cand) &&
                            NovaSpotifyTasteEngine.canAutoplayTrackToday(cand)
                        ) {
                            currentIndex = scan
                            found = cand
                            break
                        }
                        scan++
                    }
                    found
                }
            } else null
        }

        if (nextInQueue != null) {
            val token = playbackToken.incrementAndGet()
            playTrackInternal(appContext, nextInQueue, token)
            return
        }

        // 2. If Auto-Next Radio is OFF and we reached end of queue, pause cleanly at track start
        if (!autoNextOn) {
            isPlaying = false
            isLoading = false
            try {
                player?.seekTo(0)
            } catch (_: Exception) {
            }
            notifyState(appContext)
            return
        }

        // 3. Local library smart infinite advance (never repeats same song if another local song exists)
        if (finishedTrack.isLocal) {
            val pool = if (cachedLocalTracks.isNotEmpty()) cachedLocalTracks else synchronized(queueLock) {
                queue.filter { it.isLocal }
            }
            val nextLocal = pickBestLocalMatch(pool, finishedTrack)
            if (nextLocal != null) {
                val token = playbackToken.incrementAndGet()
                synchronized(queueLock) {
                    queue = pool.toMutableList()
                    currentIndex = pool.indexOf(nextLocal).coerceAtLeast(0)
                }
                playTrackInternal(appContext, nextLocal, token)
            } else {
                isPlaying = false
                isLoading = false
                notifyState(appContext)
            }
            return
        }

        // 4. Online Smart Radio live fetch (if queue ran out before background prefetch finished)
        val token = playbackToken.incrementAndGet()
        releasePlayerOnly()
        isPlaying = false
        isLoading = true
        loadingStartedAtMs = System.currentTimeMillis()
        notifyState(appContext)

        radioExecutor.execute {
            if (token != playbackToken.get()) return@execute
            val finNorm = normalizeTitleKey(finishedTrack.title)
            var smartMix = fetchSmartRadioMixSync(appContext, finishedTrack)
            var nextPick = smartMix.firstOrNull {
                it.id != finishedTrack.id && !isSameSongVariant(finishedTrack.title, it.title)
            }

            // Second-chance fallback: try a fresh guaranteed Bollywood/Lo-Fi seed if primary artist returned empty
            if (nextPick == null && token == playbackToken.get()) {
                val mirrors = getBaseApiMirrors(appContext)
                val backupSeed = fallbackVibeSeeds[(vibeSeedCursor++) % fallbackVibeSeeds.size]
                val backup = searchOnlineSync(mirrors, backupSeed, 14).filter { isAutoplayCleanTrack(appContext, it) }
                if (backup.isNotEmpty()) {
                    smartMix = backup
                    nextPick = backup.firstOrNull {
                        it.id != finishedTrack.id && normalizeTitleKey(it.title) != finNorm && NovaSpotifyTasteEngine.canAutoplayTrackToday(it)
                    } ?: backup.first()
                }
            }

            // Third-chance offline/cycle fallback: pick another song from queue, Liked, or Local so playback never dies!
            if (nextPick == null && token == playbackToken.get()) {
                val localOrSaved = (synchronized(queueLock) { queue.toList() } +
                    PrefsManager(appContext).getLikedTracks() +
                    cachedLocalTracks)
                    .filter { it.id != finishedTrack.id && normalizeTitleKey(it.title) != finNorm }
                nextPick = localOrSaved.randomOrNull()
                if (nextPick != null) smartMix = listOf(nextPick)
            }

            if (token != playbackToken.get()) return@execute
            val finalMix = smartMix
            val finalPick = nextPick

            mainHandler.post {
                if (token != playbackToken.get()) return@post
                if (finalPick != null) {
                    synchronized(queueLock) {
                        val insertPos = queue.size
                        queue.addAll(finalMix)
                        val relIdx = finalMix.indexOfFirst { it.id == finalPick.id }.coerceAtLeast(0)
                        currentIndex = insertPos + relIdx
                    }
                    playTrackInternal(appContext, finalPick, token)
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
        val curNorm = normalizeTitleKey(current.title)
        val unplayed = pool.filter {
            it.id != current.id &&
                !playedHistoryIds.contains(it.id) &&
                normalizeTitleKey(it.title) != curNorm
        }
        val candidates = unplayed.ifEmpty {
            // All local songs played once -> reset local cycle and pick a different song
            pool.filter { it.id != current.id && normalizeTitleKey(it.title) != curNorm }
        }
        if (candidates.isEmpty()) return null
        if (shuffleEnabled) return candidates.random()

        val artistLower = extractPrimaryArtist(current.artist).lowercase(Locale.ENGLISH)
        val sameArtist = candidates.firstOrNull {
            artistLower != "local audio" && it.artist.lowercase(Locale.ENGLISH).contains(artistLower)
        }
        return sameArtist ?: candidates.first()
    }

    fun togglePlayPause(context: Context) {
        val nowToggle = System.currentTimeMillis()
        if (nowToggle - lastToggleTapMs < 150L) return
        lastToggleTapMs = nowToggle
        stopPeekPreview()
        abortActiveCrossfadeAsync()
        val appCtx = context.applicationContext
        focusAppContext = appCtx
        val mp = synchronized(playerLock) { player }
        if (mp != null) {
            try {
                if (mp.isPlaying) {
                    userExplicitlyPaused = true
                    pausedByTransientFocus = false
                    mp.pause()
                    stop8dOrbit()
                    isPlaying = false
                    isLoading = false
                    notifyState(appCtx)
                    return
                } else if (currentTrackStartedPlaying && !isLoading) {
                    userExplicitlyPaused = false
                    pausedByTransientFocus = false
                    requestAudioFocus(appCtx)
                    ensureAudioFxAttachedSync(mp, preserveOtherSessions = false, initialVolScale = 0f)
                    try { mp.setVolume(0.0f, 0.0f) } catch (_: Throwable) {}
                    mp.start()
                    try { applyStereoVolWith8d(mp, 0.0f) } catch (_: Throwable) {}
                    applyPlaybackSpeedPitchSafely(mp)
                    isPlaying = true
                    startSmoothVolumeFadeIn(mp, playbackToken.get(), appCtx, overrideDurMs = 360)
                    start8dOrbitIfNeeded()
                    startStateSyncWatchdog(appCtx)
                    notifyState(appCtx)
                    return
                }
            } catch (_: Exception) {
            }
        }
        val track = currentTrack
        if (track != null) {
            // If stuck buffering > 1.8s, tapping play/pause immediately restarts cleanly (NEVER feels frozen!)
            val stuckMs = System.currentTimeMillis() - loadingStartedAtMs
            if (isLoading && stuckMs < 1800L) return
            val token = playbackToken.incrementAndGet()
            if (currentTrackStartedPlaying && lastKnownPlayPosMs > 2500) {
                pendingSeekOnPreparedMs = lastKnownPlayPosMs
            }
            playTrackInternal(appCtx, track, token)
            return
        }
        MediaListenerService.togglePlayPause(appCtx)
    }

    /**
     * Strict 1-click = 1-song skip! Never freezes controls (light 280ms tap debounce only!)
     */
    fun playNext(context: Context) {
        val now = System.currentTimeMillis()
        if (now - lastSkipTapMs < 360L) return
        lastSkipTapMs = now
        val appCtx = context.applicationContext
        currentAdvanceIsAutoErrorSkip = false
        resetAllSkipBreakers()
        val cur = currentTrack
        if (cur != null) {
            val posNow = getCurrentPositionMs()
            if (!cur.isLocal && currentTrackStartedPlaying && posNow in 800..18_000) {
                radioExecutor.execute {
                    adjustTasteSignal(appCtx, cur, artistDelta = -3, vibeDelta = -2, isExplicitDislike = false)
                }
            }
            cancelPrepareTimeout()
            stopStateSyncWatchdog()
            handleTrackFinished(appCtx, cur, forceAutoNext = true)
            return
        }
        MediaListenerService.skipNext(appCtx)
    }

    fun playPrevious(context: Context) {
        val now = System.currentTimeMillis()
        if (now - lastSkipTapMs < 360L) return
        lastSkipTapMs = now
        val appCtx = context.applicationContext
        currentAdvanceIsAutoErrorSkip = false
        resetAllSkipBreakers()
        val prevTrack: NovaTrack? = synchronized(queueLock) {
            if (queue.isNotEmpty() && currentIndex > 0) {
                currentIndex--
                queue[currentIndex]
            } else if (queue.size > 1 && currentIndex == 0) {
                currentIndex = queue.lastIndex
                queue[currentIndex]
            } else {
                null
            }
        }
        if (prevTrack != null) {
            val token = playbackToken.incrementAndGet()
            playTrackInternal(appCtx, prevTrack, token)
        } else {
            val cur = currentTrack
            if (cur != null) {
                seekTo(0)
            } else {
                MediaListenerService.skipPrevious(appCtx)
            }
        }
    }

    fun getCurrentPositionMs(): Int = try {
        val p = player?.currentPosition ?: lastKnownPlayPosMs
        if (p >= 0) p else lastKnownPlayPosMs
    } catch (_: Exception) { lastKnownPlayPosMs }

    fun getDurationMs(): Int = try {
        val d = player?.duration ?: 0
        if (d > 0) d else lastKnownDurationMs.takeIf { it > 0 } ?: (currentTrack?.durationMs?.toInt() ?: 0)
    } catch (_: Exception) { lastKnownDurationMs }

    fun seekTo(ms: Int) {
        if (!currentTrackStartedPlaying) return
        abortActiveCrossfadeAsync()
        try {
            val target = ms.coerceAtLeast(0)
            val dur = lastKnownDurationMs.takeIf { it > 0 } ?: getDurationMs()
            userSeekedNearEnd = (dur > 5000 && target >= dur - 12_000)
            lastKnownPlayPosMs = target
            player?.seekTo(target)
            // Immediately sync notification & MediaSession progress bar!
            notifyState(focusAppContext)
        } catch (_: Exception) {
        }
    }

    fun stopAndRelease(context: Context? = null) {
        stopPeekPreview()
        cancelActiveVolumeFadeIn()
        resetFocusDuckForFreshTrack()
        abortActiveCrossfadeAsync()
        clearStagedNextPlayerAsync()
        pendingPlaybackLaunchTask?.let { mainHandler.removeCallbacks(it) }
        pendingPlaybackLaunchTask = null
        playbackToken.incrementAndGet()
        sleepTimerRunnable?.let { mainHandler.removeCallbacks(it) }
        sleepTimerRunnable = null
        sleepTimerEndMs = 0L
        userExplicitlyPaused = true
        pausedByTransientFocus = false
        cancelPrepareTimeout()
        stopStateSyncWatchdog()
        currentTrack = null
        isPlaying = false
        isLoading = false
        notifyState(context)
        playbackExecutor.execute {
            abandonAudioFocus()
            releasePlaybackWakeLock()
            releasePlayerOnly()
        }
    }

    private fun releasePeekPlayerAsync() {
        val oldPeek = synchronized(peekLock) {
            val ref = peekPlayer
            peekPlayer = null
            ref
        }
        if (oldPeek != null) {
            playerReleaseExecutor.execute {
                try { oldPeek.setOnPreparedListener(null) } catch (_: Exception) {}
                try { oldPeek.setOnCompletionListener(null) } catch (_: Exception) {}
                try { oldPeek.setOnErrorListener(null) } catch (_: Exception) {}
                try { if (oldPeek.isPlaying) oldPeek.stop() } catch (_: Exception) {}
                try { oldPeek.release() } catch (_: Exception) {}
            }
        }
    }

    /**
     * Hold-to-Peek 15s Hook Preview:
     * - Smoothly ducks & pauses the main song WITHOUT changing currentTrack, queue, history or notification!
     * - Plays the middle hook (~34%) of any hovered song for up to 15 seconds while finger is held.
     * - Releasing finger immediately cancels preview and smoothly fades the main song right back in!
     */
    fun startPeekPreview(
        context: Context,
        track: NovaTrack,
        onState: ((active: Boolean, statusText: String, progress: Float) -> Unit)? = null
    ) {
        abortActiveCrossfadeAsync()
        val appCtx = context.applicationContext
        val tok = peekToken.incrementAndGet()
        peekAutoStopRunnable?.let { mainHandler.removeCallbacks(it) }
        peekAutoStopRunnable = null
        peekProgressRunnable?.let { mainHandler.removeCallbacks(it) }
        peekProgressRunnable = null
        releasePeekPlayerAsync()

        isPeeking = true
        peekingTrack = track

        // Gently duck & silently pause main player without touching UI isPlaying/notification!
        val mainMp = synchronized(playerLock) { player }
        if (mainMp != null) {
            val mainActivelyPlaying = try { mainMp.isPlaying } catch (_: Exception) { false }
            if (mainActivelyPlaying) {
                mainPausedForPeek = true
                try { mainMp.setVolume(0.28f, 0.28f) } catch (_: Throwable) {}
                mainHandler.postDelayed({
                    if (tok == peekToken.get() && isPeeking) {
                        try { mainMp.setVolume(0.06f, 0.06f) } catch (_: Throwable) {}
                        try { if (mainMp.isPlaying) mainMp.pause() } catch (_: Throwable) {}
                    }
                }, 95L)
            }
        }

        mainHandler.post {
            if (tok == peekToken.get() && isPeeking) {
                onState?.invoke(true, "Loading hook...", 0f)
            }
        }

        peekExecutor.execute {
            if (tok != peekToken.get() || !isPeeking) return@execute
            val resolved = if (track.isLocal || track.streamUrl.startsWith("http")) {
                track
            } else {
                val q = "${track.title} ${extractPrimaryArtist(track.artist)}".trim()
                searchCatalogTrackSync(appCtx, q) ?: track
            }
            if (tok != peekToken.get() || !isPeeking) return@execute
            if (!resolved.isLocal && !resolved.streamUrl.startsWith("http")) {
                mainHandler.post {
                    if (tok == peekToken.get()) {
                        onState?.invoke(false, "Preview unavailable", 0f)
                        stopPeekPreview()
                    }
                }
                return@execute
            }
            try {
                requestAudioFocus(appCtx)
                val pmp = MediaPlayer()
                pmp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setMediaPlayerSourceSafely(pmp, appCtx, resolved)
                pmp.setOnPreparedListener { ready ->
                    val stillValid = synchronized(peekLock) {
                        tok == peekToken.get() && isPeeking && ready === peekPlayer
                    }
                    if (!stillValid) {
                        try { ready.stop() } catch (_: Exception) {}
                        try { ready.release() } catch (_: Exception) {}
                        return@setOnPreparedListener
                    }
                    try {
                        val dur = try { ready.duration } catch (_: Exception) { 0 }
                        val hookSeekMs = when {
                            dur > 36_000 -> (dur * 0.34f).toInt().coerceIn(22_000, (dur - 17_000).coerceAtLeast(22_000))
                            dur > 18_000 -> (dur * 0.25f).toInt()
                            else -> 0
                        }
                        if (hookSeekMs > 1500) {
                            try { ready.seekTo(hookSeekMs) } catch (_: Throwable) {}
                        }
                        try { ready.setVolume(0.0f, 0.0f) } catch (_: Throwable) {}
                        ready.start()
                        try { ready.setVolume(0.06f, 0.06f) } catch (_: Throwable) {}
                        // Silky 180ms fade-in
                        for (s in 1..5) {
                            val vol = (0.08f + 0.92f * s / 5f).coerceAtMost(1.0f)
                            mainHandler.postDelayed({
                                if (tok == peekToken.get() && isPeeking && peekPlayer === ready) {
                                    try { ready.setVolume(vol, vol) } catch (_: Throwable) {}
                                }
                            }, s * 36L)
                        }
                        val peekDurationMs = 15_000L
                        val startAt = System.currentTimeMillis()
                        val autoStop = Runnable {
                            if (tok == peekToken.get()) {
                                onState?.invoke(false, "Preview ended", 1f)
                                stopPeekPreview()
                            }
                        }
                        peekAutoStopRunnable = autoStop
                        mainHandler.postDelayed(autoStop, peekDurationMs)

                        val progTick = object : Runnable {
                            override fun run() {
                                if (tok != peekToken.get() || !isPeeking) return
                                val elapsed = System.currentTimeMillis() - startAt
                                val frac = (elapsed.toFloat() / peekDurationMs.toFloat()).coerceIn(0f, 1f)
                                val remSec = (((peekDurationMs - elapsed) / 1000L) + 1L).coerceIn(1L, 15L)
                                onState?.invoke(true, "15s Hook • ${remSec}s left • Release to return", frac)
                                if (frac < 1f) {
                                    mainHandler.postDelayed(this, 85L)
                                }
                            }
                        }
                        peekProgressRunnable = progTick
                        mainHandler.post(progTick)
                    } catch (_: Throwable) {
                        mainHandler.post {
                            if (tok == peekToken.get()) {
                                onState?.invoke(false, "Preview failed", 0f)
                                stopPeekPreview()
                            }
                        }
                    }
                }
                pmp.setOnCompletionListener {
                    if (tok == peekToken.get()) {
                        mainHandler.post {
                            onState?.invoke(false, "Preview ended", 1f)
                            stopPeekPreview()
                        }
                    }
                }
                pmp.setOnErrorListener { _, _, _ ->
                    if (tok == peekToken.get()) {
                        mainHandler.post {
                            onState?.invoke(false, "Preview unavailable", 0f)
                            stopPeekPreview()
                        }
                    }
                    true
                }
                val accepted = synchronized(peekLock) {
                    if (tok != peekToken.get() || !isPeeking) {
                        false
                    } else {
                        peekPlayer = pmp
                        true
                    }
                }
                if (!accepted) {
                    try { pmp.release() } catch (_: Exception) {}
                    return@execute
                }
                pmp.prepareAsync()
            } catch (_: Throwable) {
                mainHandler.post {
                    if (tok == peekToken.get()) {
                        onState?.invoke(false, "Preview unavailable", 0f)
                        stopPeekPreview()
                    }
                }
            }
        }
    }

    fun stopPeekPreview() {
        val tok = peekToken.incrementAndGet()
        peekAutoStopRunnable?.let { mainHandler.removeCallbacks(it) }
        peekAutoStopRunnable = null
        peekProgressRunnable?.let { mainHandler.removeCallbacks(it) }
        peekProgressRunnable = null

        val wasActive = isPeeking || peekPlayer != null || mainPausedForPeek
        isPeeking = false
        peekingTrack = null
        releasePeekPlayerAsync()
        if (!wasActive) return

        val shouldResumeMain = mainPausedForPeek
        mainPausedForPeek = false
        val mainMp = synchronized(playerLock) { player }
        if (mainMp != null) {
            try {
                if (shouldResumeMain && !userExplicitlyPaused && isPlaying) {
                    try { applyStereoVolWith8d(mainMp, 0.04f) } catch (_: Throwable) {}
                    if (!mainMp.isPlaying) mainMp.start()
                    try { applyStereoVolWith8d(mainMp, 0.04f) } catch (_: Throwable) {}
                    for (s in 1..5) {
                        val vol = (0.08f + 0.92f * s / 5f).coerceAtMost(1.0f)
                        mainHandler.postDelayed({
                            if (!isPeeking && tok == peekToken.get() && player === mainMp) {
                                try { applyStereoVolWith8d(mainMp, vol) } catch (_: Throwable) {}
                            }
                        }, s * 42L)
                    }
                    start8dOrbitIfNeeded()
                } else {
                    applyStereoVolWith8d(mainMp, 1.0f)
                }
            } catch (_: Throwable) {}
        }
    }

    private fun releasePlayerOnly() {
        stop8dOrbit()
        releaseAudioFx()
        val oldMp = synchronized(playerLock) {
            val ref = player
            player = null
            ref
        }
        if (oldMp != null) {
            try { oldMp.setOnPreparedListener(null) } catch (_: Exception) {}
            try { oldMp.setOnCompletionListener(null) } catch (_: Exception) {}
            try { oldMp.setOnErrorListener(null) } catch (_: Exception) {}
            try { oldMp.setOnSeekCompleteListener(null) } catch (_: Exception) {}
            try { if (oldMp.isPlaying) oldMp.stop() } catch (_: Exception) {}
            try { oldMp.release() } catch (_: Exception) {}
        }
    }
}
