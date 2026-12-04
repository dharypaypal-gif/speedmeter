package com.example.data.monitor

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiInfo
import android.os.Build
import com.example.data.local.DailyUsageDao
import com.example.data.local.DailyUsageEntity
import com.example.data.model.DataLimitPeriod
import com.example.data.model.DataLimitScope
import com.example.data.model.LiveSpeedState
import com.example.data.model.NetworkType
import com.example.data.model.QuotaStatus
import com.example.data.model.SpeedSample
import com.example.data.model.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SpeedMonitorRepository(
    private val context: Context,
    private val dailyUsageDao: DailyUsageDao,
    private val preferencesRepository: UserPreferencesRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _liveState = MutableStateFlow(LiveSpeedState())
    val liveState: StateFlow<LiveSpeedState> = _liveState.asStateFlow()

    @Volatile
    private var currentPreferences = UserPreferences()

    @Volatile
    private var dbAllUsage: List<DailyUsageEntity> = emptyList()

    private var pollingJob: Job? = null
    private var uiSubscribersCount = 0
    private var serviceRunning = false

    // Pending unflushed deltas accumulated between Room flushes
    private var pendingDateKey: String = SpeedFormatter.todayDateKey()
    private var pendingWifiDelta: Long = 0L
    private var pendingMobileDelta: Long = 0L
    private var flushCounterTicks: Int = 0

    // TrafficStats baselines
    private var lastTotalRx: Long = TrafficStats.UNSUPPORTED.toLong()
    private var lastTotalTx: Long = TrafficStats.UNSUPPORTED.toLong()
    private var lastMobileRx: Long = TrafficStats.UNSUPPORTED.toLong()
    private var lastMobileTx: Long = TrafficStats.UNSUPPORTED.toLong()
    private var lastSampleTimeMs: Long = 0L

    // Rolling average accumulators
    private val sampleBuffer = ArrayDeque<SpeedSample>(60)
    private var totalDownloadSum: Long = 0L
    private var totalUploadSum: Long = 0L
    private var sampleTicksCount: Long = 0L

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshNetworkCapabilities()
        }

        override fun onLost(network: Network) {
            refreshNetworkCapabilities()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            updateNetworkFromCapabilities(networkCapabilities)
        }
    }

    init {
        scope.launch {
            preferencesRepository.preferencesFlow.collectLatest { prefs ->
                currentPreferences = prefs
                recalculateUsageAndQuota()
            }
        }
        scope.launch {
            dailyUsageDao.observeAllUsage().collectLatest { list ->
                dbAllUsage = list
                recalculateUsageAndQuota()
            }
        }
        runCatching {
            connectivityManager.registerDefaultNetworkCallback(networkCallback)
        }
        refreshNetworkCapabilities()
    }

    @Synchronized
    fun onUiStarted() {
        uiSubscribersCount++
        ensurePollingState()
    }

    @Synchronized
    fun onUiStopped() {
        uiSubscribersCount = (uiSubscribersCount - 1).coerceAtLeast(0)
        scope.launch { flushPendingTraffic() }
        ensurePollingState()
    }

    @Synchronized
    fun setServiceRunning(running: Boolean) {
        serviceRunning = running
        _liveState.update { it.copy(isServiceRunning = running) }
        if (!running) {
            scope.launch { flushPendingTraffic() }
        }
        ensurePollingState()
    }

    suspend fun prepareForExit() {
        pollingJob?.cancel()
        pollingJob = null
        serviceRunning = false
        uiSubscribersCount = 0
        _liveState.update { it.copy(isServiceRunning = false) }
        runCatching {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        }
        runCatching {
            flushPendingTraffic()
        }
    }

    fun resetSessionPeaks() {
        totalDownloadSum = 0L
        totalUploadSum = 0L
        sampleTicksCount = 0L
        _liveState.update {
            it.copy(
                peakDownloadBytesPerSec = 0L,
                peakUploadBytesPerSec = 0L,
                avgDownloadBytesPerSec = 0L,
                avgUploadBytesPerSec = 0L,
            )
        }
    }

    private fun ensurePollingState() {
        val shouldRun = uiSubscribersCount > 0 || serviceRunning
        if (shouldRun && pollingJob?.isActive != true) {
            resetTrafficBaselines()
            pollingJob = scope.launch {
                while (isActive) {
                    delay(1000L)
                    sampleTrafficTick()
                }
            }
        } else if (!shouldRun && pollingJob?.isActive == true) {
            pollingJob?.cancel()
            pollingJob = null
        }
    }

    private fun resetTrafficBaselines() {
        lastTotalRx = TrafficStats.getTotalRxBytes()
        lastTotalTx = TrafficStats.getTotalTxBytes()
        lastMobileRx = TrafficStats.getMobileRxBytes()
        lastMobileTx = TrafficStats.getMobileTxBytes()
        lastSampleTimeMs = System.currentTimeMillis()
    }

    private fun refreshNetworkCapabilities() {
        val activeNetwork = connectivityManager.activeNetwork
        val caps = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }
        updateNetworkFromCapabilities(caps)
    }

    private fun updateNetworkFromCapabilities(caps: NetworkCapabilities?) {
        if (caps == null) {
            _liveState.update { it.copy(networkType = NetworkType.OFFLINE, linkSpeedMbps = null) }
            return
        }
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val type = when {
            !hasInternet -> NetworkType.OFFLINE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> NetworkType.VPN
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkType.CELLULAR
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkType.ETHERNET
            else -> NetworkType.OFFLINE
        }

        val linkMbps: Int? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val wifiInfo = caps.transportInfo as? WifiInfo
            if (wifiInfo != null && wifiInfo.linkSpeed > 0) {
                wifiInfo.linkSpeed
            } else {
                val downKbps = caps.linkDownstreamBandwidthKbps
                if (downKbps > 0 && downKbps < 10_000_000) (downKbps / 1000).coerceAtLeast(1) else null
            }
        } else {
            val downKbps = caps.linkDownstreamBandwidthKbps
            if (downKbps > 0 && downKbps < 10_000_000) (downKbps / 1000).coerceAtLeast(1) else null
        }

        _liveState.update { it.copy(networkType = type, linkSpeedMbps = linkMbps) }
    }

    private suspend fun sampleTrafficTick() {
        val nowMs = System.currentTimeMillis()
        val elapsedMs = (nowMs - lastSampleTimeMs).coerceAtLeast(250L)

        val currentTotalRx = TrafficStats.getTotalRxBytes()
        val currentTotalTx = TrafficStats.getTotalTxBytes()
        val currentMobileRx = TrafficStats.getMobileRxBytes()
        val currentMobileTx = TrafficStats.getMobileTxBytes()

        val unsupported = TrafficStats.UNSUPPORTED.toLong()
        var rxDelta = 0L
        var txDelta = 0L
        var mobileDelta = 0L

        if (currentTotalRx != unsupported && lastTotalRx != unsupported && currentTotalRx >= lastTotalRx) {
            rxDelta = currentTotalRx - lastTotalRx
        }
        if (currentTotalTx != unsupported && lastTotalTx != unsupported && currentTotalTx >= lastTotalTx) {
            txDelta = currentTotalTx - lastTotalTx
        }

        if (currentMobileRx != unsupported && lastMobileRx != unsupported && currentMobileRx >= lastMobileRx) {
            mobileDelta += currentMobileRx - lastMobileRx
        }
        if (currentMobileTx != unsupported && lastMobileTx != unsupported && currentMobileTx >= lastMobileTx) {
            mobileDelta += currentMobileTx - lastMobileTx
        }

        lastTotalRx = currentTotalRx
        lastTotalTx = currentTotalTx
        lastMobileRx = currentMobileRx
        lastMobileTx = currentMobileTx
        lastSampleTimeMs = nowMs

        val totalDelta = rxDelta + txDelta
        val networkType = _liveState.value.networkType

        var wifiStep = 0L
        var mobileStep = 0L
        if (totalDelta > 0L) {
            when (networkType) {
                NetworkType.CELLULAR -> {
                    mobileStep = if (mobileDelta > 0L) mobileDelta.coerceAtMost(totalDelta) else totalDelta
                    wifiStep = (totalDelta - mobileStep).coerceAtLeast(0L)
                }
                NetworkType.WIFI, NetworkType.ETHERNET, NetworkType.VPN -> {
                    mobileStep = mobileDelta.coerceAtMost(totalDelta)
                    wifiStep = (totalDelta - mobileStep).coerceAtLeast(0L)
                }
                NetworkType.OFFLINE -> {
                    mobileStep = mobileDelta.coerceAtMost(totalDelta)
                    wifiStep = (totalDelta - mobileStep).coerceAtLeast(0L)
                }
            }
        }

        val todayKey = SpeedFormatter.todayDateKey(nowMs)
        if (todayKey != pendingDateKey) {
            flushPendingTraffic()
            pendingDateKey = todayKey
        }
        pendingWifiDelta += wifiStep
        pendingMobileDelta += mobileStep

        flushCounterTicks++
        if (flushCounterTicks >= 5) {
            flushCounterTicks = 0
            flushPendingTraffic()
        }

        val downBps = (rxDelta * 1000L) / elapsedMs
        val upBps = (txDelta * 1000L) / elapsedMs

        val sample = SpeedSample(
            timestampMs = nowMs,
            downloadBytesPerSec = downBps,
            uploadBytesPerSec = upBps,
        )
        if (sampleBuffer.size >= 60) {
            sampleBuffer.removeFirst()
        }
        sampleBuffer.addLast(sample)

        sampleTicksCount++
        totalDownloadSum += downBps
        totalUploadSum += upBps

        _liveState.update { prev ->
            prev.copy(
                downloadBytesPerSec = downBps,
                uploadBytesPerSec = upBps,
                peakDownloadBytesPerSec = maxOf(prev.peakDownloadBytesPerSec, downBps),
                peakUploadBytesPerSec = maxOf(prev.peakUploadBytesPerSec, upBps),
                avgDownloadBytesPerSec = totalDownloadSum / sampleTicksCount,
                avgUploadBytesPerSec = totalUploadSum / sampleTicksCount,
                samples = sampleBuffer.toList(),
            )
        }

        recalculateUsageAndQuota()
    }

    suspend fun flushPendingTraffic() {
        val wifi = pendingWifiDelta
        val mobile = pendingMobileDelta
        val dateKey = pendingDateKey
        if (wifi > 0L || mobile > 0L) {
            pendingWifiDelta = 0L
            pendingMobileDelta = 0L
            dailyUsageDao.addTraffic(dateKey, wifi, mobile)
        }
    }

    private suspend fun recalculateUsageAndQuota() {
        val nowMs = System.currentTimeMillis()
        val todayKey = SpeedFormatter.todayDateKey(nowMs)
        val monthPrefix = SpeedFormatter.currentMonthKey(nowMs)

        val todayDb = dbAllUsage.firstOrNull { it.dateKey == todayKey }
        val extraWifi = if (pendingDateKey == todayKey) pendingWifiDelta else 0L
        val extraMobile = if (pendingDateKey == todayKey) pendingMobileDelta else 0L

        val todayWifi = (todayDb?.wifiBytes ?: 0L) + extraWifi
        val todayMobile = (todayDb?.mobileBytes ?: 0L) + extraMobile

        val monthUsage = dbAllUsage.filter { it.dateKey.startsWith(monthPrefix) }
        val monthWifi = monthUsage.sumOf { it.wifiBytes } + extraWifi
        val monthMobile = monthUsage.sumOf { it.mobileBytes } + extraMobile

        val prefs = currentPreferences
        val cycleKey = when (prefs.dataLimitPeriod) {
            DataLimitPeriod.DAILY -> todayKey
            DataLimitPeriod.MONTHLY -> monthPrefix
        }
        val usedForLimit = when (prefs.dataLimitPeriod) {
            DataLimitPeriod.DAILY -> when (prefs.dataLimitScope) {
                DataLimitScope.MOBILE_ONLY -> todayMobile
                DataLimitScope.ALL_DATA -> todayWifi + todayMobile
            }
            DataLimitPeriod.MONTHLY -> when (prefs.dataLimitScope) {
                DataLimitScope.MOBILE_ONLY -> monthMobile
                DataLimitScope.ALL_DATA -> monthWifi + monthMobile
            }
        }

        if (prefs.dataLimitEnabled && prefs.dataLimitBytes > 0L) {
            val pct = ((usedForLimit.toDouble() / prefs.dataLimitBytes.toDouble()) * 100.0)
            if (pct >= 100.0 && prefs.alert100CycleKey != cycleKey) {
                preferencesRepository.markAlert100Sent(cycleKey)
                DataAlertNotifier.sendQuotaAlert(
                    context = context,
                    thresholdPercent = 100,
                    usedBytes = usedForLimit,
                    limitBytes = prefs.dataLimitBytes,
                    period = prefs.dataLimitPeriod,
                    scope = prefs.dataLimitScope,
                )
            } else if (pct >= 80.0 && pct < 100.0 && prefs.alert80CycleKey != cycleKey) {
                preferencesRepository.markAlert80Sent(cycleKey)
                DataAlertNotifier.sendQuotaAlert(
                    context = context,
                    thresholdPercent = 80,
                    usedBytes = usedForLimit,
                    limitBytes = prefs.dataLimitBytes,
                    period = prefs.dataLimitPeriod,
                    scope = prefs.dataLimitScope,
                )
            }
        }

        val quotaStatus = QuotaStatus(
            enabled = prefs.dataLimitEnabled,
            limitBytes = prefs.dataLimitBytes,
            usedBytes = usedForLimit,
            period = prefs.dataLimitPeriod,
            scope = prefs.dataLimitScope,
            alert80Triggered = prefs.alert80CycleKey == cycleKey,
            alert100Triggered = prefs.alert100CycleKey == cycleKey,
        )

        _liveState.update {
            it.copy(
                todayWifiBytes = todayWifi,
                todayMobileBytes = todayMobile,
                monthWifiBytes = monthWifi,
                monthMobileBytes = monthMobile,
                quotaStatus = quotaStatus,
            )
        }
    }
}
