package com.darkeio.studypulse

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Size
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * NovaSpotifyTasteEngine v4.0 — Ultra-Smooth 0% Lag Engine (1-Call Feed + Live Trending Boost + Song-Only Direct-Play History)
 * - 1 Single API Call per Home/Batch load (eliminates 24-call network storm -> 0% Lag!)
 * - Deferred Live Trending Charts (Apple Music India Top 100 + JioSaavn Launch Trending) boost trending tracks
 * - Strict Anti-No-Budget, Anti-Cover & Regional Language Leak Filter (Kannada/Malayalam/Tamil/Telugu checked BEFORE Hindi!)
 * - Song-Only Search History with Direct Exact-Song Playback (NEVER opens search results on tap!)
 * - 40%+ Positive Boost, 2-3% Skip Penalty (14-Day Block), 80%+ Owner Auto-Add, Adaptive 95/5 -> 60/40 Language Mix
 */
object NovaSpotifyTasteEngine {

    private const val PREFS_NAME = "novapulse_spotify_taste_v1"
    private const val OWNER_CACHE_PREFS = "novapulse_owner_playlist_v1"
    private const val SEARCH_HIST_PREFS = "novapulse_spotify_search_hist_v1"
    private const val ART_MAP_PREFS = "novapulse_downloaded_art_map_v1"
    private const val USER_PLAYLISTS_PREFS = "novapulse_user_playlists_v1"

    val SUPPORTED_LANGUAGES = listOf(
        "Hindi", "Punjabi", "English", "Bhojpuri", "Haryanvi",
        "Urdu", "Tamil", "Telugu", "Marathi", "Bengali"
    )

    val ALL_MOOD_CODES = listOf(
        "ROMANTIC", "SAD_MELODY", "CHILL_LOFI", "PARTY_PUMP", "HIPHOP_RAP", "ENERGY_POP", "INDIE_VIBE"
    )

    data class OwnerSongEntry(
        val id: String,
        val title: String,
        val artist: String,
        val artworkUrl: String,
        val language: String,
        val mood: String,
        val addedAt: Long,
        val playCount: Int = 1
    )

    data class LanguageProfile(
        val primaryLanguage: String,
        val secondaryLanguage: String,
        val primaryPct: Int,
        val secondaryPct: Int,
        val hasChosenLanguage: Boolean
    )

    data class SearchHistoryEntry(
        val query: String,
        val subtitle: String,
        val artist: String,
        val artworkUrl: String,
        val isSong: Boolean,
        val trackId: String,
        val timestamp: Long
    )

    data class LrcLine(
        val timeMs: Int,
        val text: String
    )

    data class LyricsPayload(
        val synced: List<LrcLine>,
        val plain: String
    )

    data class UserPlaylist(
        val id: String,
        val name: String,
        val shareCode: String,
        val createdBy: String,
        val tracks: List<NovaTrack>,
        val updatedAt: Long,
        val createdAt: Long = updatedAt
    )

    data class ReplaySongEntry(
        val id: String,
        val title: String,
        val artist: String,
        val streamUrl: String,
        val artworkUrl: String,
        val language: String,
        val mood: String,
        val playCount: Int,
        val lastPlayedAt: Long,
        val score: Double
    )

    data class BlockedSongEntry(
        val id: String,
        val title: String,
        val artist: String,
        val artworkUrl: String,
        val blockedAt: Long,
        val expiresAt: Long
    )

    data class BlockedArtistEntry(
        val key: String,
        val displayName: String,
        val artworkUrl: String,
        val blockedAt: Long
    )

    data class ListeningStatsSummary(
        val dailySeconds: Long,
        val weeklySeconds: Long,
        val monthlySeconds: Long,
        val lifetimeSeconds: Long
    )

    // Hard Daily Anti-Repeat Cap: a song plays once + at most 1 repeat (MAX 2 plays/day in autoplay!)
    const val MAX_DAILY_AUTOPLAY_PLAYS = 2

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExec = Executors.newSingleThreadExecutor()
    private val playBuildSeq = java.util.concurrent.atomic.AtomicLong(0L)
    private val resolveNextSeq = java.util.concurrent.atomic.AtomicLong(0L)
    private val directPlayReqSeq = java.util.concurrent.atomic.AtomicLong(0L)
    private val tasteQueueLock = Any()
    @Volatile private var lastUserNextTapMs: Long = 0L
    private var pendingDiscoveryTask: Runnable? = null
    private val lyricsExec = Executors.newSingleThreadExecutor()
    private val artExec = Executors.newSingleThreadExecutor()

    // Persistent Downloaded & Local Song Cover Art Cache (0ms sync hits!)
    private val savedArtPathByKey = ConcurrentHashMap<String, String>()
    private val artLookupAttempted = ConcurrentHashMap.newKeySet<String>()

    private var initialized = false
    private var appCtx: Context? = null

    // In-memory hot caches (ZERO disk/JSON on Main Thread!)
    private val artistScoresMem = ConcurrentHashMap<String, Double>()
    private val moodScoresMem = ConcurrentHashMap<String, Double>()
    private val trackScoresMem = ConcurrentHashMap<String, Double>()
    private val blockedTracksMem = ConcurrentHashMap<String, Long>()
    private val blockedSongMetaMem = ConcurrentHashMap<String, BlockedSongEntry>()
    private val blockedArtistsMem = ConcurrentHashMap<String, BlockedArtistEntry>()
    private val frequentSongsMem = ConcurrentHashMap<String, ReplaySongEntry>()
    private val excludedReplayIdsMem = ConcurrentHashMap.newKeySet<String>()
    private val sessionDismissedIds = ConcurrentHashMap.newKeySet<String>()
    private val langCountsMem = ConcurrentHashMap<String, Int>()

    // Strict Session Anti-Repeat Guard (ID + Normalized Title + Remix/Version Variant Detection)
    private val sessionPlayedLock = Any()
    private val sessionPlayedIds = LinkedHashSet<String>()
    private val sessionPlayedTitleKeys = LinkedHashSet<String>()
    private val sessionPlayedRawTitles = ArrayList<String>()
    private val recentPlayedArtists = ArrayDeque<String>()

    // Persistent Daily Anti-Repeat Tracker (auto-resets every midnight yyyy-MM-dd!)
    @Volatile private var todayPlayDateKey: String = ""
    private val todayTrackIdPlaysMem = ConcurrentHashMap<String, Int>()
    private val todayTitleKeyPlaysMem = ConcurrentHashMap<String, Int>()
    private val recentRepeatGapIds = ArrayDeque<String>()
    private val recentRepeatGapTitles = ArrayDeque<String>()

    // Persistent Daily / Weekly / Monthly / Lifetime Active Listening Time in Seconds (Cloud Synced!)
    private val dailyListenSecMem = ConcurrentHashMap<String, Long>()
    @Volatile private var lifetimeListenSec: Long = 0L
    private var lastListenTickUptimeMs: Long = 0L
    private var listenTickRemainderMs: Long = 0L
    private var unsavedListenSec: Int = 0
    private val variantNoiseRegex = Regex(
        """\b(remix|lofi|lo\s*fi|slowed|reverb|unplugged|acoustic|instrumental|karaoke|cover|mashup|reprise|version|female|male|sad|dance|club|dj|8d|ringtone|sped\s*up|status|lyrics|lyric|live|official|audio|video|from|mix|edit|extended|radio|flip|bootleg|trap|bass|boosted|chill)\b""",
        RegexOption.IGNORE_CASE
    )

    // Music directors/composers often listed FIRST on JioSaavn before the lead vocalist
    private val COMPOSER_FIRST_PREFIXES = setOf(
        "pritam", "pritam chakraborty", "tanishk bagchi", "sachin-jigar", "sachin jigar",
        "vishal-shekhar", "vishal shekhar", "shankar-ehsaan-loy", "shankar ehsaan loy",
        "jeet gannguli", "rochak kohli", "sajid-wajid", "salim-sulaiman", "sohail sen",
        "amaal mallik", "amit trivedi", "a.r. rahman", "ar rahman", "laxmikant-pyarelal",
        "nadeem-shravan", "jatin-lalit", "anu malik", "viju shah", "sandeep chowta"
    )

    // Pull-to-refresh rotation salt + Cloud sync debounce
    @Volatile private var refreshSalt = 0
    @Volatile private var userTasteCloudSyncedUid = ""
    @Volatile private var userPlaylistsCloudSyncedUid = ""
    private var playlistsCloudPushRunnable: Runnable? = null
    @Volatile private var isBuildingYtRadio = false
    private val ytAutoplayQueue = ArrayList<NovaTrack>()
    private var cloudPushRunnable: Runnable? = null
    private val sessionMoodsMem = ArrayList<String>()
    private val lyricsCache = ConcurrentHashMap<String, String>()
    private val syncedLyricsCache = ConcurrentHashMap<String, LyricsPayload>()
    private val lyricsMissSet = ConcurrentHashMap.newKeySet<String>()

    // Live Official Trending Titles, Artists, Top Charts & Editorial Playlists (cached 6 hours)
    private val liveTrendingTitles = ConcurrentHashMap.newKeySet<String>()
    private val liveTrendingArtistsByLang = ConcurrentHashMap<String, CopyOnWriteArrayList<String>>()
    @Volatile private var liveTopChartsCache: List<NovaOnlinePlaylist> = emptyList()
    @Volatile private var liveEditorialPlaylistsCache: List<NovaOnlinePlaylist> = emptyList()
    @Volatile private var lastChartFetchMs = 0L
    @Volatile private var isFetchingCharts = false

    fun getOfficialHomeCharts(ctx: Context): List<NovaOnlinePlaylist> {
        val lp = getLanguageProfile(ctx)
        val sec = getSecondaryLanguages(ctx)
        val all = liveTopChartsCache
        if (all.isEmpty()) return emptyList()
        val matched = all.filter { pl ->
            pl.language.isBlank() ||
                pl.language.equals(lp.primaryLanguage, true) ||
                sec.any { it.equals(pl.language, true) }
        }
        return (matched.ifEmpty { all }).take(10)
    }

    fun getOfficialEditorialPlaylists(ctx: Context): List<NovaOnlinePlaylist> {
        val lp = getLanguageProfile(ctx)
        val sec = getSecondaryLanguages(ctx)
        val all = liveEditorialPlaylistsCache
        if (all.isEmpty()) return emptyList()
        val matched = all.filter { pl ->
            pl.language.isBlank() ||
                pl.language.equals(lp.primaryLanguage, true) ||
                sec.any { it.equals(pl.language, true) }
        }
        return (matched.ifEmpty { all }).take(12)
    }

    @Volatile private var cachedPrimaryLang = "Hindi"
    @Volatile private var cachedSecondaryLang = ""
    @Volatile private var cachedSecondaryLangs: List<String> = emptyList()
    @Volatile private var cachedSecondaryPct = 0

    val CURATED_ONBOARDING_ARTISTS: Map<String, List<String>> = linkedMapOf(
        "Hindi" to listOf("Arijit Singh", "Pritam", "Anuv Jain", "Shreya Ghoshal", "Vishal Mishra", "Jubin Nautiyal", "Aditya Rikhari", "Darshan Raval", "Atif Aslam", "KK"),
        "Punjabi" to listOf("Diljit Dosanjh", "Karan Aujla", "AP Dhillon", "Shubh", "Sidhu Moose Wala", "Talwiinder", "Guru Randhawa", "Harrdy Sandhu"),
        "English" to listOf("The Weeknd", "Taylor Swift", "Billie Eilish", "Ed Sheeran", "Arctic Monkeys", "Coldplay", "Dua Lipa", "Justin Bieber"),
        "Urdu" to listOf("Atif Aslam", "Ali Sethi", "Hasan Raheem", "Kaifi Khalil", "Bayaan", "Nusrat Fateh Ali Khan"),
        "Bhojpuri" to listOf("Pawan Singh", "Khesari Lal Yadav", "Shilpi Raj", "Neelkamal Singh"),
        "Tamil" to listOf("Anirudh Ravichander", "A.R. Rahman", "Yuvan Shankar Raja", "Sid Sriram"),
        "Telugu" to listOf("Devi Sri Prasad", "Thaman S", "Sid Sriram", "Anirudh Ravichander")
    )
    @Volatile private var cachedLangChosen = false
    @Volatile private var cachedManualMood = ""
    @Volatile private var cachedQualifiedListens = 0
    @Volatile private var cachedAutoPlayOwnerPlaylist = false

    // Live Playback Session Tracker
    private var trackedTrack: NovaTrack? = null
    private var trackedMaxRatio: Float = 0f
    private var trackedMaxPosMs: Long = 0L
    private var trackedPositiveDone = false
    private var trackedDeepDone = false
    private var trackedOwnerDone = false
    private var autoAdvancingNow = false

    // Priority Queues: 1) manualQueue -> 2) activeContextQueue (Album / Playlist / Owner) -> 3) ytAutoplayQueue (60% Repeat / 40% New) -> 4) smartPool
    private val manualQueue = ArrayList<NovaTrack>()
    private val activeContextQueue = ArrayList<NovaTrack>()
    @Volatile private var activeContextType: String = ""
    private val smartPool = ArrayList<NovaTrack>()
    private val resolvedTrackCache = ConcurrentHashMap<String, NovaTrack>()

    @Volatile private var ownerPlaylistCache: List<OwnerSongEntry> = emptyList()
    @Volatile private var ownerTopMoods: List<String> = listOf("ROMANTIC", "CHILL_LOFI", "SAD_MELODY")
    @Volatile private var ownerTopArtists: List<String> = emptyList()
    @Volatile private var isRefillingSmartPool = false

    private val uiListeners = LinkedHashSet<() -> Unit>()
    private val uiNotifyRunnable = Runnable {
        for (l in uiListeners.toList()) {
            try { l.invoke() } catch (_: Throwable) {}
        }
    }

    // Hard-blocked Poetry, Podcast, No-Budget Covers, Slowed/Reverb & Fake Compilation Spam
    private val JUNK_AND_NO_BUDGET_KEYWORDS = listOf(
        "poetry", "poet", "shayari", "shayri", "kavita", "nazm", "ghazal recitation",
        "podcast", "episode", "ep.", "ep ", "speech", "motivational", "dialogue",
        "monologue", "story", "audiobook", "ringtone", "whatsapp status", "status video",
        "comedy", "standup", "interview", "news", "aarti", "chalisa", "mantra", "bhajan",
        "karaoke", "8d audio", "8d song", "mashup", "non stop", "non-stop", "lofi flip", "lofi mix",
        "slowed", "reverb", "sped up", "speed up", "tiktok", "dj remix", "dj mix",
        "viral songs 202", "trending songs 202", "top hits 202", "cover version",
        "tribute", "instrumental", "ring tone", "unplugged", "acoustic cover",
        "lo-fi remix", "bass boosted", "nightcore", "chipmunk", "remix by", "reprise",
        "punjabi version", "hindi version", "female version", "male version", "sad version",
        "club mix", "medley", "jukebox", "mtv unplugged", "mixtape", "parody", "funny",
        "gaon dikhadu", "dikhadu", "farukha", "kiklikalerdi", "sultan khurana",
        "bgm", "theme music", "teaser", "trailer", "promo", "orchestra", "dhol mix",
        "ghazal", "gajal", "qawwali", "katha", "pravachan", "naat", "devotional", "mushaira",
        "nagpuri", "khortha", "santhali", "chhattisgarhi", "garba mixing", "bassboster",
        "bassbooster", "vibration mix", "competition mix", "sound check", "arkestra", "kolhapur",
        "achyutam", "keshavam", "madhavas", "krishna", "radhe", "govind", "hanuman", "mahadev",
        "shiv tandav", "kirtan", "stotra", "stotram", "iskcon", "hare rama", "hare krishna",
        "shri ram", "jai shri", "mata rani", "suprabhatam", "gayatri", "bhakti", "namah shivaya"
    )

    // Regional Non-Hindi Detectors (CHECKED FIRST -> prevents Kannada/Malayalam/Tamil/Telugu bleed!)
    private val KANNADA_MARKERS = listOf(
        "kannada", "kaviraj", "modala", "maleyanthe", "mungaru", "sanjith hegde",
        "arjun janya", "raghu dixit", "chandan shetty", "vijay prakash", "charan raj",
        "yogaraj bhat", "jayanth kaikini", "vasuki vaibhav", "mano murthy", "ajaneesh",
        "ninna", "nanna", "preeti", "hrudaya", "kanasu", "baaro", "helu", "nodide"
    )
    private val MALAYALAM_MARKERS = listOf(
        "malayalam", "vineeth sreenivasan", "sushin shyam", "hesham abdul", "k. s. chithra",
        "ks chithra", "gopi sundar", "shaan rahman", "bijibal", "job kurian", "entammede",
        "malare", "pranayam", "mizhi", "mazha"
    )
    private val TAMIL_ARTISTS = listOf(
        "anirudh", "yuvan shankar", "g. v. prakash", "gv prakash", "harris jayaraj",
        "sid sriram", "dhanush", "santhosh narayanan", "hiphop tamizha", "ilayaraja",
        "tamil", "kaadhal", "uyire", "nenje", "vaa vaathi", "arabic kuthu"
    )
    private val TELUGU_ARTISTS = listOf(
        "devi sri prasad", "thaman", "ss thaman", "ram miriyala", "mangli",
        "anurag kulkarni", "keeravani", "m. m. keeravani", "sri krishna",
        "telugu", "prema", "naa", "nuvvu", "butta bomma", "oo antava"
    )
    private val BHOJPURI_ARTISTS = listOf(
        "pawan singh", "khesari lal", "nirahua", "ritesh pandey", "pramod premi",
        "neelkamal", "shilpi raj", "antriksha", "ankush raja", "arvind akela", "kallu", "bhojpuri"
    )
    private val HARYANVI_ARTISTS = listOf(
        "masoom sharma", "sapna choudhary", "renuka panwar", "gulzaar chhaniwala",
        "dhanda nyoliwala", "khasa aala chahar", "ajay hooda", "amit saini", "sumit goswami", "haryanvi"
    )
    private val PUNJABI_ARTISTS = listOf(
        "diljit", "karan aujla", "ap dhillon", "shubh", "sidhu moose", "gurinder gill",
        "talwiinder", "ammy virk", "harrdy sandhu", "jass manak", "guru randhawa",
        "parmish", "babbu maan", "satinder sartaaj", "gippy grewal", "nirvair pannu",
        "cheema y", "navaan sandhu", "arslan nizami", "kaka", "mankirt", "jordan sandhu",
        "sunanda sharma", "nimrat khaira", "garry sandhu", "sharry mann", "prophec"
    )
    private val MARATHI_ARTISTS = listOf("ajay-atul", "ajay atul", "avadhoot gupte", "marathi")
    private val BENGALI_ARTISTS = listOf("anupam roy", "fossils", "rupam islam", "nachiketa", "bengali")
    private val GUJARATI_MARKERS = listOf("gujarati", "aditya gadhvi", "kirtidan gadhvi", "kinjal dave", "geeta rabari")

    private val HINDI_ARTISTS = listOf(
        "arijit", "pritam", "shreya", "atif", "vishal mishra", "jubin", "darshan raval",
        "mohit chauhan", "sonu nigam", "kk", "armaan malik", "sachet", "parampara",
        "amit trivedi", "mithoon", "sachin-jigar", "vishal-shekhar", "anuv jain",
        "aditya rikhari", "prateek kuhad", "mitraz", "zaeden", "faheem abdullah",
        "tanishk", "b praak", "tulsi kumar", "neha kakkar", "asees kaur", "rochak kohli",
        "shilpa rao", "raghav chaitanya", "papon", "rahat fateh", "mustafa zahid",
        "alisha chinai", "udit narayan", "kumar sanu", "alka yagnik", "lata", "kishore",
        "rafi", "seedhe maut", "raftaar", "kr\$na", "krsna", "divine", "emiway", "king",
        "aparshakti", "savi kahlon", "jeet gannguli", "palak muchhal", "shaan",
        "javed ali", "shafqat amanat", "ankit tiwari", "badshah", "honey singh", "mc stan", "paradox", "hanumankind"
    )
    private val ENGLISH_ARTISTS = listOf(
        "the weeknd", "weeknd", "billie eilish", "taylor swift", "ed sheeran", "drake",
        "justin bieber", "dua lipa", "alan walker", "charlie puth", "shawn mendes",
        "ariana grande", "bruno mars", "coldplay", "imagine dragons", "eminem", "travis scott",
        "post malone", "lana del rey", "arctic monkeys", "cigarettes after sex", "jvke",
        "harry styles", "olivia rodrigo", "sabrina carpenter", "sza", "kendrick", "future",
        "maroon 5", "chainsmokers", "avicii", "marshmello", "calvin harris", "adele", "zayn",
        "lady gaga", "gracie abrams", "chappell roan", "benson boone", "teddy swims"
    )

    // Verified High-Budget Multi-Singer Studio Queries (Balanced diversity — ZERO single-composer hijack!)
    private val STUDIO_QUERIES_HINDI_BY_MOOD = mapOf(
        "ROMANTIC" to listOf(
            "Shreya Ghoshal Arijit Singh",
            "Vishal Mishra Atif Aslam",
            "Jubin Nautiyal Darshan Raval",
            "Mohit Chauhan Armaan Malik",
            "Sonu Nigam Shreya Ghoshal",
            "Sachet Tandon Parampara",
            "Shilpa Rao Arijit Singh",
            "Aparshakti Khurana Savi Kahlon"
        ),
        "SAD_MELODY" to listOf(
            "Atif Aslam Mithoon",
            "KK Mohit Chauhan",
            "B Praak Vishal Mishra",
            "Arijit Singh Palak Muchhal",
            "Darshan Raval Jubin Nautiyal",
            "Sonu Nigam Rahat Fateh Ali Khan"
        ),
        "CHILL_LOFI" to listOf(
            "Anuv Jain Aditya Rikhari",
            "Prateek Kuhad Mitraz",
            "Faheem Abdullah Zaeden",
            "King Savi Kahlon",
            "Hasan Raheem Kaavish"
        ),
        "PARTY_PUMP" to listOf(
            "Diljit Dosanjh Badshah",
            "Karan Aujla Yo Yo Honey Singh",
            "Neha Kakkar Vishal-Shekhar",
            "Shreya Ghoshal Benny Dayal"
        ),
        "HIPHOP_RAP" to listOf("Seedhe Maut", "KR\$NA Raftaar", "DIVINE", "King Hanumankind"),
        "ENERGY_POP" to listOf("Shilpa Rao Vishal-Shekhar", "Armaan Malik Darshan Raval", "Sunidhi Chauhan Arijit Singh"),
        "INDIE_VIBE" to listOf("Anuv Jain Aditya Rikhari", "Amit Trivedi Prateek Kuhad", "King Aparshakti Khurana", "Mitraz Faheem Abdullah")
    )

    private val progressWatcher = object : Runnable {
        override fun run() {
            val ctx = appCtx ?: return
            val cur = NovaMusicEngine.currentTrack
            if (cur != null && NovaMusicEngine.isPlaying) {
                accumulateActiveListeningTime(ctx, forceFlush = false)
                val pos = NovaMusicEngine.getCurrentPositionMs().toLong().coerceAtLeast(0L)
                val dur = NovaMusicEngine.getDurationMs().toLong()
                if (dur > 5_000L) {
                    val ratio = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    if (trackedTrack?.id == cur.id) {
                        if (ratio > trackedMaxRatio) trackedMaxRatio = ratio
                        if (pos > trackedMaxPosMs) trackedMaxPosMs = pos

                        if (!trackedPositiveDone && trackedMaxRatio >= 0.40f && (trackedMaxPosMs >= 15_000L || dur <= 40_000L)) {
                            trackedPositiveDone = true
                            recordPositiveListen(ctx, cur, isDeep = false)
                        }
                        if (!trackedDeepDone && trackedMaxRatio >= 0.75f) {
                            trackedDeepDone = true
                            recordPositiveListen(ctx, cur, isDeep = true)
                        }
                        if (!trackedOwnerDone && trackedMaxRatio >= 0.80f && !cur.isLocal && NovaCloudHub.isCurrentUserAdmin()) {
                            trackedOwnerDone = true
                            addTrackToOwnerPlaylist(ctx, cur)
                        }
                        // Auto-next is handled via NovaMusicEngine.externalAutoNextHandler (single source of truth -> 0 race bugs!)
                    }
                }
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    private val engineListener: (NovaTrack?, Boolean) -> Unit = { track, playing ->
        val ctx = appCtx
        if (ctx != null) {
            if (track != null) resolvedTrackCache[track.id] = track
            val prev = trackedTrack
            if (track?.id != prev?.id) {
                if (lastListenTickUptimeMs > 0L) {
                    accumulateActiveListeningTime(ctx, forceFlush = true)
                    lastListenTickUptimeMs = 0L
                }
                if (prev != null) finalizeCurrentTrackSession(ctx)
                trackedTrack = track
                trackedMaxRatio = 0f
                trackedMaxPosMs = 0L
                trackedPositiveDone = false
                trackedDeepDone = false
                trackedOwnerDone = false
                if (track != null) {
                    markSessionTrackPlayed(track, recordDailyPlay = true, ctxForPersist = ctx)
                    if (smartPool.size < 4) ensureSmartPoolWarm(ctx)
                }
            }
            mainHandler.removeCallbacks(progressWatcher)
            if (playing && track != null) {
                if (lastListenTickUptimeMs == 0L) {
                    lastListenTickUptimeMs = android.os.SystemClock.uptimeMillis()
                }
                mainHandler.postDelayed(progressWatcher, 1000L)
            } else if (lastListenTickUptimeMs > 0L) {
                accumulateActiveListeningTime(ctx, forceFlush = true)
                lastListenTickUptimeMs = 0L
            }
        }
    }

    fun init(ctx: Context) {
        val app = ctx.applicationContext
        appCtx = app
        if (initialized) return
        initialized = true
        hydrateMemoryFromPrefs(app)
        hydrateSavedArtMap(app)
        ownerPlaylistCache = loadLocalOwnerPlaylist(app)
        NovaMusicEngine.addListener(engineListener)
        NovaMusicEngine.externalAutoNextHandler = { ctxNow, _ ->
            if (NovaLiveHub.isAiDjRoomActive()) {
                NovaLiveHub.advanceAiDjRoomTrack(ctxNow)
                true
            } else if (NovaLiveHub.shouldSuppressLocalAutoNext(ctxNow)) {
                true
            } else {
                val p = PrefsManager(ctxNow)
                val hasQueued = synchronized(tasteQueueLock) { manualQueue.isNotEmpty() || activeContextQueue.isNotEmpty() }
                if (hasQueued || p.musicAutoNextSimilar) {
                    finalizeCurrentTrackSession(ctxNow)
                    playNextSmartOrQueued(ctxNow, isAutoAdvance = true)
                    true
                } else {
                    false
                }
            }
        }
        NovaMusicEngine.externalPeekNextTrackProvider = { ctxNow, curTrack ->
            peekNextTrackForPreload(ctxNow, curTrack)
        }
        NovaMusicEngine.externalConsumeStagedNextHandler = { ctxNow, nextTrack ->
            consumePreloadedNextTrack(ctxNow, nextTrack)
        }
        syncOwnerPlaylistFromCloud(app)
        syncUserTasteFromCloud(app)
        syncUserPlaylistsFromCloud(app)
        // Defer live trending chart fetch by 3s so Music opening has 0% network contention!
        mainHandler.postDelayed({ refreshLiveTrendingChartsAsync(app) }, 3000L)
    }

    // ================= LIGHTWEIGHT DEFERRED LIVE TRENDING CHARTS (APPLE MUSIC IN + JIOSAAVN LAUNCH) =================

    fun refreshLiveTrendingChartsAsync(ctx: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (isFetchingCharts) return
        if (!force && liveTrendingTitles.isNotEmpty() && (now - lastChartFetchMs) < 6L * 3_600_000L) return
        isFetchingCharts = true

        ioExec.execute {
            try {
                fetchJioSaavnOfficialTrending()
            } catch (_: Throwable) {}
            try {
                fetchItunesIndiaTopChart()
            } catch (_: Throwable) {}
            lastChartFetchMs = System.currentTimeMillis()
            isFetchingCharts = false
        }
    }

    private fun fetchJioSaavnOfficialTrending() {
        var conn: HttpURLConnection? = null
        try {
            val url = "https://www.jiosaavn.com/api.php?__call=webapi.getLaunchData&api_version=4&_format=json&_marker=0&ctx=web6dot0"
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 4500; readTimeout = 4500
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15) Chrome/126.0 Mobile")
            }
            if (conn.responseCode !in 200..299) return
            val root = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })

            val arr = root.optJSONArray("new_trending")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    if (!o.optString("type", "").equals("song", true)) continue
                    val title = cleanHtmlEntities(o.optString("title", "").trim())
                    val lang = normalizeApiLang(o.optString("language", ""))
                    val artist = cleanHtmlEntities(
                        o.optJSONObject("more_info")?.optJSONObject("artistMap")?.optJSONArray("primary_artists")
                            ?.optJSONObject(0)?.optString("name", "").orEmpty()
                    )
                    if (title.length >= 2 && !isJunkText("$title $artist")) {
                        liveTrendingTitles.add(title.lowercase(Locale.ENGLISH))
                        if (lang.isNotBlank() && artist.length >= 3) {
                            val list = liveTrendingArtistsByLang.getOrPut(lang) { CopyOnWriteArrayList() }
                            if (!list.contains(artist) && list.size < 12) list.add(artist)
                        }
                    }
                }
            }

            fun parseLaunchPlaylists(jsonArr: JSONArray?, fallbackSub: String): List<NovaOnlinePlaylist> {
                if (jsonArr == null) return emptyList()
                val out = ArrayList<NovaOnlinePlaylist>()
                val seen = HashSet<String>()
                for (i in 0 until jsonArr.length()) {
                    val o = jsonArr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "").trim()
                    val title = cleanHtmlEntities(o.optString("title", "").trim())
                    if (id.isBlank() || title.isBlank() || !seen.add(id)) continue
                    if (isJunkText(title)) continue
                    val rawImg = o.optString("image", "").trim().replace("150x150", "500x500").replace("http://", "https://")
                    val lang = normalizeApiLang(o.optString("language", ""))
                    val cnt = o.optString("count", "").toIntOrNull()
                        ?: o.optJSONObject("more_info")?.optString("song_count", "")?.toIntOrNull()
                        ?: 0
                    val rawSub = cleanHtmlEntities(o.optString("subtitle", "").trim())
                    val sub = when {
                        rawSub.isNotBlank() && !rawSub.equals("playlist", true) -> rawSub
                        cnt > 0 && lang.isNotBlank() -> "$cnt songs • $lang"
                        cnt > 0 -> "$cnt songs"
                        lang.isNotBlank() -> "$lang $fallbackSub"
                        else -> fallbackSub
                    }
                    out.add(NovaOnlinePlaylist(id, title, sub, rawImg.takeIf { it.startsWith("http") }, cnt, lang))
                }
                return out
            }

            val parsedCharts = parseLaunchPlaylists(root.optJSONArray("charts"), "Top Chart")
            val parsedEditorial = parseLaunchPlaylists(root.optJSONArray("top_playlists"), "Editorial Playlist")
            if (parsedCharts.isNotEmpty()) liveTopChartsCache = parsedCharts
            if (parsedEditorial.isNotEmpty()) liveEditorialPlaylistsCache = parsedEditorial
            if (parsedCharts.isNotEmpty() || parsedEditorial.isNotEmpty()) notifyUiChanged()
        } catch (_: Throwable) {
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun fetchItunesIndiaTopChart() {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("https://itunes.apple.com/in/rss/topsongs/limit=60/json").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 4500; readTimeout = 4500
                setRequestProperty("User-Agent", "NovaPulseMusic/11.0")
            }
            if (conn.responseCode !in 200..299) return
            val entries = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                .optJSONObject("feed")?.optJSONArray("entry") ?: return
            for (i in 0 until entries.length()) {
                val e = entries.optJSONObject(i) ?: continue
                val title = e.optJSONObject("im:name")?.optString("label", "")
                    ?.replace(Regex("\\s*\\(From .*?\\)", RegexOption.IGNORE_CASE), "")?.trim().orEmpty()
                val artist = e.optJSONObject("im:artist")?.optString("label", "")?.trim().orEmpty()
                if (title.length >= 2 && !isJunkText("$title $artist")) {
                    liveTrendingTitles.add(title.lowercase(Locale.ENGLISH))
                    val lang = detectLanguage(title, artist)
                    if (lang in SUPPORTED_LANGUAGES && artist.length >= 3) {
                        val list = liveTrendingArtistsByLang.getOrPut(lang) { CopyOnWriteArrayList() }
                        val firstArt = artist.split(",", "&").firstOrNull()?.trim().orEmpty()
                        if (firstArt.length >= 3 && !list.contains(firstArt) && list.size < 12) list.add(firstArt)
                    }
                }
            }
        } catch (_: Throwable) {
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun normalizeApiLang(raw: String): String = when (raw.lowercase(Locale.ENGLISH).trim()) {
        "hindi" -> "Hindi"; "punjabi" -> "Punjabi"; "english" -> "English"; "bhojpuri" -> "Bhojpuri"
        "haryanvi" -> "Haryanvi"; "urdu" -> "Urdu"; "tamil" -> "Tamil"; "telugu" -> "Telugu"
        "marathi" -> "Marathi"; "bengali" -> "Bengali"; "kannada" -> "Kannada"; "malayalam" -> "Malayalam"
        else -> ""
    }

    private fun cleanHtmlEntities(s: String): String =
        s.replace("&quot;", "\"").replace("&amp;", "&").replace("&#039;", "'").replace("&apos;", "'")

    // ================= PERSISTENCE (IN-MEMORY HOT CACHE) =================

    private fun hydrateMemoryFromPrefs(ctx: Context) {
        val p = prefs(ctx)
        cachedLangChosen = p.getBoolean("lang_chosen", false)
        cachedPrimaryLang = p.getString("lang_primary", "Hindi")?.takeIf { it.isNotBlank() } ?: "Hindi"
        cachedSecondaryLang = p.getString("lang_secondary", "") ?: ""
        val rawSecList = (p.getString("lang_secondaries_csv", "") ?: "")
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals(cachedPrimaryLang, true) && it in SUPPORTED_LANGUAGES }
            .distinct()
        cachedSecondaryLangs = if (rawSecList.isNotEmpty()) {
            rawSecList
        } else if (cachedSecondaryLang.isNotBlank() && !cachedSecondaryLang.equals(cachedPrimaryLang, true)) {
            listOf(cachedSecondaryLang)
        } else {
            emptyList()
        }
        cachedSecondaryPct = p.getInt("lang_secondary_pct", 0).coerceIn(0, 45)
        cachedManualMood = p.getString("manual_mood_override", "") ?: ""
        cachedQualifiedListens = p.getInt("qualified_listens", 0)
        cachedAutoPlayOwnerPlaylist = p.getBoolean("auto_play_owner_playlist", false)

        synchronized(sessionMoodsMem) {
            sessionMoodsMem.clear()
            (p.getString("session_moods", "") ?: "").split(",").filter { it.isNotBlank() }.forEach {
                sessionMoodsMem.add(it)
            }
        }
        loadDoubleMap(p.getString("artist_scores", "{}"), artistScoresMem)
        loadDoubleMap(p.getString("mood_scores", "{}"), moodScoresMem)
        loadDoubleMap(p.getString("track_scores", "{}"), trackScoresMem)
        // Gently rebalance legacy composer-first inflation (e.g. old Pritam dominance bug)
        for (comp in COMPOSER_FIRST_PREFIXES) {
            val curVal = artistScoresMem[comp] ?: continue
            if (curVal > 12.0) artistScoresMem[comp] = 10.0
        }
        blockedTracksMem.clear()
        blockedSongMetaMem.clear()
        blockedArtistsMem.clear()
        frequentSongsMem.clear()
        excludedReplayIdsMem.clear()
        val nowMs = System.currentTimeMillis()
        // One-time cleanup: clear legacy songs that were mistakenly auto-blocked by early skips
        if (!p.getBoolean("cleared_legacy_autoblock_v1", false)) {
            p.edit()
                .remove("blocked_tracks")
                .remove("blocked_songs_meta_json")
                .putBoolean("cleared_legacy_autoblock_v1", true)
                .apply()
        }
        try {
            val obj = JSONObject(p.getString("blocked_tracks", "{}") ?: "{}")
            val ks = obj.keys()
            while (ks.hasNext()) {
                val k = ks.next(); val exp = obj.optLong(k, 0L)
                if (exp > nowMs) blockedTracksMem[k] = exp
            }
        } catch (_: Throwable) {}
        try {
            val arr = JSONArray(p.getString("blocked_songs_meta_json", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                val exp = o.optLong("expiresAt", nowMs + 14L * 86_400_000L)
                if (id.isNotBlank() && exp > nowMs) {
                    blockedTracksMem[id] = exp
                    blockedSongMetaMem[id] = BlockedSongEntry(
                        id = id,
                        title = o.optString("title", "Hidden Song"),
                        artist = o.optString("artist", "Unknown"),
                        artworkUrl = o.optString("artworkUrl", ""),
                        blockedAt = o.optLong("blockedAt", nowMs),
                        expiresAt = exp
                    )
                }
            }
        } catch (_: Throwable) {}
        try {
            val arr = JSONArray(p.getString("blocked_artists_json", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val key = o.optString("key").trim().lowercase(Locale.ENGLISH)
                if (key.isNotBlank()) {
                    blockedArtistsMem[key] = BlockedArtistEntry(
                        key = key,
                        displayName = o.optString("displayName", key),
                        artworkUrl = o.optString("artworkUrl", ""),
                        blockedAt = o.optLong("blockedAt", nowMs)
                    )
                }
            }
        } catch (_: Throwable) {}
        try {
            val arr = JSONArray(p.getString("frequent_songs_json", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                val title = o.optString("title", "").trim()
                if (id.isNotBlank() && title.isNotBlank()) {
                    val entry = ReplaySongEntry(
                        id = id,
                        title = title,
                        artist = o.optString("artist", "Unknown"),
                        streamUrl = o.optString("streamUrl", ""),
                        artworkUrl = o.optString("artworkUrl", ""),
                        language = o.optString("language", "Hindi"),
                        mood = o.optString("mood", "ROMANTIC"),
                        playCount = o.optInt("playCount", 1).coerceAtLeast(1),
                        lastPlayedAt = o.optLong("lastPlayedAt", nowMs),
                        score = o.optDouble("score", 4.0)
                    )
                    frequentSongsMem[id] = entry
                    if (entry.streamUrl.isNotBlank()) {
                        resolvedTrackCache[id] = NovaTrack(
                            id = entry.id,
                            title = entry.title,
                            artist = entry.artist,
                            streamUrl = entry.streamUrl,
                            artworkUrl = entry.artworkUrl.takeIf { it.isNotBlank() },
                            isLocal = false
                        )
                    }
                }
            }
        } catch (_: Throwable) {}
        try {
            val obj = JSONObject(p.getString("lang_listen_counts", "{}") ?: "{}")
            val ks = obj.keys()
            while (ks.hasNext()) { val k = ks.next(); langCountsMem[k] = obj.optInt(k, 0) }
        } catch (_: Throwable) {}
        excludedReplayIdsMem.clear()
        try {
            val exArr = JSONArray(p.getString("excluded_replay_ids_json", "[]") ?: "[]")
            for (i in 0 until exArr.length()) {
                val id = exArr.optString(i, "").trim()
                if (id.isNotBlank()) excludedReplayIdsMem.add(id)
            }
        } catch (_: Throwable) {}

        // Hydrate Daily / Weekly / Monthly / Lifetime Active Listening Time (seconds)
        dailyListenSecMem.clear()
        try {
            val dlObj = JSONObject(p.getString("daily_listen_sec_json", "{}") ?: "{}")
            val ks = dlObj.keys()
            while (ks.hasNext()) {
                val dk = ks.next()
                val sec = dlObj.optLong(dk, 0L)
                if (dk.length == 10 && sec > 0L) dailyListenSecMem[dk] = sec
            }
        } catch (_: Throwable) {}
        val savedLifeSec = p.getLong("lifetime_listen_sec", 0L)
        val dailySecSum = dailyListenSecMem.values.sum()
        lifetimeListenSec = maxOf(savedLifeSec, dailySecSum)

        // Hydrate Today's Anti-Repeat Per-Song Play Counts (auto-clears cleanly on a new day!)
        val todayKey = currentDateKey()
        todayPlayDateKey = todayKey
        todayTrackIdPlaysMem.clear()
        todayTitleKeyPlaysMem.clear()
        if (p.getString("daily_track_plays_date", "") == todayKey) {
            try {
                val idObj = JSONObject(p.getString("daily_track_id_plays_json", "{}") ?: "{}")
                val iks = idObj.keys()
                while (iks.hasNext()) {
                    val k = iks.next()
                    val v = idObj.optInt(k, 0)
                    if (k.isNotBlank() && v > 0) todayTrackIdPlaysMem[k] = v
                }
            } catch (_: Throwable) {}
            try {
                val tObj = JSONObject(p.getString("daily_title_plays_json", "{}") ?: "{}")
                val tks = tObj.keys()
                while (tks.hasNext()) {
                    val k = tks.next()
                    val v = tObj.optInt(k, 0)
                    if (k.isNotBlank() && v > 0) todayTitleKeyPlaysMem[k] = v
                }
            } catch (_: Throwable) {}
        }
    }

    private fun loadDoubleMap(raw: String?, dst: ConcurrentHashMap<String, Double>) {
        dst.clear()
        try {
            val obj = JSONObject(raw ?: "{}")
            val ks = obj.keys()
            while (ks.hasNext()) { val k = ks.next(); dst[k] = obj.optDouble(k, 0.0) }
        } catch (_: Throwable) {}
    }

    private fun persistTasteAsync(ctx: Context, syncCloud: Boolean = true) {
        val aSnap = HashMap(artistScoresMem); val mSnap = HashMap(moodScoresMem)
        val tSnap = HashMap(trackScoresMem); val bSnap = HashMap(blockedTracksMem)
        val bmSnap = ArrayList(blockedSongMetaMem.values)
        val baSnap = ArrayList(blockedArtistsMem.values)
        val fqSnap = ArrayList(frequentSongsMem.values)
        val exReplaySnap = ArrayList(excludedReplayIdsMem)
        val lcSnap = HashMap(langCountsMem)
        val dlSnap = HashMap(dailyListenSecMem)
        val lifeSnap = lifetimeListenSec
        val dpDateSnap = todayPlayDateKey.ifBlank { currentDateKey() }
        val dpIdSnap = HashMap(todayTrackIdPlaysMem)
        val dpTitleSnap = HashMap(todayTitleKeyPlaysMem)
        val smSnap = synchronized(sessionMoodsMem) { sessionMoodsMem.joinToString(",") }
        val qSnap = cachedQualifiedListens; val plSnap = cachedPrimaryLang
        val slSnap = cachedSecondaryLang; val slListSnap = cachedSecondaryLangs.joinToString(","); val spSnap = cachedSecondaryPct
        val lcFlag = cachedLangChosen; val mmSnap = cachedManualMood

        ioExec.execute {
            try {
                fun toJsonDouble(map: Map<String, Double>, limit: Int): String {
                    val out = JSONObject()
                    map.entries.sortedByDescending { abs(it.value) }.take(limit).forEach { (k, v) -> out.put(k, v) }
                    return out.toString()
                }
                val now = System.currentTimeMillis()
                val bJson = JSONObject()
                bSnap.entries.filter { it.value > now }.take(120).forEach { (k, v) -> bJson.put(k, v) }

                val bmArr = JSONArray()
                bmSnap.filter { it.expiresAt > now }.sortedByDescending { it.blockedAt }.take(120).forEach { e ->
                    bmArr.put(JSONObject().apply {
                        put("id", e.id); put("title", e.title); put("artist", e.artist)
                        put("artworkUrl", e.artworkUrl); put("blockedAt", e.blockedAt); put("expiresAt", e.expiresAt)
                    })
                }
                val baArr = JSONArray()
                baSnap.sortedByDescending { it.blockedAt }.take(80).forEach { e ->
                    baArr.put(JSONObject().apply {
                        put("key", e.key); put("displayName", e.displayName)
                        put("artworkUrl", e.artworkUrl); put("blockedAt", e.blockedAt)
                    })
                }
                val fqArr = JSONArray()
                fqSnap.sortedByDescending { it.score * 1.4 + it.playCount * 3.5 }.take(80).forEach { e ->
                    fqArr.put(JSONObject().apply {
                        put("id", e.id); put("title", e.title); put("artist", e.artist)
                        put("streamUrl", e.streamUrl); put("artworkUrl", e.artworkUrl)
                        put("language", e.language); put("mood", e.mood)
                        put("playCount", e.playCount); put("lastPlayedAt", e.lastPlayedAt); put("score", e.score)
                    })
                }
                val lcJson = JSONObject(); lcSnap.forEach { (k, v) -> lcJson.put(k, v) }
                val dlJson = JSONObject()
                dlSnap.entries.sortedByDescending { it.key }.take(95).forEach { (k, v) -> if (v > 0L) dlJson.put(k, v) }
                val dpIdJson = JSONObject(); dpIdSnap.forEach { (k, v) -> if (v > 0) dpIdJson.put(k, v) }
                val dpTitleJson = JSONObject(); dpTitleSnap.forEach { (k, v) -> if (v > 0) dpTitleJson.put(k, v) }

                prefs(ctx).edit()
                    .putString("daily_listen_sec_json", dlJson.toString())
                    .putLong("lifetime_listen_sec", lifeSnap)
                    .putString("daily_track_plays_date", dpDateSnap)
                    .putString("daily_track_id_plays_json", dpIdJson.toString())
                    .putString("daily_title_plays_json", dpTitleJson.toString())
                    .putString("artist_scores", toJsonDouble(aSnap, 80))
                    .putString("mood_scores", toJsonDouble(mSnap, 20))
                    .putString("track_scores", toJsonDouble(tSnap, 120))
                    .putString("blocked_tracks", bJson.toString())
                    .putString("blocked_songs_meta_json", bmArr.toString())
                    .putString("blocked_artists_json", baArr.toString())
                    .putString("frequent_songs_json", fqArr.toString())
                    .putString("excluded_replay_ids_json", JSONArray(exReplaySnap).toString())
                    .putString("lang_listen_counts", lcJson.toString())
                    .putString("session_moods", smSnap)
                    .putInt("qualified_listens", qSnap)
                    .putString("lang_primary", plSnap)
                    .putString("lang_secondary", slSnap)
                    .putString("lang_secondaries_csv", slListSnap)
                    .putInt("lang_secondary_pct", spSnap)
                    .putBoolean("lang_chosen", lcFlag)
                    .putString("manual_mood_override", mmSnap)
                    .putBoolean("auto_play_owner_playlist", cachedAutoPlayOwnerPlaylist)
                    .apply()
            } catch (_: Throwable) {}
        }
        if (syncCloud) scheduleUserTasteCloudPush(ctx)
    }

    fun addUiListener(listener: () -> Unit) { uiListeners.add(listener) }
    fun removeUiListener(listener: () -> Unit) { uiListeners.remove(listener) }

    // Debounced 180ms so UI NEVER suffers back-to-back rebuild stutters!
    private fun notifyUiChanged() {
        mainHandler.removeCallbacks(uiNotifyRunnable)
        mainHandler.postDelayed(uiNotifyRunnable, 180L)
    }

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private fun ownerPrefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(OWNER_CACHE_PREFS, Context.MODE_PRIVATE)
    private fun searchHistPrefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(SEARCH_HIST_PREFS, Context.MODE_PRIVATE)

    // ================= STRICT ANTI-NO-BUDGET & ACCURATE LANGUAGE DETECTOR =================

    private fun isJunkText(text: String): Boolean {
        val low = text.lowercase(Locale.ENGLISH)
        return JUNK_AND_NO_BUDGET_KEYWORDS.any { low.contains(it) }
    }

    fun isJunkOrPoetryTrack(track: NovaTrack): Boolean = isJunkText("${track.title} ${track.artist}")

    fun detectLanguage(title: String, artist: String): String {
        val low = "$title $artist".lowercase(Locale.ENGLISH)
        if (low.any { it in '\u0C80'..'\u0CFF' }) return "Kannada"
        if (low.any { it in '\u0D00'..'\u0D7F' }) return "Malayalam"
        if (low.any { it in '\u0B80'..'\u0BFF' }) return "Tamil"
        if (low.any { it in '\u0C00'..'\u0C7F' }) return "Telugu"
        if (low.any { it in '\u0A80'..'\u0AFF' }) return "Gujarati"
        if (low.any { it in '\u0A00'..'\u0A7F' }) return "Punjabi"
        if (low.any { it in '\u0980'..'\u09FF' }) return "Bengali"
        if (low.any { it in '\u0900'..'\u097F' }) return "Hindi"

        // Regional languages checked BEFORE Hindi!
        if (KANNADA_MARKERS.any { low.contains(it) }) return "Kannada"
        if (MALAYALAM_MARKERS.any { low.contains(it) }) return "Malayalam"
        if (GUJARATI_MARKERS.any { low.contains(it) }) return "Gujarati"
        if (TAMIL_ARTISTS.any { low.contains(it) }) return "Tamil"
        if (TELUGU_ARTISTS.any { low.contains(it) }) return "Telugu"
        if (BHOJPURI_ARTISTS.any { low.contains(it) }) return "Bhojpuri"
        if (HARYANVI_ARTISTS.any { low.contains(it) }) return "Haryanvi"
        if (MARATHI_ARTISTS.any { low.contains(it) }) return "Marathi"
        if (BENGALI_ARTISTS.any { low.contains(it) }) return "Bengali"

        if (low.contains("punjabi") || PUNJABI_ARTISTS.any { low.contains(it) } ||
            listOf("jatt", "pind", "sohniye", "mutiyare", "yaari", "chan", "kudi", "gabru", "patiala", "velly", "munde").any { low.contains(it) }
        ) return "Punjabi"
        if (low.contains("urdu") || low.contains("coke studio") || low.contains("kaavish") || low.contains("hasan raheem")) return "Urdu"
        if (HINDI_ARTISTS.any { low.contains(it) } ||
            listOf(
                "dil", "ishq", "pyaar", "pyar", "mohabbat", "tera", "teri", "mere", "meri", "tum",
                "tu ", "tujhe", "hum", "khuda", "yaad", "zindagi", "raat", "sapna", "duniya",
                "sajna", "maahi", "heeriye", "kesariya", "apna", "raanjhana", "khamosh", "dard",
                "deewana", "aashiqui", "junoon", "barish", "baarish", "chaand", "humsafar",
                "bollywood", "hindi", "zaroor", "dekha", "hazaro", "thodi der", "zara sa", "satranga", "sajni"
            ).any { low.contains(it) }
        ) return "Hindi"
        if (ENGLISH_ARTISTS.any { low.contains(it) } ||
            listOf("love", "night", "heart", "baby", "dream", "fire", "star", "lights", "dance", "broken", "stay", "forever", "alone", "eyes", "world").any { low.contains(it) }
        ) return "English"
        return "UNKNOWN"
    }

    fun detectMood(title: String, artist: String): String {
        val low = "$title $artist".lowercase(Locale.ENGLISH)
        return when {
            listOf("sad", "dard", "bewafa", "judai", "tanha", "adhura", "broken", "cry", "tears", "khamosh", "lonely", "heartbreak", "b praak", "channa mereya", "agar tum saath", "khairiyat", "bhula diya", "zara sa").any { low.contains(it) } -> "SAD_MELODY"
            listOf("seedhe maut", "raftaar", "krsna", "kr\$na", "divine", "emiway", "shubh", "sidhu", "rap", "drill", "hip hop", "hiphop", "gang", "mafia", "hustle", "hanumankind", "mc stan").any { low.contains(it) } -> "HIPHOP_RAP"
            listOf("party", "club", "dj", "dance", "bass", "honey singh", "badshah", "diljit", "karan aujla", "tauba tauba", "aaj ki raat", "bhangra", "patola", "brown munde", "softly").any { low.contains(it) } -> "PARTY_PUMP"
            listOf("anuv jain", "prateek kuhad", "aditya rikhari", "zaeden", "mitraz", "acoustic", "unplugged", "chill", "lofi", "lo-fi", "midnight", "rain", "baarish", "husn", "jo tum mere ho", "sahiba", "jhol", "tu hai kahan").any { low.contains(it) } -> "CHILL_LOFI"
            listOf("ishq", "pyar", "pyaar", "love", "romantic", "mohabbat", "tere", "tum hi", "heeriye", "kesariya", "sajni", "arijit", "atif", "vishal mishra", "jubin", "dekha", "zaroor", "satranga", "pehle bhi main", "chaleya", "o maahi").any { low.contains(it) } -> "ROMANTIC"
            listOf("weeknd", "dua lipa", "justin", "charlie puth", "alan walker", "taylor", "ed sheeran", "sabrina", "pop", "blinding lights", "starboy").any { low.contains(it) } -> "ENERGY_POP"
            else -> "INDIE_VIBE"
        }
    }

    fun moodLabel(code: String): String = when (code) {
        "SAD_MELODY" -> "Sad & Soul"
        "HIPHOP_RAP" -> "Hip-Hop & Rap"
        "PARTY_PUMP" -> "Party Beats"
        "CHILL_LOFI" -> "Chill & Acoustic"
        "ROMANTIC" -> "Romantic"
        "ENERGY_POP" -> "Pop Hits"
        else -> "Indie Vibe"
    }

    // ================= LANGUAGE ENGINE =================

    fun getLanguageProfile(ctx: Context): LanguageProfile {
        if (!initialized) init(ctx)
        val sec = if (cachedSecondaryLang.isBlank() || cachedSecondaryLang.equals(cachedPrimaryLang, true)) "" else cachedSecondaryLang
        val secPct = if (sec.isBlank()) 0 else cachedSecondaryPct.coerceIn(5, 40)
        return LanguageProfile(cachedPrimaryLang, sec, 100 - secPct, secPct, cachedLangChosen)
    }

    fun markLanguagePromptSeen(ctx: Context) {
        if (!cachedLangChosen) {
            cachedLangChosen = true
            prefs(ctx).edit().putBoolean("lang_chosen", true).apply()
        }
    }

    fun getSecondaryLanguages(ctx: Context): List<String> {
        if (!initialized) init(ctx)
        return cachedSecondaryLangs.filter { !it.equals(cachedPrimaryLang, ignoreCase = true) }
    }

    fun setSecondaryLanguages(ctx: Context, languages: List<String>) {
        if (!initialized) init(ctx)
        val clean = languages
            .map { it.trim() }
            .filter { it.isNotBlank() && it in SUPPORTED_LANGUAGES && !it.equals(cachedPrimaryLang, ignoreCase = true) }
            .distinct()
        cachedSecondaryLangs = clean
        cachedSecondaryLang = clean.firstOrNull().orEmpty()
        cachedSecondaryPct = when {
            clean.isEmpty() -> 0
            cachedSecondaryPct in 10..45 -> cachedSecondaryPct
            clean.size == 1 -> 20
            clean.size == 2 -> 32
            else -> 40
        }
        persistTasteAsync(ctx)
        smartPool.clear()
        notifyUiChanged()
    }

    fun toggleSecondaryLanguage(ctx: Context, language: String) {
        if (!initialized) init(ctx)
        if (language.isBlank() || language.equals(cachedPrimaryLang, ignoreCase = true)) return
        val cur = getSecondaryLanguages(ctx).toMutableList()
        if (cur.any { it.equals(language, ignoreCase = true) }) {
            cur.removeAll { it.equals(language, ignoreCase = true) }
        } else {
            cur.add(language)
        }
        setSecondaryLanguages(ctx, cur)
    }

    /**
     * Auto-Priority Engine across Primary + Multiple Secondary Languages:
     * Combines base primary priority with real-time user listen counts so the Taste Engine
     * automatically decides how much share each language gets (always sums to 100%).
     */
    fun getLanguagePriorityShares(ctx: Context): LinkedHashMap<String, Int> {
        if (!initialized) init(ctx)
        val out = LinkedHashMap<String, Int>()
        val prim = cachedPrimaryLang
        val secs = getSecondaryLanguages(ctx)
        if (secs.isEmpty()) {
            out[prim] = 100
            return out
        }
        val rawWeights = LinkedHashMap<String, Double>()
        val primListens = (langCountsMem[prim] ?: 0).toDouble()
        rawWeights[prim] = 6.0 + primListens * 1.45
        for (s in secs) {
            val sc = (langCountsMem[s] ?: 0).toDouble()
            rawWeights[s] = 2.0 + sc * 1.15
        }
        val totalW = rawWeights.values.sum().coerceAtLeast(1.0)
        var allocated = 0
        val keys = rawWeights.keys.toList()
        for ((idx, lang) in keys.withIndex()) {
            if (idx == keys.lastIndex) {
                out[lang] = (100 - allocated).coerceAtLeast(5)
            } else {
                var pct = ((rawWeights[lang]!! / totalW) * 100.0).toInt()
                if (lang == prim) pct = pct.coerceIn(45, 85) else pct = pct.coerceIn(8, 35)
                out[lang] = pct
                allocated += pct
            }
        }
        return out
    }

    fun setPrimaryLanguage(ctx: Context, language: String) {
        cachedLangChosen = true
        cachedPrimaryLang = language
        cachedSecondaryLangs = cachedSecondaryLangs.filterNot { it.equals(language, ignoreCase = true) }
        if (cachedSecondaryLang.equals(language, ignoreCase = true)) {
            cachedSecondaryLang = cachedSecondaryLangs.firstOrNull().orEmpty()
            if (cachedSecondaryLang.isBlank()) cachedSecondaryPct = 0
        }
        persistTasteAsync(ctx)
        smartPool.clear()
        notifyUiChanged()
    }

    fun setSecondaryLanguageManual(ctx: Context, language: String, pct: Int = 15) {
        if (language.isBlank() || language.equals(cachedPrimaryLang, ignoreCase = true)) {
            clearSecondaryLanguage(ctx)
            return
        }
        val merged = (listOf(language) + cachedSecondaryLangs).distinct().filterNot { it.equals(cachedPrimaryLang, true) }
        cachedSecondaryLangs = merged
        cachedSecondaryLang = merged.firstOrNull().orEmpty()
        cachedSecondaryPct = pct.coerceIn(10, 45)
        persistTasteAsync(ctx)
        smartPool.clear()
        notifyUiChanged()
    }

    fun adjustSecondaryLanguagePct(ctx: Context, delta: Int) {
        if (cachedSecondaryLang.isBlank()) return
        cachedSecondaryPct = (cachedSecondaryPct + delta).coerceIn(5, 45)
        persistTasteAsync(ctx)
        notifyUiChanged()
    }

    fun clearSecondaryLanguage(ctx: Context) {
        cachedSecondaryLang = ""
        cachedSecondaryLangs = emptyList()
        cachedSecondaryPct = 0
        persistTasteAsync(ctx)
        smartPool.clear()
        notifyUiChanged()
    }

    private fun updateAdaptiveLanguageOnPositiveListen(ctx: Context, detectedLang: String) {
        if (detectedLang == "UNKNOWN" || detectedLang !in SUPPORTED_LANGUAGES) return
        val newCount = (langCountsMem[detectedLang] ?: 0) + 1
        langCountsMem[detectedLang] = newCount

        if (detectedLang.equals(cachedPrimaryLang, ignoreCase = true)) {
            if (cachedSecondaryLang.isNotBlank() && cachedSecondaryPct > 10) {
                cachedSecondaryPct = (cachedSecondaryPct - 1).coerceIn(5, 40)
            }
        } else if (cachedSecondaryLang.isBlank()) {
            cachedSecondaryLang = detectedLang
            cachedSecondaryPct = 5
        } else if (detectedLang.equals(cachedSecondaryLang, ignoreCase = true)) {
            val step = when {
                cachedSecondaryPct < 12 -> 3
                cachedSecondaryPct < 24 -> 4
                else -> 5
            }
            cachedSecondaryPct = (cachedSecondaryPct + step).coerceIn(5, 40)
        } else {
            val curSecCount = langCountsMem[cachedSecondaryLang] ?: 1
            if (newCount >= 3 && newCount > curSecCount) {
                cachedSecondaryLang = detectedLang
                cachedSecondaryPct = 10
            }
        }
    }

    fun isTrackAllowedByLanguageAndQuality(ctx: Context, track: NovaTrack): Boolean {
        if (isJunkOrPoetryTrack(track)) return false
        if (isTrackBlocked(track.id)) return false
        if (isArtistBlocked(track.artist)) return false
        if (!NovaMusicEngine.isAutoplayCleanTrack(ctx, track)) return false
        if (!NovaMusicEngine.meetsSuggestPopularityThreshold(ctx, track)) return false
        val lockedMood = cachedManualMood
        if (lockedMood.isNotBlank() && detectMood(track.title, track.artist) != lockedMood) return false
        val lang = detectLanguage(track.title, track.artist)
        if (lang == "UNKNOWN") return false
        val lp = getLanguageProfile(ctx)
        if (lang.equals(lp.primaryLanguage, ignoreCase = true)) return true
        if (getSecondaryLanguages(ctx).any { it.equals(lang, ignoreCase = true) }) return true
        return false
    }

    // ================= 40%+ BOOST & 2-3% SKIP PENALTY =================

    private fun finalizeCurrentTrackSession(ctx: Context) {
        val prev = trackedTrack ?: return
        val ratio = trackedMaxRatio
        if (!trackedPositiveDone && ratio > 0.004f && ratio < 0.16f) {
            // Soft taste nudge only — NEVER auto-blocks songs!
            recordSkipPenalty(ctx, prev, heavy = false, explicitBlock = false)
        }
    }

    private fun recordPositiveListen(ctx: Context, track: NovaTrack, isDeep: Boolean) {
        val artistKey = normalizeArtist(track.artist)
        val mood = detectMood(track.title, track.artist)
        val lang = detectLanguage(track.title, track.artist)

        // Cap pure composer scores gently so a composer never monopolizes the whole feed!
        val isComposerOnly = artistKey in COMPOSER_FIRST_PREFIXES
        val boostA = if (isComposerOnly) (if (isDeep) 0.8 else 1.2) else (if (isDeep) 2.5 else 3.5)
        val maxArtCap = if (isComposerOnly) 14.0 else 120.0
        val boostM = if (isDeep) 1.5 else 2.5
        val boostT = if (isDeep) 3.0 else 4.0

        if (artistKey.isNotBlank()) artistScoresMem[artistKey] = ((artistScoresMem[artistKey] ?: 0.0) + boostA).coerceIn(-30.0, maxArtCap)
        moodScoresMem[mood] = ((moodScoresMem[mood] ?: 0.0) + boostM).coerceIn(-20.0, 120.0)
        trackScoresMem[track.id] = ((trackScoresMem[track.id] ?: 0.0) + boostT).coerceIn(-30.0, 100.0)

        if (!track.isLocal && !isTrackBlocked(track.id) && !isArtistBlocked(track.artist) && !excludedReplayIdsMem.contains(track.id)) {
            val prev = frequentSongsMem[track.id]
            val now = System.currentTimeMillis()
            val nextPlays = if (isDeep) (prev?.playCount ?: 1) else ((prev?.playCount ?: 0) + 1)
            val nextScore = ((prev?.score ?: 0.0) + boostT).coerceIn(1.0, 180.0)
            frequentSongsMem[track.id] = ReplaySongEntry(
                id = track.id,
                title = track.title,
                artist = track.artist,
                streamUrl = track.streamUrl.ifBlank { prev?.streamUrl.orEmpty() },
                artworkUrl = (track.artworkUrl ?: "").ifBlank { prev?.artworkUrl.orEmpty() },
                language = if (lang == "UNKNOWN") (prev?.language ?: cachedPrimaryLang) else lang,
                mood = mood,
                playCount = nextPlays,
                lastPlayedAt = now,
                score = nextScore
            )
            if (frequentSongsMem.size > 95) {
                val dropKeys = frequentSongsMem.values
                    .sortedBy { it.score * 1.4 + it.playCount * 3.5 }
                    .take(frequentSongsMem.size - 80)
                    .map { it.id }
                for (dk in dropKeys) frequentSongsMem.remove(dk)
            }
        }

        if (!isDeep) {
            synchronized(sessionMoodsMem) {
                sessionMoodsMem.add(0, mood)
                while (sessionMoodsMem.size > 3) sessionMoodsMem.removeAt(sessionMoodsMem.lastIndex)
            }
            cachedQualifiedListens += 1
            updateAdaptiveLanguageOnPositiveListen(ctx, lang)
        }
        persistTasteAsync(ctx)
        if (NovaCloudHub.isCurrentUserAdmin()) pushOwnerTasteProfileToCloud(ctx)
        notifyUiChanged()
    }

    fun recordSkipPenalty(ctx: Context, track: NovaTrack, heavy: Boolean, explicitBlock: Boolean = false) {
        val artistKey = normalizeArtist(track.artist)
        val mood = detectMood(track.title, track.artist)

        val penA = if (explicitBlock) -3.5 else if (heavy) -1.2 else -0.6
        val penM = if (explicitBlock) -2.0 else -0.4
        val penT = if (explicitBlock) -8.0 else -1.5

        if (artistKey.isNotBlank()) artistScoresMem[artistKey] = ((artistScoresMem[artistKey] ?: 0.0) + penA).coerceIn(-30.0, 120.0)
        moodScoresMem[mood] = ((moodScoresMem[mood] ?: 0.0) + penM).coerceIn(-20.0, 120.0)
        trackScoresMem[track.id] = ((trackScoresMem[track.id] ?: 0.0) + penT).coerceIn(-30.0, 100.0)
        if (explicitBlock) {
            val now = System.currentTimeMillis()
            val exp = now + 180L * 86_400_000L
            blockedTracksMem[track.id] = exp
            blockedSongMetaMem[track.id] = BlockedSongEntry(
                id = track.id,
                title = track.title,
                artist = track.artist,
                artworkUrl = track.artworkUrl ?: "",
                blockedAt = now,
                expiresAt = exp
            )
            frequentSongsMem.remove(track.id)
            smartPool.removeAll { it.id == track.id }
            ytAutoplayQueue.removeAll { it.id == track.id }
            manualQueue.removeAll { it.id == track.id }
        }
        persistTasteAsync(ctx)
        notifyUiChanged()
    }

    fun recordExplicitLike(ctx: Context, track: NovaTrack, liked: Boolean) {
        NovaMusicEngine.recordLikeSignal(ctx, track, liked)
        NovaMusicEngine.syncSongLikeToCloud(ctx, track.id, liked)
        if (liked) {
            recordPositiveListen(ctx, track, isDeep = false)
            recordPositiveListen(ctx, track, isDeep = true)
        }
    }

    fun recordLessLikeThis(ctx: Context, track: NovaTrack) {
        blockSong(ctx, track)
    }

    fun blockSong(ctx: Context, track: NovaTrack) {
        recordSkipPenalty(ctx, track, heavy = true, explicitBlock = true)
        if (NovaMusicEngine.currentTrack?.id == track.id) playNextSmartOrQueued(ctx)
    }

    fun unblockSong(ctx: Context, trackId: String) {
        blockedTracksMem.remove(trackId)
        blockedSongMetaMem.remove(trackId)
        if ((trackScoresMem[trackId] ?: 0.0) < 0.0) trackScoresMem.remove(trackId)
        persistTasteAsync(ctx)
        notifyUiChanged()
    }

    fun blockArtist(ctx: Context, rawArtist: String, artworkUrl: String = "") {
        val display = rawArtist.trim().take(48)
        val key = display.lowercase(Locale.ENGLISH).trim()
        if (key.isBlank() || key == "unknown" || key == "local audio" || key == "jiosaavn stream") return
        blockedArtistsMem[key] = BlockedArtistEntry(
            key = key,
            displayName = display,
            artworkUrl = artworkUrl,
            blockedAt = System.currentTimeMillis()
        )
        artistScoresMem[key] = -25.0
        smartPool.removeAll { isArtistBlocked(it.artist) }
        ytAutoplayQueue.removeAll { isArtistBlocked(it.artist) }
        manualQueue.removeAll { isArtistBlocked(it.artist) }
        val dropFreq = frequentSongsMem.values.filter { isArtistBlocked(it.artist) }.map { it.id }
        for (id in dropFreq) frequentSongsMem.remove(id)
        persistTasteAsync(ctx)
        notifyUiChanged()
        val cur = NovaMusicEngine.currentTrack
        if (cur != null && isArtistBlocked(cur.artist)) {
            playNextSmartOrQueued(ctx)
        }
    }

    fun unblockArtist(ctx: Context, artistKey: String) {
        val clean = artistKey.trim().lowercase(Locale.ENGLISH)
        blockedArtistsMem.remove(clean)
        if ((artistScoresMem[clean] ?: 0.0) < 0.0) artistScoresMem.remove(clean)
        persistTasteAsync(ctx)
        notifyUiChanged()
    }

    fun isArtistBlocked(rawArtist: String): Boolean {
        if (blockedArtistsMem.isEmpty() || rawArtist.isBlank()) return false
        val low = rawArtist.lowercase(Locale.ENGLISH)
        val credited = extractAllArtistKeys(rawArtist)
        for (c in credited) {
            if (blockedArtistsMem.containsKey(c)) return true
        }
        for (bk in blockedArtistsMem.keys) {
            if (bk.length >= 3 && low.contains(bk)) return true
        }
        return false
    }

    private fun isTrackBlocked(trackId: String): Boolean {
        val exp = blockedTracksMem[trackId] ?: return false
        return exp > System.currentTimeMillis()
    }

    fun getBlockedSongs(): List<BlockedSongEntry> {
        val now = System.currentTimeMillis()
        val out = LinkedHashMap<String, BlockedSongEntry>()
        for (e in blockedSongMetaMem.values.sortedByDescending { it.blockedAt }) {
            if (e.expiresAt > now) out[e.id] = e
        }
        for ((id, exp) in blockedTracksMem) {
            if (exp > now && !out.containsKey(id)) {
                val cached = resolvedTrackCache[id]
                out[id] = BlockedSongEntry(
                    id = id,
                    title = cached?.title ?: "Hidden Track ($id)",
                    artist = cached?.artist ?: "Blocked Song",
                    artworkUrl = cached?.artworkUrl ?: "",
                    blockedAt = exp - 14L * 86_400_000L,
                    expiresAt = exp
                )
            }
        }
        return out.values.toList()
    }

    fun getBlockedArtists(): List<BlockedArtistEntry> {
        return blockedArtistsMem.values.sortedByDescending { it.blockedAt }
    }

    fun getTotalBlockedCount(): Int = getBlockedSongs().size + getBlockedArtists().size

    fun getBlockedCount(): Int = getTotalBlockedCount()

    fun clearBlockedTracks(ctx: Context) {
        blockedTracksMem.clear()
        blockedSongMetaMem.clear()
        blockedArtistsMem.clear()
        persistTasteAsync(ctx)
        notifyUiChanged()
    }

    fun clearAllBlocked(ctx: Context) = clearBlockedTracks(ctx)

    // ================= YT-STYLE REPLAY MIX (ON REPEAT) & CLOUD TASTE SYNC =================

    fun bumpRefreshSalt() {
        refreshSalt = (refreshSalt + 1) % 997
    }

    fun getRefreshSalt(): Int = refreshSalt

    fun removeTrackFromReplayMix(ctx: Context, trackId: String): ReplaySongEntry? {
        val cleanId = trackId.trim()
        if (cleanId.isBlank()) return null
        excludedReplayIdsMem.add(cleanId)
        val removed = frequentSongsMem.remove(cleanId)
        persistTasteAsync(ctx, syncCloud = true)
        notifyUiChanged()
        return removed
    }

    fun restoreTrackToReplayMix(ctx: Context, entry: ReplaySongEntry) {
        excludedReplayIdsMem.remove(entry.id)
        frequentSongsMem[entry.id] = entry
        persistTasteAsync(ctx, syncCloud = true)
        notifyUiChanged()
    }

    fun getReplayMixEntries(ctx: Context, limit: Int = 18): List<ReplaySongEntry> {
        val out = LinkedHashMap<String, ReplaySongEntry>()
        val rankedFreq = frequentSongsMem.values
            .filter { !excludedReplayIdsMem.contains(it.id) && !isTrackBlocked(it.id) && !isArtistBlocked(it.artist) && !isJunkText("${it.title} ${it.artist}") }
            .sortedByDescending { it.score * 1.45 + it.playCount * 4.0 }
        for (e in rankedFreq) {
            out[e.id] = e
            if (out.size >= limit) break
        }
        // Supplement gently with Liked tracks if user has fewer than 6 replay entries yet
        if (out.size < 6) {
            val liked = PrefsManager(ctx).getLikedTracks()
            for (t in liked) {
                if (t.isLocal || out.containsKey(t.id) || excludedReplayIdsMem.contains(t.id) || isTrackBlocked(t.id) || isArtistBlocked(t.artist)) continue
                out[t.id] = ReplaySongEntry(
                    id = t.id,
                    title = t.title,
                    artist = t.artist,
                    streamUrl = t.streamUrl,
                    artworkUrl = t.artworkUrl ?: "",
                    language = detectLanguage(t.title, t.artist).let { if (it == "UNKNOWN") cachedPrimaryLang else it },
                    mood = detectMood(t.title, t.artist),
                    playCount = 1,
                    lastPlayedAt = System.currentTimeMillis(),
                    score = 6.0
                )
                if (out.size >= limit) break
            }
        }
        return out.values.toList()
    }

    fun playReplayMix(ctx: Context, startEntry: ReplaySongEntry? = null, onStatus: ((String) -> Unit)? = null) {
        val entries = getReplayMixEntries(ctx, 20)
        val picked = startEntry ?: entries.firstOrNull()
        if (picked == null) {
            onStatus?.invoke("Listen to a few songs first to build your Replay Mix!")
            return
        }
        val cached = resolvedTrackCache[picked.id]
            ?: picked.takeIf { it.streamUrl.startsWith("http") }?.let {
                NovaTrack(it.id, it.title, it.artist, it.streamUrl, it.artworkUrl.takeIf { u -> u.isNotBlank() }, isLocal = false)
            }
            ?: PrefsManager(ctx).getLikedTracks().firstOrNull { it.id == picked.id }
            ?: PrefsManager(ctx).getRecentTracks().firstOrNull { it.id == picked.id }

        val reqTok = directPlayReqSeq.incrementAndGet()
        if (cached != null) {
            playSearchTrackWithYtRadio(ctx, cached)
            return
        }
        NovaMusicEngine.searchOnlineJioSaavnPaged(ctx, "${picked.title} ${picked.artist}", 1) { res ->
            if (reqTok != directPlayReqSeq.get()) return@searchOnlineJioSaavnPaged
            val match = res.firstOrNull { it.id == picked.id }
                ?: res.firstOrNull { it.title.equals(picked.title, ignoreCase = true) }
                ?: res.firstOrNull()
            if (match != null) {
                resolvedTrackCache[match.id] = match
                playSearchTrackWithYtRadio(ctx, match)
            } else {
                onStatus?.invoke("Could not stream ${picked.title}")
            }
        }
    }

    private fun scheduleUserTasteCloudPush(ctx: Context) {
        val uid = NovaCloudHub.getCurrentUser()?.uid ?: return
        if (uid.isBlank()) return
        val app = ctx.applicationContext
        cloudPushRunnable?.let { mainHandler.removeCallbacks(it) }
        val task = Runnable { pushUserTasteToCloudNow(app, uid) }
        cloudPushRunnable = task
        mainHandler.postDelayed(task, 2500L)
    }

    private fun pushUserTasteToCloudNow(ctx: Context, uid: String) {
        val freqSnap = frequentSongsMem.values
            .sortedByDescending { it.score * 1.4 + it.playCount * 3.5 }
            .take(50)
        val blkSongSnap = getBlockedSongs().take(80)
        val blkArtSnap = getBlockedArtists().take(60)
        val topArtSnap = artistScoresMem.entries
            .filter { it.value > 0.5 }
            .sortedByDescending { it.value }
            .take(30)
            .associate { safeKey(it.key) to it.value }
        val moodSnap = HashMap(moodScoresMem)
        val primLang = cachedPrimaryLang
        val secLangs = cachedSecondaryLangs.joinToString(",")
        val qListens = cachedQualifiedListens
        val dailyStatsSnap = dailyListenSecMem.entries
            .sortedByDescending { it.key }
            .take(35)
            .associate { it.key to it.value }
        val lifeListensSnap = lifetimeListenSec

        ioExec.execute {
            try {
                val freqList = ArrayList<HashMap<String, Any>>()
                for (e in freqSnap) {
                    freqList.add(HashMap<String, Any>().apply {
                        put("id", e.id); put("title", e.title); put("artist", e.artist)
                        put("streamUrl", e.streamUrl); put("artworkUrl", e.artworkUrl)
                        put("language", e.language); put("mood", e.mood)
                        put("playCount", e.playCount); put("lastPlayedAt", e.lastPlayedAt); put("score", e.score)
                    })
                }
                val blkSongList = ArrayList<HashMap<String, Any>>()
                for (e in blkSongSnap) {
                    blkSongList.add(HashMap<String, Any>().apply {
                        put("id", e.id); put("title", e.title); put("artist", e.artist)
                        put("artworkUrl", e.artworkUrl); put("blockedAt", e.blockedAt); put("expiresAt", e.expiresAt)
                    })
                }
                val blkArtList = ArrayList<HashMap<String, Any>>()
                for (e in blkArtSnap) {
                    blkArtList.add(HashMap<String, Any>().apply {
                        put("key", e.key); put("displayName", e.displayName)
                        put("artworkUrl", e.artworkUrl); put("blockedAt", e.blockedAt)
                    })
                }
                val payload = HashMap<String, Any>().apply {
                    put("frequent_songs", freqList)
                    put("excluded_replay_ids", ArrayList(excludedReplayIdsMem).take(120))
                    put("blocked_songs", blkSongList)
                    put("blocked_artists", blkArtList)
                    put("artist_scores", topArtSnap)
                    put("mood_scores", moodSnap)
                    put("primary_lang", primLang)
                    put("secondary_langs", secLangs)
                    put("qualified_listens", qListens)
                    put("daily_listen_sec", dailyStatsSnap)
                    put("lifetime_listen_sec", lifeListensSnap)
                    put("updatedAt", System.currentTimeMillis())
                }
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_user_music_taste")
                val child = ref.javaClass.getMethod("child", String::class.java).invoke(ref, safeKey(uid))
                child.javaClass.getMethod("setValue", Any::class.java).invoke(child, payload)
            } catch (_: Throwable) {}
        }
    }

    fun syncUserTasteFromCloud(ctx: Context, force: Boolean = false) {
        val uid = NovaCloudHub.getCurrentUser()?.uid ?: return
        if (uid.isBlank()) return
        if (!force && userTasteCloudSyncedUid == uid) return
        userTasteCloudSyncedUid = uid
        val app = ctx.applicationContext

        ioExec.execute {
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_user_music_taste")
                val child = ref.javaClass.getMethod("child", String::class.java).invoke(ref, safeKey(uid))
                val listenerCls = Class.forName("com.google.firebase.database.ValueEventListener")
                val proxy = Proxy.newProxyInstance(listenerCls.classLoader, arrayOf(listenerCls), InvocationHandler { _, m, args ->
                    if (m.name == "onDataChange" && args != null && args.isNotEmpty()) {
                        try {
                            val map = args[0].javaClass.getMethod("getValue").invoke(args[0]) as? Map<*, *>
                            if (map != null) {
                                val now = System.currentTimeMillis()
                                var changed = false

                                val rawExReplay = map["excluded_replay_ids"] as? List<*>
                                rawExReplay?.forEach { item ->
                                    val exId = item?.toString()?.trim().orEmpty()
                                    if (exId.isNotBlank() && excludedReplayIdsMem.add(exId)) {
                                        frequentSongsMem.remove(exId)
                                        changed = true
                                    }
                                }
                                val rawFreq = map["frequent_songs"] as? List<*>
                                rawFreq?.forEach { item ->
                                    val fm = item as? Map<*, *> ?: return@forEach
                                    val id = fm["id"]?.toString()?.trim().orEmpty()
                                    val title = fm["title"]?.toString()?.trim().orEmpty()
                                    if (id.isNotBlank() && title.isNotBlank() && !excludedReplayIdsMem.contains(id)) {
                                        val cloudCnt = (fm["playCount"] as? Number)?.toInt() ?: 1
                                        val cloudScore = (fm["score"] as? Number)?.toDouble() ?: 4.0
                                        val cur = frequentSongsMem[id]
                                        if (cur == null || cloudScore > cur.score || cloudCnt > cur.playCount) {
                                            val merged = ReplaySongEntry(
                                                id = id,
                                                title = title,
                                                artist = fm["artist"]?.toString() ?: cur?.artist ?: "Unknown",
                                                streamUrl = fm["streamUrl"]?.toString().orEmpty().ifBlank { cur?.streamUrl.orEmpty() },
                                                artworkUrl = fm["artworkUrl"]?.toString().orEmpty().ifBlank { cur?.artworkUrl.orEmpty() },
                                                language = fm["language"]?.toString() ?: cur?.language ?: "Hindi",
                                                mood = fm["mood"]?.toString() ?: cur?.mood ?: "ROMANTIC",
                                                playCount = maxOf(cur?.playCount ?: 0, cloudCnt),
                                                lastPlayedAt = maxOf(cur?.lastPlayedAt ?: 0L, (fm["lastPlayedAt"] as? Number)?.toLong() ?: now),
                                                score = maxOf(cur?.score ?: 0.0, cloudScore)
                                            )
                                            frequentSongsMem[id] = merged
                                            if (merged.streamUrl.startsWith("http")) {
                                                resolvedTrackCache[id] = NovaTrack(
                                                    id = merged.id,
                                                    title = merged.title,
                                                    artist = merged.artist,
                                                    streamUrl = merged.streamUrl,
                                                    artworkUrl = merged.artworkUrl.takeIf { it.isNotBlank() },
                                                    isLocal = false
                                                )
                                            }
                                            changed = true
                                        }
                                    }
                                }

                                val rawBlkSongs = map["blocked_songs"] as? List<*>
                                rawBlkSongs?.forEach { item ->
                                    val bm = item as? Map<*, *> ?: return@forEach
                                    val id = bm["id"]?.toString()?.trim().orEmpty()
                                    val exp = (bm["expiresAt"] as? Number)?.toLong() ?: (now + 180L * 86_400_000L)
                                    if (id.isNotBlank() && exp > now && !blockedSongMetaMem.containsKey(id)) {
                                        blockedTracksMem[id] = exp
                                        blockedSongMetaMem[id] = BlockedSongEntry(
                                            id = id,
                                            title = bm["title"]?.toString() ?: "Hidden Song",
                                            artist = bm["artist"]?.toString() ?: "Unknown",
                                            artworkUrl = bm["artworkUrl"]?.toString() ?: "",
                                            blockedAt = (bm["blockedAt"] as? Number)?.toLong() ?: now,
                                            expiresAt = exp
                                        )
                                        changed = true
                                    }
                                }

                                val rawBlkArts = map["blocked_artists"] as? List<*>
                                rawBlkArts?.forEach { item ->
                                    val am = item as? Map<*, *> ?: return@forEach
                                    val key = am["key"]?.toString()?.trim()?.lowercase(Locale.ENGLISH).orEmpty()
                                    if (key.isNotBlank() && !blockedArtistsMem.containsKey(key)) {
                                        blockedArtistsMem[key] = BlockedArtistEntry(
                                            key = key,
                                            displayName = am["displayName"]?.toString() ?: key,
                                            artworkUrl = am["artworkUrl"]?.toString() ?: "",
                                            blockedAt = (am["blockedAt"] as? Number)?.toLong() ?: now
                                        )
                                        changed = true
                                    }
                                }

                                val rawMoods = map["mood_scores"] as? Map<*, *>
                                rawMoods?.forEach { (k, v) ->
                                    val mk = k?.toString().orEmpty()
                                    val mv = (v as? Number)?.toDouble() ?: return@forEach
                                    if (mk.isNotBlank() && mv > (moodScoresMem[mk] ?: -999.0)) {
                                        moodScoresMem[mk] = mv
                                        changed = true
                                    }
                                }

                                val cq = (map["qualified_listens"] as? Number)?.toInt() ?: 0
                                if (cq > cachedQualifiedListens) {
                                    cachedQualifiedListens = cq
                                    changed = true
                                }

                                val rawDaily = map["daily_listen_sec"] as? Map<*, *>
                                rawDaily?.forEach { (k, v) ->
                                    val dk = k?.toString()?.trim().orEmpty()
                                    val dv = (v as? Number)?.toLong() ?: return@forEach
                                    if (dk.length == 10 && dv > (dailyListenSecMem[dk] ?: 0L)) {
                                        dailyListenSecMem[dk] = dv
                                        changed = true
                                    }
                                }
                                val cloudLife = (map["lifetime_listen_sec"] as? Number)?.toLong() ?: 0L
                                if (cloudLife > lifetimeListenSec) {
                                    lifetimeListenSec = cloudLife
                                    changed = true
                                }

                                if (changed) {
                                    persistTasteAsync(app, syncCloud = false)
                                    notifyUiChanged()
                                }
                            }
                        } catch (_: Throwable) {}
                    }
                    null
                })
                child.javaClass.getMethod("addListenerForSingleValueEvent", listenerCls).invoke(child, proxy)
            } catch (_: Throwable) {}
        }
    }

    // ================= SESSION ANTI-REPEAT HELPERS =================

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
            .replace(variantNoiseRegex, " ")
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .trim()
        val stop = setOf("the", "a", "an", "of", "in", "to", "for", "and", "or", "is", "se", "ke", "ki", "ka", "ko", "mein", "hai", "ho", "na")
        return cleaned.split(Regex("\\s+")).filter { it.length >= 2 && it !in stop }
    }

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

    private fun currentDateKey(daysOffset: Int = 0): String {
        val cal = Calendar.getInstance()
        if (daysOffset != 0) cal.add(Calendar.DAY_OF_YEAR, daysOffset)
        return SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(cal.time)
    }

    private fun ensureTodayPlayBucketFresh() {
        val today = currentDateKey()
        if (todayPlayDateKey != today) {
            todayPlayDateKey = today
            todayTrackIdPlaysMem.clear()
            todayTitleKeyPlaysMem.clear()
        }
    }

    fun getTodayPlayCountForTrack(track: NovaTrack): Int {
        ensureTodayPlayBucketFresh()
        val idCnt = todayTrackIdPlaysMem[track.id] ?: 0
        val tk = normalizeTitleKey(track.title)
        val titleCnt = if (tk.length >= 3) (todayTitleKeyPlaysMem[tk] ?: 0) else 0
        return maxOf(idCnt, titleCnt)
    }

    fun isInRecentRepeatGap(track: NovaTrack, gap: Int = 10): Boolean {
        synchronized(sessionPlayedLock) {
            val recentIds = recentRepeatGapIds.takeLast(gap)
            if (track.id in recentIds) return true
            val recentTitles = recentRepeatGapTitles.takeLast(gap)
            for (raw in recentTitles) {
                if (isSameSongVariant(raw, track.title)) return true
            }
            return false
        }
    }

    /**
     * Hard Daily Anti-Repeat Gate:
     * - NEVER repeats any song within the last 10 tracks (kills song-after-song repeating!)
     * - NEVER lets autoplay play the same song more than MAX_DAILY_AUTOPLAY_PLAYS (2) times in a calendar day!
     */
    fun canAutoplayTrackToday(track: NovaTrack, maxPlaysPerDay: Int = MAX_DAILY_AUTOPLAY_PLAYS): Boolean {
        if (getTodayPlayCountForTrack(track) >= maxPlaysPerDay) return false
        if (isInRecentRepeatGap(track, gap = 10)) return false
        return true
    }

    private fun accumulateActiveListeningTime(ctx: Context, forceFlush: Boolean) {
        val nowUp = android.os.SystemClock.uptimeMillis()
        if (lastListenTickUptimeMs <= 0L) {
            lastListenTickUptimeMs = nowUp
            return
        }
        val deltaMs = (nowUp - lastListenTickUptimeMs).coerceIn(0L, 2500L)
        lastListenTickUptimeMs = nowUp
        listenTickRemainderMs += deltaMs
        val wholeSec = listenTickRemainderMs / 1000L
        if (wholeSec > 0L) {
            listenTickRemainderMs %= 1000L
            val today = currentDateKey()
            dailyListenSecMem[today] = (dailyListenSecMem[today] ?: 0L) + wholeSec
            lifetimeListenSec += wholeSec
            unsavedListenSec += wholeSec.toInt()
            if (dailyListenSecMem.size > 95) {
                val oldest = dailyListenSecMem.keys.sorted().take(dailyListenSecMem.size - 90)
                for (ok in oldest) dailyListenSecMem.remove(ok)
            }
        }
        if ((forceFlush && unsavedListenSec > 0) || unsavedListenSec >= 15) {
            val shouldSyncCloud = forceFlush || unsavedListenSec >= 45
            unsavedListenSec = 0
            persistTasteAsync(ctx, syncCloud = shouldSyncCloud)
            notifyUiChanged()
        }
    }

    fun formatListeningTimeCompact(totalSeconds: Long): String {
        val sec = totalSeconds.coerceAtLeast(0L)
        if (sec < 60L) return "${sec}s"
        val totalMin = sec / 60L
        if (totalMin < 60L) return "${totalMin}m"
        val hrs = totalMin / 60L
        val remMin = totalMin % 60L
        return when {
            hrs >= 100L -> "${hrs}h"
            remMin == 0L -> "${hrs}h"
            else -> "${hrs}h ${remMin}m"
        }
    }

    fun getListeningStats(ctx: Context): ListeningStatsSummary {
        if (!initialized) init(ctx)
        val today = currentDateKey(0)
        val daily = dailyListenSecMem[today] ?: 0L
        var weekly = 0L
        for (d in 0 until 7) {
            weekly += dailyListenSecMem[currentDateKey(-d)] ?: 0L
        }
        var monthly = 0L
        for (d in 0 until 30) {
            monthly += dailyListenSecMem[currentDateKey(-d)] ?: 0L
        }
        val life = maxOf(lifetimeListenSec, monthly, daily)
        return ListeningStatsSummary(
            dailySeconds = daily,
            weeklySeconds = weekly,
            monthlySeconds = monthly,
            lifetimeSeconds = life
        )
    }

    private fun markSessionTrackPlayed(
        track: NovaTrack,
        recordDailyPlay: Boolean = false,
        ctxForPersist: Context? = null
    ) {
        val tk = normalizeTitleKey(track.title)
        synchronized(sessionPlayedLock) {
            sessionPlayedIds.add(track.id)
            while (sessionPlayedIds.size > 150) {
                val first = sessionPlayedIds.firstOrNull() ?: break
                sessionPlayedIds.remove(first)
            }
            if (tk.length >= 3) {
                sessionPlayedTitleKeys.add(tk)
                while (sessionPlayedTitleKeys.size > 150) {
                    val first = sessionPlayedTitleKeys.firstOrNull() ?: break
                    sessionPlayedTitleKeys.remove(first)
                }
            }
            sessionPlayedRawTitles.add(track.title)
            while (sessionPlayedRawTitles.size > 120) sessionPlayedRawTitles.removeAt(0)

            // Maintain ordered recency deque for strict 10-track repeat spacing!
            if (recentRepeatGapIds.lastOrNull() != track.id) {
                recentRepeatGapIds.addLast(track.id)
                while (recentRepeatGapIds.size > 24) recentRepeatGapIds.removeFirst()
                recentRepeatGapTitles.addLast(track.title)
                while (recentRepeatGapTitles.size > 24) recentRepeatGapTitles.removeFirst()
            }

            val artKey = normalizeArtist(track.artist)
            if (artKey.isNotBlank()) {
                recentPlayedArtists.addLast(artKey)
                while (recentPlayedArtists.size > 6) recentPlayedArtists.removeFirst()
            }
        }
        if (recordDailyPlay) {
            ensureTodayPlayBucketFresh()
            todayTrackIdPlaysMem[track.id] = (todayTrackIdPlaysMem[track.id] ?: 0) + 1
            if (tk.length >= 3) {
                todayTitleKeyPlaysMem[tk] = (todayTitleKeyPlaysMem[tk] ?: 0) + 1
            }
            ctxForPersist?.let { persistTasteAsync(it, syncCloud = false) }
        }
    }

    fun isPlayedInSession(track: NovaTrack): Boolean {
        if (getTodayPlayCountForTrack(track) >= MAX_DAILY_AUTOPLAY_PLAYS) return true
        synchronized(sessionPlayedLock) {
            if (sessionPlayedIds.contains(track.id)) return true
            val tk = normalizeTitleKey(track.title)
            if (tk.length >= 3 && sessionPlayedTitleKeys.contains(tk)) return true
            for (raw in sessionPlayedRawTitles) {
                if (isSameSongVariant(raw, track.title)) return true
            }
            return false
        }
    }

    fun getQualifiedListenCount(): Int = cachedQualifiedListens
    fun isColdStartUser(ctx: Context): Boolean = !NovaCloudHub.isCurrentUserAdmin() && cachedQualifiedListens < 4
    fun getManualMoodOverride(): String = cachedManualMood

    fun setManualMoodOverride(ctx: Context, moodCodeOrEmpty: String) {
        cachedManualMood = moodCodeOrEmpty
        persistTasteAsync(ctx)
        smartPool.clear()
        notifyUiChanged()
    }

    fun getActiveMoodCode(ctx: Context): String {
        if (cachedManualMood.isNotBlank()) return cachedManualMood
        synchronized(sessionMoodsMem) {
            if (sessionMoodsMem.isNotEmpty()) return sessionMoodsMem.first()
        }
        if (isColdStartUser(ctx) && ownerTopMoods.isNotEmpty()) return ownerTopMoods.first()
        return getTopMoods(1).firstOrNull() ?: "ROMANTIC"
    }

    fun getTopArtists(ctx: Context, limit: Int = 5): List<String> {
        if (isColdStartUser(ctx) && ownerTopArtists.isNotEmpty()) return ownerTopArtists.take(limit)
        return artistScoresMem.entries.filter { it.value > 0.5 }.sortedByDescending { it.value }.take(limit).map { it.key }
    }

    fun getTopArtistScores(limit: Int = 8): List<Pair<String, Double>> {
        return artistScoresMem.entries.filter { it.value > 0.5 }.sortedByDescending { it.value }.take(limit).map { it.key to it.value }
    }

    fun removeArtistFromTaste(ctx: Context, artistKey: String) {
        artistScoresMem.remove(artistKey)
        persistTasteAsync(ctx)
        smartPool.clear()
        notifyUiChanged()
    }

    fun boostCustomArtist(ctx: Context, rawArtist: String) {
        val key = normalizeArtist(rawArtist)
        if (key.isBlank()) return
        artistScoresMem[key] = ((artistScoresMem[key] ?: 0.0) + 12.0).coerceIn(10.0, 120.0)
        cachedQualifiedListens = maxOf(cachedQualifiedListens, 4)
        persistTasteAsync(ctx)
        smartPool.clear()
        notifyUiChanged()
    }

    fun getTopMoods(limit: Int = 3): List<String> {
        return moodScoresMem.entries.filter { it.value > 0.0 }.sortedByDescending { it.value }.take(limit).map { it.key }
    }

    fun getTasteBadgeText(ctx: Context): String {
        val shares = getLanguagePriorityShares(ctx)
        val langStr = if (shares.size > 1) {
            shares.entries.take(3).joinToString(" • ") { "${it.key} ${it.value}%" }
        } else {
            "${cachedPrimaryLang} 100%"
        }
        val moodStr = moodLabel(getActiveMoodCode(ctx))
        return if (isColdStartUser(ctx)) "Owner Vibe • $langStr" else "$moodStr • $langStr"
    }

    fun scoreTrackForUser(ctx: Context, track: NovaTrack): Double {
        if (!isTrackAllowedByLanguageAndQuality(ctx, track)) return -999.0
        val artistKey = normalizeArtist(track.artist)
        val mood = detectMood(track.title, track.artist)
        val lang = detectLanguage(track.title, track.artist)
        val lp = getLanguageProfile(ctx)
        val titleLow = track.title.lowercase(Locale.ENGLISH)

        var score = 12.0
        val lowArt = track.artist.lowercase(Locale.ENGLISH)
        val isVerifiedMainstream = HINDI_ARTISTS.any { lowArt.contains(it) } ||
            PUNJABI_ARTISTS.any { lowArt.contains(it) } ||
            ENGLISH_ARTISTS.any { lowArt.contains(it) }
        if (isVerifiedMainstream) score += 20.0 else score -= 10.0
        // Huge boost for tracks currently on Official Live Trending Charts!
        if (liveTrendingTitles.any { it.length >= 4 && (titleLow == it || titleLow.startsWith(it)) }) {
            score += 24.0
        }
        score += (artistScoresMem[artistKey] ?: 0.0) * 1.4
        score += (moodScoresMem[mood] ?: 0.0) * 0.9
        score += (trackScoresMem[track.id] ?: 0.0) * 1.1
        if (mood == getActiveMoodCode(ctx)) score += 7.0
        if (lang.equals(lp.primaryLanguage, ignoreCase = true)) score += (lp.primaryPct / 10.0)
        else if (lp.secondaryLanguage.isNotBlank() && lang.equals(lp.secondaryLanguage, ignoreCase = true)) score += (lp.secondaryPct / 12.0)
        val rMeta = NovaMusicEngine.getTrackRichMeta(track.id)
        val plays = rMeta?.playCount ?: 0L
        if (plays >= 10_000_000L) score += 10.0
        else if (plays >= 1_000_000L) score += 6.0
        else if (plays >= 100_000L) score += 2.5
        if (!NovaMusicEngine.meetsSuggestPopularityThreshold(ctx, track)) score -= 32.0
        return score
    }

    fun resetTasteProfile(ctx: Context) {
        artistScoresMem.clear()
        moodScoresMem.clear()
        trackScoresMem.clear()
        blockedTracksMem.clear()
        blockedSongMetaMem.clear()
        blockedArtistsMem.clear()
        frequentSongsMem.clear()
        excludedReplayIdsMem.clear()
        sessionDismissedIds.clear()
        langCountsMem.clear()
        synchronized(sessionMoodsMem) { sessionMoodsMem.clear() }
        synchronized(sessionPlayedLock) {
            sessionPlayedIds.clear(); sessionPlayedTitleKeys.clear()
            sessionPlayedRawTitles.clear(); recentPlayedArtists.clear()
        }
        cachedQualifiedListens = 0
        cachedSecondaryLang = ""
        cachedSecondaryLangs = emptyList()
        cachedSecondaryPct = 0
        cachedManualMood = ""
        smartPool.clear()
        ytAutoplayQueue.clear()
        persistTasteAsync(ctx)
        notifyUiChanged()
    }

    fun resetForAccountSwitch(ctx: Context) {
        val app = ctx.applicationContext
        artistScoresMem.clear()
        moodScoresMem.clear()
        trackScoresMem.clear()
        blockedTracksMem.clear()
        blockedSongMetaMem.clear()
        blockedArtistsMem.clear()
        frequentSongsMem.clear()
        excludedReplayIdsMem.clear()
        sessionDismissedIds.clear()
        langCountsMem.clear()
        synchronized(sessionMoodsMem) { sessionMoodsMem.clear() }
        synchronized(sessionPlayedLock) {
            sessionPlayedIds.clear(); sessionPlayedTitleKeys.clear()
            sessionPlayedRawTitles.clear(); recentPlayedArtists.clear()
            recentRepeatGapIds.clear(); recentRepeatGapTitles.clear()
        }
        dailyListenSecMem.clear()
        lifetimeListenSec = 0L
        lastListenTickUptimeMs = 0L
        listenTickRemainderMs = 0L
        unsavedListenSec = 0
        todayTrackIdPlaysMem.clear()
        todayTitleKeyPlaysMem.clear()
        manualQueue.clear()
        activeContextQueue.clear()
        activeContextType = ""
        smartPool.clear()
        ytAutoplayQueue.clear()
        userTasteCloudSyncedUid = ""
        userPlaylistsCloudSyncedUid = ""
        trackedTrack = null
        trackedMaxRatio = 0f
        trackedMaxPosMs = 0L
        trackedPositiveDone = false
        trackedDeepDone = false
        trackedOwnerDone = false
        cachedPrimaryLang = "Hindi"
        cachedSecondaryLang = ""
        cachedSecondaryLangs = emptyList()
        cachedSecondaryPct = 0
        cachedLangChosen = false
        cachedManualMood = ""
        cachedQualifiedListens = 0
        try { prefs(app).edit().clear().commit() } catch (_: Throwable) {}
        try { searchHistPrefs(app).edit().clear().commit() } catch (_: Throwable) {}
        try { app.getSharedPreferences(USER_PLAYLISTS_PREFS, Context.MODE_PRIVATE).edit().clear().commit() } catch (_: Throwable) {}
        try { app.getSharedPreferences("novapulse_music_feed_cache_v1", Context.MODE_PRIVATE).edit().clear().commit() } catch (_: Throwable) {}
        notifyUiChanged()
    }

    fun reloadFromPrefs(ctx: Context) {
        val app = ctx.applicationContext
        appCtx = app
        hydrateMemoryFromPrefs(app)
        hydrateSavedArtMap(app)
        sessionDismissedIds.clear()
        smartPool.clear()
        ytAutoplayQueue.clear()
        manualQueue.clear()
        activeContextQueue.clear()
        activeContextType = ""
        syncUserTasteFromCloud(app, force = true)
        syncUserPlaylistsFromCloud(app, force = true)
        notifyUiChanged()
    }

    // ================= 1-CALL ZERO-LAG VERIFIED STUDIO FEED ENGINE (NO 24-CALL STORM!) =================

    private fun pickVerifiedStudioQuery(ctx: Context, lang: String, batchIndex: Int): String {
        val salted = batchIndex + refreshSalt
        val mood = getActiveMoodCode(ctx)
        val topArtists = getTopArtists(ctx, 6).filter { a ->
            a !in COMPOSER_FIRST_PREFIXES && !isArtistBlocked(a) && run {
                val dl = detectLanguage("", a)
                dl == lang || dl == "UNKNOWN"
            }
        }
        // Blend user's learned non-composer vocalists cleanly on rotating batches
        if (topArtists.isNotEmpty() && salted % 3 == 1) {
            return topArtists[salted % topArtists.size]
        }
        // Use Live Trending Chart Artists (excluding blocked artists & composers) when available
        val chartArts = liveTrendingArtistsByLang[lang]?.filter { a ->
            val low = a.lowercase(Locale.ENGLISH)
            low !in COMPOSER_FIRST_PREFIXES && !isArtistBlocked(a)
        }
        if (!chartArts.isNullOrEmpty() && salted % 3 == 2) {
            val a1 = chartArts[salted % chartArts.size]
            val a2 = chartArts[(salted + 2) % chartArts.size]
            return if (a1 != a2) "$a1 $a2" else a1
        }
        return when (lang) {
            "Hindi" -> {
                val pool = STUDIO_QUERIES_HINDI_BY_MOOD[mood] ?: STUDIO_QUERIES_HINDI_BY_MOOD["ROMANTIC"]!!
                pool[salted % pool.size]
            }
            "Punjabi" -> listOf("Karan Aujla Diljit Dosanjh", "AP Dhillon Shubh", "Talwiinder Sidhu Moose Wala", "Guru Randhawa Harrdy Sandhu")[salted % 4]
            "English" -> listOf("The Weeknd Billie Eilish", "Bruno Mars Ed Sheeran", "Dua Lipa Alan Walker", "Taylor Swift Coldplay")[salted % 4]
            "Urdu" -> listOf("Atif Aslam Ali Sethi", "Coke Studio Rahat Fateh Ali Khan", "Hasan Raheem Kaifi Khalil")[salted % 3]
            "Bhojpuri" -> listOf("Pawan Singh", "Khesari Lal Yadav", "Shilpi Raj Neelkamal")[salted % 3]
            "Haryanvi" -> listOf("Masoom Sharma", "Dhanda Nyoliwala", "Khasa Aala Chahar")[salted % 3]
            "Tamil" -> listOf("Anirudh Ravichander", "Sid Sriram Yuvan", "A.R. Rahman Tamil")[salted % 3]
            "Telugu" -> listOf("Devi Sri Prasad", "Thaman S", "Sid Sriram Telugu")[salted % 3]
            "Marathi" -> "Ajay-Atul Marathi"
            "Bengali" -> "Anupam Roy Arijit Bengali"
            else -> "Shreya Ghoshal Vishal Mishra"
        }
    }

    /**
     * Multi-Artist Diversity Balanced Smart Batch:
     * - Enforces strict per-artist AND per-composer diversity cap (max 1 in primary pass, max 2 total per batch!)
     * - Pulls 2 distinct singer seeds on batch 0 so Home never gets hijacked by a single composer (e.g. Pritam)!
     * - Filters blocked songs, blocked singers & already-played session variants!
     */
    fun fetchSmartTasteBatch(
        ctx: Context,
        excludeIds: Set<String>,
        batchIndex: Int,
        onResult: (List<NovaTrack>) -> Unit
    ) {
        val lp = getLanguageProfile(ctx)
        val shares = getLanguagePriorityShares(ctx)
        val bucket = ((batchIndex + refreshSalt) * 37 + 13) % 100
        var accPct = 0
        var targetLang = lp.primaryLanguage
        for ((langKey, sharePct) in shares) {
            accPct += sharePct
            if (bucket < accPct) {
                targetLang = langKey
                break
            }
        }
        val allowedSec = getSecondaryLanguages(ctx)
        val query = pickVerifiedStudioQuery(ctx, targetLang, batchIndex)
        val page = (((batchIndex + refreshSalt) / 3) % 3) + 1

        fun isVerifiedMainstreamOrPreferred(t: NovaTrack): Boolean {
            val lowArt = t.artist.lowercase(Locale.ENGLISH)
            val titleLow = t.title.lowercase(Locale.ENGLISH)
            if (HINDI_ARTISTS.any { lowArt.contains(it) } ||
                PUNJABI_ARTISTS.any { lowArt.contains(it) } ||
                ENGLISH_ARTISTS.any { lowArt.contains(it) }) return true
            if (liveTrendingTitles.any { it.length >= 4 && (titleLow == it || titleLow.startsWith(it)) }) return true
            val ak = normalizeArtist(t.artist)
            if ((artistScoresMem[ak] ?: 0.0) >= 2.5) return true
            return false
        }

        fun allowedForQuery(t: NovaTrack): Boolean {
            if (isJunkOrPoetryTrack(t) || isTrackBlocked(t.id) || isArtistBlocked(t.artist)) return false
            if (t.title.length > 62) return false
            val dl = detectLanguage(t.title, t.artist)
            // Reject UNKNOWN language unless it is a verified mainstream artist or live trending hit!
            if (dl == "UNKNOWN") return isVerifiedMainstreamOrPreferred(t)
            if (dl.equals(targetLang, ignoreCase = true)) return true
            if (dl.equals(lp.primaryLanguage, ignoreCase = true)) return true
            if (allowedSec.any { it.equals(dl, ignoreCase = true) }) return true
            return false
        }

        fun diversifyAndDeliver(allRaw: List<NovaTrack>) {
            // Pass through NovaMusicEngine strict official-label & popularity filter FIRST to crush no-budget/obscure filler!
            val qualityPassed = try {
                NovaMusicEngine.rankAndFilterTracksForQuality(
                    context = ctx,
                    tracks = allRaw,
                    rawQuery = query,
                    forceStrictOfficial = true
                )
            } catch (_: Throwable) { allRaw }

            val filtered = qualityPassed
                .filter { it.id !in excludeIds }
                .filter { allowedForQuery(it) }
                .distinctBy { it.id }

            val minPlaysLock = NovaMusicEngine.getMinSuggestPlays(ctx)
            val thresholdMatched = filtered.filter { NovaMusicEngine.meetsSuggestPopularityThreshold(ctx, it) }
            val basePool = if (minPlaysLock > 0L) thresholdMatched else if (thresholdMatched.size >= 4) thresholdMatched else filtered
            val mainstreamOnly = basePool.filter { isVerifiedMainstreamOrPreferred(it) }
            val candidatePool = if (mainstreamOnly.size >= 8) mainstreamOnly else basePool

            val ranked = candidatePool
                .sortedByDescending { t ->
                    val base = scoreTrackForUser(ctx, t)
                    val mainstreamBonus = if (isVerifiedMainstreamOrPreferred(t)) 26.0 else -22.0
                    val freshBonus = if (isPlayedInSession(t)) -18.0 else 0.0
                    base + mainstreamBonus + freshBonus + (Math.random() * 4.0)
                }

            val primary = ArrayList<NovaTrack>()
            val secondary = ArrayList<NovaTrack>()
            val seenArtUrl = HashSet<String>()
            val seenTitleKeys = HashSet<String>()
            val artistPass1Count = HashMap<String, Int>()
            val artistTotalCount = HashMap<String, Int>()

            for (t in ranked) {
                val tk = normalizeTitleKey(t.title)
                if (tk.length >= 3 && !seenTitleKeys.add(tk)) continue

                val allCredited = extractAllArtistKeys(t.artist)
                val maxUsed = allCredited.maxOfOrNull { artistTotalCount[it] ?: 0 } ?: 0
                if (maxUsed >= 2) continue // STRICT CAP: max 2 tracks per singer OR composer in any batch!

                val ak = t.artworkUrl?.trim().orEmpty()
                val anyInPass1 = allCredited.any { (artistPass1Count[it] ?: 0) >= 1 }
                if (!anyInPass1 && (ak.isEmpty() || seenArtUrl.add(ak))) {
                    primary.add(t)
                    for (c in allCredited) {
                        artistPass1Count[c] = (artistPass1Count[c] ?: 0) + 1
                        artistTotalCount[c] = (artistTotalCount[c] ?: 0) + 1
                    }
                } else {
                    secondary.add(t)
                    for (c in allCredited) {
                        artistTotalCount[c] = (artistTotalCount[c] ?: 0) + 1
                    }
                }
            }
            val finalOut = (primary + secondary).take(22)
            finalOut.forEach { resolvedTrackCache[it.id] = it }
            seedSmartPoolFromFeed(finalOut)
            onResult(finalOut)
        }

        NovaMusicEngine.searchOnlineJioSaavnPaged(ctx, query, page) { raw ->
            if (batchIndex == 0) {
                // Always blend a 2nd independent singer/mood query on batch 0 for guaranteed multi-artist diversity!
                val q2 = pickVerifiedStudioQuery(ctx, targetLang, batchIndex + 3)
                val p2 = ((refreshSalt + 1) % 2) + 1
                NovaMusicEngine.searchOnlineJioSaavnPaged(ctx, q2, p2) { raw2 ->
                    diversifyAndDeliver(raw + raw2)
                }
            } else {
                diversifyAndDeliver(raw)
            }
        }
    }

    fun seedSmartPoolFromFeed(tracks: List<NovaTrack>) {
        if (tracks.isEmpty()) return
        val curIds = smartPool.map { it.id }.toHashSet()
        for (t in tracks) {
            if (curIds.add(t.id)) smartPool.add(t)
        }
        while (smartPool.size > 28) smartPool.removeAt(smartPool.lastIndex)
    }

    private fun ensureSmartPoolWarm(ctx: Context) {
        if (isRefillingSmartPool || smartPool.size >= 6) return
        isRefillingSmartPool = true
        val existing = (smartPool.map { it.id } + manualQueue.map { it.id } + listOfNotNull(NovaMusicEngine.currentTrack?.id)).toSet()
        val seedIdx = ((System.currentTimeMillis() / 15_000L).toInt() and 0x0F) + 1
        fetchSmartTasteBatch(ctx, existing, seedIdx) {
            isRefillingSmartPool = false
        }
    }

    // ================= SONG-ONLY SEARCH HISTORY (ZERO CLOCK/TEXT ENTRIES + DIRECT EXACT-SONG PLAY!) =================

    fun getSearchHistory(ctx: Context): List<SearchHistoryEntry> {
        val raw = searchHistPrefs(ctx).getString("items_json", "[]") ?: "[]"
        val out = mutableListOf<SearchHistoryEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (!o.optBoolean("isSong", false)) continue // STRICT: ONLY SONGS! Never show clock/text queries!
                val q = o.optString("q").trim()
                if (q.isBlank()) continue
                val sub = o.optString("sub", "")
                val artName = o.optString("artist", "").ifBlank {
                    sub.removePrefix("Song • ").removePrefix("Song •").trim()
                }
                out.add(
                    SearchHistoryEntry(
                        query = q,
                        subtitle = artName.ifBlank { "Song" },
                        artist = artName,
                        artworkUrl = o.optString("art", ""),
                        isSong = true,
                        trackId = o.optString("tid", ""),
                        timestamp = o.optLong("ts", 0L)
                    )
                )
            }
        } catch (_: Throwable) {}
        return out
    }

    private fun saveSearchHistory(ctx: Context, list: List<SearchHistoryEntry>) {
        val arr = JSONArray()
        for (e in list.filter { it.isSong }.take(12)) {
            arr.put(JSONObject().apply {
                put("q", e.query)
                put("sub", e.artist.ifBlank { e.subtitle })
                put("artist", e.artist)
                put("art", e.artworkUrl)
                put("isSong", true)
                put("tid", e.trackId)
                put("ts", e.timestamp)
            })
        }
        searchHistPrefs(ctx).edit().putString("items_json", arr.toString()).apply()
    }

    fun addSearchSongHistory(ctx: Context, track: NovaTrack) {
        resolvedTrackCache[track.id] = track
        val list = getSearchHistory(ctx).toMutableList()
        list.removeAll { it.trackId == track.id || it.query.equals(track.title, ignoreCase = true) }
        list.add(
            0,
            SearchHistoryEntry(
                query = track.title,
                subtitle = track.artist,
                artist = track.artist,
                artworkUrl = track.artworkUrl ?: "",
                isSong = true,
                trackId = track.id,
                timestamp = System.currentTimeMillis()
            )
        )
        saveSearchHistory(ctx, list)
    }

    /**
     * DIRECT EXACT-SONG PLAYBACK from Search History — NEVER opens search results!
     */
    fun playSearchHistoryEntry(
        ctx: Context,
        entry: SearchHistoryEntry,
        onStatus: ((String) -> Unit)? = null
    ) {
        // 1. Instant hit from RAM cache or persisted Recent/Liked tracks
        val cached = resolvedTrackCache[entry.trackId]
            ?: PrefsManager(ctx).getRecentTracks().firstOrNull { it.id == entry.trackId || it.title.equals(entry.query, true) }
            ?: PrefsManager(ctx).getLikedTracks().firstOrNull { it.id == entry.trackId || it.title.equals(entry.query, true) }

        val reqTok = directPlayReqSeq.incrementAndGet()
        if (cached != null) {
            playSearchTrackWithYtRadio(ctx, cached)
            return
        }

        // 2. Silent background exact-song lookup (ZERO noisy Loading/Playing Toast!)
        val lookupQ = "${entry.query} ${entry.artist}".trim()
        NovaMusicEngine.searchOnlineJioSaavnPaged(ctx, lookupQ, 1) { res ->
            if (reqTok != directPlayReqSeq.get()) return@searchOnlineJioSaavnPaged
            val match = res.firstOrNull { it.id == entry.trackId }
                ?: res.firstOrNull { it.title.equals(entry.query, ignoreCase = true) }
                ?: res.firstOrNull { !isJunkOrPoetryTrack(it) }
                ?: res.firstOrNull()
            if (match != null) {
                resolvedTrackCache[entry.trackId] = match
                resolvedTrackCache[match.id] = match
                playSearchTrackWithYtRadio(ctx, match)
            } else {
                onStatus?.invoke("Could not play ${entry.query}")
            }
        }
    }

    fun removeSearchHistoryAt(ctx: Context, index: Int) {
        val list = getSearchHistory(ctx).toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            saveSearchHistory(ctx, list)
        }
    }

    fun clearSearchHistory(ctx: Context) {
        searchHistPrefs(ctx).edit().putString("items_json", "[]").apply()
    }

    // ================= REAL LIVE LYRICS FETCHER (LRCLIB.NET) =================

    fun fetchLyricsForTrack(title: String, artist: String, durationSec: Int, onResult: (String?) -> Unit) {
        val cleanTitle = title
            .replace(Regex("\\(From .*?\\)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\[.*?]"), "")
            .replace(Regex("\\s*-\\s*(Lofi|Slowed|Reverb|Remix|Unplugged|Acoustic).*", RegexOption.IGNORE_CASE), "")
            .trim()
        val mainArtist = artist.split(",", "&", "feat.", "ft.").firstOrNull()?.trim().orEmpty()
        val cacheKey = "${cleanTitle.lowercase(Locale.ENGLISH)}|${mainArtist.lowercase(Locale.ENGLISH)}"

        val hit = lyricsCache[cacheKey]
        if (hit != null) {
            mainHandler.post { onResult(if (hit == "__NONE__") null else hit) }
            return
        }

        lyricsExec.execute {
            var foundLyrics: String? = null
            try {
                val encT = URLEncoder.encode(cleanTitle, "UTF-8")
                val encA = URLEncoder.encode(mainArtist, "UTF-8")
                val durParam = if (durationSec > 15) "&duration=$durationSec" else ""
                foundLyrics = requestLyricsText("https://lrclib.net/api/get?track_name=$encT&artist_name=$encA$durParam", isArray = false)
                if (foundLyrics.isNullOrBlank()) {
                    val searchQ = URLEncoder.encode("$cleanTitle $mainArtist".trim(), "UTF-8")
                    foundLyrics = requestLyricsText("https://lrclib.net/api/search?q=$searchQ", isArray = true)
                }
            } catch (_: Throwable) {}

            val cleaned = foundLyrics?.trim()?.takeIf { it.length >= 28 }
            lyricsCache[cacheKey] = cleaned ?: "__NONE__"
            mainHandler.post { onResult(cleaned) }
        }
    }

    private fun requestLyricsText(urlStr: String, isArray: Boolean): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 4500; readTimeout = 4500
                setRequestProperty("User-Agent", "NovaPulseMusic/11.0")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            if (isArray) {
                val arr = JSONArray(body)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val txt = extractLyricsField(o)
                    if (!txt.isNullOrBlank()) return txt
                }
                null
            } else {
                extractLyricsField(JSONObject(body))
            }
        } catch (_: Throwable) {
            null
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun extractLyricsField(o: JSONObject): String? {
        val plain = o.optString("plainLyrics", "").trim()
        if (plain.length >= 28) return plain
        val synced = o.optString("syncedLyrics", "").trim()
        if (synced.length >= 28) return synced.replace(Regex("\\[\\d+:\\d+(?:\\.\\d+)?]\\s*"), "").trim()
        return null
    }

    /**
     * Fetches Real-Time Time-Synced Lyrics (LRC timestamps) with automatic Plain Lyrics fallback!
     */
    fun fetchSyncedLyricsForTrack(
        title: String,
        artist: String,
        durationSec: Int,
        trackId: String = "",
        onResult: (LyricsPayload?) -> Unit
    ) {
        val cleanTitle = title
            .replace(Regex("\\(From .*?\\)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\[.*?]"), "")
            .replace(Regex("\\s*-\\s*(Lofi|Slowed|Reverb|Remix|Unplugged|Acoustic).*", RegexOption.IGNORE_CASE), "")
            .trim()
        val mainArtist = artist.split(",", "&", "feat.", "ft.").firstOrNull()?.trim().orEmpty()
        val cacheKey = "${cleanTitle.lowercase(Locale.ENGLISH)}|${mainArtist.lowercase(Locale.ENGLISH)}"

        syncedLyricsCache[cacheKey]?.let { hit ->
            mainHandler.post { onResult(hit) }
            return
        }
        if (lyricsMissSet.contains(cacheKey)) {
            mainHandler.post { onResult(null) }
            return
        }

        lyricsExec.execute {
            var payload: LyricsPayload? = null
            try {
                val encT = URLEncoder.encode(cleanTitle, "UTF-8")
                val encA = URLEncoder.encode(mainArtist, "UTF-8")
                val durParam = if (durationSec > 15) "&duration=$durationSec" else ""
                payload = requestLyricsPayload("https://lrclib.net/api/get?track_name=$encT&artist_name=$encA$durParam", isArray = false)
                if (payload == null || payload.synced.isEmpty()) {
                    val searchQ = URLEncoder.encode("$cleanTitle $mainArtist".trim(), "UTF-8")
                    val searchPay = requestLyricsPayload("https://lrclib.net/api/search?q=$searchQ", isArray = true)
                    if (searchPay != null && (payload == null || searchPay.synced.isNotEmpty())) {
                        payload = searchPay
                    }
                }
                // Automatic Native JioSaavn Lyrics Backup when LRCLIB misses Hindi/Punjabi/Regional songs!
                if (payload == null && trackId.isNotBlank()) {
                    val ctxNow = appCtx
                    if (ctxNow != null) {
                        val nativePlain = NovaMusicEngine.fetchNativeJioSaavnLyricsSync(ctxNow, trackId)
                        if (!nativePlain.isNullOrBlank()) {
                            payload = LyricsPayload(synced = emptyList(), plain = nativePlain)
                        }
                    }
                }
            } catch (_: Throwable) {}

            if (payload != null) {
                syncedLyricsCache[cacheKey] = payload!!
            } else {
                lyricsMissSet.add(cacheKey)
            }
            val finalPayload = payload
            mainHandler.post { onResult(finalPayload) }
        }
    }

    private fun requestLyricsPayload(urlStr: String, isArray: Boolean): LyricsPayload? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 4500; readTimeout = 4500
                setRequestProperty("User-Agent", "NovaPulseMusic/12.0")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            if (isArray) {
                val arr = JSONArray(body)
                var plainFallback: LyricsPayload? = null
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val p = parseLyricsPayloadObj(o) ?: continue
                    if (p.synced.isNotEmpty()) return p
                    if (plainFallback == null) plainFallback = p
                }
                plainFallback
            } else {
                parseLyricsPayloadObj(JSONObject(body))
            }
        } catch (_: Throwable) {
            null
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun parseLyricsPayloadObj(o: JSONObject): LyricsPayload? {
        val syncedRaw = o.optString("syncedLyrics", "").trim()
        val plainRaw = o.optString("plainLyrics", "").trim()
        val parsedLines = if (syncedRaw.length >= 24) parseLrcLines(syncedRaw) else emptyList()
        val cleanPlain = if (plainRaw.length >= 24) {
            plainRaw
        } else if (parsedLines.isNotEmpty()) {
            parsedLines.joinToString("\n") { it.text }
        } else ""
        if (parsedLines.isEmpty() && cleanPlain.isEmpty()) return null
        return LyricsPayload(synced = parsedLines, plain = cleanPlain)
    }

    private fun parseLrcLines(raw: String): List<LrcLine> {
        val out = ArrayList<LrcLine>()
        val tagRegex = Regex("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?]")
        for (line in raw.lines()) {
            val matches = tagRegex.findAll(line).toList()
            if (matches.isEmpty()) continue
            val text = line.replace(tagRegex, "").trim()
            if (text.isEmpty()) continue
            for (m in matches) {
                val min = m.groupValues[1].toIntOrNull() ?: 0
                val sec = m.groupValues[2].toIntOrNull() ?: 0
                val fracRaw = m.groupValues[3]
                val msPart = when (fracRaw.length) {
                    1 -> (fracRaw.toIntOrNull() ?: 0) * 100
                    2 -> (fracRaw.toIntOrNull() ?: 0) * 10
                    3 -> (fracRaw.toIntOrNull() ?: 0)
                    else -> 0
                }
                out.add(LrcLine(min * 60_000 + sec * 1000 + msPart, text))
            }
        }
        return out.sortedBy { it.timeMs }
    }

    // ================= EDITABLE PRIORITY QUEUE =================

    fun playNextInQueue(track: NovaTrack) {
        resolvedTrackCache[track.id] = track
        synchronized(tasteQueueLock) {
            manualQueue.removeAll { it.id == track.id }
            manualQueue.add(0, track)
        }
        NovaMusicEngine.invalidateStagedNextTrackIfChanged(track.id)
        notifyUiChanged()
    }

    fun addToQueue(track: NovaTrack): Int {
        resolvedTrackCache[track.id] = track
        val sz = synchronized(tasteQueueLock) {
            manualQueue.removeAll { it.id == track.id }
            manualQueue.add(track)
            manualQueue.size
        }
        if (sz == 1) NovaMusicEngine.invalidateStagedNextTrackIfChanged(track.id)
        notifyUiChanged()
        return sz
    }

    fun removeFromManualQueue(index: Int) {
        if (index in manualQueue.indices) { manualQueue.removeAt(index); notifyUiChanged() }
    }

    fun moveUpInManualQueue(index: Int) {
        if (index > 0 && index < manualQueue.size) {
            val item = manualQueue.removeAt(index); manualQueue.add(index - 1, item); notifyUiChanged()
        }
    }

    fun moveDownInManualQueue(index: Int) {
        if (index >= 0 && index < manualQueue.size - 1) {
            val item = manualQueue.removeAt(index); manualQueue.add(index + 1, item); notifyUiChanged()
        }
    }

    fun removeFromManualQueueById(trackId: String) {
        manualQueue.removeAll { it.id == trackId }
        NovaMusicEngine.removeFromUpcomingQueue(trackId)
        notifyUiChanged()
    }

    fun removeFromSmartUpNext(trackId: String) {
        sessionDismissedIds.add(trackId)
        activeContextQueue.removeAll { it.id == trackId }
        ytAutoplayQueue.removeAll { it.id == trackId }
        smartPool.removeAll { it.id == trackId }
        NovaMusicEngine.removeFromUpcomingQueue(trackId)
        notifyUiChanged()
    }

    fun restoreToSmartUpNext(track: NovaTrack) {
        sessionDismissedIds.remove(track.id)
        if (ytAutoplayQueue.none { it.id == track.id }) {
            ytAutoplayQueue.add(0, track)
        }
        notifyUiChanged()
    }

    fun removeFromSmartPool(trackId: String) {
        removeFromSmartUpNext(trackId)
    }

    fun clearManualQueue() { manualQueue.clear(); notifyUiChanged() }

    fun getManualQueue(): List<NovaTrack> = manualQueue.toList()

    fun isOwnerPlaylistAutoPlayEnabled(ctx: Context): Boolean {
        if (!initialized) init(ctx)
        return cachedAutoPlayOwnerPlaylist
    }

    fun setOwnerPlaylistAutoPlayEnabled(ctx: Context, enabled: Boolean) {
        if (!initialized) init(ctx)
        cachedAutoPlayOwnerPlaylist = enabled
        if (!enabled && activeContextType == "OWNER") {
            activeContextQueue.clear()
            activeContextType = ""
        }
        persistTasteAsync(ctx)
        notifyUiChanged()
    }

    fun getActiveContextType(): String = activeContextType

    fun getSmartUpNextPreview(): List<NovaTrack> {
        val curId = NovaMusicEngine.currentTrack?.id
        val manualIds = manualQueue.map { it.id }.toSet()
        val out = LinkedHashMap<String, NovaTrack>()
        for (t in activeContextQueue) {
            if (t.id != curId && t.id !in manualIds && !sessionDismissedIds.contains(t.id) && !isTrackBlocked(t.id) && !isArtistBlocked(t.artist)) {
                out[t.id] = t
            }
            if (out.size >= 14) return out.values.toList()
        }
        for (t in ytAutoplayQueue) {
            if (t.id != curId && t.id !in manualIds && !sessionDismissedIds.contains(t.id) && !out.containsKey(t.id) && !isPlayedInSession(t) && !isTrackBlocked(t.id) && !isArtistBlocked(t.artist)) {
                out[t.id] = t
            }
            if (out.size >= 14) return out.values.toList()
        }
        for (t in smartPool) {
            if (t.id != curId && t.id !in manualIds && !sessionDismissedIds.contains(t.id) && !out.containsKey(t.id) && !isPlayedInSession(t) && !isTrackBlocked(t.id) && !isArtistBlocked(t.artist)) {
                out[t.id] = t
            }
            if (out.size >= 14) break
        }
        return out.values.toList()
    }

    /**
     * YouTube Music Style Search & Replay Radio:
     * Plays the exact tapped song IMMEDIATELY, then builds an Up-Next Autoplay Queue with:
     * - 70-80% User's frequently-listened favorites (Local Cache + Firebase Cloud synced!)
     * - 20-30% Fresh new similar-vibe tracks (never heard yet!)
     * - STRICT Anti-Repeat: ZERO already-played tracks or remix/lofi variants in the same session!
     */
    fun playSearchTrackWithYtRadio(ctx: Context, track: NovaTrack) {
        val app = ctx.applicationContext
        resolveNextSeq.incrementAndGet()
        val seq = playBuildSeq.incrementAndGet()
        resolvedTrackCache[track.id] = track
        markSessionTrackPlayed(track)
        activeContextType = "SEARCH"

        // 0ms MAIN-THREAD START: Launch playback FIRST with zero JSON/Prefs/regex lag on tap!
        NovaMusicEngine.playFromQueue(app, listOf(track), 0)

        // Build YT radio tail completely off-thread; cancel stale taps immediately!
        ioExec.execute {
            if (seq != playBuildSeq.get()) return@execute
            val immediateUpNext = buildImmediateYtMixList(app, track)
            if (seq != playBuildSeq.get()) return@execute
            val tail = LinkedHashMap<String, NovaTrack>()
            synchronized(tasteQueueLock) {
                activeContextQueue.clear()
                ytAutoplayQueue.clear()
                ytAutoplayQueue.addAll(immediateUpNext)
                manualQueue.forEach { if (it.id != track.id && !isTrackBlocked(it.id) && !isArtistBlocked(it.artist)) tail[it.id] = it }
                ytAutoplayQueue.take(12).forEach { if (it.id != track.id && !tail.containsKey(it.id)) tail[it.id] = it }
            }
            // Silently batch-hydrate any upcoming Cloud/Owner tracks lacking HTTP streamUrl so Next starts in 0ms!
            val blankUpIds = tail.values.filter { !it.isLocal && !it.streamUrl.startsWith("http") }.take(12).map { it.id }
            if (blankUpIds.isNotEmpty()) {
                val hydrated = NovaMusicEngine.fetchTracksByIdsSync(app, blankUpIds)
                hydrated.forEach { (id, trk) ->
                    resolvedTrackCache[id] = trk
                    if (tail.containsKey(id)) tail[id] = trk
                }
            }
            if (seq != playBuildSeq.get()) return@execute
            NovaMusicEngine.replaceUpcomingQueueKeepingCurrent(track.id, tail.values.toList())
            notifyUiChanged()
        }

        // Debounce network discovery so rapid tapping 15 songs fires only 1 API call for the settled song!
        pendingDiscoveryTask?.let { mainHandler.removeCallbacks(it) }
        val discTask = Runnable {
            if (seq == playBuildSeq.get()) enrichYtAutoplayWithFreshDiscoveryAsync(app, track)
        }
        pendingDiscoveryTask = discTask
        mainHandler.postDelayed(discTask, 420L)
    }

    fun resolveAndAddToQueueAsync(
        ctx: Context,
        trackId: String,
        title: String,
        artist: String,
        artworkUrl: String = "",
        existingStreamUrl: String = "",
        onQueued: (Int, NovaTrack) -> Unit
    ) {
        val app = ctx.applicationContext
        val cached = resolvedTrackCache[trackId]?.takeIf { it.streamUrl.startsWith("http") || it.isLocal }
            ?: existingStreamUrl.takeIf { it.startsWith("http") }?.let {
                NovaTrack(trackId, title, artist, it, artworkUrl.takeIf { u -> u.isNotBlank() }, isLocal = false)
            }
            ?: PrefsManager(app).getRecentTracks().firstOrNull { (it.id == trackId || it.title.equals(title, true)) && (it.streamUrl.startsWith("http") || it.isLocal) }
            ?: PrefsManager(app).getLikedTracks().firstOrNull { (it.id == trackId || it.title.equals(title, true)) && (it.streamUrl.startsWith("http") || it.isLocal) }

        if (cached != null) {
            val pos = addToQueue(cached)
            onQueued(pos, cached)
            return
        }

        val placeholder = NovaTrack(
            id = trackId.ifBlank { "q_${System.currentTimeMillis()}" },
            title = title,
            artist = artist,
            streamUrl = "",
            artworkUrl = artworkUrl.takeIf { it.isNotBlank() },
            isLocal = false
        )
        val pos = addToQueue(placeholder)
        onQueued(pos, placeholder)

        // Silently hydrate streamUrl in background so it plays seamlessly when the queue reaches it!
        val q = "$title $artist".trim()
        if (q.isNotBlank()) {
            NovaMusicEngine.searchOnlineJioSaavnPaged(app, q, 1) { res ->
                val hit = res.firstOrNull { it.id == trackId }
                    ?: res.firstOrNull { it.title.equals(title, ignoreCase = true) }
                    ?: res.firstOrNull()
                if (hit != null && hit.streamUrl.startsWith("http")) {
                    resolvedTrackCache[hit.id] = hit
                    if (trackId.isNotBlank()) resolvedTrackCache[trackId] = hit
                    val idx = manualQueue.indexOfFirst { it.id == placeholder.id || it.title.equals(title, true) }
                    if (idx >= 0) {
                        manualQueue[idx] = hit
                        notifyUiChanged()
                    }
                }
            }
        }
    }

    private fun buildImmediateYtMixList(ctx: Context, seedTrack: NovaTrack): List<NovaTrack> {
        val seedMood = detectMood(seedTrack.title, seedTrack.artist)
        val seedLang = detectLanguage(seedTrack.title, seedTrack.artist)
        val freqIds = frequentSongsMem.keys.toHashSet()
        val seenIds = hashSetOf(seedTrack.id)
        val seenTitles = mutableListOf(seedTrack.title)
        manualQueue.forEach { seenIds.add(it.id); seenTitles.add(it.title) }

        fun isFreshAndUnique(cand: NovaTrack, strictZeroToday: Boolean = false): Boolean {
            if (cand.id in seenIds) return false
            if (sessionDismissedIds.contains(cand.id) || isTrackBlocked(cand.id) || isArtistBlocked(cand.artist) || isJunkOrPoetryTrack(cand)) return false
            val todayPlays = getTodayPlayCountForTrack(cand)
            if (strictZeroToday && todayPlays > 0) return false
            if (!canAutoplayTrackToday(cand, MAX_DAILY_AUTOPLAY_PLAYS)) return false
            if (seenTitles.any { isSameSongVariant(it, cand.title) }) return false
            return true
        }

        // 1. Familiar Pool (STRICT Daily Max-2 Cap — 0-plays-today favorites ranked FIRST, 2+ plays today BLOCKED!)
        val allowOwnerAuto = isOwnerPlaylistAutoPlayEnabled(ctx)
        val ownerOnlyIds = if (!allowOwnerAuto) {
            val likedIds = PrefsManager(ctx).getLikedTracks().map { it.id }.toHashSet()
            ownerPlaylistCache.map { it.id }.filterNot { it in likedIds }.toHashSet()
        } else emptySet()

        val favPool = ArrayList<NovaTrack>()
        val freqSorted = frequentSongsMem.values
            .filter { !isTrackBlocked(it.id) && !isArtistBlocked(it.artist) && it.id !in ownerOnlyIds }
            .sortedByDescending { e ->
                val mock = NovaTrack(e.id, e.title, e.artist, e.streamUrl, e.artworkUrl.takeIf { it.isNotBlank() }, false)
                val todayPlays = getTodayPlayCountForTrack(mock)
                var s = e.score * 1.2 + e.playCount * 2.5 + (Math.random() * 9.0)
                // Strongly prefer songs NOT yet played today over songs already played once today!
                if (todayPlays == 0) s += 32.0 else if (todayPlays == 1) s -= 18.0 else s -= 200.0
                if (e.mood == seedMood) s += 8.0
                if (seedLang != "UNKNOWN" && e.language.equals(seedLang, ignoreCase = true)) s += 6.0
                s
            }
        for (e in freqSorted) {
            val trk = resolvedTrackCache[e.id]
                ?: if (e.streamUrl.startsWith("http")) NovaTrack(e.id, e.title, e.artist, e.streamUrl, e.artworkUrl.takeIf { it.isNotBlank() }, isLocal = false)
                else NovaTrack(e.id, e.title, e.artist, "", e.artworkUrl.takeIf { it.isNotBlank() }, isLocal = false)
            if (isFreshAndUnique(trk)) {
                favPool.add(trk)
                seenIds.add(trk.id); seenTitles.add(trk.title)
            }
            if (favPool.size >= 14) break
        }
        val prefsMgr = PrefsManager(ctx)
        if (favPool.size < 12) {
            for (t in (prefsMgr.getLikedTracks() + prefsMgr.getRecentTracks())) {
                if (t.isLocal || t.id in ownerOnlyIds || !isFreshAndUnique(t)) continue
                favPool.add(t)
                seenIds.add(t.id); seenTitles.add(t.title)
                if (favPool.size >= 14) break
            }
        }
        if (allowOwnerAuto && favPool.size < 14) {
            for (oe in ownerPlaylistCache.shuffled()) {
                val oTrk = resolvedTrackCache[oe.id]
                    ?: NovaTrack(oe.id, oe.title, oe.artist, "", oe.artworkUrl.takeIf { it.isNotBlank() }, isLocal = false)
                if (isFreshAndUnique(oTrk)) {
                    favPool.add(oTrk)
                    seenIds.add(oTrk.id); seenTitles.add(oTrk.title)
                }
                if (favPool.size >= 14) break
            }
        }

        // 2. Fresh Discovery Pool (PRIMARY 80%): Unplayed-today songs FIRST so songs NEVER repeat after every track!
        val newPool = ArrayList<NovaTrack>()
        for (t in smartPool.shuffled()) {
            if (t.id in ownerOnlyIds || !isFreshAndUnique(t, strictZeroToday = true)) continue
            if (!isTrackAllowedByLanguageAndQuality(ctx, t)) continue
            newPool.add(t)
            seenIds.add(t.id); seenTitles.add(t.title)
            if (newPool.size >= 16) break
        }

        // 3. Fresh-First Interleave (3 Fresh -> 1 Familiar -> 1 Fresh = 80% Fresh / 20% Familiar, Max 2 plays/day!)
        val mixed = ArrayList<NovaTrack>()
        var lastArtistKey = normalizeArtist(seedTrack.artist)
        val perArtistCap = HashMap<String, Int>()

        fun pickDiverseFrom(list: MutableList<NovaTrack>, startIdx: Int): Pair<NovaTrack?, Int> {
            var idx = startIdx
            while (idx < list.size) {
                val cand = list[idx]
                val ak = normalizeArtist(cand.artist)
                val cnt = perArtistCap[ak] ?: 0
                if (cnt < 2 && ak != lastArtistKey) {
                    list.removeAt(idx)
                    perArtistCap[ak] = cnt + 1
                    lastArtistKey = ak
                    return cand to startIdx
                }
                idx++
            }
            if (startIdx < list.size) {
                val fallback = list.removeAt(startIdx)
                val ak = normalizeArtist(fallback.artist)
                perArtistCap[ak] = (perArtistCap[ak] ?: 0) + 1
                lastArtistKey = ak
                return fallback to startIdx
            }
            return null to startIdx
        }

        val favMut = favPool.toMutableList()
        val newMut = newPool.toMutableList()
        // Fresh-First: 3 Fresh -> 1 Familiar -> 1 Fresh (NEVER puts repeats back-to-back after every song!)
        val pattern = booleanArrayOf(false, false, false, true, false)
        var patIdx = 0
        while ((favMut.isNotEmpty() || newMut.isNotEmpty()) && mixed.size < 20) {
            val wantFav = pattern[patIdx % pattern.size]
            patIdx++
            val targetList = when {
                wantFav && favMut.isNotEmpty() -> favMut
                !wantFav && newMut.isNotEmpty() -> newMut
                newMut.isNotEmpty() -> newMut
                else -> favMut
            }
            val (picked, _) = pickDiverseFrom(targetList, 0)
            if (picked != null) mixed.add(picked)
        }
        return mixed
    }

    private fun enrichYtAutoplayWithFreshDiscoveryAsync(ctx: Context, seedTrack: NovaTrack) {
        if (isBuildingYtRadio || seedTrack.isLocal) return
        isBuildingYtRadio = true
        val seedLang = detectLanguage(seedTrack.title, seedTrack.artist).let {
            if (it == "UNKNOWN") getLanguageProfile(ctx).primaryLanguage else it
        }
        val query = pickVerifiedStudioQuery(ctx, seedLang, ((System.currentTimeMillis() / 10_000L).toInt() and 0x0F) + 2)
        NovaMusicEngine.searchOnlineJioSaavnPaged(ctx, query, 1) { raw ->
            isBuildingYtRadio = false
            val officialClean = NovaMusicEngine.rankAndFilterTracksForQuality(ctx, raw, query, forceStrictOfficial = true)
            val freqIds = frequentSongsMem.keys
            val existingIds = (ytAutoplayQueue.map { it.id } + manualQueue.map { it.id } + listOf(seedTrack.id)).toHashSet()
            val existingTitles = (ytAutoplayQueue.map { it.title } + listOf(seedTrack.title)).toMutableList()
            val freshNew = officialClean.filter { cand ->
                cand.id !in existingIds &&
                    cand.id !in freqIds &&
                    !sessionDismissedIds.contains(cand.id) &&
                    isTrackAllowedByLanguageAndQuality(ctx, cand) &&
                    NovaMusicEngine.meetsSuggestPopularityThreshold(ctx, cand) &&
                    canAutoplayTrackToday(cand, MAX_DAILY_AUTOPLAY_PLAYS) &&
                    existingTitles.none { isSameSongVariant(it, cand.title) }
            }.sortedByDescending { scoreTrackForUser(ctx, it) + (Math.random() * 5.0) }.take(8)

            if (freshNew.isNotEmpty()) {
                freshNew.forEach { resolvedTrackCache[it.id] = it }
                seedSmartPoolFromFeed(freshNew)
                // Weave ~40% fresh discoveries between repeats (2 Repeat -> 1 New -> 1 Repeat -> 1 New!)
                val slots = intArrayOf(2, 4, 7, 9, 12, 14, 17, 19)
                for ((i, nf) in freshNew.withIndex()) {
                    val pos = slots[i % slots.size].coerceAtMost(ytAutoplayQueue.size)
                    if (ytAutoplayQueue.none { it.id == nf.id }) {
                        ytAutoplayQueue.add(pos, nf)
                    }
                }
                notifyUiChanged()
            }
        }
    }

    fun playTrackWithSmartQueue(
        ctx: Context,
        track: NovaTrack,
        contextList: List<NovaTrack> = emptyList(),
        contextType: String = "FEED"
    ) {
        val app = ctx.applicationContext
        resolveNextSeq.incrementAndGet()
        val seq = playBuildSeq.incrementAndGet()
        resolvedTrackCache[track.id] = track
        markSessionTrackPlayed(track)
        activeContextType = contextType
        val ctxSnap = contextList.toList()

        // 0ms MAIN-THREAD START: Launch playback IMMEDIATELY before touching Prefs/sorting/filtering!
        NovaMusicEngine.playFromQueue(app, listOf(track), 0)

        ioExec.execute {
            if (seq != playBuildSeq.get()) return@execute
            val builtCtx = ArrayList<NovaTrack>()
            val isOrderedCollection = contextType == "ALBUM" || contextType == "PLAYLIST" || contextType == "OWNER"
            if (ctxSnap.isNotEmpty()) {
                val startIdx = ctxSnap.indexOfFirst { it.id == track.id }
                val orderedRest = if (startIdx >= 0) ctxSnap.drop(startIdx + 1) else ctxSnap.filter { it.id != track.id }
                val seenCtxIds = hashSetOf(track.id)
                for (c in orderedRest) {
                    if (builtCtx.size >= 40) break
                    if (!seenCtxIds.add(c.id)) continue
                    if (isTrackBlocked(c.id) || isArtistBlocked(c.artist)) continue
                    if (!isOrderedCollection && (!isTrackAllowedByLanguageAndQuality(app, c) || isPlayedInSession(c))) continue
                    builtCtx.add(c)
                }
            }
            if (seq != playBuildSeq.get()) return@execute

            val ytMix = buildImmediateYtMixList(app, track)
            if (seq != playBuildSeq.get()) return@execute

            val tail = LinkedHashMap<String, NovaTrack>()
            val seenTitles = mutableListOf(track.title)
            synchronized(tasteQueueLock) {
                activeContextQueue.clear()
                activeContextQueue.addAll(builtCtx)
                ytAutoplayQueue.clear()
                ytAutoplayQueue.addAll(ytMix)
                manualQueue.forEach {
                    if (it.id != track.id && !isTrackBlocked(it.id) && !isArtistBlocked(it.artist)) {
                        tail[it.id] = it
                        seenTitles.add(it.title)
                    }
                }
                for (c in activeContextQueue) {
                    if (tail.size >= 18) break
                    if (c.id != track.id && !tail.containsKey(c.id)) {
                        tail[c.id] = c
                        seenTitles.add(c.title)
                    }
                }
            }
            for (c in ytMix) {
                if (tail.size >= 22) break
                if (c.id != track.id && !tail.containsKey(c.id) && seenTitles.none { isSameSongVariant(it, c.title) }) {
                    tail[c.id] = c
                    seenTitles.add(c.title)
                }
            }
            val blankUpIds = tail.values.filter { !it.isLocal && !it.streamUrl.startsWith("http") }.take(12).map { it.id }
            if (blankUpIds.isNotEmpty()) {
                val hydrated = NovaMusicEngine.fetchTracksByIdsSync(app, blankUpIds)
                hydrated.forEach { (id, trk) ->
                    resolvedTrackCache[id] = trk
                    if (tail.containsKey(id)) tail[id] = trk
                }
            }
            if (seq != playBuildSeq.get()) return@execute
            NovaMusicEngine.replaceUpcomingQueueKeepingCurrent(track.id, tail.values.toList())
            notifyUiChanged()
        }

        // Debounce network discovery & smart pool warm on rapid-tap bursts!
        pendingDiscoveryTask?.let { mainHandler.removeCallbacks(it) }
        val discTask = Runnable {
            if (seq == playBuildSeq.get()) {
                enrichYtAutoplayWithFreshDiscoveryAsync(app, track)
                if (smartPool.size < 4) ensureSmartPoolWarm(app)
            }
        }
        pendingDiscoveryTask = discTask
        mainHandler.postDelayed(discTask, 420L)
    }

    private fun playResolvedTrackCleanly(
        ctx: Context,
        next: NovaTrack,
        curId: String?,
        retryDepth: Int = 0,
        isAutoAdvance: Boolean = false
    ) {
        val reqSeq = resolveNextSeq.incrementAndGet()
        if (!next.isLocal && !next.streamUrl.startsWith("http")) {
            // Fast 1-call exact ID lookup FIRST (3x faster than search -> eliminates auto-next stalls!)
            val app = ctx.applicationContext
            ioExec.execute {
                if (reqSeq != resolveNextSeq.get()) return@execute
                var fresh: NovaTrack? = NovaMusicEngine.fetchTracksByIdsSync(app, listOf(next.id))[next.id]
                    ?.takeIf { it.streamUrl.startsWith("http") }
                if (fresh == null) {
                    val cleanQ = "${next.title.replace(Regex("""\s*\(From .*?\)""", RegexOption.IGNORE_CASE), "").trim()} ${getPrimaryDisplayArtist(next.artist)}".trim()
                    val hits = NovaMusicEngine.searchCatalogTracksListSync(app, cleanQ.ifBlank { next.title }, 6)
                    val valid = hits.filter { !it.isLocal && it.streamUrl.startsWith("http") }
                    fresh = valid.firstOrNull { it.id == next.id }
                        ?: valid.firstOrNull { isSameSongVariant(it.title, next.title) }
                        ?: valid.firstOrNull()
                }
                val finalFresh = fresh
                mainHandler.post {
                    if (reqSeq != resolveNextSeq.get()) return@post
                    if (finalFresh != null) {
                        resolvedTrackCache[next.id] = finalFresh
                        resolvedTrackCache[finalFresh.id] = finalFresh
                        frequentSongsMem[next.id]?.let { old ->
                            frequentSongsMem[next.id] = old.copy(streamUrl = finalFresh.streamUrl)
                        }
                        playResolvedTrackCleanly(app, finalFresh, curId, retryDepth = 0, isAutoAdvance = isAutoAdvance)
                    } else if (retryDepth < 2) {
                        playNextSmartOrQueued(app, retryDepth + 1, isAutoAdvance = true)
                    } else {
                        notifyUiChanged()
                    }
                }
            }
            return
        }
        markSessionTrackPlayed(next)
        val tail = LinkedHashMap<String, NovaTrack>()
        tail[next.id] = next
        manualQueue.forEach { if (it.id != next.id && !isTrackBlocked(it.id) && !isArtistBlocked(it.artist)) tail[it.id] = it }
        activeContextQueue.filter { it.id != next.id && it.id != curId && !isTrackBlocked(it.id) && !isArtistBlocked(it.artist) }
            .take(12).forEach { tail[it.id] = it }
        ytAutoplayQueue.filter { it.id != next.id && it.id != curId && !isPlayedInSession(it) && !isTrackBlocked(it.id) && !isArtistBlocked(it.artist) }
            .take(10).forEach { tail[it.id] = it }
        smartPool.filter { it.id != next.id && it.id != curId && !isPlayedInSession(it) && !isTrackBlocked(it.id) && !isArtistBlocked(it.artist) }
            .take(6).forEach { tail[it.id] = it }
        NovaMusicEngine.playFromQueue(ctx, tail.values.toList(), 0, isAutoAdvance = isAutoAdvance)
        if (ytAutoplayQueue.size < 4) enrichYtAutoplayWithFreshDiscoveryAsync(ctx, next)
        if (smartPool.size < 4) ensureSmartPoolWarm(ctx)
        notifyUiChanged()
    }

    fun peekNextTrackForPreload(ctx: Context, cur: NovaTrack): NovaTrack? {
        val curId = cur.id
        val curTitle = cur.title
        val p = PrefsManager(ctx)
        synchronized(tasteQueueLock) {
            manualQueue.firstOrNull { it.id != curId && !isTrackBlocked(it.id) && !isArtistBlocked(it.artist) }?.let { return it }
            activeContextQueue.firstOrNull { it.id != curId && !isTrackBlocked(it.id) && !isArtistBlocked(it.artist) }?.let { return it }
            if (!p.musicAutoNextSimilar) return null
            ytAutoplayQueue.firstOrNull { cand ->
                cand.id != curId &&
                    (cand.isLocal || cand.streamUrl.startsWith("http")) &&
                    !isTrackBlocked(cand.id) &&
                    !isArtistBlocked(cand.artist) &&
                    canAutoplayTrackToday(cand, MAX_DAILY_AUTOPLAY_PLAYS) &&
                    (curTitle.isBlank() || !isSameSongVariant(curTitle, cand.title))
            }?.let { return it }
            ytAutoplayQueue.firstOrNull { cand ->
                cand.id != curId && !isTrackBlocked(cand.id) && !isArtistBlocked(cand.artist) &&
                    canAutoplayTrackToday(cand, MAX_DAILY_AUTOPLAY_PLAYS)
            }?.let { return it }
            smartPool.firstOrNull { cand ->
                cand.id != curId && isTrackAllowedByLanguageAndQuality(ctx, cand) &&
                    canAutoplayTrackToday(cand, MAX_DAILY_AUTOPLAY_PLAYS) &&
                    (curTitle.isBlank() || !isSameSongVariant(curTitle, cand.title))
            }?.let { return it }
        }
        return null
    }

    fun consumePreloadedNextTrack(ctx: Context, next: NovaTrack) {
        resolvedTrackCache[next.id] = next
        markSessionTrackPlayed(next, recordDailyPlay = true, ctxForPersist = ctx)
        val needEnrich: Boolean
        val needWarm: Boolean
        synchronized(tasteQueueLock) {
            val removedManual = manualQueue.removeAll { it.id == next.id }
            if (!removedManual) {
                val removedCtx = activeContextQueue.removeAll { it.id == next.id }
                if (removedCtx && activeContextQueue.isEmpty()) activeContextType = ""
            }
            ytAutoplayQueue.removeAll { it.id == next.id }
            smartPool.removeAll { it.id == next.id }
            needEnrich = ytAutoplayQueue.size < 4
            needWarm = smartPool.size < 4
        }
        if (needEnrich) enrichYtAutoplayWithFreshDiscoveryAsync(ctx, next)
        if (needWarm) ensureSmartPoolWarm(ctx)
        notifyUiChanged()
    }

    fun playNextSmartOrQueued(ctx: Context, retryDepth: Int = 0, isAutoAdvance: Boolean = false) {
        if (!isAutoAdvance && retryDepth == 0) {
            val nowMs = System.currentTimeMillis()
            if (nowMs - lastUserNextTapMs < 180L) return
            lastUserNextTapMs = nowMs
            playBuildSeq.incrementAndGet()
            directPlayReqSeq.incrementAndGet()
        }
        val cur = NovaMusicEngine.currentTrack
        val curId = cur?.id
        val curTitle = cur?.title.orEmpty()

        // Thread-safe atomic pick from priority queues (0% ConcurrentModificationException on rapid click!)
        val pickedNext: NovaTrack? = synchronized(tasteQueueLock) {
            // 1. Priority: User's Manual Queue (Play Next / Add to Queue)
            while (manualQueue.isNotEmpty()) {
                val cand = manualQueue.removeAt(0)
                if (cand.id == curId || isTrackBlocked(cand.id) || isArtistBlocked(cand.artist)) continue
                return@synchronized cand
            }
            // 2. Active Context Queue FIRST (Album / Playlist / Owner)
            while (activeContextQueue.isNotEmpty()) {
                val cand = activeContextQueue.removeAt(0)
                if (cand.id == curId || isTrackBlocked(cand.id) || isArtistBlocked(cand.artist)) continue
                return@synchronized cand
            }
            activeContextType = ""

            // 3. Fresh-First Autoplay Mix
            val ytZeroTodayIdx = ytAutoplayQueue.indexOfFirst { cand ->
                cand.id != curId &&
                    (cand.isLocal || cand.streamUrl.startsWith("http")) &&
                    !isTrackBlocked(cand.id) &&
                    !isArtistBlocked(cand.artist) &&
                    getTodayPlayCountForTrack(cand) == 0 &&
                    !isInRecentRepeatGap(cand, 10) &&
                    (curTitle.isBlank() || !isSameSongVariant(curTitle, cand.title))
            }
            val ytReadyIdx = if (ytZeroTodayIdx >= 0) ytZeroTodayIdx else ytAutoplayQueue.indexOfFirst { cand ->
                cand.id != curId &&
                    (cand.isLocal || cand.streamUrl.startsWith("http")) &&
                    !isTrackBlocked(cand.id) &&
                    !isArtistBlocked(cand.artist) &&
                    canAutoplayTrackToday(cand, MAX_DAILY_AUTOPLAY_PLAYS) &&
                    (curTitle.isBlank() || !isSameSongVariant(curTitle, cand.title))
            }
            val ytIdx = if (ytReadyIdx >= 0) ytReadyIdx else ytAutoplayQueue.indexOfFirst { cand ->
                cand.id != curId &&
                    !isTrackBlocked(cand.id) &&
                    !isArtistBlocked(cand.artist) &&
                    canAutoplayTrackToday(cand, MAX_DAILY_AUTOPLAY_PLAYS) &&
                    (curTitle.isBlank() || !isSameSongVariant(curTitle, cand.title))
            }
            if (ytIdx >= 0) return@synchronized ytAutoplayQueue.removeAt(ytIdx)

            // 4. Smart Pool fallback
            val recentArtistSet = synchronized(sessionPlayedLock) { recentPlayedArtists.takeLast(2).toSet() }
            val preferredIdx = smartPool.indexOfFirst { cand ->
                cand.id != curId &&
                    isTrackAllowedByLanguageAndQuality(ctx, cand) &&
                    getTodayPlayCountForTrack(cand) == 0 &&
                    !isInRecentRepeatGap(cand, 10) &&
                    normalizeArtist(cand.artist) !in recentArtistSet &&
                    (curTitle.isBlank() || !isSameSongVariant(curTitle, cand.title))
            }
            val fallbackIdx = if (preferredIdx >= 0) preferredIdx else smartPool.indexOfFirst { cand ->
                cand.id != curId &&
                    isTrackAllowedByLanguageAndQuality(ctx, cand) &&
                    canAutoplayTrackToday(cand, MAX_DAILY_AUTOPLAY_PLAYS) &&
                    (curTitle.isBlank() || !isSameSongVariant(curTitle, cand.title))
            }
            if (fallbackIdx >= 0) return@synchronized smartPool.removeAt(fallbackIdx)
            null
        }
        if (pickedNext != null) {
            playResolvedTrackCleanly(ctx, pickedNext, curId, retryDepth, isAutoAdvance)
            return
        }

        // 5. Rebuild fresh Mix (strictly respecting Daily Max-2 Cap) or pull BRAND-NEW songs online instead of looping!
        if (cur != null) {
            val rebuilt = buildImmediateYtMixList(ctx, cur)
            if (rebuilt.isNotEmpty()) {
                ytAutoplayQueue.addAll(rebuilt.drop(1))
                playResolvedTrackCleanly(ctx, rebuilt.first(), curId, retryDepth, isAutoAdvance)
                return
            }
            if (!cur.isLocal) {
                val reqSeq = resolveNextSeq.incrementAndGet()
                val excludeNow = (todayTrackIdPlaysMem.keys + listOfNotNull(curId)).toHashSet()
                bumpRefreshSalt()
                val seedIdx = ((System.currentTimeMillis() / 7_000L).toInt() and 0x1F) + 2
                fetchSmartTasteBatch(ctx, excludeNow, seedIdx) { freshBatch ->
                    if (reqSeq != resolveNextSeq.get()) return@fetchSmartTasteBatch
                    val pick = freshBatch.firstOrNull { cand ->
                        cand.id != curId &&
                            canAutoplayTrackToday(cand, MAX_DAILY_AUTOPLAY_PLAYS) &&
                            (curTitle.isBlank() || !isSameSongVariant(curTitle, cand.title))
                    } ?: freshBatch.firstOrNull { it.id != curId }
                    if (pick != null) {
                        ytAutoplayQueue.addAll(freshBatch.filter { it.id != pick.id })
                        playResolvedTrackCleanly(ctx, pick, curId, retryDepth, isAutoAdvance)
                    } else {
                        NovaMusicEngine.advanceInternalFallback(ctx, cur)
                    }
                }
                return
            }
            NovaMusicEngine.advanceInternalFallback(ctx, cur)
            return
        }

        ensureSmartPoolWarm(ctx)
    }

    // ================= CLOUD-SYNCED OWNER PLAYLIST =================

    fun getOwnerPlaylist(): List<OwnerSongEntry> = ownerPlaylistCache

    fun addTrackToOwnerPlaylist(ctx: Context, track: NovaTrack) {
        if (track.isLocal) return
        resolvedTrackCache[track.id] = track
        val list = loadLocalOwnerPlaylist(ctx).toMutableList()
        val existing = list.firstOrNull { it.id == track.id }
        list.removeAll { it.id == track.id }
        val entry = OwnerSongEntry(
            id = track.id, title = track.title, artist = track.artist, artworkUrl = track.artworkUrl ?: "",
            language = detectLanguage(track.title, track.artist), mood = detectMood(track.title, track.artist),
            addedAt = System.currentTimeMillis(), playCount = (existing?.playCount ?: 0) + 1
        )
        list.add(0, entry)
        val trimmed = list.take(60)
        ownerPlaylistCache = trimmed
        saveLocalOwnerPlaylist(ctx, trimmed)
        pushOwnerSongToCloud(entry)
        pushOwnerTasteProfileToCloud(ctx)
        notifyUiChanged()
    }

    fun removeTrackFromOwnerPlaylist(ctx: Context, trackId: String) {
        if (!NovaCloudHub.isCurrentUserAdmin()) return
        val updated = loadLocalOwnerPlaylist(ctx).filterNot { it.id == trackId }
        ownerPlaylistCache = updated
        saveLocalOwnerPlaylist(ctx, updated)
        deleteOwnerSongFromCloud(trackId)
        notifyUiChanged()
    }

    fun playOwnerPlaylistEntry(ctx: Context, entry: OwnerSongEntry, onStatus: ((String) -> Unit)? = null) {
        val app = ctx.applicationContext
        // If this exact Owner Playlist track is already the active playing track, toggle play/pause cleanly!
        if (NovaMusicEngine.currentTrack?.id == entry.id && NovaMusicEngine.isPlaying) {
            NovaMusicEngine.togglePlayPause(app)
            return
        }
        // Only trust IN-SESSION resolvedTrackCache with a verified non-blank HTTP streamUrl
        // (NEVER blindly play stale/empty streamUrls from old PrefsManager JSON!)
        fun launchResolvedOwnerTrack(resolved: NovaTrack) {
            if (isOwnerPlaylistAutoPlayEnabled(app)) {
                val ownerTracks = ownerPlaylistCache.map { oe ->
                    if (oe.id == entry.id || oe.id == resolved.id) resolved
                    else resolvedTrackCache[oe.id] ?: NovaTrack(
                        id = oe.id,
                        title = oe.title,
                        artist = oe.artist,
                        streamUrl = "",
                        artworkUrl = oe.artworkUrl.takeIf { it.isNotBlank() },
                        isLocal = false
                    )
                }
                playTrackWithSmartQueue(app, resolved, ownerTracks, contextType = "OWNER")
            } else {
                // Auto-Play Owner Playlist is OFF -> play ONLY this song, then normal 60/40 mix (no forced Owner Playlist loop!)
                playSearchTrackWithYtRadio(app, resolved)
            }
        }

        val reqTok = directPlayReqSeq.incrementAndGet()
        val sessionCached = resolvedTrackCache[entry.id]?.takeIf { !it.isLocal && it.streamUrl.startsWith("http") }
        if (sessionCached != null) {
            launchResolvedOwnerTrack(sessionCached)
            return
        }

        // 1-Call Batch Stream Hydration (/api/songs?ids=...) FIRST -> instant resolve for tapped + upcoming Owner songs!
        ioExec.execute {
            if (reqTok != directPlayReqSeq.get()) return@execute
            val missingIds = (listOf(entry.id) + ownerPlaylistCache.take(18).map { it.id })
                .distinct()
                .filter { resolvedTrackCache[it]?.streamUrl?.startsWith("http") != true }
            if (missingIds.isNotEmpty()) {
                val hydrated = NovaMusicEngine.fetchTracksByIdsSync(app, missingIds)
                hydrated.forEach { (id, trk) -> resolvedTrackCache[id] = trk }
                val batchHit = hydrated[entry.id]
                if (batchHit != null && batchHit.streamUrl.startsWith("http")) {
                    mainHandler.post { if (reqTok == directPlayReqSeq.get()) launchResolvedOwnerTrack(batchHit) }
                    return@execute
                }
            }
            val cleanTitle = entry.title
                .replace(Regex("""\s*\(From\s+["“']?.*?["”']?\)""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\s*\[[^\]]*\]"""), "")
                .trim()
                .ifBlank { entry.title.trim() }
            val primaryArtist = getPrimaryDisplayArtist(entry.artist)
            val queries = LinkedHashSet<String>().apply {
                if (primaryArtist.isNotBlank()) add("$cleanTitle $primaryArtist".trim())
                add(cleanTitle)
                val fullQ = "${entry.title} ${entry.artist}".trim()
                if (fullQ.isNotBlank()) add(fullQ)
            }

            var bestMatch: NovaTrack? = null
            for (q in queries) {
                if (q.isBlank()) continue
                val hits = NovaMusicEngine.searchCatalogTracksListSync(app, q, 8)
                val validHits = hits.filter { !it.isLocal && it.streamUrl.startsWith("http") }
                if (validHits.isEmpty()) continue
                val picked = validHits.firstOrNull { it.id == entry.id }
                    ?: validHits.firstOrNull { normalizeTitleKey(it.title) == normalizeTitleKey(entry.title) }
                    ?: validHits.firstOrNull { isSameSongVariant(it.title, entry.title) }
                    ?: validHits.firstOrNull()
                if (picked != null) {
                    bestMatch = picked
                    break
                }
            }

            val finalTrack = bestMatch
            mainHandler.post {
                if (reqTok != directPlayReqSeq.get()) return@post
                if (finalTrack != null) {
                    resolvedTrackCache[entry.id] = finalTrack
                    resolvedTrackCache[finalTrack.id] = finalTrack
                    launchResolvedOwnerTrack(finalTrack)
                } else {
                    onStatus?.invoke("Could not stream ${entry.title}")
                }
            }
        }
    }

    private fun loadLocalOwnerPlaylist(ctx: Context): List<OwnerSongEntry> {
        val raw = ownerPrefs(ctx).getString("owner_songs_json", "[]") ?: "[]"
        val out = mutableListOf<OwnerSongEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                out.add(OwnerSongEntry(id, o.optString("title", "Untitled"), o.optString("artist", "Unknown"), o.optString("artworkUrl", ""), o.optString("language", "Hindi"), o.optString("mood", "ROMANTIC"), o.optLong("addedAt", 0L), o.optInt("playCount", 1)))
            }
        } catch (_: Throwable) {}
        return out.sortedByDescending { it.addedAt }
    }

    private fun saveLocalOwnerPlaylist(ctx: Context, list: List<OwnerSongEntry>) {
        val arr = JSONArray()
        for (e in list.take(60)) {
            arr.put(JSONObject().apply {
                put("id", e.id); put("title", e.title); put("artist", e.artist); put("artworkUrl", e.artworkUrl)
                put("language", e.language); put("mood", e.mood); put("addedAt", e.addedAt); put("playCount", e.playCount)
            })
        }
        ownerPrefs(ctx).edit().putString("owner_songs_json", arr.toString()).apply()
    }

    private fun safeKey(raw: String): String = raw.replace(Regex("[^A-Za-z0-9_-]"), "_").take(64).ifBlank { "track" }

    private fun pushOwnerSongToCloud(entry: OwnerSongEntry) {
        val payload = HashMap<String, Any>().apply {
            put("id", entry.id); put("title", entry.title); put("artist", entry.artist)
            put("artworkUrl", entry.artworkUrl); put("language", entry.language); put("mood", entry.mood)
            put("addedAt", entry.addedAt); put("playCount", entry.playCount)
        }
        val key = safeKey(entry.id)
        try {
            FirebaseDatabase.getInstance().getReference("novapulse_owner_playlist").child(key).setValue(payload)
        } catch (_: Throwable) {}
        ioExec.execute {
            try {
                val fs = Class.forName("com.google.firebase.firestore.FirebaseFirestore").getMethod("getInstance").invoke(null)
                val col = fs.javaClass.getMethod("collection", String::class.java).invoke(fs, "novapulse_owner_playlist")
                val doc = col.javaClass.getMethod("document", String::class.java).invoke(col, key)
                doc.javaClass.getMethod("set", Any::class.java).invoke(doc, payload)
            } catch (_: Throwable) {}
        }
    }

    private fun deleteOwnerSongFromCloud(trackId: String) {
        val key = safeKey(trackId)
        try {
            FirebaseDatabase.getInstance().getReference("novapulse_owner_playlist").child(key).removeValue()
        } catch (_: Throwable) {}
        ioExec.execute {
            try {
                val fs = Class.forName("com.google.firebase.firestore.FirebaseFirestore").getMethod("getInstance").invoke(null)
                val col = fs.javaClass.getMethod("collection", String::class.java).invoke(fs, "novapulse_owner_playlist")
                val doc = col.javaClass.getMethod("document", String::class.java).invoke(col, key)
                doc.javaClass.getMethod("delete").invoke(doc)
            } catch (_: Throwable) {}
        }
    }

    private fun pushOwnerTasteProfileToCloud(ctx: Context) {
        val payload = HashMap<String, Any>().apply {
            put("artists", getTopArtists(ctx, 6).joinToString("|"))
            put("moods", getTopMoods(3).joinToString("|"))
            put("primaryLang", getLanguageProfile(ctx).primaryLanguage)
            put("updatedAt", System.currentTimeMillis())
        }
        try {
            FirebaseDatabase.getInstance().getReference("novapulse_owner_taste").setValue(payload)
        } catch (_: Throwable) {}
    }

    @Volatile private var ownerPlaylistLiveAttached = false

    fun syncOwnerPlaylistFromCloud(ctx: Context) {
        val app = ctx.applicationContext
        try {
            val db = FirebaseDatabase.getInstance()
            val ref = db.getReference("novapulse_owner_playlist")
            try { ref.keepSynced(true) } catch (_: Throwable) {}
            if (!ownerPlaylistLiveAttached) {
                ownerPlaylistLiveAttached = true
                ref.addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val parsed = mutableListOf<OwnerSongEntry>()
                        for (ch in snapshot.children) {
                            val map = ch.value as? Map<*, *> ?: continue
                            val id = map["id"]?.toString()?.takeIf { it.isNotBlank() } ?: ch.key.orEmpty()
                            if (id.isNotBlank()) {
                                parsed.add(
                                    OwnerSongEntry(
                                        id = id,
                                        title = map["title"]?.toString() ?: "Untitled",
                                        artist = map["artist"]?.toString() ?: "Unknown",
                                        artworkUrl = map["artworkUrl"]?.toString() ?: "",
                                        language = map["language"]?.toString() ?: "Hindi",
                                        mood = map["mood"]?.toString() ?: "ROMANTIC",
                                        addedAt = (map["addedAt"] as? Number)?.toLong() ?: 0L,
                                        playCount = (map["playCount"] as? Number)?.toInt() ?: 1
                                    )
                                )
                            }
                        }
                        if (parsed.isNotEmpty()) {
                            val sorted = parsed.sortedByDescending { it.addedAt }.take(60)
                            ownerPlaylistCache = sorted
                            saveLocalOwnerPlaylist(app, sorted)
                            notifyUiChanged()
                        }
                    }
                    override fun onCancelled(error: DatabaseError) {}
                })
            }

            db.getReference("novapulse_owner_taste").addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val map = snapshot.value as? Map<*, *> ?: return
                    val arts = map["artists"]?.toString()?.split("|")?.filter { it.isNotBlank() }.orEmpty()
                    val mds = map["moods"]?.toString()?.split("|")?.filter { it.isNotBlank() }.orEmpty()
                    if (arts.isNotEmpty()) ownerTopArtists = arts
                    if (mds.isNotEmpty()) ownerTopMoods = mds
                }
                override fun onCancelled(error: DatabaseError) {}
            })
        } catch (_: Throwable) {}
    }

    fun extractAllArtistKeys(raw: String): List<String> {
        return raw.substringBefore(" • Room:")
            .split(",", "&", "feat.", "ft.", " x ")
            .map { it.trim().lowercase(Locale.ENGLISH).take(36) }
            .filter { it.length >= 2 && it != "local audio" && it != "jiosaavn stream" && it != "unknown" }
            .distinct()
    }

    fun getPrimaryDisplayArtist(raw: String): String {
        val parts = raw.substringBefore(" • Room:")
            .split(",", "&", "feat.", "ft.", " x ")
            .map { it.trim() }
            .filter { it.length >= 2 && !it.equals("Local Audio", true) && !it.equals("JioSaavn Stream", true) }
        if (parts.isEmpty()) return raw.trim()
        // Prefer lead vocalist over music director/composer (fixes "Pritam, Arijit Singh" -> "Arijit Singh"!)
        val vocalist = parts.firstOrNull { it.lowercase(Locale.ENGLISH) !in COMPOSER_FIRST_PREFIXES }
        return vocalist ?: parts.first()
    }

    private fun normalizeArtist(raw: String): String {
        return getPrimaryDisplayArtist(raw).lowercase(Locale.ENGLISH).take(32)
    }

    // ================= DOWNLOADED & LOCAL SONG OWN-PHOTO ENGINE =================

    private fun artMapPrefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(ART_MAP_PREFS, Context.MODE_PRIVATE)

    private fun artStorageDir(ctx: Context): File {
        val dir = File(ctx.applicationContext.filesDir, "novapulse_song_art")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun hydrateSavedArtMap(ctx: Context) {
        try {
            val all = artMapPrefs(ctx).all
            for ((k, v) in all) {
                val path = v as? String
                if (!path.isNullOrBlank()) savedArtPathByKey[k] = path
            }
        } catch (_: Throwable) {}
    }

    private fun normalizeSongArtKey(raw: String): String {
        return raw
            .replace(Regex("\\.(mp3|m4a|wav|flac|aac|ogg|opus)$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\(From .*?\\)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\[.*?]"), "")
            .replace(Regex("\\s*\\(feat\\..*?\\)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("[^A-Za-z0-9\\u0900-\\u097F]+"), " ")
            .trim()
            .lowercase(Locale.ENGLISH)
    }

    private fun candidateArtKeys(track: NovaTrack): List<String> {
        val out = ArrayList<String>(5)
        if (track.id.isNotBlank()) out.add("id:${track.id}")
        val normTitle = normalizeSongArtKey(track.title)
        val normArtist = normalizeSongArtKey(track.artist.split(",", "&").firstOrNull().orEmpty())
        if (normTitle.isNotBlank() && normArtist.isNotBlank()) out.add("ta:$normTitle|$normArtist")
        if (normTitle.isNotBlank()) out.add("t:$normTitle")
        // Downloaded MP3 filenames are often "Song Title - Artist Name.mp3"
        val dashIdx = track.title.indexOf(" - ")
        if (dashIdx > 2) {
            val beforeDash = normalizeSongArtKey(track.title.substring(0, dashIdx))
            if (beforeDash.length >= 2) out.add("t:$beforeDash")
        }
        val underIdx = track.title.indexOf("__")
        if (underIdx > 2) {
            val beforeUnder = normalizeSongArtKey(track.title.substring(0, underIdx))
            if (beforeUnder.length >= 2) out.add("t:$beforeUnder")
        }
        return out
    }

    private fun registerSavedArtFile(ctx: Context, track: NovaTrack, file: File) {
        if (!file.exists() || file.length() < 400L) return
        val path = file.absolutePath
        val ed = artMapPrefs(ctx).edit()
        for (k in candidateArtKeys(track)) {
            savedArtPathByKey[k] = path
            ed.putString(k, path)
        }
        ed.apply()
    }

    /**
     * 0ms synchronous check for a downloaded or previously extracted local song's OWN cover photo!
     */
    fun resolveSavedLocalArtFile(ctx: Context, track: NovaTrack): File? {
        if (savedArtPathByKey.isEmpty()) hydrateSavedArtMap(ctx)
        for (k in candidateArtKeys(track)) {
            val p = savedArtPathByKey[k]
            if (!p.isNullOrBlank()) {
                val f = File(p)
                if (f.exists() && f.length() > 400L) return f
            }
        }
        // Prefix/contains match for downloaded filenames like "Zaroor Aparshakti Khurana"
        val normTitle = normalizeSongArtKey(track.title)
        if (normTitle.length >= 4) {
            for ((k, p) in savedArtPathByKey) {
                if (k.startsWith("t:")) {
                    val storedTitle = k.removePrefix("t:")
                    if (storedTitle.length >= 4 && (normTitle.startsWith(storedTitle) || storedTitle.startsWith(normTitle))) {
                        val f = File(p)
                        if (f.exists() && f.length() > 400L) return f
                    }
                }
            }
        }
        return null
    }

    /**
     * Call when downloading a song so its exact HD cover photo is saved permanently offline!
     */
    fun saveTrackArtworkLocally(ctx: Context, track: NovaTrack, onSaved: ((File?) -> Unit)? = null) {
        val app = ctx.applicationContext
        artExec.execute {
            var savedFile: File? = null
            try {
                val normTitle = normalizeSongArtKey(track.title).ifBlank { track.id }
                val dest = File(artStorageDir(app), "dl_${safeKey(normTitle)}.jpg")
                if (dest.exists() && dest.length() > 800L) {
                    savedFile = dest
                } else {
                    val cached = try { NovaMusicEngine.getCachedArtPath(app, track) } catch (_: Throwable) { null }
                    if (!cached.isNullOrBlank() && File(cached).exists() && File(cached).length() > 500L) {
                        File(cached).copyTo(dest, overwrite = true)
                        savedFile = dest
                    } else if (!track.artworkUrl.isNullOrBlank() && track.artworkUrl!!.startsWith("http", true)) {
                        val bytes = downloadImageBytes(track.artworkUrl!!)
                        if (bytes != null && bytes.size > 500) {
                            FileOutputStream(dest).use { it.write(bytes) }
                            savedFile = dest
                        }
                    }
                }
                if (savedFile != null) {
                    registerSavedArtFile(app, track, savedFile!!)
                }
            } catch (_: Throwable) {}
            if (onSaved != null) {
                val finalF = savedFile
                mainHandler.post { onSaved(finalF) }
            }
        }
    }

    /**
     * Safely embeds ID3v2.3 APIC cover artwork into a freshly downloaded genuine MP3 in Music/NovaPulse
     * (Strict magic-byte check: NEVER touches M4A/MP4 containers so playback can never break!)
     */
    fun embedArtIntoDownloadedMp3IfSafe(ctx: Context, track: NovaTrack) {
        val app = ctx.applicationContext
        artExec.execute {
            try {
                val artFile = resolveSavedLocalArtFile(app, track) ?: run {
                    val bytes = track.artworkUrl?.takeIf { it.startsWith("http", true) }?.let { downloadImageBytes(it) }
                    if (bytes != null && bytes.size > 500) {
                        val dest = File(artStorageDir(app), "dl_${safeKey(normalizeSongArtKey(track.title).ifBlank { track.id })}.jpg")
                        FileOutputStream(dest).use { it.write(bytes) }
                        registerSavedArtFile(app, track, dest)
                        dest
                    } else null
                } ?: return@execute
                val jpgBytes = artFile.readBytes()
                if (jpgBytes.size < 500 || jpgBytes.size > 2_000_000) return@execute

                val audioUri = findLocalAudioUriInMediaStore(app, track, preferNovaPulseFolder = true) ?: return@execute
                val original = app.contentResolver.openInputStream(audioUri)?.use { it.readBytes() } ?: return@execute
                if (original.size < 4096) return@execute

                // STRICT MAGIC BYTE CHECK:
                // Skip MP4/M4A containers (bytes 4..7 == "ftyp") so we NEVER corrupt AAC streams!
                val isMp4 = original.size >= 8 &&
                    original[4].toInt() == 'f'.code && original[5].toInt() == 't'.code &&
                    original[6].toInt() == 'y'.code && original[7].toInt() == 'p'.code
                if (isMp4) return@execute

                val hasId3 = original[0].toInt() == 'I'.code && original[1].toInt() == 'D'.code && original[2].toInt() == '3'.code
                val isRawMp3 = (original[0].toInt() and 0xFF) == 0xFF && ((original[1].toInt() and 0xE0) == 0xE0)
                if (!hasId3 && !isRawMp3) return@execute

                // Strip existing ID3v2 header if present so we write a clean ID3v2.3 tag with Title + Artist + APIC
                var audioStart = 0
                if (hasId3 && original.size > 10) {
                    val tagSize = ((original[6].toInt() and 0x7F) shl 21) or
                        ((original[7].toInt() and 0x7F) shl 14) or
                        ((original[8].toInt() and 0x7F) shl 7) or
                        (original[9].toInt() and 0x7F)
                    if (10 + tagSize < original.size) audioStart = 10 + tagSize
                }

                val id3Tag = buildMinimalId3v23WithCover(track.title, track.artist, jpgBytes)
                app.contentResolver.openOutputStream(audioUri, "wt")?.use { out ->
                    out.write(id3Tag)
                    out.write(original, audioStart, original.size - audioStart)
                }
            } catch (_: Throwable) {}
        }
    }

    private fun buildMinimalId3v23WithCover(title: String, artist: String, jpgBytes: ByteArray): ByteArray {
        fun intBE(v: Int): ByteArray = byteArrayOf(
            ((v ushr 24) and 0xFF).toByte(),
            ((v ushr 16) and 0xFF).toByte(),
            ((v ushr 8) and 0xFF).toByte(),
            (v and 0xFF).toByte()
        )
        fun textFrame(id: String, value: String): ByteArray {
            val payload = ByteArrayOutputStream().apply {
                write(0x03) // UTF-8
                write(value.toByteArray(Charsets.UTF_8))
            }.toByteArray()
            return ByteArrayOutputStream().apply {
                write(id.toByteArray(Charsets.US_ASCII))
                write(intBE(payload.size))
                write(byteArrayOf(0, 0))
                write(payload)
            }.toByteArray()
        }
        val apicPayload = ByteArrayOutputStream().apply {
            write(0x00) // ISO-8859-1
            write("image/jpeg".toByteArray(Charsets.US_ASCII))
            write(0x00)
            write(0x03) // Front Cover
            write(0x00) // Empty description
            write(jpgBytes)
        }.toByteArray()
        val apicFrame = ByteArrayOutputStream().apply {
            write("APIC".toByteArray(Charsets.US_ASCII))
            write(intBE(apicPayload.size))
            write(byteArrayOf(0, 0))
            write(apicPayload)
        }.toByteArray()

        val frames = ByteArrayOutputStream().apply {
            write(textFrame("TIT2", title.take(120)))
            write(textFrame("TPE1", artist.take(120)))
            write(apicFrame)
        }.toByteArray()

        val s = frames.size
        val syncSafe = byteArrayOf(
            ((s ushr 21) and 0x7F).toByte(),
            ((s ushr 14) and 0x7F).toByte(),
            ((s ushr 7) and 0x7F).toByte(),
            (s and 0x7F).toByte()
        )
        return ByteArrayOutputStream().apply {
            write("ID3".toByteArray(Charsets.US_ASCII))
            write(byteArrayOf(0x03, 0x00, 0x00)) // ID3v2.3.0
            write(syncSafe)
            write(frames)
        }.toByteArray()
    }

    /**
     * Asynchronously resolves a local/downloaded song's OWN cover photo:
     * 1) Saved Download Art Cache -> 2) Embedded MP3 ID3/MediaStore Art -> 3) Recent/Liked Match -> 4) 1-Time Online Cover Match (cached permanently!)
     */
    fun resolveLocalTrackArtAsync(ctx: Context, track: NovaTrack, onFound: (File) -> Unit) {
        val app = ctx.applicationContext
        val syncHit = resolveSavedLocalArtFile(app, track)
        if (syncHit != null) {
            mainHandler.post { onFound(syncHit) }
            return
        }
        val attemptKey = track.id.ifBlank { normalizeSongArtKey(track.title) }
        if (!artLookupAttempted.add(attemptKey)) return

        artExec.execute {
            try {
                // 1. Try native MediaStore thumbnail / MediaMetadataRetriever embedded picture
                val audioUri = findLocalAudioUriInMediaStore(app, track, preferNovaPulseFolder = false)
                if (audioUri != null) {
                    val extracted = extractEmbeddedArtToFile(app, audioUri, track)
                    if (extracted != null) {
                        registerSavedArtFile(app, track, extracted)
                        mainHandler.post { onFound(extracted) }
                        return@execute
                    }
                }

                // 2. Match against persisted Recent / Liked tracks (has online artworkUrl!)
                val normTitle = normalizeSongArtKey(track.title)
                val dashTitle = track.title.substringBefore(" - ").let { normalizeSongArtKey(it) }
                val prefsMgr = PrefsManager(app)
                val historyMatch = (prefsMgr.getRecentTracks() + prefsMgr.getLikedTracks()).firstOrNull { cand ->
                    !cand.artworkUrl.isNullOrBlank() && cand.artworkUrl!!.startsWith("http", true) && (
                        normalizeSongArtKey(cand.title) == normTitle ||
                            (dashTitle.length >= 3 && normalizeSongArtKey(cand.title) == dashTitle)
                        )
                }
                if (historyMatch != null && !historyMatch.artworkUrl.isNullOrBlank()) {
                    val bytes = downloadImageBytes(historyMatch.artworkUrl!!)
                    if (bytes != null && bytes.size > 500) {
                        val dest = File(artStorageDir(app), "loc_${safeKey(normTitle.ifBlank { track.id })}.jpg")
                        FileOutputStream(dest).use { it.write(bytes) }
                        registerSavedArtFile(app, track, dest)
                        mainHandler.post { onFound(dest) }
                        return@execute
                    }
                }

                // 3. 1-time background cover match from JioSaavn (for older downloaded songs without embedded cover!)
                val cleanQ = track.title
                    .replace(Regex("\\.(mp3|m4a|wav|flac|aac|ogg)$", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("\\(From .*?\\)", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("\\[.*?]"), "")
                    .replace("_", " ")
                    .trim()
                val artHint = track.artist.takeIf { it.isNotBlank() && !it.equals("<unknown>", true) && !it.equals("unknown", true) }.orEmpty()
                val query = "$cleanQ $artHint".trim()
                if (query.length >= 2) {
                    NovaMusicEngine.searchOnlineJioSaavnPaged(app, query, 1) { results ->
                        val best = results.firstOrNull { !it.artworkUrl.isNullOrBlank() && normalizeSongArtKey(it.title) == normTitle }
                            ?: results.firstOrNull { !it.artworkUrl.isNullOrBlank() }
                        val url = best?.artworkUrl
                        if (!url.isNullOrBlank() && url.startsWith("http", true)) {
                            artExec.execute {
                                val bytes = downloadImageBytes(url)
                                if (bytes != null && bytes.size > 500) {
                                    val dest = File(artStorageDir(app), "loc_${safeKey(normTitle.ifBlank { track.id })}.jpg")
                                    try {
                                        FileOutputStream(dest).use { it.write(bytes) }
                                        registerSavedArtFile(app, track, dest)
                                        mainHandler.post { onFound(dest) }
                                    } catch (_: Throwable) {}
                                }
                            }
                        }
                    }
                }
            } catch (_: Throwable) {}
        }
    }

    private fun findLocalAudioUriInMediaStore(ctx: Context, track: NovaTrack, preferNovaPulseFolder: Boolean): Uri? {
        try {
            // Fast path: if track.id itself is a numeric MediaStore Audio ID or "local_12345"
            val digitsOnly = track.id.removePrefix("local_").removePrefix("audio_")
            if (digitsOnly.isNotBlank() && digitsOnly.all { it.isDigit() }) {
                return ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, digitsOnly.toLong())
            }
            val normTarget = normalizeSongArtKey(track.title)
            if (normTarget.length < 2) return null
            val proj = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.DISPLAY_NAME
            )
            val sort = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            ctx.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, proj, null, null, sort)?.use { c ->
                val idCol = c.getColumnIndex(MediaStore.Audio.Media._ID)
                val tCol = c.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val dCol = c.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                var checked = 0
                while (c.moveToNext() && checked < 250) {
                    checked++
                    val id = if (idCol >= 0) c.getLong(idCol) else continue
                    val t = if (tCol >= 0) c.getString(tCol).orEmpty() else ""
                    val dn = if (dCol >= 0) c.getString(dCol).orEmpty() else ""
                    val nt = normalizeSongArtKey(t)
                    val nd = normalizeSongArtKey(dn)
                    if (nt == normTarget || nd == normTarget ||
                        (normTarget.length >= 4 && (nd.startsWith(normTarget) || nt.startsWith(normTarget)))
                    ) {
                        return ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    }
                }
            }
        } catch (_: Throwable) {}
        return null
    }

    private fun extractEmbeddedArtToFile(ctx: Context, audioUri: Uri, track: NovaTrack): File? {
        val normTitle = normalizeSongArtKey(track.title).ifBlank { track.id }
        val dest = File(artStorageDir(ctx), "emb_${safeKey(normTitle)}.jpg")
        if (dest.exists() && dest.length() > 500L) return dest

        // Method A: MediaMetadataRetriever embedded ID3 picture
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(ctx, audioUri)
            val pic = mmr.embeddedPicture
            if (pic != null && pic.size > 400) {
                FileOutputStream(dest).use { it.write(pic) }
                return dest
            }
        } catch (_: Throwable) {
        } finally {
            try { mmr.release() } catch (_: Throwable) {}
        }

        // Method B: Android 10+ native ContentResolver.loadThumbnail (fast album-art provider!)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val bmp = ctx.contentResolver.loadThumbnail(audioUri, Size(320, 320), null)
                if (bmp != null) {
                    FileOutputStream(dest).use { out ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    }
                    bmp.recycle()
                    if (dest.exists() && dest.length() > 400L) return dest
                }
            } catch (_: Throwable) {}
        }
        return null
    }

    private fun downloadImageBytes(urlStr: String): ByteArray? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 5000; readTimeout = 5000
                setRequestProperty("User-Agent", "NovaPulseMusic/11.0")
            }
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.use { it.readBytes() }
        } catch (_: Throwable) {
            null
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    // ================= CUSTOM PLAYLISTS & CLOUD PLAYLIST SHARE SYSTEM =================

    private fun userPlaylistsPrefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(USER_PLAYLISTS_PREFS, Context.MODE_PRIVATE)

    fun getUserPlaylists(ctx: Context): List<UserPlaylist> {
        val raw = userPlaylistsPrefs(ctx).getString("playlists_json", "[]") ?: "[]"
        val out = mutableListOf<UserPlaylist>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                if (id.isBlank()) continue
                val tArr = o.optJSONArray("tracks") ?: JSONArray()
                val tracks = mutableListOf<NovaTrack>()
                for (j in 0 until tArr.length()) {
                    val to = tArr.optJSONObject(j) ?: continue
                    val tid = to.optString("id").trim()
                    if (tid.isBlank()) continue
                    tracks.add(
                        NovaTrack(
                            id = tid,
                            title = to.optString("title", "Untitled"),
                            artist = to.optString("artist", "Unknown"),
                            streamUrl = to.optString("streamUrl", ""),
                            artworkUrl = to.optString("artworkUrl", "").takeIf { it.isNotBlank() },
                            isLocal = to.optBoolean("isLocal", false),
                            durationMs = to.optLong("durationMs", 0L)
                        )
                    )
                }
                val upd = o.optLong("updatedAt", 0L)
                val crt = o.optLong("createdAt", upd).let { if (it > 0L) it else upd }
                out.add(
                    UserPlaylist(
                        id = id,
                        name = o.optString("name", "My Playlist"),
                        shareCode = o.optString("shareCode", ""),
                        createdBy = o.optString("createdBy", "You"),
                        tracks = tracks,
                        updatedAt = upd,
                        createdAt = crt
                    )
                )
            }
        } catch (_: Throwable) {}
        return out.sortedByDescending { it.updatedAt }
    }

    private fun computePlaylistContentSig(title: String, tracks: List<NovaTrack>): String {
        val ids = tracks.filterNot { it.isLocal }.take(60).joinToString(",") { it.id }
        return "${title.trim().lowercase(Locale.ENGLISH)}|$ids"
    }

    private fun saveUserPlaylists(ctx: Context, list: List<UserPlaylist>, pushToCloud: Boolean = true) {
        val arr = JSONArray()
        for (pl in list.take(30)) {
            val tArr = JSONArray()
            for (t in pl.tracks.take(80)) {
                tArr.put(JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("streamUrl", t.streamUrl)
                    put("artworkUrl", t.artworkUrl ?: "")
                    put("isLocal", t.isLocal)
                    put("durationMs", t.durationMs)
                })
            }
            arr.put(JSONObject().apply {
                put("id", pl.id)
                put("name", pl.name)
                put("shareCode", pl.shareCode)
                put("createdBy", pl.createdBy)
                put("tracks", tArr)
                put("updatedAt", pl.updatedAt)
                put("createdAt", if (pl.createdAt > 0L) pl.createdAt else pl.updatedAt)
            })
        }
        userPlaylistsPrefs(ctx).edit().putString("playlists_json", arr.toString()).apply()
        if (pushToCloud) scheduleUserPlaylistsCloudPush(ctx)
    }

    private fun scheduleUserPlaylistsCloudPush(ctx: Context) {
        val uid = NovaCloudHub.getCurrentUser()?.uid ?: return
        if (uid.isBlank()) return
        val app = ctx.applicationContext
        playlistsCloudPushRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable { pushUserPlaylistsToCloudNow(app, uid) }
        playlistsCloudPushRunnable = r
        mainHandler.postDelayed(r, 1400L)
    }

    private fun pushUserPlaylistsToCloudNow(ctx: Context, uid: String) {
        val snap = getUserPlaylists(ctx).take(30)
        val app = ctx.applicationContext
        ioExec.execute {
            try {
                val plMaps = ArrayList<HashMap<String, Any>>()
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val sharedRef = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_shared_playlists")
                val spEd = userPlaylistsPrefs(app).edit()

                for (pl in snap) {
                    val tList = ArrayList<HashMap<String, Any>>()
                    val onlineTracks = pl.tracks.filterNot { it.isLocal }.take(60)
                    for (t in onlineTracks) {
                        tList.add(HashMap<String, Any>().apply {
                            put("id", t.id)
                            put("title", t.title)
                            put("artist", t.artist)
                            put("streamUrl", t.streamUrl)
                            put("artworkUrl", t.artworkUrl ?: "")
                            put("durationMs", t.durationMs)
                        })
                    }
                    val code = pl.shareCode.trim().uppercase(Locale.ENGLISH).takeIf { it.length >= 6 } ?: generatePlaylistShareCode()
                    val plObj = HashMap<String, Any>().apply {
                        put("id", pl.id)
                        put("name", pl.name)
                        put("shareCode", code)
                        put("createdBy", pl.createdBy)
                        put("updatedAt", pl.updatedAt)
                        put("createdAt", if (pl.createdAt > 0L) pl.createdAt else pl.updatedAt)
                        put("tracks", tList)
                    }
                    plMaps.add(plObj)

                    // Keep shared link node synced ONLY if content actually changed (zero duplicate uploads on share!)
                    if (onlineTracks.isNotEmpty()) {
                        val sig = computePlaylistContentSig(pl.name, onlineTracks)
                        val prevSig = userPlaylistsPrefs(app).getString("shared_sig_$code", "")
                        if (sig != prevSig) {
                            val sharePayload = HashMap<String, Any>().apply {
                                put("code", code)
                                put("name", pl.name)
                                put("createdBy", pl.createdBy)
                                put("updatedAt", pl.updatedAt)
                                put("tracks", tList)
                            }
                            val sChild = sharedRef.javaClass.getMethod("child", String::class.java).invoke(sharedRef, safeKey(code))
                            sChild.javaClass.getMethod("setValue", Any::class.java).invoke(sChild, sharePayload)
                            spEd.putString("shared_sig_$code", sig)
                        }
                    }
                }
                spEd.apply()

                val uRef = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_user_playlists")
                val uChild = uRef.javaClass.getMethod("child", String::class.java).invoke(uRef, safeKey(uid))
                val rootPayload = HashMap<String, Any>().apply {
                    put("playlists", plMaps)
                    put("updatedAt", System.currentTimeMillis())
                }
                uChild.javaClass.getMethod("setValue", Any::class.java).invoke(uChild, rootPayload)
            } catch (_: Throwable) {}
        }
    }

    fun syncUserPlaylistsFromCloud(ctx: Context, force: Boolean = false) {
        val uid = NovaCloudHub.getCurrentUser()?.uid ?: return
        if (uid.isBlank()) return
        if (!force && userPlaylistsCloudSyncedUid == uid) return
        userPlaylistsCloudSyncedUid = uid
        val app = ctx.applicationContext

        ioExec.execute {
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_user_playlists")
                val child = ref.javaClass.getMethod("child", String::class.java).invoke(ref, safeKey(uid))
                val listenerCls = Class.forName("com.google.firebase.database.ValueEventListener")
                val proxy = Proxy.newProxyInstance(listenerCls.classLoader, arrayOf(listenerCls), InvocationHandler { _, m, args ->
                    if (m.name == "onDataChange" && args != null && args.isNotEmpty()) {
                        try {
                            val map = args[0].javaClass.getMethod("getValue").invoke(args[0]) as? Map<*, *>
                            val rawList = map?.get("playlists") as? List<*>
                            val localById = getUserPlaylists(app).associateBy { it.id }.toMutableMap()
                            var changed = false
                            val spEd = userPlaylistsPrefs(app).edit()

                            rawList?.forEach { el ->
                                val pm = el as? Map<*, *> ?: return@forEach
                                val pid = pm["id"]?.toString()?.trim().orEmpty()
                                if (pid.isBlank()) return@forEach
                                val name = pm["name"]?.toString()?.takeIf { it.isNotBlank() } ?: "My Playlist"
                                val code = pm["shareCode"]?.toString()?.trim()?.uppercase(Locale.ENGLISH).orEmpty()
                                    .ifBlank { generatePlaylistShareCode() }
                                val by = pm["createdBy"]?.toString()?.takeIf { it.isNotBlank() } ?: "You"
                                val upd = (pm["updatedAt"] as? Number)?.toLong() ?: 0L
                                val crt = (pm["createdAt"] as? Number)?.toLong() ?: upd
                                val rawTracks = pm["tracks"] as? List<*>
                                val parsedTracks = mutableListOf<NovaTrack>()
                                rawTracks?.forEach { tel ->
                                    val tm = tel as? Map<*, *> ?: return@forEach
                                    val tid = tm["id"]?.toString()?.trim().orEmpty()
                                    if (tid.isNotBlank()) {
                                        parsedTracks.add(
                                            NovaTrack(
                                                id = tid,
                                                title = tm["title"]?.toString() ?: "Untitled",
                                                artist = tm["artist"]?.toString() ?: "Unknown",
                                                streamUrl = tm["streamUrl"]?.toString() ?: "",
                                                artworkUrl = tm["artworkUrl"]?.toString()?.takeIf { it.isNotBlank() },
                                                isLocal = false,
                                                durationMs = (tm["durationMs"] as? Number)?.toLong() ?: 0L
                                            )
                                        )
                                    }
                                }
                                val cloudPl = UserPlaylist(pid, name, code, by, parsedTracks, upd, crt)
                                val existingLocal = localById[pid]
                                if (existingLocal == null || upd > existingLocal.updatedAt) {
                                    localById[pid] = cloudPl
                                    if (parsedTracks.isNotEmpty()) {
                                        spEd.putString("shared_sig_$code", computePlaylistContentSig(name, parsedTracks))
                                    }
                                    changed = true
                                }
                            }
                            spEd.apply()
                            if (changed) {
                                saveUserPlaylists(app, localById.values.sortedByDescending { it.updatedAt }, pushToCloud = false)
                                notifyUiChanged()
                            } else if (rawList.isNullOrEmpty() && localById.isNotEmpty()) {
                                // First-time cloud backup of existing local playlists
                                pushUserPlaylistsToCloudNow(app, uid)
                            }
                        } catch (_: Throwable) {}
                    }
                    null
                })
                child.javaClass.getMethod("addListenerForSingleValueEvent", listenerCls).invoke(child, proxy)
            } catch (_: Throwable) {}
        }
    }

    private fun generatePlaylistShareCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rnd = java.util.Random()
        return "PL" + (1..6).map { chars[rnd.nextInt(chars.length)] }.joinToString("")
    }

    fun createUserPlaylist(ctx: Context, rawName: String, initialTracks: List<NovaTrack> = emptyList()): UserPlaylist {
        val name = rawName.trim().take(42).ifBlank { "My Playlist" }
        val creator = try { WidgetRefreshHelper.resolveFullUserName(ctx, PrefsManager(ctx)) } catch (_: Throwable) { "You" }
        val pl = UserPlaylist(
            id = "upl_${System.currentTimeMillis().toString(36)}",
            name = name,
            shareCode = generatePlaylistShareCode(),
            createdBy = creator,
            tracks = initialTracks.distinctBy { it.id },
            updatedAt = System.currentTimeMillis()
        )
        val cur = getUserPlaylists(ctx).toMutableList()
        cur.add(0, pl)
        saveUserPlaylists(ctx, cur)
        notifyUiChanged()
        return pl
    }

    fun renameUserPlaylist(ctx: Context, playlistId: String, rawName: String) {
        val clean = rawName.trim().take(42)
        if (clean.isBlank()) return
        val cur = getUserPlaylists(ctx).toMutableList()
        val idx = cur.indexOfFirst { it.id == playlistId }
        if (idx < 0) return
        cur[idx] = cur[idx].copy(name = clean, updatedAt = System.currentTimeMillis())
        saveUserPlaylists(ctx, cur)
        notifyUiChanged()
    }

    fun deleteUserPlaylist(ctx: Context, playlistId: String) {
        val updated = getUserPlaylists(ctx).filterNot { it.id == playlistId }
        saveUserPlaylists(ctx, updated)
        notifyUiChanged()
    }

    fun addTrackToUserPlaylist(ctx: Context, playlistId: String, track: NovaTrack): Boolean {
        val cur = getUserPlaylists(ctx).toMutableList()
        val idx = cur.indexOfFirst { it.id == playlistId }
        if (idx < 0) return false
        val pl = cur[idx]
        if (pl.tracks.any { it.id == track.id }) return false
        cur[idx] = pl.copy(tracks = listOf(track) + pl.tracks, updatedAt = System.currentTimeMillis())
        saveUserPlaylists(ctx, cur)
        notifyUiChanged()
        return true
    }

    fun removeTrackFromUserPlaylist(ctx: Context, playlistId: String, trackId: String) {
        val cur = getUserPlaylists(ctx).toMutableList()
        val idx = cur.indexOfFirst { it.id == playlistId }
        if (idx < 0) return
        val pl = cur[idx]
        cur[idx] = pl.copy(tracks = pl.tracks.filterNot { it.id == trackId }, updatedAt = System.currentTimeMillis())
        saveUserPlaylists(ctx, cur)
        notifyUiChanged()
    }

    fun sharePlaylistToCloud(
        ctx: Context,
        title: String,
        tracks: List<NovaTrack>,
        existingCode: String = "",
        onDone: (String, String) -> Unit
    ) {
        val onlineTracks = tracks.filterNot { it.isLocal }.take(60)
        val cleanTitle = title.trim().ifBlank { "Shared Playlist" }
        val code = existingCode.trim().uppercase(Locale.ENGLISH).takeIf { it.length >= 6 } ?: generatePlaylistShareCode()
        val creator = try { WidgetRefreshHelper.resolveFullUserName(ctx, PrefsManager(ctx)) } catch (_: Throwable) { "NovaMusic User" }
        val shareUrl = "https://getnovapulse.vercel.app/?playlist=$code"
        val curSig = computePlaylistContentSig(cleanTitle, onlineTracks)
        val cachedSig = userPlaylistsPrefs(ctx).getString("shared_sig_$code", "")

        // ZERO redundant cloud re-upload! Already synced to Firebase with identical content -> return link instantly!
        if (existingCode.trim().length >= 6 && curSig == cachedSig && onlineTracks.isNotEmpty()) {
            mainHandler.post { onDone(code, shareUrl) }
            return
        }

        val app = ctx.applicationContext
        ioExec.execute {
            try {
                val trackMaps = ArrayList<HashMap<String, Any>>()
                for (t in onlineTracks) {
                    trackMaps.add(HashMap<String, Any>().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("artist", t.artist)
                        put("streamUrl", t.streamUrl)
                        put("artworkUrl", t.artworkUrl ?: "")
                        put("durationMs", t.durationMs)
                    })
                }
                val payload = HashMap<String, Any>().apply {
                    put("code", code)
                    put("name", cleanTitle)
                    put("createdBy", creator)
                    put("updatedAt", System.currentTimeMillis())
                    put("tracks", trackMaps)
                }
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_shared_playlists")
                val child = ref.javaClass.getMethod("child", String::class.java).invoke(ref, safeKey(code))
                child.javaClass.getMethod("setValue", Any::class.java).invoke(child, payload)
                userPlaylistsPrefs(app).edit().putString("shared_sig_$code", curSig).apply()
            } catch (_: Throwable) {}
            mainHandler.post { onDone(code, shareUrl) }
        }
    }

    fun extractPlaylistCode(rawInput: String): String {
        val trimmed = rawInput.trim()
        try {
            val u = Uri.parse(trimmed)
            val qp = u.getQueryParameter("playlist") ?: u.getQueryParameter("id")
            if (!qp.isNullOrBlank()) return qp.trim().uppercase(Locale.ENGLISH)
        } catch (_: Throwable) {}
        return trimmed.replace(Regex("[^A-Za-z0-9]"), "").uppercase(Locale.ENGLISH)
    }

    fun importSharedPlaylistByCode(
        ctx: Context,
        rawInput: String,
        onDone: (UserPlaylist?, String) -> Unit
    ) {
        val code = extractPlaylistCode(rawInput)
        if (code.length < 5) {
            onDone(null, "Enter a valid Playlist Share Code or Link")
            return
        }
        ioExec.execute {
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_shared_playlists")
                val child = ref.javaClass.getMethod("child", String::class.java).invoke(ref, safeKey(code))
                val listenerCls = Class.forName("com.google.firebase.database.ValueEventListener")
                val proxy = Proxy.newProxyInstance(listenerCls.classLoader, arrayOf(listenerCls), InvocationHandler { _, m, args ->
                    if (m.name == "onDataChange" && args != null && args.isNotEmpty()) {
                        try {
                            val map = args[0].javaClass.getMethod("getValue").invoke(args[0]) as? Map<*, *>
                            if (map == null) {
                                mainHandler.post { onDone(null, "No playlist found for code $code") }
                                return@InvocationHandler null
                            }
                            val name = map["name"]?.toString()?.takeIf { it.isNotBlank() } ?: "Shared Playlist"
                            val by = map["createdBy"]?.toString()?.takeIf { it.isNotBlank() } ?: "Friend"
                            val rawTracks = map["tracks"] as? List<*>
                            val parsed = mutableListOf<NovaTrack>()
                            rawTracks?.forEach { el ->
                                val tm = el as? Map<*, *> ?: return@forEach
                                val tid = tm["id"]?.toString().orEmpty()
                                if (tid.isNotBlank()) {
                                    parsed.add(
                                        NovaTrack(
                                            id = tid,
                                            title = tm["title"]?.toString() ?: "Untitled",
                                            artist = tm["artist"]?.toString() ?: "Unknown",
                                            streamUrl = tm["streamUrl"]?.toString() ?: "",
                                            artworkUrl = tm["artworkUrl"]?.toString()?.takeIf { it.isNotBlank() },
                                            isLocal = false,
                                            durationMs = (tm["durationMs"] as? Number)?.toLong() ?: 0L
                                        )
                                    )
                                }
                            }
                            if (parsed.isEmpty()) {
                                mainHandler.post { onDone(null, "Playlist is empty") }
                                return@InvocationHandler null
                            }
                            val imported = UserPlaylist(
                                id = "imp_${safeKey(code)}",
                                name = "$name ($by)",
                                shareCode = code,
                                createdBy = by,
                                tracks = parsed,
                                updatedAt = System.currentTimeMillis()
                            )
                            val cur = getUserPlaylists(ctx).filterNot { it.id == imported.id }.toMutableList()
                            cur.add(0, imported)
                            saveUserPlaylists(ctx, cur)
                            notifyUiChanged()
                            mainHandler.post { onDone(imported, "Imported \"$name\" (${parsed.size} songs)!") }
                        } catch (_: Throwable) {
                            mainHandler.post { onDone(null, "Failed to parse shared playlist") }
                        }
                    }
                    null
                })
                child.javaClass.getMethod("addListenerForSingleValueEvent", listenerCls).invoke(child, proxy)
            } catch (_: Throwable) {
                mainHandler.post { onDone(null, "Could not fetch playlist right now") }
            }
        }
    }
}
