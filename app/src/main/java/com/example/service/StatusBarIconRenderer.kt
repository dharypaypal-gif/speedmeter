package com.example.service

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.graphics.drawable.IconCompat
import com.example.data.model.SpeedUnit
import java.util.Locale

object StatusBarIconRenderer {

    private const val ICON_SIZE_PX = 96

    fun createSpeedIcon(
        bytesPerSec: Long,
        unit: SpeedUnit,
        isOffline: Boolean,
    ): IconCompat {
        val (valueText, unitText) = formatForIcon(bytesPerSec, unit, isOffline)
        val bitmap = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT)

        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
            textSize = 62f
        }

        // Auto-fit value text horizontally inside 94px
        val maxWidth = ICON_SIZE_PX - 2f
        while (valuePaint.measureText(valueText) > maxWidth && valuePaint.textSize > 30f) {
            valuePaint.textSize -= 2f
        }

        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 33f
        }

        while (unitPaint.measureText(unitText) > maxWidth && unitPaint.textSize > 20f) {
            unitPaint.textSize -= 1.5f
        }

        val centerX = ICON_SIZE_PX / 2f
        // Draw top number baseline and bottom unit baseline cleanly centered
        canvas.drawText(valueText, centerX, 55f, valuePaint)
        canvas.drawText(unitText, centerX, 92f, unitPaint)

        return IconCompat.createWithBitmap(bitmap)
    }

    internal fun formatForIcon(
        bytesPerSec: Long,
        unit: SpeedUnit,
        isOffline: Boolean,
    ): Pair<String, String> {
        if (isOffline) return "0" to "OFF"
        val safe = bytesPerSec.coerceAtLeast(0L)

        return when (unit) {
            SpeedUnit.BYTES_PER_SEC -> {
                when {
                    safe < 1024L -> safe.toString() to "B/s"
                    safe < 1024L * 1024L -> {
                        val kb = safe / 1024.0
                        val num = when {
                            kb >= 100.0 -> String.format(Locale.US, "%.0f", kb)
                            kb >= 10.0 -> String.format(Locale.US, "%.0f", kb)
                            else -> String.format(Locale.US, "%.1f", kb)
                        }
                        num to "KB/s"
                    }
                    safe < 1024L * 1024L * 1024L -> {
                        val mb = safe / (1024.0 * 1024.0)
                        val num = when {
                            mb >= 100.0 -> String.format(Locale.US, "%.0f", mb)
                            mb >= 10.0 -> String.format(Locale.US, "%.1f", mb)
                            else -> String.format(Locale.US, "%.1f", mb)
                        }
                        num to "MB/s"
                    }
                    else -> {
                        val gb = safe / (1024.0 * 1024.0 * 1024.0)
                        String.format(Locale.US, "%.1f", gb) to "GB/s"
                    }
                }
            }
            SpeedUnit.BITS_PER_SEC -> {
                val bits = safe * 8.0
                when {
                    bits < 1000.0 -> bits.toInt().toString() to "bps"
                    bits < 1_000_000.0 -> {
                        val kbps = bits / 1000.0
                        val num = if (kbps >= 10.0) {
                            String.format(Locale.US, "%.0f", kbps)
                        } else {
                            String.format(Locale.US, "%.1f", kbps)
                        }
                        num to "Kbps"
                    }
                    bits < 1_000_000_000.0 -> {
                        val mbps = bits / 1_000_000.0
                        val num = if (mbps >= 100.0) {
                            String.format(Locale.US, "%.0f", mbps)
                        } else {
                            String.format(Locale.US, "%.1f", mbps)
                        }
                        num to "Mbps"
                    }
                    else -> {
                        val gbps = bits / 1_000_000_000.0
                        String.format(Locale.US, "%.1f", gbps) to "Gbps"
                    }
                }
            }
        }
    }
}
