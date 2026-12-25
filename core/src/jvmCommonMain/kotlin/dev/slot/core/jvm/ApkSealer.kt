package dev.slot.core.jvm

import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import dev.slot.core.apk.VersionCodePatch
import dev.slot.core.io.sha256
import dev.slot.core.io.toHex
import dev.slot.core.model.StoredFile
import dev.slot.core.platform.SealFailed
import dev.slot.core.platform.SealFailed.Reason
import dev.slot.core.platform.SealSecret
import dev.slot.core.platform.Sealer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.KeyPairGenerator
import java.security.Signature
import java.time.Instant
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Turns an app bundle into an unsigned universal APK. */
fun interface BundleConverter {
    fun convert(bundle: File, apk: File, work: File)
}

/** Signs apps with Android's own signing library (schemes v1 to v3). */
class ApkSealer(private val storage: FileStorage, private val converter: BundleConverter?) : Sealer {
    override val canConvertBundles get() = converter != null

    override suspend fun create(name: String): SealSecret = withContext(Dispatchers.Default) {
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(4096) }.generateKeyPair()
        SealSecret(pair.private.encoded, Certificates.selfSigned(pair, name, Instant.now()), "RSA")
    }

    override suspend fun import(file: ByteArray, password: String, alias: String?): SealSecret = withContext(Dispatchers.Default) {
        KeyFiles.read(file, password, alias).also { s ->
            val message = "check".encodeToByteArray()
            val ok = Signature.getInstance(signatureName(s)).run { initVerify(KeyFiles.certificate(s.certificate)); update(message); verify(sign(s, message)) }
            if (!ok) throw SealFailed(Reason.NotAKeyFile)
        }
    }

    override fun aliases(file: ByteArray, password: String) = KeyFiles.aliases(file, password)

    override suspend fun export(secret: SealSecret, password: String): ByteArray = withContext(Dispatchers.Default) { KeyFiles.write(secret, password) }

    override suspend fun seal(input: StoredFile, output: String, secret: SealSecret, bundle: Boolean, versionCode: Long?, onProgress: (Float) -> Unit) =
        withContext(Dispatchers.IO) {
            val work = File(storage.folder, "work-${System.nanoTime()}").apply { mkdirs() }
            try {
                var apk = storage.file(input.name)
                if (bundle) {
                    val converted = File(work, "universal.apk")
                    try {
                        (converter ?: throw SealFailed(Reason.CannotConvert)).convert(apk, converted, work)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: SealFailed) {
                        throw e
                    } catch (e: Exception) {
                        throw SealFailed(Reason.CannotConvert, e)
                    }
                    apk = converted
                }
                onProgress(0.5f)
                if (versionCode != null) apk = File(work, "raised.apk").also { raise(apk, it, versionCode) }
                val key = ApkSigner.SignerConfig.Builder("app", KeyFiles.privateKey(secret), listOf(KeyFiles.certificate(secret.certificate))).build()
                val signed = File(work, "sealed.apk")
                ApkSigner.Builder(listOf(key))
                    .setInputApk(apk).setOutputApk(signed)
                    .setV2SigningEnabled(true).setV3SigningEnabled(true).setV4SigningEnabled(false)
                    .setAlignmentPreserved(false)
                    .setCreatedBy("slot")
                    .build().sign()
                onProgress(0.9f)
                val target = storage.file(output)
                java.nio.file.Files.move(signed.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                Unit
            } catch (e: java.io.IOException) {
                throw SealFailed(if (storage.folder.usableSpace < 64L * 1024 * 1024) Reason.NoSpace else Reason.CannotConvert, e)
            } finally {
                work.deleteRecursively()
            }
        }

    override suspend fun verify(file: StoredFile): String? = withContext(Dispatchers.IO) {
        val result = runCatching { ApkVerifier.Builder(storage.file(file.name)).build().verify() }.getOrNull()
        result?.takeIf { it.isVerified }?.signerCertificates?.singleOrNull()?.encoded?.let { sha256(it).toHex() }
    }

    override fun sign(secret: SealSecret, message: ByteArray): ByteArray =
        Signature.getInstance(signatureName(secret)).run { initSign(KeyFiles.privateKey(secret)); update(message); sign() }

    private fun signatureName(s: SealSecret) = if (s.algorithm == "EC") "SHA256withECDSA" else "SHA256withRSA"

    /** Copies the APK with a new build number. Everything else keeps its bytes and its compression. */
    private fun raise(input: File, output: File, versionCode: Long) {
        ZipFile(input).use { zip ->
            ZipOutputStream(output.outputStream().buffered(1 shl 16)).use { out ->
                for (e in zip.entries()) {
                    if (e.isDirectory) continue
                    val patched = if (e.name == "AndroidManifest.xml") VersionCodePatch.apply(zip.getInputStream(e).readBytes(), versionCode) else null
                    val copy = ZipEntry(e.name).apply { time = 0L; method = e.method }
                    if (e.method == ZipEntry.STORED) {
                        copy.size = e.size
                        copy.compressedSize = e.size
                        copy.crc = patched?.let { CRC32().apply { update(it) }.value } ?: e.crc
                    }
                    out.putNextEntry(copy)
                    if (patched != null) out.write(patched) else zip.getInputStream(e).use { it.copyTo(out, 1 shl 16) }
                    out.closeEntry()
                }
            }
        }
    }
}
