package dev.slot.core.desktop

import com.android.tools.build.bundletool.androidtools.Aapt2Command
import com.android.tools.build.bundletool.commands.BuildApksCommand
import com.github.javakeyring.BackendNotSupportedException
import com.github.javakeyring.Keyring
import com.github.javakeyring.PasswordAccessException
import dev.slot.core.jvm.ApkSealer
import dev.slot.core.jvm.BundleConverter
import dev.slot.core.jvm.DiskFile
import dev.slot.core.jvm.FileStorage
import dev.slot.core.jvm.KtorUploader
import dev.slot.core.jvm.jvmHttpClient
import dev.slot.core.platform.PickedFile
import dev.slot.core.platform.Platform
import dev.slot.core.platform.Vault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermission
import java.security.SecureRandom
import java.util.Base64
import java.util.zip.ZipFile
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class DroppedFile(file: File) : DiskFile(file), PickedFile {
    override val name: String = file.name
}

/** Where slot keeps its files on macOS, Windows and Linux. */
fun defaultFolder(): File {
    System.getenv("SLOT_HOME")?.let { return File(it) }
    val home = System.getProperty("user.home")
    val os = System.getProperty("os.name").lowercase()
    return when {
        "mac" in os -> File(home, "Library/Application Support/slot")
        "win" in os -> File(System.getenv("APPDATA") ?: "$home/AppData/Roaming", "slot")
        else -> File(System.getenv("XDG_DATA_HOME") ?: "$home/.local/share", "slot")
    }
}

class DesktopPlatform(folder: File = defaultFolder(), keychain: Boolean = System.getenv("SLOT_HOME") == null, openPage: ((String) -> Unit)? = null) : Platform {
    override val name = "desktop"
    override val storage = FileStorage(File(folder, "files"))
    override val vault: Vault = DesktopVault(File(folder, "vault"), keychain)
    override val sealer = ApkSealer(storage, Bundletool(File(folder, "tools")))
    override val http = jvmHttpClient()
    override val uploader = KtorUploader(http)
    override val deviceSigner = openPage?.let(::BrowserSigner)
    override fun now() = System.currentTimeMillis() / 1000
}

/**
 * One file per secret, each encrypted with a key that the system's keychain holds. The keychain gets
 * a single entry, so the system asks for permission at most once.
 */
internal class DesktopVault(private val folder: File, useKeychain: Boolean) : Vault {
    private val lock = Mutex()
    private var master: ByteArray? = null
    private val keyring: Keyring? = if (useKeychain) try { Keyring.create() } catch (_: BackendNotSupportedException) { null } else null
    private val fallback = File(folder, "master.key")

    override val systemProtected: Boolean get() = keyring != null && !fallback.exists()

    init {
        folder.mkdirs()
        restrict(folder, PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE, PosixFilePermission.OWNER_EXECUTE)
    }

    private fun restrict(f: File, vararg p: PosixFilePermission) {
        runCatching { Files.setPosixFilePermissions(f.toPath(), p.toSet()) }
    }

    private fun key(): ByteArray = master ?: load().also { master = it }

    private fun load(): ByteArray {
        if (fallback.exists()) return Base64.getDecoder().decode(fallback.readText().trim())
        if (keyring != null) {
            try {
                return Base64.getDecoder().decode(keyring.getPassword(SERVICE, ACCOUNT))
            } catch (e: PasswordAccessException) {
                // Never start over while secrets exist: a refused prompt must not orphan them.
                if (folder.list().orEmpty().any { it.endsWith(SUFFIX) }) throw VaultLocked(e)
            }
        }
        val fresh = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val text = Base64.getEncoder().encodeToString(fresh)
        val kept = keyring?.let { k -> runCatching { k.setPassword(SERVICE, ACCOUNT, text); k.getPassword(SERVICE, ACCOUNT) == text }.getOrDefault(false) } ?: false
        if (!kept) {
            fallback.createNewFile()
            restrict(fallback, PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)
            fallback.writeText(text)
        }
        return fresh
    }

    private fun file(id: String) = File(folder, Base64.getUrlEncoder().withoutPadding().encodeToString(id.encodeToByteArray()) + SUFFIX)

    override suspend fun get(id: String): ByteArray? = lock.withLock {
        withContext(Dispatchers.IO) {
            val f = file(id).takeIf { it.isFile } ?: return@withContext null
            val b = f.readBytes()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key(), "AES"), GCMParameterSpec(128, b, 0, 12))
            cipher.updateAAD(id.encodeToByteArray())
            try { cipher.doFinal(b, 12, b.size - 12) } catch (e: AEADBadTagException) { throw VaultLocked(e) }
        }
    }

    override suspend fun put(id: String, secret: ByteArray) = lock.withLock {
        withContext(Dispatchers.IO) {
            val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key(), "AES"), GCMParameterSpec(128, iv))
            cipher.updateAAD(id.encodeToByteArray())
            val part = File(folder, "${System.nanoTime()}.part")
            part.createNewFile()
            restrict(part, PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)
            part.writeBytes(iv + cipher.doFinal(secret))
            Files.move(part.toPath(), file(id).toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE)
            Unit
        }
    }

    override suspend fun remove(id: String) { withContext(Dispatchers.IO) { file(id).delete() } }

    private companion object {
        const val SERVICE = "slot"
        const val ACCOUNT = "vault"
        const val SUFFIX = ".secret"
    }
}

class VaultLocked(cause: Throwable) : Exception("the system keychain refused access", cause)

/** Google's own converter, the same one Play uses. */
internal class Bundletool(private val tools: File) : BundleConverter {
    override fun convert(bundle: File, apk: File, work: File) {
        val set = File(work, "set.apks")
        BuildApksCommand.builder()
            .setBundlePath(bundle.toPath())
            .setOutputFile(set.toPath())
            .setApkBuildMode(BuildApksCommand.ApkBuildMode.UNIVERSAL)
            .setAapt2Command(Aapt2Command.createFromExecutablePath(aapt2().toPath()))
            .build().execute()
        ZipFile(set).use { zip ->
            val entry = zip.entries().asSequence().first { it.name.endsWith("universal.apk") }
            zip.getInputStream(entry).use { input -> apk.outputStream().use { input.copyTo(it) } }
        }
    }

    private fun aapt2(): File {
        val exe = if ("win" in System.getProperty("os.name").lowercase()) "aapt2.exe" else "aapt2"
        val data = Bundletool::class.java.getResourceAsStream("/$exe")?.use { it.readBytes() } ?: error("aapt2 is missing from this build")
        tools.mkdirs()
        val target = File(tools, "$exe-${data.size}".let { if (exe.endsWith(".exe")) "aapt2-${data.size}.exe" else it })
        if (!target.exists() || target.length() != data.size.toLong()) {
            val part = File(tools, "${System.nanoTime()}.part")
            part.writeBytes(data)
            part.setExecutable(true, true)
            Files.move(part.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }
        return target
    }
}
