package com.example.data.monitor

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.DataLimitPeriod
import com.example.data.model.DataLimitScope

object DataAlertNotifier {
    const val CHANNEL_LIVE_SPEED = "channel_live_speed_v2"
    const val CHANNEL_DATA_ALERTS = "channel_data_alerts"
    const val NOTIF_ID_LIVE = 1001
    private const val NOTIF_ID_ALERT_80 = 2080
    private const val NOTIF_ID_ALERT_100 = 2100

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val liveChannel = NotificationChannel(
                CHANNEL_LIVE_SPEED,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notif_channel_desc)
                setShowBadge(false)
                enableVibration(false)
                enableLights(false)
                setSound(null, null)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }

            val alertsChannel = NotificationChannel(
                CHANNEL_DATA_ALERTS,
                "تنبيهات حد استهلاك البيانات",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "إشعارات فورية عند وصول استهلاك البيانات إلى 80% أو 100% من الحد المحدد"
                enableVibration(true)
            }

            manager.createNotificationChannel(liveChannel)
            manager.createNotificationChannel(alertsChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun sendQuotaAlert(
        context: Context,
        thresholdPercent: Int,
        usedBytes: Long,
        limitBytes: Long,
        period: DataLimitPeriod,
        scope: DataLimitScope,
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val periodLabel = if (period == DataLimitPeriod.DAILY) "اليومي" else "الشهري"
        val scopeLabel = if (scope == DataLimitScope.MOBILE_ONLY) "لبيانات الهاتف" else "الإجمالي"
        val usedStr = SpeedFormatter.formatDataSize(usedBytes)
        val limitStr = SpeedFormatter.formatDataSize(limitBytes)

        val isExceeded = thresholdPercent >= 100
        val title = if (isExceeded) {
            "تجاوزت 100% من الحد $periodLabel!"
        } else {
            "تنبيه: وصلت إلى 80% من الحد $periodLabel"
        }

        val body = if (isExceeded) {
            "تم استهلاك $usedStr من أصل $limitStr ($scopeLabel). يُنصح بإيقاف البيانات أو تقليل الاستهلاك."
        } else {
            val remaining = SpeedFormatter.formatDataSize((limitBytes - usedBytes).coerceAtLeast(0L))
            "استهلكت $usedStr من $limitStr ($scopeLabel). المتبقي $remaining فقط."
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            thresholdPercent,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val progress = ((usedBytes.toDouble() / limitBytes.coerceAtLeast(1L).toDouble()) * 100.0)
            .toInt()
            .coerceIn(0, 100)

        val notification = NotificationCompat.Builder(context, CHANNEL_DATA_ALERTS)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setProgress(100, progress, false)
            .setContentIntent(pendingIntent)
            .build()

        val notifId = if (isExceeded) NOTIF_ID_ALERT_100 else NOTIF_ID_ALERT_80
        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }
    }
}
