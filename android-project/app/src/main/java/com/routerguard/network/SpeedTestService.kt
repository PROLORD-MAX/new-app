package com.routerguard.network

import com.routerguard.model.SpeedTestResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Manual opt-in Internet Speed Test service.
 * NEVER runs in the background and NEVER shares cookies or credentials with the local router client.
 * Invoked ONLY when the user explicitly presses "Start Speed Test".
 */
object SpeedTestService {
    private val httpsOnlyClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    suspend fun runSpeedTest(
        onProgress: (phase: String, liveMbps: Double, pingMs: Int) -> Unit,
    ): Result<SpeedTestResult> = withContext(Dispatchers.IO) {
        runCatching {
            // 1. Ping measurement (3 lightweight HTTPS HEAD calls)
            var totalPingMs = 0L
            val pingCount = 3
            repeat(pingCount) {
                val t0 = System.nanoTime()
                val req = Request.Builder()
                    .url("https://speed.cloudflare.com/__down?bytes=0")
                    .get()
                    .build()
                httpsOnlyClient.newCall(req).execute().close()
                totalPingMs += (System.nanoTime() - t0) / 1_000_000L
            }
            val avgPing = (totalPingMs / pingCount).toInt().coerceAtLeast(1)
            onProgress("download", 0.0, avgPing)

            // 2. Download test (5 MB payload)
            val dlBytes = 5_000_000L
            val dlStart = System.nanoTime()
            val dlReq = Request.Builder()
                .url("https://speed.cloudflare.com/__down?bytes=$dlBytes")
                .get()
                .build()
            var received = 0L
            httpsOnlyClient.newCall(dlReq).execute().use { res ->
                val stream = res.body?.byteStream()
                val buffer = ByteArray(16 * 1024)
                if (stream != null) {
                    while (true) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        received += read
                        val elapsedSec = ((System.nanoTime() - dlStart) / 1_000_000_000.0).coerceAtLeast(0.05)
                        val liveMbps = (received * 8.0) / (elapsedSec * 1_000_000.0)
                        onProgress("download", liveMbps, avgPing)
                    }
                }
            }
            val dlSec = ((System.nanoTime() - dlStart) / 1_000_000_000.0).coerceAtLeast(0.1)
            val downloadMbps = ((received.coerceAtLeast(1L) * 8.0) / (dlSec * 1_000_000.0))

            // 3. Upload test (1.5 MB payload)
            onProgress("upload", downloadMbps, avgPing)
            val uploadPayload = ByteArray(1_500_000) { 0x41 }
            val ulStart = System.nanoTime()
            val ulReq = Request.Builder()
                .url("https://speed.cloudflare.com/__up")
                .post(uploadPayload.toRequestBody("application/octet-stream".toMediaType()))
                .build()
            httpsOnlyClient.newCall(ulReq).execute().close()
            val ulSec = ((System.nanoTime() - ulStart) / 1_000_000_000.0).coerceAtLeast(0.1)
            val uploadMbps = (uploadPayload.size * 8.0) / (ulSec * 1_000_000.0)

            val finishedAt = SimpleDateFormat("HH:mm", Locale.US).format(Date())
            SpeedTestResult(
                downloadMbps = (downloadMbps * 10).toInt() / 10.0,
                uploadMbps = (uploadMbps * 10).toInt() / 10.0,
                pingMs = avgPing,
                completedAt = finishedAt,
            )
        }
    }
}
