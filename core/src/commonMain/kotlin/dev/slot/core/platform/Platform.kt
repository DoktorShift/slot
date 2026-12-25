package dev.slot.core.platform

import dev.slot.core.io.ByteSource
import dev.slot.core.model.Seal
import dev.slot.core.model.StoredFile
import io.ktor.client.HttpClient

/** A file the person picked or dropped. */
interface PickedFile : ByteSource {
    val name: String
}

/** slot's private files on this device. Writes are atomic: a crash leaves the old or the new content. */
interface Storage {
    suspend fun readText(name: String): String?
    suspend fun writeText(name: String, text: String)
    suspend fun write(name: String, bytes: ByteArray)
    suspend fun import(name: String, source: ByteSource, onProgress: (Long) -> Unit = {})
    suspend fun open(name: String): ByteSource?
    suspend fun delete(name: String)
    suspend fun list(): List<String>
}

/** Where secrets rest. Contents are encrypted with a key held by the operating system. */
interface Vault {
    /** False when the system offers no protected key store and slot falls back to a file only this user can read. */
    val systemProtected: Boolean
    suspend fun get(id: String): ByteArray?
    suspend fun put(id: String, secret: ByteArray)
    suspend fun remove(id: String)
}

/** A private key and its certificate, only ever held in memory while in use. */
class SealSecret(val privateKeyPkcs8: ByteArray, val certificate: ByteArray, val algorithm: String)

class SealFailed(val reason: Reason, cause: Throwable? = null) : Exception(reason.name, cause) {
    enum class Reason { WrongPassword, NotAKeyFile, SeveralKeys, UnsupportedKey, CannotConvert, NotSigned, WrongKey, WrongResult, NoSpace }
}

/** Works with app signing keys. Absent on the web, where slot never holds one. */
interface Sealer {
    val canConvertBundles: Boolean
    suspend fun create(name: String): SealSecret

    /** Opens a key file (.jks, .keystore, .p12, .pfx). [alias] is needed only when it holds several keys. */
    suspend fun import(file: ByteArray, password: String, alias: String? = null): SealSecret
    fun aliases(file: ByteArray, password: String): List<String>

    /** Exports as a standard PKCS#12 key file that Android Studio and Google accept. */
    suspend fun export(secret: SealSecret, password: String): ByteArray

    /** Turns [input] into an installable app signed with [secret]. [versionCode] replaces the build number when set. */
    suspend fun seal(input: StoredFile, output: String, secret: SealSecret, bundle: Boolean, versionCode: Long?, onProgress: (Float) -> Unit = {})

    /** Verifies the whole file with Android's rules and returns the certificate hash, or null when it isn't validly signed. */
    suspend fun verify(file: StoredFile): String?

    /** Signs [message] with SHA-256, as Zapstore's ownership proof requires. */
    fun sign(secret: SealSecret, message: ByteArray): ByteArray
}

class UploadRefused(val status: Int, val reason: String) : Exception("upload refused: $status $reason")

/** Sends files. Separate from [HttpClient] so that each platform can stream from disk and report progress. */
interface Uploader {
    suspend fun put(url: String, headers: Map<String, String>, file: ByteSource, onProgress: (Long) -> Unit): String
}

interface Platform {
    val name: String
    val storage: Storage
    val vault: Vault
    val sealer: Sealer?
    val uploader: Uploader
    val http: HttpClient

    /** Signer on the same device: an Android signer app or a browser extension. Null when there is none. */
    val deviceSigner: DeviceSigner? get() = null

    fun now(): Long
}

/** A signer that lives next to slot on the same device. */
interface DeviceSigner {
    val access: dev.slot.core.model.Access
    suspend fun available(): Boolean
    suspend fun publicKey(): String

    /** Returns the complete signed event as JSON, or null when the person declined. [access] is what the profile was connected with. */
    suspend fun sign(eventJson: String, publicKey: String, access: dev.slot.core.model.Access): String?
}

val Seal.vaultId: String get() = "seal/$id"
fun profileVaultId(id: String) = "profile/$id"
fun linkVaultId(id: String) = "link/$id"
