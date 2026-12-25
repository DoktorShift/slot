package dev.slot.core

import com.vitorpamplona.quartz.nip01Core.core.Event
import com.vitorpamplona.quartz.nip01Core.crypto.KeyPair
import com.vitorpamplona.quartz.nip01Core.relay.normalizer.NormalizedRelayUrl
import com.vitorpamplona.quartz.nip01Core.relay.sockets.WebSocket
import com.vitorpamplona.quartz.nip01Core.relay.sockets.WebSocketListener
import com.vitorpamplona.quartz.nip01Core.relay.sockets.WebsocketBuilder
import com.vitorpamplona.quartz.nip01Core.signers.EventTemplate
import com.vitorpamplona.quartz.nip01Core.signers.NostrSignerInternal
import com.vitorpamplona.quartz.nip46RemoteSigner.BunkerRequest
import com.vitorpamplona.quartz.nip46RemoteSigner.BunkerResponse
import com.vitorpamplona.quartz.nip46RemoteSigner.NostrConnectEvent
import com.vitorpamplona.quartz.nip46RemoteSigner.NostrConnectURI
import dev.slot.core.io.toHex
import dev.slot.core.net.KtorSocket
import dev.slot.core.jvm.jvmHttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/** Meeting places in memory. Addresses ending in .test exist only here; everything else is the local store. */
class TestRelays(private val scope: CoroutineScope) : WebsocketBuilder {
    enum class Mood { Kind, Banning, Dead }

    class Place { @Volatile var mood = Mood.Kind; val received = CopyOnWriteArrayList<Event>(); val lines = CopyOnWriteArrayList<Line>() }

    val places = ConcurrentHashMap<String, Place>()
    private val http = jvmHttpClient()

    /** Everything addressed to someone at one of the places. */
    val ears = CopyOnWriteArrayList<suspend (String, Event) -> Unit>()

    fun place(url: String) = places.getOrPut(url.trimEnd('/')) { Place() }

    /** Delivers to whoever listens, twice, as real relays sometimes do. */
    fun deliver(url: String, event: Event) {
        for (line in place(url).lines) for ((id, to) in line.wanted) if (event.tags.any { it.size > 1 && it[0] == "p" && it[1] in to }) repeat(2) { line.say("""["EVENT","$id",${event.toJson()}]""") }
    }

    override fun build(url: NormalizedRelayUrl, out: WebSocketListener): WebSocket =
        if (".test" in url.url) Line(url.url, out) else KtorSocket(url, http, scope, out)

    inner class Line(private val url: String, private val out: WebSocketListener) : WebSocket {
        val wanted = ConcurrentHashMap<String, List<String>>()
        private val outbox = Channel<String>(Channel.UNLIMITED)
        @Volatile private var open = false
        fun say(text: String) { outbox.trySend(text) }
        override fun needsReconnect() = !open
        override fun connect() {
            if (place(url).mood == Mood.Dead) return out.onFailure(java.io.IOException("no route"), null, null)
            open = true
            place(url).lines += this
            scope.launch { out.onOpen(1, false); for (m in outbox) out.onMessage(m) }
        }
        override fun disconnect() { if (open) { open = false; place(url).lines -= this; outbox.close(); out.onClosed(1000, "") } }
        override fun send(msg: String): Boolean {
            if (!open) return false
            val m = Json.parseToJsonElement(msg).jsonArray
            when (m[0].jsonPrimitive.content) {
                "REQ" -> {
                    val id = m[1].jsonPrimitive.content
                    wanted[id] = m.drop(2).flatMap { f -> ((f as JsonObject)["#p"] as? JsonArray)?.map { it.jsonPrimitive.content }.orEmpty() }
                    say("""["EOSE","$id"]""")
                }
                "CLOSE" -> wanted.remove(m[1].jsonPrimitive.content)
                "EVENT" -> {
                    val event = Event.fromJson(m[1].toString())
                    place(url).received += event
                    if (place(url).mood == Mood.Banning) say("""["OK","${event.id}",false,"banned: too many rate-limit violations, try again later"]""")
                    else {
                        say("""["OK","${event.id}",true,""]""")
                        deliver(url, event)
                        for (ear in ears) scope.launch { ear(url, event) }
                    }
                }
            }
            return true
        }
    }
}

/**
 * A phone with a signer app, behaving as Amber does: it shows a message only once, ignores old ones,
 * and answers when its person gets around to it.
 */
class Phone(private val net: TestRelays, private val scope: CoroutineScope, val person: KeyPair = KeyPair()) {
    enum class Person { Approves, Declines, Away, SignsAsSomeoneElse, ChangesText }

    private val app = NostrSignerInternal(KeyPair())
    private val shown = ConcurrentHashMap.newKeySet<String>()
    val mood = MutableStateFlow(Person.Approves)
    val signerKey get() = app.pubKey
    val publicKey = person.pubKey.toHex()

    /** Every question that reached the screen, by method or by the kind of record. */
    val asked = CopyOnWriteArrayList<String>()

    /** Kinds it will sign before its person puts the phone away. Null means all. */
    @Volatile var until: Set<Int>? = null
    val withdrawn = MutableStateFlow(0)

    init {
        net.ears += { url, event -> if (event is NostrConnectEvent && event.recipientPubKey() == app.pubKey) heard(url, event) }
    }

    fun bunker(vararg places: String) = "bunker://${app.pubKey}?" + places.joinToString("&") { "relay=$it" } + "&secret=abc"

    /** Scans the code slot shows. */
    suspend fun scan(code: String) {
        val uri = NostrConnectURI.parseNostrConnect(code)!!
        for (r in uri.relays) net.deliver(r.url, NostrConnectEvent.create(BunkerResponse("hello", uri.secret, null), uri.clientPubKey, app))
    }

    private suspend fun heard(url: String, event: NostrConnectEvent) {
        if (!shown.add(event.id) || System.currentTimeMillis() / 1000 - event.createdAt > 300) return
        val request = event.decryptMessage(app) as? BunkerRequest ?: return
        suspend fun answer(result: String?, error: String? = null) = net.deliver(url, NostrConnectEvent.create(BunkerResponse(request.id, result, error), event.pubKey, app))
        when (request.method) {
            "connect" -> { asked += "connect"; answer("ack") }
            "get_public_key" -> answer(publicKey)
            "logout" -> withdrawn.update { it + 1 }
            "sign_event" -> {
                val wanted = EventTemplate.fromJson(request.params[0])
                asked += wanted.kind.toString()
                if (until?.contains(wanted.kind) == false) mood.first { until == null }
                when (mood.first { it != Person.Away }) {
                    Person.Declines -> answer(null, "rejected")
                    Person.SignsAsSomeoneElse -> answer(NostrSignerInternal(KeyPair()).sign(wanted).toJson())
                    Person.ChangesText -> answer(NostrSignerInternal(person).sign<Event>(wanted.createdAt, wanted.kind, wanted.tags, wanted.content + " ").toJson())
                    else -> answer(NostrSignerInternal(person).sign(wanted).toJson())
                }
            }
            else -> answer(null, "unknown method")
        }
    }

    /** The person takes the phone out of the pocket again. */
    fun back(now: Person = Person.Approves) { until = null; mood.value = Person.Away; mood.value = now }
}
