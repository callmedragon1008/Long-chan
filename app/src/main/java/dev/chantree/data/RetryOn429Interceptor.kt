package dev.chantree.data

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Retries requests rejected with HTTP 429 (rate limited by 4chan's CDN).
 * Waits Retry-After seconds when given (capped at 8 s), else 1 s, 2 s, 4 s.
 */
class RetryOn429Interceptor(
    private val maxRetries: Int = 3,
    private val sleep: (Long) -> Unit = { Thread.sleep(it) },
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        var response = chain.proceed(chain.request())
        var attempt = 0
        while (response.code == 429 && attempt < maxRetries) {
            val retryAfter = response.header("Retry-After")?.trim()?.toLongOrNull()
            val waitMs = (retryAfter?.times(1000) ?: (1000L shl attempt)).coerceAtMost(MAX_WAIT_MS)
            response.close()
            sleep(waitMs)
            attempt++
            response = chain.proceed(chain.request())
        }
        return response
    }

    private companion object { const val MAX_WAIT_MS = 8000L }
}
