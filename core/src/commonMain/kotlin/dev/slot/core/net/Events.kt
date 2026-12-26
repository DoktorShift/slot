package dev.slot.core.net

import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.application.SoftwareApplicationEvent
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.application.icon
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.application.images
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.application.license
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.application.platforms
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.application.repository
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.application.summary
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.application.url
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.asset.SoftwareAssetEvent
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.asset.apkCertificateHash
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.asset.filename
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.asset.minPlatformVersion
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.asset.platforms
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.asset.supportedNips
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.asset.targetPlatformVersion
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.asset.versionCode
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.release.platforms
import com.vitorpamplona.quartz.experimental.nip82SoftwareApps.shared.Platform
import com.vitorpamplona.quartz.experimental.zapstore.identityProof.IdentityProofEvent
import com.vitorpamplona.quartz.nip01Core.core.Address
import com.vitorpamplona.quartz.nip01Core.core.Event
import com.vitorpamplona.quartz.nip01Core.hints.EventHintBundle
import com.vitorpamplona.quartz.nip01Core.metadata.MetadataEvent
import com.vitorpamplona.quartz.nip01Core.relay.normalizer.RelayUrlNormalizer
import com.vitorpamplona.quartz.nip01Core.signers.EventTemplate
import com.vitorpamplona.quartz.nip01Core.signers.eventTemplate
import com.vitorpamplona.quartz.nip01Core.tags.hashtags.HashtagTag
import com.vitorpamplona.quartz.nip01Core.tags.kinds.kind
import com.vitorpamplona.quartz.nip09Deletions.DeletionRequestEvent
import com.vitorpamplona.quartz.nip22Comments.CommentEvent
import com.vitorpamplona.quartz.nip51Lists.releaseArtifactSet.ReleaseArtifactSetEvent
import com.vitorpamplona.quartz.nip65RelayList.AdvertisedRelayListEvent
import com.vitorpamplona.quartz.nip65RelayList.tags.AdvertisedRelayInfo
import com.vitorpamplona.quartz.nip65RelayList.tags.AdvertisedRelayType
import com.vitorpamplona.quartz.nipB7Blossom.BlossomAuthorizationEvent
import com.vitorpamplona.quartz.nipB7Blossom.tags.BlossomHashTag
import com.vitorpamplona.quartz.utils.TimeUtils
import dev.slot.core.model.Draft
import dev.slot.core.model.Listing

object Kinds {
    const val PROFILE = MetadataEvent.KIND
    const val RELAYS = AdvertisedRelayListEvent.KIND
    const val DELETION = DeletionRequestEvent.KIND
    const val COMMENT = CommentEvent.KIND
    const val ASSET = SoftwareAssetEvent.KIND
    const val RELEASE = ReleaseArtifactSetEvent.KIND
    const val PROOF = IdentityProofEvent.KIND
    const val APP = SoftwareApplicationEvent.KIND
    const val UPLOAD_AUTH = BlossomAuthorizationEvent.KIND
}

/**
 * The records Zapstore reads (NIP-82, NIP-C1), built with Quartz and tag for tag as Zapstore's own
 * tool `zsp` writes them. StoreTest publishes with both and compares them.
 */
object Events {
    const val APK_MIME = "application/vnd.android.package-archive"

    /** Two years, the store's usual lifetime for an ownership proof. */
    const val PROOF_SECONDS = 2L * 365 * 24 * 60 * 60

    /** The store refuses records above 64 KB. Texts stay well below it, whatever the alphabet. */
    const val MAX_TEXT_BYTES = 40_000

    fun app(packageId: String, listing: Listing, abis: List<String>, now: Long): EventTemplate<SoftwareApplicationEvent> =
        SoftwareApplicationEvent.build(packageId, listing.name.trim(), listing.description.trim().limited(), now) {
            listing.summary.given { summary(it) }
            listing.icon?.url.given { icon(it) }
            images(listing.pictures.mapNotNull { it.url }.distinct())
            listing.categories.map { it.trim() }.filter { it.isNotEmpty() }.sorted().distinct().forEach { add(HashtagTag.assemble(it)) }
            listing.website.given { url(it) }
            listing.sourceCode.given { repository(it) }
            platforms(platformsOf(abis))
            listing.license.given { license(it) }
        }

    fun asset(packageId: String, draft: Draft, url: String, now: Long): EventTemplate<SoftwareAssetEvent> =
        SoftwareAssetEvent.build(packageId, APK_MIME, draft.file.sha256, draft.version, url, draft.file.size.toInt(), now) {
            platforms(platformsOf(draft.abis))
            if (draft.minSdk > 0) minPlatformVersion(draft.minSdk.toString())
            if (draft.targetSdk > 0) targetPlatformVersion(draft.targetSdk.toString())
            filename(publicFileName(packageId, draft.version))
            supportedNips(draft.nips)
            versionCode(draft.versionCode)
            apkCertificateHash(requireNotNull(draft.certificate) { "the file isn't sealed" })
            // Zapstore's own addition: older certificates of a rotated key.
            draft.ancestors.forEach { add(arrayOf("apk_certificate_ancestor", it)) }
        }

    fun release(packageId: String, publicKey: String, draft: Draft, assetId: String, relay: String, now: Long): EventTemplate<ReleaseArtifactSetEvent> =
        ReleaseArtifactSetEvent.buildSoftwareRelease(packageId, draft.version, "main", emptyList(), draft.notes.trim().limited(), now) {
            platforms(platformsOf(draft.abis))
            // As zsp writes them, with the relay address exactly as the store names itself.
            add(arrayOf("a", address(publicKey, packageId), relay))
            add(arrayOf("e", assetId, relay))
            add(arrayOf("version_code", draft.versionCode.toString()))
        }

    fun address(publicKey: String, packageId: String) = Address.assemble(Kinds.APP, publicKey, packageId)

    fun proofMessage(publicKey: String, now: Long, until: Long): ByteArray =
        IdentityProofEvent.signedMessage(now, until, publicKey).encodeToByteArray()

    fun proof(certificate: String, signatureBase64: String, now: Long, until: Long): EventTemplate<IdentityProofEvent> =
        IdentityProofEvent.build(certificate, signatureBase64, until, now)

    /** Takes an app off the store. Zapstore removes every record of it, its own indexed ones too, and stops indexing. */
    fun removal(packageId: String, publicKey: String, now: Long): EventTemplate<DeletionRequestEvent> = eventTemplate(Kinds.DELETION, "", now) {
        add(arrayOf("a", address(publicKey, packageId)))
        kind(Kinds.APP)
    }

    /** Permission to upload exactly these files to the given servers, for one hour unless it [lasts] longer. */
    fun uploadAuth(hashes: List<String>, servers: List<String>, now: Long, lasts: Long = 3600): EventTemplate<BlossomAuthorizationEvent> =
        BlossomAuthorizationEvent.build("upload", "Upload files with slot", servers = servers, expiration = now + lasts, createdAt = now) {
            hashes.distinct().forEach { add(BlossomHashTag.assemble(it)) }
        }

    /** A new profile, or changes to an existing one that keep everything slot doesn't know about. */
    fun profile(name: String, picture: String?, lightning: String, now: Long, before: MetadataEvent? = null): EventTemplate<MetadataEvent> =
        if (before == null) MetadataEvent.createNew(name = name, displayName = name, picture = picture, lnAddress = lightning.ifBlank { null }, createdAt = now)
        else MetadataEvent.updateFromPast(
            before,
            // A profile may use a handle in "name" next to its display name. Only what people see changes.
            name = if (before.contactMetaData()?.displayName.isNullOrBlank()) name else null,
            displayName = name, picture = picture, lnAddress = lightning, createdAt = TimeUtils.nextCreatedAt(before.createdAt, now),
        )

    /** Where a new profile can be found and written to, so that people's comments reach it. */
    fun relays(relays: List<String>, now: Long): EventTemplate<AdvertisedRelayListEvent> =
        AdvertisedRelayListEvent.build(relays.map { AdvertisedRelayInfo(RelayUrlNormalizer.normalize(it), AdvertisedRelayType.BOTH) }, now)

    /** The developer's answer, in the thread where Zapstore and other apps show it. */
    fun reply(packageId: String, to: CommentEvent, text: String, relay: String, now: Long): EventTemplate<CommentEvent> =
        CommentEvent.replyBuilder(text.trim().limited(), EventHintBundle(to, RelayUrlNormalizer.normalize(relay)), now) {
            // Zapstore finds comments by app id as well as by address.
            add(arrayOf("i", packageId))
        }

    /** The developer's own comment on their app, tag for tag as Zapstore writes one. [version]: the one it is about. */
    fun comment(packageId: String, publisher: String, version: String?, text: String, now: Long): EventTemplate<CommentEvent> = eventTemplate(CommentEvent.KIND, text.trim().limited(), now) {
        val address = address(publisher, packageId)
        for ((app, kind, person) in listOf(Triple("A", "K", "P"), Triple("a", "k", "p"))) {
            add(arrayOf(app, address))
            add(arrayOf(kind, Kinds.APP.toString()))
            add(arrayOf(person, publisher))
        }
        add(arrayOf("i", packageId))
        version?.trim()?.takeIf { it.isNotEmpty() }?.let { add(arrayOf("v", it)) }
    }

    /** The file name people see when they download it. It never contains the name of the file on this device. */
    fun publicFileName(packageId: String, version: String) =
        "$packageId-$version.apk".map { if (it.isLetterOrDigit() || it in "._-") it else '_' }.joinToString("")

    private val Draft.version get() = versionName.ifBlank { versionCode.toString() }
    private fun platformsOf(abis: List<String>) = abis.map { "android-$it" }.sorted().distinct().ifEmpty { listOf(Platform.ANDROID_ARM64_V8A) }
    private inline fun String?.given(use: (String) -> Unit) { this?.trim()?.takeIf { it.isNotEmpty() }?.let(use) }

    private fun String.limited(): String {
        if (encodeToByteArray().size <= MAX_TEXT_BYTES) return this
        var end = length
        while (end > 0 && substring(0, end).encodeToByteArray().size > MAX_TEXT_BYTES) end = end * 9 / 10
        return substring(0, end).trimEnd()
    }
}

fun Event.tag(name: String): String? = tags.firstOrNull { it.size > 1 && it[0] == name }?.get(1)
fun Event.tagValues(name: String): List<String> = tags.filter { it.size > 1 && it[0] == name }.map { it[1] }
