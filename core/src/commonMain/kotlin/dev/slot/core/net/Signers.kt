package dev.slot.core.net

import com.vitorpamplona.quartz.nip01Core.core.Event
import com.vitorpamplona.quartz.nip01Core.crypto.EventHasher
import com.vitorpamplona.quartz.nip01Core.crypto.KeyPair
import com.vitorpamplona.quartz.nip01Core.crypto.verify
import com.vitorpamplona.quartz.nip01Core.relay.client.accessories.subscribeEvents
import com.vitorpamplona.quartz.nip01Core.relay.filters.Filter
import com.vitorpamplona.quartz.nip01Core.relay.normalizer.NormalizedRelayUrl
import com.vitorpamplona.quartz.nip01Core.relay.normalizer.RelayUrlNormalizer
import com.vitorpamplona.quartz.nip01Core.signers.EventTemplate
import com.vitorpamplona.quartz.nip01Core.signers.NostrSignerInternal
import com.vitorpamplona.quartz.nip05DnsIdentifiers.Nip05Client
import com.vitorpamplona.quartz.nip05DnsIdentifiers.Nip05Fetcher
import com.vitorpamplona.quartz.nip05DnsIdentifiers.Nip05Id
import com.vitorpamplona.quartz.nip06KeyDerivation.Nip06
import com.vitorpamplona.quartz.nip19Bech32.decodePrivateKeyAsHexOrNull
import com.vitorpamplona.quartz.nip46RemoteSigner.BunkerClientMetadata
import com.vitorpamplona.quartz.nip46RemoteSigner.BunkerRequestConnect
import com.vitorpamplona.quartz.nip46RemoteSigner.BunkerRequestGetPublicKey
import com.vitorpamplona.quartz.nip46RemoteSigner.BunkerRequestLogout
import com.vitorpamplona.quartz.nip46RemoteSigner.BunkerRequestSwitchRelays
import com.vitorpamplona.quartz.nip46RemoteSigner.BunkerResponse
import com.vitorpamplona.quartz.nip46RemoteSigner.NostrConnectEvent
import com.vitorpamplona.quartz.nip46RemoteSigner.NostrConnectURI
import com.vitorpamplona.quartz.nip46RemoteSigner.signer.ConnectResponse
import com.vitorpamplona.quartz.nip46RemoteSigner.signer.PubKeyResponse
import com.vitorpamplona.quartz.nip46RemoteSigner.signer.SignerResult
import com.vitorpamplona.quartz.nip46RemoteSigner.signer.SwitchRelaysResponse
import com.vitorpamplona.quartz.nip49PrivKeyEnc.Nip49
import com.vitorpamplona.quartz.utils.EventFactory
import dev.slot.core.io.hexToBytes
import dev.slot.core.io.toHex
import dev.slot.core.model.Access
import dev.slot.core.model.Profile
import dev.slot.core.platform.Platform
import dev.slot.core.platform.linkVaultId
import dev.slot.core.platform.profileVaultId
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class SignerProblem(val kind: Kind, cause: Throwable? = null, val detail: String? = null) : Exception(kind.name, cause) {
    /**
     * [WrongIdentity]: another profile signed. [Altered]: the signer changed the content. Neither is ever sent anywhere.
     * [Unreachable]: no relay carried the question, so the signer never saw it. [Silent]: it did, or may have, and didn't answer.
     */
    enum class Kind { Silent, Unreachable, Declined, WrongIdentity, Altered, Missing, BadCode, BadPassword }
}

/** Signs as exactly one profile. */
interface ProfileSigner {
    val publicKey: String
    suspend fun <T : Event> sign(template: EventTemplate<T>): T

    /**
     * Has several prepared records signed, together where the signer can show them together.
     * [signed] hears of each one at once, so an approval is kept even when the next one fails.
     * Records in [have] are done already and only counted. [about] is the app they are for.
     */
    suspend fun signAll(records: List<Event>, have: Set<String> = emptySet(), about: String? = null, signed: suspend (Event) -> Unit)
}

/** The outcome of connecting: who it is, how to reach their signer, and the secret to keep. */
class Connected(val publicKey: String, val access: Access, val secret: ByteArray?)

/** What a person is asked to approve right now, outside of slot. */
data class Waiting(
    val profileId: String,
    /** The app this is for, when it is part of a publication. */
    val appId: String?,
    val access: Access,
    /** What the records are, in the order slot asks. */
    val kinds: List<Int>,
    /** Positions in [kinds] that are approved. */
    val done: Set<Int>,
    /** True once the question is on its way to the signer. */
    val delivered: Boolean,
    val since: Long,
)

class Signers(private val platform: Platform, private val relays: Relays, private val config: StoreConfig, private val scope: CoroutineScope) {
    private val remote = HashMap<String, RemoteLink>()
    private val metadata = BunkerClientMetadata(config.about.name, config.about.url, config.about.image)

    /** Everything people are asked for right now, one entry per app or single record. */
    val waiting = MutableStateFlow<Map<String, Waiting>>(emptyMap())

    /** Profiles whose signer approved something after slot had stopped waiting for it. */
    val late = MutableSharedFlow<String>(extraBufferCapacity = 16)

    /** A page where the person's signer wants an approval. Shown as an offer; slot never opens it by itself. */
    val approvalPage = MutableStateFlow<String?>(null)
    private fun askToOpen(url: String) { if (url.startsWith("https://")) approvalPage.value = url }
    private fun settled(url: String) { approvalPage.compareAndSet(url, null) }

    suspend fun forProfile(profile: Profile): ProfileSigner {
        val access = profile.access
        val link = if (access is Access.Remote) link(profile.id, access) else null
        val key = if (access is Access.OnDevice) NostrSignerInternal(KeyPair(platform.vault.get(profileVaultId(profile.id)) ?: throw SignerProblem(SignerProblem.Kind.Missing))) else null
        val device = if (link == null && key == null) platform.deviceSigner ?: throw SignerProblem(SignerProblem.Kind.Missing) else null

        suspend fun raw(record: Event, delivered: () -> Unit): Event = when {
            key != null -> key.sign(record.createdAt, record.kind, record.tags, record.content)
            link != null -> link.sign(record, config.signerPatienceMs, delivered)
            else -> {
                delivered()
                // Some extensions never say that their window was closed.
                val json = withTimeoutOrNull(config.signerPatienceMs) { device!!.sign(record.toJson(), profile.id, access) ?: throw SignerProblem(SignerProblem.Kind.Declined) }
                Event.fromJson(json ?: throw SignerProblem(SignerProblem.Kind.Silent))
            }
        }

        // A signer can hold several identities. Whatever it answers, only this profile's signature
        // under exactly this content may leave slot.
        fun checked(e: Event, record: Event): Event {
            if (e.pubKey != profile.id) throw SignerProblem(SignerProblem.Kind.WrongIdentity)
            val same = e.kind == record.kind && e.content == record.content && e.createdAt == record.createdAt && e.tags.contentDeepEquals(record.tags)
            if (!same || !e.verify()) throw SignerProblem(SignerProblem.Kind.Altered)
            return e
        }

        return object : ProfileSigner {
            override val publicKey = profile.id

            override suspend fun <T : Event> sign(template: EventTemplate<T>): T {
                var result: Event? = null
                signAll(listOf(unsigned(profile.id, template))) { result = it }
                @Suppress("UNCHECKED_CAST")
                return result as T
            }

            override suspend fun signAll(records: List<Event>, have: Set<String>, about: String?, signed: suspend (Event) -> Unit) {
                val open = records.filter { it.id !in have }
                if (open.isEmpty()) return
                if (key != null) return open.forEach { signed(checked(raw(it) {}, it)) }
                val place = "${profile.id}/${about ?: records.first().id}"
                val mine = Waiting(profile.id, about, access, records.map { it.kind }, records.indices.filter { records[it].id in have }.toSet(), false, platform.now())
                waiting.update { it + (place to mine) }
                fun note(change: (Waiting) -> Waiting) = waiting.update { all -> all[place]?.let { all + (place to change(it)) } ?: all }
                val turn = Mutex()
                suspend fun one(record: Event) {
                    val answer = raw(record) { note { it.copy(delivered = true) } }
                    val e = try { checked(answer, record) } catch (e: SignerProblem) { link?.forget(record); throw e }
                    // What the person approved is kept, even if the next answer ends this round.
                    withContext(NonCancellable) { turn.withLock { signed(e) } }
                    note { it.copy(done = it.done + records.indexOf(record)) }
                }
                try {
                    // A signer app gets all questions at once and can show them as one. A window can only show one at a time.
                    if (link != null) coroutineScope { for (record in open) launch { one(record) } } else for (record in open) one(record)
                } finally {
                    waiting.update { it - place }
                }
            }
        }
    }

    private suspend fun link(profileId: String, access: Access.Remote): RemoteLink {
        remote[profileId]?.let { return it }
        val key = platform.vault.get(linkVaultId(profileId)) ?: throw SignerProblem(SignerProblem.Kind.Missing)
        return remote.getOrPut(profileId) {
            RemoteLink(KeyPair(key), access.signerKey, access.relays.mapNotNull(RelayUrlNormalizer::normalizeOrNull).toSet(), relays.client, scope, ::askToOpen, ::settled) { late.tryEmit(profileId) }
                .also { it.open() }
        }
    }

    /** Ends the line to a profile's signer app and says goodbye, so that no dead connection stays behind there. */
    suspend fun leave(profile: Profile) {
        val access = profile.access as? Access.Remote ?: return
        val link = runCatching { link(profile.id, access) }.getOrNull() ?: return
        remote.remove(profile.id)
        scope.launch { try { withTimeoutOrNull(15_000) { link.tell(BunkerRequestLogout()) } } finally { link.close() } }
    }

    /**
     * Accepts whatever an existing user is likely to paste: a signer link, a secret key, or a
     * password-protected key. The password is asked for only when needed ([needsPassword]).
     */
    suspend fun connect(pasted: String, password: String? = null): Connected {
        val text = pasted.trim().removePrefix("nostr:")
        return when {
            text.startsWith("bunker://") -> connectLink(text)
            // Twelve or more words (NIP-06), as other apps hand out for safekeeping.
            text.split(SPACES).size >= 12 -> {
                val words = text.lowercase().split(SPACES).joinToString(" ")
                if (!Nip06().isValidMnemonic(words)) throw SignerProblem(SignerProblem.Kind.BadCode)
                fromKey(Nip06().privateKeyFromMnemonic(words))
            }
            '@' in text -> connectName(text)
            text.startsWith("ncryptsec1") -> {
                val hex = try {
                    Nip49().decrypt(text, password.orEmpty())
                } catch (e: IllegalStateException) {
                    throw SignerProblem(if (e.message == "Couldn't decode key") SignerProblem.Kind.BadCode else SignerProblem.Kind.BadPassword, e)
                }
                fromKey(hex.hexToBytes())
            }
            else -> fromKey((decodePrivateKeyAsHexOrNull(text) ?: throw SignerProblem(SignerProblem.Kind.BadCode)).hexToBytes())
        }
    }

    fun needsPassword(pasted: String) = pasted.trim().removePrefix("nostr:").startsWith("ncryptsec1")

    fun create(): Connected = KeyPair().let { Connected(it.pubKey.toHex(), Access.OnDevice, it.privKey) }

    private fun fromKey(key: ByteArray): Connected {
        if (key.size != 32) throw SignerProblem(SignerProblem.Kind.BadCode)
        val pair = runCatching { KeyPair(key) }.getOrElse { throw SignerProblem(SignerProblem.Kind.BadCode, it) }
        return Connected(pair.pubKey.toHex(), Access.OnDevice, key)
    }

    private suspend fun connectLink(uri: String): Connected {
        val bunker = NostrConnectURI.parseBunker(uri)?.takeIf { it.relays.isNotEmpty() } ?: throw SignerProblem(SignerProblem.Kind.BadCode)
        val link = KeyPair()
        return handshake(link, bunker.remoteSignerPubKey, bunker.relays, bunker.secret, connect = true)
    }

    /** A name like maria@example.com whose provider also runs a signer (NIP-05 with NIP-46). */
    private suspend fun connectName(text: String): Connected {
        val name = Nip05Id.parse(text) ?: throw SignerProblem(SignerProblem.Kind.BadCode)
        val client = Nip05Client(object : Nip05Fetcher {
            override suspend fun fetch(url: String): String {
                val body = platform.http.get(url).bodyAsText()
                check(body.length < 1_000_000) { "answer too large" }
                return body
            }
        })
        val signer = try {
            client.loadRemoteSigner(name)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            throw SignerProblem(SignerProblem.Kind.Silent, e)
        } ?: throw SignerProblem(SignerProblem.Kind.BadCode)
        val connected = handshake(KeyPair(), signer.signerPubKey, signer.relays, null, connect = true)
        // The name promises one person. A signer that answers for someone else isn't theirs.
        if (connected.publicKey != signer.userPubKey) throw SignerProblem(SignerProblem.Kind.WrongIdentity)
        return connected
    }

    private suspend fun handshake(key: KeyPair, signerKey: String, on: Set<NormalizedRelayUrl>, secret: String?, connect: Boolean): Connected {
        val link = RemoteLink(key, signerKey, on, relays.client, scope, ::askToOpen, ::settled)
        link.open()
        try {
            if (connect) {
                val hello = link.ask(BunkerRequestConnect(remoteKey = signerKey, secret = secret, permissions = PERMISSIONS, clientMetadata = metadata), CONNECT_PATIENCE)
                if (ConnectResponse.parse(hello) !is SignerResult.RequestAddressed.Successful) throw SignerProblem(SignerProblem.Kind.Declined, detail = hello.error?.take(200))
            }
            val who = PubKeyResponse.parse(link.ask(BunkerRequestGetPublicKey(), CONNECT_PATIENCE)) as? SignerResult.RequestAddressed.Successful
                ?: throw SignerProblem(SignerProblem.Kind.Declined)
            // The signer may have a better place to meet. Not every signer knows the question, and none has to answer it.
            val moved = try {
                (SwitchRelaysResponse.parse(link.ask(BunkerRequestSwitchRelays(), 4_000)) as? SignerResult.RequestAddressed.Successful)?.result?.relays
            } catch (_: SignerProblem) {
                null
            }
            // The places that just worked stay on the list. A signer's own choice may be one that is down today.
            return Connected(who.result.pubkey, Access.Remote(signerKey, (moved.orEmpty() + on).distinct().take(MOST_PLACES).map { it.url }), key.privKey)
        } finally {
            link.close()
        }
    }

    /** A code for a signer app to scan. [code] is shown as a QR code and as text. */
    inner class Invitation internal constructor(private val link: KeyPair, private val secret: String, private val on: Set<NormalizedRelayUrl>) {
        val code: String = NostrConnectURI.buildNostrConnect(link.pubKey.toHex(), on, secret, PERMISSIONS, config.about.name, null, config.about.image)

        /** Waits until a signer app answers this code. [found] is called as soon as one does. */
        suspend fun await(found: () -> Unit = {}): Connected {
            val me = NostrSignerInternal(link)
            val filter = Filter(kinds = listOf(NostrConnectEvent.KIND), tags = mapOf("p" to listOf(me.pubKey)))
            val signerKey = relays.client.subscribeEvents(on.associateWith { listOf(filter) }).mapNotNull { event ->
                val message = runCatching { (event as? NostrConnectEvent)?.decryptMessage(me) as? BunkerResponse }.getOrNull()
                // Only an answer that repeats this code's secret comes from the app that scanned it.
                event.pubKey.takeIf { message?.result == secret }
            }.first()
            found()
            return handshake(link, signerKey, on, secret, connect = false)
        }
    }

    /**
     * A code whose meeting places have just proven that they deliver messages. Null when none does.
     * A relay that refuses a signer's answers looks to people like a signer app that is broken.
     */
    suspend fun invite(): Invitation? {
        val on = relays.delivering(config.signerRelays, want = 2)
        return if (on.isEmpty()) null else Invitation(KeyPair(), KeyPair().pubKey.toHex().take(20), on)
    }

    suspend fun connectDevice(): Connected {
        val signer = platform.deviceSigner ?: throw SignerProblem(SignerProblem.Kind.Missing)
        val key = withTimeoutOrNull(config.signerPatienceMs) { signer.publicKey() } ?: throw SignerProblem(SignerProblem.Kind.Silent)
        return Connected(key, signer.access, null)
    }

    companion object {
        private const val CONNECT_PATIENCE = 120_000L
        private const val MOST_PLACES = 4
        private val SPACES = Regex("\\s+")

        /** What publishing needs, so a signer can offer to remember it. Changes to the profile itself are always asked. */
        val ROUTINE = listOf(Kinds.UPLOAD_AUTH, Kinds.APP, Kinds.ASSET, Kinds.RELEASE, Kinds.PROOF, Kinds.DELETION, Kinds.COMMENT)
        private val PERMISSIONS = ROUTINE.joinToString(",", prefix = "get_public_key,") { "sign_event:$it" }

        /** The finished record, with the id it will have, waiting for its signature. */
        fun unsigned(publicKey: String, t: EventTemplate<out Event>) =
            EventFactory.create<Event>(EventHasher.hashId(publicKey, t.createdAt, t.kind, t.tags, t.content), publicKey, t.createdAt, t.kind, t.tags, t.content, "")
    }
}
