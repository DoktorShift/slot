package dev.slot.core.net

import com.vitorpamplona.quartz.nip01Core.core.Event
import com.vitorpamplona.quartz.nip01Core.crypto.KeyPair
import com.vitorpamplona.quartz.nip01Core.relay.client.INostrClient
import com.vitorpamplona.quartz.nip01Core.relay.client.accessories.publishAndCollectResults
import com.vitorpamplona.quartz.nip01Core.relay.client.reqs.DynamicSubscription
import com.vitorpamplona.quartz.nip01Core.relay.filters.Filter
import com.vitorpamplona.quartz.nip01Core.relay.normalizer.NormalizedRelayUrl
import com.vitorpamplona.quartz.nip01Core.signers.EventTemplate
import com.vitorpamplona.quartz.nip01Core.signers.NostrSignerInternal
import com.vitorpamplona.quartz.nip46RemoteSigner.BunkerRequest
import com.vitorpamplona.quartz.nip46RemoteSigner.BunkerRequestSign
import com.vitorpamplona.quartz.nip46RemoteSigner.BunkerResponse
import com.vitorpamplona.quartz.nip46RemoteSigner.BunkerResponseError
import com.vitorpamplona.quartz.nip46RemoteSigner.BunkerResponseEvent
import com.vitorpamplona.quartz.nip46RemoteSigner.NostrConnectEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One profile's line to its signer app (NIP-46), made for a person at the other end.
 *
 * Quartz's own remote signer gives an answer about two minutes and forgets the request afterwards.
 * People look for their phone, unlock it and read. So here a request stays answerable for as long as
 * slot is open, an approval that comes late still counts, and what was approved is never asked again.
 */
internal class RemoteLink(
    key: KeyPair,
    private val signerKey: String,
    private val on: Set<NormalizedRelayUrl>,
    private val client: INostrClient,
    private val scope: CoroutineScope,
    /** The signer wants a confirmation on its own page, and later: it no longer does. */
    private val page: (String) -> Unit,
    private val pageDone: (String) -> Unit,
    /** An approval arrived that nobody was waiting for anymore. */
    private val late: () -> Unit = {},
) {
    private val me = NostrSignerInternal(key)
    private val answers = MutableStateFlow<Map<String, BunkerResponse>>(emptyMap())
    private val pages = MutableStateFlow<Map<String, String>>(emptyMap())

    /** The requests that went out for each record, by the record's id. */
    private val asked = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    private val awaited = MutableStateFlow<Set<String>>(emptySet())

    private val line = DynamicSubscription(
        client,
        { on.associateWith { listOf(Filter(kinds = listOf(NostrConnectEvent.KIND), tags = mapOf("p" to listOf(me.pubKey)))) } },
    ) { event ->
        // Anyone can write to this address. Only the signer's own words count.
        if (event is NostrConnectEvent && event.pubKey == signerKey) scope.launch { receive(event) }
    }

    fun open() = line.refresh()
    fun close() = line.close()

    private suspend fun receive(event: NostrConnectEvent) {
        val answer = runCatching { event.decryptMessage(me) as? BunkerResponse }.getOrNull() ?: return
        if (answer.result == BunkerResponse.RESULT_AUTH_URL) {
            val url = answer.error ?: return
            pages.update { it + (answer.id to url) }
            return page(url)
        }
        // Relays deliver the same answer more than once. The first one stands.
        answers.update { known -> if (answer.id in known) known else (if (known.size < KEPT) known else known.entries.drop(1).associate { it.toPair() }) + (answer.id to answer) }
        pages.value[answer.id]?.let(pageDone)
        if (answer !is BunkerResponseError && answer.id !in awaited.value && asked.value.values.any { answer.id in it }) late()
    }

    /** Sends one request and waits for its answer. [earlier] are requests for the same thing whose approval counts too. */
    suspend fun ask(request: BunkerRequest, patienceMs: Long, earlier: List<String> = emptyList(), delivered: () -> Unit = {}): BunkerResponse = coroutineScope {
        val event = NostrConnectEvent.create(request, signerKey, me)
        val ids = (earlier + request.id).toSet()
        awaited.update { it + ids }
        val sending = launch {
            send(event)?.let { throw SignerProblem(SignerProblem.Kind.Unreachable, detail = it) }
            delivered()
            // A phone may have been asleep. This repeats the very same message, which signers recognise
            // and show only once. They ignore messages older than five minutes.
            for (pause in AGAIN) { delay(pause); client.publish(event, on) }
        }
        try {
            withTimeoutOrNull(patienceMs) {
                answers.mapNotNull { a -> earlier.firstNotNullOfOrNull { a[it].takeIf { r -> r !is BunkerResponseError } } ?: a[request.id] }.first()
            } ?: throw SignerProblem(SignerProblem.Kind.Silent)
        } finally {
            sending.cancel()
            awaited.update { it - ids }
        }
    }

    /** Null when at least one relay took the message, otherwise what they said. */
    private suspend fun send(event: Event): String? {
        var said = ""
        for (pause in RETRY) {
            delay(pause)
            val replies = client.publishAndCollectResults(event, on, SEND_SECONDS, untilFirstAccept = true).values
            if (replies.any { it.accepted }) return null
            said = replies.filter { !it.isTransportFailure }.joinToString { it.message }.take(200)
            // Some relays count messages. Waiting helps with that, but knocking on after a ban only prolongs it.
            if ("banned" in said || (pause > 0 && "rate" !in said)) break
        }
        return said
    }

    /** The approved [record], from an approval that already came or from asking now. */
    suspend fun sign(record: Event, patienceMs: Long, delivered: () -> Unit): Event {
        val earlier = asked.value[record.id].orEmpty()
        val done = earlier.firstNotNullOfOrNull { answers.value[it].takeIf { r -> r !is BunkerResponseError } }
        val answer = done ?: run {
            val request = BunkerRequestSign(event = EventTemplate(record.createdAt, record.kind, record.tags, record.content))
            asked.update { it + (record.id to earlier + request.id) }
            ask(request, patienceMs, earlier, delivered)
        }
        if (answer is BunkerResponseError) throw SignerProblem(SignerProblem.Kind.Declined, detail = answer.error?.take(200))
        return (answer as? BunkerResponseEvent)?.event ?: throw SignerProblem(SignerProblem.Kind.Altered)
    }

    /** Drops what came back for [record], because it can't be used. The next question gets a new answer. */
    fun forget(record: Event) {
        val ids = asked.value[record.id].orEmpty().toSet()
        asked.update { it - record.id }
        answers.update { it - ids }
    }

    /** Tells the signer something without waiting for an answer. */
    suspend fun tell(request: BunkerRequest) { send(NostrConnectEvent.create(request, signerKey, me)) }

    private companion object {
        const val SEND_SECONDS = 10L
        const val KEPT = 200
        val RETRY = listOf(0L, 3_000L, 20_000L, 45_000L)
        val AGAIN = listOf(30_000L, 90_000L)
    }
}
