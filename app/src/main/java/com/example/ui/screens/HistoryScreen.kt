package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DailyUsageEntity
import com.example.data.model.DataLimitPeriod
import com.example.data.model.DataLimitScope
import com.example.data.model.LiveSpeedState
import com.example.data.model.UserPreferences
import com.example.data.monitor.AppDataUsageItem
import com.example.data.monitor.SpeedFormatter
import com.example.ui.MonthlyUsageSummary
import com.example.ui.TopAppsUiState
import com.example.ui.components.DailyUsageBarChart
import com.example.ui.components.DataLimitConfigDialog
import com.example.ui.components.DataQuotaCard
import com.example.ui.theme.TelemetryMonoFontFamily

@Composable
fun HistoryScreen(
    liveState: LiveSpeedState,
    preferences: UserPreferences,
    dailyUsageList: List<DailyUsageEntity>,
    monthlySummaryList: List<MonthlyUsageSummary>,
    topAppsState: TopAppsUiState,
    onSelectTopAppsPeriod: (DataLimitPeriod) -> Unit,
    onRefreshTopApps: () -> Unit,
    onGrantUsagePermission: () -> Unit,
    onUpdateDataLimit: (Long, DataLimitPeriod, DataLimitScope) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showMonthlyTab by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showLimitDialog by remember { mutableStateOf(false) }

    val todayTotal = liveState.todayWifiBytes + liveState.todayMobileBytes
    val last7Total = remember(dailyUsageList) {
        dailyUsageList.take(7).sumOf { it.totalBytes }
    }
    val monthTotal = liveState.monthWifiBytes + liveState.monthMobileBytes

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (dailyUsageList.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.testTag("clear_usage_history_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.clear_history),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            // Summary KPI Cards: Today, 7 Days, This Month
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SummaryPeriodCard(
                        title = stringResource(R.string.summary_today),
                        value = SpeedFormatter.formatShortDataSize(todayTotal),
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    SummaryPeriodCard(
                        title = stringResource(R.string.summary_7days),
                        value = SpeedFormatter.formatShortDataSize(last7Total),
                        accent = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f),
                    )
                    SummaryPeriodCard(
                        title = "هذا الشهر",
                        value = SpeedFormatter.formatShortDataSize(monthTotal),
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Data Limit Progress Card
            item {
                DataQuotaCard(
                    quotaStatus = liveState.quotaStatus,
                    onEditClick = { showLimitDialog = true },
                )
            }

            // Daily Stacked Bar Chart
            item {
                val dailyLimit = if (preferences.dataLimitEnabled && preferences.dataLimitPeriod == DataLimitPeriod.DAILY) {
                    preferences.dataLimitBytes
                } else {
                    null
                }
                DailyUsageBarChart(
                    dailyItems = dailyUsageList,
                    dailyLimitBytes = dailyLimit,
                )
            }

            // Top 5 Most Data-Consuming Apps (Today / Month)
            item {
                TopConsumingAppsCard(
                    state = topAppsState,
                    onSelectPeriod = onSelectTopAppsPeriod,
                    onRefresh = onRefreshTopApps,
                    onGrantPermission = onGrantUsagePermission,
                )
            }

            // Toggle between Daily Log & Monthly Log
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilterChip(
                        selected = !showMonthlyTab,
                        onClick = { showMonthlyTab = false },
                        label = { Text("السجل اليومي") },
                        modifier = Modifier.testTag("daily_log_chip"),
                    )
                    FilterChip(
                        selected = showMonthlyTab,
                        onClick = { showMonthlyTab = true },
                        label = { Text("السجل الشهري") },
                        modifier = Modifier.testTag("monthly_log_chip"),
                    )
                }
            }

            if (!showMonthlyTab) {
                if (dailyUsageList.isEmpty()) {
                    item { EmptyHistoryCard() }
                } else {
                    item { TableHeaderRow(dateColumnTitle = stringResource(R.string.col_date)) }
                    items(dailyUsageList, key = { it.dateKey }) { row ->
                        UsageTableRow(
                            label = SpeedFormatter.formatArabicDateLabel(row.dateKey),
                            wifiBytes = row.wifiBytes,
                            mobileBytes = row.mobileBytes,
                        )
                    }
                }
            } else {
                if (monthlySummaryList.isEmpty()) {
                    item { EmptyHistoryCard() }
                } else {
                    item { TableHeaderRow(dateColumnTitle = "الشهر") }
                    items(monthlySummaryList, key = { it.monthKey }) { month ->
                        UsageTableRow(
                            label = "${SpeedFormatter.formatArabicMonthLabel(month.monthKey)} (${month.daysCount} يوم)",
                            wifiBytes = month.wifiBytes,
                            mobileBytes = month.mobileBytes,
                        )
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.clear_history_confirm_title)) },
            text = { Text(stringResource(R.string.clear_history_confirm_msg)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearHistory()
                        showClearDialog = false
                    },
                    modifier = Modifier.testTag("confirm_clear_history_button"),
                ) {
                    Text(stringResource(R.string.confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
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
private fun TopConsumingAppsCard(
    state: TopAppsUiState,
    onSelectPeriod: (DataLimitPeriod) -> Unit,
    onRefresh: () -> Unit,
    onGrantPermission: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Apps,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "أكثر ٥ تطبيقات استهلاكاً",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                if (state.hasUsagePermission) {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("refresh_top_apps_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "تحديث استهلاك التطبيقات",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.selectedPeriod == DataLimitPeriod.DAILY,
                    onClick = { onSelectPeriod(DataLimitPeriod.DAILY) },
                    label = { Text("اليوم") },
                    modifier = Modifier.testTag("top_apps_daily_chip"),
                )
                FilterChip(
                    selected = state.selectedPeriod == DataLimitPeriod.MONTHLY,
                    onClick = { onSelectPeriod(DataLimitPeriod.MONTHLY) },
                    label = { Text("هذا الشهر") },
                    modifier = Modifier.testTag("top_apps_monthly_chip"),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!state.hasUsagePermission) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "مطلوب صلاحية الوصول لبيانات الاستخدام",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "اسمح للتطبيق بقراءة إحصائيات الاستخدام من إعدادات النظام لعرض أكثر ٥ تطبيقات استهلاكاً للإنترنت.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onGrantPermission,
                            modifier = Modifier.testTag("grant_usage_access_button"),
                        ) {
                            Text("منح صلاحية الاستخدام")
                        }
                    }
                }
            } else if (state.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            } else if (state.apps.isEmpty()) {
                Text(
                    text = "لا توجد بيانات استهلاك مسجلة للتطبيقات في هذه الفترة بعد.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                val maxBytes = state.apps.maxOf { it.totalBytes }.coerceAtLeast(1L)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    state.apps.forEachIndexed { index, app ->
                        TopAppUsageRow(
                            rank = index + 1,
                            item = app,
                            maxBytes = maxBytes,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopAppUsageRow(
    rank: Int,
    item: AppDataUsageItem,
    maxBytes: Long,
) {
    val ratio = (item.totalBytes.toFloat() / maxBytes.toFloat()).coerceIn(0.04f, 1f)
    val accent = when (rank) {
        1 -> MaterialTheme.colorScheme.primary
        2 -> MaterialTheme.colorScheme.secondary
        3 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = accent.copy(alpha = 0.16f),
            modifier = Modifier.size(24.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "$rank",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        if (item.icon != null) {
            Image(
                bitmap = item.icon,
                contentDescription = item.appName,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
        } else {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Apps,
                        contentDescription = item.appName,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.appName,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = SpeedFormatter.formatShortDataSize(item.totalBytes),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = TelemetryMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = accent,
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )

            Spacer(modifier = Modifier.height(3.dp))

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = "Wi-Fi: ${SpeedFormatter.formatShortDataSize(item.wifiBytes)}  •  Mobile: ${SpeedFormatter.formatShortDataSize(item.mobileBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SummaryPeriodCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(6.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = TelemetryMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = accent,
                )
            }
        }
    }
}

@Composable
private fun TableHeaderRow(dateColumnTitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = dateColumnTitle,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1.3f),
        )
        Text(
            text = stringResource(R.string.col_wifi),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.col_mobile),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.col_total),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun UsageTableRow(
    label: String,
    wifiBytes: Long,
    mobileBytes: Long,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1.3f),
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = SpeedFormatter.formatShortDataSize(wifiBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = SpeedFormatter.formatShortDataSize(mobileBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = SpeedFormatter.formatShortDataSize(wifiBytes + mobileBytes),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun EmptyHistoryCard() {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Default.BarChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(34.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.empty_history_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.empty_history_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
