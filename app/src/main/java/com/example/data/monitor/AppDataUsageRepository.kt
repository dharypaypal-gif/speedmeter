package com.example.data.monitor

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.model.DataLimitPeriod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

data class AppDataUsageItem(
    val uid: Int,
    val appName: String,
    val packageName: String?,
    val wifiBytes: Long,
    val mobileBytes: Long,
    val icon: ImageBitmap?,
) {
    val totalBytes: Long get() = wifiBytes + mobileBytes
}

class AppDataUsageRepository(private val context: Context) {

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun buildUsageAccessSettingsIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
    }

    suspend fun getTopApps(
        period: DataLimitPeriod,
        limit: Int = 5,
    ): List<AppDataUsageItem> = withContext(Dispatchers.IO) {
        if (!hasUsageStatsPermission()) return@withContext emptyList()

        val networkStatsManager =
            context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
                ?: return@withContext emptyList()

        val (startMs, endMs) = getPeriodBounds(period)
        val wifiByUid = mutableMapOf<Int, Long>()
        val mobileByUid = mutableMapOf<Int, Long>()

        @Suppress("DEPRECATION")
        collectNetworkBuckets(
            manager = networkStatsManager,
            networkType = ConnectivityManager.TYPE_WIFI,
            startMs = startMs,
            endMs = endMs,
            targetMap = wifiByUid,
        )

        @Suppress("DEPRECATION")
        collectNetworkBuckets(
            manager = networkStatsManager,
            networkType = ConnectivityManager.TYPE_MOBILE,
            startMs = startMs,
            endMs = endMs,
            targetMap = mobileByUid,
        )

        val allUids = (wifiByUid.keys + mobileByUid.keys).toSet()
        if (allUids.isEmpty()) return@withContext emptyList()

        val pm = context.packageManager

        allUids.mapNotNull { uid ->
            val wifi = wifiByUid[uid] ?: 0L
            val mobile = mobileByUid[uid] ?: 0L
            val total = wifi + mobile
            if (total <= 0L) return@mapNotNull null

            val resolved = resolveAppInfo(pm, uid)
            AppDataUsageItem(
                uid = uid,
                appName = resolved.first,
                packageName = resolved.second,
                wifiBytes = wifi,
                mobileBytes = mobile,
                icon = resolved.third,
            )
        }
            .sortedByDescending { it.totalBytes }
            .take(limit)
    }

    private fun collectNetworkBuckets(
        manager: NetworkStatsManager,
        networkType: Int,
        startMs: Long,
        endMs: Long,
        targetMap: MutableMap<Int, Long>,
    ) {
        runCatching {
            val stats = manager.querySummary(networkType, null, startMs, endMs)
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                val uid = bucket.uid
                if (uid == NetworkStats.Bucket.UID_ALL) continue
                val bytes = (bucket.rxBytes + bucket.txBytes).coerceAtLeast(0L)
                if (bytes > 0L) {
                    targetMap[uid] = (targetMap[uid] ?: 0L) + bytes
                }
            }
            stats.close()
        }
    }

    private fun resolveAppInfo(
        pm: android.content.pm.PackageManager,
        uid: Int,
    ): Triple<String, String?, ImageBitmap?> {
        when (uid) {
            NetworkStats.Bucket.UID_TETHERING -> return Triple("نقطة الاتصال والمشاركة", null, null)
            NetworkStats.Bucket.UID_REMOVED -> return Triple("تطبيقات محذوفة", null, null)
            Process.SYSTEM_UID -> return Triple("نظام أندرويد", "android", null)
        }

        val packages = runCatching { pm.getPackagesForUid(uid) }.getOrNull()
        val primaryPkg = packages?.firstOrNull()
        if (primaryPkg != null) {
            val appInfo = runCatching { pm.getApplicationInfo(primaryPkg, 0) }.getOrNull()
            if (appInfo != null) {
                val label = runCatching { pm.getApplicationLabel(appInfo).toString() }
                    .getOrDefault(primaryPkg)
                val icon = runCatching { drawableToImageBitmap(pm.getApplicationIcon(appInfo)) }
                    .getOrNull()
                return Triple(label, primaryPkg, icon)
            }
        }

        val uidName = runCatching { pm.getNameForUid(uid) }.getOrNull()
        return Triple(uidName ?: "تطبيق ($uid)", primaryPkg, null)
    }

    private fun drawableToImageBitmap(drawable: Drawable): ImageBitmap {
        val sizePx = 96
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val scaled = Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
            return scaled.asImageBitmap()
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap.asImageBitmap()
    }

    private fun getPeriodBounds(period: DataLimitPeriod): Pair<Long, Long> {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (period == DataLimitPeriod.MONTHLY) {
                set(Calendar.DAY_OF_MONTH, 1)
            }
        }
        return cal.timeInMillis to now
    }
}
