package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.text.TextUtils
import android.util.Base64
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * NovaPyqHub v8.0 — Pure PDF PYQ & Important Cloud Library:
 * - Admin picks any PDF directly from phone storage (with Subject, Year, Set & Title) OR pastes a Google Drive / Direct PDF link.
 * - Direct phone uploads split cleanly into 360 KB Base64 chunks inside Firebase Realtime Database (`pyq_pdf_blobs/{id}`),
 *   so ZERO extra Gradle SDKs or external servers are required, and EVERY user sees uploaded PDFs in real time!
 * - PYQ Tab organizes cleanly by Subject -> Year Folders -> PYQ PDFs (with Set badge, Size, Offline badge, Reading Timer).
 * - Tapping any PDF downloads once with a clean progress card, caches permanently offline, and opens natively inside
 *   `PdfReaderActivity` (full pinch-zoom, smooth landscape mode, night mode, saved reading timer).
 */
object NovaPyqHub {

    data class PyqPdfDoc(
        val id: String,
        val kind: String, // "pyq" or "important"
        val subject: String,
        val year: String,
        val setCode: String,
        val title: String,
        val sizeBytes: Long,
        val storageType: String, // "rtdb" or "url"
        val chunkCount: Int,
        val pdfUrl: String,
        val createdAtMs: Long
    )

    val PYQ_SUBJECTS = listOf("All", "Physics", "Chemistry", "Maths", "Hindi", "English")
    val IMPORTANT_CATEGORIES = listOf("All", "Hindi Vidhayein", "English Rules", "Physics", "Chemistry", "Maths", "General")

    private const val MAX_DIRECT_PDF_BYTES = 14L * 1024L * 1024L // 14 MB direct phone upload via Firebase RTDB
    private const val CHUNK_RAW_BYTES = 360 * 1024 // 360 KB raw -> ~480 KB Base64 per chunk

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newFixedThreadPool(2)

    @Volatile
    private var listenersAttached = false

    @Volatile
    private var docsList: List<PyqPdfDoc> = emptyList()

    private var onDataChanged: (() -> Unit)? = null

    const val PRIMARY_SHARE_BASE_URL = "https://getnovapulse.vercel.app/"
    const val FALLBACK_SHARE_BASE_URL = "https://darkeio6307.github.io/StudyPulse/"

    @Volatile
    private var activeShareBaseUrl: String = PRIMARY_SHARE_BASE_URL

    fun getActiveShareBaseUrl(): String = activeShareBaseUrl

    private fun normalizeBaseShareUrl(raw: String?): String {
        val clean = raw?.trim().orEmpty()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) return PRIMARY_SHARE_BASE_URL
        return if (clean.endsWith("/")) clean else "$clean/"
    }

    fun syncGlobalShareBaseUrl(url: String, onResult: (Boolean, String) -> Unit) {
        if (!NovaCloudHub.isCurrentUserAdmin()) {
            onResult(false, "Admin access required")
            return
        }
        val normalized = normalizeBaseShareUrl(url)
        try {
            FirebaseDatabase.getInstance()
                .getReference("app_config")
                .child("share_base_url")
                .setValue(normalized)
                .addOnSuccessListener {
                    activeShareBaseUrl = normalized
                    onResult(true, "Share domain synced live: $normalized")
                }
                .addOnFailureListener { e ->
                    onResult(false, "Sync failed: ${e.message}")
                }
        } catch (t: Throwable) {
            onResult(false, "Error: ${t.message}")
        }
    }

    private var activeOpenDocFn: ((PyqPdfDoc) -> Unit)? = null

    private fun pyqPrefs(context: Context) =
        context.applicationContext.getSharedPreferences("novapulse_pyq_pdf_v8", Context.MODE_PRIVATE)

    fun getAllDocs(): List<PyqPdfDoc> = docsList

    fun getPyqDocs(): List<PyqPdfDoc> = docsList.filter { it.kind == "pyq" }

    fun getImportantDocs(): List<PyqPdfDoc> = docsList.filter { it.kind == "important" }

    fun initAndSync(context: Context, onChanged: () -> Unit) {
        val appCtx = context.applicationContext
        onDataChanged = onChanged
        val savedShareUrl = pyqPrefs(appCtx).getString("cached_share_base_url", null)
        if (!savedShareUrl.isNullOrBlank()) {
            activeShareBaseUrl = normalizeBaseShareUrl(savedShareUrl)
        }
        loadLocalCache(appCtx)
        attachFirebaseListeners(appCtx)
    }

    private fun notifyChanged() {
        mainHandler.post {
            try {
                onDataChanged?.invoke()
            } catch (_: Throwable) {
            }
        }
    }

    fun normalizeSubjectKey(rawSubject: String, titleFallback: String = ""): String {
        val combined = "$rawSubject $titleFallback".lowercase(Locale.ENGLISH)
        return when {
            combined.contains("phys") || combined.contains("भौतिक") -> "Physics"
            combined.contains("chem") || combined.contains("रसायन") -> "Chemistry"
            combined.contains("math") || combined.contains("गणित") -> "Maths"
            combined.contains("hindi") || combined.contains("हिन्द") || combined.contains("हिंद") -> "Hindi"
            combined.contains("eng") || combined.contains("अंग्रे") || combined.contains("अँग्रे") -> "English"
            else -> rawSubject.trim().ifBlank { "Physics" }
        }
    }

    fun normalizeCategoryKey(rawCategory: String, titleFallback: String = ""): String {
        val combined = "$rawCategory $titleFallback".lowercase(Locale.ENGLISH)
        return when {
            combined.contains("vidha") || combined.contains("विधा") || combined.contains("हिन्द") || combined.contains("हिंद") || combined.contains("hindi") -> "Hindi Vidhayein"
            combined.contains("eng") || combined.contains("grammar") || combined.contains("अंग्रे") -> "English Rules"
            combined.contains("phys") || combined.contains("भौतिक") -> "Physics"
            combined.contains("chem") || combined.contains("रसायन") -> "Chemistry"
            combined.contains("math") || combined.contains("गणित") -> "Maths"
            else -> "General"
        }
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "PDF"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) String.format(Locale.ENGLISH, "%.2f MB", mb)
        else "${(bytes / 1024L).coerceAtLeast(1)} KB"
    }

    fun inspectPickedPdf(context: Context, uri: Uri): Pair<String, Long> {
        var name = "Document.pdf"
        var size = -1L
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val n = c.getString(0)
                    if (!n.isNullOrBlank()) name = n
                    if (!c.isNull(1)) size = c.getLong(1)
                }
            }
        } catch (_: Throwable) {
        }
        return name to size
    }

    private fun normalizeDirectPdfUrl(rawUrl: String): String {
        val u = rawUrl.trim()
        // Auto-convert Google Drive share links -> direct download link
        val driveFileMatch = Regex("""drive\.google\.com/file/d/([A-Za-z0-9_-]+)""").find(u)
        if (driveFileMatch != null) {
            return "https://drive.google.com/uc?export=download&id=${driveFileMatch.groupValues[1]}"
        }
        val driveOpenMatch = Regex("""drive\.google\.com/open\?id=([A-Za-z0-9_-]+)""").find(u)
        if (driveOpenMatch != null) {
            return "https://drive.google.com/uc?export=download&id=${driveOpenMatch.groupValues[1]}"
        }
        // Auto-convert GitHub blob URL -> raw.githubusercontent.com
        val ghBlobMatch = Regex("""https?://github\.com/([^/]+)/([^/]+)/blob/(.+)""").find(u)
        if (ghBlobMatch != null) {
            return "https://raw.githubusercontent.com/${ghBlobMatch.groupValues[1]}/${ghBlobMatch.groupValues[2]}/${ghBlobMatch.groupValues[3]}"
        }
        return u
    }

    fun saveTitleMapping(context: Context, docId: String, title: String) {
        if (docId.isBlank() || title.isBlank()) return
        try {
            val p = pyqPrefs(context)
            val mapObj = JSONObject(p.getString("title_map_json", "{}") ?: "{}")
            mapObj.put(docId, title.trim())
            p.edit().putString("title_map_json", mapObj.toString()).apply()
        } catch (_: Throwable) {
        }
    }

    /**
     * Resolves any cached PYQ PDF path/URI (e.g. `-P8_apo6hQkKuagebodw.pdf`) back to its real
     * human-readable paper title (e.g. `UP Board Maths 2026 • Set 324(CX)`).
     */
    fun resolveDisplayTitleForUri(context: Context, uriStr: String?, fallbackName: String): String {
        val rawFallback = fallbackName.trim()
        val candidates = LinkedHashSet<String>()
        if (!uriStr.isNullOrBlank()) {
            val decoded = try { Uri.decode(uriStr) } catch (_: Throwable) { uriStr }
            val seg = decoded.substringAfterLast('/').substringBefore('?').trim()
            if (seg.isNotBlank()) candidates.add(seg.removeSuffix(".pdf").removeSuffix(".PDF"))
        }
        if (rawFallback.isNotBlank()) {
            candidates.add(rawFallback.removeSuffix(".pdf").removeSuffix(".PDF"))
        }
        for (cand in candidates) {
            val liveHit = docsList.firstOrNull { it.id == cand }
            if (liveHit != null && liveHit.title.isNotBlank()) return liveHit.title
        }
        try {
            val mapObj = JSONObject(pyqPrefs(context).getString("title_map_json", "{}") ?: "{}")
            for (cand in candidates) {
                val mapped = mapObj.optString(cand, "").trim()
                if (mapped.isNotBlank()) return mapped
            }
        } catch (_: Throwable) {
        }
        return rawFallback.ifBlank { "Document.pdf" }
    }

    fun getLocalCachedPdfFile(context: Context, docId: String): File {
        val dir = File(context.applicationContext.filesDir, "novapulse_pyq_pdfs")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "$docId.pdf")
    }

    fun isDocCachedOffline(context: Context, docId: String): Boolean {
        val f = getLocalCachedPdfFile(context, docId)
        return f.exists() && f.length() > 256L
    }

    private fun getSavedPdfReaderTimerText(context: Context, cachedFile: File): String? {
        if (!cachedFile.exists()) return null
        val uriStr = Uri.fromFile(cachedFile).toString()
        val rPrefs = context.applicationContext.getSharedPreferences("novapulse_pdf_v44", Context.MODE_PRIVATE)
        val key = uriStr.hashCode().toUInt().toString(16)
        val sec = rPrefs.getLong("pdf_timer_$key", 0L)
        if (sec <= 0L) return null
        val h = sec / 3600L
        val m = (sec % 3600L) / 60L
        val s = sec % 60L
        return if (h > 0L) String.format(Locale.ENGLISH, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.ENGLISH, "%02d:%02d", m, s)
    }

    // ================= FIREBASE METADATA SYNC + LOCAL CACHE =================

    private fun attachFirebaseListeners(appCtx: Context) {
        if (listenersAttached) return
        listenersAttached = true
        try {
            FirebaseDatabase.getInstance().getReference("pyq_pdfs").limitToLast(250)
                .addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val out = mutableListOf<PyqPdfDoc>()
                        for (child in snapshot.children) {
                            val id = child.key ?: continue
                            val title = child.child("title").getValue(String::class.java)?.trim() ?: continue
                            if (title.isEmpty()) continue
                            val kind = child.child("kind").getValue(String::class.java)?.trim()?.lowercase(Locale.ENGLISH) ?: "pyq"
                            val rawSub = child.child("subject").getValue(String::class.java)?.trim() ?: "Physics"
                            val year = child.child("year").getValue(String::class.java)?.trim()?.ifBlank { "2026" } ?: "2026"
                            val setCode = child.child("setCode").getValue(String::class.java)?.trim() ?: ""
                            val sizeBytes = child.child("sizeBytes").getValue(Long::class.java) ?: 0L
                            val storageType = child.child("storageType").getValue(String::class.java)?.trim() ?: "rtdb"
                            val chunkCount = (child.child("chunkCount").getValue(Long::class.java) ?: 0L).toInt()
                            val pdfUrl = child.child("pdfUrl").getValue(String::class.java)?.trim() ?: ""
                            val createdAtMs = child.child("createdAtMs").getValue(Long::class.java) ?: 0L

                            val subject = if (kind == "important") normalizeCategoryKey(rawSub, title) else normalizeSubjectKey(rawSub, title)
                            out.add(
                                PyqPdfDoc(
                                    id = id,
                                    kind = if (kind == "important") "important" else "pyq",
                                    subject = subject,
                                    year = year,
                                    setCode = setCode,
                                    title = title,
                                    sizeBytes = sizeBytes,
                                    storageType = storageType,
                                    chunkCount = chunkCount,
                                    pdfUrl = pdfUrl,
                                    createdAtMs = createdAtMs
                                )
                            )
                        }
                        val sorted = out.sortedByDescending { it.createdAtMs }
                        docsList = sorted
                        saveLocalCache(appCtx, sorted)
                        notifyChanged()
                    }

                    override fun onCancelled(error: DatabaseError) {}
                })

            // Live Remote Share Domain Switch (Primary: Vercel, Instant Fallback: GitHub Pages)
            FirebaseDatabase.getInstance().getReference("app_config").child("share_base_url")
                .addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val remoteUrl = snapshot.getValue(String::class.java)?.trim()
                        val resolved = if (remoteUrl.isNullOrBlank()) PRIMARY_SHARE_BASE_URL else normalizeBaseShareUrl(remoteUrl)
                        activeShareBaseUrl = resolved
                        pyqPrefs(appCtx).edit().putString("cached_share_base_url", resolved).apply()
                        notifyChanged()
                    }

                    override fun onCancelled(error: DatabaseError) {}
                })
        } catch (_: Throwable) {
        }
    }

    private fun saveLocalCache(appCtx: Context, list: List<PyqPdfDoc>) {
        try {
            val arr = JSONArray()
            for (d in list.take(250)) {
                arr.put(JSONObject().apply {
                    put("id", d.id)
                    put("kind", d.kind)
                    put("subject", d.subject)
                    put("year", d.year)
                    put("setCode", d.setCode)
                    put("title", d.title)
                    put("sizeBytes", d.sizeBytes)
                    put("storageType", d.storageType)
                    put("chunkCount", d.chunkCount)
                    put("pdfUrl", d.pdfUrl)
                    put("createdAtMs", d.createdAtMs)
                })
            }
            val p = pyqPrefs(appCtx)
            val mapObj = try { JSONObject(p.getString("title_map_json", "{}") ?: "{}") } catch (_: Throwable) { JSONObject() }
            for (d in list.take(250)) {
                if (d.id.isNotBlank() && d.title.isNotBlank()) mapObj.put(d.id, d.title)
            }
            p.edit()
                .putString("cached_pyq_pdf_docs", arr.toString())
                .putString("title_map_json", mapObj.toString())
                .apply()
        } catch (_: Throwable) {
        }
    }

    private fun loadLocalCache(appCtx: Context) {
        try {
            val raw = pyqPrefs(appCtx).getString("cached_pyq_pdf_docs", "[]") ?: "[]"
            val arr = JSONArray(raw)
            val out = mutableListOf<PyqPdfDoc>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val title = o.optString("title")
                if (id.isBlank() || title.isBlank()) continue
                out.add(
                    PyqPdfDoc(
                        id = id,
                        kind = o.optString("kind", "pyq"),
                        subject = o.optString("subject", "Physics"),
                        year = o.optString("year", "2026"),
                        setCode = o.optString("setCode", ""),
                        title = title,
                        sizeBytes = o.optLong("sizeBytes", 0L),
                        storageType = o.optString("storageType", "rtdb"),
                        chunkCount = o.optInt("chunkCount", 0),
                        pdfUrl = o.optString("pdfUrl", ""),
                        createdAtMs = o.optLong("createdAtMs", 0L)
                    )
                )
            }
            if (out.isNotEmpty() && docsList.isEmpty()) {
                docsList = out.sortedByDescending { it.createdAtMs }
            }
        } catch (_: Throwable) {
        }
    }

    // ================= ADMIN DIRECT PDF UPLOAD & LINK PUBLISH =================

    fun uploadPdfFromDevice(
        context: Context,
        pdfUri: Uri,
        kind: String, // "pyq" or "important"
        subjectOrCat: String,
        year: String,
        setCode: String,
        customTitle: String,
        onProgress: (Int, String) -> Unit,
        onResult: (Boolean, String) -> Unit
    ) {
        if (!NovaCloudHub.isCurrentUserAdmin()) {
            onResult(false, "Admin access required")
            return
        }
        val appCtx = context.applicationContext
        ioExecutor.execute {
            try {
                mainHandler.post { onProgress(3, "Reading PDF from phone...") }
                val (rawName, _) = inspectPickedPdf(appCtx, pdfUri)
                val baos = ByteArrayOutputStream()
                appCtx.contentResolver.openInputStream(pdfUri)?.use { input ->
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > MAX_DIRECT_PDF_BYTES) {
                            mainHandler.post {
                                onResult(false, "PDF is larger than 14 MB. Paste a Google Drive / GitHub PDF link below instead!")
                            }
                            return@execute
                        }
                        baos.write(buf, 0, n)
                    }
                } ?: run {
                    mainHandler.post { onResult(false, "Could not open selected PDF file") }
                    return@execute
                }

                val pdfBytes = baos.toByteArray()
                if (pdfBytes.size < 64) {
                    mainHandler.post { onResult(false, "Selected PDF file is empty or unreadable") }
                    return@execute
                }
                val headCheck = String(pdfBytes, 0, minOf(pdfBytes.size, 1024), Charsets.ISO_8859_1)
                if (!headCheck.contains("%PDF")) {
                    mainHandler.post { onResult(false, "Invalid PDF file — please pick a valid .pdf document") }
                    return@execute
                }

                val db = FirebaseDatabase.getInstance()
                val metaRef = db.getReference("pyq_pdfs").push()
                val docId = metaRef.key ?: ("pdf_" + System.currentTimeMillis())
                val blobRef = db.getReference("pyq_pdf_blobs").child(docId)

                val totalChunks = (pdfBytes.size + CHUNK_RAW_BYTES - 1) / CHUNK_RAW_BYTES
                var failedMsg: String? = null

                for (i in 0 until totalChunks) {
                    val start = i * CHUNK_RAW_BYTES
                    val len = minOf(CHUNK_RAW_BYTES, pdfBytes.size - start)
                    val encoded = Base64.encodeToString(pdfBytes, start, len, Base64.NO_WRAP)

                    val pct = (((i.toFloat() / totalChunks.toFloat()) * 90f).toInt() + 5).coerceIn(5, 95)
                    mainHandler.post { onProgress(pct, "Uploading ${i + 1} / $totalChunks (${pct}%)...") }

                    val latch = CountDownLatch(1)
                    var chunkErr: String? = null
                    blobRef.child("c_$i").setValue(encoded)
                        .addOnSuccessListener { latch.countDown() }
                        .addOnFailureListener { e ->
                            chunkErr = e.message ?: "Upload error"
                            latch.countDown()
                        }
                    val doneInTime = latch.await(45, TimeUnit.SECONDS)
                    if (!doneInTime) {
                        failedMsg = "Upload timed out on chunk ${i + 1}/$totalChunks — check internet"
                        break
                    }
                    if (chunkErr != null) {
                        failedMsg = "Firebase upload failed: $chunkErr"
                        break
                    }
                }

                if (failedMsg != null) {
                    try {
                        blobRef.removeValue()
                    } catch (_: Throwable) {
                    }
                    mainHandler.post { onResult(false, failedMsg!!) }
                    return@execute
                }

                mainHandler.post { onProgress(97, "Publishing live to all users...") }

                val isImp = kind == "important"
                val canonicalSub = if (isImp) normalizeCategoryKey(subjectOrCat, customTitle) else normalizeSubjectKey(subjectOrCat, customTitle)
                val cleanYear = year.trim().ifBlank { "2026" }
                val cleanSet = setCode.trim()
                val cleanFileName = rawName.removeSuffix(".pdf").removeSuffix(".PDF").replace("_", " ").trim()
                val finalTitle = customTitle.trim().ifBlank {
                    if (isImp) {
                        cleanFileName.ifBlank { "$canonicalSub Notes" }
                    } else {
                        buildString {
                            append("UP Board $canonicalSub $cleanYear")
                            if (cleanSet.isNotBlank()) append(" • Set $cleanSet")
                        }
                    }
                }

                val metaPayload = hashMapOf<String, Any>(
                    "kind" to (if (isImp) "important" else "pyq"),
                    "subject" to canonicalSub,
                    "year" to cleanYear,
                    "setCode" to cleanSet,
                    "title" to finalTitle,
                    "sizeBytes" to pdfBytes.size.toLong(),
                    "storageType" to "rtdb",
                    "chunkCount" to totalChunks,
                    "pdfUrl" to "",
                    "createdAtMs" to System.currentTimeMillis()
                )

                val metaLatch = CountDownLatch(1)
                var metaErr: String? = null
                metaRef.setValue(metaPayload)
                    .addOnSuccessListener { metaLatch.countDown() }
                    .addOnFailureListener { e ->
                        metaErr = e.message ?: "Metadata save failed"
                        metaLatch.countDown()
                    }
                val metaOk = metaLatch.await(30, TimeUnit.SECONDS)
                if (!metaOk || metaErr != null) {
                    try {
                        blobRef.removeValue()
                    } catch (_: Throwable) {
                    }
                    mainHandler.post { onResult(false, metaErr ?: "Publish timed out") }
                    return@execute
                }

                // Cache locally on Admin's phone too for instant preview & save clean title mapping
                saveTitleMapping(appCtx, docId, finalTitle)
                try {
                    val localFile = getLocalCachedPdfFile(appCtx, docId)
                    FileOutputStream(localFile).use { it.write(pdfBytes) }
                } catch (_: Throwable) {
                }

                mainHandler.post {
                    onProgress(100, "Published live!")
                    onResult(true, "Published '$finalTitle' (${formatSize(pdfBytes.size.toLong())}) live for all users!")
                }
            } catch (t: Throwable) {
                mainHandler.post { onResult(false, "Upload error: ${t.message}") }
            }
        }
    }

    fun publishPdfFromUrl(
        kind: String,
        subjectOrCat: String,
        year: String,
        setCode: String,
        customTitle: String,
        rawUrl: String,
        onResult: (Boolean, String) -> Unit
    ) {
        if (!NovaCloudHub.isCurrentUserAdmin()) {
            onResult(false, "Admin access required")
            return
        }
        val normalized = normalizeDirectPdfUrl(rawUrl)
        if (!normalized.startsWith("http://") && !normalized.startsWith("https://")) {
            onResult(false, "Enter a valid https:// PDF or Google Drive link")
            return
        }
        val isImp = kind == "important"
        val canonicalSub = if (isImp) normalizeCategoryKey(subjectOrCat, customTitle) else normalizeSubjectKey(subjectOrCat, customTitle)
        val cleanYear = year.trim().ifBlank { "2026" }
        val cleanSet = setCode.trim()
        val finalTitle = customTitle.trim().ifBlank {
            if (isImp) "$canonicalSub Important PDF"
            else buildString {
                append("UP Board $canonicalSub $cleanYear")
                if (cleanSet.isNotBlank()) append(" • Set $cleanSet")
            }
        }
        try {
            val metaRef = FirebaseDatabase.getInstance().getReference("pyq_pdfs").push()
            val metaPayload = hashMapOf<String, Any>(
                "kind" to (if (isImp) "important" else "pyq"),
                "subject" to canonicalSub,
                "year" to cleanYear,
                "setCode" to cleanSet,
                "title" to finalTitle,
                "sizeBytes" to 0L,
                "storageType" to "url",
                "chunkCount" to 0,
                "pdfUrl" to normalized,
                "createdAtMs" to System.currentTimeMillis()
            )
            metaRef.setValue(metaPayload)
                .addOnSuccessListener { onResult(true, "Published '$finalTitle' live for all users!") }
                .addOnFailureListener { e -> onResult(false, "Publish failed: ${e.message}") }
        } catch (t: Throwable) {
            onResult(false, "Error: ${t.message}")
        }
    }

    fun deletePyqPdf(context: Context, docId: String, onDone: (Boolean, String) -> Unit) {
        if (!NovaCloudHub.isCurrentUserAdmin()) {
            onDone(false, "Admin access required")
            return
        }
        try {
            val db = FirebaseDatabase.getInstance()
            db.getReference("pyq_pdf_blobs").child(docId).removeValue()
            db.getReference("pyq_pdfs").child(docId).removeValue()
                .addOnSuccessListener {
                    try {
                        getLocalCachedPdfFile(context, docId).delete()
                    } catch (_: Throwable) {
                    }
                    onDone(true, "PDF deleted from cloud")
                }
                .addOnFailureListener { e -> onDone(false, "Delete failed: ${e.message}") }
        } catch (t: Throwable) {
            onDone(false, "Error: ${t.message}")
        }
    }

    // ================= PYQ PDF SHARE LINK & DIRECT DEEP-LINK OPENER =================

    fun buildShareUrl(doc: PyqPdfDoc): String {
        val base = normalizeBaseShareUrl(activeShareBaseUrl)
        return "${base}?p=${Uri.encode(doc.id)}"
    }

    fun sharePyqDoc(activity: Activity, doc: PyqPdfDoc) {
        try {
            val link = buildShareUrl(doc)
            val meta = buildString {
                append(doc.subject)
                if (doc.kind == "pyq" && doc.year.isNotBlank()) append(" • ${doc.year}")
                if (doc.setCode.isNotBlank()) append(" • Set ${doc.setCode}")
            }
            val shareText = buildString {
                append("📄 ").append(doc.title).append("\n")
                if (meta.isNotBlank()) append("📚 ").append(meta).append("\n\n")
                append("Open directly in NovaPulse App (or download NovaPulse APK from this link):\n")
                append(link)
            }
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, doc.title)
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            activity.startActivity(Intent.createChooser(sendIntent, "Share PYQ PDF Link"))
        } catch (t: Throwable) {
            Toast.makeText(activity, "Could not open share menu: ${t.message}", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Parses any NovaPulse PYQ share link:
     * - https://darkeio6307.github.io/StudyPulse/?pyq=<id>&title=...
     * - novapulse://pyq/<id>?title=...
     * - https://novapulse.app/pyq/<id>?title=...
     * Returns Pair(docId, titleHint) or null if not a PYQ link.
     */
    fun extractPyqIdFromUri(uri: Uri?): Pair<String, String>? {
        if (uri == null) return null
        val scheme = uri.scheme?.lowercase(Locale.ENGLISH) ?: ""
        val host = uri.host?.lowercase(Locale.ENGLISH) ?: ""
        val path = uri.path ?: ""
        val titleHint = uri.getQueryParameter("title")?.trim().orEmpty()

        val qShort = uri.getQueryParameter("p")?.trim().orEmpty()
        if (qShort.isNotBlank()) {
            return qShort to titleHint
        }
        val qPyq = uri.getQueryParameter("pyq")?.trim().orEmpty()
        if (qPyq.isNotBlank()) {
            return qPyq to titleHint
        }

        if (scheme == "novapulse" && host == "pyq") {
            val seg = path.trim('/').substringBefore('/').trim()
            if (seg.isNotBlank()) return seg to titleHint
        }

        if (host == "novapulse.app" && path.startsWith("/pyq/")) {
            val seg = path.removePrefix("/pyq/").trim('/').substringBefore('/').trim()
            if (seg.isNotBlank()) return seg to titleHint
        }

        return null
    }

    private fun parseDocSnapshot(child: DataSnapshot): PyqPdfDoc? {
        val id = child.key ?: return null
        val title = child.child("title").getValue(String::class.java)?.trim() ?: return null
        if (title.isEmpty()) return null
        val kind = child.child("kind").getValue(String::class.java)?.trim()?.lowercase(Locale.ENGLISH) ?: "pyq"
        val rawSub = child.child("subject").getValue(String::class.java)?.trim() ?: "Physics"
        val year = child.child("year").getValue(String::class.java)?.trim()?.ifBlank { "2026" } ?: "2026"
        val setCode = child.child("setCode").getValue(String::class.java)?.trim() ?: ""
        val sizeBytes = child.child("sizeBytes").getValue(Long::class.java) ?: 0L
        val storageType = child.child("storageType").getValue(String::class.java)?.trim() ?: "rtdb"
        val chunkCount = (child.child("chunkCount").getValue(Long::class.java) ?: 0L).toInt()
        val pdfUrl = child.child("pdfUrl").getValue(String::class.java)?.trim() ?: ""
        val createdAtMs = child.child("createdAtMs").getValue(Long::class.java) ?: 0L
        val subject = if (kind == "important") normalizeCategoryKey(rawSub, title) else normalizeSubjectKey(rawSub, title)
        return PyqPdfDoc(
            id = id,
            kind = if (kind == "important") "important" else "pyq",
            subject = subject,
            year = year,
            setCode = setCode,
            title = title,
            sizeBytes = sizeBytes,
            storageType = storageType,
            chunkCount = chunkCount,
            pdfUrl = pdfUrl,
            createdAtMs = createdAtMs
        )
    }

    /**
     * Opens a shared PYQ/Important PDF directly by its docId:
     * 1) Instant open if already cached offline on device
     * 2) Instant download + open via PYQ tab progress overlay if present in docsList
     * 3) Live Firebase single-doc fetch on cold-start so shared links ALWAYS land on the exact PDF!
     */
    fun openSharedPdfById(activity: Activity, rawDocId: String, titleHint: String = "") {
        val docId = rawDocId.trim()
        if (docId.isEmpty()) return

        val openResolvedDoc: (PyqPdfDoc) -> Unit = { doc ->
            val uiOpener = activeOpenDocFn
            if (uiOpener != null) {
                uiOpener.invoke(doc)
            } else {
                val cached = getLocalCachedPdfFile(activity, doc.id)
                if (cached.exists() && cached.length() > 256L) {
                    saveTitleMapping(activity, doc.id, doc.title)
                    val i = Intent(activity, PdfReaderActivity::class.java).apply {
                        putExtra(PdfReaderActivity.EXTRA_PDF_URI, Uri.fromFile(cached).toString())
                        putExtra(PdfReaderActivity.EXTRA_PDF_TITLE, doc.title)
                    }
                    activity.startActivity(i)
                } else {
                    Toast.makeText(activity, "Downloading ${doc.title}...", Toast.LENGTH_SHORT).show()
                    downloadPdfToLocalCache(
                        context = activity,
                        doc = doc,
                        cancelled = AtomicBoolean(false),
                        onProgress = { _, _ -> },
                        onDone = { file, err ->
                            if (file != null && !activity.isFinishing && !activity.isDestroyed) {
                                saveTitleMapping(activity, doc.id, doc.title)
                                val i = Intent(activity, PdfReaderActivity::class.java).apply {
                                    putExtra(PdfReaderActivity.EXTRA_PDF_URI, Uri.fromFile(file).toString())
                                    putExtra(PdfReaderActivity.EXTRA_PDF_TITLE, doc.title)
                                }
                                activity.startActivity(i)
                            } else if (err != null) {
                                Toast.makeText(activity, err, Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                }
            }
        }

        // Fast path 1: Already synced in memory
        val existing = docsList.firstOrNull { it.id == docId }
        if (existing != null) {
            openResolvedDoc(existing)
            return
        }

        // Fast path 2: Already downloaded offline on phone storage
        val localFile = getLocalCachedPdfFile(activity, docId)
        if (localFile.exists() && localFile.length() > 256L) {
            val resolvedTitle = titleHint.ifBlank { resolveDisplayTitleForUri(activity, Uri.fromFile(localFile).toString(), "Shared PYQ PDF") }
            saveTitleMapping(activity, docId, resolvedTitle)
            try {
                val i = Intent(activity, PdfReaderActivity::class.java).apply {
                    putExtra(PdfReaderActivity.EXTRA_PDF_URI, Uri.fromFile(localFile).toString())
                    putExtra(PdfReaderActivity.EXTRA_PDF_TITLE, resolvedTitle)
                }
                activity.startActivity(i)
                return
            } catch (_: Throwable) {
            }
        }

        // Cold-start path 3: Fetch exact document metadata straight from Firebase RTDB
        val waitLabel = if (titleHint.isNotBlank()) "Opening $titleHint..." else "Opening shared PDF..."
        Toast.makeText(activity, waitLabel, Toast.LENGTH_SHORT).show()
        try {
            FirebaseDatabase.getInstance().getReference("pyq_pdfs").child(docId).get()
                .addOnSuccessListener { snap ->
                    if (activity.isFinishing || activity.isDestroyed) return@addOnSuccessListener
                    val fetched = parseDocSnapshot(snap)
                    if (fetched != null) {
                        openResolvedDoc(fetched)
                    } else {
                        Toast.makeText(activity, "This shared PDF was removed or not found.", Toast.LENGTH_LONG).show()
                    }
                }
                .addOnFailureListener { e ->
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        Toast.makeText(activity, "Could not load shared PDF: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
        } catch (t: Throwable) {
            Toast.makeText(activity, "Could not open shared PDF: ${t.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // ================= DOWNLOAD & OPEN IN NATIVE PDF READER + SAVE TO DOWNLOADS =================

    private fun downloadPdfToLocalCache(
        context: Context,
        doc: PyqPdfDoc,
        cancelled: AtomicBoolean,
        onProgress: (Int, String) -> Unit,
        onDone: (File?, String?) -> Unit
    ) {
        val appCtx = context.applicationContext
        val targetFile = getLocalCachedPdfFile(appCtx, doc.id)
        if (targetFile.exists() && targetFile.length() > 256L) {
            mainHandler.post { onDone(targetFile, null) }
            return
        }

        ioExecutor.execute {
            val tmpFile = File(targetFile.parentFile, "${doc.id}.tmp")
            try {
                if (tmpFile.exists()) tmpFile.delete()

                if (doc.storageType == "rtdb" && doc.chunkCount > 0) {
                    val blobRef = FirebaseDatabase.getInstance().getReference("pyq_pdf_blobs").child(doc.id)
                    FileOutputStream(tmpFile).use { fos ->
                        for (i in 0 until doc.chunkCount) {
                            if (cancelled.get()) {
                                tmpFile.delete()
                                mainHandler.post { onDone(null, "Cancelled") }
                                return@execute
                            }
                            val pct = (((i.toFloat() / doc.chunkCount.toFloat()) * 92f).toInt() + 4).coerceIn(4, 96)
                            mainHandler.post { onProgress(pct, "Downloading ${i + 1} / ${doc.chunkCount} (${pct}%)...") }

                            val latch = CountDownLatch(1)
                            var b64Data: String? = null
                            var errStr: String? = null
                            blobRef.child("c_$i").addListenerForSingleValueEvent(object : ValueEventListener {
                                override fun onDataChange(snapshot: DataSnapshot) {
                                    b64Data = snapshot.getValue(String::class.java)
                                    latch.countDown()
                                }
                                override fun onCancelled(error: DatabaseError) {
                                    errStr = error.message
                                    latch.countDown()
                                }
                            })
                            val ok = latch.await(45, TimeUnit.SECONDS)
                            if (!ok || errStr != null || b64Data.isNullOrBlank()) {
                                tmpFile.delete()
                                mainHandler.post { onDone(null, errStr ?: "Download interrupted — check internet") }
                                return@execute
                            }
                            val rawChunk = Base64.decode(b64Data, Base64.NO_WRAP)
                            fos.write(rawChunk)
                        }
                        fos.flush()
                    }
                } else if (doc.pdfUrl.isNotBlank()) {
                    mainHandler.post { onProgress(10, "Connecting to PDF server...") }
                    var currentUrl = normalizeDirectPdfUrl(doc.pdfUrl)
                    var conn: HttpURLConnection? = null
                    var redirects = 0
                    while (redirects < 6) {
                        val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                            instanceFollowRedirects = false
                            connectTimeout = 20_000
                            readTimeout = 30_000
                            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
                        }
                        val code = c.responseCode
                        if (code in 301..308) {
                            val loc = c.getHeaderField("Location")
                            c.disconnect()
                            if (loc.isNullOrBlank()) break
                            currentUrl = URL(URL(currentUrl), loc).toString()
                            redirects++
                            continue
                        }
                        conn = c
                        break
                    }
                    if (conn == null || conn.responseCode !in 200..299) {
                        conn?.disconnect()
                        mainHandler.post { onDone(null, "PDF link unreachable (HTTP ${conn?.responseCode ?: 0})") }
                        return@execute
                    }
                    val totalLen = conn.contentLengthLong
                    conn.inputStream.use { inp ->
                        FileOutputStream(tmpFile).use { fos ->
                            val buf = ByteArray(16 * 1024)
                            var readSum = 0L
                            while (true) {
                                if (cancelled.get()) {
                                    conn.disconnect()
                                    tmpFile.delete()
                                    mainHandler.post { onDone(null, "Cancelled") }
                                    return@execute
                                }
                                val n = inp.read(buf)
                                if (n <= 0) break
                                fos.write(buf, 0, n)
                                readSum += n
                                val pct = if (totalLen > 0L) ((readSum * 100L) / totalLen).toInt().coerceIn(5, 98) else 50
                                mainHandler.post { onProgress(pct, "Downloading ${formatSize(readSum)}...") }
                            }
                            fos.flush()
                        }
                    }
                    conn.disconnect()
                } else {
                    mainHandler.post { onDone(null, "PDF source missing") }
                    return@execute
                }

                // Validate PDF header
                val headBuf = ByteArray(minOf(tmpFile.length().toInt(), 1024).coerceAtLeast(1))
                tmpFile.inputStream().use { it.read(headBuf) }
                if (!String(headBuf, Charsets.ISO_8859_1).contains("%PDF")) {
                    tmpFile.delete()
                    mainHandler.post {
                        onDone(null, "Downloaded file is not a valid PDF (if using Google Drive, set sharing to 'Anyone with link')")
                    }
                    return@execute
                }

                if (targetFile.exists()) targetFile.delete()
                tmpFile.renameTo(targetFile)
                mainHandler.post {
                    onProgress(100, "Opening PDF...")
                    onDone(targetFile, null)
                }
            } catch (t: Throwable) {
                try {
                    tmpFile.delete()
                } catch (_: Throwable) {
                }
                mainHandler.post { onDone(null, "Download error: ${t.message}") }
            }
        }
    }

    private fun saveCachedPdfToPublicDownloads(context: Context, cachedFile: File, doc: PyqPdfDoc): Pair<Boolean, String> {
        val safeName = doc.title.replace(Regex("""[^A-Za-z0-9\u0900-\u097F _().-]"""), "").trim()
            .ifBlank { "NovaPulse_PYQ_${doc.year}" } + ".pdf"
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/NovaPulse_PYQ")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return false to "Could not create file in Downloads"
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    cachedFile.inputStream().use { inp -> inp.copyTo(out) }
                }
                true to "Saved to Downloads/NovaPulse_PYQ/$safeName"
            } else {
                val dlDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "NovaPulse_PYQ")
                if (!dlDir.exists()) dlDir.mkdirs()
                val outFile = File(dlDir, safeName)
                cachedFile.copyTo(outFile, overwrite = true)
                true to "Saved to Downloads/NovaPulse_PYQ/$safeName"
            }
        } catch (t: Throwable) {
            false to "Save failed: ${t.message}"
        }
    }

    // ================= CRISP VECTOR ICONS =================

    private class PyqGlyphDrawable(
        private val kind: String,
        private val tintColor: Int,
        private val stroke24: Float = 2.0f
    ) : Drawable() {
        private val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = tintColor
            this.style = Paint.Style.STROKE
            this.strokeCap = Paint.Cap.ROUND
            this.strokeJoin = Paint.Join.ROUND
            this.strokeWidth = stroke24
        }
        private val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = tintColor
            this.style = Paint.Style.FILL
        }
        private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = tintColor
            this.textAlign = Paint.Align.CENTER
            this.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            this.textSize = 14.5f
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val side = minOf(b.width(), b.height()).toFloat()
            val sc = side / 24f
            canvas.save()
            canvas.translate(b.left + (b.width() - side) / 2f, b.top + (b.height() - side) / 2f)
            canvas.scale(sc, sc)
            when (kind) {
                "paper" -> {
                    val doc = Path().apply {
                        moveTo(6f, 3.2f)
                        lineTo(14.8f, 3.2f)
                        lineTo(18.8f, 7.2f)
                        lineTo(18.8f, 20.8f)
                        lineTo(6f, 20.8f)
                        close()
                    }
                    canvas.drawPath(doc, sp)
                    canvas.drawLine(9f, 11.2f, 15.6f, 11.2f, sp)
                    canvas.drawLine(9f, 15.2f, 14f, 15.2f, sp)
                }
                "calendar" -> {
                    canvas.drawRoundRect(RectF(4f, 5.5f, 20f, 19.5f), 2.5f, 2.5f, sp)
                    canvas.drawLine(4f, 10f, 20f, 10f, sp)
                    canvas.drawLine(8.5f, 3.5f, 8.5f, 7f, sp)
                    canvas.drawLine(15.5f, 3.5f, 15.5f, 7f, sp)
                }
                "spark" -> {
                    val p = Path().apply {
                        moveTo(12f, 3f)
                        lineTo(14.1f, 9.9f)
                        lineTo(21f, 12f)
                        lineTo(14.1f, 14.1f)
                        lineTo(12f, 21f)
                        lineTo(9.9f, 14.1f)
                        lineTo(3f, 12f)
                        lineTo(9.9f, 9.9f)
                        close()
                    }
                    canvas.drawPath(p, fp)
                }
                "atom" -> {
                    canvas.drawCircle(12f, 12f, 2.2f, fp)
                    canvas.save()
                    canvas.rotate(35f, 12f, 12f)
                    canvas.drawOval(RectF(3.2f, 8.2f, 20.8f, 15.8f), sp)
                    canvas.rotate(60f, 12f, 12f)
                    canvas.drawOval(RectF(3.2f, 8.2f, 20.8f, 15.8f), sp)
                    canvas.rotate(60f, 12f, 12f)
                    canvas.drawOval(RectF(3.2f, 8.2f, 20.8f, 15.8f), sp)
                    canvas.restore()
                }
                "flask" -> {
                    val p = Path().apply {
                        moveTo(9.2f, 3.5f)
                        lineTo(14.8f, 3.5f)
                        moveTo(10.2f, 3.5f)
                        lineTo(10.2f, 9.4f)
                        lineTo(5.2f, 18.6f)
                        cubicTo(4.7f, 19.6f, 5.4f, 20.5f, 6.5f, 20.5f)
                        lineTo(17.5f, 20.5f)
                        cubicTo(18.6f, 20.5f, 19.3f, 19.6f, 18.8f, 18.6f)
                        lineTo(13.8f, 9.4f)
                        lineTo(13.8f, 3.5f)
                    }
                    canvas.drawPath(p, sp)
                    canvas.drawLine(7.8f, 15.4f, 16.2f, 15.4f, sp)
                }
                "pi" -> canvas.drawText("π", 12f, 16.5f, tp)
                "hindi" -> {
                    tp.textSize = 14f
                    canvas.drawText("अ", 12f, 16.8f, tp)
                }
                "english" -> {
                    tp.textSize = 12.2f
                    canvas.drawText("Aa", 12f, 16.2f, tp)
                }
                "download" -> {
                    canvas.drawLine(12f, 4.2f, 12f, 14.8f, sp)
                    val a = Path().apply {
                        moveTo(8.2f, 11.4f)
                        lineTo(12f, 15.2f)
                        lineTo(15.8f, 11.4f)
                    }
                    canvas.drawPath(a, sp)
                    val t = Path().apply {
                        moveTo(5.2f, 17.6f)
                        lineTo(5.2f, 19.4f)
                        lineTo(18.8f, 19.4f)
                        lineTo(18.8f, 17.6f)
                    }
                    canvas.drawPath(t, sp)
                }
                "share" -> {
                    canvas.drawLine(8.2f, 10.9f, 15.6f, 6.7f, sp)
                    canvas.drawLine(8.2f, 13.1f, 15.6f, 17.3f, sp)
                    canvas.drawCircle(17.5f, 5.6f, 2.5f, fp)
                    canvas.drawCircle(6.3f, 12f, 2.5f, fp)
                    canvas.drawCircle(17.5f, 18.4f, 2.5f, fp)
                }
                "back" -> {
                    val p = Path().apply {
                        moveTo(14.8f, 6.5f)
                        lineTo(8.8f, 12f)
                        lineTo(14.8f, 17.5f)
                    }
                    canvas.drawPath(p, sp)
                }
                "chevron_right" -> {
                    val p = Path().apply {
                        moveTo(9.2f, 6.5f)
                        lineTo(15.2f, 12f)
                        lineTo(9.2f, 17.5f)
                    }
                    canvas.drawPath(p, sp)
                }
            }
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {
            sp.alpha = alpha
            fp.alpha = alpha
            tp.alpha = alpha
        }

        override fun setColorFilter(cf: ColorFilter?) {
            sp.colorFilter = cf
            fp.colorFilter = cf
            tp.colorFilter = cf
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private fun subjectIconKind(subject: String, titleFallback: String = ""): String {
        return when (normalizeSubjectKey(subject, titleFallback)) {
            "Physics" -> "atom"
            "Chemistry" -> "flask"
            "Maths" -> "pi"
            "Hindi" -> "hindi"
            "English" -> "english"
            else -> "paper"
        }
    }

    private fun subjectAccentHex(subject: String, titleFallback: String = ""): String {
        return when (normalizeSubjectKey(subject, titleFallback)) {
            "Physics" -> "#38BDF8"
            "Chemistry" -> "#34D399"
            "Maths" -> "#60A5FA"
            "Hindi" -> "#FB923C"
            "English" -> "#C084FC"
            else -> "#7DD3FC"
        }
    }

    // ================= PYQ + IMPORTANT PDF TAB UI & DOWNLOAD PROGRESS OVERLAY =================

    @SuppressLint("ClickableViewAccessibility")
    fun buildPyqTabAndReader(
        activity: Activity,
        rootFrame: FrameLayout,
        insertReaderBefore: View,
        makeBackBtn: (() -> Unit) -> View
    ): Triple<ScrollView, FrameLayout, () -> Unit> {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        fun applySpring(target: View) {
            target.setOnTouchListener { v, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        v.animate().scaleX(0.975f).scaleY(0.975f).alpha(0.90f).setDuration(75L)
                            .setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(140L)
                            .setInterpolator(DecelerateInterpolator()).start()
                    }
                }
                false
            }
        }

        // ---- 1. MAIN PYQ + IMPORTANT SCROLL TAB ----
        val scroll = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            isSmoothScrollingEnabled = true
            overScrollMode = View.OVER_SCROLL_NEVER
            visibility = View.GONE
        }

        val inner = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(14), dp(12), dp(14), dp(96))
        }

        var activeSubTab = 0 // 0 = PYQ PDFs, 1 = Important PDFs
        var selectedSubject = "All"
        var selectedCategory = "All"
        var selectedYearFolder: String? = null

        val switcherRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#CC08152B"))
                setStroke(dp(1), Color.parseColor("#3838BDF8"))
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val btnSubPyq = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val ivSubPyq = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(7) }
        }
        val tvSubPyq = TextView(activity).apply {
            text = "PYQ PDFs"
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
        }
        btnSubPyq.addView(ivSubPyq)
        btnSubPyq.addView(tvSubPyq)

        val btnSubImp = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val ivSubImp = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(7) }
        }
        val tvSubImp = TextView(activity).apply {
            text = "Important PDFs"
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
        }
        btnSubImp.addView(ivSubImp)
        btnSubImp.addView(tvSubImp)

        switcherRow.addView(btnSubPyq)
        switcherRow.addView(btnSubImp)
        inner.addView(switcherRow)

        val chipScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val chipRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        chipScroll.addView(chipRow)
        inner.addView(chipScroll)

        val contentList = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        inner.addView(contentList)
        scroll.addView(inner)

        // ---- 2. SLEEK DOWNLOAD PROGRESS OVERLAY (OPENS NATIVE PdfReaderActivity ONCE CACHED) ----
        val dlOverlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#B8020612"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        val dlCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#F50C2040"), Color.parseColor("#F5061022"))
            ).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.parseColor("#7738BDF8"))
            }
            setPadding(dp(22), dp(22), dp(22), dp(20))
            layoutParams = FrameLayout.LayoutParams(dp(296), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        }
        val tvDlTitle = TextView(activity).apply {
            text = "Downloading PDF..."
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        val tvDlSub = TextView(activity).apply {
            text = "Preparing offline copy..."
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 11.5f
            gravity = Gravity.CENTER
            setPadding(0, dp(5), 0, dp(14))
        }
        val pbDl = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 10
            progressTintList = ColorStateList.valueOf(Color.parseColor("#38BDF8"))
            progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#2A94A3B8"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(8))
        }
        val btnCancelDl = TextView(activity).apply {
            text = "Cancel"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#2294A3B8"))
            }
            setPadding(dp(20), dp(8), dp(20), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) }
        }
        dlCard.addView(tvDlTitle)
        dlCard.addView(tvDlSub)
        dlCard.addView(pbDl)
        dlCard.addView(btnCancelDl)
        dlOverlay.addView(dlCard)

        var activeCancelFlag: AtomicBoolean? = null
        val closeDlOverlay: () -> Unit = {
            activeCancelFlag?.set(true)
            activeCancelFlag = null
            dlOverlay.visibility = View.GONE
        }
        btnCancelDl.setOnClickListener { closeDlOverlay() }
        dlOverlay.tag = closeDlOverlay

        val insertIdx = rootFrame.indexOfChild(insertReaderBefore).coerceAtLeast(0)
        rootFrame.addView(dlOverlay, insertIdx)

        lateinit var renderContent: () -> Unit

        fun launchNativePdfReader(file: File, doc: PyqPdfDoc) {
            saveTitleMapping(activity, doc.id, doc.title)
            try {
                val i = Intent(activity, PdfReaderActivity::class.java).apply {
                    putExtra(PdfReaderActivity.EXTRA_PDF_URI, Uri.fromFile(file).toString())
                    putExtra(PdfReaderActivity.EXTRA_PDF_TITLE, doc.title)
                }
                activity.startActivity(i)
            } catch (t: Throwable) {
                Toast.makeText(activity, "Could not open PDF Reader: ${t.message}", Toast.LENGTH_SHORT).show()
            }
        }

        fun openOrDownloadPdf(doc: PyqPdfDoc, saveToDownloadsToo: Boolean = false) {
            val cached = getLocalCachedPdfFile(activity, doc.id)
            if (cached.exists() && cached.length() > 256L) {
                if (saveToDownloadsToo) {
                    val (_, msg) = saveCachedPdfToPublicDownloads(activity, cached, doc)
                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                } else {
                    launchNativePdfReader(cached, doc)
                }
                return
            }

            val cancelFlag = AtomicBoolean(false)
            activeCancelFlag = cancelFlag
            tvDlTitle.text = doc.title
            tvDlSub.text = "Connecting..."
            pbDl.progress = 5
            dlOverlay.visibility = View.VISIBLE

            downloadPdfToLocalCache(
                context = activity,
                doc = doc,
                cancelled = cancelFlag,
                onProgress = { pct, status ->
                    if (!cancelFlag.get()) {
                        pbDl.progress = pct
                        tvDlSub.text = status
                    }
                },
                onDone = { file, err ->
                    dlOverlay.visibility = View.GONE
                    activeCancelFlag = null
                    if (file != null) {
                        renderContent()
                        if (saveToDownloadsToo) {
                            val (_, msg) = saveCachedPdfToPublicDownloads(activity, file, doc)
                            Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                        } else {
                            launchNativePdfReader(file, doc)
                        }
                    } else if (err != null && err != "Cancelled") {
                        Toast.makeText(activity, err, Toast.LENGTH_LONG).show()
                    }
                }
            )
        }

        // Register live opener so shared PYQ deep-links open straight into this progress overlay & PDF Reader!
        activeOpenDocFn = { targetDoc -> openOrDownloadPdf(targetDoc, saveToDownloadsToo = false) }

        // Hardware Back inside a Year folder returns cleanly to Years list
        val handleYearFolderBack: () -> Boolean = {
            if (activeSubTab == 0 && selectedYearFolder != null) {
                selectedYearFolder = null
                renderContent()
                true
            } else {
                false
            }
        }
        scroll.tag = handleYearFolderBack

        fun renderChips() {
            chipRow.removeAllViews()
            val list = if (activeSubTab == 0) PYQ_SUBJECTS else IMPORTANT_CATEGORIES
            val activeKey = if (activeSubTab == 0) selectedSubject else selectedCategory
            for (item in list) {
                val isSel = item == activeKey
                val accent = if (item == "All") "#38BDF8" else subjectAccentHex(item)
                val chip = TextView(activity).apply {
                    text = item
                    textSize = 11.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(if (isSel) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        if (isSel) {
                            setColor(Color.parseColor(accent))
                        } else {
                            setColor(Color.parseColor("#B808152B"))
                            setStroke(dp(1), Color.parseColor("#3338BDF8"))
                        }
                    }
                    setPadding(dp(13), dp(6), dp(13), dp(6))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(7) }
                    setOnClickListener {
                        if (activeSubTab == 0) {
                            selectedSubject = item
                            selectedYearFolder = null
                        } else {
                            selectedCategory = item
                        }
                        renderChips()
                        renderContent()
                    }
                }
                chipRow.addView(chip)
            }
        }

        fun updateSwitcherStyles() {
            val isPyq = activeSubTab == 0
            btnSubPyq.background = if (isPyq) {
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
                ).apply { cornerRadius = dp(13).toFloat() }
            } else null
            tvSubPyq.setTextColor(if (isPyq) Color.WHITE else Color.parseColor("#94A3B8"))
            ivSubPyq.setImageDrawable(PyqGlyphDrawable("paper", if (isPyq) Color.WHITE else Color.parseColor("#94A3B8")))

            btnSubImp.background = if (!isPyq) {
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#6366F1"))
                ).apply { cornerRadius = dp(13).toFloat() }
            } else null
            tvSubImp.setTextColor(if (!isPyq) Color.WHITE else Color.parseColor("#94A3B8"))
            ivSubImp.setImageDrawable(PyqGlyphDrawable("spark", if (!isPyq) Color.WHITE else Color.parseColor("#94A3B8")))
        }

        fun buildEmptyCard(title: String, subtitle: String): LinearLayout {
            return LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(20).toFloat()
                    setColor(Color.parseColor("#CC08152B"))
                    setStroke(dp(1), Color.parseColor("#3838BDF8"))
                }
                setPadding(dp(22), dp(32), dp(22), dp(32))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(14) }

                addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { bottomMargin = dp(12) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#2238BDF8"))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                        setImageDrawable(PyqGlyphDrawable(if (activeSubTab == 0) "paper" else "spark", Color.parseColor("#38BDF8")))
                    })
                })
                addView(TextView(activity).apply {
                    text = title
                    setTextColor(Color.WHITE)
                    textSize = 16f
                    setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER
                })
                addView(TextView(activity).apply {
                    text = subtitle
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 12f
                    gravity = Gravity.CENTER
                    setPadding(0, dp(5), 0, 0)
                    setLineSpacing(dp(2).toFloat(), 1.08f)
                })
            }
        }

        fun addPdfDocRow(doc: PyqPdfDoc) {
            val accentHex = subjectAccentHex(doc.subject, doc.title)
            val accentInt = Color.parseColor(accentHex)
            val iconKind = subjectIconKind(doc.subject, doc.title)
            val isNew = (System.currentTimeMillis() - doc.createdAtMs) < (72L * 3600_000L)
            val cachedFile = getLocalCachedPdfFile(activity, doc.id)
            val isOffline = cachedFile.exists() && cachedFile.length() > 256L
            val timerTxt = if (isOffline) getSavedPdfReaderTimerText(activity, cachedFile) else null

            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor("#CC0A182E"))
                    setStroke(dp(1), Color.argb(68, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)))
                }
                setPadding(dp(11), dp(11), dp(10), dp(11))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
                setOnClickListener { openOrDownloadPdf(doc, saveToDownloadsToo = false) }
            }
            applySpring(row)

            val iconBox = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) }
                background = GradientDrawable().apply {
                    cornerRadius = dp(13).toFloat()
                    setColor(Color.argb(34, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)))
                    setStroke(dp(1), Color.argb(110, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)))
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                    setImageDrawable(PyqGlyphDrawable(iconKind, accentInt, 2.0f))
                })
            }

            val col = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }

            val topMeta = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val tagStr = buildString {
                append(doc.subject.uppercase(Locale.ENGLISH))
                if (doc.kind == "pyq" && doc.setCode.isNotBlank()) append(" • SET ").append(doc.setCode.uppercase(Locale.ENGLISH))
            }
            topMeta.addView(TextView(activity).apply {
                text = tagStr
                setTextColor(accentInt)
                textSize = 10f
                setTypeface(null, Typeface.BOLD)
                letterSpacing = 0.05f
            })
            if (isOffline) {
                topMeta.addView(TextView(activity).apply {
                    text = "OFFLINE"
                    setTextColor(Color.parseColor("#34D399"))
                    textSize = 8.5f
                    setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(5).toFloat()
                        setColor(Color.parseColor("#2234D399"))
                    }
                    setPadding(dp(5), dp(1), dp(5), dp(1))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = dp(6) }
                })
            } else if (isNew) {
                topMeta.addView(TextView(activity).apply {
                    text = "NEW"
                    setTextColor(Color.parseColor("#7DD3FC"))
                    textSize = 8.5f
                    setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(5).toFloat()
                        setColor(Color.parseColor("#2238BDF8"))
                    }
                    setPadding(dp(5), dp(1), dp(5), dp(1))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = dp(6) }
                })
            }
            col.addView(topMeta)

            col.addView(TextView(activity).apply {
                text = doc.title
                setTextColor(Color.WHITE)
                textSize = 14.5f
                setTypeface(null, Typeface.BOLD)
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(2), 0, dp(3))
            })

            val footMeta = buildString {
                append(if (doc.sizeBytes > 0L) formatSize(doc.sizeBytes) else "PDF Document")
                if (doc.kind == "pyq") append("  •  ${doc.year}")
                if (timerTxt != null) append("  •  $timerTxt")
            }
            col.addView(TextView(activity).apply {
                text = footMeta
                setTextColor(Color.parseColor(if (timerTxt != null) "#7DD3FC" else "#94A3B8"))
                textSize = 11f
            })

            // Share PYQ Link button (opens exact PDF in NovaPulse App or shows informative APK download page!)
            val btnShareDoc = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(6) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#24FDE047"))
                    setStroke(dp(1), Color.parseColor("#55FDE047"))
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                    setImageDrawable(PyqGlyphDrawable("share", Color.parseColor("#FDE047"), 2.0f))
                })
                setOnClickListener { sharePyqDoc(activity, doc) }
            }

            // Save to Phone Downloads button
            val btnSaveCopy = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(4) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#1D38BDF8"))
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                    setImageDrawable(PyqGlyphDrawable("download", Color.parseColor("#7DD3FC"), 2.0f))
                })
                setOnClickListener { openOrDownloadPdf(doc, saveToDownloadsToo = true) }
            }

            val arrow = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16))
                setImageDrawable(PyqGlyphDrawable("chevron_right", Color.parseColor("#64748B"), 2.1f))
            }

            row.addView(iconBox)
            row.addView(col)
            row.addView(btnShareDoc)
            row.addView(btnSaveCopy)
            row.addView(arrow)
            contentList.addView(row)
        }

        renderContent = {
            contentList.removeAllViews()
            if (activeSubTab == 0) {
                val filteredBySub = getPyqDocs().filter { d ->
                    selectedSubject == "All" || normalizeSubjectKey(d.subject, d.title).equals(selectedSubject, ignoreCase = true)
                }
                if (filteredBySub.isEmpty()) {
                    selectedYearFolder = null
                    val label = if (selectedSubject == "All") "No PYQ PDFs Uploaded Yet" else "No $selectedSubject PYQs Yet"
                    contentList.addView(
                        buildEmptyCard(
                            label,
                            "Admin Panel → PYQ tab se koi bhi PYQ PDF (Year aur Set ke saath) upload karte hi woh sabhi users ko yahan dikhne lagegi."
                        )
                    )
                } else {
                    val groupedByYear = filteredBySub.groupBy { it.year.ifBlank { "2026" } }
                        .toSortedMap(compareByDescending { it.toIntOrNull() ?: 0 })

                    val activeYear = selectedYearFolder
                    if (activeYear == null || !groupedByYear.containsKey(activeYear)) {
                        selectedYearFolder = null
                        // STEP 1: YEAR FOLDERS (Year -> tap to view PYQ PDFs inside!)
                        for ((yr, yrDocs) in groupedByYear) {
                            val subsSummary = yrDocs.map { it.subject }.distinct().joinToString(" • ")
                            val yearCard = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL
                                gravity = Gravity.CENTER_VERTICAL
                                background = GradientDrawable(
                                    GradientDrawable.Orientation.TL_BR,
                                    intArrayOf(Color.parseColor("#DD0C1F3E"), Color.parseColor("#DD071225"))
                                ).apply {
                                    cornerRadius = dp(18).toFloat()
                                    setStroke(dp(1), Color.parseColor("#5538BDF8"))
                                }
                                setPadding(dp(14), dp(14), dp(14), dp(14))
                                layoutParams = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT
                                ).apply { topMargin = dp(9) }
                                setOnClickListener {
                                    selectedYearFolder = yr
                                    renderContent()
                                }
                            }
                            applySpring(yearCard)

                            val calDisc = FrameLayout(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(13) }
                                background = GradientDrawable().apply {
                                    cornerRadius = dp(14).toFloat()
                                    setColor(Color.parseColor("#2438BDF8"))
                                    setStroke(dp(1), Color.parseColor("#7738BDF8"))
                                }
                                addView(ImageView(activity).apply {
                                    layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                                    setImageDrawable(PyqGlyphDrawable("calendar", Color.parseColor("#7DD3FC"), 2.0f))
                                })
                            }

                            val col = LinearLayout(activity).apply {
                                orientation = LinearLayout.VERTICAL
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                            }
                            col.addView(TextView(activity).apply {
                                text = "Board Exam $yr"
                                setTextColor(Color.WHITE)
                                textSize = 15.5f
                                setTypeface(null, Typeface.BOLD)
                            })
                            col.addView(TextView(activity).apply {
                                text = subsSummary
                                setTextColor(Color.parseColor("#7DD3FC"))
                                textSize = 11.5f
                                setTypeface(null, Typeface.BOLD)
                                maxLines = 1
                                ellipsize = TextUtils.TruncateAt.END
                                setPadding(0, dp(2), 0, dp(2))
                            })
                            col.addView(TextView(activity).apply {
                                text = "${yrDocs.size} ${if (yrDocs.size == 1) "PDF Paper" else "PDF Papers"}"
                                setTextColor(Color.parseColor("#94A3B8"))
                                textSize = 11f
                            })

                            val arrow = ImageView(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
                                setImageDrawable(PyqGlyphDrawable("chevron_right", Color.parseColor("#7DD3FC"), 2.2f))
                            }

                            yearCard.addView(calDisc)
                            yearCard.addView(col)
                            yearCard.addView(arrow)
                            contentList.addView(yearCard)
                        }
                    } else {
                        // STEP 2: INSIDE SELECTED YEAR -> Breadcrumb + All PYQ PDFs!
                        val yrDocs = groupedByYear[activeYear] ?: emptyList()

                        val crumbBar = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = GradientDrawable().apply {
                                cornerRadius = dp(14).toFloat()
                                setColor(Color.parseColor("#B8091A34"))
                                setStroke(dp(1), Color.parseColor("#4438BDF8"))
                            }
                            setPadding(dp(10), dp(9), dp(12), dp(9))
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { topMargin = dp(4); bottomMargin = dp(4) }
                            setOnClickListener {
                                selectedYearFolder = null
                                renderContent()
                            }
                        }
                        crumbBar.addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply { marginEnd = dp(8) }
                            setImageDrawable(PyqGlyphDrawable("back", Color.parseColor("#7DD3FC"), 2.2f))
                        })
                        crumbBar.addView(TextView(activity).apply {
                            text = "All Years  /  $activeYear PYQs"
                            setTextColor(Color.WHITE)
                            textSize = 13f
                            setTypeface(null, Typeface.BOLD)
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        crumbBar.addView(TextView(activity).apply {
                            text = "${yrDocs.size} PDFs"
                            setTextColor(Color.parseColor("#7DD3FC"))
                            textSize = 11f
                            setTypeface(null, Typeface.BOLD)
                        })
                        contentList.addView(crumbBar)

                        for (doc in yrDocs) {
                            addPdfDocRow(doc)
                        }
                    }
                }
            } else {
                val filteredImp = getImportantDocs().filter { d ->
                    selectedCategory == "All" || normalizeCategoryKey(d.subject, d.title).equals(selectedCategory, ignoreCase = true)
                }
                if (filteredImp.isEmpty()) {
                    val label = if (selectedCategory == "All") "No Important PDFs Yet" else "No $selectedCategory PDFs Yet"
                    contentList.addView(
                        buildEmptyCard(
                            label,
                            "Hindi Vidhayein, English Grammar Rules, Formulas & Revision PDFs uploaded by Admin will appear here."
                        )
                    )
                } else {
                    for (doc in filteredImp) {
                        addPdfDocRow(doc)
                    }
                }
            }
        }

        applySpring(btnSubPyq)
        applySpring(btnSubImp)
        btnSubPyq.setOnClickListener {
            if (activeSubTab != 0) {
                activeSubTab = 0
                selectedYearFolder = null
                updateSwitcherStyles()
                renderChips()
                renderContent()
            }
        }
        btnSubImp.setOnClickListener {
            if (activeSubTab != 1) {
                activeSubTab = 1
                updateSwitcherStyles()
                renderChips()
                renderContent()
            }
        }

        updateSwitcherStyles()
        renderChips()
        renderContent()

        val refreshAll: () -> Unit = {
            renderChips()
            renderContent()
        }
        return Triple(scroll, dlOverlay, refreshAll)
    }
}
