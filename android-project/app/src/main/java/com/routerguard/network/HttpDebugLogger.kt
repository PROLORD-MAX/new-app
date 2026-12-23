package com.routerguard.network

import com.routerguard.model.HttpLogEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Interceptor
import okhttp3.Response
import okio.Buffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Captures raw local HTTP requests & responses for the hidden Debug Log screen
 * while masking passwords and authentication fields before anything is stored.
 */
class HttpDebugLogger(private val maxEntries: Int = 80) : Interceptor {

    private val idGenerator = AtomicLong(1L)
    private val _logs = MutableStateFlow<List<HttpLogEntry>>(emptyList())
    val logs: StateFlow<List<HttpLogEntry>> = _logs.asStateFlow()

    private val sensitiveKeys = listOf(
        "PassWord", "Password", "password", "passwd", "pwd", "pws", "Authorization"
    )

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val startedNs = System.nanoTime()

        val rawReqBody = request.body?.let { body ->
            runCatching {
                val buffer = Buffer()
                body.writeTo(buffer)
                buffer.readUtf8()
            }.getOrDefault("")
        }.orEmpty()

        val maskedReqBody = maskSecrets(rawReqBody).take(2000)
        val maskedHeaders = request.headers.joinToString("\n") { (name, value) ->
            if (name.equals("Authorization", ignoreCase = true)) {
                "$name: ********"
            } else {
                "$name: $value"
            }
        }

        val response = try {
            chain.proceed(request)
        } catch (ex: Exception) {
            val durationMs = (System.nanoTime() - startedNs) / 1_000_000L
            recordEntry(
                HttpLogEntry(
                    id = idGenerator.getAndIncrement(),
                    timestamp = nowTime(),
                    method = request.method,
                    url = request.url.toString(),
                    requestHeaders = maskedHeaders,
                    requestBody = maskedReqBody,
                    statusCode = -1,
                    durationMs = durationMs,
                    responseBodySnippet = "NETWORK_ERROR: ${ex.javaClass.simpleName}: ${ex.message}",
                )
            )
            throw ex
        }

        val durationMs = (System.nanoTime() - startedNs) / 1_000_000L
        val responseSnippet = runCatching {
            response.peekBody(4096).string()
        }.getOrDefault("").let { maskSecrets(it).take(2500) }

        recordEntry(
            HttpLogEntry(
                id = idGenerator.getAndIncrement(),
                timestamp = nowTime(),
                method = request.method,
                url = request.url.toString(),
                requestHeaders = maskedHeaders,
                requestBody = maskedReqBody,
                statusCode = response.code,
                durationMs = durationMs,
                responseBodySnippet = responseSnippet,
            )
        )

        return response
    }

    fun clear() {
        _logs.value = emptyList()
    }

    fun exportAsPlainText(): String {
        return _logs.value.joinToString("\n\n==============================\n\n") { entry ->
            buildString {
                appendLine("[${entry.timestamp}] ${entry.method} ${entry.url} -> HTTP ${entry.statusCode} (${entry.durationMs}ms)")
                if (entry.requestHeaders.isNotBlank()) {
                    appendLine("Headers:\n${entry.requestHeaders}")
                }
                if (entry.requestBody.isNotBlank()) {
                    appendLine("Request Body:\n${entry.requestBody}")
                }
                if (entry.responseBodySnippet.isNotBlank()) {
                    appendLine("Response:\n${entry.responseBodySnippet}")
                }
            }
        }
    }

    private fun recordEntry(entry: HttpLogEntry) {
        val updated = (listOf(entry) + _logs.value).take(maxEntries)
        _logs.value = updated
    }

    private fun maskSecrets(raw: String): String {
        var sanitized = raw
        for (key in sensitiveKeys) {
            val formRegex = Regex("""(?i)($key=)([^&\s;]+)""")
            sanitized = formRegex.replace(sanitized, "$1********")

            val jsonRegex = Regex("""(?i)("$key"\s*:\s*")([^"]*)(")""")
            sanitized = jsonRegex.replace(sanitized, "$1********$3")
        }
        return sanitized
    }

    private fun nowTime(): String {
        return SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
    }
}
