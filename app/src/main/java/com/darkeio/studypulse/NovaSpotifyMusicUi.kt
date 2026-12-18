package com.darkeio.studypulse

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import java.io.File
import java.util.Locale

/**
 * NovaSpotifyMusicUi v1.0 — Pure Full-Screen Spotify-Style Music Experience (0% Lag)
 * - Replaces app bottom bar with Pure Spotify Bottom Bar (Home | Search | Your Library | Rooms)
 * - Clean Top-Left Back Arrow (<-) returns directly to NovaPulse Main Page
 * - Features Owner Playlist (80%+ Cloud Sync), Language & Taste Ratio Bar (95/5 -> 60/40),
 *   Priority Up-Next Queue ("Play Next" / "Add to Queue"), Browse Categories & Floating Spotify Mini-Player!
 */
class NovaSpotifyMusicUi(
    private val activity: Activity,
    private val prefs: PrefsManager,
    private val statusBarTopPx: Int,
    private val onExitToAppHome: () -> Unit,
    private val onOpenFullPlayer: () -> Unit,
    private val onOpenLiveRooms: (Int) -> Unit,
    private val onDownloadTrack: (NovaTrack) -> Unit,
    private val onOpenApiDialog: () -> Unit,
    private val getLocalSongs: () -> List<NovaTrack>,
    private val requestLoadLocalSongs: () -> Unit
) {
    private val SP_BG = Color.parseColor("#121212")
    private val SP_CARD = Color.parseColor("#1E1E1E")
    private val SP_CARD_2 = Color.parseColor("#282828")
    private val SP_GREEN = Color.parseColor("#1DB954")
    private val SP_SUB = Color.parseColor("#B3B3B3")
    private val SP_BAR = Color.parseColor("#F40E0E0E")

    private val mainHandler = Handler(Looper.getMainLooper())
    private val d = activity.resources.displayMetrics.density
    private fun dp(v: Int): Int = (v * d).toInt()

    lateinit var rootOverlay: FrameLayout
        private set

    // 0 = Home, 1 = Search, 2 = Your Library, 3 = Owner Playlist Detail
    private var subPage = 0
    private var homeChip = "ALL"
    private var libChip = "OWNER"

    private lateinit var pageHome: ScrollView
    private lateinit var pageSearch: ScrollView
    private lateinit var pageLibrary: ScrollView
    private lateinit var pageOwnerDetail: ScrollView

    private lateinit var homeContent: LinearLayout
    private lateinit var homeFeedList: LinearLayout
    private lateinit var homeQuickGrid: LinearLayout
    private lateinit var ownerHeroStrip: LinearLayout
    private lateinit var tvOwnerHeroCount: TextView
    private lateinit var tvHomeLangPill: TextView
    private lateinit var tvFeedHeaderSub: TextView
    private lateinit var tvFeedLoader: TextView
    private lateinit var homeChipButtons: MutableMap<String, TextView>

    private lateinit var etSearch: EditText
    private lateinit var btnSearchClear: TextView
    private lateinit var searchBrowseGrid: LinearLayout
    private lateinit var searchResultsList: LinearLayout
    private lateinit var tvSearchHeading: TextView

    private lateinit var libListContainer: LinearLayout
    private lateinit var libChipButtons: MutableMap<String, TextView>
    private lateinit var ownerDetailList: LinearLayout
    private lateinit var tvOwnerDetailSub: TextView

    // Spotify Floating Mini-Player + Bottom Nav
    private lateinit var miniBar: LinearLayout
    private lateinit var ivMiniCover: ImageView
    private lateinit var tvMiniTitle: TextView
    private lateinit var tvMiniArtist: TextView
    private lateinit var btnMiniPlay: ImageView
    private lateinit var miniProgressFill: View
    private lateinit var miniProgressTrack: FrameLayout

    private val navTabs = LinkedHashMap<Int, Pair<ImageView, TextView>>()

    private data class SpRowHolder(
        val trackId: String,
        val titleTv: TextView,
        val eqDot: View
    )

    private val homeRowHolders = LinkedHashMap<String, SpRowHolder>()
    private val searchRowHolders = LinkedHashMap<String, SpRowHolder>()
    private val libRowHolders = LinkedHashMap<String, SpRowHolder>()

    private var feedTracks = mutableListOf<NovaTrack>()
    private var feedBatchIdx = 0
    private var isFetchingFeed = false
    private var activeSearchQuery = ""
    private var hasLoadedInitialFeed = false

    private val miniProgressTicker = object : Runnable {
        override fun run() {
            if (rootOverlay.visibility == View.VISIBLE && NovaMusicEngine.isPlaying) {
                val pos = NovaMusicEngine.getCurrentPositionMs()
                val dur = NovaMusicEngine.getDurationMs().coerceAtLeast(1)
                val frac = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                val fullW = miniProgressTrack.width
                if (fullW > 0) {
                    val lp = miniProgressFill.layoutParams
                    lp.width = (fullW * frac).toInt().coerceAtLeast(dp(4))
                    miniProgressFill.layoutParams = lp
                }
                mainHandler.postDelayed(this, 800L)
            }
        }
    }

    private val tasteListener: () -> Unit = {
        if (::rootOverlay.isInitialized && rootOverlay.visibility == View.VISIBLE) {
            refreshHeaderAndOwnerCard()
            if (subPage == 2 && libChip == "QUEUE") renderLibraryContent()
            if (subPage == 3) renderOwnerPlaylistDetail()
        }
    }

    private val playbackListener: (NovaTrack?, Boolean) -> Unit = { track, playing ->
        mainHandler.post {
            if (!::rootOverlay.isInitialized) return@post
            updateMiniPlayer(track, playing)
            patchRowsInPlace(homeRowHolders, track?.id)
            patchRowsInPlace(searchRowHolders, track?.id)
            patchRowsInPlace(libRowHolders, track?.id)
        }
    }

    private fun resolveTopInsetPx(): Int {
        if (statusBarTopPx > 0) return statusBarTopPx
        val resId = activity.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) activity.resources.getDimensionPixelSize(resId) else dp(28)
    }

    fun build(parentFrame: FrameLayout, insertBefore: View): FrameLayout {
        rootOverlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(SP_BG)
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        val topSafe = resolveTopInsetPx()

        val shell = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val pageHost = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        pageHome = buildHomePage(topSafe)
        pageSearch = buildSearchPage(topSafe)
        pageLibrary = buildLibraryPage(topSafe)
        pageOwnerDetail = buildOwnerDetailPage(topSafe)

        pageHost.addView(pageHome)
        pageHost.addView(pageSearch)
        pageHost.addView(pageLibrary)
        pageHost.addView(pageOwnerDetail)

        shell.addView(pageHost)
        shell.addView(buildSpotifyMiniPlayer())
        shell.addView(buildSpotifyBottomBar())

        rootOverlay.addView(shell)

        val idx = parentFrame.indexOfChild(insertBefore).coerceAtLeast(0)
        parentFrame.addView(rootOverlay, idx)

        NovaSpotifyTasteEngine.addUiListener(tasteListener)
        NovaMusicEngine.addListener(playbackListener)
        return rootOverlay
    }

    fun show(initialSubPage: Int = 0) {
        rootOverlay.visibility = View.VISIBLE
        switchSubPage(initialSubPage)
        refreshHeaderAndOwnerCard()
        updateMiniPlayer(NovaMusicEngine.currentTrack, NovaMusicEngine.isPlaying)
        if (!hasLoadedInitialFeed) {
            hasLoadedInitialFeed = true
            loadFreshHomeFeed(reset = true)
        }
        val lp = NovaSpotifyTasteEngine.getLanguageProfile(activity)
        if (!lp.hasChosenLanguage) {
            mainHandler.postDelayed({
                if (rootOverlay.visibility == View.VISIBLE) showLanguageAndTasteDialog()
            }, 350L)
        }
    }

    fun openOwnerPlaylist() {
        show(initialSubPage = 3)
    }

    fun hide() {
        mainHandler.removeCallbacks(miniProgressTicker)
        if (::rootOverlay.isInitialized) {
            rootOverlay.visibility = View.GONE
        }
    }

    fun handleBackPress(): Boolean {
        if (!::rootOverlay.isInitialized || rootOverlay.visibility != View.VISIBLE) return false
        if (subPage != 0) {
            switchSubPage(0)
            return true
        }
        onExitToAppHome()
        return true
    }

    fun destroy() {
        mainHandler.removeCallbacks(miniProgressTicker)
        NovaSpotifyTasteEngine.removeUiListener(tasteListener)
        NovaMusicEngine.removeListener(playbackListener)
    }

    // ================= SUB-PAGE 0: PURE SPOTIFY HOME =================

    private fun buildHomePage(topSafe: Int): ScrollView {
        val sv = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FF193524"), SP_BG, SP_BG)
            )
        }

        homeContent = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), topSafe + dp(8), dp(14), dp(22))
        }

        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46))
        }

        val btnBackApp = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(8) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#38FFFFFF"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
                setImageDrawable(SpGlyph("back", Color.WHITE))
            })
            setOnClickListener { onExitToAppHome() }
        }
        topRow.addView(btnBackApp)

        homeChipButtons = LinkedHashMap()
        val chipRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        for ((key, lbl) in listOf("ALL" to "All", "MUSIC" to "Music", "OWNER" to "Owner's Pick", "VIBE" to "Vibe Mix")) {
            val tv = TextView(activity).apply {
                text = lbl
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(14), dp(7), dp(14), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(7)
                }
                setOnClickListener {
                    homeChip = key
                    styleHomeChips()
                    when (key) {
                        "OWNER" -> switchSubPage(3)
                        "VIBE" -> loadVibeMixIntoFeed()
                        else -> loadFreshHomeFeed(reset = true)
                    }
                }
            }
            homeChipButtons[key] = tv
            chipRow.addView(tv)
        }
        val chipScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(chipRow)
        }
        topRow.addView(chipScroll)

        tvHomeLangPill = TextView(activity).apply {
            text = "HI"
            setTextColor(Color.BLACK)
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(SP_GREEN)
            }
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(6)
            }
            setOnClickListener { showLanguageAndTasteDialog() }
        }
        topRow.addView(tvHomeLangPill)
        homeContent.addView(topRow)
        styleHomeChips()

        homeQuickGrid = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(14)
            }
        }
        homeContent.addView(homeQuickGrid)
        renderSpotifyQuickGrid()

        // Featured "Owner Playlist" Hero Section
        val ownerCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FF1D3B2A"), Color.parseColor("#FF171717"))
            ).apply {
                cornerRadius = dp(14).toFloat()
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(16)
            }
        }
        val ownerHead = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val ownerTextCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        ownerTextCol.addView(TextView(activity).apply {
            text = "OWNER PLAYLIST"
            setTextColor(SP_GREEN)
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.12f
        })
        ownerTextCol.addView(TextView(activity).apply {
            text = "Owner's 80%+ Picks"
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
        })
        tvOwnerHeroCount = TextView(activity).apply {
            text = "Synced live • Everyone can listen"
            setTextColor(SP_SUB)
            textSize = 11.5f
        }
        ownerTextCol.addView(tvOwnerHeroCount)

        val btnPlayOwner = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(46), dp(46))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SP_GREEN) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                setImageResource(R.drawable.ic_play)
                setColorFilter(Color.BLACK)
            })
            setOnClickListener {
                val list = NovaSpotifyTasteEngine.getOwnerPlaylist()
                if (list.isNotEmpty()) {
                    NovaSpotifyTasteEngine.playOwnerPlaylistEntry(activity, list.first()) { msg ->
                        Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(activity, "Owner Playlist will auto-fill when Owner listens 80%+ of songs!", Toast.LENGTH_SHORT).show()
                }
            }
        }
        ownerHead.addView(ownerTextCol)
        ownerHead.addView(btnPlayOwner)
        ownerCard.addView(ownerHead)

        ownerHeroStrip = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        ownerCard.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
            addView(ownerHeroStrip)
        })
        ownerCard.setOnClickListener { switchSubPage(3) }
        homeContent.addView(ownerCard)

        // Made For You / Smart Taste Feed Header
        val feedHead = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(20)
            }
        }
        val fhCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        fhCol.addView(TextView(activity).apply {
            text = "Made For You"
            setTextColor(Color.WHITE)
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
        })
        tvFeedHeaderSub = TextView(activity).apply {
            text = NovaSpotifyTasteEngine.getTasteBadgeText(activity)
            setTextColor(SP_SUB)
            textSize = 11.5f
        }
        fhCol.addView(tvFeedHeaderSub)

        val btnQueueQuick = TextView(activity).apply {
            text = "Queue"
            setTextColor(Color.WHITE)
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(SP_CARD_2)
            }
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setOnClickListener { showQueueBottomDialog() }
        }
        feedHead.addView(fhCol)
        feedHead.addView(btnQueueQuick)
        homeContent.addView(feedHead)

        homeFeedList = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
        }
        homeContent.addView(homeFeedList)

        tvFeedLoader = TextView(activity).apply {
            text = "Load more songs for your taste..."
            setTextColor(SP_GREEN)
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(SP_CARD)
            }
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
            setOnClickListener { loadFreshHomeFeed(reset = false) }
        }
        homeContent.addView(tvFeedLoader)

        sv.addView(homeContent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            sv.setOnScrollChangeListener { _, _, scrollY, _, _ ->
                if (subPage != 0 || isFetchingFeed) return@setOnScrollChangeListener
                if (homeContent.measuredHeight > 0 && (scrollY + sv.height) >= (homeContent.measuredHeight - dp(420))) {
                    loadFreshHomeFeed(reset = false)
                }
            }
        }
        return sv
    }

    private fun styleHomeChips() {
        for ((k, tv) in homeChipButtons) {
            val sel = homeChip == k
            tv.setTextColor(if (sel) Color.BLACK else Color.WHITE)
            tv.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(if (sel) SP_GREEN else SP_CARD_2)
            }
        }
    }

    private fun renderSpotifyQuickGrid() {
        homeQuickGrid.removeAllViews()
        val tiles = listOf(
            Triple("Owner Playlist", "#1DB954") { switchSubPage(3) },
            Triple("Liked Songs", "#6D28D9") { libChip = "LIKED"; switchSubPage(2) },
            Triple("Up Next Queue", "#0284C7") { showQueueBottomDialog() },
            Triple("Offline Ready", "#059669") { libChip = "OFFLINE"; switchSubPage(2) },
            Triple("Phone Music", "#D97706") { libChip = "LOCAL"; requestLoadLocalSongs(); switchSubPage(2) },
            Triple("Live Rooms", "#E11D48") { onOpenLiveRooms(0) }
        )
        for (rowIdx in 0 until 3) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(54)).apply {
                    if (rowIdx > 0) topMargin = dp(8)
                }
            }
            for (colIdx in 0 until 2) {
                val (title, colorHex, action) = tiles[rowIdx * 2 + colIdx]
                val card = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(6).toFloat()
                        setColor(SP_CARD_2)
                    }
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        if (colIdx == 0) marginEnd = dp(8)
                    }
                    setOnClickListener { action() }
                }
                val colorBox = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(54), dp(54))
                    background = GradientDrawable().apply {
                        cornerRadii = floatArrayOf(dp(6).toFloat(), dp(6).toFloat(), 0f, 0f, 0f, 0f, dp(6).toFloat(), dp(6).toFloat())
                        setColor(Color.parseColor(colorHex))
                    }
                    addView(TextView(activity).apply {
                        text = title.take(1)
                        setTextColor(Color.WHITE)
                        textSize = 18f
                        setTypeface(null, Typeface.BOLD)
                        gravity = Gravity.CENTER
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    })
                }
                val tvTitle = TextView(activity).apply {
                    text = title
                    setTextColor(Color.WHITE)
                    textSize = 12.2f
                    setTypeface(null, Typeface.BOLD)
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(dp(9), 0, dp(8), 0)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                card.addView(colorBox)
                card.addView(tvTitle)
                row.addView(card)
            }
            homeQuickGrid.addView(row)
        }
    }

    private fun refreshHeaderAndOwnerCard() {
        val lp = NovaSpotifyTasteEngine.getLanguageProfile(activity)
        tvHomeLangPill.text = if (lp.secondaryLanguage.isNotBlank()) {
            "${lp.primaryLanguage.take(2).uppercase(Locale.ENGLISH)} ${lp.primaryPct}/${lp.secondaryPct}"
        } else {
            lp.primaryLanguage.take(3).uppercase(Locale.ENGLISH)
        }
        tvFeedHeaderSub.text = NovaSpotifyTasteEngine.getTasteBadgeText(activity)

        val ownerSongs = NovaSpotifyTasteEngine.getOwnerPlaylist()
        val ownerTag = if (NovaCloudHub.isCurrentUserAdmin()) " • Auto-adds your 80%+ songs" else " • Tap to listen"
        tvOwnerHeroCount.text = "${ownerSongs.size} songs$ownerTag"

        ownerHeroStrip.removeAllViews()
        if (ownerSongs.isEmpty()) {
            ownerHeroStrip.addView(TextView(activity).apply {
                text = "Owner Playlist is warming up — songs listened 80%+ appear here for everyone."
                setTextColor(SP_SUB)
                textSize = 11.5f
            })
            return
        }
        for (entry in ownerSongs.take(10)) {
            val item = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(dp(110), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(10)
                }
                setOnClickListener {
                    NovaSpotifyTasteEngine.playOwnerPlaylistEntry(activity, entry) { msg ->
                        Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(110), dp(110))
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            clipRounded(iv, 8)
            loadThumb(iv, entry.artworkUrl.ifBlank { null }, 180)
            item.addView(iv)
            item.addView(TextView(activity).apply {
                text = entry.title
                setTextColor(Color.WHITE)
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(6), 0, 0)
            })
            item.addView(TextView(activity).apply {
                text = entry.artist
                setTextColor(SP_SUB)
                textSize = 10.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            ownerHeroStrip.addView(item)
        }
    }

    private fun loadFreshHomeFeed(reset: Boolean) {
        if (isFetchingFeed) return
        isFetchingFeed = true
        if (reset) {
            feedTracks.clear()
            homeFeedList.removeAllViews()
            homeRowHolders.clear()
            feedBatchIdx = 0
        }
        tvFeedLoader.text = "Loading fresh songs..."

        val exclude = feedTracks.map { it.id }.toSet()
        val idxNow = feedBatchIdx++
        NovaSpotifyTasteEngine.fetchSmartTasteBatch(activity, exclude, idxNow) { batch ->
            isFetchingFeed = false
            if (batch.isNotEmpty()) {
                feedTracks.addAll(batch)
                appendSpotifyRows(homeFeedList, batch, homeRowHolders, feedTracks)
                tvFeedLoader.text = "Scroll or tap for more songs..."
            } else {
                tvFeedLoader.text = "Tap to load next mix..."
            }
        }
    }

    private fun loadVibeMixIntoFeed() {
        isFetchingFeed = true
        feedTracks.clear()
        homeFeedList.removeAllViews()
        homeRowHolders.clear()
        tvFeedLoader.text = "Building your Vibe Mix..."
        NovaMusicEngine.fetchPersonalizedVibeMix(activity, emptySet()) { raw, title ->
            isFetchingFeed = false
            val filtered = raw.filter { NovaSpotifyTasteEngine.isTrackAllowedByLanguageAndQuality(activity, it) }
            val finalList = if (filtered.isNotEmpty()) filtered else raw
            feedTracks.addAll(finalList)
            tvFeedHeaderSub.text = "$title • ${NovaSpotifyTasteEngine.getTasteBadgeText(activity)}"
            appendSpotifyRows(homeFeedList, finalList, homeRowHolders, feedTracks)
            tvFeedLoader.text = "Scroll for more songs..."
        }
    }

    // ================= SUB-PAGE 1: PURE SPOTIFY SEARCH =================

    private fun buildSearchPage(topSafe: Int): ScrollView {
        val sv = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            visibility = View.GONE
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setBackgroundColor(SP_BG)
        }

        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), topSafe + dp(10), dp(14), dp(22))
        }

        val headRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val btnBack = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(10) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SP_CARD_2) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                setImageDrawable(SpGlyph("back", Color.WHITE))
            })
            setOnClickListener { onExitToAppHome() }
        }
        headRow.addView(btnBack)
        headRow.addView(TextView(activity).apply {
            text = "Search"
            setTextColor(Color.WHITE)
            textSize = 23f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        headRow.addView(TextView(activity).apply {
            text = "API"
            setTextColor(SP_SUB)
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(SP_CARD_2) }
            setPadding(dp(11), dp(6), dp(11), dp(6))
            setOnClickListener { onOpenApiDialog() }
        })
        col.addView(headRow)

        val searchPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(Color.WHITE) }
            setPadding(dp(12), dp(2), dp(10), dp(2))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)).apply {
                topMargin = dp(14)
            }
        }
        searchPill.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(10) }
            setImageDrawable(SpGlyph("search", Color.parseColor("#121212")))
        })
        etSearch = EditText(activity).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            background = null
            hint = "What do you want to listen to?"
            setHintTextColor(Color.parseColor("#535353"))
            setTextColor(Color.parseColor("#121212"))
            textSize = 14f
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    runSpotifySearch(text.toString())
                    true
                } else false
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                    val empty = s.isNullOrBlank()
                    btnSearchClear.visibility = if (empty) View.GONE else View.VISIBLE
                    if (empty) {
                        searchBrowseGrid.visibility = View.VISIBLE
                        searchResultsList.visibility = View.GONE
                        tvSearchHeading.text = "Browse All"
                    }
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        btnSearchClear = TextView(activity).apply {
            text = "✕"
            setTextColor(Color.parseColor("#121212"))
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(8), dp(4), dp(6), dp(4))
            visibility = View.GONE
            setOnClickListener { etSearch.setText("") }
        }
        searchPill.addView(etSearch)
        searchPill.addView(btnSearchClear)
        col.addView(searchPill)

        tvSearchHeading = TextView(activity).apply {
            text = "Browse All"
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(16), 0, dp(10))
        }
        col.addView(tvSearchHeading)

        searchBrowseGrid = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val browseCats = listOf(
            Triple("Hindi Hits", "#E13300", "top hindi hits 2026"),
            Triple("Punjabi Vibes", "#1E3264", "latest punjabi hits"),
            Triple("Sad & Soul", "#477D95", "arijit singh sad hindi"),
            Triple("Chill & Lo-Fi", "#0D73EC", "anuv jain chill acoustic"),
            Triple("Party Beats", "#8D67AB", "bollywood party dance hits"),
            Triple("Hip-Hop & Rap", "#BC5900", "seedhe maut raftaar divine rap"),
            Triple("English Pop", "#148A08", "the weeknd english pop hits"),
            Triple("Live Radio", "#B02897", "__RADIO__")
        )
        for (r in 0 until 4) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(88)).apply {
                    if (r > 0) topMargin = dp(10)
                }
            }
            for (cIdx in 0 until 2) {
                val (lbl, bgHex, query) = browseCats[r * 2 + cIdx]
                val card = FrameLayout(activity).apply {
                    background = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(Color.parseColor(bgHex))
                    }
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        if (cIdx == 0) marginEnd = dp(10)
                    }
                    setOnClickListener {
                        if (query == "__RADIO__") onOpenLiveRooms(1)
                        else {
                            etSearch.setText(query)
                            runSpotifySearch(query)
                        }
                    }
                }
                card.addView(TextView(activity).apply {
                    text = lbl
                    setTextColor(Color.WHITE)
                    textSize = 15.5f
                    setTypeface(null, Typeface.BOLD)
                })
                row.addView(card)
            }
            searchBrowseGrid.addView(row)
        }
        col.addView(searchBrowseGrid)

        searchResultsList = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        col.addView(searchResultsList)

        sv.addView(col)
        return sv
    }

    private fun runSpotifySearch(raw: String) {
        val q = raw.trim()
        if (q.isEmpty()) return
        activeSearchQuery = q
        searchBrowseGrid.visibility = View.GONE
        searchResultsList.visibility = View.VISIBLE
        searchResultsList.removeAllViews()
        searchRowHolders.clear()
        tvSearchHeading.text = "Searching \"$q\"..."

        NovaMusicEngine.searchOnlineJioSaavnPaged(activity, q, 1) { res ->
            if (activeSearchQuery != q) return@searchOnlineJioSaavnPaged
            val clean = res.filterNot { NovaSpotifyTasteEngine.isJunkOrPoetryTrack(it) }
            val shown = if (clean.isNotEmpty()) clean else res
            tvSearchHeading.text = "Top Results (${shown.size})"
            if (shown.isEmpty()) {
                searchResultsList.addView(TextView(activity).apply {
                    text = "No songs found. Try another keyword."
                    setTextColor(SP_SUB)
                    textSize = 13f
                    setPadding(0, dp(14), 0, dp(14))
                })
            } else {
                appendSpotifyRows(searchResultsList, shown, searchRowHolders, shown)
            }
        }
    }

    // ================= SUB-PAGE 2: YOUR LIBRARY + LIVE QUEUE =================

    private fun buildLibraryPage(topSafe: Int): ScrollView {
        val sv = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            visibility = View.GONE
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setBackgroundColor(SP_BG)
        }
        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), topSafe + dp(10), dp(14), dp(22))
        }

        val head = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val btnBack = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(10) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SP_CARD_2) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                setImageDrawable(SpGlyph("back", Color.WHITE))
            })
            setOnClickListener { onExitToAppHome() }
        }
        head.addView(btnBack)
        head.addView(TextView(activity).apply {
            text = "Your Library"
            setTextColor(Color.WHITE)
            textSize = 23f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        col.addView(head)

        libChipButtons = LinkedHashMap()
        val chipRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        for ((k, lbl) in listOf("OWNER" to "Owner Playlist", "LIKED" to "Liked", "QUEUE" to "Up Next Queue", "OFFLINE" to "Offline", "LOCAL" to "Phone")) {
            val tv = TextView(activity).apply {
                text = lbl
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(14), dp(7), dp(14), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(7)
                }
                setOnClickListener {
                    libChip = k
                    if (k == "LOCAL") requestLoadLocalSongs()
                    renderLibraryContent()
                }
            }
            libChipButtons[k] = tv
            chipRow.addView(tv)
        }
        col.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12); bottomMargin = dp(10)
            }
            addView(chipRow)
        })

        libListContainer = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        col.addView(libListContainer)
        sv.addView(col)
        return sv
    }

    private fun renderLibraryContent() {
        for ((k, tv) in libChipButtons) {
            val sel = libChip == k
            tv.setTextColor(if (sel) Color.BLACK else Color.WHITE)
            tv.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(if (sel) SP_GREEN else SP_CARD_2)
            }
        }
        libListContainer.removeAllViews()
        libRowHolders.clear()

        when (libChip) {
            "OWNER" -> {
                val entries = NovaSpotifyTasteEngine.getOwnerPlaylist()
                renderOwnerEntriesInto(libListContainer, entries)
            }
            "LIKED" -> {
                val liked = prefs.getLikedTracks()
                if (liked.isEmpty()) addEmptyNote(libListContainer, "No Liked Songs yet. Tap ♥ on any song!")
                else appendSpotifyRows(libListContainer, liked, libRowHolders, liked)
            }
            "OFFLINE" -> {
                val off = LinkedHashMap<String, NovaTrack>()
                prefs.getRecentTracks().filter { NovaMusicEngine.isTrackCachedOffline(activity, it) }.forEach { off[it.id] = it }
                getLocalSongs().forEach { off[it.id] = it }
                val list = off.values.toList()
                if (list.isEmpty()) addEmptyNote(libListContainer, "No Offline / Local songs ready yet.")
                else appendSpotifyRows(libListContainer, list, libRowHolders, list)
            }
            "LOCAL" -> {
                val loc = getLocalSongs()
                if (loc.isEmpty()) addEmptyNote(libListContainer, "No local MP3 files found on device.")
                else appendSpotifyRows(libListContainer, loc, libRowHolders, loc)
            }
            "QUEUE" -> {
                val manual = NovaSpotifyTasteEngine.getManualQueue()
                val smart = NovaSpotifyTasteEngine.getSmartUpNextPreview()
                libListContainer.addView(TextView(activity).apply {
                    text = "NEXT IN YOUR QUEUE (${manual.size})"
                    setTextColor(SP_GREEN)
                    textSize = 11f
                    setTypeface(null, Typeface.BOLD)
                    setPadding(0, dp(4), 0, dp(6))
                })
                if (manual.isEmpty()) {
                    addEmptyNote(libListContainer, "Your queue is empty. Tap '+Q' or '⋮' on any song -> Play Next / Add to Queue!")
                } else {
                    manual.forEachIndexed { idx, t ->
                        val row = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(dp(4), dp(8), dp(4), dp(8))
                            setOnClickListener {
                                NovaSpotifyTasteEngine.removeFromManualQueue(idx)
                                NovaSpotifyTasteEngine.playTrackWithSmartQueue(activity, t)
                            }
                        }
                        val col = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        }
                        col.addView(TextView(activity).apply { text = "${idx + 1}. ${t.title}"; setTextColor(Color.WHITE); textSize = 13.5f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                        col.addView(TextView(activity).apply { text = t.artist; setTextColor(SP_SUB); textSize = 11f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                        val btnRem = TextView(activity).apply {
                            text = "✕"
                            setTextColor(SP_SUB)
                            textSize = 15f
                            setPadding(dp(12), dp(6), dp(8), dp(6))
                            setOnClickListener { NovaSpotifyTasteEngine.removeFromManualQueue(idx) }
                        }
                        row.addView(col); row.addView(btnRem)
                        libListContainer.addView(row)
                    }
                }
                if (smart.isNotEmpty()) {
                    libListContainer.addView(TextView(activity).apply {
                        text = "SMART AUTO-NEXT (${NovaSpotifyTasteEngine.getTasteBadgeText(activity)})"
                        setTextColor(SP_SUB)
                        textSize = 11f
                        setTypeface(null, Typeface.BOLD)
                        setPadding(0, dp(14), 0, dp(6))
                    })
                    appendSpotifyRows(libListContainer, smart, libRowHolders, smart)
                }
            }
        }
    }

    // ================= SUB-PAGE 3: FULL OWNER PLAYLIST PAGE =================

    private fun buildOwnerDetailPage(topSafe: Int): ScrollView {
        val sv = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            visibility = View.GONE
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FF1D4D30"), SP_BG, SP_BG)
            )
        }
        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), topSafe + dp(10), dp(14), dp(24))
        }
        val backBtn = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#44000000")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
                setImageDrawable(SpGlyph("back", Color.WHITE))
            })
            setOnClickListener { switchSubPage(0) }
        }
        col.addView(backBtn)

        col.addView(TextView(activity).apply {
            text = "Owner Playlist"
            setTextColor(Color.WHITE)
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(14), 0, dp(4))
        })
        tvOwnerDetailSub = TextView(activity).apply {
            text = "Curated automatically from Owner's 80%+ listens • Public to all NovaPulse users"
            setTextColor(SP_SUB)
            textSize = 12f
        }
        col.addView(tvOwnerDetailSub)

        ownerDetailList = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(14)
            }
        }
        col.addView(ownerDetailList)
        sv.addView(col)
        return sv
    }

    private fun renderOwnerPlaylistDetail() {
        ownerDetailList.removeAllViews()
        val entries = NovaSpotifyTasteEngine.getOwnerPlaylist()
        tvOwnerDetailSub.text = "${entries.size} songs • Auto-synced when Owner listens 80%+"
        renderOwnerEntriesInto(ownerDetailList, entries)
    }

    private fun renderOwnerEntriesInto(container: LinearLayout, entries: List<NovaSpotifyTasteEngine.OwnerSongEntry>) {
        if (entries.isEmpty()) {
            addEmptyNote(container, "Owner Playlist is empty right now. Play any online song to 80%+ (as Owner) and it will sync here for all users!")
            return
        }
        val isAdmin = NovaCloudHub.isCurrentUserAdmin()
        for (e in entries) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(7), 0, dp(7))
                setOnClickListener {
                    NovaSpotifyTasteEngine.playOwnerPlaylistEntry(activity, e) { msg ->
                        Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(11) }
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            clipRounded(iv, 5)
            loadThumb(iv, e.artworkUrl.ifBlank { null }, 120)

            val tCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            tCol.addView(TextView(activity).apply {
                text = e.title
                setTextColor(if (NovaMusicEngine.currentTrack?.id == e.id) SP_GREEN else Color.WHITE)
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            tCol.addView(TextView(activity).apply {
                text = "${e.artist}  •  ${e.language}"
                setTextColor(SP_SUB)
                textSize = 11.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            row.addView(iv)
            row.addView(tCol)

            if (isAdmin) {
                row.addView(TextView(activity).apply {
                    text = "✕"
                    setTextColor(SP_SUB)
                    textSize = 14f
                    setPadding(dp(12), dp(8), dp(6), dp(8))
                    setOnClickListener {
                        NovaSpotifyTasteEngine.removeTrackFromOwnerPlaylist(activity, e.id)
                    }
                })
            }
            container.addView(row)
        }
    }

    // ================= ZERO-LAG SPOTIFY TRACK ROWS + 3-DOT QUEUE MENU =================

    private fun appendSpotifyRows(
        container: LinearLayout,
        tracks: List<NovaTrack>,
        holderMap: LinkedHashMap<String, SpRowHolder>,
        contextQueue: List<NovaTrack>
    ) {
        val activeId = NovaMusicEngine.currentTrack?.id
        for (track in tracks) {
            val isNow = track.id == activeId
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(7), 0, dp(7))
                setOnClickListener {
                    if (NovaMusicEngine.currentTrack?.id == track.id) {
                        NovaMusicEngine.togglePlayPause(activity)
                    } else {
                        NovaSpotifyTasteEngine.playTrackWithSmartQueue(activity, track, contextQueue)
                    }
                }
            }

            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(11) }
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            clipRounded(iv, 5)
            loadThumb(iv, resolveArt(track), 120)

            val tCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(4)
                }
            }
            val titleRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val eqDot = View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(6) }
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SP_GREEN) }
                visibility = if (isNow) View.VISIBLE else View.GONE
            }
            val tvTitle = TextView(activity).apply {
                text = track.title
                setTextColor(if (isNow) SP_GREEN else Color.WHITE)
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            titleRow.addView(eqDot)
            titleRow.addView(tvTitle)

            val lang = NovaSpotifyTasteEngine.detectLanguage(track.title, track.artist)
            val tagStr = if (lang != "UNKNOWN") " • $lang" else ""
            tCol.addView(titleRow)
            tCol.addView(TextView(activity).apply {
                text = "${track.artist}$tagStr"
                setTextColor(SP_SUB)
                textSize = 11.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(2), 0, 0)
            })

            val btnAddQ = TextView(activity).apply {
                text = "+Q"
                setTextColor(Color.WHITE)
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(SP_CARD_2)
                }
                setPadding(dp(8), dp(5), dp(8), dp(5))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(4)
                }
                setOnClickListener {
                    val pos = NovaSpotifyTasteEngine.addToQueue(track)
                    Toast.makeText(activity, "Added to Queue (#$pos): ${track.title}", Toast.LENGTH_SHORT).show()
                }
            }

            val btnMore = TextView(activity).apply {
                text = "⋮"
                setTextColor(SP_SUB)
                textSize = 19f
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(10), dp(4), dp(6), dp(4))
                setOnClickListener { showTrackOptionsDialog(track) }
            }

            row.addView(iv)
            row.addView(tCol)
            row.addView(btnAddQ)
            row.addView(btnMore)
            container.addView(row)

            holderMap[track.id] = SpRowHolder(track.id, tvTitle, eqDot)
        }
    }

    private fun patchRowsInPlace(map: LinkedHashMap<String, SpRowHolder>, activeId: String?) {
        for ((id, h) in map) {
            val active = id == activeId
            h.titleTv.setTextColor(if (active) SP_GREEN else Color.WHITE)
            h.eqDot.visibility = if (active) View.VISIBLE else View.GONE
        }
    }

    private fun showTrackOptionsDialog(track: NovaTrack) {
        val liked = prefs.isTrackLiked(track.id)
        val options = mutableListOf(
            "Play Next (Next Song in Queue)",
            "Add to Queue",
            if (liked) "Remove from Liked Songs" else "Add to Liked Songs",
            "Less Like This (Hide & Tune Taste)"
        )
        if (!track.isLocal) options.add("Save MP3 to Device")

        AlertDialog.Builder(activity)
            .setTitle("${track.title}\n${track.artist}")
            .setItems(options.toTypedArray()) { _, which ->
                when (which) {
                    0 -> {
                        NovaSpotifyTasteEngine.playNextInQueue(track)
                        Toast.makeText(activity, "Playing Next: ${track.title}", Toast.LENGTH_SHORT).show()
                    }
                    1 -> {
                        val n = NovaSpotifyTasteEngine.addToQueue(track)
                        Toast.makeText(activity, "Added to Queue (#$n)", Toast.LENGTH_SHORT).show()
                    }
                    2 -> {
                        val nowLiked = prefs.toggleLikedTrack(track)
                        NovaSpotifyTasteEngine.recordExplicitLike(activity, track, nowLiked)
                        Toast.makeText(activity, if (nowLiked) "Saved to Liked Songs" else "Removed from Liked", Toast.LENGTH_SHORT).show()
                    }
                    3 -> {
                        NovaSpotifyTasteEngine.recordLessLikeThis(activity, track)
                        Toast.makeText(activity, "Hidden — Taste Engine updated!", Toast.LENGTH_SHORT).show()
                    }
                    4 -> onDownloadTrack(track)
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    fun showQueueBottomDialog() {
        val manual = NovaSpotifyTasteEngine.getManualQueue()
        val smart = NovaSpotifyTasteEngine.getSmartUpNextPreview()
        val labels = mutableListOf<String>()
        manual.forEachIndexed { idx, t -> labels.add("[QUEUE #${idx + 1}] ${t.title} — ${t.artist}") }
        smart.take(10).forEach { t -> labels.add("[AUTO] ${t.title} — ${t.artist}") }

        if (labels.isEmpty()) {
            Toast.makeText(activity, "Queue empty — tap '+Q' on any song to queue it next!", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(activity)
            .setTitle("Up Next Queue (${manual.size} Queued)")
            .setItems(labels.toTypedArray()) { _, which ->
                if (which < manual.size) {
                    val t = manual[which]
                    NovaSpotifyTasteEngine.removeFromManualQueue(which)
                    NovaSpotifyTasteEngine.playTrackWithSmartQueue(activity, t)
                } else {
                    val sIdx = which - manual.size
                    smart.getOrNull(sIdx)?.let { NovaSpotifyTasteEngine.playTrackWithSmartQueue(activity, it) }
                }
            }
            .setNeutralButton("Clear Queue") { _, _ ->
                NovaSpotifyTasteEngine.clearManualQueue()
                Toast.makeText(activity, "Manual Queue cleared", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    fun showLanguageAndTasteDialog() {
        val lp = NovaSpotifyTasteEngine.getLanguageProfile(activity)
        val mood = NovaSpotifyTasteEngine.moodLabel(NovaSpotifyTasteEngine.getActiveMoodCode(activity))
        val ratioInfo = if (lp.secondaryLanguage.isNotBlank()) {
            "1st: ${lp.primaryLanguage} (${lp.primaryPct}%)  |  2nd: ${lp.secondaryLanguage} (${lp.secondaryPct}%)\nAuto-adapts 95/5 -> 60/40 max • Other languages blocked!"
        } else {
            "1st: ${lp.primaryLanguage} (100%)\nListen 40%+ in any other language to auto-add 2nd language (starts 95/5, max 60/40)!"
        }
        val langs = NovaSpotifyTasteEngine.SUPPORTED_LANGUAGES.toTypedArray()
        val checked = langs.indexOfFirst { it.equals(lp.primaryLanguage, true) }.coerceAtLeast(0)

        AlertDialog.Builder(activity)
            .setTitle("Language & Taste Engine\nMood: $mood\n$ratioInfo")
            .setSingleChoiceItems(langs, checked) { dlg, which ->
                val chosen = langs[which]
                NovaSpotifyTasteEngine.setPrimaryLanguage(activity, chosen)
                refreshHeaderAndOwnerCard()
                loadFreshHomeFeed(reset = true)
                Toast.makeText(activity, "Primary Language set to $chosen!", Toast.LENGTH_SHORT).show()
                dlg.dismiss()
            }
            .setNeutralButton("Reset Taste") { _, _ ->
                NovaSpotifyTasteEngine.resetTasteProfile(activity)
                refreshHeaderAndOwnerCard()
                loadFreshHomeFeed(reset = true)
                Toast.makeText(activity, "Taste reset!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Done", null)
            .show()
    }

    // ================= SPOTIFY FLOATING MINI-PLAYER + SPOTIFY BOTTOM BAR =================

    private fun buildSpotifyMiniPlayer(): LinearLayout {
        miniBar = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#FF262626"))
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(dp(8), dp(2), dp(8), dp(6))
            }
            setOnClickListener { onOpenFullPlayer() }
        }

        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(7), dp(8), dp(7))
        }
        ivMiniCover = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        clipRounded(ivMiniCover, 4)

        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        tvMiniTitle = TextView(activity).apply { text = "Nothing Playing"; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        tvMiniArtist = TextView(activity).apply { text = ""; setTextColor(SP_SUB); textSize = 11f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        col.addView(tvMiniTitle); col.addView(tvMiniArtist)

        btnMiniPlay = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(4) }
            setPadding(dp(7), dp(7), dp(7), dp(7))
            setImageResource(R.drawable.ic_play)
            setColorFilter(Color.WHITE)
            setOnClickListener { NovaMusicEngine.togglePlayPause(activity) }
        }
        val btnMiniNext = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
            setPadding(dp(6), dp(6), dp(6), dp(6))
            setImageResource(android.R.drawable.ic_media_next)
            setColorFilter(Color.WHITE)
            setOnClickListener { NovaSpotifyTasteEngine.playNextSmartOrQueued(activity) }
        }
        row.addView(ivMiniCover); row.addView(col); row.addView(btnMiniPlay); row.addView(btnMiniNext)

        miniProgressTrack = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(2)).apply {
                marginStart = dp(8); marginEnd = dp(8)
            }
            setBackgroundColor(Color.parseColor("#33FFFFFF"))
        }
        miniProgressFill = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(12), FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(SP_GREEN)
        }
        miniProgressTrack.addView(miniProgressFill)

        miniBar.addView(row)
        miniBar.addView(miniProgressTrack)
        return miniBar
    }

    private fun updateMiniPlayer(track: NovaTrack?, playing: Boolean) {
        if (track == null) {
            miniBar.visibility = View.GONE
            mainHandler.removeCallbacks(miniProgressTicker)
            return
        }
        miniBar.visibility = View.VISIBLE
        tvMiniTitle.text = track.title
        tvMiniArtist.text = track.artist
        btnMiniPlay.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        loadThumb(ivMiniCover, resolveArt(track), 100)
        mainHandler.removeCallbacks(miniProgressTicker)
        if (playing && rootOverlay.visibility == View.VISIBLE) {
            mainHandler.post(miniProgressTicker)
        }
    }

    private fun buildSpotifyBottomBar(): LinearLayout {
        val bar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(SP_BAR)
            setPadding(dp(6), dp(8), dp(6), dp(12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(62))
        }
        val items = listOf(
            Triple(0, "home", "Home"),
            Triple(1, "search", "Search"),
            Triple(2, "library", "Your Library"),
            Triple(99, "rooms", "Rooms")
        )
        navTabs.clear()
        for ((idx, glyph, label) in items) {
            val slot = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener {
                    if (idx == 99) onOpenLiveRooms(0)
                    else switchSubPage(idx)
                }
            }
            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
                setImageDrawable(SpGlyph(glyph, SP_SUB))
            }
            val tv = TextView(activity).apply {
                text = label
                textSize = 10f
                setTextColor(SP_SUB)
                setPadding(0, dp(3), 0, 0)
            }
            slot.addView(iv); slot.addView(tv)
            navTabs[idx] = iv to tv
            bar.addView(slot)
        }
        return bar
    }

    private fun switchSubPage(target: Int) {
        subPage = target
        pageHome.visibility = if (target == 0) View.VISIBLE else View.GONE
        pageSearch.visibility = if (target == 1) View.VISIBLE else View.GONE
        pageLibrary.visibility = if (target == 2) View.VISIBLE else View.GONE
        pageOwnerDetail.visibility = if (target == 3) View.VISIBLE else View.GONE

        val glyphFor = mapOf(0 to "home", 1 to "search", 2 to "library", 99 to "rooms")
        for ((idx, pair) in navTabs) {
            val active = (idx == target) || (target == 3 && idx == 0)
            val col = if (active) Color.WHITE else SP_SUB
            pair.first.setImageDrawable(SpGlyph(glyphFor[idx] ?: "home", col))
            pair.second.setTextColor(col)
            pair.second.setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
        }
        if (target == 2) renderLibraryContent()
        if (target == 3) renderOwnerPlaylistDetail()
    }

    private fun addEmptyNote(container: LinearLayout, msg: String) {
        container.addView(TextView(activity).apply {
            text = msg
            setTextColor(SP_SUB)
            textSize = 12.5f
            setPadding(dp(4), dp(14), dp(4), dp(14))
        })
    }

    private fun resolveArt(track: NovaTrack): Any? {
        val cached = NovaMusicEngine.getCachedArtPath(activity, track)
        if (!cached.isNullOrBlank()) return File(cached)
        if (!track.artworkUrl.isNullOrBlank()) return track.artworkUrl
        return prefs.defaultMusicCoverUri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
    }

    private fun loadThumb(iv: ImageView, src: Any?, px: Int) {
        try {
            Glide.with(activity)
                .load(src ?: R.drawable.img_music_cover_default)
                .override(px, px)
                .format(DecodeFormat.PREFER_RGB_565)
                .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                .dontAnimate()
                .centerCrop()
                .error(R.drawable.img_music_cover_default)
                .into(iv)
        } catch (_: Throwable) {
            iv.setImageResource(R.drawable.img_music_cover_default)
        }
    }

    private fun clipRounded(v: View, radiusDp: Int) {
        val r = dp(radiusDp).toFloat()
        v.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, r)
            }
        }
        v.clipToOutline = true
    }

    private class SpGlyph(private val kind: String, tint: Int) : Drawable() {
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint; style = Paint.Style.STROKE; strokeWidth = 2.1f
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tint; style = Paint.Style.FILL }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val s = minOf(b.width(), b.height()).toFloat()
            canvas.save()
            canvas.translate(b.left + (b.width() - s) / 2f, b.top + (b.height() - s) / 2f)
            canvas.scale(s / 24f, s / 24f)
            when (kind) {
                "back" -> {
                    canvas.drawLine(19f, 12f, 5f, 12f, stroke)
                    canvas.drawPath(Path().apply { moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f) }, stroke)
                }
                "home" -> {
                    canvas.drawPath(Path().apply {
                        moveTo(3.5f, 10.5f); lineTo(12f, 3.5f); lineTo(20.5f, 10.5f)
                        lineTo(20.5f, 20f); lineTo(14.5f, 20f); lineTo(14.5f, 14f)
                        lineTo(9.5f, 14f); lineTo(9.5f, 20f); lineTo(3.5f, 20f); close()
                    }, stroke)
                }
                "search" -> {
                    canvas.drawCircle(10.5f, 10.5f, 6.4f, stroke)
                    canvas.drawLine(15.4f, 15.4f, 20.5f, 20.5f, stroke)
                }
                "library" -> {
                    canvas.drawLine(5f, 4.5f, 5f, 19.5f, stroke)
                    canvas.drawLine(10.5f, 4.5f, 10.5f, 19.5f, stroke)
                    canvas.drawLine(15.5f, 5.2f, 19.8f, 19.5f, stroke)
                }
                "rooms" -> {
                    canvas.drawCircle(12f, 12f, 2.3f, fill)
                    canvas.drawArc(RectF(7f, 7f, 17f, 17f), -45f, 90f, false, stroke)
                    canvas.drawArc(RectF(7f, 7f, 17f, 17f), 135f, 90f, false, stroke)
                    canvas.drawArc(RectF(3.5f, 3.5f, 20.5f, 20.5f), -45f, 90f, false, stroke)
                    canvas.drawArc(RectF(3.5f, 3.5f, 20.5f, 20.5f), 135f, 90f, false, stroke)
                }
            }
            canvas.restore()
        }
        override fun setAlpha(a: Int) { stroke.alpha = a; fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { stroke.colorFilter = cf; fill.colorFilter = cf }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
