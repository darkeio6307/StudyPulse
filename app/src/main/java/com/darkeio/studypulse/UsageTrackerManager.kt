package com.darkeio.studypulse

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import java.io.File
import java.util.Calendar
import java.util.Locale

data class StudySocialStats(
    val totalStudySeconds: Long,
    val appStudySeconds: Long,
    val pdfStudySeconds: Long,
    val chatSeconds: Long,
    val reelsSeconds: Long,
    val hasUsagePermission: Boolean
)

data class DeviceHealthSnapshot(
    val ramUsedGb: Float,
    val ramTotalGb: Float,
    val ramPercent: Int,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val batteryTempC: Float,
    val storagePercent: Int,
    val cpuCores: Int,
    val cpuFreqLabel: String
)

object UsageTrackerManager {

    private val whatsappPackages = setOf("com.whatsapp", "com.whatsapp.w4b")
    private val instagramPackages = setOf("com.instagram.android", "com.instagram.lite")

    fun hasUsageAccessPermission(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }

    fun getTodayStats(context: Context): StudySocialStats {
        val prefs = PrefsManager(context)
        val inAppStudySec = prefs.getTodayStudySeconds()

        if (!hasUsageAccessPermission(context)) {
            return StudySocialStats(
                totalStudySeconds = inAppStudySec,
                appStudySeconds = 0L,
                pdfStudySeconds = inAppStudySec,
                chatSeconds = 0L,
                reelsSeconds = 0L,
                hasUsagePermission = false
            )
        }

        val perAppMs = queryTodayForegroundTimeMs(context)
        val selectedStudyPkgs = prefs.trackedStudyPackages

        var studyAppsMs = 0L
        var chatMs = 0L
        var reelsMs = 0L

        for ((pkg, ms) in perAppMs) {
            val lower = pkg.lowercase(Locale.ENGLISH)
            val isStudyMatch = selectedStudyPkgs.contains(pkg) ||
                lower.contains("arivihan") ||
                lower.contains("ncert")
            if (isStudyMatch && pkg != context.packageName) {
                studyAppsMs += ms
            }
            if (whatsappPackages.contains(pkg)) {
                chatMs += ms
            }
            if (instagramPackages.contains(pkg)) {
                reelsMs += ms
            }
        }

        val appStudySec = studyAppsMs / 1000L
        return StudySocialStats(
            totalStudySeconds = appStudySec + inAppStudySec,
            appStudySeconds = appStudySec,
            pdfStudySeconds = inAppStudySec,
            chatSeconds = chatMs / 1000L,
            reelsSeconds = reelsMs / 1000L,
            hasUsagePermission = true
        )
    }

    @Suppress("DEPRECATION")
    private fun queryTodayForegroundTimeMs(context: Context): Map<String, Long> {
        val result = HashMap<String, Long>()
        try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val start = cal.timeInMillis
            val end = System.currentTimeMillis()

            val events = usm.queryEvents(start, end) ?: return result
            val event = UsageEvents.Event()
            val activeStart = HashMap<String, Long>()

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                when (event.eventType) {
                    UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                        activeStart[pkg] = event.timeStamp
                    }
                    UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                        val started = activeStart.remove(pkg)
                        if (started != null && event.timeStamp > started) {
                            val delta = (event.timeStamp - started).coerceAtMost(4 * 3600_000L)
                            result[pkg] = (result[pkg] ?: 0L) + delta
                        }
                    }
                }
            }

            // Include currently active foreground app if recent
            for ((pkg, started) in activeStart) {
                if (end > started && (end - started) < 30 * 60_000L) {
                    result[pkg] = (result[pkg] ?: 0L) + (end - started)
                }
            }
        } catch (_: Exception) {
        }
        return result
    }

    fun getDeviceHealthSnapshot(context: Context): DeviceHealthSnapshot {
        // 1. Exact RAM stats
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val totalBytes = mi.totalMem.coerceAtLeast(1L)
        val usedBytes = (mi.totalMem - mi.availMem).coerceAtLeast(0L)
        val totalGb = totalBytes / (1024f * 1024f * 1024f)
        val usedGb = usedBytes / (1024f * 1024f * 1024f)
        val ramPct = ((usedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)

        // 2. Exact Battery stats
        val batIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0
        val status = batIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
        val tempC = tempTenths / 10f

        // 3. Exact Storage %
        val storagePct = try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes.coerceAtLeast(1L)
            val used = (total - stat.availableBytes).coerceAtLeast(0L)
            ((used * 100L) / total).toInt().coerceIn(0, 100)
        } catch (_: Exception) {
            0
        }

        // 4. CPU Cores + Safe Frequency Read (Zero root / Zero lag)
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val freqLabel = readCpuFreqSafe(cores)

        return DeviceHealthSnapshot(
            ramUsedGb = usedGb,
            ramTotalGb = totalGb,
            ramPercent = ramPct,
            batteryPercent = batPct,
            isCharging = charging,
            batteryTempC = tempC,
            storagePercent = storagePct,
            cpuCores = cores,
            cpuFreqLabel = freqLabel
        )
    }

    private fun readCpuFreqSafe(cores: Int): String {
        return try {
            val file = File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq")
            if (file.exists() && file.canRead()) {
                val khz = file.readText().trim().toLongOrNull()
                if (khz != null && khz > 0L) {
                    val ghz = khz / 1_000_000f
                    return String.format(Locale.ENGLISH, "%.2f GHz • %dC", ghz, cores)
                }
            }
            "${cores}-Core Ready"
        } catch (_: Exception) {
            "${cores}-Core Ready"
        }
    }

    fun formatDurationShort(totalSeconds: Long): String {
        val mins = (totalSeconds / 60L).toInt().coerceAtLeast(0)
        val h = mins / 60
        val m = mins % 60
        return if (h > 0) "${h}h ${String.format(Locale.ENGLISH, "%02d", m)}m" else "${m}m"
    }
}
