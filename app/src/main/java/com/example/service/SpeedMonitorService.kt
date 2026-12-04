package com.example.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.SpeedMeterApp
import com.example.data.model.LiveSpeedState
import com.example.data.model.NetworkType
import com.example.data.model.StatusBarSpeedMode
import com.example.data.model.UserPreferences
import com.example.data.monitor.DataAlertNotifier
import com.example.data.monitor.SpeedFormatter
import com.example.data.preferences.LocaleHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class SpeedMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectorJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        DataAlertNotifier.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as SpeedMeterApp
        if (intent?.action == ACTION_STOP) {
            serviceScope.launch {
                app.container.preferencesRepository.setLiveNotificationEnabled(false)
            }
            app.container.speedMonitorRepository.setServiceRunning(false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val initialNotification = buildNotification(
            app.container.speedMonitorRepository.liveState.value,
            UserPreferences(),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                DataAlertNotifier.NOTIF_ID_LIVE,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(DataAlertNotifier.NOTIF_ID_LIVE, initialNotification)
        }

        app.container.speedMonitorRepository.setServiceRunning(true)

        if (collectorJob == null) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            collectorJob = serviceScope.launch {
                combine(
                    app.container.speedMonitorRepository.liveState,
                    app.container.preferencesRepository.preferencesFlow,
                ) { live, prefs -> live to prefs }
                    .collect { (live, prefs) ->
                        val notif = buildNotification(live, prefs)
                        notificationManager.notify(DataAlertNotifier.NOTIF_ID_LIVE, notif)
                    }
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        val app = application as SpeedMeterApp
        app.container.speedMonitorRepository.setServiceRunning(false)
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        collectorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun buildNotification(live: LiveSpeedState, prefs: UserPreferences): Notification {
        val localizedContext = LocaleHelper.wrapContext(this)
        val downStr = SpeedFormatter.formatSpeed(live.downloadBytesPerSec, prefs.speedUnit)
        val upStr = SpeedFormatter.formatSpeed(live.uploadBytesPerSec, prefs.speedUnit)

        val isOffline = live.networkType == NetworkType.OFFLINE
        val iconSpeedBytes = when (prefs.statusBarSpeedMode) {
            StatusBarSpeedMode.DOWNLOAD_ONLY -> live.downloadBytesPerSec
            StatusBarSpeedMode.TOTAL_COMBINED -> live.downloadBytesPerSec + live.uploadBytesPerSec
        }
        val dynamicSpeedIcon = StatusBarIconRenderer.createSpeedIcon(
            bytesPerSec = iconSpeedBytes,
            unit = prefs.speedUnit,
            isOffline = isOffline && prefs.quietWhenOffline,
        )

        val netLabel = when (live.networkType) {
            NetworkType.WIFI -> "Wi-Fi"
            NetworkType.CELLULAR -> "بيانات الهاتف"
            NetworkType.ETHERNET -> "إيثرنت"
            NetworkType.VPN -> "VPN"
            NetworkType.OFFLINE -> "غير متصل"
        }

        val title = if (isOffline && prefs.quietWhenOffline) {
            localizedContext.getString(R.string.notif_offline_title)
        } else {
            "↓ $downStr   •   ↑ $upStr"
        }

        val contentParts = mutableListOf(netLabel)
        if (prefs.showUsageInNotification) {
            val wifiToday = SpeedFormatter.formatShortDataSize(live.todayWifiBytes)
            val mobToday = SpeedFormatter.formatShortDataSize(live.todayMobileBytes)
            contentParts.add("اليوم: Wi-Fi $wifiToday • الهاتف $mobToday")
        }
        if (live.quotaStatus.enabled) {
            contentParts.add("الحد: ${live.quotaStatus.percentage}%")
        }

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, SpeedMonitorService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, DataAlertNotifier.CHANNEL_LIVE_SPEED)
            .setSmallIcon(dynamicSpeedIcon)
            .setContentTitle(title)
            .setContentText(contentParts.joinToString(" | "))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openPending)
            .addAction(0, localizedContext.getString(R.string.notif_action_stop), stopPending)
            .build()
    }

    companion object {
        const val ACTION_STOP = "com.example.service.ACTION_STOP_SPEED_MONITOR"

        fun start(context: Context) {
            val intent = Intent(context, SpeedMonitorService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SpeedMonitorService::class.java))
        }
    }
}
