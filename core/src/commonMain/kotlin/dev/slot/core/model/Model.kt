package dev.slot.core.model

import dev.slot.core.apk.FileKind
import dev.slot.core.apk.SealHint
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Everything slot remembers, except secrets, which live in the vault, and files, which live in storage. */
@Serializable
data class SlotState(
    val schema: Int = 1,
    val profiles: List<Profile> = emptyList(),
    val apps: List<SlotApp> = emptyList(),
    val seals: List<Seal> = emptyList(),
    val checked: List<Checked> = emptyList(),
    val recovery: Recovery = Recovery(),
    val settings: Settings = Settings(),
) {
    fun app(id: String) = apps.firstOrNull { it.id == id }
    fun profile(id: String?) = profiles.firstOrNull { it.id == id }
    fun seal(id: String?) = seals.firstOrNull { it.id == id }
    fun withApp(app: SlotApp) = copy(apps = if (apps.any { it.id == app.id }) apps.map { if (it.id == app.id) app else it } else apps + app)
    fun withProfile(p: Profile) = copy(profiles = if (profiles.any { it.id == p.id }) profiles.map { if (it.id == p.id) p else it } else profiles + p)
}

@Serializable
data class Settings(
    val theme: Theme = Theme.System,
    val reduceMotion: Boolean = false,
    /** The person put the invitation to receive thanks aside. It stays in the profile, but isn't offered again. */
    val thanksLater: Boolean = false,
    /** For which app the message to the person's AI was copied, empty for a new one, until a file arrives. */
    val asked: String? = null,
)

@Serializable
enum class Theme { System, Light, Dark }

/** Where a saved file ended up, as far as slot can tell. */
@Serializable
enum class Spot {
    Unknown,
    /** A folder that gets tidied up, such as Downloads or the desktop. */
    Loose,
    /** Anywhere else on this device. */
    Device,
    /** A folder that is copied to the person's cloud. */
    Cloud,
    /** A stick, a disk or another computer. */
    Stick,
    /** A project folder. What lies there ends up in public, so secrets are never written to it. */
    Project;

    /** True when the file is still there after this device is gone. */
    val outside: Boolean get() = this == Cloud || this == Stick
}

/** How well the person is prepared for the day their device breaks. */
enum class Safety { Nothing, Unsaved, Outdated, OnlyHere, Safe }

/**
 * [secretsVersion] counts new keys; the file is current when [savedVersion] matches. Only keys count that nobody could bring back
 * otherwise. A warning about anything less would teach people to ignore the one that matters.
 */
@Serializable
data class Recovery(
    val savedAt: Long? = null, val secretsVersion: Int = 0, val savedVersion: Int = 0,
    /** Lets slot find the file again and keep it current. Null where the system doesn't allow that. */
    val place: String? = null,
    val spot: Spot = Spot.Unknown,
    /** The state of the keys for which a copy rests outside this device. */
    val copyVersion: Int = -1,
    /** When the person last opened the file with its password, as they would have to on a new device. */
    val triedAt: Long? = null,
    /** Reminders keep quiet until then. */
    val quietUntil: Long = 0,
) {
    val current: Boolean get() = secretsVersion == savedVersion
    val safety: Safety get() = when {
        secretsVersion == 0 -> Safety.Nothing
        savedAt == null -> Safety.Unsaved
        !current -> Safety.Outdated
        !spot.outside && copyVersion != secretsVersion -> Safety.OnlyHere
        else -> Safety.Safe
    }

    /** True when it is time to try the file: once after a month, while mistakes are still easy to mend, then twice a year. */
    fun tryDue(now: Long): Boolean = savedAt != null && current && now > quietUntil && now - (triedAt ?: savedAt) > (if (triedAt == null) 30 else 180) * DAY

    companion object { const val DAY = 24L * 3600 }
}

/** A public name people see next to an app. [id] is its public key, which the interface never shows by default. */
@Serializable
data class Profile(
    val id: String,
    val name: String,
    val picture: String? = null,
    val pictureFile: String? = null,
    /** Where people can send thanks: a Lightning address such as name@wallet.com. Zapstore reads it from the public profile. */
    val lightning: String = "",
    val access: Access = Access.OnDevice,
    val admission: Admission = Admission(),
    /** True once the public name was sent out, or when the profile existed before slot. */
    val announced: Boolean = false,
    val createdAt: Long = 0,
    /** True when slot made this profile, so it has no history anywhere else. */
    val made: Boolean = false,
)

@Serializable
sealed interface Access {
    /** The key is in this device's vault. */
    @Serializable @SerialName("device")
    data object OnDevice : Access

    /** Another app approves each publication over an encrypted link. */
    @Serializable @SerialName("remote")
    data class Remote(val signerKey: String, val relays: List<String>) : Access

    /** A signer app on the same Android phone approves. */
    @Serializable @SerialName("phone")
    data class PhoneSigner(val packageName: String) : Access

    /** A browser extension approves. */
    @Serializable @SerialName("browser")
    data object Browser : Access
}

@Serializable
enum class Door { Unknown, Open, Closed }

/** Whether Zapstore accepts this profile as a publisher. */
@Serializable
data class Admission(
    val door: Door = Door.Unknown,
    /** When the person sent their request. */
    val askedAt: Long? = null,
    val checkedAt: Long = 0,
    /** When a closed door opened. */
    val openedAt: Long? = null,
)

/** An app's own signing key. The private part is in the vault under "seal/[id]". */
@Serializable
data class Seal(val id: String, val certificate: String, val sha256: String, val algorithm: String, val createdAt: Long, val imported: Boolean = false)

@Serializable
data class StoredFile(val name: String, val size: Long, val sha256: String, val mime: String)

/** A picture kept on this device and, once uploaded, its public address. */
@Serializable
data class Picture(val file: StoredFile? = null, val url: String? = null, val width: Int = 0, val height: Int = 0)

@Serializable
data class Listing(
    val name: String = "",
    val summary: String = "",
    val description: String = "",
    val icon: Picture? = null,
    val pictures: List<Picture> = emptyList(),
    val categories: List<String> = emptyList(),
    val website: String = "",
    val sourceCode: String = "",
    val license: String = "",
)

/** A file prepared for publishing: sealed, checked and copied into slot's own storage. */
@Serializable
data class Draft(
    val file: StoredFile,
    val originalName: String,
    val kind: FileKind,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val abis: List<String> = emptyList(),
    val permissions: List<String> = emptyList(),
    val certificate: String? = null,
    val ancestors: List<String> = emptyList(),
    /** Set when slot raised the build number because the new file didn't. */
    val raisedFrom: Long? = null,
    val sealed: Boolean = false,
    val hints: Set<SealHint> = emptySet(),
    val notes: String = "",
    val addedAt: Long = 0,
    /** Which Nostr standards the app speaks. Only a package says so, slot never asks. */
    val nips: List<String> = emptyList(),
)

@Serializable
data class Release(
    val versionName: String,
    val versionCode: Long,
    val notes: String = "",
    val publishedAt: Long,
    val sha256: String,
    val size: Long,
    val eventId: String? = null,
    val nips: List<String> = emptyList(),
)

@Serializable
enum class GoogleChoice { Undecided, Register, Limited, Skip, Done }

/** A half-finished answer to "who is it from". Kept so that leaving slot in the middle costs nothing. */
@Serializable
data class SetupNote(
    val name: String = "",
    val picture: Picture? = null,
    /** The existing profile that was chosen. */
    val profileId: String? = null,
    val fresh: Boolean? = null,
    /** The state of the recovery file for which "later" was answered. */
    val later: Int? = null,
)

/** A file slot has looked at and copied, waiting for the person to go on with it. */
@Serializable
data class Checked(val packageId: String, val file: String, val fileName: String, val appName: String, val versionName: String, val addedAt: Long)

@Serializable
data class Packed(val listing: Listing, val notes: String = "")

@Serializable
data class SlotApp(
    val id: String,
    val name: String,
    val profileId: String? = null,
    val sealId: String? = null,
    /** The certificate phones expect on every update. Fixed by the first release. */
    val certificate: String? = null,
    val listing: Listing = Listing(),
    /** Newest first. */
    val releases: List<Release> = emptyList(),
    val draft: Draft? = null,
    val job: Job? = null,
    val google: GoogleChoice = GoogleChoice.Undecided,
    /** Unix seconds when the ownership proof runs out. */
    val proofUntil: Long? = null,
    val removed: Boolean = false,
    /** The store stopped listing it, and not because of slot. */
    val missing: Boolean = false,
    /** Zapstore found this app in public. It stays that way until the first release through slot. */
    val unclaimed: Boolean = false,
    /** The texts or pictures here are newer than the store's. */
    val edited: Boolean = false,
    /** What the store shows while [edited] texts wait to be published, so that the changes can be taken back. */
    val before: Listing? = null,
    /** Processor types of the last release, repeated when only the listing changes. */
    val abis: List<String> = emptyList(),
    /** Answers from the setup that have no other place yet. */
    val setup: SetupNote = SetupNote(),
    /** What the last package brought along. Texts that still read like this were never touched by the person. */
    val packed: Packed? = null,
    val createdAt: Long = 0,
) {
    /** The highest build number people may already have. */
    val newest: Long get() = releases.maxOfOrNull { it.versionCode } ?: 0
    val live: Release? get() = releases.firstOrNull()
    val isPublished: Boolean get() = releases.isNotEmpty() && !removed && !unclaimed

    /** True while the store has not let this app's profile in, also in the moment in which slot looks again. */
    fun atDoor(p: Profile?): Boolean = job != null && !job.finished && (job.trouble == Trouble.NotAdmitted || job.trouble == null && job.stop == Stop.Admission && p?.admission?.door == Door.Closed)

    /** True when the door opened for the publication that is under way or has just finished. */
    fun justIn(p: Profile?): Boolean = job != null && (p?.admission?.openedAt ?: 0) >= job.startedAt.coerceAtLeast(1)
}

@Serializable
enum class JobKind { Release, Listing, Removal }

/** The stops a publication passes, in order. */
@Serializable
enum class Stop { Prepare, Admission, Approve, Upload, Send, Check, Done }

/** Why a publication is standing still. */
@Serializable
enum class Trouble {
    Offline, StoreBusy, StoreSlow, TooMany, NotAdmitted, Blocked, Refused, VersionTooLow, WrongSeal, NotOwner, NoProof, SignerSilent, SignerUnreachable, SignerDeclined, SignerAltered, WrongSigner, FileMissing, Storage, Unexpected;

    /** slot tries again by itself. Everything else needs the person. */
    val automatic: Boolean get() = this == Offline || this == StoreBusy || this == StoreSlow || this == TooMany || this == NotAdmitted || this == SignerUnreachable

    /** The person should hear about it, even where slot also tries again by itself. */
    val needsPerson: Boolean get() = !automatic || this == SignerUnreachable
}

@Serializable
data class Upload(val file: StoredFile, val url: String, val done: Boolean = false)

/** A signed event, stored before it is sent so an interrupted publication repeats the same one. */
@Serializable
data class Signed(val kind: Int, val id: String, val json: String, val sent: Boolean = false)

@Serializable
data class Job(
    val id: String,
    val kind: JobKind,
    val stop: Stop = Stop.Prepare,
    val startedAt: Long,
    val release: Release? = null,
    val uploads: List<Upload> = emptyList(),
    /** Every record of this publication, finished but unsigned. Fixed once, so an approval stays valid whatever happens in between. */
    val planned: List<String> = emptyList(),
    /** The profile's permission to upload exactly these files, unsigned until it is approved. Kept so that nobody is asked twice. */
    val permit: String? = null,
    /** The proof of ownership that opens the store's door for an app it already lists. Kept for the same reason. */
    val claim: String? = null,
    val events: List<Signed> = emptyList(),
    /** When the files reached the store. It keeps files that no listing names only for a few hours. */
    val uploadedAt: Long = 0,
    val trouble: Trouble? = null,
    /** The store's own words, kept for the technical details. */
    val detail: String? = null,
    /** When every record was handed over for the first time. */
    val sentAt: Long = 0,
    val attempts: Int = 0,
    val nextTryAt: Long = 0,
) {
    val finished: Boolean get() = stop == Stop.Done

    /** True when every record of this publication is signed. */
    val approved: Boolean get() = events.isNotEmpty() && events.size >= planned.size

    /** What has to happen next once the store's door is open. People approve first, so that they can walk away during the upload. */
    val next: Stop get() = if (!approved) Stop.Approve else if (uploads.any { !it.done }) Stop.Upload else Stop.Send
}
