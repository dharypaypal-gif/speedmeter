package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SpeedMeterApp
import com.example.data.local.DailyUsageEntity
import com.example.data.local.SpeedTestEntity
import com.example.data.model.AppLanguage
import com.example.data.model.AppThemeMode
import com.example.data.model.DataLimitPeriod
import com.example.data.model.DataLimitScope
import com.example.data.model.LiveSpeedState
import com.example.data.model.SpeedTestPhase
import com.example.data.model.SpeedTestState
import com.example.data.model.SpeedUnit
import com.example.data.model.StatusBarSpeedMode
import com.example.data.model.UserPreferences
import com.example.data.monitor.AppDataUsageItem
import com.example.data.monitor.DataAlertNotifier
import com.example.data.preferences.LocaleHelper
import com.example.service.SpeedMonitorService
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TopAppsUiState(
    val hasUsagePermission: Boolean = false,
    val selectedPeriod: DataLimitPeriod = DataLimitPeriod.DAILY,
    val apps: List<AppDataUsageItem> = emptyList(),
    val isLoading: Boolean = false,
)

data class MonthlyUsageSummary(
    val monthKey: String,
    val wifiBytes: Long,
    val mobileBytes: Long,
    val daysCount: Int,
) {
    val totalBytes: Long get() = wifiBytes + mobileBytes
}

class SpeedMeterViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SpeedMeterApp
    private val container = app.container

    val liveState: StateFlow<LiveSpeedState> = container.speedMonitorRepository.liveState

    val preferences: StateFlow<UserPreferences> = container.preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserPreferences(
                appLanguage = LocaleHelper.getSavedLanguage(application),
            ),
        )

    val speedTestState: StateFlow<SpeedTestState> = container.activeSpeedTestEngine.state

    val dailyUsageList: StateFlow<List<DailyUsageEntity>> =
        container.database.dailyUsageDao().observeAllUsage()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList(),
            )

    val monthlySummaryList: StateFlow<List<MonthlyUsageSummary>> = dailyUsageList
        .map { rows ->
            rows.groupBy { it.dateKey.take(7) }
                .entries
                .sortedByDescending { it.key }
                .map { (monthKey, items) ->
                    MonthlyUsageSummary(
                        monthKey = monthKey,
                        wifiBytes = items.sumOf { it.wifiBytes },
                        mobileBytes = items.sumOf { it.mobileBytes },
                        daysCount = items.size,
                    )
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    val recentSpeedTests: StateFlow<List<SpeedTestEntity>> =
        container.database.speedTestDao().observeRecentTests()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList(),
            )

    private val _topAppsState = MutableStateFlow(
        TopAppsUiState(hasUsagePermission = container.appDataUsageRepository.hasUsageStatsPermission()),
    )
    val topAppsState: StateFlow<TopAppsUiState> = _topAppsState.asStateFlow()

    private var speedTestJob: Job? = null

    init {
        refreshTopApps()
    }

    fun setTopAppsPeriod(period: DataLimitPeriod) {
        if (_topAppsState.value.selectedPeriod == period) return
        _topAppsState.update { it.copy(selectedPeriod = period) }
        refreshTopApps()
    }

    fun refreshTopApps() {
        viewModelScope.launch {
            val hasPerm = container.appDataUsageRepository.hasUsageStatsPermission()
            if (!hasPerm) {
                _topAppsState.update {
                    it.copy(hasUsagePermission = false, apps = emptyList(), isLoading = false)
                }
                return@launch
            }
            _topAppsState.update { it.copy(hasUsagePermission = true, isLoading = true) }
            val items = container.appDataUsageRepository.getTopApps(
                period = _topAppsState.value.selectedPeriod,
                limit = 5,
            )
            _topAppsState.update { it.copy(apps = items, isLoading = false) }
        }
    }

    fun openUsageAccessSettings() {
        runCatching {
            app.startActivity(container.appDataUsageRepository.buildUsageAccessSettingsIntent())
        }
    }

    fun setSpeedUnit(unit: SpeedUnit) {
        viewModelScope.launch {
            container.preferencesRepository.setSpeedUnit(unit)
        }
    }

    fun setLiveNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setLiveNotificationEnabled(enabled)
            if (enabled && DataAlertNotifier.hasNotificationPermission(app)) {
                SpeedMonitorService.start(app)
            } else if (!enabled) {
                SpeedMonitorService.stop(app)
            }
        }
    }

    fun startServiceIfPermitted() {
        if (preferences.value.liveNotificationEnabled && DataAlertNotifier.hasNotificationPermission(app)) {
            SpeedMonitorService.start(app)
        }
    }

    fun setShowUsageInNotification(show: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setShowUsageInNotification(show)
        }
    }

    fun setQuietWhenOffline(quiet: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setQuietWhenOffline(quiet)
        }
    }

    fun setStatusBarSpeedMode(mode: StatusBarSpeedMode) {
        viewModelScope.launch {
            container.preferencesRepository.setStatusBarSpeedMode(mode)
        }
    }

    fun setAutoStartOnBoot(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setAutoStartOnBoot(enabled)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            container.preferencesRepository.setThemeMode(mode)
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            container.preferencesRepository.setAppLanguage(language)
        }
    }

    fun setDataLimitEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setDataLimitEnabled(enabled)
        }
    }

    fun updateDataLimitConfig(
        limitBytes: Long,
        period: DataLimitPeriod,
        scope: DataLimitScope,
    ) {
        viewModelScope.launch {
            container.preferencesRepository.setDataLimitEnabled(true)
            container.preferencesRepository.updateDataLimitConfig(limitBytes, period, scope)
        }
    }

    fun resetAlertCycle() {
        viewModelScope.launch {
            container.preferencesRepository.resetAlertCycleKeys()
        }
    }

    fun resetSessionPeaks() {
        container.speedMonitorRepository.resetSessionPeaks()
    }

    fun clearUsageHistory() {
        viewModelScope.launch {
            container.database.dailyUsageDao().clearAll()
        }
    }

    fun clearSpeedTests() {
        viewModelScope.launch {
            container.database.speedTestDao().clearAll()
        }
    }

    fun startSpeedTest() {
        if (speedTestJob?.isActive == true) return
        val currentNetwork = liveState.value.networkType
        speedTestJob = viewModelScope.launch {
            container.activeSpeedTestEngine.runTest(currentNetwork)
        }
    }

    fun stopSpeedTest() {
        speedTestJob?.cancel()
        speedTestJob = null
        if (speedTestState.value.phase != SpeedTestPhase.COMPLETED) {
            container.activeSpeedTestEngine.resetToIdle()
        }
    }

    fun exitAppCompletely(onReadyToFinish: () -> Unit) {
        speedTestJob?.cancel()
        speedTestJob = null
        viewModelScope.launch {
            SpeedMonitorService.stop(app)
            container.speedMonitorRepository.prepareForExit()
            onReadyToFinish()
        }
    }
}
