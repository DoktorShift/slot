package dev.slot.core.desktop

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import dev.slot.core.io.toHex
import dev.slot.core.model.Access
import dev.slot.core.net.SignerProblem
import dev.slot.core.platform.DeviceSigner
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.InetAddress
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.Executors
import kotlin.concurrent.thread

/**
 * Lets a signer extension in the person's browser sign for slot on a computer (NIP-07).
 *
 * Extensions only talk to web pages. So slot serves one small page on this computer, opens it in the
 * browser and hands it one question at a time. The server listens only on this computer, answers only
 * to its own name, and speaks only to pages that know a secret made anew at every start.
 */
class BrowserSigner(private val open: (String) -> Unit) : DeviceSigner {
    private class Question(val id: String, val event: JsonElement?) {
        val seen = CompletableDeferred<Unit>()

        /** What the extension returned, or null when the person said no. */
        val answer = CompletableDeferred<String?>()
    }

    override val access: Access = Access.Browser
    private val secret = random()
    private val turn = Mutex()
    private val question = MutableStateFlow<Question?>(null)

    /** The page that spoke up last. An older one is told to step aside. */
    @Volatile private var tab: String? = null
    private var server: HttpServer? = null
    private val address get() = "127.0.0.1:${server!!.address.port}"

    /** Only the page itself can find out whether there is an extension, and it helps when there is none. */
    override suspend fun available() = true

    override suspend fun publicKey(): String {
        val key = ask(null) ?: throw SignerProblem(SignerProblem.Kind.Declined)
        return key.lowercase().takeIf { KEY.matches(it) } ?: throw SignerProblem(SignerProblem.Kind.WrongIdentity)
    }

    override suspend fun sign(eventJson: String, publicKey: String, access: Access): String? = ask(Json.parseToJsonElement(eventJson))

    private suspend fun ask(event: JsonElement?): String? = turn.withLock {
        withContext(Dispatchers.IO) { start() }
        val q = Question(random(), event)
        question.value = q
        var answered = false
        try {
            // An open page picks the question up at once. Otherwise the tab was closed and a new one is needed.
            if (tab == null || withTimeoutOrNull(1_500) { q.seen.await() } == null) open("http://$address/#$secret")
            q.answer.await().also { answered = true }
        } finally {
            // Whoever gave up waiting may not have found the tab. Next time a new one comes to the front.
            if (!answered) tab = null
            question.value = null
        }
    }

    @Synchronized
    private fun start() {
        if (server != null) return
        // Threads made here must not keep slot alive after its window is closed. They inherit that from this one.
        thread(isDaemon = true) {
            server = HttpServer.create(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0).apply {
                executor = Executors.newCachedThreadPool { r -> Thread(r, "slot-browser").apply { isDaemon = true } }
                createContext("/") { x -> x.use { runCatching { handle(it) }.onFailure { _ -> runCatching { x.reply(500, "text/plain", ByteArray(0)) } } } }
                start()
            }
        }.join()
        checkNotNull(server) { "no local port" }
    }

    private fun handle(x: HttpExchange) {
        // Another site can make a browser call this address under its own name. It gets nothing.
        if (x.requestHeaders.getFirst("Host") != address) return x.reply(403, "text/plain", ByteArray(0))
        val path = x.requestURI.path
        if (x.requestMethod == "GET") {
            val (file, type) = PAGES[path] ?: return x.reply(404, "text/plain", ByteArray(0))
            return x.reply(200, type, BrowserSigner::class.java.getResourceAsStream("/browser/$file")!!.readBytes())
        }
        val known = MessageDigest.isEqual(x.requestHeaders.getFirst("X-Slot").orEmpty().toByteArray(), secret.toByteArray())
        val origin = x.requestHeaders.getFirst("Origin")
        if (x.requestMethod != "POST" || !known || (origin != null && origin != "http://$address")) return x.reply(403, "text/plain", ByteArray(0))
        val body = Json.parseToJsonElement(x.requestBody.readNBytes(MAX_BODY).decodeToString()).jsonObject
        fun text(name: String) = body[name]?.jsonPrimitive?.contentOrNull
        when (path) {
            "/hello" -> { tab = text("tab"); x.json(state(question.value)) }
            "/next" -> {
                if (text("tab") != tab) return x.json(buildJsonObject { put("gone", true) })
                // Held until something changes, so that the page doesn't have to ask over and over.
                val next = runBlocking { withTimeoutOrNull(HOLD) { question.first { it?.id.orEmpty() != text("after").orEmpty() }.let { state(it) } } ?: state(question.value) }
                x.json(next)
            }
            "/answer" -> {
                question.value?.takeIf { it.id == text("id") }?.answer?.complete(text("result"))
                x.json(JsonObject(emptyMap()))
            }
            else -> x.reply(404, "text/plain", ByteArray(0))
        }
    }

    private fun state(q: Question?) = buildJsonObject {
        q?.seen?.complete(Unit)
        put("id", q?.id.orEmpty())
        q?.event?.let { put("event", it) }
    }

    private fun HttpExchange.json(o: JsonObject) = reply(200, "application/json", o.toString().toByteArray())

    private fun HttpExchange.reply(status: Int, type: String, bytes: ByteArray) {
        responseHeaders.apply {
            set("Content-Type", type)
            set("Cache-Control", "no-store")
            set("Referrer-Policy", "no-referrer")
            set("X-Content-Type-Options", "nosniff")
            set("Cross-Origin-Resource-Policy", "same-origin")
            set("Content-Security-Policy", POLICY)
        }
        sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
        if (bytes.isNotEmpty()) responseBody.write(bytes)
    }

    private companion object {
        const val HOLD = 20_000L
        const val MAX_BODY = 512 * 1024
        val KEY = Regex("[0-9a-f]{64}")
        val PAGES = mapOf(
            "/" to ("index.html" to "text/html; charset=utf-8"), "/page.js" to ("page.js" to "text/javascript; charset=utf-8"),
            "/page.css" to ("page.css" to "text/css; charset=utf-8"), "/slot.png" to ("slot.png" to "image/png"),
        )

        /** Only this page's own script runs, plus what the person's extensions bring along. */
        const val POLICY = "default-src 'none'; script-src 'self' chrome-extension: moz-extension: safari-web-extension:; style-src 'self'; img-src 'self'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'"
        fun random() = ByteArray(24).also { SecureRandom().nextBytes(it) }.toHex()
    }
}
