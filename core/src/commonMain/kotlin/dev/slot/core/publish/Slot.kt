package dev.slot.core.publish

import com.vitorpamplona.quartz.nip01Core.relay.sockets.WebsocketBuilder
import com.vitorpamplona.quartz.nip01Core.signers.EventTemplate
import com.vitorpamplona.quartz.nip19Bech32.toNpub
import com.vitorpamplona.quartz.nip22Comments.CommentEvent
import com.vitorpamplona.quartz.nip49PrivKeyEnc.Nip49
import dev.slot.core.apk.AppFacts
import dev.slot.core.apk.AppFile
import dev.slot.core.apk.FileKind
import dev.slot.core.apk.FileProblem
import dev.slot.core.apk.IconParts
import dev.slot.core.apk.Inspection
import dev.slot.core.apk.Kit
import dev.slot.core.apk.NotAnArchive
import dev.slot.core.apk.Zip
import dev.slot.core.apk.ZipEntry
import dev.slot.core.io.ByteSource
import dev.slot.core.io.hexToBytes
import dev.slot.core.io.readAll
import dev.slot.core.io.sha256
import dev.slot.core.io.toHex
import dev.slot.core.model.Access
import dev.slot.core.model.Checked
import dev.slot.core.model.Door
import dev.slot.core.model.Draft
import dev.slot.core.model.GoogleChoice
import dev.slot.core.model.Job
import dev.slot.core.model.JobKind
import dev.slot.core.model.Listing
import dev.slot.core.model.Packed
import dev.slot.core.model.Picture
import dev.slot.core.model.Profile
import dev.slot.core.model.Recovery
import dev.slot.core.model.Seal
import dev.slot.core.model.Settings
import dev.slot.core.model.SetupNote
import dev.slot.core.model.SlotApp
import dev.slot.core.model.SlotState
import dev.slot.core.model.Spot
import dev.slot.core.model.Stop
import dev.slot.core.model.StoredFile
import dev.slot.core.model.Trouble
import dev.slot.core.net.Catalog
import dev.slot.core.net.Comment
import dev.slot.core.net.Connected
import dev.slot.core.net.Events
import dev.slot.core.net.Feedback
import dev.slot.core.net.Files
import dev.slot.core.net.ListedApp
import dev.slot.core.net.Relays
import dev.slot.core.net.SignerProblem
import dev.slot.core.net.Signers
import dev.slot.core.net.StoreConfig
import dev.slot.core.net.StoreUnreachable
import dev.slot.core.net.Thanks
import dev.slot.core.net.ThanksAddress
import dev.slot.core.platform.PickedFile
import dev.slot.core.platform.Platform
import dev.slot.core.platform.SealFailed
import dev.slot.core.platform.SealSecret
import dev.slot.core.platform.linkVaultId
import dev.slot.core.platform.profileVaultId
import dev.slot.core.platform.vaultId
import io.ktor.http.encodeURLParameter
import kotlin.io.encoding.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job as CoroutineJob
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** What has to happen to a file's seal before phones will accept it. */
enum class SealPlan {
    /** The file already carries the right seal and slot can prove who owns it. */
    Keep,

    /** Nobody can have this app yet as an update path: slot makes the app its own seal. */
    Create,

    /** Another tool sealed the file. Only the person knows whether anyone already installed it. */
    Ask,

    /** slot holds this app's seal and puts it on the new file. */
    Reapply,

    /** Phones expect a seal that isn't on this device. */
    KeyNeeded,

    /** This app id belongs to someone else on the store. */
    Taken,
}

sealed interface Intake {
    class Unusable(val fileName: String, val problem: FileProblem) : Intake

    class Ready(
        val file: PickedFile, val facts: AppFacts, val plan: SealPlan, val existing: SlotApp?,
        /** The store's entry, when it has one. */
        val listed: ListedApp?,
        /** False when the store couldn't be asked. Publishing checks again. */
        val storeChecked: Boolean,
        /** The certificate phones expect, when there is one. */
        val expected: String?,
        /**
         * Set when phones would ignore this file as an update because its build number isn't higher
         * than the last one, and slot can't raise it since the app's key isn't on this device.
         */
        val needsBuild: Long? = null,
        /** Texts and pictures that came along with the app. */
        val kit: Kit? = null,
        /** The app itself. Not [file] when that is a package. */
        val app: ByteSource = file,
    ) : Intake
}

/** The state of looking for the apps a profile already has on the store. */
enum class Search { Looking, Done, Unreachable }

/** What became of the saved state when slot started. */
enum class LoadNotice { None, Restored, Lost }

/** Turns launcher icons and photos into pictures the store accepts. Implemented by the interface layer. */
interface PictureTool {
    class Result(val bytes: ByteArray, val mime: String, val width: Int, val height: Int)

    suspend fun icon(parts: IconParts): Result?
    suspend fun square(picture: ByteArray): Result?
    suspend fun screenshot(picture: ByteArray): Result?
}

/** A file from slot's own storage that is treated like one the person picked. */
class KeptFile(override val name: String, val kept: String, source: ByteSource) : PickedFile, ByteSource by source

/** All of slot's abilities, without any interface. */
class Slot(
    val platform: Platform,
    val config: StoreConfig,
    private val pictures: PictureTool,
    private val scope: CoroutineScope,
    /** Other connections than the real ones. Only for tests. */
    sockets: WebsocketBuilder? = null,
) : StateHolder {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val lock = Mutex()
    private val current = MutableStateFlow(SlotState())
    private val ready = MutableStateFlow(false)
    override val state: StateFlow<SlotState> = current.asStateFlow()
    val loaded: StateFlow<Boolean> = ready.asStateFlow()

    /** Set when the saved state was damaged. The interface tells the person once. */
    val notice = MutableStateFlow(LoadNotice.None)

    val relays = Relays(platform.http, scope, sockets)
    val signers = Signers(platform, relays, config, scope)
    val catalog = Catalog(relays, platform.http, config)
    private val files = Files(platform.http, platform.uploader, config)
    val publisher = Publisher(platform, this, relays, signers, files, catalog, config)
    private val running = HashMap<String, CoroutineJob>()
    private val refreshed = HashMap<String, Long>()
    private val renewed = HashMap<String, Long>()
    private val looked = HashMap<String, Long>()

    /** What the last look for a profile's apps on the store brought. Absent until there was one. */
    val searches = MutableStateFlow<Map<String, Search>>(emptyMap())

    /**
     * Reads the saved state. A damaged file never stops slot: it is set aside, and the copy from the
     * last good start takes its place. Keys are in the vault and aren't affected.
     */
    suspend fun load() = lock.withLock {
        if (ready.value) return@withLock
        val text = platform.storage.readText(STATE)
        val good = text?.let(::parse)
        val found = good ?: platform.storage.readText(BACKUP)?.let(::parse)
        if (text != null && good == null) {
            platform.storage.writeText("slot-damaged-${platform.now()}.json", text)
            notice.value = if (found != null) LoadNotice.Restored else LoadNotice.Lost
        } else if (text == null && found != null) notice.value = LoadNotice.Restored
        if (found != null) {
            current.value = found
            platform.storage.writeText(BACKUP, json.encodeToString(SlotState.serializer(), found))
            if (good == null) platform.storage.writeText(STATE, json.encodeToString(SlotState.serializer(), found))
        }
        // Without a readable state nothing can be told apart from leftovers, so nothing is removed.
        if (notice.value == LoadNotice.None) sweep()
        relays.start()
        // Someone picked up their phone after slot had stopped waiting. Their approval still counts.
        scope.launch { signers.late.collect { profileId -> resume(profileId, setOf(Trouble.SignerSilent)) } }
        scope.launch { for (save in saves) quietly(save) }
        ready.value = true
    }

    private fun parse(text: String): SlotState? = runCatching { json.decodeFromString(SlotState.serializer(), text) }.getOrNull()

    /** Removes files an interrupted import or an earlier version left behind. */
    private suspend fun sweep() {
        val s = current.value
        val used = s.apps.flatMap { a -> listOfNotNull(a.draft?.file?.name, a.listing.icon?.file?.name) + a.listing.pictures.mapNotNull { it.file?.name } + a.job?.uploads.orEmpty().map { it.file.name } } +
            s.profiles.mapNotNull { it.pictureFile } + s.checked.map { it.file } + s.apps.mapNotNull { it.setup.picture?.file?.name } + s.apps.flatMap { a -> a.before?.let { b -> (listOfNotNull(b.icon) + b.pictures).mapNotNull { it.file?.name } }.orEmpty() }
        for (name in platform.storage.list()) {
            val ours = name.startsWith("in-") || name.startsWith("app-") || name.startsWith("picture-")
            if (ours && name !in used) runCatching { platform.storage.delete(name) }.onFailure { if (it is CancellationException) throw it }
        }
    }

    override suspend fun update(change: (SlotState) -> SlotState) = lock.withLock {
        val next = change(current.value)
        if (next != current.value) {
            platform.storage.writeText(STATE, json.encodeToString(SlotState.serializer(), next))
            current.value = next
        }
    }

    // Files

    /** Copies of apps that were compressed inside a package. Only the last package is of interest. */
    private var unpacked = emptyList<String>()

    private suspend fun forgetUnpacked() { val old = unpacked; unpacked = emptyList(); for (name in old) platform.storage.delete(name) }

    private suspend fun unpack(name: String, zip: Zip, e: ZipEntry): ByteSource {
        zip.plain(e)?.let { return it }
        if (e.size > AppFile.MAX_APK_BYTES) throw NotAnArchive("${e.name} is too large")
        unpacked += name
        platform.storage.import(name, zip.packed(e))
        return platform.storage.open(name)!!
    }

    /** The app in a package and what came with it. Null for everything else. */
    private suspend fun open(file: PickedFile): Pair<Kit, ByteSource>? = try {
        var zip = Zip.open(file)
        Kit.wrapped(zip)?.let { zip = Zip.open(unpack("in-unpacked-zip-${platform.now()}", zip, it)) }
        Kit.find(zip)?.let { it to unpack("in-unpacked-app-${platform.now()}", zip, it.app) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: RuntimeException) {
        // The usual inspection finds the right words for whatever is wrong with it.
        null
    }

    suspend fun inspect(file: PickedFile): Intake {
        forgetUnpacked()
        val (kit, app) = open(file) ?: (null to file)
        val facts = when (val seen = AppFile.inspect(app)) {
            is Inspection.Unusable -> return Intake.Unusable(file.name, seen.problem)
            is Inspection.App -> seen.facts
        }
        facts.problems.firstOrNull()?.let { return Intake.Unusable(file.name, it) }
        val existing = state.value.app(facts.packageId)
        val lookup = runCatching { catalog.find(facts.packageId) }.onFailure { if (it is CancellationException) throw it }
        val listed = lookup.getOrNull()
        val expected = existing?.certificate ?: listed?.certificate
        val plan = plan(facts, existing, listed, expected)
        val newest = history(existing, listed).firstOrNull()?.versionCode ?: 0
        val sealHere = state.value.seals.any { it.sha256 == expected } && platform.sealer != null
        val needsBuild = (newest + 1).takeIf { plan == SealPlan.Keep && !sealHere && facts.versionCode <= newest && !claims(existing, listed) }
        return Intake.Ready(file, facts, plan, existing, listed, lookup.isSuccess, expected, needsBuild, kit, app)
    }

    private fun history(existing: SlotApp?, listed: ListedApp?) = Publisher.merge(existing?.releases.orEmpty(), listed?.releases.orEmpty())

    /** The first release here may repeat a build the store already found in public. */
    private fun claims(existing: SlotApp?, listed: ListedApp?) = existing?.isPublished != true && listed != null && state.value.profiles.none { it.id == listed.publisher }

    private fun plan(facts: AppFacts, existing: SlotApp?, listed: ListedApp?, expected: String?): SealPlan {
        val s = state.value
        val mine = s.profiles.map { it.id }.toSet()
        val signature = facts.signature
        fun holds(certificate: String?) = certificate != null && s.seals.any { it.sha256 == certificate }
        if (expected != null) {
            val proof = listed?.ownerProof(platform.now())
            val provable = holds(expected) || (proof != null && (proof.owner in mine || proof.delegate in mine))
            if (signature?.sha256 == expected || expected in signature?.ancestorHashes.orEmpty()) return if (provable) SealPlan.Keep else SealPlan.KeyNeeded
            if (holds(expected)) return SealPlan.Reapply
            return if (existing != null) SealPlan.KeyNeeded else SealPlan.Taken
        }
        // Never published. A seal chosen earlier for a draft stays with the app.
        s.seal(existing?.sealId)?.let { return if (signature?.sha256 == it.sha256) SealPlan.Keep else SealPlan.Reapply }
        if (signature == null || facts.hasTestSeal) return SealPlan.Create
        return if (holds(signature.sha256)) SealPlan.Keep else SealPlan.Ask
    }

    /**
     * Copies the file into slot, puts the right seal on it and prepares the listing.
     * [importedKey] is the key file's content when the person brought their own.
     */
    suspend fun accept(intake: Intake.Ready, importedKey: SealSecret? = null, onProgress: (Float) -> Unit = {}): SlotApp {
        val facts = intake.facts
        val now = platform.now()
        val incoming = "in-$now-${facts.packageId}"
        platform.storage.import(incoming, intake.app) { onProgress(0.3f * it / facts.size.coerceAtLeast(1)) }
        try {
            val s = state.value
            val known = s.seals.firstOrNull { it.sha256 == (intake.expected ?: facts.signature?.sha256) } ?: s.seal(intake.existing?.sealId)
            val seal: Seal? = when {
                importedKey != null -> {
                    val own = importedKey.certificate.let { sha256(it).toHex() }
                    if (intake.expected != null && own != intake.expected) throw SealFailed(SealFailed.Reason.WrongKey)
                    remember(importedKey, imported = true)
                }
                intake.plan == SealPlan.Create || intake.plan == SealPlan.Ask -> {
                    val sealer = platform.sealer ?: throw SealFailed(SealFailed.Reason.UnsupportedKey)
                    remember(sealer.create(facts.name), imported = false)
                }
                intake.plan == SealPlan.Reapply -> known ?: throw SealFailed(SealFailed.Reason.NotAKeyFile)
                intake.plan == SealPlan.Keep -> known
                else -> throw SealFailed(SealFailed.Reason.NotAKeyFile)
            }
            val history = history(intake.existing, intake.listed)
            val newest = history.maxOfOrNull { it.versionCode } ?: 0
            val alreadySealed = seal == null || facts.signature?.sha256 == seal.sha256
            val claimsSame = claims(intake.existing, intake.listed)
            val raise = if (!alreadySealed || (seal != null && facts.versionCode <= newest && !claimsSame)) {
                (newest + 1).takeIf { facts.versionCode <= newest && !claimsSame }
            } else null
            val stored: StoredFile
            if (alreadySealed && raise == null && facts.kind == FileKind.Apk) {
                val name = "app-${facts.packageId}-${facts.versionCode}-$now.apk"
                val source = platform.storage.open(incoming)!!
                platform.storage.import(name, source) { onProgress(0.3f + 0.5f * it / facts.size.coerceAtLeast(1)) }
                stored = describe(name)
            } else {
                val sealer = platform.sealer ?: throw SealFailed(SealFailed.Reason.UnsupportedKey)
                val name = "app-${facts.packageId}-${raise ?: facts.versionCode}-$now.apk"
                val secret = SealSecret(platform.vault.get(seal!!.vaultId) ?: throw SealFailed(SealFailed.Reason.NotAKeyFile), Base64.decode(seal.certificate), seal.algorithm)
                sealer.seal(StoredFile(incoming, facts.size, "", ""), name, secret, facts.kind == FileKind.Bundle, raise) { onProgress(0.3f + 0.6f * it) }
                stored = describe(name)
            }
            val final = (AppFile.inspect(platform.storage.open(stored.name)!!) as? Inspection.App)?.facts ?: throw SealFailed(SealFailed.Reason.WrongResult)
            if (final.problems.isNotEmpty() || final.packageId != facts.packageId) throw SealFailed(SealFailed.Reason.WrongResult)
            val verified = platform.sealer?.verify(stored) ?: final.signature?.sha256
            if (verified == null || (seal != null && verified != seal.sha256) || verified != final.signature?.sha256) {
                platform.storage.delete(stored.name)
                throw SealFailed(SealFailed.Reason.NotSigned)
            }
            onProgress(0.95f)
            val block = if (Versions.way(history) == Naming.Block) catalog.block() else null
            val draft = Draft(
                stored, intake.file.name, facts.kind, Versions.propose(final.versionName, final.versionCode, history, now, block), final.versionCode,
                final.minSdk, final.targetSdk, final.abis, final.permissions, verified, final.signature.ancestorHashes,
                raisedFrom = facts.versionCode.takeIf { raise != null }, sealed = !alreadySealed, hints = if (alreadySealed) emptySet() else facts.hints,
                notes = replaced(intake.existing?.draft?.notes.orEmpty(), intake.existing?.packed?.notes, intake.kit?.notes), addedAt = now,
                nips = listOfNotNull(intake.kit?.nips, intake.existing?.draft?.nips, history.firstOrNull()?.nips, intake.listed?.releases?.firstOrNull()?.nips).firstOrNull { it.isNotEmpty() }.orEmpty(),
            )
            val brought = intake.kit?.let { page(it) }
            val old = intake.existing?.draft?.file?.name
            val icon = if (brought?.icon == null && intake.existing?.listing?.icon == null && intake.listed?.listing?.icon == null) facts.icon?.let { pictures.icon(it) }?.let { keep(it) } else null
            update { st ->
                val base = st.app(facts.packageId) ?: SlotApp(
                    facts.packageId, facts.name, certificate = intake.listed?.certificate, releases = intake.listed?.releases.orEmpty(),
                    listing = intake.listed?.listing ?: Listing(name = facts.name), createdAt = now, unclaimed = claimsSame,
                )
                val begun = if (base.listing.icon == null && icon != null) base.listing.copy(icon = icon) else base.listing
                // A page that is in the store already belongs to the person. A package only fills its gaps.
                val shown = history.isNotEmpty() || intake.listed != null
                val listing = if (brought == null) begun else begun.with(brought, if (shown) null else base.packed?.listing ?: Listing(name = facts.name, icon = icon))
                val changed = base.isPublished && listing != base.listing
                st.withApp(
                    base.copy(
                        releases = history, name = listing.name.ifBlank { facts.name }, sealId = seal?.id ?: base.sealId, draft = draft, removed = false, listing = listing,
                        before = if (changed) base.before ?: base.listing.takeIf { !base.edited } else base.before, edited = base.edited || changed,
                        packed = if (brought != null) Packed(brought, intake.kit.notes) else base.packed,
                        job = base.job?.takeIf { !it.finished && it.kind != JobKind.Release },
                    ),
                ).let { it.copy(settings = it.settings.copy(asked = null)) }
            }
            if (old != null && old != stored.name) platform.storage.delete(old)
            drop(facts.packageId)
            forgetUnpacked()
            onProgress(1f)
            return state.value.app(facts.packageId)!!
        } finally {
            platform.storage.delete(incoming)
        }
    }

    /** The page from a package, with its pictures in the store's sizes. */
    private suspend fun page(kit: Kit): Listing {
        val shots = (0 until kit.pictures).mapNotNull { i -> kit.picture(i)?.let { pictures.screenshot(it) }?.let { keep(it) } }
        return kit.listing.copy(icon = kit.icon()?.let { pictures.square(it) }?.let { keep(it) }, pictures = shots.distinctBy { it.file?.sha256 })
    }

    /** One waiting file per app. Copying it can take a moment, so two calls must not overlap. */
    private val holding = Mutex()

    /**
     * Keeps a checked file whose setup was left before it began, so that the person finds it again
     * on the first page, even when the original has been moved or deleted.
     */
    suspend fun hold(intake: Intake.Ready) = holding.withLock {
        val facts = intake.facts
        val known = state.value.checked.firstOrNull { it.packageId == facts.packageId }
        if (intake.file is KeptFile && intake.file.kept == known?.file) return@withLock
        val name = "in-kept-${facts.packageId}-${platform.now()}"
        try {
            platform.storage.import(name, intake.file)
            update { s -> s.copy(checked = s.checked.filter { it.packageId != facts.packageId } + Checked(facts.packageId, name, intake.file.name, facts.name, facts.versionName, platform.now())) }
        } catch (e: Throwable) {
            withContext(NonCancellable) { platform.storage.delete(name) }
            throw e
        }
        if (known != null && known.file != name) platform.storage.delete(known.file)
    }

    /** The waiting file, as if it had just been chosen. Null when it is gone. */
    suspend fun reopen(checked: Checked): PickedFile? = platform.storage.open(checked.file)?.let { KeptFile(checked.fileName, checked.file, it) }

    /** Forgets a waiting file, because its setup began or the person doesn't want it anymore. */
    suspend fun drop(packageId: String) = holding.withLock {
        val old = state.value.checked.firstOrNull { it.packageId == packageId } ?: return@withLock
        update { s -> s.copy(checked = s.checked - old) }
        platform.storage.delete(old.file)
    }

    private suspend fun describe(name: String): StoredFile {
        val source = platform.storage.open(name) ?: throw SealFailed(SealFailed.Reason.WrongResult)
        return StoredFile(name, source.size, source.sha256(), Events.APK_MIME)
    }

    private suspend fun remember(secret: SealSecret, imported: Boolean): Seal {
        val hash = sha256(secret.certificate).toHex()
        state.value.seals.firstOrNull { it.sha256 == hash && platform.vault.get(it.vaultId) != null }?.let { return it }
        val seal = Seal(hash.take(16), Base64.encode(secret.certificate), hash, secret.algorithm, platform.now(), imported)
        platform.vault.put(seal.vaultId, secret.privateKeyPkcs8)
        update { it.copy(seals = it.seals.filter { s -> s.id != seal.id } + seal, recovery = it.recovery.changed()) }
        return seal
    }

    private fun Recovery.changed() = copy(secretsVersion = secretsVersion + 1)

    /** A profile that lives in a signer app only needs to be connected again, so it calls for no new file. */
    private fun Recovery.with(c: Connected) = if (c.access is Access.OnDevice) changed() else this

    // Listing

    private suspend fun keep(r: PictureTool.Result): Picture {
        val hash = sha256(r.bytes).toHex()
        val name = "picture-$hash.${Files.extension(r.mime)}"
        platform.storage.write(name, r.bytes)
        return Picture(StoredFile(name, r.bytes.size.toLong(), hash, r.mime), null, r.width, r.height)
    }

    suspend fun screenshot(file: PickedFile): Picture? = pictures.screenshot(file.readAll())?.let { keep(it) }
    suspend fun icon(file: PickedFile): Picture? = pictures.square(file.readAll())?.let { keep(it) }

    /** Stores the texts as they are typed. Nothing goes out before the person publishes. */
    suspend fun editListing(id: String, listing: Listing) = update { s ->
        val a = s.app(id)
        if (a == null || a.job?.finished == false || a.listing == listing) s else {
            val before = if (a.isPublished) a.before ?: a.listing.takeIf { !a.edited } else null
            s.withApp(a.copy(listing = listing, name = listing.name.ifBlank { a.name }, before = before.takeIf { it != listing }, edited = listing != before))
        }
    }

    /** Back to what the store shows. */
    suspend fun undoListing(id: String) = update { s ->
        val before = s.app(id)?.before ?: return@update s
        s.withApp(s.app(id)!!.copy(listing = before, name = before.name.ifBlank { s.app(id)!!.name }, before = null, edited = false))
    }

    /** The version people read. The build number that phones compare stays with the file. */
    suspend fun editVersion(id: String, name: String) = update { s ->
        val a = s.app(id)
        val draft = a?.draft
        if (draft == null || name.isBlank() || a.job?.finished == false || Versions.taken(name, draft.versionCode, a.releases)) s else s.withApp(a.copy(draft = draft.copy(versionName = Versions.clean(name).trim())))
    }

    suspend fun editSetup(id: String, change: (SetupNote) -> SetupNote) = update { s -> s.app(id)?.let { s.withApp(it.copy(setup = change(it.setup))) } ?: s }

    /** A picture slot keeps, as if it had just been chosen. */
    suspend fun reopen(picture: Picture): PickedFile? = picture.file?.let { f -> platform.storage.open(f.name)?.let { KeptFile(f.name, f.name, it) } }

    private val saves = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    /** Stores something in the background, in the order it was asked for, even when the page that asked is gone. */
    fun keep(save: suspend () -> Unit) { saves.trySend(save) }

    /** Returns once everything asked for so far is stored. */
    suspend fun saved() { CompletableDeferred<Unit>().also { done -> keep { done.complete(Unit) } }.await() }

    suspend fun editNotes(id: String, notes: String) = update { s -> s.app(id)?.let { a -> a.draft?.let { s.withApp(a.copy(draft = it.copy(notes = notes))) } } ?: s }
    suspend fun setGoogle(id: String, choice: GoogleChoice) = update { s -> s.app(id)?.let { s.withApp(it.copy(google = choice)) } ?: s }
    suspend fun setSettings(settings: Settings) = update { it.copy(settings = settings) }

    // Profiles

    suspend fun addProfile(connected: Connected, name: String? = null, picture: PickedFile? = null): Profile {
        state.value.profile(connected.publicKey)?.let { old ->
            // Reconnecting replaces how the profile signs, never who it is.
            signers.leave(old)
            store(connected)
            val fresh = old.copy(access = connected.access)
            update { s -> s.withProfile((s.profile(old.id) ?: old).copy(access = connected.access)).copy(recovery = s.recovery.with(connected)) }
            // Whatever waited for the old connection goes on over the new one.
            interrupt(state.value.apps.filter { it.profileId == old.id && it.job?.stop.asks }.map { it.id })
            resume(old.id, SIGNER_TROUBLE + Trouble.NotAdmitted)
            return fresh
        }
        val public = if (name == null) try {
            catalog.profile(connected.publicKey)
        } catch (_: StoreUnreachable) {
            null
        } else null
        val image = picture?.let { pictures.square(it.readAll()) }?.let { keep(it) }?.file
        store(connected)
        val profile = Profile(
            connected.publicKey, name?.trim() ?: public?.name.orEmpty(), public?.picture, image?.name, access = connected.access,
            lightning = public?.lightning.orEmpty(), announced = name == null, createdAt = platform.now(), made = name != null,
        )
        update { it.withProfile(profile).copy(recovery = it.recovery.with(connected)) }
        return profile
    }

    /**
     * Changes what people see next to an app. A profile that is already public is changed on top of
     * its newest version, so nothing another app wrote there gets lost. False when nobody took it.
     */
    suspend fun editProfile(id: String, name: String, lightning: String, picture: PickedFile? = null): Boolean {
        val before = state.value.profile(id) ?: return false
        val image = picture?.let { pictures.square(it.readAll()) }?.let { keep(it) }?.file
        val wanted = before.copy(name = name.trim().ifEmpty { before.name }, lightning = lightning.trim(), pictureFile = image?.name ?: before.pictureFile, picture = if (image != null) null else before.picture)
        // Before the first release nothing is public yet. The profile goes out together with it.
        if (before.announced) {
            val public = catalog.profile(id)
            val url = if (image != null) publisher.publicPicture(wanted) else null
            val record = signers.forProfile(wanted).sign(Events.profile(wanted.name, url, wanted.lightning, platform.now(), public?.event))
            if (!publisher.announce(record, public?.relays.orEmpty())) return false
            update { s -> s.profile(id)?.let { s.withProfile(it.copy(name = wanted.name, lightning = wanted.lightning, pictureFile = wanted.pictureFile, picture = url ?: it.picture)) } ?: s }
        } else {
            update { s -> s.profile(id)?.let { s.withProfile(it.copy(name = wanted.name, lightning = wanted.lightning, pictureFile = wanted.pictureFile, picture = wanted.picture)) } ?: s }
        }
        return true
    }

    /** Takes over name, picture and address when they were changed in another app. */
    suspend fun refreshProfile(id: String) {
        if (state.value.profile(id)?.announced != true) return
        val public = try {
            catalog.profile(id)
        } catch (_: StoreUnreachable) {
            null
        } ?: return
        update { s -> s.profile(id)?.let { s.withProfile(it.copy(name = public.name ?: it.name, picture = public.picture ?: it.picture, lightning = public.lightning)) } ?: s }
    }

    suspend fun checkThanks(pasted: String): ThanksAddress = Thanks.check(platform.http, pasted)

    private suspend fun store(c: Connected) {
        c.secret?.let { platform.vault.put(if (c.access is Access.Remote) linkVaultId(c.publicKey) else profileVaultId(c.publicKey), it) }
    }

    /**
     * Brings the apps a profile already has on the store into the overview, whichever tool published
     * them. Null when the store couldn't be asked; [tend] then tries again by itself.
     */
    suspend fun adoptApps(profileId: String): Int? {
        fun note(s: Search) = searches.update { it + (profileId to s) }
        looked[profileId] = platform.now()
        if (searches.value[profileId] != Search.Done) note(Search.Looking)
        try {
            var count = 0
            for (id in catalog.publishedBy(profileId)) {
                val here = state.value.app(id)
                // Known already, unless it is only a file someone dropped in while the store was out of reach.
                if (here != null && (here.isPublished || here.removed || here.job?.finished == false || here.profileId.let { it != null && it != profileId })) continue
                val listed = catalog.find(id) ?: continue
                if (profileId !in listed.publishers) continue
                val seal = state.value.seals.firstOrNull { it.sha256 == listed.certificate }?.id
                val until = listed.ownerProof(platform.now())?.takeIf { it.names(profileId) }?.until
                update { s ->
                    val a = s.app(id)
                    s.withApp(
                        a?.copy(
                            profileId = profileId, certificate = a.certificate ?: listed.certificate, releases = Publisher.merge(a.releases, listed.releases), proofUntil = until ?: a.proofUntil,
                            listing = if (a.edited) a.listing else listed.listing.keeping(a.listing), name = if (a.edited) a.name else listed.listing.name.ifBlank { a.name },
                        ) ?: SlotApp(id, listed.listing.name.ifBlank { id }, profileId, seal, listed.certificate, listed.listing, listed.releases, proofUntil = until, createdAt = platform.now()),
                    )
                }
                if (here == null) count++
            }
            note(Search.Done)
            return count
        } catch (e: Throwable) {
            // Tried again in two minutes instead of at the next regular look.
            looked[profileId] = platform.now() - LOOK_EVERY + 120
            note(Search.Unreachable)
            if (e is CancellationException || !isNetworkProblem(e)) throw e
            return null
        }
    }

    /** [adoptApps] without the count, at most every [atLeastEvery] seconds. What went wrong is in [searches]. */
    suspend fun look(profileId: String, atLeastEvery: Long = 60) {
        if (platform.now() - (looked[profileId] ?: 0) >= atLeastEvery) quietly { adoptApps(profileId) }
    }

    /** Fixes who an app is from. Possible only before its first release. */
    suspend fun assign(appId: String, profileId: String) {
        val before = state.value.app(appId)?.profileId
        update { s ->
            val app = s.app(appId)
            if (app == null || app.isPublished && app.profileId != null || app.job?.events.orEmpty().any { it.sent } || s.profile(profileId) == null) s else {
                // A publication that waited for another profile starts over with this one. Approvals don't carry over.
                val job = app.job?.let { if (it.finished || app.profileId == profileId) it else Job(it.id, it.kind, startedAt = it.startedAt) }
                s.withApp(app.copy(profileId = profileId, job = job))
            }
        }
        val app = state.value.app(appId) ?: return
        if (app.profileId != before && app.job?.finished == false) askAgain(appId)
    }

    suspend fun removeProfile(id: String): Boolean {
        if (state.value.apps.any { it.profileId == id }) return false
        state.value.profile(id)?.let { signers.leave(it) }
        // The file still holds it, which harms nobody and helps whoever changes their mind.
        update { s -> s.copy(profiles = s.profiles.filter { it.id != id }) }
        platform.vault.remove(profileVaultId(id))
        platform.vault.remove(linkVaultId(id))
        return true
    }

    /** A profile's secret key for use in another app, protected by [password]. */
    suspend fun exportProfile(id: String, password: String): String? =
        platform.vault.get(profileVaultId(id))?.let { Nip49().encrypt(it.toHex(), password) }

    suspend fun exportSeal(appId: String, password: String): ByteArray? {
        val seal = state.value.app(appId)?.sealId?.let { state.value.seal(it) } ?: return null
        val key = platform.vault.get(seal.vaultId) ?: return null
        return platform.sealer?.export(SealSecret(key, Base64.decode(seal.certificate), seal.algorithm), password)
    }

    // Publishing

    suspend fun publish(appId: String) = start(appId, JobKind.Release)
    suspend fun publishListing(appId: String) = start(appId, JobKind.Listing)
    suspend fun takeDown(appId: String) = start(appId, JobKind.Removal)

    private suspend fun start(appId: String, kind: JobKind) {
        update { s ->
            val app = s.app(appId)
            if (app == null || app.job?.finished == false) s
            else s.withApp(app.copy(job = Job("$appId-${platform.now()}", kind, startedAt = platform.now())))
        }
        work(appId)
    }

    /** Runs or resumes the app's job in the background. Calling it twice does no harm. */
    fun work(appId: String) {
        scope.launch { workNow(appId) }
    }

    private suspend fun workNow(appId: String) = coroutineScope {
        val run = launch(start = CoroutineStart.LAZY) { publisher.run(appId) }
        val mine = lock.withLock { if (appId in running) false else { running[appId] = run; true } }
        if (!mine) return@coroutineScope run.cancel()
        try {
            run.join()
        } finally {
            run.cancel()
            withContext(NonCancellable) { lock.withLock { running.remove(appId) } }
        }
    }

    /** Ends runs that wait, for a person or for anything else. What they reached so far is stored. */
    private suspend fun interrupt(apps: List<String>) {
        for (id in apps) {
            lock.withLock { running[id] }?.cancelAndJoin()
            // The run is over; its place is free a moment later.
            while (lock.withLock { id in running }) delay(5)
        }
    }

    /** Asks the person's signer once more, only for what is still missing. */
    suspend fun askAgain(appId: String) {
        if (state.value.app(appId)?.job?.stop.asks) interrupt(listOf(appId))
        work(appId)
    }

    /** Continues what stood still because of [reasons], for one profile. */
    private fun resume(profileId: String, reasons: Set<Trouble>) {
        for (a in state.value.apps) if (a.profileId == profileId && a.job?.finished == false && (a.job.trouble == null || a.job.trouble in reasons)) work(a.id)
    }

    private val Stop?.asks get() = this == Stop.Prepare || this == Stop.Admission || this == Stop.Approve || this == Stop.Upload

    /** Stops a publication that hasn't reached the store, so its content can be changed. */
    suspend fun cancelJob(appId: String) {
        update { s ->
            val app = s.app(appId)
            val job = app?.job
            if (app == null || job == null || job.events.any { it.sent }) s else s.withApp(app.copy(job = null))
        }
        if (state.value.app(appId)?.job == null) interrupt(listOf(appId))
    }

    suspend fun dismissJob(appId: String) = update { s -> s.app(appId)?.let { a -> if (a.job?.finished == true) s.withApp(a.copy(job = null)) else s } ?: s }

    /** Discards an unpublished file. The app itself goes too when it was never released. */
    suspend fun discardDraft(appId: String) {
        val app = state.value.app(appId) ?: return
        if (app.job?.finished == false && app.job.events.any { it.sent }) return
        app.draft?.file?.name?.let { platform.storage.delete(it) }
        update { s -> if (app.isPublished || app.removed) s.withApp(app.copy(draft = null, job = null)) else s.copy(apps = s.apps.filter { it.id != appId }) }
    }

    /** One round of unattended work: resumes everything whose time has come. Waits for it when [wait] is set. */
    suspend fun tend(wait: Boolean = false) {
        val now = platform.now()
        val due = state.value.apps.filter { a ->
            val job = a.job
            job != null && !job.finished && (job.trouble == null || job.trouble.automatic && now >= job.nextTryAt)
        }
        for (a in due) if (wait) workNow(a.id) else work(a.id)
        for (a in state.value.apps) {
            val silent = state.value.profile(a.profileId)?.access is Access.OnDevice
            if (!silent || !renewalDue(a) || now - (renewed[a.id] ?: 0) < 3600) continue
            renewed[a.id] = now
            quietly { publisher.renewProof(a.id) }
        }
        for (p in state.value.profiles) if (now - (looked[p.id] ?: 0) >= LOOK_EVERY) quietly { adoptApps(p.id) }
        for (a in state.value.apps) if (now - (refreshed[a.id] ?: 0) >= LOOK_EVERY) quietly { refresh(a.id) }
    }

    /** True in the last month before the proof of ownership runs out. */
    fun renewalDue(app: SlotApp) = app.isPublished && app.sealId != null && (app.proofUntil ?: Long.MAX_VALUE) < platform.now() + Publisher.RENEW_BEFORE

    /** Renews with the person's approval, for profiles whose key isn't on this device. True when it worked. */
    suspend fun renew(appId: String): Boolean = try {
        publisher.renewProof(appId)
        true
    } catch (e: Throwable) {
        if (e is CancellationException || e is SignerProblem) throw e
        false
    }

    private suspend fun quietly(block: suspend () -> Unit): Boolean = try {
        block()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        false
    }

    /** Runs for as long as slot is open. Away from the interface, so that nothing it does is felt. */
    suspend fun keepTending(everyMs: Long = 5_000): Unit = withContext(Dispatchers.Default) {
        while (true) {
            quietly { tend() }
            delay(everyMs)
        }
    }

    /**
     * Compares an app with the store: releases made elsewhere appear, texts changed elsewhere are
     * taken over, and an app the store no longer lists is marked. Local changes are never replaced.
     * True when the store answered.
     */
    suspend fun refresh(appId: String, atLeastEvery: Long = 60): Boolean {
        val now = platform.now()
        val app = state.value.app(appId) ?: return true
        if (now - (refreshed[appId] ?: 0) < atLeastEvery || app.job?.finished == false || !(app.isPublished || app.removed)) return true
        refreshed[appId] = now
        var listed = try {
            catalog.find(appId)
        } catch (_: StoreUnreachable) {
            refreshed.remove(appId)
            return false
        }
        if (listed == null && app.isPublished && !app.missing) {
            // One empty answer can be the store catching its breath. Two in a row can't.
            delay(20_000)
            listed = try {
                catalog.find(appId)
            } catch (_: StoreUnreachable) {
                return false
            }
        }
        val seen = listed
        update { s ->
            val a = s.app(appId)
            when {
                a == null || a.job?.finished == false -> s
                seen == null -> if (a.isPublished) s.withApp(a.copy(missing = true)) else s
                a.profileId !in seen.publishers -> s
                else -> s.withApp(
                    a.copy(
                        releases = Publisher.merge(a.releases, seen.releases), missing = false, removed = false,
                        certificate = a.certificate ?: seen.certificate,
                        proofUntil = seen.ownerProof(now)?.takeIf { p -> a.profileId?.let(p::names) == true }?.until ?: a.proofUntil,
                        before = if (a.before != null && seen.publisher == a.profileId) seen.listing.keeping(a.before) else a.before,
                        listing = when {
                            a.edited || seen.publisher != a.profileId -> a.listing
                            // Texts don't change under the hands of somebody who prepares an update. Pictures that are missing here may still arrive.
                            a.draft != null -> if (a.listing.pictures.isEmpty()) a.listing.copy(pictures = seen.listing.pictures) else a.listing
                            else -> seen.listing.keeping(a.listing)
                        },
                    ),
                )
            }
        }
        return true
    }

    /** The store's texts with this device's copies of the same pictures, so they show at once. */
    private fun Listing.keeping(local: Listing): Listing {
        val known = (listOfNotNull(local.icon) + local.pictures).filter { it.url != null }.associateBy { it.url }
        return copy(icon = icon?.let { known[it.url] ?: it }, pictures = pictures.map { known[it.url] ?: it })
    }

    // What people say

    /** Comments, thanks and reports about an app, or null when none of the places answered. */
    suspend fun feedback(appId: String): Feedback? {
        val app = state.value.app(appId) ?: return null
        val profile = state.value.profile(app.profileId)
        return try {
            val publishers = listOfNotNull(profile?.id) + catalog.find(appId)?.publishers.orEmpty()
            val wallet = profile?.lightning?.takeIf { it.isNotEmpty() }?.let { checkThanks(it) as? ThanksAddress.Works }
            catalog.feedback(appId, publishers, profile?.id, wallet)
        } catch (_: StoreUnreachable) {
            null
        }
    }

    /** Answers a comment in public, as the app's own profile. Null when nobody took it. */
    suspend fun reply(appId: String, comment: Comment, text: String): Comment? = speak(appId, text) { _, _ -> Events.reply(appId, comment.event, text, config.relay, platform.now()) }

    /** Writes a comment on the app's page, as the app's own profile and about the version that is live. Null when nobody took it. */
    suspend fun comment(appId: String, text: String): Comment? = speak(appId, text) { app, me -> Events.comment(appId, me.id, app.live?.versionName, text, platform.now()) }

    private suspend fun speak(appId: String, text: String, words: (SlotApp, Profile) -> EventTemplate<CommentEvent>): Comment? {
        val app = state.value.app(appId) ?: return null
        val me = state.value.profile(app.profileId) ?: return null
        if (text.isBlank()) return null
        val signed = signers.forProfile(me).sign(words(app, me))
        return if (relays.announce(listOf(config.relay) + config.commentRelays, signed)) Comment(signed, me.name, me.picture, fromMe = true) else null
    }

    // Admission

    suspend fun markAsked(profileId: String) = update { s -> s.profile(profileId)?.let { s.withProfile(it.copy(admission = it.admission.copy(door = Door.Closed, askedAt = platform.now()))) } ?: s }

    /** Lets the store's people see who is asking. Called when the person opens their request, never before. */
    fun introduce(profileId: String) {
        scope.launch { quietly { publisher.introduce(profileId) } }
    }

    /** The request a person at the store reads. English, because the team works in English. */
    fun accessRequest(app: SlotApp, profile: Profile): Pair<String, String> {
        val title = "Request: allow ${profile.name} to publish ${app.listing.name} (${app.id})"
        val body = buildString {
            appendLine("Hi Zapstore team,")
            appendLine()
            appendLine("I'd like to publish my app and need to be allowed as a publisher.")
            appendLine()
            appendLine("- App: ${app.listing.name}")
            if (app.listing.summary.isNotBlank()) appendLine("- What it does: ${app.listing.summary}")
            appendLine("- App ID: `${app.id}`")
            appendLine("- Publisher: ${profile.name}")
            appendLine("- Public key: `${profile.id.hexToBytes().toNpub()}`")
            // Zapstore asks about empty and unknown profiles, so the answer is already there.
            if (profile.made) appendLine("- About this profile: new, made for publishing my apps")
            app.draft?.certificate?.let { appendLine("- Signing certificate (SHA-256): `$it`") }
            if (app.listing.sourceCode.isNotBlank()) appendLine("- Source code: ${app.listing.sourceCode}")
            if (app.listing.website.isNotBlank()) appendLine("- Website: ${app.listing.website}")
            appendLine()
            append("Prepared with slot. Thank you!")
        }
        return title to body
    }

    /** The requests this person has sent. A second one for the same thing would only cost the team time. */
    val myRequests: String get() = config.requestPage.removeSuffix("/new") + "?q=" + "is:issue author:@me".encodeURLParameter()

    fun requestLink(request: Pair<String, String>) = "${config.requestPage}?title=${request.first.encodeURLParameter()}&body=${request.second.encodeURLParameter()}"

    // Recovery

    /**
     * The file that brings everything back. [keeping]: an older one whose contents stay in it, so that replacing a file never loses a key.
     * It is opened once before it is handed out, because nobody finds out later that it doesn't work until they need it.
     */
    suspend fun recoveryFile(password: String, keeping: RecoveryContent? = null): ByteArray {
        val s = state.value
        val ids = s.seals.map { it.vaultId } + s.profiles.flatMap { listOf(profileVaultId(it.id), linkVaultId(it.id)) }
        val secrets = keeping?.secrets.orEmpty() + ids.mapNotNull { id -> platform.vault.get(id)?.let { id to Base64.encode(it) } }.toMap()
        val names = s.apps.flatMap { a -> (listOfNotNull(a.listing.icon) + a.listing.pictures).mapNotNull { it.file?.name } } + s.profiles.mapNotNull { it.pictureFile }
        val images = names.distinct().mapNotNull { n -> platform.storage.open(n)?.let { n to Base64.encode(it.readAll()) } }.toMap()
        // Running jobs and app files stay behind: they belong to this device and can be made again. So does the way to the file itself.
        val portable = s.copy(
            profiles = s.profiles + keeping?.state?.profiles.orEmpty().filter { s.profile(it.id) == null },
            seals = s.seals + keeping?.state?.seals.orEmpty().filter { s.seal(it.id) == null },
            apps = (s.apps + keeping?.state?.apps.orEmpty().filter { s.app(it.id) == null }).map { it.copy(job = null, draft = null, setup = SetupNote()) },
            checked = emptyList(), settings = Settings(), recovery = Recovery(secretsVersion = s.recovery.secretsVersion),
        )
        val file = RecoveryFile.write(RecoveryContent(platform.now(), portable, secrets, keeping?.files.orEmpty() + images), password)
        check(RecoveryFile.read(file, password).secrets == secrets) { "the recovery file can't be read back" }
        return file
    }

    /**
     * Notes that the file was written, and where. The password stays in this device's vault, next to the very keys
     * it protects, so that saving again after a change takes one click. It is never part of the file.
     */
    suspend fun recoverySaved(password: String? = null, spot: Spot = Spot.Unknown, place: String? = null) {
        // Copies made earlier still open with the old password only, so they no longer count.
        val other = password != null && password != recoveryPassword()
        if (other) platform.vault.put(RECOVERY_PASSWORD, password!!.encodeToByteArray())
        update { s ->
            val r = s.recovery
            s.copy(recovery = r.copy(savedAt = platform.now(), savedVersion = r.secretsVersion, spot = spot, place = place, copyVersion = if (other) -1 else r.copyVersion, triedAt = r.triedAt.takeIf { !other }, quietUntil = 0))
        }
    }

    /** The person says that a copy rests somewhere else. */
    suspend fun recoveryCopied() = update { it.copy(recovery = it.recovery.copy(copyVersion = it.recovery.secretsVersion)) }

    suspend fun quietRecovery(days: Int) = update { it.copy(recovery = it.recovery.copy(quietUntil = platform.now() + days * Recovery.DAY)) }

    /**
     * Brings the saved file up to date where it lies, after a new key arrived. Touches nothing but a file that opens with the known
     * password. False when it isn't there, for example because its stick isn't plugged in; then the person has to save again.
     */
    suspend fun renewRecovery(read: suspend (String) -> ByteArray?, write: suspend (String, ByteArray) -> Boolean): Boolean {
        val place = state.value.recovery.place ?: return false
        val version = state.value.recovery.secretsVersion
        return quietly {
            val password = recoveryPassword() ?: error("no password")
            val old = RecoveryFile.read(read(place) ?: error("no file"), password)
            check(write(place, recoveryFile(password, old))) { "not written" }
            update { it.copy(recovery = it.recovery.copy(savedAt = platform.now(), savedVersion = version)) }
        }
    }

    /** What a recovery file would bring back on a new device. [missing] names the apps and profiles whose key it lacks. */
    class Trial(val apps: List<String>, val profiles: List<String>, val missing: List<String>)

    /** Opens a recovery file the way a new device would, without changing anything here. Throws [RecoveryProblem]. */
    suspend fun tryRecovery(file: ByteArray, password: String): Trial {
        val content = RecoveryFile.open(file, password).first
        val s = state.value
        fun holds(a: SlotApp, from: SlotState) = from.seal(a.sealId)?.let { it.vaultId in content.secrets } == true
        val missing = s.apps.filter { it.sealId != null && !holds(it, s) }.map { it.name } +
            s.profiles.filter { it.access is Access.OnDevice && profileVaultId(it.id) !in content.secrets }.map { it.name }
        val trial = Trial(content.state.apps.filter { holds(it, content.state) }.map { it.name }, content.state.profiles.map { it.name }, missing)
        if (missing.isEmpty()) update { it.copy(recovery = it.recovery.copy(triedAt = platform.now(), quietUntil = 0)) }
        return trial
    }

    suspend fun recoveryPassword(): String? = platform.vault.get(RECOVERY_PASSWORD)?.decodeToString()

    /** Adds everything from a recovery file. Nothing already on this device is overwritten or lost. */
    suspend fun restore(content: RecoveryContent, password: String? = null) {
        if (password != null && state.value.recovery.secretsVersion == 0) platform.vault.put(RECOVERY_PASSWORD, password.encodeToByteArray())
        for ((id, secret) in content.secrets) if (platform.vault.get(id) == null) platform.vault.put(id, Base64.decode(secret))
        for ((name, bytes) in content.files) if (platform.storage.open(name) == null && SAFE_NAME.matches(name)) platform.storage.write(name, Base64.decode(bytes))
        update { s ->
            var next = s
            for (p in content.state.profiles) if (next.profile(p.id) == null) next = next.withProfile(p)
            for (x in content.state.seals) if (next.seal(x.id) == null) next = next.copy(seals = next.seals + x)
            for (a in content.state.apps) {
                val here = next.app(a.id)
                next = when {
                    here == null -> next.withApp(a)
                    here.sealId == null || here.profileId == null -> next.withApp(here.copy(sealId = here.sealId ?: a.sealId, profileId = here.profileId ?: a.profileId, certificate = here.certificate ?: a.certificate))
                    else -> next
                }
            }
            // Whoever just opened the file has it and knows its password. Where it lies on this device is still to be seen.
            next.copy(recovery = if (s.recovery.secretsVersion == 0) content.state.recovery.secretsVersion.let { Recovery(content.createdAt, it, it, copyVersion = it, triedAt = platform.now()) } else s.recovery.changed())
        }
    }

    private companion object {
        const val STATE = "slot.json"
        const val BACKUP = "slot-backup.json"
        val SIGNER_TROUBLE = setOf(Trouble.SignerSilent, Trouble.SignerUnreachable, Trouble.SignerDeclined, Trouble.SignerAltered, Trouble.WrongSigner)
        const val LOOK_EVERY = 30L * 60
        const val RECOVERY_PASSWORD = "recovery/password"
        val SAFE_NAME = Regex("picture-[0-9a-f]{64}\\.[a-z]{3,4}")
    }
}

/** What a new package says replaces what the last one said, but never what the person wrote. */
private fun <T> replaced(now: T, last: T?, new: T?): T = if (new != null && !new.isNothing() && (now.isNothing() || now == last)) new else now
private fun Any?.isNothing() = this == null || this == "" || this == emptyList<Any>()

private fun Listing.with(new: Listing, last: Listing?) = Listing(
    replaced(name, last?.name, new.name), replaced(summary, last?.summary, new.summary), replaced(description, last?.description, new.description), replaced(icon, last?.icon, new.icon),
    replaced(pictures, last?.pictures, new.pictures), replaced(categories, last?.categories, new.categories), replaced(website, last?.website, new.website),
    replaced(sourceCode, last?.sourceCode, new.sourceCode), replaced(license, last?.license, new.license),
)
