package dev.slot.core.net

import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.application.SoftwareApplicationEvent
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.asset.SoftwareAssetEvent
import com.vitorpamplona.quartz.experimental.zapstore.identityProof.IdentityProofEvent
import com.vitorpamplona.quartz.experimental.zapstore.identityProof.IdentityProofVerification
import com.vitorpamplona.quartz.nip01Core.core.Event
import com.vitorpamplona.quartz.nip01Core.metadata.MetadataEvent
import com.vitorpamplona.quartz.nip01Core.relay.filters.Filter
import com.vitorpamplona.quartz.nip01Core.relay.normalizer.isDialableFromOthers
import com.vitorpamplona.quartz.nip11RelayInfo.Nip11RelayInformation
import com.vitorpamplona.quartz.nip22Comments.CommentEvent
import com.vitorpamplona.quartz.nip51Lists.releaseArtifactSet.ReleaseArtifactSetEvent
import com.vitorpamplona.quartz.nip56Reports.ReportEvent
import com.vitorpamplona.quartz.nip57Zaps.ZapReceiptEvent
import com.vitorpamplona.quartz.nip65RelayList.AdvertisedRelayListEvent
import com.vitorpamplona.quartz.nip57Zaps.validate.ZapReceiptValidator
import com.vitorpamplona.quartz.utils.toLongValue
import dev.slot.core.model.Listing
import dev.slot.core.model.Picture
import dev.slot.core.model.Release
import dev.slot.core.publish.Versions
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/** An app as the store lists it right now. */
class ListedApp(
    val packageId: String,
    val listing: Listing,
    /** The public key that signed the listing: a developer, or the store's own indexer. */
    val publisher: String,
    val releases: List<Release>,
    val certificate: String?,
    val proofs: List<OwnershipProof>,
    /** Everyone who signed a record for this app. Comments can hang on any of them. */
    val publishers: List<String> = listOf(publisher),
) {
    fun ownerProof(now: Long) = proofs.filter { it.until > now }.maxByOrNull { it.createdAt }

    /** Zapstore found the app in public, and no developer has shown yet that it's theirs. */
    fun unclaimed(now: Long) = ownerProof(now) == null
}

class OwnershipProof(private val event: IdentityProofEvent) {
    val owner: String get() = event.pubKey
    val delegate: String? = event.tag("delegation")
    val createdAt: Long get() = event.createdAt
    val until: Long = event.expiry() ?: 0

    fun names(publicKey: String) = owner == publicKey || delegate == publicKey

    /**
     * Checks the app key's own signature, not only the store's word for it. Null when this device
     * can't check that kind of key.
     */
    fun signedBy(certificateDer: ByteArray, now: Long): Boolean? = when (event.verify(certificateDer, now)) {
        IdentityProofVerification.VALID -> true
        IdentityProofVerification.UNSUPPORTED_ALGORITHM -> null
        else -> false
    }
}

class PublicProfile(val id: String, val name: String?, val picture: String?, val lightning: String, val event: MetadataEvent, val relays: List<String>)

/** What the store charges a new publisher, when it says so. */
class EntryFee(val amount: Long, val unit: String, val page: String?)

/** Reads the public catalog. Knows nothing about secrets. */
class Catalog(private val relays: Relays, private val http: HttpClient, private val config: StoreConfig) {
    /** The app's entry, or null when the store has none. Throws [StoreUnreachable] when it can't be asked. */
    suspend fun find(packageId: String): ListedApp? {
        val events = relays.fetch(
            config.relay,
            Filter(kinds = listOf(Kinds.APP), tags = mapOf("d" to listOf(packageId)), limit = 20),
            Filter(kinds = listOf(Kinds.RELEASE, Kinds.ASSET), tags = mapOf("i" to listOf(packageId)), limit = 200),
        )
        val apps = events.filterIsInstance<SoftwareApplicationEvent>().filter { it.appId() == packageId }
        if (apps.isEmpty()) return null
        val assets = events.filterIsInstance<SoftwareAssetEvent>().associateBy { it.id }
        val releases = events.filterIsInstance<ReleaseArtifactSetEvent>().sortedByDescending { it.createdAt }
        val certificate = (releases.asSequence().flatMap { it.tagValues("e") }.mapNotNull { assets[it] } + assets.values.sortedByDescending { it.createdAt })
            .firstNotNullOfOrNull { it.apkCertificateHashes().firstOrNull()?.lowercase() }
        val proofs = certificate?.let { proofs(it) }.orEmpty()
        val now = kotlin.time.Clock.System.now().epochSeconds
        val owner = proofs.filter { it.until > now }.maxByOrNull { it.createdAt }?.owner
        val app = apps.firstOrNull { it.pubKey == owner } ?: apps.maxBy { it.createdAt }
        return ListedApp(
            packageId, listing(app), app.pubKey,
            releases.map { release(it, assets) }.sortedByDescending { it.versionCode }.distinctBy { it.versionCode },
            certificate, proofs, apps.map { it.pubKey }.distinct(),
        )
    }

    /** Ownership proofs in force for a certificate. Withdrawn and incomplete ones don't count. */
    suspend fun proofs(certificate: String): List<OwnershipProof> =
        relays.fetch(config.relay, Filter(kinds = listOf(Kinds.PROOF), tags = mapOf("d" to listOf(certificate)), limit = 20))
            .filterIsInstance<IdentityProofEvent>().filter { it.isWellFormed() && !it.isRevoked() && it.isForCertificate(certificate) }.map(::OwnershipProof)

    /** Apps a profile has listed. Used to fill the overview when someone connects a profile. */
    suspend fun publishedBy(publicKey: String): List<String> =
        relays.fetch(config.relay, Filter(kinds = listOf(Kinds.APP), authors = listOf(publicKey), limit = 500)).filterIsInstance<SoftwareApplicationEvent>().map { it.appId() }.distinct()

    /** Whether the store serves exactly these records to everyone. */
    suspend fun hasAll(ids: List<String>): Boolean {
        val found = relays.fetch(config.relay, Filter(ids = ids, limit = ids.size)).map { it.id }.toSet()
        return ids.all { it in found }
    }

    /**
     * The newest public profile: from the directories first, then from the places the profile itself
     * names. Null when it has none; throws [StoreUnreachable] when nobody could be asked.
     */
    suspend fun profile(publicKey: String): PublicProfile? {
        val filter = Filter(kinds = listOf(Kinds.PROFILE, Kinds.RELAYS), authors = listOf(publicKey), limit = 4)
        val first = ask(listOf(config.relay) + config.directories, filter)
        val home = first.filterIsInstance<AdvertisedRelayListEvent>().maxByOrNull { it.createdAt }
            ?.allWriteRelaysNorm().orEmpty().filter { it.isDialableFromOthers() }.map { it.url }.distinct().take(4)
        val more = if (home.isEmpty()) emptyList() else runCatching { ask(home, filter) }.getOrElse { if (it is CancellationException) throw it else emptyList() }
        val newest = (first + more).filterIsInstance<MetadataEvent>().maxByOrNull { it.createdAt } ?: return null
        val meta = runCatching { newest.contactMetaData()?.apply { cleanBlankNames() } }.getOrNull()
        return PublicProfile(
            publicKey, meta?.bestName()?.trim()?.ifEmpty { null }, meta?.profilePicture()?.takeIf { it.startsWith("https://") },
            meta?.lud16?.trim().orEmpty(), newest, home,
        )
    }

    /** Asks several relays at once. Fails only when none of them answers. */
    private suspend fun ask(from: List<String>, vararg filters: Filter): List<Event> = coroutineScope {
        val answers = from.distinct().map { relay ->
            async { runCatching { relays.fetch(relay, *filters, timeoutMs = 5_000) }.onFailure { if (it is CancellationException) throw it } }
        }.awaitAll()
        if (answers.isNotEmpty() && answers.none { it.isSuccess }) throw StoreUnreachable("no relay answered")
        answers.flatMap { it.getOrDefault(emptyList()) }.distinctBy { it.id }
    }

    /** The store describes itself in public (NIP-11). A fee for new publishers would be announced there. */
    suspend fun entryFee(): EntryFee? = try {
        val text = http.get(config.relay.replaceFirst("ws", "http")) { header(HttpHeaders.Accept, "application/nostr+json") }.bodyAsText()
        val info = Nip11RelayInformation.fromJson(text)
        info.fees?.admission?.firstOrNull { (it.amount ?: 0) > 0 }?.let { EntryFee(it.amount!!, it.unit.orEmpty(), info.payments_url?.takeIf { p -> p.startsWith("https://") }) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        null
    }

    /** The number of the newest Bitcoin block, or null when nobody answers with one. */
    suspend fun block(): Long? = config.blockPages.firstNotNullOfOrNull { page ->
        try {
            withTimeoutOrNull(6_000) { http.get(page).bodyAsText().trim().toLongOrNull()?.takeIf { it in Versions.BLOCKS } }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }

    /** Comments, thanks and reports about an app. [publishers] are the keys its page was ever signed by. */
    suspend fun feedback(packageId: String, publishers: List<String>, me: String?, wallet: ThanksAddress.Works?): Feedback {
        val addresses = publishers.distinct().map { Events.address(it, packageId) }
        // Many wallet services leave the app out of their receipt. Those are found by who was paid, and sorted by the request inside.
        val paid = if (wallet?.service == null) null else Filter(kinds = listOf(ZapReceiptEvent.KIND), tags = mapOf("p" to publishers.distinct()), limit = 500)
        val events = ask(
            listOf(config.relay) + config.commentRelays,
            *listOfNotNull(
                Filter(kinds = listOf(Kinds.COMMENT), tags = mapOf("A" to addresses), limit = 200),
                Filter(kinds = listOf(Kinds.COMMENT), tags = mapOf("i" to listOf(packageId)), limit = 200),
                Filter(kinds = listOf(ReportEvent.KIND, ZapReceiptEvent.KIND), tags = mapOf("a" to addresses), limit = 200),
                paid,
            ).toTypedArray(),
        )
        val comments = events.filterIsInstance<CommentEvent>()
            .filter { c -> c.content.isNotBlank() && (c.rootAddressIds().any { it in addresses } || c.tagValues("i").contains(packageId)) }
            .sortedByDescending { it.createdAt }.take(200)
        // Anyone can write a receipt. Only the developer's own wallet service can write a true one.
        val receipts = if (wallet?.service == null) emptyList() else events.filterIsInstance<ZapReceiptEvent>().filter { r ->
            (r.tagValues("a") + r.zapRequest?.zappedAddresses().orEmpty()).any { it in addresses } && ZapReceiptValidator.validate(r, wallet.service, wallet.address) == ZapReceiptValidator.Result.Valid
        }
        val people = (comments.map { it.pubKey } + receipts.mapNotNull { it.zapSender() } + comments.flatMap { Mentions.people(it.content) } + receipts.flatMap { Mentions.people(it.zapRequest?.content.orEmpty()) }).distinct().take(300)
        val names = if (people.isEmpty()) emptyMap() else runCatching { ask(listOf(config.relay) + config.directories, Filter(kinds = listOf(Kinds.PROFILE), authors = people, limit = people.size)) }
            .getOrElse { if (it is CancellationException) throw it else emptyList() }
            .filterIsInstance<MetadataEvent>().groupBy { it.pubKey }.mapValues { (_, all) -> runCatching { all.maxBy { it.createdAt }.contactMetaData() }.getOrNull() }
        val answeredByMe = comments.filter { it.pubKey == me }.flatMap { it.replyEventIds() }.toSet()
        val called = names.mapNotNull { (key, who) -> who?.bestName()?.trim()?.ifEmpty { null }?.let { key to it } }.toMap()
        fun picture(key: String) = names[key]?.profilePicture()?.takeIf { it.startsWith("https://") }
        fun readable(text: String) = Mentions.readable(text, called, config::personLink)
        return Feedback(
            comments.map { c -> Comment(c, called[c.pubKey].orEmpty(), picture(c.pubKey), c.pubKey == me, c.id in answeredByMe, readable(c.content)) },
            receipts.map { r ->
                val who = r.zapSender().orEmpty()
                ThankYou(r.id, who, called[who].orEmpty(), picture(who), readable(r.zapRequest?.content.orEmpty()), r.createdAt, r.amount()?.toLongValue() ?: 0L)
            },
            events.filterIsInstance<ReportEvent>().filter { it.pubKey != me }.map { it.content.trim() },
        )
    }

    private fun listing(e: SoftwareApplicationEvent) = Listing(
        name = e.name().orEmpty(),
        summary = e.summary().orEmpty(),
        description = e.content,
        icon = e.icon()?.let { Picture(url = it) },
        pictures = e.images().map { Picture(url = it) },
        categories = e.topics(),
        website = e.url().orEmpty(),
        sourceCode = e.repository().orEmpty(),
        license = e.license().orEmpty(),
    )

    private fun release(e: ReleaseArtifactSetEvent, assets: Map<String, SoftwareAssetEvent>): Release {
        val asset = e.tagValues("e").firstNotNullOfOrNull { assets[it] }
        return Release(
            versionName = e.version().orEmpty(),
            versionCode = asset?.versionCode() ?: e.tag("version_code")?.toLongOrNull() ?: 0,
            notes = e.content,
            publishedAt = e.createdAt,
            sha256 = asset?.hash().orEmpty(),
            size = asset?.sizeInBytes()?.toLong() ?: 0,
            eventId = e.id,
            nips = asset?.supportedNips().orEmpty(),
        )
    }
}
