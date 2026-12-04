package com.lumas.app.network

import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

enum class ProviderErrorKind {
    ABORT,
    AUTH,
    RATE_LIMIT,
    TRANSIENT,
    MODEL_UNAVAILABLE,
    FATAL
}

class HttpStatusError(
    val status: Int,
    override val message: String,
    val retryAfterMs: Long? = null
) : Exception(message)

object ProviderResilience {

    fun parseRetryAfterMs(headerValue: String?): Long? {
        val trimmed = headerValue?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val seconds = trimmed.toDoubleOrNull()
        if (seconds != null && seconds >= 0.0) {
            return min((seconds * 1000.0).toLong(), 30_000L)
        }
        return null
    }

    fun classifyError(error: Throwable, isCancelled: Boolean): ProviderErrorKind {
        if (isCancelled) return ProviderErrorKind.ABORT

        val status = (error as? HttpStatusError)?.status
            ?: Regex("""\bHTTP\s+(\d{3})\b""", RegexOption.IGNORE_CASE)
                .find(error.message.orEmpty())
                ?.groupValues?.getOrNull(1)?.toIntOrNull()

        val msg = error.message.orEmpty().lowercase()

        if (status == 401 || status == 403 ||
            "invalid api key" in msg ||
            "invalid_api_key" in msg ||
            "unauthorized" in msg ||
            "authentication failed" in msg ||
            "api key is required" in msg
        ) {
            return ProviderErrorKind.AUTH
        }

        if (status == 429 ||
            "rate limit" in msg ||
            "too many requests" in msg ||
            "quota exceeded" in msg ||
            "resource_exhausted" in msg ||
            "insufficient_quota" in msg
        ) {
            return ProviderErrorKind.RATE_LIMIT
        }

        if (status in listOf(408, 500, 502, 503, 504, 529) ||
            "timed out" in msg ||
            "timeout" in msg ||
            "econnreset" in msg ||
            "econnrefused" in msg ||
            "connection reset" in msg ||
            "failed to connect" in msg ||
            "unable to resolve host" in msg ||
            "socket" in msg ||
            "network" in msg ||
            "empty stream" in msg ||
            "unexpected end of stream" in msg
        ) {
            return ProviderErrorKind.TRANSIENT
        }

        if (status in listOf(404, 410, 422) ||
            "model not found" in msg ||
            "does not exist" in msg ||
            "unknown model" in msg ||
            "model_not_found" in msg ||
            "unsupported model" in msg
        ) {
            return ProviderErrorKind.MODEL_UNAVAILABLE
        }

        return ProviderErrorKind.FATAL
    }

    fun isRetryable(kind: ProviderErrorKind): Boolean {
        return kind == ProviderErrorKind.RATE_LIMIT || kind == ProviderErrorKind.TRANSIENT
    }

    fun computeBackoffMs(attempt: Int, retryAfterMs: Long?): Long {
        if (retryAfterMs != null && retryAfterMs > 0L) {
            return retryAfterMs.coerceIn(500L, 30_000L)
        }
        val base = (1200.0 * 2.0.pow(attempt.toDouble())).toLong()
        val jitter = Random.nextLong(150L, 650L)
        return min(base + jitter, 20_000L)
    }
}
