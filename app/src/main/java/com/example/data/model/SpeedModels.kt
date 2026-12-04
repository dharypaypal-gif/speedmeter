package com.example.data.model

enum class SpeedUnit {
    BYTES_PER_SEC, // KB/s, MB/s
    BITS_PER_SEC,  // Kbps, Mbps
}

enum class StatusBarSpeedMode {
    DOWNLOAD_ONLY,
    TOTAL_COMBINED,
}

enum class NetworkType {
    WIFI,
    CELLULAR,
    ETHERNET,
    VPN,
    OFFLINE,
}

enum class AppThemeMode {
    SYSTEM,
    DARK,
    LIGHT,
}

enum class DataLimitPeriod {
    DAILY,
    MONTHLY,
}

enum class DataLimitScope {
    MOBILE_ONLY,
    ALL_DATA,
}

data class SpeedSample(
    val timestampMs: Long,
    val downloadBytesPerSec: Long,
    val uploadBytesPerSec: Long,
)

data class QuotaStatus(
    val enabled: Boolean = false,
    val limitBytes: Long = 2L * 1024L * 1024L * 1024L,
    val usedBytes: Long = 0L,
    val period: DataLimitPeriod = DataLimitPeriod.DAILY,
    val scope: DataLimitScope = DataLimitScope.MOBILE_ONLY,
    val alert80Triggered: Boolean = false,
    val alert100Triggered: Boolean = false,
) {
    val ratio: Float
        get() = if (limitBytes > 0L) (usedBytes.toDouble() / limitBytes.toDouble()).toFloat().coerceAtLeast(0f) else 0f

    val percentage: Int
        get() = if (limitBytes > 0L) ((usedBytes.coerceAtLeast(0L) * 100L) / limitBytes).toInt() else 0

    val isWarning80: Boolean
        get() = enabled && limitBytes > 0L && usedBytes * 100L >= limitBytes * 80L && usedBytes < limitBytes

    val isExceeded100: Boolean
        get() = enabled && limitBytes > 0L && usedBytes >= limitBytes
}

data class LiveSpeedState(
    val downloadBytesPerSec: Long = 0L,
    val uploadBytesPerSec: Long = 0L,
    val peakDownloadBytesPerSec: Long = 0L,
    val peakUploadBytesPerSec: Long = 0L,
    val avgDownloadBytesPerSec: Long = 0L,
    val avgUploadBytesPerSec: Long = 0L,
    val networkType: NetworkType = NetworkType.OFFLINE,
    val linkSpeedMbps: Int? = null,
    val isServiceRunning: Boolean = false,
    val samples: List<SpeedSample> = emptyList(),
    val todayWifiBytes: Long = 0L,
    val todayMobileBytes: Long = 0L,
    val monthWifiBytes: Long = 0L,
    val monthMobileBytes: Long = 0L,
    val quotaStatus: QuotaStatus = QuotaStatus(),
)

enum class SpeedTestPhase {
    IDLE,
    PING,
    DOWNLOAD,
    UPLOAD,
    COMPLETED,
    ERROR,
}

data class SpeedTestState(
    val phase: SpeedTestPhase = SpeedTestPhase.IDLE,
    val progress: Float = 0f,
    val currentSpeedBytesPerSec: Long = 0L,
    val pingMs: Int = 0,
    val jitterMs: Int = 0,
    val downloadBytesPerSec: Long = 0L,
    val uploadBytesPerSec: Long = 0L,
    val errorMessage: String? = null,
)

enum class AppLanguage(val code: String) {
    ARABIC("ar"),
    ENGLISH("en"),
}

data class UserPreferences(
    val speedUnit: SpeedUnit = SpeedUnit.BYTES_PER_SEC,
    val liveNotificationEnabled: Boolean = true,
    val showUsageInNotification: Boolean = true,
    val quietWhenOffline: Boolean = false,
    val statusBarSpeedMode: StatusBarSpeedMode = StatusBarSpeedMode.DOWNLOAD_ONLY,
    val autoStartOnBoot: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val appLanguage: AppLanguage = AppLanguage.ARABIC,
    val dataLimitEnabled: Boolean = false,
    val dataLimitBytes: Long = 2L * 1024L * 1024L * 1024L, // 2 GB default
    val dataLimitPeriod: DataLimitPeriod = DataLimitPeriod.DAILY,
    val dataLimitScope: DataLimitScope = DataLimitScope.MOBILE_ONLY,
    val alert80CycleKey: String = "",
    val alert100CycleKey: String = "",
)
