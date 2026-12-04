package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.LiveSpeedState
import com.example.data.model.NetworkType
import com.example.data.model.UserPreferences
import com.example.data.monitor.DataAlertNotifier
import com.example.data.monitor.SpeedFormatter
import com.example.ui.components.DataLimitConfigDialog
import com.example.ui.components.DataQuotaCard
import com.example.ui.components.DualSpeedGauge
import com.example.ui.components.LiveWaveformChart
import com.example.ui.theme.TelemetryMonoFontFamily
import com.example.ui.theme.VioletVpn

@Composable
fun LiveMeterScreen(
    liveState: LiveSpeedState,
    preferences: UserPreferences,
    onToggleNotification: (Boolean) -> Unit,
    onUpdateDataLimit: (Long, com.example.data.model.DataLimitPeriod, com.example.data.model.DataLimitScope) -> Unit,
    onPermissionGranted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var hasNotifPermission by remember {
        mutableStateOf(DataAlertNotifier.hasNotificationPermission(context))
    }
    var showLimitDialog by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            onPermissionGranted()
        }
    }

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
            // Connection & Service Status Header
            item {
                ConnectionStatusHeader(
                    networkType = liveState.networkType,
                    linkSpeedMbps = liveState.linkSpeedMbps,
                    isServiceRunning = liveState.isServiceRunning,
                    liveNotifEnabled = preferences.liveNotificationEnabled,
                    onToggleNotif = {
                        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onToggleNotification(!preferences.liveNotificationEnabled)
                        }
                    },
                )
            }

            // Notification Permission Prompt on Android 13+ if denied/ungranted
            item {
                AnimatedVisibility(visible = !hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = stringResource(R.string.notification_permission_banner_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.notification_permission_banner_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                modifier = Modifier.testTag("grant_notification_permission_button"),
                            ) {
                                Text(stringResource(R.string.grant_permission))
                            }
                        }
                    }
                }
            }

            // Hero Gauge Card
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        DualSpeedGauge(
                            downloadBytesPerSec = liveState.downloadBytesPerSec,
                            uploadBytesPerSec = liveState.uploadBytesPerSec,
                            speedUnit = preferences.speedUnit,
                            isOnline = liveState.networkType != NetworkType.OFFLINE,
                        )
                    }
                }
            }

            // Side-by-side Download & Upload Live Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SpeedDetailCard(
                        title = stringResource(R.string.download_label),
                        icon = Icons.Default.ArrowDownward,
                        accentColor = MaterialTheme.colorScheme.primary,
                        currentSpeed = SpeedFormatter.formatSpeed(liveState.downloadBytesPerSec, preferences.speedUnit),
                        peakSpeed = SpeedFormatter.formatSpeed(liveState.peakDownloadBytesPerSec, preferences.speedUnit),
                        avgSpeed = SpeedFormatter.formatSpeed(liveState.avgDownloadBytesPerSec, preferences.speedUnit),
                        modifier = Modifier.weight(1f),
                    )
                    SpeedDetailCard(
                        title = stringResource(R.string.upload_label),
                        icon = Icons.Default.ArrowUpward,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        currentSpeed = SpeedFormatter.formatSpeed(liveState.uploadBytesPerSec, preferences.speedUnit),
                        peakSpeed = SpeedFormatter.formatSpeed(liveState.peakUploadBytesPerSec, preferences.speedUnit),
                        avgSpeed = SpeedFormatter.formatSpeed(liveState.avgUploadBytesPerSec, preferences.speedUnit),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Live 60s Waveform Chart
            item {
                LiveWaveformChart(
                    samples = liveState.samples,
                    speedUnit = preferences.speedUnit,
                )
            }

            // Today's Usage Summary Strip
            item {
                TodayUsageStrip(
                    todayWifiBytes = liveState.todayWifiBytes,
                    todayMobileBytes = liveState.todayMobileBytes,
                )
            }

            // Data Quota & 80%/100% Alert Progress Card
            item {
                DataQuotaCard(
                    quotaStatus = liveState.quotaStatus,
                    onEditClick = { showLimitDialog = true },
                )
            }
        }
    }

    if (showLimitDialog) {
        DataLimitConfigDialog(
            initialLimitBytes = preferences.dataLimitBytes,
            initialPeriod = preferences.dataLimitPeriod,
            initialScope = preferences.dataLimitScope,
            onDismiss = { showLimitDialog = false },
            onSave = { bytes, period, scope ->
                onUpdateDataLimit(bytes, period, scope)
                showLimitDialog = false
            },
        )
    }
}

@Composable
private fun ConnectionStatusHeader(
    networkType: NetworkType,
    linkSpeedMbps: Int?,
    isServiceRunning: Boolean,
    liveNotifEnabled: Boolean,
    onToggleNotif: () -> Unit,
) {
    val (label, icon, tint) = when (networkType) {
        NetworkType.WIFI -> Triple(stringResource(R.string.status_connected_wifi), Icons.Default.Wifi, MaterialTheme.colorScheme.primary)
        NetworkType.CELLULAR -> Triple(stringResource(R.string.status_connected_cellular), Icons.Default.CellTower, MaterialTheme.colorScheme.tertiary)
        NetworkType.ETHERNET -> Triple(stringResource(R.string.status_connected_ethernet), Icons.Default.SettingsEthernet, MaterialTheme.colorScheme.secondary)
        NetworkType.VPN -> Triple(stringResource(R.string.status_connected_vpn), Icons.Default.VpnLock, VioletVpn)
        NetworkType.OFFLINE -> Triple(stringResource(R.string.status_disconnected), Icons.Default.WifiOff, MaterialTheme.colorScheme.error)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(50),
            tonalElevation = 2.dp,
            modifier = Modifier.weight(1f, fill = false),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(tint, CircleShape),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (linkSpeedMbps != null && networkType != NetworkType.OFFLINE) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = "$linkSpeedMbps Mbps Link",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        val activeNotif = isServiceRunning || liveNotifEnabled
        val activeColor = MaterialTheme.colorScheme.secondary
        Surface(
            color = if (activeNotif) activeColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .testTag("toggle_live_notification_pill")
                .clickable(onClick = onToggleNotif),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (activeNotif) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                    contentDescription = if (activeNotif) {
                        stringResource(R.string.toggle_notification_off)
                    } else {
                        stringResource(R.string.toggle_notification_on)
                    },
                    tint = if (activeNotif) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (activeNotif) "إشعار نشط" else "إشعار متوقف",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (activeNotif) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SpeedDetailCard(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    currentSpeed: String,
    peakSpeed: String,
    avgSpeed: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = accentColor.copy(alpha = 0.15f),
                    shape = CircleShape,
                    modifier = Modifier.size(28.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = currentSpeed,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = TelemetryMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = accentColor,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.peak_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = peakSpeed,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.avg_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = avgSpeed,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayUsageStrip(
    todayWifiBytes: Long,
    todayMobileBytes: Long,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Router,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.today_usage_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                UsageMiniStat(
                    label = stringResource(R.string.wifi_label),
                    value = SpeedFormatter.formatDataSize(todayWifiBytes),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                UsageMiniStat(
                    label = stringResource(R.string.mobile_label),
                    value = SpeedFormatter.formatDataSize(todayMobileBytes),
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f),
                )
                UsageMiniStat(
                    label = stringResource(R.string.total_label),
                    value = SpeedFormatter.formatDataSize(todayWifiBytes + todayMobileBytes),
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun UsageMiniStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = TelemetryMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = color,
            )
        }
    }
}
