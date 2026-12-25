package dev.slot.core.android

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dev.slot.core.io.ByteSource
import dev.slot.core.jvm.ApkSealer
import dev.slot.core.jvm.FileStorage
import dev.slot.core.jvm.KtorUploader
import dev.slot.core.jvm.jvmHttpClient
import dev.slot.core.platform.DeviceSigner
import dev.slot.core.platform.PickedFile
import dev.slot.core.platform.Platform
import dev.slot.core.platform.Vault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** A document another app shares with slot. */
class SharedFile private constructor(private val context: Context, private val uri: Uri, override val name: String, override val size: Long) : PickedFile {
    override suspend fun read(offset: Long, length: Int): ByteArray = withContext(Dispatchers.IO) {
        context.contentResolver.openFileDescriptor(uri, "r")!!.use { fd ->
            FileInputStream(fd.fileDescriptor).channel.use { ch ->
                val want = minOf(length.toLong(), size - offset).coerceAtLeast(0).toInt()
                val buffer = java.nio.ByteBuffer.allocate(want)
                ch.position(offset)
                while (buffer.hasRemaining() && ch.read(buffer) >= 0) Unit
                buffer.array().copyOf(buffer.position())
            }
        }
    }

    companion object {
        /**
         * Some apps share a stream that can't be read at random. Those are copied to the cache first.
         */
        suspend fun open(context: Context, uri: Uri): PickedFile = withContext(Dispatchers.IO) {
            var name = uri.lastPathSegment?.substringAfterLast('/') ?: "app.apk"
            var size = -1L
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        c.getString(0)?.let { name = it }
                        if (!c.isNull(1)) size = c.getLong(1)
                    }
                }
            }
            val seekable = runCatching { context.contentResolver.openFileDescriptor(uri, "r")!!.use { it.statSize } }.getOrDefault(-1L)
            if (seekable > 0) SharedFile(context, uri, name, seekable) else {
                val copy = File(context.cacheDir, "incoming").apply { mkdirs(); listFiles()?.forEach { it.delete() } }.resolve("file")
                context.contentResolver.openInputStream(uri)!!.use { input -> copy.outputStream().use { input.copyTo(it) } }
                CachedFile(copy, name)
            }
        }
    }
}

private class CachedFile(file: File, override val name: String) : PickedFile, ByteSource by dev.slot.core.jvm.DiskFile(file)

/** Secrets encrypted with a key that never leaves the phone's secure hardware. */
private class AndroidVault(private val folder: File) : Vault {
    private val lock = Mutex()
    override val systemProtected = true

    init { folder.mkdirs() }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build(),
            )
            generateKey()
        }
    }

    private fun file(id: String) = File(folder, Base64.encodeToString(id.encodeToByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING))

    override suspend fun get(id: String): ByteArray? = lock.withLock {
        withContext(Dispatchers.IO) {
            val b = file(id).takeIf { it.isFile }?.readBytes() ?: return@withContext null
            Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12))
                updateAAD(id.encodeToByteArray())
                doFinal(b, 12, b.size - 12)
            }
        }
    }

    override suspend fun put(id: String, secret: ByteArray) = lock.withLock {
        withContext(Dispatchers.IO) {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()); updateAAD(id.encodeToByteArray()) }
            val sealed = cipher.iv + cipher.doFinal(secret)
            val part = File(folder, "${System.nanoTime()}.part")
            part.outputStream().use { it.write(sealed); it.fd.sync() }
            check(part.renameTo(file(id))) { "could not store the secret" }
        }
    }

    override suspend fun remove(id: String) { withContext(Dispatchers.IO) { file(id).delete() } }

    private companion object { const val ALIAS = "slot-vault" }
}

class AndroidPlatform(context: Context, override val deviceSigner: DeviceSigner? = null) : Platform {
    override val name = "android"
    override val storage = FileStorage(File(context.noBackupFilesDir, "files"))
    override val vault: Vault = AndroidVault(File(context.noBackupFilesDir, "vault"))
    override val sealer = ApkSealer(storage, null)
    override val http = jvmHttpClient()
    override val uploader = KtorUploader(http)
    override fun now() = System.currentTimeMillis() / 1000
}
