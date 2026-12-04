package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SpeedTestEntity
import com.example.data.model.SpeedTestPhase
import com.example.data.model.SpeedTestState
import com.example.data.model.SpeedUnit
import com.example.data.monitor.SpeedFormatter
import com.example.ui.theme.TelemetryMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SpeedTestScreen(
    testState: SpeedTestState,
    speedUnit: SpeedUnit,
    recentTests: List<SpeedTestEntity>,
    onStartTest: () -> Unit,
    onStopTest: () -> Unit,
    onClearTests: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRunning = testState.phase in listOf(
        SpeedTestPhase.PING,
        SpeedTestPhase.DOWNLOAD,
        SpeedTestPhase.UPLOAD,
    )

    val phaseText = when (testState.phase) {
        SpeedTestPhase.IDLE -> stringResource(R.string.phase_idle)
        SpeedTestPhase.PING -> stringResource(R.string.phase_ping)
        SpeedTestPhase.DOWNLOAD -> stringResource(R.string.phase_download)
        SpeedTestPhase.UPLOAD -> stringResource(R.string.phase_upload)
        SpeedTestPhase.COMPLETED -> stringResource(R.string.phase_done)
        SpeedTestPhase.ERROR -> testState.errorMessage ?: stringResource(R.string.phase_error)
    }

    val animatedProgress by animateFloatAsState(
        targetValue = testState.progress.coerceIn(0f, 1f),
        label = "speedTestProgress",
    )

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
                Column {
                    Text(
                        text = stringResource(R.string.speed_test_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.speed_test_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val primaryAccent = MaterialTheme.colorScheme.primary
                        val secondaryAccent = MaterialTheme.colorScheme.secondary
                        val gaugeColor = when (testState.phase) {
                            SpeedTestPhase.UPLOAD -> secondaryAccent
                            SpeedTestPhase.ERROR -> MaterialTheme.colorScheme.error
                            SpeedTestPhase.PING -> MaterialTheme.colorScheme.tertiary
                            else -> primaryAccent
                        }

                        val displayParts = SpeedFormatter.formatSpeedParts(
                            when (testState.phase) {
                                SpeedTestPhase.COMPLETED -> testState.downloadBytesPerSec
                                else -> testState.currentSpeedBytesPerSec
                            },
                            speedUnit,
                        )

                        Box(
                            modifier = Modifier.size(210.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 14.dp.toPx()
                                val inset = stroke / 2f + 8.dp.toPx()
                                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                                val topLeft = Offset(inset, inset)

                                drawArc(
                                    color = trackColor,
                                    startAngle = 140f,
                                    sweepAngle = 260f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                                )
                                if (animatedProgress > 0.01f) {
                                    drawArc(
                                        brush = Brush.sweepGradient(
                                            0.0f to primaryAccent,
                                            0.5f to gaugeColor,
                                            1.0f to secondaryAccent,
                                        ),
                                        startAngle = 140f,
                                        sweepAngle = 260f * animatedProgress,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = displayParts.number,
                                        style = MaterialTheme.typography.displayMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = displayParts.unit,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = TelemetryMonoFontFamily,
                                        ),
                                        color = gaugeColor,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = phaseText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (testState.phase == SpeedTestPhase.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = { if (isRunning) onStopTest() else onStartTest() },
                            colors = if (isRunning) {
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                )
                            } else {
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                )
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(50.dp)
                                .testTag("speed_test_action_button"),
                        ) {
                            Icon(
                                imageVector = when {
                                    isRunning -> Icons.Default.Stop
                                    testState.phase == SpeedTestPhase.COMPLETED -> Icons.Default.Refresh
                                    else -> Icons.Default.PlayArrow
                                },
                                contentDescription = null,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    isRunning -> stringResource(R.string.stop_test)
                                    testState.phase == SpeedTestPhase.COMPLETED -> stringResource(R.string.retest)
                                    else -> stringResource(R.string.start_test)
                                },
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
            }

            // Metrics Summary Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TestMetricCard(
                        label = stringResource(R.string.ping_label),
                        value = if (testState.pingMs > 0) "${testState.pingMs} ms" else "—",
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f),
                    )
                    TestMetricCard(
                        label = stringResource(R.string.jitter_label),
                        value = if (testState.jitterMs > 0) "${testState.jitterMs} ms" else "—",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TestMetricCard(
                        label = stringResource(R.string.download_label),
                        value = if (testState.downloadBytesPerSec > 0L) {
                            SpeedFormatter.formatSpeed(testState.downloadBytesPerSec, speedUnit)
                        } else {
                            "—"
                        },
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    TestMetricCard(
                        label = stringResource(R.string.upload_label),
                        value = if (testState.uploadBytesPerSec > 0L) {
                            SpeedFormatter.formatSpeed(testState.uploadBytesPerSec, speedUnit)
                        } else {
                            "—"
                        },
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Recent Speed Tests Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.recent_tests_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (recentTests.isNotEmpty()) {
                        IconButton(
                            onClick = onClearTests,
                            modifier = Modifier.testTag("clear_speed_tests_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "مسح سجل الاختبارات",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (recentTests.isEmpty()) {
                item {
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
                                imageVector = Icons.Default.Speed,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.no_tests_yet),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(recentTests, key = { it.id }) { test ->
                    SpeedTestHistoryRow(test = test, speedUnit = speedUnit)
                }
            }
        }
    }
}

@Composable
private fun TestMetricCard(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(6.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = TelemetryMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = color,
                )
            }
        }
    }
}

@Composable
private fun SpeedTestHistoryRow(
    test: SpeedTestEntity,
    speedUnit: SpeedUnit,
) {
    val timeLabel = SimpleDateFormat("dd/MM HH:mm", Locale.US).format(Date(test.timestampMs))
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = when (test.networkType) {
                        "WIFI" -> "Wi-Fi"
                        "CELLULAR" -> "بيانات الهاتف"
                        else -> test.networkType
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = "$timeLabel • ${test.pingMs} ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "↓ ${SpeedFormatter.formatSpeed(test.downloadBytesPerSec, speedUnit)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = TelemetryMonoFontFamily),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "↑ ${SpeedFormatter.formatSpeed(test.uploadBytesPerSec, speedUnit)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = TelemetryMonoFontFamily),
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
    }
}
