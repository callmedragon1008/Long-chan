package dev.chantree.data

import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class RetryInterceptorTest {
    private lateinit var server: MockWebServer
    private val sleeps = mutableListOf<Long>()
    private lateinit var client: OkHttpClient

    @Before fun setUp() {
        server = MockWebServer()
        server.start()
        client = OkHttpClient.Builder().addInterceptor(RetryOn429Interceptor(maxRetries = 3) { sleeps += it }).build()
    }

    @After fun tearDown() = server.close()

    private fun get() = client.newCall(Request.Builder().url(server.url("/x")).build()).execute().use { it.code }

    @Test fun retriesAfter429ThenSucceeds() {
        server.enqueue(MockResponse.Builder().code(429).build())
        server.enqueue(MockResponse.Builder().code(429).build())
        server.enqueue(MockResponse.Builder().code(200).body("ok").build())
        assertEquals(200, get())
        assertEquals(listOf(1000L, 2000L), sleeps)
    }

    @Test fun honoursRetryAfterSeconds() {
        server.enqueue(MockResponse.Builder().code(429).addHeader("Retry-After", "3").build())
        server.enqueue(MockResponse.Builder().code(200).build())
        assertEquals(200, get())
        assertEquals(listOf(3000L), sleeps)
    }

    @Test fun capsRetryAfter() {
        server.enqueue(MockResponse.Builder().code(429).addHeader("Retry-After", "600").build())
        server.enqueue(MockResponse.Builder().code(200).build())
        assertEquals(200, get())
        assertEquals(listOf(8000L), sleeps)
    }

    @Test fun givesUpAfterMaxRetries() {
        repeat(4) { server.enqueue(MockResponse.Builder().code(429).build()) }
        assertEquals(429, get())
        assertEquals(listOf(1000L, 2000L, 4000L), sleeps)
        assertEquals(4, server.requestCount)
    }

    @Test fun otherErrorsNotRetried() {
        server.enqueue(MockResponse.Builder().code(404).build())
        assertEquals(404, get())
        assertEquals(emptyList<Long>(), sleeps)
    }
}
