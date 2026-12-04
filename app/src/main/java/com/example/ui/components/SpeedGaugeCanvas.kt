package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DailyUsageEntity
import com.example.data.model.SpeedSample
import com.example.data.model.SpeedUnit
import com.example.data.monitor.SpeedFormatter
import com.example.ui.theme.TelemetryMonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

/**
 * Logarithmic mapping so both 50 KB/s and 50 MB/s move the gauge expressively.
 */
private fun speedToRatio(bytesPerSec: Long): Float {
    if (bytesPerSec <= 0L) return 0f
    val maxRef = 50.0 * 1024.0 * 1024.0 // 50 MB/s = 400 Mbps full scale
    val logVal = ln(1.0 + bytesPerSec.toDouble() / 1024.0)
    val logMax = ln(1.0 + maxRef / 1024.0)
    return (logVal / logMax).toFloat().coerceIn(0.02f, 1f)
}

@Composable
fun DualSpeedGauge(
    downloadBytesPerSec: Long,
    uploadBytesPerSec: Long,
    speedUnit: SpeedUnit,
    isOnline: Boolean,
    modifier: Modifier = Modifier,
) {
    val downloadRatio by animateFloatAsState(
        targetValue = if (isOnline) speedToRatio(downloadBytesPerSec) else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "downloadGaugeAnim",
    )
    val uploadRatio by animateFloatAsState(
        targetValue = if (isOnline) speedToRatio(uploadBytesPerSec) else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "uploadGaugeAnim",
    )

    val downParts = SpeedFormatter.formatSpeedParts(downloadBytesPerSec, speedUnit)
    val upFormatted = SpeedFormatter.formatSpeed(uploadBytesPerSec, speedUnit)
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val primaryAccent = MaterialTheme.colorScheme.primary
    val secondaryAccent = MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(236.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(230.dp)) {
            val strokeOuter = 16.dp.toPx()
            val strokeInner = 8.dp.toPx()
            val startAngle = 145f
            val sweepTotal = 250f
            val insetOuter = strokeOuter / 2f + 12.dp.toPx()
            val arcSizeOuter = Size(size.width - insetOuter * 2, size.height - insetOuter * 2)
            val topLeftOuter = Offset(insetOuter, insetOuter)

            // Subtle ambient glow behind arc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = 0.14f * (0.2f + downloadRatio)),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = size.minDimension * 0.52f,
                ),
                radius = size.minDimension * 0.52f,
            )

            // Outer Download Track
            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = topLeftOuter,
                size = arcSizeOuter,
                style = Stroke(width = strokeOuter, cap = StrokeCap.Round),
            )

            // Outer Download Progress Arc
            if (downloadRatio > 0.005f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to primaryAccent.copy(alpha = 0.65f),
                        0.5f to primaryAccent,
                        1.0f to secondaryAccent,
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweepTotal * downloadRatio,
                    useCenter = false,
                    topLeft = topLeftOuter,
                    size = arcSizeOuter,
                    style = Stroke(width = strokeOuter, cap = StrokeCap.Round),
                )
            }

            // Inner Upload Track
            val insetInner = insetOuter + strokeOuter + 10.dp.toPx()
            val arcSizeInner = Size(size.width - insetInner * 2, size.height - insetInner * 2)
            val topLeftInner = Offset(insetInner, insetInner)

            drawArc(
                color = trackColor.copy(alpha = 0.25f),
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = topLeftInner,
                size = arcSizeInner,
                style = Stroke(width = strokeInner, cap = StrokeCap.Round),
            )

            if (uploadRatio > 0.005f) {
                drawArc(
                    color = secondaryAccent,
                    startAngle = startAngle,
                    sweepAngle = sweepTotal * uploadRatio,
                    useCenter = false,
                    topLeft = topLeftInner,
                    size = arcSizeInner,
                    style = Stroke(width = strokeInner, cap = StrokeCap.Round),
                )
            }

            // Precision Tick Marks
            val tickRadiusOuter = size.minDimension / 2f - 2.dp.toPx()
            val tickRadiusInner = tickRadiusOuter - 5.dp.toPx()
            for (i in 0..20) {
                val angleDeg = startAngle + (sweepTotal / 20f) * i
                val rad = angleDeg * PI / 180.0
                val p1 = Offset(
                    center.x + (tickRadiusInner * cos(rad)).toFloat(),
                    center.y + (tickRadiusInner * sin(rad)).toFloat(),
                )
                val p2 = Offset(
                    center.x + (tickRadiusOuter * cos(rad)).toFloat(),
                    center.y + (tickRadiusOuter * sin(rad)).toFloat(),
                )
                drawLine(
                    color = if (i % 5 == 0) primaryAccent.copy(alpha = 0.65f) else tickColor,
                    start = p1,
                    end = p2,
                    strokeWidth = if (i % 5 == 0) 2.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 10.dp),
        ) {
            Text(
                text = stringResource(R.string.download_label),
                style = MaterialTheme.typography.labelMedium,
                color = primaryAccent,
            )
            Spacer(modifier = Modifier.height(2.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = downParts.number,
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = downParts.unit,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = TelemetryMonoFontFamily),
                        color = primaryAccent,
                        modifier = Modifier.padding(bottom = 7.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                shape = RoundedCornerShape(50),
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = "↑ $upFormatted",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = TelemetryMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = secondaryAccent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun LiveWaveformChart(
    samples: List<SpeedSample>,
    speedUnit: SpeedUnit,
    modifier: Modifier = Modifier,
) {
    val maxBytes = remember(samples) {
        val peak = samples.maxOfOrNull { maxOf(it.downloadBytesPerSec, it.uploadBytesPerSec) } ?: 0L
        maxOf(peak, 64L * 1024L) // minimum 64 KB/s scale
    }
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val maxLabel = SpeedFormatter.formatSpeed(maxBytes, speedUnit)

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
                Text(
                    text = stringResource(R.string.chart_title_60s),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = "Max: $maxLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val downloadAccent = MaterialTheme.colorScheme.primary
            val uploadAccent = MaterialTheme.colorScheme.secondary

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendDot(color = downloadAccent, label = stringResource(R.string.download_label))
                LegendDot(color = uploadAccent, label = stringResource(R.string.upload_label))
            }

            Spacer(modifier = Modifier.height(12.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp),
            ) {
                val w = size.width
                val h = size.height
                // Horizontal dashed gridlines
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                for (i in 1..3) {
                    val y = h * (i / 4f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                }

                if (samples.size < 2) return@Canvas

                val stepX = w / 59f
                val startOffset = (60 - samples.size).coerceAtLeast(0)

                val downLinePath = Path()
                val downFillPath = Path()
                val upLinePath = Path()
                val upFillPath = Path()

                samples.forEachIndexed { idx, s ->
                    val x = (startOffset + idx) * stepX
                    val downY = h - ((s.downloadBytesPerSec.toFloat() / maxBytes.toFloat()).coerceIn(0f, 1f) * (h - 8f))
                    val upY = h - ((s.uploadBytesPerSec.toFloat() / maxBytes.toFloat()).coerceIn(0f, 1f) * (h - 8f))

                    if (idx == 0) {
                        downLinePath.moveTo(x, downY)
                        downFillPath.moveTo(x, h)
                        downFillPath.lineTo(x, downY)

                        upLinePath.moveTo(x, upY)
                        upFillPath.moveTo(x, h)
                        upFillPath.lineTo(x, upY)
                    } else {
                        downLinePath.lineTo(x, downY)
                        downFillPath.lineTo(x, downY)

                        upLinePath.lineTo(x, upY)
                        upFillPath.lineTo(x, upY)
                    }
                    if (idx == samples.lastIndex) {
                        downFillPath.lineTo(x, h)
                        downFillPath.close()
                        upFillPath.lineTo(x, h)
                        upFillPath.close()
                    }
                }

                drawPath(
                    path = downFillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(downloadAccent.copy(alpha = 0.28f), Color.Transparent),
                    ),
                )
                drawPath(
                    path = downLinePath,
                    color = downloadAccent,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                )

                drawPath(
                    path = upFillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(uploadAccent.copy(alpha = 0.20f), Color.Transparent),
                    ),
                )
                drawPath(
                    path = upLinePath,
                    color = uploadAccent,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}

@Composable
fun DailyUsageBarChart(
    dailyItems: List<DailyUsageEntity>,
    dailyLimitBytes: Long?,
    modifier: Modifier = Modifier,
) {
    // Show up to last 7 days ordered oldest -> newest (left to right)
    val chartDays = remember(dailyItems) {
        dailyItems.take(7).reversed()
    }
    var selectedIndex by remember(chartDays) { mutableIntStateOf(chartDays.lastIndex.coerceAtLeast(0)) }

    val maxBytes = remember(chartDays, dailyLimitBytes) {
        val maxDay = chartDays.maxOfOrNull { it.totalBytes } ?: 0L
        val limitRef = dailyLimitBytes ?: 0L
        maxOf(maxDay, limitRef, 10L * 1024L * 1024L) // minimum 10 MB scale
    }

    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
    val selectedDay = chartDays.getOrNull(selectedIndex)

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
                Text(
                    text = stringResource(R.string.chart_7days_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = SpeedFormatter.formatShortDataSize(maxBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val wifiAccent = MaterialTheme.colorScheme.primary
            val mobileAccent = MaterialTheme.colorScheme.tertiary
            val limitAccent = MaterialTheme.colorScheme.error

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendDot(color = wifiAccent, label = stringResource(R.string.wifi_label))
                LegendDot(color = mobileAccent, label = stringResource(R.string.mobile_label))
                if (dailyLimitBytes != null) {
                    LegendDot(color = limitAccent, label = "الحد اليومي")
                }
            }

            if (selectedDay != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = SpeedFormatter.formatArabicDateLabel(selectedDay.dateKey),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = "Wi-Fi: ${SpeedFormatter.formatShortDataSize(selectedDay.wifiBytes)}  •  Mobile: ${SpeedFormatter.formatShortDataSize(selectedDay.mobileBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (chartDays.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.empty_history_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .pointerInput(chartDays) {
                            detectTapGestures { offset ->
                                val colWidth = size.width / chartDays.size.toFloat()
                                val tapped = (offset.x / colWidth).toInt().coerceIn(0, chartDays.lastIndex)
                                selectedIndex = tapped
                            }
                        },
                ) {
                    val w = size.width
                    val h = size.height
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                    for (i in 1..3) {
                        val y = h * (i / 4f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashEffect,
                        )
                    }

                    val colWidth = w / chartDays.size.toFloat()
                    val barWidth = (colWidth * 0.44f).coerceAtMost(32.dp.toPx())

                    chartDays.forEachIndexed { index, item ->
                        val centerX = colWidth * index + colWidth / 2f
                        val left = centerX - barWidth / 2f
                        val isSelected = index == selectedIndex

                        val totalRatio = (item.totalBytes.toFloat() / maxBytes.toFloat()).coerceIn(0f, 1f)
                        val totalBarHeight = (totalRatio * (h - 10.dp.toPx())).coerceAtLeast(
                            if (item.totalBytes > 0L) 6.dp.toPx() else 2.dp.toPx(),
                        )
                        val mobileHeight = if (item.totalBytes > 0L) {
                            totalBarHeight * (item.mobileBytes.toFloat() / item.totalBytes.toFloat())
                        } else {
                            0f
                        }
                        val wifiHeight = (totalBarHeight - mobileHeight).coerceAtLeast(0f)

                        if (isSelected) {
                            drawRoundRect(
                                color = wifiAccent.copy(alpha = 0.08f),
                                topLeft = Offset(centerX - colWidth * 0.42f, 0f),
                                size = Size(colWidth * 0.84f, h),
                                cornerRadius = CornerRadius(10.dp.toPx()),
                            )
                        }

                        // Wi-Fi bar (bottom)
                        if (wifiHeight > 0f) {
                            drawRoundRect(
                                color = if (isSelected) wifiAccent else wifiAccent.copy(alpha = 0.78f),
                                topLeft = Offset(left, h - wifiHeight),
                                size = Size(barWidth, wifiHeight),
                                cornerRadius = CornerRadius(6.dp.toPx()),
                            )
                        }

                        // Mobile bar (stacked on top)
                        if (mobileHeight > 0f) {
                            drawRoundRect(
                                color = if (isSelected) mobileAccent else mobileAccent.copy(alpha = 0.82f),
                                topLeft = Offset(left, h - totalBarHeight),
                                size = Size(barWidth, mobileHeight),
                                cornerRadius = CornerRadius(6.dp.toPx()),
                            )
                        }
                    }

                    // Daily quota dashed threshold line
                    if (dailyLimitBytes != null && dailyLimitBytes > 0L) {
                        val limitY = h - ((dailyLimitBytes.toFloat() / maxBytes.toFloat()).coerceIn(0f, 1f) * (h - 10.dp.toPx()))
                        drawLine(
                            color = limitAccent,
                            start = Offset(0f, limitY),
                            end = Offset(w, limitY),
                            strokeWidth = 1.8.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                    ) {
                        chartDays.forEachIndexed { idx, day ->
                            Text(
                                text = SpeedFormatter.formatShortDayLabel(day.dateKey),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (idx == selectedIndex) wifiAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (idx == selectedIndex) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
