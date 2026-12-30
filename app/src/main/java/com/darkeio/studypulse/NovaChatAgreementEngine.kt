package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DatePickerDialog
import android.app.Dialog
import android.app.TimePickerDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import com.bumptech.glide.Glide
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.darkeio.studypulse.NovaChatEngine.appendLocalMessageFast
import com.darkeio.studypulse.NovaChatEngine.formatChatClockTime
import com.darkeio.studypulse.NovaChatEngine.getLocalMessagesWith
import com.darkeio.studypulse.NovaChatEngine.notifyChatUpdated
import com.darkeio.studypulse.NovaChatEngine.playChatSoundFx
import com.darkeio.studypulse.NovaChatEngine.postStackedChatNotification
import com.darkeio.studypulse.NovaChatEngine.pushEphemeralBridgePacket
import com.darkeio.studypulse.NovaChatEngine.saveLocalMessagesImmediatelySync
import com.darkeio.studypulse.NovaChatEngine.saveLocalMessagesWith
import com.darkeio.studypulse.NovaChatEngine.scopedChatKey
import com.darkeio.studypulse.NovaChatEngine.triggerVercelChatPushAsync
import com.darkeio.studypulse.NovaChatMediaEngine.ChatBubbleConfig
import com.darkeio.studypulse.NovaChatMediaEngine.ChatChromeOverlayDrawable
import com.darkeio.studypulse.NovaChatMediaEngine.ResolvedChatChrome
import com.darkeio.studypulse.NovaChatMediaEngine.resolveChatChromeStyle
import com.darkeio.studypulse.NovaFriendZone.DirectChatMessage
import com.darkeio.studypulse.NovaFriendZone.FriendProfile
import com.darkeio.studypulse.NovaFriendZone.ioExec
import com.darkeio.studypulse.NovaFriendZone.isAppInForeground
import com.darkeio.studypulse.NovaFriendZone.mainHandler
import com.darkeio.studypulse.NovaFriendZone.resolveMyName
import com.darkeio.studypulse.NovaFriendZone.resolveMyPhotoUrl
import com.darkeio.studypulse.NovaFriendZone.resolveMyUid
import com.darkeio.studypulse.NovaFriendZone.safeKey
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * NovaChatAgreementEngine — Modular Promise & Agreement System for NovaPulse Friend Zone Chat.
 * - Supports Daily Routine, Weekly Custom Days, One-Time Promise & Mutual Agreements
 * - File-backed per-chat persistence + Real-Time E2EE Sync (CHAT_AGREEMENT packets)
 * - Role-Aware Live Pinned Banner (Signer gets Action Button; Witness gets Live Timer + Remind)
 * - Zero-duplicate deterministic Completion & Missed/Penalty chat cards
 * - Synced to active Chat Header & Footer Chrome Style, Light/Dark Theme & Chat Font
 */
internal object NovaChatAgreementEngine {

    internal data class ChatAgreement(
        val id: String,
        val title: String,
        val content: String,
        val type: String = "DAILY", // DAILY | WEEKLY | ONETIME | MUTUAL
        val daysCsv: String = "1,2,3,4,5,6,7", // 1=Mon .. 7=Sun
        val oneTimeDateKey: String = "", // yyyy-MM-dd
        val bannerStartMin: Int = 21 * 60, // 9:00 PM
        val deadlineMin: Int = 21 * 60 + 30, // 9:30 PM
        val actionButtonText: String = "Dinner Done",
        val penaltyText: String = "",
        val creatorUid: String = "",
        val creatorName: String = "",
        val obligatedUids: List<String> = emptyList(), // safeKey UIDs who must complete
        val signedByUids: List<String> = emptyList(),  // safeKey UIDs who signed
        val status: String = "ACTIVE", // PENDING | ACTIVE | PAUSED | ENDED
        val createdAtMs: Long = 0L,
        val updatedAtMs: Long = 0L,
        val dailyLogsJson: String = "{}" // {"yyyy-MM-dd|uidKey":{"status":"DONE"|"MISSED","tsMs":...}}
    ) {
        fun toJson(): JSONObject = JSONObject().apply {
            put("id", id)
            put("title", title)
            put("content", content)
            put("type", type)
            put("daysCsv", daysCsv)
            put("oneTimeDateKey", oneTimeDateKey)
            put("bannerStartMin", bannerStartMin)
            put("deadlineMin", deadlineMin)
            put("actionButtonText", actionButtonText)
            put("penaltyText", penaltyText)
            put("creatorUid", creatorUid)
            put("creatorName", creatorName)
            put("obligatedUids", JSONArray(obligatedUids))
            put("signedByUids", JSONArray(signedByUids))
            put("status", status)
            put("createdAtMs", createdAtMs)
            put("updatedAtMs", updatedAtMs)
            put("dailyLogsJson", dailyLogsJson)
        }

        companion object {
            fun fromJson(o: JSONObject?): ChatAgreement? {
                if (o == null) return null
                val id = o.optString("id", "").trim()
                val title = o.optString("title", "").trim()
                if (id.isBlank() || title.isBlank()) return null
                fun parseStrList(key: String): List<String> {
                    val arr = o.optJSONArray(key) ?: return emptyList()
                    val out = ArrayList<String>(arr.length())
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i, "").trim()
                        if (s.isNotBlank() && !out.contains(s)) out.add(s)
                    }
                    return out
                }
                return ChatAgreement(
                    id = id,
                    title = title,
                    content = o.optString("content", "").trim(),
                    type = o.optString("type", "DAILY").trim().uppercase(Locale.ENGLISH).ifBlank { "DAILY" },
                    daysCsv = o.optString("daysCsv", "1,2,3,4,5,6,7").trim().ifBlank { "1,2,3,4,5,6,7" },
                    oneTimeDateKey = o.optString("oneTimeDateKey", "").trim(),
                    bannerStartMin = o.optInt("bannerStartMin", 21 * 60).coerceIn(0, 1439),
                    deadlineMin = o.optInt("deadlineMin", 21 * 60 + 30).coerceIn(0, 1439),
                    actionButtonText = o.optString("actionButtonText", "Done").trim().ifBlank { "Done" },
                    penaltyText = o.optString("penaltyText", "").trim(),
                    creatorUid = o.optString("creatorUid", "").trim(),
                    creatorName = o.optString("creatorName", "").trim(),
                    obligatedUids = parseStrList("obligatedUids"),
                    signedByUids = parseStrList("signedByUids"),
                    status = o.optString("status", "ACTIVE").trim().uppercase(Locale.ENGLISH).ifBlank { "ACTIVE" },
                    createdAtMs = o.optLong("createdAtMs", 0L),
                    updatedAtMs = o.optLong("updatedAtMs", 0L),
                    dailyLogsJson = o.optString("dailyLogsJson", "{}").trim().ifBlank { "{}" }
                )
            }
        }
    }

    internal data class AgreementBannerState(
        val agreement: ChatAgreement,
        val isSignerActionable: Boolean,
        val minsLeft: Int,
        val iAlreadyDoneToday: Boolean,
        val dateKey: String
    )

    internal val chatAgreementListeners = CopyOnWriteArrayList<(String) -> Unit>()
    private val agreementsMemCache = ConcurrentHashMap<String, MutableList<ChatAgreement>>()
    private val pendingAgrSaves = ConcurrentHashMap<String, Runnable>()
    private val remindCooldownMap = ConcurrentHashMap<String, Long>()
    private val lastReminderToastMap = ConcurrentHashMap<String, Long>()

    private fun agrDbFile(ctx: Context, key: String): File {
        val dir = File(ctx.applicationContext.filesDir, "nova_chats_db_v2")
        if (!dir.exists()) try { dir.mkdirs() } catch (_: Throwable) {}
        return File(dir, "agreements_$key.json")
    }

    internal fun clearAgreementCachesForAccountSwitch() {
        agreementsMemCache.clear()
        remindCooldownMap.clear()
    }

    internal fun notifyAgreementsUpdated(fKey: String) {
        val clean = safeKey(fKey)
        mainHandler.post {
            for (l in chatAgreementListeners) {
                try { l.invoke(clean) } catch (_: Throwable) {}
            }
        }
    }

    internal fun getAgreementsWith(ctx: Context, friendUid: String): List<ChatAgreement> {
        val app = ctx.applicationContext
        val key = scopedChatKey(app, friendUid)
        agreementsMemCache[key]?.let { return it.toList() }
        val loaded = mutableListOf<ChatAgreement>()
        try {
            val f = agrDbFile(app, key)
            if (f.exists() && f.length() > 2L) {
                val arr = JSONArray(f.readText(Charsets.UTF_8))
                for (i in 0 until arr.length()) {
                    ChatAgreement.fromJson(arr.optJSONObject(i))?.let { loaded.add(it) }
                }
            }
        } catch (_: Throwable) {}
        agreementsMemCache[key] = loaded
        return loaded.toList()
    }

    internal fun getAgreementById(ctx: Context, friendUid: String, agrId: String): ChatAgreement? {
        if (agrId.isBlank()) return null
        return getAgreementsWith(ctx, friendUid).firstOrNull { it.id == agrId }
    }

    private fun saveAgreementsWith(ctx: Context, friendUid: String, list: List<ChatAgreement>) {
        val app = ctx.applicationContext
        val key = scopedChatKey(app, friendUid)
        val snap = list.sortedByDescending { it.updatedAtMs.coerceAtLeast(it.createdAtMs) }.take(80)
        agreementsMemCache[key] = snap.toMutableList()
        pendingAgrSaves.remove(key)?.let { mainHandler.removeCallbacks(it) }
        val task = Runnable {
            pendingAgrSaves.remove(key)
            ioExec.execute {
                try {
                    val arr = JSONArray()
                    for (a in snap) arr.put(a.toJson())
                    val dest = agrDbFile(app, key)
                    val tmp = File(dest.parentFile, "${dest.name}.tmp")
                    tmp.writeText(arr.toString(), Charsets.UTF_8)
                    if (!tmp.renameTo(dest)) {
                        dest.writeText(arr.toString(), Charsets.UTF_8)
                        try { tmp.delete() } catch (_: Throwable) {}
                    }
                } catch (_: Throwable) {}
            }
        }
        pendingAgrSaves[key] = task
        mainHandler.postDelayed(task, 120L)
    }

    internal fun todayDateKey(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date(nowMs))

    internal fun currentDayOfWeekIso(nowMs: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
    }

    internal fun nowMinuteOfDay(nowMs: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    internal fun formatMinutes12h(totalMin: Int): String {
        val m = totalMin.coerceIn(0, 1439)
        val h24 = m / 60
        val min = m % 60
        val ampm = if (h24 >= 12) "PM" else "AM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.ENGLISH, "%d:%02d %s", h12, min, ampm)
    }

    internal fun formatScheduleSummary(agr: ChatAgreement): String {
        val tRange = "${formatMinutes12h(agr.bannerStartMin)} – ${formatMinutes12h(agr.deadlineMin)}"
        return when (agr.type) {
            "WEEKLY" -> {
                val names = mapOf("1" to "Mon", "2" to "Tue", "3" to "Wed", "4" to "Thu", "5" to "Fri", "6" to "Sat", "7" to "Sun")
                val dLbl = agr.daysCsv.split(",").mapNotNull { names[it.trim()] }.joinToString(", ").ifBlank { "Weekly" }
                "$dLbl • $tRange"
            }
            "ONETIME" -> {
                val dk = agr.oneTimeDateKey.ifBlank { todayDateKey() }
                "One-Time ($dk) • $tRange"
            }
            "MUTUAL" -> "Mutual Daily • $tRange"
            else -> "Daily • $tRange"
        }
    }

    internal fun isScheduledForDate(agr: ChatAgreement, dateKey: String, dowIso: Int): Boolean {
        return when (agr.type) {
            "ONETIME" -> agr.oneTimeDateKey == dateKey
            "WEEKLY" -> agr.daysCsv.split(",").any { it.trim() == dowIso.toString() }
            else -> true
        }
    }

    internal fun getLogStatusFor(agr: ChatAgreement, dateKey: String, uidKey: String): String {
        return try {
            val obj = JSONObject(agr.dailyLogsJson.ifBlank { "{}" })
            obj.optJSONObject("$dateKey|${safeKey(uidKey)}")?.optString("status", "")?.trim().orEmpty()
        } catch (_: Throwable) { "" }
    }

    private fun withUpdatedLog(agr: ChatAgreement, dateKey: String, uidKey: String, status: String, tsMs: Long): ChatAgreement {
        val obj = try { JSONObject(agr.dailyLogsJson.ifBlank { "{}" }) } catch (_: Throwable) { JSONObject() }
        val entryKey = "$dateKey|${safeKey(uidKey)}"
        obj.put(entryKey, JSONObject().apply {
            put("status", status)
            put("tsMs", tsMs)
        })
        return agr.copy(dailyLogsJson = obj.toString(), updatedAtMs = tsMs)
    }

    internal fun computeStats(agr: ChatAgreement): Triple<Int, Int, Int> {
        val obj = try { JSONObject(agr.dailyLogsJson.ifBlank { "{}" }) } catch (_: Throwable) { JSONObject() }
        var done = 0
        var missed = 0
        val entries = ArrayList<Pair<String, String>>()
        val ks = obj.keys()
        while (ks.hasNext()) {
            val k = ks.next()
            val st = obj.optJSONObject(k)?.optString("status", "").orEmpty()
            if (st == "DONE") done++ else if (st == "MISSED") missed++
            if (st == "DONE" || st == "MISSED") entries.add(k to st)
        }
        entries.sortByDescending { it.first }
        var streak = 0
        for ((_, st) in entries) {
            if (st == "DONE") streak++ else break
        }
        return Triple(streak, done, missed)
    }

    private fun isWithinActiveWindow(nowMin: Int, startMin: Int, deadlineMin: Int): Boolean {
        return if (startMin <= deadlineMin) {
            nowMin in startMin..deadlineMin
        } else {
            nowMin >= startMin || nowMin <= deadlineMin
        }
    }

    internal fun isWithinCheckInWindow(agr: ChatAgreement, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (agr.status != "ACTIVE") return false
        val dk = todayDateKey(nowMs)
        val dow = currentDayOfWeekIso(nowMs)
        if (!isScheduledForDate(agr, dk, dow)) return false
        return isWithinActiveWindow(nowMinuteOfDay(nowMs), agr.bannerStartMin, agr.deadlineMin)
    }

    internal fun isPastTodayDeadline(agr: ChatAgreement, nowMs: Long = System.currentTimeMillis()): Boolean {
        val nowMin = nowMinuteOfDay(nowMs)
        return if (agr.bannerStartMin <= agr.deadlineMin) {
            nowMin > agr.deadlineMin
        } else {
            nowMin > agr.deadlineMin && nowMin < agr.bannerStartMin
        }
    }

    internal fun needsSignatureFrom(agr: ChatAgreement, uidKey: String): Boolean {
        val clean = safeKey(uidKey)
        if (clean.isBlank()) return false
        return (agr.status == "PENDING" || agr.status == "ACTIVE") && !agr.signedByUids.contains(clean)
    }

    private fun computeMinutesLeft(nowMin: Int, deadlineMin: Int): Int {
        val diff = deadlineMin - nowMin
        return if (diff >= 0) diff else (1440 + diff)
    }

    /**
     * Evaluates active agreements for the merged header banner AND auto-fires missed messages
     * right after deadline passes (zero duplicates thanks to deterministic msgId!).
     */
    internal fun evaluateActiveBannerAndDeadlines(
        ctx: Context,
        friend: FriendProfile,
        allowAutoEmitMiss: Boolean = true
    ): AgreementBannerState? {
        val app = ctx.applicationContext
        val myUidKey = safeKey(resolveMyUid(app))
        val fKey = safeKey(friend.uid)
        val nowMs = System.currentTimeMillis()
        val dateKey = todayDateKey(nowMs)
        val dowIso = currentDayOfWeekIso(nowMs)
        val nowMin = nowMinuteOfDay(nowMs)

        val list = getAgreementsWith(app, friend.uid)
        if (list.isEmpty()) return null

        if (allowAutoEmitMiss) {
            for (agr in list) {
                if (agr.status != "ACTIVE") continue
                if (!isScheduledForDate(agr, dateKey, dowIso)) continue
                val pastDeadline = if (agr.bannerStartMin <= agr.deadlineMin) {
                    nowMin > agr.deadlineMin
                } else {
                    nowMin > agr.deadlineMin && nowMin < agr.bannerStartMin
                }
                if (!pastDeadline) continue
                // Only fire miss if agreement existed BEFORE today's deadline
                val deadlineCal = Calendar.getInstance().apply {
                    timeInMillis = nowMs
                    set(Calendar.HOUR_OF_DAY, agr.deadlineMin / 60)
                    set(Calendar.MINUTE, agr.deadlineMin % 60)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (agr.createdAtMs > deadlineCal.timeInMillis) continue
                for (obUid in agr.obligatedUids) {
                    if (getLogStatusFor(agr, dateKey, obUid).isBlank()) {
                        recordAgreementMissed(app, friend, agr.id, obUid, dateKey)
                    }
                }
            }
        }

        val freshList = getAgreementsWith(app, friend.uid)
        var bestWitness: AgreementBannerState? = null
        for (agr in freshList) {
            if (agr.status != "ACTIVE") continue
            if (!isScheduledForDate(agr, dateKey, dowIso)) continue
            if (!isWithinActiveWindow(nowMin, agr.bannerStartMin, agr.deadlineMin)) continue

            val minsLeft = computeMinutesLeft(nowMin, agr.deadlineMin)
            val iAmObligated = agr.obligatedUids.contains(myUidKey)
            val friendIsObligated = agr.obligatedUids.contains(fKey)
            val iDone = getLogStatusFor(agr, dateKey, myUidKey) == "DONE"
            val fDone = getLogStatusFor(agr, dateKey, fKey) == "DONE"

            if (iAmObligated && !iDone) {
                return AgreementBannerState(agr, isSignerActionable = true, minsLeft = minsLeft, iAlreadyDoneToday = false, dateKey = dateKey)
            }
            if (friendIsObligated && !fDone && bestWitness == null) {
                bestWitness = AgreementBannerState(agr, isSignerActionable = false, minsLeft = minsLeft, iAlreadyDoneToday = iDone, dateKey = dateKey)
            }
        }
        return bestWitness
    }

    // ================= E2EE ACTIONS (CREATE / SIGN / COMPLETE / MISS / REMIND / TOGGLE / DELETE) =================

    private fun pushAgreementSyncPacket(
        ctx: Context,
        friend: FriendProfile,
        action: String,
        agr: ChatAgreement,
        extra: Map<String, Any> = emptyMap()
    ) {
        val app = ctx.applicationContext
        val myUid = resolveMyUid(app)
        val myName = resolveMyName(app)
        val now = System.currentTimeMillis()
        val payload = hashMapOf<String, Any>(
            "type" to "CHAT_AGREEMENT",
            "action" to action,
            "fromUid" to myUid,
            "fromName" to myName,
            "agreementId" to agr.id,
            "agreementJson" to agr.toJson().toString(),
            "tsMs" to now
        )
        for ((k, v) in extra) payload[k] = v
        ioExec.execute {
            pushEphemeralBridgePacket(
                targetUid = friend.uid,
                pktId = "agr_${action.lowercase(Locale.ENGLISH)}_${agr.id.takeLast(8)}_${now % 100000}",
                payload = payload
            )
        }
    }

    private fun sendAgreementBubbleMessage(
        ctx: Context,
        friend: FriendProfile,
        msgId: String,
        mediaType: String, // AGREEMENT_CARD | AGREEMENT_DONE | AGREEMENT_MISS
        agr: ChatAgreement,
        headlineText: String,
        metaJson: String,
        pushPreview: String,
        alsoSyncToPeer: Boolean = true
    ) {
        val app = ctx.applicationContext
        val myUid = resolveMyUid(app)
        val myName = resolveMyName(app)
        val fKey = safeKey(friend.uid)
        val now = System.currentTimeMillis()

        val curList = getLocalMessagesWith(app, fKey).toMutableList()
        if (curList.any { it.id == msgId }) return

        val msg = DirectChatMessage(
            id = msgId,
            senderUid = myUid,
            text = headlineText,
            tsMs = now,
            sentToCloud = !alsoSyncToPeer,
            mediaType = mediaType,
            mediaFileName = agr.id,
            albumItemsJson = metaJson
        )
        appendLocalMessageFast(app, fKey, msg)
        notifyChatUpdated(fKey)

        if (!alsoSyncToPeer) return
        val payload = hashMapOf<String, Any>(
            "type" to "MSG",
            "msgId" to msgId,
            "fromUid" to myUid,
            "fromName" to myName,
            "text" to headlineText,
            "tsMs" to now,
            "mediaType" to mediaType,
            "mediaFileName" to agr.id,
            "albumItemsJson" to metaJson
        )
        triggerVercelChatPushAsync(app, friend, msgId, pushPreview, null, now, isAiReply = false, mediaType = mediaType, mediaFileName = agr.id)
        ioExec.execute {
            pushEphemeralBridgePacket(friend.uid, msgId, payload) { ok, _ ->
                if (ok) {
                    val listNow = getLocalMessagesWith(app, fKey).toMutableList()
                    val idx = listNow.indexOfFirst { it.id == msgId }
                    if (idx >= 0 && !listNow[idx].sentToCloud) {
                        listNow[idx] = listNow[idx].copy(sentToCloud = true)
                        saveLocalMessagesWith(app, fKey, listNow)
                        notifyChatUpdated(fKey)
                    }
                }
            }
        }
    }

    internal fun createAgreementAndSendCard(
        ctx: Context,
        friend: FriendProfile,
        title: String,
        content: String,
        type: String,
        daysCsv: String,
        oneTimeDateKey: String,
        bannerStartMin: Int,
        deadlineMin: Int,
        actionButtonText: String,
        penaltyText: String,
        performerChoice: String // ME | FRIEND | BOTH
    ): ChatAgreement {
        val app = ctx.applicationContext
        val myUidKey = safeKey(resolveMyUid(app))
        val fKey = safeKey(friend.uid)
        val myName = resolveMyName(app)
        val now = System.currentTimeMillis()
        val agrId = "agr_${now}_${(100..999).random()}"

        val effType = if (performerChoice == "BOTH") "MUTUAL" else type
        val obligated = when (performerChoice) {
            "FRIEND" -> listOf(fKey)
            "BOTH" -> listOf(myUidKey, fKey)
            else -> listOf(myUidKey)
        }
        val initialSigned = listOf(myUidKey)
        val allRequiredSigned = obligated.all { initialSigned.contains(it) }
        val status = if (allRequiredSigned) "ACTIVE" else "PENDING"

        val agr = ChatAgreement(
            id = agrId,
            title = title.trim(),
            content = content.trim(),
            type = effType,
            daysCsv = daysCsv.ifBlank { "1,2,3,4,5,6,7" },
            oneTimeDateKey = oneTimeDateKey.ifBlank { todayDateKey(now) },
            bannerStartMin = bannerStartMin.coerceIn(0, 1439),
            deadlineMin = deadlineMin.coerceIn(0, 1439),
            actionButtonText = actionButtonText.trim().ifBlank { "Done" },
            penaltyText = penaltyText.trim(),
            creatorUid = myUidKey,
            creatorName = myName,
            obligatedUids = obligated,
            signedByUids = initialSigned,
            status = status,
            createdAtMs = now,
            updatedAtMs = now
        )

        val cur = getAgreementsWith(app, friend.uid).toMutableList()
        cur.removeAll { it.id == agr.id }
        cur.add(0, agr)
        saveAgreementsWith(app, friend.uid, cur)
        notifyAgreementsUpdated(fKey)

        pushAgreementSyncPacket(app, friend, "UPSERT", agr)
        sendAgreementBubbleMessage(
            ctx = app,
            friend = friend,
            msgId = "m_agr_${agr.id}",
            mediaType = "AGREEMENT_CARD",
            agr = agr,
            headlineText = agr.title,
            metaJson = agr.toJson().toString(),
            pushPreview = "New Agreement: ${agr.title}"
        )
        return agr
    }

    internal fun signAgreement(ctx: Context, friend: FriendProfile, agreementId: String) {
        val app = ctx.applicationContext
        val myUidKey = safeKey(resolveMyUid(app))
        val myName = resolveMyName(app)
        val fKey = safeKey(friend.uid)
        val list = getAgreementsWith(app, friend.uid).toMutableList()
        val idx = list.indexOfFirst { it.id == agreementId }
        if (idx < 0) return
        val old = list[idx]
        if (old.signedByUids.contains(myUidKey)) return
        val newSigned = (old.signedByUids + myUidKey).distinct()
        val now = System.currentTimeMillis()
        val nextStatus = if (old.status == "PENDING" && old.obligatedUids.all { newSigned.contains(it) }) "ACTIVE" else old.status
        val updated = old.copy(signedByUids = newSigned, status = nextStatus, updatedAtMs = now)
        list[idx] = updated
        saveAgreementsWith(app, friend.uid, list)
        notifyAgreementsUpdated(fKey)
        notifyChatUpdated(fKey)

        pushAgreementSyncPacket(app, friend, "SIGN", updated)
        val isWitnessRole = !old.obligatedUids.contains(myUidKey)
        val sysId = "sys_agr_sign_${updated.id}_$myUidKey"
        val curMsgs = getLocalMessagesWith(app, fKey).toMutableList()
        if (curMsgs.none { it.id == sysId }) {
            val sysTxt = if (isWitnessRole) {
                "$myName signed as Witness on \"${updated.title}\" ✓"
            } else {
                "$myName signed the agreement \"${updated.title}\" • Now Active"
            }
            curMsgs.add(
                DirectChatMessage(
                    id = sysId,
                    senderUid = "__system__",
                    text = sysTxt,
                    tsMs = now,
                    sentToCloud = true,
                    isSystemMsg = true
                )
            )
            saveLocalMessagesWith(app, fKey, curMsgs)
            notifyChatUpdated(fKey)
        }
    }

    internal fun completeAgreementToday(ctx: Context, friend: FriendProfile, agreementId: String): Boolean {
        val app = ctx.applicationContext
        val myUidKey = safeKey(resolveMyUid(app))
        val myName = resolveMyName(app)
        val fKey = safeKey(friend.uid)
        val now = System.currentTimeMillis()
        val dateKey = todayDateKey(now)

        val list = getAgreementsWith(app, friend.uid).toMutableList()
        val idx = list.indexOfFirst { it.id == agreementId }
        if (idx < 0) return false
        val old = list[idx]
        if (!old.obligatedUids.contains(myUidKey)) return false
        if (getLogStatusFor(old, dateKey, myUidKey) == "DONE") return false
        if (!isWithinCheckInWindow(old, now)) {
            mainHandler.post {
                Toast.makeText(
                    app,
                    "Available only between ${formatMinutes12h(old.bannerStartMin)} – ${formatMinutes12h(old.deadlineMin)}",
                    Toast.LENGTH_SHORT
                ).show()
            }
            return false
        }

        var updated = withUpdatedLog(old, dateKey, myUidKey, "DONE", now)
        if (updated.type == "ONETIME" && updated.obligatedUids.all { getLogStatusFor(updated, dateKey, it) == "DONE" }) {
            updated = updated.copy(status = "ENDED")
        }
        list[idx] = updated
        saveAgreementsWith(app, friend.uid, list)
        notifyAgreementsUpdated(fKey)

        val (streak, totalDone, _) = computeStats(updated)
        val timeLbl = formatChatClockTime(now)
        val meta = JSONObject().apply {
            put("agreementId", updated.id)
            put("title", updated.title)
            put("actorUid", myUidKey)
            put("actorName", myName)
            put("buttonText", updated.actionButtonText)
            put("timeLabel", timeLbl)
            put("dateKey", dateKey)
            put("streak", streak)
            put("totalDone", totalDone)
        }.toString()

        pushAgreementSyncPacket(app, friend, "COMPLETE", updated, mapOf("dateKey" to dateKey, "actorUid" to myUidKey))
        val msgId = "agr_done_${updated.id}_${dateKey}_$myUidKey"
        val bodyTxt = "$myName completed \"${updated.title}\" at $timeLbl"
        sendAgreementBubbleMessage(
            ctx = app,
            friend = friend,
            msgId = msgId,
            mediaType = "AGREEMENT_DONE",
            agr = updated,
            headlineText = bodyTxt,
            metaJson = meta,
            pushPreview = "Agreement Completed: ${updated.title} ($timeLbl)"
        )
        return true
    }

    internal fun recordAgreementMissed(
        ctx: Context,
        friend: FriendProfile,
        agreementId: String,
        missedUidKey: String,
        dateKey: String
    ) {
        val app = ctx.applicationContext
        val myUidKey = safeKey(resolveMyUid(app))
        val fKey = safeKey(friend.uid)
        val now = System.currentTimeMillis()
        val list = getAgreementsWith(app, friend.uid).toMutableList()
        val idx = list.indexOfFirst { it.id == agreementId }
        if (idx < 0) return
        val old = list[idx]
        if (getLogStatusFor(old, dateKey, missedUidKey).isNotBlank()) return

        var updated = withUpdatedLog(old, dateKey, missedUidKey, "MISSED", now)
        if (updated.type == "ONETIME") updated = updated.copy(status = "ENDED")
        list[idx] = updated
        saveAgreementsWith(app, friend.uid, list)
        notifyAgreementsUpdated(fKey)

        val targetName = if (missedUidKey == myUidKey) resolveMyName(app) else friend.name
        val deadlineLbl = formatMinutes12h(updated.deadlineMin)
        val meta = JSONObject().apply {
            put("agreementId", updated.id)
            put("title", updated.title)
            put("actorUid", missedUidKey)
            put("actorName", targetName)
            put("deadlineLabel", deadlineLbl)
            put("penalty", updated.penaltyText)
            put("dateKey", dateKey)
        }.toString()

        val msgId = "agr_miss_${updated.id}_${dateKey}_$missedUidKey"
        val bodyTxt = "$targetName missed \"${updated.title}\" (deadline $deadlineLbl)"
        // Only push sync packet if I am the missed signer (or creator) to minimize redundant traffic; deterministic msgId guarantees zero duplicates even if both fire!
        val shouldSync = missedUidKey == myUidKey || updated.creatorUid == myUidKey
        if (shouldSync) {
            pushAgreementSyncPacket(app, friend, "MISS", updated, mapOf("dateKey" to dateKey, "actorUid" to missedUidKey))
        }
        sendAgreementBubbleMessage(
            ctx = app,
            friend = friend,
            msgId = msgId,
            mediaType = "AGREEMENT_MISS",
            agr = updated,
            headlineText = bodyTxt,
            metaJson = meta,
            pushPreview = "Agreement Missed: ${updated.title}",
            alsoSyncToPeer = shouldSync
        )
    }

    internal fun sendAgreementReminderPing(ctx: Context, friend: FriendProfile, agr: ChatAgreement): Boolean {
        val now = System.currentTimeMillis()
        val last = remindCooldownMap[agr.id] ?: 0L
        if (now - last < 90_000L) return false
        remindCooldownMap[agr.id] = now
        val app = ctx.applicationContext
        val myName = resolveMyName(app)
        pushAgreementSyncPacket(app, friend, "REMIND", agr)
        triggerVercelChatPushAsync(
            app,
            friend,
            "agr_rem_${agr.id}_${now % 100000}",
            "$myName reminded you: \"${agr.title}\" before ${formatMinutes12h(agr.deadlineMin)}",
            null,
            now,
            isAiReply = false
        )
        return true
    }

    internal fun setAgreementStatus(ctx: Context, friend: FriendProfile, agreementId: String, newStatus: String) {
        val app = ctx.applicationContext
        val fKey = safeKey(friend.uid)
        val list = getAgreementsWith(app, friend.uid).toMutableList()
        val idx = list.indexOfFirst { it.id == agreementId }
        if (idx < 0) return
        val updated = list[idx].copy(status = newStatus, updatedAtMs = System.currentTimeMillis())
        list[idx] = updated
        saveAgreementsWith(app, friend.uid, list)
        notifyAgreementsUpdated(fKey)
        notifyChatUpdated(fKey)
        pushAgreementSyncPacket(app, friend, "UPSERT", updated)
    }

    internal fun deleteAgreement(ctx: Context, friend: FriendProfile, agreementId: String) {
        val app = ctx.applicationContext
        val fKey = safeKey(friend.uid)
        val list = getAgreementsWith(app, friend.uid).toMutableList()
        val target = list.firstOrNull { it.id == agreementId } ?: return
        list.removeAll { it.id == agreementId }
        saveAgreementsWith(app, friend.uid, list)
        notifyAgreementsUpdated(fKey)
        notifyChatUpdated(fKey)
        pushAgreementSyncPacket(app, friend, "DELETE", target)
    }

    /**
     * Called from NovaChatEngine.processSingleInboxPacket when a decrypted E2EE "CHAT_AGREEMENT" packet arrives.
     */
    internal fun handleIncomingAgreementPacket(
        app: Context,
        myUid: String,
        fromUid: String,
        fromName: String,
        fKey: String,
        map: Map<*, *>
    ) {
        val action = map["action"]?.toString()?.trim()?.uppercase(Locale.ENGLISH).orEmpty()
        val agrId = map["agreementId"]?.toString()?.trim().orEmpty()
        val rawJson = map["agreementJson"]?.toString()?.trim().orEmpty()
        val now = (map["tsMs"] as? Number)?.toLong() ?: System.currentTimeMillis()
        val incomingAgr = try { ChatAgreement.fromJson(JSONObject(rawJson)) } catch (_: Throwable) { null }

        when (action) {
            "UPSERT", "SIGN", "COMPLETE", "MISS" -> {
                if (incomingAgr == null) return
                val list = getAgreementsWith(app, fKey).toMutableList()
                val idx = list.indexOfFirst { it.id == incomingAgr.id }
                val merged = if (idx >= 0) {
                    val old = list[idx]
                    // Merge dailyLogsJson so neither side overwrites the other's completion log!
                    val mergedLogs = try { JSONObject(old.dailyLogsJson.ifBlank { "{}" }) } catch (_: Throwable) { JSONObject() }
                    val inLogs = try { JSONObject(incomingAgr.dailyLogsJson.ifBlank { "{}" }) } catch (_: Throwable) { JSONObject() }
                    val ks = inLogs.keys()
                    while (ks.hasNext()) {
                        val k = ks.next()
                        mergedLogs.put(k, inLogs.get(k))
                    }
                    val mergedSigners = (old.signedByUids + incomingAgr.signedByUids).distinct()
                    val mergedStatus = if (incomingAgr.status == "ENDED" || incomingAgr.status == "PAUSED") {
                        incomingAgr.status
                    } else if (incomingAgr.obligatedUids.all { mergedSigners.contains(it) }) {
                        "ACTIVE"
                    } else {
                        incomingAgr.status
                    }
                    incomingAgr.copy(
                        signedByUids = mergedSigners,
                        status = mergedStatus,
                        dailyLogsJson = mergedLogs.toString(),
                        updatedAtMs = maxOf(old.updatedAtMs, incomingAgr.updatedAtMs)
                    )
                } else {
                    incomingAgr
                }
                if (idx >= 0) list[idx] = merged else list.add(0, merged)
                saveAgreementsWith(app, fKey, list)
                notifyAgreementsUpdated(fKey)
                notifyChatUpdated(fKey)

                if (action == "SIGN") {
                    val who = fromName.ifBlank { "Friend" }
                    val sysId = "sys_agr_sign_${merged.id}_${safeKey(fromUid)}"
                    val curMsgs = getLocalMessagesWith(app, fKey).toMutableList()
                    if (curMsgs.none { it.id == sysId }) {
                        curMsgs.add(
                            DirectChatMessage(
                                id = sysId,
                                senderUid = "__system__",
                                text = "$who signed the agreement \"${merged.title}\" • Now Active",
                                tsMs = now,
                                sentToCloud = true,
                                isSystemMsg = true
                            )
                        )
                        if (isAppInForeground) saveLocalMessagesWith(app, fKey, curMsgs)
                        else saveLocalMessagesImmediatelySync(app, fKey, curMsgs)
                        notifyChatUpdated(fKey)
                    }
                }
            }
            "REMIND" -> {
                val title = incomingAgr?.title ?: getAgreementById(app, fKey, agrId)?.title ?: "Agreement"
                val dl = incomingAgr?.let { formatMinutes12h(it.deadlineMin) } ?: ""
                val who = fromName.ifBlank { "Friend" }
                val note = if (dl.isNotBlank()) "$who reminded you: $title (before $dl)" else "$who reminded you: $title"
                if (NovaChatEngine.isChatActivelyVisible(fKey)) {
                    val lastT = lastReminderToastMap[agrId] ?: 0L
                    if (System.currentTimeMillis() - lastT > 10_000L) {
                        lastReminderToastMap[agrId] = System.currentTimeMillis()
                        mainHandler.post {
                            try {
                                playChatSoundFx(app, isSend = false)
                                Toast.makeText(app, note, Toast.LENGTH_LONG).show()
                            } catch (_: Throwable) {}
                        }
                    }
                } else {
                    postStackedChatNotification(app, fromUid, who, "agr_rem_${agrId}_${now % 10000}", note, now, false)
                }
            }
            "DELETE" -> {
                if (agrId.isBlank()) return
                val list = getAgreementsWith(app, fKey).toMutableList()
                if (list.removeAll { it.id == agrId }) {
                    saveAgreementsWith(app, fKey, list)
                    notifyAgreementsUpdated(fKey)
                    notifyChatUpdated(fKey)
                }
            }
        }
    }

    // ================= CHROME-SYNCED UI HELPERS =================

    private fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    @SuppressLint("ClickableViewAccessibility")
    private fun springTap(v: View, down: Float = 0.94f) {
        v.setOnTouchListener { target, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    target.animate().cancel()
                    target.animate().scaleX(down).scaleY(down).setDuration(68L).setInterpolator(DecelerateInterpolator()).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    target.animate().cancel()
                    target.animate().scaleX(1f).scaleY(1f).setDuration(185L).setInterpolator(OvershootInterpolator(1.65f)).start()
                }
            }
            false
        }
    }

    private fun resolveAccent(rc: ResolvedChatChrome, isLight: Boolean): Int {
        return if (rc.enabled) rc.accentColor else if (isLight) Color.parseColor("#2563EB") else Color.parseColor("#D4AF37")
    }

    /**
     * Built-in Zero-Allocation Official Wax-Seal & Contract Scroll Emblem Drawable.
     * Guarantees the top-left gold/accent seal NEVER renders blank regardless of external icon tables!
     */
    private class AgreementSealDrawable(
        private val accentColor: Int,
        private val isLight: Boolean
    ) : Drawable() {
        private val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val path = Path()
        private val rect = RectF()

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 2 || b.height() <= 2) return
            val s = minOf(b.width(), b.height()).toFloat()
            canvas.save()
            canvas.translate(b.left + (b.width() - s) * 0.5f, b.top + (b.height() - s) * 0.5f)
            canvas.scale(s / 24f, s / 24f)

            // Soft luminous halo disc
            fillP.color = Color.argb(if (isLight) 32 else 44, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
            canvas.drawCircle(12f, 12f, 11.2f, fillP)

            // Outer sculpted seal ring
            strokeP.color = accentColor
            strokeP.strokeWidth = 1.45f
            canvas.drawCircle(12f, 12f, 10.6f, strokeP)

            // Crisp inner contract document with folded corner + 3 lines
            strokeP.strokeWidth = 1.45f
            rect.set(6.4f, 4.9f, 15.8f, 18.6f)
            canvas.drawRoundRect(rect, 1.9f, 1.9f, strokeP)
            strokeP.strokeWidth = 1.25f
            canvas.drawLine(8.6f, 8.6f, 13.6f, 8.6f, strokeP)
            canvas.drawLine(8.6f, 11.5f, 13.6f, 11.5f, strokeP)
            canvas.drawLine(8.6f, 14.4f, 11.4f, 14.4f, strokeP)

            // Embossed verified wax-seal checkmark badge bottom-right
            fillP.color = accentColor
            canvas.drawCircle(16.2f, 16.4f, 3.6f, fillP)
            strokeP.color = if (isLight) Color.WHITE else Color.parseColor("#0B0E17")
            strokeP.strokeWidth = 1.55f
            path.reset()
            path.moveTo(14.6f, 16.4f)
            path.lineTo(15.8f, 17.7f)
            path.lineTo(17.9f, 15.2f)
            canvas.drawPath(path, strokeP)

            canvas.restore()
        }

        override fun setAlpha(alpha: Int) { fillP.alpha = alpha; strokeP.alpha = alpha }
        override fun setColorFilter(cf: ColorFilter?) { fillP.colorFilter = cf; strokeP.colorFilter = cf }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private fun buildChromeHeaderDrawable(activity: Activity, rc: ResolvedChatChrome, isLight: Boolean, cornerDp: Int): Drawable {
        val base = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            if (rc.enabled) intArrayOf(rc.gradStart, rc.gradMid, rc.gradEnd)
            else if (isLight) intArrayOf(Color.parseColor("#FCFFFFFF"), Color.parseColor("#F5F2F7FF"))
            else intArrayOf(Color.parseColor("#F21A2033"), Color.parseColor("#F2111625"))
        ).apply {
            cornerRadius = dp(activity, cornerDp).toFloat()
            setStroke(dp(activity, 1), if (rc.enabled) rc.strokeColor else if (isLight) Color.parseColor("#240F172A") else Color.parseColor("#44D4AF37"))
        }
        return if (rc.enabled && rc.styleId != "DEFAULT") {
            LayerDrawable(arrayOf(base, ChatChromeOverlayDrawable(activity, rc.styleId, rc.accentColor, isLight, isFooter = false)))
        } else base
    }

    private fun buildChromeFooterDrawable(activity: Activity, rc: ResolvedChatChrome, isLight: Boolean, cornerDp: Int): Drawable {
        val base = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            if (rc.enabled) intArrayOf(rc.gradStart, rc.gradEnd)
            else if (isLight) intArrayOf(Color.parseColor("#FAFFFFFF"), Color.parseColor("#F5EEF3FA"))
            else intArrayOf(Color.parseColor("#F4141928"), Color.parseColor("#F40E121F"))
        ).apply {
            cornerRadius = dp(activity, cornerDp).toFloat()
            setStroke(dp(activity, 1), if (rc.enabled) rc.strokeColor else if (isLight) Color.parseColor("#220F172A") else Color.parseColor("#2CFFFFFF"))
        }
        return if (rc.enabled && rc.styleId != "DEFAULT") {
            LayerDrawable(arrayOf(base, ChatChromeOverlayDrawable(activity, rc.styleId, rc.accentColor, isLight, isFooter = true)))
        } else base
    }

    private fun buildMiniPartyAvatar(activity: Activity, photoUrl: String, displayName: String, sizeDp: Int, accent: Int, isLight: Boolean): FrameLayout {
        val sz = dp(activity, sizeDp)
        return FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply { marginEnd = dp(activity, 8) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(42, Color.red(accent), Color.green(accent), Color.blue(accent)))
                setStroke(dp(activity, 1), Color.argb(120, Color.red(accent), Color.green(accent), Color.blue(accent)))
            }
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setOval(0, 0, v.width, v.height) }
            }
            clipToOutline = true
            val clean = photoUrl.trim()
            if (clean.startsWith("http", ignoreCase = true)) {
                val iv = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
                try { Glide.with(activity).load(clean).override(96, 96).centerCrop().into(iv) } catch (_: Throwable) {}
                addView(iv)
            } else {
                addView(TextView(activity).apply {
                    text = displayName.trim().take(1).uppercase(Locale.ENGLISH).ifBlank { "U" }
                    setTextColor(if (isLight) Color.parseColor("#0F172A") else Color.WHITE)
                    textSize = 11.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                })
            }
        }
    }

    /**
     * Builds the in-chat message bubble for AGREEMENT_CARD, AGREEMENT_DONE, and AGREEMENT_MISS
     * fully synced to the user's active Header/Footer Chrome, Theme & Witness Sign flow!
     */
    internal fun buildAgreementMessageCardView(
        activity: Activity,
        friend: FriendProfile,
        msg: DirectChatMessage,
        isMine: Boolean,
        isLight: Boolean,
        bubbleCfg: ChatBubbleConfig,
        chatTypeface: Typeface,
        onViewContract: (ChatAgreement) -> Unit,
        onSignNow: (ChatAgreement) -> Unit
    ): LinearLayout {
        val rc = resolveChatChromeStyle(bubbleCfg, isLight, hasSubBanner = true, focused = false)
        val accent = resolveAccent(rc, isLight)
        val myUidKey = safeKey(resolveMyUid(activity))
        val fKey = safeKey(friend.uid)
        val textPrimary = if (isLight) Color.parseColor("#0F172A") else Color.WHITE
        val textSub = if (isLight) Color.parseColor("#475569") else Color.parseColor("#9DA8BF")
        val cardW = (activity.resources.displayMetrics.widthPixels * 0.78f).toInt().coerceIn(dp(activity, 252), dp(activity, 326))

        if (msg.mediaType == "AGREEMENT_DONE" || msg.mediaType == "AGREEMENT_MISS") {
            val isDone = msg.mediaType == "AGREEMENT_DONE"
            val meta = try { JSONObject(msg.albumItemsJson.ifBlank { "{}" }) } catch (_: Throwable) { JSONObject() }
            val agrId = meta.optString("agreementId", msg.mediaFileName)
            val agrObj = getAgreementById(activity, friend.uid, agrId)
            val title = meta.optString("title", agrObj?.title ?: "Agreement")
            val actorName = meta.optString("actorName", if (isMine) "You" else friend.name)
            val toneCol = if (isDone) Color.parseColor("#1ED760") else Color.parseColor("#F43F5E")
            val bgStart = if (isLight) {
                if (isDone) Color.parseColor("#ECFDF5") else Color.parseColor("#FFF1F2")
            } else {
                if (isDone) Color.parseColor("#14261F") else Color.parseColor("#2A1520")
            }
            val bgEnd = if (isLight) Color.WHITE else Color.parseColor("#111623")

            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(bgStart, bgEnd)).apply {
                    cornerRadius = dp(activity, 18).toFloat()
                    setStroke(dp(activity, 1), Color.argb(if (isLight) 115 else 140, Color.red(toneCol), Color.green(toneCol), Color.blue(toneCol)))
                }
                setPadding(dp(activity, 13), dp(activity, 11), dp(activity, 13), dp(activity, 10))
                layoutParams = LinearLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT)
            }

            val topR = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            topR.addView(FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(activity, 30), dp(activity, 30)).apply { marginEnd = dp(activity, 9) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(42, Color.red(toneCol), Color.green(toneCol), Color.blue(toneCol)))
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(activity, 14), dp(activity, 14), Gravity.CENTER)
                    setImageDrawable(FzGlyph(if (isDone) "check" else "clock", toneCol))
                })
            })
            val headCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
            headCol.addView(TextView(activity).apply {
                text = if (isDone) "AGREEMENT COMPLETED" else "AGREEMENT MISSED"
                setTextColor(toneCol); textSize = 9.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.09f
            })
            headCol.addView(TextView(activity).apply {
                text = title
                setTextColor(textPrimary); textSize = 14.4f; setTypeface(chatTypeface, Typeface.BOLD)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            topR.addView(headCol)
            card.addView(topR)

            val subLine = if (isDone) {
                val tm = meta.optString("timeLabel", formatChatClockTime(msg.tsMs))
                val st = meta.optInt("streak", 1)
                val btnTxt = meta.optString("buttonText", "Done")
                "$actorName marked \"$btnTxt\" at $tm • Streak: $st ${if (st == 1) "day" else "days"}"
            } else {
                val dl = meta.optString("deadlineLabel", "")
                val pen = meta.optString("penalty", "")
                buildString {
                    append("$actorName missed the deadline")
                    if (dl.isNotBlank()) append(" ($dl)")
                    if (pen.isNotBlank()) append("\nPenalty: $pen")
                }
            }
            card.addView(TextView(activity).apply {
                text = subLine
                setTextColor(textSub); textSize = 12.1f
                setLineSpacing(dp(activity, 2).toFloat(), 1.15f)
                setPadding(0, dp(activity, 7), 0, dp(activity, 6))
            })

            val foot = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            if (agrObj != null) {
                val btnViewRec = TextView(activity).apply {
                    text = "View Record ›"
                    setTextColor(toneCol); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                    setPadding(0, dp(activity, 4), dp(activity, 12), dp(activity, 4))
                    isClickable = true
                    setOnClickListener { onViewContract(agrObj) }
                }
                springTap(btnViewRec, 0.92f)
                foot.addView(btnViewRec)
                foot.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
            } else {
                foot.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
            }
            foot.addView(TextView(activity).apply {
                text = formatChatClockTime(msg.tsMs)
                setTextColor(textSub); textSize = 9.8f
            })
            card.addView(foot)
            return card
        }

        // Main AGREEMENT_CARD Bubble (Official Wax-Seal + Crisp Readable Layout + Witness Sign Support!)
        val snapshotAgr = try { ChatAgreement.fromJson(JSONObject(msg.albumItemsJson.ifBlank { "{}" })) } catch (_: Throwable) { null }
        val liveAgr = getAgreementById(activity, friend.uid, msg.mediaFileName.ifBlank { snapshotAgr?.id.orEmpty() }) ?: snapshotAgr
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = buildChromeHeaderDrawable(activity, rc, isLight, 20)
            setPadding(dp(activity, 13), dp(activity, 12), dp(activity, 13), dp(activity, 11))
            layoutParams = LinearLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        val topRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        topRow.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(activity, 36), dp(activity, 36)).apply { marginEnd = dp(activity, 10) }
            setImageDrawable(AgreementSealDrawable(accent, isLight))
        })

        val headerCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(activity, 6) } }
        headerCol.addView(TextView(activity).apply {
            text = "OFFICIAL AGREEMENT"
            setTextColor(accent); textSize = 9.0f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
        })
        headerCol.addView(TextView(activity).apply {
            text = liveAgr?.title ?: msg.text.ifBlank { "Agreement" }
            setTextColor(textPrimary); textSize = 14.8f; setTypeface(chatTypeface, Typeface.BOLD)
            maxLines = 2; ellipsize = TextUtils.TruncateAt.END
        })
        topRow.addView(headerCol)

        val bothSigned = liveAgr != null && liveAgr.signedByUids.contains(myUidKey) && liveAgr.signedByUids.contains(fKey)
        val stText = when {
            liveAgr?.status == "PENDING" -> "PENDING"
            liveAgr?.status == "PAUSED" -> "PAUSED"
            liveAgr?.status == "ENDED" -> "ENDED"
            liveAgr != null && !bothSigned -> "SIGN"
            else -> "ACTIVE"
        }
        val stCol = when {
            liveAgr?.status == "PENDING" -> Color.parseColor("#F59E0B")
            liveAgr?.status == "PAUSED" -> Color.parseColor("#94A3B8")
            liveAgr?.status == "ENDED" -> Color.parseColor("#64748B")
            liveAgr != null && !bothSigned -> Color.parseColor("#F59E0B")
            else -> Color.parseColor("#1ED760")
        }
        topRow.addView(TextView(activity).apply {
            text = stText
            setTextColor(stCol); textSize = 8.6f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.06f
            background = GradientDrawable().apply {
                cornerRadius = dp(activity, 8).toFloat()
                setColor(Color.argb(34, Color.red(stCol), Color.green(stCol), Color.blue(stCol)))
            }
            setPadding(dp(activity, 7), dp(activity, 3), dp(activity, 7), dp(activity, 3))
        })
        card.addView(topRow)

        if (liveAgr != null) {
            if (liveAgr.content.isNotBlank()) {
                card.addView(TextView(activity).apply {
                    text = liveAgr.content
                    setTextColor(textSub); textSize = 12.2f
                    maxLines = 2; ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(activity, 8), 0, dp(activity, 5))
                })
            }
            card.addView(TextView(activity).apply {
                text = formatScheduleSummary(liveAgr)
                setTextColor(accent); textSize = 11.2f; setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(activity, 2), 0, dp(activity, 9))
            })

            val needsMySign = needsSignatureFrom(liveAgr, myUidKey)
            val isWitnessSign = needsMySign && !liveAgr.obligatedUids.contains(myUidKey)
            val btnRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val btnView = TextView(activity).apply {
                text = "View Contract"
                gravity = Gravity.CENTER
                setTextColor(if (needsMySign) textPrimary else Color.parseColor("#0B0C10"))
                textSize = 12.0f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(activity, 13).toFloat()
                    setColor(if (needsMySign) (if (isLight) Color.parseColor("#140F172A") else Color.parseColor("#22FFFFFF")) else accent)
                }
                setPadding(dp(activity, 11), dp(activity, 9), dp(activity, 11), dp(activity, 9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (needsMySign) marginEnd = dp(activity, 8)
                }
                setOnClickListener { onViewContract(liveAgr) }
            }
            springTap(btnView, 0.94f)
            btnRow.addView(btnView)

            if (needsMySign) {
                val btnSign = TextView(activity).apply {
                    text = if (isWitnessSign) "Witness Sign ✓" else "Sign Now ✓"
                    gravity = Gravity.CENTER
                    setTextColor(Color.parseColor("#0B0C10"))
                    textSize = 12.0f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(activity, 13).toFloat()
                        setColor(Color.parseColor("#1ED760"))
                    }
                    setPadding(dp(activity, 11), dp(activity, 9), dp(activity, 11), dp(activity, 9))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.08f)
                    setOnClickListener { onSignNow(liveAgr) }
                }
                springTap(btnSign, 0.94f)
                btnRow.addView(btnSign)
            }
            card.addView(btnRow)
        }

        card.addView(TextView(activity).apply {
            text = formatChatClockTime(msg.tsMs)
            setTextColor(textSub); textSize = 9.6f; gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(activity, 6)
            }
        })
        return card
    }

    /**
     * Premium Official Certificate Contract Viewer — Sculpted Gold Wax-Seal, 7-Day Live Streak Strip,
     * 2x2 Info Grid, Avatar Signature Cards with Witness Signing, and Strict Time-Window Lock!
     */
    internal fun openContractDetailSheet(
        activity: Activity,
        friend: FriendProfile,
        agreement: ChatAgreement,
        isLight: Boolean,
        bubbleCfg: ChatBubbleConfig,
        chatTypeface: Typeface,
        onChanged: () -> Unit
    ) {
        val fresh = getAgreementById(activity, friend.uid, agreement.id) ?: agreement
        val rc = resolveChatChromeStyle(bubbleCfg, isLight, hasSubBanner = true, focused = false)
        val accent = resolveAccent(rc, isLight)
        val myUidKey = safeKey(resolveMyUid(activity))
        val fKey = safeKey(friend.uid)
        val myName = resolveMyName(activity)
        val myPhoto = resolveMyPhotoUrl(activity)
        val pageBg = if (isLight) Color.parseColor("#F4F7FC") else Color.parseColor("#0A0D16")
        val cardBg = if (isLight) Color.WHITE else Color.parseColor("#121827")
        val softBg = if (isLight) Color.parseColor("#F1F5FB") else Color.parseColor("#182035")
        val cardRim = if (rc.enabled) rc.dividerColor else if (isLight) Color.parseColor("#1A0F172A") else Color.parseColor("#24FFFFFF")
        val fg = if (isLight) Color.parseColor("#0F172A") else Color.WHITE
        val sub = if (isLight) Color.parseColor("#526074") else Color.parseColor("#9BA8C2")

        val dlg = Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val backdrop = FrameLayout(activity).apply {
            setBackgroundColor(Color.parseColor("#A6000000"))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setOnClickListener { dlg.dismiss() }
        }

        val sheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            background = GradientDrawable().apply {
                val r = dp(activity, 28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setColor(pageBg)
                setStroke(dp(activity, 1), if (rc.enabled) rc.strokeColor else Color.argb(115, Color.red(accent), Color.green(accent), Color.blue(accent)))
            }
            val maxH = (activity.resources.displayMetrics.heightPixels * 0.90f).toInt()
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
                topMargin = activity.resources.displayMetrics.heightPixels - maxH
            }
        }

        // Top drag handle pill
        sheet.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(activity, 40), dp(activity, 4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(activity, 9); bottomMargin = dp(activity, 4)
            }
            background = GradientDrawable().apply { cornerRadius = dp(activity, 2).toFloat(); setColor(Color.argb(95, Color.red(sub), Color.green(sub), Color.blue(sub))) }
        })

        val iSigned = fresh.signedByUids.contains(myUidKey)
        val friendSigned = fresh.signedByUids.contains(fKey)
        val bothSigned = iSigned && friendSigned
        val statusPillText = when {
            fresh.status == "PAUSED" -> "PAUSED"
            fresh.status == "ENDED" -> "ENDED"
            fresh.status == "PENDING" -> "PENDING SIGN"
            !bothSigned -> "NEEDS WITNESS SIGN"
            else -> "ACTIVE • VERIFIED"
        }
        val statusPillCol = when {
            fresh.status == "PAUSED" -> Color.parseColor("#94A3B8")
            fresh.status == "ENDED" -> Color.parseColor("#64748B")
            fresh.status == "PENDING" || !bothSigned -> Color.parseColor("#F59E0B")
            else -> Color.parseColor("#1ED760")
        }

        // 1. Official Sculpted Certificate Header (Embossed Gold/Accent Seal + Title + Status Pill)
        val headerStrip = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = buildChromeHeaderDrawable(activity, rc, isLight, 22)
            setPadding(dp(activity, 13), dp(activity, 13), dp(activity, 12), dp(activity, 13))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(dp(activity, 12), dp(activity, 6), dp(activity, 12), dp(activity, 6))
            }
        }
        headerStrip.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(activity, 44), dp(activity, 44)).apply { marginEnd = dp(activity, 12) }
            setImageDrawable(AgreementSealDrawable(accent, isLight))
        })
        val hCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(activity, 8) }
        }
        val hMetaRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        hMetaRow.addView(TextView(activity).apply {
            text = "AGREEMENT #${fresh.id.takeLast(5).uppercase(Locale.ENGLISH)}"
            setTextColor(accent); textSize = 9.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(activity, 7) }
        })
        hMetaRow.addView(TextView(activity).apply {
            text = statusPillText
            setTextColor(statusPillCol); textSize = 8.4f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.05f
            background = GradientDrawable().apply {
                cornerRadius = dp(activity, 7).toFloat()
                setColor(Color.argb(34, Color.red(statusPillCol), Color.green(statusPillCol), Color.blue(statusPillCol)))
            }
            setPadding(dp(activity, 6), dp(activity, 2), dp(activity, 6), dp(activity, 2))
        })
        hCol.addView(hMetaRow)
        hCol.addView(TextView(activity).apply {
            text = fresh.title
            setTextColor(fg); textSize = 17.5f; setTypeface(chatTypeface, Typeface.BOLD)
            maxLines = 2; ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(activity, 3), 0, 0)
        })
        headerStrip.addView(hCol)
        val btnClose = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(activity, 34), dp(activity, 34))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (isLight) Color.parseColor("#140F172A") else Color.parseColor("#1FFFFFFF")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(activity, 14), dp(activity, 14), Gravity.CENTER)
                setImageDrawable(FzGlyph("close", fg))
            })
            setOnClickListener { dlg.dismiss() }
        }
        springTap(btnClose, 0.88f)
        headerStrip.addView(btnClose)
        sheet.addView(headerStrip)

        val sc = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 14), dp(activity, 6), dp(activity, 14), dp(activity, 14))
        }
        sc.addView(body)
        sheet.addView(sc)

        // 2. Highlighted Promise Quote Box (Crisp Readable Typography + Left Accent Bar)
        val promiseCard = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(activity, 18).toFloat()
                setColor(cardBg)
                setStroke(dp(activity, 1), cardRim)
            }
            setPadding(dp(activity, 12), dp(activity, 12), dp(activity, 14), dp(activity, 12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(activity, 10) }
        }
        promiseCard.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(activity, 3), LinearLayout.LayoutParams.MATCH_PARENT).apply { marginEnd = dp(activity, 11) }
            background = GradientDrawable().apply { cornerRadius = dp(activity, 2).toFloat(); setColor(accent) }
        })
        val promCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        promCol.addView(TextView(activity).apply {
            text = "PROMISE & TERMS"
            setTextColor(accent); textSize = 9.4f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
        })
        promCol.addView(TextView(activity).apply {
            text = fresh.content.ifBlank { fresh.title }
            setTextColor(fg); textSize = 14.0f
            setLineSpacing(dp(activity, 3).toFloat(), 1.18f)
            setPadding(0, dp(activity, 5), 0, 0)
        })
        promiseCard.addView(promCol)
        body.addView(promiseCard)

        // 3. Sleek 2x2 Info Grid (Schedule Window, Performed By, Check-in Button, Created On)
        val whoPerforms = when {
            fresh.obligatedUids.contains(myUidKey) && fresh.obligatedUids.contains(fKey) -> "Both ($myName & ${friend.name})"
            fresh.obligatedUids.contains(myUidKey) -> "$myName (You)"
            else -> friend.name
        }
        val dtCreated = SimpleDateFormat("dd MMM yyyy • h:mm a", Locale.ENGLISH).format(Date(fresh.createdAtMs))

        fun makeInfoTile(label: String, value: String, valueCol: Int, addEndGap: Boolean): LinearLayout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(activity, 15).toFloat(); setColor(cardBg); setStroke(dp(activity, 1), cardRim) }
            setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                if (addEndGap) marginEnd = dp(activity, 8)
            }
            addView(TextView(activity).apply {
                text = label.uppercase(Locale.ENGLISH)
                setTextColor(sub); textSize = 9.0f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
            })
            addView(TextView(activity).apply {
                text = value
                setTextColor(valueCol); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(activity, 4), 0, 0)
                maxLines = 2; ellipsize = TextUtils.TruncateAt.END
            })
        }

        val infoRow1 = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(activity, 8) }
        }
        infoRow1.addView(makeInfoTile("Check-in Window", formatScheduleSummary(fresh), accent, true))
        infoRow1.addView(makeInfoTile("Performed By", whoPerforms, fg, false))
        body.addView(infoRow1)

        val infoRow2 = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(activity, 10) }
        }
        infoRow2.addView(makeInfoTile("Action Button", fresh.actionButtonText, fg, true))
        infoRow2.addView(makeInfoTile("Created On", dtCreated, sub, false))
        body.addView(infoRow2)

        // Dedicated Soft-Crimson Penalty Strip (only if penalty set)
        if (fresh.penaltyText.isNotBlank()) {
            val penStrip = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(activity, 14).toFloat()
                    setColor(if (isLight) Color.parseColor("#FFF1F2") else Color.parseColor("#24121B"))
                    setStroke(dp(activity, 1), Color.parseColor("#55F43F5E"))
                }
                setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(activity, 10) }
            }
            penStrip.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(activity, 16), dp(activity, 16)).apply { marginEnd = dp(activity, 9) }
                setImageDrawable(FzGlyph("clock", Color.parseColor("#FB7185")))
            })
            val pCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
            pCol.addView(TextView(activity).apply {
                text = "IF MISSED"
                setTextColor(Color.parseColor("#FB7185")); textSize = 8.8f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.09f
            })
            pCol.addView(TextView(activity).apply {
                text = fresh.penaltyText
                setTextColor(if (isLight) Color.parseColor("#BE123C") else Color.parseColor("#FDA4AF"))
                textSize = 12.6f; setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(activity, 2), 0, 0)
            })
            penStrip.addView(pCol)
            body.addView(penStrip)
        }

        // 4. Unified Performance Card: Live 7-Day Streak Strip + Streak/Done/Missed Counters!
        val (streak, doneCnt, missCnt) = computeStats(fresh)
        val perfCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(activity, 18).toFloat(); setColor(cardBg); setStroke(dp(activity, 1), cardRim) }
            setPadding(dp(activity, 13), dp(activity, 12), dp(activity, 13), dp(activity, 12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(activity, 10) }
        }
        val weekRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(activity, 11) }
        }
        val primaryObUid = fresh.obligatedUids.firstOrNull() ?: myUidKey
        val dayShortNames = arrayOf("M", "T", "W", "T", "F", "S", "S")
        val nowMs = System.currentTimeMillis()
        for (offset in -6..0) {
            val calDay = Calendar.getInstance().apply {
                timeInMillis = nowMs
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dk = todayDateKey(calDay.timeInMillis)
            val dow = currentDayOfWeekIso(calDay.timeInMillis)
            val st = getLogStatusFor(fresh, dk, primaryObUid)
            val isToday = offset == 0
            val cell = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val dot = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(activity, 26), dp(activity, 26)).apply { bottomMargin = dp(activity, 4) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    when {
                        st == "DONE" -> setColor(Color.parseColor("#1ED760"))
                        st == "MISSED" -> setColor(Color.parseColor("#F43F5E"))
                        isToday -> {
                            setColor(Color.argb(38, Color.red(accent), Color.green(accent), Color.blue(accent)))
                            setStroke(dp(activity, 2), accent)
                        }
                        else -> setColor(softBg)
                    }
                }
                when {
                    st == "DONE" -> addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(activity, 13), dp(activity, 13), Gravity.CENTER)
                        setImageDrawable(FzGlyph("check", Color.parseColor("#0B0C10")))
                    })
                    st == "MISSED" -> addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(activity, 11), dp(activity, 11), Gravity.CENTER)
                        setImageDrawable(FzGlyph("close", Color.WHITE))
                    })
                    isToday -> addView(View(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(activity, 6), dp(activity, 6), Gravity.CENTER)
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(accent) }
                    })
                }
            }
            cell.addView(dot)
            cell.addView(TextView(activity).apply {
                text = dayShortNames[(dow - 1).coerceIn(0, 6)]
                setTextColor(if (isToday) accent else sub)
                textSize = 9.6f; setTypeface(null, if (isToday) Typeface.BOLD else Typeface.NORMAL)
            })
            weekRow.addView(cell)
        }
        perfCard.addView(weekRow)

        perfCard.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(activity, 1)).apply { bottomMargin = dp(activity, 10) }
            setBackgroundColor(cardRim)
        })

        val statsRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        fun addStatCol(num: String, lbl: String, col: Int) {
            val t = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            t.addView(TextView(activity).apply { text = num; setTextColor(col); textSize = 18.5f; setTypeface(null, Typeface.BOLD) })
            t.addView(TextView(activity).apply { text = lbl; setTextColor(sub); textSize = 10.2f; setPadding(0, dp(activity, 2), 0, 0) })
            statsRow.addView(t)
        }
        addStatCol("${streak}d", "Current Streak", accent)
        addStatCol("$doneCnt", "Completed", Color.parseColor("#1ED760"))
        addStatCol("$missCnt", "Missed", Color.parseColor("#F43F5E"))
        perfCard.addView(statsRow)
        body.addView(perfCard)

        // 5. Digital Signatures Section with Avatars + Direct Witness Sign / Remind Action!
        val sigRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        fun addSigBox(partyName: String, photoUrl: String, role: String, signed: Boolean, canSignInline: Boolean, canNudgeFriend: Boolean, addGap: Boolean) {
            val box = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(activity, 16).toFloat()
                    setColor(cardBg)
                    setStroke(dp(activity, 1), if (signed) Color.parseColor("#781ED760") else Color.parseColor("#55F59E0B"))
                }
                setPadding(dp(activity, 11), dp(activity, 11), dp(activity, 11), dp(activity, 11))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (addGap) marginEnd = dp(activity, 8) }
            }
            val topP = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            topP.addView(buildMiniPartyAvatar(activity, photoUrl, partyName, 26, if (signed) Color.parseColor("#1ED760") else accent, isLight))
            topP.addView(TextView(activity).apply {
                text = role; setTextColor(sub); textSize = 8.8f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.07f
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            box.addView(topP)

            box.addView(TextView(activity).apply {
                text = if (signed) partyName else "Unsigned"
                setTextColor(if (signed) fg else sub)
                textSize = 15.2f
                setTypeface(Typeface.SERIF, Typeface.BOLD_ITALIC)
                setPadding(0, dp(activity, 7), 0, dp(activity, 4))
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            box.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(activity, 1)).apply { bottomMargin = dp(activity, 6) }
                setBackgroundColor(if (signed) Color.parseColor("#381ED760") else cardRim)
            })
            if (signed) {
                box.addView(TextView(activity).apply {
                    text = "Verified Signed ✓"
                    setTextColor(Color.parseColor("#1ED760"))
                    textSize = 10.2f; setTypeface(null, Typeface.BOLD)
                })
            } else if (canSignInline) {
                val inlineSign = TextView(activity).apply {
                    text = "Tap to Sign ✓"
                    gravity = Gravity.CENTER
                    setTextColor(Color.parseColor("#0B0C10")); textSize = 10.6f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(activity, 9).toFloat(); setColor(Color.parseColor("#1ED760")) }
                    setPadding(dp(activity, 8), dp(activity, 5), dp(activity, 8), dp(activity, 5))
                    setOnClickListener {
                        signAgreement(activity, friend, fresh.id)
                        dlg.dismiss()
                        onChanged()
                        Toast.makeText(activity, "Signed ✓", Toast.LENGTH_SHORT).show()
                    }
                }
                springTap(inlineSign, 0.94f)
                box.addView(inlineSign)
            } else if (canNudgeFriend) {
                val nudgeBtn = TextView(activity).apply {
                    text = "Ask to Sign 🔔"
                    gravity = Gravity.CENTER
                    setTextColor(Color.parseColor("#F59E0B")); textSize = 10.2f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(activity, 9).toFloat()
                        setColor(Color.parseColor("#22F59E0B"))
                        setStroke(dp(activity, 1), Color.parseColor("#55F59E0B"))
                    }
                    setPadding(dp(activity, 8), dp(activity, 5), dp(activity, 8), dp(activity, 5))
                    setOnClickListener {
                        val sent = sendAgreementReminderPing(activity, friend, fresh)
                        Toast.makeText(activity, if (sent) "Sign request sent to ${friend.name}!" else "Reminder already sent recently", Toast.LENGTH_SHORT).show()
                    }
                }
                springTap(nudgeBtn, 0.94f)
                box.addView(nudgeBtn)
            } else {
                box.addView(TextView(activity).apply {
                    text = "Pending Signature"
                    setTextColor(Color.parseColor("#F59E0B"))
                    textSize = 10.2f; setTypeface(null, Typeface.BOLD)
                })
            }
            sigRow.addView(box)
        }
        val myRole = if (fresh.obligatedUids.contains(myUidKey)) "PROMISOR (YOU)" else "WITNESS (YOU)"
        val friendRole = if (fresh.obligatedUids.contains(fKey)) "PROMISOR" else "WITNESS"
        val needsMySign = needsSignatureFrom(fresh, myUidKey)
        val isWitnessSign = needsMySign && !fresh.obligatedUids.contains(myUidKey)
        addSigBox(myName, myPhoto, myRole, iSigned, canSignInline = needsMySign, canNudgeFriend = false, addGap = true)
        addSigBox(friend.name, friend.photoUrl, friendRole, friendSigned, canSignInline = false, canNudgeFriend = !friendSigned && (fresh.status == "PENDING" || fresh.status == "ACTIVE"), addGap = false)
        body.addView(sigRow)

        // 6. Synced Footer Action Bar (STRICT Time-Window Guard for Check-In + Witness Sign!)
        val footerBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = buildChromeFooterDrawable(activity, rc, isLight, 20)
            setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(dp(activity, 12), dp(activity, 4), dp(activity, 12), dp(activity, 14))
            }
        }
        val todayDk = todayDateKey(nowMs)
        val iAmObligated = fresh.obligatedUids.contains(myUidKey)
        val alreadyDoneToday = getLogStatusFor(fresh, todayDk, myUidKey) == "DONE"
        val inWindowNow = isWithinCheckInWindow(fresh, nowMs)

        if (needsMySign) {
            val bSign = TextView(activity).apply {
                text = if (isWitnessSign) "Sign as Witness ✓" else "Sign Agreement ✓"
                gravity = Gravity.CENTER; setTextColor(Color.parseColor("#0B0C10"))
                textSize = 13f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(activity, 14).toFloat(); setColor(Color.parseColor("#1ED760")) }
                setPadding(dp(activity, 14), dp(activity, 11), dp(activity, 14), dp(activity, 11))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.55f).apply { marginEnd = dp(activity, 8) }
                setOnClickListener {
                    signAgreement(activity, friend, fresh.id)
                    dlg.dismiss()
                    onChanged()
                    Toast.makeText(activity, if (isWitnessSign) "Signed as Witness ✓" else "Agreement Signed & Active!", Toast.LENGTH_SHORT).show()
                }
            }
            springTap(bSign); footerBar.addView(bSign)
        } else if (fresh.status == "ACTIVE" && iAmObligated) {
            if (alreadyDoneToday) {
                val bDoneBadge = TextView(activity).apply {
                    text = "Done Today ✓"
                    gravity = Gravity.CENTER; setTextColor(Color.parseColor("#1ED760"))
                    textSize = 12.4f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(activity, 14).toFloat()
                        setColor(Color.parseColor("#221ED760"))
                        setStroke(dp(activity, 1), Color.parseColor("#551ED760"))
                    }
                    setPadding(dp(activity, 12), dp(activity, 11), dp(activity, 12), dp(activity, 11))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.45f).apply { marginEnd = dp(activity, 8) }
                }
                footerBar.addView(bDoneBadge)
            } else if (inWindowNow) {
                val bDone = TextView(activity).apply {
                    text = "${fresh.actionButtonText} ✓"; gravity = Gravity.CENTER; setTextColor(Color.parseColor("#0B0C10"))
                    textSize = 12.6f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(activity, 14).toFloat(); setColor(Color.parseColor("#1ED760")) }
                    setPadding(dp(activity, 12), dp(activity, 11), dp(activity, 12), dp(activity, 11))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.45f).apply { marginEnd = dp(activity, 8) }
                    setOnClickListener {
                        if (completeAgreementToday(activity, friend, fresh.id)) {
                            dlg.dismiss()
                            onChanged()
                        }
                    }
                }
                springTap(bDone); footerBar.addView(bDone)
            } else {
                val lockedLbl = if (isPastTodayDeadline(fresh, nowMs)) {
                    "Window Closed"
                } else {
                    "Opens ${formatMinutes12h(fresh.bannerStartMin)}"
                }
                val bLocked = TextView(activity).apply {
                    text = "🔒 $lockedLbl"
                    gravity = Gravity.CENTER; setTextColor(sub)
                    textSize = 12.0f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(activity, 14).toFloat()
                        setColor(if (isLight) Color.parseColor("#100F172A") else Color.parseColor("#16FFFFFF"))
                        setStroke(dp(activity, 1), cardRim)
                    }
                    setPadding(dp(activity, 10), dp(activity, 11), dp(activity, 10), dp(activity, 11))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.45f).apply { marginEnd = dp(activity, 8) }
                    setOnClickListener {
                        Toast.makeText(
                            activity,
                            "You can tick \"${fresh.actionButtonText}\" only between ${formatMinutes12h(fresh.bannerStartMin)} – ${formatMinutes12h(fresh.deadlineMin)}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                footerBar.addView(bLocked)
            }
        }

        if (fresh.status == "ACTIVE" || fresh.status == "PAUSED") {
            val bPause = TextView(activity).apply {
                text = if (fresh.status == "PAUSED") "Resume" else "Pause"
                gravity = Gravity.CENTER; setTextColor(fg); textSize = 12.2f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(activity, 14).toFloat(); setColor(if (isLight) Color.parseColor("#140F172A") else Color.parseColor("#1EFFFFFF")) }
                setPadding(dp(activity, 12), dp(activity, 11), dp(activity, 12), dp(activity, 11))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(activity, 8) }
                setOnClickListener {
                    val nextSt = if (fresh.status == "PAUSED") "ACTIVE" else "PAUSED"
                    setAgreementStatus(activity, friend, fresh.id, nextSt)
                    dlg.dismiss()
                    onChanged()
                }
            }
            springTap(bPause); footerBar.addView(bPause)
        }

        val bDel = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(activity, 42), dp(activity, 42))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#24EF4444")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(activity, 17), dp(activity, 17), Gravity.CENTER)
                setImageDrawable(FzGlyph("trash", Color.parseColor("#F87171")))
            })
            setOnClickListener {
                deleteAgreement(activity, friend, fresh.id)
                dlg.dismiss()
                onChanged()
                Toast.makeText(activity, "Agreement deleted", Toast.LENGTH_SHORT).show()
            }
        }
        springTap(bDel, 0.88f)
        footerBar.addView(bDel)
        sheet.addView(footerBar)

        backdrop.addView(sheet)
        dlg.setContentView(backdrop)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            setDimAmount(0f)
        }
        dlg.show()
        sheet.translationY = dp(activity, 240).toFloat()
        sheet.animate().translationY(0f).setDuration(210L).setInterpolator(DecelerateInterpolator()).start()
    }

    /**
     * Bottom-Sheet Creator for ANY Type of Agreement (Daily / Weekly / One-Time / Mutual) — synced to Header/Footer Style!
     */
    internal fun openCreateAgreementSheet(
        activity: Activity,
        friend: FriendProfile,
        isLight: Boolean,
        bubbleCfg: ChatBubbleConfig,
        chatTypeface: Typeface,
        onCreated: (ChatAgreement) -> Unit = {}
    ) {
        val rc = resolveChatChromeStyle(bubbleCfg, isLight, hasSubBanner = true, focused = false)
        val accent = resolveAccent(rc, isLight)
        val pageBg = if (isLight) Color.parseColor("#F4F6FB") else Color.parseColor("#0B0F1A")
        val cardBg = if (isLight) Color.WHITE else Color.parseColor("#131929")
        val cardRim = if (rc.enabled) rc.dividerColor else if (isLight) Color.parseColor("#1C0F172A") else Color.parseColor("#24FFFFFF")
        val fg = if (isLight) Color.parseColor("#0F172A") else Color.WHITE
        val sub = if (isLight) Color.parseColor("#475569") else Color.parseColor("#9DA8BF")

        var selType = "DAILY"
        var selPerformer = "ME" // ME | FRIEND | BOTH
        val selDays = linkedSetOf("1", "2", "3", "4", "5", "6", "7")
        var selDateKey = todayDateKey()
        var startMin = 21 * 60 // 9:00 PM
        var deadMin = 21 * 60 + 30 // 9:30 PM

        val dlg = Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dlg.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        val backdrop = FrameLayout(activity).apply {
            setBackgroundColor(Color.parseColor("#99000000"))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setOnClickListener { dlg.dismiss() }
        }
        val sheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            background = GradientDrawable().apply {
                val r = dp(activity, 26).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setColor(pageBg)
                setStroke(dp(activity, 1), if (rc.enabled) rc.strokeColor else Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent)))
            }
            val maxH = (activity.resources.displayMetrics.heightPixels * 0.90f).toInt()
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, maxH, Gravity.BOTTOM)
        }

        // Header synced to chat chrome
        val head = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = buildChromeHeaderDrawable(activity, rc, isLight, 22)
            setPadding(dp(activity, 14), dp(activity, 11), dp(activity, 12), dp(activity, 11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(dp(activity, 12), dp(activity, 12), dp(activity, 12), dp(activity, 6))
            }
        }
        head.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(activity, 20), dp(activity, 20)).apply { marginEnd = dp(activity, 10) }
            setImageDrawable(FzGlyph("contract", accent))
        })
        head.addView(TextView(activity).apply {
            text = "New Agreement with ${friend.name}"
            setTextColor(fg); textSize = 15.8f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        head.addView(FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(activity, 32), dp(activity, 32))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (isLight) Color.parseColor("#140F172A") else Color.parseColor("#1EFFFFFF")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(activity, 13), dp(activity, 13), Gravity.CENTER)
                setImageDrawable(FzGlyph("close", fg))
            })
            setOnClickListener { dlg.dismiss() }
        })
        sheet.addView(head)

        val sc = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val form = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 14), dp(activity, 6), dp(activity, 14), dp(activity, 16))
        }
        sc.addView(form)
        sheet.addView(sc)

        fun addLbl(t: String) {
            form.addView(TextView(activity).apply {
                text = t; setTextColor(sub); textSize = 10.4f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.09f
                setPadding(dp(activity, 2), dp(activity, 10), 0, dp(activity, 5))
            })
        }
        fun makeInput(hintTxt: String, multiLine: Boolean = false): EditText {
            return EditText(activity).apply {
                hint = hintTxt; setHintTextColor(sub); setTextColor(fg); textSize = 13.8f; typeface = chatTypeface
                if (multiLine) { minLines = 2; maxLines = 4; gravity = Gravity.TOP or Gravity.START } else { setSingleLine(true) }
                background = GradientDrawable().apply { cornerRadius = dp(activity, 14).toFloat(); setColor(cardBg); setStroke(dp(activity, 1), cardRim) }
                setPadding(dp(activity, 13), dp(activity, 11), dp(activity, 13), dp(activity, 11))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
        }

        val etTitle = makeInput("Agreement Name (e.g. Dinner Before 9:30 PM)")
        val etContent = makeInput("Terms / Promise details...", multiLine = true)
        val etButton = makeInput("Banner Action Button (e.g. Dinner Done)").apply { setText("Dinner Done") }
        val etPenalty = makeInput("Optional Penalty / Treat (e.g. Miss = Ice Cream Treat)")

        val tvStartTime = TextView(activity)
        val tvDeadTime = TextView(activity)
        val tvDatePick = TextView(activity)
        val weeklyDaysRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; visibility = View.GONE }
        val oneTimeDateWrap = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }

        val typePills = LinkedHashMap<String, TextView>()
        val perfPills = LinkedHashMap<String, TextView>()

        fun refreshPickersUi() {
            tvStartTime.text = formatMinutes12h(startMin)
            tvDeadTime.text = formatMinutes12h(deadMin)
            tvDatePick.text = selDateKey
            weeklyDaysRow.visibility = if (selType == "WEEKLY") View.VISIBLE else View.GONE
            oneTimeDateWrap.visibility = if (selType == "ONETIME") View.VISIBLE else View.GONE
            for ((k, tv) in typePills) {
                val on = k == selType
                tv.setTextColor(if (on) Color.parseColor("#0B0C10") else fg)
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(activity, 14).toFloat()
                    setColor(if (on) accent else cardBg)
                    if (!on) setStroke(dp(activity, 1), cardRim)
                }
            }
            for ((k, tv) in perfPills) {
                val on = k == selPerformer
                tv.setTextColor(if (on) Color.parseColor("#0B0C10") else fg)
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(activity, 14).toFloat()
                    setColor(if (on) Color.parseColor("#1ED760") else cardBg)
                    if (!on) setStroke(dp(activity, 1), cardRim)
                }
            }
        }

        // 1. Quick Templates Row
        addLbl("QUICK TEMPLATES")
        val tplRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        data class AgrTpl(val label: String, val title: String, val content: String, val btn: String, val sMin: Int, val dMin: Int, val pen: String, val type: String, val perf: String)
        val templates = listOf(
            AgrTpl("Dinner Time", "Dinner Before 9:30 PM", "Roj raat 9:30 PM se pehle dinner complete karna hai — no skipping!", "Dinner Done", 21 * 60, 21 * 60 + 30, "Miss hua to treat pakki!", "DAILY", "ME"),
            AgrTpl("Sleep Early", "Sleep Before 11:30 PM", "Phone side rakh kar 11:30 PM tak so jana hai.", "Going to Sleep", 23 * 60, 23 * 60 + 30, "Morning voice note apology", "DAILY", "ME"),
            AgrTpl("Daily Study", "Study Target Complete", "Aaj ka study goal bina distraction ke complete karna hai.", "Study Done", 20 * 60, 21 * 60, "Extra 1 hour revision tomorrow", "WEEKLY", "ME"),
            AgrTpl("Mutual Vibe", "No Late Night Overthinking", "Dono 11 PM se pehle din ka update dekar relax karenge.", "Done Today", 22 * 60 + 30, 23 * 60, "Next song dedication", "MUTUAL", "BOTH")
        )
        for (tpl in templates) {
            val p = TextView(activity).apply {
                text = tpl.label; setTextColor(accent); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(activity, 14).toFloat()
                    setColor(Color.argb(28, Color.red(accent), Color.green(accent), Color.blue(accent)))
                    setStroke(dp(activity, 1), Color.argb(85, Color.red(accent), Color.green(accent), Color.blue(accent)))
                }
                setPadding(dp(activity, 12), dp(activity, 7), dp(activity, 12), dp(activity, 7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(activity, 7) }
                setOnClickListener {
                    etTitle.setText(tpl.title)
                    etContent.setText(tpl.content)
                    etButton.setText(tpl.btn)
                    etPenalty.setText(tpl.pen)
                    startMin = tpl.sMin; deadMin = tpl.dMin
                    selType = tpl.type; selPerformer = tpl.perf
                    refreshPickersUi()
                }
            }
            springTap(p, 0.92f)
            tplRow.addView(p)
        }
        form.addView(HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false; addView(tplRow) })

        // 2. Agreement Type
        addLbl("AGREEMENT TYPE")
        val typeRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        for ((k, lbl) in listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "ONETIME" to "One-Time", "MUTUAL" to "Mutual")) {
            val tv = TextView(activity).apply {
                text = lbl; gravity = Gravity.CENTER; textSize = 11.8f; setTypeface(null, Typeface.BOLD)
                setPadding(dp(activity, 8), dp(activity, 9), dp(activity, 8), dp(activity, 9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(activity, 6) }
                setOnClickListener {
                    selType = k
                    if (k == "MUTUAL") selPerformer = "BOTH"
                    refreshPickersUi()
                }
            }
            typePills[k] = tv; typeRow.addView(tv)
        }
        form.addView(typeRow)

        // Weekly day chips
        val dayLabels = listOf("1" to "M", "2" to "T", "3" to "W", "4" to "T", "5" to "F", "6" to "S", "7" to "S")
        weeklyDaysRow.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(activity, 8) }
        for ((dk, dTxt) in dayLabels) {
            val tvD = TextView(activity).apply {
                text = dTxt; gravity = Gravity.CENTER; textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, dp(activity, 34), 1f).apply { marginEnd = dp(activity, 5) }
                fun styleDay() {
                    val on = selDays.contains(dk)
                    setTextColor(if (on) Color.parseColor("#0B0C10") else sub)
                    background = GradientDrawable().apply { cornerRadius = dp(activity, 10).toFloat(); setColor(if (on) accent else cardBg); if (!on) setStroke(dp(activity, 1), cardRim) }
                }
                styleDay()
                setOnClickListener {
                    if (selDays.contains(dk) && selDays.size > 1) selDays.remove(dk) else selDays.add(dk)
                    styleDay()
                }
            }
            weeklyDaysRow.addView(tvD)
        }
        form.addView(weeklyDaysRow)

        // One-Time Date Picker
        tvDatePick.apply {
            setTextColor(fg); textSize = 13.4f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(activity, 13).toFloat(); setColor(cardBg); setStroke(dp(activity, 1), cardRim) }
            setPadding(dp(activity, 13), dp(activity, 10), dp(activity, 13), dp(activity, 10))
            setOnClickListener {
                val cal = Calendar.getInstance()
                DatePickerDialog(activity, { _, y, m, d ->
                    selDateKey = String.format(Locale.ENGLISH, "%04d-%02d-%02d", y, m + 1, d)
                    refreshPickersUi()
                }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
            }
        }
        oneTimeDateWrap.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(activity, 8) }
        oneTimeDateWrap.addView(tvDatePick)
        form.addView(oneTimeDateWrap)

        // 3. Who Signs / Performs
        addLbl("WHO WILL COMPLETE IT?")
        val perfRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        for ((k, lbl) in listOf("ME" to "Me (Sign Now)", "FRIEND" to friend.name, "BOTH" to "Both (Mutual)")) {
            val tv = TextView(activity).apply {
                text = lbl; gravity = Gravity.CENTER; textSize = 11.4f; setTypeface(null, Typeface.BOLD)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(activity, 8), dp(activity, 9), dp(activity, 8), dp(activity, 9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(activity, 6) }
                setOnClickListener {
                    selPerformer = k
                    if (k == "BOTH") selType = "MUTUAL"
                    refreshPickersUi()
                }
            }
            perfPills[k] = tv; perfRow.addView(tv)
        }
        form.addView(perfRow)

        addLbl("AGREEMENT NAME")
        form.addView(etTitle)
        addLbl("TERMS & DETAILS")
        form.addView(etContent)

        // 4. Schedule Times (Banner Appears At + Deadline)
        addLbl("PIN BANNER TIME & DEADLINE")
        val timeRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        fun makeTimeTile(lbl: String, valueTv: TextView, addGap: Boolean, onTap: () -> Unit): LinearLayout {
            valueTv.setTextColor(accent); valueTv.textSize = 15f; valueTv.setTypeface(null, Typeface.BOLD)
            return LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply { cornerRadius = dp(activity, 14).toFloat(); setColor(cardBg); setStroke(dp(activity, 1), cardRim) }
                setPadding(dp(activity, 12), dp(activity, 9), dp(activity, 12), dp(activity, 9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (addGap) marginEnd = dp(activity, 8) }
                addView(TextView(activity).apply { text = lbl; setTextColor(sub); textSize = 10f; setTypeface(null, Typeface.BOLD) })
                addView(valueTv)
                setOnClickListener { onTap() }
            }
        }
        timeRow.addView(makeTimeTile("Banner Starts", tvStartTime, true) {
            TimePickerDialog(activity, { _, h, m -> startMin = h * 60 + m; refreshPickersUi() }, startMin / 60, startMin % 60, false).show()
        })
        timeRow.addView(makeTimeTile("Deadline Time", tvDeadTime, false) {
            TimePickerDialog(activity, { _, h, m -> deadMin = h * 60 + m; refreshPickersUi() }, deadMin / 60, deadMin % 60, false).show()
        })
        form.addView(timeRow)

        addLbl("ACTION BUTTON TEXT")
        form.addView(etButton)
        addLbl("PENALTY / REWARD (OPTIONAL)")
        form.addView(etPenalty)

        refreshPickersUi()

        // Footer Submit Bar synced to chat chrome
        val foot = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = buildChromeFooterDrawable(activity, rc, isLight, 20)
            setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(dp(activity, 12), dp(activity, 4), dp(activity, 12), dp(activity, 12))
            }
        }
        val btnCreate = TextView(activity).apply {
            text = "Create & Send Agreement ✓"
            gravity = Gravity.CENTER; setTextColor(Color.parseColor("#0B0C10")); textSize = 13.8f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(activity, 15).toFloat(); setColor(accent) }
            setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setOnClickListener {
                val t = etTitle.text?.toString()?.trim().orEmpty()
                if (t.isBlank()) {
                    Toast.makeText(activity, "Agreement name likho pehle!", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val agr = createAgreementAndSendCard(
                    ctx = activity,
                    friend = friend,
                    title = t,
                    content = etContent.text?.toString()?.trim().orEmpty(),
                    type = selType,
                    daysCsv = selDays.sorted().joinToString(","),
                    oneTimeDateKey = selDateKey,
                    bannerStartMin = startMin,
                    deadlineMin = deadMin,
                    actionButtonText = etButton.text?.toString()?.trim().orEmpty().ifBlank { "Done" },
                    penaltyText = etPenalty.text?.toString()?.trim().orEmpty(),
                    performerChoice = selPerformer
                )
                dlg.dismiss()
                onCreated(agr)
            }
        }
        springTap(btnCreate, 0.95f)
        foot.addView(btnCreate)
        sheet.addView(foot)

        backdrop.addView(sheet)
        dlg.setContentView(backdrop)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            setDimAmount(0f)
        }
        dlg.show()
        sheet.translationY = dp(activity, 260).toFloat()
        sheet.animate().translationY(0f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
    }

    /**
     * Populates an Agreements Tab body (used both inside Shared Media & Hub "Agreements" tab AND standalone Agreements Hub!)
     */
    internal fun populateAgreementsTabList(
        activity: Activity,
        friend: FriendProfile,
        container: LinearLayout,
        isLight: Boolean,
        bubbleCfg: ChatBubbleConfig,
        chatTypeface: Typeface,
        onRefreshHost: () -> Unit
    ) {
        container.removeAllViews()
        val rc = resolveChatChromeStyle(bubbleCfg, isLight, hasSubBanner = true, focused = false)
        val accent = resolveAccent(rc, isLight)
        val cardBg = if (isLight) Color.WHITE else Color.parseColor("#131929")
        val cardRim = if (rc.enabled) rc.dividerColor else if (isLight) Color.parseColor("#1C0F172A") else Color.parseColor("#24FFFFFF")
        val fg = if (isLight) Color.parseColor("#0F172A") else Color.WHITE
        val sub = if (isLight) Color.parseColor("#475569") else Color.parseColor("#9DA8BF")
        val myUidKey = safeKey(resolveMyUid(activity))

        // Top "+ Create New Agreement" Chrome-Synced CTA Banner
        val createCard = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = buildChromeHeaderDrawable(activity, rc, isLight, 18)
            setPadding(dp(activity, 13), dp(activity, 12), dp(activity, 13), dp(activity, 12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(activity, 12) }
            setOnClickListener {
                openCreateAgreementSheet(activity, friend, isLight, bubbleCfg, chatTypeface) { onRefreshHost() }
            }
        }
        createCard.addView(FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(activity, 38), dp(activity, 38)).apply { marginEnd = dp(activity, 11) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(accent) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(activity, 18), dp(activity, 18), Gravity.CENTER)
                setImageDrawable(FzGlyph("plus", Color.parseColor("#0B0C10")))
            })
        })
        val cCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        cCol.addView(TextView(activity).apply { text = "Create New Agreement"; setTextColor(fg); textSize = 14.2f; setTypeface(null, Typeface.BOLD) })
        cCol.addView(TextView(activity).apply { text = "Daily, Weekly, One-Time or Mutual promise with auto reminders"; setTextColor(sub); textSize = 11.2f })
        createCard.addView(cCol)
        springTap(createCard, 0.96f)
        container.addView(createCard)

        val all = getAgreementsWith(activity, friend.uid)
        if (all.isEmpty()) {
            container.addView(TextView(activity).apply {
                text = "No agreements with ${friend.name} yet.\nTap above to sign your first promise!"
                setTextColor(sub); textSize = 13f; gravity = Gravity.CENTER
                setPadding(dp(activity, 18), dp(activity, 34), dp(activity, 18), dp(activity, 34))
            })
            return
        }

        for (agr in all) {
            val (streak, doneCnt, missCnt) = computeStats(agr)
            val stCol = when (agr.status) {
                "PENDING" -> Color.parseColor("#F59E0B")
                "PAUSED" -> Color.parseColor("#94A3B8")
                "ENDED" -> Color.parseColor("#64748B")
                else -> Color.parseColor("#1ED760")
            }
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply { cornerRadius = dp(activity, 17).toFloat(); setColor(cardBg); setStroke(dp(activity, 1), cardRim) }
                setPadding(dp(activity, 13), dp(activity, 11), dp(activity, 13), dp(activity, 11))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(activity, 9) }
                setOnClickListener {
                    openContractDetailSheet(activity, friend, agr, isLight, bubbleCfg, chatTypeface) { onRefreshHost() }
                }
            }
            val rTop = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            rTop.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(activity, 24), dp(activity, 24)).apply { marginEnd = dp(activity, 9) }
                setImageDrawable(AgreementSealDrawable(accent, isLight))
            })
            rTop.addView(TextView(activity).apply {
                text = agr.title; setTextColor(fg); textSize = 14.4f; setTypeface(chatTypeface, Typeface.BOLD)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(activity, 8) }
            })
            rTop.addView(TextView(activity).apply {
                text = agr.status
                setTextColor(stCol); textSize = 9f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(activity, 8).toFloat(); setColor(Color.argb(32, Color.red(stCol), Color.green(stCol), Color.blue(stCol))) }
                setPadding(dp(activity, 7), dp(activity, 3), dp(activity, 7), dp(activity, 3))
            })
            row.addView(rTop)

            row.addView(TextView(activity).apply {
                text = formatScheduleSummary(agr)
                setTextColor(accent); textSize = 11.2f; setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(activity, 5), 0, dp(activity, 3))
            })
            row.addView(TextView(activity).apply {
                val needSign = needsSignatureFrom(agr, myUidKey)
                val isWit = needSign && !agr.obligatedUids.contains(myUidKey)
                text = when {
                    isWit -> "Tap to sign as Witness ✓"
                    needSign -> "Tap to review & sign this agreement"
                    else -> "Streak: ${streak}d • Done: $doneCnt • Missed: $missCnt"
                }
                setTextColor(if (needSign) Color.parseColor("#F59E0B") else sub); textSize = 11.2f
            })
            springTap(row, 0.97f)
            container.addView(row)
        }
    }
}
