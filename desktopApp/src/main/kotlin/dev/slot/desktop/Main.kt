package dev.slot.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.slot.core.desktop.DesktopPlatform
import dev.slot.core.desktop.DroppedFile
import dev.slot.core.desktop.defaultFolder
import dev.slot.core.net.StoreConfig
import dev.slot.core.platform.PickedFile
import dev.slot.core.publish.Slot
import dev.slot.ui.Pictures
import dev.slot.ui.Route
import dev.slot.ui.SlotWindow
import dev.slot.ui.Ui
import dev.slot.ui.res.*
import java.awt.Desktop
import java.awt.Dimension
import java.awt.desktop.QuitStrategy
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Locale
import kotlin.concurrent.thread
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource

private val mac = System.getProperty("os.name").startsWith("Mac")

fun main(args: Array<String>) {
    System.setProperty("apple.awt.application.name", "slot")
    val opened = Channel<PickedFile>(Channel.UNLIMITED)
    val raise = Channel<Unit>(Channel.CONFLATED)
    fun open(path: String) { File(path).takeIf { it.isFile }?.let { opened.trySend(DroppedFile(it)) } }

    val folder = defaultFolder().also { it.mkdirs() }
    if (!Single.claim(folder, args) { path -> if (path.isEmpty()) raise.trySend(Unit) else { open(path); raise.trySend(Unit) } }) return
    args.forEach(::open)
    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_OPEN_FILE)) {
        Desktop.getDesktop().setOpenFileHandler { e -> e.files.forEach { open(it.path) } }
    }

    // Cmd+Q closes the window properly instead of ending slot in the middle of a sentence.
    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_QUIT_STRATEGY)) Desktop.getDesktop().setQuitStrategy(QuitStrategy.CLOSE_ALL_WINDOWS)

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val slot = Slot(DesktopPlatform(folder, openPage = ::openLocal), testStore() ?: StoreConfig.Zapstore, Pictures, scope)
    val files = opened.receiveAsFlow()

    application {
        val state = rememberWindowState(size = DpSize(1120.dp, 780.dp), position = WindowPosition(Alignment.Center))
        var ui by remember { mutableStateOf<Ui?>(null) }
        Window(::exitApplication, state, title = "slot", icon = if (mac) null else painterResource("slot.png")) {
            val host = remember { DesktopHost(window) }
            LaunchedEffect(Unit) {
                window.minimumSize = Dimension(420, 560)
                if (mac) {
                    window.rootPane.putClientProperty("apple.awt.fullWindowContent", true)
                    window.rootPane.putClientProperty("apple.awt.transparentTitleBar", true)
                    window.rootPane.putClientProperty("apple.awt.windowTitleVisible", false)
                }
                for (x in raise) { state.isMinimized = false; window.toFront(); window.requestFocus() }
            }
            if (mac) MenuBar {
                Menu(stringResource(Res.string.file_menu)) {
                    Item(stringResource(Res.string.add_app), shortcut = KeyShortcut(Key.O, meta = true)) { ui?.addFile() }
                    Item(stringResource(Res.string.open_recovery)) { ui?.openRecovery() }
                    Separator()
                    Item(stringResource(Res.string.recovery_save)) { ui?.nav?.go(Route.SaveRecovery()) }
                    Item(stringResource(Res.string.settings), shortcut = KeyShortcut(Key.Comma, meta = true)) { ui?.nav?.root(Route.Settings) }
                }
            }
            SlotWindow(slot, host, files) { ui = it }
        }
    }
    runBlocking { withTimeoutOrNull(3_000) { slot.saved() } }
    // From here on a new start opens its own window instead of handing its files to this one.
    Single.release()
}

/** Shows slot's own page for browser extensions. Nothing else on this computer is ever opened this way. */
private fun openLocal(url: String) {
    require(url.startsWith("http://127.0.0.1:"))
    runCatching { Desktop.getDesktop().browse(java.net.URI(url)) }.onFailure { runCatching { ProcessBuilder("xdg-open", url).start() } }
}

/** For tests against a local copy of the store's server. Set by a developer, never by the app. */
private fun testStore(): StoreConfig? {
    val relay = System.getenv("SLOT_TEST_RELAY") ?: return null
    val files = System.getenv("SLOT_TEST_FILES") ?: return null
    require(listOf(relay, files).all { "//localhost" in it || "//127.0.0.1" in it }) { "test stores must be on this computer" }
    return StoreConfig.Zapstore.isolated(relay, files, "localhost").copy(name = "Test store")
}

/** Keeps one slot per computer account: a second start hands its files to the first one. */
private object Single {
    private var open: ServerSocket? = null
    private var mark: File? = null

    fun release() { runCatching { mark?.delete() }; runCatching { open?.close() } }

    fun claim(folder: File, args: Array<String>, onRequest: (String) -> Unit): Boolean {
        val note = File(folder, "running")
        val home = InetAddress.getLoopbackAddress()
        runCatching {
            val (port, word) = note.readText().split(' ')
            Socket(home, port.toInt()).use { s ->
                s.soTimeout = 1500
                val out = s.getOutputStream().bufferedWriter()
                out.write(word + "\n")
                args.map { File(it).absolutePath }.ifEmpty { listOf("") }.forEach { out.write(it + "\n") }
                out.flush()
                s.shutdownOutput()
                if (s.getInputStream().read() == 1) return false
            }
        }
        val server = runCatching { ServerSocket(0, 8, home) }.getOrNull() ?: return true
        open = server
        mark = note
        val word = java.security.SecureRandom().let { r -> ByteArray(16).also(r::nextBytes).joinToString("") { "%02x".format(it) } }
        runCatching {
            note.writeText("${server.localPort} $word")
            note.setReadable(false, false); note.setReadable(true, true)
            note.deleteOnExit()
        }
        thread(isDaemon = true, name = "slot-single") {
            while (!server.isClosed) runCatching {
                server.accept().use { s ->
                    s.soTimeout = 1500
                    val lines = s.getInputStream().bufferedReader().readLines()
                    if (lines.firstOrNull() == word) { s.getOutputStream().write(1); lines.drop(1).forEach(onRequest) }
                }
            }
        }
        return true
    }
}
