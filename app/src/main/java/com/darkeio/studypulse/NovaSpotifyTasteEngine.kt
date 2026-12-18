package com.darkeio.studypulse

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

/**
 * NovaSpotifyTasteEngine v3.0 — Real Live Trending Charts + Vibe-Match + Anti-No-Budget Quality Engine (0% Lag)
 * - Fetches LIVE Official Trending Charts (Apple Music / iTunes India Top 100 + Global Top 50 + JioSaavn Launch Trending)
 * - Strict Anti-No-Budget & Anti-Spam Filter (blocks fake "Viral Songs 2026" compilations, amateur covers, slowed/reverb, regional dubs)
 * - Fixes Kannada/Malayalam/Tamil/Telugu bleed even when pan-India singers (Sonu Nigam / Shreya Ghoshal) are credited
 * - 40%+ Positive Taste Boost (Artist + Mood + Language) & 2-3% Early-Skip Penalty (14-Day Block)
 * - 80%+ Owner Auto-Add to Cloud-Synced "Owner Playlist" + Cold-Start Mirroring for new users
 * - Adaptive Multi-Language Engine: 1st Language (default Hindi) + Auto-Learned 2nd Language (95/5 -> 60/40 max cap)
 * - Editable Priority Queue + Spotify Search History + Real Async Lyrics (lrclib.net)
 */
object NovaSpotifyTasteEngine {

    private const val PREFS_NAME = "novapulse_spotify_taste_v1"
    private const val OWNER_CACHE_PREFS = "novapulse_owner_playlist_v1"
    private const val SEARCH_HIST_PREFS = "novapulse_spotify_search_hist_v1"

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
        val artworkUrl: String,
        val isSong: Boolean,
        val trackId: String,
        val timestamp: Long
    )

    private data class ChartSeed(
        val title: String,
        val artist: String,
        val language: String,
        val mood: String,
        val chartRank: Int,
        val isLiveChart: Boolean
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExec = Executors.newSingleThreadExecutor()
    private val chartExec = Executors.newFixedThreadPool(2)
    private val lyricsExec = Executors.newSingleThreadExecutor()

    private var initialized = false
    private var appCtx: Context? = null

    // In-memory hot caches (ZERO JSON parsing on Main Thread -> 0% Lag!)
    private val artistScoresMem = ConcurrentHashMap<String, Double>()
    private val moodScoresMem = ConcurrentHashMap<String, Double>()
    private val trackScoresMem = ConcurrentHashMap<String, Double>()
    private val blockedTracksMem = ConcurrentHashMap<String, Long>()
    private val langCountsMem = ConcurrentHashMap<String, Int>()
    private val sessionMoodsMem = ArrayList<String>()
    private val lyricsCache = ConcurrentHashMap<String, String>()

    // Live Verified Trending Chart Pool + Resolved Track Cache
    private val liveChartSeeds = CopyOnWriteArrayList<ChartSeed>()
    private val resolvedBySeedKey = ConcurrentHashMap<String, NovaTrack>()
    @Volatile private var lastChartFetchMs = 0L
    @Volatile private var isFetchingCharts = false

    @Volatile private var cachedPrimaryLang = "Hindi"
    @Volatile private var cachedSecondaryLang = ""
    @Volatile private var cachedSecondaryPct = 0
    @Volatile private var cachedLangChosen = false
    @Volatile private var cachedManualMood = ""
    @Volatile private var cachedQualifiedListens = 0

    // Live Playback Session Tracker (0% CPU when paused)
    private var trackedTrack: NovaTrack? = null
    private var trackedMaxRatio: Float = 0f
    private var trackedMaxPosMs: Long = 0L
    private var trackedPositiveDone = false
    private var trackedDeepDone = false
    private var trackedOwnerDone = false
    private var autoAdvancingNow = false

    // Priority User Manual Queue + Smart Tail Pool
    private val manualQueue = ArrayList<NovaTrack>()
    private val smartPool = ArrayList<NovaTrack>()
    private val resolvedTrackCache = ConcurrentHashMap<String, NovaTrack>()

    @Volatile private var ownerPlaylistCache: List<OwnerSongEntry> = emptyList()
    @Volatile private var ownerTopMoods: List<String> = listOf("ROMANTIC", "CHILL_LOFI", "SAD_MELODY")
    @Volatile private var ownerTopArtists: List<String> = emptyList()
    @Volatile private var isRefillingSmartPool = false

    private val uiListeners = LinkedHashSet<() -> Unit>()

    // Hard-blocked Poetry, Podcast, No-Budget Covers, Slowed/Reverb & Fake Compilation Spam
    private val JUNK_AND_NO_BUDGET_KEYWORDS = listOf(
        "poetry", "poet", "shayari", "shayri", "kavita", "nazm", "ghazal recitation",
        "podcast", "episode", "ep.", "ep ", "speech", "motivational", "dialogue",
        "monologue", "story", "audiobook", "ringtone", "whatsapp status", "status video",
        "comedy", "standup", "interview", "news", "aarti", "chalisa", "mantra", "bhajan",
        "karaoke", "8d audio", "8d song", "mashup", "non stop", "lofi flip", "lofi mix",
        "slowed", "reverb", "sped up", "speed up", "tiktok", "dj remix", "dj mix",
        "viral songs 202", "trending songs 202", "top hits 202", "cover version",
        "tribute", "instrumental", "ring tone", "unplugged cover", "acoustic cover",
        "lo-fi remix", "bass boosted", "nightcore", "chipmunk", "remix by", "reprise cover"
    )

    // Regional Non-Hindi Detectors (CHECKED FIRST so Kannada/Malayalam/Tamil/Telugu songs sung by Sonu/Shreya NEVER leak into Hindi!)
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
        "javed ali", "shafqat amanat", "ankit tiwari", "arjit", "siddharth amit bhavsar",
        "badshah", "yo yo honey singh", "honey singh", "mc stan", "paradox", "hanumankind"
    )

    private val ENGLISH_ARTISTS = listOf(
        "the weeknd", "weeknd", "billie eilish", "taylor swift", "ed sheeran", "drake",
        "justin bieber", "dua lipa", "alan walker", "charlie puth", "shawn mendes",
        "ariana grande", "bruno mars", "coldplay", "imagine dragons", "eminem", "travis scott",
        "post malone", "lana del rey", "arctic monkeys", "cigarettes after sex", "jvke",
        "harry styles", "olivia rodrigo", "sabrina carpenter", "sza", "kendrick", "future",
        "maroon 5", "chainsmokers", "avicii", "marshmello", "calvin harris", "adele", "zayn",
        "lady gaga", "gracie abrams", "chappell roan", "benson boone", "teddy swims", "rose"
    )

    // Curated High-Budget Platinum Blockbuster Vault (ZERO low-budget tracks! Instant backup while live charts warm up)
    private val PLATINUM_VAULT: List<ChartSeed> = listOf(
        // Hindi — Romantic
        ChartSeed("Tum Hi Ho", "Arijit Singh", "Hindi", "ROMANTIC", 1, false),
        ChartSeed("Kesariya", "Arijit Singh Pritam", "Hindi", "ROMANTIC", 2, false),
        ChartSeed("Apna Bana Le", "Arijit Singh Sachin-Jigar", "Hindi", "ROMANTIC", 3, false),
        ChartSeed("Raataan Lambiyan", "Jubin Nautiyal Asees Kaur", "Hindi", "ROMANTIC", 4, false),
        ChartSeed("Pehle Bhi Main", "Vishal Mishra", "Hindi", "ROMANTIC", 5, false),
        ChartSeed("Satranga", "Arijit Singh", "Hindi", "ROMANTIC", 6, false),
        ChartSeed("Sajni", "Arijit Singh Ram Sampath", "Hindi", "ROMANTIC", 7, false),
        ChartSeed("Chaleya", "Arijit Singh Shilpa Rao", "Hindi", "ROMANTIC", 8, false),
        ChartSeed("O Maahi", "Arijit Singh Pritam", "Hindi", "ROMANTIC", 9, false),
        ChartSeed("Ve Kamleya", "Arijit Singh Shreya Ghoshal", "Hindi", "ROMANTIC", 10, false),
        ChartSeed("Heeriye", "Arijit Singh Jasleen Royal", "Hindi", "ROMANTIC", 11, false),
        ChartSeed("Tere Vaaste", "Varun Jain Sachin-Jigar", "Hindi", "ROMANTIC", 12, false),
        ChartSeed("Tum Se Hi", "Mohit Chauhan Pritam", "Hindi", "ROMANTIC", 13, false),
        ChartSeed("Tera Ban Jaunga", "Akhil Sachdeva Tulsi Kumar", "Hindi", "ROMANTIC", 14, false),
        ChartSeed("Shayad", "Arijit Singh Pritam", "Hindi", "ROMANTIC", 15, false),
        ChartSeed("Dekha Hazaro Dafaa", "Arijit Singh Palak Muchhal", "Hindi", "ROMANTIC", 16, false),
        ChartSeed("Zaroor", "Aparshakti Khurana Savi Kahlon", "Hindi", "ROMANTIC", 17, false),
        ChartSeed("Tujhe Kitna Chahne Lage", "Arijit Singh Mithoon", "Hindi", "ROMANTIC", 18, false),
        ChartSeed("Hawayein", "Arijit Singh Pritam", "Hindi", "ROMANTIC", 19, false),
        ChartSeed("Ishq Wala Love", "Vishal-Shekhar Salim Merchant", "Hindi", "ROMANTIC", 20, false),
        // Hindi — Sad & Soul
        ChartSeed("Channa Mereya", "Arijit Singh Pritam", "Hindi", "SAD_MELODY", 1, false),
        ChartSeed("Agar Tum Saath Ho", "Arijit Singh Alka Yagnik", "Hindi", "SAD_MELODY", 2, false),
        ChartSeed("Phir Bhi Tumko Chaahunga", "Arijit Singh Mithoon", "Hindi", "SAD_MELODY", 3, false),
        ChartSeed("Hamari Adhuri Kahani", "Arijit Singh Jeet Gannguli", "Hindi", "SAD_MELODY", 4, false),
        ChartSeed("Khairiyat", "Arijit Singh Pritam", "Hindi", "SAD_MELODY", 5, false),
        ChartSeed("Tujhe Bhula Diya", "Mohit Chauhan Vishal-Shekhar", "Hindi", "SAD_MELODY", 6, false),
        ChartSeed("Mann Bharryaa 2.0", "B Praak", "Hindi", "SAD_MELODY", 7, false),
        ChartSeed("Tu Hi Haqeeqat", "Javed Ali Pritam", "Hindi", "SAD_MELODY", 8, false),
        ChartSeed("Zara Sa", "KK Pritam", "Hindi", "SAD_MELODY", 9, false),
        ChartSeed("Kabira", "Tochi Raina Rekha Bhardwaj Pritam", "Hindi", "SAD_MELODY", 10, false),
        // Hindi — Chill & Acoustic / Indie
        ChartSeed("Husn", "Anuv Jain", "Hindi", "CHILL_LOFI", 1, false),
        ChartSeed("Jo Tum Mere Ho", "Anuv Jain", "Hindi", "CHILL_LOFI", 2, false),
        ChartSeed("Baarishein", "Anuv Jain", "Hindi", "CHILL_LOFI", 3, false),
        ChartSeed("Samjho Na", "Aditya Rikhari", "Hindi", "CHILL_LOFI", 4, false),
        ChartSeed("Sahiba", "Aditya Rikhari", "Hindi", "CHILL_LOFI", 5, false),
        ChartSeed("Kasoor", "Prateek Kuhad", "Hindi", "CHILL_LOFI", 6, false),
        ChartSeed("Ishq", "Faheem Abdullah Rauhan Malik", "Hindi", "CHILL_LOFI", 7, false),
        ChartSeed("Akhiyaan Gulaab", "Mitraz", "Hindi", "CHILL_LOFI", 8, false),
        ChartSeed("Tu Hai Kahan", "AUR", "Hindi", "CHILL_LOFI", 9, false),
        ChartSeed("Jhol", "Maanu Annural Khalid", "Hindi", "CHILL_LOFI", 10, false),
        // Hindi — Party & Hip-Hop
        ChartSeed("Tauba Tauba", "Karan Aujla", "Hindi", "PARTY_PUMP", 1, false),
        ChartSeed("Aaj Ki Raat", "Madhubanti Bagchi Sachin-Jigar", "Hindi", "PARTY_PUMP", 2, false),
        ChartSeed("Badtameez Dil", "Benny Dayal Pritam", "Hindi", "PARTY_PUMP", 3, false),
        ChartSeed("Kala Chashma", "Badshah Neha Kakkar", "Hindi", "PARTY_PUMP", 4, false),
        ChartSeed("Lungi Dance", "Yo Yo Honey Singh", "Hindi", "PARTY_PUMP", 5, false),
        ChartSeed("Nanchaku", "Seedhe Maut MC Stan", "Hindi", "HIPHOP_RAP", 1, false),
        ChartSeed("Khatta Flow", "Seedhe Maut KR\$NA", "Hindi", "HIPHOP_RAP", 2, false),
        ChartSeed("3:59 AM", "DIVINE", "Hindi", "HIPHOP_RAP", 3, false),
        ChartSeed("Maan Meri Jaan", "King", "Hindi", "INDIE_VIBE", 1, false),
        ChartSeed("Big Dawgs", "Hanumankind Kalmi", "Hindi", "HIPHOP_RAP", 4, false),
        // Punjabi Blockbusters
        ChartSeed("Softly", "Karan Aujla Ikky", "Punjabi", "PARTY_PUMP", 1, false),
        ChartSeed("With You", "AP Dhillon", "Punjabi", "ROMANTIC", 2, false),
        ChartSeed("Excuses", "AP Dhillon Gurinder Gill", "Punjabi", "SAD_MELODY", 3, false),
        ChartSeed("Cheques", "Shubh", "Punjabi", "HIPHOP_RAP", 4, false),
        ChartSeed("Still Rollin", "Shubh", "Punjabi", "HIPHOP_RAP", 5, false),
        ChartSeed("Lover", "Diljit Dosanjh", "Punjabi", "ROMANTIC", 6, false),
        ChartSeed("Hass Hass", "Diljit Dosanjh Sia", "Punjabi", "PARTY_PUMP", 7, false),
        ChartSeed("Admiring You", "Karan Aujla", "Punjabi", "ROMANTIC", 8, false),
        ChartSeed("Wishes", "Hasan Raheem Talwiinder", "Punjabi", "CHILL_LOFI", 9, false),
        ChartSeed("295", "Sidhu Moose Wala", "Punjabi", "HIPHOP_RAP", 10, false),
        // English Global Hits
        ChartSeed("Blinding Lights", "The Weeknd", "English", "ENERGY_POP", 1, false),
        ChartSeed("Starboy", "The Weeknd Daft Punk", "English", "ENERGY_POP", 2, false),
        ChartSeed("Die With A Smile", "Lady Gaga Bruno Mars", "English", "ROMANTIC", 3, false),
        ChartSeed("Birds of a Feather", "Billie Eilish", "English", "CHILL_LOFI", 4, false),
        ChartSeed("Perfect", "Ed Sheeran", "English", "ROMANTIC", 5, false),
        ChartSeed("Levitating", "Dua Lipa", "English", "PARTY_PUMP", 6, false),
        ChartSeed("Faded", "Alan Walker", "English", "CHILL_LOFI", 7, false),
        ChartSeed("Night Changes", "One Direction", "English", "SAD_MELODY", 8, false),
        ChartSeed("Espresso", "Sabrina Carpenter", "English", "ENERGY_POP", 9, false),
        ChartSeed("Apocalypse", "Cigarettes After Sex", "English", "CHILL_LOFI", 10, false),
        // Urdu Hits
        ChartSeed("Pasoori", "Ali Sethi Shae Gill", "Urdu", "INDIE_VIBE", 1, false),
        ChartSeed("Afreen Afreen", "Rahat Fateh Ali Khan Momina Mustehsan", "Urdu", "ROMANTIC", 2, false),
        ChartSeed("Tere Bin", "Atif Aslam", "Urdu", "ROMANTIC", 3, false)
    )

    private val progressWatcher = object : Runnable {
        override fun run() {
            val ctx = appCtx ?: return
            val cur = NovaMusicEngine.currentTrack
            if (cur != null && NovaMusicEngine.isPlaying) {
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
                        if (!autoAdvancingNow && !NovaMusicEngine.repeatOneEnabled && dur > 12_000L && pos >= dur - 950L) {
                            val prefs = PrefsManager(ctx)
                            if (manualQueue.isNotEmpty() || prefs.musicAutoNextSimilar) {
                                autoAdvancingNow = true
                                finalizeCurrentTrackSession(ctx)
                                playNextSmartOrQueued(ctx)
                                mainHandler.postDelayed({ autoAdvancingNow = false }, 2200L)
                            }
                        }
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
                if (prev != null) finalizeCurrentTrackSession(ctx)
                trackedTrack = track
                trackedMaxRatio = 0f
                trackedMaxPosMs = 0L
                trackedPositiveDone = false
                trackedDeepDone = false
                trackedOwnerDone = false
                if (track != null) ensureSmartPoolWarm(ctx)
            }
            mainHandler.removeCallbacks(progressWatcher)
            if (playing && track != null) mainHandler.postDelayed(progressWatcher, 1000L)
        }
    }

    fun init(ctx: Context) {
        val app = ctx.applicationContext
        appCtx = app
        if (initialized) return
        initialized = true
        hydrateMemoryFromPrefs(app)
        ownerPlaylistCache = loadLocalOwnerPlaylist(app)
        NovaMusicEngine.addListener(engineListener)
        syncOwnerPlaylistFromCloud(app)
        refreshLiveTrendingChartsAsync(app)
    }

    // ================= LIVE OFFICIAL TRENDING CHARTS FETCHER (APPLE MUSIC IN + US + JIOSAAVN TRENDING) =================

    fun refreshLiveTrendingChartsAsync(ctx: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (isFetchingCharts) return
        if (!force && liveChartSeeds.isNotEmpty() && (now - lastChartFetchMs) < 6L * 3_600_000L) return
        isFetchingCharts = true

        chartExec.execute {
            val collected = LinkedHashMap<String, ChartSeed>()
            // 1. JioSaavn Official Launch Trending Data (gives EXACT language metadata + trending hits!)
            try {
                fetchJioSaavnOfficialTrending(collected)
            } catch (_: Throwable) {}

            // 2. Apple Music / iTunes India Official Top 100 Charts (100% High-Budget Studio Labels ONLY!)
            try {
                fetchItunesRssChart("https://itunes.apple.com/in/rss/topsongs/limit=100/json", defaultLang = "", dst = collected)
            } catch (_: Throwable) {}

            // 3. Apple Music Global/US Top 50 (for English taste support)
            try {
                fetchItunesRssChart("https://itunes.apple.com/us/rss/topsongs/limit=40/json", defaultLang = "English", dst = collected)
            } catch (_: Throwable) {}

            if (collected.isNotEmpty()) {
                liveChartSeeds.clear()
                liveChartSeeds.addAll(collected.values)
                lastChartFetchMs = System.currentTimeMillis()
            }
            isFetchingCharts = false
        }
    }

    private fun fetchJioSaavnOfficialTrending(dst: LinkedHashMap<String, ChartSeed>) {
        var conn: HttpURLConnection? = null
        try {
            val url = "https://www.jiosaavn.com/api.php?__call=webapi.getLaunchData&api_version=4&_format=json&_marker=0&ctx=web6dot0"
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
            }
            if (conn.responseCode !in 200..299) return
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(body)
            val arr = root.optJSONArray("new_trending") ?: return
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (!o.optString("type", "").equals("song", ignoreCase = true)) continue
                val title = cleanHtmlEntities(o.optString("title", "").trim())
                if (title.length < 2) continue
                val langRaw = o.optString("language", "").trim()
                val more = o.optJSONObject("more_info")
                val artist = cleanHtmlEntities(
                    more?.optJSONObject("artistMap")?.optJSONArray("primary_artists")?.let { pa ->
                        (0 until minOf(2, pa.length())).mapNotNull { idx -> pa.optJSONObject(idx)?.optString("name")?.takeIf { it.isNotBlank() } }.joinToString(", ")
                    }.orEmpty().ifBlank { o.optString("subtitle", "").split("-").firstOrNull()?.trim().orEmpty() }
                )
                if (artist.isBlank()) continue
                if (isJunkText("$title $artist")) continue

                val lang = normalizeApiLang(langRaw).ifBlank { detectLanguage(title, artist) }
                if (lang == "UNKNOWN") continue
                val key = "${title.lowercase(Locale.ENGLISH)}|${normalizeArtist(artist)}"
                if (!dst.containsKey(key)) {
                    dst[key] = ChartSeed(title, artist, lang, detectMood(title, artist), i + 1, isLiveChart = true)
                }
            }
        } catch (_: Throwable) {
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun fetchItunesRssChart(urlStr: String, defaultLang: String, dst: LinkedHashMap<String, ChartSeed>) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "NovaPulseMusic/10.9")
            }
            if (conn.responseCode !in 200..299) return
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val entries = JSONObject(body).optJSONObject("feed")?.optJSONArray("entry") ?: return
            for (i in 0 until entries.length()) {
                val e = entries.optJSONObject(i) ?: continue
                val rawTitle = e.optJSONObject("im:name")?.optString("label", "")?.trim().orEmpty()
                val title = rawTitle.replace(Regex("\\s*\\(From .*?\\)", RegexOption.IGNORE_CASE), "").trim()
                val artist = e.optJSONObject("im:artist")?.optString("label", "")?.trim().orEmpty()
                val genre = e.optJSONObject("category")?.optJSONObject("attributes")?.optString("term", "")?.lowercase(Locale.ENGLISH).orEmpty()
                if (title.length < 2 || artist.isBlank()) continue
                if (isJunkText("$title $artist")) continue

                val lang = when {
                    defaultLang.isNotBlank() -> defaultLang
                    genre.contains("bollywood") || genre.contains("hindi") -> "Hindi"
                    genre.contains("punjabi") -> "Punjabi"
                    genre.contains("tamil") -> "Tamil"
                    genre.contains("telugu") -> "Telugu"
                    genre.contains("kannada") -> "Kannada"
                    genre.contains("malayalam") -> "Malayalam"
                    genre.contains("bhojpuri") -> "Bhojpuri"
                    genre.contains("haryanvi") -> "Haryanvi"
                    genre.contains("marathi") -> "Marathi"
                    genre.contains("bengali") -> "Bengali"
                    else -> detectLanguage(title, artist)
                }
                if (lang == "UNKNOWN") continue
                val key = "${title.lowercase(Locale.ENGLISH)}|${normalizeArtist(artist)}"
                if (!dst.containsKey(key)) {
                    dst[key] = ChartSeed(title, artist, lang, detectMood(title, artist), i + 1, isLiveChart = true)
                }
            }
        } catch (_: Throwable) {
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun normalizeApiLang(raw: String): String = when (raw.lowercase(Locale.ENGLISH).trim()) {
        "hindi" -> "Hindi"
        "punjabi" -> "Punjabi"
        "english" -> "English"
        "bhojpuri" -> "Bhojpuri"
        "haryanvi" -> "Haryanvi"
        "urdu" -> "Urdu"
        "tamil" -> "Tamil"
        "telugu" -> "Telugu"
        "marathi" -> "Marathi"
        "bengali" -> "Bengali"
        "kannada" -> "Kannada"
        "malayalam" -> "Malayalam"
        "gujarati" -> "Gujarati"
        "odia", "oriya" -> "Odia"
        "assamese" -> "Assamese"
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
        cachedSecondaryPct = p.getInt("lang_secondary_pct", 0).coerceIn(0, 40)
        cachedManualMood = p.getString("manual_mood_override", "") ?: ""
        cachedQualifiedListens = p.getInt("qualified_listens", 0)

        synchronized(sessionMoodsMem) {
            sessionMoodsMem.clear()
            (p.getString("session_moods", "") ?: "").split(",").filter { it.isNotBlank() }.forEach {
                sessionMoodsMem.add(it)
            }
        }
        loadDoubleMap(p.getString("artist_scores", "{}"), artistScoresMem)
        loadDoubleMap(p.getString("mood_scores", "{}"), moodScoresMem)
        loadDoubleMap(p.getString("track_scores", "{}"), trackScoresMem)
        try {
            val obj = JSONObject(p.getString("blocked_tracks", "{}") ?: "{}")
            val ks = obj.keys()
            val now = System.currentTimeMillis()
            while (ks.hasNext()) {
                val k = ks.next()
                val exp = obj.optLong(k, 0L)
                if (exp > now) blockedTracksMem[k] = exp
            }
        } catch (_: Throwable) {}
        try {
            val obj = JSONObject(p.getString("lang_listen_counts", "{}") ?: "{}")
            val ks = obj.keys()
            while (ks.hasNext()) {
                val k = ks.next()
                langCountsMem[k] = obj.optInt(k, 0)
            }
        } catch (_: Throwable) {}
    }

    private fun loadDoubleMap(raw: String?, dst: ConcurrentHashMap<String, Double>) {
        dst.clear()
        try {
            val obj = JSONObject(raw ?: "{}")
            val ks = obj.keys()
            while (ks.hasNext()) {
                val k = ks.next()
                dst[k] = obj.optDouble(k, 0.0)
            }
        } catch (_: Throwable) {}
    }

    private fun persistTasteAsync(ctx: Context) {
        val aSnap = HashMap(artistScoresMem)
        val mSnap = HashMap(moodScoresMem)
        val tSnap = HashMap(trackScoresMem)
        val bSnap = HashMap(blockedTracksMem)
        val lcSnap = HashMap(langCountsMem)
        val smSnap = synchronized(sessionMoodsMem) { sessionMoodsMem.joinToString(",") }
        val qSnap = cachedQualifiedListens
        val plSnap = cachedPrimaryLang
        val slSnap = cachedSecondaryLang
        val spSnap = cachedSecondaryPct
        val lcFlag = cachedLangChosen
        val mmSnap = cachedManualMood

        ioExec.execute {
            try {
                fun toJsonDouble(map: Map<String, Double>, limit: Int): String {
                    val out = JSONObject()
                    map.entries.sortedByDescending { abs(it.value) }.take(limit).forEach { (k, v) -> out.put(k, v) }
                    return out.toString()
                }
                val bJson = JSONObject()
                val now = System.currentTimeMillis()
                bSnap.entries.filter { it.value > now }.take(100).forEach { (k, v) -> bJson.put(k, v) }
                val lcJson = JSONObject()
                lcSnap.forEach { (k, v) -> lcJson.put(k, v) }

                prefs(ctx).edit()
                    .putString("artist_scores", toJsonDouble(aSnap, 80))
                    .putString("mood_scores", toJsonDouble(mSnap, 20))
                    .putString("track_scores", toJsonDouble(tSnap, 120))
                    .putString("blocked_tracks", bJson.toString())
                    .putString("lang_listen_counts", lcJson.toString())
                    .putString("session_moods", smSnap)
                    .putInt("qualified_listens", qSnap)
                    .putString("lang_primary", plSnap)
                    .putString("lang_secondary", slSnap)
                    .putInt("lang_secondary_pct", spSnap)
                    .putBoolean("lang_chosen", lcFlag)
                    .putString("manual_mood_override", mmSnap)
                    .apply()
            } catch (_: Throwable) {}
        }
    }

    fun addUiListener(listener: () -> Unit) { uiListeners.add(listener) }
    fun removeUiListener(listener: () -> Unit) { uiListeners.remove(listener) }

    private fun notifyUiChanged() {
        mainHandler.post {
            for (l in uiListeners.toList()) {
                try { l.invoke() } catch (_: Throwable) {}
            }
        }
    }

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private fun ownerPrefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(OWNER_CACHE_PREFS, Context.MODE_PRIVATE)
    private fun searchHistPrefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(SEARCH_HIST_PREFS, Context.MODE_PRIVATE)

    // ================= STRICT ANTI-SPAM & ACCURATE LANGUAGE DETECTOR =================

    private fun isJunkText(text: String): Boolean {
        val low = text.lowercase(Locale.ENGLISH)
        return JUNK_AND_NO_BUDGET_KEYWORDS.any { low.contains(it) }
    }

    fun isJunkOrPoetryTrack(track: NovaTrack): Boolean {
        return isJunkText("${track.title} ${track.artist}")
    }

    fun detectLanguage(title: String, artist: String): String {
        val low = "$title $artist".lowercase(Locale.ENGLISH)

        // 1. Native Unicode Script checks FIRST
        if (low.any { it in '\u0C80'..'\u0CFF' }) return "Kannada"
        if (low.any { it in '\u0D00'..'\u0D7F' }) return "Malayalam"
        if (low.any { it in '\u0B80'..'\u0BFF' }) return "Tamil"
        if (low.any { it in '\u0C00'..'\u0C7F' }) return "Telugu"
        if (low.any { it in '\u0A80'..'\u0AFF' }) return "Gujarati"
        if (low.any { it in '\u0A00'..'\u0A7F' }) return "Punjabi"
        if (low.any { it in '\u0980'..'\u09FF' }) return "Bengali"
        if (low.any { it in '\u0900'..'\u097F' }) return "Hindi"

        // 2. STRICT Regional checks BEFORE Hindi (stops Kannada/Tamil/Telugu tracks sung by Sonu/Shreya!)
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
            listOf(
                "love", "night", "heart", "baby", "dream", "fire", "star", "lights", "dance",
                "broken", "stay", "forever", "alone", "mind", "eyes", "world", "time", "without",
                "feat.", "radio edit"
            ).any { low.contains(it) }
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

    // ================= LANGUAGE ENGINE (95/5 -> 60/40 MAX CAP) =================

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

    fun setPrimaryLanguage(ctx: Context, language: String) {
        cachedLangChosen = true
        cachedPrimaryLang = language
        if (cachedSecondaryLang.equals(language, ignoreCase = true)) {
            cachedSecondaryLang = ""
            cachedSecondaryPct = 0
        }
        persistTasteAsync(ctx)
        smartPool.clear()
        ensureSmartPoolWarm(ctx)
        notifyUiChanged()
    }

    fun setSecondaryLanguageManual(ctx: Context, language: String, pct: Int = 5) {
        if (language.isBlank() || language.equals(cachedPrimaryLang, ignoreCase = true)) {
            clearSecondaryLanguage(ctx)
            return
        }
        cachedSecondaryLang = language
        cachedSecondaryPct = pct.coerceIn(5, 40)
        persistTasteAsync(ctx)
        smartPool.clear()
        ensureSmartPoolWarm(ctx)
        notifyUiChanged()
    }

    fun adjustSecondaryLanguagePct(ctx: Context, delta: Int) {
        if (cachedSecondaryLang.isBlank()) return
        cachedSecondaryPct = (cachedSecondaryPct + delta).coerceIn(5, 40)
        persistTasteAsync(ctx)
        notifyUiChanged()
    }

    fun clearSecondaryLanguage(ctx: Context) {
        cachedSecondaryLang = ""
        cachedSecondaryPct = 0
        persistTasteAsync(ctx)
        smartPool.clear()
        ensureSmartPoolWarm(ctx)
        notifyUiChanged()
    }

    private fun updateAdaptiveLanguageOnPositiveListen(ctx: Context, detectedLang: String) {
        if (detectedLang == "UNKNOWN" || detectedLang.isBlank()) return
        if (detectedLang !in SUPPORTED_LANGUAGES) return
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
        val lang = detectLanguage(track.title, track.artist)
        if (lang == "UNKNOWN") return false // Reject mysterious unknown no-budget tracks from recommendations!
        val lp = getLanguageProfile(ctx)
        if (lang.equals(lp.primaryLanguage, ignoreCase = true)) return true
        if (lp.secondaryLanguage.isNotBlank() && lang.equals(lp.secondaryLanguage, ignoreCase = true)) return true
        return false
    }

    // ================= 40%+ BOOST & 2-3% SKIP PENALTY =================

    private fun finalizeCurrentTrackSession(ctx: Context) {
        val prev = trackedTrack ?: return
        val ratio = trackedMaxRatio
        if (!trackedPositiveDone && ratio > 0.004f && ratio < 0.16f) {
            recordSkipPenalty(ctx, prev, heavy = (ratio <= 0.055f))
        }
    }

    private fun recordPositiveListen(ctx: Context, track: NovaTrack, isDeep: Boolean) {
        val artistKey = normalizeArtist(track.artist)
        val mood = detectMood(track.title, track.artist)
        val lang = detectLanguage(track.title, track.artist)

        val boostA = if (isDeep) 2.5 else 3.5
        val boostM = if (isDeep) 1.5 else 2.5
        val boostT = if (isDeep) 3.0 else 4.0

        if (artistKey.isNotBlank()) artistScoresMem[artistKey] = ((artistScoresMem[artistKey] ?: 0.0) + boostA).coerceIn(-30.0, 120.0)
        moodScoresMem[mood] = ((moodScoresMem[mood] ?: 0.0) + boostM).coerceIn(-20.0, 120.0)
        trackScoresMem[track.id] = ((trackScoresMem[track.id] ?: 0.0) + boostT).coerceIn(-30.0, 100.0)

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

    fun recordSkipPenalty(ctx: Context, track: NovaTrack, heavy: Boolean) {
        val artistKey = normalizeArtist(track.artist)
        val mood = detectMood(track.title, track.artist)

        val penA = if (heavy) -3.5 else -1.5
        val penM = if (heavy) -2.0 else -0.8
        val penT = if (heavy) -8.0 else -4.0

        if (artistKey.isNotBlank()) artistScoresMem[artistKey] = ((artistScoresMem[artistKey] ?: 0.0) + penA).coerceIn(-30.0, 120.0)
        moodScoresMem[mood] = ((moodScoresMem[mood] ?: 0.0) + penM).coerceIn(-20.0, 120.0)
        trackScoresMem[track.id] = ((trackScoresMem[track.id] ?: 0.0) + penT).coerceIn(-30.0, 100.0)
        if (heavy) blockedTracksMem[track.id] = System.currentTimeMillis() + 14L * 86_400_000L

        smartPool.removeAll { it.id == track.id }
        persistTasteAsync(ctx)
        notifyUiChanged()
    }

    fun recordExplicitLike(ctx: Context, track: NovaTrack, liked: Boolean) {
        NovaMusicEngine.recordLikeSignal(ctx, track, liked)
        if (liked) {
            recordPositiveListen(ctx, track, isDeep = false)
            recordPositiveListen(ctx, track, isDeep = true)
        }
    }

    fun recordLessLikeThis(ctx: Context, track: NovaTrack) {
        recordSkipPenalty(ctx, track, heavy = true)
        if (NovaMusicEngine.currentTrack?.id == track.id) playNextSmartOrQueued(ctx)
    }

    private fun isTrackBlocked(trackId: String): Boolean {
        val exp = blockedTracksMem[trackId] ?: return false
        return exp > System.currentTimeMillis()
    }

    fun getBlockedCount(): Int {
        val now = System.currentTimeMillis()
        return blockedTracksMem.values.count { it > now }
    }

    fun clearBlockedTracks(ctx: Context) {
        blockedTracksMem.clear()
        persistTasteAsync(ctx)
        notifyUiChanged()
    }

    fun getQualifiedListenCount(): Int = cachedQualifiedListens
    fun isColdStartUser(ctx: Context): Boolean = !NovaCloudHub.isCurrentUserAdmin() && cachedQualifiedListens < 4
    fun getManualMoodOverride(): String = cachedManualMood

    fun setManualMoodOverride(ctx: Context, moodCodeOrEmpty: String) {
        cachedManualMood = moodCodeOrEmpty
        persistTasteAsync(ctx)
        smartPool.clear()
        ensureSmartPoolWarm(ctx)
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
        ensureSmartPoolWarm(ctx)
        notifyUiChanged()
    }

    fun getTopMoods(limit: Int = 3): List<String> {
        return moodScoresMem.entries.filter { it.value > 0.0 }.sortedByDescending { it.value }.take(limit).map { it.key }
    }

    fun getTasteBadgeText(ctx: Context): String {
        val lp = getLanguageProfile(ctx)
        val langStr = if (lp.secondaryLanguage.isNotBlank()) {
            "${lp.primaryLanguage} ${lp.primaryPct}% • ${lp.secondaryLanguage} ${lp.secondaryPct}%"
        } else {
            "${lp.primaryLanguage} 100%"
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

        var score = 10.0
        score += (artistScoresMem[artistKey] ?: 0.0) * 1.4
        score += (moodScoresMem[mood] ?: 0.0) * 0.9
        score += (trackScoresMem[track.id] ?: 0.0) * 1.1
        if (mood == getActiveMoodCode(ctx)) score += 6.0
        if (lang.equals(lp.primaryLanguage, ignoreCase = true)) score += (lp.primaryPct / 10.0)
        else if (lp.secondaryLanguage.isNotBlank() && lang.equals(lp.secondaryLanguage, ignoreCase = true)) score += (lp.secondaryPct / 12.0)
        return score
    }

    private fun scoreChartSeed(ctx: Context, seed: ChartSeed): Double {
        val lp = getLanguageProfile(ctx)
        val activeMood = getActiveMoodCode(ctx)
        val aKey = normalizeArtist(seed.artist)
        var s = if (seed.isLiveChart) 42.0 else 28.0
        s += (35 - seed.chartRank.coerceIn(1, 35)) * 0.55
        if (seed.mood == activeMood) s += 16.0
        s += (moodScoresMem[seed.mood] ?: 0.0) * 0.85
        s += (artistScoresMem[aKey] ?: 0.0) * 1.5
        if (seed.language.equals(lp.primaryLanguage, ignoreCase = true)) s += (lp.primaryPct / 7.0)
        else if (lp.secondaryLanguage.isNotBlank() && seed.language.equals(lp.secondaryLanguage, ignoreCase = true)) s += (lp.secondaryPct / 9.0)
        return s
    }

    fun resetTasteProfile(ctx: Context) {
        artistScoresMem.clear()
        moodScoresMem.clear()
        trackScoresMem.clear()
        blockedTracksMem.clear()
        langCountsMem.clear()
        synchronized(sessionMoodsMem) { sessionMoodsMem.clear() }
        cachedQualifiedListens = 0
        cachedSecondaryLang = ""
        cachedSecondaryPct = 0
        cachedManualMood = ""
        smartPool.clear()
        persistTasteAsync(ctx)
        notifyUiChanged()
    }

    // ================= VERIFIED TRENDING + VIBE-MATCH FEED ENGINE (ZERO NO-BUDGET TRASH!) =================

    /**
     * Picks the best verified studio original track from JioSaavn search results for a specific ChartSeed!
     * Rejects covers, remixes, slowed/reverb, and wrong-language dubs!
     */
    private fun pickBestVerifiedStudioMatch(
        ctx: Context,
        seed: ChartSeed,
        candidates: List<NovaTrack>,
        excludeIds: Set<String>
    ): NovaTrack? {
        val targetTitle = seed.title.lowercase(Locale.ENGLISH).trim()
        val firstWord = targetTitle.split(" ").firstOrNull().orEmpty()
        val mainArt = normalizeArtist(seed.artist)

        return candidates
            .filter { it.id !in excludeIds }
            .filterNot { isJunkOrPoetryTrack(it) }
            .filterNot { isTrackBlocked(it.id) }
            .filter { cand ->
                val dl = detectLanguage(cand.title, cand.artist)
                dl == seed.language || dl == "UNKNOWN"
            }
            .maxByOrNull { cand ->
                val ct = cand.title.lowercase(Locale.ENGLISH)
                val ca = cand.artist.lowercase(Locale.ENGLISH)
                var sc = 0
                if (ct == targetTitle) sc += 50
                else if (ct.startsWith(targetTitle) || ct.contains(targetTitle)) sc += 32
                else if (firstWord.length >= 3 && ct.contains(firstWord)) sc += 12
                if (mainArt.length >= 3 && ca.contains(mainArt)) sc += 28
                if (ct.contains("lofi") || ct.contains("remix") || ct.contains("version") || ct.contains("reprise")) sc -= 25
                sc
            }
    }

    /**
     * Builds a ranked, language-ratio balanced list of VERIFIED Trending + Platinum seeds (NO no-budget songs!)
     */
    private fun selectRankedTrendingSeeds(ctx: Context, count: Int, batchIndex: Int): List<ChartSeed> {
        val lp = getLanguageProfile(ctx)
        val allSeeds = LinkedHashMap<String, ChartSeed>()
        for (s in liveChartSeeds) {
            val k = "${s.title.lowercase(Locale.ENGLISH)}|${normalizeArtist(s.artist)}"
            allSeeds[k] = s
        }
        for (s in PLATINUM_VAULT) {
            val k = "${s.title.lowercase(Locale.ENGLISH)}|${normalizeArtist(s.artist)}"
            if (!allSeeds.containsKey(k)) allSeeds[k] = s
        }

        val primaryPool = allSeeds.values
            .filter { it.language.equals(lp.primaryLanguage, ignoreCase = true) }
            .sortedByDescending { scoreChartSeed(ctx, it) }

        val secondaryPool = if (lp.secondaryLanguage.isNotBlank()) {
            allSeeds.values
                .filter { it.language.equals(lp.secondaryLanguage, ignoreCase = true) }
                .sortedByDescending { scoreChartSeed(ctx, it) }
        } else emptyList()

        val secSlots = if (secondaryPool.isNotEmpty() && lp.secondaryPct > 0) {
            ((count * lp.secondaryPct) / 100.0).toInt().coerceAtLeast(if (batchIndex % 2 == 0) 1 else 0).coerceAtMost(count * 40 / 100)
        } else 0
        val priSlots = (count - secSlots).coerceAtLeast(1)

        val picked = mutableListOf<ChartSeed>()
        if (primaryPool.isNotEmpty()) {
            val offsetP = (batchIndex * priSlots) % primaryPool.size
            for (i in 0 until minOf(priSlots, primaryPool.size)) {
                picked.add(primaryPool[(offsetP + i) % primaryPool.size])
            }
        }
        if (secondaryPool.isNotEmpty() && secSlots > 0) {
            val offsetS = (batchIndex * secSlots) % secondaryPool.size
            for (i in 0 until minOf(secSlots, secondaryPool.size)) {
                picked.add(secondaryPool[(offsetS + i) % secondaryPool.size])
            }
        }
        return picked
    }

    /**
     * Resolves a batch of Verified Trending + Vibe-Matched songs (used for Home Trending Shelf, Made For You & Auto-Next!)
     */
    fun fetchSmartTasteBatch(
        ctx: Context,
        excludeIds: Set<String>,
        batchIndex: Int,
        onResult: (List<NovaTrack>) -> Unit
    ) {
        refreshLiveTrendingChartsAsync(ctx)
        val seeds = selectRankedTrendingSeeds(ctx, count = 8, batchIndex = batchIndex)
        if (seeds.isEmpty()) {
            // Fallback for less-common primary languages (e.g. Marathi/Tamil/Telugu/Bengali/Bhojpuri/Haryanvi)
            val lp = getLanguageProfile(ctx)
            NovaMusicEngine.searchOnlineJioSaavnPaged(ctx, "top ${lp.primaryLanguage} hits 2026", (batchIndex % 3) + 1) { raw ->
                val clean = raw.filter { it.id !in excludeIds && isTrackAllowedByLanguageAndQuality(ctx, it) }
                    .distinctBy { it.id }
                    .sortedByDescending { scoreTrackForUser(ctx, it) }
                clean.forEach { resolvedTrackCache[it.id] = it }
                onResult(clean)
            }
            return
        }

        val resolvedMap = LinkedHashMap<String, NovaTrack>()
        val pending = AtomicInteger(seeds.size)
        var delivered = false

        fun finishIfReady() {
            if (!delivered && pending.decrementAndGet() <= 0) {
                delivered = true
                val out = synchronized(resolvedMap) {
                    resolvedMap.values.sortedByDescending { scoreTrackForUser(ctx, it) }
                }
                mainHandler.post { onResult(out) }
            }
        }

        for (seed in seeds) {
            val seedKey = "${seed.title.lowercase(Locale.ENGLISH)}|${normalizeArtist(seed.artist)}"
            val cached = resolvedBySeedKey[seedKey]
            if (cached != null && cached.id !in excludeIds && !isTrackBlocked(cached.id)) {
                synchronized(resolvedMap) { resolvedMap[cached.id] = cached }
                finishIfReady()
                continue
            }

            NovaMusicEngine.searchOnlineJioSaavnPaged(ctx, "${seed.title} ${seed.artist}", 1) { candidates ->
                val best = pickBestVerifiedStudioMatch(ctx, seed, candidates, excludeIds)
                if (best != null) {
                    resolvedBySeedKey[seedKey] = best
                    resolvedTrackCache[best.id] = best
                    synchronized(resolvedMap) { resolvedMap[best.id] = best }
                }
                finishIfReady()
            }
        }
    }

    /**
     * Dedicated "Trending For Your Vibe" Horizontal Shelf Fetcher (6 top live chart-toppers matching user's vibe & language!)
     */
    fun fetchTrendingVibeShelf(ctx: Context, onResult: (List<NovaTrack>) -> Unit) {
        fetchSmartTasteBatch(ctx, emptySet(), batchIndex = 0) { list ->
            onResult(list.take(8))
        }
    }

    private fun ensureSmartPoolWarm(ctx: Context) {
        if (isRefillingSmartPool || smartPool.size >= 7) return
        isRefillingSmartPool = true
        val existing = (smartPool.map { it.id } + manualQueue.map { it.id } + listOfNotNull(NovaMusicEngine.currentTrack?.id)).toSet()
        val seedIdx = ((System.currentTimeMillis() / 15_000L).toInt() and 0x0F) + 1
        fetchSmartTasteBatch(ctx, existing, seedIdx) { batch ->
            isRefillingSmartPool = false
            if (batch.isNotEmpty()) {
                val curIds = smartPool.map { it.id }.toHashSet()
                for (t in batch) if (curIds.add(t.id)) smartPool.add(t)
                while (smartPool.size > 28) smartPool.removeAt(smartPool.lastIndex)
                notifyUiChanged()
            }
        }
    }

    // ================= SPOTIFY-STYLE SEARCH HISTORY =================

    fun getSearchHistory(ctx: Context): List<SearchHistoryEntry> {
        val raw = searchHistPrefs(ctx).getString("items_json", "[]") ?: "[]"
        val out = mutableListOf<SearchHistoryEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val q = o.optString("q").trim()
                if (q.isBlank()) continue
                out.add(SearchHistoryEntry(q, o.optString("sub", "Recent search"), o.optString("art", ""), o.optBoolean("isSong", false), o.optString("tid", ""), o.optLong("ts", 0L)))
            }
        } catch (_: Throwable) {}
        return out
    }

    private fun saveSearchHistory(ctx: Context, list: List<SearchHistoryEntry>) {
        val arr = JSONArray()
        for (e in list.take(15)) {
            arr.put(JSONObject().apply {
                put("q", e.query); put("sub", e.subtitle); put("art", e.artworkUrl)
                put("isSong", e.isSong); put("tid", e.trackId); put("ts", e.timestamp)
            })
        }
        searchHistPrefs(ctx).edit().putString("items_json", arr.toString()).apply()
    }

    fun addSearchQueryHistory(ctx: Context, query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        val list = getSearchHistory(ctx).toMutableList()
        list.removeAll { !it.isSong && it.query.equals(clean, ignoreCase = true) }
        list.add(0, SearchHistoryEntry(clean, "Search", "", false, "", System.currentTimeMillis()))
        saveSearchHistory(ctx, list)
    }

    fun addSearchSongHistory(ctx: Context, track: NovaTrack) {
        resolvedTrackCache[track.id] = track
        val list = getSearchHistory(ctx).toMutableList()
        list.removeAll { it.isSong && (it.trackId == track.id || it.query.equals(track.title, ignoreCase = true)) }
        list.add(0, SearchHistoryEntry(track.title, "Song • ${track.artist}", track.artworkUrl ?: "", true, track.id, System.currentTimeMillis()))
        saveSearchHistory(ctx, list)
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

    fun getCachedResolvedTrack(trackId: String): NovaTrack? = resolvedTrackCache[trackId]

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
                requestMethod = "GET"
                connectTimeout = 4500
                readTimeout = 4500
                setRequestProperty("User-Agent", "NovaPulseMusic/10.9")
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

    // ================= EDITABLE PRIORITY QUEUE =================

    fun playNextInQueue(track: NovaTrack) {
        resolvedTrackCache[track.id] = track
        manualQueue.removeAll { it.id == track.id }
        manualQueue.add(0, track)
        notifyUiChanged()
    }

    fun addToQueue(track: NovaTrack): Int {
        resolvedTrackCache[track.id] = track
        manualQueue.removeAll { it.id == track.id }
        manualQueue.add(track)
        notifyUiChanged()
        return manualQueue.size
    }

    fun removeFromManualQueue(index: Int) {
        if (index in manualQueue.indices) {
            manualQueue.removeAt(index)
            notifyUiChanged()
        }
    }

    fun moveUpInManualQueue(index: Int) {
        if (index > 0 && index < manualQueue.size) {
            val item = manualQueue.removeAt(index)
            manualQueue.add(index - 1, item)
            notifyUiChanged()
        }
    }

    fun moveDownInManualQueue(index: Int) {
        if (index >= 0 && index < manualQueue.size - 1) {
            val item = manualQueue.removeAt(index)
            manualQueue.add(index + 1, item)
            notifyUiChanged()
        }
    }

    fun removeFromSmartPool(trackId: String) {
        smartPool.removeAll { it.id == trackId }
        notifyUiChanged()
    }

    fun clearManualQueue() {
        manualQueue.clear()
        notifyUiChanged()
    }

    fun getManualQueue(): List<NovaTrack> = manualQueue.toList()

    fun getSmartUpNextPreview(): List<NovaTrack> {
        val curId = NovaMusicEngine.currentTrack?.id
        val manualIds = manualQueue.map { it.id }.toSet()
        return smartPool.filter { it.id != curId && it.id !in manualIds }.take(14)
    }

    fun playTrackWithSmartQueue(ctx: Context, track: NovaTrack, contextList: List<NovaTrack> = emptyList()) {
        resolvedTrackCache[track.id] = track
        val combined = LinkedHashMap<String, NovaTrack>()
        combined[track.id] = track
        manualQueue.forEach { if (it.id != track.id) combined[it.id] = it }
        contextList.filter { it.id != track.id && isTrackAllowedByLanguageAndQuality(ctx, it) }.take(10).forEach { combined[it.id] = it }
        smartPool.filter { it.id != track.id && isTrackAllowedByLanguageAndQuality(ctx, it) }.take(10).forEach { combined[it.id] = it }
        NovaMusicEngine.playFromQueue(ctx, combined.values.toList(), 0)
        ensureSmartPoolWarm(ctx)
    }

    fun playNextSmartOrQueued(ctx: Context) {
        val curId = NovaMusicEngine.currentTrack?.id
        if (manualQueue.isNotEmpty()) {
            val next = manualQueue.removeAt(0)
            val tail = LinkedHashMap<String, NovaTrack>()
            tail[next.id] = next
            manualQueue.forEach { tail[it.id] = it }
            smartPool.filter { it.id != next.id && it.id != curId }.take(10).forEach { tail[it.id] = it }
            NovaMusicEngine.playFromQueue(ctx, tail.values.toList(), 0)
            ensureSmartPoolWarm(ctx)
            notifyUiChanged()
            return
        }

        val candidateIdx = smartPool.indexOfFirst { it.id != curId && isTrackAllowedByLanguageAndQuality(ctx, it) }
        if (candidateIdx >= 0) {
            val next = smartPool.removeAt(candidateIdx)
            val tail = LinkedHashMap<String, NovaTrack>()
            tail[next.id] = next
            smartPool.filter { it.id != next.id }.take(10).forEach { tail[it.id] = it }
            NovaMusicEngine.playFromQueue(ctx, tail.values.toList(), 0)
            ensureSmartPoolWarm(ctx)
            notifyUiChanged()
            return
        }

        ensureSmartPoolWarm(ctx)
        NovaMusicEngine.playNext(ctx)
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
        val cached = resolvedTrackCache[entry.id]
            ?: PrefsManager(ctx).getRecentTracks().firstOrNull { it.id == entry.id }
            ?: PrefsManager(ctx).getLikedTracks().firstOrNull { it.id == entry.id }
        if (cached != null) {
            playTrackWithSmartQueue(ctx, cached)
            return
        }
        onStatus?.invoke("Loading ${entry.title}...")
        NovaMusicEngine.searchOnlineJioSaavnPaged(ctx, "${entry.title} ${entry.artist}", 1) { res ->
            val match = res.firstOrNull { it.id == entry.id }
                ?: res.firstOrNull { it.title.equals(entry.title, ignoreCase = true) }
                ?: res.firstOrNull()
            if (match != null) {
                resolvedTrackCache[entry.id] = match
                resolvedTrackCache[match.id] = match
                playTrackWithSmartQueue(ctx, match, res)
            } else {
                onStatus?.invoke("Could not stream ${entry.title}")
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
        ioExec.execute {
            val payload = HashMap<String, Any>().apply {
                put("id", entry.id); put("title", entry.title); put("artist", entry.artist)
                put("artworkUrl", entry.artworkUrl); put("language", entry.language); put("mood", entry.mood)
                put("addedAt", entry.addedAt); put("playCount", entry.playCount)
            }
            val key = safeKey(entry.id)
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_owner_playlist")
                val child = ref.javaClass.getMethod("child", String::class.java).invoke(ref, key)
                child.javaClass.getMethod("setValue", Any::class.java).invoke(child, payload)
            } catch (_: Throwable) {}
            try {
                val fs = Class.forName("com.google.firebase.firestore.FirebaseFirestore").getMethod("getInstance").invoke(null)
                val col = fs.javaClass.getMethod("collection", String::class.java).invoke(fs, "novapulse_owner_playlist")
                val doc = col.javaClass.getMethod("document", String::class.java).invoke(col, key)
                doc.javaClass.getMethod("set", Any::class.java).invoke(doc, payload)
            } catch (_: Throwable) {}
        }
    }

    private fun deleteOwnerSongFromCloud(trackId: String) {
        ioExec.execute {
            val key = safeKey(trackId)
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_owner_playlist")
                val child = ref.javaClass.getMethod("child", String::class.java).invoke(ref, key)
                child.javaClass.getMethod("removeValue").invoke(child)
            } catch (_: Throwable) {}
            try {
                val fs = Class.forName("com.google.firebase.firestore.FirebaseFirestore").getMethod("getInstance").invoke(null)
                val col = fs.javaClass.getMethod("collection", String::class.java).invoke(fs, "novapulse_owner_playlist")
                val doc = col.javaClass.getMethod("document", String::class.java).invoke(col, key)
                doc.javaClass.getMethod("delete").invoke(doc)
            } catch (_: Throwable) {}
        }
    }

    private fun pushOwnerTasteProfileToCloud(ctx: Context) {
        ioExec.execute {
            val payload = HashMap<String, Any>().apply {
                put("artists", getTopArtists(ctx, 6).joinToString("|"))
                put("moods", getTopMoods(3).joinToString("|"))
                put("primaryLang", getLanguageProfile(ctx).primaryLanguage)
                put("updatedAt", System.currentTimeMillis())
            }
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_owner_taste")
                ref.javaClass.getMethod("setValue", Any::class.java).invoke(ref, payload)
            } catch (_: Throwable) {}
        }
    }

    fun syncOwnerPlaylistFromCloud(ctx: Context) {
        ioExec.execute {
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_owner_playlist")
                val listenerCls = Class.forName("com.google.firebase.database.ValueEventListener")
                val proxy = Proxy.newProxyInstance(listenerCls.classLoader, arrayOf(listenerCls), InvocationHandler { _, method, args ->
                    if (method.name == "onDataChange" && args != null && args.isNotEmpty()) {
                        try {
                            val children = args[0].javaClass.getMethod("getChildren").invoke(args[0]) as? Iterable<*>
                            val parsed = mutableListOf<OwnerSongEntry>()
                            children?.forEach { ch ->
                                if (ch != null) {
                                    val map = ch.javaClass.getMethod("getValue").invoke(ch) as? Map<*, *>
                                    val id = map?.get("id")?.toString().orEmpty()
                                    if (id.isNotBlank() && map != null) {
                                        parsed.add(OwnerSongEntry(id, map["title"]?.toString() ?: "Untitled", map["artist"]?.toString() ?: "Unknown", map["artworkUrl"]?.toString() ?: "", map["language"]?.toString() ?: "Hindi", map["mood"]?.toString() ?: "ROMANTIC", (map["addedAt"] as? Number)?.toLong() ?: 0L, (map["playCount"] as? Number)?.toInt() ?: 1))
                                    }
                                }
                            }
                            if (parsed.isNotEmpty()) {
                                val sorted = parsed.sortedByDescending { it.addedAt }.take(60)
                                ownerPlaylistCache = sorted
                                saveLocalOwnerPlaylist(ctx, sorted)
                                notifyUiChanged()
                            }
                        } catch (_: Throwable) {}
                    }
                    null
                })
                ref.javaClass.getMethod("addListenerForSingleValueEvent", listenerCls).invoke(ref, proxy)

                val tRef = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_owner_taste")
                val tProxy = Proxy.newProxyInstance(listenerCls.classLoader, arrayOf(listenerCls), InvocationHandler { _, method, args ->
                    if (method.name == "onDataChange" && args != null && args.isNotEmpty()) {
                        try {
                            val map = args[0].javaClass.getMethod("getValue").invoke(args[0]) as? Map<*, *>
                            if (map != null) {
                                val arts = map["artists"]?.toString()?.split("|")?.filter { it.isNotBlank() }.orEmpty()
                                val mds = map["moods"]?.toString()?.split("|")?.filter { it.isNotBlank() }.orEmpty()
                                if (arts.isNotEmpty()) ownerTopArtists = arts
                                if (mds.isNotEmpty()) ownerTopMoods = mds
                            }
                        } catch (_: Throwable) {}
                    }
                    null
                })
                tRef.javaClass.getMethod("addListenerForSingleValueEvent", listenerCls).invoke(tRef, tProxy)
            } catch (_: Throwable) {}
        }
    }

    private fun normalizeArtist(raw: String): String {
        return raw.split(",", "&", "feat.", "ft.", "x ").firstOrNull()?.trim()?.lowercase(Locale.ENGLISH)?.take(32).orEmpty()
    }
}
