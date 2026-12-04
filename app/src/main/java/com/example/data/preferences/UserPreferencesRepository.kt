package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.AppThemeMode
import com.example.data.model.DataLimitPeriod
import com.example.data.model.DataLimitScope
import com.example.data.model.SpeedUnit
import com.example.data.model.StatusBarSpeedMode
import com.example.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "speed_meter_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val SPEED_UNIT = stringPreferencesKey("speed_unit")
        val LIVE_NOTIFICATION = booleanPreferencesKey("live_notification")
        val SHOW_USAGE_IN_NOTIF = booleanPreferencesKey("show_usage_in_notif")
        val QUIET_WHEN_OFFLINE = booleanPreferencesKey("quiet_when_offline")
        val STATUS_BAR_MODE = stringPreferencesKey("status_bar_mode")
        val AUTO_START_BOOT = booleanPreferencesKey("auto_start_boot")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val DATA_LIMIT_ENABLED = booleanPreferencesKey("data_limit_enabled")
        val DATA_LIMIT_BYTES = longPreferencesKey("data_limit_bytes")
        val DATA_LIMIT_PERIOD = stringPreferencesKey("data_limit_period")
        val DATA_LIMIT_SCOPE = stringPreferencesKey("data_limit_scope")
        val ALERT_80_CYCLE_KEY = stringPreferencesKey("alert_80_cycle_key")
        val ALERT_100_CYCLE_KEY = stringPreferencesKey("alert_100_cycle_key")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            speedUnit = prefs[Keys.SPEED_UNIT]?.let { runCatching { SpeedUnit.valueOf(it) }.getOrNull() }
                ?: SpeedUnit.BYTES_PER_SEC,
            liveNotificationEnabled = prefs[Keys.LIVE_NOTIFICATION] ?: true,
            showUsageInNotification = prefs[Keys.SHOW_USAGE_IN_NOTIF] ?: true,
            quietWhenOffline = prefs[Keys.QUIET_WHEN_OFFLINE] ?: false,
            statusBarSpeedMode = prefs[Keys.STATUS_BAR_MODE]?.let { runCatching { StatusBarSpeedMode.valueOf(it) }.getOrNull() }
                ?: StatusBarSpeedMode.DOWNLOAD_ONLY,
            autoStartOnBoot = prefs[Keys.AUTO_START_BOOT] ?: true,
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.DARK,
            appLanguage = prefs[Keys.APP_LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.ARABIC,
            dataLimitEnabled = prefs[Keys.DATA_LIMIT_ENABLED] ?: false,
            dataLimitBytes = prefs[Keys.DATA_LIMIT_BYTES] ?: (2L * 1024L * 1024L * 1024L),
            dataLimitPeriod = prefs[Keys.DATA_LIMIT_PERIOD]?.let { runCatching { DataLimitPeriod.valueOf(it) }.getOrNull() }
                ?: DataLimitPeriod.DAILY,
            dataLimitScope = prefs[Keys.DATA_LIMIT_SCOPE]?.let { runCatching { DataLimitScope.valueOf(it) }.getOrNull() }
                ?: DataLimitScope.MOBILE_ONLY,
            alert80CycleKey = prefs[Keys.ALERT_80_CYCLE_KEY] ?: "",
            alert100CycleKey = prefs[Keys.ALERT_100_CYCLE_KEY] ?: "",
        )
    }

    suspend fun setSpeedUnit(unit: SpeedUnit) {
        context.dataStore.edit { it[Keys.SPEED_UNIT] = unit.name }
    }

    suspend fun setLiveNotificationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LIVE_NOTIFICATION] = enabled }
    }

    suspend fun setShowUsageInNotification(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_USAGE_IN_NOTIF] = show }
    }

    suspend fun setQuietWhenOffline(quiet: Boolean) {
        context.dataStore.edit { it[Keys.QUIET_WHEN_OFFLINE] = quiet }
    }

    suspend fun setStatusBarSpeedMode(mode: StatusBarSpeedMode) {
        context.dataStore.edit { it[Keys.STATUS_BAR_MODE] = mode.name }
    }

    suspend fun setAutoStartOnBoot(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_START_BOOT] = enabled }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        LocaleHelper.saveLanguageSync(context, language)
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setDataLimitEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DATA_LIMIT_ENABLED] = enabled }
    }

    suspend fun updateDataLimitConfig(
        limitBytes: Long,
        period: DataLimitPeriod,
        scope: DataLimitScope,
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DATA_LIMIT_BYTES] = limitBytes.coerceAtLeast(1024L * 1024L)
            prefs[Keys.DATA_LIMIT_PERIOD] = period.name
            prefs[Keys.DATA_LIMIT_SCOPE] = scope.name
            // Reset alert keys so new limit/period/scope can trigger cleanly if needed
            prefs[Keys.ALERT_80_CYCLE_KEY] = ""
            prefs[Keys.ALERT_100_CYCLE_KEY] = ""
        }
    }

    suspend fun markAlert80Sent(cycleKey: String) {
        context.dataStore.edit { it[Keys.ALERT_80_CYCLE_KEY] = cycleKey }
    }

    suspend fun markAlert100Sent(cycleKey: String) {
        context.dataStore.edit {
            it[Keys.ALERT_80_CYCLE_KEY] = cycleKey
            it[Keys.ALERT_100_CYCLE_KEY] = cycleKey
        }
    }

    suspend fun resetAlertCycleKeys() {
        context.dataStore.edit {
            it[Keys.ALERT_80_CYCLE_KEY] = ""
            it[Keys.ALERT_100_CYCLE_KEY] = ""
        }
    }
}
