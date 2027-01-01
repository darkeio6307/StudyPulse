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

internal class RoomKineticLyricsView(ctx: Context) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12.4f * d
        color = Color.WHITE
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private var currentText = ""
    private var outgoingText = ""
    private var wordChunks: List<String> = emptyList()
    private var wordXs: FloatArray = FloatArray(0)
    private var isRtlLine = false
    private var animStartMs = 0L
    private var isAnimating = false
    private val riseDistPx = 14.5f * d
    private val wordAnimDurMs = 255f
    private val maxTotalWaveMs = 215f

    fun setTextColor(col: Int) {
        if (paint.color != col) {
            paint.color = col
            invalidate()
        }
    }

    fun setTypeface(tf: Typeface?) {
        val boldTf = Typeface.create(tf ?: Typeface.DEFAULT, Typeface.BOLD)
        if (paint.typeface !== boldTf) {
            paint.typeface = boldTf
            rebuildWordChunks(width)
            invalidate()
        }
    }

    fun setLyricLine(newText: String, animate: Boolean) {
        val clean = newText.replace(Regex("\\s+"), " ").trim()
        if (clean == currentText) return
        outgoingText = if (animate) currentText else ""
        currentText = clean
        rebuildWordChunks(width)
        if (animate && clean.isNotEmpty()) {
            animStartMs = android.os.SystemClock.uptimeMillis()
            isAnimating = true
            postInvalidateOnAnimation()
        } else {
            isAnimating = false
            outgoingText = ""
            invalidate()
        }
    }

    private fun hasRtlChars(s: String): Boolean {
        for (ch in s) {
            val cp = ch.code
            if (cp in 0x0590..0x08FF || cp in 0xFB1D..0xFDFF || cp in 0xFE70..0xFEFF) return true
        }
        return false
    }

    private fun rebuildWordChunks(availW: Int) {
        if (currentText.isEmpty()) {
            wordChunks = emptyList()
            wordXs = FloatArray(0)
            isRtlLine = false
            return
        }
        val maxW = if (availW > 0) availW.toFloat() else (260f * d)
        val ell = TextUtils.ellipsize(currentText, android.text.TextPaint(paint), maxW, TextUtils.TruncateAt.END).toString()
        isRtlLine = hasRtlChars(ell)
        if (isRtlLine) {
            wordChunks = listOf(ell)
            wordXs = floatArrayOf(0f)
            return
        }

        val parts = ArrayList<String>()
        val rawWords = ell.split(" ").filter { it.isNotEmpty() }
        if (rawWords.size >= 2) {
            for ((idx, w) in rawWords.withIndex()) {
                parts.add(if (idx < rawWords.lastIndex) "$w " else w)
            }
        } else {
            val hasNoSpaceCjk = ell.any { it.code in 0x3040..0x30FF || it.code in 0x4E00..0x9FFF }
            if (hasNoSpaceCjk && ell.length > 3) {
                var i = 0
                while (i < ell.length) {
                    var end = (i + 2).coerceAtMost(ell.length)
                    if (end < ell.length && Character.isLowSurrogate(ell[end])) end++
                    parts.add(ell.substring(i, end))
                    i = end
                }
            } else {
                parts.add(ell)
            }
        }

        wordChunks = parts
        wordXs = FloatArray(parts.size)
        var xAcc = 0f
        for (i in parts.indices) {
            wordXs[i] = xAcc
            xAcc += paint.measureText(parts[i])
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w != oldw) rebuildWordChunks(w)
    }

    private fun easeOutCubic(t: Float): Float {
        val inv = 1f - t
        return 1f - inv * inv * inv
    }

    override fun onDraw(canvas: Canvas) {
        if (width <= 0 || height <= 0) return
        val fm = paint.fontMetrics
        val baseY = (height * 0.5f) - (fm.ascent + fm.descent) * 0.5f
        val baseColor = paint.color
        val baseAlpha = Color.alpha(baseColor)

        if (!isAnimating) {
            paint.alpha = baseAlpha
            if (currentText.isNotEmpty()) {
                val ell = TextUtils.ellipsize(currentText, android.text.TextPaint(paint), width.toFloat(), TextUtils.TruncateAt.END).toString()
                canvas.drawText(ell, 0f, baseY, paint)
            }
            return
        }

        val elapsed = (android.os.SystemClock.uptimeMillis() - animStartMs).toFloat()

        // 1. Outgoing line smoothly lifts up & fades out
        if (outgoingText.isNotEmpty()) {
            val outT = (elapsed / 205f).coerceIn(0f, 1f)
            if (outT < 1f) {
                val eOut = easeOutCubic(outT)
                paint.alpha = ((1f - eOut) * baseAlpha).toInt().coerceIn(0, 255)
                val ellOut = TextUtils.ellipsize(outgoingText, android.text.TextPaint(paint), width.toFloat(), TextUtils.TruncateAt.END).toString()
                canvas.drawText(ellOut, 0f, baseY - riseDistPx * 0.90f * eOut, paint)
            }
        }

        // 2. Incoming words rise smoothly from bottom in a crisp left-to-right wave
        val n = wordChunks.size
        val stepMs = if (n > 1) (maxTotalWaveMs / (n - 1).toFloat()).coerceAtMost(48f) else 0f
        var anyPending = false
        for (i in 0 until n) {
            val localT = ((elapsed - i * stepMs) / wordAnimDurMs).coerceIn(0f, 1f)
            if (localT < 1f) anyPending = true
            if (localT <= 0f) continue
            val eased = easeOutCubic(localT)
            paint.alpha = (eased * baseAlpha).toInt().coerceIn(0, 255)
            val yOff = riseDistPx * (1f - eased)
            canvas.drawText(wordChunks[i], wordXs[i], baseY + yOff, paint)
        }
        paint.alpha = baseAlpha

        if (anyPending || (outgoingText.isNotEmpty() && elapsed < 210f)) {
            postInvalidateOnAnimation()
        } else {
            isAnimating = false
            outgoingText = ""
        }
    }
}

internal class EmojiGridRowView(ctx: Context, private val cols: Int = 8) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 25.5f * d
        color = Color.WHITE
        typeface = getIosEmojiTypeface(ctx) ?: Typeface.DEFAULT
    }
    private val pressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#2A60A5FA")
    }
    var rowEmojis: List<String> = emptyList()
        set(value) {
            if (field !== value) {
                field = value
                invalidate()
            }
        }
    var onEmojiTap: ((String) -> Unit)? = null
    private var pressedIdx = -1
    private var downX = 0f
    private var downY = 0f

    fun syncEmojiTypeface(ctx: Context) {
        val tf = getIosEmojiTypeface(ctx) ?: Typeface.DEFAULT
        if (textPaint.typeface !== tf) {
            textPaint.typeface = tf
            invalidate()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = (44f * d).toInt()
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        val list = rowEmojis
        if (list.isEmpty() || width <= 0 || height <= 0) return
        val cellW = width.toFloat() / cols.toFloat()
        val cy = height.toFloat() * 0.5f
        val fm = textPaint.fontMetrics
        val baselineY = cy - (fm.ascent + fm.descent) * 0.5f
        val maxI = minOf(list.size, cols)
        for (i in 0 until maxI) {
            val cx = cellW * (i + 0.5f)
            if (i == pressedIdx) {
                canvas.drawCircle(cx, cy, minOf(cellW, height.toFloat()) * 0.44f, pressPaint)
            }
            canvas.drawText(list[i], cx, baselineY, textPaint)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (rowEmojis.isEmpty() || width <= 0) return false
        val cellW = width.toFloat() / cols.toFloat()
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x; downY = ev.y
                val idx = (ev.x / cellW).toInt()
                if (idx in rowEmojis.indices) {
                    pressedIdx = idx
                    invalidate()
                    return true
                }
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                if (pressedIdx >= 0) {
                    val slop = 14f * d
                    if (kotlin.math.abs(ev.x - downX) > slop || kotlin.math.abs(ev.y - downY) > slop) {
                        pressedIdx = -1
                        invalidate()
                    }
                }
                return false
            }
            MotionEvent.ACTION_UP -> {
                val idx = pressedIdx
                pressedIdx = -1
                invalidate()
                if (idx in rowEmojis.indices) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onEmojiTap?.invoke(rowEmojis[idx])
                    return true
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                if (pressedIdx >= 0) {
                    pressedIdx = -1
                    invalidate()
                }
            }
        }
        return super.onTouchEvent(ev)
    }
}

@SuppressLint("SetTextI18n", "ClickableViewAccessibility")
        internal fun NovaChatUiContext.openFullScreenLiveCameraDialog(onCaptured: (Uri, (() -> Unit)?) -> Unit) {
    if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
        ActivityCompat.requestPermissions(activity, arrayOf(Manifest.permission.CAMERA), 9411)
        Toast.makeText(activity, "Allow Camera permission and tap Camera again", Toast.LENGTH_SHORT).show()
        return
    }
    val cDlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
    cDlg.window?.setWindowAnimations(0)
    val dm = activity.resources.displayMetrics
    val screenAspect = (dm.widthPixels.toFloat() / dm.heightPixels.toFloat().coerceAtLeast(1f)).coerceIn(0.42f, 0.75f)
    val ratioPresets = listOf(
        Triple("FULL", "Full", screenAspect),
        Triple("3:4", "3:4", 0.75f),
        Triple("9:16", "9:16", 9f / 16f),
        Triple("1:1", "1:1", 1.0f)
    )
    var ratioIdx = 0

    val cRoot = FrameLayout(activity).apply {
        setBackgroundColor(Color.BLACK)
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }
    val camPreview = LiveCameraPreviewView(activity, enableCapture = true).apply {
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
    }
    cRoot.addView(camPreview)

    val frozenShotIv = ImageView(activity).apply {
        visibility = View.GONE
        scaleType = ImageView.ScaleType.CENTER_CROP
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
    }
    cRoot.addView(frozenShotIv)

    var curMaskRatio = screenAspect
    var curMaskRadius = 0f
    val ratioMaskView = object : View(activity) {
        private val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E8000000"); style = Paint.Style.FILL }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#44FFFFFF"); style = Paint.Style.STROKE; strokeWidth = 1.2f * d
        }
        private val maskPath = Path().apply { fillType = Path.FillType.EVEN_ODD }
        private val holeRect = RectF()
        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val fullR = w / h
            if (kotlin.math.abs(curMaskRatio - fullR) < 0.012f && curMaskRadius <= 0.5f) return
            val holeW: Float
            val holeH: Float
            if (curMaskRatio >= fullR) {
                holeW = w
                holeH = (w / curMaskRatio).coerceIn(dp(120).toFloat(), h)
            } else {
                holeH = h
                holeW = (h * curMaskRatio).coerceIn(dp(120).toFloat(), w)
            }
            val left = (w - holeW) * 0.5f
            val top = (h - holeH) * 0.5f
            holeRect.set(left, top, left + holeW, top + holeH)
            maskPath.reset()
            maskPath.addRect(0f, 0f, w, h, Path.Direction.CW)
            maskPath.addRoundRect(holeRect, curMaskRadius, curMaskRadius, Path.Direction.CW)
            canvas.drawPath(maskPath, dimPaint)
            if (curMaskRadius > 1f) {
                canvas.drawRoundRect(holeRect, curMaskRadius, curMaskRadius, rimPaint)
            }
        }
    }.apply {
        isClickable = false; isFocusable = false
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
    }
    cRoot.addView(ratioMaskView)

    val shutterFlashView = View(activity).apply {
        setBackgroundColor(Color.WHITE)
        alpha = 0f
        isClickable = false
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
    }
    cRoot.addView(shutterFlashView)

    val tvCenterRatioToast = TextView(activity).apply {
        text = "Full"
        setTextColor(Color.WHITE); textSize = 15f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            setColor(Color.parseColor("#880A101E"))
            setStroke(dp(1), Color.parseColor("#44FFFFFF"))
        }
        setPadding(dp(16), dp(7), dp(16), dp(7))
        alpha = 0f
        visibility = View.GONE
        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
    }
    cRoot.addView(tvCenterRatioToast)

    val topCamBar = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(14), dp(14) + lastSysTop, dp(14), dp(14))
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#AA000000"), Color.TRANSPARENT)
        )
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)
    }
    val btnCamClose = FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#66000000")) }
        addView(ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
            setImageDrawable(FzGlyph("back", Color.WHITE))
        })
        setOnClickListener { cDlg.dismiss() }
    }
    val spacerCam = View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f) }

    var ratioAnim: ValueAnimator? = null
    val tvCamRatioBtn = TextView(activity).apply {
        text = "Full"
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
        background = GradientDrawable().apply {
            cornerRadius = dp(20).toFloat()
            setColor(Color.parseColor("#66000000"))
            setStroke(dp(1), Color.parseColor("#44FFFFFF"))
        }
        setPadding(dp(13), dp(9), dp(13), dp(9))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)).apply { marginEnd = dp(10) }
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            ratioIdx = (ratioIdx + 1) % ratioPresets.size
            val (_, lbl, targetR) = ratioPresets[ratioIdx]
            text = lbl
            val startR = curMaskRatio
            val startRad = curMaskRadius
            val endRad = if (ratioIdx == 0) 0f else dp(18).toFloat()
            ratioAnim?.cancel()
            ratioAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 235L
                interpolator = PathInterpolator(0.20f, 0.92f, 0.25f, 1.0f)
                addUpdateListener { a ->
                    val f = a.animatedValue as Float
                    curMaskRatio = startR + (targetR - startR) * f
                    curMaskRadius = startRad + (endRad - startRad) * f
                    ratioMaskView.postInvalidateOnAnimation()
                }
                start()
            }
            tvCenterRatioToast.animate().cancel()
            tvCenterRatioToast.text = lbl
            tvCenterRatioToast.visibility = View.VISIBLE
            tvCenterRatioToast.alpha = 0f; tvCenterRatioToast.scaleX = 0.86f; tvCenterRatioToast.scaleY = 0.86f
            tvCenterRatioToast.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(120L).withEndAction {
                tvCenterRatioToast.animate().alpha(0f).setStartDelay(420L).setDuration(180L).withEndAction {
                    tvCenterRatioToast.visibility = View.GONE
                }.start()
            }.start()
        }
    }

    val ivCamFlash = ImageView(activity).apply {
        layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
        setImageDrawable(FzGlyph("flash_off", Color.WHITE))
    }
    val btnCamFlash = FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#66000000")) }
        addView(ivCamFlash)
        setOnClickListener {
            val on = camPreview.toggleFlash()
            ivCamFlash.setImageDrawable(FzGlyph(if (on) "flash_on" else "flash_off", if (on) Color.parseColor("#FDE047") else Color.WHITE))
        }
    }
    val btnCamFlip = FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#66000000")) }
        addView(ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
            setImageDrawable(FzGlyph("camera_flip", Color.WHITE))
        })
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            camPreview.switchCamera()
        }
    }
    springTap(btnCamClose, 0.88f); springTap(tvCamRatioBtn, 0.90f); springTap(btnCamFlash, 0.88f); springTap(btnCamFlip, 0.88f)
    topCamBar.addView(btnCamClose); topCamBar.addView(spacerCam); topCamBar.addView(tvCamRatioBtn); topCamBar.addView(btnCamFlash); topCamBar.addView(btnCamFlip)
    cRoot.addView(topCamBar)

    val botCamBar = FrameLayout(activity).apply {
        setPadding(dp(20), dp(18), dp(20), dp(28) + lastNavBottom)
        background = GradientDrawable(
            GradientDrawable.Orientation.BOTTOM_TOP,
            intArrayOf(Color.parseColor("#BA000000"), Color.TRANSPARENT)
        )
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
    }
    var capturingNow = false
    val shutterOuter = FrameLayout(activity).apply {
        layoutParams = FrameLayout.LayoutParams(dp(76), dp(76), Gravity.CENTER)
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.TRANSPARENT)
            setStroke(dp(4), Color.WHITE)
        }
        val shutterInner = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(60), dp(60), Gravity.CENTER)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
        }
        addView(shutterInner)
        setOnClickListener {
            if (capturingNow) return@setOnClickListener
            capturingNow = true
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            shutterInner.animate().scaleX(0.80f).scaleY(0.80f).setDuration(85L).withEndAction {
                shutterInner.animate().scaleX(1f).scaleY(1f).setDuration(130L).setInterpolator(OvershootInterpolator(1.3f)).start()
            }.start()
            try {
                val snap = camPreview.bitmap
                if (snap != null) {
                    frozenShotIv.setImageBitmap(snap)
                    frozenShotIv.visibility = View.VISIBLE
                }
            } catch (_: Throwable) {}
            shutterFlashView.animate().cancel()
            shutterFlashView.alpha = 0.52f
            shutterFlashView.animate().alpha(0f).setDuration(170L).setInterpolator(DecelerateInterpolator()).start()

            val targetRatio = ratioPresets[ratioIdx].third
            val capDir = java.io.File(activity.cacheDir, "nova_cam_caps").apply { mkdirs() }
            val dst = java.io.File(capDir, "cam_${System.currentTimeMillis()}.jpg")
            camPreview.capturePhotoToFile(dst, targetAspectRatio = targetRatio) { outF ->
                capturingNow = false
                if (outF != null && outF.exists() && outF.length() > 512L) {
                    val dismissCamSmoothly: () -> Unit = {
                        try { camPreview.stopCamera() } catch (_: Throwable) {}
                        try { if (cDlg.isShowing) cDlg.dismiss() } catch (_: Throwable) {}
                    }
                    onCaptured(Uri.fromFile(outF), dismissCamSmoothly)
                } else {
                    frozenShotIv.visibility = View.GONE
                    frozenShotIv.setImageDrawable(null)
                    Toast.makeText(activity, "Could not capture photo, try again", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    botCamBar.addView(shutterOuter)
    cRoot.addView(botCamBar)

    cDlg.setOnDismissListener {
        ratioAnim?.cancel()
        camPreview.stopCamera()
    }
    cDlg.setContentView(cRoot)
    cDlg.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
    cRoot.alpha = 0f
    cDlg.show()
    cRoot.animate().alpha(1f).setDuration(155L).setInterpolator(DecelerateInterpolator()).start()
    camPreview.startCamera()
}

@SuppressLint("SetTextI18n", "ClickableViewAccessibility")
        internal fun NovaChatUiContext.openMediaSendPreviewDialog(initialUris: List<Uri>, onShownCleanup: (() -> Unit)? = null) {
    val chosenUris = initialUris.toMutableList()
    if (chosenUris.isEmpty()) { onShownCleanup?.invoke(); return }
    var selIdx = 0
    var hdQualityEnabled = false
    val pDlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
    pDlg.window?.setWindowAnimations(0)
    val pRoot = FrameLayout(activity).apply {
        setBackgroundColor(Color.parseColor("#FF05070C"))
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }

    val bigPreviewBox = FrameLayout(activity).apply {
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        setBackgroundColor(Color.parseColor("#FF05070C"))
    }
    pRoot.addView(bigPreviewBox)

    val pTop = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#D805070C"), Color.parseColor("#8805070C"), Color.TRANSPARENT)
        )
        setPadding(dp(14), dp(14) + lastSysTop, dp(14), dp(18))
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)
    }
    val btnPClose = FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#88111827"))
            setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
        }
        addView(ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
            setImageDrawable(FzGlyph("back", Color.WHITE))
        })
        setOnClickListener { pDlg.dismiss() }
    }
    val pTitleCol = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
    }
    val tvPFriend = TextView(activity).apply {
        text = friend.name
        setTextColor(Color.WHITE); textSize = 15.2f; setTypeface(null, Typeface.BOLD)
        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
    }
    val tvPTitle = TextView(activity).apply {
        setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.2f
        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
    }
    pTitleCol.addView(tvPFriend); pTitleCol.addView(tvPTitle)

    val tvPCountCircle = TextView(activity).apply {
        text = "${chosenUris.size}"
        setTextColor(Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#55000000"))
            setStroke(dp(2), Color.WHITE)
        }
        layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(8) }
    }
    val btnPRemoveCur = FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#881F1215"))
            setStroke(dp(1), Color.parseColor("#44EF4444"))
        }
        addView(ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
            setImageDrawable(FzGlyph("trash", Color.parseColor("#FCA5A5")))
        })
    }
    springTap(btnPClose, 0.88f); springTap(btnPRemoveCur, 0.88f)
    pTop.addView(btnPClose); pTop.addView(pTitleCol); pTop.addView(tvPCountCircle); pTop.addView(btnPRemoveCur)
    pRoot.addView(pTop)

    val pBottomDock = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.TRANSPARENT, Color.parseColor("#B805070C"), Color.parseColor("#F205070C"))
        )
        setPadding(dp(12), dp(16), dp(12), dp(14) + lastEffBottom)
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
    }

    val thumbStripRow = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(2), dp(2), dp(2), dp(2))
    }
    val thumbScroll = HorizontalScrollView(activity).apply {
        isHorizontalScrollBarEnabled = false
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(9) }
        addView(thumbStripRow)
    }
    pBottomDock.addView(thumbScroll)

    val captionPill = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        background = GradientDrawable().apply {
            cornerRadius = dp(24).toFloat()
            setColor(Color.parseColor("#CC141A28"))
            setStroke(dp(1), Color.parseColor("#33FFFFFF"))
        }
        setPadding(dp(7), dp(5), dp(7), dp(5))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(10)
        }
    }
    val btnAddMoreCameraPlus = FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(6) }
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#24FFFFFF")) }
        addView(ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
            setImageDrawable(FzGlyph("camera_plus", Color.WHITE))
        })
    }
    springTap(btnAddMoreCameraPlus, 0.86f)
    val etCap = EditText(activity).apply {
        setText(etMsg.text.toString().trim())
        hint = "Add a caption..."
        setHintTextColor(Color.parseColor("#94A3B8"))
        setTextColor(Color.WHITE); textSize = 14.4f; maxLines = 3; background = null
        setPadding(dp(4), dp(6), dp(6), dp(6))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    }
    var viewOnceEnabled = false
    val ivViewOnceBtn = ImageView(activity).apply {
        layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
        setImageDrawable(FzGlyph("view_once", Color.parseColor("#CBD5E1")))
    }
    val btnViewOnce = FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#1FFFFFFF"))
            setStroke(dp(1), Color.parseColor("#38FFFFFF"))
        }
        addView(ivViewOnceBtn)
    }
    fun syncViewOnceToggleUi() {
        btnViewOnce.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (viewOnceEnabled) Color.parseColor("#3338BDF8") else Color.parseColor("#1FFFFFFF"))
            setStroke(dp(if (viewOnceEnabled) 2 else 1), if (viewOnceEnabled) Color.parseColor("#38BDF8") else Color.parseColor("#38FFFFFF"))
        }
        ivViewOnceBtn.setImageDrawable(FzGlyph("view_once", if (viewOnceEnabled) Color.parseColor("#38BDF8") else Color.parseColor("#CBD5E1")))
    }
    btnViewOnce.setOnClickListener {
        viewOnceEnabled = !viewOnceEnabled
        syncViewOnceToggleUi()
        Toast.makeText(
            activity,
            if (viewOnceEnabled) "View Once ON • Receiver can view only once" else "View Once OFF",
            Toast.LENGTH_SHORT
        ).show()
    }
    springTap(btnViewOnce, 0.86f)
    captionPill.addView(btnAddMoreCameraPlus)
    captionPill.addView(etCap)
    captionPill.addView(btnViewOnce)
    pBottomDock.addView(captionPill)

    val bottomActionRow = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
    val toolsCapsule = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        background = GradientDrawable().apply {
            cornerRadius = dp(24).toFloat()
            setColor(Color.parseColor("#CC141B2D"))
            setStroke(dp(1), Color.parseColor("#33FFFFFF"))
        }
        setPadding(dp(8), dp(6), dp(8), dp(6))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(46))
    }
    fun makeToolIconBtn(iconKind: String): FrameLayout = FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(42), dp(36))
        addView(ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
            setImageDrawable(FzGlyph(iconKind, Color.WHITE))
        })
    }
    val btnCropEdit = makeToolIconBtn("crop")
    val btnDrawEdit = makeToolIconBtn("brush")
    val tvHdToggle = TextView(activity).apply {
        text = "HD"
        gravity = Gravity.CENTER
        textSize = 11f; setTypeface(null, Typeface.BOLD)
        setPadding(dp(9), dp(4), dp(9), dp(4))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = dp(4); marginEnd = dp(4)
        }
    }
    fun styleHdToggle() {
        tvHdToggle.setTextColor(if (hdQualityEnabled) Color.parseColor("#080B12") else Color.WHITE)
        tvHdToggle.background = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(if (hdQualityEnabled) Color.parseColor("#38BDF8") else Color.TRANSPARENT)
            setStroke(dp(if (hdQualityEnabled) 0 else 1), Color.parseColor("#B3FFFFFF"))
        }
    }
    styleHdToggle()
    tvHdToggle.setOnClickListener {
        hdQualityEnabled = !hdQualityEnabled
        styleHdToggle()
        Toast.makeText(
            activity,
            if (hdQualityEnabled) "HD ON • Original crisp quality" else "Standard • Fast lightweight upload",
            Toast.LENGTH_SHORT
        ).show()
    }
    springTap(btnCropEdit, 0.88f); springTap(btnDrawEdit, 0.88f); springTap(tvHdToggle, 0.88f)
    toolsCapsule.addView(btnCropEdit)
    toolsCapsule.addView(btnDrawEdit)
    toolsCapsule.addView(tvHdToggle)

    val toolSpacer = View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f) }

    val tvSendCountBadge = TextView(activity).apply {
        setTextColor(Color.WHITE); textSize = 9.4f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#0F172A"))
            setStroke(dp(1), Color.parseColor("#38BDF8"))
        }
        visibility = View.GONE
        layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.TOP or Gravity.END)
    }
    val btnPSend = FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(50), dp(50))
        elevation = dp(6).toFloat()
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.parseColor("#38BDF8"), ACCENT_BLUE, Color.parseColor("#4F46E5"))
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(1), Color.parseColor("#55FFFFFF"))
        }
        addView(ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER)
            setImageDrawable(FzGlyph("send", Color.WHITE))
        })
        addView(tvSendCountBadge)
    }
    springTap(btnPSend, 0.88f)
    bottomActionRow.addView(toolsCapsule)
    bottomActionRow.addView(toolSpacer)
    bottomActionRow.addView(btnPSend)
    pBottomDock.addView(bottomActionRow)
    pRoot.addView(pBottomDock)

    ViewCompat.setOnApplyWindowInsetsListener(pRoot) { _, insets ->
        val sTop = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top.coerceAtLeast(lastSysTop)
        val nBot = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
        val imeB = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
        pTop.setPadding(dp(14), dp(12) + sTop, dp(14), dp(18))
        pBottomDock.setPadding(dp(12), dp(16), dp(12), dp(14) + maxOf(imeB, nBot))
        insets
    }

    var chromeVisible = true
    fun togglePreviewChrome() {
        chromeVisible = !chromeVisible
        val targetAlpha = if (chromeVisible) 1f else 0f
        pTop.animate().alpha(targetAlpha).setDuration(150L).start()
        pBottomDock.animate().alpha(targetAlpha).setDuration(150L).start()
    }

    var swipeDownX = 0f
    var swipeDownY = 0f
    var swipeHandled = false

    fun refreshPreviewUi(slideDir: Int = 0) {
        if (chosenUris.isEmpty()) { pDlg.dismiss(); return }
        selIdx = selIdx.coerceIn(0, chosenUris.lastIndex)
        val curU = chosenUris[selIdx]
        val (nm, sz, mm) = queryUriMeta(activity, curU)
        val (mt, _) = classifyChatMediaType(mm, nm)
        tvPTitle.text = if (chosenUris.size > 1) "${selIdx + 1} / ${chosenUris.size} • ${formatMediaSizeShort(sz)}" else formatMediaSizeShort(sz).ifBlank { mt }
        tvPCountCircle.text = "${chosenUris.size}"
        btnPRemoveCur.visibility = if (chosenUris.size > 1) View.VISIBLE else View.GONE
        thumbScroll.visibility = if (chosenUris.size > 1) View.VISIBLE else View.GONE
        if (chosenUris.size > 1) {
            tvSendCountBadge.text = "${chosenUris.size}"
            tvSendCountBadge.visibility = View.VISIBLE
        } else {
            tvSendCountBadge.visibility = View.GONE
        }
        val canViewOnce = chosenUris.size == 1 && (mt == "IMAGE" || mt == "VIDEO")
        if (!canViewOnce && viewOnceEnabled) {
            viewOnceEnabled = false
            syncViewOnceToggleUi()
        }
        btnViewOnce.visibility = if (canViewOnce) View.VISIBLE else View.GONE
        toolsCapsule.visibility = if (mt == "IMAGE") View.VISIBLE else View.GONE

        bigPreviewBox.removeAllViews()
        val stageView: View = if (mt == "IMAGE" || mt == "VIDEO") {
            val mediaHolder = FrameLayout(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            }
            val iv = ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            Glide.with(activity).load(curU).skipMemoryCache(true).diskCacheStrategy(DiskCacheStrategy.NONE).into(iv)
            mediaHolder.addView(iv)
            if (mt == "VIDEO") {
                mediaHolder.addView(FrameLayout(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(58), dp(58), Gravity.CENTER)
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#99000000")) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)
                        setImageDrawable(FzGlyph("play", Color.WHITE))
                    })
                })
            }
            mediaHolder
        } else {
            LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(28), dp(28), dp(28), dp(28))
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(78), dp(78)).apply { bottomMargin = dp(14) }
                    background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(if (mt == "PDF") Color.parseColor("#EF4444") else ACCENT_SKY) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER)
                        setImageDrawable(FzGlyph("file_doc", Color.WHITE))
                    })
                })
                addView(TextView(activity).apply { text = nm; setTextColor(Color.WHITE); textSize = 15.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER })
                addView(TextView(activity).apply {
                    text = "${formatMediaSizeShort(sz)} • ${if (sz > CHAT_RAW_FILE_MAX_BYTES) "Exceeds 10MB raw limit!" else "Ready to send"}"
                    setTextColor(if (sz > CHAT_RAW_FILE_MAX_BYTES) Color.parseColor("#FCA5A5") else Color.parseColor("#94A3B8"))
                    textSize = 12.2f; setPadding(0, dp(6), 0, 0)
                })
            }
        }
        bigPreviewBox.addView(stageView)
        if (slideDir != 0) {
            stageView.translationX = (slideDir * dp(44)).toFloat()
            stageView.alpha = 0.72f
            stageView.animate().translationX(0f).alpha(1f).setDuration(155L).setInterpolator(DecelerateInterpolator()).start()
        }

        thumbStripRow.removeAllViews()
        if (chosenUris.size > 1) {
            chosenUris.forEachIndexed { idx, u ->
                val (tn, _, tm) = queryUriMeta(activity, u)
                val (tt, _) = classifyChatMediaType(tm, tn)
                val isCur = idx == selIdx
                val box = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(54), dp(54)).apply { marginEnd = dp(7) }
                    background = GradientDrawable().apply {
                        cornerRadius = dp(11).toFloat()
                        setColor(Color.parseColor("#141B2B"))
                        setStroke(dp(if (isCur) 2 else 1), if (isCur) Color.parseColor("#38BDF8") else Color.parseColor("#2AFFFFFF"))
                    }
                    setPadding(dp(if (isCur) 2 else 0), dp(if (isCur) 2 else 0), dp(if (isCur) 2 else 0), dp(if (isCur) 2 else 0))
                    alpha = if (isCur) 1f else 0.70f
                    setOnClickListener {
                        if (selIdx != idx) {
                            val dir = if (idx > selIdx) 1 else -1
                            selIdx = idx
                            refreshPreviewUi(dir)
                        }
                    }
                }
                val innerClip = FrameLayout(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(9).toFloat()) }
                    }
                    clipToOutline = true
                }
                if (tt == "IMAGE" || tt == "VIDEO") {
                    val tiv = ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        scaleType = ImageView.ScaleType.CENTER_CROP
                    }
                    Glide.with(activity).load(u).skipMemoryCache(true).diskCacheStrategy(DiskCacheStrategy.NONE).override(140, 140).centerCrop().into(tiv)
                    innerClip.addView(tiv)
                } else {
                    innerClip.addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                        setImageDrawable(FzGlyph("file_doc", if (tt == "PDF") Color.parseColor("#EF4444") else ACCENT_SKY))
                    })
                }
                box.addView(innerClip)
                thumbStripRow.addView(box)
            }
        }
    }

    btnAddMoreCameraPlus.setOnClickListener {
        if (chosenUris.size >= CHAT_MEDIA_MAX_SELECT) {
            Toast.makeText(activity, "Max $CHAT_MEDIA_MAX_SELECT items per batch", Toast.LENGTH_SHORT).show()
            return@setOnClickListener
        }
        openTelegramAttachSheetFn?.invoke(chosenUris.toList()) { updatedUris ->
            if (updatedUris.isNotEmpty()) {
                chosenUris.clear()
                chosenUris.addAll(updatedUris.take(CHAT_MEDIA_MAX_SELECT))
                selIdx = chosenUris.lastIndex
                refreshPreviewUi(0)
            }
        }
    }

    bigPreviewBox.setOnTouchListener { v, ev ->
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                swipeDownX = ev.rawX; swipeDownY = ev.rawY; swipeHandled = false; true
            }
            MotionEvent.ACTION_UP -> {
                val dx = ev.rawX - swipeDownX
                val dy = ev.rawY - swipeDownY
                if (chosenUris.size > 1 && kotlin.math.abs(dx) > dp(42) && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.3f) {
                    swipeHandled = true
                    if (dx < 0 && selIdx < chosenUris.lastIndex) {
                        selIdx++; v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); refreshPreviewUi(1)
                    } else if (dx > 0 && selIdx > 0) {
                        selIdx--; v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); refreshPreviewUi(-1)
                    }
                } else if (!swipeHandled && kotlin.math.abs(dx) < dp(12) && kotlin.math.abs(dy) < dp(12)) {
                    togglePreviewChrome()
                }
                true
            }
            else -> true
        }
    }

    btnCropEdit.setOnClickListener {
        if (selIdx !in chosenUris.indices) return@setOnClickListener
        val idxNow = selIdx
        openImageCropEditorDialog(activity, chosenUris[idxNow]) { editedUri ->
            if (idxNow in chosenUris.indices) {
                chosenUris[idxNow] = editedUri
                refreshPreviewUi(0)
            }
        }
    }
    btnDrawEdit.setOnClickListener {
        if (selIdx !in chosenUris.indices) return@setOnClickListener
        val idxNow = selIdx
        openImageDrawEditorDialog(activity, chosenUris[idxNow]) { editedUri ->
            if (idxNow in chosenUris.indices) {
                chosenUris[idxNow] = editedUri
                refreshPreviewUi(0)
            }
        }
    }
    btnPRemoveCur.setOnClickListener {
        if (selIdx in chosenUris.indices) {
            chosenUris.removeAt(selIdx)
            refreshPreviewUi(0)
        }
    }

    btnPSend.setOnClickListener {
        val finalList = chosenUris.toList()
        val cap = etCap.text.toString().trim()
        pDlg.dismiss()
        if (finalList.isEmpty()) return@setOnClickListener
        val rRef = activeReplyTarget
        val rQ = activeReplyCustomQuote
        etMsg.text?.clear()
        setChatDraftFor(activity, friend.uid, "")
        syncComposerActionGlyph()
        setReplyTarget(null, openKeyboard = false)
        playChatSoundFx(activity, isSend = true)
        uploadAndSendMediaUrisToFriend(
            activity = activity,
            friend = friend,
            uris = finalList,
            captionText = cap,
            replyToId = rRef?.id.orEmpty(),
            replyToSender = rRef?.let { resolveReplySenderLabel(it) }.orEmpty(),
            replyToPreview = rQ ?: rRef?.let { resolveReplyPreviewLine(it) }.orEmpty(),
            replyIsQuote = rQ != null,
            isViewOnce = viewOnceEnabled,
            forceOriginalHd = hdQualityEnabled
        )
    }

    refreshPreviewUi(0)
    pDlg.setContentView(pRoot)
    pDlg.window?.apply {
        setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
    }
    pRoot.alpha = 0f; pRoot.scaleX = 0.96f; pRoot.scaleY = 0.96f
    pDlg.show()
    pRoot.animate()
        .alpha(1f).scaleX(1f).scaleY(1f)
        .setDuration(180L).setInterpolator(DecelerateInterpolator())
        .withEndAction { onShownCleanup?.invoke() }
        .start()
}

@SuppressLint("SetTextI18n", "ClickableViewAccessibility")
        internal fun NovaChatUiContext.openAttachMediaSheet(existingUris: List<Uri> = emptyList(), onAddMoreResult: ((List<Uri>) -> Unit)? = null) {
    prewarmCloudinaryUploadConnectionAsync()
    val isAddMode = onAddMoreResult != null
    val pickedOrder = ArrayList<Uri>(existingUris)
    val aDlg = Dialog(activity)
    aDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

    val sheetH = (activity.resources.displayMetrics.heightPixels * 0.66f).toInt().coerceIn(dp(420), dp(620))
    val sheetRoot = FrameLayout(activity).apply {
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (isLight) intArrayOf(Color.parseColor("#FCFFFFFF"), Color.parseColor("#F4F7FC"))
            else intArrayOf(Color.parseColor("#FA151B29"), Color.parseColor("#FC0D111C"))
        ).apply {
            val r = dp(24).toFloat()
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            setStroke(dp(1), colHeaderStroke())
        }
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sheetH)
    }

    val mainCol = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
    }
    mainCol.addView(View(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(9); bottomMargin = dp(8)
        }
        background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(colTextSub()) }
    })

    val gridScroll = ScrollView(activity).apply {
        isVerticalScrollBarEnabled = false
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
    }
    val gridCol = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(4), dp(2), dp(4), dp(90))
    }
    gridScroll.addView(gridCol)
    mainCol.addView(gridScroll)
    sheetRoot.addView(mainCol)

    var selFabVisible = pickedOrder.isNotEmpty()
    val selActionFab = FrameLayout(activity).apply {
        elevation = dp(12).toFloat()
        visibility = if (selFabVisible) View.VISIBLE else View.GONE
        alpha = if (selFabVisible) 1f else 0f
        scaleX = if (selFabVisible) 1f else 0.72f
        scaleY = if (selFabVisible) 1f else 0.72f
        layoutParams = FrameLayout.LayoutParams(dp(56), dp(56), Gravity.BOTTOM or Gravity.END).apply {
            marginEnd = dp(16); bottomMargin = dp(82)
        }
    }
    val selCircleBtn = FrameLayout(activity).apply {
        layoutParams = FrameLayout.LayoutParams(dp(52), dp(52), Gravity.BOTTOM or Gravity.START)
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.parseColor("#38BDF8"), ACCENT_BLUE, Color.parseColor("#4F46E5"))
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(1), Color.parseColor("#55FFFFFF"))
        }
        addView(ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
            setImageDrawable(FzGlyph("send", Color.WHITE))
        })
    }
    val tvSelCountBadge = TextView(activity).apply {
        text = "${pickedOrder.size}"
        setTextColor(Color.WHITE); textSize = 10.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#0F172A"))
            setStroke(dp(2), Color.parseColor("#38BDF8"))
        }
        layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.TOP or Gravity.END)
    }
    selActionFab.addView(selCircleBtn)
    selActionFab.addView(tvSelCountBadge)
    springTap(selActionFab, 0.88f)
    sheetRoot.addView(selActionFab)

    val floatingPillFooter = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
        elevation = dp(14).toFloat()
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            if (isLight) intArrayOf(Color.parseColor("#F5FFFFFF"), Color.parseColor("#ECF0F6FF"))
            else intArrayOf(Color.parseColor("#EB182135"), Color.parseColor("#E6101624"))
        ).apply {
            cornerRadius = dp(28).toFloat()
            setStroke(dp(1), if (isLight) Color.parseColor("#240F172A") else Color.parseColor("#38FFFFFF"))
        }
        setPadding(dp(8), dp(6), dp(8), dp(6))
        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(54), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = dp(14)
        }
    }
    fun makeIconOnlyFooterBtn(iconKind: String, active: Boolean, tintOverride: Int = 0, onTap: () -> Unit): FrameLayout =
        FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(50), dp(42)).apply { marginEnd = dp(4); marginStart = dp(4) }
            background = if (active) GradientDrawable().apply {
                cornerRadius = dp(21).toFloat()
                setColor(Color.argb(if (isLight) 34 else 52, 59, 130, 246))
            } else null
            val icTint = when {
                active -> ACCENT_SKY
                tintOverride != 0 -> tintOverride
                else -> colIconTint()
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER)
                setImageDrawable(FzGlyph(iconKind, icTint))
            })
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onTap()
            }
        }.also { springTap(it, 0.86f) }

    var liveTileCamView: LiveCameraPreviewView? = null
    fun openSystemPickerFallback(mimes: Array<String>) {
        liveTileCamView?.stopCamera()
        aDlg.dismiss()
        val trigger = mediaPickerLauncherHook ?: return
        pendingMediaPickerTarget = friend to { uris ->
            if (uris.isEmpty()) return@to
            if (isAddMode) {
                val merged = LinkedHashSet<Uri>(pickedOrder)
                merged.addAll(uris)
                onAddMoreResult?.invoke(merged.toList().take(CHAT_MEDIA_MAX_SELECT))
            } else {
                openMediaSendPreviewDialog(uris)
            }
        }
        trigger.invoke(mimes)
    }

    fun finishSelectionToPreview(urisToSend: List<Uri>) {
        liveTileCamView?.stopCamera()
        aDlg.dismiss()
        if (urisToSend.isEmpty()) return
        if (isAddMode) onAddMoreResult?.invoke(urisToSend.take(CHAT_MEDIA_MAX_SELECT))
        else openMediaSendPreviewDialog(urisToSend.take(CHAT_MEDIA_MAX_SELECT))
    }

    fun launchLiveCameraCapture() {
        liveTileCamView?.stopCamera()
        aDlg.dismiss()
        openFullScreenLiveCameraDialog { snappedUri, dismissCamCb ->
            if (isAddMode) {
                val merged = ArrayList<Uri>(pickedOrder)
                merged.add(snappedUri)
                dismissCamCb?.invoke()
                onAddMoreResult?.invoke(merged.take(CHAT_MEDIA_MAX_SELECT))
            } else {
                val merged = ArrayList<Uri>(pickedOrder)
                merged.add(snappedUri)
                openMediaSendPreviewDialog(merged.take(CHAT_MEDIA_MAX_SELECT), onShownCleanup = dismissCamCb)
            }
        }
    }

    floatingPillFooter.addView(makeIconOnlyFooterBtn("photo_img", active = true) {
        openSystemPickerFallback(arrayOf("image/*", "video/*"))
    })
    floatingPillFooter.addView(makeIconOnlyFooterBtn("file_doc", active = false) {
        openSystemPickerFallback(arrayOf("application/pdf", "*/*"))
    })
    if (!isAddMode) {
        floatingPillFooter.addView(makeIconOnlyFooterBtn("music_note", active = false, tintOverride = GREEN) {
            liveTileCamView?.stopCamera()
            aDlg.dismiss()
            openQuickShareSongSheet()
        })
        floatingPillFooter.addView(makeIconOnlyFooterBtn("room_invite", active = false, tintOverride = Color.parseColor("#A855F7")) {
            liveTileCamView?.stopCamera()
            aDlg.dismiss()
            inviteFriendToRoom(activity, friend) { _, msg ->
                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
            }
        })
        floatingPillFooter.addView(makeIconOnlyFooterBtn("contract", active = false, tintOverride = Color.parseColor("#D4AF37")) {
            liveTileCamView?.stopCamera()
            aDlg.dismiss()
            openCreateAgreementSheet(activity, friend, isLight, activeChatBubbleCfg, activeChatTypeface) {
                agreementUiVersion++
                refreshAgreementBannerCb?.invoke()
            }
        })
    }
    sheetRoot.addView(floatingPillFooter)

    val badgeRefreshers = ArrayList<(Boolean) -> Unit>()
    fun syncAllSelectionBadges(animate: Boolean) {
        for (r in badgeRefreshers) r.invoke(animate)
        val cnt = pickedOrder.size
        tvSelCountBadge.text = "$cnt"
        val shouldShow = cnt > 0
        if (shouldShow != selFabVisible) {
            selFabVisible = shouldShow
            selActionFab.animate().cancel()
            if (shouldShow) {
                selActionFab.visibility = View.VISIBLE
                selActionFab.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(175L).setInterpolator(OvershootInterpolator(1.35f)).start()
            } else {
                selActionFab.animate().alpha(0f).scaleX(0.72f).scaleY(0.72f).setDuration(130L).withEndAction {
                    if (!selFabVisible) selActionFab.visibility = View.GONE
                }.start()
            }
        } else if (shouldShow && animate) {
            tvSelCountBadge.animate().cancel()
            tvSelCountBadge.scaleX = 0.75f; tvSelCountBadge.scaleY = 0.75f
            tvSelCountBadge.animate().scaleX(1f).scaleY(1f).setDuration(165L).setInterpolator(OvershootInterpolator(1.6f)).start()
        }
    }
    selActionFab.setOnClickListener { finishSelectionToPreview(pickedOrder.toList()) }

    val cellGap = dp(3)
    val screenW = activity.resources.displayMetrics.widthPixels
    val cellSize = ((screenW - dp(8) - cellGap * 2) / 3).coerceAtLeast(dp(96))
    val tallCamH = cellSize * 2 + cellGap

    fun makeGalleryMediaTile(item: GalleryMediaItem, tileH: Int): FrameLayout {
        val box = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(0, tileH, 1f)
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(if (isLight) Color.parseColor("#E2E8F0") else Color.parseColor("#141B2B"))
            }
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(9).toFloat()) }
            }
            clipToOutline = true
        }
        val innerMediaCard = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(9).toFloat()) }
            }
            clipToOutline = true
        }
        val iv = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        try { Glide.with(activity).load(item.uri).override(260, 260).centerCrop().into(iv) } catch (_: Throwable) {}
        innerMediaCard.addView(iv)

        if (item.isVideo && item.durationMs > 0L) {
            val durPill = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply { cornerRadius = dp(6).toFloat(); setColor(Color.parseColor("#B0000000")) }
                setPadding(dp(5), dp(2), dp(6), dp(2))
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply {
                    marginStart = dp(5); bottomMargin = dp(5)
                }
                addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(9), dp(9)).apply { marginEnd = dp(3) }
                    setImageDrawable(FzGlyph("play", Color.WHITE))
                })
                addView(TextView(activity).apply {
                    text = formatVideoDurationShort(item.durationMs)
                    setTextColor(Color.WHITE); textSize = 9.5f; setTypeface(null, Typeface.BOLD)
                })
            }
            innerMediaCard.addView(durPill)
        }
        box.addView(innerMediaCard)

        val tvCheck = TextView(activity).apply {
            gravity = Gravity.CENTER; textSize = 11f; setTypeface(null, Typeface.BOLD)
            layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.TOP or Gravity.END).apply {
                topMargin = dp(6); marginEnd = dp(6)
            }
        }
        val checkHitArea = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(42), dp(42), Gravity.TOP or Gravity.END)
            addView(tvCheck)
        }
        var wasSelected = pickedOrder.contains(item.uri)
        fun updateBadge(animate: Boolean) {
            val idx = pickedOrder.indexOf(item.uri)
            val isSel = idx >= 0
            if (isSel) {
                tvCheck.text = "${idx + 1}"
                tvCheck.setTextColor(Color.WHITE)
                tvCheck.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL; setColor(ACCENT_BLUE); setStroke(dp(2), Color.WHITE)
                }
                innerMediaCard.foreground = GradientDrawable().apply {
                    cornerRadius = dp(9).toFloat(); setColor(Color.TRANSPARENT); setStroke(dp(2), Color.parseColor("#38BDF8"))
                }
            } else {
                tvCheck.text = ""
                tvCheck.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL; setColor(Color.parseColor("#44000000")); setStroke(dp(2), Color.WHITE)
                }
                innerMediaCard.foreground = null
            }
            val targetSc = if (isSel) 0.85f else 1f
            if (animate && isSel != wasSelected) {
                innerMediaCard.animate().cancel()
                innerMediaCard.animate()
                    .scaleX(targetSc).scaleY(targetSc)
                    .setDuration(175L)
                    .setInterpolator(if (isSel) PathInterpolator(0.20f, 0.90f, 0.25f, 1.0f) else OvershootInterpolator(1.25f))
                    .start()
                tvCheck.animate().cancel()
                tvCheck.scaleX = 0.70f; tvCheck.scaleY = 0.70f
                tvCheck.animate().scaleX(1f).scaleY(1f).setDuration(170L).setInterpolator(OvershootInterpolator(1.6f)).start()
            } else if (!animate) {
                innerMediaCard.scaleX = targetSc; innerMediaCard.scaleY = targetSc
            }
            wasSelected = isSel
        }
        badgeRefreshers.add(::updateBadge)
        updateBadge(false)
        checkHitArea.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val idx = pickedOrder.indexOf(item.uri)
            if (idx >= 0) pickedOrder.removeAt(idx)
            else {
                if (pickedOrder.size >= CHAT_MEDIA_MAX_SELECT) {
                    Toast.makeText(activity, "Max $CHAT_MEDIA_MAX_SELECT items at once", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                pickedOrder.add(item.uri)
            }
            syncAllSelectionBadges(true)
        }
        box.setOnClickListener {
            if (pickedOrder.isEmpty() && !isAddMode) {
                finishSelectionToPreview(listOf(item.uri))
            } else {
                checkHitArea.performClick()
            }
        }
        box.addView(checkHitArea)
        return box
    }

    fun buildTopCameraAndGrid(mediaList: List<GalleryMediaItem>, needsGalleryPerm: Boolean) {
        gridCol.removeAllViews()
        badgeRefreshers.clear()

        val topSplit = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, tallCamH).apply {
                bottomMargin = cellGap
            }
        }
        val camTile = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply { marginEnd = cellGap }
            setBackgroundColor(Color.parseColor("#0F172A"))
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(10).toFloat()) }
            }
            clipToOutline = true
            setOnClickListener { launchLiveCameraCapture() }
        }
        val hasCamPerm = ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (hasCamPerm) {
            val liveV = LiveCameraPreviewView(activity, enableCapture = false).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            }
            liveTileCamView = liveV
            camTile.addView(liveV)
            liveV.startCamera()
        } else {
            camTile.addView(LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { bottomMargin = dp(8) }
                    setImageDrawable(FzGlyph("camera", Color.WHITE))
                })
                addView(TextView(activity).apply {
                    text = "Tap for\nLive Camera"
                    setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                })
            })
        }
        camTile.addView(FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(30), dp(30), Gravity.TOP or Gravity.END).apply {
                topMargin = dp(8); marginEnd = dp(8)
            }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#66000000")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                setImageDrawable(FzGlyph("camera", Color.WHITE))
            })
        })
        springTap(camTile, 0.96f)
        topSplit.addView(camTile)

        val right2x2 = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 2f)
        }
        if (needsGalleryPerm && mediaList.isEmpty()) {
            val permCard = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(colIconPillBg())
                    setStroke(dp(1), colHeaderStroke())
                }
                setPadding(dp(14), dp(14), dp(14), dp(14))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT)
            }
            permCard.addView(TextView(activity).apply {
                text = "Show Recent Photos Here"
                setTextColor(colTextPrimary()); textSize = 13.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            })
            permCard.addView(TextView(activity).apply {
                text = "Allow Gallery access for instant grid, or browse system picker"
                setTextColor(colTextSub()); textSize = 11f; gravity = Gravity.CENTER; setPadding(0, dp(5), 0, dp(12))
            })
            val btnAllowG = TextView(activity).apply {
                text = "Allow Gallery Access"
                setTextColor(Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(ACCENT_BLUE) }
                setPadding(dp(14), dp(8), dp(14), dp(8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                setOnClickListener {
                    val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.CAMERA)
                    } else {
                        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.CAMERA)
                    }
                    ActivityCompat.requestPermissions(activity, perms, 9412)
                    aDlg.dismiss()
                    Toast.makeText(activity, "Allow permission and tap Attach again", Toast.LENGTH_SHORT).show()
                }
            }
            val btnSysPick = TextView(activity).apply {
                text = "Open System Gallery ›"
                setTextColor(ACCENT_SKY); textSize = 11.6f; setTypeface(null, Typeface.BOLD)
                setOnClickListener { openSystemPickerFallback(arrayOf("image/*", "video/*")) }
            }
            permCard.addView(btnAllowG); permCard.addView(btnSysPick)
            right2x2.addView(permCard)
        } else {
            for (r in 0 until 2) {
                val subR = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                        if (r == 0) bottomMargin = cellGap
                    }
                }
                for (c in 0 until 2) {
                    val idx = r * 2 + c
                    if (idx < mediaList.size) {
                        val t = makeGalleryMediaTile(mediaList[idx], LinearLayout.LayoutParams.MATCH_PARENT)
                        if (c == 0) (t.layoutParams as LinearLayout.LayoutParams).marginEnd = cellGap
                        subR.addView(t)
                    } else {
                        subR.addView(View(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                                if (c == 0) marginEnd = cellGap
                            }
                        })
                    }
                }
                right2x2.addView(subR)
            }
        }
        topSplit.addView(right2x2)
        gridCol.addView(topSplit)

        var idx = 4
        while (idx < mediaList.size) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, cellSize).apply { bottomMargin = cellGap }
            }
            for (c in 0 until 3) {
                val k = idx + c
                if (k < mediaList.size) {
                    val t = makeGalleryMediaTile(mediaList[k], cellSize)
                    if (c < 2) (t.layoutParams as LinearLayout.LayoutParams).marginEnd = cellGap
                    row.addView(t)
                } else {
                    row.addView(View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(0, cellSize, 1f).apply { if (c < 2) marginEnd = cellGap }
                    })
                }
            }
            gridCol.addView(row)
            idx += 3
        }
        syncAllSelectionBadges(false)
    }

    if (hasGalleryReadPermission(activity)) {
        buildTopCameraAndGrid(emptyList(), needsGalleryPerm = false)
        queryRecentGalleryMediaAsync(activity, limit = 120) { list ->
            if (aDlg.isShowing) {
                liveTileCamView?.stopCamera()
                liveTileCamView = null
                buildTopCameraAndGrid(list, needsGalleryPerm = false)
            }
        }
    } else {
        buildTopCameraAndGrid(emptyList(), needsGalleryPerm = true)
    }

    aDlg.setOnDismissListener {
        liveTileCamView?.stopCamera()
        liveTileCamView = null
    }
    aDlg.setContentView(sheetRoot)
    aDlg.window?.apply {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setGravity(Gravity.BOTTOM)
        setLayout(WindowManager.LayoutParams.MATCH_PARENT, sheetH)
        setDimAmount(0.55f)
    }
    aDlg.show()
}

@SuppressLint("SetTextI18n", "ClickableViewAccessibility")
        internal fun NovaChatUiContext.openUnifiedMediaHubDialog(initialTab: String = "ALL") {
    val allMsgsHub = getLocalMessagesWith(activity, fKey)
    val hDlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
    val pageBg = if (isLight) Color.parseColor("#F4F7FC") else Color.parseColor("#070A10")
    val cardBg = if (isLight) Color.WHITE else Color.parseColor("#111726")
    val cardRim = if (isLight) Color.parseColor("#160F172A") else Color.parseColor("#22FFFFFF")

    val hRoot = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(pageBg)
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }
    val topB = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(14), dp(14) + lastSysTop, dp(14), dp(10))
    }
    val bBack = FrameLayout(activity).apply {
        layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(cardBg); setStroke(dp(1), cardRim) }
        addView(ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
            setImageDrawable(FzGlyph("back", colIconTint()))
        })
        setOnClickListener { hDlg.dismiss() }
    }
    topB.addView(bBack)
    val hTitleCol = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    }
    hTitleCol.addView(TextView(activity).apply {
        text = "Shared Media & Hub"
        setTextColor(colTextPrimary()); textSize = 17f; setTypeface(null, Typeface.BOLD)
    })
    hTitleCol.addView(TextView(activity).apply {
        text = "${friend.name} • ${allMsgsHub.size} total messages"
        setTextColor(colTextSub()); textSize = 11.2f
    })
    topB.addView(hTitleCol)
    hRoot.addView(topB)

    val tabs = listOf(
        "ALL" to "All",
        "AGREEMENT" to "Agreements",
        "PHOTO" to "Photos",
        "VIDEO" to "Videos",
        "SONG" to "Songs",
        "VOICE" to "Voice",
        "FILE" to "Files",
        "LINK" to "Links"
    )
    var activeTab = initialTab
    val tabViews = LinkedHashMap<String, TextView>()
    val tabRow = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(dp(14), dp(4), dp(14), dp(10))
    }
    val bodyScroll = ScrollView(activity).apply {
        isVerticalScrollBarEnabled = false
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
    }
    val bodyCol = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(4), dp(14), dp(28))
    }
    bodyScroll.addView(bodyCol)

    fun styleTabPills() {
        for ((k, tv) in tabViews) {
            val sel = k == activeTab
            tv.setTextColor(if (sel) Color.WHITE else colTextSub())
            tv.background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(if (sel) ACCENT_BLUE else cardBg)
                if (!sel) setStroke(dp(1), cardRim)
            }
        }
    }

    fun renderHubTab() {
        bodyCol.removeAllViews()
        val revMsgs = allMsgsHub.asReversed()
        val nowHubMs = System.currentTimeMillis()
        fun hasLiveVisualMedia(mm: DirectChatMessage): Boolean {
            val isFreshCloud = (nowHubMs - mm.tsMs) < 15L * 60_000L
            return if (mm.mediaType == "ALBUM") {
                val arr = try { JSONArray(mm.albumItemsJson.ifBlank { "[]" }) } catch (_: Throwable) { JSONArray() }
                var anyLive = false
                for (ai in 0 until arr.length()) {
                    val o = arr.optJSONObject(ai) ?: continue
                    val lp = o.optString("localPath", "")
                    val u = o.optString("url", "")
                    if ((lp.isNotBlank() && java.io.File(lp).exists() && java.io.File(lp).length() > 120L) || (isFreshCloud && u.startsWith("http"))) {
                        anyLive = true; break
                    }
                }
                anyLive
            } else {
                val hasLoc = mm.mediaLocalPath.isNotBlank() && java.io.File(mm.mediaLocalPath).let { it.exists() && it.length() > 120L }
                hasLoc || (isFreshCloud && mm.mediaUrl.startsWith("http"))
            }
        }
        val photos = revMsgs.filter { !it.isViewOnce && it.mediaType == "IMAGE" && hasLiveVisualMedia(it) }
        val videos = revMsgs.filter { !it.isViewOnce && it.mediaType == "VIDEO" && hasLiveVisualMedia(it) }
        val albums = revMsgs.filter { !it.isViewOnce && it.mediaType == "ALBUM" && hasLiveVisualMedia(it) }
        val songs = revMsgs.filter { it.songTitle.isNotBlank() }
        val voices = revMsgs.filter { it.mediaType == "VOICE" }
        val files = revMsgs.filter { it.mediaType == "PDF" || it.mediaType == "FILE" }
        val links = revMsgs.mapNotNull { m -> extractFirstUrlFromText(m.text)?.let { u -> m to u } }

        fun addGridVisuals(items: List<DirectChatMessage>) {
            if (items.isEmpty()) return
            val cols = 3
            var i = 0
            while (i < items.size) {
                val r = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(5) }
                }
                for (c in 0 until cols) {
                    val idx = i + c
                    if (idx < items.size) {
                        val mm = items[idx]
                        val cell = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(0, dp(108), 1f).apply { if (c < cols - 1) marginEnd = dp(5) }
                            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(colIconPillBg()) }
                            outlineProvider = object : ViewOutlineProvider() {
                                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(12).toFloat()) }
                            }
                            clipToOutline = true
                            setOnClickListener {
                                if (mm.mediaType == "ALBUM") {
                                    openAlbumGalleryViewer(activity, friend.uid, mm, 0,
                                        onShowInChat = { mid ->
                                            hDlg.dismiss()
                                            activeProfileDismissCb?.invoke()
                                            mainHandler.postDelayed({ if (dlg.isShowing) jumpToAndHighlightQuotedMessage(mid, "", false) }, 140L)
                                        },
                                        onReplyToMsg = { mid -> hDlg.dismiss(); activeProfileDismissCb?.invoke(); getFreshMessageById(mid)?.let { setReplyTarget(it, true) } },
                                        onDeleteMsg = { mid -> getFreshMessageById(mid)?.let { showSmartDeleteMessagesSheet(listOf(it)) } }
                                    )
                                } else {
                                    openChatMediaViewer(activity, friend.uid, mm,
                                        onShowInChat = { mid ->
                                            hDlg.dismiss()
                                            activeProfileDismissCb?.invoke()
                                            mainHandler.postDelayed({ if (dlg.isShowing) jumpToAndHighlightQuotedMessage(mid, "", false) }, 140L)
                                        },
                                        onReplyToMsg = { mid -> hDlg.dismiss(); activeProfileDismissCb?.invoke(); getFreshMessageById(mid)?.let { setReplyTarget(it, true) } },
                                        onDeleteMsg = { mid -> getFreshMessageById(mid)?.let { showSmartDeleteMessagesSheet(listOf(it)) } },
                                        onCreateStickerFromFile = { f ->
                                            hDlg.dismiss()
                                            openStickerCreatorDialog(activity, f) { outStk, sendNow ->
                                                if (sendNow) uploadAndSendStickerFileToFriend(activity, friend, outStk)
                                                else Toast.makeText(activity, "Sticker saved to your pack!", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        val iv = ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                            scaleType = ImageView.ScaleType.CENTER_CROP
                        }
                        val srcAny: Any? = if (mm.mediaType == "ALBUM") {
                            val fo = try { JSONArray(mm.albumItemsJson).optJSONObject(0) } catch (_: Throwable) { null }
                            fo?.optString("localPath", "")?.takeIf { it.isNotBlank() && java.io.File(it).exists() }?.let { java.io.File(it) }
                                ?: fo?.optString("url", "")?.takeIf { it.startsWith("http") }
                        } else {
                            (if (mm.mediaType == "VIDEO") getCachedVideoThumbFile(activity, mm.id).takeIf { it.exists() && it.length() > 512L } else null)
                                ?: mm.mediaLocalPath.takeIf { it.isNotBlank() && java.io.File(it).exists() }?.let { java.io.File(it) }
                                ?: (if (mm.mediaType == "VIDEO") buildCloudinaryVideoPosterUrl(mm.mediaUrl).takeIf { it.isNotBlank() } else null)
                                ?: mm.mediaUrl.takeIf { it.startsWith("http") }
                        }
                        if (srcAny != null) try { Glide.with(activity).load(srcAny).override(240, 240).centerCrop().into(iv) } catch (_: Throwable) {}
                        cell.addView(iv)
                        if (mm.mediaType == "VIDEO") {
                            cell.addView(FrameLayout(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER)
                                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#99000000")) }
                                addView(ImageView(activity).apply {
                                    layoutParams = FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER)
                                    setImageDrawable(FzGlyph("play", Color.WHITE))
                                })
                            })
                        } else if (mm.mediaType == "ALBUM") {
                            cell.addView(TextView(activity).apply {
                                text = mm.mediaFileName.ifBlank { "Album" }
                                setTextColor(Color.WHITE); textSize = 9.5f; setTypeface(null, Typeface.BOLD)
                                background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(Color.parseColor("#AA000000")) }
                                setPadding(dp(6), dp(2), dp(6), dp(2))
                                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply { marginEnd = dp(5); bottomMargin = dp(5) }
                            })
                        }
                        r.addView(cell)
                    } else {
                        r.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(108), 1f) })
                    }
                }
                bodyCol.addView(r)
                i += cols
            }
        }

        fun addHubSectionLabel(txt: String) {
            bodyCol.addView(TextView(activity).apply {
                text = txt; setTextColor(colTextSub()); textSize = 11f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
                setPadding(dp(2), dp(10), 0, dp(7))
            })
        }

        fun addSongRows(items: List<DirectChatMessage>) {
            for (sm in items) {
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(15).toFloat(); setColor(cardBg); setStroke(dp(1), cardRim) }
                    setPadding(dp(10), dp(9), dp(10), dp(9))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                    setOnClickListener {
                        handleChatSongToggle(NovaTrack(sm.songId.ifBlank { "sh_${sm.id}" }, sm.songTitle, sm.songArtist, sm.songStreamUrl, sm.songArtUrl.takeIf { it.isNotBlank() }, false))
                    }
                }
                val ivA = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(11) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(10).toFloat()) }
                    }
                    clipToOutline = true
                }
                if (sm.songArtUrl.startsWith("http")) Glide.with(activity).load(sm.songArtUrl).override(110, 110).centerCrop().into(ivA)
                else { ivA.setBackgroundColor(ACCENT_BLUE); ivA.setImageDrawable(FzGlyph("headphones", Color.WHITE)) }
                val tc = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) } }
                tc.addView(TextView(activity).apply { text = sm.songTitle; setTextColor(colTextPrimary()); textSize = 13.5f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                tc.addView(TextView(activity).apply { text = "${sm.songArtist.ifBlank { "NovaMusic" }} • ${formatChatClockTime(sm.tsMs)}"; setTextColor(colTextSub()); textSize = 11f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                row.addView(ivA); row.addView(tc)
                row.addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(GREEN) }
                    addView(ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER); setImageDrawable(FzGlyph("play", Color.WHITE)) })
                })
                bodyCol.addView(row)
            }
        }

        fun addVoiceRows(items: List<DirectChatMessage>) {
            for (vm in items) {
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(15).toFloat(); setColor(cardBg); setStroke(dp(1), cardRim) }
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                    setOnClickListener { toggleVoicePlayback(activity, friend.uid, vm) }
                }
                row.addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(11) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(ACCENT_BLUE) }
                    addView(ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER); setImageDrawable(FzGlyph("mic", Color.WHITE)) })
                })
                val tc = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                tc.addView(TextView(activity).apply {
                    text = "Voice Message • ${formatVoiceDurationShort(vm.voiceDurationMs)}"
                    setTextColor(colTextPrimary()); textSize = 13.4f; setTypeface(null, Typeface.BOLD)
                })
                tc.addView(TextView(activity).apply {
                    text = "${if (vm.senderUid == myUid) "You" else friend.name} • ${formatChatDayDivider(vm.tsMs)}, ${formatChatClockTime(vm.tsMs)}"
                    setTextColor(colTextSub()); textSize = 11f
                })
                row.addView(tc)
                row.addView(TextView(activity).apply {
                    text = "Jump"
                    setTextColor(ACCENT_SKY); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                    setPadding(dp(10), dp(6), dp(6), dp(6))
                    setOnClickListener { hDlg.dismiss(); activeProfileDismissCb?.invoke(); mainHandler.postDelayed({ if (dlg.isShowing) jumpToAndHighlightQuotedMessage(vm.id, "", false) }, 120L) }
                })
                bodyCol.addView(row)
            }
        }

        fun addFileRows(items: List<DirectChatMessage>) {
            for (fm in items) {
                val isPdf = fm.mediaType == "PDF"
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(15).toFloat(); setColor(cardBg); setStroke(dp(1), cardRim) }
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                    setOnClickListener { openChatMediaViewer(activity, friend.uid, fm) }
                }
                row.addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(11) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (isPdf) Color.parseColor("#EF4444") else ACCENT_SKY) }
                    addView(ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER); setImageDrawable(FzGlyph("file_doc", Color.WHITE)) })
                })
                val tc = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                tc.addView(TextView(activity).apply {
                    text = fm.mediaFileName.ifBlank { if (isPdf) "Document.pdf" else "File" }
                    setTextColor(colTextPrimary()); textSize = 13.4f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                tc.addView(TextView(activity).apply {
                    text = "${formatMediaSizeShort(fm.mediaSizeBytes).ifBlank { fm.mediaType }} • ${formatChatDayDivider(fm.tsMs)}"
                    setTextColor(colTextSub()); textSize = 11f
                })
                row.addView(tc)
                bodyCol.addView(row)
            }
        }

        fun addLinkRows(items: List<Pair<DirectChatMessage, String>>) {
            for ((lm, urlStr) in items) {
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(15).toFloat(); setColor(cardBg); setStroke(dp(1), cardRim) }
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                    setOnClickListener {
                        try { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(urlStr)).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }) }
                        catch (_: Throwable) {}
                    }
                }
                row.addView(TextView(activity).apply { text = urlStr; setTextColor(ACCENT_SKY); textSize = 12.8f; setTypeface(null, Typeface.BOLD); maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
                row.addView(TextView(activity).apply {
                    text = "${if (lm.senderUid == myUid) "You" else friend.name} • ${formatChatDayDivider(lm.tsMs)}, ${formatChatClockTime(lm.tsMs)}"
                    setTextColor(colTextSub()); textSize = 10.6f; setPadding(0, dp(3), 0, 0)
                })
                bodyCol.addView(row)
            }
        }

        when (activeTab) {
            "AGREEMENT" -> {
                populateAgreementsTabList(
                    activity = activity,
                    friend = friend,
                    container = bodyCol,
                    isLight = isLight,
                    bubbleCfg = activeChatBubbleCfg,
                    chatTypeface = activeChatTypeface
                ) {
                    agreementUiVersion++
                    renderHubTab()
                    refreshAgreementBannerCb?.invoke()
                    renderChatMessages(false)
                }
            }
            "PHOTO" -> addGridVisuals(photos + albums)
            "VIDEO" -> addGridVisuals(videos)
            "SONG" -> addSongRows(songs)
            "VOICE" -> addVoiceRows(voices)
            "FILE" -> addFileRows(files)
            "LINK" -> addLinkRows(links)
            else -> {
                val allAgrs = getAgreementsWith(activity, friend.uid)
                if (allAgrs.isNotEmpty()) {
                    addHubSectionLabel("AGREEMENTS (${allAgrs.size})")
                    val agrWrap = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                    populateAgreementsTabList(activity, friend, agrWrap, isLight, activeChatBubbleCfg, activeChatTypeface) {
                        agreementUiVersion++
                        renderHubTab()
                        refreshAgreementBannerCb?.invoke()
                        renderChatMessages(false)
                    }
                    bodyCol.addView(agrWrap)
                }
                val visAll = (photos + videos + albums).sortedByDescending { it.tsMs }
                if (visAll.isNotEmpty()) { addHubSectionLabel("PHOTOS & VIDEOS (${visAll.size})"); addGridVisuals(visAll.take(12)) }
                if (songs.isNotEmpty()) { addHubSectionLabel("SONGS (${songs.size})"); addSongRows(songs.take(8)) }
                if (voices.isNotEmpty()) { addHubSectionLabel("VOICE MESSAGES (${voices.size})"); addVoiceRows(voices.take(8)) }
                if (files.isNotEmpty()) { addHubSectionLabel("FILES & PDFS (${files.size})"); addFileRows(files.take(8)) }
                if (links.isNotEmpty()) { addHubSectionLabel("LINKS (${links.size})"); addLinkRows(links.take(8)) }
            }
        }
        if (bodyCol.childCount == 0) {
            bodyCol.addView(TextView(activity).apply {
                text = "No shared items in this category yet"
                setTextColor(colTextSub()); textSize = 13f; gravity = Gravity.CENTER
                setPadding(dp(20), dp(48), dp(20), dp(48))
            })
        }
    }

    for ((tk, tLbl) in tabs) {
        val pill = TextView(activity).apply {
            text = tLbl; textSize = 11.8f; setTypeface(null, Typeface.BOLD)
            setPadding(dp(14), dp(7), dp(14), dp(7))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(7) }
            setOnClickListener { activeTab = tk; styleTabPills(); renderHubTab() }
        }
        tabViews[tk] = pill; tabRow.addView(pill)
    }
    styleTabPills()
    hRoot.addView(HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false; addView(tabRow) })
    hRoot.addView(bodyScroll)
    renderHubTab()

    hDlg.setContentView(hRoot)
    hDlg.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
    hDlg.show()
}

@SuppressLint("SetTextI18n", "ClickableViewAccessibility")
        internal fun NovaChatUiContext.openPinnedMessagesViewerDialog() {
    val initialPins = resolveActivePinnedMessagesOrdered()
    if (initialPins.isEmpty()) {
        Toast.makeText(activity, "No pinned messages yet", Toast.LENGTH_SHORT).show()
    } else {
        val pDlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val pRoot = FrameLayout(activity).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val pWp = ChatWallpaperView(activity, isLight).apply {
            wallpaperConfig = getChatWallpaperConfig(activity, myUid, friend.uid)
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        pRoot.addView(pWp)

        val pScroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val pListCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(80) + lastSysTop, dp(12), dp(96) + lastEffBottom)
        }
        pScroll.addView(pListCol)
        pRoot.addView(pScroll)

        // Floating Top Bar: Frosted Back Circle + Centered Telegram "N Pinned Messages" Glass Pill
        val pTopBar = FrameLayout(activity).apply {
            setPadding(dp(14), dp(12) + lastSysTop, dp(14), dp(14))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (isLight) intArrayOf(Color.parseColor("#EEF5F8FD"), Color.parseColor("#88F5F8FD"), Color.TRANSPARENT)
                else intArrayOf(Color.parseColor("#EE070A10"), Color.parseColor("#88070A10"), Color.TRANSPARENT)
            )
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)
        }
        val btnPBack = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER_VERTICAL or Gravity.START)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, colHeaderBg()).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(1), colHeaderStroke())
            }
            elevation = dp(7).toFloat()
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                setImageDrawable(FzGlyph("back", colIconTint()))
            })
            setOnClickListener { pDlg.dismiss() }
        }
        springTap(btnPBack, 0.88f)

        val pTitlePill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, colHeaderBg()).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), colHeaderStroke())
            }
            elevation = dp(7).toFloat()
            setPadding(dp(16), dp(10), dp(18), dp(10))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        }
        pTitlePill.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(8) }
            setImageDrawable(FzGlyph("pin_tilt", ACCENT_SKY))
        })
        val tvPCountPill = TextView(activity).apply {
            setTextColor(colTextPrimary()); textSize = 15.2f; setTypeface(null, Typeface.BOLD)
        }
        pTitlePill.addView(tvPCountPill)
        pTopBar.addView(btnPBack)
        pTopBar.addView(pTitlePill)
        pRoot.addView(pTopBar)

        // Floating Bottom Bar: Sleek Telegram "Unpin all Messages" Glass Pill
        val pBottomBar = FrameLayout(activity).apply {
            setPadding(dp(14), dp(10), dp(14), dp(14) + lastEffBottom)
            background = GradientDrawable(
                GradientDrawable.Orientation.BOTTOM_TOP,
                if (isLight) intArrayOf(Color.parseColor("#F5EDF3FB"), Color.parseColor("#C2EDF3FB"), Color.TRANSPARENT)
                else intArrayOf(Color.parseColor("#F5070A10"), Color.parseColor("#C2070A10"), Color.TRANSPARENT)
            )
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
        }
        val btnUnpinAll = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, colHeaderBg()).apply {
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), colHeaderStroke())
            }
            elevation = dp(8).toFloat()
            setPadding(dp(18), dp(13), dp(18), dp(13))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        btnUnpinAll.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(8) }
            setImageDrawable(FzGlyph("unpin", Color.parseColor("#F87171")))
        })
        val tvUnpinAllLbl = TextView(activity).apply {
            text = "Unpin all Messages"
            setTextColor(colTextPrimary()); textSize = 14.4f; setTypeface(null, Typeface.BOLD)
        }
        btnUnpinAll.addView(tvUnpinAllLbl)
        springTap(btnUnpinAll, 0.96f)
        pBottomBar.addView(btnUnpinAll)
        pRoot.addView(pBottomBar)

        ViewCompat.setOnApplyWindowInsetsListener(pRoot) { _, insets ->
            val sTop = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top.coerceAtLeast(lastSysTop)
            val nBot = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom.coerceAtLeast(lastEffBottom)
            pTopBar.setPadding(dp(14), dp(10) + sTop, dp(14), dp(14))
            pBottomBar.setPadding(dp(14), dp(10), dp(14), dp(14) + nBot)
            pListCol.setPadding(dp(12), dp(78) + sTop, dp(12), dp(96) + nBot)
            insets
        }

        lateinit var renderPinnedViewerItems: () -> Unit

        fun buildPinnedCard(pm: DirectChatMessage): LinearLayout {
            val isAiM = pm.isAiReply || pm.senderUid == "__nova_ai__"
            val isMineM = !isAiM && pm.senderUid == myUid
            val hasVisualEdge = !pm.isViewOnce && (pm.mediaType == "IMAGE" || pm.mediaType == "VIDEO" || pm.mediaType == "GIF" || pm.mediaType == "ALBUM") && resolvePinnedMessageThumbAny(pm) != null
            val cardMaxW = (activity.resources.displayMetrics.widthPixels * 0.88f).toInt().coerceIn(dp(264), dp(374))
            val cardBg = if (isMineM) {
                GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    if (isLight) intArrayOf(Color.parseColor("#3B82F6"), Color.parseColor("#2563EB"))
                    else intArrayOf(Color.parseColor("#3554D6"), Color.parseColor("#1E3A8A"))
                ).apply { cornerRadius = dp(20).toFloat() }
            } else {
                GradientDrawable().apply {
                    cornerRadius = dp(20).toFloat()
                    setColor(if (isLight) Color.WHITE else Color.parseColor("#141B2B"))
                    setStroke(dp(1), if (isLight) Color.parseColor("#1A0F172A") else Color.parseColor("#26FFFFFF"))
                }
            }
            val ink = if (isMineM) Color.WHITE else colTextPrimary()
            val subInk = if (isMineM) Color.parseColor("#DBEAFE") else colTextSub()
            val linkInk = if (isMineM) Color.parseColor("#FEF08A") else ACCENT_SKY
            val hairCol = if (isMineM) Color.parseColor("#2BFFFFFF") else (if (isLight) Color.parseColor("#160F172A") else Color.parseColor("#1EFFFFFF"))

            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = cardBg
                elevation = dp(4).toFloat()
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(20).toFloat()) }
                }
                clipToOutline = true
                layoutParams = LinearLayout.LayoutParams(cardMaxW, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    gravity = if (isMineM) Gravity.END else Gravity.START
                    bottomMargin = dp(12)
                }
            }

            // 1. Sleek Header Strip (Sender + Forwarded + Timestamp)
            val hRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(13), dp(10), dp(13), dp(7))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            hRow.addView(TextView(activity).apply {
                text = buildString {
                    append(resolveReplySenderLabel(pm))
                    if (pm.isForwarded) append("  •  Forwarded")
                }
                setTextColor(if (isMineM) Color.parseColor("#FEF08A") else ACCENT_SKY)
                textSize = 11.8f; setTypeface(null, Typeface.BOLD)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            hRow.addView(TextView(activity).apply {
                text = formatChatClockTime(pm.tsMs)
                setTextColor(subInk); textSize = 10.6f; setTypeface(null, Typeface.BOLD)
            })
            card.addView(hRow)

            // 2. Full-bleed Edge-to-Edge Visual Media (Telegram exact look!) OR rich attachment body
            if (hasVisualEdge) {
                val thumbAny = resolvePinnedMessageThumbAny(pm)!!
                val imgBox = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(216))
                    setBackgroundColor(Color.parseColor("#0F172A"))
                    setOnClickListener {
                        if (pm.mediaType == "ALBUM") openMediaWithTgMenu(pm, 0)
                        else if (pm.mediaType == "IMAGE" || pm.mediaType == "VIDEO") openMediaWithTgMenu(pm, -1)
                    }
                }
                val iv = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
                if (pm.mediaType == "GIF") {
                    loadSmoothGifIntoImageView(activity, iv, thumbAny, maxDimPx = 560, centerCrop = true)
                } else {
                    try { Glide.with(activity).load(thumbAny).override(720, 540).centerCrop().into(iv) } catch (_: Throwable) {}
                }
                imgBox.addView(iv)
                if (pm.mediaType == "VIDEO") {
                    imgBox.addView(FrameLayout(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(46), dp(46), Gravity.CENTER)
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#AA000000")) }
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
                            setImageDrawable(FzGlyph("play", Color.WHITE))
                        })
                    })
                } else if (pm.mediaType == "ALBUM") {
                    imgBox.addView(TextView(activity).apply {
                        text = "ALBUM • ${pm.mediaFileName.ifBlank { "Photos" }}"
                        setTextColor(Color.WHITE); textSize = 10f; setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#B8080D18")) }
                        setPadding(dp(9), dp(4), dp(9), dp(4))
                        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply {
                            marginStart = dp(10); bottomMargin = dp(10)
                        }
                    })
                }
                card.addView(imgBox)
            } else if (pm.mediaType == "STICKER") {
                val thumbAny = resolvePinnedMessageThumbAny(pm)
                if (thumbAny != null) {
                    val ivStk = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(124), dp(124)).apply { marginStart = dp(13); bottomMargin = dp(6) }
                        scaleType = ImageView.ScaleType.FIT_CENTER
                    }
                    loadStickerIntoImageView(activity, thumbAny, ivStk, 240)
                    card.addView(ivStk)
                }
            } else if (pm.songTitle.isNotBlank()) {
                val sRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(13).toFloat()
                        setColor(if (isMineM) Color.parseColor("#2B0A1633") else colIconPillBg())
                    }
                    setPadding(dp(10), dp(9), dp(10), dp(9))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        marginStart = dp(11); marginEnd = dp(11); bottomMargin = dp(8)
                    }
                    setOnClickListener {
                        handleChatSongToggle(NovaTrack(pm.songId.ifBlank { "pin_${pm.id}" }, pm.songTitle, pm.songArtist, pm.songStreamUrl, pm.songArtUrl.takeIf { it.isNotBlank() }, false))
                    }
                }
                val ivA = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(10) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(9).toFloat()) }
                    }
                    clipToOutline = true
                }
                if (pm.songArtUrl.startsWith("http")) Glide.with(activity).load(pm.songArtUrl).override(96, 96).centerCrop().into(ivA)
                else { ivA.setBackgroundColor(ACCENT_BLUE); ivA.setImageDrawable(FzGlyph("headphones", Color.WHITE)) }
                val tc = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                tc.addView(TextView(activity).apply { text = pm.songTitle; setTextColor(ink); textSize = 13.6f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                tc.addView(TextView(activity).apply { text = pm.songArtist.ifBlank { "NovaMusic" }; setTextColor(subInk); textSize = 11.2f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                sRow.addView(ivA); sRow.addView(tc)
                sRow.addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(GREEN) }
                    addView(ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER); setImageDrawable(FzGlyph("play", Color.WHITE)) })
                })
                card.addView(sRow)
            } else if (pm.mediaType == "VOICE") {
                val vRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(13).toFloat()
                        setColor(if (isMineM) Color.parseColor("#2B0A1633") else colIconPillBg())
                    }
                    setPadding(dp(10), dp(9), dp(10), dp(9))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        marginStart = dp(11); marginEnd = dp(11); bottomMargin = dp(8)
                    }
                    setOnClickListener { toggleVoicePlayback(activity, friend.uid, pm) }
                }
                vRow.addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(9) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(ACCENT_SKY) }
                    addView(ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER); setImageDrawable(FzGlyph("mic", Color.WHITE)) })
                })
                vRow.addView(TextView(activity).apply {
                    text = "Voice Message • ${formatVoiceDurationShort(pm.voiceDurationMs)}"
                    setTextColor(ink); textSize = 13.2f; setTypeface(null, Typeface.BOLD)
                })
                card.addView(vRow)
            } else if (pm.mediaType == "PDF" || pm.mediaType == "FILE") {
                val isPdf = pm.mediaType == "PDF"
                val fRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(13).toFloat()
                        setColor(if (isMineM) Color.parseColor("#2B0A1633") else colIconPillBg())
                    }
                    setPadding(dp(10), dp(9), dp(10), dp(9))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        marginStart = dp(11); marginEnd = dp(11); bottomMargin = dp(8)
                    }
                    setOnClickListener { openChatMediaViewer(activity, friend.uid, pm) }
                }
                fRow.addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(9) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (isPdf) Color.parseColor("#EF4444") else ACCENT_SKY) }
                    addView(ImageView(activity).apply { layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER); setImageDrawable(FzGlyph("file_doc", Color.WHITE)) })
                })
                val fc = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                fc.addView(TextView(activity).apply { text = pm.mediaFileName.ifBlank { if (isPdf) "Document.pdf" else "File" }; setTextColor(ink); textSize = 13.2f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                fc.addView(TextView(activity).apply { text = formatMediaSizeShort(pm.mediaSizeBytes).ifBlank { pm.mediaType }; setTextColor(subInk); textSize = 10.6f })
                fRow.addView(fc)
                card.addView(fRow)
            }

            // 3. Body Text / Caption (with iOS Emojis + Clickable Links!)
            if (pm.text.isNotBlank()) {
                card.addView(TextView(activity).apply {
                    text = buildRichChatTextWithCustomEmojis(activity, pm.text, dp(24), linkInk, liftPx = dp(1), onDarkBg = isMineM || !isLight, enableMarkdown = pm.useMarkdown)
                    typeface = activeChatTypeface
                    setTextColor(ink); textSize = 14.4f
                    setLineSpacing(dp(3).toFloat(), 1.16f)
                    movementMethod = android.text.method.LinkMovementMethod.getInstance()
                    linksClickable = true
                    setPadding(dp(13), if (hasVisualEdge) dp(10) else dp(2), dp(13), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                })
            }

            // 4. Clean Hairline Action Strip: [👁 Go to Message]  |  [📌 Unpin]
            card.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                setBackgroundColor(hairCol)
            })
            val foot = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val btnShowChat = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                setPadding(dp(8), dp(10), dp(8), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(6) }
                    setImageDrawable(FzGlyph("eye", if (isMineM) Color.WHITE else ACCENT_SKY))
                })
                addView(TextView(activity).apply {
                    text = "Go to Message"
                    setTextColor(if (isMineM) Color.WHITE else ACCENT_SKY)
                    textSize = 12f; setTypeface(null, Typeface.BOLD)
                })
                setOnClickListener {
                    pDlg.dismiss()
                    jumpToAndHighlightQuotedMessage(pm.id, "", false)
                }
            }
            val footDiv = View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(1), dp(20))
                setBackgroundColor(hairCol)
            }
            val btnUnpinOne = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                setPadding(dp(8), dp(10), dp(8), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(6) }
                    setImageDrawable(FzGlyph("unpin", if (isMineM) Color.parseColor("#FDE047") else Color.parseColor("#F59E0B")))
                })
                addView(TextView(activity).apply {
                    text = "Unpin"
                    setTextColor(if (isMineM) Color.parseColor("#FDE047") else Color.parseColor("#F59E0B"))
                    textSize = 12f; setTypeface(null, Typeface.BOLD)
                })
                setOnClickListener {
                    unpinChatMessage(activity, friend.uid, pm.id)
                    renderPinnedViewerItems()
                }
            }
            springTap(btnShowChat, 0.94f); springTap(btnUnpinOne, 0.94f)
            foot.addView(btnShowChat); foot.addView(footDiv); foot.addView(btnUnpinOne)
            card.addView(foot)
            return card
        }

        renderPinnedViewerItems = {
            val curPins = resolveActivePinnedMessagesOrdered().sortedBy { it.tsMs }
            if (curPins.isEmpty()) {
                try { pDlg.dismiss() } catch (_: Throwable) {}
            } else {
                val n = curPins.size
                tvPCountPill.text = "$n Pinned Message${if (n == 1) "" else "s"}"
                tvUnpinAllLbl.text = if (n == 1) "Unpin Message" else "Unpin all Messages"
                pListCol.removeAllViews()
                var lastDay = -1
                for (pm in curPins) {
                    val dBuck = chatDayBucket(pm.tsMs)
                    if (dBuck != lastDay) {
                        lastDay = dBuck
                        pListCol.addView(LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                            setPadding(0, dp(4), 0, dp(10))
                            addView(TextView(activity).apply {
                                text = formatChatDayDivider(pm.tsMs)
                                setTextColor(colDatePillFg()); textSize = 11f; setTypeface(null, Typeface.BOLD)
                                background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(colDatePillBg()) }
                                setPadding(dp(12), dp(4), dp(12), dp(4))
                            })
                        })
                    }
                    pListCol.addView(buildPinnedCard(pm))
                }
            }
        }

        btnUnpinAll.setOnClickListener {
            val cntNow = resolveActivePinnedMessagesOrdered().size
            showGlassConfirmSheet(
                title = if (cntNow <= 1) "Unpin Message?" else "Unpin all $cntNow Messages?",
                subtitle = "This will unpin ${if (cntNow <= 1) "this message" else "all $cntNow pinned messages"} for both you and ${friend.name}.",
                confirmLabel = if (cntNow <= 1) "Unpin" else "Unpin All",
                confirmBg = Color.parseColor("#EF4444"),
                confirmTextCol = Color.WHITE
            ) {
                pDlg.dismiss()
                unpinAllChatMessages(activity, friend.uid)
            }
        }

        val viewerPinWatcher: (String, String) -> Unit = { changedKey, _ ->
            if (changedKey == fKey && pDlg.isShowing) {
                renderPinnedViewerItems()
            }
        }
        chatPinListeners.add(viewerPinWatcher)
        pDlg.setOnDismissListener {
            chatPinListeners.remove(viewerPinWatcher)
        }

        renderPinnedViewerItems()
        pDlg.setContentView(pRoot)
        pDlg.window?.apply {
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            if (isChatScreenshotBlocked(activity, myUid, friend.uid)) {
                addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        pDlg.show()
        pScroll.post { pScroll.fullScroll(View.FOCUS_DOWN) }
    }
}
