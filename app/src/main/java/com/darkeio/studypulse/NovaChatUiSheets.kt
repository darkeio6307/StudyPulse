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
import android.graphics.drawable.LayerDrawable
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
import com.bumptech.glide.Glide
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
import java.util.concurrent.CopyOnWriteArrayList
import com.darkeio.studypulse.NovaChatEngine.CHAT_IMAGE_COMPRESS_THRESHOLD_BYTES
import com.darkeio.studypulse.NovaChatMediaEngine.CHAT_WALLPAPER_PRESETS
import com.darkeio.studypulse.NovaChatMediaEngine.ChatWallpaperConfig
import com.darkeio.studypulse.NovaChatMediaEngine.applyChatWallpaper
import com.darkeio.studypulse.NovaChatMediaEngine.applyChatWallpaperLocallyOnly
import com.darkeio.studypulse.NovaChatEngine.chatWallpaperListeners
import com.darkeio.studypulse.NovaChatMediaEngine.formatChatWallpaperLabel
import com.darkeio.studypulse.NovaChatMediaEngine.getChatWallpaperConfig
import com.darkeio.studypulse.NovaChatMediaEngine.ChatBubbleConfig
import com.darkeio.studypulse.NovaChatMediaEngine.CHAT_BUBBLE_STYLES
import com.darkeio.studypulse.NovaChatMediaEngine.CHAT_CHROME_STYLES
import com.darkeio.studypulse.NovaChatMediaEngine.ChatChromeOverlayDrawable
import com.darkeio.studypulse.NovaChatMediaEngine.SculptedChatChromeDrawable
import com.darkeio.studypulse.NovaChatMediaEngine.SculptedSendButtonDrawable
import com.darkeio.studypulse.NovaChatMediaEngine.ChatBubbleColorWheelView
import com.darkeio.studypulse.NovaChatMediaEngine.NovaChatBubbleDrawable
import com.darkeio.studypulse.NovaChatMediaEngine.applyChatBubbleStyle
import com.darkeio.studypulse.NovaChatEngine.chatBubbleStyleListeners
import com.darkeio.studypulse.NovaChatMediaEngine.formatChatBubbleStyleLabel
import com.darkeio.studypulse.NovaChatMediaEngine.formatChatChromeLabel
import com.darkeio.studypulse.NovaChatMediaEngine.getChatBubbleConfig
import com.darkeio.studypulse.NovaChatMediaEngine.normalizeChromeMode
import com.darkeio.studypulse.NovaChatMediaEngine.normalizeChromeStyleId
import com.darkeio.studypulse.NovaChatMediaEngine.resolveChatChromeStyle
import com.darkeio.studypulse.NovaChatAgreementEngine.AgreementBannerState
import com.darkeio.studypulse.NovaChatAgreementEngine.buildAgreementMessageCardView
import com.darkeio.studypulse.NovaChatAgreementEngine.chatAgreementListeners
import com.darkeio.studypulse.NovaChatAgreementEngine.completeAgreementToday
import com.darkeio.studypulse.NovaChatAgreementEngine.evaluateActiveBannerAndDeadlines
import com.darkeio.studypulse.NovaChatAgreementEngine.getAgreementsWith
import com.darkeio.studypulse.NovaChatAgreementEngine.openContractDetailSheet
import com.darkeio.studypulse.NovaChatAgreementEngine.openCreateAgreementSheet
import com.darkeio.studypulse.NovaChatAgreementEngine.populateAgreementsTabList
import com.darkeio.studypulse.NovaChatAgreementEngine.sendAgreementReminderPing
import com.darkeio.studypulse.NovaChatAgreementEngine.signAgreement
import com.darkeio.studypulse.NovaChatEngine.consumeUnreadReactionMsgId
import com.darkeio.studypulse.NovaChatEngine.getUnreadReactionMsgIdsFor
import com.darkeio.studypulse.NovaChatStickersEngine.loadSmoothGifIntoImageView
import com.darkeio.studypulse.NovaChatMediaEngine.resolveBubbleStylePalette
import com.darkeio.studypulse.NovaChatMediaEngine.resolveQuoteGlassPalette
import com.darkeio.studypulse.NovaChatMediaEngine.TG_QUOTE_THEMES
import com.darkeio.studypulse.NovaChatMediaEngine.TG_QUOTE_ICONS
import com.darkeio.studypulse.NovaChatMediaEngine.TgQuoteCardDrawable
import com.darkeio.studypulse.NovaChatMediaEngine.TgQuoteSwatchDrawable
import com.darkeio.studypulse.NovaChatMediaEngine.TgQuoteIconDrawable
import com.darkeio.studypulse.NovaChatMediaEngine.openImageCropEditorDialog
import com.darkeio.studypulse.NovaChatMediaEngine.openImageDrawEditorDialog
import com.darkeio.studypulse.NovaChatMediaEngine.prepareChatWallpaperPhotoFile
import com.darkeio.studypulse.NovaChatEngine.CHAT_MEDIA_MAX_SELECT
import com.darkeio.studypulse.NovaChatEngine.CHAT_RAW_FILE_MAX_BYTES
import com.darkeio.studypulse.NovaChatStickersEngine.EMOJI_CATEGORIES
import com.darkeio.studypulse.NovaChatStickersEngine.getRecentEmojis
import com.darkeio.studypulse.NovaChatStickersEngine.prewarmStickerThumbsAsync
import com.darkeio.studypulse.NovaChatStickersEngine.recordRecentEmoji
import com.darkeio.studypulse.NovaChatStickersEngine.ChatQuoteFlashSpan
import com.darkeio.studypulse.NovaChatMediaEngine.ChatVoiceRecorder
import com.darkeio.studypulse.NovaChatMediaEngine.ChatWallpaperView
import com.darkeio.studypulse.NovaChatMediaEngine.CircularProgressRingView
import com.darkeio.studypulse.NovaChatMediaEngine.DustDisintegrateView
import com.darkeio.studypulse.NovaChatEngine.HIDDEN_ACCESS_BOTH
import com.darkeio.studypulse.NovaChatEngine.HIDDEN_ACCESS_CODE_ONLY
import com.darkeio.studypulse.NovaChatEngine.HIDDEN_ACCESS_PULL_ONLY
import com.darkeio.studypulse.NovaChatEngine.LOCK_MODE_BIO_AND_PIN
import com.darkeio.studypulse.NovaChatEngine.LOCK_MODE_BIO_OR_PIN
import com.darkeio.studypulse.NovaChatEngine.LOCK_MODE_PIN_ONLY
import com.darkeio.studypulse.NovaChatMediaEngine.VoiceWaveformView
import com.darkeio.studypulse.NovaChatEngine.activeChatRefreshListeners
import com.darkeio.studypulse.NovaChatEngine.activeChatStatusListeners
import com.darkeio.studypulse.NovaChatEngine.activeOpenChatFriendUid
import com.darkeio.studypulse.NovaChatMediaEngine.activeVoiceDurMs
import com.darkeio.studypulse.NovaChatMediaEngine.activeVoiceMsgId
import com.darkeio.studypulse.NovaChatMediaEngine.activeVoicePlaying
import com.darkeio.studypulse.NovaChatMediaEngine.activeVoicePosMs
import com.darkeio.studypulse.NovaChatMediaEngine.activeVoiceSpeed
import com.darkeio.studypulse.NovaChatStickersEngine.applyCustomEmojisToEditable
import com.darkeio.studypulse.NovaChatEngine.attachEphemeralChatBridgeListener
import com.darkeio.studypulse.NovaChatStickersEngine.buildRichChatTextWithCustomEmojis
import com.darkeio.studypulse.NovaChatEngine.canDeleteMessageForEveryone
import com.darkeio.studypulse.NovaChatMediaEngine.GalleryMediaItem
import com.darkeio.studypulse.NovaChatMediaEngine.LiveCameraPreviewView
import com.darkeio.studypulse.NovaChatMediaEngine.VideoMetaInfo
import com.darkeio.studypulse.NovaChatEngine.cancelMediaTransferNow
import com.darkeio.studypulse.NovaChatEngine.cancelledMediaTransfers
import com.darkeio.studypulse.NovaChatMediaEngine.formatVideoDurationShort
import com.darkeio.studypulse.NovaChatMediaEngine.hasGalleryReadPermission
import com.darkeio.studypulse.NovaChatMediaEngine.queryRecentGalleryMediaAsync
import com.darkeio.studypulse.NovaChatMediaEngine.resolveLocalVideoMeta
import com.darkeio.studypulse.NovaChatMediaEngine.resolveVideoMetaAsync
import com.darkeio.studypulse.NovaChatMediaEngine.buildCloudinaryVideoPosterUrl
import com.darkeio.studypulse.NovaChatMediaEngine.extractVideoThumbAsync
import com.darkeio.studypulse.NovaChatMediaEngine.getCachedVideoThumbFile
import com.darkeio.studypulse.NovaChatMediaEngine.getCachedVideoThumbFileFast
import com.darkeio.studypulse.NovaChatMediaEngine.imageDimCache
import com.darkeio.studypulse.NovaChatMediaEngine.prewarmVisibleMediaMetaAsync
import com.darkeio.studypulse.NovaChatMediaEngine.resolveLocalImageDimsAsync
import com.darkeio.studypulse.NovaChatMediaEngine.videoMetaCache
import com.darkeio.studypulse.NovaChatEngine.canonicalChatKey
import com.darkeio.studypulse.NovaChatEngine.changeAndSyncChatFont
import com.darkeio.studypulse.NovaChatEngine.chatDayBucket
import com.darkeio.studypulse.NovaChatEngine.chatFontChangeListeners
import com.darkeio.studypulse.NovaChatEngine.chatPinListeners
import com.darkeio.studypulse.NovaChatEngine.chatScreenshotListeners
import com.darkeio.studypulse.NovaChatMediaEngine.classifyChatMediaType
import com.darkeio.studypulse.NovaChatEngine.clearChatNotificationForFriend
import com.darkeio.studypulse.NovaChatEngine.clearLocalChatWith
import com.darkeio.studypulse.NovaChatStickersEngine.containsPossibleEmojiChar
import com.darkeio.studypulse.NovaChatStickersEngine.countPureShortEmojiMessage
import com.darkeio.studypulse.NovaChatMediaEngine.cycleVoicePlaybackSpeed
import com.darkeio.studypulse.NovaChatEngine.deleteMessagesWithSync
import com.darkeio.studypulse.NovaChatMediaEngine.downloadAlbumLocallyAsync
import com.darkeio.studypulse.NovaChatMediaEngine.downloadMediaMessageLocallyAsync
import com.darkeio.studypulse.NovaChatEngine.editLocalAndBridgeMessage
import com.darkeio.studypulse.NovaChatStickersEngine.TelegramReactionBurstView
import com.darkeio.studypulse.NovaChatStickersEngine.ensureIosEmojiFontReadyAsync
import com.darkeio.studypulse.NovaChatStickersEngine.getIosEmojiTypeface
import com.darkeio.studypulse.NovaChatStickersEngine.iosEmojiReadyListeners
import com.darkeio.studypulse.NovaChatStickersEngine.extractFirstUrlFromText
import com.darkeio.studypulse.NovaChatEngine.forcePullChatInboxOnce
import com.darkeio.studypulse.NovaChatEngine.retryUnsentMessagesFor
import com.darkeio.studypulse.NovaChatEngine.formatChatClockTime
import com.darkeio.studypulse.NovaChatEngine.formatChatDayDivider
import com.darkeio.studypulse.NovaChatEngine.formatChatLockModeLabel
import com.darkeio.studypulse.NovaChatEngine.formatFriendLastSeen
import com.darkeio.studypulse.NovaChatEngine.formatHiddenAccessModeLabel
import com.darkeio.studypulse.NovaChatMediaEngine.formatMediaSizeShort
import com.darkeio.studypulse.NovaChatMediaEngine.formatVoiceDurationShort
import com.darkeio.studypulse.NovaChatEngine.forwardMessagesToFriends
import com.darkeio.studypulse.NovaChatEngine.getChatDraftFor
import com.darkeio.studypulse.NovaChatEngine.getChatFontKeyLocal
import com.darkeio.studypulse.NovaChatEngine.DEFAULT_CHAT_FONT_SIZE_SP
import com.darkeio.studypulse.NovaChatEngine.getChatFontSizeSpLocal
import com.darkeio.studypulse.NovaChatEngine.setChatFontSizeSpLocal
import com.darkeio.studypulse.NovaChatEngine.getChatLockMode
import com.darkeio.studypulse.NovaChatEngine.getChatLockPin
import com.darkeio.studypulse.NovaChatEngine.getChatTypingRef
import com.darkeio.studypulse.NovaChatEngine.getHiddenAccessMode
import com.darkeio.studypulse.NovaChatEngine.getHiddenChatSecretCode
import com.darkeio.studypulse.NovaChatEngine.getLocalMessagesWith
import com.darkeio.studypulse.NovaChatEngine.getPinnedMessageIdFor
import com.darkeio.studypulse.NovaChatEngine.getPinnedMessageIdsFor
import com.darkeio.studypulse.NovaChatEngine.isMessagePinnedFor
import com.darkeio.studypulse.NovaChatEngine.pinChatMessage
import com.darkeio.studypulse.NovaChatEngine.pinChatShortcutToHomeScreen
import com.darkeio.studypulse.NovaChatEngine.unpinAllChatMessages
import com.darkeio.studypulse.NovaChatEngine.unpinChatMessage
import com.darkeio.studypulse.NovaChatEngine.getTopVipReactionEmojis
import com.darkeio.studypulse.NovaChatStickersEngine.extractPureShortEmojiTokens
import com.darkeio.studypulse.NovaChatStickersEngine.hasMarkdownSyntaxForPrompt
import com.darkeio.studypulse.NovaChatStickersEngine.hasRichBlockSyntaxFast
import com.darkeio.studypulse.NovaChatEngine.isChatHydratedInMem
import com.darkeio.studypulse.NovaChatEngine.isChatLightTheme
import com.darkeio.studypulse.NovaChatEngine.isChatScreenshotBlocked
import com.darkeio.studypulse.NovaChatEngine.isChatSoundEnabled
import com.darkeio.studypulse.NovaChatEngine.isFriendChatHidden
import com.darkeio.studypulse.NovaChatEngine.isFriendChatLocked
import com.darkeio.studypulse.NovaChatEngine.isFriendChatMuted
import com.darkeio.studypulse.NovaChatStickersEngine.isPureShortEmojiMessage
import com.darkeio.studypulse.NovaChatEngine.loadAvailableChatFonts
import com.darkeio.studypulse.NovaChatEngine.loadAvailableHindiChatFonts
import com.darkeio.studypulse.NovaChatEngine.splitDualChatFontKey
import com.darkeio.studypulse.NovaChatEngine.combineDualChatFontKey
import com.darkeio.studypulse.NovaChatEngine.formatChatFontDisplayLabel
import com.darkeio.studypulse.NovaChatEngine.markChatReadWith
import com.darkeio.studypulse.NovaChatEngine.mediaPickerLauncherHook
import com.darkeio.studypulse.NovaChatEngine.mediaProgressListeners
import com.darkeio.studypulse.NovaChatEngine.mediaTransferErrors
import com.darkeio.studypulse.NovaChatEngine.mediaTransferLabel
import com.darkeio.studypulse.NovaChatEngine.mediaTransferIsDownload
import com.darkeio.studypulse.NovaChatEngine.mediaTransferProgress
import com.darkeio.studypulse.NovaChatMediaEngine.openAlbumGalleryViewer
import com.darkeio.studypulse.NovaChatMediaEngine.openChatMediaViewer
import com.darkeio.studypulse.NovaChatMediaEngine.openViewOnceMediaViewer
import com.darkeio.studypulse.NovaChatEngine.parseReactionsMap
import com.darkeio.studypulse.NovaChatMediaEngine.parseWaveformBars
import com.darkeio.studypulse.NovaChatEngine.pendingMediaPickerTarget
import com.darkeio.studypulse.NovaChatEngine.pinOrUnpinChatMessage
import com.darkeio.studypulse.NovaChatEngine.playChatSoundFx
import com.darkeio.studypulse.NovaChatEngine.prewarmCloudinaryUploadConnectionAsync
import com.darkeio.studypulse.NovaChatMediaEngine.queryUriMeta
import com.darkeio.studypulse.NovaChatEngine.readVipReactionFreqMap
import com.darkeio.studypulse.NovaChatEngine.resolveChatTypeface
import com.darkeio.studypulse.NovaChatMediaEngine.saveMediaFileToGallery
import com.darkeio.studypulse.NovaChatMediaEngine.seekVoicePlayback
import com.darkeio.studypulse.NovaChatEngine.sendAiReplyMessageInFriendChat
import com.darkeio.studypulse.NovaChatEngine.sendDirectMessageToFriend
import com.darkeio.studypulse.NovaChatEngine.setChatDraftFor
import com.darkeio.studypulse.NovaChatEngine.setChatLightTheme
import com.darkeio.studypulse.NovaChatEngine.setChatLockMode
import com.darkeio.studypulse.NovaChatEngine.setChatSoundEnabled
import com.darkeio.studypulse.NovaChatEngine.setEphemeralTypingSignal
import com.darkeio.studypulse.NovaChatEngine.setFriendChatHidden
import com.darkeio.studypulse.NovaChatEngine.setFriendChatLocked
import com.darkeio.studypulse.NovaChatEngine.setFriendChatMuted
import com.darkeio.studypulse.NovaChatEngine.setHiddenAccessMode
import com.darkeio.studypulse.NovaChatEngine.showChangeChatLockPinFlow
import com.darkeio.studypulse.NovaChatEngine.showChatLockPinGate
import com.darkeio.studypulse.NovaChatEngine.showChatSecurityGate
import com.darkeio.studypulse.NovaChatEngine.showSetSecretCodeDialog
import com.darkeio.studypulse.NovaChatMediaEngine.stopVoicePlayback
import com.darkeio.studypulse.NovaChatEngine.toggleAndSyncChatScreenshotBlock
import com.darkeio.studypulse.NovaChatEngine.toggleVipReactionOnMessage
import com.darkeio.studypulse.NovaChatMediaEngine.toggleVoicePlayback
import com.darkeio.studypulse.NovaChatEngine.touchMyPresenceNow
import com.darkeio.studypulse.NovaChatEngine.unreadChatCounts
import com.darkeio.studypulse.NovaChatMediaEngine.uploadAndSendMediaUrisToFriend
import com.darkeio.studypulse.NovaChatStickersEngine.deleteSavedCustomSticker
import com.darkeio.studypulse.NovaChatStickersEngine.ensureTgsPackExtractedAsync
import com.darkeio.studypulse.NovaChatStickersEngine.getRandomTgsReactionBurstFile
import com.darkeio.studypulse.NovaChatStickersEngine.getSavedCustomStickers
import com.darkeio.studypulse.NovaChatStickersEngine.loadTgsIntoLottieView
import com.darkeio.studypulse.NovaChatStickersEngine.openStickerCreatorDialog
import com.darkeio.studypulse.NovaChatStickersEngine.resolveTgsFileForEmoji
import com.darkeio.studypulse.NovaChatStickersEngine.resolveTgsReactionEffectForEmoji
import com.darkeio.studypulse.NovaChatStickersEngine.saveStickerFileToMyLibrary
import com.darkeio.studypulse.NovaChatStickersEngine.StickerPack
import com.darkeio.studypulse.NovaChatStickersEngine.StickerPackItem
import com.darkeio.studypulse.NovaChatStickersEngine.addStickerPackChangeListener
import com.darkeio.studypulse.NovaChatStickersEngine.findCachedStickerByHash
import com.darkeio.studypulse.NovaChatStickersEngine.findStickersMatchingEmojiInput
import com.darkeio.studypulse.NovaChatStickersEngine.getAllStickerPacks
import com.darkeio.studypulse.NovaChatStickersEngine.reorderStickerPackToIndex
import com.darkeio.studypulse.NovaChatStickersEngine.getFavoriteStickerItems
import com.darkeio.studypulse.NovaChatStickersEngine.getRecentStickerItems
import com.darkeio.studypulse.NovaChatStickersEngine.installSharedStickerPackAsync
import com.darkeio.studypulse.NovaChatStickersEngine.isFavoriteSticker
import com.darkeio.studypulse.NovaChatStickersEngine.isStickerPackInstalled
import com.darkeio.studypulse.NovaChatStickersEngine.openCreateStickerPackDialog
import com.darkeio.studypulse.NovaChatStickersEngine.openEditStickerPackDialog
import com.darkeio.studypulse.NovaChatStickersEngine.openPickPackForStickerDialog
import com.darkeio.studypulse.NovaChatStickersEngine.openSharedStickerPackPreviewDialog
import com.darkeio.studypulse.NovaChatStickersEngine.openStickerPacksManagerSheet
import com.darkeio.studypulse.NovaChatStickersEngine.importStickerPackFromZipUri
import com.darkeio.studypulse.NovaChatStickersEngine.openImportStickerZipDialog
import com.darkeio.studypulse.NovaChatStickersEngine.openTelegramStickerPackSheet
import com.darkeio.studypulse.NovaChatEngine.captureLocalizedBlurBackdropSnapshot
import com.darkeio.studypulse.NovaChatEngine.createLocalizedFrostedGlassDrawable
import com.darkeio.studypulse.NovaChatEngine.LiveFrostedGlassDrawable
import com.darkeio.studypulse.NovaChatMediaEngine.prewarmAllChatWallpapersAsync
import com.darkeio.studypulse.NovaChatStickersEngine.removeStickerPackChangeListener
import com.darkeio.studypulse.NovaChatStickersEngine.toggleFavoriteSticker
import com.darkeio.studypulse.NovaChatStickersEngine.uploadAndSendStickerFileToFriend
import com.darkeio.studypulse.NovaChatStickersEngine.GifItem
import com.darkeio.studypulse.NovaChatStickersEngine.attachGifApiConfigSync
import com.darkeio.studypulse.NovaChatStickersEngine.fetchGifsAsync
import com.darkeio.studypulse.NovaChatStickersEngine.getFavoriteGifItems
import com.darkeio.studypulse.NovaChatStickersEngine.getRecentGifItems
import com.darkeio.studypulse.NovaChatStickersEngine.isFavoriteGif
import com.darkeio.studypulse.NovaChatStickersEngine.openGifApiConfigEditorDialog
import com.darkeio.studypulse.NovaChatStickersEngine.sendGifMessageToFriend
import com.darkeio.studypulse.NovaChatStickersEngine.toggleFavoriteGif
import com.darkeio.studypulse.NovaChatStickersEngine.loadStickerIntoImageView
import com.darkeio.studypulse.NovaChatStickersEngine.syncStickerPacksFromCloudAsync
import com.darkeio.studypulse.NovaChatStickersEngine.uploadAndSendStickerPackToFriend
import com.darkeio.studypulse.NovaChatMediaEngine.uploadAndSendVoiceNoteToFriend
import com.darkeio.studypulse.NovaChatEngine.voicePlaybackListeners
import com.darkeio.studypulse.NovaFriendZone.DirectChatMessage
import com.darkeio.studypulse.NovaFriendZone.FriendProfile
import com.darkeio.studypulse.NovaFriendZone.activeChatOnForegroundResume
import com.darkeio.studypulse.NovaFriendZone.blockUser
import com.darkeio.studypulse.NovaFriendZone.cleanProfileSongTitle
import com.darkeio.studypulse.NovaFriendZone.fetchFriendProfileOnce
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.darkeio.studypulse.NovaFriendZone.friendProfiles
import com.darkeio.studypulse.NovaFriendZone.getFriendsList
import com.darkeio.studypulse.NovaFriendZone.friendZonePendingRefresh
import com.darkeio.studypulse.NovaFriendZone.inviteFriendToRoom
import com.darkeio.studypulse.NovaFriendZone.ioExec
import com.darkeio.studypulse.NovaFriendZone.isAppInForeground
import com.darkeio.studypulse.NovaFriendZone.mainHandler
import com.darkeio.studypulse.NovaFriendZone.observeFriendProfile
import com.darkeio.studypulse.NovaFriendZone.profileChangeListeners
import com.darkeio.studypulse.NovaFriendZone.pushMyProfileAndPresence
import com.darkeio.studypulse.NovaFriendZone.removeFriend
import com.darkeio.studypulse.NovaFriendZone.resolveAndToggleFriendProfileSong
import com.darkeio.studypulse.NovaFriendZone.resolveMyPhotoUrl
import com.darkeio.studypulse.NovaFriendZone.resolveMyUid
import com.darkeio.studypulse.NovaFriendZone.safeKey
import com.darkeio.studypulse.NovaFriendZone.scheduleUiNotify

/**
 * NovaChatUi — 144Hz Native Virtualized ListView Chat Screen (Zero-Lag, Zero Extra Dependencies)
 * - Virtualized ListView (stackFromBottom = true) + bounded LruCache(48) row cache
 * - O(1) direct send append, O(1) in-place tick/reaction updates, zero-jump scroll-to-top history
 * - Telegram-exact Quote Highlight + Side-Tap Action Menu on Media/File/Song/Text rows
 */


/**
 * Shared live session bridge for modular NovaChatUi split files
 * (NovaChatUi.kt + NovaChatUiSheets.kt + NovaChatUiMedia.kt).
 */
internal class NovaChatUiContext(
    val activity: Activity,
    val friend: FriendProfile,
    val myUid: String,
    val myUidKey: String,
    val fKey: String,
    val chatKey: String,
    val d: Float,
    val ACCENT_BLUE: Int,
    val ACCENT_SKY: Int,
    val GREEN: Int,
    val dlg: Dialog,
    val rootFrame: FrameLayout,
    val etMsg: EditText,
    val etChatSearch: EditText,
    val roomLyricsKineticView: RoomKineticLyricsView,
    val rowViewCache: LruCache<String, Pair<String, LinearLayout>>,
    private val getIsLight: () -> Boolean,
    private val setIsLight: (Boolean) -> Unit,
    private val getLastSysTop: () -> Int,
    private val getLastNavBottom: () -> Int,
    private val getLastEffBottom: () -> Int,
    private val getActiveChatBubbleCfg: () -> ChatBubbleConfig,
    private val getActiveChatFontKey: () -> String,
    private val setActiveChatFontKey: (String) -> Unit,
    private val getActiveChatTypeface: () -> Typeface,
    private val setActiveChatTypeface: (Typeface) -> Unit,
    private val getActiveChatFontSizeSp: () -> Float,
    private val setActiveChatFontSizeSp: (Float) -> Unit,
    private val getOpenBubbleStudioInitialTab: () -> Int,
    private val setOpenBubbleStudioInitialTab: (Int) -> Unit,
    private val getActiveProfileDismissCb: () -> (() -> Unit)?,
    private val setActiveProfileDismissCb: ((() -> Unit)?) -> Unit,
    private val getAgreementUiVersion: () -> Int,
    private val setAgreementUiVersion: (Int) -> Unit,
    private val getActiveSearchDateBucket: () -> Int?,
    private val setActiveSearchDateBucket: (Int?) -> Unit,
    private val getActiveSearchDateLabel: () -> String,
    private val setActiveSearchDateLabel: (String) -> Unit,
    private val getEmojiTrayOpen: () -> Boolean,
    private val getActiveReplyTarget: () -> DirectChatMessage?,
    private val getActiveReplyCustomQuote: () -> String?,
    private val getHasCompletedInitialRender: () -> Boolean,
    private val setHasCompletedInitialRender: (Boolean) -> Unit,
    private val getAppendSentMsgHook: () -> ((DirectChatMessage) -> Unit)?,
    private val getOpenTelegramAttachSheetFn: () -> ((List<Uri>, ((List<Uri>) -> Unit)?) -> Unit)?,
    private val getRefreshAgreementBannerCb: () -> (() -> Unit)?,
    private val springTapFn: (View, Float) -> Unit,
    private val colTextPrimaryFn: () -> Int,
    private val colTextSubFn: () -> Int,
    private val colHeaderBgFn: () -> IntArray,
    private val colHeaderStrokeFn: () -> Int,
    private val colIconPillBgFn: () -> Int,
    private val colIconTintFn: () -> Int,
    private val colMenuBgFn: () -> Int,
    private val colDatePillBgFn: () -> Int,
    private val colDatePillFgFn: () -> Int,
    private val syncComposerActionGlyphFn: () -> Unit,
    private val resolveReplySenderLabelFn: (DirectChatMessage) -> String,
    private val resolveReplyPreviewLineFn: (DirectChatMessage) -> String,
    private val setReplyTargetFn: (DirectChatMessage?, Boolean, String?) -> Unit,
    private val showGlassConfirmSheetFn: (String, String, String, Int, Int, () -> Unit) -> Unit,
    private val populateEmojiTrayFn: () -> Unit,
    private val handleChatSongToggleFn: (NovaTrack) -> Unit,
    private val rebuildOverflowMenuFn: () -> Unit,
    private val applyThemeChromeFn: () -> Unit,
    private val renderChatMessagesFn: (Boolean) -> Unit,
    private val getFreshMessageByIdFn: (String) -> DirectChatMessage?,
    private val getMyReactionInMapFn: (Map<String, String>) -> String?,
    private val exitMultiSelectModeFn: () -> Unit,
    private val applyVipReactionWithEffectFn: (String, String, View?) -> Unit,
    private val showSmartDeleteMessagesSheetFn: (List<DirectChatMessage>) -> Unit,
    private val jumpToAndHighlightQuotedMessageFn: (String, String, Boolean) -> Unit,
    private val resolvePinnedMessageThumbAnyFn: (DirectChatMessage) -> Any?,
    private val resolveActivePinnedMessagesOrderedFn: () -> List<DirectChatMessage>,
    private val openMediaWithTgMenuFn: (DirectChatMessage, Int) -> Unit,
    private val runChatSearchFn: (String) -> Unit
) {
    var isLight: Boolean
        get() = getIsLight()
        set(v) = setIsLight(v)

    val lastSysTop: Int get() = getLastSysTop()
    val lastNavBottom: Int get() = getLastNavBottom()
    val lastEffBottom: Int get() = getLastEffBottom()

    val activeChatBubbleCfg: ChatBubbleConfig get() = getActiveChatBubbleCfg()

    var activeChatFontKey: String
        get() = getActiveChatFontKey()
        set(v) = setActiveChatFontKey(v)

    var activeChatTypeface: Typeface
        get() = getActiveChatTypeface()
        set(v) = setActiveChatTypeface(v)

    var activeChatFontSizeSp: Float
        get() = getActiveChatFontSizeSp()
        set(v) = setActiveChatFontSizeSp(v)

    var openBubbleStudioInitialTab: Int
        get() = getOpenBubbleStudioInitialTab()
        set(v) = setOpenBubbleStudioInitialTab(v)

    var activeProfileDismissCb: (() -> Unit)?
        get() = getActiveProfileDismissCb()
        set(v) = setActiveProfileDismissCb(v)

    var agreementUiVersion: Int
        get() = getAgreementUiVersion()
        set(v) = setAgreementUiVersion(v)

    var activeSearchDateBucket: Int?
        get() = getActiveSearchDateBucket()
        set(v) = setActiveSearchDateBucket(v)

    var activeSearchDateLabel: String
        get() = getActiveSearchDateLabel()
        set(v) = setActiveSearchDateLabel(v)

    val emojiTrayOpen: Boolean get() = getEmojiTrayOpen()
    val activeReplyTarget: DirectChatMessage? get() = getActiveReplyTarget()
    val activeReplyCustomQuote: String? get() = getActiveReplyCustomQuote()

    var hasCompletedInitialRender: Boolean
        get() = getHasCompletedInitialRender()
        set(v) = setHasCompletedInitialRender(v)

    val appendSentMsgHook: ((DirectChatMessage) -> Unit)? get() = getAppendSentMsgHook()
    val openTelegramAttachSheetFn: ((List<Uri>, ((List<Uri>) -> Unit)?) -> Unit)? get() = getOpenTelegramAttachSheetFn()
    val refreshAgreementBannerCb: (() -> Unit)? get() = getRefreshAgreementBannerCb()

    fun dp(v: Int): Int = (v * d).toInt()
    fun springTap(v: View, down: Float = 0.92f) = springTapFn(v, down)
    fun colTextPrimary(): Int = colTextPrimaryFn()
    fun colTextSub(): Int = colTextSubFn()
    fun colHeaderBg(): IntArray = colHeaderBgFn()
    fun colHeaderStroke(): Int = colHeaderStrokeFn()
    fun colIconPillBg(): Int = colIconPillBgFn()
    fun colIconTint(): Int = colIconTintFn()
    fun colMenuBg(): Int = colMenuBgFn()
    fun colDatePillBg(): Int = colDatePillBgFn()
    fun colDatePillFg(): Int = colDatePillFgFn()
    fun syncComposerActionGlyph() = syncComposerActionGlyphFn()
    fun resolveReplySenderLabel(m: DirectChatMessage): String = resolveReplySenderLabelFn(m)
    fun resolveReplyPreviewLine(m: DirectChatMessage): String = resolveReplyPreviewLineFn(m)
    fun setReplyTarget(target: DirectChatMessage?, openKeyboard: Boolean = true, customQuote: String? = null) =
        setReplyTargetFn(target, openKeyboard, customQuote)
    fun showGlassConfirmSheet(
        title: String,
        subtitle: String,
        confirmLabel: String,
        confirmBg: Int,
        confirmTextCol: Int,
        onConfirm: () -> Unit
    ) = showGlassConfirmSheetFn(title, subtitle, confirmLabel, confirmBg, confirmTextCol, onConfirm)
    fun populateEmojiTray() = populateEmojiTrayFn()
    fun handleChatSongToggle(trkObj: NovaTrack) = handleChatSongToggleFn(trkObj)
    fun rebuildOverflowMenu() = rebuildOverflowMenuFn()
    fun applyThemeChrome() = applyThemeChromeFn()
    fun renderChatMessages(scrollBottom: Boolean) = renderChatMessagesFn(scrollBottom)
    fun getFreshMessageById(msgId: String): DirectChatMessage? = getFreshMessageByIdFn(msgId)
    fun getMyReactionInMap(rMap: Map<String, String>): String? = getMyReactionInMapFn(rMap)
    fun exitMultiSelectMode() = exitMultiSelectModeFn()
    fun applyVipReactionWithEffect(msgId: String, emojiUnicode: String, explicitAnchor: View? = null) =
        applyVipReactionWithEffectFn(msgId, emojiUnicode, explicitAnchor)
    fun showSmartDeleteMessagesSheet(targetMsgs: List<DirectChatMessage>) = showSmartDeleteMessagesSheetFn(targetMsgs)
    fun jumpToAndHighlightQuotedMessage(targetMsgId: String, quotedSnippet: String, isPartialQuote: Boolean) =
        jumpToAndHighlightQuotedMessageFn(targetMsgId, quotedSnippet, isPartialQuote)
    fun resolvePinnedMessageThumbAny(m: DirectChatMessage): Any? = resolvePinnedMessageThumbAnyFn(m)
    fun resolveActivePinnedMessagesOrdered(): List<DirectChatMessage> = resolveActivePinnedMessagesOrderedFn()
    fun openMediaWithTgMenu(m: DirectChatMessage, albumIdx: Int = -1) = openMediaWithTgMenuFn(m, albumIdx)
    fun runChatSearch(queryRaw: String) = runChatSearchFn(queryRaw)
}


@SuppressLint("SetTextI18n", "ClickableViewAccessibility")
        internal fun NovaChatUiContext.openQuickShareSongSheet() {
    val sDlg = Dialog(activity)
    sDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val sheet = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
            else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
        ).apply {
            val r = dp(24).toFloat()
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            setStroke(dp(1), colHeaderStroke())
        }
        setPadding(dp(16), dp(10), dp(16), dp(18))
    }
    sheet.addView(View(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
        background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(colTextSub()) }
    })
    val headR = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    headR.addView(TextView(activity).apply {
        text = "Share a Song"
        setTextColor(colTextPrimary()); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    })
    headR.addView(FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
        addView(ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
            setImageDrawable(FzGlyph("close", colIconTint()))
        })
        setOnClickListener { sDlg.dismiss() }
    })
    sheet.addView(headR)

    val etSongQ = EditText(activity).apply {
        hint = "Search any song or artist..."
        setHintTextColor(colTextSub()); setTextColor(colTextPrimary()); textSize = 13.8f; setSingleLine(true)
        background = GradientDrawable().apply {
            cornerRadius = dp(16).toFloat(); setColor(colIconPillBg()); setStroke(dp(1), colHeaderStroke())
        }
        setPadding(dp(14), dp(10), dp(14), dp(10))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(10); bottomMargin = dp(10)
        }
    }
    sheet.addView(etSongQ)

    val resultsCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    val scrollSongs = ScrollView(activity).apply {
        isVerticalScrollBarEnabled = false
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(310))
        addView(resultsCol)
    }
    sheet.addView(scrollSongs)

    fun sendPickedTrack(trk: NovaTrack) {
        sDlg.dismiss()
        val rRef = activeReplyTarget
        val rQ = activeReplyCustomQuote
        if (rRef != null || rQ != null) setReplyTarget(null, openKeyboard = false)
        playChatSoundFx(activity, isSend = true)
        val sent = sendDirectMessageToFriend(
            ctx = activity,
            friend = friend,
            text = "",
            song = trk,
            replyToId = rRef?.id.orEmpty(),
            replyToSender = rRef?.let { resolveReplySenderLabel(it) }.orEmpty(),
            replyToPreview = rQ ?: rRef?.let { resolveReplyPreviewLine(it) }.orEmpty(),
            replyIsQuote = rQ != null,
            skipOpenChatNotify = true
        )
        appendSentMsgHook?.invoke(sent)
    }

    fun makeSongPickRow(trk: NovaTrack, badge: String = ""): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat(); setColor(colIconPillBg()); setStroke(dp(1), colHeaderStroke())
        }
        setPadding(dp(9), dp(8), dp(10), dp(8))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
        val ivArt = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(10) }
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(10).toFloat()) }
            }
            clipToOutline = true
        }
        if (!trk.artworkUrl.isNullOrBlank()) {
            try { Glide.with(activity).load(trk.artworkUrl).override(110, 110).centerCrop().into(ivArt) } catch (_: Throwable) {}
        } else {
            ivArt.setBackgroundColor(ACCENT_BLUE); ivArt.setImageDrawable(FzGlyph("music_note", Color.WHITE))
        }
        val tc = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        if (badge.isNotBlank()) {
            tc.addView(TextView(activity).apply {
                text = badge; setTextColor(GREEN); textSize = 9.5f; setTypeface(null, Typeface.BOLD)
            })
        }
        tc.addView(TextView(activity).apply {
            text = trk.title; setTextColor(colTextPrimary()); textSize = 13.6f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        tc.addView(TextView(activity).apply {
            text = trk.artist.ifBlank { "NovaMusic" }; setTextColor(colTextSub()); textSize = 11.2f
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        val sendIc = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#38BDF8"), ACCENT_BLUE)).apply {
                shape = GradientDrawable.OVAL
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                setImageDrawable(FzGlyph("send", Color.WHITE))
            })
        }
        addView(ivArt); addView(tc); addView(sendIc)
        setOnClickListener { sendPickedTrack(trk) }
    }.also { springTap(it, 0.96f) }

    fun renderDefaultSongs() {
        resultsCol.removeAllViews()
        val curTrk = NovaMusicEngine.currentTrack
        if (curTrk != null) {
            resultsCol.addView(makeSongPickRow(curTrk, "NOW PLAYING"))
        } else {
            resultsCol.addView(TextView(activity).apply {
                text = "Type a song name above to search & send instantly"
                setTextColor(colTextSub()); textSize = 12.2f; gravity = Gravity.CENTER
                setPadding(dp(12), dp(42), dp(12), dp(42))
            })
        }
    }
    renderDefaultSongs()

    var songSearchSeq = 0
    var songSearchRunnable: Runnable? = null
    etSongQ.addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
        override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
            val q = s?.toString()?.trim().orEmpty()
            songSearchRunnable?.let { mainHandler.removeCallbacks(it) }
            if (q.length < 2) { renderDefaultSongs(); return }
            val seq = ++songSearchSeq
            val task = Runnable {
                NovaMusicEngine.searchOnlineJioSaavnPaged(activity, q, 1) { tracks ->
                    if (!sDlg.isShowing || seq != songSearchSeq) return@searchOnlineJioSaavnPaged
                    resultsCol.removeAllViews()
                    if (tracks.isEmpty()) {
                        resultsCol.addView(TextView(activity).apply {
                            text = "No songs found for \"$q\""
                            setTextColor(colTextSub()); textSize = 12.2f; gravity = Gravity.CENTER
                            setPadding(dp(12), dp(36), dp(12), dp(36))
                        })
                    } else {
                        for (t in tracks.take(14)) resultsCol.addView(makeSongPickRow(t))
                    }
                }
            }
            songSearchRunnable = task
            mainHandler.postDelayed(task, 280L)
        }
        override fun afterTextChanged(s: Editable?) {}
    })

    sDlg.setContentView(sheet)
    sDlg.window?.apply {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setGravity(Gravity.BOTTOM)
        setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setDimAmount(0.56f)
    }
    sDlg.show()
}

@SuppressLint("SetTextI18n", "ClickableViewAccessibility")
        internal fun NovaChatUiContext.openForwardFriendsPickerSheet(msgsToForward: List<DirectChatMessage>) {
    val forwardable = msgsToForward.filter { !it.isSystemMsg && !it.isViewOnce }
    if (forwardable.isEmpty()) {
        Toast.makeText(activity, "View Once or system messages cannot be forwarded", Toast.LENGTH_SHORT).show()
        return
    }
    val friendsAll = getFriendsList()
    if (friendsAll.isEmpty()) {
        Toast.makeText(activity, "No friends available to forward", Toast.LENGTH_SHORT).show()
        return
    }
    val chosenUids = LinkedHashSet<String>()
    val fDlg = Dialog(activity)
    fDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val sheet = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
            else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
        ).apply {
            val r = dp(24).toFloat()
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            setStroke(dp(1), colHeaderStroke())
        }
        setPadding(dp(16), dp(12), dp(16), dp(18))
    }
    sheet.addView(View(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
        background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(ACCENT_SKY) }
    })
    val headR = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    headR.addView(TextView(activity).apply {
        text = "Forward ${forwardable.size} message${if (forwardable.size == 1) "" else "s"} to..."
        setTextColor(colTextPrimary()); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    })
    val btnCloseFwd = FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
        addView(ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
            setImageDrawable(FzGlyph("close", colIconTint()))
        })
        setOnClickListener { fDlg.dismiss() }
    }
    headR.addView(btnCloseFwd)
    sheet.addView(headR)

    val etFwdSearch = EditText(activity).apply {
        hint = "Search friends..."
        setHintTextColor(colTextSub()); setTextColor(colTextPrimary()); textSize = 13.5f; setSingleLine(true)
        background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat(); setColor(colIconPillBg()); setStroke(dp(1), colHeaderStroke())
        }
        setPadding(dp(12), dp(9), dp(12), dp(9))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(10); bottomMargin = dp(10)
        }
    }
    sheet.addView(etFwdSearch)

    val listCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    val scrollV = ScrollView(activity).apply {
        isVerticalScrollBarEnabled = false
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(290))
        addView(listCol)
    }
    sheet.addView(scrollV)

    val btnConfirmFwd = TextView(activity).apply {
        text = "Select friends to forward"
        gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13.8f; setTypeface(null, Typeface.BOLD)
        background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(Color.parseColor("#475569")) }
        setPadding(dp(14), dp(12), dp(14), dp(12))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
    }
    springTap(btnConfirmFwd, 0.96f)
    sheet.addView(btnConfirmFwd)

    fun syncConfirmBtn() {
        val n = chosenUids.size
        if (n > 0) {
            btnConfirmFwd.text = "Forward to $n friend${if (n == 1) "" else "s"}"
            btnConfirmFwd.background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(ACCENT_SKY, ACCENT_BLUE)).apply {
                cornerRadius = dp(16).toFloat()
            }
        } else {
            btnConfirmFwd.text = "Select friends to forward"
            btnConfirmFwd.background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(Color.parseColor("#475569")) }
        }
    }

    fun renderFwdFriends(qRaw: String) {
        listCol.removeAllViews()
        val q = qRaw.trim().lowercase(Locale.ENGLISH)
        val filtered = friendsAll.filter { q.isEmpty() || it.name.lowercase(Locale.ENGLISH).contains(q) }
        for (fp in filtered) {
            val isSel = chosenUids.contains(fp.uid)
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (isSel) Color.parseColor("#243B82F6") else colIconPillBg())
                    setStroke(dp(1), if (isSel) ACCENT_SKY else colHeaderStroke())
                }
                setPadding(dp(10), dp(9), dp(10), dp(9))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
            }
            val av = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
                scaleType = ImageView.ScaleType.CENTER_CROP
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, o: Outline) { o.setOval(0, 0, v.width, v.height) }
                }
                clipToOutline = true
            }
            if (fp.photoUrl.startsWith("http")) Glide.with(activity).load(fp.photoUrl).override(96, 96).centerCrop().into(av)
            else { av.setBackgroundColor(ACCENT_BLUE); av.setImageDrawable(FzGlyph("user_avatar", Color.WHITE)) }

            val nmCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }
            nmCol.addView(TextView(activity).apply {
                text = if (fp.uid == friend.uid) "${fp.name} (This Chat)" else fp.name
                setTextColor(colTextPrimary()); textSize = 13.8f; setTypeface(null, Typeface.BOLD)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            nmCol.addView(TextView(activity).apply {
                text = if (fp.isRecentlyOnline()) "Online" else "Friend"
                setTextColor(if (fp.isRecentlyOnline()) GREEN else colTextSub()); textSize = 10.6f
            })

            val chkCircle = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (isSel) ACCENT_BLUE else Color.TRANSPARENT)
                    setStroke(dp(2), if (isSel) ACCENT_SKY else colTextSub())
                }
                if (isSel) {
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER)
                        setImageDrawable(FzGlyph("check", Color.WHITE))
                    })
                }
            }
            row.addView(av); row.addView(nmCol); row.addView(chkCircle)
            row.setOnClickListener {
                if (chosenUids.contains(fp.uid)) chosenUids.remove(fp.uid) else chosenUids.add(fp.uid)
                syncConfirmBtn()
                renderFwdFriends(etFwdSearch.text.toString())
            }
            listCol.addView(row)
        }
    }

    etFwdSearch.addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
        override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) { renderFwdFriends(s?.toString().orEmpty()) }
        override fun afterTextChanged(s: Editable?) {}
    })
    btnConfirmFwd.setOnClickListener {
        if (chosenUids.isEmpty()) return@setOnClickListener
        val targets = friendsAll.filter { it.uid in chosenUids }
        fDlg.dismiss()
        exitMultiSelectMode()
        val cnt = forwardMessagesToFriends(activity, targets, forwardable)
        if (cnt > 0) {
            playChatSoundFx(activity, isSend = true)
            Toast.makeText(activity, "Forwarded to ${targets.size} friend${if (targets.size == 1) "" else "s"}!", Toast.LENGTH_SHORT).show()
        }
    }
    renderFwdFriends("")
    fDlg.setContentView(sheet)
    fDlg.window?.apply {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setGravity(Gravity.BOTTOM)
        setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setDimAmount(0.58f)
    }
    fDlg.show()
}

@SuppressLint("SetTextI18n", "ClickableViewAccessibility")
        internal fun NovaChatUiContext.openVipReactionPickerSheet(msgId: String) {
    val freqMap = readVipReactionFreqMap(activity)
    val allEmojis = EMOJI_CATEGORIES.flatMap { cat -> cat.emojis.map { it.first } }
        .distinct()
        .sortedByDescending { freqMap[it] ?: 0 }
    val rDlg = Dialog(activity)
    rDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val sheet = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
            else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
        ).apply {
            val r = dp(24).toFloat()
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            setStroke(dp(1), colHeaderStroke())
        }
        setPadding(dp(14), dp(12), dp(14), dp(18))
    }
    sheet.addView(View(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
        background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(colTextSub()) }
    })
    sheet.addView(TextView(activity).apply {
        text = "Reactions (${allEmojis.size})"
        setTextColor(colTextPrimary()); textSize = 14.5f; setTypeface(null, Typeface.BOLD)
        setPadding(dp(4), 0, 0, dp(10))
    })
    val sc = ScrollView(activity).apply {
        isVerticalScrollBarEnabled = false
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(280))
    }
    val grid = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    val cols = 7
    var r = 0
    while (r < allEmojis.size) {
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
        }
        for (c in 0 until cols) {
            val idx = r + c
            if (idx < allEmojis.size) {
                val uni = allEmojis[idx]
                val cell = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f)
                    setOnClickListener {
                        rDlg.dismiss()
                        applyVipReactionWithEffect(msgId, uni, null)
                    }
                    addView(TextView(activity).apply {
                        text = uni; textSize = 23f; gravity = Gravity.CENTER
                        typeface = getIosEmojiTypeface(activity) ?: Typeface.DEFAULT
                        includeFontPadding = false
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    })
                }
                springTap(cell, 0.84f)
                row.addView(cell)
            } else {
                row.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f) })
            }
        }
        grid.addView(row)
        r += cols
    }
    sc.addView(grid)
    sheet.addView(sc)
    rDlg.setContentView(sheet)
    rDlg.window?.apply {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setGravity(Gravity.BOTTOM)
        setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setDimAmount(0.55f)
    }
    rDlg.show()
}

@SuppressLint("SetTextI18n", "ClickableViewAccessibility")
        internal fun NovaChatUiContext.openReactionDetailsSheet(msgId: String) {
    val freshMsg = getFreshMessageById(msgId) ?: return
    val rMap = parseReactionsMap(freshMsg.reactionsJson)
    val myCur = getMyReactionInMap(rMap)
    val topVip = getTopVipReactionEmojis(activity, 6)

    val rdDlg = Dialog(activity)
    rdDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val sheet = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
            else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
        ).apply {
            val r = dp(24).toFloat()
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            setStroke(dp(1), colHeaderStroke())
        }
        setPadding(dp(16), dp(12), dp(16), dp(20))
    }
    sheet.addView(View(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12) }
        background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(colTextSub()) }
    })
    sheet.addView(TextView(activity).apply {
        text = if (myCur == null) "Add Your Reaction" else "Reactions"
        setTextColor(colTextPrimary()); textSize = 15.5f; setTypeface(null, Typeface.BOLD)
        setPadding(dp(2), 0, 0, dp(10))
    })

    if (topVip.isNotEmpty()) {
        val quickBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(colIconPillBg()) }
            setPadding(dp(8), dp(7), dp(8), dp(7))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
        }
        for (uni in topVip) {
            val isMineSel = uni == myCur
            val btn = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
                background = if (isMineSel) GradientDrawable().apply {
                    shape = GradientDrawable.OVAL; setColor(Color.argb(46, 37, 99, 235))
                } else null
                addView(TextView(activity).apply {
                    text = uni; textSize = 22f; gravity = Gravity.CENTER; includeFontPadding = false
                    typeface = getIosEmojiTypeface(activity) ?: Typeface.DEFAULT
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                })
                setOnClickListener {
                    rdDlg.dismiss()
                    applyVipReactionWithEffect(msgId, uni, null)
                }
            }
            springTap(btn, 0.82f)
            quickBar.addView(btn)
        }
        val plusBtn = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colMenuBg()) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                setImageDrawable(FzGlyph("plus", colIconTint()))
            })
            setOnClickListener {
                rdDlg.dismiss()
                openVipReactionPickerSheet(msgId)
            }
        }
        springTap(plusBtn, 0.84f)
        quickBar.addView(plusBtn)
        sheet.addView(quickBar)
    }

    val seenUsers = HashSet<String>()
    for ((uKey, em) in rMap) {
        if (em.isBlank()) continue
        val normU = safeKey(uKey)
        if (!seenUsers.add(normU)) continue
        val isSelfR = (normU == myUidKey || uKey == myUid)
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(9), dp(4), dp(9))
            if (isSelfR) {
                setOnClickListener {
                    rdDlg.dismiss()
                    toggleVipReactionOnMessage(activity, friend.uid, msgId, em)
                }
            }
        }
        val txtCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        txtCol.addView(TextView(activity).apply {
            text = if (isSelfR) "You" else friend.name
            setTextColor(colTextPrimary()); textSize = 14f; setTypeface(null, Typeface.BOLD)
        })
        txtCol.addView(TextView(activity).apply {
            text = if (isSelfR) "Tap to remove your reaction" else "Reacted"
            setTextColor(if (isSelfR) Color.parseColor("#EF4444") else colTextSub()); textSize = 11f
        })
        row.addView(txtCol)
        row.addView(TextView(activity).apply {
            text = em; textSize = 22f; gravity = Gravity.CENTER; includeFontPadding = false
            typeface = getIosEmojiTypeface(activity) ?: Typeface.DEFAULT
        })
        sheet.addView(row)
    }

    rdDlg.setContentView(sheet)
    rdDlg.window?.apply {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setGravity(Gravity.BOTTOM)
        setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setDimAmount(0.55f)
    }
    rdDlg.show()
}

@SuppressLint("SetTextI18n", "ClickableViewAccessibility")
        internal fun NovaChatUiContext.openTelegramWallpaperEventPreview(evCfg: ChatWallpaperConfig, changedByName: String, changedByMe: Boolean) {
    var previewCfg = evCfg
    val pDlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
    val root = FrameLayout(activity).apply {
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        setBackgroundColor(Color.BLACK)
    }
    val liveWp = ChatWallpaperView(activity, isLight).apply {
        wallpaperConfig = previewCfg
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
    }
    root.addView(liveWp)

    // Top frosted header
    val topBar = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#B8050810"), Color.TRANSPARENT)
        )
        setPadding(dp(14), dp(40), dp(14), dp(16))
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)
    }
    val btnBackPrev = FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(12) }
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#55000000")) }
        addView(ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
            setImageDrawable(FzGlyph("back", Color.WHITE))
        })
        setOnClickListener { pDlg.dismiss() }
    }
    springTap(btnBackPrev, 0.90f)
    val headCol = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    }
    headCol.addView(TextView(activity).apply {
        text = "Chat Background"
        setTextColor(Color.WHITE); textSize = 17f; setTypeface(null, Typeface.BOLD)
    })
    headCol.addView(TextView(activity).apply {
        text = if (changedByMe) "Set by You" else "Set by ${changedByName.ifBlank { friend.name }}"
        setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.4f
    })
    topBar.addView(btnBackPrev); topBar.addView(headCol)
    root.addView(topBar)

    // Sample floating chat bubbles so user previews readability live!
    val sampleWrap = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(18), dp(104), dp(18), dp(220))
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
    }
    sampleWrap.addView(TextView(activity).apply {
        text = "Look how clean this chat background looks ✨"
        setTextColor(if (isLight) Color.parseColor("#0F172A") else Color.WHITE)
        textSize = 13.6f
        background = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            setColor(if (isLight) Color.WHITE else Color.parseColor("#E6161F33"))
        }
        setPadding(dp(14), dp(10), dp(14), dp(10))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
    })
    sampleWrap.addView(TextView(activity).apply {
        text = "Blurred, Motion & Dimming all update live!"
        setTextColor(Color.WHITE); textSize = 13.6f
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(ACCENT_SKY, ACCENT_BLUE)).apply {
            cornerRadius = dp(18).toFloat()
        }
        setPadding(dp(14), dp(10), dp(14), dp(10))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.END
        }
    })
    root.addView(sampleWrap)

    // Bottom Telegram-style controls dock (Blurred, Motion, Dimming, Apply for Me / Apply for Both)
    val botDock = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#E8101626"), Color.parseColor("#F6090D18"))
        ).apply {
            val r = dp(26).toFloat()
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            setStroke(dp(1), Color.parseColor("#28FFFFFF"))
        }
        setPadding(dp(16), dp(14), dp(16), dp(22))
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
    }

    // Toggle pills: Blurred & Motion
    val togRow = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
    }
    val btnBlur = TextView(activity).apply {
        gravity = Gravity.CENTER; textSize = 12.6f; setTypeface(null, Typeface.BOLD)
        setPadding(dp(12), dp(9), dp(12), dp(9))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
    }
    val btnMotion = TextView(activity).apply {
        gravity = Gravity.CENTER; textSize = 12.6f; setTypeface(null, Typeface.BOLD)
        setPadding(dp(12), dp(9), dp(12), dp(9))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    }
    fun syncTogglePills() {
        btnBlur.text = if (previewCfg.blurred) "✓ Blurred" else "Blurred"
        btnBlur.setTextColor(if (previewCfg.blurred) Color.WHITE else Color.parseColor("#CBD5E1"))
        btnBlur.background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(if (previewCfg.blurred) ACCENT_BLUE else Color.parseColor("#22FFFFFF"))
            setStroke(dp(1), if (previewCfg.blurred) ACCENT_SKY else Color.parseColor("#2AFFFFFF"))
        }
        btnMotion.text = if (previewCfg.motion) "✓ Motion" else "Motion"
        btnMotion.setTextColor(if (previewCfg.motion) Color.WHITE else Color.parseColor("#CBD5E1"))
        btnMotion.background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(if (previewCfg.motion) Color.parseColor("#8B5CF6") else Color.parseColor("#22FFFFFF"))
            setStroke(dp(1), if (previewCfg.motion) Color.parseColor("#C4B5FD") else Color.parseColor("#2AFFFFFF"))
        }
    }
    btnBlur.setOnClickListener {
        previewCfg = previewCfg.copy(blurred = !previewCfg.blurred)
        liveWp.wallpaperConfig = previewCfg
        syncTogglePills()
    }
    btnMotion.setOnClickListener {
        previewCfg = previewCfg.copy(motion = !previewCfg.motion)
        liveWp.wallpaperConfig = previewCfg
        syncTogglePills()
    }
    syncTogglePills()
    springTap(btnBlur, 0.94f); springTap(btnMotion, 0.94f)
    togRow.addView(btnBlur); togRow.addView(btnMotion)
    botDock.addView(togRow)

    // Dimming slider
    val dimRow = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
    }
    dimRow.addView(TextView(activity).apply {
        text = "Dimming"; setTextColor(Color.WHITE); textSize = 12.2f; setTypeface(null, Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    })
    val tvPrevDim = TextView(activity).apply {
        text = "${previewCfg.dimPercent}%"; setTextColor(ACCENT_SKY); textSize = 12f; setTypeface(null, Typeface.BOLD)
    }
    dimRow.addView(tvPrevDim)
    botDock.addView(dimRow)
    botDock.addView(android.widget.SeekBar(activity).apply {
        max = 82; progress = previewCfg.dimPercent.coerceIn(0, 82)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: android.widget.SeekBar?, p: Int, fromUser: Boolean) {
                tvPrevDim.text = "$p%"
                previewCfg = previewCfg.copy(dimPercent = p)
                liveWp.wallpaperConfig = previewCfg
            }
            override fun onStartTrackingTouch(sb: android.widget.SeekBar?) {}
            override fun onStopTrackingTouch(sb: android.widget.SeekBar?) {}
        })
    })

    // Apply buttons: Apply for Me & Apply for Both
    val ctaRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
    val btnApplyMe = TextView(activity).apply {
        text = "Apply for Me"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13.4f; setTypeface(null, Typeface.BOLD)
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(ACCENT_SKY, ACCENT_BLUE)).apply {
            cornerRadius = dp(15).toFloat()
        }
        setPadding(dp(12), dp(12), dp(12), dp(12))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f).apply { marginEnd = dp(8) }
        setOnClickListener {
            pDlg.dismiss()
            applyChatWallpaperLocallyOnly(activity, friend.uid, previewCfg)
            Toast.makeText(activity, "Wallpaper applied for you!", Toast.LENGTH_SHORT).show()
        }
    }
    val btnApplyBoth = TextView(activity).apply {
        text = "Apply for Both"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD)
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#EC4899"), Color.parseColor("#8B5CF6"))).apply {
            cornerRadius = dp(15).toFloat()
        }
        setPadding(dp(12), dp(12), dp(12), dp(12))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        setOnClickListener {
            pDlg.dismiss()
            applyChatWallpaper(activity, friend.uid, previewCfg, forBothSides = true)
            Toast.makeText(activity, "Wallpaper synced for both sides!", Toast.LENGTH_SHORT).show()
        }
    }
    springTap(btnApplyMe, 0.94f); springTap(btnApplyBoth, 0.94f)
    ctaRow.addView(btnApplyMe); ctaRow.addView(btnApplyBoth)
    botDock.addView(ctaRow)
    root.addView(botDock)

    pDlg.setContentView(root)
    pDlg.window?.apply {
        setBackgroundDrawable(ColorDrawable(Color.BLACK))
        setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
    }
    pDlg.show()
}

@SuppressLint("SetTextI18n", "ClickableViewAccessibility")
        internal fun NovaChatUiContext.openChatWallpaperPickerSheet() {
    var draftCfg = getChatWallpaperConfig(activity, myUid, friend.uid)
    var syncBothSides = draftCfg.isSyncedBoth

    val wDlg = Dialog(activity)
    wDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val sheet = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
            else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
        ).apply {
            val r = dp(24).toFloat()
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            setStroke(dp(1), colHeaderStroke())
        }
        setPadding(dp(16), dp(12), dp(16), dp(18))
    }
    sheet.addView(View(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
        background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#EC4899")) }
    })
    sheet.addView(TextView(activity).apply {
        text = "Chat Wallpaper"
        setTextColor(colTextPrimary()); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
    })
    sheet.addView(TextView(activity).apply {
        text = "Set a custom photo or gradient for only your phone or synced on both sides with ${friend.name}."
        setTextColor(colTextSub()); textSize = 11.4f; setPadding(0, dp(3), 0, dp(10))
    })

    // 1. Live Mini Chat Preview Box
    val prevBox = FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(148)).apply { bottomMargin = dp(10) }
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(18).toFloat()) }
        }
        clipToOutline = true
    }
    val miniWpView = ChatWallpaperView(activity, isLight).apply {
        wallpaperConfig = draftCfg
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
    }
    prevBox.addView(miniWpView)
    val sampleCol = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(10), dp(12), dp(10))
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
    }
    sampleCol.addView(TextView(activity).apply {
        text = "Hey! This wallpaper looks clean 🔥"
        setTextColor(colTextPrimary()); textSize = 12.2f
        background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(if (isLight) Color.WHITE else Color.parseColor("#161E30"))
        }
        setPadding(dp(11), dp(7), dp(11), dp(7))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
    })
    sampleCol.addView(TextView(activity).apply {
        text = "Synced live on both sides ✨"
        setTextColor(Color.WHITE); textSize = 12.2f
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(ACCENT_SKY, ACCENT_BLUE)).apply {
            cornerRadius = dp(14).toFloat()
        }
        setPadding(dp(11), dp(7), dp(11), dp(7))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.END
        }
    })
    prevBox.addView(sampleCol)
    sheet.addView(prevBox)

    // 2. Scope Switcher: Only for Me vs Both Sides (Synced)
    val scopeRow = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(colIconPillBg()) }
        setPadding(dp(4), dp(4), dp(4), dp(4))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
    }
    val btnOnlyMe = TextView(activity).apply {
        text = "Only for Me"; gravity = Gravity.CENTER; textSize = 12.4f; setTypeface(null, Typeface.BOLD)
        setPadding(dp(10), dp(8), dp(10), dp(8))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) }
    }
    val btnBothSides = TextView(activity).apply {
        text = "Both Sides (Synced)"; gravity = Gravity.CENTER; textSize = 12.4f; setTypeface(null, Typeface.BOLD)
        setPadding(dp(10), dp(8), dp(10), dp(8))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    }
    fun styleScopeBtns() {
        btnOnlyMe.setTextColor(if (!syncBothSides) Color.WHITE else colTextSub())
        btnOnlyMe.background = if (!syncBothSides) GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(ACCENT_BLUE) } else null
        btnBothSides.setTextColor(if (syncBothSides) Color.WHITE else colTextSub())
        btnBothSides.background = if (syncBothSides) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#EC4899"), Color.parseColor("#8B5CF6"))).apply { cornerRadius = dp(11).toFloat() } else null
    }
    btnOnlyMe.setOnClickListener { syncBothSides = false; styleScopeBtns() }
    btnBothSides.setOnClickListener { syncBothSides = true; styleScopeBtns() }
    styleScopeBtns()
    scopeRow.addView(btnOnlyMe); scopeRow.addView(btnBothSides)
    sheet.addView(scopeRow)

    // 3. Pick Photo from Gallery CTA
    val btnPickPhoto = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(colIconPillBg())
            setStroke(dp(1), Color.parseColor("#553B82F6"))
        }
        setPadding(dp(12), dp(10), dp(12), dp(10))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply { marginEnd = dp(8) }
            setImageDrawable(FzGlyph("photo_img", ACCENT_SKY))
        })
        addView(TextView(activity).apply {
            text = "Choose Photo from Gallery"
            setTextColor(ACCENT_SKY); textSize = 13f; setTypeface(null, Typeface.BOLD)
        })
        setOnClickListener {
            val trigger = mediaPickerLauncherHook
            if (trigger == null) {
                Toast.makeText(activity, "Gallery picker ready after reopening app", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            pendingMediaPickerTarget = friend to { picked ->
                val u = picked.firstOrNull() ?: return@to
                ioExec.execute {
                    val savedF = prepareChatWallpaperPhotoFile(activity, u, chatKey)
                    mainHandler.post {
                        if (savedF != null && savedF.exists()) {
                            draftCfg = draftCfg.copy(kind = "PHOTO", presetId = "", localPath = savedF.absolutePath, cloudUrl = "")
                            miniWpView.wallpaperConfig = draftCfg
                        } else {
                            Toast.makeText(activity, "Could not load selected photo", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            trigger.invoke(arrayOf("image/*"))
        }
    }
    springTap(btnPickPhoto, 0.95f)
    sheet.addView(btnPickPhoto)

    // 4. 10 Curated Gradient Presets Strip
    val presetRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val presetBoxes = ArrayList<Pair<String, FrameLayout>>()
    fun stylePresetBoxes() {
        for ((pid, box) in presetBoxes) {
            val sel = draftCfg.kind == "PRESET" && draftCfg.presetId == pid
            box.foreground = if (sel) GradientDrawable().apply {
                cornerRadius = dp(14).toFloat(); setColor(Color.TRANSPARENT); setStroke(dp(2), Color.parseColor("#38BDF8"))
            } else null
        }
    }
    for (pr in CHAT_WALLPAPER_PRESETS) {
        val tile = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(68)).apply { marginEnd = dp(8) }
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, pr.gradColors).apply {
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), colHeaderStroke())
            }
            addView(TextView(activity).apply {
                text = pr.name
                setTextColor(if (pr.isDarkTone) Color.WHITE else Color.parseColor("#0F172A"))
                textSize = 9.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(4), dp(4), dp(4), dp(5))
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
            })
            setOnClickListener {
                draftCfg = draftCfg.copy(kind = "PRESET", presetId = pr.id, localPath = "", cloudUrl = "")
                miniWpView.wallpaperConfig = draftCfg
                stylePresetBoxes()
            }
        }
        springTap(tile, 0.92f)
        presetBoxes.add(pr.id to tile)
        presetRow.addView(tile)
    }
    stylePresetBoxes()
    sheet.addView(HorizontalScrollView(activity).apply {
        isHorizontalScrollBarEnabled = false
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        addView(presetRow)
    })

    // 4.5 Blurred & Motion Toggles (Live Preview)
    val wpFxRow = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
    }
    val btnPickBlur = TextView(activity).apply {
        gravity = Gravity.CENTER; textSize = 12f; setTypeface(null, Typeface.BOLD)
        setPadding(dp(10), dp(8), dp(10), dp(8))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
    }
    val btnPickMotion = TextView(activity).apply {
        gravity = Gravity.CENTER; textSize = 12f; setTypeface(null, Typeface.BOLD)
        setPadding(dp(10), dp(8), dp(10), dp(8))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    }
    fun styleWpFxBtns() {
        btnPickBlur.text = if (draftCfg.blurred) "✓ Blurred" else "Blurred"
        btnPickBlur.setTextColor(if (draftCfg.blurred) Color.WHITE else colTextSub())
        btnPickBlur.background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(if (draftCfg.blurred) ACCENT_BLUE else colIconPillBg())
        }
        btnPickMotion.text = if (draftCfg.motion) "✓ Motion" else "Motion"
        btnPickMotion.setTextColor(if (draftCfg.motion) Color.WHITE else colTextSub())
        btnPickMotion.background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(if (draftCfg.motion) Color.parseColor("#8B5CF6") else colIconPillBg())
        }
    }
    btnPickBlur.setOnClickListener {
        draftCfg = draftCfg.copy(blurred = !draftCfg.blurred)
        miniWpView.wallpaperConfig = draftCfg
        styleWpFxBtns()
    }
    btnPickMotion.setOnClickListener {
        draftCfg = draftCfg.copy(motion = !draftCfg.motion)
        miniWpView.wallpaperConfig = draftCfg
        styleWpFxBtns()
    }
    styleWpFxBtns()
    springTap(btnPickBlur, 0.94f); springTap(btnPickMotion, 0.94f)
    wpFxRow.addView(btnPickBlur); wpFxRow.addView(btnPickMotion)
    sheet.addView(wpFxRow)

    // 5. Dimness / Readability Slider (0%..82%)
    val dimHead = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
    dimHead.addView(TextView(activity).apply {
        text = "Wallpaper Dimness"; setTextColor(colTextPrimary()); textSize = 12.2f; setTypeface(null, Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    })
    val tvDimVal = TextView(activity).apply {
        text = "${draftCfg.dimPercent}%"; setTextColor(ACCENT_SKY); textSize = 12f; setTypeface(null, Typeface.BOLD)
    }
    dimHead.addView(tvDimVal)
    sheet.addView(dimHead)

    val sbDim = android.widget.SeekBar(activity).apply {
        max = 82
        progress = draftCfg.dimPercent.coerceIn(0, 82)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: android.widget.SeekBar?, p: Int, fromUser: Boolean) {
                tvDimVal.text = "$p%"
                draftCfg = draftCfg.copy(dimPercent = p)
                miniWpView.wallpaperConfig = draftCfg
            }
            override fun onStartTrackingTouch(sb: android.widget.SeekBar?) {}
            override fun onStopTrackingTouch(sb: android.widget.SeekBar?) {}
        })
    }
    sheet.addView(sbDim)

    // 6. Reset & Apply Buttons
    val actRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
    val btnResetWp = TextView(activity).apply {
        text = "Reset"; gravity = Gravity.CENTER; setTextColor(Color.parseColor("#EF4444")); textSize = 13f; setTypeface(null, Typeface.BOLD)
        background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#1AEF4444")) }
        setPadding(dp(12), dp(11), dp(12), dp(11))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f).apply { marginEnd = dp(8) }
        setOnClickListener {
            wDlg.dismiss()
            applyChatWallpaper(activity, friend.uid, ChatWallpaperConfig(), syncBothSides)
            Toast.makeText(activity, if (syncBothSides) "Wallpaper reset for both sides" else "Wallpaper reset for you", Toast.LENGTH_SHORT).show()
        }
    }
    val btnApplyWp = TextView(activity).apply {
        text = "Apply Wallpaper"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13.4f; setTypeface(null, Typeface.BOLD)
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(ACCENT_SKY, ACCENT_BLUE)).apply {
            cornerRadius = dp(14).toFloat()
        }
        setPadding(dp(12), dp(11), dp(12), dp(11))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f)
        setOnClickListener {
            wDlg.dismiss()
            applyChatWallpaper(activity, friend.uid, draftCfg, syncBothSides)
            Toast.makeText(activity, if (syncBothSides) "Wallpaper applied for both sides!" else "Wallpaper applied for you!", Toast.LENGTH_SHORT).show()
        }
    }
    springTap(btnResetWp, 0.94f); springTap(btnApplyWp, 0.94f)
    actRow.addView(btnResetWp); actRow.addView(btnApplyWp)
    sheet.addView(actRow)

    wDlg.setContentView(sheet)
    wDlg.window?.apply {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setGravity(Gravity.BOTTOM)
        setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setDimAmount(0.58f)
    }
    wDlg.show()
}

@SuppressLint("SetTextI18n", "ClickableViewAccessibility")
        internal fun NovaChatUiContext.openChatBubbleStylePickerSheet() {
    var chosenId = activeChatBubbleCfg.styleId
    var chosenMineCol = activeChatBubbleCfg.customMineColor
    var chosenPeerCol = activeChatBubbleCfg.customPeerColor
    var chosenQuoteCol = activeChatBubbleCfg.customQuoteColor
    var chosenQuoteThemeId = activeChatBubbleCfg.quoteThemeId
    var chosenQuoteIconId = activeChatBubbleCfg.quoteIconId
    var chosenChromeMode = normalizeChromeMode(activeChatBubbleCfg.chromeMode)
    var chosenChromeStyleId = normalizeChromeStyleId(activeChatBubbleCfg.chromeStyleId)
    var chosenChromeCol = activeChatBubbleCfg.chromeCustomColor
    var editTarget = openBubbleStudioInitialTab.coerceIn(0, 3) // 0 = Sender, 1 = Receiver, 2 = Quote, 3 = Header/Footer
    openBubbleStudioInitialTab = 0

    val bDlg = Dialog(activity)
    bDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val sheet = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
            else intArrayOf(Color.parseColor("#FC141B2D"), Color.parseColor("#FC090D16"))
        ).apply {
            val r = dp(26).toFloat()
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            setStroke(dp(1), colHeaderStroke())
        }
        setPadding(dp(16), dp(12), dp(16), dp(22))
    }
    sheet.addView(View(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
        background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#F472B6")) }
    })

    val topRow = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
    }
    val topCol = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    }
    topCol.addView(TextView(activity).apply {
        text = "Chat Bubble Studio"
        setTextColor(colTextPrimary()); textSize = 17f; setTypeface(null, Typeface.BOLD)
    })
    val tvPrevSub = TextView(activity).apply {
        text = "Distinct styles + custom sender & receiver colors"
        setTextColor(colTextSub()); textSize = 11.2f
    }
    topCol.addView(tvPrevSub)
    val tvStyleBadge = TextView(activity).apply {
        text = "CLASSIC"
        setTextColor(Color.WHITE); textSize = 10f; setTypeface(null, Typeface.BOLD)
        background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(ACCENT_BLUE) }
        setPadding(dp(9), dp(4), dp(9), dp(4))
    }
    topRow.addView(topCol); topRow.addView(tvStyleBadge)
    sheet.addView(topRow)

    // LIVE INTERACTIVE MINI-CHAT PREVIEW STAGE (Header + Bubbles + Footer!)
    val previewStage = FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(224)).apply { bottomMargin = dp(11) }
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(20).toFloat()) }
        }
        clipToOutline = true
    }
    val previewWp = ChatWallpaperView(activity, isLight).apply {
        wallpaperConfig = getChatWallpaperConfig(activity, myUid, friend.uid)
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
    }
    val previewChatCol = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(8), dp(12), dp(8))
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
    }
    val previewBorderOverlay = View(activity).apply {
        background = GradientDrawable().apply {
            cornerRadius = dp(20).toFloat()
            setColor(Color.TRANSPARENT)
            setStroke(dp(1), colHeaderStroke())
        }
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
    }
    previewStage.addView(previewWp)
    previewStage.addView(previewChatCol)
    previewStage.addView(previewBorderOverlay)
    sheet.addView(previewStage)

    fun buildPreviewSampleBubble(styleId: String, mine: Boolean, txt: String, timeTxt: String): LinearLayout {
        val cCol = if (mine) chosenMineCol else chosenPeerCol
        val pal = resolveBubbleStylePalette(styleId, mine, isLight, cCol)
        val bg: Drawable = if (styleId == "DEFAULT" && cCol == 0) {
            if (mine) {
                GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    if (isLight) intArrayOf(Color.parseColor("#3B82F6"), Color.parseColor("#2563EB"))
                    else intArrayOf(Color.parseColor("#3B5BDB"), Color.parseColor("#2563EB"))
                ).apply { cornerRadius = dp(18).toFloat() }
            } else {
                GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(if (isLight) Color.WHITE else Color.parseColor("#151C2A"))
                    setStroke(dp(1), if (isLight) Color.parseColor("#120F172A") else Color.parseColor("#1EFFFFFF"))
                }
            }
        } else {
            NovaChatBubbleDrawable(activity, styleId, mine, isLight, samePrev = false, sameNext = false, customColor = cCol)
        }
        val wrap = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = if (mine) Gravity.END else Gravity.START
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(6)
            }
        }
        val b = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = bg
            setPadding(
                dp(11 + pal.extraHorizPadDp),
                dp(5 + pal.extraTopPadDp),
                dp(11 + pal.extraHorizPadDp),
                dp(5 + pal.extraBottomPadDp)
            )
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        if (mine) {
            val pq = resolveQuoteGlassPalette(chosenQuoteCol, pal.onDarkBg, isQuote = false, quoteThemeId = chosenQuoteThemeId)
            val prevQuote = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                minimumWidth = dp(148)
                background = TgQuoteCardDrawable(activity, pq, chosenQuoteIconId, 9f)
                setPadding(dp(10), dp(5), dp(12), dp(5))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(4) }
                val qCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                qCol.addView(TextView(activity).apply { text = friend.name.take(14); setTextColor(pq.senderColor); textSize = 9.5f; setTypeface(null, Typeface.BOLD) })
                qCol.addView(TextView(activity).apply { text = "Reply to your message"; setTextColor(pq.bodyColor); textSize = 10f; maxLines = 1 })
                addView(qCol)
            }
            b.addView(prevQuote)
        }
        b.addView(TextView(activity).apply {
            text = buildRichChatTextWithCustomEmojis(activity, txt, dp(19), pal.mentionColor, onDarkBg = pal.onDarkBg, enableMarkdown = true)
            typeface = activeChatTypeface
            setTextColor(pal.textColor); textSize = 12.8f
        })
        val meta = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.END; topMargin = dp(2)
            }
        }
        meta.addView(TextView(activity).apply { text = timeTxt; setTextColor(pal.metaColor); textSize = 9f })
        if (mine) {
            meta.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(11), dp(11)).apply { marginStart = dp(4) }
                setImageDrawable(FzGlyph("circle_check_big", if (pal.onDarkBg) Color.parseColor("#A5F3FC") else Color.parseColor("#0EA5E9")))
            })
        }
        b.addView(meta)
        wrap.addView(b)
        return wrap
    }

    fun renderLivePreview() {
        val def = CHAT_BUBBLE_STYLES.firstOrNull { it.id == chosenId } ?: CHAT_BUBBLE_STYLES.first()
        tvPrevSub.text = "${def.name} • ${def.tagline}"
        val hasAnyCustom = chosenMineCol != 0 || chosenPeerCol != 0 || chosenQuoteCol != 0 || chosenQuoteThemeId.isNotBlank() || chosenQuoteIconId.isNotBlank()
        tvStyleBadge.text = if (hasAnyCustom) "CUSTOM" else def.badge
        val badgeCol = when {
            hasAnyCustom -> Color.parseColor("#10B981")
            def.badge == "CUTE" -> Color.parseColor("#F59E0B")
            def.badge == "LOVE" -> Color.parseColor("#EC4899")
            def.badge == "GLASS" -> Color.parseColor("#0EA5E9")
            def.badge == "STYLE" -> Color.parseColor("#8B5CF6")
            else -> ACCENT_BLUE
        }
        tvStyleBadge.background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(badgeCol) }

        previewChatCol.removeAllViews()
        val draftCfg = ChatBubbleConfig(
            styleId = chosenId,
            customMineColor = chosenMineCol,
            customPeerColor = chosenPeerCol,
            customQuoteColor = chosenQuoteCol,
            quoteThemeId = chosenQuoteThemeId,
            quoteIconId = chosenQuoteIconId,
            chromeMode = chosenChromeMode,
            chromeStyleId = chosenChromeStyleId,
            chromeCustomColor = chosenChromeCol
        )
        previewChatCol.clipChildren = false; previewChatCol.clipToPadding = false
        val prc = resolveChatChromeStyle(draftCfg, isLight, hasSubBanner = false, focused = false)
        val miniHeadBg: Drawable = if (prc.enabled) {
            SculptedChatChromeDrawable(activity, prc, isLight = isLight, isFooter = false, cornerRadiusPx = dp(18).toFloat())
        } else {
            GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(prc.tintColor); setStroke(dp(1), prc.strokeColor) }
        }
        previewChatCol.addView(LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            clipChildren = false; clipToPadding = false
            background = miniHeadBg
            setPadding(dp(9), dp(6), dp(9), dp(6))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(4); bottomMargin = dp(7)
            }
            addView(FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(7) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (prc.enabled) prc.btnFillColor else colIconPillBg())
                    if (prc.enabled) setStroke(dp(1), prc.btnStrokeColor)
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER)
                    setImageDrawable(FzGlyph("back", if (prc.enabled) prc.iconTintColor else colIconTint()))
                })
            })
            addView(TextView(activity).apply {
                text = "${friend.name.take(14)}  •  ${formatChatChromeLabel(draftCfg)}"
                setTextColor(colTextPrimary()); textSize = 10.4f; setTypeface(null, Typeface.BOLD)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (prc.enabled) prc.btnFillColor else colIconPillBg())
                    if (prc.enabled) setStroke(dp(1), prc.btnStrokeColor)
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER)
                    setImageDrawable(FzGlyph("more_dots", if (prc.enabled) prc.iconTintColor else colIconTint()))
                })
            })
        })
        previewChatCol.addView(buildPreviewSampleBubble(chosenId, false, "Receiver bubble look kaisa hai?", "9:14 PM"))
        previewChatCol.addView(buildPreviewSampleBubble(chosenId, true, "Sender bubble + custom color ✨", "9:15 PM"))
        val miniFootBg: Drawable = if (prc.enabled) {
            SculptedChatChromeDrawable(activity, prc, isLight = isLight, isFooter = true, cornerRadiusPx = dp(18).toFloat())
        } else {
            GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(prc.tintColor); setStroke(dp(1), prc.strokeColor) }
        }
        previewChatCol.addView(LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            clipChildren = false; clipToPadding = false
            background = miniFootBg
            setPadding(dp(8), dp(5), dp(7), dp(5))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) }
            addView(FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(6) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (prc.enabled) prc.btnFillColor else colIconPillBg())
                    if (prc.enabled) setStroke(dp(1), prc.btnStrokeColor)
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER)
                    setImageDrawable(FzGlyph("smiley", if (prc.enabled) prc.iconTintColor else colIconTint()))
                })
            })
            addView(TextView(activity).apply {
                text = "Message ${friend.name.take(10)}..."
                setTextColor(colTextSub()); textSize = 9.8f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
                background = if (prc.enabled) SculptedSendButtonDrawable(activity, prc, isLight)
                else GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(ACCENT_BLUE) }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER)
                    setImageDrawable(FzGlyph("send", if (prc.enabled) prc.sendIconTint else Color.WHITE))
                })
            })
        })
    }

    // 1. Horizontal Style Selector (7 Distinct Styles!)
    val chipsRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val chipsScroll = HorizontalScrollView(activity).apply {
        isHorizontalScrollBarEnabled = false
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        addView(chipsRow)
    }
    fun renderStyleChips() {
        chipsRow.removeAllViews()
        for (st in CHAT_BUBBLE_STYLES) {
            val sel = st.id == chosenId
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(if (sel) Color.argb(38, 59, 130, 246) else colIconPillBg())
                    setStroke(dp(if (sel) 2 else 1), if (sel) ACCENT_SKY else colHeaderStroke())
                }
                setPadding(dp(10), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(dp(96), ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) }
                setOnClickListener {
                    chosenId = st.id
                    renderStyleChips()
                    renderLivePreview()
                }
            }
            val swatch = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(58), dp(32)).apply { bottomMargin = dp(5) }
                background = if (st.id == "DEFAULT") {
                    GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(st.swatchMineStart, st.swatchMineEnd)).apply {
                        cornerRadius = dp(11).toFloat()
                    }
                } else {
                    NovaChatBubbleDrawable(activity, st.id, isMine = true, isLight = isLight, samePrev = false, sameNext = false)
                }
            }
            card.addView(swatch)
            card.addView(TextView(activity).apply {
                text = st.name; setTextColor(if (sel) ACCENT_SKY else colTextPrimary())
                textSize = 11f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            val bCol = when (st.badge) {
                "CUTE" -> Color.parseColor("#F59E0B")
                "LOVE" -> Color.parseColor("#EC4899")
                "GLASS" -> Color.parseColor("#0EA5E9")
                "STYLE" -> Color.parseColor("#8B5CF6")
                else -> colTextSub()
            }
            card.addView(TextView(activity).apply {
                text = st.badge; setTextColor(bCol); textSize = 8.8f; setTypeface(null, Typeface.BOLD)
            })
            springTap(card, 0.92f)
            chipsRow.addView(card)
        }
    }
    sheet.addView(chipsScroll)

    // 2. BOTH-SIDE CUSTOM COLOR STUDIO (Sender Bubble | Receiver Bubble + Swatches + Hue/Shade Sliders!)
    val colorCard = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            setColor(colIconPillBg())
            setStroke(dp(1), colHeaderStroke())
        }
        setPadding(dp(12), dp(10), dp(12), dp(10))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(13) }
    }

    val targetRow = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(9) }
    }
    val btnTabSender = TextView(activity).apply {
        text = "Sender"; textSize = 11.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
        setPadding(dp(6), dp(7), dp(6), dp(7))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5) }
    }
    val btnTabReceiver = TextView(activity).apply {
        text = "Receiver"; textSize = 11.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
        setPadding(dp(6), dp(7), dp(6), dp(7))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5) }
    }
    val btnTabQuote = TextView(activity).apply {
        text = "Quote"; textSize = 10.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
        setPadding(dp(4), dp(7), dp(4), dp(7))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.92f).apply { marginEnd = dp(5) }
    }
    val btnTabChrome = TextView(activity).apply {
        text = "Bars"; textSize = 10.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
        setPadding(dp(4), dp(7), dp(4), dp(7))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.95f)
    }
    targetRow.addView(btnTabSender); targetRow.addView(btnTabReceiver); targetRow.addView(btnTabQuote); targetRow.addView(btnTabChrome)
    colorCard.addView(targetRow)

    // HEADER & FOOTER CHROME STUDIO (Off = Default Glass | Auto-Match | Custom Style)
    val chromeStudioBox = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        visibility = if (editTarget == 3) View.VISIBLE else View.GONE
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
    }
    val chromeModeRow = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
    }
    val btnChromeOff = TextView(activity).apply {
        text = "Off (Glass)"; textSize = 10.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
        setPadding(dp(6), dp(7), dp(6), dp(7))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5) }
    }
    val btnChromeAuto = TextView(activity).apply {
        text = "Auto-Match"; textSize = 10.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
        setPadding(dp(6), dp(7), dp(6), dp(7))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5) }
    }
    val btnChromeCustom = TextView(activity).apply {
        text = "Custom"; textSize = 10.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
        setPadding(dp(6), dp(7), dp(6), dp(7))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f)
    }
    chromeModeRow.addView(btnChromeOff); chromeModeRow.addView(btnChromeAuto); chromeModeRow.addView(btnChromeCustom)
    chromeStudioBox.addView(chromeModeRow)

    val chromeStylesRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val chromeStylesScroll = HorizontalScrollView(activity).apply {
        isHorizontalScrollBarEnabled = false
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        addView(chromeStylesRow)
    }
    chromeStudioBox.addView(chromeStylesScroll)
    colorCard.addView(chromeStudioBox)

    // TELEGRAM-EXACT QUOTE COLOR GRID (3 Rows x 7 Circles) + 25 VECTOR REPLY ICONS
    val tgQuoteStudioBox = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        visibility = if (editTarget == 2) View.VISIBLE else View.GONE
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
    }
    val tgQuoteGridHost = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
    }
    tgQuoteStudioBox.addView(tgQuoteGridHost)

    val tgIconHeaderRow = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
    }
    tgIconHeaderRow.addView(TextView(activity).apply {
        text = "Add Icons to Replies (25)"
        setTextColor(colTextPrimary()); textSize = 11.6f; setTypeface(null, Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    })
    val tvSelectedIconName = TextView(activity).apply {
        text = "None"
        setTextColor(ACCENT_SKY); textSize = 10.6f; setTypeface(null, Typeface.BOLD)
    }
    tgIconHeaderRow.addView(tvSelectedIconName)
    tgQuoteStudioBox.addView(tgIconHeaderRow)

    val tgIconsStripRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val tgIconsScroll = HorizontalScrollView(activity).apply {
        isHorizontalScrollBarEnabled = false
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        addView(tgIconsStripRow)
    }
    tgQuoteStudioBox.addView(tgIconsScroll)
    colorCard.addView(tgQuoteStudioBox)

    val swatchesRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val swatchesScroll = HorizontalScrollView(activity).apply {
        isHorizontalScrollBarEnabled = false
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        addView(swatchesRow)
    }
    colorCard.addView(swatchesScroll)

    val curatedColors = listOf(
        0, // Reset to Style Default
        Color.parseColor("#FFE4EC"), // Soft Rose Love
        Color.parseColor("#FFE8D6"), // Warm Peach Cream
        Color.parseColor("#EDE4FF"), // Soft Lavender
        Color.parseColor("#DFF2FE"), // Baby Sky
        Color.parseColor("#DCFCE7"), // Soft Mint
        Color.parseColor("#FEF3C7"), // Vanilla Cream
        Color.parseColor("#2563EB"), // Royal Blue
        Color.parseColor("#7C3AED"), // Soft Violet
        Color.parseColor("#DB2777"), // Rose Berry
        Color.parseColor("#0D9488"), // Deep Teal
        Color.parseColor("#1E293B"), // Midnight Slate
        Color.parseColor("#FFFFFF")  // Pure Snow
    )

    // INTERACTIVE 144Hz HSV COLOR WHEEL + BRIGHTNESS SLIDER + LIVE HEX PREVIEW!
    var suppressSlider = false
    val wheelRow = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(2) }
    }
    val colorWheel = ChatBubbleColorWheelView(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(144), dp(144)).apply { marginEnd = dp(12) }
    }
    val wheelRightCol = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    }
    val pickedBadgeRow = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
    }
    val pickedColorDot = View(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginEnd = dp(8) }
    }
    val tvPickedHex = TextView(activity).apply {
        text = "Auto Style"; setTextColor(colTextPrimary()); textSize = 12.2f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    }
    val btnResetCol = TextView(activity).apply {
        text = "Reset"; setTextColor(ACCENT_SKY); textSize = 10.6f; setTypeface(null, Typeface.BOLD)
        background = GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(colMenuBg()); setStroke(dp(1), colHeaderStroke()) }
        setPadding(dp(8), dp(4), dp(8), dp(4))
    }
    springTap(btnResetCol, 0.90f)
    pickedBadgeRow.addView(pickedColorDot); pickedBadgeRow.addView(tvPickedHex); pickedBadgeRow.addView(btnResetCol)
    wheelRightCol.addView(pickedBadgeRow)

    wheelRightCol.addView(TextView(activity).apply {
        text = "Brightness"
        setTextColor(colTextSub()); textSize = 10.4f; setTypeface(null, Typeface.BOLD)
        setPadding(dp(2), 0, 0, dp(2))
    })
    val brightSeek = android.widget.SeekBar(activity).apply {
        max = 82 // maps 0..82 -> 0.18..1.00
        progress = 78
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
    }
    wheelRightCol.addView(brightSeek)
    wheelRightCol.addView(TextView(activity).apply {
        text = "Drag wheel for any color • center = pastel, edge = vivid"
        setTextColor(colTextSub()); textSize = 9.8f
    })
    wheelRow.addView(colorWheel)
    wheelRow.addView(wheelRightCol)
    colorCard.addView(wheelRow)
    sheet.addView(colorCard)

    fun getActiveTargetColor(): Int = when (editTarget) {
        0 -> chosenMineCol
        1 -> chosenPeerCol
        2 -> chosenQuoteCol
        else -> chosenChromeCol
    }
    fun setActiveTargetColor(col: Int) {
        when (editTarget) {
            0 -> chosenMineCol = col
            1 -> chosenPeerCol = col
            2 -> chosenQuoteCol = col
            else -> {
                chosenChromeCol = col
                if (col != 0 && chosenChromeMode == "OFF") chosenChromeMode = "CUSTOM"
            }
        }
    }

    fun syncPickedReadout() {
        val cur = getActiveTargetColor()
        if (cur == 0) {
            tvPickedHex.text = "Auto Style"
            pickedColorDot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(colMenuBg()); setStroke(dp(1), colHeaderStroke())
            }
        } else {
            tvPickedHex.text = String.format(Locale.ENGLISH, "#%06X", 0xFFFFFF and cur)
            pickedColorDot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(cur); setStroke(dp(1), Color.parseColor("#88FFFFFF"))
            }
        }
    }

    fun syncWheelFromActiveColor() {
        val cur = getActiveTargetColor()
        suppressSlider = true
        colorWheel.setColorSilent(cur)
        brightSeek.progress = ((colorWheel.getBrightness() - 0.18f) * 100f).toInt().coerceIn(0, 82)
        suppressSlider = false
        syncPickedReadout()
    }

    fun renderColorStudioUi() {
        btnTabSender.setTextColor(if (editTarget == 0) Color.WHITE else colTextSub())
        btnTabSender.background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(if (editTarget == 0) ACCENT_BLUE else Color.TRANSPARENT)
            if (editTarget != 0) setStroke(dp(1), colHeaderStroke())
        }
        btnTabReceiver.setTextColor(if (editTarget == 1) Color.WHITE else colTextSub())
        btnTabReceiver.background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(if (editTarget == 1) Color.parseColor("#EC4899") else Color.TRANSPARENT)
            if (editTarget != 1) setStroke(dp(1), colHeaderStroke())
        }
        btnTabQuote.setTextColor(if (editTarget == 2) Color.WHITE else colTextSub())
        btnTabQuote.background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(if (editTarget == 2) Color.parseColor("#8B5CF6") else Color.TRANSPARENT)
            if (editTarget != 2) setStroke(dp(1), colHeaderStroke())
        }
        btnTabChrome.setTextColor(if (editTarget == 3) Color.WHITE else colTextSub())
        btnTabChrome.background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(if (editTarget == 3) Color.parseColor("#D97706") else Color.TRANSPARENT)
            if (editTarget != 3) setStroke(dp(1), colHeaderStroke())
        }
        syncPickedReadout()

        chromeStudioBox.visibility = if (editTarget == 3) View.VISIBLE else View.GONE
        val showColorWheelArea = !(editTarget == 3 && chosenChromeMode != "CUSTOM")
        swatchesScroll.visibility = if (showColorWheelArea) View.VISIBLE else View.GONE
        wheelRow.visibility = if (showColorWheelArea) View.VISIBLE else View.GONE
        if (editTarget == 3) {
            fun styleModeBtn(btn: TextView, active: Boolean, activeCol: Int) {
                btn.setTextColor(if (active) Color.WHITE else colTextSub())
                btn.background = GradientDrawable().apply {
                    cornerRadius = dp(11).toFloat()
                    setColor(if (active) activeCol else colMenuBg())
                    if (!active) setStroke(dp(1), colHeaderStroke())
                }
            }
            styleModeBtn(btnChromeOff, chosenChromeMode == "OFF", Color.parseColor("#475569"))
            styleModeBtn(btnChromeAuto, chosenChromeMode == "AUTO", Color.parseColor("#2563EB"))
            styleModeBtn(btnChromeCustom, chosenChromeMode == "CUSTOM", Color.parseColor("#EC4899"))

            chromeStylesScroll.visibility = if (chosenChromeMode == "CUSTOM") View.VISIBLE else View.GONE
            if (chosenChromeMode == "CUSTOM") {
                chromeStylesRow.removeAllViews()
                for (cst in CHAT_CHROME_STYLES) {
                    val isSel = chosenChromeStyleId == cst.id || (chosenChromeStyleId == "DEFAULT" && cst.id == CHAT_CHROME_STYLES.first().id)
                    val pill = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(13).toFloat()
                            setColor(if (isSel) Color.argb(46, Color.red(cst.accent), Color.green(cst.accent), Color.blue(cst.accent)) else colMenuBg())
                            setStroke(dp(if (isSel) 2 else 1), if (isSel) cst.accent else colHeaderStroke())
                        }
                        setPadding(dp(10), dp(7), dp(10), dp(7))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(7) }
                        addView(View(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply { marginEnd = dp(6) }
                            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(cst.accent) }
                        })
                        addView(TextView(activity).apply {
                            text = cst.name
                            setTextColor(if (isSel) colTextPrimary() else colTextSub())
                            textSize = 10.6f; setTypeface(null, Typeface.BOLD)
                        })
                        setOnClickListener {
                            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            chosenChromeMode = "CUSTOM"
                            chosenChromeStyleId = cst.id
                            renderColorStudioUi()
                            renderLivePreview()
                        }
                    }
                    springTap(pill, 0.90f)
                    chromeStylesRow.addView(pill)
                }
            }
        }

        tgQuoteStudioBox.visibility = if (editTarget == 2) View.VISIBLE else View.GONE
        if (editTarget == 2) {
            tgQuoteGridHost.removeAllViews()
            val ringCol = if (isLight) ACCENT_BLUE else Color.WHITE
            for (rowIdx in 0 until 3) {
                val rLin = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = if (rowIdx < 2) dp(8) else 0
                    }
                }
                for (cIdx in 0 until 7) {
                    val tIdx = rowIdx * 7 + cIdx
                    if (tIdx < TG_QUOTE_THEMES.size) {
                        val th = TG_QUOTE_THEMES[tIdx]
                        val isSelTh = chosenQuoteThemeId == th.id
                        val swCell = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
                            addView(View(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER)
                                background = TgQuoteSwatchDrawable(th, isSelTh, ringCol)
                            })
                            setOnClickListener {
                                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                chosenQuoteThemeId = if (chosenQuoteThemeId == th.id) "" else th.id
                                if (chosenQuoteThemeId.isNotBlank()) chosenQuoteCol = 0
                                renderColorStudioUi()
                                renderLivePreview()
                            }
                        }
                        springTap(swCell, 0.86f)
                        rLin.addView(swCell)
                    }
                }
                tgQuoteGridHost.addView(rLin)
            }

            val curIcDef = TG_QUOTE_ICONS.firstOrNull { it.id == chosenQuoteIconId }
            tvSelectedIconName.text = curIcDef?.label ?: "None"
            tgIconsStripRow.removeAllViews()

            fun addIconChip(icId: String, lbl: String) {
                val selIc = chosenQuoteIconId == icId
                val chip = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(7) }
                    background = GradientDrawable().apply {
                        cornerRadius = dp(13).toFloat()
                        setColor(if (selIc) Color.argb(46, 56, 189, 248) else colMenuBg())
                        setStroke(dp(if (selIc) 2 else 1), if (selIc) ACCENT_SKY else colHeaderStroke())
                    }
                    if (icId.isBlank()) {
                        addView(TextView(activity).apply {
                            text = "Off"; setTextColor(if (selIc) ACCENT_SKY else colTextSub())
                            textSize = 10.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        })
                    } else {
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                            setImageDrawable(TgQuoteIconDrawable(icId, if (selIc) ACCENT_SKY else colTextPrimary()))
                        })
                    }
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        chosenQuoteIconId = icId
                        renderColorStudioUi()
                        renderLivePreview()
                    }
                }
                springTap(chip, 0.86f)
                tgIconsStripRow.addView(chip)
            }
            addIconChip("", "None")
            for (ic in TG_QUOTE_ICONS) addIconChip(ic.id, ic.label)
        }

        val activeCol = getActiveTargetColor()
        swatchesRow.removeAllViews()
        for (c in curatedColors) {
            val sel = c == activeCol
            val dot = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(7) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (c == 0) colMenuBg() else c)
                    setStroke(dp(if (sel) 2 else 1), if (sel) ACCENT_SKY else colHeaderStroke())
                }
                if (c == 0) {
                    addView(TextView(activity).apply {
                        text = "Auto"; setTextColor(colTextSub()); textSize = 8.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    })
                } else if (sel) {
                    val chkDark = !((0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) < 152.0)
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER)
                        setImageDrawable(FzGlyph("check", if (chkDark) Color.parseColor("#0F172A") else Color.WHITE))
                    })
                }
                setOnClickListener {
                    setActiveTargetColor(c)
                    syncWheelFromActiveColor()
                    renderColorStudioUi()
                    renderLivePreview()
                }
            }
            springTap(dot, 0.86f)
            swatchesRow.addView(dot)
        }
    }

    colorWheel.onColorChanged = { picked ->
        if (editTarget == 2) chosenQuoteThemeId = ""
        setActiveTargetColor(picked)
        syncPickedReadout()
        renderLivePreview()
    }

    brightSeek.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(sb: android.widget.SeekBar?, p: Int, fromUser: Boolean) {
            if (fromUser && !suppressSlider) {
                val v = (0.18f + (p / 100f)).coerceIn(0.18f, 1f)
                colorWheel.setBrightness(v, notify = true)
            }
        }
        override fun onStartTrackingTouch(sb: android.widget.SeekBar?) {}
        override fun onStopTrackingTouch(sb: android.widget.SeekBar?) {}
    })

    btnResetCol.setOnClickListener {
        if (editTarget == 2) {
            chosenQuoteThemeId = ""
            chosenQuoteIconId = ""
        } else if (editTarget == 3) {
            chosenChromeMode = "OFF"
            chosenChromeStyleId = "DEFAULT"
            chosenChromeCol = 0
        }
        setActiveTargetColor(0)
        syncWheelFromActiveColor()
        renderColorStudioUi()
        renderLivePreview()
    }

    btnChromeOff.setOnClickListener {
        it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        chosenChromeMode = "OFF"
        chosenChromeCol = 0
        renderColorStudioUi()
        renderLivePreview()
    }
    btnChromeAuto.setOnClickListener {
        it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        chosenChromeMode = "AUTO"
        renderColorStudioUi()
        renderLivePreview()
    }
    btnChromeCustom.setOnClickListener {
        it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        chosenChromeMode = "CUSTOM"
        if (chosenChromeStyleId == "DEFAULT") chosenChromeStyleId = CHAT_CHROME_STYLES.first().id
        syncWheelFromActiveColor()
        renderColorStudioUi()
        renderLivePreview()
    }

    btnTabSender.setOnClickListener {
        editTarget = 0
        syncWheelFromActiveColor()
        renderColorStudioUi()
    }
    btnTabReceiver.setOnClickListener {
        editTarget = 1
        syncWheelFromActiveColor()
        renderColorStudioUi()
    }
    btnTabQuote.setOnClickListener {
        editTarget = 2
        syncWheelFromActiveColor()
        renderColorStudioUi()
    }
    btnTabChrome.setOnClickListener {
        editTarget = 3
        syncWheelFromActiveColor()
        renderColorStudioUi()
    }

    renderStyleChips()
    syncWheelFromActiveColor()
    renderColorStudioUi()
    renderLivePreview()

    // Dual 1-Tap Apply Buttons: Only for Me | For Both Sides
    val actRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
    val btnOnlyMe = TextView(activity).apply {
        text = "Only for Me"
        gravity = Gravity.CENTER; setTextColor(colTextPrimary()); textSize = 13.4f; setTypeface(null, Typeface.BOLD)
        background = GradientDrawable().apply {
            cornerRadius = dp(16).toFloat()
            setColor(colIconPillBg())
            setStroke(dp(1), colHeaderStroke())
        }
        setPadding(dp(12), dp(12), dp(12), dp(12))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(9) }
        setOnClickListener {
            bDlg.dismiss()
            applyChatBubbleStyle(activity, friend.uid, chosenId, forBothSides = false, customMineColor = chosenMineCol, customPeerColor = chosenPeerCol, customQuoteColor = chosenQuoteCol, quoteThemeId = chosenQuoteThemeId, quoteIconId = chosenQuoteIconId, chromeMode = chosenChromeMode, chromeStyleId = chosenChromeStyleId, chromeCustomColor = chosenChromeCol)
            val nm = CHAT_BUBBLE_STYLES.firstOrNull { it.id == chosenId }?.name ?: "Classic"
            Toast.makeText(activity, "Bubble set to $nm (only for you)", Toast.LENGTH_SHORT).show()
        }
    }
    val btnBothSides = TextView(activity).apply {
        text = "For Both Sides"
        gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13.4f; setTypeface(null, Typeface.BOLD)
        background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#EC4899"), ACCENT_BLUE)
        ).apply { cornerRadius = dp(16).toFloat() }
        setPadding(dp(12), dp(12), dp(12), dp(12))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.18f)
        setOnClickListener {
            bDlg.dismiss()
            applyChatBubbleStyle(activity, friend.uid, chosenId, forBothSides = true, customMineColor = chosenMineCol, customPeerColor = chosenPeerCol, customQuoteColor = chosenQuoteCol, quoteThemeId = chosenQuoteThemeId, quoteIconId = chosenQuoteIconId, chromeMode = chosenChromeMode, chromeStyleId = chosenChromeStyleId, chromeCustomColor = chosenChromeCol)
            val nm = CHAT_BUBBLE_STYLES.firstOrNull { it.id == chosenId }?.name ?: "Classic"
            Toast.makeText(activity, "Bubble set to $nm for both sides!", Toast.LENGTH_SHORT).show()
        }
    }
    springTap(btnOnlyMe, 0.95f); springTap(btnBothSides, 0.95f)
    actRow.addView(btnOnlyMe); actRow.addView(btnBothSides)
    sheet.addView(actRow)

    val sheetScroll = ScrollView(activity).apply { isVerticalScrollBarEnabled = false; addView(sheet) }
    bDlg.setContentView(sheetScroll)
    bDlg.window?.apply {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setGravity(Gravity.BOTTOM)
        setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setDimAmount(0.58f)
    }
    bDlg.show()
}

@SuppressLint("SetTextI18n", "ClickableViewAccessibility")
        internal fun NovaChatUiContext.openChatFontPickerSheet() {
    val latinFonts = loadAvailableChatFonts(activity)
    val hindiFonts = loadAvailableHindiChatFonts(activity)
    val (initLat, initHi) = splitDualChatFontKey(activeChatFontKey)
    var selLatKey = initLat
    var selHiKey = initHi
    var fontTab = 0 // 0 = English (Latin), 1 = हिंदी (Devanagari)

    val fDlg = Dialog(activity)
    fDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val sheet = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
            else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
        ).apply {
            val r = dp(24).toFloat()
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            setStroke(dp(1), colHeaderStroke())
        }
        setPadding(dp(16), dp(12), dp(16), dp(20))
    }
    sheet.addView(View(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
        background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#8B5CF6")) }
    })
    sheet.addView(TextView(activity).apply {
        text = "Dual Chat Font (English + हिंदी)"
        setTextColor(colTextPrimary()); textSize = 16.2f; setTypeface(null, Typeface.BOLD)
    })
    sheet.addView(TextView(activity).apply {
        text = "Pick English & Hindi fonts together — apply only for yourself or sync for both sides."
        setTextColor(colTextSub()); textSize = 11.2f; setPadding(0, dp(3), 0, dp(10))
    })

    // Live Bilingual Preview Card
    val prevCard = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            cornerRadius = dp(16).toFloat()
            setColor(colIconPillBg())
            setStroke(dp(1), Color.parseColor("#553B82F6"))
        }
        setPadding(dp(13), dp(10), dp(13), dp(10))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
    }
    val tvPrevPairTitle = TextView(activity).apply {
        textSize = 10.6f; setTypeface(null, Typeface.BOLD); setTextColor(ACCENT_SKY)
    }
    var selFontSizeSp = activeChatFontSizeSp.coerceIn(1f, 160f)
    val tvPrevSample = TextView(activity).apply {
        text = "Hey ${friend.name}, कल मिलते हैं भाई! ✨"
        setTextColor(colTextPrimary()); textSize = selFontSizeSp
        setPadding(0, dp(4), 0, 0)
    }
    prevCard.addView(tvPrevPairTitle); prevCard.addView(tvPrevSample)
    sheet.addView(prevCard)

    // UNIVERSAL PERSONAL FONT SIZE CONTROL (Only for Me — 1 to 160sp, type ANY number!)
    val sizeCard = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            cornerRadius = dp(15).toFloat()
            setColor(colIconPillBg())
            setStroke(dp(1), colHeaderStroke())
        }
        setPadding(dp(12), dp(9), dp(12), dp(9))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
    }
    val sizeHead = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    sizeHead.addView(TextView(activity).apply {
        text = "My Font Size (Only for Me • 1 to 160)"
        setTextColor(colTextPrimary()); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    })
    val btnResetSz = TextView(activity).apply {
        text = "Reset"
        setTextColor(ACCENT_SKY); textSize = 11f; setTypeface(null, Typeface.BOLD)
        setPadding(dp(8), dp(2), dp(4), dp(2))
    }
    sizeHead.addView(btnResetSz)
    sizeCard.addView(sizeHead)

    val sizeCtrlRow = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(7) }
    }
    var suppressSizeWatcher = false
    val etFontSize = EditText(activity).apply {
        setText(if (selFontSizeSp % 1f == 0f) selFontSizeSp.toInt().toString() else String.format(Locale.ENGLISH, "%.1f", selFontSizeSp))
        hint = "1..160"
        setTextColor(colTextPrimary()); setHintTextColor(colTextSub())
        textSize = 13.6f; gravity = Gravity.CENTER; setSingleLine(true)
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        background = GradientDrawable().apply {
            cornerRadius = dp(11).toFloat()
            setColor(if (isLight) Color.WHITE else Color.parseColor("#0F1524"))
            setStroke(dp(1), Color.parseColor("#553B82F6"))
        }
        setPadding(dp(8), dp(6), dp(8), dp(6))
        layoutParams = LinearLayout.LayoutParams(dp(74), ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(6); marginEnd = dp(6) }
    }
    fun applyDraftFontSize(nextVal: Float, updateEditText: Boolean = true) {
        selFontSizeSp = nextVal.coerceIn(1f, 160f)
        tvPrevSample.textSize = selFontSizeSp
        if (updateEditText) {
            suppressSizeWatcher = true
            val fmt = if (selFontSizeSp % 1f == 0f) selFontSizeSp.toInt().toString() else String.format(Locale.ENGLISH, "%.1f", selFontSizeSp)
            etFontSize.setText(fmt)
            etFontSize.setSelection(etFontSize.text?.length ?: 0)
            suppressSizeWatcher = false
        }
    }
    val btnSzMinus = TextView(activity).apply {
        text = "−"; gravity = Gravity.CENTER; setTextColor(colTextPrimary()); textSize = 17f; setTypeface(null, Typeface.BOLD)
        background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(if (isLight) Color.WHITE else Color.parseColor("#1D263B")); setStroke(dp(1), colHeaderStroke()) }
        layoutParams = LinearLayout.LayoutParams(dp(36), dp(34))
        setOnClickListener { applyDraftFontSize((selFontSizeSp - 1f).coerceAtLeast(1f)) }
    }
    val btnSzPlus = TextView(activity).apply {
        text = "+"; gravity = Gravity.CENTER; setTextColor(colTextPrimary()); textSize = 17f; setTypeface(null, Typeface.BOLD)
        background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(if (isLight) Color.WHITE else Color.parseColor("#1D263B")); setStroke(dp(1), colHeaderStroke()) }
        layoutParams = LinearLayout.LayoutParams(dp(36), dp(34))
        setOnClickListener { applyDraftFontSize((selFontSizeSp + 1f).coerceAtMost(160f)) }
    }
    sizeCtrlRow.addView(btnSzMinus); sizeCtrlRow.addView(etFontSize); sizeCtrlRow.addView(btnSzPlus)

    val quickRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    for (qVal in listOf(1f, 8f, 12f, 15f, 20f, 28f, 40f)) {
        val chip = TextView(activity).apply {
            text = "${qVal.toInt()}"
            setTextColor(colTextPrimary()); textSize = 10.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(if (isLight) Color.WHITE else Color.parseColor("#1D263B")); setStroke(dp(1), colHeaderStroke()) }
            setPadding(dp(9), dp(6), dp(9), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(5) }
            setOnClickListener { applyDraftFontSize(qVal) }
        }
        quickRow.addView(chip)
    }
    sizeCtrlRow.addView(HorizontalScrollView(activity).apply {
        isHorizontalScrollBarEnabled = false
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(4) }
        addView(quickRow)
    })
    sizeCard.addView(sizeCtrlRow)
    sheet.addView(sizeCard)

    btnResetSz.setOnClickListener { applyDraftFontSize(DEFAULT_CHAT_FONT_SIZE_SP) }
    etFontSize.addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
        override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        override fun afterTextChanged(s: Editable?) {
            if (suppressSizeWatcher) return
            val parsed = s?.toString()?.trim()?.toFloatOrNull()
            if (parsed != null && parsed >= 1f) {
                applyDraftFontSize(parsed, updateEditText = false)
            }
        }
    })

    // Dual Script Tabs: English (Latin) | हिंदी (Devanagari)
    val tabRow = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
    }
    val btnTabEng = TextView(activity).apply {
        text = "English (Latin)"; gravity = Gravity.CENTER; textSize = 12f; setTypeface(null, Typeface.BOLD)
        setPadding(dp(10), dp(8), dp(10), dp(8))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
    }
    val btnTabHi = TextView(activity).apply {
        text = "हिंदी (Devanagari)"; gravity = Gravity.CENTER; textSize = 12f; setTypeface(null, Typeface.BOLD)
        setPadding(dp(10), dp(8), dp(10), dp(8))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    }
    tabRow.addView(btnTabEng); tabRow.addView(btnTabHi)
    sheet.addView(tabRow)

    val sc = ScrollView(activity).apply {
        isVerticalScrollBarEnabled = false
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(260)).apply { bottomMargin = dp(12) }
    }
    val listCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    sc.addView(listCol)
    sheet.addView(sc)

    fun updateDualPreview() {
        val combined = combineDualChatFontKey(selLatKey, selHiKey)
        val mergedTf = resolveChatTypeface(activity, combined)
        tvPrevPairTitle.text = "ACTIVE PAIR: ${formatChatFontDisplayLabel(activity, combined)}"
        tvPrevSample.typeface = mergedTf
    }

    fun renderFontRows() {
        btnTabEng.setTextColor(if (fontTab == 0) Color.WHITE else colTextSub())
        btnTabEng.background = GradientDrawable().apply {
            cornerRadius = dp(13).toFloat()
            setColor(if (fontTab == 0) ACCENT_BLUE else colIconPillBg())
            if (fontTab != 0) setStroke(dp(1), colHeaderStroke())
        }
        btnTabHi.setTextColor(if (fontTab == 1) Color.WHITE else colTextSub())
        btnTabHi.background = GradientDrawable().apply {
            cornerRadius = dp(13).toFloat()
            setColor(if (fontTab == 1) Color.parseColor("#8B5CF6") else colIconPillBg())
            if (fontTab != 1) setStroke(dp(1), colHeaderStroke())
        }
        listCol.removeAllViews()
        val items = if (fontTab == 0) latinFonts else hindiFonts
        val activeSel = if (fontTab == 0) selLatKey else selHiKey
        for ((fk, fName, tf) in items) {
            val isSel = fk == activeSel
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(15).toFloat()
                    setColor(if (isSel) Color.argb(30, 59, 130, 246) else colIconPillBg())
                    setStroke(dp(1), if (isSel) ACCENT_SKY else colHeaderStroke())
                }
                setPadding(dp(13), dp(10), dp(13), dp(10))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                setOnClickListener {
                    if (fontTab == 0) selLatKey = fk else selHiKey = fk
                    updateDualPreview()
                    renderFontRows()
                }
            }
            val colT = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            colT.addView(TextView(activity).apply {
                text = fName; typeface = tf
                setTextColor(if (isSel) ACCENT_SKY else colTextPrimary()); textSize = 14.2f
            })
            colT.addView(TextView(activity).apply {
                text = if (fontTab == 0) "Hey ${friend.name}, kaise ho? ✨" else "नमस्ते ${friend.name}, आज का दिन मस्त है! ✨"
                typeface = tf
                setTextColor(colTextSub()); textSize = 12f; setPadding(0, dp(2), 0, 0)
            })
            row.addView(colT)
            if (isSel) {
                row.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
                    setImageDrawable(FzGlyph("check", ACCENT_SKY))
                })
            }
            springTap(row, 0.96f)
            listCol.addView(row)
        }
        if (fontTab == 1 && hindiFonts.size <= 1) {
            listCol.addView(TextView(activity).apply {
                text = "Tip: Add Hindi .ttf fonts (like hi_kalam.ttf, hi_rozha.ttf, hi_amita.ttf) in app/src/main/assets/fonts/ and they will appear here automatically!"
                setTextColor(colTextSub()); textSize = 11f
                setPadding(dp(6), dp(4), dp(6), dp(6))
            })
        }
    }

    btnTabEng.setOnClickListener { fontTab = 0; renderFontRows() }
    btnTabHi.setOnClickListener { fontTab = 1; renderFontRows() }
    updateDualPreview()
    renderFontRows()

    fun commitChosenFont(forBothSides: Boolean) {
        fDlg.dismiss()
        val finalKey = combineDualChatFontKey(selLatKey, selHiKey)
        val finalLabel = formatChatFontDisplayLabel(activity, finalKey)
        val finalTf = resolveChatTypeface(activity, finalKey)
        activeChatFontKey = finalKey
        activeChatTypeface = finalTf
        activeChatFontSizeSp = selFontSizeSp
        setChatFontSizeSpLocal(activity, myUid, friend.uid, selFontSizeSp)
        etMsg.typeface = finalTf
        roomLyricsKineticView.setTypeface(finalTf)
        changeAndSyncChatFont(activity, friend.uid, finalKey, finalLabel, forBothSides = forBothSides)
        rowViewCache.evictAll()
        hasCompletedInitialRender = false
        renderChatMessages(false)
        val szStr = if (selFontSizeSp % 1f == 0f) "${selFontSizeSp.toInt()}" else String.format(Locale.ENGLISH, "%.1f", selFontSizeSp)
        val scopeTxt = if (forBothSides) "both sides" else "only for you"
        Toast.makeText(activity, "Font: $finalLabel ($scopeTxt) • Size: ${szStr}sp", Toast.LENGTH_SHORT).show()
    }

    // Dual 1-Tap Apply Buttons: Only for Me | For Both Sides
    val fontActRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
    val btnFontOnlyMe = TextView(activity).apply {
        text = "Only for Me"
        gravity = Gravity.CENTER; setTextColor(colTextPrimary()); textSize = 13.4f; setTypeface(null, Typeface.BOLD)
        background = GradientDrawable().apply {
            cornerRadius = dp(16).toFloat()
            setColor(colIconPillBg())
            setStroke(dp(1), colHeaderStroke())
        }
        setPadding(dp(12), dp(12), dp(12), dp(12))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(9) }
        setOnClickListener { commitChosenFont(forBothSides = false) }
    }
    val btnFontBothSides = TextView(activity).apply {
        text = "For Both Sides"
        gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13.4f; setTypeface(null, Typeface.BOLD)
        background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#8B5CF6"), ACCENT_BLUE)
        ).apply { cornerRadius = dp(16).toFloat() }
        setPadding(dp(12), dp(12), dp(12), dp(12))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.18f)
        setOnClickListener { commitChosenFont(forBothSides = true) }
    }
    springTap(btnFontOnlyMe, 0.95f); springTap(btnFontBothSides, 0.95f)
    fontActRow.addView(btnFontOnlyMe); fontActRow.addView(btnFontBothSides)
    sheet.addView(fontActRow)

    fDlg.setContentView(sheet)
    fDlg.window?.apply {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setGravity(Gravity.BOTTOM)
        setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setDimAmount(0.55f)
    }
    fDlg.show()
}

@SuppressLint("SetTextI18n", "ClickableViewAccessibility")
        internal fun NovaChatUiContext.openChatDateFilterSheet() {
    try {
        val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(etChatSearch.windowToken, 0)
    } catch (_: Throwable) {}
    val allMsgsD = getLocalMessagesWith(activity, fKey).filter { !it.isSystemMsg }
    // Group available dates in this chat (newest first)
    data class DaySummary(val bucket: Int, val label: String, val sampleTs: Long, val count: Int)
    val byDay = LinkedHashMap<Int, Pair<Long, Int>>()
    for (m in allMsgsD.asReversed()) {
        val b = chatDayBucket(m.tsMs)
        val prev = byDay[b]
        byDay[b] = if (prev == null) (m.tsMs to 1) else (prev.first to (prev.second + 1))
    }
    val dayList = byDay.entries.map { (b, pair) ->
        DaySummary(b, formatChatDayDivider(pair.first), pair.first, pair.second)
    }

    val dDlg = Dialog(activity)
    dDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val sheet = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F4F7FC"))
            else intArrayOf(Color.parseColor("#FA151C2C"), Color.parseColor("#FC090D16"))
        ).apply {
            val r = dp(24).toFloat()
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            setStroke(dp(1), colHeaderStroke())
        }
        setPadding(dp(16), dp(12), dp(16), dp(18))
    }
    sheet.addView(View(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
        background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(ACCENT_SKY) }
    })
    val headR = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    headR.addView(ImageView(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(19), dp(19)).apply { marginEnd = dp(8) }
        setImageDrawable(FzGlyph("calendar_search", ACCENT_SKY))
    })
    headR.addView(TextView(activity).apply {
        text = "Jump to Date / Filter"
        setTextColor(colTextPrimary()); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    })
    if (activeSearchDateBucket != null) {
        headR.addView(TextView(activity).apply {
            text = "Clear"
            setTextColor(Color.parseColor("#EF4444")); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), dp(4), dp(6), dp(4))
            setOnClickListener {
                activeSearchDateBucket = null
                activeSearchDateLabel = ""
                dDlg.dismiss()
                runChatSearch(etChatSearch.text?.toString().orEmpty())
            }
        })
    }
    sheet.addView(headR)

    val btnPickCalendar = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(ACCENT_SKY, ACCENT_BLUE)).apply {
            cornerRadius = dp(15).toFloat()
        }
        setPadding(dp(14), dp(11), dp(14), dp(11))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(12); bottomMargin = dp(12)
        }
        addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply { marginEnd = dp(8) }
            setImageDrawable(FzGlyph("calendar_search", Color.WHITE))
        })
        addView(TextView(activity).apply {
            text = "Pick Any Date from Calendar"
            setTextColor(Color.WHITE); textSize = 13.4f; setTypeface(null, Typeface.BOLD)
        })
        setOnClickListener {
            dDlg.dismiss()
            val cal = Calendar.getInstance()
            android.app.DatePickerDialog(
                activity,
                { _, year, month, dayOfMonth ->
                    val pickedCal = Calendar.getInstance().apply {
                        set(year, month, dayOfMonth, 12, 0, 0)
                    }
                    activeSearchDateBucket = chatDayBucket(pickedCal.timeInMillis)
                    activeSearchDateLabel = formatChatDayDivider(pickedCal.timeInMillis)
                    runChatSearch(etChatSearch.text?.toString().orEmpty())
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }
    }
    springTap(btnPickCalendar, 0.96f)
    sheet.addView(btnPickCalendar)

    if (dayList.isNotEmpty()) {
        sheet.addView(TextView(activity).apply {
            text = "ACTIVE DATES IN THIS CHAT (${dayList.size})"
            setTextColor(colTextSub()); textSize = 10.6f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
            setPadding(dp(2), 0, 0, dp(8))
        })
        val sc = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(260))
        }
        val dCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        for (ds in dayList) {
            val isSel = activeSearchDateBucket == ds.bucket
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (isSel) Color.argb(32, 56, 189, 248) else colIconPillBg())
                    setStroke(dp(1), if (isSel) ACCENT_SKY else colHeaderStroke())
                }
                setPadding(dp(13), dp(11), dp(13), dp(11))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(7)
                }
                setOnClickListener {
                    activeSearchDateBucket = ds.bucket
                    activeSearchDateLabel = ds.label
                    dDlg.dismiss()
                    runChatSearch(etChatSearch.text?.toString().orEmpty())
                }
            }
            row.addView(TextView(activity).apply {
                text = ds.label
                setTextColor(if (isSel) ACCENT_SKY else colTextPrimary())
                textSize = 13.8f; setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(TextView(activity).apply {
                text = "${ds.count} msg${if (ds.count == 1) "" else "s"}"
                setTextColor(colTextSub()); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
            })
            springTap(row, 0.96f)
            dCol.addView(row)
        }
        sc.addView(dCol)
        sheet.addView(sc)
    }
    dDlg.setContentView(sheet)
    dDlg.window?.apply {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setGravity(Gravity.BOTTOM)
        setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setDimAmount(0.55f)
    }
    dDlg.show()
}

@SuppressLint("SetTextI18n", "ClickableViewAccessibility")
        internal fun NovaChatUiContext.openInChatFriendProfileInfo() {
    val fresh = friendProfiles[friend.uid] ?: friend
    var pClosing = false
    var pCloseAction: (() -> Unit)? = null
    val pDlg = object : Dialog(activity) {
        @Suppress("DEPRECATION")
        override fun onBackPressed() {
            pCloseAction?.invoke() ?: super.onBackPressed()
        }
    }
    pDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

    val pageBgCol = if (isLight) Color.parseColor("#F4F7FC") else Color.parseColor("#070A10")
    val cardSurface = if (isLight) Color.WHITE else Color.parseColor("#111726")
    val cardStroke = if (isLight) Color.parseColor("#160F172A") else Color.parseColor("#1FFFFFFF")
    val divCol = if (isLight) Color.parseColor("#E2E8F0") else Color.parseColor("#16FFFFFF")
    val screenW = activity.resources.displayMetrics.widthPixels.toFloat()

    val pHost = FrameLayout(activity).apply {
        setBackgroundColor(Color.TRANSPARENT)
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }
    val pScrim = View(activity).apply {
        setBackgroundColor(Color.BLACK)
        alpha = 0f
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
    }
    val pRoot = FrameLayout(activity).apply {
        setBackgroundColor(pageBgCol)
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
    }
    pHost.addView(pScrim)
    pHost.addView(pRoot)

    fun dismissSlideOut() {
        if (pClosing) return
        pClosing = true
        pScrim.animate().cancel()
        pRoot.animate().cancel()
        pScrim.animate().alpha(0f).setDuration(175L).start()
        pRoot.animate()
            .translationX(screenW)
            .setDuration(190L)
            .setInterpolator(PathInterpolator(0.25f, 0.85f, 0.25f, 1.0f))
            .withEndAction { try { pDlg.dismiss() } catch (_: Throwable) {} }
            .start()
    }
    pCloseAction = { dismissSlideOut() }
    activeProfileDismissCb = {
        activeProfileDismissCb = null
        try { pDlg.dismiss() } catch (_: Throwable) {}
    }

    val pScroll = ScrollView(activity).apply {
        isVerticalScrollBarEnabled = false
        clipToPadding = false
        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
    }
    val pCol = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(16), dp(80) + lastSysTop, dp(16), dp(38) + lastEffBottom)
    }
    pScroll.addView(pCol)
    pRoot.addView(pScroll)

    // Sticky Frosted Top App Bar with live WindowInsets (ZERO clipped avatar ever!)
    val pTopBar = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (isLight) intArrayOf(Color.parseColor("#FCF4F7FC"), Color.parseColor("#F2F4F7FC"))
            else intArrayOf(Color.parseColor("#FC070A10"), Color.parseColor("#F2070A10"))
        )
        elevation = dp(4).toFloat()
        setPadding(dp(14), dp(12) + lastSysTop, dp(14), dp(12))
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)
    }
    ViewCompat.setOnApplyWindowInsetsListener(pRoot) { _, insets ->
        val sTop = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top.coerceAtLeast(lastSysTop)
        val nBot = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom.coerceAtLeast(lastEffBottom)
        pTopBar.setPadding(dp(14), dp(12) + sTop, dp(14), dp(12))
        pCol.setPadding(dp(16), dp(78) + sTop, dp(16), dp(38) + nBot)
        insets
    }
    val pBackBtn = FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(cardSurface)
            setStroke(dp(1), cardStroke)
        }
        addView(ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
            setImageDrawable(FzGlyph("back", colIconTint()))
        })
        setOnClickListener { dismissSlideOut() }
    }
    springTap(pBackBtn, 0.88f)
    pTopBar.addView(pBackBtn)
    pTopBar.addView(TextView(activity).apply {
        text = "Contact Info"
        setTextColor(colTextPrimary()); textSize = 17.5f; setTypeface(null, Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    })
    if (fresh.friendCode.isNotBlank()) {
        val topIdBtn = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat(); setColor(cardSurface); setStroke(dp(1), cardStroke)
            }
            setPadding(dp(10), dp(7), dp(10), dp(7))
            addView(TextView(activity).apply {
                text = "ID • ${fresh.friendCode}"
                setTextColor(colTextPrimary()); textSize = 11f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            })
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginStart = dp(6) }
                setImageDrawable(FzGlyph("copy", ACCENT_BLUE))
            })
            setOnClickListener {
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Friend ID", fresh.friendCode))
                Toast.makeText(activity, "Copied ID: ${fresh.friendCode}", Toast.LENGTH_SHORT).show()
            }
        }
        springTap(topIdBtn, 0.92f)
        pTopBar.addView(topIdBtn)
    }
    pRoot.addView(pTopBar)

    // Custom Smooth Pill Toggle Builder (WhatsApp / iOS Pro Switch!)
    fun buildProSwitchView(initialOn: Boolean): Pair<FrameLayout, (Boolean) -> Unit> {
        val track = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(if (initialOn) ACCENT_BLUE else (if (isLight) Color.parseColor("#CBD5E1") else Color.parseColor("#2A3348")))
        }
        val thumb = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER_VERTICAL or Gravity.START).apply {
                marginStart = dp(3)
            }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
            elevation = dp(2).toFloat()
            translationX = if (initialOn) dp(18).toFloat() else 0f
        }
        val sw = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(26))
            background = track
            addView(thumb)
        }
        val setter: (Boolean) -> Unit = { on ->
            track.setColor(if (on) ACCENT_BLUE else (if (isLight) Color.parseColor("#CBD5E1") else Color.parseColor("#2A3348")))
            thumb.animate().translationX(if (on) dp(18).toFloat() else 0f).setDuration(155L).setInterpolator(DecelerateInterpolator()).start()
        }
        return sw to setter
    }

    // 1. COHESIVE FLAGSHIP HERO PROFILE CARD
    val heroCard = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (isLight) intArrayOf(Color.parseColor("#FFFFFF"), Color.parseColor("#F8FAFF"))
            else intArrayOf(Color.parseColor("#141B2D"), Color.parseColor("#0F1523"))
        ).apply {
            cornerRadius = dp(24).toFloat()
            setStroke(dp(1), cardStroke)
        }
        elevation = dp(if (isLight) 3 else 2).toFloat()
        setPadding(dp(16), dp(20), dp(16), dp(18))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(4); bottomMargin = dp(14)
        }
    }

    val heroAvRing = FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(96), dp(96)).apply { bottomMargin = dp(12) }
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(cardSurface)
            setStroke(dp(3), if (fresh.isRecentlyOnline()) GREEN else Color.parseColor("#553B82F6"))
        }
        setPadding(dp(4), dp(4), dp(4), dp(4))
    }
    val ivHeroAv = ImageView(activity).apply {
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        scaleType = ImageView.ScaleType.CENTER_CROP
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) { o.setOval(0, 0, v.width, v.height) }
        }
        clipToOutline = true
    }
    if (fresh.photoUrl.startsWith("http")) {
        Glide.with(activity).load(fresh.photoUrl).override(240, 240).centerCrop().into(ivHeroAv)
    } else {
        ivHeroAv.setBackgroundColor(ACCENT_BLUE)
        ivHeroAv.setImageDrawable(FzGlyph("user_avatar", Color.WHITE))
    }
    heroAvRing.addView(ivHeroAv)
    heroAvRing.addView(View(activity).apply {
        layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.BOTTOM or Gravity.END).apply {
            marginEnd = dp(3); bottomMargin = dp(3)
        }
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (fresh.isRecentlyOnline()) GREEN else Color.parseColor("#94A3B8"))
            setStroke(dp(3), cardSurface)
        }
    })
    heroCard.addView(heroAvRing)

    val hNameRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
    hNameRow.addView(TextView(activity).apply {
        text = fresh.name; setTextColor(colTextPrimary()); textSize = 21.5f; setTypeface(null, Typeface.BOLD)
    })
    NovaPremiumSystem.createVerifiedBadgeDrawable(fresh.planTier, isOwner = false)?.let { vd ->
        hNameRow.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(19), dp(19)).apply { marginStart = dp(6) }
            setImageDrawable(vd)
        })
    }
    heroCard.addView(hNameRow)

    heroCard.addView(TextView(activity).apply {
        text = formatFriendLastSeen(fresh)
        setTextColor(if (fresh.isRecentlyOnline()) GREEN else colTextSub())
        textSize = 12.2f; gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(10))
    })

    val hBadges = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
    }
    val pColAcc = NovaPremiumSystem.getPlanAccentColor(fresh.planTier)
    hBadges.addView(TextView(activity).apply {
        text = NovaPremiumSystem.getPlanBadgeText(fresh.planTier)
        setTextColor(pColAcc); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.06f
        background = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(Color.argb(26, Color.red(pColAcc), Color.green(pColAcc), Color.blue(pColAcc)))
            setStroke(dp(1), Color.argb(90, Color.red(pColAcc), Color.green(pColAcc), Color.blue(pColAcc)))
        }
        setPadding(dp(10), dp(4), dp(10), dp(4))
    })
    if (fresh.specialTag.isNotBlank()) {
        hBadges.addView(TextView(activity).apply {
            text = fresh.specialTag
            setTextColor(ACCENT_SKY); textSize = 10f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.argb(24, 59, 130, 246))
                setStroke(dp(1), Color.argb(80, 59, 130, 246))
            }
            setPadding(dp(10), dp(4), dp(10), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(7) }
        })
    }
    heroCard.addView(hBadges)
    pCol.addView(heroCard)

    // 2. WHATSAPP-PRO 4-CARD QUICK ACTION ROW: [Message] [Mute] [Live Room] [Lock]
    var mutedNow = isFriendChatMuted(activity, friend.uid)
    var lockedNow = isFriendChatLocked(activity, friend.uid)

    val quickGrid = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(16) }
    }
    fun makeQuickTile(icon: String, label: String, tint: Int, addEndMargin: Boolean, onTap: () -> Unit): Triple<LinearLayout, ImageView, TextView> {
        val iv = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { bottomMargin = dp(6) }
            setImageDrawable(FzGlyph(icon, tint))
        }
        val tv = TextView(activity).apply {
            text = label; setTextColor(colTextPrimary()); textSize = 11f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            maxLines = 1
        }
        val tile = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(cardSurface); setStroke(dp(1), cardStroke) }
            elevation = dp(if (isLight) 2 else 1).toFloat()
            setPadding(dp(6), dp(13), dp(6), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (addEndMargin) marginEnd = dp(8)
            }
            addView(iv); addView(tv)
            setOnClickListener { onTap() }
        }
        springTap(tile, 0.91f)
        return Triple(tile, iv, tv)
    }

    lateinit var syncMuteUi: () -> Unit
    lateinit var syncLockUi: () -> Unit

    val (qMsgTile, _, _) = makeQuickTile("chat", "Message", ACCENT_BLUE, true) { dismissSlideOut() }
    val (qMuteTile, qMuteIv, qMuteTv) = makeQuickTile(
        if (mutedNow) "bell_off" else "bell",
        if (mutedNow) "Unmute" else "Mute",
        if (mutedNow) Color.parseColor("#F59E0B") else ACCENT_BLUE,
        true
    ) {
        mutedNow = !mutedNow
        setFriendChatMuted(activity, friend.uid, mutedNow)
        syncMuteUi()
        Toast.makeText(activity, if (mutedNow) "Notifications muted for ${fresh.name}" else "Notifications unmuted", Toast.LENGTH_SHORT).show()
    }
    val (qRoomTile, _, _) = makeQuickTile("room_invite", "Live Room", GREEN, true) {
        inviteFriendToRoom(activity, fresh) { _, msg -> Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show() }
    }
    val (qLockTile, qLockIv, qLockTv) = makeQuickTile(
        if (lockedNow) "lock" else "unlock",
        if (lockedNow) "Locked" else "Lock",
        if (lockedNow) Color.parseColor("#8B5CF6") else ACCENT_BLUE,
        false
    ) {
        val hasPin = getChatLockPin(activity).length == 4
        if (!lockedNow) {
            if (!hasPin) {
                showChatLockPinGate(activity, "Create Chat Lock PIN", "Set a 4-digit PIN to lock private chats", isSetupMode = true, lightMode = isLight) {
                    lockedNow = true; setFriendChatLocked(activity, friend.uid, true); syncLockUi()
                    Toast.makeText(activity, "Chat locked with PIN!", Toast.LENGTH_SHORT).show()
                }
            } else {
                lockedNow = true; setFriendChatLocked(activity, friend.uid, true); syncLockUi()
                Toast.makeText(activity, "Chat locked!", Toast.LENGTH_SHORT).show()
            }
        } else {
            showChatLockPinGate(activity, "Unlock Chat Lock", "Enter your 4-digit PIN to turn off Chat Lock", isSetupMode = false, lightMode = isLight) {
                lockedNow = false; setFriendChatLocked(activity, friend.uid, false); syncLockUi()
                Toast.makeText(activity, "Chat lock disabled", Toast.LENGTH_SHORT).show()
            }
        }
    }
    quickGrid.addView(qMsgTile); quickGrid.addView(qMuteTile); quickGrid.addView(qRoomTile); quickGrid.addView(qLockTile)
    pCol.addView(quickGrid)

    // 3. LIVE NOW PLAYING / LAST PLAYED CARD
    if (fresh.nowPlayingTitle.isNotBlank()) {
        val npCard = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat(); setColor(cardSurface)
                setStroke(dp(1), if (fresh.isActivelyListening()) Color.parseColor("#5510B981") else cardStroke)
            }
            elevation = dp(if (isLight) 2 else 1).toFloat()
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
        }
        val ivNpArt = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(12) }
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(11).toFloat()) }
            }
            clipToOutline = true
        }
        if (fresh.nowPlayingArt.startsWith("http")) Glide.with(activity).load(fresh.nowPlayingArt).override(120, 120).centerCrop().into(ivNpArt)
        else { ivNpArt.setBackgroundColor(ACCENT_BLUE); ivNpArt.setImageDrawable(FzGlyph("headphones", Color.WHITE)) }

        val npCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        npCol.addView(TextView(activity).apply {
            text = if (fresh.isActivelyListening()) "LISTENING NOW" else "LAST PLAYED"
            setTextColor(if (fresh.isActivelyListening()) GREEN else colTextSub())
            textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
        })
        npCol.addView(TextView(activity).apply {
            text = fresh.nowPlayingTitle; setTextColor(colTextPrimary()); textSize = 13.8f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        npCol.addView(TextView(activity).apply {
            text = fresh.nowPlayingArtist.ifBlank { "NovaMusic" }; setTextColor(colTextSub()); textSize = 11.2f
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        val ivNpPlayGlyph = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
            setImageDrawable(FzGlyph("play", Color.WHITE))
        }
        val pbNpLoading = ProgressBar(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
            isIndeterminate = true
            indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            visibility = View.GONE
        }
        var isResolvingProfileSong = false
        fun syncContactInfoPlayGlyph(animatePop: Boolean) {
            val cur = NovaMusicEngine.currentTrack
            val same = cur != null && (
                (fresh.nowPlayingId.isNotBlank() && cur.id == fresh.nowPlayingId) ||
                    cur.title.equals(fresh.nowPlayingTitle, true) ||
                    cleanProfileSongTitle(cur.title).equals(cleanProfileSongTitle(fresh.nowPlayingTitle), true)
                )
            val isBufferingNow = isResolvingProfileSong || (same && NovaMusicEngine.isLoading)
            if (isBufferingNow) {
                ivNpPlayGlyph.visibility = View.GONE
                pbNpLoading.visibility = View.VISIBLE
                return
            }
            pbNpLoading.visibility = View.GONE
            ivNpPlayGlyph.visibility = View.VISIBLE
            val showPause = same && NovaMusicEngine.isPlaying
            val wantTag = if (showPause) "pause" else "play"
            if (ivNpPlayGlyph.tag != wantTag) {
                ivNpPlayGlyph.tag = wantTag
                if (animatePop) {
                    ivNpPlayGlyph.animate().cancel()
                    ivNpPlayGlyph.animate().scaleX(0.55f).scaleY(0.55f).rotation(if (showPause) 90f else -90f).setDuration(85L).withEndAction {
                        ivNpPlayGlyph.setImageDrawable(FzGlyph(wantTag, Color.WHITE))
                        ivNpPlayGlyph.rotation = if (showPause) -70f else 70f
                        ivNpPlayGlyph.animate().scaleX(1f).scaleY(1f).rotation(0f).setDuration(175L).setInterpolator(OvershootInterpolator(1.8f)).start()
                    }.start()
                } else {
                    ivNpPlayGlyph.setImageDrawable(FzGlyph(wantTag, Color.WHITE))
                }
            }
        }
        val contactInfoMusicListener: (NovaTrack?, Boolean) -> Unit = { _, _ ->
            mainHandler.post { if (pDlg.isShowing) syncContactInfoPlayGlyph(animatePop = true) }
        }
        NovaMusicEngine.addListener(contactInfoMusicListener)
        pDlg.setOnDismissListener {
            NovaMusicEngine.removeListener(contactInfoMusicListener)
        }
        syncContactInfoPlayGlyph(animatePop = false)

        val npPlayBtn = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(GREEN) }
            addView(ivNpPlayGlyph)
            addView(pbNpLoading)
            setOnClickListener {
                if (isResolvingProfileSong) return@setOnClickListener
                resolveAndToggleFriendProfileSong(activity, fresh) { loading ->
                    isResolvingProfileSong = loading
                    if (pDlg.isShowing) syncContactInfoPlayGlyph(animatePop = !loading)
                }
                syncContactInfoPlayGlyph(animatePop = true)
            }
        }
        springTap(npPlayBtn, 0.86f)
        npCard.addView(ivNpArt); npCard.addView(npCol); npCard.addView(npPlayBtn)
        pCol.addView(npCard)
    }

    // 4. MUSIC TASTE & VIBE CARD
    val tasteGroup = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(cardSurface); setStroke(dp(1), cardStroke) }
        elevation = dp(if (isLight) 2 else 1).toFloat()
        setPadding(dp(12), dp(13), dp(12), dp(13))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
    }
    fun addVibeCol(lbl: String, v: String) {
        tasteGroup.addView(LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(activity).apply { text = lbl; setTextColor(colTextSub()); textSize = 10f; setTypeface(null, Typeface.BOLD) })
            addView(TextView(activity).apply {
                text = v.ifBlank { "—" }; setTextColor(colTextPrimary()); textSize = 13f; setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(3), 0, 0); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
        })
    }
    addVibeCol("LANGUAGE", fresh.primaryLang)
    addVibeCol("VIBE MOOD", fresh.mood)
    addVibeCol("TOP ARTIST", fresh.topArtists)
    pCol.addView(tasteGroup)

    // 5. UNIFIED SHARED MEDIA, SONGS, VOICE & FILES HUB CARD (AT TOP — TAP FOR FULL FILTERED HUB!)
    val allChatMsgsInfo = getLocalMessagesWith(activity, fKey)
    val unifiedPreviewItems = allChatMsgsInfo.asReversed().filter {
        !it.isViewOnce && (it.mediaType.isNotBlank() || it.songTitle.isNotBlank()) && it.mediaType != "STICKER" && it.mediaType != "STICKER_PACK" && it.mediaType != "GIF"
    }
    val unifiedCard = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(cardSurface); setStroke(dp(1), cardStroke) }
        elevation = dp(if (isLight) 2 else 1).toFloat()
        setPadding(dp(14), dp(12), dp(14), dp(12))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
    }
    val uHeadRow = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(0, 0, 0, if (unifiedPreviewItems.isNotEmpty()) dp(10) else dp(2))
        setOnClickListener { openUnifiedMediaHubDialog("ALL") }
    }
    uHeadRow.addView(TextView(activity).apply {
        text = "Media, Songs & Files (${unifiedPreviewItems.size})"
        setTextColor(colTextPrimary()); textSize = 13.4f; setTypeface(null, Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    })
    uHeadRow.addView(TextView(activity).apply {
        text = "See All  ›"
        setTextColor(ACCENT_SKY); textSize = 12f; setTypeface(null, Typeface.BOLD)
    })
    unifiedCard.addView(uHeadRow)

    if (unifiedPreviewItems.isEmpty()) {
        unifiedCard.addView(TextView(activity).apply {
            text = "Photos, videos, songs, voice notes, files & links shared in this chat will appear here."
            setTextColor(colTextSub()); textSize = 11.4f; setPadding(0, dp(4), 0, dp(2))
        })
    } else {
        val uStrip = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        for (mm in unifiedPreviewItems.take(14)) {
            val tile = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(84), dp(84)).apply { marginEnd = dp(8) }
                background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(colIconPillBg()) }
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(13).toFloat()) }
                }
                clipToOutline = true
                setOnClickListener {
                    when {
                        mm.songTitle.isNotBlank() -> handleChatSongToggle(NovaTrack(mm.songId.ifBlank { "sh_${mm.id}" }, mm.songTitle, mm.songArtist, mm.songStreamUrl, mm.songArtUrl.takeIf { it.isNotBlank() }, false))
                        mm.mediaType == "VOICE" -> toggleVoicePlayback(activity, friend.uid, mm)
                        mm.mediaType == "ALBUM" -> openMediaWithTgMenu(mm, 0)
                        else -> openMediaWithTgMenu(mm, -1)
                    }
                }
            }
            when {
                mm.songTitle.isNotBlank() -> {
                    val ivS = ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        scaleType = ImageView.ScaleType.CENTER_CROP
                    }
                    if (mm.songArtUrl.startsWith("http")) Glide.with(activity).load(mm.songArtUrl).override(160, 160).centerCrop().into(ivS)
                    else { ivS.setBackgroundColor(ACCENT_BLUE); ivS.setImageDrawable(FzGlyph("headphones", Color.WHITE)) }
                    tile.addView(ivS)
                    tile.addView(TextView(activity).apply {
                        text = mm.songTitle; setTextColor(Color.WHITE); textSize = 9.2f; setTypeface(null, Typeface.BOLD)
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                        setBackgroundColor(Color.parseColor("#B8000000")); setPadding(dp(5), dp(3), dp(5), dp(3))
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
                    })
                }
                mm.mediaType == "IMAGE" || mm.mediaType == "VIDEO" || mm.mediaType == "ALBUM" -> {
                    val ivM = ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        scaleType = ImageView.ScaleType.CENTER_CROP
                    }
                    val srcM: Any? = if (mm.mediaType == "ALBUM") {
                        val fo = try { JSONArray(mm.albumItemsJson).optJSONObject(0) } catch (_: Throwable) { null }
                        fo?.optString("localPath", "")?.takeIf { it.isNotBlank() && java.io.File(it).exists() }?.let { java.io.File(it) }
                            ?: fo?.optString("url", "")?.takeIf { it.startsWith("http") }
                    } else {
                        mm.mediaLocalPath.takeIf { it.isNotBlank() && java.io.File(it).exists() }?.let { java.io.File(it) }
                            ?: mm.mediaUrl.takeIf { it.startsWith("http") }
                    }
                    if (srcM != null) try { Glide.with(activity).load(srcM).override(180, 180).centerCrop().into(ivM) } catch (_: Throwable) {}
                    tile.addView(ivM)
                    if (mm.mediaType == "VIDEO") {
                        tile.addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                            setImageDrawable(FzGlyph("play", Color.WHITE))
                        })
                    }
                }
                mm.mediaType == "VOICE" -> {
                    val vCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(6), dp(6), dp(6), dp(6))
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    }
                    vCol.addView(FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { bottomMargin = dp(5) }
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(ACCENT_BLUE) }
                        addView(ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER); setImageDrawable(FzGlyph("mic", Color.WHITE)) })
                    })
                    vCol.addView(TextView(activity).apply {
                        text = "Voice • ${formatVoiceDurationShort(mm.voiceDurationMs)}"
                        setTextColor(colTextPrimary()); textSize = 9.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                    })
                    tile.addView(vCol)
                }
                else -> {
                    val docCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(6), dp(6), dp(6), dp(6))
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    }
                    docCol.addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
                        setImageDrawable(FzGlyph("file_doc", if (mm.mediaType == "PDF") Color.parseColor("#EF4444") else ACCENT_SKY))
                    })
                    docCol.addView(TextView(activity).apply {
                        text = mm.mediaFileName.ifBlank { mm.mediaType }
                        setTextColor(colTextPrimary()); textSize = 9.4f; gravity = Gravity.CENTER
                        maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(4), 0, 0)
                    })
                    tile.addView(docCol)
                }
            }
            springTap(tile, 0.92f)
            uStrip.addView(tile)
        }
        unifiedCard.addView(HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false; addView(uStrip) })
    }
    pCol.addView(unifiedCard)

    // 5.5 OWNER-ONLY (OR GRANTED) SECRET PARTNER BIRTHDAY SURPRISE + LIVE CELEBRATE BANNER
    NovaBirthdaySurpriseEngine.syncFeatureAccessFromCloudAsync(activity)
    if (NovaBirthdaySurpriseEngine.canCurrentUserUseBirthdayFeature(activity)) {
        val bCfg = NovaBirthdaySurpriseEngine.getPartnerBirthdayConfig(activity, myUid, friend.uid)
        val isBdayToday = NovaBirthdaySurpriseEngine.isBirthdayToday(bCfg)
        val bothActiveNow = fresh.isRecentlyOnline()
        val goldAcc = Color.parseColor("#F5D67B")

        val bdayHeroCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                if (isLight) intArrayOf(Color.parseColor("#FFFDF6"), Color.parseColor("#FEF3C7"))
                else intArrayOf(Color.parseColor("#231C11"), Color.parseColor("#121520"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), if (isBdayToday) goldAcc else Color.parseColor("#66F5D67B"))
            }
            elevation = dp(if (isLight) 3 else 2).toFloat()
            setPadding(dp(14), dp(13), dp(14), dp(13))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
        }

        val bTop = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        bTop.addView(FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(11) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#2AF5D67B")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                setImageDrawable(FzGlyph("gift", if (isLight) Color.parseColor("#B45309") else goldAcc))
            })
        })
        val bTxtCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        bTxtCol.addView(TextView(activity).apply {
            text = if (isBdayToday) "Today is ${bCfg!!.partnerName}'s Birthday!" else "Partner Birthday Surprise"
            setTextColor(if (isLight) Color.parseColor("#1C1917") else Color.WHITE)
            textSize = 14.2f; setTypeface(null, Typeface.BOLD)
        })
        bTxtCol.addView(TextView(activity).apply {
            text = when {
                bCfg == null -> "Hidden from ${fresh.name} • Set date, gift card & beat-drop song"
                isBdayToday -> if (bothActiveNow) "Both active right now! Ready to launch Live Surprise" else "Waiting for ${fresh.name} to be active online"
                else -> "${NovaBirthdaySurpriseEngine.formatBirthdayDate(bCfg.day, bCfg.month)} • In ${NovaBirthdaySurpriseEngine.daysUntilBirthday(bCfg)} days (Repeats yearly)"
            }
            setTextColor(if (isLight) Color.parseColor("#78350F") else Color.parseColor("#CBD5E1"))
            textSize = 11.2f; setPadding(0, dp(2), 0, 0)
        })
        bTop.addView(bTxtCol)
        bdayHeroCard.addView(bTop)

        // Birthday-Day Live Celebrate CTA (Active ONLY when BOTH are online/active!)
        if (isBdayToday && bCfg != null) {
            val alreadyDoneYr = bCfg.lastCelebratedYear == NovaBirthdaySurpriseEngine.currentYear()
            val btnCelebrate = TextView(activity).apply {
                text = when {
                    !bothActiveNow -> "Celebrate (Wait for ${fresh.name} Online)"
                    alreadyDoneYr -> "Celebrate Again Live Together ✦"
                    else -> "Celebrate Live Together ✦"
                }
                gravity = Gravity.CENTER
                textSize = 13.4f; setTypeface(null, Typeface.BOLD)
                setTextColor(if (bothActiveNow) Color.parseColor("#0B0F1A") else colTextSub())
                background = if (bothActiveNow) {
                    GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"))
                    ).apply { cornerRadius = dp(14).toFloat() }
                } else {
                    GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(if (isLight) Color.parseColor("#E2E8F0") else Color.parseColor("#1E293B"))
                    }
                }
                setPadding(dp(14), dp(11), dp(14), dp(11))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(11) }
                setOnClickListener {
                    if (!bothActiveNow) {
                        Toast.makeText(activity, "${fresh.name} must be active online to launch Live Celebration together!", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    pDlg.dismiss()
                    NovaBirthdaySurpriseEngine.triggerLiveBirthdayCelebration(activity, fresh, bCfg, rootFrame, isPreview = false)
                }
            }
            springTap(btnCelebrate, 0.96f)
            bdayHeroCard.addView(btnCelebrate)
        }

        val bBtnRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(9) }
        }
        val btnSetupBday = TextView(activity).apply {
            text = if (bCfg == null) "Set Partner Birthday" else "Edit Surprise"
            gravity = Gravity.CENTER; textSize = 12f; setTypeface(null, Typeface.BOLD)
            setTextColor(if (isLight) Color.parseColor("#92400E") else goldAcc)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#22F5D67B"))
                setStroke(dp(1), Color.parseColor("#66F5D67B"))
            }
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (bCfg != null || NovaBirthdaySurpriseEngine.isOwnerAccount()) marginEnd = dp(7)
            }
            setOnClickListener {
                NovaBirthdaySurpriseEngine.openBirthdaySetupSheet(activity, fresh, isLight, rootFrame) {
                    pDlg.dismiss()
                    openInChatFriendProfileInfo()
                }
            }
        }
        bBtnRow.addView(btnSetupBday)

        if (bCfg != null) {
            val btnPrevBday = TextView(activity).apply {
                text = "Preview"
                gravity = Gravity.CENTER; textSize = 12f; setTypeface(null, Typeface.BOLD)
                setTextColor(ACCENT_SKY)
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.argb(26, 59, 130, 246))
                    setStroke(dp(1), Color.argb(85, 59, 130, 246))
                }
                setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    if (NovaBirthdaySurpriseEngine.isOwnerAccount()) marginEnd = dp(7)
                }
                setOnClickListener {
                    pDlg.dismiss()
                    NovaBirthdaySurpriseEngine.triggerLiveBirthdayCelebration(activity, fresh, bCfg, rootFrame, isPreview = true)
                }
            }
            bBtnRow.addView(btnPrevBday)
        }

        if (NovaBirthdaySurpriseEngine.isOwnerAccount()) {
            val btnOwnerAccess = TextView(activity).apply {
                text = "Access"
                gravity = Gravity.CENTER; textSize = 12f; setTypeface(null, Typeface.BOLD)
                setTextColor(if (isLight) Color.parseColor("#1E293B") else Color.WHITE)
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(colIconPillBg())
                    setStroke(dp(1), cardStroke)
                }
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setOnClickListener {
                    NovaBirthdaySurpriseEngine.openOwnerAccessManagerSheet(activity, isLight)
                }
            }
            bBtnRow.addView(btnOwnerAccess)
        }
        bdayHeroCard.addView(bBtnRow)
        pCol.addView(bdayHeroCard)
    }

    // 6. CLEAN GROUPED iOS/TELEGRAM-STYLE SETTINGS SECTIONS (Zero messy mega-card!)
    fun createGroupedSectionCard(sectionTitle: String): LinearLayout {
        pCol.addView(TextView(activity).apply {
            text = sectionTitle.uppercase(Locale.ENGLISH)
            setTextColor(colTextSub()); textSize = 10.6f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.09f
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(4); bottomMargin = dp(7); marginStart = dp(6)
            }
        })
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(cardSurface); setStroke(dp(1), cardStroke) }
            elevation = dp(if (isLight) 2 else 1).toFloat()
            setPadding(dp(14), dp(4), dp(14), dp(4))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
        }
        pCol.addView(card)
        return card
    }

    var activeSettingsHost: LinearLayout = createGroupedSectionCard("Chat & Appearance")

    var soundsOnNow = isChatSoundEnabled(activity)
    val (muteSw, setMuteSw) = buildProSwitchView(mutedNow)
    val (soundSw, setSoundSw) = buildProSwitchView(soundsOnNow)
    val (lockSw, setLockSw) = buildProSwitchView(lockedNow)

    fun addSettingsRow(
        iconKind: String,
        iconTint: Int,
        title: String,
        subtitle: String,
        trailingView: View? = null,
        showDividerTop: Boolean = true,
        onTap: () -> Unit
    ): Pair<ImageView, TextView> {
        if (showDividerTop && activeSettingsHost.childCount > 0) {
            activeSettingsHost.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                setBackgroundColor(divCol)
            })
        }
        val iv = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
            setImageDrawable(FzGlyph(iconKind, iconTint))
        }
        val tvSub = TextView(activity).apply {
            text = subtitle; setTextColor(colTextSub()); textSize = 11f
        }
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(11), 0, dp(11))
            setOnClickListener { onTap() }
        }
        row.addView(FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(12) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(26, Color.red(iconTint), Color.green(iconTint), Color.blue(iconTint)))
            }
            addView(iv)
        })
        row.addView(LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            addView(TextView(activity).apply { text = title; setTextColor(colTextPrimary()); textSize = 13.8f; setTypeface(null, Typeface.BOLD) })
            addView(tvSub)
        })
        trailingView?.let { row.addView(it) }
        activeSettingsHost.addView(row)
        return iv to tvSub
    }

    val (muteRowIv, muteRowSub) = addSettingsRow(
        iconKind = if (mutedNow) "bell_off" else "bell",
        iconTint = if (mutedNow) Color.parseColor("#F59E0B") else ACCENT_BLUE,
        title = "Mute Notifications",
        subtitle = if (mutedNow) "Muted — silent message delivery" else "Alerts enabled for ${fresh.name}",
        trailingView = muteSw,
        showDividerTop = false
    ) {
        mutedNow = !mutedNow
        setFriendChatMuted(activity, friend.uid, mutedNow)
        syncMuteUi()
    }

    lateinit var syncSoundUi: () -> Unit
    val (soundRowIv, soundRowSub) = addSettingsRow(
        iconKind = if (soundsOnNow) "volume" else "volume_off",
        iconTint = if (soundsOnNow) GREEN else colTextSub(),
        title = "Chat Sounds",
        subtitle = if (soundsOnNow) "Play send & receive tones inside chat" else "In-chat tones muted",
        trailingView = soundSw,
        showDividerTop = true
    ) {
        soundsOnNow = !soundsOnNow
        setChatSoundEnabled(activity, soundsOnNow)
        syncSoundUi()
        rebuildOverflowMenu()
    }
    syncSoundUi = {
        setSoundSw(soundsOnNow)
        soundRowIv.setImageDrawable(FzGlyph(if (soundsOnNow) "volume" else "volume_off", if (soundsOnNow) GREEN else colTextSub()))
        soundRowSub.text = if (soundsOnNow) "Play send & receive tones inside chat" else "In-chat tones muted"
    }

    val curFontNice = formatChatFontDisplayLabel(activity, activeChatFontKey)
    val curSizeLbl = if (activeChatFontSizeSp % 1f == 0f) "${activeChatFontSizeSp.toInt()}sp" else String.format(Locale.ENGLISH, "%.1fsp", activeChatFontSizeSp)
    addSettingsRow(
        iconKind = "font",
        iconTint = Color.parseColor("#8B5CF6"),
        title = "Chat Font & My Size",
        subtitle = "$curFontNice (synced) • My size: $curSizeLbl",
        showDividerTop = true
    ) {
        openChatFontPickerSheet()
    }

    val curWpNice = formatChatWallpaperLabel(getChatWallpaperConfig(activity, myUid, friend.uid))
    addSettingsRow(
        iconKind = "wallpaper",
        iconTint = Color.parseColor("#EC4899"),
        title = "Chat Wallpaper",
        subtitle = "$curWpNice — single or both sides",
        showDividerTop = true
    ) {
        pDlg.dismiss()
        openChatWallpaperPickerSheet()
    }

    val curBubNice = formatChatBubbleStyleLabel(activeChatBubbleCfg)
    addSettingsRow(
        iconKind = "chat",
        iconTint = Color.parseColor("#F472B6"),
        title = "Chat Bubble Style",
        subtitle = "$curBubNice — live preview • single or both sides",
        showDividerTop = true
    ) {
        pDlg.dismiss()
        openBubbleStudioInitialTab = 0
        openChatBubbleStylePickerSheet()
    }

    val curQuoteIconLbl = TG_QUOTE_ICONS.firstOrNull { it.id == activeChatBubbleCfg.quoteIconId }?.label ?: "No Icon"
    val curQuoteThemeLbl = TG_QUOTE_THEMES.firstOrNull { it.id == activeChatBubbleCfg.quoteThemeId }?.label ?: "Auto Color"
    addSettingsRow(
        iconKind = "quote_text",
        iconTint = Color.parseColor("#38BDF8"),
        title = "Quote & Reply Style",
        subtitle = "$curQuoteThemeLbl • $curQuoteIconLbl — 21 colors & 25 icons",
        showDividerTop = true
    ) {
        pDlg.dismiss()
        openBubbleStudioInitialTab = 2
        openChatBubbleStylePickerSheet()
    }

    addSettingsRow(
        iconKind = "shortcut_home",
        iconTint = ACCENT_SKY,
        title = "Add Chat Shortcut",
        subtitle = "Pin ${fresh.name} on your phone's Home Screen (Lock supported)",
        showDividerTop = true
    ) {
        pinChatShortcutToHomeScreen(activity, fresh)
    }

    val profAgrCount = getAgreementsWith(activity, friend.uid).count { it.status == "ACTIVE" || it.status == "PENDING" }
    addSettingsRow(
        iconKind = "contract",
        iconTint = Color.parseColor("#D4AF37"),
        title = "Agreements & Promises",
        subtitle = if (profAgrCount > 0) "$profAgrCount active — view contracts, streaks & schedules" else "Create daily, weekly, one-time or mutual agreements",
        showDividerTop = true
    ) {
        pDlg.dismiss()
        openUnifiedMediaHubDialog("AGREEMENT")
    }

    addSettingsRow(
        iconKind = "sparkle",
        iconTint = Color.parseColor("#F5D67B"),
        title = "Header & Footer Style",
        subtitle = "${formatChatChromeLabel(activeChatBubbleCfg)} — Off, Auto-Match or Custom",
        showDividerTop = true
    ) {
        pDlg.dismiss()
        openBubbleStudioInitialTab = 3
        openChatBubbleStylePickerSheet()
    }

    addSettingsRow(
        iconKind = if (isLight) "moon" else "sun",
        iconTint = ACCENT_SKY,
        title = "Chat Theme",
        subtitle = if (isLight) "Aero Frost Light — tap for Obsidian Dark" else "Obsidian Dark — tap for Aero Frost Light",
        showDividerTop = true
    ) {
        isLight = !isLight
        setChatLightTheme(activity, isLight)
        applyThemeChrome()
        if (emojiTrayOpen) populateEmojiTray()
        renderChatMessages(false)
        pDlg.dismiss()
        openInChatFriendProfileInfo()
    }

    activeSettingsHost = createGroupedSectionCard("Privacy & Chat Lock")
    var hiddenNow = isFriendChatHidden(activity, friend.uid)
    val (hideSw, setHideSw) = buildProSwitchView(hiddenNow)

    var ssBlockedNow = isChatScreenshotBlocked(activity, myUid, friend.uid)
    val (ssSw, setSsSw) = buildProSwitchView(ssBlockedNow)
    var ssRowSub: TextView? = null
    ssRowSub = addSettingsRow(
        iconKind = "lock",
        iconTint = Color.parseColor("#EF4444"),
        title = "Block Screenshots (Both Sides)",
        subtitle = if (ssBlockedNow) "ON • Screenshots blocked on both phones (Gallery Save still works)" else "OFF • Allow screenshots in this chat",
        trailingView = ssSw,
        showDividerTop = true
    ) {
        ssBlockedNow = !ssBlockedNow
        setSsSw(ssBlockedNow)
        ssRowSub?.text = if (ssBlockedNow) "ON • Screenshots blocked on both phones (Gallery Save still works)" else "OFF • Allow screenshots in this chat"
        toggleAndSyncChatScreenshotBlock(activity, friend.uid, ssBlockedNow)
        Toast.makeText(
            activity,
            if (ssBlockedNow) "Screenshot block ON for both sides!" else "Screenshot block turned OFF",
            Toast.LENGTH_SHORT
        ).show()
    }.second

    val (lockRowIv, lockRowSub) = addSettingsRow(
        iconKind = if (lockedNow) "lock" else "unlock",
        iconTint = if (lockedNow) Color.parseColor("#8B5CF6") else GREEN,
        title = "Chat Lock",
        subtitle = if (lockedNow) "Protected with 4-digit PIN • Private alerts" else "Lock this chat with a 4-digit PIN",
        trailingView = lockSw,
        showDividerTop = true
    ) {
        qLockTile.performClick()
    }

    var lockModeSub: TextView? = null
    lockModeSub = addSettingsRow(
        iconKind = "fingerprint",
        iconTint = Color.parseColor("#06B6D4"),
        title = "Lock Method (Fingerprint / PIN)",
        subtitle = formatChatLockModeLabel(getChatLockMode(activity)),
        showDividerTop = true
    ) {
        val modes = listOf(
            LOCK_MODE_PIN_ONLY to "Only 4-Digit PIN (Blocks all phone fingerprints)",
            LOCK_MODE_BIO_OR_PIN to "Fingerprint or PIN (Fast unlock + PIN fallback)",
            LOCK_MODE_BIO_AND_PIN to "Fingerprint + PIN Both (Maximum double security)"
        )
        val mDlg = Dialog(activity)
        mDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(cardSurface); setStroke(dp(1), cardStroke) }
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        box.addView(TextView(activity).apply { text = "Choose Lock Method"; setTextColor(colTextPrimary()); textSize = 16f; setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, dp(10)) })
        val curMode = getChatLockMode(activity)
        for ((mk, desc) in modes) {
            val isM = mk == curMode
            val item = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (isM) Color.argb(28, 37, 99, 235) else colIconPillBg())
                    setStroke(dp(1), if (isM) ACCENT_SKY else cardStroke)
                }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                addView(TextView(activity).apply { text = formatChatLockModeLabel(mk); setTextColor(if (isM) ACCENT_SKY else colTextPrimary()); textSize = 13.6f; setTypeface(null, Typeface.BOLD) })
                addView(TextView(activity).apply { text = desc; setTextColor(colTextSub()); textSize = 11f; setPadding(0, dp(2), 0, 0) })
                setOnClickListener {
                    setChatLockMode(activity, mk)
                    lockModeSub?.text = formatChatLockModeLabel(mk)
                    mDlg.dismiss()
                    Toast.makeText(activity, "Lock method: ${formatChatLockModeLabel(mk)}", Toast.LENGTH_SHORT).show()
                }
            }
            box.addView(item)
        }
        mDlg.setContentView(box)
        mDlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.CENTER)
            setLayout((activity.resources.displayMetrics.widthPixels * 0.86f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.55f)
        }
        mDlg.show()
    }.second

    addSettingsRow(
        iconKind = "key_pin",
        iconTint = Color.parseColor("#F59E0B"),
        title = if (getChatLockPin(activity).length == 4) "Change Chat Lock PIN" else "Set Chat Lock PIN",
        subtitle = "Update your 4-digit PIN for Locked & Hidden chats",
        showDividerTop = true
    ) {
        showChangeChatLockPinFlow(activity, isLight)
    }

    activeSettingsHost = createGroupedSectionCard("Hidden Chats")
    var hiddenAccessSub: TextView? = null
    hiddenAccessSub = addSettingsRow(
        iconKind = "unlock",
        iconTint = Color.parseColor("#A855F7"),
        title = "Hidden Chat Unlock Style",
        subtitle = formatHiddenAccessModeLabel(getHiddenAccessMode(activity)),
        showDividerTop = true
    ) {
        val hModes = listOf(
            HIDDEN_ACCESS_CODE_ONLY to "Type secret code in Search -> unlocks directly (No extra PIN!)",
            HIDDEN_ACCESS_PULL_ONLY to "Pull down Friend Zone chat list -> unlock with Fingerprint/PIN",
            HIDDEN_ACCESS_BOTH to "Use either Search Secret Code (no PIN) OR Pull-Down Slide"
        )
        val hDlg = Dialog(activity)
        hDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(cardSurface); setStroke(dp(1), cardStroke) }
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        box.addView(TextView(activity).apply { text = "Hidden Chat Access Style"; setTextColor(colTextPrimary()); textSize = 16f; setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, dp(10)) })
        val curH = getHiddenAccessMode(activity)
        for ((hk, hDesc) in hModes) {
            val isSelH = hk == curH
            val item = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (isSelH) Color.argb(28, 168, 85, 247) else colIconPillBg())
                    setStroke(dp(1), if (isSelH) Color.parseColor("#A855F7") else cardStroke)
                }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                addView(TextView(activity).apply { text = formatHiddenAccessModeLabel(hk); setTextColor(if (isSelH) Color.parseColor("#A855F7") else colTextPrimary()); textSize = 13.6f; setTypeface(null, Typeface.BOLD) })
                addView(TextView(activity).apply { text = hDesc; setTextColor(colTextSub()); textSize = 11f; setPadding(0, dp(2), 0, 0) })
                setOnClickListener {
                    setHiddenAccessMode(activity, hk)
                    hiddenAccessSub?.text = formatHiddenAccessModeLabel(hk)
                    hDlg.dismiss()
                    Toast.makeText(activity, "Hidden access: ${formatHiddenAccessModeLabel(hk)}", Toast.LENGTH_SHORT).show()
                }
            }
            box.addView(item)
        }
        hDlg.setContentView(box)
        hDlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.CENTER)
            setLayout((activity.resources.displayMetrics.widthPixels * 0.86f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.55f)
        }
        hDlg.show()
    }.second

    var secretWordSub: TextView? = null
    secretWordSub = addSettingsRow(
        iconKind = "search",
        iconTint = Color.parseColor("#EC4899"),
        title = "Hidden Chat Secret Code",
        subtitle = "Type \"${getHiddenChatSecretCode(activity).ifBlank { "not set" }}\" in Friend Zone Search (direct unlock, no PIN)",
        showDividerTop = true
    ) {
        showSetSecretCodeDialog(activity, isLight) { w ->
            secretWordSub?.text = "Type \"$w\" in Friend Zone Search (direct unlock, no PIN)"
            Toast.makeText(activity, "Secret code saved!", Toast.LENGTH_SHORT).show()
        }
    }.second

    lateinit var syncHideUi: () -> Unit
    val (hideRowIv, hideRowSub) = addSettingsRow(
        iconKind = "eye_off",
        iconTint = Color.parseColor("#EC4899"),
        title = "Hide Chat",
        subtitle = if (hiddenNow) "Hidden • ${formatHiddenAccessModeLabel(getHiddenAccessMode(activity))}" else "Hide from Friend Zone • Alerts stay active",
        trailingView = hideSw,
        showDividerTop = true
    ) {
        val hMode = getHiddenAccessMode(activity)
        val hasSecret = getHiddenChatSecretCode(activity).length >= 2
        val hasPin = getChatLockPin(activity).length == 4
        if (!hiddenNow) {
            if (hMode == HIDDEN_ACCESS_CODE_ONLY && !hasSecret) {
                showSetSecretCodeDialog(activity, isLight) { w ->
                    secretWordSub?.text = "Type \"$w\" in Friend Zone Search (direct unlock, no PIN)"
                    hiddenNow = true; setFriendChatHidden(activity, friend.uid, true); syncHideUi()
                    Toast.makeText(activity, "Chat hidden! Type \"$w\" in Search to unlock.", Toast.LENGTH_LONG).show()
                }
            } else if (hMode != HIDDEN_ACCESS_CODE_ONLY && !hasPin) {
                showChatLockPinGate(activity, "Create Secret PIN", "Set a 4-digit PIN for Hidden Chats", isSetupMode = true, lightMode = isLight) {
                    hiddenNow = true; setFriendChatHidden(activity, friend.uid, true); syncHideUi()
                    Toast.makeText(activity, "Chat hidden!", Toast.LENGTH_SHORT).show()
                }
            } else {
                hiddenNow = true; setFriendChatHidden(activity, friend.uid, true); syncHideUi()
                Toast.makeText(activity, "Chat hidden!", Toast.LENGTH_SHORT).show()
            }
        } else {
            hiddenNow = false; setFriendChatHidden(activity, friend.uid, false); syncHideUi()
            Toast.makeText(activity, "${fresh.name} is visible again", Toast.LENGTH_SHORT).show()
        }
    }
    syncHideUi = {
        setHideSw(hiddenNow)
        hideRowIv.setImageDrawable(FzGlyph("eye_off", if (hiddenNow) Color.parseColor("#EC4899") else colTextSub()))
        hideRowSub.text = if (hiddenNow) "Hidden • ${formatHiddenAccessModeLabel(getHiddenAccessMode(activity))}" else "Hide from Friend Zone • Alerts stay active"
    }

    syncMuteUi = {
        setMuteSw(mutedNow)
        val mc = if (mutedNow) Color.parseColor("#F59E0B") else ACCENT_BLUE
        qMuteIv.setImageDrawable(FzGlyph(if (mutedNow) "bell_off" else "bell", mc))
        qMuteTv.text = if (mutedNow) "Unmute" else "Mute"
        muteRowIv.setImageDrawable(FzGlyph(if (mutedNow) "bell_off" else "bell", mc))
        muteRowSub.text = if (mutedNow) "Muted — silent message delivery" else "Alerts enabled for ${fresh.name}"
    }
    syncLockUi = {
        setLockSw(lockedNow)
        val lc = if (lockedNow) Color.parseColor("#8B5CF6") else ACCENT_BLUE
        qLockIv.setImageDrawable(FzGlyph(if (lockedNow) "lock" else "unlock", lc))
        qLockTv.text = if (lockedNow) "Locked" else "Lock"
        lockRowIv.setImageDrawable(FzGlyph(if (lockedNow) "lock" else "unlock", if (lockedNow) Color.parseColor("#8B5CF6") else GREEN))
        lockRowSub.text = if (lockedNow) "Protected with 4-digit PIN" else "Lock and hide this chat with a PIN"
    }

    // 7. DANGER ZONE CARD (Clear Chat / Block / Unfriend)
    pCol.addView(TextView(activity).apply {
        text = "DANGER ZONE"
        setTextColor(Color.parseColor("#EF4444")); textSize = 10.6f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.09f
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(4); bottomMargin = dp(7); marginStart = dp(6)
        }
    })
    val dangerCard = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(cardSurface); setStroke(dp(1), Color.parseColor("#33EF4444")) }
        elevation = dp(if (isLight) 2 else 1).toFloat()
        setPadding(dp(14), dp(6), dp(14), dp(6))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
    fun addDangerRow(iconKind: String, title: String, showDiv: Boolean, onTap: () -> Unit) {
        if (showDiv) {
            dangerCard.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                setBackgroundColor(divCol)
            })
        }
        val redCol = Color.parseColor("#EF4444")
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(12))
            setOnClickListener { onTap() }
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(13) }
                setImageDrawable(FzGlyph(iconKind, redCol))
            })
            addView(TextView(activity).apply {
                text = title; setTextColor(redCol); textSize = 14f; setTypeface(null, Typeface.BOLD)
            })
        }
        springTap(row, 0.96f)
        dangerCard.addView(row)
    }
    addDangerRow("trash", "Clear Chat", false) {
        showGlassConfirmSheet("Clear All Chat?", "Remove all local chat messages with ${fresh.name}?", "Clear", Color.parseColor("#EF4444"), Color.WHITE) {
            clearLocalChatWith(activity, friend.uid)
            Toast.makeText(activity, "Chat cleared", Toast.LENGTH_SHORT).show()
        }
    }
    addDangerRow("block", "Block ${fresh.name}", true) {
        showGlassConfirmSheet("Block ${fresh.name}?", "Block ${fresh.name} and stop receiving messages?", "Block", Color.parseColor("#EF4444"), Color.WHITE) {
            blockUser(activity, fresh) {
                Toast.makeText(activity, "Blocked ${fresh.name}", Toast.LENGTH_SHORT).show()
                pDlg.dismiss()
                dlg.dismiss()
            }
        }
    }
    addDangerRow("user_minus", "Unfriend ${fresh.name}", true) {
        showGlassConfirmSheet("Unfriend ${fresh.name}?", "Remove ${fresh.name} from your Friend Zone?", "Unfriend", Color.parseColor("#EF4444"), Color.WHITE) {
            removeFriend(activity, fresh.uid) {
                Toast.makeText(activity, "Removed ${fresh.name}", Toast.LENGTH_SHORT).show()
                pDlg.dismiss()
                dlg.dismiss()
            }
        }
    }
    pCol.addView(dangerCard)

    pDlg.setContentView(pHost)
    pDlg.window?.apply {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        setWindowAnimations(0)
        setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        try {
            val pBackCb = android.window.OnBackInvokedCallback { dismissSlideOut() }
            pDlg.onBackInvokedDispatcher.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, pBackCb
            )
            pRoot.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {}
                override fun onViewDetachedFromWindow(v: View) {
                    try { pDlg.onBackInvokedDispatcher.unregisterOnBackInvokedCallback(pBackCb) } catch (_: Throwable) {}
                }
            })
        } catch (_: Throwable) {}
    }
    pRoot.translationX = screenW
    pScrim.alpha = 0f
    pDlg.show()
    pRoot.post {
        if (!pClosing && pDlg.isShowing) {
            pScrim.animate().alpha(0.32f).setDuration(200L).start()
            pRoot.animate()
                .translationX(0f)
                .setDuration(210L)
                .setInterpolator(PathInterpolator(0.20f, 0.90f, 0.20f, 1.0f))
                .start()
        }
    }
}
