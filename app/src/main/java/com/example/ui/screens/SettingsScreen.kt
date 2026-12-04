package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.AppThemeMode
import com.example.data.model.DataLimitPeriod
import com.example.data.model.DataLimitScope
import com.example.data.model.QuotaStatus
import com.example.data.model.SpeedUnit
import com.example.data.model.StatusBarSpeedMode
import com.example.data.model.UserPreferences
import com.example.data.monitor.DataAlertNotifier
import com.example.data.monitor.SpeedFormatter
import com.example.ui.components.DataLimitConfigDialog
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    quotaStatus: QuotaStatus,
    snackbarHostState: SnackbarHostState,
    onSetSpeedUnit: (SpeedUnit) -> Unit,
    onSetLiveNotification: (Boolean) -> Unit,
    onSetShowUsageInNotif: (Boolean) -> Unit,
    onSetQuietWhenOffline: (Boolean) -> Unit,
    onSetStatusBarSpeedMode: (StatusBarSpeedMode) -> Unit,
    onSetAutoStartOnBoot: (Boolean) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetAppLanguage: (AppLanguage) -> Unit,
    onSetDataLimitEnabled: (Boolean) -> Unit,
    onUpdateDataLimitConfig: (Long, DataLimitPeriod, DataLimitScope) -> Unit,
    onResetAlertCycle: () -> Unit,
    onResetSessionPeaks: () -> Unit,
    onExitApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showLimitDialog by remember { mutableStateOf(false) }
    var showDeveloperDialog by remember { mutableStateOf(false) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onSetLiveNotification(true)
        }
    }

    val peaksResetMsg = stringResource(R.string.session_peaks_reset_done)
    val alertCycleResetMsg = stringResource(R.string.alert_cycle_reset_done)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            // Section 1: Data Usage Limit & 80%/100% Alerts
            item {
                SettingsCard(title = stringResource(R.string.section_data_limit)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.pref_data_limit_enable),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = stringResource(R.string.pref_data_limit_enable_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = preferences.dataLimitEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && !DataAlertNotifier.hasNotificationPermission(context) &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                ) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                onSetDataLimitEnabled(enabled)
                            },
                            modifier = Modifier.testTag("switch_data_limit_enabled"),
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))

                    val periodLabel = if (preferences.dataLimitPeriod == DataLimitPeriod.DAILY) {
                        stringResource(R.string.period_daily)
                    } else {
                        stringResource(R.string.period_monthly)
                    }
                    val scopeLabel = if (preferences.dataLimitScope == DataLimitScope.MOBILE_ONLY) {
                        stringResource(R.string.scope_mobile_only)
                    } else {
                        stringResource(R.string.scope_all_data)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.current_limit_format, periodLabel, scopeLabel),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = "${SpeedFormatter.formatDataSize(quotaStatus.usedBytes)} / ${SpeedFormatter.formatDataSize(preferences.dataLimitBytes)} (${quotaStatus.percentage}%)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        Button(
                            onClick = { showLimitDialog = true },
                            modifier = Modifier.testTag("settings_edit_data_limit_button"),
                        ) {
                            Text(stringResource(R.string.edit_limit))
                        }
                    }

                    if (preferences.dataLimitEnabled && (quotaStatus.alert80Triggered || quotaStatus.alert100Triggered)) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                onResetAlertCycle()
                                scope.launch {
                                    snackbarHostState.showSnackbar(alertCycleResetMsg)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reset_alert_cycle_button"),
                        ) {
                            Text(stringResource(R.string.reset_alert_cycle))
                        }
                    }
                }
            }

            // Section 2: Live Status Bar Notification
            item {
                SettingsCard(title = stringResource(R.string.section_notification)) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.pref_live_notif),
                        subtitle = stringResource(R.string.pref_live_notif_desc),
                        checked = preferences.liveNotificationEnabled,
                        testTag = "switch_live_notification",
                        onCheckedChange = { enabled ->
                            if (enabled && !DataAlertNotifier.hasNotificationPermission(context) &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                            ) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onSetLiveNotification(enabled)
                            }
                        },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.pref_show_usage_in_notif),
                        subtitle = stringResource(R.string.pref_show_usage_in_notif_desc),
                        checked = preferences.showUsageInNotification,
                        testTag = "switch_show_usage_notif",
                        onCheckedChange = onSetShowUsageInNotif,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.pref_hide_when_offline),
                        subtitle = stringResource(R.string.pref_hide_when_offline_desc),
                        checked = preferences.quietWhenOffline,
                        testTag = "switch_quiet_offline",
                        onCheckedChange = onSetQuietWhenOffline,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.pref_auto_start_boot),
                        subtitle = stringResource(R.string.pref_auto_start_boot_desc),
                        checked = preferences.autoStartOnBoot,
                        testTag = "switch_auto_start_boot",
                        onCheckedChange = onSetAutoStartOnBoot,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    Text(
                        text = stringResource(R.string.statusbar_speed_mode_title),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = preferences.statusBarSpeedMode == StatusBarSpeedMode.DOWNLOAD_ONLY,
                            onClick = { onSetStatusBarSpeedMode(StatusBarSpeedMode.DOWNLOAD_ONLY) },
                            label = { Text(stringResource(R.string.statusbar_mode_download)) },
                            modifier = Modifier.testTag("statusbar_download_chip"),
                        )
                        FilterChip(
                            selected = preferences.statusBarSpeedMode == StatusBarSpeedMode.TOTAL_COMBINED,
                            onClick = { onSetStatusBarSpeedMode(StatusBarSpeedMode.TOTAL_COMBINED) },
                            label = { Text(stringResource(R.string.statusbar_mode_total)) },
                            modifier = Modifier.testTag("statusbar_total_chip"),
                        )
                    }
                }
            }

            // Section 3: Measurement Units
            item {
                SettingsCard(title = stringResource(R.string.section_units)) {
                    RadioOptionRow(
                        title = stringResource(R.string.unit_bytes),
                        selected = preferences.speedUnit == SpeedUnit.BYTES_PER_SEC,
                        testTag = "unit_bytes_option",
                        onClick = { onSetSpeedUnit(SpeedUnit.BYTES_PER_SEC) },
                    )
                    RadioOptionRow(
                        title = stringResource(R.string.unit_bits),
                        selected = preferences.speedUnit == SpeedUnit.BITS_PER_SEC,
                        testTag = "unit_bits_option",
                        onClick = { onSetSpeedUnit(SpeedUnit.BITS_PER_SEC) },
                    )
                }
            }

            // Section 4: Theme Appearance
            item {
                SettingsCard(title = stringResource(R.string.section_appearance)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = preferences.themeMode == AppThemeMode.DARK,
                            onClick = { onSetThemeMode(AppThemeMode.DARK) },
                            label = { Text(stringResource(R.string.theme_dark)) },
                            modifier = Modifier.testTag("theme_dark_chip"),
                        )
                        FilterChip(
                            selected = preferences.themeMode == AppThemeMode.LIGHT,
                            onClick = { onSetThemeMode(AppThemeMode.LIGHT) },
                            label = { Text(stringResource(R.string.theme_light)) },
                            modifier = Modifier.testTag("theme_light_chip"),
                        )
                        FilterChip(
                            selected = preferences.themeMode == AppThemeMode.SYSTEM,
                            onClick = { onSetThemeMode(AppThemeMode.SYSTEM) },
                            label = { Text(stringResource(R.string.theme_auto_short)) },
                            modifier = Modifier.testTag("theme_system_chip"),
                        )
                    }
                }
            }

            // Section 5: App Language
            item {
                SettingsCard(title = stringResource(R.string.section_language)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.section_language),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    RadioOptionRow(
                        title = stringResource(R.string.lang_arabic),
                        selected = preferences.appLanguage == AppLanguage.ARABIC,
                        testTag = "lang_arabic_option",
                        onClick = {
                            if (preferences.appLanguage != AppLanguage.ARABIC) {
                                onSetAppLanguage(AppLanguage.ARABIC)
                            }
                        },
                    )
                    RadioOptionRow(
                        title = stringResource(R.string.lang_english),
                        selected = preferences.appLanguage == AppLanguage.ENGLISH,
                        testTag = "lang_english_option",
                        onClick = {
                            if (preferences.appLanguage != AppLanguage.ENGLISH) {
                                onSetAppLanguage(AppLanguage.ENGLISH)
                            }
                        },
                    )
                }
            }

            // Section 6: About Developer
            item {
                SettingsCard(title = stringResource(R.string.section_developer)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("about_developer_row")
                            .clickable { showDeveloperDialog = true }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.pref_developer_info),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    text = stringResource(R.string.pref_developer_info_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Section 7: Reset Session Peaks
            item {
                OutlinedButton(
                    onClick = {
                        onResetSessionPeaks()
                        scope.launch {
                            snackbarHostState.showSnackbar(peaksResetMsg)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reset_session_peaks_button"),
                ) {
                    Text(stringResource(R.string.reset_session_peaks))
                }
            }

            // Section 8: Exit App Completely
            item {
                SettingsCard(title = stringResource(R.string.section_exit_app)) {
                    Text(
                        text = stringResource(R.string.exit_app_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { showExitConfirmDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exit_app_completely_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.exit_app_title),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }

    if (showLimitDialog) {
        DataLimitConfigDialog(
            initialLimitBytes = preferences.dataLimitBytes,
            initialPeriod = preferences.dataLimitPeriod,
            initialScope = preferences.dataLimitScope,
            onDismiss = { showLimitDialog = false },
            onSave = { bytes, period, scopeChoice ->
                onUpdateDataLimitConfig(bytes, period, scopeChoice)
                showLimitDialog = false
            },
        )
    }

    if (showDeveloperDialog) {
        val websiteUrl = stringResource(R.string.developer_website)
        val openWebsite = {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(websiteUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
            Unit
        }

        AlertDialog(
            onDismissRequest = { showDeveloperDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.developer_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Text(
                            text = stringResource(R.string.developer_name_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.developer_name),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column {
                        Text(
                            text = stringResource(R.string.developer_website_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = websiteUrl,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.primary,
                                    textDecoration = TextDecoration.Underline,
                                    fontWeight = FontWeight.Medium,
                                ),
                                modifier = Modifier
                                    .testTag("developer_website_link")
                                    .clickable { openWebsite() },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = openWebsite,
                    modifier = Modifier.testTag("visit_developer_website_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.open_website))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeveloperDialog = false },
                    modifier = Modifier.testTag("close_developer_dialog_button"),
                ) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }

    if (showExitConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showExitConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.exit_app_confirm_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.exit_app_confirm_msg),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirmDialog = false
                        onExitApp()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("confirm_exit_app_button"),
                ) {
                    Text(stringResource(R.string.exit_app_confirm_btn))
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirmDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun RadioOptionRow(
    title: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}
