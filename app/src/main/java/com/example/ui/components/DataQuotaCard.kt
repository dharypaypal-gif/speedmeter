package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DataLimitPeriod
import com.example.data.model.DataLimitScope
import com.example.data.model.QuotaStatus
import com.example.data.monitor.SpeedFormatter
import com.example.ui.theme.TelemetryMonoFontFamily

@Composable
fun DataQuotaCard(
    quotaStatus: QuotaStatus,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = when {
        !quotaStatus.enabled -> MaterialTheme.colorScheme.primary
        quotaStatus.isExceeded100 -> MaterialTheme.colorScheme.error
        quotaStatus.isWarning80 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.secondary
    }

    val animatedProgress by animateFloatAsState(
        targetValue = if (quotaStatus.enabled) quotaStatus.ratio.coerceIn(0f, 1f) else 0f,
        label = "quotaProgressAnim",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (quotaStatus.isWarning80 || quotaStatus.isExceeded100) {
                            Icons.Default.Warning
                        } else {
                            Icons.Default.NotificationsActive
                        },
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "حد استهلاك البيانات",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.testTag("edit_data_limit_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "تعديل حد البيانات",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (!quotaStatus.enabled) {
                Text(
                    text = "اضبط حداً أقصى ليصلك إشعار فوري عند بلوغ 80% أو 100% من باقتك.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onEditClick,
                    modifier = Modifier.testTag("setup_data_limit_button"),
                ) {
                    Text(text = "ضبط حد الاستهلاك")
                }
            } else {
                val periodText = if (quotaStatus.period == DataLimitPeriod.DAILY) "يومي" else "شهري"
                val scopeText = if (quotaStatus.scope == DataLimitScope.MOBILE_ONLY) "بيانات الهاتف" else "الكل (Wi-Fi + الهاتف)"

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "$periodText • $scopeText",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "${quotaStatus.percentage}%",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = TelemetryMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = accentColor,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50)),
                    color = accentColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "${SpeedFormatter.formatDataSize(quotaStatus.usedBytes)} / ${SpeedFormatter.formatDataSize(quotaStatus.limitBytes)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = TelemetryMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    when {
                        quotaStatus.isExceeded100 -> {
                            Surface(
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50),
                            ) {
                                Text(
                                    text = "تجاوزت الحد 100%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                        quotaStatus.isWarning80 -> {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50),
                            ) {
                                Text(
                                    text = "تنبيه 80%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                        else -> {
                            Text(
                                text = "تنبيه عند 80% و 100%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DataLimitConfigDialog(
    initialLimitBytes: Long,
    initialPeriod: DataLimitPeriod,
    initialScope: DataLimitScope,
    onDismiss: () -> Unit,
    onSave: (limitBytes: Long, period: DataLimitPeriod, scope: DataLimitScope) -> Unit,
) {
    val initialInGb = initialLimitBytes >= 1024L * 1024L * 1024L
    var useGbUnit by remember { mutableStateOf(initialInGb) }
    var amountText by remember {
        val value = if (initialInGb) {
            initialLimitBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
        } else {
            initialLimitBytes.toDouble() / (1024.0 * 1024.0)
        }
        val clean = if (value % 1.0 == 0.0) value.toLong().toString() else String.format(java.util.Locale.US, "%.1f", value)
        mutableStateOf(clean)
    }
    var selectedPeriod by remember { mutableStateOf(initialPeriod) }
    var selectedScope by remember { mutableStateOf(initialScope) }

    val presets = listOf(
        "500 MB" to (500L * 1024L * 1024L),
        "1 GB" to (1L * 1024L * 1024L * 1024L),
        "2 GB" to (2L * 1024L * 1024L * 1024L),
        "5 GB" to (5L * 1024L * 1024L * 1024L),
        "10 GB" to (10L * 1024L * 1024L * 1024L),
        "30 GB" to (30L * 1024L * 1024L * 1024L),
    )

    val parsedBytes = remember(amountText, useGbUnit) {
        val num = amountText.toDoubleOrNull() ?: 0.0
        val multiplier = if (useGbUnit) 1024.0 * 1024.0 * 1024.0 else 1024.0 * 1024.0
        (num * multiplier).toLong()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "ضبط حد استهلاك البيانات",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "يرسل التطبيق إشعار تنبيه تلقائياً عند بلوغ 80% وإشعار تحذير عند 100% من الحد.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    text = "اختر قيمة سريعة أو أدخل حداً مخصصاً:",
                    style = MaterialTheme.typography.labelLarge,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    presets.forEach { (label, bytes) ->
                        FilterChip(
                            selected = parsedBytes == bytes,
                            onClick = {
                                if (bytes >= 1024L * 1024L * 1024L) {
                                    useGbUnit = true
                                    amountText = (bytes / (1024L * 1024L * 1024L)).toString()
                                } else {
                                    useGbUnit = false
                                    amountText = (bytes / (1024L * 1024L)).toString()
                                }
                            },
                            label = { Text(label) },
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { input ->
                            if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                                amountText = input
                            }
                        },
                        label = { Text("الحد الأقصى") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("data_limit_input"),
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(
                            selected = useGbUnit,
                            onClick = { useGbUnit = true },
                            label = { Text("GB") },
                        )
                        FilterChip(
                            selected = !useGbUnit,
                            onClick = { useGbUnit = false },
                            label = { Text("MB") },
                        )
                    }
                }

                Text(
                    text = "دورة الاحتساب:",
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedPeriod == DataLimitPeriod.DAILY,
                        onClick = { selectedPeriod = DataLimitPeriod.DAILY },
                        label = { Text("يومي") },
                        modifier = Modifier.testTag("period_daily_chip"),
                    )
                    FilterChip(
                        selected = selectedPeriod == DataLimitPeriod.MONTHLY,
                        onClick = { selectedPeriod = DataLimitPeriod.MONTHLY },
                        label = { Text("شهري") },
                        modifier = Modifier.testTag("period_monthly_chip"),
                    )
                }

                Text(
                    text = "نطاق المراقبة:",
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedScope == DataLimitScope.MOBILE_ONLY,
                        onClick = { selectedScope = DataLimitScope.MOBILE_ONLY },
                        label = { Text("بيانات الهاتف") },
                        modifier = Modifier.testTag("scope_mobile_chip"),
                    )
                    FilterChip(
                        selected = selectedScope == DataLimitScope.ALL_DATA,
                        onClick = { selectedScope = DataLimitScope.ALL_DATA },
                        label = { Text("Wi-Fi + الهاتف") },
                        modifier = Modifier.testTag("scope_all_chip"),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = parsedBytes >= 1024L * 1024L,
                onClick = {
                    onSave(parsedBytes, selectedPeriod, selectedScope)
                },
                modifier = Modifier.testTag("save_data_limit_button"),
            ) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
