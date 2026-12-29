package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.SpannableStringBuilder
import android.text.style.ImageSpan
import android.util.LruCache
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.provider.OpenableColumns
import android.text.style.BackgroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.TypefaceSpan
import android.view.ViewTreeObserver
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import androidx.core.content.FileProvider
import android.text.SpannableString
import android.text.Spanned
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.LottieDrawable
import com.bumptech.glide.Glide
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.Random
import java.util.concurrent.ConcurrentHashMap
import android.util.Base64
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import com.darkeio.studypulse.NovaFriendZone.DirectChatMessage
import com.darkeio.studypulse.NovaFriendZone.FriendProfile
import com.darkeio.studypulse.NovaFriendZone.appCtx
import com.darkeio.studypulse.NovaFriendZone.badgeListeners
import com.darkeio.studypulse.NovaFriendZone.fPrefs
import com.darkeio.studypulse.NovaFriendZone.fetchFriendProfileOnce
import com.darkeio.studypulse.NovaFriendZone.friendProfiles
import com.darkeio.studypulse.NovaFriendZone.friendUids
import com.darkeio.studypulse.NovaFriendZone.friendZonePendingRefresh
import com.darkeio.studypulse.NovaFriendZone.getRootRef
import com.darkeio.studypulse.NovaFriendZone.hydrateFriendsFromLocalCache
import com.darkeio.studypulse.NovaFriendZone.ioExec
import com.darkeio.studypulse.NovaFriendZone.isAppInForeground
import com.darkeio.studypulse.NovaFriendZone.lastPushedPresenceAtMs
import com.darkeio.studypulse.NovaFriendZone.mainHandler
import com.darkeio.studypulse.NovaFriendZone.resolveMyName
import com.darkeio.studypulse.NovaFriendZone.resolveMyPhotoUrl
import com.darkeio.studypulse.NovaFriendZone.resolveMyUid
import com.darkeio.studypulse.NovaFriendZone.safeKey
import com.darkeio.studypulse.NovaFriendZone.saveFriendsToLocalCacheAsync
import com.darkeio.studypulse.NovaFriendZone.scheduleUiNotify

import com.darkeio.studypulse.NovaChatEngine.CHAT_MEDIA_MAX_BYTES
import com.darkeio.studypulse.NovaChatEngine.appendLocalMessageFast
import com.darkeio.studypulse.NovaChatEngine.bgThreadFactory
import com.darkeio.studypulse.NovaChatEngine.cancelledMediaTransfers
import com.darkeio.studypulse.NovaChatEngine.dispatchMediaProgressInPlace
import com.darkeio.studypulse.NovaChatEngine.dispatchStatusTickO1
import com.darkeio.studypulse.NovaChatEngine.getLocalMessagesWith
import com.darkeio.studypulse.NovaChatEngine.isChatLightTheme
import com.darkeio.studypulse.NovaChatEngine.localChatsMem
import com.darkeio.studypulse.NovaChatEngine.mediaIoExec
import com.darkeio.studypulse.NovaChatEngine.mediaTransferErrors
import com.darkeio.studypulse.NovaChatEngine.mediaTransferLabel
import com.darkeio.studypulse.NovaChatEngine.mediaTransferProgress
import com.darkeio.studypulse.NovaChatEngine.mediaUploadExec
import com.darkeio.studypulse.NovaChatEngine.notifyChatUpdated
import com.darkeio.studypulse.NovaChatEngine.pushEphemeralBridgePacket
import com.darkeio.studypulse.NovaChatEngine.saveLocalMessagesWith
import com.darkeio.studypulse.NovaChatEngine.scheduleChatFileWrite
import com.darkeio.studypulse.NovaChatEngine.scopedChatKey
import com.darkeio.studypulse.NovaChatEngine.stickerBgSyncExec
import com.darkeio.studypulse.NovaChatEngine.stickerDecodeExec
import com.darkeio.studypulse.NovaChatEngine.touchMyPresenceNow
import com.darkeio.studypulse.NovaChatEngine.triggerVercelChatPushAsync
import com.darkeio.studypulse.NovaChatMediaEngine.downloadMediaMessageLocallyAsync
import com.darkeio.studypulse.NovaChatMediaEngine.formatMediaSizeShort
import com.darkeio.studypulse.NovaChatMediaEngine.queryUriMeta
import com.darkeio.studypulse.NovaChatMediaEngine.uploadFileToCloudinaryStreaming

/**
 * NovaChatStickersEngine — iOS 26.4 Unicode Emoji Engine, Rich Markdown/LaTeX/Pills Parser,
 * 144Hz Telegram Reaction Bursts, .TGS Lottie Engine, Sticker Pack Engine & ZIP Importer,
 * 4-Thread GIF89a Video-to-Sticker Encoder & Remote-Editable GIF Engine.
 */
internal object NovaChatStickersEngine {
    // ================= iOS 26.4 UNICODE EMOJI ENGINE (1,290+ CATEGORIZED EMOJIS) =================

    internal val NOVA_AI_MENTION_RX = Regex("""(?i)@nova\s*ai\b""")

    internal fun containsPossibleEmojiChar(s: CharSequence): Boolean {
        for (i in 0 until s.length) {
            val c = s[i]
            if (Character.isSurrogate(c) || c.code >= 0x2000) return true
        }
        return false
    }

    internal data class EmojiCategoryDef(
        val id: String,
        val title: String,
        val iconEmoji: String,
        val emojis: List<Pair<String, String>>
    )

    internal val DEFAULT_RECENT_EMOJIS: List<String> = listOf(
        "😂", "❤️", "🔥", "😍", "🥺", "😭", "👍", "😊",
        "😎", "🙏", "✨", "🥰", "😘", "🤣", "🤔", "🎉"
    )

    @Volatile private var recentEmojisMem: MutableList<String>? = null

    internal fun getRecentEmojis(ctx: Context, limit: Int = 32): List<String> {
        val cached = recentEmojisMem
        if (cached != null) {
            synchronized(cached) { return cached.take(limit) }
        }
        val raw = try { fPrefs(ctx).getString("recent_emojis_v1", "").orEmpty() } catch (_: Throwable) { "" }
        val loaded = if (raw.isBlank()) DEFAULT_RECENT_EMOJIS.toMutableList()
            else raw.split("\u001F").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        if (loaded.isEmpty()) loaded.addAll(DEFAULT_RECENT_EMOJIS)
        recentEmojisMem = loaded
        synchronized(loaded) { return loaded.take(limit) }
    }

    internal fun recordRecentEmoji(ctx: Context, emoji: String) {
        val clean = emoji.trim()
        if (clean.isEmpty()) return
        val app = ctx.applicationContext
        val list = recentEmojisMem ?: getRecentEmojis(app).toMutableList().also { recentEmojisMem = it }
        val snapshot = synchronized(list) {
            list.remove(clean)
            list.add(0, clean)
            while (list.size > 40) list.removeAt(list.lastIndex)
            list.toList()
        }
        ioExec.execute {
            try {
                fPrefs(app).edit().putString("recent_emojis_v1", snapshot.joinToString("\u001F")).apply()
            } catch (_: Throwable) {}
        }
    }

    internal val EMOJI_CATEGORIES: List<EmojiCategoryDef> by lazy {
        listOf(
            EmojiCategoryDef("PEOPLE", "Emoji & People", "😀", listOf(
                "😀" to "grinning happy smile", "😃" to "smiley big smile", "😁" to "beaming grin", "😆" to "laughing squint", "😅" to "sweat smile relief", "🤣" to "rofl laugh floor",
                "😂" to "joy tears laugh", "🙂" to "slight smile", "🙃" to "upside down", "🫠" to "melting", "😉" to "wink", "😊" to "blush warm smile",
                "😇" to "angel halo", "🥰" to "love blush hearts", "😍" to "heart eyes love", "🤩" to "star struck excited", "😘" to "kiss heart", "😗" to "kissing",
                "☺️" to "warm smile", "😚" to "kiss closed eyes", "😙" to "kiss smile", "🥲" to "smile tear", "😋" to "yum delicious", "😛" to "tongue",
                "😜" to "wink tongue", "🤪" to "zany crazy", "😝" to "squint tongue", "🤑" to "money rich", "🤗" to "hug", "🤭" to "giggle shy",
                "🫢" to "gasp oops", "🫣" to "peek", "🤫" to "shush quiet", "🤔" to "thinking", "🫡" to "salute", "🤐" to "zipper mouth",
                "🤨" to "raised eyebrow", "😐" to "neutral", "😑" to "expressionless", "😶" to "no mouth", "🫥" to "dotted", "😶‍🌫️" to "clouds",
                "😏" to "smirk", "😒" to "unamused", "🙄" to "eye roll", "😬" to "grimace", "😮‍💨" to "exhale sigh", "🤥" to "liar nose",
                "🫨" to "shaking", "😌" to "relieved", "😔" to "sad pensive", "😪" to "sleepy", "🤤" to "drool", "😴" to "sleep zzz",
                "😷" to "mask sick", "🤒" to "fever thermometer", "🤕" to "bandage hurt", "🤢" to "nauseated", "🤮" to "vomit", "🤧" to "sneeze",
                "🥵" to "hot heat", "🥶" to "cold freeze", "🥴" to "woozy dizzy", "😵" to "dizzy", "😵‍💫" to "spiral eyes", "🤯" to "mind blown",
                "🤠" to "cowboy", "🥳" to "party celebrate", "🥸" to "disguise", "😎" to "cool sunglasses", "🤓" to "nerd glasses", "🧐" to "monocle",
                "😕" to "confused", "🫤" to "diagonal", "😟" to "worried", "🙁" to "frown", "☹️" to "sad frown", "😮" to "open mouth",
                "😯" to "hushed", "😲" to "astonished", "😳" to "flushed embarrassed", "🥺" to "pleading cute", "🥹" to "holding tears", "😦" to "frown open",
                "😧" to "anguished", "😨" to "fearful", "😰" to "anxious sweat", "😥" to "sad relief", "😓" to "sweat downcast", "😞" to "disappointed",
                "😖" to "confounded", "😣" to "persevering", "😩" to "weary", "😫" to "tired", "🥱" to "yawn", "😤" to "triumph huff",
                "😡" to "rage angry", "😠" to "angry mad", "🤬" to "cursing swear", "😈" to "devil smile", "👿" to "devil angry", "💀" to "skull dead",
                "☠️" to "skull crossbones", "💩" to "poop", "🤡" to "clown", "👹" to "ogre", "👺" to "goblin", "👻" to "ghost",
                "👽" to "alien", "👾" to "alien monster", "🤖" to "robot", "😺" to "cat smile", "😸" to "cat grin", "😹" to "cat joy",
                "😻" to "cat heart eyes", "😼" to "cat smirk", "😽" to "cat kiss", "🙀" to "cat shock", "😿" to "cat cry", "😾" to "cat angry",
                "🙈" to "see no evil monkey", "🙉" to "hear no evil monkey", "🙊" to "speak no evil monkey", "💌" to "love letter", "💘" to "heart arrow", "💝" to "ribbon heart",
                "💖" to "sparkle heart", "💗" to "growing heart", "💓" to "beating heart", "💞" to "revolving hearts", "💕" to "two hearts", "💟" to "heart deco",
                "❣️" to "exclamation heart", "💔" to "broken heart", "❤️‍🔥" to "heart fire", "❤️‍🩹" to "mending heart", "❤️" to "red heart", "🩷" to "pink heart",
                "🧡" to "orange heart", "💛" to "yellow heart", "💚" to "green heart", "💙" to "blue heart", "🩵" to "light blue heart", "💜" to "purple heart",
                "🤎" to "brown heart", "🖤" to "black heart", "🩶" to "grey heart", "🤍" to "white heart", "💋" to "kiss mark", "💯" to "hundred",
                "💢" to "anger", "💥" to "boom", "💫" to "dizzy star", "💦" to "sweat drops", "💨" to "dash wind", "🕳️" to "hole",
                "💬" to "speech bubble", "👁️‍🗨️" to "eye speech", "🗨️" to "left speech", "🗯️" to "anger bubble", "💭" to "thought bubble", "💤" to "zzz sleep",
                "👋" to "wave hello", "🤚" to "raised back", "🖐️" to "hand splayed", "✋" to "raised hand", "🖖" to "vulcan", "🫱" to "rightwards hand",
                "🫲" to "leftwards hand", "🫳" to "palm down", "🫴" to "palm up", "🫷" to "push left", "🫸" to "push right", "👌" to "ok",
                "🤌" to "pinched", "🤏" to "pinching", "✌️" to "peace victory", "🤞" to "crossed fingers", "🫰" to "finger heart", "🤟" to "love you",
                "🤘" to "rock on", "🤙" to "call me shaka", "👈" to "point left", "👉" to "point right", "👆" to "point up", "🖕" to "middle finger",
                "👇" to "point down", "☝️" to "index up", "🫵" to "point you", "👍" to "thumbs up like", "👎" to "thumbs down dislike", "✊" to "fist raised",
                "👊" to "fist bump punch", "🤛" to "left fist", "🤜" to "right fist", "👏" to "clap", "🙌" to "raised hands", "🫶" to "heart hands",
                "👐" to "open hands", "🤲" to "palms up", "🤝" to "handshake", "🙏" to "pray please thanks", "✍️" to "writing", "💅" to "nail polish",
                "🤳" to "selfie", "💪" to "muscle strong", "🦾" to "mechanical arm", "🦵" to "leg", "🦶" to "foot", "👂" to "ear",
                "🦻" to "hearing aid", "👃" to "nose", "🧠" to "brain", "🫀" to "heart organ", "🫁" to "lungs", "🦷" to "tooth",
                "🦴" to "bone", "👀" to "eyes look", "👁️" to "eye", "👅" to "tongue", "👄" to "mouth", "🫦" to "biting lip",
                "👶" to "baby", "🧒" to "child", "👦" to "boy", "👧" to "girl", "🧑" to "person", "👱" to "blond",
                "👨" to "man", "🧔" to "beard", "👩" to "woman", "🧓" to "older", "👴" to "old man", "👵" to "old woman",
                "🙍" to "frowning", "🙎" to "pouting", "🙅" to "no gesture", "🙆" to "ok gesture", "💁" to "tip hand", "🙋" to "raising hand",
                "🧏" to "deaf", "🙇" to "bowing", "🤦" to "facepalm", "🤷" to "shrug", "👮" to "police", "🕵️" to "detective",
                "💂" to "guard", "🥷" to "ninja", "👷" to "worker", "🫅" to "royalty", "🤴" to "prince", "👸" to "princess",
                "👳" to "turban", "🧕" to "headscarf", "🤵" to "tuxedo", "👰" to "bride", "🤰" to "pregnant", "👼" to "angel baby",
                "🎅" to "santa", "🤶" to "mrs claus", "🦸" to "superhero", "🦹" to "supervillain", "🧙" to "mage wizard", "🧚" to "fairy",
                "🧛" to "vampire", "🧜" to "merperson", "🧝" to "elf", "🧞" to "genie", "🧟" to "zombie", "💆" to "massage",
                "💇" to "haircut", "🚶" to "walk", "🧍" to "stand", "🧎" to "kneel", "🏃" to "run", "💃" to "dance woman",
                "🕺" to "dance man", "👯" to "bunny dance", "🧘" to "yoga meditation", "🫂" to "hug people", "🗣️" to "speaking", "👤" to "silhouette",
                "👥" to "people", "👣" to "footprints", "👪" to "family", "👫" to "couple", "👬" to "men holding hands", "👭" to "women holding hands",
                "💏" to "kiss couple", "💑" to "couple heart"
            )),
            EmojiCategoryDef("ANIMALS", "Animals & Nature", "🐶", listOf(
                "🐶" to "dog puppy", "🐱" to "cat kitty", "🐭" to "mouse", "🐹" to "hamster", "🐰" to "rabbit bunny", "🦊" to "fox",
                "🐻" to "bear", "🐼" to "panda", "🐻‍❄️" to "polar bear", "🐨" to "koala", "🐯" to "tiger", "🦁" to "lion",
                "🐮" to "cow", "🐷" to "pig", "🐽" to "pig nose", "🐸" to "frog", "🐵" to "monkey face", "🐒" to "monkey",
                "🐔" to "chicken", "🐧" to "penguin", "🐦" to "bird", "🐦‍⬛" to "black bird", "🐤" to "baby chick", "🐣" to "hatching chick",
                "🐥" to "front chick", "🦆" to "duck", "🦅" to "eagle", "🦉" to "owl", "🦇" to "bat", "🐺" to "wolf",
                "🐗" to "boar", "🐴" to "horse", "🦄" to "unicorn", "🫎" to "moose", "🫏" to "donkey", "🐝" to "bee honey",
                "🪱" to "worm", "🐛" to "caterpillar bug", "🦋" to "butterfly", "🐌" to "snail", "🐞" to "ladybug", "🐜" to "ant",
                "🪰" to "fly", "🪲" to "beetle", "🪳" to "cockroach", "🦟" to "mosquito", "🦗" to "cricket", "🕷️" to "spider",
                "🕸️" to "web", "🦂" to "scorpion", "🐢" to "turtle", "🐍" to "snake", "🦎" to "lizard", "🦖" to "trex dinosaur",
                "🦕" to "sauropod", "🐙" to "octopus", "🦑" to "squid", "🦐" to "shrimp", "🦞" to "lobster", "🦀" to "crab",
                "🪼" to "jellyfish", "🐡" to "blowfish", "🐠" to "tropical fish", "🐟" to "fish", "🐬" to "dolphin", "🐳" to "whale spout",
                "🐋" to "whale", "🦈" to "shark", "🐊" to "crocodile", "🐅" to "tiger body", "🐆" to "leopard", "🦓" to "zebra",
                "🦍" to "gorilla", "🦧" to "orangutan", "🦣" to "mammoth", "🐘" to "elephant", "🦛" to "hippo", "🦏" to "rhino",
                "🐪" to "camel", "🐫" to "two hump camel", "🦒" to "giraffe", "🦘" to "kangaroo", "🦬" to "bison", "🐃" to "buffalo",
                "🐂" to "ox", "🐄" to "cow body", "🐎" to "horse run", "🐖" to "pig body", "🐏" to "ram", "🐑" to "sheep",
                "🦙" to "llama", "🐐" to "goat", "🦌" to "deer", "🐕" to "dog body", "🐩" to "poodle", "🦮" to "guide dog",
                "🐈" to "cat body", "🐈‍⬛" to "black cat", "🐓" to "rooster", "🦃" to "turkey", "🦤" to "dodo", "🦚" to "peacock",
                "🦜" to "parrot", "🦢" to "swan", "🦩" to "flamingo", "🕊️" to "dove peace", "🐇" to "rabbit body", "🦝" to "raccoon",
                "🦨" to "skunk", "🦡" to "badger", "🦫" to "beaver", "🦦" to "otter", "🦥" to "sloth", "🐁" to "mouse body",
                "🐀" to "rat", "🐿️" to "chipmunk", "🦔" to "hedgehog", "🐾" to "paw prints", "🐉" to "dragon", "🐲" to "dragon face",
                "🌵" to "cactus", "🎄" to "christmas tree", "🌲" to "evergreen tree", "🌳" to "tree", "🌴" to "palm tree", "🪵" to "wood",
                "🌱" to "seedling sprout", "🌿" to "herb leaf", "☘️" to "shamrock", "🍀" to "four leaf clover", "🎍" to "bamboo pine", "🪴" to "potted plant",
                "🎋" to "tanabata", "🍃" to "leaf wind", "🍂" to "fallen leaf", "🍁" to "maple leaf", "🪺" to "nest eggs", "🪹" to "empty nest",
                "🍄" to "mushroom", "🐚" to "shell", "🪨" to "rock", "🌾" to "rice sheaf", "💐" to "bouquet flowers", "🌷" to "tulip",
                "🪷" to "lotus", "🌹" to "rose", "🥀" to "wilted rose", "🌺" to "hibiscus", "🌸" to "cherry blossom sakura", "🌼" to "blossom",
                "🌻" to "sunflower", "🌞" to "sun face", "🌝" to "full moon face", "🌛" to "first quarter moon", "🌜" to "last quarter moon", "🌚" to "new moon face",
                "🌕" to "full moon", "🌖" to "waning gibbous", "🌗" to "last quarter", "🌘" to "waning crescent", "🌑" to "new moon", "🌒" to "waxing crescent",
                "🌓" to "first quarter", "🌔" to "waxing gibbous", "🌙" to "crescent moon", "🌎" to "earth americas", "🌍" to "earth europe africa", "🌏" to "earth asia",
                "🪐" to "ringed planet", "💫" to "shooting star", "⭐" to "star", "🌟" to "glowing star", "✨" to "sparkles", "⚡" to "lightning bolt",
                "☄️" to "comet", "💥" to "explosion", "🔥" to "fire lit", "🌪️" to "tornado", "🌈" to "rainbow", "☀️" to "sun sunny",
                "🌤️" to "sun small cloud", "⛅" to "partly cloudy", "🌥️" to "mostly cloudy", "☁️" to "cloud", "🌦️" to "sun rain", "🌧️" to "rain cloud",
                "⛈️" to "thunder storm", "🌩️" to "lightning cloud", "🌨️" to "snow cloud", "❄️" to "snowflake", "☃️" to "snowman", "⛄" to "snowman no snow",
                "🌬️" to "wind face", "💧" to "water drop", "💦" to "sweat water", "🌊" to "ocean wave", "☂️" to "umbrella", "☔" to "umbrella rain"
            )),
            EmojiCategoryDef("FOOD", "Food & Drink", "🍕", listOf(
                "🍏" to "green apple", "🍎" to "red apple", "🍐" to "pear", "🍊" to "orange tangerine", "🍋" to "lemon", "🍌" to "banana",
                "🍉" to "watermelon", "🍇" to "grapes", "🍓" to "strawberry", "🫐" to "blueberry", "🍈" to "melon", "🍒" to "cherry",
                "🍑" to "peach", "🥭" to "mango", "🍍" to "pineapple", "🥥" to "coconut", "🥝" to "kiwi", "🍅" to "tomato",
                "🍆" to "eggplant", "🥑" to "avocado", "🥦" to "broccoli", "🥬" to "leafy green", "🥒" to "cucumber", "🌶️" to "chili pepper",
                "🫑" to "bell pepper", "🌽" to "corn", "🥕" to "carrot", "🫒" to "olive", "🧄" to "garlic", "🧅" to "onion",
                "🥔" to "potato", "🍠" to "sweet potato", "🫘" to "beans", "🥐" to "croissant", "🥯" to "bagel", "🍞" to "bread",
                "🥖" to "baguette", "🥨" to "pretzel", "🧀" to "cheese", "🥚" to "egg", "🍳" to "fried egg", "🧈" to "butter",
                "🥞" to "pancakes", "🧇" to "waffle", "🥓" to "bacon", "🥩" to "steak meat", "🍗" to "chicken leg", "🍖" to "meat bone",
                "🦴" to "bone", "🌭" to "hotdog", "🍔" to "burger hamburger", "🍟" to "french fries", "🍕" to "pizza", "🫓" to "flatbread",
                "🥪" to "sandwich", "🥙" to "pita", "🧆" to "falafel", "🌮" to "taco", "🌯" to "burrito", "🫔" to "tamale",
                "🥗" to "salad", "🥘" to "pan food", "🫕" to "fondue", "🥫" to "canned", "🍝" to "pasta spaghetti", "🍜" to "noodles ramen",
                "🍲" to "stew pot", "🍛" to "curry rice", "🍣" to "sushi", "🍱" to "bento", "🥟" to "dumpling", "🦪" to "oyster",
                "🍤" to "shrimp fry", "🍙" to "rice ball", "🍚" to "cooked rice", "🍘" to "cracker", "🍥" to "fish cake", "🥠" to "fortune cookie",
                "🥮" to "moon cake", "🍢" to "oden", "🍡" to "dango", "🍧" to "shaved ice", "🍨" to "ice cream", "🍦" to "soft serve",
                "🥧" to "pie", "🧁" to "cupcake", "🍰" to "cake slice", "🎂" to "birthday cake", "🍮" to "pudding", "🍭" to "lollipop",
                "🍬" to "candy", "🍫" to "chocolate", "🍿" to "popcorn", "🍩" to "donut", "🍪" to "cookie", "🌰" to "chestnut",
                "🥜" to "peanuts", "🍯" to "honey", "🥛" to "milk", "🍼" to "baby bottle", "🫖" to "teapot", "☕" to "coffee tea hot",
                "🍵" to "green tea", "🧃" to "juice box", "🥤" to "cup straw", "🧋" to "bubble tea boba", "🍶" to "sake", "🍺" to "beer",
                "🍻" to "cheers beers", "🥂" to "champagne toast", "🍷" to "wine", "🥃" to "whiskey", "🍸" to "cocktail", "🍹" to "tropical drink",
                "🧉" to "mate", "🍾" to "champagne bottle", "🧊" to "ice cube", "🥄" to "spoon", "🍴" to "fork knife", "🍽️" to "plate cutlery",
                "🥣" to "bowl spoon", "🥡" to "takeout", "🥢" to "chopsticks", "🧂" to "salt"
            )),
            EmojiCategoryDef("ACTIVITY", "Activity & Sports", "⚽", listOf(
                "⚽" to "soccer football", "🏀" to "basketball", "🏈" to "american football", "⚾" to "baseball", "🥎" to "softball", "🎾" to "tennis",
                "🏐" to "volleyball", "🏉" to "rugby", "🥏" to "frisbee", "🎱" to "pool billiards", "🪀" to "yoyo", "🏓" to "ping pong",
                "🏸" to "badminton", "🏒" to "hockey", "🏑" to "field hockey", "🥍" to "lacrosse", "🏏" to "cricket", "🪃" to "boomerang",
                "🥅" to "goal net", "⛳" to "golf", "🪁" to "kite", "🛝" to "playground slide", "🏹" to "bow arrow", "🎣" to "fishing",
                "🤿" to "diving mask", "🥊" to "boxing glove", "🥋" to "martial arts", "🎽" to "running shirt", "🛹" to "skateboard", "🛼" to "roller skate",
                "🛷" to "sled", "⛸️" to "ice skate", "🥌" to "curling", "🎿" to "skiing", "🏂" to "snowboard", "🪂" to "parachute",
                "🏋️" to "weightlifting gym", "🤼" to "wrestling", "🤸" to "cartwheel", "⛹️" to "basketball bounce", "🤺" to "fencing", "🤾" to "handball",
                "🏌️" to "golf swing", "🏇" to "horse racing", "🧘" to "yoga", "🏄" to "surfing", "🏊" to "swimming", "🤽" to "water polo",
                "🚣" to "rowing", "🧗" to "climbing", "🚵" to "mountain bike", "🚴" to "cycling", "🏆" to "trophy win", "🥇" to "gold medal",
                "🥈" to "silver medal", "🥉" to "bronze medal", "🏅" to "sports medal", "🎖️" to "military medal", "🏵️" to "rosette", "🎗️" to "ribbon",
                "🎫" to "ticket", "🎟️" to "admission ticket", "🎪" to "circus", "🤹" to "juggling", "🎭" to "theater drama", "🩰" to "ballet",
                "🎨" to "art palette", "🎬" to "clapper movie", "🎤" to "mic microphone sing", "🎧" to "headphones music", "🎼" to "music score", "🎹" to "piano keyboard",
                "🥁" to "drum", "🪘" to "long drum", "🎷" to "saxophone", "🎺" to "trumpet", "🪗" to "accordion", "🎸" to "guitar",
                "🪕" to "banjo", "🎻" to "violin", "🪈" to "flute", "🎲" to "dice game", "♟️" to "chess pawn", "🎯" to "bullseye dart",
                "🎳" to "bowling", "🎮" to "video game controller", "🕹️" to "joystick", "🎰" to "slot machine", "🧩" to "puzzle piece"
            )),
            EmojiCategoryDef("TRAVEL", "Travel & Places", "🚗", listOf(
                "🚗" to "car red", "🚕" to "taxi cab", "🚙" to "suv", "🚌" to "bus", "🚎" to "trolley", "🏎️" to "race car",
                "🚓" to "police car", "🚑" to "ambulance", "🚒" to "fire truck", "🚐" to "van", "🛻" to "pickup truck", "🚚" to "delivery truck",
                "🚛" to "semi truck", "🚜" to "tractor", "🦯" to "cane", "🦽" to "wheelchair", "🦼" to "motorized wheelchair", "🛴" to "scooter",
                "🚲" to "bicycle bike", "🛵" to "motor scooter", "🏍️" to "motorcycle", "🛺" to "auto rickshaw", "🚨" to "police light siren", "🚔" to "oncoming police",
                "🚍" to "oncoming bus", "🚘" to "oncoming car", "🚖" to "oncoming taxi", "🛞" to "wheel", "🚡" to "aerial tramway", "🚠" to "mountain cableway",
                "🚟" to "suspension railway", "🚃" to "railway car", "🚋" to "tram", "🚞" to "mountain railway", "🚝" to "monorail", "🚄" to "bullet train",
                "🚅" to "fast train", "🚈" to "light rail", "🚂" to "locomotive", "🚆" to "train", "🚇" to "metro subway", "🚊" to "tram",
                "🚉" to "station", "✈️" to "airplane plane", "🛫" to "takeoff", "🛬" to "landing", "🛩️" to "small plane", "💺" to "seat",
                "🛰️" to "satellite", "🚀" to "rocket launch", "🛸" to "ufo alien ship", "🚁" to "helicopter", "🛶" to "canoe", "⛵" to "sailboat",
                "🚤" to "speedboat", "🛥️" to "motor boat", "🛳️" to "cruise ship", "⛴️" to "ferry", "🚢" to "ship", "⚓" to "anchor",
                "🛟" to "life ring", "⛽" to "fuel gas pump", "🚧" to "construction", "🚦" to "traffic light", "🚥" to "horizontal light", "🚏" to "bus stop",
                "🗺️" to "world map", "🗿" to "moai statue", "🗽" to "statue liberty", "🗼" to "tokyo tower", "🏰" to "castle", "🏯" to "japanese castle",
                "🏟️" to "stadium", "🎡" to "ferris wheel", "🎢" to "roller coaster", "🎠" to "carousel", "⛲" to "fountain", "⛱️" to "beach umbrella",
                "🏖️" to "beach sand", "🏝️" to "island", "🏜️" to "desert", "🌋" to "volcano", "⛰️" to "mountain", "🏔️" to "snow mountain",
                "🗻" to "mount fuji", "🏕️" to "camping tent", "⛺" to "tent", "🏠" to "house home", "🏡" to "house garden", "🏘️" to "houses",
                "🏚️" to "derelict house", "🏗️" to "building construction", "🏭" to "factory", "🏢" to "office building", "🏬" to "department store", "🏣" to "post office",
                "🏥" to "hospital", "🏦" to "bank", "🏨" to "hotel", "🏪" to "convenience store", "🏫" to "school", "🏩" to "love hotel",
                "💒" to "wedding chapel", "🏛️" to "classical building", "⛪" to "church", "🕌" to "mosque", "🛕" to "hindu temple", "🕍" to "synagogue",
                "⛩️" to "shinto shrine", "🕋" to "kaaba", "🌆" to "city dusk", "🌇" to "sunset", "🏙️" to "cityscape", "🌃" to "night stars",
                "🌌" to "milky way", "🌉" to "bridge night", "🌁" to "foggy"
            )),
            EmojiCategoryDef("OBJECTS", "Objects", "💡", listOf(
                "⌚" to "watch", "📱" to "phone mobile smartphone", "📲" to "phone arrow", "💻" to "laptop computer", "⌨️" to "keyboard", "🖥️" to "desktop computer",
                "🖨️" to "printer", "🖱️" to "mouse computer", "🖲️" to "trackball", "🕹️" to "joystick", "🗜️" to "clamp", "💽" to "minidisc",
                "💾" to "floppy disk", "💿" to "cd disc", "📀" to "dvd", "📼" to "vhs", "📷" to "camera", "📸" to "camera flash",
                "📹" to "video camera", "🎥" to "movie camera", "📽️" to "projector", "🎞️" to "film frames", "📞" to "telephone receiver", "☎️" to "telephone",
                "📟" to "pager", "📠" to "fax", "📺" to "tv television", "📻" to "radio", "🎙️" to "studio mic", "🎚️" to "level slider",
                "🎛️" to "control knobs", "🧭" to "compass", "⏱️" to "stopwatch", "⏲️" to "timer clock", "⏰" to "alarm clock", "🕰️" to "mantle clock",
                "⌛" to "hourglass done", "⏳" to "hourglass sand", "📡" to "satellite antenna", "🔋" to "battery", "🪫" to "low battery", "🔌" to "plug electric",
                "💡" to "lightbulb idea", "🔦" to "flashlight", "🕯️" to "candle", "🪔" to "diya lamp", "🧯" to "fire extinguisher", "🛢️" to "oil drum",
                "💸" to "money wings", "💵" to "dollar bill", "💴" to "yen", "💶" to "euro", "💷" to "pound", "🪙" to "coin",
                "💰" to "money bag", "💳" to "credit card", "💎" to "diamond gem", "⚖️" to "balance scale", "🪜" to "ladder", "🧰" to "toolbox",
                "🪛" to "screwdriver", "🔧" to "wrench", "🔨" to "hammer", "⚒️" to "hammer pick", "🛠️" to "tools", "⛏️" to "pick",
                "🪚" to "saw", "🔩" to "nut bolt", "⚙️" to "gear settings", "🪤" to "trap", "🧱" to "brick", "⛓️" to "chains",
                "🧲" to "magnet", "🔫" to "water gun", "💣" to "bomb", "🧨" to "firecracker", "🪓" to "axe", "🔪" to "knife",
                "🗡️" to "dagger", "⚔️" to "swords", "🛡️" to "shield", "🚬" to "cigarette", "⚰️" to "coffin", "🪦" to "headstone",
                "⚱️" to "urn", "🏺" to "amphora", "🔮" to "crystal ball", "📿" to "prayer beads", "🧿" to "nazar amulet", "💈" to "barber",
                "⚗️" to "alembic", "🔭" to "telescope", "🔬" to "microscope", "🕳️" to "hole", "🩹" to "bandage", "🩺" to "stethoscope",
                "💊" to "pill medicine", "💉" to "syringe", "🩸" to "blood drop", "🧬" to "dna", "🦠" to "microbe", "🧫" to "petri dish",
                "🧪" to "test tube", "🌡️" to "thermometer", "🧹" to "broom", "🪠" to "plunger", "🧺" to "basket", "🧻" to "toilet paper",
                "🚽" to "toilet", "🚰" to "potable water", "🚿" to "shower", "🛁" to "bathtub", "🧼" to "soap", "🫧" to "bubbles",
                "🪥" to "toothbrush", "🧽" to "sponge", "🪣" to "bucket", "🧴" to "lotion", "🛎️" to "bellhop bell", "🔑" to "key",
                "🗝️" to "old key", "🚪" to "door", "🪑" to "chair", "🛋️" to "couch sofa", "🛏️" to "bed", "🛌" to "sleeping bed",
                "🧸" to "teddy bear", "🪆" to "nesting doll", "🖼️" to "framed picture", "🪞" to "mirror", "🪟" to "window", "🛍️" to "shopping bags",
                "🛒" to "shopping cart", "🎁" to "gift present", "🎈" to "balloon", "🎏" to "carp streamer", "🎀" to "ribbon", "🪄" to "magic wand",
                "🪅" to "pinata", "🎊" to "confetti ball", "🎉" to "party popper", "🎎" to "dolls", "🏮" to "lantern", "🎐" to "wind chime",
                "🧧" to "red envelope", "✉️" to "envelope mail", "📩" to "envelope arrow", "📨" to "incoming envelope", "📧" to "email", "📥" to "inbox",
                "📤" to "outbox", "📦" to "package box", "🏷️" to "label tag", "🪧" to "placard", "📪" to "mailbox", "📫" to "mailbox flag",
                "📬" to "mailbox open", "📭" to "mailbox closed", "📮" to "postbox", "📯" to "postal horn", "📜" to "scroll", "📃" to "page curl",
                "📄" to "document page", "📑" to "bookmark tabs", "🧾" to "receipt", "📊" to "bar chart", "📈" to "chart up", "📉" to "chart down",
                "🗒️" to "notepad", "🗓️" to "calendar spiral", "📆" to "tear calendar", "📅" to "calendar", "🗑️" to "trash bin", "📇" to "card index",
                "🗃️" to "card box", "🗳️" to "ballot box", "🗄️" to "file cabinet", "📋" to "clipboard", "📁" to "folder", "📂" to "open folder",
                "🗂️" to "dividers", "🗞️" to "rolled newspaper", "📰" to "newspaper", "📓" to "notebook", "📔" to "decorated notebook", "📒" to "ledger",
                "📕" to "closed book", "📗" to "green book", "📘" to "blue book", "📙" to "orange book", "📚" to "books study", "📖" to "open book",
                "🔖" to "bookmark", "🧷" to "safety pin", "🔗" to "link chain", "📎" to "paperclip", "🖇️" to "linked clips", "📐" to "triangular ruler",
                "📏" to "straight ruler", "🧮" to "abacus", "📌" to "pushpin", "📍" to "round pin", "✂️" to "scissors", "🖊️" to "pen",
                "🖋️" to "fountain pen", "✒️" to "nib", "🖌️" to "paintbrush", "🖍️" to "crayon", "📝" to "memo note", "✏️" to "pencil",
                "🔍" to "magnifying left", "🔎" to "magnifying right", "🔏" to "locked pen", "🔐" to "locked key", "🔒" to "lock locked", "🔓" to "unlock open"
            )),
            EmojiCategoryDef("SYMBOLS", "Symbols", "❤️", listOf(
                "❤️" to "red heart", "🩷" to "pink heart", "🧡" to "orange heart", "💛" to "yellow heart", "💚" to "green heart", "💙" to "blue heart",
                "🩵" to "light blue heart", "💜" to "purple heart", "🖤" to "black heart", "🤍" to "white heart", "🤎" to "brown heart", "💔" to "broken heart",
                "❣️" to "exclamation heart", "💕" to "two hearts", "💞" to "revolving hearts", "💓" to "beating heart", "💗" to "growing heart", "💖" to "sparkle heart",
                "💘" to "arrow heart", "💝" to "gift heart", "💟" to "heart box", "☮️" to "peace", "✝️" to "cross", "☪️" to "star crescent",
                "🕉️" to "om", "☸️" to "wheel dharma", "🪯" to "khanda", "✡️" to "star david", "🔯" to "six star", "🕎" to "menorah",
                "☯️" to "yin yang", "☦️" to "orthodox cross", "🛐" to "worship", "⛎" to "ophiuchus", "♈" to "aries", "♉" to "taurus",
                "♊" to "gemini", "♋" to "cancer", "♌" to "leo", "♍" to "virgo", "♎" to "libra", "♏" to "scorpio",
                "♐" to "sagittarius", "♑" to "capricorn", "♒" to "aquarius", "♓" to "pisces", "🆔" to "id", "⚛️" to "atom science",
                "🉑" to "accept", "☢️" to "radioactive", "☣️" to "biohazard", "📴" to "mobile off", "📳" to "vibration", "🈶" to "not free",
                "🈚" to "free", "🈸" to "apply", "🈺" to "open", "🈷️" to "monthly", "✴️" to "eight star", "🆚" to "vs versus",
                "💮" to "white flower", "🉐" to "bargain", "㊙️" to "secret", "㊗️" to "congrats", "🈴" to "passing", "🈵" to "no vacancy",
                "🔴" to "red circle", "🟠" to "orange circle", "🟡" to "yellow circle", "🟢" to "green circle", "🔵" to "blue circle", "🟣" to "purple circle",
                "🟤" to "brown circle", "⚫" to "black circle", "⚪" to "white circle", "🟥" to "red square", "🟧" to "orange square", "🟨" to "yellow square",
                "🟩" to "green square", "🟦" to "blue square", "🟪" to "purple square", "🟫" to "brown square", "⬛" to "black square", "⬜" to "white square",
                "◼️" to "black med square", "◻️" to "white med square", "◾" to "black small square", "◽" to "white small square", "▪️" to "black tiny", "▫️" to "white tiny",
                "🔶" to "large orange diamond", "🔷" to "large blue diamond", "🔸" to "small orange diamond", "🔹" to "small blue diamond", "🔺" to "red triangle up", "🔻" to "red triangle down",
                "💠" to "diamond dot", "🔘" to "radio button", "🔳" to "white square button", "🔲" to "black square button", "✔️" to "check mark", "☑️" to "check box",
                "✅" to "green check", "❌" to "cross x", "❎" to "cross mark", "➕" to "plus", "➖" to "minus", "➗" to "divide",
                "✖️" to "multiply", "🟰" to "equals", "♾️" to "infinity", "💲" to "dollar sign", "💱" to "currency", "™️" to "trademark",
                "©️" to "copyright", "®️" to "registered", "〰️" to "wavy dash", "➰" to "curly loop", "➿" to "double loop", "🔚" to "end",
                "🔙" to "back", "🔛" to "on", "🔜" to "soon", "🔝" to "top", "⚠️" to "warning", "🚸" to "children crossing",
                "⛔" to "no entry", "🚫" to "prohibited", "🚳" to "no bikes", "🚭" to "no smoking", "🚯" to "no litter", "🚱" to "non potable",
                "🚷" to "no pedestrians", "📵" to "no phones", "🔞" to "18 plus", "⬆️" to "up arrow", "↗️" to "up right", "➡️" to "right arrow",
                "↘️" to "down right", "⬇️" to "down arrow", "↙️" to "down left", "⬅️" to "left arrow", "↖️" to "up left", "↕️" to "up down",
                "↔️" to "left right", "↩️" to "return left", "↪️" to "forward right", "⤴️" to "curve up", "⤵️" to "curve down", "🔃" to "clockwise",
                "🔄" to "refresh reload", "🎵" to "music note", "🎶" to "music notes", "🔇" to "mute", "🔈" to "speaker low", "🔉" to "speaker med",
                "🔊" to "speaker loud", "📢" to "loudspeaker", "📣" to "megaphone", "🔔" to "bell", "🔕" to "bell muted", "❓" to "question red",
                "❔" to "question white", "❕" to "exclamation white", "❗" to "exclamation red", "‼️" to "double exclamation", "⁉️" to "exclamation question", "💯" to "hundred",
                "🔰" to "beginner", "♻️" to "recycle", "⚜️" to "fleur de lis", "🔱" to "trident", "📛" to "name badge", "⭕" to "hollow circle",
                "✳️" to "eight spoked", "❇️" to "sparkle green", "0️⃣" to "zero", "1️⃣" to "one", "2️⃣" to "two", "3️⃣" to "three",
                "4️⃣" to "four", "5️⃣" to "five", "6️⃣" to "six", "7️⃣" to "seven", "8️⃣" to "eight", "9️⃣" to "nine",
                "🔟" to "ten", "#️⃣" to "hash", "*️⃣" to "asterisk", "▶️" to "play", "⏸️" to "pause", "⏯️" to "play pause",
                "⏹️" to "stop", "⏺️" to "record", "⏭️" to "next track", "⏮️" to "prev track", "⏩" to "fast forward", "⏪" to "rewind",
                "🔀" to "shuffle", "🔁" to "repeat", "🔂" to "repeat one"
            )),
            EmojiCategoryDef("FLAGS", "Flags", "🇮🇳", listOf(
                "🇮🇳" to "india", "🇺🇸" to "usa united states america", "🇬🇧" to "uk britain england", "🇨🇦" to "canada", "🇦🇺" to "australia", "🇯🇵" to "japan",
                "🇰🇷" to "south korea", "🇨🇳" to "china", "🇩🇪" to "germany", "🇫🇷" to "france", "🇮🇹" to "italy", "🇪🇸" to "spain",
                "🇧🇷" to "brazil", "🇷🇺" to "russia", "🇵🇰" to "pakistan", "🇧🇩" to "bangladesh", "🇳🇵" to "nepal", "🇱🇰" to "sri lanka",
                "🇦🇪" to "uae dubai", "🇸🇦" to "saudi arabia", "🇶🇦" to "qatar", "🇹🇷" to "turkey", "🇮🇩" to "indonesia", "🇲🇾" to "malaysia",
                "🇸🇬" to "singapore", "🇹🇭" to "thailand", "🇻🇳" to "vietnam", "🇵🇭" to "philippines", "🇲🇽" to "mexico", "🇦🇷" to "argentina",
                "🇿🇦" to "south africa", "🇪🇬" to "egypt", "🇳🇬" to "nigeria", "🇰🇪" to "kenya", "🇳🇱" to "netherlands", "🇨🇭" to "switzerland",
                "🇸🇪" to "sweden", "🇳🇴" to "norway", "🇩🇰" to "denmark", "🇫🇮" to "finland", "🇵🇱" to "poland", "🇺🇦" to "ukraine",
                "🇵🇹" to "portugal", "🇬🇷" to "greece", "🇮🇪" to "ireland", "🇳🇿" to "new zealand", "🇮🇱" to "israel", "🇮🇷" to "iran",
                "🇮🇶" to "iraq", "🇦🇫" to "afghanistan", "🇧🇹" to "bhutan", "🇲🇻" to "maldives", "🇲🇲" to "myanmar", "🏳️" to "white flag",
                "🏴" to "black flag", "🏁" to "checkered flag", "🚩" to "triangular flag", "🏳️‍🌈" to "rainbow pride"
            ))
        )
    }

    internal fun extractPureShortEmojiTokens(raw: String): List<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 96 || !containsPossibleEmojiChar(trimmed)) return emptyList()
        val ranges = findEmojiRangesFast(trimmed)
        if (ranges.isEmpty()) return emptyList()
        val out = ArrayList<String>(9)
        var cursor = 0
        for ((rs, re) in ranges) {
            for (k in cursor until rs) {
                val ch = trimmed[k]
                if (ch != ' ' && ch != '\uFE0F' && ch != '\u200A' && ch != '\u200B') return emptyList()
            }
            var idx = rs
            while (idx < re) {
                val cp = Character.codePointAt(trimmed, idx)
                var endI = idx + Character.charCount(cp)
                if (cp in 0x1F1E6..0x1F1FF && endI < re) {
                    val nxtF = Character.codePointAt(trimmed, endI)
                    if (nxtF in 0x1F1E6..0x1F1FF) endI += Character.charCount(nxtF)
                }
                while (endI < re) {
                    val nxt = Character.codePointAt(trimmed, endI)
                    val nLen = Character.charCount(nxt)
                    when {
                        nxt == 0xFE0F || nxt == 0x20E3 || (nxt in 0x1F3FB..0x1F3FF) || (nxt in 0xE0020..0xE007F) -> endI += nLen
                        nxt == 0x200D && endI + nLen < re -> {
                            val after = Character.codePointAt(trimmed, endI + nLen)
                            endI += nLen + Character.charCount(after)
                        }
                        else -> break
                    }
                }
                out.add(trimmed.substring(idx, endI))
                if (out.size > 9) return emptyList()
                idx = endI
            }
            cursor = re
        }
        for (k in cursor until trimmed.length) {
            val ch = trimmed[k]
            if (ch != ' ' && ch != '\uFE0F' && ch != '\u200A' && ch != '\u200B') return emptyList()
        }
        return if (out.size in 1..9) out else emptyList()
    }

    internal fun countPureShortEmojiMessage(raw: String): Int = extractPureShortEmojiTokens(raw).size

    internal fun isPureShortEmojiMessage(raw: String): Boolean = extractPureShortEmojiTokens(raw).size == 1

    // ================= iOS 26.4 EMOJI AUTO-DOWNLOADER & SEAMLESS FALLBACK FONT ENGINE =================

    internal const val IOS_EMOJI_ZIP_URL =
        "https://github.com/Keinta15/Magisk-iOS-Emoji/releases/download/v26.4/Magisk_iOS_Emoji_26.4.zip"
    @Volatile internal var iosEmojiTypeface: Typeface? = null
    @Volatile internal var iosEmojiDownloadInProgress = false
    @Volatile internal var iosEmojiDownloadPct = 0
    @Volatile internal var iosEmojiLastAttemptMs = 0L
    internal val iosEmojiReadyListeners = CopyOnWriteArrayList<() -> Unit>()

    internal fun getIosEmojiDir(ctx: Context): java.io.File {
        val dir = java.io.File(ctx.applicationContext.filesDir, "nova_ios_emoji_v1")
        if (!dir.exists()) try { dir.mkdirs() } catch (_: Throwable) {}
        return dir
    }

    internal fun getIosEmojiFontFile(ctx: Context): java.io.File =
        java.io.File(getIosEmojiDir(ctx), "ios_emoji_26_4.ttf")

    internal fun isIosEmojiFontReady(ctx: Context): Boolean {
        if (iosEmojiTypeface != null) return true
        val f = getIosEmojiFontFile(ctx)
        return f.exists() && f.length() > 8_000_000L
    }

    internal fun getIosEmojiTypeface(ctx: Context? = null): Typeface? {
        iosEmojiTypeface?.let { return it }
        val app = ctx?.applicationContext ?: appCtx ?: return null
        val f = getIosEmojiFontFile(app)
        if (f.exists() && f.length() > 8_000_000L) {
            return try {
                val tf = Typeface.createFromFile(f)
                iosEmojiTypeface = tf
                tf
            } catch (_: Throwable) { null }
        }
        ensureIosEmojiFontReadyAsync(app)
        return null
    }

    private fun openUrlFollowingRedirects(rawUrl: String, maxRedirects: Int = 6): HttpURLConnection {
        var curUrl = rawUrl
        var redirects = 0
        while (true) {
            val conn = (URL(curUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 45_000
                setRequestProperty("User-Agent", "NovaPulse-Android/17")
            }
            val code = conn.responseCode
            if (code in 300..399 && redirects < maxRedirects) {
                val loc = conn.getHeaderField("Location").orEmpty().trim()
                try { conn.disconnect() } catch (_: Throwable) {}
                if (loc.isBlank()) throw RuntimeException("Empty redirect")
                curUrl = URL(URL(curUrl), loc).toString()
                redirects++
            } else {
                return conn
            }
        }
    }

    internal fun ensureIosEmojiFontReadyAsync(ctx: Context, forceRetry: Boolean = false) {
        if (iosEmojiTypeface != null) return
        val app = ctx.applicationContext
        val ttfFile = getIosEmojiFontFile(app)
        if (ttfFile.exists() && ttfFile.length() > 8_000_000L) {
            mediaIoExec.execute {
                try {
                    val tf = Typeface.createFromFile(ttfFile)
                    iosEmojiTypeface = tf
                    mainHandler.post {
                        for (cb in iosEmojiReadyListeners) {
                            try { cb.invoke() } catch (_: Throwable) {}
                        }
                    }
                } catch (_: Throwable) {
                    try { ttfFile.delete() } catch (_: Throwable) {}
                }
            }
            return
        }
        val now = System.currentTimeMillis()
        if (iosEmojiDownloadInProgress) return
        if (!forceRetry && (now - iosEmojiLastAttemptMs) < 60_000L) return
        iosEmojiDownloadInProgress = true
        iosEmojiLastAttemptMs = now
        iosEmojiDownloadPct = 1

        mediaIoExec.execute {
            val dir = getIosEmojiDir(app)
            val tmpZip = java.io.File(dir, "tmp_ios_emoji.zip")
            val tmpTtf = java.io.File(dir, "ios_emoji_26_4.ttf.tmp")
            var conn: HttpURLConnection? = null
            try {
                conn = openUrlFollowingRedirects(IOS_EMOJI_ZIP_URL)
                if (conn.responseCode in 200..299) {
                    val total = conn.contentLengthLong.takeIf { it > 0L } ?: 34_500_000L
                    conn.inputStream.use { ins ->
                        java.io.BufferedOutputStream(java.io.FileOutputStream(tmpZip), 64 * 1024).use { bos ->
                            val buf = ByteArray(64 * 1024)
                            var got = 0L
                            while (true) {
                                val r = ins.read(buf)
                                if (r <= 0) break
                                bos.write(buf, 0, r)
                                got += r
                                iosEmojiDownloadPct = ((got * 88L) / total).toInt().coerceIn(1, 88)
                            }
                        }
                    }
                    if (tmpZip.exists() && tmpZip.length() > 8_000_000L) {
                        var extracted = false
                        ZipInputStream(java.io.BufferedInputStream(java.io.FileInputStream(tmpZip), 64 * 1024)).use { zis ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val entry = zis.nextEntry ?: break
                                if (!entry.isDirectory && entry.name.endsWith(".ttf", ignoreCase = true)) {
                                    java.io.BufferedOutputStream(java.io.FileOutputStream(tmpTtf), 64 * 1024).use { fos ->
                                        while (true) {
                                            val r = zis.read(buf)
                                            if (r <= 0) break
                                            fos.write(buf, 0, r)
                                        }
                                    }
                                    extracted = tmpTtf.exists() && tmpTtf.length() > 8_000_000L
                                    zis.closeEntry()
                                    if (extracted) break
                                } else {
                                    zis.closeEntry()
                                }
                            }
                        }
                        if (extracted) {
                            if (ttfFile.exists()) ttfFile.delete()
                            tmpTtf.renameTo(ttfFile)
                            iosEmojiDownloadPct = 100
                            val loaded = Typeface.createFromFile(ttfFile)
                            iosEmojiTypeface = loaded
                            mainHandler.post {
                                for (cb in iosEmojiReadyListeners) {
                                    try { cb.invoke() } catch (_: Throwable) {}
                                }
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
            } finally {
                try { conn?.disconnect() } catch (_: Throwable) {}
                try { if (tmpZip.exists()) tmpZip.delete() } catch (_: Throwable) {}
                try { if (tmpTtf.exists()) tmpTtf.delete() } catch (_: Throwable) {}
                iosEmojiDownloadInProgress = false
            }
        }
    }

    internal class IosEmojiTypefaceSpan(private val emojiTf: Typeface) : android.text.style.MetricAffectingSpan() {
        override fun updateDrawState(ds: android.text.TextPaint) {
            ds.typeface = emojiTf
        }
        override fun updateMeasureState(paint: android.text.TextPaint) {
            paint.typeface = emojiTf
        }
    }

    private fun isBaseEmojiCodePoint(cp: Int): Boolean {
        return (cp in 0x1F000..0x1FAFF) ||
            (cp in 0x2600..0x27BF) ||
            (cp in 0x231A..0x23FF) ||
            (cp in 0x2B05..0x2B55) ||
            (cp in 0x2194..0x21AA) ||
            (cp in 0x25AA..0x25FE) ||
            cp == 0x203C || cp == 0x2049 || cp == 0x2122 || cp == 0x2139 ||
            cp == 0x3030 || cp == 0x303D || cp == 0x3297 || cp == 0x3299 ||
            cp == 0x00A9 || cp == 0x00AE
    }

    internal fun findEmojiRangesFast(s: CharSequence): ArrayList<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>()
        val n = s.length
        if (n == 0 || !containsPossibleEmojiChar(s)) return out
        var i = 0
        while (i < n) {
            val cp = Character.codePointAt(s, i)
            val charLen = Character.charCount(cp)
            val isKeycap = (cp in '0'.code..'9'.code || cp == '#'.code || cp == '*'.code) &&
                ((i + 1 < n && s[i + 1] == '⃣') || (i + 2 < n && s[i + 1] == '️' && s[i + 2] == '⃣'))
            if (isKeycap || isBaseEmojiCodePoint(cp)) {
                val start = i
                var end = i + charLen
                if (isKeycap) {
                    if (end < n && s[end] == '️') end++
                    if (end < n && s[end] == '⃣') end++
                } else {
                    if (cp in 0x1F1E6..0x1F1FF && end < n) {
                        val nextCp = Character.codePointAt(s, end)
                        if (nextCp in 0x1F1E6..0x1F1FF) end += Character.charCount(nextCp)
                    }
                    while (end < n) {
                        val nxt = Character.codePointAt(s, end)
                        val nxtLen = Character.charCount(nxt)
                        when {
                            nxt == 0xFE0F || nxt == 0x20E3 || (nxt in 0x1F3FB..0x1F3FF) || (nxt in 0xE0020..0xE007F) -> {
                                end += nxtLen
                            }
                            nxt == 0x200D && end + nxtLen < n -> {
                                val afterZwj = Character.codePointAt(s, end + nxtLen)
                                end += nxtLen + Character.charCount(afterZwj)
                            }
                            else -> break
                        }
                    }
                }
                if (out.isNotEmpty() && out[out.lastIndex].second == start) {
                    out[out.lastIndex] = out[out.lastIndex].first to end
                } else {
                    out.add(start to end)
                }
                i = end
            } else {
                i += charLen
            }
        }
        return out
    }

    // ================= 144Hz REAL TELEGRAM REACTION PARTICLE & MINI-EMOJI BURST VIEW =================

    internal class TelegramReactionBurstView(
        ctx: Context,
        anchorView: View?,
        hostView: View?,
        private var originX: Float,
        private var originY: Float,
        private val emojiStr: String,
        emojiTf: Typeface?
    ) : View(ctx) {
        private val d = ctx.resources.displayMetrics.density
        private val rnd = Random()
        private var frac = 0f
        private val anchorRef = java.lang.ref.WeakReference(anchorView)
        private val hostRef = java.lang.ref.WeakReference(hostView)
        private val hostLoc = IntArray(2)
        private val ancLoc = IntArray(2)

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
        }
        private val badgeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 2.6f * d
            color = Color.parseColor("#CC0A0F1C")
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
        }
        private val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            if (emojiTf != null) typeface = emojiTf
        }
        private val shapePath = Path()
        private val tmpRect = RectF()

        private val effectStyle: Int = when {
            emojiStr.contains("😂") || emojiStr.contains("🤣") || emojiStr.contains("😁") ||
                emojiStr.contains("😆") || emojiStr.contains("😄") || emojiStr.contains("😃") ||
                emojiStr.contains("😹") -> 1 // TG Laugh: comic HA / lol + bouncing mini faces
            emojiStr.contains("❤") || emojiStr.contains("😍") || emojiStr.contains("🥰") ||
                emojiStr.contains("😘") || emojiStr.contains("💘") || emojiStr.contains("💖") ||
                emojiStr.contains("🩷") || emojiStr.contains("💗") || emojiStr.contains("💕") ||
                emojiStr.contains("💓") || emojiStr.contains("🫶") -> 2 // TG Love: glossy rising hearts
            emojiStr.contains("🔥") || emojiStr.contains("💥") || emojiStr.contains("⚡") -> 3 // TG Fire: flame drops + embers
            emojiStr.contains("👍") || emojiStr.contains("🎉") || emojiStr.contains("🥳") ||
                emojiStr.contains("👏") || emojiStr.contains("🙌") || emojiStr.contains("✨") ||
                emojiStr.contains("⭐") || emojiStr.contains("🤩") -> 4 // TG Party/Like: confetti + sparkles + mini-emojis
            emojiStr.contains("😭") || emojiStr.contains("😢") || emojiStr.contains("🥺") ||
                emojiStr.contains("🥹") || emojiStr.contains("💧") -> 5 // TG Cry/Plead: glossy teardrops + mini-emojis
            emojiStr.contains("😡") || emojiStr.contains("😠") || emojiStr.contains("🤬") ||
                emojiStr.contains("💀") || emojiStr.contains("😈") -> 6 // TG Rage/Skull: comic !/#/@ tags + mini-emojis
            else -> 0 // Universal TG: tight expressive cluster of matching mini-emojis
        }

        private class TightEmojiNode(
            val angle: Float,
            val dist: Float,
            val lift: Float,
            val gravity: Float,
            val sizePx: Float,
            val rotStart: Float,
            val rotDelta: Float,
            val delay: Float
        )

        private class ComicWordNode(
            val word: String,
            val angle: Float,
            val dist: Float,
            val lift: Float,
            val sizePx: Float,
            val rotDeg: Float,
            val color: Int,
            val delay: Float
        )

        private class MotifParticle(
            val kind: Int, // 0=heart, 1=flame, 2=confetti, 3=teardrop, 4=spark_dot
            val angle: Float,
            val dist: Float,
            val lift: Float,
            val gravity: Float,
            val sizePx: Float,
            val rotStart: Float,
            val rotDelta: Float,
            val color: Int,
            val delay: Float
        )

        private val miniEmojis = ArrayList<TightEmojiNode>(6)
        private val comicWords = ArrayList<ComicWordNode>(4)
        private val motifs = ArrayList<MotifParticle>(9)

        init {
            isClickable = false
            isFocusable = false

            when (effectStyle) {
                1 -> { // TG Laugh (EXACT Telegram style: colorful "HA" / "lol" + tight bouncing mini laughing faces!)
                    val words = listOf(
                        Triple("lol", -132f, Color.parseColor("#FF5A5F")),
                        Triple("HA", -96f, Color.parseColor("#FACC15")),
                        Triple("HA", -52f, Color.parseColor("#38BDF8")),
                        Triple("HA", 158f, Color.parseColor("#FB7185"))
                    )
                    words.forEachIndexed { idx, (w, deg, col) ->
                        val ang = Math.toRadians((deg + (rnd.nextFloat() * 14f - 7f)).toDouble()).toFloat()
                        comicWords.add(
                            ComicWordNode(
                                word = w,
                                angle = ang,
                                dist = (21f + rnd.nextFloat() * 11f) * d,
                                lift = (5f + rnd.nextFloat() * 6f) * d,
                                sizePx = (if (w == "lol") 9.2f else 9.8f + rnd.nextFloat() * 1.4f) * d,
                                rotDeg = (rnd.nextFloat() * 34f - 17f),
                                color = col,
                                delay = idx * 0.045f
                            )
                        )
                    }
                    val eDegs = floatArrayOf(-152f, -35f, 22f, 118f, 174f)
                    eDegs.forEachIndexed { idx, deg ->
                        val ang = Math.toRadians((deg + (rnd.nextFloat() * 18f - 9f)).toDouble()).toFloat()
                        miniEmojis.add(
                            TightEmojiNode(
                                angle = ang,
                                dist = (17f + rnd.nextFloat() * 13f) * d,
                                lift = (4f + rnd.nextFloat() * 7f) * d,
                                gravity = (7f + rnd.nextFloat() * 4f) * d,
                                sizePx = (10.5f + rnd.nextFloat() * 4.5f) * d,
                                rotStart = (rnd.nextFloat() * 28f - 14f),
                                rotDelta = (rnd.nextFloat() * 34f - 17f),
                                delay = 0.02f + idx * 0.035f
                            )
                        )
                    }
                }
                2 -> { // TG Love: tight cluster of glossy hearts hugging the reaction pill
                    val cols = intArrayOf(
                        Color.parseColor("#FF2D55"),
                        Color.parseColor("#FF5C8A"),
                        Color.parseColor("#FF85A1"),
                        Color.parseColor("#FB7185"),
                        Color.parseColor("#FF3B30")
                    )
                    val degs = floatArrayOf(-155f, -118f, -84f, -48f, -14f, 34f, 152f)
                    degs.forEachIndexed { idx, deg ->
                        val ang = Math.toRadians((deg + (rnd.nextFloat() * 14f - 7f)).toDouble()).toFloat()
                        motifs.add(
                            MotifParticle(
                                kind = 0,
                                angle = ang,
                                dist = (17f + rnd.nextFloat() * 14f) * d,
                                lift = (9f + rnd.nextFloat() * 9f) * d,
                                gravity = 0f,
                                sizePx = (5.4f + rnd.nextFloat() * 3.4f) * d,
                                rotStart = (rnd.nextFloat() * 30f - 15f),
                                rotDelta = (rnd.nextFloat() * 24f - 12f),
                                color = cols[idx % cols.size],
                                delay = idx * 0.03f
                            )
                        )
                    }
                    // 2 tiny matching emojis inside the tight heart halo
                    for (k in 0 until 2) {
                        val deg = if (k == 0) -134f else -36f
                        miniEmojis.add(
                            TightEmojiNode(
                                angle = Math.toRadians(deg.toDouble()).toFloat(),
                                dist = (19f + rnd.nextFloat() * 7f) * d,
                                lift = (6f + rnd.nextFloat() * 5f) * d,
                                gravity = 2f * d,
                                sizePx = (10.5f + rnd.nextFloat() * 2.5f) * d,
                                rotStart = -10f + k * 20f,
                                rotDelta = 12f - k * 24f,
                                delay = 0.05f + k * 0.05f
                            )
                        )
                    }
                }
                3 -> { // TG Fire: rising mini flame tongues + hot gold sparks tightly around emoji
                    val cols = intArrayOf(
                        Color.parseColor("#FF5E3A"),
                        Color.parseColor("#FF9500"),
                        Color.parseColor("#FFD60A"),
                        Color.parseColor("#FF3B30")
                    )
                    val degs = floatArrayOf(-145f, -112f, -88f, -62f, -32f, -125f, -45f)
                    degs.forEachIndexed { idx, deg ->
                        val ang = Math.toRadians((deg + (rnd.nextFloat() * 14f - 7f)).toDouble()).toFloat()
                        motifs.add(
                            MotifParticle(
                                kind = if (idx < 5) 1 else 4,
                                angle = ang,
                                dist = (16f + rnd.nextFloat() * 14f) * d,
                                lift = (11f + rnd.nextFloat() * 10f) * d,
                                gravity = 0f,
                                sizePx = (if (idx < 5) 5.5f + rnd.nextFloat() * 2.8f else 2.6f + rnd.nextFloat() * 1.4f) * d,
                                rotStart = (rnd.nextFloat() * 20f - 10f),
                                rotDelta = (rnd.nextFloat() * 18f - 9f),
                                color = cols[idx % cols.size],
                                delay = idx * 0.03f
                            )
                        )
                    }
                    for (k in 0 until 2) {
                        miniEmojis.add(
                            TightEmojiNode(
                                angle = Math.toRadians((if (k == 0) -148.0 else -24.0)).toFloat(),
                                dist = (18f + rnd.nextFloat() * 8f) * d,
                                lift = (8f + rnd.nextFloat() * 6f) * d,
                                gravity = 0f,
                                sizePx = (10.5f + rnd.nextFloat() * 2.5f) * d,
                                rotStart = -8f + k * 16f,
                                rotDelta = 10f,
                                delay = 0.04f + k * 0.04f
                            )
                        )
                    }
                }
                4 -> { // TG Party / Thumbs Up / Sparkle: tight colorful confetti ribbons + mini-emojis
                    val cols = intArrayOf(
                        Color.parseColor("#38BDF8"),
                        Color.parseColor("#FACC15"),
                        Color.parseColor("#34D399"),
                        Color.parseColor("#F472B6"),
                        Color.parseColor("#A78BFA")
                    )
                    for (k in 0 until 8) {
                        val deg = (k * 45f) - 165f + (rnd.nextFloat() * 16f - 8f)
                        motifs.add(
                            MotifParticle(
                                kind = if (k % 3 == 0) 4 else 2,
                                angle = Math.toRadians(deg.toDouble()).toFloat(),
                                dist = (18f + rnd.nextFloat() * 14f) * d,
                                lift = (7f + rnd.nextFloat() * 8f) * d,
                                gravity = (7f + rnd.nextFloat() * 4f) * d,
                                sizePx = (4.2f + rnd.nextFloat() * 2.4f) * d,
                                rotStart = rnd.nextFloat() * 180f,
                                rotDelta = (rnd.nextFloat() * 140f - 70f),
                                color = cols[k % cols.size],
                                delay = k * 0.024f
                            )
                        )
                    }
                    val eDegs = floatArrayOf(-135f, -52f, 30f, 145f)
                    eDegs.forEachIndexed { idx, deg ->
                        miniEmojis.add(
                            TightEmojiNode(
                                angle = Math.toRadians((deg + (rnd.nextFloat() * 16f - 8f)).toDouble()).toFloat(),
                                dist = (17f + rnd.nextFloat() * 11f) * d,
                                lift = (5f + rnd.nextFloat() * 6f) * d,
                                gravity = 5f * d,
                                sizePx = (10f + rnd.nextFloat() * 3.5f) * d,
                                rotStart = (rnd.nextFloat() * 24f - 12f),
                                rotDelta = (rnd.nextFloat() * 28f - 14f),
                                delay = 0.03f + idx * 0.035f
                            )
                        )
                    }
                }
                5 -> { // TG Cry / Pleading: glossy cyan teardrops + mini-emojis
                    val cols = intArrayOf(
                        Color.parseColor("#38BDF8"),
                        Color.parseColor("#7DD3FC"),
                        Color.parseColor("#60A5FA")
                    )
                    val degs = floatArrayOf(-150f, -112f, -68f, -30f, 28f, 152f)
                    degs.forEachIndexed { idx, deg ->
                        motifs.add(
                            MotifParticle(
                                kind = 3,
                                angle = Math.toRadians((deg + (rnd.nextFloat() * 12f - 6f)).toDouble()).toFloat(),
                                dist = (16f + rnd.nextFloat() * 13f) * d,
                                lift = (3f + rnd.nextFloat() * 5f) * d,
                                gravity = (11f + rnd.nextFloat() * 5f) * d,
                                sizePx = (4.6f + rnd.nextFloat() * 2.2f) * d,
                                rotStart = (rnd.nextFloat() * 24f - 12f),
                                rotDelta = (rnd.nextFloat() * 18f - 9f),
                                color = cols[idx % cols.size],
                                delay = idx * 0.035f
                            )
                        )
                    }
                    for (k in 0 until 3) {
                        val deg = -140f + k * 105f
                        miniEmojis.add(
                            TightEmojiNode(
                                angle = Math.toRadians(deg.toDouble()).toFloat(),
                                dist = (17f + rnd.nextFloat() * 9f) * d,
                                lift = 4f * d,
                                gravity = 8f * d,
                                sizePx = (10.5f + rnd.nextFloat() * 3f) * d,
                                rotStart = -10f + k * 10f,
                                rotDelta = 12f,
                                delay = 0.04f + k * 0.04f
                            )
                        )
                    }
                }
                6 -> { // TG Rage / Skull: comic ! / # / @ + mini-emojis
                    val tags = listOf(
                        Triple("!", -128f, Color.parseColor("#EF4444")),
                        Triple("#", -82f, Color.parseColor("#F97316")),
                        Triple("@", -42f, Color.parseColor("#FACC15"))
                    )
                    tags.forEachIndexed { idx, (w, deg, col) ->
                        comicWords.add(
                            ComicWordNode(
                                word = w,
                                angle = Math.toRadians(deg.toDouble()).toFloat(),
                                dist = (19f + rnd.nextFloat() * 10f) * d,
                                lift = (5f + rnd.nextFloat() * 5f) * d,
                                sizePx = (11f + rnd.nextFloat() * 2f) * d,
                                rotDeg = (rnd.nextFloat() * 30f - 15f),
                                color = col,
                                delay = idx * 0.04f
                            )
                        )
                    }
                    val eDegs = floatArrayOf(-156f, -18f, 45f, 138f)
                    eDegs.forEachIndexed { idx, deg ->
                        miniEmojis.add(
                            TightEmojiNode(
                                angle = Math.toRadians(deg.toDouble()).toFloat(),
                                dist = (17f + rnd.nextFloat() * 11f) * d,
                                lift = 4f * d,
                                gravity = 6f * d,
                                sizePx = (10.5f + rnd.nextFloat() * 3.5f) * d,
                                rotStart = -14f + idx * 9f,
                                rotDelta = 22f - idx * 10f,
                                delay = 0.02f + idx * 0.035f
                            )
                        )
                    }
                }
                else -> { // Universal TG: tight expressive cluster of 6 mini-emojis hugging the pill!
                    val degs = floatArrayOf(-150f, -104f, -54f, -12f, 44f, 146f)
                    degs.forEachIndexed { idx, deg ->
                        miniEmojis.add(
                            TightEmojiNode(
                                angle = Math.toRadians((deg + (rnd.nextFloat() * 16f - 8f)).toDouble()).toFloat(),
                                dist = (16f + rnd.nextFloat() * 13f) * d,
                                lift = (5f + rnd.nextFloat() * 7f) * d,
                                gravity = (6f + rnd.nextFloat() * 4f) * d,
                                sizePx = (10f + rnd.nextFloat() * 4.2f) * d,
                                rotStart = (rnd.nextFloat() * 28f - 14f),
                                rotDelta = (rnd.nextFloat() * 32f - 16f),
                                delay = idx * 0.03f
                            )
                        )
                    }
                }
            }
        }

        private fun syncOriginToAnchor() {
            val anc = anchorRef.get() ?: return
            val host = hostRef.get() ?: return
            if (!anc.isAttachedToWindow || !host.isAttachedToWindow || anc.width <= 0 || anc.height <= 0) return
            host.getLocationInWindow(hostLoc)
            anc.getLocationInWindow(ancLoc)
            originX = ancLoc[0] - hostLoc[0] + anc.width * 0.5f
            originY = ancLoc[1] - hostLoc[1] + anc.height * 0.5f
        }

        fun startAndCleanup(parent: ViewGroup) {
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 760L
                interpolator = android.view.animation.LinearInterpolator()
                addUpdateListener { a ->
                    frac = a.animatedValue as Float
                    syncOriginToAnchor()
                    postInvalidateOnAnimation()
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        try { parent.removeView(this@TelegramReactionBurstView) } catch (_: Throwable) {}
                    }
                })
                start()
            }
        }

        private fun easeOutBack(t: Float): Float {
            val c1 = 1.45f
            val c3 = c1 + 1f
            val x = t - 1f
            return 1f + c3 * x * x * x + c1 * x * x
        }

        override fun onDraw(canvas: Canvas) {
            // 1. Draw Emoji-Specific Vector Motifs (Hearts / Flames / Confetti / Teardrops)
            for (m in motifs) {
                val t = ((frac - m.delay) / (0.90f - m.delay)).coerceIn(0f, 1f)
                if (t <= 0f || t >= 1f) continue
                val ease = 1f - (1f - t) * (1f - t) * (1f - t)
                val px = originX + kotlin.math.cos(m.angle) * m.dist * ease
                val py = originY + kotlin.math.sin(m.angle) * m.dist * ease - m.lift * ease + m.gravity * t * t
                val sc = when {
                    t < 0.22f -> easeOutBack((t / 0.22f).coerceIn(0f, 1f))
                    t < 0.68f -> 1f
                    else -> (1f - (t - 0.68f) / 0.32f).coerceAtLeast(0f)
                }
                if (sc <= 0.04f) continue
                val alpha = if (t < 0.64f) 248 else (((1f - t) / 0.36f) * 248f).toInt().coerceIn(0, 255)
                fillPaint.color = m.color
                fillPaint.alpha = alpha

                canvas.save()
                canvas.translate(px, py)
                canvas.rotate(m.rotStart + m.rotDelta * ease)
                canvas.scale(sc, sc)
                val s = m.sizePx
                when (m.kind) {
                    0 -> { // Glossy Vector Heart
                        shapePath.reset()
                        shapePath.moveTo(0f, s * 0.85f)
                        shapePath.cubicTo(-s * 1.25f, s * 0.05f, -s * 0.95f, -s * 1.05f, 0f, -s * 0.32f)
                        shapePath.cubicTo(s * 0.95f, -s * 1.05f, s * 1.25f, s * 0.05f, 0f, s * 0.85f)
                        shapePath.close()
                        canvas.drawPath(shapePath, fillPaint)
                        fillPaint.color = Color.WHITE
                        fillPaint.alpha = (alpha * 0.45f).toInt()
                        canvas.drawCircle(-s * 0.32f, -s * 0.28f, s * 0.16f, fillPaint)
                    }
                    1 -> { // Stylized Rising Flame Droplet
                        shapePath.reset()
                        shapePath.moveTo(0f, -s * 1.05f)
                        shapePath.cubicTo(s * 0.85f, -s * 0.15f, s * 0.72f, s * 0.88f, 0f, s * 0.88f)
                        shapePath.cubicTo(-s * 0.72f, s * 0.88f, -s * 0.85f, -s * 0.15f, 0f, -s * 1.05f)
                        shapePath.close()
                        canvas.drawPath(shapePath, fillPaint)
                    }
                    2 -> { // Tilted Confetti Ribbon
                        tmpRect.set(-s * 0.85f, -s * 0.36f, s * 0.85f, s * 0.36f)
                        canvas.drawRoundRect(tmpRect, s * 0.24f, s * 0.24f, fillPaint)
                    }
                    3 -> { // Glossy Teardrop
                        shapePath.reset()
                        shapePath.moveTo(0f, -s * 1.0f)
                        shapePath.cubicTo(s * 0.78f, 0f, s * 0.72f, s * 0.92f, 0f, s * 0.92f)
                        shapePath.cubicTo(-s * 0.72f, s * 0.92f, -s * 0.78f, 0f, 0f, -s * 1.0f)
                        shapePath.close()
                        canvas.drawPath(shapePath, fillPaint)
                        fillPaint.color = Color.WHITE
                        fillPaint.alpha = (alpha * 0.50f).toInt()
                        canvas.drawCircle(-s * 0.20f, s * 0.20f, s * 0.15f, fillPaint)
                    }
                    else -> {
                        canvas.drawCircle(0f, 0f, s, fillPaint)
                    }
                }
                canvas.restore()
            }

            // 2. Draw Tight Bouncing Mini-Emojis Hugging the Reaction Pill
            for (me in miniEmojis) {
                val t = ((frac - me.delay) / (0.94f - me.delay)).coerceIn(0f, 1f)
                if (t <= 0f || t >= 1f) continue
                val ease = 1f - (1f - t) * (1f - t) * (1f - t)
                val px = originX + kotlin.math.cos(me.angle) * me.dist * ease
                val py = originY + kotlin.math.sin(me.angle) * me.dist * ease - me.lift * ease + me.gravity * t * t
                val sc = when {
                    t < 0.24f -> easeOutBack((t / 0.24f).coerceIn(0f, 1f))
                    t < 0.68f -> 1f - ((t - 0.24f) / 0.44f) * 0.08f
                    else -> (0.92f * (1f - (t - 0.68f) / 0.32f)).coerceAtLeast(0f)
                }
                if (sc <= 0.05f) continue
                val alpha = if (t < 0.66f) 255 else (((1f - t) / 0.34f) * 255f).toInt().coerceIn(0, 255)
                emojiPaint.textSize = me.sizePx
                emojiPaint.alpha = alpha
                val fm = emojiPaint.fontMetrics
                val baseY = -(fm.ascent + fm.descent) * 0.5f
                canvas.save()
                canvas.translate(px, py)
                canvas.rotate(me.rotStart + me.rotDelta * ease)
                canvas.scale(sc, sc)
                canvas.drawText(emojiStr, 0f, baseY, emojiPaint)
                canvas.restore()
            }

            // 3. Draw Telegram-Signature Comic Words ("HA", "lol", "!") tightly around the reaction!
            for (cw in comicWords) {
                val t = ((frac - cw.delay) / (0.92f - cw.delay)).coerceIn(0f, 1f)
                if (t <= 0f || t >= 1f) continue
                val ease = 1f - (1f - t) * (1f - t) * (1f - t)
                val px = originX + kotlin.math.cos(cw.angle) * cw.dist * ease
                val py = originY + kotlin.math.sin(cw.angle) * cw.dist * ease - cw.lift * ease
                val sc = when {
                    t < 0.24f -> easeOutBack((t / 0.24f).coerceIn(0f, 1f))
                    t < 0.68f -> 1f
                    else -> (1f - (t - 0.68f) / 0.32f).coerceAtLeast(0f)
                }
                if (sc <= 0.05f) continue
                val alpha = if (t < 0.66f) 255 else (((1f - t) / 0.34f) * 255f).toInt().coerceIn(0, 255)
                badgeTextPaint.textSize = cw.sizePx
                badgeTextPaint.color = cw.color
                badgeTextPaint.alpha = alpha
                badgeStrokePaint.textSize = cw.sizePx
                badgeStrokePaint.alpha = (alpha * 0.85f).toInt()
                val fm = badgeTextPaint.fontMetrics
                val baseY = -(fm.ascent + fm.descent) * 0.5f
                canvas.save()
                canvas.translate(px, py)
                canvas.rotate(cw.rotDeg)
                canvas.scale(sc, sc)
                canvas.drawText(cw.word, 0f, baseY, badgeStrokePaint)
                canvas.drawText(cw.word, 0f, baseY, badgeTextPaint)
                canvas.restore()
            }
        }
    }

    internal fun applyCustomEmojisToEditable(
        ctx: Context,
        editable: Editable,
        emojiPx: Int,
        liftPx: Int,
        onAsyncDecoded: (() -> Unit)? = null
    ) {
        if (editable.isEmpty()) return
        val existing = editable.getSpans(0, editable.length, IosEmojiTypefaceSpan::class.java)
        if (!containsPossibleEmojiChar(editable)) {
            for (sp in existing) editable.removeSpan(sp)
            return
        }
        val iosTf = getIosEmojiTypeface(ctx) ?: return
        val desired = findEmojiRangesFast(editable)
        val kept = HashSet<Long>()
        for (sp in existing) {
            val s = editable.getSpanStart(sp)
            val e = editable.getSpanEnd(sp)
            if (desired.any { it.first == s && it.second == e }) {
                kept.add((s.toLong() shl 32) or (e.toLong() and 0xFFFFFFFFL))
            } else {
                editable.removeSpan(sp)
            }
        }
        for ((s, e) in desired) {
            val k = (s.toLong() shl 32) or (e.toLong() and 0xFFFFFFFFL)
            if (!kept.contains(k) && s < e && e <= editable.length) {
                editable.setSpan(IosEmojiTypefaceSpan(iosTf), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }

    internal val CHAT_URL_RX = Regex("""https?://\S+|www\.\S+""", RegexOption.IGNORE_CASE)

    internal fun extractFirstUrlFromText(raw: String): String? {
        val hit = CHAT_URL_RX.find(raw)?.value?.trimEnd('.', ',', ')', ']', '!', '?') ?: return null
        return if (hit.startsWith("http", ignoreCase = true)) hit else "https://$hit"
    }

    internal val MD_BOLD_ITALIC_STAR_RX = Regex("""\*\*\*([^\s*](?:.*?[^\s*])?)\*\*\*""")
    internal val MD_BOLD_ITALIC_UND_RX = Regex("""(?<!\w)___([^\s_](?:.*?[^\s_])?)___(?!\w)""")
    internal val MD_BOLD2_RX = Regex("""\*\*([^\s*](?:.*?[^\s*])?)\*\*""")
    internal val MD_BOLD_UND_RX = Regex("""(?<!\w)__([^\s_](?:.*?[^\s_])?)__(?!\w)""")
    internal val MD_ITALIC_STAR_RX = Regex("""(?<!\*)\*([^\s*](?:[^*\n]*?[^\s*])?)\*(?!\*)""")
    internal val MD_ITALIC_RX = Regex("""(?<!\w)_([^\s_](?:[^_\n]*?[^\s_])?)_(?!\w)""")
    internal val MD_STRIKE_RX = Regex("""~~([^\s~](?:[^~\n]*?[^\s~])?)~~""")
    internal val MD_SPOILER_RX = Regex("""\|\|([^\|\n]+)\|\|""")
    internal val MD_CODE_RX = Regex("""`([^`\n]+)`""")

    /**
     * Static Zero-Lag Telegram Spoiler Span (0% idle CPU/GPU, tap to reveal/hide instantly!).
     * Draws a frosted concealed capsule with deterministic starry micro-speckles while hidden.
     */
    internal class ChatSpoilerSpan(
        private val onDarkBg: Boolean,
        private val density: Float,
        private val seed: Int
    ) : android.text.style.ReplacementSpan() {
        var revealed: Boolean = false
        private val padH = 5.5f * density
        private val padV = 1.6f * density
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.9f * density
        }
        private val speckPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val tmpRect = RectF()

        override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int {
            return (paint.measureText(text, start, end) + padH * 2f + 2f * density).toInt()
        }

        override fun draw(
            canvas: Canvas,
            text: CharSequence,
            start: Int,
            end: Int,
            x: Float,
            top: Int,
            y: Int,
            bottom: Int,
            paint: Paint
        ) {
            val tw = paint.measureText(text, start, end)
            val fm = paint.fontMetrics
            val rLeft = x + 1f * density
            val rTop = y + fm.ascent - padV
            val rRight = rLeft + tw + padH * 2f
            val rBot = y + fm.descent + padV
            tmpRect.set(rLeft, rTop, rRight, rBot)
            val rad = 7f * density

            if (revealed) {
                bgPaint.color = if (onDarkBg) Color.parseColor("#26FFFFFF") else Color.parseColor("#180F172A")
                canvas.drawRoundRect(tmpRect, rad, rad, bgPaint)
                canvas.drawText(text, start, end, rLeft + padH, y.toFloat(), paint)
                return
            }

            // Static Frosted Starry Dust Concealer (ZERO ValueAnimator -> 0% lag!)
            bgPaint.color = if (onDarkBg) Color.parseColor("#54CBD5E1") else Color.parseColor("#4D475569")
            rimPaint.color = if (onDarkBg) Color.parseColor("#55FFFFFF") else Color.parseColor("#380F172A")
            canvas.drawRoundRect(tmpRect, rad, rad, bgPaint)
            canvas.drawRoundRect(tmpRect, rad, rad, rimPaint)

            val w = (tmpRect.width() - 6f * density).coerceAtLeast(8f)
            val h = (tmpRect.height() - 4f * density).coerceAtLeast(6f)
            val speckCount = (w / (3.9f * density)).toInt().coerceIn(8, 56)
            var s = (seed * 1103515245 + 12345) xor ((end - start) * 2654435761L).toInt()
            for (k in 0 until speckCount) {
                s = s * 1664525 + 1013904223
                val ux = ((s ushr 16) and 0xFFFF) / 65535f
                s = s * 1664525 + 1013904223
                val uy = ((s ushr 16) and 0xFFFF) / 65535f
                val alpha = 115 + ((s ushr 8) and 0x7F)
                val radDot = (0.75f + (((s ushr 4) and 0x7) / 7f) * 0.95f) * density
                speckPaint.color = if (onDarkBg) Color.argb(alpha, 255, 255, 255) else Color.argb(alpha, 15, 23, 42)
                canvas.drawCircle(tmpRect.left + 3f * density + ux * w, tmpRect.top + 2f * density + uy * h, radDot, speckPaint)
            }
        }
    }
    internal val MD_PILL_LINK_RX = Regex("""\[\[([a-zA-Z]+):\[([^\]\n]+)\]\((https?://[^\s)]+|www\.[^\s)]+)\)\]\]""", RegexOption.IGNORE_CASE)
    internal val MD_ESCAPE_RX = Regex("""\\([\\`*_{}\[\]()#+\-.!~|>$])""")

    internal fun hasRichBlockSyntaxFast(raw: String): Boolean {
        if (raw.length < 4) return false
        return raw.contains("```") ||
            raw.contains("$$") ||
            raw.contains("\\[") ||
            raw.contains("\\boxed{") ||
            (raw.contains("|") && raw.contains("---"))
    }

    internal class ChatRoundedPillSpan(
        internal val bgColor: Int,
        internal val borderColor: Int,
        internal val textColor: Int,
        internal val density: Float,
        internal val italicText: Boolean = false,
        internal val monoText: Boolean = false,
        internal val underlined: Boolean = false
    ) : android.text.style.ReplacementSpan() {
        private val padH = 8.5f * density
        private val padV = 2.4f * density
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = bgColor }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.1f * density; color = borderColor }
        private val tmpRect = RectF()

        override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int {
            val prevS = paint.textSize; val prevB = paint.isFakeBoldText
            paint.textSize = prevS * 0.86f; paint.isFakeBoldText = true
            val w = paint.measureText(text, start, end) + padH * 2f + 4f * density
            if (fm != null) {
                val extra = (padV + 1.5f * density).toInt()
                val pfm = paint.fontMetricsInt
                fm.ascent = minOf(fm.ascent, pfm.ascent - extra)
                fm.top = minOf(fm.top, pfm.top - extra)
                fm.descent = maxOf(fm.descent, pfm.descent + extra)
                fm.bottom = maxOf(fm.bottom, pfm.bottom + extra)
            }
            paint.textSize = prevS; paint.isFakeBoldText = prevB
            return w.toInt()
        }

        override fun draw(canvas: Canvas, text: CharSequence, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
            val prevC = paint.color; val prevS = paint.textSize; val prevB = paint.isFakeBoldText
            paint.textSize = prevS * 0.86f; paint.isFakeBoldText = true
            val tw = paint.measureText(text, start, end)
            val fm = paint.fontMetrics
            val rectTop = y + fm.ascent - padV
            val rectBot = y + fm.descent + padV
            tmpRect.set(x + 2f * density, rectTop, x + 2f * density + tw + padH * 2f, rectBot)
            val rect = tmpRect
            val pillRad = rect.height() / 2f
            canvas.drawRoundRect(rect, pillRad, pillRad, bgPaint)
            canvas.drawRoundRect(rect, pillRad, pillRad, rimPaint)
            val prevSkew = paint.textSkewX
            val prevTf = paint.typeface
            val prevUl = paint.isUnderlineText
            if (italicText) paint.textSkewX = -0.22f
            if (monoText) paint.typeface = Typeface.MONOSPACE
            if (underlined) paint.isUnderlineText = true
            paint.color = textColor
            val textY = rect.centerY() - (fm.ascent + fm.descent) / 2f
            canvas.drawText(text, start, end, rect.left + padH, textY, paint)
            paint.color = prevC; paint.textSize = prevS; paint.isFakeBoldText = prevB
            paint.textSkewX = prevSkew; paint.typeface = prevTf; paint.isUnderlineText = prevUl
        }
    }

    internal class ChatQuoteFlashSpan(
        internal val bgColor: Int,
        internal val borderColor: Int,
        internal val textColor: Int,
        internal val density: Float
    ) : android.text.style.ReplacementSpan() {
        private val padH = 4f * density
        private val padV = 1.5f * density
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = bgColor }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * density; color = borderColor }
        private val tmpRect = RectF()

        override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int {
            return (paint.measureText(text, start, end) + padH * 2f).toInt()
        }

        override fun draw(canvas: Canvas, text: CharSequence, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
            val prevC = paint.color
            val tw = paint.measureText(text, start, end)
            val fm = paint.fontMetrics
            tmpRect.set(x, y + fm.ascent - padV, x + tw + padH * 2f, y + fm.descent + padV)
            val rect = tmpRect
            val r = 6f * density
            canvas.drawRoundRect(rect, r, r, bgPaint)
            canvas.drawRoundRect(rect, r, r, rimPaint)
            paint.color = textColor
            canvas.drawText(text, start, end, x + padH, y.toFloat(), paint)
            paint.color = prevC
        }
    }

    internal val MD_LINK_RX = Regex("""\[([^\]\n]+)\]\((https?://[^\s)]+|www\.[^\s)]+)\)""", RegexOption.IGNORE_CASE)

    private val MD_PILL_SIMPLE_RX = Regex("""\[\[[a-zA-Z]+:[^\]]+\]\]""")
    private val MD_BLOCK_PROMPT_RX = Regex("""(?m)^(#{1,6}\s+\S|>{1,4}\s+\S|\s*[-*+]\s+\[[ xX]\]\s+\S)""")
    private val MD_INLINE_MATH_RX = Regex("""(?<!\$)\$(?!\$)([^$\n]+?)(?<!\$)\$(?!\$)""")
    private val MD_CURRENCY_NUM_RX = Regex("""^\d[\d,.\s]*(?:[kKmMbB])?$""")
    private val MD_STASH_PROTECT_RX = Regex(
        "\uE020C\\d+\uE021|\uE022E\\d+\uE023|`[^`\\n]+`|https?://[^\\s)\\]]+|www\\.[^\\s)\\]]+",
        RegexOption.IGNORE_CASE
    )
    private val MD_LINE_HEADING_RX = Regex("""^(#{1,6})\s+(.+)$""")
    private val MD_LINE_DIVIDER_RX = Regex("""^([-*_])\1{2,}$""")
    private val MD_LINE_QUOTE_RX = Regex("""^(>{1,4})\s*(.*)$""")
    private val MD_LINE_TASK_RX = Regex("""^(\s*)[-*+]\s+\[([ xX])\]\s+(.+)$""")
    private val MD_LINE_BULLET_RX = Regex("""^(\s*)[-*+]\s+(.+)$""")
    private val MD_STRIP_EMPH_RX = Regex("""[*_]+""")
    private val MD_STRIP_EMPH_STRIKE_RX = Regex("""[*_~]+""")
    private val MD_BOXED_UNI_RX = Regex("""⟪([^⟫\n]+)⟫""")
    private val MD_PILL_TONE_RX = Regex("""\[\[([a-zA-Z]+):([^\]\n]+)\]\]""")
    private val MD_CODE_TOK_RX = Regex("\uE020C(\\d+)\uE021")

    internal fun hasMarkdownSyntaxForPrompt(raw: String): Boolean {
        val len = raw.length
        if (len < 3) return false
        // 0.001ms fast-path: normal Hindi/English typing without syntax punctuation skips ALL regexes!
        var hasTrig = false
        for (i in 0 until len) {
            when (raw[i]) {
                '*', '_', '~', '|', '`', '[', '#', '>', '$', '\\' -> { hasTrig = true; break }
            }
        }
        if (!hasTrig) return false
        val s = raw.trim()
        if (s.length < 3) return false
        if (hasRichBlockSyntaxFast(s)) return true
        if (s.contains('*') && (MD_BOLD_ITALIC_STAR_RX.containsMatchIn(s) || MD_BOLD2_RX.containsMatchIn(s) || MD_ITALIC_STAR_RX.containsMatchIn(s))) return true
        if (s.contains('_') && (MD_BOLD_ITALIC_UND_RX.containsMatchIn(s) || MD_BOLD_UND_RX.containsMatchIn(s) || MD_ITALIC_RX.containsMatchIn(s))) return true
        if (s.contains('~') && MD_STRIKE_RX.containsMatchIn(s)) return true
        if (s.contains("||") && MD_SPOILER_RX.containsMatchIn(s)) return true
        if (s.contains('`') && MD_CODE_RX.containsMatchIn(s)) return true
        if (s.contains('[') && (MD_PILL_LINK_RX.containsMatchIn(s) || MD_LINK_RX.containsMatchIn(s) || MD_PILL_SIMPLE_RX.containsMatchIn(s))) return true
        if (MD_BLOCK_PROMPT_RX.containsMatchIn(s)) return true
        if (s.contains('$') && MD_INLINE_MATH_RX.findAll(s).any { mm ->
                val c = mm.groupValues[1]
                c.isNotEmpty() && !c.first().isWhitespace() && !c.last().isWhitespace() &&
                    (c.any { it in "=+-*/^_\\→⇌αβγθλμπσΩΔ√" } || !MD_CURRENCY_NUM_RX.matches(c))
            }) return true
        return false
    }

    internal fun hasInlineRichMathOrPillFast(raw: String): Boolean {
        if (raw.length < 2) return false
        return raw.contains("$") || raw.contains("\\") || raw.contains("[[") ||
            raw.contains("](") ||
            raw.startsWith("#") || raw.contains("\n#") ||
            raw.startsWith(">") || raw.contains("\n>") ||
            raw.startsWith("- ") || raw.contains("\n- ") ||
            raw.startsWith("* ") || raw.contains("\n* ") ||
            raw.startsWith("+ ") || raw.contains("\n+ ") ||
            raw.contains("  - ") || raw.contains("  * ") || raw.contains("  + ") ||
            raw.contains("- [") || raw.contains("* [") ||
            raw.contains("---") || raw.contains("***") || raw.contains("___")
    }

    internal fun resolveChatPillColors(toneRaw: String, onDarkBg: Boolean): Triple<Int, Int, Int> {
        val tone = toneRaw.lowercase(Locale.ENGLISH)
        return if (onDarkBg) {
            when (tone) {
                "green", "success", "done", "pass", "active" -> Triple(Color.parseColor("#4D10B981"), Color.parseColor("#CC34D399"), Color.parseColor("#ECFDF5"))
                "red", "danger", "error", "fail" -> Triple(Color.parseColor("#52EF4444"), Color.parseColor("#CCF87171"), Color.parseColor("#FEF2F2"))
                "yellow" -> Triple(Color.parseColor("#52EAB308"), Color.parseColor("#CCFDE047"), Color.parseColor("#FEFCE8"))
                "orange" -> Triple(Color.parseColor("#52F97316"), Color.parseColor("#CCFB923C"), Color.parseColor("#FFF7ED"))
                "gold", "amber", "warn", "pending", "premium" -> Triple(Color.parseColor("#52F59E0B"), Color.parseColor("#CCFBBF24"), Color.parseColor("#FFFBEB"))
                "purple", "violet" -> Triple(Color.parseColor("#52A855F7"), Color.parseColor("#CCC084FC"), Color.parseColor("#FAF5FF"))
                "pink", "rose" -> Triple(Color.parseColor("#52EC4899"), Color.parseColor("#CCF472B6"), Color.parseColor("#FDF2F8"))
                "cyan", "teal", "sky" -> Triple(Color.parseColor("#4D06B6D4"), Color.parseColor("#CC22D3EE"), Color.parseColor("#ECFEFF"))
                "gray", "grey", "muted", "disabled" -> Triple(Color.parseColor("#5264748B"), Color.parseColor("#CC94A3B8"), Color.parseColor("#F1F5F9"))
                else -> Triple(Color.parseColor("#4D38BDF8"), Color.parseColor("#CC7DD3FC"), Color.parseColor("#F0F9FF"))
            }
        } else {
            when (tone) {
                "green", "success", "done", "pass", "active" -> Triple(Color.parseColor("#DCFCE7"), Color.parseColor("#22C55E"), Color.parseColor("#15803D"))
                "red", "danger", "error", "fail" -> Triple(Color.parseColor("#FEE2E2"), Color.parseColor("#EF4444"), Color.parseColor("#B91C1C"))
                "yellow" -> Triple(Color.parseColor("#FEF9C3"), Color.parseColor("#EAB308"), Color.parseColor("#854D0E"))
                "orange" -> Triple(Color.parseColor("#FFEDD5"), Color.parseColor("#F97316"), Color.parseColor("#9A3412"))
                "gold", "amber", "warn", "pending", "premium" -> Triple(Color.parseColor("#FEF3C7"), Color.parseColor("#F59E0B"), Color.parseColor("#B45309"))
                "purple", "violet" -> Triple(Color.parseColor("#F3E8FF"), Color.parseColor("#A855F7"), Color.parseColor("#7E22CE"))
                "pink", "rose" -> Triple(Color.parseColor("#FCE7F3"), Color.parseColor("#EC4899"), Color.parseColor("#9D174D"))
                "cyan", "teal", "sky" -> Triple(Color.parseColor("#CFFAFE"), Color.parseColor("#06B6D4"), Color.parseColor("#0E7490"))
                "gray", "grey", "muted", "disabled" -> Triple(Color.parseColor("#F1F5F9"), Color.parseColor("#94A3B8"), Color.parseColor("#334155"))
                else -> Triple(Color.parseColor("#E0F2FE"), Color.parseColor("#38BDF8"), Color.parseColor("#0369A1"))
            }
        }
    }

    internal fun convertFriendChatLatexSafe(raw: String): String {
        if (!raw.contains("\\") && !raw.contains("$") && !raw.contains("^") && !raw.contains("_")) return raw
        // Protect URLs and inline code spans so underscores/slashes inside links or code are NEVER altered!
        val stash = ArrayList<String>()
        var protectedStr = MD_STASH_PROTECT_RX.replace(raw) { m ->
            val key = "\uE010STASH${stash.size}\uE011"
            stash.add(m.value)
            key
        }
        protectedStr = NovaAiAssistant.convertLatexSymbolsToUnicode(protectedStr)
        stash.forEachIndexed { idx, orig ->
            protectedStr = protectedStr.replace("\uE010STASH${idx}\uE011", orig)
        }
        return protectedStr
    }

    internal fun buildRichChatTextWithCustomEmojis(
        ctx: Context,
        raw: String,
        emojiPx: Int,
        mentionColor: Int,
        liftPx: Int = 0,
        searchHighlightQuery: String = "",
        onDarkBg: Boolean = true,
        enableMarkdown: Boolean = false
    ): CharSequence {
        val hasMention = raw.contains('@')
        val hasUrl = raw.contains("http", ignoreCase = true) || raw.contains("www.", ignoreCase = true)
        val hasEmoji = containsPossibleEmojiChar(raw)
        val hasMd = enableMarkdown && (raw.contains('*') || raw.contains('_') || raw.contains('~') || raw.contains("||") || raw.contains('`') || raw.contains('\\'))
        val hasRich = enableMarkdown && hasInlineRichMathOrPillFast(raw)
        val hasSearch = searchHighlightQuery.isNotBlank()
        if (!hasMention && !hasUrl && !hasEmoji && !hasMd && !hasRich && !hasSearch) return "$raw\u200A"

        // 1. Stash inline `code` spans FIRST (only when Markdown is enabled!)
        val inlineCodeStash = ArrayList<String>()
        var stashedInput = if (enableMarkdown && raw.contains('`')) {
            MD_CODE_RX.replace(raw) { m ->
                val tok = "\uE020C${inlineCodeStash.size}\uE021"
                inlineCodeStash.add(m.groupValues[1])
                tok
            }
        } else raw

        // 2. Stash backslash-escaped Markdown chars ONLY when Markdown is enabled!
        val escapedCharStash = ArrayList<String>()
        if (enableMarkdown && stashedInput.contains('\\')) {
            stashedInput = MD_ESCAPE_RX.replace(stashedInput) { m ->
                val tok = "\uE022E${escapedCharStash.size}\uE023"
                escapedCharStash.add(m.groupValues[1])
                tok
            }
        }

        val preText = if (hasRich) convertFriendChatLatexSafe(stashedInput) else stashedInput
        val ssb = SpannableStringBuilder(preText)
        val dNow = ctx.resources.displayMetrics.density

        // 3. Block-level lines: Headings H1..H6, Dividers, Nested Quotes (>, >>, >>>), Task Checkboxes, Nested Lists (-, *, +)
        if (hasRich) {
            val lineStartOffsets = ArrayList<Pair<Int, Int>>()
            var pos = 0
            val strNow = ssb.toString()
            while (pos <= strNow.length) {
                val nl = strNow.indexOf('\n', pos)
                val end = if (nl < 0) strNow.length else nl
                lineStartOffsets.add(pos to end)
                if (nl < 0) break
                pos = nl + 1
            }
            val hRx = MD_LINE_HEADING_RX
            val divRx = MD_LINE_DIVIDER_RX
            val quoteRx = MD_LINE_QUOTE_RX
            val taskRx = MD_LINE_TASK_RX
            val bulletRx = MD_LINE_BULLET_RX
            for ((ls, le) in lineStartOffsets.reversed()) {
                val seg = ssb.substring(ls, le)
                val tr = seg.trim()
                val hMatch = hRx.matchEntire(tr)
                val tMatch = taskRx.matchEntire(seg)
                val bMatch = bulletRx.matchEntire(seg)
                val qMatch = quoteRx.matchEntire(tr)
                when {
                    hMatch != null -> {
                        val level = hMatch.groupValues[1].length
                        val hTxt = hMatch.groupValues[2].trim()
                        val relSize = when (level) {
                            1 -> 1.42f
                            2 -> 1.26f
                            3 -> 1.14f
                            4 -> 1.06f
                            5 -> 1.01f
                            else -> 0.96f
                        }
                        ssb.replace(ls, le, hTxt)
                        ssb.setSpan(StyleSpan(Typeface.BOLD), ls, ls + hTxt.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        ssb.setSpan(android.text.style.RelativeSizeSpan(relSize), ls, ls + hTxt.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    divRx.matches(tr) -> {
                        val div = "──────────────────────"
                        ssb.replace(ls, le, div)
                        ssb.setSpan(
                            ForegroundColorSpan(if (onDarkBg) Color.argb(120, 226, 232, 240) else Color.argb(135, 100, 116, 139)),
                            ls, ls + div.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                    }
                    qMatch != null -> {
                        val depth = qMatch.groupValues[1].length
                        val barPrefix = "▎".repeat(depth) + " "
                        val qTxt = barPrefix + qMatch.groupValues[2]
                        ssb.replace(ls, le, qTxt)
                        ssb.setSpan(
                            ForegroundColorSpan(if (onDarkBg) Color.parseColor("#93C5FD") else Color.parseColor("#3B82F6")),
                            ls, ls + barPrefix.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                        ssb.setSpan(StyleSpan(Typeface.ITALIC), ls + barPrefix.length, ls + qTxt.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    tMatch != null -> {
                        val indentSpaces = tMatch.groupValues[1].length
                        val done = tMatch.groupValues[2].equals("x", ignoreCase = true)
                        val body = tMatch.groupValues[3]
                        val padStr = "  ".repeat((indentSpaces / 2).coerceAtMost(3))
                        val boxSym = if (done) "☑ " else "☐ "
                        val outTxt = "$padStr$boxSym$body"
                        ssb.replace(ls, le, outTxt)
                        val symStart = ls + padStr.length
                        ssb.setSpan(
                            ForegroundColorSpan(if (done) Color.parseColor(if (onDarkBg) "#6EE7B7" else "#16A34A") else Color.parseColor(if (onDarkBg) "#CBD5E1" else "#64748B")),
                            symStart, symStart + boxSym.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                        if (done) {
                            ssb.setSpan(StrikethroughSpan(), symStart + boxSym.length, ls + outTxt.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                    }
                    bMatch != null -> {
                        val indentSpaces = bMatch.groupValues[1].length
                        val level = (indentSpaces / 2).coerceAtMost(3)
                        val bulletSym = when (level) {
                            0 -> "• "
                            1 -> "  ◦ "
                            else -> "    ▪ "
                        }
                        val outTxt = bulletSym + bMatch.groupValues[2]
                        ssb.replace(ls, le, outTxt)
                    }
                }
            }

            // 4. Clickable Colored Pill Links: [[green:[Google](https://google.com)]]
            val pillLinkHits = MD_PILL_LINK_RX.findAll(ssb.toString()).toList().reversed()
            for (plm in pillLinkHits) {
                val s = plm.range.first; val e = plm.range.last + 1
                val tone = plm.groupValues[1].trim()
                val rawLbl = plm.groupValues[2].trim()
                val rawUrl = plm.groupValues[3].trim()
                val fullUrl = if (rawUrl.startsWith("http", ignoreCase = true)) rawUrl else "https://$rawUrl"
                val (pBg, pRim, pFg) = resolveChatPillColors(tone, onDarkBg)
                val cleanLbl = rawLbl.replace(MD_STRIP_EMPH_RX, "").trim().ifBlank { rawLbl }
                val hasItalic = rawLbl.startsWith("*") && rawLbl.endsWith("*") && !rawLbl.startsWith("**")
                ssb.replace(s, e, cleanLbl)
                ssb.setSpan(object : android.text.style.ClickableSpan() {
                    override fun onClick(widget: View) {
                        try {
                            widget.context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fullUrl)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            })
                        } catch (_: Throwable) {}
                    }
                    override fun updateDrawState(ds: android.text.TextPaint) {
                        ds.color = pFg
                        ds.isUnderlineText = false
                    }
                }, s, s + cleanLbl.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                ssb.setSpan(ChatRoundedPillSpan(pBg, pRim, pFg, dNow, italicText = hasItalic, underlined = true), s, s + cleanLbl.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            // 5. Normal Markdown Links: [Label](https://...)
            val linkHits = MD_LINK_RX.findAll(ssb.toString()).toList().reversed()
            for (lm in linkHits) {
                val s = lm.range.first; val e = lm.range.last + 1
                val label = lm.groupValues[1].trim()
                val rawUrl = lm.groupValues[2].trim()
                val fullUrl = if (rawUrl.startsWith("http", ignoreCase = true)) rawUrl else "https://$rawUrl"
                ssb.replace(s, e, label)
                ssb.setSpan(object : android.text.style.ClickableSpan() {
                    override fun onClick(widget: View) {
                        try {
                            widget.context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fullUrl)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            })
                        } catch (_: Throwable) {}
                    }
                    override fun updateDrawState(ds: android.text.TextPaint) {
                        ds.color = mentionColor
                        ds.isUnderlineText = true
                        ds.isFakeBoldText = true
                    }
                }, s, s + label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            // 6. Boxed formulas ⟪ ... ⟫ (rounded golden pill!)
            val boxHits = MD_BOXED_UNI_RX.findAll(ssb.toString()).toList().reversed()
            for (bm in boxHits) {
                val s = bm.range.first; val e = bm.range.last + 1
                val inner = bm.groupValues[1].trim()
                ssb.replace(s, e, inner)
                val (bBg, bRim, bFg) = resolveChatPillColors("gold", onDarkBg)
                ssb.setSpan(ChatRoundedPillSpan(bBg, bRim, bFg, dNow), s, s + inner.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            // 7. All 10 Real Colored Pills [[tone:Label]] (supports nested **bold**, *italic*, `code` inside!)
            val pillHits = MD_PILL_TONE_RX.findAll(ssb.toString()).toList().reversed()
            for (pm in pillHits) {
                val s = pm.range.first; val e = pm.range.last + 1
                val tone = pm.groupValues[1].trim()
                var lbl = pm.groupValues[2].trim()
                var pillItalic = false
                var pillMono = false
                val codeTokMatch = MD_CODE_TOK_RX.find(lbl)
                if (codeTokMatch != null) {
                    val ci = codeTokMatch.groupValues[1].toIntOrNull()
                    if (ci != null && ci in inlineCodeStash.indices) {
                        lbl = lbl.replace(codeTokMatch.value, inlineCodeStash[ci])
                        pillMono = true
                    }
                }
                if ((lbl.startsWith("***") && lbl.endsWith("***") && lbl.length > 6) ||
                    (lbl.startsWith("*") && lbl.endsWith("*") && !lbl.startsWith("**") && lbl.length > 2) ||
                    (lbl.startsWith("_") && lbl.endsWith("_") && !lbl.startsWith("__") && lbl.length > 2)
                ) {
                    pillItalic = true
                }
                lbl = lbl.replace(MD_STRIP_EMPH_STRIKE_RX, "").trim().ifBlank { lbl }
                val (pBg, pRim, pFg) = resolveChatPillColors(tone, onDarkBg)
                ssb.replace(s, e, lbl)
                ssb.setSpan(ChatRoundedPillSpan(pBg, pRim, pFg, dNow, italicText = pillItalic, monoText = pillMono), s, s + lbl.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            // 8. Inline math $...$ (currency-safe: skips $50 / $10.50!)
            val mathHits = MD_INLINE_MATH_RX.findAll(ssb.toString()).toList().reversed()
            for (mm in mathHits) {
                val cand = mm.groupValues[1]
                val isCurr = cand.isEmpty() || cand.first().isWhitespace() || cand.last().isWhitespace() ||
                    (!cand.any { it in "=+-*/^_\\→⇌αβγθλμπσΩΔ√" } && MD_CURRENCY_NUM_RX.matches(cand))
                if (!isCurr) {
                    val s = mm.range.first; val e = mm.range.last + 1
                    val inner = cand.trim()
                    ssb.replace(s, e, inner)
                    ssb.setSpan(StyleSpan(Typeface.BOLD), s, s + inner.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    ssb.setSpan(TypefaceSpan("monospace"), s, s + inner.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }

        // 9. REAL STANDARD MARKDOWN INLINE FORMATTING (***Bold Italic*** -> **Bold** -> *Italic* -> ~~Strike~~)
        if (hasMd) {
            fun applyMd(rx: Regex, spanMaker: () -> Any) {
                val hits = rx.findAll(ssb.toString()).toList().reversed()
                for (m in hits) {
                    val s = m.range.first; val e = m.range.last + 1
                    val inner = m.groupValues[1]
                    ssb.replace(s, e, inner)
                    ssb.setSpan(spanMaker(), s, s + inner.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            applyMd(MD_BOLD_ITALIC_STAR_RX) { StyleSpan(Typeface.BOLD_ITALIC) }
            applyMd(MD_BOLD_ITALIC_UND_RX) { StyleSpan(Typeface.BOLD_ITALIC) }
            applyMd(MD_BOLD2_RX) { StyleSpan(Typeface.BOLD) }
            applyMd(MD_BOLD_UND_RX) { StyleSpan(Typeface.BOLD) }
            applyMd(MD_ITALIC_STAR_RX) { StyleSpan(Typeface.ITALIC) }
            applyMd(MD_ITALIC_RX) { StyleSpan(Typeface.ITALIC) }
            applyMd(MD_STRIKE_RX) { StrikethroughSpan() }
            if (ssb.toString().contains("||")) {
                val spHits = MD_SPOILER_RX.findAll(ssb.toString()).toList().reversed()
                for ((idxHit, sm) in spHits.withIndex()) {
                    val s = sm.range.first; val e = sm.range.last + 1
                    val inner = sm.groupValues[1]
                    ssb.replace(s, e, inner)
                    val spoilerSpan = ChatSpoilerSpan(onDarkBg = onDarkBg, density = dNow, seed = inner.hashCode() + idxHit * 31)
                    ssb.setSpan(spoilerSpan, s, s + inner.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    ssb.setSpan(object : android.text.style.ClickableSpan() {
                        override fun onClick(widget: View) {
                            spoilerSpan.revealed = !spoilerSpan.revealed
                            widget.invalidate()
                        }
                        override fun updateDrawState(ds: android.text.TextPaint) {
                            ds.isUnderlineText = false
                        }
                    }, s, s + inner.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }

        // 10. Restore stashed inline `code` spans as clean monospace chips
        if (inlineCodeStash.isNotEmpty()) {
            val codeBg = if (onDarkBg) Color.parseColor("#30000000") else Color.parseColor("#E2E8F0")
            for (ci in inlineCodeStash.indices.reversed()) {
                val tok = "\uE020C${ci}\uE021"
                val curStr = ssb.toString()
                val idx = curStr.indexOf(tok)
                if (idx >= 0) {
                    val valTxt = " ${inlineCodeStash[ci]} "
                    ssb.replace(idx, idx + tok.length, valTxt)
                    ssb.setSpan(BackgroundColorSpan(codeBg), idx, idx + valTxt.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    ssb.setSpan(TypefaceSpan("monospace"), idx, idx + valTxt.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }

        // 11. Restore backslash-escaped literal characters last!
        if (escapedCharStash.isNotEmpty()) {
            for (ei in escapedCharStash.indices.reversed()) {
                val tok = "\uE022E${ei}\uE023"
                val curStr = ssb.toString()
                val idx = curStr.indexOf(tok)
                if (idx >= 0) {
                    ssb.replace(idx, idx + tok.length, escapedCharStash[ei])
                }
            }
        }

        val cleanText = ssb.toString()
        if (hasMention) {
            for (m in NOVA_AI_MENTION_RX.findAll(cleanText)) {
                ssb.setSpan(ForegroundColorSpan(mentionColor), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                ssb.setSpan(StyleSpan(Typeface.BOLD), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        if (hasUrl) {
            for (m in CHAT_URL_RX.findAll(cleanText)) {
                val existingClick = ssb.getSpans(m.range.first, m.range.last + 1, android.text.style.ClickableSpan::class.java)
                if (existingClick.isEmpty()) {
                    val rawLink = m.value.trimEnd('.', ',', ')', ']', '!', '?')
                    val endIdx = (m.range.first + rawLink.length).coerceAtMost(ssb.length)
                    val fullUrl = if (rawLink.startsWith("http", ignoreCase = true)) rawLink else "https://$rawLink"
                    ssb.setSpan(object : android.text.style.URLSpan(fullUrl) {
                        override fun updateDrawState(ds: android.text.TextPaint) {
                            ds.color = mentionColor
                            ds.isUnderlineText = true
                        }
                    }, m.range.first, endIdx, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        if (hasSearch) {
            val lowClean = cleanText.lowercase(Locale.ENGLISH)
            val lowQ = searchHighlightQuery.lowercase(Locale.ENGLISH)
            var idx = lowClean.indexOf(lowQ)
            while (idx >= 0) {
                ssb.setSpan(BackgroundColorSpan(Color.parseColor("#CCFEF08A")), idx, idx + lowQ.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                ssb.setSpan(ForegroundColorSpan(Color.parseColor("#0F172A")), idx, idx + lowQ.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                idx = lowClean.indexOf(lowQ, idx + lowQ.length)
            }
        }
        if (hasEmoji) {
            val iosTf = getIosEmojiTypeface(ctx)
            if (iosTf != null) {
                for ((es, ee) in findEmojiRangesFast(cleanText)) {
                    if (es < ee && ee <= ssb.length) {
                        ssb.setSpan(IosEmojiTypefaceSpan(iosTf), es, ee, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
            }
        }
        ssb.append("\u200A")
        return ssb
    }

    // ================= TELEGRAM .TGS ANIMATED EMOJI + REACTION BURST ENGINE (HYBRID ZIP + FOLDER) =================

    @Volatile internal var tgsExtractionStarted = false
    @Volatile internal var tgsPackReady = false
    internal val tgsEmojiFilesMap = ConcurrentHashMap<String, java.io.File>()
    internal val tgsReactionEffectByHexMap = ConcurrentHashMap<String, java.io.File>()
    internal val tgsReactionBurstFiles = CopyOnWriteArrayList<java.io.File>()

    internal fun getTgsCacheDir(ctx: Context): java.io.File {
        val dir = java.io.File(ctx.applicationContext.cacheDir, "nova_tgs_pack_v1")
        if (!dir.exists()) try { dir.mkdirs() } catch (_: Throwable) {}
        return dir
    }

    internal fun emojiToNormalizedHexKey(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val cps = ArrayList<String>(4)
        var i = 0
        while (i < trimmed.length) {
            val cp = trimmed.codePointAt(i)
            i += Character.charCount(cp)
            if (cp == 0xFE0F || cp == 0x200B || cp == 0x200A || cp == 0x20) continue
            cps.add(cp.toString(16).lowercase(Locale.ENGLISH))
        }
        return cps.joinToString("_")
    }

    internal fun parseHexKeyFromTgsFilename(name: String): String {
        val base = name.substringAfterLast('/').substringBeforeLast('.')
        return if (base.contains("__")) {
            base.substringBefore("__").lowercase(Locale.ENGLISH)
        } else {
            base.replace(Regex("""_\d+$"""), "")
                .replace("U+", "", ignoreCase = true)
                .lowercase(Locale.ENGLISH)
        }
    }

    internal fun indexExtractedTgsDir(dir: java.io.File) {
        val animDir = java.io.File(dir, "animated")
        if (animDir.exists() && animDir.isDirectory) {
            animDir.listFiles()?.forEach { f ->
                if (f.isFile && f.name.endsWith(".tgs", true) && f.length() > 80L) {
                    val hk = parseHexKeyFromTgsFilename(f.name)
                    if (hk.isNotBlank()) tgsEmojiFilesMap[hk] = f
                }
            }
        }
        val reactDir = java.io.File(dir, "reactions")
        if (reactDir.exists() && reactDir.isDirectory) {
            val bursts = reactDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".tgs", true) && it.length() > 80L }
                ?.sortedBy { it.name }
                .orEmpty()
            if (bursts.isNotEmpty()) {
                tgsReactionBurstFiles.clear()
                tgsReactionBurstFiles.addAll(bursts)
                for (bf in bursts) {
                    val hk = parseHexKeyFromTgsFilename(bf.name)
                    if (hk.isNotBlank()) tgsReactionEffectByHexMap[hk] = bf
                }
            }
        }
        tgsPackReady = tgsEmojiFilesMap.isNotEmpty()
    }

    internal fun ensureTgsPackExtractedAsync(ctx: Context) {
        val app = ctx.applicationContext
        if (tgsPackReady) return
        if (tgsExtractionStarted) return
        tgsExtractionStarted = true
        ioExec.execute {
            try {
                val outDir = getTgsCacheDir(app)
                val marker = java.io.File(outDir, ".pack_sig")
                val expectedSig = try {
                    app.assets.openFd("tgs_emojis.zip").use { "zip_${it.length}" }
                } catch (_: Throwable) {
                    try {
                        app.assets.open("tgs_emojis.zip").use { "zip_avail_${it.available()}" }
                    } catch (_: Throwable) { "" }
                }

                if (expectedSig.isNotBlank()) {
                    val savedSig = try { if (marker.exists()) marker.readText(Charsets.UTF_8).trim() else "" } catch (_: Throwable) { "" }
                    if (savedSig != expectedSig || !java.io.File(outDir, "animated").exists()) {
                        java.io.File(outDir, "animated").mkdirs()
                        java.io.File(outDir, "reactions").mkdirs()
                        app.assets.open("tgs_emojis.zip").use { rawIn ->
                            ZipInputStream(java.io.BufferedInputStream(rawIn, 64 * 1024)).use { zis ->
                                val buf = ByteArray(32 * 1024)
                                while (true) {
                                    val entry = zis.nextEntry ?: break
                                    val ename = entry.name.replace('\\', '/').trimStart('/')
                                    if (!entry.isDirectory && ename.endsWith(".tgs", true) && !ename.contains("..")) {
                                        val target = java.io.File(outDir, ename)
                                        target.parentFile?.mkdirs()
                                        java.io.FileOutputStream(target).use { fos ->
                                            while (true) {
                                                val r = zis.read(buf)
                                                if (r <= 0) break
                                                fos.write(buf, 0, r)
                                            }
                                        }
                                    }
                                    zis.closeEntry()
                                }
                            }
                        }
                        try { marker.writeText(expectedSig, Charsets.UTF_8) } catch (_: Throwable) {}
                    }
                    indexExtractedTgsDir(outDir)
                }

                val looseList = try { app.assets.list("tgs_emojis").orEmpty() } catch (_: Throwable) { emptyArray() }
                if (looseList.isNotEmpty()) {
                    val animDir = java.io.File(outDir, "animated").apply { mkdirs() }
                    for (fn in looseList) {
                        if (!fn.endsWith(".tgs", true)) continue
                        val target = java.io.File(animDir, fn)
                        if (!target.exists() || target.length() < 80L) {
                            try {
                                app.assets.open("tgs_emojis/$fn").use { ins ->
                                    java.io.FileOutputStream(target).use { ins.copyTo(it) }
                                }
                            } catch (_: Throwable) {}
                        }
                        val hk = parseHexKeyFromTgsFilename(fn)
                        if (hk.isNotBlank() && target.exists()) tgsEmojiFilesMap[hk] = target
                    }
                    tgsPackReady = tgsEmojiFilesMap.isNotEmpty()
                }
            } catch (_: Throwable) {
            } finally {
                if (!tgsPackReady) tgsExtractionStarted = false
            }
        }
    }

    internal fun resolveTgsFileForEmoji(ctx: Context, rawEmoji: String): java.io.File? {
        if (!tgsPackReady) {
            ensureTgsPackExtractedAsync(ctx)
            val dir = getTgsCacheDir(ctx)
            if (java.io.File(dir, ".pack_sig").exists() && tgsEmojiFilesMap.isEmpty()) {
                indexExtractedTgsDir(dir)
            }
        }
        val hk = emojiToNormalizedHexKey(rawEmoji)
        if (hk.isBlank()) return null
        return tgsEmojiFilesMap[hk]
    }

    internal fun resolveTgsReactionEffectForEmoji(ctx: Context, rawEmoji: String): java.io.File? {
        if (!tgsPackReady) {
            ensureTgsPackExtractedAsync(ctx)
            val dir = getTgsCacheDir(ctx)
            if (java.io.File(dir, ".pack_sig").exists() && tgsReactionEffectByHexMap.isEmpty()) {
                indexExtractedTgsDir(dir)
            }
        }
        val hk = emojiToNormalizedHexKey(rawEmoji)
        if (hk.isBlank()) return null
        return tgsReactionEffectByHexMap[hk]
    }

    internal fun getRandomTgsReactionBurstFile(ctx: Context): java.io.File? {
        if (tgsReactionBurstFiles.isEmpty()) ensureTgsPackExtractedAsync(ctx)
        val snap = tgsReactionBurstFiles
        if (snap.isEmpty()) return null
        return snap[(System.currentTimeMillis() % snap.size).toInt().coerceIn(0, snap.lastIndex)]
    }

    internal fun loadTgsIntoLottieView(
        lottieView: LottieAnimationView,
        tgsFile: java.io.File,
        loop: Boolean = false,
        autoPlay: Boolean = true,
        onDurationMs: ((Long) -> Unit)? = null,
        onFinished: (() -> Unit)? = null
    ) {
        try {
            val cacheKey = "tgs_${tgsFile.name}"
            lottieView.repeatCount = if (loop) LottieDrawable.INFINITE else 0
            if (onFinished != null) {
                lottieView.removeAllAnimatorListeners()
                lottieView.addAnimatorListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        onFinished()
                    }
                })
            }
            LottieCompositionFactory.fromJsonInputStream(
                GZIPInputStream(java.io.BufferedInputStream(java.io.FileInputStream(tgsFile))),
                cacheKey
            ).addListener { comp ->
                if (comp != null) {
                    lottieView.setComposition(comp)
                    onDurationMs?.invoke(comp.duration.toLong().coerceAtLeast(900L))
                    if (autoPlay) {
                        lottieView.progress = 0f
                        lottieView.playAnimation()
                    }
                } else {
                    onFinished?.invoke()
                }
            }
        } catch (_: Throwable) {
            onFinished?.invoke()
        }
    }

    // ================= FULL STICKER PACK ENGINE + ZERO RE-DOWNLOAD HASH CACHE + EMOJI MATCHER =================

    internal data class StickerPackItem(
        val id: String,
        val filePath: String,
        val hash: String,
        val emoji: String = "",
        val cloudUrl: String = "",
        val addedAtMs: Long = 0L
    )

    internal data class StickerPack(
        val id: String,
        val name: String,
        val authorName: String = "",
        val createdAtMs: Long = 0L,
        val items: MutableList<StickerPackItem> = mutableListOf(),
        val useCount: Int = 0,
        val sortWeight: Int = 0,
        val lastUsedMs: Long = 0L
    )

    internal val stickerPacksLock = Any()
    internal var cachedStickerPacks: MutableList<StickerPack>? = null
    internal var cachedStickerPacksUid: String = ""
    @Volatile internal var stickerCloudSyncedUid: String = ""
    private val stickerBgUploadingHashes = ConcurrentHashMap.newKeySet<String>()
    internal val stickerPackChangeListeners = CopyOnWriteArrayList<() -> Unit>()

    internal fun isAnimatedWebpFile(file: java.io.File): Boolean {
        if (!file.exists() || file.length() < 32L) return false
        return try {
            val head = ByteArray(512)
            val n = java.io.FileInputStream(file).use { it.read(head) }
            if (n < 20) return false
            if (head[0] != 'R'.code.toByte() || head[1] != 'I'.code.toByte() || head[8] != 'W'.code.toByte() || head[9] != 'E'.code.toByte()) return false
            for (i in 12 until (n - 3)) {
                if (head[i] == 'A'.code.toByte() && head[i + 1] == 'N'.code.toByte() && head[i + 2] == 'I'.code.toByte() && head[i + 3] == 'M'.code.toByte()) {
                    return true
                }
            }
            false
        } catch (_: Throwable) { false }
    }

    internal val stickerThumbCache = LruCache<String, BitmapDrawable>(640)
    internal val stickerBubbleCache = LruCache<String, BitmapDrawable>(180)
    internal val stickerIsAnimCache = ConcurrentHashMap<String, Boolean>()

    private fun decodeScaledStickerBitmap(file: java.io.File, targetPx: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val bw = bounds.outWidth; val bh = bounds.outHeight
            var sample = 1
            if (targetPx > 0 && bw > 0 && bh > 0) {
                val maxSide = maxOf(bw, bh)
                while (maxSide / sample > targetPx * 2) sample *= 2
            }
            val raw = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return null
            if (targetPx > 0 && maxOf(raw.width, raw.height) > targetPx) {
                val sc = targetPx.toFloat() / maxOf(raw.width, raw.height).toFloat()
                val nw = (raw.width * sc).toInt().coerceAtLeast(24)
                val nh = (raw.height * sc).toInt().coerceAtLeast(24)
                val scaled = Bitmap.createScaledBitmap(raw, nw, nh, true)
                if (scaled !== raw) try { raw.recycle() } catch (_: Throwable) {}
                scaled
            } else raw
        } catch (_: Throwable) { null }
    }

    internal fun cacheSingleStickerThumbSync(ctx: Context, file: java.io.File, thumbPx: Int = 220) {
        if (!file.exists() || file.length() <= 32L) return
        val ck = "${file.absolutePath}_$thumbPx"
        if (stickerThumbCache.get(ck) == null) {
            decodeScaledStickerBitmap(file, thumbPx)?.let { bmp ->
                stickerThumbCache.put(ck, BitmapDrawable(ctx.applicationContext.resources, bmp))
            }
        }
        if (!stickerIsAnimCache.containsKey(file.absolutePath)) {
            val isAnim = file.name.endsWith(".gif", true) || (file.name.endsWith(".webp", true) && isAnimatedWebpFile(file))
            stickerIsAnimCache[file.absolutePath] = isAnim
        }
    }

    internal fun prewarmStickerThumbsAsync(ctx: Context, thumbPx: Int = 220) {
        val app = ctx.applicationContext
        stickerDecodeExec.execute {
            try {
                val files = LinkedHashSet<java.io.File>()
                for (it in getFavoriteStickerItems(app)) {
                    val f = java.io.File(it.filePath)
                    if (f.exists() && f.length() > 100L) files.add(f)
                }
                for (it in getRecentStickerItems(app, 32)) {
                    val f = java.io.File(it.filePath)
                    if (f.exists() && f.length() > 100L) files.add(f)
                }
                for (p in getAllStickerPacks(app)) {
                    for (it in p.items) {
                        val f = java.io.File(it.filePath)
                        if (f.exists() && f.length() > 100L) files.add(f)
                        if (files.size >= 400) break
                    }
                    if (files.size >= 400) break
                }
                for (f in files) {
                    cacheSingleStickerThumbSync(app, f, thumbPx)
                }
            } catch (_: Throwable) {}
        }
    }

    internal fun loadStickerIntoImageView(
        ctx: Context,
        src: Any,
        iv: ImageView,
        thumbPx: Int = 0,
        onLoaded: (() -> Unit)? = null
    ) {
        val effPx = if (thumbPx > 0) thumbPx else 384
        val tagKey = "stk_${src.hashCode()}_$thumbPx"
        iv.tag = tagKey
        if (src is java.io.File && src.exists() && src.length() > 32L) {
            val cacheKey = "${src.absolutePath}_$effPx"
            val cachedThumb = if (thumbPx == 0) {
                stickerBubbleCache.get(cacheKey)
                    ?: stickerThumbCache.get("${src.absolutePath}_220")
                    ?: stickerThumbCache.get("${src.absolutePath}_144")
            } else {
                stickerThumbCache.get(cacheKey)
                    ?: stickerThumbCache.get("${src.absolutePath}_220")
                    ?: stickerThumbCache.get("${src.absolutePath}_144")
            }
            val exactHit = if (thumbPx == 0) stickerBubbleCache.get(cacheKey) != null else stickerThumbCache.get(cacheKey) != null
            if (cachedThumb != null) {
                iv.setImageDrawable(cachedThumb)
                onLoaded?.invoke()
            }
            val knownAnim = stickerIsAnimCache[src.absolutePath]
            if (exactHit && knownAnim == false) {
                return
            }
            val isGifFile = src.name.endsWith(".gif", true)
            if (isGifFile && Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                try {
                    val req = Glide.with(ctx).asGif().load(src).diskCacheStrategy(DiskCacheStrategy.ALL)
                    if (thumbPx > 0) req.override(thumbPx, thumbPx).fitCenter().into(iv)
                    else req.fitCenter().into(iv)
                    onLoaded?.invoke()
                    return
                } catch (_: Throwable) {}
            }
            val needAnimDecode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                (src.name.endsWith(".webp", true) || isGifFile) &&
                (knownAnim != false)
            if (needAnimDecode) {
                stickerDecodeExec.execute {
                    val isAnim = knownAnim ?: (isGifFile || isAnimatedWebpFile(src)).also {
                        stickerIsAnimCache[src.absolutePath] = it
                    }
                    if (isAnim) {
                        try {
                            val decSrc = android.graphics.ImageDecoder.createSource(src)
                            val dr = android.graphics.ImageDecoder.decodeDrawable(decSrc) { decoder, info, _ ->
                                if (thumbPx > 0) {
                                    val w = info.size.width.coerceAtLeast(1)
                                    val h = info.size.height.coerceAtLeast(1)
                                    val maxSide = maxOf(w, h)
                                    if (maxSide > thumbPx) {
                                        val sc = thumbPx.toFloat() / maxSide.toFloat()
                                        decoder.setTargetSize((w * sc).toInt().coerceAtLeast(32), (h * sc).toInt().coerceAtLeast(32))
                                    }
                                }
                            }
                            if (!exactHit) {
                                decodeScaledStickerBitmap(src, effPx)?.let { bmp ->
                                    val bd = BitmapDrawable(ctx.applicationContext.resources, bmp)
                                    if (thumbPx == 0) stickerBubbleCache.put(cacheKey, bd)
                                    else stickerThumbCache.put(cacheKey, bd)
                                }
                            }
                            mainHandler.post {
                                if (iv.tag == tagKey) {
                                    iv.setImageDrawable(dr)
                                    onLoaded?.invoke()
                                    if (dr is android.graphics.drawable.AnimatedImageDrawable) {
                                        dr.repeatCount = android.graphics.drawable.AnimatedImageDrawable.REPEAT_INFINITE
                                        dr.start()
                                        iv.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                                            override fun onViewAttachedToWindow(v: View) {
                                                if (iv.drawable === dr) {
                                                    try { dr.start() } catch (_: Throwable) {}
                                                } else {
                                                    v.removeOnAttachStateChangeListener(this)
                                                }
                                            }
                                            override fun onViewDetachedFromWindow(v: View) {
                                                if (iv.drawable === dr) {
                                                    try { dr.stop() } catch (_: Throwable) {}
                                                } else {
                                                    v.removeOnAttachStateChangeListener(this)
                                                }
                                            }
                                        })
                                    }
                                }
                            }
                            return@execute
                        } catch (_: Throwable) {}
                    }
                    if (!exactHit) {
                        val bmp = decodeScaledStickerBitmap(src, effPx)
                        if (bmp != null) {
                            val bd = BitmapDrawable(ctx.applicationContext.resources, bmp)
                            if (thumbPx == 0) stickerBubbleCache.put(cacheKey, bd)
                            else stickerThumbCache.put(cacheKey, bd)
                            mainHandler.post {
                                if (iv.tag == tagKey) {
                                    iv.setImageDrawable(bd)
                                    onLoaded?.invoke()
                                }
                            }
                            return@execute
                        }
                    }
                }
                return
            }
            if (!exactHit) {
                stickerDecodeExec.execute {
                    val bmp = decodeScaledStickerBitmap(src, effPx)
                    if (bmp != null) {
                        val bd = BitmapDrawable(ctx.applicationContext.resources, bmp)
                        if (thumbPx == 0) stickerBubbleCache.put(cacheKey, bd)
                        else stickerThumbCache.put(cacheKey, bd)
                        mainHandler.post {
                            if (iv.tag == tagKey) {
                                iv.setImageDrawable(bd)
                                onLoaded?.invoke()
                            }
                        }
                    }
                }
                return
            }
            return
        }
        try {
            var req = Glide.with(ctx).load(src).diskCacheStrategy(DiskCacheStrategy.ALL)
            if (onLoaded != null) {
                req = req.listener(object : com.bumptech.glide.request.RequestListener<Drawable> {
                    override fun onLoadFailed(
                        e: com.bumptech.glide.load.engine.GlideException?,
                        model: Any?,
                        target: com.bumptech.glide.request.target.Target<Drawable>,
                        isFirstResource: Boolean
                    ): Boolean = false

                    override fun onResourceReady(
                        resource: Drawable,
                        model: Any,
                        target: com.bumptech.glide.request.target.Target<Drawable>?,
                        dataSource: com.bumptech.glide.load.DataSource,
                        isFirstResource: Boolean
                    ): Boolean {
                        mainHandler.post { if (iv.tag == tagKey) onLoaded.invoke() }
                        return false
                    }
                })
            }
            if (thumbPx > 0) req.override(thumbPx, thumbPx).fitCenter().into(iv)
            else req.fitCenter().into(iv)
        } catch (_: Throwable) {}
    }
    private val STICKER_EMOJI_QUICK_PICKS = listOf("😂", "❤️", "🔥", "😍", "🥺", "👍", "😭", "😎", "✨", "🎉", "🙏", "💀", "😡", "🤔", "🥳", "🤗")

    internal fun addStickerPackChangeListener(cb: () -> Unit) {
        if (!stickerPackChangeListeners.contains(cb)) stickerPackChangeListeners.add(cb)
    }

    internal fun removeStickerPackChangeListener(cb: () -> Unit) {
        stickerPackChangeListeners.remove(cb)
    }

    private fun notifyStickerPacksChanged() {
        mainHandler.post {
            for (cb in stickerPackChangeListeners) {
                try { cb() } catch (_: Throwable) {}
            }
        }
    }

    internal fun getSavedStickersDir(ctx: Context): java.io.File {
        val dir = java.io.File(ctx.applicationContext.filesDir, "nova_stickers_v1")
        if (!dir.exists()) try { dir.mkdirs() } catch (_: Throwable) {}
        return dir
    }

    internal fun getStickerCacheDir(ctx: Context): java.io.File {
        val dir = java.io.File(ctx.applicationContext.filesDir, "nova_sticker_cache_v1")
        if (!dir.exists()) try { dir.mkdirs() } catch (_: Throwable) {}
        return dir
    }

    internal fun computeFileHash16(file: java.io.File): String {
        if (!file.exists() || file.length() <= 0L) return ""
        return try {
            val md = java.security.MessageDigest.getInstance("SHA-256")
            java.io.FileInputStream(file).use { fis ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val r = fis.read(buf)
                    if (r <= 0) break
                    md.update(buf, 0, r)
                }
            }
            md.digest().take(8).joinToString("") { "%02x".format(it) }
        } catch (_: Throwable) { "" }
    }

    internal fun computeStringHash16(raw: String): String {
        if (raw.isBlank()) return ""
        return try {
            val md = java.security.MessageDigest.getInstance("SHA-256")
            md.update(raw.toByteArray(Charsets.UTF_8))
            md.digest().take(8).joinToString("") { "%02x".format(it) }
        } catch (_: Throwable) { "" }
    }

    internal fun extractStickerHashFromFileName(fileName: String): String {
        val m = Regex("""stkh_([0-9a-fA-F]{12,32})""").find(fileName)
        return m?.groupValues?.getOrNull(1)?.lowercase(Locale.ENGLISH).orEmpty()
    }

    internal fun findCachedStickerByHash(ctx: Context, hash: String): java.io.File? {
        val clean = hash.trim().lowercase(Locale.ENGLISH)
        if (clean.length < 8) return null
        val cacheDir = getStickerCacheDir(ctx)
        for (ext in arrayOf("webp", "gif", "png")) {
            val f = java.io.File(cacheDir, "stkh_${clean}.$ext")
            if (f.exists() && f.length() > 100L) return f
        }
        val legacyDir = getSavedStickersDir(ctx)
        for (ext in arrayOf("webp", "gif", "png")) {
            val f = java.io.File(legacyDir, "stkh_${clean}.$ext")
            if (f.exists() && f.length() > 100L) return f
        }
        return null
    }

    internal fun findCachedStickerForIncoming(ctx: Context, mediaFileName: String, mediaUrl: String): java.io.File? {
        val h1 = extractStickerHashFromFileName(mediaFileName)
        if (h1.isNotBlank()) {
            findCachedStickerByHash(ctx, h1)?.let { return it }
        }
        if (mediaUrl.startsWith("http")) {
            val h2 = computeStringHash16(mediaUrl)
            if (h2.isNotBlank()) {
                findCachedStickerByHash(ctx, h2)?.let { return it }
            }
        }
        return null
    }

    internal fun cacheStickerFileByHash(ctx: Context, srcFile: java.io.File, forcedHash: String = ""): Pair<java.io.File, String> {
        val app = ctx.applicationContext
        val ext = srcFile.extension.lowercase(Locale.ENGLISH).takeIf { it in setOf("webp", "gif", "png") } ?: "webp"
        val hash = forcedHash.trim().lowercase(Locale.ENGLISH).ifBlank { computeFileHash16(srcFile) }
            .ifBlank { computeStringHash16("${srcFile.name}_${srcFile.length()}") }
        val dst = java.io.File(getStickerCacheDir(app), "stkh_${hash}.$ext")
        if (srcFile.absolutePath != dst.absolutePath && (!dst.exists() || dst.length() <= 100L)) {
            try { srcFile.copyTo(dst, overwrite = true) } catch (_: Throwable) {}
        }
        return (if (dst.exists() && dst.length() > 100L) dst else srcFile) to hash
    }

    private fun getStickerPacksMetaFile(ctx: Context): java.io.File {
        val myUid = safeKey(resolveMyUid(ctx).ifBlank { "guest" })
        val scoped = java.io.File(getSavedStickersDir(ctx), "sticker_packs_v2_${myUid}.json")
        if (!scoped.exists()) {
            val legacy = java.io.File(getSavedStickersDir(ctx), "sticker_packs_v1.json")
            if (legacy.exists() && legacy.length() > 2L) {
                try { legacy.copyTo(scoped, overwrite = false) } catch (_: Throwable) {}
            }
        }
        return scoped
    }

    internal fun pushStickerPacksToCloudAsync(ctx: Context) {
        val app = ctx.applicationContext
        val myUid = resolveMyUid(app)
        if (myUid.isBlank()) return
        val packsSnap = getAllStickerPacks(app)
        val favsSnap = getFavoriteStickerHashes(app).toList()
        ioExec.execute {
            try {
                val root = getRootRef() ?: return@execute
                val packsMap = LinkedHashMap<String, Any>()
                var missingCloudUrlAny = false
                for (p in packsSnap) {
                    val itemsList = ArrayList<Map<String, Any>>()
                    for (it in p.items) {
                        val cUrl = it.cloudUrl.takeIf { u -> u.startsWith("http") } ?: getCachedStickerCloudUrl(app, it.hash)
                        val f = java.io.File(it.filePath)
                        val ext = f.extension.lowercase(Locale.ENGLISH).takeIf { e -> e in setOf("webp", "gif", "png") } ?: "webp"
                        if (cUrl.startsWith("http")) {
                            itemsList.add(
                                hashMapOf(
                                    "id" to it.id,
                                    "hash" to it.hash,
                                    "emoji" to it.emoji,
                                    "ext" to ext,
                                    "cloudUrl" to cUrl,
                                    "addedAtMs" to it.addedAtMs
                                )
                            )
                        } else if (f.exists() && f.length() > 100L) {
                            missingCloudUrlAny = true
                            ensureStickerUploadedToCloudInBackground(app, f, it.hash)
                        }
                    }
                    packsMap[safeKey(p.id)] = hashMapOf(
                        "id" to p.id,
                        "name" to p.name,
                        "authorName" to p.authorName,
                        "createdAtMs" to p.createdAtMs,
                        "items" to itemsList
                    )
                }
                val payload = hashMapOf<String, Any>(
                    "updatedAtMs" to System.currentTimeMillis(),
                    "favHashes" to favsSnap,
                    "packs" to packsMap
                )
                root.child("users").child(safeKey(myUid)).child("stickerPacks").setValue(payload)
                if (missingCloudUrlAny) {
                    // Background uploads will trigger pushStickerPacksToCloudAsync once their cloudUrls are ready!
                }
            } catch (_: Throwable) {}
        }
    }

    private fun ensureStickerUploadedToCloudInBackground(app: Context, file: java.io.File, hash: String) {
        val cleanH = hash.trim().lowercase(Locale.ENGLISH)
        if (cleanH.length < 8 || !file.exists() || file.length() <= 100L) return
        if (getCachedStickerCloudUrl(app, cleanH).startsWith("http")) return
        if (!stickerBgUploadingHashes.add(cleanH)) return
        stickerBgSyncExec.execute {
            try {
                val ext = file.extension.lowercase(Locale.ENGLISH)
                val mime = if (ext == "gif") "image/gif" else if (ext == "png") "image/png" else "image/webp"
                val uploaded = uploadFileToCloudinaryStreaming(file, "image", mime) {}
                if (uploaded != null && uploaded.first.startsWith("http")) {
                    saveCachedStickerCloudUrl(app, cleanH, uploaded.first)
                    pushStickerPacksToCloudAsync(app)
                }
            } catch (_: Throwable) {
            } finally {
                stickerBgUploadingHashes.remove(cleanH)
            }
        }
    }

    internal fun syncStickerPacksFromCloudAsync(ctx: Context, force: Boolean = false) {
        val app = ctx.applicationContext
        val myUid = resolveMyUid(app)
        if (myUid.isBlank()) return
        if (!force && stickerCloudSyncedUid == myUid) return
        stickerCloudSyncedUid = myUid
        val node = getRootRef()?.child("users")?.child(safeKey(myUid))?.child("stickerPacks") ?: return
        node.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    // First time on this account: back up any existing local stickers straight to cloud!
                    val localPacks = getAllStickerPacks(app)
                    if (localPacks.any { it.items.isNotEmpty() }) {
                        pushStickerPacksToCloudAsync(app)
                    }
                    return
                }
                mediaIoExec.execute {
                    try {
                        // 1. Merge cloud favorites
                        val cloudFavs = snapshot.child("favHashes").children.mapNotNull { it.getValue(String::class.java)?.trim()?.lowercase(Locale.ENGLISH) }.filter { it.isNotBlank() }
                        if (cloudFavs.isNotEmpty()) {
                            val mergedFavs = getFavoriteStickerHashes(app)
                            if (mergedFavs.addAll(cloudFavs)) {
                                getRecentStickersPref(app).edit().putString("fav_hashes", mergedFavs.joinToString(",")).apply()
                            }
                        }

                        // 2. Merge cloud packs & auto-download any missing stickers by hash
                        var restoredAny = false
                        val packsSnap = snapshot.child("packs")
                        for (pSnap in packsSnap.children) {
                            val pid = pSnap.child("id").getValue(String::class.java)?.trim().orEmpty().ifBlank { pSnap.key.orEmpty() }
                            val pName = pSnap.child("name").getValue(String::class.java)?.trim().orEmpty().ifBlank { "My Stickers" }
                            val pAuthor = pSnap.child("authorName").getValue(String::class.java)?.trim().orEmpty()
                            if (pid.isBlank()) continue

                            val localPack = createStickerPack(app, pName, pAuthor, explicitId = pid)
                            val localByHash = localPack.items.associateBy { it.hash }

                            for (itSnap in pSnap.child("items").children) {
                                val h = itSnap.child("hash").getValue(String::class.java)?.trim()?.lowercase(Locale.ENGLISH).orEmpty()
                                val url = itSnap.child("cloudUrl").getValue(String::class.java)?.trim().orEmpty()
                                val emoji = itSnap.child("emoji").getValue(String::class.java)?.trim().orEmpty()
                                val ext = itSnap.child("ext").getValue(String::class.java)?.trim()?.lowercase(Locale.ENGLISH)
                                    ?.takeIf { e -> e in setOf("webp", "gif", "png") } ?: "webp"
                                if (h.length < 8 || !url.startsWith("http")) continue
                                saveCachedStickerCloudUrl(app, h, url)
                                if (localByHash.containsKey(h)) continue

                                var readyFile = findCachedStickerByHash(app, h)
                                if (readyFile == null) {
                                    val dst = java.io.File(getStickerCacheDir(app), "stkh_${h}.$ext")
                                    val tmp = java.io.File(getStickerCacheDir(app), "tmp_cld_${h}.$ext")
                                    var conn: HttpURLConnection? = null
                                    try {
                                        conn = (URL(url).openConnection() as HttpURLConnection).apply {
                                            connectTimeout = 10_000; readTimeout = 25_000; instanceFollowRedirects = true
                                        }
                                        if (conn.responseCode in 200..299) {
                                            conn.inputStream.use { ins -> java.io.FileOutputStream(tmp).use { fos -> ins.copyTo(fos) } }
                                            if (tmp.exists() && tmp.length() > 100L) {
                                                if (dst.exists()) dst.delete()
                                                tmp.renameTo(dst)
                                                readyFile = dst
                                            }
                                        }
                                    } catch (_: Throwable) {
                                        try { tmp.delete() } catch (_: Throwable) {}
                                    } finally {
                                        try { conn?.disconnect() } catch (_: Throwable) {}
                                    }
                                }
                                if (readyFile != null && readyFile.exists() && readyFile.length() > 100L) {
                                    addStickerFileToPack(app, localPack.id, readyFile, emojiTag = emoji, cloudUrl = url, syncCloud = false, notifyChange = false)
                                    restoredAny = true
                                }
                            }
                        }
                        if (restoredAny) notifyStickerPacksChanged()
                    } catch (_: Throwable) {}
                }
            }
            override fun onCancelled(error: DatabaseError) {
                stickerCloudSyncedUid = ""
            }
        })
    }

    private fun getRecentStickersPref(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("nova_sticker_meta_v1", Context.MODE_PRIVATE)

    internal fun getCachedStickerCloudUrl(ctx: Context, hash: String): String {
        val clean = hash.trim().lowercase(Locale.ENGLISH)
        if (clean.length < 8) return ""
        val cached = try { getRecentStickersPref(ctx).getString("stk_url_$clean", "").orEmpty().trim() } catch (_: Throwable) { "" }
        if (cached.startsWith("http")) return cached
        val fromPack = synchronized(stickerPacksLock) {
            loadStickerPacksLocked(ctx)
                .asSequence()
                .flatMap { it.items.asSequence() }
                .firstOrNull { it.hash == clean && it.cloudUrl.startsWith("http") }
                ?.cloudUrl.orEmpty()
        }
        if (fromPack.startsWith("http")) {
            saveCachedStickerCloudUrl(ctx, clean, fromPack)
        }
        return fromPack
    }

    internal fun saveCachedStickerCloudUrl(ctx: Context, hash: String, cloudUrl: String) {
        val clean = hash.trim().lowercase(Locale.ENGLISH)
        val url = cloudUrl.trim()
        if (clean.length < 8 || !url.startsWith("http")) return
        try {
            getRecentStickersPref(ctx).edit().putString("stk_url_$clean", url).apply()
        } catch (_: Throwable) {}
        synchronized(stickerPacksLock) {
            val packs = loadStickerPacksLocked(ctx)
            var dirty = false
            for (p in packs) {
                for (i in p.items.indices) {
                    if (p.items[i].hash == clean && p.items[i].cloudUrl != url) {
                        p.items[i] = p.items[i].copy(cloudUrl = url)
                        dirty = true
                    }
                }
            }
            if (dirty) saveStickerPacksLocked(ctx, packs)
        }
    }

    internal fun getLastTargetStickerPackId(ctx: Context): String =
        try { getRecentStickersPref(ctx).getString("last_target_pack_id_v1", "").orEmpty().trim() } catch (_: Throwable) { "" }

    internal fun setLastTargetStickerPackId(ctx: Context, packId: String) {
        val clean = packId.trim()
        if (clean.isBlank()) return
        try { getRecentStickersPref(ctx).edit().putString("last_target_pack_id_v1", clean).apply() } catch (_: Throwable) {}
    }

    internal fun recordRecentStickerUsed(ctx: Context, hash: String) {
        val clean = hash.trim().lowercase(Locale.ENGLISH)
        if (clean.isBlank()) return
        val app = ctx.applicationContext
        ioExec.execute {
            try {
                val sp = getRecentStickersPref(app)
                val cur = sp.getString("recent_hashes", "").orEmpty()
                    .split(",").map { it.trim() }.filter { it.isNotBlank() && it != clean }.toMutableList()
                cur.add(0, clean)
                sp.edit().putString("recent_hashes", cur.take(36).joinToString(",")).apply()

                // Auto-boost usage & bubble most-used packs forward automatically!
                var orderChanged = false
                val now = System.currentTimeMillis()
                synchronized(stickerPacksLock) {
                    val packs = loadStickerPacksLocked(app)
                    val prevIds = packs.map { it.id }
                    var touched = false
                    for (i in packs.indices) {
                        val p = packs[i]
                        if (p.items.any { it.hash.equals(clean, ignoreCase = true) }) {
                            packs[i] = p.copy(
                                useCount = p.useCount + 1,
                                sortWeight = p.sortWeight + 1,
                                lastUsedMs = now
                            )
                            touched = true
                        }
                    }
                    if (touched) {
                        packs.sortWith(
                            compareByDescending<StickerPack> { it.sortWeight }
                                .thenByDescending { it.useCount }
                                .thenByDescending { it.lastUsedMs }
                        )
                        orderChanged = packs.map { it.id } != prevIds
                        saveStickerPacksLocked(app, packs)
                    }
                }
                if (orderChanged) notifyStickerPacksChanged()
            } catch (_: Throwable) {}
        }
    }

    internal fun reorderStickerPackToIndex(ctx: Context, packId: String, targetNonEmptyIdx: Int): Boolean {
        val app = ctx.applicationContext
        val moved = synchronized(stickerPacksLock) {
            val packs = loadStickerPacksLocked(app)
            val fromAllIdx = packs.indexOfFirst { it.id == packId }
            if (fromAllIdx < 0) return@synchronized false
            val nonEmpty = packs.filter { it.items.isNotEmpty() }.toMutableList()
            val emptyOnes = packs.filter { it.items.isEmpty() }
            val curNeIdx = nonEmpty.indexOfFirst { it.id == packId }
            if (curNeIdx < 0) {
                val item = packs.removeAt(fromAllIdx)
                val clamped = targetNonEmptyIdx.coerceIn(0, packs.size)
                packs.add(clamped, item)
            } else {
                val clamped = targetNonEmptyIdx.coerceIn(0, nonEmpty.lastIndex)
                if (clamped == curNeIdx) return@synchronized false
                val item = nonEmpty.removeAt(curNeIdx)
                nonEmpty.add(clamped, item)
                packs.clear()
                packs.addAll(nonEmpty)
                packs.addAll(emptyOnes)
            }
            // Assign descending sortWeight with a 4-point cushion so dragged order sticks immediately
            // while still allowing a heavily-used pack to naturally bubble ahead later!
            val total = packs.size
            val baseMax = (packs.maxOfOrNull { maxOf(it.useCount, it.sortWeight) } ?: 0).coerceAtMost(5000)
            for (i in packs.indices) {
                val w = baseMax + (total - i) * 4
                packs[i] = packs[i].copy(sortWeight = w)
            }
            saveStickerPacksLocked(app, packs)
            true
        }
        if (moved) {
            notifyStickerPacksChanged()
            pushStickerPacksToCloudAsync(app)
        }
        return moved
    }

    internal fun moveStickerPackStep(ctx: Context, packId: String, delta: Int): Boolean {
        val app = ctx.applicationContext
        val moved = synchronized(stickerPacksLock) {
            val packs = loadStickerPacksLocked(app)
            val idx = packs.indexOfFirst { it.id == packId }
            if (idx < 0) return@synchronized false
            val dst = (idx + delta).coerceIn(0, packs.lastIndex)
            if (dst == idx) return@synchronized false
            val item = packs.removeAt(idx)
            packs.add(dst, item)
            val total = packs.size
            val baseMax = (packs.maxOfOrNull { maxOf(it.useCount, it.sortWeight) } ?: 0).coerceAtMost(5000)
            for (i in packs.indices) {
                packs[i] = packs[i].copy(sortWeight = baseMax + (total - i) * 4)
            }
            saveStickerPacksLocked(app, packs)
            true
        }
        if (moved) {
            notifyStickerPacksChanged()
            pushStickerPacksToCloudAsync(app)
        }
        return moved
    }

    internal fun sortStickerPacksByMostUsed(ctx: Context) {
        val app = ctx.applicationContext
        synchronized(stickerPacksLock) {
            val packs = loadStickerPacksLocked(app)
            for (i in packs.indices) {
                packs[i] = packs[i].copy(sortWeight = packs[i].useCount)
            }
            packs.sortWith(
                compareByDescending<StickerPack> { it.useCount }
                    .thenByDescending { it.lastUsedMs }
                    .thenByDescending { it.items.size }
            )
            saveStickerPacksLocked(app, packs)
        }
        notifyStickerPacksChanged()
        pushStickerPacksToCloudAsync(app)
    }

    internal fun getRecentStickerHashes(ctx: Context): List<String> {
        return try {
            getRecentStickersPref(ctx).getString("recent_hashes", "").orEmpty()
                .split(",").map { it.trim() }.filter { it.isNotBlank() }
        } catch (_: Throwable) { emptyList() }
    }

    internal fun getFavoriteStickerHashes(ctx: Context): LinkedHashSet<String> {
        val out = LinkedHashSet<String>()
        try {
            getRecentStickersPref(ctx).getString("fav_hashes", "").orEmpty()
                .split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { out.add(it) }
        } catch (_: Throwable) {}
        return out
    }

    internal fun isFavoriteSticker(ctx: Context, hash: String): Boolean =
        hash.isNotBlank() && getFavoriteStickerHashes(ctx).contains(hash.trim().lowercase(Locale.ENGLISH))

    internal fun toggleFavoriteSticker(ctx: Context, hash: String): Boolean {
        val clean = hash.trim().lowercase(Locale.ENGLISH)
        if (clean.isBlank()) return false
        val favs = getFavoriteStickerHashes(ctx)
        val nowFav = if (favs.contains(clean)) { favs.remove(clean); false } else { favs.add(clean); true }
        getRecentStickersPref(ctx).edit().putString("fav_hashes", favs.joinToString(",")).apply()
        notifyStickerPacksChanged()
        pushStickerPacksToCloudAsync(ctx)
        return nowFav
    }

    private fun saveStickerPacksLocked(ctx: Context, packs: List<StickerPack>) {
        try {
            val arr = JSONArray()
            for (p in packs) {
                val pObj = JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("authorName", p.authorName)
                    put("createdAtMs", p.createdAtMs)
                    if (p.useCount > 0) put("useCount", p.useCount)
                    if (p.sortWeight > 0) put("sortWeight", p.sortWeight)
                    if (p.lastUsedMs > 0L) put("lastUsedMs", p.lastUsedMs)
                }
                val iArr = JSONArray()
                for (it in p.items) {
                    iArr.put(JSONObject().apply {
                        put("id", it.id)
                        put("filePath", it.filePath)
                        put("hash", it.hash)
                        put("emoji", it.emoji)
                        put("cloudUrl", it.cloudUrl)
                        put("addedAtMs", it.addedAtMs)
                    })
                }
                pObj.put("items", iArr)
                arr.put(pObj)
            }
            val metaFile = getStickerPacksMetaFile(ctx)
            val tmp = java.io.File(metaFile.parentFile, "sticker_packs_v1.tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            if (metaFile.exists()) metaFile.delete()
            tmp.renameTo(metaFile)
        } catch (_: Throwable) {}
    }

    private fun loadStickerPacksLocked(ctx: Context): MutableList<StickerPack> {
        val app = ctx.applicationContext
        val curUidKey = safeKey(resolveMyUid(app).ifBlank { "guest" })
        if (cachedStickerPacks != null && cachedStickerPacksUid == curUidKey) {
            return cachedStickerPacks!!
        }
        val list = ArrayList<StickerPack>()
        val metaFile = getStickerPacksMetaFile(app)
        var dirty = false
        if (metaFile.exists() && metaFile.length() > 2L) {
            try {
                val arr = JSONArray(metaFile.readText(Charsets.UTF_8))
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val pid = o.optString("id", "").trim().ifBlank { "pack_${System.currentTimeMillis()}_$i" }
                    val pName = o.optString("name", "My Stickers").trim().ifBlank { "My Stickers" }
                    val author = o.optString("authorName", "").trim()
                    val created = o.optLong("createdAtMs", System.currentTimeMillis())
                    val itemsArr = o.optJSONArray("items") ?: JSONArray()
                    val items = ArrayList<StickerPackItem>()
                    for (j in 0 until itemsArr.length()) {
                        val io = itemsArr.optJSONObject(j) ?: continue
                        val fp = io.optString("filePath", "").trim()
                        val h = io.optString("hash", "").trim()
                        val resolvedFile = fp.takeIf { it.isNotBlank() }?.let { java.io.File(it) }?.takeIf { it.exists() && it.length() > 100L }
                            ?: if (h.isNotBlank()) findCachedStickerByHash(app, h) else null
                        if (resolvedFile == null) {
                            dirty = true
                            continue
                        }
                        val finalHash = h.ifBlank { computeFileHash16(resolvedFile) }
                        if (resolvedFile.absolutePath != fp || finalHash != h) dirty = true
                        items.add(
                            StickerPackItem(
                                id = io.optString("id", "").ifBlank { "si_${created}_$j" },
                                filePath = resolvedFile.absolutePath,
                                hash = finalHash,
                                emoji = io.optString("emoji", "").trim(),
                                cloudUrl = io.optString("cloudUrl", "").trim(),
                                addedAtMs = io.optLong("addedAtMs", created)
                            )
                        )
                    }
                    val useCnt = o.optInt("useCount", 0)
                    val sortW = o.optInt("sortWeight", useCnt)
                    val lastUse = o.optLong("lastUsedMs", 0L)
                    list.add(StickerPack(pid, pName, author, created, items, useCnt, sortW, lastUse))
                }
            } catch (_: Throwable) {}
        }

        // Auto-migrate any loose legacy stickers from nova_stickers_v1/ into "My Stickers" so ZERO stickers are lost!
        val knownPaths = HashSet<String>()
        val knownHashes = HashSet<String>()
        for (p in list) {
            for (it in p.items) {
                knownPaths.add(it.filePath)
                if (it.hash.isNotBlank()) knownHashes.add(it.hash)
            }
        }
        val legacyFiles = getSavedStickersDir(app).listFiles()
            ?.filter { it.isFile && it.length() > 200L && (it.name.endsWith(".webp", true) || it.name.endsWith(".gif", true) || it.name.endsWith(".png", true)) }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        for (lf in legacyFiles) {
            if (knownPaths.contains(lf.absolutePath)) continue
            val (cachedF, h) = cacheStickerFileByHash(app, lf)
            if (knownHashes.contains(h)) continue
            var defPack = list.firstOrNull { it.id == "pack_default" }
            if (defPack == null) {
                defPack = StickerPack("pack_default", "My Stickers", resolveMyName(app), System.currentTimeMillis(), mutableListOf())
                list.add(0, defPack)
            }
            defPack.items.add(
                StickerPackItem(
                    id = "si_mig_${System.currentTimeMillis()}_${defPack.items.size}",
                    filePath = cachedF.absolutePath,
                    hash = h,
                    emoji = "",
                    addedAtMs = lf.lastModified()
                )
            )
            knownPaths.add(cachedF.absolutePath)
            knownHashes.add(h)
            dirty = true
        }
        if (list.isEmpty()) {
            list.add(StickerPack("pack_default", "My Stickers", resolveMyName(app), System.currentTimeMillis(), mutableListOf()))
            dirty = true
        }
        if (dirty) saveStickerPacksLocked(app, list)
        cachedStickerPacks = list
        cachedStickerPacksUid = curUidKey
        return list
    }

    internal fun getAllStickerPacks(ctx: Context): List<StickerPack> = synchronized(stickerPacksLock) {
        loadStickerPacksLocked(ctx).map { p -> p.copy(items = p.items.toMutableList()) }
    }

    internal fun getStickerPackById(ctx: Context, packId: String): StickerPack? = synchronized(stickerPacksLock) {
        loadStickerPacksLocked(ctx).firstOrNull { it.id == packId }?.let { it.copy(items = it.items.toMutableList()) }
    }

    internal fun isStickerPackInstalled(ctx: Context, packId: String): Boolean = synchronized(stickerPacksLock) {
        packId.isNotBlank() && loadStickerPacksLocked(ctx).any { it.id == packId && it.items.isNotEmpty() }
    }

    internal fun createStickerPack(ctx: Context, name: String, authorName: String = resolveMyName(ctx), explicitId: String = ""): StickerPack {
        val cleanName = name.trim().take(32).ifBlank { "My Pack" }
        val created = synchronized(stickerPacksLock) {
            val packs = loadStickerPacksLocked(ctx)
            if (explicitId.isNotBlank()) {
                val ex = packs.firstOrNull { it.id == explicitId }
                if (ex != null) return@synchronized ex.copy(items = ex.items.toMutableList())
            }
            val pid = explicitId.ifBlank { "pack_${System.currentTimeMillis()}_${(100..999).random()}" }
            val np = StickerPack(pid, cleanName, authorName.trim().ifBlank { resolveMyName(ctx) }, System.currentTimeMillis(), mutableListOf())
            packs.add(np)
            saveStickerPacksLocked(ctx, packs)
            np.copy(items = np.items.toMutableList())
        }
        notifyStickerPacksChanged()
        return created
    }

    internal fun renameStickerPack(ctx: Context, packId: String, newName: String): Boolean {
        val clean = newName.trim().take(32)
        if (clean.isBlank()) return false
        val ok = synchronized(stickerPacksLock) {
            val packs = loadStickerPacksLocked(ctx)
            val idx = packs.indexOfFirst { it.id == packId }
            if (idx < 0) return@synchronized false
            packs[idx] = packs[idx].copy(name = clean)
            saveStickerPacksLocked(ctx, packs)
            true
        }
        if (ok) {
            notifyStickerPacksChanged()
            pushStickerPacksToCloudAsync(ctx)
        }
        return ok
    }

    internal fun deleteStickerPack(ctx: Context, packId: String): Boolean {
        val ok = synchronized(stickerPacksLock) {
            val packs = loadStickerPacksLocked(ctx)
            val removed = packs.removeAll { it.id == packId }
            if (removed) {
                if (packs.isEmpty()) {
                    packs.add(StickerPack("pack_default", "My Stickers", resolveMyName(ctx), System.currentTimeMillis(), mutableListOf()))
                }
                saveStickerPacksLocked(ctx, packs)
            }
            removed
        }
        if (ok) {
            notifyStickerPacksChanged()
            pushStickerPacksToCloudAsync(ctx)
        }
        return ok
    }

    internal fun addStickerFileToPack(
        ctx: Context,
        packId: String,
        srcFile: java.io.File,
        emojiTag: String = "",
        cloudUrl: String = "",
        syncCloud: Boolean = true,
        notifyChange: Boolean = true
    ): StickerPackItem? {
        if (!srcFile.exists() || srcFile.length() <= 100L) return null
        val app = ctx.applicationContext
        val (cachedF, hash) = cacheStickerFileByHash(app, srcFile)
        if (cloudUrl.startsWith("http")) saveCachedStickerCloudUrl(app, hash, cloudUrl)
        val effCloudUrl = cloudUrl.ifBlank { getCachedStickerCloudUrl(app, hash) }
        val cleanEmoji = emojiTag.trim().take(16)
        val item = synchronized(stickerPacksLock) {
            val packs = loadStickerPacksLocked(app)
            val targetPack = packs.firstOrNull { it.id == packId }
                ?: packs.firstOrNull { it.id == "pack_default" }
                ?: packs.firstOrNull()
                ?: StickerPack("pack_default", "My Stickers", resolveMyName(app), System.currentTimeMillis(), mutableListOf()).also { packs.add(it) }
            val existingIdx = targetPack.items.indexOfFirst { it.hash == hash }
            if (existingIdx >= 0) {
                val ex = targetPack.items[existingIdx]
                val updated = ex.copy(
                    filePath = cachedF.absolutePath,
                    emoji = cleanEmoji.ifBlank { ex.emoji },
                    cloudUrl = effCloudUrl.ifBlank { ex.cloudUrl }
                )
                targetPack.items[existingIdx] = updated
                saveStickerPacksLocked(app, packs)
                updated
            } else {
                val created = StickerPackItem(
                    id = "si_${System.currentTimeMillis()}_${(100..999).random()}",
                    filePath = cachedF.absolutePath,
                    hash = hash,
                    emoji = cleanEmoji,
                    cloudUrl = effCloudUrl,
                    addedAtMs = System.currentTimeMillis()
                )
                targetPack.items.add(0, created)
                saveStickerPacksLocked(app, packs)
                created
            }
        }
        if (packId.isNotBlank()) setLastTargetStickerPackId(app, packId)
        cacheSingleStickerThumbSync(app, cachedF, 220)
        if (notifyChange) notifyStickerPacksChanged()
        if (syncCloud) {
            if (effCloudUrl.startsWith("http")) {
                pushStickerPacksToCloudAsync(app)
            } else {
                ensureStickerUploadedToCloudInBackground(app, cachedF, hash)
            }
        }
        return item
    }

    internal fun updateStickerItemEmoji(ctx: Context, packId: String, itemId: String, newEmoji: String): Boolean {
        val ok = synchronized(stickerPacksLock) {
            val packs = loadStickerPacksLocked(ctx)
            val pack = packs.firstOrNull { it.id == packId } ?: return@synchronized false
            val idx = pack.items.indexOfFirst { it.id == itemId }
            if (idx < 0) return@synchronized false
            pack.items[idx] = pack.items[idx].copy(emoji = newEmoji.trim().take(16))
            saveStickerPacksLocked(ctx, packs)
            true
        }
        if (ok) {
            notifyStickerPacksChanged()
            pushStickerPacksToCloudAsync(ctx)
        }
        return ok
    }

    internal fun removeStickerItemFromPack(ctx: Context, packId: String, itemId: String): Boolean {
        val ok = synchronized(stickerPacksLock) {
            val packs = loadStickerPacksLocked(ctx)
            val pack = packs.firstOrNull { it.id == packId } ?: return@synchronized false
            val removed = pack.items.removeAll { it.id == itemId }
            if (removed) saveStickerPacksLocked(ctx, packs)
            removed
        }
        if (ok) {
            notifyStickerPacksChanged()
            pushStickerPacksToCloudAsync(ctx)
        }
        return ok
    }

    internal fun getRecentStickerItems(ctx: Context, limit: Int = 24): List<StickerPackItem> {
        val recHashes = getRecentStickerHashes(ctx)
        if (recHashes.isEmpty()) return emptyList()
        val byHash = LinkedHashMap<String, StickerPackItem>()
        for (p in getAllStickerPacks(ctx)) {
            for (it in p.items) {
                if (!byHash.containsKey(it.hash)) byHash[it.hash] = it
            }
        }
        val out = ArrayList<StickerPackItem>()
        for (h in recHashes) {
            val found = byHash[h] ?: findCachedStickerByHash(ctx, h)?.let { f ->
                StickerPackItem("rec_$h", f.absolutePath, h, "", "", f.lastModified())
            }
            if (found != null) {
                out.add(found)
                if (out.size >= limit) break
            }
        }
        return out
    }

    internal fun getFavoriteStickerItems(ctx: Context): List<StickerPackItem> {
        val favHashes = getFavoriteStickerHashes(ctx)
        if (favHashes.isEmpty()) return emptyList()
        val byHash = LinkedHashMap<String, StickerPackItem>()
        for (p in getAllStickerPacks(ctx)) {
            for (it in p.items) {
                if (!byHash.containsKey(it.hash)) byHash[it.hash] = it
            }
        }
        val out = ArrayList<StickerPackItem>()
        for (h in favHashes) {
            val found = byHash[h] ?: findCachedStickerByHash(ctx, h)?.let { f ->
                StickerPackItem("fav_$h", f.absolutePath, h, "", "", f.lastModified())
            }
            if (found != null) out.add(found)
        }
        return out
    }

    // Legacy helpers preserved 100% for backwards compatibility
    internal fun getSavedCustomStickers(ctx: Context): List<java.io.File> {
        val seen = LinkedHashSet<String>()
        val out = ArrayList<java.io.File>()
        for (p in getAllStickerPacks(ctx)) {
            for (it in p.items) {
                val f = java.io.File(it.filePath)
                if (f.exists() && f.length() > 100L && seen.add(it.hash.ifBlank { f.absolutePath })) {
                    out.add(f)
                }
            }
        }
        return out
    }

    internal fun saveStickerFileToMyLibrary(ctx: Context, srcFile: java.io.File): java.io.File? {
        val item = addStickerFileToPack(ctx, "pack_default", srcFile) ?: return null
        return java.io.File(item.filePath)
    }

    internal fun deleteSavedCustomSticker(file: java.io.File): Boolean {
        return try { file.delete() } catch (_: Throwable) { false }
    }

    // ================= TG EMOJI-TO-STICKER MATCHING ENGINE =================

    internal fun extractIndividualEmojiKeys(raw: String): LinkedHashSet<String> {
        val keys = LinkedHashSet<String>()
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return keys
        val fullKey = emojiToNormalizedHexKey(trimmed)
        if (fullKey.isNotBlank() && !fullKey.contains("_")) {
            keys.add(fullKey)
            return keys
        }
        var i = 0
        while (i < trimmed.length) {
            val cp = trimmed.codePointAt(i)
            val charCnt = Character.charCount(cp)
            i += charCnt
            if (cp == 0xFE0F || cp == 0x200D || cp == 0x200B || cp <= 0x7F) continue
            val isEmojiCp = (cp in 0x1F000..0x1FAFF) || (cp in 0x2600..0x27BF) || (cp in 0x2300..0x23FF) || cp == 0x2B50
            if (isEmojiCp) {
                keys.add(cp.toString(16).lowercase(Locale.ENGLISH))
            }
        }
        if (fullKey.isNotBlank() && trimmed.length <= 8) keys.add(fullKey)
        return keys
    }

    internal fun findStickersMatchingEmojiInput(
        ctx: Context,
        rawInput: String,
        maxResults: Int = 18
    ): List<Pair<StickerPack, StickerPackItem>> {
        val queryKeys = extractIndividualEmojiKeys(rawInput)
        if (queryKeys.isEmpty()) return emptyList()
        val favs = getFavoriteStickerHashes(ctx)
        val recents = getRecentStickerHashes(ctx)
        val recentRank = HashMap<String, Int>()
        recents.forEachIndexed { idx, h -> recentRank[h] = idx }

        val matches = ArrayList<Pair<StickerPack, StickerPackItem>>()
        val seenHashes = HashSet<String>()
        for (pack in getAllStickerPacks(ctx)) {
            for (item in pack.items) {
                if (item.emoji.isBlank()) continue
                val f = java.io.File(item.filePath)
                if (!f.exists() || f.length() <= 100L) continue
                val itemKeys = extractIndividualEmojiKeys(item.emoji)
                if (itemKeys.any { it in queryKeys }) {
                    val dedupKey = item.hash.ifBlank { item.filePath }
                    if (seenHashes.add(dedupKey)) {
                        matches.add(pack to item)
                    }
                }
            }
        }
        matches.sortWith(compareBy<Pair<StickerPack, StickerPackItem>>(
            { if (favs.contains(it.second.hash)) 0 else 1 },
            { recentRank[it.second.hash] ?: 9999 },
            { -it.second.addedAtMs }
        ))
        return if (matches.size > maxResults) matches.take(maxResults) else matches
    }

    // ================= SEND STICKER (ZERO RE-DOWNLOAD HASH PROTOCOL) =================

    internal fun uploadAndSendStickerFileToFriend(
        activity: Activity,
        friend: FriendProfile,
        stickerFile: java.io.File,
        replyToId: String = "",
        replyToSender: String = "",
        replyToPreview: String = "",
        replyIsQuote: Boolean = false,
        knownHash: String = "",
        knownCloudUrl: String = "",
        skipOpenChatNotify: Boolean = false,
        onInstantMsgCreated: ((DirectChatMessage) -> Unit)? = null
    ) {
        if (!stickerFile.exists() || stickerFile.length() <= 100L) return
        val app = activity.applicationContext
        val myUid = resolveMyUid(app)
        val myName = resolveMyName(app)
        val fKey = safeKey(friend.uid)
        val now = System.currentTimeMillis()
        val msgId = "stk_${now}_${(100..999).random()}"
        val isGif = stickerFile.name.endsWith(".gif", true)
        val ext = if (isGif) "gif" else if (stickerFile.name.endsWith(".png", true)) "png" else "webp"
        val mime = if (isGif) "image/gif" else if (ext == "png") "image/png" else "image/webp"
        val fastHash = knownHash.trim().lowercase(Locale.ENGLISH)
        val fastUrl = knownCloudUrl.trim().takeIf { it.startsWith("http") }
            ?: if (fastHash.length >= 8) getCachedStickerCloudUrl(app, fastHash) else ""
        val fSize = stickerFile.length().coerceAtLeast(0L)
        val fastWireName = if (fastHash.length >= 8) "stkh_${fastHash}.$ext" else stickerFile.name
        val packMetaTag = run {
            val matchedPack = getAllStickerPacks(app).firstOrNull { p ->
                p.items.any { it.hash.equals(fastHash, true) || it.filePath == stickerFile.absolutePath }
            }
            if (matchedPack != null) "pk:${matchedPack.id}|${matchedPack.name}" else ""
        }

        if (fastUrl.startsWith("http")) {
            val instantMsg = DirectChatMessage(
                id = msgId,
                senderUid = myUid,
                text = "",
                tsMs = now,
                sentToCloud = false,
                replyToId = replyToId,
                replyToSender = replyToSender,
                replyToPreview = replyToPreview,
                replyIsQuote = replyIsQuote,
                mediaType = "STICKER",
                mediaUrl = fastUrl,
                mediaLocalPath = stickerFile.absolutePath,
                mediaFileName = fastWireName,
                mediaSizeBytes = fSize,
                mediaMime = mime,
                mediaPublicId = packMetaTag,
                mediaResourceType = "image"
            )
            appendLocalMessageFast(app, fKey, instantMsg)
            if (onInstantMsgCreated != null) onInstantMsgCreated(instantMsg)
            if (!skipOpenChatNotify) {
                notifyChatUpdated(fKey)
            } else {
                friendZonePendingRefresh = true
            }
            ioExec.execute {
                try {
                    val (_, realHash) = cacheStickerFileByHash(app, stickerFile, fastHash)
                    recordRecentStickerUsed(app, realHash)
                    val wireName = "stkh_${realHash}.$ext"
                    touchMyPresenceNow(app)
                    val payload = hashMapOf<String, Any>(
                        "type" to "MSG",
                        "msgId" to msgId,
                        "fromUid" to myUid,
                        "fromName" to myName,
                        "text" to "",
                        "tsMs" to now,
                        "replyToId" to replyToId,
                        "replyToSender" to replyToSender,
                        "replyToPreview" to replyToPreview,
                        "replyIsQuote" to replyIsQuote,
                        "mediaType" to "STICKER",
                        "mediaUrl" to fastUrl,
                        "mediaFileName" to wireName,
                        "mediaSizeBytes" to fSize,
                        "mediaMime" to mime,
                        "mediaPublicId" to packMetaTag,
                        "mediaResourceType" to "image"
                    )
                    triggerVercelChatPushAsync(app, friend, msgId, "Sent a sticker", null, now, isAiReply = false, mediaType = "STICKER", mediaUrl = fastUrl, mediaFileName = wireName)
                    pushEphemeralBridgePacket(friend.uid, msgId, payload) { ok, err ->
                        if (ok) {
                            val key = scopedChatKey(app, fKey)
                            val mem = localChatsMem[key]
                            if (mem != null) {
                                val idx = mem.indexOfLast { it.id == msgId }
                                if (idx >= 0 && !mem[idx].sentToCloud) {
                                    val patched = mem[idx].copy(sentToCloud = true)
                                    mem[idx] = patched
                                    scheduleChatFileWrite(app, key)
                                    dispatchStatusTickO1(fKey, msgId, patched.deliveredAtMs, patched.readAtMs, true)
                                }
                            }
                        } else {
                            mainHandler.post { Toast.makeText(app, "Sticker send failed: ${err ?: "Check internet"}", Toast.LENGTH_SHORT).show() }
                        }
                    }
                } catch (_: Throwable) {}
            }
            return
        }

        val placeholder = DirectChatMessage(
            id = msgId,
            senderUid = myUid,
            text = "",
            tsMs = now,
            sentToCloud = false,
            replyToId = replyToId,
            replyToSender = replyToSender,
            replyToPreview = replyToPreview,
            replyIsQuote = replyIsQuote,
            mediaType = "STICKER",
            mediaLocalPath = stickerFile.absolutePath,
            mediaFileName = fastWireName,
            mediaSizeBytes = fSize,
            mediaMime = mime,
            mediaPublicId = packMetaTag,
            mediaResourceType = "image"
        )
        mediaTransferProgress[msgId] = 8
        mediaTransferLabel[msgId] = "Sticker"
        mediaTransferErrors.remove(msgId)
        appendLocalMessageFast(app, fKey, placeholder)
        if (onInstantMsgCreated != null) onInstantMsgCreated(placeholder)
        if (!skipOpenChatNotify) {
            notifyChatUpdated(fKey)
        } else {
            friendZonePendingRefresh = true
        }

        mediaUploadExec.execute {
            try {
                val (cachedFile, hash) = cacheStickerFileByHash(app, stickerFile, fastHash)
                recordRecentStickerUsed(app, hash)
                val wireFileName = "stkh_${hash}.$ext"
                val actualSize = cachedFile.length().coerceAtLeast(0L)
                val lateCachedUrl = getCachedStickerCloudUrl(app, hash)
                val secureUrl: String
                val finalResType: String
                if (lateCachedUrl.startsWith("http")) {
                    secureUrl = lateCachedUrl
                    finalResType = "image"
                } else {
                    ioExec.execute { try { touchMyPresenceNow(app) } catch (_: Throwable) {} }
                    val uploaded = uploadFileToCloudinaryStreaming(cachedFile, "image", mime) { pct ->
                        dispatchMediaProgressInPlace(msgId, pct, "Sticker")
                    } ?: throw RuntimeException("Sticker upload failed")
                    secureUrl = uploaded.first
                    finalResType = uploaded.third
                    saveCachedStickerCloudUrl(app, hash, secureUrl)
                }
                mediaTransferProgress.remove(msgId)
                mediaTransferLabel.remove(msgId)

                val scopedK = scopedChatKey(app, fKey)
                val memList = localChatsMem[scopedK]
                if (memList != null) {
                    val dIdx = memList.indexOfLast { it.id == msgId }
                    if (dIdx >= 0) {
                        val patched = memList[dIdx].copy(
                            mediaUrl = secureUrl,
                            mediaLocalPath = cachedFile.absolutePath,
                            mediaFileName = wireFileName,
                            mediaSizeBytes = actualSize,
                            mediaPublicId = packMetaTag,
                            mediaResourceType = finalResType,
                            sentToCloud = true
                        )
                        memList[dIdx] = patched
                        scheduleChatFileWrite(app, scopedK)
                        dispatchStatusTickO1(fKey, msgId, patched.deliveredAtMs, patched.readAtMs, true)
                    }
                } else {
                    val curDone = getLocalMessagesWith(app, fKey).toMutableList()
                    val dIdx = curDone.indexOfFirst { it.id == msgId }
                    if (dIdx >= 0) {
                        curDone[dIdx] = curDone[dIdx].copy(
                            mediaUrl = secureUrl,
                            mediaLocalPath = cachedFile.absolutePath,
                            mediaFileName = wireFileName,
                            mediaSizeBytes = actualSize,
                            mediaPublicId = packMetaTag,
                            mediaResourceType = finalResType,
                            sentToCloud = true
                        )
                        saveLocalMessagesWith(app, fKey, curDone)
                        notifyChatUpdated(fKey)
                    }
                }
                val payload = hashMapOf<String, Any>(
                    "type" to "MSG",
                    "msgId" to msgId,
                    "fromUid" to myUid,
                    "fromName" to myName,
                    "text" to "",
                    "tsMs" to now,
                    "replyToId" to replyToId,
                    "replyToSender" to replyToSender,
                    "replyToPreview" to replyToPreview,
                    "replyIsQuote" to replyIsQuote,
                    "mediaType" to "STICKER",
                    "mediaUrl" to secureUrl,
                    "mediaFileName" to wireFileName,
                    "mediaSizeBytes" to actualSize,
                    "mediaMime" to mime,
                    "mediaPublicId" to packMetaTag,
                    "mediaResourceType" to finalResType
                )
                triggerVercelChatPushAsync(app, friend, msgId, "Sent a sticker", null, now, isAiReply = false, mediaType = "STICKER", mediaUrl = secureUrl, mediaFileName = wireFileName)
                pushEphemeralBridgePacket(friend.uid, msgId, payload) { ok, err ->
                    if (!ok) {
                        mainHandler.post { Toast.makeText(app, "Sticker send failed: ${err ?: "Check internet"}", Toast.LENGTH_SHORT).show() }
                    }
                }
            } catch (e: Throwable) {
                mediaTransferProgress.remove(msgId)
                mediaTransferLabel.remove(msgId)
                mediaTransferErrors[msgId] = e.message ?: "Upload failed"
                notifyChatUpdated(fKey)
                mainHandler.post { Toast.makeText(app, "Sticker failed: ${e.message ?: "Error"}", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    // ================= SHARE & INSTALL STICKER PACK IN CHAT =================

    internal fun uploadAndSendStickerPackToFriend(
        activity: Activity,
        friend: FriendProfile,
        pack: StickerPack
    ) {
        val validItems = pack.items.filter { java.io.File(it.filePath).let { f -> f.exists() && f.length() > 100L } }.take(20)
        if (validItems.isEmpty()) {
            Toast.makeText(activity, "Add at least 1 sticker to '${pack.name}' before sharing", Toast.LENGTH_SHORT).show()
            return
        }
        val app = activity.applicationContext
        val myUid = resolveMyUid(app)
        val myName = resolveMyName(app)
        val fKey = safeKey(friend.uid)
        val now = System.currentTimeMillis()
        val msgId = "spack_${now}_${(100..999).random()}"
        val authorLabel = pack.authorName.ifBlank { myName }

        val initArr = JSONArray()
        for (it in validItems) {
            val f = java.io.File(it.filePath)
            initArr.put(JSONObject().apply {
                put("id", it.id)
                put("hash", it.hash)
                put("emoji", it.emoji)
                put("ext", f.extension.lowercase(Locale.ENGLISH).ifBlank { "webp" })
                put("localPath", f.absolutePath)
                put("url", it.cloudUrl)
            })
        }

        val placeholder = DirectChatMessage(
            id = msgId,
            senderUid = myUid,
            text = authorLabel,
            tsMs = now,
            sentToCloud = false,
            mediaType = "STICKER_PACK",
            mediaFileName = pack.name,
            mediaPublicId = pack.id,
            mediaSizeBytes = validItems.size.toLong(),
            albumItemsJson = initArr.toString()
        )
        mediaTransferProgress[msgId] = 4
        mediaTransferLabel[msgId] = "0/${validItems.size}"
        mediaTransferErrors.remove(msgId)
        appendLocalMessageFast(app, fKey, placeholder)
        notifyChatUpdated(fKey)

        mediaUploadExec.execute {
            try {
                ioExec.execute { try { touchMyPresenceNow(app) } catch (_: Throwable) {} }
                val finalLocalArr = JSONArray()
                val wireArr = JSONArray()
                val total = validItems.size
                validItems.forEachIndexed { idx, it ->
                    if (cancelledMediaTransfers.contains(msgId)) throw RuntimeException("Cancelled")
                    val f = java.io.File(it.filePath)
                    val ext = f.extension.lowercase(Locale.ENGLISH).ifBlank { "webp" }
                    val mime = if (ext == "gif") "image/gif" else if (ext == "png") "image/png" else "image/webp"
                    val basePct = ((idx * 100f) / total).toInt().coerceIn(5, 95)
                    dispatchMediaProgressInPlace(msgId, basePct, "${idx + 1}/$total")
                    val existingUrl = it.cloudUrl.takeIf { u -> u.startsWith("http") } ?: getCachedStickerCloudUrl(app, it.hash)
                    val secureUrl = if (existingUrl.startsWith("http")) {
                        existingUrl
                    } else {
                        val uploaded = uploadFileToCloudinaryStreaming(f, "image", mime) { sub ->
                            val p = (basePct + (sub / total)).coerceIn(5, 98)
                            dispatchMediaProgressInPlace(msgId, p, "${idx + 1}/$total")
                        } ?: throw RuntimeException("Failed on sticker ${idx + 1}")
                        saveCachedStickerCloudUrl(app, it.hash, uploaded.first)
                        uploaded.first
                    }
                    finalLocalArr.put(JSONObject().apply {
                        put("id", it.id); put("hash", it.hash); put("emoji", it.emoji)
                        put("ext", ext); put("localPath", f.absolutePath); put("url", secureUrl)
                    })
                    wireArr.put(JSONObject().apply {
                        put("id", it.id); put("hash", it.hash); put("emoji", it.emoji)
                        put("ext", ext); put("url", secureUrl)
                    })
                }
                mediaTransferProgress.remove(msgId)
                mediaTransferLabel.remove(msgId)
                cancelledMediaTransfers.remove(msgId)

                val curDone = getLocalMessagesWith(app, fKey).toMutableList()
                val dIdx = curDone.indexOfFirst { it.id == msgId }
                if (dIdx >= 0) {
                    curDone[dIdx] = curDone[dIdx].copy(
                        albumItemsJson = finalLocalArr.toString(),
                        sentToCloud = true
                    )
                    saveLocalMessagesWith(app, fKey, curDone)
                    notifyChatUpdated(fKey)
                }
                val payload = hashMapOf<String, Any>(
                    "type" to "MSG",
                    "msgId" to msgId,
                    "fromUid" to myUid,
                    "fromName" to myName,
                    "text" to authorLabel,
                    "tsMs" to now,
                    "mediaType" to "STICKER_PACK",
                    "mediaFileName" to pack.name,
                    "mediaPublicId" to pack.id,
                    "mediaSizeBytes" to total.toLong(),
                    "albumItemsJson" to wireArr.toString()
                )
                triggerVercelChatPushAsync(app, friend, msgId, "Shared sticker pack: ${pack.name} ($total stickers)", null, now, isAiReply = false, mediaType = "STICKER_PACK")
                pushEphemeralBridgePacket(friend.uid, msgId, payload) { ok, err ->
                    if (!ok) mainHandler.post { Toast.makeText(app, "Pack share failed: ${err ?: "Check internet"}", Toast.LENGTH_SHORT).show() }
                }
            } catch (e: Throwable) {
                mediaTransferProgress.remove(msgId)
                mediaTransferLabel.remove(msgId)
                cancelledMediaTransfers.remove(msgId)
                mediaTransferErrors[msgId] = e.message ?: "Share failed"
                notifyChatUpdated(fKey)
                mainHandler.post { Toast.makeText(app, "Pack share failed: ${e.message ?: "Error"}", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    internal fun installSharedStickerPackAsync(
        activity: Activity,
        friendUid: String,
        msg: DirectChatMessage,
        onDone: (StickerPack?) -> Unit
    ) {
        val app = activity.applicationContext
        val fKey = safeKey(friendUid)
        val arr = try { JSONArray(msg.albumItemsJson.ifBlank { "[]" }) } catch (_: Throwable) { JSONArray() }
        if (arr.length() == 0) {
            onDone(null)
            return
        }
        if (mediaTransferProgress.containsKey(msg.id)) return
        val total = arr.length()
        mediaTransferProgress[msg.id] = 5
        mediaTransferLabel[msg.id] = "0/$total"
        notifyChatUpdated(fKey)

        mediaIoExec.execute {
            var installedPack: StickerPack? = null
            try {
                val packId = msg.mediaPublicId.trim().ifBlank { "shared_${msg.id}" }
                val packName = msg.mediaFileName.trim().ifBlank { "Shared Pack" }
                val author = msg.text.trim().ifBlank { "Friend" }
                val targetPack = createStickerPack(app, packName, author, explicitId = packId)
                val updatedArr = JSONArray()
                var savedCnt = 0

                for (i in 0 until total) {
                    val o = arr.optJSONObject(i) ?: continue
                    val hash = o.optString("hash", "").trim().lowercase(Locale.ENGLISH)
                    val emoji = o.optString("emoji", "").trim()
                    val url = o.optString("url", "").trim()
                    val ext = o.optString("ext", "webp").lowercase(Locale.ENGLISH).takeIf { it in setOf("webp", "gif", "png") } ?: "webp"
                    val lp = o.optString("localPath", "").trim()

                    val pct = (((i + 1) * 100f) / total).toInt().coerceIn(8, 98)
                    dispatchMediaProgressInPlace(msg.id, pct, "${i + 1}/$total")

                    // ZERO RE-DOWNLOAD: Check local file / permanent hash cache FIRST!
                    var readyFile: java.io.File? = lp.takeIf { it.isNotBlank() }?.let { java.io.File(it) }?.takeIf { it.exists() && it.length() > 100L }
                        ?: if (hash.isNotBlank()) findCachedStickerByHash(app, hash) else null
                        ?: if (url.startsWith("http")) findCachedStickerByHash(app, computeStringHash16(url)) else null

                    if (readyFile == null && url.startsWith("http")) {
                        val cacheKey = hash.ifBlank { computeStringHash16(url) }
                        val dst = java.io.File(getStickerCacheDir(app), "stkh_${cacheKey}.$ext")
                        val tmp = java.io.File(getStickerCacheDir(app), "tmp_pk_${msg.id}_$i.$ext")
                        var conn: HttpURLConnection? = null
                        try {
                            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                                connectTimeout = 12_000; readTimeout = 30_000; instanceFollowRedirects = true
                            }
                            if (conn.responseCode in 200..299) {
                                conn.inputStream.use { ins ->
                                    java.io.FileOutputStream(tmp).use { fos -> ins.copyTo(fos) }
                                }
                                if (tmp.exists() && tmp.length() > 100L) {
                                    if (dst.exists()) dst.delete()
                                    tmp.renameTo(dst)
                                    readyFile = dst
                                }
                            }
                        } catch (_: Throwable) {
                            try { tmp.delete() } catch (_: Throwable) {}
                        } finally {
                            try { conn?.disconnect() } catch (_: Throwable) {}
                        }
                    }

                    val copyObj = JSONObject(o.toString())
                    if (readyFile != null && readyFile.exists() && readyFile.length() > 100L) {
                        val added = addStickerFileToPack(app, targetPack.id, readyFile, emojiTag = emoji, cloudUrl = url)
                        if (added != null) {
                            savedCnt++
                            copyObj.put("localPath", added.filePath)
                            copyObj.put("hash", added.hash)
                        }
                    }
                    updatedArr.put(copyObj)
                }

                // Update message with local paths so previews work offline forever!
                val cur = getLocalMessagesWith(app, fKey).toMutableList()
                val idx = cur.indexOfFirst { it.id == msg.id }
                if (idx >= 0) {
                    cur[idx] = cur[idx].copy(albumItemsJson = updatedArr.toString())
                    saveLocalMessagesWith(app, fKey, cur)
                }
                if (savedCnt > 0) installedPack = getStickerPackById(app, targetPack.id)
            } catch (_: Throwable) {
            } finally {
                mediaTransferProgress.remove(msg.id)
                mediaTransferLabel.remove(msg.id)
                notifyChatUpdated(fKey)
            }
            mainHandler.post { onDone(installedPack) }
        }
    }

    // ================= STICKER PACK MANAGEMENT UI SHEETS =================

    @SuppressLint("SetTextI18n")
    internal fun openCreateStickerPackDialog(
        activity: Activity,
        lightMode: Boolean = isChatLightTheme(activity),
        onCreated: (StickerPack) -> Unit
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val textP = if (lightMode) Color.parseColor("#0F172A") else Color.parseColor("#F1F5F9")
        val textS = if (lightMode) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        val pillBg = if (lightMode) Color.parseColor("#F1F5F9") else Color.parseColor("#1C2436")
        val strokeCol = if (lightMode) Color.parseColor("#180F172A") else Color.parseColor("#24FFFFFF")

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (lightMode) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
                else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
            ).apply { cornerRadius = dp(22).toFloat(); setStroke(dp(1), strokeCol) }
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }
        card.addView(TextView(activity).apply {
            text = "Create Sticker Pack"
            setTextColor(textP); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
        })
        card.addView(TextView(activity).apply {
            text = "Give your pack a name (e.g. Cat Memes, Funny Bro, Anime)"
            setTextColor(textS); textSize = 11.6f; setPadding(0, dp(4), 0, dp(12))
        })
        val etName = EditText(activity).apply {
            hint = "Pack name..."
            setHintTextColor(textS); setTextColor(textP); textSize = 14.5f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(pillBg); setStroke(dp(1), Color.parseColor("#553B82F6")) }
            setPadding(dp(13), dp(11), dp(13), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
        }
        card.addView(etName)
        val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val btnCancel = TextView(activity).apply {
            text = "Cancel"; gravity = Gravity.CENTER; setTextColor(textP); textSize = 13f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(pillBg) }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            setOnClickListener { dlg.dismiss() }
        }
        val btnCreate = TextView(activity).apply {
            text = "Create Pack"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#3B82F6"), Color.parseColor("#2563EB"))).apply {
                cornerRadius = dp(14).toFloat()
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                val nm = etName.text.toString().trim()
                if (nm.isBlank()) {
                    Toast.makeText(activity, "Enter a pack name first", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val created = createStickerPack(activity, nm)
                dlg.dismiss()
                onCreated(created)
            }
        }
        row.addView(btnCancel); row.addView(btnCreate)
        card.addView(row)
        dlg.setContentView(card)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.CENTER)
            setLayout((activity.resources.displayMetrics.widthPixels * 0.86f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.55f)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        }
        dlg.show()
        etName.requestFocus()
    }

    @SuppressLint("SetTextI18n")
    internal fun openPickPackForStickerDialog(
        activity: Activity,
        stickerFile: java.io.File,
        initialEmoji: String = "",
        lightMode: Boolean = isChatLightTheme(activity),
        onSaved: (StickerPack, StickerPackItem) -> Unit
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val textP = if (lightMode) Color.parseColor("#0F172A") else Color.parseColor("#F1F5F9")
        val textS = if (lightMode) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        val pillBg = if (lightMode) Color.parseColor("#F1F5F9") else Color.parseColor("#182032")
        val strokeCol = if (lightMode) Color.parseColor("#1A0F172A") else Color.parseColor("#2AFFFFFF")
        val accent = Color.parseColor("#2563EB")
        val accentSky = Color.parseColor("#3B82F6")
        val green = Color.parseColor("#10B981")
        val emojiTf = getIosEmojiTypeface(activity) ?: Typeface.DEFAULT

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val sheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (lightMode) intArrayOf(Color.WHITE, Color.parseColor("#F3F7FD"))
                else intArrayOf(Color.parseColor("#FC141B2D"), Color.parseColor("#FC090D16"))
            ).apply {
                val r = dp(26).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), strokeCol)
            }
            setPadding(dp(16), dp(12), dp(16), dp(22))
        }
        sheet.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12) }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#6638BDF8")) }
        })

        // Hero Preview Header
        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        val ivPrev = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(62), dp(62)).apply { marginEnd = dp(13) }
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(pillBg)
                setStroke(dp(1), strokeCol)
            }
            setPadding(dp(5), dp(5), dp(5), dp(5))
        }
        loadStickerIntoImageView(activity, stickerFile, ivPrev, 160)
        val tCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        tCol.addView(TextView(activity).apply { text = "Add Sticker to Pack"; setTextColor(textP); textSize = 17f; setTypeface(null, Typeface.BOLD) })
        tCol.addView(TextView(activity).apply { text = "Your last-used pack stays pinned at top for 1-tap save"; setTextColor(textS); textSize = 11.4f; setPadding(0, dp(2), 0, 0) })
        topRow.addView(ivPrev); topRow.addView(tCol)
        sheet.addView(topRow)

        val etEmoji = EditText(activity).apply {
            setText(initialEmoji)
            hint = "Optional emoji tag (e.g. 😂 🔥 ❤️)"
            setHintTextColor(textS); setTextColor(textP); textSize = 14f; setSingleLine(true)
            typeface = emojiTf
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(pillBg); setStroke(dp(1), strokeCol) }
            setPadding(dp(13), dp(9), dp(13), dp(9))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        sheet.addView(etEmoji)

        val quickRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        for (em in STICKER_EMOJI_QUICK_PICKS) {
            quickRow.addView(TextView(activity).apply {
                text = em; textSize = 19f; gravity = Gravity.CENTER; typeface = emojiTf
                background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(pillBg) }
                setPadding(dp(9), dp(4), dp(9), dp(4))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                setOnClickListener {
                    val cur = etEmoji.text.toString()
                    if (!cur.contains(em)) etEmoji.setText((cur + em).take(12))
                    etEmoji.setSelection(etEmoji.text.length)
                }
            })
        }
        sheet.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
            addView(quickRow)
        })

        val packListCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val packScroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(252))
            addView(packListCol)
        }
        sheet.addView(packScroll)

        fun renderPacks() {
            packListCol.removeAllViews()
            val allPacks = getAllStickerPacks(activity)
            val lastId = getLastTargetStickerPackId(activity)
            val quickPack = allPacks.firstOrNull { it.id == lastId } ?: allPacks.firstOrNull()

            // 1. Hero 1-Tap Quick-Add Card for the Last Used Pack!
            if (quickPack != null) {
                val hero = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(accentSky, accent)
                    ).apply { cornerRadius = dp(17).toFloat() }
                    setPadding(dp(12), dp(11), dp(13), dp(11))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
                    setOnClickListener {
                        setLastTargetStickerPackId(activity, quickPack.id)
                        val added = addStickerFileToPack(activity, quickPack.id, stickerFile, emojiTag = etEmoji.text.toString().trim())
                        if (added != null) {
                            dlg.dismiss()
                            onSaved(quickPack, added)
                        }
                    }
                }
                val hThumb = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(11) }
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(Color.parseColor("#33FFFFFF")) }
                    setPadding(dp(3), dp(3), dp(3), dp(3))
                }
                val covF = quickPack.items.firstOrNull()?.filePath?.let { java.io.File(it) }?.takeIf { it.exists() }
                if (covF != null) loadStickerIntoImageView(activity, covF, hThumb, 120)
                else hThumb.setImageDrawable(FzGlyph("sticker_add", Color.WHITE))
                val hCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                hCol.addView(TextView(activity).apply { text = "Quick Add → ${quickPack.name}"; setTextColor(Color.WHITE); textSize = 14.4f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                hCol.addView(TextView(activity).apply { text = "Last used • ${quickPack.items.size} stickers • 1-Tap Save"; setTextColor(Color.parseColor("#DBEAFE")); textSize = 11f })
                hero.addView(hThumb); hero.addView(hCol)
                hero.addView(TextView(activity).apply {
                    text = "Save"
                    setTextColor(accent); textSize = 12f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(Color.WHITE) }
                    setPadding(dp(12), dp(6), dp(12), dp(6))
                })
                packListCol.addView(hero)
            }

            // 2. + Create New Pack pill
            val newPackRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(15).toFloat()
                    setColor(Color.argb(26, 16, 185, 129))
                    setStroke(dp(1), Color.parseColor("#6610B981"))
                }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(9) }
                setOnClickListener {
                    openCreateStickerPackDialog(activity, lightMode) { createdPack ->
                        setLastTargetStickerPackId(activity, createdPack.id)
                        val added = addStickerFileToPack(activity, createdPack.id, stickerFile, emojiTag = etEmoji.text.toString().trim())
                        if (added != null) {
                            dlg.dismiss()
                            onSaved(createdPack, added)
                        }
                    }
                }
            }
            newPackRow.addView(FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(10) }
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(green) }
                addView(ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER); setImageDrawable(FzGlyph("plus", Color.WHITE)) })
            })
            newPackRow.addView(TextView(activity).apply {
                text = "Create New Pack & Save"
                setTextColor(green); textSize = 13.6f; setTypeface(null, Typeface.BOLD)
            })
            packListCol.addView(newPackRow)

            // 3. Remaining Packs
            for (p in allPacks) {
                if (quickPack != null && p.id == quickPack.id) continue
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(15).toFloat(); setColor(pillBg); setStroke(dp(1), strokeCol) }
                    setPadding(dp(10), dp(9), dp(12), dp(9))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
                    setOnClickListener {
                        setLastTargetStickerPackId(activity, p.id)
                        val added = addStickerFileToPack(activity, p.id, stickerFile, emojiTag = etEmoji.text.toString().trim())
                        if (added != null) {
                            dlg.dismiss()
                            onSaved(p, added)
                        }
                    }
                }
                val thumb = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(11) }
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(if (lightMode) Color.WHITE else Color.parseColor("#111726")) }
                    setPadding(dp(3), dp(3), dp(3), dp(3))
                }
                val firstFile = p.items.firstOrNull()?.filePath?.let { java.io.File(it) }?.takeIf { it.exists() }
                if (firstFile != null) loadStickerIntoImageView(activity, firstFile, thumb, 110)
                else thumb.setImageDrawable(FzGlyph("sticker_add", accent))

                val cCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                cCol.addView(TextView(activity).apply { text = p.name; setTextColor(textP); textSize = 14f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                cCol.addView(TextView(activity).apply { text = "${p.items.size} sticker${if (p.items.size == 1) "" else "s"}"; setTextColor(textS); textSize = 11f })
                row.addView(thumb); row.addView(cCol)
                row.addView(TextView(activity).apply {
                    text = "Add"
                    setTextColor(Color.WHITE); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(accent) }
                    setPadding(dp(11), dp(5), dp(11), dp(5))
                })
                packListCol.addView(row)
            }
        }

        renderPacks()
        dlg.setContentView(sheet)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.58f)
        }
        dlg.show()
    }

    @SuppressLint("SetTextI18n")
    internal fun openEditStickerPackDialog(
        activity: Activity,
        packId: String,
        lightMode: Boolean = isChatLightTheme(activity),
        onSharePack: ((StickerPack) -> Unit)? = null,
        onAddStickerToPack: ((StickerPack) -> Unit)? = null,
        onChanged: (() -> Unit)? = null
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val textP = if (lightMode) Color.parseColor("#0F172A") else Color.parseColor("#F1F5F9")
        val textS = if (lightMode) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        val pillBg = if (lightMode) Color.parseColor("#F1F5F9") else Color.parseColor("#1C2436")
        val strokeCol = if (lightMode) Color.parseColor("#180F172A") else Color.parseColor("#24FFFFFF")
        val accent = Color.parseColor("#2563EB")
        val green = Color.parseColor("#10B981")

        val eDlg = Dialog(activity)
        eDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val sheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (lightMode) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
                else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
            ).apply {
                val r = dp(24).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), strokeCol)
            }
            setPadding(dp(16), dp(12), dp(16), dp(20))
        }
        sheet.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(accent) }
        })

        val headerRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }
        val tvTitle = TextView(activity).apply {
            setTextColor(textP); textSize = 17f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnRename = TextView(activity).apply {
            text = "Rename"; setTextColor(accent); textSize = 11.6f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(Color.argb(26, 37, 99, 235)) }
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
        }
        val btnClose = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(pillBg) }
            addView(ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER); setImageDrawable(FzGlyph("close", textP)) })
            setOnClickListener { eDlg.dismiss() }
        }
        headerRow.addView(tvTitle); headerRow.addView(btnRename); headerRow.addView(btnClose)
        sheet.addView(headerRow)

        val actionBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        val btnAddStk = TextView(activity).apply {
            text = "+ Add Sticker"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(green) }
            setPadding(dp(10), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(7) }
        }
        val btnShare = TextView(activity).apply {
            text = "Share Pack"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(accent) }
            setPadding(dp(10), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(7) }
        }
        val btnDelPack = TextView(activity).apply {
            text = "Delete"; gravity = Gravity.CENTER; setTextColor(Color.parseColor("#EF4444")); textSize = 12f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#1FEF4444")) }
            setPadding(dp(10), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        if (onAddStickerToPack != null) actionBar.addView(btnAddStk)
        if (onSharePack != null) actionBar.addView(btnShare)
        actionBar.addView(btnDelPack)
        sheet.addView(actionBar)

        sheet.addView(TextView(activity).apply {
            text = "Tap any sticker to edit its Emoji Tag, Favorite, or Remove"
            setTextColor(textS); textSize = 11f; setPadding(0, 0, 0, dp(8))
        })

        val gridCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val gridScroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(270))
            addView(gridCol)
        }
        sheet.addView(gridScroll)

        fun refreshPackEditor() {
            val pack = getStickerPackById(activity, packId) ?: run { eDlg.dismiss(); return }
            tvTitle.text = "${pack.name} (${pack.items.size})"
            btnDelPack.visibility = if (pack.id == "pack_default") View.GONE else View.VISIBLE

            btnRename.setOnClickListener {
                val rDlg = Dialog(activity)
                rDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
                val rCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(if (lightMode) Color.WHITE else Color.parseColor("#141B2B")); setStroke(dp(1), strokeCol) }
                    setPadding(dp(16), dp(16), dp(16), dp(16))
                }
                rCard.addView(TextView(activity).apply { text = "Rename Pack"; setTextColor(textP); textSize = 15.5f; setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, dp(10)) })
                val etRn = EditText(activity).apply {
                    setText(pack.name); setSelection(pack.name.length)
                    setTextColor(textP); setHintTextColor(textS); textSize = 14f; setSingleLine(true)
                    background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(pillBg); setStroke(dp(1), accent) }
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
                }
                rCard.addView(etRn)
                val rr = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                rr.addView(TextView(activity).apply {
                    text = "Cancel"; gravity = Gravity.CENTER; setTextColor(textP); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(pillBg) }
                    setPadding(dp(10), dp(9), dp(10), dp(9))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                    setOnClickListener { rDlg.dismiss() }
                })
                rr.addView(TextView(activity).apply {
                    text = "Save"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(accent) }
                    setPadding(dp(10), dp(9), dp(10), dp(9))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener {
                        if (renameStickerPack(activity, pack.id, etRn.text.toString())) {
                            rDlg.dismiss(); refreshPackEditor(); onChanged?.invoke()
                        }
                    }
                })
                rCard.addView(rr)
                rDlg.setContentView(rCard)
                rDlg.window?.apply {
                    setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT)); setGravity(Gravity.CENTER)
                    setLayout((activity.resources.displayMetrics.widthPixels * 0.84f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
                    setDimAmount(0.55f)
                }
                rDlg.show()
            }

            btnAddStk.setOnClickListener {
                eDlg.dismiss()
                onAddStickerToPack?.invoke(pack)
            }
            btnShare.setOnClickListener {
                eDlg.dismiss()
                onSharePack?.invoke(pack)
            }
            btnDelPack.setOnClickListener {
                deleteStickerPack(activity, pack.id)
                Toast.makeText(activity, "Deleted pack '${pack.name}'", Toast.LENGTH_SHORT).show()
                eDlg.dismiss()
                onChanged?.invoke()
            }

            gridCol.removeAllViews()
            if (pack.items.isEmpty()) {
                gridCol.addView(TextView(activity).apply {
                    text = "This pack is empty. Tap '+ Add Sticker' to add photos or GIFs!"
                    setTextColor(textS); textSize = 12.5f; gravity = Gravity.CENTER; setPadding(dp(16), dp(42), dp(16), dp(42))
                })
                return
            }
            val cols = 4
            var r = 0
            while (r < pack.items.size) {
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                }
                for (c in 0 until cols) {
                    val idx = r + c
                    if (idx < pack.items.size) {
                        val itm = pack.items[idx]
                        val cell = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(0, dp(78), 1f).apply { marginEnd = dp(4); marginStart = dp(4) }
                            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(pillBg); setStroke(dp(1), strokeCol) }
                            setPadding(dp(5), dp(5), dp(5), dp(5))
                            setOnClickListener {
                                val iDlg = Dialog(activity)
                                iDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
                                val iCard = LinearLayout(activity).apply {
                                    orientation = LinearLayout.VERTICAL
                                    background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(if (lightMode) Color.WHITE else Color.parseColor("#141B2B")); setStroke(dp(1), strokeCol) }
                                    setPadding(dp(16), dp(16), dp(16), dp(16))
                                }
                                iCard.addView(TextView(activity).apply { text = "Edit Sticker Emoji Tag"; setTextColor(textP); textSize = 15.5f; setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, dp(8)) })
                                val etEm = EditText(activity).apply {
                                    setText(itm.emoji); setSelection(itm.emoji.length)
                                    hint = "e.g. 😂 🔥 ❤️"
                                    setHintTextColor(textS); setTextColor(textP); textSize = 15f; setSingleLine(true)
                                    background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(pillBg); setStroke(dp(1), accent) }
                                    setPadding(dp(12), dp(10), dp(12), dp(10))
                                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                                }
                                iCard.addView(etEm)
                                val qR = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                                for (em in STICKER_EMOJI_QUICK_PICKS) {
                                    qR.addView(TextView(activity).apply {
                                        text = em; textSize = 17f
                                        background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(pillBg) }
                                        setPadding(dp(7), dp(3), dp(7), dp(3))
                                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(4) }
                                        setOnClickListener {
                                            val cur = etEm.text.toString()
                                            if (!cur.contains(em)) etEm.setText((cur + em).take(12))
                                            etEm.setSelection(etEm.text.length)
                                        }
                                    })
                                }
                                iCard.addView(HorizontalScrollView(activity).apply {
                                    isHorizontalScrollBarEnabled = false
                                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
                                    addView(qR)
                                })
                                val isFavNow = isFavoriteSticker(activity, itm.hash)
                                iCard.addView(TextView(activity).apply {
                                    text = if (isFavNow) "★ Remove from Favorites" else "☆ Add to Favorites"
                                    gravity = Gravity.CENTER; setTextColor(Color.parseColor("#F59E0B")); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
                                    background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#1FF59E0B")) }
                                    setPadding(dp(10), dp(9), dp(10), dp(9))
                                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                                    setOnClickListener {
                                        toggleFavoriteSticker(activity, itm.hash)
                                        iDlg.dismiss(); refreshPackEditor(); onChanged?.invoke()
                                    }
                                })
                                val actR = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                                actR.addView(TextView(activity).apply {
                                    text = "Remove"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
                                    background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#EF4444")) }
                                    setPadding(dp(10), dp(9), dp(10), dp(9))
                                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                                    setOnClickListener {
                                        removeStickerItemFromPack(activity, pack.id, itm.id)
                                        iDlg.dismiss(); refreshPackEditor(); onChanged?.invoke()
                                    }
                                })
                                actR.addView(TextView(activity).apply {
                                    text = "Save Tag"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
                                    background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(accent) }
                                    setPadding(dp(10), dp(9), dp(10), dp(9))
                                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                                    setOnClickListener {
                                        updateStickerItemEmoji(activity, pack.id, itm.id, etEm.text.toString())
                                        iDlg.dismiss(); refreshPackEditor(); onChanged?.invoke()
                                    }
                                })
                                iCard.addView(actR)
                                iDlg.setContentView(iCard)
                                iDlg.window?.apply {
                                    setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT)); setGravity(Gravity.CENTER)
                                    setLayout((activity.resources.displayMetrics.widthPixels * 0.84f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
                                    setDimAmount(0.55f)
                                }
                                iDlg.show()
                            }
                        }
                        val iv = ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                            scaleType = ImageView.ScaleType.FIT_CENTER
                        }
                        loadStickerIntoImageView(activity, java.io.File(itm.filePath), iv, 150)
                        cell.addView(iv)
                        if (itm.emoji.isNotBlank()) {
                            cell.addView(TextView(activity).apply {
                                text = itm.emoji.take(4); textSize = 11f
                                background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(Color.parseColor("#B8080D18")) }
                                setPadding(dp(4), dp(1), dp(4), dp(1))
                                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END)
                            })
                        }
                        row.addView(cell)
                    } else {
                        row.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(78), 1f) })
                    }
                }
                gridCol.addView(row)
                r += cols
            }
        }

        refreshPackEditor()
        eDlg.setContentView(sheet)
        eDlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.55f)
        }
        eDlg.show()
    }

    // ================= STICKER PACK .ZIP IMPORTER (AUTO-CROP AI WATERMARK + SMART BG TRIM) =================

    internal fun extractStickerEmojisFromFileName(rawEntryName: String): String {
        val base = rawEntryName.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.')
        if (base.isBlank() || !containsPossibleEmojiChar(base)) return "✨"
        val ranges = findEmojiRangesFast(base)
        if (ranges.isEmpty()) return "✨"
        val sb = StringBuilder()
        for ((s, e) in ranges) {
            if (s < e && e <= base.length) sb.append(base.substring(s, e))
            if (sb.length >= 12) break
        }
        return sb.toString().trim().take(12).ifBlank { "✨" }
    }

    internal fun cleanAndCropStickerBitmapForZip(src: Bitmap, autoCropAiWatermark: Boolean): Bitmap {
        val origW = src.width
        val origH = src.height
        if (origW < 16 || origH < 16) return src
        return try {
            val workBmp = if (autoCropAiWatermark && origH >= 80) {
                val keepH = (origH * 0.82f).toInt().coerceAtLeast(origH / 2)
                Bitmap.createBitmap(src, 0, 0, origW, keepH)
            } else src

            val w = workBmp.width
            val h = workBmp.height
            val n = w * h
            val pixels = IntArray(n)
            workBmp.getPixels(pixels, 0, w, 0, 0, w, h)

            fun rgbDist(c1: Int, c2: Int): Int {
                val dr = kotlin.math.abs(((c1 ushr 16) and 0xFF) - ((c2 ushr 16) and 0xFF))
                val dg = kotlin.math.abs(((c1 ushr 8) and 0xFF) - ((c2 ushr 8) and 0xFF))
                val db = kotlin.math.abs((c1 and 0xFF) - (c2 and 0xFF))
                return maxOf(dr, maxOf(dg, db))
            }

            val c0 = pixels[0]
            val c1 = pixels[w - 1]
            val c2 = pixels[(h - 1) * w]
            val c3 = pixels[n - 1]
            val cornersOpaque = ((c0 ushr 24) >= 235) && ((c1 ushr 24) >= 235) && ((c2 ushr 24) >= 235) && ((c3 ushr 24) >= 235)
            val cornersUniform = cornersOpaque && rgbDist(c0, c1) <= 26 && rgbDist(c0, c2) <= 26 && rgbDist(c0, c3) <= 26

            if (cornersUniform) {
                val bgRef = c0
                val bg = BooleanArray(n)
                val queue = IntArray(n)
                var head = 0
                var tail = 0
                val tol = 34
                for (x in 0 until w) {
                    if (!bg[x] && rgbDist(pixels[x], bgRef) <= tol) { bg[x] = true; queue[tail++] = x }
                    val bIdx = (h - 1) * w + x
                    if (!bg[bIdx] && rgbDist(pixels[bIdx], bgRef) <= tol) { bg[bIdx] = true; queue[tail++] = bIdx }
                }
                for (y in 0 until h) {
                    val lIdx = y * w
                    if (!bg[lIdx] && rgbDist(pixels[lIdx], bgRef) <= tol) { bg[lIdx] = true; queue[tail++] = lIdx }
                    val rIdx = y * w + (w - 1)
                    if (!bg[rIdx] && rgbDist(pixels[rIdx], bgRef) <= tol) { bg[rIdx] = true; queue[tail++] = rIdx }
                }
                while (head < tail) {
                    val idx = queue[head++]
                    val cx = idx % w
                    val cy = idx / w
                    if (cx > 0) { val ni = idx - 1; if (!bg[ni] && rgbDist(pixels[ni], bgRef) <= tol) { bg[ni] = true; queue[tail++] = ni } }
                    if (cx + 1 < w) { val ni = idx + 1; if (!bg[ni] && rgbDist(pixels[ni], bgRef) <= tol) { bg[ni] = true; queue[tail++] = ni } }
                    if (cy > 0) { val ni = idx - w; if (!bg[ni] && rgbDist(pixels[ni], bgRef) <= tol) { bg[ni] = true; queue[tail++] = ni } }
                    if (cy + 1 < h) { val ni = idx + w; if (!bg[ni] && rgbDist(pixels[ni], bgRef) <= tol) { bg[ni] = true; queue[tail++] = ni } }
                }
                for (k in 0 until n) if (bg[k]) pixels[k] = 0
                for (y in 1 until h - 1) {
                    val ro = y * w
                    for (x in 1 until w - 1) {
                        val idx = ro + x
                        if (!bg[idx] && (bg[idx - 1] || bg[idx + 1] || bg[idx - w] || bg[idx + w])) {
                            val dist = rgbDist(pixels[idx], bgRef)
                            if (dist < 64) {
                                val a = (pixels[idx] ushr 24) and 0xFF
                                val na = ((a * dist) / 64).coerceIn(0, 255)
                                pixels[idx] = (na shl 24) or (pixels[idx] and 0x00FFFFFF)
                            }
                        }
                    }
                }
            }

            var minX = w; var minY = h; var maxX = -1; var maxY = -1
            for (y in 0 until h) {
                val ro = y * w
                for (x in 0 until w) {
                    if (((pixels[ro + x] ushr 24) and 0xFF) > 22) {
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                }
            }
            if (maxX <= minX || maxY <= minY) {
                if (workBmp !== src) try { workBmp.recycle() } catch (_: Throwable) {}
                return src
            }
            val cleaned = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            cleaned.setPixels(pixels, 0, w, 0, 0, w, h)
            if (workBmp !== src) try { workBmp.recycle() } catch (_: Throwable) {}

            val cw = maxX - minX + 1
            val ch = maxY - minY + 1
            val outSide = 512
            val pad = 20
            val avail = (outSide - pad * 2).toFloat()
            val sc = minOf(avail / cw.toFloat(), avail / ch.toFloat())
            val dw = (cw * sc).toInt().coerceAtLeast(16)
            val dh = (ch * sc).toInt().coerceAtLeast(16)
            val dl = (outSide - dw) / 2
            val dt = (outSide - dh) / 2
            val outBmp = Bitmap.createBitmap(outSide, outSide, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outBmp)
            canvas.drawBitmap(
                cleaned,
                android.graphics.Rect(minX, minY, maxX + 1, maxY + 1),
                android.graphics.Rect(dl, dt, dl + dw, dt + dh),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
            try { cleaned.recycle() } catch (_: Throwable) {}
            outBmp
        } catch (_: Throwable) {
            src
        }
    }

    internal fun importStickerPackFromZipUri(
        ctx: Context,
        zipUri: Uri,
        autoCropAiWatermark: Boolean = true,
        onProgress: ((Int, String) -> Unit)? = null,
        onDone: (StickerPack?, Int, String?) -> Unit
    ) {
        val app = ctx.applicationContext
        mediaIoExec.execute {
            val tempDir = java.io.File(app.cacheDir, "zip_stk_imp_${System.currentTimeMillis()}").apply { mkdirs() }
            try {
                val (rawZipName, _, _) = queryUriMeta(app, zipUri)
                val packName = rawZipName
                    .substringAfterLast('/')
                    .substringBeforeLast('.')
                    .replace('_', ' ')
                    .replace('-', ' ')
                    .replace(Regex("""\s+"""), " ")
                    .trim()
                    .take(32)
                    .ifBlank { "Imported Pack" }

                val extracted = ArrayList<Pair<java.io.File, String>>()
                val allowedExts = setOf("webp", "png", "jpg", "jpeg", "gif")
                app.contentResolver.openInputStream(zipUri)?.use { rawIn ->
                    ZipInputStream(java.io.BufferedInputStream(rawIn, 64 * 1024)).use { zis ->
                        val buf = ByteArray(32 * 1024)
                        var idx = 0
                        while (extracted.size < 60) {
                            val entry = zis.nextEntry ?: break
                            val eName = entry.name.orEmpty()
                            val leaf = eName.substringAfterLast('/').substringAfterLast('\\')
                            val ext = leaf.substringAfterLast('.', "").lowercase(Locale.ENGLISH)
                            val skip = entry.isDirectory || eName.contains("__MACOSX", true) ||
                                leaf.startsWith(".") || leaf.isBlank() || ext !in allowedExts
                            if (!skip) {
                                val outF = java.io.File(tempDir, "entry_${idx++}.$ext")
                                var totalB = 0L
                                java.io.BufferedOutputStream(java.io.FileOutputStream(outF), 32 * 1024).use { bos ->
                                    while (true) {
                                        val r = zis.read(buf)
                                        if (r <= 0) break
                                        totalB += r
                                        if (totalB > 8L * 1024L * 1024L) break
                                        bos.write(buf, 0, r)
                                    }
                                }
                                if (outF.exists() && outF.length() in 120L..(8L * 1024L * 1024L)) {
                                    extracted.add(outF to leaf)
                                } else {
                                    try { outF.delete() } catch (_: Throwable) {}
                                }
                            }
                            try { zis.closeEntry() } catch (_: Throwable) {}
                        }
                    }
                } ?: run {
                    mainHandler.post { onDone(null, 0, "Could not open ZIP file") }
                    return@execute
                }

                if (extracted.isEmpty()) {
                    mainHandler.post { onDone(null, 0, "No sticker images found inside ZIP") }
                    return@execute
                }

                val newPack = createStickerPack(app, packName)
                var importedCount = 0
                val totalN = extracted.size
                for ((i, pair) in extracted.withIndex()) {
                    val (rawFile, origLeaf) = pair
                    val emojiTag = extractStickerEmojisFromFileName(origLeaf)
                    mainHandler.post { onProgress?.invoke(((i + 1) * 100) / totalN, "Importing ${i + 1}/$totalN ($emojiTag)") }

                    val isAnim = rawFile.name.endsWith(".gif", true) ||
                        (rawFile.name.endsWith(".webp", true) && isAnimatedWebpFile(rawFile))
                    val finalStickerFile: java.io.File = if (isAnim) {
                        rawFile
                    } else {
                        val decoded = try {
                            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeFile(rawFile.absolutePath, opts)
                            var sample = 1
                            val maxS = maxOf(opts.outWidth, opts.outHeight)
                            while (maxS / sample > 1200) sample *= 2
                            BitmapFactory.decodeFile(rawFile.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                        } catch (_: Throwable) { null }
                        if (decoded != null) {
                            val processed = cleanAndCropStickerBitmapForZip(decoded, autoCropAiWatermark)
                            if (processed !== decoded) try { decoded.recycle() } catch (_: Throwable) {}
                            val webpOut = java.io.File(tempDir, "clean_$i.webp")
                            java.io.FileOutputStream(webpOut).use { fos ->
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    processed.compress(Bitmap.CompressFormat.WEBP_LOSSY, 94, fos)
                                } else {
                                    @Suppress("DEPRECATION")
                                    processed.compress(Bitmap.CompressFormat.WEBP, 94, fos)
                                }
                            }
                            try { processed.recycle() } catch (_: Throwable) {}
                            if (webpOut.exists() && webpOut.length() > 100L) webpOut else rawFile
                        } else rawFile
                    }
                    val added = addStickerFileToPack(app, newPack.id, finalStickerFile, emojiTag = emojiTag, syncCloud = false, notifyChange = false)
                    if (added != null) importedCount++
                }

                if (importedCount > 0) {
                    prewarmStickerThumbsAsync(app, 220)
                    notifyStickerPacksChanged()
                    pushStickerPacksToCloudAsync(app)
                    val refreshedPack = getAllStickerPacks(app).firstOrNull { it.id == newPack.id } ?: newPack
                    mainHandler.post { onDone(refreshedPack, importedCount, null) }
                } else {
                    deleteStickerPack(app, newPack.id)
                    mainHandler.post { onDone(null, 0, "Could not process images in ZIP") }
                }
            } catch (e: Throwable) {
                mainHandler.post { onDone(null, 0, e.message ?: "Invalid ZIP file") }
            } finally {
                try { tempDir.deleteRecursively() } catch (_: Throwable) {}
            }
        }
    }

    @SuppressLint("SetTextI18n")
    internal fun openImportStickerZipDialog(
        activity: Activity,
        lightMode: Boolean = isChatLightTheme(activity),
        onPickZip: (Boolean) -> Unit
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val textP = if (lightMode) Color.parseColor("#0F172A") else Color.parseColor("#F1F5F9")
        val textS = if (lightMode) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        val pillBg = if (lightMode) Color.parseColor("#F1F5F9") else Color.parseColor("#1C2436")
        val strokeCol = if (lightMode) Color.parseColor("#180F172A") else Color.parseColor("#24FFFFFF")
        val accent = Color.parseColor("#2563EB")

        var autoCropOn = true
        val zDlg = Dialog(activity)
        zDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val sheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (lightMode) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
                else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
            ).apply {
                val r = dp(24).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), strokeCol)
            }
            setPadding(dp(18), dp(12), dp(18), dp(22))
        }
        sheet.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12) }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(textS) }
        })
        sheet.addView(TextView(activity).apply {
            text = "Import Sticker Pack (.zip)"
            setTextColor(textP); textSize = 17f; setTypeface(null, Typeface.BOLD)
        })
        sheet.addView(TextView(activity).apply {
            text = "ZIP filename becomes Pack Name • Emojis in image names auto-map to stickers (.webp, .png, .jpg, .gif)"
            setTextColor(textS); textSize = 11.8f; setPadding(0, dp(5), 0, dp(14))
        })

        val toggleRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(pillBg); setStroke(dp(1), strokeCol) }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
        }
        val tCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(10) }
        }
        tCol.addView(TextView(activity).apply {
            text = "Auto-Crop AI Watermark & Clean BG"
            setTextColor(textP); textSize = 13.4f; setTypeface(null, Typeface.BOLD)
        })
        tCol.addView(TextView(activity).apply {
            text = "Crops bottom 18% watermark strip, removes solid background & centers to 512px"
            setTextColor(textS); textSize = 11f; setPadding(0, dp(2), 0, 0)
        })
        val tvTogglePill = TextView(activity).apply {
            text = "ON"
            setTextColor(Color.WHITE); textSize = 11.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#10B981")) }
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        toggleRow.addView(tCol); toggleRow.addView(tvTogglePill)
        toggleRow.setOnClickListener {
            autoCropOn = !autoCropOn
            tvTogglePill.text = if (autoCropOn) "ON" else "OFF"
            tvTogglePill.setTextColor(if (autoCropOn) Color.WHITE else textS)
            tvTogglePill.background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(if (autoCropOn) Color.parseColor("#10B981") else Color.parseColor("#3364748B"))
            }
        }
        sheet.addView(toggleRow)

        val btnPick = TextView(activity).apply {
            text = "Choose .zip File"
            gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#3B82F6"), accent)
            ).apply { cornerRadius = dp(16).toFloat() }
            setPadding(dp(14), dp(13), dp(14), dp(13))
            setOnClickListener {
                zDlg.dismiss()
                onPickZip(autoCropOn)
            }
        }
        sheet.addView(btnPick)
        zDlg.setContentView(sheet)
        zDlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.55f)
        }
        zDlg.show()
    }

    @SuppressLint("SetTextI18n")
    internal fun openStickerPacksManagerSheet(
        activity: Activity,
        lightMode: Boolean = isChatLightTheme(activity),
        onSharePack: ((StickerPack) -> Unit)? = null,
        onAddStickerToPack: ((StickerPack) -> Unit)? = null,
        onImportZip: (() -> Unit)? = null,
        onChanged: (() -> Unit)? = null
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val textP = if (lightMode) Color.parseColor("#0F172A") else Color.parseColor("#F1F5F9")
        val textS = if (lightMode) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        val pillBg = if (lightMode) Color.parseColor("#F1F5F9") else Color.parseColor("#1C2436")
        val strokeCol = if (lightMode) Color.parseColor("#180F172A") else Color.parseColor("#24FFFFFF")
        val accent = Color.parseColor("#2563EB")
        val green = Color.parseColor("#10B981")

        val mDlg = Dialog(activity)
        mDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val sheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (lightMode) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
                else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
            ).apply {
                val r = dp(24).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), strokeCol)
            }
            setPadding(dp(16), dp(12), dp(16), dp(20))
        }
        sheet.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(textS) }
        })

        val headR = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(4) }
        }
        headR.addView(TextView(activity).apply {
            text = "My Sticker Packs"
            setTextColor(textP); textSize = 17f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (onImportZip != null) {
            val btnZip = TextView(activity).apply {
                text = "Import ZIP"
                setTextColor(Color.WHITE); textSize = 11.2f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#8B5CF6")) }
                setPadding(dp(10), dp(7), dp(10), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                setOnClickListener {
                    mDlg.dismiss()
                    onImportZip()
                }
            }
            headR.addView(btnZip)
        }
        val btnNew = TextView(activity).apply {
            text = "+ New Pack"
            setTextColor(Color.WHITE); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(green) }
            setPadding(dp(11), dp(7), dp(11), dp(7))
        }
        headR.addView(btnNew)
        sheet.addView(headR)

        val subToolsRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }
        subToolsRow.addView(TextView(activity).apply {
            text = "Hold & drag packs in tray or use ↑ ↓ • Most-used rises automatically"
            setTextColor(textS); textSize = 10.6f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        })
        val btnAutoSort = TextView(activity).apply {
            text = "Auto-Sort"
            setTextColor(accent); textSize = 11f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.argb(26, 37, 99, 235))
                setStroke(dp(1), Color.parseColor("#553B82F6"))
            }
            setPadding(dp(10), dp(5), dp(10), dp(5))
        }
        subToolsRow.addView(btnAutoSort)
        sheet.addView(subToolsRow)

        val listCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val scrollV = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(320))
            addView(listCol)
        }
        sheet.addView(scrollV)

        fun renderList() {
            listCol.removeAllViews()
            val packsNow = getAllStickerPacks(activity)
            packsNow.forEachIndexed { idx, p ->
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(pillBg); setStroke(dp(1), strokeCol) }
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                    setOnClickListener {
                        openEditStickerPackDialog(activity, p.id, lightMode,
                            onSharePack = onSharePack?.let { cb -> { pk -> mDlg.dismiss(); cb(pk) } },
                            onAddStickerToPack = onAddStickerToPack?.let { cb -> { pk -> mDlg.dismiss(); cb(pk) } },
                            onChanged = { renderList(); onChanged?.invoke() }
                        )
                    }
                }
                val ivCov = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(10) }
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(if (lightMode) Color.WHITE else Color.parseColor("#111726")) }
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                }
                val covF = p.items.firstOrNull()?.filePath?.let { java.io.File(it) }?.takeIf { it.exists() }
                if (covF != null) loadStickerIntoImageView(activity, covF, ivCov, 110)
                else ivCov.setImageDrawable(FzGlyph("sticker_add", accent))

                val cCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) } }
                cCol.addView(TextView(activity).apply { text = p.name; setTextColor(textP); textSize = 14.2f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                val useInfo = if (p.useCount > 0) " • Used ${p.useCount}x" else ""
                cCol.addView(TextView(activity).apply { text = "${p.items.size} sticker${if (p.items.size == 1) "" else "s"}$useInfo"; setTextColor(textS); textSize = 10.8f })
                row.addView(ivCov); row.addView(cCol)

                if (packsNow.size > 1) {
                    val mvRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                    }
                    val btnUp = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(4) }
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (idx > 0) Color.argb(30, 59, 130, 246) else Color.TRANSPARENT) }
                        alpha = if (idx > 0) 1f else 0.30f
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                            setImageDrawable(FzGlyph("arrow_up", if (idx > 0) accent else textS))
                        })
                        setOnClickListener {
                            if (idx > 0 && moveStickerPackStep(activity, p.id, -1)) {
                                renderList(); onChanged?.invoke()
                            }
                        }
                    }
                    val btnDn = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (idx < packsNow.lastIndex) Color.argb(30, 59, 130, 246) else Color.TRANSPARENT) }
                        alpha = if (idx < packsNow.lastIndex) 1f else 0.30f
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                            setImageDrawable(FzGlyph("arrow_down", if (idx < packsNow.lastIndex) accent else textS))
                        })
                        setOnClickListener {
                            if (idx < packsNow.lastIndex && moveStickerPackStep(activity, p.id, 1)) {
                                renderList(); onChanged?.invoke()
                            }
                        }
                    }
                    mvRow.addView(btnUp); mvRow.addView(btnDn)
                    row.addView(mvRow)
                }

                if (onSharePack != null && p.items.isNotEmpty()) {
                    row.addView(TextView(activity).apply {
                        text = "Share"
                        setTextColor(Color.WHITE); textSize = 11f; setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(accent) }
                        setPadding(dp(10), dp(6), dp(10), dp(6))
                        setOnClickListener {
                            mDlg.dismiss()
                            onSharePack(p)
                        }
                    })
                }
                listCol.addView(row)
            }
        }
        btnAutoSort.setOnClickListener {
            sortStickerPacksByMostUsed(activity)
            renderList()
            onChanged?.invoke()
            Toast.makeText(activity, "Sorted by most used packs!", Toast.LENGTH_SHORT).show()
        }

        btnNew.setOnClickListener {
            openCreateStickerPackDialog(activity, lightMode) {
                renderList()
                onChanged?.invoke()
            }
        }
        renderList()
        mDlg.setContentView(sheet)
        mDlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.55f)
        }
        mDlg.show()
    }

    @SuppressLint("SetTextI18n")
    internal fun openSharedStickerPackPreviewDialog(
        activity: Activity,
        friendUid: String,
        msg: DirectChatMessage,
        lightMode: Boolean = isChatLightTheme(activity),
        onSendSingleSticker: ((java.io.File) -> Unit)? = null,
        onPackInstalled: ((StickerPack) -> Unit)? = null
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val textP = if (lightMode) Color.parseColor("#0F172A") else Color.parseColor("#F1F5F9")
        val textS = if (lightMode) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        val pillBg = if (lightMode) Color.parseColor("#F1F5F9") else Color.parseColor("#1C2436")
        val strokeCol = if (lightMode) Color.parseColor("#180F172A") else Color.parseColor("#24FFFFFF")
        val accent = Color.parseColor("#2563EB")
        val green = Color.parseColor("#10B981")

        val arr = try { JSONArray(msg.albumItemsJson.ifBlank { "[]" }) } catch (_: Throwable) { JSONArray() }
        val packId = msg.mediaPublicId.trim().ifBlank { "shared_${msg.id}" }
        val packName = msg.mediaFileName.trim().ifBlank { "Sticker Pack" }
        val author = msg.text.trim().ifBlank { "Friend" }
        val alreadyAdded = isStickerPackInstalled(activity, packId)

        val pDlg = Dialog(activity)
        pDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val sheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (lightMode) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
                else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
            ).apply {
                val r = dp(24).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), strokeCol)
            }
            setPadding(dp(16), dp(12), dp(16), dp(20))
        }
        sheet.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(accent) }
        })
        sheet.addView(TextView(activity).apply { text = packName; setTextColor(textP); textSize = 18f; setTypeface(null, Typeface.BOLD) })
        sheet.addView(TextView(activity).apply {
            text = "${arr.length()} stickers • by $author"
            setTextColor(textS); textSize = 11.8f; setPadding(0, dp(3), 0, dp(12))
        })

        val gCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val sc = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(260)).apply { bottomMargin = dp(12) }
            addView(gCol)
        }
        val cols = 4
        var r = 0
        while (r < arr.length()) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
            }
            for (c in 0 until cols) {
                val idx = r + c
                if (idx < arr.length()) {
                    val o = arr.optJSONObject(idx)
                    val lp = o?.optString("localPath", "").orEmpty()
                    val h = o?.optString("hash", "").orEmpty()
                    val u = o?.optString("url", "").orEmpty()
                    val em = o?.optString("emoji", "").orEmpty()
                    val localF = lp.takeIf { it.isNotBlank() }?.let { java.io.File(it) }?.takeIf { it.exists() }
                        ?: if (h.isNotBlank()) findCachedStickerByHash(activity, h) else null
                    val cell = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(0, dp(76), 1f).apply { marginEnd = dp(4); marginStart = dp(4) }
                        background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(pillBg) }
                        setPadding(dp(5), dp(5), dp(5), dp(5))
                        if (localF != null && onSendSingleSticker != null) {
                            setOnClickListener { pDlg.dismiss(); onSendSingleSticker(localF) }
                        }
                    }
                    val iv = ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                    }
                    val srcAny: Any? = localF ?: u.takeIf { it.startsWith("http") }
                    if (srcAny != null) try { Glide.with(activity).load(srcAny).override(150, 150).fitCenter().into(iv) } catch (_: Throwable) {}
                    cell.addView(iv)
                    if (em.isNotBlank()) {
                        cell.addView(TextView(activity).apply {
                            text = em.take(4); textSize = 10.5f
                            background = GradientDrawable().apply { cornerRadius = dp(7).toFloat(); setColor(Color.parseColor("#B8080D18")) }
                            setPadding(dp(4), dp(1), dp(4), dp(1))
                            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END)
                        })
                    }
                    row.addView(cell)
                } else {
                    row.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(76), 1f) })
                }
            }
            gCol.addView(row)
            r += cols
        }
        sheet.addView(sc)

        val btnAddAll = TextView(activity).apply {
            text = if (alreadyAdded) "Pack Added ✓ (Update / Re-Sync)" else "Add ${arr.length()} Stickers to My Packs"
            gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13.8f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, if (alreadyAdded) intArrayOf(green, Color.parseColor("#059669")) else intArrayOf(Color.parseColor("#3B82F6"), accent)).apply {
                cornerRadius = dp(16).toFloat()
            }
            setPadding(dp(14), dp(13), dp(14), dp(13))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        btnAddAll.setOnClickListener {
            btnAddAll.isEnabled = false
            btnAddAll.text = "Adding Pack..."
            installSharedStickerPackAsync(activity, friendUid, msg) { installed ->
                if (installed != null) {
                    Toast.makeText(activity, "Added '${installed.name}' (${installed.items.size} stickers)!", Toast.LENGTH_SHORT).show()
                    pDlg.dismiss()
                    onPackInstalled?.invoke(installed)
                } else {
                    btnAddAll.isEnabled = true
                    btnAddAll.text = "Retry Add Pack"
                    Toast.makeText(activity, "Could not download pack stickers", Toast.LENGTH_SHORT).show()
                }
            }
        }
        sheet.addView(btnAddAll)
        pDlg.setContentView(sheet)
        pDlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.58f)
        }
        pDlg.show()
    }

    // ================= SMART AUTO-CROP + SOLID-BG REMOVAL + VIDEO-TO-ANIMATED-STICKER ENGINE =================

    internal fun hasUniformSolidBorder(src: Bitmap): Boolean {
        val w = src.width
        val h = src.height
        if (w < 24 || h < 24) return false
        val pts = arrayOf(
            src.getPixel(1, 1),
            src.getPixel(w - 2, 1),
            src.getPixel(1, h - 2),
            src.getPixel(w - 2, h - 2),
            src.getPixel(w / 2, 1),
            src.getPixel(w / 2, h - 2),
            src.getPixel(1, h / 2),
            src.getPixel(w - 2, h / 2)
        )
        val ref = pts[0]
        val ra = (ref ushr 24) and 0xFF
        if (ra < 40) return false
        val rr = (ref ushr 16) and 0xFF
        val rg = (ref ushr 8) and 0xFF
        val rb = ref and 0xFF
        var matches = 0
        for (c in pts) {
            val a = (c ushr 24) and 0xFF
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            if (a >= 210 && kotlin.math.abs(r - rr) <= 28 && kotlin.math.abs(g - rg) <= 28 && kotlin.math.abs(b - rb) <= 28) {
                matches++
            }
        }
        return matches >= 7
    }

    /**
     * Auto-crops empty/solid margins (like white sticker sheets) and optionally removes the solid
     * outer background via edge-BFS flood fill + 1px anti-alias feathering, centering the subject
     * cleanly into a strict 1:1 512x512 square so EVERY sticker is the EXACT SAME visual size!
     */
    internal fun autoCropAndCleanStickerBitmap(src: Bitmap, removeSolidBg: Boolean, autoTrim: Boolean): Bitmap {
        if (!removeSolidBg && !autoTrim) return src
        val w = src.width
        val h = src.height
        if (w < 24 || h < 24) return src
        return try {
            val n = w * h
            val pixels = IntArray(n)
            src.getPixels(pixels, 0, w, 0, 0, w, h)

            val ref = pixels[0]
            val refA = (ref ushr 24) and 0xFF
            val hasAlphaBg = refA < 30
            val solidBorder = !hasAlphaBg && hasUniformSolidBorder(src)
            val refR = (ref ushr 16) and 0xFF
            val refG = (ref ushr 8) and 0xFF
            val refB = ref and 0xFF

            val bg = BooleanArray(n)
            if (hasAlphaBg || solidBorder) {
                val queue = IntArray(n)
                var head = 0
                var tail = 0
                fun isBgPix(c: Int): Boolean {
                    val a = (c ushr 24) and 0xFF
                    if (a < 28) return true
                    if (!solidBorder) return false
                    val r = (c ushr 16) and 0xFF
                    val g = (c ushr 8) and 0xFF
                    val b = c and 0xFF
                    return kotlin.math.abs(r - refR) <= 34 && kotlin.math.abs(g - refG) <= 34 && kotlin.math.abs(b - refB) <= 34
                }
                for (x in 0 until w) {
                    if (!bg[x] && isBgPix(pixels[x])) { bg[x] = true; queue[tail++] = x }
                    val bot = (h - 1) * w + x
                    if (!bg[bot] && isBgPix(pixels[bot])) { bg[bot] = true; queue[tail++] = bot }
                }
                for (y in 0 until h) {
                    val l = y * w
                    if (!bg[l] && isBgPix(pixels[l])) { bg[l] = true; queue[tail++] = l }
                    val r = y * w + (w - 1)
                    if (!bg[r] && isBgPix(pixels[r])) { bg[r] = true; queue[tail++] = r }
                }
                while (head < tail) {
                    val idx = queue[head++]
                    val cx = idx % w
                    val cy = idx / w
                    if (cx > 0) { val ni = idx - 1; if (!bg[ni] && isBgPix(pixels[ni])) { bg[ni] = true; queue[tail++] = ni } }
                    if (cx + 1 < w) { val ni = idx + 1; if (!bg[ni] && isBgPix(pixels[ni])) { bg[ni] = true; queue[tail++] = ni } }
                    if (cy > 0) { val ni = idx - w; if (!bg[ni] && isBgPix(pixels[ni])) { bg[ni] = true; queue[tail++] = ni } }
                    if (cy + 1 < h) { val ni = idx + w; if (!bg[ni] && isBgPix(pixels[ni])) { bg[ni] = true; queue[tail++] = ni } }
                }
                if (removeSolidBg && solidBorder) {
                    for (i in 0 until n) if (bg[i]) pixels[i] = 0
                    // Smooth 1px anti-alias feather on outer silhouette edge
                    for (y in 1 until h - 1) {
                        val rowOff = y * w
                        for (x in 1 until w - 1) {
                            val i = rowOff + x
                            if (!bg[i] && (bg[i - 1] || bg[i + 1] || bg[i - w] || bg[i + w])) {
                                val c = pixels[i]
                                val a = (c ushr 24) and 0xFF
                                val r = (c ushr 16) and 0xFF
                                val g = (c ushr 8) and 0xFF
                                val b = c and 0xFF
                                val dist = maxOf(kotlin.math.abs(r - refR), maxOf(kotlin.math.abs(g - refG), kotlin.math.abs(b - refB)))
                                if (dist < 64) {
                                    val na = ((a * dist) / 64).coerceIn(0, 255)
                                    pixels[i] = (na shl 24) or (c and 0x00FFFFFF)
                                }
                            }
                        }
                    }
                }
            }

            // Compute tight subject bounding box
            var minX = w; var minY = h; var maxX = -1; var maxY = -1
            if (autoTrim && (hasAlphaBg || solidBorder)) {
                for (y in 0 until h) {
                    val rowOff = y * w
                    for (x in 0 until w) {
                        val i = rowOff + x
                        if (!bg[i] && ((pixels[i] ushr 24) and 0xFF) > 20) {
                            if (x < minX) minX = x
                            if (x > maxX) maxX = x
                            if (y < minY) minY = y
                            if (y > maxY) maxY = y
                        }
                    }
                }
            }
            if (maxX <= minX || maxY <= minY) {
                minX = 0; minY = 0; maxX = w - 1; maxY = h - 1
            }

            val cleaned = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            cleaned.setPixels(pixels, 0, w, 0, 0, w, h)

            val cw = (maxX - minX + 1).coerceAtLeast(1)
            val ch = (maxY - minY + 1).coerceAtLeast(1)
            val outSide = 512
            val outBmp = Bitmap.createBitmap(outSide, outSide, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outBmp)
            if (!removeSolidBg && solidBorder) {
                canvas.drawColor(Color.rgb(refR, refG, refB))
            }
            val innerMax = outSide * 0.92f
            val scale = minOf(innerMax / cw.toFloat(), innerMax / ch.toFloat())
            val drawW = cw * scale
            val drawH = ch * scale
            val dstL = (outSide - drawW) / 2f
            val dstT = (outSide - drawH) / 2f
            canvas.drawBitmap(
                cleaned,
                android.graphics.Rect(minX, minY, maxX + 1, maxY + 1),
                RectF(dstL, dstT, dstL + drawW, dstT + drawH),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
            cleaned.recycle()
            outBmp
        } catch (_: Throwable) {
            src
        }
    }

    /**
     * Locally trims a video to [startMs .. startMs + durMs] AND strips audio completely (100% silent!)
     * using Android's native MediaExtractor + MediaMuxer (zero external binaries, <0.4s execution!).
     */
    internal fun trimVideoSilentToMp4(
        ctx: Context,
        srcFile: java.io.File,
        startMs: Long,
        durMs: Long,
        outFile: java.io.File
    ): Boolean {
        val extractor = android.media.MediaExtractor()
        var muxer: android.media.MediaMuxer? = null
        return try {
            extractor.setDataSource(srcFile.absolutePath)
            var videoTrackIndex = -1
            var videoFormat: android.media.MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(android.media.MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/")) {
                    videoTrackIndex = i
                    videoFormat = fmt
                    break
                }
            }
            if (videoTrackIndex < 0 || videoFormat == null) return false
            extractor.selectTrack(videoTrackIndex)

            val startUs = (startMs.coerceAtLeast(0L)) * 1000L
            val endUs = startUs + (durMs.coerceIn(1000L, 6500L)) * 1000L
            extractor.seekTo(startUs, android.media.MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            if (outFile.exists()) outFile.delete()
            muxer = android.media.MediaMuxer(outFile.absolutePath, android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            try {
                val mmr = android.media.MediaMetadataRetriever()
                mmr.setDataSource(srcFile.absolutePath)
                val rot = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                mmr.release()
                if (rot in setOf(0, 90, 180, 270)) muxer.setOrientationHint(rot)
            } catch (_: Throwable) {}

            val dstTrack = muxer.addTrack(videoFormat)
            muxer.start()

            val maxBuf = try { videoFormat.getInteger(android.media.MediaFormat.KEY_MAX_INPUT_SIZE) } catch (_: Throwable) { 512 * 1024 }
            val buf = java.nio.ByteBuffer.allocate(maxBuf.coerceIn(128 * 1024, 2 * 1024 * 1024))
            val info = android.media.MediaCodec.BufferInfo()
            var baseUs = -1L
            var framesWritten = 0
            while (true) {
                info.offset = 0
                info.size = extractor.readSampleData(buf, 0)
                if (info.size < 0) break
                val st = extractor.sampleTime
                if (baseUs < 0L) baseUs = st
                if (st > endUs && framesWritten >= 10) break
                info.presentationTimeUs = (st - baseUs).coerceAtLeast(0L)
                info.flags = if ((extractor.sampleFlags and android.media.MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    android.media.MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                muxer.writeSampleData(dstTrack, buf, info)
                framesWritten++
                extractor.advance()
            }
            muxer.stop()
            muxer.release()
            muxer = null
            outFile.exists() && outFile.length() > 1024L && framesWritten >= 5
        } catch (_: Throwable) {
            try { muxer?.release() } catch (_: Throwable) {}
            try { outFile.delete() } catch (_: Throwable) {}
            false
        } finally {
            try { extractor.release() } catch (_: Throwable) {}
        }
    }

    @SuppressLint("SetTextI18n")
    internal fun openVideoStickerCreatorDialog(
        activity: Activity,
        sourceFileOrUri: Any,
        defaultPackId: String = "",
        onSavedAndMaybeSend: (java.io.File, Boolean) -> Unit
    ) {
        val app = activity.applicationContext
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        // Step 1: Copy source video to temp cache file so VideoView + MediaExtractor work cleanly on all URIs
        val progressDlg = Dialog(activity)
        progressDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val loadCard = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(Color.parseColor("#FA121826")); setStroke(dp(1), Color.parseColor("#33FFFFFF")) }
            setPadding(dp(18), dp(16), dp(20), dp(16))
            addView(ProgressBar(activity).apply { layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply { marginEnd = dp(12) } })
            addView(TextView(activity).apply { text = "Loading video..."; setTextColor(Color.WHITE); textSize = 13.8f; setTypeface(null, Typeface.BOLD) })
        }
        progressDlg.setContentView(loadCard)
        progressDlg.setCancelable(false)
        progressDlg.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        progressDlg.show()

        ioExec.execute {
            val localSrc = java.io.File(getStickerCacheDir(app), "tmp_vsrc_${System.currentTimeMillis()}.mp4")
            var totalDurMs = 5000L
            var copiedOk = false
            try {
                when (sourceFileOrUri) {
                    is java.io.File -> {
                        if (sourceFileOrUri.length() <= CHAT_MEDIA_MAX_BYTES) {
                            sourceFileOrUri.copyTo(localSrc, overwrite = true)
                            copiedOk = localSrc.exists() && localSrc.length() > 1024L
                        }
                    }
                    is Uri -> {
                        app.contentResolver.openInputStream(sourceFileOrUri)?.use { ins ->
                            java.io.BufferedOutputStream(java.io.FileOutputStream(localSrc), 64 * 1024).use { bos ->
                                val buf = ByteArray(64 * 1024)
                                var tot = 0L
                                while (true) {
                                    val r = ins.read(buf)
                                    if (r <= 0) break
                                    tot += r
                                    if (tot > CHAT_MEDIA_MAX_BYTES) break
                                    bos.write(buf, 0, r)
                                }
                                copiedOk = tot in 1024L..CHAT_MEDIA_MAX_BYTES
                            }
                        }
                    }
                }
                if (copiedOk) {
                    val mmr = android.media.MediaMetadataRetriever()
                    mmr.setDataSource(localSrc.absolutePath)
                    totalDurMs = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.coerceAtLeast(1000L) ?: 5000L
                    mmr.release()
                }
            } catch (_: Throwable) {}

            mainHandler.post {
                try { progressDlg.dismiss() } catch (_: Throwable) {}
                if (!copiedOk || activity.isFinishing || activity.isDestroyed) {
                    try { localSrc.delete() } catch (_: Throwable) {}
                    Toast.makeText(activity, "Video must be under 50 MB and valid MP4/video", Toast.LENGTH_LONG).show()
                    return@post
                }

                var clipDurSec = minOf(4, ((totalDurMs / 1000L).toInt()).coerceIn(2, 6))
                var clipStartMs = 0L
                var sizeTier = "BALANCED" // ULTRA (~35KB) | BALANCED (~55KB) | CRISP (~85KB)
                val allPacksInit = getAllStickerPacks(app)
                val lastSavedVidPack = getLastTargetStickerPackId(app).takeIf { id -> allPacksInit.any { it.id == id } }
                var selectedPackId = defaultPackId.ifBlank { lastSavedVidPack ?: allPacksInit.firstOrNull()?.id ?: "pack_default" }
                var isExporting = false
                var previewPlayer: MediaPlayer? = null
                var previewSurface: android.view.Surface? = null
                var previewPrepared = false

                val vDlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                val root = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundColor(Color.parseColor("#FF080A10"))
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    setPadding(dp(14), dp(34), dp(14), dp(16))
                }

                // Top Header
                val topR = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                }
                topR.addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#24FFFFFF")) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                        setImageDrawable(FzGlyph("close", Color.WHITE))
                    })
                    setOnClickListener { if (!isExporting) vDlg.dismiss() }
                })
                topR.addView(TextView(activity).apply {
                    text = "Video to Animated Sticker"
                    setTextColor(Color.WHITE); textSize = 15.8f; setTypeface(null, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                topR.addView(TextView(activity).apply {
                    text = "Silent • 1:1 Square"
                    setTextColor(Color.parseColor("#34D399")); textSize = 10.4f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#2210B981")) }
                    setPadding(dp(9), dp(4), dp(9), dp(4))
                })
                root.addView(topR)

                // TRUE Real-Time 1:1 Center-Crop Square Muted Looping Preview (TextureView + Matrix, ZERO black bars!)
                val previewSize = (activity.resources.displayMetrics.widthPixels * 0.64f).toInt().coerceIn(dp(208), dp(276))
                val previewBox = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(previewSize, previewSize).apply {
                        gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(4); bottomMargin = dp(10)
                    }
                    background = GradientDrawable().apply {
                        cornerRadius = dp(22).toFloat(); setColor(Color.parseColor("#111622"))
                        setStroke(dp(2), Color.parseColor("#6638BDF8"))
                    }
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(22).toFloat()) }
                    }
                    clipToOutline = true
                }
                val texturePreview = android.view.TextureView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                }
                fun applySquareCenterCropTransform(tv: android.view.TextureView, videoW: Int, videoH: Int) {
                    val viewW = tv.width.toFloat().coerceAtLeast(1f)
                    val viewH = tv.height.toFloat().coerceAtLeast(1f)
                    if (videoW <= 0 || videoH <= 0) return
                    val videoRatio = videoW.toFloat() / videoH.toFloat()
                    val viewRatio = viewW / viewH
                    var scaleX = 1f
                    var scaleY = 1f
                    if (videoRatio > viewRatio) {
                        scaleX = videoRatio / viewRatio
                    } else {
                        scaleY = viewRatio / videoRatio
                    }
                    val mat = android.graphics.Matrix()
                    mat.setScale(scaleX, scaleY, viewW * 0.5f, viewH * 0.5f)
                    tv.setTransform(mat)
                }
                fun seekPreviewSafe(ms: Long) {
                    val mp = previewPlayer ?: return
                    if (!previewPrepared) return
                    try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            mp.seekTo(ms, MediaPlayer.SEEK_CLOSEST)
                        } else {
                            mp.seekTo(ms.toInt())
                        }
                    } catch (_: Throwable) {
                        try { mp.seekTo(ms.toInt()) } catch (_: Throwable) {}
                    }
                }
                texturePreview.surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, width: Int, height: Int) {
                        try {
                            previewPlayer?.release()
                            previewSurface?.release()
                        } catch (_: Throwable) {}
                        try {
                            val surf = android.view.Surface(st)
                            previewSurface = surf
                            val mp = MediaPlayer().apply {
                                setDataSource(localSrc.absolutePath)
                                setSurface(surf)
                                setVolume(0f, 0f)
                                isLooping = true
                                setOnVideoSizeChangedListener { _, vw, vh ->
                                    applySquareCenterCropTransform(texturePreview, vw, vh)
                                }
                                setOnPreparedListener { p ->
                                    previewPrepared = true
                                    applySquareCenterCropTransform(texturePreview, p.videoWidth, p.videoHeight)
                                    seekPreviewSafe(clipStartMs)
                                    p.start()
                                }
                                prepareAsync()
                            }
                            previewPlayer = mp
                        } catch (_: Throwable) {}
                    }
                    override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, width: Int, height: Int) {
                        previewPlayer?.let { p ->
                            if (previewPrepared) applySquareCenterCropTransform(texturePreview, p.videoWidth, p.videoHeight)
                        }
                    }
                    override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean {
                        previewPrepared = false
                        try { previewPlayer?.stop() } catch (_: Throwable) {}
                        try { previewPlayer?.release() } catch (_: Throwable) {}
                        previewPlayer = null
                        try { previewSurface?.release() } catch (_: Throwable) {}
                        previewSurface = null
                        return true
                    }
                    override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) {}
                }
                previewBox.addView(texturePreview)

                // Subtle 1:1 Square Crop Corner Pill so user sees real square sticker framing
                previewBox.addView(TextView(activity).apply {
                    text = "1:1 LIVE"
                    setTextColor(Color.WHITE); textSize = 9.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
                    background = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat(); setColor(Color.parseColor("#99080B14"))
                        setStroke(dp(1), Color.parseColor("#44FFFFFF"))
                    }
                    setPadding(dp(7), dp(3), dp(7), dp(3))
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
                        topMargin = dp(8); marginEnd = dp(8)
                    }
                })

                val busyOverlay = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    visibility = View.GONE
                    setBackgroundColor(Color.parseColor("#DC080B14"))
                    setPadding(dp(16), dp(16), dp(16), dp(16))
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                }
                busyOverlay.addView(ProgressBar(activity).apply { layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { bottomMargin = dp(10) } })
                val tvBusyMsg = TextView(activity).apply {
                    text = "Encoding animated sticker..."
                    setTextColor(Color.WHITE); textSize = 12.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                }
                busyOverlay.addView(tvBusyMsg)
                previewBox.addView(busyOverlay)
                root.addView(previewBox)

                // Loop watcher so preview strictly loops [clipStartMs .. clipStartMs + clipDurSec*1000]
                val loopTask = object : Runnable {
                    override fun run() {
                        if (!vDlg.isShowing) return
                        try {
                            val mp = previewPlayer
                            val endMs = (clipStartMs + clipDurSec * 1000L).coerceAtMost(totalDurMs)
                            if (mp != null && previewPrepared && mp.isPlaying && mp.currentPosition >= endMs - 70) {
                                seekPreviewSafe(clipStartMs)
                            }
                        } catch (_: Throwable) {}
                        mainHandler.postDelayed(this, 100L)
                    }
                }
                mainHandler.postDelayed(loopTask, 180L)

                val tvClipWindow = TextView(activity).apply {
                    setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.4f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                    setPadding(0, 0, 0, dp(4))
                }
                fun updateClipLabel() {
                    val maxStart = (totalDurMs - clipDurSec * 1000L).coerceAtLeast(0L)
                    clipStartMs = clipStartMs.coerceIn(0L, maxStart)
                    val sSec = clipStartMs / 1000.0
                    val eSec = minOf(totalDurMs, clipStartMs + clipDurSec * 1000L) / 1000.0
                    tvClipWindow.text = String.format(Locale.ENGLISH, "Clip: %.1fs - %.1fs  (%ds • Audio Removed)", sSec, eSec, clipDurSec)
                }
                root.addView(tvClipWindow)

                val seekStart = android.widget.SeekBar(activity).apply {
                    max = 1000
                    progress = 0
                    visibility = if (totalDurMs > 2200L) View.VISIBLE else View.GONE
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                    setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(sb: android.widget.SeekBar?, p: Int, fromUser: Boolean) {
                            val maxStart = (totalDurMs - clipDurSec * 1000L).coerceAtLeast(0L)
                            clipStartMs = (maxStart * p) / 1000L
                            updateClipLabel()
                            if (fromUser) seekPreviewSafe(clipStartMs)
                        }
                        override fun onStartTrackingTouch(sb: android.widget.SeekBar?) {}
                        override fun onStopTrackingTouch(sb: android.widget.SeekBar?) {}
                    })
                }
                updateClipLabel()
                root.addView(seekStart)

                // Duration Chips (2s / 3s / 4s / 5s / 6s) + Target Size Chips (~35KB / ~55KB / ~85KB)
                val durRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
                }
                val durBtns = LinkedHashMap<Int, TextView>()
                fun styleDurBtns() {
                    for ((sec, tv) in durBtns) {
                        val sel = sec == clipDurSec
                        tv.setTextColor(if (sel) Color.WHITE else Color.parseColor("#CBD5E1"))
                        tv.background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(if (sel) Color.parseColor("#2563EB") else Color.parseColor("#1E2638")) }
                    }
                }
                for (sec in listOf(2, 3, 4, 5, 6)) {
                    val tv = TextView(activity).apply {
                        text = "${sec}s"; textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                        setPadding(dp(11), dp(6), dp(11), dp(6))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                        setOnClickListener {
                            clipDurSec = sec
                            styleDurBtns()
                            updateClipLabel()
                            seekPreviewSafe(clipStartMs)
                        }
                    }
                    durBtns[sec] = tv; durRow.addView(tv)
                }
                styleDurBtns()
                root.addView(durRow)

                val szRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(9) }
                }
                val szBtns = LinkedHashMap<String, TextView>()
                fun styleSzBtns() {
                    for ((k, tv) in szBtns) {
                        val sel = k == sizeTier
                        tv.setTextColor(if (sel) Color.WHITE else Color.parseColor("#CBD5E1"))
                        tv.background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(if (sel) Color.parseColor("#10B981") else Color.parseColor("#1E2638")) }
                    }
                }
                for ((k, lbl) in listOf("ULTRA" to "Lite ~35 KB", "BALANCED" to "Smart ~55 KB", "CRISP" to "HD ~85 KB")) {
                    val tv = TextView(activity).apply {
                        text = lbl; textSize = 11.2f; setTypeface(null, Typeface.BOLD)
                        setPadding(dp(11), dp(6), dp(11), dp(6))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                        setOnClickListener { sizeTier = k; styleSzBtns() }
                    }
                    szBtns[k] = tv; szRow.addView(tv)
                }
                styleSzBtns()
                root.addView(szRow)

                // Emoji Tag + Quick Emojis
                val etEmojiTag = EditText(activity).apply {
                    hint = "Optional emoji tag (😂 🔥 ❤️)"
                    setHintTextColor(Color.parseColor("#94A3B8")); setTextColor(Color.WHITE); textSize = 13.5f; setSingleLine(true)
                    background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#161D2E")); setStroke(dp(1), Color.parseColor("#4438BDF8")) }
                    setPadding(dp(12), dp(9), dp(12), dp(9))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                }
                root.addView(etEmojiTag)

                val packStripRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                fun rebuildPackPills() {
                    packStripRow.removeAllViews()
                    packStripRow.addView(TextView(activity).apply {
                        text = "+ New Pack"; setTextColor(Color.WHITE); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#10B981")) }
                        setPadding(dp(11), dp(7), dp(11), dp(7))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                        setOnClickListener {
                            openCreateStickerPackDialog(activity, lightMode = false) { created ->
                                selectedPackId = created.id
                                rebuildPackPills()
                            }
                        }
                    })
                    for (p in getAllStickerPacks(app)) {
                        val sel = p.id == selectedPackId
                        packStripRow.addView(TextView(activity).apply {
                            text = "${p.name} (${p.items.size})"; setTextColor(if (sel) Color.WHITE else Color.parseColor("#CBD5E1"))
                            textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                            background = GradientDrawable().apply {
                                cornerRadius = dp(12).toFloat()
                                setColor(if (sel) Color.parseColor("#2563EB") else Color.parseColor("#1B2336"))
                                if (sel) setStroke(dp(1), Color.parseColor("#93C5FD"))
                            }
                            setPadding(dp(11), dp(7), dp(11), dp(7))
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                            setOnClickListener { selectedPackId = p.id; setLastTargetStickerPackId(app, p.id); rebuildPackPills() }
                        })
                    }
                }
                rebuildPackPills()
                root.addView(HorizontalScrollView(activity).apply {
                    isHorizontalScrollBarEnabled = false
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                    addView(packStripRow)
                })

                root.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(1, 0, 1f) })

                fun exportAnimatedVideoSticker(sendNow: Boolean) {
                    if (isExporting) return
                    isExporting = true
                    busyOverlay.visibility = View.VISIBLE
                    tvBusyMsg.text = "1/2 Extracting ${clipDurSec}s frames on-device..."
                    val chosenEmoji = etEmojiTag.text.toString().trim()

                    stickerDecodeExec.execute {
                        val outAnimFile = java.io.File(getStickerCacheDir(app), "tmp_astk_${System.currentTimeMillis()}.gif")
                        try {
                            val sidePx = when (sizeTier) {
                                "ULTRA" -> 176
                                "CRISP" -> 244
                                else -> 208
                            }
                            val fps = when (sizeTier) {
                                "ULTRA" -> 8
                                "CRISP" -> 11
                                else -> 9
                            }
                            val ok = encodeVideoClipToAnimatedGifFile(
                                srcVideoFile = localSrc,
                                startMs = clipStartMs,
                                durationMs = clipDurSec * 1000L,
                                outFile = outAnimFile,
                                sizePx = sidePx,
                                fps = fps
                            ) { pct ->
                                mainHandler.post { tvBusyMsg.text = "1/2 Encoding animated sticker ($pct%)..." }
                            }
                            if (!ok || !outAnimFile.exists() || outAnimFile.length() <= 600L) {
                                throw RuntimeException("Could not decode video frames")
                            }

                            mainHandler.post { tvBusyMsg.text = "2/2 Saving (${formatMediaSizeShort(outAnimFile.length())}) to pack..." }
                            val added = addStickerFileToPack(app, selectedPackId, outAnimFile, emojiTag = chosenEmoji, cloudUrl = "", syncCloud = true)
                            val finalFile = added?.filePath?.let { java.io.File(it) } ?: outAnimFile
                            val finalKb = formatMediaSizeShort(finalFile.length())
                            try { if (outAnimFile.absolutePath != finalFile.absolutePath) outAnimFile.delete() } catch (_: Throwable) {}

                            mainHandler.post {
                                isExporting = false
                                try { vDlg.dismiss() } catch (_: Throwable) {}
                                Toast.makeText(activity, "Animated sticker ready ($finalKb • Silent)!", Toast.LENGTH_SHORT).show()
                                onSavedAndMaybeSend(finalFile, sendNow)
                            }
                        } catch (e: Throwable) {
                            mainHandler.post {
                                isExporting = false
                                busyOverlay.visibility = View.GONE
                                Toast.makeText(activity, "Video sticker failed: ${e.message ?: "Unsupported video"}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }

                val actRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                actRow.addView(TextView(activity).apply {
                    text = "Save to Pack"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13.8f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(Color.parseColor("#1E293B")); setStroke(dp(1), Color.parseColor("#33FFFFFF")) }
                    setPadding(dp(12), dp(13), dp(12), dp(13))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(9) }
                    setOnClickListener { exportAnimatedVideoSticker(false) }
                })
                actRow.addView(TextView(activity).apply {
                    text = "Save & Send"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13.8f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#3B82F6"), Color.parseColor("#2563EB"))).apply {
                        cornerRadius = dp(16).toFloat()
                    }
                    setPadding(dp(12), dp(13), dp(12), dp(13))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.25f)
                    setOnClickListener { exportAnimatedVideoSticker(true) }
                })
                root.addView(actRow)

                vDlg.setOnDismissListener {
                    mainHandler.removeCallbacks(loopTask)
                    previewPrepared = false
                    try { previewPlayer?.stop() } catch (_: Throwable) {}
                    try { previewPlayer?.release() } catch (_: Throwable) {}
                    previewPlayer = null
                    try { previewSurface?.release() } catch (_: Throwable) {}
                    previewSurface = null
                    ioExec.execute { try { localSrc.delete() } catch (_: Throwable) {} }
                }
                vDlg.setContentView(root)
                vDlg.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                vDlg.show()
            }
        }
    }

    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    internal fun openStickerCreatorDialog(
        activity: Activity,
        sourceFileOrUri: Any,
        defaultPackId: String = "",
        onSavedAndMaybeSend: (java.io.File, Boolean) -> Unit
    ) {
        val app = activity.applicationContext
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        val isVideoInput = when (sourceFileOrUri) {
            is java.io.File -> sourceFileOrUri.name.lowercase(Locale.ENGLISH).let { it.endsWith(".mp4") || it.endsWith(".mkv") || it.endsWith(".mov") || it.endsWith(".webm") || it.endsWith(".3gp") }
            is Uri -> (app.contentResolver.getType(sourceFileOrUri)?.startsWith("video/", true) == true) ||
                queryUriMeta(app, sourceFileOrUri).first.lowercase(Locale.ENGLISH).let { it.endsWith(".mp4") || it.endsWith(".mkv") || it.endsWith(".mov") || it.endsWith(".webm") || it.endsWith(".3gp") }
            else -> false
        }
        if (isVideoInput) {
            openVideoStickerCreatorDialog(activity, sourceFileOrUri, defaultPackId, onSavedAndMaybeSend)
            return
        }
        val isGifInput = when (sourceFileOrUri) {
            is java.io.File -> sourceFileOrUri.name.endsWith(".gif", true)
            is Uri -> (app.contentResolver.getType(sourceFileOrUri)?.contains("gif", true) == true) ||
                queryUriMeta(app, sourceFileOrUri).first.endsWith(".gif", true)
            else -> false
        }
        if (isGifInput) {
            ioExec.execute {
                val tmpGif = java.io.File(getStickerCacheDir(app), "tmp_gif_${System.currentTimeMillis()}.gif")
                var ok = false
                try {
                    when (sourceFileOrUri) {
                        is java.io.File -> { sourceFileOrUri.copyTo(tmpGif, overwrite = true); ok = tmpGif.length() in 100L..(3L * 1024L * 1024L) }
                        is Uri -> {
                            app.contentResolver.openInputStream(sourceFileOrUri)?.use { ins ->
                                java.io.FileOutputStream(tmpGif).use { ins.copyTo(it) }
                            }
                            ok = tmpGif.exists() && tmpGif.length() in 100L..(3L * 1024L * 1024L)
                        }
                    }
                } catch (_: Throwable) {}
                if (!ok) {
                    try { tmpGif.delete() } catch (_: Throwable) {}
                    mainHandler.post { Toast.makeText(activity, "GIF sticker must be under 3 MB", Toast.LENGTH_SHORT).show() }
                    return@execute
                }
                val (cachedGif, _) = cacheStickerFileByHash(app, tmpGif)
                try { if (tmpGif.absolutePath != cachedGif.absolutePath) tmpGif.delete() } catch (_: Throwable) {}
                mainHandler.post {
                    if (defaultPackId.isNotBlank()) {
                        addStickerFileToPack(app, defaultPackId, cachedGif)
                        Toast.makeText(activity, "Animated GIF sticker added to pack!", Toast.LENGTH_SHORT).show()
                        onSavedAndMaybeSend(cachedGif, true)
                    } else {
                        openPickPackForStickerDialog(activity, cachedGif, initialEmoji = "", lightMode = isChatLightTheme(activity)) { _, _ ->
                            onSavedAndMaybeSend(cachedGif, true)
                        }
                    }
                }
            }
            return
        }

        val srcBmp: Bitmap = try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            when (sourceFileOrUri) {
                is java.io.File -> BitmapFactory.decodeFile(sourceFileOrUri.absolutePath, bounds)
                is Uri -> app.contentResolver.openInputStream(sourceFileOrUri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                else -> null
            }
            var sample = 1
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxSide / sample > 1400) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            when (sourceFileOrUri) {
                is java.io.File -> BitmapFactory.decodeFile(sourceFileOrUri.absolutePath, opts)
                is Uri -> app.contentResolver.openInputStream(sourceFileOrUri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                else -> null
            }
        } catch (_: Throwable) { null } ?: run {
            Toast.makeText(activity, "Could not load photo for sticker", Toast.LENGTH_SHORT).show()
            return
        }

        val detectedSolidBg = hasUniformSolidBorder(srcBmp)
        var autoTrimBg = detectedSolidBg
        var removeSolidBg = detectedSolidBg
        var workingSrcBmp: Bitmap = if (detectedSolidBg) autoCropAndCleanStickerBitmap(srcBmp, removeSolidBg = true, autoTrim = true) else srcBmp
        fun rebuildWorkingSrc() {
            val prev = workingSrcBmp
            workingSrcBmp = if (autoTrimBg || removeSolidBg) {
                autoCropAndCleanStickerBitmap(srcBmp, removeSolidBg = removeSolidBg, autoTrim = autoTrimBg)
            } else srcBmp
            if (prev !== srcBmp && prev !== workingSrcBmp) {
                try { prev.recycle() } catch (_: Throwable) {}
            }
        }
        var cropShape = "SQUARE"
        var whiteBorder = false
        var stickerText = ""
        var userScale = 1f
        var userPanX = 0f
        var userPanY = 0f
        var textX = 256f
        var textY = 442f
        var textScale = 1.0f
        var isDraggingText = false
        val textBounds512 = RectF()
        val allPacksInit = getAllStickerPacks(app)
        val rememberedPackId = getLastTargetStickerPackId(app).takeIf { id -> allPacksInit.any { it.id == id } }
        var selectedPackId = defaultPackId.ifBlank { rememberedPackId ?: allPacksInit.firstOrNull()?.id ?: "pack_default" }
        val iosEmojiTf = getIosEmojiTypeface(activity) ?: Typeface.DEFAULT

        val sDlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FF070A12"), Color.parseColor("#FF0B101D"), Color.parseColor("#FF070A11"))
            )
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setPadding(0, dp(32), 0, 0)
        }

        val topR = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(4), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val btnClose = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(11) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1D2538"))
                setStroke(dp(1), Color.parseColor("#2EFFFFFF"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                setImageDrawable(FzGlyph("close", Color.WHITE))
            })
            setOnClickListener { sDlg.dismiss() }
        }
        topR.addView(btnClose)
        val topTitleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        topTitleCol.addView(TextView(activity).apply {
            text = "Sticker Studio"
            setTextColor(Color.WHITE); textSize = 17.5f; setTypeface(null, Typeface.BOLD)
        })
        val tvEditorHintPill = TextView(activity).apply {
            text = "Pinch to zoom • Drag to frame"
            setTextColor(Color.parseColor("#93C5FD")); textSize = 11.2f
        }
        topTitleCol.addView(tvEditorHintPill)
        topR.addView(topTitleCol)

        val btnResetTransform = TextView(activity).apply {
            text = "Reset"
            setTextColor(Color.parseColor("#E2E8F0")); textSize = 11.6f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#1D2538"))
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            setPadding(dp(12), dp(7), dp(12), dp(7))
        }
        topR.addView(btnResetTransform)
        root.addView(topR)

        fun renderStickerBitmap512(previewW: Int = 512, showDragGuide: Boolean = false): Bitmap {
            val out = Bitmap.createBitmap(previewW, previewW, Bitmap.Config.ARGB_8888)
            val c = Canvas(out)
            // Uniform 2% pad whether border is ON or OFF -> EVERY sticker stays the EXACT SAME visual size!
            val pad = previewW * 0.02f
            val rect = RectF(pad, pad, previewW - pad, previewW - pad)
            val clipPath = Path().apply {
                when (cropShape) {
                    "CIRCLE" -> addOval(rect, Path.Direction.CW)
                    "SQUARE" -> addRoundRect(rect, previewW * 0.08f, previewW * 0.08f, Path.Direction.CW)
                    else -> addRoundRect(rect, previewW * 0.22f, previewW * 0.22f, Path.Direction.CW)
                }
            }
            c.save()
            c.clipPath(clipPath)
            val activeBmp = workingSrcBmp
            val baseScale = if (autoTrimBg || removeSolidBg) {
                minOf(rect.width() / activeBmp.width.toFloat(), rect.height() / activeBmp.height.toFloat())
            } else {
                maxOf(rect.width() / activeBmp.width.toFloat(), rect.height() / activeBmp.height.toFloat())
            }
            val effScale = baseScale * userScale
            val drawW = activeBmp.width * effScale
            val drawH = activeBmp.height * effScale
            val panScaleFactor = previewW / 512f
            val cx = previewW / 2f + userPanX * panScaleFactor
            val cy = previewW / 2f + userPanY * panScaleFactor
            val dstR = RectF(cx - drawW / 2f, cy - drawH / 2f, cx + drawW / 2f, cy + drawH / 2f)
            c.drawBitmap(activeBmp, null, dstR, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            c.restore()

            if (whiteBorder) {
                val rimP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = Color.WHITE
                    strokeWidth = previewW * 0.032f
                    strokeJoin = Paint.Join.ROUND
                }
                c.drawPath(clipPath, rimP)
            }
            val cleanTxt = stickerText.trim().take(28)
            if (cleanTxt.isNotEmpty()) {
                var tSize = previewW * 0.115f * textScale
                val tFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = tSize; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
                }
                val measured = tFill.measureText(cleanTxt)
                val maxAllowedW = previewW * 0.90f
                if (measured > maxAllowedW && measured > 1f) {
                    tSize *= (maxAllowedW / measured)
                    tFill.textSize = tSize
                }
                val tStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = (tSize * 0.21f).coerceAtLeast(4f); strokeJoin = Paint.Join.ROUND
                    color = Color.parseColor("#EE0B0E17"); textSize = tSize; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
                }
                val tx = textX * panScaleFactor
                val ty = textY * panScaleFactor
                val tw = tFill.measureText(cleanTxt)
                val fm = tFill.fontMetrics
                if (previewW == 512) {
                    val touchPad = 36f
                    textBounds512.set(
                        tx - tw / 2f - touchPad,
                        ty + fm.ascent - touchPad,
                        tx + tw / 2f + touchPad,
                        ty + fm.descent + touchPad
                    )
                }
                if (showDragGuide) {
                    val guideRect = RectF(tx - tw / 2f - 16f, ty + fm.ascent - 10f, tx + tw / 2f + 16f, ty + fm.descent + 10f)
                    val guideP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.parseColor("#CC38BDF8")
                        pathEffect = android.graphics.DashPathEffect(floatArrayOf(10f, 8f), 0f)
                    }
                    c.drawRoundRect(guideRect, 14f, 14f, guideP)
                }
                c.drawText(cleanTxt, tx, ty, tStroke)
                c.drawText(cleanTxt, tx, ty, tFill)
            } else if (previewW == 512) {
                textBounds512.setEmpty()
            }
            return out
        }

        val previewSize = (activity.resources.displayMetrics.widthPixels * 0.64f).toInt().coerceIn(dp(208), dp(274))
        val checkerDrawable = object : Drawable() {
            private val pLight = Paint().apply { color = Color.parseColor("#1D2538") }
            private val pDark = Paint().apply { color = Color.parseColor("#121826") }
            private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = dp(1).toFloat(); color = Color.parseColor("#3B82F6")
                alpha = 110
            }
            private val cell = dp(14)
            override fun draw(canvas: Canvas) {
                val b = bounds
                var y = b.top; var row = 0
                while (y < b.bottom) {
                    var x = b.left; var col = row % 2
                    while (x < b.right) {
                        canvas.drawRect(x.toFloat(), y.toFloat(), (x + cell).coerceAtMost(b.right).toFloat(), (y + cell).coerceAtMost(b.bottom).toFloat(), if (col % 2 == 0) pLight else pDark)
                        x += cell; col++
                    }
                    y += cell; row++
                }
                canvas.drawRoundRect(RectF(b.left + 1f, b.top + 1f, b.right - 1f, b.bottom - 1f), dp(24).toFloat(), dp(24).toFloat(), rim)
            }
            override fun setAlpha(alpha: Int) {}
            override fun setColorFilter(colorFilter: ColorFilter?) {}
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.OPAQUE
        }
        val previewBox = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(previewSize, previewSize).apply {
                gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(2); bottomMargin = dp(12)
            }
            background = checkerDrawable
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(24).toFloat()) }
            }
            clipToOutline = true
        }
        val ivPreview = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        previewBox.addView(ivPreview)
        root.addView(previewBox)

        var lastPreviewBmp: Bitmap? = null
        fun refreshPreview() {
            val next = renderStickerBitmap512(512, showDragGuide = isDraggingText)
            ivPreview.setImageBitmap(next)
            if (lastPreviewBmp != null && lastPreviewBmp !== next) {
                try { lastPreviewBmp?.recycle() } catch (_: Throwable) {}
            }
            lastPreviewBmp = next
        }

        val scaleDet = android.view.ScaleGestureDetector(activity, object : android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: android.view.ScaleGestureDetector): Boolean {
                if (isDraggingText) {
                    textScale = (textScale * detector.scaleFactor).coerceIn(0.55f, 2.2f)
                } else {
                    userScale = (userScale * detector.scaleFactor).coerceIn(0.6f, 4.0f)
                }
                refreshPreview()
                return true
            }
        })
        var pLastX = 0f; var pLastY = 0f
        previewBox.setOnTouchListener { v, ev ->
            scaleDet.onTouchEvent(ev)
            val factor = 512f / previewSize.toFloat().coerceAtLeast(1f)
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    pLastX = ev.rawX; pLastY = ev.rawY
                    val ptX = ev.x * factor
                    val ptY = ev.y * factor
                    isDraggingText = stickerText.isNotBlank() && !textBounds512.isEmpty && textBounds512.contains(ptX, ptY)
                    if (isDraggingText) {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        refreshPreview()
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!scaleDet.isInProgress) {
                        val dx = (ev.rawX - pLastX) * factor
                        val dy = (ev.rawY - pLastY) * factor
                        pLastX = ev.rawX; pLastY = ev.rawY
                        if (isDraggingText) {
                            textX = (textX + dx).coerceIn(48f, 464f)
                            textY = (textY + dy).coerceIn(64f, 488f)
                        } else {
                            userPanX = (userPanX + dx).coerceIn(-380f, 380f)
                            userPanY = (userPanY + dy).coerceIn(-380f, 380f)
                        }
                        refreshPreview()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (isDraggingText) {
                        isDraggingText = false
                        refreshPreview()
                    }
                }
            }
            true
        }

        btnResetTransform.setOnClickListener {
            userScale = 1f; userPanX = 0f; userPanY = 0f
            textX = 256f; textY = 442f; textScale = 1f
            refreshPreview()
        }

        // Frosted Obsidian Bottom Studio Dock (Smooth Scrollable + Sticky Pack Card + Clean Controls!)
        val studioDock = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#F5131A2C"), Color.parseColor("#FC0B0F1A"))
            ).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#28FFFFFF"))
            }
            setPadding(dp(14), dp(12), dp(14), dp(18))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val dockScroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val dockInner = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        dockScroll.addView(dockInner)
        studioDock.addView(dockScroll)

        // 1. Visual Target Pack Card + Horizontal Thumbnail Strip (Remembers your pack — ZERO repeated picking!)
        val packHeaderRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
        }
        val tvActivePackLabel = TextView(activity).apply {
            text = "Saving to Pack"
            setTextColor(Color.parseColor("#93C5FD")); textSize = 11.6f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnNewPackInline = TextView(activity).apply {
            text = "+ New Pack"
            setTextColor(Color.parseColor("#34D399")); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(11).toFloat()
                setColor(Color.parseColor("#2210B981"))
                setStroke(dp(1), Color.parseColor("#6610B981"))
            }
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }
        packHeaderRow.addView(tvActivePackLabel); packHeaderRow.addView(btnNewPackInline)
        dockInner.addView(packHeaderRow)

        val packStripRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val packStripScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(11) }
            addView(packStripRow)
        }
        fun rebuildPackSelectorPills() {
            packStripRow.removeAllViews()
            val packsNow = getAllStickerPacks(app)
            val activePack = packsNow.firstOrNull { it.id == selectedPackId } ?: packsNow.firstOrNull()
            if (activePack != null) {
                selectedPackId = activePack.id
                tvActivePackLabel.text = "Saving to: ${activePack.name} (${activePack.items.size})"
            }
            var activeChipView: View? = null
            for (p in packsNow) {
                val sel = p.id == selectedPackId
                val chip = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(15).toFloat()
                        setColor(if (sel) Color.parseColor("#2B3B82F6") else Color.parseColor("#182033"))
                        setStroke(dp(if (sel) 2 else 1), if (sel) Color.parseColor("#38BDF8") else Color.parseColor("#22FFFFFF"))
                    }
                    setPadding(dp(6), dp(5), dp(11), dp(5))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(7) }
                    setOnClickListener {
                        selectedPackId = p.id
                        setLastTargetStickerPackId(app, p.id)
                        rebuildPackSelectorPills()
                    }
                }
                val thumbWrap = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(7) }
                    background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(Color.parseColor("#101522")) }
                    setPadding(dp(2), dp(2), dp(2), dp(2))
                }
                val ivCov = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
                val covF = p.items.firstOrNull()?.filePath?.let { java.io.File(it) }?.takeIf { it.exists() }
                if (covF != null) loadStickerIntoImageView(activity, covF, ivCov, 96)
                else ivCov.setImageDrawable(FzGlyph("sticker_add", if (sel) Color.parseColor("#38BDF8") else Color.parseColor("#94A3B8")))
                thumbWrap.addView(ivCov)
                chip.addView(thumbWrap)
                val txtC = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                txtC.addView(TextView(activity).apply {
                    text = p.name; setTextColor(if (sel) Color.WHITE else Color.parseColor("#CBD5E1"))
                    textSize = 11.8f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                txtC.addView(TextView(activity).apply {
                    text = if (sel) "✓ Selected • ${p.items.size}" else "${p.items.size} stickers"
                    setTextColor(if (sel) Color.parseColor("#7DD3FC") else Color.parseColor("#64748B"))
                    textSize = 9.4f; setTypeface(null, if (sel) Typeface.BOLD else Typeface.NORMAL)
                })
                chip.addView(txtC)
                packStripRow.addView(chip)
                if (sel) activeChipView = chip
            }
            activeChipView?.let { targetV ->
                packStripScroll.post {
                    val tx = (targetV.left - dp(24)).coerceAtLeast(0)
                    packStripScroll.smoothScrollTo(tx, 0)
                }
            }
        }
        btnNewPackInline.setOnClickListener {
            openCreateStickerPackDialog(activity, lightMode = false) { created ->
                selectedPackId = created.id
                setLastTargetStickerPackId(app, created.id)
                rebuildPackSelectorPills()
            }
        }
        rebuildPackSelectorPills()
        dockInner.addView(packStripScroll)

        // 2. Clean Studio Tool Row: Shape Segmented Pills + Clear BG + White Outline
        val ctrlRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        val shapeBtns = LinkedHashMap<String, TextView>()
        fun styleShapeBtns() {
            for ((k, tv) in shapeBtns) {
                val sel = k == cropShape
                tv.setTextColor(if (sel) Color.WHITE else Color.parseColor("#94A3B8"))
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(if (sel) Color.parseColor("#2563EB") else Color.parseColor("#182033"))
                    if (sel) setStroke(dp(1), Color.parseColor("#7DD3FC"))
                }
            }
        }
        for ((k, lbl) in listOf("SQUARE" to "Square", "SQUIRCLE" to "Squircle", "CIRCLE" to "Circle")) {
            val tv = TextView(activity).apply {
                text = lbl; textSize = 11.6f; setTypeface(null, Typeface.BOLD)
                setPadding(dp(13), dp(8), dp(13), dp(8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                setOnClickListener { cropShape = k; styleShapeBtns(); refreshPreview() }
            }
            shapeBtns[k] = tv; ctrlRow.addView(tv)
        }
        val btnBgToggle = TextView(activity).apply {
            text = if (removeSolidBg) "✓ Clear BG" else "Keep BG"
            setTextColor(Color.WHITE); textSize = 11.6f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor(if (removeSolidBg) "#10B981" else "#182033"))
                if (removeSolidBg) setStroke(dp(1), Color.parseColor("#6EE7B7"))
            }
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
            setOnClickListener {
                removeSolidBg = !removeSolidBg
                autoTrimBg = removeSolidBg || detectedSolidBg
                text = if (removeSolidBg) "✓ Clear BG" else "Keep BG"
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.parseColor(if (removeSolidBg) "#10B981" else "#182033"))
                    if (removeSolidBg) setStroke(dp(1), Color.parseColor("#6EE7B7"))
                }
                rebuildWorkingSrc()
                refreshPreview()
            }
        }
        val btnBorderToggle = TextView(activity).apply {
            text = "Outline"
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.6f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#182033")) }
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener {
                whiteBorder = !whiteBorder
                text = if (whiteBorder) "✓ Outline" else "Outline"
                setTextColor(if (whiteBorder) Color.WHITE else Color.parseColor("#CBD5E1"))
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.parseColor(if (whiteBorder) "#8B5CF6" else "#182033"))
                    if (whiteBorder) setStroke(dp(1), Color.parseColor("#C4B5FD"))
                }
                refreshPreview()
            }
        }
        ctrlRow.addView(btnBgToggle)
        ctrlRow.addView(btnBorderToggle)
        styleShapeBtns()
        dockInner.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
            addView(ctrlRow)
        })

        // 3. Sleek Caption + Emoji Tag Row + iOS Quick Emoji Bar
        val inputRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        val etStickCap = EditText(activity).apply {
            hint = "Add text on sticker..."
            setHintTextColor(Color.parseColor("#64748B")); setTextColor(Color.WHITE); textSize = 13.4f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#182033")); setStroke(dp(1), Color.parseColor("#26FFFFFF")) }
            setPadding(dp(13), dp(10), dp(13), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.35f).apply { marginEnd = dp(8) }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                    stickerText = s?.toString().orEmpty()
                    tvEditorHintPill.text = if (stickerText.isNotBlank()) "Drag text or photo to position" else "Pinch to zoom • Drag to frame"
                    refreshPreview()
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        val etEmojiTag = EditText(activity).apply {
            hint = "Emoji 😂"
            setHintTextColor(Color.parseColor("#64748B")); setTextColor(Color.WHITE); textSize = 14.5f; setSingleLine(true)
            typeface = iosEmojiTf
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#182033")); setStroke(dp(1), Color.parseColor("#4438BDF8")) }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f)
        }
        inputRow.addView(etStickCap); inputRow.addView(etEmojiTag)
        dockInner.addView(inputRow)

        val emStrip = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        for (em in STICKER_EMOJI_QUICK_PICKS) {
            emStrip.addView(TextView(activity).apply {
                text = em; textSize = 19f; typeface = iosEmojiTf; gravity = Gravity.CENTER
                background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(Color.parseColor("#182033")) }
                setPadding(dp(9), dp(4), dp(9), dp(4))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                setOnClickListener {
                    val cur = etEmojiTag.text.toString()
                    if (!cur.contains(em)) etEmojiTag.setText((cur + em).take(12))
                    etEmojiTag.setSelection(etEmojiTag.text.length)
                }
            })
        }
        dockInner.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
            addView(emStrip)
        })

        fun exportAndClose(sendNow: Boolean) {
            var finalBmp = renderStickerBitmap512(512)
            val tmpFile = java.io.File(getStickerCacheDir(app), "tmp_stk_${System.currentTimeMillis()}_${(100..999).random()}.webp")
            try {
                fun writeWebp(bmp: Bitmap, quality: Int) {
                    java.io.FileOutputStream(tmpFile).use { fos ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            bmp.compress(Bitmap.CompressFormat.WEBP_LOSSY, quality, fos)
                        } else {
                            @Suppress("DEPRECATION")
                            bmp.compress(Bitmap.CompressFormat.WEBP, quality, fos)
                        }
                    }
                }
                writeWebp(finalBmp, 95)
                if (tmpFile.length() > 320L * 1024L) writeWebp(finalBmp, 90)
                if (tmpFile.length() > 420L * 1024L) writeWebp(finalBmp, 84)
                finalBmp.recycle()
                setLastTargetStickerPackId(app, selectedPackId)
                val addedItem = addStickerFileToPack(app, selectedPackId, tmpFile, emojiTag = etEmojiTag.text.toString().trim())
                try { if (addedItem != null && tmpFile.absolutePath != addedItem.filePath) tmpFile.delete() } catch (_: Throwable) {}
                val finalFile = addedItem?.filePath?.let { java.io.File(it) } ?: tmpFile
                sDlg.dismiss()
                onSavedAndMaybeSend(finalFile, sendNow)
            } catch (_: Throwable) {
                try { finalBmp.recycle() } catch (_: Throwable) {}
                Toast.makeText(activity, "Could not save sticker", Toast.LENGTH_SHORT).show()
            }
        }

        // 4. Fixed Bottom Dual CTA Row
        val actRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        val btnSaveOnly = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(Color.parseColor("#1D263A")); setStroke(dp(1), Color.parseColor("#33FFFFFF")) }
            setPadding(dp(12), dp(13), dp(12), dp(13))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(9) }
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(7) }
                setImageDrawable(FzGlyph("check", Color.parseColor("#7DD3FC")))
            })
            addView(TextView(activity).apply { text = "Save"; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD) })
            setOnClickListener { exportAndClose(false) }
        }
        val btnSaveAndSend = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#2563EB"))).apply {
                cornerRadius = dp(16).toFloat()
            }
            setPadding(dp(12), dp(13), dp(12), dp(13))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.35f)
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(7) }
                setImageDrawable(FzGlyph("send", Color.WHITE))
            })
            addView(TextView(activity).apply { text = "Save & Send"; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD) })
            setOnClickListener { exportAndClose(true) }
        }
        actRow.addView(btnSaveOnly); actRow.addView(btnSaveAndSend)
        studioDock.addView(actRow)
        root.addView(studioDock)

        refreshPreview()
        sDlg.setOnDismissListener {
            try { if (workingSrcBmp !== srcBmp) workingSrcBmp.recycle() } catch (_: Throwable) {}
            try { srcBmp.recycle() } catch (_: Throwable) {}
            try { lastPreviewBmp?.recycle() } catch (_: Throwable) {}
        }
        sDlg.setContentView(root)
        sDlg.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        sDlg.show()
    }

    // ================= PART 4: UNIVERSAL FREE + REMOTE-EDITABLE GIF ENGINE (GIPHY / TENOR / KLIPY / CUSTOM) =================

    internal data class GifItem(
        val id: String,
        val previewUrl: String,
        val fullUrl: String,
        val width: Int = 320,
        val height: Int = 240,
        val title: String = ""
    )

    internal data class GifApiConfig(
        val provider: String = "AUTO", // AUTO | GIPHY | TENOR_V2 | TENOR_V1 | KLIPY | CUSTOM
        val apiKey: String = "",
        val trendingUrl: String = "",
        val searchUrl: String = "",
        val enabled: Boolean = true
    )

    private const val DEFAULT_TENOR_V1_KEY = "LIVDSRZULELA"
    private const val DEFAULT_GIPHY_FALLBACK_KEY = "Gc7131jiJuvI7IdN0HZ1D7nh0ow5BU6g"
    @Volatile private var cachedGifConfig: GifApiConfig? = null
    @Volatile private var gifConfigSyncAttached = false
    private val gifQueryCache = ConcurrentHashMap<String, Pair<Long, List<GifItem>>>()
    private val gifExec = Executors.newFixedThreadPool(4, bgThreadFactory("NovaGif"))

    private fun gifPrefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("nova_gif_engine_v1", Context.MODE_PRIVATE)

    internal fun getActiveGifApiConfig(ctx: Context): GifApiConfig {
        cachedGifConfig?.let { return it }
        val sp = gifPrefs(ctx)
        val cfg = GifApiConfig(
            provider = sp.getString("provider", "AUTO").orEmpty().trim().uppercase(Locale.ENGLISH).ifBlank { "AUTO" },
            apiKey = sp.getString("apiKey", "").orEmpty().trim(),
            trendingUrl = sp.getString("trendingUrl", "").orEmpty().trim(),
            searchUrl = sp.getString("searchUrl", "").orEmpty().trim(),
            enabled = sp.getBoolean("enabled", true)
        )
        cachedGifConfig = cfg
        return cfg
    }

    private fun saveGifApiConfigLocal(ctx: Context, cfg: GifApiConfig) {
        cachedGifConfig = cfg
        gifQueryCache.clear()
        try {
            gifPrefs(ctx).edit()
                .putString("provider", cfg.provider.uppercase(Locale.ENGLISH).ifBlank { "AUTO" })
                .putString("apiKey", cfg.apiKey.trim())
                .putString("trendingUrl", cfg.trendingUrl.trim())
                .putString("searchUrl", cfg.searchUrl.trim())
                .putBoolean("enabled", cfg.enabled)
                .apply()
        } catch (_: Throwable) {}
    }

    internal fun attachGifApiConfigSync(ctx: Context) {
        if (gifConfigSyncAttached) return
        gifConfigSyncAttached = true
        val app = ctx.applicationContext
        try {
            FirebaseDatabase.getInstance()
                .getReference("app_config")
                .child("gif_api_config")
                .addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        if (!snapshot.exists()) return
                        val prov = snapshot.child("provider").getValue(String::class.java)?.trim()?.uppercase(Locale.ENGLISH).orEmpty().ifBlank { "AUTO" }
                        val key = snapshot.child("apiKey").getValue(String::class.java)?.trim().orEmpty()
                        val tUrl = snapshot.child("trendingUrl").getValue(String::class.java)?.trim().orEmpty()
                        val sUrl = snapshot.child("searchUrl").getValue(String::class.java)?.trim().orEmpty()
                        val en = snapshot.child("enabled").getValue(Boolean::class.java) ?: true
                        saveGifApiConfigLocal(app, GifApiConfig(prov, key, tUrl, sUrl, en))
                    }
                    override fun onCancelled(error: DatabaseError) {}
                })
        } catch (_: Throwable) {
            gifConfigSyncAttached = false
        }
    }

    internal fun saveGlobalGifApiConfig(
        ctx: Context,
        cfg: GifApiConfig,
        onResult: (Boolean, String) -> Unit
    ) {
        val app = ctx.applicationContext
        saveGifApiConfigLocal(app, cfg)
        if (!NovaCloudHub.isCurrentUserAdmin()) {
            onResult(true, "Saved locally on this device")
            return
        }
        try {
            val payload = hashMapOf<String, Any>(
                "provider" to cfg.provider.uppercase(Locale.ENGLISH).ifBlank { "AUTO" },
                "apiKey" to cfg.apiKey.trim(),
                "trendingUrl" to cfg.trendingUrl.trim(),
                "searchUrl" to cfg.searchUrl.trim(),
                "enabled" to cfg.enabled,
                "updatedAtMs" to System.currentTimeMillis()
            )
            FirebaseDatabase.getInstance()
                .getReference("app_config")
                .child("gif_api_config")
                .setValue(payload)
                .addOnSuccessListener {
                    mainHandler.post { onResult(true, "GIF API synced to all users!") }
                }
                .addOnFailureListener { e ->
                    mainHandler.post { onResult(false, e.message ?: "Firebase sync failed") }
                }
        } catch (e: Throwable) {
            mainHandler.post { onResult(false, e.message ?: "Sync error") }
        }
    }

    internal fun formatGifApiStatusLabel(ctx: Context): String {
        val cfg = getActiveGifApiConfig(ctx)
        if (!cfg.enabled) return "Disabled"
        return when (cfg.provider) {
            "GIPHY" -> if (cfg.apiKey.isNotBlank()) "GIPHY (Custom Key)" else "GIPHY (Fallback Key)"
            "TENOR_V2" -> "Tenor v2 (Google Key)"
            "TENOR_V1" -> "Tenor v1 (Free)"
            "KLIPY" -> "KLIPY (Free Key)"
            "CUSTOM" -> "Custom URL"
            else -> if (cfg.apiKey.isNotBlank()) "AUTO (${cfg.apiKey.take(6)}...)" else "AUTO (Free Mirrors)"
        }
    }

    // Persistent Recent & Favorite GIFs (0ms offline-friendly access!)
    private fun loadGifListFromPref(ctx: Context, key: String): MutableList<GifItem> {
        val out = ArrayList<GifItem>()
        try {
            val arr = JSONArray(gifPrefs(ctx).getString(key, "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val full = o.optString("fullUrl", "").trim()
                val prev = o.optString("previewUrl", "").trim().ifBlank { full }
                if (full.startsWith("http")) {
                    out.add(
                        GifItem(
                            id = o.optString("id", "").ifBlank { computeStringHash16(full) },
                            previewUrl = prev,
                            fullUrl = full,
                            width = o.optInt("width", 320).coerceIn(80, 1200),
                            height = o.optInt("height", 240).coerceIn(80, 1200),
                            title = o.optString("title", "")
                        )
                    )
                }
            }
        } catch (_: Throwable) {}
        return out
    }

    private fun saveGifListToPref(ctx: Context, key: String, items: List<GifItem>) {
        try {
            val arr = JSONArray()
            for (g in items) {
                arr.put(JSONObject().apply {
                    put("id", g.id)
                    put("previewUrl", g.previewUrl)
                    put("fullUrl", g.fullUrl)
                    put("width", g.width)
                    put("height", g.height)
                    put("title", g.title)
                })
            }
            gifPrefs(ctx).edit().putString(key, arr.toString()).apply()
        } catch (_: Throwable) {}
    }

    internal fun getRecentGifItems(ctx: Context): List<GifItem> = loadGifListFromPref(ctx, "recent_gifs_v1")
    internal fun getFavoriteGifItems(ctx: Context): List<GifItem> = loadGifListFromPref(ctx, "fav_gifs_v1")

    internal fun isFavoriteGif(ctx: Context, fullUrl: String): Boolean =
        fullUrl.isNotBlank() && getFavoriteGifItems(ctx).any { it.fullUrl == fullUrl }

    internal fun recordRecentGif(ctx: Context, gif: GifItem) {
        if (!gif.fullUrl.startsWith("http")) return
        ioExec.execute {
            val cur = loadGifListFromPref(ctx, "recent_gifs_v1")
            cur.removeAll { it.fullUrl == gif.fullUrl || it.id == gif.id }
            cur.add(0, gif)
            saveGifListToPref(ctx, "recent_gifs_v1", cur.take(36))
        }
    }

    internal fun toggleFavoriteGif(ctx: Context, gif: GifItem): Boolean {
        if (!gif.fullUrl.startsWith("http")) return false
        val cur = loadGifListFromPref(ctx, "fav_gifs_v1")
        val existed = cur.removeAll { it.fullUrl == gif.fullUrl || it.id == gif.id }
        val nowFav = if (existed) {
            false
        } else {
            cur.add(0, gif)
            true
        }
        saveGifListToPref(ctx, "fav_gifs_v1", cur.take(60))
        return nowFav
    }

    private fun parseUniversalGifResponse(rawJson: String): List<GifItem> {
        val out = ArrayList<GifItem>()
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return out
        try {
            val rootObj = if (trimmed.startsWith("[")) JSONObject().put("items", JSONArray(trimmed)) else JSONObject(trimmed)

            // 1. GIPHY & KLIPY: root.data (array) or root.data.data (KLIPY nested array)
            val dataObj = rootObj.optJSONObject("data")
            val arr: JSONArray? = when {
                dataObj?.optJSONArray("data") != null -> dataObj.optJSONArray("data")
                rootObj.optJSONArray("data") != null -> rootObj.optJSONArray("data")
                rootObj.optJSONArray("results") != null -> rootObj.optJSONArray("results")
                rootObj.optJSONArray("gifs") != null -> rootObj.optJSONArray("gifs")
                rootObj.optJSONArray("items") != null -> rootObj.optJSONArray("items")
                else -> null
            }
            if (arr == null) return out

            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "").ifBlank { o.optString("slug", "g_$i") }
                val title = o.optString("title", "").ifBlank { o.optString("content_description", "") }
                var previewUrl = ""
                var fullUrl = ""
                var w = 320
                var h = 240

                // A) GIPHY format: images.{fixed_width_small, fixed_width, downsized, original}
                val images = o.optJSONObject("images")
                if (images != null) {
                    val prevObj = images.optJSONObject("fixed_width_small")
                        ?: images.optJSONObject("fixed_width")
                        ?: images.optJSONObject("preview_gif")
                    val fullObj = images.optJSONObject("fixed_width")
                        ?: images.optJSONObject("downsized")
                        ?: images.optJSONObject("original")
                    previewUrl = prevObj?.optString("url", "").orEmpty().trim()
                    fullUrl = fullObj?.optString("url", "").orEmpty().trim()
                    w = (fullObj?.optString("width", "")?.toIntOrNull() ?: prevObj?.optString("width", "")?.toIntOrNull() ?: 320)
                    h = (fullObj?.optString("height", "")?.toIntOrNull() ?: prevObj?.optString("height", "")?.toIntOrNull() ?: 240)
                }

                // B) Tenor v2 format: media_formats.{nanogif, tinygif, mediumgif, gif}
                val mf = o.optJSONObject("media_formats")
                if (fullUrl.isBlank() && mf != null) {
                    val prevObj = mf.optJSONObject("tinygif") ?: mf.optJSONObject("nanogif") ?: mf.optJSONObject("mediumgif") ?: mf.optJSONObject("gif")
                    val fullObj = mf.optJSONObject("mediumgif") ?: mf.optJSONObject("tinygif") ?: mf.optJSONObject("gif")
                    previewUrl = prevObj?.optString("url", "").orEmpty().trim()
                    fullUrl = fullObj?.optString("url", "").orEmpty().trim()
                    val dims = fullObj?.optJSONArray("dims") ?: prevObj?.optJSONArray("dims")
                    if (dims != null && dims.length() >= 2) {
                        w = dims.optInt(0, 320); h = dims.optInt(1, 240)
                    }
                }

                // C) Tenor v1 format: media[0].{tinygif, nanogif, mediumgif, gif}
                val mediaArr = o.optJSONArray("media")
                if (fullUrl.isBlank() && mediaArr != null && mediaArr.length() > 0) {
                    val m0 = mediaArr.optJSONObject(0)
                    if (m0 != null) {
                        val prevObj = m0.optJSONObject("tinygif") ?: m0.optJSONObject("nanogif") ?: m0.optJSONObject("gif")
                        val fullObj = m0.optJSONObject("mediumgif") ?: m0.optJSONObject("tinygif") ?: m0.optJSONObject("gif")
                        previewUrl = prevObj?.optString("url", "").orEmpty().trim()
                        fullUrl = fullObj?.optString("url", "").orEmpty().trim()
                        val dims = fullObj?.optJSONArray("dims") ?: prevObj?.optJSONArray("dims")
                        if (dims != null && dims.length() >= 2) {
                            w = dims.optInt(0, 320); h = dims.optInt(1, 240)
                        }
                    }
                }

                // D) KLIPY format: file.{xs, sm, md, hd}.gif.url
                val fileObj = o.optJSONObject("file")
                if (fullUrl.isBlank() && fileObj != null) {
                    val smGif = fileObj.optJSONObject("sm")?.optJSONObject("gif") ?: fileObj.optJSONObject("xs")?.optJSONObject("gif")
                    val mdGif = fileObj.optJSONObject("md")?.optJSONObject("gif") ?: fileObj.optJSONObject("hd")?.optJSONObject("gif") ?: smGif
                    previewUrl = smGif?.optString("url", "").orEmpty().trim()
                    fullUrl = mdGif?.optString("url", "").orEmpty().trim()
                    w = mdGif?.optInt("width", 320) ?: 320
                    h = mdGif?.optInt("height", 240) ?: 240
                }

                // E) Custom Simple JSON: { previewUrl/preview/thumb, fullUrl/gifUrl/url, width/w, height/h }
                if (fullUrl.isBlank()) {
                    fullUrl = o.optString("fullUrl", "").ifBlank {
                        o.optString("gifUrl", "").ifBlank { o.optString("url", "") }
                    }.trim()
                    previewUrl = o.optString("previewUrl", "").ifBlank {
                        o.optString("preview", "").ifBlank { o.optString("thumb", fullUrl) }
                    }.trim()
                    w = o.optInt("width", o.optInt("w", 320))
                    h = o.optInt("height", o.optInt("h", 240))
                }

                if (previewUrl.isBlank()) previewUrl = fullUrl
                if (fullUrl.isBlank()) fullUrl = previewUrl
                if (fullUrl.startsWith("http")) {
                    out.add(
                        GifItem(
                            id = id,
                            previewUrl = previewUrl,
                            fullUrl = fullUrl,
                            width = w.coerceIn(80, 1200),
                            height = h.coerceIn(80, 1200),
                            title = title
                        )
                    )
                }
            }
        } catch (_: Throwable) {}
        return out
    }

    private fun buildCandidateGifEndpoints(cfg: GifApiConfig, query: String, limit: Int): List<Pair<String, String>> {
        val q = query.trim()
        val encQ = try { java.net.URLEncoder.encode(q, "UTF-8") } catch (_: Throwable) { q.replace(" ", "+") }
        val out = ArrayList<Pair<String, String>>()

        fun addCustom() {
            val tmpl = if (q.isEmpty()) cfg.trendingUrl else cfg.searchUrl.ifBlank { cfg.trendingUrl }
            if (tmpl.startsWith("http")) {
                val u = tmpl
                    .replace("{query}", encQ)
                    .replace("{q}", encQ)
                    .replace("{limit}", limit.toString())
                    .replace("{key}", cfg.apiKey)
                out.add("Custom URL" to u)
            }
        }
        fun addGiphy(key: String) {
            val k = key.trim()
            if (k.isBlank()) return
            val u = if (q.isEmpty()) {
                "https://api.giphy.com/v1/gifs/trending?api_key=$k&limit=$limit&rating=pg-13"
            } else {
                "https://api.giphy.com/v1/gifs/search?api_key=$k&q=$encQ&limit=$limit&rating=pg-13"
            }
            out.add("GIPHY" to u)
        }
        fun addTenorV2(key: String) {
            val k = key.trim()
            if (k.isBlank()) return
            val u = if (q.isEmpty()) {
                "https://tenor.googleapis.com/v2/featured?key=$k&client_key=novapulse&limit=$limit&media_filter=tinygif,mediumgif"
            } else {
                "https://tenor.googleapis.com/v2/search?q=$encQ&key=$k&client_key=novapulse&limit=$limit&media_filter=tinygif,mediumgif"
            }
            out.add("Tenor v2" to u)
        }
        fun addKlipy(key: String) {
            val k = key.trim()
            if (k.isBlank()) return
            val u = if (q.isEmpty()) {
                "https://api.klipy.com/api/v1/$k/gifs/trending?per_page=$limit&customer_id=novapulse"
            } else {
                "https://api.klipy.com/api/v1/$k/gifs/search?q=$encQ&per_page=$limit&customer_id=novapulse"
            }
            out.add("KLIPY" to u)
        }
        fun addTenorV1(key: String) {
            val k = key.trim().ifBlank { DEFAULT_TENOR_V1_KEY }
            val u = if (q.isEmpty()) {
                "https://g.tenor.com/v1/trending?key=$k&limit=$limit&media_filter=minimal"
            } else {
                "https://g.tenor.com/v1/search?q=$encQ&key=$k&limit=$limit&media_filter=minimal"
            }
            out.add("Tenor v1" to u)
        }

        when (cfg.provider.uppercase(Locale.ENGLISH)) {
            "CUSTOM" -> { addCustom(); addTenorV1(DEFAULT_TENOR_V1_KEY); addGiphy(DEFAULT_GIPHY_FALLBACK_KEY) }
            "GIPHY" -> { addGiphy(cfg.apiKey.ifBlank { DEFAULT_GIPHY_FALLBACK_KEY }); addTenorV1(DEFAULT_TENOR_V1_KEY) }
            "TENOR_V2" -> { addTenorV2(cfg.apiKey); addTenorV1(DEFAULT_TENOR_V1_KEY); addGiphy(DEFAULT_GIPHY_FALLBACK_KEY) }
            "KLIPY" -> { addKlipy(cfg.apiKey); addTenorV1(DEFAULT_TENOR_V1_KEY); addGiphy(DEFAULT_GIPHY_FALLBACK_KEY) }
            "TENOR_V1" -> { addTenorV1(cfg.apiKey.ifBlank { DEFAULT_TENOR_V1_KEY }); addGiphy(DEFAULT_GIPHY_FALLBACK_KEY) }
            else -> {
                // AUTO mode: custom URL first if configured, then free built-in mirrors!
                addCustom()
                if (cfg.apiKey.isNotBlank()) {
                    addGiphy(cfg.apiKey)
                    addTenorV2(cfg.apiKey)
                    addKlipy(cfg.apiKey)
                }
                addTenorV1(DEFAULT_TENOR_V1_KEY)
                addGiphy(DEFAULT_GIPHY_FALLBACK_KEY)
            }
        }
        return out
    }

    internal fun fetchGifsAsync(
        ctx: Context,
        query: String,
        limit: Int = 24,
        overrideConfig: GifApiConfig? = null,
        onResult: (List<GifItem>, String?) -> Unit
    ) {
        val app = ctx.applicationContext
        val cfg = overrideConfig ?: getActiveGifApiConfig(app)
        if (!cfg.enabled && overrideConfig == null) {
            mainHandler.post { onResult(emptyList(), "GIF search is disabled by Admin") }
            return
        }
        val cacheKey = "${cfg.provider}|${cfg.apiKey.take(8)}|${query.trim().lowercase(Locale.ENGLISH)}|$limit"
        if (overrideConfig == null) {
            gifQueryCache[cacheKey]?.let { (ts, items) ->
                if (System.currentTimeMillis() - ts < 10L * 60_000L && items.isNotEmpty()) {
                    mainHandler.post { onResult(items, null) }
                    return
                }
            }
        }

        gifExec.execute {
            val endpoints = buildCandidateGifEndpoints(cfg, query, limit)
            var lastErr = "No GIF API endpoint configured"
            for ((label, urlStr) in endpoints) {
                var conn: HttpURLConnection? = null
                try {
                    conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 7_500
                        readTimeout = 10_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "NovaPulse/1.0 Android")
                        setRequestProperty("Accept", "application/json")
                    }
                    val code = conn.responseCode
                    if (code in 200..299) {
                        val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        val parsed = parseUniversalGifResponse(body)
                        if (parsed.isNotEmpty()) {
                            if (overrideConfig == null) {
                                gifQueryCache[cacheKey] = System.currentTimeMillis() to parsed
                            }
                            mainHandler.post { onResult(parsed, null) }
                            return@execute
                        } else {
                            lastErr = "$label returned 0 GIFs"
                        }
                    } else {
                        lastErr = "$label HTTP $code"
                    }
                } catch (e: Throwable) {
                    lastErr = "$label: ${e.message ?: "Network error"}"
                } finally {
                    try { conn?.disconnect() } catch (_: Throwable) {}
                }
            }
            mainHandler.post { onResult(emptyList(), lastErr) }
        }
    }

    // ================= ZERO-FLICKER SKIA GIF LOADER (INSTANT-PLAY + ZERO GLIDE OVERWRITE!) =================

    private val gifDiskInFlight = ConcurrentHashMap<String, CopyOnWriteArrayList<(java.io.File?) -> Unit>>()
    private val gifPreviewFallbackCache = ConcurrentHashMap<String, java.io.File>()

    private fun gifCacheDir(ctx: Context): java.io.File {
        val dir = java.io.File(ctx.applicationContext.cacheDir, "nova_gif_cache_v1")
        if (!dir.exists()) try { dir.mkdirs() } catch (_: Throwable) {}
        return dir
    }

    private fun resolveGifCacheFileForUrl(ctx: Context, url: String): java.io.File {
        val hex = url.hashCode().toUInt().toString(16) + "_" + url.length
        return java.io.File(gifCacheDir(ctx), "g_$hex.gif")
    }

    private fun downloadGifToCacheAsync(
        ctx: Context,
        url: String,
        highPriority: Boolean = false,
        onDone: (java.io.File?) -> Unit
    ) {
        val dest = resolveGifCacheFileForUrl(ctx, url)
        if (dest.exists() && dest.length() > 256L) {
            onDone(dest)
            return
        }
        val waiters = gifDiskInFlight.getOrPut(url) { CopyOnWriteArrayList() }
        waiters.add(onDone)
        if (waiters.size > 1) return

        val exec = if (highPriority) mediaIoExec else gifExec
        exec.execute {
            var outFile: java.io.File? = null
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 14000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "NovaPulse/14.0 (Android)")
                }
                if (conn.responseCode in 200..299) {
                    val tmp = java.io.File(dest.parentFile, "${dest.name}.tmp")
                    conn.inputStream.use { inp ->
                        java.io.FileOutputStream(tmp).use { out ->
                            val buf = ByteArray(16 * 1024)
                            var total = 0L
                            while (true) {
                                val r = inp.read(buf)
                                if (r <= 0) break
                                total += r
                                if (total > 18L * 1024L * 1024L) break
                                out.write(buf, 0, r)
                            }
                        }
                    }
                    if (tmp.exists() && tmp.length() > 256L) {
                        if (!tmp.renameTo(dest)) {
                            tmp.copyTo(dest, overwrite = true)
                            try { tmp.delete() } catch (_: Throwable) {}
                        }
                        outFile = dest
                    } else {
                        try { tmp.delete() } catch (_: Throwable) {}
                    }
                }
            } catch (_: Throwable) {
            } finally {
                try { conn?.disconnect() } catch (_: Throwable) {}
            }
            val list = gifDiskInFlight.remove(url) ?: return@execute
            for (cb in list) {
                try { cb.invoke(outFile) } catch (_: Throwable) {}
            }
        }
    }

    /**
     * Zero-Flicker 144Hz Instant-Play GIF Player for Chat Bubbles, GIF Picker & Pinned Previews:
     * - Android 9+ (API 28+): Native Skia ImageDecoder -> AnimatedImageDrawable (properly composites
     *   partial/delta GIF frames — 100% eliminates Glide's black-half flicker AND static-frame overwrite!).
     * - Instantly animates cached picker preview (0ms) while full-res GIF downloads on fast lane.
     * - Re-triggers dr.start() on post-layout & window attach so newly sent ListView rows animate immediately.
     */
    internal fun loadSmoothGifIntoImageView(
        ctx: Context,
        iv: ImageView,
        src: Any?,
        maxDimPx: Int = 0,
        centerCrop: Boolean = true
    ) {
        if (src == null) return
        val app = ctx.applicationContext
        iv.scaleType = if (centerCrop) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER
        val tagKey = "smooth_gif|$src|$maxDimPx"
        if (iv.tag == tagKey && iv.drawable != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val curDr = iv.drawable
                if (curDr is android.graphics.drawable.AnimatedImageDrawable && !curDr.isRunning) {
                    try { curDr.start() } catch (_: Throwable) {}
                    iv.post {
                        if (iv.drawable === curDr && !curDr.isRunning) {
                            try { curDr.start() } catch (_: Throwable) {}
                        }
                    }
                }
            }
            return
        }
        iv.tag = tagKey

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            try {
                val req = Glide.with(app)
                    .asGif()
                    .load(src)
                    .diskCacheStrategy(DiskCacheStrategy.DATA)
                    .dontTransform()
                if (maxDimPx > 0) req.override(maxDimPx, maxDimPx).into(iv)
                else req.into(iv)
            } catch (_: Throwable) {}
            return
        }

        fun decodeAndBindFileApi28(file: java.io.File, isPreviewFallback: Boolean = false) {
            stickerDecodeExec.execute {
                try {
                    if (iv.tag != tagKey || !file.exists() || file.length() < 64L) return@execute
                    val decSrc = android.graphics.ImageDecoder.createSource(file)
                    val dr = android.graphics.ImageDecoder.decodeDrawable(decSrc) { decoder, info, _ ->
                        decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                        if (maxDimPx > 0) {
                            val w = info.size.width.coerceAtLeast(1)
                            val h = info.size.height.coerceAtLeast(1)
                            val maxSide = maxOf(w, h)
                            if (maxSide > maxDimPx) {
                                val sc = maxDimPx.toFloat() / maxSide.toFloat()
                                decoder.setTargetSize(
                                    (w * sc).toInt().coerceAtLeast(48),
                                    (h * sc).toInt().coerceAtLeast(48)
                                )
                            }
                        }
                    }
                    mainHandler.post {
                        if (iv.tag != tagKey) return@post
                        // If full-res already bound before this slower preview finished, never downgrade!
                        if (isPreviewFallback && iv.drawable is android.graphics.drawable.AnimatedImageDrawable) return@post
                        // Clear any stray Glide target on this ImageView so a late bitmap NEVER freezes the GIF!
                        try { Glide.with(app).clear(iv) } catch (_: Throwable) {}
                        iv.setImageDrawable(dr)
                        if (dr is android.graphics.drawable.AnimatedImageDrawable) {
                            dr.repeatCount = android.graphics.drawable.AnimatedImageDrawable.REPEAT_INFINITE
                            try { dr.start() } catch (_: Throwable) {}
                            iv.post {
                                if (iv.drawable === dr && !dr.isRunning) {
                                    try { dr.start() } catch (_: Throwable) {}
                                }
                            }
                            iv.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                                override fun onViewAttachedToWindow(v: View) {
                                    if (iv.drawable === dr) {
                                        v.post {
                                            if (iv.drawable === dr) {
                                                try { dr.start() } catch (_: Throwable) {}
                                            }
                                        }
                                    } else {
                                        v.removeOnAttachStateChangeListener(this)
                                    }
                                }
                                override fun onViewDetachedFromWindow(v: View) {
                                    if (iv.drawable === dr) {
                                        try { dr.stop() } catch (_: Throwable) {}
                                    } else {
                                        v.removeOnAttachStateChangeListener(this)
                                    }
                                }
                            })
                        }
                    }
                } catch (_: Throwable) {
                    if (!isPreviewFallback) {
                        mainHandler.post {
                            if (iv.tag == tagKey) {
                                try {
                                    Glide.with(app).asGif().load(file)
                                        .diskCacheStrategy(DiskCacheStrategy.DATA).dontTransform().into(iv)
                                } catch (_: Throwable) {}
                            }
                        }
                    }
                }
            }
        }

        when (src) {
            is java.io.File -> decodeAndBindFileApi28(src)
            is String -> {
                if (src.startsWith("http", ignoreCase = true)) {
                    val cached = resolveGifCacheFileForUrl(app, src)
                    if (cached.exists() && cached.length() > 256L) {
                        decodeAndBindFileApi28(cached)
                    } else {
                        // Instant 0ms live animated playback using already-cached picker preview while full GIF downloads!
                        gifPreviewFallbackCache[src]?.takeIf { it.exists() && it.length() > 256L }?.let { prevF ->
                            decodeAndBindFileApi28(prevF, isPreviewFallback = true)
                        }
                        downloadGifToCacheAsync(app, src, highPriority = maxDimPx >= 400) { file ->
                            if (file != null && iv.tag == tagKey) {
                                decodeAndBindFileApi28(file)
                            } else if (file == null && iv.tag == tagKey) {
                                mainHandler.post {
                                    if (iv.tag == tagKey) {
                                        try {
                                            Glide.with(app).asGif().load(src)
                                                .diskCacheStrategy(DiskCacheStrategy.DATA).dontTransform().into(iv)
                                        } catch (_: Throwable) {}
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val f = java.io.File(src)
                    if (f.exists()) decodeAndBindFileApi28(f)
                }
            }
        }
    }

    internal fun sendGifMessageToFriend(
        activity: Activity,
        friend: FriendProfile,
        gif: GifItem,
        replyToId: String = "",
        replyToSender: String = "",
        replyToPreview: String = "",
        replyIsQuote: Boolean = false
    ): DirectChatMessage? {
        if (!gif.fullUrl.startsWith("http")) return null
        val app = activity.applicationContext
        val myUid = resolveMyUid(app)
        val myName = resolveMyName(app)
        val fKey = safeKey(friend.uid)
        val now = System.currentTimeMillis()
        val msgId = "gif_${now}_${(100..999).random()}"
        val dimTag = "${gif.width.coerceIn(100, 900)}x${gif.height.coerceIn(100, 900)}"
        recordRecentGif(app, gif)
        if (gif.previewUrl.startsWith("http")) {
            val prevFile = resolveGifCacheFileForUrl(app, gif.previewUrl)
            if (prevFile.exists() && prevFile.length() > 256L) {
                gifPreviewFallbackCache[gif.fullUrl] = prevFile
            }
        }
        downloadGifToCacheAsync(app, gif.fullUrl, highPriority = true) {}

        val msg = DirectChatMessage(
            id = msgId,
            senderUid = myUid,
            text = "",
            tsMs = now,
            sentToCloud = false,
            replyToId = replyToId.trim(),
            replyToSender = replyToSender.trim(),
            replyToPreview = replyToPreview.trim().take(160),
            replyIsQuote = replyIsQuote,
            mediaType = "GIF",
            mediaUrl = gif.fullUrl,
            mediaFileName = dimTag,
            mediaMime = "image/gif",
            mediaResourceType = "image"
        )
        appendLocalMessageFast(app, fKey, msg)
        notifyChatUpdated(fKey)

        val payload = hashMapOf<String, Any>(
            "type" to "MSG",
            "msgId" to msgId,
            "fromUid" to myUid,
            "fromName" to myName,
            "text" to "",
            "tsMs" to now,
            "replyToId" to msg.replyToId,
            "replyToSender" to msg.replyToSender,
            "replyToPreview" to msg.replyToPreview,
            "replyIsQuote" to msg.replyIsQuote,
            "mediaType" to "GIF",
            "mediaUrl" to gif.fullUrl,
            "mediaFileName" to dimTag,
            "mediaMime" to "image/gif",
            "mediaResourceType" to "image"
        )
        triggerVercelChatPushAsync(app, friend, msgId, "Sent a GIF", null, now, isAiReply = false, mediaType = "GIF", mediaUrl = gif.fullUrl, mediaFileName = dimTag)
        ioExec.execute {
            try { touchMyPresenceNow(app) } catch (_: Throwable) {}
            pushEphemeralBridgePacket(friend.uid, msgId, payload) { ok, err ->
                if (ok) {
                    val key = scopedChatKey(app, fKey)
                    val mem = localChatsMem[key]
                    if (mem != null) {
                        val idx = mem.indexOfLast { it.id == msgId }
                        if (idx >= 0 && !mem[idx].sentToCloud) {
                            val patched = mem[idx].copy(sentToCloud = true)
                            mem[idx] = patched
                            scheduleChatFileWrite(app, key)
                            dispatchStatusTickO1(fKey, msgId, patched.deliveredAtMs, patched.readAtMs, true)
                        }
                    }
                } else {
                    mainHandler.post { Toast.makeText(app, "GIF send failed: ${err ?: "Check internet"}", Toast.LENGTH_SHORT).show() }
                }
            }
        }
        return msg
    }

    @SuppressLint("SetTextI18n")
    internal fun openGifApiConfigEditorDialog(
        activity: Activity,
        lightMode: Boolean = isChatLightTheme(activity),
        onSaved: (() -> Unit)? = null
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val textP = if (lightMode) Color.parseColor("#0F172A") else Color.parseColor("#F1F5F9")
        val textS = if (lightMode) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        val pillBg = if (lightMode) Color.parseColor("#F1F5F9") else Color.parseColor("#182032")
        val strokeCol = if (lightMode) Color.parseColor("#180F172A") else Color.parseColor("#2AFFFFFF")
        val accent = Color.parseColor("#2563EB")
        val green = Color.parseColor("#10B981")

        val curCfg = getActiveGifApiConfig(activity)
        var selProvider = curCfg.provider
        var enabledNow = curCfg.enabled

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val sheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (lightMode) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
                else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
            ).apply {
                val r = dp(24).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), strokeCol)
            }
            setPadding(dp(16), dp(12), dp(16), dp(20))
        }
        sheet.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(accent) }
        })

        val headR = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(4) }
        }
        headR.addView(TextView(activity).apply {
            text = "Chat GIF API (Live Editable)"
            setTextColor(textP); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val btnClose = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(pillBg) }
            addView(ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER); setImageDrawable(FzGlyph("close", textP)) })
            setOnClickListener { dlg.dismiss() }
        }
        headR.addView(btnClose)
        sheet.addView(headR)

        sheet.addView(TextView(activity).apply {
            text = "Switch provider, API key, or Vercel proxy anytime — syncs instantly to all users with zero APK rebuild!"
            setTextColor(textS); textSize = 11.2f; setPadding(0, 0, 0, dp(10))
        })

        // Provider Selector Pills
        val providers = listOf(
            "AUTO" to "Auto Free",
            "GIPHY" to "GIPHY",
            "KLIPY" to "KLIPY",
            "TENOR_V2" to "Tenor v2",
            "TENOR_V1" to "Tenor v1",
            "CUSTOM" to "Custom URL"
        )
        val provRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val provBtns = LinkedHashMap<String, TextView>()
        val etApiKey = EditText(activity).apply {
            setText(curCfg.apiKey)
            hint = "API Key (optional in Auto / Tenor v1)"
            setHintTextColor(textS); setTextColor(textP); textSize = 13.4f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(pillBg); setStroke(dp(1), strokeCol) }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        val etTrendUrl = EditText(activity).apply {
            setText(curCfg.trendingUrl)
            hint = "Custom Trending URL (optional, e.g. https://.../api/gifs?limit={limit})"
            setHintTextColor(textS); setTextColor(textP); textSize = 12.6f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(pillBg); setStroke(dp(1), strokeCol) }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        val etSearchUrl = EditText(activity).apply {
            setText(curCfg.searchUrl)
            hint = "Custom Search URL (optional, e.g. https://.../api/gifs?q={query}&limit={limit})"
            setHintTextColor(textS); setTextColor(textP); textSize = 12.6f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(pillBg); setStroke(dp(1), strokeCol) }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }

        fun styleProvBtns() {
            for ((k, tv) in provBtns) {
                val sel = k == selProvider
                tv.setTextColor(if (sel) Color.WHITE else textS)
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(if (sel) accent else pillBg)
                }
            }
            val showCustomUrls = selProvider == "CUSTOM" || selProvider == "AUTO"
            etTrendUrl.visibility = if (showCustomUrls) View.VISIBLE else View.GONE
            etSearchUrl.visibility = if (showCustomUrls) View.VISIBLE else View.GONE
        }

        for ((pk, plbl) in providers) {
            val tv = TextView(activity).apply {
                text = plbl; textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                setPadding(dp(12), dp(7), dp(12), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                setOnClickListener { selProvider = pk; styleProvBtns() }
            }
            provBtns[pk] = tv; provRow.addView(tv)
        }
        styleProvBtns()
        sheet.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
            addView(provRow)
        })
        sheet.addView(etApiKey)
        sheet.addView(etTrendUrl)
        sheet.addView(etSearchUrl)

        val tvStatus = TextView(activity).apply {
            text = "Current: ${formatGifApiStatusLabel(activity)}"
            setTextColor(green); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
            setPadding(dp(2), 0, dp(2), dp(10))
        }
        sheet.addView(tvStatus)

        fun collectDraftCfg() = GifApiConfig(
            provider = selProvider,
            apiKey = etApiKey.text.toString().trim(),
            trendingUrl = etTrendUrl.text.toString().trim(),
            searchUrl = etSearchUrl.text.toString().trim(),
            enabled = enabledNow
        )

        val btnRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val btnTest = TextView(activity).apply {
            text = "Test API"; gravity = Gravity.CENTER; setTextColor(textP); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(pillBg); setStroke(dp(1), strokeCol) }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f).apply { marginEnd = dp(8) }
            setOnClickListener {
                tvStatus.text = "Testing live GIF fetch..."
                tvStatus.setTextColor(Color.parseColor("#38BDF8"))
                fetchGifsAsync(activity, "", 8, overrideConfig = collectDraftCfg()) { items, err ->
                    if (items.isNotEmpty()) {
                        tvStatus.text = "Connected! Fetched ${items.size} live GIFs ✓"
                        tvStatus.setTextColor(green)
                    } else {
                        tvStatus.text = "Failed: ${err ?: "Check key/URL"}"
                        tvStatus.setTextColor(Color.parseColor("#EF4444"))
                    }
                }
            }
        }
        val btnSave = TextView(activity).apply {
            text = if (NovaCloudHub.isCurrentUserAdmin()) "Save & Sync All Users" else "Save Config"
            gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#3B82F6"), accent)).apply {
                cornerRadius = dp(14).toFloat()
            }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.35f)
            setOnClickListener {
                val cfgToSave = collectDraftCfg()
                saveGlobalGifApiConfig(activity, cfgToSave) { ok, msg ->
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    if (ok) {
                        dlg.dismiss()
                        onSaved?.invoke()
                    }
                }
            }
        }
        btnRow.addView(btnTest); btnRow.addView(btnSave)
        sheet.addView(btnRow)

        dlg.setContentView(sheet)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.55f)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        dlg.show()
    }

    // ================= ULTRA-FAST 4-THREAD PARALLEL ON-DEVICE GIF89a VIDEO STICKER ENCODER =================

    @Volatile private var cachedGifPaletteBytes: ByteArray? = null
    @Volatile private var cachedGifRgb555Lut: ByteArray? = null

    private fun ensureGifPaletteAndLut(): Pair<ByteArray, ByteArray> {
        val p = cachedGifPaletteBytes
        val l = cachedGifRgb555Lut
        if (p != null && l != null) return p to l
        val palette = ByteArray(256 * 3)
        var pi = 0
        val levels = intArrayOf(0, 51, 102, 153, 204, 255)
        for (r in levels) {
            for (g in levels) {
                for (b in levels) {
                    palette[pi++] = r.toByte()
                    palette[pi++] = g.toByte()
                    palette[pi++] = b.toByte()
                }
            }
        }
        for (k in 0 until 36) {
            val v = ((k * 255) / 35).toByte()
            palette[pi++] = v; palette[pi++] = v; palette[pi++] = v
        }
        while (pi < palette.size) palette[pi++] = 0

        // 32KB 5-bit RGB -> Palette Index LUT (O(1) per-pixel quantization — 12x faster than per-pixel math!)
        val lut = ByteArray(32768)
        for (r5 in 0..31) {
            val r = (r5 shl 3) or (r5 ushr 2)
            for (g5 in 0..31) {
                val g = (g5 shl 3) or (g5 ushr 2)
                for (b5 in 0..31) {
                    val b = (b5 shl 3) or (b5 ushr 2)
                    val maxC = maxOf(r, maxOf(g, b))
                    val minC = minOf(r, minOf(g, b))
                    val idx = if (maxC - minC <= 12) {
                        val gray = (r + g + b) / 3
                        216 + ((gray * 35 + 127) / 255).coerceIn(0, 35)
                    } else {
                        val ri = ((r * 5 + 127) / 255).coerceIn(0, 5)
                        val gi = ((g * 5 + 127) / 255).coerceIn(0, 5)
                        val bi = ((b * 5 + 127) / 255).coerceIn(0, 5)
                        ri * 36 + gi * 6 + bi
                    }
                    lut[(r5 shl 10) or (g5 shl 5) or b5] = idx.toByte()
                }
            }
        }
        cachedGifPaletteBytes = palette
        cachedGifRgb555Lut = lut
        return palette to lut
    }

    internal fun encodeVideoClipToAnimatedGifFile(
        srcVideoFile: java.io.File,
        startMs: Long,
        durationMs: Long,
        outFile: java.io.File,
        sizePx: Int = 208,
        fps: Int = 9,
        onProgress: ((Int) -> Unit)? = null
    ): Boolean {
        val (palette, rgbLut) = ensureGifPaletteAndLut()
        val metaMmr = android.media.MediaMetadataRetriever()
        val totalDur: Long
        val reqW: Int
        val reqH: Int
        try {
            metaMmr.setDataSource(srcVideoFile.absolutePath)
            totalDur = metaMmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.coerceAtLeast(500L) ?: durationMs
            val rawW = metaMmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()?.coerceAtLeast(64) ?: 720
            val rawH = metaMmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()?.coerceAtLeast(64) ?: 720
            val rot = metaMmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val dispW = if (rot == 90 || rot == 270) rawH else rawW
            val dispH = if (rot == 90 || rot == 270) rawW else rawH
            val shortSide = minOf(dispW, dispH).toFloat().coerceAtLeast(1f)
            val scale = (sizePx.toFloat() / shortSide).coerceAtMost(1f)
            reqW = (dispW * scale).toInt().coerceIn(sizePx, sizePx * 2)
            reqH = (dispH * scale).toInt().coerceIn(sizePx, sizePx * 2)
        } catch (_: Throwable) {
            try { metaMmr.release() } catch (_: Throwable) {}
            return false
        } finally {
            try { metaMmr.release() } catch (_: Throwable) {}
        }

        val safeStart = startMs.coerceIn(0L, (totalDur - 500L).coerceAtLeast(0L))
        val effDur = durationMs.coerceIn(800L, (totalDur - safeStart).coerceAtLeast(800L)).coerceAtMost(6000L)
        val effFps = fps.coerceIn(7, 12)
        val frameStepMs = (1000L / effFps).coerceAtLeast(75L)
        val frameCount = ((effDur / frameStepMs).toInt()).coerceIn(6, 48)
        val delayCs = (frameStepMs / 10L).toInt().coerceIn(7, 16)

        // PHASE 1 (85% of time): Decode + center-crop + RGB555 LUT quantize in 4 PARALLEL MediaMetadataRetriever workers!
        val quantizedFrames = arrayOfNulls<ByteArray>(frameCount)
        val decodedCount = java.util.concurrent.atomic.AtomicInteger(0)
        val workerCount = if (frameCount >= 12) 4 else 2
        val decodePool = Executors.newFixedThreadPool(workerCount)
        val latch = java.util.concurrent.CountDownLatch(workerCount)
        val chunkSize = (frameCount + workerCount - 1) / workerCount

        for (wIdx in 0 until workerCount) {
            val fromFi = wIdx * chunkSize
            val toFi = minOf(frameCount, fromFi + chunkSize)
            if (fromFi >= toFi) {
                latch.countDown()
                continue
            }
            decodePool.execute {
                val workerMmr = android.media.MediaMetadataRetriever()
                val sqBmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                val sqCanvas = Canvas(sqBmp)
                val paintSq = Paint(Paint.FILTER_BITMAP_FLAG)
                val dstRect = android.graphics.Rect(0, 0, sizePx, sizePx)
                val srcRect = android.graphics.Rect()
                val pixels = IntArray(sizePx * sizePx)
                try {
                    workerMmr.setDataSource(srcVideoFile.absolutePath)
                    for (fi in fromFi until toFi) {
                        val tUs = (safeStart + fi * frameStepMs) * 1000L
                        val rawFrame: Bitmap? = try {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                                workerMmr.getScaledFrameAtTime(tUs, android.media.MediaMetadataRetriever.OPTION_CLOSEST, reqW, reqH)
                                    ?: workerMmr.getScaledFrameAtTime(tUs, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC, reqW, reqH)
                            } else {
                                workerMmr.getFrameAtTime(tUs, android.media.MediaMetadataRetriever.OPTION_CLOSEST)
                                    ?: workerMmr.getFrameAtTime(tUs, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            }
                        } catch (_: Throwable) { null }

                        if (rawFrame != null) {
                            val rw = rawFrame.width; val rh = rawFrame.height
                            val cropSide = minOf(rw, rh).coerceAtLeast(1)
                            val cx = (rw - cropSide) / 2
                            val cy = (rh - cropSide) / 2
                            srcRect.set(cx, cy, cx + cropSide, cy + cropSide)
                            sqCanvas.drawColor(Color.BLACK)
                            sqCanvas.drawBitmap(rawFrame, srcRect, dstRect, paintSq)
                            try { rawFrame.recycle() } catch (_: Throwable) {}

                            sqBmp.getPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
                            val idxOut = ByteArray(sizePx * sizePx)
                            for (py in 0 until sizePx) {
                                val rowOff = py * sizePx
                                val dy = py and 1
                                for (px in 0 until sizePx) {
                                    val c = pixels[rowOff + px]
                                    val dither = when ((dy shl 1) or (px and 1)) { 0 -> -8; 1 -> 5; 2 -> 8; else -> -5 }
                                    val r = (((c ushr 16) and 0xFF) + dither).coerceIn(0, 255) ushr 3
                                    val g = (((c ushr 8) and 0xFF) + dither).coerceIn(0, 255) ushr 3
                                    val b = ((c and 0xFF) + dither).coerceIn(0, 255) ushr 3
                                    idxOut[rowOff + px] = rgbLut[(r shl 10) or (g shl 5) or b]
                                }
                            }
                            quantizedFrames[fi] = idxOut
                        }
                        val doneNow = decodedCount.incrementAndGet()
                        onProgress?.invoke(((doneNow * 86) / frameCount).coerceIn(1, 86))
                    }
                } catch (_: Throwable) {
                } finally {
                    try { sqBmp.recycle() } catch (_: Throwable) {}
                    try { workerMmr.release() } catch (_: Throwable) {}
                    latch.countDown()
                }
            }
        }
        try { latch.await() } catch (_: Throwable) {}
        try { decodePool.shutdownNow() } catch (_: Throwable) {}

        // Safe single-retriever fallback if any parallel slots failed on a strict OEM codec
        val missingCount = quantizedFrames.count { it == null }
        if (missingCount > frameCount / 2) {
            val fbMmr = android.media.MediaMetadataRetriever()
            val sqBmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val sqCanvas = Canvas(sqBmp)
            val paintSq = Paint(Paint.FILTER_BITMAP_FLAG)
            val dstRect = android.graphics.Rect(0, 0, sizePx, sizePx)
            val pixels = IntArray(sizePx * sizePx)
            try {
                fbMmr.setDataSource(srcVideoFile.absolutePath)
                for (fi in 0 until frameCount) {
                    if (quantizedFrames[fi] != null) continue
                    val tUs = (safeStart + fi * frameStepMs) * 1000L
                    val rawFrame = try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                            fbMmr.getScaledFrameAtTime(tUs, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC, reqW, reqH)
                        } else {
                            fbMmr.getFrameAtTime(tUs, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        }
                    } catch (_: Throwable) { null } ?: continue
                    val rw = rawFrame.width; val rh = rawFrame.height
                    val cropSide = minOf(rw, rh).coerceAtLeast(1)
                    val cx = (rw - cropSide) / 2; val cy = (rh - cropSide) / 2
                    sqCanvas.drawColor(Color.BLACK)
                    sqCanvas.drawBitmap(rawFrame, android.graphics.Rect(cx, cy, cx + cropSide, cy + cropSide), dstRect, paintSq)
                    try { rawFrame.recycle() } catch (_: Throwable) {}
                    sqBmp.getPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
                    val idxOut = ByteArray(sizePx * sizePx)
                    for (k in pixels.indices) {
                        val c = pixels[k]
                        idxOut[k] = rgbLut[(((c ushr 19) and 31) shl 10) or (((c ushr 11) and 31) shl 5) or ((c ushr 3) and 31)]
                    }
                    quantizedFrames[fi] = idxOut
                }
            } catch (_: Throwable) {
            } finally {
                try { sqBmp.recycle() } catch (_: Throwable) {}
                try { fbMmr.release() } catch (_: Throwable) {}
            }
        }

        // PHASE 2 (< 20ms): Write GIF89a stream with zero-allocation reusable LZW tables!
        return try {
            val bos = java.io.BufferedOutputStream(java.io.FileOutputStream(outFile), 64 * 1024)
            fun writeShortLE(v: Int) {
                bos.write(v and 0xFF)
                bos.write((v ushr 8) and 0xFF)
            }
            bos.write("GIF89a".toByteArray(Charsets.US_ASCII))
            writeShortLE(sizePx)
            writeShortLE(sizePx)
            bos.write(0xF7)
            bos.write(0x00)
            bos.write(0x00)
            bos.write(palette)

            bos.write(0x21); bos.write(0xFF); bos.write(0x0B)
            bos.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
            bos.write(0x03); bos.write(0x01); writeShortLE(0); bos.write(0x00)

            val subBlock = ByteArray(256)
            val hashSize = 5003
            val htab = IntArray(hashSize)
            val codetab = IntArray(hashSize)

            fun writeLzwImageData(idxBuf: ByteArray) {
                val minCodeSize = 8
                bos.write(minCodeSize)
                val clearCode = 1 shl minCodeSize
                val eoiCode = clearCode + 1
                val tableSize = 4096
                java.util.Arrays.fill(htab, -1)

                var bitBuf = 0
                var bitCnt = 0
                var blockLen = 0
                fun flushBlock() {
                    if (blockLen > 0) {
                        bos.write(blockLen)
                        bos.write(subBlock, 0, blockLen)
                        blockLen = 0
                    }
                }
                fun emitByte(b: Int) {
                    subBlock[blockLen++] = b.toByte()
                    if (blockLen >= 254) flushBlock()
                }
                fun emitCode(code: Int, codeBits: Int) {
                    bitBuf = bitBuf or (code shl bitCnt)
                    bitCnt += codeBits
                    while (bitCnt >= 8) {
                        emitByte(bitBuf and 0xFF)
                        bitBuf = bitBuf ushr 8
                        bitCnt -= 8
                    }
                }
                var codeBits = minCodeSize + 1
                var maxCode = (1 shl codeBits) - 1
                var nextCode = eoiCode + 1

                emitCode(clearCode, codeBits)
                var ent = idxBuf[0].toInt() and 0xFF
                for (k in 1 until idxBuf.size) {
                    val c = idxBuf[k].toInt() and 0xFF
                    val fcode = (c shl 12) + ent
                    var i = ((c shl 4) xor ent) % hashSize
                    if (i < 0) i += hashSize
                    var found = false
                    if (htab[i] == fcode) {
                        ent = codetab[i]; found = true
                    } else if (htab[i] >= 0) {
                        var disp = hashSize - i
                        if (i == 0) disp = 1
                        while (true) {
                            i -= disp
                            if (i < 0) i += hashSize
                            if (htab[i] == fcode) { ent = codetab[i]; found = true; break }
                            if (htab[i] < 0) break
                        }
                    }
                    if (!found) {
                        emitCode(ent, codeBits)
                        ent = c
                        if (nextCode < tableSize) {
                            if (nextCode > maxCode && codeBits < 12) {
                                codeBits++; maxCode = (1 shl codeBits) - 1
                            }
                            codetab[i] = nextCode++; htab[i] = fcode
                        } else {
                            emitCode(clearCode, codeBits)
                            java.util.Arrays.fill(htab, -1)
                            codeBits = minCodeSize + 1; maxCode = (1 shl codeBits) - 1; nextCode = eoiCode + 1
                        }
                    }
                }
                emitCode(ent, codeBits)
                emitCode(eoiCode, codeBits)
                if (bitCnt > 0) emitByte(bitBuf and 0xFF)
                flushBlock()
                bos.write(0x00)
            }

            var writtenFrames = 0
            for (fi in 0 until frameCount) {
                val frameIdx = quantizedFrames[fi] ?: continue
                bos.write(0x21); bos.write(0xF9); bos.write(0x04)
                bos.write(0x04)
                writeShortLE(delayCs)
                bos.write(0x00)
                bos.write(0x00)
                bos.write(0x2C)
                writeShortLE(0); writeShortLE(0)
                writeShortLE(sizePx); writeShortLE(sizePx)
                bos.write(0x00)
                writeLzwImageData(frameIdx)
                writtenFrames++
                onProgress?.invoke((86 + ((fi + 1) * 14) / frameCount).coerceIn(86, 100))
            }
            bos.write(0x3B)
            bos.flush()
            bos.close()
            writtenFrames >= 3 && outFile.exists() && outFile.length() > 600L
        } catch (_: Throwable) {
            try { outFile.delete() } catch (_: Throwable) {}
            false
        }
    }

    // ================= TELEGRAM-EXACT DRAGGABLE STICKER PACK BOTTOM SHEET (ON STICKER TAP!) =================

    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    internal fun openTelegramStickerPackSheet(
        activity: Activity,
        friendUid: String,
        msg: DirectChatMessage,
        lightMode: Boolean = isChatLightTheme(activity),
        onSendStickerFile: ((java.io.File, String, String) -> Unit)? = null,
        onPacksMutated: (() -> Unit)? = null
    ) {
        val app = activity.applicationContext
        val dm = activity.resources.displayMetrics
        val d = dm.density
        fun dp(v: Int): Int = (v * d).toInt()
        val screenH = dm.heightPixels
        val halfSheetH = (screenH * 0.60f).toInt().coerceIn(dp(380), dp(540))
        val fullSheetH = (screenH * 0.90f).toInt().coerceAtLeast(halfSheetH + dp(120))

        val sheetBg = if (lightMode) Color.parseColor("#FAFFFFFF") else Color.parseColor("#FC1B2231")
        val cellBg = if (lightMode) Color.parseColor("#EEF3FA") else Color.parseColor("#242D42")
        val textP = if (lightMode) Color.parseColor("#0F172A") else Color.parseColor("#F1F5F9")
        val textS = if (lightMode) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        val strokeCol = if (lightMode) Color.parseColor("#180F172A") else Color.parseColor("#26FFFFFF")
        val accentBlue = Color.parseColor("#3B82F6")
        val coralRed = Color.parseColor("#F87171")

        val rawTag = msg.mediaPublicId.trim()
        var targetPackId = ""
        var targetPackName = ""
        if (rawTag.startsWith("pk:")) {
            val parts = rawTag.removePrefix("pk:").split("|", limit = 2)
            targetPackId = parts.getOrNull(0)?.trim().orEmpty()
            targetPackName = parts.getOrNull(1)?.trim().orEmpty()
        }
        val stickerHash = Regex("stkh_([0-9a-fA-F]{8,})").find(msg.mediaFileName)?.groupValues?.getOrNull(1)?.lowercase(Locale.ENGLISH).orEmpty()
        val localFileSelf = msg.mediaLocalPath.takeIf { it.isNotBlank() }?.let { java.io.File(it) }?.takeIf { it.exists() }
            ?: if (stickerHash.isNotBlank()) findCachedStickerByHash(app, stickerHash) else null

        data class SheetStickerEntry(val hash: String, val localFile: java.io.File?, val cloudUrl: String, val emoji: String, val ext: String)
        data class ResolvedPackView(val id: String, val name: String, val author: String, val isInstalledLocal: Boolean, val items: List<SheetStickerEntry>)

        fun findLocalPackMatch(): ResolvedPackView? {
            val all = getAllStickerPacks(app)
            val matched = (if (targetPackId.isNotBlank()) all.firstOrNull { it.id == targetPackId } else null)
                ?: (if (stickerHash.isNotBlank()) all.firstOrNull { p -> p.items.any { it.hash.equals(stickerHash, true) } } else null)
                ?: (if (localFileSelf != null) all.firstOrNull { p -> p.items.any { it.filePath == localFileSelf.absolutePath } } else null)
            if (matched == null || matched.items.isEmpty()) return null
            val entries = matched.items.mapNotNull { it ->
                val f = java.io.File(it.filePath).takeIf { f -> f.exists() && f.length() > 60L }
                val u = it.cloudUrl.ifBlank { getCachedStickerCloudUrl(app, it.hash) }
                if (f == null && !u.startsWith("http")) null
                else SheetStickerEntry(it.hash, f, u, it.emoji, f?.extension?.lowercase(Locale.ENGLISH) ?: "webp")
            }
            if (entries.isEmpty()) return null
            return ResolvedPackView(matched.id, matched.name, matched.authorName, true, entries)
        }

        val pDlg = Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar)
        val backdrop = FrameLayout(activity).apply {
            setBackgroundColor(Color.parseColor("#8804060B"))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val sheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                val r = dp(24).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setColor(sheetBg)
                setStroke(dp(1), strokeCol)
            }
            elevation = dp(18).toFloat()
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, halfSheetH, Gravity.BOTTOM)
        }
        backdrop.addView(sheet)
        backdrop.setOnClickListener { pDlg.dismiss() }
        sheet.setOnClickListener { /* absorb */ }

        val dragZone = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(8))
        }
        val handlePill = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12) }
            background = GradientDrawable().apply {
                cornerRadius = dp(2).toFloat()
                setColor(if (lightMode) Color.parseColor("#CBD5E1") else Color.parseColor("#4B5563"))
            }
        }
        val headRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val tvPackTitle = TextView(activity).apply {
            text = targetPackName.ifBlank { "Sticker Pack" }
            setTextColor(textP); textSize = 19f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val btnFavSingle = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(cellBg) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                setImageDrawable(FzGlyph(if (stickerHash.isNotBlank() && isFavoriteSticker(app, stickerHash)) "star_filled" else "star", Color.parseColor("#F59E0B")))
            })
            setOnClickListener {
                if (stickerHash.isNotBlank()) {
                    val nowFav = toggleFavoriteSticker(app, stickerHash)
                    Toast.makeText(activity, if (nowFav) "Saved to Favorites ★" else "Removed from Favorites", Toast.LENGTH_SHORT).show()
                    (getChildAt(0) as? ImageView)?.setImageDrawable(FzGlyph(if (nowFav) "star_filled" else "star", Color.parseColor("#F59E0B")))
                    onPacksMutated?.invoke()
                }
            }
        }
        headRow.addView(tvPackTitle)
        headRow.addView(btnFavSingle)
        dragZone.addView(handlePill)
        dragZone.addView(headRow)
        sheet.addView(dragZone)

        var dragDownRawY = 0f
        var startHeightPx = halfSheetH
        dragZone.setOnTouchListener { _, ev ->
            val lp = sheet.layoutParams as FrameLayout.LayoutParams
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragDownRawY = ev.rawY
                    startHeightPx = sheet.height.coerceAtLeast(halfSheetH)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = dragDownRawY - ev.rawY
                    val targetH = (startHeightPx + dy.toInt()).coerceIn(dp(120), fullSheetH)
                    lp.height = targetH
                    sheet.layoutParams = lp
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val curH = sheet.height
                    when {
                        curH < (halfSheetH * 0.68f).toInt() -> {
                            sheet.animate().translationY(curH.toFloat()).setDuration(170L).withEndAction {
                                try { pDlg.dismiss() } catch (_: Throwable) {}
                            }.start()
                        }
                        curH > ((halfSheetH + fullSheetH) / 2) -> {
                            ValueAnimator.ofInt(curH, fullSheetH).apply {
                                duration = 200L; interpolator = DecelerateInterpolator(1.5f)
                                addUpdateListener { a -> lp.height = a.animatedValue as Int; sheet.layoutParams = lp }
                                start()
                            }
                        }
                        else -> {
                            ValueAnimator.ofInt(curH, halfSheetH).apply {
                                duration = 200L; interpolator = DecelerateInterpolator(1.5f)
                                addUpdateListener { a -> lp.height = a.animatedValue as Int; sheet.layoutParams = lp }
                                start()
                            }
                        }
                    }
                    true
                }
                else -> false
            }
        }

        val scGrid = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val gridCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(4), dp(10), dp(14))
        }
        scGrid.addView(gridCol)
        sheet.addView(scGrid)

        val bottomDivider = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
            setBackgroundColor(strokeCol)
        }
        val btnBottomCta = TextView(activity).apply {
            text = "Loading pack..."
            gravity = Gravity.CENTER
            textSize = 15.2f; setTypeface(null, Typeface.BOLD)
            setTextColor(accentBlue)
            setPadding(dp(16), dp(15), dp(16), dp(18))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        sheet.addView(bottomDivider)
        sheet.addView(btnBottomCta)

        fun bindPackIntoSheet(packView: ResolvedPackView?) {
            gridCol.removeAllViews()
            if (packView == null) {
                tvPackTitle.text = "Sticker"
                val singleBox = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    setPadding(dp(20), dp(26), dp(20), dp(20))
                }
                val ivBig = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(146), dp(146)).apply { bottomMargin = dp(12) }
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
                val srcAny: Any? = localFileSelf ?: msg.mediaUrl.takeIf { it.startsWith("http") }
                if (srcAny != null) loadStickerIntoImageView(activity, srcAny, ivBig, 0)
                singleBox.addView(ivBig)
                singleBox.addView(TextView(activity).apply {
                    text = "Standalone sticker (not linked to a pack yet)"
                    setTextColor(textS); textSize = 12.2f; gravity = Gravity.CENTER
                })
                gridCol.addView(singleBox)

                btnBottomCta.text = "Add Sticker to My Pack"
                btnBottomCta.setTextColor(accentBlue)
                btnBottomCta.setOnClickListener {
                    val f = localFileSelf
                    if (f != null && f.exists()) {
                        pDlg.dismiss()
                        openPickPackForStickerDialog(activity, f, lightMode = lightMode) { pk, _ ->
                            Toast.makeText(activity, "Added to '${pk.name}'!", Toast.LENGTH_SHORT).show()
                            onPacksMutated?.invoke()
                        }
                    } else if (msg.mediaUrl.startsWith("http")) {
                        btnBottomCta.text = "Downloading..."
                        downloadMediaMessageLocallyAsync(activity, friendUid, msg, silent = false) { dlF ->
                            if (dlF != null && dlF.exists()) {
                                pDlg.dismiss()
                                openPickPackForStickerDialog(activity, dlF, lightMode = lightMode) { pk, _ ->
                                    Toast.makeText(activity, "Added to '${pk.name}'!", Toast.LENGTH_SHORT).show()
                                    onPacksMutated?.invoke()
                                }
                            } else {
                                btnBottomCta.text = "Add Sticker to My Pack"
                            }
                        }
                    }
                }
                return
            }

            tvPackTitle.text = packView.name
            val cols = 5
            var i = 0
            while (i < packView.items.size) {
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(6)
                    }
                }
                for (c in 0 until cols) {
                    val idx = i + c
                    if (idx < packView.items.size) {
                        val entry = packView.items[idx]
                        val cell = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(0, dp(68), 1f).apply {
                                marginStart = dp(3); marginEnd = dp(3)
                            }
                            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(cellBg) }
                            setPadding(dp(4), dp(4), dp(4), dp(4))
                            setOnClickListener {
                                val lf = entry.localFile ?: findCachedStickerByHash(app, entry.hash)
                                if (lf != null && lf.exists() && onSendStickerFile != null) {
                                    pDlg.dismiss()
                                    onSendStickerFile(lf, entry.hash, entry.cloudUrl)
                                } else if (entry.cloudUrl.startsWith("http") && onSendStickerFile != null) {
                                    Toast.makeText(activity, "Fetching sticker...", Toast.LENGTH_SHORT).show()
                                    stickerDecodeExec.execute {
                                        val dst = java.io.File(getStickerCacheDir(app), "stkh_${entry.hash.ifBlank { computeStringHash16(entry.cloudUrl) }}.${entry.ext}")
                                        var conn: HttpURLConnection? = null
                                        try {
                                            val httpConn = (URL(entry.cloudUrl).openConnection() as HttpURLConnection).apply {
                                                connectTimeout = 10_000; readTimeout = 20_000; instanceFollowRedirects = true
                                            }
                                            conn = httpConn
                                            if (httpConn.responseCode in 200..299) {
                                                httpConn.inputStream.use { ins -> java.io.FileOutputStream(dst).use { fos -> ins.copyTo(fos) } }
                                            }
                                        } catch (_: Throwable) {} finally { try { conn?.disconnect() } catch (_: Throwable) {} }
                                        mainHandler.post {
                                            if (dst.exists() && dst.length() > 80L) {
                                                try { pDlg.dismiss() } catch (_: Throwable) {}
                                                onSendStickerFile(dst, entry.hash, entry.cloudUrl)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        val iv = ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                            scaleType = ImageView.ScaleType.FIT_CENTER
                        }
                        val srcAny: Any? = entry.localFile ?: entry.cloudUrl.takeIf { u -> u.startsWith("http") }
                        if (srcAny != null) loadStickerIntoImageView(activity, srcAny, iv, 220)
                        cell.addView(iv)
                        row.addView(cell)
                    } else {
                        row.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(68), 1f).apply { marginStart = dp(3); marginEnd = dp(3) } })
                    }
                }
                gridCol.addView(row)
                i += cols
            }

            val totalCnt = packView.items.size
            if (packView.isInstalledLocal) {
                btnBottomCta.text = "Remove $totalCnt sticker${if (totalCnt == 1) "" else "s"}"
                btnBottomCta.setTextColor(coralRed)
                btnBottomCta.setOnClickListener {
                    deleteStickerPack(app, packView.id)
                    Toast.makeText(activity, "Removed '${packView.name}'", Toast.LENGTH_SHORT).show()
                    onPacksMutated?.invoke()
                    pDlg.dismiss()
                }
            } else {
                btnBottomCta.text = "Add $totalCnt sticker${if (totalCnt == 1) "" else "s"}"
                btnBottomCta.setTextColor(accentBlue)
                btnBottomCta.setOnClickListener {
                    btnBottomCta.isEnabled = false
                    btnBottomCta.text = "Adding 0/$totalCnt stickers..."
                    mediaIoExec.execute {
                        try {
                            val createdPack = createStickerPack(app, packView.name, packView.author, explicitId = packView.id)
                            var addedN = 0
                            for ((idxIt, entry) in packView.items.withIndex()) {
                                var readyF = entry.localFile ?: if (entry.hash.isNotBlank()) findCachedStickerByHash(app, entry.hash) else null
                                if (readyF == null && entry.cloudUrl.startsWith("http")) {
                                    val keyH = entry.hash.ifBlank { computeStringHash16(entry.cloudUrl) }
                                    val dst = java.io.File(getStickerCacheDir(app), "stkh_${keyH}.${entry.ext}")
                                    val tmp = java.io.File(getStickerCacheDir(app), "tmp_addpk_${keyH}.${entry.ext}")
                                    var conn: HttpURLConnection? = null
                                    try {
                                        val httpConn = (URL(entry.cloudUrl).openConnection() as HttpURLConnection).apply {
                                            connectTimeout = 10_000; readTimeout = 25_000; instanceFollowRedirects = true
                                        }
                                        conn = httpConn
                                        if (httpConn.responseCode in 200..299) {
                                            httpConn.inputStream.use { ins -> java.io.FileOutputStream(tmp).use { fos -> ins.copyTo(fos) } }
                                            if (tmp.exists() && tmp.length() > 80L) {
                                                if (dst.exists()) dst.delete()
                                                tmp.renameTo(dst)
                                                readyF = dst
                                            }
                                        }
                                    } catch (_: Throwable) { try { tmp.delete() } catch (_: Throwable) {} }
                                    finally { try { conn?.disconnect() } catch (_: Throwable) {} }
                                }
                                if (readyF != null && readyF.exists() && readyF.length() > 80L) {
                                    addStickerFileToPack(app, createdPack.id, readyF, emojiTag = entry.emoji, cloudUrl = entry.cloudUrl, syncCloud = false, notifyChange = false)
                                    addedN++
                                }
                                val progDone = idxIt + 1
                                mainHandler.post { if (pDlg.isShowing) btnBottomCta.text = "Adding $progDone/$totalCnt stickers..." }
                            }
                            prewarmStickerThumbsAsync(app, 220)
                            notifyStickerPacksChanged()
                            pushStickerPacksToCloudAsync(app)
                            mainHandler.post {
                                Toast.makeText(activity, "Added '${packView.name}' ($addedN stickers)!", Toast.LENGTH_SHORT).show()
                                onPacksMutated?.invoke()
                                try { pDlg.dismiss() } catch (_: Throwable) {}
                            }
                        } catch (_: Throwable) {
                            mainHandler.post {
                                btnBottomCta.isEnabled = true
                                btnBottomCta.text = "Add $totalCnt stickers"
                                Toast.makeText(activity, "Could not add pack", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        }

        val localHit = findLocalPackMatch()
        if (localHit != null) {
            bindPackIntoSheet(localHit)
        } else {
            gridCol.addView(LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                setPadding(0, dp(48), 0, dp(48))
                addView(ProgressBar(activity).apply { layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply { marginEnd = dp(10) } })
                addView(TextView(activity).apply { text = "Loading sticker pack..."; setTextColor(textS); textSize = 13f })
            })
            val ownerUid = msg.senderUid.takeIf { it.isNotBlank() && !it.startsWith("__") } ?: friendUid
            val node = getRootRef()?.child("users")?.child(safeKey(ownerUid))?.child("stickerPacks")?.child("packs")
            if (node != null) {
                node.addListenerForSingleValueEvent(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        if (!pDlg.isShowing) return
                        var found: ResolvedPackView? = null
                        for (pSnap in snapshot.children) {
                            val pid = pSnap.child("id").getValue(String::class.java)?.trim().orEmpty().ifBlank { pSnap.key.orEmpty() }
                            val pName = pSnap.child("name").getValue(String::class.java)?.trim().orEmpty().ifBlank { "Sticker Pack" }
                            val pAuthor = pSnap.child("authorName").getValue(String::class.java)?.trim().orEmpty()
                            val entries = ArrayList<SheetStickerEntry>()
                            var hashMatched = false
                            for (itSnap in pSnap.child("items").children) {
                                val h = itSnap.child("hash").getValue(String::class.java)?.trim()?.lowercase(Locale.ENGLISH).orEmpty()
                                val url = itSnap.child("cloudUrl").getValue(String::class.java)?.trim().orEmpty()
                                val em = itSnap.child("emoji").getValue(String::class.java)?.trim().orEmpty()
                                val ext = itSnap.child("ext").getValue(String::class.java)?.trim()?.lowercase(Locale.ENGLISH)
                                    ?.takeIf { e -> e in setOf("webp", "gif", "png") } ?: "webp"
                                if (h.equals(stickerHash, true)) hashMatched = true
                                val lf = if (h.isNotBlank()) findCachedStickerByHash(app, h) else null
                                if (lf != null || url.startsWith("http")) {
                                    entries.add(SheetStickerEntry(h, lf, url, em, ext))
                                }
                            }
                            if (entries.isNotEmpty() && ((targetPackId.isNotBlank() && pid == targetPackId) || hashMatched)) {
                                found = ResolvedPackView(pid, pName, pAuthor, isStickerPackInstalled(app, pid), entries)
                                break
                            }
                        }
                        bindPackIntoSheet(found)
                    }
                    override fun onCancelled(error: DatabaseError) {
                        if (pDlg.isShowing) bindPackIntoSheet(null)
                    }
                })
            } else {
                bindPackIntoSheet(null)
            }
        }

        pDlg.setContentView(backdrop)
        pDlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        }
        sheet.translationY = halfSheetH.toFloat()
        pDlg.show()
        sheet.animate().translationY(0f).setDuration(230L).setInterpolator(DecelerateInterpolator(1.6f)).start()
    }
}
