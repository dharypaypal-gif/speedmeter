package com.example.data.monitor

import com.example.data.model.SpeedUnit
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class FormattedValue(
    val number: String,
    val unit: String,
) {
    val combined: String get() = "$number $unit"
}

object SpeedFormatter {

    fun formatSpeedParts(bytesPerSec: Long, unit: SpeedUnit): FormattedValue {
        val safeBytes = bytesPerSec.coerceAtLeast(0L)
        return when (unit) {
            SpeedUnit.BYTES_PER_SEC -> {
                when {
                    safeBytes < 1024L -> FormattedValue(safeBytes.toString(), "B/s")
                    safeBytes < 1024L * 1024L -> {
                        val kb = safeBytes / 1024.0
                        FormattedValue(formatDecimal(kb), "KB/s")
                    }
                    safeBytes < 1024L * 1024L * 1024L -> {
                        val mb = safeBytes / (1024.0 * 1024.0)
                        FormattedValue(formatDecimal(mb), "MB/s")
                    }
                    else -> {
                        val gb = safeBytes / (1024.0 * 1024.0 * 1024.0)
                        FormattedValue(formatDecimal(gb), "GB/s")
                    }
                }
            }
            SpeedUnit.BITS_PER_SEC -> {
                val bits = safeBytes * 8.0
                when {
                    bits < 1000.0 -> FormattedValue(bits.toInt().toString(), "bps")
                    bits < 1_000_000.0 -> FormattedValue(formatDecimal(bits / 1000.0), "Kbps")
                    bits < 1_000_000_000.0 -> FormattedValue(formatDecimal(bits / 1_000_000.0), "Mbps")
                    else -> FormattedValue(formatDecimal(bits / 1_000_000_000.0), "Gbps")
                }
            }
        }
    }

    fun formatSpeed(bytesPerSec: Long, unit: SpeedUnit): String =
        formatSpeedParts(bytesPerSec, unit).combined

    fun formatDataSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> "${formatDecimal(safe / 1024.0)} KB"
            safe < 1024L * 1024L * 1024L -> "${formatDecimal(safe / (1024.0 * 1024.0))} MB"
            else -> "${formatDecimal(safe / (1024.0 * 1024.0 * 1024.0))} GB"
        }
    }

    fun formatShortDataSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L * 1024L -> "${(safe / 1024.0).toInt()} KB"
            safe < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
        }
    }

    private fun formatDecimal(value: Double): String {
        return when {
            value >= 100.0 -> String.format(Locale.US, "%.0f", value)
            value >= 10.0 -> String.format(Locale.US, "%.1f", value)
            else -> String.format(Locale.US, "%.2f", value)
        }
    }

    fun todayDateKey(nowMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(nowMs))
    }

    fun currentMonthKey(nowMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        return sdf.format(Date(nowMs))
    }

    fun formatArabicDateLabel(dateKey: String): String {
        val today = todayDateKey()
        if (dateKey == today) return "اليوم"

        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterday = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        if (dateKey == yesterday) return "أمس"

        return runCatching {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
            if (parsed != null) {
                SimpleDateFormat("d MMM", Locale("ar")).format(parsed)
            } else {
                dateKey
            }
        }.getOrDefault(dateKey)
    }

    fun formatShortDayLabel(dateKey: String): String {
        return runCatching {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
            if (parsed != null) {
                SimpleDateFormat("d/M", Locale.US).format(parsed)
            } else {
                dateKey.takeLast(5)
            }
        }.getOrDefault(dateKey)
    }

    fun formatArabicMonthLabel(monthKey: String): String {
        return runCatching {
            val parsed = SimpleDateFormat("yyyy-MM", Locale.US).parse(monthKey)
            if (parsed != null) {
                SimpleDateFormat("MMMM yyyy", Locale("ar")).format(parsed)
            } else {
                monthKey
            }
        }.getOrDefault(monthKey)
    }
}
