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
import com.darkeio.studypulse.NovaChatEngine.activeOpenChatDialogRef
import com.darkeio.studypulse.NovaChatEngine.activeOpenChatActivityRef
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
import com.darkeio.studypulse.NovaChatEngine.getChatFontSizeSpLocal
import com.darkeio.studypulse.NovaChatEngine.setChatFontSizeSpLocal
import com.darkeio.studypulse.NovaChatEngine.chatFontSizeChangeListeners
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
internal object NovaChatUi {

    // Strictly local (one-sided) set of dismissed live-room lyrics bars for this session
    private val locallyDismissedRoomLyricsKeys = HashSet<String>()

    /**
     * 144Hz Universal Multilingual Word-by-Word Kinetic Lyrics View:
     * - Outgoing line rises smoothly upward & fades out
     * - Incoming line rises smoothly from below in a word-by-word wave across ALL scripts
     *   (Hindi Devanagari, Punjabi Gurmukhi, English, Hinglish, Bengali, Tamil, Telugu, Korean, etc.)
     *   preserving 100% native matra/conjunct shaping; RTL (Urdu/Arabic) animates as a single natively-shaped line!
     * - Zero idle CPU: stops animation frames the moment the incoming wave settles.
     */

    private sealed class ChatListRow {
        data class DayRow(val dayBucket: Int, val label: String) : ChatListRow()
        data class MsgRow(val msg: DirectChatMessage, val sameSenderAsPrev: Boolean, val sameSenderAsNext: Boolean) : ChatListRow()
    }

    private sealed class EmojiListItem {
        data class Header(val catId: String, val title: String) : EmojiListItem()
        data class Row(val catId: String, val emojis: List<String>) : EmojiListItem()
    }


    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    fun openFriendChatDialog(
        activity: Activity,
        friend: FriendProfile,
        onPlaySong: (NovaTrack) -> Unit,
        onViewProfile: (() -> Unit)? = null,
        onJoinRoomCode: ((String) -> Unit)? = null,
        instantOpen: Boolean = false
    ) {
        if (isFriendChatLocked(activity, friend.uid)) {
            showChatSecurityGate(
                activity = activity,
                title = "Chat Locked",
                subtitle = "Verify to open chat with ${friend.name}",
                lightMode = isChatLightTheme(activity)
            ) {
                openFriendChatDialogUnlocked(activity, friend, onPlaySong, onViewProfile, onJoinRoomCode, instantOpen)
            }
            return
        }
        openFriendChatDialogUnlocked(activity, friend, onPlaySong, onViewProfile, onJoinRoomCode, instantOpen)
    }

    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    private fun openFriendChatDialogUnlocked(
        activity: Activity,
        friend: FriendProfile,
        onPlaySong: (NovaTrack) -> Unit,
        onViewProfile: (() -> Unit)? = null,
        onJoinRoomCode: ((String) -> Unit)? = null,
        instantOpen: Boolean = false
    ) {
        ensureIosEmojiFontReadyAsync(activity)
        ensureTgsPackExtractedAsync(activity)
        attachGifApiConfigSync(activity)
        syncStickerPacksFromCloudAsync(activity)
        prewarmAllChatWallpapersAsync(activity)
        prewarmStickerThumbsAsync(activity, 220)
        prewarmCloudinaryUploadConnectionAsync()
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        fun springTap(v: View, down: Float = 0.92f) {
            v.setOnTouchListener { t, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        t.animate().cancel()
                        t.animate().scaleX(down).scaleY(down).setDuration(64L).setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        t.animate().cancel()
                        t.animate().scaleX(1f).scaleY(1f).setDuration(165L).setInterpolator(OvershootInterpolator(1.65f)).start()
                    }
                }
                false
            }
        }

        var isLight = isChatLightTheme(activity)
        val ACCENT_BLUE = Color.parseColor("#2563EB")
        val ACCENT_SKY = Color.parseColor("#3B82F6")
        val GREEN = Color.parseColor("#10B981")
        val GOLD_BRIGHT = Color.parseColor("#F5D67B")

        fun colTextPrimary() = if (isLight) Color.parseColor("#0F172A") else Color.parseColor("#F1F5F9")
        fun colTextSub() = if (isLight) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        fun colMetaMine() = Color.parseColor("#DBEAFE")
        fun colMetaPeer() = if (isLight) Color.parseColor("#94A3B8") else Color.parseColor("#7C8DA6")
        fun colHeaderBg() = if (isLight) intArrayOf(Color.parseColor("#FAFFFFFF"), Color.parseColor("#F4F8FAFF")) else intArrayOf(Color.parseColor("#F2121826"), Color.parseColor("#F70D121E"))
        fun colHeaderStroke() = if (isLight) Color.parseColor("#180F172A") else Color.parseColor("#24FFFFFF")
        fun colIconPillBg() = if (isLight) Color.parseColor("#F1F5F9") else Color.parseColor("#1C2436")
        fun colIconTint() = if (isLight) Color.parseColor("#1E293B") else Color.parseColor("#F1F5F9")
        fun colComposerBg() = if (isLight) intArrayOf(Color.parseColor("#FCFFFFFF"), Color.parseColor("#FAFFFFFF")) else intArrayOf(Color.parseColor("#F2131928"), Color.parseColor("#F60E1421"))
        fun colMenuBg() = if (isLight) Color.parseColor("#FCFFFFFF") else Color.parseColor("#F8141B2B")
        fun colDatePillBg() = if (isLight) Color.parseColor("#DCE6F4") else Color.parseColor("#C2162033")
        fun colDatePillFg() = if (isLight) Color.parseColor("#475569") else Color.parseColor("#CBD5E1")

        val myUid = resolveMyUid(activity)
        val fKey = safeKey(friend.uid)
        val chatKey = canonicalChatKey(myUid, friend.uid)
        activeOpenChatFriendUid = fKey
        clearChatNotificationForFriend(activity, friend.uid)
        unreadChatCounts.remove(fKey)

        var isClosingChat = false
        var closeChatAction: (() -> Unit)? = null
        lateinit var uiCtx: NovaChatUiContext
        val dlg = object : Dialog(activity) {
            @Suppress("DEPRECATION")
            override fun onBackPressed() {
                closeChatAction?.invoke() ?: super.onBackPressed()
            }
        }
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        activeOpenChatDialogRef = java.lang.ref.WeakReference(dlg)
        activeOpenChatActivityRef = java.lang.ref.WeakReference(activity)

        val dialogHost = FrameLayout(activity).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.TRANSPARENT)
        }
        val scrimView = View(activity).apply {
            setBackgroundColor(Color.BLACK)
            alpha = 0f
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        var canChatSwipeBackCb: (() -> Boolean)? = null
        var onChatSwipeBackCommitCb: (() -> Unit)? = null
        val chatSwipeSlop = android.view.ViewConfiguration.get(activity).scaledTouchSlop
        val rootFrame = object : FrameLayout(activity) {
            private var swDownX = 0f
            private var swDownY = 0f
            private var swDownMs = 0L
            private var swDragging = false

            private fun hitsHorizScroll(parent: ViewGroup, rawX: Float, rawY: Float): Boolean {
                val loc = IntArray(2)
                for (i in 0 until parent.childCount) {
                    val ch = parent.getChildAt(i)
                    if (ch.visibility != View.VISIBLE) continue
                    ch.getLocationOnScreen(loc)
                    if (rawX < loc[0] || rawX > loc[0] + ch.width || rawY < loc[1] || rawY > loc[1] + ch.height) continue
                    if (ch is HorizontalScrollView && ch.canScrollHorizontally(-1)) return true
                    if (ch is ViewGroup && hitsHorizScroll(ch, rawX, rawY)) return true
                }
                return false
            }

            override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
                if (canChatSwipeBackCb?.invoke() != true) {
                    swDragging = false
                    return super.onInterceptTouchEvent(ev)
                }
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        swDownX = ev.rawX
                        swDownY = ev.rawY
                        swDownMs = System.currentTimeMillis()
                        swDragging = false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = ev.rawX - swDownX
                        val dy = ev.rawY - swDownY
                        val isEdgeStart = swDownX <= dp(46).toFloat()
                        val minDx = if (isEdgeStart) chatSwipeSlop.toFloat() else (chatSwipeSlop * 1.65f)
                        if (!swDragging && dx > minDx && dx > kotlin.math.abs(dy) * 1.55f) {
                            if (isEdgeStart || !hitsHorizScroll(this, swDownX, swDownY)) {
                                swDragging = true
                                animate().cancel()
                                return true
                            }
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> swDragging = false
                }
                return super.onInterceptTouchEvent(ev)
            }

            @SuppressLint("ClickableViewAccessibility")
            override fun onTouchEvent(ev: MotionEvent): Boolean {
                if (!swDragging) return super.onTouchEvent(ev)
                val wPx = width.toFloat().coerceAtLeast(resources.displayMetrics.widthPixels.toFloat()).coerceAtLeast(1f)
                when (ev.actionMasked) {
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (ev.rawX - swDownX).coerceAtLeast(0f)
                        translationX = dx
                        scrimView.alpha = (0.32f * (1f - (dx / wPx))).coerceIn(0f, 0.32f)
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        val dx = ev.rawX - swDownX
                        val dt = (System.currentTimeMillis() - swDownMs).coerceAtLeast(1L)
                        swDragging = false
                        val fastSwipe = dx > dp(48) && dt < 260L
                        if (ev.actionMasked == MotionEvent.ACTION_UP && (dx > wPx * 0.22f || fastSwipe)) {
                            onChatSwipeBackCommitCb?.invoke()
                        } else {
                            animate().translationX(0f).setDuration(175L).setInterpolator(DecelerateInterpolator()).start()
                            scrimView.animate().alpha(0.32f).setDuration(175L).start()
                        }
                        return true
                    }
                }
                return super.onTouchEvent(ev)
            }
        }.apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        dialogHost.addView(scrimView)
        dialogHost.addView(rootFrame)

        // LOCKED CHAT AUTO-BLUR & AUTO-LOCK PRIVACY CURTAIN (INSTANT BLUR ON MINIMIZE!)
        var lockedChatNeedsReauth = false
        var isLockReauthGateShowing = false
        val lockedPrivacyCurtain = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            isClickable = true
            isFocusable = true
            setBackgroundColor(Color.parseColor("#CC070B14"))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val lockedCurtainIconWrap = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64)).apply { bottomMargin = dp(14) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2A3B82F6"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER)
                setImageDrawable(FzGlyph("lock", Color.parseColor("#93C5FD")))
            })
        }
        lockedPrivacyCurtain.addView(lockedCurtainIconWrap)
        lockedPrivacyCurtain.addView(TextView(activity).apply {
            text = "Chat Locked"
            setTextColor(Color.WHITE); textSize = 18.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
        })
        lockedPrivacyCurtain.addView(TextView(activity).apply {
            text = "Auto-locked for your privacy"
            setTextColor(Color.parseColor("#94A3B8")); textSize = 12.2f; gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(18))
        })
        val btnUnlockCurtain = TextView(activity).apply {
            text = "Unlock Chat"
            setTextColor(Color.WHITE); textSize = 13.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(ACCENT_SKY, ACCENT_BLUE)).apply {
                cornerRadius = dp(16).toFloat()
            }
            setPadding(dp(26), dp(11), dp(26), dp(11))
        }
        springTap(btnUnlockCurtain, 0.94f)
        lockedPrivacyCurtain.addView(btnUnlockCurtain)
        dialogHost.addView(lockedPrivacyCurtain)
        val wallpaperView = ChatWallpaperView(activity, isLight).apply {
            wallpaperConfig = getChatWallpaperConfig(activity, myUid, friend.uid)
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        rootFrame.addView(wallpaperView)

        // 1. 144Hz NATIVE VIRTUALIZED LISTVIEW (stackFromBottom = true -> ONLY ~10 visible rows ever measured, ZERO lag on 50,000+ messages!)
        val chatList = android.widget.ListView(activity).apply {
            divider = null
            dividerHeight = 0
            selector = ColorDrawable(Color.TRANSPARENT)
            cacheColorHint = Color.TRANSPARENT
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            isStackFromBottom = true
            transcriptMode = android.widget.AbsListView.TRANSCRIPT_MODE_NORMAL
            itemsCanFocus = true
            descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
            setPadding(dp(12), dp(80), dp(12), dp(70))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        rootFrame.addView(chatList)

        val emptyStateOverlay = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(dp(20), dp(18), dp(20), dp(18))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        }
        val tvEmptyTitle = TextView(activity).apply {
            text = "Say hi to ${friend.name}"
            textSize = 14.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
        }
        val tvEmptySub = TextView(activity).apply {
            text = "Private instant chat • Share songs or tag @NovaAI"
            textSize = 11.6f; gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0)
        }
        emptyStateOverlay.addView(tvEmptyTitle); emptyStateOverlay.addView(tvEmptySub)
        rootFrame.addView(emptyStateOverlay)

        val displayRows = ArrayList<ChatListRow>()
        val rowViewCache = LruCache<String, Pair<String, LinearLayout>>(96)
        val dayViewCache = LruCache<Int, Pair<Boolean, LinearLayout>>(16)
        var pendingGlideMsgId: String? = null

        fun scrollChatToBottom(smooth: Boolean = false) {
            if (!dlg.isShowing || activity.isFinishing || activity.isDestroyed) return
            if (displayRows.isEmpty()) return
            val lastPos = (chatList.count - 1).coerceAtLeast(displayRows.size - 1)
            chatList.setSelection(lastPos)
            if (!smooth) {
                chatList.post {
                    if (dlg.isShowing && displayRows.isNotEmpty()) {
                        val lp = (chatList.count - 1).coerceAtLeast(displayRows.size - 1)
                        chatList.setSelection(lp)
                    }
                }
            }
        }

        var chatSearchActiveRef = false
        chatList.addOnLayoutChangeListener { _, _, _, _, bottom, _, _, _, oldBottom ->
            if (oldBottom > 0 && bottom < oldBottom && !chatSearchActiveRef && displayRows.isNotEmpty()) {
                val lp = (chatList.count - 1).coerceAtLeast(displayRows.size - 1)
                chatList.setSelection(lp)
            }
        }

        // 2. PRO FULL-SCREEN WHATSAPP-STYLE FRIEND PROFILE PAGE (Wired below after theme/chat hooks)
        lateinit var openInChatFriendProfileInfo: () -> Unit
        var activeProfileDismissCb: (() -> Unit)? = null

        // 3. FLOATING UNIFIED HEADER + MERGED PIN CARD (TG STYLE — ZERO GAP!)
        val headerDock = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false; clipToPadding = false
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)
        }
        val headerMergedCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false; clipToPadding = false
            elevation = dp(8).toFloat()
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(9), dp(7), dp(9), dp(7))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58))
        }
        val ivBackGlyph = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
        }
        val btnBack = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(9) }
            addView(ivBackGlyph)
            setOnClickListener { dlg.dismiss() }
        }
        springTap(btnBack, 0.88f)

        val avBox = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
        }
        val ivPfp = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setOval(0, 0, v.width, v.height) }
            }
            clipToOutline = true
        }
        var loadedHeaderPfpUrl = ""
        fun bindChatHeaderPfp(rawUrl: String) {
            val clean = rawUrl.trim()
            if (clean == loadedHeaderPfpUrl && ivPfp.drawable != null) return
            loadedHeaderPfpUrl = clean
            val loadModel: Any? = when {
                clean.startsWith("http", ignoreCase = true) -> clean
                clean.startsWith("content://", ignoreCase = true) || clean.startsWith("file://", ignoreCase = true) -> Uri.parse(clean)
                clean.isNotBlank() && java.io.File(clean).exists() -> java.io.File(clean)
                else -> null
            }
            if (loadModel != null) {
                ivPfp.background = null
                try { Glide.with(activity).load(loadModel).override(112, 112).centerCrop().into(ivPfp) } catch (_: Throwable) {}
            } else {
                ivPfp.setBackgroundColor(ACCENT_BLUE)
                ivPfp.setImageDrawable(FzGlyph("user_avatar", Color.WHITE))
            }
        }
        val initialHeaderPfp = friendProfiles[friend.uid]?.photoUrl?.takeIf { it.isNotBlank() } ?: friend.photoUrl
        bindChatHeaderPfp(initialHeaderPfp)
        val onlineDot = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.BOTTOM or Gravity.END).apply {
                marginEnd = dp(1); bottomMargin = dp(1)
            }
        }
        avBox.addView(ivPfp); avBox.addView(onlineDot)

        val headTextCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        }
        val nameRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val tvFriendName = TextView(activity).apply {
            text = friend.name; textSize = 15.8f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        nameRow.addView(tvFriendName)
        NovaPremiumSystem.createVerifiedBadgeDrawable(friend.planTier, isOwner = false)?.let { vh ->
            nameRow.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginStart = dp(5) }
                setImageDrawable(vh)
            })
        }
        val tvFriendStatus = TextView(activity).apply {
            text = formatFriendLastSeen(friend)
            textSize = 11.2f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        headTextCol.addView(nameRow); headTextCol.addView(tvFriendStatus)

        val profileTapArea = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(avBox); addView(headTextCol)
            setOnClickListener { openInChatFriendProfileInfo() }
        }
        springTap(profileTapArea, 0.96f)

        val ivSearchGlyph = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
        }
        val btnSearchChat = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(6) }
            addView(ivSearchGlyph)
        }
        springTap(btnSearchChat, 0.88f)

        val ivMenuGlyph = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
        }
        val btnMenu = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            addView(ivMenuGlyph)
        }
        springTap(btnMenu, 0.88f)

        header.addView(btnBack); header.addView(profileTapArea); header.addView(btnSearchChat); header.addView(btnMenu)
        headerMergedCard.addView(header)
        headerDock.addView(headerMergedCard)

        // TELEGRAM-EXACT IN-CHAT SEARCH (Top Clean Pill + Full-Screen List View + Bottom Date Filter & Show as List Dock!)
        var chatSearchActive = false
        var chatSearchListMode = false
        var activeSearchDateBucket: Int? = null
        var activeSearchDateLabel = ""
        var searchMatchIds = ArrayList<String>()
        var searchMatchMsgs = ArrayList<DirectChatMessage>()
        var searchMatchCursor = -1

        val chatSearchHeader = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            elevation = dp(8).toFloat()
            visibility = View.GONE
            setPadding(dp(9), dp(7), dp(9), dp(7))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58))
        }
        val ivSrClose = ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER) }
        val btnSrClose = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(8) }
            addView(ivSrClose)
        }
        val etChatSearch = EditText(activity).apply {
            hint = "Search messages..."
            textSize = 14.8f
            setSingleLine(true)
            background = null
            setPadding(dp(6), dp(4), dp(6), dp(4))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val ivSrClear = ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER) }
        val btnSrClear = FrameLayout(activity).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            addView(ivSrClear)
        }
        springTap(btnSrClose, 0.88f); springTap(btnSrClear, 0.86f)
        chatSearchHeader.addView(btnSrClose)
        chatSearchHeader.addView(etChatSearch)
        chatSearchHeader.addView(btnSrClear)
        headerDock.addView(chatSearchHeader)

        // Active Date Filter Pill under Search Header (1-tap clear!)
        val searchDateChipRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(11), dp(6), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(7); marginStart = dp(4)
            }
        }
        val ivSrDateChipIc = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(6) }
        }
        val tvSrDateChipLbl = TextView(activity).apply {
            text = ""
            textSize = 11.4f; setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, dp(8), 0)
        }
        val ivSrDateChipClear = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(13), dp(13))
        }
        searchDateChipRow.addView(ivSrDateChipIc)
        searchDateChipRow.addView(tvSrDateChipLbl)
        searchDateChipRow.addView(ivSrDateChipClear)
        springTap(searchDateChipRow, 0.92f)
        headerDock.addView(searchDateChipRow)

        // MULTI-SELECT WA/TG ACTION BAR (swaps cleanly in place of header with 0 layout jump!)
        val selectedMsgIds = LinkedHashSet<String>()
        var multiSelectActive = false

        val multiSelectHeader = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            elevation = dp(8).toFloat()
            visibility = View.GONE
            setPadding(dp(9), dp(7), dp(9), dp(7))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58))
        }
        val ivSelClose = ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER) }
        val btnSelClose = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
            addView(ivSelClose)
        }
        val tvSelCount = TextView(activity).apply {
            text = "1 selected"
            textSize = 15.8f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val ivSelForward = ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER) }
        val btnSelForward = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(8) }
            addView(ivSelForward)
        }
        val ivSelCopy = ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER) }
        val btnSelCopy = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(8) }
            addView(ivSelCopy)
        }
        val ivSelDelete = ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER) }
        val btnSelDelete = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            addView(ivSelDelete)
        }
        springTap(btnSelClose, 0.88f); springTap(btnSelForward, 0.88f); springTap(btnSelCopy, 0.88f); springTap(btnSelDelete, 0.88f)
        multiSelectHeader.addView(btnSelClose)
        multiSelectHeader.addView(tvSelCount)
        multiSelectHeader.addView(btnSelForward)
        multiSelectHeader.addView(btnSelCopy)
        multiSelectHeader.addView(btnSelDelete)
        headerDock.addView(multiSelectHeader)

        // TELEGRAM-PRO MULTI-PIN FLOATING CAPSULE (Glowing Segmented Rail + Thumb + Count Pill + Smooth Slide!)
        var activePinnedIds: List<String> = getPinnedMessageIdsFor(activity, friend.uid)
        var activePinnedCursor = -1
        var activePinnedMsgId = activePinnedIds.lastOrNull().orEmpty()
        val headerPinDivider = View(activity).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                marginStart = dp(14); marginEnd = dp(14)
            }
        }
        val pinnedBanner = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(7), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val pinSegmentsCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(4), dp(36)).apply { marginEnd = dp(10) }
        }
        val pinThumbFrame = FrameLayout(activity).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) }
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(8).toFloat()) }
            }
            clipToOutline = true
        }
        val ivPinThumb = ImageView(activity).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val ivPinThumbPlay = ImageView(activity).apply {
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
            setImageDrawable(FzGlyph("play", Color.WHITE))
        }
        pinThumbFrame.addView(ivPinThumb)
        pinThumbFrame.addView(ivPinThumbPlay)

        val pinTextCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val pinTitleRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tvPinnedTitle = TextView(activity).apply {
            text = "Pinned Message"
            textSize = 11.8f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        val tvPinnedCountBadge = TextView(activity).apply {
            visibility = View.GONE
            textSize = 9.4f; setTypeface(null, Typeface.BOLD)
            setPadding(dp(6), dp(1), dp(6), dp(1))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(6)
            }
        }
        pinTitleRow.addView(tvPinnedTitle)
        pinTitleRow.addView(tvPinnedCountBadge)
        val tvPinnedSub = TextView(activity).apply {
            text = ""
            textSize = 12.2f
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(1), 0, 0)
        }
        pinTextCol.addView(pinTitleRow); pinTextCol.addView(tvPinnedSub)
        val ivPinBannerRight = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
        }
        val btnUnpinBanner = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
            addView(ivPinBannerRight)
        }
        springTap(btnUnpinBanner, 0.86f)
        pinnedBanner.addView(pinSegmentsCol)
        pinnedBanner.addView(pinThumbFrame)
        pinnedBanner.addView(pinTextCol)
        pinnedBanner.addView(btnUnpinBanner)
        // LIVE ROOM SYNCED LYRICS BANNER — EXACT TWIN OF MERGED PINNED MESSAGE UI (Slides in ONLY when Same Room + Same Song!)
        var roomLyricsActive = false
        var activeRoomLyricsSessionKey = ""
        var activeRoomLyricsTrackId = ""
        var activeRoomSyncedLines: List<NovaSpotifyTasteEngine.LrcLine> = emptyList()
        var activeRoomLyricIdx = -1

        val roomLyricsBanner = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(7), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val roomLyricsAccentRail = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(4), dp(36)).apply { marginEnd = dp(10) }
            addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(3), LinearLayout.LayoutParams.MATCH_PARENT)
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(GREEN, ACCENT_SKY)
                ).apply { cornerRadius = dp(2).toFloat() }
            })
        }
        val roomLyricsArtWrap = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) }
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(8).toFloat()) }
            }
            clipToOutline = true
        }
        val ivRoomLyricsArt = ImageView(activity).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        roomLyricsArtWrap.addView(ivRoomLyricsArt)

        val roomLyricsTextCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = true
            clipToPadding = true
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val roomLyricsMetaRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tvRoomLyricsSongTitle = TextView(activity).apply {
            text = "Live Room"
            textSize = 11.8f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        val tvRoomLyricsTag = TextView(activity).apply {
            text = "LYRICS"
            textSize = 9.2f; setTypeface(null, Typeface.BOLD)
            setPadding(dp(6), dp(1), dp(6), dp(1))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(6)
            }
        }
        roomLyricsMetaRow.addView(tvRoomLyricsSongTitle)
        roomLyricsMetaRow.addView(tvRoomLyricsTag)

        val roomLyricsKineticView = RoomKineticLyricsView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(21)).apply {
                topMargin = dp(1)
            }
        }
        roomLyricsTextCol.addView(roomLyricsMetaRow)
        roomLyricsTextCol.addView(roomLyricsKineticView)

        val roomLyricsEq = NovaMotionEngine.LiveEqBarsView(activity, ACCENT_SKY).apply {
            layoutParams = FrameLayout.LayoutParams(dp(16), dp(15), Gravity.CENTER)
            isPlayingLive = false
        }
        val btnRoomLyricsRight = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
            addView(roomLyricsEq)
        }
        springTap(btnRoomLyricsRight, 0.86f)

        roomLyricsBanner.addView(roomLyricsAccentRail)
        roomLyricsBanner.addView(roomLyricsArtWrap)
        roomLyricsBanner.addView(roomLyricsTextCol)
        roomLyricsBanner.addView(btnRoomLyricsRight)

        // LIVE ROLE-AWARE AGREEMENT BANNER (Appears inside merged header pin slot at scheduled time, synced to Header/Footer Chrome!)
        var agreementBannerActive = false
        var activeAgreementBannerState: AgreementBannerState? = null
        var agreementUiVersion = 0
        var refreshAgreementBannerCb: (() -> Unit)? = null

        val agreementBanner = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(7), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val agrRailView = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(3), dp(34)).apply { marginEnd = dp(10) }
        }
        val agrIconWrap = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(9) }
        }
        val ivAgrBannerIcon = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
        }
        agrIconWrap.addView(ivAgrBannerIcon)

        val agrTextCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val tvAgrBannerTitle = TextView(activity).apply {
            text = "Agreement"
            textSize = 12.2f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        val tvAgrBannerSub = TextView(activity).apply {
            text = ""
            textSize = 11.2f
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(1), 0, 0)
        }
        agrTextCol.addView(tvAgrBannerTitle)
        agrTextCol.addView(tvAgrBannerSub)

        val btnAgrBannerAction = TextView(activity).apply {
            text = "Done ✓"
            textSize = 11.4f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(11), dp(7), dp(11), dp(7))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        springTap(btnAgrBannerAction, 0.90f)

        agreementBanner.addView(agrRailView)
        agreementBanner.addView(agrIconWrap)
        agreementBanner.addView(agrTextCol)
        agreementBanner.addView(btnAgrBannerAction)

        val headerLyricsDivider = View(activity).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                marginStart = dp(14); marginEnd = dp(14)
            }
        }
        headerMergedCard.addView(headerPinDivider)
        headerMergedCard.addView(agreementBanner)
        headerMergedCard.addView(headerLyricsDivider)
        headerMergedCard.addView(pinnedBanner)
        headerMergedCard.addView(roomLyricsBanner)

        // Active Chat Font & Bubble/Chrome Style (Declared early so Header & Footer chrome stay in sync!)
        var activeChatFontKey = getChatFontKeyLocal(activity, myUid, friend.uid)
        var activeChatTypeface: Typeface = resolveChatTypeface(activity, activeChatFontKey)
        var activeChatFontSizeSp: Float = getChatFontSizeSpLocal(activity, myUid, friend.uid)
        var activeChatBubbleCfg: ChatBubbleConfig = getChatBubbleConfig(activity, myUid, friend.uid)
        val initChromeStyle = resolveChatChromeStyle(activeChatBubbleCfg, isLight, hasSubBanner = false, focused = false)
        val chatHeaderSculptedBg = SculptedChatChromeDrawable(activity, initChromeStyle, isLight = isLight, isFooter = false, cornerRadiusPx = dp(29).toFloat())
        val chatComposerSculptedBg = SculptedChatChromeDrawable(activity, initChromeStyle, isLight = isLight, isFooter = true, cornerRadiusPx = dp(28).toFloat())
        val chatSendSculptedBg = SculptedSendButtonDrawable(activity, initChromeStyle, isLight = isLight)

        val chatFrostedHeader = LiveFrostedGlassDrawable(
            hostProvider = { headerMergedCard },
            backdropSources = { listOf(wallpaperView, chatList) },
            cornerRadiusPx = dp(29).toFloat(),
            tintColor = if (isLight) Color.parseColor("#80FFFFFF") else Color.parseColor("#7412192A"),
            strokeColor = colHeaderStroke(),
            strokeWidthPx = dp(1).toFloat(),
            blurRadius = 4,
            downscale = 0.20f
        )
        val chatFrostedSearchHeader = LiveFrostedGlassDrawable(
            hostProvider = { chatSearchHeader },
            backdropSources = { listOf(wallpaperView, chatList) },
            cornerRadiusPx = dp(29).toFloat(),
            tintColor = if (isLight) Color.parseColor("#80FFFFFF") else Color.parseColor("#7412192A"),
            strokeColor = Color.parseColor("#663B82F6"),
            strokeWidthPx = dp(1).toFloat(),
            blurRadius = 4,
            downscale = 0.20f
        )
        val chatFrostedMultiHeader = LiveFrostedGlassDrawable(
            hostProvider = { multiSelectHeader },
            backdropSources = { listOf(wallpaperView, chatList) },
            cornerRadiusPx = dp(29).toFloat(),
            tintColor = if (isLight) Color.parseColor("#80FFFFFF") else Color.parseColor("#7412192A"),
            strokeColor = Color.parseColor("#663B82F6"),
            strokeWidthPx = dp(1).toFloat(),
            blurRadius = 4,
            downscale = 0.20f
        )
        var chatFrostedComposerRef: LiveFrostedGlassDrawable? = null
        var chatFrostedSearchBottomRef: LiveFrostedGlassDrawable? = null

        fun refreshChatChromeBlur(force: Boolean = false, fastScroll: Boolean = false) {
            if (isClosingChat || !dlg.isShowing) return
            if (headerMergedCard.visibility == View.VISIBLE) chatFrostedHeader.scheduleRefresh(force, fastScroll)
            if (chatSearchHeader.visibility == View.VISIBLE) chatFrostedSearchHeader.scheduleRefresh(force, fastScroll)
            if (multiSelectHeader.visibility == View.VISIBLE) chatFrostedMultiHeader.scheduleRefresh(force, fastScroll)
            chatFrostedComposerRef?.scheduleRefresh(force, fastScroll)
            chatFrostedSearchBottomRef?.scheduleRefresh(force, fastScroll)
        }

        fun syncHeaderMergedChrome() {
            val agrVis = agreementBanner.visibility == View.VISIBLE && !chatSearchActive && !multiSelectActive
            val lyricsVis = roomLyricsBanner.visibility == View.VISIBLE && !chatSearchActive && !multiSelectActive
            val pinVis = !agrVis && !lyricsVis && pinnedBanner.visibility == View.VISIBLE && !chatSearchActive && !multiSelectActive
            val anySubVis = agrVis || lyricsVis || pinVis
            val rc = resolveChatChromeStyle(activeChatBubbleCfg, isLight, hasSubBanner = anySubVis, focused = false)
            val divCol = if (rc.enabled) rc.dividerColor else if (isLight) Color.parseColor("#180F172A") else Color.parseColor("#1EFFFFFF")
            headerPinDivider.visibility = if (anySubVis) View.VISIBLE else View.GONE
            headerPinDivider.setBackgroundColor(divCol)
            headerLyricsDivider.visibility = if (agrVis && lyricsVis) View.VISIBLE else View.GONE
            headerLyricsDivider.setBackgroundColor(divCol)

            if (rc.enabled) {
                chatHeaderSculptedBg.update(rc, isLight, dp(if (anySubVis) 22 else 29).toFloat())
                headerMergedCard.background = chatHeaderSculptedBg
                val btnBg = {
                    GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(rc.btnFillColor)
                        setStroke(dp(1), rc.btnStrokeColor)
                    }
                }
                btnBack.background = btnBg()
                ivBackGlyph.setImageDrawable(FzGlyph("back", rc.iconTintColor))
                btnSearchChat.background = btnBg()
                ivSearchGlyph.setImageDrawable(FzGlyph("search", rc.iconTintColor))
                btnMenu.background = btnBg()
                ivMenuGlyph.setImageDrawable(FzGlyph("more_dots", rc.iconTintColor))
            } else {
                chatFrostedHeader.updateStyle(
                    newCornerRadiusPx = dp(if (anySubVis) 22 else 29).toFloat(),
                    newTintColor = if (isLight) Color.parseColor("#80FFFFFF") else Color.parseColor("#7412192A"),
                    newStrokeColor = if (anySubVis) Color.parseColor("#4438BDF8") else colHeaderStroke(),
                    newStrokeWidthPx = dp(1).toFloat()
                )
                headerMergedCard.background = chatFrostedHeader
                btnBack.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
                ivBackGlyph.setImageDrawable(FzGlyph("back", colIconTint()))
                btnSearchChat.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
                ivSearchGlyph.setImageDrawable(FzGlyph("search", colIconTint()))
                btnMenu.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
                ivMenuGlyph.setImageDrawable(FzGlyph("more_dots", colIconTint()))
            }
            header.background = null
            agreementBanner.background = null
            pinnedBanner.background = null
            roomLyricsBanner.background = null
            if (agrVis) {
                val agrAcc = if (rc.enabled) rc.accentColor else if (isLight) Color.parseColor("#2563EB") else Color.parseColor("#D4AF37")
                agrRailView.background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(agrAcc) }
                agrIconWrap.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(38, Color.red(agrAcc), Color.green(agrAcc), Color.blue(agrAcc)))
                    setStroke(dp(1), Color.argb(95, Color.red(agrAcc), Color.green(agrAcc), Color.blue(agrAcc)))
                }
                ivAgrBannerIcon.setImageDrawable(FzGlyph("contract", agrAcc))
                tvAgrBannerTitle.setTextColor(colTextPrimary())
                tvAgrBannerTitle.setTypeface(activeChatTypeface, Typeface.BOLD)
                tvAgrBannerSub.setTextColor(colTextSub())
                val stNow = activeAgreementBannerState
                if (stNow != null) {
                    if (stNow.isSignerActionable) {
                        btnAgrBannerAction.setTextColor(Color.parseColor("#0B0C10"))
                        btnAgrBannerAction.background = GradientDrawable().apply {
                            cornerRadius = dp(13).toFloat()
                            setColor(Color.parseColor("#1ED760"))
                        }
                    } else {
                        btnAgrBannerAction.setTextColor(agrAcc)
                        btnAgrBannerAction.background = GradientDrawable().apply {
                            cornerRadius = dp(13).toFloat()
                            setColor(Color.argb(34, Color.red(agrAcc), Color.green(agrAcc), Color.blue(agrAcc)))
                            setStroke(dp(1), Color.argb(120, Color.red(agrAcc), Color.green(agrAcc), Color.blue(agrAcc)))
                        }
                    }
                }
            }
            chatFrostedHeader.scheduleRefresh(true)
        }

        // TELEGRAM "SHOW AS LIST" FULL-SCREEN SEARCH RESULTS OVERLAY (144Hz Virtualized ListView!)
        val searchListOverlay = FrameLayout(activity).apply {
            visibility = View.GONE
            isClickable = true; isFocusable = true
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val searchResultsListView = android.widget.ListView(activity).apply {
            divider = null
            dividerHeight = 0
            selector = ColorDrawable(Color.TRANSPARENT)
            cacheColorHint = Color.TRANSPARENT
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            setPadding(dp(12), dp(80), dp(12), dp(84))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val tvSearchListEmpty = TextView(activity).apply {
            text = "No messages found"
            textSize = 13.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        }
        searchListOverlay.addView(searchResultsListView)
        searchListOverlay.addView(tvSearchListEmpty)
        rootFrame.addView(searchListOverlay)

        rootFrame.addView(headerDock)

        // PHASE 3: TELEGRAM FLOATING SCROLLING DATE PILL (AUTO-SHOW ON SCROLL, AUTO-FADE ON IDLE!)
        val tvFloatingDate = TextView(activity).apply {
            text = "Today"
            textSize = 10.8f; setTypeface(null, Typeface.BOLD)
            setPadding(dp(12), dp(5), dp(12), dp(5))
            elevation = dp(6).toFloat()
            visibility = View.GONE
            alpha = 0f
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = dp(84)
            }
        }
        rootFrame.addView(tvFloatingDate)
        var floatingDateVisible = false
        val hideFloatingDateTask = Runnable {
            if (!dlg.isShowing) return@Runnable
            floatingDateVisible = false
            tvFloatingDate.animate().cancel()
            tvFloatingDate.animate().alpha(0f).setDuration(240L).withEndAction {
                if (!floatingDateVisible) tvFloatingDate.visibility = View.GONE
            }.start()
        }

        // 4. FLOATING GLASS FOOTER + COMPOSER + BIG TELEGRAM-STYLE EDGE-TO-EDGE EMOJI/GIF/STICKER TRAY
        val floatingBottomWrap = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false; clipToPadding = false
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
        }
        val composerDock = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false; clipToPadding = false
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        floatingBottomWrap.addView(composerDock)

        // IN-FLOW COMPACT TYPING INDICATOR (Attached as chatList footer — ZERO overlap with messages!)
        val typingFooterHost = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            layoutParams = android.widget.AbsListView.LayoutParams(
                android.widget.AbsListView.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val typingRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(9), dp(5), dp(11), dp(5))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(4)
                bottomMargin = dp(6)
                marginStart = dp(2)
            }
        }
        val typingDotViews = Array(3) { idx ->
            View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(4), dp(4)).apply {
                    marginEnd = if (idx < 2) dp(3) else dp(7)
                }
                alpha = 0.45f
            }
        }
        for (dotV in typingDotViews) typingRow.addView(dotV)
        val tvTypingLbl = TextView(activity).apply {
            text = "${friend.name} is typing..."
            textSize = 11.2f
            includeFontPadding = false
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        typingRow.addView(tvTypingLbl)
        typingFooterHost.addView(typingRow)
        chatList.addFooterView(typingFooterHost, null, false)

        // Non-focus-stealing @NovaAI Quick-Mention Pill (tapping keeps keyboard smoothly open!)
        val aiMentionSuggestPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            isFocusable = false
            isFocusableInTouchMode = false
            setPadding(dp(11), dp(7), dp(13), dp(7))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(7); marginStart = dp(4)
            }
        }
        val ivAiSuggestIcon = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(8) }
            setImageDrawable(NovaAiAssistant.createNovaAiEmblemDrawable())
        }
        val tvAiSuggestLbl = TextView(activity).apply {
            text = "@NovaAI  •  Ask AI inside chat"
            textSize = 11.8f; setTypeface(null, Typeface.BOLD)
        }
        aiMentionSuggestPill.addView(ivAiSuggestIcon)
        aiMentionSuggestPill.addView(tvAiSuggestLbl)
        composerDock.addView(aiMentionSuggestPill)

        // On-Demand Smart Markdown Pill (slides up cleanly ONLY when Markdown syntax is typed — default OFF!)
        var updateMsgListBottomPaddingCb: (() -> Unit)? = null
        var markdownEnabledForDraft = false
        val markdownTogglePill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            elevation = dp(5).toFloat()
            isFocusable = false
            isFocusableInTouchMode = false
            setPadding(dp(11), dp(7), dp(13), dp(7))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(7); marginStart = dp(4)
            }
        }
        val tvMdChipTag = TextView(activity).apply {
            text = "MD"
            textSize = 9.4f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(6), dp(2), dp(6), dp(2))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) }
        }
        val tvMdChipLbl = TextView(activity).apply {
            text = "Use Markdown"
            textSize = 11.8f; setTypeface(null, Typeface.BOLD)
        }
        markdownTogglePill.addView(tvMdChipTag)
        markdownTogglePill.addView(tvMdChipLbl)
        composerDock.addView(markdownTogglePill)

        fun styleMarkdownTogglePill() {
            if (markdownEnabledForDraft) {
                markdownTogglePill.background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(ACCENT_SKY, ACCENT_BLUE)
                ).apply { cornerRadius = dp(16).toFloat() }
                tvMdChipTag.setTextColor(ACCENT_BLUE)
                tvMdChipTag.background = GradientDrawable().apply { cornerRadius = dp(7).toFloat(); setColor(Color.WHITE) }
                tvMdChipLbl.text = "Markdown: ON ✓"
                tvMdChipLbl.setTextColor(Color.WHITE)
            } else {
                markdownTogglePill.background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(if (isLight) Color.parseColor("#FAFFFFFF") else Color.parseColor("#F2151C2E"))
                    setStroke(dp(1), Color.parseColor(if (isLight) "#552563EB" else "#6638BDF8"))
                }
                tvMdChipTag.setTextColor(Color.WHITE)
                tvMdChipTag.background = GradientDrawable().apply { cornerRadius = dp(7).toFloat(); setColor(ACCENT_BLUE) }
                tvMdChipLbl.text = "Use Markdown"
                tvMdChipLbl.setTextColor(if (isLight) ACCENT_BLUE else Color.parseColor("#93C5FD"))
            }
        }
        markdownTogglePill.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            markdownEnabledForDraft = !markdownEnabledForDraft
            styleMarkdownTogglePill()
            Toast.makeText(
                activity,
                if (markdownEnabledForDraft) "Markdown ON for this message" else "Plain text mode",
                Toast.LENGTH_SHORT
            ).show()
        }
        springTap(markdownTogglePill, 0.92f)

        // TG-Style Floating Emoji-to-Sticker Suggestion Strip with Side (X) Dismiss Button (Non-focus-stealing!)
        val stickerSuggestRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = false; isFocusableInTouchMode = false
        }
        val stickerSuggestScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            isFocusable = false; isFocusableInTouchMode = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(stickerSuggestRow)
        }
        val ivCloseStickerSuggest = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
        }
        val btnCloseStickerSuggest = FrameLayout(activity).apply {
            isFocusable = false; isFocusableInTouchMode = false
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginStart = dp(7) }
            addView(ivCloseStickerSuggest)
        }
        springTap(btnCloseStickerSuggest, 0.86f)
        val stickerSuggestCard = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            elevation = dp(7).toFloat()
            isFocusable = false; isFocusableInTouchMode = false
            setPadding(dp(8), dp(7), dp(8), dp(7))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(7)
            }
            addView(stickerSuggestScroll)
            addView(btnCloseStickerSuggest)
        }
        composerDock.addView(stickerSuggestCard)

        // Active Chat Font & Bubble/Chrome Style initialized above header chrome

        // Unified TG-Style Merged Footer Card (Reply / Quote / Inline Edit Message + Input Pill in ONE seamless glass card!)
        var activeReplyTarget: DirectChatMessage? = null
        var activeReplyCustomQuote: String? = null
        var activeEditTarget: DirectChatMessage? = null
        var preEditSavedDraft: String = ""
        var suppressTypingWatcher = false

        val composerUnifiedCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false; clipToPadding = false
            elevation = dp(8).toFloat()
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        val replyPreviewBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(13), dp(9), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val replyAccentStrip = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(3), dp(30)).apply { marginEnd = dp(10) }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(ACCENT_SKY) }
        }
        val ivEditBannerGlyph = ImageView(activity).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(21), dp(21)).apply { marginEnd = dp(11) }
            setImageDrawable(FzGlyph("edit_pen", ACCENT_SKY))
        }
        val replyTextCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val tvReplyTitle = TextView(activity).apply {
            text = "Replying"; textSize = 12.2f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        val tvReplySub = TextView(activity).apply {
            text = ""; textSize = 12f
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        replyTextCol.addView(tvReplyTitle); replyTextCol.addView(tvReplySub)
        val ivReplyCancel = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
        }
        val btnReplyCancel = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
            isFocusable = false
            addView(ivReplyCancel)
        }
        springTap(btnReplyCancel, 0.86f)
        replyPreviewBar.addView(replyAccentStrip)
        replyPreviewBar.addView(ivEditBannerGlyph)
        replyPreviewBar.addView(replyTextCol)
        replyPreviewBar.addView(btnReplyCancel)

        // SHARED-IN-CHAT SONG MINI CONTROL BAR (Opens in Reply Slot ONLY when a song sent in chat plays!)
        var activeChatSharedTrack: NovaTrack? = null
        var sharedSongUserSeeking = false
        var loadedSharedSongArtUrl = ""

        val sharedSongControlBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(11), dp(7), dp(9), dp(6))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val ivSharedSongArt = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(9) }
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(9).toFloat()) }
            }
            clipToOutline = true
        }
        val sharedSongCenterCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        }
        val sharedSongTopRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tvSharedSongTitle = TextView(activity).apply {
            text = ""
            textSize = 11.8f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        }
        val tvSharedSongTime = TextView(activity).apply {
            text = "0:00"
            textSize = 9.4f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
        }
        sharedSongTopRow.addView(tvSharedSongTitle)
        sharedSongTopRow.addView(tvSharedSongTime)

        val sbSharedSongSeek = android.widget.SeekBar(activity).apply {
            max = 1000
            progress = 0
            setPadding(dp(2), dp(2), dp(2), dp(2))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(18)).apply {
                topMargin = dp(1)
            }
        }
        sharedSongCenterCol.addView(sharedSongTopRow)
        sharedSongCenterCol.addView(sbSharedSongSeek)

        val ivMiniReplyGlyph = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
        }
        val btnMiniReplyBadge = FrameLayout(activity).apply {
            visibility = View.GONE
            isFocusable = false
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(5) }
            addView(ivMiniReplyGlyph)
        }
        val ivSharedSongPlayPause = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
        }
        val btnSharedSongPlayPause = FrameLayout(activity).apply {
            isFocusable = false
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(5) }
            addView(ivSharedSongPlayPause)
        }
        val ivSharedSongClose = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(12), dp(12), Gravity.CENTER)
        }
        val btnSharedSongClose = FrameLayout(activity).apply {
            isFocusable = false
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
            addView(ivSharedSongClose)
        }
        springTap(btnMiniReplyBadge, 0.86f)
        springTap(btnSharedSongPlayPause, 0.86f)
        springTap(btnSharedSongClose, 0.86f)

        sharedSongControlBar.addView(ivSharedSongArt)
        sharedSongControlBar.addView(sharedSongCenterCol)
        sharedSongControlBar.addView(btnMiniReplyBadge)
        sharedSongControlBar.addView(btnSharedSongPlayPause)
        sharedSongControlBar.addView(btnSharedSongClose)

        val composerStripDivider = View(activity).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                marginStart = dp(14); marginEnd = dp(14)
            }
        }

        val composerPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(7), dp(5), dp(5), dp(5))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        var emojiTrayOpen = false
        val ivEmojiToggle = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
        }
        val btnEmojiToggle = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(3) }
            isFocusable = false
            addView(ivEmojiToggle)
        }
        springTap(btnEmojiToggle, 0.86f)

        val ivAttachGlyph = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
        }
        val btnAttachMedia = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(4) }
            isFocusable = false
            addView(ivAttachGlyph)
        }
        springTap(btnAttachMedia, 0.86f)

        val etMsg = EditText(activity).apply {
            hint = "Message ${friend.name}... (or @NovaAI)"
            textSize = 14.4f
            typeface = activeChatTypeface
            maxLines = 4
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            isFocusable = true
            isFocusableInTouchMode = true
            background = null
            setPadding(dp(4), dp(9), dp(8), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        // Telegram-Style Keyboard Selection Formatting Menu: Bold, Italic, Spoiler, Strike, Mono!
        etMsg.customSelectionActionModeCallback = object : android.view.ActionMode.Callback {
            private val ID_BOLD = 70101
            private val ID_ITALIC = 70102
            private val ID_SPOILER = 70103
            private val ID_STRIKE = 70104
            private val ID_MONO = 70105

            override fun onCreateActionMode(mode: android.view.ActionMode?, menu: android.view.Menu?): Boolean {
                if (menu == null) return true
                menu.add(0, ID_BOLD, 10, "Bold")
                menu.add(0, ID_ITALIC, 11, "Italic")
                menu.add(0, ID_SPOILER, 12, "Spoiler")
                menu.add(0, ID_STRIKE, 13, "Strike")
                menu.add(0, ID_MONO, 14, "Mono")
                return true
            }

            override fun onPrepareActionMode(mode: android.view.ActionMode?, menu: android.view.Menu?): Boolean = false

            override fun onActionItemClicked(mode: android.view.ActionMode?, item: android.view.MenuItem?): Boolean {
                val (pref, suf) = when (item?.itemId) {
                    ID_BOLD -> "**" to "**"
                    ID_ITALIC -> "*" to "*"
                    ID_SPOILER -> "||" to "||"
                    ID_STRIKE -> "~~" to "~~"
                    ID_MONO -> "`" to "`"
                    else -> return false
                }
                val ed = etMsg.text ?: return false
                val a = minOf(etMsg.selectionStart, etMsg.selectionEnd).coerceIn(0, ed.length)
                val b = maxOf(etMsg.selectionStart, etMsg.selectionEnd).coerceIn(0, ed.length)
                if (b <= a) {
                    mode?.finish()
                    return true
                }
                val selected = ed.subSequence(a, b).toString()
                val alreadyWrappedInside = selected.length > pref.length + suf.length &&
                    selected.startsWith(pref) && selected.endsWith(suf)
                val alreadyWrappedOutside = a >= pref.length && b + suf.length <= ed.length &&
                    ed.subSequence(a - pref.length, a).toString() == pref &&
                    ed.subSequence(b, b + suf.length).toString() == suf
                markdownEnabledForDraft = true
                when {
                    alreadyWrappedInside -> {
                        val unwrapped = selected.substring(pref.length, selected.length - suf.length)
                        ed.replace(a, b, unwrapped)
                        etMsg.setSelection((a + unwrapped.length).coerceAtMost(ed.length))
                    }
                    alreadyWrappedOutside -> {
                        ed.delete(b, b + suf.length)
                        ed.delete(a - pref.length, a)
                        etMsg.setSelection((b - pref.length).coerceIn(0, ed.length))
                    }
                    else -> {
                        val wrapped = "$pref$selected$suf"
                        ed.replace(a, b, wrapped)
                        etMsg.setSelection((a + wrapped.length).coerceAtMost(ed.length))
                    }
                }
                styleMarkdownTogglePill()
                if (markdownTogglePill.visibility != View.VISIBLE) {
                    markdownTogglePill.visibility = View.VISIBLE
                    markdownTogglePill.alpha = 1f
                    markdownTogglePill.translationY = 0f
                    updateMsgListBottomPaddingCb?.invoke()
                }
                etMsg.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                mode?.finish()
                return true
            }

            override fun onDestroyActionMode(mode: android.view.ActionMode?) {}
        }
        val ivSendOrMic = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
            setImageDrawable(FzGlyph("mic", Color.WHITE))
        }
        val btnSend = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#38BDF8"), ACCENT_BLUE, Color.parseColor("#4F46E5"))
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(1), Color.parseColor("#44FFFFFF"))
            }
            addView(ivSendOrMic)
        }
        val chatFrostedComposer = LiveFrostedGlassDrawable(
            hostProvider = { composerUnifiedCard },
            backdropSources = { listOf(wallpaperView, chatList) },
            cornerRadiusPx = dp(28).toFloat(),
            tintColor = if (isLight) Color.parseColor("#84FFFFFF") else Color.parseColor("#7812192A"),
            strokeColor = colHeaderStroke(),
            strokeWidthPx = dp(1).toFloat(),
            blurRadius = 4,
            downscale = 0.20f
        ).also { chatFrostedComposerRef = it }

        var lastComposerGlyphKind = ""
        var lastComposerGlyphTint = 0
        fun syncComposerActionGlyph() {
            val nextKind = when {
                activeEditTarget != null -> "check"
                etMsg.text?.isNotBlank() == true -> "send"
                else -> "mic"
            }
            val rcNow = resolveChatChromeStyle(activeChatBubbleCfg, isLight, hasSubBanner = false, focused = false)
            val nextTint = if (rcNow.enabled) rcNow.sendIconTint else Color.WHITE
            if (nextKind == lastComposerGlyphKind && nextTint == lastComposerGlyphTint) return
            lastComposerGlyphKind = nextKind
            lastComposerGlyphTint = nextTint
            ivSendOrMic.setImageDrawable(FzGlyph(nextKind, nextTint))
        }

        fun syncComposerMergedChrome(focusedStroke: Boolean = false) {
            val stripVis = replyPreviewBar.visibility == View.VISIBLE || sharedSongControlBar.visibility == View.VISIBLE
            val hasTxt = etMsg.text?.toString()?.isNotBlank() == true
            val isFoc = focusedStroke || hasTxt
            val rc = resolveChatChromeStyle(activeChatBubbleCfg, isLight, hasSubBanner = stripVis, focused = isFoc)
            composerStripDivider.visibility = if (stripVis) View.VISIBLE else View.GONE
            composerStripDivider.setBackgroundColor(
                if (rc.enabled) rc.dividerColor
                else if (isLight) Color.parseColor("#180F172A") else Color.parseColor("#1EFFFFFF")
            )
            if (rc.enabled) {
                chatComposerSculptedBg.update(rc, isLight, dp(if (stripVis) 22 else 28).toFloat())
                composerUnifiedCard.background = chatComposerSculptedBg
                btnEmojiToggle.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (emojiTrayOpen) Color.argb(42, Color.red(rc.accentColor), Color.green(rc.accentColor), Color.blue(rc.accentColor)) else rc.btnFillColor)
                    setStroke(dp(1), if (emojiTrayOpen) rc.accentColor else rc.btnStrokeColor)
                }
                ivEmojiToggle.setImageDrawable(FzGlyph(if (emojiTrayOpen) "keyboard" else "smiley", if (emojiTrayOpen) rc.accentColor else rc.iconTintColor))
                btnAttachMedia.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(rc.btnFillColor)
                    setStroke(dp(1), rc.btnStrokeColor)
                }
                ivAttachGlyph.setImageDrawable(FzGlyph("attach", rc.iconTintColor))
                chatSendSculptedBg.update(rc, isLight)
                btnSend.background = chatSendSculptedBg
                syncComposerActionGlyph()
            } else {
                val strokeCol = when {
                    activeEditTarget != null -> Color.parseColor("#7738BDF8")
                    isFoc -> Color.parseColor("#663B82F6")
                    else -> colHeaderStroke()
                }
                chatFrostedComposer.updateStyle(
                    newCornerRadiusPx = dp(if (stripVis) 22 else 28).toFloat(),
                    newTintColor = if (isLight) Color.parseColor("#84FFFFFF") else Color.parseColor("#7812192A"),
                    newStrokeColor = strokeCol,
                    newStrokeWidthPx = dp(1).toFloat()
                )
                composerUnifiedCard.background = chatFrostedComposer
                btnEmojiToggle.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (emojiTrayOpen) Color.argb(34, 37, 99, 235) else colIconPillBg())
                }
                ivEmojiToggle.setImageDrawable(FzGlyph(if (emojiTrayOpen) "keyboard" else "smiley", if (emojiTrayOpen) ACCENT_BLUE else colIconTint()))
                btnAttachMedia.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
                ivAttachGlyph.setImageDrawable(FzGlyph("attach", colIconTint()))
                btnSend.background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#38BDF8"), ACCENT_BLUE, Color.parseColor("#4F46E5"))
                ).apply {
                    shape = GradientDrawable.OVAL
                    setStroke(dp(1), Color.parseColor("#44FFFFFF"))
                }
                syncComposerActionGlyph()
                chatFrostedComposer.scheduleRefresh(true)
            }
            composerPill.background = null
            replyPreviewBar.background = null
            sharedSongControlBar.background = null
            if (sharedSongControlBar.visibility == View.VISIBLE) {
                val accCol = if (rc.enabled) rc.accentColor else ACCENT_SKY
                tvSharedSongTitle.setTextColor(colTextPrimary())
                tvSharedSongTime.setTextColor(colTextSub())
                sbSharedSongSeek.progressTintList = android.content.res.ColorStateList.valueOf(accCol)
                sbSharedSongSeek.thumbTintList = android.content.res.ColorStateList.valueOf(accCol)
                btnSharedSongPlayPause.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (rc.enabled) rc.btnFillColor else ACCENT_BLUE)
                    if (rc.enabled) setStroke(dp(1), rc.btnStrokeColor)
                }
                val isPlayNow = NovaMusicEngine.isPlaying || NovaMusicEngine.isLoading
                ivSharedSongPlayPause.setImageDrawable(FzGlyph(if (isPlayNow) "pause" else "play", if (rc.enabled) rc.iconTintColor else Color.WHITE))
                btnSharedSongClose.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (rc.enabled) rc.btnFillColor else colIconPillBg())
                    if (rc.enabled) setStroke(dp(1), rc.btnStrokeColor)
                }
                ivSharedSongClose.setImageDrawable(FzGlyph("close", if (rc.enabled) rc.iconTintColor else colIconTint()))
                btnMiniReplyBadge.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(46, Color.red(accCol), Color.green(accCol), Color.blue(accCol)))
                    setStroke(dp(1), accCol)
                }
                ivMiniReplyGlyph.setImageDrawable(FzGlyph("reply_arrow", accCol))
            }
        }
        composerPill.addView(btnEmojiToggle); composerPill.addView(btnAttachMedia); composerPill.addView(etMsg); composerPill.addView(btnSend)
        composerUnifiedCard.addView(sharedSongControlBar)
        composerUnifiedCard.addView(replyPreviewBar)
        composerUnifiedCard.addView(composerStripDivider)
        composerUnifiedCard.addView(composerPill)
        composerDock.addView(composerUnifiedCard)

        // PHASE 4A: INLINE VOICE RECORDING HUD BAR (LIVE WAVEFORM + TIMER + CANCEL / SEND)
        val voiceRecorder = ChatVoiceRecorder(activity)
        var voiceRecLocked = false
        var voiceRecStartDownMs = 0L
        var voiceRecDownX = 0f
        var voiceRecDownY = 0f
        var voiceRecCancelledBySwipe = false
        val voiceRecBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            elevation = dp(8).toFloat()
            setPadding(dp(8), dp(6), dp(6), dp(6))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val ivRecCancel = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
            setImageDrawable(FzGlyph("trash", Color.parseColor("#EF4444")))
        }
        val btnRecCancel = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(8) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#24EF4444")) }
            addView(ivRecCancel)
        }
        val recDot = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(9), dp(9)).apply { marginEnd = dp(6) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#EF4444")) }
        }
        val tvRecTimer = TextView(activity).apply {
            text = "0:00"
            textSize = 13.4f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) }
        }
        val liveRecWaveform = VoiceWaveformView(activity).apply {
            bars = IntArray(26) { 16 }
            progress = 1f
            playedColor = Color.parseColor("#38BDF8")
            unplayedColor = Color.parseColor("#5538BDF8")
            layoutParams = LinearLayout.LayoutParams(0, dp(26), 1f).apply { marginEnd = dp(8) }
        }
        val tvRecHint = TextView(activity).apply {
            text = "Slide < Cancel"
            textSize = 10.2f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) }
        }
        val btnRecSend = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(GREEN, Color.parseColor("#10B981"))).apply { shape = GradientDrawable.OVAL }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                setImageDrawable(FzGlyph("send", Color.WHITE))
            })
        }
        springTap(btnRecCancel, 0.86f); springTap(btnRecSend, 0.86f)
        voiceRecBar.addView(btnRecCancel)
        voiceRecBar.addView(recDot)
        voiceRecBar.addView(tvRecTimer)
        voiceRecBar.addView(liveRecWaveform)
        voiceRecBar.addView(tvRecHint)
        voiceRecBar.addView(btnRecSend)
        composerDock.addView(voiceRecBar)

        val tgTrayBaseH = (activity.resources.displayMetrics.heightPixels * 0.44f).toInt().coerceIn(dp(348), dp(436))
        var lastNavBottom = 0
        var lastKeyboardH = 0
        var appendSentMsgHook: ((DirectChatMessage) -> Unit)? = null
        var refreshPinnedBannerCb: ((Boolean) -> Unit)? = null
        fun resolveTrayHeight(): Int =
            if (lastKeyboardH > dp(180)) lastKeyboardH else (tgTrayBaseH + lastNavBottom)
        val emojiTrayCard = FrameLayout(activity).apply {
            visibility = View.GONE
            elevation = dp(10).toFloat()
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, tgTrayBaseH).apply {
                topMargin = dp(2)
            }
        }
        floatingBottomWrap.addView(emojiTrayCard)
        rootFrame.addView(floatingBottomWrap)

        // SMART FLOATING SCROLL-TO-BOTTOM ARROW (Shows ONLY when scrolled up — crisp FzGlyph("arrow_down")!)
        var scrollDownFabVisible = false
        val ivScrollToBottom = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
        }
        val btnScrollToBottom = FrameLayout(activity).apply {
            visibility = View.GONE
            alpha = 0f
            scaleX = 0.82f; scaleY = 0.82f
            elevation = dp(8).toFloat()
            layoutParams = FrameLayout.LayoutParams(dp(42), dp(42), Gravity.BOTTOM or Gravity.END).apply {
                marginEnd = dp(14)
                bottomMargin = dp(76)
            }
            addView(ivScrollToBottom)
        }
        var syncUnreadReactFabHook: (() -> Unit)? = null
        var syncEmojiToggleIconCb: (() -> Unit)? = null
        fun setScrollDownFabVisible(show: Boolean) {
            val eff = show && !chatSearchActive && !multiSelectActive
            if (scrollDownFabVisible == eff) return
            scrollDownFabVisible = eff
            syncUnreadReactFabHook?.invoke()
            btnScrollToBottom.animate().cancel()
            if (eff) {
                btnScrollToBottom.visibility = View.VISIBLE
                btnScrollToBottom.animate()
                    .alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(155L).setInterpolator(OvershootInterpolator(1.3f))
                    .start()
            } else {
                btnScrollToBottom.animate()
                    .alpha(0f).scaleX(0.78f).scaleY(0.78f)
                    .setDuration(130L).setInterpolator(DecelerateInterpolator())
                    .withEndAction {
                        if (!scrollDownFabVisible) btnScrollToBottom.visibility = View.GONE
                    }
                    .start()
            }
        }
        springTap(btnScrollToBottom, 0.86f)
        btnScrollToBottom.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            if (displayRows.isNotEmpty()) {
                val lastPos = (chatList.count - 1).coerceAtLeast(displayRows.size - 1)
                val dist = (lastPos - chatList.lastVisiblePosition).coerceAtLeast(0)
                if (dist > 26) {
                    chatList.setSelection((lastPos - 14).coerceAtLeast(0))
                    chatList.post {
                        if (dlg.isShowing) chatList.smoothScrollToPosition(lastPos)
                    }
                } else {
                    chatList.smoothScrollToPosition(lastPos)
                }
                chatList.postDelayed({
                    if (dlg.isShowing && !chatSearchActive) {
                        chatList.setSelection((chatList.count - 1).coerceAtLeast(displayRows.size - 1))
                        setScrollDownFabVisible(false)
                    }
                }, 260L)
            }
        }
        rootFrame.addView(btnScrollToBottom)

        // TELEGRAM-STYLE FLOATING UNREAD REACTIONS (♡) JUMP BUTTON
        var unreadReactFabVisible = false
        var jumpToUnreadReactedMsgCb: ((String) -> Unit)? = null
        val ivUnreadReactHeart = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
            setImageDrawable(FzGlyph("heart_outline", Color.WHITE))
        }
        val tvUnreadReactBadge = TextView(activity).apply {
            visibility = View.GONE
            setTextColor(Color.WHITE)
            textSize = 9.4f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            minWidth = dp(17)
            setPadding(dp(4), dp(1), dp(4), dp(1))
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(Color.parseColor("#0F172A"))
                setStroke(dp(1), Color.parseColor("#FFF43F5E"))
            }
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(17), Gravity.TOP or Gravity.END)
        }
        val btnUnreadReactCircle = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(42), dp(42), Gravity.BOTTOM or Gravity.START)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#F43F5E"), Color.parseColor("#EC4899"))
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(1), Color.parseColor("#88FBCFE8"))
            }
            addView(ivUnreadReactHeart)
        }
        val btnUnreadReactionJump = FrameLayout(activity).apply {
            visibility = View.GONE
            alpha = 0f
            scaleX = 0.82f; scaleY = 0.82f
            elevation = dp(9).toFloat()
            clipChildren = false
            clipToPadding = false
            layoutParams = FrameLayout.LayoutParams(dp(46), dp(46), Gravity.BOTTOM or Gravity.END).apply {
                marginEnd = dp(12)
                bottomMargin = dp(76)
            }
            addView(btnUnreadReactCircle)
            addView(tvUnreadReactBadge)
        }
        fun syncUnreadReactionFab() {
            val ids = getUnreadReactionMsgIdsFor(friend.uid)
            val show = ids.isNotEmpty() && !chatSearchActive && !multiSelectActive
            val targetTy = if (scrollDownFabVisible) -dp(50).toFloat() else 0f
            if (show) {
                if (ids.size > 1) {
                    tvUnreadReactBadge.text = if (ids.size > 9) "9+" else "${ids.size}"
                    tvUnreadReactBadge.visibility = View.VISIBLE
                } else {
                    tvUnreadReactBadge.visibility = View.GONE
                }
            }
            if (unreadReactFabVisible != show) {
                unreadReactFabVisible = show
                btnUnreadReactionJump.animate().cancel()
                if (show) {
                    btnUnreadReactionJump.visibility = View.VISIBLE
                    btnUnreadReactionJump.animate()
                        .alpha(1f).scaleX(1f).scaleY(1f).translationY(targetTy)
                        .setDuration(165L).setInterpolator(OvershootInterpolator(1.28f))
                        .start()
                } else {
                    btnUnreadReactionJump.animate()
                        .alpha(0f).scaleX(0.78f).scaleY(0.78f)
                        .setDuration(135L).setInterpolator(DecelerateInterpolator())
                        .withEndAction { if (!unreadReactFabVisible) btnUnreadReactionJump.visibility = View.GONE }
                        .start()
                }
            } else if (show && kotlin.math.abs(btnUnreadReactionJump.translationY - targetTy) > 1f) {
                btnUnreadReactionJump.animate().translationY(targetTy).setDuration(140L).setInterpolator(DecelerateInterpolator()).start()
            }
        }
        springTap(btnUnreadReactionJump, 0.86f)
        btnUnreadReactionJump.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val ids = getUnreadReactionMsgIdsFor(friend.uid)
            val targetId = ids.firstOrNull()
            if (targetId != null) {
                consumeUnreadReactionMsgId(activity, friend.uid, targetId)
                syncUnreadReactionFab()
                jumpToUnreadReactedMsgCb?.invoke(targetId)
            } else {
                syncUnreadReactionFab()
            }
        }
        syncUnreadReactFabHook = { syncUnreadReactionFab() }
        rootFrame.addView(btnUnreadReactionJump)

        // TELEGRAM FLOATING RIGHT-SIDE UP / DOWN SEARCH ARROWS (Visible in Chat Search Mode!)
        val searchNavStack = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            visibility = View.GONE
            elevation = dp(9).toFloat()
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply {
                marginEnd = dp(14)
                bottomMargin = dp(74)
            }
        }
        val ivSrPrev = ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER) }
        val btnSrPrev = FrameLayout(activity).apply {
            elevation = dp(6).toFloat()
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { bottomMargin = dp(8) }
            addView(ivSrPrev)
        }
        val ivSrNext = ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER) }
        val btnSrNext = FrameLayout(activity).apply {
            elevation = dp(6).toFloat()
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
            addView(ivSrNext)
        }
        springTap(btnSrPrev, 0.86f); springTap(btnSrNext, 0.86f)
        searchNavStack.addView(btnSrPrev)
        searchNavStack.addView(btnSrNext)
        rootFrame.addView(searchNavStack)

        // TELEGRAM FLOATING BOTTOM SEARCH BAR: [ Calendar-Search ]  [ 1 of 1 / 1 result ]  [ Show as List / Show as Chat ]
        val searchBottomDock = FrameLayout(activity).apply {
            visibility = View.GONE
            setPadding(dp(12), dp(8), dp(12), dp(10))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
        }
        val searchBottomCapsule = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            elevation = dp(10).toFloat()
            setPadding(dp(8), dp(6), dp(12), dp(6))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(52))
        }
        val ivSrCalendar = ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER) }
        val btnSrCalendar = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
            addView(ivSrCalendar)
        }
        val tvSrStats = TextView(activity).apply {
            text = "0 results"
            textSize = 14f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val btnSrToggleView = TextView(activity).apply {
            text = "Show as List"
            textSize = 14f; setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), dp(6), dp(6), dp(6))
        }
        springTap(btnSrCalendar, 0.86f); springTap(btnSrToggleView, 0.92f)
        searchBottomCapsule.addView(btnSrCalendar)
        searchBottomCapsule.addView(tvSrStats)
        searchBottomCapsule.addView(btnSrToggleView)
        searchBottomDock.addView(searchBottomCapsule)
        rootFrame.addView(searchBottomDock)

        var lastSysTop = 0
        var lastEffBottom = 0
        fun syncBottomDockInsets() {
            if (emojiTrayOpen) {
                floatingBottomWrap.setPadding(0, 0, 0, 0)
                val targetTrayH = resolveTrayHeight()
                val lp = emojiTrayCard.layoutParams as LinearLayout.LayoutParams
                if (lp.height != targetTrayH) {
                    lp.height = targetTrayH
                    emojiTrayCard.layoutParams = lp
                }
            } else {
                floatingBottomWrap.setPadding(0, 0, 0, lastEffBottom)
            }
            searchBottomDock.setPadding(dp(12), dp(8), dp(12), dp(10) + lastEffBottom)
            (searchNavStack.layoutParams as? FrameLayout.LayoutParams)?.let { nlp ->
                val targetNavBot = dp(74) + lastEffBottom
                if (nlp.bottomMargin != targetNavBot) {
                    nlp.bottomMargin = targetNavBot
                    searchNavStack.layoutParams = nlp
                }
            }
            val trayExtra = if (emojiTrayOpen) resolveTrayHeight() else lastEffBottom
            val trayGap = if (emojiTrayOpen) dp(2) else 0
            val composerH = composerDock.height.takeIf { it > dp(44) } ?: dp(68)
            val targetFabBot = composerH + trayExtra + trayGap + dp(8)
            (btnScrollToBottom.layoutParams as? FrameLayout.LayoutParams)?.let { slp ->
                if (slp.bottomMargin != targetFabBot) {
                    slp.bottomMargin = targetFabBot
                    btnScrollToBottom.layoutParams = slp
                }
            }
            (btnUnreadReactionJump.layoutParams as? FrameLayout.LayoutParams)?.let { rlp ->
                if (rlp.bottomMargin != targetFabBot) {
                    rlp.bottomMargin = targetFabBot
                    btnUnreadReactionJump.layoutParams = rlp
                }
            }
            val dateChipExtra = if (searchDateChipRow.visibility == View.VISIBLE) dp(36) else 0
            searchResultsListView.setPadding(dp(12), dp(80) + lastSysTop + dateChipExtra, dp(12), dp(78) + lastEffBottom)
        }
        fun updateMsgListBottomPadding() {
            val trayH = if (emojiTrayOpen) (resolveTrayHeight() + dp(2)) else 0
            val replyH = if (replyPreviewBar.visibility == View.VISIBLE || sharedSongControlBar.visibility == View.VISIBLE) dp(48) else 0
            val measuredWrapH = if (chatSearchActive) dp(70) + lastEffBottom else floatingBottomWrap.height
            val targetBottom = if (measuredWrapH > dp(44)) {
                measuredWrapH + dp(2)
            } else {
                dp(68) + lastEffBottom + trayH + replyH
            }
            val subBannerCnt = if (!chatSearchActive && !multiSelectActive) {
                (if (agreementBanner.visibility == View.VISIBLE) 1 else 0) +
                    (if (roomLyricsBanner.visibility == View.VISIBLE) 1 else 0) +
                    (if (pinnedBanner.visibility == View.VISIBLE) 1 else 0)
            } else 0
            val pinExtra = subBannerCnt * dp(52)
            val dateChipExtra = if (chatSearchActive && searchDateChipRow.visibility == View.VISIBLE) dp(36) else 0
            val targetTop = dp(80) + lastSysTop + pinExtra + dateChipExtra
            if (chatList.paddingTop != targetTop || chatList.paddingBottom != targetBottom) {
                chatList.setPadding(dp(12), targetTop, dp(12), targetBottom)
            }
            (tvFloatingDate.layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
                val targetDateTop = dp(82) + lastSysTop + pinExtra
                if (lp.topMargin != targetDateTop) {
                    lp.topMargin = targetDateTop
                    tvFloatingDate.layoutParams = lp
                }
            }
        }
        updateMsgListBottomPaddingCb = { updateMsgListBottomPadding() }
        floatingBottomWrap.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if ((bottom - top) != (oldBottom - oldTop)) {
                syncBottomDockInsets()
                updateMsgListBottomPadding()
            }
        }
        composerDock.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if ((bottom - top) != (oldBottom - oldTop)) {
                syncBottomDockInsets()
                updateMsgListBottomPadding()
            }
        }

        fun resolveReplySenderLabel(m: DirectChatMessage): String = when {
            m.isAiReply || m.senderUid == "__nova_ai__" -> "Nova AI"
            m.senderUid == myUid -> "You"
            else -> friend.name
        }

        fun resolveReplyPreviewLine(m: DirectChatMessage): String = when {
            m.isViewOnce -> if (m.viewOnceOpenedAtMs > 0L) "View Once • Opened" else if (m.mediaType == "VIDEO") "View Once Video" else "View Once Photo"
            m.mediaType == "AGREEMENT_CARD" -> "Agreement • ${m.text.ifBlank { "Promise" }}"
            m.mediaType == "AGREEMENT_DONE" -> "Agreement Completed • ${m.text.take(60)}"
            m.mediaType == "AGREEMENT_MISS" -> "Agreement Missed • ${m.text.take(60)}"
            m.mediaType == "BIRTHDAY_MEMORY" -> "Birthday Memory • ${m.text.take(60)}"
            m.mediaType == "GIF" -> "GIF"
            m.mediaType == "STICKER_PACK" -> "Sticker Pack • ${m.mediaFileName.ifBlank { "Pack" }}"
            m.mediaType == "STICKER" -> "Sticker"
            m.mediaType == "VOICE" -> "Voice message (${formatVoiceDurationShort(m.voiceDurationMs)})"
            m.text.isNotBlank() -> m.text.replace('\n', ' ').trim().take(120)
            m.mediaType == "ALBUM" -> "Album (${m.mediaFileName.ifBlank { "Photos" }})"
            m.mediaType == "IMAGE" -> "Photo${if (m.mediaFileName.isNotBlank()) " • ${m.mediaFileName}" else ""}"
            m.mediaType == "VIDEO" -> "Video${if (m.mediaFileName.isNotBlank()) " • ${m.mediaFileName}" else ""}"
            m.mediaType == "PDF" -> "PDF • ${m.mediaFileName.ifBlank { "Document.pdf" }}"
            m.mediaType == "FILE" -> "File • ${m.mediaFileName.ifBlank { "Attachment" }}"
            m.roomInviteCode.isNotBlank() -> "Live Room • ${m.roomInviteName.ifBlank { m.roomInviteCode }}"
            m.songTitle.isNotBlank() -> "Song • ${m.songTitle}"
            else -> "Message"
        }

        fun cancelInlineEditMessage(restoreDraft: Boolean = true) {
            if (activeEditTarget == null) return
            activeEditTarget = null
            btnAttachMedia.visibility = View.VISIBLE
            ivEditBannerGlyph.visibility = View.GONE
            replyAccentStrip.visibility = View.VISIBLE
            replyPreviewBar.visibility = View.GONE
            if (activeChatSharedTrack != null) sharedSongControlBar.visibility = View.VISIBLE
            if (restoreDraft) {
                val saved = preEditSavedDraft
                preEditSavedDraft = ""
                suppressTypingWatcher = true
                try {
                    etMsg.setText(saved)
                    etMsg.setSelection(etMsg.text?.length ?: 0)
                } finally {
                    suppressTypingWatcher = false
                }
            } else {
                preEditSavedDraft = ""
            }
            syncComposerActionGlyph()
            syncComposerMergedChrome()
            updateMsgListBottomPadding()
        }

        fun startInlineEditMessage(target: DirectChatMessage) {
            if (activeEditTarget == null) {
                preEditSavedDraft = etMsg.text?.toString().orEmpty()
            }
            activeReplyTarget = null
            activeReplyCustomQuote = null
            activeEditTarget = target
            sharedSongControlBar.visibility = View.GONE
            btnMiniReplyBadge.visibility = View.GONE
            replyAccentStrip.visibility = View.GONE
            ivEditBannerGlyph.visibility = View.VISIBLE
            ivEditBannerGlyph.setImageDrawable(FzGlyph("edit_pen", ACCENT_SKY))
            tvReplyTitle.text = "Edit Message"
            tvReplySub.text = target.text.replace('\n', ' ').trim().ifBlank { "Tap to edit text" }
            btnAttachMedia.visibility = View.GONE
            if (replyPreviewBar.visibility != View.VISIBLE) {
                replyPreviewBar.visibility = View.VISIBLE
                replyPreviewBar.alpha = 0f
                replyPreviewBar.translationY = dp(8).toFloat()
                replyPreviewBar.animate().alpha(1f).translationY(0f).setDuration(145L).setInterpolator(DecelerateInterpolator()).start()
            }
            suppressTypingWatcher = true
            try {
                etMsg.setText(target.text)
                etMsg.text?.let { applyCustomEmojisToEditable(activity, it, dp(24), dp(1)) }
                etMsg.setSelection(etMsg.text?.length ?: 0)
            } finally {
                suppressTypingWatcher = false
            }
            if (emojiTrayOpen) {
                emojiTrayOpen = false
                emojiTrayCard.animate().cancel()
                floatingBottomWrap.animate().cancel()
                emojiTrayCard.visibility = View.GONE
                emojiTrayCard.translationY = 0f
                emojiTrayCard.alpha = 1f
                floatingBottomWrap.translationY = 0f
                syncEmojiToggleIconCb?.invoke()
                syncBottomDockInsets()
            }
            syncComposerActionGlyph()
            syncComposerMergedChrome(focusedStroke = true)
            updateMsgListBottomPadding()
            etMsg.requestFocus()
            try {
                val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showSoftInput(etMsg, InputMethodManager.SHOW_IMPLICIT)
            } catch (_: Throwable) {}
        }

        val sharedSongSeekTicker = object : Runnable {
            override fun run() {
                if (!dlg.isShowing || isClosingChat || sharedSongControlBar.visibility != View.VISIBLE || activeChatSharedTrack == null) return
                val dur = NovaMusicEngine.getDurationMs().coerceAtLeast(1)
                val pos = NovaMusicEngine.getCurrentPositionMs().coerceIn(0, dur)
                if (!sharedSongUserSeeking) {
                    sbSharedSongSeek.progress = ((pos.toLong() * 1000L) / dur.toLong()).toInt().coerceIn(0, 1000)
                }
                val posLbl = formatVideoDurationShort(pos.toLong()).ifBlank { "0:00" }
                val durLbl = formatVideoDurationShort(dur.toLong()).ifBlank { "0:00" }
                tvSharedSongTime.text = "$posLbl / $durLbl"
                if (NovaMusicEngine.isPlaying || NovaMusicEngine.isLoading) {
                    mainHandler.postDelayed(this, 320L)
                }
            }
        }

        fun syncSharedSongControlBar() {
            val st = activeChatSharedTrack
            if (st == null || activeEditTarget != null) {
                mainHandler.removeCallbacks(sharedSongSeekTicker)
                if (sharedSongControlBar.visibility != View.GONE) {
                    sharedSongControlBar.visibility = View.GONE
                    btnMiniReplyBadge.visibility = View.GONE
                }
                if (activeReplyTarget != null && activeEditTarget == null) {
                    replyPreviewBar.visibility = View.VISIBLE
                }
                if (activeReplyTarget == null) {
                    etMsg.hint = "Message ${friend.name}... (or @NovaAI)"
                }
                syncComposerMergedChrome()
                updateMsgListBottomPadding()
                return
            }
            val wasHidden = sharedSongControlBar.visibility != View.VISIBLE
            tvSharedSongTitle.text = st.title.ifBlank { "Shared Track" }
            val artUrl = st.artworkUrl.orEmpty().trim()
            if (artUrl != loadedSharedSongArtUrl || ivSharedSongArt.drawable == null) {
                loadedSharedSongArtUrl = artUrl
                if (artUrl.startsWith("http", ignoreCase = true)) {
                    try { Glide.with(activity).load(artUrl).override(96, 96).centerCrop().into(ivSharedSongArt) } catch (_: Throwable) {}
                } else {
                    ivSharedSongArt.setBackgroundColor(ACCENT_BLUE)
                    ivSharedSongArt.setImageDrawable(FzGlyph("music_note", Color.WHITE))
                }
            }
            // When shared song bar is open, keep normal reply strip hidden and show compact side Reply icon instead!
            if (activeEditTarget == null) replyPreviewBar.visibility = View.GONE
            val rTarget = activeReplyTarget
            if (rTarget != null) {
                btnMiniReplyBadge.visibility = View.VISIBLE
                etMsg.hint = "Reply to ${resolveReplySenderLabel(rTarget)}..."
            } else {
                btnMiniReplyBadge.visibility = View.GONE
                etMsg.hint = "Message ${friend.name}... (or @NovaAI)"
            }
            sharedSongControlBar.visibility = View.VISIBLE
            if (wasHidden) {
                sharedSongControlBar.alpha = 0f
                sharedSongControlBar.translationY = dp(8).toFloat()
                sharedSongControlBar.animate().alpha(1f).translationY(0f).setDuration(155L).setInterpolator(DecelerateInterpolator()).start()
            }
            syncComposerMergedChrome()
            updateMsgListBottomPadding()
            mainHandler.removeCallbacks(sharedSongSeekTicker)
            mainHandler.post(sharedSongSeekTicker)
        }

        sbSharedSongSeek.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: android.widget.SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    val dur = NovaMusicEngine.getDurationMs().coerceAtLeast(1)
                    val targetMs = ((dur.toLong() * progress.toLong()) / 1000L).toInt()
                    tvSharedSongTime.text = "${formatVideoDurationShort(targetMs.toLong()).ifBlank { "0:00" }} / ${formatVideoDurationShort(dur.toLong()).ifBlank { "0:00" }}"
                }
            }
            override fun onStartTrackingTouch(sb: android.widget.SeekBar?) { sharedSongUserSeeking = true }
            override fun onStopTrackingTouch(sb: android.widget.SeekBar?) {
                sharedSongUserSeeking = false
                val dur = NovaMusicEngine.getDurationMs().coerceAtLeast(1)
                val targetMs = ((dur.toLong() * (sb?.progress ?: 0).toLong()) / 1000L).toInt()
                try { NovaMusicEngine.seekTo(targetMs) } catch (_: Throwable) {}
                mainHandler.removeCallbacks(sharedSongSeekTicker)
                mainHandler.post(sharedSongSeekTicker)
            }
        })
        btnSharedSongPlayPause.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            NovaMusicEngine.togglePlayPause(activity)
            syncSharedSongControlBar()
        }
        btnSharedSongClose.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val st = activeChatSharedTrack
            val cur = NovaMusicEngine.currentTrack
            val sameNow = st != null && cur != null && (cur.id == st.id || cur.title.equals(st.title, true))
            if (sameNow && NovaMusicEngine.isPlaying) {
                NovaMusicEngine.togglePlayPause(activity)
            }
            activeChatSharedTrack = null
            syncSharedSongControlBar()
        }

        fun setReplyTarget(target: DirectChatMessage?, openKeyboard: Boolean = true, customQuote: String? = null) {
            if (target != null && activeEditTarget != null) {
                cancelInlineEditMessage(restoreDraft = true)
            }
            activeReplyTarget = target
            activeReplyCustomQuote = customQuote?.trim()?.takeIf { it.isNotBlank() }
            val songBarActive = activeChatSharedTrack != null && activeEditTarget == null
            if (target == null) {
                if (activeEditTarget == null) {
                    replyPreviewBar.visibility = View.GONE
                }
                btnMiniReplyBadge.visibility = View.GONE
                etMsg.hint = "Message ${friend.name}... (or @NovaAI)"
            } else {
                replyAccentStrip.visibility = View.VISIBLE
                ivEditBannerGlyph.visibility = View.GONE
                val isPartial = activeReplyCustomQuote != null
                tvReplyTitle.text = if (isPartial) "Quoting ${resolveReplySenderLabel(target)}" else "Replying to ${resolveReplySenderLabel(target)}"
                tvReplySub.text = activeReplyCustomQuote?.let { "\"$it\"" } ?: resolveReplyPreviewLine(target)
                if (songBarActive) {
                    // Shared Song Control Bar stays in reply slot — show ONLY the compact Reply icon on the side!
                    replyPreviewBar.visibility = View.GONE
                    btnMiniReplyBadge.visibility = View.VISIBLE
                    btnMiniReplyBadge.scaleX = 0.72f; btnMiniReplyBadge.scaleY = 0.72f
                    btnMiniReplyBadge.animate().scaleX(1f).scaleY(1f).setDuration(155L).setInterpolator(OvershootInterpolator(1.5f)).start()
                    etMsg.hint = "Reply to ${resolveReplySenderLabel(target)}..."
                } else {
                    btnMiniReplyBadge.visibility = View.GONE
                    replyPreviewBar.visibility = View.VISIBLE
                    replyPreviewBar.alpha = 0f
                    replyPreviewBar.translationY = dp(8).toFloat()
                    replyPreviewBar.animate().alpha(1f).translationY(0f).setDuration(145L).setInterpolator(DecelerateInterpolator()).start()
                }
                if (openKeyboard) {
                    if (emojiTrayOpen) {
                        emojiTrayOpen = false
                        emojiTrayCard.animate().cancel()
                        floatingBottomWrap.animate().cancel()
                        emojiTrayCard.visibility = View.GONE
                        emojiTrayCard.translationY = 0f
                        emojiTrayCard.alpha = 1f
                        floatingBottomWrap.translationY = 0f
                        syncEmojiToggleIconCb?.invoke()
                        syncBottomDockInsets()
                    }
                    etMsg.requestFocus()
                    try {
                        val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                        imm?.showSoftInput(etMsg, InputMethodManager.SHOW_IMPLICIT)
                    } catch (_: Throwable) {}
                }
            }
            syncComposerMergedChrome()
            updateMsgListBottomPadding()
        }
        btnMiniReplyBadge.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            setReplyTarget(null, openKeyboard = false)
            Toast.makeText(activity, "Reply cancelled", Toast.LENGTH_SHORT).show()
        }
        btnReplyCancel.setOnClickListener {
            if (activeEditTarget != null) cancelInlineEditMessage(restoreDraft = true)
            else setReplyTarget(null, openKeyboard = false)
        }

        var lastStickerSuggestKey = ""
        var dismissedStickerSuggestKey = ""
        fun hideEmojiStickerSuggestions() {
            lastStickerSuggestKey = ""
            if (stickerSuggestCard.visibility != View.GONE) {
                stickerSuggestCard.visibility = View.GONE
                stickerSuggestRow.removeAllViews()
                updateMsgListBottomPadding()
            }
        }
        btnCloseStickerSuggest.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            dismissedStickerSuggestKey = lastStickerSuggestKey
            hideEmojiStickerSuggestions()
        }

        fun refreshEmojiStickerSuggestions(rawInput: String) {
            if (rawInput.isBlank()) dismissedStickerSuggestKey = ""
            if (emojiTrayOpen || rawInput.isBlank() || !containsPossibleEmojiChar(rawInput)) {
                hideEmojiStickerSuggestions()
                return
            }
            val trimmed = rawInput.trim()
            val isPureShort = countPureShortEmojiMessage(trimmed) in 1..2
            val tailToken = rawInput.substringAfterLast(' ').substringAfterLast('\n').trim()
            val triggerStr = when {
                isPureShort -> trimmed
                tailToken.length <= 6 && containsPossibleEmojiChar(tailToken) -> tailToken
                else -> ""
            }
            if (triggerStr.isBlank()) {
                hideEmojiStickerSuggestions()
                return
            }
            if (triggerStr == dismissedStickerSuggestKey) return
            if (triggerStr == lastStickerSuggestKey && stickerSuggestCard.visibility == View.VISIBLE) return
            val matches = findStickersMatchingEmojiInput(activity, triggerStr, 18)
            if (matches.isEmpty()) {
                hideEmojiStickerSuggestions()
                return
            }
            lastStickerSuggestKey = triggerStr
            stickerSuggestRow.removeAllViews()
            for ((_, item) in matches) {
                val sf = java.io.File(item.filePath)
                if (!sf.exists()) continue
                val cell = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(64), dp(64)).apply { marginEnd = dp(6) }
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(if (isLight) Color.parseColor("#EEF3FA") else Color.parseColor("#1A2234"))
                    }
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                    isFocusable = false; isFocusableInTouchMode = false
                    setOnClickListener {
                        val rRef = activeReplyTarget
                        val rQ = activeReplyCustomQuote
                        if (rRef != null || rQ != null) setReplyTarget(null, openKeyboard = false)
                        if (isPureShort) {
                            etMsg.text?.clear()
                            setChatDraftFor(activity, friend.uid, "")
                        } else {
                            val curEd = etMsg.text
                            if (curEd != null) {
                                val curS = curEd.toString()
                                val idxTail = curS.lastIndexOf(triggerStr)
                                if (idxTail >= 0) curEd.delete(idxTail, (idxTail + triggerStr.length).coerceAtMost(curEd.length))
                            }
                        }
                        syncComposerActionGlyph()
                        hideEmojiStickerSuggestions()
                        playChatSoundFx(activity, isSend = true)
                        uploadAndSendStickerFileToFriend(
                            activity = activity,
                            friend = friend,
                            stickerFile = sf,
                            replyToId = rRef?.id.orEmpty(),
                            replyToSender = rRef?.let { resolveReplySenderLabel(it) }.orEmpty(),
                            replyToPreview = rQ ?: rRef?.let { resolveReplyPreviewLine(it) }.orEmpty(),
                            replyIsQuote = rQ != null,
                            knownHash = item.hash,
                            knownCloudUrl = item.cloudUrl,
                            skipOpenChatNotify = true,
                            onInstantMsgCreated = { sentMsg -> appendSentMsgHook?.invoke(sentMsg) }
                        )
                    }
                }
                val ivS = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
                loadStickerIntoImageView(activity, sf, ivS, 140)
                cell.addView(ivS)
                springTap(cell, 0.86f)
                stickerSuggestRow.addView(cell)
            }
            if (stickerSuggestRow.childCount == 0) {
                hideEmojiStickerSuggestions()
                return
            }
            if (stickerSuggestCard.visibility != View.VISIBLE) {
                stickerSuggestCard.visibility = View.VISIBLE
                stickerSuggestCard.alpha = 0f
                stickerSuggestCard.translationY = dp(10).toFloat()
                stickerSuggestCard.animate().alpha(1f).translationY(0f).setDuration(140L).setInterpolator(DecelerateInterpolator()).start()
                updateMsgListBottomPadding()
            }
        }

        var openTelegramAttachSheetFn: ((List<Uri>, ((List<Uri>) -> Unit)?) -> Unit)? = null

        fun openQuickShareSongSheet() = uiCtx.openQuickShareSongSheet()

        fun openFullScreenLiveCameraDialog(onCaptured: (Uri, (() -> Unit)?) -> Unit) = uiCtx.openFullScreenLiveCameraDialog(onCaptured)

        fun openMediaSendPreviewDialog(initialUris: List<Uri>, onShownCleanup: (() -> Unit)? = null) = uiCtx.openMediaSendPreviewDialog(initialUris, onShownCleanup)

        fun openAttachMediaSheet(existingUris: List<Uri> = emptyList(), onAddMoreResult: ((List<Uri>) -> Unit)? = null) = uiCtx.openAttachMediaSheet(existingUris, onAddMoreResult)
        openTelegramAttachSheetFn = { exist, cb -> openAttachMediaSheet(exist, cb) }
        btnAttachMedia.setOnClickListener { openAttachMediaSheet() }

        aiMentionSuggestPill.setOnClickListener {
            val ed = etMsg.text ?: return@setOnClickListener
            val curStr = ed.toString()
            val sel = etMsg.selectionStart.coerceIn(0, curStr.length)
            val atPos = curStr.lastIndexOf('@', (sel - 1).coerceAtLeast(0))
            val insertTxt = "@NovaAI "
            if (atPos >= 0) {
                ed.replace(atPos, sel, insertTxt)
            } else {
                ed.insert(sel, insertTxt)
            }
            aiMentionSuggestPill.visibility = View.GONE
            etMsg.requestFocus()
        }

        fun syncEmojiToggleIcon() {
            val rc = resolveChatChromeStyle(activeChatBubbleCfg, isLight, hasSubBanner = false, focused = false)
            if (rc.enabled) {
                btnEmojiToggle.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (emojiTrayOpen) Color.argb(42, Color.red(rc.accentColor), Color.green(rc.accentColor), Color.blue(rc.accentColor)) else rc.btnFillColor)
                    setStroke(dp(1), if (emojiTrayOpen) rc.accentColor else rc.btnStrokeColor)
                }
                ivEmojiToggle.setImageDrawable(
                    FzGlyph(if (emojiTrayOpen) "keyboard" else "smiley", if (emojiTrayOpen) rc.accentColor else rc.iconTintColor)
                )
            } else {
                btnEmojiToggle.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (emojiTrayOpen) Color.argb(34, 37, 99, 235) else colIconPillBg())
                }
                ivEmojiToggle.setImageDrawable(
                    FzGlyph(if (emojiTrayOpen) "keyboard" else "smiley", if (emojiTrayOpen) ACCENT_BLUE else colIconTint())
                )
            }
        }
        syncEmojiToggleIconCb = { syncEmojiToggleIcon() }

        fun showGlassConfirmSheet(
            title: String,
            subtitle: String,
            confirmLabel: String,
            confirmBg: Int,
            confirmTextCol: Int,
            onConfirm: () -> Unit
        ) {
            val cDlg = Dialog(activity)
            cDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    if (isLight) intArrayOf(Color.parseColor("#FCFFFFFF"), Color.parseColor("#FCF4F7FC"))
                    else intArrayOf(Color.parseColor("#F8141B2B"), Color.parseColor("#FC090D16"))
                ).apply {
                    cornerRadius = dp(22).toFloat()
                    setStroke(dp(1), colHeaderStroke())
                }
                setPadding(dp(18), dp(16), dp(18), dp(16))
            }
            card.addView(TextView(activity).apply { text = title; setTextColor(colTextPrimary()); textSize = 16.5f; setTypeface(null, Typeface.BOLD) })
            card.addView(TextView(activity).apply { text = subtitle; setTextColor(colTextSub()); textSize = 12.6f; setPadding(0, dp(6), 0, dp(16)) })
            val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            val btnCan = TextView(activity).apply {
                text = "Cancel"; gravity = Gravity.CENTER; setTextColor(colTextPrimary()); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(colIconPillBg()) }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                setOnClickListener { cDlg.dismiss() }
            }
            val btnOk = TextView(activity).apply {
                text = confirmLabel; gravity = Gravity.CENTER; setTextColor(confirmTextCol); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(confirmBg) }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { cDlg.dismiss(); onConfirm() }
            }
            springTap(btnCan, 0.94f); springTap(btnOk, 0.94f)
            row.addView(btnCan); row.addView(btnOk)
            card.addView(row)
            cDlg.setContentView(card)
            cDlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setGravity(Gravity.CENTER)
                setLayout((activity.resources.displayMetrics.widthPixels * 0.84f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
                setDimAmount(0.55f)
            }
            cDlg.show()
        }

        var activeTrayMode = "EMOJI" // EMOJI | GIF | STICKER
        var activeEmojiSearchQ = ""
        var cachedTrayLight: Boolean? = null
        var stickerTabDirty = true
        var emojiTabBuilt = false
        var gifTabBuilt = false
        var stickerTabBuilt = false
        var emojiRecentDirty = false
        var trayShellBuilt = false

        val trayContentHost = FrameLayout(activity).apply {
            setPadding(dp(8), dp(6), dp(8), 0)
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val emojiTabWrap = FrameLayout(activity).apply {
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val gifTabWrap = FrameLayout(activity).apply {
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val stickerTabWrap = FrameLayout(activity).apply {
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val traySegBtns = LinkedHashMap<String, TextView>()
        val trayRightBtnSlots = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL or Gravity.END)
        }
        var trayBackspaceBtn: View? = null
        var trayGifGearBtn: View? = null
        var trayPackGearBtn: View? = null
        var refreshEmojiListCb: (() -> Unit)? = null
        var populateEmojiTrayCb: (() -> Unit)? = null
        var setEmojiTrayVisibleCb: ((Boolean, Boolean) -> Unit)? = null

        fun launchAddStickerPhotoPicker(targetPackId: String = "") {
            val trigger = mediaPickerLauncherHook
            if (trigger == null) {
                Toast.makeText(activity, "Photo picker ready after reopening app", Toast.LENGTH_SHORT).show()
                return
            }
            prewarmCloudinaryUploadConnectionAsync()
            pendingMediaPickerTarget = friend to { uris ->
                val firstU = uris.firstOrNull() ?: return@to
                openStickerCreatorDialog(activity, firstU, defaultPackId = targetPackId) { outStk, sendNow ->
                    stickerTabDirty = true
                    stickerTabBuilt = false
                    prewarmStickerThumbsAsync(activity, 220)
                    if (activeTrayMode == "STICKER" && emojiTrayOpen) {
                        populateEmojiTrayCb?.invoke()
                    }
                    if (sendNow) {
                        val rRef = activeReplyTarget
                        val rQ = activeReplyCustomQuote
                        if (rRef != null || rQ != null) setReplyTarget(null, openKeyboard = false)
                        playChatSoundFx(activity, isSend = true)
                        uploadAndSendStickerFileToFriend(
                            activity = activity,
                            friend = friend,
                            stickerFile = outStk,
                            replyToId = rRef?.id.orEmpty(),
                            replyToSender = rRef?.let { resolveReplySenderLabel(it) }.orEmpty(),
                            replyToPreview = rQ ?: rRef?.let { resolveReplyPreviewLine(it) }.orEmpty(),
                            replyIsQuote = rQ != null,
                            skipOpenChatNotify = true,
                            onInstantMsgCreated = { sentMsg -> appendSentMsgHook?.invoke(sentMsg) }
                        )
                    } else {
                        Toast.makeText(activity, "Sticker saved to your pack!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            trigger.invoke(arrayOf("image/*", "video/*"))
        }

        fun launchImportStickerZipFlow() {
            val trigger = mediaPickerLauncherHook
            if (trigger == null) {
                Toast.makeText(activity, "File picker ready after reopening app", Toast.LENGTH_SHORT).show()
                return
            }
            openImportStickerZipDialog(activity, isLight) { autoCropWatermark ->
                pendingMediaPickerTarget = friend to { uris ->
                    val zipUri = uris.firstOrNull() ?: return@to
                    Toast.makeText(activity, "Extracting sticker pack ZIP...", Toast.LENGTH_SHORT).show()
                    importStickerPackFromZipUri(
                        ctx = activity,
                        zipUri = zipUri,
                        autoCropAiWatermark = autoCropWatermark,
                        onProgress = null
                    ) { pack, count, err ->
                        if (pack != null && count > 0) {
                            stickerTabDirty = true
                            stickerTabBuilt = false
                            if (activeTrayMode == "STICKER" && emojiTrayOpen) {
                                populateEmojiTrayCb?.invoke()
                            }
                            Toast.makeText(activity, "Imported '${pack.name}' ($count stickers)", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(activity, err ?: "Failed to import ZIP pack", Toast.LENGTH_LONG).show()
                        }
                    }
                }
                trigger.invoke(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
            }
        }

        fun styleTraySwitcherBar() {
            for ((k, tv) in traySegBtns) {
                val sel = activeTrayMode == k
                tv.setTextColor(if (sel) Color.WHITE else colTextSub())
                tv.setTypeface(null, if (sel) Typeface.BOLD else Typeface.NORMAL)
                tv.background = if (sel) GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(if (isLight) ACCENT_BLUE else Color.parseColor("#33415C"))
                } else null
            }
            trayBackspaceBtn?.visibility = if (activeTrayMode == "EMOJI") View.VISIBLE else View.GONE
            trayGifGearBtn?.visibility = if (activeTrayMode == "GIF") View.VISIBLE else View.GONE
            trayPackGearBtn?.visibility = if (activeTrayMode == "STICKER") View.VISIBLE else View.GONE
        }

        fun buildEmojiTabOnce() {
            emojiTabWrap.removeAllViews()
            emojiTabBuilt = true
            emojiRecentDirty = false

            val emRoot = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            }

            val railRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(2), dp(2), dp(2), dp(4))
            }
            val railScroll = HorizontalScrollView(activity).apply {
                isHorizontalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(38)).apply {
                    bottomMargin = dp(4)
                }
                addView(railRow)
            }
            emRoot.addView(railScroll)

            val srBox = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(colIconPillBg())
                }
                setPadding(dp(11), dp(5), dp(10), dp(5))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(5)
                }
            }
            srBox.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(8) }
                setImageDrawable(FzGlyph("search", colTextSub()))
            })
            val etEmSearch = EditText(activity).apply {
                setText(activeEmojiSearchQ)
                hint = "Search 1,290+ emojis..."
                setHintTextColor(colTextSub()); setTextColor(colTextPrimary())
                textSize = 12.8f; setSingleLine(true); background = null
                setPadding(0, dp(2), 0, dp(2))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val btnEmClear = TextView(activity).apply {
                text = "✕"; setTextColor(colTextSub()); textSize = 12f
                visibility = if (activeEmojiSearchQ.isNotEmpty()) View.VISIBLE else View.GONE
                setPadding(dp(6), dp(2), dp(4), dp(2))
                setOnClickListener { etEmSearch.setText("") }
            }
            srBox.addView(etEmSearch)
            srBox.addView(btnEmClear)
            emRoot.addView(srBox)

            val cols = 8
            val emojiRows = ArrayList<EmojiListItem>(240)
            val catStartPos = LinkedHashMap<String, Int>()
            val railBtns = LinkedHashMap<String, Pair<FrameLayout, Pair<ImageView, String>>>()
            var activeCatId = ""
            var ignoreEmojiScrollSyncUntilMs = 0L

            fun glyphForEmojiCategory(catId: String): String = when (catId) {
                "RECENT" -> "clock"
                "PEOPLE" -> "ecat_people"
                "ANIMALS" -> "ecat_animals"
                "FOOD" -> "ecat_food"
                "ACTIVITY" -> "ecat_activity"
                "TRAVEL" -> "ecat_travel"
                "OBJECTS" -> "ecat_objects"
                "SYMBOLS" -> "ecat_symbols"
                "FLAGS" -> "ecat_flags"
                else -> "ecat_people"
            }

            fun highlightEmojiRail(cid: String, scrollRail: Boolean = true) {
                if (cid == activeCatId) return
                activeCatId = cid
                for ((k, entry) in railBtns) {
                    val box = entry.first
                    val iv = entry.second.first
                    val gKind = entry.second.second
                    val sel = k == cid
                    box.background = if (sel) GradientDrawable().apply {
                        cornerRadius = dp(11).toFloat()
                        setColor(Color.argb(if (isLight) 34 else 46, 59, 130, 246))
                    } else null
                    iv.setImageDrawable(FzGlyph(gKind, if (sel) ACCENT_SKY else colTextSub()))
                    if (sel && scrollRail) {
                        railScroll.post {
                            val tx = (box.left - (railScroll.width / 2) + (box.width / 2)).coerceAtLeast(0)
                            railScroll.smoothScrollTo(tx, 0)
                        }
                    }
                }
            }

            fun rebuildEmojiRowsData() {
                emojiRows.clear()
                catStartPos.clear()
                val q = activeEmojiSearchQ.trim().lowercase(Locale.ENGLISH)
                if (q.isNotEmpty()) {
                    val hits = ArrayList<String>()
                    val seen = HashSet<String>()
                    for (cat in EMOJI_CATEGORIES) {
                        for ((em, kw) in cat.emojis) {
                            if ((kw.contains(q) || em.contains(q)) && seen.add(em)) hits.add(em)
                        }
                    }
                    if (hits.isNotEmpty()) {
                        emojiRows.add(EmojiListItem.Header("SEARCH", "Results (${hits.size})"))
                        var i = 0
                        while (i < hits.size) {
                            emojiRows.add(EmojiListItem.Row("SEARCH", hits.subList(i, minOf(i + cols, hits.size)).toList()))
                            i += cols
                        }
                    }
                    return
                }
                val recents = getRecentEmojis(activity, 32)
                if (recents.isNotEmpty()) {
                    catStartPos["RECENT"] = emojiRows.size
                    emojiRows.add(EmojiListItem.Header("RECENT", "Recently Used"))
                    var i = 0
                    while (i < recents.size) {
                        emojiRows.add(EmojiListItem.Row("RECENT", recents.subList(i, minOf(i + cols, recents.size)).toList()))
                        i += cols
                    }
                }
                for (cat in EMOJI_CATEGORIES) {
                    catStartPos[cat.id] = emojiRows.size
                    emojiRows.add(EmojiListItem.Header(cat.id, cat.title))
                    val emList = cat.emojis.map { it.first }
                    var i = 0
                    while (i < emList.size) {
                        emojiRows.add(EmojiListItem.Row(cat.id, emList.subList(i, minOf(i + cols, emList.size)).toList()))
                        i += cols
                    }
                }
            }

            val emojiListView = android.widget.ListView(activity).apply {
                divider = null
                dividerHeight = 0
                selector = ColorDrawable(Color.TRANSPARENT)
                cacheColorHint = Color.TRANSPARENT
                isVerticalScrollBarEnabled = false
                clipToPadding = false
                overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
                setPadding(0, dp(2), 0, dp(64) + lastNavBottom)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            val tvEmEmpty = TextView(activity).apply {
                text = "No matching emojis"
                setTextColor(colTextSub()); textSize = 12.6f; gravity = Gravity.CENTER
                visibility = View.GONE
                setPadding(0, dp(36), 0, dp(36))
            }

            val emojiAdapter = object : android.widget.BaseAdapter() {
                override fun getCount(): Int = emojiRows.size
                override fun getItem(position: Int): Any = emojiRows[position]
                override fun getItemId(position: Int): Long = position.toLong()
                override fun getViewTypeCount(): Int = 2
                override fun getItemViewType(position: Int): Int = if (emojiRows[position] is EmojiListItem.Header) 0 else 1
                override fun isEnabled(position: Int): Boolean = false

                override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                    return when (val item = emojiRows[position]) {
                        is EmojiListItem.Header -> {
                            val tv = (convertView as? TextView) ?: TextView(activity).apply {
                                textSize = 11.4f
                                setTypeface(null, Typeface.BOLD)
                                setPadding(dp(6), dp(9), dp(6), dp(4))
                                layoutParams = android.widget.AbsListView.LayoutParams(
                                    android.widget.AbsListView.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT
                                )
                            }
                            tv.text = item.title
                            tv.setTextColor(colTextSub())
                            tv
                        }
                        is EmojiListItem.Row -> {
                            val rv = (convertView as? EmojiGridRowView) ?: EmojiGridRowView(activity, cols).apply {
                                layoutParams = android.widget.AbsListView.LayoutParams(
                                    android.widget.AbsListView.LayoutParams.MATCH_PARENT,
                                    dp(44)
                                )
                                onEmojiTap = { uni ->
                                    val ed = etMsg.text
                                    if (ed != null) {
                                        val st = etMsg.selectionStart
                                        val en = etMsg.selectionEnd
                                        if (st < 0 || en < 0) ed.append(uni)
                                        else ed.replace(minOf(st, en), maxOf(st, en), uni)
                                    }
                                    recordRecentEmoji(activity, uni)
                                    emojiRecentDirty = true
                                }
                            }
                            rv.syncEmojiTypeface(activity)
                            rv.rowEmojis = item.emojis
                            rv
                        }
                    }
                }
            }
            emojiListView.adapter = emojiAdapter

            fun buildRailIcon(catId: String) {
                val gKind = glyphForEmojiCategory(catId)
                val iv = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
                    setImageDrawable(FzGlyph(gKind, colTextSub()))
                }
                val box = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(38), dp(34)).apply { marginEnd = dp(4) }
                    addView(iv)
                    setOnClickListener {
                        if (etEmSearch.text.isNotEmpty()) etEmSearch.setText("")
                        val pos = catStartPos[catId] ?: return@setOnClickListener
                        ignoreEmojiScrollSyncUntilMs = System.currentTimeMillis() + 440L
                        highlightEmojiRail(catId, scrollRail = true)
                        emojiListView.setSelectionFromTop(pos, 0)
                    }
                }
                springTap(box, 0.86f)
                railBtns[catId] = box to (iv to gKind)
                railRow.addView(box)
            }
            buildRailIcon("RECENT")
            for (cat in EMOJI_CATEGORIES) {
                buildRailIcon(cat.id)
            }

            emojiListView.setOnScrollListener(object : android.widget.AbsListView.OnScrollListener {
                override fun onScrollStateChanged(view: android.widget.AbsListView?, scrollState: Int) {
                    if (scrollState == android.widget.AbsListView.OnScrollListener.SCROLL_STATE_TOUCH_SCROLL) {
                        ignoreEmojiScrollSyncUntilMs = 0L
                    }
                }
                override fun onScroll(view: android.widget.AbsListView?, firstVisibleItem: Int, visibleItemCount: Int, totalItemCount: Int) {
                    if (activeEmojiSearchQ.isNotBlank() || firstVisibleItem !in emojiRows.indices) return
                    if (System.currentTimeMillis() < ignoreEmojiScrollSyncUntilMs) return
                    var effIdx = firstVisibleItem
                    val firstChild = view?.getChildAt(0)
                    if (firstChild != null && firstChild.bottom <= dp(14) && (firstVisibleItem + 1) in emojiRows.indices) {
                        effIdx = firstVisibleItem + 1
                    }
                    val cid = when (val item = emojiRows[effIdx]) {
                        is EmojiListItem.Header -> item.catId
                        is EmojiListItem.Row -> item.catId
                    }
                    if (cid in railBtns) highlightEmojiRail(cid, scrollRail = true)
                }
            })

            refreshEmojiListCb = {
                rebuildEmojiRowsData()
                emojiAdapter.notifyDataSetChanged()
                tvEmEmpty.visibility = if (emojiRows.isEmpty()) View.VISIBLE else View.GONE
                emojiListView.visibility = if (emojiRows.isEmpty()) View.GONE else View.VISIBLE
            }
            refreshEmojiListCb?.invoke()
            activeCatId = ""
            val initialCat = if (catStartPos.containsKey("RECENT")) "RECENT" else EMOJI_CATEGORIES.first().id
            highlightEmojiRail(initialCat, scrollRail = false)

            etEmSearch.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                    activeEmojiSearchQ = s?.toString().orEmpty()
                    btnEmClear.visibility = if (activeEmojiSearchQ.isNotEmpty()) View.VISIBLE else View.GONE
                    refreshEmojiListCb?.invoke()
                    if (emojiRows.isNotEmpty()) emojiListView.setSelection(0)
                }
                override fun afterTextChanged(s: Editable?) {}
            })

            emRoot.addView(tvEmEmpty)
            emRoot.addView(emojiListView)
            emojiTabWrap.addView(emRoot)
        }

        fun buildStickerTabOnce() {
            stickerTabWrap.removeAllViews()
            stickerTabBuilt = true
            stickerTabDirty = false

            val stkRoot = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            }
            val allPacks = getAllStickerPacks(activity)
            val favItems = getFavoriteStickerItems(activity)
            val recentItems = getRecentStickerItems(activity, 20)

            val packRailRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(2), dp(1), dp(2), dp(4))
            }
            val packRailScroll = HorizontalScrollView(activity).apply {
                isHorizontalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)).apply {
                    bottomMargin = dp(4)
                }
                addView(packRailRow)
            }
            stkRoot.addView(packRailScroll)

            val scStk = ScrollView(activity).apply {
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            val gCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(2), dp(2), dp(2), dp(66) + lastNavBottom)
            }
            scStk.addView(gCol)
            stkRoot.addView(scStk)

            val sectionTargets = ArrayList<Pair<String, View>>()
            val railIndicators = LinkedHashMap<String, FrameLayout>()
            var activeRailKey = ""

            fun highlightRailKey(key: String, scrollRail: Boolean = true) {
                if (key == activeRailKey) return
                activeRailKey = key
                for ((k, box) in railIndicators) {
                    val isAct = k == key
                    box.background = GradientDrawable().apply {
                        cornerRadius = dp(11).toFloat()
                        setColor(if (isAct) Color.argb(44, 59, 130, 246) else Color.TRANSPARENT)
                        if (isAct) setStroke(dp(1), Color.parseColor("#883B82F6"))
                    }
                    if (isAct && scrollRail) {
                        packRailScroll.post {
                            val targetX = (box.left - (packRailScroll.width / 2) + (box.width / 2)).coerceAtLeast(0)
                            packRailScroll.smoothScrollTo(targetX, 0)
                        }
                    }
                }
            }

            fun jumpToStickerSection(key: String) {
                val targetV = sectionTargets.firstOrNull { it.first == key }?.second ?: return
                highlightRailKey(key, scrollRail = true)
                scStk.smoothScrollTo(0, (targetV.top - dp(4)).coerceAtLeast(0))
            }

            fun addRailGlyphBtn(key: String, glyph: String, tint: Int, onClick: () -> Unit) {
                val box = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(4) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                        setImageDrawable(FzGlyph(glyph, tint))
                    })
                    setOnClickListener { onClick() }
                }
                springTap(box, 0.86f)
                if (key.isNotBlank()) railIndicators[key] = box
                packRailRow.addView(box)
            }

            addRailGlyphBtn("", "plus", GREEN) {
                openStickerPacksManagerSheet(
                    activity = activity,
                    lightMode = isLight,
                    onSharePack = { pk ->
                        playChatSoundFx(activity, isSend = true)
                        uploadAndSendStickerPackToFriend(activity, friend, pk)
                    },
                    onAddStickerToPack = { pk -> launchAddStickerPhotoPicker(pk.id) },
                    onImportZip = { launchImportStickerZipFlow() },
                    onChanged = {
                        stickerTabDirty = true
                        prewarmStickerThumbsAsync(activity, 220)
                        if (activeTrayMode == "STICKER" && emojiTrayOpen) buildStickerTabOnce()
                    }
                )
            }
            val zipRailBtn = TextView(activity).apply {
                text = "ZIP"
                setTextColor(Color.WHITE); textSize = 10.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(36)).apply { marginEnd = dp(4) }
                background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(Color.parseColor("#8B5CF6")) }
                setOnClickListener { launchImportStickerZipFlow() }
            }.also { springTap(it, 0.88f) }
            packRailRow.addView(zipRailBtn)
            if (favItems.isNotEmpty()) {
                addRailGlyphBtn("SEC_FAV", "star_filled", Color.parseColor("#F59E0B")) { jumpToStickerSection("SEC_FAV") }
            }
            if (recentItems.isNotEmpty()) {
                addRailGlyphBtn("SEC_REC", "clock", ACCENT_SKY) { jumpToStickerSection("SEC_REC") }
            }

            val packRailStartIdx = packRailRow.childCount
            val nonEmptyRailPacks = allPacks.filter { it.items.isNotEmpty() }
            val railSlotStepPx = dp(40).toFloat()

            for (pk in nonEmptyRailPacks) {
                val coverFile = pk.items.firstOrNull()?.filePath?.let { java.io.File(it) }?.takeIf { it.exists() }
                val box = FrameLayout(activity).apply {
                    tag = pk.id
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(4) }
                    setPadding(dp(3), dp(3), dp(3), dp(3))
                }
                val ivCov = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(8).toFloat()) }
                    }
                    clipToOutline = true
                }
                if (coverFile != null) loadStickerIntoImageView(activity, coverFile, ivCov, 220)
                else ivCov.setImageDrawable(FzGlyph("sticker_add", colIconTint()))
                box.addView(ivCov)

                // 144Hz Hold & Drag Left/Right Reorder (Zero conflict with tap or HorizontalScrollView!)
                var holdArmed = false
                var isDraggingPack = false
                var downRawX = 0f
                var downRawY = 0f
                var anchorRawX = 0f
                var origPackIdx = -1
                var curPackIdx = -1
                val holdTrigger = Runnable {
                    if (!holdArmed || !box.isAttachedToWindow) return@Runnable
                    val curChildIdx = packRailRow.indexOfChild(box)
                    if (curChildIdx < packRailStartIdx) return@Runnable
                    isDraggingPack = true
                    origPackIdx = curChildIdx - packRailStartIdx
                    curPackIdx = origPackIdx
                    anchorRawX = downRawX
                    packRailScroll.requestDisallowInterceptTouchEvent(true)
                    box.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    box.animate().cancel()
                    box.elevation = dp(10).toFloat()
                    box.background = GradientDrawable().apply {
                        cornerRadius = dp(11).toFloat()
                        setColor(Color.argb(68, 56, 189, 248))
                        setStroke(dp(2), Color.parseColor("#38BDF8"))
                    }
                    box.animate().scaleX(1.22f).scaleY(1.22f).setDuration(120L).setInterpolator(OvershootInterpolator(1.6f)).start()
                }
                box.setOnTouchListener { v, ev ->
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downRawX = ev.rawX; downRawY = ev.rawY
                            anchorRawX = ev.rawX
                            holdArmed = true
                            isDraggingPack = false
                            v.animate().cancel()
                            v.animate().scaleX(0.88f).scaleY(0.88f).setDuration(60L).start()
                            mainHandler.removeCallbacks(holdTrigger)
                            if (nonEmptyRailPacks.size > 1) {
                                mainHandler.postDelayed(holdTrigger, 220L)
                            }
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (!isDraggingPack) {
                                if (kotlin.math.abs(ev.rawX - downRawX) > dp(8) || kotlin.math.abs(ev.rawY - downRawY) > dp(10)) {
                                    holdArmed = false
                                    mainHandler.removeCallbacks(holdTrigger)
                                    v.animate().scaleX(1f).scaleY(1f).setDuration(90L).start()
                                    return@setOnTouchListener false
                                }
                                return@setOnTouchListener true
                            }
                            val dx = ev.rawX - anchorRawX
                            v.translationX = dx
                            val maxPackIdx = (packRailRow.childCount - 1) - packRailStartIdx
                            if (dx > railSlotStepPx * 0.62f && curPackIdx < maxPackIdx) {
                                val nextChildIdx = packRailStartIdx + curPackIdx + 1
                                val neighbor = packRailRow.getChildAt(nextChildIdx)
                                packRailRow.removeViewAt(packRailStartIdx + curPackIdx)
                                packRailRow.addView(v, nextChildIdx)
                                curPackIdx++
                                anchorRawX += railSlotStepPx
                                v.translationX = ev.rawX - anchorRawX
                                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                neighbor?.let { nb ->
                                    nb.translationX = railSlotStepPx
                                    nb.animate().translationX(0f).setDuration(115L).setInterpolator(DecelerateInterpolator()).start()
                                }
                            } else if (dx < -railSlotStepPx * 0.62f && curPackIdx > 0) {
                                val prevChildIdx = packRailStartIdx + curPackIdx - 1
                                val neighbor = packRailRow.getChildAt(prevChildIdx)
                                packRailRow.removeViewAt(packRailStartIdx + curPackIdx)
                                packRailRow.addView(v, prevChildIdx)
                                curPackIdx--
                                anchorRawX -= railSlotStepPx
                                v.translationX = ev.rawX - anchorRawX
                                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                neighbor?.let { nb ->
                                    nb.translationX = -railSlotStepPx
                                    nb.animate().translationX(0f).setDuration(115L).setInterpolator(DecelerateInterpolator()).start()
                                }
                            }
                            // Gentle edge auto-scroll when dragging near left/right edge of the rail
                            val loc = IntArray(2)
                            packRailScroll.getLocationOnScreen(loc)
                            val relX = ev.rawX - loc[0]
                            if (relX > packRailScroll.width - dp(38)) packRailScroll.smoothScrollBy(dp(18), 0)
                            else if (relX < dp(38)) packRailScroll.smoothScrollBy(-dp(18), 0)
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            holdArmed = false
                            mainHandler.removeCallbacks(holdTrigger)
                            if (isDraggingPack) {
                                isDraggingPack = false
                                packRailScroll.requestDisallowInterceptTouchEvent(false)
                                v.elevation = 0f
                                v.animate().scaleX(1f).scaleY(1f).translationX(0f).setDuration(140L).setInterpolator(DecelerateInterpolator()).start()
                                val movedIdx = curPackIdx
                                if (movedIdx >= 0 && movedIdx != origPackIdx) {
                                    reorderStickerPackToIndex(activity, pk.id, movedIdx)
                                    Toast.makeText(activity, "Moved '${pk.name}'", Toast.LENGTH_SHORT).show()
                                    mainHandler.postDelayed({
                                        if (dlg.isShowing && activeTrayMode == "STICKER" && emojiTrayOpen) {
                                            buildStickerTabOnce()
                                        }
                                    }, 150L)
                                } else {
                                    highlightRailKey("PACK_${pk.id}", scrollRail = false)
                                }
                            } else {
                                v.animate().scaleX(1f).scaleY(1f).setDuration(120L).setInterpolator(OvershootInterpolator(1.5f)).start()
                                if (ev.actionMasked == MotionEvent.ACTION_UP &&
                                    kotlin.math.abs(ev.rawX - downRawX) <= dp(10) &&
                                    kotlin.math.abs(ev.rawY - downRawY) <= dp(10)
                                ) {
                                    jumpToStickerSection("PACK_${pk.id}")
                                }
                            }
                            true
                        }
                        else -> false
                    }
                }
                railIndicators["PACK_${pk.id}"] = box
                packRailRow.addView(box)
            }

            fun sendStickerItemFast(item: StickerPackItem) {
                val sf = java.io.File(item.filePath)
                if (!sf.exists()) return
                val rRef = activeReplyTarget
                val rQ = activeReplyCustomQuote
                if (rRef != null || rQ != null) setReplyTarget(null, openKeyboard = false)
                uploadAndSendStickerFileToFriend(
                    activity = activity,
                    friend = friend,
                    stickerFile = sf,
                    replyToId = rRef?.id.orEmpty(),
                    replyToSender = rRef?.let { resolveReplySenderLabel(it) }.orEmpty(),
                    replyToPreview = rQ ?: rRef?.let { resolveReplyPreviewLine(it) }.orEmpty(),
                    replyIsQuote = rQ != null,
                    knownHash = item.hash,
                    knownCloudUrl = item.cloudUrl,
                    skipOpenChatNotify = true,
                    onInstantMsgCreated = { sentMsg -> appendSentMsgHook?.invoke(sentMsg) }
                )
                rootFrame.post { playChatSoundFx(activity, isSend = true) }
            }

            fun makeStickerCell(item: StickerPackItem, ownerPackId: String?): FrameLayout {
                val sf = java.io.File(item.filePath)
                val cell = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(64), 1f).apply { marginEnd = dp(3); marginStart = dp(3) }
                    background = GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(if (isLight) Color.parseColor("#F1F5F9") else Color.parseColor("#161E2F"))
                    }
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                    setOnClickListener { sendStickerItemFast(item) }
                    setOnLongClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        val pvDlg = Dialog(activity)
                        pvDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
                        val pvRoot = FrameLayout(activity).apply {
                            setBackgroundColor(Color.parseColor("#88050810"))
                            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                            setOnClickListener { pvDlg.dismiss() }
                        }
                        val centerCol = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
                        }
                        if (item.emoji.isNotBlank()) {
                            centerCol.addView(TextView(activity).apply {
                                text = item.emoji; textSize = 28f; gravity = Gravity.CENTER
                                typeface = getIosEmojiTypeface(activity) ?: Typeface.DEFAULT
                                setPadding(0, 0, 0, dp(8))
                            })
                        }
                        val ivBigStk = ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(232), dp(232))
                            scaleType = ImageView.ScaleType.FIT_CENTER
                        }
                        loadStickerIntoImageView(activity, sf, ivBigStk, 512)
                        centerCol.addView(ivBigStk)

                        val actRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                            background = GradientDrawable().apply {
                                cornerRadius = dp(22).toFloat()
                                setColor(if (isLight) Color.parseColor("#F5FFFFFF") else Color.parseColor("#F2141B2B"))
                                setStroke(dp(1), colHeaderStroke())
                            }
                            setPadding(dp(8), dp(6), dp(8), dp(6))
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                topMargin = dp(18)
                            }
                        }
                        fun addPvPill(lbl: String, tintCol: Int, onClick: () -> Unit) {
                            actRow.addView(TextView(activity).apply {
                                text = lbl; setTextColor(tintCol); textSize = 12.2f; setTypeface(null, Typeface.BOLD)
                                setPadding(dp(12), dp(7), dp(12), dp(7))
                                setOnClickListener { pvDlg.dismiss(); onClick() }
                            })
                        }
                        addPvPill("Send", ACCENT_SKY) { sendStickerItemFast(item) }
                        val favNow = isFavoriteSticker(activity, item.hash)
                        addPvPill(if (favNow) "Unstar ★" else "Favorite ★", Color.parseColor("#F59E0B")) {
                            val nf = toggleFavoriteSticker(activity, item.hash)
                            Toast.makeText(activity, if (nf) "Added to Favorites ★" else "Removed from Favorites", Toast.LENGTH_SHORT).show()
                            buildStickerTabOnce()
                        }
                        if (ownerPackId != null) {
                            addPvPill("Edit Pack", colTextPrimary()) {
                                openEditStickerPackDialog(
                                    activity = activity,
                                    packId = ownerPackId,
                                    lightMode = isLight,
                                    onSharePack = { pk ->
                                        playChatSoundFx(activity, isSend = true)
                                        uploadAndSendStickerPackToFriend(activity, friend, pk)
                                    },
                                    onAddStickerToPack = { pk -> launchAddStickerPhotoPicker(pk.id) },
                                    onChanged = {
                                        stickerTabDirty = true
                                        prewarmStickerThumbsAsync(activity, 220)
                                        if (activeTrayMode == "STICKER" && emojiTrayOpen) buildStickerTabOnce()
                                    }
                                )
                            }
                        }
                        centerCol.addView(actRow)
                        pvRoot.addView(centerCol)
                        pvDlg.setContentView(pvRoot)
                        pvDlg.window?.apply {
                            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                            setDimAmount(0f)
                        }
                        centerCol.scaleX = 0.74f; centerCol.scaleY = 0.74f; centerCol.alpha = 0f
                        pvDlg.show()
                        centerCol.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(175L).setInterpolator(OvershootInterpolator(1.3f)).start()
                        true
                    }
                }
                val ivS = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
                loadStickerIntoImageView(activity, sf, ivS, 220)
                cell.addView(ivS)
                springTap(cell, 0.88f)
                return cell
            }

            fun makeCreateStickerTile(targetPackId: String = ""): LinearLayout {
                return LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, dp(64), 1f).apply { marginEnd = dp(3); marginStart = dp(3) }
                    background = GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(if (isLight) Color.parseColor("#E6F0FF") else Color.parseColor("#1A2640"))
                        setStroke(dp(1), Color.parseColor("#553B82F6"))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply {
                            gravity = Gravity.CENTER_HORIZONTAL
                            bottomMargin = dp(4)
                        }
                        setImageDrawable(FzGlyph("plus", ACCENT_SKY))
                    })
                    addView(TextView(activity).apply {
                        text = "Create"
                        setTextColor(ACCENT_SKY)
                        textSize = 10.5f
                        setTypeface(null, Typeface.BOLD)
                        gravity = Gravity.CENTER
                        textAlignment = View.TEXT_ALIGNMENT_CENTER
                        maxLines = 1
                        includeFontPadding = false
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { gravity = Gravity.CENTER_HORIZONTAL }
                    })
                    setOnClickListener { launchAddStickerPhotoPicker(targetPackId) }
                }.also { springTap(it, 0.88f) }
            }

            val cols = 5
            fun appendStickerGrid(items: List<StickerPackItem>, ownerPackId: String?, includeCreateFirst: Boolean) {
                val totalSlots = items.size + (if (includeCreateFirst) 1 else 0)
                var slot = 0
                while (slot < totalSlots) {
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
                    }
                    for (c in 0 until cols) {
                        val idx = slot + c
                        if (idx == 0 && includeCreateFirst) {
                            row.addView(makeCreateStickerTile(ownerPackId.orEmpty()))
                        } else {
                            val itemIdx = if (includeCreateFirst) idx - 1 else idx
                            if (itemIdx in items.indices) {
                                row.addView(makeStickerCell(items[itemIdx], ownerPackId))
                            } else {
                                row.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(64), 1f).apply { marginEnd = dp(3); marginStart = dp(3) } })
                            }
                        }
                    }
                    gCol.addView(row)
                    slot += cols
                }
            }

            var placedCreateTile = false
            if (favItems.isNotEmpty()) {
                val hFav = TextView(activity).apply {
                    text = "Favorites ★ (${favItems.size})"
                    setTextColor(Color.parseColor("#F59E0B")); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                    setPadding(dp(4), dp(2), dp(4), dp(5))
                }
                gCol.addView(hFav)
                sectionTargets.add("SEC_FAV" to hFav)
                appendStickerGrid(favItems, ownerPackId = null, includeCreateFirst = !placedCreateTile)
                placedCreateTile = true
            }
            if (recentItems.isNotEmpty()) {
                val hRec = TextView(activity).apply {
                    text = "Recently Used"
                    setTextColor(colTextSub()); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                    setPadding(dp(4), dp(4), dp(4), dp(5))
                }
                gCol.addView(hRec)
                sectionTargets.add("SEC_REC" to hRec)
                appendStickerGrid(recentItems, ownerPackId = null, includeCreateFirst = !placedCreateTile)
                placedCreateTile = true
            }

            var anyPackItems = false
            for (pack in allPacks) {
                if (pack.items.isEmpty()) continue
                anyPackItems = true
                val pHead = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(4), dp(6), dp(4), dp(5))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                pHead.addView(TextView(activity).apply {
                    text = if (pack.authorName.isNotBlank() && pack.id != "pack_default") "${pack.name}  •  ${pack.authorName}" else pack.name
                    setTextColor(colTextPrimary()); textSize = 12f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                pHead.addView(TextView(activity).apply {
                    text = "Edit"
                    setTextColor(ACCENT_SKY); textSize = 10.4f; setTypeface(null, Typeface.BOLD)
                    setPadding(dp(8), dp(2), dp(8), dp(2))
                    setOnClickListener {
                        openEditStickerPackDialog(
                            activity = activity,
                            packId = pack.id,
                            lightMode = isLight,
                            onSharePack = { pk ->
                                playChatSoundFx(activity, isSend = true)
                                uploadAndSendStickerPackToFriend(activity, friend, pk)
                            },
                            onAddStickerToPack = { pk -> launchAddStickerPhotoPicker(pk.id) },
                            onChanged = {
                                stickerTabDirty = true
                                prewarmStickerThumbsAsync(activity, 220)
                                if (activeTrayMode == "STICKER" && emojiTrayOpen) buildStickerTabOnce()
                            }
                        )
                    }
                })
                pHead.addView(TextView(activity).apply {
                    text = "Share"
                    setTextColor(GREEN); textSize = 10.4f; setTypeface(null, Typeface.BOLD)
                    setPadding(dp(6), dp(2), dp(4), dp(2))
                    setOnClickListener {
                        playChatSoundFx(activity, isSend = true)
                        uploadAndSendStickerPackToFriend(activity, friend, pack)
                    }
                })
                gCol.addView(pHead)
                sectionTargets.add("PACK_${pack.id}" to pHead)
                appendStickerGrid(pack.items, ownerPackId = pack.id, includeCreateFirst = !placedCreateTile)
                placedCreateTile = true
            }

            if (!anyPackItems && favItems.isEmpty() && recentItems.isEmpty()) {
                val emptyCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    setPadding(dp(16), dp(26), dp(16), dp(26))
                }
                emptyCol.addView(TextView(activity).apply {
                    text = "Create Your First Sticker Pack"
                    setTextColor(colTextPrimary()); textSize = 14f; setTypeface(null, Typeface.BOLD)
                })
                emptyCol.addView(TextView(activity).apply {
                    text = "Turn any photo, GIF or video (max 6s silent) into lightweight stickers — synced to cloud!"
                    setTextColor(colTextSub()); textSize = 11.4f; gravity = Gravity.CENTER; setPadding(dp(10), dp(5), dp(10), dp(12))
                })
                val btnRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
                btnRow.addView(TextView(activity).apply {
                    text = "+ Create Sticker"
                    setTextColor(Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(ACCENT_BLUE) }
                    setPadding(dp(14), dp(9), dp(14), dp(9))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) }
                    setOnClickListener { launchAddStickerPhotoPicker("") }
                })
                btnRow.addView(TextView(activity).apply {
                    text = "+ Import ZIP"
                    setTextColor(Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#8B5CF6")) }
                    setPadding(dp(12), dp(9), dp(12), dp(9))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) }
                    setOnClickListener { launchImportStickerZipFlow() }
                })
                btnRow.addView(TextView(activity).apply {
                    text = "+ New Pack"
                    setTextColor(Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(GREEN) }
                    setPadding(dp(12), dp(9), dp(12), dp(9))
                    setOnClickListener {
                        openCreateStickerPackDialog(activity, isLight) { buildStickerTabOnce() }
                    }
                })
                emptyCol.addView(btnRow)
                gCol.addView(emptyCol)
            }

            if (sectionTargets.isNotEmpty()) {
                highlightRailKey(sectionTargets.first().first, scrollRail = false)
                scStk.setOnScrollChangeListener { _, _, scrollY, _, _ ->
                    var currentKey = sectionTargets.first().first
                    val probeY = scrollY + dp(24)
                    for ((k, v) in sectionTargets) {
                        if (v.top <= probeY) currentKey = k else break
                    }
                    highlightRailKey(currentKey, scrollRail = true)
                }
            }
            stickerTabWrap.addView(stkRoot)
        }

        fun buildGifTabOnce() {
            gifTabWrap.removeAllViews()
            gifTabBuilt = true

            val gifRoot = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            }
            var activeGifFilter = "TRENDING"
            var activeGifSearchText = ""
            var gifSearchTask: Runnable? = null
            var gifRequestSeq = 0

            val gSearchBox = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(colIconPillBg()) }
                setPadding(dp(10), dp(5), dp(8), dp(5))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(6)
                }
            }
            gSearchBox.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(7) }
                setImageDrawable(FzGlyph("search", colTextSub()))
            })
            val etGifSearch = EditText(activity).apply {
                hint = "Search GIFs (funny, cat, anime, love...)"
                setHintTextColor(colTextSub()); setTextColor(colTextPrimary())
                textSize = 12.4f; setSingleLine(true); background = null
                setPadding(0, dp(2), 0, dp(2))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val btnClearGifSr = TextView(activity).apply {
                text = "✕"; setTextColor(colTextSub()); textSize = 12f; gravity = Gravity.CENTER
                visibility = View.GONE
                setPadding(dp(6), dp(2), dp(4), dp(2))
                setOnClickListener { etGifSearch.setText("") }
            }
            gSearchBox.addView(etGifSearch)
            gSearchBox.addView(btnClearGifSr)
            gifRoot.addView(gSearchBox)

            val gifChips = listOf(
                "TRENDING" to "Trending", "SAVED" to "Saved ★", "RECENT" to "Recent",
                "funny" to "Funny", "love" to "Love", "anime" to "Anime",
                "cat" to "Cats", "clap" to "Clap", "cry" to "Sad", "fire" to "Fire"
            )
            val gChipRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val gChipViews = LinkedHashMap<String, TextView>()
            val gGridCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(1), dp(2), dp(1), dp(66) + lastNavBottom)
            }
            val gScroll = ScrollView(activity).apply {
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
                addView(gGridCol)
            }

            fun styleGifChips() {
                for ((k, tv) in gChipViews) {
                    val sel = activeGifSearchText.isBlank() && k == activeGifFilter
                    tv.setTextColor(if (sel) Color.WHITE else colTextSub())
                    tv.background = GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(if (sel) ACCENT_BLUE else colIconPillBg())
                    }
                }
            }

            fun renderGifItemsGrid(items: List<GifItem>, emptyTitle: String, emptySub: String, showConfigCta: Boolean = false) {
                gGridCol.removeAllViews()
                if (items.isEmpty()) {
                    val eCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                        setPadding(dp(14), dp(26), dp(14), dp(22))
                    }
                    eCol.addView(TextView(activity).apply {
                        text = emptyTitle
                        setTextColor(colTextPrimary()); textSize = 13.4f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                    })
                    eCol.addView(TextView(activity).apply {
                        text = emptySub
                        setTextColor(colTextSub()); textSize = 11.2f; gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(10))
                    })
                    if (showConfigCta) {
                        eCol.addView(TextView(activity).apply {
                            text = "Configure GIF API"
                            setTextColor(Color.WHITE); textSize = 11.6f; setTypeface(null, Typeface.BOLD)
                            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(ACCENT_BLUE) }
                            setPadding(dp(14), dp(8), dp(14), dp(8))
                            setOnClickListener {
                                openGifApiConfigEditorDialog(activity, isLight) { buildGifTabOnce() }
                            }
                        })
                    }
                    gGridCol.addView(eCol)
                    return
                }
                val cols = 3
                var i = 0
                while (i < items.size) {
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(5) }
                    }
                    for (c in 0 until cols) {
                        val idx = i + c
                        if (idx < items.size) {
                            val gif = items[idx]
                            val cell = FrameLayout(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(0, dp(84), 1f).apply { if (c < cols - 1) marginEnd = dp(5) }
                                background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(colIconPillBg()) }
                                outlineProvider = object : ViewOutlineProvider() {
                                    override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(11).toFloat()) }
                                }
                                clipToOutline = true
                                setOnClickListener {
                                    val rRef = activeReplyTarget
                                    val rQ = activeReplyCustomQuote
                                    if (rRef != null || rQ != null) setReplyTarget(null, openKeyboard = false)
                                    playChatSoundFx(activity, isSend = true)
                                    sendGifMessageToFriend(
                                        activity = activity,
                                        friend = friend,
                                        gif = gif,
                                        replyToId = rRef?.id.orEmpty(),
                                        replyToSender = rRef?.let { resolveReplySenderLabel(it) }.orEmpty(),
                                        replyToPreview = rQ ?: rRef?.let { resolveReplyPreviewLine(it) }.orEmpty(),
                                        replyIsQuote = rQ != null
                                    )
                                }
                                setOnLongClickListener {
                                    val nowFav = toggleFavoriteGif(activity, gif)
                                    Toast.makeText(activity, if (nowFav) "Saved to Favorite GIFs ★" else "Removed from Favorite GIFs", Toast.LENGTH_SHORT).show()
                                    if (activeGifFilter == "SAVED" && activeGifSearchText.isBlank()) {
                                        renderGifItemsGrid(getFavoriteGifItems(activity), "No Saved GIFs Yet", "Long-press any GIF to save it to Favorites ★")
                                    }
                                    true
                                }
                            }
                            val ivG = ImageView(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                                scaleType = ImageView.ScaleType.CENTER_CROP
                            }
                            loadSmoothGifIntoImageView(activity, ivG, gif.previewUrl, maxDimPx = 240, centerCrop = true)
                            cell.addView(ivG)
                            springTap(cell, 0.90f)
                            row.addView(cell)
                        } else {
                            row.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(84), 1f) })
                        }
                    }
                    gGridCol.addView(row)
                    i += cols
                }
            }

            fun loadCurrentGifView() {
                val q = activeGifSearchText.trim()
                if (q.isEmpty() && activeGifFilter == "SAVED") {
                    renderGifItemsGrid(getFavoriteGifItems(activity), "No Saved GIFs Yet", "Long-press any GIF to star it for instant access ★")
                    return
                }
                if (q.isEmpty() && activeGifFilter == "RECENT") {
                    renderGifItemsGrid(getRecentGifItems(activity), "No Recent GIFs", "GIFs you send will show up right here!")
                    return
                }
                val apiQuery = if (q.isNotEmpty()) q else if (activeGifFilter == "TRENDING") "" else activeGifFilter
                val reqId = ++gifRequestSeq
                gGridCol.removeAllViews()
                gGridCol.addView(LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                    setPadding(0, dp(42), 0, dp(42))
                    addView(ProgressBar(activity).apply { layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(8) } })
                    addView(TextView(activity).apply {
                        text = if (apiQuery.isEmpty()) "Loading trending GIFs..." else "Searching \"$apiQuery\"..."
                        setTextColor(colTextSub()); textSize = 12f
                    })
                })
                fetchGifsAsync(activity, apiQuery, 24) { items, err ->
                    if (!dlg.isShowing || activeTrayMode != "GIF" || reqId != gifRequestSeq) return@fetchGifsAsync
                    if (items.isNotEmpty()) renderGifItemsGrid(items, "", "")
                    else renderGifItemsGrid(emptyList(), "Couldn't Load GIFs", err ?: "Check internet or update GIF API key in Settings", showConfigCta = true)
                }
            }

            for ((gk, glbl) in gifChips) {
                val tv = TextView(activity).apply {
                    text = glbl; textSize = 10.6f; setTypeface(null, Typeface.BOLD)
                    setPadding(dp(11), dp(5), dp(11), dp(5))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                    setOnClickListener {
                        activeGifFilter = gk
                        if (etGifSearch.text.isNotEmpty()) etGifSearch.setText("")
                        styleGifChips()
                        loadCurrentGifView()
                    }
                }
                gChipViews[gk] = tv; gChipRow.addView(tv)
            }
            styleGifChips()
            gifRoot.addView(HorizontalScrollView(activity).apply {
                isHorizontalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
                addView(gChipRow)
            })
            gifRoot.addView(gScroll)
            etGifSearch.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                    activeGifSearchText = s?.toString().orEmpty()
                    btnClearGifSr.visibility = if (activeGifSearchText.isNotEmpty()) View.VISIBLE else View.GONE
                    styleGifChips()
                    gifSearchTask?.let { mainHandler.removeCallbacks(it) }
                    val t = Runnable { if (dlg.isShowing && activeTrayMode == "GIF") loadCurrentGifView() }
                    gifSearchTask = t
                    mainHandler.postDelayed(t, 320L)
                }
                override fun afterTextChanged(s: Editable?) {}
            })
            loadCurrentGifView()
            gifTabWrap.addView(gifRoot)
        }

        fun populateEmojiTray() {
            val topRad = dp(22).toFloat()
            if (cachedTrayLight != isLight) {
                cachedTrayLight = isLight
                emojiTrayCard.background = GradientDrawable().apply {
                    cornerRadii = floatArrayOf(topRad, topRad, topRad, topRad, 0f, 0f, 0f, 0f)
                    setColor(if (isLight) Color.parseColor("#FAFFFFFF") else Color.parseColor("#FA151C2B"))
                    setStroke(dp(1), colHeaderStroke())
                }
                emojiTabBuilt = false
                gifTabBuilt = false
                stickerTabBuilt = false
                trayShellBuilt = false
            }
            if (!trayShellBuilt) {
                trayShellBuilt = true
                emojiTrayCard.removeAllViews()
                (trayContentHost.parent as? ViewGroup)?.removeView(trayContentHost)
                trayContentHost.removeAllViews()
                trayContentHost.addView(emojiTabWrap)
                trayContentHost.addView(gifTabWrap)
                trayContentHost.addView(stickerTabWrap)
                trayContentHost.setPadding(dp(8), dp(14), dp(8), 0)
                emojiTrayCard.addView(trayContentHost)

                // Top Swipe-Down / Tap Handle Pill to smoothly close Emoji/Sticker Tray
                val trayHandleZone = FrameLayout(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(92), dp(18), Gravity.TOP or Gravity.CENTER_HORIZONTAL)
                    addView(View(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(38), dp(4), Gravity.CENTER)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(2).toFloat()
                            setColor(if (isLight) Color.parseColor("#4464748B") else Color.parseColor("#5594A3B8"))
                        }
                    })
                    var hdDownY = 0f
                    setOnTouchListener { _, ev ->
                        when (ev.actionMasked) {
                            MotionEvent.ACTION_DOWN -> { hdDownY = ev.rawY; true }
                            MotionEvent.ACTION_MOVE -> {
                                val dy = (ev.rawY - hdDownY).coerceAtLeast(0f)
                                floatingBottomWrap.translationY = dy
                                true
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                val dy = ev.rawY - hdDownY
                                if (dy > dp(42) || (ev.actionMasked == MotionEvent.ACTION_UP && kotlin.math.abs(dy) < dp(8))) {
                                    setEmojiTrayVisibleCb?.invoke(false, false)
                                } else {
                                    floatingBottomWrap.animate().translationY(0f).setDuration(140L).setInterpolator(DecelerateInterpolator()).start()
                                }
                                true
                            }
                            else -> false
                        }
                    }
                }
                emojiTrayCard.addView(trayHandleZone)

                val bottomDock = FrameLayout(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM
                    )
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        if (isLight) intArrayOf(Color.TRANSPARENT, Color.parseColor("#D8F8FAFD"), Color.parseColor("#FAF8FAFD"))
                        else intArrayOf(Color.TRANSPARENT, Color.parseColor("#D8151C2B"), Color.parseColor("#FA151C2B"))
                    )
                    setPadding(dp(12), dp(10), dp(12), dp(10) + lastNavBottom)
                }
                val segPill = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    elevation = dp(6).toFloat()
                    background = GradientDrawable().apply {
                        cornerRadius = dp(22).toFloat()
                        setColor(if (isLight) Color.parseColor("#F4FFFFFF") else Color.parseColor("#F01F273B"))
                        setStroke(dp(1), colHeaderStroke())
                    }
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40), Gravity.CENTER)
                }
                traySegBtns.clear()
                fun addSeg(modeKey: String, label: String) {
                    val tv = TextView(activity).apply {
                        text = label; textSize = 12.6f; gravity = Gravity.CENTER
                        setPadding(dp(16), dp(6), dp(16), dp(6))
                        setOnClickListener {
                            if (activeTrayMode != modeKey) {
                                activeTrayMode = modeKey
                                populateEmojiTray()
                            }
                        }
                    }
                    springTap(tv, 0.92f)
                    traySegBtns[modeKey] = tv
                    segPill.addView(tv)
                }
                addSeg("EMOJI", "Emoji")
                addSeg("GIF", "GIFs")
                addSeg("STICKER", "Stickers")
                bottomDock.addView(segPill)

                trayRightBtnSlots.removeAllViews()
                trayBackspaceBtn = FrameLayout(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(40), dp(40))
                    elevation = dp(6).toFloat()
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (isLight) Color.parseColor("#F4FFFFFF") else Color.parseColor("#F01F273B"))
                        setStroke(dp(1), colHeaderStroke())
                    }
                    addView(TextView(activity).apply {
                        text = "⌫"; setTextColor(colTextPrimary()); textSize = 15.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    })
                    setOnClickListener {
                        val cur = etMsg.text ?: return@setOnClickListener
                        val selStart = etMsg.selectionStart.coerceAtLeast(0)
                        if (selStart > 0) {
                            val delStart = Character.offsetByCodePoints(cur, selStart, -1).coerceAtLeast(0)
                            cur.delete(delStart, selStart)
                        }
                    }
                }.also { springTap(it, 0.86f) }
                trayGifGearBtn = FrameLayout(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(36), dp(36))
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                        setImageDrawable(FzGlyph("settings_gear", colIconTint()))
                    })
                    setOnClickListener {
                        openGifApiConfigEditorDialog(activity, isLight) { buildGifTabOnce() }
                    }
                }.also { springTap(it, 0.86f) }
                trayPackGearBtn = FrameLayout(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(36), dp(36))
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                        setImageDrawable(FzGlyph("settings_gear", colIconTint()))
                    })
                    setOnClickListener {
                        openStickerPacksManagerSheet(
                            activity = activity,
                            lightMode = isLight,
                            onSharePack = { pk ->
                                playChatSoundFx(activity, isSend = true)
                                uploadAndSendStickerPackToFriend(activity, friend, pk)
                            },
                            onAddStickerToPack = { pk -> launchAddStickerPhotoPicker(pk.id) },
                            onImportZip = { launchImportStickerZipFlow() },
                            onChanged = {
                                stickerTabDirty = true
                                prewarmStickerThumbsAsync(activity, 220)
                                if (activeTrayMode == "STICKER" && emojiTrayOpen) buildStickerTabOnce()
                            }
                        )
                    }
                }.also { springTap(it, 0.86f) }
                trayRightBtnSlots.addView(trayBackspaceBtn)
                trayRightBtnSlots.addView(trayGifGearBtn)
                trayRightBtnSlots.addView(trayPackGearBtn)
                bottomDock.addView(trayRightBtnSlots)
                emojiTrayCard.addView(bottomDock)
            }

            val modeIdxNow = when (activeTrayMode) { "GIF" -> 1; "STICKER" -> 2; else -> 0 }
            val prevModeIdx = (trayContentHost.tag as? Int) ?: modeIdxNow
            trayContentHost.tag = modeIdxNow

            when (activeTrayMode) {
                "EMOJI" -> {
                    if (!emojiTabBuilt) buildEmojiTabOnce()
                    else if (emojiRecentDirty && activeEmojiSearchQ.isBlank()) {
                        emojiRecentDirty = false
                        refreshEmojiListCb?.invoke()
                    }
                }
                "GIF" -> if (!gifTabBuilt) buildGifTabOnce()
                "STICKER" -> if (!stickerTabBuilt || stickerTabDirty) buildStickerTabOnce()
            }

            val tabs = arrayOf<View>(emojiTabWrap, gifTabWrap, stickerTabWrap)
            val incoming = tabs[modeIdxNow]
            val outgoing = if (prevModeIdx != modeIdxNow) tabs[prevModeIdx] else null
            val slideDist = dp(44).toFloat()

            for ((ti, v) in tabs.withIndex()) {
                v.animate().cancel()
                if (ti != modeIdxNow && ti != prevModeIdx) {
                    v.visibility = View.GONE
                    v.translationX = 0f
                    v.alpha = 1f
                }
            }

            if (outgoing != null && emojiTrayOpen) {
                val dir = if (modeIdxNow > prevModeIdx) 1f else -1f
                outgoing.visibility = View.VISIBLE
                outgoing.alpha = 1f
                outgoing.translationX = 0f
                outgoing.animate()
                    .translationX(-dir * slideDist * 0.65f)
                    .alpha(0f)
                    .setDuration(145L)
                    .setInterpolator(DecelerateInterpolator(1.3f))
                    .withEndAction {
                        outgoing.visibility = View.GONE
                        outgoing.translationX = 0f
                        outgoing.alpha = 1f
                    }
                    .start()

                incoming.visibility = View.VISIBLE
                incoming.alpha = 0.25f
                incoming.translationX = dir * slideDist
                incoming.animate()
                    .translationX(0f)
                    .alpha(1f)
                    .setDuration(180L)
                    .setInterpolator(DecelerateInterpolator(1.5f))
                    .start()
            } else {
                for ((ti, v) in tabs.withIndex()) {
                    v.visibility = if (ti == modeIdxNow) View.VISIBLE else View.GONE
                    v.translationX = 0f
                    v.alpha = 1f
                }
            }
            styleTraySwitcherBar()
        }
        populateEmojiTrayCb = { populateEmojiTray() }

        var ignoreImeCloseTrayUntilMs = 0L
        var trayAnimatingClose = false
        val trayUpCurve = PathInterpolator(0.16f, 1.0f, 0.28f, 1.0f)
        val trayDownCurve = PathInterpolator(0.40f, 0.0f, 0.22f, 1.0f)

        fun setEmojiTrayVisible(show: Boolean, instant: Boolean = false) {
            if (emojiTrayOpen == show && !trayAnimatingClose) return
            emojiTrayOpen = show
            floatingBottomWrap.animate().cancel()
            emojiTrayCard.animate().cancel()
            if (show) {
                trayAnimatingClose = false
                ignoreImeCloseTrayUntilMs = System.currentTimeMillis() + 480L
                hideEmojiStickerSuggestions()
                val targetH = resolveTrayHeight()
                (emojiTrayCard.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
                    if (lp.height != targetH) {
                        lp.height = targetH
                        emojiTrayCard.layoutParams = lp
                    }
                }
                populateEmojiTray()
                emojiTrayCard.visibility = View.VISIBLE
                emojiTrayCard.alpha = 1f
                emojiTrayCard.translationY = 0f
                val wasKeyboardUp = lastEffBottom > dp(120)
                syncBottomDockInsets()
                syncEmojiToggleIcon()
                updateMsgListBottomPadding()
                scrollChatToBottom(false)

                if (wasKeyboardUp || instant) {
                    floatingBottomWrap.translationY = 0f
                    emojiTrayCard.alpha = 0.72f
                    emojiTrayCard.translationY = dp(18).toFloat()
                    emojiTrayCard.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setDuration(155L)
                        .setInterpolator(trayUpCurve)
                        .start()
                } else {
                    // Pure 144Hz GPU Slide-Up of Composer + Tray together from exact bottom edge (ZERO jump!)
                    floatingBottomWrap.translationY = (targetH - lastNavBottom).coerceAtLeast(dp(160)).toFloat()
                    floatingBottomWrap.animate()
                        .translationY(0f)
                        .setDuration(240L)
                        .setInterpolator(trayUpCurve)
                        .withEndAction {
                            if (dlg.isShowing && emojiTrayOpen) {
                                floatingBottomWrap.translationY = 0f
                                refreshChatChromeBlur(true)
                            }
                        }
                        .start()
                }
                try {
                    val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.hideSoftInputFromWindow(etMsg.windowToken, 0)
                } catch (_: Throwable) {}
                emojiTrayCard.postDelayed({ refreshChatChromeBlur(true) }, 210L)
            } else {
                syncEmojiToggleIcon()
                if (instant || emojiTrayCard.visibility != View.VISIBLE) {
                    trayAnimatingClose = false
                    emojiTrayCard.visibility = View.GONE
                    emojiTrayCard.translationY = 0f
                    emojiTrayCard.alpha = 1f
                    floatingBottomWrap.translationY = 0f
                    syncBottomDockInsets()
                    updateMsgListBottomPadding()
                    scrollChatToBottom(false)
                    rootFrame.postDelayed({ refreshChatChromeBlur(true) }, 60L)
                } else {
                    // Pure 144Hz GPU Slide-Down when closing the tray (Back / Dismiss!)
                    trayAnimatingClose = true
                    val slideH = ((emojiTrayCard.height.takeIf { it > dp(100) } ?: resolveTrayHeight()) - lastNavBottom)
                        .coerceAtLeast(dp(160)).toFloat()
                    floatingBottomWrap.animate()
                        .translationY(slideH)
                        .setDuration(205L)
                        .setInterpolator(trayDownCurve)
                        .withEndAction {
                            if (trayAnimatingClose && !emojiTrayOpen) {
                                trayAnimatingClose = false
                                emojiTrayCard.visibility = View.GONE
                                emojiTrayCard.translationY = 0f
                                emojiTrayCard.alpha = 1f
                                floatingBottomWrap.translationY = 0f
                                syncBottomDockInsets()
                                updateMsgListBottomPadding()
                                rootFrame.postDelayed({ refreshChatChromeBlur(true) }, 50L)
                            }
                        }
                        .start()
                }
            }
        }

        setEmojiTrayVisibleCb = { show, inst -> setEmojiTrayVisible(show, inst) }
        btnEmojiToggle.setOnClickListener {
            if (emojiTrayOpen) {
                setEmojiTrayVisible(false, instant = true)
                etMsg.requestFocus()
                try {
                    val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.showSoftInput(etMsg, InputMethodManager.SHOW_IMPLICIT)
                } catch (_: Throwable) {}
            } else {
                setEmojiTrayVisible(true, instant = false)
            }
        }
        etMsg.setOnClickListener {
            if (emojiTrayOpen) setEmojiTrayVisible(false, instant = true)
            scrollChatToBottom(false)
        }
        etMsg.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus && emojiTrayOpen) setEmojiTrayVisible(false, instant = true)
            if (hasFocus) scrollChatToBottom(false)
        }

        // 5. TOP-RIGHT 3-DOT TG-STYLE LOCALIZED FROSTED-GLASS OVERFLOW MENU (BLURS ONLY BEHIND MENU, REST SHARP!)
        var activeMenuBlurSnap: Bitmap? = null
        fun releaseMenuBlurSnap() {
            val prev = activeMenuBlurSnap
            activeMenuBlurSnap = null
            if (prev != null && !prev.isRecycled) {
                try { prev.recycle() } catch (_: Throwable) {}
            }
        }

        val menuBackdrop = FrameLayout(activity).apply {
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#1404070E"))
            isClickable = true; isFocusable = true
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val menuCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            elevation = dp(18).toFloat()
            setPadding(dp(6), dp(8), dp(6), dp(8))
            layoutParams = FrameLayout.LayoutParams(dp(258), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
                topMargin = dp(58); marginEnd = dp(12)
            }
        }
        menuBackdrop.addView(menuCard)
        rootFrame.addView(menuBackdrop)

        fun setChatBackdropBlur(enabled: Boolean) {
            if (!enabled) releaseMenuBlurSnap()
        }

        fun closeMenu() {
            menuCard.animate().cancel()
            menuBackdrop.visibility = View.GONE
            menuBackdrop.isClickable = false; menuBackdrop.isFocusable = false
            releaseMenuBlurSnap()
        }

        // 6. COMPACT ANCHORED LIQUID-GLASS MESSAGE ACTION BOX (LOCALIZED BLUR STRICTLY BEHIND MENU & REACTION BAR!)
        val msgPopupBackdrop = FrameLayout(activity).apply {
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#1804060B"))
            isClickable = true; isFocusable = true
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val msgPopupCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            elevation = dp(14).toFloat()
            setPadding(dp(7), dp(7), dp(7), dp(7))
            layoutParams = FrameLayout.LayoutParams(dp(196), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START)
        }
        val vipReactionBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            elevation = dp(15).toFloat()
            visibility = View.GONE
            setPadding(dp(8), dp(6), dp(8), dp(6))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START)
        }
        msgPopupBackdrop.addView(vipReactionBar)
        msgPopupBackdrop.addView(msgPopupCard)
        rootFrame.addView(msgPopupBackdrop)

        fun closeMsgPopup() {
            if (msgPopupBackdrop.visibility != View.VISIBLE) return
            msgPopupBackdrop.visibility = View.GONE
            vipReactionBar.visibility = View.GONE
            msgPopupBackdrop.isClickable = false; msgPopupBackdrop.isFocusable = false
            releaseMenuBlurSnap()
        }
        msgPopupBackdrop.setOnClickListener { closeMsgPopup() }

        // IME & System Bar Insets — Instant Auto-Lift when Keyboard opens (zero re-layout during close!)
        ViewCompat.setOnApplyWindowInsetsListener(rootFrame) { _, insets ->
            if (isClosingChat) return@setOnApplyWindowInsetsListener insets
            val sysTop = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            val effBottom = maxOf(imeBottom, navBottom)
            lastSysTop = sysTop
            lastNavBottom = navBottom
            lastEffBottom = effBottom
            if (imeBottom > dp(120)) {
                lastKeyboardH = imeBottom
            }
            if (imeBottom > 0 && emojiTrayOpen && System.currentTimeMillis() >= ignoreImeCloseTrayUntilMs) {
                emojiTrayOpen = false
                emojiTrayCard.animate().cancel()
                floatingBottomWrap.animate().cancel()
                emojiTrayCard.visibility = View.GONE
                emojiTrayCard.translationY = 0f
                emojiTrayCard.alpha = 1f
                floatingBottomWrap.translationY = 0f
                syncEmojiToggleIcon()
            }
            headerDock.setPadding(dp(12), dp(10) + sysTop, dp(12), dp(10))
            (menuCard.layoutParams as FrameLayout.LayoutParams).topMargin = dp(74) + sysTop
            syncBottomDockInsets()
            updateMsgListBottomPadding()
            if (imeBottom > 0) {
                scrollChatToBottom(false)
            }
            insets
        }

        // SINGLE-SOURCE-OF-TRUTH Play/Pause sync across ALL Song Cards
        data class FcPlayBinding(val trackId: String, val trackTitle: String, val iconView: ImageView)
        val fcPlayBindings = mutableListOf<FcPlayBinding>()
        var fcOptimisticId = ""
        var fcOptimisticTitle = ""
        var fcOptimisticUntilMs = 0L

        var lastChatSongTapMs = 0L

        fun syncFriendChatPlayIcons() {
            val cur = NovaMusicEngine.currentTrack
            val playing = NovaMusicEngine.isPlaying
            val loading = NovaMusicEngine.isLoading
            val now = System.currentTimeMillis()
            val useOptimistic = now < fcOptimisticUntilMs && (fcOptimisticId.isNotBlank() || fcOptimisticTitle.isNotBlank())
            val pTint = if (isLight) Color.WHITE else Color.parseColor("#080A10")

            for (b in fcPlayBindings) {
                val showPause = if (useOptimistic) {
                    (fcOptimisticId.isNotBlank() && fcOptimisticId == b.trackId) ||
                        (fcOptimisticTitle.isNotBlank() && b.trackTitle.equals(fcOptimisticTitle, true))
                } else {
                    val same = cur != null && (cur.id == b.trackId || (b.trackTitle.isNotBlank() && cur.title.equals(b.trackTitle, true)))
                    same && (playing || loading)
                }
                val stateTag = "${if (showPause) "pause" else "play"}_$pTint"
                if (b.iconView.tag != stateTag) {
                    b.iconView.tag = stateTag
                    b.iconView.setImageDrawable(FzGlyph(if (showPause) "pause" else "play", pTint))
                }
            }
        }

        fun handleChatSongToggle(trkObj: NovaTrack) {
            val now = System.currentTimeMillis()
            if (now - lastChatSongTapMs < 420L) return
            lastChatSongTapMs = now

            val c = NovaMusicEngine.currentTrack
            val same = c != null && (c.id == trkObj.id || c.title.equals(trkObj.title, true))
            val optimisticallyPlayingThis = now < fcOptimisticUntilMs &&
                ((fcOptimisticId.isNotBlank() && fcOptimisticId == trkObj.id) ||
                    (fcOptimisticTitle.isNotBlank() && fcOptimisticTitle.equals(trkObj.title, true)))

            if (same && (NovaMusicEngine.isPlaying || NovaMusicEngine.isLoading || optimisticallyPlayingThis)) {
                fcOptimisticId = ""; fcOptimisticTitle = ""; fcOptimisticUntilMs = 0L
                activeChatSharedTrack = trkObj
                NovaMusicEngine.togglePlayPause(activity)
                syncFriendChatPlayIcons()
                syncSharedSongControlBar()
            } else if (same) {
                // Instant 0ms resume of the same paused track (no restart / re-buffer!)
                fcOptimisticId = trkObj.id
                fcOptimisticTitle = trkObj.title
                fcOptimisticUntilMs = now + 2200L
                activeChatSharedTrack = trkObj
                syncFriendChatPlayIcons()
                syncSharedSongControlBar()
                NovaMusicEngine.togglePlayPause(activity)
            } else {
                fcOptimisticId = trkObj.id
                fcOptimisticTitle = trkObj.title
                fcOptimisticUntilMs = now + 4500L
                activeChatSharedTrack = trkObj
                syncFriendChatPlayIcons()
                syncSharedSongControlBar()
                if (trkObj.streamUrl.startsWith("http")) {
                    NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, trkObj)
                } else {
                    NovaMusicEngine.searchOnlineJioSaavnPaged(activity, "${trkObj.title} ${trkObj.artist}".trim(), 1) { res ->
                        val found = res.firstOrNull { it.id == trkObj.id }
                            ?: res.firstOrNull { it.title.equals(trkObj.title, true) }
                            ?: res.firstOrNull()
                        if (found != null) {
                            fcOptimisticId = found.id
                            fcOptimisticTitle = found.title
                            fcOptimisticUntilMs = System.currentTimeMillis() + 4500L
                            activeChatSharedTrack = found
                            NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, found)
                        } else {
                            fcOptimisticUntilMs = 0L
                            onPlaySong(trkObj)
                        }
                        if (dlg.isShowing) {
                            syncFriendChatPlayIcons()
                            syncSharedSongControlBar()
                        }
                    }
                }
            }
        }

        var syncLiveRoomLyricsCb: (() -> Unit)? = null
        val fcMusicListener: (NovaTrack?, Boolean) -> Unit = { trk, playing ->
            mainHandler.post {
                if (!dlg.isShowing) return@post
                // Only release optimistic lock when REAL playback starts (playing == true), never during transient buffering!
                if (trk != null && playing) {
                    if (trk.id == fcOptimisticId || trk.title.equals(fcOptimisticTitle, true)) {
                        fcOptimisticUntilMs = 0L
                    }
                }
                val shTrk = activeChatSharedTrack
                if (shTrk != null) {
                    val stillOptimistic = System.currentTimeMillis() < fcOptimisticUntilMs
                    val matchesShared = trk == null || trk.id == shTrk.id || trk.title.equals(shTrk.title, true)
                    if (!matchesShared && !stillOptimistic) {
                        // User switched to a different track outside chat -> auto-hide chat shared-song bar!
                        activeChatSharedTrack = null
                    }
                    syncSharedSongControlBar()
                }
                syncFriendChatPlayIcons()
                syncLiveRoomLyricsCb?.invoke()
            }
        }
        NovaMusicEngine.addListener(fcMusicListener)

        var isLoadingEarlierMsgs = false
        var loadingMsgsDotStep = 0
        fun refreshFriendHeaderStatus() {
            if (!dlg.isShowing || activity.isFinishing || activity.isDestroyed) return
            val freshFriend = friendProfiles[friend.uid] ?: friend
            bindChatHeaderPfp(freshFriend.photoUrl.ifBlank { friend.photoUrl })
            syncLiveRoomLyricsCb?.invoke()
            if (!isLoadingEarlierMsgs) {
                tvFriendName.text = freshFriend.name
                tvFriendName.setTextColor(colTextPrimary())
                tvFriendStatus.text = formatFriendLastSeen(freshFriend)
                tvFriendStatus.setTextColor(if (freshFriend.isRecentlyOnline()) GREEN else colTextSub())
            }
            onlineDot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (freshFriend.isRecentlyOnline()) GREEN else Color.parseColor("#94A3B8"))
                setStroke(dp(2), if (isLight) Color.WHITE else Color.parseColor("#0D121E"))
            }
        }

        val headerLoadingDotsRunnable = object : Runnable {
            override fun run() {
                if (!dlg.isShowing || !isLoadingEarlierMsgs) return
                val dots = when (loadingMsgsDotStep++ % 4) { 0 -> ""; 1 -> "."; 2 -> ".."; else -> "..." }
                tvFriendName.text = "Loading messages$dots"
                tvFriendName.setTextColor(ACCENT_SKY)
                tvFriendStatus.text = "Fetching earlier chat history"
                tvFriendStatus.setTextColor(colTextSub())
                mainHandler.postDelayed(this, 240L)
            }
        }

        lateinit var openChatFontPickerSheet: () -> Unit
        lateinit var openChatWallpaperPickerSheet: () -> Unit
        var openBubbleStudioInitialTab = 0
        lateinit var openChatBubbleStylePickerSheet: () -> Unit
        lateinit var openPinnedMessagesViewerDialog: () -> Unit
        var openUnifiedMediaHubCb: ((String) -> Unit)? = null
        lateinit var enterChatSearchMode: () -> Unit
        lateinit var exitChatSearchMode: () -> Unit

        var friendIsTypingLive = false
        var aiIsThinkingInFriendChat = false
        var typingDotsTick = 0
        val typingDotsAnim = object : Runnable {
            override fun run() {
                if (!dlg.isShowing || (!friendIsTypingLive && !aiIsThinkingInFriendChat)) return
                val activeDot = typingDotsTick++ % 3
                for (di in typingDotViews.indices) {
                    val v = typingDotViews[di]
                    val isPeak = di == activeDot
                    v.animate().cancel()
                    v.animate()
                        .translationY(if (isPeak) -dp(2).toFloat() else 0f)
                        .scaleX(if (isPeak) 1.28f else 0.92f)
                        .scaleY(if (isPeak) 1.28f else 0.92f)
                        .alpha(if (isPeak) 1f else 0.42f)
                        .setDuration(190L)
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                }
                mainHandler.postDelayed(this, 220L)
            }
        }
        fun styleTypingDotColors(dotColor: Int) {
            for (dv in typingDotViews) {
                dv.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(dotColor)
                }
            }
        }
        fun syncTypingBanner() {
            val wasVisible = typingRow.visibility == View.VISIBLE
            when {
                aiIsThinkingInFriendChat -> {
                    val aiCol = if (isLight) Color.parseColor("#6366F1") else GOLD_BRIGHT
                    styleTypingDotColors(aiCol)
                    tvTypingLbl.text = "Nova AI is thinking..."
                    tvTypingLbl.setTextColor(if (isLight) Color.parseColor("#475569") else Color.parseColor("#CBD5E1"))
                    typingRow.visibility = View.VISIBLE
                }
                friendIsTypingLive -> {
                    styleTypingDotColors(GREEN)
                    tvTypingLbl.text = "${friend.name} is typing..."
                    tvTypingLbl.setTextColor(if (isLight) Color.parseColor("#475569") else Color.parseColor("#94A3B8"))
                    typingRow.visibility = View.VISIBLE
                }
                else -> {
                    typingRow.visibility = View.GONE
                    mainHandler.removeCallbacks(typingDotsAnim)
                    for (dv in typingDotViews) {
                        dv.animate().cancel()
                        dv.translationY = 0f; dv.scaleX = 1f; dv.scaleY = 1f; dv.alpha = 0.45f
                    }
                    return
                }
            }
            mainHandler.removeCallbacks(typingDotsAnim)
            mainHandler.post(typingDotsAnim)
            if (!wasVisible) {
                typingRow.alpha = 0f
                typingRow.translationY = dp(4).toFloat()
                typingRow.animate().alpha(1f).translationY(0f).setDuration(150L).setInterpolator(DecelerateInterpolator()).start()
                // Only auto-nudge to bottom if user is already viewing the bottom of the chat!
                val nearBottom = chatList.count <= 2 || chatList.lastVisiblePosition >= (chatList.count - 3)
                if (nearBottom && !chatSearchActiveRef) {
                    chatList.post {
                        if (dlg.isShowing && typingRow.visibility == View.VISIBLE) {
                            chatList.setSelection((chatList.count - 1).coerceAtLeast(0))
                        }
                    }
                }
            }
        }

        val seenRenderedIds = HashSet<String>()
        var hasCompletedInitialRender = false

        lateinit var applyThemeChrome: () -> Unit
        lateinit var renderChatMessages: (Boolean) -> Unit
        lateinit var expandVisibleHistoryPreservingScroll: (Int) -> Unit

        fun rebuildOverflowMenu() {
            menuCard.removeAllViews()
            menuCard.background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                if (isLight) intArrayOf(Color.parseColor("#E8FFFFFF"), Color.parseColor("#DCF1F5FD"))
                else intArrayOf(Color.parseColor("#D41A2236"), Color.parseColor("#CC111726"))
            ).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), if (isLight) Color.parseColor("#260F172A") else Color.parseColor("#38FFFFFF"))
            }
            fun addMenuRow(iconKind: String, title: String, iconTint: Int, textTint: Int = colTextPrimary(), onClick: () -> Unit) {
                val item = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(16), dp(14), dp(16), dp(14))
                    setOnClickListener { closeMenu(); onClick() }
                }
                item.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(16) }
                    setImageDrawable(FzGlyph(iconKind, iconTint))
                })
                item.addView(TextView(activity).apply {
                    text = title
                    setTextColor(textTint)
                    textSize = 15.6f
                    setTypeface(null, Typeface.NORMAL)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                springTap(item, 0.95f)
                menuCard.addView(item)
            }
            val fgCol = colTextPrimary()
            val redCol = Color.parseColor("#F87171")
            // 1. Search (TOP)
            addMenuRow("search", "Search", fgCol, fgCol) { enterChatSearchMode() }
            // 2. Change Wallpaper
            addMenuRow("wallpaper", "Change Wallpaper", fgCol, fgCol) { openChatWallpaperPickerSheet() }
            // 2b. Chat Bubble Style (4 Cute + 2 Alag + Classic)
            addMenuRow("chat", "Chat Bubbles", Color.parseColor("#F472B6"), fgCol) {
                openBubbleStudioInitialTab = 0
                openChatBubbleStylePickerSheet()
            }
            // 2c. Telegram-Style Quote & Reply Colors + 25 Icons
            addMenuRow("quote_text", "Quote & Reply Style", Color.parseColor("#38BDF8"), fgCol) {
                openBubbleStudioInitialTab = 2
                openChatBubbleStylePickerSheet()
            }
            // 2d. Header & Footer Chrome Style (Off / Auto-Match / Custom)
            addMenuRow("sparkle", "Header & Footer Style", Color.parseColor("#F5D67B"), fgCol) {
                openBubbleStudioInitialTab = 3
                openChatBubbleStylePickerSheet()
            }
            // 2e. Agreements & Promises Tab
            val activeAgrCntMenu = getAgreementsWith(activity, friend.uid).count { it.status == "ACTIVE" || it.status == "PENDING" }
            addMenuRow(
                "contract",
                if (activeAgrCntMenu > 0) "Agreements ($activeAgrCntMenu)" else "Agreements",
                Color.parseColor("#D4AF37"),
                fgCol
            ) {
                openUnifiedMediaHubCb?.invoke("AGREEMENT")
            }
            // 3. Invite to Live Room
            addMenuRow("room_invite", "Invite to Live Room", if (isLight) Color.parseColor("#059669") else GREEN, fgCol) {
                inviteFriendToRoom(activity, friend) { _, msg -> Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show() }
            }
            // 3b. Add Home Screen Chat Shortcut (Lock Supported!)
            addMenuRow("shortcut_home", "Add Chat Shortcut", ACCENT_SKY, fgCol) {
                pinChatShortcutToHomeScreen(activity, friendProfiles[friend.uid] ?: friend)
            }
            // 4. Clear All Chat
            addMenuRow("trash", "Clear All Chat", fgCol, fgCol) {
                showGlassConfirmSheet(
                    title = "Clear All Chat?",
                    subtitle = "Remove all local chat messages with ${friend.name}?",
                    confirmLabel = "Clear",
                    confirmBg = Color.parseColor("#EF4444"),
                    confirmTextCol = Color.WHITE
                ) {
                    clearLocalChatWith(activity, friend.uid)
                    Toast.makeText(activity, "Chat cleared", Toast.LENGTH_SHORT).show()
                }
            }
            // 5. Block Friend
            addMenuRow("block", "Block ${friend.name}", redCol, redCol) {
                showGlassConfirmSheet(
                    title = "Block ${friend.name}?",
                    subtitle = "Block ${friend.name} and stop receiving messages?",
                    confirmLabel = "Block",
                    confirmBg = Color.parseColor("#EF4444"),
                    confirmTextCol = Color.WHITE
                ) {
                    blockUser(activity, friend) {
                        Toast.makeText(activity, "Blocked ${friend.name}", Toast.LENGTH_SHORT).show()
                        dlg.dismiss()
                    }
                }
            }
        }

        applyThemeChrome = {
            rootFrame.setBackgroundColor(if (isLight) Color.parseColor("#EEF2F8") else Color.parseColor("#0B0F1A"))
            wallpaperView.lightMode = isLight
            wallpaperView.invalidate()

            headerDock.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (isLight) intArrayOf(Color.parseColor("#78F5F8FD"), Color.parseColor("#32F5F8FD"), Color.TRANSPARENT)
                else intArrayOf(Color.parseColor("#88070A10"), Color.parseColor("#36070A10"), Color.TRANSPARENT)
            )
            syncHeaderMergedChrome()
            chatFrostedMultiHeader.updateStyle(
                newCornerRadiusPx = dp(29).toFloat(),
                newTintColor = if (isLight) Color.parseColor("#80FFFFFF") else Color.parseColor("#7412192A"),
                newStrokeColor = Color.parseColor("#663B82F6")
            )
            multiSelectHeader.background = chatFrostedMultiHeader
            btnSelClose.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivSelClose.setImageDrawable(FzGlyph("close", colIconTint()))
            tvSelCount.setTextColor(colTextPrimary())
            btnSelForward.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivSelForward.setImageDrawable(FzGlyph("share_fwd", GREEN))
            btnSelCopy.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivSelCopy.setImageDrawable(FzGlyph("copy", ACCENT_SKY))
            btnSelDelete.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22EF4444")) }
            ivSelDelete.setImageDrawable(FzGlyph("trash", Color.parseColor("#EF4444")))
            syncHeaderMergedChrome()
            tvRoomLyricsSongTitle.setTextColor(if (isLight) ACCENT_BLUE else Color.parseColor("#93C5FD"))
            tvRoomLyricsTag.setTextColor(if (isLight) Color.parseColor("#047857") else Color.parseColor("#6EE7B7"))
            tvRoomLyricsTag.background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(if (isLight) Color.parseColor("#1A10B981") else Color.parseColor("#2910B981"))
            }
            roomLyricsKineticView.setTextColor(colTextPrimary())
            roomLyricsKineticView.setTypeface(activeChatTypeface)
            btnRoomLyricsRight.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(if (isLight) 24 else 38, 59, 130, 246))
            }
            tvPinnedTitle.setTextColor(if (isLight) ACCENT_BLUE else Color.parseColor("#93C5FD"))
            tvPinnedSub.setTextColor(colTextSub())
            tvPinnedCountBadge.setTextColor(if (isLight) ACCENT_BLUE else Color.parseColor("#93C5FD"))
            tvPinnedCountBadge.background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(if (isLight) Color.parseColor("#182563EB") else Color.parseColor("#293B82F6"))
            }
            val multiPin = activePinnedIds.size >= 2
            btnUnpinBanner.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (multiPin) Color.argb(if (isLight) 24 else 38, 59, 130, 246) else colIconPillBg())
            }
            ivPinBannerRight.setImageDrawable(FzGlyph(if (multiPin) "pin_list" else "close", if (multiPin) ACCENT_SKY else colIconTint()))
            tvFloatingDate.setTextColor(colDatePillFg())
            tvFloatingDate.background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(colDatePillBg())
                setStroke(dp(1), colHeaderStroke())
            }
            voiceRecBar.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, colComposerBg()).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), Color.parseColor("#66EF4444"))
            }
            tvRecTimer.setTextColor(colTextPrimary())
            tvRecHint.setTextColor(colTextSub())
            syncHeaderMergedChrome()
            chatFrostedSearchHeader.updateStyle(
                newCornerRadiusPx = dp(29).toFloat(),
                newTintColor = if (isLight) Color.parseColor("#80FFFFFF") else Color.parseColor("#7412192A"),
                newStrokeColor = Color.parseColor("#663B82F6")
            )
            chatSearchHeader.background = chatFrostedSearchHeader
            btnSrClose.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivSrClose.setImageDrawable(FzGlyph("back", colIconTint()))
            btnSrClear.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivSrClear.setImageDrawable(FzGlyph("close", colIconTint()))
            etChatSearch.setTextColor(colTextPrimary())
            etChatSearch.setHintTextColor(colTextSub())
            searchDateChipRow.background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(if (isLight) Color.parseColor("#E0ECFF") else Color.parseColor("#F019253C"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            ivSrDateChipIc.setImageDrawable(FzGlyph("calendar_search", ACCENT_SKY))
            tvSrDateChipLbl.setTextColor(if (isLight) ACCENT_BLUE else Color.parseColor("#93C5FD"))
            ivSrDateChipClear.setImageDrawable(FzGlyph("close", if (isLight) ACCENT_BLUE else Color.parseColor("#93C5FD")))
            searchListOverlay.setBackgroundColor(if (isLight) Color.parseColor("#F6F8FC") else Color.parseColor("#0B0F1A"))
            tvSearchListEmpty.setTextColor(colTextSub())
            searchBottomDock.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (isLight) intArrayOf(Color.TRANSPARENT, Color.parseColor("#E0EDF3FB"), Color.parseColor("#FAEDF3FB"))
                else intArrayOf(Color.TRANSPARENT, Color.parseColor("#D9070A10"), Color.parseColor("#FA070A10"))
            )
            val sbFrost = chatFrostedSearchBottomRef ?: LiveFrostedGlassDrawable(
                hostProvider = { searchBottomCapsule },
                backdropSources = { listOf(wallpaperView, chatList) },
                cornerRadiusPx = dp(26).toFloat(),
                tintColor = if (isLight) Color.parseColor("#84FFFFFF") else Color.parseColor("#7812192A"),
                strokeColor = colHeaderStroke(),
                strokeWidthPx = dp(1).toFloat(),
                blurRadius = 4,
                downscale = 0.20f
            ).also { chatFrostedSearchBottomRef = it }
            sbFrost.updateStyle(
                newCornerRadiusPx = dp(26).toFloat(),
                newTintColor = if (isLight) Color.parseColor("#84FFFFFF") else Color.parseColor("#7812192A"),
                newStrokeColor = colHeaderStroke()
            )
            searchBottomCapsule.background = sbFrost
            val hasDateF = activeSearchDateBucket != null
            btnSrCalendar.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (hasDateF) Color.argb(42, 56, 189, 248) else colIconPillBg())
                if (hasDateF) setStroke(dp(1), Color.parseColor("#8838BDF8"))
            }
            ivSrCalendar.setImageDrawable(FzGlyph("calendar_search", if (hasDateF) ACCENT_SKY else colIconTint()))
            tvSrStats.setTextColor(colTextPrimary())
            btnSrToggleView.setTextColor(if (isLight) ACCENT_BLUE else Color.parseColor("#7DD3FC"))
            btnSrPrev.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, colHeaderBg()).apply {
                shape = GradientDrawable.OVAL; setStroke(dp(1), colHeaderStroke())
            }
            ivSrPrev.setImageDrawable(FzGlyph("arrow_up", colIconTint()))
            btnSrNext.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, colHeaderBg()).apply {
                shape = GradientDrawable.OVAL; setStroke(dp(1), colHeaderStroke())
            }
            ivSrNext.setImageDrawable(FzGlyph("arrow_down", colIconTint()))
            btnScrollToBottom.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, colHeaderBg()).apply {
                shape = GradientDrawable.OVAL; setStroke(dp(1), colHeaderStroke())
            }
            ivScrollToBottom.setImageDrawable(FzGlyph("arrow_down", colIconTint()))
            syncUnreadReactionFab()
            btnAttachMedia.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivAttachGlyph.setImageDrawable(FzGlyph("attach", colIconTint()))
            tvFriendName.setTextColor(colTextPrimary())

            floatingBottomWrap.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (isLight) intArrayOf(Color.TRANSPARENT, Color.parseColor("#42EDF3FB"), Color.parseColor("#92EDF3FB"))
                else intArrayOf(Color.TRANSPARENT, Color.parseColor("#48070A10"), Color.parseColor("#99070A10"))
            )
            refreshChatChromeBlur(true)
            typingRow.background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(if (isLight) Color.parseColor("#CCFFFFFF") else Color.parseColor("#8C0E1422"))
            }
            if (friendIsTypingLive || aiIsThinkingInFriendChat) {
                tvTypingLbl.setTextColor(if (isLight) Color.parseColor("#475569") else Color.parseColor("#94A3B8"))
            }
            aiMentionSuggestPill.background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(if (isLight) Color.parseColor("#FAFFFFFF") else Color.parseColor("#F2151C2E"))
                setStroke(dp(1), Color.parseColor(if (isLight) "#552563EB" else "#66F5D67B"))
            }
            stickerSuggestCard.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(if (isLight) Color.parseColor("#FAFFFFFF") else Color.parseColor("#F2141B2B"))
                setStroke(dp(1), colHeaderStroke())
            }
            btnCloseStickerSuggest.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(colIconPillBg())
                setStroke(dp(1), colHeaderStroke())
            }
            ivCloseStickerSuggest.setImageDrawable(FzGlyph("close", colIconTint()))
            tvAiSuggestLbl.setTextColor(if (isLight) ACCENT_BLUE else GOLD_BRIGHT)
            styleMarkdownTogglePill()
            tvReplyTitle.setTextColor(if (isLight) ACCENT_BLUE else Color.parseColor("#93C5FD"))
            tvReplySub.setTextColor(colTextSub())
            btnReplyCancel.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
            ivReplyCancel.setImageDrawable(FzGlyph("close", colIconTint()))
            syncComposerMergedChrome()
            etMsg.setTextColor(colTextPrimary())
            etMsg.setHintTextColor(if (isLight) Color.parseColor("#94A3B8") else Color.parseColor("#64748B"))
            emptyStateOverlay.background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(if (isLight) Color.parseColor("#E6FFFFFF") else Color.parseColor("#C8131A29"))
                setStroke(dp(1), colHeaderStroke())
            }
            tvEmptyTitle.setTextColor(colTextPrimary())
            tvEmptySub.setTextColor(colTextSub())
            syncEmojiToggleIcon()
            refreshFriendHeaderStatus()
            rebuildOverflowMenu()
        }

        menuBackdrop.setOnClickListener { closeMenu() }
        btnMenu.setOnClickListener {
            if (menuBackdrop.visibility == View.VISIBLE) closeMenu()
            else {
                releaseMenuBlurSnap()
                val blurPair = captureLocalizedBlurBackdropSnapshot(rootFrame)
                activeMenuBlurSnap = blurPair?.first
                val mLp = menuCard.layoutParams as FrameLayout.LayoutParams
                val mW = mLp.width.coerceAtLeast(dp(258))
                menuCard.measure(
                    View.MeasureSpec.makeMeasureSpec(mW, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                )
                val mH = menuCard.measuredHeight.coerceAtLeast(dp(240))
                val mLeft = (rootFrame.width - mW - mLp.marginEnd).coerceAtLeast(dp(12))
                val mTop = mLp.topMargin
                menuCard.background = createLocalizedFrostedGlassDrawable(
                    blurredSnap = blurPair?.first,
                    snapScale = blurPair?.second ?: 0.15f,
                    regionLeftPx = mLeft,
                    regionTopPx = mTop,
                    regionWidthPx = mW,
                    regionHeightPx = mH,
                    cornerRadiusPx = dp(22).toFloat(),
                    tintColor = if (isLight) Color.parseColor("#C8FFFFFF") else Color.parseColor("#B8141C2E"),
                    strokeColor = if (isLight) Color.parseColor("#2A0F172A") else Color.parseColor("#38FFFFFF"),
                    strokeWidthPx = dp(1).toFloat()
                )
                menuBackdrop.visibility = View.VISIBLE; menuBackdrop.isClickable = true; menuBackdrop.isFocusable = true
                menuCard.pivotX = mW.toFloat(); menuCard.pivotY = 0f
                menuCard.alpha = 0f; menuCard.scaleX = 0.88f; menuCard.scaleY = 0.88f
                menuCard.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(170L).setInterpolator(DecelerateInterpolator(1.4f)).start()
            }
        }

        fun resolveCircleStatus(m: DirectChatMessage, onBlueBubble: Boolean = true): Pair<String, Int> {
            return when {
                m.readAtMs > 0L -> "circle_check_big" to (if (onBlueBubble) Color.parseColor("#A5F3FC") else Color.parseColor("#0EA5E9"))
                m.deliveredAtMs > 0L -> "circle_check" to (if (onBlueBubble) Color.parseColor("#E0F2FE") else GREEN)
                m.sentToCloud -> "circle_arrow_up" to (if (onBlueBubble) Color.parseColor("#BFDBFE") else colTextSub())
                else -> "circle_ellipsis" to (if (onBlueBubble) Color.parseColor("#93C5FD") else colTextSub())
            }
        }

        // ================= MULTI-SELECT (CLEAN WA HIGHLIGHT — ZERO SIDE BOXES!) & REACTIONS ENGINE =================
        val myUidKey = safeKey(myUid)
        val renderedRowWraps = LinkedHashMap<String, LinearLayout>()
        val renderedContentSigs = HashMap<String, String>()
        val renderedStatusIcons = HashMap<String, Pair<ImageView, Boolean>>()
        val renderedReactionBars = HashMap<String, LinearLayout>()
        val renderedReactionJsonById = HashMap<String, String>()
        val renderedReactionDarkById = HashMap<String, Boolean>()
        val renderedProgressRings = HashMap<String, Triple<View, CircularProgressRingView, TextView>>()
        data class VoiceRowBinding(val ivPlay: ImageView, val wave: VoiceWaveformView, val tvDur: TextView, val tvSpeed: TextView, val totalDurMs: Long, val isMine: Boolean)
        val renderedVoiceRows = HashMap<String, VoiceRowBinding>()
        val renderedSelectableTvs = HashMap<String, Pair<TextView, DirectChatMessage>>()
        val renderedMessageTextViews = HashMap<String, MutableList<TextView>>()
        var activeQuoteFlashTask: Runnable? = null
        var activeSearchQueryText = ""
        var lastRenderedMsgIds = ArrayList<String>()
        var lastRenderedDayBucket = -1
        var lastRenderedIsLight: Boolean? = null
        var visibleMsgLimit = 60

        fun getFreshMessageById(msgId: String): DirectChatMessage? =
            getLocalMessagesWith(activity, fKey).firstOrNull { it.id == msgId }

        fun getMyReactionInMap(rMap: Map<String, String>): String? =
            rMap[myUidKey] ?: rMap[myUid]

        fun updateSelectionVisualOnView(rowView: View?, id: String) {
            if (rowView == null) return
            val isSel = selectedMsgIds.contains(id)
            rowView.background = if (isSel) {
                GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(if (isLight) Color.parseColor("#4D1E3A8A") else Color.parseColor("#6B1D4ED8"))
                }
            } else null
        }

        fun updateSelectionVisualForId(id: String) {
            updateSelectionVisualOnView(rowViewCache.get(id)?.second ?: renderedRowWraps[id], id)
        }

        fun syncMultiSelectBarUi() {
            if (multiSelectActive && selectedMsgIds.isEmpty()) {
                multiSelectActive = false
            }
            syncUnreadReactionFab()
            if (multiSelectActive) {
                headerMergedCard.visibility = View.GONE
                agreementBanner.visibility = View.GONE
                headerLyricsDivider.visibility = View.GONE
                pinnedBanner.visibility = View.GONE
                roomLyricsBanner.visibility = View.GONE
                headerPinDivider.visibility = View.GONE
                multiSelectHeader.visibility = View.VISIBLE
                tvSelCount.text = "${selectedMsgIds.size} selected"
            } else {
                multiSelectHeader.visibility = View.GONE
                headerMergedCard.visibility = if (chatSearchActive) View.GONE else View.VISIBLE
                if (!chatSearchActive) {
                    refreshAgreementBannerCb?.invoke()
                    syncLiveRoomLyricsCb?.invoke()
                    if (!agreementBannerActive && !roomLyricsActive) refreshPinnedBannerCb?.invoke(true)
                }
            }
            val singleSelId = if (multiSelectActive && selectedMsgIds.size == 1) selectedMsgIds.first() else null
            for (id in renderedRowWraps.keys) updateSelectionVisualForId(id)
            for ((id, pair) in renderedSelectableTvs) {
                val tv = pair.first
                val msgObj = pair.second
                val allowSelect = (id == singleSelId)
                if (tv.isTextSelectable != allowSelect) {
                    tv.setTextIsSelectable(allowSelect)
                    if (allowSelect) {
                        tv.customSelectionActionModeCallback = object : android.view.ActionMode.Callback {
                            private val QUOTE_MENU_ID = 98765
                            override fun onCreateActionMode(mode: android.view.ActionMode?, menu: android.view.Menu?): Boolean {
                                menu?.add(0, QUOTE_MENU_ID, 0, "Quote")?.setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS)
                                return true
                            }
                            override fun onPrepareActionMode(mode: android.view.ActionMode?, menu: android.view.Menu?): Boolean = false
                            override fun onActionItemClicked(mode: android.view.ActionMode?, item: android.view.MenuItem?): Boolean {
                                if (item?.itemId == QUOTE_MENU_ID) {
                                    val fullStr = tv.text?.toString().orEmpty()
                                    val st = tv.selectionStart.coerceIn(0, fullStr.length)
                                    val ed = tv.selectionEnd.coerceIn(0, fullStr.length)
                                    val a = minOf(st, ed); val b = maxOf(st, ed)
                                    val picked = if (b > a) fullStr.substring(a, b).trim() else msgObj.text.trim()
                                    mode?.finish()
                                    selectedMsgIds.clear()
                                    multiSelectActive = false
                                    syncMultiSelectBarUi()
                                    if (picked.isNotBlank()) {
                                        setReplyTarget(msgObj, openKeyboard = true, customQuote = picked)
                                    }
                                    return true
                                }
                                return false
                            }
                            override fun onDestroyActionMode(mode: android.view.ActionMode?) {}
                        }
                    } else {
                        tv.customSelectionActionModeCallback = null
                    }
                }
            }
        }

        fun exitMultiSelectMode() {
            if (!multiSelectActive && selectedMsgIds.isEmpty()) return
            selectedMsgIds.clear()
            multiSelectActive = false
            syncMultiSelectBarUi()
        }

        fun toggleMessageSelection(msgId: String) {
            if (!multiSelectActive) multiSelectActive = true
            if (selectedMsgIds.contains(msgId)) selectedMsgIds.remove(msgId)
            else selectedMsgIds.add(msgId)
            rootFrame.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            syncMultiSelectBarUi()
        }

        fun showFloatingReactionBurst(msgId: String, explicitAnchor: View?, emojiUnicode: String) {
            // Authentic 144Hz Telegram-Exact Reaction Animation:
            // - Locked 100% onto the EXACT emoji inside the reaction pill (never drifting outside!)
            // - Layer 1: Real Telegram `.tgs` Lottie animated emoji (or juicy elastic iOS pop) right on the emoji slot
            // - Layer 2: Tight around-emoji Telegram reaction effect (HA/lol, glossy hearts, flames, confetti, teardrops)
            fun findLiveReactionStripOnScreen(): LinearLayout? {
                val first = chatList.firstVisiblePosition
                val last = chatList.lastVisiblePosition
                for (pos in first..last) {
                    val item = displayRows.getOrNull(pos)
                    if (item is ChatListRow.MsgRow && item.msg.id == msgId) {
                        val slot = chatList.getChildAt(pos - first) as? ViewGroup
                        val strip = slot?.findViewWithTag<LinearLayout>("react_strip_$msgId")
                        if (strip != null && strip.isAttachedToWindow) return strip
                    }
                }
                return renderedReactionBars[msgId]?.takeIf { it.isAttachedToWindow }
            }

            fun playTightPillEffect(attempt: Int) {
                if (!dlg.isShowing) return
                val rw = rootFrame.width.coerceAtLeast(dp(320))
                val rh = rootFrame.height.coerceAtLeast(dp(500))
                val liveStrip = findLiveReactionStripOnScreen()

                if (attempt < 4 && (liveStrip == null || liveStrip.visibility != View.VISIBLE || liveStrip.childCount == 0 || liveStrip.width <= 0 || liveStrip.height <= 0)) {
                    rootFrame.postDelayed({ playTightPillEffect(attempt + 1) }, 22L)
                    return
                }

                var targetChip: View? = null
                if (liveStrip != null && liveStrip.visibility == View.VISIBLE && liveStrip.childCount > 0) {
                    for (ci in 0 until liveStrip.childCount) {
                        val ch = liveStrip.getChildAt(ci)
                        if (ch.tag == emojiUnicode) { targetChip = ch; break }
                    }
                    if (targetChip == null) targetChip = liveStrip.getChildAt(0)
                }
                val pillView = targetChip?.takeIf { it.width > 0 && it.height > 0 }
                    ?: liveStrip?.takeIf { it.width > 0 && it.height > 0 }
                    ?: explicitAnchor?.takeIf { it.isAttachedToWindow && it.width > 0 && it.height > 0 }
                    ?: return

                val emSlot = pillView.findViewWithTag<FrameLayout>("emoji_slot")
                val emTv = pillView.findViewWithTag<TextView>("emoji_tv")
                val anchorTarget: View = emSlot?.takeIf { it.width > 0 && it.height > 0 }
                    ?: emTv?.takeIf { it.width > 0 && it.height > 0 }
                    ?: pillView

                // 1. Subtle Telegram pill micro-nudge (compact, stays inside its own space!)
                pillView.animate().cancel()
                pillView.scaleX = 0.90f; pillView.scaleY = 0.90f
                pillView.animate()
                    .scaleX(1.05f).scaleY(1.05f)
                    .setDuration(125L)
                    .setInterpolator(OvershootInterpolator(1.5f))
                    .withEndAction {
                        pillView.animate().scaleX(1f).scaleY(1f).setDuration(110L).setInterpolator(DecelerateInterpolator()).start()
                    }
                    .start()

                // Compute pixel-exact center of the EMOJI inside the reaction pill
                val rootLoc = IntArray(2)
                val ancLoc = IntArray(2)
                rootFrame.getLocationInWindow(rootLoc)
                anchorTarget.getLocationInWindow(ancLoc)
                val cx = (ancLoc[0] - rootLoc[0] + anchorTarget.width * 0.5f).coerceIn(dp(18).toFloat(), (rw - dp(18)).toFloat())
                val cy = (ancLoc[1] - rootLoc[1] + anchorTarget.height * 0.5f).coerceIn(dp(50).toFloat(), (rh - dp(54)).toFloat())

                // 2. Layer A — Scroll-Locked In-Pill Animated Emoji (mounted DIRECTLY inside emoji_slot -> NEVER runs away on swipe/scroll & plays FULL duration!)
                val tgsEmojiFile = resolveTgsFileForEmoji(activity, emojiUnicode)
                if (tgsEmojiFile != null && emTv != null && emSlot != null) {
                    // Clean any previous active Lottie inside this slot first
                    emSlot.findViewWithTag<View>("active_rx_lottie")?.let { oldL ->
                        try { (oldL as? LottieAnimationView)?.cancelAnimation(); emSlot.removeView(oldL) } catch (_: Throwable) {}
                    }
                    val slotPx = maxOf(emSlot.width, emSlot.height, dp(20)).coerceIn(dp(20), dp(24))
                    val lottieCenter = LottieAnimationView(activity).apply {
                        tag = "active_rx_lottie"
                        isClickable = false; isFocusable = false
                        layoutParams = FrameLayout.LayoutParams(slotPx, slotPx, Gravity.CENTER)
                        scaleX = 0.92f; scaleY = 0.92f
                    }
                    emTv.alpha = 0f
                    emSlot.addView(lottieCenter)
                    var cleanedUp = false
                    var safetyTimeoutTask: Runnable? = null
                    fun finishCenterEmoji() {
                        if (cleanedUp) return
                        cleanedUp = true
                        safetyTimeoutTask?.let { mainHandler.removeCallbacks(it) }
                        try {
                            lottieCenter.animate().cancel()
                            lottieCenter.cancelAnimation()
                            emSlot.removeView(lottieCenter)
                        } catch (_: Throwable) {}
                        emTv.alpha = 1f
                    }
                    lottieCenter.animate()
                        .scaleX(1.08f).scaleY(1.08f)
                        .setDuration(130L)
                        .setInterpolator(OvershootInterpolator(1.3f))
                        .withEndAction {
                            if (!cleanedUp) {
                                lottieCenter.animate().scaleX(1f).scaleY(1f).setDuration(120L).setInterpolator(DecelerateInterpolator()).start()
                            }
                        }
                        .start()
                    val fallbackTask = Runnable { finishCenterEmoji() }
                    safetyTimeoutTask = fallbackTask
                    mainHandler.postDelayed(fallbackTask, 4800L)
                    loadTgsIntoLottieView(
                        lottieView = lottieCenter,
                        tgsFile = tgsEmojiFile,
                        loop = false,
                        autoPlay = true,
                        onDurationMs = { realDurMs ->
                            if (!cleanedUp) {
                                mainHandler.removeCallbacks(fallbackTask)
                                mainHandler.postDelayed(fallbackTask, (realDurMs + 550L).coerceIn(1800L, 6500L))
                            }
                        },
                        onFinished = {
                            // Crossfade cleanly back to static emoji right at the real end of animation!
                            if (!cleanedUp) {
                                emTv.alpha = 1f
                                lottieCenter.animate().alpha(0f).setDuration(120L).withEndAction { finishCenterEmoji() }.start()
                            }
                        }
                    )
                } else if (emTv != null) {
                    emTv.animate().cancel()
                    emTv.alpha = 1f
                    emTv.scaleX = 0.78f; emTv.scaleY = 0.78f; emTv.rotation = -11f
                    emTv.animate()
                        .scaleX(1.16f).scaleY(1.16f).rotation(7f)
                        .setDuration(145L)
                        .setInterpolator(OvershootInterpolator(1.6f))
                        .withEndAction {
                            emTv.animate()
                                .scaleX(1f).scaleY(1f).rotation(0f)
                                .setDuration(145L)
                                .setInterpolator(DecelerateInterpolator())
                                .start()
                        }
                        .start()
                }

                // 3. Layer B — Tight Telegram Around-Emoji Effect (tracks pill live on scroll/swipe & plays full duration!)
                val exactTgsEffect = resolveTgsReactionEffectForEmoji(activity, emojiUnicode)
                if (exactTgsEffect != null) {
                    val fxPx = dp(84)
                    val lottieFx = LottieAnimationView(activity).apply {
                        elevation = dp(27).toFloat()
                        isClickable = false; isFocusable = false
                        layoutParams = FrameLayout.LayoutParams(fxPx, fxPx, Gravity.TOP or Gravity.START)
                        translationX = cx - fxPx * 0.5f
                        translationY = cy - fxPx * 0.5f
                    }
                    rootFrame.addView(lottieFx)
                    var fxCleaned = false
                    var fxTimeoutTask: Runnable? = null
                    val fxTrackHostLoc = IntArray(2)
                    val fxTrackAncLoc = IntArray(2)
                    lateinit var preDrawSync: ViewTreeObserver.OnPreDrawListener
                    fun cleanFx() {
                        if (fxCleaned) return
                        fxCleaned = true
                        fxTimeoutTask?.let { mainHandler.removeCallbacks(it) }
                        try { rootFrame.viewTreeObserver.removeOnPreDrawListener(preDrawSync) } catch (_: Throwable) {}
                        try { lottieFx.cancelAnimation(); rootFrame.removeView(lottieFx) } catch (_: Throwable) {}
                    }
                    preDrawSync = ViewTreeObserver.OnPreDrawListener {
                        if (!fxCleaned) {
                            if (!anchorTarget.isAttachedToWindow || !rootFrame.isAttachedToWindow || anchorTarget.width <= 0) {
                                cleanFx()
                            } else {
                                rootFrame.getLocationInWindow(fxTrackHostLoc)
                                anchorTarget.getLocationInWindow(fxTrackAncLoc)
                                val nx = fxTrackAncLoc[0] - fxTrackHostLoc[0] + anchorTarget.width * 0.5f
                                val ny = fxTrackAncLoc[1] - fxTrackHostLoc[1] + anchorTarget.height * 0.5f
                                if (ny < -fxPx || ny > rootFrame.height + fxPx) {
                                    lottieFx.visibility = View.INVISIBLE
                                } else {
                                    lottieFx.visibility = View.VISIBLE
                                    lottieFx.translationX = nx - fxPx * 0.5f
                                    lottieFx.translationY = ny - fxPx * 0.5f
                                }
                            }
                        }
                        true
                    }
                    try { rootFrame.viewTreeObserver.addOnPreDrawListener(preDrawSync) } catch (_: Throwable) {}
                    val fxFallback = Runnable { cleanFx() }
                    fxTimeoutTask = fxFallback
                    mainHandler.postDelayed(fxFallback, 4500L)
                    loadTgsIntoLottieView(
                        lottieView = lottieFx,
                        tgsFile = exactTgsEffect,
                        loop = false,
                        autoPlay = true,
                        onDurationMs = { realDurMs ->
                            if (!fxCleaned) {
                                mainHandler.removeCallbacks(fxFallback)
                                mainHandler.postDelayed(fxFallback, (realDurMs + 500L).coerceIn(1600L, 6500L))
                            }
                        },
                        onFinished = { cleanFx() }
                    )
                } else {
                    val burstView = TelegramReactionBurstView(
                        ctx = activity,
                        anchorView = anchorTarget,
                        hostView = rootFrame,
                        originX = cx,
                        originY = cy,
                        emojiStr = emojiUnicode,
                        emojiTf = getIosEmojiTypeface(activity)
                    ).apply {
                        elevation = dp(26).toFloat()
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    }
                    rootFrame.addView(burstView)
                    burstView.startAndCleanup(rootFrame)
                }
            }
            playTightPillEffect(0)
        }

        fun applyVipReactionWithEffect(msgId: String, emojiUnicode: String, explicitAnchor: View? = null) {
            val fresh = getFreshMessageById(msgId)
            val prevMine = fresh?.let { getMyReactionInMap(parseReactionsMap(it.reactionsJson)) }
            toggleVipReactionOnMessage(activity, friend.uid, msgId, emojiUnicode)
            if (prevMine != emojiUnicode) {
                renderChatMessages(false)
                rootFrame.post {
                    if (dlg.isShowing) showFloatingReactionBurst(msgId, explicitAnchor, emojiUnicode)
                }
            }
        }

        fun triggerDoubleTapVipReaction(msgId: String, anchorView: View) {
            val topEmoji = getTopVipReactionEmojis(activity, 1).firstOrNull() ?: return
            anchorView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            applyVipReactionWithEffect(msgId, topEmoji, anchorView)
        }

        fun showSmartDeleteMessagesSheet(targetMsgs: List<DirectChatMessage>) {
            if (targetMsgs.isEmpty()) return
            val allEligibleBoth = targetMsgs.all { canDeleteMessageForEveryone(it, myUid) }
            val dDlg = Dialog(activity)
            dDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    if (isLight) intArrayOf(Color.parseColor("#FCFFFFFF"), Color.parseColor("#FCF4F7FC"))
                    else intArrayOf(Color.parseColor("#F8141B2B"), Color.parseColor("#FC090D16"))
                ).apply {
                    cornerRadius = dp(24).toFloat()
                    setStroke(dp(1), colHeaderStroke())
                }
                setPadding(dp(18), dp(18), dp(18), dp(16))
            }
            val cnt = targetMsgs.size
            card.addView(TextView(activity).apply {
                text = if (cnt == 1) "Delete Message?" else "Delete $cnt Messages?"
                setTextColor(colTextPrimary()); textSize = 17f; setTypeface(null, Typeface.BOLD)
            })
            card.addView(TextView(activity).apply {
                text = if (allEligibleBoth) {
                    "Sent within 6 hours — you can delete for both sides or only on your phone."
                } else {
                    "Delete ${if (cnt == 1) "this message" else "these $cnt messages"} from your device?"
                }
                setTextColor(colTextSub()); textSize = 12.2f; setPadding(0, dp(6), 0, dp(14))
            })

            val ids = targetMsgs.map { it.id }
            if (allEligibleBoth) {
                val btnBoth = TextView(activity).apply {
                    text = if (cnt == 1) "Delete for Everyone" else "Delete for Everyone ($cnt)"
                    gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13.2f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#EF4444")) }
                    setPadding(dp(12), dp(11), dp(12), dp(11))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                    setOnClickListener {
                        dDlg.dismiss()
                        exitMultiSelectMode()
                        deleteMessagesWithSync(activity, friend.uid, ids, forEveryone = true)
                        Toast.makeText(activity, "Deleted for everyone", Toast.LENGTH_SHORT).show()
                    }
                }
                springTap(btnBoth, 0.95f)
                card.addView(btnBoth)
            }

            val btnMe = TextView(activity).apply {
                text = if (cnt == 1) "Delete for Me" else "Delete for Me ($cnt)"
                gravity = Gravity.CENTER
                setTextColor(if (allEligibleBoth) Color.parseColor("#EF4444") else Color.WHITE)
                textSize = 13.2f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (allEligibleBoth) Color.parseColor("#1AEF4444") else Color.parseColor("#EF4444"))
                }
                setPadding(dp(12), dp(11), dp(12), dp(11))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                setOnClickListener {
                    dDlg.dismiss()
                    exitMultiSelectMode()
                    deleteMessagesWithSync(activity, friend.uid, ids, forEveryone = false)
                }
            }
            val btnCan = TextView(activity).apply {
                text = "Cancel"; gravity = Gravity.CENTER; setTextColor(colTextPrimary()); textSize = 13f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(colIconPillBg()) }
                setPadding(dp(12), dp(11), dp(12), dp(11))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setOnClickListener { dDlg.dismiss() }
            }
            springTap(btnMe, 0.95f); springTap(btnCan, 0.95f)
            card.addView(btnMe); card.addView(btnCan)

            dDlg.setContentView(card)
            dDlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setGravity(Gravity.CENTER)
                setLayout((activity.resources.displayMetrics.widthPixels * 0.84f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
                setDimAmount(0.55f)
            }
            dDlg.show()
        }

        // PHASE 3: FORWARD MESSAGES GLASS FRIEND-PICKER SHEET (SINGLE + MULTI-FRIEND + SEARCH)
        fun openForwardFriendsPickerSheet(msgsToForward: List<DirectChatMessage>) = uiCtx.openForwardFriendsPickerSheet(msgsToForward)

        btnSelClose.setOnClickListener { exitMultiSelectMode() }
        btnSelForward.setOnClickListener {
            val allMsgs = getLocalMessagesWith(activity, fKey)
            val chosen = allMsgs.filter { it.id in selectedMsgIds }
            if (chosen.isNotEmpty()) openForwardFriendsPickerSheet(chosen)
        }
        btnSelCopy.setOnClickListener {
            val allMsgs = getLocalMessagesWith(activity, fKey)
            val chosen = allMsgs.filter { it.id in selectedMsgIds }
            val combined = chosen.mapNotNull { m ->
                when {
                    m.text.isNotBlank() -> m.text
                    m.songTitle.isNotBlank() -> "${m.songTitle} - ${m.songArtist}"
                    else -> null
                }
            }.joinToString("\n")
            if (combined.isNotBlank()) {
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Selected Messages", combined))
                Toast.makeText(activity, "Copied ${chosen.size} message${if (chosen.size == 1) "" else "s"}", Toast.LENGTH_SHORT).show()
            }
            exitMultiSelectMode()
        }
        btnSelDelete.setOnClickListener {
            val allMsgs = getLocalMessagesWith(activity, fKey)
            val chosen = allMsgs.filter { it.id in selectedMsgIds }
            if (chosen.isNotEmpty()) showSmartDeleteMessagesSheet(chosen)
        }

        // FULL NATIVE EMOJI REACTION PICKER SHEET (All System Emojis — 0ms lag!)
        fun openVipReactionPickerSheet(msgId: String) = uiCtx.openVipReactionPickerSheet(msgId)

        // WA/TG REACTION DETAILS & QUICK-ADD SHEET (Native System Emojis!)
        fun openReactionDetailsSheet(msgId: String) = uiCtx.openReactionDetailsSheet(msgId)

        val cachedMyReactionPhotoUrl = NovaFriendZone.resolveMyDisplayPhotoLocalOrCloud(activity)
        val cachedMyReactionInitial = try { WidgetRefreshHelper.resolveFullUserName(activity, PrefsManager(activity)).firstOrNull()?.uppercaseChar()?.toString() } catch (_: Throwable) { null } ?: "Y"
        val cachedPeerReactionInitial = friend.name.firstOrNull()?.uppercaseChar()?.toString() ?: "F"

        // Populates Telegram-exact in-bubble reaction pills with [ Emoji + Circular User PFP(s) ]!
        fun bindReactionStrip(
            strip: LinearLayout,
            m: DirectChatMessage,
            animatePop: Boolean,
            onDarkBubble: Boolean = renderedReactionDarkById[m.id] ?: (!isLight)
        ) {
            val rMap = parseReactionsMap(m.reactionsJson)
            val emojiReactors = LinkedHashMap<String, ArrayList<Boolean>>() // true = me, false = friend
            val seenU = HashSet<String>()
            for ((uidKey, em) in rMap) {
                if (em.isNotBlank()) {
                    val normU = safeKey(uidKey)
                    if (!seenU.add(normU)) continue
                    val isSelfR = (normU == myUidKey || uidKey == myUid)
                    emojiReactors.getOrPut(em) { ArrayList(2) }.add(isSelfR)
                }
            }
            strip.removeAllViews()
            if (emojiReactors.isEmpty()) {
                strip.visibility = View.GONE
                return
            }
            strip.visibility = View.VISIBLE
            val myPhotoNow = cachedMyReactionPhotoUrl
            val friendPhotoNow = (friendProfiles[friend.uid]?.photoUrl?.takeIf { it.isNotBlank() } ?: friend.photoUrl)
            val myInitial = cachedMyReactionInitial
            val peerInitial = cachedPeerReactionInitial

            for ((em, reactors) in emojiReactors) {
                val isMineR = reactors.any { it }
                val pillFillCol = when {
                    isMineR && onDarkBubble -> Color.parseColor("#54090F1E")
                    isMineR -> Color.parseColor("#2E0F172A")
                    onDarkBubble -> Color.parseColor("#3D090F1E")
                    else -> Color.parseColor("#1F0F172A")
                }
                val pillStrokeCol = when {
                    isMineR && onDarkBubble -> Color.parseColor("#6693C5FD")
                    isMineR -> Color.parseColor("#553B82F6")
                    onDarkBubble -> Color.parseColor("#2EFFFFFF")
                    else -> Color.parseColor("#260F172A")
                }
                val chip = LinearLayout(activity).apply {
                    tag = em
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(15).toFloat()
                        setColor(pillFillCol)
                        setStroke(dp(1), pillStrokeCol)
                    }
                    setPadding(dp(6), dp(3), dp(5), dp(3))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        marginEnd = dp(5)
                    }
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        openReactionDetailsSheet(m.id)
                    }
                }
                val emojiSlot = FrameLayout(activity).apply {
                    tag = "emoji_slot"
                    layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
                    addView(TextView(activity).apply {
                        tag = "emoji_tv"
                        text = em; textSize = 14.5f; gravity = Gravity.CENTER; includeFontPadding = false
                        typeface = getIosEmojiTypeface(activity) ?: Typeface.DEFAULT
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER)
                    })
                }
                chip.addView(emojiSlot)

                val avatarsRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        marginStart = dp(4)
                    }
                }
                val sortedReactors = reactors.sortedByDescending { it }.take(2)
                sortedReactors.forEachIndexed { rIdx, isSelfReactor ->
                    val pfpUrl = if (isSelfReactor) myPhotoNow else friendPhotoNow
                    val avSize = dp(19)
                    val avFrame = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(avSize, avSize).apply {
                            if (rIdx > 0) marginStart = -dp(5)
                        }
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(if (isSelfReactor) Color.parseColor("#2563EB") else Color.parseColor("#EC4899"))
                            setStroke(dp(1), if (isMineR) Color.WHITE else Color.parseColor("#55FFFFFF"))
                        }
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) { o.setOval(0, 0, v.width, v.height) }
                        }
                        clipToOutline = true
                    }
                    val pfpLoadModel: Any? = when {
                        pfpUrl.startsWith("http", ignoreCase = true) -> pfpUrl
                        pfpUrl.startsWith("content://", ignoreCase = true) || pfpUrl.startsWith("file://", ignoreCase = true) -> Uri.parse(pfpUrl)
                        pfpUrl.isNotBlank() && java.io.File(pfpUrl).exists() -> java.io.File(pfpUrl)
                        else -> null
                    }
                    if (pfpLoadModel != null) {
                        val ivAv = ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                            scaleType = ImageView.ScaleType.CENTER_CROP
                        }
                        try {
                            Glide.with(activity).load(pfpLoadModel).override(56, 56).circleCrop().diskCacheStrategy(DiskCacheStrategy.ALL).into(ivAv)
                        } catch (_: Throwable) {}
                        avFrame.addView(ivAv)
                    } else {
                        avFrame.addView(TextView(activity).apply {
                            text = if (isSelfReactor) myInitial else peerInitial
                            setTextColor(Color.WHITE)
                            textSize = 9.5f
                            setTypeface(null, Typeface.BOLD)
                            gravity = Gravity.CENTER
                            includeFontPadding = false
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        })
                    }
                    avatarsRow.addView(avFrame)
                }
                chip.addView(avatarsRow)
                springTap(chip, 0.88f)
                strip.addView(chip)
            }
            if (animatePop) {
                strip.scaleX = 0.72f; strip.scaleY = 0.72f
                strip.animate().scaleX(1f).scaleY(1f).setDuration(175L).setInterpolator(OvershootInterpolator(1.6f)).start()
            }
        }

        fun showMessageTapPopup(msgId: String, anchorView: View) {
            val m = getFreshMessageById(msgId) ?: return
            val isAi = m.isAiReply || m.senderUid == "__nova_ai__"
            val isMine = !isAi && m.senderUid == myUid
            val (statusIcon, statusCol) = if (isMine) resolveCircleStatus(m, onBlueBubble = false) else ("circle_check" to colTextSub())
            val statusLabel = when {
                isAi -> "Nova AI"
                !isMine -> "Received"
                m.readAtMs > 0L -> "Read"
                m.deliveredAtMs > 0L -> "Delivered"
                m.sentToCloud -> "Sent"
                else -> "Sending..."
            }
            val statusTime = when {
                m.readAtMs > 0L && isMine -> formatChatClockTime(m.readAtMs)
                m.deliveredAtMs > 0L && isMine -> formatChatClockTime(m.deliveredAtMs)
                else -> formatChatClockTime(m.tsMs)
            }

            // 1. Build Telegram-Style Floating VIP Reaction Pill Bar
            val topVip = getTopVipReactionEmojis(activity, 6)
            val myCurReact = getMyReactionInMap(parseReactionsMap(m.reactionsJson))
            vipReactionBar.removeAllViews()
            vipReactionBar.setPadding(dp(10), dp(6), dp(10), dp(6))
            if (topVip.isNotEmpty()) {
                vipReactionBar.background = GradientDrawable().apply {
                    cornerRadius = dp(28).toFloat()
                    setColor(colMenuBg())
                    setStroke(dp(1), colHeaderStroke())
                }
                for (uni in topVip) {
                    val activeR = uni == myCurReact
                    val rBtn = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(3) }
                        background = if (activeR) GradientDrawable().apply {
                            shape = GradientDrawable.OVAL; setColor(Color.argb(46, 37, 99, 235))
                        } else null
                        addView(TextView(activity).apply {
                            text = uni; textSize = 24f; gravity = Gravity.CENTER; includeFontPadding = false
                            typeface = getIosEmojiTypeface(activity) ?: Typeface.DEFAULT
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        })
                        setOnClickListener {
                            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            closeMsgPopup()
                            applyVipReactionWithEffect(m.id, uni, anchorView)
                        }
                    }
                    springTap(rBtn, 0.82f)
                    vipReactionBar.addView(rBtn)
                }
                val moreR = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginStart = dp(2) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colIconPillBg()) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                        setImageDrawable(FzGlyph("plus", colIconTint()))
                    })
                    setOnClickListener {
                        closeMsgPopup()
                        openVipReactionPickerSheet(m.id)
                    }
                }
                springTap(moreR, 0.84f)
                vipReactionBar.addView(moreR)
            }

            // 2. Build Telegram-Grade Left-Center Action Menu (Crisp 22dp icons, 15.6sp text, full-width balance!)
            msgPopupCard.removeAllViews()
            msgPopupCard.setPadding(dp(8), dp(8), dp(8), dp(8))
            msgPopupCard.background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(colMenuBg())
                setStroke(dp(1), colHeaderStroke())
            }

            // Full-width Status Strip: [icon + Sent/Read]  <--->  [3:25 PM]
            val statusRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(colIconPillBg()) }
                setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(4) }
            }
            statusRow.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(8) }
                setImageDrawable(FzGlyph(statusIcon, statusCol))
            })
            statusRow.addView(TextView(activity).apply {
                text = statusLabel; setTextColor(statusCol); textSize = 12f; setTypeface(null, Typeface.BOLD)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            if (statusTime.isNotBlank()) {
                statusRow.addView(TextView(activity).apply {
                    text = statusTime; setTextColor(colTextSub()); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                })
            }
            msgPopupCard.addView(statusRow)

            val menuInk = colTextPrimary()
            val menuIconInk = if (isLight) Color.parseColor("#334155") else Color.parseColor("#E2E8F0")
            val menuDelCol = Color.parseColor("#EF4444")
            var actionRowCount = 0

            fun addTgDivider() {
                msgPopupCard.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                        topMargin = dp(4); bottomMargin = dp(4); marginStart = dp(12); marginEnd = dp(12)
                    }
                    setBackgroundColor(if (isLight) Color.parseColor("#140F172A") else Color.parseColor("#1FFFFFFF"))
                })
            }

            fun addCompactAction(
                iconKind: String,
                label: String,
                iconTint: Int = menuIconInk,
                textTint: Int = menuInk,
                rightBadge: String = "",
                rightBadgeTint: Int = colTextSub(),
                onTap: () -> Unit
            ) {
                actionRowCount++
                val r = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    setPadding(dp(14), dp(11), dp(14), dp(11))
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        closeMsgPopup()
                        onTap()
                    }
                }
                r.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(15) }
                    setImageDrawable(FzGlyph(iconKind, iconTint))
                })
                r.addView(TextView(activity).apply {
                    text = label; setTextColor(textTint); textSize = 15.6f
                    setTypeface(null, if (textTint == menuDelCol) Typeface.BOLD else Typeface.NORMAL)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                if (rightBadge.isNotBlank()) {
                    r.addView(TextView(activity).apply {
                        text = rightBadge
                        setTextColor(rightBadgeTint)
                        textSize = 10.2f; setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(8).toFloat()
                            setColor(Color.argb(24, Color.red(rightBadgeTint), Color.green(rightBadgeTint), Color.blue(rightBadgeTint)))
                        }
                        setPadding(dp(7), dp(3), dp(7), dp(3))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(8) }
                    })
                }
                springTap(r, 0.96f)
                msgPopupCard.addView(r)
            }

            // Clean Telegram Muscle-Memory Order!
            addCompactAction("reply_arrow", "Reply", iconTint = ACCENT_SKY) {
                setReplyTarget(m, openKeyboard = true)
            }
            if (m.text.isNotBlank()) {
                addCompactAction("copy", "Copy") {
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Chat Message", m.text))
                    Toast.makeText(activity, "Copied", Toast.LENGTH_SHORT).show()
                }
            }
            if (!m.isSystemMsg && !m.isViewOnce) {
                addCompactAction("forward_arrow", "Forward", iconTint = GREEN) {
                    openForwardFriendsPickerSheet(listOf(m))
                }
            }
            if (!m.isSystemMsg) {
                val isPinnedNow = isMessagePinnedFor(activity, friend.uid, m.id)
                addCompactAction(
                    iconKind = if (isPinnedNow) "unpin" else "pin_tilt",
                    label = if (isPinnedNow) "Unpin" else "Pin",
                    iconTint = Color.parseColor("#F59E0B"),
                    rightBadge = if (isPinnedNow) "Pinned" else "",
                    rightBadgeTint = Color.parseColor("#F59E0B")
                ) {
                    if (isPinnedNow) {
                        unpinChatMessage(activity, friend.uid, m.id)
                    } else {
                        pinChatMessage(activity, friend.uid, m.id, resolveReplyPreviewLine(m))
                    }
                }
            }
            val detectedLink = extractFirstUrlFromText(m.text)
            if (detectedLink != null) {
                addCompactAction("room_invite", "Open Link", iconTint = GREEN, rightBadge = "Web", rightBadgeTint = GREEN) {
                    try {
                        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(detectedLink)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        })
                    } catch (_: Throwable) {
                        Toast.makeText(activity, "Could not open link", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            if (m.mediaType == "GIF" && m.mediaUrl.startsWith("http")) {
                val isFavG = isFavoriteGif(activity, m.mediaUrl)
                addCompactAction(if (isFavG) "star_filled" else "star", if (isFavG) "Remove Favorite" else "Save GIF", iconTint = Color.parseColor("#F59E0B")) {
                    val dims = m.mediaFileName.split("x")
                    val gw = dims.getOrNull(0)?.toIntOrNull() ?: 320
                    val gh = dims.getOrNull(1)?.toIntOrNull() ?: 240
                    val nowF = toggleFavoriteGif(activity, GifItem(m.id, m.mediaUrl, m.mediaUrl, gw, gh, "GIF"))
                    Toast.makeText(activity, if (nowF) "Saved to Favorite GIFs ★" else "Removed from Favorite GIFs", Toast.LENGTH_SHORT).show()
                }
            }
            if (m.mediaType == "STICKER" && (m.mediaLocalPath.isNotBlank() || m.mediaUrl.startsWith("http"))) {
                addCompactAction("sticker_add", "Add to Pack", iconTint = GREEN) {
                    val f = m.mediaLocalPath.takeIf { it.isNotBlank() }?.let { java.io.File(it) }?.takeIf { it.exists() }
                    if (f != null) {
                        openPickPackForStickerDialog(activity, f, lightMode = isLight) { pack, _ ->
                            Toast.makeText(activity, "Saved to '${pack.name}'!", Toast.LENGTH_SHORT).show()
                            if (activeTrayMode == "STICKER" && emojiTrayOpen) populateEmojiTray()
                        }
                    } else {
                        downloadMediaMessageLocallyAsync(activity, friend.uid, m, silent = false) { dlF ->
                            if (dlF != null && dlF.exists()) {
                                openPickPackForStickerDialog(activity, dlF, lightMode = isLight) { pack, _ ->
                                    Toast.makeText(activity, "Saved to '${pack.name}'!", Toast.LENGTH_SHORT).show()
                                    if (activeTrayMode == "STICKER" && emojiTrayOpen) populateEmojiTray()
                                }
                            }
                        }
                    }
                }
            }
            if (!m.isViewOnce && (m.mediaType == "IMAGE" || m.mediaType == "VIDEO") && (m.mediaLocalPath.isNotBlank() || m.mediaUrl.startsWith("http"))) {
                addCompactAction("download_arrow", "Save to Gallery", iconTint = GREEN) {
                    val f = m.mediaLocalPath.takeIf { it.isNotBlank() }?.let { java.io.File(it) }?.takeIf { it.exists() }
                    if (f != null) {
                        saveMediaFileToGallery(activity, f, m.mediaType, m.mediaFileName)
                    } else {
                        Toast.makeText(activity, "Downloading to save...", Toast.LENGTH_SHORT).show()
                        downloadMediaMessageLocallyAsync(activity, friend.uid, m, silent = false) { dlF ->
                            if (dlF != null && dlF.exists()) saveMediaFileToGallery(activity, dlF, m.mediaType, m.mediaFileName)
                        }
                    }
                }
            }
            if (isMine && m.text.isNotBlank()) {
                addCompactAction(
                    iconKind = "edit_pen",
                    label = "Edit",
                    iconTint = ACCENT_SKY,
                    rightBadge = if (m.editedAtMs > 0L) "Edited" else "",
                    rightBadgeTint = ACCENT_SKY
                ) { startInlineEditMessage(m) }
            }
            if (m.songTitle.isNotBlank()) {
                addCompactAction("play", "Play Song", iconTint = GREEN) {
                    val trk = NovaTrack(
                        id = m.songId.ifBlank { "chat_${m.id}" },
                        title = m.songTitle,
                        artist = m.songArtist,
                        streamUrl = m.songStreamUrl,
                        artworkUrl = m.songArtUrl.takeIf { it.isNotBlank() },
                        isLocal = false
                    )
                    handleChatSongToggle(trk)
                }
            }
            addTgDivider()
            val canDelBoth = canDeleteMessageForEveryone(m, myUid)
            addCompactAction(
                iconKind = "trash",
                label = "Delete",
                iconTint = menuDelCol,
                textTint = menuDelCol,
                rightBadge = if (canDelBoth) "Both" else "",
                rightBadgeTint = menuDelCol
            ) {
                showSmartDeleteMessagesSheet(listOf(m))
            }

            val rootLoc = IntArray(2)
            val ancLoc = IntArray(2)
            rootFrame.getLocationOnScreen(rootLoc)
            anchorView.getLocationOnScreen(ancLoc)

            val rootW = rootFrame.width.coerceAtLeast(dp(340))
            val rootH = rootFrame.height.coerceAtLeast(dp(540))
            val popW = (rootW * 0.62f).toInt().coerceIn(dp(236), dp(268))
            val estPopH = dp(44 + actionRowCount * 46 + 22)
            val reactH = if (topVip.isNotEmpty()) dp(64) else 0
            val relTop = ancLoc[1] - rootLoc[1]
            val relBottom = relTop + anchorView.height

            // Telegram-style balanced left-of-center placement (comfortable reach, NEVER glued to extreme right edge!)
            val targetX = ((rootW - popW) * 0.34f).toInt().coerceIn(dp(18), (rootW - popW - dp(18)).coerceAtLeast(dp(18)))
            val spaceBelow = rootH - relBottom - dp(92)
            val minPopTop = dp(76) + lastSysTop + reactH
            val maxPopTop = (rootH - estPopH - dp(84)).coerceAtLeast(minPopTop)
            val targetY = if (spaceBelow >= estPopH) {
                (relBottom + dp(8)).coerceIn(minPopTop, maxPopTop)
            } else {
                (relTop - estPopH - dp(8)).coerceIn(minPopTop, maxPopTop)
            }

            releaseMenuBlurSnap()
            val popupBlurPair = captureLocalizedBlurBackdropSnapshot(rootFrame)
            activeMenuBlurSnap = popupBlurPair?.first
            val popTint = if (isLight) Color.parseColor("#C8FFFFFF") else Color.parseColor("#B8131A2C")
            val popStroke = if (isLight) Color.parseColor("#2A0F172A") else Color.parseColor("#38FFFFFF")

            msgPopupCard.measure(
                View.MeasureSpec.makeMeasureSpec(popW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            val measuredPopH = msgPopupCard.measuredHeight.coerceAtLeast(estPopH)
            msgPopupCard.background = createLocalizedFrostedGlassDrawable(
                blurredSnap = popupBlurPair?.first,
                snapScale = popupBlurPair?.second ?: 0.15f,
                regionLeftPx = targetX,
                regionTopPx = targetY,
                regionWidthPx = popW,
                regionHeightPx = measuredPopH,
                cornerRadiusPx = dp(20).toFloat(),
                tintColor = popTint,
                strokeColor = popStroke,
                strokeWidthPx = dp(1).toFloat()
            )
            msgPopupCard.layoutParams = FrameLayout.LayoutParams(popW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                leftMargin = targetX; topMargin = targetY
            }

            if (topVip.isNotEmpty()) {
                val estBarW = dp(20 + topVip.size * 45 + 38)
                val barX = (targetX - dp(10)).coerceIn(dp(14), (rootW - estBarW - dp(14)).coerceAtLeast(dp(14)))
                val barY = (targetY - dp(64)).coerceAtLeast(dp(64) + lastSysTop)
                vipReactionBar.background = createLocalizedFrostedGlassDrawable(
                    blurredSnap = popupBlurPair?.first,
                    snapScale = popupBlurPair?.second ?: 0.15f,
                    regionLeftPx = barX,
                    regionTopPx = barY,
                    regionWidthPx = estBarW,
                    regionHeightPx = dp(54),
                    cornerRadiusPx = dp(28).toFloat(),
                    tintColor = popTint,
                    strokeColor = popStroke,
                    strokeWidthPx = dp(1).toFloat()
                )
                vipReactionBar.layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                    leftMargin = barX; topMargin = barY
                }
                vipReactionBar.visibility = View.VISIBLE
                vipReactionBar.alpha = 0f; vipReactionBar.scaleX = 0.84f; vipReactionBar.scaleY = 0.84f
                vipReactionBar.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(155L).setInterpolator(OvershootInterpolator(1.20f)).start()
            } else {
                vipReactionBar.visibility = View.GONE
            }

            msgPopupBackdrop.visibility = View.VISIBLE
            msgPopupBackdrop.isClickable = true; msgPopupBackdrop.isFocusable = true
            msgPopupCard.pivotX = popW * 0.35f
            msgPopupCard.pivotY = if (spaceBelow >= estPopH) 0f else estPopH.toFloat()
            msgPopupCard.alpha = 0f; msgPopupCard.scaleX = 0.88f; msgPopupCard.scaleY = 0.88f
            msgPopupCard.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(155L).setInterpolator(OvershootInterpolator(1.12f)).start()
        }

        // Single-message Row Builder (used ONLY for brand-new / edited messages — ZERO full rebuilds!)
        val songCardTargetW = (activity.resources.displayMetrics.widthPixels * 0.78f).toInt().coerceIn(dp(276), dp(334))
        val bubbleTextMaxW = (activity.resources.displayMetrics.widthPixels * 0.76f).toInt().coerceIn(dp(236), dp(326))
        val mediaDimCache = imageDimCache

        fun computeTelegramMediaBoxSize(srcW: Int, srcH: Int, hasCaptionOrHeader: Boolean): Pair<Int, Int> {
            val dm = activity.resources.displayMetrics
            val maxW = (dm.widthPixels * 0.74f).toInt().coerceIn(dp(240), dp(318))
            val minW = if (hasCaptionOrHeader) dp(184) else dp(164)
            val maxH = (dm.heightPixels * 0.48f).toInt().coerceIn(dp(320), dp(416))
            val minH = dp(136)
            if (srcW <= 0 || srcH <= 0) return maxW to dp(240)
            val rawAspect = srcW.toFloat() / srcH.toFloat()
            // Preserve true Full (9:20), 9:16, 3:4, 1:1 & landscape ratios without side-pillar gaps!
            val aspect = rawAspect.coerceIn(0.44f, 1.90f)
            var targetW = maxW
            var targetH = (targetW / aspect).toInt()
            if (targetH > maxH) {
                targetH = maxH
                targetW = (targetH * aspect).toInt().coerceIn(minW, maxW)
            } else if (targetH < minH) {
                targetH = minH
                targetW = maxW
            }
            return targetW to targetH
        }

        fun applyZeroCutTextLayout(tv: TextView, maxW: Int) {
            tv.maxWidth = maxW
            tv.setHorizontallyScrolling(false)
            tv.maxLines = Int.MAX_VALUE
            tv.ellipsize = null
            tv.includeFontPadding = true
            tv.setPadding(dp(2), 0, dp(4), 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                tv.hyphenationFrequency = android.text.Layout.HYPHENATION_FREQUENCY_NONE
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tv.breakStrategy = android.graphics.text.LineBreaker.BREAK_STRATEGY_SIMPLE
            }
        }

        fun measureExactSpannedWidthAndLines(tv: TextView, cs: CharSequence, maxW: Int): Pair<Int, Int> {
            val availW = maxW.coerceAtLeast(dp(60))
            return try {
                val sl = android.text.StaticLayout.Builder
                    .obtain(cs, 0, cs.length, tv.paint, availW)
                    .setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL)
                    .setIncludePad(true)
                    .setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE)
                    .build()
                var maxLineW = 0f
                val lc = sl.lineCount.coerceAtLeast(1)
                for (i in 0 until lc) {
                    val lw = maxOf(sl.getLineWidth(i), sl.getLineRight(i) - sl.getLineLeft(i))
                    if (lw > maxLineW) maxLineW = lw
                }
                // Generous +16dp safety buffer so italic/custom fonts, emoji spans & pills NEVER clip a single pixel!
                val safeW = (kotlin.math.ceil(maxLineW.toDouble()).toInt() + dp(16)).coerceIn(dp(28), availW)
                safeW to lc
            } catch (_: Throwable) {
                var maxLineW = 0f
                val str = cs.toString()
                val lines = str.split('\n')
                for (ln in lines) {
                    val w = tv.paint.measureText(ln)
                    if (w > maxLineW) maxLineW = w
                }
                val safeW = (kotlin.math.ceil(maxLineW.toDouble()).toInt() + dp(18)).coerceIn(dp(28), availW)
                safeW to lines.size.coerceAtLeast(1)
            }
        }

        fun findDisplayPosForMsgId(msgId: String): Int {
            for (i in displayRows.indices) {
                val r = displayRows[i]
                if (r is ChatListRow.MsgRow && r.msg.id == msgId) return i
            }
            return -1
        }

        fun findVisibleRowViewForPos(pos: Int, msgId: String): View? {
            val first = chatList.firstVisiblePosition
            val last = chatList.lastVisiblePosition
            if (pos in first..last) {
                val slot = chatList.getChildAt(pos - first) as? ViewGroup
                if (slot != null && slot.childCount > 0) return slot.getChildAt(0)
            }
            return rowViewCache.get(msgId)?.second ?: renderedRowWraps[msgId]
        }

        lateinit var rebuildDisplayRowsCb: (List<DirectChatMessage>) -> Int
        lateinit var notifyChatAdapterCb: () -> Unit

        fun jumpToAndHighlightQuotedMessage(targetMsgId: String, quotedSnippet: String, isPartialQuote: Boolean) {
            if (targetMsgId.isBlank()) return
            fun flashAtPos(pos: Int) {
                val origRow = findVisibleRowViewForPos(pos, targetMsgId) ?: return
                val cleanSnippet = quotedSnippet.trim()
                if (isPartialQuote && cleanSnippet.isNotBlank()) {
                    val tvList = renderedMessageTextViews[targetMsgId].orEmpty()
                    var highlightedTv: TextView? = null
                    var prevCharSeq: CharSequence? = null
                    for (tv in tvList) {
                        val curCs = tv.text ?: continue
                        val fullStr = curCs.toString()
                        val idx = fullStr.indexOf(cleanSnippet, ignoreCase = true)
                        if (idx >= 0) {
                            val ssb = SpannableStringBuilder(curCs)
                            val endIdx = (idx + cleanSnippet.length).coerceAtMost(ssb.length)
                            val isDarkText = tv.currentTextColor == Color.WHITE
                            val flashSpan = ChatQuoteFlashSpan(
                                bgColor = if (isDarkText) Color.parseColor("#D9FDE047") else Color.parseColor("#CCFEF08A"),
                                borderColor = if (isDarkText) Color.parseColor("#FFFACC15") else Color.parseColor("#FFF59E0B"),
                                textColor = Color.parseColor("#0F172A"),
                                density = d
                            )
                            ssb.setSpan(flashSpan, idx, endIdx, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            prevCharSeq = curCs
                            highlightedTv = tv
                            tv.text = ssb
                            break
                        }
                    }
                    if (highlightedTv != null && prevCharSeq != null) {
                        activeQuoteFlashTask?.let { mainHandler.removeCallbacks(it) }
                        val restoreTv = highlightedTv
                        val restoreCs = prevCharSeq
                        val restoreTask = Runnable {
                            if (dlg.isShowing) {
                                try { restoreTv.text = restoreCs } catch (_: Throwable) {}
                            }
                        }
                        activeQuoteFlashTask = restoreTask
                        mainHandler.postDelayed(restoreTask, 2100L)
                        return
                    }
                }
                val flashBg = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#443B82F6"))
                }
                origRow.background = flashBg
                ValueAnimator.ofInt(68, 0).apply {
                    duration = 1150L
                    startDelay = 280L
                    addUpdateListener { a ->
                        val av = a.animatedValue as Int
                        flashBg.setColor(Color.argb(av, 59, 130, 246))
                    }
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            if (!selectedMsgIds.contains(targetMsgId)) origRow.background = null
                        }
                    })
                    start()
                }
            }

            var pos = findDisplayPosForMsgId(targetMsgId)
            var didExpandHistory = false
            if (pos < 0) {
                val allNow = getLocalMessagesWith(activity, fKey)
                val idxInAll = allNow.indexOfFirst { it.id == targetMsgId }
                if (idxInAll < 0) {
                    Toast.makeText(activity, "Original message not found", Toast.LENGTH_SHORT).show()
                    return
                }
                visibleMsgLimit = maxOf(visibleMsgLimit, allNow.size - idxInAll + 14).coerceAtMost(allNow.size)
                val nextVisible = if (allNow.size > visibleMsgLimit) allNow.takeLast(visibleMsgLimit) else allNow
                lastRenderedDayBucket = rebuildDisplayRowsCb(nextVisible)
                lastRenderedMsgIds = ArrayList(nextVisible.map { it.id })
                for (vm in nextVisible) seenRenderedIds.add(vm.id)
                notifyChatAdapterCb()
                didExpandHistory = true
                pos = findDisplayPosForMsgId(targetMsgId)
                if (pos < 0) return
            }
            val finalPos = pos
            val yOff = (chatList.height / 3).coerceAtLeast(dp(116))
            val curFirst = chatList.firstVisiblePosition
            val curLast = chatList.lastVisiblePosition

            fun pulseRowAndFlash() {
                if (!dlg.isShowing) return
                val rowV = findVisibleRowViewForPos(finalPos, targetMsgId)
                if (rowV != null) {
                    rowV.animate().cancel()
                    rowV.animate().scaleX(1.022f).scaleY(1.022f).setDuration(110L).withEndAction {
                        rowV.animate().scaleX(1f).scaleY(1f).setDuration(165L).setInterpolator(OvershootInterpolator(1.4f)).start()
                    }.start()
                }
                flashAtPos(finalPos)
            }

            fun runSmoothGlide(durMs: Int) {
                chatList.smoothScrollToPositionFromTop(finalPos, yOff, durMs)
                var checks = 0
                val arrivalCheck = object : Runnable {
                    override fun run() {
                        if (!dlg.isShowing) return
                        checks++
                        val f = chatList.firstVisiblePosition
                        val l = chatList.lastVisiblePosition
                        if (finalPos in f..l && checks >= 2) {
                            pulseRowAndFlash()
                        } else if (checks < 10) {
                            mainHandler.postDelayed(this, 85L)
                        } else {
                            chatList.setSelectionFromTop(finalPos, yOff)
                            chatList.post { pulseRowAndFlash() }
                        }
                    }
                }
                mainHandler.postDelayed(arrivalCheck, (durMs.toLong() - 60L).coerceAtLeast(180L))
            }

            if (!didExpandHistory && finalPos in curFirst..curLast) {
                runSmoothGlide(250)
            } else if (!didExpandHistory && kotlin.math.abs(curFirst - finalPos) <= 20) {
                val dist = kotlin.math.abs(curFirst - finalPos)
                runSmoothGlide((270 + dist * 10).coerceIn(290, 480))
            } else {
                // Long jump or freshly expanded history: land directly in focus after layout pass, then pulse + flash reliably!
                chatList.post {
                    if (!dlg.isShowing) return@post
                    chatList.setSelectionFromTop(finalPos, yOff)
                    chatList.postDelayed({
                        if (!dlg.isShowing) return@postDelayed
                        if (finalPos !in chatList.firstVisiblePosition..chatList.lastVisiblePosition) {
                            chatList.setSelectionFromTop(finalPos, yOff)
                        }
                        chatList.post { pulseRowAndFlash() }
                    }, 95L)
                }
            }
        }
        jumpToUnreadReactedMsgCb = { targetId ->
            jumpToAndHighlightQuotedMessage(targetId, "", false)
        }

        fun resolvePinnedMessageThumbAny(m: DirectChatMessage): Any? {
            if (m.isViewOnce) return null
            return when {
                m.mediaType == "IMAGE" || m.mediaType == "VIDEO" || m.mediaType == "GIF" || m.mediaType == "STICKER" -> {
                    m.mediaLocalPath.takeIf { it.isNotBlank() && java.io.File(it).exists() }?.let { java.io.File(it) }
                        ?: m.mediaUrl.takeIf { it.startsWith("http") }
                }
                m.mediaType == "ALBUM" -> {
                    val fo = try { JSONArray(m.albumItemsJson.ifBlank { "[]" }).optJSONObject(0) } catch (_: Throwable) { null }
                    fo?.optString("localPath", "")?.takeIf { it.isNotBlank() && java.io.File(it).exists() }?.let { java.io.File(it) }
                        ?: fo?.optString("url", "")?.takeIf { it.startsWith("http") }
                }
                m.songArtUrl.startsWith("http") -> m.songArtUrl
                else -> null
            }
        }

        fun resolveActivePinnedMessagesOrdered(): List<DirectChatMessage> {
            val rawIds = getPinnedMessageIdsFor(activity, friend.uid)
            if (rawIds.isEmpty()) return emptyList()
            val byId = getLocalMessagesWith(activity, fKey).associateBy { it.id }
            val out = ArrayList<DirectChatMessage>(rawIds.size)
            for (id in rawIds) {
                val m = byId[id]
                if (m != null && !m.isSystemMsg) out.add(m)
            }
            return out
        }

        fun refreshPinnedBanner(keepCursor: Boolean = false) {
            if (chatSearchActive || multiSelectActive || roomLyricsActive || agreementBannerActive) {
                if (pinnedBanner.visibility != View.GONE) {
                    pinnedBanner.visibility = View.GONE
                    syncHeaderMergedChrome()
                    updateMsgListBottomPadding()
                }
                if (chatSearchActive || multiSelectActive) {
                    agreementBanner.visibility = View.GONE
                    roomLyricsBanner.visibility = View.GONE
                    headerPinDivider.visibility = View.GONE
                }
                return
            }
            val pinnedList = resolveActivePinnedMessagesOrdered()
            activePinnedIds = pinnedList.map { it.id }
            if (pinnedList.isEmpty()) {
                activePinnedCursor = -1
                activePinnedMsgId = ""
                if (pinnedBanner.visibility != View.GONE) {
                    pinnedBanner.visibility = View.GONE
                    syncHeaderMergedChrome()
                    updateMsgListBottomPadding()
                }
                return
            }
            if (!keepCursor || activePinnedCursor !in pinnedList.indices) {
                activePinnedCursor = pinnedList.lastIndex
            }
            val curMsg = pinnedList[activePinnedCursor]
            activePinnedMsgId = curMsg.id

            // 1. Telegram vertical segmented bar on left (highlights active pin among total pins!)
            val total = pinnedList.size
            val visSegs = total.coerceAtMost(5)
            val activeSegFromTop = if (total <= 1) 0 else {
                val revIdx = (total - 1) - activePinnedCursor
                if (total <= 5) revIdx else ((revIdx * (visSegs - 1)) / (total - 1)).coerceIn(0, visSegs - 1)
            }
            pinSegmentsCol.removeAllViews()
            val gapPx = if (visSegs > 1) dp(2) else 0
            for (si in 0 until visSegs) {
                val isActSeg = si == activeSegFromTop
                pinSegmentsCol.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(3), 0, 1f).apply {
                        if (si < visSegs - 1) bottomMargin = gapPx
                    }
                    background = GradientDrawable().apply {
                        cornerRadius = dp(2).toFloat()
                        setColor(
                            if (isActSeg) ACCENT_SKY
                            else (if (isLight) Color.parseColor("#402563EB") else Color.parseColor("#4493C5FD"))
                        )
                    }
                })
            }

            // 2. Crisp rounded thumbnail (+ mini video badge) if pinned message has visual media or song cover
            val thumbSrc = resolvePinnedMessageThumbAny(curMsg)
            if (thumbSrc != null) {
                pinThumbFrame.visibility = View.VISIBLE
                ivPinThumbPlay.visibility = if (curMsg.mediaType == "VIDEO") View.VISIBLE else View.GONE
                try { Glide.with(activity).load(thumbSrc).override(96, 96).centerCrop().into(ivPinThumb) } catch (_: Throwable) {}
            } else {
                pinThumbFrame.visibility = View.GONE
            }

            // 3. Exact Telegram Title + Compact Counter Pill + Rich iOS-Emoji Preview
            val pinNum = activePinnedCursor + 1
            tvPinnedTitle.text = when {
                total == 1 -> "Pinned Message"
                activePinnedCursor == pinnedList.lastIndex -> "Pinned Message #$pinNum"
                else -> "Previous Message #$pinNum"
            }
            if (total >= 2) {
                tvPinnedCountBadge.text = "$pinNum/$total"
                tvPinnedCountBadge.visibility = View.VISIBLE
            } else {
                tvPinnedCountBadge.visibility = View.GONE
            }
            val rawPrev = resolveReplyPreviewLine(curMsg)
            tvPinnedSub.text = buildRichChatTextWithCustomEmojis(activity, rawPrev, dp(16), ACCENT_SKY, onDarkBg = !isLight)
            tvPinnedSub.typeface = activeChatTypeface

            // 4. Right Icon: Soft blue circle + Telegram pin_list icon when 2+ pins, close when 1 pin
            if (total >= 2) {
                btnUnpinBanner.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(if (isLight) 24 else 38, 59, 130, 246))
                }
                ivPinBannerRight.setImageDrawable(FzGlyph("pin_list", ACCENT_SKY))
            } else {
                btnUnpinBanner.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(colIconPillBg())
                }
                ivPinBannerRight.setImageDrawable(FzGlyph("close", colIconTint()))
            }

            if (pinnedBanner.visibility != View.VISIBLE) {
                pinnedBanner.visibility = View.VISIBLE
                syncHeaderMergedChrome()
                pinnedBanner.alpha = 0f
                pinnedBanner.translationY = -dp(6).toFloat()
                pinnedBanner.animate().alpha(1f).translationY(0f).setDuration(165L).setInterpolator(DecelerateInterpolator()).start()
                updateMsgListBottomPadding()
            } else {
                syncHeaderMergedChrome()
            }
        }

        refreshPinnedBannerCb = { keep -> refreshPinnedBanner(keep) }

        fun readRoomPropSafe(obj: Any, vararg getters: String): String {
            for (g in getters) {
                try {
                    val v = obj.javaClass.getMethod(g).invoke(obj)?.toString()?.trim().orEmpty()
                    if (v.isNotBlank()) return v
                } catch (_: Throwable) {}
            }
            return ""
        }

        val roomLyricsSyncTicker = object : Runnable {
            override fun run() {
                if (!dlg.isShowing || isClosingChat || !roomLyricsActive) return
                roomLyricsEq.isPlayingLive = NovaMusicEngine.isPlaying
                val lines = activeRoomSyncedLines
                if (lines.isNotEmpty()) {
                    val posMs = NovaMusicEngine.getCurrentPositionMs()
                    var idx = -1
                    for (i in lines.indices) {
                        if (posMs + 180 >= lines[i].timeMs) idx = i else break
                    }
                    val targetIdx = if (idx >= 0) idx else 0
                    if (targetIdx != activeRoomLyricIdx && targetIdx in lines.indices) {
                        val shouldAnim = activeRoomLyricIdx >= 0
                        activeRoomLyricIdx = targetIdx
                        roomLyricsKineticView.setLyricLine(lines[targetIdx].text, animate = shouldAnim)
                    }
                    mainHandler.postDelayed(this, 240L)
                } else {
                    mainHandler.postDelayed(this, 900L)
                }
            }
        }

        fun showRemoveRoomLyricsMenu(anchor: View) {
            val dismissKey = activeRoomLyricsSessionKey
            if (dismissKey.isBlank()) return
            anchor.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            vipReactionBar.visibility = View.GONE
            msgPopupCard.removeAllViews()
            msgPopupCard.setPadding(dp(8), dp(8), dp(8), dp(8))

            val headStrip = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(colIconPillBg()) }
                setPadding(dp(11), dp(7), dp(11), dp(7))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(4) }
            }
            headStrip.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(7) }
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(GREEN) }
            })
            headStrip.addView(TextView(activity).apply {
                text = "Live Room Lyrics"
                setTextColor(colTextSub()); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
            })
            msgPopupCard.addView(headStrip)

            val rmRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(11), dp(12), dp(11))
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    closeMsgPopup()
                    locallyDismissedRoomLyricsKeys.add(dismissKey)
                    syncLiveRoomLyricsCb?.invoke()
                    Toast.makeText(activity, "Lyrics bar removed for you", Toast.LENGTH_SHORT).show()
                }
            }
            rmRow.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(12) }
                setImageDrawable(FzGlyph("trash", Color.parseColor("#EF4444")))
            })
            val rmTxtCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            rmTxtCol.addView(TextView(activity).apply {
                text = "Remove Lyrics Bar"
                setTextColor(Color.parseColor("#EF4444")); textSize = 14.5f; setTypeface(null, Typeface.BOLD)
            })
            rmTxtCol.addView(TextView(activity).apply {
                text = "Hide on your side only"
                setTextColor(colTextSub()); textSize = 10.6f
            })
            rmRow.addView(rmTxtCol)
            springTap(rmRow, 0.96f)
            msgPopupCard.addView(rmRow)

            val rootLoc = IntArray(2); val ancLoc = IntArray(2)
            rootFrame.getLocationOnScreen(rootLoc)
            anchor.getLocationOnScreen(ancLoc)
            val rootW = rootFrame.width.coerceAtLeast(dp(340))
            val popW = dp(236)
            val targetX = ((rootW - popW) * 0.5f).toInt().coerceIn(dp(16), (rootW - popW - dp(16)).coerceAtLeast(dp(16)))
            val targetY = (ancLoc[1] - rootLoc[1] + anchor.height + dp(8)).coerceAtLeast(dp(80) + lastSysTop)

            releaseMenuBlurSnap()
            val blurPair = captureLocalizedBlurBackdropSnapshot(rootFrame)
            activeMenuBlurSnap = blurPair?.first
            msgPopupCard.measure(
                View.MeasureSpec.makeMeasureSpec(popW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            val popH = msgPopupCard.measuredHeight.coerceAtLeast(dp(96))
            msgPopupCard.background = createLocalizedFrostedGlassDrawable(
                blurredSnap = blurPair?.first,
                snapScale = blurPair?.second ?: 0.15f,
                regionLeftPx = targetX,
                regionTopPx = targetY,
                regionWidthPx = popW,
                regionHeightPx = popH,
                cornerRadiusPx = dp(20).toFloat(),
                tintColor = if (isLight) Color.parseColor("#CCFFFFFF") else Color.parseColor("#BE131A2C"),
                strokeColor = if (isLight) Color.parseColor("#2A0F172A") else Color.parseColor("#3AFFFFFF"),
                strokeWidthPx = dp(1).toFloat()
            )
            msgPopupCard.layoutParams = FrameLayout.LayoutParams(popW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                leftMargin = targetX; topMargin = targetY
            }
            msgPopupBackdrop.visibility = View.VISIBLE
            msgPopupBackdrop.isClickable = true; msgPopupBackdrop.isFocusable = true
            msgPopupCard.pivotX = popW * 0.5f; msgPopupCard.pivotY = 0f
            msgPopupCard.alpha = 0f; msgPopupCard.scaleX = 0.88f; msgPopupCard.scaleY = 0.88f
            msgPopupCard.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(155L).setInterpolator(OvershootInterpolator(1.15f)).start()
        }

        roomLyricsBanner.setOnLongClickListener { v ->
            showRemoveRoomLyricsMenu(v)
            true
        }
        btnRoomLyricsRight.setOnLongClickListener {
            showRemoveRoomLyricsMenu(roomLyricsBanner)
            true
        }
        btnRoomLyricsRight.setOnClickListener {
            Toast.makeText(activity, "Live Room Sync • Long-press to remove", Toast.LENGTH_SHORT).show()
        }

        fun evaluateAndSyncLiveRoomLyricsBar() {
            if (!dlg.isShowing || isClosingChat) return
            if (chatSearchActive || multiSelectActive) {
                if (roomLyricsBanner.visibility != View.GONE) {
                    roomLyricsBanner.visibility = View.GONE
                    roomLyricsEq.isPlayingLive = false
                    mainHandler.removeCallbacks(roomLyricsSyncTicker)
                }
                return
            }

            val activeRoom = try { NovaLiveHub.getActiveRoom() } catch (_: Throwable) { null }
            val myTrack = NovaMusicEngine.currentTrack
            val freshFriend = friendProfiles[friend.uid] ?: friend

            var matchedRoomKey = ""
            var matchedTrack: NovaTrack? = null

            if (activeRoom != null && myTrack != null) {
                val myRoomCode = readRoomPropSafe(activeRoom, "getCode", "getRoomCode", "getId").uppercase(Locale.ENGLISH)
                val myRoomName = try { activeRoom.name.trim() } catch (_: Throwable) { "" }
                val fRoomCode = freshFriend.roomCode.trim().uppercase(Locale.ENGLISH)
                val fRoomName = freshFriend.roomName.trim()

                val sameRoom = (myRoomCode.isNotBlank() && fRoomCode.isNotBlank() && myRoomCode == fRoomCode) ||
                    (myRoomName.isNotBlank() && fRoomName.isNotBlank() && myRoomName.equals(fRoomName, ignoreCase = true))

                val fSongId = freshFriend.nowPlayingId.trim()
                val fSongTitle = freshFriend.nowPlayingTitle.trim()
                val sameSong = (fSongId.isNotBlank() && myTrack.id == fSongId) ||
                    (fSongTitle.isNotBlank() && (
                        myTrack.title.equals(fSongTitle, ignoreCase = true) ||
                            cleanProfileSongTitle(myTrack.title).equals(cleanProfileSongTitle(fSongTitle), ignoreCase = true)
                        ))

                if (sameRoom && sameSong) {
                    val rKey = "$fKey|${myRoomCode.ifBlank { myRoomName.lowercase(Locale.ENGLISH) }}"
                    if (!locallyDismissedRoomLyricsKeys.contains(rKey)) {
                        matchedRoomKey = rKey
                        matchedTrack = myTrack
                    }
                }
            }

            val shouldShow = matchedTrack != null && matchedRoomKey.isNotBlank()
            if (!shouldShow) {
                if (roomLyricsActive || roomLyricsBanner.visibility == View.VISIBLE) {
                    roomLyricsActive = false
                    activeRoomLyricsSessionKey = ""
                    activeRoomLyricsTrackId = ""
                    activeRoomSyncedLines = emptyList()
                    activeRoomLyricIdx = -1
                    roomLyricsEq.isPlayingLive = false
                    mainHandler.removeCallbacks(roomLyricsSyncTicker)

                    roomLyricsBanner.animate().cancel()
                    roomLyricsBanner.animate()
                        .alpha(0f).translationY(-dp(8).toFloat())
                        .setDuration(145L)
                        .setInterpolator(DecelerateInterpolator())
                        .withEndAction {
                            roomLyricsBanner.visibility = View.GONE
                            roomLyricsBanner.alpha = 1f; roomLyricsBanner.translationY = 0f
                            syncHeaderMergedChrome()
                            refreshPinnedBanner(keepCursor = true)
                            updateMsgListBottomPadding()
                        }
                        .start()
                }
                return
            }

            val trackNow = matchedTrack!!
            val wasActive = roomLyricsActive && roomLyricsBanner.visibility == View.VISIBLE
            roomLyricsActive = true
            activeRoomLyricsSessionKey = matchedRoomKey
            roomLyricsEq.isPlayingLive = NovaMusicEngine.isPlaying

            val roomDispName = try { activeRoom?.name?.trim().orEmpty() } catch (_: Throwable) { "" }
            tvRoomLyricsSongTitle.text = if (roomDispName.isNotBlank()) "Live Room • $roomDispName" else "Live Room Sync"

            if (activeRoomLyricsTrackId != trackNow.id) {
                activeRoomLyricsTrackId = trackNow.id
                activeRoomSyncedLines = emptyList()
                activeRoomLyricIdx = -1
                tvRoomLyricsTag.text = "SONG"
                val fallbackSongLine = if (trackNow.artist.isNotBlank()) "♪ ${trackNow.title} — ${trackNow.artist}" else "♪ ${trackNow.title}"
                roomLyricsKineticView.setLyricLine(fallbackSongLine, animate = wasActive)

                if (!trackNow.artworkUrl.isNullOrBlank()) {
                    try { Glide.with(activity).load(trackNow.artworkUrl).override(96, 96).centerCrop().into(ivRoomLyricsArt) } catch (_: Throwable) {}
                } else {
                    ivRoomLyricsArt.setBackgroundColor(ACCENT_BLUE)
                    ivRoomLyricsArt.setImageDrawable(FzGlyph("headphones", Color.WHITE))
                }

                val requestedId = trackNow.id
                val durSec = (trackNow.durationMs / 1000L).toInt().coerceAtLeast(0)
                NovaSpotifyTasteEngine.fetchSyncedLyricsForTrack(trackNow.title, trackNow.artist, durSec) { payload ->
                    if (!dlg.isShowing || !roomLyricsActive || activeRoomLyricsTrackId != requestedId) return@fetchSyncedLyricsForTrack
                    if (payload != null && payload.synced.isNotEmpty()) {
                        activeRoomSyncedLines = payload.synced
                        activeRoomLyricIdx = -1
                        tvRoomLyricsTag.text = "LYRICS"
                        mainHandler.removeCallbacks(roomLyricsSyncTicker)
                        mainHandler.post(roomLyricsSyncTicker)
                    } else {
                        activeRoomSyncedLines = emptyList()
                        tvRoomLyricsTag.text = "SONG"
                        roomLyricsKineticView.setLyricLine(fallbackSongLine, animate = false)
                    }
                }
            }

            if (!wasActive) {
                if (pinnedBanner.visibility == View.VISIBLE) {
                    pinnedBanner.animate().cancel()
                    pinnedBanner.animate()
                        .alpha(0f).translationY(-dp(8).toFloat())
                        .setDuration(135L)
                        .withEndAction {
                            pinnedBanner.visibility = View.GONE
                            pinnedBanner.alpha = 1f; pinnedBanner.translationY = 0f
                            roomLyricsBanner.visibility = View.VISIBLE
                            roomLyricsBanner.alpha = 0f; roomLyricsBanner.translationY = dp(8).toFloat()
                            syncHeaderMergedChrome()
                            updateMsgListBottomPadding()
                            roomLyricsBanner.animate()
                                .alpha(1f).translationY(0f)
                                .setDuration(185L)
                                .setInterpolator(PathInterpolator(0.18f, 0.96f, 0.22f, 1f))
                                .start()
                        }
                        .start()
                } else {
                    roomLyricsBanner.visibility = View.VISIBLE
                    roomLyricsBanner.alpha = 0f; roomLyricsBanner.translationY = dp(8).toFloat()
                    syncHeaderMergedChrome()
                    updateMsgListBottomPadding()
                    roomLyricsBanner.animate()
                        .alpha(1f).translationY(0f)
                        .setDuration(185L)
                        .setInterpolator(PathInterpolator(0.18f, 0.96f, 0.22f, 1f))
                        .start()
                }
            } else {
                syncHeaderMergedChrome()
            }
            mainHandler.removeCallbacks(roomLyricsSyncTicker)
            mainHandler.post(roomLyricsSyncTicker)
        }

        fun refreshAgreementBannerNow() {
            if (!dlg.isShowing || isClosingChat) return
            if (chatSearchActive || multiSelectActive) {
                if (agreementBanner.visibility != View.GONE) {
                    agreementBanner.visibility = View.GONE
                    syncHeaderMergedChrome()
                    updateMsgListBottomPadding()
                }
                return
            }
            val state = evaluateActiveBannerAndDeadlines(activity, friend, allowAutoEmitMiss = true)
            activeAgreementBannerState = state
            if (state == null) {
                if (agreementBannerActive || agreementBanner.visibility == View.VISIBLE) {
                    agreementBannerActive = false
                    agreementBanner.visibility = View.GONE
                    syncHeaderMergedChrome()
                    evaluateAndSyncLiveRoomLyricsBar()
                    if (!roomLyricsActive) refreshPinnedBanner(keepCursor = true)
                    updateMsgListBottomPadding()
                }
                return
            }
            val agr = state.agreement
            val wasVis = agreementBanner.visibility == View.VISIBLE
            agreementBannerActive = true
            pinnedBanner.visibility = View.GONE

            tvAgrBannerTitle.text = agr.title
            val timeLeftStr = if (state.minsLeft <= 1) "Less than 1 min left" else "${state.minsLeft} min left"
            if (state.isSignerActionable) {
                tvAgrBannerSub.text = "Due by ${NovaChatAgreementEngine.formatMinutes12h(agr.deadlineMin)} • $timeLeftStr"
                btnAgrBannerAction.text = "${agr.actionButtonText} ✓"
                btnAgrBannerAction.setOnClickListener { v ->
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    completeAgreementToday(activity, friend, agr.id)
                    agreementUiVersion++
                    Toast.makeText(activity, "Agreement completed! 🎉", Toast.LENGTH_SHORT).show()
                    refreshAgreementBannerNow()
                }
            } else {
                tvAgrBannerSub.text = "Waiting for ${friend.name} • $timeLeftStr"
                btnAgrBannerAction.text = "Remind"
                btnAgrBannerAction.setOnClickListener { v ->
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    val sent = sendAgreementReminderPing(activity, friend, agr)
                    Toast.makeText(
                        activity,
                        if (sent) "Reminder sent to ${friend.name}!" else "Reminder already sent recently",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            agreementBanner.setOnClickListener {
                openContractDetailSheet(activity, friend, agr, isLight, activeChatBubbleCfg, activeChatTypeface) {
                    agreementUiVersion++
                    refreshAgreementBannerNow()
                    renderChatMessages(false)
                }
            }

            if (!wasVis) {
                agreementBanner.visibility = View.VISIBLE
                syncHeaderMergedChrome()
                agreementBanner.alpha = 0f
                agreementBanner.translationY = -dp(6).toFloat()
                agreementBanner.animate().alpha(1f).translationY(0f).setDuration(175L).setInterpolator(DecelerateInterpolator()).start()
                updateMsgListBottomPadding()
            } else {
                syncHeaderMergedChrome()
            }
        }
        refreshAgreementBannerCb = { refreshAgreementBannerNow() }

        syncLiveRoomLyricsCb = {
            evaluateAndSyncLiveRoomLyricsBar()
        }
        pinnedBanner.setOnClickListener {
            val pinnedList = resolveActivePinnedMessagesOrdered()
            if (pinnedList.isEmpty()) { refreshPinnedBanner(); return@setOnClickListener }
            val idxNow = activePinnedCursor.coerceIn(0, pinnedList.lastIndex)
            val targetId = pinnedList[idxNow].id
            jumpToAndHighlightQuotedMessage(targetId, "", false)
            if (pinnedList.size > 1) {
                activePinnedCursor = if (idxNow > 0) idxNow - 1 else pinnedList.lastIndex
                pinTextCol.animate().cancel()
                pinTextCol.alpha = 0.25f
                pinTextCol.translationY = dp(6).toFloat()
                refreshPinnedBanner(keepCursor = true)
                pinTextCol.animate().alpha(1f).translationY(0f).setDuration(155L).setInterpolator(DecelerateInterpolator()).start()
            }
        }
        pinnedBanner.setOnLongClickListener {
            if (activePinnedIds.isNotEmpty()) openPinnedMessagesViewerDialog()
            true
        }
        btnUnpinBanner.setOnClickListener {
            val pinnedList = resolveActivePinnedMessagesOrdered()
            if (pinnedList.size >= 2) {
                openPinnedMessagesViewerDialog()
            } else if (pinnedList.size == 1) {
                val singleId = pinnedList[0].id
                showGlassConfirmSheet(
                    title = "Unpin Message?",
                    subtitle = "Unpin this message for both sides?",
                    confirmLabel = "Unpin",
                    confirmBg = Color.parseColor("#F59E0B"),
                    confirmTextCol = Color.WHITE
                ) {
                    unpinChatMessage(activity, friend.uid, singleId)
                }
            }
        }

        fun openUnifiedMediaHubDialog(initialTab: String = "ALL") = uiCtx.openUnifiedMediaHubDialog(initialTab)
        openUnifiedMediaHubCb = { tab -> openUnifiedMediaHubDialog(tab) }

        fun openMediaWithTgMenu(m: DirectChatMessage, albumIdx: Int = -1) {
            val showAllCb: () -> Unit = { openUnifiedMediaHubDialog("PHOTO") }
            val showChatCb: (String) -> Unit = { mid ->
                activeProfileDismissCb?.invoke()
                mainHandler.postDelayed({ if (dlg.isShowing) jumpToAndHighlightQuotedMessage(mid, "", false) }, 100L)
            }
            val replyCb: (String) -> Unit = { mid -> getFreshMessageById(mid)?.let { setReplyTarget(it, true) } }
            val delCb: (String) -> Unit = { mid -> getFreshMessageById(mid)?.let { showSmartDeleteMessagesSheet(listOf(it)) } }
            val stickerCb: (java.io.File) -> Unit = { f ->
                openStickerCreatorDialog(activity, f) { outStk, sendNow ->
                    if (activeTrayMode == "STICKER" && emojiTrayOpen) populateEmojiTray()
                    if (sendNow) {
                        playChatSoundFx(activity, isSend = true)
                        uploadAndSendStickerFileToFriend(activity, friend, outStk)
                    } else {
                        Toast.makeText(activity, "Sticker saved to your pack!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            if (albumIdx >= 0) {
                openAlbumGalleryViewer(activity, friend.uid, m, albumIdx, showAllCb, showChatCb, replyCb, delCb, stickerCb)
            } else {
                openChatMediaViewer(activity, friend.uid, m, showAllCb, showChatCb, replyCb, delCb, stickerCb)
            }
        }


        openPinnedMessagesViewerDialog = { uiCtx.openPinnedMessagesViewerDialog() }

        fun openTelegramWallpaperEventPreview(evCfg: ChatWallpaperConfig, changedByName: String, changedByMe: Boolean) = uiCtx.openTelegramWallpaperEventPreview(evCfg, changedByName, changedByMe)

        fun buildSingleMessageRowView(m: DirectChatMessage, sameSenderAsPrev: Boolean, sameSenderAsNext: Boolean): LinearLayout {
            if (m.isSystemMsg || m.senderUid == "__system__") {
                if (m.mediaType == "WALLPAPER_EVENT") {
                    val metaObj = try { JSONObject(m.albumItemsJson.ifBlank { "{}" }) } catch (_: Throwable) { JSONObject() }
                    val wpKind = metaObj.optString("kind", "DEFAULT").uppercase(Locale.ENGLISH)
                    val wpPresetId = metaObj.optString("presetId", "")
                    val wpCloudUrl = metaObj.optString("cloudUrl", "").ifBlank { m.mediaUrl }
                    val wpDim = metaObj.optInt("dimPercent", 32).coerceIn(0, 82)
                    val wpBlur = metaObj.optBoolean("blurred", false)
                    val wpMotion = metaObj.optBoolean("motion", false)
                    val wpForBoth = metaObj.optBoolean("forBothSides", false)
                    val wpByName = metaObj.optString("changedByName", friend.name)
                    val wpByMe = metaObj.optBoolean("changedByMe", m.text.startsWith("You ", true))
                    val evCfg = ChatWallpaperConfig(
                        kind = wpKind,
                        presetId = wpPresetId,
                        localPath = m.mediaLocalPath,
                        cloudUrl = wpCloudUrl,
                        dimPercent = wpDim,
                        isSyncedBoth = wpForBoth,
                        blurred = wpBlur,
                        motion = wpMotion
                    )

                    val cardWrap = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        setPadding(dp(12), dp(8), dp(12), dp(10))
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    }
                    val tgCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(22).toFloat()
                            setColor(if (isLight) Color.parseColor("#E6FFFFFF") else Color.parseColor("#CC141B2D"))
                            setStroke(dp(1), if (isLight) Color.parseColor("#1A0F172A") else Color.parseColor("#2EFFFFFF"))
                        }
                        elevation = dp(if (isLight) 3 else 1).toFloat()
                        setPadding(dp(18), dp(14), dp(18), dp(13))
                        layoutParams = LinearLayout.LayoutParams(dp(236), ViewGroup.LayoutParams.WRAP_CONTENT)
                    }

                    // Circular 74dp Telegram Wallpaper Thumbnail
                    val thumbRing = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(74), dp(74)).apply { bottomMargin = dp(9) }
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setStroke(dp(2), if (wpForBoth) Color.parseColor("#88EC4899") else Color.parseColor("#6638BDF8"))
                        }
                        setPadding(dp(3), dp(3), dp(3), dp(3))
                    }
                    val thumbCircle = FrameLayout(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) { o.setOval(0, 0, v.width, v.height) }
                        }
                        clipToOutline = true
                    }
                    if (wpKind == "PHOTO") {
                        val ivThumb = ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            if (wpBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                setRenderEffect(android.graphics.RenderEffect.createBlurEffect(12f, 12f, Shader.TileMode.CLAMP))
                            }
                        }
                        val localF = m.mediaLocalPath.takeIf { it.isNotBlank() }?.let { java.io.File(it) }?.takeIf { it.exists() }
                        val loadSrc: Any? = localF ?: wpCloudUrl.takeIf { it.startsWith("http") }
                        if (loadSrc != null) {
                            try { Glide.with(activity).load(loadSrc).override(180, 180).centerCrop().into(ivThumb) } catch (_: Throwable) {}
                        } else {
                            ivThumb.setBackgroundColor(Color.parseColor("#1E293B"))
                        }
                        thumbCircle.addView(ivThumb)
                    } else {
                        val pr = CHAT_WALLPAPER_PRESETS.firstOrNull { it.id == wpPresetId }
                        thumbCircle.background = if (pr != null) {
                            GradientDrawable(GradientDrawable.Orientation.TL_BR, pr.gradColors)
                        } else {
                            GradientDrawable(
                                GradientDrawable.Orientation.TL_BR,
                                if (isLight) intArrayOf(Color.parseColor("#E0F2FE"), Color.parseColor("#DBEAFE"))
                                else intArrayOf(Color.parseColor("#0F172A"), Color.parseColor("#1E293B"))
                            )
                        }
                    }
                    thumbRing.addView(thumbCircle)
                    tgCard.addView(thumbRing)

                    tgCard.addView(TextView(activity).apply {
                        text = m.text
                        setTextColor(colTextPrimary())
                        textSize = 12.6f
                        setTypeface(null, Typeface.BOLD)
                        gravity = Gravity.CENTER
                        setLineSpacing(dp(2).toFloat(), 1.1f)
                    })

                    val fxBits = ArrayList<String>().apply {
                        if (wpBlur) add("Blurred")
                        if (wpMotion) add("Motion")
                        if (wpForBoth) add("Both Sides")
                    }
                    if (fxBits.isNotEmpty()) {
                        tgCard.addView(TextView(activity).apply {
                            text = fxBits.joinToString(" • ")
                            setTextColor(colTextSub()); textSize = 10.2f; gravity = Gravity.CENTER
                            setPadding(0, dp(3), 0, 0)
                        })
                    }

                    val btnViewWp = TextView(activity).apply {
                        text = "View Wallpaper"
                        setTextColor(Color.WHITE); textSize = 12.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                        background = GradientDrawable(
                            GradientDrawable.Orientation.LEFT_RIGHT,
                            intArrayOf(ACCENT_SKY, ACCENT_BLUE)
                        ).apply { cornerRadius = dp(16).toFloat() }
                        setPadding(dp(18), dp(7), dp(18), dp(7))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            topMargin = dp(10)
                        }
                        setOnClickListener {
                            openTelegramWallpaperEventPreview(evCfg, wpByName, wpByMe)
                        }
                    }
                    springTap(btnViewWp, 0.93f)
                    tgCard.addView(btnViewWp)
                    cardWrap.addView(tgCard)
                    return cardWrap
                }

                return LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    setPadding(dp(4), dp(5), dp(4), dp(6))
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    addView(TextView(activity).apply {
                        text = m.text
                        setTextColor(colDatePillFg())
                        textSize = 11f
                        setTypeface(null, Typeface.BOLD)
                        gravity = Gravity.CENTER
                        background = GradientDrawable().apply {
                            cornerRadius = dp(13).toFloat()
                            setColor(colDatePillBg())
                        }
                        setPadding(dp(12), dp(5), dp(12), dp(5))
                    })
                }
            }
            val isAi = m.isAiReply || m.senderUid == "__nova_ai__"
            val isMine = !isAi && m.senderUid == myUid

            val bubbleStack = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = if (isMine) Gravity.END else Gravity.START
                clipChildren = false; clipToPadding = false
                layoutParams = LinearLayout.LayoutParams(
                    if (isAi) 0 else ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    if (isAi) 1f else 0f
                )
            }

            var swipeReplyProgress = 0f
            var swipeReplyArmed = false
            var rowIsSwipingReply = false
            var rowSuppressTapUntilMs = 0L
            val replyBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            val replyIconDrawable = FzGlyph("reply_arrow", Color.WHITE)
            val rowWrap = object : LinearLayout(activity) {
                private var swDownX = 0f
                private var swDownY = 0f
                private var swTriggeredHaptic = false
                private val swThreshold = dp(44).toFloat()
                private val swMaxPx = dp(64).toFloat()
                private val swTouchSlop = dp(8).toFloat()

                private fun hitsHorizScrollCanScrollRight(parent: ViewGroup, rawX: Float, rawY: Float): Boolean {
                    val loc = IntArray(2)
                    for (i in 0 until parent.childCount) {
                        val ch = parent.getChildAt(i)
                        if (ch.visibility != View.VISIBLE) continue
                        ch.getLocationOnScreen(loc)
                        if (rawX < loc[0] || rawX > loc[0] + ch.width || rawY < loc[1] || rawY > loc[1] + ch.height) continue
                        if (ch is HorizontalScrollView && ch.canScrollHorizontally(1)) return true
                        if (ch is ViewGroup && hitsHorizScrollCanScrollRight(ch, rawX, rawY)) return true
                    }
                    return false
                }

                private fun updateSwipePull(dx: Float) {
                    val pulled = (-dx * 0.64f).coerceIn(0f, swMaxPx)
                    bubbleStack.translationX = -pulled
                    swipeReplyProgress = (pulled / swThreshold).coerceIn(0f, 1f)
                    swipeReplyArmed = pulled >= swThreshold
                    invalidate()
                    if (swipeReplyArmed && !swTriggeredHaptic) {
                        swTriggeredHaptic = true
                        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    } else if (!swipeReplyArmed) {
                        swTriggeredHaptic = false
                    }
                }

                private fun finishSwipeReply(commit: Boolean) {
                    cancelLongPress()
                    isPressed = false
                    rowSuppressTapUntilMs = System.currentTimeMillis() + 450L
                    parent?.requestDisallowInterceptTouchEvent(false)
                    val shouldReply = (-bubbleStack.translationX) >= swThreshold && commit
                    bubbleStack.animate().cancel()
                    bubbleStack.animate()
                        .translationX(0f)
                        .setDuration(175L)
                        .setInterpolator(OvershootInterpolator(1.22f))
                        .setUpdateListener {
                            val curPull = (-bubbleStack.translationX).coerceAtLeast(0f)
                            swipeReplyProgress = (curPull / swThreshold).coerceIn(0f, 1f)
                            invalidate()
                        }
                        .withEndAction {
                            swipeReplyProgress = 0f
                            swipeReplyArmed = false
                            invalidate()
                        }
                        .start()
                    rowIsSwipingReply = false
                    if (shouldReply) {
                        setReplyTarget(m, openKeyboard = true)
                    }
                }

                override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
                    if (multiSelectActive) {
                        rowIsSwipingReply = false
                        return false
                    }
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            swDownX = ev.rawX
                            swDownY = ev.rawY
                            rowIsSwipingReply = false
                            swTriggeredHaptic = false
                            return false
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = ev.rawX - swDownX
                            val dy = ev.rawY - swDownY
                            // Intercept Telegram-exact Right-to-Left (R->L) swipe-to-reply over Photos, Videos, Albums, Files, Songs & Text!
                            if (!rowIsSwipingReply && dx < -swTouchSlop && (-dx) > kotlin.math.abs(dy) * 1.15f) {
                                if (!hitsHorizScrollCanScrollRight(this, swDownX, swDownY)) {
                                    rowIsSwipingReply = true
                                    rowSuppressTapUntilMs = System.currentTimeMillis() + 600L
                                    cancelLongPress()
                                    isPressed = false
                                    parent?.requestDisallowInterceptTouchEvent(true)
                                    updateSwipePull(dx)
                                    return true
                                }
                            }
                            return rowIsSwipingReply
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            if (rowIsSwipingReply) {
                                finishSwipeReply(ev.actionMasked == MotionEvent.ACTION_UP)
                                return true
                            }
                            return false
                        }
                    }
                    return super.onInterceptTouchEvent(ev)
                }

                @SuppressLint("ClickableViewAccessibility")
                override fun onTouchEvent(ev: MotionEvent): Boolean {
                    if (multiSelectActive) return super.onTouchEvent(ev)
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            swDownX = ev.rawX
                            swDownY = ev.rawY
                            rowIsSwipingReply = false
                            swTriggeredHaptic = false
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = ev.rawX - swDownX
                            val dy = ev.rawY - swDownY
                            if (kotlin.math.abs(dx) > dp(6) || kotlin.math.abs(dy) > dp(8)) {
                                cancelLongPress()
                                isPressed = false
                            }
                            if (!rowIsSwipingReply && dx < -swTouchSlop && (-dx) > kotlin.math.abs(dy) * 1.15f) {
                                rowIsSwipingReply = true
                                rowSuppressTapUntilMs = System.currentTimeMillis() + 600L
                                cancelLongPress()
                                isPressed = false
                                parent?.requestDisallowInterceptTouchEvent(true)
                            }
                            if (rowIsSwipingReply) {
                                updateSwipePull(dx)
                                return true
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            if (rowIsSwipingReply) {
                                finishSwipeReply(ev.actionMasked == MotionEvent.ACTION_UP)
                                return true
                            }
                        }
                    }
                    return super.onTouchEvent(ev)
                }

                override fun dispatchDraw(canvas: Canvas) {
                    super.dispatchDraw(canvas)
                    val p = swipeReplyProgress
                    if (p > 0.04f && width > dp(60) && height > dp(24)) {
                        val r = dp(16).toFloat()
                        val scale = (0.45f + 0.55f * p) * (if (swipeReplyArmed) 1.12f else 1f)
                        val cx = width - dp(24).toFloat() + (1f - p) * dp(16)
                        val cy = height * 0.5f
                        replyBgPaint.color = if (swipeReplyArmed) {
                            Color.argb((235 * p).toInt().coerceIn(0, 235), 37, 99, 235)
                        } else {
                            Color.argb((195 * p).toInt().coerceIn(0, 195), 24, 34, 54)
                        }
                        val sv = canvas.save()
                        canvas.scale(scale, scale, cx, cy)
                        canvas.drawCircle(cx, cy, r, replyBgPaint)
                        val halfIc = dp(8)
                        replyIconDrawable.alpha = (255 * p).toInt().coerceIn(0, 255)
                        replyIconDrawable.setBounds(
                            (cx - halfIc).toInt(), (cy - halfIc).toInt(),
                            (cx + halfIc).toInt(), (cy + halfIc).toInt()
                        )
                        replyIconDrawable.draw(canvas)
                        canvas.restoreToCount(sv)
                    }
                }
            }.apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = if (isMine) Gravity.END or Gravity.CENTER_VERTICAL else Gravity.START or Gravity.CENTER_VERTICAL
                clipChildren = false; clipToPadding = false
                setPadding(dp(2), if (sameSenderAsPrev) dp(1) else dp(2), dp(2), if (sameSenderAsNext) dp(1) else dp(8))
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }

            // Telegram-style Side Progress Widget (sits neatly BESIDE Photo/Video/Album/Sticker, NEVER covering the image!)
            var sideTransferWidget: View? = null
            var attachedReactBarOnThisRow = false
            fun createSideTransferProgressWidget(pct: Int, subLbl: String): LinearLayout {
                val box = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(dp(46), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        gravity = Gravity.BOTTOM
                        bottomMargin = dp(6)
                        if (isMine) marginEnd = dp(6) else marginStart = dp(6)
                    }
                    setOnClickListener {
                        cancelMediaTransferNow(activity, friend.uid, m.id)
                        Toast.makeText(activity, "Cancelled", Toast.LENGTH_SHORT).show()
                    }
                }
                val ring = CircularProgressRingView(activity).apply {
                    compactMode = true
                    progress = pct
                    layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
                }
                val tvSub = TextView(activity).apply {
                    text = subLbl
                    setTextColor(Color.WHITE)
                    textSize = 8.4f; setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    background = GradientDrawable().apply {
                        cornerRadius = dp(7).toFloat()
                        setColor(Color.parseColor("#B8080D18"))
                    }
                    setPadding(dp(4), dp(1), dp(4), dp(1))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dp(3)
                    }
                }
                box.addView(ring)
                if (subLbl.isNotBlank()) box.addView(tvSub)
                renderedProgressRings[m.id] = Triple(box, ring, tvSub)
                return box
            }

            // Zero-conflict raw-coordinate link hit-tester: direct 1-tap opens any URL/Markdown link immediately WITHOUT breaking bubble tap/double-tap/swipe-to-reply!
            fun findClickableSpanAtRawPoint(root: View, rawX: Float, rawY: Float): Pair<TextView, android.text.style.ClickableSpan>? {
                if (root.visibility != View.VISIBLE) return null
                if (root is TextView) {
                    val sp = root.text as? Spanned
                    val layout = root.layout
                    if (sp != null && layout != null) {
                        val loc = IntArray(2)
                        root.getLocationOnScreen(loc)
                        val vx = rawX - loc[0]
                        val vy = rawY - loc[1]
                        if (vx >= 0f && vx <= root.width && vy >= 0f && vy <= root.height) {
                            val lx = (vx - root.totalPaddingLeft + root.scrollX).toInt()
                            val ly = (vy - root.totalPaddingTop + root.scrollY).toInt()
                            if (ly >= 0 && ly <= layout.height) {
                                val line = layout.getLineForVertical(ly)
                                if (lx >= layout.getLineLeft(line) - dp(4) && lx <= layout.getLineRight(line) + dp(8)) {
                                    val off = layout.getOffsetForHorizontal(line, lx.toFloat())
                                    var hits = sp.getSpans(off, off, android.text.style.ClickableSpan::class.java)
                                    if (hits.isEmpty() && off > 0) {
                                        hits = sp.getSpans(off - 1, off - 1, android.text.style.ClickableSpan::class.java)
                                    }
                                    if (hits.isNotEmpty()) return root to hits[0]
                                }
                            }
                        }
                    }
                    return null
                }
                if (root is ViewGroup) {
                    for (ci in root.childCount - 1 downTo 0) {
                        val found = findClickableSpanAtRawPoint(root.getChildAt(ci), rawX, rawY)
                        if (found != null) return found
                    }
                }
                return null
            }

            fun addForwardedBadgeIfAny(parent: LinearLayout, onBlueBg: Boolean) {
                if (!m.isForwarded) return
                val fCol = if (onBlueBg) Color.parseColor("#DBEAFE") else colTextSub()
                val fRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(4)
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(11), dp(11)).apply { marginEnd = dp(4) }
                        setImageDrawable(FzGlyph("share_fwd", fCol))
                    })
                    addView(TextView(activity).apply {
                        text = "Forwarded"
                        setTextColor(fCol); textSize = 10.4f; setTypeface(null, Typeface.ITALIC)
                    })
                }
                parent.addView(fRow)
            }

            fun addQuotedReplyStripIfAny(parent: LinearLayout, onBlueBg: Boolean) {
                if (m.replyToPreview.isBlank()) return
                val quoteMaxTextW = (bubbleTextMaxW - dp(36)).coerceAtLeast(dp(156))
                val origMsg = if (m.replyToId.isNotBlank()) getFreshMessageById(m.replyToId) else null
                val thumbAny: Any? = when {
                    origMsg == null -> null
                    origMsg.mediaType == "IMAGE" || origMsg.mediaType == "VIDEO" -> {
                        origMsg.mediaLocalPath.takeIf { it.isNotBlank() && java.io.File(it).exists() }?.let { java.io.File(it) }
                            ?: origMsg.mediaUrl.takeIf { it.startsWith("http") }
                    }
                    origMsg.mediaType == "ALBUM" -> {
                        val firstObj = try { JSONArray(origMsg.albumItemsJson.ifBlank { "[]" }).optJSONObject(0) } catch (_: Throwable) { null }
                        val lp = firstObj?.optString("localPath", "").orEmpty()
                        val u = firstObj?.optString("url", "").orEmpty()
                        lp.takeIf { it.isNotBlank() && java.io.File(it).exists() }?.let { java.io.File(it) } ?: u.takeIf { it.startsWith("http") }
                    }
                    origMsg.songArtUrl.startsWith("http") -> origMsg.songArtUrl
                    else -> null
                }

                val qPal = resolveQuoteGlassPalette(
                    customQuoteColor = activeChatBubbleCfg.customQuoteColor,
                    onDarkBubble = onBlueBg,
                    isQuote = m.replyIsQuote,
                    quoteThemeId = activeChatBubbleCfg.quoteThemeId
                )
                val quoteBox = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    minimumWidth = dp(126)
                    background = TgQuoteCardDrawable(activity, qPal, activeChatBubbleCfg.quoteIconId, 11f)
                    setPadding(dp(11), dp(6), dp(12), dp(6))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(5)
                    }
                    setOnClickListener { v ->
                        if (multiSelectActive) {
                            toggleMessageSelection(m.id)
                        } else if (m.replyToId.isNotBlank()) {
                            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            jumpToAndHighlightQuotedMessage(m.replyToId, m.replyToPreview, m.replyIsQuote)
                        }
                    }
                }
                springTap(quoteBox, 0.96f)
                if (thumbAny != null) {
                    val qThumb = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(8) }
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(6).toFloat()) }
                        }
                        clipToOutline = true
                    }
                    try { Glide.with(activity).load(thumbAny).override(72, 72).centerCrop().into(qThumb) } catch (_: Throwable) {}
                    quoteBox.addView(qThumb)
                }
                val qCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                val qHeadRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                val accentTitleCol = qPal.senderColor
                qHeadRow.addView(TextView(activity).apply {
                    text = m.replyToSender.ifBlank { "Reply" }
                    setTextColor(accentTitleCol)
                    textSize = 11f; setTypeface(null, Typeface.BOLD)
                    maxWidth = (quoteMaxTextW - dp(18)).coerceAtLeast(dp(80))
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                if (m.replyIsQuote) {
                    qHeadRow.addView(TextView(activity).apply {
                        text = "”"
                        setTextColor(accentTitleCol)
                        textSize = 14f; setTypeface(null, Typeface.BOLD)
                        includeFontPadding = false
                        setPadding(dp(8), 0, 0, 0)
                    })
                }
                qCol.addView(qHeadRow)
                qCol.addView(TextView(activity).apply {
                    text = m.replyToPreview
                    typeface = activeChatTypeface
                    setTextColor(qPal.bodyColor)
                    textSize = 11.8f
                    maxWidth = quoteMaxTextW
                    maxLines = 2; ellipsize = TextUtils.TruncateAt.END
                })
                quoteBox.addView(qCol)
                parent.addView(quoteBox)
            }

            fun wireBubbleTapAndLongPress(target: View, onNormalTap: (() -> Unit)? = null) {
                var lastTapAtMs = 0L
                var pendingSingleTap: Runnable? = null
                var tapDownX = 0f
                var tapDownY = 0f

                target.setOnTouchListener { v, ev ->
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            tapDownX = ev.rawX
                            tapDownY = ev.rawY
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (kotlin.math.abs(ev.rawX - tapDownX) > dp(6) || kotlin.math.abs(ev.rawY - tapDownY) > dp(8)) {
                                v.cancelLongPress()
                                v.isPressed = false
                            }
                        }
                        MotionEvent.ACTION_CANCEL -> {
                            pendingSingleTap?.let { mainHandler.removeCallbacks(it) }
                            pendingSingleTap = null
                            v.cancelLongPress()
                            v.isPressed = false
                        }
                    }
                    false
                }

                target.setOnClickListener { v ->
                    if (rowIsSwipingReply || System.currentTimeMillis() < rowSuppressTapUntilMs) return@setOnClickListener
                    if (multiSelectActive) {
                        pendingSingleTap?.let { mainHandler.removeCallbacks(it) }
                        pendingSingleTap = null
                        toggleMessageSelection(m.id)
                        return@setOnClickListener
                    }
                    val hitLink = findClickableSpanAtRawPoint(v, tapDownX, tapDownY)
                    if (hitLink != null) {
                        pendingSingleTap?.let { mainHandler.removeCallbacks(it) }
                        pendingSingleTap = null
                        lastTapAtMs = 0L
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        try { hitLink.second.onClick(hitLink.first) } catch (_: Throwable) {}
                        return@setOnClickListener
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastTapAtMs <= 215L) {
                        lastTapAtMs = 0L
                        pendingSingleTap?.let { mainHandler.removeCallbacks(it) }
                        pendingSingleTap = null
                        triggerDoubleTapVipReaction(m.id, v)
                    } else {
                        lastTapAtMs = now
                        val singleAction = Runnable {
                            pendingSingleTap = null
                            if (!dlg.isShowing || multiSelectActive || rowIsSwipingReply || System.currentTimeMillis() < rowSuppressTapUntilMs) return@Runnable
                            if (onNormalTap != null) onNormalTap()
                            else showMessageTapPopup(m.id, v)
                        }
                        pendingSingleTap = singleAction
                        mainHandler.postDelayed(singleAction, 215L)
                    }
                }
                target.setOnLongClickListener {
                    if (rowIsSwipingReply || System.currentTimeMillis() < rowSuppressTapUntilMs || kotlin.math.abs(bubbleStack.translationX) > dp(2)) {
                        return@setOnLongClickListener false
                    }
                    pendingSingleTap?.let { mainHandler.removeCallbacks(it) }
                    pendingSingleTap = null
                    toggleMessageSelection(m.id)
                    true
                }
            }

            // Wire R->L Telegram reply swipe on empty row background too!
            wireBubbleTapAndLongPress(rowWrap) {
                showMessageTapPopup(m.id, bubbleStack)
            }

            if (isAi) {
                val aiBubble = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F5F7FF"))
                        else intArrayOf(Color.parseColor("#111726"), Color.parseColor("#161E31"))
                    ).apply {
                        cornerRadius = dp(20).toFloat()
                        setStroke(dp(1), Color.parseColor(if (isLight) "#346366F1" else "#426366F1"))
                    }
                    elevation = dp(if (isLight) 4 else 2).toFloat()
                    setPadding(dp(14), dp(12), dp(14), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                wireBubbleTapAndLongPress(aiBubble)
                val aiSongs = NovaAiAssistant.deserializeTracksFromJson(m.aiSongsJson)
                NovaAiAssistant.populateRichReplyIntoFriendBubble(
                    activity = activity,
                    bubble = aiBubble,
                    replyText = m.text,
                    richBlocksJson = m.aiBlocksJson,
                    songs = aiSongs,
                    onPlaySong = { trk -> handleChatSongToggle(trk) },
                    onOpenPlaylist = null,
                    onRegisterPlayIcon = { tid, tTitle, iv -> fcPlayBindings.add(FcPlayBinding(tid, tTitle, iv)) },
                    onSongCardToggle = { trk -> handleChatSongToggle(trk) },
                    lightMode = isLight
                )
                if (m.roomInviteCode.isNotBlank()) {
                    val aiRoomBox = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            if (isLight) intArrayOf(Color.parseColor("#ECFDF5"), Color.parseColor("#F0FDF4"))
                            else intArrayOf(Color.parseColor("#112622"), Color.parseColor("#0F1B26"))
                        ).apply {
                            cornerRadius = dp(16).toFloat()
                            setStroke(dp(1), Color.parseColor(if (isLight) "#5510B981" else "#551ED760"))
                        }
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            topMargin = dp(10)
                        }
                    }
                    val aiRmHead = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = dp(5)
                        }
                    }
                    aiRmHead.addView(View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(6) }
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(GREEN) }
                    })
                    aiRmHead.addView(TextView(activity).apply {
                        text = "NOVA AI LIVE DJ ROOM"
                        setTextColor(GREEN); textSize = 9.6f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    aiRmHead.addView(TextView(activity).apply {
                        text = m.roomInviteCode
                        setTextColor(if (isLight) Color.parseColor("#065F46") else Color.parseColor("#A7F3D0"))
                        textSize = 10f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(8).toFloat()
                            setColor(if (isLight) Color.parseColor("#DCFCE7") else Color.parseColor("#241ED760"))
                        }
                        setPadding(dp(7), dp(2), dp(7), dp(2))
                    })
                    aiRoomBox.addView(aiRmHead)
                    aiRoomBox.addView(TextView(activity).apply {
                        text = m.roomInviteName.ifBlank { "NovaAI DJ Lounge" }
                        setTextColor(colTextPrimary()); textSize = 14.6f; setTypeface(null, Typeface.BOLD)
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    })
                    aiRoomBox.addView(TextView(activity).apply {
                        text = "Host: NovaAI • Auto-DJ Queue Synced"
                        setTextColor(colTextSub()); textSize = 11.2f
                        setPadding(0, dp(2), 0, dp(9))
                    })
                    val btnJoinAiRoom = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                        background = GradientDrawable(
                            GradientDrawable.Orientation.LEFT_RIGHT,
                            intArrayOf(Color.parseColor("#10B981"), Color.parseColor("#059669"))
                        ).apply { cornerRadius = dp(13).toFloat() }
                        setPadding(dp(12), dp(9), dp(12), dp(9))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(7) }
                            setImageDrawable(FzGlyph("headphones", Color.WHITE))
                        })
                        addView(TextView(activity).apply {
                            text = "Join Live Room"
                            setTextColor(Color.WHITE); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
                        })
                        setOnClickListener {
                            if (multiSelectActive) { toggleMessageSelection(m.id); return@setOnClickListener }
                            val codeToJoin = m.roomInviteCode
                            Toast.makeText(activity, "Joining NovaAI Room $codeToJoin...", Toast.LENGTH_SHORT).show()
                            if (onJoinRoomCode != null) {
                                dlg.dismiss()
                                onJoinRoomCode(codeToJoin)
                            } else {
                                NovaLiveHub.joinRoomByInviteInput(activity, codeToJoin) { ok, msgRes ->
                                    Toast.makeText(activity, msgRes, Toast.LENGTH_LONG).show()
                                    if (ok) dlg.dismiss()
                                }
                            }
                        }
                    }
                    springTap(btnJoinAiRoom, 0.94f)
                    aiRoomBox.addView(btnJoinAiRoom)
                    aiBubble.addView(aiRoomBox)
                }
                aiBubble.addView(TextView(activity).apply {
                    text = formatChatClockTime(m.tsMs)
                    setTextColor(colTextSub())
                    textSize = 9.6f; gravity = Gravity.END; setPadding(0, dp(6), 0, 0)
                })
                bubbleStack.addView(aiBubble)
            } else if (m.songTitle.isNotBlank()) {
                // WIDER STANDALONE PRO MUSIC CARD (Zero ugly blue outer bubble!)
                val trkObj = NovaTrack(
                    id = m.songId.ifBlank { "chat_${m.id}" },
                    title = m.songTitle,
                    artist = m.songArtist,
                    streamUrl = m.songStreamUrl,
                    artworkUrl = m.songArtUrl.takeIf { it.isNotBlank() },
                    isLocal = false
                )
                val ivPlayBtn = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                    setImageDrawable(FzGlyph("play", if (isLight) Color.WHITE else Color.parseColor("#080A10")))
                }
                fcPlayBindings.add(FcPlayBinding(trkObj.id, trkObj.title, ivPlayBtn))

                val cardShell = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F8FAFD"))
                        else intArrayOf(Color.parseColor("#182033"), Color.parseColor("#111624"))
                    ).apply {
                        cornerRadius = dp(20).toFloat()
                        setStroke(dp(1), if (isLight) Color.parseColor("#180F172A") else Color.parseColor("#24FFFFFF"))
                    }
                    elevation = dp(if (isLight) 4 else 2).toFloat()
                    setPadding(dp(12), dp(12), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(songCardTargetW, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                wireBubbleTapAndLongPress(cardShell) { handleChatSongToggle(trkObj) }
                springTap(cardShell, 0.98f)
                addForwardedBadgeIfAny(cardShell, onBlueBg = false)

                val topMusicRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val ivArt = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)).apply { marginEnd = dp(12) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(13).toFloat()) }
                    }
                    clipToOutline = true
                    setBackgroundColor(if (isLight) Color.parseColor("#E2E8F0") else Color.parseColor("#1E293B"))
                }
                if (m.songArtUrl.startsWith("http")) {
                    Glide.with(activity).load(m.songArtUrl).override(140, 140).centerCrop().into(ivArt)
                } else {
                    ivArt.setBackgroundColor(ACCENT_BLUE)
                    ivArt.setImageDrawable(FzGlyph("headphones", Color.WHITE))
                }

                val sCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(10) }
                }
                sCol.addView(TextView(activity).apply {
                    text = m.songTitle
                    setTextColor(colTextPrimary()); textSize = 14.2f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                sCol.addView(TextView(activity).apply {
                    text = m.songArtist.ifBlank { "NovaMusic Track" }
                    setTextColor(colTextSub()); textSize = 11.4f
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(2), 0, dp(5))
                })
                val tagPill = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(7).toFloat()
                        setColor(if (isLight) Color.parseColor("#DCFCE7") else Color.parseColor("#1E1ED760"))
                    }
                    setPadding(dp(7), dp(2), dp(7), dp(2))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(9), dp(9)).apply { marginEnd = dp(4) }
                        setImageDrawable(FzGlyph("music_note", if (isLight) Color.parseColor("#15803D") else Color.parseColor("#4ADE80")))
                    })
                    addView(TextView(activity).apply {
                        text = "NovaMusic"
                        setTextColor(if (isLight) Color.parseColor("#15803D") else Color.parseColor("#4ADE80"))
                        textSize = 9.4f; setTypeface(null, Typeface.BOLD)
                    })
                }
                sCol.addView(tagPill)

                val btnPlayCircle = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        if (isLight) intArrayOf(Color.parseColor("#10B981"), Color.parseColor("#059669"))
                        else intArrayOf(Color.parseColor("#22C55E"), Color.parseColor("#1ED760"))
                    ).apply { shape = GradientDrawable.OVAL }
                    addView(ivPlayBtn)
                    setOnClickListener {
                        if (multiSelectActive) toggleMessageSelection(m.id)
                        else handleChatSongToggle(trkObj)
                    }
                }
                springTap(btnPlayCircle, 0.86f)
                topMusicRow.addView(ivArt); topMusicRow.addView(sCol); topMusicRow.addView(btnPlayCircle)
                cardShell.addView(topMusicRow)

                if (m.text.isNotBlank()) {
                    cardShell.addView(View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                            topMargin = dp(9); bottomMargin = dp(7)
                        }
                        setBackgroundColor(if (isLight) Color.parseColor("#E2E8F0") else Color.parseColor("#1AFFFFFF"))
                    })
                    cardShell.addView(TextView(activity).apply {
                        text = buildRichChatTextWithCustomEmojis(activity, m.text, dp(25), if (isLight) ACCENT_BLUE else Color.parseColor("#93C5FD"), liftPx = dp(3))
                        setTextColor(colTextPrimary()); textSize = 13.6f
                        setLineSpacing(dp(2).toFloat(), 1.12f)
                    })
                }

                val footRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(2), dp(8), dp(2), 0)
                }
                footRow.addView(TextView(activity).apply {
                    text = if (isMine) "You shared a track" else "${friend.name} shared a track"
                    setTextColor(colTextSub()); textSize = 9.8f
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                footRow.addView(TextView(activity).apply {
                    text = formatChatClockTime(m.tsMs)
                    setTextColor(colTextSub()); textSize = 9.8f
                })
                if (isMine) {
                    val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = false)
                    val ivStat = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginStart = dp(4) }
                        setImageDrawable(FzGlyph(icKind, icCol))
                    }
                    renderedStatusIcons[m.id] = ivStat to false
                    footRow.addView(ivStat)
                }
                cardShell.addView(footRow)
                bubbleStack.addView(cardShell)
            } else if (m.mediaType == "STICKER") {
                val progPct = mediaTransferProgress[m.id]
                val errMsg = mediaTransferErrors[m.id]
                val hasLocal = m.mediaLocalPath.isNotBlank() && java.io.File(m.mediaLocalPath).exists()
                val stkWrap = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = if (isMine) Gravity.END else Gravity.START
                    setPadding(dp(4), dp(2), dp(4), dp(2))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                wireBubbleTapAndLongPress(stkWrap) {
                    openTelegramStickerPackSheet(
                        activity = activity,
                        friendUid = friend.uid,
                        msg = m,
                        lightMode = isLight,
                        onSendStickerFile = { sf, knownH, knownU ->
                            val rRef = activeReplyTarget
                            val rQ = activeReplyCustomQuote
                            if (rRef != null || rQ != null) setReplyTarget(null, openKeyboard = false)
                            uploadAndSendStickerFileToFriend(
                                activity = activity,
                                friend = friend,
                                stickerFile = sf,
                                replyToId = rRef?.id.orEmpty(),
                                replyToSender = rRef?.let { resolveReplySenderLabel(it) }.orEmpty(),
                                replyToPreview = rQ ?: rRef?.let { resolveReplyPreviewLine(it) }.orEmpty(),
                                replyIsQuote = rQ != null,
                                knownHash = knownH,
                                knownCloudUrl = knownU,
                                skipOpenChatNotify = true,
                                onInstantMsgCreated = { sentMsg -> appendSentMsgHook?.invoke(sentMsg) }
                            )
                            rootFrame.post { playChatSoundFx(activity, isSend = true) }
                        },
                        onPacksMutated = {
                            stickerTabDirty = true
                            stickerTabBuilt = false
                            prewarmStickerThumbsAsync(activity, 220)
                            if (activeTrayMode == "STICKER" && emojiTrayOpen) populateEmojiTrayCb?.invoke()
                        }
                    )
                }
                addForwardedBadgeIfAny(stkWrap, onBlueBg = false)
                addQuotedReplyStripIfAny(stkWrap, onBlueBg = false)

                val srcAny: Any? = when {
                    hasLocal -> java.io.File(m.mediaLocalPath)
                    m.mediaUrl.startsWith("http") -> m.mediaUrl
                    else -> null
                }
                if (!hasLocal && m.mediaUrl.startsWith("http") && progPct == null && errMsg.isNullOrBlank()) {
                    downloadMediaMessageLocallyAsync(activity, friend.uid, m, silent = true)
                }
                if (srcAny == null && progPct == null) {
                    val missingPill = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(16).toFloat()
                            setColor(if (isLight) Color.parseColor("#E6FFFFFF") else Color.parseColor("#CC161E30"))
                            setStroke(dp(1), colHeaderStroke())
                        }
                        setPadding(dp(12), dp(10), dp(14), dp(10))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(4) }
                        addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(8) }
                            setImageDrawable(FzGlyph("sticker_add", colTextSub()))
                        })
                        addView(TextView(activity).apply {
                            text = if (!errMsg.isNullOrBlank()) "Sticker failed • $errMsg" else "Sticker unavailable"
                            setTextColor(colTextSub()); textSize = 11.8f; setTypeface(null, Typeface.BOLD)
                        })
                    }
                    stkWrap.addView(missingPill)
                    val fallbackMeta = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(if (isLight) Color.parseColor("#D8FFFFFF") else Color.parseColor("#B8162033"))
                        }
                        setPadding(dp(7), dp(2), dp(7), dp(2))
                    }
                    fallbackMeta.addView(TextView(activity).apply { text = formatChatClockTime(m.tsMs); setTextColor(colTextSub()); textSize = 9.6f })
                    if (isMine) {
                        val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = false)
                        val ivStat = ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginStart = dp(4) }
                            setImageDrawable(FzGlyph(icKind, icCol))
                        }
                        renderedStatusIcons[m.id] = ivStat to false
                        fallbackMeta.addView(ivStat)
                    }
                    stkWrap.addView(fallbackMeta)
                } else {
                    // Telegram-Exact Big Crisp Sticker (~204dp) with Overlaid Bottom-Right Frosted Time + Tick Pill!
                    val stkSizePx = (activity.resources.displayMetrics.widthPixels * 0.54f).toInt().coerceIn(dp(186), dp(212))
                    val stkBox = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(stkSizePx, stkSizePx).apply { bottomMargin = dp(2) }
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(16).toFloat()) }
                        }
                        clipToOutline = true
                    }
                    // Crisp Frosted Sticker Icon Placeholder until sticker finishes downloading/rendering (ZERO blank box!)
                    val stkPlaceholder = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(18).toFloat()
                            setColor(if (isLight) Color.parseColor("#E6EFF6FF") else Color.parseColor("#CC141B2D"))
                            setStroke(dp(1), colHeaderStroke())
                        }
                        addView(FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64)).apply { bottomMargin = dp(8) }
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(if (isLight) Color.parseColor("#1A2563EB") else Color.parseColor("#2438BDF8"))
                            }
                            addView(ImageView(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER)
                                setImageDrawable(FzGlyph("sticker_add", ACCENT_SKY))
                            })
                        })
                        addView(TextView(activity).apply {
                            text = if (isMine && progPct != null) "Sending sticker..." else "Loading sticker..."
                            setTextColor(colTextSub())
                            textSize = 11f
                            setTypeface(null, Typeface.BOLD)
                        })
                    }
                    val ivStk = ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                    }
                    stkBox.addView(stkPlaceholder)
                    stkBox.addView(ivStk)
                    if (srcAny != null) {
                        loadStickerIntoImageView(activity, srcAny, ivStk, 0) {
                            stkPlaceholder.visibility = View.GONE
                        }
                    }
                    if (progPct != null) {
                        val inBox = FrameLayout(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(38), dp(38), Gravity.TOP or Gravity.START).apply {
                                topMargin = dp(7); marginStart = dp(7)
                            }
                            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#CC080D18")) }
                            setOnClickListener {
                                cancelMediaTransferNow(activity, friend.uid, m.id)
                                Toast.makeText(activity, "Cancelled", Toast.LENGTH_SHORT).show()
                            }
                        }
                        val ring = CircularProgressRingView(activity).apply {
                            compactMode = true; progress = progPct
                            layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER)
                        }
                        val tvStub = TextView(activity)
                        inBox.addView(ring)
                        stkBox.addView(inBox)
                        renderedProgressRings[m.id] = Triple(inBox, ring, tvStub)
                    }

                    val overlayMetaPill = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            Gravity.BOTTOM or Gravity.END
                        ).apply {
                            marginEnd = dp(7)
                            bottomMargin = dp(7)
                        }
                        background = GradientDrawable().apply {
                            cornerRadius = dp(11).toFloat()
                            setColor(Color.parseColor("#8C0B1220"))
                            setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                        }
                        setPadding(dp(7), dp(2), dp(7), dp(2))
                    }
                    overlayMetaPill.addView(TextView(activity).apply {
                        text = formatChatClockTime(m.tsMs)
                        setTextColor(Color.WHITE)
                        textSize = 9.8f
                        setTypeface(null, Typeface.BOLD)
                    })
                    if (isMine) {
                        val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = true)
                        val ivStat = ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginStart = dp(4) }
                            setImageDrawable(FzGlyph(icKind, icCol))
                        }
                        renderedStatusIcons[m.id] = ivStat to true
                        overlayMetaPill.addView(ivStat)
                    }
                    stkBox.addView(overlayMetaPill)
                    stkWrap.addView(stkBox)
                }
                bubbleStack.addView(stkWrap)
            } else if (m.mediaType == "STICKER_PACK") {
                val progPct = mediaTransferProgress[m.id]
                val progLbl = mediaTransferLabel[m.id].orEmpty()
                val errMsg = mediaTransferErrors[m.id]
                val packArr = try { JSONArray(m.albumItemsJson.ifBlank { "[]" }) } catch (_: Throwable) { JSONArray() }
                val packId = m.mediaPublicId.trim().ifBlank { "shared_${m.id}" }
                val packName = m.mediaFileName.trim().ifBlank { "Sticker Pack" }
                val packAuthor = m.text.trim().ifBlank { if (isMine) "You" else friend.name }
                val totalStks = packArr.length().coerceAtLeast(m.mediaSizeBytes.toInt())
                val isAdded = isStickerPackInstalled(activity, packId)

                val pCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F5F8FF"))
                        else intArrayOf(Color.parseColor("#182135"), Color.parseColor("#111726"))
                    ).apply {
                        cornerRadius = dp(20).toFloat()
                        setStroke(dp(1), if (isLight) Color.parseColor("#242563EB") else Color.parseColor("#3360A5FA"))
                    }
                    elevation = dp(if (isLight) 3 else 1).toFloat()
                    setPadding(dp(12), dp(11), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(songCardTargetW, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                wireBubbleTapAndLongPress(pCard) {
                    openSharedStickerPackPreviewDialog(
                        activity = activity,
                        friendUid = friend.uid,
                        msg = m,
                        lightMode = isLight,
                        onSendSingleSticker = { sf ->
                            playChatSoundFx(activity, isSend = true)
                            uploadAndSendStickerFileToFriend(activity, friend, sf)
                        },
                        onPackInstalled = {
                            if (activeTrayMode == "STICKER" && emojiTrayOpen) populateEmojiTray()
                            hasCompletedInitialRender = false
                            renderChatMessages(false)
                        }
                    )
                }
                addForwardedBadgeIfAny(pCard, onBlueBg = false)

                val hRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(9) }
                }
                hRow.addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) }
                    background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(ACCENT_SKY, ACCENT_BLUE)).apply { cornerRadius = dp(11).toFloat() }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                        setImageDrawable(FzGlyph("sticker_add", Color.WHITE))
                    })
                })
                val hCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                hCol.addView(TextView(activity).apply {
                    text = packName; setTextColor(colTextPrimary()); textSize = 14.5f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                hCol.addView(TextView(activity).apply {
                    text = "$totalStks sticker${if (totalStks == 1) "" else "s"} • by $packAuthor"
                    setTextColor(colTextSub()); textSize = 11f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                hRow.addView(hCol)
                pCard.addView(hRow)

                // 4-Sticker Mini Preview Strip inside Pack Card
                val prevStrip = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(9) }
                }
                val previewCount = minOf(4, packArr.length())
                for (pi in 0 until previewCount) {
                    val po = packArr.optJSONObject(pi)
                    val lp = po?.optString("localPath", "").orEmpty()
                    val h = po?.optString("hash", "").orEmpty()
                    val u = po?.optString("url", "").orEmpty()
                    val srcAny: Any? = lp.takeIf { it.isNotBlank() && java.io.File(it).exists() }?.let { java.io.File(it) }
                        ?: if (h.isNotBlank()) findCachedStickerByHash(activity, h) else null
                        ?: u.takeIf { it.startsWith("http") }
                    val box = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(0, dp(58), 1f).apply { if (pi < previewCount - 1) marginEnd = dp(5) }
                        background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(colIconPillBg()) }
                        setPadding(dp(4), dp(4), dp(4), dp(4))
                    }
                    val ivP = ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                    }
                    if (srcAny != null) loadStickerIntoImageView(activity, srcAny, ivP, 128)
                    box.addView(ivP)
                    prevStrip.addView(box)
                }
                if (previewCount > 0) pCard.addView(prevStrip)

                val ctaBtn = TextView(activity).apply {
                    text = when {
                        progPct != null -> "${if (isMine) "Sharing" else "Adding"} $progLbl ($progPct%)"
                        !errMsg.isNullOrBlank() -> "Failed • $errMsg"
                        isAdded -> "View / Edit Pack ✓"
                        else -> "Add Pack ($totalStks Stickers)"
                    }
                    gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        when {
                            !errMsg.isNullOrBlank() -> intArrayOf(Color.parseColor("#EF4444"), Color.parseColor("#DC2626"))
                            isAdded -> intArrayOf(GREEN, Color.parseColor("#059669"))
                            else -> intArrayOf(ACCENT_SKY, ACCENT_BLUE)
                        }
                    ).apply { cornerRadius = dp(13).toFloat() }
                    setPadding(dp(12), dp(9), dp(12), dp(9))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    setOnClickListener {
                        if (multiSelectActive) { toggleMessageSelection(m.id); return@setOnClickListener }
                        if (progPct != null) return@setOnClickListener
                        openSharedStickerPackPreviewDialog(
                            activity = activity,
                            friendUid = friend.uid,
                            msg = m,
                            lightMode = isLight,
                            onSendSingleSticker = { sf ->
                                playChatSoundFx(activity, isSend = true)
                                uploadAndSendStickerFileToFriend(activity, friend, sf)
                            },
                            onPackInstalled = {
                                if (activeTrayMode == "STICKER" && emojiTrayOpen) populateEmojiTray()
                                hasCompletedInitialRender = false
                                renderChatMessages(false)
                            }
                        )
                    }
                }
                springTap(ctaBtn, 0.95f)
                pCard.addView(ctaBtn)

                val pFoot = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END or Gravity.CENTER_VERTICAL
                    setPadding(dp(2), dp(6), dp(2), 0)
                }
                pFoot.addView(TextView(activity).apply { text = formatChatClockTime(m.tsMs); setTextColor(colTextSub()); textSize = 9.6f })
                if (isMine) {
                    val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = false)
                    val ivStat = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginStart = dp(4) }
                        setImageDrawable(FzGlyph(icKind, icCol))
                    }
                    renderedStatusIcons[m.id] = ivStat to false
                    pFoot.addView(ivStat)
                }
                pCard.addView(pFoot)
                bubbleStack.addView(pCard)
            } else if (m.mediaType == "AGREEMENT_CARD" || m.mediaType == "AGREEMENT_DONE" || m.mediaType == "AGREEMENT_MISS") {
                val agrCard = buildAgreementMessageCardView(
                    activity = activity,
                    friend = friend,
                    msg = m,
                    isMine = isMine,
                    isLight = isLight,
                    bubbleCfg = activeChatBubbleCfg,
                    chatTypeface = activeChatTypeface,
                    onViewContract = { agrObj ->
                        openContractDetailSheet(activity, friend, agrObj, isLight, activeChatBubbleCfg, activeChatTypeface) {
                            agreementUiVersion++
                            refreshAgreementBannerCb?.invoke()
                            renderChatMessages(false)
                        }
                    },
                    onSignNow = { agrObj ->
                        signAgreement(activity, friend, agrObj.id)
                        agreementUiVersion++
                        Toast.makeText(activity, "Agreement Signed & Active!", Toast.LENGTH_SHORT).show()
                        refreshAgreementBannerCb?.invoke()
                        renderChatMessages(false)
                    }
                )
                wireBubbleTapAndLongPress(agrCard)
                bubbleStack.addView(agrCard)
            } else if (m.mediaType == "BIRTHDAY_MEMORY") {
                val memCard = NovaBirthdaySurpriseEngine.buildBirthdayMemoryCardView(
                    activity = activity,
                    msg = m,
                    isLight = isLight,
                    chatTypeface = activeChatTypeface
                )
                wireBubbleTapAndLongPress(memCard)
                bubbleStack.addView(memCard)
            } else if (m.mediaType == "GIF") {
                val dims = m.mediaFileName.split("x")
                val gw = (dims.getOrNull(0)?.toIntOrNull() ?: 320).coerceIn(120, 900)
                val gh = (dims.getOrNull(1)?.toIntOrNull() ?: 240).coerceIn(100, 900)
                val gifCardW = (activity.resources.displayMetrics.widthPixels * 0.68f).toInt().coerceIn(dp(210), dp(286))
                val gifH = ((gifCardW.toFloat() * gh.toFloat()) / gw.toFloat()).toInt().coerceIn(dp(120), dp(270))

                val gifShell = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(17).toFloat()
                        setColor(if (isLight) Color.WHITE else Color.parseColor("#131A29"))
                        setStroke(dp(1), if (isMine) Color.parseColor("#4460A5FA") else (if (isLight) Color.parseColor("#1A0F172A") else Color.parseColor("#26FFFFFF")))
                    }
                    val rim = dp(1)
                    setPadding(rim, rim, rim, rim)
                    layoutParams = LinearLayout.LayoutParams(gifCardW, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                wireBubbleTapAndLongPress(gifShell)
                if (m.isForwarded || m.replyToPreview.isNotBlank()) {
                    val headPad = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(8), dp(6), dp(8), dp(2))
                    }
                    addForwardedBadgeIfAny(headPad, onBlueBg = false)
                    addQuotedReplyStripIfAny(headPad, onBlueBg = false)
                    gifShell.addView(headPad)
                }

                val gifFrame = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, gifH)
                    setBackgroundColor(Color.parseColor("#111827"))
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(16).toFloat()) }
                    }
                    clipToOutline = true
                }
                val ivGif = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
                val gifSrc: Any? = m.mediaLocalPath.takeIf { it.isNotBlank() && java.io.File(it).exists() }?.let { java.io.File(it) }
                    ?: m.mediaUrl.takeIf { it.startsWith("http") }
                if (gifSrc != null) {
                    loadSmoothGifIntoImageView(activity, ivGif, gifSrc, maxDimPx = 560, centerCrop = true)
                }
                gifFrame.addView(ivGif)

                // Crisp top-left GIF badge
                gifFrame.addView(TextView(activity).apply {
                    text = "GIF"
                    setTextColor(Color.WHITE); textSize = 9.4f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(Color.parseColor("#9E080D18")) }
                    setPadding(dp(6), dp(2), dp(6), dp(2))
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                        topMargin = dp(7); marginStart = dp(7)
                    }
                })

                // Floating translucent time + tick pill bottom-right
                val gTimePill = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#9E080D18")) }
                    setPadding(dp(7), dp(2), dp(7), dp(2))
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply {
                        marginEnd = dp(6); bottomMargin = dp(6)
                    }
                }
                gTimePill.addView(TextView(activity).apply {
                    text = formatChatClockTime(m.tsMs); setTextColor(Color.WHITE); textSize = 9.6f; setTypeface(null, Typeface.BOLD)
                })
                if (isMine) {
                    val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = true)
                    val ivStat = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginStart = dp(4) }
                        setImageDrawable(FzGlyph(icKind, icCol))
                    }
                    renderedStatusIcons[m.id] = ivStat to true
                    gTimePill.addView(ivStat)
                }
                gifFrame.addView(gTimePill)
                gifShell.addView(gifFrame)
                bubbleStack.addView(gifShell)
            } else if (m.mediaType.isNotBlank() && m.mediaType != "IG_PROCESSING") {
                val progPct = mediaTransferProgress[m.id]
                val errMsg = mediaTransferErrors[m.id]
                val hasLocal = m.mediaLocalPath.isNotBlank() && java.io.File(m.mediaLocalPath).exists()
                val isVisualMedia = !m.isViewOnce && (m.mediaType == "ALBUM" || m.mediaType == "IMAGE" || m.mediaType == "VIDEO")
                val hasCaptionOrHeader = m.text.isNotBlank() || m.replyToPreview.isNotBlank() || m.isForwarded
                val isBorderlessVisual = isVisualMedia && !hasCaptionOrHeader
                // 100% ZERO-BLOCKING UI-THREAD CACHE LOOKUP (Never run MediaMetadataRetriever or ExifInterface on main thread!)
                val localVidMeta: VideoMetaInfo? = if (!m.isViewOnce && m.mediaType == "VIDEO") {
                    (if (hasLocal) videoMetaCache[m.mediaLocalPath] else null)
                        ?: videoMetaCache[m.id]
                        ?: (if (m.mediaUrl.startsWith("http")) videoMetaCache[m.mediaUrl] else null)
                } else null
                val singleMediaDims: Pair<Int, Int>? = if (!m.isViewOnce && (m.mediaType == "IMAGE" || m.mediaType == "VIDEO")) {
                    when {
                        hasLocal && m.mediaType == "IMAGE" -> mediaDimCache[m.mediaLocalPath] ?: mediaDimCache[m.id] ?: mediaDimCache[m.mediaUrl]
                        localVidMeta != null && localVidMeta.width > 0 && localVidMeta.height > 0 -> localVidMeta.width to localVidMeta.height
                        else -> mediaDimCache[m.id] ?: mediaDimCache[m.mediaUrl]
                    }
                } else null
                val computedMediaBox: Pair<Int, Int>? = if (!m.isViewOnce && (m.mediaType == "IMAGE" || m.mediaType == "VIDEO")) {
                    if (singleMediaDims != null) computeTelegramMediaBoxSize(singleMediaDims.first, singleMediaDims.second, hasCaptionOrHeader)
                    else null
                } else null
                val rawMCardW = (activity.resources.displayMetrics.widthPixels * (if (m.mediaType == "ALBUM") 0.78f else if (isVisualMedia) 0.73f else 0.72f)).toInt().coerceIn(dp(242), dp(328))
                val mCardW = computedMediaBox?.first ?: rawMCardW
                val mCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        if (isMine) {
                            if (isLight) intArrayOf(Color.parseColor("#3B82F6"), Color.parseColor("#2563EB"))
                            else intArrayOf(Color.parseColor("#2E4BC8"), Color.parseColor("#1E3A8A"))
                        } else {
                            if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F8FAFD"))
                            else intArrayOf(Color.parseColor("#161E30"), Color.parseColor("#111725"))
                        }
                    ).apply {
                        cornerRadius = dp(if (isVisualMedia) 17 else 20).toFloat()
                        if (isVisualMedia) {
                            setStroke(dp(1), if (isMine) Color.parseColor("#4460A5FA") else (if (isLight) Color.parseColor("#1A0F172A") else Color.parseColor("#26FFFFFF")))
                        } else if (!isMine) {
                            setStroke(dp(1), if (isLight) Color.parseColor("#160F172A") else Color.parseColor("#22FFFFFF"))
                        }
                    }
                    elevation = 0f
                    if (isVisualMedia) {
                        val rim = dp(1)
                        setPadding(rim, rim, rim, if (isBorderlessVisual) rim else dp(6))
                    } else {
                        setPadding(dp(7), dp(7), dp(7), dp(7))
                    }
                    layoutParams = LinearLayout.LayoutParams(mCardW, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                wireBubbleTapAndLongPress(mCard)
                if (m.isForwarded || m.replyToPreview.isNotBlank()) {
                    if (isVisualMedia) {
                        val headPad = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(dp(8), dp(6), dp(8), dp(2))
                        }
                        addForwardedBadgeIfAny(headPad, onBlueBg = isMine)
                        addQuotedReplyStripIfAny(headPad, onBlueBg = isMine)
                        mCard.addView(headPad)
                    } else {
                        addForwardedBadgeIfAny(mCard, onBlueBg = isMine)
                        addQuotedReplyStripIfAny(mCard, onBlueBg = isMine)
                    }
                }

                fun attachFloatingMediaTimePill(host: FrameLayout) {
                    val fPill = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(Color.parseColor("#9E080D18"))
                        }
                        setPadding(dp(7), dp(2), dp(7), dp(2))
                        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply {
                            marginEnd = dp(6); bottomMargin = dp(6)
                        }
                    }
                    fPill.addView(TextView(activity).apply {
                        text = formatChatClockTime(m.tsMs)
                        setTextColor(Color.WHITE); textSize = 9.6f; setTypeface(null, Typeface.BOLD)
                    })
                    if (isMine) {
                        val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = true)
                        val ivStat = ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginStart = dp(4) }
                            setImageDrawable(FzGlyph(icKind, icCol))
                        }
                        renderedStatusIcons[m.id] = ivStat to true
                        fPill.addView(ivStat)
                    }
                    host.addView(fPill)
                }

                fun applyTelegramBlurIfUndownloaded(iv: ImageView, shouldBlur: Boolean) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        iv.setRenderEffect(
                            if (shouldBlur) android.graphics.RenderEffect.createBlurEffect(24f, 24f, Shader.TileMode.CLAMP)
                            else null
                        )
                    } else {
                        iv.alpha = if (shouldBlur) 0.58f else 1f
                    }
                }

                fun attachCornerTransferBadge(host: FrameLayout, needsDownload: Boolean, onDownloadTap: () -> Unit) {
                    if (progPct != null) {
                        val sizeHint = mediaTransferLabel[m.id]?.takeIf { it.isNotBlank() } ?: formatMediaSizeShort(m.mediaSizeBytes)
                        val progPill = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            elevation = dp(5).toFloat()
                            background = GradientDrawable(
                                GradientDrawable.Orientation.TL_BR,
                                intArrayOf(Color.parseColor("#7A1E293B"), Color.parseColor("#660F172A"))
                            ).apply {
                                cornerRadius = dp(22).toFloat()
                                setStroke(dp(1), Color.parseColor("#66FFFFFF"))
                            }
                            setPadding(dp(5), dp(5), dp(11), dp(5))
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                Gravity.TOP or Gravity.START
                            ).apply {
                                topMargin = dp(8)
                                marginStart = dp(8)
                            }
                            setOnClickListener {
                                cancelMediaTransferNow(activity, friend.uid, m.id)
                                Toast.makeText(activity, "Cancelled", Toast.LENGTH_SHORT).show()
                            }
                        }
                        springTap(progPill, 0.92f)
                        val ring = CircularProgressRingView(activity).apply {
                            compactMode = true
                            showCancelCross = true
                            progress = progPct
                            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
                        }
                        val metaCol = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(dp(8), 0, 0, 0)
                        }
                        val tvLivePct = TextView(activity).apply {
                            tag = "live_pct_meta"
                            text = if (sizeHint.isNotBlank()) "$progPct% • $sizeHint" else "$progPct%"
                            setTextColor(Color.WHITE)
                            textSize = 10.8f
                            setTypeface(null, Typeface.BOLD)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        }
                        val isDownloadNow = mediaTransferIsDownload[m.id] == true || !isMine || (m.mediaUrl.startsWith("http") && m.sentToCloud)
                        val tvModeSub = TextView(activity).apply {
                            text = if (isDownloadNow) "Downloading" else "Uploading"
                            setTextColor(Color.parseColor("#7DD3FC"))
                            textSize = 8.8f
                            setTypeface(null, Typeface.BOLD)
                            maxLines = 1
                        }
                        metaCol.addView(tvLivePct)
                        metaCol.addView(tvModeSub)
                        progPill.addView(ring)
                        progPill.addView(metaCol)
                        host.addView(progPill)
                        renderedProgressRings[m.id] = Triple(progPill, ring, tvLivePct)
                    } else if (needsDownload) {
                        host.addView(View(activity).apply {
                            setBackgroundColor(Color.parseColor("#38060A14"))
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        })
                        val dlPill = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                            elevation = dp(5).toFloat()
                            background = GradientDrawable(
                                GradientDrawable.Orientation.TL_BR,
                                intArrayOf(Color.parseColor("#7A1E293B"), Color.parseColor("#660F172A"))
                            ).apply {
                                cornerRadius = dp(22).toFloat()
                                setStroke(dp(1), Color.parseColor("#66FFFFFF"))
                            }
                            setPadding(dp(6), dp(6), dp(12), dp(6))
                            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                                topMargin = dp(8); marginStart = dp(8)
                            }
                            setOnClickListener { onDownloadTap() }
                        }
                        springTap(dlPill, 0.92f)
                        dlPill.addView(FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(8) }
                            background = GradientDrawable(
                                GradientDrawable.Orientation.TL_BR,
                                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#2563EB"))
                            ).apply { shape = GradientDrawable.OVAL }
                            addView(ImageView(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                                setImageDrawable(FzGlyph("download_arrow", Color.WHITE))
                            })
                        })
                        val rawSz = formatMediaSizeShort(m.mediaSizeBytes)
                        val topTitle = when {
                            rawSz.isNotBlank() && m.mediaType == "VIDEO" -> "Video • $rawSz"
                            rawSz.isNotBlank() -> "HD • $rawSz"
                            m.mediaType == "VIDEO" -> "HD Video"
                            else -> "HD Photo"
                        }
                        val dlCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                        dlCol.addView(TextView(activity).apply {
                            text = topTitle
                            setTextColor(Color.WHITE); textSize = 10.8f; setTypeface(null, Typeface.BOLD)
                        })
                        dlCol.addView(TextView(activity).apply {
                            text = "Tap to download"
                            setTextColor(Color.parseColor("#BAE6FD")); textSize = 8.8f; setTypeface(null, Typeface.BOLD)
                        })
                        dlPill.addView(dlCol)
                        host.addView(dlPill)
                    }
                }

                if (m.isViewOnce) {
                    val isOpenedVo = m.viewOnceOpenedAtMs > 0L
                    val voRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(14).toFloat()
                            setColor(if (isMine) Color.parseColor("#2B0A1633") else colIconPillBg())
                        }
                        setPadding(dp(11), dp(10), dp(12), dp(10))
                        setOnClickListener {
                            if (multiSelectActive) toggleMessageSelection(m.id)
                            else openViewOnceMediaViewer(activity, friend.uid, m)
                        }
                        setOnLongClickListener { toggleMessageSelection(m.id); true }
                    }
                    val voTint = if (isOpenedVo) colTextSub() else if (isMine) Color.parseColor("#7DD3FC") else ACCENT_BLUE
                    val voIconBox = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(if (isOpenedVo) Color.parseColor("#2264748B") else Color.parseColor("#2838BDF8"))
                        }
                    }
                    if (progPct != null) {
                        val ring = CircularProgressRingView(activity).apply {
                            compactMode = true; progress = progPct
                            layoutParams = FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER)
                        }
                        voIconBox.addView(ring)
                        val tvStub = TextView(activity)
                        renderedProgressRings[m.id] = Triple(voIconBox, ring, tvStub)
                    } else {
                        voIconBox.addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                            setImageDrawable(FzGlyph("view_once", voTint))
                        })
                    }
                    val voCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    voCol.addView(TextView(activity).apply {
                        text = when {
                            isOpenedVo -> "Opened"
                            m.mediaType == "VIDEO" -> "Video"
                            else -> "Photo"
                        }
                        setTextColor(if (isOpenedVo) (if (isMine) Color.parseColor("#BFDBFE") else colTextSub()) else (if (isMine) Color.WHITE else colTextPrimary()))
                        textSize = 14.2f; setTypeface(null, if (isOpenedVo) Typeface.ITALIC else Typeface.BOLD)
                    })
                    voCol.addView(TextView(activity).apply {
                        text = when {
                            progPct != null -> if (isMine) "Uploading $progPct%..." else "Loading $progPct%..."
                            isOpenedVo -> "Opened • ${formatChatClockTime(m.viewOnceOpenedAtMs)}"
                            isMine -> "Sent as View Once"
                            else -> "Tap to view once"
                        }
                        setTextColor(if (isMine) Color.parseColor("#DBEAFE") else colTextSub())
                        textSize = 10.6f; setPadding(0, dp(2), 0, 0)
                    })
                    voRow.addView(voIconBox); voRow.addView(voCol)
                    mCard.addView(voRow)
                } else if (m.mediaType == "VOICE") {
                    val isThisActive = activeVoiceMsgId == m.id
                    val isThisPlaying = isThisActive && activeVoicePlaying
                    val curProgFrac = if (isThisActive && activeVoiceDurMs > 0) (activeVoicePosMs.toFloat() / activeVoiceDurMs.toFloat()).coerceIn(0f, 1f) else 0f
                    val voiceRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(4), dp(4), dp(6), dp(2))
                    }
                    val btnVoicePlay = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(10) }
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(if (isMine) Color.parseColor("#33FFFFFF") else ACCENT_BLUE)
                        }
                        setOnClickListener {
                            if (multiSelectActive) toggleMessageSelection(m.id)
                            else toggleVoicePlayback(activity, friend.uid, m)
                        }
                    }
                    val ivVoicePlay = ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                        setImageDrawable(FzGlyph(if (isThisPlaying) "pause" else "play", Color.WHITE))
                    }
                    if (progPct != null) {
                        val ring = CircularProgressRingView(activity).apply {
                            compactMode = true; progress = progPct
                            layoutParams = FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER)
                        }
                        btnVoicePlay.addView(ring)
                        val tvStub = TextView(activity)
                        renderedProgressRings[m.id] = Triple(btnVoicePlay, ring, tvStub)
                    } else {
                        btnVoicePlay.addView(ivVoicePlay)
                    }

                    val waveCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    val waveView = VoiceWaveformView(activity).apply {
                        bars = parseWaveformBars(m.voiceWaveform, m.id, 30)
                        progress = curProgFrac
                        playedColor = if (isMine) Color.WHITE else ACCENT_BLUE
                        unplayedColor = if (isMine) Color.parseColor("#66FFFFFF") else Color.parseColor("#5564748B")
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(28))
                        onSeekFraction = { frac ->
                            if (activeVoiceMsgId == m.id) seekVoicePlayback(m.id, frac)
                            else toggleVoicePlayback(activity, friend.uid, m)
                        }
                    }
                    val metaSubRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) }
                    }
                    val tvVoiceDur = TextView(activity).apply {
                        text = if (isThisActive && activeVoicePosMs > 0) "${formatVoiceDurationShort(activeVoicePosMs.toLong())} / ${formatVoiceDurationShort(m.voiceDurationMs)}" else formatVoiceDurationShort(m.voiceDurationMs)
                        setTextColor(if (isMine) Color.parseColor("#DBEAFE") else colTextSub())
                        textSize = 10.4f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    val spdLbl = when {
                        activeVoiceSpeed >= 1.9f -> "2x"
                        activeVoiceSpeed >= 1.4f -> "1.5x"
                        else -> "1x"
                    }
                    val tvVoiceSpeed = TextView(activity).apply {
                        text = spdLbl
                        setTextColor(if (isMine) Color.WHITE else ACCENT_BLUE)
                        textSize = 9.8f; setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(9).toFloat()
                            setColor(if (isMine) Color.parseColor("#33FFFFFF") else Color.parseColor("#1F2563EB"))
                        }
                        setPadding(dp(7), dp(2), dp(7), dp(2))
                        setOnClickListener { cycleVoicePlaybackSpeed() }
                    }
                    metaSubRow.addView(tvVoiceDur); metaSubRow.addView(tvVoiceSpeed)
                    waveCol.addView(waveView); waveCol.addView(metaSubRow)
                    voiceRow.addView(btnVoicePlay); voiceRow.addView(waveCol)
                    mCard.addView(voiceRow)
                    renderedVoiceRows[m.id] = VoiceRowBinding(ivVoicePlay, waveView, tvVoiceDur, tvVoiceSpeed, m.voiceDurationMs, isMine)
                } else if (m.mediaType == "ALBUM") {
                    val albArr = try { JSONArray(m.albumItemsJson.ifBlank { "[]" }) } catch (_: Throwable) { JSONArray() }
                    val nAlb = albArr.length()
                    var albumHasUndownloaded = false
                    for (ai in 0 until nAlb) {
                        val ao = albArr.optJSONObject(ai)
                        val alp = ao?.optString("localPath", "").orEmpty()
                        val au = ao?.optString("url", "").orEmpty()
                        if ((alp.isBlank() || !java.io.File(alp).exists()) && au.startsWith("http")) {
                            albumHasUndownloaded = true; break
                        }
                    }
                    val mosaicHost = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(16).toFloat()) }
                        }
                        clipToOutline = true
                    }
                    val gridCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    }
                    fun makeAlbumCell(idx: Int, cellH: Int, endGap: Int): FrameLayout {
                        val o = albArr.optJSONObject(idx)
                        val lp = o?.optString("localPath", "").orEmpty()
                        val u = o?.optString("url", "").orEmpty()
                        val uriStr = o?.optString("uri", "").orEmpty()
                        val mt = o?.optString("mediaType", "IMAGE").orEmpty()
                        val cellHasLocal = lp.isNotBlank() && java.io.File(lp).exists()
                        val shouldBlurCell = !cellHasLocal && u.startsWith("http")
                        val cell = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(0, cellH, 1f).apply { if (endGap > 0) marginEnd = endGap }
                            setBackgroundColor(Color.parseColor("#111827"))
                            setOnClickListener {
                                if (rowIsSwipingReply || System.currentTimeMillis() < rowSuppressTapUntilMs) return@setOnClickListener
                                if (multiSelectActive) toggleMessageSelection(m.id)
                                else if (shouldBlurCell) downloadAlbumLocallyAsync(activity, friend.uid, m)
                                else openMediaWithTgMenu(m, idx)
                            }
                            setOnLongClickListener {
                                if (rowIsSwipingReply || System.currentTimeMillis() < rowSuppressTapUntilMs || kotlin.math.abs(bubbleStack.translationX) > dp(2)) return@setOnLongClickListener false
                                toggleMessageSelection(m.id); true
                            }
                        }
                        val iv = ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                            scaleType = ImageView.ScaleType.CENTER_CROP
                        }
                        val albThumbF = if (mt == "VIDEO") getCachedVideoThumbFileFast(activity, "${m.id}_$idx") else null
                        val srcA: Any? = when {
                            albThumbF != null -> albThumbF
                            mt == "VIDEO" && cellHasLocal -> null
                            cellHasLocal -> java.io.File(lp)
                            mt == "VIDEO" && u.startsWith("http") -> buildCloudinaryVideoPosterUrl(u).ifBlank { u }
                            u.startsWith("http") -> u
                            uriStr.isNotBlank() -> Uri.parse(uriStr)
                            else -> null
                        }
                        if (srcA != null) {
                            try {
                                val ovSz = if (shouldBlurCell && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) 48 else 360
                                Glide.with(activity).load(srcA).override(ovSz, ovSz).centerCrop().into(iv)
                            } catch (_: Throwable) {}
                        }
                        if (mt == "VIDEO" && cellHasLocal && albThumbF == null) {
                            extractVideoThumbAsync(activity, "${m.id}_$idx", lp) { tf ->
                                if (dlg.isShowing) {
                                    try { Glide.with(activity).load(tf).override(360, 360).centerCrop().into(iv) } catch (_: Throwable) {}
                                }
                            }
                        }
                        applyTelegramBlurIfUndownloaded(iv, shouldBlurCell)
                        cell.addView(iv)
                        if (mt == "VIDEO") {
                            cell.addView(FrameLayout(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER)
                                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#99000000")) }
                                addView(ImageView(activity).apply {
                                    layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                                    setImageDrawable(FzGlyph("play", Color.WHITE))
                                })
                            })
                        }
                        return cell
                    }
                    val gGap = (1.5f * d).toInt().coerceAtLeast(1)
                    when {
                        nAlb == 2 -> {
                            val r1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                            r1.addView(makeAlbumCell(0, dp(178), gGap))
                            r1.addView(makeAlbumCell(1, dp(178), 0))
                            gridCol.addView(r1)
                        }
                        nAlb == 3 -> {
                            val r1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = gGap } }
                            r1.addView(makeAlbumCell(0, dp(152), 0))
                            val r2 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                            r2.addView(makeAlbumCell(1, dp(112), gGap))
                            r2.addView(makeAlbumCell(2, dp(112), 0))
                            gridCol.addView(r1); gridCol.addView(r2)
                        }
                        nAlb == 4 -> {
                            val r1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = gGap } }
                            r1.addView(makeAlbumCell(0, dp(124), gGap)); r1.addView(makeAlbumCell(1, dp(124), 0))
                            val r2 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                            r2.addView(makeAlbumCell(2, dp(124), gGap)); r2.addView(makeAlbumCell(3, dp(124), 0))
                            gridCol.addView(r1); gridCol.addView(r2)
                        }
                        nAlb >= 5 -> {
                            val r1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = gGap } }
                            r1.addView(makeAlbumCell(0, dp(130), gGap)); r1.addView(makeAlbumCell(1, dp(130), 0))
                            val r2 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                            r2.addView(makeAlbumCell(2, dp(96), gGap)); r2.addView(makeAlbumCell(3, dp(96), gGap))
                            val cell5 = makeAlbumCell(4, dp(96), 0)
                            if (nAlb > 5) {
                                cell5.addView(TextView(activity).apply {
                                    text = "+${nAlb - 5}"
                                    setTextColor(Color.WHITE); textSize = 19f; setTypeface(null, Typeface.BOLD)
                                    gravity = Gravity.CENTER
                                    setBackgroundColor(Color.parseColor("#99060A14"))
                                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                                })
                            }
                            r2.addView(cell5)
                            gridCol.addView(r1); gridCol.addView(r2)
                        }
                    }
                    mosaicHost.addView(gridCol)
                    attachCornerTransferBadge(mosaicHost, needsDownload = albumHasUndownloaded) {
                        downloadAlbumLocallyAsync(activity, friend.uid, m)
                    }
                    if (!errMsg.isNullOrBlank()) {
                        mosaicHost.addView(TextView(activity).apply {
                            text = "Failed: $errMsg"; setTextColor(Color.WHITE); textSize = 10.6f; gravity = Gravity.CENTER
                            setBackgroundColor(Color.parseColor("#BB991B1B")); setPadding(dp(8), dp(6), dp(8), dp(6))
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
                        })
                    } else if (isBorderlessVisual) {
                        attachFloatingMediaTimePill(mosaicHost)
                    }
                    mCard.addView(mosaicHost)
                } else if (m.mediaType == "IMAGE" || m.mediaType == "VIDEO") {
                    val needsDl = !hasLocal && m.mediaUrl.startsWith("http")
                    val initThumbH = computedMediaBox?.second ?: dp(248)
                    val thumbBox = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, initThumbH)
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(16).toFloat()) }
                        }
                        clipToOutline = true
                        setBackgroundColor(Color.parseColor("#0B1120"))
                        setOnClickListener {
                            if (rowIsSwipingReply || System.currentTimeMillis() < rowSuppressTapUntilMs) return@setOnClickListener
                            if (multiSelectActive) toggleMessageSelection(m.id)
                            else if (needsDl) downloadMediaMessageLocallyAsync(activity, friend.uid, m, silent = false)
                            else openMediaWithTgMenu(m, -1)
                        }
                        setOnLongClickListener {
                            if (rowIsSwipingReply || System.currentTimeMillis() < rowSuppressTapUntilMs || kotlin.math.abs(bubbleStack.translationX) > dp(2)) return@setOnLongClickListener false
                            toggleMessageSelection(m.id); true
                        }
                    }
                    var boxDimsSettled = computedMediaBox != null
                    val ivThumb = object : ImageView(activity) {
                        override fun setImageDrawable(drawable: Drawable?) {
                            super.setImageDrawable(drawable)
                            if (boxDimsSettled) return
                            val rw = drawable?.intrinsicWidth ?: 0
                            val rh = drawable?.intrinsicHeight ?: 0
                            if (rw > 0 && rh > 0) {
                                boxDimsSettled = true
                                if (!mediaDimCache.containsKey(m.id)) {
                                    mediaDimCache[m.id] = rw to rh
                                    if (m.mediaUrl.startsWith("http")) mediaDimCache[m.mediaUrl] = rw to rh
                                }
                                val (newW, newH) = computeTelegramMediaBoxSize(rw, rh, hasCaptionOrHeader)
                                post {
                                    val cLp = mCard.layoutParams
                                    if (cLp != null && kotlin.math.abs(cLp.width - newW) > dp(3)) {
                                        cLp.width = newW
                                        mCard.layoutParams = cLp
                                    }
                                    val tLp = thumbBox.layoutParams
                                    if (tLp != null && kotlin.math.abs(tLp.height - newH) > dp(3)) {
                                        tLp.height = newH
                                        thumbBox.layoutParams = tLp
                                    }
                                }
                            }
                        }
                    }.apply {
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        scaleType = ImageView.ScaleType.CENTER_CROP
                    }
                    if (m.mediaType == "IMAGE" && hasLocal && !boxDimsSettled) {
                        resolveLocalImageDimsAsync(m.id, m.mediaLocalPath, m.mediaUrl) { (iw, ih) ->
                            if (dlg.isShowing && iw > 0 && ih > 0) {
                                boxDimsSettled = true
                                val (newW, newH) = computeTelegramMediaBoxSize(iw, ih, hasCaptionOrHeader)
                                val cLp = mCard.layoutParams
                                if (cLp != null && kotlin.math.abs(cLp.width - newW) > dp(3)) {
                                    cLp.width = newW
                                    mCard.layoutParams = cLp
                                }
                                val tLp = thumbBox.layoutParams
                                if (tLp != null && kotlin.math.abs(tLp.height - newH) > dp(3)) {
                                    tLp.height = newH
                                    thumbBox.layoutParams = tLp
                                }
                            }
                        }
                    }
                    val cachedVidThumb = if (m.mediaType == "VIDEO") getCachedVideoThumbFileFast(activity, m.id) else null
                    val srcAny: Any? = when {
                        m.mediaType == "VIDEO" && cachedVidThumb != null -> cachedVidThumb
                        m.mediaType == "VIDEO" && hasLocal -> null
                        hasLocal -> java.io.File(m.mediaLocalPath)
                        m.mediaType == "VIDEO" && m.mediaUrl.startsWith("http") ->
                            buildCloudinaryVideoPosterUrl(m.mediaUrl).ifBlank { m.mediaUrl }
                        m.mediaUrl.startsWith("http") -> m.mediaUrl
                        else -> null
                    }
                    if (srcAny != null) {
                        try {
                            if (needsDl && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                                Glide.with(activity).load(srcAny).override(96, 128).centerCrop().into(ivThumb)
                            } else if (m.mediaType == "IMAGE") {
                                Glide.with(activity).load(srcAny).override(900, 1280).centerCrop().into(ivThumb)
                            } else {
                                Glide.with(activity).load(srcAny).override(720, 1280).centerCrop().into(ivThumb)
                            }
                        } catch (_: Throwable) {}
                    }
                    if (m.mediaType == "VIDEO" && hasLocal && cachedVidThumb == null) {
                        extractVideoThumbAsync(activity, m.id, m.mediaLocalPath) { thumbF ->
                            if (dlg.isShowing) {
                                try { Glide.with(activity).load(thumbF).override(720, 1280).centerCrop().into(ivThumb) } catch (_: Throwable) {}
                            }
                        }
                    }
                    applyTelegramBlurIfUndownloaded(ivThumb, needsDl)
                    thumbBox.addView(ivThumb)

                    if (m.mediaType == "VIDEO") {
                        // Top-left frosted badge: Video Icon + Size (MB) when downloaded
                        if (progPct == null && !needsDl) {
                            thumbBox.addView(FrameLayout(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER)
                                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#AA000000")) }
                                addView(ImageView(activity).apply {
                                    layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                                    setImageDrawable(FzGlyph("play", Color.WHITE))
                                })
                            })
                            val sizeTxt = formatMediaSizeShort(m.mediaSizeBytes)
                            val topVidPill = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                                background = GradientDrawable().apply {
                                    cornerRadius = dp(10).toFloat()
                                    setColor(Color.parseColor("#990A101D"))
                                    setStroke(dp(1), Color.parseColor("#33FFFFFF"))
                                }
                                setPadding(dp(7), dp(3), dp(8), dp(3))
                                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                                    topMargin = dp(8); marginStart = dp(8)
                                }
                                addView(ImageView(activity).apply {
                                    layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { if (sizeTxt.isNotBlank()) marginEnd = dp(5) }
                                    setImageDrawable(FzGlyph("video_cam", Color.WHITE))
                                })
                                if (sizeTxt.isNotBlank()) {
                                    addView(TextView(activity).apply {
                                        text = sizeTxt
                                        setTextColor(Color.WHITE); textSize = 9.8f; setTypeface(null, Typeface.BOLD)
                                    })
                                }
                            }
                            thumbBox.addView(topVidPill)
                        }

                        // Bottom-left frosted Duration pill (e.g. 0:14) + async real video aspect ratio sync!
                        val initDurStr = formatVideoDurationShort(localVidMeta?.durationMs ?: 0L)
                        val tvVidDur = TextView(activity).apply {
                            text = initDurStr
                            visibility = if (initDurStr.isNotBlank()) View.VISIBLE else View.GONE
                            setTextColor(Color.WHITE); textSize = 9.8f; setTypeface(null, Typeface.BOLD)
                            background = GradientDrawable().apply {
                                cornerRadius = dp(8).toFloat()
                                setColor(Color.parseColor("#990A101D"))
                                setStroke(dp(1), Color.parseColor("#2EFFFFFF"))
                            }
                            setPadding(dp(7), dp(3), dp(7), dp(3))
                            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply {
                                bottomMargin = dp(8); marginStart = dp(8)
                            }
                        }
                        thumbBox.addView(tvVidDur)

                        if (localVidMeta == null || localVidMeta.width <= 0 || localVidMeta.durationMs <= 0L) {
                            resolveVideoMetaAsync(m.id, if (hasLocal) m.mediaLocalPath else "", m.mediaUrl) { vm ->
                                if (vm.durationMs > 0L) {
                                    tvVidDur.text = formatVideoDurationShort(vm.durationMs)
                                    tvVidDur.visibility = View.VISIBLE
                                }
                                if (vm.width > 0 && vm.height > 0) {
                                    mediaDimCache[m.id] = vm.width to vm.height
                                    if (m.mediaUrl.startsWith("http")) mediaDimCache[m.mediaUrl] = vm.width to vm.height
                                    val (newW, newH) = computeTelegramMediaBoxSize(vm.width, vm.height, hasCaptionOrHeader)
                                    thumbBox.post {
                                        val cLp = mCard.layoutParams
                                        if (cLp != null && cLp.width != newW) {
                                            cLp.width = newW
                                            mCard.layoutParams = cLp
                                        }
                                        val tLp = thumbBox.layoutParams
                                        if (tLp != null && tLp.height != newH) {
                                            tLp.height = newH
                                            thumbBox.layoutParams = tLp
                                        }
                                    }
                                }
                            }
                        }
                    }
                    attachCornerTransferBadge(thumbBox, needsDownload = needsDl) {
                        downloadMediaMessageLocallyAsync(activity, friend.uid, m, silent = false)
                    }
                    if (!errMsg.isNullOrBlank()) {
                        thumbBox.addView(TextView(activity).apply {
                            text = "Failed: $errMsg"
                            setTextColor(Color.WHITE); textSize = 10.6f; gravity = Gravity.CENTER
                            setBackgroundColor(Color.parseColor("#BB991B1B"))
                            setPadding(dp(8), dp(6), dp(8), dp(6))
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
                        })
                    } else if (isBorderlessVisual) {
                        attachFloatingMediaTimePill(thumbBox)
                    }
                    mCard.addView(thumbBox)
                } else {
                    val isPdf = m.mediaType == "PDF"
                    val needsDocDl = !hasLocal && m.mediaUrl.startsWith("http")
                    val docRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(14).toFloat()
                            setColor(if (isMine) Color.parseColor("#2B0A1633") else colIconPillBg())
                        }
                        setPadding(dp(10), dp(10), dp(10), dp(10))
                        setOnClickListener {
                            if (rowIsSwipingReply || System.currentTimeMillis() < rowSuppressTapUntilMs) return@setOnClickListener
                            if (multiSelectActive) toggleMessageSelection(m.id)
                            else if (progPct != null && isMine) {
                                cancelMediaTransferNow(activity, friend.uid, m.id)
                                Toast.makeText(activity, "Upload cancelled", Toast.LENGTH_SHORT).show()
                            } else openChatMediaViewer(activity, friend.uid, m)
                        }
                        setOnLongClickListener {
                            if (rowIsSwipingReply || System.currentTimeMillis() < rowSuppressTapUntilMs || kotlin.math.abs(bubbleStack.translationX) > dp(2)) return@setOnLongClickListener false
                            toggleMessageSelection(m.id); true
                        }
                    }
                    val docIconCol = if (isPdf) Color.parseColor("#EF4444") else ACCENT_SKY
                    val dCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    dCol.addView(TextView(activity).apply {
                        text = m.mediaFileName.ifBlank { if (isPdf) "Document.pdf" else "Attachment" }
                        setTextColor(if (isMine) Color.WHITE else colTextPrimary())
                        textSize = 13.4f; setTypeface(null, Typeface.BOLD)
                        maxLines = 2; ellipsize = TextUtils.TruncateAt.END
                    })
                    val statusSub = when {
                        progPct != null -> if (isMine) "Uploading $progPct%..." else "Downloading $progPct%..."
                        !errMsg.isNullOrBlank() -> "Failed • $errMsg"
                        needsDocDl -> "${formatMediaSizeShort(m.mediaSizeBytes).ifBlank { if (isPdf) "PDF" else "File" }} • Tap to download"
                        isPdf -> "${formatMediaSizeShort(m.mediaSizeBytes).ifBlank { "PDF" }} • Tap to open in PDF Reader"
                        else -> "${formatMediaSizeShort(m.mediaSizeBytes).ifBlank { "File" }} • Tap to open"
                    }
                    val tvDocSub = TextView(activity).apply {
                        text = statusSub
                        setTextColor(if (isMine) Color.parseColor("#DBEAFE") else colTextSub())
                        textSize = 10.6f; setPadding(0, dp(2), 0, 0)
                    }
                    dCol.addView(tvDocSub)
                    var docLinearFill: View? = null
                    if (progPct != null) {
                        val barTrack = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(4)).apply {
                                topMargin = dp(6)
                            }
                            background = GradientDrawable().apply {
                                cornerRadius = dp(2).toFloat()
                                setColor(if (isMine) Color.parseColor("#33FFFFFF") else Color.parseColor("#2464748B"))
                            }
                        }
                        val fillV = View(activity).apply {
                            tag = "doc_prog_fill"
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                            background = GradientDrawable(
                                GradientDrawable.Orientation.LEFT_RIGHT,
                                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#818CF8"))
                            ).apply { cornerRadius = dp(2).toFloat() }
                            pivotX = 0f
                            scaleX = (progPct.coerceIn(4, 100) / 100f)
                        }
                        barTrack.addView(fillV)
                        dCol.addView(barTrack)
                        docLinearFill = fillV
                    }

                    val sideBox = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(10) }
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(if (progPct != null) Color.TRANSPARENT else docIconCol)
                        }
                    }
                    if (progPct != null) {
                        val ring = CircularProgressRingView(activity).apply {
                            compactMode = true
                            showCancelCross = true
                            progress = progPct
                            layoutParams = FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER)
                        }
                        sideBox.addView(ring)
                        sideBox.setOnClickListener {
                            cancelMediaTransferNow(activity, friend.uid, m.id)
                            Toast.makeText(activity, "Cancelled", Toast.LENGTH_SHORT).show()
                        }
                        if (docLinearFill != null) sideBox.tag = docLinearFill
                        renderedProgressRings[m.id] = Triple(sideBox, ring, tvDocSub)
                    } else {
                        sideBox.addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                            setImageDrawable(FzGlyph(if (needsDocDl) "download_arrow" else "file_doc", Color.WHITE))
                        })
                    }
                    docRow.addView(sideBox)
                    docRow.addView(dCol)
                    mCard.addView(docRow)
                }

                if (m.text.isNotBlank() && !m.isViewOnce) {
                    val capPadH = if (isVisualMedia) dp(11) else dp(6)
                    mCard.addView(TextView(activity).apply {
                        text = buildRichChatTextWithCustomEmojis(activity, m.text, dp(24), if (isMine) Color.parseColor("#FEF08A") else ACCENT_BLUE, liftPx = dp(2), onDarkBg = isMine || !isLight)
                        typeface = activeChatTypeface
                        setTextColor(if (isMine) Color.WHITE else colTextPrimary())
                        textSize = 13.8f; setLineSpacing(dp(2).toFloat(), 1.14f)
                        applyZeroCutTextLayout(this, (mCardW - capPadH * 2).coerceAtLeast(dp(120)))
                        setPadding(capPadH, dp(7), capPadH, dp(3))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    })
                }
                if (!isBorderlessVisual || !errMsg.isNullOrBlank()) {
                    val footPadH = if (isVisualMedia) dp(10) else dp(4)
                    val mFoot = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END or Gravity.CENTER_VERTICAL
                        setPadding(footPadH, dp(4), footPadH, 0)
                    }
                    mFoot.addView(TextView(activity).apply {
                        text = formatChatClockTime(m.tsMs)
                        setTextColor(if (isMine) colMetaMine() else colMetaPeer()); textSize = 9.6f
                    })
                    if (isMine) {
                        val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = true)
                        val ivStat = ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginStart = dp(4) }
                            setImageDrawable(FzGlyph(icKind, icCol))
                        }
                        renderedStatusIcons[m.id] = ivStat to true
                        mFoot.addView(ivStat)
                    }
                    mCard.addView(mFoot)
                }
                bubbleStack.addView(mCard)
            } else if (m.roomInviteCode.isNotBlank()) {
                // LIVE ROOM INVITE CARD INSIDE CHAT WITH 1-TAP JOIN BUTTON!
                val rCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        if (isLight) intArrayOf(Color.WHITE, Color.parseColor("#F0FDF4"))
                        else intArrayOf(Color.parseColor("#132524"), Color.parseColor("#101724"))
                    ).apply {
                        cornerRadius = dp(20).toFloat()
                        setStroke(dp(1), Color.parseColor(if (isLight) "#5510B981" else "#551ED760"))
                    }
                    elevation = dp(if (isLight) 4 else 2).toFloat()
                    setPadding(dp(13), dp(12), dp(13), dp(11))
                    layoutParams = LinearLayout.LayoutParams(songCardTargetW, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                wireBubbleTapAndLongPress(rCard)
                addForwardedBadgeIfAny(rCard, onBlueBg = false)
                addQuotedReplyStripIfAny(rCard, onBlueBg = false)

                val topBadge = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(7)
                    }
                }
                topBadge.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(6) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(GREEN) }
                })
                topBadge.addView(TextView(activity).apply {
                    text = "LIVE MUSIC ROOM INVITE"
                    setTextColor(GREEN); textSize = 9.6f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                topBadge.addView(TextView(activity).apply {
                    text = m.roomInviteCode
                    setTextColor(if (isLight) Color.parseColor("#065F46") else Color.parseColor("#A7F3D0"))
                    textSize = 10f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(if (isLight) Color.parseColor("#DCFCE7") else Color.parseColor("#241ED760"))
                    }
                    setPadding(dp(7), dp(2), dp(7), dp(2))
                })
                rCard.addView(topBadge)

                rCard.addView(TextView(activity).apply {
                    text = m.roomInviteName.ifBlank { "Music Room ${m.roomInviteCode}" }
                    setTextColor(colTextPrimary()); textSize = 15.2f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                rCard.addView(TextView(activity).apply {
                    text = if (isMine) "You invited ${friend.name} to listen together" else "${friend.name} invited you to listen in live sync"
                    setTextColor(colTextSub()); textSize = 11.4f
                    setPadding(0, dp(2), 0, dp(10))
                })

                val btnJoinRoomCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor("#10B981"), Color.parseColor("#059669"))
                    ).apply { cornerRadius = dp(14).toFloat() }
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(7) }
                        setImageDrawable(FzGlyph("headphones", Color.WHITE))
                    })
                    addView(TextView(activity).apply {
                        text = "Join Live Room"
                        setTextColor(Color.WHITE); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                    })
                    setOnClickListener {
                        if (multiSelectActive) { toggleMessageSelection(m.id); return@setOnClickListener }
                        val codeToJoin = m.roomInviteCode
                        Toast.makeText(activity, "Joining room $codeToJoin...", Toast.LENGTH_SHORT).show()
                        if (onJoinRoomCode != null) {
                            dlg.dismiss()
                            onJoinRoomCode(codeToJoin)
                        } else {
                            NovaLiveHub.joinRoomByInviteInput(activity, codeToJoin) { ok, msgRes ->
                                Toast.makeText(activity, msgRes, Toast.LENGTH_LONG).show()
                                if (ok) dlg.dismiss()
                            }
                        }
                    }
                }
                springTap(btnJoinRoomCard, 0.94f)
                rCard.addView(btnJoinRoomCard)

                val rFoot = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END or Gravity.CENTER_VERTICAL
                    setPadding(dp(2), dp(7), dp(2), 0)
                }
                rFoot.addView(TextView(activity).apply {
                    text = formatChatClockTime(m.tsMs); setTextColor(colTextSub()); textSize = 9.8f
                })
                if (isMine) {
                    val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = false)
                    val ivStat = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginStart = dp(4) }
                        setImageDrawable(FzGlyph(icKind, icCol))
                    }
                    renderedStatusIcons[m.id] = ivStat to false
                    rFoot.addView(ivStat)
                }
                rCard.addView(rFoot)
                bubbleStack.addView(rCard)
            } else if (NovaIgBridge.igProcessingMsgIds.contains(m.id) || m.mediaType == "IG_PROCESSING") {
                val igRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(Color.parseColor("#7A1E293B"), Color.parseColor("#66281838"))
                    ).apply {
                        cornerRadius = dp(20).toFloat()
                        setStroke(dp(1), Color.parseColor("#66FFFFFF"))
                    }
                    setPadding(dp(12), dp(10), dp(15), dp(10))
                }
                igRow.addView(NovaIgBridge.IgProcessingBadgeView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(10) }
                })
                val igCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                igCol.addView(TextView(activity).apply {
                    text = "Fetching Instagram..."
                    setTextColor(Color.WHITE); textSize = 13.2f; setTypeface(null, Typeface.BOLD)
                })
                igCol.addView(TextView(activity).apply {
                    text = "Loading HD Reel / Photo"
                    setTextColor(Color.parseColor("#FBCFE8")); textSize = 10.6f
                })
                igRow.addView(igCol)
                bubbleStack.addView(igRow)
            } else {
                val pureEmojiTokens = if (m.replyToPreview.isBlank()) extractPureShortEmojiTokens(m.text) else emptyList()
                val pureEmojiCount = pureEmojiTokens.size
                // Telegram-style borderless multi-emoji (1..9 pure emojis without bubble background!)
                val isJumboEmoji = pureEmojiCount in 1..9

                if (isJumboEmoji) {
                    val jumboWrap = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = if (isMine) Gravity.END else Gravity.START
                        clipChildren = false; clipToPadding = false
                        setPadding(dp(4), dp(2), dp(4), dp(2))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    }
                    wireBubbleTapAndLongPress(jumboWrap)

                    val tgsSizeDp = when (pureEmojiCount) { 1 -> 114; 2 -> 64; 3 -> 52; else -> 44 }
                    val txtSizeSp = when (pureEmojiCount) {
                        1 -> 48f
                        2 -> 38f
                        3 -> 33f
                        4, 5, 6 -> 27f
                        else -> 23f
                    }
                    val maxPerRow = when {
                        pureEmojiCount <= 4 -> pureEmojiCount
                        pureEmojiCount <= 6 -> 3
                        else -> 4
                    }
                    val allowLottie = pureEmojiCount == 1
                    val iosEmojiTf = getIosEmojiTypeface(activity) ?: Typeface.DEFAULT

                    var chunkStart = 0
                    while (chunkStart < pureEmojiCount) {
                        val chunkEnd = (chunkStart + maxPerRow).coerceAtMost(pureEmojiCount)
                        val emojiRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            clipChildren = false; clipToPadding = false
                            setPadding(dp(2), dp(2), dp(2), dp(3))
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        }
                        for (eIdx in chunkStart until chunkEnd) {
                            val eTok = pureEmojiTokens[eIdx]
                            val tgsFile = if (allowLottie) resolveTgsFileForEmoji(activity, eTok) else null
                            val gapEnd = if (eIdx < chunkEnd - 1) dp(4) else 0
                            if (tgsFile != null) {
                                val lottieEmoji = LottieAnimationView(activity).apply {
                                    layoutParams = LinearLayout.LayoutParams(dp(tgsSizeDp), dp(tgsSizeDp)).apply { marginEnd = gapEnd }
                                }
                                loadTgsIntoLottieView(lottieEmoji, tgsFile, loop = false, autoPlay = true)
                                wireBubbleTapAndLongPress(lottieEmoji) {
                                    lottieEmoji.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                    lottieEmoji.progress = 0f
                                    lottieEmoji.playAnimation()
                                    lottieEmoji.animate().scaleX(1.12f).scaleY(1.12f).setDuration(90L).withEndAction {
                                        lottieEmoji.animate().scaleX(1f).scaleY(1f).setDuration(140L).setInterpolator(OvershootInterpolator(1.6f)).start()
                                    }.start()
                                }
                                emojiRow.addView(lottieEmoji)
                            } else {
                                emojiRow.addView(TextView(activity).apply {
                                    text = eTok
                                    typeface = iosEmojiTf
                                    setTextColor(colTextPrimary())
                                    textSize = txtSizeSp
                                    includeFontPadding = true
                                    setPadding(dp(2), dp(1), dp(2), dp(1))
                                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = gapEnd }
                                })
                            }
                        }
                        jumboWrap.addView(emojiRow)
                        chunkStart = chunkEnd
                    }
                    val metaPill = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(if (isLight) Color.parseColor("#D8FFFFFF") else Color.parseColor("#B8162033"))
                            setStroke(dp(1), if (isLight) Color.parseColor("#140F172A") else Color.parseColor("#1FFFFFFF"))
                        }
                        setPadding(dp(7), dp(2), dp(7), dp(2))
                    }
                    metaPill.addView(TextView(activity).apply {
                        text = formatChatClockTime(m.tsMs)
                        setTextColor(colTextSub()); textSize = 9.6f
                    })
                    if (isMine) {
                        val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = false)
                        val ivStat = ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginStart = dp(4) }
                            setImageDrawable(FzGlyph(icKind, icCol))
                        }
                        renderedStatusIcons[m.id] = ivStat to false
                        metaPill.addView(ivStat)
                    }
                    jumboWrap.addView(metaPill)
                    bubbleStack.addView(jumboWrap)
                } else {
                    val rBig = dp(18).toFloat()
                    val rJoin = dp(6).toFloat()
                    val rTail = dp(5).toFloat()
                    val radii = if (isMine) {
                        val tr = if (sameSenderAsPrev) rJoin else rBig
                        val br = if (sameSenderAsNext) rJoin else rTail
                        floatArrayOf(rBig, rBig, tr, tr, br, br, rBig, rBig)
                    } else {
                        val tl = if (sameSenderAsPrev) rJoin else rBig
                        val bl = if (sameSenderAsNext) rJoin else rTail
                        floatArrayOf(tl, tl, rBig, rBig, rBig, rBig, bl, bl)
                    }
                    val styleIdNow = activeChatBubbleCfg.styleId
                    val customColNow = if (isMine) activeChatBubbleCfg.customMineColor else activeChatBubbleCfg.customPeerColor
                    val bubPal = resolveBubbleStylePalette(styleIdNow, isMine, isLight, customColNow)
                    val bubbleBg: Drawable = if (styleIdNow == "DEFAULT" && customColNow == 0) {
                        if (isMine) {
                            GradientDrawable(
                                GradientDrawable.Orientation.TL_BR,
                                if (isLight) intArrayOf(Color.parseColor("#3B82F6"), Color.parseColor("#2563EB"))
                                else intArrayOf(Color.parseColor("#3B5BDB"), Color.parseColor("#2563EB"))
                            ).apply { cornerRadii = radii }
                        } else {
                            GradientDrawable().apply {
                                cornerRadii = radii
                                setColor(if (isLight) Color.WHITE else Color.parseColor("#151C2A"))
                                setStroke(dp(1), if (isLight) Color.parseColor("#120F172A") else Color.parseColor("#1EFFFFFF"))
                            }
                        }
                    } else {
                        NovaChatBubbleDrawable(activity, styleIdNow, isMine, isLight, sameSenderAsPrev, sameSenderAsNext, customColNow)
                    }
                    val bubbleTextCol = bubPal.textColor
                    val mentionCol = bubPal.mentionColor
                    val onDarkBubble = bubPal.onDarkBg

                    val hasReactionsNow = m.reactionsJson.length > 2
                    val bubble = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = bubbleBg
                        elevation = 0f
                        if (m.replyToPreview.isNotBlank()) minimumWidth = dp(132)
                        else if (hasReactionsNow) minimumWidth = dp(148)
                        setPadding(
                            dp(12 + bubPal.extraHorizPadDp),
                            dp(6 + bubPal.extraTopPadDp),
                            dp(11 + bubPal.extraHorizPadDp),
                            dp(6 + bubPal.extraBottomPadDp)
                        )
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    }
                    wireBubbleTapAndLongPress(bubble)

                    fun buildMetaChip(): LinearLayout {
                        val metaCol = bubPal.metaColor
                        val mr = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        }
                        val timeStr = buildString {
                            if (m.editedAtMs > 0L) append("edited ")
                            append(formatChatClockTime(m.tsMs))
                        }
                        mr.addView(TextView(activity).apply {
                            text = timeStr; setTextColor(metaCol); textSize = 9.8f
                        })
                        if (isMine) {
                            val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = onDarkBubble)
                            val ivStat = ImageView(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginStart = dp(4) }
                                setImageDrawable(FzGlyph(icKind, icCol))
                            }
                            renderedStatusIcons[m.id] = ivStat to onDarkBubble
                            mr.addView(ivStat)
                        }
                        return mr
                    }

                    bubble.clipChildren = false
                    bubble.clipToPadding = false
                    addForwardedBadgeIfAny(bubble, onBlueBg = isMine && onDarkBubble)
                    addQuotedReplyStripIfAny(bubble, onBlueBg = onDarkBubble)
                    val useMdNow = m.useMarkdown
                    val hasRichBlocksNow = useMdNow && hasRichBlockSyntaxFast(m.text)
                    val hasUrlInBody = m.text.contains("http", ignoreCase = true) || m.text.contains("www.", ignoreCase = true)

                    val preformattedNormalBody: CharSequence? = if (!hasRichBlocksNow && m.text.isNotBlank()) {
                        buildRichChatTextWithCustomEmojis(
                            ctx = activity,
                            raw = m.text,
                            emojiPx = dp(25),
                            mentionColor = mentionCol,
                            liftPx = dp(1),
                            searchHighlightQuery = activeSearchQueryText,
                            onDarkBg = onDarkBubble,
                            enableMarkdown = useMdNow
                        )
                    } else null

                    val probeTvForWidth: TextView? = if (preformattedNormalBody != null) {
                        TextView(activity).apply {
                            typeface = activeChatTypeface
                            textSize = activeChatFontSizeSp
                        }
                    } else null

                    val metaReservePx = dp(if (m.editedAtMs > 0L) 108 else if (isMine) 78 else 64)
                    val maxInlineTextW = (bubbleTextMaxW - metaReservePx - dp(10)).coerceAtLeast(dp(96))
                    val measuredInlinePair = if (preformattedNormalBody != null && probeTvForWidth != null) {
                        measureExactSpannedWidthAndLines(probeTvForWidth, preformattedNormalBody, maxInlineTextW)
                    } else (0 to 1)
                    val measuredNormalW = measuredInlinePair.first
                    val measuredInlineLines = measuredInlinePair.second
                    val isShortSingleLine = !hasReactionsNow &&
                        !useMdNow &&
                        !hasRichBlocksNow &&
                        m.replyToPreview.isBlank() &&
                        !hasUrlInBody &&
                        !m.isForwarded &&
                        preformattedNormalBody != null &&
                        !m.text.contains('\n') &&
                        measuredInlineLines == 1 &&
                        measuredNormalW <= maxInlineTextW

                    if (isShortSingleLine && preformattedNormalBody != null) {
                        val inlineRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.BOTTOM
                            clipChildren = false; clipToPadding = false
                        }
                        val shortTv = TextView(activity).apply {
                            text = preformattedNormalBody
                            typeface = activeChatTypeface
                            setTextColor(bubbleTextCol); textSize = activeChatFontSizeSp
                            highlightColor = if (isMine) Color.parseColor("#88FDE047") else Color.parseColor("#553B82F6")
                            applyZeroCutTextLayout(this, maxInlineTextW)
                            minWidth = measuredNormalW.coerceAtMost(maxInlineTextW)
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                marginEnd = dp(6)
                            }
                        }
                        renderedSelectableTvs[m.id] = shortTv to m
                        renderedMessageTextViews.getOrPut(m.id) { ArrayList() }.add(shortTv)
                        inlineRow.addView(shortTv)
                        inlineRow.addView(buildMetaChip().apply { setPadding(0, 0, 0, dp(1)) })
                        bubble.addView(inlineRow)
                    } else if (hasRichBlocksNow) {
                        // AI-GRADE FRIEND CHAT RICH RENDERER: Full-width rich bubble (ZERO narrow squishing!) + Code + Math + Tables
                        val richMaxW = (activity.resources.displayMetrics.widthPixels * 0.80f).toInt().coerceIn(dp(260), dp(340))
                        bubble.layoutParams = LinearLayout.LayoutParams(richMaxW, ViewGroup.LayoutParams.WRAP_CONTENT)
                        val innerRichW = (richMaxW - dp(24)).coerceAtLeast(dp(220))
                        val srcLines = m.text.split("\n")
                        val textAcc = StringBuilder()

                        fun flushTextAcc() {
                            val t = textAcc.toString().trim()
                            textAcc.setLength(0)
                            if (t.isBlank()) return
                            val tvPart = TextView(activity).apply {
                                text = buildRichChatTextWithCustomEmojis(activity, t, dp(25), mentionCol, liftPx = dp(1), searchHighlightQuery = activeSearchQueryText, onDarkBg = onDarkBubble, enableMarkdown = true)
                                typeface = activeChatTypeface
                                setTextColor(bubbleTextCol)
                                textSize = (activeChatFontSizeSp - 0.4f).coerceAtLeast(1f)
                                setLineSpacing(dp(3).toFloat(), 1.14f)
                                linksClickable = false
                                applyZeroCutTextLayout(this, innerRichW)
                                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                    bottomMargin = dp(5)
                                }
                            }
                            tvPart.highlightColor = if (isMine) Color.parseColor("#88FDE047") else Color.parseColor("#553B82F6")
                            if (!renderedSelectableTvs.containsKey(m.id)) renderedSelectableTvs[m.id] = tvPart to m
                            renderedMessageTextViews.getOrPut(m.id) { ArrayList() }.add(tvPart)
                            bubble.addView(tvPart)
                        }

                        var li = 0
                        while (li < srcLines.size) {
                            val lineRaw = srcLines[li]
                            val tr = lineRaw.trim()

                            // A) Fenced Code Block: ```lang ... ```
                            if (tr.startsWith("```")) {
                                flushTextAcc()
                                val langTag = tr.removePrefix("```").trim().ifBlank { "CODE" }.uppercase(Locale.ENGLISH)
                                val codeSb = StringBuilder()
                                li++
                                while (li < srcLines.size && !srcLines[li].trim().startsWith("```")) {
                                    if (codeSb.isNotEmpty()) codeSb.append("\n")
                                    codeSb.append(srcLines[li])
                                    li++
                                }
                                if (li < srcLines.size) li++
                                val codeBody = codeSb.toString().trimEnd()
                                if (codeBody.isNotBlank()) {
                                    val codeCard = LinearLayout(activity).apply {
                                        orientation = LinearLayout.VERTICAL
                                        background = GradientDrawable().apply {
                                            cornerRadius = dp(13).toFloat()
                                            setColor(Color.parseColor("#0B101D"))
                                            setStroke(dp(1), Color.parseColor(if (isMine) "#5593C5FD" else "#3338BDF8"))
                                        }
                                        setPadding(dp(10), dp(8), dp(10), dp(10))
                                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                            topMargin = dp(4); bottomMargin = dp(6)
                                        }
                                    }
                                    val cHead = LinearLayout(activity).apply {
                                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
                                    }
                                    cHead.addView(TextView(activity).apply {
                                        text = langTag; setTextColor(Color.parseColor("#7DD3FC")); textSize = 9.6f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                                        background = GradientDrawable().apply { cornerRadius = dp(7).toFloat(); setColor(Color.parseColor("#2438BDF8")) }
                                        setPadding(dp(7), dp(2), dp(7), dp(2))
                                    })
                                    cHead.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                                    val btnCopyCode = TextView(activity).apply {
                                        text = "Copy"; setTextColor(Color.parseColor("#E2E8F0")); textSize = 10f; setTypeface(null, Typeface.BOLD)
                                        background = GradientDrawable().apply { cornerRadius = dp(7).toFloat(); setColor(Color.parseColor("#22FFFFFF")) }
                                        setPadding(dp(8), dp(3), dp(8), dp(3))
                                        setOnClickListener {
                                            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Code", codeBody))
                                            Toast.makeText(activity, "Code copied!", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    cHead.addView(btnCopyCode)
                                    codeCard.addView(cHead)
                                    codeCard.addView(HorizontalScrollView(activity).apply {
                                        isHorizontalScrollBarEnabled = false
                                        addView(TextView(activity).apply {
                                            text = codeBody
                                            setTextColor(Color.parseColor("#BAE6FD"))
                                            textSize = 11.8f
                                            typeface = Typeface.MONOSPACE
                                            setLineSpacing(dp(2).toFloat(), 1.15f)
                                        })
                                    })
                                    bubble.addView(codeCard)
                                }
                                continue
                            }

                            // B) Display Math / Chemistry Equation Block: $$...$$ or \[...\]
                            if (tr.startsWith("$$") || tr.startsWith("\\[")) {
                                flushTextAcc()
                                val isBr = tr.startsWith("\\[")
                                val endTok = if (isBr) "\\]" else "$$"
                                val openTok = if (isBr) "\\[" else "$$"
                                val eqSb = StringBuilder()
                                val afterOpen = tr.removePrefix(openTok)
                                if (afterOpen.contains(endTok)) {
                                    eqSb.append(afterOpen.substringBefore(endTok).trim())
                                    li++
                                } else {
                                    if (afterOpen.isNotBlank()) eqSb.append(afterOpen.trim())
                                    li++
                                    while (li < srcLines.size && !srcLines[li].contains(endTok)) {
                                        if (eqSb.isNotEmpty()) eqSb.append(" ")
                                        eqSb.append(srcLines[li].trim())
                                        li++
                                    }
                                    if (li < srcLines.size) {
                                        val tail = srcLines[li].substringBefore(endTok).trim()
                                        if (tail.isNotBlank()) {
                                            if (eqSb.isNotEmpty()) eqSb.append(" ")
                                            eqSb.append(tail)
                                        }
                                        li++
                                    }
                                }
                                val renderedEq = NovaAiAssistant.convertLatexSymbolsToUnicode(eqSb.toString().trim())
                                    .replace("$$", "").replace("$", "").trim()
                                if (renderedEq.isNotBlank()) {
                                    val eqBgCol = if (onDarkBubble) Color.parseColor("#33020617") else Color.argb(155, 255, 255, 255)
                                    val eqStrokeCol = if (onDarkBubble) Color.parseColor("#55BAE6FD") else Color.argb(65, 3, 105, 161)
                                    val eqTextCol = if (onDarkBubble) Color.parseColor("#FEF08A") else Color.parseColor("#0369A1")
                                    val eqCard = HorizontalScrollView(activity).apply {
                                        isHorizontalScrollBarEnabled = false
                                        background = GradientDrawable().apply {
                                            cornerRadius = dp(12).toFloat()
                                            setColor(eqBgCol)
                                            setStroke(dp(1), eqStrokeCol)
                                        }
                                        setPadding(dp(11), dp(8), dp(11), dp(8))
                                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                            topMargin = dp(3); bottomMargin = dp(6)
                                        }
                                        addView(TextView(activity).apply {
                                            text = renderedEq
                                            setTextColor(eqTextCol)
                                            textSize = 13.4f
                                            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                                        })
                                    }
                                    bubble.addView(eqCard)
                                }
                                continue
                            }

                            // C) Markdown Pipe Table: | Col1 | Col2 |
                            if (tr.startsWith("|") && tr.endsWith("|") && li + 1 < srcLines.size && srcLines[li + 1].trim().let { it.startsWith("|") && it.contains("---") }) {
                                flushTextAcc()
                                val headers = tr.trim('|').split("|").map { it.trim() }
                                val sepCells = srcLines[li + 1].trim().trim('|').split("|").map { it.trim() }
                                val colAligns = IntArray(headers.size) { c ->
                                    val sTok = sepCells.getOrNull(c).orEmpty()
                                    val leftC = sTok.startsWith(":")
                                    val rightC = sTok.endsWith(":")
                                    when {
                                        leftC && rightC -> Gravity.CENTER_HORIZONTAL
                                        rightC -> Gravity.END
                                        else -> Gravity.START
                                    }
                                }
                                val rowsList = ArrayList<List<String>>()
                                li += 2
                                while (li < srcLines.size) {
                                    val rt = srcLines[li].trim()
                                    if (!rt.startsWith("|") || !rt.endsWith("|")) break
                                    rowsList.add(rt.trim('|').split("|").map { it.trim() })
                                    li++
                                }
                                if (headers.isNotEmpty() && rowsList.isNotEmpty()) {
                                    val cCnt = headers.size
                                    val colW = IntArray(cCnt) { c ->
                                        var ml = headers[c].length
                                        for (rr in rowsList) {
                                            val cl = NovaAiAssistant.convertLatexSymbolsToUnicode(rr.getOrNull(c).orEmpty()).length
                                            if (cl > ml) ml = cl
                                        }
                                        dp((ml * 7 + 26).coerceIn(72, 184))
                                    }
                                    val tblBgCol = if (onDarkBubble) Color.parseColor("#33020617") else Color.argb(155, 255, 255, 255)
                                    val tblStrokeCol = if (onDarkBubble) Color.parseColor("#44FFFFFF") else Color.argb(48, 15, 23, 42)
                                    val tblDivCol = if (onDarkBubble) Color.parseColor("#33FFFFFF") else Color.argb(32, 15, 23, 42)
                                    val tblHeadCol = if (onDarkBubble) Color.parseColor("#FEF08A") else Color.parseColor("#0F172A")
                                    val tWrap = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                                    val hR = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(2), 0, dp(5)) }
                                    for (c in 0 until cCnt) {
                                        hR.addView(TextView(activity).apply {
                                            text = buildRichChatTextWithCustomEmojis(activity, headers[c].ifBlank { " " }, dp(16), mentionCol, onDarkBg = onDarkBubble, enableMarkdown = true)
                                            gravity = colAligns[c]
                                            setTextColor(tblHeadCol)
                                            textSize = 11f; setTypeface(null, Typeface.BOLD)
                                            setPadding(dp(5), 0, dp(5), 0)
                                            layoutParams = LinearLayout.LayoutParams(colW[c], ViewGroup.LayoutParams.WRAP_CONTENT)
                                        })
                                    }
                                    tWrap.addView(hR)
                                    for (rr in rowsList) {
                                        tWrap.addView(View(activity).apply {
                                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                                            setBackgroundColor(tblDivCol)
                                        })
                                        val rV = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(5), 0, dp(5)) }
                                        for (c in 0 until cCnt) {
                                            val cellRaw = rr.getOrNull(c).orEmpty()
                                            rV.addView(TextView(activity).apply {
                                                text = if (cellRaw.isBlank()) " " else buildRichChatTextWithCustomEmojis(activity, cellRaw, dp(18), mentionCol, onDarkBg = onDarkBubble, enableMarkdown = true)
                                                gravity = colAligns[c]
                                                setTextColor(bubbleTextCol); textSize = 12f
                                                setLineSpacing(dp(3).toFloat(), 1.18f)
                                                setPadding(dp(5), dp(3), dp(5), dp(3))
                                                layoutParams = LinearLayout.LayoutParams(colW[c], ViewGroup.LayoutParams.WRAP_CONTENT)
                                            })
                                        }
                                        tWrap.addView(rV)
                                    }
                                    val tCard = HorizontalScrollView(activity).apply {
                                        isHorizontalScrollBarEnabled = false
                                        background = GradientDrawable().apply {
                                            cornerRadius = dp(12).toFloat()
                                            setColor(tblBgCol)
                                            setStroke(dp(1), tblStrokeCol)
                                        }
                                        setPadding(dp(8), dp(7), dp(8), dp(7))
                                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                            topMargin = dp(3); bottomMargin = dp(6)
                                        }
                                        addView(tWrap)
                                    }
                                    bubble.addView(tCard)
                                }
                                continue
                            }

                            if (textAcc.isNotEmpty()) textAcc.append("\n")
                            textAcc.append(lineRaw)
                            li++
                        }
                        flushTextAcc()

                        val richFooterRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.BOTTOM
                            clipChildren = false; clipToPadding = false
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                topMargin = dp(4)
                            }
                        }
                        val inBubbleReact = LinearLayout(activity).apply {
                            tag = "react_strip_${m.id}"
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.START or Gravity.CENTER_VERTICAL
                            visibility = View.GONE
                            clipChildren = false; clipToPadding = false
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                marginEnd = dp(8)
                            }
                        }
                        renderedReactionBars[m.id] = inBubbleReact
                        renderedReactionJsonById[m.id] = m.reactionsJson
                        renderedReactionDarkById[m.id] = onDarkBubble
                        attachedReactBarOnThisRow = true
                        bindReactionStrip(inBubbleReact, m, animatePop = false, onDarkBubble = onDarkBubble)
                        richFooterRow.addView(inBubbleReact)
                        richFooterRow.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f) })
                        richFooterRow.addView(buildMetaChip())
                        bubble.addView(richFooterRow)
                    } else {
                        val formattedBody = preformattedNormalBody ?: buildRichChatTextWithCustomEmojis(
                            ctx = activity,
                            raw = m.text,
                            emojiPx = dp(25),
                            mentionColor = mentionCol,
                            liftPx = dp(1),
                            searchHighlightQuery = activeSearchQueryText,
                            onDarkBg = onDarkBubble,
                            enableMarkdown = useMdNow
                        )
                        if (m.text.isNotBlank()) {
                            val bodyTv = TextView(activity).apply {
                                text = formattedBody
                                typeface = activeChatTypeface
                                setTextColor(bubbleTextCol)
                                textSize = activeChatFontSizeSp
                                setLineSpacing(dp(3).toFloat(), 1.16f)
                                linksClickable = false
                                applyZeroCutTextLayout(this, bubbleTextMaxW)
                            }
                            // StaticLayout exact width + minWidth + WRAP_CONTENT -> NEVER squishes & NEVER cuts a single character!
                            val exactTvW = measureExactSpannedWidthAndLines(bodyTv, formattedBody, bubbleTextMaxW).first
                            bodyTv.minWidth = exactTvW.coerceIn(dp(44), bubbleTextMaxW)
                            bodyTv.layoutParams = LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            )
                            bodyTv.highlightColor = if (isMine) Color.parseColor("#88FDE047") else Color.parseColor("#553B82F6")
                            renderedSelectableTvs[m.id] = bodyTv to m
                            renderedMessageTextViews.getOrPut(m.id) { ArrayList() }.add(bodyTv)
                            bubble.addView(bodyTv)
                            if (m.mediaType.isBlank() && !NovaIgBridge.igProcessingMsgIds.contains(m.id) &&
                                NovaIgBridge.extractInstagramUrl(m.text) != null && NovaIgBridge.getConfig(activity).enabled
                            ) {
                                val btnRetryIg = TextView(activity).apply {
                                    text = "↻ Retry IG Media"
                                    setTextColor(if (onDarkBubble) Color.WHITE else ACCENT_BLUE)
                                    textSize = 11.4f
                                    setTypeface(null, Typeface.BOLD)
                                    background = GradientDrawable().apply {
                                        cornerRadius = dp(12).toFloat()
                                        setColor(if (onDarkBubble) Color.parseColor("#33FFFFFF") else Color.parseColor("#1A2563EB"))
                                        setStroke(dp(1), if (onDarkBubble) Color.parseColor("#55FFFFFF") else Color.parseColor("#442563EB"))
                                    }
                                    setPadding(dp(10), dp(5), dp(10), dp(5))
                                    layoutParams = LinearLayout.LayoutParams(
                                        ViewGroup.LayoutParams.WRAP_CONTENT,
                                        ViewGroup.LayoutParams.WRAP_CONTENT
                                    ).apply { topMargin = dp(7) }
                                    setOnClickListener {
                                        it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                        NovaChatEngine.retryInstagramLinkInPlace(activity, friend, m.id)
                                    }
                                }
                                springTap(btnRetryIg, 0.92f)
                                bubble.addView(btnRetryIg)
                            }
                        }
                        val normFooterRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.BOTTOM
                            clipChildren = false; clipToPadding = false
                            layoutParams = LinearLayout.LayoutParams(
                                if (hasReactionsNow) LinearLayout.LayoutParams.MATCH_PARENT else ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply {
                                gravity = if (hasReactionsNow) Gravity.START else Gravity.END
                                topMargin = dp(if (hasReactionsNow) 5 else 3)
                            }
                        }
                        val inBubbleReact = LinearLayout(activity).apply {
                            tag = "react_strip_${m.id}"
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.START or Gravity.CENTER_VERTICAL
                            visibility = View.GONE
                            clipChildren = false; clipToPadding = false
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                marginEnd = dp(10)
                            }
                        }
                        renderedReactionBars[m.id] = inBubbleReact
                        renderedReactionJsonById[m.id] = m.reactionsJson
                        renderedReactionDarkById[m.id] = onDarkBubble
                        attachedReactBarOnThisRow = true
                        bindReactionStrip(inBubbleReact, m, animatePop = false, onDarkBubble = onDarkBubble)
                        if (hasReactionsNow) {
                            normFooterRow.addView(inBubbleReact)
                            normFooterRow.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f) })
                        }
                        normFooterRow.addView(buildMetaChip())
                        bubble.addView(normFooterRow)
                    }
                    bubbleStack.addView(bubble)
                }
            }

            // For non-text cards (Media, Song, AI, Room, Stickers, Jumbo Emojis) attach reaction pills right inside/on the card bottom!
            if (!attachedReactBarOnThisRow) {
                val lastBubbleChild = if (bubbleStack.childCount > 0) bubbleStack.getChildAt(bubbleStack.childCount - 1) else null
                val cardDark = !isLight || (m.mediaType in listOf("IMAGE", "VIDEO", "ALBUM", "VOICE") && isMine)
                val reactBar = LinearLayout(activity).apply {
                    tag = "react_strip_${m.id}"
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.START or Gravity.CENTER_VERTICAL
                    visibility = View.GONE
                    clipChildren = false; clipToPadding = false
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = if (lastBubbleChild is LinearLayout && m.mediaType != "STICKER" && m.mediaType != "GIF") dp(5) else dp(3)
                        if (lastBubbleChild is LinearLayout && m.mediaType in listOf("IMAGE", "VIDEO", "ALBUM")) {
                            marginStart = dp(8); bottomMargin = dp(4)
                        }
                    }
                }
                renderedReactionBars[m.id] = reactBar
                renderedReactionJsonById[m.id] = m.reactionsJson
                renderedReactionDarkById[m.id] = cardDark
                bindReactionStrip(reactBar, m, animatePop = false, onDarkBubble = cardDark)
                if (lastBubbleChild is LinearLayout && m.mediaType != "STICKER" && m.mediaType != "GIF" && lastBubbleChild.orientation == LinearLayout.VERTICAL) {
                    lastBubbleChild.addView(reactBar)
                } else {
                    bubbleStack.addView(reactBar)
                }
            }

            val sideProg = sideTransferWidget
            if (sideProg != null && isMine) {
                rowWrap.addView(sideProg)
                rowWrap.addView(bubbleStack)
            } else if (sideProg != null) {
                rowWrap.addView(bubbleStack)
                rowWrap.addView(sideProg)
            } else {
                rowWrap.addView(bubbleStack)
            }
            return rowWrap
        }

        fun contentSig(m: DirectChatMessage): String {
            val uploading = mediaTransferProgress.containsKey(m.id)
            val err = mediaTransferErrors[m.id].orEmpty()
            val hasRx = if (m.reactionsJson.length > 2) 1 else 0
            val igProc = NovaIgBridge.igProcessingMsgIds.contains(m.id) || m.mediaType == "IG_PROCESSING"
            val agrVer = if (m.mediaType.startsWith("AGREEMENT_")) agreementUiVersion else 0
            return "${m.text}|${m.useMarkdown}|${m.editedAtMs}|${m.songId}|${m.songTitle}|${m.isAiReply}|${m.aiBlocksJson.length}|${m.replyToId}|${m.replyIsQuote}|${m.roomInviteCode}|${m.mediaType}|${m.mediaUrl}|${m.mediaLocalPath}|${m.mediaSizeBytes}|${m.albumItemsJson.length}|${m.isForwarded}|${m.isViewOnce}|${m.viewOnceOpenedAtMs}|${m.voiceDurationMs}|$uploading|$err|$hasRx|$activeChatFontKey|$activeChatFontSizeSp|${activeChatBubbleCfg.styleId}|${activeChatBubbleCfg.customMineColor}|${activeChatBubbleCfg.customPeerColor}|${activeChatBubbleCfg.customQuoteColor}|${activeChatBubbleCfg.quoteThemeId}|${activeChatBubbleCfg.quoteIconId}|${activeChatBubbleCfg.chromeMode}|${activeChatBubbleCfg.chromeStyleId}|${activeChatBubbleCfg.chromeCustomColor}|$agrVer|$igProc|$activeSearchQueryText"
        }

        val smoothMsgCurve = PathInterpolator(0.20f, 0.95f, 0.25f, 1f)
        fun animateMessageEntrance(rowView: View, isAiMsg: Boolean) {
            rowView.alpha = 1f
            rowView.translationY = dp(if (isAiMsg) 14 else 11).toFloat()
            rowView.animate().cancel()
            rowView.animate()
                .translationY(0f)
                .setDuration(if (isAiMsg) 165L else 128L)
                .setInterpolator(smoothMsgCurve)
                .start()
        }

        fun buildDayDividerRowView(label: String): LinearLayout {
            return LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setPadding(0, dp(8), 0, dp(10))
                addView(TextView(activity).apply {
                    text = label
                    setTextColor(colDatePillFg()); textSize = 10.6f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(colDatePillBg()) }
                    setPadding(dp(11), dp(4), dp(11), dp(4))
                })
            }
        }

        fun buildOrGetCachedRow(m: DirectChatMessage, sameSenderAsPrev: Boolean, sameSenderAsNext: Boolean): LinearLayout {
            val fullSig = "${contentSig(m)}|$sameSenderAsPrev|$sameSenderAsNext|$isLight"
            val cached = rowViewCache.get(m.id)
            if (cached != null && cached.first == fullSig) {
                val rv = cached.second
                renderedRowWraps[m.id] = rv
                updateSelectionVisualOnView(rv, m.id)
                mediaTransferProgress[m.id]?.let { livePct ->
                    renderedProgressRings[m.id]?.let { (box, ring, tv) ->
                        ring.progress = livePct
                        val lblNow = mediaTransferLabel[m.id].orEmpty()
                        if (tv.tag == "live_pct_meta") {
                            tv.text = if (lblNow.isNotBlank()) "$livePct% • $lblNow" else "$livePct%"
                        } else if (lblNow.isNotBlank()) {
                            tv.text = lblNow
                        }
                        (box.tag as? View)?.let { fillV ->
                            fillV.pivotX = 0f
                            fillV.scaleX = (livePct.coerceIn(4, 100) / 100f)
                        }
                    }
                }
                renderedStatusIcons[m.id]?.let { (ivStat, onBlue) ->
                    val (icKind, icCol) = resolveCircleStatus(m, onBlueBubble = onBlue)
                    val sTag = "${icKind}_$icCol"
                    if (ivStat.tag != sTag) {
                        ivStat.tag = sTag
                        ivStat.setImageDrawable(FzGlyph(icKind, icCol))
                    }
                }
                renderedReactionBars[m.id]?.let { rBar ->
                    if (renderedReactionJsonById[m.id] != m.reactionsJson) {
                        renderedReactionJsonById[m.id] = m.reactionsJson
                        bindReactionStrip(rBar, m, animatePop = false)
                    }
                }
                return rv
            }
            val built = buildSingleMessageRowView(m, sameSenderAsPrev, sameSenderAsNext)
            built.layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            rowViewCache.put(m.id, fullSig to built)
            renderedRowWraps[m.id] = built
            renderedContentSigs[m.id] = contentSig(m)
            updateSelectionVisualOnView(built, m.id)
            return built
        }

        val chatAdapter = object : android.widget.BaseAdapter() {
            override fun getCount(): Int = displayRows.size
            override fun getItem(position: Int): Any = displayRows[position]
            override fun hasStableIds(): Boolean = true
            override fun getItemId(position: Int): Long = when (val row = displayRows[position]) {
                is ChatListRow.DayRow -> -100_000L - row.dayBucket.toLong()
                is ChatListRow.MsgRow -> row.msg.id.hashCode().toLong() and 0x7FFFFFFFL
            }

            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val slot = (convertView as? FrameLayout) ?: FrameLayout(activity).apply {
                    layoutParams = android.widget.AbsListView.LayoutParams(
                        android.widget.AbsListView.LayoutParams.MATCH_PARENT,
                        android.widget.AbsListView.LayoutParams.WRAP_CONTENT
                    )
                }
                val item = displayRows[position]
                val childView: View = when (item) {
                    is ChatListRow.DayRow -> {
                        val cachedDay = dayViewCache.get(item.dayBucket)
                        if (cachedDay != null && cachedDay.first == isLight) {
                            cachedDay.second
                        } else {
                            buildDayDividerRowView(item.label).also { dayViewCache.put(item.dayBucket, isLight to it) }
                        }
                    }
                    is ChatListRow.MsgRow -> {
                        val rv = buildOrGetCachedRow(item.msg, item.sameSenderAsPrev, item.sameSenderAsNext)
                        if (pendingGlideMsgId == item.msg.id) {
                            pendingGlideMsgId = null
                            val isAi = item.msg.isAiReply || item.msg.senderUid == "__nova_ai__"
                            animateMessageEntrance(rv, isAi)
                        }
                        rv
                    }
                }
                if (slot.childCount == 1 && slot.getChildAt(0) === childView) {
                    return slot
                }
                (childView.parent as? ViewGroup)?.removeView(childView)
                slot.removeAllViews()
                slot.addView(childView)
                return slot
            }
        }
        chatList.adapter = chatAdapter
        notifyChatAdapterCb = { chatAdapter.notifyDataSetChanged() }

        fun rebuildDisplayRowsFromVisible(visibleMsgs: List<DirectChatMessage>): Int {
            displayRows.clear()
            var lastDayB = -1
            for (idx in visibleMsgs.indices) {
                val m = visibleMsgs[idx]
                val prevM = visibleMsgs.getOrNull(idx - 1)
                val nextM = visibleMsgs.getOrNull(idx + 1)
                val dayB = chatDayBucket(m.tsMs)
                if (dayB != lastDayB) {
                    lastDayB = dayB
                    displayRows.add(ChatListRow.DayRow(dayB, formatChatDayDivider(m.tsMs)))
                }
                val isAi = m.isAiReply || m.senderUid == "__nova_ai__"
                val sameSenderAsPrev = prevM != null &&
                    !(prevM.isAiReply || prevM.senderUid == "__nova_ai__") &&
                    !isAi &&
                    !m.isSystemMsg &&
                    !prevM.isSystemMsg &&
                    prevM.senderUid == m.senderUid &&
                    chatDayBucket(prevM.tsMs) == dayB &&
                    (m.tsMs - prevM.tsMs) < 3L * 60_000L
                val sameSenderAsNext = nextM != null &&
                    !(nextM.isAiReply || nextM.senderUid == "__nova_ai__") &&
                    !isAi &&
                    !m.isSystemMsg &&
                    !nextM.isSystemMsg &&
                    nextM.senderUid == m.senderUid &&
                    chatDayBucket(nextM.tsMs) == dayB &&
                    (nextM.tsMs - m.tsMs) < 3L * 60_000L
                displayRows.add(ChatListRow.MsgRow(m, sameSenderAsPrev, sameSenderAsNext))
            }
            return lastDayB
        }
        rebuildDisplayRowsCb = { vis -> rebuildDisplayRowsFromVisible(vis) }

        expandVisibleHistoryPreservingScroll = { minLimit ->
            val allNow = getLocalMessagesWith(activity, fKey)
            val anchorPos = chatList.firstVisiblePosition
            val anchorTop = chatList.getChildAt(0)?.top ?: 0
            val oldSize = displayRows.size
            visibleMsgLimit = maxOf(visibleMsgLimit, minLimit).coerceAtMost(allNow.size)
            val nextVisible = if (allNow.size > visibleMsgLimit) allNow.takeLast(visibleMsgLimit) else allNow
            lastRenderedDayBucket = rebuildDisplayRowsFromVisible(nextVisible)
            lastRenderedMsgIds = ArrayList(nextVisible.map { it.id })
            for (vm in nextVisible) seenRenderedIds.add(vm.id)
            val addedRows = (displayRows.size - oldSize).coerceAtLeast(0)
            chatAdapter.notifyDataSetChanged()
            chatList.setSelectionFromTop((anchorPos + addedRows).coerceIn(0, (displayRows.size - 1).coerceAtLeast(0)), anchorTop)
        }

        renderChatMessages = { scrollBottom ->
            if (dlg.isShowing && !activity.isFinishing && !activity.isDestroyed) {
                refreshFriendHeaderStatus()
                val allMsgs = getLocalMessagesWith(activity, fKey)
                val themeChanged = lastRenderedIsLight != isLight
                val needFullRebuild = themeChanged || !hasCompletedInitialRender
                val allIdSet = allMsgs.map { it.id }.toHashSet()

                val visibleMsgs = if (needFullRebuild || lastRenderedMsgIds.isEmpty()) {
                    if (allMsgs.size > visibleMsgLimit) allMsgs.takeLast(visibleMsgLimit) else allMsgs
                } else {
                    val firstKnownId = lastRenderedMsgIds.firstOrNull { it in allIdSet }
                    val anchorIdx = if (firstKnownId != null) allMsgs.indexOfFirst { it.id == firstKnownId } else -1
                    if (anchorIdx >= 0) {
                        val slice = allMsgs.subList(anchorIdx, allMsgs.size)
                        if (slice.size > visibleMsgLimit) visibleMsgLimit = slice.size
                        slice
                    } else {
                        if (allMsgs.size > visibleMsgLimit) allMsgs.takeLast(visibleMsgLimit) else allMsgs
                    }
                }

                if (visibleMsgs.isEmpty()) {
                    fcPlayBindings.clear()
                    rowViewCache.evictAll()
                    dayViewCache.evictAll()
                    renderedRowWraps.clear()
                    renderedContentSigs.clear()
                    renderedStatusIcons.clear()
                    renderedReactionBars.clear()
                    renderedSelectableTvs.clear()
                    renderedMessageTextViews.clear()
                    lastRenderedMsgIds.clear()
                    displayRows.clear()
                    lastRenderedDayBucket = -1
                    chatAdapter.notifyDataSetChanged()
                    emptyStateOverlay.visibility = View.VISIBLE
                    lastRenderedIsLight = isLight
                    hasCompletedInitialRender = true
                } else if (needFullRebuild) {
                    emptyStateOverlay.visibility = View.GONE
                    fcPlayBindings.clear()
                    if (themeChanged) {
                        rowViewCache.evictAll()
                        dayViewCache.evictAll()
                    }
                    renderedRowWraps.clear()
                    renderedContentSigs.clear()
                    renderedStatusIcons.clear()
                    renderedReactionBars.clear()
                    renderedSelectableTvs.clear()
                    renderedMessageTextViews.clear()
                    lastRenderedMsgIds.clear()

                    lastRenderedDayBucket = rebuildDisplayRowsFromVisible(visibleMsgs)
                    for (m in visibleMsgs) {
                        seenRenderedIds.add(m.id)
                        lastRenderedMsgIds.add(m.id)
                    }
                    lastRenderedIsLight = isLight
                    hasCompletedInitialRender = true
                    chatAdapter.notifyDataSetChanged()
                    syncFriendChatPlayIcons()
                    prewarmVisibleMediaMetaAsync(activity, visibleMsgs)
                    if (scrollBottom) scrollChatToBottom(false)
                } else {
                    emptyStateOverlay.visibility = View.GONE
                    val removedIds = lastRenderedMsgIds.filter { it !in allIdSet }
                    val hadDeletes = removedIds.isNotEmpty()
                    val newMsgs = visibleMsgs.filter { it.id !in seenRenderedIds }
                    val hadAdditions = newMsgs.isNotEmpty()
                    var hadEdits = false
                    for (m in visibleMsgs) {
                        val prevSig = renderedContentSigs[m.id]
                        if (prevSig != null && prevSig != contentSig(m)) {
                            hadEdits = true
                            rowViewCache.remove(m.id)
                        }
                    }

                    if (!hadDeletes && !hadAdditions && !hadEdits && visibleMsgs.size == lastRenderedMsgIds.size) {
                        val visibleById = HashMap<String, DirectChatMessage>(visibleMsgs.size * 2)
                        for (vm in visibleMsgs) visibleById[vm.id] = vm
                        for (i in displayRows.indices) {
                            val r = displayRows[i]
                            if (r is ChatListRow.MsgRow) {
                                val freshM = visibleById[r.msg.id] ?: continue
                                if (freshM !== r.msg) {
                                    displayRows[i] = r.copy(msg = freshM)
                                }
                                renderedStatusIcons[freshM.id]?.let { (ivStat, onBlue) ->
                                    val (icKind, icCol) = resolveCircleStatus(freshM, onBlueBubble = onBlue)
                                    val sTag = "${icKind}_$icCol"
                                    if (ivStat.tag != sTag) {
                                        ivStat.tag = sTag
                                        ivStat.setImageDrawable(FzGlyph(icKind, icCol))
                                    }
                                }
                                renderedReactionBars[freshM.id]?.let { rBar ->
                                    val prevJ = renderedReactionJsonById[freshM.id]
                                    if (prevJ != freshM.reactionsJson) {
                                        val prevMap = parseReactionsMap(prevJ.orEmpty())
                                        val nextMap = parseReactionsMap(freshM.reactionsJson)
                                        val peerAddedEmoji = nextMap.entries.firstOrNull { (k, v) ->
                                            val nk = safeKey(k)
                                            nk != myUidKey && k != myUid && v.isNotBlank() && prevMap[k] != v && prevMap[nk] != v
                                        }?.value
                                        renderedReactionJsonById[freshM.id] = freshM.reactionsJson
                                        bindReactionStrip(rBar, freshM, animatePop = false)
                                        if (!peerAddedEmoji.isNullOrBlank()) {
                                            rootFrame.post {
                                                if (dlg.isShowing) showFloatingReactionBurst(freshM.id, null, peerAddedEmoji)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        val savedFirstPos = chatList.firstVisiblePosition
                        val savedFirstTop = chatList.getChildAt(0)?.top ?: 0

                        if (hadDeletes) {
                            for (rid in removedIds) {
                                val delPos = findDisplayPosForMsgId(rid)
                                val visRow = if (delPos >= 0) findVisibleRowViewForPos(delPos, rid) else null
                                if (visRow != null) {
                                    val rLoc = IntArray(2); val cLoc = IntArray(2)
                                    rootFrame.getLocationOnScreen(rLoc); visRow.getLocationOnScreen(cLoc)
                                    val relX = (cLoc[0] - rLoc[0]).toFloat()
                                    val relY = (cLoc[1] - rLoc[1]).toFloat()
                                    val rw = visRow.width.toFloat().coerceAtLeast(dp(120).toFloat())
                                    val rh = visRow.height.toFloat().coerceAtLeast(dp(36).toFloat())
                                    if (relY in -rh..(rootFrame.height.toFloat() + rh)) {
                                        val dust = DustDisintegrateView(activity, relX, relY, rw, rh, ACCENT_SKY).apply {
                                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                                        }
                                        rootFrame.addView(dust)
                                        dust.startAndCleanup(rootFrame)
                                    }
                                }
                                rowViewCache.remove(rid)
                                renderedRowWraps.remove(rid)
                                renderedContentSigs.remove(rid)
                                renderedStatusIcons.remove(rid)
                                renderedReactionBars.remove(rid)
                                renderedProgressRings.remove(rid)
                                renderedVoiceRows.remove(rid)
                                renderedSelectableTvs.remove(rid)
                                renderedMessageTextViews.remove(rid)
                                selectedMsgIds.remove(rid)
                            }
                            if (multiSelectActive) syncMultiSelectBarUi()
                        }

                        if (hadAdditions && newMsgs.size == 1) {
                            pendingGlideMsgId = newMsgs.first().id
                        }
                        for (nm in newMsgs) seenRenderedIds.add(nm.id)

                        lastRenderedDayBucket = rebuildDisplayRowsFromVisible(visibleMsgs)
                        lastRenderedMsgIds = ArrayList(visibleMsgs.map { it.id })
                        chatAdapter.notifyDataSetChanged()
                        syncFriendChatPlayIcons()

                        if (hadDeletes) {
                            val safePos = savedFirstPos.coerceIn(0, (displayRows.size - 1).coerceAtLeast(0))
                            chatList.setSelectionFromTop(safePos, savedFirstTop)
                        } else if (hadAdditions && scrollBottom) {
                            chatList.setSelection((chatList.count - 1).coerceAtLeast(0))
                        }
                    }
                }
            }
        }

        // TRUE O(1) VIRTUALIZED DIRECT SEND APPENDER — ONLY 1 row inflated, 144Hz GPU glide!
        fun appendSentRowDirectO1(sentMsg: DirectChatMessage) {
            if (!dlg.isShowing || activity.isFinishing || activity.isDestroyed) return
            if (!hasCompletedInitialRender) {
                renderChatMessages(true)
                return
            }
            emptyStateOverlay.visibility = View.GONE
            val dayB = chatDayBucket(sentMsg.tsMs)
            var samePrev = false
            if (dayB != lastRenderedDayBucket) {
                lastRenderedDayBucket = dayB
                displayRows.add(ChatListRow.DayRow(dayB, formatChatDayDivider(sentMsg.tsMs)))
            } else {
                val prevRow = displayRows.lastOrNull() as? ChatListRow.MsgRow
                if (prevRow != null) {
                    val pm = prevRow.msg
                    val isAiS = sentMsg.isAiReply || sentMsg.senderUid == "__nova_ai__"
                    val isAiP = pm.isAiReply || pm.senderUid == "__nova_ai__"
                    if (!isAiS && !isAiP && !sentMsg.isSystemMsg && !pm.isSystemMsg && pm.senderUid == sentMsg.senderUid && (sentMsg.tsMs - pm.tsMs) < 3L * 60_000L) {
                        samePrev = true
                        displayRows[displayRows.lastIndex] = prevRow.copy(sameSenderAsNext = true)
                    }
                }
            }
            displayRows.add(ChatListRow.MsgRow(sentMsg, sameSenderAsPrev = samePrev, sameSenderAsNext = false))
            seenRenderedIds.add(sentMsg.id)
            lastRenderedMsgIds.add(sentMsg.id)
            visibleMsgLimit = maxOf(visibleMsgLimit, lastRenderedMsgIds.size)
            pendingGlideMsgId = sentMsg.id
            buildOrGetCachedRow(sentMsg, sameSenderAsPrev = samePrev, sameSenderAsNext = false)
            chatAdapter.notifyDataSetChanged()
            chatList.setSelection((chatList.count - 1).coerceAtLeast(0))
        }
        appendSentMsgHook = { sm -> appendSentRowDirectO1(sm) }

        // ZERO-JUMP INFINITE HISTORY PREPEND ON SCROLL-TO-TOP
        var lastScrollFirstVis = -1
        var lastFloatingDatePos = -1
        var isUserActivelyScrolling = false
        var isFlingingList = false
        chatList.setOnScrollListener(object : android.widget.AbsListView.OnScrollListener {
            override fun onScrollStateChanged(view: android.widget.AbsListView?, scrollState: Int) {
                isUserActivelyScrolling = scrollState != android.widget.AbsListView.OnScrollListener.SCROLL_STATE_IDLE
                isFlingingList = scrollState == android.widget.AbsListView.OnScrollListener.SCROLL_STATE_FLING
                if (!isUserActivelyScrolling) {
                    refreshChatChromeBlur(force = true, fastScroll = false)
                    val pendingReacts = getUnreadReactionMsgIdsFor(friend.uid)
                    if (pendingReacts.isNotEmpty() && displayRows.isNotEmpty() && isAppInForeground) {
                        val fv = chatList.firstVisiblePosition.coerceAtLeast(0)
                        val lv = chatList.lastVisiblePosition.coerceAtMost(displayRows.lastIndex)
                        var consumedAny = false
                        for (p in fv..lv) {
                            if (p !in displayRows.indices) continue
                            val r = displayRows[p]
                            if (r is ChatListRow.MsgRow && pendingReacts.contains(r.msg.id)) {
                                consumeUnreadReactionMsgId(activity, friend.uid, r.msg.id)
                                consumedAny = true
                            }
                        }
                        if (consumedAny) syncUnreadReactionFab()
                    }
                    if (floatingDateVisible) {
                        mainHandler.removeCallbacks(hideFloatingDateTask)
                        mainHandler.postDelayed(hideFloatingDateTask, 950L)
                    }
                }
            }
            override fun onScroll(
                view: android.widget.AbsListView?,
                firstVisibleItem: Int,
                visibleItemCount: Int,
                totalItemCount: Int
            ) {
                if (!dlg.isShowing || !hasCompletedInitialRender || totalItemCount <= 0) return
                refreshChatChromeBlur(force = false, fastScroll = isFlingingList)
                val lastVis = firstVisibleItem + visibleItemCount - 1
                val itemsBelow = (totalItemCount - 1) - lastVis
                val needScrollBtn = !chatSearchActive && !multiSelectActive && totalItemCount > visibleItemCount && itemsBelow >= 2
                setScrollDownFabVisible(needScrollBtn)
                // PHASE 3: Floating Telegram Date Pill tracks top visible row with ZERO per-pixel allocations!
                if (firstVisibleItem in displayRows.indices) {
                    if (firstVisibleItem != lastFloatingDatePos) {
                        lastFloatingDatePos = firstVisibleItem
                        val topDateLbl = when (val topRow = displayRows[firstVisibleItem]) {
                            is ChatListRow.DayRow -> topRow.label
                            is ChatListRow.MsgRow -> formatChatDayDivider(topRow.msg.tsMs)
                        }
                        if (topDateLbl.isNotBlank() && tvFloatingDate.text != topDateLbl) {
                            tvFloatingDate.text = topDateLbl
                        }
                    }
                    if (isUserActivelyScrolling && totalItemCount > visibleItemCount) {
                        if (!floatingDateVisible) {
                            floatingDateVisible = true
                            tvFloatingDate.animate().cancel()
                            tvFloatingDate.visibility = View.VISIBLE
                            tvFloatingDate.animate().alpha(1f).setDuration(140L).start()
                        }
                        mainHandler.removeCallbacks(hideFloatingDateTask)
                        mainHandler.postDelayed(hideFloatingDateTask, 1200L)
                    }
                }
                if (isLoadingEarlierMsgs) return
                val scrollingUp = lastScrollFirstVis >= 0 && firstVisibleItem < lastScrollFirstVis
                lastScrollFirstVis = firstVisibleItem
                // Early silent 60-message prefetch at item <= 12 -> ZERO top-edge stutter or 110ms freeze!
                if (firstVisibleItem <= 12 && scrollingUp) {
                    val allNow = getLocalMessagesWith(activity, fKey)
                    if (allNow.size > visibleMsgLimit) {
                        isLoadingEarlierMsgs = true
                        val anchorPos = chatList.firstVisiblePosition
                        val anchorTop = chatList.getChildAt(0)?.top ?: 0
                        val oldRowCount = displayRows.size
                        visibleMsgLimit = (visibleMsgLimit + 60).coerceAtMost(allNow.size)
                        val nextVisible = if (allNow.size > visibleMsgLimit) allNow.takeLast(visibleMsgLimit) else allNow
                        lastRenderedDayBucket = rebuildDisplayRowsFromVisible(nextVisible)
                        lastRenderedMsgIds = ArrayList(nextVisible.map { it.id })
                        for (m in nextVisible) seenRenderedIds.add(m.id)
                        val addedRows = (displayRows.size - oldRowCount).coerceAtLeast(0)
                        chatAdapter.notifyDataSetChanged()
                        chatList.setSelectionFromTop(anchorPos + addedRows, anchorTop)
                        chatList.post { isLoadingEarlierMsgs = false }
                    }
                }
            }
        })

        // BOTH-SIDE & SINGLE-SIDE CHAT WALLPAPER PICKER SHEET (LIVE PREVIEW + GALLERY + 10 PRESETS + DIMNESS!)
        openChatWallpaperPickerSheet = { uiCtx.openChatWallpaperPickerSheet() }

        // PRO CHAT BUBBLE STYLE & BOTH-SIDE CUSTOM COLOR STUDIO (LIVE MINI-CHAT PREVIEW + SYNC!)
        openChatBubbleStylePickerSheet = { uiCtx.openChatBubbleStylePickerSheet() }

        // SYNCED BOTH-SIDES DUAL CHAT FONT PICKER SHEET (English Latin + हिंदी Devanagari Simultaneously!)
        openChatFontPickerSheet = { uiCtx.openChatFontPickerSheet() }

        // TELEGRAM-EXACT IN-CHAT SEARCH ENGINE (Show as List / Show as Chat + Date Filter + Floating Up/Down Arrows!)
        var activeSearchHighlightedRow: View? = null
        var clearSearchHighlightTask: Runnable? = null
        var searchDebounceTask: Runnable? = null
        val myAvatarUrlForSearch = (try { PrefsManager(activity).devPhotoUri?.trim().orEmpty() } catch (_: Throwable) { "" }).ifBlank { resolveMyPhotoUrl(activity) }
        val searchListFmtShort = SimpleDateFormat("MMM d", Locale.ENGLISH)
        val searchListFmtFull = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH)

        fun formatShortSearchDate(tsMs: Long): String {
            val calNow = Calendar.getInstance()
            val calMsg = Calendar.getInstance().apply { timeInMillis = tsMs }
            return when {
                calNow.get(Calendar.YEAR) == calMsg.get(Calendar.YEAR) &&
                    calNow.get(Calendar.DAY_OF_YEAR) == calMsg.get(Calendar.DAY_OF_YEAR) -> formatChatClockTime(tsMs)
                calNow.get(Calendar.YEAR) == calMsg.get(Calendar.YEAR) -> searchListFmtShort.format(Date(tsMs))
                else -> searchListFmtFull.format(Date(tsMs))
            }
        }

        fun buildHighlightedSnippet(raw: String, qLower: String): CharSequence {
            val clean = raw.replace('\n', ' ').trim()
            if (qLower.isBlank() || clean.isBlank()) return clean
            val sp = SpannableString(clean)
            val low = clean.lowercase(Locale.ENGLISH)
            val hlCol = if (isLight) ACCENT_BLUE else Color.parseColor("#60A5FA")
            var idx = low.indexOf(qLower)
            while (idx >= 0) {
                val end = (idx + qLower.length).coerceAtMost(clean.length)
                sp.setSpan(ForegroundColorSpan(hlCol), idx, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sp.setSpan(StyleSpan(Typeface.BOLD), idx, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                idx = low.indexOf(qLower, end)
            }
            return sp
        }

        val searchListAdapter = object : android.widget.BaseAdapter() {
            override fun getCount(): Int = searchMatchMsgs.size
            override fun getItem(position: Int): Any = searchMatchMsgs[position]
            override fun getItemId(position: Int): Long = searchMatchMsgs[position].id.hashCode().toLong() and 0x7FFFFFFFL
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val m = searchMatchMsgs[position]
                val isAiM = m.isAiReply || m.senderUid == "__nova_ai__"
                val isMineM = !isAiM && m.senderUid == myUid
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(8), dp(10), dp(8), dp(10))
                    layoutParams = android.widget.AbsListView.LayoutParams(
                        android.widget.AbsListView.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }
                val av = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(v: View, o: Outline) { o.setOval(0, 0, v.width, v.height) }
                    }
                    clipToOutline = true
                }
                when {
                    isAiM -> av.setImageDrawable(NovaAiAssistant.createNovaAiEmblemDrawable())
                    isMineM && myAvatarUrlForSearch.isNotBlank() -> {
                        val myModel: Any = when {
                            myAvatarUrlForSearch.startsWith("http", ignoreCase = true) -> myAvatarUrlForSearch
                            myAvatarUrlForSearch.startsWith("content://", ignoreCase = true) || myAvatarUrlForSearch.startsWith("file://", ignoreCase = true) -> Uri.parse(myAvatarUrlForSearch)
                            else -> java.io.File(myAvatarUrlForSearch)
                        }
                        Glide.with(activity).load(myModel).override(96, 96).centerCrop().into(av)
                    }
                    !isMineM && friend.photoUrl.startsWith("http") -> Glide.with(activity).load(friend.photoUrl).override(96, 96).centerCrop().into(av)
                    else -> {
                        av.setBackgroundColor(if (isMineM) ACCENT_BLUE else Color.parseColor("#334155"))
                        av.setImageDrawable(FzGlyph("user_avatar", Color.WHITE))
                    }
                }
                val txtCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val topR = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                }
                topR.addView(TextView(activity).apply {
                    text = resolveReplySenderLabel(m)
                    setTextColor(colTextPrimary()); textSize = 14.4f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                })
                topR.addView(TextView(activity).apply {
                    text = formatShortSearchDate(m.tsMs)
                    setTextColor(colTextSub()); textSize = 11.4f
                })
                txtCol.addView(topR)
                val previewStr = m.text.takeIf { it.isNotBlank() } ?: resolveReplyPreviewLine(m)
                txtCol.addView(TextView(activity).apply {
                    text = buildHighlightedSnippet(previewStr, activeSearchQueryText)
                    setTextColor(colTextSub()); textSize = 13.2f
                    maxLines = 2; ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(2), 0, 0)
                })
                row.addView(av)
                row.addView(txtCol)
                val wrap = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(row)
                    addView(View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply { marginStart = dp(64) }
                        setBackgroundColor(if (isLight) Color.parseColor("#120F172A") else Color.parseColor("#14FFFFFF"))
                    })
                }
                return wrap
            }
        }
        searchResultsListView.adapter = searchListAdapter

        fun clearActiveSearchRowHighlight() {
            clearSearchHighlightTask?.let { mainHandler.removeCallbacks(it) }
            clearSearchHighlightTask = null
            activeSearchHighlightedRow?.background = null
            activeSearchHighlightedRow = null
        }

        fun syncSearchChromeUi() {
            val hasFilter = activeSearchQueryText.isNotEmpty() || activeSearchDateBucket != null
            val cnt = searchMatchIds.size
            btnSrClear.visibility = if (etChatSearch.text?.isNotEmpty() == true) View.VISIBLE else View.GONE

            // Date chip under search header
            if (chatSearchActive && activeSearchDateBucket != null) {
                tvSrDateChipLbl.text = activeSearchDateLabel.ifBlank { "Filtered Date" }
                searchDateChipRow.visibility = View.VISIBLE
            } else {
                searchDateChipRow.visibility = View.GONE
            }
            val hasDateF = activeSearchDateBucket != null
            btnSrCalendar.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (hasDateF) Color.argb(42, 56, 189, 248) else colIconPillBg())
                if (hasDateF) setStroke(dp(1), Color.parseColor("#8838BDF8"))
            }
            ivSrCalendar.setImageDrawable(FzGlyph("calendar_search", if (hasDateF) ACCENT_SKY else colIconTint()))

            if (!chatSearchActive) {
                searchListOverlay.visibility = View.GONE
                searchNavStack.visibility = View.GONE
                searchBottomDock.visibility = View.GONE
                floatingBottomWrap.visibility = View.VISIBLE
                syncBottomDockInsets()
                updateMsgListBottomPadding()
                return
            }

            headerMergedCard.visibility = View.GONE
            pinnedBanner.visibility = View.GONE
            headerPinDivider.visibility = View.GONE
            floatingBottomWrap.visibility = View.GONE
            searchBottomDock.visibility = View.VISIBLE
            btnSrToggleView.text = if (chatSearchListMode) "Show as Chat" else "Show as List"
            btnSrToggleView.visibility = if (hasFilter && cnt > 0) View.VISIBLE else View.GONE

            if (chatSearchListMode && hasFilter) {
                searchListOverlay.visibility = View.VISIBLE
                searchNavStack.visibility = View.GONE
                tvSearchListEmpty.visibility = if (cnt == 0) View.VISIBLE else View.GONE
                tvSrStats.text = if (cnt == 1) "1 result" else "$cnt results"
            } else {
                searchListOverlay.visibility = View.GONE
                searchNavStack.visibility = if (hasFilter && cnt > 0) View.VISIBLE else View.GONE
                tvSrStats.text = when {
                    !hasFilter -> "${getLocalMessagesWith(activity, fKey).size} msgs"
                    cnt == 0 -> "No results"
                    else -> {
                        val dispNum = (cnt - searchMatchCursor).coerceIn(1, cnt)
                        "$dispNum of $cnt"
                    }
                }
            }
            syncBottomDockInsets()
            updateMsgListBottomPadding()
        }

        fun jumpToSearchMatch(index: Int) {
            if (searchMatchIds.isEmpty()) {
                syncSearchChromeUi()
                return
            }
            clearActiveSearchRowHighlight()
            val safeIdx = index.coerceIn(0, searchMatchIds.lastIndex)
            searchMatchCursor = safeIdx
            val targetId = searchMatchIds[safeIdx]
            val allNow = getLocalMessagesWith(activity, fKey)
            val totalMsgs = allNow.size
            syncSearchChromeUi()
            var pos = findDisplayPosForMsgId(targetId)
            if (pos < 0) {
                val posInAll = allNow.indexOfFirst { it.id == targetId }
                val needed = if (posInAll >= 0) (allNow.size - posInAll + 8) else totalMsgs
                visibleMsgLimit = needed.coerceAtLeast(visibleMsgLimit)
                hasCompletedInitialRender = false
                renderChatMessages(false)
                pos = findDisplayPosForMsgId(targetId)
            }
            if (pos >= 0) {
                val finalPos = pos
                chatList.setSelectionFromTop(finalPos, dp(124))
                chatList.post {
                    findVisibleRowViewForPos(finalPos, targetId)?.let { rowV ->
                        activeSearchHighlightedRow = rowV
                        rowV.background = GradientDrawable().apply {
                            cornerRadius = dp(14).toFloat()
                            setColor(Color.parseColor("#44FACC15"))
                        }
                        val clr = Runnable {
                            if (dlg.isShowing && activeSearchHighlightedRow === rowV) {
                                rowV.background = null
                                activeSearchHighlightedRow = null
                            }
                        }
                        clearSearchHighlightTask = clr
                        mainHandler.postDelayed(clr, 1600L)
                    }
                }
            }
        }

        fun runChatSearch(queryRaw: String) {
            clearActiveSearchRowHighlight()
            val allNow = getLocalMessagesWith(activity, fKey)
            val q = queryRaw.trim().lowercase(Locale.ENGLISH)
            val prevQ = activeSearchQueryText
            activeSearchQueryText = q
            searchMatchIds.clear()
            searchMatchMsgs.clear()
            searchMatchCursor = -1

            val dateF = activeSearchDateBucket
            if (q.isEmpty() && dateF == null) {
                chatSearchListMode = false
                searchListAdapter.notifyDataSetChanged()
                if (prevQ.isNotEmpty()) renderChatMessages(false)
                syncSearchChromeUi()
                return
            }
            for (m in allNow) {
                if (m.isSystemMsg) continue
                if (dateF != null && chatDayBucket(m.tsMs) != dateF) continue
                if (q.isNotEmpty()) {
                    val hay = "${m.text} ${m.songTitle} ${m.mediaFileName} ${m.roomInviteName}".lowercase(Locale.ENGLISH)
                    if (!hay.contains(q)) continue
                }
                searchMatchIds.add(m.id)
                searchMatchMsgs.add(m)
            }
            // Show newest match first in List view (exact Telegram order!)
            searchMatchMsgs.reverse()
            searchListAdapter.notifyDataSetChanged()
            renderChatMessages(false)
            if (searchMatchIds.isEmpty()) {
                syncSearchChromeUi()
            } else if (chatSearchListMode) {
                searchMatchCursor = searchMatchIds.lastIndex
                syncSearchChromeUi()
            } else {
                jumpToSearchMatch(searchMatchIds.lastIndex)
            }
        }

        searchResultsListView.setOnItemClickListener { _, _, position, _ ->
            val picked = searchMatchMsgs.getOrNull(position) ?: return@setOnItemClickListener
            val idxInIds = searchMatchIds.indexOf(picked.id)
            chatSearchListMode = false
            try {
                val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.hideSoftInputFromWindow(etChatSearch.windowToken, 0)
            } catch (_: Throwable) {}
            if (idxInIds >= 0) {
                jumpToSearchMatch(idxInIds)
            } else {
                syncSearchChromeUi()
                jumpToAndHighlightQuotedMessage(picked.id, "", false)
            }
        }

        fun openChatDateFilterSheet() = uiCtx.openChatDateFilterSheet()

        enterChatSearchMode = {
            chatSearchActive = true
            chatSearchActiveRef = true
            chatSearchListMode = false
            activeSearchDateBucket = null
            activeSearchDateLabel = ""
            if (emojiTrayOpen) setEmojiTrayVisible(false)
            headerMergedCard.visibility = View.GONE
            agreementBanner.visibility = View.GONE
            headerLyricsDivider.visibility = View.GONE
            pinnedBanner.visibility = View.GONE
            roomLyricsBanner.visibility = View.GONE
            headerPinDivider.visibility = View.GONE
            multiSelectHeader.visibility = View.GONE
            chatSearchHeader.visibility = View.VISIBLE
            etChatSearch.setText("")
            syncSearchChromeUi()
            syncUnreadReactionFab()
            etChatSearch.requestFocus()
            try {
                val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showSoftInput(etChatSearch, InputMethodManager.SHOW_IMPLICIT)
            } catch (_: Throwable) {}
        }

        exitChatSearchMode = {
            if (chatSearchActive) {
                searchDebounceTask?.let { mainHandler.removeCallbacks(it) }
                clearActiveSearchRowHighlight()
                chatSearchActive = false
                chatSearchActiveRef = false
                chatSearchListMode = false
                activeSearchDateBucket = null
                activeSearchDateLabel = ""
                val hadQuery = activeSearchQueryText.isNotEmpty()
                activeSearchQueryText = ""
                searchMatchIds.clear()
                searchMatchMsgs.clear()
                searchListAdapter.notifyDataSetChanged()
                searchMatchCursor = -1
                syncUnreadReactionFab()
                chatSearchHeader.visibility = View.GONE
                headerMergedCard.visibility = if (multiSelectActive) View.GONE else View.VISIBLE
                syncSearchChromeUi()
                refreshAgreementBannerCb?.invoke()
                syncLiveRoomLyricsCb?.invoke()
                if (!agreementBannerActive && !roomLyricsActive) refreshPinnedBanner(keepCursor = true)
                if (hadQuery) renderChatMessages(false)
                try {
                    val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.hideSoftInputFromWindow(etChatSearch.windowToken, 0)
                } catch (_: Throwable) {}
            }
        }

        btnSearchChat.setOnClickListener { enterChatSearchMode() }
        btnSrClose.setOnClickListener { exitChatSearchMode() }
        btnSrClear.setOnClickListener {
            etChatSearch.setText("")
            etChatSearch.requestFocus()
        }
        searchDateChipRow.setOnClickListener {
            activeSearchDateBucket = null
            activeSearchDateLabel = ""
            runChatSearch(etChatSearch.text?.toString().orEmpty())
        }
        btnSrCalendar.setOnClickListener { openChatDateFilterSheet() }
        btnSrToggleView.setOnClickListener {
            if (searchMatchIds.isEmpty()) return@setOnClickListener
            chatSearchListMode = !chatSearchListMode
            if (chatSearchListMode) {
                try {
                    val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.hideSoftInputFromWindow(etChatSearch.windowToken, 0)
                } catch (_: Throwable) {}
            }
            syncSearchChromeUi()
        }
        btnSrPrev.setOnClickListener {
            if (searchMatchIds.isNotEmpty()) {
                val prev = if (searchMatchCursor <= 0) searchMatchIds.lastIndex else searchMatchCursor - 1
                jumpToSearchMatch(prev)
            }
        }
        btnSrNext.setOnClickListener {
            if (searchMatchIds.isNotEmpty()) {
                val nxt = if (searchMatchCursor >= searchMatchIds.lastIndex) 0 else searchMatchCursor + 1
                jumpToSearchMatch(nxt)
            }
        }
        etChatSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                if (!chatSearchActive) return
                btnSrClear.visibility = if (!s.isNullOrEmpty()) View.VISIBLE else View.GONE
                searchDebounceTask?.let { mainHandler.removeCallbacks(it) }
                val qText = s?.toString().orEmpty()
                val task = Runnable { if (chatSearchActive && dlg.isShowing) runChatSearch(qText) }
                searchDebounceTask = task
                mainHandler.postDelayed(task, 160L)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        // PRO FULL-SCREEN WHATSAPP-STYLE SLIDE-IN FRIEND PROFILE VIEW (Zero bottom sheet — enters full contact screen!)
        openInChatFriendProfileInfo = { uiCtx.openInChatFriendProfileInfo() }

        var isApplyingInputEmojis = false
        var lastTypingPushMs = 0L
        var clearTypingTask: Runnable? = null
        var saveDraftTask: Runnable? = null

        // PHASE 3: RESTORE AUTO-SAVED DRAFT IMMEDIATELY ON CHAT OPEN
        val initialDraft = getChatDraftFor(activity, friend.uid)
        if (initialDraft.isNotBlank()) {
            suppressTypingWatcher = true
            try {
                etMsg.setText(initialDraft)
                etMsg.text?.let { applyCustomEmojisToEditable(activity, it, dp(24), dp(1)) }
                etMsg.setSelection(etMsg.text?.length ?: 0)
            } finally {
                suppressTypingWatcher = false
            }
        }
        syncComposerActionGlyph()

        etMsg.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                syncComposerActionGlyph()
                if (suppressTypingWatcher) return
                clearTypingTask?.let { mainHandler.removeCallbacks(it) }
                saveDraftTask?.let { mainHandler.removeCallbacks(it) }
                val draftNow = s?.toString().orEmpty()
                val dTask = Runnable { setChatDraftFor(activity, friend.uid, draftNow) }
                saveDraftTask = dTask
                mainHandler.postDelayed(dTask, 350L)

                val hasTxt = !s.isNullOrBlank()
                (composerUnifiedCard.background as? GradientDrawable)?.setStroke(
                    dp(1),
                    when {
                        activeEditTarget != null -> Color.parseColor("#7738BDF8")
                        hasTxt -> Color.parseColor("#663B82F6")
                        else -> colHeaderStroke()
                    }
                )
                val rawStr = s?.toString().orEmpty()
                val selIdx = etMsg.selectionStart.coerceIn(0, rawStr.length)
                val beforeCursor = rawStr.substring(0, selIdx)
                val lastWord = beforeCursor.substringAfterLast(' ').substringAfterLast('\n')
                val showAiPill = lastWord.startsWith("@") &&
                    !lastWord.equals("@novaai", ignoreCase = true) &&
                    "@novaai".startsWith(lastWord.lowercase(Locale.ENGLISH))
                aiMentionSuggestPill.visibility = if (showAiPill) View.VISIBLE else View.GONE
                val showMdPill = !showAiPill && hasMarkdownSyntaxForPrompt(rawStr)
                if (showMdPill) {
                    styleMarkdownTogglePill()
                    if (markdownTogglePill.visibility != View.VISIBLE) {
                        markdownTogglePill.visibility = View.VISIBLE
                        markdownTogglePill.alpha = 0f
                        markdownTogglePill.translationY = dp(12).toFloat()
                        markdownTogglePill.animate().alpha(1f).translationY(0f).setDuration(145L).setInterpolator(DecelerateInterpolator()).start()
                        updateMsgListBottomPadding()
                    }
                } else {
                    markdownEnabledForDraft = false
                    if (markdownTogglePill.visibility != View.GONE) {
                        markdownTogglePill.visibility = View.GONE
                        updateMsgListBottomPadding()
                    }
                }
                if (showAiPill) hideEmojiStickerSuggestions() else refreshEmojiStickerSuggestions(rawStr)

                if (hasTxt) {
                    val now = System.currentTimeMillis()
                    if (now - lastTypingPushMs > 2500L) {
                        lastTypingPushMs = now
                        setEphemeralTypingSignal(activity, friend.uid, true)
                    }
                    val clr = Runnable { setEphemeralTypingSignal(activity, friend.uid, false) }
                    clearTypingTask = clr
                    mainHandler.postDelayed(clr, 3600L)
                } else {
                    setEphemeralTypingSignal(activity, friend.uid, false)
                }
            }
            override fun afterTextChanged(s: Editable?) {
                if (s == null || isApplyingInputEmojis) return
                // Fast-path: skip span work if no emoji characters exist -> ZERO @NovaAI keyboard/IME glitch!
                if (!containsPossibleEmojiChar(s)) return
                isApplyingInputEmojis = true
                try {
                    applyCustomEmojisToEditable(activity, s, dp(24), dp(1)) {
                        val curEditable = etMsg.text
                        if (dlg.isShowing && curEditable != null && !isApplyingInputEmojis && containsPossibleEmojiChar(curEditable)) {
                            isApplyingInputEmojis = true
                            try { applyCustomEmojisToEditable(activity, curEditable, dp(24), dp(1)) } catch (_: Throwable) {} finally { isApplyingInputEmojis = false }
                        }
                    }
                } catch (_: Throwable) {
                } finally {
                    isApplyingInputEmojis = false
                }
            }
        })

        // PHASE 4A: VOICE RECORDING LIFECYCLE (HOLD-TO-RECORD + SLIDE-TO-CANCEL + TAP HANDS-FREE!)
        val voiceRecTickRunnable = object : Runnable {
            override fun run() {
                if (!dlg.isShowing || !voiceRecorder.isRecording) return
                voiceRecorder.sampleAmplitudeNormalized()
                val elapsed = voiceRecorder.getElapsedMs()
                tvRecTimer.text = formatVoiceDurationShort(elapsed)
                liveRecWaveform.bars = voiceRecorder.getRecentSamples(26)
                recDot.alpha = if ((elapsed / 420L) % 2L == 0L) 1f else 0.25f
                mainHandler.postDelayed(this, 75L)
            }
        }
        fun exitVoiceRecUi() {
            mainHandler.removeCallbacks(voiceRecTickRunnable)
            voiceRecLocked = false
            voiceRecBar.visibility = View.GONE
            voiceRecBar.translationX = 0f
            composerUnifiedCard.visibility = View.VISIBLE
            updateMsgListBottomPadding()
        }
        fun finishAndSendVoiceRec() {
            val res = voiceRecorder.stopAndFinish()
            exitVoiceRecUi()
            if (res == null) {
                Toast.makeText(activity, "Voice message too short", Toast.LENGTH_SHORT).show()
                return
            }
            val (audioF, durMs, waveCsv) = res
            val rRef = activeReplyTarget
            val rQ = activeReplyCustomQuote
            if (rRef != null || rQ != null) setReplyTarget(null, openKeyboard = false)
            playChatSoundFx(activity, isSend = true)
            uploadAndSendVoiceNoteToFriend(
                activity = activity,
                friend = friend,
                audioFile = audioF,
                durationMs = durMs,
                waveformCsv = waveCsv,
                replyToId = rRef?.id.orEmpty(),
                replyToSender = rRef?.let { resolveReplySenderLabel(it) }.orEmpty(),
                replyToPreview = rQ ?: rRef?.let { resolveReplyPreviewLine(it) }.orEmpty(),
                replyIsQuote = rQ != null
            )
        }
        fun startVoiceRecordingNow(): Boolean {
            val hasMic = ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (!hasMic) {
                ActivityCompat.requestPermissions(activity, arrayOf(Manifest.permission.RECORD_AUDIO), 4901)
                Toast.makeText(activity, "Please allow Microphone permission for voice messages", Toast.LENGTH_SHORT).show()
                return false
            }
            stopVoicePlayback()
            if (!voiceRecorder.start()) {
                Toast.makeText(activity, "Microphone busy or unavailable", Toast.LENGTH_SHORT).show()
                return false
            }
            prewarmCloudinaryUploadConnectionAsync()
            voiceRecLocked = false
            voiceRecCancelledBySwipe = false
            tvRecTimer.text = "0:00"
            tvRecHint.text = "Slide < Cancel"
            tvRecHint.visibility = View.VISIBLE
            btnRecSend.visibility = View.GONE
            liveRecWaveform.bars = IntArray(26) { 16 }
            composerUnifiedCard.visibility = View.GONE
            voiceRecBar.visibility = View.VISIBLE
            voiceRecBar.translationX = 0f
            updateMsgListBottomPadding()
            mainHandler.removeCallbacks(voiceRecTickRunnable)
            mainHandler.post(voiceRecTickRunnable)
            return true
        }
        btnRecCancel.setOnClickListener {
            voiceRecorder.cancel()
            exitVoiceRecUi()
            Toast.makeText(activity, "Voice recording cancelled", Toast.LENGTH_SHORT).show()
        }
        btnRecSend.setOnClickListener { finishAndSendVoiceRec() }

        btnSend.setOnTouchListener { v, ev ->
            val hasTxt = activeEditTarget != null || etMsg.text?.toString()?.trim()?.isNotEmpty() == true
            if (hasTxt) {
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        v.animate().cancel()
                        v.animate().scaleX(0.85f).scaleY(0.85f).setDuration(65L).setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().cancel()
                        v.animate().scaleX(1f).scaleY(1f).setDuration(155L).setInterpolator(OvershootInterpolator(1.75f)).start()
                    }
                }
                return@setOnTouchListener false
            }
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    voiceRecStartDownMs = System.currentTimeMillis()
                    voiceRecDownX = ev.rawX
                    voiceRecDownY = ev.rawY
                    if (startVoiceRecordingNow()) {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!voiceRecorder.isRecording || voiceRecLocked) return@setOnTouchListener true
                    val dx = ev.rawX - voiceRecDownX
                    val dy = ev.rawY - voiceRecDownY
                    if (dx < -dp(92)) {
                        voiceRecCancelledBySwipe = true
                        voiceRecorder.cancel()
                        exitVoiceRecUi()
                        Toast.makeText(activity, "Recording cancelled", Toast.LENGTH_SHORT).show()
                    } else if (dy < -dp(58)) {
                        voiceRecLocked = true
                        tvRecHint.visibility = View.GONE
                        btnRecSend.visibility = View.VISIBLE
                        voiceRecBar.translationX = 0f
                        Toast.makeText(activity, "Hands-free recording locked", Toast.LENGTH_SHORT).show()
                    } else if (dx < 0f) {
                        voiceRecBar.translationX = dx * 0.45f
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                    if (!voiceRecorder.isRecording || voiceRecCancelledBySwipe) return@setOnTouchListener true
                    val heldMs = System.currentTimeMillis() - voiceRecStartDownMs
                    if (heldMs < 380L && !voiceRecLocked) {
                        voiceRecLocked = true
                        tvRecHint.visibility = View.GONE
                        btnRecSend.visibility = View.VISIBLE
                        voiceRecBar.translationX = 0f
                    } else if (!voiceRecLocked) {
                        finishAndSendVoiceRec()
                    }
                    true
                }
                else -> false
            }
        }

        btnSend.setOnClickListener {
            val txt = etMsg.text.toString().trim()
            if (txt.isEmpty()) return@setOnClickListener
            val editTarget = activeEditTarget
            if (editTarget != null) {
                val origText = editTarget.text
                cancelInlineEditMessage(restoreDraft = true)
                if (txt != origText) {
                    editLocalAndBridgeMessage(activity, friend.uid, editTarget.id, txt)
                    playChatSoundFx(activity, isSend = true)
                }
                return@setOnClickListener
            }
            val replyRef = activeReplyTarget
            val replyQuoteOnly = activeReplyCustomQuote
            if (replyRef != null || activeReplyCustomQuote != null) {
                setReplyTarget(null, openKeyboard = false)
            }
            val useMdForThisSend = markdownEnabledForDraft && hasMarkdownSyntaxForPrompt(txt)
            markdownEnabledForDraft = false
            if (markdownTogglePill.visibility == View.VISIBLE) {
                markdownTogglePill.visibility = View.GONE
            }
            if (aiMentionSuggestPill.visibility == View.VISIBLE) {
                aiMentionSuggestPill.visibility = View.GONE
            }
            hideEmojiStickerSuggestions()
            saveDraftTask?.let { mainHandler.removeCallbacks(it) }
            setChatDraftFor(activity, friend.uid, "")
            suppressTypingWatcher = true
            try {
                etMsg.text?.clear()
                syncComposerActionGlyph()
            } finally {
                suppressTypingWatcher = false
            }
            composerUnifiedCard.post { if (dlg.isShowing && !isClosingChat) syncComposerMergedChrome(focusedStroke = false) }
            val sentMsg = sendDirectMessageToFriend(
                ctx = activity,
                friend = friend,
                text = txt,
                song = null,
                replyToId = replyRef?.id.orEmpty(),
                replyToSender = replyRef?.let { resolveReplySenderLabel(it) }.orEmpty(),
                replyToPreview = replyQuoteOnly ?: replyRef?.let { resolveReplyPreviewLine(it) }.orEmpty(),
                replyIsQuote = replyQuoteOnly != null,
                skipOpenChatNotify = true,
                useMarkdown = useMdForThisSend
            )
            // True O(1) direct bubble append + 144Hz GPU RenderThread glide!
            appendSentRowDirectO1(sentMsg)
            // Defer audio + typing-off signal 1 frame so tap frame stays 100% pure UI!
            rootFrame.post {
                playChatSoundFx(activity, isSend = true)
                setEphemeralTypingSignal(activity, friend.uid, false)
            }

            val repliedToNovaAi = replyRef != null && (replyRef.isAiReply || replyRef.senderUid == "__nova_ai__")
            val mentionQuery = NovaAiAssistant.extractNovaAiMentionQuery(txt)
            val aiQuery = when {
                mentionQuery != null -> mentionQuery
                repliedToNovaAi -> {
                    val refSnippet = replyRef?.text?.trim()?.take(180).orEmpty()
                    if (refSnippet.isNotBlank()) "[Replying to Nova AI: \"$refSnippet\"]\n$txt" else txt
                }
                else -> null
            }
            if (aiQuery != null && !aiIsThinkingInFriendChat) {
                aiIsThinkingInFriendChat = true
                syncTypingBanner()
                val recentHist = getLocalMessagesWith(activity, fKey).takeLast(8).map { m ->
                    val role = if (m.isAiReply || m.senderUid == "__nova_ai__") "assistant" else "user"
                    NovaAiChatTurn(role, m.text)
                }
                NovaAiAssistant.askAssistant(
                    context = activity,
                    userMessage = aiQuery,
                    history = recentHist,
                    attachedTrack = null
                ) { reply ->
                    aiIsThinkingInFriendChat = false
                    syncTypingBanner()
                    playChatSoundFx(activity, isSend = false)
                    sendAiReplyMessageInFriendChat(activity, friend, reply)
                    if (reply.action == "PLAY_SONG" && reply.songs.isNotEmpty()) {
                        handleChatSongToggle(reply.songs.first())
                    }
                }
            }
        }

        val typingRef: DatabaseReference? = getChatTypingRef(chatKey, friend.uid)
        val typingListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val ts = (snapshot.value as? Number)?.toLong() ?: 0L
                val isTyping = ts > 0L && (System.currentTimeMillis() - ts) < 6500L
                mainHandler.post {
                    if (dlg.isShowing) {
                        friendIsTypingLive = isTyping
                        syncTypingBanner()
                    }
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        val deferredNetSync = Runnable {
            if (!dlg.isShowing || activity.isFinishing || activity.isDestroyed) return@Runnable
            typingRef?.addValueEventListener(typingListener)
            markChatReadWith(activity, friend.uid)
            attachEphemeralChatBridgeListener(activity)
            forcePullChatInboxOnce(activity)
            retryUnsentMessagesFor(activity, friend.uid)
            observeFriendProfile(friend.uid)
            fetchFriendProfileOnce(friend.uid)
            pushMyProfileAndPresence(activity, force = true)
        }
        mainHandler.postDelayed(deferredNetSync, 220L)

        val profileLiveListener: (String) -> Unit = { updatedUid ->
            if (updatedUid == friend.uid || safeKey(updatedUid) == fKey) {
                mainHandler.post { refreshFriendHeaderStatus() }
            }
        }
        profileChangeListeners.add(profileLiveListener)

        val presenceHeartbeat = object : Runnable {
            override fun run() {
                if (!dlg.isShowing) return
                refreshFriendHeaderStatus()
                touchMyPresenceNow(activity)
                if (isAppInForeground) {
                    forcePullChatInboxOnce(activity)
                    retryUnsentMessagesFor(activity, friend.uid)
                }
                mainHandler.postDelayed(this, 18_000L)
            }
        }
        mainHandler.postDelayed(presenceHeartbeat, 18_000L)

        val liveRoomLyricsPoll = object : Runnable {
            override fun run() {
                if (!dlg.isShowing || isClosingChat) return
                syncLiveRoomLyricsCb?.invoke()
                mainHandler.postDelayed(this, 2400L)
            }
        }
        mainHandler.postDelayed(liveRoomLyricsPoll, 380L)

        val agreementSyncListener: (String) -> Unit = { changedKey ->
            if (changedKey == fKey && dlg.isShowing && !isClosingChat) {
                agreementUiVersion++
                refreshAgreementBannerCb?.invoke()
                rowViewCache.evictAll()
                renderChatMessages(false)
            }
        }
        chatAgreementListeners.add(agreementSyncListener)

        val agreementClockPoll = object : Runnable {
            override fun run() {
                if (!dlg.isShowing || isClosingChat) return
                refreshAgreementBannerCb?.invoke()
                mainHandler.postDelayed(this, 15_000L)
            }
        }
        mainHandler.postDelayed(agreementClockPoll, 260L)

        val mediaProgListener: (String, Int, String) -> Unit = { mid, pct, lbl ->
            renderedProgressRings[mid]?.let { (box, ring, tv) ->
                ring.progress = pct
                if (tv.tag == "live_pct_meta") {
                    tv.text = if (lbl.isNotBlank()) "$pct% • $lbl" else "$pct%"
                } else if (lbl.isNotBlank()) {
                    tv.text = lbl
                }
                (box.tag as? View)?.let { fillV ->
                    fillV.pivotX = 0f
                    fillV.scaleX = (pct.coerceIn(4, 100) / 100f)
                }
            }
        }
        mediaProgressListeners.add(mediaProgListener)

        val fontSyncListener: (String, String) -> Unit = { changedKey, newFontKey ->
            if (changedKey == fKey && dlg.isShowing) {
                activeChatFontKey = newFontKey
                activeChatTypeface = resolveChatTypeface(activity, newFontKey)
                etMsg.typeface = activeChatTypeface
                roomLyricsKineticView.setTypeface(activeChatTypeface)
                hasCompletedInitialRender = false
                renderChatMessages(false)
            }
        }
        chatFontChangeListeners.add(fontSyncListener)

        val fontSizeSyncListener: (String, Float) -> Unit = { changedKey, newSize ->
            if (changedKey == fKey && dlg.isShowing) {
                activeChatFontSizeSp = newSize
                rowViewCache.evictAll()
                hasCompletedInitialRender = false
                renderChatMessages(false)
            }
        }
        chatFontSizeChangeListeners.add(fontSizeSyncListener)

        val birthdayShowListener: (String, NovaBirthdaySurpriseEngine.LiveShowPayload) -> Unit = { changedKey, payload ->
            if (changedKey == fKey && dlg.isShowing && !isClosingChat) {
                NovaBirthdaySurpriseEngine.launchBirthdayCelebrationShow(activity, friend, payload, rootFrame)
            }
        }
        NovaBirthdaySurpriseEngine.birthdayShowLaunchListeners.add(birthdayShowListener)
        NovaBirthdaySurpriseEngine.syncFeatureAccessFromCloudAsync(activity)
        mainHandler.postDelayed({
            if (dlg.isShowing && !isClosingChat) {
                NovaBirthdaySurpriseEngine.consumePendingLiveShowFor(fKey)?.let { pendingShow ->
                    NovaBirthdaySurpriseEngine.launchBirthdayCelebrationShow(activity, friend, pendingShow, rootFrame)
                }
            }
        }, 420L)

        fun applyChatScreenshotFlag(blocked: Boolean) {
            if (!dlg.isShowing) return
            if (blocked) dlg.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            else dlg.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        val ssSyncListener: (String, Boolean) -> Unit = { changedKey, blocked ->
            if (changedKey == fKey && dlg.isShowing) {
                applyChatScreenshotFlag(blocked)
            }
        }
        chatScreenshotListeners.add(ssSyncListener)

        val pinSyncListener: (String, String) -> Unit = { changedKey, _ ->
            if (changedKey == fKey && dlg.isShowing) {
                refreshPinnedBanner()
            }
        }
        chatPinListeners.add(pinSyncListener)

        val wallpaperSyncListener: (String, ChatWallpaperConfig) -> Unit = { changedKey, newCfg ->
            if (changedKey == fKey && dlg.isShowing) {
                wallpaperView.wallpaperConfig = newCfg
            }
        }
        chatWallpaperListeners.add(wallpaperSyncListener)

        val bubbleStyleSyncListener: (String, ChatBubbleConfig) -> Unit = { changedKey, newCfg ->
            if (changedKey == fKey && dlg.isShowing) {
                activeChatBubbleCfg = newCfg
                syncHeaderMergedChrome()
                syncComposerMergedChrome()
                refreshChatChromeBlur(true)
                rowViewCache.evictAll()
                hasCompletedInitialRender = false
                renderChatMessages(false)
            }
        }
        chatBubbleStyleListeners.add(bubbleStyleSyncListener)

        val iosEmojiReadyListener: () -> Unit = {
            if (dlg.isShowing && !isClosingChat) {
                rowViewCache.evictAll()
                hasCompletedInitialRender = false
                renderChatMessages(false)
                refreshPinnedBanner(keepCursor = true)
                etMsg.text?.let { applyCustomEmojisToEditable(activity, it, dp(24), dp(1)) }
                if (emojiTrayOpen && activeTrayMode == "EMOJI") populateEmojiTray()
            }
        }
        iosEmojiReadyListeners.add(iosEmojiReadyListener)

        val voicePlayUiListener: (String, Boolean, Int, Int, Float) -> Unit = { activeId, playing, posMs, durMs, spd ->
            if (dlg.isShowing) {
                val spdStr = when {
                    spd >= 1.9f -> "2x"
                    spd >= 1.4f -> "1.5x"
                    else -> "1x"
                }
                for ((mid, b) in renderedVoiceRows) {
                    b.tvSpeed.text = spdStr
                    if (mid == activeId) {
                        b.ivPlay.setImageDrawable(FzGlyph(if (playing) "pause" else "play", Color.WHITE))
                        val effDur = durMs.coerceAtLeast(b.totalDurMs.toInt().coerceAtLeast(1))
                        b.wave.progress = (posMs.toFloat() / effDur.toFloat()).coerceIn(0f, 1f)
                        b.tvDur.text = if (playing || posMs > 0) "${formatVoiceDurationShort(posMs.toLong())} / ${formatVoiceDurationShort(effDur.toLong())}" else formatVoiceDurationShort(b.totalDurMs)
                    } else {
                        b.ivPlay.setImageDrawable(FzGlyph("play", Color.WHITE))
                        if (b.wave.progress != 0f) b.wave.progress = 0f
                        b.tvDur.text = formatVoiceDurationShort(b.totalDurMs)
                    }
                }
            }
        }
        voicePlaybackListeners.add(voicePlayUiListener)

        fun consumeVisibleUnreadReactionsNow(): Boolean {
            if (!dlg.isShowing || isClosingChat || !isAppInForeground || chatSearchActive || multiSelectActive) return false
            val pendingReacts = getUnreadReactionMsgIdsFor(friend.uid)
            if (pendingReacts.isEmpty() || displayRows.isEmpty()) return false
            var consumedAny = false
            val fv = chatList.firstVisiblePosition.coerceAtLeast(0)
            val lv = chatList.lastVisiblePosition.coerceAtMost(displayRows.lastIndex)
            if (chatList.childCount > 0 && fv <= lv) {
                for (p in fv..lv) {
                    if (p !in displayRows.indices) continue
                    val r = displayRows[p]
                    if (r is ChatListRow.MsgRow && pendingReacts.contains(r.msg.id)) {
                        consumeUnreadReactionMsgId(activity, friend.uid, r.msg.id)
                        consumedAny = true
                    }
                }
            }
            // Also auto-clear if user is sitting at bottom and reaction landed on one of the bottom visible messages!
            val nearBottom = chatList.childCount == 0 || lv >= (displayRows.lastIndex - 1)
            if (nearBottom) {
                val startIdx = (displayRows.lastIndex - 6).coerceAtLeast(0)
                for (p in startIdx..displayRows.lastIndex) {
                    val r = displayRows[p]
                    if (r is ChatListRow.MsgRow && pendingReacts.contains(r.msg.id)) {
                        consumeUnreadReactionMsgId(activity, friend.uid, r.msg.id)
                        consumedAny = true
                    }
                }
            }
            return consumedAny
        }

        var pendingChatRenderScheduled = false
        val coalescedChatRenderTask = Runnable {
            pendingChatRenderScheduled = false
            if (!dlg.isShowing || isClosingChat || activity.isFinishing || activity.isDestroyed) return@Runnable
            if (isAppInForeground && (unreadChatCounts[fKey] ?: 0) > 0) {
                markChatReadWith(activity, friend.uid)
            }
            renderChatMessages(true)
            consumeVisibleUnreadReactionsNow()
            syncUnreadReactionFab()
            chatList.post {
                if (dlg.isShowing && !isClosingChat) {
                    if (consumeVisibleUnreadReactionsNow()) syncUnreadReactionFab()
                }
            }
            if (activePinnedIds.isNotEmpty() || getPinnedMessageIdsFor(activity, friend.uid).isNotEmpty()) {
                refreshPinnedBanner()
            }
        }
        val chatListener: (String) -> Unit = { changedKey ->
            if (changedKey == fKey && !pendingChatRenderScheduled) {
                pendingChatRenderScheduled = true
                mainHandler.post(coalescedChatRenderTask)
            }
        }
        activeChatRefreshListeners.add(chatListener)
        val statusTickListener: (String, String, Long, Long, Boolean) -> Unit = { changedKey, mid, delMs, rdMs, sent ->
            if (changedKey == fKey && dlg.isShowing) {
                val p = findDisplayPosForMsgId(mid)
                if (p >= 0) {
                    val r = displayRows[p]
                    if (r is ChatListRow.MsgRow) {
                        displayRows[p] = r.copy(msg = r.msg.copy(deliveredAtMs = delMs, readAtMs = rdMs, sentToCloud = sent))
                    }
                }
                renderedStatusIcons[mid]?.let { (ivStat, onBlue) ->
                    val fakeM = DirectChatMessage(id = mid, senderUid = myUid, text = "", tsMs = 0L, deliveredAtMs = delMs, readAtMs = rdMs, sentToCloud = sent)
                    val (icKind, icCol) = resolveCircleStatus(fakeM, onBlueBubble = onBlue)
                    val sTag = "${icKind}_$icCol"
                    if (ivStat.tag != sTag) {
                        ivStat.tag = sTag
                        ivStat.setImageDrawable(FzGlyph(icKind, icCol))
                    }
                }
            }
        }
        activeChatStatusListeners.add(statusTickListener)
        fun engageLockedChatBlurPrivacy() {
            if (!dlg.isShowing || isClosingChat) return
            if (!isFriendChatLocked(activity, friend.uid)) return
            lockedChatNeedsReauth = true
            try { dlg.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE) } catch (_: Throwable) {}
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try {
                    rootFrame.setRenderEffect(
                        android.graphics.RenderEffect.createBlurEffect(42f, 42f, Shader.TileMode.CLAMP)
                    )
                } catch (_: Throwable) {}
            }
            lockedPrivacyCurtain.visibility = View.VISIBLE
            lockedPrivacyCurtain.alpha = 1f
            try {
                val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.hideSoftInputFromWindow(etMsg.windowToken, 0)
            } catch (_: Throwable) {}
        }

        fun promptLockedChatReauthIfNeeded() {
            if (!lockedChatNeedsReauth || isLockReauthGateShowing || !dlg.isShowing || isClosingChat) return
            if (!isFriendChatLocked(activity, friend.uid)) {
                lockedChatNeedsReauth = false
                applyChatScreenshotFlag(isChatScreenshotBlocked(activity, myUid, friend.uid))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    try { rootFrame.setRenderEffect(null) } catch (_: Throwable) {}
                }
                lockedPrivacyCurtain.visibility = View.GONE
                return
            }
            isLockReauthGateShowing = true
            showChatSecurityGate(
                activity = activity,
                title = "Chat Locked",
                subtitle = "Verify to resume chat with ${friend.name}",
                lightMode = isLight,
                onCancel = {
                    isLockReauthGateShowing = false
                    if (dlg.isShowing && !isClosingChat) {
                        try { dlg.dismiss() } catch (_: Throwable) {}
                    }
                }
            ) {
                isLockReauthGateShowing = false
                lockedChatNeedsReauth = false
                applyChatScreenshotFlag(isChatScreenshotBlocked(activity, myUid, friend.uid))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    try { rootFrame.setRenderEffect(null) } catch (_: Throwable) {}
                }
                lockedPrivacyCurtain.animate().alpha(0f).setDuration(140L).withEndAction {
                    lockedPrivacyCurtain.visibility = View.GONE
                    lockedPrivacyCurtain.alpha = 1f
                }.start()
                if (dlg.isShowing && isAppInForeground) {
                    attachEphemeralChatBridgeListener(activity, forceReattach = true)
                    forcePullChatInboxOnce(activity)
                    retryUnsentMessagesFor(activity, friend.uid)
                    pushMyProfileAndPresence(activity, force = true)
                    markChatReadWith(activity, friend.uid)
                    renderChatMessages(false)
                }
            }
        }
        btnUnlockCurtain.setOnClickListener { promptLockedChatReauthIfNeeded() }

        var lastResumeInboxPullMs = 0L
        fun resyncChatInboxOnResume() {
            val nowPull = System.currentTimeMillis()
            if (nowPull - lastResumeInboxPullMs < 1200L) return
            lastResumeInboxPullMs = nowPull
            attachEphemeralChatBridgeListener(activity, forceReattach = true)
            forcePullChatInboxOnce(activity)
            retryUnsentMessagesFor(activity, friend.uid)
            pushMyProfileAndPresence(activity, force = true)
        }

        val lockLifecycleCallbacks = object : android.app.Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(a: Activity, s: android.os.Bundle?) {}
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityResumed(a: Activity) {
                if (a === activity && dlg.isShowing && !isClosingChat) {
                    if (lockedChatNeedsReauth) {
                        mainHandler.postDelayed({ promptLockedChatReauthIfNeeded() }, 90L)
                    } else {
                        resyncChatInboxOnResume()
                    }
                }
            }
            override fun onActivityPaused(a: Activity) {
                if (a === activity && dlg.isShowing && !isClosingChat && pendingMediaPickerTarget == null) {
                    if (isFriendChatLocked(activity, friend.uid)) {
                        engageLockedChatBlurPrivacy()
                    }
                }
            }
            override fun onActivityStopped(a: Activity) {
                if (a === activity && dlg.isShowing && !isClosingChat && pendingMediaPickerTarget == null) {
                    if (isFriendChatLocked(activity, friend.uid)) {
                        engageLockedChatBlurPrivacy()
                    }
                }
            }
            override fun onActivitySaveInstanceState(a: Activity, outState: android.os.Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        }
        try { activity.application?.registerActivityLifecycleCallbacks(lockLifecycleCallbacks) } catch (_: Throwable) {}

        activeChatOnForegroundResume = {
            if (dlg.isShowing && isAppInForeground && activeOpenChatFriendUid == fKey) {
                if (lockedChatNeedsReauth) {
                    promptLockedChatReauthIfNeeded()
                } else {
                    resyncChatInboxOnResume()
                    markChatReadWith(activity, friend.uid)
                    renderChatMessages(false)
                }
            }
        }

        val screenWChat = activity.resources.displayMetrics.widthPixels.toFloat()
        val enterCurve = PathInterpolator(0.20f, 0.90f, 0.20f, 1.0f)
        val exitCurve = PathInterpolator(0.25f, 0.85f, 0.25f, 1.0f)
        var backInvokedCb: Any? = null

        fun closeChatSmoothly() {
            if (isClosingChat) return
            if (msgPopupBackdrop.visibility == View.VISIBLE) { closeMsgPopup(); return }
            if (menuBackdrop.visibility == View.VISIBLE) { closeMenu(); return }
            if (activeEditTarget != null) { cancelInlineEditMessage(restoreDraft = true); return }
            if (chatSearchActive) { exitChatSearchMode(); return }
            if (multiSelectActive) { exitMultiSelectMode(); return }
            if (emojiTrayOpen) { setEmojiTrayVisible(false, instant = false); return }
            isClosingChat = true
            // Stop all live UI callbacks BEFORE sliding so ZERO redraws or keyboard relayouts stutter the exit!
            activeChatRefreshListeners.remove(chatListener)
            mainHandler.removeCallbacks(coalescedChatRenderTask)
            pendingChatRenderScheduled = false
            profileChangeListeners.remove(profileLiveListener)
            saveDraftTask?.let { mainHandler.removeCallbacks(it) }
            setChatDraftFor(activity, friend.uid, etMsg.text?.toString().orEmpty())
            if (voiceRecorder.isRecording) voiceRecorder.cancel()
            stopVoicePlayback()
            mainHandler.removeCallbacks(voiceRecTickRunnable)
            mainHandler.removeCallbacks(hideFloatingDateTask)
            clearTypingTask?.let { mainHandler.removeCallbacks(it) }
            mainHandler.removeCallbacks(deferredNetSync)
            mainHandler.removeCallbacks(typingDotsAnim)
            mainHandler.removeCallbacks(presenceHeartbeat)
            mainHandler.removeCallbacks(roomLyricsSyncTicker)
            mainHandler.removeCallbacks(liveRoomLyricsPoll)
            mainHandler.removeCallbacks(agreementClockPoll)
            mainHandler.removeCallbacks(sharedSongSeekTicker)
            chatAgreementListeners.remove(agreementSyncListener)
            chatFontSizeChangeListeners.remove(fontSizeSyncListener)
            NovaBirthdaySurpriseEngine.birthdayShowLaunchListeners.remove(birthdayShowListener)
            roomLyricsEq.isPlayingLive = false
            try {
                val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.hideSoftInputFromWindow(etMsg.windowToken, 0)
            } catch (_: Throwable) {}

            scrimView.animate().cancel()
            rootFrame.animate().cancel()
            scrimView.animate().alpha(0f).setDuration(180L).start()
            rootFrame.animate()
                .translationX(screenWChat)
                .setDuration(190L)
                .setInterpolator(exitCurve)
                .withEndAction {
                    try { dlg.dismiss() } catch (_: Throwable) {}
                }
                .start()
        }
        closeChatAction = { closeChatSmoothly() }
        btnBack.setOnClickListener { closeChatSmoothly() }
        canChatSwipeBackCb = {
            dlg.isShowing &&
                !isClosingChat &&
                !multiSelectActive &&
                !chatSearchActive &&
                menuBackdrop.visibility != View.VISIBLE &&
                msgPopupBackdrop.visibility != View.VISIBLE &&
                !voiceRecorder.isRecording
        }
        onChatSwipeBackCommitCb = { closeChatSmoothly() }

        var stickerTrayRebuildTask: Runnable? = null
        val stickerPackWatcher: () -> Unit = {
            stickerTabDirty = true
            stickerTabBuilt = false
            if (dlg.isShowing && !isClosingChat) {
                stickerTrayRebuildTask?.let { mainHandler.removeCallbacks(it) }
                val r = Runnable {
                    if (dlg.isShowing && !isClosingChat) {
                        prewarmStickerThumbsAsync(activity, 220)
                        if (activeTrayMode == "STICKER" && emojiTrayOpen) populateEmojiTray()
                    }
                }
                stickerTrayRebuildTask = r
                mainHandler.postDelayed(r, 110L)
            }
        }
        addStickerPackChangeListener(stickerPackWatcher)

        dlg.setOnDismissListener {
            try { activity.application?.unregisterActivityLifecycleCallbacks(lockLifecycleCallbacks) } catch (_: Throwable) {}
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try { rootFrame.setRenderEffect(null) } catch (_: Throwable) {}
            }
            setChatBackdropBlur(false)
            chatFrostedHeader.release()
            chatFrostedSearchHeader.release()
            chatFrostedMultiHeader.release()
            chatFrostedComposer.release()
            chatFrostedSearchBottomRef?.release()
            removeStickerPackChangeListener(stickerPackWatcher)
            rowViewCache.evictAll()
            dayViewCache.evictAll()
            if (activeOpenChatDialogRef?.get() == null || activeOpenChatDialogRef?.get() === dlg) {
                activeOpenChatFriendUid = ""
                activeOpenChatDialogRef = null
                activeOpenChatActivityRef = null
            }
            activeChatOnForegroundResume = null
            activeChatRefreshListeners.remove(chatListener)
            mainHandler.removeCallbacks(coalescedChatRenderTask)
            pendingChatRenderScheduled = false
            activeChatStatusListeners.remove(statusTickListener)
            activeQuoteFlashTask?.let { mainHandler.removeCallbacks(it) }
            activeQuoteFlashTask = null
            saveDraftTask?.let { mainHandler.removeCallbacks(it) }
            setChatDraftFor(activity, friend.uid, etMsg.text?.toString().orEmpty())
            if (voiceRecorder.isRecording) voiceRecorder.cancel()
            stopVoicePlayback()
            mainHandler.removeCallbacks(voiceRecTickRunnable)
            mainHandler.removeCallbacks(hideFloatingDateTask)
            chatFontChangeListeners.remove(fontSyncListener)
            chatScreenshotListeners.remove(ssSyncListener)
            chatPinListeners.remove(pinSyncListener)
            chatWallpaperListeners.remove(wallpaperSyncListener)
            chatBubbleStyleListeners.remove(bubbleStyleSyncListener)
            chatAgreementListeners.remove(agreementSyncListener)
            chatFontSizeChangeListeners.remove(fontSizeSyncListener)
            NovaBirthdaySurpriseEngine.birthdayShowLaunchListeners.remove(birthdayShowListener)
            iosEmojiReadyListeners.remove(iosEmojiReadyListener)
            voicePlaybackListeners.remove(voicePlayUiListener)
            mediaProgressListeners.remove(mediaProgListener)
            searchDebounceTask?.let { mainHandler.removeCallbacks(it) }
            clearSearchHighlightTask?.let { mainHandler.removeCallbacks(it) }
            mainHandler.removeCallbacks(headerLoadingDotsRunnable)
            profileChangeListeners.remove(profileLiveListener)
            NovaMusicEngine.removeListener(fcMusicListener)
            clearTypingTask?.let { mainHandler.removeCallbacks(it) }
            mainHandler.removeCallbacks(deferredNetSync)
            mainHandler.removeCallbacks(typingDotsAnim)
            mainHandler.removeCallbacks(presenceHeartbeat)
            mainHandler.removeCallbacks(roomLyricsSyncTicker)
            mainHandler.removeCallbacks(liveRoomLyricsPoll)
            mainHandler.removeCallbacks(agreementClockPoll)
            mainHandler.removeCallbacks(sharedSongSeekTicker)
            roomLyricsEq.isPlayingLive = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                (backInvokedCb as? android.window.OnBackInvokedCallback)?.let { cb ->
                    try { dlg.onBackInvokedDispatcher.unregisterOnBackInvokedCallback(cb) } catch (_: Throwable) {}
                }
            }
            // Offload network/listener teardown off the dismiss frame so Friend Zone behind stays locked at 144Hz!
            ioExec.execute {
                try { setEphemeralTypingSignal(activity, friend.uid, false) } catch (_: Throwable) {}
                try { typingRef?.removeEventListener(typingListener) } catch (_: Throwable) {}
            }
            if (friendZonePendingRefresh) {
                mainHandler.postDelayed({
                    if (activeOpenChatFriendUid.isEmpty() && friendZonePendingRefresh) {
                        friendZonePendingRefresh = false
                        scheduleUiNotify()
                    }
                }, 130L)
            }
        }

        uiCtx = NovaChatUiContext(
            activity = activity,
            friend = friend,
            myUid = myUid,
            myUidKey = myUidKey,
            fKey = fKey,
            chatKey = chatKey,
            d = d,
            ACCENT_BLUE = ACCENT_BLUE,
            ACCENT_SKY = ACCENT_SKY,
            GREEN = GREEN,
            dlg = dlg,
            rootFrame = rootFrame,
            etMsg = etMsg,
            etChatSearch = etChatSearch,
            roomLyricsKineticView = roomLyricsKineticView,
            rowViewCache = rowViewCache,
            getIsLight = { isLight },
            setIsLight = { isLight = it },
            getLastSysTop = { lastSysTop },
            getLastNavBottom = { lastNavBottom },
            getLastEffBottom = { lastEffBottom },
            getActiveChatBubbleCfg = { activeChatBubbleCfg },
            getActiveChatFontKey = { activeChatFontKey },
            setActiveChatFontKey = { activeChatFontKey = it },
            getActiveChatTypeface = { activeChatTypeface },
            setActiveChatTypeface = { activeChatTypeface = it },
            getActiveChatFontSizeSp = { activeChatFontSizeSp },
            setActiveChatFontSizeSp = { activeChatFontSizeSp = it },
            getOpenBubbleStudioInitialTab = { openBubbleStudioInitialTab },
            setOpenBubbleStudioInitialTab = { openBubbleStudioInitialTab = it },
            getActiveProfileDismissCb = { activeProfileDismissCb },
            setActiveProfileDismissCb = { activeProfileDismissCb = it },
            getAgreementUiVersion = { agreementUiVersion },
            setAgreementUiVersion = { agreementUiVersion = it },
            getActiveSearchDateBucket = { activeSearchDateBucket },
            setActiveSearchDateBucket = { activeSearchDateBucket = it },
            getActiveSearchDateLabel = { activeSearchDateLabel },
            setActiveSearchDateLabel = { activeSearchDateLabel = it },
            getEmojiTrayOpen = { emojiTrayOpen },
            getActiveReplyTarget = { activeReplyTarget },
            getActiveReplyCustomQuote = { activeReplyCustomQuote },
            getHasCompletedInitialRender = { hasCompletedInitialRender },
            setHasCompletedInitialRender = { hasCompletedInitialRender = it },
            getAppendSentMsgHook = { appendSentMsgHook },
            getOpenTelegramAttachSheetFn = { openTelegramAttachSheetFn },
            getRefreshAgreementBannerCb = { refreshAgreementBannerCb },
            springTapFn = { v, down -> springTap(v, down) },
            colTextPrimaryFn = { colTextPrimary() },
            colTextSubFn = { colTextSub() },
            colHeaderBgFn = { colHeaderBg() },
            colHeaderStrokeFn = { colHeaderStroke() },
            colIconPillBgFn = { colIconPillBg() },
            colIconTintFn = { colIconTint() },
            colMenuBgFn = { colMenuBg() },
            colDatePillBgFn = { colDatePillBg() },
            colDatePillFgFn = { colDatePillFg() },
            syncComposerActionGlyphFn = { syncComposerActionGlyph() },
            resolveReplySenderLabelFn = { m -> resolveReplySenderLabel(m) },
            resolveReplyPreviewLineFn = { m -> resolveReplyPreviewLine(m) },
            setReplyTargetFn = { target, openKb, quote -> setReplyTarget(target, openKb, quote) },
            showGlassConfirmSheetFn = { t, sub, lbl, bg, tc, cb -> showGlassConfirmSheet(t, sub, lbl, bg, tc, cb) },
            populateEmojiTrayFn = { populateEmojiTray() },
            handleChatSongToggleFn = { trk -> handleChatSongToggle(trk) },
            rebuildOverflowMenuFn = { rebuildOverflowMenu() },
            applyThemeChromeFn = { applyThemeChrome() },
            renderChatMessagesFn = { sb -> renderChatMessages(sb) },
            getFreshMessageByIdFn = { id -> getFreshMessageById(id) },
            getMyReactionInMapFn = { rMap -> getMyReactionInMap(rMap) },
            exitMultiSelectModeFn = { exitMultiSelectMode() },
            applyVipReactionWithEffectFn = { mid, emo, anc -> applyVipReactionWithEffect(mid, emo, anc) },
            showSmartDeleteMessagesSheetFn = { list -> showSmartDeleteMessagesSheet(list) },
            jumpToAndHighlightQuotedMessageFn = { mid, snip, part -> jumpToAndHighlightQuotedMessage(mid, snip, part) },
            resolvePinnedMessageThumbAnyFn = { m -> resolvePinnedMessageThumbAny(m) },
            resolveActivePinnedMessagesOrderedFn = { resolveActivePinnedMessagesOrdered() },
            openMediaWithTgMenuFn = { m, idx -> openMediaWithTgMenu(m, idx) },
            runChatSearchFn = { q -> runChatSearch(q) }
        )
        applyThemeChrome()
        dlg.setContentView(dialogHost)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            if (isChatScreenshotBlocked(activity, myUid, friend.uid)) {
                addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            setWindowAnimations(0)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                val cb = android.window.OnBackInvokedCallback { closeChatSmoothly() }
                backInvokedCb = cb
                dlg.onBackInvokedDispatcher.registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb
                )
            } catch (_: Throwable) {}
        }
        if (instantOpen) {
            rootFrame.translationX = 0f
            rootFrame.alpha = 1f
            scrimView.alpha = 0.32f
            dlg.show()
        } else {
            rootFrame.translationX = screenWChat
            scrimView.alpha = 0f
            dlg.show()
            // TRUE 0ms OPEN: Start 144Hz GPU slide-in IMMEDIATELY on frame 1; render 14 rows asynchronously so opening NEVER freezes 1-2s!
            rootFrame.post {
                if (!isClosingChat && dlg.isShowing) {
                    scrimView.animate().alpha(0.32f).setDuration(185L).start()
                    rootFrame.animate()
                        .translationX(0f)
                        .setDuration(195L)
                        .setInterpolator(enterCurve)
                        .start()
                }
            }
            // Watchdog: guarantees chat NEVER stays stuck off-screen showing black scrim if window transition drops a frame!
            mainHandler.postDelayed({
                if (!isClosingChat && dlg.isShowing && rootFrame.translationX != 0f) {
                    rootFrame.animate().cancel()
                    rootFrame.translationX = 0f
                    rootFrame.alpha = 1f
                    scrimView.alpha = 0.32f
                }
            }, 280L)
        }
        if (isChatHydratedInMem(activity, fKey)) {
            rootFrame.postDelayed({
                if (dlg.isShowing && !isClosingChat && !activity.isFinishing && !activity.isDestroyed) {
                    renderChatMessages(true)
                    refreshPinnedBanner()
                    chatList.post {
                        if (dlg.isShowing && !isClosingChat) {
                            consumeVisibleUnreadReactionsNow()
                            syncUnreadReactionFab()
                        }
                    }
                    rootFrame.postDelayed({ refreshChatChromeBlur(true) }, 220L)
                }
            }, 18L)
        } else {
            ioExec.execute {
                getLocalMessagesWith(activity, fKey)
                mainHandler.post {
                    if (dlg.isShowing && !isClosingChat && !activity.isFinishing && !activity.isDestroyed) {
                        renderChatMessages(true)
                        refreshPinnedBanner()
                        chatList.post {
                            if (dlg.isShowing && !isClosingChat) {
                                consumeVisibleUnreadReactionsNow()
                                syncUnreadReactionFab()
                            }
                        }
                        rootFrame.postDelayed({ refreshChatChromeBlur(true) }, 220L)
                    }
                }
            }
        }
        // Prewarm emoji catalog & recents strictly OFF-THREAD (0ms UI-thread freeze when opening chat!)
        ioExec.execute {
            try {
                EMOJI_CATEGORIES.size
                getRecentEmojis(activity, 32)
            } catch (_: Throwable) {}
        }
    }

}
