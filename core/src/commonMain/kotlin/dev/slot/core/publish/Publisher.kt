package dev.slot.core.publish

import com.vitorpamplona.quartz.experimental.zapstore.identityProof.IdentityProofEvent
import com.vitorpamplona.quartz.experimental.zapstore.identityProof.IdentityProofVerification
import com.vitorpamplona.quartz.nip01Core.core.Event
import com.vitorpamplona.quartz.nip01Core.relay.commands.toClient.MachineReadablePrefix
import com.vitorpamplona.quartz.nip01Core.signers.EventTemplate
import com.vitorpamplona.quartz.nipB7Blossom.BlossomAuthorizationEvent
import com.vitorpamplona.quartz.utils.TimeUtils
import dev.slot.core.model.Access
import dev.slot.core.model.Door
import dev.slot.core.model.Draft
import dev.slot.core.model.Job
import dev.slot.core.model.JobKind
import dev.slot.core.model.Listing
import dev.slot.core.model.Picture
import dev.slot.core.model.Profile
import dev.slot.core.model.Release
import dev.slot.core.model.Signed
import dev.slot.core.model.SlotApp
import dev.slot.core.model.SlotState
import dev.slot.core.model.Stop
import dev.slot.core.model.Trouble
import dev.slot.core.model.Upload
import dev.slot.core.net.Catalog
import dev.slot.core.net.Events
import dev.slot.core.net.Files
import dev.slot.core.net.Kinds
import dev.slot.core.net.ListedApp
import dev.slot.core.net.Relays
import dev.slot.core.net.SignerProblem
import dev.slot.core.net.Signers
import dev.slot.core.net.StoreConfig
import dev.slot.core.net.StoreUnreachable
import dev.slot.core.net.tag
import dev.slot.core.net.tagValues
import dev.slot.core.platform.Platform
import dev.slot.core.platform.SealSecret
import dev.slot.core.platform.UploadRefused
import dev.slot.core.platform.vaultId
import kotlin.io.encoding.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** Reads and changes slot's state. Every change is on disk before [update] returns. */
interface StateHolder {
    val state: StateFlow<SlotState>
    suspend fun update(change: (SlotState) -> SlotState)
}

/** [wait] is how many seconds the store asked slot to stay away. */
private class Halt(val trouble: Trouble, val detail: String? = null, val wait: Long? = null) : Exception(trouble.name)

/**
 * Carries one publication from start to finish and survives interruption at any point.
 *
 * All records are fixed first and signed afterwards, and each signature is stored the moment it
 * arrives. A person who approved three of five is only asked for the other two, however often slot
 * was closed in between. After a crash, a timeout or a lost connection the same records are looked
 * up and, if missing, sent again. Nothing is ever signed twice for one release, so a retry can't
 * publish a second version.
 */
class Publisher(
    private val platform: Platform,
    private val holder: StateHolder,
    private val relays: Relays,
    private val signers: Signers,
    private val files: Files,
    private val catalog: Catalog,
    private val config: StoreConfig,
    private val confirmEveryMs: Long = 4_000,
) {
    /** Bytes sent per app, for the progress display. Not persisted. */
    val progress = MutableStateFlow<Map<String, Float>>(emptyMap())

    private suspend fun app(id: String): SlotApp = holder.state.value.app(id) ?: throw CancellationException("app was removed")

    private suspend fun job(id: String, change: (Job) -> Job): Job {
        holder.update { s ->
            val app = s.app(id)
            val job = app?.job
            if (job == null) s else s.withApp(app.copy(job = change(job)))
        }
        return app(id).job ?: throw CancellationException("publication was cancelled")
    }

    /** Runs the app's job until it is done or stands still. Returns the trouble, or null when it finished. */
    suspend fun run(id: String): Trouble? {
        try {
            job(id) { it.copy(trouble = null, detail = null, attempts = it.attempts + 1) }
            while (true) {
                val app = app(id)
                val job = app.job ?: return null
                val profile = holder.state.value.profile(app.profileId) ?: throw Halt(Trouble.WrongSigner, "no profile")
                when (job.stop) {
                    Stop.Prepare -> prepare(app, job, profile)
                    Stop.Admission -> admission(app, profile)
                    Stop.Upload -> upload(app, job, profile)
                    Stop.Approve -> approve(app, job, profile)
                    Stop.Send -> send(app, job, profile)
                    Stop.Check -> check(app, job)
                    Stop.Done -> return null
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val halt = halt(e)
            holder.update { s ->
                val app = s.app(id)
                val job = app?.job ?: return@update s
                val wait = halt.wait ?: when (halt.trouble) {
                    // The permission to look is kept, so nobody has to approve anything for this.
                    Trouble.NotAdmitted -> 300L
                    Trouble.SignerUnreachable -> 120L
                    Trouble.StoreSlow, Trouble.TooMany -> 300L
                    Trouble.Offline, Trouble.StoreBusy -> (5L shl minOf(job.attempts, 6)).coerceAtMost(300)
                    else -> 0L
                }
                s.withApp(app.copy(job = job.copy(trouble = halt.trouble, detail = halt.detail, nextTryAt = platform.now() + wait)))
            }
            return halt.trouble
        } finally {
            progress.update { it - id }
        }
    }

    private fun halt(e: Throwable): Halt = when (e) {
        is Halt -> e
        is SignerProblem -> Halt(
            when (e.kind) {
                SignerProblem.Kind.Silent -> Trouble.SignerSilent
                SignerProblem.Kind.Declined -> Trouble.SignerDeclined
                SignerProblem.Kind.Altered -> Trouble.SignerAltered
                SignerProblem.Kind.WrongIdentity -> Trouble.WrongSigner
                else -> Trouble.SignerUnreachable
            },
            e.detail,
        )
        is UploadRefused -> when (e.status) {
            403 -> Halt(Trouble.NotAdmitted, e.reason)
            408, 425, 429, in 500..599 -> Halt(Trouble.StoreBusy, "${e.status} ${e.reason}")
            else -> Halt(Trouble.Refused, "${e.status} ${e.reason}")
        }
        else -> if (isNetworkProblem(e)) Halt(Trouble.Offline) else Halt(Trouble.Unexpected, e::class.simpleName)
    }

    // Stops

    private suspend fun prepare(app: SlotApp, job: Job, profile: Profile) {
        if (job.kind != JobKind.Removal) {
            val listed = checkRights(app, job, profile)
            if (listed != null) claimFirst(app, job, profile, listed)
        }
        val uploads = buildList {
            if (job.kind != JobKind.Removal) {
                val listing = app.listing
                (listOfNotNull(listing.icon) + listing.pictures).forEach { p -> p.file?.takeIf { p.url == null }?.let { add(Upload(it, files.url(it.sha256, it.mime))) } }
            }
            if (job.kind == JobKind.Release) {
                val draft = app.draft ?: throw Halt(Trouble.FileMissing)
                add(Upload(draft.file, files.url(draft.file.sha256, Events.APK_MIME)))
            }
        }.distinctBy { it.file.sha256 }
        job(app.id) { it.copy(uploads = uploads, stop = if (uploads.isEmpty()) Stop.Approve else Stop.Admission) }
    }

    /** Stops before anything is uploaded when the store would refuse the result anyway. */
    private suspend fun checkRights(app: SlotApp, job: Job, profile: Profile): ListedApp? {
        val draft = app.draft
        val certificate = if (job.kind == JobKind.Release) (draft ?: throw Halt(Trouble.FileMissing)).certificate else app.certificate
        val listed = catalog.find(app.id)
        if (listed != null) {
            val theirs = listed.certificate
            if (theirs != null && certificate != null && theirs != certificate && theirs !in draft?.ancestors.orEmpty()) throw Halt(Trouble.WrongSeal)
            val owner = listed.ownerProof(platform.now())
            if (owner != null && !owner.names(profile.id) && seal(app, certificate) == null) throw Halt(Trouble.NotOwner)
            val newest = listed.releases.maxOfOrNull { it.versionCode } ?: 0
            if (job.kind == JobKind.Release && draft != null && draft.versionCode < newest) throw Halt(Trouble.VersionTooLow, "$newest")
        }
        if (certificate != null && seal(app, certificate) == null) {
            val proof = proofFor(certificate)
            if (proof == null || !proof.names(profile.id)) throw Halt(Trouble.NoProof)
        }
        return listed
    }

    private suspend fun proofFor(certificate: String) = catalog.proofs(certificate).filter { it.until > platform.now() }.maxByOrNull { it.createdAt }

    /**
     * An app the store already lists belongs to whoever can sign with its key. Showing that first
     * opens the store's door for the files that follow, even for a publisher it hasn't met.
     */
    private suspend fun claimFirst(app: SlotApp, job: Job, profile: Profile, listed: ListedApp) {
        val certificate = listed.certificate ?: return
        if (certificate != (if (job.kind == JobKind.Release) app.draft?.certificate else app.certificate)) return
        val proof = approved(
            app.id, profile, job.claim, { (it as? IdentityProofEvent)?.certificateHash() == certificate && platform.now() - it.createdAt < PLAN_KEPT },
            { plannedProof(app, profile, certificate, platform.now()) }, { j, v -> j.copy(claim = v) },
        ) as? IdentityProofEvent ?: return
        deliver(proof)
        // The store reads the listed app once more before it believes the proof.
        for (i in 0 until CLAIM_LOOKS) {
            if (proofFor(certificate)?.names(profile.id) == true) {
                rememberProof(app.id, proof)
                return
            }
            delay(confirmEveryMs)
        }
    }

    private suspend fun rememberProof(id: String, proof: IdentityProofEvent) = holder.update { s -> s.app(id)?.let { s.withApp(it.copy(proofUntil = proof.expiry())) } ?: s }

    private suspend fun seal(app: SlotApp, certificate: String?): SealSecret? {
        val seal = holder.state.value.seal(app.sealId)?.takeIf { it.sha256 == certificate } ?: return null
        val key = platform.vault.get(seal.vaultId) ?: return null
        return SealSecret(key, Base64.decode(seal.certificate), seal.algorithm)
    }

    /**
     * One record that is fixed and stored before anyone is asked to sign it, and stored again once it
     * is signed. [kept] is what the job holds already, [usable] says whether that still fits.
     */
    private suspend fun approved(id: String, profile: Profile, kept: String?, usable: (Event) -> Boolean, make: suspend () -> Event?, remember: (Job, String) -> Job): Event? {
        val old = kept?.let { Event.fromJson(it) }?.takeIf { it.pubKey == profile.id && usable(it) }
        val record = old ?: make()?.also { e -> job(id) { remember(it, e.toJson()) } } ?: return null
        if (record.sig.isNotEmpty()) return record
        var signed: Event? = null
        signers.forProfile(profile).signAll(listOf(record), about = id) { e -> signed = e; job(id) { remember(it, e.toJson()) } }
        return signed
    }

    /** True when [permit] still opens the store for every file of [job]. */
    private fun covers(permit: Event, job: Job): Boolean {
        val ends = permit.tag("expiration")?.toLongOrNull() ?: 0
        val hashes = permit.tagValues("x").toSet()
        return ends > platform.now() + 10 * 60 && Files.probeHash in hashes && job.uploads.all { it.file.sha256 in hashes }
    }

    /** Permission for the store's question and all files in one. A person gives it once, a key on this device whenever it is needed. */
    private fun newPermit(job: Job, profile: Profile): Event {
        val lasts = if (profile.access is Access.OnDevice) 3600L else PERMIT_KEPT
        return Signers.unsigned(profile.id, Events.uploadAuth(listOf(Files.probeHash) + job.uploads.map { it.file.sha256 }, listOf(config.filesHost), platform.now(), lasts))
    }

    private suspend fun permit(app: SlotApp, profile: Profile): BlossomAuthorizationEvent {
        val job = app(app.id).job ?: throw CancellationException("publication was cancelled")
        return approved(app.id, profile, job.permit, { covers(it, job) }, { newPermit(job, profile) }, { j, v -> j.copy(permit = v) }) as BlossomAuthorizationEvent
    }

    private suspend fun admission(app: SlotApp, profile: Profile) {
        // Known publishers approve the permission together with everything else, in one go.
        if (profile.access is Access.OnDevice || profile.admission.door != Door.Open) {
            val open = files.mayUpload(permit(app, profile), Files.probeHash, 1024, "image/png")
            rememberDoor(profile.id, open)
            if (!open) throw Halt(Trouble.NotAdmitted)
        }
        job(app.id) { it.copy(stop = it.next) }
    }

    private suspend fun rememberDoor(profileId: String, open: Boolean) = holder.update { s ->
        val p = s.profile(profileId) ?: return@update s
        val now = platform.now()
        val opened = open && p.admission.door == Door.Closed
        val next = s.withProfile(p.copy(admission = p.admission.copy(door = if (open) Door.Open else Door.Closed, checkedAt = now, openedAt = if (opened) now else p.admission.openedAt)))
        // Everything else of this profile was waiting for the same thing.
        if (!opened) next else next.copy(apps = next.apps.map { a -> if (a.profileId == profileId && a.job?.trouble == Trouble.NotAdmitted) a.copy(job = a.job.copy(nextTryAt = now)) else a })
    }

    private suspend fun upload(app: SlotApp, job: Job, profile: Profile) {
        val total = job.uploads.sumOf { it.file.size }.coerceAtLeast(1)
        var sent = job.uploads.filter { it.done }.sumOf { it.file.size }
        for (u in job.uploads.filter { !it.done }) {
            val source = platform.storage.open(u.file.name)?.takeIf { it.size == u.file.size } ?: throw Halt(Trouble.FileMissing)
            try {
                files.upload(permit(app, profile), source, u.file.sha256, u.file.mime) { n -> progress.update { it + (app.id to (sent + n).toFloat() / total) } }
            } catch (e: UploadRefused) {
                // The store no longer knows this publisher. Asking at the door costs less than sending the file again.
                if (e.status == 403) {
                    rememberDoor(profile.id, false)
                    job(app.id) { it.copy(stop = Stop.Admission) }
                }
                throw e
            }
            sent += u.file.size
            job(app.id) { j -> j.copy(uploads = j.uploads.map { if (it.file.sha256 == u.file.sha256) it.copy(done = true) else it }) }
        }
        holder.update { s ->
            val a = s.app(app.id)
            val j = a?.job ?: return@update s
            s.withApp(a.copy(listing = a.listing.uploaded(j), job = j.copy(uploadedAt = platform.now(), stop = j.next)))
        }
    }

    /** The listing with the public addresses its pictures have, or will have, on the store. */
    private fun Listing.uploaded(job: Job): Listing {
        val urls = job.uploads.associate { it.file.sha256 to it.url }
        fun Picture.uploaded() = if (url != null) this else copy(url = file?.let { urls[it.sha256] })
        return copy(icon = icon?.uploaded(), pictures = pictures.map { it.uploaded() })
    }

    private suspend fun approve(app: SlotApp, job: Job, profile: Profile) {
        var j = if (filesExpired(job)) job(app.id) { it.again() } else job
        val now = platform.now()
        val mine = (j.planned + j.events.map { it.json }).all { Event.fromJson(it).pubKey == profile.id }
        val stale = !j.approved && j.events.none { it.sent } && j.planned.any { now - Event.fromJson(it).createdAt > PLAN_KEPT }
        if (!mine || stale || (j.planned.isEmpty() && j.events.isEmpty())) {
            // An ownership proof that was approved at the door is part of the plan and already done.
            val records = plan(app, j, profile, now)
            j = job(app.id) { x -> x.copy(planned = records.map { it.toJson() }, events = records.filter { it.sig.isNotEmpty() }.map { Signed(it.kind, it.id, it.toJson()) }) }
        }
        val records = j.planned.map { Event.fromJson(it) }
        val permit = if (j.uploads.all { it.done }) null else {
            val current = j
            j.permit?.let { Event.fromJson(it) }?.takeIf { it.pubKey == profile.id && covers(it, current) } ?: newPermit(j, profile).also { e -> job(app.id) { it.copy(permit = e.toJson()) } }
        }
        val order = records.map { it.id }
        val have = j.events.map { it.id }.toSet() + listOfNotNull(permit?.takeIf { it.sig.isNotEmpty() }?.id)
        signers.forProfile(profile).signAll(listOfNotNull(permit) + records, have, app.id) { e ->
            job(app.id) { x ->
                if (e.id == permit?.id) x.copy(permit = e.toJson())
                else x.copy(events = (x.events + Signed(e.kind, e.id, e.toJson())).distinctBy { it.id }.sortedBy { order.indexOf(it.id) })
            }
        }
        // Stored before the first one is sent: from here on, a retry repeats exactly these.
        job(app.id) { it.copy(stop = it.next) }
    }

    /** Every record of this publication, complete with its final id and only waiting for a signature. */
    private suspend fun plan(app: SlotApp, job: Job, profile: Profile, now: Long): List<Event> {
        fun record(t: EventTemplate<out Event>) = Signers.unsigned(profile.id, t)
        val listing = app.listing.uploaded(job)
        if (job.kind == JobKind.Removal) return listOf(record(Events.removal(app.id, profile.id, now)))
        if (job.kind == JobKind.Listing) return listOf(record(Events.app(app.id, listing, app.abis, now)))
        val draft = app.draft ?: throw Halt(Trouble.FileMissing)
        val certificate = draft.certificate ?: throw Halt(Trouble.WrongSeal)
        return buildList {
            if (!profile.announced) {
                add(record(Events.profile(profile.name, publicPicture(profile), profile.lightning, now)))
                add(record(Events.relays(config.homeRelays, now)))
            }
            add(record(Events.app(app.id, listing, draft.abis, now)))
            val asset = record(Events.asset(app.id, draft, files.url(draft.file.sha256, Events.APK_MIME), now))
            add(asset)
            add(record(Events.release(app.id, profile.id, draft, asset.id, config.relay, now)))
            plannedProof(app, profile, certificate, now)?.let { fresh ->
                val claim = job.claim?.let { Event.fromJson(it) as? IdentityProofEvent }?.takeIf { it.pubKey == profile.id && it.certificateHash() == certificate && now - it.createdAt < PLAN_KEPT }
                add(claim ?: fresh)
            }
        }
    }

    /** The profile's picture on a public server. A profile without one is still a good profile. */
    suspend fun publicPicture(profile: Profile): String? {
        val name = profile.pictureFile ?: return profile.picture
        val picture = platform.storage.open(name) ?: return profile.picture
        val hash = name.substringAfter('-').substringBefore('.')
        val auth = sign(profile, Events.uploadAuth(listOf(hash), emptyList(), platform.now()))
        val url = files.uploadPicture(auth, picture, hash, if (name.endsWith(".jpg")) "image/jpeg" else "image/png") ?: return profile.picture
        holder.update { s -> s.profile(profile.id)?.let { s.withProfile(it.copy(picture = url)) } ?: s }
        return url
    }

    /**
     * Shows a new profile's name and picture before its first release, so that whoever reads the request for admission sees a person and
     * not an empty page. Its records go out again with the release if the picture couldn't be stored yet.
     */
    suspend fun introduce(profileId: String) {
        val profile = holder.state.value.profile(profileId) ?: return
        if (profile.announced || profile.access !is Access.OnDevice) return
        val picture = publicPicture(profile)
        val now = platform.now()
        val shown = announce(sign(profile, Events.profile(profile.name, picture, profile.lightning, now)))
        announce(sign(profile, Events.relays(config.homeRelays, now)))
        if (shown && (picture != null || profile.pictureFile == null)) holder.update { s -> s.profile(profileId)?.let { s.withProfile(it.copy(announced = true)) } ?: s }
    }

    /** A fresh proof when there is none, when it is someone else's, or when it runs out within 30 days. */
    private suspend fun plannedProof(app: SlotApp, profile: Profile, certificate: String, now: Long): IdentityProofEvent? {
        val current = proofFor(certificate)
        val mine = current != null && current.names(profile.id)
        if (mine && current!!.until > now + RENEW_BEFORE) {
            holder.update { s -> s.app(app.id)?.let { s.withApp(it.copy(proofUntil = current.until)) } ?: s }
            return null
        }
        val secret = seal(app, certificate) ?: if (mine) return null else throw Halt(Trouble.NoProof)
        val sealer = platform.sealer ?: throw Halt(Trouble.NoProof)
        // The store keeps the newest proof, so a replacement must be dated after the one it replaces.
        val at = TimeUtils.nextCreatedAt(current?.createdAt, now)
        val until = at + Events.PROOF_SECONDS
        val signature = Base64.encode(sealer.sign(secret, Events.proofMessage(profile.id, at, until)))
        val proof = Signers.unsigned(profile.id, Events.proof(certificate, signature, at, until)) as IdentityProofEvent
        // Quartz checks the result by the published rules before anyone else sees it.
        if (proof.verify(secret.certificate, now).let { it != IdentityProofVerification.VALID && it != IdentityProofVerification.UNSUPPORTED_ALGORITHM }) throw Halt(Trouble.NoProof, "own proof is invalid")
        return proof
    }

    private suspend fun send(app: SlotApp, job: Job, profile: Profile) {
        if (filesExpired(job)) return sendFilesAgain(app.id)
        for (s in job.events.filter { !it.sent }) {
            val event = Event.fromJson(s.json)
            when (event.kind) {
                // The public name is a courtesy. It must not hold up a release.
                Kinds.PROFILE, Kinds.RELAYS -> {
                    announce(event)
                    if (event.kind == Kinds.PROFILE) holder.update { st -> st.profile(profile.id)?.let { st.withProfile(it.copy(announced = true)) } ?: st }
                }
                else -> {
                    deliver(event)
                    if (event is IdentityProofEvent) rememberProof(app.id, event)
                }
            }
            job(app.id) { j -> j.copy(events = j.events.map { if (it.id == s.id) it.copy(sent = true) else it }) }
        }
        job(app.id) { it.copy(stop = Stop.Check, sentAt = if (it.sentAt > 0) it.sentAt else platform.now()) }
    }

    /** Sends a public record to every place it may be looked up. True when at least one kept it. */
    suspend fun announce(event: Event, more: List<String> = emptyList()): Boolean =
        relays.announce((listOf(config.relay) + config.directories + config.homeRelays + more).distinct(), event)

    /** Hands a record to the store, or says why it wasn't taken. */
    private suspend fun deliver(event: Event) {
        val reply = relays.publish(config.relay, event)
        // The store can take a record and still turn down the file it names. It says so only here.
        if (reply.accepted && "rejected and are not listed" !in reply.message) return
        if (!reply.accepted && (MachineReadablePrefix.parse(reply.message) == MachineReadablePrefix.DUPLICATE || alreadyThere(event))) return
        throw refusal(reply.answered, reply.message)
    }

    private suspend fun alreadyThere(event: Event) = try {
        catalog.hasAll(listOf(event.id))
    } catch (_: StoreUnreachable) {
        false
    }

    private fun refusal(answered: Boolean, message: String): Halt {
        val m = message.lowercase()
        return when {
            !answered -> Halt(Trouble.Offline)
            "event pubkey is not allowed" in m || "file is not allowed" in m -> Halt(Trouble.Blocked, message)
            "publisher is not allowed" in m -> Halt(Trouble.NotAdmitted, message)
            MachineReadablePrefix.parse(m) == MachineReadablePrefix.RATE_LIMITED ->
                if ("slow down" in m) Halt(Trouble.StoreBusy, message) else Halt(Trouble.TooMany, message, wait = waitTime(m) ?: 900)
            "internal error" in m || "read-only" in m -> Halt(Trouble.StoreBusy, message)
            "version_code" in m && "lower" in m -> Halt(Trouble.VersionTooLow, message)
            "certificate" in m || "lineage" in m -> Halt(Trouble.WrongSeal, message)
            else -> Halt(Trouble.Refused, message)
        }
    }

    // The store drops files after a few hours when no listing names them.
    private fun filesExpired(job: Job) = job.uploads.isNotEmpty() && job.uploadedAt > 0 && platform.now() - job.uploadedAt > FILES_KEPT

    private suspend fun sendFilesAgain(id: String) {
        job(id) { j -> j.again().let { it.copy(stop = it.next) } }
    }

    /** The same publication from the upload on. Everything the person approved stays approved. */
    private fun Job.again() = copy(
        uploads = uploads.map { it.copy(done = false) }, uploadedAt = 0, sentAt = 0,
        events = events.map { it.copy(sent = it.kind == Kinds.PROFILE || it.kind == Kinds.RELAYS) },
    )

    /**
     * Done only when the store serves these exact records, and the file behind them, to everyone.
     * It reads the whole app first, which usually takes a few minutes.
     */
    private suspend fun check(app: SlotApp, job: Job) {
        val main = when (job.kind) {
            JobKind.Release -> job.events.filter { it.kind == Kinds.RELEASE || it.kind == Kinds.ASSET || it.kind == Kinds.APP }
            else -> job.events.filter { it.kind == Kinds.APP }
        }.map { it.id }
        val since = if (job.sentAt > 0) job.sentAt else platform.now()
        val giveBack = maxOf(since + SLOW_AFTER, platform.now() + 60)
        var asked = since
        while (true) {
            val listed = if (job.kind == JobKind.Removal) catalog.find(app.id)?.publishers.orEmpty().none { it == app.profileId } else catalog.hasAll(main)
            if (listed && (job.kind != JobKind.Release || job.uploads.all { files.isServed(it.url, it.file.size) })) return finish(app.id)
            val now = platform.now()
            if (filesExpired(job)) return sendFilesAgain(app.id)
            // The store tells its verdict about a file only when its records arrive once more.
            if (now - asked >= ASK_AGAIN) {
                asked = now
                for (s in job.events) if (s.kind != Kinds.PROFILE && s.kind != Kinds.RELAYS) deliver(Event.fromJson(s.json))
            }
            if (now >= giveBack) throw Halt(Trouble.StoreSlow)
            delay(if (now - since < 120) confirmEveryMs else maxOf(confirmEveryMs, 15_000))
        }
    }

    private suspend fun finish(id: String) {
        val file = app(id).draft?.file?.name
        var released = false
        holder.update { s ->
            val app = s.app(id)
            val job = app?.job ?: return@update s
            val draft = app.draft
            released = job.kind == JobKind.Release
            val next = when (job.kind) {
                JobKind.Release -> {
                    val release = Release(
                        draft!!.versionName, draft.versionCode, draft.notes, platform.now(), draft.file.sha256, draft.file.size,
                        job.events.firstOrNull { it.kind == Kinds.RELEASE }?.id, draft.nips,
                    )
                    app.copy(
                        releases = merge(listOf(release), app.releases), certificate = draft.certificate, abis = draft.abis, draft = null,
                        removed = false, missing = false, unclaimed = false, edited = false, before = null,
                        job = job.copy(stop = Stop.Done, release = release, trouble = null, events = emptyList(), uploads = emptyList()),
                    )
                }
                JobKind.Listing -> app.copy(edited = false, before = null, missing = false, job = job.copy(stop = Stop.Done, trouble = null, events = emptyList(), uploads = emptyList()))
                JobKind.Removal -> app.copy(removed = true, missing = false, job = job.copy(stop = Stop.Done, trouble = null, events = emptyList()))
            }
            s.withApp(next)
        }
        // The published copy is on the store. Keeping a second one would only fill the disk.
        if (released && file != null) platform.storage.delete(file)
    }

    /** Extends an ownership proof before it runs out. Does nothing when it is still good for a month. */
    suspend fun renewProof(id: String) {
        val app = app(id)
        val profile = holder.state.value.profile(app.profileId) ?: return
        val certificate = app.certificate ?: return
        val proof = plannedProof(app, profile, certificate, platform.now()) ?: return
        signers.forProfile(profile).signAll(listOf(proof)) { signed ->
            deliver(signed)
            rememberProof(id, signed as IdentityProofEvent)
        }
    }

    private suspend fun <T : Event> sign(profile: Profile, template: EventTemplate<T>): T = signers.forProfile(profile).sign(template)

    companion object {
        const val RENEW_BEFORE = 30L * 24 * 3600
        private const val FILES_KEPT = 3L * 3600
        private const val ASK_AGAIN = 180L

        /** How long prepared records wait for their approval before slot dates them anew. */
        private const val PLAN_KEPT = 24L * 3600

        /** How long a person's permission to upload these very files lasts. Being let in by the store can take a while. */
        private const val PERMIT_KEPT = 30L * 24 * 3600
        private const val SLOW_AFTER = 30L * 60
        private const val CLAIM_LOOKS = 45

        /** One list from two, newest first. The first list wins where both know a build. */
        fun merge(first: List<Release>, second: List<Release>) = (first + second).distinctBy { it.versionCode }.sortedByDescending { it.versionCode }

        private val PART = Regex("(\\d+(?:\\.\\d+)?)(ms|h|m|s)")

        /** Seconds from "retry in 1h2m3.5s", as the store writes it. */
        internal fun waitTime(message: String): Long? {
            val text = message.substringAfter("retry in ", "").takeWhile { !it.isWhitespace() }
            val parts = PART.findAll(text).toList().ifEmpty { return null }
            val seconds = parts.sumOf { m -> m.groupValues[1].toDouble() * when (m.groupValues[2]) { "h" -> 3600.0; "m" -> 60.0; "s" -> 1.0; else -> 0.001 } }
            return seconds.toLong() + 1
        }
    }
}

/** True for failures of the connection itself, across Ktor's engines on every platform. */
internal fun isNetworkProblem(e: Throwable): Boolean {
    if (e is StoreUnreachable) return true
    var x: Throwable? = e
    while (x != null) {
        val name = x::class.simpleName.orEmpty()
        val text = x.message.orEmpty()
        if (name.contains("IOException") || name.contains("Connect") || name.contains("Timeout") || name.contains("UnknownHost") ||
            name.contains("UnresolvedAddress") || name.contains("Socket") || name.contains("SSL") || text.contains("Failed to fetch") || text.contains("NetworkError") || text.contains("Load failed")
        ) return true
        x = x.cause
    }
    return false
}
