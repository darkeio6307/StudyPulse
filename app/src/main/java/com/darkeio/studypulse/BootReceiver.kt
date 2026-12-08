package com.darkeio.studypulse

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val prefs = PrefsManager(context)

        // Trigger all StudyPulse home screen widgets to refresh
        context.sendBroadcast(
            Intent(ACTION_REFRESH_WIDGETS).setPackage(context.packageName)
        )

        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            if (prefs.autoStartOnBoot && prefs.overlayWasRunning && Settings.canDrawOverlays(context)) {
                try {
                    val svcIntent = Intent(context, OverlayService::class.java)
                    ContextCompat.startForegroundService(context, svcIntent)
                } catch (_: Exception) {
                }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGETS = "com.darkeio.studypulse.REFRESH_WIDGETS"
    }
}
