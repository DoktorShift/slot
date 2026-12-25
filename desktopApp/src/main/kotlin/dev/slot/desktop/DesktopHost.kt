package dev.slot.desktop

import dev.slot.core.desktop.DroppedFile
import dev.slot.core.model.Spot
import dev.slot.core.platform.PickedFile
import dev.slot.ui.Host
import dev.slot.ui.Kept
import dev.slot.ui.Pick
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Taskbar
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.Transferable
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URI
import java.util.Locale
import javax.swing.SwingUtilities

class DesktopHost(private val window: Frame) : Host {
    override val version: String = System.getProperty("slot.version") ?: "dev"
    override val hasShareSheet = false
    private val os = System.getProperty("os.name")

    private suspend fun <T> dialog(show: () -> T): T {
        val done = CompletableDeferred<T>()
        SwingUtilities.invokeLater { runCatching(show).fold(done::complete, done::completeExceptionally) }
        return done.await()
    }

    override suspend fun pick(what: Pick, several: Boolean): List<PickedFile> {
        val endings = when (what) {
            Pick.App -> listOf("apk", "aab", "zip")
            Pick.Picture -> listOf("png", "jpg", "jpeg", "webp")
            Pick.Key -> listOf("jks", "keystore", "p12", "pfx")
            Pick.Recovery -> listOf("slotrecovery")
        }
        return dialog {
            val d = FileDialog(window, "slot", FileDialog.LOAD)
            d.isMultipleMode = several
            // An app file that isn't one still gets a proper explanation, so only the other kinds are filtered.
            if (os.startsWith("Windows")) d.file = endings.joinToString(";") { "*.$it" }
            else if (what != Pick.App) d.setFilenameFilter { _, name -> endings.any { name.endsWith(".$it", ignoreCase = true) } }
            d.isVisible = true
            d.files.filter { it.isFile }.map { DroppedFile(it) }
        }
    }

    /** The place the person chose, with the right ending. */
    private suspend fun target(name: String, from: File? = null): File? {
        val file = dialog {
            val d = FileDialog(window, "slot", FileDialog.SAVE)
            from?.let { d.directory = it.path }
            d.file = name
            d.isVisible = true
            d.file?.let { File(d.directory, it) }
        } ?: return null
        val ending = "." + name.substringAfterLast('.')
        return if (file.name.endsWith(ending, ignoreCase = true)) file else File(file.parentFile, file.name + ending)
    }

    private suspend fun write(file: File, bytes: ByteArray): Boolean = withContext(Dispatchers.IO) {
        // Written beside the target first, so a full disk can't leave half a file or destroy an old one.
        val part = File.createTempFile("slot", ".part", file.parentFile)
        try {
            part.outputStream().use { it.write(bytes); it.fd.sync() }
            java.nio.file.Files.move(part.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            file.length() == bytes.size.toLong()
        } finally {
            part.delete()
        }
    }

    override suspend fun save(name: String, bytes: ByteArray): Boolean = target(name)?.let { write(it, bytes) } ?: false

    override suspend fun near(spot: Spot): String? = withContext(Dispatchers.IO) { Places.near(spot)?.second }

    override suspend fun keep(name: String, bytes: ByteArray, near: Spot): Kept? {
        val file = target(name, withContext(Dispatchers.IO) { Places.near(near)?.first }) ?: return null
        val spot = withContext(Dispatchers.IO) { Places.spotOf(file) }
        if (spot == Spot.Project) return Kept(spot)
        check(write(file, bytes)) { "the saved file differs" }
        return Kept(spot, file.absolutePath)
    }

    override suspend fun kept(place: String): ByteArray? = withContext(Dispatchers.IO) { File(place).takeIf { it.isFile && it.length() < 256L * 1024 * 1024 }?.readBytes() }
    override suspend fun renew(place: String, bytes: ByteArray): Boolean = File(place).let { it.isFile && write(it, bytes) }

    override fun open(url: String): Boolean {
        if (!url.startsWith("https://") && !url.startsWith("nostrconnect:")) return false
        return runCatching { Desktop.getDesktop().browse(URI(url)) }.isSuccess || os == "Linux" && runCatching { ProcessBuilder("xdg-open", url).start() }.isSuccess
    }

    override fun share(text: String) = copy(text, false)

    override fun copy(text: String, secret: Boolean) = Toolkit.getDefaultToolkit().systemClipboard.setContents(if (secret) Secret(text) else StringSelection(text), null)

    override suspend fun paste(): String? = withContext(Dispatchers.IO) {
        runCatching { Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String }.getOrNull()
    }

    override fun notify(title: String) {
        if (window.isActive) return
        if (os == "Linux") runCatching { ProcessBuilder("notify-send", "-a", "slot", title).start() }
        runCatching {
            val bar = Taskbar.getTaskbar()
            if (bar.isSupported(Taskbar.Feature.USER_ATTENTION)) bar.requestUserAttention(true, false)
            else if (bar.isSupported(Taskbar.Feature.USER_ATTENTION_WINDOW)) bar.requestWindowUserAttention(window)
        }
    }

    override fun locale(): String = Locale.getDefault().toLanguageTag()

    /** Marked so that clipboard managers don't keep it. */
    private class Secret(private val text: String) : Transferable {
        private val marks = listOf("application/x-nspasteboard-concealed-type", "x-kde-passwordmanagerhint").mapNotNull { runCatching { DataFlavor("$it;class=java.io.InputStream") }.getOrNull() }
        override fun getTransferDataFlavors() = (listOf(DataFlavor.stringFlavor) + marks).toTypedArray()
        override fun isDataFlavorSupported(f: DataFlavor) = f == DataFlavor.stringFlavor || f in marks
        override fun getTransferData(f: DataFlavor): Any = if (f == DataFlavor.stringFlavor) text else ByteArrayInputStream("secret".toByteArray())
    }
}
