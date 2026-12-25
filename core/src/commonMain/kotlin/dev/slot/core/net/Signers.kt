package dev.slot.core.net

import com.vitorpamplona.quartz.nip01Core.core.Event
import com.vitorpamplona.quartz.nip01Core.crypto.KeyPair
import com.vitorpamplona.quartz.nip01Core.crypto.verify
import com.vitorpamplona.quartz.nip01Core.relay.client.accessories.subscribeEvents
import com.vitorpamplona.quartz.nip01Core.relay.filters.Filter
import com.vitorpamplona.quartz.nip01Core.relay.normalizer.NormalizedRelayUrl
import com.vitorpamplona.quartz.nip01Core.relay.normalizer.RelayUrlNormalizer
import com.vitorpamplona.quartz.nip01Core.signers.EventTemplate
import com.vitorpamplona.quartz.nip01Core.signers.NostrSignerInternal
import com.vitorpamplona.quartz.nip01Core.signers.SignerExceptions
import com.vitorpamplona.quartz.nip05DnsIdentifiers.Nip05Client
import com.vitorpamplona.quartz.nip05DnsIdentifiers.Nip05Fetcher
import com.vitorpamplona.quartz.nip05DnsIdentifiers.Nip05Id
import com.vitorpamplona.quartz.nip06KeyDerivation.Nip06
import com.vitorpamplona.quartz.nip19Bech32.decodePrivateKeyAsHexOrNull
import com.vitorpamplona.quartz.nip46RemoteSigner.BunkerClientMetadata
import com.vitorpamplona.quartz.nip46RemoteSigner.BunkerResponse
import com.vitorpamplona.quartz.nip46RemoteSigner.NostrConnectEvent
import com.vitorpamplona.quartz.nip46RemoteSigner.NostrConnectURI
import com.vitorpamplona.quartz.nip46RemoteSigner.signer.NostrSignerRemote
import com.vitorpamplona.quartz.nip49PrivKeyEnc.Nip49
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withTimeoutOrNull

class SignerProblem(val kind: Kind, cause: Throwable? = null) : Exception(kind.name, cause) {
    /** [WrongIdentity]: the signer answered with another profile's signature or changed the content. Never sent anywhere. */
    enum class Kind { Silent, Declined, WrongIdentity, Missing, BadCode, BadPassword }
}

/** Signs as exactly one profile. */
interface ProfileSigner {
    val publicKey: String
    suspend fun <T : Event> sign(template: EventTemplate<T>): T
}

/** The outcome of connecting: who it is, how to reach their signer, and the secret to keep. */
class Connected(val publicKey: String, val access: Access, val secret: ByteArray?)

class Signers(private val platform: Platform, private val relays: Relays, private val config: StoreConfig) {
    private val remote = HashMap<String, NostrSignerRemote>()
    private val metadata = BunkerClientMetadata(name = "slot")

    /** A page where the person's signer wants an approval. Shown as an offer; slot never opens it by itself. */
    val approvalPage = MutableStateFlow<String?>(null)
    private fun askToOpen(url: String) { if (url.startsWith("https://")) approvalPage.value = url }
    private fun settled(url: String) { approvalPage.compareAndSet(url, null) }

    suspend fun forProfile(profile: Profile): ProfileSigner {
        val raw: suspend (EventTemplate<out Event>) -> Event = when (val access = profile.access) {
            is Access.OnDevice -> {
                val key = platform.vault.get(profileVaultId(profile.id)) ?: throw SignerProblem(SignerProblem.Kind.Missing)
                val signer = NostrSignerInternal(KeyPair(key));
                { signer.sign<Event>(it.createdAt, it.kind, it.tags, it.content) }
            }
            is Access.Remote -> {
                val signer = remoteSigner(profile.id, access);
                { signer.sign<Event>(it.createdAt, it.kind, it.tags, it.content) }
            }
            is Access.PhoneSigner, is Access.Browser -> {
                val signer = platform.deviceSigner ?: throw SignerProblem(SignerProblem.Kind.Missing);
                { t ->
                    val unsigned = Event("", profile.id, t.createdAt, t.kind, t.tags, t.content, "").toJson()
                    Event.fromJson(signer.sign(unsigned, profile.id, access) ?: throw SignerProblem(SignerProblem.Kind.Declined))
                }
            }
        }
        return object : ProfileSigner {
            override val publicKey = profile.id

            override suspend fun <T : Event> sign(template: EventTemplate<T>): T {
                val event = translate { raw(template) }
                // A signer app can hold several identities. Whatever it answers, only this profile's
                // signature under exactly this content may leave slot.
                val same = event.pubKey == profile.id && event.kind == template.kind && event.content == template.content &&
                    event.createdAt == template.createdAt && event.tags.contentDeepEquals(template.tags) && event.verify()
                if (!same) throw SignerProblem(SignerProblem.Kind.WrongIdentity)
                @Suppress("UNCHECKED_CAST")
                return event as T
            }
        }
    }

    private suspend fun remoteSigner(profileId: String, access: Access.Remote): NostrSignerRemote = remote.getOrPut(profileId) {
        val link = platform.vault.get(linkVaultId(profileId)) ?: throw SignerProblem(SignerProblem.Kind.Missing)
        NostrSignerRemote(
            NostrSignerInternal(KeyPair(link)), access.signerKey, access.relays.map(RelayUrlNormalizer::normalize).toSet(),
            relays.client, PERMISSIONS, null, metadata, ::askToOpen, ::settled,
        ).apply {
            bindUserPubkey(profileId)
            openSubscription()
        }
    }

    fun forget(profileId: String) {
        remote.remove(profileId)?.closeSubscription()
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

    private suspend fun handshake(link: KeyPair, signerKey: String, on: Set<NormalizedRelayUrl>, secret: String?, connect: Boolean): Connected {
        val signer = NostrSignerRemote(NostrSignerInternal(link), signerKey, on, relays.client, PERMISSIONS, secret, metadata, ::askToOpen, ::settled)
        signer.openSubscription()
        try {
            val key = translate {
                if (connect) signer.connect()
                signer.getPublicKey()
            }
            return Connected(key, Access.Remote(signerKey, on.map { it.url }), link.privKey)
        } finally {
            signer.closeSubscription()
        }
    }

    /** A code for a signer app to scan. [code] is shown as a QR code and as text. */
    inner class Invitation internal constructor(private val link: KeyPair, private val secret: String, private val on: Set<NormalizedRelayUrl>) {
        val code: String = NostrConnectURI.buildNostrConnect(link.pubKey.toHex(), on, secret, PERMISSIONS, "slot")

        /** Waits until a signer app answers this code. */
        suspend fun await(): Connected {
            val me = NostrSignerInternal(link)
            val filter = Filter(kinds = listOf(NostrConnectEvent.KIND), tags = mapOf("p" to listOf(me.pubKey)))
            val signerKey = relays.client.subscribeEvents(on.associateWith { listOf(filter) }).mapNotNull { event ->
                val message = runCatching { (event as? NostrConnectEvent)?.decryptMessage(me) as? BunkerResponse }.getOrNull()
                // Only an answer that repeats this code's secret comes from the app that scanned it.
                event.pubKey.takeIf { message?.result == secret }
            }.first()
            return handshake(link, signerKey, on, secret, connect = false)
        }
    }

    fun invite(): Invitation = Invitation(KeyPair(), KeyPair().pubKey.toHex().take(32), config.signerRelays.map(RelayUrlNormalizer::normalize).toSet())

    suspend fun connectDevice(): Connected {
        val signer = platform.deviceSigner ?: throw SignerProblem(SignerProblem.Kind.Missing)
        val key = withTimeoutOrNull(120_000) { signer.publicKey() } ?: throw SignerProblem(SignerProblem.Kind.Silent)
        return Connected(key, signer.access, null)
    }

    private suspend fun <T> translate(block: suspend () -> T): T = try {
        block()
    } catch (e: SignerExceptions.TimedOutException) {
        throw SignerProblem(SignerProblem.Kind.Silent, e)
    } catch (e: SignerExceptions.SignerNotFoundException) {
        throw SignerProblem(SignerProblem.Kind.Missing, e)
    } catch (e: SignerExceptions) {
        throw SignerProblem(SignerProblem.Kind.Declined, e)
    }

    private companion object {
        val SPACES = Regex("\\s+")
        val PERMISSIONS = listOf(Kinds.UPLOAD_AUTH, Kinds.APP, Kinds.ASSET, Kinds.RELEASE, Kinds.PROOF, Kinds.DELETION)
            .joinToString(",", prefix = "get_public_key,") { "sign_event:$it" }
    }
}
