package com.example

import com.example.data.model.DataLimitPeriod
import com.example.data.model.DataLimitScope
import com.example.data.model.QuotaStatus
import com.example.data.model.SpeedUnit
import com.example.data.monitor.SpeedFormatter
import com.example.service.StatusBarIconRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedTelemetryUnitTest {

    @Test
    fun speedFormatter_formatsBytesAndBitsCorrectly() {
        assertEquals("512 B/s", SpeedFormatter.formatSpeed(512L, SpeedUnit.BYTES_PER_SEC))
        assertEquals("1.00 KB/s", SpeedFormatter.formatSpeed(1024L, SpeedUnit.BYTES_PER_SEC))
        assertEquals("1.50 MB/s", SpeedFormatter.formatSpeed(1572864L, SpeedUnit.BYTES_PER_SEC))
        assertEquals("8.00 Mbps", SpeedFormatter.formatSpeed(1_000_000L, SpeedUnit.BITS_PER_SEC))
    }

    @Test
    fun statusBarIconRenderer_formatsCompactNumberAndUnit() {
        assertEquals("0" to "OFF", StatusBarIconRenderer.formatForIcon(0L, SpeedUnit.BYTES_PER_SEC, isOffline = true))
        assertEquals("15" to "KB/s", StatusBarIconRenderer.formatForIcon(15 * 1024L, SpeedUnit.BYTES_PER_SEC, isOffline = false))
        assertEquals("2.5" to "MB/s", StatusBarIconRenderer.formatForIcon((2.5 * 1024 * 1024).toLong(), SpeedUnit.BYTES_PER_SEC, isOffline = false))
        assertEquals("8.0" to "Mbps", StatusBarIconRenderer.formatForIcon(1_000_000L, SpeedUnit.BITS_PER_SEC, isOffline = false))
    }

    @Test
    fun quotaStatus_detects80PercentAnd100PercentThresholds() {
        val limit = 1_000_000_000L
        val normal = QuotaStatus(
            enabled = true,
            limitBytes = limit,
            usedBytes = 500_000_000L,
            period = DataLimitPeriod.DAILY,
            scope = DataLimitScope.MOBILE_ONLY,
        )
        assertFalse(normal.isWarning80)
        assertFalse(normal.isExceeded100)
        assertEquals(50, normal.percentage)

        val warning80 = normal.copy(usedBytes = 800_000_000L)
        assertTrue(warning80.isWarning80)
        assertFalse(warning80.isExceeded100)
        assertEquals(80, warning80.percentage)

        val exceeded100 = normal.copy(usedBytes = 1_050_000_000L)
        assertFalse(exceeded100.isWarning80)
        assertTrue(exceeded100.isExceeded100)
        assertEquals(105, exceeded100.percentage)
    }
}
