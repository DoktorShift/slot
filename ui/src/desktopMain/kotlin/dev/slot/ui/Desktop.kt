package dev.slot.ui

import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.awtTransferable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.slot.core.desktop.DroppedFile
import dev.slot.core.platform.PickedFile
import java.awt.datatransfer.DataFlavor
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

actual val canDrop = true

@Composable
actual fun Modifier.fileDrop(onHover: (Boolean) -> Unit, onFiles: (List<PickedFile>) -> Unit): Modifier {
    val hover = rememberUpdatedState(onHover)
    val files = rememberUpdatedState(onFiles)
    val target = remember {
        object : DragAndDropTarget {
            override fun onStarted(event: DragAndDropEvent) = hover.value(true)
            override fun onEnded(event: DragAndDropEvent) = hover.value(false)
            override fun onDrop(event: DragAndDropEvent): Boolean {
                hover.value(false)
                val list = runCatching { event.awtTransferable.getTransferData(DataFlavor.javaFileListFlavor) as List<*> }.getOrNull().orEmpty().filterIsInstance<File>().filter { it.isFile }
                files.value(list.map { DroppedFile(it) })
                return list.isNotEmpty()
            }
        }
    }
    return dragAndDropTarget({ e -> runCatching { e.awtTransferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor) }.getOrDefault(false) }, target)
}

actual fun formatDate(epochSeconds: Long, locale: String): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.forLanguageTag(locale)).withZone(ZoneId.systemDefault()).format(Instant.ofEpochSecond(epochSeconds))

@Composable
actual fun BackPress(enabled: Boolean, onPreview: suspend (Float) -> Unit, onCancel: () -> Unit, onBack: () -> Boolean) = Unit

/** macOS and Windows both have a setting for less motion. It is read once, at start. */
private val calm: Boolean by lazy {
    val os = System.getProperty("os.name")
    fun run(vararg c: String) = runCatching { ProcessBuilder(*c).redirectErrorStream(true).start().let { p -> p.inputStream.bufferedReader().readText().trim() } }.getOrDefault("")
    when {
        os.startsWith("Mac") -> run("defaults", "read", "com.apple.universalaccess", "reduceMotion") == "1"
        os.startsWith("Windows") -> run("reg", "query", "HKCU\\Control Panel\\Desktop\\WindowMetrics", "/v", "MinAnimate").trimEnd().endsWith("0")
        else -> run("gsettings", "get", "org.gnome.desktop.interface", "enable-animations") == "false"
    }
}

@Composable
actual fun systemCalm() = calm

@Composable
actual fun titleBarHeight(): Dp = if (System.getProperty("os.name").startsWith("Mac")) 26.dp else 0.dp
