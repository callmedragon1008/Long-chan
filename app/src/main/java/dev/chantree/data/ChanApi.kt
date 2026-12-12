package dev.chantree.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

sealed interface ApiResult<out T> {
    data class Ok<T>(val value: T) : ApiResult<T>
    data object NotModified : ApiResult<Nothing>
    data object NotFound : ApiResult<Nothing>
    data class Failure(val message: String) : ApiResult<Nothing>
}

private const val MEDIA_BASE = "https://i.4cdn.org/"

fun mediaUrl(board: String, post: Post): String? =
    if (post.tim != null && post.ext != null) "$MEDIA_BASE$board/${post.tim}${post.ext}" else null

fun thumbUrl(board: String, post: Post): String? =
    if (post.tim != null) "$MEDIA_BASE$board/${post.tim}s.jpg" else null

/** Read-only client for 4chan's JSON API. Spaces requests [minIntervalMs] apart. */
class ChanApi(
    private val baseUrl: String = "https://a.4cdn.org/",
    private val client: OkHttpClient = defaultClient,
    private val minIntervalMs: Long = 1000,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val lastModified = ConcurrentHashMap<String, String>()
    private val gate = Mutex()
    private var lastRequestAt = 0L

    suspend fun boards(): ApiResult<List<Board>> =
        get("boards.json", conditional = false) { json.decodeFromString<BoardsResponse>(it).boards }

    suspend fun catalog(board: String): ApiResult<List<Post>> =
        get("$board/catalog.json", conditional = false) { s ->
            json.decodeFromString<List<CatalogPage>>(s).flatMap { it.threads }
        }

    suspend fun thread(board: String, no: Long): ApiResult<List<Post>> =
        get("$board/thread/$no.json", conditional = true) { json.decodeFromString<ThreadResponse>(it).posts }

    private suspend fun <T> get(path: String, conditional: Boolean, parse: (String) -> T): ApiResult<T> =
        withContext(Dispatchers.IO) {
            val url = baseUrl + path
            gate.withLock {
                val wait = lastRequestAt + minIntervalMs - System.currentTimeMillis()
                if (wait > 0) delay(wait)
                lastRequestAt = System.currentTimeMillis()
            }
            val req = Request.Builder().url(url).apply {
                if (conditional) lastModified[url]?.let { header("If-Modified-Since", it) }
            }.build()
            try {
                client.newCall(req).execute().use { resp ->
                    when {
                        resp.code == 304 -> ApiResult.NotModified
                        resp.code == 404 -> ApiResult.NotFound
                        !resp.isSuccessful -> ApiResult.Failure("HTTP ${resp.code}")
                        else -> {
                            resp.header("Last-Modified")?.let { lastModified[url] = it }
                            ApiResult.Ok(parse(resp.body.string()))
                        }
                    }
                }
            } catch (e: Exception) {
                ApiResult.Failure(e.message ?: e.javaClass.simpleName)
            }
        }

    /** Forget the stored Last-Modified for a thread so the next fetch returns full data. */
    fun forget(board: String, no: Long) { lastModified.remove("$baseUrl$board/thread/$no.json") }

    companion object {
        const val REFERER = "https://boards.4chan.org/"

        /**
         * Sent with every request. The app replaces it at startup with the device's WebView
         * (browser) user agent, as KurobaEx does: 4chan's Cloudflare front rate-limits
         * non-browser agents much harder (HTTP 429 on media).
         */
        @Volatile var userAgent: String = "Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 (KHTML, like Gecko) Mobile Safari/537.36"

        /** Shared by the API, Coil images and ExoPlayer, so the per-host limit covers all traffic to 4chan. */
        val defaultClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .dispatcher(Dispatcher().apply { maxRequestsPerHost = 4 })
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val req = chain.request().newBuilder().header("User-Agent", userAgent)
                    if (chain.request().url.host.endsWith("4cdn.org")) req.header("Referer", REFERER)
                    chain.proceed(req.build())
                }
                .addInterceptor(RetryOn429Interceptor())
                .build()
        }
    }
}
