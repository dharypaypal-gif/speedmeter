package com.example.data.speedtest

import com.example.data.local.SpeedTestDao
import com.example.data.local.SpeedTestEntity
import com.example.data.model.NetworkType
import com.example.data.model.SpeedTestPhase
import com.example.data.model.SpeedTestState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class ActiveSpeedTestEngine(
    private val speedTestDao: SpeedTestDao,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val _state = MutableStateFlow(SpeedTestState())
    val state: StateFlow<SpeedTestState> = _state.asStateFlow()

    suspend fun runTest(networkType: NetworkType) = withContext(Dispatchers.IO) {
        if (networkType == NetworkType.OFFLINE) {
            _state.value = SpeedTestState(
                phase = SpeedTestPhase.ERROR,
                errorMessage = "لا يوجد اتصال بالإنترنت لإجراء الاختبار",
            )
            return@withContext
        }

        try {
            // Phase 1: Ping & Jitter
            _state.value = SpeedTestState(phase = SpeedTestPhase.PING, progress = 0.05f)
            val latencies = mutableListOf<Long>()
            val pingEndpoints = listOf(
                "https://speed.cloudflare.com/__down?bytes=0",
                "https://www.gstatic.com/generate_204",
            )
            for (i in 0 until 5) {
                if (!isActive) return@withContext
                val url = pingEndpoints[0]
                val t0 = System.nanoTime()
                val ok = executePing(url) || executePing(pingEndpoints[1])
                val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
                if (ok) latencies.add(elapsedMs)
                _state.update {
                    it.copy(
                        progress = 0.05f + (i + 1) * 0.03f,
                        pingMs = if (latencies.isNotEmpty()) latencies.average().toInt() else 0,
                    )
                }
            }

            if (latencies.isEmpty()) {
                _state.value = SpeedTestState(
                    phase = SpeedTestPhase.ERROR,
                    errorMessage = "تعذر الوصول إلى خادم الاختبار. تحقق من الاتصال.",
                )
                return@withContext
            }

            val avgPing = latencies.average().toInt()
            val jitter = if (latencies.size > 1) {
                latencies.zipWithNext { a, b -> abs(a - b) }.average().toInt()
            } else {
                0
            }

            // Phase 2: Download Throughput (up to 7 seconds or 25 MB)
            _state.update {
                it.copy(
                    phase = SpeedTestPhase.DOWNLOAD,
                    pingMs = avgPing,
                    jitterMs = jitter,
                    progress = 0.20f,
                    currentSpeedBytesPerSec = 0L,
                )
            }
            val measuredDownBps = measureDownloadSpeed { currentBps, frac ->
                _state.update {
                    it.copy(
                        currentSpeedBytesPerSec = currentBps,
                        downloadBytesPerSec = currentBps,
                        progress = 0.20f + frac * 0.40f,
                    )
                }
            }

            // Phase 3: Upload Throughput (up to 6 seconds or 8 MB)
            _state.update {
                it.copy(
                    phase = SpeedTestPhase.UPLOAD,
                    downloadBytesPerSec = measuredDownBps,
                    progress = 0.60f,
                    currentSpeedBytesPerSec = 0L,
                )
            }
            val measuredUpBps = measureUploadSpeed { currentBps, frac ->
                _state.update {
                    it.copy(
                        currentSpeedBytesPerSec = currentBps,
                        uploadBytesPerSec = currentBps,
                        progress = 0.60f + frac * 0.38f,
                    )
                }
            }

            speedTestDao.insertTest(
                SpeedTestEntity(
                    timestampMs = System.currentTimeMillis(),
                    networkType = networkType.name,
                    pingMs = avgPing,
                    jitterMs = jitter,
                    downloadBytesPerSec = measuredDownBps,
                    uploadBytesPerSec = measuredUpBps,
                ),
            )

            _state.update {
                it.copy(
                    phase = SpeedTestPhase.COMPLETED,
                    progress = 1f,
                    currentSpeedBytesPerSec = measuredDownBps,
                    pingMs = avgPing,
                    jitterMs = jitter,
                    downloadBytesPerSec = measuredDownBps,
                    uploadBytesPerSec = measuredUpBps,
                )
            }
        } catch (e: Exception) {
            if (isActive) {
                _state.value = SpeedTestState(
                    phase = SpeedTestPhase.ERROR,
                    errorMessage = "انقطع الاتصال أثناء الاختبار، حاول مرة أخرى.",
                )
            }
        }
    }

    fun resetToIdle() {
        _state.value = SpeedTestState(phase = SpeedTestPhase.IDLE)
    }

    private fun executePing(url: String): Boolean {
        return runCatching {
            val req = Request.Builder().url(url).head().build()
            client.newCall(req).execute().use { it.isSuccessful || it.code in 200..399 }
        }.getOrDefault(false)
    }

    private suspend fun measureDownloadSpeed(
        onProgress: (bytesPerSec: Long, fraction: Float) -> Unit,
    ): Long = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://speed.cloudflare.com/__down?bytes=25000000")
            .header("Cache-Control", "no-cache")
            .get()
            .build()

        var totalRead = 0L
        val startNs = System.nanoTime()
        val maxDurationMs = 7000L
        var lastEmitMs = 0L

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Download HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty body")
            val stream = body.byteStream()
            val buffer = ByteArray(32 * 1024)
            while (isActive) {
                val read = stream.read(buffer)
                if (read == -1) break
                totalRead += read
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                if (elapsedMs - lastEmitMs >= 150L) {
                    lastEmitMs = elapsedMs
                    val bps = (totalRead * 1000L) / elapsedMs
                    val frac = (elapsedMs.toFloat() / maxDurationMs.toFloat()).coerceIn(0f, 1f)
                    onProgress(bps, frac)
                }
                if (elapsedMs >= maxDurationMs) break
            }
        }

        val totalMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        (totalRead * 1000L) / totalMs
    }

    private suspend fun measureUploadSpeed(
        onProgress: (bytesPerSec: Long, fraction: Float) -> Unit,
    ): Long = withContext(Dispatchers.IO) {
        val totalBytesToSend = 6 * 1024 * 1024L // 6 MB payload
        val startNs = System.nanoTime()
        val maxDurationMs = 6500L
        var uploadedBytes = 0L

        val countingBody = object : RequestBody() {
            override fun contentType() = "application/octet-stream".toMediaType()
            override fun contentLength(): Long = totalBytesToSend

            override fun writeTo(sink: BufferedSink) {
                val chunk = ByteArray(32 * 1024) { 0x5A }
                var remaining = totalBytesToSend
                var lastEmitMs = 0L
                while (remaining > 0L && isActive) {
                    val toWrite = minOf(chunk.size.toLong(), remaining).toInt()
                    sink.write(chunk, 0, toWrite)
                    sink.flush()
                    remaining -= toWrite
                    uploadedBytes += toWrite
                    val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                    if (elapsedMs - lastEmitMs >= 150L) {
                        lastEmitMs = elapsedMs
                        val bps = (uploadedBytes * 1000L) / elapsedMs
                        val frac = (elapsedMs.toFloat() / maxDurationMs.toFloat()).coerceIn(0f, 1f)
                        onProgress(bps, frac)
                    }
                    if (elapsedMs >= maxDurationMs) break
                }
            }
        }

        val request = Request.Builder()
            .url("https://speed.cloudflare.com/__up")
            .post(countingBody)
            .build()

        runCatching {
            client.newCall(request).execute().use { /* consume response */ }
        }

        val totalMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        if (uploadedBytes > 0L) (uploadedBytes * 1000L) / totalMs else 0L
    }
}
