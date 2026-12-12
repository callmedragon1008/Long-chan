package dev.chantree.data

import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ChanApiTest {
    private lateinit var server: MockWebServer
    private lateinit var api: ChanApi

    @Before fun setUp() {
        server = MockWebServer()
        server.start()
        api = ChanApi(baseUrl = server.url("/").toString(), minIntervalMs = 0)
    }

    @After fun tearDown() = server.close()

    private fun json(body: String, vararg headers: Pair<String, String>) =
        MockResponse.Builder().code(200).body(body).apply { headers.forEach { addHeader(it.first, it.second) } }.build()

    @Test fun parsesThread() = runTest {
        server.enqueue(json("""{"posts":[{"no":1,"time":10,"com":"hi","unknown":5},{"no":2,"resto":1,"time":11}]}"""))
        val r = api.thread("g", 1)
        assertEquals(listOf(1L, 2L), (r as ApiResult.Ok).value.map { it.no })
        assertEquals("/g/thread/1.json", server.takeRequest().url.encodedPath)
    }

    @Test fun thread404ReturnsNotFound() = runTest {
        server.enqueue(MockResponse.Builder().code(404).build())
        assertEquals(ApiResult.NotFound, api.thread("g", 1))
    }

    @Test fun sendsIfModifiedSince() = runTest {
        val lm = "Sat, 12 Dec 2026 01:00:00 GMT"
        server.enqueue(json("""{"posts":[{"no":1,"time":10}]}""", "Last-Modified" to lm))
        server.enqueue(MockResponse.Builder().code(304).build())
        api.thread("g", 1)
        assertEquals(ApiResult.NotModified, api.thread("g", 1))
        server.takeRequest()
        assertEquals(lm, server.takeRequest().headers["If-Modified-Since"])
    }

    @Test fun catalogFlattensPages() = runTest {
        server.enqueue(json("""[{"page":1,"threads":[{"no":5,"time":1}]},{"page":2,"threads":[{"no":3,"time":1}]}]"""))
        assertEquals(listOf(5L, 3L), (api.catalog("g") as ApiResult.Ok).value.map { it.no })
    }

    @Test fun boards() = runTest {
        server.enqueue(json("""{"boards":[{"board":"g","title":"Technology","ws_board":1}]}"""))
        assertEquals("Technology", (api.boards() as ApiResult.Ok).value.single().title)
    }

    @Test fun networkErrorIsFailure() = runTest {
        server.close()
        assertTrue(api.thread("g", 1) is ApiResult.Failure)
    }

    @Test fun mediaUrls() {
        val p = Post(no = 1, time = 0, tim = 123, ext = ".png")
        assertEquals("https://i.4cdn.org/g/123s.jpg", thumbUrl("g", p))
        assertEquals("https://i.4cdn.org/g/123.png", mediaUrl("g", p))
        assertEquals(null, mediaUrl("g", Post(no = 2, time = 0)))
    }
}
