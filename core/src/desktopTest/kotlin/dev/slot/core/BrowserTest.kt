package dev.slot.core

import dev.slot.core.desktop.BrowserSigner
import dev.slot.core.model.Access
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.Socket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The local page between slot and a browser extension, spoken to the way the page speaks. */
class BrowserTest {
    private val opened = CopyOnWriteArrayList<URI>()
    private val signer = BrowserSigner { opened += URI(it) }
    private val http = HttpClient.newHttpClient()
    private val key = "ab".repeat(32)

    private fun post(path: String, token: String = opened.last().fragment, origin: String? = null, body: JsonObject = JsonObject(emptyMap())): Pair<Int, JsonObject?> {
        val u = opened.last()
        val request = HttpRequest.newBuilder(URI("http://${u.authority}$path")).header("X-Slot", token).POST(HttpRequest.BodyPublishers.ofString(body.toString()))
        origin?.let { request.header("Origin", it) }
        val r = http.send(request.build(), HttpResponse.BodyHandlers.ofString())
        return r.statusCode() to r.body().takeIf { it.isNotEmpty() }?.let { Json.parseToJsonElement(it).jsonObject }
    }

    private fun page(tab: String, path: String = "/hello", after: String? = null) = post(path, body = buildJsonObject { put("tab", tab); put("after", after) }).second!!
    private fun JsonObject.id() = getValue("id").jsonPrimitive.content
    private fun answer(id: String, result: String?) = post("/answer", body = buildJsonObject { put("id", id); put("result", result) })
    private suspend fun open(n: Int) = withTimeout(5_000) { while (opened.size < n) delay(10) }

    @Test
    fun `one tab answers one question after the other`() = runBlocking {
        val who = async(Dispatchers.IO) { signer.publicKey() }
        open(1)
        val first = page("t1")
        assertNull(first["event"])
        answer(first.id(), key.uppercase())
        assertEquals(key, who.await())

        // The tab is still there, so no second one opens.
        val signed = async(Dispatchers.IO) { signer.sign("""{"kind":32267,"content":"x"}""", key, Access.Browser) }
        val next = page("t1", "/next", first.id()).let { if (it.id().isEmpty()) page("t1", "/next", "") else it }
        assertEquals("32267", next.getValue("event").jsonObject.getValue("kind").jsonPrimitive.content)
        answer("something else", "wrong")
        answer(next.id(), "{}")
        assertEquals("{}", signed.await())
        assertEquals(1, opened.size)

        // Saying no is an answer too.
        val refused = async(Dispatchers.IO) { signer.sign("{}", key, Access.Browser) }
        val q = page("t1", "/next", "")
        answer(q.id(), null)
        assertNull(refused.await())
    }

    @Test
    fun `a closed tab is replaced and an old one steps aside`() = runBlocking {
        val first = async(Dispatchers.IO) { signer.publicKey() }
        open(1)
        page("t1")
        first.cancel()
        // Nobody answers here, so a new tab comes to the front at once.
        val again = async(Dispatchers.IO) { signer.publicKey() }
        open(2)
        val q = page("t2")
        assertTrue("gone" in page("t1", "/next", ""))
        answer(q.id(), key)
        assertEquals(key, again.await())
        // The tab was closed without a word. slot notices that nobody picks the question up.
        val last = async(Dispatchers.IO) { signer.publicKey() }
        open(3)
        assertNull(withTimeoutOrNull(100) { last.await() })
        last.cancel()
    }

    @Test
    fun `strangers get nothing`() = runBlocking {
        val waiting = async(Dispatchers.IO) { signer.publicKey() }
        open(1)
        val u = opened.last()
        assertEquals(403, post("/hello", token = "guess").first)
        assertEquals(403, post("/hello", origin = "https://evil.example").first)
        assertEquals(200, post("/hello", origin = "http://${u.authority}").first)
        // A foreign name that points to this computer.
        val said = Socket("127.0.0.1", u.port).use { s -> s.getOutputStream().write("GET / HTTP/1.1\r\nHost: evil.example\r\nConnection: close\r\n\r\n".toByteArray()); s.getInputStream().bufferedReader().readLine() }
        assertTrue("403" in said, said)
        val html = http.send(HttpRequest.newBuilder(URI("http://${u.authority}/")).build(), HttpResponse.BodyHandlers.ofString())
        assertEquals(200, html.statusCode())
        assertTrue("default-src 'none'" in html.headers().firstValue("Content-Security-Policy").get())
        assertTrue(u.fragment !in html.body())
        assertEquals("127.0.0.1", u.host)
        waiting.cancel()
        if (System.getenv("SLOT_PAGE") != null) byHand()
    }

    /** Keeps the page up for a real browser: tools write the address down and drive it. */
    private suspend fun byHand() {
        val note = java.io.File(System.getenv("SLOT_PAGE"))
        val live = BrowserSigner { note.writeText(it) }
        val got = withTimeoutOrNull(60_000) { listOf(live.publicKey()) + listOf(24242, 32267, 3063).map { live.sign("""{"kind":$it,"content":"x","tags":[],"created_at":5,"id":"1","sig":""}""", key, Access.Browser) } }
        java.io.File(note.path + ".result").writeText(got.toString())
    }
}
