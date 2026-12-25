package dev.slot.core.net

import com.vitorpamplona.quartz.nip01Core.core.Event
import com.vitorpamplona.quartz.nip01Core.crypto.KeyPair
import com.vitorpamplona.quartz.nip01Core.crypto.verify
import com.vitorpamplona.quartz.nip01Core.relay.client.NostrClient
import com.vitorpamplona.quartz.nip01Core.relay.client.accessories.PublishResult
import com.vitorpamplona.quartz.nip01Core.relay.client.accessories.fetchAllWithHooks
import com.vitorpamplona.quartz.nip01Core.relay.client.accessories.publishAndCollectResults
import com.vitorpamplona.quartz.nip01Core.relay.client.accessories.subscribeEvents
import com.vitorpamplona.quartz.nip01Core.relay.filters.Filter
import com.vitorpamplona.quartz.nip01Core.relay.normalizer.NormalizedRelayUrl
import com.vitorpamplona.quartz.nip01Core.relay.normalizer.RelayUrlNormalizer
import com.vitorpamplona.quartz.nip01Core.relay.sockets.WebSocket
import com.vitorpamplona.quartz.nip01Core.relay.sockets.WebSocketListener
import com.vitorpamplona.quartz.nip01Core.relay.sockets.WebsocketBuilder
import com.vitorpamplona.quartz.nip01Core.signers.NostrSignerInternal
import com.vitorpamplona.quartz.nip46RemoteSigner.NostrConnectEvent
import com.vitorpamplona.quartz.utils.Log
import com.vitorpamplona.quartz.utils.LogSink
import com.vitorpamplona.quartz.utils.TimeUtils
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.readText
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Carries Quartz's relay protocol over Ktor, so one transport serves desktop, Android and web. */
internal class KtorSocket(
    private val url: NormalizedRelayUrl,
    private val http: HttpClient,
    private val scope: CoroutineScope,
    private val out: WebSocketListener,
) : WebSocket {
    @Volatile private var session: WebSocketSession? = null
    private var job: Job? = null

    override fun needsReconnect() = session == null

    override fun connect() {
        job = scope.launch {
            var opened = false
            try {
                http.webSocket(url.url) {
                    session = this
                    opened = true
                    out.onOpen(0, false)
                    for (frame in incoming) if (frame is Frame.Text) out.onMessage(frame.readText())
                }
                session = null
                out.onClosed(1000, "closed")
            } catch (e: CancellationException) {
                session = null
                throw e
            } catch (e: Throwable) {
                session = null
                if (opened) out.onClosed(1006, e.message ?: "lost") else out.onFailure(e, null, e.message)
            }
        }
    }

    override fun disconnect() {
        val open = session != null
        session = null
        job?.cancel()
        job = null
        if (open) out.onClosed(1000, "closed")
    }

    override fun send(msg: String): Boolean = session?.outgoing?.trySend(Frame.Text(msg))?.isSuccess == true
}

/** What a relay said about an event. [answered] is false when it stayed silent or unreachable. */
data class RelayReply(val accepted: Boolean, val answered: Boolean, val message: String)

/** Nobody answered. Never to be mistaken for "there is nothing". */
class StoreUnreachable(message: String) : Exception(message)

class Relays(http: HttpClient, scope: CoroutineScope, sockets: WebsocketBuilder? = null) {
    init {
        // The library's log lines can contain links and keys. slot writes none of them.
        Log.sink = LogSink { _, _, _, _ -> }
    }

    val client = NostrClient(
        sockets ?: object : WebsocketBuilder {
            override fun build(url: NormalizedRelayUrl, out: WebSocketListener): WebSocket = KtorSocket(url, http, scope, out)
        },
        scope,
    )

    fun start() = client.connect()

    /**
     * Stored events matching [filters]. Every returned event has a valid signature.
     * An empty list means the relay looked and has none; without an answer this throws [StoreUnreachable].
     */
    suspend fun fetch(relay: String, vararg filters: Filter, timeoutMs: Long = 12_000): List<Event> {
        val url = RelayUrlNormalizer.normalize(relay)
        val result = client.fetchAllWithHooks(mapOf(url to filters.toList()), timeoutMs) { _, _ -> true }
        if (!result.anyRelayServed) throw StoreUnreachable(result.doneReasons[url] ?: "no answer")
        return result.events.map { it.second }.distinctBy { it.id }.filter { it.verify() }
    }

    suspend fun publish(relay: String, event: Event, timeoutSeconds: Long = 20): RelayReply {
        val url = RelayUrlNormalizer.normalize(relay)
        val result = client.publishAndCollectResults(event, setOf(url), timeoutSeconds)[url]
            ?: return RelayReply(false, false, "")
        val silent = !result.accepted && (result.message == PublishResult.NO_RESPONSE || result.elapsedMs < 0)
        return RelayReply(result.accepted, !silent, result.message)
    }

    /** For public names and comments, never for app releases. True when at least one relay kept the record. */
    suspend fun announce(relays: List<String>, event: Event): Boolean =
        client.publishAndCollectResults(event, relays.mapNotNull(RelayUrlNormalizer::normalizeOrNull).toSet(), 8).values.any { it.accepted }

    /**
     * The first [want] of [candidates] that really carry a message right now, fastest first. Each one
     * gets a single throwaway message addressed to slot itself. A relay can be up and still refuse:
     * some allow only a few messages a minute per household, which a signer app and slot use up at once.
     */
    suspend fun delivering(candidates: List<String>, want: Int, withinMs: Long = 6_000): Set<NormalizedRelayUrl> = coroutineScope {
        val me = NostrSignerInternal(KeyPair())
        val urls = candidates.mapNotNull(RelayUrlNormalizer::normalizeOrNull).toSet()
        val good = MutableStateFlow(emptySet<NormalizedRelayUrl>())
        val listening = launch {
            client.subscribeEvents(urls.associateWith { listOf(Filter(kinds = listOf(NostrConnectEvent.KIND), tags = mapOf("p" to listOf(me.pubKey)))) }).collect { e ->
                urls.firstOrNull { it.url == e.content }?.let { url -> good.update { it + url } }
            }
        }
        val sending = launch {
            for (url in urls) launch {
                val probe = me.sign<Event>(TimeUtils.now(), NostrConnectEvent.KIND, arrayOf(arrayOf("p", me.pubKey)), url.url)
                delay(400)
                client.publish(probe, setOf(url))
                delay(2_000)
                // The first one may have been faster than the subscription.
                if (url !in good.value && client.publishAndCollectResults(probe, setOf(url), 2).values.none { it.accepted }) return@launch
            }
        }
        // One is enough to start with. A second gets a moment more, so that one failure doesn't cut the line.
        withTimeoutOrNull(withinMs) { good.first { it.isNotEmpty() } }
        if (good.value.isNotEmpty()) withTimeoutOrNull(2_500) { good.first { it.size >= want } }
        sending.cancel()
        listening.cancel()
        good.value.take(want).toSet()
    }
}
