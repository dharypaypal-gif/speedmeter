package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.SpeedMeterApp
import com.example.data.monitor.DataAlertNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val pendingResult = goAsync()
        val app = context.applicationContext as? SpeedMeterApp
        if (app == null) {
            pendingResult.finish()
            return
        }

        CoroutineScope(Dispatchers.Default).launch {
            try {
                val prefs = app.container.preferencesRepository.preferencesFlow.first()
                if (prefs.liveNotificationEnabled &&
                    prefs.autoStartOnBoot &&
                    DataAlertNotifier.hasNotificationPermission(context)
                ) {
                    SpeedMonitorService.start(context)
                }
            } catch (_: Exception) {
                // Ignore background start restriction if OS blocks on specific devices
            } finally {
                pendingResult.finish()
            }
        }
    }
}
